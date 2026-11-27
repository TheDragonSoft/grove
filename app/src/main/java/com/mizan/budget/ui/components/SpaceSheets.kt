package com.mizan.budget.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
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
import com.mizan.budget.data.local.AccountEntity
import com.mizan.budget.data.local.GroceryItemEntity
import com.mizan.budget.data.local.IngredientStatus
import com.mizan.budget.data.local.KitchenPantry
import com.mizan.budget.data.local.PlannedPaymentEntity
import com.mizan.budget.data.local.Recipe
import com.mizan.budget.data.local.TxType
import com.mizan.budget.data.local.WeekGroceryStock
import com.mizan.budget.ui.AccountWithBalance
import com.mizan.budget.ui.theme.MizanAccentSwatches
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencyCode
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import java.util.Locale
import kotlin.math.max

/**
 * Space Deposit / Withdraw bottom sheet with inline Edit Goal, CircularWavyProgressIndicator,
 * Connected Deposit/Withdraw Toggle, quick amount chips, and strict overdraft prevention.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun SpaceTransferSheet(
    space: AccountWithBalance,
    mainAccounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onConfirmTransfer: (fromId: Long, toId: Long, amount: Double, title: String) -> Unit,
    onUpdateTarget: (AccountEntity, Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    var isDeposit by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }
    var selectedMainId by remember(mainAccounts) {
        mutableStateOf(
            mainAccounts.firstOrNull { it.account.name.equals("Bank", true) }?.account?.id
                ?: mainAccounts.firstOrNull()?.account?.id
                ?: 1L
        )
    }
    var editingGoal by remember { mutableStateOf(false) }
    var goalText by remember(space.account.targetAmount) {
        mutableStateOf(if (space.account.targetAmount > 0) space.account.targetAmount.toLong().toString() else "")
    }

    val isRent = space.account.name.contains("Rent", true)
    val isSavings = space.account.name.contains("Saving", true)
    val accentColor = when {
        isRent -> ext.rentVault
        isSavings -> ext.savingsVault
        else -> Color(space.account.colorHex)
    }
    val containerColor = when {
        isRent -> ext.rentVaultContainer
        isSavings -> ext.savingsVaultContainer
        else -> accentColor.copy(alpha = if (ext.isDark) 0.28f else 0.16f)
    }
    val onContainerColor = when {
        isRent -> ext.onRentVaultContainer
        isSavings -> ext.onSavingsVaultContainer
        else -> scheme.onSurface
    }
    val polygon = when {
        isRent -> MaterialShapes.SoftBurst
        isSavings -> MaterialShapes.Clover4Leaf
        else -> MaterialShapes.PuffyDiamond
    }

    val progress = if (space.account.targetAmount > 0.0) {
        (space.balance / space.account.targetAmount).toFloat().coerceIn(0f, 1f)
    } else 0f

    val selectedMain = mainAccounts.firstOrNull { it.account.id == selectedMainId }
    val parsedAmount = amountText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val sourceName = if (isDeposit) selectedMain?.account?.name ?: "Account" else space.account.name
    val sourceBalance = if (isDeposit) selectedMain?.balance ?: 0.0 else space.balance

    val overdraftError = if (amountText.isBlank()) {
        null
    } else {
        BudgetRules.validateOutgoingAmount(sourceName, sourceBalance, parsedAmount)
    }

    val wellBg by animateColorAsState(
        targetValue = if (overdraftError != null) scheme.errorContainer else scheme.surfaceContainerLowest,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "spaceAmtBg"
    )
    val wellInk by animateColorAsState(
        targetValue = if (overdraftError != null) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "spaceAmtInk"
    )

    val remainingToGoal = max(0.0, space.account.targetAmount - space.balance)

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with Wavy Ring Medallion & Inline Edit Goal Trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ExpressiveWavyRingBadge(
                    progress = progress,
                    ringColor = accentColor,
                    trackColor = accentColor.copy(alpha = 0.20f),
                    innerPolygon = polygon,
                    innerContainerColor = containerColor,
                    diameter = 56.dp,
                    innerSize = 40.dp
                ) {
                    Icon(
                        imageVector = mizanIconForKey(space.account.iconKey),
                        contentDescription = null,
                        tint = onContainerColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = space.account.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (space.account.targetAmount > 0) {
                            "${formatCurrency(space.balance)} of ${formatCurrency(space.account.targetAmount)}"
                        } else {
                            "${formatCurrency(space.balance)} saved"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = { editingGoal = !editingGoal },
                    shape = CircleShape,
                    color = if (editingGoal) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    contentColor = if (editingGoal) scheme.onPrimaryContainer else scheme.onSurface,
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Goal", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Inline Goal Editor (zero nested dialogs)
            AnimatedVisibility(visible = editingGoal) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MizanTonalTextField(
                            value = goalText,
                            onValueChange = { s -> goalText = s.filter { it.isDigit() || it == '.' } },
                            label = "Target Goal (${activeCurrencyCode()})",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = {
                                val parsed = goalText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                                onUpdateTarget(space.account, parsed)
                                editingGoal = false
                            },
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Save space goal")
                        }
                    }
                }
            }

            // 2-Way Connected Deposit / Withdraw Toggle
            ExpressiveConnectedButtonGroup(
                items = listOf(true, false),
                selected = isDeposit,
                onSelect = { isDeposit = it },
                labelOf = { if (it) "Deposit" else "Withdraw" }
            )

            // Giant Tabular Amount Input Well
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = wellBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isDeposit) "DEPOSIT AMOUNT (${activeCurrencyCode()})" else "WITHDRAW AMOUNT (${activeCurrencyCode()})",
                        style = MaterialTheme.typography.labelMedium,
                        color = wellInk.copy(alpha = 0.7f)
                    )
                    BasicTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 10) amountText = cleaned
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
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (amountText.isEmpty()) {
                                    Text(
                                        "0",
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            color = wellInk.copy(alpha = 0.25f)
                                        )
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (overdraftError != null) {
                        Text(
                            text = overdraftError,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Quick Amount Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(500.0, 1000.0, 2000.0).forEach { preset ->
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            amountText = preset.toLong().toString()
                        },
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "+${formatEgpNumber(preset)}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onSurface
                            )
                        }
                    }
                }

                val fillAmt = if (isDeposit) {
                    if (remainingToGoal > 0.0) minOf(remainingToGoal, sourceBalance) else sourceBalance
                } else {
                    space.balance
                }
                if (fillAmt > 0.0) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            amountText = if (fillAmt % 1.0 == 0.0) fillAmt.toLong().toString() else String.format(Locale.US, "%.2f", fillAmt)
                        },
                        shape = CircleShape,
                        color = containerColor,
                        contentColor = onContainerColor,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isDeposit && remainingToGoal > 0.0) "Fill Goal" else "Max",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Main Account Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isDeposit) "FROM ACCOUNT" else "TO ACCOUNT",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mainAccounts.forEach { acc ->
                        val selected = acc.account.id == selectedMainId
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedMainId = acc.account.id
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
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    formatCurrency(acc.balance),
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

            ExpressivePrimaryButton(
                text = if (isDeposit) {
                    "Deposit to ${space.account.name}"
                } else {
                    "Withdraw to ${selectedMain?.account?.name ?: "Account"}"
                },
                icon = if (isDeposit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                enabled = parsedAmount > 0.0 && overdraftError == null && selectedMain != null,
                onClick = {
                    if (selectedMain != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isDeposit) {
                            onConfirmTransfer(
                                selectedMain.account.id,
                                space.account.id,
                                parsedAmount,
                                "${selectedMain.account.name} → ${space.account.name}"
                            )
                        } else {
                            onConfirmTransfer(
                                space.account.id,
                                selectedMain.account.id,
                                parsedAmount,
                                "${space.account.name} → ${selectedMain.account.name}"
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Add Space Bottom Sheet with live interactive Preview Space Card,
 * 48dp swatch touch targets, and 48dp squircle icon picker.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddSpaceSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, target: Double, colorHex: Long, iconKey: String) -> Unit,
    vaultsLabel: String = "Telda Spaces"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(MizanAccentSwatches.first()) }
    var selectedIcon by remember { mutableStateOf("savings") }

    val iconChoices = remember {
        listOf("savings", "rent", "travel", "tech", "emergency", "gift")
    }
    val parsedTarget = targetText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val previewAccent = Color(selectedColor)
    val previewBg = previewAccent.copy(alpha = if (ext.isDark) 0.28f else 0.16f)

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val singularVault = vaultsLabel.trim().removeSuffix("s").ifBlank { "Space" }
            Text(
                text = "New $singularVault",
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface
            )

            // Live Interactive Preview Space Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = previewBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ExpressiveWavyRingBadge(
                        progress = 0.35f,
                        ringColor = previewAccent,
                        trackColor = previewAccent.copy(alpha = 0.22f),
                        innerPolygon = MaterialShapes.PuffyDiamond,
                        innerContainerColor = scheme.surfaceContainerLowest.copy(alpha = 0.78f),
                        diameter = 60.dp,
                        innerSize = 42.dp
                    ) {
                        Icon(
                            imageVector = mizanIconForKey(selectedIcon),
                            contentDescription = null,
                            tint = previewAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "LIVE PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant
                        )
                        Text(
                            text = name.trim().ifEmpty { "Emergency Vault" },
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (parsedTarget > 0) "${formatCurrency(0.0)} / ${formatCurrency(parsedTarget)}" else "No goal target set",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            MizanTonalTextField(
                value = name,
                onValueChange = { name = it },
                label = "Space Name",
                placeholder = "e.g. PC Upgrade, Travel, Emergency"
            )

            MizanTonalTextField(
                value = targetText,
                onValueChange = { s -> targetText = s.filter { it.isDigit() || it == '.' } },
                label = "Target Goal in ${activeCurrencyCode()} (optional)",
                placeholder = "e.g. 5000",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ACCENT COLOR", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MizanAccentSwatches) { hex ->
                        val isSelected = hex == selectedColor
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.RadioButton) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedColor = hex
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) Modifier.border(3.dp, scheme.onSurface, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ICON", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(iconChoices) { key ->
                        val isSelected = key == selectedIcon
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIcon = key
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerLowest,
                            contentColor = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = mizanIconForKey(key),
                                    contentDescription = key,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Create Space",
                icon = Icons.Rounded.Add,
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCreate(name.trim(), parsedTarget, selectedColor, selectedIcon)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Payday Split Sheet — transfers Rent & Savings into their respective Spaces in one atomic ritual,
 * with cycle-level duplicate-split guard banner and strict overdraft check.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun PaydaySplitSheet(
    mainAccounts: List<AccountWithBalance>,
    defaultRent: Double,
    defaultSavings: Double,
    alreadySplitThisCycle: Boolean,
    cycleLabel: String,
    onDismiss: () -> Unit,
    onConfirmSplit: (fromId: Long, rentAmount: Double, savingsAmount: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    var fromAccountId by remember(mainAccounts) {
        mutableStateOf(
            mainAccounts.firstOrNull { it.account.name.equals("Bank", true) }?.account?.id
                ?: mainAccounts.firstOrNull()?.account?.id
                ?: 1L
        )
    }
    var rentText by remember(defaultRent) { mutableStateOf(defaultRent.toLong().toString()) }
    var savingsText by remember(defaultSavings) { mutableStateOf(defaultSavings.toLong().toString()) }

    val sourceAcc = mainAccounts.firstOrNull { it.account.id == fromAccountId }
    val rentVal = rentText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val savVal = savingsText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val totalSplit = rentVal + savVal

    val overdraftError = if (sourceAcc != null && totalSplit > 0.0) {
        BudgetRules.validateOutgoingAmount(sourceAcc.account.name, sourceAcc.balance, totalSplit)
    } else if (totalSplit <= 0.0) {
        "Enter at least one non-zero split amount"
    } else null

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveShapeBadge(
                    polygon = MaterialShapes.Cookie9Sided,
                    containerColor = scheme.tertiaryContainer,
                    size = 48.dp
                ) {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text("Payday Split", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
                    Text(cycleLabel, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }

            if (alreadySplitThisCycle) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ext.warningContainer,
                    contentColor = ext.onWarningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(22.dp))
                        Text(
                            text = "You already ran Payday Split in $cycleLabel. Only continue if you intentionally want an extra top-up.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FUND FROM", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mainAccounts.forEach { acc ->
                        val selected = acc.account.id == fromAccountId
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                fromAccountId = acc.account.id
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) scheme.primaryContainer else scheme.surfaceContainerLowest,
                            contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    formatCurrency(acc.balance),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularFeatureSettings),
                                    color = if (selected) scheme.onPrimaryContainer.copy(0.75f) else scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MizanTonalTextField(
                    value = rentText,
                    onValueChange = { s -> rentText = s.filter { it.isDigit() || it == '.' } },
                    label = "Rent Space (${activeCurrencyCode()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                MizanTonalTextField(
                    value = savingsText,
                    onValueChange = { s -> savingsText = s.filter { it.isDigit() || it == '.' } },
                    label = "Savings Space (${activeCurrencyCode()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Total & Validation Banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (overdraftError != null) scheme.errorContainer else scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Total Transfer",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (overdraftError != null) scheme.onErrorContainer else scheme.onSurfaceVariant
                        )
                        Text(
                            formatCurrency(totalSplit),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = TabularFeatureSettings),
                            color = if (overdraftError != null) scheme.onErrorContainer else scheme.onSurface
                        )
                    }
                    if (overdraftError != null) {
                        Text(
                            overdraftError,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onErrorContainer
                        )
                    } else if (sourceAcc != null) {
                        Text(
                            "${sourceAcc.account.name} left after split: ${formatCurrency(max(0.0, sourceAcc.balance - totalSplit))}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularFeatureSettings),
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Transfer ${formatCurrency(totalSplit)}",
                icon = Icons.Rounded.Bolt,
                enabled = totalSplit > 0.0 && overdraftError == null && sourceAcc != null,
                containerColor = scheme.tertiary,
                contentColor = scheme.onTertiary,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirmSplit(fromAccountId, rentVal, savVal)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Editorial Recipe Detail Sheet with MaterialShapes.Cookie12Sided appliance hero,
 * numbered steps, Pro Tip callout, and sticky Week 1-4 Add-to-Basket footer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailSheet(
    recipe: Recipe,
    defaultWeek: Int,
    weekStock: WeekGroceryStock? = null,
    onDismiss: () -> Unit,
    onAddIngredientsToWeek: (Recipe, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    var targetWeek by remember(defaultWeek) { mutableIntStateOf(defaultWeek.coerceIn(1, 4)) }
    var addedWeeks by remember(recipe.id) { mutableStateOf<Set<Int>>(emptySet()) }

    val primaryAppliance = recipe.appliances.firstOrNull() ?: "Air Fryer"
    val heroContainer = when {
        primaryAppliance.contains("Air Fryer", true) -> scheme.tertiaryContainer
        primaryAppliance.contains("Microwave", true) -> scheme.secondaryContainer
        else -> scheme.primaryContainer
    }
    val onHeroContainer = when {
        primaryAppliance.contains("Air Fryer", true) -> scheme.onTertiaryContainer
        primaryAppliance.contains("Microwave", true) -> scheme.onSecondaryContainer
        else -> scheme.onPrimaryContainer
    }
    val applianceIcon = when {
        primaryAppliance.contains("Air Fryer", true) -> Icons.Rounded.LocalFireDepartment
        primaryAppliance.contains("Microwave", true) -> Icons.Rounded.Microwave
        else -> Icons.Rounded.RiceBowl
    }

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
                .fillMaxHeight(0.90f)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Appliance-tinted Hero Header Card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = heroContainer,
                    contentColor = onHeroContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ExpressiveShapeBadge(
                                polygon = MaterialShapes.Cookie12Sided,
                                containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.78f),
                                size = 68.dp
                            ) {
                                Icon(
                                    imageVector = applianceIcon,
                                    contentDescription = primaryAppliance,
                                    tint = onHeroContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = recipe.category.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onHeroContainer.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = recipe.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = onHeroContainer
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val chips = buildList {
                                add(primaryAppliance)
                                if (recipe.tempLabel.isNotBlank()) add(recipe.tempLabel)
                                add("${recipe.totalMinutes} min")
                                if (recipe.caloriesKcal > 0) add("${recipe.caloriesKcal} kcal")
                                add("${recipe.proteinGrams}g protein")
                                add("~${formatCurrency(recipe.estCost)}")
                            }
                            chips.forEach { stat ->
                                Surface(
                                    shape = CircleShape,
                                    color = scheme.surfaceContainerLowest.copy(alpha = 0.72f),
                                    contentColor = scheme.onSurface
                                ) {
                                    Text(
                                        text = stat,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Ingredients Card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Ingredients", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
                        recipe.ingredients.forEach { ing ->
                            val status = weekStock?.let { KitchenPantry.ingredientStatus(ing, it) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ing.name, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                                    Text(
                                        "${ing.qty} · ${ing.store}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                                if (status != null) {
                                    val (pillBg, pillFg, pillText) = when (status) {
                                        IngredientStatus.BOUGHT -> Triple(ext.incomeContainer, ext.onIncomeContainer, "Bought ✓")
                                        IngredientStatus.ON_WEEK_LIST -> Triple(scheme.secondaryContainer, scheme.onSecondaryContainer, "Wk ${weekStock.week} list")
                                        IngredientStatus.CARRYOVER -> Triple(scheme.primaryContainer, scheme.onPrimaryContainer, "From Wk ${weekStock.week - 1}")
                                        IngredientStatus.PANTRY -> Triple(scheme.surfaceContainerHigh, scheme.onSurfaceVariant, "Pantry")
                                        IngredientStatus.MISSING -> Triple(ext.expenseContainer, ext.onExpenseContainer, "Missing")
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = pillBg,
                                        contentColor = pillFg
                                    ) {
                                        Text(
                                            text = pillText,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    "~${formatCurrency(ing.estPriceEgp)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Numbered Steps
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Method", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
                    recipe.steps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        )
                                    )
                                }
                            }
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyLarge,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Pro Tip Callout
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(20.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("PRO TIP", style = MaterialTheme.typography.labelMedium)
                            Text(recipe.proTip, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            // Sticky Footer with Connected Wk 1-4 Selector + Add to Basket CTA
            Surface(
                color = scheme.surfaceContainerLowest,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExpressiveConnectedButtonGroup(
                        items = listOf(1, 2, 3, 4),
                        selected = targetWeek,
                        onSelect = { targetWeek = it },
                        labelOf = { "Wk $it" },
                        height = 42.dp,
                        checkedContainerColor = scheme.tertiaryContainer,
                        checkedContentColor = scheme.onTertiaryContainer
                    )
                    val alreadyAdded = targetWeek in addedWeeks
                    ExpressivePrimaryButton(
                        text = if (alreadyAdded) "Added to Week $targetWeek ✓" else "Add Ingredients to Week $targetWeek",
                        icon = if (alreadyAdded) Icons.Rounded.Check else Icons.Rounded.AddShoppingCart,
                        containerColor = if (alreadyAdded) ext.income else scheme.primary,
                        contentColor = if (alreadyAdded) scheme.onPrimary else scheme.onPrimary,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddIngredientsToWeek(recipe, targetWeek)
                            addedWeeks = addedWeeks + targetWeek
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Clean CSV Data Hub Sheet — ZERO third-party promotional clutter.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CsvDataHubSheet(
    onDismiss: () -> Unit,
    onImportAnyCsv: () -> Unit,
    onExportTransactionsCsv: () -> Unit,
    onExportBudgetPlanCsv: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("CSV Data Hub", style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)

            // Import Hero Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Import Any CSV", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Grove automatically detects whether your file is a transactions ledger, a monthly budget plan, or a 4-week grocery schedule.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.84f)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Transactions", "Budget Plan", "Grocery Plan").forEach { tag ->
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerLowest.copy(alpha = 0.72f),
                                contentColor = scheme.onSurface
                            ) {
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    ExpressivePrimaryButton(
                        text = "Select CSV File",
                        icon = Icons.Rounded.UploadFile,
                        onClick = {
                            onDismiss()
                            onImportAnyCsv()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Export Segmented List
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "EXPORT BACKUPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                ExpressiveSegmentedRow(
                    index = 0,
                    count = 2,
                    onClick = {
                        onDismiss()
                        onExportTransactionsCsv()
                    }
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Export Clean Transactions CSV", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "UTF-8 ledger compatible with spreadsheets",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = scheme.onSurfaceVariant)
                }
                ExpressiveSegmentedRow(
                    index = 1,
                    count = 2,
                    onClick = {
                        onDismiss()
                        onExportBudgetPlanCsv()
                    }
                ) {
                    Icon(
                        Icons.Rounded.PieChart,
                        contentDescription = null,
                        tint = scheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Export Budget Plan CSV", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pockets, category caps, and cycle config",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Sync Account Balance Dialog with MaterialShapes.Arch badge & live Adjustment Delta chip.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditAccountBalanceDialog(
    accountWithBalance: AccountWithBalance,
    onDismiss: () -> Unit,
    onSaveBalance: (AccountEntity, Double) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    var inputText by remember(accountWithBalance) {
        mutableStateOf(
            if (accountWithBalance.balance % 1.0 == 0.0) accountWithBalance.balance.toLong().toString()
            else String.format(Locale.US, "%.2f", accountWithBalance.balance)
        )
    }

    val desired = inputText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    val delta = if (desired != null) desired - accountWithBalance.balance else null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        icon = {
            ExpressiveShapeBadge(
                polygon = MaterialShapes.Arch,
                containerColor = scheme.primaryContainer,
                size = 52.dp
            ) {
                Icon(
                    imageVector = mizanIconForKey(accountWithBalance.account.iconKey),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        title = {
            Text(
                "Sync ${accountWithBalance.account.name}",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Current recorded balance: ${formatCurrency(accountWithBalance.balance)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TabularFeatureSettings),
                    color = scheme.onSurfaceVariant
                )
                MizanTonalTextField(
                    value = inputText,
                    onValueChange = { s ->
                        val cleaned = s.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) inputText = cleaned
                    },
                    label = "Actual Balance (${activeCurrencyCode()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                if (delta != null && kotlin.math.abs(delta) > 0.01) {
                    val isPositive = delta > 0.0
                    Surface(
                        shape = CircleShape,
                        color = if (isPositive) ext.incomeContainer else ext.expenseContainer,
                        contentColor = if (isPositive) ext.onIncomeContainer else ext.onExpenseContainer
                    ) {
                        Text(
                            text = "Adjustment: ${formatCurrency(delta, includeSign = true)}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (desired != null) onSaveBalance(accountWithBalance.account, desired)
                },
                enabled = desired != null,
                shape = CircleShape
            ) {
                Text("Sync Balance")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Quick Grocery Checkout Confirmation Sheet — lets the user adjust the final receipt total
 * and pick Telda vs. Cash (or Bank) in one tap with live overdraft validation before logging.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun GroceryCheckoutSheet(
    week: Int,
    checkedItems: List<GroceryItemEntity>,
    mainAccounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onConfirmCheckout: (finalAmount: Double, accountId: Long, note: String) -> Unit,
    weeklyCardName: String = "Telda"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme

    val estimatedTotal = remember(checkedItems) { checkedItems.sumOf { it.unitPrice } }
    var amountText by remember(estimatedTotal) {
        mutableStateOf(
            if (estimatedTotal % 1.0 == 0.0) estimatedTotal.toLong().toString()
            else String.format(Locale.US, "%.2f", estimatedTotal)
        )
    }
    var noteText by remember(checkedItems) {
        mutableStateOf(checkedItems.joinToString(", ") { it.name }.take(180))
    }
    var selectedAccountId by remember(mainAccounts, estimatedTotal, weeklyCardName) {
        val weeklyCard = mainAccounts.firstOrNull { it.account.name.contains(weeklyCardName, ignoreCase = true) }
            ?: mainAccounts.firstOrNull { it.account.iconKey == "card" }
        val covering = mainAccounts.firstOrNull { it.balance >= estimatedTotal - 0.01 }
        val defaultId = when {
            weeklyCard != null && weeklyCard.balance >= estimatedTotal - 0.01 -> weeklyCard.account.id
            covering != null -> covering.account.id
            weeklyCard != null -> weeklyCard.account.id
            else -> mainAccounts.firstOrNull()?.account?.id ?: 1L
        }
        mutableStateOf(defaultId)
    }

    val selectedAccount = mainAccounts.firstOrNull { it.account.id == selectedAccountId }
    val parsedAmount = amountText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val overdraftError = when {
        amountText.isBlank() -> null
        parsedAmount <= 0.0 -> "Receipt total must be greater than 0"
        selectedAccount != null -> BudgetRules.validateOutgoingAmount(
            accountName = selectedAccount.account.name,
            currentBalance = selectedAccount.balance,
            amount = parsedAmount
        )
        else -> null
    }

    val wellBg by animateColorAsState(
        targetValue = if (overdraftError != null) scheme.errorContainer else scheme.surfaceContainerLowest,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "checkoutAmtBg"
    )
    val wellInk by animateColorAsState(
        targetValue = if (overdraftError != null) scheme.onErrorContainer else scheme.onSurface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "checkoutAmtInk"
    )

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveShapeBadge(
                    polygon = MaterialShapes.Sunny,
                    containerColor = scheme.tertiaryContainer,
                    size = 48.dp
                ) {
                    Icon(
                        Icons.Rounded.ShoppingCartCheckout,
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        "Confirm Grocery Run",
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )
                    Text(
                        "Week $week · ${checkedItems.size} items · Est. ${formatCurrency(estimatedTotal)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            // Editable Final Receipt Total Well
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = wellBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ACTUAL RECEIPT TOTAL (${activeCurrencyCode()})",
                        style = MaterialTheme.typography.labelMedium,
                        color = wellInk.copy(alpha = 0.72f)
                    )
                    BasicTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 10) amountText = cleaned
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
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (amountText.isEmpty()) {
                                    Text(
                                        "0",
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            color = wellInk.copy(alpha = 0.25f)
                                        )
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (overdraftError != null) {
                        Text(
                            text = overdraftError,
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Quick Receipt Adjustment Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-20.0, -10.0, 10.0, 25.0, 50.0).forEach { delta ->
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = max(1.0, parsedAmount + delta)
                            amountText = if (next % 1.0 == 0.0) next.toLong().toString() else String.format(Locale.US, "%.2f", next)
                        },
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (delta > 0) "+${delta.toInt()}" else "${delta.toInt()}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onSurface
                            )
                        }
                    }
                }
            }

            // Paid With Account Selector (Telda / Cash / Bank)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "PAID WITH",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mainAccounts.forEach { acc ->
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
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    formatCurrency(acc.balance),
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

            MizanTonalTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = "Items / Store Note",
                placeholder = "e.g. Supermarket + Fresh Market"
            )

            ExpressivePrimaryButton(
                text = "Log ${formatCurrency(parsedAmount)} via ${selectedAccount?.account?.name ?: "Card"}",
                icon = Icons.Rounded.Check,
                enabled = parsedAmount > 0.0 && overdraftError == null && selectedAccount != null,
                containerColor = scheme.tertiary,
                contentColor = scheme.onTertiary,
                onClick = {
                    if (selectedAccount != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirmCheckout(parsedAmount, selectedAccount.account.id, noteText.trim())
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Confirmation Sheet for moving weekly spending allowance (e.g. Bank -> Weekly Card).
 * Eliminates accidental 1-tap silent money transfers.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun WeeklyTeldaTopUpSheet(
    suggestedAmount: Double,
    mainAccounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onConfirmTransfer: (fromId: Long, toId: Long, amount: Double) -> Unit,
    weeklyCardName: String = "Telda"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme

    var fromId by remember(mainAccounts) {
        mutableStateOf(
            mainAccounts.firstOrNull { it.account.iconKey == "bank" || it.account.name.equals("Bank", true) }?.account?.id
                ?: mainAccounts.firstOrNull()?.account?.id
                ?: 1L
        )
    }
    var toId by remember(mainAccounts, weeklyCardName, fromId) {
        val preferred = mainAccounts.firstOrNull { it.account.name.equals(weeklyCardName, true) }
            ?: mainAccounts.firstOrNull { it.account.iconKey == "card" }
            ?: mainAccounts.getOrNull(1)
        mutableStateOf(
            preferred?.takeIf { it.account.id != fromId }?.account?.id
                ?: mainAccounts.firstOrNull { it.account.id != fromId }?.account?.id
                ?: mainAccounts.firstOrNull()?.account?.id
                ?: 1L
        )
    }
    var amountText by remember(suggestedAmount) {
        mutableStateOf(
            if (suggestedAmount % 1.0 == 0.0) suggestedAmount.toLong().toString()
            else String.format(Locale.US, "%.2f", suggestedAmount)
        )
    }

    val fromAcc = mainAccounts.firstOrNull { it.account.id == fromId }
    val toAcc = mainAccounts.firstOrNull { it.account.id == toId }
    val parsedAmount = amountText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val error = when {
        fromId == toId -> "Pick two different wallets"
        amountText.isBlank() -> null
        fromAcc != null -> BudgetRules.validateOutgoingAmount(fromAcc.account.name, fromAcc.balance, parsedAmount)
        else -> null
    }
    val cardTitle = if (weeklyCardName.contains("card", ignoreCase = true)) {
        "Top Up $weeklyCardName"
    } else {
        "Top Up $weeklyCardName Card"
    }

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveShapeBadge(
                    polygon = MaterialShapes.Arch,
                    containerColor = scheme.secondaryContainer,
                    size = 48.dp
                ) {
                    Icon(
                        Icons.Rounded.CreditCard,
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(cardTitle, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
                    Text(
                        "Moves weekly spending money without changing your total balance",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (error != null) scheme.errorContainer else scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                val ink = if (error != null) scheme.onErrorContainer else scheme.onSurface
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("TRANSFER AMOUNT (${activeCurrencyCode()})", style = MaterialTheme.typography.labelMedium, color = ink.copy(0.72f))
                    BasicTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 10) amountText = cleaned
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.displayLarge.copy(
                            color = ink,
                            textAlign = TextAlign.Center,
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        cursorBrush = SolidColor(ink),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error, style = MaterialTheme.typography.labelMedium, color = scheme.onErrorContainer, textAlign = TextAlign.Center)
                    } else if (fromAcc != null && toAcc != null) {
                        Text(
                            "${fromAcc.account.name} (${formatCurrency(fromAcc.balance)}) → ${toAcc.account.name} (${formatCurrency(toAcc.balance)})",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularFeatureSettings),
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FROM WALLET", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mainAccounts.forEach { acc ->
                        val sel = acc.account.id == fromId
                        Surface(
                            onClick = {
                                fromId = acc.account.id
                                if (toId == acc.account.id) {
                                    toId = mainAccounts.firstOrNull { it.account.id != acc.account.id }?.account?.id ?: toId
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = if (sel) scheme.primaryContainer else scheme.surfaceContainerLowest,
                            contentColor = if (sel) scheme.onPrimaryContainer else scheme.onSurface
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall)
                                Text(formatCurrency(acc.balance), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularFeatureSettings))
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TO WALLET", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mainAccounts.filter { it.account.id != fromId }.forEach { acc ->
                        val sel = acc.account.id == toId
                        Surface(
                            onClick = { toId = acc.account.id },
                            shape = RoundedCornerShape(18.dp),
                            color = if (sel) scheme.secondaryContainer else scheme.surfaceContainerLowest,
                            contentColor = if (sel) scheme.onSecondaryContainer else scheme.onSurface
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall)
                                Text(formatCurrency(acc.balance), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularFeatureSettings))
                            }
                        }
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Move ${formatCurrency(parsedAmount)} to ${toAcc?.account?.name ?: weeklyCardName}",
                icon = Icons.Rounded.SwapHoriz,
                enabled = parsedAmount > 0.0 && error == null && fromAcc != null && toAcc != null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirmTransfer(fromId, toId, parsedAmount)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Confirmation Sheet for Planned Bills (Pay Now / Receive) so an accidental brush never drains money.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ConfirmBillPaymentSheet(
    bill: PlannedPaymentEntity,
    mainAccounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, accountId: Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme

    var amountText by remember(bill) {
        mutableStateOf(
            if (bill.amount % 1.0 == 0.0) bill.amount.toLong().toString()
            else String.format(Locale.US, "%.2f", bill.amount)
        )
    }
    var selectedAccountId by remember(bill, mainAccounts) {
        val defaultId = if (bill.type == TxType.TRANSFER) {
            mainAccounts.firstOrNull { it.account.name.equals("Bank", true) }?.account?.id
                ?: mainAccounts.firstOrNull()?.account?.id ?: bill.accountId
        } else {
            mainAccounts.firstOrNull { it.account.id == bill.accountId }?.account?.id
                ?: mainAccounts.firstOrNull()?.account?.id ?: bill.accountId
        }
        mutableStateOf(defaultId)
    }

    val chosenAcc = mainAccounts.firstOrNull { it.account.id == selectedAccountId }
    val parsedAmount = amountText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    val error = when {
        amountText.isBlank() -> null
        parsedAmount <= 0.0 -> "Amount must be greater than 0"
        bill.type != TxType.INCOME && chosenAcc != null ->
            BudgetRules.validateOutgoingAmount(chosenAcc.account.name, chosenAcc.balance, parsedAmount)
        else -> null
    }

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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveShapeBadge(
                    polygon = MaterialShapes.Slanted,
                    containerColor = scheme.primaryContainer,
                    size = 48.dp
                ) {
                    Text(
                        "D${bill.dayOfMonth}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularFeatureSettings),
                        color = scheme.onPrimaryContainer
                    )
                }
                Column {
                    Text(
                        text = when (bill.type) {
                            TxType.INCOME -> "Confirm Income"
                            TxType.TRANSFER -> "Confirm Space Transfer"
                            else -> "Confirm Bill Payment"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface
                    )
                    Text(bill.title, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (error != null) scheme.errorContainer else scheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                val ink = if (error != null) scheme.onErrorContainer else scheme.onSurface
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("ACTUAL AMOUNT (${activeCurrencyCode()})", style = MaterialTheme.typography.labelMedium, color = ink.copy(0.72f))
                    BasicTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() || it == '.' }
                            if (cleaned.count { it == '.' } <= 1 && cleaned.length <= 10) amountText = cleaned
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.displayLarge.copy(
                            color = ink,
                            textAlign = TextAlign.Center,
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        cursorBrush = SolidColor(ink),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error, style = MaterialTheme.typography.labelMedium, color = scheme.onErrorContainer, textAlign = TextAlign.Center)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (bill.type == TxType.INCOME) "DEPOSIT INTO" else "PAY FROM WALLET",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mainAccounts.forEach { acc ->
                        val sel = acc.account.id == selectedAccountId
                        Surface(
                            onClick = { selectedAccountId = acc.account.id },
                            shape = RoundedCornerShape(18.dp),
                            color = if (sel) scheme.primaryContainer else scheme.surfaceContainerLowest,
                            contentColor = if (sel) scheme.onPrimaryContainer else scheme.onSurface
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(acc.account.name, style = MaterialTheme.typography.titleSmall)
                                Text(formatCurrency(acc.balance), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TabularFeatureSettings))
                            }
                        }
                    }
                }
            }

            ExpressivePrimaryButton(
                text = when (bill.type) {
                    TxType.INCOME -> "Receive ${formatCurrency(parsedAmount)}"
                    TxType.TRANSFER -> "Transfer ${formatCurrency(parsedAmount)}"
                    else -> "Pay ${formatCurrency(parsedAmount)}"
                },
                icon = Icons.Rounded.Check,
                enabled = parsedAmount > 0.0 && error == null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirm(parsedAmount, selectedAccountId)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Interactive 4-Step "How Grove Works" Walkthrough & Quick Guide.
 * Shown once on first launch and always reachable via the `?` button on Home or the Side Drawer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroveGuideSheet(
    onDismiss: () -> Unit,
    weeklyCardName: String = "Telda",
    vaultsLabel: String = "Telda Spaces"
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme
    val curCode = activeCurrencyCode()
    var step by remember { mutableIntStateOf(0) }

    data class TourStep(
        val badge: String,
        val title: String,
        val subtitle: String,
        val bullets: List<Pair<String, String>>,
        val accentBg: Color,
        val accentFg: Color,
        val icon: androidx.compose.ui.graphics.vector.ImageVector
    )

    val steps = listOf(
        TourStep(
            badge = "STEP 1 OF 4 · YOUR NUMBERS",
            title = "Your income has two clear jobs",
            subtitle = "Grove always highlights what is truly safe to spend so moving Rent or Savings into $vaultsLabel never looks like lost money.",
            bullets = listOf(
                "Fixed Reserves → $vaultsLabel" to "Protected on payday inside Rent & Savings vaults so you never accidentally spend them.",
                "Safe to Spend This Month" to "Your Home hero number. Only real expenses lower it—moving between wallets or $vaultsLabel never shrinks your total balance!"
            ),
            accentBg = scheme.primaryContainer,
            accentFg = scheme.onPrimaryContainer,
            icon = Icons.Rounded.AccountBalanceWallet
        ),
        TourStep(
            badge = "STEP 2 OF 4 · WALLETS",
            title = "How your wallets work together",
            subtitle = "Every $curCode sits in one wallet or vault. Your Total Money is simply all of them added together.",
            bullets = listOf(
                "Bank (Bills & Income)" to "Holds your income and pays recurring monthly bills or flexible pots from Budget.",
                "$weeklyCardName (Weekly Card)" to "Use 'Top Up $weeklyCardName' once a week for groceries, dining, coffee & daily spending.",
                "Cash (Markets & Pocket)" to "Log a Transfer ($weeklyCardName → Cash) when withdrawing cash for fresh produce or local shops."
            ),
            accentBg = scheme.secondaryContainer,
            accentFg = scheme.onSecondaryContainer,
            icon = Icons.Rounded.CreditCard
        ),
        TourStep(
            badge = "STEP 3 OF 4 · SAFE CONTROLS",
            title = "Every button asks before moving money",
            subtitle = "You can explore freely—nothing drains a wallet without a confirmation sheet first.",
            bullets = listOf(
                "Green + Button (Bottom Right)" to "Logs any Expense, Income, or Transfer in seconds, with overdraft protection.",
                "Tap Any Wallet on Home" to "Instantly sync Bank, $weeklyCardName, or Cash to your real balance anytime.",
                "Budget Tab" to "Track category caps and tap 'Pay' on monthly bills—with confirmation before logging."
            ),
            accentBg = scheme.primaryContainer,
            accentFg = scheme.onPrimaryContainer,
            icon = Icons.Rounded.VerifiedUser
        ),
        TourStep(
            badge = "STEP 4 OF 4 · KITCHEN HUB",
            title = "Shop, adjust real prices & cook",
            subtitle = "Your 4-week grocery list, recipes, and meal schedule live in the Kitchen tab—or generate a custom plan anytime via AI Setup Wizard.",
            bullets = listOf(
                "Price changed at the store?" to "Tap any grocery item row to edit its price, OR adjust the final receipt total inside 'Confirm Grocery Run' when tapping Log Checked.",
                "Pick $weeklyCardName or Cash at checkout" to "Confirm Grocery Run lets you choose which wallet paid before logging.",
                "Recipes & Week Plan" to "Open any recipe for steps, time, calories, protein & cost, and push ingredients straight to Week 1–4."
            ),
            accentBg = scheme.tertiaryContainer,
            accentFg = scheme.onTertiaryContainer,
            icon = Icons.Rounded.Restaurant
        )
    )

    val current = steps[step]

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Banner for current step
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = current.accentBg,
                contentColor = current.accentFg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(current.badge, style = MaterialTheme.typography.labelMedium, color = current.accentFg.copy(0.78f))
                        ExpressiveShapeBadge(
                            polygon = MaterialShapes.Cookie9Sided,
                            containerColor = scheme.surfaceContainerLowest.copy(0.72f),
                            size = 46.dp
                        ) {
                            Icon(current.icon, contentDescription = null, tint = current.accentFg, modifier = Modifier.size(22.dp))
                        }
                    }
                    Text(current.title, style = MaterialTheme.typography.headlineMedium)
                    Text(current.subtitle, style = MaterialTheme.typography.bodyMedium, color = current.accentFg.copy(0.84f))
                }
            }

            // Bullet Cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                current.bullets.forEach { (heading, desc) ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(heading, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                            Text(desc, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Progress Dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.indices.forEach { i ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (i == step) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (i == step) scheme.primary else scheme.outlineVariant)
                    )
                }
            }

            // Navigation Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    FilledTonalButton(
                        onClick = { step-- },
                        shape = CircleShape,
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text("Back", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text("Skip")
                    }
                }
                ExpressivePrimaryButton(
                    text = if (step < steps.lastIndex) "Next" else "Got It, Let's Go",
                    icon = if (step < steps.lastIndex) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
                    onClick = {
                        if (step < steps.lastIndex) step++ else onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
