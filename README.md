# Teldrive Native Android

This repository contains the Teldrive v2 Go server and its existing browser UI. Native Android development is being added as a separate `android/` client; the Android app must use Compose and platform APIs and must not use WebView.

## Current status

- Go server source imported from `tgdrive/teldrive` revision `eb84a7763855452da991f77aa50593880b366244` (2026-12-07; v2.0.17 line).
- Go configuration defaults and checked-in samples no longer embed Telegram application ID/hash values; remote Telegram mode requires private runtime configuration.
- The native Android project, embedded Android engine adaptations, Aria2 integration, and APK CI are still pending.
- See [AGENTS.md](AGENTS.md) for safety constraints, build commands, and repository architecture. Agent skills live under `.agents/skills/`.

Do not point local tests or exploratory work at a production Neon database. Use disposable local or Neon branch databases and verify migrations before deployment.
