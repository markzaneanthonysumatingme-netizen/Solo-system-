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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DomainCalculators
import com.example.data.model.SavingsContributionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.WalletEntity
import com.example.ui.components.AppProgressBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CurrencyPickerDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.CurrencyUtils
import com.example.util.DateTimeUtils

@Composable
fun SavingsGoalsScreen(
    savingsGoals: List<SavingsGoalEntity>,
    contributions: List<SavingsContributionEntity>,
    wallets: List<WalletEntity>,
    defaultCurrencyCode: String,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onRecordEntry: (Long, String, Long, Long, String, Long) -> Unit,
    onDeleteEntry: (SavingsContributionEntity) -> Unit,
    onBack: () -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var deletingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var entryGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<SavingsContributionEntity?>(null) }
    var expandedGoalId by remember { mutableLongStateOf(0L) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("savings_screen")
    ) {
        MinimalTopBar(
            title = "Savings Goals",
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

        Text(
            text = "Each savings goal keeps its own currency. Amounts are never combined or converted automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.textSecondary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val active = savingsGoals.filter { !it.isArchived }
            if (active.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Savings,
                        title = "No savings goals yet",
                        message = "Create multiple goals with exact currency tracking and a full contribution ledger.",
                        actionLabel = "Create Savings Goal",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(active, key = { it.id }) { goal ->
                    val ledger = contributions.filter { it.savingsGoalId == goal.id }
                    val progress = DomainCalculators.savingsProgressFraction(goal.currentAmountMinor, goal.targetAmountMinor)
                    val remaining = (goal.targetAmountMinor - goal.currentAmountMinor).coerceAtLeast(0L)
                    val expanded = expandedGoalId == goal.id

                    MinimalCard(onClick = { expandedGoalId = if (expanded) 0L else goal.id }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(goal.currencyCode, style = MaterialTheme.typography.labelSmall, color = AppColors.success)
                                Text(goal.name, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${CurrencyUtils.format(goal.currentAmountMinor, goal.currencyCode)} of ${CurrencyUtils.format(goal.targetAmountMinor, goal.currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                            }
                            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = if (goal.isCompleted) AppColors.success else AppColors.textPrimary)
                            IconButton(onClick = { deletingGoal = goal }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete savings goal", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        AppProgressBar(progress = progress, color = AppColors.success)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (goal.isCompleted) "Goal reached" else "Remaining: ${CurrencyUtils.format(remaining, goal.currencyCode)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.textMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { editingGoal = goal }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Edit") }
                                Button(
                                    onClick = { entryGoal = goal },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Record") }
                            }
                        }

                        if (expanded && ledger.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = AppColors.borderSubtle.copy(alpha = 0.55f))
                            Spacer(Modifier.height(6.dp))
                            Text("History", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                            ledger.take(15).forEach { e ->
                                val sign = when (e.type) {
                                    "WITHDRAWAL" -> "−"
                                    "CORRECTION" -> if (e.amountMinor >= 0L) "+" else "−"
                                    else -> "+"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            e.description.ifBlank { e.type.lowercase().replaceFirstChar { it.uppercase() } },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AppColors.textPrimary
                                        )
                                        Text(DateTimeUtils.formatDateFromMs(e.dateEpochMs), style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                                    }
                                    Text(
                                        "$sign${CurrencyUtils.format(kotlin.math.abs(e.amountMinor), goal.currencyCode)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (sign == "+") AppColors.success else AppColors.danger
                                    )
                                    IconButton(onClick = { deletingEntry = e }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove entry", tint = AppColors.textMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editingGoal != null) {
        SavingsGoalEditorDialog(
            initial = editingGoal,
            defaultCurrencyCode = defaultCurrencyCode,
            onSave = { onSaveGoal(it); showCreate = false; editingGoal = null },
            onDismiss = { showCreate = false; editingGoal = null }
        )
    }

    entryGoal?.let { g ->
        SavingsEntryDialog(
            goal = g,
            compatibleWallets = wallets.filter { !it.isArchived && it.currencyCode.equals(g.currencyCode, ignoreCase = true) },
            onRecord = { type, amountMinor, desc, walletId ->
                onRecordEntry(g.id, type, amountMinor, System.currentTimeMillis(), desc, walletId)
                entryGoal = null
            },
            onDismiss = { entryGoal = null }
        )
    }

    deletingGoal?.let { g ->
        ConfirmDeleteDialog(
            title = "Delete Savings Goal",
            message = "Delete \"${g.name}\" and its ledger history?",
            onConfirm = { onDeleteGoal(g); deletingGoal = null },
            onDismiss = { deletingGoal = null }
        )
    }

    deletingEntry?.let { e ->
        ConfirmDeleteDialog(
            title = "Remove Ledger Entry",
            message = "Remove this entry and recalculate the savings balance?",
            onConfirm = { onDeleteEntry(e); deletingEntry = null },
            onDismiss = { deletingEntry = null }
        )
    }
}

@Composable
private fun SavingsGoalEditorDialog(
    initial: SavingsGoalEntity?,
    defaultCurrencyCode: String,
    onSave: (SavingsGoalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var currencyCode by remember { mutableStateOf(initial?.currencyCode ?: defaultCurrencyCode) }
    var targetText by remember {
        mutableStateOf(
            if (initial != null) CurrencyUtils.minorUnitsToEditableString(initial.targetAmountMinor, initial.currencyCode) else ""
        )
    }
    var showCurrencyPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Savings Goal" else "Edit Savings Goal", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Goal name") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = { if (initial == null) showCurrencyPicker = true },
                    enabled = initial == null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    val info = CurrencyUtils.info(currencyCode)
                    Text("Currency: ${info.code} (${info.symbol}) — ${info.displayName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Target amount (${currencyCode})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                val parsed = CurrencyUtils.parseToMinorUnits(targetText, currencyCode)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (parsed != null && parsed > 0L) {
                                onSave(
                                    (initial ?: SavingsGoalEntity(name = name, currencyCode = currencyCode, targetAmountMinor = parsed)).copy(
                                        name = name.trim(),
                                        description = description.trim(),
                                        currencyCode = currencyCode,
                                        targetAmountMinor = parsed
                                    )
                                )
                            }
                        },
                        enabled = name.isNotBlank() && parsed != null && parsed > 0L,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            selectedCode = currencyCode,
            onSelect = { currencyCode = it.code },
            onDismiss = { showCurrencyPicker = false }
        )
    }
}

@Composable
private fun SavingsEntryDialog(
    goal: SavingsGoalEntity,
    compatibleWallets: List<WalletEntity>,
    onRecord: (String, Long, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var type by remember { mutableStateOf("CONTRIBUTION") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isNegativeCorrection by remember { mutableStateOf(false) }
    var linkWallet by remember { mutableStateOf(false) }
    var selectedWalletId by remember { mutableLongStateOf(compatibleWallets.firstOrNull()?.id ?: 0L) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Record · ${goal.name}", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MinimalChip("Add", type == "CONTRIBUTION", { type = "CONTRIBUTION" }, Modifier.weight(1f))
                    MinimalChip("Withdraw", type == "WITHDRAWAL", { type = "WITHDRAWAL" }, Modifier.weight(1f))
                    MinimalChip("Correct", type == "CORRECTION", { type = "CORRECTION" }, Modifier.weight(1f))
                }
                if (type == "CORRECTION") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MinimalChip("Add +", !isNegativeCorrection, { isNegativeCorrection = false }, Modifier.weight(1f))
                        MinimalChip("Subtract −", isNegativeCorrection, { isNegativeCorrection = true }, Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${goal.currencyCode})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                if (type != "CORRECTION" && compatibleWallets.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Also update wallet", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                            Text("Off by default — only same-currency wallets", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        }
                        Switch(checked = linkWallet, onCheckedChange = { linkWallet = it })
                    }
                    if (linkWallet) {
                        compatibleWallets.forEach { w ->
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selectedWalletId = w.id }.padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedWalletId == w.id) "● ${w.name} (${w.currencyCode})" else "○ ${w.name} (${w.currencyCode})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selectedWalletId == w.id) AppColors.primary else AppColors.textSecondary
                                )
                            }
                        }
                    }
                }

                val parsed = CurrencyUtils.parseToMinorUnits(amountText, goal.currencyCode)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (parsed != null && parsed > 0L) {
                                val finalMinor = if (type == "CORRECTION" && isNegativeCorrection) -parsed else parsed
                                val wId = if (linkWallet && type != "CORRECTION") selectedWalletId else 0L
                                onRecord(type, finalMinor, description.trim(), wId)
                            }
                        },
                        enabled = parsed != null && parsed > 0L,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }
}
