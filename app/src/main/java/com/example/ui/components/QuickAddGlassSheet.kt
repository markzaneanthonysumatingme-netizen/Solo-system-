package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarViewDay
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.AppColors
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.SecondaryScreen

/**
 * Compact Dark Liquid Glass quick-navigation sheet launched from Home's circular FAB.
 * Every entry maps strictly to an existing tab or secondary screen supported by the app.
 */
@Composable
fun QuickAddGlassSheet(
    onDismiss: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenSecondary: (SecondaryScreen) -> Unit
) {
    val palette = AppColors
    val accent = palette.primary

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.testTag("quick_actions_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick Actions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Jump straight to create or track",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close quick actions",
                            tint = palette.textSecondary
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                QuickActionRow(
                    icon = Icons.Rounded.CheckCircle,
                    tint = accent,
                    title = "Tasks",
                    subtitle = "Open tasks list to add or check off items",
                    testTag = "quick_action_tasks",
                    onClick = { onDismiss(); onNavigateTab(AppTab.TASKS) }
                )
                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))
                QuickActionRow(
                    icon = Icons.Rounded.Repeat,
                    tint = palette.inkMint,
                    title = "Habits",
                    subtitle = "Open habits tracker to log or create routines",
                    testTag = "quick_action_habits",
                    onClick = { onDismiss(); onNavigateTab(AppTab.HABITS) }
                )
                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))
                QuickActionRow(
                    icon = Icons.Rounded.CalendarViewDay,
                    tint = palette.inkSky,
                    title = "Daily Planner",
                    subtitle = "Schedule or move events in your day",
                    testTag = "quick_action_planner",
                    onClick = { onDismiss(); onOpenSecondary(SecondaryScreen.PLANNER) }
                )
                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))
                QuickActionRow(
                    icon = Icons.Rounded.FitnessCenter,
                    tint = palette.inkLavender,
                    title = "Training & Focus",
                    subtitle = "Start a focus timer or workout session",
                    testTag = "quick_action_training",
                    onClick = { onDismiss(); onOpenSecondary(SecondaryScreen.TRAINING) }
                )
                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))
                QuickActionRow(
                    icon = Icons.Rounded.Alarm,
                    tint = palette.inkAmber,
                    title = "Alarms & Reminders",
                    subtitle = "Manage scheduled alerts and tones",
                    testTag = "quick_action_alarms",
                    onClick = { onDismiss(); onOpenSecondary(SecondaryScreen.ALARMS) }
                )
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = AppColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconBadge(icon = icon, tint = tint, size = 38.dp, iconSize = 19.dp, cornerRadius = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
