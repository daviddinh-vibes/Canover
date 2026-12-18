# Canover reviewer pack

## One-sentence summary
Canover is a free, open-source, privacy-focused Android browser based on GeckoView (Firefox's browser engine). It is an independent project, not from Mozilla.

## Who it is for
People who want a Firefox-based Android browser with strong privacy defaults and no telemetry, analytics, or account.

## Current status
- Version: 1.0.0-beta.1 (beta)
- Date: 2026-12-17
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
`2d884db000e811c34096a35186ec6c97aca3d2e14a730a9b499cb06140e1fc8c`

Canover (standard), `Canover-1.0.0-beta.1-armeabi-v7a-release.apk`:
`7c6571fea4c0f35dc9e38217db1273ebac5d9c2f5bbcbf64bf66499117d20d8e`

Canover (standard), `Canover-1.0.0-beta.1-x86_64-release.apk`:
`d4bebcef64a5d5f935b01e84d1853efbf3a2039986882c696d7135cf3d4cfeb8`

Canover Flex, `Canover-Flex-1.0.0-beta.1-arm64-v8a-release.apk`:
`e360de838865a55d6b02c0dce3afd0310321e1250641459a5692ec72dc170193`

Canover Flex, `Canover-Flex-1.0.0-beta.1-armeabi-v7a-release.apk`:
`9a2d2658750414e484a16506e3c949108421a3effaf78089f5d907c379e05905`

Canover Flex, `Canover-Flex-1.0.0-beta.1-x86_64-release.apk`:
`a779fd2ae6619d4bdfba53403139a12adbd36cf8c1c3db9dacda9f23c549d2b3`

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
