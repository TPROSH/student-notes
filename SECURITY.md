# Security Policy

## Supported Versions

| Version | Supported |
| :--- | :--- |
| `1.6.x` | Yes |
| `< 1.6.0` | No |

## Reporting a Vulnerability

Please report security vulnerabilities responsibly via **GitHub Private Vulnerability Reporting** on the repository's **Security** tab (`https://github.com/TPROSH/student-notes/security/advisories/new`).

Do not open a public issue for security vulnerabilities. Include a clear description, reproduction steps, and affected app/Android version if available.

## Note on `app/noteflow-debug.keystore`

`app/noteflow-debug.keystore` is intentionally tracked as a personal, non-Play-Store debug signing key so that local APK installs and CI-built APKs share a single consistent signature. This preserves existing tablet app data on upgrade and keeps Google Drive OAuth SHA-1 verification (`7E:3E:29:E6:CC:51:10:B5:4B:AE:F9:AB:FC:FF:76:D9:46:97:79:B9`) working without re-registration. Do **not** reuse this key for any Play Store release or third-party distribution.
