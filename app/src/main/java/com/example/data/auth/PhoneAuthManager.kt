package com.example.data.auth

import android.content.Context
import android.util.Log
import com.example.data.auth.GoogleAuthManager.findActivity
import com.example.data.auth.GoogleAuthManager.toGoogleAccountInfo
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface PhoneSignInResult {
    data class Success(val account: GoogleAccountInfo) : PhoneSignInResult
    data class Error(val message: String, val isSessionExpired: Boolean = false) : PhoneSignInResult
}

interface PhoneVerificationCallback {
    fun onCodeSent(verificationId: String, autoRetrievalTimeoutSec: Long)
    fun onAutoVerificationCompleted(credential: PhoneAuthCredential, smsCode: String?)
    fun onVerificationFailed(errorMessage: String)
    fun onAutoRetrievalTimeout(verificationId: String)
}

/**
 * Real Firebase Phone Authentication manager.
 *
 * Uses Firebase's PhoneAuthProvider with Android Play Integrity / reCAPTCHA verification,
 * automatic SMS retrieval when supported by Google Play services, ForceResendingToken for
 * safe resend, and explicit `linkWithCredential` ONLY when a signed-in user chooses to link
 * a verified phone number from Profile. Never logs OTP codes or full phone numbers.
 */
object PhoneAuthManager {

    private const val TAG = "PhoneAuthManager"
    const val TIMEOUT_SECONDS = 60L

    // In-memory only — never persisted to SharedPreferences or Room.
    @Volatile
    private var lastResendingToken: PhoneAuthProvider.ForceResendingToken? = null

    fun clearSessionToken() {
        lastResendingToken = null
    }

    fun startVerification(
        context: Context,
        e164Phone: String,
        isResend: Boolean,
        callback: PhoneVerificationCallback
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            callback.onVerificationFailed("Unable to start phone verification from this screen (missing Activity context).")
            return
        }
        val auth = GoogleAuthManager.getFirebaseAuthOrNull(activity)
        if (auth == null) {
            callback.onVerificationFailed("Firebase Authentication is unavailable right now.")
            return
        }
        if (!GoogleAuthManager.hasActiveNetwork(activity)) {
            callback.onVerificationFailed("No internet connection. Connect to the internet to receive a verification SMS.")
            return
        }

        val firebaseCallbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Log.i(TAG, "Phone verification completed automatically by Play Services")
                callback.onAutoVerificationCompleted(credential, credential.smsCode)
            }

            override fun onVerificationFailed(exception: FirebaseException) {
                val message = mapVerificationException(exception)
                Log.w(TAG, "Phone verification failed (${exception.javaClass.simpleName})")
                callback.onVerificationFailed(message)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                Log.i(TAG, "SMS verification code requested successfully")
                lastResendingToken = token
                callback.onCodeSent(verificationId, TIMEOUT_SECONDS)
            }

            override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                Log.i(TAG, "SMS auto-retrieval timed out; manual entry remains available")
                callback.onAutoRetrievalTimeout(verificationId)
            }
        }

        try {
            val builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(e164Phone)
                .setTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(firebaseCallbacks)

            if (isResend) {
                lastResendingToken?.let { builder.setForceResendingToken(it) }
            }
            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to invoke verifyPhoneNumber (${e.javaClass.simpleName})")
            callback.onVerificationFailed(mapVerificationException(e))
        }
    }

    suspend fun completeWithOtpCode(
        context: Context,
        verificationId: String,
        otpCode: String,
        linkToCurrentUser: Boolean
    ): PhoneSignInResult {
        if (verificationId.isBlank()) {
            return PhoneSignInResult.Error(
                message = "Verification session is missing or expired. Request a new code.",
                isSessionExpired = true
            )
        }
        val cleanOtp = OtpVerificationUtils.sanitizeOtpInput(otpCode)
        if (!OtpVerificationUtils.isValidOtp(cleanOtp)) {
            return PhoneSignInResult.Error("Enter the 6-digit verification code sent to your phone.")
        }
        val credential = try {
            PhoneAuthProvider.getCredential(verificationId, cleanOtp)
        } catch (e: Exception) {
            return PhoneSignInResult.Error(mapVerificationException(e))
        }
        return completeWithCredential(
            context = context,
            credential = credential,
            linkToCurrentUser = linkToCurrentUser
        )
    }

    suspend fun completeWithCredential(
        context: Context,
        credential: PhoneAuthCredential,
        linkToCurrentUser: Boolean
    ): PhoneSignInResult {
        val auth = GoogleAuthManager.getFirebaseAuthOrNull(context)
            ?: return PhoneSignInResult.Error("Firebase Authentication is unavailable right now.")
        return try {
            val authResult: AuthResult = if (linkToCurrentUser) {
                val currentUser = auth.currentUser
                    ?: return PhoneSignInResult.Error("Sign in to your account first before linking a phone number.")
                currentUser.linkWithCredential(credential).awaitResult()
            } else {
                auth.signInWithCredential(credential).awaitResult()
            }
            clearSessionToken()
            val account = authResult.user.toGoogleAccountInfo()
                ?: return PhoneSignInResult.Error("Verified, but could not load your account profile.")
            PhoneSignInResult.Success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val expired = e is FirebaseAuthException && e.errorCode == "ERROR_SESSION_EXPIRED"
            PhoneSignInResult.Error(
                message = mapVerificationException(e),
                isSessionExpired = expired
            )
        }
    }

    internal fun mapVerificationException(e: Exception): String {
        return when (e) {
            is FirebaseTooManyRequestsException ->
                OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_QUOTA_EXCEEDED", e.localizedMessage)
            is FirebaseAuthMissingActivityForRecaptchaException ->
                "Unable to open reCAPTCHA verification on this screen. Return to the app and try again."
            is FirebaseNetworkException, is IOException ->
                OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_NETWORK_REQUEST_FAILED", e.localizedMessage)
            is FirebaseAuthUserCollisionException ->
                OtpVerificationUtils.mapPhoneAuthErrorCode(
                    e.errorCode.ifBlank { "ERROR_CREDENTIAL_ALREADY_IN_USE" },
                    e.localizedMessage
                )
            is FirebaseAuthInvalidCredentialsException ->
                OtpVerificationUtils.mapPhoneAuthErrorCode(
                    e.errorCode.ifBlank { "ERROR_INVALID_VERIFICATION_CODE" },
                    e.localizedMessage
                )
            is FirebaseAuthException ->
                OtpVerificationUtils.mapPhoneAuthErrorCode(e.errorCode, e.localizedMessage)
            else -> {
                val safe = GoogleAuthManager.sanitizeSafeReason(e.localizedMessage.orEmpty())
                val lower = safe.lowercase()
                when {
                    lower.contains("quota") ->
                        OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_QUOTA_EXCEEDED")
                    lower.contains("recaptcha") || lower.contains("play integrity") || lower.contains("app identifier") ->
                        OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_MISSING_CLIENT_IDENTIFIER", safe)
                    lower.contains("not authorized") ->
                        OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_APP_NOT_AUTHORIZED", safe)
                    safe.isNotBlank() ->
                        "Phone verification failed: $safe"
                    else ->
                        "Could not complete phone verification. Please try again."
                }
            }
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
        addOnFailureListener { exception -> if (cont.isActive) cont.resumeWithException(exception) }
        addOnCanceledListener { if (cont.isActive) cont.cancel() }
    }
}
