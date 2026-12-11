---
name: android-testing-robolectric
description: Use when testing Android repositories, persistence, app startup, dependency injection, Compose behavior, HTTP clients, or configuration parsing.
---

# Android testing workflow

- Put pure parsing, validation, and state-transition tests in fast local unit tests. Use fakes for repository contracts and a controllable coroutine test scheduler.
- Use MockWebServer for HTTP contract behavior (headers, errors, redirects, pagination, and cancellation); never point automated tests at a real Neon database or Telegram account.
- Use Robolectric only for platform behavior that benefits from a JVM test; keep emulator/device tests for behavior Robolectric cannot prove.
- Verify DI by constructing the real graph with test bindings; verify Room schema creation/migrations and profile isolation using temporary local databases.
- Test Compose via semantics: initial render, loading/error/empty states, tab navigation, bottom sheets, and actions. Assert no WebView-backed UI is introduced.
- Add regression tests before changing bug-prone logic. Include malformed input, cancellation, repeated calls, and concurrency where applicable.
- Keep tests deterministic: no wall-clock sleeps, external credentials, implicit network access, or order-dependent shared state.
- Report exact Gradle task names and outcomes; a test source file existing is not evidence the test passed.
