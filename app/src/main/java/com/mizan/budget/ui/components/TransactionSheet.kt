package com.mizan.budget.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.data.BudgetRules
import com.mizan.budget.data.local.CategoryEntity
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.local.TxType
import com.mizan.budget.ui.AccountWithBalance
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencyCode
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.mizanColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    editing: TransactionEntity?,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    var type by remember(editing) { mutableStateOf(editing?.type ?: TxType.EXPENSE) }
    var amountText by remember(editing) {
        mutableStateOf(
            if (editing != null) {
                if (editing.amount % 1.0 == 0.0) editing.amount.toLong().toString() else editing.amount.toString()
            } else ""
        )
    }
    var title by remember(editing) { mutableStateOf(editing?.title ?: "") }
    var note by remember(editing) { mutableStateOf(editing?.note ?: "") }
    var selectedAccountId by remember(editing, accounts) {
        mutableStateOf(
            editing?.accountId
                ?: accounts.firstOrNull { !it.account.isSpace && it.account.iconKey == "card" }?.account?.id
                ?: accounts.firstOrNull { !it.account.isSpace && it.account.name.equals("Telda", true) }?.account?.id
                ?: accounts.firstOrNull { !it.account.isSpace }?.account?.id
                ?: accounts.firstOrNull()?.account?.id
                ?: 1L
        )
    }
    var selectedToAccountId by remember(editing, accounts) {
        mutableStateOf(
            editing?.toAccountId
                ?: accounts.firstOrNull { it.account.id != selectedAccountId }?.account?.id
        )
    }
    var selectedCategoryId by remember(editing, categories) {
        mutableStateOf(editing?.categoryId ?: categories.firstOrNull()?.id)
    }
    var timestampMillis by remember(editing) {
        mutableStateOf(editing?.timestampMillis ?: System.currentTimeMillis())
    }
    var confirmDelete by remember { mutableStateOf(false) }

    // Ensure distinct destination when switching to Transfer
    LaunchedEffect(type, selectedAccountId) {
        if (type == TxType.TRANSFER && (selectedToAccountId == null || selectedToAccountId == selectedAccountId)) {
            selectedToAccountId = accounts.firstOrNull { it.account.id != selectedAccountId }?.account?.id
        }
    }

    val parsedAmount = amountText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val sourceAcc = accounts.firstOrNull { it.account.id == selectedAccountId }

    val priorOutgoingSameSource = if (
        editing != null &&
        editing.accountId == selectedAccountId &&
        (editing.type == TxType.EXPENSE || editing.type == TxType.TRANSFER)
    ) editing.amount else 0.0

    val validationError: String? = when {
        amountText.isBlank() -> null
        parsedAmount <= 0.0 -> "Enter an amount greater than 0"
        type == TxType.TRANSFER && (selectedToAccountId == null || selectedToAccountId == selectedAccountId) ->
            "Pick two different accounts for a transfer"
        (type == TxType.EXPENSE || type == TxType.TRANSFER) && sourceAcc != null ->
            BudgetRules.validateOutgoingAmount(
                accountName = sourceAcc.account.name,
                currentBalance = sourceAcc.balance,
                amount = parsedAmount,
                priorAmountOnSameAccount = priorOutgoingSameSource
            )
        else -> null
    }

    val canSave = parsedAmount > 0.0 && validationError == null &&
        (type != TxType.TRANSFER || (selectedToAccountId != null && selectedToAccountId != selectedAccountId))

    val wellColor by animateColorAsState(
        targetValue = if (validationError != null) scheme.errorContainer else scheme.surfaceContainerLowest,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "txAmountWell"
    )
    val wellInk by animateColorAsState(
        targetValue = when {
            validationError != null -> scheme.onErrorContainer
            type == TxType.INCOME -> ext.income
            type == TxType.TRANSFER -> scheme.secondary
            else -> scheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "txAmountInk"
    )

    val zoneId = remember { ZoneId.systemDefault() }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US) }
    val selectedDate = remember(timestampMillis) {
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()
    }
    val today = remember { LocalDate.now() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = scheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle(color = scheme.outlineVariant) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (editing == null) "Log Transaction" else "Edit Transaction",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface
                )
                if (editing != null) {
                    FilledTonalIconButton(
                        onClick = { confirmDelete = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = scheme.errorContainer,
                            contentColor = scheme.onErrorContainer
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete transaction")
                    }
                }
            }

            // 3-Way Connected M3 Expressive Type Toggle
            ExpressiveConnectedButtonGroup(
                items = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
                selected = type,
                onSelect = { type = it },
                labelOf = {
                    when (it) {
                        TxType.EXPENSE -> "Expense"
                        TxType.INCOME -> "Income"
                        else -> "Transfer"
                    }
                },
                checkedContainerColor = when (type) {
                    TxType.INCOME -> ext.incomeContainer
                    TxType.TRANSFER -> scheme.secondaryContainer
                    else -> scheme.primaryContainer
                },
                checkedContentColor = when (type) {
                    TxType.INCOME -> ext.onIncomeContainer
                    TxType.TRANSFER -> scheme.onSecondaryContainer
                    else -> scheme.onPrimaryContainer
                }
            )

            // Giant Sculptural Centered Amount Well
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = wellColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "AMOUNT (${activeCurrencyCode()})",
                        style = MaterialTheme.typography.labelMedium,
                        color = wellInk.copy(alpha = 0.72f)
                    )
                    BasicTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 10) {
                                amountText = cleaned
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.displayLarge.copy(
                            color = wellInk,
                            textAlign = TextAlign.Center,
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        cursorBrush = SolidColor(wellInk),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (amountText.isEmpty()) {
                                    Text(
                                        text = "0",
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            color = wellInk.copy(alpha = 0.28f),
                                            textAlign = TextAlign.Center
                                        )
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (validationError != null) {
                        Text(
                            text = validationError,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Account Picker with Live Balances
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (type == TxType.TRANSFER) "FROM ACCOUNT" else "ACCOUNT",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { acc ->
                        val selected = acc.account.id == selectedAccountId
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedAccountId = acc.account.id
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) scheme.primaryContainer else scheme.surfaceContainerLowest,
                            contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = acc.account.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatCurrency(acc.balance),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = if (selected) {
                                        scheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    } else {
                                        scheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Destination Account Picker for Transfers
            if (type == TxType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TO ACCOUNT / SPACE",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accounts.filter { it.account.id != selectedAccountId }.forEach { acc ->
                            val selected = acc.account.id == selectedToAccountId
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedToAccountId = acc.account.id
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLowest,
                                contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                                modifier = Modifier.heightIn(min = 52.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = acc.account.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatCurrency(acc.balance),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = if (selected) {
                                            scheme.onSecondaryContainer.copy(alpha = 0.78f)
                                        } else {
                                            scheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Category Chips (Expense / Income)
            if (type != TxType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "CATEGORY",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = cat.id == selectedCategoryId
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedCategoryId = cat.id
                                },
                                shape = CircleShape,
                                color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLowest,
                                contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                                modifier = Modifier.heightIn(min = 42.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = mizanIconForKey(cat.iconKey),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Title & Note Tonal Input Wells
            MizanTonalTextField(
                value = title,
                onValueChange = { title = it },
                label = "Title (optional)",
                placeholder = when (type) {
                    TxType.TRANSFER -> "e.g. Move to Rent Space"
                    TxType.INCOME -> "e.g. Salary or Freelance"
                    else -> categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Expense"
                }
            )

            MizanTonalTextField(
                value = note,
                onValueChange = { note = it },
                label = "Note (optional)",
                placeholder = "Merchant, receipt, or detail"
            )

            // Date Quick Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = selectedDate.format(dateFmt),
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val isToday = selectedDate == today
                    val isYesterday = selectedDate == today.minusDays(1)
                    DateChip(
                        label = "Today",
                        selected = isToday,
                        onClick = { timestampMillis = System.currentTimeMillis() }
                    )
                    DateChip(
                        label = "Yesterday",
                        selected = isYesterday,
                        onClick = {
                            timestampMillis = today.minusDays(1).atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
                        }
                    )
                    DateChip(
                        label = "-1d",
                        selected = false,
                        onClick = {
                            timestampMillis = selectedDate.minusDays(1).atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
                        }
                    )
                }
            }

            // Full-Width Expressive Primary Save CTA
            ExpressivePrimaryButton(
                text = if (editing == null) "Save ${if (parsedAmount > 0) formatCurrency(parsedAmount) else "Transaction"}" else "Update Transaction",
                icon = Icons.Rounded.Check,
                enabled = canSave,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val resolvedTitle = title.trim().ifEmpty {
                        when (type) {
                            TxType.TRANSFER -> {
                                val toName = accounts.firstOrNull { it.account.id == selectedToAccountId }?.account?.name ?: "Account"
                                "${sourceAcc?.account?.name ?: "Account"} → $toName"
                            }
                            TxType.INCOME -> "Income"
                            else -> categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Expense"
                        }
                    }
                    onSave(
                        TransactionEntity(
                            id = editing?.id ?: 0L,
                            externalId = editing?.externalId,
                            timestampMillis = timestampMillis,
                            title = resolvedTitle,
                            categoryId = if (type == TxType.TRANSFER) null else selectedCategoryId,
                            accountId = selectedAccountId,
                            toAccountId = if (type == TxType.TRANSFER) selectedToAccountId else null,
                            amount = parsedAmount,
                            type = type,
                            note = note.trim()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (confirmDelete && editing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            shape = RoundedCornerShape(32.dp),
            containerColor = scheme.surfaceContainerLow,
            title = { Text("Delete transaction?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Remove \"${editing.title}\" (${formatCurrency(editing.amount)})? Grove will keep balances non-negative.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(editing)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.error,
                        contentColor = scheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DateChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 38.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Filled tonal text field (18.dp corners, zero harsh wireframe border). */
@Composable
fun MizanTonalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant.copy(alpha = 0.65f)) }
        } else null,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(18.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = scheme.surfaceContainerLowest,
            unfocusedContainerColor = scheme.surfaceContainerLowest,
            disabledContainerColor = scheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedLabelColor = scheme.primary,
            unfocusedLabelColor = scheme.onSurfaceVariant
        ),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = scheme.onSurface,
            fontFeatureSettings = TabularFeatureSettings
        ),
        modifier = modifier.fillMaxWidth()
    )
}
