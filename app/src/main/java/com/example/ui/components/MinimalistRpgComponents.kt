package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.VictoryEvent
import com.example.ui.theme.SoloColors

@Composable
fun MinimalSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    scrollable: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    Surface(
        color = palette.surfaceAlt,
        border = BorderStroke(1.dp, palette.borderSubtle),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        val rowMod = if (scrollable) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(4.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(4.dp)
        }
        Row(
            modifier = rowMod,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Surface(
                    onClick = { onSelect(index) },
                    color = if (selected) palette.primary else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = (if (scrollable) Modifier else Modifier.weight(1f))
                        .height(48.dp)
                        .testTag("tab_${label.lowercase().replace(" ", "_")}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = if (scrollable) 16.dp else 6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else palette.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VictoryOverlay(
    event: VictoryEvent,
    onDismiss: () -> Unit
) {
    val palette = SoloColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.surface,
            border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Victory",
                    tint = palette.secondary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = event.subtitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Surface(
                    color = palette.surfaceAlt,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "+${event.expReward} EXP  ·  +${event.goldReward} Gold",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        if (!event.dropItemName.isNullOrBlank()) {
                            Text(
                                text = "Drop: ${event.dropItemName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondary
                            )
                        }
                        if (!event.shadowUnlockedName.isNullOrBlank()) {
                            Text(
                                text = "Shadow Unlocked: ${event.shadowUnlockedName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dismiss_victory_button")
                ) {
                    Text("Claim Rewards")
                }
            }
        }
    }
}
