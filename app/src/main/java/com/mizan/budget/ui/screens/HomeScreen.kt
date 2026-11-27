package com.mizan.budget.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.local.TxType
import com.mizan.budget.ui.AccountWithBalance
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
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: MizanUiState,
    onOpenDrawer: () -> Unit,
    onOpenGuide: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onOpenCycleSettings: () -> Unit,
    onAccountClick: (AccountWithBalance) -> Unit,
    onSpaceClick: (AccountWithBalance) -> Unit,
    onAddSpaceClick: () -> Unit,
    onPaydaySplitClick: () -> Unit,
    onOpenWeeklyTopUp: () -> Unit,
    onOpenWeeklyBudget: () -> Unit,
    onTransactionClick: (TransactionEntity) -> Unit,
    onOpenInsights: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val today = remember { LocalDate.now() }
    val daysLeft = remember(state.currentCycle, state.isCurrentActiveCycle) {
        if (state.isCurrentActiveCycle) {
            max(1, (ChronoUnit.DAYS.between(today, state.currentCycle.endInclusive) + 1).toInt())
        } else 0
    }
    val recentTransactions = remember(state.monthTransactions) {
        state.monthTransactions.sortedByDescending { it.timestampMillis }.take(5)
    }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.account.id } }
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }
    val zoneId = remember { ZoneId.systemDefault() }

    Column(modifier = modifier.fillMaxSize()) {
        ExpressiveScreenHeader(
            title = "Grove",
            onMenuClick = onOpenDrawer,
            trailingContent = {
                ExpressiveCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = "How Grove works guide",
                    onClick = onOpenGuide
                )
                ExpressiveHeaderPill(
                    label = "Insights",
                    icon = Icons.Rounded.DonutLarge,
                    onClick = onOpenInsights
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp + navBarBottom),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Single Crystal-Clear Hero Card — Safe to Spend This Month
            item(key = "home_hero") {
                val spentRatio = if (state.nonRentBudgetTotal > 0.0) {
                    (state.monthNonRentExpense / state.nonRentBudgetTotal).toFloat()
                } else 0f
                val runwayColor = when {
                    spentRatio > 1.0f -> ext.expense
                    spentRatio >= 0.85f -> ext.warning
                    else -> scheme.primary
                }

                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                onClick = onOpenCycleSettings,
                                shape = CircleShape,
                                color = scheme.surfaceContainerLowest.copy(alpha = 0.72f),
                                contentColor = scheme.onSurface
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (state.isCurrentActiveCycle) scheme.primary else scheme.secondary)
                                    )
                                    Text(
                                        text = if (state.isCurrentActiveCycle) {
                                            "Active Cycle · ${daysLeft}d left"
                                        } else {
                                            "Past Cycle · D${state.config.monthStartDay}"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            ExpressiveShapeBadge(
                                polygon = MaterialShapes.Cookie9Sided,
                                containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.65f),
                                size = 46.dp
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Eco,
                                    contentDescription = null,
                                    tint = scheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // ONE unmistakable focal readout: what is truly safe to spend after reserving Rent & Savings
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "SAFE TO SPEND THIS MONTH",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.76f)
                            )
                            val heroEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                            AnimatedContent(
                                targetState = state.freeAfterReserves,
                                transitionSpec = {
                                    fadeIn(heroEffects) togetherWith fadeOut(heroEffects)
                                },
                                label = "safeToSpendHero"
                            ) { safeMoney ->
                                ExpressiveCurrencyText(
                                    amount = safeMoney,
                                    numberStyle = MaterialTheme.typography.displayLarge,
                                    color = scheme.onPrimaryContainer,
                                    prefix = activeCurrencySymbol()
                                )
                            }
                            Text(
                                text = if (state.unfundedSpacesReserve > 0.5) {
                                    "After reserving ${formatCurrency(state.unfundedSpacesReserve)} for Rent & Savings"
                                } else {
                                    "Rent & Savings (${formatCurrency(state.totalSpacesBalance)}) already set aside ✓"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Compact Non-Truncating Dual Stat Capsules (titleLarge 18sp fits cleanly with zero ellipsis!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = scheme.surfaceContainerLowest.copy(alpha = 0.78f),
                                contentColor = scheme.onSurface,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = if (state.isCurrentActiveCycle) "DAILY PACE" else "AVG / DAY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatCurrency(state.dailySafeToSpend),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (state.isCurrentActiveCycle) "per day ($daysLeft left)" else "${state.currentCycle.totalDays}d cycle",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = scheme.surfaceContainerLowest.copy(alpha = 0.78f),
                                contentColor = scheme.onSurface,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "TOTAL MONEY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatCurrency(state.totalNetWorth),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "Wallets + Spaces",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Monthly Spending Budget Meter
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Spent This Month",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = "${formatCurrency(state.monthNonRentExpense)} / ${formatEgpNumber(state.nonRentBudgetTotal)}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = scheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            ExpressiveWavyLinearMeter(
                                progress = spentRatio,
                                color = runwayColor,
                                trackColor = scheme.onPrimaryContainer.copy(alpha = 0.14f),
                                height = 10.dp,
                                wavelength = 28.dp
                            )
                        }

                        // Compact 'This Week' Quick Jump Pill -> Budget Weekly Split
                        val activeWeekObj = state.cycleWeeks.firstOrNull { it.weekNumber == state.activeCycleWeekNumber }
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenWeeklyBudget()
                            },
                            shape = CircleShape,
                            color = scheme.surfaceContainerLowest.copy(alpha = 0.80f),
                            contentColor = scheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = scheme.secondaryContainer,
                                        contentColor = scheme.onSecondaryContainer
                                    ) {
                                        Text(
                                            text = "Wk ${state.activeCycleWeekNumber}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            append("${formatCurrency(state.currentWeekRemaining)} left")
                                            if (activeWeekObj != null) append(" · ${activeWeekObj.formatShortRange()}")
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFeatureSettings = TabularFeatureSettings
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open weekly budget",
                                    tint = scheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Explicit Action Pills — BOTH open confirmation sheets (zero accidental silent transfers!)
            item(key = "home_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPaydaySplitClick()
                        },
                        shape = CircleShape,
                        color = if (state.paydaySplitDoneThisCycle) scheme.surfaceContainerHigh else scheme.tertiaryContainer,
                        contentColor = if (state.paydaySplitDoneThisCycle) scheme.onSurfaceVariant else scheme.onTertiaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (state.paydaySplitDoneThisCycle) Icons.Rounded.CheckCircle else Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.paydaySplitDoneThisCycle) "Rent & Sav Saved" else "Set Aside Rent",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenWeeklyTopUp()
                        },
                        shape = CircleShape,
                        color = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Top Up ${state.config.weeklyCardName.ifBlank { "Card" }}",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. Wallets (Bank, Telda, Cash — immediately visible)
            if (state.mainAccounts.isNotEmpty()) {
                item(key = "home_wallets") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpressiveSectionHeader(
                            title = "Wallets",
                            trailingHint = "Tap to adjust balance"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            state.mainAccounts.take(3).forEachIndexed { idx, acc ->
                                val badgeBg = when (idx) {
                                    0 -> scheme.primaryContainer
                                    1 -> scheme.secondaryContainer
                                    else -> scheme.tertiaryContainer
                                }
                                val badgeFg = when (idx) {
                                    0 -> scheme.onPrimaryContainer
                                    1 -> scheme.onSecondaryContainer
                                    else -> scheme.onTertiaryContainer
                                }

                                Surface(
                                    onClick = { onAccountClick(acc) },
                                    shape = RoundedCornerShape(24.dp),
                                    color = scheme.surfaceContainerLowest,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 108.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        ExpressiveShapeBadge(
                                            polygon = MaterialShapes.Arch,
                                            containerColor = badgeBg,
                                            size = 38.dp
                                        ) {
                                            Icon(
                                                imageVector = mizanIconForKey(acc.account.iconKey),
                                                contentDescription = null,
                                                tint = badgeFg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = acc.account.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatEgpNumber(acc.balance),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Telda Spaces Carousel (now visible right below Wallets!)
            item(key = "home_spaces") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpressiveSectionHeader(
                        title = state.config.vaultsLabel.ifBlank { "Spaces" },
                        actionLabel = "New Space",
                        actionIcon = Icons.Rounded.Add,
                        onActionClick = onAddSpaceClick,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.spaces, key = { "space_${it.account.id}" }) { sp ->
                            val isRent = sp.account.name.contains("Rent", true)
                            val isSavings = sp.account.name.contains("Saving", true)
                            val cardBg = when {
                                isRent -> ext.rentVaultContainer
                                isSavings -> ext.savingsVaultContainer
                                else -> Color(sp.account.colorHex).copy(alpha = if (ext.isDark) 0.28f else 0.16f)
                            }
                            val cardFg = when {
                                isRent -> ext.onRentVaultContainer
                                isSavings -> ext.onSavingsVaultContainer
                                else -> scheme.onSurface
                            }
                            val ringAccent = when {
                                isRent -> ext.rentVault
                                isSavings -> ext.savingsVault
                                else -> Color(sp.account.colorHex)
                            }
                            val polygon = when {
                                isRent -> MaterialShapes.SoftBurst
                                isSavings -> MaterialShapes.Clover4Leaf
                                else -> MaterialShapes.PuffyDiamond
                            }
                            val progress = if (sp.account.targetAmount > 0.0) {
                                (sp.balance / sp.account.targetAmount).toFloat().coerceIn(0f, 1f)
                            } else 0f
                            val pct = (progress * 100).toInt()

                            Surface(
                                onClick = { onSpaceClick(sp) },
                                shape = RoundedCornerShape(28.dp),
                                color = cardBg,
                                contentColor = cardFg,
                                modifier = Modifier
                                    .width(174.dp)
                                    .height(178.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        ExpressiveWavyRingBadge(
                                            progress = progress,
                                            ringColor = ringAccent,
                                            trackColor = ringAccent.copy(alpha = 0.22f),
                                            innerPolygon = polygon,
                                            innerContainerColor = scheme.surfaceContainerLowest.copy(alpha = 0.72f),
                                            diameter = 58.dp,
                                            innerSize = 40.dp
                                        ) {
                                            Icon(
                                                imageVector = mizanIconForKey(sp.account.iconKey),
                                                contentDescription = null,
                                                tint = cardFg,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }

                                        if (sp.account.targetAmount > 0.0) {
                                            Surface(
                                                shape = CircleShape,
                                                color = scheme.surfaceContainerLowest.copy(alpha = 0.70f),
                                                contentColor = scheme.onSurface
                                            ) {
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFeatureSettings = TabularFeatureSettings
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = sp.account.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatCurrency(sp.balance),
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (sp.account.targetAmount > 0.0) {
                                                "of ${formatEgpNumber(sp.account.targetAmount)} goal"
                                            } else {
                                                "Tap to deposit"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = cardFg.copy(alpha = 0.72f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Recent Activity Preview (Top 5)
            item(key = "home_recent_activity") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExpressiveSectionHeader(
                        title = "Recent Activity",
                        actionLabel = "See all",
                        actionIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onActionClick = onOpenInsights
                    )

                    if (recentTransactions.isEmpty()) {
                        ExpressiveEmptyState(
                            title = "Quiet cycle so far",
                            subtitle = "Tap the + button below to log your first expense, income, or transfer.",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            recentTransactions.forEachIndexed { idx, tx ->
                                val cat = tx.categoryId?.let { catMap[it] }
                                val acc = accMap[tx.accountId]?.account
                                val toAcc = tx.toAccountId?.let { accMap[it]?.account }
                                val dateStr = Instant.ofEpochMilli(tx.timestampMillis)
                                    .atZone(zoneId).toLocalDate().format(dateFmt)
                                val sub = when (tx.type) {
                                    TxType.TRANSFER -> "Moved: ${acc?.name ?: "Wallet"} → ${toAcc?.name ?: "Space"} · $dateStr"
                                    else -> buildString {
                                        append(acc?.name ?: "Wallet")
                                        append(" · ")
                                        append(dateStr)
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
                                val amountColor = when (tx.type) {
                                    TxType.INCOME -> ext.income
                                    TxType.TRANSFER -> scheme.secondary
                                    else -> scheme.onSurface
                                }
                                val signedAmount = when (tx.type) {
                                    TxType.INCOME -> "+${formatEgpNumber(tx.amount)}"
                                    TxType.TRANSFER -> formatEgpNumber(tx.amount)
                                    else -> "-${formatEgpNumber(tx.amount)}"
                                }

                                ExpressiveSegmentedRow(
                                    index = idx,
                                    count = recentTransactions.size,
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
                                            text = signedAmount,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularFeatureSettings
                                            ),
                                            color = amountColor,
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
