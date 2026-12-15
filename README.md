# Canover for Android

Canover is a privacy-focused Android browser and an open-source Firefox alternative. It is built on Mozilla's Gecko engine (GeckoView). Canover has no telemetry, no analytics, and no account sign-in.

Canover is an independent project. It is not affiliated with or endorsed by Mozilla.

This repository builds two editions:

- **Canover** (`flagship`) — package ID `com.canover.browser`.
- **Canover Flex** (`flex`) — package ID `com.canover.flex`, with workspaces and split-pane browsing.

The Android project currently has a minimum SDK of API 26 and targets API 37. APK splits are configured for `armeabi-v7a`, `arm64-v8a`, and `x86_64`; universal APK generation depends on the build configuration. Confirm actual outputs for each release before distributing them.

## Build and test

Builds require JDK 25, Android SDK API 37, a local `.mozconfig`, and matching GeckoView artifacts in `objdir-frontend/gradle/maven`. Those generated files are not tracked. A verified clean-checkout procedure for recreating them is still pending, so the commands below apply only to a checkout with its Mozilla Android build environment configured. See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution requirements.

From the repository root:

```bash
./mach bootstrap
source ./env.sh
cd mobile/android/fenix
./gradlew :app:testFlagshipDebugUnitTest
./gradlew :app:testFlexDebugUnitTest
./gradlew :app:assembleFlagshipRelease
./gradlew :app:assembleFlexRelease
```

With the configured `objdir-frontend`, APK outputs are written under `objdir-frontend/gradle/build/mobile/android/fenix/app/outputs/apk/`. Object-directory paths can differ by local configuration. Release signing must use a private keystore and local signing properties; never commit either.

## Project information

- Website: https://daviddinh-vibes.github.io/Canover/
- [Download releases](https://github.com/daviddinh-vibes/Canover/releases)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)
- [Privacy](PRIVACY.md)
- [Third-party license inventory](THIRD_PARTY_LICENSES.md)
- [Mozilla Public License 2.0](mobile/android/LICENSE)
