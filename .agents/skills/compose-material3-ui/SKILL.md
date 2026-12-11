---
name: compose-material3-ui
description: Use when building or reviewing native Jetpack Compose screens, Material 3 design systems, navigation, large lists, lifecycle state collection, accessibility, or motion.
---

# Compose and Material 3 checklist

- Use native Compose and Material 3; do not add WebView-based screens. Keep screen state hoisted into a ViewModel or state holder.
- Prefer immutable UI models (`@Immutable` where truthful), stable item keys, and `contentType` for heterogeneous lazy lists.
- Collect flows with `collectAsStateWithLifecycle`; do not perform I/O or mutate state as a side effect of composition.
- Use `remember`/`derivedStateOf` only when they express actual stable or derived state; keep expensive filtering and sorting out of lazy-item lambdas.
- Apply edge-to-edge window insets intentionally and test gesture navigation, cutouts, font scaling, and dark/light themes.
- Use theme tokens for color, typography, shape, and spacing rather than screen-local magic values. Support dynamic color where appropriate without sacrificing contrast.
- Preserve stable semantics, descriptive labels, keyboard/TalkBack operation, and at least platform-appropriate touch target sizes.
- Animate state changes sparingly and respect system animation settings. Avoid recomposition-heavy lambdas in scrolling content.
- For 50k+ item use cases, use Paging 3 and stable keys; do not load the complete directory into memory.
- Test visible behavior through semantics and user actions, not implementation details.
