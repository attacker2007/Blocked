# Compatibility Matrix & Known Limitations — Blocked

| Template / Feature | Target | Mechanism | Compatibility Tier | Honest Status & Limitations |
|---|---|---|---|---|
| **YouTube Shorts** (Flagship) | `com.google.android.youtube` | `ACCESSIBILITY_FEATURE` (negative guards + view IDs + structural fallback) | `TESTED_PRIMARY` (JVM unit test suite verified; **live YouTube device test pending**) | Preserves regular videos, full-screen playback, subscriptions, search, and background audio. View IDs may change across YouTube A/B tests or major updates; structural fallback mitigates but cannot guarantee 100% immunity. |
| **Instagram Reels** | `com.instagram.android` | `ACCESSIBILITY_FEATURE` | `BEST_EFFORT_UI` | Targets Clips/Reels containers while preserving DMs, feed, profile, and search. Instagram frequently obfuscates layout IDs. |
| **TikTok For You** | `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill` | `ACCESSIBILITY_FEATURE` | `BEST_EFFORT_UI` | Targets active For You tab while keeping Inbox/Profile/DMs accessible. Regional variants & UI updates may affect tab detection. |
| **Reddit Video Feed / Subreddits** | `com.reddit.frontpage` | `ACCESSIBILITY_FEATURE` | `BEST_EFFORT_UI` | Targets vertical video pager or configured `r/<name>` headers. Subreddit detection depends on visible header text. |
| **Browser URL Patterns** | Chrome, Firefox, Brave, Edge, Samsung Internet, Opera | `ACCESSIBILITY_FEATURE` | `BEST_EFFORT_UI` | Inspects known address-bar view IDs only when active URL rules exist. Incognito/custom tabs or browsers without accessible URL bars may bypass detection. |
| **Domain / Subdomain Blocking** | Any app / browser | `VPN_LOCAL_DNS` | `NETWORK_DNS` | Exact domain & subdomain suffix matching with allowlist precedence; zero external DNS call for blocked domains (`NXDOMAIN`). Android Private DNS (DoT/853), DoH, or hardcoded IPs can bypass UDP/53 filtering. |
| **Whole-App Block & Schedules** | Any installed app | `ACCESSIBILITY_APP` | `SYSTEM_API` | Reliable foreground detection via Accessibility window state events. |
| **Daily Usage Limits** | Any installed app | `USAGE_LIMIT` (`UsageStatsManager` + foreground tracking) | `SYSTEM_API` | Requires Usage Access permission for historical app usage measurement; Accessibility service enforces immediate cutoff. |
| **Parental-Control Mode** | Opt-in Parent / Child | Local PBKDF2 PIN + optional Neon Sync API | Architecture Ready | Local PIN protection & DB/RLS schema implemented; live multi-device cloud enrollment requires deploying `backend/sync-api` with Neon. |

## Android Version Notes

- **Minimum SDK**: Android 8.0 (API 26)
- **Target / Compile SDK**: Android 16 (API 36)
- **Android 13+ (API 33+)**: Sideloaded APKs require enabling "Allow restricted settings" in App Info before toggling Accessibility Service.
- **Android 14+ (API 34+)**: `BlockedVpnService` declares `foregroundServiceType="specialUse"` with subtype `local_content_filtering_vpn`.
- **Android 15/16 (API 35/36)**: Views flagged `AccessibilityDataSensitive` by target apps are intentionally shielded by the OS.

## Verification Honesty Notice

- Automated JVM unit tests (`:core:engine:test` and `:app:testDebugUnitTest`) validate detector logic, negative guards, schedules, overrides, DNS packet synthesis, PIN hashing, JSON backups, and offline sync fallback against synthetic snapshots.
- Live testing against the real YouTube Android app requires an Android device or emulator image with Google Play / YouTube installed.
