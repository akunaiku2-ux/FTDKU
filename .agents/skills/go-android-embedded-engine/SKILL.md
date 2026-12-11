---
name: go-android-embedded-engine
description: Use when adapting a Go server for Android embedding, cross-compilation, local networking, DNS/TLS, process lifecycle, or sandboxed paths while preserving normal server behavior.
---

# Go Android embedding checklist

- Establish the exact supported cross-compilation target and verify the produced ELF; do not assume a desktop build proves Android compatibility.
- Gate platform-specific behavior behind an explicit Android mode/configuration. Keep standard CLI/server defaults unchanged and test both modes.
- Resolve every filesystem path from an explicit app-provided files/cache directory in Android mode; avoid assumptions about `/tmp`, `/etc`, current working directory, or writable system paths.
- Make DNS configuration injectable and test resolver selection/fallback without relying on the test host's network. Preserve TLS certificate verification; never solve trust errors by disabling verification.
- Bind the HTTP listener to loopback unless the user has opted into LAN exposure. Provide bounded readiness checks and clean shutdown on cancellation/SIGTERM.
- Ensure one engine instance per profile, serialize switches, close listeners/connections, and test port/PID cleanup and failure rollback.
- Keep database schema ownership with the existing server; Android-specific metadata stays local. Never introduce destructive schema operations to accommodate the client.
- Test with mock interfaces for Telegram/DB behavior; don't use production credentials or live Neon state in unit tests.
- Audit binary dependencies, licensing, cgo assumptions, and R8/JNI integration before packaging.
