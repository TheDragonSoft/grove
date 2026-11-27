package com.mizan.budget.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.local.TxType
import com.mizan.budget.ui.MizanUiState
import com.mizan.budget.ui.components.*
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencySymbol
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer")
}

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
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    val headerFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterOrdinal by rememberSaveable { mutableIntStateOf(ActivityFilter.ALL.ordinal) }
    val activeFilter = ActivityFilter.entries.getOrElse(filterOrdinal) { ActivityFilter.ALL }

    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.account.id } }

    val filtered = remember(state.monthTransactions, searchQuery, activeFilter, catMap, accMap) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Category Breakdown Donut Card
            item(key = "insights_donut") {
                ExpressiveCategoryDonutCard(
                    items = state.categorySpending,
                    totalSpent = state.monthTotalExpense
                )
            }

            // 2. Interactive Tap & Drag Daily Spending Bar Chart
            item(key = "insights_daily_bars") {
                ExpressiveDailySpendingCard(
                    dailyPoints = state.dailyPoints,
                    dailyBenchmark = state.dailySafeToSpend
                )
            }

            // 3. Full-Pill Search + 4-Way Connected Type Filter
            item(key = "insights_search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                "Search notes, categories, accounts...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = scheme.onSurfaceVariant)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    )

                    ExpressiveConnectedButtonGroup(
                        items = ActivityFilter.entries,
                        selected = activeFilter,
                        onSelect = { filterOrdinal = it.ordinal },
                        labelOf = { it.label },
                        height = 44.dp
                    )

                    if (filtered.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${filtered.size} ${if (filtered.size == 1) "entry" else "entries"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant
                            )
                            Text(
                                text = "Sum: ${formatCurrency(filteredTotal)}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onSurface
                            )
                        }
                    }
                }
            }

            // 4. Date-Grouped Android 16 Segmented Transaction Lists
            if (groupedByDate.isEmpty()) {
                item(key = "insights_empty") {
                    ExpressiveEmptyState(
                        title = "Nothing logged here",
                        subtitle = "Try another filter or add a new transaction to see your cycle breakdown.",
                        icon = Icons.Rounded.SearchOff,
                        actionLabel = if (searchQuery.isNotEmpty() || activeFilter != ActivityFilter.ALL) "Clear Filters" else null,
                        onAction = {
                            searchQuery = ""
                            filterOrdinal = ActivityFilter.ALL.ordinal
                        }
                    )
                }
            } else {
                groupedByDate.forEach { (date, txs) ->
                    item(key = "date_group_$date") {
                        val dateTitle = when (date) {
                            today -> "Today · ${date.format(headerFmt)}"
                            today.minusDays(1) -> "Yesterday · ${date.format(headerFmt)}"
                            else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = dateTitle.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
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
                                    val signed = when (tx.type) {
                                        TxType.INCOME -> "+${formatEgpNumber(tx.amount)}"
                                        TxType.TRANSFER -> formatEgpNumber(tx.amount)
                                        else -> "-${formatEgpNumber(tx.amount)}"
                                    }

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
                                        Spacer(Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = signed,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                color = amtColor,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = activeCurrencySymbol(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant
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
}
