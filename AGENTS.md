# Engineering guide

## Current architecture

This repository now contains the upstream Teldrive v2 Go server source (imported from `tgdrive/teldrive` revision `eb84a7763855452da991f77aa50593880b366244`, 2026-12-07) alongside an initial native Android Compose client scaffold. The Android app currently has five Compose tabs, Room workspace metadata, encrypted DataStore credentials, TOML handling, Telegram auth client primitives, and a bounded torrent metadata parser; embedded engine lifecycle, file/transfer/media integration, and full tests remain in progress. `cmd/teldrive` is the Go entrypoint; `internal/app` composes services and lifecycle; API definitions originate in `typespec/`; SQL queries live in `db/queries/` and migrations in `db/migrations/`; `ui/` is the existing browser UI. For the Android work, create a separate `android/` native client and do not embed the browser UI in a WebView.

## Hard safety requirements

- **Neon production safety:** never use production credentials for tests or exploratory work. Android-only profile, queue, and cache metadata belongs in Android-local Room/SQLite and encrypted local storage, not in Neon migrations. No destructive SQL or schema mutation for Android support.
- **Zero WebView in the Android app:** native Compose screens, native media, and platform APIs only.
- **Android ABI:** target `arm64-v8a` only, and inspect APK contents after building.
- **Credentials:** no user Neon URLs, Telegram API ID/hash, JWT/encryption keys, bot tokens, or signing keys in tracked config. Configure runtime credentials through secret storage. The upstream public app credential defaults have been removed from Go config defaults and sample files.
- **Engine isolation:** Android-specific Go behavior must be explicit and preserve standard CLI/server behavior. Android-mode paths must be rooted in app-provided private directories; loopback is the default listener boundary.
- **Native security:** R8 release minification must be exercised; keep rules should be narrow and justified. Generated `.so`/APK files and keystores must not be committed.
- **Database ownership:** inspect all migrations before use. Existing Teldrive application migrations are not a license to mutate a user's production Neon schema.

## Source of truth and generated artifacts

- `typespec/` owns the HTTP contract. Do not hand-edit `openapi/teldrive.openapi.yaml`, `internal/api/gen/`, or `ui/src/api/schema.ts`; use the `just generate-*` recipes.
- SQL source is in `db/queries/` and `db/migrations/`. Do not hand-edit `internal/db/sqlcgen/`; use `just generate-db`.
- Go config structs own generated Nix options and configuration reference documentation; use the appropriate generators and inspect the resulting diff.
- Review generated changes; never accept an unimplemented API handler fallback.

## Verification commands

The repository's upstream development shell is declared by `.envrc`/`flake.nix`; inspect it and use it only if the shell tooling is available and approved. Commands defined by the project include:

- Go unit tests: `go test ./...` (or `just test-unit`).
- PostgreSQL-harness integration tests: `just test-integration`.
- Race tests: `just test-race`.
- Full Go/UI/docs verification: `just check`.
- API/DB generation: `just generate-api`, `just generate-db`, `just generate`.
- Future Android tasks (once `android/` is added): `./gradlew testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` from `android/`.

Report exact commands actually run. The current sandbox lacks Go, Java, Gradle, Android SDK, Nix, and direnv, so Go/Android builds cannot be claimed as locally passing unless the toolchain becomes available or CI runs successfully.

## Change workflow

1. Inspect `git status`, source contracts, config, migrations, and tests before editing.
2. Add or update a focused regression test before risky behavior changes.
3. Do not connect tests to live Telegram or a production database. Use mocks, local fixtures, and disposable Neon branches.
4. Keep long-lived secrets outside tracked files and review every staged path.
5. Run available checks, inspect the complete diff, and state all blockers honestly.

## Skill router

- Android architecture/coroutines: `.agents/skills/android-clean-architecture/SKILL.md`
- Compose/M3 UI: `.agents/skills/compose-material3-ui/SKILL.md`
- Android tests: `.agents/skills/android-testing-robolectric/SKILL.md`
- TDD/debugging: `.agents/skills/tdd-and-systematic-debugging/SKILL.md`
- Security/R8/native code: `.agents/skills/android-native-security-r8/SKILL.md`
- Go Android embedding: `.agents/skills/go-android-embedded-engine/SKILL.md`
- Provenance notes: `.agents/skills/SOURCES.md` and `THIRD_PARTY_NOTICES.md`.
