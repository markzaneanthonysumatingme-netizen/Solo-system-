package com.example

import com.example.data.auth.GoogleAuthManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthDiagnosticsTest {

    @Test
    fun sanitizeSafeReason_redactsKeysAndTokens() {
        val fakeKey = "AIzaSyExampleKey1234567890abcd"
        val fakeJwt = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NTYifQ.sig1234567890"
        val raw = "Failed with $fakeKey and $fakeJwt"
        val sanitized = GoogleAuthManager.sanitizeSafeReason(raw)
        assertFalse(sanitized.contains("AIzaSy"))
        assertFalse(sanitized.contains("eyJhbGci"))
        assertTrue(sanitized.contains("[redacted]"))
    }

    @Test
    fun isLikelyConfigurationError_detectsDeveloperAndShaErrors() {
        assertTrue(GoogleAuthManager.isLikelyConfigurationError("[28444] Developer console is not set up correctly."))
        assertTrue(GoogleAuthManager.isLikelyConfigurationError("[28436] Cannot find a matching credential."))
        assertTrue(GoogleAuthManager.isLikelyConfigurationError("SHA-1 certificate mismatch"))
        assertFalse(GoogleAuthManager.isLikelyConfigurationError("activity is cancelled by the user."))
        assertFalse(GoogleAuthManager.isLikelyConfigurationError(""))
    }

    @Test
    fun mapCredentialErrorMessage_includesSafeTypeAndGuidance() {
        val msg = GoogleAuthManager.mapCredentialErrorMessage(
            type = "TYPE_GET_CREDENTIAL_CANCELED",
            rawMsg = "[28444] Developer console is not set up correctly."
        )
        assertTrue(msg.contains("SHA-1"))
        assertTrue(msg.contains("TYPE_GET_CREDENTIAL_CANCELED"))
    }

    @Test
    fun buildCancellationNote_includesSafeTypeAndShaHint() {
        val note = GoogleAuthManager.buildCancellationNote(
            type = "TYPE_GET_CREDENTIAL_CANCELED",
            rawMsg = "activity is cancelled by the user."
        )
        assertTrue(note.contains("SHA-1"))
        assertTrue(note.contains("TYPE_GET_CREDENTIAL_CANCELED"))
        assertTrue(note.contains("activity is cancelled by the user."))
    }

    @Test
    fun mapFirebaseAuthErrorCode_includesErrorCode() {
        val disabled = GoogleAuthManager.mapFirebaseAuthErrorCode("ERROR_OPERATION_NOT_ALLOWED")
        assertTrue(disabled.contains("ERROR_OPERATION_NOT_ALLOWED"))
        assertTrue(disabled.contains("not enabled"))

        val invalid = GoogleAuthManager.mapFirebaseAuthErrorCode("ERROR_INVALID_CREDENTIAL")
        assertTrue(invalid.contains("ERROR_INVALID_CREDENTIAL"))

        val unknown = GoogleAuthManager.mapFirebaseAuthErrorCode("ERROR_CUSTOM", "Unexpected backend issue")
        assertEquals("Authentication failed (ERROR_CUSTOM): Unexpected backend issue", unknown)
    }
}
