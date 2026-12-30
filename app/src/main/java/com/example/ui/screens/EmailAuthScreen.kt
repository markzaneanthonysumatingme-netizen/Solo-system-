package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.EmailAuthUiState
import com.example.ui.components.LiquidGlassConfig
import com.example.ui.theme.OutfitFamily
import com.example.ui.theme.PlusJakartaFamily

@Composable
internal fun EmailAuthCard(
    state: EmailAuthUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleMode: () -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
    glassConfig: LiquidGlassConfig = LiquidGlassConfig.EmailCardDark
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val cfg = remember(glassConfig) { glassConfig.clamped() }

    BackHandler(enabled = !state.isBusy) { onBack() }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color(0xFFF4F7FC),
        unfocusedTextColor = Color(0xFFE7ECF5),
        disabledTextColor = Color(0xFF8C96A8),
        focusedContainerColor = Color(0xFF0E131D).copy(alpha = 0.62f),
        unfocusedContainerColor = Color(0xFF090D14).copy(alpha = 0.56f),
        disabledContainerColor = Color(0xFF080B12).copy(alpha = 0.40f),
        focusedBorderColor = Color(0xFFD5E1F5).copy(alpha = 0.72f),
        unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
        disabledBorderColor = Color.White.copy(alpha = 0.10f),
        focusedLabelColor = Color(0xFFD5E1F5),
        unfocusedLabelColor = Color(0xFF99A4B8),
        cursorColor = Color(0xFFEAF1FC),
        focusedLeadingIconColor = Color(0xFFDCE6F7),
        unfocusedLeadingIconColor = Color(0xFF96A2B5),
        focusedTrailingIconColor = Color(0xFFDCE6F7),
        unfocusedTrailingIconColor = Color(0xFF96A2B5)
    )

    Box(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .testTag("email_auth_screen")
            .drawWithCache {
                val cornerPx = 28.dp.toPx()
                val cr = CornerRadius(cornerPx, cornerPx)
                val clipShape = Path().apply {
                    addRoundRect(RoundRect(Rect(Offset.Zero, size), cr))
                }
                val tint = cfg.waveTint
                val bright = cfg.glassBrightness
                val border = cfg.borderOpacity
                val reflect = cfg.reflectionIntensity

                val fill = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF171E2B).copy(alpha = (0.72f + cfg.glassTransparency * 0.45f).coerceIn(0f, 0.90f)),
                        Color(0xFF070A10).copy(alpha = 0.88f),
                        Color(0xFF101622).copy(alpha = 0.86f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val sheen = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.14f * reflect * bright).coerceIn(0f, 0.26f)),
                        Color.Transparent,
                        tint.copy(alpha = (0.08f * reflect).coerceIn(0f, 0.18f))
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val rim = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.68f * border * bright).coerceIn(0f, 0.86f)),
                        tint.copy(alpha = (0.20f * border).coerceIn(0f, 0.40f)),
                        tint.copy(alpha = (0.16f * border).coerceIn(0f, 0.36f)),
                        Color.White.copy(alpha = (0.50f * border * bright).coerceIn(0f, 0.72f))
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                val stroke = Stroke(width = 1.dp.toPx())

                onDrawBehind {
                    clipPath(clipShape) {
                        drawRect(fill)
                        drawRect(sheen)
                    }
                    drawRoundRect(brush = rim, cornerRadius = cr, style = stroke)
                }
            }
            .padding(horizontal = 24.dp, vertical = 26.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        enabled = !state.isBusy,
                        modifier = Modifier.testTag("email_auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFFF3F6FC)
                        )
                    }
                }
                Text(
                    text = if (state.isCreateMode) "Create account" else "Sign in with email",
                    fontFamily = OutfitFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 22.sp,
                    color = Color(0xFFF4F7FC),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = if (state.isCreateMode) {
                    "Create a System account with your email and password."
                } else {
                    "Use your email and password to sync your System account."
                },
                fontFamily = PlusJakartaFamily,
                fontSize = 13.sp,
                color = Color(0xFF9EA9BC)
            )

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF2C141A).copy(alpha = 0.78f),
                    border = BorderStroke(0.9.dp, Color(0xFFFF8E9E).copy(alpha = 0.36f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_auth_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Email error",
                            tint = Color(0xFFFF9AA8),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFF4F7FC),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = Color(0xFFC5CDD9),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else if (!state.statusMessage.isNullOrBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9EE4C5),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_auth_status_message")
                )
            }

            OutlinedTextField(
                value = state.email,
                onValueChange = onEmailChange,
                enabled = !state.isBusy,
                singleLine = true,
                label = { Text("Email address") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("email_auth_email_input")
            )

            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                enabled = !state.isBusy,
                singleLine = true,
                label = { Text("Password") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (!state.isBusy) onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("email_auth_password_input")
            )

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = onSubmit,
                enabled = !state.isBusy,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFF0F4FC),
                    contentColor = Color(0xFF06090F),
                    disabledContainerColor = Color(0xFF394252),
                    disabledContentColor = Color(0xFF9EA8B8)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("email_auth_submit_button")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF06090F)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Please wait…",
                        fontFamily = PlusJakartaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                } else {
                    Text(
                        text = if (state.isCreateMode) "Create account" else "Sign in",
                        fontFamily = PlusJakartaFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onToggleMode,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("email_auth_toggle_mode_button")
                ) {
                    Text(
                        text = if (state.isCreateMode) "Already have an account?" else "Create account",
                        fontFamily = PlusJakartaFamily,
                        fontSize = 13.sp,
                        color = Color(0xFFA9B4C6)
                    )
                }
                if (!state.isCreateMode) {
                    TextButton(
                        onClick = onForgotPassword,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("email_auth_reset_button")
                    ) {
                        Text(
                            text = "Reset",
                            fontFamily = PlusJakartaFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFE3ECFA)
                        )
                    }
                }
            }
        }
    }
}
