package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DomainCalculators
import com.example.data.model.GoalMilestoneEntity
import com.example.data.model.PersonalGoalEntity
import com.example.ui.components.AppProgressBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils

@Composable
fun PersonalGoalsScreen(
    goals: List<PersonalGoalEntity>,
    milestones: List<GoalMilestoneEntity>,
    onSaveGoal: (PersonalGoalEntity) -> Unit,
    onDeleteGoal: (PersonalGoalEntity) -> Unit,
    onAddMilestone: (Long, String) -> Unit,
    onToggleMilestone: (GoalMilestoneEntity) -> Unit,
    onDeleteMilestone: (GoalMilestoneEntity) -> Unit,
    onBack: () -> Unit
) {
    var showCompleted by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PersonalGoalEntity?>(null) }
    var deleting by remember { mutableStateOf<PersonalGoalEntity?>(null) }
    var milestoneDraftGoalId by remember { mutableLongStateOf(0L) }
    var milestoneDraftText by remember { mutableStateOf("") }

    val filtered = remember(goals, showCompleted) {
        goals.filter { !it.isArchived && it.isCompleted == showCompleted }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("goals_screen")
    ) {
        MinimalTopBar(
            title = "Personal Goals",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { showCreate = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        )

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MinimalChip("Active", !showCompleted, { showCompleted = false }, Modifier.weight(1f))
            MinimalChip("History", showCompleted, { showCompleted = true }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Flag,
                        title = if (showCompleted) "No completed goals yet" else "No active goals",
                        message = "Track long-term goals by percentage, numeric measurement, or checklist milestones.",
                        actionLabel = if (!showCompleted) "Create Goal" else null,
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { goal ->
                    val goalMs = milestones.filter { it.goalId == goal.id }
                    val pct = DomainCalculators.calculateGoalProgressPercent(goal, goalMs)
                    MinimalCard(onClick = { editing = goal }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val meta = buildString {
                                    append(
                                        when (goal.progressType) {
                                            "MILESTONES" -> "${goalMs.count { it.isCompleted }}/${goalMs.size} milestones"
                                            "MEASURE" -> "${goal.currentValue.toInt()} / ${goal.targetValue.toInt()} ${goal.unitLabel}"
                                            else -> "$pct% complete"
                                        }
                                    )
                                    if (goal.targetEpochDay > 0L) append(" · Due ${DateTimeUtils.formatDate(goal.targetEpochDay, "MMM d, yyyy")}")
                                }
                                Text(meta, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                            }
                            Text("$pct%", style = MaterialTheme.typography.titleMedium, color = if (goal.isCompleted) AppColors.success else AppColors.primary)
                            IconButton(onClick = { deleting = goal }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        AppProgressBar(progress = pct / 100f, color = if (goal.isCompleted) AppColors.success else AppColors.primary)

                        if (goal.progressType == "MILESTONES") {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = AppColors.borderSubtle.copy(alpha = 0.5f))
                            goalMs.forEach { m ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onToggleMilestone(m) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (m.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = "Toggle milestone",
                                        tint = if (m.isCompleted) AppColors.success else AppColors.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        m.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (m.isCompleted) AppColors.textMuted else AppColors.textPrimary,
                                        textDecoration = if (m.isCompleted) TextDecoration.LineThrough else null,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onDeleteMilestone(m) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove milestone", tint = AppColors.textMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (milestoneDraftGoalId == goal.id) {
                                Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = milestoneDraftText,
                                        onValueChange = { milestoneDraftText = it },
                                        placeholder = { Text("New milestone") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = glassOutlinedFieldColors(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (milestoneDraftText.isNotBlank()) {
                                                onAddMilestone(goal.id, milestoneDraftText)
                                                milestoneDraftText = ""
                                                milestoneDraftGoalId = 0L
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Add") }
                                }
                            } else {
                                TextButton(onClick = { milestoneDraftGoalId = goal.id; milestoneDraftText = "" }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Milestone", color = AppColors.primary)
                                }
                            }
                        } else if (!goal.isCompleted) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val step = if (goal.progressType == "PERCENT") 10f else 1f
                                OutlinedButton(
                                    onClick = { onSaveGoal(goal.copy(currentValue = (goal.currentValue + step).coerceAtMost(goal.targetValue))) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("+${step.toInt()} ${if (goal.progressType == "PERCENT") "%" else goal.unitLabel}") }
                                TextButton(
                                    onClick = { onSaveGoal(goal.copy(currentValue = goal.targetValue, isCompleted = true, completedAt = System.currentTimeMillis())) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Mark Complete", color = AppColors.success) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        GoalEditorDialog(
            initial = editing,
            onSave = { onSaveGoal(it); showCreate = false; editing = null },
            onDismiss = { showCreate = false; editing = null }
        )
    }

    deleting?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Goal",
            message = "Delete \"${target.title}\" and all its milestones?",
            onConfirm = { onDeleteGoal(target); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    initial: PersonalGoalEntity?,
    onSave: (PersonalGoalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var progressType by remember { mutableStateOf(initial?.progressType ?: "PERCENT") }
    var currentText by remember { mutableStateOf((initial?.currentValue ?: 0f).toInt().toString()) }
    var targetText by remember { mutableStateOf((initial?.targetValue ?: 100f).toInt().toString()) }
    var unitLabel by remember { mutableStateOf(initial?.unitLabel ?: "%") }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Personal Goal" else "Edit Goal", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal title") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Text("Tracking Mode", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MinimalChip("Percent", progressType == "PERCENT", { progressType = "PERCENT"; unitLabel = "%"; targetText = "100" }, Modifier.weight(1f))
                    MinimalChip("Measure", progressType == "MEASURE", { progressType = "MEASURE"; if (unitLabel == "%") unitLabel = "units" }, Modifier.weight(1f))
                    MinimalChip("Steps", progressType == "MILESTONES", { progressType = "MILESTONES" }, Modifier.weight(1f))
                }

                if (progressType != "MILESTONES") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currentText,
                            onValueChange = { currentText = it.filter(Char::isDigit) },
                            label = { Text("Current") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = glassOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { targetText = it.filter(Char::isDigit) },
                            label = { Text("Target") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = glassOutlinedFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (progressType == "MEASURE") {
                        OutlinedTextField(value = unitLabel, onValueChange = { unitLabel = it }, label = { Text("Unit (e.g. books, km)") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(
                                (initial ?: PersonalGoalEntity(title = title)).copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    progressType = progressType,
                                    currentValue = (currentText.toFloatOrNull() ?: 0f).coerceAtLeast(0f),
                                    targetValue = (targetText.toFloatOrNull() ?: 100f).coerceAtLeast(1f),
                                    unitLabel = if (progressType == "PERCENT") "%" else unitLabel.trim().ifBlank { "units" }
                                )
                            )
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }
}
