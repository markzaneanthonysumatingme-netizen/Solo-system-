package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.auth.EmailAuthUiState
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.AppColors

@Composable
internal fun EmailAuthCard(
    state: EmailAuthUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleMode: () -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }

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
            .testTag("email_auth_screen"),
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
                    modifier = Modifier.testTag("email_auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = AppColors.textPrimary
                    )
                }
                Text(
                    text = if (state.isCreateMode) "Create account" else "Sign in with email",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AppColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = if (state.isCreateMode) {
                    "Create a System account with your email and password."
                } else {
                    "Use your email and password to sync your System account."
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.textSecondary
            )

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                    border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.28f)),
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
                            tint = AppColors.inkPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = AppColors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else if (!state.statusMessage.isNullOrBlank()) {
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.inkMint,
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
                        tint = AppColors.textSecondary,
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
                        tint = AppColors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = AppColors.textSecondary,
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
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.buttonColor,
                    contentColor = AppColors.onButton
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("email_auth_submit_button")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = AppColors.onButton
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Please wait…", style = MaterialTheme.typography.titleSmall)
                } else {
                    Text(
                        text = if (state.isCreateMode) "Create account" else "Sign in",
                        style = MaterialTheme.typography.titleSmall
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
                        style = MaterialTheme.typography.labelLarge,
                        color = AppColors.textSecondary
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
                            style = MaterialTheme.typography.labelLarge,
                            color = AppColors.primary
                        )
                    }
                }
            }
        }
    }
}
