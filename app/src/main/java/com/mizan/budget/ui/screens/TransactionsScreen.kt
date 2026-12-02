package com.mizan.budget.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.data.CycleWeek
import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.local.TxType
import com.mizan.budget.ui.CategorySpending
import com.mizan.budget.ui.MizanUiState
import com.mizan.budget.ui.components.*
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencyCode
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TransactionsScreen(
    state: MizanUiState,
    onBack: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onOpenCsvHub: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    val haptic = LocalHapticFeedback.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val headerFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterOrdinal by rememberSaveable { mutableIntStateOf(ActivityFilter.ALL.ordinal) }
    var selectedWeekFilter by rememberSaveable(state.currentCycle.key) { mutableStateOf<Int?>(null) }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCategoryBreakdown by rememberSaveable { mutableStateOf(false) }

    val activeFilter = ActivityFilter.entries.getOrElse(filterOrdinal) { ActivityFilter.ALL }

    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.account.id } }

    val topQuickCategories = remember(state.categorySpending) {
        state.categorySpending
            .filter { it.spent > 0.01 }
            .sortedByDescending { it.spent }
            .take(6)
    }

    val filtered = remember(
        state.monthTransactions,
        state.currentCycle,
        searchQuery,
        activeFilter,
        selectedWeekFilter,
        selectedAccountId,
        selectedCategoryId,
        catMap,
        accMap,
        zoneId
    ) {
        val q = searchQuery.trim().lowercase(Locale.US)
        state.monthTransactions
            .filter { tx ->
                val matchesType = when (activeFilter) {
                    ActivityFilter.ALL -> true
                    ActivityFilter.EXPENSE -> tx.type == TxType.EXPENSE
                    ActivityFilter.INCOME -> tx.type == TxType.INCOME
                    ActivityFilter.TRANSFER -> tx.type == TxType.TRANSFER
                }
                if (!matchesType) return@filter false

                if (selectedWeekFilter != null) {
                    val txDate = Instant.ofEpochMilli(tx.timestampMillis).atZone(zoneId).toLocalDate()
                    if (state.currentCycle.weekNumberFor(txDate) != selectedWeekFilter) return@filter false
                }

                if (selectedAccountId != null &&
                    tx.accountId != selectedAccountId &&
                    tx.toAccountId != selectedAccountId
                ) {
                    return@filter false
                }

                if (selectedCategoryId != null && tx.categoryId != selectedCategoryId) {
                    return@filter false
                }

                if (q.isEmpty()) return@filter true
                val catName = tx.categoryId?.let { catMap[it]?.name } ?: ""
                val accName = accMap[tx.accountId]?.account?.name ?: ""
                val toAccName = tx.toAccountId?.let { accMap[it]?.account?.name } ?: ""
                tx.title.lowercase(Locale.US).contains(q) ||
                    tx.note.lowercase(Locale.US).contains(q) ||
                    catName.lowercase(Locale.US).contains(q) ||
                    accName.lowercase(Locale.US).contains(q) ||
                    toAccName.lowercase(Locale.US).contains(q)
            }
            .sortedByDescending { it.timestampMillis }
    }

    val groupedByDate = remember(filtered, zoneId) {
        filtered.groupBy { tx ->
            Instant.ofEpochMilli(tx.timestampMillis).atZone(zoneId).toLocalDate()
        }
    }

    val filteredTotal = remember(filtered) { filtered.sumOf { it.amount } }
    val hasAnyFilter = searchQuery.isNotEmpty() ||
        activeFilter != ActivityFilter.ALL ||
        selectedWeekFilter != null ||
        selectedAccountId != null ||
        selectedCategoryId != null

    Column(modifier = modifier.fillMaxSize()) {
        ExpressiveScreenHeader(
            title = "Activity & Insights",
            onMenuClick = onBack,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowBack,
            leadingContentDescription = "Back",
            trailingContent = {
                ExpressiveCircleIconButton(
                    icon = Icons.Rounded.SwapVert,
                    contentDescription = "CSV Import & Export",
                    onClick = onOpenCsvHub
                )
            }
        )

        ExpressiveCycleNavigator(
            cycleLabel = state.currentCycle.formatLabel(),
            isCurrentCycle = state.isCurrentActiveCycle,
            onPrevious = { onShiftMonth(-1) },
            onNext = { onShiftMonth(1) },
            onJumpToToday = onJumpToToday
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 104.dp + navBarBottom
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Spending Pace + Month-over-Month Hero Card + Top 3 Categories
            item(key = "insights_spending_pace") {
                SpendingPaceHeroCard(state = state)
            }

            // 2. Quick Spending Highlights 2x2 Strip
            item(key = "insights_highlights_grid") {
                QuickSpendingHighlightsStrip(
                    state = state,
                    catNameOf = { cid -> cid?.let { catMap[it]?.name } },
                    accNameOf = { aid -> accMap[aid]?.account?.name }
                )
            }

            // 3. Interactive Weekly Spend Bar Chart (Wk 1 - Wk 4)
            item(key = "insights_weekly_bars") {
                WeeklySpendBarCard(
                    weeklyTotals = state.weeklyExpenseTotals,
                    cycleWeeks = state.cycleWeeks,
                    activeWeekNumber = state.activeCycleWeekNumber,
                    isCurrentCycle = state.isCurrentActiveCycle,
                    selectedWeekFilter = selectedWeekFilter,
                    onSelectWeek = { wk ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedWeekFilter = if (wk == null || selectedWeekFilter == wk) null else wk
                    }
                )
            }

            // 3b. Collapsible Category Breakdown Donut Card
            item(key = "insights_category_breakdown") {
                CategoryBreakdownAccordion(
                    expanded = showCategoryBreakdown,
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showCategoryBreakdown = !showCategoryBreakdown
                    },
                    categorySpending = state.categorySpending,
                    totalSpent = state.monthTotalExpense
                )
            }

            // 4. Cleaner Search & Custom Pill Filters
            item(key = "insights_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "Search transactions...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else null,
                        shape = CircleShape,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = scheme.surfaceContainerHigh,
                            unfocusedContainerColor = scheme.surfaceContainerHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    )

                    // Type filter pills (custom Surface pills, zero FilterChip)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActivityFilter.entries.forEach { option ->
                            val isSelected = activeFilter == option
                            val bg by animateColorAsState(
                                targetValue = if (isSelected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "typePillBg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (isSelected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "typePillFg"
                            )
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    filterOrdinal = option.ordinal
                                },
                                shape = CircleShape,
                                color = bg,
                                contentColor = fg,
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Quick Wallet & Category Filter Strip
                    if (state.mainAccounts.isNotEmpty() || topQuickCategories.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "chip_all_wallets") {
                                val allSelected = selectedAccountId == null && selectedCategoryId == null
                                QuickFilterPill(
                                    label = "All Wallets",
                                    selected = allSelected,
                                    dotColor = null,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedAccountId = null
                                        selectedCategoryId = null
                                    }
                                )
                            }

                            items(
                                items = state.mainAccounts,
                                key = { "wallet_${it.account.id}" }
                            ) { accWithBal ->
                                val acc = accWithBal.account
                                QuickFilterPill(
                                    label = acc.name,
                                    selected = selectedAccountId == acc.id,
                                    dotColor = Color(acc.colorHex),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedAccountId = if (selectedAccountId == acc.id) null else acc.id
                                    }
                                )
                            }

                            items(
                                items = topQuickCategories,
                                key = { "cat_${it.category.id}" }
                            ) { catSpend ->
                                val cat = catSpend.category
                                QuickFilterPill(
                                    label = cat.name,
                                    selected = selectedCategoryId == cat.id,
                                    dotColor = Color(cat.colorHex),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                    }
                                )
                            }
                        }
                    }

                    if (filtered.isNotEmpty() || selectedWeekFilter != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (selectedWeekFilter != null) {
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedWeekFilter = null
                                        },
                                        shape = CircleShape,
                                        color = scheme.primaryContainer,
                                        contentColor = scheme.onPrimaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Wk $selectedWeekFilter · Clear",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Clear week filter",
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (filtered.isNotEmpty()) {
                                Text(
                                    text = "Sum: ${formatCurrency(filteredTotal)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 5. Date-Grouped Android 16 Segmented Transaction Lists
            if (groupedByDate.isEmpty()) {
                item(key = "insights_empty") {
                    ExpressiveEmptyState(
                        title = "No matching activity",
                        subtitle = if (hasAnyFilter) {
                            "No transactions match the active filters."
                        } else {
                            "No transactions logged in this cycle."
                        },
                        icon = Icons.Rounded.SearchOff,
                        actionLabel = if (hasAnyFilter) "Clear Filters" else null,
                        onAction = {
                            searchQuery = ""
                            filterOrdinal = ActivityFilter.ALL.ordinal
                            selectedWeekFilter = null
                            selectedAccountId = null
                            selectedCategoryId = null
                        }
                    )
                }
            } else {
                groupedByDate.forEach { (date, txs) ->
                    item(key = "date_group_$date") {
                        val dateTitle = when (date) {
                            today -> "Today · ${date.format(headerFmt)}"
                            today.minusDays(1) -> "Yesterday · ${date.format(headerFmt)}"
                            else -> date.format(headerFmt)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = dateTitle.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                txs.forEachIndexed { idx, tx ->
                                    val cat = tx.categoryId?.let { catMap[it] }
                                    val acc = accMap[tx.accountId]?.account
                                    val toAcc = tx.toAccountId?.let { accMap[it]?.account }
                                    val sub = when (tx.type) {
                                        TxType.TRANSFER -> "${acc?.name ?: "Account"} → ${toAcc?.name ?: "Space"}"
                                        else -> buildString {
                                            append(acc?.name ?: "Account")
                                            if (tx.note.isNotBlank()) {
                                                append(" · ")
                                                append(tx.note)
                                            }
                                        }
                                    }
                                    val badgeBg = when (tx.type) {
                                        TxType.INCOME -> ext.incomeContainer
                                        TxType.TRANSFER -> scheme.secondaryContainer
                                        else -> ext.expenseContainer
                                    }
                                    val badgeFg = when (tx.type) {
                                        TxType.INCOME -> ext.onIncomeContainer
                                        TxType.TRANSFER -> scheme.onSecondaryContainer
                                        else -> ext.onExpenseContainer
                                    }
                                    val amtColor = when (tx.type) {
                                        TxType.INCOME -> ext.income
                                        TxType.TRANSFER -> scheme.secondary
                                        else -> scheme.onSurface
                                    }
                                    val signedAmount = when (tx.type) {
                                        TxType.INCOME -> abs(tx.amount)
                                        TxType.EXPENSE -> -abs(tx.amount)
                                        else -> abs(tx.amount)
                                    }
                                    val amountText = formatCurrency(
                                        amount = signedAmount,
                                        includeSign = tx.type != TxType.TRANSFER
                                    )

                                    ExpressiveSegmentedRow(
                                        index = idx,
                                        count = txs.size,
                                        onClick = { onTransactionClick(tx) }
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = badgeBg,
                                            contentColor = badgeFg,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = when (tx.type) {
                                                        TxType.TRANSFER -> Icons.Rounded.SwapHoriz
                                                        TxType.INCOME -> Icons.Rounded.ArrowDownward
                                                        else -> mizanIconForKey(cat?.iconKey ?: "category")
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.title.ifBlank { cat?.name ?: "Transaction" },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = amountText,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = amtColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpendingPaceHeroCard(
    state: MizanUiState,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    val totalDays = state.currentCycle.totalDays.coerceAtLeast(1)
    val expectedByNow = state.nonRentBudgetTotal * (state.cycleDaysElapsed.toDouble() / totalDays)
    val isOverPace = state.nonRentBudgetTotal > 0.0 && state.monthNonRentExpense > expectedByNow + 0.01
    val progress = if (state.nonRentBudgetTotal > 0.0) {
        (state.monthNonRentExpense / state.nonRentBudgetTotal).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    val statusBg = if (isOverPace) ext.expenseContainer else ext.incomeContainer
    val statusFg = if (isOverPace) ext.onExpenseContainer else ext.onIncomeContainer
    val statusLabel = if (isOverPace) "Over pace" else "On track"

    val hasPrevCycle = state.prevCycleNonRentExpense > 0.01
    val momPct = if (hasPrevCycle) {
        ((state.monthNonRentExpense - state.prevCycleNonRentExpense) / state.prevCycleNonRentExpense * 100.0).roundToInt()
    } else {
        0
    }
    val (momText, momBg, momFg) = when {
        !hasPrevCycle -> Triple("First tracked cycle", scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
        momPct < 0 -> Triple("↓ ${abs(momPct)}% vs last cycle", ext.incomeContainer, ext.onIncomeContainer)
        momPct > 0 -> Triple("↑ $momPct% vs last cycle", ext.expenseContainer, ext.onExpenseContainer)
        else -> Triple("Same as last cycle", scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
    }

    val topCategories = remember(state.categorySpending) {
        val nonRent = state.categorySpending
            .filter { it.spent > 0.01 && it.category.pocketGroup != PocketGroup.POCKET_1 }
            .sortedByDescending { it.spent }
        val source = if (nonRent.isNotEmpty()) {
            nonRent
        } else {
            state.categorySpending.filter { it.spent > 0.01 }.sortedByDescending { it.spent }
        }
        source.take(3)
    }

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = scheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth()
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
                    text = "Spending Pace",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Surface(
                    shape = CircleShape,
                    color = statusBg,
                    contentColor = statusFg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = formatCurrency(state.monthNonRentExpense),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFeatureSettings = TabularFeatureSettings
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "of ${formatCurrency(state.nonRentBudgetTotal)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Day ${state.cycleDaysElapsed}/$totalDays",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            ExpressiveWavyLinearMeter(
                progress = progress,
                color = if (isOverPace) ext.expense else scheme.primary,
                trackColor = scheme.surfaceContainerHigh,
                height = 10.dp
            )

            Surface(
                shape = CircleShape,
                color = momBg,
                contentColor = momFg
            ) {
                Text(
                    text = momText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = TabularFeatureSettings
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            if (topCategories.isNotEmpty()) {
                HorizontalDivider(
                    color = scheme.outlineVariant.copy(alpha = 0.35f),
                    modifier = Modifier.padding(top = 2.dp)
                )
                val maxCatSpent = topCategories.first().spent.coerceAtLeast(1.0)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    topCategories.forEachIndexed { idx, item ->
                        val barColor = ext.donutPalette[idx % ext.donutPalette.size]
                        val prevCatSpent = state.prevCycleCategorySpent[item.category.id] ?: 0.0
                        val hasCatPrev = prevCatSpent > 0.01
                        val catPct = if (hasCatPrev) {
                            ((item.spent - prevCatSpent) / prevCatSpent * 100.0).roundToInt()
                        } else {
                            0
                        }
                        val denom = if (item.category.monthlyBudget > 0.0) {
                            item.category.monthlyBudget
                        } else {
                            maxCatSpent
                        }
                        val ratio = (item.spent / denom).toFloat().coerceIn(0.03f, 1f)
                        val animatedRatio by animateFloatAsState(
                            targetValue = ratio,
                            label = "topCatBar_$idx"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                                Text(
                                    text = item.category.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (hasCatPrev && catPct != 0) {
                                    Text(
                                        text = if (catPct < 0) "↓${abs(catPct)}%" else "↑$catPct%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = if (catPct < 0) ext.income else ext.expense,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = formatCurrency(item.spent),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHigh)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedRatio)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSpendingHighlightsStrip(
    state: MizanUiState,
    catNameOf: (Long?) -> String?,
    accNameOf: (Long) -> String?,
    modifier: Modifier = Modifier
) {
    val dailyAvg = state.monthNonRentExpense / state.cycleDaysElapsed.coerceAtLeast(1)

    val biggestExpense = remember(state.monthTransactions) {
        state.monthTransactions
            .filter { it.type == TxType.EXPENSE }
            .maxByOrNull { it.amount }
    }

    val topWallet = remember(state.monthTransactions, state.mainAccounts) {
        val mainIds = state.mainAccounts.map { it.account.id }.toSet()
        val expenses = state.monthTransactions.filter { tx ->
            tx.type == TxType.EXPENSE && (mainIds.isEmpty() || tx.accountId in mainIds)
        }
        val best = expenses
            .groupBy { it.accountId }
            .maxWithOrNull(
                compareBy<Map.Entry<Long, List<TransactionEntity>>> { (_, list) -> list.sumOf { it.amount } }
                    .thenBy { (_, list) -> list.size }
            )
        if (best != null) {
            val name = accNameOf(best.key) ?: "Account"
            val total = best.value.sumOf { it.amount }
            name to total
        } else {
            null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HighlightMetricTile(
                label = "Daily Avg",
                value = formatCurrency(dailyAvg),
                subtitle = null,
                icon = Icons.Rounded.Speed,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            HighlightMetricTile(
                label = "Biggest Expense",
                value = if (biggestExpense != null) formatCurrency(biggestExpense.amount) else "—",
                subtitle = biggestExpense?.let {
                    it.title.ifBlank { catNameOf(it.categoryId) ?: "Expense" }
                },
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HighlightMetricTile(
                label = "Saved in Vaults",
                value = formatCurrency(state.totalSpacesBalance),
                subtitle = null,
                icon = Icons.Rounded.Savings,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            HighlightMetricTile(
                label = "Top Wallet",
                value = if (topWallet != null) formatCurrency(topWallet.second) else "—",
                subtitle = topWallet?.first,
                icon = Icons.Rounded.AccountBalanceWallet,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun HighlightMetricTile(
    label: String,
    value: String,
    subtitle: String?,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularFeatureSettings
                ),
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WeeklySpendBarCard(
    weeklyTotals: List<Double>,
    cycleWeeks: List<CycleWeek>,
    activeWeekNumber: Int,
    isCurrentCycle: Boolean,
    selectedWeekFilter: Int?,
    onSelectWeek: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val maxWeek = remember(weeklyTotals) {
        (0..3).maxOfOrNull { idx -> weeklyTotals.getOrElse(idx) { 0.0 } }
            ?.takeIf { it > 0.0 } ?: 1.0
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Weekly Spend",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
                if (selectedWeekFilter != null) {
                    Surface(
                        onClick = { onSelectWeek(null) },
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Wk $selectedWeekFilter · Clear",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear week filter",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = activeCurrencyCode(),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                for (idx in 0 until 4) {
                    val weekNum = cycleWeeks.getOrNull(idx)?.weekNumber ?: (idx + 1)
                    val amount = weeklyTotals.getOrElse(idx) { 0.0 }.coerceAtLeast(0.0)
                    val isSelected = selectedWeekFilter == weekNum
                    val isActiveWeek = isCurrentCycle && activeWeekNumber == weekNum
                    val isDimmed = selectedWeekFilter != null && !isSelected

                    val targetBarDp = if (amount > 0.01) {
                        (104f * (amount / maxWeek).toFloat().coerceIn(0f, 1f)).coerceAtLeast(14f)
                    } else {
                        6f
                    }
                    val animatedBarHeight by animateDpAsState(
                        targetValue = targetBarDp.dp,
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        label = "wkBar_$weekNum"
                    )
                    val barColor by animateColorAsState(
                        targetValue = when {
                            isSelected -> scheme.primary
                            isDimmed -> scheme.secondary.copy(alpha = 0.25f)
                            isActiveWeek -> scheme.primary
                            else -> scheme.secondary.copy(alpha = 0.55f)
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "wkBarColor_$weekNum"
                    )
                    val columnBg by animateColorAsState(
                        targetValue = if (isSelected) {
                            scheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "wkColBg_$weekNum"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(columnBg)
                            .clickable(role = Role.Button) { onSelectWeek(weekNum) }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (amount > 0.01) formatEgpNumber(amount) else "0",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected || isActiveWeek) FontWeight.Bold else FontWeight.SemiBold,
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            color = if (isSelected || isActiveWeek) scheme.onSurface else scheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.5f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(animatedBarHeight)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(barColor)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Wk $weekNum",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected || isActiveWeek) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = when {
                                    isSelected -> scheme.primary
                                    isActiveWeek -> scheme.onSurface
                                    else -> scheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                            if (isActiveWeek) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(scheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CategoryBreakdownAccordion(
    expanded: Boolean,
    onToggle: () -> Unit,
    categorySpending: List<CategorySpending>,
    totalSpent: Double,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "catChevron"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PieChart,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Category Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatCurrency(totalSpent),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = TabularFeatureSettings
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Box(
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                ) {
                    ExpressiveCategoryDonutCard(
                        items = categorySpending,
                        totalSpent = totalSpent
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickFilterPill(
    label: String,
    selected: Boolean,
    dotColor: Color?,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "quickPillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "quickPillFg"
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        modifier = Modifier.heightIn(min = 34.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
