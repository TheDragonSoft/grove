# Grove Release & CI Runbook

## 1. Forgejo-First Workflow ([ADR-0001](./adr/0001-forgejo-first-git-and-ci.md))

- Push branches, PRs, and annotated release tags (`vX.Y.Z`) to **`origin` (Forgejo)**. Forgejo mirrors to GitHub automatically (`TheDragonSoft/grove`).
- **Forgejo Actions (`.forgejo/workflows/devbox-ci.yml`):** Runs `agent-kit gate --ci`, `./gradlew testDebugUnitTest assembleDebug --no-daemon`, and uploads `grove-debug-apk` (`14`-day retention) on `devbox-host`.
- **GitHub Actions (`.github/workflows/`):** SemVer rollups (`version-bump.yml`) and optional multi-OS release builds.

## 2. Versioning & SemVer Rollup

1. Source of truth is `version.json` (`app/build.gradle.kts` is stamped automatically via `agent-kit version` using `versionCode = major*10000 + minor*100 + patch`).
2. Feature branches never edit `version.json` or `CHANGELOG.md` — run `agent-kit note --bump <none|patch|minor|major> ...`.
3. On merge to `main`, run `agent-kit rollup --apply --tag` to bump SemVer, stamp Gradle sinks, update `CHANGELOG.md` and `docs/STATUS.md`, archive fragments into `docs/worklog/YYYY-MM.md`, and tag `vX.Y.Z`.
