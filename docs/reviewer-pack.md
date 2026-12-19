# Canover reviewer pack

## One-sentence summary
Canover is a free, open-source, privacy-focused Android browser based on GeckoView (Firefox's browser engine). It is an independent project, not from Mozilla.

## Who it is for
People who want a Firefox-based Android browser with strong privacy defaults and no telemetry, analytics, or account.

## Current status
- Version: 1.0.0-beta.1 (beta)
- Date: 2026-12-19
- Platforms: Android 8.0+ (arm64-v8a APKs available)
- License: Canover's own code is MIT. Mozilla-derived files keep their original MPL 2.0 license.

## Links
- Website: https://daviddinh-vibes.github.io/Canover/
- GitHub: https://github.com/daviddinh-vibes/Canover
- Medium post: https://medium.com/@daxiddinh/canover-its-open-source-and-public-93105fd0c715
- Privacy policy: https://github.com/daviddinh-vibes/Canover/blob/release/PRIVACY.md
- Releases: https://github.com/daviddinh-vibes/Canover/releases
- Canover APK (standard): https://github.com/daviddinh-vibes/Canover/releases/tag/canover-v1.0.0-beta.1
- Canover Flex APK (workspace/tablet): https://github.com/daviddinh-vibes/Canover/releases/tag/canover-v1.0.0-beta.1
- Feedback / issues: https://github.com/daviddinh-vibes/Canover/issues

## Download and verify
Before install, check the SHA-256 sum.

Canover (standard), `Canover-1.0.0-beta.1-arm64-v8a-release.apk`:
`523e6a3e37017ffbde23c4de9115aff463b64c98571716f27f59a940576d18dd`

Canover (standard), `Canover-1.0.0-beta.1-armeabi-v7a-release.apk`:
`dc4f8a79310db3fb1fdb13323bfa786bcf985da0b15612d532c5f468f8cad0fe`

Canover (standard), `Canover-1.0.0-beta.1-x86_64-release.apk`:
`482ae6655788d33599cafe16f6535a485a706140ad0918ab3938f2f02d8bd045`

Canover Flex, `Canover-Flex-1.0.0-beta.1-arm64-v8a-release.apk`:
`9aa94e70edafc564c07b39dc06832c449749c0296fd745f42aa932074a7e67ce`

Canover Flex, `Canover-Flex-1.0.0-beta.1-armeabi-v7a-release.apk`:
`4179bea2768a29e2574c460263c07bd3a87c5d3ad07edda536501947bc6b6f4f`

Canover Flex, `Canover-Flex-1.0.0-beta.1-x86_64-release.apk`:
`0fe7cbb28c6f2ba58166cf761422391421e42d10471275fbd2bf671fafb4c4f1`

Check:
- Linux/macOS: `sha256sum <file.apk>`
- Windows PowerShell: `Get-FileHash <file.apk> -Algorithm SHA256`

Full checksums are in `SHA256SUMS.txt` in the releases.

## What to test
- Install the APK and open normal websites.
- Check private browsing.
- Check privacy defaults (tracking protection, HTTPS-Only Mode, search defaults).
- Check normal browsing speed and page compatibility.
- On a tablet/large screen: test Canover Flex workspaces and split/side-by-side browsing.
- On a phone: test the Flex phone bar (Back, Forward, Reload, Bookmarks, Tabs, Workspaces, Settings, Menu) and top tab strip.

## Known limits (beta)
- Beta release: bugs and rough edges are expected.
- No in-app update system. Updates come from GitHub Releases.
- AI menu items and AI settings entries are still visible in both editions. They will be removed in a next release.
- No cloud account and no sync.
- No built-in VPN and no promise of full anonymity.
- Small layout fixes are still in progress on some devices.

## What Canover does differently

Canover is a Firefox-based Android browser (GeckoView). Other Firefox/Gecko forks exist (Waterfox, Iceraven, IronFox, Clarus). Each makes different choices. Canover's current differences:

- Removes Google/Firebase/Play Services build pieces: Firebase push, Play Services Blockstore, Google Play Integrity, Play Store review/Play Core, Google OSS licenses plugin. Push and Play Store review are disabled.
- Removes Google Play Services FIDO/WebAuthn (passkeys) code from GeckoView. It is replaced with a small stub that reports "not supported".
- Removes Sentry crash-reporting SDK and its build config. Crash logs stay on the device.
- No telemetry, no analytics, no experiments in normal builds. No account and no Sync.
- Two editions: Canover (standard, `com.canover.browser`) and Canover Flex (`com.canover.flex`) with workspaces and split-pane browsing.
- Local-only controls: App Lock PIN on device, local crash logs, encrypted local backups.
- Optional AI Page Assistant (bring your own key), off by default.

Be honest: Canover is beta and very new. It has no long public track record yet. Check each project's source and release notes before you compare them.

## Obtainium (install and update)

1. Install Obtainium from its release page.
2. Add the releases URL: https://github.com/daviddinh-vibes/Canover/releases
3. Pick the edition you want: Canover (standard) or Canover Flex.
4. Obtainium will show new releases when they are published.

Edition notes:
- Canover (standard) ships arm64-v8a only.
- Canover Flex ships arm64-v8a, armeabi-v7a, and x86_64.

## Privacy notes (honest)
- No telemetry, no analytics, and no experiments in normal builds.
- Crash logs stay on device unless you export them.
- No browser and no sideloaded APK can promise zero traces from the system or the engine.

## What to send in a review/report
Please include:
1. Device model, Android version, and ROM.
2. Edition tested: Canover or Canover Flex.
3. Exact APK file name installed.
4. What worked.
5. What broke.
6. Steps to reproduce any problem.
7. Screenshots or screen recording if possible.

Send feedback here: https://github.com/daviddinh-vibes/Canover/issues
