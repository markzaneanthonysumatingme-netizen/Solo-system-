package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.QuestPack
import com.example.data.local.QuestTemplate
import com.example.data.local.QuestTemplates
import com.example.data.model.ProgressionCalculator
import com.example.ui.theme.SoloColors

@Composable
fun QuestTemplatesDialog(
    existingTitles: Set<String>,
    onAddTemplate: (QuestTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = SoloColors
    var selectedPack by remember { mutableStateOf(QuestPack.FITNESS) }
    val packItems = remember(selectedPack) {
        QuestTemplates.all.filter { it.pack == selectedPack }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(
                    text = "Quest Packs",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Tap to add ready-made offline quests",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QuestPack.entries) { pack ->
                        val selected = selectedPack == pack
                        val accent = Color(pack.accentHex)
                        FilterChip(
                            selected = selected,
                            onClick = { selectedPack = pack },
                            shape = RoundedCornerShape(50),
                            label = { Text(pack.displayName, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent,
                                containerColor = palette.chipUnselectedBg,
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = accent.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("template_pack_${pack.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(packItems, key = { it.id }) { template ->
                        val alreadyAdded = existingTitles.contains(template.title.trim().lowercase())
                        val attrColor = Color(template.attribute.colorHex)
                        val exp = ProgressionCalculator.calculateQuestExp(template.difficulty, template.category)
                        Surface(
                            color = palette.innerTileBg,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = template.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = template.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .background(attrColor.copy(alpha = 0.16f), RoundedCornerShape(50))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = template.attribute.code,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = attrColor
                                            )
                                        }
                                        Text(
                                            text = "+$exp EXP • ${template.category.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onAddTemplate(template) },
                                    enabled = !alreadyAdded,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = palette.onPrimary,
                                        disabledContainerColor = palette.success.copy(alpha = 0.16f),
                                        disabledContentColor = palette.success
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("add_template_${template.id}")
                                ) {
                                    Icon(
                                        imageVector = if (alreadyAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = if (alreadyAdded) "Added" else "Add quest template",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (alreadyAdded) "Added" else "Add",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Done", style = MaterialTheme.typography.labelLarge, color = palette.primary)
            }
        }
    )
}
