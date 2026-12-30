package com.example

import com.example.data.auth.EmailAuthManager
import com.example.data.auth.OtpVerificationUtils
import com.example.data.auth.PhoneNumberUtils
import com.example.data.auth.SupportedCountries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAuthLogicTest {

    private val ph = SupportedCountries.PHILIPPINES
    private val us = SupportedCountries.ALL.first { it.iso == "US" }
    private val sg = SupportedCountries.ALL.first { it.iso == "SG" }
    private val jp = SupportedCountries.ALL.first { it.iso == "JP" }

    @Test
    fun defaultCountry_isPhilippinesPlus63() {
        assertEquals("PH", SupportedCountries.DEFAULT.iso)
        assertEquals("+63", SupportedCountries.DEFAULT.dialCode)
        assertEquals("Philippines", SupportedCountries.DEFAULT.name)
    }

    @Test
    fun philippinesValidation_formatsLeadingZeroAndPastedInternational() {
        val standard = PhoneNumberUtils.validate(ph, "917 123 4567")
        assertTrue(standard.isValid)
        assertEquals("+639171234567", standard.e164)
        assertEquals("+63 917 123 4567", standard.formattedDisplay)

        val withLeadingZero = PhoneNumberUtils.validate(ph, "0917-123-4567")
        assertTrue(withLeadingZero.isValid)
        assertEquals("+639171234567", withLeadingZero.e164)

        val pastedE164 = PhoneNumberUtils.validate(ph, "+639171234567")
        assertTrue(pastedE164.isValid)
        assertEquals("+639171234567", pastedE164.e164)

        val pasted00 = PhoneNumberUtils.validate(ph, "0063 917 123 4567")
        assertTrue(pasted00.isValid)
        assertEquals("+639171234567", pasted00.e164)
    }

    @Test
    fun philippinesValidation_rejectsInvalidNumbers() {
        assertFalse(PhoneNumberUtils.validate(ph, "").isValid)
        assertFalse(PhoneNumberUtils.validate(ph, "abc-def").isValid)
        assertFalse(PhoneNumberUtils.validate(ph, "8171234567").isValid)
        assertFalse(PhoneNumberUtils.validate(ph, "91712345").isValid)
        assertFalse(PhoneNumberUtils.validate(ph, "917123456789").isValid)
    }

    @Test
    fun otherCountriesValidation_convertsToValidE164() {
        val usResult = PhoneNumberUtils.validate(us, "(415) 555-0199")
        assertTrue(usResult.isValid)
        assertEquals("+14155550199", usResult.e164)

        val sgResult = PhoneNumberUtils.validate(sg, "8123 4567")
        assertTrue(sgResult.isValid)
        assertEquals("+6581234567", sgResult.e164)

        val jpResult = PhoneNumberUtils.validate(jp, "090 1234 5678")
        assertTrue(jpResult.isValid)
        assertEquals("+819012345678", jpResult.e164)
    }

    @Test
    fun liveLocalFormatting_groupsDigitsCleanly() {
        assertEquals("917 123 4567", PhoneNumberUtils.formatLiveLocal(ph, "09171234567"))
        assertEquals("917 123", PhoneNumberUtils.formatLiveLocal(ph, "917123"))
        assertEquals("917 123 4567", PhoneNumberUtils.formatLiveLocal(ph, "91712345679999"))
    }

    @Test
    fun otpUtils_sanitizesValidatesAndCalculatesCountdown() {
        assertEquals("123456", OtpVerificationUtils.sanitizeOtpInput("12-34 5678"))
        assertEquals("42", OtpVerificationUtils.sanitizeOtpInput("a4b2c"))
        assertTrue(OtpVerificationUtils.isValidOtp("123456"))
        assertFalse(OtpVerificationUtils.isValidOtp("12345"))
        assertFalse(OtpVerificationUtils.isValidOtp("12345a"))

        assertEquals(60, OtpVerificationUtils.computeResendRemainingSeconds(60_000L, 0L))
        assertEquals(1, OtpVerificationUtils.computeResendRemainingSeconds(1_001L, 1_000L))
        assertEquals(0, OtpVerificationUtils.computeResendRemainingSeconds(5_000L, 5_000L))
        assertEquals(0, OtpVerificationUtils.computeResendRemainingSeconds(4_000L, 5_000L))
    }

    @Test
    fun phoneErrorMapping_handlesIncorrectExpiredQuotaAndLinkingConflicts() {
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_INVALID_VERIFICATION_CODE")
                .contains("Incorrect", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_SESSION_EXPIRED")
                .contains("expired", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_QUOTA_EXCEEDED")
                .contains("quota", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_TOO_MANY_REQUESTS")
                .contains("Too many", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_APP_NOT_AUTHORIZED")
                .contains("SHA-1", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_CREDENTIAL_ALREADY_IN_USE")
                .contains("never merged", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL")
                .contains("original method", ignoreCase = true)
        )
        assertTrue(
            OtpVerificationUtils.mapPhoneAuthErrorCode("ERROR_NETWORK_REQUEST_FAILED")
                .contains("Network", ignoreCase = true)
        )
    }

    @Test
    fun emailValidation_checksEmailAndPasswordRules() {
        assertNotNull(EmailAuthManager.validateCredentials("", "secret123", isCreateMode = false))
        assertNotNull(EmailAuthManager.validateCredentials("not-an-email", "secret123", isCreateMode = false))
        assertNotNull(EmailAuthManager.validateCredentials("user@example.com", "", isCreateMode = false))
        assertNotNull(EmailAuthManager.validateCredentials("user@example.com", "12345", isCreateMode = true))
        assertNull(EmailAuthManager.validateCredentials("user@example.com", "123456", isCreateMode = true))
        assertNull(EmailAuthManager.validateCredentials("user@example.com", "pw", isCreateMode = false))
        assertNull(EmailAuthManager.validateEmailOnly("user@example.com"))
    }
}
