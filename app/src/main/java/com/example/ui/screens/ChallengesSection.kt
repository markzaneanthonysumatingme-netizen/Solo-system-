package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RpgCatalogs
import com.example.data.model.BossProgressEntity
import com.example.data.model.DungeonProgressEntity
import com.example.ui.components.GlowingProgressBar
import com.example.ui.theme.SoloColors

@Composable
fun DungeonsSection(progressList: List<DungeonProgressEntity>) {
    val palette = SoloColors
    val progressMap = progressList.associateBy { it.dungeonId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Dungeons advance automatically as you complete real-life quests, habits, tasks, training, and focus sessions.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        items(RpgCatalogs.dungeons, key = { it.id }) { dng ->
            val p = progressMap[dng.id]
            val stageIdx = p?.currentStage ?: 0
            val cleared = p?.completedCount ?: 0
            val dropName = RpgCatalogs.itemById[dng.dropItemId]?.name ?: dng.dropItemId
            val ratio = (stageIdx.toFloat() / dng.stages.size.toFloat()).coerceIn(0f, 1f)

            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dng.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                            Text("${dng.difficulty} · Trigger: ${dng.triggerType} · Lv.${dng.recommendedLevel}+", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                        Surface(
                            color = palette.surfaceAlt,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.borderSubtle)
                        ) {
                            Text("Cleared ×$cleared", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    Text(dng.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    GlowingProgressBar(progress = ratio, startColor = palette.primary, endColor = palette.secondary, height = 6.dp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Stage $stageIdx / ${dng.stages.size} · ${dng.stages.getOrElse(stageIdx) { "Ready" }}", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                        Text("+${dng.expReward} EXP · +${dng.goldReward}G", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                    }
                    Text("Reward Drop: $dropName", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
fun BossesSection(progressList: List<BossProgressEntity>) {
    val palette = SoloColors
    val progressMap = progressList.associateBy { it.bossId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Boss Challenges represent major consistency milestones. Every completed real-life action deals progress damage.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        items(RpgCatalogs.bosses, key = { it.id }) { boss ->
            val p = progressMap[boss.id]
            val cur = p?.currentProgress ?: 0
            val defeats = p?.defeatedCount ?: 0
            val dropName = RpgCatalogs.itemById[boss.dropItemId]?.name ?: boss.dropItemId
            val shadowName = boss.shadowUnlockId?.let { sid -> RpgCatalogs.shadows.firstOrNull { it.id == sid }?.name }
            val ratio = (cur.toFloat() / boss.requiredObjectives.toFloat()).coerceIn(0f, 1f)

            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, if (defeats > 0) palette.secondary.copy(alpha = 0.45f) else palette.borderSubtle),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(boss.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                            Text("${boss.rank} · ${boss.difficulty}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFEF4444))
                        }
                        Text("Defeated ×$defeats", style = MaterialTheme.typography.labelSmall, color = if (defeats > 0) palette.secondary else palette.textSecondary)
                    }
                    Text(boss.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    GlowingProgressBar(progress = ratio, startColor = palette.danger, endColor = palette.secondary, height = 7.dp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$cur / ${boss.requiredObjectives} actions", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                        Text("+${boss.expReward} EXP · +${boss.goldReward}G", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append("Drop: $dropName")
                            if (shadowName != null) append(" · Shadow: $shadowName")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}
