package com.mizan.budget.data.onboarding

import com.mizan.budget.data.local.IngredientKey
import com.mizan.budget.data.local.KitchenPantry
import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.local.TxType
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToLong

enum class PlanApplyMode {
    KEEP_TRANSACTIONS,
    FRESH_START
}

data class ImportedProfile(
    val countryCode: String,
    val city: String,
    val currency: String,
    val currencySymbol: String,
    val monthlyIncome: Double,
    val monthStartDay: Int,
    val weeklyTransferDays: String,
    val rentAmount: Double,
    val savingsGoal: Double,
    val weeklyCardName: String,
    val vaultsLabel: String,
    val dailyCalorieTarget: Int,
    val dailyProteinTarget: Int,
    val appliances: List<String>,
    val dietNotes: String
)

data class ImportedAccount(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isSpace: Boolean,
    val initialBalance: Double,
    val targetAmount: Double
)

data class ImportedCategory(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val monthlyBudget: Double,
    val pocketGroup: String,
    val isFlexiblePot: Boolean
)

data class ImportedPlannedBill(
    val title: String,
    val amount: Double,
    val dayOfMonth: Int,
    val type: String,
    val accountName: String,
    val categoryName: String?
)

data class ImportedGrocery(
    val name: String,
    val store: String,
    val weekNumber: Int,
    val quantityLabel: String,
    val unitPrice: Double
)

data class ImportedIngredient(
    val name: String,
    val qty: String,
    val estPrice: Double,
    val store: String,
    val isPantryStaple: Boolean
)

data class ImportedRecipe(
    val id: String,
    val title: String,
    val category: String,
    val appliances: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val tempLabel: String,
    val caloriesKcal: Int,
    val proteinGrams: Int,
    val estCost: Double,
    val servings: Int,
    val ingredients: List<ImportedIngredient>,
    val steps: List<String>,
    val proTip: String
)

data class ImportedMealDay(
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

data class ImportedWeekPlan(
    val weekNumber: Int,
    val prepTitle: String,
    val prepSubtitle: String,
    val prepItems: List<String>,
    val grocerySplit: List<Pair<String, String>>,
    val days: List<ImportedMealDay>
)

data class ImportedGrovePlan(
    val schemaVersion: Int = 1,
    val profile: ImportedProfile,
    val accounts: List<ImportedAccount>,
    val categories: List<ImportedCategory>,
    val plannedBills: List<ImportedPlannedBill>,
    val groceries: List<ImportedGrocery>,
    val recipes: List<ImportedRecipe>,
    val weekPlans: List<ImportedWeekPlan>
)

data class PlanValidationReport(
    val errors: List<String>,
    val warnings: List<String>,
    val totalMonthlyCaps: Double,
    val weeklyCardTotal: Double,
    val flexiblePotCount: Int,
    val matchedMeals: Int,
    val totalMeals: Int
)

data class PlanParseResult(
    val plan: ImportedGrovePlan?,
    val report: PlanValidationReport,
    val sanitizedJson: String
)

object PlanImportEngine {

    private val defaultPalette = listOf(
        0xFF0B6B4F,
        0xFF3E52A1,
        0xFF7D3E8A,
        0xFFB83146,
        0xFFA64419,
        0xFF006874,
        0xFF546524,
        0xFF9C6500
    )

    private val carryoverKeys = setOf(
        IngredientKey.EGGS,
        IngredientKey.TOMATO_PASTE,
        IngredientKey.RICE
    )

    private val pantryKeys = setOf(
        IngredientKey.OIL,
        IngredientKey.SPICES
    )

    private val implicitPantryTokens = setOf(
        "water", "salt", "pepper", "oil", "spice", "spices", "seasoning",
        "garlic", "cumin", "paprika", "turmeric", "cinnamon", "chili", "lemon", "vinegar"
    )

    private val fillerTokens = setOf(
        "fresh", "diced", "sliced", "chopped", "minced", "crumbled", "toasted",
        "cooked", "raw", "frozen", "large", "medium", "small", "whole", "plain",
        "natural", "full", "cream", "shredded", "rolled", "mixed", "dry", "hot",
        "warm", "cold", "chilled", "crispy", "spiced", "leftover", "optional",
        "pack", "packs", "can", "cans", "jar", "jars", "tub", "tubs", "bottle",
        "loaf", "loaves", "cup", "cups", "tbsp", "tsp", "kg", "ml", "pcs",
        "carton", "handful", "pinch", "splash", "drop", "bowl", "plate", "side",
        "plus", "with", "and", "or", "of", "in", "on", "to", "for", "the", "a"
    )

    fun computeWeeklyTransferDays(monthStartDay: Int): String {
        val start = monthStartDay.coerceIn(1, 28)
        val offsets = listOf(0, 7, 15, 23)
        return offsets.joinToString(", ") { offset ->
            (((start - 1 + offset) % 30) + 1).toString()
        }
    }

    fun sanitizeJsonText(raw: String): String {
        var text = raw
            .removePrefix("\uFEFF")
            .trim()
        if (text.isEmpty()) return ""

        // Extract fenced ```json ... ``` or ``` ... ``` block if present
        val fenceRegex = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)```")
        val fencedMatches = fenceRegex.findAll(text).map { it.groupValues[1].trim() }.toList()
        if (fencedMatches.isNotEmpty()) {
            val jsonCandidate = fencedMatches
                .filter { it.contains('{') && it.contains('}') }
                .maxByOrNull { it.length }
            if (!jsonCandidate.isNullOrBlank()) {
                text = jsonCandidate
            }
        }

        // Extract outermost { ... }
        val firstBrace = text.indexOf('{')
        val lastBrace = text.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            text = text.substring(firstBrace, lastBrace + 1)
        }

        // Normalize smart quotes
        text = text
            .replace('\u201C', '"')
            .replace('\u201D', '"')
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')

        return stripTrailingCommasAndComments(text).trim()
    }

    private fun stripTrailingCommasAndComments(input: String): String {
        val out = StringBuilder(input.length)
        var inString = false
        var escaped = false
        var i = 0
        val n = input.length

        while (i < n) {
            val ch = input[i]
            if (inString) {
                out.append(ch)
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                i++
                continue
            }

            if (ch == '"') {
                inString = true
                out.append(ch)
                i++
                continue
            }

            // Strip // single-line comments outside strings
            if (ch == '/' && i + 1 < n && input[i + 1] == '/') {
                while (i < n && input[i] != '\n') {
                    i++
                }
                continue
            }

            // Strip trailing comma before } or ]
            if (ch == ',') {
                var j = i + 1
                while (j < n && input[j].isWhitespace()) {
                    j++
                }
                if (j < n && (input[j] == '}' || input[j] == ']')) {
                    i++
                    continue
                }
            }

            out.append(ch)
            i++
        }
        return out.toString()
    }

    fun parseAndValidate(rawText: String): PlanParseResult {
        val sanitized = sanitizeJsonText(rawText)
        if (sanitized.isBlank()) {
            return PlanParseResult(
                plan = null,
                report = emptyReport(listOf("Input is empty — paste valid grove-plan-v1 JSON.")),
                sanitizedJson = sanitized
            )
        }

        val root = try {
            JSONObject(sanitized)
        } catch (e: Exception) {
            return PlanParseResult(
                plan = null,
                report = emptyReport(listOf("Invalid JSON syntax: ${e.message ?: "unable to parse object"}.")),
                sanitizedJson = sanitized
            )
        }

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // 1. schemaVersion
        val schemaVersion = if (root.has("schemaVersion") && !root.isNull("schemaVersion")) {
            val v = root.optInt("schemaVersion", -1)
            if (v != 1) {
                errors += "Unsupported schemaVersion '$v' (expected 1)."
            }
            v
        } else {
            1
        }

        // 2. profile
        val profileObj = root.optJSONObject("profile")
        val importedProfile = if (profileObj == null) {
            errors += "Missing required 'profile' object."
            null
        } else {
            parseProfile(profileObj, errors, warnings)
        }

        // 3. categories
        val categoriesArr = root.optJSONArray("categories")
        val categories = if (categoriesArr == null || categoriesArr.length() == 0) {
            errors += "Missing or empty 'categories' array — at least one category is required."
            emptyList()
        } else {
            parseCategories(categoriesArr, errors, warnings)
        }

        // 4. accounts (fills sensible defaults from CountryProfiles if omitted)
        val accountsArr = root.optJSONArray("accounts")
        val accounts = if (accountsArr == null || accountsArr.length() == 0) {
            if (importedProfile != null) {
                buildDefaultAccounts(importedProfile)
            } else {
                emptyList()
            }
        } else {
            parseAccounts(accountsArr, errors)
        }

        // 5. plannedBills
        val billsArr = root.optJSONArray("plannedBills")
        val plannedBills = if (billsArr != null) {
            parsePlannedBills(billsArr, errors)
        } else {
            emptyList()
        }

        // 6. groceries
        val groceriesArr = root.optJSONArray("groceries")
        val groceries = if (groceriesArr != null) {
            parseGroceries(groceriesArr, errors, warnings)
        } else {
            emptyList()
        }

        // 7. recipes
        val recipesArr = root.optJSONArray("recipes")
        val recipes = if (recipesArr != null) {
            parseRecipes(recipesArr, errors)
        } else {
            emptyList()
        }
        val recipesById = recipes.associateBy { it.id }

        // 8. weekPlans
        val weekPlansArr = root.optJSONArray("weekPlans")
        val weekPlans = if (weekPlansArr != null) {
            parseWeekPlans(weekPlansArr, recipesById, errors, warnings)
        } else {
            emptyList()
        }

        // 9. Budget & Kitchen summary metrics + soft warnings
        val totalMonthlyCaps = categories.sumOf { it.monthlyBudget }
        val weeklyCardTotal = categories
            .filter { it.pocketGroup == PocketGroup.POCKET_3 }
            .sumOf { it.monthlyBudget }
        val flexiblePotCount = categories.count { it.isFlexiblePot }

        if (importedProfile != null && importedProfile.monthlyIncome > 0.0 &&
            totalMonthlyCaps > importedProfile.monthlyIncome * 1.05
        ) {
            warnings += "Total category budgets (${formatNum(totalMonthlyCaps)} ${importedProfile.currency}) " +
                "exceed monthly income (${formatNum(importedProfile.monthlyIncome)} ${importedProfile.currency}) by more than 5%."
        }

        val (matchedMeals, totalMeals) = checkIngredientParity(
            weekPlans = weekPlans,
            groceries = groceries,
            recipesById = recipesById,
            warnings = warnings
        )

        val report = PlanValidationReport(
            errors = errors,
            warnings = warnings,
            totalMonthlyCaps = totalMonthlyCaps,
            weeklyCardTotal = weeklyCardTotal,
            flexiblePotCount = flexiblePotCount,
            matchedMeals = matchedMeals,
            totalMeals = totalMeals
        )

        if (errors.isNotEmpty() || importedProfile == null) {
            return PlanParseResult(
                plan = null,
                report = report,
                sanitizedJson = sanitized
            )
        }

        val plan = ImportedGrovePlan(
            schemaVersion = schemaVersion,
            profile = importedProfile,
            accounts = accounts,
            categories = categories,
            plannedBills = plannedBills,
            groceries = groceries,
            recipes = recipes,
            weekPlans = weekPlans
        )
        return PlanParseResult(plan = plan, report = report, sanitizedJson = sanitized)
    }

    fun exportToJson(plan: ImportedGrovePlan): String {
        val root = JSONObject()
        root.put("schemaVersion", plan.schemaVersion)

        val p = plan.profile
        root.put("profile", JSONObject().apply {
            put("countryCode", p.countryCode)
            put("city", p.city)
            put("currency", p.currency)
            put("currencySymbol", p.currencySymbol)
            put("monthlyIncome", p.monthlyIncome)
            put("monthStartDay", p.monthStartDay)
            put("weeklyTransferDays", p.weeklyTransferDays)
            put("rentAmount", p.rentAmount)
            put("savingsGoal", p.savingsGoal)
            put("weeklyCardName", p.weeklyCardName)
            put("vaultsLabel", p.vaultsLabel)
            put("dailyCalorieTarget", p.dailyCalorieTarget)
            put("dailyProteinTarget", p.dailyProteinTarget)
            put("appliances", JSONArray(p.appliances))
            put("dietNotes", p.dietNotes)
        })

        root.put("accounts", JSONArray().apply {
            plan.accounts.forEach { acc ->
                put(JSONObject().apply {
                    put("name", acc.name)
                    put("iconKey", acc.iconKey)
                    put("colorHex", acc.colorHex)
                    put("isSpace", acc.isSpace)
                    put("initialBalance", acc.initialBalance)
                    put("targetAmount", acc.targetAmount)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            plan.categories.forEach { cat ->
                put(JSONObject().apply {
                    put("name", cat.name)
                    put("iconKey", cat.iconKey)
                    put("colorHex", cat.colorHex)
                    put("monthlyBudget", cat.monthlyBudget)
                    put("pocketGroup", cat.pocketGroup)
                    put("isFlexiblePot", cat.isFlexiblePot)
                })
            }
        })

        root.put("plannedBills", JSONArray().apply {
            plan.plannedBills.forEach { bill ->
                put(JSONObject().apply {
                    put("title", bill.title)
                    put("amount", bill.amount)
                    put("dayOfMonth", bill.dayOfMonth)
                    put("type", bill.type)
                    put("accountName", bill.accountName)
                    if (bill.categoryName != null) {
                        put("categoryName", bill.categoryName)
                    } else {
                        put("categoryName", JSONObject.NULL)
                    }
                })
            }
        })

        root.put("groceries", JSONArray().apply {
            plan.groceries.forEach { item ->
                put(JSONObject().apply {
                    put("name", item.name)
                    put("store", item.store)
                    put("weekNumber", item.weekNumber)
                    put("quantityLabel", item.quantityLabel)
                    put("unitPrice", item.unitPrice)
                })
            }
        })

        root.put("recipes", JSONArray().apply {
            plan.recipes.forEach { recipe ->
                put(JSONObject().apply {
                    put("id", recipe.id)
                    put("title", recipe.title)
                    put("category", recipe.category)
                    put("appliances", JSONArray(recipe.appliances))
                    put("prepMinutes", recipe.prepMinutes)
                    put("cookMinutes", recipe.cookMinutes)
                    put("tempLabel", recipe.tempLabel)
                    put("caloriesKcal", recipe.caloriesKcal)
                    put("proteinGrams", recipe.proteinGrams)
                    put("estCost", recipe.estCost)
                    put("servings", recipe.servings)
                    put("ingredients", JSONArray().apply {
                        recipe.ingredients.forEach { ing ->
                            put(JSONObject().apply {
                                put("name", ing.name)
                                put("qty", ing.qty)
                                put("estPrice", ing.estPrice)
                                put("store", ing.store)
                                put("isPantryStaple", ing.isPantryStaple)
                            })
                        }
                    })
                    put("steps", JSONArray(recipe.steps))
                    put("proTip", recipe.proTip)
                })
            }
        })

        root.put("weekPlans", JSONArray().apply {
            plan.weekPlans.forEach { wk ->
                put(JSONObject().apply {
                    put("weekNumber", wk.weekNumber)
                    put("prepTitle", wk.prepTitle)
                    put("prepSubtitle", wk.prepSubtitle)
                    put("prepItems", JSONArray(wk.prepItems))
                    put("grocerySplit", JSONArray().apply {
                        wk.grocerySplit.forEach { (slot, summary) ->
                            put(JSONObject().apply {
                                put("slot", slot)
                                put("summary", summary)
                            })
                        }
                    })
                    put("days", JSONArray().apply {
                        wk.days.forEach { d ->
                            put(JSONObject().apply {
                                put("day", d.day)
                                put("breakfast", d.breakfast)
                                put("breakfastRecipeId", d.breakfastRecipeId)
                                put("lunch", d.lunch)
                                put("lunchRecipeId", d.lunchRecipeId)
                                put("dinner", d.dinner)
                                put("dinnerRecipeId", d.dinnerRecipeId)
                                put("appliances", d.appliances)
                                put("tip", d.tip)
                            })
                        }
                    })
                })
            }
        })

        return root.toString(2)
    }

    private fun parseProfile(
        obj: JSONObject,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ): ImportedProfile {
        val rawCode = obj.optString("countryCode", "CUSTOM").trim().uppercase().ifBlank { "CUSTOM" }
        val preset = CountryProfiles.byCode(rawCode)

        val city = obj.optString("city", preset.defaultCity).trim()
        val currency = obj.optString("currency", preset.currencyCode).trim().uppercase()
            .ifBlank { preset.currencyCode }
        val currencySymbol = obj.optString("currencySymbol", "").trim()
            .ifBlank { if (currency == preset.currencyCode) preset.currencySymbol else currency }

        val monthlyIncome = readFiniteDouble(obj, "monthlyIncome", Double.NaN)
        if (!monthlyIncome.isFinite() || monthlyIncome <= 0.0) {
            errors += "profile.monthlyIncome must be a finite number greater than 0."
        }

        val rawStartDay = obj.optInt("monthStartDay", 1)
        val monthStartDay = rawStartDay.coerceIn(1, 28)
        if (rawStartDay !in 1..28) {
            warnings += "profile.monthStartDay ($rawStartDay) clamped to $monthStartDay (1–28 supported)."
        }

        val weeklyTransferDays = obj.optString("weeklyTransferDays", "").trim()
            .ifBlank { computeWeeklyTransferDays(monthStartDay) }

        val rentAmount = readFiniteDouble(obj, "rentAmount", 0.0)
        if (!rentAmount.isFinite() || rentAmount < 0.0) {
            errors += "profile.rentAmount must be a finite non-negative number."
        }

        val savingsGoal = readFiniteDouble(obj, "savingsGoal", 0.0)
        if (!savingsGoal.isFinite() || savingsGoal < 0.0) {
            errors += "profile.savingsGoal must be a finite non-negative number."
        }

        val weeklyCardName = obj.optString("weeklyCardName", "").trim()
            .ifBlank { preset.defaultWeeklyCardName }
        val vaultsLabel = obj.optString("vaultsLabel", "").trim()
            .ifBlank { preset.defaultVaultsLabel }

        val dailyCalorieTarget = obj.optInt("dailyCalorieTarget", 0).coerceAtLeast(0)
        val dailyProteinTarget = obj.optInt("dailyProteinTarget", 0).coerceAtLeast(0)
        val appliances = parseStringArray(obj.optJSONArray("appliances"))
        val dietNotes = obj.optString("dietNotes", "").trim()

        return ImportedProfile(
            countryCode = rawCode,
            city = city,
            currency = currency,
            currencySymbol = currencySymbol,
            monthlyIncome = if (monthlyIncome.isFinite() && monthlyIncome > 0.0) monthlyIncome else 0.0,
            monthStartDay = monthStartDay,
            weeklyTransferDays = weeklyTransferDays,
            rentAmount = if (rentAmount.isFinite() && rentAmount >= 0.0) rentAmount else 0.0,
            savingsGoal = if (savingsGoal.isFinite() && savingsGoal >= 0.0) savingsGoal else 0.0,
            weeklyCardName = weeklyCardName,
            vaultsLabel = vaultsLabel,
            dailyCalorieTarget = dailyCalorieTarget,
            dailyProteinTarget = dailyProteinTarget,
            appliances = appliances,
            dietNotes = dietNotes
        )
    }

    private fun parseCategories(
        arr: JSONArray,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ): List<ImportedCategory> {
        val list = mutableListOf<ImportedCategory>()
        val seen = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) {
                errors += "categories[$i] is not a JSON object."
                continue
            }
            val name = obj.optString("name", "").trim()
            if (name.isBlank()) {
                errors += "categories[$i].name cannot be blank."
                continue
            }
            if (!seen.add(name.lowercase())) {
                warnings += "Duplicate category '$name' ignored."
                continue
            }
            val budget = readFiniteDouble(obj, "monthlyBudget", Double.NaN)
            if (!budget.isFinite() || budget < 0.0) {
                errors += "Category '$name' has invalid or negative monthlyBudget."
            }
            val rawPocket = obj.optString("pocketGroup", "").trim().uppercase()
            val pocketGroup = when (rawPocket) {
                PocketGroup.POCKET_1, PocketGroup.POCKET_2, PocketGroup.POCKET_3, PocketGroup.OTHER -> rawPocket
                "" -> inferPocketGroup(name)
                else -> {
                    warnings += "Category '$name' had unknown pocketGroup '$rawPocket'; mapped automatically."
                    inferPocketGroup(name)
                }
            }
            val iconKey = obj.optString("iconKey", "").trim().ifBlank { inferCategoryIconKey(name) }
            val colorHex = parseColorHex(obj, "colorHex", defaultColorForIcon(iconKey, i))
            val isFlexiblePot = obj.optBoolean("isFlexiblePot", false)

            list += ImportedCategory(
                name = name,
                iconKey = iconKey,
                colorHex = colorHex,
                monthlyBudget = if (budget.isFinite() && budget >= 0.0) budget else 0.0,
                pocketGroup = pocketGroup,
                isFlexiblePot = isFlexiblePot
            )
        }
        return list
    }

    private fun parseAccounts(arr: JSONArray, errors: MutableList<String>): List<ImportedAccount> {
        val list = mutableListOf<ImportedAccount>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) {
                errors += "accounts[$i] is not a JSON object."
                continue
            }
            val name = obj.optString("name", "").trim()
            if (name.isBlank()) {
                errors += "accounts[$i].name cannot be blank."
                continue
            }
            val isSpace = obj.optBoolean("isSpace", false)
            val iconKey = obj.optString("iconKey", "").trim()
                .ifBlank { if (isSpace) "savings" else inferAccountIconKey(name) }
            val colorHex = parseColorHex(obj, "colorHex", defaultColorForIcon(iconKey, i))
            val initialBalance = readFiniteDouble(obj, "initialBalance", 0.0)
            if (!initialBalance.isFinite() || initialBalance < 0.0) {
                errors += "Account '$name' has invalid or negative initialBalance."
            }
            val targetAmount = readFiniteDouble(obj, "targetAmount", 0.0)
            if (!targetAmount.isFinite() || targetAmount < 0.0) {
                errors += "Account '$name' has invalid or negative targetAmount."
            }

            list += ImportedAccount(
                name = name,
                iconKey = iconKey,
                colorHex = colorHex,
                isSpace = isSpace,
                initialBalance = if (initialBalance.isFinite() && initialBalance >= 0.0) initialBalance else 0.0,
                targetAmount = if (targetAmount.isFinite() && targetAmount >= 0.0) targetAmount else 0.0
            )
        }
        return list
    }

    private fun buildDefaultAccounts(profile: ImportedProfile): List<ImportedAccount> {
        val preset = CountryProfiles.byCode(profile.countryCode)
        val singular = singularVaultWord(profile.vaultsLabel)
        val accounts = mutableListOf(
            ImportedAccount(
                name = preset.defaultBankName,
                iconKey = "bank",
                colorHex = 0xFF0B6B4F,
                isSpace = false,
                initialBalance = 0.0,
                targetAmount = 0.0
            ),
            ImportedAccount(
                name = profile.weeklyCardName.ifBlank { preset.defaultWeeklyCardName },
                iconKey = "card",
                colorHex = 0xFF3E52A1,
                isSpace = false,
                initialBalance = 0.0,
                targetAmount = 0.0
            )
        )
        if (profile.rentAmount > 0.0) {
            accounts += ImportedAccount(
                name = "Rent $singular",
                iconKey = "rent",
                colorHex = 0xFF3E52A1,
                isSpace = true,
                initialBalance = 0.0,
                targetAmount = profile.rentAmount
            )
        }
        if (profile.savingsGoal > 0.0) {
            accounts += ImportedAccount(
                name = "Savings $singular",
                iconKey = "savings",
                colorHex = 0xFF7D3E8A,
                isSpace = true,
                initialBalance = 0.0,
                targetAmount = profile.savingsGoal
            )
        }
        return accounts
    }

    private fun parsePlannedBills(arr: JSONArray, errors: MutableList<String>): List<ImportedPlannedBill> {
        val list = mutableListOf<ImportedPlannedBill>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) {
                errors += "plannedBills[$i] is not a JSON object."
                continue
            }
            val title = obj.optString("title", "").trim()
            if (title.isBlank()) {
                errors += "plannedBills[$i].title cannot be blank."
                continue
            }
            val amount = readFiniteDouble(obj, "amount", Double.NaN)
            if (!amount.isFinite() || amount <= 0.0) {
                errors += "Planned bill '$title' must have a finite amount > 0."
            }
            val dayOfMonth = obj.optInt("dayOfMonth", 1).coerceIn(1, 28)
            val rawType = obj.optString("type", TxType.EXPENSE).trim().uppercase()
            if (rawType !in setOf(TxType.INCOME, TxType.EXPENSE, TxType.TRANSFER)) {
                errors += "Planned bill '$title' has invalid type '$rawType' (expected INCOME, EXPENSE, or TRANSFER)."
            }
            val accountName = obj.optString("accountName", "").trim()
            val rawCategoryName = if (obj.isNull("categoryName")) "" else obj.optString("categoryName", "").trim()
            val categoryName = rawCategoryName.ifBlank { null }

            list += ImportedPlannedBill(
                title = title,
                amount = if (amount.isFinite() && amount > 0.0) amount else 0.0,
                dayOfMonth = dayOfMonth,
                type = rawType,
                accountName = accountName,
                categoryName = categoryName
            )
        }
        return list
    }

    private fun parseGroceries(
        arr: JSONArray,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ): List<ImportedGrocery> {
        val list = mutableListOf<ImportedGrocery>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) {
                errors += "groceries[$i] is not a JSON object."
                continue
            }
            val name = obj.optString("name", "").trim()
            if (name.isBlank()) {
                errors += "groceries[$i].name cannot be blank."
                continue
            }
            val store = obj.optString("store", "Market").trim().ifBlank { "Market" }
            val rawWeek = obj.optInt("weekNumber", 0)
            val weekNumber = rawWeek.coerceIn(0, 4)
            if (rawWeek !in 0..4) {
                warnings += "Grocery '$name' weekNumber ($rawWeek) clamped to $weekNumber (0–4)."
            }
            val quantityLabel = obj.optString("quantityLabel", "1 unit").trim().ifBlank { "1 unit" }
            val unitPrice = readFiniteDouble(obj, "unitPrice", 0.0)
            if (!unitPrice.isFinite() || unitPrice < 0.0) {
                errors += "Grocery '$name' has invalid or negative unitPrice."
            }

            list += ImportedGrocery(
                name = name,
                store = store,
                weekNumber = weekNumber,
                quantityLabel = quantityLabel,
                unitPrice = if (unitPrice.isFinite() && unitPrice >= 0.0) unitPrice else 0.0
            )
        }
        return list
    }

    private fun parseRecipes(arr: JSONArray, errors: MutableList<String>): List<ImportedRecipe> {
        val list = mutableListOf<ImportedRecipe>()
        val seenIds = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) {
                errors += "recipes[$i] is not a JSON object."
                continue
            }
            val id = obj.optString("id", "").trim()
            val title = obj.optString("title", "").trim()
            if (id.isBlank()) {
                errors += "recipes[$i].id cannot be blank."
                continue
            }
            if (!seenIds.add(id)) {
                errors += "Duplicate recipe id '$id'."
                continue
            }
            if (title.isBlank()) {
                errors += "Recipe '$id' is missing a title."
                continue
            }

            val category = obj.optString("category", "Main").trim().ifBlank { "Main" }
            val appliances = parseStringArray(obj.optJSONArray("appliances"))
            val prepMinutes = obj.optInt("prepMinutes", 5).coerceAtLeast(0)
            val cookMinutes = obj.optInt("cookMinutes", 10).coerceAtLeast(0)
            val tempLabel = obj.optString("tempLabel", "").trim()
            val caloriesKcal = obj.optInt("caloriesKcal", 0).coerceAtLeast(0)
            val proteinGrams = obj.optInt("proteinGrams", 0).coerceAtLeast(0)
            val estCost = readFiniteDouble(obj, "estCost", 0.0)
            if (!estCost.isFinite() || estCost < 0.0) {
                errors += "Recipe '$id' has invalid or negative estCost."
            }
            val servings = obj.optInt("servings", 1).coerceAtLeast(1)

            val ingredients = mutableListOf<ImportedIngredient>()
            val ingArr = obj.optJSONArray("ingredients")
            if (ingArr != null) {
                for (j in 0 until ingArr.length()) {
                    val ingObj = ingArr.optJSONObject(j) ?: continue
                    val ingName = ingObj.optString("name", "").trim()
                    if (ingName.isBlank()) continue
                    val estPrice = readFiniteDouble(ingObj, "estPrice", 0.0)
                    if (!estPrice.isFinite() || estPrice < 0.0) {
                        errors += "Recipe '$id' ingredient '$ingName' has invalid or negative estPrice."
                    }
                    ingredients += ImportedIngredient(
                        name = ingName,
                        qty = ingObj.optString("qty", "").trim(),
                        estPrice = if (estPrice.isFinite() && estPrice >= 0.0) estPrice else 0.0,
                        store = ingObj.optString("store", "").trim(),
                        isPantryStaple = ingObj.optBoolean("isPantryStaple", false)
                    )
                }
            }

            val steps = parseStringArray(obj.optJSONArray("steps"))
            val proTip = obj.optString("proTip", "").trim()

            list += ImportedRecipe(
                id = id,
                title = title,
                category = category,
                appliances = appliances,
                prepMinutes = prepMinutes,
                cookMinutes = cookMinutes,
                tempLabel = tempLabel,
                caloriesKcal = caloriesKcal,
                proteinGrams = proteinGrams,
                estCost = if (estCost.isFinite() && estCost >= 0.0) estCost else 0.0,
                servings = servings,
                ingredients = ingredients,
                steps = steps,
                proTip = proTip
            )
        }
        return list
    }

    private fun parseWeekPlans(
        arr: JSONArray,
        recipesById: Map<String, ImportedRecipe>,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ): List<ImportedWeekPlan> {
        val list = mutableListOf<ImportedWeekPlan>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) {
                errors += "weekPlans[$i] is not a JSON object."
                continue
            }
            val rawWeek = obj.optInt("weekNumber", i + 1)
            val weekNumber = rawWeek.coerceIn(1, 4)
            if (rawWeek !in 1..4) {
                warnings += "weekPlans[$i].weekNumber ($rawWeek) clamped to $weekNumber (1–4)."
            }
            val prepTitle = obj.optString("prepTitle", "Week $weekNumber Prep").trim()
            val prepSubtitle = obj.optString("prepSubtitle", "").trim()
            val prepItems = parseStringArray(obj.optJSONArray("prepItems"))
            val grocerySplit = parseGrocerySplit(obj.opt("grocerySplit"))

            val days = mutableListOf<ImportedMealDay>()
            val daysArr = obj.optJSONArray("days")
            if (daysArr != null) {
                for (d in 0 until daysArr.length()) {
                    val dayObj = daysArr.optJSONObject(d) ?: continue
                    val dayName = dayObj.optString("day", "Day ${d + 1}").trim()
                    val bId = dayObj.optString("breakfastRecipeId", "").trim()
                    val lId = dayObj.optString("lunchRecipeId", "").trim()
                    val dId = dayObj.optString("dinnerRecipeId", "").trim()

                    if (bId.isNotBlank() && bId !in recipesById) {
                        errors += "Week $weekNumber $dayName (Breakfast): recipeId '$bId' not found in recipes."
                    }
                    if (lId.isNotBlank() && lId !in recipesById) {
                        errors += "Week $weekNumber $dayName (Lunch): recipeId '$lId' not found in recipes."
                    }
                    if (dId.isNotBlank() && dId !in recipesById) {
                        errors += "Week $weekNumber $dayName (Dinner): recipeId '$dId' not found in recipes."
                    }

                    days += ImportedMealDay(
                        day = dayName,
                        breakfast = dayObj.optString("breakfast", recipesById[bId]?.title ?: "").trim(),
                        breakfastRecipeId = bId,
                        lunch = dayObj.optString("lunch", recipesById[lId]?.title ?: "").trim(),
                        lunchRecipeId = lId,
                        dinner = dayObj.optString("dinner", recipesById[dId]?.title ?: "").trim(),
                        dinnerRecipeId = dId,
                        appliances = dayObj.optString("appliances", "").trim(),
                        tip = dayObj.optString("tip", "").trim()
                    )
                }
            }

            list += ImportedWeekPlan(
                weekNumber = weekNumber,
                prepTitle = prepTitle,
                prepSubtitle = prepSubtitle,
                prepItems = prepItems,
                grocerySplit = grocerySplit,
                days = days
            )
        }
        return list
    }

    private fun parseGrocerySplit(raw: Any?): List<Pair<String, String>> {
        if (raw == null || raw == JSONObject.NULL) return emptyList()
        val out = mutableListOf<Pair<String, String>>()
        when (raw) {
            is JSONArray -> {
                for (i in 0 until raw.length()) {
                    when (val el = raw.opt(i)) {
                        is JSONObject -> {
                            val slot = el.optString("slot", el.optString("first", "")).trim()
                            val summary = el.optString("summary", el.optString("second", "")).trim()
                            if (slot.isNotBlank() || summary.isNotBlank()) out += slot to summary
                        }
                        is JSONArray -> {
                            if (el.length() >= 2) {
                                out += el.optString(0, "").trim() to el.optString(1, "").trim()
                            }
                        }
                    }
                }
            }
            is JSONObject -> {
                val keys = raw.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out += k to raw.optString(k, "").trim()
                }
            }
        }
        return out
    }

    private fun checkIngredientParity(
        weekPlans: List<ImportedWeekPlan>,
        groceries: List<ImportedGrocery>,
        recipesById: Map<String, ImportedRecipe>,
        warnings: MutableList<String>
    ): Pair<Int, Int> {
        if (weekPlans.isEmpty()) return 0 to 0

        var totalMeals = 0
        var matchedMeals = 0

        for (wkPlan in weekPlans) {
            val wk = wkPlan.weekNumber.coerceIn(1, 4)
            val availableCanonicalKeys = mutableSetOf<String>()
            val availableTokenSets = mutableListOf<Set<String>>()
            val availableRawNormalized = mutableListOf<String>()

            groceries.forEach { item ->
                val itemKeys = KitchenPantry.classifyItemName(item.name)
                val isDirect = item.weekNumber == 0 || item.weekNumber == wk
                val isCarryover = item.weekNumber == wk - 1 && (
                    itemKeys.any { it in carryoverKeys } ||
                        hasCarryoverHint(item.name) ||
                        hasCarryoverHint(item.quantityLabel)
                    )
                val isPantryItem = itemKeys.any { it in pantryKeys }

                if (isDirect || isCarryover || isPantryItem) {
                    availableCanonicalKeys += itemKeys
                    val norm = normalizeText(item.name)
                    availableRawNormalized += norm
                    availableTokenSets += meaningfulTokens(item.name)
                }
            }

            // Pantry staples are cupboard staples once present or implicitly assumed when marked isPantryStaple
            availableCanonicalKeys += pantryKeys

            for (day in wkPlan.days) {
                val slots = listOf(
                    "Breakfast" to day.breakfastRecipeId,
                    "Lunch" to day.lunchRecipeId,
                    "Dinner" to day.dinnerRecipeId
                )
                for ((slotLabel, recipeId) in slots) {
                    if (recipeId.isBlank()) continue
                    val recipe = recipesById[recipeId] ?: continue
                    totalMeals++

                    val missing = findMissingIngredients(
                        recipe = recipe,
                        availableCanonicalKeys = availableCanonicalKeys,
                        availableTokenSets = availableTokenSets,
                        availableRawNormalized = availableRawNormalized
                    )
                    if (missing.isEmpty()) {
                        matchedMeals++
                    } else {
                        warnings += "Week $wk · ${day.day} ($slotLabel — '${recipe.title}'): " +
                            "missing ${missing.joinToString(", ")}."
                    }
                }
            }
        }

        return matchedMeals to totalMeals
    }

    private fun findMissingIngredients(
        recipe: ImportedRecipe,
        availableCanonicalKeys: Set<String>,
        availableTokenSets: List<Set<String>>,
        availableRawNormalized: List<String>
    ): List<String> {
        if (recipe.ingredients.isEmpty()) return emptyList()
        val missing = linkedSetOf<String>()

        for (ing in recipe.ingredients) {
            if (ing.isPantryStaple) continue

            val canonicalKeys = KitchenPantry.classifyItemName(ing.name)
            if (canonicalKeys.isNotEmpty()) {
                val missingCanonical = canonicalKeys.filter { it !in availableCanonicalKeys }
                if (missingCanonical.isNotEmpty()) {
                    missingCanonical.forEach { missing += IngredientKey.displayName(it) }
                }
                continue
            }

            // Universal fallback matching for international / custom groceries
            val tokens = meaningfulTokens(ing.name)
            if (tokens.isEmpty() || tokens.all { it in implicitPantryTokens }) continue

            val normIng = normalizeText(ing.name)
            val matched = availableRawNormalized.any { gNorm ->
                gNorm == normIng ||
                    (normIng.length >= 4 && gNorm.contains(normIng)) ||
                    (gNorm.length >= 4 && normIng.contains(gNorm))
            } || availableTokenSets.any { gTokens ->
                tokens.any { t -> t in gTokens }
            }

            if (!matched) {
                missing += ing.name
            }
        }
        return missing.toList()
    }

    private fun hasCarryoverHint(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("2 wk") ||
            lower.contains("2-wk") ||
            lower.contains("2 week") ||
            lower.contains("two week") ||
            lower.contains("multi-week") ||
            lower.contains("carryover")
    }

    private fun normalizeText(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun meaningfulTokens(text: String): Set<String> =
        normalizeText(text)
            .split(' ')
            .asSequence()
            .map { singularize(it) }
            .filter { it.length >= 3 && it !in fillerTokens }
            .toSet()

    private fun singularize(token: String): String = when {
        token.endsWith("ies") && token.length > 4 -> token.dropLast(3) + "y"
        token.endsWith("oes") && token.length > 4 -> token.dropLast(2)
        token.endsWith("s") && !token.endsWith("ss") && token.length > 3 -> token.dropLast(1)
        else -> token
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotEmpty()) out += s
        }
        return out
    }

    private fun readFiniteDouble(obj: JSONObject, key: String, fallback: Double): Double {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        val raw = obj.opt(key)
        val parsed = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.trim().replace(",", "").toDoubleOrNull() ?: Double.NaN
            else -> Double.NaN
        }
        return parsed
    }

    private fun parseColorHex(obj: JSONObject, key: String, fallback: Long): Long {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        val raw = obj.opt(key)
        return when (raw) {
            is Number -> raw.toLong()
            is String -> {
                val cleaned = raw.trim()
                    .removePrefix("#")
                    .removePrefix("0x")
                    .removePrefix("0X")
                val value = cleaned.toLongOrNull(16) ?: return fallback
                if (cleaned.length <= 6) value or 0xFF000000L else value
            }
            else -> fallback
        }
    }

    private fun inferPocketGroup(categoryName: String): String {
        val n = categoryName.lowercase()
        return when {
            n.contains("rent") || n.contains("saving") -> PocketGroup.POCKET_1
            n.contains("grocer") || n.contains("date") || n.contains("coffee") ||
                n.contains("takeout") || n.contains("transport") || n.contains("commute") ||
                n.contains("cigarette") || n.contains("dining") || n.contains("food") -> PocketGroup.POCKET_3
            else -> PocketGroup.POCKET_2
        }
    }

    internal fun inferCategoryIconKey(categoryName: String): String {
        val n = categoryName.lowercase()
        return when {
            n.contains("grocer") || n.contains("supermarket") -> "groceries"
            n.contains("date") || n.contains("partner") || n.contains("romance") -> "dates"
            n.contains("coffee") || n.contains("cafe") || n.contains("takeout") -> "coffee"
            n.contains("food") || n.contains("dining") -> "food"
            n.contains("transport") || n.contains("commute") || n.contains("fuel") || n.contains("transit") -> "transport"
            n.contains("bill") || n.contains("util") || n.contains("fee") || n.contains("debt") || n.contains("loan") -> "bills"
            n.contains("pet") || n.contains("cat") || n.contains("dog") -> "pets"
            n.contains("house") || n.contains("clean") || n.contains("home") -> "household"
            n.contains("cigar") || n.contains("smok") || n.contains("vape") -> "cigarettes"
            n.contains("rent") -> "rent"
            n.contains("sav") -> "savings"
            n.contains("gym") || n.contains("fit") || n.contains("med") || n.contains("health") -> "medical"
            n.contains("shop") || n.contains("cloth") -> "shopping"
            n.contains("entertain") || n.contains("movie") || n.contains("fun") -> "entertainment"
            n.contains("gift") || n.contains("family") || n.contains("support") -> "gift"
            n.contains("travel") || n.contains("flight") -> "travel"
            n.contains("tech") || n.contains("sub") -> "tech"
            n.contains("personal") -> "personal"
            else -> "category"
        }
    }

    private fun inferAccountIconKey(name: String): String {
        val n = name.lowercase()
        return when {
            n.contains("cash") -> "cash"
            n.contains("rent") -> "rent"
            n.contains("sav") -> "savings"
            n.contains("card") || n.contains("monzo") || n.contains("telda") ||
                n.contains("revolut") || n.contains("n26") || n.contains("wio") -> "card"
            else -> "bank"
        }
    }

    private fun defaultColorForIcon(iconKey: String, index: Int): Long = when (iconKey.lowercase()) {
        "bank", "groceries" -> 0xFF0B6B4F
        "card", "telda", "rent", "transport", "personal" -> 0xFF3E52A1
        "savings", "vault", "bills", "shopping" -> 0xFF7D3E8A
        "dates", "gift", "medical" -> 0xFFB83146
        "cash", "coffee", "food" -> 0xFFA64419
        "pets" -> 0xFF006874
        "household", "cleaning" -> 0xFF546524
        "cigarettes", "entertainment" -> 0xFF9C6500
        else -> defaultPalette[index % defaultPalette.size]
    }

    internal fun singularVaultWord(vaultsLabel: String): String {
        val lastWord = vaultsLabel.trim().split(Regex("\\s+")).lastOrNull().orEmpty()
        if (lastWord.isBlank()) return "Vault"
        return if (lastWord.length > 3 && lastWord.endsWith("s", ignoreCase = true) &&
            !lastWord.endsWith("ss", ignoreCase = true)
        ) {
            lastWord.dropLast(1)
        } else {
            lastWord
        }
    }

    private fun formatNum(value: Double): String {
        val rounded = value.roundToLong()
        return if (kotlin.math.abs(value - rounded.toDouble()) < 0.01) {
            rounded.toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value)
        }
    }

    private fun emptyReport(errors: List<String>) = PlanValidationReport(
        errors = errors,
        warnings = emptyList(),
        totalMonthlyCaps = 0.0,
        weeklyCardTotal = 0.0,
        flexiblePotCount = 0,
        matchedMeals = 0,
        totalMeals = 0
    )
}
