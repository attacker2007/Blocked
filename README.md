# Blocked — Native Android Behaviour & Content Blocking Platform

**Block the behaviour, not the application.**

Blocked is a local-first native Android application built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Hilt, and WorkManager. Instead of forcing blunt whole-app lockouts, Blocked restricts specific algorithmic feeds and distractions (starting with **YouTube Shorts**) while preserving useful functionality (regular videos, full-screen playback, subscriptions, search, and background audio).

## Verified Stack & Versions

| Component | Version |
|---|---|
| Android Gradle Plugin | `9.0.1` (built-in Kotlin) |
| Gradle | `9.1.0` |
| Kotlin | `2.3.20` |
| KSP | `2.3.16` |
| Hilt | `2.60.1` (`androidx.hilt` `1.3.0`) |
| Jetpack Compose BOM | `2025.05.00` (Material 3) |
| Room | `2.8.5` (schema exported to `app/schemas/`) |
| WorkManager | `2.11.2` |
| DataStore Preferences | `1.2.1` |
| Navigation Compose | `2.9.6` |
| `compileSdk` / `targetSdk` / `minSdk` | `36` / `36` / `26` |
| Java / JVM Target | `17` |

## Architecture

- **`:core:engine`** — Pure Kotlin JVM rule engine (`BlockingEngine`, `ScheduleEvaluator`, `FeatureDetectorRegistry`, `YouTubeShortsDetector`, `InstagramReelsDetector`, `TikTokForYouDetector`, `RedditFeedDetector`, `BrowserUrlDetector`, `DomainMatcher`, `DnsPacketCodec`, `TemplateCatalog`).
- **`:app`** — Native Android app with Room persistence, DataStore preferences, Hilt DI, `BlockedAccessibilityService`, `BlockingOverlayController` (`TYPE_ACCESSIBILITY_OVERLAY`), `BlockedVpnService` (local DNS sinkhole), `UsageStatsMonitor`, `EngineWatchdogWorker`, Material 3 Compose UI (Light/Dark + English/Arabic RTL), and opt-in PIN-protected Parental-Control mode.
- **`backend/`** — Optional Neon PostgreSQL migrations (`001_initial_schema.sql`, `002_parental_controls_and_rls.sql`) and reference HTTPS Sync API (`backend/sync-api/`). The Android client never holds database credentials and never depends on the backend for real-time blocking.

## Build & Test

On Windows PowerShell (adjust `JAVA_HOME` / `ANDROID_HOME` if needed):

```powershell
$env:JAVA_HOME = "C:\Users\Dr\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2"
$env:ANDROID_HOME = "C:\Users\Dr\AppData\Local\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"

# Unit tests (core blocking engine + Android unit tests)
.\gradlew.bat :core:engine:test :app:testDebugUnitTest

# Debug APK, unsigned Release APK, and Release AAB
.\gradlew.bat :app:assembleDebug :app:assembleRelease :app:bundleRelease
```

### Build Outputs

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`
- Room Schema: `app/schemas/com.blocked.app.data.local.db.BlockedDatabase/1.json`

## Documentation

- [Technical Decision Record](docs/TECHNICAL_DECISION_RECORD.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [Permissions & Privacy Transparency](docs/PERMISSIONS_AND_PRIVACY.md)
- [Compatibility Matrix & Known Limitations](docs/COMPATIBILITY_MATRIX.md)
