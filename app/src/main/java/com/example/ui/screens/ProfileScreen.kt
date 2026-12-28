package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarViewDay
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.UserProfileEntity
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.PastelSquircleIcon
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AppColors
import com.example.ui.viewmodel.SecondaryScreen

@Composable
fun ProfileScreen(
    profile: UserProfileEntity,
    unreadNotifications: Int,
    onEditProfile: (String, String, String) -> Unit,
    onChangeAvatar: () -> Unit,
    onOpenSecondary: (SecondaryScreen) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    var showEditDialog by remember { mutableStateOf(false) }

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
                    UserAvatar(profile = profile, size = 62.dp, showEditBadge = true, onClick = onChangeAvatar)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.name, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (profile.username.isNotBlank()) {
                            Text("@${profile.username}", style = MaterialTheme.typography.bodySmall, color = AppColors.primary)
                        }
                        if (profile.email.isNotBlank()) {
                            Text(profile.email, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        // Offline Backup & Restore
        item {
            Text("Data & Backup", style = MaterialTheme.typography.labelLarge, color = AppColors.textMuted, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(6.dp))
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
