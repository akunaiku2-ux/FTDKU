# Agent Engineering Guide

## Repository reality and intended architecture

This checkout is currently a one-file repository (`README.md`) at the initial commit. It is **not** a `tgdrive/teldrive` source checkout: there is no `go.mod`, `cmd/teldrive/`, `internal/`, `openapi/`, `.github/workflows/`, Gradle project, or `android/` application yet. Do not claim or build against those components until they are added and audited. The intended product architecture, if approved and implemented, is a Go v2 engine plus an Android-only native Kotlin client; upstream references are not part of this tree.

## Safety invariants for any future implementation

- **Neon production safety:** never run schema-changing or destructive operations against a user's production database. Android-only metadata belongs in local Room/SQLite and encrypted local storage. Use disposable Neon branches and explicit non-production credentials for integration tests.
- **No WebView:** do not use `android.webkit.WebView`, including indirect browser-based auth or media surfaces. Native screens and Android platform APIs only.
- **Android ABI:** release target is `arm64-v8a` only; verify the final APK contents rather than trusting Gradle configuration.
- **Secrets:** never commit Neon URLs, Telegram API credentials, JWT/encryption secrets, bot tokens, signing keys, or generated native binaries. Use local ignored files or CI secrets.
- **R8/release:** keep rules must be evidence-based and tested in a minified release build. Do not add broad blanket keep rules as a substitute for verification.
- **Embedded Go:** only add Android-specific runtime behavior behind an explicit mode; preserve server/CLI defaults and test both paths.
- **Network boundaries:** local engine listeners default to loopback. Any LAN exposure requires an explicit opt-in and clear user-facing warning.

## Engineering workflow

1. Inspect the current source, build files, tests, licenses, and git status before editing. Do not assume that an upstream project is already vendored here.
2. Make the smallest test-backed increment. Never target a live Neon database for tests or migrations.
3. Run the relevant checks and report exact commands/results. Distinguish checks actually run from future CI/device checks.
4. Review staged files for secrets, generated artifacts, license obligations, and ABI leakage before committing.

## Build/test commands

No Go or Android project currently exists in this checkout, so **none of these project commands are runnable yet**. Once their corresponding projects exist, start with:

- Go: `go test ./...`; Android cross-build: `CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -o /tmp/teldrive-arm64 ./cmd/teldrive`.
- Android (from the future `android/` Gradle root): `./gradlew testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`.
- APK inspection: `unzip -l <apk>` and verify `lib/arm64-v8a/` contains only the intended ARM64 libraries.

Do not present these as passing until the project exists and the commands have actually completed.

## Skill router

Read the skills relevant to a change before implementation:

- Architecture and coroutine boundaries: `.agents/skills/android-clean-architecture/SKILL.md`
- Compose/UI: `.agents/skills/compose-material3-ui/SKILL.md`
- Android tests: `.agents/skills/android-testing-robolectric/SKILL.md`
- TDD/debugging: `.agents/skills/tdd-and-systematic-debugging/SKILL.md`
- Security, native code, and R8: `.agents/skills/android-native-security-r8/SKILL.md`
- Go Android runtime: `.agents/skills/go-android-embedded-engine/SKILL.md`
- Upstream source/license record: `.agents/skills/SOURCES.md` and `THIRD_PARTY_NOTICES.md`.
