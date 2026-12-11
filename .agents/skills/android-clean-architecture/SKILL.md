---
name: android-clean-architecture
description: Use when designing Android app boundaries, ViewModels, repositories, coroutine execution, or persistence; preserve testability and keep blocking work off the main thread.
---

# Android clean architecture checklist

- Keep UI, domain rules, and data sources separated; repositories expose domain-friendly operations and map transport/database models at the edge.
- Use unidirectional state: immutable UI state, explicit user events, and one-off effects separated from durable state.
- Collect state with lifecycle awareness (`collectAsStateWithLifecycle`) and expose hot state with intentional sharing policies.
- Use structured concurrency (`viewModelScope`, service/application scopes with explicit owners); never use `GlobalScope`.
- Put network, file, database, and CPU-heavy operations off the main thread. Inject dispatchers so tests can control scheduling.
- Make cancellation meaningful. Do not swallow `CancellationException`; don't launch detached work from repositories.
- Use a use case for shared business logic, multi-repository orchestration, or independently testable policy—not for a trivial one-line pass-through.
- Keep Android framework types out of domain policy where practical. Test business decisions without Android instrumentation.
- Persist profile-specific data with a stable profile key and enforce isolation in repository APIs and tests.
- Review dependency direction: presentation → domain; data implements domain contracts; no feature-to-feature dependency.
