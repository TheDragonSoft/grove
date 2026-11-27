package com.mizan.budget.data.local

import com.mizan.budget.data.BudgetCycle
import com.mizan.budget.data.BudgetRules
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

data class MealDayPlan(
    val day: String,
    val breakfast: String,
    val breakfastRecipeId: String,
    val lunch: String,
    val lunchRecipeId: String,
    val dinner: String,
    val dinnerRecipeId: String,
    val appliances: String,
    val tip: String
)

object DefaultSeedData {
    private val seedMutex = Mutex()
    const val LEGACY_PET_BILL_TITLE = "Pet Food & Litter"

    /** Categories that are spent flexibly (any amount, any week) against a monthly pot instead of a fixed bill. */
    fun isFlexiblePot(category: CategoryEntity): Boolean =
        category.isFlexiblePot ||
            (category.pocketGroup != PocketGroup.POCKET_3 &&
                (category.iconKey == "pets" || category.name.contains("pet", ignoreCase = true)))

    suspend fun seedIfNeeded(dao: MizanDao) = seedMutex.withLock {
        val existingCfg = dao.getConfigOnce()
        val existingAccounts = dao.getAccountsOnce()
        if (existingCfg == null && existingAccounts.isEmpty()) {
            // Brand-new fresh install: trigger the 5-step Setup Wizard instead of seeding Cairo/EGP data
            dao.upsertConfig(BudgetConfigEntity(id = 1, onboardingCompleted = false))
            return@withLock
        }
        if (existingCfg != null && !existingCfg.onboardingCompleted && existingAccounts.isEmpty()) {
            // Onboarding wizard still in progress on a fresh install
            return@withLock
        }
        seedCairoOrUpgradeInternal(dao, existingCfg, existingAccounts)
    }

    /** Seeds the Cairo/Telda/EGP starter setup + Kitchen tables (for Egypt Smart Defaults or tests). */
    suspend fun seedCairoStarterDefaults(dao: MizanDao) = seedMutex.withLock {
        val existingCfg = dao.getConfigOnce()
        val preparedCfg = if (existingCfg != null && !existingCfg.onboardingCompleted) {
            existingCfg.copy(onboardingCompleted = true).also { dao.upsertConfig(it) }
        } else {
            existingCfg
        }
        seedCairoOrUpgradeInternal(dao, preparedCfg, dao.getAccountsOnce())
    }

    suspend fun seedKitchenTablesIfEmpty(dao: MizanDao) {
        if (dao.getRecipesOnce().isEmpty()) {
            dao.insertRecipes(RecipeCatalog.recipes.mapIndexed { idx, recipe -> recipe.toEntity(idx) })
            if (dao.getMealPlanDaysOnce().isEmpty()) {
                val allDays = (1..4).flatMap { week ->
                    mealPlanForWeek(week).mapIndexed { dayIndex, plan ->
                        plan.toEntity(weekNumber = week, dayIndex = dayIndex)
                    }
                }
                dao.insertMealPlanDays(allDays)
            }
            if (dao.getKitchenWeekNotesOnce().isEmpty()) {
                val notes = (1..4).map { week ->
                    KitchenWeekNoteEntity(
                        weekNumber = week,
                        prepTitle = "Week $week Prep & Marinades",
                        prepSubtitle = if (week == 2) {
                            "3 chicken bags (with Wk 2 yogurt)"
                        } else {
                            "3 spiced chicken bags (zero yogurt)"
                        },
                        prepItemsJson = encodePrepItems(RecipeCatalog.marinadePlaybookForWeek(week)),
                        grocerySplitJson = encodeGrocerySplit(weeklyGrocerySplitNotesForWeek(week))
                    )
                }
                dao.insertKitchenWeekNotes(notes)
            }
        }
    }

    private suspend fun seedCairoOrUpgradeInternal(
        dao: MizanDao,
        existingCfg: BudgetConfigEntity?,
        existingAccounts: List<AccountEntity>
    ) {
        val cfg = if (existingCfg == null) {
            BudgetConfigEntity(
                id = 1,
                monthlyIncome = 17000.0,
                rentAmount = 6000.0,
                savingsGoal = 2000.0,
                currency = "EGP",
                weeklyTransferDays = "27, 4, 12, 20",
                monthStartDay = 27,
                onboardingCompleted = true
            ).also { dao.upsertConfig(it) }
        } else if (existingCfg.monthStartDay == 26 && existingCfg.weeklyTransferDays == "26, 3, 11, 19") {
            // Upgrade legacy default Day 26 cycle to user's Day 27 cycle seamlessly
            existingCfg.copy(
                monthStartDay = 27,
                weeklyTransferDays = "27, 4, 12, 20"
            ).also { dao.upsertConfig(it) }
        } else {
            existingCfg
        }

        val currentCycle = BudgetCycle.forDate(LocalDate.now(), cfg.monthStartDay)
        val zoneId = ZoneId.systemDefault()

        val accountsByName = existingAccounts.associateBy { it.name.lowercase() }.toMutableMap()
        val isFreshAccountSeed = existingAccounts.isEmpty()

        if (isFreshAccountSeed) {
            val defaults = listOf(
                // Main Accounts (Bank starts at 0.0 because opening Monthly Salary tx funds it — prevents 34k double count!)
                AccountEntity(name = "Bank", iconKey = "bank", colorHex = 0xFF0B6B4F, initialBalance = 0.0, sortOrder = 0, isSpace = false),
                AccountEntity(name = "Telda", iconKey = "card", colorHex = 0xFF3E52A1, initialBalance = 0.0, sortOrder = 1, isSpace = false),
                AccountEntity(name = "Cash", iconKey = "cash", colorHex = 0xFFA64419, initialBalance = 0.0, sortOrder = 2, isSpace = false),
                // Telda Spaces (separate vaults)
                AccountEntity(name = "Rent Space", iconKey = "rent", colorHex = 0xFF3E52A1, initialBalance = 0.0, sortOrder = 10, isSpace = true, targetAmount = cfg.rentAmount),
                AccountEntity(name = "Savings Space", iconKey = "savings", colorHex = 0xFF7D3E8A, initialBalance = 0.0, sortOrder = 11, isSpace = true, targetAmount = cfg.savingsGoal)
            )
            defaults.forEach { acc ->
                val id = dao.insertAccount(acc)
                accountsByName[acc.name.lowercase()] = acc.copy(id = id)
            }

            // Fund current cycle via a real Salary income entry so Bank = 17,000 (not 34,000) & Insights income matches
            val bankId = accountsByName["bank"]?.id ?: 1L
            dao.insertTransaction(
                TransactionEntity(
                    timestampMillis = currentCycle.startMillis(zoneId),
                    title = "Monthly Salary",
                    categoryId = null,
                    accountId = bankId,
                    amount = cfg.monthlyIncome,
                    type = TxType.INCOME,
                    note = "Cycle opening salary (${currentCycle.formatLabel()})"
                )
            )
        } else {
            // Upgrade path for v1 databases: ensure Telda Spaces exist
            val hasAnySpace = existingAccounts.any { it.isSpace }
            if (!hasAnySpace) {
                val legacyVault = existingAccounts.firstOrNull {
                    it.name.equals("Savings Vault", ignoreCase = true) ||
                        it.name.equals("Savings Space", ignoreCase = true)
                }
                if (legacyVault != null) {
                    val upgraded = legacyVault.copy(
                        name = "Savings Space",
                        iconKey = "savings",
                        isSpace = true,
                        targetAmount = cfg.savingsGoal,
                        sortOrder = 11
                    )
                    dao.updateAccount(upgraded)
                    accountsByName[upgraded.name.lowercase()] = upgraded
                } else {
                    val sav = AccountEntity(
                        name = "Savings Space",
                        iconKey = "savings",
                        colorHex = 0xFF7D3E8A,
                        sortOrder = 11,
                        isSpace = true,
                        targetAmount = cfg.savingsGoal
                    )
                    val id = dao.insertAccount(sav)
                    accountsByName[sav.name.lowercase()] = sav.copy(id = id)
                }

                if (existingAccounts.none { it.name.equals("Rent Space", ignoreCase = true) }) {
                    val rentSp = AccountEntity(
                        name = "Rent Space",
                        iconKey = "rent",
                        colorHex = 0xFF3E52A1,
                        sortOrder = 10,
                        isSpace = true,
                        targetAmount = cfg.rentAmount
                    )
                    val id = dao.insertAccount(rentSp)
                    accountsByName[rentSp.name.lowercase()] = rentSp.copy(id = id)
                }
            }

            // Self-heal legacy 34,000 EGP double-counted salary bug:
            // Earlier versions seeded Bank.initialBalance = 17,000 AND an unpaid Monthly Salary (17,000) bill.
            val bank = accountsByName["bank"]
            if (bank != null && abs(bank.initialBalance - 17000.0) < 0.01) {
                val allAccs = dao.getAccountsOnce()
                val allTxs = dao.getTransactionsOnce()
                val hasSalaryIncomeOnBank = allTxs.any {
                    it.type == TxType.INCOME &&
                        it.accountId == bank.id &&
                        it.amount >= 15000.0
                }
                if (hasSalaryIncomeOnBank) {
                    // User already tapped Receive / logged salary on top of 17k initialBalance -> drop duplicate 17k seed
                    val updatedAccs = allAccs.map { if (it.id == bank.id) it.copy(initialBalance = 0.0) else it }
                    val newBal = BudgetRules.computeAccountBalances(updatedAccs, allTxs)[bank.id] ?: 0.0
                    if (newBal >= -0.01) {
                        val fixedBank = bank.copy(initialBalance = 0.0)
                        dao.updateAccount(fixedBank)
                        accountsByName["bank"] = fixedBank
                    }
                } else {
                    // Convert invisible 17k initialBalance into current cycle's Monthly Salary tx & mark bill Paid
                    val fixedBank = bank.copy(initialBalance = 0.0)
                    dao.updateAccount(fixedBank)
                    accountsByName["bank"] = fixedBank
                    dao.insertTransaction(
                        TransactionEntity(
                            timestampMillis = currentCycle.startMillis(zoneId),
                            title = "Monthly Salary",
                            categoryId = null,
                            accountId = bank.id,
                            amount = 17000.0,
                            type = TxType.INCOME,
                            note = "Cycle opening salary (${currentCycle.formatLabel()})"
                        )
                    )
                    dao.getPlannedPaymentsOnce()
                        .firstOrNull { it.type == TxType.INCOME && it.title.contains("Salary", ignoreCase = true) }
                        ?.let { salaryBill ->
                            if (salaryBill.lastPaidMonth != currentCycle.key) {
                                dao.updatePlannedPayment(salaryBill.copy(lastPaidMonth = currentCycle.key))
                            }
                        }
                }
            }
        }

        // Categories — Rebalanced 17,000 EGP plan (including 11L water, Household, and Cigarettes)
        val existingCategories = dao.getCategoriesOnce()
        val catsByName = existingCategories.associateBy { it.name.lowercase() }.toMutableMap()
        if (existingCategories.isEmpty()) {
            val defaults = listOf(
                // Pocket 3 - Weekly Telda Card (6,650 EGP/mo -> 1,662.5 EGP/wk)
                CategoryEntity(name = "Groceries", iconKey = "groceries", colorHex = 0xFF0B6B4F, monthlyBudget = 3300.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 0),
                CategoryEntity(name = "Dates", iconKey = "dates", colorHex = 0xFFB83146, monthlyBudget = 1850.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 1),
                CategoryEntity(name = "Solo Coffee & Takeout", iconKey = "coffee", colorHex = 0xFFA64419, monthlyBudget = 500.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 2),
                CategoryEntity(name = "Cigarettes", iconKey = "cigarettes", colorHex = 0xFF9C6500, monthlyBudget = 300.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 3),
                CategoryEntity(name = "Transport", iconKey = "transport", colorHex = 0xFF3E52A1, monthlyBudget = 700.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 4),
                // Pocket 2 - Bank Reserve (2,350 EGP/mo)
                CategoryEntity(name = "Bills & Fees", iconKey = "bills", colorHex = 0xFF7D3E8A, monthlyBudget = 1150.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 5),
                CategoryEntity(name = "Pets", iconKey = "pets", colorHex = 0xFF006874, monthlyBudget = 500.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 6, isFlexiblePot = true),
                CategoryEntity(name = "Household", iconKey = "household", colorHex = 0xFF546524, monthlyBudget = 300.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 7),
                CategoryEntity(name = "Personal", iconKey = "personal", colorHex = 0xFF3E52A1, monthlyBudget = 400.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 8),
                // Pocket 1 - Payday Day 1 (8,000 EGP/mo)
                CategoryEntity(name = "Rent", iconKey = "rent", colorHex = 0xFF3E52A1, monthlyBudget = 6000.0, pocketGroup = PocketGroup.POCKET_1, sortOrder = 9),
                CategoryEntity(name = "Savings", iconKey = "savings", colorHex = 0xFF7D3E8A, monthlyBudget = 2000.0, pocketGroup = PocketGroup.POCKET_1, sortOrder = 10),
                // Extra imported compatibility categories
                CategoryEntity(name = "Food & Drinks", iconKey = "food", colorHex = 0xFFA64419, monthlyBudget = 0.0, pocketGroup = PocketGroup.OTHER, sortOrder = 11),
                CategoryEntity(name = "Shopping", iconKey = "shopping", colorHex = 0xFF7D3E8A, monthlyBudget = 0.0, pocketGroup = PocketGroup.OTHER, sortOrder = 12),
                CategoryEntity(name = "Entertainment", iconKey = "entertainment", colorHex = 0xFF9C6500, monthlyBudget = 0.0, pocketGroup = PocketGroup.OTHER, sortOrder = 13),
                CategoryEntity(name = "Medical", iconKey = "medical", colorHex = 0xFFB83146, monthlyBudget = 0.0, pocketGroup = PocketGroup.OTHER, sortOrder = 14)
            )
            defaults.forEach { cat ->
                val id = dao.insertCategory(cat)
                catsByName[cat.name.lowercase()] = cat.copy(id = id)
            }
        } else {
            // Non-destructive upgrade for existing databases: add Household & Cigarettes and rebalance untouched default caps
            val hadHousehold = catsByName.containsKey("household")
            val hadCigarettes = catsByName.containsKey("cigarettes")
            if (!hadHousehold) {
                val household = CategoryEntity(
                    name = "Household",
                    iconKey = "household",
                    colorHex = 0xFF546524,
                    monthlyBudget = 300.0,
                    pocketGroup = PocketGroup.POCKET_2,
                    sortOrder = existingCategories.size
                )
                val id = dao.insertCategory(household)
                catsByName["household"] = household.copy(id = id)
            }
            if (!hadCigarettes) {
                val cigs = CategoryEntity(
                    name = "Cigarettes",
                    iconKey = "cigarettes",
                    colorHex = 0xFF9C6500,
                    monthlyBudget = 300.0,
                    pocketGroup = PocketGroup.POCKET_3,
                    sortOrder = existingCategories.size + 1
                )
                val id = dao.insertCategory(cigs)
                catsByName["cigarettes"] = cigs.copy(id = id)
            }
            if (!hadHousehold && !hadCigarettes) {
                val oldToNew = mapOf(
                    "groceries" to (2950.0 to 3300.0),
                    "dates" to (2000.0 to 1850.0),
                    "solo coffee & takeout" to (900.0 to 500.0),
                    "transport" to (800.0 to 700.0),
                    "bills & fees" to (1200.0 to 1150.0),
                    "personal" to (650.0 to 400.0)
                )
                oldToNew.forEach { (key, transition) ->
                    val cat = catsByName[key]
                    if (cat != null && abs(cat.monthlyBudget - transition.first) < 0.01) {
                        val updated = cat.copy(monthlyBudget = transition.second)
                        dao.updateCategory(updated)
                        catsByName[key] = updated
                    }
                }
            }
            val petsCat = catsByName["pets"]
            if (petsCat != null && !petsCat.isFlexiblePot) {
                val updated = petsCat.copy(isFlexiblePot = true)
                dao.updateCategory(updated)
                catsByName["pets"] = updated
            }
        }

        // Planned Payments
        val plannedCount = dao.getPlannedCount()
        if (plannedCount == 0) {
            val bankId = accountsByName["bank"]?.id ?: 1L
            val savingsSpaceId = accountsByName["savings space"]?.id ?: accountsByName["savings vault"]?.id ?: bankId
            val rentSpaceId = accountsByName["rent space"]?.id ?: bankId
            val planned = listOf(
                PlannedPaymentEntity(
                    title = "Monthly Salary",
                    amount = cfg.monthlyIncome,
                    categoryId = null,
                    accountId = bankId,
                    dayOfMonth = cfg.monthStartDay,
                    type = TxType.INCOME,
                    lastPaidMonth = if (isFreshAccountSeed) currentCycle.key else ""
                ),
                PlannedPaymentEntity(title = "Rent → Rent Space", amount = cfg.rentAmount, categoryId = catsByName["rent"]?.id, accountId = rentSpaceId, dayOfMonth = cfg.monthStartDay, type = TxType.TRANSFER),
                PlannedPaymentEntity(title = "Savings → Savings Space", amount = cfg.savingsGoal, categoryId = catsByName["savings"]?.id, accountId = savingsSpaceId, dayOfMonth = cfg.monthStartDay, type = TxType.TRANSFER),
                PlannedPaymentEntity(title = "Internet Bill", amount = 200.0, categoryId = catsByName["bills & fees"]?.id, accountId = bankId, dayOfMonth = 4, type = TxType.EXPENSE),
                PlannedPaymentEntity(title = "Electricity Top-up", amount = 550.0, categoryId = catsByName["bills & fees"]?.id, accountId = bankId, dayOfMonth = 4, type = TxType.EXPENSE),
                PlannedPaymentEntity(title = "AI Subscription (1 Plan)", amount = 258.0, categoryId = catsByName["bills & fees"]?.id, accountId = bankId, dayOfMonth = 6, type = TxType.EXPENSE)
                // Pets is NOT a bill: it's a flexible pay-as-you-go monthly pot (see Budget → Pets card)
            )
            planned.forEach { dao.insertPlannedPayment(it) }
        } else {
            dao.getPlannedPaymentsOnce().forEach { item ->
                // Pets moved from a fixed Day-15 bill to a flexible pay-as-you-go pot.
                // Removing the recurring bill never deletes past logged transactions.
                if (item.title.equals(LEGACY_PET_BILL_TITLE, ignoreCase = true)) {
                    dao.deletePlannedPayment(item)
                    return@forEach
                }
                var updated = item
                if (updated.title.equals("Electricity Top-up", ignoreCase = true) && updated.amount == 250.0 && updated.lastPaidMonth.isEmpty()) {
                    updated = updated.copy(amount = 550.0)
                }
                if (cfg.monthStartDay == 27 && updated.dayOfMonth == 26 &&
                    (updated.title.contains("Salary", true) || updated.title.contains("Rent", true) || updated.title.contains("Saving", true))
                ) {
                    updated = updated.copy(dayOfMonth = 27)
                }
                if (updated != item) dao.updatePlannedPayment(updated)
            }
        }

        // Groceries — Option A + 11L Bottled Water (Weekly Core) + Dish Soap/Sponges/Trash Bags/Tissues (Monthly Rotation)
        val existingGroceries = dao.getGroceryItemsOnce()
        if (existingGroceries.isEmpty()) {
            dao.insertGroceryItems(defaultGroceriesList())
        } else {
            // Upgrade existing grocery lists non-destructively
            val hasWater = existingGroceries.any { it.name.contains("Bottled Water", ignoreCase = true) || it.name.contains("11L", ignoreCase = true) }
            if (!hasWater) {
                dao.insertGroceryItem(
                    GroceryItemEntity(
                        name = "11L Bottled Water (2 jugs)",
                        store = "Local Kiosk / Market",
                        weekNumber = 0,
                        quantityLabel = "2 x 11L jugs",
                        unitPrice = 80.00,
                        sortOrder = 8
                    )
                )
            }
            val hasCleaning = existingGroceries.any { it.name.contains("Dish Soap", ignoreCase = true) }
            if (!hasCleaning) {
                dao.insertGroceryItem(
                    GroceryItemEntity(
                        name = "Dish Soap, Sponges, Trash Bags & Tissues",
                        store = "Carrefour",
                        weekNumber = 4,
                        quantityLabel = "Monthly essentials",
                        unitPrice = 190.00,
                        sortOrder = 45
                    )
                )
            }
        }

        // Seed Room Kitchen tables (20 recipes, 4-week meal plans, week notes) on existing installs
        seedKitchenTablesIfEmpty(dao)
    }

    fun defaultGroceriesList(): List<GroceryItemEntity> = listOf(
        GroceryItemEntity(name = "Chicken Breast / Baneh", store = "Local Farargy", weekNumber = 0, quantityLabel = "0.75 kg", unitPrice = 146.25, sortOrder = 0),
        GroceryItemEntity(name = "Chicken Thighs / Drumsticks", store = "Local Farargy", weekNumber = 0, quantityLabel = "0.75 kg", unitPrice = 63.75, sortOrder = 1),
        GroceryItemEntity(name = "Potatoes + Tomatoes + Cucumbers + Onions", store = "Local Khodary", weekNumber = 0, quantityLabel = "3.5 kg mix", unitPrice = 73.50, sortOrder = 2),
        GroceryItemEntity(name = "Juhayna Full Cream Milk", store = "Carrefour", weekNumber = 0, quantityLabel = "1 Liter", unitPrice = 53.50, sortOrder = 3),
        GroceryItemEntity(name = "Domty Feta Cheese", store = "Carrefour", weekNumber = 0, quantityLabel = "500g tub", unitPrice = 48.99, sortOrder = 4),
        GroceryItemEntity(name = "Sunshine Shredded Tuna", store = "Carrefour", weekNumber = 0, quantityLabel = "185g can", unitPrice = 45.99, sortOrder = 5),
        GroceryItemEntity(name = "Basma Frozen Mixed Veggies", store = "Carrefour", weekNumber = 0, quantityLabel = "400g pack", unitPrice = 22.00, sortOrder = 6),
        GroceryItemEntity(name = "Shami Bread (2 x 4-packs)", store = "Spinneys / Bakery", weekNumber = 0, quantityLabel = "8 loaves", unitPrice = 33.90, sortOrder = 7),
        GroceryItemEntity(name = "11L Bottled Water (2 jugs)", store = "Local Kiosk / Market", weekNumber = 0, quantityLabel = "2 x 11L jugs", unitPrice = 80.00, sortOrder = 8),

        GroceryItemEntity(name = "Royal Red Eggs (30 pcs — 2 wks)", store = "Carrefour", weekNumber = 1, quantityLabel = "1 carton", unitPrice = 145.99, sortOrder = 10),
        GroceryItemEntity(name = "Al Doha Egyptian Rice", store = "Carrefour", weekNumber = 1, quantityLabel = "1 kg", unitPrice = 34.99, sortOrder = 11),
        GroceryItemEntity(name = "Harvest Plain Foul (2 cans)", store = "Carrefour", weekNumber = 1, quantityLabel = "2 x 400g", unitPrice = 37.98, sortOrder = 12),
        GroceryItemEntity(name = "Harvest Tomato Paste", store = "Carrefour", weekNumber = 1, quantityLabel = "320g jar", unitPrice = 27.99, sortOrder = 13),

        GroceryItemEntity(name = "Juhayna Natural Yogurt (12-pack)", store = "Carrefour", weekNumber = 2, quantityLabel = "12 x 105g", unitPrice = 82.99, sortOrder = 20),
        GroceryItemEntity(name = "Helwa Mixed Cooking Oil", store = "Carrefour", weekNumber = 2, quantityLabel = "700 ml", unitPrice = 73.99, sortOrder = 21),
        GroceryItemEntity(name = "Al Doha Egyptian Rice", store = "Carrefour", weekNumber = 2, quantityLabel = "1 kg", unitPrice = 34.99, sortOrder = 22),
        GroceryItemEntity(name = "El Maleka Pasta (2 packs)", store = "Carrefour", weekNumber = 2, quantityLabel = "2 x 400g", unitPrice = 31.00, sortOrder = 23),
        GroceryItemEntity(name = "Harvest Plain Foul", store = "Carrefour", weekNumber = 2, quantityLabel = "400g can", unitPrice = 18.99, sortOrder = 24),

        GroceryItemEntity(name = "Royal Red Eggs (30 pcs — 2 wks)", store = "Carrefour", weekNumber = 3, quantityLabel = "1 carton", unitPrice = 145.99, sortOrder = 30),
        GroceryItemEntity(name = "Harvest Plain Foul (2 cans)", store = "Carrefour", weekNumber = 3, quantityLabel = "2 x 400g", unitPrice = 37.98, sortOrder = 31),
        GroceryItemEntity(name = "El Maleka Pasta (2 packs)", store = "Carrefour", weekNumber = 3, quantityLabel = "2 x 400g", unitPrice = 31.00, sortOrder = 32),
        GroceryItemEntity(name = "Harvest Tomato Paste", store = "Carrefour", weekNumber = 3, quantityLabel = "320g jar", unitPrice = 27.99, sortOrder = 33),

        GroceryItemEntity(name = "Lino Rolled Oats", store = "Carrefour", weekNumber = 4, quantityLabel = "500g pack", unitPrice = 79.99, sortOrder = 40),
        GroceryItemEntity(name = "Spices, Garlic Powder, Paprika & Lemon", store = "Local Attar", weekNumber = 4, quantityLabel = "Monthly top-up", unitPrice = 80.00, sortOrder = 41),
        GroceryItemEntity(name = "Al Doha Egyptian Rice", store = "Carrefour", weekNumber = 4, quantityLabel = "1 kg", unitPrice = 34.99, sortOrder = 42),
        GroceryItemEntity(name = "Harvest Plain Foul", store = "Carrefour", weekNumber = 4, quantityLabel = "400g can", unitPrice = 18.99, sortOrder = 43),
        GroceryItemEntity(name = "El Maleka Pasta", store = "Carrefour", weekNumber = 4, quantityLabel = "400g pack", unitPrice = 15.50, sortOrder = 44),
        GroceryItemEntity(name = "Dish Soap, Sponges, Trash Bags & Tissues", store = "Carrefour", weekNumber = 4, quantityLabel = "Monthly essentials", unitPrice = 190.00, sortOrder = 45)
    )

    fun weeklyGrocerySplitNotesForWeek(week: Int): List<Pair<String, String>> = when (week.coerceIn(1, 4)) {
        1 -> listOf(
            "Breakfasts (7 days)" to "12 eggs from your 30-pack (4 egg days) · 2 cans foul (3 foul days) · 8 Shami loaves, 500g feta & 1L milk. Zero oats in Week 1!",
            "Main Meals (7 days)" to "0.75 kg baneh (3 × 250g) · 0.75 kg thighs/drumsticks (350g + 400g) · 1 can tuna (1 tuna bowl) · 1 kg rice + tomato paste.",
            "Dinners & Sides" to "3.5 kg potato/tomato/cucumber/onion mix, Domty feta toasties & salads, warm garlic rice & eggs (no yogurt or pasta needed in Wk 1).",
            "Hydration" to "2 × 11L water jugs (80 EGP)."
        )
        2 -> listOf(
            "Breakfasts (7 days)" to "Remaining eggs from Wk 1's 30-pack (4 egg days) · 1 can foul (3 foul days) · 1L milk, feta & 8 Shami loaves. Zero oats in Week 2!",
            "Main Meals (7 days)" to "0.75 kg baneh + 0.75 kg thighs/drumsticks (yogurt-marinated!) · 1 can tuna with Wk 2 pasta · 2nd pasta meal with tomato paste & eggs.",
            "Dinners & Sides" to "Wk 2's Juhayna Yogurt 12-pack unlocks Chilled Yogurt & Cucumber Bowls + yogurt sauces, plus feta toasties & golden wedges.",
            "Pantry Restock & Water" to "700 ml Helwa cooking oil + 2 × 11L water jugs."
        )
        3 -> listOf(
            "Breakfasts (7 days)" to "Fresh 30-egg carton (4 egg days) · 2 cans foul (3 foul days) · 1L milk, feta & 8 Shami loaves. Zero oats in Week 3!",
            "Main Meals (7 days)" to "0.75 kg baneh + 0.75 kg thighs/drumsticks (dry-spiced) · 1 can tuna + Wk 3 pasta · tomato-garlic pasta with eggs · carryover rice.",
            "Dinners & Sides" to "Feta toasties, crisp salad plates, warm rice & eggs, and golden air-fryer wedges (no yogurt needed).",
            "Hydration" to "2 × 11L water jugs (80 EGP)."
        )
        else -> listOf(
            "Breakfasts (7 days)" to "Wk 4's Lino Rolled Oats + 1L milk (3 creamy oat mornings!) · remaining eggs from Wk 3 (2 days) · 1 can foul (2 days).",
            "Main Meals (7 days)" to "0.75 kg baneh + 0.75 kg thighs/drumsticks · 1 can tuna with Wk 4 pasta · fresh 1 kg rice + tomato-spiced rice & eggs.",
            "Dinners & Sides" to "Domty feta toasties, crisp salads, warm garlic rice & eggs, and golden potato wedges.",
            "Monthly Restock & Water" to "Spices & lemon top-up · Carrefour dish soap, sponges, trash bags & tissues · 2 × 11L water jugs."
        )
    }

    val weeklyGrocerySplitNotes: List<Pair<String, String>>
        get() = weeklyGrocerySplitNotesForWeek(1)

    /**
     * Week-specific 7-day menus (Weeks 1–4) strictly locked to what is actually in each week's grocery basket:
     * - Week 1: NO oats, NO yogurt, NO pasta, max 1 tuna meal.
     * - Week 2: Uses Wk 2 yogurt + pasta, NO oats, max 1 tuna meal.
     * - Week 3: Uses Wk 3 pasta + fresh eggs/foul/tomato paste, NO oats, NO yogurt, max 1 tuna meal.
     * - Week 4: Unlocks Wk 4 Lino Rolled Oats for breakfast + pasta/rice, NO yogurt, max 1 tuna meal.
     */
    fun mealPlanForWeek(week: Int): List<MealDayPlan> = when (week.coerceIn(1, 4)) {
        1 -> listOf(
            MealDayPlan(
                day = "Friday",
                breakfast = "Warm Spiced Foul Bowl + Crisp Salad",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "Loaded Tuna, Egg & Feta Power Bowl (1 can tuna)",
                lunchRecipeId = "tuna_egg_salad_bowl",
                dinner = "Crispy Feta & Tomato Toastie (or Date Night Out!)",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Air Fryer",
                tip = "Only 1 tuna meal this week—matches your single 185g can in Weekly Core."
            ),
            MealDayPlan(
                day = "Saturday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Crispy Spiced Air-Fryer Drumsticks + Veggie Rice",
                lunchRecipeId = "crispy_drumsticks",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Score drumsticks twice so they crisp fast @ 190°C in 22–24 min; cook 2 cups of rice so leftovers are ready."
            ),
            MealDayPlan(
                day = "Sunday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "One-Pot Spiced Veggie Rice + 250g Baneh",
                lunchRecipeId = "rice_cooker_veggie_rice",
                dinner = "Golden Air-Fryer Potato Wedges + Crisp Salad",
                dinnerRecipeId = "air_fryer_wedges",
                appliances = "Air Fryer + Rice Cooker",
                tip = "Cook 6 air-fryer eggs @ 130°C (12–14 min) so you have ready-peeled eggs for Monday's dinner bowl."
            ),
            MealDayPlan(
                day = "Monday",
                breakfast = "Warm Spiced Foul Bowl + Shami",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "Crispy Garlic-Paprika Chicken Thighs + Veggie Rice",
                lunchRecipeId = "crispy_spiced_thighs",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Zero yogurt needed—pat chicken thighs dry and rub with oil & spices for crisp skin."
            ),
            MealDayPlan(
                day = "Tuesday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Garlic-Paprika Baneh Strips + Golden Potato Wedges",
                lunchRecipeId = "garlic_paprika_baneh",
                dinner = "Crispy Air-Fryer Feta & Tomato Shami Toastie",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Air Fryer",
                tip = "Air-fry wedges @ 200°C for 18 min first, then baneh strips @ 190°C for 12 min."
            ),
            MealDayPlan(
                day = "Wednesday",
                breakfast = "Warm Spiced Foul & Crisp Salad Bowl",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "One-Pot Tomato-Spiced Rice & Jammy Eggs",
                lunchRecipeId = "rice_cooker_tomato_rice_eggs",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "Uses Week 1's rice, tomato paste, frozen veggies & eggs—no pasta needed in Week 1."
            ),
            MealDayPlan(
                day = "Thursday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "Crispy Spiced Baneh Shawarma Wraps",
                lunchRecipeId = "air_fryer_spiced_shawarma",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Air Fryer + Microwave",
                tip = "Uses your final 250g baneh + mashed feta inside toasted Shami wraps before Week 2's shop."
            )
        )
        2 -> listOf(
            MealDayPlan(
                day = "Friday",
                breakfast = "Warm Spiced Foul Bowl + Crisp Salad",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "One-Pot Tomato-Garlic Pasta, Feta & Eggs",
                lunchRecipeId = "rice_cooker_tomato_pasta_eggs",
                dinner = "Crispy Feta & Tomato Toastie (or Date Night Out!)",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "Week 2's pasta + Wk 1's tomato paste jar—saving your 1 can of tuna for Wednesday's pasta!"
            ),
            MealDayPlan(
                day = "Saturday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Crispy Spiced Air-Fryer Drumsticks + Veggie Rice",
                lunchRecipeId = "crispy_drumsticks",
                dinner = "Chilled Yogurt, Cucumber & Toasted Shami Bowl",
                dinnerRecipeId = "yogurt_cucumber_bowl",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Week 2's Juhayna Yogurt 12-pack is fresh—enjoy cooling yogurt bowls all week."
            ),
            MealDayPlan(
                day = "Sunday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "One-Pot Spiced Veggie Rice + 250g Baneh",
                lunchRecipeId = "rice_cooker_veggie_rice",
                dinner = "Golden Air-Fryer Potato Wedges + Yogurt Dip",
                dinnerRecipeId = "air_fryer_wedges",
                appliances = "Air Fryer + Rice Cooker",
                tip = "Whisk 1 cup Wk 2 yogurt with garlic powder & salt for a quick wedges dip."
            ),
            MealDayPlan(
                day = "Monday",
                breakfast = "Warm Spiced Foul Bowl + Shami",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "Crispy Yogurt-Spiced Chicken Thighs + Veggie Rice",
                lunchRecipeId = "crispy_yogurt_thighs",
                dinner = "Chilled Yogurt, Cucumber & Toasted Shami Bowl",
                dinnerRecipeId = "yogurt_cucumber_bowl",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Yogurt-marinated thighs stay juicy at 190°C in the air fryer."
            ),
            MealDayPlan(
                day = "Tuesday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Garlic-Paprika Baneh Strips + Golden Potato Wedges",
                lunchRecipeId = "garlic_paprika_baneh",
                dinner = "Crispy Air-Fryer Feta & Tomato Shami Toastie",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Air Fryer",
                tip = "Air-fry wedges @ 200°C first, then baneh strips @ 190°C for 12 min."
            ),
            MealDayPlan(
                day = "Wednesday",
                breakfast = "Warm Spiced Foul & Crisp Salad Bowl",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "One-Pot Rice Cooker Tuna & Tomato Pasta (1 can tuna)",
                lunchRecipeId = "rice_cooker_tuna_pasta",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "Save 2 tbsp starchy pasta water so the tomato paste & tuna turn glossy."
            ),
            MealDayPlan(
                day = "Thursday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "Crispy Air-Fryer Chicken Shawarma Wraps (Yogurt Sauce)",
                lunchRecipeId = "air_fryer_shawarma_wraps",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Air Fryer + Microwave",
                tip = "Toast the rolled Shami wrap 2 min in the air fryer to seal it crispy."
            )
        )
        3 -> listOf(
            MealDayPlan(
                day = "Friday",
                breakfast = "Warm Spiced Foul Bowl + Crisp Salad",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "One-Pot Tomato-Garlic Pasta, Feta & Eggs",
                lunchRecipeId = "rice_cooker_tomato_pasta_eggs",
                dinner = "Crispy Feta & Tomato Toastie (or Date Night Out!)",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "Fresh Wk 3 eggs, pasta & tomato paste—saving your 1 tuna can for Wednesday."
            ),
            MealDayPlan(
                day = "Saturday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Crispy Spiced Air-Fryer Drumsticks + Veggie Rice",
                lunchRecipeId = "crispy_drumsticks",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Score drumsticks twice so they crisp fast @ 190°C in 22–24 min."
            ),
            MealDayPlan(
                day = "Sunday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "One-Pot Spiced Veggie Rice + 250g Baneh",
                lunchRecipeId = "rice_cooker_veggie_rice",
                dinner = "Golden Air-Fryer Potato Wedges + Crisp Salad",
                dinnerRecipeId = "air_fryer_wedges",
                appliances = "Air Fryer + Rice Cooker",
                tip = "Uses leftover Wk 2 rice so nothing sits unused in the cupboard."
            ),
            MealDayPlan(
                day = "Monday",
                breakfast = "Warm Spiced Foul Bowl + Shami",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "Crispy Garlic-Paprika Chicken Thighs + Veggie Rice",
                lunchRecipeId = "crispy_spiced_thighs",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Cook 2 cups of veggie rice so dinner's garlic-herb rice bowl takes 90 seconds."
            ),
            MealDayPlan(
                day = "Tuesday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Garlic-Paprika Baneh Strips + Golden Potato Wedges",
                lunchRecipeId = "garlic_paprika_baneh",
                dinner = "Crispy Air-Fryer Feta & Tomato Shami Toastie",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Air Fryer",
                tip = "Air-fry wedges @ 200°C first, then baneh strips @ 190°C for 12 min."
            ),
            MealDayPlan(
                day = "Wednesday",
                breakfast = "Warm Spiced Foul & Crisp Salad Bowl",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "One-Pot Rice Cooker Tuna & Tomato Pasta (1 can tuna)",
                lunchRecipeId = "rice_cooker_tuna_pasta",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "1 can of tuna + Wk 3 El Maleka pasta + fresh Wk 3 tomato paste."
            ),
            MealDayPlan(
                day = "Thursday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "Crispy Spiced Baneh Shawarma Wraps",
                lunchRecipeId = "air_fryer_spiced_shawarma",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Air Fryer + Microwave",
                tip = "Toast the rolled Shami wrap 2 min in the air fryer to seal it crispy."
            )
        )
        else -> listOf(
            MealDayPlan(
                day = "Friday",
                breakfast = "2-Min Microwave Creamy Milk Oats",
                breakfastRecipeId = "microwave_oats",
                lunch = "One-Pot Tomato-Spiced Rice & Jammy Eggs",
                lunchRecipeId = "rice_cooker_tomato_rice_eggs",
                dinner = "Crispy Feta & Tomato Toastie (or Date Night Out!)",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "Week 4's Lino Rolled Oats are in your basket—creamy milk oats unlock this week!"
            ),
            MealDayPlan(
                day = "Saturday",
                breakfast = "90-Sec Fluffy Microwave Feta Eggs + Shami",
                breakfastRecipeId = "microwave_fluffy_eggs",
                lunch = "Crispy Spiced Air-Fryer Drumsticks + Veggie Rice",
                lunchRecipeId = "crispy_drumsticks",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Fresh Wk 4 spices & lemon make the drumsticks pop."
            ),
            MealDayPlan(
                day = "Sunday",
                breakfast = "2-Min Microwave Creamy Milk Oats",
                breakfastRecipeId = "microwave_oats",
                lunch = "One-Pot Spiced Veggie Rice + 250g Baneh",
                lunchRecipeId = "rice_cooker_veggie_rice",
                dinner = "Golden Air-Fryer Potato Wedges + Crisp Salad",
                dinnerRecipeId = "air_fryer_wedges",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Use a deep bowl for oats so the milk never boils over."
            ),
            MealDayPlan(
                day = "Monday",
                breakfast = "Warm Spiced Foul Bowl + Shami",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "Crispy Garlic-Paprika Chicken Thighs + Veggie Rice",
                lunchRecipeId = "crispy_spiced_thighs",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Microwave + Air Fryer + Rice Cooker",
                tip = "Cook 2 cups of veggie rice at lunch for tonight's 90-second dinner bowl."
            ),
            MealDayPlan(
                day = "Tuesday",
                breakfast = "2-Min Microwave Creamy Milk Oats",
                breakfastRecipeId = "microwave_oats",
                lunch = "Garlic-Paprika Baneh Strips + Golden Potato Wedges",
                lunchRecipeId = "garlic_paprika_baneh",
                dinner = "Crispy Air-Fryer Feta & Tomato Shami Toastie",
                dinnerRecipeId = "air_fryer_feta_toastie",
                appliances = "Microwave + Air Fryer",
                tip = "Air-fry wedges @ 200°C first, then baneh strips @ 190°C for 12 min."
            ),
            MealDayPlan(
                day = "Wednesday",
                breakfast = "Warm Spiced Foul & Crisp Salad Bowl",
                breakfastRecipeId = "microwave_foul_bowl",
                lunch = "One-Pot Rice Cooker Tuna & Tomato Pasta (1 can tuna)",
                lunchRecipeId = "rice_cooker_tuna_pasta",
                dinner = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
                dinnerRecipeId = "feta_shami_salad_plate",
                appliances = "Microwave + Rice Cooker + Air Fryer",
                tip = "Uses Wk 4's single pasta pack + your 1 can of tuna + Wk 3's tomato paste."
            ),
            MealDayPlan(
                day = "Thursday",
                breakfast = "Air-Fryer 'Boiled' Eggs (3) + Feta & Shami",
                breakfastRecipeId = "air_fryer_boiled_eggs",
                lunch = "Crispy Spiced Baneh Shawarma Wraps",
                lunchRecipeId = "air_fryer_spiced_shawarma",
                dinner = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
                dinnerRecipeId = "garlic_butter_rice_eggs",
                appliances = "Air Fryer + Microwave",
                tip = "Clean out remaining veggies & baneh before your next cycle starts on Day 27."
            )
        )
    }

    val mealPlan: List<MealDayPlan> get() = mealPlanForWeek(1)
}
