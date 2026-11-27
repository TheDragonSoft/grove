package com.mizan.budget.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.data.local.DefaultSeedData
import com.mizan.budget.data.local.GroceryItemEntity
import com.mizan.budget.data.local.KitchenPantry
import com.mizan.budget.data.local.Recipe
import com.mizan.budget.data.local.RecipeCatalog
import com.mizan.budget.data.local.decodeGrocerySplit
import com.mizan.budget.data.local.decodePrepItems
import com.mizan.budget.ui.MizanUiState
import com.mizan.budget.ui.components.*
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencyCode
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private enum class KitchenSubTab(val label: String) {
    SHOPPING("Shopping"),
    RECIPES("Recipes"),
    WEEK_PLAN("Week Plan")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun GroceriesScreen(
    state: MizanUiState,
    selectedWeek: Int,
    onSelectWeek: (Int) -> Unit,
    showAddGroceryDialog: Boolean,
    onDismissAddGrocery: () -> Unit,
    onRequestAddGrocery: () -> Unit,
    onOpenDrawer: () -> Unit,
    onImportCsvClick: () -> Unit,
    onToggleItem: (GroceryItemEntity) -> Unit,
    onAddItem: (name: String, store: String, weekNumber: Int, qty: String, price: Double) -> Unit,
    onUpdateItem: (GroceryItemEntity) -> Unit,
    onDeleteItem: (GroceryItemEntity) -> Unit,
    onUncheckWeek: (Int) -> Unit,
    onRestoreItem: (GroceryItemEntity, Int) -> Unit,
    onRestoreAllBought: (Int) -> Unit,
    onLogCheckedToExpenses: (week: Int, items: List<GroceryItemEntity>, finalAmount: Double, accountId: Long, note: String, onSuccess: () -> Unit) -> Unit,
    onAddRecipeIngredients: (Recipe, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cycleKey = state.currentCycle.key

    var subTabOrdinal by rememberSaveable { mutableIntStateOf(KitchenSubTab.SHOPPING.ordinal) }
    val activeSubTab = KitchenSubTab.entries.getOrElse(subTabOrdinal) { KitchenSubTab.SHOPPING }

    var selectedAppliance by rememberSaveable { mutableStateOf("All") }
    var inspectingRecipe by remember { mutableStateOf<Recipe?>(null) }
    var editingGrocery by remember { mutableStateOf<GroceryItemEntity?>(null) }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var boughtDrawerExpanded by rememberSaveable(selectedWeek) { mutableStateOf(false) }

    val shoppingListState = rememberLazyListState()
    val recipesListState = rememberLazyListState()
    val planListState = rememberLazyListState()

    val allCore = remember(state.groceryItems) {
        state.groceryItems.filter { it.weekNumber == 0 }.sortedBy { it.sortOrder }
    }
    val allRotation = remember(state.groceryItems, selectedWeek) {
        state.groceryItems.filter { it.weekNumber == selectedWeek }.sortedBy { it.sortOrder }
    }
    // Hide items already bought & logged in THIS cycle + week (they stay fresh in Wk 2–4 & next cycle!)
    val remainingCore = remember(allCore, cycleKey, selectedWeek) {
        allCore.filterNot { it.isPurchasedIn(cycleKey, selectedWeek) }
    }
    val remainingRotation = remember(allRotation, cycleKey, selectedWeek) {
        allRotation.filterNot { it.isPurchasedIn(cycleKey, selectedWeek) }
    }
    val boughtThisWeek = remember(allCore, allRotation, cycleKey, selectedWeek) {
        (allCore + allRotation).filter { it.isPurchasedIn(cycleKey, selectedWeek) }
    }
    val remainingCombined = remember(remainingCore, remainingRotation) { remainingCore + remainingRotation }
    val checkedItems = remember(remainingCombined) { remainingCombined.filter { it.isChecked } }
    val checkedTotal = remember(checkedItems) { checkedItems.sumOf { it.unitPrice } }
    val remainingTotal = remember(remainingCombined) { remainingCombined.sumOf { it.unitPrice } }
    val totalItemsForWeek = remainingCombined.size + boughtThisWeek.size
    val progressRatio = if (totalItemsForWeek > 0) {
        (boughtThisWeek.size + checkedItems.size).toFloat() / totalItemsForWeek
    } else 0f

    val selectedWeekObj = state.cycleWeeks.firstOrNull { it.weekNumber == selectedWeek }
    val weekStock = remember(state.groceryItems, selectedWeek, cycleKey) {
        KitchenPantry.stockForWeek(state.groceryItems, selectedWeek, cycleKey)
    }
    val recipes = state.recipes
    val weekMealPlan = remember(selectedWeek, state.mealPlanByWeek) {
        state.mealPlanByWeek[selectedWeek].orEmpty()
    }
    val isBudgetingOnlyEmpty = state.groceryItems.isEmpty() && recipes.isEmpty() && weekMealPlan.isEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        ExpressiveScreenHeader(
            title = "Kitchen",
            onMenuClick = onOpenDrawer,
            trailingContent = {
                ExpressiveCircleIconButton(
                    icon = Icons.Rounded.UploadFile,
                    contentDescription = "Import grocery CSV",
                    onClick = onImportCsvClick
                )
            }
        )

        // Pinned 3-way M3 Expressive Connected Sub-Navigation
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            ExpressiveConnectedButtonGroup(
                items = KitchenSubTab.entries,
                selected = activeSubTab,
                onSelect = { subTabOrdinal = it.ordinal },
                labelOf = { it.label },
                height = 48.dp,
                checkedContainerColor = scheme.tertiaryContainer,
                checkedContentColor = scheme.onTertiaryContainer
            )
        }

        val subTabEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
            targetState = activeSubTab,
            transitionSpec = {
                fadeIn(subTabEffects) togetherWith fadeOut(subTabEffects)
            },
            label = "kitchenSubTab",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                KitchenSubTab.SHOPPING -> {
                    var splitMenuExpanded by remember { mutableStateOf(false) }

                    LazyColumn(
                        state = shoppingListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 120.dp + navBarBottom
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 4-way Connected Week Selector (marking active cycle week)
                        item(key = "shop_weeks") {
                            ExpressiveConnectedButtonGroup(
                                items = listOf(1, 2, 3, 4),
                                selected = selectedWeek,
                                onSelect = onSelectWeek,
                                labelOf = { wk ->
                                    if (wk == state.activeCycleWeekNumber && state.isCurrentActiveCycle) "Wk $wk •" else "Wk $wk"
                                },
                                height = 44.dp,
                                checkedContainerColor = scheme.secondaryContainer,
                                checkedContentColor = scheme.onSecondaryContainer
                            )
                        }

                        // Basket Summary Hero Card + SplitButtonLayout
                        item(key = "shop_hero") {
                            val weekComplete = remainingCombined.isEmpty() && boughtThisWeek.isNotEmpty()
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = if (weekComplete) ext.incomeContainer else scheme.tertiaryContainer,
                                contentColor = if (weekComplete) ext.onIncomeContainer else scheme.onTertiaryContainer,
                                modifier = Modifier.fillMaxWidth()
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
                                        Column {
                                            Text(
                                                text = "Week $selectedWeek Basket",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            if (selectedWeekObj != null) {
                                                Text(
                                                    text = selectedWeekObj.formatShortRange(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = (if (weekComplete) ext.onIncomeContainer else scheme.onTertiaryContainer).copy(alpha = 0.72f)
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = scheme.surfaceContainerLowest.copy(alpha = 0.78f),
                                            contentColor = scheme.onSurface
                                        ) {
                                            Text(
                                                text = if (weekComplete) {
                                                    "All ${boughtThisWeek.size} bought ✓"
                                                } else if (boughtThisWeek.isNotEmpty()) {
                                                    "${boughtThisWeek.size} bought · ${remainingCombined.size} left"
                                                } else {
                                                    "${checkedItems.size} / ${remainingCombined.size} checked"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    if (!weekComplete) {
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = formatCurrency(checkedTotal),
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                )
                                            )
                                            Text(
                                                text = "of ${formatCurrency(remainingTotal)} left",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                color = scheme.onTertiaryContainer.copy(alpha = 0.76f),
                                                modifier = Modifier.padding(bottom = 3.dp)
                                            )
                                        }
                                    }

                                    ExpressiveWavyLinearMeter(
                                        progress = progressRatio,
                                        color = if (weekComplete) ext.income else scheme.tertiary,
                                        trackColor = (if (weekComplete) ext.onIncomeContainer else scheme.onTertiaryContainer).copy(alpha = 0.14f),
                                        height = 10.dp,
                                        wavelength = 24.dp
                                    )

                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        SplitButtonLayout(
                                            modifier = Modifier.fillMaxWidth(),
                                            leadingButton = {
                                                SplitButtonDefaults.LeadingButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        if (weekComplete && selectedWeek < 4) {
                                                            onSelectWeek(selectedWeek + 1)
                                                        } else {
                                                            showCheckoutSheet = true
                                                        }
                                                    },
                                                    enabled = checkedItems.isNotEmpty() || (weekComplete && selectedWeek < 4),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (weekComplete) ext.income else scheme.tertiary,
                                                        contentColor = if (weekComplete) scheme.onPrimary else scheme.onTertiary,
                                                        disabledContainerColor = scheme.surfaceContainerLowest.copy(alpha = 0.45f),
                                                        disabledContentColor = scheme.onTertiaryContainer.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (weekComplete) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.ShoppingCartCheckout,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = when {
                                                            weekComplete && selectedWeek < 4 -> "Preview Week ${selectedWeek + 1}"
                                                            weekComplete -> "Week 4 Complete ✓"
                                                            checkedItems.isNotEmpty() -> "Log Checked (${formatCurrency(checkedTotal)})"
                                                            else -> "Check items to log"
                                                        },
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFeatureSettings = TabularFeatureSettings
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            },
                                            trailingButton = {
                                                SplitButtonDefaults.TrailingButton(
                                                    checked = splitMenuExpanded,
                                                    onCheckedChange = { splitMenuExpanded = it },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (weekComplete) ext.income else scheme.tertiary,
                                                        contentColor = if (weekComplete) scheme.onPrimary else scheme.onTertiary
                                                    ),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = "More basket actions",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        )

                                        DropdownMenu(
                                            expanded = splitMenuExpanded,
                                            onDismissRequest = { splitMenuExpanded = false },
                                            shape = RoundedCornerShape(20.dp)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Add Grocery Item") },
                                                leadingIcon = { Icon(Icons.Rounded.AddShoppingCart, contentDescription = null) },
                                                onClick = {
                                                    splitMenuExpanded = false
                                                    onRequestAddGrocery()
                                                }
                                            )
                                            if (checkedItems.isNotEmpty()) {
                                                DropdownMenuItem(
                                                    text = { Text("Uncheck Selected") },
                                                    leadingIcon = { Icon(Icons.Rounded.RemoveDone, contentDescription = null) },
                                                    onClick = {
                                                        splitMenuExpanded = false
                                                        onUncheckWeek(selectedWeek)
                                                    }
                                                )
                                            }
                                            if (boughtThisWeek.isNotEmpty()) {
                                                DropdownMenuItem(
                                                    text = { Text("Restore All Bought in Wk $selectedWeek") },
                                                    leadingIcon = { Icon(Icons.Rounded.Replay, contentDescription = null) },
                                                    onClick = {
                                                        splitMenuExpanded = false
                                                        onRestoreAllBought(selectedWeek)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Import Grocery CSV") },
                                                leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                                                onClick = {
                                                    splitMenuExpanded = false
                                                    onImportCsvClick()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Empty state card when Kitchen has no items/recipes/plan (Budgeting-only or empty week)
                        if (isBudgetingOnlyEmpty) {
                            item(key = "shop_budgeting_empty") {
                                KitchenEmptyStateCard(
                                    title = "Your Kitchen is Ready",
                                    body = "Add grocery items manually with +, or open AI Setup Wizard from the menu to generate a tailored meal plan & grocery list.",
                                    onAddItem = onRequestAddGrocery,
                                    onOpenMenu = onOpenDrawer
                                )
                            }
                        } else if (remainingCombined.isEmpty() && boughtThisWeek.isEmpty()) {
                            item(key = "shop_week_empty_$selectedWeek") {
                                KitchenEmptyStateCard(
                                    title = "No items in Week $selectedWeek",
                                    body = "Add groceries for Week $selectedWeek or tap Recipes to push ingredients straight into this week's basket.",
                                    onAddItem = onRequestAddGrocery,
                                    onOpenMenu = null
                                )
                            }
                        }

                        // Celebratory Week Complete card when everything in this week has been bought!
                        if (remainingCombined.isEmpty() && boughtThisWeek.isNotEmpty()) {
                            item(key = "shop_complete_$selectedWeek") {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = scheme.surfaceContainerLowest,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ExpressiveShapeBadge(
                                            polygon = MaterialShapes.SoftBurst,
                                            containerColor = ext.incomeContainer,
                                            size = 64.dp
                                        ) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = ext.onIncomeContainer,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                        Text(
                                            text = "Week $selectedWeek Shopping Done!",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = scheme.onSurface
                                        )
                                        Text(
                                            text = "All ${boughtThisWeek.size} items were logged to Groceries. Your weekly core items are already ready for Week ${if (selectedWeek < 4) selectedWeek + 1 else 1} next cycle.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = scheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Weekly Core Remaining List
                        if (remainingCore.isNotEmpty()) {
                            item(key = "shop_core") {
                                GroceryGroupSection(
                                    title = "Weekly Core · ${remainingCore.size} ${if (remainingCore.size == 1) "item" else "items"}",
                                    items = remainingCore,
                                    onToggle = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleItem(it)
                                    },
                                    onEdit = { editingGrocery = it }
                                )
                            }
                        }

                        // Week X Rotation Remaining List
                        if (remainingRotation.isNotEmpty()) {
                            item(key = "shop_rotation_$selectedWeek") {
                                GroceryGroupSection(
                                    title = "Week $selectedWeek Rotation · ${remainingRotation.size} ${if (remainingRotation.size == 1) "item" else "items"}",
                                    items = remainingRotation,
                                    onToggle = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleItem(it)
                                    },
                                    onEdit = { editingGrocery = it }
                                )
                            }
                        }

                        // Collapsible 'Bought in Week X' Drawer (tap any item to Restore!)
                        if (boughtThisWeek.isNotEmpty()) {
                            item(key = "shop_bought_drawer_$selectedWeek") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            boughtDrawerExpanded = !boughtDrawerExpanded
                                        },
                                        shape = RoundedCornerShape(22.dp),
                                        color = scheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Inventory2,
                                                    contentDescription = null,
                                                    tint = ext.income,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "Bought in Week $selectedWeek (${boughtThisWeek.size})",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = scheme.onSurface
                                                )
                                            }
                                            Icon(
                                                imageVector = if (boughtDrawerExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = if (boughtDrawerExpanded) "Collapse bought items" else "Show bought items",
                                                tint = scheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    AnimatedVisibility(visible = boughtDrawerExpanded) {
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            boughtThisWeek.forEachIndexed { idx, item ->
                                                ExpressiveSegmentedRow(
                                                    index = idx,
                                                    count = boughtThisWeek.size,
                                                    containerColor = scheme.surfaceContainerLow,
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onRestoreItem(item, selectedWeek)
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        tint = ext.income,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = item.name,
                                                            style = MaterialTheme.typography.titleMedium.copy(
                                                                textDecoration = TextDecoration.LineThrough
                                                            ),
                                                            color = scheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${item.quantityLabel} · ${formatCurrency(item.unitPrice)}",
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontFeatureSettings = TabularFeatureSettings
                                                            ),
                                                            color = scheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = scheme.surfaceContainerHigh,
                                                        contentColor = scheme.onSurface
                                                    ) {
                                                        Text(
                                                            text = "Restore",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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

                KitchenSubTab.RECIPES -> {
                    val appliances = remember(recipes) {
                        listOf("All") + recipes
                            .flatMap { it.appliances }
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                    }
                    LaunchedEffect(appliances) {
                        if (selectedAppliance !in appliances) {
                            selectedAppliance = "All"
                        }
                    }
                    val filteredRecipes = remember(selectedAppliance, recipes) {
                        if (selectedAppliance == "All") recipes
                        else recipes.filter { r ->
                            r.appliances.any { it.trim().equals(selectedAppliance, ignoreCase = true) }
                        }
                    }

                    LazyColumn(
                        state = recipesListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp + navBarBottom),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (recipes.isEmpty()) {
                            item(key = "recipes_empty") {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    KitchenEmptyStateCard(
                                        title = if (isBudgetingOnlyEmpty) "No Recipes Yet" else "No Recipes Added",
                                        body = if (isBudgetingOnlyEmpty) {
                                            "You can add grocery items manually, or open AI Setup Wizard from the menu to generate a tailored meal plan, recipes & grocery list!"
                                        } else {
                                            "Open AI Setup Wizard from the menu to generate recipes matched to your appliances and budget."
                                        },
                                        onAddItem = if (isBudgetingOnlyEmpty) onRequestAddGrocery else null,
                                        onOpenMenu = onOpenDrawer
                                    )
                                }
                            }
                        } else {
                            item(key = "recipe_filters") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(appliances) { app ->
                                        val selected = app == selectedAppliance
                                        val label = if (app == "All") "All (${recipes.size})" else app
                                        TonalToggleButton(
                                            checked = selected,
                                            onCheckedChange = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedAppliance = app
                                            },
                                            shapes = ToggleButtonDefaults.shapes(
                                                shape = CircleShape,
                                                pressedShape = RoundedCornerShape(14.dp),
                                                checkedShape = CircleShape
                                            ),
                                            colors = ToggleButtonDefaults.tonalToggleButtonColors(
                                                containerColor = scheme.surfaceContainerHigh,
                                                contentColor = scheme.onSurfaceVariant,
                                                checkedContainerColor = scheme.tertiaryContainer,
                                                checkedContentColor = scheme.onTertiaryContainer
                                            ),
                                            modifier = Modifier.height(42.dp)
                                        ) {
                                            Text(label, style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                }
                            }

                            items(filteredRecipes, key = { "rec_${it.id}" }) { recipe ->
                                val primaryApp = recipe.appliances.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Kitchen"
                                val (shapePoly, emblemBg, emblemFg, emblemIcon) = when {
                                    primaryApp.contains("Air Fryer", true) || primaryApp.contains("Oven", true) || primaryApp.contains("Grill", true) -> Quad(
                                        MaterialShapes.Sunny,
                                        scheme.tertiaryContainer,
                                        scheme.onTertiaryContainer,
                                        Icons.Rounded.LocalFireDepartment
                                    )
                                    primaryApp.contains("Microwave", true) -> Quad(
                                        MaterialShapes.PuffyDiamond,
                                        scheme.secondaryContainer,
                                        scheme.onSecondaryContainer,
                                        Icons.Rounded.Microwave
                                    )
                                    else -> Quad(
                                        MaterialShapes.Arch,
                                        scheme.primaryContainer,
                                        scheme.onPrimaryContainer,
                                        Icons.Rounded.RiceBowl
                                    )
                                }

                                Surface(
                                    onClick = { inspectingRecipe = recipe },
                                    shape = RoundedCornerShape(28.dp),
                                    color = scheme.surfaceContainerLowest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        ExpressiveShapeBadge(
                                            polygon = shapePoly,
                                            containerColor = emblemBg,
                                            size = 56.dp
                                        ) {
                                            Icon(
                                                imageVector = emblemIcon,
                                                contentDescription = primaryApp,
                                                tint = emblemFg,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = recipe.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = scheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val metaParts = buildList {
                                                add(primaryApp)
                                                if (recipe.tempLabel.isNotBlank()) add(recipe.tempLabel)
                                                add("${recipe.totalMinutes} min")
                                            }
                                            Text(
                                                text = metaParts.joinToString(" · "),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFeatureSettings = TabularFeatureSettings
                                                ),
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (recipe.caloriesKcal > 0) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = scheme.tertiaryContainer,
                                                        contentColor = scheme.onTertiaryContainer
                                                    ) {
                                                        Text(
                                                            text = "${recipe.caloriesKcal} kcal",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontFeatureSettings = TabularFeatureSettings
                                                            ),
                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = CircleShape,
                                                    color = scheme.primaryContainer,
                                                    contentColor = scheme.onPrimaryContainer
                                                ) {
                                                    Text(
                                                        text = "${recipe.proteinGrams}g protein",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = TabularFeatureSettings
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                                Surface(
                                                    shape = CircleShape,
                                                    color = scheme.surfaceContainerHigh,
                                                    contentColor = scheme.onSurface
                                                ) {
                                                    Text(
                                                        text = "~${formatCurrency(recipe.estCost)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = TabularFeatureSettings
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                                val missingForWk = KitchenPantry.missingIngredientsForRecipe(recipe, weekStock)
                                                val allBoughtForWk = missingForWk.isEmpty() && KitchenPantry.allRequiredBought(recipe, weekStock)
                                                Surface(
                                                    shape = CircleShape,
                                                    color = when {
                                                        missingForWk.isNotEmpty() -> ext.warningContainer
                                                        allBoughtForWk -> ext.incomeContainer
                                                        else -> scheme.secondaryContainer
                                                    },
                                                    contentColor = when {
                                                        missingForWk.isNotEmpty() -> ext.onWarningContainer
                                                        allBoughtForWk -> ext.onIncomeContainer
                                                        else -> scheme.onSecondaryContainer
                                                    }
                                                ) {
                                                    Text(
                                                        text = when {
                                                            missingForWk.isNotEmpty() -> "No ${missingForWk.first()} in Wk $selectedWeek"
                                                            allBoughtForWk -> "Ready ✓"
                                                            else -> "In Wk $selectedWeek ✓"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = "Open recipe",
                                            tint = scheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                KitchenSubTab.WEEK_PLAN -> {
                    val today = remember { LocalDate.now() }
                    val recipeById = remember(recipes) { recipes.associateBy { it.id } }
                    val planByDay = remember(weekMealPlan) { weekMealPlan.associateBy { it.day.lowercase(Locale.US) } }
                    val weekNote = state.weekNotesByWeek[selectedWeek]
                    val prepTitle = weekNote?.prepTitle?.takeIf { it.isNotBlank() } ?: "Week $selectedWeek Prep"
                    val prepSubtitle = weekNote?.prepSubtitle ?: ""
                    val prepItems = remember(weekNote, selectedWeek, recipes, state.config.countryCode) {
                        when {
                            weekNote != null -> weekNote.decodePrepItems()
                            recipes.isNotEmpty() && state.config.countryCode == "EG" ->
                                RecipeCatalog.marinadePlaybookForWeek(selectedWeek)
                            else -> emptyList()
                        }
                    }
                    val splitNotes = remember(weekNote, selectedWeek, recipes, state.config.countryCode) {
                        when {
                            weekNote != null -> weekNote.decodeGrocerySplit()
                            recipes.isNotEmpty() && state.config.countryCode == "EG" ->
                                DefaultSeedData.weeklyGrocerySplitNotesForWeek(selectedWeek)
                            else -> emptyList()
                        }
                    }
                    val dateFmt = remember { java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.US) }
                    val activeWeekStart = remember(state.cycleWeeks, selectedWeek, state.currentCycle) {
                        state.cycleWeeks.firstOrNull { it.weekNumber == selectedWeek }?.start
                            ?: state.currentCycle.start
                    }
                    val orderedWeekDays = remember(activeWeekStart, planByDay, weekMealPlan) {
                        when {
                            weekMealPlan.isEmpty() -> emptyList()
                            weekMealPlan.size >= 7 -> (0L until 7L).map { offset ->
                                val date = activeWeekStart.plusDays(offset)
                                val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
                                val plan = planByDay[dayName.lowercase(Locale.US)]
                                    ?: weekMealPlan[(offset % weekMealPlan.size).toInt()]
                                Triple(date, plan, offset.toInt() + 1)
                            }
                            else -> weekMealPlan.mapIndexed { idx, plan ->
                                Triple(activeWeekStart.plusDays(idx.toLong()), plan, idx + 1)
                            }
                        }
                    }
                    val totalSlots = remember(orderedWeekDays) {
                        val explicitSlots = orderedWeekDays.sumOf { (_, plan, _) ->
                            listOf(
                                plan.breakfastRecipeId to plan.breakfast,
                                plan.lunchRecipeId to plan.lunch,
                                plan.dinnerRecipeId to plan.dinner
                            ).count { (id, title) -> id.isNotBlank() || title.isNotBlank() }
                        }
                        if (explicitSlots > 0) explicitSlots else orderedWeekDays.size * 3
                    }
                    val matchedMealCount = remember(orderedWeekDays, weekStock, recipeById) {
                        orderedWeekDays.sumOf { (_, plan, _) ->
                            listOf(plan.breakfastRecipeId, plan.lunchRecipeId, plan.dinnerRecipeId).count { rid ->
                                if (rid.isBlank()) false
                                else {
                                    val r = recipeById[rid]
                                    r != null && KitchenPantry.missingIngredientsForRecipe(r, weekStock).isEmpty()
                                }
                            }
                        }
                    }

                    LazyColumn(
                        state = planListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 120.dp + navBarBottom
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // 0. Synced Week 1–4 Selector (linked directly to Shopping week!)
                        item(key = "plan_weeks") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ExpressiveConnectedButtonGroup(
                                    items = listOf(1, 2, 3, 4),
                                    selected = selectedWeek,
                                    onSelect = onSelectWeek,
                                    labelOf = { wk ->
                                        if (wk == state.activeCycleWeekNumber && state.isCurrentActiveCycle) "Wk $wk •" else "Wk $wk"
                                    },
                                    height = 44.dp,
                                    checkedContainerColor = scheme.secondaryContainer,
                                    checkedContentColor = scheme.onSecondaryContainer
                                )
                                if (totalSlots > 0) {
                                    val allMatched = matchedMealCount == totalSlots
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (allMatched) ext.incomeContainer else ext.warningContainer,
                                        contentColor = if (allMatched) ext.onIncomeContainer else ext.onWarningContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (allMatched) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (allMatched) {
                                                    "$matchedMealCount/$totalSlots meals matched to Week $selectedWeek groceries ✓"
                                                } else {
                                                    "$matchedMealCount/$totalSlots meals match your current Week $selectedWeek list"
                                                },
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (weekMealPlan.isEmpty()) {
                            item(key = "plan_empty_$selectedWeek") {
                                KitchenEmptyStateCard(
                                    title = if (isBudgetingOnlyEmpty) "No Meal Plan Yet" else "No Meals in Week $selectedWeek",
                                    body = if (isBudgetingOnlyEmpty) {
                                        "Add grocery items manually on Shopping, or open AI Setup Wizard from the menu to generate a tailored 4-week meal plan & grocery list!"
                                    } else {
                                        "No meal schedule was saved for Week $selectedWeek. You can regenerate or customize your plan in AI Setup Wizard from the menu."
                                    },
                                    onAddItem = if (isBudgetingOnlyEmpty) onRequestAddGrocery else null,
                                    onOpenMenu = onOpenDrawer
                                )
                            }
                        }

                        // 1. Weekly Prep & Marinade Playbook (DB-backed)
                        if (prepItems.isNotEmpty()) {
                            item(key = "plan_marinade_$selectedWeek") {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = scheme.tertiaryContainer,
                                    contentColor = scheme.onTertiaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ExpressiveShapeBadge(
                                                polygon = MaterialShapes.Sunny,
                                                containerColor = scheme.surfaceContainerLowest.copy(alpha = 0.75f),
                                                size = 46.dp
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Timer,
                                                    contentDescription = null,
                                                    tint = scheme.onTertiaryContainer,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = prepTitle,
                                                    style = MaterialTheme.typography.headlineSmall
                                                )
                                                if (prepSubtitle.isNotBlank()) {
                                                    Text(
                                                        text = prepSubtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = scheme.onTertiaryContainer.copy(alpha = 0.8f)
                                                    )
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            prepItems.forEachIndexed { idx, line ->
                                                val parts = line.split(":", limit = 2)
                                                val heading = parts.firstOrNull()?.substringAfter("·")?.trim()
                                                    ?.takeIf { it.isNotBlank() } ?: "Prep ${idx + 1}"
                                                val detail = parts.getOrNull(1)?.trim() ?: line
                                                val badgeLabel = if (line.contains("Bag", ignoreCase = true)) {
                                                    "Bag ${idx + 1}"
                                                } else {
                                                    "Prep ${idx + 1}"
                                                }

                                                Surface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    color = scheme.surfaceContainerLowest.copy(alpha = 0.85f),
                                                    contentColor = scheme.onSurface,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(14.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = scheme.tertiary,
                                                                contentColor = scheme.onTertiary
                                                            ) {
                                                                Text(
                                                                    text = badgeLabel,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                            Text(
                                                                text = heading,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Text(
                                                            text = detail,
                                                            style = MaterialTheme.typography.bodyMedium,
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

                        // 2. Weekly Grocery Split Across Meals (DB-backed)
                        if (splitNotes.isNotEmpty()) {
                            item(key = "plan_grocery_split_$selectedWeek") {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = scheme.secondaryContainer,
                                    contentColor = scheme.onSecondaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (totalSlots > 0) {
                                                "How Week $selectedWeek Groceries Split ($totalSlots Meals)"
                                            } else {
                                                "How Week $selectedWeek Groceries Split"
                                            },
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        splitNotes.forEach { (slot, summary) ->
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = scheme.surfaceContainerLowest.copy(alpha = 0.82f),
                                                contentColor = scheme.onSurface,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(slot, style = MaterialTheme.typography.labelLarge, color = scheme.secondary)
                                                    Text(summary, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Full Day Schedule aligned to Cycle Start
                        if (orderedWeekDays.isNotEmpty()) {
                            item(key = "plan_schedule_$selectedWeek") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpressiveSectionHeader(
                                        title = "Week $selectedWeek Menu (Starts ${activeWeekStart.format(dateFmt)})",
                                        trailingHint = "$totalSlots recipes · Tap any meal"
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        orderedWeekDays.forEach { (date, plan, dayIdx) ->
                                            val isToday = date == today
                                            val bfastRecipe = recipeById[plan.breakfastRecipeId]
                                            val lunchRecipe = recipeById[plan.lunchRecipeId]
                                            val dinnerRecipe = recipeById[plan.dinnerRecipeId]
                                            val shortDay = plan.day.take(3).uppercase(Locale.US)
                                            val dayKcal = (bfastRecipe?.caloriesKcal ?: 0) +
                                                (lunchRecipe?.caloriesKcal ?: 0) +
                                                (dinnerRecipe?.caloriesKcal ?: 0)
                                            val dayProtein = (bfastRecipe?.proteinGrams ?: 0) +
                                                (lunchRecipe?.proteinGrams ?: 0) +
                                                (dinnerRecipe?.proteinGrams ?: 0)

                                            Surface(
                                                shape = RoundedCornerShape(26.dp),
                                                color = if (isToday) scheme.primaryContainer else scheme.surfaceContainerLowest,
                                                contentColor = if (isToday) scheme.onPrimaryContainer else scheme.onSurface,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    // Day Header (Date-aligned to Cycle Start)
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        ExpressiveShapeBadge(
                                                            polygon = MaterialShapes.Slanted,
                                                            containerColor = if (isToday) scheme.primary else scheme.surfaceContainerHigh,
                                                            size = 42.dp
                                                        ) {
                                                            Text(
                                                                text = shortDay,
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = if (isToday) scheme.onPrimary else scheme.onSurface
                                                            )
                                                        }
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Text(
                                                                    text = "${plan.day} · ${date.format(dateFmt)}",
                                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                                        fontFeatureSettings = TabularFeatureSettings
                                                                    )
                                                                )
                                                                if (isToday) {
                                                                    Surface(
                                                                        shape = CircleShape,
                                                                        color = scheme.surfaceContainerLowest.copy(alpha = 0.85f),
                                                                        contentColor = scheme.primary
                                                                    ) {
                                                                        Text(
                                                                            "TODAY",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            Text(
                                                                text = if (plan.appliances.isNotBlank()) {
                                                                    "Day $dayIdx of Wk $selectedWeek · ${plan.appliances}"
                                                                } else {
                                                                    "Day $dayIdx of Wk $selectedWeek"
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (isToday) scheme.onPrimaryContainer.copy(0.75f) else scheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }

                                                    // Always-on Daily Calories (kcal) + Protein (g) Macro Summary Pill
                                                    if (dayKcal > 0 || dayProtein > 0) {
                                                        val calTarget = state.config.dailyCalorieTarget
                                                        val proTarget = state.config.dailyProteinTarget
                                                        val kcalText = if (calTarget > 0) {
                                                            "${formatEgpNumber(dayKcal.toDouble())} / ${formatEgpNumber(calTarget.toDouble())} kcal"
                                                        } else {
                                                            "${formatEgpNumber(dayKcal.toDouble())} kcal"
                                                        }
                                                        val proteinText = if (proTarget > 0) {
                                                            "${dayProtein}g / ${proTarget}g P"
                                                        } else {
                                                            "${dayProtein}g P"
                                                        }
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = if (isToday) {
                                                                scheme.surfaceContainerLowest.copy(alpha = 0.82f)
                                                            } else {
                                                                scheme.tertiaryContainer.copy(alpha = 0.68f)
                                                            },
                                                            contentColor = if (isToday) scheme.onSurface else scheme.onTertiaryContainer
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.LocalFireDepartment,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                                Text(
                                                                    text = "$kcalText · $proteinText",
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        fontFeatureSettings = TabularFeatureSettings
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    }

                                                    // Breakfast Slot
                                                    if (plan.breakfast.isNotBlank() || bfastRecipe != null) {
                                                        MealSlotRow(
                                                            badge = "BREAKFAST",
                                                            badgeBg = scheme.tertiaryContainer,
                                                            badgeFg = scheme.onTertiaryContainer,
                                                            mealTitle = plan.breakfast.ifBlank { bfastRecipe?.title.orEmpty() },
                                                            missingItems = bfastRecipe?.let { KitchenPantry.missingIngredientsForRecipe(it, weekStock) }.orEmpty(),
                                                            allBought = bfastRecipe != null && KitchenPantry.allRequiredBought(bfastRecipe, weekStock),
                                                            hasRecipe = bfastRecipe != null,
                                                            isTodayCard = isToday,
                                                            onClick = { bfastRecipe?.let { inspectingRecipe = it } }
                                                        )
                                                    }

                                                    // Lunch Slot
                                                    if (plan.lunch.isNotBlank() || lunchRecipe != null) {
                                                        MealSlotRow(
                                                            badge = "LUNCH",
                                                            badgeBg = if (isToday) scheme.surfaceContainerLowest.copy(0.85f) else scheme.primaryContainer,
                                                            badgeFg = if (isToday) scheme.primary else scheme.onPrimaryContainer,
                                                            mealTitle = plan.lunch.ifBlank { lunchRecipe?.title.orEmpty() },
                                                            missingItems = lunchRecipe?.let { KitchenPantry.missingIngredientsForRecipe(it, weekStock) }.orEmpty(),
                                                            allBought = lunchRecipe != null && KitchenPantry.allRequiredBought(lunchRecipe, weekStock),
                                                            hasRecipe = lunchRecipe != null,
                                                            isTodayCard = isToday,
                                                            onClick = { lunchRecipe?.let { inspectingRecipe = it } }
                                                        )
                                                    }

                                                    // Dinner Slot
                                                    if (plan.dinner.isNotBlank() || dinnerRecipe != null) {
                                                        MealSlotRow(
                                                            badge = "DINNER",
                                                            badgeBg = scheme.secondaryContainer,
                                                            badgeFg = scheme.onSecondaryContainer,
                                                            mealTitle = plan.dinner.ifBlank { dinnerRecipe?.title.orEmpty() },
                                                            missingItems = dinnerRecipe?.let { KitchenPantry.missingIngredientsForRecipe(it, weekStock) }.orEmpty(),
                                                            allBought = dinnerRecipe != null && KitchenPantry.allRequiredBought(dinnerRecipe, weekStock),
                                                            hasRecipe = dinnerRecipe != null,
                                                            isTodayCard = isToday,
                                                            onClick = { dinnerRecipe?.let { inspectingRecipe = it } }
                                                        )
                                                    }

                                                    if (plan.tip.isNotBlank()) {
                                                        Text(
                                                            text = plan.tip,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (isToday) scheme.onPrimaryContainer.copy(0.78f) else scheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 4.dp)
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
        }
    }

    inspectingRecipe?.let { rec ->
        RecipeDetailSheet(
            recipe = rec,
            defaultWeek = selectedWeek,
            weekStock = weekStock,
            onDismiss = { inspectingRecipe = null },
            onAddIngredientsToWeek = onAddRecipeIngredients
        )
    }

    if (showCheckoutSheet && checkedItems.isNotEmpty()) {
        GroceryCheckoutSheet(
            week = selectedWeek,
            checkedItems = checkedItems,
            mainAccounts = state.mainAccounts,
            onDismiss = { showCheckoutSheet = false },
            onConfirmCheckout = { finalAmount, accountId, note ->
                onLogCheckedToExpenses(selectedWeek, checkedItems, finalAmount, accountId, note) {
                    showCheckoutSheet = false
                }
            },
            weeklyCardName = state.config.weeklyCardName
        )
    }

    if (showAddGroceryDialog || editingGrocery != null) {
        AddEditGroceryDialog(
            editing = editingGrocery,
            defaultWeek = selectedWeek,
            onDismiss = {
                editingGrocery = null
                onDismissAddGrocery()
            },
            onSaveNew = { name, store, wk, qty, price ->
                onAddItem(name, store, wk, qty, price)
                onDismissAddGrocery()
            },
            onSaveEdit = { updated ->
                onUpdateItem(updated)
                editingGrocery = null
            },
            onDelete = { toDel ->
                onDeleteItem(toDel)
                editingGrocery = null
            }
        )
    }
}

@Composable
private fun MealSlotRow(
    badge: String,
    badgeBg: Color,
    badgeFg: Color,
    mealTitle: String,
    missingItems: List<String>,
    allBought: Boolean,
    hasRecipe: Boolean,
    isTodayCard: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val ext = MaterialTheme.mizanColors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isTodayCard) scheme.surfaceContainerLowest.copy(alpha = 0.72f) else scheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (hasRecipe) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = badgeBg,
                contentColor = badgeFg
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = mealTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (missingItems.isNotEmpty()) {
                    Text(
                        text = "Missing from list: ${missingItems.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.expense,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (allBought) {
                    Text(
                        text = "Ingredients bought ✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.income
                    )
                }
            }
            if (hasRecipe) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "View recipe",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun GroceryGroupSection(
    title: String,
    items: List<GroceryItemEntity>,
    onToggle: (GroceryItemEntity) -> Unit,
    onEdit: (GroceryItemEntity) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ExpressiveSectionHeader(title = title)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items.forEachIndexed { idx, item ->
                ExpressiveSegmentedRow(
                    index = idx,
                    count = items.size,
                    onClick = { onEdit(item) },
                    contentPadding = PaddingValues(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Checkbox(
                        checked = item.isChecked,
                        onCheckedChange = { onToggle(item) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = scheme.tertiary,
                            checkmarkColor = scheme.onTertiary
                        )
                    )
                    Spacer(Modifier.width(4.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (item.isChecked) 0.55f else 1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.quantityLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerHigh,
                                contentColor = scheme.onSurfaceVariant
                            ) {
                                Text(
                                    text = item.store,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatCurrency(item.unitPrice),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = if (item.isChecked) scheme.onSurfaceVariant else scheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun AddEditGroceryDialog(
    editing: GroceryItemEntity?,
    defaultWeek: Int,
    onDismiss: () -> Unit,
    onSaveNew: (name: String, store: String, weekNumber: Int, qty: String, price: Double) -> Unit,
    onSaveEdit: (GroceryItemEntity) -> Unit,
    onDelete: (GroceryItemEntity) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var store by remember(editing) { mutableStateOf(editing?.store ?: "Market") }
    var qty by remember(editing) { mutableStateOf(editing?.quantityLabel ?: "1 pack") }
    var priceText by remember(editing) {
        mutableStateOf(editing?.unitPrice?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var week by remember(editing, defaultWeek) { mutableIntStateOf(editing?.weekNumber ?: defaultWeek) }

    val parsedPrice = priceText.replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainerLow,
        title = {
            Text(
                if (editing == null) "Add Grocery Item" else "Edit Grocery Item",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MizanTonalTextField(value = name, onValueChange = { name = it }, label = "Item Name", placeholder = "e.g. Chicken Breast")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MizanTonalTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = "Quantity",
                        modifier = Modifier.weight(1f)
                    )
                    MizanTonalTextField(
                        value = priceText,
                        onValueChange = { s -> priceText = s.filter { it.isDigit() || it == '.' } },
                        label = "Price (${activeCurrencyCode()})",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                MizanTonalTextField(value = store, onValueChange = { store = it }, label = "Store", placeholder = "Supermarket / Local Market")
                ExpressiveConnectedButtonGroup(
                    items = listOf(0, 1, 2, 3, 4),
                    selected = week,
                    onSelect = { week = it },
                    labelOf = { if (it == 0) "Core" else "W$it" },
                    height = 40.dp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (editing == null) {
                        onSaveNew(name.trim(), store.trim().ifEmpty { "Market" }, week, qty.trim().ifEmpty { "1 pack" }, parsedPrice)
                    } else {
                        onSaveEdit(
                            editing.copy(
                                name = name.trim(),
                                store = store.trim().ifEmpty { "Market" },
                                weekNumber = week,
                                quantityLabel = qty.trim().ifEmpty { "1 pack" },
                                unitPrice = parsedPrice
                            )
                        )
                    }
                },
                enabled = name.trim().isNotEmpty() && parsedPrice > 0.0,
                shape = CircleShape
            ) {
                Text(if (editing == null) "Add Item" else "Save")
            }
        },
        dismissButton = {
            Row {
                if (editing != null) {
                    TextButton(
                        onClick = { onDelete(editing) },
                        colors = ButtonDefaults.textButtonColors(contentColor = scheme.error)
                    ) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun KitchenEmptyStateCard(
    title: String,
    body: String,
    onAddItem: (() -> Unit)?,
    onOpenMenu: (() -> Unit)?
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveShapeBadge(
                polygon = MaterialShapes.Cookie9Sided,
                containerColor = scheme.tertiaryContainer,
                size = 64.dp
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = scheme.onTertiaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onAddItem != null) {
                    Button(
                        onClick = onAddItem,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.tertiary,
                            contentColor = scheme.onTertiary
                        )
                    ) {
                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Item")
                    }
                }
                if (onOpenMenu != null) {
                    FilledTonalButton(
                        onClick = onOpenMenu,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Menu · AI Wizard")
                    }
                }
            }
        }
    }
}
