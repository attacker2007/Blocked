# Security Policy — Blocked

## Official Release Signing Certificate

Verify downloaded APKs before installing to confirm they were built and signed by the official release key:

- **Application ID:** `com.blocked.app`
- **Certificate Alias:** `blocked-release`
- **Algorithm:** RSA-4096 / SHA384withRSA (APK Signature Scheme v1, v2, v3)
- **SHA-256 Fingerprint:**
  ```text
  6E:04:DF:67:D9:4A:C5:37:9D:72:6E:95:74:CD:CA:0B:15:85:0C:AE:AC:18:A4:65:75:25:37:DC:E7:9A:5F:3A
  ```

Verify with `apksigner`:
```bash
apksigner verify --print-certs blocked-v1.0.1-release.apk
```

Verify file integrity with `SHA256SUMS.txt` attached to each GitHub Release.

## Reporting a Vulnerability

Please report security issues privately by opening a **GitHub Security Advisory** at:
https://github.com/attacker2007/Blocked/security/advisories/new

Do **not** open public issues for exploitable vulnerabilities, credential leaks, or parental PIN bypasses. We aim to acknowledge reports within 72 hours.

## Security Guarantees

- Local-first enforcement with zero hardcoded backend/database credentials in the Android client.
- Parental-control PINs are hashed with salted `PBKDF2WithHmacSHA256` (120,000 iterations) and compared in constant time.
- Password accessibility nodes (`isPassword == true`) are strictly skipped during UI inspection.
- Release builds are minified and resource-shrunk via R8 with `dependenciesInfo` disabled for reproducible builds.
