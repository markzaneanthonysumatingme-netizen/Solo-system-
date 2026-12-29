package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ExchangeRateEntryEntity
import com.example.data.model.WalletCategoryEntity
import com.example.data.model.WalletEntity
import com.example.data.model.WalletTransactionEntity
import com.example.ui.components.CurrencyPickerDialog
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalChip
import com.example.ui.components.glassFillColor
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AppColors
import com.example.util.CurrencyUtils
import com.example.util.DateTimeUtils

@Composable
fun WalletEditorDialog(
    initial: WalletEntity?,
    defaultCurrencyCode: String,
    hasTransactions: Boolean,
    onSave: (WalletEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var currencyCode by remember { mutableStateOf(initial?.currencyCode ?: defaultCurrencyCode) }
    var startText by remember {
        mutableStateOf(
            if (initial != null) CurrencyUtils.minorUnitsToEditableString(initial.startingBalanceMinor, initial.currencyCode) else "0"
        )
    }
    var showPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Wallet" else "Edit Wallet", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Wallet name (e.g. Cash, Savings)") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = { if (!hasTransactions) showPicker = true },
                    enabled = !hasTransactions,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    val info = CurrencyUtils.info(currencyCode)
                    Text("Currency: ${info.code} (${info.symbol})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (hasTransactions) {
                    Text("Currency is locked once transactions exist.", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                }

                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("Starting balance ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                val startMinor = CurrencyUtils.parseToMinorUnits(startText.ifBlank { "0" }, currencyCode)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (startMinor != null) {
                                onSave(
                                    (initial ?: WalletEntity(name = name, currencyCode = currencyCode)).copy(
                                        name = name.trim(),
                                        description = description.trim(),
                                        currencyCode = currencyCode,
                                        startingBalanceMinor = startMinor
                                    )
                                )
                            }
                        },
                        enabled = name.isNotBlank() && startMinor != null,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }

    if (showPicker) {
        CurrencyPickerDialog(
            selectedCode = currencyCode,
            onSelect = { currencyCode = it.code },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
fun WalletTransactionDialog(
    wallet: WalletEntity,
    initial: WalletTransactionEntity?,
    type: String,
    categories: List<WalletCategoryEntity>,
    onAddCategory: (String) -> Unit,
    onSave: (WalletTransactionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember {
        mutableStateOf(
            if (initial != null) CurrencyUtils.minorUnitsToEditableString(initial.amountMinor, wallet.currencyCode) else ""
        )
    }
    var category by remember { mutableStateOf(initial?.category ?: categories.firstOrNull()?.name ?: if (type == "INCOME") "Income" else "Expense") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var newCategory by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (initial != null) "Edit ${type.lowercase().replaceFirstChar { it.uppercase() }}" else "New ${type.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.textPrimary
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${wallet.currencyCode})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description / note") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Text("Category", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        MinimalChip(cat.name, category == cat.name, { category = cat.name })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        placeholder = { Text("Add custom category") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (newCategory.isNotBlank()) {
                                val clean = newCategory.trim()
                                onAddCategory(clean)
                                category = clean
                                newCategory = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Add") }
                }

                val parsed = CurrencyUtils.parseToMinorUnits(amountText, wallet.currencyCode)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (parsed != null && parsed > 0L) {
                                onSave(
                                    (initial ?: WalletTransactionEntity(
                                        walletId = wallet.id,
                                        type = type,
                                        amountMinor = parsed,
                                        category = category
                                    )).copy(
                                        amountMinor = parsed,
                                        category = category,
                                        description = description.trim()
                                    )
                                )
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

@Composable
fun WalletTransferDialog(
    wallets: List<WalletEntity>,
    initialFrom: WalletEntity,
    savedRates: List<ExchangeRateEntryEntity>,
    onTransfer: (WalletEntity, WalletEntity, Long, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var fromId by remember { mutableLongStateOf(initialFrom.id) }
    var toId by remember { mutableLongStateOf(wallets.firstOrNull { it.id != initialFrom.id }?.id ?: initialFrom.id) }
    val fromWallet = wallets.firstOrNull { it.id == fromId } ?: initialFrom
    val toWallet = wallets.firstOrNull { it.id == toId } ?: wallets.first { it.id != fromWallet.id }
    val sameCurrency = fromWallet.currencyCode.equals(toWallet.currencyCode, ignoreCase = true)

    val matchingSavedRate = remember(fromWallet.currencyCode, toWallet.currencyCode, savedRates) {
        savedRates.firstOrNull {
            it.fromCode.equals(fromWallet.currencyCode, true) && it.toCode.equals(toWallet.currencyCode, true)
        }
    }
    var amountText by remember { mutableStateOf("") }
    var rateText by remember(matchingSavedRate) { mutableStateOf(matchingSavedRate?.rateText ?: "") }
    var description by remember { mutableStateOf("") }

    val srcMinor = CurrencyUtils.parseToMinorUnits(amountText, fromWallet.currencyCode)
    val previewDestMinor = if (srcMinor != null && srcMinor > 0L) {
        if (sameCurrency) srcMinor
        else CurrencyUtils.convertMinorUnits(srcMinor, fromWallet.currencyCode, toWallet.currencyCode, rateText)
    } else null

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Transfer Between Wallets", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Text("Transfers update both wallets atomically and are excluded from Income & Expense totals.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)

                Text("From", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    wallets.forEach { w ->
                        MinimalChip("${w.name} (${w.currencyCode})", fromId == w.id, {
                            fromId = w.id
                            if (toId == w.id) toId = wallets.firstOrNull { it.id != w.id }?.id ?: w.id
                        })
                    }
                }
                Text("To", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    wallets.filter { it.id != fromId }.forEach { w ->
                        MinimalChip("${w.name} (${w.currencyCode})", toId == w.id, { toId = w.id })
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${fromWallet.currencyCode})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!sameCurrency) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Rate: 1 ${fromWallet.currencyCode} = ? ${toWallet.currencyCode}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (matchingSavedRate != null) {
                        Text(
                            "Last updated ${DateTimeUtils.formatDateFromMs(matchingSavedRate.updatedAt)} (manual offline rate)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.textMuted
                        )
                    }
                }

                if (previewDestMinor != null) {
                    Surface(color = glassFillColor(baseColor = AppColors.secondaryBg), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Preview: ${CurrencyUtils.format(srcMinor!!, fromWallet.currencyCode)} → ${CurrencyUtils.format(previewDestMinor, toWallet.currencyCode)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AppColors.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Note (optional)") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (srcMinor != null && previewDestMinor != null) {
                                onTransfer(fromWallet, toWallet, srcMinor, rateText.trim(), description.trim())
                            }
                        },
                        enabled = srcMinor != null && srcMinor > 0L && previewDestMinor != null && fromWallet.id != toWallet.id,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Confirm Transfer") }
                }
            }
        }
    }
}

@Composable
fun ExchangeRatesDialog(
    rates: List<ExchangeRateEntryEntity>,
    onSaveRate: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var fromCode by remember { mutableStateOf("USD") }
    var toCode by remember { mutableStateOf("PHP") }
    var rateText by remember { mutableStateOf("") }
    var pickingFrom by remember { mutableStateOf<Boolean?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Manual Exchange Rates", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Text("Live network exchange rates are unavailable in offline mode. Enter rates manually for cross-currency transfers.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickingFrom = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("From: $fromCode") }
                    OutlinedButton(onClick = { pickingFrom = false }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("To: $toCode") }
                }
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("1 $fromCode = ? $toCode") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (rateText.isNotBlank()) {
                            onSaveRate(fromCode, toCode, rateText.trim())
                            rateText = ""
                        }
                    },
                    enabled = rateText.toBigDecimalOrNull()?.let { it.signum() > 0 } == true && fromCode != toCode,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Save Rate") }

                if (rates.isNotEmpty()) {
                    HorizontalDivider(color = AppColors.borderSubtle.copy(alpha = 0.5f))
                    rates.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("1 ${r.fromCode} = ${r.rateText} ${r.toCode}", style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                                Text("Updated ${DateTimeUtils.formatDateFromMs(r.updatedAt)} · Manual", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done", color = AppColors.primary) }
                }
            }
        }
    }

    pickingFrom?.let { isFrom ->
        CurrencyPickerDialog(
            selectedCode = if (isFrom) fromCode else toCode,
            onSelect = { if (isFrom) fromCode = it.code else toCode = it.code },
            onDismiss = { pickingFrom = null }
        )
    }
}
