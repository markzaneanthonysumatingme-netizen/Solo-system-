package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.AlarmEntity
import com.example.data.model.AlarmTone
import com.example.data.model.DayScheduleHelper
import com.example.data.model.DomainCalculators
import com.example.data.model.FocusSessionEntity
import com.example.data.model.HabitEntity
import com.example.data.model.HabitLogEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.TaskEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.ClockSettings
import com.example.ui.components.AppProgressBar
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CurrencyPickerDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.LocalUse24HourFormat
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.TimeRangeSelectorRow
import com.example.ui.components.TimeSelectorField
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils


@Composable
fun AudioSettingsScreen(
    profile: UserProfileEntity,
    onUpdateAudio: (Boolean, Boolean, Float, Float, Float, Boolean, String) -> Unit,
    onPreviewTone: (AlarmTone) -> Unit,
    onBack: () -> Unit
) {
    var soundOn by remember(profile.soundEnabled) { mutableStateOf(profile.soundEnabled) }
    var musicOn by remember(profile.musicEnabled) { mutableStateOf(profile.musicEnabled) }
    var muted by remember(profile.isMuted) { mutableStateOf(profile.isMuted) }
    var master by remember(profile.masterVolume) { mutableFloatStateOf(profile.masterVolume) }
    var sfx by remember(profile.sfxVolume) { mutableFloatStateOf(profile.sfxVolume) }
    var music by remember(profile.musicVolume) { mutableFloatStateOf(profile.musicVolume) }
    var mood by remember(profile.musicMood) { mutableStateOf(profile.musicMood) }

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalTopBar("Audio Settings", onBack)
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MinimalCard {
                    ToggleRow("Sound Feedback", soundOn) { soundOn = it; onUpdateAudio(it, musicOn, master, sfx, music, muted, mood) }
                    ToggleRow("Ambient Focus Audio", musicOn) { musicOn = it; onUpdateAudio(soundOn, it, master, sfx, music, muted, mood) }
                    ToggleRow("Mute All", muted) { muted = it; onUpdateAudio(soundOn, musicOn, master, sfx, music, it, mood) }
                }
            }
            item {
                MinimalCard {
                    Text("Master Volume (${(master * 100).toInt()}%)", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                    Slider(value = master, onValueChange = { master = it }, onValueChangeFinished = { onUpdateAudio(soundOn, musicOn, master, sfx, music, muted, mood) })
                    Text("Effects Volume (${(sfx * 100).toInt()}%)", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                    Slider(value = sfx, onValueChange = { sfx = it }, onValueChangeFinished = { onUpdateAudio(soundOn, musicOn, master, sfx, music, muted, mood) })
                    Text("Ambient Volume (${(music * 100).toInt()}%)", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                    Slider(value = music, onValueChange = { music = it }, onValueChangeFinished = { onUpdateAudio(soundOn, musicOn, master, sfx, music, muted, mood) })
                }
            }
            item {
                MinimalCard {
                    Text("Ambient Mood", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CALM", "FOCUS", "RAIN").forEach { m ->
                            MinimalChip(m.lowercase().replaceFirstChar { it.uppercase() }, mood == m, {
                                mood = m; onUpdateAudio(soundOn, musicOn, master, sfx, music, muted, m)
                            }, Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                MinimalCard {
                    Text("Preview Alarm Tones", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    AlarmTone.entries.forEach { tone ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(tone.label, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                Text(tone.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                            }
                            OutlinedButton(onClick = { onPreviewTone(tone) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Play") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationCenterScreen(
    profile: UserProfileEntity,
    notifications: List<NotificationLogEntity>,
    clockSettings: ClockSettings = ClockSettings(),
    onUpdatePrefs: (Boolean, Boolean, Boolean, Boolean, Boolean, Int, Int) -> Unit,
    onUpdateQuietHours: (Boolean, Int, Int, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onUpdateFocusReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    var activePicker by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalTopBar(
            title = "Notifications",
            onBack = onBack,
            trailing = {
                if (notifications.isNotEmpty()) {
                    TextButton(onClick = onClearAll, modifier = Modifier.heightIn(min = 48.dp)) { Text("Clear", color = AppColors.danger) }
                }
            }
        )
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MinimalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Reminder Preferences", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                        ToggleRow("Daily Summary", profile.notifDailyEnabled) { onUpdatePrefs(it, profile.notifFocusEnabled, profile.notifDeadlineEnabled, profile.notifResetEnabled, profile.notifStreakEnabled, profile.reminderHour, profile.reminderMinute) }
                        if (profile.notifDailyEnabled) {
                            TimeSelectorField(
                                label = "Daily Reminder Time",
                                hour = profile.reminderHour,
                                minute = profile.reminderMinute,
                                onClick = { activePicker = "DAILY" },
                                testTag = "notif_daily_time_selector"
                            )
                        }
                        ToggleRow("Focus Timer Complete", profile.notifFocusEnabled) { onUpdatePrefs(profile.notifDailyEnabled, it, profile.notifDeadlineEnabled, profile.notifResetEnabled, profile.notifStreakEnabled, profile.reminderHour, profile.reminderMinute) }
                        if (profile.notifFocusEnabled) {
                            TimeSelectorField(
                                label = "Focus Reminder Time",
                                hour = clockSettings.focusReminderHour,
                                minute = clockSettings.focusReminderMinute,
                                onClick = { activePicker = "FOCUS" },
                                testTag = "notif_focus_time_selector"
                            )
                        }
                        ToggleRow("Upcoming Deadlines", profile.notifDeadlineEnabled) { onUpdatePrefs(profile.notifDailyEnabled, profile.notifFocusEnabled, it, profile.notifResetEnabled, profile.notifStreakEnabled, profile.reminderHour, profile.reminderMinute) }
                        ToggleRow("Consistency Check-In", profile.notifStreakEnabled) { onUpdatePrefs(profile.notifDailyEnabled, profile.notifFocusEnabled, profile.notifDeadlineEnabled, profile.notifResetEnabled, it, profile.reminderHour, profile.reminderMinute) }
                    }
                }
            }
            item {
                MinimalCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quiet Hours", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                        Text(
                            "Silence non-alarm notification reminders during this window. Alarms still ring.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textSecondary
                        )
                        ToggleRow("Enable Quiet Hours", clockSettings.quietHoursEnabled) { enabled ->
                            onUpdateQuietHours(
                                enabled,
                                clockSettings.quietStartHour,
                                clockSettings.quietStartMinute,
                                clockSettings.quietEndHour,
                                clockSettings.quietEndMinute
                            )
                        }
                        if (clockSettings.quietHoursEnabled) {
                            TimeRangeSelectorRow(
                                startLabel = "Start",
                                startHour = clockSettings.quietStartHour,
                                startMinute = clockSettings.quietStartMinute,
                                onPickStart = { activePicker = "QUIET_START" },
                                endLabel = "End",
                                endHour = clockSettings.quietEndHour,
                                endMinute = clockSettings.quietEndMinute,
                                onPickEnd = { activePicker = "QUIET_END" },
                                startTestTag = "quiet_hours_start_selector",
                                endTestTag = "quiet_hours_end_selector"
                            )
                        }
                    }
                }
            }
            if (notifications.isEmpty()) {
                item { EmptyState(Icons.Rounded.Notifications, "All caught up", "No notifications logged yet.") }
            } else {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent Alerts", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                        TextButton(onClick = onMarkAllRead, modifier = Modifier.heightIn(min = 48.dp)) { Text("Mark Read", color = AppColors.primary) }
                    }
                }
                items(notifications.take(30), key = { it.id }) { n ->
                    val use24Hour = LocalUse24HourFormat.current
                    val tsPattern = if (use24Hour) "MMM d · HH:mm" else "MMM d · h:mm a"
                    MinimalCard(padding = PaddingValues(12.dp)) {
                        Text(n.title, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                        Text(n.message, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        Text(DateTimeUtils.formatDateFromMs(n.timestamp, tsPattern), style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                    }
                }
            }
        }
    }

    when (activePicker) {
        "DAILY" -> CircularClockTimePickerDialog(
            title = "Daily Reminder Time",
            initialHour = profile.reminderHour,
            initialMinute = profile.reminderMinute,
            onConfirm = { h, m ->
                onUpdatePrefs(
                    profile.notifDailyEnabled,
                    profile.notifFocusEnabled,
                    profile.notifDeadlineEnabled,
                    profile.notifResetEnabled,
                    profile.notifStreakEnabled,
                    h,
                    m
                )
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
        "FOCUS" -> CircularClockTimePickerDialog(
            title = "Focus Reminder Time",
            initialHour = clockSettings.focusReminderHour,
            initialMinute = clockSettings.focusReminderMinute,
            onConfirm = { h, m ->
                onUpdateFocusReminderTime(h, m)
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
        "QUIET_START" -> CircularClockTimePickerDialog(
            title = "Quiet Hours Start",
            initialHour = clockSettings.quietStartHour,
            initialMinute = clockSettings.quietStartMinute,
            onConfirm = { h, m ->
                onUpdateQuietHours(true, h, m, clockSettings.quietEndHour, clockSettings.quietEndMinute)
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
        "QUIET_END" -> CircularClockTimePickerDialog(
            title = "Quiet Hours End",
            initialHour = clockSettings.quietEndHour,
            initialMinute = clockSettings.quietEndMinute,
            onConfirm = { h, m ->
                onUpdateQuietHours(true, clockSettings.quietStartHour, clockSettings.quietStartMinute, h, m)
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
    }
}

@Composable
fun AccountSecurityScreen(
    profile: UserProfileEntity,
    onSetPasscode: (String, String) -> Boolean,
    onDisablePasscode: (String) -> Boolean,
    onLockNow: () -> Unit,
    onBack: () -> Unit
) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalTopBar("Account & Security", onBack)
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MinimalCard {
                    Text("Local Account Security", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Your profile and data are stored locally on this device (no cloud account server is connected). You can optionally protect app access with a salted PBKDF2-hashed passcode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.textSecondary
                    )
                }
            }
            item {
                MinimalCard {
                    Text(if (profile.passcodeEnabled) "Change or Disable Passcode" else "Enable Passcode Lock", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    if (profile.passcodeEnabled) {
                        OutlinedTextField(
                            value = current,
                            onValueChange = { current = it },
                            label = { Text("Current passcode") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = glassOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = next,
                        onValueChange = { next = it },
                        label = { Text("New passcode (min 4 characters)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { if (onSetPasscode(current, next)) { current = ""; next = "" } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(if (profile.passcodeEnabled) "Update Passcode" else "Enable Lock") }
                    if (profile.passcodeEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onLockNow, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Lock Session") }
                            OutlinedButton(
                                onClick = { if (onDisablePasscode(current)) { current = ""; next = "" } },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Disable Lock", color = AppColors.danger) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeneralSettingsScreen(
    profile: UserProfileEntity,
    onSetCurrency: (String) -> Unit,
    onUpdateDashboard: ((UserProfileEntity) -> UserProfileEntity) -> Unit,
    onResetAllData: () -> Unit,
    onBack: () -> Unit
) {
    var showCurrency by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalTopBar("General Settings", onBack)
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                MinimalCard(onClick = { showCurrency = true }) {
                    Text("Default Currency", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Text("Used as default when creating new wallets and savings goals: ${profile.preferredCurrencyCode}", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                }
            }
            item {
                MinimalCard {
                    Text("Dashboard Widgets", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    ToggleRow("Pinned Countdown", profile.showPinnedCountdown) { v -> onUpdateDashboard { it.copy(showPinnedCountdown = v) } }
                    ToggleRow("Active Personal Goal", profile.showActiveGoal) { v -> onUpdateDashboard { it.copy(showActiveGoal = v) } }
                    ToggleRow("Active Savings Goal", profile.showActiveSavings) { v -> onUpdateDashboard { it.copy(showActiveSavings = v) } }
                    ToggleRow("Daily Schedule", profile.showDailySchedule) { v -> onUpdateDashboard { it.copy(showDailySchedule = v) } }
                    ToggleRow("Upcoming Tasks", profile.showUpcomingTasks) { v -> onUpdateDashboard { it.copy(showUpcomingTasks = v) } }
                    ToggleRow("Important Reminders", profile.showImportantReminders) { v -> onUpdateDashboard { it.copy(showImportantReminders = v) } }
                    ToggleRow("Weekly Progress", profile.showWeeklyProgress) { v -> onUpdateDashboard { it.copy(showWeeklyProgress = v) } }
                    ToggleRow("Sleep Summary", profile.showSleepSummary) { v -> onUpdateDashboard { it.copy(showSleepSummary = v) } }
                }
            }
            item {
                MinimalCard {
                    Text("Reset Data", style = MaterialTheme.typography.titleMedium, color = AppColors.danger)
                    Spacer(Modifier.height(4.dp))
                    Text("Deletes local records, profile details, local passcode, alarms/reminders, custom list ordering, and preferences for the current workspace only. Other accounts and cloud backups are kept. For signed-in accounts, cloud sync pauses automatically until you choose to restore from cloud or replace the cloud backup.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showResetConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.danger, contentColor = androidx.compose.ui.graphics.Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Reset All Local Data") }
                }
            }
        }
    }

    if (showCurrency) {
        CurrencyPickerDialog(profile.preferredCurrencyCode, { onSetCurrency(it.code) }, { showCurrency = false })
    }
    if (showResetConfirm) {
        ConfirmDeleteDialog(
            title = "Reset All Local Data?",
            message = "This permanently clears local records, profile details, local passcode, scheduled alarms/reminders, custom list order, and app preferences for this workspace only. Other accounts on this device and cloud backups are not deleted. For signed-in accounts, cloud sync will pause automatically so your existing cloud backup stays preserved until you choose Restore from Cloud or Resume Sync (Replace Cloud Backup).",
            confirmLabel = "Reset",
            onConfirm = { onResetAllData(); showResetConfirm = false },
            onDismiss = { showResetConfirm = false }
        )
    }
}

@Composable
fun StatisticsScreen(
    habits: List<HabitEntity>,
    habitLogs: List<HabitLogEntity>,
    tasks: List<TaskEntity>,
    focusSessions: List<FocusSessionEntity>,
    onBack: () -> Unit
) {
    val today = DateTimeUtils.localEpochDay()
    val completedTasks = tasks.count { it.isCompleted }
    val remainingTasks = tasks.count { !it.isCompleted && !it.isArchived }
    val weeklyHabitPct = DomainCalculators.habitCompletionRate(habits, habitLogs, 7, today)
    val monthlyHabitPct = DomainCalculators.habitCompletionRate(habits, habitLogs, 30, today)
    val bestStreak = habits.maxOfOrNull { it.longestStreak } ?: 0
    val focusMinsWeek = focusSessions.filter { it.epochDay in (today - 6)..today }.sumOf { it.completedMinutes }

    Column(modifier = Modifier.fillMaxSize()) {
        MinimalTopBar("Productivity Statistics", onBack)
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MinimalCard(modifier = Modifier.weight(1f)) {
                        Text("Tasks Done", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                        Text("$completedTasks", style = MaterialTheme.typography.headlineMedium, color = AppColors.textPrimary)
                        Text("$remainingTasks remaining", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    }
                    MinimalCard(modifier = Modifier.weight(1f)) {
                        Text("Focus (7d)", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                        Text("${focusMinsWeek}m", style = MaterialTheme.typography.headlineMedium, color = AppColors.primary)
                        Text("Best streak ${bestStreak}d", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    }
                }
            }
            item {
                MinimalCard {
                    Text("Habit Consistency", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    Text("Last 7 days · $weeklyHabitPct%", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    AppProgressBar(weeklyHabitPct / 100f)
                    Spacer(Modifier.height(12.dp))
                    Text("Last 30 days · $monthlyHabitPct%", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    AppProgressBar(monthlyHabitPct / 100f)
                }
            }
            item {
                MinimalCard {
                    Text("Weekly Habit Activity", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    val days = (6 downTo 0).map { today - it }
                    val maxCount = days.maxOfOrNull { d -> habitLogs.count { it.epochDay == d } }?.coerceAtLeast(1) ?: 1
                    Row(modifier = Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        days.forEach { d ->
                            val count = habitLogs.count { it.epochDay == d }
                            val h = ((count.toFloat() / maxCount.toFloat()) * 72f).coerceAtLeast(6f)
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text("$count", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(h.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (count > 0) AppColors.primary else AppColors.trackBg)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(DateTimeUtils.formatDate(d, "EEE"), style = MaterialTheme.typography.labelSmall, color = AppColors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
