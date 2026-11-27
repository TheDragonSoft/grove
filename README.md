# Grove

Personal EGP budgeting, Telda Spaces, and Air-Fryer/Microwave/Rice-Cooker kitchen Android app built with Jetpack Compose, Material 3 Expressive, and Room.

## Key Capabilities

- **Day-27 Billing Cycle (`27, 4, 12, 20`):** Tracks safe-to-spend runway, Bank/Telda/Cash wallets, and Rent & Savings Telda Spaces without double-counting salary or planned transfers.
- **Weekly Budget Split + Smart Rollover:** Weekly Telda categories carry unspent budget forward and trim next week on overspend; Pets acts as a flexible pay-as-you-go monthly pot; Planned Bills fold cleanly at the bottom.
- **Linked Kitchen (Shopping ↔ Recipes ↔ Week Plan):** Per-week bought grocery drawers with 1-tap restore, 4 week-specific 7-day Breakfast/Lunch/Dinner menus, 20 recipes, and live ingredient stock matching (`KitchenPantry`).

## Quickstart

```bash
agent-kit doctor                                  # Verify Forgejo remote, CI, hooks, docs, version sinks
agent-kit preflight                               # Check worktrees, version sync & required gates
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

## Documentation

- Engineering rules: [`AGENTS.md`](./AGENTS.md)
- Documentation map: [`docs/README.md`](./docs/README.md)
- Live status & commands: [`docs/STATUS.md`](./docs/STATUS.md)
- Architecture & ADRs: [`docs/architecture.md`](./docs/architecture.md) · [`docs/adr/`](./docs/adr/README.md)
