package com.mizan.budget.data.onboarding

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class OnboardingProfile(
    val countryCode: String = "EG",
    val countryName: String = "Egypt",
    val city: String = "Cairo",
    val currencyCode: String = "EGP",
    val currencySymbol: String = "EGP",
    val monthlyIncome: Double = 17000.0,
    val monthStartDay: Int = 27,
    val rentAmount: Double = 6000.0,
    val savingsGoal: Double = 2000.0,
    val bankName: String = "Bank",
    val weeklyCardName: String = "Telda",
    val includeCash: Boolean = true,
    val vaultsLabel: String = "Telda Spaces",
    val hasPartner: Boolean = false,
    val hasPets: Boolean = false,
    val petsNote: String = "",
    val smokes: Boolean = false,
    val hasCommute: Boolean = true,
    val hasGym: Boolean = false,
    val hasSubscriptions: Boolean = true,
    val hasFamilySupport: Boolean = false,
    val hasDebt: Boolean = false,
    val extraLifestyleNotes: String = "",
    val customCategories: List<String> = emptyList(),
    val includeKitchen: Boolean = true,
    val appliances: Set<String> = setOf("Air Fryer", "Microwave", "Rice Cooker"),
    val mealsPerDay: Int = 3,
    val dailyCalorieTarget: Int = 0,
    val dailyProteinTarget: Int = 0,
    val dietTags: Set<String> = emptySet(),
    val preferredStores: String = "",
    val foodNotes: String = "",
    val selectedCategories: Set<String> = emptySet(),
    val flexiblePotCategories: Set<String> = emptySet()
) {
    companion object {
        fun universalFresh(): OnboardingProfile = OnboardingProfile(
            countryCode = "",
            countryName = "",
            city = "",
            currencyCode = "USD",
            currencySymbol = "$",
            monthlyIncome = 0.0,
            monthStartDay = 1,
            rentAmount = 0.0,
            savingsGoal = 0.0,
            bankName = "Main Bank",
            weeklyCardName = "Spending Card",
            includeCash = true,
            vaultsLabel = "Savings Vaults"
        )
    }
}

object AiPromptBuilder {

    fun buildGenerationPrompt(profile: OnboardingProfile): String {
        val preset = CountryProfiles.byCode(profile.countryCode)
        val countryCodeClean = profile.countryCode.trim().uppercase().ifBlank { preset.code }
        val countryName = profile.countryName.trim().ifBlank { preset.name }
        val city = profile.city.trim().ifBlank { preset.defaultCity.ifBlank { countryName } }
        val currency = profile.currencyCode.trim().uppercase().ifBlank { preset.currencyCode }
        val symbol = profile.currencySymbol.trim().ifBlank { preset.currencySymbol }
        val startDay = profile.monthStartDay.coerceIn(1, 28)
        val transferDays = PlanImportEngine.computeWeeklyTransferDays(startDay)
        val bankName = profile.bankName.trim().ifBlank { preset.defaultBankName }
        val weeklyCardName = profile.weeklyCardName.trim().ifBlank { preset.defaultWeeklyCardName }
        val vaultsLabel = profile.vaultsLabel.trim().ifBlank { preset.defaultVaultsLabel }
        val singularVault = PlanImportEngine.singularVaultWord(vaultsLabel)
        val storesText = profile.preferredStores.trim()
            .ifBlank { preset.sampleStores.joinToString(", ") }
        val primaryStore = storesText.split(',').firstOrNull()?.trim().orEmpty().ifBlank { "Supermarket" }
        val appliancesList = if (profile.appliances.isEmpty()) {
            listOf("Stove/Hob")
        } else {
            profile.appliances.toList()
        }

        val flexibleLower = (
            profile.flexiblePotCategories.map { it.trim() } +
                if (profile.hasPets) listOf("Pets") else emptyList()
            )
            .filter { it.isNotEmpty() }
            .map { it.lowercase() }
            .toSet()

        fun isFlex(name: String): Boolean {
            val lower = name.trim().lowercase()
            return flexibleLower.any { flex -> lower == flex || lower.contains(flex) || flex.contains(lower) }
        }

        val requestedCategories = linkedMapOf<String, String>()
        fun addCategoryReq(label: String) {
            val clean = label.trim()
            if (clean.isEmpty()) return
            val key = clean.lowercase()
            if (!requestedCategories.containsKey(key)) {
                requestedCategories[key] = if (isFlex(clean)) "$clean [MUST set \"isFlexiblePot\": true in POCKET_2]" else clean
            }
        }

        profile.selectedCategories.forEach { addCategoryReq(it) }
        if (profile.hasPartner) addCategoryReq("Partner / Dates")
        if (profile.hasPets) addCategoryReq(
            profile.petsNote.trim().let { note -> if (note.isNotEmpty()) "Pets ($note)" else "Pets" }
        )
        if (profile.smokes) addCategoryReq("Smoking / Vaping")
        if (profile.hasCommute) addCategoryReq("Transport")
        if (profile.hasGym) addCategoryReq("Gym & Fitness")
        if (profile.hasSubscriptions) addCategoryReq("Subscriptions")
        if (profile.hasFamilySupport) addCategoryReq("Family Support")
        if (profile.hasDebt) addCategoryReq("Debt / Loans")
        profile.customCategories.forEach { addCategoryReq(it) }
        profile.flexiblePotCategories.forEach { addCategoryReq(it) }

        val flexiblePotDisplay = (
            profile.flexiblePotCategories.map { it.trim() } +
                if (profile.hasPets) listOf("Pets") else emptyList()
            )
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

        val nutritionLine = buildString {
            if (profile.dailyCalorieTarget > 0) {
                append("${profile.dailyCalorieTarget} kcal/day (±150 kcal daily total across breakfast + lunch + dinner)")
            } else {
                append("No strict calorie target (still include realistic integer caloriesKcal on every recipe)")
            }
            if (profile.dailyProteinTarget > 0) {
                append(" | ${profile.dailyProteinTarget}g protein/day (±15g daily total across meals)")
            } else {
                append(" | Balanced protein focus (include realistic integer proteinGrams on every recipe)")
            }
        }

        val appliancesJson = appliancesList.joinToString(", ") { "\"${escapeJson(it)}\"" }
        val dietNotesCombined = listOfNotNull(
            profile.dietTags.takeIf { it.isNotEmpty() }?.joinToString(", "),
            profile.foodNotes.trim().takeIf { it.isNotEmpty() }
        ).joinToString(" · ")

        val kitchenInstructions = if (profile.includeKitchen) {
            val macroConstraint = buildString {
                if (profile.dailyCalorieTarget > 0) {
                    append("- **DAILY CALORIE TARGET**: Sum of `breakfast + lunch + dinner` `caloriesKcal` on EVERY single day MUST land within `±150 kcal` of ${profile.dailyCalorieTarget} kcal.\n")
                }
                if (profile.dailyProteinTarget > 0) {
                    append("- **DAILY PROTEIN TARGET**: Sum of `breakfast + lunch + dinner` `proteinGrams` on EVERY single day MUST land within `±15g` of ${profile.dailyProteinTarget}g.\n")
                }
            }.trimEnd()
            """
            |### KITCHEN, GROCERY & MACRO RULES (STRICT)
            |- Preferred Stores: $storesText
            |- Allowed Appliances ONLY: ${appliancesList.joinToString(", ")}. Do NOT include any recipe requiring appliances outside this list!
            |- Meals per day: ${profile.mealsPerDay.coerceIn(1, 4)} (populate `breakfast`, `lunch`, `dinner` on each day; if 2 meals/day, leave the skipped slot `""` and its `*RecipeId` `""`).
            |- Daily Nutrition Target: $nutritionLine
            ${if (macroConstraint.isNotEmpty()) "|$macroConstraint\n" else ""}|- Diet / Allergies / Food Notes: ${dietNotesCombined.ifBlank { "None specified" }}
            |- EVERY recipe MUST include realistic integer `caloriesKcal` and `proteinGrams`, `estCost` in $currency, `ingredients`, `steps`, and `proTip`.
            |- **MULTI-WEEK CARRYOVER RULE**: Include `"(2 wks)"` in `quantityLabel` for multi-week carryover items bought in Week 1 or Week 3 (e.g., `"12-pack (2 wks)"`, `"1 kg (2 wks)"`) so Grove's parity checker carries them into Week 2 / Week 4 automatically.
            |- **100% INGREDIENT PARITY RULE (CRITICAL)**:
              - `groceries` uses `weekNumber: 0` (Every Week Core), and `weekNumber: 1..4` (week-specific rotation items).
              - Every recipe scheduled in `weekPlans` for Week `w` (`1..4`) MUST ONLY use ingredients from:
                1) `weekNumber: 0` (Every Week Core), OR
                2) `weekNumber: w` (that exact week), OR
                3) Multi-week carryover items (`"(2 wks)"`) bought in `weekNumber: w - 1`, OR
                4) Basic cupboard pantry items marked `"isPantryStaple": true` (cooking oil, salt, spices).
              - NEVER schedule a recipe in Week 1 that requires an ingredient only bought in Week 2 or Week 4!
              - Match each recipe ingredient `name` clearly to its corresponding `groceries` item `name` so automated parity verification passes 100%.
            |- **GROCERY BUDGET CAP**: `(4 × sum of weekNumber: 0 unitPrices) + sum(weekNumber: 1..4 unitPrices)` MUST be `<= Groceries monthlyBudget`!
            |- Generate 12–18 practical recipes and 4 complete `weekPlans` (`weekNumber` 1 to 4, 7 days each).
            """.trimMargin()
        } else {
            """
            |### KITCHEN & MEAL PLAN RULES
            |- User selected Budget-Only mode (no meal planning needed right now).
            |- Return empty arrays for `"groceries": []`, `"recipes": []`, and `"weekPlans": []`.
            """.trimMargin()
        }

        val incomeFmt = formatNum(profile.monthlyIncome)
        val rentFmt = formatNum(profile.rentAmount)
        val savingsFmt = formatNum(profile.savingsGoal)
        val spendableSample = (profile.monthlyIncome - profile.rentAmount - profile.savingsGoal).coerceAtLeast(0.0)
        val sampleGroceries = formatNum((spendableSample * 0.34).coerceAtLeast(0.0))
        val sampleTransport = formatNum((spendableSample * 0.12).coerceAtLeast(0.0))
        val sampleCoffee = formatNum((spendableSample * 0.08).coerceAtLeast(0.0))
        val sampleBills = formatNum((spendableSample * 0.22).coerceAtLeast(0.0))
        val sampleHousehold = formatNum((spendableSample * 0.12).coerceAtLeast(0.0))
        val sampleFlex = formatNum((spendableSample - (spendableSample * 0.34) - (spendableSample * 0.12) - (spendableSample * 0.08) - (spendableSample * 0.22) - (spendableSample * 0.12)).coerceAtLeast(0.0))

        val kitchenTemplateJson = if (profile.includeKitchen) {
            """
            |  "groceries": [
            |    { "name": "Chicken Breast", "store": "${escapeJson(primaryStore)}", "weekNumber": 0, "quantityLabel": "1 kg", "unitPrice": 0 },
            |    { "name": "Eggs", "store": "${escapeJson(primaryStore)}", "weekNumber": 1, "quantityLabel": "12-pack (2 wks)", "unitPrice": 0 }
            |  ],
            |  "recipes": [
            |    {
            |      "id": "snake_case_id",
            |      "title": "Recipe Title",
            |      "category": "Breakfast | Main | Dinner | Side",
            |      "appliances": ["${escapeJson(appliancesList.first())}"],
            |      "prepMinutes": 5,
            |      "cookMinutes": 15,
            |      "tempLabel": "190°C",
            |      "caloriesKcal": 520,
            |      "proteinGrams": 40,
            |      "estCost": 0,
            |      "servings": 1,
            |      "ingredients": [
            |        { "name": "Chicken Breast", "qty": "250g", "estPrice": 0, "store": "${escapeJson(primaryStore)}", "isPantryStaple": false }
            |      ],
            |      "steps": ["Step 1..."],
            |      "proTip": "Helpful tip"
            |    }
            |  ],
            |  "weekPlans": [
            |    {
            |      "weekNumber": 1,
            |      "prepTitle": "Week 1 Prep",
            |      "prepSubtitle": "10-min batch prep",
            |      "prepItems": ["Prep note 1..."],
            |      "grocerySplit": [
            |        { "slot": "Breakfasts", "summary": "..." },
            |        { "slot": "Main Meals", "summary": "..." }
            |      ],
            |      "days": [
            |        {
            |          "day": "Monday",
            |          "breakfast": "Meal title",
            |          "breakfastRecipeId": "snake_case_id",
            |          "lunch": "Meal title",
            |          "lunchRecipeId": "snake_case_id",
            |          "dinner": "Meal title",
            |          "dinnerRecipeId": "snake_case_id",
            |          "appliances": "${escapeJson(appliancesList.first())}",
            |          "tip": "Daily tip"
            |        }
            |      ]
            |    }
            |  ]
            """.trimMargin()
        } else {
            """
            |  "groceries": [],
            |  "recipes": [],
            |  "weekPlans": []
            """.trimMargin()
        }

        val optionalRentAccountLine = if (profile.rentAmount > 0.0) {
            "\n    { \"name\": \"Rent ${escapeJson(singularVault)}\", \"iconKey\": \"rent\", \"colorHex\": \"#3E52A1\", \"isSpace\": true, \"initialBalance\": 0, \"targetAmount\": $rentFmt },"
        } else ""
        val optionalSavingsAccountLine = if (profile.savingsGoal > 0.0) {
            "\n    { \"name\": \"Savings ${escapeJson(singularVault)}\", \"iconKey\": \"savings\", \"colorHex\": \"#7D3E8A\", \"isSpace\": true, \"initialBalance\": 0, \"targetAmount\": $savingsFmt },"
        } else ""
        val optionalCashAccountLine = if (profile.includeCash) {
            "\n    { \"name\": \"Cash\", \"iconKey\": \"cash\", \"colorHex\": \"#A64419\", \"isSpace\": false, \"initialBalance\": 0, \"targetAmount\": 0 },"
        } else ""
        val optionalRentCategoryLine = if (profile.rentAmount > 0.0) {
            "\n    { \"name\": \"Rent\", \"iconKey\": \"rent\", \"colorHex\": \"#3E52A1\", \"monthlyBudget\": $rentFmt, \"pocketGroup\": \"POCKET_1\", \"isFlexiblePot\": false },"
        } else ""
        val optionalSavingsCategoryLine = if (profile.savingsGoal > 0.0) {
            "\n    { \"name\": \"Savings\", \"iconKey\": \"savings\", \"colorHex\": \"#7D3E8A\", \"monthlyBudget\": $savingsFmt, \"pocketGroup\": \"POCKET_1\", \"isFlexiblePot\": false },"
        } else ""
        val optionalRentBillLine = if (profile.rentAmount > 0.0) {
            "\n    { \"title\": \"Rent → Rent ${escapeJson(singularVault)}\", \"amount\": $rentFmt, \"dayOfMonth\": $startDay, \"type\": \"TRANSFER\", \"accountName\": \"Rent ${escapeJson(singularVault)}\", \"categoryName\": \"Rent\" },"
        } else ""
        val optionalSavingsBillLine = if (profile.savingsGoal > 0.0) {
            "\n    { \"title\": \"Savings → Savings ${escapeJson(singularVault)}\", \"amount\": $savingsFmt, \"dayOfMonth\": $startDay, \"type\": \"TRANSFER\", \"accountName\": \"Savings ${escapeJson(singularVault)}\", \"categoryName\": \"Savings\" },"
        } else ""

        return """
            |You are building a complete, realistic personal budget and kitchen plan for **Grove** in strict `grove-plan-v1` JSON format.
            |
            |### USER PROFILE
            |- Location: $city, $countryName (countryCode: "$countryCodeClean")
            |- Currency: $currency (symbol: "$symbol")
            |- Monthly Net Income: $incomeFmt $currency
            |- Payday / Cycle Start Day: Day $startDay (weekly transfer days: "$transferDays")
            |- Fixed Monthly Rent: $rentFmt $currency
            |- Monthly Savings Goal: $savingsFmt $currency
            |
            |### WALLETS & VAULTS
            |- Main Bank Account: "$bankName" (`isSpace: false`, `iconKey: "bank"`)
            |- Weekly Rollover Card: "$weeklyCardName" (`isSpace: false`, `iconKey: "card"`)
            |- Cash Wallet: ${if (profile.includeCash) "Include \"Cash\" (`isSpace: false`, `iconKey: \"cash\"`)" else "Do NOT include a Cash wallet"}
            |- Vaults / Spaces Label: "$vaultsLabel" (create `"Rent $singularVault"` if rent > 0 and `"Savings $singularVault"` if savings > 0, both with `isSpace: true`)
            |
            |### GROVE UI & BUDGET ARCHITECTURE GUIDE (HOW GROVE RENDERS YOUR JSON)
            |Grove renders categories into four distinct UI sections based on `pocketGroup` and `isFlexiblePot`. Follow these exact bounds so the Budget tab looks clean and balanced:
            |1. `"POCKET_1"` (**Payday Spaces — MAX 2 categories**): ONLY `"Rent"` and `"Savings"` (when > 0). NEVER put groceries, utilities, or everyday spending in `POCKET_1`.
            |2. `"POCKET_3"` (**Weekly Rollover Card — $weeklyCardName — 3 to 6 everyday categories**): Categories like `Groceries`, `Dates` / `Dining & Takeout`, `Coffee & Snacks`, `Transport`, `Smoking`. Grove divides each `POCKET_3` category `÷ 4` into Weekly Smart Rollover bars at the top of the Budget tab! Keep `"isFlexiblePot": false` on `POCKET_3` categories.
            |3. `"POCKET_2"` with `"isFlexiblePot": true` (**Pay-As-You-Go Pot cards — 0 to 2 lumpy categories**): Categories like `Pets`, `Gifts`, `Car Maintenance` render as dedicated terracotta quick-log pot cards with no weekly cap and **NO** fixed bill in `plannedBills`.
            |4. `"POCKET_2"` with `"isFlexiblePot": false` (**Monthly Bills & Reserve Caps — 2 to 4 categories**): Categories like `Bills & Fees`, `Household`, `Personal`, `Gym & Fitness`, `Health & Medical` render as clean monthly meters.
            |
            |### STRICT ICON & COLOR PALETTE
            |- `iconKey` ALLOWLIST ONLY (do NOT invent unknown keys):
            |  `"bank"`, `"card"`, `"cash"`, `"rent"`, `"savings"`, `"groceries"`, `"dates"`, `"coffee"`, `"cigarettes"`, `"transport"`, `"bills"`, `"pets"`, `"household"`, `"personal"`, `"food"`, `"shopping"`, `"entertainment"`, `"medical"`
            |- `colorHex` PALETTE (use clean `#RRGGBB` hex strings):
            |  `"#0B6B4F"`, `"#3E52A1"`, `"#B83146"`, `"#A64419"`, `"#7D3E8A"`, `"#006874"`, `"#546524"`, `"#9C6500"`
            |
            |### SELECTED CATEGORIES & FLEXIBLE POTS
            |- Requested lifestyle categories: ${if (requestedCategories.isEmpty()) "Groceries, Bills & Fees, Household, Personal, Transport" else requestedCategories.values.joinToString("; ")}
            |- Categories that MUST have `"isFlexiblePot": true` (`POCKET_2`): ${if (flexiblePotDisplay.isEmpty()) "None unless an irregular lumpy category like Pets or Gifts is included" else flexiblePotDisplay.joinToString(", ")}
            |- Extra lifestyle notes: ${profile.extraLifestyleNotes.trim().ifBlank { "None" }}
            |
            |### BUDGET MATH & PLANNED BILLS RULES (STRICT)
            |- Research realistic current local prices in $city, $countryName in $currency for groceries, utilities, transit, and bills.
            |- Every category MUST have a realistic positive `monthlyBudget > 0` (no 0-budget clutter categories!).
            |- **EXACT SUM**: The sum of ALL category `monthlyBudget` values (`POCKET_1 + POCKET_2 + POCKET_3`) MUST equal **$incomeFmt $currency** to the exact unit.
            |- Every `plannedBills` item MUST reference an exact `accountName` from `accounts` and an exact `categoryName` from `categories` (or `null` for Salary `INCOME`).
            |- Include `plannedBills` for: Monthly Salary (`INCOME` on day $startDay to `"$bankName"`), Rent & Savings (`TRANSFER` on day $startDay to their Space account if > 0), plus realistic local utility/subscription bills (`EXPENSE` from `"$bankName"` under `"Bills & Fees"`).
            |- **NEVER** add a fixed `plannedBill` for any category with `"isFlexiblePot": true` or for variable `POCKET_3` weekly spend like Groceries or Coffee.
            |
            |$kitchenInstructions
            |
            |### OUTPUT FORMAT (STRICT `grove-plan-v1` JSON ONLY)
            |Return **ONLY** valid JSON matching this structure (no markdown fences, no commentary before or after):
            |{
            |  "schemaVersion": 1,
            |  "profile": {
            |    "countryCode": "$countryCodeClean",
            |    "city": "${escapeJson(city)}",
            |    "currency": "$currency",
            |    "currencySymbol": "${escapeJson(symbol)}",
            |    "monthlyIncome": $incomeFmt,
            |    "monthStartDay": $startDay,
            |    "weeklyTransferDays": "$transferDays",
            |    "rentAmount": $rentFmt,
            |    "savingsGoal": $savingsFmt,
            |    "weeklyCardName": "${escapeJson(weeklyCardName)}",
            |    "vaultsLabel": "${escapeJson(vaultsLabel)}",
            |    "dailyCalorieTarget": ${profile.dailyCalorieTarget.coerceAtLeast(0)},
            |    "dailyProteinTarget": ${profile.dailyProteinTarget.coerceAtLeast(0)},
            |    "appliances": [$appliancesJson],
            |    "dietNotes": "${escapeJson(dietNotesCombined)}"
            |  },
            |  "accounts": [
            |    { "name": "${escapeJson(bankName)}", "iconKey": "bank", "colorHex": "#0B6B4F", "isSpace": false, "initialBalance": 0, "targetAmount": 0 },
            |    { "name": "${escapeJson(weeklyCardName)}", "iconKey": "card", "colorHex": "#3E52A1", "isSpace": false, "initialBalance": 0, "targetAmount": 0 },$optionalCashAccountLine$optionalRentAccountLine$optionalSavingsAccountLine
            |  ],
            |  "categories": [$optionalRentCategoryLine$optionalSavingsCategoryLine
            |    { "name": "Groceries", "iconKey": "groceries", "colorHex": "#0B6B4F", "monthlyBudget": $sampleGroceries, "pocketGroup": "POCKET_3", "isFlexiblePot": false },
            |    { "name": "Transport", "iconKey": "transport", "colorHex": "#3E52A1", "monthlyBudget": $sampleTransport, "pocketGroup": "POCKET_3", "isFlexiblePot": false },
            |    { "name": "Coffee & Snacks", "iconKey": "coffee", "colorHex": "#A64419", "monthlyBudget": $sampleCoffee, "pocketGroup": "POCKET_3", "isFlexiblePot": false },
            |    { "name": "Bills & Fees", "iconKey": "bills", "colorHex": "#7D3E8A", "monthlyBudget": $sampleBills, "pocketGroup": "POCKET_2", "isFlexiblePot": false },
            |    { "name": "Household", "iconKey": "household", "colorHex": "#546524", "monthlyBudget": $sampleHousehold, "pocketGroup": "POCKET_2", "isFlexiblePot": false },
            |    { "name": "Pets", "iconKey": "pets", "colorHex": "#006874", "monthlyBudget": $sampleFlex, "pocketGroup": "POCKET_2", "isFlexiblePot": true }
            |  ],
            |  "plannedBills": [
            |    { "title": "Monthly Salary", "amount": $incomeFmt, "dayOfMonth": $startDay, "type": "INCOME", "accountName": "${escapeJson(bankName)}", "categoryName": null },$optionalRentBillLine$optionalSavingsBillLine
            |    { "title": "Internet & Mobile", "amount": 0, "dayOfMonth": 4, "type": "EXPENSE", "accountName": "${escapeJson(bankName)}", "categoryName": "Bills & Fees" }
            |  ],
            |$kitchenTemplateJson
            |}
            |
            |### 10-POINT PRE-OUTPUT SELF-AUDIT CHECKLIST (VERIFY MENTALLY BEFORE EMITTING JSON)
            |1. Valid JSON only: double quotes, zero trailing commas, zero comments, zero markdown outside JSON.
            |2. `POCKET_1` contains ONLY Rent and/or Savings (max 2 categories), and their budgets equal `rentAmount` and `savingsGoal`.
            |3. `POCKET_3` has 3–6 everyday categories (`isFlexiblePot: false`) that divide cleanly by 4 for weekly rollover.
            |4. Every flexible pot category has `"pocketGroup": "POCKET_2"`, `"isFlexiblePot": true`, and NO fixed bill in `plannedBills`.
            |5. Every category has `monthlyBudget > 0` and ALL category `monthlyBudget` values sum to EXACTLY $incomeFmt $currency.
            |6. Every `iconKey` is from the strict 18-key allowlist and every `colorHex` is a clean `#RRGGBB` string.
            |7. Every `plannedBills` entry references an exact `accountName` from `accounts` and exact `categoryName` from `categories` (or `null` for `INCOME`).
            |8. ${if (profile.includeKitchen) "Total monthly grocery spend (`4 × weekNumber:0 + weekNumber:1..4`) is <= `Groceries` `monthlyBudget`." else "`groceries`, `recipes`, and `weekPlans` are empty arrays `[]`."}
            |9. ${if (profile.includeKitchen) "Every recipe uses ONLY allowed appliances, includes realistic integer `caloriesKcal` & `proteinGrams`, and daily meal totals hit any calorie/protein target." else "All profile fields match user location, currency, and payday."}
            |10. ${if (profile.includeKitchen) "Every scheduled `*RecipeId` exists in `recipes`, and 100% of non-pantry ingredients in Week `w` exist in `weekNumber: 0`, `w`, or `\"(2 wks)\"` carryover from `w - 1`." else "Zero placeholder 0-amount bills or duplicate category names remain."}
        """.trimMargin()
    }

    fun buildFixPrompt(rawResponse: String, issues: List<String>): String {
        val trimmedRaw = rawResponse.trim()
        val maxSnippetChars = 12000
        val snippet = if (trimmedRaw.length > maxSnippetChars) {
            trimmedRaw.take(maxSnippetChars) + "\n... [truncated ${trimmedRaw.length - maxSnippetChars} chars] ..."
        } else {
            trimmedRaw
        }

        val numberedIssues = if (issues.isEmpty()) {
            "1. The JSON did not pass grove-plan-v1 validation."
        } else {
            issues.mapIndexed { idx, issue -> "${idx + 1}. $issue" }.joinToString("\n")
        }

        return """
            |The `grove-plan-v1` JSON you generated has the following validation / ingredient-parity issues:
            |
            |$numberedIssues
            |
            |Please fix ALL listed issues:
            |- Ensure valid JSON syntax (no trailing commas, no comments, double quotes only).
            |- Ensure `schemaVersion` is `1`, `profile.monthlyIncome > 0`, and `categories` is non-empty with finite non-negative budgets.
            |- Ensure every `*RecipeId` in `weekPlans` matches an exact `id` in `recipes`.
            |- Ensure every ingredient in a recipe scheduled for Week `w` exists in `groceries` with `weekNumber: 0`, `weekNumber: w`, multi-week carryover from `w - 1`, or `"isPantryStaple": true`.
            |- Return **ONLY** the corrected valid `grove-plan-v1` JSON object — no explanation or markdown outside the JSON.
            |
            |Previous JSON to repair:
            |$snippet
        """.trimMargin()
    }

    private fun formatNum(value: Double): String {
        val rounded = value.roundToLong()
        return if (abs(value - rounded.toDouble()) < 0.01) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }

    private fun escapeJson(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", " ")
        .replace("\r", " ")
}
