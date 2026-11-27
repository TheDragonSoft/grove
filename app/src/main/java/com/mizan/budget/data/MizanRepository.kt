package com.mizan.budget.data

import androidx.room.withTransaction
import com.mizan.budget.data.csv.CsvEngine
import com.mizan.budget.data.csv.CsvFileKind
import com.mizan.budget.data.csv.ParsedBudgetCategory
import com.mizan.budget.data.local.*
import com.mizan.budget.data.onboarding.*
import com.mizan.budget.ui.theme.formatMoney
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

data class ImportSummary(
    val kind: CsvFileKind,
    val format: String,
    val importedCount: Int,
    val duplicateCount: Int = 0,
    val skippedCount: Int = 0,
    val message: String = ""
)

class MizanRepository(
    private val dao: MizanDao,
    private val db: MizanDatabase? = null
) {
    val config: Flow<BudgetConfigEntity?> = dao.observeConfig()
    val accounts: Flow<List<AccountEntity>> = dao.observeAccounts()
    val categories: Flow<List<CategoryEntity>> = dao.observeCategories()
    val transactions: Flow<List<TransactionEntity>> = dao.observeTransactions()
    val plannedPayments: Flow<List<PlannedPaymentEntity>> = dao.observePlannedPayments()
    val groceryItems: Flow<List<GroceryItemEntity>> = dao.observeGroceryItems()

    fun observeRecipes(): Flow<List<RecipeEntity>> = dao.observeRecipes()
    fun observeMealPlanDays(): Flow<List<MealPlanDayEntity>> = dao.observeMealPlanDays()
    fun observeKitchenWeekNotes(): Flow<List<KitchenWeekNoteEntity>> = dao.observeKitchenWeekNotes()

    suspend fun ensureSeeded() {
        DefaultSeedData.seedIfNeeded(dao)
    }

    suspend fun saveConfig(config: BudgetConfigEntity) = dao.upsertConfig(config)

    private suspend fun getAccountAndBalance(accountId: Long): Pair<AccountEntity?, Double> {
        val accs = dao.getAccountsOnce()
        val txs = dao.getTransactionsOnce()
        val balances = BudgetRules.computeAccountBalances(accs, txs)
        val acc = accs.firstOrNull { it.id == accountId }
        return acc to (balances[accountId] ?: 0.0)
    }

    suspend fun addOrUpdateTransaction(tx: TransactionEntity): Pair<Boolean, String> {
        if (!tx.amount.isFinite() || tx.amount <= 0.0) {
            return false to "Amount must be greater than 0"
        }
        if (tx.type == TxType.TRANSFER && (tx.toAccountId == null || tx.toAccountId == tx.accountId)) {
            return false to "Choose two different accounts for a transfer"
        }

        val accs = dao.getAccountsOnce()
        val txs = dao.getTransactionsOnce()
        val existing = if (tx.id != 0L) txs.firstOrNull { it.id == tx.id } else null
        val simulated = if (existing == null) {
            txs + tx
        } else {
            txs.map { if (it.id == tx.id) tx else it }
        }
        val affected = buildSet {
            add(tx.accountId)
            tx.toAccountId?.let { add(it) }
            if (existing != null) {
                add(existing.accountId)
                existing.toAccountId?.let { add(it) }
            }
        }
        val err = BudgetRules.validateLedgerMutation(accs, simulated, affected)
        if (err != null) return false to err

        if (tx.id == 0L) dao.insertTransaction(tx) else dao.updateTransaction(tx)
        return true to (if (tx.id == 0L) "Transaction saved" else "Transaction updated")
    }

    suspend fun deleteTransaction(tx: TransactionEntity): Pair<Boolean, String> {
        val accs = dao.getAccountsOnce()
        val txs = dao.getTransactionsOnce()
        val simulated = txs.filterNot { it.id == tx.id }
        val affected = buildSet {
            add(tx.accountId)
            tx.toAccountId?.let { add(it) }
        }
        val err = BudgetRules.validateLedgerMutation(accs, simulated, affected)
        if (err != null) return false to err

        dao.deleteTransaction(tx)
        return true to "Transaction deleted"
    }

    suspend fun setAccountBalanceTo(account: AccountEntity, desiredBalance: Double): Pair<Boolean, String> {
        if (!desiredBalance.isFinite() || desiredBalance < 0.0) {
            return false to "Balance cannot be negative"
        }
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        val (_, currentBal) = getAccountAndBalance(account.id)
        val delta = desiredBalance - currentBal
        dao.updateAccount(account.copy(initialBalance = account.initialBalance + delta))
        return true to "${account.name} balance synced to ${formatMoney(desiredBalance, cfg.currency, sym)}"
    }

    suspend fun updateSpaceTarget(space: AccountEntity, newTarget: Double) {
        dao.updateAccount(space.copy(targetAmount = newTarget.coerceAtLeast(0.0)))
    }

    suspend fun addAccount(account: AccountEntity) = dao.insertAccount(account)

    suspend fun updateAccount(account: AccountEntity) = dao.updateAccount(account)

    suspend fun addCategory(category: CategoryEntity) = dao.insertCategory(category)

    suspend fun updateCategory(category: CategoryEntity) = dao.updateCategory(category)

    suspend fun deleteCategory(category: CategoryEntity) = dao.deleteCategory(category)

    suspend fun addPlannedPayment(item: PlannedPaymentEntity) = dao.insertPlannedPayment(item)

    suspend fun updatePlannedPayment(item: PlannedPaymentEntity) = dao.updatePlannedPayment(item)

    suspend fun deletePlannedPayment(item: PlannedPaymentEntity) = dao.deletePlannedPayment(item)

    suspend fun transferBetweenAccounts(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        title: String,
        note: String = ""
    ): Pair<Boolean, String> {
        if (fromAccountId == toAccountId) return false to "Choose two different accounts"
        val (srcAcc, srcBal) = getAccountAndBalance(fromAccountId)
        if (srcAcc == null) return false to "Source account not found"
        val err = BudgetRules.validateOutgoingAmount(srcAcc.name, srcBal, amount)
        if (err != null) return false to err

        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        dao.insertTransaction(
            TransactionEntity(
                timestampMillis = System.currentTimeMillis(),
                title = title.ifBlank { "Space Transfer" },
                categoryId = null,
                accountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                type = TxType.TRANSFER,
                note = note,
                currency = cfg.currency
            )
        )
        return true to "Moved ${formatMoney(amount, cfg.currency, sym)}"
    }

    suspend fun createSpace(
        name: String,
        targetAmount: Double,
        colorHex: Long,
        iconKey: String = "savings"
    ) {
        if (name.isBlank()) return
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val count = dao.getAccountsOnce().size
        dao.insertAccount(
            AccountEntity(
                name = name.trim(),
                iconKey = iconKey,
                colorHex = colorHex,
                initialBalance = 0.0,
                currency = cfg.currency,
                sortOrder = 10 + count,
                isSpace = true,
                targetAmount = targetAmount.coerceAtLeast(0.0)
            )
        )
    }

    suspend fun executePaydaySplit(
        fromAccountId: Long,
        rentAmount: Double,
        savingsAmount: Double,
        cycleLabel: String,
        cycleKey: String = ""
    ): Pair<Boolean, String> {
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        val totalNeeded = rentAmount.coerceAtLeast(0.0) + savingsAmount.coerceAtLeast(0.0)
        if (totalNeeded <= 0.0) return false to "Enter an amount above ${formatMoney(0.0, cfg.currency, sym)}"

        val (srcAcc, srcBal) = getAccountAndBalance(fromAccountId)
        if (srcAcc == null) return false to "Source account not found"
        val err = BudgetRules.validateOutgoingAmount(srcAcc.name, srcBal, totalNeeded)
        if (err != null) return false to err

        var allAccounts = dao.getAccountsOnce()
        var rentSpace = allAccounts.firstOrNull { it.isSpace && it.name.contains("Rent", ignoreCase = true) }
        if (rentSpace == null && rentAmount > 0.0) {
            val id = dao.insertAccount(
                AccountEntity(
                    name = "Rent Space",
                    iconKey = "rent",
                    colorHex = 0xFF38BDF8,
                    currency = cfg.currency,
                    sortOrder = 10,
                    isSpace = true,
                    targetAmount = rentAmount
                )
            )
            allAccounts = dao.getAccountsOnce()
            rentSpace = allAccounts.firstOrNull { it.id == id }
        }
        var savingsSpace = allAccounts.firstOrNull { it.isSpace && it.name.contains("Saving", ignoreCase = true) }
        if (savingsSpace == null && savingsAmount > 0.0) {
            val id = dao.insertAccount(
                AccountEntity(
                    name = "Savings Space",
                    iconKey = "savings",
                    colorHex = 0xFF10B981,
                    currency = cfg.currency,
                    sortOrder = 11,
                    isSpace = true,
                    targetAmount = savingsAmount
                )
            )
            allAccounts = dao.getAccountsOnce()
            savingsSpace = allAccounts.firstOrNull { it.id == id }
        }

        val txs = mutableListOf<TransactionEntity>()
        val now = System.currentTimeMillis()
        if (rentSpace != null && rentAmount > 0.0 && rentSpace.id != fromAccountId) {
            txs.add(
                TransactionEntity(
                    timestampMillis = now,
                    title = "Payday → ${rentSpace.name}",
                    categoryId = null,
                    accountId = fromAccountId,
                    toAccountId = rentSpace.id,
                    amount = rentAmount,
                    type = TxType.TRANSFER,
                    note = "Cycle: $cycleLabel",
                    currency = cfg.currency
                )
            )
        }
        if (savingsSpace != null && savingsAmount > 0.0 && savingsSpace.id != fromAccountId) {
            txs.add(
                TransactionEntity(
                    timestampMillis = now + 1,
                    title = "Payday → ${savingsSpace.name}",
                    categoryId = null,
                    accountId = fromAccountId,
                    toAccountId = savingsSpace.id,
                    amount = savingsAmount,
                    type = TxType.TRANSFER,
                    note = "Cycle: $cycleLabel",
                    currency = cfg.currency
                )
            )
        }
        if (txs.isEmpty()) return false to "No spaces configured to fund"
        dao.insertTransactions(txs)

        // Keep Planned Bills in sync so Rent/Savings Space bills don't remain unpaid & double-charge!
        if (cycleKey.isNotEmpty()) {
            dao.getPlannedPaymentsOnce().forEach { bill ->
                if (bill.type == TxType.TRANSFER) {
                    val isRentBill = rentAmount > 0.0 && bill.title.contains("Rent", ignoreCase = true)
                    val isSavBill = savingsAmount > 0.0 && bill.title.contains("Saving", ignoreCase = true)
                    if ((isRentBill || isSavBill) && bill.lastPaidMonth != cycleKey) {
                        dao.updatePlannedPayment(bill.copy(lastPaidMonth = cycleKey))
                    }
                }
            }
        }
        return true to "Set aside ${formatMoney(rentAmount, cfg.currency, sym)} for Rent & ${formatMoney(savingsAmount, cfg.currency, sym)} for Savings"
    }

    suspend fun payPlannedPaymentNow(
        item: PlannedPaymentEntity,
        currentCycleKey: String,
        overrideAmount: Double? = null,
        overrideAccountId: Long? = null
    ): Pair<Boolean, String> {
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        val allAccounts = dao.getAccountsOnce()
        val txs = dao.getTransactionsOnce()
        val balances = BudgetRules.computeAccountBalances(allAccounts, txs)
        val actualAmount = overrideAmount?.takeIf { it.isFinite() && it > 0.0 } ?: item.amount

        val bank = allAccounts.firstOrNull { !it.isSpace && it.iconKey.equals("bank", ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace && it.name.equals("Bank", ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace }
            ?: allAccounts.firstOrNull()
        val fromId = if (item.type == TxType.TRANSFER) {
            overrideAccountId ?: bank?.id ?: item.accountId
        } else {
            overrideAccountId ?: item.accountId
        }
        val toId = if (item.type == TxType.TRANSFER) item.accountId else null

        if (item.type == TxType.TRANSFER && fromId == toId) {
            return false to "Choose a different source wallet for this transfer"
        }

        if (item.type == TxType.EXPENSE || item.type == TxType.TRANSFER) {
            val srcAcc = allAccounts.firstOrNull { it.id == fromId }
            val srcBal = balances[fromId] ?: 0.0
            val err = BudgetRules.validateOutgoingAmount(srcAcc?.name ?: "Account", srcBal, actualAmount)
            if (err != null) return false to err
        }

        dao.insertTransaction(
            TransactionEntity(
                timestampMillis = System.currentTimeMillis(),
                title = item.title,
                categoryId = item.categoryId,
                accountId = fromId,
                toAccountId = toId,
                amount = actualAmount,
                type = item.type,
                note = "Planned payment ($currentCycleKey)",
                currency = cfg.currency
            )
        )
        dao.updatePlannedPayment(item.copy(lastPaidMonth = currentCycleKey))
        return true to "Logged ${item.title} (${formatMoney(actualAmount, cfg.currency, sym)})"
    }

    suspend fun logWeeklyTransfer(
        amount: Double,
        weekLabel: String,
        fromAccountId: Long? = null,
        toAccountId: Long? = null
    ): Pair<Boolean, String> {
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        val cardName = cfg.weeklyCardName.trim().ifBlank { "Telda" }
        val allAccounts = dao.getAccountsOnce()
        val txs = dao.getTransactionsOnce()
        val balances = BudgetRules.computeAccountBalances(allAccounts, txs)

        val bank = fromAccountId?.let { id -> allAccounts.firstOrNull { it.id == id } }
            ?: allAccounts.firstOrNull { !it.isSpace && it.iconKey.equals("bank", ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace && it.name.equals("Bank", ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace }
            ?: return false to "Bank account not found"
        val card = toAccountId?.let { id -> allAccounts.firstOrNull { it.id == id } }
            ?: allAccounts.firstOrNull {
                !it.isSpace && (it.name.equals(cardName, ignoreCase = true) || it.name.contains(cardName, ignoreCase = true))
            } ?: allAccounts.firstOrNull {
                !it.isSpace && (it.name.equals("Telda", ignoreCase = true) || it.name.contains("Telda", ignoreCase = true))
            } ?: allAccounts.firstOrNull { !it.isSpace && it.id != bank.id }
            ?: return false to "$cardName account not found"

        if (bank.id == card.id) return false to "Choose two different wallets"
        val bankBal = balances[bank.id] ?: 0.0
        val err = BudgetRules.validateOutgoingAmount(bank.name, bankBal, amount)
        if (err != null) return false to err

        dao.insertTransaction(
            TransactionEntity(
                timestampMillis = System.currentTimeMillis(),
                title = "Top Up ${card.name} ($weekLabel)",
                categoryId = null,
                accountId = bank.id,
                toAccountId = card.id,
                amount = amount,
                type = TxType.TRANSFER,
                note = "Weekly card allowance transfer",
                currency = cfg.currency
            )
        )
        return true to "Moved ${formatMoney(amount, cfg.currency, sym)} from ${bank.name} to ${card.name}"
    }

    suspend fun toggleGroceryChecked(item: GroceryItemEntity) {
        dao.updateGroceryItem(item.copy(isChecked = !item.isChecked))
    }

    suspend fun addGroceryItem(item: GroceryItemEntity) = dao.insertGroceryItem(item)

    suspend fun updateGroceryItem(item: GroceryItemEntity) = dao.updateGroceryItem(item)

    suspend fun deleteGroceryItem(item: GroceryItemEntity) = dao.deleteGroceryItem(item)

    suspend fun uncheckWeekGroceries(week: Int) = dao.uncheckWeekGroceries(week)

    suspend fun addRecipeIngredientsToWeek(
        ingredients: List<RecipeIngredient>,
        weekNumber: Int
    ): Int {
        val existing = dao.observeGroceryItems() // unused; use direct check below via count/list
        val currentItems = mutableListOf<GroceryItemEntity>()
        // Query snapshot via collect-first helper is avoided; let's inspect existing by week via simple list
        val baseSort = dao.getGroceryCount()
        var added = 0
        val toInsert = ingredients.mapIndexed { idx, ing ->
            added++
            GroceryItemEntity(
                name = "${ing.name} (${ing.qty})",
                store = ing.store,
                weekNumber = weekNumber,
                quantityLabel = ing.qty,
                unitPrice = ing.estPriceEgp.coerceAtLeast(1.0),
                isChecked = false,
                sortOrder = baseSort + idx
            )
        }
        if (toInsert.isNotEmpty()) dao.insertGroceryItems(toInsert)
        return added
    }

    suspend fun restoreGroceryItemForWeek(item: GroceryItemEntity, cycleKey: String, week: Int) {
        dao.updateGroceryItem(item.restoreIn(cycleKey, week))
    }

    suspend fun restoreAllBoughtForWeek(cycleKey: String, week: Int) {
        val items = dao.getGroceryItemsOnce()
        items.filter { it.isPurchasedIn(cycleKey, week) }.forEach { item ->
            dao.updateGroceryItem(item.restoreIn(cycleKey, week))
        }
    }

    suspend fun logCheckedGroceriesAsExpense(
        week: Int,
        cycleKey: String,
        items: List<GroceryItemEntity>,
        finalAmount: Double? = null,
        accountId: Long? = null,
        customNote: String? = null
    ): Pair<Boolean, String> {
        val checked = items.filter { it.isChecked }
        if (checked.isEmpty()) return false to "Check items first to log your run"
        val total = finalAmount?.takeIf { it.isFinite() && it > 0.0 } ?: checked.sumOf { it.unitPrice }

        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        val cardName = cfg.weeklyCardName.trim().ifBlank { "Telda" }
        val allAccounts = dao.getAccountsOnce()
        val txs = dao.getTransactionsOnce()
        val balances = BudgetRules.computeAccountBalances(allAccounts, txs)

        val chosen = accountId?.let { id -> allAccounts.firstOrNull { it.id == id } }
            ?: allAccounts.firstOrNull { !it.isSpace && it.name.contains(cardName, ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace && it.name.contains("Telda", ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace && it.name.equals("Bank", ignoreCase = true) }
            ?: allAccounts.firstOrNull { !it.isSpace }
            ?: allAccounts.first()
        val chosenBal = balances[chosen.id] ?: 0.0
        val err = BudgetRules.validateOutgoingAmount(chosen.name, chosenBal, total)
        if (err != null) return false to err

        val allCats = dao.getCategoriesOnce()
        val groceriesCat = allCats.firstOrNull { it.name.equals("Groceries", ignoreCase = true) }
        val resolvedNote = customNote?.trim()?.takeIf { it.isNotEmpty() }
            ?: checked.joinToString(", ") { it.name }.take(200)

        dao.insertTransaction(
            TransactionEntity(
                timestampMillis = System.currentTimeMillis(),
                title = "Week $week Grocery Run (${checked.size} ${if (checked.size == 1) "item" else "items"})",
                categoryId = groceriesCat?.id,
                accountId = chosen.id,
                amount = total,
                type = TxType.EXPENSE,
                note = resolvedNote,
                currency = cfg.currency
            )
        )
        // Mark logged items as bought for THIS cycle + week so they disappear from Week X
        // while staying fresh for other weeks & next cycle!
        checked.forEach { item ->
            dao.updateGroceryItem(item.markPurchasedIn(cycleKey, week))
        }
        return true to "Logged ${formatMoney(total, cfg.currency, sym)} from ${chosen.name} · ${checked.size} moved to Bought"
    }

    suspend fun importCsvBytes(bytes: ByteArray): ImportSummary {
        val universal = CsvEngine.parseAnyCsvBytes(bytes)
        return when (universal.kind) {
            CsvFileKind.BUDGET_PLAN -> applyBudgetPlan(universal.budgetPlan, universal.formatDetected)
            CsvFileKind.GROCERY_PLAN -> applyGroceryPlan(universal.groceryItems, universal.formatDetected)
            CsvFileKind.TRANSACTIONS -> importTransactions(universal.transactions, universal.formatDetected, universal.skippedRows)
            CsvFileKind.UNKNOWN -> ImportSummary(
                kind = CsvFileKind.UNKNOWN,
                format = universal.formatDetected,
                importedCount = 0,
                skippedCount = universal.skippedRows,
                message = "Could not recognize CSV columns"
            )
        }
    }

    private suspend fun applyBudgetPlan(
        plan: com.mizan.budget.data.csv.ParsedBudgetPlan?,
        format: String
    ): ImportSummary {
        if (plan == null || plan.categories.isEmpty()) {
            return ImportSummary(CsvFileKind.BUDGET_PLAN, format, 0, message = "No valid budget rows found")
        }

        val currentCfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val newIncome = plan.monthlyIncome ?: currentCfg.monthlyIncome
        val newRent = plan.rentAmount ?: currentCfg.rentAmount
        val newSavings = plan.savingsGoal ?: currentCfg.savingsGoal
        dao.upsertConfig(
            currentCfg.copy(
                monthlyIncome = newIncome,
                rentAmount = newRent,
                savingsGoal = newSavings
            )
        )

        val allAccs = dao.getAccountsOnce()
        allAccs.filter { it.isSpace }.forEach { sp ->
            if (sp.name.contains("Rent", ignoreCase = true)) {
                dao.updateAccount(sp.copy(targetAmount = newRent))
            } else if (sp.name.contains("Saving", ignoreCase = true)) {
                dao.updateAccount(sp.copy(targetAmount = newSavings))
            }
        }

        val existingCats = dao.getCategoriesOnce().associateBy { it.name.lowercase() }.toMutableMap()
        val palette = listOf(0xFF10B981, 0xFFEC4899, 0xFFF59E0B, 0xFF3B82F6, 0xFF8B5CF6, 0xFF14B8A6, 0xFF06B6D4)

        var updatedCount = 0
        for (item in plan.categories) {
            val key = item.categoryName.lowercase()
            val match = existingCats[key]
            if (match != null) {
                dao.updateCategory(
                    match.copy(
                        monthlyBudget = item.monthlyBudget,
                        pocketGroup = item.pocketGroup
                    )
                )
            } else {
                val created = CategoryEntity(
                    name = item.categoryName,
                    iconKey = "category",
                    colorHex = palette[existingCats.size % palette.size],
                    monthlyBudget = item.monthlyBudget,
                    pocketGroup = item.pocketGroup,
                    sortOrder = existingCats.size
                )
                val id = dao.insertCategory(created)
                existingCats[key] = created.copy(id = id)
            }
            updatedCount++
        }

        val sym = currentCfg.currencySymbol.ifBlank { currentCfg.currency }
        return ImportSummary(
            kind = CsvFileKind.BUDGET_PLAN,
            format = format,
            importedCount = updatedCount,
            message = "Budget Plan applied: $updatedCount categories · ${formatMoney(newIncome, currentCfg.currency, sym)}/mo"
        )
    }

    private suspend fun applyGroceryPlan(
        items: List<com.mizan.budget.data.csv.ParsedGroceryItem>,
        format: String
    ): ImportSummary {
        if (items.isEmpty()) {
            return ImportSummary(CsvFileKind.GROCERY_PLAN, format, 0, message = "No valid grocery items found")
        }
        dao.clearGroceryItems()
        val entities = items.mapIndexed { idx, g ->
            GroceryItemEntity(
                name = g.name,
                store = g.store,
                weekNumber = g.weekNumber,
                quantityLabel = g.quantityLabel,
                unitPrice = g.unitPrice,
                isChecked = false,
                sortOrder = idx
            )
        }
        dao.insertGroceryItems(entities)
        return ImportSummary(
            kind = CsvFileKind.GROCERY_PLAN,
            format = format,
            importedCount = entities.size,
            message = "Grocery Plan loaded: ${entities.size} items across 4 weeks"
        )
    }

    private suspend fun importTransactions(
        parsedList: List<com.mizan.budget.data.csv.ParsedCsvTransaction>,
        format: String,
        skippedRows: Int
    ): ImportSummary {
        if (parsedList.isEmpty()) {
            return ImportSummary(CsvFileKind.TRANSACTIONS, format, 0, skippedCount = skippedRows, message = "$format: 0 rows imported")
        }

        val existingIds = dao.getAllExternalIds().toMutableSet()
        val accountsMap = dao.getAccountsOnce().associateBy { it.name.lowercase() }.toMutableMap()
        val categoriesMap = dao.getCategoriesOnce().associateBy { it.name.lowercase() }.toMutableMap()
        val palette = listOf(0xFF10B981, 0xFF6366F1, 0xFFF59E0B, 0xFFEC4899, 0xFF06B6D4, 0xFF8B5CF6, 0xFFEF4444)

        suspend fun getOrCreateAccount(name: String): Long {
            val key = name.trim().lowercase()
            accountsMap[key]?.let { return it.id }
            val created = AccountEntity(
                name = name.trim(),
                iconKey = if (key.contains("cash")) "cash" else "bank",
                colorHex = palette[accountsMap.size % palette.size],
                sortOrder = accountsMap.size,
                isSpace = key.contains("space") || key.contains("vault")
            )
            val id = dao.insertAccount(created)
            accountsMap[key] = created.copy(id = id)
            return id
        }

        suspend fun getOrCreateCategory(name: String): Long {
            val key = name.trim().lowercase()
            categoriesMap[key]?.let { return it.id }
            val created = CategoryEntity(
                name = name.trim(),
                iconKey = "category",
                colorHex = palette[categoriesMap.size % palette.size],
                monthlyBudget = 0.0,
                pocketGroup = PocketGroup.OTHER,
                sortOrder = categoriesMap.size
            )
            val id = dao.insertCategory(created)
            categoriesMap[key] = created.copy(id = id)
            return id
        }

        val toInsert = mutableListOf<TransactionEntity>()
        var duplicates = 0

        for (item in parsedList) {
            if (item.externalId != null && existingIds.contains(item.externalId)) {
                duplicates++
                continue
            }
            val accId = getOrCreateAccount(item.accountName)
            val toAccId = item.toAccountName?.let { getOrCreateAccount(it) }
            val catId = if (item.type == TxType.TRANSFER) null else getOrCreateCategory(item.categoryName)
            if (item.externalId != null) existingIds.add(item.externalId)

            toInsert.add(
                TransactionEntity(
                    externalId = item.externalId,
                    timestampMillis = item.timestampMillis,
                    title = item.title,
                    categoryId = catId,
                    accountId = accId,
                    toAccountId = toAccId,
                    amount = item.amount,
                    type = item.type,
                    note = item.note,
                    currency = item.currency
                )
            )
        }

        var adjustedAccounts = 0
        if (toInsert.isNotEmpty()) {
            dao.insertTransactions(toInsert)
            // Ensure historical imported expenses never leave any account with a negative balance
            val allAccs = dao.getAccountsOnce()
            val allTxs = dao.getTransactionsOnce()
            val postBalances = BudgetRules.computeAccountBalances(allAccs, allTxs)
            for (acc in allAccs) {
                val bal = postBalances[acc.id] ?: 0.0
                if (bal < 0.0) {
                    dao.updateAccount(acc.copy(initialBalance = acc.initialBalance - bal))
                    adjustedAccounts++
                }
            }
        }

        val msg = buildString {
            append("$format: imported ${toInsert.size}")
            if (duplicates > 0) append(" ($duplicates duplicates)")
            if (adjustedAccounts > 0) append(" · synced opening balance")
            if (skippedRows > 0) append(" · $skippedRows skipped")
        }

        return ImportSummary(
            kind = CsvFileKind.TRANSACTIONS,
            format = format,
            importedCount = toInsert.size,
            duplicateCount = duplicates,
            skippedCount = skippedRows,
            message = msg
        )
    }

    suspend fun exportAllTransactionsCsv(): ByteArray {
        val txs = dao.getTransactionsOnce()
        val accMap = dao.getAccountsOnce().associateBy { it.id }
        val catMap = dao.getCategoriesOnce().associateBy { it.id }
        val rows = txs.map { tx ->
            CsvEngine.ExportRow(
                id = tx.id,
                externalId = tx.externalId,
                timestampMillis = tx.timestampMillis,
                title = tx.title,
                categoryName = tx.categoryId?.let { catMap[it]?.name } ?: "",
                accountName = accMap[tx.accountId]?.name ?: "Bank",
                toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                amount = tx.amount,
                type = tx.type,
                currency = tx.currency,
                note = tx.note
            )
        }
        return CsvEngine.exportToCleanCsv(rows)
    }

    suspend fun exportBudgetPlanCsv(): ByteArray {
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val cats = dao.getCategoriesOnce()
            .filter { it.monthlyBudget > 0.0 || it.pocketGroup != PocketGroup.OTHER }
            .map {
                ParsedBudgetCategory(
                    pocketGroup = it.pocketGroup,
                    categoryName = it.name,
                    monthlyBudget = it.monthlyBudget,
                    ruleNote = ""
                )
            }
        return CsvEngine.exportBudgetPlanCsv(cfg.monthlyIncome, cats)
    }

    suspend fun applyImportedPlan(plan: ImportedGrovePlan, mode: PlanApplyMode): Pair<Boolean, String> {
        val zoneId = ZoneId.systemDefault()
        val currentCycle = BudgetCycle.forDate(LocalDate.now(), plan.profile.monthStartDay)
        val newConfig = BudgetConfigEntity(
            id = 1,
            monthlyIncome = plan.profile.monthlyIncome,
            rentAmount = plan.profile.rentAmount,
            savingsGoal = plan.profile.savingsGoal,
            currency = plan.profile.currency,
            weeklyTransferDays = plan.profile.weeklyTransferDays,
            monthStartDay = plan.profile.monthStartDay,
            countryCode = plan.profile.countryCode,
            city = plan.profile.city,
            currencySymbol = plan.profile.currencySymbol.ifBlank { plan.profile.currency },
            weeklyCardName = plan.profile.weeklyCardName,
            vaultsLabel = plan.profile.vaultsLabel,
            onboardingCompleted = true,
            dailyCalorieTarget = plan.profile.dailyCalorieTarget,
            dailyProteinTarget = plan.profile.dailyProteinTarget,
            appliancesCsv = plan.profile.appliances.joinToString(","),
            dietNotes = plan.profile.dietNotes
        )

        val block: suspend () -> Unit = {
            when (mode) {
                PlanApplyMode.FRESH_START -> {
                    dao.clearTransactions()
                    dao.clearPlannedPayments()
                    dao.clearGroceryItems()
                    dao.clearRecipes()
                    dao.clearMealPlanDays()
                    dao.clearKitchenWeekNotes()
                    dao.clearCategories()
                    dao.clearAccounts()

                    dao.upsertConfig(newConfig)

                    val willInsertSalaryTx = plan.profile.monthlyIncome > 0.0
                    val primaryBankIdx = plan.accounts
                        .indexOfFirst { !it.isSpace && it.iconKey.equals("bank", ignoreCase = true) }
                        .takeIf { it >= 0 }
                        ?: plan.accounts.indexOfFirst { !it.isSpace }

                    val accountsByName = mutableMapOf<String, AccountEntity>()
                    var primaryBankId: Long? = null
                    plan.accounts.forEachIndexed { idx, acc ->
                        val isPrimaryBank = idx == primaryBankIdx
                        val entity = AccountEntity(
                            name = acc.name,
                            iconKey = acc.iconKey,
                            colorHex = acc.colorHex,
                            initialBalance = if (isPrimaryBank && willInsertSalaryTx) 0.0 else acc.initialBalance,
                            currency = plan.profile.currency,
                            sortOrder = idx,
                            isSpace = acc.isSpace,
                            targetAmount = acc.targetAmount
                        )
                        val id = dao.insertAccount(entity)
                        accountsByName[acc.name.trim().lowercase()] = entity.copy(id = id)
                        if (isPrimaryBank) primaryBankId = id
                    }

                    if (willInsertSalaryTx && primaryBankId != null) {
                        dao.insertTransaction(
                            TransactionEntity(
                                timestampMillis = currentCycle.startMillis(zoneId),
                                title = "Monthly Salary",
                                categoryId = null,
                                accountId = primaryBankId!!,
                                amount = plan.profile.monthlyIncome,
                                type = TxType.INCOME,
                                note = "Cycle opening salary (${currentCycle.formatLabel()})",
                                currency = plan.profile.currency
                            )
                        )
                    }

                    val categoriesByName = mutableMapOf<String, CategoryEntity>()
                    plan.categories.forEachIndexed { idx, cat ->
                        val entity = CategoryEntity(
                            name = cat.name,
                            iconKey = cat.iconKey,
                            colorHex = cat.colorHex,
                            monthlyBudget = cat.monthlyBudget,
                            pocketGroup = cat.pocketGroup,
                            sortOrder = idx,
                            isFlexiblePot = cat.isFlexiblePot
                        )
                        val id = dao.insertCategory(entity)
                        categoriesByName[cat.name.trim().lowercase()] = entity.copy(id = id)
                    }

                    val fallbackAccId = primaryBankId ?: accountsByName.values.firstOrNull()?.id ?: 1L
                    plan.plannedBills.forEach { bill ->
                        val accId = resolveAccountId(bill.accountName, accountsByName, fallbackAccId)
                        val catId = resolveCategoryId(bill.categoryName, categoriesByName)
                        val isSalaryBill = willInsertSalaryTx &&
                            bill.type == TxType.INCOME &&
                            (bill.title.contains("Salary", ignoreCase = true) ||
                                bill.title.contains("Income", ignoreCase = true) ||
                                abs(bill.amount - plan.profile.monthlyIncome) < 0.01)
                        dao.insertPlannedPayment(
                            PlannedPaymentEntity(
                                title = bill.title,
                                amount = bill.amount,
                                categoryId = catId,
                                accountId = accId,
                                dayOfMonth = bill.dayOfMonth.coerceIn(1, 28),
                                type = bill.type,
                                lastPaidMonth = if (isSalaryBill) currentCycle.key else "",
                                isActive = true
                            )
                        )
                    }

                    insertKitchenDataFromPlan(plan)
                }

                PlanApplyMode.KEEP_TRANSACTIONS -> {
                    dao.upsertConfig(newConfig)

                    val existingAccounts = dao.getAccountsOnce()
                    val accountsByName = existingAccounts.associateBy { it.name.trim().lowercase() }.toMutableMap()
                    var nextAccSort = (existingAccounts.maxOfOrNull { it.sortOrder } ?: -1) + 1
                    plan.accounts.forEach { acc ->
                        val key = acc.name.trim().lowercase()
                        val match = accountsByName[key]
                        if (match != null) {
                            val updated = match.copy(
                                targetAmount = acc.targetAmount,
                                currency = plan.profile.currency,
                                isSpace = acc.isSpace
                            )
                            dao.updateAccount(updated)
                            accountsByName[key] = updated
                        } else {
                            val created = AccountEntity(
                                name = acc.name,
                                iconKey = acc.iconKey,
                                colorHex = acc.colorHex,
                                initialBalance = acc.initialBalance,
                                currency = plan.profile.currency,
                                sortOrder = nextAccSort++,
                                isSpace = acc.isSpace,
                                targetAmount = acc.targetAmount
                            )
                            val id = dao.insertAccount(created)
                            accountsByName[key] = created.copy(id = id)
                        }
                    }

                    val existingCategories = dao.getCategoriesOnce()
                    val categoriesByName = existingCategories.associateBy { it.name.trim().lowercase() }.toMutableMap()
                    plan.categories.forEachIndexed { idx, cat ->
                        val key = cat.name.trim().lowercase()
                        val match = categoriesByName[key]
                        if (match != null) {
                            val updated = match.copy(
                                monthlyBudget = cat.monthlyBudget,
                                pocketGroup = cat.pocketGroup,
                                isFlexiblePot = cat.isFlexiblePot,
                                iconKey = cat.iconKey,
                                colorHex = cat.colorHex,
                                sortOrder = idx
                            )
                            dao.updateCategory(updated)
                            categoriesByName[key] = updated
                        } else {
                            val created = CategoryEntity(
                                name = cat.name,
                                iconKey = cat.iconKey,
                                colorHex = cat.colorHex,
                                monthlyBudget = cat.monthlyBudget,
                                pocketGroup = cat.pocketGroup,
                                sortOrder = idx,
                                isFlexiblePot = cat.isFlexiblePot
                            )
                            val id = dao.insertCategory(created)
                            categoriesByName[key] = created.copy(id = id)
                        }
                    }

                    val paidTitlesThisCycle = dao.getPlannedPaymentsOnce()
                        .filter { it.lastPaidMonth == currentCycle.key }
                        .map { it.title.trim().lowercase() }
                        .toSet()
                    dao.clearPlannedPayments()

                    val fallbackAccId = accountsByName.values
                        .firstOrNull { !it.isSpace && it.iconKey.equals("bank", ignoreCase = true) }?.id
                        ?: accountsByName.values.firstOrNull { !it.isSpace }?.id
                        ?: accountsByName.values.firstOrNull()?.id
                        ?: 1L

                    plan.plannedBills.forEach { bill ->
                        val accId = resolveAccountId(bill.accountName, accountsByName, fallbackAccId)
                        val catId = resolveCategoryId(bill.categoryName, categoriesByName)
                        val wasPaid = bill.title.trim().lowercase() in paidTitlesThisCycle
                        dao.insertPlannedPayment(
                            PlannedPaymentEntity(
                                title = bill.title,
                                amount = bill.amount,
                                categoryId = catId,
                                accountId = accId,
                                dayOfMonth = bill.dayOfMonth.coerceIn(1, 28),
                                type = bill.type,
                                lastPaidMonth = if (wasPaid) currentCycle.key else "",
                                isActive = true
                            )
                        )
                    }

                    dao.clearGroceryItems()
                    dao.clearRecipes()
                    dao.clearMealPlanDays()
                    dao.clearKitchenWeekNotes()
                    insertKitchenDataFromPlan(plan)
                }
            }
        }

        if (db != null) db.withTransaction { block() } else block()
        return true to "Applied ${plan.profile.currency} plan (${plan.categories.size} categories, ${plan.recipes.size} recipes)"
    }

    suspend fun exportCurrentPlanJson(): ByteArray {
        val cfg = dao.getConfigOnce() ?: BudgetConfigEntity()
        val accs = dao.getAccountsOnce()
        val cats = dao.getCategoriesOnce()
        val bills = dao.getPlannedPaymentsOnce()
        val groceries = dao.getGroceryItemsOnce()
        val recipeEntities = dao.getRecipesOnce()
        val mealDays = dao.getMealPlanDaysOnce()
        val weekNotes = dao.getKitchenWeekNotesOnce()

        val accMap = accs.associateBy { it.id }
        val catMap = cats.associateBy { it.id }

        val profile = ImportedProfile(
            countryCode = cfg.countryCode,
            city = cfg.city,
            currency = cfg.currency,
            currencySymbol = cfg.currencySymbol.ifBlank { cfg.currency },
            monthlyIncome = cfg.monthlyIncome,
            monthStartDay = cfg.monthStartDay,
            weeklyTransferDays = cfg.weeklyTransferDays,
            rentAmount = cfg.rentAmount,
            savingsGoal = cfg.savingsGoal,
            weeklyCardName = cfg.weeklyCardName,
            vaultsLabel = cfg.vaultsLabel,
            dailyCalorieTarget = cfg.dailyCalorieTarget,
            dailyProteinTarget = cfg.dailyProteinTarget,
            appliances = cfg.appliancesCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            dietNotes = cfg.dietNotes
        )

        val importedAccounts = accs.map { a ->
            ImportedAccount(
                name = a.name,
                iconKey = a.iconKey,
                colorHex = a.colorHex,
                isSpace = a.isSpace,
                initialBalance = a.initialBalance,
                targetAmount = a.targetAmount
            )
        }

        val importedCategories = cats.map { c ->
            ImportedCategory(
                name = c.name,
                iconKey = c.iconKey,
                colorHex = c.colorHex,
                monthlyBudget = c.monthlyBudget,
                pocketGroup = c.pocketGroup,
                isFlexiblePot = c.isFlexiblePot
            )
        }

        val importedBills = bills.filter { it.isActive }.map { b ->
            ImportedPlannedBill(
                title = b.title,
                amount = b.amount,
                dayOfMonth = b.dayOfMonth,
                type = b.type,
                accountName = accMap[b.accountId]?.name ?: "",
                categoryName = b.categoryId?.let { catMap[it]?.name }
            )
        }

        val importedGroceries = groceries.map { g ->
            ImportedGrocery(
                name = g.name,
                store = g.store,
                weekNumber = g.weekNumber,
                quantityLabel = g.quantityLabel,
                unitPrice = g.unitPrice
            )
        }

        val importedRecipes = recipeEntities.map { entity ->
            val r = entity.toDomainRecipe()
            ImportedRecipe(
                id = r.id,
                title = r.title,
                category = r.category,
                appliances = r.appliances,
                prepMinutes = r.prepMinutes,
                cookMinutes = r.cookMinutes,
                tempLabel = r.tempLabel,
                caloriesKcal = r.caloriesKcal,
                proteinGrams = r.proteinGrams,
                estCost = r.estCost,
                servings = r.servings,
                ingredients = r.ingredients.map { ing ->
                    ImportedIngredient(
                        name = ing.name,
                        qty = ing.qty,
                        estPrice = ing.estPriceEgp,
                        store = ing.store,
                        isPantryStaple = ing.isPantryStaple
                    )
                },
                steps = r.steps,
                proTip = r.proTip
            )
        }

        val notesByWeek = weekNotes.associateBy { it.weekNumber }
        val daysByWeek = mealDays.groupBy { it.weekNumber }
        val weekNumbers = (notesByWeek.keys + daysByWeek.keys).toSortedSet()
        val importedWeekPlans = weekNumbers.map { wk ->
            val note = notesByWeek[wk]
            val days = daysByWeek[wk].orEmpty().sortedBy { it.dayIndex }.map { d ->
                ImportedMealDay(
                    day = d.dayName,
                    breakfast = d.breakfast,
                    breakfastRecipeId = d.breakfastRecipeId,
                    lunch = d.lunch,
                    lunchRecipeId = d.lunchRecipeId,
                    dinner = d.dinner,
                    dinnerRecipeId = d.dinnerRecipeId,
                    appliances = d.appliances,
                    tip = d.tip
                )
            }
            ImportedWeekPlan(
                weekNumber = wk,
                prepTitle = note?.prepTitle ?: "Week $wk Prep",
                prepSubtitle = note?.prepSubtitle ?: "",
                prepItems = note?.decodePrepItems() ?: emptyList(),
                grocerySplit = note?.decodeGrocerySplit() ?: emptyList(),
                days = days
            )
        }

        val plan = ImportedGrovePlan(
            schemaVersion = 1,
            profile = profile,
            accounts = importedAccounts,
            categories = importedCategories,
            plannedBills = importedBills,
            groceries = importedGroceries,
            recipes = importedRecipes,
            weekPlans = importedWeekPlans
        )
        return PlanImportEngine.exportToJson(plan).toByteArray(Charsets.UTF_8)
    }

    private fun resolveAccountId(
        accountName: String,
        accountsByName: Map<String, AccountEntity>,
        fallbackId: Long
    ): Long {
        val key = accountName.trim().lowercase()
        if (key.isEmpty()) return fallbackId
        return accountsByName[key]?.id
            ?: accountsByName.entries.firstOrNull { it.key.contains(key) || key.contains(it.key) }?.value?.id
            ?: fallbackId
    }

    private fun resolveCategoryId(
        categoryName: String?,
        categoriesByName: Map<String, CategoryEntity>
    ): Long? {
        val key = categoryName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return categoriesByName[key]?.id
            ?: categoriesByName.entries.firstOrNull { it.key.contains(key) || key.contains(it.key) }?.value?.id
    }

    private suspend fun insertKitchenDataFromPlan(plan: ImportedGrovePlan) {
        if (plan.groceries.isNotEmpty()) {
            dao.insertGroceryItems(
                plan.groceries.mapIndexed { idx, g ->
                    GroceryItemEntity(
                        name = g.name,
                        store = g.store,
                        weekNumber = g.weekNumber.coerceIn(0, 4),
                        quantityLabel = g.quantityLabel,
                        unitPrice = g.unitPrice,
                        isChecked = false,
                        sortOrder = idx
                    )
                }
            )
        }
        if (plan.recipes.isNotEmpty()) {
            val recipeEntities = plan.recipes.mapIndexed { idx, r ->
                Recipe(
                    id = r.id,
                    title = r.title,
                    category = r.category,
                    appliances = r.appliances,
                    prepMinutes = r.prepMinutes,
                    cookMinutes = r.cookMinutes,
                    tempLabel = r.tempLabel,
                    caloriesKcal = r.caloriesKcal,
                    proteinGrams = r.proteinGrams,
                    estCostEgp = r.estCost.roundToInt(),
                    servings = r.servings.coerceAtLeast(1),
                    ingredients = r.ingredients.map { ing ->
                        RecipeIngredient(
                            name = ing.name,
                            qty = ing.qty,
                            estPriceEgp = ing.estPrice,
                            store = ing.store,
                            ingredientKeys = KitchenPantry.classifyItemName(ing.name),
                            isPantryStaple = ing.isPantryStaple
                        )
                    },
                    steps = r.steps,
                    proTip = r.proTip,
                    estCost = r.estCost
                ).toEntity(sortOrder = idx)
            }
            dao.insertRecipes(recipeEntities)
        }
        val mealDays = plan.weekPlans.flatMap { wk ->
            val wkNum = wk.weekNumber.coerceIn(1, 4)
            wk.days.mapIndexed { dayIndex, d ->
                MealPlanDayEntity(
                    weekNumber = wkNum,
                    dayIndex = dayIndex,
                    dayName = d.day,
                    breakfast = d.breakfast,
                    breakfastRecipeId = d.breakfastRecipeId,
                    lunch = d.lunch,
                    lunchRecipeId = d.lunchRecipeId,
                    dinner = d.dinner,
                    dinnerRecipeId = d.dinnerRecipeId,
                    appliances = d.appliances,
                    tip = d.tip
                )
            }
        }
        if (mealDays.isNotEmpty()) {
            dao.insertMealPlanDays(mealDays)
        }
        val weekNotes = plan.weekPlans.map { wk ->
            val wkNum = wk.weekNumber.coerceIn(1, 4)
            KitchenWeekNoteEntity(
                weekNumber = wkNum,
                prepTitle = wk.prepTitle,
                prepSubtitle = wk.prepSubtitle,
                prepItemsJson = encodePrepItems(wk.prepItems),
                grocerySplitJson = encodeGrocerySplit(wk.grocerySplit)
            )
        }
        if (weekNotes.isNotEmpty()) {
            dao.insertKitchenWeekNotes(weekNotes)
        }
    }
}
