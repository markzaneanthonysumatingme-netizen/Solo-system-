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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.auth.GoogleAuthManager
import com.example.data.auth.GoogleAuthUiState
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.AppColors

/**
 * Simple Google-only sign-in entry screen matching System's frosted-glass design system.
 *
 * - Single primary action: "Continue with Google" (via Credential Manager + Firebase Auth).
 * - Session-only safety bypass: "Continue without account" (enters local/guest mode for this run).
 * - Back button does not bypass login into the app.
 */
@Composable
fun AuthScreen(
    authState: GoogleAuthUiState,
    onContinueWithGoogle: (Context) -> Unit,
    onContinueWithoutAccount: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isOnline by remember { mutableStateOf(GoogleAuthManager.hasActiveNetwork(context)) }

    // Refresh network status whenever returning from device settings or switching apps.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOnline = GoogleAuthManager.hasActiveNetwork(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back must never bypass login into the main app.
    BackHandler(enabled = true) { /* Intentionally blocked until Google sign-in or guest bypass */ }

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
            GlassSurfaceCard(
                modifier = Modifier.widthIn(max = 420.dp),
                shape = RoundedCornerShape(28.dp),
                padding = PaddingValues(horizontal = 24.dp, vertical = 30.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            text = "Welcome to System. Sign in with Google to protect and restore your data.",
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
                                    text = "Internet connection is needed for your first Google sign-in. Connect and try again, or continue without an account.",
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
                        text = "Continuing without an account keeps data locally on this device for this session. Cloud backup requires Google sign-in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
