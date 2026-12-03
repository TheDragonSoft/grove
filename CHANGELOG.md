# Changelog

All notable changes to grove are documented here.

## [2.5.0] — 2026-12-02

### Summaries

- **[android]** Redesign Home, Budget, Kitchen, Activity & Insights, and the 5-step Universal Auto-Folding AI Setup Wizard with stricter AI prompt and zero truncation.

### Features

- `d1afebf` feat(ui): merge v2.5 UI polish and universal auto-folding wizard
- `ffcb0bd` feat(ui): redesign Home, Budget, Kitchen, Insights and universal auto-folding Setup Wizard

## [2.4.0] — 2026-11-27

### Summaries

- **[android, docs]** Add universal 5-step AI onboarding wizard, 12+ country presets, grove-plan-v1 JSON import/export, Room v4 dynamic Kitchen, multi-currency, flexible pot toggle, and always-on calories and protein

### Features

- `ab97f6a` feat(onboarding): merge universal AI setup wizard and dynamic DB kitchen
- `4937863` feat(onboarding): add universal AI setup wizard, multi-currency and dynamic DB kitchen

## [2.3.2] - 2026-11-27

### Added
- Homelab DevKit bootstrap (`agent-kit.json`, 4-tier docs, ADR-0001, Forgejo `devbox-host` CI workflow, and local git hooks).
- Canonical `KitchenPantry` ingredient matching linking Shopping, 20 Recipes, and 4 week-specific 21-meal plans (`21/21` matched per week with live ingredient stock badges).
- Flexible pay-as-you-go Pets monthly pot card (`100` / `200` / `+ Other`), Category Budgets first layout, folded Planned Bills, and collapsible `Rent & Savings funded` strip.
- Day-27 billing cycle (`27, 4, 12, 20`), Smart Rollover weekly splits, per-week bought grocery drawers with 1-tap restore, and Material 3 Expressive redesign with Grove clover adaptive icon.
