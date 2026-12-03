# STATUS — Grove Operational Snapshot

_Live snapshot & canonical verification commands (`<= 100` lines, enforced by `agent-kit gate`). Log branch work via `agent-kit note`._

## Snapshot

- **Current Version:** `2.5.0` (`versionCode = 20500`, source of truth: `version.json`)
- **Android Stack:** AGP `8.9.3` · Kotlin `2.2.20` · Compose BOM `2026.03.01` · Material 3 `1.5.0-alpha16` · Room `2.8.5` (DB v4) · `compileSdk = 36`
- **Primary Remote:** `origin` = Forgejo (`git@forgejo:GordyTheKat/grove.git`, auto-mirrored to GitHub `TheDragonSoft/grove`)
- **CI:** Fast Android checks & APK artifacts in `.forgejo/workflows/devbox-ci.yml` (`devbox-host`)

## Canonical Verification Commands

```bash
agent-kit doctor                                    # Repo health: Forgejo remote, CI, hooks, docs, version sinks
agent-kit preflight                                 # Worktrees, conflict radar, required gates
agent-kit version --check                           # Verify app/build.gradle.kts matches version.json
agent-kit gate --hook pre-commit                    # Docs budgets/allowlist, secrets, fragments
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

## Quick Links

- [`AGENTS.md`](../AGENTS.md) · [`docs/README.md`](./README.md) · [`docs/architecture.md`](./architecture.md) · [`docs/testing.md`](./testing.md) · [`docs/release.md`](./release.md) · [`docs/adr/`](./adr/README.md)
