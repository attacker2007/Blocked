# Blocked — Open-Source Android Behaviour & Content Blocker

[![Android CI](https://github.com/attacker2007/Blocked/actions/workflows/ci.yml/badge.svg)](https://github.com/attacker2007/Blocked/actions/workflows/ci.yml)
[![License: Apache-2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/attacker2007/Blocked)](https://github.com/attacker2007/Blocked/releases/latest)

**Block the behaviour, not the application.**

Blocked is an open-source, local-first native Android application built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Hilt, and WorkManager. Instead of forcing blunt whole-app lockouts, Blocked restricts specific algorithmic feeds and distractions (starting with **YouTube Shorts**) while preserving useful functionality (regular videos, full-screen playback, subscriptions, search, and background audio).

## Download & Verify

Download the signed release APK from [GitHub Releases](https://github.com/attacker2007/Blocked/releases/latest) (or track updates automatically with **Obtainium** using `https://github.com/attacker2007/Blocked`).

- **Official Release SHA-256 Certificate Fingerprint:**
  `6E:04:DF:67:D9:4A:C5:37:9D:72:6E:95:74:CD:CA:0B:15:85:0C:AE:AC:18:A4:65:75:25:37:DC:E7:9A:5F:3A`
- Verify downloads with `SHA256SUMS.txt` and `apksigner verify --print-certs blocked-v1.0.1-release.apk`. See [SECURITY.md](SECURITY.md).
- On **Android 13+**, sideloaded APKs require enabling **Allow restricted settings** in App Info before toggling Accessibility Access.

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

## Privacy & Open-Source Commitments

- **Zero trackers, zero ads, zero `QUERY_ALL_PACKAGES`** — uses scoped `<queries>` package visibility only.
- **100% local-first enforcement** — works offline; password fields (`isPassword == true`) are always skipped.
- **Reproducible release builds** — R8-minified, resource-shrunk, `dependenciesInfo` disabled for F-Droid / IzzyOnDroid.
- Read the full [Privacy Policy](PRIVACY.md).

## Architecture

- **`:core:engine`** — Pure Kotlin JVM rule engine (`BlockingEngine`, `ScheduleEvaluator`, `FeatureDetectorRegistry`, `YouTubeShortsDetector`, `InstagramReelsDetector`, `TikTokForYouDetector`, `RedditFeedDetector`, `BrowserUrlDetector`, `DomainMatcher`, `DnsPacketCodec`, `TemplateCatalog`).
- **`:app`** — Native Android app with Room, DataStore, Hilt DI, `BlockedAccessibilityService`, `BlockingOverlayController` (`TYPE_ACCESSIBILITY_OVERLAY`), `BlockedVpnService` (local DNS sinkhole), `UsageStatsMonitor`, `EngineWatchdogWorker`, Material 3 Compose UI (Light/Dark + English/Arabic RTL), and opt-in PIN-protected Parental-Control mode.
- **`backend/`** — Optional Neon PostgreSQL migrations (`001_initial_schema.sql`, `002_parental_controls_and_rls.sql`) and reference HTTPS Sync API (`backend/sync-api/`).

## Build & Test

```bash
./gradlew :core:engine:test :app:testDebugUnitTest :app:lintVitalRelease :app:assembleRelease :app:bundleRelease
```

## Documentation

- [Publishing Guide (Google Play, F-Droid, IzzyOnDroid, Obtainium)](docs/PUBLISHING_GUIDE.md)
- [Technical Decision Record](docs/TECHNICAL_DECISION_RECORD.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [Permissions & Privacy Transparency](docs/PERMISSIONS_AND_PRIVACY.md)
- [Compatibility Matrix & Known Limitations](docs/COMPATIBILITY_MATRIX.md)
- [Contributing Guide](CONTRIBUTING.md) · [Security Policy](SECURITY.md) · [Privacy Policy](PRIVACY.md)

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
