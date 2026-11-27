package com.mizan.budget.data

import com.mizan.budget.data.local.AccountEntity
import com.mizan.budget.data.local.CategoryEntity
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.local.TxType
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class HeroRunway(
    val spendableCash: Double,
    val unfundedSpacesReserve: Double,
    val freeAfterReserves: Double,
    val safeBudgetRemaining: Double,
    val dailySafeToSpend: Double
)

data class WeeklyCategoryStatus(
    val category: CategoryEntity,
    val weekNumber: Int,
    val baseWeeklyCap: Double,
    val rolloverFromPriorWeeks: Double,
    val effectiveWeeklyCap: Double,
    val spentThisWeek: Double,
    val remainingThisWeek: Double,
    val overPaceBy: Double
)

object BudgetRules {

    fun computeAccountBalances(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>
    ): Map<Long, Double> {
        val map = accounts.associate { it.id to it.initialBalance }.toMutableMap()
        for (tx in transactions) {
            when (tx.type) {
                TxType.EXPENSE -> {
                    map[tx.accountId] = (map[tx.accountId] ?: 0.0) - tx.amount
                }
                TxType.INCOME -> {
                    map[tx.accountId] = (map[tx.accountId] ?: 0.0) + tx.amount
                }
                TxType.TRANSFER -> {
                    map[tx.accountId] = (map[tx.accountId] ?: 0.0) - tx.amount
                    if (tx.toAccountId != null) {
                        map[tx.toAccountId] = (map[tx.toAccountId] ?: 0.0) + tx.amount
                    }
                }
            }
        }
        return map
    }

    /**
     * Simulates any mutation (insert, update, or delete) on the full ledger and rejects
     * if any affected account would drop below zero.
     */
    fun validateLedgerMutation(
        accounts: List<AccountEntity>,
        simulatedTransactions: List<TransactionEntity>,
        affectedAccountIds: Set<Long>
    ): String? {
        val resultingBalances = computeAccountBalances(accounts, simulatedTransactions)
        val accMap = accounts.associateBy { it.id }
        val nf = NumberFormat.getNumberInstance(Locale.US).apply { maximumFractionDigits = 0 }
        for (id in affectedAccountIds) {
            val bal = resultingBalances[id] ?: continue
            if (bal < -0.001) {
                val name = accMap[id]?.name ?: "Account"
                return "Operation would push $name negative (${nf.format(bal)} EGP)"
            }
        }
        return null
    }

    /**
     * Returns null when valid, or a clear user-facing error message when the outgoing
     * transaction would push the source account balance below zero.
     */
    fun validateOutgoingAmount(
        accountName: String,
        currentBalance: Double,
        amount: Double,
        priorAmountOnSameAccount: Double = 0.0
    ): String? {
        if (!amount.isFinite() || amount <= 0.0) {
            return "Amount must be greater than 0"
        }
        val effectiveAvailable = max(0.0, currentBalance + priorAmountOnSameAccount)
        if (amount > effectiveAvailable + 0.001) {
            val nf = NumberFormat.getNumberInstance(Locale.US).apply {
                maximumFractionDigits = 0
            }
            return "Insufficient balance in $accountName (${nf.format(effectiveAvailable)} EGP available)"
        }
        return null
    }

    /**
     * Computes live hero runway:
     * - rentCovered accounts for money currently in Rent Space + Rent already paid this cycle
     *   so withdrawing from Rent Space to pay the landlord never double-counts Rent.
     * - savingsCovered tracks positive net inflows into Savings Space this cycle (or existing goal coverage).
     */
    fun computeHeroRunway(
        spendableCash: Double,
        nonRentBudget: Double,
        nonRentSpent: Double,
        rentGoal: Double,
        savingsGoal: Double,
        rentCovered: Double,
        savingsCovered: Double,
        daysRemaining: Int
    ): HeroRunway {
        val unfundedRent = max(0.0, rentGoal - max(0.0, rentCovered))
        val unfundedSavings = max(0.0, savingsGoal - max(0.0, savingsCovered))
        val unfundedSpacesReserve = unfundedRent + unfundedSavings
        val freeAfterReserves = max(0.0, spendableCash - unfundedSpacesReserve)
        val budgetLeft = max(0.0, nonRentBudget - nonRentSpent)
        val safeBudgetRemaining = min(freeAfterReserves, budgetLeft)
        val dailySafe = safeBudgetRemaining / daysRemaining.coerceAtLeast(1)
        return HeroRunway(
            spendableCash = max(0.0, spendableCash),
            unfundedSpacesReserve = unfundedSpacesReserve,
            freeAfterReserves = freeAfterReserves,
            safeBudgetRemaining = safeBudgetRemaining,
            dailySafeToSpend = dailySafe
        )
    }

    /**
     * Computes Smart Rollover status for a weekly-tracked category in week 1..4:
     * - Unspent allowance from earlier weeks rolls forward into this week.
     * - Overspending in earlier weeks trims this week so the monthly cap stays protected.
     */
    fun computeWeeklyCategoryStatus(
        category: CategoryEntity,
        weekNumber: Int,
        spentByWeek: Map<Int, Double>
    ): WeeklyCategoryStatus {
        val w = weekNumber.coerceIn(1, 4)
        val base = max(0.0, category.monthlyBudget) / 4.0
        var spentPrior = 0.0
        for (prior in 1 until w) {
            spentPrior += max(0.0, spentByWeek[prior] ?: 0.0)
        }
        val rollover = (base * (w - 1)) - spentPrior
        val rawAvailable = base + rollover
        val effectiveCap = max(0.0, rawAvailable)
        val spentNow = max(0.0, spentByWeek[w] ?: 0.0)
        val remaining = max(0.0, rawAvailable - spentNow)
        val overPace = max(0.0, spentNow - rawAvailable)
        return WeeklyCategoryStatus(
            category = category,
            weekNumber = w,
            baseWeeklyCap = base,
            rolloverFromPriorWeeks = rollover,
            effectiveWeeklyCap = effectiveCap,
            spentThisWeek = spentNow,
            remainingThisWeek = remaining,
            overPaceBy = overPace
        )
    }
}
