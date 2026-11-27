# Grove Architecture

_Current system architecture. Architectural overrides and trade-offs live in [`docs/adr/`](./adr/README.md)._

## 1. Stack & Boundaries

- **Platform:** Native Android (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`), Kotlin `2.2.20`, Jetpack Compose + Material 3 Expressive (`material3:1.5.0-alpha16`, `graphics-shapes:1.1.0`).
- **Persistence:** Offline-first Room SQLite (`MizanDatabase`, schema v3 with non-destructive migrations `MIGRATION_1_2` and `MIGRATION_2_3`). Package/applicationId remains `com.mizan.budget` for seamless on-device upgrades.
- **Pure Domain Layer (`app/src/main/java/com/mizan/budget/data/`):**
  - `BudgetCycle.kt` — Custom cycle math anchored on `monthStartDay` (default `27`, 4 weeks: `27, 4, 12, 20`).
  - `BudgetRules.kt` — Account balances, safe-to-spend runway, and Smart Rollover weekly category caps.
  - `csv/CsvEngine.kt` — Deterministic CSV import/export with NaN/Infinity guards.
  - `local/RecipeCatalog.kt` — Canonical `IngredientKey` + `KitchenPantry` matcher linking `GroceryItemEntity` stock to all 20 recipes and 4 week-specific menus.
- **State & UI Shell (`app/src/main/java/com/mizan/budget/ui/`):**
  - `MizanViewModel.kt` combines Room Flows into a single immutable `MizanUiState`.
  - Screens (`HomeScreen`, `BudgetsScreen`, `GroceriesScreen`, `TransactionsScreen`) + sheets (`SpaceSheets`, `TransactionSheet`) use Google Photos–style floating pill navigation with detached contextual FAB.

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
