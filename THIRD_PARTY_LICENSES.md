# Third-Party Dependency, License, and Brand Asset Audit

Audited against `./gradlew :app:writeRuntimeDependenciesRelease` (`release-runtime-dependencies.json`, version `1.0.0-beta.1`, **295 runtime components**) on November 15, 2026.

## 1. Root License & MPL-2.0 Compliance

- **Project License:** Mozilla Public License 2.0 (`LICENSE` points to `mobile/android/LICENSE`).
- **Telemetry Exclusion:** Zero `org.mozilla.telemetry` / Glean artifacts appear in `releaseRuntimeClasspath`. All runtime Glean references resolve exclusively to `:glean-noop`.
- **New / Fork-Added Source Files:** New Kotlin sources created for Canover (`mobile/android/fenix/glean-noop/src/main/kotlin/...`, `settings/backup/*.kt`, `CanoverUiVariantTest.kt`, and UI/theme files) carry standard MPL-2.0 file headers.
- **In-App Open-Source Libraries Notice:** `AboutLibrariesFragment` reads `res/raw/third_party_licenses` (`com.google.android.gms.oss-licenses-plugin` is currently only applied in `mobile/android/fenix/app/build.gradle` when `MOZILLA_OFFICIAL` is true). Until a FOSS license generator runs for Canover's non-`MOZILLA_OFFICIAL` release builds, this document serves as the full dependency license inventory.

## 2. Runtime Dependency License Summary (`295` Components)

| License / Category | Count | Notable Groups / Artifacts | Notes |
|---|---:|---|---|
| **Apache-2.0** (POM strings: `The Apache Software License, Version 2.0`, `Apache-2.0`, `The Apache License, Version 2.0`, `Apache 2.0`, `Apache License Version 2.0`, `Apache License, Version 2.0`) | 245 | `androidx.*`, `org.jetbrains.kotlin*`, `com.google.android.material:material:1.14.0`, `com.google.firebase:firebase-*` (open-source Firebase Android SDKs), `com.google.android.datatransport:*`, `com.airbnb.android:lottie*`, `com.caverock:androidsvg-aar:1.4`, `com.squareup.okio:*`, `org.yaml:snakeyaml:2.2` | Permissive OSS, compatible with MPL-2.0 |
| **MPL-2.0** (+ bundled NSPR/NSS/ece notices) | 23 | 21× `org.mozilla.appservices.nightly:*:162.20261107050257`, `full-megazord:162.20261107050257`, `org.mozilla.geckoview:geckoview-default-omni:162.0.20261109153204-SNAPSHOT` | Core Gecko / Application Services under MPL-2.0 |
| **MIT** (`MIT`, `MIT License`, `The MIT License`) | 4 | `io.sentry:sentry:8.63.0`, `io.sentry:sentry-android-core:8.63.0`, `com.abovevacant:epitaph:0.2.0`, `org.jsoup:jsoup:1.24.1` | Permissive OSS (`CRASH_REPORTING=false`, `SENTRY_TOKEN=null`) |
| **BSD-3-Clause** | 2 | `androidx.datastore:datastore-preferences-external-protobuf:1.3.0`, `androidx.glance:glance-appwidget-external-protobuf:1.2.0` | Permissive OSS |
| **LGPL-2.1-or-later / Apache-2.0** (dual) | 1 | `net.java.dev.jna:jna:5.18.1` | Dual-licensed |
| **Missing `<license>` tag in POM** | 5 | `com.google.guava:guava:33.3.1-android`, `failureaccess:1.0.2`, `listenablefuture:9999.0-empty-to-avoid-conflict-with-guava`, `com.google.protobuf:protobuf-javalite:4.36.1`, `com.google.zxing:core:3.5.4` | Upstream projects under Apache-2.0 (`guava`, `zxing`) and BSD-3-Clause (`protobuf`) |
| **Proprietary Google Play / Android SDK Terms** | 15 | **11× Android SDK License:** `com.android.installreferrer:installreferrer:2.2`, `com.google.android.gms:play-services-{ads-identifier,auth-blockstore,base,basement,cloud-messaging,fido,stats,tasks}`, `com.google.firebase:firebase-{iid-interop,measurement-connector}`<br>**3× Play Core SDK ToS:** `com.google.android.play:{core-common,review,review-ktx}`<br>**1× Play Integrity API ToS:** `com.google.android.play:integrity:1.6.0` | Retained transitively from upstream Fenix dependencies. **Action required before F-Droid / pure-FOSS distribution:** strip these `gms` / `play` / `firebase` runtime dependencies via a FOSS flavor or Gradle exclusions. |

## 3. Branding & Trademark Asset Audit

- **Mozilla / Firefox Trademark Exclusion:** Upstream `Firefox` / `Fenix` binary launcher icons (`src/{release,beta,nightly,debug}/res/mipmap-*/ic_launcher*.{webp,png}`), upstream wordmarks (`src/{release,beta,nightly}/res/drawable-*/ic_wordmark_*`, `ic_logo_wordmark_*`), and `fenix_search_widget.webp` have been removed from `mobile/android/fenix/app/src/`. `search_widget_info.xml` now previews `@drawable/ic_canover_icon`.
- **Canover Artwork (`mobile/android/fenix/app/src/main/res/`):**
  - Adaptive launcher icons (`mipmap-anydpi/ic_launcher*.xml` covering `minSdk 26`..`targetSdk 37`) use `drawable/ic_canover_icon`, `drawable/ic_launcher_foreground`, `drawable/ic_canover_monochrome`, and alternate icons (`ic_canover_cozy`, `ic_canover_gamer`, `ic_canover_kawaii_mint`, `ic_canover_kawaii_pink`).
  - `drawable/ic_canover_art.xml` provides the custom Canover vector brand mark.
  - `mobile/android/fenix/app/src/main/res/font/hedvig_letters_serif.ttf` is Hedvig Letters Serif, copyright 2023 The Hedvig Letters Project Authors. Its [upstream source](https://github.com/KanonFoundry/HedvigLetters) distributes it under the SIL Open Font License 1.1. The license text is included in the source inventory and packaged in the APK at `mobile/android/fenix/app/src/main/assets/licenses/HedvigLetters-OFL.txt`.
  - GeckoView also bundles upstream `TwemojiMozilla.ttf` under its MPL-2.0 / CC-BY-4.0 / Apache-2.0 asset notices.

## 4. Canover Artwork Provenance

The following first-party app images are present in the release source. The owner believes their provenance may be documented in Mozilla's `THIRD_PARTY_LICENSES.md` and that an agent added them, but cannot identify the specific agent or confirm the original asset sources or redistribution grants. This inventory is not complete for public release:

- `mobile/android/fenix/app/src/main/res/drawable-nodpi/ic_canover_about.png`
- `mobile/android/fenix/app/src/main/res/drawable-nodpi/ic_canover_cozy.png`
- `mobile/android/fenix/app/src/main/res/drawable-nodpi/ic_canover_gamer.png`
- `mobile/android/fenix/app/src/main/res/drawable-nodpi/ic_canover_icon.png`
- `mobile/android/fenix/app/src/main/res/drawable-nodpi/ic_canover_kawaii_mint.png`
- `mobile/android/fenix/app/src/main/res/drawable-nodpi/ic_canover_kawaii_pink.png`
