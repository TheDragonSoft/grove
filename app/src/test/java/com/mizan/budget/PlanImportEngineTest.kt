package com.mizan.budget

import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.onboarding.AiPromptBuilder
import com.mizan.budget.data.onboarding.CountryProfiles
import com.mizan.budget.data.onboarding.OnboardingProfile
import com.mizan.budget.data.onboarding.PlanImportEngine
import com.mizan.budget.data.onboarding.SmartDefaultPlanBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanImportEngineTest {

    @Test
    fun allCountryProfilesHaveValidCurrencyAndWalletDefaults() {
        val profiles = CountryProfiles.all
        assertTrue("Expected at least 13 country profiles (12 countries + CUSTOM)", profiles.size >= 13)
        assertTrue(profiles.any { it.code == "CUSTOM" })

        profiles.forEach { profile ->
            assertTrue("code must be non-blank", profile.code.isNotBlank())
            assertTrue("name must be non-blank for ${profile.code}", profile.name.isNotBlank())
            assertTrue("flagEmoji must be non-blank for ${profile.code}", profile.flagEmoji.isNotBlank())
            assertTrue("currencyCode must be non-blank for ${profile.code}", profile.currencyCode.isNotBlank())
            assertTrue("currencySymbol must be non-blank for ${profile.code}", profile.currencySymbol.isNotBlank())
            assertTrue("defaultBankName must be non-blank for ${profile.code}", profile.defaultBankName.isNotBlank())
            assertTrue("defaultWeeklyCardName must be non-blank for ${profile.code}", profile.defaultWeeklyCardName.isNotBlank())
            assertTrue("defaultVaultsLabel must be non-blank for ${profile.code}", profile.defaultVaultsLabel.isNotBlank())
            assertTrue("sampleStores must be non-empty for ${profile.code}", profile.sampleStores.isNotEmpty())
            assertTrue("defaultIncomeSample must be > 0 for ${profile.code}", profile.defaultIncomeSample > 0.0)
        }

        val gb = CountryProfiles.byCode("GB")
        assertEquals("GBP", gb.currencyCode)
        assertEquals("£", gb.currencySymbol)
        assertTrue(gb.symbolIsPrefix)
        assertTrue(CountryProfiles.isPrefixSymbol("GBP", "£"))
        assertEquals("Monzo", gb.defaultWeeklyCardName)

        val eg = CountryProfiles.byCode("EG")
        assertEquals("EGP", eg.currencyCode)
        assertEquals("EGP", eg.currencySymbol)
        assertFalse(eg.symbolIsPrefix)
        assertFalse(CountryProfiles.isPrefixSymbol("EGP", "EGP"))
        assertEquals("Telda", eg.defaultWeeklyCardName)

        assertEquals("CUSTOM", CountryProfiles.byCode("UNKNOWN_ZZ").code)
    }

    @Test
    fun aiPromptBuilderIncludesUserCountryIncomeMacrosAndSchema() {
        val profile = OnboardingProfile(
            countryCode = "GB",
            countryName = "United Kingdom",
            city = "Manchester",
            currencyCode = "GBP",
            currencySymbol = "£",
            monthlyIncome = 2600.0,
            monthStartDay = 1,
            rentAmount = 950.0,
            savingsGoal = 300.0,
            bankName = "Main Bank",
            weeklyCardName = "Monzo",
            includeCash = false,
            vaultsLabel = "Monzo Pots",
            hasPets = true,
            appliances = setOf("Air Fryer"),
            dailyCalorieTarget = 2100,
            dailyProteinTarget = 150
        )

        val prompt = AiPromptBuilder.buildGenerationPrompt(profile)
        assertTrue(prompt.contains("Manchester"))
        assertTrue(prompt.contains("GBP"))
        assertTrue(prompt.contains("2600"))
        assertTrue(prompt.contains("Monzo Pots"))
        assertTrue(prompt.contains("Air Fryer"))
        assertTrue(prompt.contains("2100 kcal"))
        assertTrue(prompt.contains("150g protein"))
        assertTrue(prompt.contains("isFlexiblePot"))
        assertTrue(prompt.contains("grove-plan-v1"))

        val errors = listOf(
            "profile.monthlyIncome must be a finite number greater than 0.",
            "Week 1 Monday (Breakfast): recipeId 'missing_id' not found in recipes."
        )
        val fixPrompt = AiPromptBuilder.buildFixPrompt("{broken}", errors)
        assertTrue(fixPrompt.contains(errors[0]))
        assertTrue(fixPrompt.contains(errors[1]))
        assertTrue(fixPrompt.contains("{broken}"))
    }

    @Test
    fun sanitizeAndParseHandlesMarkdownFencesChatterSmartQuotesAndTrailingCommas() {
        val innerJson = """
            {
              “schemaVersion”: 1,
              “profile”: {
                “countryCode”: “GB”,
                “city”: “Manchester”,
                “currency”: “GBP”,
                “currencySymbol”: “£”,
                “monthlyIncome”: 2600,
                “monthStartDay”: 1,
                “weeklyTransferDays”: “1, 8, 16, 24”,
                “rentAmount”: 950,
                “savingsGoal”: 300,
                “weeklyCardName”: “Monzo”,
                “vaultsLabel”: “Monzo Pots”,
                “dailyCalorieTarget”: 2100,
                “dailyProteinTarget”: 150,
                “appliances”: [“Air Fryer”,],
                “dietNotes”: “High-Protein”
              },
              “accounts”: [
                { “name”: “Main Bank”, “iconKey”: “bank”, “colorHex”: 4278938447, “isSpace”: false, “initialBalance”: 0, “targetAmount”: 0 },
                { “name”: “Monzo”, “iconKey”: “card”, “colorHex”: 4282274465, “isSpace”: false, “initialBalance”: 0, “targetAmount”: 0 },
                { “name”: “Rent Pot”, “iconKey”: “rent”, “colorHex”: 4282274465, “isSpace”: true, “initialBalance”: 0, “targetAmount”: 950 },
                { “name”: “Savings Pot”, “iconKey”: “savings”, “colorHex”: 4286398090, “isSpace”: true, “initialBalance”: 0, “targetAmount”: 300 },
              ],
              “categories”: [
                { “name”: “Groceries”, “iconKey”: “groceries”, “colorHex”: 4278938447, “monthlyBudget”: 450, “pocketGroup”: “POCKET_3”, “isFlexiblePot”: false },
                { “name”: “Bills & Fees”, “iconKey”: “bills”, “colorHex”: 4286398090, “monthlyBudget”: 900, “pocketGroup”: “POCKET_2”, “isFlexiblePot”: false },
                { “name”: “Rent”, “iconKey”: “rent”, “colorHex”: 4282274465, “monthlyBudget”: 950, “pocketGroup”: “POCKET_1”, “isFlexiblePot”: false },
                { “name”: “Savings”, “iconKey”: “savings”, “colorHex”: 4286398090, “monthlyBudget”: 300, “pocketGroup”: “POCKET_1”, “isFlexiblePot”: false },
              ],
              “plannedBills”: [
                { “title”: “Monthly Salary”, “amount”: 2600, “dayOfMonth”: 1, “type”: “INCOME”, “accountName”: “Main Bank”, “categoryName”: null }
              ],
              “groceries”: [
                { “name”: “Chicken Breast”, “store”: “Aldi”, “weekNumber”: 0, “quantityLabel”: “1 kg”, “unitPrice”: 6.5 }
              ],
              “recipes”: [
                {
                  “id”: “crispy_chicken_airfryer”,
                  “title”: “Crispy Air-Fryer Chicken”,
                  “category”: “Main”,
                  “appliances”: [“Air Fryer”],
                  “prepMinutes”: 5,
                  “cookMinutes”: 15,
                  “tempLabel”: “190°C”,
                  “caloriesKcal”: 480,
                  “proteinGrams”: 44,
                  “estCost”: 3.2,
                  “servings”: 1,
                  “ingredients”: [
                    { “name”: “Chicken Breast”, “qty”: “250g”, “estPrice”: 3.2, “store”: “Aldi”, “isPantryStaple”: false }
                  ],
                  “steps”: [“Season and air-fry for 15 minutes.”],
                  “proTip”: “Pat chicken dry before seasoning.”
                }
              ],
              “weekPlans”: [
                {
                  “weekNumber”: 1,
                  “prepTitle”: “Week 1 Prep”,
                  “prepSubtitle”: “Quick prep”,
                  “prepItems”: [“Season chicken portions”],
                  “grocerySplit”: [{ “slot”: “Main Meals”, “summary”: “Chicken Breast all week” }],
                  “days”: [
                    {
                      “day”: “Monday”,
                      “breakfast”: “”,
                      “breakfastRecipeId”: “”,
                      “lunch”: “Crispy Air-Fryer Chicken”,
                      “lunchRecipeId”: “crispy_chicken_airfryer”,
                      “dinner”: “”,
                      “dinnerRecipeId”: “”,
                      “appliances”: “Air Fryer”,
                      “tip”: “Serve hot”
                    }
                  ]
                }
              ],
            }
        """.trimIndent()

        val wrapped = "Sure! Here is your plan:\n```json\n$innerJson\n```\nHope this helps!"
        val result = PlanImportEngine.parseAndValidate(wrapped)

        assertTrue("Expected zero errors but got: ${result.report.errors}", result.report.errors.isEmpty())
        assertNotNull(result.plan)
        val plan = result.plan!!
        assertEquals("GBP", plan.profile.currency)
        assertEquals("£", plan.profile.currencySymbol)
        assertEquals("Monzo", plan.profile.weeklyCardName)
        assertEquals(2600.0, result.report.totalMonthlyCaps, 0.01)

        val exported = PlanImportEngine.exportToJson(plan)
        val roundTripped = PlanImportEngine.parseAndValidate(exported)
        assertTrue("Expected zero errors on round-trip but got: ${roundTripped.report.errors}", roundTripped.report.errors.isEmpty())
        assertEquals(plan, roundTripped.plan)
    }

    @Test
    fun parseRejectsBrokenJsonAndGeneratesActionableErrors() {
        val truncated = PlanImportEngine.parseAndValidate("""{"schemaVersion": 1, "profile": {"countryCode": "GB"""")
        assertNull(truncated.plan)
        assertTrue(truncated.report.errors.isNotEmpty())

        val invalidNumbers = """
            {
              "schemaVersion": 1,
              "profile": {
                "countryCode": "GB",
                "currency": "GBP",
                "monthlyIncome": -100,
                "monthStartDay": 1
              },
              "categories": [
                { "name": "Groceries", "monthlyBudget": "NaN", "pocketGroup": "POCKET_3" }
              ]
            }
        """.trimIndent()
        val badBudgetResult = PlanImportEngine.parseAndValidate(invalidNumbers)
        assertNull(badBudgetResult.plan)
        assertTrue(badBudgetResult.report.errors.any { it.contains("monthlyIncome") })
        assertTrue(badBudgetResult.report.errors.any { it.contains("monthlyBudget") })

        val missingRecipeJson = """
            {
              "schemaVersion": 1,
              "profile": {
                "countryCode": "GB",
                "currency": "GBP",
                "monthlyIncome": 2600,
                "monthStartDay": 1
              },
              "categories": [
                { "name": "Groceries", "monthlyBudget": 2600, "pocketGroup": "POCKET_3" }
              ],
              "recipes": [],
              "weekPlans": [
                {
                  "weekNumber": 1,
                  "days": [
                    {
                      "day": "Monday",
                      "breakfast": "Ghost Meal",
                      "breakfastRecipeId": "missing_recipe_xyz",
                      "lunch": "",
                      "lunchRecipeId": "",
                      "dinner": "",
                      "dinnerRecipeId": ""
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val missingRecipeResult = PlanImportEngine.parseAndValidate(missingRecipeJson)
        assertNull(missingRecipeResult.plan)
        assertTrue(
            missingRecipeResult.report.errors.any {
                it.contains("missing_recipe_xyz") && it.contains("not found", ignoreCase = true)
            }
        )
    }

    @Test
    fun parseDetectsGroceryToMealMismatchWarning() {
        val mismatchJson = """
            {
              "schemaVersion": 1,
              "profile": {
                "countryCode": "GB",
                "city": "London",
                "currency": "GBP",
                "currencySymbol": "£",
                "monthlyIncome": 2600,
                "monthStartDay": 1
              },
              "categories": [
                { "name": "Groceries", "monthlyBudget": 400, "pocketGroup": "POCKET_3" },
                { "name": "Bills & Fees", "monthlyBudget": 2200, "pocketGroup": "POCKET_2" }
              ],
              "groceries": [
                { "name": "Milk", "store": "Aldi", "weekNumber": 0, "quantityLabel": "1L", "unitPrice": 1.2 },
                { "name": "Rolled Oats", "store": "Aldi", "weekNumber": 4, "quantityLabel": "500g", "unitPrice": 1.5 }
              ],
              "recipes": [
                {
                  "id": "oats_bowl",
                  "title": "Creamy Rolled Oats",
                  "category": "Breakfast",
                  "appliances": ["Microwave"],
                  "prepMinutes": 1,
                  "cookMinutes": 3,
                  "tempLabel": "High",
                  "caloriesKcal": 340,
                  "proteinGrams": 14,
                  "estCost": 0.6,
                  "servings": 1,
                  "ingredients": [
                    { "name": "Rolled Oats", "qty": "50g", "estPrice": 0.3, "store": "Aldi", "isPantryStaple": false },
                    { "name": "Milk", "qty": "200ml", "estPrice": 0.3, "store": "Aldi", "isPantryStaple": false }
                  ],
                  "steps": ["Microwave oats with milk."],
                  "proTip": "Stir halfway."
                }
              ],
              "weekPlans": [
                {
                  "weekNumber": 1,
                  "days": [
                    {
                      "day": "Monday",
                      "breakfast": "Creamy Rolled Oats",
                      "breakfastRecipeId": "oats_bowl",
                      "lunch": "",
                      "lunchRecipeId": "",
                      "dinner": "",
                      "dinnerRecipeId": ""
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = PlanImportEngine.parseAndValidate(mismatchJson)
        assertTrue(result.report.errors.isEmpty())
        assertNotNull(result.plan)
        assertEquals(0, result.report.matchedMeals)
        assertEquals(1, result.report.totalMeals)
        assertTrue(
            "Expected Week 1 Oats mismatch warning, got: ${result.report.warnings}",
            result.report.warnings.any { it.contains("Week 1") && it.contains("Oats", ignoreCase = true) }
        )
    }

    @Test
    fun smartDefaultPlanBuilderProducesBalancedUniversalPlan() {
        val profile = OnboardingProfile(
            countryCode = "GB",
            countryName = "United Kingdom",
            city = "London",
            currencyCode = "GBP",
            currencySymbol = "£",
            monthlyIncome = 2600.0,
            monthStartDay = 1,
            rentAmount = 950.0,
            savingsGoal = 300.0,
            bankName = "Main Bank",
            weeklyCardName = "Monzo",
            includeCash = false,
            vaultsLabel = "Monzo Pots",
            hasPartner = true,
            hasPets = true,
            includeKitchen = true,
            appliances = setOf("Air Fryer", "Microwave", "Rice Cooker")
        )

        val plan = SmartDefaultPlanBuilder.buildFromProfile(profile)
        assertEquals(2600.0, plan.categories.sumOf { it.monthlyBudget }, 0.01)

        val petsCat = plan.categories.firstOrNull { it.name == "Pets" }
        assertNotNull(petsCat)
        assertTrue(petsCat!!.isFlexiblePot)
        assertEquals(PocketGroup.POCKET_2, petsCat.pocketGroup)

        assertTrue(plan.categories.any { it.name == "Dates" && it.pocketGroup == PocketGroup.POCKET_3 })
        assertTrue(plan.accounts.any { it.name == "Monzo" && !it.isSpace })
        assertTrue(plan.groceries.isNotEmpty())
        assertTrue(plan.recipes.isNotEmpty())
        assertEquals(4, plan.weekPlans.size)

        val exported = PlanImportEngine.exportToJson(plan)
        val validated = PlanImportEngine.parseAndValidate(exported)
        assertTrue("Round-trip errors: ${validated.report.errors}", validated.report.errors.isEmpty())
        assertTrue("Round-trip warnings: ${validated.report.warnings}", validated.report.warnings.isEmpty())
        assertNotNull(validated.plan)
        assertEquals(validated.report.totalMeals, validated.report.matchedMeals)
        assertTrue(validated.report.totalMeals > 0)
    }

    @Test
    fun smartDefaultPlanBuilderBudgetOnlySkipsKitchen() {
        val profile = OnboardingProfile(
            countryCode = "US",
            countryName = "United States",
            city = "Austin",
            currencyCode = "USD",
            currencySymbol = "$",
            monthlyIncome = 4200.0,
            monthStartDay = 1,
            rentAmount = 1500.0,
            savingsGoal = 500.0,
            bankName = "Checking",
            weeklyCardName = "Spending Card",
            vaultsLabel = "Savings Buckets",
            includeKitchen = false
        )

        val plan = SmartDefaultPlanBuilder.buildFromProfile(profile)
        assertTrue(plan.groceries.isEmpty())
        assertTrue(plan.recipes.isEmpty())
        assertTrue(plan.weekPlans.isEmpty())
        assertTrue(plan.accounts.isNotEmpty())
        assertTrue(plan.categories.isNotEmpty())
        assertTrue(plan.plannedBills.isNotEmpty())
        assertEquals(4200.0, plan.categories.sumOf { it.monthlyBudget }, 0.01)

        val validated = PlanImportEngine.parseAndValidate(PlanImportEngine.exportToJson(plan))
        assertTrue(validated.report.errors.isEmpty())
        assertNotNull(validated.plan)
    }

    @Test
    fun weeklyTransferDaysComputeCleanlyForAnyStartDay() {
        assertEquals("27, 4, 12, 20", PlanImportEngine.computeWeeklyTransferDays(27))
        assertEquals("1, 8, 16, 24", PlanImportEngine.computeWeeklyTransferDays(1))
        assertEquals("15, 22, 30, 8", PlanImportEngine.computeWeeklyTransferDays(15))
        assertEquals("1, 8, 16, 24", PlanImportEngine.computeWeeklyTransferDays(0))
        assertEquals("28, 5, 13, 21", PlanImportEngine.computeWeeklyTransferDays(31))
    }
}
