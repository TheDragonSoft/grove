package com.mizan.budget

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import com.mizan.budget.data.BudgetCycle
import com.mizan.budget.data.BudgetRules
import com.mizan.budget.data.local.*
import com.mizan.budget.ui.AccountWithBalance
import com.mizan.budget.ui.CategorySpending
import com.mizan.budget.ui.DailyPoint
import com.mizan.budget.ui.MizanUiState
import com.mizan.budget.ui.components.MizanGooglePhotosBottomBar
import com.mizan.budget.ui.screens.BudgetsScreen
import com.mizan.budget.ui.screens.GroceriesScreen
import com.mizan.budget.ui.screens.HomeScreen
import com.mizan.budget.ui.screens.OnboardingWizardScreen
import com.mizan.budget.ui.screens.TransactionsScreen
import com.mizan.budget.ui.theme.CurrencyDisplay
import com.mizan.budget.ui.theme.LocalCurrency
import com.mizan.budget.ui.theme.MizanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class GroveUiScreenshotAuditTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun outDir(): File {
        val dirPath = System.getProperty("grove.screenshot.dir")
            ?: "C:\\Users\\ANXOMXR\\.gemini\\antigravity\\brain\\4e6d2f66-0e78-4721-9739-753f8648b7c0\\scratch\\audit_v23"
        return File(dirPath).apply { mkdirs() }
    }

    private fun sampleState(): MizanUiState {
        val cycle = BudgetCycle.forDate(LocalDate.of(2026, 11, 27), 27)
        val weeks = cycle.weeks()
        val zone = ZoneId.systemDefault()
        val nowMs = LocalDate.of(2026, 11, 27).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

        val bank = AccountEntity(id = 1, name = "Bank", iconKey = "bank", colorHex = 0xFF0B6B4F, initialBalance = 0.0, isSpace = false)
        val telda = AccountEntity(id = 2, name = "Telda", iconKey = "card", colorHex = 0xFF3E52A1, initialBalance = 0.0, isSpace = false)
        val cash = AccountEntity(id = 3, name = "Cash", iconKey = "cash", colorHex = 0xFFA64419, initialBalance = 0.0, isSpace = false)
        val rentSp = AccountEntity(id = 4, name = "Rent Space", iconKey = "rent", colorHex = 0xFF3E52A1, initialBalance = 0.0, isSpace = true, targetAmount = 6000.0)
        val savSp = AccountEntity(id = 5, name = "Savings Space", iconKey = "savings", colorHex = 0xFF7D3E8A, initialBalance = 0.0, isSpace = true, targetAmount = 2000.0)

        val mainAccounts = listOf(
            AccountWithBalance(bank, 7337.5),
            AccountWithBalance(telda, 1180.0),
            AccountWithBalance(cash, 0.0)
        )
        val spaces = listOf(
            AccountWithBalance(rentSp, 6000.0),
            AccountWithBalance(savSp, 2000.0)
        )
        val cats = listOf(
            CategoryEntity(id = 1, name = "Groceries", iconKey = "groceries", colorHex = 0xFF0B6B4F, monthlyBudget = 3300.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 0),
            CategoryEntity(id = 2, name = "Dates", iconKey = "dates", colorHex = 0xFFB83146, monthlyBudget = 1850.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 1),
            CategoryEntity(id = 3, name = "Solo Coffee & Takeout", iconKey = "coffee", colorHex = 0xFFA64419, monthlyBudget = 500.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 2),
            CategoryEntity(id = 4, name = "Cigarettes", iconKey = "cigarettes", colorHex = 0xFF9C6500, monthlyBudget = 300.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 3),
            CategoryEntity(id = 5, name = "Transport", iconKey = "transport", colorHex = 0xFF3E52A1, monthlyBudget = 700.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 4),
            CategoryEntity(id = 6, name = "Bills & Fees", iconKey = "bills", colorHex = 0xFF7D3E8A, monthlyBudget = 1150.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 5),
            CategoryEntity(id = 7, name = "Pets", iconKey = "pets", colorHex = 0xFF006874, monthlyBudget = 500.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 6),
            CategoryEntity(id = 8, name = "Household", iconKey = "household", colorHex = 0xFF546524, monthlyBudget = 300.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 7),
            CategoryEntity(id = 9, name = "Personal", iconKey = "personal", colorHex = 0xFF3E52A1, monthlyBudget = 400.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 8)
        )
        val weeklyByWeek = (1..4).associateWith { wk ->
            cats.filter { it.pocketGroup == PocketGroup.POCKET_3 }.map { cat ->
                val spentMap = if (cat.id == 1L) mapOf(1 to 482.5) else emptyMap()
                BudgetRules.computeWeeklyCategoryStatus(cat, wk, spentMap)
            }
        }
        val txs = listOf(
            TransactionEntity(id = 1, timestampMillis = nowMs - 3_600_000L, title = "Week 1 Grocery Run (2 items)", categoryId = 1, accountId = 2, amount = 482.5, type = TxType.EXPENSE, note = "Carrefour + Farargy"),
            TransactionEntity(id = 2, timestampMillis = nowMs - 7_200_000L, title = "Payday → Rent Space", categoryId = null, accountId = 1, toAccountId = 4, amount = 6000.0, type = TxType.TRANSFER),
            TransactionEntity(id = 3, timestampMillis = nowMs - 7_100_000L, title = "Payday → Savings Space", categoryId = null, accountId = 1, toAccountId = 5, amount = 2000.0, type = TxType.TRANSFER),
            TransactionEntity(id = 4, timestampMillis = nowMs - 86_400_000L, title = "Monthly Salary", categoryId = null, accountId = 1, amount = 17000.0, type = TxType.INCOME)
        )
        val planned = listOf(
            PlannedPaymentEntity(id = 1, title = "Monthly Salary", amount = 17000.0, categoryId = null, accountId = 1, dayOfMonth = 27, type = TxType.INCOME, lastPaidMonth = cycle.key),
            PlannedPaymentEntity(id = 2, title = "Rent → Rent Space", amount = 6000.0, categoryId = null, accountId = 4, dayOfMonth = 27, type = TxType.TRANSFER, lastPaidMonth = cycle.key),
            PlannedPaymentEntity(id = 3, title = "Savings → Savings Space", amount = 2000.0, categoryId = null, accountId = 5, dayOfMonth = 27, type = TxType.TRANSFER, lastPaidMonth = cycle.key),
            PlannedPaymentEntity(id = 4, title = "Internet Bill", amount = 200.0, categoryId = 6, accountId = 1, dayOfMonth = 4, type = TxType.EXPENSE),
            PlannedPaymentEntity(id = 5, title = "Electricity Top-up", amount = 550.0, categoryId = 6, accountId = 1, dayOfMonth = 4, type = TxType.EXPENSE)
        )
        val groceries = listOf(
            GroceryItemEntity(id = 1, name = "Chicken Breast / Baneh", store = "Local Farargy", weekNumber = 0, quantityLabel = "0.75 kg", unitPrice = 146.25, purchasedInCycleWeeks = "${cycle.key}:1"),
            GroceryItemEntity(id = 2, name = "11L Bottled Water (2 jugs)", store = "Local Kiosk", weekNumber = 0, quantityLabel = "2 x 11L", unitPrice = 80.0, purchasedInCycleWeeks = "${cycle.key}:1"),
            GroceryItemEntity(id = 3, name = "Juhayna Full Cream Milk", store = "Carrefour", weekNumber = 0, quantityLabel = "1 Liter", unitPrice = 53.50, isChecked = true),
            GroceryItemEntity(id = 4, name = "Royal Red Eggs (30 pcs)", store = "Carrefour", weekNumber = 1, quantityLabel = "1 carton", unitPrice = 145.99, isChecked = false)
        )
        val dailyPoints = (0 until 30).map { offset ->
            val d = cycle.start.plusDays(offset.toLong())
            DailyPoint(d.dayOfMonth, d, if (offset == 0) 482.5 else 0.0, if (offset == 0) 1 else 0)
        }
        return MizanUiState(
            currentCycle = cycle,
            cycleWeeks = weeks,
            activeCycleWeekNumber = 1,
            isCurrentActiveCycle = true,
            config = BudgetConfigEntity(monthStartDay = 27, weeklyTransferDays = "27, 4, 12, 20"),
            accounts = mainAccounts + spaces,
            mainAccounts = mainAccounts,
            spaces = spaces,
            totalSpacesBalance = 8000.0,
            spendableCash = 8517.5,
            unfundedSpacesReserve = 0.0,
            freeAfterReserves = 8517.5,
            paydaySplitDoneThisCycle = true,
            categories = cats,
            allTransactions = txs,
            monthTransactions = txs,
            categorySpending = cats.map { c ->
                val spent = when (c.id) { 1L -> 482.5; 7L -> 300.0; else -> 0.0 }
                CategorySpending(c, spent = spent, txCount = if (spent > 0.0) 1 else 0)
            },
            // Pets front-loaded: 300 EGP of homemade cat food in Week 1
            categoryWeekSpent = mapOf(1L to mapOf(1 to 482.5), 7L to mapOf(1 to 300.0)),
            weeklyCategoriesByWeek = weeklyByWeek,
            currentWeekSpent = 482.5,
            currentWeekEffectiveCap = 1662.5,
            currentWeekRemaining = 1180.0,
            dailyPoints = dailyPoints,
            plannedPayments = planned,
            groceryItems = groceries,
            monthTotalExpense = 482.5,
            monthNonRentExpense = 482.5,
            monthTotalIncome = 17000.0,
            nonRentBudgetTotal = 9000.0,
            pocket2Budget = 2350.0,
            pocket2Spent = 0.0,
            pocket3Budget = 6650.0,
            pocket3Spent = 482.5,
            dailySafeToSpend = 283.9,
            totalNetWorth = 16517.5
        )
    }

    private fun renderAndSave(
        name: String,
        dark: Boolean = false,
        afterCompose: () -> Unit = {},
        content: @Composable BoxScope.() -> Unit
    ) {
        composeRule.setContent {
            MizanTheme(darkTheme = dark, dynamicColor = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    content()
                }
            }
        }
        composeRule.waitForIdle()
        afterCompose()
        composeRule.waitForIdle()
        val bmp = try {
            composeRule.onRoot().captureToImage().asAndroidBitmap()
        } catch (_: Throwable) {
            val v = composeRule.activity.window.decorView.rootView
            val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            b
        }
        val file = File(outDir(), "$name.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun captureHomeWithThisWeekPill() {
        val st = sampleState()
        renderAndSave("01_home_v23", dark = false) {
            HomeScreen(
                state = st,
                onOpenDrawer = {},
                onOpenGuide = {},
                onShiftMonth = {},
                onJumpToToday = {},
                onOpenCycleSettings = {},
                onAccountClick = {},
                onSpaceClick = {},
                onAddSpaceClick = {},
                onPaydaySplitClick = {},
                onOpenWeeklyTopUp = {},
                onOpenWeeklyBudget = {},
                onTransactionClick = {},
                onOpenInsights = {}
            )
            MizanGooglePhotosBottomBar(
                visible = true,
                currentTab = MizanTab.HOME,
                onSelectTab = {},
                onFabClick = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    @Test
    fun captureKitchenShoppingWithBoughtDrawer() {
        val st = sampleState()
        renderAndSave("02_kitchen_shopping_v23", dark = false) {
            GroceriesScreen(
                state = st,
                selectedWeek = 1,
                onSelectWeek = {},
                showAddGroceryDialog = false,
                onDismissAddGrocery = {},
                onRequestAddGrocery = {},
                onOpenDrawer = {},
                onImportCsvClick = {},
                onToggleItem = {},
                onAddItem = { _, _, _, _, _ -> },
                onUpdateItem = {},
                onDeleteItem = {},
                onUncheckWeek = {},
                onRestoreItem = { _, _ -> },
                onRestoreAllBought = {},
                onLogCheckedToExpenses = { _, _, _, _, _, _ -> },
                onAddRecipeIngredients = { _, _ -> }
            )
            MizanGooglePhotosBottomBar(
                visible = true,
                currentTab = MizanTab.KITCHEN,
                onSelectTab = {},
                onFabClick = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    @Test
    fun captureKitchenWeekPlanDay27WithBreakfastLunchDinner() {
        val fullGroceries = DefaultSeedData.defaultGroceriesList().mapIndexed { idx, item -> item.copy(id = idx + 1L) }
        val st = sampleState().copy(groceryItems = fullGroceries)
        renderAndSave(
            name = "03_kitchen_weekplan_v23",
            dark = false,
            afterCompose = {
                composeRule.onNodeWithText("Week Plan").performClick()
            }
        ) {
            GroceriesScreen(
                state = st,
                selectedWeek = 1,
                onSelectWeek = {},
                showAddGroceryDialog = false,
                onDismissAddGrocery = {},
                onRequestAddGrocery = {},
                onOpenDrawer = {},
                onImportCsvClick = {},
                onToggleItem = {},
                onAddItem = { _, _, _, _, _ -> },
                onUpdateItem = {},
                onDeleteItem = {},
                onUncheckWeek = {},
                onRestoreItem = { _, _ -> },
                onRestoreAllBought = {},
                onLogCheckedToExpenses = { _, _, _, _, _, _ -> },
                onAddRecipeIngredients = { _, _ -> }
            )
            MizanGooglePhotosBottomBar(
                visible = true,
                currentTab = MizanTab.KITCHEN,
                onSelectTab = {},
                onFabClick = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        composeRule.onNodeWithText("21/21 meals matched to Week 1 groceries ✓").assertExists()
        composeRule.onNodeWithText("Oats", substring = true).assertDoesNotExist()
    }

    @Test
    fun captureBudgetWeeklySplit() {
        val st = sampleState()
        renderAndSave("04_budget_v23", dark = false) {
            BudgetsScreen(
                state = st,
                onOpenDrawer = {},
                onShiftMonth = {},
                onJumpToToday = {},
                onOpenCsvHub = {},
                onOpenConfigDialog = {},
                onOpenInsights = {},
                onPaydaySplitClick = {},
                onUpdateCategoryBudget = { _, _ -> },
                onAddCategory = { _, _, _, _ -> },
                onRequestPayPlanned = {},
                onAddPlanned = { _, _, _, _, _, _ -> },
                onDeletePlanned = {}
            )
            MizanGooglePhotosBottomBar(
                visible = true,
                currentTab = MizanTab.BUDGETS,
                onSelectTab = {},
                onFabClick = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    @Test
    fun captureBudgetPetsFlexiblePot() {
        val st = sampleState()
        renderAndSave(
            name = "05_budget_pets_flexible",
            dark = false,
            afterCompose = {
                composeRule.onNode(hasScrollAction())
                    .performScrollToNode(hasText("Other"))
            }
        ) {
            BudgetsScreen(
                state = st,
                onOpenDrawer = {},
                onShiftMonth = {},
                onJumpToToday = {},
                onOpenCsvHub = {},
                onOpenConfigDialog = {},
                onOpenInsights = {},
                onPaydaySplitClick = {},
                onUpdateCategoryBudget = { _, _ -> },
                onAddCategory = { _, _, _, _ -> },
                onRequestPayPlanned = {},
                onAddPlanned = { _, _, _, _, _, _ -> },
                onDeletePlanned = {}
            )
        }
        // Pets is no longer a fixed bill; it shows clean remaining, cap pill, Wk 1..4 spend, and quick-log buttons
        composeRule.onNodeWithText("Pet Food & Litter").assertDoesNotExist()
        composeRule.onNodeWithText("500/mo").assertExists()
        composeRule.onNodeWithText("EGP 200 left", substring = true).assertExists()
        composeRule.onNodeWithText("100").assertExists()
        composeRule.onNodeWithText("200").assertExists()
        composeRule.onNodeWithText("Other").assertExists()
    }

    @Test
    fun captureBudgetFoldedBillsAndFundedStrip() {
        val st = sampleState()
        renderAndSave(
            name = "06_budget_bills_folded",
            dark = false,
            afterCompose = {
                composeRule.onNode(hasScrollAction())
                    .performScrollToNode(hasText("Planned Bills"))
            }
        ) {
            BudgetsScreen(
                state = st,
                onOpenDrawer = {},
                onShiftMonth = {},
                onJumpToToday = {},
                onOpenCsvHub = {},
                onOpenConfigDialog = {},
                onOpenInsights = {},
                onPaydaySplitClick = {},
                onUpdateCategoryBudget = { _, _ -> },
                onAddCategory = { _, _, _, _ -> },
                onRequestPayPlanned = {},
                onAddPlanned = { _, _, _, _, _, _ -> },
                onDeletePlanned = {}
            )
        }
        composeRule.onNodeWithText("Rent & Savings funded").assertExists()
        // Bills are folded by default: individual bills hidden until expanded
        composeRule.onNodeWithText("Internet Bill").assertDoesNotExist()
        composeRule.onNodeWithText("Planned Bills").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Internet Bill"))
        composeRule.onNodeWithText("Internet Bill").assertExists()
    }

    private fun ukMonzoState(): MizanUiState {
        val cycle = BudgetCycle.forDate(LocalDate.of(2026, 11, 1), 1)
        val weeks = cycle.weeks()
        val zone = ZoneId.systemDefault()
        val nowMs = LocalDate.of(2026, 11, 2).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

        val mainBank = AccountEntity(id = 1, name = "Main Bank", iconKey = "bank", colorHex = 0xFF0B6B4F, initialBalance = 0.0, currency = "GBP", isSpace = false)
        val monzo = AccountEntity(id = 2, name = "Monzo", iconKey = "card", colorHex = 0xFF3E52A1, initialBalance = 0.0, currency = "GBP", isSpace = false)
        val rentPot = AccountEntity(id = 3, name = "Rent Pot", iconKey = "rent", colorHex = 0xFF3E52A1, initialBalance = 0.0, currency = "GBP", isSpace = true, targetAmount = 950.0)
        val savPot = AccountEntity(id = 4, name = "Savings Pot", iconKey = "savings", colorHex = 0xFF7D3E8A, initialBalance = 0.0, currency = "GBP", isSpace = true, targetAmount = 300.0)

        val mainAccounts = listOf(
            AccountWithBalance(mainBank, 1100.0),
            AccountWithBalance(monzo, 280.0)
        )
        val spaces = listOf(
            AccountWithBalance(rentPot, 950.0),
            AccountWithBalance(savPot, 300.0)
        )
        val cats = listOf(
            CategoryEntity(id = 1, name = "Groceries", iconKey = "groceries", colorHex = 0xFF0B6B4F, monthlyBudget = 320.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 0),
            CategoryEntity(id = 2, name = "Transport", iconKey = "transport", colorHex = 0xFF3E52A1, monthlyBudget = 160.0, pocketGroup = PocketGroup.POCKET_3, sortOrder = 1),
            CategoryEntity(id = 3, name = "Bills & Fees", iconKey = "bills", colorHex = 0xFF7D3E8A, monthlyBudget = 670.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 2),
            CategoryEntity(id = 4, name = "Pets", iconKey = "pets", colorHex = 0xFF006874, monthlyBudget = 200.0, pocketGroup = PocketGroup.POCKET_2, sortOrder = 3, isFlexiblePot = true)
        )
        val weeklyByWeek = (1..4).associateWith { wk ->
            cats.filter { it.pocketGroup == PocketGroup.POCKET_3 }.map { cat ->
                val spentMap = if (cat.id == 1L) mapOf(1 to 45.0) else emptyMap()
                BudgetRules.computeWeeklyCategoryStatus(cat, wk, spentMap)
            }
        }
        val txs = listOf(
            TransactionEntity(id = 1, timestampMillis = nowMs - 3_600_000L, title = "Aldi Weekly Shop", categoryId = 1, accountId = 2, amount = 45.0, type = TxType.EXPENSE, currency = "GBP"),
            TransactionEntity(id = 2, timestampMillis = nowMs - 7_200_000L, title = "Payday → Rent Pot", categoryId = null, accountId = 1, toAccountId = 3, amount = 950.0, type = TxType.TRANSFER, currency = "GBP"),
            TransactionEntity(id = 3, timestampMillis = nowMs - 86_400_000L, title = "Monthly Salary", categoryId = null, accountId = 1, amount = 2600.0, type = TxType.INCOME, currency = "GBP")
        )
        val dailyPoints = (0 until 30).map { offset ->
            val d = cycle.start.plusDays(offset.toLong())
            DailyPoint(d.dayOfMonth, d, if (offset == 1) 45.0 else 0.0, if (offset == 1) 1 else 0)
        }
        return MizanUiState(
            currentCycle = cycle,
            cycleWeeks = weeks,
            activeCycleWeekNumber = 1,
            isCurrentActiveCycle = true,
            config = BudgetConfigEntity(
                monthlyIncome = 2600.0,
                rentAmount = 950.0,
                savingsGoal = 300.0,
                currency = "GBP",
                weeklyTransferDays = "1, 8, 16, 24",
                monthStartDay = 1,
                countryCode = "GB",
                city = "Manchester",
                currencySymbol = "£",
                weeklyCardName = "Monzo",
                vaultsLabel = "Monzo Pots",
                onboardingCompleted = true
            ),
            accounts = mainAccounts + spaces,
            mainAccounts = mainAccounts,
            spaces = spaces,
            totalSpacesBalance = 1250.0,
            spendableCash = 1380.0,
            unfundedSpacesReserve = 0.0,
            freeAfterReserves = 1380.0,
            paydaySplitDoneThisCycle = true,
            categories = cats,
            allTransactions = txs,
            monthTransactions = txs,
            categorySpending = cats.map { c ->
                val spent = if (c.id == 1L) 45.0 else 0.0
                CategorySpending(c, spent = spent, txCount = if (spent > 0.0) 1 else 0)
            },
            categoryWeekSpent = mapOf(1L to mapOf(1 to 45.0)),
            weeklyCategoriesByWeek = weeklyByWeek,
            currentWeekSpent = 45.0,
            currentWeekEffectiveCap = 120.0,
            currentWeekRemaining = 75.0,
            dailyPoints = dailyPoints,
            plannedPayments = emptyList(),
            groceryItems = emptyList(),
            monthTotalExpense = 45.0,
            monthNonRentExpense = 45.0,
            monthTotalIncome = 2600.0,
            nonRentBudgetTotal = 1350.0,
            pocket2Budget = 870.0,
            pocket2Spent = 0.0,
            pocket3Budget = 480.0,
            pocket3Spent = 45.0,
            dailySafeToSpend = 46.0,
            totalNetWorth = 2630.0
        )
    }

    @Test
    fun captureOnboardingWizardStep1() {
        renderAndSave("07_wizard_step1", dark = false) {
            OnboardingWizardScreen(
                isRerun = false,
                onApplyPlan = { _, _ -> true }
            )
        }
        composeRule.onNodeWithText("Step 1 of 5").assertExists()
        composeRule.onAllNodesWithText("Country & Currency", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("Select your country", substring = true).onFirst().assertExists()
    }

    @Test
    fun captureRedesignedInsightsAndWizardSteps() {
        val base = sampleState().copy(
            prevCycleNonRentExpense = 1020.0,
            weeklyExpenseTotals = listOf(877.5, 620.0, 0.0, 0.0),
            cycleDaysElapsed = 5
        )
        renderAndSave("10_insights_v25", dark = false) {
            TransactionsScreen(
                state = base,
                onBack = {},
                onShiftMonth = {},
                onJumpToToday = {},
                onOpenCsvHub = {},
                onTransactionClick = {}
            )
        }
        composeRule.onNodeWithText("Spending Pace").assertExists()
        composeRule.onNodeWithText("Daily Avg").assertExists()
    }

    @Test
    fun captureHomeLowerV25() {
        val st = sampleState()
        renderAndSave("11_home_lower_v25", dark = false, afterCompose = {
            composeRule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Week 1 Grocery Run", substring = true))
        }) {
            HomeScreen(
                state = st,
                onOpenDrawer = {}, onOpenGuide = {}, onShiftMonth = {}, onJumpToToday = {},
                onOpenCycleSettings = {}, onAccountClick = {}, onSpaceClick = {}, onAddSpaceClick = {},
                onPaydaySplitClick = {}, onOpenWeeklyTopUp = {}, onOpenWeeklyBudget = {},
                onTransactionClick = {}, onOpenInsights = {}
            )
            MizanGooglePhotosBottomBar(true, MizanTab.HOME, {}, {}, Modifier.align(Alignment.BottomCenter))
        }
    }

    @Test
    fun captureHomeDarkV25() {
        val st = sampleState()
        renderAndSave("12_home_dark_v25", dark = true) {
            HomeScreen(
                state = st,
                onOpenDrawer = {}, onOpenGuide = {}, onShiftMonth = {}, onJumpToToday = {},
                onOpenCycleSettings = {}, onAccountClick = {}, onSpaceClick = {}, onAddSpaceClick = {},
                onPaydaySplitClick = {}, onOpenWeeklyTopUp = {}, onOpenWeeklyBudget = {},
                onTransactionClick = {}, onOpenInsights = {}
            )
            MizanGooglePhotosBottomBar(true, MizanTab.HOME, {}, {}, Modifier.align(Alignment.BottomCenter))
        }
    }

    private fun universalWizardProfile() = com.mizan.budget.data.onboarding.OnboardingProfile.universalFresh().copy(
        monthlyIncome = 3200.0,
        rentAmount = 1000.0,
        savingsGoal = 500.0
    )

    @Test
    fun captureWizardStep2V25() {
        renderAndSave("13_wizard_step2_v25", dark = false, afterCompose = {
            composeRule.onNodeWithText("Next Step").performClick()
            composeRule.waitForIdle()
        }) {
            OnboardingWizardScreen(
                isRerun = false,
                initialProfile = universalWizardProfile(),
                onApplyPlan = { _, _ -> true }
            )
        }
        composeRule.onNodeWithText("Step 2 of 5").assertExists()
        composeRule.onAllNodesWithText("Main Bank", substring = true).onFirst().assertExists()
    }

    @Test
    fun captureWizardStep3V25() {
        renderAndSave("14_wizard_step3_v25", dark = false, afterCompose = {
            repeat(2) { composeRule.onNodeWithText("Next Step").performClick(); composeRule.waitForIdle() }
        }) {
            OnboardingWizardScreen(
                isRerun = false,
                initialProfile = universalWizardProfile(),
                onApplyPlan = { _, _ -> true }
            )
        }
        composeRule.onNodeWithText("Step 3 of 5").assertExists()
        composeRule.onAllNodesWithText("Groceries", substring = true).onFirst().assertExists()
    }

    @Test
    fun captureWizardStep4V25() {
        renderAndSave("15_wizard_step4_v25", dark = false, afterCompose = {
            repeat(3) { composeRule.onNodeWithText("Next Step").performClick(); composeRule.waitForIdle() }
        }) {
            OnboardingWizardScreen(
                isRerun = false,
                initialProfile = universalWizardProfile(),
                onApplyPlan = { _, _ -> true }
            )
        }
        composeRule.onNodeWithText("Step 4 of 5").assertExists()
        composeRule.onAllNodesWithText("Air Fryer", substring = true).onFirst().assertExists()
    }

    @Test
    fun captureWizardStep5V25() {
        renderAndSave("16_wizard_step5_v25", dark = false, afterCompose = {
            repeat(3) { composeRule.onNodeWithText("Next Step").performClick(); composeRule.waitForIdle() }
            composeRule.onNodeWithText("Continue to AI Bridge").performClick()
            composeRule.waitForIdle()
        }) {
            OnboardingWizardScreen(
                isRerun = false,
                initialProfile = universalWizardProfile(),
                onApplyPlan = { _, _ -> true }
            )
        }
        composeRule.onNodeWithText("Step 5 of 5").assertExists()
    }

    @Test
    fun captureBudgetFullMonthV25() {
        val st = sampleState()
        renderAndSave("17_budget_full_month_v25", dark = false, afterCompose = {
            composeRule.onNodeWithText("Full Month").performClick()
            composeRule.waitForIdle()
        }) {
            BudgetsScreen(
                state = st,
                onOpenDrawer = {},
                onShiftMonth = {},
                onJumpToToday = {},
                onOpenCsvHub = {},
                onOpenConfigDialog = {},
                onOpenInsights = {},
                onPaydaySplitClick = {},
                onUpdateCategoryBudget = { _, _ -> },
                onAddCategory = { _, _, _, _ -> },
                onRequestPayPlanned = {},
                onAddPlanned = { _, _, _, _, _, _ -> },
                onDeletePlanned = {}
            )
            MizanGooglePhotosBottomBar(true, MizanTab.BUDGETS, {}, {}, Modifier.align(Alignment.BottomCenter))
        }
        composeRule.onAllNodesWithText("Pets", substring = true).onFirst().assertExists()
    }

    @Test
    fun captureHomeInGbpMonzoCurrency() {
        val st = ukMonzoState()
        renderAndSave("08_home_uk_gbp", dark = false) {
            CompositionLocalProvider(LocalCurrency provides CurrencyDisplay("GBP", "£", true)) {
                HomeScreen(
                    state = st,
                    onOpenDrawer = {},
                    onOpenGuide = {},
                    onShiftMonth = {},
                    onJumpToToday = {},
                    onOpenCycleSettings = {},
                    onAccountClick = {},
                    onSpaceClick = {},
                    onAddSpaceClick = {},
                    onPaydaySplitClick = {},
                    onOpenWeeklyTopUp = {},
                    onOpenWeeklyBudget = {},
                    onTransactionClick = {},
                    onOpenInsights = {}
                )
                MizanGooglePhotosBottomBar(
                    visible = true,
                    currentTab = MizanTab.HOME,
                    onSelectTab = {},
                    onFabClick = {},
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
        composeRule.onAllNodesWithText("£", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("Monzo", substring = true).onFirst().assertExists()
        composeRule.onAllNodesWithText("EGP", substring = true).assertCountEquals(0)
    }

    @Test
    fun captureKitchenWeekPlanMacrosAndCalories() {
        val fullGroceries = DefaultSeedData.defaultGroceriesList().mapIndexed { idx, item -> item.copy(id = idx + 1L) }
        val base = sampleState()
        val st = base.copy(
            config = base.config.copy(dailyCalorieTarget = 2000, dailyProteinTarget = 140),
            groceryItems = fullGroceries
        )
        renderAndSave(
            name = "09_kitchen_macros",
            dark = false,
            afterCompose = {
                composeRule.onNodeWithText("Week Plan").performClick()
                composeRule.waitForIdle()
                composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("kcal", substring = true))
            }
        ) {
            GroceriesScreen(
                state = st,
                selectedWeek = 1,
                onSelectWeek = {},
                showAddGroceryDialog = false,
                onDismissAddGrocery = {},
                onRequestAddGrocery = {},
                onOpenDrawer = {},
                onImportCsvClick = {},
                onToggleItem = {},
                onAddItem = { _, _, _, _, _ -> },
                onUpdateItem = {},
                onDeleteItem = {},
                onUncheckWeek = {},
                onRestoreItem = { _, _ -> },
                onRestoreAllBought = {},
                onLogCheckedToExpenses = { _, _, _, _, _, _ -> },
                onAddRecipeIngredients = { _, _ -> }
            )
            MizanGooglePhotosBottomBar(
                visible = true,
                currentTab = MizanTab.KITCHEN,
                onSelectTab = {},
                onFabClick = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        composeRule.onAllNodesWithText("kcal", substring = true).onFirst().assertExists()
    }
}
