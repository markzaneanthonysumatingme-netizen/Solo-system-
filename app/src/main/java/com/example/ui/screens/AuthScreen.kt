package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.auth.AuthScreenStep
import com.example.data.auth.EmailAuthUiState
import com.example.data.auth.GoogleAuthManager
import com.example.data.auth.GoogleAuthUiState
import com.example.ui.components.CrispEnvelopeIcon
import com.example.ui.components.GoogleGLogo
import com.example.ui.components.LiquidGlassAuthButton
import com.example.ui.components.LiquidGlassConfig
import com.example.ui.components.LiquidGlassEmblemBadge
import com.example.ui.components.LiquidGlassWaveBackground
import com.example.ui.components.OrGlassDivider
import com.example.ui.components.SecurityNoticeRow
import com.example.ui.components.SystemMinimalFooter
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PlusJakartaFamily
import kotlinx.coroutines.launch

/**
 * Premium Dark Liquid Glass authentication screen built with reusable, customizable
 * glass surfaces over sweeping obsidian translucent waves.
 * Preserves Firebase Google Sign-In, Email/Password auth, and Guest access unchanged.
 */
@Composable
fun AuthScreen(
    authState: GoogleAuthUiState,
    step: AuthScreenStep,
    emailState: EmailAuthUiState,
    onContinueWithGoogle: (Context) -> Unit,
    onOpenEmailAuth: () -> Unit,
    onBackToChoice: () -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleEmailMode: () -> Unit,
    onSubmitEmailAuth: (Context) -> Unit,
    onResetEmailPassword: (Context) -> Unit,
    onDismissEmailMessage: () -> Unit,
    onContinueWithoutAccount: () -> Unit,
    onDismissMessage: () -> Unit,
    backdropConfig: LiquidGlassConfig = LiquidGlassConfig.AuthBackdrop,
    badgeConfig: LiquidGlassConfig = LiquidGlassConfig.EmblemBadgeDark,
    googleButtonConfig: LiquidGlassConfig = LiquidGlassConfig.GoogleButtonFrosted,
    emailButtonConfig: LiquidGlassConfig = LiquidGlassConfig.EmailButtonDark
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalReducedMotion.current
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

    // Smooth one-shot staggered entrance animations (GPU-only properties)
    val badgeProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val brandProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val actionsProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val footerProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            badgeProgress.snapTo(1f)
            brandProgress.snapTo(1f)
            actionsProgress.snapTo(1f)
            footerProgress.snapTo(1f)
        } else {
            launch {
                badgeProgress.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
            }
            launch {
                brandProgress.animateTo(1f, tween(durationMillis = 540, delayMillis = 90, easing = FastOutSlowInEasing))
            }
            launch {
                actionsProgress.animateTo(1f, tween(durationMillis = 580, delayMillis = 160, easing = FastOutSlowInEasing))
            }
            launch {
                footerProgress.animateTo(1f, tween(durationMillis = 560, delayMillis = 240, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("auth_screen")
    ) {
        LiquidGlassWaveBackground(config = backdropConfig)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val minContentHeight = maxHeight

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                    } else {
                        (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 18 }) togetherWith
                            (fadeOut(tween(180)) +
                                slideOutVertically(tween(220)) { -it / 24 })
                    }
                },
                label = "auth_step_transition",
                modifier = Modifier.fillMaxSize()
            ) { currentStep ->
                when (currentStep) {
                    AuthScreenStep.CHOICE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .heightIn(min = minContentHeight)
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.weight(1.18f).heightIn(min = 32.dp))

                            // Upper-middle centered SYSTEM branding
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 420.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LiquidGlassEmblemBadge(
                                    size = 122.dp,
                                    config = badgeConfig,
                                    modifier = Modifier.graphicsLayer {
                                        val p = badgeProgress.value
                                        alpha = p
                                        val s = 0.93f + 0.07f * p
                                        scaleX = s
                                        scaleY = s
                                        translationY = (1f - p) * 24f
                                    }
                                )

                                Spacer(modifier = Modifier.height(30.dp))

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.graphicsLayer {
                                        val p = brandProgress.value
                                        alpha = p
                                        translationY = (1f - p) * 18f
                                    }
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.app_name).uppercase(),
                                        fontFamily = OutfitFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 36.sp,
                                        letterSpacing = 12.5.sp,
                                        color = Color(0xFFF5F8FD),
                                        textAlign = TextAlign.Center,
                                        // Compensate trailing letter-spacing for optical centering
                                        modifier = Modifier.padding(start = 12.5.dp)
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = "Plan. Improve. Achieve.",
                                        fontFamily = OutfitFamily,
                                        fontWeight = FontWeight.Light,
                                        fontSize = 15.5.sp,
                                        letterSpacing = 2.6.sp,
                                        color = Color(0xFF98A3B5),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(start = 2.6.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(50.dp))

                                // Transient feedback banners (kept subtle and hidden when idle)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            val p = actionsProgress.value
                                            alpha = p
                                            translationY = (1f - p) * 22f
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (!isOnline) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFF2B2212).copy(alpha = 0.72f),
                                            border = BorderStroke(0.9.dp, Color(0xFFE7B866).copy(alpha = 0.38f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 14.dp)
                                                .testTag("auth_offline_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CloudOff,
                                                    contentDescription = "Offline",
                                                    tint = Color(0xFFF3C97A),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Internet connection is needed to sign in. Connect and try again, or continue without an account.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFECEFF4),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    if (!authState.errorMessage.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFF2C141A).copy(alpha = 0.78f),
                                            border = BorderStroke(0.9.dp, Color(0xFFFF8E9E).copy(alpha = 0.36f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 14.dp)
                                                .testTag("auth_error_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ErrorOutline,
                                                    contentDescription = "Sign-in error",
                                                    tint = Color(0xFFFF9AA8),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = authState.errorMessage,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFF5F7FB),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = onDismissMessage,
                                                    modifier = Modifier.testTag("auth_dismiss_error_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Dismiss error",
                                                        tint = Color(0xFFC5CDD9),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else if (!authState.statusMessage.isNullOrBlank()) {
                                        Text(
                                            text = authState.statusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA6B2C4),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 14.dp)
                                                .testTag("auth_status_message")
                                        )
                                    }

                                    // Google Authentication — frosted smoky-silver liquid glass
                                    LiquidGlassAuthButton(
                                        text = "Continue with Google",
                                        loadingText = "Signing in…",
                                        config = googleButtonConfig,
                                        enabled = !authState.isBusy,
                                        isLoading = authState.isBusy,
                                        onClick = {
                                            isOnline = GoogleAuthManager.hasActiveNetwork(context)
                                            onContinueWithGoogle(context)
                                        },
                                        modifier = Modifier.testTag("auth_continue_google_button")
                                    ) {
                                        GoogleGLogo(size = 22.dp)
                                    }

                                    Spacer(modifier = Modifier.height(18.dp))

                                    // Email Authentication — dark transparent liquid glass
                                    LiquidGlassAuthButton(
                                        text = "Continue with email",
                                        config = emailButtonConfig,
                                        enabled = !authState.isBusy,
                                        onClick = {
                                            isOnline = GoogleAuthManager.hasActiveNetwork(context)
                                            onOpenEmailAuth()
                                        },
                                        modifier = Modifier.testTag("auth_continue_email_button")
                                    ) {
                                        CrispEnvelopeIcon(size = 22.dp, tint = Color(0xFFF3F6FC))
                                    }

                                    Spacer(modifier = Modifier.height(34.dp))

                                    OrGlassDivider(
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Guest access preserved cleanly without disturbing visual hierarchy
                                    TextButton(
                                        onClick = onContinueWithoutAccount,
                                        enabled = !authState.isBusy,
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = Color(0xFFA4AFBF)
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_continue_guest_button")
                                    ) {
                                        Text(
                                            text = "Continue without account",
                                            fontFamily = PlusJakartaFamily,
                                            fontWeight = FontWeight.Normal,
                                            fontSize = 13.5.sp,
                                            letterSpacing = 0.25.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    SecurityNoticeRow(
                                        text = "Secure authentication  ·  Your data is safe"
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1.32f).heightIn(min = 38.dp))

                            SystemMinimalFooter(
                                brand = stringResource(id = R.string.app_name).uppercase(),
                                modifier = Modifier
                                    .padding(bottom = 18.dp)
                                    .graphicsLayer {
                                        val p = footerProgress.value
                                        alpha = p
                                        translationY = (1f - p) * 10f
                                    }
                            )
                        }
                    }

                    AuthScreenStep.EMAIL -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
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
                    }
                }
            }
        }
    }
}
