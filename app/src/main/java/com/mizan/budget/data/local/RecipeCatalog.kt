package com.mizan.budget.data.local

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Canonical ingredient keys linking every GroceryItemEntity to every RecipeIngredient
 * so Grove can verify 100% grocery-to-meal parity per week (Weeks 1–4).
 */
object IngredientKey {
    // Weekly Core (bought every week — weekNumber == 0)
    const val BANEH = "baneh"
    const val THIGHS_DRUMSTICKS = "thighs_drumsticks"
    const val PRODUCE = "produce"
    const val MILK = "milk"
    const val FETA = "feta"
    const val TUNA = "tuna"
    const val FROZEN_VEGGIES = "frozen_veggies"
    const val SHAMI = "shami"

    // Weekly Rotation items (weekNumber == 1..4)
    const val EGGS = "eggs"
    const val RICE = "rice"
    const val FOUL = "foul"
    const val TOMATO_PASTE = "tomato_paste"
    const val YOGURT = "yogurt"
    const val PASTA = "pasta"
    const val OATS = "oats"

    // Pantry staples (restocked monthly — Wk 2 oil, Wk 4 spices/lemon)
    const val OIL = "oil"
    const val SPICES = "spices"

    fun displayName(key: String): String = when (key) {
        BANEH -> "Chicken Baneh"
        THIGHS_DRUMSTICKS -> "Chicken Thighs/Drumsticks"
        PRODUCE -> "Fresh Veggies"
        MILK -> "Milk"
        FETA -> "Domty Feta"
        TUNA -> "Tuna"
        FROZEN_VEGGIES -> "Frozen Veggies"
        SHAMI -> "Shami Bread"
        EGGS -> "Eggs"
        RICE -> "Egyptian Rice"
        FOUL -> "Foul"
        TOMATO_PASTE -> "Tomato Paste"
        YOGURT -> "Yogurt"
        PASTA -> "Pasta"
        OATS -> "Oats"
        OIL -> "Cooking Oil"
        SPICES -> "Spices & Lemon"
        else -> key
    }
}

enum class IngredientStatus {
    BOUGHT,
    ON_WEEK_LIST,
    CARRYOVER,
    PANTRY,
    MISSING
}

data class WeekGroceryStock(
    val week: Int,
    val onListKeys: Set<String>,
    val boughtKeys: Set<String>,
    val carryoverKeys: Set<String>,
    val pantryKeys: Set<String>
) {
    val availableKeys: Set<String> = onListKeys + boughtKeys + carryoverKeys + pantryKeys
}

object KitchenPantry {
    fun classifyItemName(name: String): Set<String> {
        val n = name.lowercase()
        val out = mutableSetOf<String>()
        if (n.contains("baneh") || n.contains("chicken breast")) out += IngredientKey.BANEH
        if (n.contains("thigh") || n.contains("drumstick")) out += IngredientKey.THIGHS_DRUMSTICKS
        if (n.contains("potato") || n.contains("tomato") && !n.contains("paste") ||
            n.contains("cucumber") || n.contains("onion")
        ) out += IngredientKey.PRODUCE
        if (n.contains("milk")) out += IngredientKey.MILK
        if (n.contains("feta") || n.contains("domty") || n.contains("cheese")) out += IngredientKey.FETA
        if (n.contains("tuna")) out += IngredientKey.TUNA
        if (n.contains("frozen") || n.contains("mixed veggies") || n.contains("basma")) out += IngredientKey.FROZEN_VEGGIES
        if (n.contains("shami") || n.contains("bread")) out += IngredientKey.SHAMI
        if (n.contains("egg")) out += IngredientKey.EGGS
        if (n.contains("rice")) out += IngredientKey.RICE
        if (n.contains("foul")) out += IngredientKey.FOUL
        if (n.contains("tomato paste")) out += IngredientKey.TOMATO_PASTE
        if (n.contains("yogurt")) out += IngredientKey.YOGURT
        if (n.contains("pasta")) out += IngredientKey.PASTA
        if (n.contains("oat")) out += IngredientKey.OATS
        if (n.contains("oil")) out += IngredientKey.OIL
        if (n.contains("spice") || n.contains("paprika") || n.contains("garlic") || n.contains("lemon")) out += IngredientKey.SPICES
        return out
    }

    private val dynamicStopWords = setOf(
        "fresh", "pack", "packs", "can", "cans", "jar", "jars", "tbsp", "tsp",
        "cup", "cups", "sliced", "diced", "chopped", "crumbled", "plain",
        "natural", "rolled", "mixed", "frozen", "organic", "large", "small",
        "medium", "whole", "pinch", "total", "optional", "pantry", "toasted",
        "boiled", "the", "and", "or", "with", "of", "in", "for", "per", "each",
        "approx", "pcs", "pieces", "piece", "loaves", "loaf", "carton", "tub",
        "bottle", "bag", "bags", "grams", "gram", "liter", "liters", "litre",
        "litres", "ounce", "ounces", "oz", "lb", "lbs", "kg", "ml"
    )

    /**
     * Fallback normalized tokens (prefixed with "dyn:") for arbitrary AI-generated ingredients
     * and groceries across any country/diet that fall outside the 17 canonical Egyptian keys.
     */
    fun dynamicTokens(name: String): Set<String> {
        val rawTokens = name.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotBlank() }
        val out = linkedSetOf<String>()
        for (raw in rawTokens) {
            if (raw.all { it.isDigit() } || raw.matches(Regex("\\d+[a-z]+"))) continue
            if (raw in dynamicStopWords || raw.length < 3) continue
            val normalized = when {
                raw.endsWith("ies") && raw.length > 4 -> raw.dropLast(3) + "y"
                raw.endsWith("oes") && raw.length > 4 -> raw.dropLast(2)
                raw.endsWith("s") && !raw.endsWith("ss") && raw.length > 3 -> raw.dropLast(1)
                else -> raw
            }
            if (normalized !in dynamicStopWords && normalized.length >= 3) {
                out += "dyn:$normalized"
            }
        }
        return out
    }

    /**
     * Multi-week staples that legitimately carry forward from the immediately preceding week:
     * - 30-egg carton bought in Wk 1 covers Wk 2 (and Wk 3 covers Wk 4)
     * - 320g Tomato Paste jar bought in Wk 1 covers Wk 2 (and Wk 3 covers Wk 4)
     * - 1 kg Rice bought in Wk 2 covers Wk 3
     * Perishables like Yogurt, and late-month items like Oats (Wk 4) or Pasta (Wk 2+), NEVER leak backwards.
     */
    private val carryoverEligibleKeys = setOf(
        IngredientKey.EGGS,
        IngredientKey.TOMATO_PASTE,
        IngredientKey.RICE
    )

    private val pantryStapleKeys = setOf(
        IngredientKey.OIL,
        IngredientKey.SPICES
    )

    fun stockForWeek(
        groceries: List<GroceryItemEntity>,
        week: Int,
        cycleKey: String
    ): WeekGroceryStock {
        val wk = week.coerceIn(1, 4)
        val onList = mutableSetOf<String>()
        val bought = mutableSetOf<String>()
        val carryover = mutableSetOf<String>()
        val pantry = mutableSetOf<String>()

        groceries.forEach { item ->
            val canonical = classifyItemName(item.name)
            val dyn = dynamicTokens(item.name)
            val allKeys = canonical + dyn
            if (allKeys.isEmpty()) return@forEach

            if (item.weekNumber == 0 || item.weekNumber == wk) {
                if (item.isPurchasedIn(cycleKey, wk)) {
                    bought += allKeys
                } else {
                    onList += allKeys
                }
            } else if (item.weekNumber == wk - 1) {
                val eligible = canonical.filter { it in carryoverEligibleKeys }
                if (eligible.isNotEmpty()) {
                    carryover += eligible
                }
            }

            // Monthly pantry staples (Oil / Spices) are cupboard staples across the cycle
            val staples = canonical.filter { it in pantryStapleKeys }
            if (staples.isNotEmpty()) pantry += staples
        }

        return WeekGroceryStock(
            week = wk,
            onListKeys = onList,
            boughtKeys = bought,
            carryoverKeys = carryover,
            pantryKeys = pantry
        )
    }

    fun ingredientStatus(ing: RecipeIngredient, stock: WeekGroceryStock): IngredientStatus {
        val canonical = ing.ingredientKeys.ifEmpty { classifyItemName(ing.name) }
        if (canonical.isNotEmpty()) {
            if (ing.isPantryStaple) {
                return when {
                    canonical.all { it in stock.boughtKeys } -> IngredientStatus.BOUGHT
                    canonical.all { it in stock.onListKeys } -> IngredientStatus.ON_WEEK_LIST
                    else -> IngredientStatus.PANTRY
                }
            }
            return when {
                canonical.all { it in stock.boughtKeys } -> IngredientStatus.BOUGHT
                canonical.all { it in (stock.boughtKeys + stock.onListKeys) } -> IngredientStatus.ON_WEEK_LIST
                canonical.all { it in stock.availableKeys } -> IngredientStatus.CARRYOVER
                else -> IngredientStatus.MISSING
            }
        }

        val dyn = dynamicTokens(ing.name)
        if (dyn.isEmpty()) {
            return if (ing.isPantryStaple) IngredientStatus.PANTRY else IngredientStatus.ON_WEEK_LIST
        }
        if (ing.isPantryStaple) {
            return when {
                dyn.any { it in stock.boughtKeys } -> IngredientStatus.BOUGHT
                dyn.any { it in stock.onListKeys } -> IngredientStatus.ON_WEEK_LIST
                else -> IngredientStatus.PANTRY
            }
        }
        return when {
            dyn.any { it in stock.boughtKeys } -> IngredientStatus.BOUGHT
            dyn.any { it in (stock.boughtKeys + stock.onListKeys) } -> IngredientStatus.ON_WEEK_LIST
            dyn.any { it in stock.availableKeys } -> IngredientStatus.CARRYOVER
            else -> IngredientStatus.MISSING
        }
    }

    fun missingIngredientsForRecipe(recipe: Recipe, stock: WeekGroceryStock): List<String> {
        val missing = linkedSetOf<String>()
        recipe.ingredients.forEach { ing ->
            if (!ing.isPantryStaple) {
                val canonical = ing.ingredientKeys.ifEmpty { classifyItemName(ing.name) }
                if (canonical.isNotEmpty()) {
                    canonical.forEach { key ->
                        if (key !in stock.availableKeys) missing += IngredientKey.displayName(key)
                    }
                } else {
                    val dyn = dynamicTokens(ing.name)
                    if (dyn.isNotEmpty() && dyn.none { it in stock.availableKeys }) {
                        missing += ing.name
                    }
                }
            }
        }
        return missing.toList()
    }

    fun allRequiredBought(recipe: Recipe, stock: WeekGroceryStock): Boolean {
        val requiredIngs = recipe.ingredients.filterNot { it.isPantryStaple }
        if (requiredIngs.isEmpty()) return false
        return requiredIngs.all { ing ->
            val canonical = ing.ingredientKeys.ifEmpty { classifyItemName(ing.name) }
            if (canonical.isNotEmpty()) {
                canonical.all { it in stock.boughtKeys || it in stock.carryoverKeys }
            } else {
                val dyn = dynamicTokens(ing.name)
                dyn.isEmpty() || dyn.any { it in stock.boughtKeys || it in stock.carryoverKeys }
            }
        }
    }
}

data class RecipeIngredient(
    val name: String,
    val qty: String,
    val estPriceEgp: Double,
    val store: String,
    val ingredientKeys: Set<String> = emptySet(),
    val isPantryStaple: Boolean = false
)

data class Recipe(
    val id: String,
    val title: String,
    val category: String,
    val appliances: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val tempLabel: String,
    val caloriesKcal: Int = 0,
    val proteinGrams: Int,
    val estCostEgp: Int,
    val servings: Int,
    val ingredients: List<RecipeIngredient>,
    val steps: List<String>,
    val proTip: String,
    val estCost: Double = estCostEgp.toDouble()
) {
    val totalMinutes: Int get() = prepMinutes + cookMinutes
    val requiredKeys: Set<String>
        get() = ingredients
            .filterNot { it.isPantryStaple }
            .flatMap { ing ->
                ing.ingredientKeys.ifEmpty {
                    KitchenPantry.classifyItemName(ing.name).ifEmpty { KitchenPantry.dynamicTokens(ing.name) }
                }
            }
            .toSet()
}

fun Recipe.toEntity(sortOrder: Int = 0): RecipeEntity {
    val ingArr = JSONArray()
    ingredients.forEach { ing ->
        val keysArr = JSONArray()
        ing.ingredientKeys.forEach { keysArr.put(it) }
        ingArr.put(
            JSONObject().apply {
                put("name", ing.name)
                put("qty", ing.qty)
                put("estPrice", ing.estPriceEgp)
                put("store", ing.store)
                put("ingredientKeys", keysArr)
                put("isPantryStaple", ing.isPantryStaple)
            }
        )
    }
    val stepsArr = JSONArray()
    steps.forEach { stepsArr.put(it) }
    return RecipeEntity(
        id = id,
        title = title,
        category = category,
        appliancesCsv = appliances.joinToString(","),
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        tempLabel = tempLabel,
        caloriesKcal = caloriesKcal,
        proteinGrams = proteinGrams,
        estCost = estCost,
        servings = servings,
        ingredientsJson = ingArr.toString(),
        stepsJson = stepsArr.toString(),
        proTip = proTip,
        sortOrder = sortOrder
    )
}

fun RecipeEntity.toDomainRecipe(): Recipe {
    val parsedIngredients = runCatching {
        val arr = JSONArray(ingredientsJson)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val keysArr = obj.optJSONArray("ingredientKeys")
                val explicitKeys = buildSet {
                    if (keysArr != null) {
                        for (k in 0 until keysArr.length()) {
                            val v = keysArr.optString(k).trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }
                val ingName = obj.optString("name")
                val price = if (obj.has("estPrice")) obj.optDouble("estPrice", 0.0) else obj.optDouble("estPriceEgp", 0.0)
                add(
                    RecipeIngredient(
                        name = ingName,
                        qty = obj.optString("qty"),
                        estPriceEgp = if (price.isNaN()) 0.0 else price,
                        store = obj.optString("store"),
                        ingredientKeys = explicitKeys.ifEmpty { KitchenPantry.classifyItemName(ingName) },
                        isPantryStaple = obj.optBoolean("isPantryStaple", false)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    val parsedSteps = runCatching {
        val arr = JSONArray(stepsJson)
        buildList {
            for (i in 0 until arr.length()) {
                val step = arr.optString(i)
                if (step.isNotBlank()) add(step)
            }
        }
    }.getOrDefault(emptyList())

    val parsedAppliances = appliancesCsv.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    return Recipe(
        id = id,
        title = title,
        category = category,
        appliances = parsedAppliances,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        tempLabel = tempLabel,
        caloriesKcal = caloriesKcal,
        proteinGrams = proteinGrams,
        estCostEgp = estCost.roundToInt(),
        servings = servings.coerceAtLeast(1),
        ingredients = parsedIngredients,
        steps = parsedSteps,
        proTip = proTip,
        estCost = estCost
    )
}

fun MealPlanDayEntity.toMealDayPlan(): MealDayPlan = MealDayPlan(
    day = dayName,
    breakfast = breakfast,
    breakfastRecipeId = breakfastRecipeId,
    lunch = lunch,
    lunchRecipeId = lunchRecipeId,
    dinner = dinner,
    dinnerRecipeId = dinnerRecipeId,
    appliances = appliances,
    tip = tip
)

fun MealDayPlan.toEntity(weekNumber: Int, dayIndex: Int): MealPlanDayEntity = MealPlanDayEntity(
    weekNumber = weekNumber,
    dayIndex = dayIndex,
    dayName = day,
    breakfast = breakfast,
    breakfastRecipeId = breakfastRecipeId,
    lunch = lunch,
    lunchRecipeId = lunchRecipeId,
    dinner = dinner,
    dinnerRecipeId = dinnerRecipeId,
    appliances = appliances,
    tip = tip
)

fun encodePrepItems(items: List<String>): String =
    JSONArray().apply { items.forEach { put(it) } }.toString()

fun KitchenWeekNoteEntity.decodePrepItems(): List<String> = runCatching {
    val arr = JSONArray(prepItemsJson)
    buildList {
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) add(s)
        }
    }
}.getOrDefault(emptyList())

fun encodeGrocerySplit(items: List<Pair<String, String>>): String =
    JSONArray().apply {
        items.forEach { (slot, summary) ->
            put(JSONObject().apply {
                put("slot", slot)
                put("summary", summary)
            })
        }
    }.toString()

fun KitchenWeekNoteEntity.decodeGrocerySplit(): List<Pair<String, String>> = runCatching {
    val arr = JSONArray(grocerySplitJson)
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val slot = obj.optString("slot")
            val summary = obj.optString("summary")
            if (slot.isNotBlank() || summary.isNotBlank()) add(slot to summary)
        }
    }
}.getOrDefault(emptyList())

object RecipeCatalog {

    /**
     * Exact shop-day marinade bags matching Weekly Core weights:
     * 0.75 kg Baneh = 250g (Bag 1) + 250g (Baneh Strips) + 250g (Veggie Rice)
     * 0.75 kg Thighs/Drumsticks = 350g Thighs (Bag 2) + 400g Drumsticks (Bag 3)
     * Week 2 uses Juhayna Yogurt (actually bought in Week 2); Weeks 1, 3, 4 use dry spice + oil marinade.
     */
    fun marinadePlaybookForWeek(week: Int): List<String> = if (week == 2) {
        listOf(
            "Bag 1 · Yogurt Shawarma Baneh (250g): 250g diced baneh + 2 tbsp yogurt + 1 tsp garlic powder + 1 tsp paprika + cumin + salt.",
            "Bag 2 · Yogurt-Spiced Thighs (350g): 350g thighs + 2 tbsp yogurt + 1 tsp paprika + garlic powder + pepper + 1 tsp oil + salt.",
            "Bag 3 · Crispy Drumsticks (400g): 400g drumsticks + 1 tsp oil + paprika + cumin + garlic powder + chili flakes + salt."
        )
    } else {
        listOf(
            "Bag 1 · Spiced Shawarma Baneh (250g): 250g diced baneh + 1 tsp oil + 1 tsp garlic powder + 1 tsp paprika + cumin + salt (no yogurt needed).",
            "Bag 2 · Garlic-Herb Thighs (350g): 350g thighs + 1 tsp oil + 1 tsp paprika + garlic powder + black pepper + salt.",
            "Bag 3 · Crispy Drumsticks (400g): 400g drumsticks + 1 tsp oil + paprika + cumin + garlic powder + chili flakes + salt."
        )
    }

    val marinadePlaybook: List<String> get() = marinadePlaybookForWeek(1)

    val recipes = listOf(
        // 1. Zero-yogurt thighs (Weeks 1, 3, 4)
        Recipe(
            id = "crispy_spiced_thighs",
            title = "Crispy Garlic-Paprika Chicken Thighs",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 4,
            cookMinutes = 22,
            tempLabel = "190°C",
            caloriesKcal = 460,
            proteinGrams = 41,
            estCostEgp = 37,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Chicken Thighs", "350g (2 thighs)", 30.0, "Local Farargy", setOf(IngredientKey.THIGHS_DRUMSTICKS)),
                RecipeIngredient("Cooking Oil (Pantry)", "1 tsp", 3.0, "Pantry / Wk 2", setOf(IngredientKey.OIL), isPantryStaple = true),
                RecipeIngredient("Garlic Powder, Paprika, Cumin & Salt", "1 tsp total", 4.0, "Pantry / Wk 4", setOf(IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Pat the chicken thighs completely dry with a paper towel so the skin crisps fast.",
                "Rub evenly with 1 tsp oil, garlic powder, paprika, cumin, black pepper, and salt.",
                "Place thighs skin-side down in a single layer in the air fryer basket.",
                "Air fry at 190°C for 12 minutes, flip skin-side up, and cook 10 more minutes until deeply golden and crispy.",
                "Rest 3 minutes before serving alongside spiced veggie rice."
            ),
            proTip = "No yogurt needed—dry skin + a thin rub of spiced oil gives maximum crunch in the air fryer."
        ),
        // 2. Yogurt thighs (Week 2 when Yogurt 12-pack is bought)
        Recipe(
            id = "crispy_yogurt_thighs",
            title = "Crispy Yogurt-Spiced Chicken Thighs",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 5,
            cookMinutes = 22,
            tempLabel = "190°C",
            caloriesKcal = 490,
            proteinGrams = 42,
            estCostEgp = 42,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Chicken Thighs", "350g (2 thighs)", 30.0, "Local Farargy", setOf(IngredientKey.THIGHS_DRUMSTICKS)),
                RecipeIngredient("Juhayna Natural Yogurt", "2 tbsp", 5.0, "Carrefour (Wk 2)", setOf(IngredientKey.YOGURT)),
                RecipeIngredient("Garlic Powder, Paprika, Cumin & Salt", "1 tsp each", 4.0, "Pantry / Wk 4", setOf(IngredientKey.SPICES), isPantryStaple = true),
                RecipeIngredient("Helwa Cooking Oil", "1 tsp", 3.0, "Pantry / Wk 2", setOf(IngredientKey.OIL), isPantryStaple = true)
            ),
            steps = listOf(
                "Pat the chicken thighs dry with a paper towel, then coat evenly with yogurt, oil, garlic powder, paprika, cumin, and salt.",
                "Preheat the air fryer to 190°C for 2 minutes (or start directly and add 2 minutes).",
                "Place thighs skin-side down in a single layer in the basket.",
                "Air fry at 190°C for 12 minutes, then flip skin-side up and cook 10 more minutes until deeply golden and crispy.",
                "Rest 3 minutes before serving alongside spiced veggie rice."
            ),
            proTip = "Yogurt tenderizes the meat while keeping the inside juicy even at high heat—no stove sear needed."
        ),
        // 3. Drumsticks
        Recipe(
            id = "crispy_drumsticks",
            title = "Crispy Spiced Air-Fryer Drumsticks",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 4,
            cookMinutes = 23,
            tempLabel = "190°C",
            caloriesKcal = 440,
            proteinGrams = 38,
            estCostEgp = 38,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Chicken Drumsticks", "400g (3 drumsticks)", 34.0, "Local Farargy", setOf(IngredientKey.THIGHS_DRUMSTICKS)),
                RecipeIngredient("Helwa Cooking Oil", "1 tsp", 2.0, "Pantry / Wk 2", setOf(IngredientKey.OIL), isPantryStaple = true),
                RecipeIngredient("Paprika, Garlic Powder, Cumin & Salt", "1 tsp total", 2.0, "Pantry / Wk 4", setOf(IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Pat drumsticks dry and score 2 shallow cuts on the thickest side so heat reaches the bone evenly.",
                "Rub with oil, paprika, garlic powder, cumin, and salt.",
                "Air fry at 190°C for 12 minutes, flip all drumsticks, and cook 10–12 minutes more until skin blisters and crisps.",
                "Serve hot with spiced rice and sliced tomatoes."
            ),
            proTip = "Scoring the drumsticks cuts cook time and guarantees zero pink near the bone."
        ),
        // 4. Baneh Strips
        Recipe(
            id = "garlic_paprika_baneh",
            title = "Garlic-Paprika Crispy Baneh Strips",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 4,
            cookMinutes = 12,
            tempLabel = "190°C",
            caloriesKcal = 370,
            proteinGrams = 45,
            estCostEgp = 55,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Chicken Breast / Baneh", "250g sliced strips", 49.0, "Local Farargy", setOf(IngredientKey.BANEH)),
                RecipeIngredient("Helwa Cooking Oil", "1 tsp", 2.0, "Pantry / Wk 2", setOf(IngredientKey.OIL), isPantryStaple = true),
                RecipeIngredient("Paprika, Garlic Powder, Pepper & Salt", "1 tsp total", 4.0, "Pantry / Wk 4", setOf(IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Cut baneh into finger-thick strips for faster, crispier cooking.",
                "Toss strips in a bowl with 1 tsp oil, paprika, garlic powder, black pepper, and salt.",
                "Lay strips in the air fryer basket with small gaps between pieces so hot air circulates.",
                "Cook at 190°C for 7 minutes, shake/flip, then cook 5 more minutes until golden outside and tender inside."
            ),
            proTip = "Don't overcrowd the basket; cook in 2 fast batches if making double portions so they crisp instead of steaming."
        ),
        // 5. Golden Potato Wedges
        Recipe(
            id = "air_fryer_wedges",
            title = "Golden Air-Fryer Potato Wedges",
            category = "Side",
            appliances = listOf("Air Fryer"),
            prepMinutes = 5,
            cookMinutes = 18,
            tempLabel = "200°C",
            caloriesKcal = 340,
            proteinGrams = 5,
            estCostEgp = 12,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Potatoes", "400g (2 medium)", 9.0, "Local Khodary", setOf(IngredientKey.PRODUCE)),
                RecipeIngredient("Helwa Cooking Oil", "1.5 tsp", 2.0, "Pantry / Wk 2", setOf(IngredientKey.OIL), isPantryStaple = true),
                RecipeIngredient("Paprika, Garlic Powder & Salt", "To taste", 1.0, "Pantry / Wk 4", setOf(IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Wash potatoes well (keep skin on for extra crunch) and cut each into 8 even wedges.",
                "Pat wedges completely dry with a towel—moisture is the enemy of crispiness.",
                "Toss in a bowl with oil, paprika, garlic powder, and salt.",
                "Air fry at 200°C for 18 minutes, shaking the basket hard at the 9-minute mark."
            ),
            proTip = "Microwave the cut wedges for 3 minutes first—they turn ultra-fluffy inside in just 12 minutes in the air fryer."
        ),
        // 6. Veggie Rice
        Recipe(
            id = "rice_cooker_veggie_rice",
            title = "One-Pot Rice Cooker Spiced Veggie Rice",
            category = "Main",
            appliances = listOf("Rice Cooker"),
            prepMinutes = 3,
            cookMinutes = 18,
            tempLabel = "Cook Mode",
            caloriesKcal = 420,
            proteinGrams = 7,
            estCostEgp = 18,
            servings = 2,
            ingredients = listOf(
                RecipeIngredient("Al Doha Egyptian Rice", "1 cup (200g)", 7.0, "Carrefour", setOf(IngredientKey.RICE)),
                RecipeIngredient("Basma Frozen Mixed Veggies", "1/2 pack (200g)", 11.0, "Carrefour", setOf(IngredientKey.FROZEN_VEGGIES)),
                RecipeIngredient("Turmeric, Cumin, Salt & 1 tsp Oil", "1.25 cups water", 1.0, "Pantry", setOf(IngredientKey.SPICES, IngredientKey.OIL), isPantryStaple = true)
            ),
            steps = listOf(
                "Rinse 1 cup of Egyptian rice twice until water runs mostly clear, then drain.",
                "Add rice, 1.25 cups water, 1 tsp oil, 1/2 tsp salt, cumin, and a pinch of turmeric/garlic powder to the rice cooker pot.",
                "Scatter the frozen Basma mixed veggies right on top (no thawing needed).",
                "Close the lid and press Cook. When it switches to Warm, let it steam undisturbed for 5 minutes, then fluff."
            ),
            proTip = "Makes 2 generous servings—eat one hot with chicken and save the second portion for a 90-second dinner bowl."
        ),
        // 7. Tomato-Spiced Rice & Eggs (Week 1 & Week 4 — zero pasta, zero tuna!)
        Recipe(
            id = "rice_cooker_tomato_rice_eggs",
            title = "One-Pot Tomato-Spiced Rice & Jammy Eggs",
            category = "Main",
            appliances = listOf("Rice Cooker", "Air Fryer"),
            prepMinutes = 3,
            cookMinutes = 18,
            tempLabel = "Cook + 130°C",
            caloriesKcal = 580,
            proteinGrams = 26,
            estCostEgp = 29,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Al Doha Egyptian Rice", "1 cup (200g)", 7.0, "Carrefour", setOf(IngredientKey.RICE)),
                RecipeIngredient("Harvest Tomato Paste", "2 tbsp", 5.0, "Carrefour", setOf(IngredientKey.TOMATO_PASTE)),
                RecipeIngredient("Basma Frozen Mixed Veggies", "1/2 pack (200g)", 11.0, "Carrefour", setOf(IngredientKey.FROZEN_VEGGIES)),
                RecipeIngredient("Royal Red Eggs", "2 eggs", 9.5, "Carrefour", setOf(IngredientKey.EGGS)),
                RecipeIngredient("Domty Feta Cheese", "30g crumbled", 3.0, "Carrefour", setOf(IngredientKey.FETA))
            ),
            steps = listOf(
                "Rinse 1 cup Egyptian rice and add to the rice cooker with 1.25 cups water, 2 tbsp tomato paste, 1 tsp oil, garlic powder, cumin, and salt. Stir well.",
                "Scatter frozen mixed veggies on top, close the lid, and press Cook.",
                "While rice cooks, air-fry 2 whole eggs at 130°C for 12 minutes, then cool 2 minutes in cold water and peel.",
                "Fluff the red spiced rice into a bowl, halve the jammy eggs on top, and finish with crumbled Domty feta."
            ),
            proTip = "Uses Week 1's rice, tomato paste, eggs, and veggies—zero pasta needed and tastes like cozy homemade koshary-style red rice."
        ),
        // 8. Tuna & Tomato Pasta (Weeks 2, 3, 4 ONLY — when Pasta is on the list!)
        Recipe(
            id = "rice_cooker_tuna_pasta",
            title = "One-Pot Rice Cooker Tuna & Tomato Pasta",
            category = "Main",
            appliances = listOf("Rice Cooker"),
            prepMinutes = 2,
            cookMinutes = 15,
            tempLabel = "Cook Mode",
            caloriesKcal = 610,
            proteinGrams = 36,
            estCostEgp = 40,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("El Maleka Pasta", "1/2 pack (200g)", 8.0, "Carrefour (Wk 2–4)", setOf(IngredientKey.PASTA)),
                RecipeIngredient("Sunshine Shredded Tuna", "1 can (185g)", 23.0, "Carrefour", setOf(IngredientKey.TUNA)),
                RecipeIngredient("Harvest Tomato Paste", "2 tbsp", 5.0, "Carrefour", setOf(IngredientKey.TOMATO_PASTE)),
                RecipeIngredient("Garlic Powder, Chili & Salt", "Pinch", 4.0, "Pantry / Wk 4", setOf(IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Place 200g pasta into the rice cooker pot and pour in water just enough to cover the pasta by 1 cm, plus 1/2 tsp salt.",
                "Press Cook with the lid slightly ajar and stir once after 5 minutes so pasta doesn't stick.",
                "Once tender (~10–12 min), drain any extra water leaving just 2 tbsp starchy liquid.",
                "Stir in tomato paste, garlic powder, chili, and drained tuna; let sit on Warm for 2 minutes until glossy and hot."
            ),
            proTip = "Saving 2 tbsp of pasta water turns the tomato paste into a rich restaurant-style sauce that coats every piece."
        ),
        // 9. Tomato-Garlic Pasta & Eggs (Weeks 2 & 3 — uses Pasta WITHOUT needing a 2nd can of tuna!)
        Recipe(
            id = "rice_cooker_tomato_pasta_eggs",
            title = "One-Pot Tomato-Garlic Pasta, Feta & Eggs",
            category = "Main",
            appliances = listOf("Rice Cooker", "Air Fryer"),
            prepMinutes = 3,
            cookMinutes = 15,
            tempLabel = "Cook + 130°C",
            caloriesKcal = 590,
            proteinGrams = 28,
            estCostEgp = 27,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("El Maleka Pasta", "1/2 pack (200g)", 8.0, "Carrefour (Wk 2–4)", setOf(IngredientKey.PASTA)),
                RecipeIngredient("Harvest Tomato Paste", "2 tbsp", 5.0, "Carrefour", setOf(IngredientKey.TOMATO_PASTE)),
                RecipeIngredient("Royal Red Eggs", "2 eggs", 9.5, "Carrefour", setOf(IngredientKey.EGGS)),
                RecipeIngredient("Domty Feta Cheese", "40g crumbled", 4.0, "Carrefour", setOf(IngredientKey.FETA))
            ),
            steps = listOf(
                "Cook 200g pasta in the rice cooker with water covering it by 1 cm and 1/2 tsp salt (stir at 5 min).",
                "Meanwhile air-fry 2 whole eggs at 130°C for 12 minutes, cool in tap water, and slice.",
                "Drain pasta leaving 2 tbsp starchy water, stir in 2 tbsp tomato paste, 1 tsp oil, garlic powder, and crumbled Domty feta until creamy.",
                "Top with sliced jammy eggs and black pepper."
            ),
            proTip = "Melting Domty feta straight into hot tomato pasta water creates a rich creamy red sauce without cream."
        ),
        // 10. Zero-yogurt Spiced Shawarma Wraps (Weeks 1, 3, 4)
        Recipe(
            id = "air_fryer_spiced_shawarma",
            title = "Crispy Spiced Baneh Shawarma Wraps",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 5,
            cookMinutes = 14,
            tempLabel = "190°C",
            caloriesKcal = 560,
            proteinGrams = 46,
            estCostEgp = 58,
            servings = 2,
            ingredients = listOf(
                RecipeIngredient("Chicken Breast / Baneh", "250g diced", 49.0, "Local Farargy", setOf(IngredientKey.BANEH)),
                RecipeIngredient("Shami Bread", "2 loaves", 4.0, "Spinneys / Bakery", setOf(IngredientKey.SHAMI)),
                RecipeIngredient("Domty Feta Cheese", "30g crumbled (creamy spread)", 3.0, "Carrefour", setOf(IngredientKey.FETA)),
                RecipeIngredient("Tomatoes, Cucumbers & Onion", "Diced handful", 2.0, "Local Khodary", setOf(IngredientKey.PRODUCE))
            ),
            steps = listOf(
                "Toss diced baneh with 1 tsp oil, garlic powder, paprika, cumin, black pepper, and salt.",
                "Air fry chicken at 190°C for 11 minutes, shaking halfway until edges char slightly.",
                "Spread a light layer of mashed Domty feta inside 2 Shami loaves, pile in chicken, diced tomato, cucumber, and thin onion.",
                "Roll tight and air-fry 2–3 minutes at 190°C until toasted and sealed."
            ),
            proTip = "Mashed feta + diced tomato makes a salty creamy wrap filling with zero yogurt needed."
        ),
        // 11. Yogurt Shawarma Wraps (Week 2 when Yogurt is bought)
        Recipe(
            id = "air_fryer_shawarma_wraps",
            title = "Crispy Air-Fryer Chicken Shawarma Wraps",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 5,
            cookMinutes = 14,
            tempLabel = "190°C",
            caloriesKcal = 590,
            proteinGrams = 44,
            estCostEgp = 60,
            servings = 2,
            ingredients = listOf(
                RecipeIngredient("Chicken Breast / Baneh", "250g diced", 49.0, "Local Farargy", setOf(IngredientKey.BANEH)),
                RecipeIngredient("Juhayna Natural Yogurt", "2 tbsp (sauce + marinade)", 5.0, "Carrefour (Wk 2)", setOf(IngredientKey.YOGURT)),
                RecipeIngredient("Shami Bread", "2 loaves", 4.0, "Spinneys / Bakery", setOf(IngredientKey.SHAMI)),
                RecipeIngredient("Tomatoes & Cucumbers", "Diced handful", 2.0, "Local Khodary", setOf(IngredientKey.PRODUCE))
            ),
            steps = listOf(
                "Toss diced chicken with 1 tbsp yogurt, lemon juice, garlic powder, paprika, cumin, and salt.",
                "Air fry chicken at 190°C for 11 minutes, shaking halfway through until edges char slightly.",
                "Mix remaining 1 tbsp yogurt with a pinch of garlic powder, lemon, and salt for a quick garlic sauce.",
                "Fill Shami loaves with chicken, diced tomato, cucumber, and yogurt sauce. Roll tight and air-fry 2–3 minutes at 190°C until toasted."
            ),
            proTip = "Toasting the rolled wrap for 2 minutes seals it shut and gives that street-shawarma crunch."
        ),
        // 12. Loaded Tuna, Egg & Feta Power Bowl (uses 1 can Tuna — Week 1's single tuna meal!)
        Recipe(
            id = "tuna_egg_salad_bowl",
            title = "Loaded Tuna, Egg & Feta Power Bowl",
            category = "Main",
            appliances = listOf("Air Fryer"),
            prepMinutes = 4,
            cookMinutes = 14,
            tempLabel = "130°C",
            caloriesKcal = 490,
            proteinGrams = 46,
            estCostEgp = 45,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Sunshine Shredded Tuna", "1 can (185g)", 23.0, "Carrefour", setOf(IngredientKey.TUNA)),
                RecipeIngredient("Royal Red Eggs", "2 eggs", 9.5, "Carrefour", setOf(IngredientKey.EGGS)),
                RecipeIngredient("Domty Feta Cheese", "40g", 4.0, "Carrefour", setOf(IngredientKey.FETA)),
                RecipeIngredient("Tomato, Cucumber & Shami Bread", "1 bowl + 1 loaf", 8.5, "Local Khodary / Bakery", setOf(IngredientKey.PRODUCE, IngredientKey.SHAMI))
            ),
            steps = listOf(
                "Cook 2 eggs in the air fryer at 130°C for 12–14 minutes, cool in tap water, and slice.",
                "Chop tomato and cucumber into a bowl, then pile on drained tuna, crumbled Domty feta, and sliced eggs.",
                "Drizzle 1 tsp oil, black pepper, and cumin; toast 1 Shami loaf 2 minutes in the air fryer to scoop."
            ),
            proTip = "46g of protein for ~45 EGP with zero dishes to scrub."
        ),
        // 13. Fluffy Microwave Feta Eggs
        Recipe(
            id = "microwave_fluffy_eggs",
            title = "90-Second Fluffy Microwave Feta Eggs",
            category = "Breakfast",
            appliances = listOf("Microwave"),
            prepMinutes = 1,
            cookMinutes = 2,
            tempLabel = "High (90s)",
            caloriesKcal = 410,
            proteinGrams = 22,
            estCostEgp = 22,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Royal Red Eggs", "3 eggs", 14.5, "Carrefour", setOf(IngredientKey.EGGS)),
                RecipeIngredient("Juhayna Milk", "2 tbsp", 2.5, "Carrefour", setOf(IngredientKey.MILK)),
                RecipeIngredient("Domty Feta Cheese", "30g crumbled", 3.0, "Carrefour", setOf(IngredientKey.FETA)),
                RecipeIngredient("Shami Bread (toasted)", "1 loaf", 2.0, "Spinneys / Bakery", setOf(IngredientKey.SHAMI))
            ),
            steps = listOf(
                "Lightly grease a microwave-safe mug or deep bowl with a drop of oil.",
                "Crack in 3 eggs, add 2 tbsp milk, black pepper, and beat well with a fork until frothy.",
                "Microwave on High for 45 seconds, stir gently with the fork, crumble in Domty feta, and microwave 35–45 seconds more.",
                "Pop a Shami loaf in the air fryer for 2 minutes while the eggs cook."
            ),
            proTip = "Never skip the halfway stir—it keeps the eggs soft and fluffy instead of rubbery."
        ),
        // 14. Air-Fryer Boiled Eggs
        Recipe(
            id = "air_fryer_boiled_eggs",
            title = "Air-Fryer 'Boiled' Eggs + Feta & Shami",
            category = "Breakfast",
            appliances = listOf("Air Fryer"),
            prepMinutes = 1,
            cookMinutes = 14,
            tempLabel = "130°C",
            caloriesKcal = 390,
            proteinGrams = 21,
            estCostEgp = 19,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Royal Red Eggs", "3 whole eggs", 14.5, "Carrefour", setOf(IngredientKey.EGGS)),
                RecipeIngredient("Domty Feta & Shami Bread", "30g feta + 1 loaf", 4.5, "Carrefour / Bakery", setOf(IngredientKey.FETA, IngredientKey.SHAMI))
            ),
            steps = listOf(
                "Place cold eggs directly into the dry air fryer basket (no water needed).",
                "Set temperature to 130°C: cook 11 minutes for jammy yolks or 14 minutes for firm hard-boiled eggs.",
                "Immediately transfer eggs into a bowl of cold tap water for 3 minutes so the shells peel effortlessly.",
                "Serve with crumbled Domty feta and a warm Shami loaf."
            ),
            proTip = "Make 6 eggs at once—they stay fresh in the fridge for 4 days for instant breakfasts or rice bowls."
        ),
        // 15. Microwave Oats (Week 4 ONLY — when Lino Rolled Oats is bought!)
        Recipe(
            id = "microwave_oats",
            title = "2-Minute Microwave Creamy Milk Oats",
            category = "Breakfast",
            appliances = listOf("Microwave"),
            prepMinutes = 1,
            cookMinutes = 2,
            tempLabel = "High (2m)",
            caloriesKcal = 320,
            proteinGrams = 14,
            estCostEgp = 20,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Lino Rolled Oats", "50g (1/2 cup)", 8.0, "Carrefour (Wk 4)", setOf(IngredientKey.OATS)),
                RecipeIngredient("Juhayna Full Cream Milk", "200ml", 10.7, "Carrefour", setOf(IngredientKey.MILK)),
                RecipeIngredient("Pinch of Salt / Cinnamon", "Optional pantry topping", 1.3, "Pantry", setOf(IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Use a deep bowl (at least 2x the liquid volume so milk doesn't boil over).",
                "Stir 1/2 cup Lino oats with 200ml milk (or half milk, half water) and a tiny pinch of salt.",
                "Microwave for 90 seconds, stir well, then microwave 30 more seconds until thick and creamy.",
                "Top with cinnamon or a splash of cold milk."
            ),
            proTip = "A deep bowl prevents boil-overs; adding a tiny pinch of salt makes oats taste noticeably richer."
        ),
        // 16. Warm Spiced Foul Bowl
        Recipe(
            id = "microwave_foul_bowl",
            title = "Warm Spiced Foul & Crisp Salad Bowl",
            category = "Breakfast",
            appliances = listOf("Microwave"),
            prepMinutes = 2,
            cookMinutes = 2,
            tempLabel = "High (90s)",
            caloriesKcal = 360,
            proteinGrams = 16,
            estCostEgp = 18,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Harvest Plain Foul", "1/2 can (200g)", 9.5, "Carrefour", setOf(IngredientKey.FOUL)),
                RecipeIngredient("Tomato & Cucumber", "1/2 each diced", 4.0, "Local Khodary", setOf(IngredientKey.PRODUCE)),
                RecipeIngredient("Shami Bread", "1 loaf", 2.5, "Spinneys / Bakery", setOf(IngredientKey.SHAMI)),
                RecipeIngredient("Oil + Cumin + Salt", "1 tsp oil + pinch cumin", 2.0, "Pantry", setOf(IngredientKey.OIL, IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Pour half a can of Harvest foul into a bowl, mash lightly with a fork, cover loosely with a plate, and microwave 90 seconds.",
                "Top with 1 tsp oil, generous cumin, salt, and lemon if on hand.",
                "Dice tomato and cucumber right on top for crunch, and serve with toasted Shami bread."
            ),
            proTip = "Store the second half of the foul can in a glass container in the fridge for up to 3 days."
        ),
        // 17. Feta & Tomato Shami Toastie (Dinner — zero yogurt!)
        Recipe(
            id = "air_fryer_feta_toastie",
            title = "Crispy Air-Fryer Feta & Tomato Shami Toastie",
            category = "Dinner",
            appliances = listOf("Air Fryer"),
            prepMinutes = 2,
            cookMinutes = 5,
            tempLabel = "185°C",
            caloriesKcal = 430,
            proteinGrams = 18,
            estCostEgp = 18,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Shami Bread", "2 loaves", 4.2, "Spinneys / Bakery", setOf(IngredientKey.SHAMI)),
                RecipeIngredient("Domty Feta Cheese", "70g crumbled", 7.0, "Carrefour", setOf(IngredientKey.FETA)),
                RecipeIngredient("Tomato & Cucumber", "1/2 sliced tomato + crisp side", 5.5, "Local Khodary", setOf(IngredientKey.PRODUCE)),
                RecipeIngredient("Cumin & Oil Drizzle", "1 tsp oil + pinch cumin", 1.3, "Pantry", setOf(IngredientKey.OIL, IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Split 1–2 Shami loaves open and spread crumbled Domty feta evenly inside.",
                "Layer thin tomato slices and sprinkle cumin, black pepper, and a pinch of chili flakes.",
                "Rub a light drop of oil on the outside and air fry at 185°C for 4–5 minutes until golden and crunchy.",
                "Serve hot alongside sliced cucumber."
            ),
            proTip = "Press a small oven-safe spoon or rack lightly on top if your air fryer fan lifts the top bread layer."
        ),
        // 18. Chilled Yogurt & Cucumber Bowl (Week 2 Dinner ONLY!)
        Recipe(
            id = "yogurt_cucumber_bowl",
            title = "Chilled Yogurt, Cucumber & Toasted Shami Bowl",
            category = "Dinner",
            appliances = listOf("Air Fryer"),
            prepMinutes = 3,
            cookMinutes = 2,
            tempLabel = "180°C (toast)",
            caloriesKcal = 290,
            proteinGrams = 15,
            estCostEgp = 16,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Juhayna Natural Yogurt", "2 cups (210g)", 13.8, "Carrefour (Wk 2)", setOf(IngredientKey.YOGURT)),
                RecipeIngredient("Cucumber & Tomato", "1 small each diced", 3.5, "Local Khodary", setOf(IngredientKey.PRODUCE)),
                RecipeIngredient("Shami Bread", "1 loaf torn into chips", 4.2, "Spinneys / Bakery", setOf(IngredientKey.SHAMI))
            ),
            steps = listOf(
                "Tear 1 Shami loaf into bite-size triangles and air fry at 180°C for 2–3 minutes until crisp pita chips.",
                "Whisk 2 cups yogurt in a bowl with a pinch of garlic powder, salt, and cumin.",
                "Fold in finely diced cucumber and tomato, then scoop up with your warm crisp Shami chips."
            ),
            proTip = "Light, cooling, zero-grease dinner that takes 5 minutes flat and keeps digestion happy overnight."
        ),
        // 19. Warm Garlic-Herb Rice & Jammy Egg Bowl (Dinner — zero yogurt!)
        Recipe(
            id = "garlic_butter_rice_eggs",
            title = "Warm Garlic-Herb Rice & Jammy Egg Bowl",
            category = "Dinner",
            appliances = listOf("Microwave", "Air Fryer"),
            prepMinutes = 2,
            cookMinutes = 3,
            tempLabel = "High (90s)",
            caloriesKcal = 480,
            proteinGrams = 20,
            estCostEgp = 20,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Egyptian Rice (leftover or fresh)", "1 bowl (200g)", 7.0, "Carrefour", setOf(IngredientKey.RICE)),
                RecipeIngredient("Air-Fryer Boiled Eggs", "2 eggs halved", 9.7, "Carrefour", setOf(IngredientKey.EGGS)),
                RecipeIngredient("Domty Feta Cheese", "30g crumbled", 3.0, "Carrefour", setOf(IngredientKey.FETA)),
                RecipeIngredient("Oil & Garlic Powder", "1 tsp oil + pinch garlic", 1.3, "Pantry", setOf(IngredientKey.OIL, IngredientKey.SPICES), isPantryStaple = true)
            ),
            steps = listOf(
                "Splash 1 tbsp water over cooked rice in a bowl, cover loosely, and microwave 90 seconds until steaming.",
                "Drizzle 1 tsp oil with a pinch of garlic powder and black pepper and fluff with a fork.",
                "Top with 2 sliced air-fryer boiled eggs and crumbled Domty feta."
            ),
            proTip = "Adding 1 tbsp water before microwaving rice brings back fresh-steamed softness in 90 seconds."
        ),
        // 20. Savory Domty Feta, Crisp Salad & Warm Shami Plate (Dinner — works all 4 weeks!)
        Recipe(
            id = "feta_shami_salad_plate",
            title = "Savory Domty Feta, Crisp Salad & Warm Shami Plate",
            category = "Dinner",
            appliances = listOf("Air Fryer"),
            prepMinutes = 3,
            cookMinutes = 2,
            tempLabel = "180°C (toast)",
            caloriesKcal = 410,
            proteinGrams = 17,
            estCostEgp = 19,
            servings = 1,
            ingredients = listOf(
                RecipeIngredient("Domty Feta Cheese", "80g cubed", 7.8, "Carrefour", setOf(IngredientKey.FETA)),
                RecipeIngredient("Tomato, Cucumber & Onion", "1 fresh bowl chopped", 5.0, "Local Khodary", setOf(IngredientKey.PRODUCE)),
                RecipeIngredient("Shami Bread + Juhayna Milk", "1 toasted loaf + 1 glass", 6.2, "Carrefour / Bakery", setOf(IngredientKey.SHAMI, IngredientKey.MILK))
            ),
            steps = listOf(
                "Chop tomato, cucumber, and a thin slice of onion into a bowl with cumin and 1 tsp oil.",
                "Crumble or cube 80g Domty feta on top.",
                "Toast 1 Shami loaf for 2 minutes in the air fryer at 180°C and enjoy with a chilled glass of milk."
            ),
            proTip = "Zero pots to wash—classic Egyptian light dinner that stays under 20 EGP."
        )
    )
}
