# Grove Testing & Performance Guide

_Layered verification strategy following Homelab DevKit standards._

## 1. Verification Layers

1. **Static & hygiene gates:** `agent-kit version --check`, `agent-kit gate --hook pre-commit` (4-tier docs budgets/allowlist, secrets scan, change fragments).
2. **Pure domain & contract unit tests (`BudgetRulesTest`, `CsvEngineTest`, `PlanImportEngineTest`):**
   - Overdraft prevention, account balance mutations, NaN CSV guards, safe-to-spend runway, multi-currency `formatMoney`, and 34k salary double-count prevention.
   - Day-27 billing cycle week splits (`27, 4, 12, 20`), Smart Rollover math, generalized `isFlexiblePot` classification, and grocery per-week bought/restore tokens.
   - **84-meal Kitchen parity & AI import invariants:** Verifies all 4 weeks × 21 meals match each week's grocery list, fuzzy dynamic ingredient matching, `grove-plan-v1` JSON sanitization/validation/fix-prompt generation, and `SmartDefaultPlanBuilder` round-trip balance.
3. **Robolectric Compose UI & screenshot audit (`GroveUiScreenshotAuditTest`):**
   - Renders `OnboardingWizardScreen`, `HomeScreen` (Egypt EGP & UK GBP/Monzo), `GroceriesScreen` (Shopping, Week Plan & Calories/Protein badges), and `BudgetsScreen` (Category Budgets, Pets flexible pot, collapsed Rent & Savings strip, folded Planned Bills) at `412dp × 915dp` with native Skia graphics.
4. **Performance regression gate:** Interleaved base-vs-head median (`p50`) comparison via `agent-kit perf` using `performance/thresholds.json`.

## 2. Running Tests Locally

```bash
./gradlew testDebugUnitTest assembleDebug --no-daemon
agent-kit doctor
```
