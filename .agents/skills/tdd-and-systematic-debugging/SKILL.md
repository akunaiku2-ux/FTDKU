---
name: tdd-and-systematic-debugging
description: Use when implementing behavior with meaningful failure modes, investigating regressions, or diagnosing local/CI failures; establish evidence before changing code.
---

# Test-first and debugging checklist

1. Reproduce the behavior with the smallest failing test or command; capture the actual error and environment.
2. Trace the failure to its source rather than treating downstream symptoms. Inspect recent changes, inputs, lifecycle, and concurrency boundaries.
3. Write a focused regression test that fails for the identified cause; avoid asserting incidental implementation details.
4. Make one narrow correction, rerun the focused test, then run the broader relevant suite.
5. For flaky or parallel failures, test cancellation, ordering, resource cleanup, and shared mutable state explicitly.
6. For CI-only failures, compare toolchain versions, permissions, cache state, secrets availability, and working directory; don't disable the failing gate to get green.
7. Review the final diff for unrelated edits and rerun the exact verification commands before claiming completion.
8. Record remaining unverified conditions (physical-device behavior, live services, signing secrets) plainly.
