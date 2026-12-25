# Technical Decision Record — Blocked

**Status:** Accepted  
**Date:** 2026-12-25  
**Scope:** Native Android Blocking Architecture, YouTube Shorts Detection, Policy Compliance, Local-First Persistence

## 1. Context

Blocked targets *behaviour- and feature-level* blocking on Android ("block the behaviour, not the application"). Unlike whole-app blockers, the flagship requirement is blocking YouTube Shorts while preserving regular YouTube videos, full-screen playback, subscriptions, search, and background audio.

## 2. Mechanism Evaluation

| Mechanism | Strengths | Limitations | Decision |
|---|---|---|---|
| **AccessibilityService** (`canRetrieveWindowContent` + `flagReportViewIds`) | Real-time node hierarchy inspection inside YouTube, Instagram, TikTok, Reddit, and browsers; supports `GLOBAL_ACTION_BACK` and `TYPE_ACCESSIBILITY_OVERLAY` without requiring `SYSTEM_ALERT_WINDOW`. | App UI updates & A/B tests can rename view IDs; Android 15/16 `AccessibilityDataSensitive` shields sensitive views; strict Google Play policy review required. | **Adopt** as primary engine for feature-level and app-level blocking, with multi-layer detection (negative guards + view IDs + structural fallback). |
| **UsageStatsManager** | Official, policy-friendly API for foreground app duration and historical analytics. | Polling/delayed granularity (~seconds); cannot distinguish sub-app screens like YouTube Shorts vs regular video. | **Adopt** for daily app usage measurement and Analytics screen. |
| **VpnService (Local DNS Sinkhole)** | Blocks exact domains/subdomains offline with zero external DNS dependency for blocked domains; responds locally with forged `NXDOMAIN`. | Only one VPN active per device; cannot distinguish `/shorts` from `/watch` on HTTPS without breaking TLS; Private DNS (DoT/853) or DoH can bypass port 53. | **Adopt** strictly for explicit domain/subdomain rules; **never** block `youtube.com` or `googlevideo.com` for Shorts-only rules. |
| **Screen coordinates / Image OCR** | Could theoretically work when view IDs are missing. | Extremely brittle across screen sizes, orientations, themes, font scales, and battery-intensive. | **Reject** as primary detection mechanism. |
| **Root / Shizuku / Private APIs** | Deeper system hooks. | Unavailable to mainstream users; violates distribution expectations. | **Reject**. |

## 3. YouTube Shorts Detection Strategy (`YouTubeShortsDetector`)

1. **Negative Guards First** (preserve normal playback):
   - Active regular watch player (`watch_player`, `player_view`, `next_gen_watch_layout`) without a visible Shorts/reel container -> `NOT_MATCHED`.
   - Active search input (`search_edit_text`, `search_src_text`) -> `NOT_MATCHED`.
   - Non-YouTube foreground window (including background audio / minimized PiP) -> `NOT_MATCHED`.
2. **Primary View-ID Matching** (high confidence):
   - Visible nodes matching known YouTube Shorts containers (`reel_recycler`, `reel_watch_player`, `reel_player_page_container`, `reel_player_overlay_container`, `shorts_player_view`, `reel_progress_bar`, `reel_dyn_remix`, `reel_pivot_button`).
   - Home/Subscriptions preview shelves (`shorts_shelf`, `reel_shelf`) are intentionally excluded from triggering full-screen blocking unless the user opens Shorts.
3. **Structural Fallback** (resilient to A/B tests and view ID obfuscation, zero screen coordinates):
   - Selected `"Shorts"` tab (localized labels checked) OR `"Shorts"` player marker + vertical swipe container (`ViewPager`, `ViewPager2`, `RecyclerView`) + at least 2 characteristic Shorts action descriptors (Like, Dislike, Comment, Share, Remix).
4. **Safe Navigation Enforcement**:
   - Returns optional `safeTabNodeId` (Home/Subscriptions tab) alongside `GLOBAL_ACTION_BACK` fallback so enforcement exits Shorts cleanly without force-stopping YouTube or terminating background audio.

## 4. Google Play Policy Compliance

- **Prominent Disclosure**: Onboarding displays an explicit disclosure dialog/step explaining what `AccessibilityService`, `UsageStatsManager`, and `VpnService` access *before* opening Android system settings.
- **No Sensitive Data Collection**: Password nodes (`isPassword == true`) and private message contents are never captured, persisted, or transmitted. Tree extraction is strictly bounded (`maxDepth = 18`, `maxNodes = 250`) and only runs when an active rule targets the current foreground package.
- **Play Console Declaration**: Must accurately declare Digital Wellbeing / Self-Control functionality and local-only processing.

## 5. Toolchain Decisions

| Component | Version | Rationale |
|---|---|---|
| AGP | `9.0.1` | Current stable with built-in Kotlin support; cached locally. |
| Gradle | `9.1.0` | Required minimum for AGP 9.0.1; cached locally. |
| Kotlin | `2.3.20` | Matches AGP 9.0.1 environment and KSP 2.3.x. |
| KSP | `2.3.16` | Standalone KSP2 version compatible with Kotlin 2.3.x. |
| Hilt | `2.60.1` | `>= 2.59.2` required for AGP 9.0 DSL changes. |
| Compose BOM | `2025.05.00` | Stable Material 3 suite compatible with `compileSdk 36` (avoids API 37 requirement). |
| Room | `2.8.5` | Stable Kotlin-first Room with schema export & migration support. |
| WorkManager | `2.11.2` | Reliable reboot/periodic health checks. |
| DataStore | `1.2.1` | Async Preferences persistence. |
| Neon PostgreSQL | Optional HTTPS Sync API | Never embeds DB credentials in Android client; offline-first enforcement never waits on network. |

## 6. Highest-Risk Assumptions

1. **YouTube UI volatility**: View IDs like `reel_recycler` may change across YouTube versions or A/B rollouts; structural fallback reduces risk, but live validation across YouTube updates is mandatory.
2. **Encrypted DNS bypass**: Private DNS (DoT/853) or browser DoH bypasses local UDP/53 filtering unless the browser itself is governed by URL-pattern rules or Private DNS is disabled.
3. **OEM background kills**: Aggressive vendor battery managers can terminate Accessibility/VPN services; mitigated via foreground notification, `EngineWatchdogWorker`, and user-facing Battery Optimization troubleshooting guidance.
