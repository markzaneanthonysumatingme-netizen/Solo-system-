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
    val email: String,
    val phoneNumber: String = "",
    val providerIds: Set<String> = emptySet()
)

data class GoogleAuthUiState(
    val account: GoogleAccountInfo? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

sealed interface GoogleAuthResult {
    data class Success(val account: GoogleAccountInfo) : GoogleAuthResult
    data class Cancelled(val note: String? = null) : GoogleAuthResult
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
        val resolvedPhone = phoneNumber?.takeIf { it.isNotBlank() }
            ?: providerData.firstOrNull { !it.phoneNumber.isNullOrBlank() }?.phoneNumber
            ?: ""
        val providers = providerData
            .mapNotNull { it.providerId.takeIf { id -> id.isNotBlank() && id != "firebase" } }
            .toSet()
        return GoogleAccountInfo(
            uid = uid,
            displayName = resolvedName,
            email = resolvedEmail,
            phoneNumber = resolvedPhone,
            providerIds = providers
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
            ?: return GoogleAuthResult.Error("Unable to open Google Sign-In from this screen (missing Activity context).")

        val auth = getFirebaseAuthOrNull(activity)
            ?: return GoogleAuthResult.Error("Firebase Authentication is not available right now.")

        val serverClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "Missing default_web_client_id resource", e)
            ""
        }
        if (serverClientId.isBlank()) {
            return GoogleAuthResult.Error("Google Sign-In is not configured for this build (missing Web Client ID).")
        }

        val credentialManager = CredentialManager.create(activity)
        // Explicit button flow: GetSignInWithGoogleOption shows all device Google accounts
        // without authorized-account filtering or auto-select. No nonce is sent to Google,
        // so null is passed as rawNonce to GoogleAuthProvider.getCredential below.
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
                return GoogleAuthResult.Error("Unexpected credential type returned by Google (${credential.type}).")
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            if (idToken.isBlank()) {
                return GoogleAuthResult.Error("Google returned an empty sign-in token. Please try again.")
            }
            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult: AuthResult = auth.signInWithCredential(firebaseCredential).awaitResult()
            val account = authResult.user.toGoogleAccountInfo()
                ?: return GoogleAuthResult.Error("Signed in, but could not load your Google profile details.")
            GoogleAuthResult.Success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val rawMsg = e.errorMessage?.toString().orEmpty()
            Log.w(TAG, "Google Sign-In cancelled (type=${e.type}, msg=${sanitizeSafeReason(rawMsg)})", e)
            if (isLikelyConfigurationError(rawMsg)) {
                GoogleAuthResult.Error(mapCredentialErrorMessage(e.type, rawMsg))
            } else {
                GoogleAuthResult.Cancelled(note = buildCancellationNote(e.type, rawMsg))
            }
        } catch (e: NoCredentialException) {
            val rawMsg = e.errorMessage?.toString().orEmpty()
            Log.w(TAG, "No Google credentials available (type=${e.type}, msg=${sanitizeSafeReason(rawMsg)})", e)
            GoogleAuthResult.Error("No Google account available for sign-in (${e.type}). Add a Google account in Settings and try again.")
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Invalid Google ID token", e)
            GoogleAuthResult.Error("Google returned an invalid sign-in token (GoogleIdTokenParsingException). Please try again.")
        } catch (e: FirebaseNetworkException) {
            Log.w(TAG, "Network error during Firebase sign-in", e)
            GoogleAuthResult.Error("Network error (FirebaseNetworkException). Check your internet connection and try again.")
        } catch (e: IOException) {
            Log.w(TAG, "IO error during Google Sign-In", e)
            GoogleAuthResult.Error("Connection interrupted (IOException). Check your internet connection and try again.")
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuthException during sign-in: ${e.errorCode}", e)
            GoogleAuthResult.Error(mapFirebaseAuthError(e))
        } catch (e: GetCredentialException) {
            val rawMsg = e.errorMessage?.toString().orEmpty()
            Log.w(TAG, "Credential Manager error (type=${e.type}, msg=${sanitizeSafeReason(rawMsg)})", e)
            GoogleAuthResult.Error(mapCredentialErrorMessage(e.type, rawMsg))
        } catch (e: Exception) {
            val safeReason = sanitizeSafeReason(e.localizedMessage.orEmpty())
            Log.e(TAG, "Unexpected error during Google Sign-In (${e.javaClass.simpleName}): $safeReason", e)
            val detail = if (safeReason.isNotBlank()) " (${e.javaClass.simpleName}: $safeReason)" else " (${e.javaClass.simpleName})"
            GoogleAuthResult.Error("Could not complete Google Sign-In$detail. Please try again.")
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

    internal fun sanitizeSafeReason(rawMsg: String): String {
        if (rawMsg.isBlank()) return ""
        return rawMsg
            .replace(Regex("""AIza[0-9A-Za-z_\-]{10,}"""), "[redacted]")
            .replace(Regex("""eyJ[0-9A-Za-z_\-\.]{10,}"""), "[redacted]")
            .replace(Regex("""[0-9A-Za-z_\-+/=]{32,}"""), "[redacted]")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(140)
    }

    internal fun isLikelyConfigurationError(rawMsg: String): Boolean {
        if (rawMsg.isBlank()) return false
        val lower = rawMsg.lowercase()
        val keywords = listOf(
            "28444", "28436", "developer", "not set up", "not configured",
            "sha-1", "sha1", "certificate", "unauthorized", "reauth",
            "misconfig", "invalid_client", "invalid client", "developer_error",
            "matching credential", "network", "offline", "caller is not"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun buildCancellationNote(type: String, rawMsg: String): String {
        val safeMsg = sanitizeSafeReason(rawMsg)
        val codeSuffix = if (safeMsg.isNotBlank()) " [$type: $safeMsg]" else " [$type]"
        return "Sign-in closed before completing. If it dismissed right after picking an account, check that this APK's signing SHA-1 matches Firebase$codeSuffix."
    }

    internal fun mapCredentialErrorMessage(type: String, rawMsg: String): String {
        val safeMsg = sanitizeSafeReason(rawMsg)
        val lower = safeMsg.lowercase()
        return when {
            lower.contains("network") || lower.contains("offline") ->
                "Network error ($type). Check your internet connection and try again."
            lower.contains("28444") || lower.contains("developer") || lower.contains("not set up") ||
                lower.contains("sha") || lower.contains("certificate") || lower.contains("unauthorized") ||
                lower.contains("caller is not") ->
                "Google Sign-In is not configured for this APK's signing SHA-1 in Firebase ($type)."
            lower.contains("28436") || lower.contains("matching credential") ->
                "Could not verify this Google account for this app build. Check the APK SHA-1 and Firebase OAuth setup ($type)."
            safeMsg.isNotBlank() ->
                "Google Sign-In failed ($type): $safeMsg"
            else ->
                "Google Sign-In failed ($type). Ensure Google Play services is up to date and try again."
        }
    }

    internal fun mapFirebaseAuthErrorCode(errorCode: String, fallbackMessage: String? = null): String {
        val safeFallback = sanitizeSafeReason(fallbackMessage.orEmpty())
        val codeLabel = errorCode.ifBlank { "UNKNOWN" }
        return when (errorCode) {
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error ($codeLabel). Check your internet connection and try again."
            "ERROR_USER_DISABLED" ->
                "This Google account has been disabled ($codeLabel)."
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_INVALID_IDP_RESPONSE" ->
                "Google authentication token expired or was rejected ($codeLabel). Please try again."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Google Sign-In is not enabled in the Firebase project yet ($codeLabel)."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many sign-in attempts ($codeLabel). Please wait a moment and try again."
            else -> if (safeFallback.isNotBlank()) {
                "Authentication failed ($codeLabel): $safeFallback"
            } else {
                "Authentication failed ($codeLabel). Please try again."
            }
        }
    }

    private fun mapFirebaseAuthError(e: FirebaseAuthException): String {
        return mapFirebaseAuthErrorCode(e.errorCode, e.localizedMessage)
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
