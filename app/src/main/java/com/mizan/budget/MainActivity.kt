package com.mizan.budget

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mizan.budget.data.local.PlannedPaymentEntity
import com.mizan.budget.data.local.TransactionEntity
import com.mizan.budget.data.onboarding.CountryProfiles
import com.mizan.budget.data.onboarding.OnboardingProfile
import com.mizan.budget.ui.MizanViewModel
import com.mizan.budget.ui.components.*
import com.mizan.budget.ui.screens.BudgetsScreen
import com.mizan.budget.ui.screens.EditConfigDialog
import com.mizan.budget.ui.screens.GroceriesScreen
import com.mizan.budget.ui.screens.HomeScreen
import com.mizan.budget.ui.screens.OnboardingWizardScreen
import com.mizan.budget.ui.screens.TransactionsScreen
import com.mizan.budget.ui.theme.CurrencyDisplay
import com.mizan.budget.ui.theme.LocalCurrency
import com.mizan.budget.ui.theme.MizanTheme
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.mizanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MizanTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    BUDGETS("Budget", Icons.Rounded.AccountBalanceWallet),
    KITCHEN("Kitchen", Icons.Rounded.Restaurant)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MizanApplication
        val prefs = getSharedPreferences("mizan_prefs", Context.MODE_PRIVATE)

        setContent {
            var dynamicColor by remember { mutableStateOf(prefs.getBoolean("dynamic_color", false)) }
            val initiallyShowGuide = remember { !prefs.getBoolean("seen_guide_v1", false) }

            MizanTheme(dynamicColor = dynamicColor) {
                val vm: MizanViewModel = viewModel(factory = MizanViewModel.Factory(app.repository))
                MizanAppRoot(
                    vm = vm,
                    dynamicColorEnabled = dynamicColor,
                    initiallyShowGuide = initiallyShowGuide,
                    onMarkGuideSeen = { prefs.edit().putBoolean("seen_guide_v1", true).apply() },
                    onToggleDynamicColor = { enabled ->
                        dynamicColor = enabled
                        prefs.edit().putBoolean("dynamic_color", enabled).apply()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MizanAppRoot(
    vm: MizanViewModel,
    dynamicColorEnabled: Boolean,
    initiallyShowGuide: Boolean,
    onMarkGuideSeen: () -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors

    val sym = state.config.currencySymbol.ifBlank { state.config.currency }
    val curDisplay = CurrencyDisplay(
        code = state.config.currency,
        symbol = sym,
        isPrefix = CountryProfiles.isPrefixSymbol(state.config.currency, sym)
    )

    var showOnboardingWizard by rememberSaveable { mutableStateOf(false) }
    var currentTabOrdinal by rememberSaveable { mutableIntStateOf(MizanTab.HOME.ordinal) }
    val currentTab = MizanTab.entries.getOrElse(currentTabOrdinal) { MizanTab.HOME }
    var showingInsights by rememberSaveable { mutableStateOf(false) }

    // Hoisted Kitchen state auto-initialized to the current billing cycle week (1..4)
    var kitchenSelectedWeek by rememberSaveable { mutableIntStateOf(state.activeCycleWeekNumber.coerceIn(1, 4)) }
    var syncedInitialWeek by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.activeCycleWeekNumber, state.isCurrentActiveCycle) {
        if (!syncedInitialWeek && state.isCurrentActiveCycle) {
            kitchenSelectedWeek = state.activeCycleWeekNumber.coerceIn(1, 4)
            syncedInitialWeek = true
        }
    }
    var showAddGroceryDialog by remember { mutableStateOf(false) }

    var showAddSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showCsvHub by remember { mutableStateOf(false) }
    var showConfigDialog by remember { mutableStateOf(false) }
    var selectedSpaceId by remember { mutableStateOf<Long?>(null) }
    var showAddSpaceSheet by remember { mutableStateOf(false) }
    var showPaydaySplitSheet by remember { mutableStateOf(false) }
    var showWeeklyTopUpSheet by remember { mutableStateOf(false) }
    var confirmingBill by remember { mutableStateOf<PlannedPaymentEntity?>(null) }
    var showGuideSheet by remember { mutableStateOf(initiallyShowGuide) }
    var editingAccountId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        vm.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }
                if (bytes != null) vm.importCsv(bytes) else vm.notifyMessage("Could not read selected file")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) { vm.buildExportCsvBytes() }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    }
                    vm.notifyMessage("Exported clean Transactions CSV")
                } catch (e: Exception) {
                    vm.notifyMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val exportPlanCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) { vm.buildExportPlanCsvBytes() }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    }
                    vm.notifyMessage("Exported Budget Plan CSV")
                } catch (e: Exception) {
                    vm.notifyMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val exportPlanJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) { vm.buildExportPlanJsonBytes() }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    }
                    vm.notifyMessage("Exported grove-plan-v1.json")
                } catch (e: Exception) {
                    vm.notifyMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val launchImport = {
        importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*", "*/*"))
    }
    val launchExportTx = {
        exportCsvLauncher.launch("GroveTransactions-${state.currentCycle.start}.csv")
    }
    val launchExportPlan = {
        exportPlanCsvLauncher.launch("GroveBudgetPlan.csv")
    }
    val openDrawer = { scope.launch { drawerState.open() }; Unit }

    CompositionLocalProvider(LocalCurrency provides curDisplay) {
        when {
            !state.isLoaded -> {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {}
            }

            !state.onboardingCompleted || showOnboardingWizard -> {
                val cfg = state.config
                val initialProfile = remember(cfg, state.onboardingCompleted, state.mainAccounts) {
                    if (state.onboardingCompleted) {
                        val preset = CountryProfiles.byCode(cfg.countryCode)
                        val bankAccName = state.mainAccounts.firstOrNull {
                            it.account.iconKey.equals("bank", ignoreCase = true)
                        }?.account?.name
                            ?: state.mainAccounts.firstOrNull {
                                !it.account.name.equals(cfg.weeklyCardName, ignoreCase = true) &&
                                    !it.account.name.equals("Cash", ignoreCase = true)
                            }?.account?.name
                            ?: preset.defaultBankName
                        val hasCash = state.mainAccounts.any {
                            it.account.iconKey.equals("cash", ignoreCase = true) ||
                                it.account.name.equals("Cash", ignoreCase = true)
                        }
                        val parsedAppliances = cfg.appliancesCsv
                            .split(',')
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .toSet()
                        OnboardingProfile(
                            countryCode = cfg.countryCode.ifBlank { "EG" },
                            countryName = preset.name,
                            city = cfg.city.ifBlank { preset.defaultCity },
                            currencyCode = cfg.currency.ifBlank { preset.currencyCode },
                            currencySymbol = cfg.currencySymbol.ifBlank { cfg.currency.ifBlank { preset.currencySymbol } },
                            monthlyIncome = cfg.monthlyIncome,
                            monthStartDay = cfg.monthStartDay.coerceIn(1, 28),
                            rentAmount = cfg.rentAmount,
                            savingsGoal = cfg.savingsGoal,
                            bankName = bankAccName,
                            weeklyCardName = cfg.weeklyCardName.ifBlank { preset.defaultWeeklyCardName },
                            includeCash = hasCash,
                            vaultsLabel = cfg.vaultsLabel.ifBlank { preset.defaultVaultsLabel },
                            appliances = parsedAppliances.ifEmpty { setOf("Air Fryer", "Microwave", "Rice Cooker") },
                            dailyCalorieTarget = cfg.dailyCalorieTarget,
                            dailyProteinTarget = cfg.dailyProteinTarget,
                            foodNotes = cfg.dietNotes
                        )
                    } else {
                        OnboardingProfile.universalFresh()
                    }
                }
                OnboardingWizardScreen(
                    isRerun = state.onboardingCompleted,
                    initialProfile = initialProfile,
                    onClose = if (state.onboardingCompleted) ({ showOnboardingWizard = false }) else null,
                    onApplyPlan = { plan, mode ->
                        val ok = vm.applyImportedPlan(plan, mode)
                        if (ok) showOnboardingWizard = false
                        ok
                    }
                )
            }

            else -> {
                BackHandler(enabled = showingInsights || drawerState.isOpen) {
                    when {
                        drawerState.isOpen -> scope.launch { drawerState.close() }
                        showingInsights -> showingInsights = false
                    }
                }

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = scheme.surfaceContainerLow,
                            drawerShape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp),
                            modifier = Modifier.width(312.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                // Top Brand Identity Bento Card
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = scheme.primaryContainer,
                                    contentColor = scheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ExpressiveShapeBadge(
                                                polygon = MaterialShapes.Cookie9Sided,
                                                containerColor = scheme.primary,
                                                size = 44.dp
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Eco,
                                                    contentDescription = null,
                                                    tint = scheme.onPrimary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            Column {
                                                Text("Grove", style = MaterialTheme.typography.headlineSmall)
                                                Text(
                                                    state.currentCycle.formatLabel(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = scheme.onPrimaryContainer.copy(alpha = 0.78f)
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = CircleShape,
                                            color = scheme.surfaceContainerLowest.copy(alpha = 0.78f),
                                            contentColor = scheme.onSurface
                                        ) {
                                            Text(
                                                text = "Net Worth · ${formatCurrency(state.totalNetWorth)}",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(4.dp))

                                val itemColors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = scheme.secondaryContainer,
                                    selectedIconColor = scheme.onSecondaryContainer,
                                    selectedTextColor = scheme.onSecondaryContainer,
                                    unselectedIconColor = scheme.onSurfaceVariant,
                                    unselectedTextColor = scheme.onSurface
                                )

                                MizanTab.entries.forEach { tab ->
                                    NavigationDrawerItem(
                                        label = { Text(tab.label, style = MaterialTheme.typography.titleSmall) },
                                        icon = { Icon(tab.icon, contentDescription = null) },
                                        selected = !showingInsights && currentTab == tab,
                                        colors = itemColors,
                                        shape = CircleShape,
                                        onClick = {
                                            showingInsights = false
                                            currentTabOrdinal = tab.ordinal
                                            scope.launch { drawerState.close() }
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                    )
                                }

                                NavigationDrawerItem(
                                    label = { Text("Activity & Insights", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.Rounded.DonutLarge, contentDescription = null) },
                                    selected = showingInsights,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        showingInsights = true
                                        scope.launch { drawerState.close() }
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                HorizontalDivider(
                                    color = scheme.outlineVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                )

                                Text(
                                    text = "TOOLS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 28.dp, bottom = 6.dp)
                                )

                                NavigationDrawerItem(
                                    label = { Text("Payday Split", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.Rounded.Bolt, contentDescription = null) },
                                    badge = {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (state.paydaySplitDoneThisCycle) ext.incomeContainer else scheme.tertiaryContainer,
                                            contentColor = if (state.paydaySplitDoneThisCycle) ext.onIncomeContainer else scheme.onTertiaryContainer
                                        ) {
                                            Text(
                                                text = if (state.paydaySplitDoneThisCycle) "Done" else "Pending",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                    },
                                    selected = false,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showPaydaySplitSheet = true
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                NavigationDrawerItem(
                                    label = { Text("CSV Import & Export", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                                    selected = false,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showCsvHub = true
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                NavigationDrawerItem(
                                    label = { Text("Plan & Cycle Settings", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                    selected = false,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showConfigDialog = true
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                NavigationDrawerItem(
                                    label = { Text("AI Setup Wizard", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                    selected = false,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showOnboardingWizard = true
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                NavigationDrawerItem(
                                    label = { Text("Export Plan JSON", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.Rounded.Code, contentDescription = null) },
                                    selected = false,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        exportPlanJsonLauncher.launch("grove-plan-v1.json")
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                NavigationDrawerItem(
                                    label = { Text("How Grove Works (Guide)", style = MaterialTheme.typography.titleSmall) },
                                    icon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null) },
                                    selected = false,
                                    colors = itemColors,
                                    shape = CircleShape,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        showGuideSheet = true
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                ) {
        // Edge-to-edge root Box: content scrolls behind Google Photos Floating Bottom Bar
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = scheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (!showingInsights) 86.dp else 16.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = RoundedCornerShape(20.dp),
                            containerColor = scheme.inverseSurface,
                            contentColor = scheme.inverseOnSurface,
                            actionColor = scheme.inversePrimary
                        )
                    }
                },
                floatingActionButton = {
                    if (showingInsights) {
                        FloatingActionButton(
                            onClick = {
                                editingTransaction = null
                                showAddSheet = true
                            },
                            shape = CircleShape,
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .size(58.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add transaction")
                        }
                    }
                }
            ) { _ ->
                val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                AnimatedContent(
                    targetState = Pair(showingInsights, currentTab),
                    transitionSpec = {
                        fadeIn(fastEffects) togetherWith fadeOut(fastEffects)
                    },
                    label = "rootScreen"
                ) { (insights, tab) ->
                    if (insights) {
                        TransactionsScreen(
                            state = state,
                            onBack = { showingInsights = false },
                            onShiftMonth = vm::shiftMonth,
                            onJumpToToday = vm::jumpToToday,
                            onOpenCsvHub = { showCsvHub = true },
                            onTransactionClick = { tx ->
                                editingTransaction = tx
                                showAddSheet = true
                            }
                        )
                    } else {
                        when (tab) {
                            MizanTab.HOME -> HomeScreen(
                                state = state,
                                onOpenDrawer = openDrawer,
                                onOpenGuide = { showGuideSheet = true },
                                onShiftMonth = vm::shiftMonth,
                                onJumpToToday = vm::jumpToToday,
                                onOpenCycleSettings = { showConfigDialog = true },
                                onAccountClick = { acc -> editingAccountId = acc.account.id },
                                onSpaceClick = { sp -> selectedSpaceId = sp.account.id },
                                onAddSpaceClick = { showAddSpaceSheet = true },
                                onPaydaySplitClick = { showPaydaySplitSheet = true },
                                onOpenWeeklyTopUp = { showWeeklyTopUpSheet = true },
                                onOpenWeeklyBudget = { currentTabOrdinal = MizanTab.BUDGETS.ordinal },
                                onTransactionClick = { tx ->
                                    editingTransaction = tx
                                    showAddSheet = true
                                },
                                onOpenInsights = { showingInsights = true }
                            )

                            MizanTab.BUDGETS -> BudgetsScreen(
                                state = state,
                                onOpenDrawer = openDrawer,
                                onShiftMonth = vm::shiftMonth,
                                onJumpToToday = vm::jumpToToday,
                                onOpenCsvHub = { showCsvHub = true },
                                onOpenConfigDialog = { showConfigDialog = true },
                                onOpenInsights = { showingInsights = true },
                                onPaydaySplitClick = { showPaydaySplitSheet = true },
                                onUpdateCategoryBudget = vm::updateCategoryBudget,
                                onAddCategory = vm::addCategory,
                                onRequestPayPlanned = { bill -> confirmingBill = bill },
                                onAddPlanned = vm::addPlannedPayment,
                                onDeletePlanned = vm::deletePlannedPayment,
                                onLogFlexibleSpend = vm::logFlexibleSpend,
                                onToggleCategoryFlexible = { cat, flex ->
                                    vm.updateCategoryBudget(cat, cat.monthlyBudget, flex)
                                }
                            )

                            MizanTab.KITCHEN -> GroceriesScreen(
                                state = state,
                                selectedWeek = kitchenSelectedWeek,
                                onSelectWeek = { kitchenSelectedWeek = it },
                                showAddGroceryDialog = showAddGroceryDialog,
                                onDismissAddGrocery = { showAddGroceryDialog = false },
                                onRequestAddGrocery = { showAddGroceryDialog = true },
                                onOpenDrawer = openDrawer,
                                onImportCsvClick = launchImport,
                                onToggleItem = vm::toggleGrocery,
                                onAddItem = vm::addGroceryItem,
                                onUpdateItem = vm::updateGroceryItem,
                                onDeleteItem = vm::deleteGroceryItem,
                                onUncheckWeek = vm::uncheckWeek,
                                onRestoreItem = vm::restoreGroceryItem,
                                onRestoreAllBought = vm::restoreAllBoughtForWeek,
                                onLogCheckedToExpenses = { wk, items, finalAmt, accId, note, onSuccess ->
                                    scope.launch {
                                        if (vm.logCheckedGroceries(wk, items, finalAmt, accId, note)) {
                                            onSuccess()
                                        }
                                    }
                                },
                                onAddRecipeIngredients = vm::addRecipeIngredientsToWeek
                            )
                        }
                    }
                }
            }

            // Google Photos–style Floating Navigation Capsule + Detached Contextual Action FAB
            MizanGooglePhotosBottomBar(
                visible = !showingInsights,
                currentTab = currentTab,
                onSelectTab = { currentTabOrdinal = it.ordinal },
                onFabClick = {
                    if (currentTab == MizanTab.KITCHEN) {
                        showAddGroceryDialog = true
                    } else {
                        editingTransaction = null
                        showAddSheet = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    // Modal Sheets & Dialogs
    if (showAddSheet) {
        AddEditTransactionSheet(
            editing = editingTransaction,
            accounts = state.accounts,
            categories = state.categories,
            onDismiss = {
                showAddSheet = false
                editingTransaction = null
            },
            onSave = { tx ->
                scope.launch {
                    if (vm.saveTransaction(tx)) {
                        showAddSheet = false
                        editingTransaction = null
                    }
                }
            },
            onDelete = { tx ->
                scope.launch {
                    if (vm.deleteTransaction(tx)) {
                        showAddSheet = false
                        editingTransaction = null
                    }
                }
            }
        )
    }

    if (showCsvHub) {
        CsvDataHubSheet(
            onDismiss = { showCsvHub = false },
            onImportAnyCsv = launchImport,
            onExportTransactionsCsv = launchExportTx,
            onExportBudgetPlanCsv = launchExportPlan
        )
    }

    if (showConfigDialog) {
        EditConfigDialog(
            config = state.config,
            dynamicColorEnabled = dynamicColorEnabled,
            onToggleDynamicColor = onToggleDynamicColor,
            onDismiss = { showConfigDialog = false },
            onSave = { inc, rent, sav, startDay ->
                vm.saveBudgetConfig(inc, rent, sav, startDay)
                showConfigDialog = false
            }
        )
    }

    val liveSelectedSpace = selectedSpaceId?.let { id -> state.spaces.firstOrNull { it.account.id == id } }
    if (liveSelectedSpace != null) {
        SpaceTransferSheet(
            space = liveSelectedSpace,
            mainAccounts = state.mainAccounts,
            onDismiss = { selectedSpaceId = null },
            onConfirmTransfer = { fromId, toId, amt, title ->
                scope.launch {
                    if (vm.transferToSpace(fromId, toId, amt, title)) {
                        selectedSpaceId = null
                    }
                }
            },
            onUpdateTarget = { acc, newTarget ->
                vm.updateSpaceTarget(acc, newTarget)
            }
        )
    }

    if (showAddSpaceSheet) {
        AddSpaceSheet(
            vaultsLabel = state.config.vaultsLabel,
            onDismiss = { showAddSpaceSheet = false },
            onCreate = { name, target, colorHex, iconKey ->
                vm.createSpace(name, target, colorHex, iconKey)
                showAddSpaceSheet = false
            }
        )
    }

    if (showPaydaySplitSheet) {
        PaydaySplitSheet(
            mainAccounts = state.mainAccounts,
            defaultRent = state.config.rentAmount,
            defaultSavings = state.config.savingsGoal,
            alreadySplitThisCycle = state.paydaySplitDoneThisCycle,
            cycleLabel = state.currentCycle.formatLabel(),
            onDismiss = { showPaydaySplitSheet = false },
            onConfirmSplit = { fromId, rentAmt, savAmt ->
                scope.launch {
                    if (vm.runPaydaySplit(fromId, rentAmt, savAmt)) {
                        showPaydaySplitSheet = false
                    }
                }
            }
        )
    }

    val liveEditingAccount = editingAccountId?.let { id -> state.mainAccounts.firstOrNull { it.account.id == id } }
    if (liveEditingAccount != null) {
        EditAccountBalanceDialog(
            accountWithBalance = liveEditingAccount,
            onDismiss = { editingAccountId = null },
            onSaveBalance = { entity, desired ->
                vm.setAccountBalance(entity, desired)
                editingAccountId = null
            }
        )
    }

    if (showWeeklyTopUpSheet) {
        WeeklyTeldaTopUpSheet(
            suggestedAmount = (state.pocket3Budget / 4.0).coerceAtLeast(0.0),
            mainAccounts = state.mainAccounts,
            weeklyCardName = state.config.weeklyCardName,
            onDismiss = { showWeeklyTopUpSheet = false },
            onConfirmTransfer = { fromId, toId, amt ->
                scope.launch {
                    if (vm.logWeeklyCardTransfer(amt, "Weekly Allowance", fromId, toId)) {
                        showWeeklyTopUpSheet = false
                    }
                }
            }
        )
    }

    confirmingBill?.let { bill ->
        ConfirmBillPaymentSheet(
            bill = bill,
            mainAccounts = state.mainAccounts,
            onDismiss = { confirmingBill = null },
            onConfirm = { amount, accId ->
                scope.launch {
                    if (vm.payPlannedNow(bill, amount, accId)) {
                        confirmingBill = null
                    }
                }
            }
        )
    }

                if (showGuideSheet) {
                    GroveGuideSheet(
                        weeklyCardName = state.config.weeklyCardName,
                        vaultsLabel = state.config.vaultsLabel,
                        onDismiss = {
                            showGuideSheet = false
                            onMarkGuideSeen()
                        }
                    )
                }
            }
        }
    }
}
