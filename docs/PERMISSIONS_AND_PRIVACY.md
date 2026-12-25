# Permissions & Privacy Transparency — Blocked

## Sensitive Permissions

| Permission / Capability | Purpose | Data Observed | Stored / Transmitted? | Revocation Behaviour |
|---|---|---|---|---|
| **Accessibility Service** (`BIND_ACCESSIBILITY_SERVICE`) | Detect active restricted features (e.g., YouTube Shorts, Instagram Reels, configured URL bar) and trigger safe back/banner intervention. | Window package name, non-password view IDs, limited visible labels (`maxDepth=18`, `maxNodes=250`). Skipped completely for apps with no active rules. | Processed in memory only. Never stores passwords, message contents, or full screen text. Only aggregated rule-trigger event metadata is logged locally in Room. | Disabling immediately stops feature-level blocking; Dashboard & Settings show a clear recovery card. |
| **Usage Access** (`PACKAGE_USAGE_STATS`) | Measure daily foreground app duration for app time limits and the Analytics "Measured" section. | App package name & foreground time totals. | Stored locally for analytics only. Never transmitted in self-control mode. | Analytics clearly marks measured app usage as unavailable and prompts to enable Usage Access. |
| **Local VPN Service** (`BIND_VPN_SERVICE`) | Local on-device DNS sinkhole for explicitly configured domain/subdomain block rules. | Destination DNS query domain name (UDP port 53). | Blocked domains return local `NXDOMAIN`; allowed queries forward via protected socket to active system DNS. Zero external DNS required for blocked domains. | Revoking immediately marks Network Blocking inactive; app- and feature-level rules keep running. |
| **Notifications** (`POST_NOTIFICATIONS`) | Persistent status notification required for local VPN foreground service and optional permission-revocation alerts. | None. | N/A | VPN still runs on supported versions; alerts won't appear in notification shade. |
| **Scoped Package Visibility** (`<queries>`) | Populate the searchable Applications screen with user-launchable apps and explicitly supported platforms. Does **not** request `QUERY_ALL_PACKAGES`. | Launchable app label, package name, version name/code, launcher icon. | Local display only. | N/A |
| **Receive Boot Completed** (`RECEIVE_BOOT_COMPLETED`) | Schedule `EngineWatchdogWorker` and restore rule state after device restart. | None. | N/A | N/A |

## Data Minimization, Export & Deletion

- **Local-First Storage**: All rules, block events, daily measured seconds, and preferences stay on-device in Room and DataStore.
- **Export / Backup**: Users can export and import rules/preferences as versioned JSON from **Settings → Privacy & Data**.
- **One-Tap Deletion**: **Settings → Delete All Local Data** wipes Room tables and resets DataStore preferences immediately.
- **No Ad Tracking / No Data Sales**: Blocked contains zero advertising SDKs, third-party analytics SDKs, or covert tracking logic.
