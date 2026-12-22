package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpHistoryEntity
import com.example.data.model.ProgressionCalculator
import com.example.ui.theme.SoloColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ActivityHeatmapCard(
    expHistory: List<ExpHistoryEntity>,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    val today = ProgressionCalculator.localEpochDay()
    val dateFmt = remember { SimpleDateFormat("MMM d", Locale.US) }

    val dailyData = remember(expHistory, today) {
        val grouped = expHistory.groupBy { it.epochDay }.mapValues { (_, list) -> list.sumOf { it.amount } }
        (27 downTo 0).map { daysAgo ->
            val day = today - daysAgo
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            Triple(day, dateFmt.format(cal.time), grouped[day] ?: 0)
        }
    }

    val activeDays = dailyData.count { it.third > 0 }
    val maxDayExp = dailyData.maxOfOrNull { it.third }?.coerceAtLeast(100) ?: 100
    var selectedDayIndex by remember { mutableStateOf(27) }
    val selected = dailyData.getOrNull(selectedDayIndex)

    HoloPanel(
        accentColor = palette.primary,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SystemHeaderTag(
                label = "28-DAY CONSISTENCY",
                trailing = {
                    Text(
                        text = "$activeDays / 28 active",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary
                    )
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dailyData.chunked(7).forEachIndexed { rowIdx, week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEachIndexed { colIdx, (day, _, exp) ->
                            val idx = rowIdx * 7 + colIdx
                            val intensity = when {
                                exp <= 0 -> 0f
                                else -> (exp.toFloat() / maxDayExp.toFloat()).coerceIn(0.22f, 1f)
                            }
                            val cellColor = if (intensity == 0f) {
                                palette.trackBg
                            } else {
                                palette.primary.copy(alpha = intensity)
                            }
                            val isSelected = idx == selectedDayIndex
                            Surface(
                                color = cellColor,
                                shape = RoundedCornerShape(7.dp),
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, palette.textPrimary)
                                } else {
                                    BorderStroke(0.5.dp, palette.borderSubtle.copy(alpha = 0.5f))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { selectedDayIndex = idx }
                                    .testTag("heatmap_day_$idx")
                            ) {}
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selected != null) {
                        "${selected.second}: ${if (selected.third > 0) "+${selected.third} EXP" else "Rest day"}"
                    } else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Less", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    listOf(0f, 0.28f, 0.6f, 1f).forEach { alpha ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    if (alpha == 0f) palette.trackBg else palette.primary.copy(alpha = alpha),
                                    RoundedCornerShape(3.dp)
                                )
                        )
                    }
                    Text("More", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                }
            }
        }
    }
}
