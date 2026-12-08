# Contributing to Canover Browser

Thank you for your interest in contributing to **Canover**! Canover is an independent Android browser fork based on Mozilla Fenix / GeckoView, focused on distraction-free design, customizable themes, on-device privacy/security (App Lock PIN & encrypted local backups), and zero telemetry.

## Repository Structure

- `mobile/android/fenix` — Main Canover Android application (`:app`) and local `:glean-noop` stub
- `mobile/android/android-components` — Browser components (including stripped `:components:feature-search`)
- `LICENSE` / `mobile/android/LICENSE` — Mozilla Public License 2.0
- `PRIVACY.md` — Canover privacy disclosures
- `THIRD_PARTY_LICENSES.md` — Audited runtime dependency and branding inventory

## Prerequisites

- **JDK 25** (or `.mozbuild/jdk` configured via `JAVA_HOME`)
- **Android SDK** (`ANDROID_HOME` with API 37 / `compileSdk 37`, `minSdk 26`)
- **Python 3** (for `mach` / helper checks)

## Building Locally

```bash
cd mobile/android/fenix

# Compile unit tests & run Canover UI / variant checks
./gradlew :app:testDebugUnitTest --tests "org.mozilla.fenix.utils.CanoverUiVariantTest"

# Assemble a release APK (unsigned or signed via CANOVER_RELEASE_* env/gradle properties)
./gradlew :app:assembleRelease
```

When using a local `objdir-frontend` artifact build, Gradle resolves `geckoview` and `BuildConfig.BUILD_DATE` from the `topobjdir` build ID (for example `20261109153204`), so consecutive release builds against the same `objdir-frontend` share the same `BUILD_DATE`. To override `BUILD_DATE` cleanly, pass the exact matching GeckoView artifact timestamp via `MOZ_BUILD_DATE`.

When changing modules inside `mobile/android/android-components`, run tests from `mobile/android/android-components` directly (for example `./gradlew :components:feature-search:testDebugUnitTest`).

## Project Guardrails

1. **License Headers:** Every new `.kt`, `.java`, and `.xml` source file must carry the standard MPL-2.0 header at the top of the file.
2. **Zero Telemetry:** Do not reintroduce `org.mozilla.telemetry` (`glean`), advertising/search telemetry extensions, or analytics SDKs. `BuildConfig.TELEMETRY` must remain `false` and `releaseRuntimeClasspath` must resolve only `:glean-noop`.
3. **Trademarks:** Never add Mozilla/Firefox names, icons, or wordmark artwork. Use only Canover assets or permissive/MPL-2.0-compatible icons.
4. **Verification:** Include relevant Gradle unit tests (`compileDebugUnitTestKotlin`, targeted unit test suites, and `:app:lintVitalRelease` when touching resources/manifests).

## Issues and pull requests

- Keep contributions focused on Canover browser fixes, security, accessibility, performance, documentation, or maintenance.
- Search existing issues before opening a bug or feature request. Use the repository's issue templates and include a clear description, steps to reproduce, expected behavior, and device/Android version when relevant.
- Open a pull request against the release project's default development branch, link the related issue, summarize user-visible changes, and include relevant test results. Add screenshots for visual changes only after removing personal or browsing data.
- Do not put vulnerability details in a public issue or pull request. A monitored private reporting route must be established and listed in `SECURITY.md` before public launch.
- Never commit signing keys or passwords, API tokens, `.env` files, `local.properties`, browser profiles, logs, APKs, generated `build/` or `objdir/` output, or machine-specific configuration. Check `git status --ignored` before staging files.
