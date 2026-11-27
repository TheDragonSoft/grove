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
    val foodNotes: String = ""
)

object AiPromptBuilder {

    fun buildGenerationPrompt(profile: OnboardingProfile): String {
        val preset = CountryProfiles.byCode(profile.countryCode)
        val countryName = profile.countryName.ifBlank { preset.name }
        val city = profile.city.ifBlank { preset.defaultCity.ifBlank { countryName } }
        val currency = profile.currencyCode.ifBlank { preset.currencyCode }.uppercase()
        val symbol = profile.currencySymbol.ifBlank { preset.currencySymbol }
        val startDay = profile.monthStartDay.coerceIn(1, 28)
        val transferDays = PlanImportEngine.computeWeeklyTransferDays(startDay)
        val bankName = profile.bankName.ifBlank { preset.defaultBankName }
        val weeklyCardName = profile.weeklyCardName.ifBlank { preset.defaultWeeklyCardName }
        val vaultsLabel = profile.vaultsLabel.ifBlank { preset.defaultVaultsLabel }
        val singularVault = PlanImportEngine.singularVaultWord(vaultsLabel)
        val storesText = profile.preferredStores.trim()
            .ifBlank { preset.sampleStores.joinToString(", ") }
        val appliancesList = if (profile.appliances.isEmpty()) {
            listOf("Stove/Hob")
        } else {
            profile.appliances.toList()
        }

        val lifestyleFlags = buildList {
            if (profile.hasPartner) add("Partner / Dates")
            if (profile.hasPets) {
                val note = profile.petsNote.trim()
                add(if (note.isNotEmpty()) "Pets ($note) [mark isFlexiblePot: true]" else "Pets [mark isFlexiblePot: true]")
            }
            if (profile.smokes) add("Smoking / Vaping")
            if (profile.hasCommute) add("Commute / Transport")
            if (profile.hasGym) add("Gym & Fitness")
            if (profile.hasSubscriptions) add("Subscriptions (digital/streaming/phone)")
            if (profile.hasFamilySupport) add("Family Support")
            if (profile.hasDebt) add("Debt / Loan Repayments")
            profile.customCategories.map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                add("Custom category: $it")
            }
        }

        val nutritionLine = buildString {
            if (profile.dailyCalorieTarget > 0) {
                append("${profile.dailyCalorieTarget} kcal/day")
            } else {
                append("No strict calorie target (still include accurate caloriesKcal on every recipe)")
            }
            if (profile.dailyProteinTarget > 0) {
                append(" | ${profile.dailyProteinTarget}g protein/day")
            } else {
                append(" | Balanced high-protein focus (include proteinGrams on every recipe)")
            }
        }

        val appliancesJson = appliancesList.joinToString(", ") { "\"${escapeJson(it)}\"" }
        val dietNotesCombined = listOfNotNull(
            profile.dietTags.takeIf { it.isNotEmpty() }?.joinToString(", "),
            profile.foodNotes.trim().takeIf { it.isNotEmpty() }
        ).joinToString(" · ")

        val kitchenInstructions = if (profile.includeKitchen) {
            """
            |### KITCHEN & MEAL PLAN RULES (STRICT)
            |- Preferred Stores: $storesText
            |- Allowed Appliances ONLY: ${appliancesList.joinToString(", ")}. Do NOT include any recipe requiring appliances outside this list!
            |- Meals per day: ${profile.mealsPerDay.coerceIn(1, 4)} (populate `breakfast`, `lunch`, `dinner` on each day; if 2 meals/day, leave the skipped slot `""` and its `*RecipeId` `""`, or include a light 3rd snack recipe).
            |- Daily Nutrition Target: $nutritionLine
            |- Diet / Allergies / Food Notes: ${dietNotesCombined.ifBlank { "None specified" }}
            |- EVERY recipe MUST include realistic integer `caloriesKcal` and `proteinGrams`, `estCost` in $currency, `ingredients`, `steps`, and `proTip`.
            |- **100% INGREDIENT PARITY RULE (CRITICAL)**:
              - `groceries` uses `weekNumber: 0` (Every Week Core), and `weekNumber: 1..4` (week-specific rotation items).
              - Every recipe scheduled in `weekPlans` for Week `w` (`1..4`) MUST ONLY use ingredients from:
                1) `weekNumber: 0` (Every Week Core), OR
                2) `weekNumber: w` (that exact week), OR
                3) Multi-week non-perishable bulk items bought in `weekNumber: w - 1` (e.g. a 2-week egg carton, 1kg rice, tomato paste jar), OR
                4) Basic cupboard pantry items marked `"isPantryStaple": true` (cooking oil, salt, spices).
              - NEVER schedule a recipe in Week 1 that needs an ingredient only bought in Week 2 or Week 4!
              - Match each recipe ingredient `name` clearly to its corresponding `groceries` item `name` so automated parity verification passes 100%.
            |- Generate 12–18 practical recipes and 4 complete `weekPlans` (`weekNumber` 1 to 4, 7 days each).
            """.trimMargin()
        } else {
            """
            |### KITCHEN & MEAL PLAN RULES
            |- User selected Budget-Only mode (no meal planning needed right now).
            |- Return empty arrays for `"groceries": []`, `"recipes": []`, and `"weekPlans": []`.
            """.trimMargin()
        }

        return """
            |You are building a complete, realistic personal budget and kitchen plan for **Grove** in strict `grove-plan-v1` JSON format.
            |
            |### USER PROFILE
            |- Location: $city, $countryName (countryCode: "${profile.countryCode.uppercase()}")
            |- Currency: $currency (symbol: "$symbol")
            |- Monthly Net Income: ${formatNum(profile.monthlyIncome)} $currency
            |- Payday / Cycle Start Day: Day $startDay (weekly transfer days: "$transferDays")
            |- Fixed Monthly Rent: ${formatNum(profile.rentAmount)} $currency
            |- Monthly Savings Goal: ${formatNum(profile.savingsGoal)} $currency
            |
            |### WALLETS & VAULTS
            |- Main Bank Account: "$bankName" (isSpace: false, iconKey: "bank")
            |- Weekly Rollover Card: "$weeklyCardName" (isSpace: false, iconKey: "card")
            |- Cash Wallet: ${if (profile.includeCash) "Include \"Cash\" (isSpace: false, iconKey: \"cash\")" else "Do not include Cash wallet"}
            |- Vaults / Spaces Label: "$vaultsLabel" (create "Rent $singularVault" if rent > 0 and "Savings $singularVault" if savings > 0, both with `isSpace: true`)
            |
            |### LIFESTYLE & BUDGET RULES
            |- Selected lifestyle areas: ${if (lifestyleFlags.isEmpty()) "Standard essentials" else lifestyleFlags.joinToString("; ")}
            |- Extra lifestyle notes: ${profile.extraLifestyleNotes.trim().ifBlank { "None" }}
            |- Research realistic current local prices in $city, $countryName in $currency for groceries, utilities, transit, and bills.
            |- Group categories using Grove's 3-pocket system:
              - `"POCKET_1"` (Payday Spaces): Rent, Savings
              - `"POCKET_2"` (Bank Reserve): Bills & Fees, flexible pay-as-you-go pots (e.g. Pets, Hobbies), Household, Personal, Gym, Family Support, Debt
              - `"POCKET_3"` (Weekly Rollover Card — $weeklyCardName): Groceries, Dates, Coffee/Takeout, Transport, Cigarettes
            |- Sum of ALL category `monthlyBudget` values MUST equal ${formatNum(profile.monthlyIncome)} $currency.
            |- Any lumpy or pay-as-you-go category (like Pets, Gifts, Car Maintenance) MUST have `"isFlexiblePot": true` and should NOT have a fixed bill in `plannedBills`.
            |- Include `plannedBills`: Monthly Salary (`INCOME` on day $startDay to "$bankName"), Rent & Savings (`TRANSFER` on day $startDay to their Space if > 0), plus realistic local utility/subscription bills (`EXPENSE` from "$bankName" under `"Bills & Fees"`).
            |
            |$kitchenInstructions
            |
            |### OUTPUT FORMAT (STRICT `grove-plan-v1` JSON ONLY)
            |Return **ONLY** valid JSON matching this exact schema (no markdown commentary before or after):
            |{
            |  "schemaVersion": 1,
            |  "profile": {
            |    "countryCode": "${profile.countryCode.uppercase()}",
            |    "city": "${escapeJson(city)}",
            |    "currency": "$currency",
            |    "currencySymbol": "${escapeJson(symbol)}",
            |    "monthlyIncome": ${formatNum(profile.monthlyIncome)},
            |    "monthStartDay": $startDay,
            |    "weeklyTransferDays": "$transferDays",
            |    "rentAmount": ${formatNum(profile.rentAmount)},
            |    "savingsGoal": ${formatNum(profile.savingsGoal)},
            |    "weeklyCardName": "${escapeJson(weeklyCardName)}",
            |    "vaultsLabel": "${escapeJson(vaultsLabel)}",
            |    "dailyCalorieTarget": ${profile.dailyCalorieTarget.coerceAtLeast(0)},
            |    "dailyProteinTarget": ${profile.dailyProteinTarget.coerceAtLeast(0)},
            |    "appliances": [$appliancesJson],
            |    "dietNotes": "${escapeJson(dietNotesCombined)}"
            |  },
            |  "accounts": [
            |    { "name": "${escapeJson(bankName)}", "iconKey": "bank", "colorHex": 4278938447, "isSpace": false, "initialBalance": 0, "targetAmount": 0 },
            |    { "name": "${escapeJson(weeklyCardName)}", "iconKey": "card", "colorHex": 4282274465, "isSpace": false, "initialBalance": 0, "targetAmount": 0 }
            |  ],
            |  "categories": [
            |    { "name": "Groceries", "iconKey": "groceries", "colorHex": 4278938447, "monthlyBudget": 0, "pocketGroup": "POCKET_3", "isFlexiblePot": false }
            |  ],
            |  "plannedBills": [
            |    { "title": "Monthly Salary", "amount": ${formatNum(profile.monthlyIncome)}, "dayOfMonth": $startDay, "type": "INCOME", "accountName": "${escapeJson(bankName)}", "categoryName": null }
            |  ],
            |  "groceries": [
            |    { "name": "Item Name", "store": "${escapeJson(storesText.split(',').firstOrNull()?.trim().orEmpty().ifBlank { "Supermarket" })}", "weekNumber": 0, "quantityLabel": "1 kg", "unitPrice": 0 }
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
            |        { "name": "Item Name", "qty": "250g", "estPrice": 0, "store": "Supermarket", "isPantryStaple": false }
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
            |}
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
