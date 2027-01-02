package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewDay
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.auth.GoogleAuthUiState
import com.example.data.model.UserProfileEntity
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.PastelBadgePill
import com.example.ui.components.PastelSquircleIcon
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AppColors
import com.example.data.sync.SyncPhase
import com.example.data.sync.SyncUiState
import com.example.ui.viewmodel.CloudBackupUiState
import com.example.ui.viewmodel.PendingCloudRestore
import com.example.ui.viewmodel.ResumeSyncDialogUiState
import com.example.ui.viewmodel.SecondaryScreen
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    profile: UserProfileEntity,
    authState: GoogleAuthUiState,
    syncState: SyncUiState,
    cloudBackupState: CloudBackupUiState,
    resumeSyncDialogState: ResumeSyncDialogUiState,
    unreadNotifications: Int,
    onEditProfile: (String, String, String) -> Unit,
    onChangeAvatar: () -> Unit,
    onGoogleSignIn: (Context) -> Unit,
    onGoogleSignOut: (Context) -> Unit,
    onSyncNow: () -> Unit,
    onClearAuthMessages: () -> Unit,
    onLoadCloudStatusIfNeeded: () -> Unit,
    onRefreshCloudBackup: () -> Unit,
    onUploadCloudBackup: () -> Unit,
    onPrepareCloudRestore: () -> Unit,
    onConfirmCloudRestore: () -> Unit,
    onCancelCloudRestore: () -> Unit,
    onPrepareResumeSync: () -> Unit,
    onConfirmResumeSync: () -> Unit,
    onCancelResumeSync: () -> Unit,
    onDeleteCloudBackup: () -> Unit,
    onClearCloudMessages: () -> Unit,
    onOpenSecondary: (SecondaryScreen) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showCloudUploadConfirm by remember { mutableStateOf(false) }
    var showCloudDeleteConfirm by remember { mutableStateOf(false) }

    val signedInUid = authState.account?.uid
    LaunchedEffect(signedInUid) {
        if (!signedInUid.isNullOrBlank()) {
            onLoadCloudStatusIfNeeded()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Profile", style = MaterialTheme.typography.headlineMedium, color = AppColors.textPrimary)
        }

        // User Card
        item {
            MinimalCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(profile = profile, size = 62.dp, onClick = onChangeAvatar)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (profile.username.isNotBlank()) {
                            Text("@${profile.username}", style = MaterialTheme.typography.bodySmall, color = AppColors.primary)
                        }
                        if (authState.account != null && profile.email.isNotBlank()) {
                            Text(profile.email, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else if (authState.account == null) {
                            Text("Guest / local profile · ${profile.preferredCurrencyCode}", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        } else {
                            Text("Local profile · ${profile.preferredCurrencyCode}", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        }
                    }
                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = AppColors.textSecondary)
                    }
                }
            }
        }

        // Google Account
        item {
            Text(
                text = "Account",
                style = MaterialTheme.typography.labelLarge,
                color = AppColors.textMuted,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            GoogleAccountCard(
                authState = authState,
                syncState = syncState,
                isCloudBusy = cloudBackupState.isBusy || resumeSyncDialogState.isCheckingRemote || resumeSyncDialogState.isUploading,
                onSignIn = { onGoogleSignIn(context) },
                onSignOut = { onGoogleSignOut(context) },
                onSyncNow = onSyncNow,
                onRestoreFromCloud = onPrepareCloudRestore,
                onResumeSyncReplace = onPrepareResumeSync,
                onDismissMessage = onClearAuthMessages
            )
        }

        // Productivity Modules
        item {
            Text("Tools & Tracking", style = MaterialTheme.typography.labelLarge, color = AppColors.textMuted, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(6.dp))
            MinimalCard(padding = PaddingValues(vertical = 4.dp)) {
                MenuRow(Icons.Rounded.CalendarViewDay, "Daily & Weekly Planner", "Schedule and move activities", AppColors.pastelSky, AppColors.inkSky) { onOpenSecondary(SecondaryScreen.PLANNER) }
                MenuDivider()
                MenuRow(Icons.Rounded.HourglassTop, "Countdowns", "Important dates & pinned widget", AppColors.pastelLavender, AppColors.inkLavender) { onOpenSecondary(SecondaryScreen.COUNTDOWNS) }
                MenuDivider()
                MenuRow(Icons.Rounded.Flag, "Personal Goals", "Milestones & measured targets", AppColors.pastelPink, AppColors.inkPink) { onOpenSecondary(SecondaryScreen.GOALS) }
                MenuDivider()
                MenuRow(Icons.Rounded.Savings, "Savings Goals", "Multi-currency savings ledger", AppColors.pastelMint, AppColors.inkMint) { onOpenSecondary(SecondaryScreen.SAVINGS) }
                MenuDivider()
                MenuRow(Icons.Rounded.AccountBalanceWallet, "Wallet Tracker", "Manual balances & transfers", AppColors.pastelAmber, AppColors.inkAmber) { onOpenSecondary(SecondaryScreen.WALLET) }
                MenuDivider()
                MenuRow(Icons.Rounded.Bedtime, "Sleep Tracking", "Schedules, DND & manual logs", AppColors.pastelSky, AppColors.inkSky) { onOpenSecondary(SecondaryScreen.SLEEP) }
                MenuDivider()
                MenuRow(Icons.Rounded.FitnessCenter, "Training & Focus", "Focus timer & custom workouts", AppColors.pastelPink, AppColors.inkPink) { onOpenSecondary(SecondaryScreen.TRAINING) }
                MenuDivider()
                MenuRow(Icons.Rounded.BarChart, "Productivity Statistics", "Completion rates & consistency", AppColors.pastelMint, AppColors.inkMint) { onOpenSecondary(SecondaryScreen.STATISTICS) }
            }
        }

        // Settings
        item {
            Text("Settings", style = MaterialTheme.typography.labelLarge, color = AppColors.textMuted, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(6.dp))
            MinimalCard(padding = PaddingValues(vertical = 4.dp)) {
                MenuRow(Icons.Rounded.Palette, "Appearance & Theme", "Dark, Light, Custom & 10 presets", AppColors.pastelLavender, AppColors.inkLavender) { onOpenSecondary(SecondaryScreen.APPEARANCE) }
                MenuDivider()
                MenuRow(Icons.Rounded.Alarm, "Reminders & Alarms", "Manage scheduled alerts", AppColors.pastelAmber, AppColors.inkAmber) { onOpenSecondary(SecondaryScreen.ALARMS) }
                MenuDivider()
                MenuRow(
                    Icons.Rounded.Notifications,
                    "Notifications",
                    if (unreadNotifications > 0) "$unreadNotifications unread" else "Reminder center & preferences",
                    AppColors.pastelPink,
                    AppColors.inkPink
                ) { onOpenSecondary(SecondaryScreen.NOTIFICATIONS) }
                MenuDivider()
                MenuRow(Icons.Rounded.VolumeUp, "Sounds", "Sound library, custom audio & alarm tones", AppColors.pastelSky, AppColors.inkSky) { onOpenSecondary(SecondaryScreen.AUDIO) }
                MenuDivider()
                MenuRow(Icons.Rounded.Lock, "Account & Security", if (profile.passcodeEnabled) "Passcode lock enabled" else "Optional local passcode lock", AppColors.pastelMint, AppColors.inkMint) { onOpenSecondary(SecondaryScreen.ACCOUNT_SECURITY) }
                MenuDivider()
                MenuRow(Icons.Rounded.Settings, "General Settings", "Currency, dashboard & data", AppColors.pastelLavender, AppColors.inkLavender) { onOpenSecondary(SecondaryScreen.GENERAL_SETTINGS) }
            }
        }

        // Offline & Cloud Backup
        item {
            Text("Data & Backup", style = MaterialTheme.typography.labelLarge, color = AppColors.textMuted, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(6.dp))
            CloudBackupCard(
                isSignedIn = authState.account != null,
                isSyncPaused = syncState.isPausedAfterLocalReset || syncState.phase == SyncPhase.PAUSED_LOCAL_RESET,
                state = cloudBackupState,
                onRefresh = onRefreshCloudBackup,
                onBackUpClick = { showCloudUploadConfirm = true },
                onRestoreClick = onPrepareCloudRestore,
                onDeleteClick = { showCloudDeleteConfirm = true },
                onDismissMessage = onClearCloudMessages
            )
            Spacer(Modifier.height(10.dp))
            MinimalCard(padding = PaddingValues(vertical = 4.dp)) {
                MenuRow(Icons.Rounded.CloudUpload, "Export Backup (JSON)", "Save all records offline", AppColors.pastelSky, AppColors.inkSky) { onExportBackup() }
                MenuDivider()
                MenuRow(Icons.Rounded.CloudDownload, "Restore Backup (JSON)", "Import a saved backup file", AppColors.pastelMint, AppColors.inkMint) { onImportBackup() }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initial = profile,
            onSave = { n, u, e -> onEditProfile(n, u, e); showEditDialog = false },
            onDismiss = { showEditDialog = false }
        )
    }

    if (showCloudUploadConfirm) {
        CloudBackupConfirmDialog(
            hasExistingBackup = cloudBackupState.hasCloudBackup,
            existingBackupTimeMs = cloudBackupState.lastBackupAtMs,
            onConfirm = {
                showCloudUploadConfirm = false
                onUploadCloudBackup()
            },
            onDismiss = { showCloudUploadConfirm = false }
        )
    }

    val pendingRestore = cloudBackupState.pendingRestore
    if (pendingRestore != null) {
        CloudRestoreConfirmDialog(
            pending = pendingRestore,
            isRestoring = cloudBackupState.isRestoring,
            onConfirm = onConfirmCloudRestore,
            onDismiss = onCancelCloudRestore
        )
    }

    if (resumeSyncDialogState.isVisible) {
        ResumeSyncConfirmDialog(
            state = resumeSyncDialogState,
            onConfirmReplace = onConfirmResumeSync,
            onRestoreInstead = {
                onCancelResumeSync()
                onPrepareCloudRestore()
            },
            onDismiss = onCancelResumeSync
        )
    }

    if (showCloudDeleteConfirm) {
        CloudDeleteConfirmDialog(
            lastBackupAtMs = cloudBackupState.lastBackupAtMs,
            onConfirm = {
                showCloudDeleteConfirm = false
                onDeleteCloudBackup()
            },
            onDismiss = { showCloudDeleteConfirm = false }
        )
    }
}

private val CLOUD_V1_EXCLUSIONS = listOf(
    "Device-local imported audio files (and custom alarm ringtone URIs tied to one phone)",
    "Passcode hash, passcode salt, passcode enabled state, and session lock state",
    "notification_logs and exchange_rate_entries"
)

@Composable
private fun CloudBackupCard(
    isSignedIn: Boolean,
    isSyncPaused: Boolean,
    state: CloudBackupUiState,
    onRefresh: () -> Unit,
    onBackUpClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDismissMessage: () -> Unit
) {
    MinimalCard(modifier = Modifier.testTag("cloud_backup_card")) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon = when {
                    !isSignedIn -> Icons.Rounded.CloudOff
                    state.hasCloudBackup -> Icons.Rounded.CloudDone
                    else -> Icons.Rounded.CloudUpload
                }
                val bg = when {
                    !isSignedIn -> AppColors.pastelLavender
                    state.hasCloudBackup -> AppColors.pastelMint
                    else -> AppColors.pastelSky
                }
                val tint = when {
                    !isSignedIn -> AppColors.inkLavender
                    state.hasCloudBackup -> AppColors.inkMint
                    else -> AppColors.inkSky
                }
                PastelSquircleIcon(
                    icon = icon,
                    backgroundColor = bg,
                    iconTint = tint,
                    size = 42.dp,
                    iconSize = 22.dp,
                    cornerRadius = 13.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cloud Backup",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.textPrimary
                        )
                        if (isSignedIn && state.hasCloudBackup && state.backupVersion > 0) {
                            PastelBadgePill(
                                text = "v${state.backupVersion}",
                                bgColor = AppColors.pastelMint,
                                textColor = AppColors.inkMint
                            )
                        }
                    }
                    val statusSubtitle = when {
                        !isSignedIn -> "Sign in with Google in the Account section above to use cloud backup."
                        state.isUploading -> "Uploading backup to cloud…"
                        state.isFetchingRestore -> "Downloading and validating backup…"
                        state.isRestoring -> "Restoring cloud backup…"
                        state.isDeleting -> "Deleting cloud backup…"
                        state.isFetchingStatus -> "Checking cloud backup status…"
                        state.hasCloudBackup -> {
                            val timeLabel = formatBackupTime(state.lastBackupAtMs)
                            val sizeLabel = formatBackupSize(state.backupUtf8Bytes)
                            "Last backup: $timeLabel · $sizeLabel"
                        }
                        state.hasLoadedOnce -> "No cloud backup saved yet."
                        else -> "Synced cloud slot (up to 900 KB)."
                    }
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textSecondary,
                        modifier = Modifier.testTag("cloud_backup_status")
                    )
                }
            }

            if (isSignedIn) {
                Text(
                    text = "Manual cloud backup stores your Room data, profile photo, and portable settings (up to 900 KB). Still excluded: device-local imported audio files, passcode/lock state, notification_logs, and exchange_rate_entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textMuted
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                    border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_backup_error")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Cloud backup error",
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
                        IconButton(
                            onClick = onDismissMessage,
                            modifier = Modifier.testTag("dismiss_cloud_error_button")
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
            } else if (!state.successMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AppColors.pastelMint.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                    border = BorderStroke(1.dp, AppColors.inkMint.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_backup_success")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Cloud backup success",
                            tint = AppColors.inkMint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.successMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissMessage,
                            modifier = Modifier.testTag("dismiss_cloud_success_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss message",
                                tint = AppColors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (isSignedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onBackUpClick,
                        enabled = !state.isBusy && !isSyncPaused,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.buttonColor,
                            contentColor = AppColors.onButton
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cloud_backup_upload_button")
                    ) {
                        if (state.isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.onButton
                            )
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Back Up Now", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onRestoreClick,
                        enabled = !state.isBusy && state.hasCloudBackup,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppColors.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cloud_backup_restore_button")
                    ) {
                        if (state.isFetchingRestore || state.isRestoring) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.textPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Restore", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !state.isBusy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppColors.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cloud_backup_refresh_button")
                    ) {
                        if (state.isFetchingStatus) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.textPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Refresh Status", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onDeleteClick,
                        enabled = !state.isBusy && state.hasCloudBackup,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = if (!state.isBusy && state.hasCloudBackup) 0.45f else 0.18f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cloud_backup_delete_button")
                    ) {
                        if (state.isDeleting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.inkPink
                            )
                        } else {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = if (!state.isBusy && state.hasCloudBackup) AppColors.inkPink else AppColors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Delete Backup",
                            color = if (!state.isBusy && state.hasCloudBackup) AppColors.inkPink else AppColors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExclusionsWarningBox() {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppColors.pastelAmber.copy(alpha = if (AppColors.isDark) 0.14f else 0.48f),
        border = BorderStroke(1.dp, AppColors.inkAmber.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Not included in cloud sync/backup:",
                style = MaterialTheme.typography.labelLarge,
                color = AppColors.textPrimary
            )
            CLOUD_V1_EXCLUSIONS.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun CloudBackupConfirmDialog(
    hasExistingBackup: Boolean,
    existingBackupTimeMs: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Back Up to Cloud?", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Text(
                    text = if (hasExistingBackup) {
                        val whenText = formatBackupTime(existingBackupTimeMs)
                        "This overwrites your synced cloud snapshot ($whenText) with your current data, compressed profile photo, and portable settings."
                    } else {
                        "This uploads a compact JSON snapshot of your current data, compressed profile photo, and portable settings to your Google account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textSecondary
                )
                ExclusionsWarningBox()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", color = AppColors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_cloud_upload_button")
                    ) {
                        Text(if (hasExistingBackup) "Overwrite Backup" else "Back Up Now")
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudRestoreConfirmDialog(
    pending: PendingCloudRestore,
    isRestoring: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateMs = pending.cloudUpdatedAtMs.takeIf { it > 0L } ?: pending.preview.exportedAtMs
    Dialog(onDismissRequest = { if (!isRestoring) onDismiss() }) {
        GlassDialogSurface {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Restore from Cloud?", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AppColors.pastelSky.copy(alpha = if (AppColors.isDark) 0.14f else 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Saved: ${formatBackupTime(dateMs)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = AppColors.textPrimary
                        )
                        Text(
                            text = "Format: v${pending.cloudVersion} · ${pending.preview.totalRecords} records · ${formatBackupSize(pending.preview.utf8Bytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textSecondary
                        )
                    }
                }
                Text(
                    text = "Warning: Restoring replaces your current local data for every included section (habits, tasks, planner, goals, savings, wallets, sleep, alarms, training routines/logs, countdowns, themes). Local passcode settings stay unchanged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textSecondary
                )
                if (pending.preview.missingImportedSoundCount > 0) {
                    Text(
                        text = "${pending.preview.missingImportedSoundCount} alarm/reminder reference(s) point to imported audio missing on this device and will safely fall back to built-in default tones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.inkAmber
                    )
                }
                ExclusionsWarningBox()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isRestoring,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = AppColors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        enabled = !isRestoring,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_cloud_restore_button")
                    ) {
                        if (isRestoring) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AppColors.onButton
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Restoring…")
                        } else {
                            Text("Replace & Restore")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudDeleteConfirmDialog(
    lastBackupAtMs: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Delete Cloud Backup?", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Text(
                    text = "Only the cloud backup saved for this Google account (${formatBackupTime(lastBackupAtMs)}) will be deleted. All local data, profiles, and settings on this device will stay untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textSecondary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Cancel", color = AppColors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.danger, contentColor = Color.White),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_cloud_delete_button")
                    ) {
                        Text("Delete Cloud Backup")
                    }
                }
            }
        }
    }
}

private fun formatBackupTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Date unavailable"
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
        .format(Date(epochMs))
}

private fun formatBackupSize(utf8Bytes: Int): String {
    if (utf8Bytes <= 0) return "0 KB"
    return if (utf8Bytes < 1024) {
        "$utf8Bytes B"
    } else {
        val kb = utf8Bytes / 1024.0
        String.format(Locale.getDefault(), "%.1f KB / 900 KB", kb)
    }
}

@Composable
private fun GoogleAccountCard(
    authState: GoogleAuthUiState,
    syncState: SyncUiState,
    isCloudBusy: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onResumeSyncReplace: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val account = authState.account
    val isPausedAfterReset = syncState.isPausedAfterLocalReset || syncState.phase == SyncPhase.PAUSED_LOCAL_RESET
    MinimalCard(modifier = Modifier.testTag("google_account_card")) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (account == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PastelSquircleIcon(
                        icon = Icons.Rounded.AccountCircle,
                        backgroundColor = AppColors.pastelSky,
                        iconTint = AppColors.inkSky,
                        size = 42.dp,
                        iconSize = 22.dp,
                        cornerRadius = 13.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest / Local Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.textPrimary
                        )
                        Text(
                            text = "Not signed in · Data stays on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textSecondary
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val fallbackLabel = account.displayName.ifBlank { "System Account" }
                    val initial = (account.displayName.ifBlank { account.email })
                        .trim()
                        .firstOrNull { it.isLetterOrDigit() }
                        ?.uppercase()
                        ?: "S"
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(AppColors.pastelSky),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AppColors.inkSky
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = fallbackLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = AppColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            PastelBadgePill(
                                text = "Signed in",
                                bgColor = AppColors.pastelMint,
                                textColor = AppColors.inkMint
                            )
                        }
                        if (account.email.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = account.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("google_account_email")
                            )
                        }
                    }
                }
                if ("google.com" in account.providerIds || "password" in account.providerIds) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if ("google.com" in account.providerIds) {
                            PastelBadgePill("Google", AppColors.pastelSky, AppColors.inkSky)
                        }
                        if ("password" in account.providerIds) {
                            PastelBadgePill("Email", AppColors.pastelLavender, AppColors.inkLavender)
                        }
                    }
                }
                val (badgeText, badgeBg, badgeInk) = when (syncState.phase) {
                    SyncPhase.SYNCED -> Triple("Synced", AppColors.pastelMint, AppColors.inkMint)
                    SyncPhase.CHECKING, SyncPhase.SYNCING -> Triple("Syncing…", AppColors.pastelSky, AppColors.inkSky)
                    SyncPhase.OFFLINE_PENDING -> Triple("Pending", AppColors.pastelAmber, AppColors.inkAmber)
                    SyncPhase.PAUSED_LOCAL_RESET -> Triple("Paused", AppColors.pastelAmber, AppColors.inkAmber)
                    SyncPhase.ERROR -> Triple("Sync issue", AppColors.pastelPink, AppColors.inkPink)
                    else -> Triple("Ready", AppColors.pastelSky, AppColors.inkSky)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        PastelBadgePill(
                            text = badgeText,
                            bgColor = badgeBg,
                            textColor = badgeInk
                        )
                        val detailText = when {
                            !syncState.errorMessage.isNullOrBlank() -> syncState.errorMessage
                            !syncState.statusMessage.isNullOrBlank() -> syncState.statusMessage
                            syncState.lastSyncedAtMs > 0L -> "Last sync: ${formatBackupTime(syncState.lastSyncedAtMs)}"
                            else -> "Auto-syncs across devices"
                        }
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!syncState.errorMessage.isNullOrBlank()) AppColors.inkPink else AppColors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("google_sync_status")
                        )
                    }
                    IconButton(
                        onClick = onSyncNow,
                        enabled = !authState.isBusy &&
                            !isPausedAfterReset &&
                            syncState.phase != SyncPhase.SYNCING &&
                            syncState.phase != SyncPhase.CHECKING,
                        modifier = Modifier.testTag("sync_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sync now",
                            tint = if (isPausedAfterReset) AppColors.textMuted.copy(alpha = 0.45f) else AppColors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (isPausedAfterReset) {
                    PausedSyncBanner(
                        errorMessage = syncState.errorMessage,
                        isBusy = isCloudBusy || authState.isBusy,
                        onRestoreFromCloud = onRestoreFromCloud,
                        onResumeSyncReplace = onResumeSyncReplace
                    )
                } else {
                    Text(
                        text = "Your profile name, photo, habits, tasks, goals, wallets, sleep, alarms, and settings sync automatically across devices via your System account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textMuted
                    )
                }
            }

            if (!authState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                    border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_auth_error")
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
                            modifier = Modifier.testTag("dismiss_auth_error_button")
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = authState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textMuted,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("google_auth_status")
                    )
                    IconButton(onClick = onDismissMessage) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss status",
                            tint = AppColors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (account == null) {
                Button(
                    onClick = onSignIn,
                    enabled = !authState.isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.buttonColor,
                        contentColor = AppColors.onButton
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (authState.isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AppColors.onButton
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Signing in…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in with Google")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onSignOut,
                    enabled = !authState.isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AppColors.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("google_sign_out_button")
                ) {
                    if (authState.isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AppColors.textPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Signing out…", color = AppColors.textPrimary)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = AppColors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", color = AppColors.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    badgeBg: Color = AppColors.pastelLavender,
    badgeTint: Color = AppColors.inkLavender,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PastelSquircleIcon(
            icon = icon,
            backgroundColor = badgeBg,
            iconTint = badgeTint,
            size = 36.dp,
            iconSize = 18.dp,
            cornerRadius = 11.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AppColors.textMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(color = AppColors.borderSubtle.copy(alpha = 0.55f), modifier = Modifier.padding(start = 62.dp, end = 16.dp))
}

@Composable
private fun EditProfileDialog(
    initial: UserProfileEntity,
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var username by remember { mutableStateOf(initial.username) }
    var email by remember { mutableStateOf(initial.email) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Edit Profile", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional, stored locally)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(name, username, email) },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun PausedSyncBanner(
    errorMessage: String?,
    isBusy: Boolean,
    onRestoreFromCloud: () -> Unit,
    onResumeSyncReplace: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppColors.pastelAmber.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
        border = BorderStroke(1.dp, AppColors.inkAmber.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paused_sync_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = "Cloud sync paused",
                    tint = AppColors.inkAmber,
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Cloud Sync Paused",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = AppColors.textPrimary
                    )
                    Text(
                        text = "Automatic uploads and downloads are paused after your local reset. Your existing cloud backup is preserved and will not be overwritten or restored automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textSecondary
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.inkPink
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRestoreFromCloud,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.buttonColor,
                        contentColor = AppColors.onButton
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("paused_sync_restore_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Restore from Cloud", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onResumeSyncReplace,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AppColors.inkAmber.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("paused_sync_resume_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = AppColors.inkAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Resume Sync (Replace Cloud Backup)",
                        color = AppColors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ResumeSyncConfirmDialog(
    state: ResumeSyncDialogUiState,
    onConfirmReplace: () -> Unit,
    onRestoreInstead: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = { if (!state.isUploading) onDismiss() }) {
        GlassDialogSurface {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Replace Cloud Backup & Resume Sync?",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.textPrimary
                )
                when {
                    state.isCheckingRemote -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Checking current cloud backup revision…",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textSecondary
                            )
                        }
                    }
                    state.hasNewerRemoteConflict -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                            border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Newer Cloud Backup Detected",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = AppColors.inkPink
                                )
                                Text(
                                    text = state.errorMessage
                                        ?: "Cloud backup revision ${state.cloudRevision} is newer than this device's last synced revision (${state.localKnownRevision}). Nothing was overwritten and sync stays paused.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textPrimary
                                )
                            }
                        }
                    }
                    else -> {
                        if (!state.errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.16f else 0.55f),
                                border = BorderStroke(1.dp, AppColors.inkPink.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        if (state.cloudBackupExists) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = AppColors.pastelAmber.copy(alpha = if (AppColors.isDark) 0.14f else 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Existing backup: Rev ${state.cloudRevision}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = AppColors.textPrimary
                                    )
                                    if (state.cloudUpdatedAtMs > 0L) {
                                        Text(
                                            text = "Saved: ${formatBackupTime(state.cloudUpdatedAtMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppColors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = if (state.cloudBackupExists) {
                                "Confirming will permanently replace your existing cloud backup with this device's current local workspace and resume automatic cloud sync. This cannot be undone."
                            } else {
                                "No existing cloud backup was found. Confirming will upload this device's current local workspace and resume automatic cloud sync."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textSecondary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !state.isUploading,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = AppColors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (state.hasNewerRemoteConflict) {
                        Button(
                            onClick = onRestoreInstead,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.buttonColor,
                                contentColor = AppColors.onButton
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("conflict_restore_instead_button")
                        ) {
                            Text("Restore from Cloud")
                        }
                    } else {
                        Button(
                            onClick = onConfirmReplace,
                            enabled = !state.isCheckingRemote && !state.isUploading && !state.hasNewerRemoteConflict && state.errorMessage.isNullOrBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.danger,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("confirm_resume_sync_replace_button")
                        ) {
                            if (state.isUploading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Uploading…")
                            } else {
                                Text("Replace & Resume")
                            }
                        }
                    }
                }
            }
        }
    }
}
