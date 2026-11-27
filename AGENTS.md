# AGENTS.md — Grove Engineering Protocol

_Canonical rulebook for humans and AI agents. Living truth lives in [`docs/`](./docs/README.md); immutable decisions live in [`docs/adr/`](./docs/adr/README.md)._

---

## 1. Project Overview

**Grove** (`applicationId = com.mizan.budget`) — Personal EGP Budgeting, Telda Spaces & Air-Fryer Kitchen Android App (Jetpack Compose, Material 3 Expressive, Room SQLite).

## 2. Read-First Map

1. Run `agent-kit preflight` and check [`docs/STATUS.md`](./docs/STATUS.md) (version, worktrees, verification commands).
2. Read [`docs/README.md`](./docs/README.md) to find the evergreen doc for your task (`architecture.md`, `testing.md`, `release.md`).
3. Check [`docs/adr/`](./docs/adr/README.md) before altering or reverting architectural choices.

## 3. Golden Rules

1. **Honesty doctrine:** Never fabricate data, metrics, paths, or passing test claims. Report empty/failed results honestly.
2. **Zero secrets in git:** Never commit `.env`, API keys, tokens, `.pem`, or `.keystore` files (enforced by `agent-kit gate`).
3. **Preserve on-device upgrades:** Never change `applicationId` (`com.mizan.budget`) or use destructive Room migrations without an ADR; keep `versionCode` monotonic via `agent-kit version`.
4. **Pure domain rules:** Keep budgeting math (`BudgetCycle`, `BudgetRules`), CSV codecs (`CsvEngine`), and grocery↔recipe linking (`KitchenPantry`) pure and unit-tested outside Compose UI.
5. **4-tier docs hygiene:** Never drop dated audits, demos, or essays into `docs/` or `docs/STATUS.md`. Keep evergreen docs under their line budgets, put architectural decisions in `docs/adr/NNNN-slug.md`, and log branch changes via `agent-kit note`.
6. **Conflict-free versioning:** Never edit `version.json` or `CHANGELOG.md` directly on feature branches; `agent-kit rollup` bumps SemVer atomically on `main`.
7. **Scope & safety:** Work on isolated branches (`feat/`, `fix/`, `refactor/`, `test/`, `docs/`, `chore/`, `ci/`). Never touch sibling worktrees or rewrite shared history.

## 4. Git Remotes, CI/CD & Auto-Finish

- **Forgejo-first (`origin` = Forgejo, [ADR-0001](./docs/adr/0001-forgejo-first-git-and-ci.md)):** Always fetch, branch, push, and open PRs against **`origin`** (`git@forgejo:GordyTheKat/grove.git`, auto-mirrored to GitHub `TheDragonSoft/grove`). Never push directly to `github` unless asked.
- **CI split:** Fast Linux Android unit tests & debug APK builds live in `.forgejo/workflows/devbox-ci.yml` (`devbox-host`); release workflows & SemVer rollups stay in `.github/workflows/`.
- **Auto-finish:** Once approved work is complete and all verification gates pass, automatically run `agent-kit note ...`, commit with Conventional Commits, and push to **`origin` (Forgejo)** without waiting to be asked.
