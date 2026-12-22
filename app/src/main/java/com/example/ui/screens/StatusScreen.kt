package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttributeType
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestCategory
import com.example.data.model.QuestEntity
import com.example.data.model.Rank
import com.example.ui.components.AttributeRadarChart
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HoloPanel
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.RankBadge
import com.example.ui.components.SystemHeaderTag
import com.example.ui.components.auraAccentColor
import com.example.ui.theme.SoloColors

@Composable
fun StatusScreen(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    equippedAuraId: String? = null,
    onAllocateStat: (AttributeType) -> Unit,
    onCompleteQuest: (QuestEntity) -> Unit,
    onOpenAvatarPicker: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenStats: () -> Unit
) {
    val palette = SoloColors
    val haptics = LocalHapticFeedback.current
    val expNeeded = ProgressionCalculator.expRequiredForLevel(player.level)
    val expProgress = (player.currentExp.toFloat() / expNeeded.toFloat()).coerceIn(0f, 1f)
    val rank = player.rank
    val nextRank = Rank.nextRank(rank)
    val hunterClass = ProgressionCalculator.deriveHunterClass(player)
    val powerScore = ProgressionCalculator.calculatePowerScore(player)
    val auraColor = auraAccentColor(equippedAuraId, palette.primary)
    val dailyQuests = quests.filter { it.categoryEnum == QuestCategory.DAILY && !it.isRecoveryQuest }
    val dailyDoneCount = dailyQuests.count { it.isCompleted }
    val dailyProgress = if (dailyQuests.isNotEmpty()) dailyDoneCount.toFloat() / dailyQuests.size.toFloat() else 0f
    val recoveryQuests = quests.filter { it.isRecoveryQuest && !it.isCompleted }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("status_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Player Profile Card (uses matchParentSize so content never clips on larger fonts)
        item {
            HoloPanel(
                accentColor = auraColor,
                contentPadding = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_system_hero),
                        contentDescription = "System portal backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF060D1F).copy(alpha = 0.56f),
                                        Color(0xF0060D1F)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Player Status",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF7DD3FC)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = onOpenThemePicker,
                                    modifier = Modifier.testTag("open_theme_picker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = "Change theme style",
                                        tint = Color(0xFFE2E8F0),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                RankBadge(rank = rank, onDarkSurface = true)
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PlayerAvatar(
                                player = player,
                                size = 64.dp,
                                showEditBadge = true,
                                ringColor = auraColor,
                                onClick = onOpenAvatarPicker,
                                modifier = Modifier.testTag("status_avatar_button")
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = player.name.uppercase(),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color(0xFFF8FAFC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "TITLE: ${player.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFC4B5FD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "LV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xB8CBD5E1)
                                )
                                Text(
                                    text = player.level.toString(),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = auraColor
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "EXP ${player.currentExp} / $expNeeded",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFF8FAFC)
                            )
                            Text(
                                text = if (nextRank != null) "NEXT: ${nextRank.displayName} (LV.${nextRank.minLevel})"
                                else "MAX RANK REACHED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (nextRank == null) Color(0xFFFCD34D) else Color(0xB8CBD5E1)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        GlowingProgressBar(
                            progress = expProgress,
                            startColor = auraColor,
                            endColor = palette.secondary,
                            trackColor = Color.White.copy(alpha = 0.16f),
                            height = 9.dp
                        )

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color(hunterClass.colorHex).copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color(hunterClass.colorHex).copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "CLASS: ${hunterClass.name.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(hunterClass.colorHex),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "PWR $powerScore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF8FAFC),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // KPI Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChipCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.LocalFireDepartment,
                    value = "${player.streakDays}d",
                    label = "STREAK",
                    accent = palette.tertiary
                )
                StatChipCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.TaskAlt,
                    value = player.totalQuestsCompleted.toString(),
                    label = "CLEARED",
                    accent = palette.primary
                )
                StatChipCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Schedule,
                    value = "${player.totalFocusMinutes}m",
                    label = "FOCUS",
                    accent = palette.secondary
                )
            }
        }

        // Penalty Zone Alert Banner (matchParentSize prevents clipping on wrapped text)
        if (player.penaltyActive && recoveryQuests.isNotEmpty()) {
            item {
                HoloPanel(
                    accentColor = palette.danger,
                    contentPadding = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_penalty_gate),
                            contentDescription = "Penalty Zone warning gate",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF0A060C).copy(alpha = 0.92f),
                                            palette.danger.copy(alpha = 0.30f)
                                        )
                                    )
                                )
                        )
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Warning",
                                    tint = Color(0xFFFB7185),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Recovery Mode Active",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFB7185)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = player.penaltyReason.ifBlank {
                                    "Complete ${recoveryQuests.size} healthy recovery step(s) to restore normal status."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF8FAFC)
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onOpenQuests,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFB7185),
                                    contentColor = Color(0xFF060912)
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_penalty_recovery_button")
                            ) {
                                Text(
                                    text = "View Recovery (${recoveryQuests.size})",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        // Status Window: 6-Stat Radar + Distribution
        item {
            HoloPanel(
                accentColor = palette.primary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SystemHeaderTag(
                        label = "STATUS WINDOW",
                        trailing = {
                            Surface(
                                color = if (player.availableStatPoints > 0) palette.primarySoft else palette.innerTileBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (player.availableStatPoints > 0) palette.primary.copy(alpha = 0.5f) else palette.borderSubtle
                                ),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${player.availableStatPoints} pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (player.availableStatPoints > 0) palette.primary else palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    AttributeRadarChart(
                        player = player,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    AttributeType.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { attr ->
                                AttributeUpgradeTile(
                                    attribute = attr,
                                    value = player.statValue(attr),
                                    canUpgrade = player.availableStatPoints > 0,
                                    onUpgrade = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAllocateStat(attr)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Quest Preview + Sweep Bonus Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SystemHeaderTag(
                    label = "DAILY PROTOCOL",
                    trailing = {
                        TextButton(
                            onClick = onOpenQuests,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = "VIEW ALL →",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary
                            )
                        }
                    }
                )
                if (dailyQuests.isNotEmpty()) {
                    HoloPanel(
                        accentColor = if (dailyDoneCount == dailyQuests.size) palette.success else palette.primary,
                        contentPadding = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$dailyDoneCount / ${dailyQuests.size} dailies cleared",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (dailyDoneCount == dailyQuests.size) "Sweep Bonus Claimed!" else "All Clear: +100 EXP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dailyDoneCount == dailyQuests.size) palette.success else palette.tertiary
                                )
                            }
                            GlowingProgressBar(
                                progress = dailyProgress,
                                startColor = if (dailyDoneCount == dailyQuests.size) palette.success else palette.primary,
                                endColor = palette.secondary,
                                height = 6.dp
                            )
                        }
                    }
                }
            }
        }

        items(dailyQuests.take(4), key = { it.id }) { quest ->
            HoloPanel(
                accentColor = if (quest.isCompleted) palette.success else Color(quest.attributeEnum.colorHex),
                contentPadding = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !quest.isCompleted) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCompleteQuest(quest)
                    }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (quest.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                        contentDescription = if (quest.isCompleted) "Completed" else "Pending quest",
                        tint = if (quest.isCompleted) palette.success else palette.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quest.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (quest.isCompleted) palette.textSecondary else palette.textPrimary
                        )
                        Text(
                            text = "+${quest.expReward} EXP • ${quest.primaryAttribute} • ${quest.difficultyEnum.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (quest.isCompleted) palette.success else palette.textSecondary
                        )
                    }
                    if (!quest.isCompleted) {
                        Text(
                            text = "CLEAR",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }

        // Quick Actions Footer: Focus Timer & Analytics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HoloPanel(
                    accentColor = palette.secondary,
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenFocus)
                        .testTag("quick_focus_card")
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "Focus Timer",
                            tint = palette.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Focus Timer",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Deep work & bonus EXP",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                HoloPanel(
                    accentColor = palette.tertiary,
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenStats)
                        .testTag("quick_stats_card")
                ) {
                    Column {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = "Analytics & Themes",
                            tint = palette.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ranks & Themes",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Charts, badges & styles",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChipCard(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    HoloPanel(
        accentColor = accent,
        contentPadding = 12.dp,
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun AttributeUpgradeTile(
    attribute: AttributeType,
    value: Int,
    canUpgrade: Boolean,
    onUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    val color = Color(attribute.colorHex)
    Surface(
        modifier = modifier,
        color = palette.innerTileBg,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attribute.code,
                    style = MaterialTheme.typography.labelMedium,
                    color = color
                )
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            IconButton(
                onClick = onUpgrade,
                enabled = canUpgrade,
                modifier = Modifier.testTag("upgrade_${attribute.code.lowercase()}_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Upgrade ${attribute.displayName}",
                    tint = if (canUpgrade) color else palette.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
