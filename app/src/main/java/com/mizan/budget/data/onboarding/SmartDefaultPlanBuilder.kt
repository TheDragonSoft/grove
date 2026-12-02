package com.mizan.budget.data.onboarding

import com.mizan.budget.data.local.DefaultSeedData
import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.local.RecipeCatalog
import com.mizan.budget.data.local.TxType
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt

object SmartDefaultPlanBuilder {

    private data class WeightedCategoryTemplate(
        val name: String,
        val iconKey: String,
        val colorHex: Long,
        val pocketGroup: String,
        val weight: Double,
        val isFlexiblePot: Boolean = false
    )

    private val groveRecipeCalories: Map<String, Int> = mapOf(
        "crispy_spiced_thighs" to 520,
        "crispy_yogurt_thighs" to 540,
        "crispy_drumsticks" to 480,
        "garlic_paprika_baneh" to 340,
        "air_fryer_wedges" to 370,
        "rice_cooker_veggie_rice" to 420,
        "rice_cooker_tomato_rice_eggs" to 680,
        "rice_cooker_tuna_pasta" to 690,
        "rice_cooker_tomato_pasta_eggs" to 660,
        "air_fryer_spiced_shawarma" to 680,
        "air_fryer_shawarma_wraps" to 670,
        "tuna_egg_salad_bowl" to 620,
        "microwave_fluffy_eggs" to 460,
        "air_fryer_boiled_eggs" to 440,
        "microwave_oats" to 320,
        "microwave_foul_bowl" to 410,
        "air_fryer_feta_toastie" to 480,
        "yogurt_cucumber_bowl" to 330,
        "garlic_butter_rice_eggs" to 510,
        "feta_shami_salad_plate" to 470
    )

    fun buildFromProfile(profile: OnboardingProfile): ImportedGrovePlan {
        val preset = CountryProfiles.byCode(profile.countryCode)
        val countryCode = profile.countryCode.trim().uppercase().ifBlank { preset.code }
        val city = profile.city.trim().ifBlank { preset.defaultCity }
        val currency = profile.currencyCode.trim().uppercase().ifBlank { preset.currencyCode }
        val currencySymbol = profile.currencySymbol.trim()
            .ifBlank { if (currency == preset.currencyCode) preset.currencySymbol else currency }
        val startDay = profile.monthStartDay.coerceIn(1, 28)
        val transferDays = PlanImportEngine.computeWeeklyTransferDays(startDay)

        val income = max(0.0, profile.monthlyIncome)
        val rent = max(0.0, profile.rentAmount)
        val savings = max(0.0, profile.savingsGoal)

        val bankName = profile.bankName.trim().ifBlank { preset.defaultBankName }
        val weeklyCardName = profile.weeklyCardName.trim().ifBlank { preset.defaultWeeklyCardName }
        val vaultsLabel = profile.vaultsLabel.trim().ifBlank { preset.defaultVaultsLabel }
        val singularVault = PlanImportEngine.singularVaultWord(vaultsLabel)
        val rentSpaceName = "Rent $singularVault"
        val savingsSpaceName = "Savings $singularVault"

        val accounts = buildList {
            add(
                ImportedAccount(
                    name = bankName,
                    iconKey = "bank",
                    colorHex = 0xFF0B6B4F,
                    isSpace = false,
                    initialBalance = 0.0,
                    targetAmount = 0.0
                )
            )
            add(
                ImportedAccount(
                    name = weeklyCardName,
                    iconKey = "card",
                    colorHex = 0xFF3E52A1,
                    isSpace = false,
                    initialBalance = 0.0,
                    targetAmount = 0.0
                )
            )
            if (profile.includeCash) {
                add(
                    ImportedAccount(
                        name = "Cash",
                        iconKey = "cash",
                        colorHex = 0xFFA64419,
                        isSpace = false,
                        initialBalance = 0.0,
                        targetAmount = 0.0
                    )
                )
            }
            if (rent > 0.0) {
                add(
                    ImportedAccount(
                        name = rentSpaceName,
                        iconKey = "rent",
                        colorHex = 0xFF3E52A1,
                        isSpace = true,
                        initialBalance = 0.0,
                        targetAmount = rent
                    )
                )
            }
            if (savings > 0.0) {
                add(
                    ImportedAccount(
                        name = savingsSpaceName,
                        iconKey = "savings",
                        colorHex = 0xFF7D3E8A,
                        isSpace = true,
                        initialBalance = 0.0,
                        targetAmount = savings
                    )
                )
            }
        }

        val categories = buildCategories(profile, income, rent, savings)
        val groceriesBudget = categories.firstOrNull { it.name.equals("Groceries", ignoreCase = true) }?.monthlyBudget ?: 0.0
        val billsCategory = categories.firstOrNull {
            !it.isFlexiblePot && (it.name.equals("Bills & Fees", ignoreCase = true) || it.name.equals("Bills & Utilities", ignoreCase = true))
        }
        val billsBudget = billsCategory?.monthlyBudget ?: 0.0

        val plannedBills = buildPlannedBills(
            profile = profile,
            income = income,
            rent = rent,
            savings = savings,
            billsBudget = billsBudget,
            billsCategoryName = billsCategory?.name ?: "Bills & Fees",
            hasSubscriptionsCategory = categories.any { !it.isFlexiblePot && it.name.equals("Subscriptions", ignoreCase = true) },
            subscriptionsBudget = categories.firstOrNull { !it.isFlexiblePot && it.name.equals("Subscriptions", ignoreCase = true) }?.monthlyBudget ?: 0.0,
            startDay = startDay,
            bankName = bankName,
            rentSpaceName = rentSpaceName,
            savingsSpaceName = savingsSpaceName
        )

        val appliancesList = if (profile.appliances.isEmpty()) {
            listOf("Stove/Hob")
        } else {
            profile.appliances.toList()
        }

        val dietNotes = listOfNotNull(
            profile.dietTags.takeIf { it.isNotEmpty() }?.joinToString(", "),
            profile.foodNotes.trim().takeIf { it.isNotEmpty() }
        ).joinToString(" · ")

        val importedProfile = ImportedProfile(
            countryCode = countryCode,
            city = city,
            currency = currency,
            currencySymbol = currencySymbol,
            monthlyIncome = income,
            monthStartDay = startDay,
            weeklyTransferDays = transferDays,
            rentAmount = rent,
            savingsGoal = savings,
            weeklyCardName = weeklyCardName,
            vaultsLabel = vaultsLabel,
            dailyCalorieTarget = profile.dailyCalorieTarget.coerceAtLeast(0),
            dailyProteinTarget = profile.dailyProteinTarget.coerceAtLeast(0),
            appliances = appliancesList,
            dietNotes = dietNotes
        )

        val (groceries, recipes, weekPlans) = when {
            !profile.includeKitchen -> Triple(emptyList(), emptyList(), emptyList())
            countryCode == "EG" && currency == "EGP" -> buildEgyptGroveKitchen()
            else -> buildUniversalStarterKitchen(
                profile = profile,
                preset = preset,
                groceriesBudget = groceriesBudget,
                appliances = appliancesList
            )
        }

        return ImportedGrovePlan(
            schemaVersion = 1,
            profile = importedProfile,
            accounts = accounts,
            categories = categories,
            plannedBills = plannedBills,
            groceries = groceries,
            recipes = recipes,
            weekPlans = weekPlans
        )
    }

    private fun buildCategories(
        profile: OnboardingProfile,
        income: Double,
        rent: Double,
        savings: Double
    ): List<ImportedCategory> {
        val palette = listOf(0xFF006874, 0xFF7D3E8A, 0xFFA64419, 0xFF3E52A1)
        val flexLower = profile.flexiblePotCategories
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        fun isMarkedFlexible(name: String, vararg aliases: String): Boolean {
            val candidates = (listOf(name) + aliases.toList()).map { it.lowercase() }
            return flexLower.any { flex ->
                candidates.any { c -> c == flex || c.contains(flex) || flex.contains(c) }
            }
        }

        fun templateForName(rawName: String, customIdx: Int): WeightedCategoryTemplate? {
            val clean = rawName.trim()
            if (clean.isEmpty()) return null
            val lower = clean.lowercase()
            if (lower == "rent" || lower == "savings") return null
            return when (lower) {
                "groceries" -> WeightedCategoryTemplate("Groceries", "groceries", 0xFF0B6B4F, PocketGroup.POCKET_3, 0.36)
                "bills & fees", "bills & utilities", "bills" -> WeightedCategoryTemplate(
                    name = "Bills & Fees",
                    iconKey = "bills",
                    colorHex = 0xFF7D3E8A,
                    pocketGroup = PocketGroup.POCKET_2,
                    weight = if (profile.hasSubscriptions && profile.selectedCategories.none { it.equals("Subscriptions", true) }) 0.18 else 0.14
                )
                "household" -> WeightedCategoryTemplate("Household", "household", 0xFF546524, PocketGroup.POCKET_2, 0.05)
                "personal", "personal care" -> WeightedCategoryTemplate("Personal", "personal", 0xFF3E52A1, PocketGroup.POCKET_2, 0.08)
                "dates", "partner / dates", "partner" -> WeightedCategoryTemplate("Dates", "dates", 0xFFB83146, PocketGroup.POCKET_3, 0.14)
                "pets" -> WeightedCategoryTemplate("Pets", "pets", 0xFF006874, PocketGroup.POCKET_2, 0.07, isFlexiblePot = true)
                "cigarettes", "smoking / vaping", "smoking" -> WeightedCategoryTemplate("Cigarettes", "cigarettes", 0xFF9C6500, PocketGroup.POCKET_3, 0.05)
                "transport", "commute / transport", "commute" -> WeightedCategoryTemplate("Transport", "transport", 0xFF3E52A1, PocketGroup.POCKET_3, 0.10)
                "dining & takeout", "dining" -> WeightedCategoryTemplate("Dining & Takeout", "food", 0xFFA64419, PocketGroup.POCKET_3, 0.10)
                "coffee & snacks", "coffee" -> WeightedCategoryTemplate("Coffee & Snacks", "coffee", 0xFFA64419, PocketGroup.POCKET_3, 0.06)
                "gym & fitness", "gym" -> WeightedCategoryTemplate("Gym & Fitness", "medical", 0xFF0B6B4F, PocketGroup.POCKET_2, 0.06)
                "health & medical", "health", "medical" -> WeightedCategoryTemplate("Health & Medical", "medical", 0xFFB83146, PocketGroup.POCKET_2, 0.06)
                "subscriptions" -> WeightedCategoryTemplate("Subscriptions", "bills", 0xFF7D3E8A, PocketGroup.POCKET_2, 0.05)
                "shopping" -> WeightedCategoryTemplate("Shopping", "shopping", 0xFF7D3E8A, PocketGroup.POCKET_2, 0.07)
                "entertainment" -> WeightedCategoryTemplate("Entertainment", "entertainment", 0xFF9C6500, PocketGroup.POCKET_2, 0.06)
                "family support" -> WeightedCategoryTemplate("Family Support", "gift", 0xFFB83146, PocketGroup.POCKET_2, 0.10)
                "debt & loans", "debt / loans", "debt" -> WeightedCategoryTemplate("Debt & Loans", "bills", 0xFF9C6500, PocketGroup.POCKET_2, 0.10)
                "education" -> WeightedCategoryTemplate("Education", "personal", 0xFF3E52A1, PocketGroup.POCKET_2, 0.07)
                "gifts" -> WeightedCategoryTemplate("Gifts", "gift", 0xFFB83146, PocketGroup.POCKET_2, 0.05, isFlexiblePot = true)
                else -> {
                    val icon = PlanImportEngine.inferCategoryIconKey(clean)
                    val pocket = if (isMarkedFlexible(clean)) {
                        PocketGroup.POCKET_2
                    } else if (icon in setOf("groceries", "dates", "coffee", "food", "transport", "cigarettes")) {
                        PocketGroup.POCKET_3
                    } else {
                        PocketGroup.POCKET_2
                    }
                    WeightedCategoryTemplate(
                        name = clean,
                        iconKey = icon,
                        colorHex = palette[customIdx % palette.size],
                        pocketGroup = pocket,
                        weight = 0.06
                    )
                }
            }
        }

        val templates = mutableListOf<WeightedCategoryTemplate>()
        val existingNames = mutableSetOf<String>()
        var customCounter = 0

        fun addTemplate(tpl: WeightedCategoryTemplate?) {
            if (tpl != null && existingNames.add(tpl.name.lowercase())) {
                val forceFlex = isMarkedFlexible(tpl.name)
                templates += if (forceFlex) {
                    tpl.copy(pocketGroup = PocketGroup.POCKET_2, isFlexiblePot = true)
                } else {
                    tpl
                }
            }
        }

        if (profile.selectedCategories.isEmpty()) {
            addTemplate(templateForName("Groceries", 0))
            addTemplate(templateForName("Bills & Fees", 0))
            addTemplate(templateForName("Household", 0))
            addTemplate(templateForName("Personal", 0))
            if (profile.hasCommute) addTemplate(templateForName("Transport", 0))
        } else {
            if (profile.includeKitchen || profile.selectedCategories.any { it.equals("Groceries", ignoreCase = true) }) {
                addTemplate(templateForName("Groceries", 0))
            }
            profile.selectedCategories.forEach { raw ->
                addTemplate(templateForName(raw, customCounter++))
            }
        }

        if (profile.hasPartner) addTemplate(templateForName("Dates", 0))
        if (profile.hasPets) addTemplate(templateForName("Pets", 0))
        if (profile.smokes) addTemplate(templateForName("Cigarettes", 0))
        if (profile.hasGym) addTemplate(templateForName("Gym & Fitness", 0))
        if (profile.hasFamilySupport) addTemplate(templateForName("Family Support", 0))
        if (profile.hasDebt) addTemplate(templateForName("Debt & Loans", 0))

        profile.customCategories.forEach { rawName ->
            addTemplate(templateForName(rawName, customCounter++))
        }
        profile.flexiblePotCategories.forEach { rawName ->
            val tpl = templateForName(rawName, customCounter++)
            if (tpl != null) {
                addTemplate(tpl.copy(pocketGroup = PocketGroup.POCKET_2, isFlexiblePot = true))
            }
        }

        if (templates.isEmpty()) {
            addTemplate(templateForName("Personal", 0))
        }

        val spendablePool = max(0.0, income - rent - savings)
        val totalWeight = templates.sumOf { it.weight }.coerceAtLeast(0.0001)

        val spendableBudgets = if (spendablePool <= 0.0) {
            DoubleArray(templates.size) { 0.0 }
        } else {
            val useWholeUnits = spendablePool >= 100.0
            val raw = DoubleArray(templates.size) { idx ->
                val share = spendablePool * (templates[idx].weight / totalWeight)
                if (useWholeUnits) round(share) else round2(share)
            }
            val currentSum = raw.sum()
            val diff = if (useWholeUnits) round(spendablePool - currentSum) else round2(spendablePool - currentSum)
            // Adjust anchor category (index 0, Groceries when present) so total category caps equal monthlyIncome cleanly
            raw[0] = max(0.0, if (useWholeUnits) raw[0] + diff else round2(raw[0] + diff))
            raw
        }

        val categories = mutableListOf<ImportedCategory>()
        templates.forEachIndexed { idx, tpl ->
            categories += ImportedCategory(
                name = tpl.name,
                iconKey = tpl.iconKey,
                colorHex = tpl.colorHex,
                monthlyBudget = spendableBudgets[idx],
                pocketGroup = tpl.pocketGroup,
                isFlexiblePot = tpl.isFlexiblePot
            )
        }
        if (rent > 0.0) {
            categories += ImportedCategory(
                name = "Rent",
                iconKey = "rent",
                colorHex = 0xFF3E52A1,
                monthlyBudget = round2(rent),
                pocketGroup = PocketGroup.POCKET_1,
                isFlexiblePot = false
            )
        }
        if (savings > 0.0) {
            categories += ImportedCategory(
                name = "Savings",
                iconKey = "savings",
                colorHex = 0xFF7D3E8A,
                monthlyBudget = round2(savings),
                pocketGroup = PocketGroup.POCKET_1,
                isFlexiblePot = false
            )
        }
        return categories
    }

    private fun buildPlannedBills(
        profile: OnboardingProfile,
        income: Double,
        rent: Double,
        savings: Double,
        billsBudget: Double,
        billsCategoryName: String,
        hasSubscriptionsCategory: Boolean,
        subscriptionsBudget: Double,
        startDay: Int,
        bankName: String,
        rentSpaceName: String,
        savingsSpaceName: String
    ): List<ImportedPlannedBill> {
        val bills = mutableListOf<ImportedPlannedBill>()
        if (income > 0.0) {
            bills += ImportedPlannedBill(
                title = "Monthly Salary",
                amount = round2(income),
                dayOfMonth = startDay,
                type = TxType.INCOME,
                accountName = bankName,
                categoryName = null
            )
        }
        if (rent > 0.0) {
            bills += ImportedPlannedBill(
                title = "Rent \u2192 $rentSpaceName",
                amount = round2(rent),
                dayOfMonth = startDay,
                type = TxType.TRANSFER,
                accountName = rentSpaceName,
                categoryName = "Rent"
            )
        }
        if (savings > 0.0) {
            bills += ImportedPlannedBill(
                title = "Savings \u2192 $savingsSpaceName",
                amount = round2(savings),
                dayOfMonth = startDay,
                type = TxType.TRANSFER,
                accountName = savingsSpaceName,
                categoryName = "Savings"
            )
        }

        if (billsBudget >= 10.0) {
            val internet = roundClean(billsBudget * 0.35, billsBudget)
            val utilities = roundClean(billsBudget * 0.45, billsBudget)
            if (internet > 0.0) {
                bills += ImportedPlannedBill(
                    title = "Internet & Mobile",
                    amount = internet,
                    dayOfMonth = 4,
                    type = TxType.EXPENSE,
                    accountName = bankName,
                    categoryName = billsCategoryName
                )
            }
            if (utilities > 0.0) {
                bills += ImportedPlannedBill(
                    title = "Electricity & Utilities",
                    amount = utilities,
                    dayOfMonth = 4,
                    type = TxType.EXPENSE,
                    accountName = bankName,
                    categoryName = billsCategoryName
                )
            }
            if (profile.hasSubscriptions && !hasSubscriptionsCategory) {
                val subs = roundClean(billsBudget * 0.18, billsBudget)
                if (subs > 0.0) {
                    bills += ImportedPlannedBill(
                        title = "Subscriptions",
                        amount = subs,
                        dayOfMonth = 6,
                        type = TxType.EXPENSE,
                        accountName = bankName,
                        categoryName = billsCategoryName
                    )
                }
            }
        }
        if (hasSubscriptionsCategory && subscriptionsBudget >= 5.0) {
            bills += ImportedPlannedBill(
                title = "Subscriptions",
                amount = roundClean(subscriptionsBudget * 0.85, subscriptionsBudget),
                dayOfMonth = 6,
                type = TxType.EXPENSE,
                accountName = bankName,
                categoryName = "Subscriptions"
            )
        }
        return bills
    }

    private fun buildEgyptGroveKitchen(): Triple<List<ImportedGrocery>, List<ImportedRecipe>, List<ImportedWeekPlan>> {
        val groceries = DefaultSeedData.defaultGroceriesList().map { item ->
            ImportedGrocery(
                name = item.name,
                store = item.store,
                weekNumber = item.weekNumber,
                quantityLabel = item.quantityLabel,
                unitPrice = item.unitPrice
            )
        }

        val recipes = RecipeCatalog.recipes.map { recipe ->
            ImportedRecipe(
                id = recipe.id,
                title = recipe.title,
                category = recipe.category,
                appliances = recipe.appliances,
                prepMinutes = recipe.prepMinutes,
                cookMinutes = recipe.cookMinutes,
                tempLabel = recipe.tempLabel,
                caloriesKcal = groveRecipeCalories[recipe.id] ?: 450,
                proteinGrams = recipe.proteinGrams,
                estCost = recipe.estCostEgp.toDouble(),
                servings = recipe.servings,
                ingredients = recipe.ingredients.map { ing ->
                    ImportedIngredient(
                        name = ing.name,
                        qty = ing.qty,
                        estPrice = ing.estPriceEgp,
                        store = ing.store,
                        isPantryStaple = ing.isPantryStaple
                    )
                },
                steps = recipe.steps,
                proTip = recipe.proTip
            )
        }

        val weekPlans = (1..4).map { week ->
            val subtitle = when (week) {
                2 -> "Week 2 unlocks Juhayna Yogurt — 10-min marinade bags"
                4 -> "Week 4 unlocks Rolled Oats & monthly spice restock"
                else -> "10-min shop-day prep (dry spices & oil)"
            }
            ImportedWeekPlan(
                weekNumber = week,
                prepTitle = "Week $week Prep",
                prepSubtitle = subtitle,
                prepItems = RecipeCatalog.marinadePlaybookForWeek(week),
                grocerySplit = DefaultSeedData.weeklyGrocerySplitNotesForWeek(week),
                days = DefaultSeedData.mealPlanForWeek(week).map { day ->
                    ImportedMealDay(
                        day = day.day,
                        breakfast = day.breakfast,
                        breakfastRecipeId = day.breakfastRecipeId,
                        lunch = day.lunch,
                        lunchRecipeId = day.lunchRecipeId,
                        dinner = day.dinner,
                        dinnerRecipeId = day.dinnerRecipeId,
                        appliances = day.appliances,
                        tip = day.tip
                    )
                }
            )
        }

        return Triple(groceries, recipes, weekPlans)
    }

    private fun buildUniversalStarterKitchen(
        profile: OnboardingProfile,
        preset: CountryProfile,
        groceriesBudget: Double,
        appliances: List<String>
    ): Triple<List<ImportedGrocery>, List<ImportedRecipe>, List<ImportedWeekPlan>> {
        val primaryStore = profile.preferredStores.split(',')
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: preset.sampleStores.firstOrNull()
            ?: "Local Supermarket"

        val isVegetarian = profile.dietTags.any {
            it.contains("vegetarian", ignoreCase = true) || it.contains("vegan", ignoreCase = true)
        }
        val isVegan = profile.dietTags.any { it.contains("vegan", ignoreCase = true) }
        val isDairyFree = isVegan || profile.dietTags.any { it.contains("dairy-free", ignoreCase = true) }

        val targetWeeklyBudget = if (groceriesBudget > 0.0) groceriesBudget / 4.0 else 60.0
        val coreBudget = targetWeeklyBudget * 0.68
        val rotationBudget = targetWeeklyBudget * 0.32

        val proteinMainName = if (isVegetarian) "Firm Tofu" else "Chicken Breast"
        val proteinAltName = if (isVegetarian) "Canned Chickpeas" else "Canned Tuna"
        val dairyCheeseName = if (isDairyFree) "Hummus Spread" else "Feta or Cheddar Cheese"
        val yogurtName = if (isDairyFree) "Plant-Based Yogurt" else "Natural Yogurt"
        val milkName = if (isDairyFree) "Soy or Almond Milk" else "Milk"
        val eggName = if (isVegan) "Extra Firm Tofu" else "Eggs"

        val coreSpecs = listOf(
            Triple(proteinMainName, "0.75 kg", 0.28),
            Triple(proteinAltName, if (isVegetarian) "2 cans" else "2 cans", 0.12),
            Triple("Potatoes, Tomatoes, Cucumbers & Onions", "2.5 kg mix", 0.16),
            Triple(milkName, "1 Liter", 0.08),
            Triple(dairyCheeseName, "250g tub", 0.11),
            Triple(eggName, if (isVegan) "400g pack" else "12-pack", 0.10),
            Triple("Frozen Mixed Veggies", "400g pack", 0.07),
            Triple("Flatbread or Whole-Wheat Bread", "1 pack", 0.08)
        )

        val groceries = mutableListOf<ImportedGrocery>()
        coreSpecs.forEach { (name, qty, weight) ->
            groceries += ImportedGrocery(
                name = name,
                store = primaryStore,
                weekNumber = 0,
                quantityLabel = qty,
                unitPrice = roundClean(coreBudget * weight, targetWeeklyBudget)
            )
        }

        // Week 1–4 rotation items
        groceries += listOf(
            ImportedGrocery("Basmati or White Rice", primaryStore, 1, "1 kg bag", roundClean(rotationBudget * 0.35, targetWeeklyBudget)),
            ImportedGrocery("Tomato Paste", primaryStore, 1, "1 jar", roundClean(rotationBudget * 0.25, targetWeeklyBudget)),
            ImportedGrocery("Rolled Oats", primaryStore, 1, "500g pack", roundClean(rotationBudget * 0.40, targetWeeklyBudget)),

            ImportedGrocery("Pasta", primaryStore, 2, "2 x 400g", roundClean(rotationBudget * 0.30, targetWeeklyBudget)),
            ImportedGrocery(yogurtName, primaryStore, 2, "500g tub", roundClean(rotationBudget * 0.35, targetWeeklyBudget)),
            ImportedGrocery("Cooking Oil", primaryStore, 2, "750 ml", roundClean(rotationBudget * 0.35, targetWeeklyBudget)),

            ImportedGrocery("Pasta", primaryStore, 3, "2 x 400g", roundClean(rotationBudget * 0.35, targetWeeklyBudget)),
            ImportedGrocery("Basmati or White Rice", primaryStore, 3, "1 kg bag", roundClean(rotationBudget * 0.35, targetWeeklyBudget)),
            ImportedGrocery("Tomato Paste", primaryStore, 3, "1 jar", roundClean(rotationBudget * 0.30, targetWeeklyBudget)),

            ImportedGrocery("Rolled Oats", primaryStore, 4, "500g pack", roundClean(rotationBudget * 0.35, targetWeeklyBudget)),
            ImportedGrocery("Spices, Garlic Powder & Lemon", primaryStore, 4, "Monthly top-up", roundClean(rotationBudget * 0.30, targetWeeklyBudget)),
            ImportedGrocery("Dish Soap & Household Paper", primaryStore, 4, "Monthly pack", roundClean(rotationBudget * 0.35, targetWeeklyBudget))
        )

        val mainCookApp = pickAppliance(appliances, listOf("Air Fryer", "Oven", "Stove/Hob", "Instant Pot"))
        val quickHeatApp = pickAppliance(appliances, listOf("Microwave", "Stove/Hob", "Air Fryer"))
        val grainApp = pickAppliance(appliances, listOf("Rice Cooker", "Instant Pot", "Stove/Hob", "Microwave"))
        val mealCostUnit = roundClean(targetWeeklyBudget / 16.0, targetWeeklyBudget)

        val recipes = listOf(
            ImportedRecipe(
                id = "starter_eggs_toast",
                title = if (isVegan) "Spiced Tofu Scramble & Warm Flatbread" else "Fluffy Eggs, $dairyCheeseName & Toast",
                category = "Breakfast",
                appliances = listOf(quickHeatApp),
                prepMinutes = 2,
                cookMinutes = 4,
                tempLabel = if (quickHeatApp == "Microwave") "High (2m)" else "Medium Heat",
                caloriesKcal = 430,
                proteinGrams = 24,
                estCost = roundClean(mealCostUnit * 0.85, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient(eggName, if (isVegan) "150g crumbled" else "3 eggs", roundClean(mealCostUnit * 0.4, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(milkName, "2 tbsp", roundClean(mealCostUnit * 0.1, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(dairyCheeseName, "30g", roundClean(mealCostUnit * 0.2, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Flatbread or Whole-Wheat Bread", "1 piece", roundClean(mealCostUnit * 0.15, targetWeeklyBudget), primaryStore, false)
                ),
                steps = listOf(
                    if (isVegan) "Crumble tofu into a bowl or pan with turmeric, garlic powder, and a splash of $milkName." else "Whisk 3 eggs with 2 tbsp $milkName, black pepper, and salt.",
                    "Cook with your $quickHeatApp until soft and fluffy, folding in $dairyCheeseName.",
                    "Serve with warm toasted bread."
                ),
                proTip = "Prep extra portions to speed up busy mornings."
            ),
            ImportedRecipe(
                id = "starter_oats_bowl",
                title = "Creamy $milkName Rolled Oats",
                category = "Breakfast",
                appliances = listOf(quickHeatApp),
                prepMinutes = 1,
                cookMinutes = 3,
                tempLabel = if (quickHeatApp == "Microwave") "High (2m)" else "Simmer",
                caloriesKcal = 340,
                proteinGrams = 14,
                estCost = roundClean(mealCostUnit * 0.65, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient("Rolled Oats", "50g (1/2 cup)", roundClean(mealCostUnit * 0.3, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(milkName, "200 ml", roundClean(mealCostUnit * 0.35, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Pinch of Salt & Cinnamon", "To taste", 0.0, primaryStore, true)
                ),
                steps = listOf(
                    "Combine 1/2 cup rolled oats with 200 ml $milkName and a pinch of salt.",
                    "Cook using your $quickHeatApp for 2–3 minutes, stirring halfway until creamy.",
                    "Top with cinnamon before serving."
                ),
                proTip = "A tiny pinch of salt brings out natural sweetness in oats."
            ),
            ImportedRecipe(
                id = "starter_savory_toastie",
                title = "Crispy $dairyCheeseName & Tomato Flatbread Toastie",
                category = "Dinner",
                appliances = listOf(mainCookApp),
                prepMinutes = 2,
                cookMinutes = 6,
                tempLabel = if (mainCookApp == "Air Fryer" || mainCookApp == "Oven") "185°C" else "Medium",
                caloriesKcal = 450,
                proteinGrams = 18,
                estCost = roundClean(mealCostUnit * 0.80, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient("Flatbread or Whole-Wheat Bread", "2 pieces", roundClean(mealCostUnit * 0.25, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(dairyCheeseName, "60g", roundClean(mealCostUnit * 0.35, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Tomatoes & Cucumbers", "1/2 sliced", roundClean(mealCostUnit * 0.20, targetWeeklyBudget), primaryStore, false)
                ),
                steps = listOf(
                    "Spread $dairyCheeseName inside the flatbread and layer thin tomato slices.",
                    "Cook in your $mainCookApp for 5–6 minutes until crisp and golden.",
                    "Serve with fresh cucumber slices."
                ),
                proTip = "Lightly brushing the outside with oil makes the crust extra crunchy."
            ),
            ImportedRecipe(
                id = "starter_main_protein",
                title = if (isVegetarian) "Crispy Spiced Tofu & Potato Wedges" else "Crispy Garlic-Paprika Chicken & Potato Wedges",
                category = "Main",
                appliances = listOf(mainCookApp),
                prepMinutes = 5,
                cookMinutes = 18,
                tempLabel = if (mainCookApp == "Air Fryer" || mainCookApp == "Oven") "195°C" else "Medium-High",
                caloriesKcal = 580,
                proteinGrams = if (isVegetarian) 32 else 46,
                estCost = roundClean(mealCostUnit * 1.35, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient(proteinMainName, "250g", roundClean(mealCostUnit * 0.90, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Potatoes", "300g wedges", roundClean(mealCostUnit * 0.35, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Cooking Oil & Spices", "1 tsp oil + paprika/garlic", 0.0, primaryStore, true)
                ),
                steps = listOf(
                    "Cut potatoes into wedges and slice $proteinMainName into strips.",
                    "Toss both with 1 tsp oil, garlic powder, paprika, pepper, and salt.",
                    "Cook in your $mainCookApp until golden outside and cooked through."
                ),
                proTip = "Pat protein and potatoes dry first so they brown instead of steaming."
            ),
            ImportedRecipe(
                id = "starter_veggie_rice",
                title = "One-Pot Spiced Veggie Rice & $proteinMainName",
                category = "Main",
                appliances = listOf(grainApp, mainCookApp).distinct(),
                prepMinutes = 4,
                cookMinutes = 18,
                tempLabel = "Cook Mode",
                caloriesKcal = 610,
                proteinGrams = if (isVegetarian) 28 else 42,
                estCost = roundClean(mealCostUnit * 1.25, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient("Basmati or White Rice", "1 cup (200g)", roundClean(mealCostUnit * 0.25, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Frozen Mixed Veggies", "200g", roundClean(mealCostUnit * 0.25, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(proteinMainName, "200g diced", roundClean(mealCostUnit * 0.75, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Turmeric, Cumin & Salt", "1 tsp total", 0.0, primaryStore, true)
                ),
                steps = listOf(
                    "Rinse rice and cook with 1.5 cups water, turmeric, cumin, and frozen mixed veggies in your $grainApp.",
                    "Season diced $proteinMainName and cook in your $mainCookApp until browned.",
                    "Serve hot protein over steamed veggie rice."
                ),
                proTip = "Cook an extra cup of rice so tomorrow's dinner bowl takes 2 minutes."
            ),
            ImportedRecipe(
                id = "starter_tomato_pasta",
                title = "One-Pot Tomato $proteinAltName Pasta",
                category = "Main",
                appliances = listOf(grainApp),
                prepMinutes = 3,
                cookMinutes = 15,
                tempLabel = "Simmer / Cook",
                caloriesKcal = 640,
                proteinGrams = if (isVegetarian) 24 else 38,
                estCost = roundClean(mealCostUnit * 1.15, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient("Pasta", "200g", roundClean(mealCostUnit * 0.30, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(proteinAltName, "1 can", roundClean(mealCostUnit * 0.60, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Tomato Paste", "2 tbsp", roundClean(mealCostUnit * 0.25, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Garlic Powder, Chili & Salt", "Pinch", 0.0, primaryStore, true)
                ),
                steps = listOf(
                    "Cook pasta in your $grainApp until tender, reserving 2 tbsp pasta water.",
                    "Stir in tomato paste, garlic powder, chili, and drained $proteinAltName.",
                    "Toss until glossy and hot."
                ),
                proTip = "That splash of starchy pasta water turns tomato paste into a silky sauce."
            ),
            ImportedRecipe(
                id = "starter_protein_salad_bowl",
                title = "Loaded $proteinAltName & $eggName Power Bowl",
                category = "Main",
                appliances = listOf(mainCookApp),
                prepMinutes = 4,
                cookMinutes = 10,
                tempLabel = if (mainCookApp == "Air Fryer" || mainCookApp == "Oven") "140°C" else "Medium",
                caloriesKcal = 550,
                proteinGrams = if (isVegetarian) 26 else 40,
                estCost = roundClean(mealCostUnit * 1.10, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient(proteinAltName, "1 can", roundClean(mealCostUnit * 0.55, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(eggName, if (isVegan) "150g cubed" else "2 eggs", roundClean(mealCostUnit * 0.30, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Tomatoes & Cucumbers", "1 bowl diced", roundClean(mealCostUnit * 0.15, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Flatbread or Whole-Wheat Bread", "1 toasted", roundClean(mealCostUnit * 0.10, targetWeeklyBudget), primaryStore, false)
                ),
                steps = listOf(
                    if (isVegan) "Pan-sear or air-fry cubed tofu with spices." else "Cook 2 eggs (boiled or air-fried) and slice.",
                    "Toss diced tomato and cucumber in a bowl with drained $proteinAltName and $eggName.",
                    "Serve with crisp toasted bread."
                ),
                proTip = "Zero heavy cleanup — everything comes together in one bowl."
            ),
            ImportedRecipe(
                id = "starter_rice_egg_dinner",
                title = "Warm Garlic Rice & $eggName Bowl",
                category = "Dinner",
                appliances = listOf(quickHeatApp),
                prepMinutes = 2,
                cookMinutes = 4,
                tempLabel = "Quick Heat",
                caloriesKcal = 490,
                proteinGrams = 21,
                estCost = roundClean(mealCostUnit * 0.85, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient("Basmati or White Rice", "1 bowl cooked (200g)", roundClean(mealCostUnit * 0.25, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(eggName, if (isVegan) "150g" else "2 eggs", roundClean(mealCostUnit * 0.35, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient(dairyCheeseName, "30g", roundClean(mealCostUnit * 0.25, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Oil & Garlic Powder", "1 tsp", 0.0, primaryStore, true)
                ),
                steps = listOf(
                    "Reheat cooked rice with 1 tbsp water and garlic powder using your $quickHeatApp.",
                    "Top with cooked $eggName and $dairyCheeseName.",
                    "Finish with cracked black pepper."
                ),
                proTip = "Ideal fast dinner when you batch-cooked rice earlier in the week."
            ),
            ImportedRecipe(
                id = "starter_yogurt_bowl",
                title = "Chilled $yogurtName, Cucumber & Crisp Flatbread Bowl",
                category = "Dinner",
                appliances = listOf(mainCookApp),
                prepMinutes = 3,
                cookMinutes = 3,
                tempLabel = "Toast",
                caloriesKcal = 340,
                proteinGrams = 16,
                estCost = roundClean(mealCostUnit * 0.75, targetWeeklyBudget),
                servings = 1,
                ingredients = listOf(
                    ImportedIngredient(yogurtName, "200g", roundClean(mealCostUnit * 0.45, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Cucumbers & Tomatoes", "1 small diced", roundClean(mealCostUnit * 0.15, targetWeeklyBudget), primaryStore, false),
                    ImportedIngredient("Flatbread or Whole-Wheat Bread", "1 toasted", roundClean(mealCostUnit * 0.15, targetWeeklyBudget), primaryStore, false)
                ),
                steps = listOf(
                    "Toast flatbread into crisp chips using your $mainCookApp.",
                    "Stir diced cucumber, garlic powder, and salt into $yogurtName.",
                    "Scoop and enjoy chilled."
                ),
                proTip = "Light, cooling dinner that takes under 5 minutes."
            )
        )

        val recipesById = recipes.associateBy { it.id }
        val dayNames = if (profile.countryCode in setOf("AE", "SA", "MA")) {
            listOf("Friday", "Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday")
        } else {
            listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        }

        val twoMealsOnly = profile.mealsPerDay <= 2
        val weekPlans = (1..4).map { week ->
            val days = dayNames.mapIndexed { idx, dayName ->
                val bId = when {
                    week == 1 && idx % 2 == 0 -> "starter_oats_bowl"
                    week == 4 && idx % 2 == 0 -> "starter_oats_bowl"
                    else -> "starter_eggs_toast"
                }
                val lId = when {
                    week in listOf(2, 3) && idx in listOf(1, 4) -> "starter_tomato_pasta"
                    idx in listOf(0, 3) -> "starter_veggie_rice"
                    idx in listOf(2, 5) -> "starter_main_protein"
                    else -> "starter_protein_salad_bowl"
                }
                val dId = when {
                    twoMealsOnly -> ""
                    week == 2 && idx in listOf(1, 4) -> "starter_yogurt_bowl"
                    idx % 2 == 0 -> "starter_savory_toastie"
                    else -> "starter_rice_egg_dinner"
                }

                ImportedMealDay(
                    day = dayName,
                    breakfast = recipesById[bId]?.title.orEmpty(),
                    breakfastRecipeId = bId,
                    lunch = recipesById[lId]?.title.orEmpty(),
                    lunchRecipeId = lId,
                    dinner = if (dId.isBlank()) "" else recipesById[dId]?.title.orEmpty(),
                    dinnerRecipeId = dId,
                    appliances = appliances.take(2).joinToString(" + "),
                    tip = when (week) {
                        1 -> "Uses Week 1's rice, oats & tomato paste alongside your Weekly Core basket."
                        2 -> "Week 2 unlocks pasta & $yogurtName while carrying over rice/tomato paste."
                        3 -> "Week 3 refreshes rice, pasta & tomato paste for zero-waste rotation."
                        else -> "Week 4 uses fresh oats & monthly spice restock to clear out core items."
                    }
                )
            }

            ImportedWeekPlan(
                weekNumber = week,
                prepTitle = "Week $week Prep",
                prepSubtitle = "10-min shop-day batch prep ($primaryStore)",
                prepItems = listOf(
                    "Portion $proteinMainName into 2–3 meal bags with garlic powder, paprika, pepper & salt.",
                    "Wash and slice tomatoes & cucumbers for fast lunches and toasties."
                ),
                grocerySplit = listOf(
                    "Breakfasts" to if (week == 1 || week == 4) "Rolled oats + $eggName & $milkName mornings." else "$eggName, $milkName & flatbread mornings.",
                    "Main Meals" to if (week in listOf(2, 3)) "$proteinMainName, $proteinAltName, pasta & veggie rice." else "$proteinMainName, $proteinAltName & one-pot veggie rice.",
                    "Dinners" to if (twoMealsOnly) "2-meal-a-day schedule selected." else "Savory toasties, rice bowls${if (week == 2) " & chilled yogurt bowls" else ""}."
                ),
                days = days
            )
        }

        return Triple(groceries, recipes, weekPlans)
    }

    private fun pickAppliance(userAppliances: List<String>, preferences: List<String>): String {
        for (pref in preferences) {
            val match = userAppliances.firstOrNull { it.equals(pref, ignoreCase = true) }
            if (match != null) return match
        }
        return userAppliances.firstOrNull() ?: "Stove/Hob"
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    private fun roundClean(value: Double, scaleReference: Double): Double =
        if (scaleReference >= 100.0) round(value) else round2(value)
}
