# Architecture Overview — Blocked

## Module Boundaries

```
f:\Blocked
├── core/engine/            # Pure Kotlin JVM module (zero Android dependencies)
│   ├── model/              # BlockingRule, TargetFeature, Schedule, UiTreeSnapshot, BlockDecision
│   ├── detector/           # Modular FeatureDetectorRegistry + per-app detectors
│   ├── evaluator/          # ScheduleEvaluator + deterministic BlockingEngine
│   ├── network/            # DomainMatcher + RFC 1035 DnsPacketCodec
│   └── templates/          # TemplateCatalog with compatibility tiers & honest limitations
├── app/                    # Native Android application (com.blocked.app)
│   ├── data/local/db/      # Room 2.8.5 database, entities, DAOs, migrations, schema JSON
│   ├── data/local/prefs/   # DataStore Preferences repository
│   ├── data/repository/    # Rule, Analytics, InstalledApps, Backup, CloudSync, ParentalAuth
│   ├── engine/             # AccessibilityService, OverlayController, VpnService, UsageStats, Watchdog
│   ├── di/                 # Hilt modules
│   └── ui/                 # Material 3 Compose screens (Light/Dark, EN/AR RTL)
└── backend/
    ├── neon/migrations/    # PostgreSQL schema + Parental RLS policies
    └── sync-api/           # Reference Node/TypeScript HTTPS Sync API (holds DATABASE_URL)
```

## Offline-First Guarantee

1. All rule evaluation happens synchronously inside `:core:engine` against in-memory snapshots backed by Room `Flow`s.
2. `BlockedAccessibilityService` and `BlockedVpnService` **never** perform network requests to evaluate rules.
3. Optional cloud sync writes mutations to `sync_queue` locally and synchronizes asynchronously when configured and reachable.
4. No PostgreSQL credentials, API admin keys, or connection strings are ever included in the Android client.

## Parental-Control Boundary

- Self-control mode (`SELF_CONTROL`) is the default and never shares data externally.
- Parental mode (`PARENT` / `CHILD`) is strictly opt-in, protected by a locally salted `PBKDF2WithHmacSHA256` PIN hash, displays a persistent transparent indicator on the child device, and stores only aggregated daily counts/durations in `usage_aggregates_daily` (zero message contents, passwords, or browsing histories).
