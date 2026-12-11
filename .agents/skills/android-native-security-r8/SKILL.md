---
name: android-native-security-r8
description: Use when handling Android credentials, local engine processes, native libraries, foreground services, exported components, network policy, or minified release builds.
---

# Android security and release checklist

- Store long-lived secrets using Android Keystore-backed encryption; keep secrets out of logs, crash messages, intents, backups, and plaintext preferences.
- Minimize permissions and exported components. Define explicit `foregroundServiceType` and its matching permissions for supported Android API levels.
- Bind local services to loopback by default; require explicit opt-in before LAN access. Avoid permissive cleartext networking beyond the narrowly scoped local-engine requirement.
- Treat local IPC, configuration files, imported TOML, deep links, and downloaded content as untrusted input; validate paths and prevent traversal.
- For native libraries, verify ABI, provenance, checksum, and final APK contents. Do not execute writable downloaded code or place build-generated `.so` files in source control.
- Handle process ownership, PID reuse, graceful shutdown, bounded waits, and cleanup. Never kill arbitrary processes by name alone.
- Use least-privilege R8 keep rules tied to reflection/serialization/JNI use; validate with a minified release build and runtime smoke tests.
- Never include credentials in test fixtures or sample configs; use conspicuously invalid placeholders and secret scanners.
- Protect production data: test only on disposable database branches, and require explicit review for any schema migration.
