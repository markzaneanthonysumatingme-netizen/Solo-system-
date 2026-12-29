package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class GoogleAccountInfo(
    val uid: String,
    val displayName: String,
    val email: String
)

data class GoogleAuthUiState(
    val account: GoogleAccountInfo? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

sealed interface GoogleAuthResult {
    data class Success(val account: GoogleAccountInfo) : GoogleAuthResult
    data object Cancelled : GoogleAuthResult
    data class Error(val message: String) : GoogleAuthResult
}

/**
 * Manages interactive Google Sign-In via Android Credential Manager and Firebase Authentication.
 *
 * Offline-first: never forces sign-in and never touches local Room profile records.
 */
object GoogleAuthManager {

    private const val TAG = "GoogleAuthManager"

    fun getFirebaseAuthOrNull(context: Context): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                Firebase.auth
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseAuth unavailable in current environment", e)
            null
        }
    }

    fun FirebaseUser?.toGoogleAccountInfo(): GoogleAccountInfo? {
        if (this == null) return null
        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: providerData.firstOrNull { !it.displayName.isNullOrBlank() }?.displayName
            ?: ""
        val resolvedEmail = email?.takeIf { it.isNotBlank() }
            ?: providerData.firstOrNull { !it.email.isNullOrBlank() }?.email
            ?: ""
        return GoogleAccountInfo(
            uid = uid,
            displayName = resolvedName,
            email = resolvedEmail
        )
    }

    tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun hasActiveNetwork(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (e: Exception) {
            Log.w(TAG, "Network availability check failed", e)
            false
        }
    }

    suspend fun signInWithGoogle(context: Context): GoogleAuthResult {
        val activity = context.findActivity()
            ?: return GoogleAuthResult.Error("Unable to open Google Sign-In from this screen. Please try again.")

        val auth = getFirebaseAuthOrNull(activity)
            ?: return GoogleAuthResult.Error("Firebase Authentication is not available right now.")

        val serverClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Missing default_web_client_id resource", e)
            ""
        }
        if (serverClientId.isBlank()) {
            return GoogleAuthResult.Error("Google Sign-In is not configured for this build.")
        }

        val credentialManager = CredentialManager.create(activity)
        val googleOption = GetSignInWithGoogleOption.Builder(serverClientId = serverClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return GoogleAuthResult.Error("Unexpected credential type returned by Google.")
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult: AuthResult = auth.signInWithCredential(firebaseCredential).awaitResult()
            val account = authResult.user.toGoogleAccountInfo()
                ?: return GoogleAuthResult.Error("Signed in, but could not load your Google profile details.")
            GoogleAuthResult.Success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled by user", e)
            GoogleAuthResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available on device", e)
            GoogleAuthResult.Error("No Google account found on this device. Add a Google account in Settings and try again.")
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Invalid Google ID token", e)
            GoogleAuthResult.Error("Google returned an invalid sign-in token. Please try again.")
        } catch (e: FirebaseNetworkException) {
            Log.w(TAG, "Network error during Firebase sign-in", e)
            GoogleAuthResult.Error("Network error. Check your internet connection and try again.")
        } catch (e: IOException) {
            Log.w(TAG, "IO error during Google Sign-In", e)
            GoogleAuthResult.Error("Connection interrupted. Check your internet connection and try again.")
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuthException during sign-in: ${e.errorCode}", e)
            GoogleAuthResult.Error(mapFirebaseAuthError(e))
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager error: ${e.type}", e)
            val msg = e.errorMessage?.toString().orEmpty()
            if (msg.contains("network", ignoreCase = true) || msg.contains("offline", ignoreCase = true)) {
                GoogleAuthResult.Error("Network error. Check your internet connection and try again.")
            } else {
                GoogleAuthResult.Error("Google Sign-In failed. Ensure Google Play services is up to date and try again.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google Sign-In", e)
            GoogleAuthResult.Error("Could not complete Google Sign-In. Please try again.")
        }
    }

    suspend fun signOut(context: Context): String? = withContext(NonCancellable) {
        var warningMessage: String? = null
        val auth = getFirebaseAuthOrNull(context)
        try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "Failed to clear Credential Manager state on sign-out", e)
            warningMessage = "Signed out, though cached Google credentials could not be cleared."
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected error clearing credential state on sign-out", e)
        } finally {
            auth?.signOut()
        }
        warningMessage
    }

    private fun mapFirebaseAuthError(e: FirebaseAuthException): String {
        return when (e.errorCode) {
            "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Check your internet connection and try again."
            "ERROR_USER_DISABLED" -> "This Google account has been disabled."
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_INVALID_IDP_RESPONSE" -> "Google authentication token expired or was rejected. Please try again."
            "ERROR_OPERATION_NOT_ALLOWED" -> "Google Sign-In is not enabled in the Firebase project yet."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many sign-in attempts. Please wait a moment and try again."
            else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Authentication failed. Please try again."
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
