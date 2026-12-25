# Privacy Policy — Blocked

**Effective Date:** December 25, 2026  
**App Package:** `com.blocked.app`  
**Repository:** https://github.com/attacker2007/Blocked

Blocked is designed to be **local-first, open-source, and privacy-respecting**. Your blocking rules, focus history, and preferences stay on your device.

## 1. Data We Collect

**In default Self-Control mode, Blocked collects zero personal data on external servers.** There are no analytics SDKs, advertising SDKs, crash-tracking trackers, or third-party data brokers included in the application.

## 2. How Sensitive Android Permissions Are Used

- **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)** — Used *exclusively on-device* to detect explicitly configured distracting features (such as YouTube Shorts or Instagram Reels) and restricted browser URL patterns when active rules exist. Password fields (`isPassword == true`) and private messages are never read, stored, or transmitted. Tree inspection is skipped completely for apps with no active rules.
- **Usage Access (`PACKAGE_USAGE_STATS`, optional)** — Used *exclusively on-device* to calculate daily app foreground time for daily usage limits and the Analytics "Measured" view.
- **Local VPN Service (`BIND_VPN_SERVICE`, optional)** — Runs an on-device DNS sinkhole for domains you explicitly configure. Blocked domain queries receive a local `NXDOMAIN` response without contacting any external DNS server. Allowed queries are forwarded via a protected socket to your device's active system DNS resolver.
- **Notifications (`POST_NOTIFICATIONS`, optional)** — Used for the persistent status notification required by the local VPN foreground service and optional alerts if Accessibility protection is turned off.
- **Scoped Package Visibility (`<queries>`)** — Used to display your launchable apps in the Applications tab so you can choose what to configure. Blocked does **not** request `QUERY_ALL_PACKAGES`.

## 3. Optional Cloud Sync & Parental-Control Mode

If you *explicitly* enable optional cloud sync and point Blocked at your own self-hosted HTTPS Sync API backed by Neon PostgreSQL:
- Only rule configurations (and, for opt-in parental mode, strictly aggregated daily counts/seconds — never browsing histories, passwords, or message contents) are synchronized.
- No database credentials or privileged keys exist inside the Android application.

## 4. Data Retention, Export & Deletion

- All local data resides in your device's private app storage (`Room` and `DataStore`).
- Export or restore your rules anytime as JSON in **Settings → Privacy & Data**.
- Delete all local data instantly via **Settings → Delete all local data** or by uninstalling the app.

## 5. Contact

For privacy questions or requests, open an issue at https://github.com/attacker2007/Blocked/issues.
