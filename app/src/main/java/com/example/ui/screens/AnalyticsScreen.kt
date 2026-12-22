package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AchievementEntity
import com.example.data.model.AttributeType
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestEntity
import com.example.data.model.SystemRewardEntity
import com.example.ui.components.ActivityHeatmapCard
import com.example.ui.components.CompletionArcRing
import com.example.ui.components.GlassStyleSelector
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HoloPanel
import com.example.ui.components.HolographicBarChart
import com.example.ui.components.HolographicLineChart
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.ThemeSwatchGrid
import com.example.ui.components.auraAccentColor
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.SoloColors
import com.example.ui.theme.SoloThemeStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private enum class StatsSubTab(val label: String) {
    ANALYTICS("Analytics"),
    BADGES("Badges"),
    SETTINGS("System")
}

private enum class TimeWindow(val label: String, val days: Int) {
    DAILY("Daily", 1),
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30)
}

@Composable
fun AnalyticsScreen(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    focusSessions: List<FocusSessionEntity>,
    expHistory: List<ExpHistoryEntity>,
    achievements: List<AchievementEntity>,
    rewards: List<SystemRewardEntity>,
    hasNotifPermission: Boolean,
    selectedTheme: SoloThemeStyle,
    selectedGlass: GlassSurfaceStyle,
    equippedAuraId: String?,
    onSelectTheme: (SoloThemeStyle) -> Unit,
    onSelectGlassStyle: (GlassSurfaceStyle) -> Unit,
    onRequestNotifPermission: () -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onUpdatePlayerName: (String) -> Unit,
    onUpdateDailyTarget: (Int) -> Unit,
    onEquipReward: (SystemRewardEntity) -> Unit,
    onSaveNotifPrefs: (Boolean, Boolean, Boolean, Boolean, Boolean, Int, Int) -> Unit,
    onSendTestNotif: () -> Unit,
    onTriggerDailyReset: () -> Unit,
    onTriggerPenaltyDemo: () -> Unit,
    onResetAllProgress: () -> Unit
) {
    val palette = SoloColors
    var subTab by remember { mutableStateOf(StatsSubTab.ANALYTICS) }
    var window by remember { mutableStateOf(TimeWindow.WEEKLY) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatsSubTab.entries.forEach { tab ->
                val selected = subTab == tab
                FilterChip(
                    selected = selected,
                    onClick = { subTab = tab },
                    shape = RoundedCornerShape(50),
                    label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.primarySoft,
                        selectedLabelColor = palette.primary,
                        containerColor = palette.chipUnselectedBg,
                        labelColor = palette.textSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = palette.borderSubtle,
                        selectedBorderColor = palette.primary.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("stats_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (subTab) {
            StatsSubTab.ANALYTICS -> AnalyticsTabContent(
                player = player,
                quests = quests,
                focusSessions = focusSessions,
                expHistory = expHistory,
                window = window,
                onWindowChange = { window = it }
            )
            StatsSubTab.BADGES -> BadgesRewardsContent(
                achievements = achievements,
                rewards = rewards,
                onEquipReward = onEquipReward
            )
            StatsSubTab.SETTINGS -> SystemSettingsContent(
                player = player,
                quests = quests,
                hasNotifPermission = hasNotifPermission,
                selectedTheme = selectedTheme,
                selectedGlass = selectedGlass,
                equippedAuraId = equippedAuraId,
                onSelectTheme = onSelectTheme,
                onSelectGlassStyle = onSelectGlassStyle,
                onRequestNotifPermission = onRequestNotifPermission,
                onOpenAvatarPicker = onOpenAvatarPicker,
                onUpdatePlayerName = onUpdatePlayerName,
                onUpdateDailyTarget = onUpdateDailyTarget,
                onSaveNotifPrefs = onSaveNotifPrefs,
                onSendTestNotif = onSendTestNotif,
                onTriggerDailyReset = onTriggerDailyReset,
                onTriggerPenaltyDemo = onTriggerPenaltyDemo,
                onResetAllProgress = onResetAllProgress
            )
        }
    }
}

@Composable
private fun AnalyticsTabContent(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    focusSessions: List<FocusSessionEntity>,
    expHistory: List<ExpHistoryEntity>,
    window: TimeWindow,
    onWindowChange: (TimeWindow) -> Unit
) {
    val palette = SoloColors
    val today = ProgressionCalculator.localEpochDay()
    val startDay = today - (window.days - 1)

    val windowExp = expHistory.filter { it.epochDay >= startDay }.sumOf { it.amount }
    val windowFocus = focusSessions.filter { it.epochDay >= startDay }.sumOf { it.completedMinutes }
    val completedQuests = quests.count { it.isCompleted }
    val completionRate = ProgressionCalculator.calculateCompletionRate(completedQuests, quests.size)

    val bucketCount = when (window) {
        TimeWindow.DAILY -> 6
        TimeWindow.WEEKLY -> 7
        TimeWindow.MONTHLY -> 6
    }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale.US) }
    val expLabels = mutableListOf<String>()
    val expValues = mutableListOf<Float>()
    val focusValues = mutableListOf<Float>()

    for (i in 0 until bucketCount) {
        when (window) {
            TimeWindow.DAILY -> {
                val startH = i * 4
                expLabels.add("${startH}h")
                val cal = Calendar.getInstance()
                val slotExp = expHistory.filter {
                    if (it.epochDay != today) false
                    else {
                        cal.timeInMillis = it.timestamp
                        cal.get(Calendar.HOUR_OF_DAY) in startH until (startH + 4)
                    }
                }.sumOf { it.amount }
                val slotFocus = focusSessions.filter {
                    if (it.epochDay != today) false
                    else {
                        cal.timeInMillis = it.completedAt
                        cal.get(Calendar.HOUR_OF_DAY) in startH until (startH + 4)
                    }
                }.sumOf { it.completedMinutes }
                expValues.add(slotExp.toFloat())
                focusValues.add(slotFocus.toFloat())
            }
            TimeWindow.WEEKLY -> {
                val day = today - (6 - i)
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -(6 - i)) }
                expLabels.add(dayFmt.format(cal.time).take(2).uppercase())
                expValues.add(expHistory.filter { it.epochDay == day }.sumOf { it.amount }.toFloat())
                focusValues.add(focusSessions.filter { it.epochDay == day }.sumOf { it.completedMinutes }.toFloat())
            }
            TimeWindow.MONTHLY -> {
                val chunkStart = today - 29 + i * 5
                val chunkEnd = chunkStart + 4
                expLabels.add("W${i + 1}")
                expValues.add(expHistory.filter { it.epochDay in chunkStart..chunkEnd }.sumOf { it.amount }.toFloat())
                focusValues.add(focusSessions.filter { it.epochDay in chunkStart..chunkEnd }.sumOf { it.completedMinutes }.toFloat())
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeWindow.entries.forEach { w ->
                    val selected = window == w
                    FilterChip(
                        selected = selected,
                        onClick = { onWindowChange(w) },
                        shape = RoundedCornerShape(50),
                        label = { Text(w.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primarySoft,
                            selectedLabelColor = palette.primary,
                            containerColor = palette.chipUnselectedBg,
                            labelColor = palette.textSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = palette.borderSubtle,
                            selectedBorderColor = palette.primary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        // KPI Row + Completion Ring
        item {
            HoloPanel(accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column {
                            Text("EXP GAINED (${window.label.uppercase()})", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Text("+$windowExp EXP", style = MaterialTheme.typography.headlineMedium, color = palette.primary)
                        }
                        Column {
                            Text("FOCUS TIME", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Text("${windowFocus} MIN", style = MaterialTheme.typography.headlineMedium, color = palette.secondary)
                        }
                        Column {
                            Text("TOTAL LIFETIME EXP", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Text("${player.totalExp}", style = MaterialTheme.typography.titleLarge, color = palette.tertiary)
                        }
                    }
                    CompletionArcRing(
                        percentage = completionRate,
                        label = "${(completionRate * 100).roundToInt()}%",
                        subtitle = "$completedQuests/${quests.size} QUESTS"
                    )
                }
            }
        }

        // 28-Day Consistency Heatmap
        item {
            ActivityHeatmapCard(expHistory = expHistory)
        }

        // EXP History Line Chart
        item {
            HoloPanel(accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Column {
                    SystemHeaderTag(label = "EXP HISTORY")
                    Spacer(Modifier.height(8.dp))
                    HolographicLineChart(
                        labels = expLabels,
                        values = expValues,
                        lineColor = palette.primary,
                        fillColor = palette.secondary
                    )
                }
            }
        }

        // Focus Time Bar Chart
        item {
            HoloPanel(accentColor = palette.secondary, modifier = Modifier.fillMaxWidth()) {
                Column {
                    SystemHeaderTag(label = "FOCUS MINUTES", accentColor = palette.secondary)
                    Spacer(Modifier.height(8.dp))
                    HolographicBarChart(
                        labels = expLabels,
                        values = focusValues,
                        barStart = palette.primary,
                        barEnd = palette.secondary
                    )
                }
            }
        }

        // Attribute Progression Breakdown
        item {
            HoloPanel(accentColor = palette.tertiary, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SystemHeaderTag(label = "ATTRIBUTE PROGRESSION", accentColor = palette.tertiary)
                    val maxStat = AttributeType.entries.maxOf { player.statValue(it) }.coerceAtLeast(25)
                    AttributeType.entries.forEach { attr ->
                        val v = player.statValue(attr)
                        val c = Color(attr.colorHex)
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${attr.code} • ${attr.displayName}", style = MaterialTheme.typography.labelMedium, color = c)
                                Text(v.toString(), style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            GlowingProgressBar(
                                progress = v.toFloat() / maxStat.toFloat(),
                                startColor = c,
                                endColor = c.copy(alpha = 0.45f),
                                height = 6.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgesRewardsContent(
    achievements: List<AchievementEntity>,
    rewards: List<SystemRewardEntity>,
    onEquipReward: (SystemRewardEntity) -> Unit
) {
    val palette = SoloColors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SystemHeaderTag(label = "UNLOCKABLE TITLES & AURAS", accentColor = palette.tertiary)
        }
        items(rewards, key = { it.id }) { reward ->
            HoloPanel(
                accentColor = if (reward.isUnlocked) palette.tertiary else palette.textMuted,
                contentPadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (reward.isUnlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (reward.isUnlocked) palette.tertiary else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(reward.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        val hint = if (reward.rewardType == "AURA") "Avatar Ring Aura" else "Profile Title"
                        Text(
                            "$hint • LV.${reward.requiredLevel} — ${reward.description}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    if (reward.isUnlocked) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onEquipReward(reward) },
                            enabled = !reward.isEquipped,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (reward.isEquipped) palette.success else palette.primary,
                                contentColor = palette.onPrimary,
                                disabledContainerColor = palette.success.copy(alpha = 0.2f),
                                disabledContentColor = palette.success
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = if (reward.isEquipped) "Equipped" else "Equip",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            SystemHeaderTag(label = "ACHIEVEMENTS", accentColor = palette.primary)
        }
        items(achievements, key = { it.id }) { ach ->
            val p = (ach.currentProgress.toFloat() / ach.requiredValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            HoloPanel(
                accentColor = if (ach.isUnlocked) palette.success else palette.primary,
                contentPadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (ach.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (ach.isUnlocked) palette.success else palette.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ach.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(ach.description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        Text(
                            text = "+${ach.expReward} EXP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ach.isUnlocked) palette.success else palette.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    GlowingProgressBar(
                        progress = p,
                        startColor = if (ach.isUnlocked) palette.success else palette.primary,
                        endColor = palette.secondary,
                        height = 5.dp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${ach.currentProgress.coerceAtMost(ach.requiredValue)} / ${ach.requiredValue}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemSettingsContent(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    hasNotifPermission: Boolean,
    selectedTheme: SoloThemeStyle,
    selectedGlass: GlassSurfaceStyle,
    equippedAuraId: String?,
    onSelectTheme: (SoloThemeStyle) -> Unit,
    onSelectGlassStyle: (GlassSurfaceStyle) -> Unit,
    onRequestNotifPermission: () -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onUpdatePlayerName: (String) -> Unit,
    onUpdateDailyTarget: (Int) -> Unit,
    onSaveNotifPrefs: (Boolean, Boolean, Boolean, Boolean, Boolean, Int, Int) -> Unit,
    onSendTestNotif: () -> Unit,
    onTriggerDailyReset: () -> Unit,
    onTriggerPenaltyDemo: () -> Unit,
    onResetAllProgress: () -> Unit
) {
    val palette = SoloColors
    val context = LocalContext.current
    var showResetConfirm by remember { mutableStateOf(false) }
    var nameInput by remember(player.name) { mutableStateOf(player.name) }
    var targetMins by remember(player.dailyFocusTargetMinutes) { mutableIntStateOf(player.dailyFocusTargetMinutes) }

    var dailyOn by remember(player.notifDailyEnabled) { mutableStateOf(player.notifDailyEnabled) }
    var focusOn by remember(player.notifFocusEnabled) { mutableStateOf(player.notifFocusEnabled) }
    var deadlineOn by remember(player.notifDeadlineEnabled) { mutableStateOf(player.notifDeadlineEnabled) }
    var resetOn by remember(player.notifResetEnabled) { mutableStateOf(player.notifResetEnabled) }
    var streakOn by remember(player.notifStreakEnabled) { mutableStateOf(player.notifStreakEnabled) }
    var reminderHour by remember(player.reminderHour) { mutableIntStateOf(player.reminderHour) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Appearance / Theme Styles
        item {
            HoloPanel(accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SystemHeaderTag(label = "APPEARANCE")
                    Text(
                        text = "Color Palette",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    ThemeSwatchGrid(
                        selectedTheme = selectedTheme,
                        onSelectTheme = onSelectTheme
                    )
                    Text(
                        text = "Glass Surface",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    GlassStyleSelector(
                        selectedGlass = selectedGlass,
                        onSelectGlass = onSelectGlassStyle
                    )
                }
            }
        }

        // Player Profile Config
        item {
            HoloPanel(accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SystemHeaderTag(label = "PLAYER IDENTITY")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PlayerAvatar(
                            player = player,
                            size = 64.dp,
                            showEditBadge = true,
                            ringColor = auraAccentColor(equippedAuraId, palette.primary),
                            onClick = onOpenAvatarPicker,
                            modifier = Modifier.testTag("settings_avatar_button")
                        )
                        OutlinedButton(
                            onClick = onOpenAvatarPicker,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("change_photo_button")
                        ) {
                            Text(
                                text = "Change Photo",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primary
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Player Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedLabelColor = palette.primary,
                            unfocusedLabelColor = palette.textSecondary,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_name_input")
                    )
                    Button(
                        onClick = { onUpdatePlayerName(nameInput) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Identity", style = MaterialTheme.typography.labelLarge)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("DAILY FOCUS TARGET", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text("${targetMins} MIN", style = MaterialTheme.typography.labelMedium, color = palette.secondary)
                    }
                    Slider(
                        value = targetMins.toFloat(),
                        onValueChange = { targetMins = (it / 5f).roundToInt() * 5 },
                        onValueChangeFinished = { onUpdateDailyTarget(targetMins) },
                        valueRange = 15f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.secondary,
                            activeTrackColor = palette.secondary,
                            inactiveTrackColor = palette.trackBg
                        )
                    )
                }
            }
        }

        // Notifications Config
        item {
            HoloPanel(accentColor = palette.secondary, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SystemHeaderTag(label = "NOTIFICATIONS", accentColor = palette.secondary)
                    if (!hasNotifPermission) {
                        Surface(
                            color = palette.danger.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.danger),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Permission disabled",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = onRequestNotifPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.danger,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("ALLOW", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    NotifToggleRow("Daily Quest Reminders", dailyOn) { dailyOn = it }
                    NotifToggleRow("Focus Timer Reminders", focusOn) { focusOn = it }
                    NotifToggleRow("Quest Deadline Alerts", deadlineOn) { deadlineOn = it }
                    NotifToggleRow("Daily Reset Alert", resetOn) { resetOn = it }
                    NotifToggleRow("Streak Updates", streakOn) { streakOn = it }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("REMINDER HOUR", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text(
                            String.format(Locale.US, "%02d:%02d", reminderHour, player.reminderMinute),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                    Slider(
                        value = reminderHour.toFloat(),
                        onValueChange = { reminderHour = it.roundToInt() },
                        valueRange = 5f..22f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.trackBg
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                onSaveNotifPrefs(dailyOn, focusOn, deadlineOn, resetOn, streakOn, reminderHour, player.reminderMinute)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Save Schedule", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onSendTestNotif,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = "Send test alert",
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Cycle & Recovery Tools
        item {
            HoloPanel(accentColor = palette.danger, modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SystemHeaderTag(label = "CYCLE & RECOVERY TOOLS", accentColor = palette.danger)
                    Text(
                        text = "Daily quests reset automatically each midnight. Missed dailies assign safe, healthy recovery steps instead of harmful punishments.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    OutlinedButton(
                        onClick = onTriggerDailyReset,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Run Daily Reset Now", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                    OutlinedButton(
                        onClick = onTriggerPenaltyDemo,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Assign Recovery Challenge", style = MaterialTheme.typography.labelMedium, color = palette.danger)
                    }
                    OutlinedButton(
                        onClick = {
                            val summary = ProgressionCalculator.buildShareSummaryText(
                                player = player,
                                completedQuests = quests.count { it.isCompleted },
                                totalQuests = quests.size
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Hunter Card"))
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_hunter_card_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Hunter Card", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_progress_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset All Progress", style = MaterialTheme.typography.labelMedium, color = palette.danger)
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = palette.dialogBg,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "Reset All Progress?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = "This resets your level, EXP, quests, focus logs, streaks, and badges back to Level 1. Your name, photo, and theme stay saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAllProgress()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.danger,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun NotifToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = SoloColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = palette.primary,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.trackBg
            )
        )
    }
}
