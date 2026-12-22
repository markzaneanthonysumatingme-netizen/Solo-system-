package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RpgCatalogs
import com.example.data.model.AchievementEntity
import com.example.data.model.AlarmEntity
import com.example.data.model.AttributeType
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.FocusSessionEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestEntity
import com.example.data.model.SkillUnlockEntity
import com.example.data.model.SystemRewardEntity
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.RankBadge
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.SoloColors
import com.example.ui.theme.SoloThemeStyle

enum class ProfileSubPage(val title: String) {
    OVERVIEW("Profile"),
    EVOLUTION("Evolution"),
    SKILLS("Skill Tree"),
    ALARMS("Alarms"),
    AUDIO("Audio Settings"),
    NOTIFICATIONS("Notifications"),
    STATS_SETTINGS("Stats & Settings")
}

@Composable
fun ProfileHubScreen(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    focusSessions: List<FocusSessionEntity>,
    expHistory: List<ExpHistoryEntity>,
    achievements: List<AchievementEntity>,
    rewards: List<SystemRewardEntity>,
    dungeons: List<DungeonProgressEntity>,
    skills: List<SkillUnlockEntity>,
    alarms: List<AlarmEntity>,
    notifications: List<NotificationLogEntity>,
    gearBonuses: Map<AttributeType, Int>,
    hasNotifPermission: Boolean,
    selectedTheme: SoloThemeStyle,
    selectedGlass: GlassSurfaceStyle,
    equippedAuraId: String?,
    onAllocateStat: (AttributeType) -> Unit,
    onUpgradeSkill: (String) -> Unit,
    onSaveAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onSaveAudio: (Boolean, Boolean, Float, Float, Float, Boolean, String) -> Unit,
    onMarkAllNotificationsRead: () -> Unit,
    onClearNotifications: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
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
    var page by remember { mutableStateOf(ProfileSubPage.OVERVIEW) }

    BackHandler(enabled = page != ProfileSubPage.OVERVIEW) {
        page = ProfileSubPage.OVERVIEW
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (page != ProfileSubPage.OVERVIEW) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { page = ProfileSubPage.OVERVIEW }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                }
                Text(page.title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            }
        }

        when (page) {
            ProfileSubPage.OVERVIEW -> ProfileOverviewList(
                player = player,
                gearBonuses = gearBonuses,
                unreadCount = notifications.count { !it.isRead },
                onOpenAvatarPicker = onOpenAvatarPicker,
                onAllocateStat = onAllocateStat,
                onOpenPage = { page = it },
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup
            )
            ProfileSubPage.EVOLUTION -> EvolutionSubScreen(player, dungeons)
            ProfileSubPage.SKILLS -> SkillTreeSubScreen(player, skills, onUpgradeSkill)
            ProfileSubPage.ALARMS -> AlarmsSubScreen(alarms, onSaveAlarm, onToggleAlarm, onDeleteAlarm)
            ProfileSubPage.AUDIO -> AudioSettingsSubScreen(player, onSaveAudio)
            ProfileSubPage.NOTIFICATIONS -> NotificationCenterSubScreen(notifications, onMarkAllNotificationsRead, onClearNotifications)
            ProfileSubPage.STATS_SETTINGS -> AnalyticsScreen(
                player = player,
                quests = quests,
                focusSessions = focusSessions,
                expHistory = expHistory,
                achievements = achievements,
                rewards = rewards,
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
                onEquipReward = onEquipReward,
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
private fun ProfileOverviewList(
    player: PlayerProfileEntity,
    gearBonuses: Map<AttributeType, Int>,
    unreadCount: Int,
    onOpenAvatarPicker: () -> Unit,
    onAllocateStat: (AttributeType) -> Unit,
    onOpenPage: (ProfileSubPage) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = SoloColors
    val evo = RpgCatalogs.evolutionStages.firstOrNull { it.stage == player.evolutionStage } ?: RpgCatalogs.evolutionStages.first()
    val power = ProgressionCalculator.calculatePowerScore(player)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerAvatar(player = player, size = 60.dp, showEditBadge = true, ringColor = palette.primary, onClick = onOpenAvatarPicker)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(player.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text("${player.title} · ${evo.name}", style = MaterialTheme.typography.labelMedium, color = palette.secondary)
                        Text("LV ${player.level} · PWR $power · ${player.gold}G", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    RankBadge(rank = player.rank, onDarkSurface = true)
                }
            }
        }

        // 6 Attributes with base + equipped gear bonus
        item {
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Attributes", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("${player.availableStatPoints} pts", style = MaterialTheme.typography.labelLarge, color = palette.primary)
                    }
                    AttributeType.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            pair.forEach { attr ->
                                val base = player.statValue(attr)
                                val bonus = gearBonuses[attr] ?: 0
                                Surface(
                                    color = palette.surfaceAlt,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(attr.code, style = MaterialTheme.typography.labelSmall, color = Color(attr.colorHex))
                                            Text(
                                                text = if (bonus > 0) "$base (+$bonus)" else "$base",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                        }
                                        IconButton(onClick = { onAllocateStat(attr) }, enabled = player.availableStatPoints > 0) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Add ${attr.code}", tint = if (player.availableStatPoints > 0) palette.primary else palette.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Menu Navigation Rows
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileMenuRow("Evolution Stages", evo.name, Icons.Rounded.AutoAwesome, palette.secondary) { onOpenPage(ProfileSubPage.EVOLUTION) }
                ProfileMenuRow("Skill Tree", "Unlock passive milestones", Icons.Rounded.AutoAwesome, palette.primary) { onOpenPage(ProfileSubPage.SKILLS) }
                ProfileMenuRow("Alarms & Reminders", "Custom alerts with snooze", Icons.Rounded.Alarm, palette.primary) { onOpenPage(ProfileSubPage.ALARMS) }
                ProfileMenuRow("Audio & Music", if (player.isMuted) "Muted" else "SFX ${if (player.soundEnabled) "On" else "Off"}", Icons.Rounded.VolumeUp, palette.primary) { onOpenPage(ProfileSubPage.AUDIO) }
                ProfileMenuRow("Notification Center", if (unreadCount > 0) "$unreadCount unread" else "All caught up", Icons.Rounded.Notifications, palette.secondary) { onOpenPage(ProfileSubPage.NOTIFICATIONS) }
                ProfileMenuRow("Statistics, Titles & Settings", "Heatmap, themes & reset", Icons.Rounded.BarChart, palette.primary) { onOpenPage(ProfileSubPage.STATS_SETTINGS) }
            }
        }

        // Offline Backup / Restore via SAF
        item {
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Local Data Backup", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    Text("100% offline JSON export & restore. Stored locally on your device.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f).height(48.dp).testTag("export_backup_button")) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export")
                        }
                        OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f).height(48.dp).testTag("import_backup_button")) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = "SYSTEM · Offline Real-Life RPG Progression",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ProfileMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = SoloColors
    Surface(
        onClick = onClick,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textMuted)
        }
    }
}
