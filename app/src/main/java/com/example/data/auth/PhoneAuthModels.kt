package com.example.data.auth

/**
 * Auth sub-screen step inside the unified sign-in flow.
 */
enum class AuthScreenStep {
    CHOICE,
    EMAIL,
    PHONE_ENTRY,
    PHONE_OTP
}

data class CountryDialCode(
    val iso: String,
    val name: String,
    val dialCode: String,
    val flagEmoji: String,
    val minNationalDigits: Int,
    val maxNationalDigits: Int,
    val exampleLocal: String,
    val stripLeadingZero: Boolean = true
)

data class PhoneValidationResult(
    val isValid: Boolean,
    val e164: String = "",
    val formattedDisplay: String = "",
    val errorMessage: String? = null
)

data class PhoneAuthUiState(
    val selectedCountry: CountryDialCode = SupportedCountries.DEFAULT,
    val phoneInput: String = "",
    val formattedPhone: String = "",
    val e164Phone: String = "",
    val verificationId: String = "",
    val otpCode: String = "",
    val autoVerified: Boolean = false,
    val isSendingCode: Boolean = false,
    val isVerifying: Boolean = false,
    val isResending: Boolean = false,
    val canResendAtMs: Long = 0L,
    val isLinkingMode: Boolean = false,
    val sessionExpired: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val isBusy: Boolean
        get() = isSendingCode || isVerifying || isResending
}

data class EmailAuthUiState(
    val email: String = "",
    val password: String = "",
    val isCreateMode: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

object SupportedCountries {
    val PHILIPPINES = CountryDialCode(
        iso = "PH",
        name = "Philippines",
        dialCode = "+63",
        flagEmoji = "\uD83C\uDDF5\uD83C\uDDED",
        minNationalDigits = 10,
        maxNationalDigits = 10,
        exampleLocal = "917 123 4567"
    )

    val DEFAULT: CountryDialCode = PHILIPPINES

    val ALL: List<CountryDialCode> = listOf(
        PHILIPPINES,
        CountryDialCode("US", "United States", "+1", "\uD83C\uDDFA\uD83C\uDDF8", 10, 10, "555 234 5678", stripLeadingZero = false),
        CountryDialCode("CA", "Canada", "+1", "\uD83C\uDDE8\uD83C\uDDE6", 10, 10, "416 555 0198", stripLeadingZero = false),
        CountryDialCode("GB", "United Kingdom", "+44", "\uD83C\uDDEC\uD83C\uDDE7", 10, 10, "7700 900123"),
        CountryDialCode("AU", "Australia", "+61", "\uD83C\uDDE6\uD83C\uDDFA", 9, 9, "412 345 678"),
        CountryDialCode("NZ", "New Zealand", "+64", "\uD83C\uDDF3\uD83C\uDDFF", 8, 10, "21 123 4567"),
        CountryDialCode("SG", "Singapore", "+65", "\uD83C\uDDF8\uD83C\uDDEC", 8, 8, "8123 4567", stripLeadingZero = false),
        CountryDialCode("JP", "Japan", "+81", "\uD83C\uDDEF\uD83C\uDDF5", 10, 10, "90 1234 5678"),
        CountryDialCode("KR", "South Korea", "+82", "\uD83C\uDDF0\uD83C\uDDF7", 9, 10, "10 1234 5678"),
        CountryDialCode("HK", "Hong Kong", "+852", "\uD83C\uDDED\uD83C\uDDF0", 8, 8, "5123 4567", stripLeadingZero = false),
        CountryDialCode("TW", "Taiwan", "+886", "\uD83C\uDDF9\uD83C\uDDFC", 9, 9, "912 345 678"),
        CountryDialCode("MY", "Malaysia", "+60", "\uD83C\uDDF2\uD83C\uDDFE", 9, 10, "12 345 6789"),
        CountryDialCode("ID", "Indonesia", "+62", "\uD83C\uDDEE\uD83C\uDDE9", 9, 12, "812 3456 7890"),
        CountryDialCode("TH", "Thailand", "+66", "\uD83C\uDDF9\uD83C\uDDED", 9, 9, "81 234 5678"),
        CountryDialCode("VN", "Vietnam", "+84", "\uD83C\uDDFB\uD83C\uDDF3", 9, 10, "91 234 5678"),
        CountryDialCode("IN", "India", "+91", "\uD83C\uDDEE\uD83C\uDDF3", 10, 10, "98765 43210"),
        CountryDialCode("AE", "United Arab Emirates", "+971", "\uD83C\uDDE6\uD83C\uDDEA", 9, 9, "50 123 4567"),
        CountryDialCode("SA", "Saudi Arabia", "+966", "\uD83C\uDDF8\uD83C\uDDE6", 9, 9, "50 123 4567"),
        CountryDialCode("QA", "Qatar", "+974", "\uD83C\uDDF6\uD83C\uDDE6", 8, 8, "5512 3456", stripLeadingZero = false),
        CountryDialCode("DE", "Germany", "+49", "\uD83C\uDDE9\uD83C\uDDEA", 10, 11, "151 23456789"),
        CountryDialCode("FR", "France", "+33", "\uD83C\uDDEB\uD83C\uDDF7", 9, 9, "6 12 34 56 78"),
        CountryDialCode("IT", "Italy", "+39", "\uD83C\uDDEE\uD83C\uDDF9", 9, 10, "312 345 6789", stripLeadingZero = false),
        CountryDialCode("ES", "Spain", "+34", "\uD83C\uDDEA\uD83C\uDDF8", 9, 9, "612 345 678", stripLeadingZero = false),
        CountryDialCode("NL", "Netherlands", "+31", "\uD83C\uDDF3\uD83C\uDDF1", 9, 9, "6 12345678"),
        CountryDialCode("BR", "Brazil", "+55", "\uD83C\uDDE7\uD83C\uDDF7", 10, 11, "11 91234 5678", stripLeadingZero = false),
        CountryDialCode("MX", "Mexico", "+52", "\uD83C\uDDF2\uD83C\uDDFD", 10, 10, "55 1234 5678", stripLeadingZero = false)
    )
}

object PhoneNumberUtils {

    fun digitsOnly(raw: String): String = raw.filter { it in '0'..'9' }

    fun normalizeNationalDigits(country: CountryDialCode, rawInput: String): String {
        val trimmed = rawInput.trim()
        val dialDigits = digitsOnly(country.dialCode)
        var digits = digitsOnly(trimmed)

        // Handle pasted full international numbers like "+639171234567" or "00639171234567".
        if (trimmed.startsWith("+") && digits.startsWith(dialDigits)) {
            digits = digits.removePrefix(dialDigits)
        } else if (trimmed.startsWith("00") && digits.removePrefix("00").startsWith(dialDigits)) {
            digits = digits.removePrefix("00").removePrefix(dialDigits)
        } else if (digits.length > country.maxNationalDigits && digits.startsWith(dialDigits)) {
            digits = digits.removePrefix(dialDigits)
        }

        if (country.stripLeadingZero && digits.startsWith("0")) {
            digits = digits.trimStart('0')
        }
        return digits
    }

    fun validate(country: CountryDialCode, rawInput: String): PhoneValidationResult {
        if (rawInput.isBlank()) {
            return PhoneValidationResult(
                isValid = false,
                errorMessage = "Enter your mobile phone number."
            )
        }
        val nationalDigits = normalizeNationalDigits(country, rawInput)
        if (nationalDigits.isEmpty()) {
            return PhoneValidationResult(
                isValid = false,
                errorMessage = "Enter digits only for your phone number."
            )
        }
        if (country.iso == "PH" && !nationalDigits.startsWith("9")) {
            return PhoneValidationResult(
                isValid = false,
                errorMessage = "Philippine mobile numbers start with 9 (e.g., 917 123 4567)."
            )
        }
        if (nationalDigits.length < country.minNationalDigits || nationalDigits.length > country.maxNationalDigits) {
            val expected = if (country.minNationalDigits == country.maxNationalDigits) {
                "${country.minNationalDigits} digits"
            } else {
                "${country.minNationalDigits}–${country.maxNationalDigits} digits"
            }
            return PhoneValidationResult(
                isValid = false,
                errorMessage = "Enter a valid ${country.name} phone number ($expected, e.g., ${country.exampleLocal})."
            )
        }
        val e164 = "${country.dialCode}$nationalDigits"
        if (e164.length !in 8..16) {
            return PhoneValidationResult(
                isValid = false,
                errorMessage = "Phone number format is invalid. Check your country code and number."
            )
        }
        return PhoneValidationResult(
            isValid = true,
            e164 = e164,
            formattedDisplay = formatDisplay(country, nationalDigits)
        )
    }

    fun formatDisplay(country: CountryDialCode, nationalDigits: String): String {
        val grouped = when {
            country.iso == "PH" && nationalDigits.length == 10 ->
                "${nationalDigits.substring(0, 3)} ${nationalDigits.substring(3, 6)} ${nationalDigits.substring(6)}"
            (country.iso == "US" || country.iso == "CA") && nationalDigits.length == 10 ->
                "${nationalDigits.substring(0, 3)} ${nationalDigits.substring(3, 6)} ${nationalDigits.substring(6)}"
            nationalDigits.length >= 8 -> nationalDigits.chunked(3).joinToString(" ")
            else -> nationalDigits
        }
        return "${country.dialCode} $grouped"
    }

    fun formatLiveLocal(country: CountryDialCode, rawInput: String): String {
        val digits = normalizeNationalDigits(country, rawInput).take(country.maxNationalDigits)
        return when {
            digits.isEmpty() -> ""
            country.iso == "PH" -> buildString {
                for (i in digits.indices) {
                    if (i == 3 || i == 6) append(' ')
                    append(digits[i])
                }
            }
            country.iso == "US" || country.iso == "CA" -> buildString {
                for (i in digits.indices) {
                    if (i == 3 || i == 6) append(' ')
                    append(digits[i])
                }
            }
            else -> digits
        }
    }
}

object OtpVerificationUtils {
    const val OTP_LENGTH = 6
    const val RESEND_COOLDOWN_SECONDS = 60L

    fun sanitizeOtpInput(raw: String): String =
        raw.filter { it in '0'..'9' }.take(OTP_LENGTH)

    fun isValidOtp(code: String): Boolean =
        code.length == OTP_LENGTH && code.all { it in '0'..'9' }

    fun computeResendRemainingSeconds(canResendAtMs: Long, nowMs: Long): Int {
        if (canResendAtMs <= nowMs) return 0
        val diffMs = canResendAtMs - nowMs
        return ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    fun mapPhoneAuthErrorCode(errorCode: String, fallbackMessage: String? = null): String {
        val safeFallback = GoogleAuthManager.sanitizeSafeReason(fallbackMessage.orEmpty())
        val code = errorCode.ifBlank { "UNKNOWN" }
        return when (code) {
            "ERROR_INVALID_PHONE_NUMBER" ->
                "Please enter a valid phone number including the right country code."
            "ERROR_INVALID_VERIFICATION_CODE" ->
                "Incorrect 6-digit verification code. Double-check your SMS and try again."
            "ERROR_SESSION_EXPIRED" ->
                "This verification code has expired. Tap Resend code to request a new SMS."
            "ERROR_MISSING_VERIFICATION_CODE",
            "ERROR_MISSING_VERIFICATION_ID" ->
                "Verification session is missing. Go back and request a new code."
            "ERROR_QUOTA_EXCEEDED" ->
                "SMS verification quota has been temporarily reached. Please try again later."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many SMS requests from this device or number. Wait a few minutes and try again."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                "Phone sign-in is not enabled in Firebase Console (check SMS region policy too)."
            "ERROR_APP_NOT_AUTHORIZED" ->
                "This app build is not authorized for Phone Authentication. Confirm its SHA-1 and SHA-256 are added in Firebase Console."
            "ERROR_MISSING_CLIENT_IDENTIFIER",
            "ERROR_CAPTCHA_CHECK_FAILED",
            "ERROR_INVALID_APP_CREDENTIAL" ->
                "App verification (Play Integrity / reCAPTCHA) failed. Confirm Google Play services is updated and this build's SHA-1/SHA-256 are saved in Firebase."
            "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                "This phone number is already linked to another System account. Sign in to that account separately — accounts are never merged automatically."
            "ERROR_PROVIDER_ALREADY_LINKED" ->
                "A phone number is already linked to this account."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "An account already exists with a different sign-in method. Sign in with your original method first, then link your phone from Profile."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error. Check your internet connection and try again."
            "ERROR_USER_DISABLED" ->
                "This account has been disabled."
            else -> if (safeFallback.isNotBlank()) {
                "Phone verification failed ($code): $safeFallback"
            } else {
                "Phone verification failed ($code). Please try again."
            }
        }
    }
}
