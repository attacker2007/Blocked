# Publishing Guide — Blocked

## Why Google Play Protect Warns on Sideloaded APKs

Google Play Protect flags APKs that are **not yet distributed through Google Play** or signed with an unknown developer certificate — especially apps declaring `AccessibilityService` or `VpnService`. Removing `QUERY_ALL_PACKAGES`, enabling R8 minification, and signing with a real RSA-4096 release key eliminates avoidable flags, **but eliminating the warning completely for all users requires publishing through Google Play Console or trusted open-source stores (F-Droid / IzzyOnDroid).**

## 1. Install Directly with Obtainium (Free, Immediate)

Users can install and auto-update directly from GitHub Releases:
- Repo URL: `https://github.com/attacker2007/Blocked`
- Asset filter: `blocked-.*-release\.apk`
- Verify certificate fingerprint in [SECURITY.md](../SECURITY.md).

## 2. Submit to IzzyOnDroid & F-Droid (Free, Open Source)

1. Open an inclusion request at https://codeberg.org/IzzyOnDroid/repo (fast review; uses signed GitHub Release APK) or submit an MR to https://gitlab.com/fdroid/fdroiddata using `fdroid/com.blocked.app.yml`.
2. Reproducible build compatibility (`dependenciesInfo { includeInApk = false; includeInBundle = false }`) and `fastlane/metadata/android/en-US/` are already configured.

## 3. Publish on Google Play Console (Removes Play Protect Warning)

1. Register at https://play.google.com/console (requires your own Google account and one-time $25 fee).
2. Upload `blocked-v1.0.1-release.aab` (already signed with your release keystore — enroll in Play App Signing).
3. Link your public privacy policy: `https://github.com/attacker2007/Blocked/blob/main/PRIVACY.md`.
4. **App Content Declarations (copy-ready):**
   - **AccessibilityService API:** Core functionality is user-initiated Digital Wellbeing / Self-Control feature blocking (e.g., blocking YouTube Shorts while preserving regular videos). Runs strictly locally; never reads password fields (`isPassword == true`) or private messages; transmits no data off-device. Include a short screen-recording video showing the onboarding prominent disclosure dialog and enabling the service.
   - **VpnService API:** Local on-device DNS sinkhole only for user-configured domain blocks. Does not route traffic to a remote VPN server, does not monetize traffic, and works offline for blocked domains.
   - **Data Safety:** *No data collected* and *No data shared with third parties* in default Self-Control mode. All processing stays local on-device.
   - **Package Visibility:** Does not request `QUERY_ALL_PACKAGES` (uses scoped `<queries>`).
5. **Foreground Service (`specialUse`):** Subtype `local_content_filtering_vpn` — persistent local DNS filtering requested explicitly by the user.
