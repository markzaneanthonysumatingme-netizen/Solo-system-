package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DomainCalculators
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.WalletCategoryEntity
import com.example.data.model.WalletEntity
import com.example.data.model.WalletTransactionEntity
import com.example.ui.components.AppProgressBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.bentoOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.CurrencyUtils
import com.example.util.DateTimeUtils

@Composable
fun WalletScreen(
    wallets: List<WalletEntity>,
    transactions: List<WalletTransactionEntity>,
    categories: List<WalletCategoryEntity>,
    exchangeRates: List<ExchangeRateEntryEntity>,
    defaultCurrencyCode: String,
    onSaveWallet: (WalletEntity) -> Unit,
    onArchiveWallet: (WalletEntity) -> Unit,
    onDeleteWallet: (WalletEntity) -> Unit,
    onAddCategory: (String, String) -> Unit,
    onSaveTransaction: (WalletTransactionEntity) -> Unit,
    onDeleteTransaction: (WalletTransactionEntity) -> Unit,
    onRecordTransfer: (WalletEntity, WalletEntity, Long, String, Long, String) -> Unit,
    onSaveManualRate: (String, String, String) -> Unit,
    onBack: () -> Unit
) {
    val activeWallets = remember(wallets) { wallets.filter { !it.isArchived } }
    var selectedWalletId by remember(activeWallets) { mutableLongStateOf(activeWallets.firstOrNull()?.id ?: 0L) }
    val activeWallet = activeWallets.firstOrNull { it.id == selectedWalletId } ?: activeWallets.firstOrNull()

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, INCOME, EXPENSE, TRANSFER
    var showCreateWallet by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var deletingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var txDialogType by remember { mutableStateOf<String?>(null) }
    var editingTx by remember { mutableStateOf<WalletTransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<WalletTransactionEntity?>(null) }
    var showTransfer by remember { mutableStateOf(false) }
    var showRates by remember { mutableStateOf(false) }

    val summary = remember(activeWallet, transactions) {
        activeWallet?.let { DomainCalculators.calculateWalletSummary(it, transactions) }
    }

    val filteredTx = remember(activeWallet, transactions, searchQuery, typeFilter) {
        if (activeWallet == null) emptyList()
        else transactions.filter { tx ->
            val matchWallet = tx.walletId == activeWallet.id
            val matchType = when (typeFilter) {
                "INCOME" -> tx.type == "INCOME"
                "EXPENSE" -> tx.type == "EXPENSE"
                "TRANSFER" -> tx.type == "TRANSFER_IN" || tx.type == "TRANSFER_OUT"
                else -> true
            }
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() || tx.description.lowercase().contains(q) || tx.category.lowercase().contains(q)
            matchWallet && matchType && matchQuery
        }
    }

    // Category expense breakdown for active wallet only (single currency — never mixed)
    val expenseByCategory = remember(activeWallet, transactions) {
        if (activeWallet == null) emptyList()
        else transactions.filter { it.walletId == activeWallet.id && it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
            .entries.sortedByDescending { it.value }
            .take(5)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_screen")
    ) {
        MinimalTopBar(
            title = "Wallet Tracker",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { showCreateWallet = true },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 8.dp).testTag("add_wallet_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Wallet")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    "Manual offline tracker — not linked to any bank account. Each wallet keeps its own currency balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.textSecondary
                )
            }

            if (activeWallets.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "No wallets yet",
                        message = "Create wallets like Cash, Savings, or Allowance in any ISO currency.",
                        actionLabel = "Create Wallet",
                        onAction = { showCreateWallet = true }
                    )
                }
            } else {
                // Wallet switcher chips
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeWallets.forEach { w ->
                            MinimalChip(
                                label = "${w.name} (${w.currencyCode})",
                                selected = activeWallet?.id == w.id,
                                onClick = { selectedWalletId = w.id },
                                testTag = "wallet_chip_${w.id}"
                            )
                        }
                    }
                }

                // Active wallet summary card
                if (activeWallet != null && summary != null) {
                    item {
                        MinimalCard {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${activeWallet.name} · ${activeWallet.currencyCode}", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        CurrencyUtils.format(summary.currentBalanceMinor, activeWallet.currencyCode),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = AppColors.textPrimary
                                    )
                                    if (activeWallet.description.isNotBlank()) {
                                        Text(activeWallet.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                                    }
                                }
                                Row {
                                    IconButton(onClick = { editingWallet = activeWallet }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit wallet", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onArchiveWallet(activeWallet) }) {
                                        Icon(Icons.Rounded.Archive, contentDescription = "Archive wallet", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deletingWallet = activeWallet }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete wallet", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = AppColors.pastelMint.copy(alpha = if (AppColors.isDark) 0.72f else 0.85f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Income", style = MaterialTheme.typography.labelSmall, color = AppColors.inkMint)
                                        Text(CurrencyUtils.format(summary.totalIncomeMinor, activeWallet.currencyCode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = AppColors.pastelPink.copy(alpha = if (AppColors.isDark) 0.72f else 0.85f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Expenses", style = MaterialTheme.typography.labelSmall, color = AppColors.inkPink)
                                        Text(CurrencyUtils.format(summary.totalExpensesMinor, activeWallet.currencyCode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AppColors.inkPink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { txDialogType = "INCOME" },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AppColors.inkMint,
                                        contentColor = com.example.ui.theme.contrastingContentColor(AppColors.inkMint)
                                    ),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Income") }
                                Button(
                                    onClick = { txDialogType = "EXPENSE" },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AppColors.inkPink,
                                        contentColor = com.example.ui.theme.contrastingContentColor(AppColors.inkPink)
                                    ),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text("Expense") }
                                OutlinedButton(
                                    onClick = { showTransfer = true },
                                    enabled = activeWallets.size >= 2,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Move")
                                }
                            }
                        }
                    }

                    // Offline Exchange Rates button
                    item {
                        MinimalCard(onClick = { showRates = true }, padding = PaddingValues(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Saved Exchange Rates (Manual)", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                    Text(
                                        if (exchangeRates.isEmpty()) "Add offline rates for cross-currency transfers"
                                        else "${exchangeRates.size} saved pair(s) · live FX unavailable offline",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppColors.textMuted
                                    )
                                }
                                Text("Manage", style = MaterialTheme.typography.labelLarge, color = AppColors.primary)
                            }
                        }
                    }

                    // Expense breakdown
                    if (expenseByCategory.isNotEmpty() && summary.totalExpensesMinor > 0L) {
                        item {
                            MinimalCard {
                                Text("Spending by Category", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                                Spacer(Modifier.height(10.dp))
                                expenseByCategory.forEach { (cat, total) ->
                                    val ratio = total.toFloat() / summary.totalExpensesMinor.toFloat()
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(cat, style = MaterialTheme.typography.bodySmall, color = AppColors.textPrimary)
                                        Text(CurrencyUtils.format(total, activeWallet.currencyCode), style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    AppProgressBar(progress = ratio, color = AppColors.danger, height = 5.dp)
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }

                    // Search & Filters
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search transactions…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AppColors.textMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            colors = bentoOutlinedFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL" to "All", "INCOME" to "Income", "EXPENSE" to "Expenses", "TRANSFER" to "Transfers").forEach { (k, label) ->
                                MinimalChip(label, typeFilter == k, { typeFilter = k })
                            }
                        }
                    }

                    if (filteredTx.isEmpty()) {
                        item {
                            Text("No matching transactions in this wallet.", style = MaterialTheme.typography.bodyMedium, color = AppColors.textMuted, modifier = Modifier.padding(vertical = 12.dp))
                        }
                    } else {
                        items(filteredTx, key = { it.id }) { tx ->
                            val isCredit = tx.type == "INCOME" || tx.type == "TRANSFER_IN"
                            val isTransfer = tx.type == "TRANSFER_IN" || tx.type == "TRANSFER_OUT"
                            val sign = if (isCredit) "+" else "−"
                            val amtColor = when {
                                isTransfer -> AppColors.primary
                                isCredit -> AppColors.success
                                else -> AppColors.danger
                            }
                            MinimalCard(
                                onClick = { if (!isTransfer) editingTx = tx },
                                padding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            tx.description.ifBlank { tx.category },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = AppColors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = buildString {
                                            append(if (isTransfer) "Transfer" else tx.category)
                                            append(" · ")
                                            append(DateTimeUtils.formatDateFromMs(tx.dateEpochMs))
                                            if (tx.exchangeRateText.isNotBlank()) append(" · Rate ${tx.exchangeRateText}")
                                        }
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                                    }
                                    Text(
                                        "$sign${CurrencyUtils.format(tx.amountMinor, activeWallet.currencyCode)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = amtColor
                                    )
                                    IconButton(onClick = { deletingTx = tx }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete transaction", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateWallet || editingWallet != null) {
        WalletEditorDialog(
            initial = editingWallet,
            defaultCurrencyCode = defaultCurrencyCode,
            hasTransactions = editingWallet?.let { w -> transactions.any { it.walletId == w.id } } ?: false,
            onSave = { onSaveWallet(it); showCreateWallet = false; editingWallet = null },
            onDismiss = { showCreateWallet = false; editingWallet = null }
        )
    }

    if (activeWallet != null && (txDialogType != null || editingTx != null)) {
        val kind = editingTx?.type ?: txDialogType ?: "EXPENSE"
        WalletTransactionDialog(
            wallet = activeWallet,
            initial = editingTx,
            type = kind,
            categories = categories.filter { it.type == kind },
            onAddCategory = { name -> onAddCategory(name, kind) },
            onSave = { onSaveTransaction(it); txDialogType = null; editingTx = null },
            onDismiss = { txDialogType = null; editingTx = null }
        )
    }

    if (showTransfer && activeWallets.size >= 2) {
        WalletTransferDialog(
            wallets = activeWallets,
            initialFrom = activeWallet ?: activeWallets.first(),
            savedRates = exchangeRates,
            onTransfer = { from, to, minor, rate, desc ->
                onRecordTransfer(from, to, minor, rate, System.currentTimeMillis(), desc)
                showTransfer = false
            },
            onDismiss = { showTransfer = false }
        )
    }

    if (showRates) {
        ExchangeRatesDialog(
            rates = exchangeRates,
            onSaveRate = onSaveManualRate,
            onDismiss = { showRates = false }
        )
    }

    deletingWallet?.let { w ->
        val txCount = transactions.count { it.walletId == w.id }
        ConfirmDeleteDialog(
            title = "Delete Wallet",
            message = if (txCount > 0) "Delete \"${w.name}\" and all $txCount transaction(s)? Consider archiving instead to preserve history."
            else "Delete wallet \"${w.name}\"?",
            onConfirm = { onDeleteWallet(w); deletingWallet = null },
            onDismiss = { deletingWallet = null }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDeleteDialog(
            title = if (tx.transferGroupId.isNotBlank()) "Delete Transfer" else "Delete Transaction",
            message = if (tx.transferGroupId.isNotBlank()) "This removes both legs of the transfer from both wallets."
            else "Remove this transaction from your wallet history?",
            onConfirm = { onDeleteTransaction(tx); deletingTx = null },
            onDismiss = { deletingTx = null }
        )
    }
}
