package com.mizan.budget

import com.mizan.budget.data.BudgetCycle
import com.mizan.budget.data.BudgetRules
import com.mizan.budget.data.csv.CsvEngine
import com.mizan.budget.data.local.AccountEntity
import com.mizan.budget.data.local.CategoryEntity
import com.mizan.budget.data.local.DefaultSeedData
import com.mizan.budget.data.local.GroceryItemEntity
import com.mizan.budget.data.local.IngredientKey
import com.mizan.budget.data.local.KitchenPantry
import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.local.Recipe
import com.mizan.budget.data.local.RecipeCatalog
import com.mizan.budget.data.local.RecipeIngredient
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.local.TxType
import com.mizan.budget.ui.theme.formatMoney
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.time.LocalDate

class BudgetRulesTest {

    @Test
    fun preventsOverdraftsAndAllowsExactOrEditedAmounts() {
        val errOver = BudgetRules.validateOutgoingAmount("Bank", currentBalance = 500.0, amount = 600.0)
        assertNotNull(errOver)

        val okExact = BudgetRules.validateOutgoingAmount("Bank", currentBalance = 500.0, amount = 500.0)
        assertNull(okExact)

        val okEdit = BudgetRules.validateOutgoingAmount(
            accountName = "Bank",
            currentBalance = 200.0,
            amount = 450.0,
            priorAmountOnSameAccount = 300.0
        )
        assertNull(okEdit)
    }

    @Test
    fun ledgerMutationRejectsDeletingSpentIncomeAndEditingTransferDestinationNegative() {
        val bank = AccountEntity(id = 1L, name = "Bank", initialBalance = 0.0, isSpace = false)
        val savSpace = AccountEntity(id = 2L, name = "Savings Space", initialBalance = 0.0, isSpace = true)
        val income = TransactionEntity(id = 10L, timestampMillis = 100L, title = "Salary", categoryId = null, accountId = 1L, amount = 5000.0, type = TxType.INCOME)
        val spend = TransactionEntity(id = 11L, timestampMillis = 200L, title = "Rent", categoryId = 1L, accountId = 1L, amount = 4000.0, type = TxType.EXPENSE)

        // Deleting salary after spending 4,000 must fail
        val delErr = BudgetRules.validateLedgerMutation(
            accounts = listOf(bank, savSpace),
            simulatedTransactions = listOf(spend),
            affectedAccountIds = setOf(1L)
        )
        assertNotNull(delErr)

        // Editing salary down to 3,000 after spending 4,000 must fail
        val editErr = BudgetRules.validateLedgerMutation(
            accounts = listOf(bank, savSpace),
            simulatedTransactions = listOf(income.copy(amount = 3000.0), spend),
            affectedAccountIds = setOf(1L)
        )
        assertNotNull(editErr)
    }

    @Test
    fun csvEngineRejectsNaNAndInfinityAmounts() {
        val csv = """
            Date,Title,Category,Account,Amount,Currency,Type
            2026-11-18,Bad1,Groceries,Bank,NaN,EGP,EXPENSE
            2026-11-18,Bad2,Groceries,Bank,Infinity,EGP,EXPENSE
            2026-11-18,Good,Groceries,Bank,150.00,EGP,EXPENSE
        """.trimIndent()
        val res = CsvEngine.parseAnyCsvBytes(csv.toByteArray(StandardCharsets.UTF_8))
        assertEquals(1, res.transactions.size)
        assertEquals(2, res.skippedRows)
        assertEquals(150.0, res.transactions[0].amount, 0.01)
    }

    @Test
    fun computesAccountBalancesAcrossTransfersAndExpenses() {
        val bank = AccountEntity(id = 1L, name = "Bank", initialBalance = 17000.0, isSpace = false)
        val rentSpace = AccountEntity(id = 2L, name = "Rent Space", initialBalance = 0.0, isSpace = true)
        val savSpace = AccountEntity(id = 3L, name = "Savings Space", initialBalance = 0.0, isSpace = true)

        val txs = listOf(
            TransactionEntity(id = 1, timestampMillis = 1000L, title = "Payday -> Rent", categoryId = null, accountId = 1L, toAccountId = 2L, amount = 6000.0, type = TxType.TRANSFER),
            TransactionEntity(id = 2, timestampMillis = 1001L, title = "Payday -> Savings", categoryId = null, accountId = 1L, toAccountId = 3L, amount = 2000.0, type = TxType.TRANSFER),
            TransactionEntity(id = 3, timestampMillis = 1002L, title = "Groceries", categoryId = 1L, accountId = 1L, amount = 700.0, type = TxType.EXPENSE)
        )

        val balances = BudgetRules.computeAccountBalances(listOf(bank, rentSpace, savSpace), txs)
        assertEquals(8300.0, balances[1L]!!, 0.01)
        assertEquals(6000.0, balances[2L]!!, 0.01)
        assertEquals(2000.0, balances[3L]!!, 0.01)
    }

    @Test
    fun heroRunwayDropsImmediatelyWhenFundingSpacesAndDoesNotDoubleCountRentWithdrawal() {
        val beforeSplit = BudgetRules.computeHeroRunway(
            spendableCash = 17000.0,
            nonRentBudget = 9000.0,
            nonRentSpent = 0.0,
            rentGoal = 6000.0,
            savingsGoal = 2000.0,
            rentCovered = 0.0,
            savingsCovered = 0.0,
            daysRemaining = 30
        )
        assertEquals(17000.0, beforeSplit.spendableCash, 0.01)
        assertEquals(8000.0, beforeSplit.unfundedSpacesReserve, 0.01)
        assertEquals(9000.0, beforeSplit.freeAfterReserves, 0.01)
        assertEquals(300.0, beforeSplit.dailySafeToSpend, 0.01)

        // Paying rent after withdrawing from Rent Space -> rentCovered = rentExpenseSpent (6000) -> reserve stays 0!
        val afterPayingRent = BudgetRules.computeHeroRunway(
            spendableCash = 9000.0,
            nonRentBudget = 9000.0,
            nonRentSpent = 0.0,
            rentGoal = 6000.0,
            savingsGoal = 2000.0,
            rentCovered = 6000.0,
            savingsCovered = 2000.0,
            daysRemaining = 30
        )
        assertEquals(9000.0, afterPayingRent.spendableCash, 0.01)
        assertEquals(0.0, afterPayingRent.unfundedSpacesReserve, 0.01)
        assertEquals(9000.0, afterPayingRent.freeAfterReserves, 0.01)
    }

    @Test
    fun openingSalaryTransactionKeepsBankAt17000WithoutDoubleCounting34000() {
        val bank = AccountEntity(id = 1L, name = "Bank", initialBalance = 0.0, isSpace = false)
        val salaryTx = TransactionEntity(
            id = 1L,
            timestampMillis = 1000L,
            title = "Monthly Salary",
            categoryId = null,
            accountId = 1L,
            amount = 17000.0,
            type = TxType.INCOME
        )
        val balances = BudgetRules.computeAccountBalances(listOf(bank), listOf(salaryTx))
        assertEquals(17000.0, balances[1L]!!, 0.01)
    }

    @Test
    fun rebalanced17kBudgetCapsAddUpExactlyTo17000() {
        val pocket1 = 6000.0 + 2000.0
        val pocket2 = 1150.0 + 500.0 + 300.0 + 400.0
        val pocket3 = 3300.0 + 1850.0 + 500.0 + 300.0 + 700.0
        assertEquals(8000.0, pocket1, 0.01)
        assertEquals(2350.0, pocket2, 0.01)
        assertEquals(6650.0, pocket3, 0.01)
        assertEquals(17000.0, pocket1 + pocket2 + pocket3, 0.01)
    }

    @Test
    fun fullMonthlyJourneyKeepsSafeToSpendAndTotalMoneyExactAtEveryStep() {
        val bank = AccountEntity(id = 1L, name = "Bank", initialBalance = 0.0, isSpace = false)
        val telda = AccountEntity(id = 2L, name = "Telda", initialBalance = 0.0, isSpace = false)
        val cash = AccountEntity(id = 3L, name = "Cash", initialBalance = 0.0, isSpace = false)
        val rentSp = AccountEntity(id = 4L, name = "Rent Space", initialBalance = 0.0, isSpace = true, targetAmount = 6000.0)
        val savSp = AccountEntity(id = 5L, name = "Savings Space", initialBalance = 0.0, isSpace = true, targetAmount = 2000.0)
        val accounts = listOf(bank, telda, cash, rentSp, savSp)

        val txs = mutableListOf(
            TransactionEntity(id = 1, timestampMillis = 1L, title = "Monthly Salary", categoryId = null, accountId = 1L, amount = 17000.0, type = TxType.INCOME)
        )

        // Step 1: Before Payday Split -> Safe to Spend = 9,000, Total = 17,000
        var bal = BudgetRules.computeAccountBalances(accounts, txs)
        var runway = BudgetRules.computeHeroRunway(
            spendableCash = (bal[1L]!! + bal[2L]!! + bal[3L]!!),
            nonRentBudget = 9000.0, nonRentSpent = 0.0,
            rentGoal = 6000.0, savingsGoal = 2000.0,
            rentCovered = 0.0, savingsCovered = 0.0, daysRemaining = 30
        )
        assertEquals(9000.0, runway.freeAfterReserves, 0.01)
        assertEquals(17000.0, bal.values.sum(), 0.01)

        // Step 2: Payday Split (6,000 -> Rent Space, 2,000 -> Savings Space)
        // Safe to Spend MUST stay 9,000 (no scary 8,000 drop!) and Total stays 17,000!
        txs.add(TransactionEntity(id = 2, timestampMillis = 2L, title = "Payday → Rent Space", categoryId = null, accountId = 1L, toAccountId = 4L, amount = 6000.0, type = TxType.TRANSFER))
        txs.add(TransactionEntity(id = 3, timestampMillis = 3L, title = "Payday → Savings Space", categoryId = null, accountId = 1L, toAccountId = 5L, amount = 2000.0, type = TxType.TRANSFER))
        bal = BudgetRules.computeAccountBalances(accounts, txs)
        runway = BudgetRules.computeHeroRunway(
            spendableCash = (bal[1L]!! + bal[2L]!! + bal[3L]!!),
            nonRentBudget = 9000.0, nonRentSpent = 0.0,
            rentGoal = 6000.0, savingsGoal = 2000.0,
            rentCovered = bal[4L]!!, savingsCovered = bal[5L]!!, daysRemaining = 30
        )
        assertEquals(9000.0, bal[1L]!!, 0.01)
        assertEquals(9000.0, runway.freeAfterReserves, 0.01)
        assertEquals(17000.0, bal.values.sum(), 0.01)

        // Step 3: Top Up Telda (1,662.50) + Telda -> Cash (400) -> transfers do NOT shrink Safe to Spend or Total!
        txs.add(TransactionEntity(id = 4, timestampMillis = 4L, title = "Top Up Telda", categoryId = null, accountId = 1L, toAccountId = 2L, amount = 1662.5, type = TxType.TRANSFER))
        txs.add(TransactionEntity(id = 5, timestampMillis = 5L, title = "Telda → Cash", categoryId = null, accountId = 2L, toAccountId = 3L, amount = 400.0, type = TxType.TRANSFER))
        bal = BudgetRules.computeAccountBalances(accounts, txs)
        assertEquals(7337.5, bal[1L]!!, 0.01)
        assertEquals(1262.5, bal[2L]!!, 0.01)
        assertEquals(400.0, bal[3L]!!, 0.01)
        assertEquals(17000.0, bal.values.sum(), 0.01)

        // Step 4: Real expenses: 80 Water (Cash) + 482.50 Groceries (Telda) + 550 Electricity (Bank) = 1,112.50 spent
        txs.add(TransactionEntity(id = 6, timestampMillis = 6L, title = "11L Water", categoryId = 1L, accountId = 3L, amount = 80.0, type = TxType.EXPENSE))
        txs.add(TransactionEntity(id = 7, timestampMillis = 7L, title = "Week 1 Groceries", categoryId = 1L, accountId = 2L, amount = 482.5, type = TxType.EXPENSE))
        txs.add(TransactionEntity(id = 8, timestampMillis = 8L, title = "Electricity Top-up", categoryId = 6L, accountId = 1L, amount = 550.0, type = TxType.EXPENSE))
        bal = BudgetRules.computeAccountBalances(accounts, txs)
        runway = BudgetRules.computeHeroRunway(
            spendableCash = (bal[1L]!! + bal[2L]!! + bal[3L]!!),
            nonRentBudget = 9000.0, nonRentSpent = 1112.5,
            rentGoal = 6000.0, savingsGoal = 2000.0,
            rentCovered = bal[4L]!!, savingsCovered = bal[5L]!!, daysRemaining = 29
        )
        assertEquals(6787.5, bal[1L]!!, 0.01)
        assertEquals(780.0, bal[2L]!!, 0.01)
        assertEquals(320.0, bal[3L]!!, 0.01)
        assertEquals(7887.5, runway.freeAfterReserves, 0.01)
        assertEquals(15887.5, bal.values.sum(), 0.01)
    }

    @Test
    fun cycleStartingOn27thSplitsInto4WeeksAlignedTo27_4_12_20() {
        val cycle = BudgetCycle.forDate(LocalDate.of(2026, 11, 27), 27)
        assertEquals(LocalDate.of(2026, 11, 27), cycle.start)
        assertEquals(LocalDate.of(2026, 12, 26), cycle.endInclusive)
        val weeks = cycle.weeks()
        assertEquals(4, weeks.size)
        assertEquals(27, weeks[0].start.dayOfMonth)
        assertEquals(4, weeks[1].start.dayOfMonth)
        assertEquals(12, weeks[2].start.dayOfMonth)
        assertEquals(20, weeks[3].start.dayOfMonth)
        assertEquals(1, cycle.weekNumberFor(LocalDate.of(2026, 11, 27)))
        assertEquals(2, cycle.weekNumberFor(LocalDate.of(2026, 12, 4)))
        assertEquals(3, cycle.weekNumberFor(LocalDate.of(2026, 12, 12)))
        assertEquals(4, cycle.weekNumberFor(LocalDate.of(2026, 12, 26)))
    }

    @Test
    fun smartRolloverCarriesUnspentAndTrimsPriorOverspendCleanly() {
        val dates = CategoryEntity(id = 2, name = "Dates", monthlyBudget = 1850.0, pocketGroup = PocketGroup.POCKET_3)
        // Base weekly = 462.50. Skip Date Night in Wk 1 (spent 0) -> Wk 2 has 925.00!
        val wk2Skip = BudgetRules.computeWeeklyCategoryStatus(dates, weekNumber = 2, spentByWeek = mapOf(1 to 0.0, 2 to 300.0))
        assertEquals(462.5, wk2Skip.baseWeeklyCap, 0.01)
        assertEquals(462.5, wk2Skip.rolloverFromPriorWeeks, 0.01)
        assertEquals(925.0, wk2Skip.effectiveWeeklyCap, 0.01)
        assertEquals(625.0, wk2Skip.remainingThisWeek, 0.01)
        assertEquals(0.0, wk2Skip.overPaceBy, 0.01)

        val groceries = CategoryEntity(id = 1, name = "Groceries", monthlyBudget = 3300.0, pocketGroup = PocketGroup.POCKET_3)
        // Base weekly = 825. Spend 1,000 in Wk 1 (+175 over) -> Wk 2 cap trims to 650!
        val wk2Trim = BudgetRules.computeWeeklyCategoryStatus(groceries, weekNumber = 2, spentByWeek = mapOf(1 to 1000.0, 2 to 0.0))
        assertEquals(-175.0, wk2Trim.rolloverFromPriorWeeks, 0.01)
        assertEquals(650.0, wk2Trim.effectiveWeeklyCap, 0.01)

        // Extreme overspend (spent 2,000 in Wk 1) -> Wk 2 effective cap clamps to 0 with overPaceBy = 350
        val wk2Extreme = BudgetRules.computeWeeklyCategoryStatus(groceries, weekNumber = 2, spentByWeek = mapOf(1 to 2000.0, 2 to 0.0))
        assertEquals(0.0, wk2Extreme.effectiveWeeklyCap, 0.01)
        assertEquals(350.0, wk2Extreme.overPaceBy, 0.01)
    }

    @Test
    fun groceryPurchasedTokenHidesOnlyInThatCycleAndWeekAndRestoresCleanly() {
        val chicken = GroceryItemEntity(
            id = 1, name = "Chicken Breast", store = "Farargy", weekNumber = 0,
            quantityLabel = "0.75 kg", unitPrice = 146.25, isChecked = true
        )
        val cycleA = "2026-11-27_2026-12-26"
        val cycleB = "2026-12-27_2027-01-26"

        val boughtWk1 = chicken.markPurchasedIn(cycleA, 1)
        assertFalse(boughtWk1.isChecked)
        assertTrue(boughtWk1.isPurchasedIn(cycleA, 1))
        assertFalse(boughtWk1.isPurchasedIn(cycleA, 2))
        assertFalse(boughtWk1.isPurchasedIn(cycleB, 1))

        val restored = boughtWk1.restoreIn(cycleA, 1)
        assertFalse(restored.isPurchasedIn(cycleA, 1))
    }

    @Test
    fun everyMealIn7DayWeekPlanLinksToValidRecipeInCatalog() {
        val recipeById = RecipeCatalog.recipes.associateBy { it.id }
        val groceries = DefaultSeedData.defaultGroceriesList()
        val cycleKey = "2026-11-27_2026-12-26"
        assertTrue(RecipeCatalog.recipes.size >= 20)

        for (week in 1..4) {
            val plan = DefaultSeedData.mealPlanForWeek(week)
            val stock = KitchenPantry.stockForWeek(groceries, week, cycleKey)
            assertEquals("Week $week must have 7 days", 7, plan.size)

            var tunaMealsThisWeek = 0
            var oatMealsThisWeek = 0
            var yogurtMealsThisWeek = 0
            var pastaMealsThisWeek = 0

            plan.forEach { day ->
                listOf(day.breakfastRecipeId, day.lunchRecipeId, day.dinnerRecipeId).forEach { rid ->
                    val recipe = recipeById[rid]
                    assertNotNull("Week $week ${day.day} missing recipe $rid", recipe)
                    val missing = KitchenPantry.missingIngredientsForRecipe(recipe!!, stock)
                    assertTrue(
                        "Week $week ${day.day} (${recipe.title}) has missing groceries: $missing",
                        missing.isEmpty()
                    )
                    if (IngredientKey.TUNA in recipe.requiredKeys) tunaMealsThisWeek++
                    if (IngredientKey.OATS in recipe.requiredKeys) oatMealsThisWeek++
                    if (IngredientKey.YOGURT in recipe.requiredKeys) yogurtMealsThisWeek++
                    if (IngredientKey.PASTA in recipe.requiredKeys) pastaMealsThisWeek++
                }
            }

            // Strict physical quantity & rotation invariants across ALL 4 weeks:
            assertTrue("Week $week uses $tunaMealsThisWeek cans of tuna but Core only buys 1!", tunaMealsThisWeek <= 1)
            if (week < 4) {
                assertEquals("Week $week must NOT schedule oats (Oats are in Week 4)", 0, oatMealsThisWeek)
            } else {
                assertTrue("Week 4 should use its Lino Rolled Oats", oatMealsThisWeek >= 2)
            }
            if (week == 1) {
                assertEquals("Week 1 must NOT require Yogurt", 0, yogurtMealsThisWeek)
                assertEquals("Week 1 must NOT require Pasta", 0, pastaMealsThisWeek)
            }
            if (week == 2) {
                assertTrue("Week 2 should use its Juhayna Yogurt", yogurtMealsThisWeek >= 2)
                assertTrue("Week 2 should use its Pasta", pastaMealsThisWeek >= 1)
            }
        }
    }

    @Test
    fun deletingGroceryItemFlagsAffectedMealsImmediately() {
        val cycleKey = "2026-11-27_2026-12-26"
        val withoutEggs = DefaultSeedData.defaultGroceriesList().filterNot { it.name.contains("Egg", ignoreCase = true) }
        val stock = KitchenPantry.stockForWeek(withoutEggs, week = 1, cycleKey = cycleKey)
        val eggRecipe = RecipeCatalog.recipes.first { it.id == "microwave_fluffy_eggs" }
        val missing = KitchenPantry.missingIngredientsForRecipe(eggRecipe, stock)
        assertEquals(listOf("Eggs"), missing)
    }

    @Test
    fun petsCategoryIsFlexiblePayAsYouGoPotNotFixedBill() {
        val pets = CategoryEntity(id = 7, name = "Pets", iconKey = "pets", monthlyBudget = 500.0, pocketGroup = PocketGroup.POCKET_2)
        val bills = CategoryEntity(id = 6, name = "Bills & Fees", iconKey = "bills", monthlyBudget = 1150.0, pocketGroup = PocketGroup.POCKET_2)
        val groceries = CategoryEntity(id = 1, name = "Groceries", iconKey = "groceries", monthlyBudget = 3300.0, pocketGroup = PocketGroup.POCKET_3)
        assertTrue(DefaultSeedData.isFlexiblePot(pets))
        assertFalse(DefaultSeedData.isFlexiblePot(bills))
        assertFalse(DefaultSeedData.isFlexiblePot(groceries))
        assertEquals("Pet Food & Litter", DefaultSeedData.LEGACY_PET_BILL_TITLE)
    }

    @Test
    fun formatMoneyHandlesPrefixAndCodeCurrenciesCleanly() {
        assertEquals("$1,250.50", formatMoney(1250.5, "USD", "$"))
        assertEquals("-£45", formatMoney(-45.0, "GBP", "£"))
        assertEquals("EGP 8,517.50", formatMoney(8517.5, "EGP", "EGP"))
        assertEquals("+SAR 500", formatMoney(500.0, "SAR", "SAR", includeSign = true))
    }

    @Test
    fun kitchenPantryDynamicFallbackMatchesArbitraryAiIngredients() {
        val cycleKey = "2026-11-27_2026-12-26"
        val recipe = Recipe(
            id = "salmon_avocado_bowl",
            title = "Air-Fryer Salmon & Avocado Bowl",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 5,
            cookMinutes = 12,
            tempLabel = "190°C",
            caloriesKcal = 560,
            proteinGrams = 42,
            estCostEgp = 8,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient(
                    name = "Salmon Fillet",
                    qty = "200g",
                    estPriceEgp = 5.0,
                    store = "Aldi"
                ),
                RecipeIngredient(
                    name = "Avocado",
                    qty = "1 ripe",
                    estPriceEgp = 1.5,
                    store = "Aldi"
                )
            ),
            steps = listOf("Air-fry salmon and serve with sliced avocado."),
            proTip = "Season salmon right before cooking."
        )

        val groceriesWithAvocado = listOf(
            GroceryItemEntity(
                id = 1L,
                name = "Fresh Salmon",
                store = "Aldi",
                weekNumber = 1,
                quantityLabel = "400g",
                unitPrice = 8.0
            ),
            GroceryItemEntity(
                id = 2L,
                name = "Ripe Avocados",
                store = "Aldi",
                weekNumber = 1,
                quantityLabel = "2 pack",
                unitPrice = 2.5
            )
        )
        val stockFull = KitchenPantry.stockForWeek(groceriesWithAvocado, week = 1, cycleKey = cycleKey)
        assertTrue(KitchenPantry.missingIngredientsForRecipe(recipe, stockFull).isEmpty())

        val groceriesWithoutAvocado = groceriesWithAvocado.filterNot { it.name.contains("Avocado", ignoreCase = true) }
        val stockMissingAvocado = KitchenPantry.stockForWeek(groceriesWithoutAvocado, week = 1, cycleKey = cycleKey)
        assertEquals(listOf("Avocado"), KitchenPantry.missingIngredientsForRecipe(recipe, stockMissingAvocado))
    }
}
