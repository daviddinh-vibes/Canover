# Security Policy

## Supported Versions

| Version | Supported |
|---|---|
| `1.0.0-beta.x` | Yes |
| Earlier / upstream pre-fork snapshots | No |

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for security vulnerabilities, especially issues affecting:

- App Lock PIN verification, lockout rate limiting, or recovery flows (`AppPinManager`, `AppLockController`)
- Encrypted local backup cryptography (`CanoverBackupCrypto`: `PBKDF2WithHmacSHA256` with 210,000 iterations + AES-GCM)
- Autofill gating, Private Browsing `FLAG_SECURE` isolation, or GeckoView sandbox boundaries
- WebExtension / permission privilege escalation

Report vulnerabilities privately to **daxiddinh@gmail.com**. Do not submit vulnerability details through public issues, pull requests, or discussions. The repository owner controls this mailbox.

GitHub Private Vulnerability Reporting may be enabled after the repository is public; until then, use the email address above. Before inviting external testers, the owner should confirm that the mailbox receives reports.

## What to Include

- Affected Canover version (`Settings -> About Canover`, e.g. `1.0.0-beta.1`) and Android OS version / device model
- Clear reproduction steps or proof-of-concept
- Potential impact and suggested mitigation, if known
