package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.auth.CountryDialCode
import com.example.data.auth.OtpVerificationUtils
import com.example.data.auth.PhoneAuthUiState
import com.example.data.auth.PhoneNumberUtils
import com.example.data.auth.SupportedCountries
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.AppColors
import kotlinx.coroutines.delay

@Composable
internal fun PhoneEntryCard(
    state: PhoneAuthUiState,
    title: String = "Sign in with phone",
    subtitle: String = "Enter your mobile number to receive a 6-digit SMS verification code.",
    onSelectCountry: (CountryDialCode) -> Unit,
    onPhoneInputChange: (String) -> Unit,
    onContinue: (Context) -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showCountryPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = !state.isBusy) { onBack() }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AppColors.primary,
        unfocusedBorderColor = AppColors.borderSubtle,
        focusedTextColor = AppColors.textPrimary,
        unfocusedTextColor = AppColors.textPrimary,
        focusedLabelColor = AppColors.primary,
        unfocusedLabelColor = AppColors.textSecondary,
        cursorColor = AppColors.primary,
        focusedContainerColor = AppColors.surface.copy(alpha = 0.45f),
        unfocusedContainerColor = AppColors.surface.copy(alpha = 0.25f)
    )

    GlassSurfaceCard(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .testTag("phone_entry_screen"),
        shape = RoundedCornerShape(28.dp),
        padding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = !state.isBusy,
                    modifier = Modifier.testTag("phone_entry_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = AppColors.textPrimary
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.textSecondary
            )

            if (!state.errorMessage.isNullOrBlank()) {
                PhoneAuthErrorBanner(
                    message = state.errorMessage,
                    tag = "phone_entry_error_banner",
                    onDismiss = onDismissError
                )
            }

            // Country selector row with flag + calling code
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AppColors.surface.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, AppColors.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(enabled = !state.isBusy, role = Role.Button) { showCountryPicker = true }
                    .testTag("phone_country_selector")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = state.selectedCountry.flagEmoji,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${state.selectedCountry.name} (${state.selectedCountry.dialCode})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Choose country",
                        tint = AppColors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            OutlinedTextField(
                value = state.phoneInput,
                onValueChange = { raw ->
                    onPhoneInputChange(PhoneNumberUtils.formatLiveLocal(state.selectedCountry, raw))
                },
                enabled = !state.isBusy,
                singleLine = true,
                label = { Text("Phone number") },
                placeholder = {
                    Text(
                        text = state.selectedCountry.exampleLocal,
                        color = AppColors.textMuted
                    )
                },
                prefix = {
                    Text(
                        text = "${state.selectedCountry.dialCode} ",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = AppColors.textPrimary
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!state.isBusy) onContinue(context) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_number_input")
            )

            Text(
                text = "Standard SMS verification rates may apply. Your number is verified by Firebase Authentication.",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.textMuted
            )

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = { onContinue(context) },
                enabled = !state.isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.buttonColor,
                    contentColor = AppColors.onButton
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("phone_continue_button")
            ) {
                if (state.isSendingCode) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = AppColors.onButton
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Sending code…", style = MaterialTheme.typography.titleSmall)
                } else {
                    Text("Continue", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            selected = state.selectedCountry,
            onSelect = { country ->
                onSelectCountry(country)
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
internal fun OtpVerificationCard(
    state: PhoneAuthUiState,
    onOtpChange: (String) -> Unit,
    onVerify: (Context) -> Unit,
    onResend: (Context) -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var remainingSeconds by remember(state.canResendAtMs) {
        mutableIntStateOf(
            OtpVerificationUtils.computeResendRemainingSeconds(
                state.canResendAtMs,
                System.currentTimeMillis()
            )
        )
    }

    LaunchedEffect(state.canResendAtMs) {
        while (true) {
            val left = OtpVerificationUtils.computeResendRemainingSeconds(
                state.canResendAtMs,
                System.currentTimeMillis()
            )
            remainingSeconds = left
            if (left <= 0) break
            delay(500L)
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    BackHandler(enabled = !state.isVerifying) { onBack() }

    GlassSurfaceCard(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .testTag("otp_verification_screen"),
        shape = RoundedCornerShape(28.dp),
        padding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = !state.isVerifying,
                    modifier = Modifier.testTag("otp_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = AppColors.textPrimary
                    )
                }
                Text(
                    text = "Verify phone number",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Enter the 6-digit code sent to ${state.formattedPhone.ifBlank { state.e164Phone }}.",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.textSecondary
            )

            if (!state.errorMessage.isNullOrBlank()) {
                PhoneAuthErrorBanner(
                    message = state.errorMessage,
                    tag = "otp_error_banner",
                    onDismiss = onDismissError
                )
            } else if (!state.statusMessage.isNullOrBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textMuted,
                    modifier = Modifier.testTag("otp_status_message")
                )
            }

            // Single real BasicTextField rendered as 6 crisp frosted boxes so paste & SMS autofill work naturally.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !state.isVerifying) {
                        runCatching { focusRequester.requestFocus() }
                    },
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = state.otpCode,
                    onValueChange = { raw ->
                        onOtpChange(OtpVerificationUtils.sanitizeOtpInput(raw))
                    },
                    enabled = !state.isVerifying && !state.isResending,
                    singleLine = true,
                    cursorBrush = SolidColor(AppColors.primary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (OtpVerificationUtils.isValidOtp(state.otpCode) && !state.isBusy) {
                                onVerify(context)
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("otp_code_input"),
                    decorationBox = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (index in 0 until OtpVerificationUtils.OTP_LENGTH) {
                                val digit = state.otpCode.getOrNull(index)?.toString().orEmpty()
                                val isActive = state.otpCode.length == index ||
                                    (index == OtpVerificationUtils.OTP_LENGTH - 1 && state.otpCode.length == OtpVerificationUtils.OTP_LENGTH)
                                val borderColor = when {
                                    !state.errorMessage.isNullOrBlank() -> AppColors.inkPink.copy(alpha = 0.65f)
                                    isActive -> AppColors.primary
                                    digit.isNotEmpty() -> AppColors.primary.copy(alpha = 0.45f)
                                    else -> AppColors.borderSubtle
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = AppColors.surface.copy(alpha = if (digit.isNotEmpty()) 0.72f else 0.35f),
                                    border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = digit,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = AppColors.textPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = { onVerify(context) },
                enabled = !state.isBusy && OtpVerificationUtils.isValidOtp(state.otpCode) && !state.sessionExpired,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.buttonColor,
                    contentColor = AppColors.onButton
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("otp_verify_button")
            ) {
                if (state.isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = AppColors.onButton
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (state.autoVerified) "Auto-verifying…" else "Verifying…",
                        style = MaterialTheme.typography.titleSmall
                    )
                } else {
                    Text("Verify", style = MaterialTheme.typography.titleSmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onResend(context) },
                    enabled = !state.isBusy && remainingSeconds == 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("otp_resend_button")
                ) {
                    when {
                        state.isResending -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Sending new code…",
                                style = MaterialTheme.typography.labelLarge,
                                color = AppColors.textSecondary
                            )
                        }
                        remainingSeconds > 0 -> Text(
                            text = "Resend code in ${remainingSeconds}s",
                            style = MaterialTheme.typography.labelLarge,
                            color = AppColors.textMuted
                        )
                        else -> Text(
                            text = "Resend code",
                            style = MaterialTheme.typography.labelLarge,
                            color = AppColors.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneAuthErrorBanner(
    message: String,
    tag: String,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
        border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Verification error",
                tint = AppColors.inkPink,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = AppColors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CountryPickerDialog(
    selected: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) SupportedCountries.ALL
        else SupportedCountries.ALL.filter {
            it.name.lowercase().contains(clean) ||
                it.dialCode.contains(clean) ||
                it.iso.lowercase().contains(clean)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassSurfaceCard(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .testTag("country_picker_dialog"),
            shape = RoundedCornerShape(24.dp),
            padding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select country",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AppColors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = AppColors.textSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search country or code", color = AppColors.textMuted) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = AppColors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AppColors.primary,
                        unfocusedBorderColor = AppColors.borderSubtle,
                        focusedTextColor = AppColors.textPrimary,
                        unfocusedTextColor = AppColors.textPrimary,
                        cursorColor = AppColors.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_picker_search")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.iso }) { country ->
                        val isSelected = country.iso == selected.iso
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .background(
                                    color = if (isSelected) AppColors.primary.copy(alpha = 0.14f) else AppColors.surface.copy(alpha = 0.0f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelect(country) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("country_option_${country.iso}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(country.flagEmoji, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = country.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppColors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = country.dialCode,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = AppColors.textSecondary
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = AppColors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
