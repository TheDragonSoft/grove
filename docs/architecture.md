# Grove Architecture

_Current system architecture. Architectural overrides and trade-offs live in [`docs/adr/`](./adr/README.md)._

## 1. Stack & Boundaries

- **Platform:** Native Android (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`), Kotlin `2.2.20`, Jetpack Compose + Material 3 Expressive (`material3:1.5.0-alpha16`, `graphics-shapes:1.1.0`).
- **Persistence:** Offline-first Room SQLite (`MizanDatabase`, schema v4 with non-destructive migrations `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4` adding `recipes`, `meal_plan_days`, `kitchen_week_notes`, `CategoryEntity.isFlexiblePot`, and multi-currency/onboarding config). Package/applicationId remains `com.mizan.budget` for seamless on-device upgrades.
- **Pure Domain Layer (`app/src/main/java/com/mizan/budget/data/`):**
  - `BudgetCycle.kt` — Custom cycle math anchored on `monthStartDay` (default `27`, 4 weeks: `27, 4, 12, 20`).
  - `BudgetRules.kt` — Account balances, safe-to-spend runway, and Smart Rollover weekly category caps.
  - `csv/CsvEngine.kt` — Deterministic CSV import/export with NaN/Infinity guards.
  - `local/RecipeCatalog.kt` — Canonical `IngredientKey` + fuzzy `KitchenPantry` matcher linking `GroceryItemEntity` stock to dynamic recipes (with `caloriesKcal` + `proteinGrams`) and 4-week menus.
  - `onboarding/` — `CountryProfiles` (12+ countries + Custom), `AiPromptBuilder` (`grove-plan-v1` research & 1-tap fix prompts), `PlanImportEngine` (JSON sanitizer, validator, parity checker, exporter), and `SmartDefaultPlanBuilder`.
- **State & UI Shell (`app/src/main/java/com/mizan/budget/ui/`):**
  - `MizanViewModel.kt` combines Room Flows (including DB-backed Kitchen tables) into immutable `MizanUiState`, with `LocalCurrency` (`formatCurrency`) and dynamic wallet/vault labels across every screen.
  - Screens (`OnboardingWizardScreen`, `HomeScreen`, `BudgetsScreen`, `GroceriesScreen`, `TransactionsScreen`) + sheets (`SpaceSheets`, `TransactionSheet`) use Material 3 Expressive with Google Photos–style floating pill navigation.

## 2. Repository Layout

```text
app/src/main/java/com/mizan/budget/   # Android app sources (data, local, csv, ui)
app/src/test/java/com/mizan/budget/   # JUnit 4 + Robolectric native Compose screenshot tests
.forgejo/workflows/                   # Fast Forgejo Actions CI (devbox-host)
.github/workflows/                    # SemVer rollups & multi-OS release workflows
changes/                              # In-flight branch handoff & SemVer fragments
docs/                                 # Evergreen docs, ADRs, auto-archived worklogs
performance/                          # Base-vs-head median performance thresholds
tooling/git-hooks/                    # Local agent-kit commit/push gates
```
