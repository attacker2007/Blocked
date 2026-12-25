# Contributing to Blocked

Thank you for helping build **Blocked** — an open-source, privacy-first Android behaviour & content blocker.

## Development Setup

- **JDK:** 17
- **Android SDK:** `compileSdk 36`, `targetSdk 36`, `minSdk 26`
- **Build & Test:**
  ```bash
  ./gradlew :core:engine:test :app:testDebugUnitTest :app:assembleDebug
  ```

## Guidelines

1. **Preserve privacy guarantees:** Never read or persist password nodes, private message contents, or unrelated browsing data.
2. **Never use `QUERY_ALL_PACKAGES`:** Keep package visibility scoped in `<queries>`.
3. **Zero hardcoded UI strings or colors:** Add every user-facing string to both `app/src/main/res/values/strings.xml` and `app/src/main/res/values-ar/strings.xml`, and use `MaterialTheme.colorScheme` / `LocalBlockedColors`.
4. **Adding a new feature detector:** Implement `FeatureDetector` inside `:core:engine`, add **negative guards first** so unrelated app functionality keeps working, register it in `FeatureDetectorRegistry`, and add unit tests covering both positive matches and negative guards.
5. **Be honest about compatibility:** Update `docs/COMPATIBILITY_MATRIX.md` and template limitation strings when UI detection relies on best-effort view IDs.

## Pull Requests

- Ensure `./gradlew :core:engine:test :app:testDebugUnitTest :app:lintVitalRelease` passes.
- Keep PRs focused and well-scoped.
