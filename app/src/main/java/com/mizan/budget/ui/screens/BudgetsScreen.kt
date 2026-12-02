package com.mizan.budget.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.data.BudgetCycle
import com.mizan.budget.data.local.*
import com.mizan.budget.ui.AccountWithBalance
import com.mizan.budget.ui.MizanUiState
import com.mizan.budget.ui.components.*
import com.mizan.budget.ui.theme.MizanAccentSwatches
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencySymbol
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.max

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    state: MizanUiState,
    onOpenDrawer: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onOpenCsvHub: () -> Unit,
    onOpenConfigDialog: () -> Unit,
    onOpenInsights: () -> Unit,
    onPaydaySplitClick: () -> Unit,
    onUpdateCategoryBudget: (CategoryEntity, Double) -> Unit,
    onAddCategory: (name: String, budget: Double, pocketGroup: String, colorHex: Long) -> Unit,
    onRequestPayPlanned: (PlannedPaymentEntity) -> Unit,
    onAddPlanned: (title: String, amount: Double, categoryId: Long?, accountId: Long, day: Int, type: String) -> Unit,
    onDeletePlanned: (PlannedPaymentEntity) -> Unit,
    onLogFlexibleSpend: suspend (category: CategoryEntity, amount: Double, accountId: Long, note: String) -> Boolean = { _, _, _, _ -> false },
    onToggleCategoryFlexible: (CategoryEntity, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scope = rememberCoroutineScope()

    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    // Pay-as-you-go logging (Pets pot): category + prefilled amount (null = empty)
    var loggingFlexible by remember { mutableStateOf<Pair<CategoryEntity, Double?>?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showAddPlanned by remember { mutableStateOf(false) }
    var inspectingBill by remember { mutableStateOf<PlannedPaymentEntity?>(null) }
    var confirmingDeleteBill by remember { mutableStateOf<PlannedPaymentEntity?>(null) }

    // Default to 'This Week' split view per user preference, synced to active cycle week
    var showWeeklyCategories by rememberSaveable { mutableStateOf(true) }
    var billsExpanded by rememberSaveable { mutableStateOf(false) }
    var spacesSummaryExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedBudgetWeek by rememberSaveable(state.currentCycle.key) {
        mutableIntStateOf(state.activeCycleWeekNumber.coerceIn(1, 4))
    }

    val rentSpaceFunded = state.spaces.filter { it.account.name.contains("Rent", true) }.sumOf { it.balance } >= state.config.rentAmount - 0.01 && state.config.rentAmount > 0.0
    val savingsSpaceFunded = state.spaces.filter { it.account.name.contains("Saving", true) }.sumOf { it.balance } >= state.config.savingsGoal - 0.01 && state.config.savingsGoal > 0.0

    fun isBillSettled(bill: PlannedPaymentEntity): Boolean {
        if (bill.lastPaidMonth == state.currentCycle.key) return true
        if (bill.type == TxType.TRANSFER && bill.title.contains("Rent", true) && rentSpaceFunded) return true
        if (bill.type == TxType.TRANSFER && bill.title.contains("Saving", true) && savingsSpaceFunded) return true
        return false
    }

    val pocket1Goal = state.config.rentAmount + state.config.savingsGoal
    val pocket1Funded = max(0.0, pocket1Goal - state.unfundedSpacesReserve)
    val pocket1Progress = if (pocket1Goal > 0.0) (pocket1Funded / pocket1Goal).toFloat().coerceIn(0f, 1f) else 1f

    val pocket2Progress = if (state.pocket2Budget > 0.0) (state.pocket2Spent / state.pocket2Budget).toFloat().coerceIn(0f, 1f) else 0f
    val pocket3Progress = if (state.pocket3Budget > 0.0) (state.pocket3Spent / state.pocket3Budget).toFloat().coerceIn(0f, 1f) else 0f
    val unpaidBillsCount = remember(state.plannedPayments, state.currentCycle.key) {
        state.plannedPayments.count { it.type == TxType.EXPENSE && it.lastPaidMonth != state.currentCycle.key }
    }

    val budgetedCategories = remember(state.categorySpending) {
        state.categorySpending
            .filter { it.category.pocketGroup != PocketGroup.POCKET_1 && (it.category.monthlyBudget > 0.0 || it.spent > 0.0) }
            .sortedBy { it.category.sortOrder }
    }

    Column(modifier = modifier.fillMaxSize()) {
        ExpressiveScreenHeader(
            title = "Budget",
            onMenuClick = onOpenDrawer,
            trailingContent = {
                ExpressiveHeaderPill(
                    label = "Insights",
                    icon = Icons.Rounded.DonutLarge,
                    onClick = onOpenInsights
                )
                ExpressiveCircleIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Plan & Cycle Settings",
                    onClick = onOpenConfigDialog
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 120.dp + navBarBottom
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Unified Weekly/Monthly Category Budgets
            item(key = "budget_categories") {
                val weeklyRows = state.weeklyCategoriesByWeek[selectedBudgetWeek].orEmpty()
                val monthlyReserveCategories = remember(budgetedCategories) {
                    budgetedCategories.filter { it.category.pocketGroup != PocketGroup.POCKET_3 && !DefaultSeedData.isFlexiblePot(it.category) }
                }
                val flexiblePots = remember(budgetedCategories) {
                    budgetedCategories.filter { DefaultSeedData.isFlexiblePot(it.category) }
                }
                val selectedWeekObj = state.cycleWeeks.firstOrNull { it.weekNumber == selectedBudgetWeek }
                val wkTotalSpent = weeklyRows.sumOf { it.spentThisWeek }
                val wkTotalCap = weeklyRows.sumOf { it.effectiveWeeklyCap }
                val wkRemaining = max(0.0, wkTotalCap - wkTotalSpent)
                val wkRatio = if (wkTotalCap > 0.0) (wkTotalSpent / wkTotalCap).toFloat() else if (wkTotalSpent > 0.0) 1.2f else 0f

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Unified bar: [This Week | Full Month] + circular [+] add category button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpressiveConnectedButtonGroup(
                            items = listOf(true, false),
                            selected = showWeeklyCategories,
                            onSelect = { showWeeklyCategories = it },
                            labelOf = { if (it) "This Week" else "Full Month" },
                            height = 48.dp,
                            checkedContainerColor = scheme.primaryContainer,
                            checkedContentColor = scheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAddCategory = true
                            },
                            shape = CircleShape,
                            color = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurface,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add category",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    if (showWeeklyCategories) {
                        // Integrated Weekly Summary Card (Wk 1-4 pills inside card)
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = scheme.onSecondaryContainer.copy(alpha = 0.08f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        (1..4).forEach { wk ->
                                            val isSelected = selectedBudgetWeek == wk
                                            val isActive = wk == state.activeCycleWeekNumber && state.isCurrentActiveCycle
                                            val label = if (isActive) "Wk $wk •" else "Wk $wk"
                                            Surface(
                                                onClick = {
                                                    if (!isSelected) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedBudgetWeek = wk
                                                    }
                                                },
                                                shape = CircleShape,
                                                color = if (isSelected) scheme.surfaceContainerLowest else Color.Transparent,
                                                contentColor = if (isSelected) scheme.onSurface else scheme.onSecondaryContainer.copy(alpha = 0.78f),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 38.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            fontFeatureSettings = TabularFeatureSettings
                                                        ),
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        text = "${formatCurrency(wkRemaining)} left",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${formatEgpNumber(wkTotalSpent)} / ${formatEgpNumber(wkTotalCap)}",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = scheme.onSecondaryContainer,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        if (selectedWeekObj != null) {
                                            Text(
                                                text = selectedWeekObj.formatShortRange(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                color = scheme.onSecondaryContainer.copy(alpha = 0.76f),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                ExpressiveWavyLinearMeter(
                                    progress = wkRatio,
                                    color = when {
                                        wkRatio > 1.0f -> ext.expense
                                        wkRatio >= 0.85f -> ext.warning
                                        else -> scheme.secondary
                                    },
                                    trackColor = scheme.onSecondaryContainer.copy(alpha = 0.14f),
                                    height = 8.dp,
                                    wavelength = 22.dp
                                )
                            }
                        }

                        // Weekly Categories (compact, clean rollover chips, zero truncation)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            weeklyRows.forEachIndexed { idx, wcs ->
                                val isOver = wcs.overPaceBy > 0.01
                                val ratio = when {
                                    isOver -> 1f
                                    wcs.effectiveWeeklyCap > 0.0 -> (wcs.spentThisWeek / wcs.effectiveWeeklyCap).toFloat()
                                    else -> 0f
                                }
                                val meterColor = when {
                                    isOver -> ext.expense
                                    ratio >= 0.85f -> ext.warning
                                    else -> scheme.primary
                                }

                                ExpressiveSegmentedRow(
                                    index = idx,
                                    count = weeklyRows.size,
                                    onClick = { editingCategory = wcs.category },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = scheme.surfaceContainerHigh,
                                                contentColor = scheme.onSurface,
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = mizanIconForKey(wcs.category.iconKey),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = wcs.category.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    itemVerticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Base ${formatEgpNumber(wcs.baseWeeklyCap)}/wk",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = TabularFeatureSettings
                                                        ),
                                                        color = scheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                    if (isOver) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = ext.expenseContainer,
                                                            contentColor = ext.onExpenseContainer
                                                        ) {
                                                            Text(
                                                                text = "Over by ${formatEgpNumber(wcs.overPaceBy)}",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontFeatureSettings = TabularFeatureSettings
                                                                ),
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    } else if (kotlin.math.abs(wcs.rolloverFromPriorWeeks) >= 1.0) {
                                                        val positive = wcs.rolloverFromPriorWeeks > 0.0
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (positive) ext.incomeContainer else ext.warningContainer,
                                                            contentColor = if (positive) ext.onIncomeContainer else ext.onWarningContainer
                                                        ) {
                                                            Text(
                                                                text = if (positive) {
                                                                    "+${formatEgpNumber(wcs.rolloverFromPriorWeeks)} rolled"
                                                                } else {
                                                                    "-${formatEgpNumber(-wcs.rolloverFromPriorWeeks)} trimmed"
                                                                },
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontFeatureSettings = TabularFeatureSettings
                                                                ),
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "${formatEgpNumber(wcs.spentThisWeek)} / ${formatEgpNumber(wcs.effectiveWeeklyCap)}",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFeatureSettings = TabularFeatureSettings
                                                    ),
                                                    color = if (isOver) ext.expense else scheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Text(
                                                    text = "${formatEgpNumber(wcs.remainingThisWeek)} left",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFeatureSettings = TabularFeatureSettings
                                                    ),
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        ExpressiveWavyLinearMeter(
                                            progress = ratio,
                                            color = meterColor,
                                            trackColor = scheme.surfaceContainerHighest,
                                            height = 8.dp,
                                            wavelength = 22.dp
                                        )
                                    }
                                }
                            }
                        }

                        // Flexible pay-as-you-go pots (Pets): any amount, any week, front-loading allowed
                        flexiblePots.forEach { pot ->
                            FlexiblePotCard(
                                spending = pot,
                                weekSpent = state.categoryWeekSpent[pot.category.id].orEmpty(),
                                activeWeek = if (state.isCurrentActiveCycle) state.activeCycleWeekNumber else 0,
                                onQuickLog = { preset ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    loggingFlexible = pot.category to preset
                                },
                                onEditCap = { editingCategory = pot.category }
                            )
                        }

                        // Monthly Bank Reserve Categories underneath (Bills, Household, Personal stay Monthly!)
                        if (monthlyReserveCategories.isNotEmpty()) {
                            Text(
                                text = "MONTHLY BILLS & RESERVE CAPS",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                monthlyReserveCategories.forEachIndexed { idx, cs ->
                                    val ratio = if (cs.category.monthlyBudget > 0.0) (cs.spent / cs.category.monthlyBudget).toFloat() else 0f
                                    val isOver = cs.category.monthlyBudget > 0.0 && cs.spent > cs.category.monthlyBudget
                                    val meterColor = when {
                                        isOver -> ext.expense
                                        ratio >= 0.85f -> ext.warning
                                        else -> scheme.secondary
                                    }
                                    ExpressiveSegmentedRow(
                                        index = idx,
                                        count = monthlyReserveCategories.size,
                                        onClick = { editingCategory = cs.category }
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = scheme.surfaceContainerHigh,
                                                    contentColor = scheme.onSurface,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = mizanIconForKey(cs.category.iconKey),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = cs.category.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${formatEgpNumber(cs.spent)} / ${formatEgpNumber(cs.category.monthlyBudget)}",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFeatureSettings = TabularFeatureSettings
                                                    ),
                                                    color = if (isOver) ext.expense else scheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            ExpressiveWavyLinearMeter(
                                                progress = ratio,
                                                color = meterColor,
                                                trackColor = scheme.surfaceContainerHighest,
                                                height = 8.dp,
                                                wavelength = 22.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Full Month Mode (all spending categories)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            budgetedCategories.forEachIndexed { idx, cs ->
                                val ratio = if (cs.category.monthlyBudget > 0.0) {
                                    (cs.spent / cs.category.monthlyBudget).toFloat()
                                } else 0f
                                val isOver = cs.category.monthlyBudget > 0.0 && cs.spent > cs.category.monthlyBudget
                                val meterColor = when {
                                    isOver -> ext.expense
                                    ratio >= 0.85f -> ext.warning
                                    else -> scheme.primary
                                }

                                ExpressiveSegmentedRow(
                                    index = idx,
                                    count = budgetedCategories.size,
                                    onClick = { editingCategory = cs.category }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = scheme.surfaceContainerHigh,
                                                contentColor = scheme.onSurface,
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = mizanIconForKey(cs.category.iconKey),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = cs.category.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${formatEgpNumber(cs.spent)} / ${formatEgpNumber(cs.category.monthlyBudget)}",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                color = if (isOver) ext.expense else scheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        ExpressiveWavyLinearMeter(
                                            progress = ratio,
                                            color = meterColor,
                                            trackColor = scheme.surfaceContainerHighest,
                                            height = 8.dp,
                                            wavelength = 22.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1. 3-Pocket Expressive Bento Cluster
            item(key = "budget_pockets") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Pocket 1 — collapses to a slim "done" strip once Rent & Savings are fully funded (tap to peek breakdown)
                    if (state.unfundedSpacesReserve <= 0.5 && pocket1Goal > 0.0 && !spacesSummaryExpanded) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                spacesSummaryExpanded = true
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = ext.incomeContainer,
                            contentColor = ext.onIncomeContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Rent & Savings funded",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatCurrency(pocket1Goal),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularFeatureSettings),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(Icons.Rounded.ExpandMore, contentDescription = "Expand Rent & Savings", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else Surface(
                        onClick = {
                            if (state.unfundedSpacesReserve <= 0.5 && pocket1Goal > 0.0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                spacesSummaryExpanded = false
                            }
                        },
                        shape = RoundedCornerShape(28.dp),
                        color = ext.rentVaultContainer,
                        contentColor = ext.onRentVaultContainer,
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
                                Text(
                                    text = "1 · RENT & SAVINGS SPACES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.onRentVaultContainer.copy(alpha = 0.78f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (state.unfundedSpacesReserve <= 0.5) ext.incomeContainer else scheme.surfaceContainerLowest.copy(0.72f),
                                    contentColor = if (state.unfundedSpacesReserve <= 0.5) ext.onIncomeContainer else scheme.onSurface
                                ) {
                                    Text(
                                        text = if (state.unfundedSpacesReserve <= 0.5) "Funded ✓" else "Unfunded",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text(
                                        text = formatCurrency(pocket1Goal),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        )
                                    )
                                    Text(
                                        text = "Rent ${formatEgpNumber(state.config.rentAmount)} + Savings ${formatEgpNumber(state.config.savingsGoal)}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = ext.onRentVaultContainer.copy(alpha = 0.8f)
                                    )
                                }
                                if (state.unfundedSpacesReserve > 0.5) {
                                    Surface(
                                        onClick = onPaydaySplitClick,
                                        shape = CircleShape,
                                        color = scheme.surfaceContainerLowest.copy(alpha = 0.82f),
                                        contentColor = scheme.onSurface,
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("Run Split", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }

                            ExpressiveWavyLinearMeter(
                                progress = pocket1Progress,
                                color = ext.rentVault,
                                trackColor = ext.onRentVaultContainer.copy(alpha = 0.14f),
                                height = 9.dp,
                                wavelength = 24.dp
                            )
                        }
                    }

                    // Pocket 2 & Pocket 3 Side-by-Side Bento Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = scheme.surfaceContainerLowest,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "2 · MONTHLY BILLS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatCurrency(state.pocket2Budget),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (unpaidBillsCount > 0) "$unpaidBillsCount bills left" else "All bills settled ✓",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                ExpressiveWavyLinearMeter(
                                    progress = pocket2Progress,
                                    color = scheme.secondary,
                                    trackColor = scheme.surfaceContainerHighest,
                                    height = 8.dp,
                                    wavelength = 20.dp
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "3 · WEEKLY ${state.config.weeklyCardName.ifBlank { "CARD" }.uppercase(Locale.US)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                                    maxLines = 1
                                )
                                Text(
                                    text = "${formatEgpNumber(state.pocket3Budget / 4.0)} / wk",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Days: ${state.config.weeklyTransferDays}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ExpressiveWavyLinearMeter(
                                    progress = pocket3Progress,
                                    color = scheme.primary,
                                    trackColor = scheme.onPrimaryContainer.copy(alpha = 0.14f),
                                    height = 8.dp,
                                    wavelength = 20.dp
                                )
                            }
                        }
                    }
                }
            }

            // 3. Planned / Recurring Bills — folded at the bottom (rarely needed)
            item(key = "budget_planned") {
                val unpaidBills = state.plannedPayments.filter { !isBillSettled(it) }
                val nextBill = unpaidBills.firstOrNull()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            billsExpanded = !billsExpanded
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surfaceContainerLow,
                        contentColor = scheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Planned Bills", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = when {
                                        state.plannedPayments.isEmpty() -> "No recurring bills yet"
                                        nextBill == null -> "All ${state.plannedPayments.size} settled this month ✓"
                                        else -> "${unpaidBills.size} to pay · next D${nextBill.dayOfMonth} ${nextBill.title}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (billsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (billsExpanded) "Hide bills" else "Show bills"
                            )
                        }
                    }

                    if (!billsExpanded) {
                        // folded
                    } else if (state.plannedPayments.isEmpty()) {
                        ExpressiveEmptyState(
                            title = "No recurring bills",
                            subtitle = "Add your rent, utilities, or subscriptions to pay them in one tap.",
                            icon = Icons.Rounded.CalendarMonth,
                            actionLabel = "Add Bill",
                            onAction = { showAddPlanned = true }
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            state.plannedPayments.forEachIndexed { idx, bill ->
                                val isPaid = isBillSettled(bill)
                                val stampBg = when {
                                    isPaid -> ext.incomeContainer
                                    bill.type == TxType.INCOME -> scheme.primaryContainer
                                    else -> ext.warningContainer
                                }
                                val stampFg = when {
                                    isPaid -> ext.onIncomeContainer
                                    bill.type == TxType.INCOME -> scheme.onPrimaryContainer
                                    else -> ext.onWarningContainer
                                }

                                ExpressiveSegmentedRow(
                                    index = idx,
                                    count = state.plannedPayments.size,
                                    onClick = { inspectingBill = bill }
                                ) {
                                    ExpressiveShapeBadge(
                                        polygon = MaterialShapes.Slanted,
                                        containerColor = stampBg,
                                        size = 44.dp
                                    ) {
                                        Text(
                                            text = "D${bill.dayOfMonth}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = stampFg
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bill.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatCurrency(bill.amount)} · ${bill.type.lowercase().replaceFirstChar { it.uppercase() }}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (isPaid) {
                                        Surface(
                                            shape = CircleShape,
                                            color = ext.incomeContainer,
                                            contentColor = ext.onIncomeContainer
                                        ) {
                                            Text(
                                                text = if (bill.type == TxType.TRANSFER) "✓ Funded" else "✓ Paid",
                                                style = MaterialTheme.typography.labelLarge,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRequestPayPlanned(bill)
                                            },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 84.dp, minHeight = 42.dp)
                                        ) {
                                            Text(
                                                text = when (bill.type) {
                                                    TxType.INCOME -> "Receive"
                                                    TxType.TRANSFER -> "Move"
                                                    else -> "Pay"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (billsExpanded && state.plannedPayments.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = { showAddPlanned = true },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Bill")
                        }
                    }
                }
            }

            // 4. Budget Utility Footer Row
            item(key = "budget_footer") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onOpenConfigDialog,
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = scheme.primary)
                            Text("Plan & Cycle", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Starts Day ${state.config.monthStartDay}",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenCsvHub,
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = scheme.secondary)
                            Text("CSV Data Hub", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Import / Export",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit Category Budget Dialog with ±250 nudge chips
    editingCategory?.let { cat ->
        EditCategoryBudgetDialog(
            category = cat,
            onDismiss = { editingCategory = null },
            onSave = { newCap, newFlex ->
                val capChanged = newCap != cat.monthlyBudget
                val flexChanged = newFlex != cat.isFlexiblePot
                when {
                    capChanged -> onUpdateCategoryBudget(cat.copy(isFlexiblePot = newFlex), newCap)
                    flexChanged -> onToggleCategoryFlexible(cat, newFlex)
                    else -> onUpdateCategoryBudget(cat, newCap)
                }
                editingCategory = null
            }
        )
    }

    if (showAddCategory) {
        AddCategoryDialog(
            onDismiss = { showAddCategory = false },
            onAdd = { name, cap, pocket, hex ->
                onAddCategory(name, cap, pocket, hex)
                showAddCategory = false
            }
        )
    }

    if (showAddPlanned) {
        AddPlannedBillDialog(
            accounts = state.accounts,
            categories = state.categories,
            onDismiss = { showAddPlanned = false },
            onAdd = { title, amt, catId, accId, day, type ->
                onAddPlanned(title, amt, catId, accId, day, type)
                showAddPlanned = false
            }
        )
    }

    inspectingBill?.let { bill ->
        val isPaid = isBillSettled(bill)
        AlertDialog(
            onDismissRequest = { inspectingBill = null },
            shape = RoundedCornerShape(32.dp),
            containerColor = scheme.surfaceContainerLow,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(bill.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            inspectingBill = null
                            confirmingDeleteBill = bill
                        }
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove recurring bill", tint = scheme.error)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${formatCurrency(bill.amount)} · Day ${bill.dayOfMonth} · ${bill.type.lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = TabularFeatureSettings)
                    )
                    Text(
                        if (isPaid) "Already settled for ${state.currentCycle.formatLabel()}." else "Due in ${state.currentCycle.formatLabel()}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                if (!isPaid) {
                    Button(
                        onClick = {
                            inspectingBill = null
                            onRequestPayPlanned(bill)
                        },
                        shape = CircleShape
                    ) {
                        Text(
                            when (bill.type) {
                                TxType.INCOME -> "Receive"
                                TxType.TRANSFER -> "Move to Space"
                                else -> "Pay Bill"
                            }
                        )
                    }
                } else {
                    Button(onClick = { inspectingBill = null }, shape = CircleShape) { Text("Done") }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectingBill = null }) { Text("Close") }
            }
        )
    }

    loggingFlexible?.let { (cat, preset) ->
        val cs = state.categorySpending.firstOrNull { it.category.id == cat.id }
        LogFlexibleSpendDialog(
            category = cat,
            initialAmount = preset,
            remaining = (cat.monthlyBudget - (cs?.spent ?: 0.0)),
            accounts = state.mainAccounts,
            weeklyCardName = state.config.weeklyCardName,
            onDismiss = { loggingFlexible = null },
            onConfirm = { amount, accountId, note ->
                scope.launch {
                    if (onLogFlexibleSpend(cat, amount, accountId, note)) loggingFlexible = null
                }
            }
        )
    }

    confirmingDeleteBill?.let { bill ->
        AlertDialog(
            onDismissRequest = { confirmingDeleteBill = null },
            shape = RoundedCornerShape(32.dp),
            containerColor = scheme.surfaceContainerLow,
            title = { Text("Remove recurring bill?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Remove \"${bill.title}\" from your monthly checklist? Past logged transactions will not be deleted.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlanned(bill)
                        confirmingDeleteBill = null
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeleteBill = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Flexible pay-as-you-go pot (Pets): one monthly amount, spend any amount in any week.
 */
@Composable
private fun FlexiblePotCard(
    spending: com.mizan.budget.ui.CategorySpending,
    weekSpent: Map<Int, Double>,
    activeWeek: Int,
    onQuickLog: (Double?) -> Unit,
    onEditCap: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    val cap = spending.category.monthlyBudget
    val spent = spending.spent
    val remaining = cap - spent
    val isOver = remaining < -0.01
    val ratio = if (cap > 0.0) (spent / cap).toFloat() else if (spent > 0.0) 1.2f else 0f

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.tertiaryContainer,
        contentColor = scheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header row: Icon + Category Name + tappable cap pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceContainerLowest.copy(alpha = 0.8f),
                    contentColor = scheme.onSurface,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(mizanIconForKey(spending.category.iconKey), contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = spending.category.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = onEditCap,
                    shape = CircleShape,
                    color = scheme.surfaceContainerLowest.copy(alpha = 0.8f),
                    contentColor = scheme.onSurface
                ) {
                    Text(
                        text = "${formatEgpNumber(cap)}/mo",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularFeatureSettings),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 2. Metric row + wavy progress bar
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = if (isOver) "Over by ${formatCurrency(-remaining)}" else "${formatCurrency(remaining)} left",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = TabularFeatureSettings),
                        color = if (isOver) ext.expense else scheme.onTertiaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${formatEgpNumber(spent)} / ${formatEgpNumber(cap)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularFeatureSettings),
                        color = scheme.onTertiaryContainer.copy(alpha = 0.82f),
                        maxLines = 1,
                        softWrap = false
                    )
                }
                ExpressiveWavyLinearMeter(
                    progress = ratio,
                    color = if (isOver) ext.expense else scheme.tertiary,
                    trackColor = scheme.onTertiaryContainer.copy(alpha = 0.14f),
                    height = 8.dp,
                    wavelength = 22.dp
                )
            }

            // 3. Compact 4-column Wk 1..4 spend strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..4).forEach { wk ->
                    val amt = weekSpent[wk] ?: 0.0
                    val isActive = wk == activeWeek
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) scheme.tertiary else scheme.surfaceContainerLowest.copy(alpha = 0.7f),
                        contentColor = if (isActive) scheme.onTertiary else scheme.onSurface,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("Wk $wk", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (amt > 0.0) formatEgpNumber(amt) else "—",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularFeatureSettings),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 4. Quick-log action row: 100 | 200 | + Other
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(100.0, 200.0).forEach { preset ->
                    FilledTonalButton(
                        onClick = { onQuickLog(preset) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                    ) {
                        Text("${preset.toInt()}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Button(
                    onClick = { onQuickLog(null) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1.4f).heightIn(min = 42.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Other", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogFlexibleSpendDialog(
    category: CategoryEntity,
    initialAmount: Double?,
    remaining: Double,
    accounts: List<AccountWithBalance>,
    weeklyCardName: String = "Telda",
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, accountId: Long, note: String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    var amountText by remember(category.id, initialAmount) { mutableStateOf(initialAmount?.toLong()?.toString() ?: "") }
    var note by remember { mutableStateOf("") }
    var accountId by remember(accounts, weeklyCardName) {
        mutableStateOf(
            accounts.firstOrNull { it.account.name.equals(weeklyCardName, true) }?.account?.id
                ?: accounts.firstOrNull()?.account?.id ?: 1L
        )
    }
    val amount = amountText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    val after = remaining - amount

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        title = { Text("Log ${category.name} spend", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MizanTonalTextField(
                    value = amountText,
                    onValueChange = { s ->
                        val cleaned = s.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) amountText = cleaned
                    },
                    label = "Amount (${activeCurrencySymbol()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(50.0, 100.0, 200.0).forEach { delta ->
                        Surface(
                            onClick = { amountText = (amount + delta).toLong().toString() },
                            shape = CircleShape,
                            color = scheme.surfaceContainerHigh,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("+${delta.toInt()}", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                MizanTonalTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "What for? (optional)",
                    placeholder = "e.g. chicken & rice for cat food, litter"
                )
                Text("PAID FROM", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { acc ->
                        SelectablePillChip(
                            label = "${acc.account.name} · ${formatEgpNumber(acc.balance)}",
                            selected = acc.account.id == accountId,
                            onClick = { accountId = acc.account.id }
                        )
                    }
                }
                Text(
                    text = if (after < -0.01) {
                        "This puts ${category.name} over this month's pot by ${formatCurrency(-after)}."
                    } else {
                        "After this: ${formatCurrency(after)} left in ${category.name} this month."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularFeatureSettings),
                    color = if (after < -0.01) ext.expense else scheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount, accountId, note) },
                enabled = amount > 0.0,
                shape = CircleShape
            ) {
                Text(if (amount > 0.0) "Log ${formatCurrency(amount)}" else "Log")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditCategoryBudgetDialog(
    category: CategoryEntity,
    onDismiss: () -> Unit,
    onSave: (Double, Boolean) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var budgetText by remember(category) { mutableStateOf(category.monthlyBudget.toLong().toString()) }
    var isFlexiblePot by remember(category) { mutableStateOf(DefaultSeedData.isFlexiblePot(category)) }
    val currentVal = budgetText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        title = { Text(category.name, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MizanTonalTextField(
                    value = budgetText,
                    onValueChange = { s ->
                        val cleaned = s.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) budgetText = cleaned
                    },
                    label = "Monthly Cap (${activeCurrencySymbol()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                if (category.pocketGroup == PocketGroup.POCKET_3 && !isFlexiblePot) {
                    Text(
                        text = "Weekly split: ≈ ${formatCurrency(currentVal / 4.0)} / week",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularFeatureSettings),
                        color = scheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-250.0, 250.0, 500.0).forEach { delta ->
                        Surface(
                            onClick = {
                                val next = max(0.0, currentVal + delta)
                                budgetText = next.toLong().toString()
                            },
                            shape = CircleShape,
                            color = scheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (delta > 0) "+${delta.toInt()}" else "${delta.toInt()}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    )
                                )
                            }
                        }
                    }
                }
                if (category.pocketGroup != PocketGroup.POCKET_1) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Pay-as-you-go flexible pot",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Spend any amount, any week — no weekly cap",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isFlexiblePot,
                                onCheckedChange = { isFlexiblePot = it }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(currentVal, isFlexiblePot) }, shape = CircleShape) {
                Text("Save Cap")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, budget: Double, pocketGroup: String, colorHex: Long) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("500") }
    var pocket by remember { mutableStateOf(PocketGroup.POCKET_3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        title = { Text("New Category", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MizanTonalTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Category Name",
                    placeholder = "e.g. Gym, Books"
                )
                MizanTonalTextField(
                    value = budgetText,
                    onValueChange = { s -> budgetText = s.filter { it.isDigit() || it == '.' } },
                    label = "Monthly Cap (${activeCurrencySymbol()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                val parsedNewCap = budgetText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                if (pocket == PocketGroup.POCKET_3) {
                    Text(
                        text = "Weekly split: ≈ ${formatCurrency(parsedNewCap / 4.0)} / week",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TabularFeatureSettings),
                        color = scheme.primary
                    )
                }
                ExpressiveConnectedButtonGroup(
                    items = listOf(PocketGroup.POCKET_2, PocketGroup.POCKET_3),
                    selected = pocket,
                    onSelect = { pocket = it },
                    labelOf = { if (it == PocketGroup.POCKET_2) "Bank Bills" else "Weekly Card" },
                    height = 44.dp
                )
            }
        },
        confirmButton = {
            val cap = budgetText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            Button(
                onClick = { onAdd(name.trim(), cap, pocket, MizanAccentSwatches.random()) },
                enabled = name.trim().isNotEmpty(),
                shape = CircleShape
            ) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddPlannedBillDialog(
    accounts: List<AccountWithBalance>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onAdd: (title: String, amount: Double, categoryId: Long?, accountId: Long, day: Int, type: String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("1") }
    var type by remember { mutableStateOf(TxType.EXPENSE) }
    var accountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.account?.id ?: 1L) }
    var categoryId by remember(categories) { mutableStateOf(categories.firstOrNull { it.name.contains("Bill", true) }?.id ?: categories.firstOrNull()?.id) }

    val parsedAmount = amountText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
    val parsedDay = dayText.toIntOrNull()?.coerceIn(1, 31) ?: 1

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        title = { Text("Add Recurring Bill", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExpressiveConnectedButtonGroup(
                    items = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
                    selected = type,
                    onSelect = { type = it },
                    labelOf = {
                        when (it) {
                            TxType.INCOME -> "Income"
                            TxType.TRANSFER -> "Transfer"
                            else -> "Bill"
                        }
                    },
                    height = 42.dp
                )
                MizanTonalTextField(value = title, onValueChange = { title = it }, label = "Bill Title", placeholder = "e.g. Electricity Top-up")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MizanTonalTextField(
                        value = amountText,
                        onValueChange = { s -> amountText = s.filter { it.isDigit() || it == '.' } },
                        label = "Amount (${activeCurrencySymbol()})",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.4f)
                    )
                    MizanTonalTextField(
                        value = dayText,
                        onValueChange = { s -> dayText = s.filter { it.isDigit() }.take(2) },
                        label = "Day (1–31)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("ACCOUNT", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    accounts.forEach { acc ->
                        SelectablePillChip(
                            label = acc.account.name,
                            selected = acc.account.id == accountId,
                            onClick = { accountId = acc.account.id }
                        )
                    }
                }
                if (type == TxType.EXPENSE) {
                    Text("CATEGORY", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.take(8).forEach { cat ->
                            SelectablePillChip(
                                label = cat.name,
                                selected = cat.id == categoryId,
                                onClick = { categoryId = cat.id }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(title.trim(), parsedAmount, if (type == TxType.EXPENSE) categoryId else null, accountId, parsedDay, type) },
                enabled = title.trim().isNotEmpty() && parsedAmount > 0.0,
                shape = CircleShape
            ) {
                Text("Add Bill")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Plan & Cycle Settings Dialog with live cycle preview pill & Android 12+ Dynamic Color switch.
 */
@Composable
fun EditConfigDialog(
    config: BudgetConfigEntity,
    dynamicColorEnabled: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: (income: Double, rent: Double, savings: Double, monthStartDay: Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var incomeText by remember(config) { mutableStateOf(config.monthlyIncome.toLong().toString()) }
    var rentText by remember(config) { mutableStateOf(config.rentAmount.toLong().toString()) }
    var savingsText by remember(config) { mutableStateOf(config.savingsGoal.toLong().toString()) }
    var startDayText by remember(config) { mutableStateOf(config.monthStartDay.toString()) }

    val parsedStart = (startDayText.toIntOrNull() ?: config.monthStartDay).coerceIn(1, 28)
    val previewCycle = remember(parsedStart) { BudgetCycle.forDate(LocalDate.now(), parsedStart).formatLabel() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        title = { Text("Plan & Cycle Settings", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MizanTonalTextField(
                    value = incomeText,
                    onValueChange = { s -> incomeText = s.filter { it.isDigit() || it == '.' } },
                    label = "Monthly Income (${activeCurrencySymbol()})",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MizanTonalTextField(
                        value = rentText,
                        onValueChange = { s -> rentText = s.filter { it.isDigit() || it == '.' } },
                        label = "Rent Target",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    MizanTonalTextField(
                        value = savingsText,
                        onValueChange = { s -> savingsText = s.filter { it.isDigit() || it == '.' } },
                        label = "Savings Goal",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                MizanTonalTextField(
                    value = startDayText,
                    onValueChange = { s -> startDayText = s.filter { it.isDigit() }.take(2) },
                    label = "Cycle Start Day (1–28)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer
                ) {
                    Text(
                        text = "Active cycle: $previewCycle",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TabularFeatureSettings),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Follow Wallpaper Colors", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Material You dynamic theming",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = dynamicColorEnabled,
                                onCheckedChange = onToggleDynamicColor
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val inc = incomeText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: config.monthlyIncome
                    val rent = rentText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: config.rentAmount
                    val sav = savingsText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: config.savingsGoal
                    onSave(inc, rent, sav, parsedStart)
                },
                shape = CircleShape
            ) {
                Text("Save Plan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SelectablePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 38.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = TabularFeatureSettings
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
