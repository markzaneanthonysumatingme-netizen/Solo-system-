package com.example.data.auth

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class AuthScreenStep {
    CHOICE,
    EMAIL
}

data class EmailAuthUiState(
    val email: String = "",
    val password: String = "",
    val isCreateMode: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

sealed interface EmailAuthResult {
    data class Success(val account: GoogleAccountInfo) : EmailAuthResult
    data class Error(val message: String) : EmailAuthResult
}

/**
 * Firebase Email/Password authentication manager sharing the existing FirebaseAuth instance
 * and UID-scoped cloud sync architecture.
 */
object EmailAuthManager {

    private const val TAG = "EmailAuthManager"
    private val EMAIL_REGEX = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

    fun validateCredentials(email: String, password: String, isCreateMode: Boolean): String? {
        val cleanEmail = email.trim()
        return when {
            cleanEmail.isBlank() -> "Enter your email address."
            !EMAIL_REGEX.matches(cleanEmail) -> "Enter a valid email address."
            password.isBlank() -> "Enter your password."
            isCreateMode && password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }
    }

    fun validateEmailOnly(email: String): String? {
        val cleanEmail = email.trim()
        return when {
            cleanEmail.isBlank() -> "Enter your email address first."
            !EMAIL_REGEX.matches(cleanEmail) -> "Enter a valid email address."
            else -> null
        }
    }

    suspend fun signIn(context: Context, email: String, password: String): EmailAuthResult {
        validateCredentials(email, password, isCreateMode = false)?.let {
            return EmailAuthResult.Error(it)
        }
        val auth = GoogleAuthManager.getFirebaseAuthOrNull(context)
            ?: return EmailAuthResult.Error("Firebase Authentication is unavailable right now.")
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).awaitResult()
            val account = result.user.toAccount()
                ?: return EmailAuthResult.Error("Signed in, but could not load account details.")
            EmailAuthResult.Success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EmailAuthResult.Error(mapException(e))
        }
    }

    suspend fun createAccount(context: Context, email: String, password: String): EmailAuthResult {
        validateCredentials(email, password, isCreateMode = true)?.let {
            return EmailAuthResult.Error(it)
        }
        val auth = GoogleAuthManager.getFirebaseAuthOrNull(context)
            ?: return EmailAuthResult.Error("Firebase Authentication is unavailable right now.")
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).awaitResult()
            val account = result.user.toAccount()
                ?: return EmailAuthResult.Error("Account created, but could not load account details.")
            EmailAuthResult.Success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EmailAuthResult.Error(mapException(e))
        }
    }

    suspend fun sendPasswordReset(context: Context, email: String): EmailAuthResult {
        validateEmailOnly(email)?.let { return EmailAuthResult.Error(it) }
        val auth = GoogleAuthManager.getFirebaseAuthOrNull(context)
            ?: return EmailAuthResult.Error("Firebase Authentication is unavailable right now.")
        return try {
            auth.sendPasswordResetEmail(email.trim()).awaitResult()
            EmailAuthResult.Success(GoogleAccountInfo(uid = "", displayName = "", email = email.trim()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EmailAuthResult.Error(mapException(e))
        }
    }

    private fun com.google.firebase.auth.FirebaseUser?.toAccount(): GoogleAccountInfo? {
        return with(GoogleAuthManager) { this@toAccount.toGoogleAccountInfo() }
    }

    private fun mapException(e: Exception): String {
        Log.w(TAG, "Email auth error (${e.javaClass.simpleName})")
        return when (e) {
            is FirebaseNetworkException, is IOException ->
                "Network error. Check your internet connection and try again."
            is FirebaseAuthWeakPasswordException ->
                "Password must be at least 6 characters."
            is FirebaseAuthUserCollisionException ->
                "An account with this email already exists. Try signing in instead, or use your original sign-in method (such as Google)."
            is FirebaseAuthInvalidUserException ->
                "No account found for this email address."
            is FirebaseAuthInvalidCredentialsException ->
                "Email or password is incorrect. Check your details and try again."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Email/password sign-in is not enabled in Firebase Console."
                "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Email or password is incorrect."
                "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Try signing in instead."
                "ERROR_USER_DISABLED" -> "This account has been disabled."
                else -> "Could not sign in with email (${e.errorCode})."
            }
            else -> "Could not complete email sign-in. Please try again."
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
        addOnFailureListener { exception -> if (cont.isActive) cont.resumeWithException(exception) }
        addOnCanceledListener { if (cont.isActive) cont.cancel() }
    }
}
