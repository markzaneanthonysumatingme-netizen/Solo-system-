package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AttributeType
import com.example.data.model.FocusMode
import com.example.data.model.FocusSessionEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HoloPanel
import com.example.ui.components.SystemHeaderTag
import com.example.ui.theme.SoloColors
import com.example.ui.viewmodel.FocusTimerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LockInScreen(
    player: PlayerProfileEntity,
    timerState: FocusTimerState,
    sessions: List<FocusSessionEntity>,
    onSelectMode: (FocusMode) -> Unit,
    onCustomMinutesChange: (Int) -> Unit,
    onLabelChange: (String) -> Unit,
    onSelectAttribute: (AttributeType) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onStartBreak: () -> Unit,
    onFinishEarly: () -> Unit
) {
    val palette = SoloColors
    val today = ProgressionCalculator.localEpochDay()
    val focusedToday = sessions.filter { it.epochDay == today }.sumOf { it.completedMinutes }
    val targetProgress = (focusedToday.toFloat() / player.dailyFocusTargetMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val isBreak = timerState.isBreakPhase
    val totalSeconds = (if (isBreak) timerState.mode.breakMinutes else timerState.plannedMinutes) * 60
    val safeTotalSeconds = totalSeconds.coerceAtLeast(1)
    val timerProgress = (timerState.remainingSeconds.toFloat() / safeTotalSeconds.toFloat()).coerceIn(0f, 1f)
    val mins = timerState.remainingSeconds / 60
    val secs = timerState.remainingSeconds % 60
    val rewardPreview = ProgressionCalculator.calculateFocusExp(timerState.plannedMinutes)
    val sessionFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("lock_in_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SystemHeaderTag(
                label = "LOCK-IN MODE",
                accentColor = palette.primary,
                trailing = {
                    Text(
                        text = if (timerState.isRunning) "● Active" else "Standby",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (timerState.isRunning) palette.success else palette.textMuted
                    )
                }
            )
        }

        // Daily Focus Target Progress Card
        item {
            HoloPanel(
                accentColor = palette.secondary,
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "DAILY FOCUS TARGET",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${focusedToday}m / ${player.dailyFocusTargetMinutes}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    GlowingProgressBar(
                        progress = targetProgress,
                        startColor = palette.primary,
                        endColor = palette.secondary,
                        height = 8.dp
                    )
                }
            }
        }

        // Main Glass Circular Timer
        item {
            HoloPanel(
                accentColor = if (timerState.isRunning) palette.primary else palette.secondary,
                contentPadding = 20.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 12.dp.toPx()
                            drawArc(
                                color = palette.trackBg,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(palette.primary, palette.secondary, palette.tertiary, palette.primary)
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * timerProgress,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isBreak) "RECHARGE BREAK" else timerState.mode.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBreak) palette.success else palette.secondary
                            )
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                style = MaterialTheme.typography.displayLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isBreak) "Rest eyes & hydrate" else "+$rewardPreview EXP • ${timerState.targetAttribute.code}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isBreak) palette.success else palette.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = timerState.label,
                        onValueChange = onLabelChange,
                        label = { Text("Focus Objective") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        enabled = !timerState.isRunning,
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
                            .testTag("focus_label_input")
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onToggleTimer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerState.isRunning) palette.secondary else palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("timer_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (timerState.isRunning) "Pause timer" else "Start timer",
                                tint = palette.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (timerState.isRunning) "Pause" else "Start Focus",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.onPrimary
                            )
                        }

                        OutlinedButton(
                            onClick = onResetTimer,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("timer_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset timer",
                                tint = palette.textSecondary
                            )
                        }
                    }

                    if (!isBreak && timerState.remainingSeconds < safeTotalSeconds) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onFinishEarly,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.success.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("timer_finish_early_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = palette.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Complete & Log Elapsed Time",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.success
                            )
                        }
                    }

                    if (!timerState.isRunning && !isBreak) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onStartBreak,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("timer_start_break_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Coffee,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Take ${timerState.mode.breakMinutes}m Break",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Mode Selection & Custom Duration
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MODE PRESETS", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FocusMode.entries) { mode ->
                        val selected = timerState.mode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMode(mode) },
                            enabled = !timerState.isRunning,
                            shape = RoundedCornerShape(50),
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primarySoft,
                                selectedLabelColor = palette.primary,
                                containerColor = palette.chipUnselectedBg,
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !timerState.isRunning,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = palette.primary.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                if (timerState.mode == FocusMode.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CUSTOM DURATION", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Text("${timerState.plannedMinutes} MIN", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    }
                    Slider(
                        value = timerState.plannedMinutes.toFloat(),
                        onValueChange = { onCustomMinutesChange(it.roundToInt()) },
                        valueRange = 5f..120f,
                        enabled = !timerState.isRunning,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.primary,
                            activeTrackColor = palette.primary,
                            inactiveTrackColor = palette.trackBg
                        )
                    )
                }

                Text("TRAIN ATTRIBUTE", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(AttributeType.FOC, AttributeType.INT, AttributeType.DISC, AttributeType.VIT, AttributeType.STR, AttributeType.CHA)) { attr ->
                        val selected = timerState.targetAttribute == attr
                        val c = Color(attr.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectAttribute(attr) },
                            enabled = !timerState.isRunning,
                            shape = RoundedCornerShape(50),
                            label = { Text(attr.code, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.copy(alpha = 0.2f),
                                selectedLabelColor = c,
                                containerColor = palette.chipUnselectedBg,
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !timerState.isRunning,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = c.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        // Session History
        item {
            SystemHeaderTag(label = "SESSION HISTORY")
        }

        if (sessions.isEmpty()) {
            item {
                HoloPanel(
                    accentColor = palette.textMuted,
                    contentPadding = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No focus sessions logged yet. Start your first Lock-In block above to earn EXP and attribute points.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            items(sessions.take(15), key = { it.id }) { session ->
                HoloPanel(
                    accentColor = Color(AttributeType.fromCode(session.targetAttribute).colorHex),
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${session.modeName} • ${sessionFmt.format(Date(session.completedAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${session.completedMinutes}m",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primary
                            )
                            Text(
                                text = "+${session.expEarned} EXP",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.success
                            )
                        }
                    }
                }
            }
        }
    }
}
