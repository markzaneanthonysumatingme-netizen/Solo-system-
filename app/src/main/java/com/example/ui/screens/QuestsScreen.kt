package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.QuestTemplate
import com.example.data.model.AttributeType
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.model.QuestEntity
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.HoloPanel
import com.example.ui.components.QuestTemplatesDialog
import com.example.ui.components.SystemHeaderTag
import com.example.ui.theme.SoloColors
import kotlin.math.roundToInt

private enum class QuestStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DONE("Done")
}

@Composable
fun QuestsScreen(
    player: PlayerProfileEntity,
    quests: List<QuestEntity>,
    onCompleteQuest: (QuestEntity) -> Unit,
    onIncrementQuest: (QuestEntity, Int) -> Unit,
    onDeleteQuest: (QuestEntity) -> Unit,
    onCreateQuest: (String, String, QuestCategory, QuestDifficulty, AttributeType, Int) -> Unit,
    onEditQuest: (QuestEntity, String, String, QuestCategory, QuestDifficulty, AttributeType, Int) -> Unit,
    onAddTemplate: (QuestTemplate) -> Unit,
    onTriggerPenaltyRecovery: () -> Unit
) {
    val palette = SoloColors
    val haptics = LocalHapticFeedback.current
    var selectedFilter by remember { mutableStateOf<QuestCategory?>(null) }
    var statusFilter by remember { mutableStateOf(QuestStatusFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingQuest by remember { mutableStateOf<QuestEntity?>(null) }
    var showTemplatesDialog by remember { mutableStateOf(false) }

    val existingTitles = remember(quests) {
        quests.map { it.title.trim().lowercase() }.toSet()
    }
    val filtered = remember(quests, selectedFilter, statusFilter) {
        quests.filter { q ->
            val catOk = selectedFilter == null || q.categoryEnum == selectedFilter
            val statusOk = when (statusFilter) {
                QuestStatusFilter.ALL -> true
                QuestStatusFilter.ACTIVE -> !q.isCompleted
                QuestStatusFilter.DONE -> q.isCompleted
            }
            catOk && statusOk
        }
    }
    val activeCount = quests.count { !it.isCompleted }
    val completedCount = quests.count { it.isCompleted }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("quests_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SystemHeaderTag(
                    label = "Quests",
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "$completedCount/${quests.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            TextButton(
                                onClick = { showTemplatesDialog = true },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_templates_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryAdd,
                                    contentDescription = "Open quest packs",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Packs",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                )
            }

            if (player.penaltyActive) {
                item {
                    HoloPanel(
                        accentColor = palette.danger,
                        contentPadding = 14.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Penalty Zone warning",
                                tint = palette.danger,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Recovery Mode Active",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.danger
                                )
                                Text(
                                    text = "Complete the gentle recovery tasks below to clear your status.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuestStatusFilter.entries.forEach { sf ->
                            val countLabel = when (sf) {
                                QuestStatusFilter.ALL -> "All (${quests.size})"
                                QuestStatusFilter.ACTIVE -> "Active ($activeCount)"
                                QuestStatusFilter.DONE -> "Done ($completedCount)"
                            }
                            ThemedFilterChip(
                                label = countLabel,
                                selected = statusFilter == sf,
                                accent = palette.secondary,
                                onClick = { statusFilter = sf }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ThemedFilterChip(
                                label = "All Types",
                                selected = selectedFilter == null,
                                accent = palette.primary,
                                onClick = { selectedFilter = null }
                            )
                        }
                        items(QuestCategory.entries) { category ->
                            val accent = if (category == QuestCategory.PENALTY) palette.danger else palette.primary
                            ThemedFilterChip(
                                label = category.displayName,
                                selected = selectedFilter == category,
                                accent = accent,
                                onClick = { selectedFilter = category }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    HoloPanel(
                        accentColor = palette.secondary,
                        contentPadding = 24.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No quests here yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tap + to add a custom quest to your list.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            if (selectedFilter == QuestCategory.PENALTY && !player.penaltyActive) {
                                Spacer(Modifier.height(10.dp))
                                TextButton(
                                    onClick = onTriggerPenaltyRecovery,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = "Try Recovery Challenge",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.danger
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { quest ->
                    QuestCard(
                        quest = quest,
                        onComplete = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCompleteQuest(quest)
                        },
                        onIncrement = { d -> onIncrementQuest(quest, d) },
                        onEdit = { editingQuest = quest },
                        onDelete = { onDeleteQuest(quest) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = palette.primary,
            contentColor = palette.onPrimary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .testTag("create_quest_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Create custom quest"
            )
        }
    }

    if (showCreateDialog) {
        QuestEditorDialog(
            initialQuest = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, cat, diff, attr, target ->
                onCreateQuest(title, desc, cat, diff, attr, target)
                showCreateDialog = false
            }
        )
    }

    val questToEdit = editingQuest
    if (questToEdit != null) {
        QuestEditorDialog(
            initialQuest = questToEdit,
            onDismiss = { editingQuest = null },
            onSave = { title, desc, cat, diff, attr, target ->
                onEditQuest(questToEdit, title, desc, cat, diff, attr, target)
                editingQuest = null
            }
        )
    }

    if (showTemplatesDialog) {
        QuestTemplatesDialog(
            existingTitles = existingTitles,
            onAddTemplate = { tpl ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAddTemplate(tpl)
            },
            onDismiss = { showTemplatesDialog = false }
        )
    }
}

@Composable
private fun ThemedFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(50),
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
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
        modifier = modifier.height(48.dp)
    )
}

@Composable
private fun QuestCard(
    quest: QuestEntity,
    onComplete: () -> Unit,
    onIncrement: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = SoloColors
    val diff = quest.difficultyEnum
    val attr = quest.attributeEnum
    val accent by animateColorAsState(
        targetValue = when {
            quest.isCompleted -> palette.success
            quest.isRecoveryQuest -> palette.danger
            else -> Color(attr.colorHex)
        },
        label = "quest_accent"
    )
    val progress = (quest.currentCount.toFloat() / quest.targetCount.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    HoloPanel(
        accentColor = accent,
        contentPadding = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    GlassPillBadge(
                        text = quest.categoryEnum.displayName,
                        color = if (quest.isRecoveryQuest) palette.danger else palette.primary
                    )
                    GlassPillBadge(text = diff.displayName, color = Color(diff.colorHex))
                    GlassPillBadge(text = attr.code, color = Color(attr.colorHex))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!quest.isCompleted && !quest.isRecoveryQuest) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_quest_${quest.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit quest",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_quest_${quest.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete quest",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = quest.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (quest.isCompleted) palette.textSecondary else palette.textPrimary,
                textDecoration = if (quest.isCompleted) TextDecoration.LineThrough else TextDecoration.None
            )
            if (quest.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = quest.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            if (quest.targetCount > 1) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Progress", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    Text(
                        text = "${quest.currentCount} / ${quest.targetCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Spacer(Modifier.height(5.dp))
                GlowingProgressBar(
                    progress = progress,
                    startColor = accent,
                    endColor = palette.secondary,
                    height = 6.dp
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "+${quest.expReward} EXP",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (quest.isCompleted) palette.success else palette.primary
                    )
                    if (quest.statPointsReward > 0) {
                        Text(
                            text = "+${quest.statPointsReward} stat point",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                }

                if (quest.isCompleted) {
                    Surface(
                        color = palette.success.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.success.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = palette.success,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.success
                            )
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (quest.targetCount > 1) {
                            IconButton(
                                onClick = { onIncrement(-1) },
                                modifier = Modifier.testTag("quest_dec_${quest.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Decrease progress",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onIncrement(if (quest.targetCount >= 20) 5 else 1) },
                                modifier = Modifier.testTag("quest_inc_${quest.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Increase progress",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Button(
                            onClick = onComplete,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF060912)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("complete_quest_${quest.id}")
                        ) {
                            Text(
                                text = "Complete",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF060912)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPillBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
private fun QuestEditorDialog(
    initialQuest: QuestEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, QuestCategory, QuestDifficulty, AttributeType, Int) -> Unit
) {
    val palette = SoloColors
    val isEditing = initialQuest != null
    var title by remember(initialQuest?.id) { mutableStateOf(initialQuest?.title ?: "") }
    var description by remember(initialQuest?.id) { mutableStateOf(initialQuest?.description ?: "") }
    var category by remember(initialQuest?.id) { mutableStateOf(initialQuest?.categoryEnum ?: QuestCategory.DAILY) }
    var difficulty by remember(initialQuest?.id) { mutableStateOf(initialQuest?.difficultyEnum ?: QuestDifficulty.NORMAL) }
    var attribute by remember(initialQuest?.id) { mutableStateOf(initialQuest?.attributeEnum ?: AttributeType.DISC) }
    var targetCount by remember(initialQuest?.id) { mutableIntStateOf(initialQuest?.targetCount ?: 1) }

    val previewExp = ProgressionCalculator.calculateQuestExp(difficulty, category)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isEditing) "Edit Quest" else "New Quest",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Quest title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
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
                        .testTag("quest_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Objective / notes") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedLabelColor = palette.primary,
                        unfocusedLabelColor = palette.textSecondary,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QuestCategory.entries.filter { it != QuestCategory.PENALTY }) { cat ->
                        ThemedFilterChip(
                            label = cat.displayName,
                            selected = category == cat,
                            accent = palette.primary,
                            onClick = { category = cat }
                        )
                    }
                }

                Text("Difficulty", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QuestDifficulty.entries) { diff ->
                        ThemedFilterChip(
                            label = diff.displayName,
                            selected = difficulty == diff,
                            accent = Color(diff.colorHex),
                            onClick = { difficulty = diff }
                        )
                    }
                }

                Text("Attribute", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AttributeType.entries) { attr ->
                        ThemedFilterChip(
                            label = attr.code,
                            selected = attribute == attr,
                            accent = Color(attr.colorHex),
                            onClick = { attribute = attr }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Steps: $targetCount", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Text("+$previewExp EXP", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                }
                Slider(
                    value = targetCount.toFloat(),
                    onValueChange = { targetCount = it.roundToInt().coerceIn(1, 30) },
                    valueRange = 1f..30f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primary,
                        activeTrackColor = palette.primary,
                        inactiveTrackColor = palette.trackBg
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isNotEmpty()) {
                        onSave(clean, description.trim(), category, difficulty, attribute, targetCount)
                    }
                },
                enabled = title.trim().isNotEmpty(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_quest_button")
            ) {
                Text(if (isEditing) "Save Changes" else "Add Quest", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
            }
        }
    )
}
