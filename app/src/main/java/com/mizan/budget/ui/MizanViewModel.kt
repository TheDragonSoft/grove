package com.mizan.budget.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mizan.budget.data.BudgetCycle
import com.mizan.budget.data.BudgetRules
import com.mizan.budget.data.CycleWeek
import com.mizan.budget.data.MizanRepository
import com.mizan.budget.data.WeeklyCategoryStatus
import com.mizan.budget.data.csv.CsvFileKind
import com.mizan.budget.data.local.*
import com.mizan.budget.data.onboarding.CountryProfiles
import com.mizan.budget.data.onboarding.ImportedGrovePlan
import com.mizan.budget.data.onboarding.PlanApplyMode
import com.mizan.budget.ui.theme.formatMoney
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max

data class AccountWithBalance(
    val account: AccountEntity,
    val balance: Double
)

data class CategorySpending(
    val category: CategoryEntity,
    val spent: Double,
    val txCount: Int
)

data class DailyPoint(
    val dayOfMonth: Int,
    val date: LocalDate,
    val amount: Double,
    val txCount: Int
)

data class MizanUiState(
    val isLoaded: Boolean = false,
    val onboardingCompleted: Boolean = true,
    val currentCycle: BudgetCycle = BudgetCycle.forDate(LocalDate.now(), 27),
    val cycleWeeks: List<CycleWeek> = BudgetCycle.forDate(LocalDate.now(), 27).weeks(),
    val activeCycleWeekNumber: Int = BudgetCycle.forDate(LocalDate.now(), 27).weekNumberFor(LocalDate.now()),
    val isCurrentActiveCycle: Boolean = true,
    val config: BudgetConfigEntity = BudgetConfigEntity(),
    val accounts: List<AccountWithBalance> = emptyList(),
    val mainAccounts: List<AccountWithBalance> = emptyList(),
    val spaces: List<AccountWithBalance> = emptyList(),
    val totalSpacesBalance: Double = 0.0,
    val spendableCash: Double = 0.0,
    val unfundedSpacesReserve: Double = 0.0,
    val freeAfterReserves: Double = 0.0,
    val paydaySplitDoneThisCycle: Boolean = false,
    val categories: List<CategoryEntity> = emptyList(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    val monthTransactions: List<TransactionEntity> = emptyList(),
    val categorySpending: List<CategorySpending> = emptyList(),
    /** Expense totals per category id, bucketed into cycle weeks 1..4. */
    val categoryWeekSpent: Map<Long, Map<Int, Double>> = emptyMap(),
    val weeklyCategoriesByWeek: Map<Int, List<WeeklyCategoryStatus>> = emptyMap(),
    val currentWeekSpent: Double = 0.0,
    val currentWeekEffectiveCap: Double = 1662.5,
    val currentWeekRemaining: Double = 1662.5,
    val dailyPoints: List<DailyPoint> = emptyList(),
    val plannedPayments: List<PlannedPaymentEntity> = emptyList(),
    val groceryItems: List<GroceryItemEntity> = emptyList(),
    val recipes: List<Recipe> = RecipeCatalog.recipes,
    val mealPlanByWeek: Map<Int, List<MealDayPlan>> = (1..4).associateWith { DefaultSeedData.mealPlanForWeek(it) },
    val weekNotesByWeek: Map<Int, KitchenWeekNoteEntity> = emptyMap(),
    val monthTotalExpense: Double = 0.0,
    val monthNonRentExpense: Double = 0.0,
    val monthTotalIncome: Double = 0.0,
    val prevCycleNonRentExpense: Double = 0.0,
    val prevCycleCategorySpent: Map<Long, Double> = emptyMap(),
    val weeklyExpenseTotals: List<Double> = listOf(0.0, 0.0, 0.0, 0.0),
    val cycleDaysElapsed: Int = 1,
    val nonRentBudgetTotal: Double = 9000.0,
    val pocket2Budget: Double = 2350.0,
    val pocket2Spent: Double = 0.0,
    val pocket3Budget: Double = 6650.0,
    val pocket3Spent: Double = 0.0,
    val dailySafeToSpend: Double = 0.0,
    val totalNetWorth: Double = 0.0
)

class MizanViewModel(private val repo: MizanRepository) : ViewModel() {

    private val _anchorDate = MutableStateFlow(LocalDate.now())
    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val zoneId: ZoneId = ZoneId.systemDefault()

    private val baseData = combine(
        repo.config,
        repo.accounts,
        repo.categories,
        repo.transactions,
        repo.plannedPayments
    ) { cfg, accs, cats, txs, planned ->
        BaseBundle(cfg ?: BudgetConfigEntity(), cfg != null, accs, cats, txs, planned)
    }

    private val kitchenData = combine(
        repo.groceryItems,
        repo.observeRecipes(),
        repo.observeMealPlanDays(),
        repo.observeKitchenWeekNotes()
    ) { groceries, recipes, mealDays, weekNotes ->
        KitchenBundle(groceries, recipes, mealDays, weekNotes)
    }

    val uiState: StateFlow<MizanUiState> = combine(
        baseData,
        kitchenData,
        _anchorDate
    ) { base, kitchen, anchor ->
        computeState(base, kitchen, anchor)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MizanUiState()
    )

    private data class BaseBundle(
        val config: BudgetConfigEntity,
        val hasConfig: Boolean,
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>,
        val planned: List<PlannedPaymentEntity>
    )

    private data class KitchenBundle(
        val groceries: List<GroceryItemEntity>,
        val recipes: List<RecipeEntity>,
        val mealDays: List<MealPlanDayEntity>,
        val weekNotes: List<KitchenWeekNoteEntity>
    )

    private fun computeState(
        base: BaseBundle,
        kitchen: KitchenBundle,
        anchorDate: LocalDate
    ): MizanUiState {
        val groceries = kitchen.groceries
        val cycle = BudgetCycle.forDate(anchorDate, base.config.monthStartDay)
        val today = LocalDate.now()
        val isCurrentActiveCycle = cycle.contains(today)
        val balanceMap = BudgetRules.computeAccountBalances(base.accounts, base.transactions)

        val accountsWithBalance = base.accounts.map { AccountWithBalance(it, balanceMap[it.id] ?: it.initialBalance) }
        val mainAccounts = accountsWithBalance.filter { !it.account.isSpace }
        val spaces = accountsWithBalance.filter { it.account.isSpace }
        val totalSpaces = spaces.sumOf { it.balance }
        val spendableCash = mainAccounts.sumOf { it.balance }
        val netWorth = accountsWithBalance.sumOf { it.balance }

        val cycleStartMillis = cycle.startMillis(zoneId)
        val cycleEndMillis = cycle.endExclusiveMillis(zoneId)
        val cycleTxs = base.transactions.filter { it.timestampMillis in cycleStartMillis until cycleEndMillis }

        val catMap = base.categories.associateBy { it.id }
        val spaceById = spaces.associateBy { it.account.id }
        val catSpentMap = mutableMapOf<Long, Double>()
        val catCountMap = mutableMapOf<Long, Int>()
        var totalExp = 0.0
        var totalInc = 0.0
        var fixedPocket1Spent = 0.0
        var rentExpenseSpent = 0.0
        var pocket2Spent = 0.0
        var pocket3Spent = 0.0
        var rentInflows = 0.0
        var savingsInflows = 0.0
        var paydaySplitDone = false

        val dateSumMap = mutableMapOf<LocalDate, Double>()
        val dateCntMap = mutableMapOf<LocalDate, Int>()
        val cycleWeeks = cycle.weeks()
        val activeWeekNumber = if (isCurrentActiveCycle) cycle.weekNumberFor(today) else 1
        // Per-category expense sums bucketed into Cycle Weeks 1..4
        val catWeekSpentMap = mutableMapOf<Long, MutableMap<Int, Double>>()
        val weeklyTotals = DoubleArray(4)

        for (tx in cycleTxs) {
            when (tx.type) {
                TxType.INCOME -> totalInc += tx.amount
                TxType.TRANSFER -> {
                    if (tx.title.startsWith("Payday →")) paydaySplitDone = true
                    val toSp = tx.toAccountId?.let { spaceById[it] }
                    if (toSp != null) {
                        if (toSp.account.name.contains("Rent", true)) rentInflows += tx.amount
                        if (toSp.account.name.contains("Saving", true)) savingsInflows += tx.amount
                    }
                }
                TxType.EXPENSE -> {
                    totalExp += tx.amount
                    val d = Instant.ofEpochMilli(tx.timestampMillis).atZone(zoneId).toLocalDate()
                    val txWeek = cycle.weekNumberFor(d)
                    val cid = tx.categoryId
                    val cat = cid?.let { catMap[it] }
                    if (cat?.pocketGroup != PocketGroup.POCKET_1) {
                        weeklyTotals[(txWeek - 1).coerceIn(0, 3)] += tx.amount
                    }
                    if (cid != null) {
                        catSpentMap[cid] = (catSpentMap[cid] ?: 0.0) + tx.amount
                        catCountMap[cid] = (catCountMap[cid] ?: 0) + 1
                        val wkMap = catWeekSpentMap.getOrPut(cid) { mutableMapOf() }
                        wkMap[txWeek] = (wkMap[txWeek] ?: 0.0) + tx.amount
                        if (cat != null) {
                            when (cat.pocketGroup) {
                                PocketGroup.POCKET_1 -> {
                                    fixedPocket1Spent += tx.amount
                                    if (cat.name.equals("Rent", ignoreCase = true)) {
                                        rentExpenseSpent += tx.amount
                                    }
                                }
                                PocketGroup.POCKET_2 -> pocket2Spent += tx.amount
                                PocketGroup.POCKET_3 -> pocket3Spent += tx.amount
                            }
                        }
                    }
                    dateSumMap[d] = (dateSumMap[d] ?: 0.0) + tx.amount
                    dateCntMap[d] = (dateCntMap[d] ?: 0) + 1
                }
            }
        }

        val prevCycle = cycle.shift(-1, base.config.monthStartDay)
        val prevCycleStartMillis = prevCycle.startMillis(zoneId)
        val prevCycleEndMillis = prevCycle.endExclusiveMillis(zoneId)
        var prevCycleNonRentExpense = 0.0
        val prevCycleCategorySpent = mutableMapOf<Long, Double>()
        for (tx in base.transactions) {
            if (tx.type == TxType.EXPENSE && tx.timestampMillis in prevCycleStartMillis until prevCycleEndMillis) {
                val cid = tx.categoryId
                val cat = cid?.let { catMap[it] }
                if (cat?.pocketGroup != PocketGroup.POCKET_1) {
                    prevCycleNonRentExpense += tx.amount
                    if (cid != null) {
                        prevCycleCategorySpent[cid] = (prevCycleCategorySpent[cid] ?: 0.0) + tx.amount
                    }
                }
            }
        }

        val weeklyCategories = base.categories
            .filter { it.pocketGroup == PocketGroup.POCKET_3 && !it.isFlexiblePot && it.monthlyBudget > 0.0 }
            .sortedBy { it.sortOrder }
        val weeklyByWeek: Map<Int, List<WeeklyCategoryStatus>> = (1..4).associateWith { wk ->
            weeklyCategories.map { cat ->
                BudgetRules.computeWeeklyCategoryStatus(
                    category = cat,
                    weekNumber = wk,
                    spentByWeek = catWeekSpentMap[cat.id].orEmpty()
                )
            }
        }
        val activeWeekRows = weeklyByWeek[activeWeekNumber].orEmpty()
        val currentWeekSpent = activeWeekRows.sumOf { it.spentThisWeek }
        val currentWeekCap = activeWeekRows.sumOf { it.effectiveWeeklyCap }
        val currentWeekRemaining = max(0.0, currentWeekCap - currentWeekSpent)

        val catSpendList = base.categories.map { c ->
            CategorySpending(
                category = c,
                spent = catSpentMap[c.id] ?: 0.0,
                txCount = catCountMap[c.id] ?: 0
            )
        }

        val dailyPoints = mutableListOf<DailyPoint>()
        var cursor = cycle.start
        while (!cursor.isAfter(cycle.endInclusive)) {
            dailyPoints.add(
                DailyPoint(
                    dayOfMonth = cursor.dayOfMonth,
                    date = cursor,
                    amount = dateSumMap[cursor] ?: 0.0,
                    txCount = dateCntMap[cursor] ?: 0
                )
            )
            cursor = cursor.plusDays(1)
        }

        val nonRentExp = max(0.0, totalExp - fixedPocket1Spent)
        val pocket2Budget = base.categories.filter { it.pocketGroup == PocketGroup.POCKET_2 }.sumOf { it.monthlyBudget }
        val pocket3Budget = base.categories.filter { it.pocketGroup == PocketGroup.POCKET_3 }.sumOf { it.monthlyBudget }
        val otherBudget = base.categories.filter { it.pocketGroup == PocketGroup.OTHER }.sumOf { it.monthlyBudget }
        val nonRentBudget = (pocket2Budget + pocket3Budget + otherBudget).takeIf { it > 0.0 }
            ?: max(0.0, base.config.monthlyIncome - base.config.rentAmount - base.config.savingsGoal)

        val rentSpaceBalance = spaces
            .filter { it.account.name.contains("Rent", true) }
            .sumOf { it.balance }
        val savingsSpaceBalance = spaces
            .filter { it.account.name.contains("Saving", true) }
            .sumOf { it.balance }

        val rentCovered = max(rentSpaceBalance + rentExpenseSpent, rentInflows)
        val savingsCovered = max(savingsSpaceBalance, savingsInflows)
        val effectivePaydaySplitDone = paydaySplitDone || (
            rentCovered >= base.config.rentAmount - 0.01 &&
                savingsCovered >= base.config.savingsGoal - 0.01 &&
                (base.config.rentAmount + base.config.savingsGoal) > 0.0
            )

        val daysRemaining = if (isCurrentActiveCycle) {
            max(1, (ChronoUnit.DAYS.between(today, cycle.endInclusive) + 1).toInt())
        } else {
            cycle.totalDays
        }
        val cycleDaysElapsed = if (isCurrentActiveCycle) {
            (ChronoUnit.DAYS.between(cycle.start, today).toInt() + 1).coerceIn(1, cycle.totalDays)
        } else {
            cycle.totalDays
        }

        val runway = BudgetRules.computeHeroRunway(
            spendableCash = spendableCash,
            nonRentBudget = nonRentBudget,
            nonRentSpent = nonRentExp,
            rentGoal = base.config.rentAmount,
            savingsGoal = base.config.savingsGoal,
            rentCovered = rentCovered,
            savingsCovered = savingsCovered,
            daysRemaining = daysRemaining
        )

        val dailyMetric = if (isCurrentActiveCycle) {
            runway.dailySafeToSpend
        } else {
            nonRentExp / cycle.totalDays
        }

        // Order planned bills relative to monthStartDay (e.g. D26 comes before D4)
        val startD = base.config.monthStartDay.coerceIn(1, 28)
        val sortedPlanned = base.planned.sortedBy { ((it.dayOfMonth - startD + 31) % 31) }

        val isBudgetingOnly = base.config.onboardingCompleted &&
            groceries.isEmpty() &&
            kitchen.recipes.isEmpty() &&
            kitchen.mealDays.isEmpty()

        val resolvedRecipes = when {
            kitchen.recipes.isNotEmpty() -> kitchen.recipes.map { it.toDomainRecipe() }
            isBudgetingOnly -> emptyList()
            else -> RecipeCatalog.recipes
        }

        val resolvedMealPlanByWeek = when {
            kitchen.mealDays.isNotEmpty() -> kitchen.mealDays
                .groupBy { it.weekNumber }
                .mapValues { (_, days) -> days.sortedBy { it.dayIndex }.map { it.toMealDayPlan() } }
            isBudgetingOnly -> emptyMap()
            else -> (1..4).associateWith { DefaultSeedData.mealPlanForWeek(it) }
        }

        val resolvedWeekNotesByWeek = kitchen.weekNotes.associateBy { it.weekNumber }

        return MizanUiState(
            isLoaded = base.hasConfig,
            onboardingCompleted = base.config.onboardingCompleted,
            currentCycle = cycle,
            cycleWeeks = cycleWeeks,
            activeCycleWeekNumber = activeWeekNumber,
            isCurrentActiveCycle = isCurrentActiveCycle,
            config = base.config,
            accounts = accountsWithBalance,
            mainAccounts = mainAccounts,
            spaces = spaces,
            totalSpacesBalance = totalSpaces,
            spendableCash = runway.spendableCash,
            unfundedSpacesReserve = runway.unfundedSpacesReserve,
            freeAfterReserves = runway.freeAfterReserves,
            paydaySplitDoneThisCycle = effectivePaydaySplitDone,
            categories = base.categories,
            allTransactions = base.transactions,
            monthTransactions = cycleTxs,
            categorySpending = catSpendList,
            categoryWeekSpent = catWeekSpentMap,
            weeklyCategoriesByWeek = weeklyByWeek,
            currentWeekSpent = currentWeekSpent,
            currentWeekEffectiveCap = currentWeekCap,
            currentWeekRemaining = currentWeekRemaining,
            dailyPoints = dailyPoints,
            plannedPayments = sortedPlanned,
            groceryItems = groceries,
            recipes = resolvedRecipes,
            mealPlanByWeek = resolvedMealPlanByWeek,
            weekNotesByWeek = resolvedWeekNotesByWeek,
            monthTotalExpense = totalExp,
            monthNonRentExpense = nonRentExp,
            monthTotalIncome = totalInc,
            prevCycleNonRentExpense = prevCycleNonRentExpense,
            prevCycleCategorySpent = prevCycleCategorySpent,
            weeklyExpenseTotals = weeklyTotals.toList(),
            cycleDaysElapsed = cycleDaysElapsed,
            nonRentBudgetTotal = nonRentBudget,
            pocket2Budget = pocket2Budget,
            pocket2Spent = pocket2Spent,
            pocket3Budget = pocket3Budget,
            pocket3Spent = pocket3Spent,
            dailySafeToSpend = dailyMetric,
            totalNetWorth = netWorth
        )
    }

    fun shiftMonth(delta: Long) {
        val current = uiState.value.currentCycle
        val startDay = uiState.value.config.monthStartDay
        _anchorDate.value = current.shift(delta, startDay).start
    }

    fun jumpToToday() {
        _anchorDate.value = LocalDate.now()
    }

    suspend fun saveTransaction(tx: TransactionEntity): Boolean {
        val (ok, msg) = repo.addOrUpdateTransaction(tx)
        _snackbar.emit(msg)
        return ok
    }

    /** Pay-as-you-go spend against a flexible monthly pot (e.g. Pets): any amount, any week. */
    suspend fun logFlexibleSpend(category: CategoryEntity, amount: Double, accountId: Long, note: String): Boolean {
        if (!amount.isFinite() || amount <= 0.0) return false
        return saveTransaction(
            TransactionEntity(
                timestampMillis = System.currentTimeMillis(),
                title = note.trim().ifBlank { category.name },
                categoryId = category.id,
                accountId = accountId,
                amount = amount,
                type = TxType.EXPENSE,
                note = "Pay as you go · ${category.name}",
                currency = uiState.value.config.currency
            )
        )
    }

    suspend fun deleteTransaction(tx: TransactionEntity): Boolean {
        val (ok, msg) = repo.deleteTransaction(tx)
        _snackbar.emit(msg)
        return ok
    }

    fun setAccountBalance(account: AccountEntity, desiredBalance: Double) = viewModelScope.launch {
        val (_, msg) = repo.setAccountBalanceTo(account, desiredBalance)
        _snackbar.emit(msg)
    }

    fun updateSpaceTarget(space: AccountEntity, newTarget: Double) = viewModelScope.launch {
        repo.updateSpaceTarget(space, newTarget)
        val cfg = uiState.value.config
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        _snackbar.emit("${space.name} goal updated to ${formatMoney(newTarget, cfg.currency, sym)}")
    }

    fun saveBudgetConfig(income: Double, rent: Double, savings: Double, monthStartDay: Int) = viewModelScope.launch {
        val safeStart = monthStartDay.coerceIn(1, 28)
        val current = uiState.value.config
        val derivedTransferDays = BudgetCycle.forDate(LocalDate.now(), safeStart)
            .weeks()
            .joinToString(", ") { it.start.dayOfMonth.toString() }
        repo.saveConfig(
            current.copy(
                monthlyIncome = income,
                rentAmount = rent,
                savingsGoal = savings,
                monthStartDay = safeStart,
                weeklyTransferDays = derivedTransferDays
            )
        )
        uiState.value.plannedPayments.forEach { bill ->
            if (bill.dayOfMonth == current.monthStartDay &&
                (bill.title.contains("Salary", true) || bill.title.contains("Rent", true) || bill.title.contains("Saving", true))
            ) {
                repo.updatePlannedPayment(bill.copy(dayOfMonth = safeStart))
            }
        }
        uiState.value.categories.forEach { cat ->
            if (cat.name.equals("Rent", ignoreCase = true)) repo.updateCategory(cat.copy(monthlyBudget = rent))
            if (cat.name.equals("Savings", ignoreCase = true)) repo.updateCategory(cat.copy(monthlyBudget = savings))
        }
        uiState.value.spaces.forEach { sp ->
            if (sp.account.name.contains("Rent", ignoreCase = true)) {
                repo.updateAccount(sp.account.copy(targetAmount = rent))
            } else if (sp.account.name.contains("Saving", ignoreCase = true)) {
                repo.updateAccount(sp.account.copy(targetAmount = savings))
            }
        }
        _snackbar.emit("Plan updated (starts on Day $safeStart)")
    }

    fun updateCategoryBudget(
        category: CategoryEntity,
        newBudget: Double,
        isFlexiblePot: Boolean = category.isFlexiblePot
    ) = viewModelScope.launch {
        repo.updateCategory(category.copy(monthlyBudget = newBudget, isFlexiblePot = isFlexiblePot))
        val cfg = uiState.value.config
        val sym = cfg.currencySymbol.ifBlank { cfg.currency }
        _snackbar.emit("${category.name} cap set to ${formatMoney(newBudget, cfg.currency, sym)}")
    }

    fun addCategory(name: String, budget: Double, pocketGroup: String, colorHex: Long) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        repo.addCategory(
            CategoryEntity(
                name = name.trim(),
                iconKey = "category",
                colorHex = colorHex,
                monthlyBudget = budget,
                pocketGroup = pocketGroup,
                sortOrder = uiState.value.categories.size
            )
        )
        _snackbar.emit("Added category $name")
    }

    suspend fun transferToSpace(fromAccountId: Long, toAccountId: Long, amount: Double, title: String): Boolean {
        val (ok, msg) = repo.transferBetweenAccounts(fromAccountId, toAccountId, amount, title)
        _snackbar.emit(msg)
        return ok
    }

    fun createSpace(name: String, targetAmount: Double, colorHex: Long, iconKey: String = "savings") = viewModelScope.launch {
        repo.createSpace(name, targetAmount, colorHex, iconKey)
        _snackbar.emit("Created Space: $name")
    }

    suspend fun runPaydaySplit(fromAccountId: Long, rentAmount: Double, savingsAmount: Double): Boolean {
        val (ok, msg) = repo.executePaydaySplit(
            fromAccountId = fromAccountId,
            rentAmount = rentAmount,
            savingsAmount = savingsAmount,
            cycleLabel = uiState.value.currentCycle.formatLabel(),
            cycleKey = uiState.value.currentCycle.key
        )
        _snackbar.emit(msg)
        return ok
    }

    suspend fun payPlannedNow(item: PlannedPaymentEntity, amount: Double = item.amount, accountId: Long? = null): Boolean {
        val key = uiState.value.currentCycle.key
        val (ok, msg) = repo.payPlannedPaymentNow(
            item = item,
            currentCycleKey = key,
            overrideAmount = amount,
            overrideAccountId = accountId
        )
        _snackbar.emit(msg)
        return ok
    }

    fun addPlannedPayment(title: String, amount: Double, categoryId: Long?, accountId: Long, day: Int, type: String) = viewModelScope.launch {
        if (title.isBlank() || amount <= 0) return@launch
        repo.addPlannedPayment(
            PlannedPaymentEntity(
                title = title.trim(),
                amount = amount,
                categoryId = categoryId,
                accountId = accountId,
                dayOfMonth = day.coerceIn(1, 31),
                type = type
            )
        )
        _snackbar.emit("Added recurring bill: $title")
    }

    fun deletePlannedPayment(item: PlannedPaymentEntity) = viewModelScope.launch {
        repo.deletePlannedPayment(item)
        _snackbar.emit("Removed ${item.title}")
    }

    suspend fun logWeeklyCardTransfer(
        amount: Double,
        weekLabel: String,
        fromAccountId: Long? = null,
        toAccountId: Long? = null
    ): Boolean {
        val (ok, msg) = repo.logWeeklyTransfer(amount, weekLabel, fromAccountId, toAccountId)
        _snackbar.emit(msg)
        return ok
    }

    fun toggleGrocery(item: GroceryItemEntity) = viewModelScope.launch {
        repo.toggleGroceryChecked(item)
    }

    fun addGroceryItem(name: String, store: String, weekNumber: Int, qty: String, price: Double) = viewModelScope.launch {
        if (name.isBlank() || price <= 0) return@launch
        val defaultStore = CountryProfiles.byCode(uiState.value.config.countryCode).sampleStores.firstOrNull() ?: "Market"
        repo.addGroceryItem(
            GroceryItemEntity(
                name = name.trim(),
                store = store.trim().ifEmpty { defaultStore },
                weekNumber = weekNumber,
                quantityLabel = qty.trim().ifEmpty { "1 pack" },
                unitPrice = price,
                sortOrder = uiState.value.groceryItems.size
            )
        )
        _snackbar.emit("Added $name to grocery list")
    }

    fun updateGroceryItem(item: GroceryItemEntity) = viewModelScope.launch {
        repo.updateGroceryItem(item)
        _snackbar.emit("Updated ${item.name}")
    }

    fun deleteGroceryItem(item: GroceryItemEntity) = viewModelScope.launch {
        repo.deleteGroceryItem(item)
        _snackbar.emit("Removed ${item.name}")
    }

    fun uncheckWeek(week: Int) = viewModelScope.launch {
        repo.uncheckWeekGroceries(week)
    }

    fun restoreGroceryItem(item: GroceryItemEntity, week: Int) = viewModelScope.launch {
        repo.restoreGroceryItemForWeek(item, uiState.value.currentCycle.key, week)
        _snackbar.emit("Restored ${item.name} to Week $week")
    }

    fun restoreAllBoughtForWeek(week: Int) = viewModelScope.launch {
        repo.restoreAllBoughtForWeek(uiState.value.currentCycle.key, week)
        _snackbar.emit("Restored all bought items in Week $week")
    }

    suspend fun logCheckedGroceries(
        week: Int,
        items: List<GroceryItemEntity>,
        finalAmount: Double,
        accountId: Long,
        note: String = ""
    ): Boolean {
        val (ok, msg) = repo.logCheckedGroceriesAsExpense(
            week = week,
            cycleKey = uiState.value.currentCycle.key,
            items = items,
            finalAmount = finalAmount,
            accountId = accountId,
            customNote = note
        )
        _snackbar.emit(msg)
        return ok
    }

    fun addRecipeIngredientsToWeek(recipe: Recipe, weekNumber: Int) = viewModelScope.launch {
        val count = repo.addRecipeIngredientsToWeek(recipe.ingredients, weekNumber)
        _snackbar.emit("Added $count ingredients for ${recipe.title} to Week $weekNumber")
    }

    fun importCsv(bytes: ByteArray) = viewModelScope.launch {
        try {
            val summary = repo.importCsvBytes(bytes)
            if (summary.kind == CsvFileKind.TRANSACTIONS && summary.importedCount > 0) {
                val all = uiState.value.allTransactions
                val latest = all.maxByOrNull { it.timestampMillis }
                if (latest != null) {
                    _anchorDate.value = Instant.ofEpochMilli(latest.timestampMillis).atZone(zoneId).toLocalDate()
                }
            }
            _snackbar.emit(summary.message)
        } catch (e: Exception) {
            _snackbar.emit("CSV import failed: ${e.message ?: "unknown error"}")
        }
    }

    suspend fun buildExportCsvBytes(): ByteArray = repo.exportAllTransactionsCsv()

    suspend fun buildExportPlanCsvBytes(): ByteArray = repo.exportBudgetPlanCsv()

    suspend fun applyImportedPlan(plan: ImportedGrovePlan, mode: PlanApplyMode): Boolean {
        val (ok, msg) = repo.applyImportedPlan(plan, mode)
        _snackbar.emit(msg)
        return ok
    }

    suspend fun buildExportPlanJsonBytes(): ByteArray = repo.exportCurrentPlanJson()

    fun notifyMessage(msg: String) = viewModelScope.launch {
        _snackbar.emit(msg)
    }

    class Factory(private val repo: MizanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MizanViewModel(repo) as T
        }
    }
}
