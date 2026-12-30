package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.auth.AuthScreenStep
import com.example.data.auth.CountryDialCode
import com.example.data.auth.EmailAuthUiState
import com.example.data.auth.GoogleAuthManager
import com.example.data.auth.GoogleAuthUiState
import com.example.data.auth.PhoneAuthUiState
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.AppColors

/**
 * Unified dark frosted-glass authentication screen supporting Google, Email/Password,
 * and Phone Number (SMS OTP) authentication via Firebase Authentication.
 */
@Composable
fun AuthScreen(
    authState: GoogleAuthUiState,
    step: AuthScreenStep,
    emailState: EmailAuthUiState,
    phoneState: PhoneAuthUiState,
    onContinueWithGoogle: (Context) -> Unit,
    onOpenEmailAuth: () -> Unit,
    onOpenPhoneAuth: () -> Unit,
    onBackToChoice: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleEmailMode: () -> Unit,
    onSubmitEmailAuth: (Context) -> Unit,
    onResetEmailPassword: (Context) -> Unit,
    onDismissEmailMessage: () -> Unit,
    onSelectCountry: (CountryDialCode) -> Unit,
    onPhoneInputChange: (String) -> Unit,
    onSendPhoneOtp: (Context) -> Unit,
    onOtpChange: (String) -> Unit,
    onVerifyPhoneOtp: (Context) -> Unit,
    onResendPhoneOtp: (Context) -> Unit,
    onBackToPhoneEntry: () -> Unit,
    onDismissPhoneMessage: () -> Unit,
    onContinueWithoutAccount: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isOnline by remember { mutableStateOf(GoogleAuthManager.hasActiveNetwork(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOnline = GoogleAuthManager.hasActiveNetwork(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back on CHOICE never bypasses login into the main app.
    BackHandler(enabled = step == AuthScreenStep.CHOICE) { }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        AmbientGlassBackdrop()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (step) {
                AuthScreenStep.CHOICE -> {
                    GlassSurfaceCard(
                        modifier = Modifier.widthIn(max = 420.dp),
                        shape = RoundedCornerShape(28.dp),
                        padding = PaddingValues(horizontal = 24.dp, vertical = 30.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.system_s_master),
                                contentDescription = stringResource(id = R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .shadow(10.dp, RoundedCornerShape(20.dp))
                                    .clip(RoundedCornerShape(20.dp))
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = AppColors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Welcome to System. Sign in to protect and sync your data across devices.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppColors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }

                            if (!isOnline) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = AppColors.pastelAmber.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                                    border = BorderStroke(1.dp, AppColors.inkAmber.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_offline_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudOff,
                                            contentDescription = "Offline",
                                            tint = AppColors.inkAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Internet connection is needed to sign in. Connect and try again, or continue without an account.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppColors.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (!authState.errorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                                    border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_error_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = "Sign-in error",
                                            tint = AppColors.inkPink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = authState.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppColors.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = onDismissMessage,
                                            modifier = Modifier.testTag("auth_dismiss_error_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Dismiss error",
                                                tint = AppColors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            } else if (!authState.statusMessage.isNullOrBlank()) {
                                Text(
                                    text = authState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_status_message")
                                )
                            }

                            Spacer(Modifier.height(2.dp))

                            Button(
                                onClick = {
                                    isOnline = GoogleAuthManager.hasActiveNetwork(context)
                                    onContinueWithGoogle(context)
                                },
                                enabled = !authState.isBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.buttonColor,
                                    contentColor = AppColors.onButton
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("auth_continue_google_button")
                            ) {
                                if (authState.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = AppColors.onButton
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Signing in…", style = MaterialTheme.typography.titleSmall)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Continue with Google", style = MaterialTheme.typography.titleSmall)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    isOnline = GoogleAuthManager.hasActiveNetwork(context)
                                    onOpenEmailAuth()
                                },
                                enabled = !authState.isBusy,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, AppColors.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("auth_continue_email_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = null,
                                    tint = AppColors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Continue with email",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AppColors.textPrimary
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    isOnline = GoogleAuthManager.hasActiveNetwork(context)
                                    onOpenPhoneAuth()
                                },
                                enabled = !authState.isBusy,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, AppColors.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("auth_continue_phone_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = null,
                                    tint = AppColors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Continue with phone",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AppColors.textPrimary
                                )
                            }

                            TextButton(
                                onClick = onContinueWithoutAccount,
                                enabled = !authState.isBusy,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("auth_continue_guest_button")
                            ) {
                                Text(
                                    text = "Continue without account",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AppColors.textSecondary
                                )
                            }

                            Text(
                                text = "Continuing without an account keeps data locally on this device for this session. Cloud sync requires signing in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                AuthScreenStep.EMAIL -> {
                    EmailAuthCard(
                        state = emailState,
                        onEmailChange = onEmailChange,
                        onPasswordChange = onPasswordChange,
                        onToggleMode = onToggleEmailMode,
                        onSubmit = { onSubmitEmailAuth(context) },
                        onForgotPassword = { onResetEmailPassword(context) },
                        onDismissError = onDismissEmailMessage,
                        onBack = onBackToChoice
                    )
                }

                AuthScreenStep.PHONE_ENTRY -> {
                    PhoneEntryCard(
                        state = phoneState,
                        onSelectCountry = onSelectCountry,
                        onPhoneInputChange = onPhoneInputChange,
                        onContinue = onSendPhoneOtp,
                        onDismissError = onDismissPhoneMessage,
                        onBack = onBackToChoice
                    )
                }

                AuthScreenStep.PHONE_OTP -> {
                    OtpVerificationCard(
                        state = phoneState,
                        onOtpChange = onOtpChange,
                        onVerify = onVerifyPhoneOtp,
                        onResend = onResendPhoneOtp,
                        onDismissError = onDismissPhoneMessage,
                        onBack = onBackToPhoneEntry
                    )
                }
            }
        }
    }
}
