# Canover Browser Privacy Policy

**Effective / Last Updated:** December 8, 2026
**Applies to:** Canover Browser (`com.canover.browser`) and Canover Flex (`com.canover.flex`), version `1.0.0-beta.1` and later

Canover is an independent, open-source Android browser fork built with a local-first, zero-telemetry architecture.

# **DISCLAIMER**
# This might be inaccurate because it was created by agents. Check the code for more info.

## 1. Telemetry & Analytics Collected by Canover: None

Canover does **not** collect, store, or transmit product telemetry, usage analytics, advertising identifiers, or search-ad referral telemetry:

- `BuildConfig.TELEMETRY` is hardcoded to `false` across release and debug builds.
- Mozilla Glean (`org.mozilla.telemetry`) has been excluded from the runtime classpath (`fenix/app/build.gradle`) and replaced at compile/runtime with an internal no-op stub (`:glean-noop`).
- Search-ad and in-content search telemetry WebExtensions (`assets/extensions/ads/adsTelemetry.js` and `assets/extensions/search/searchTelemetry.js`) have been removed. `AdsTelemetry` and `InContentTelemetry` keep their class shells for component compatibility, but their WebExtension install step and message handlers are disabled, so no ad or search telemetry is produced or sent.

## 2. Crash Reporting

- Canover crash reporting has **no upload service**. The crash reporter's service list contains only the local `CrashLogStore`, its `telemetryServices` list is empty, and the crash prompt is disabled (`Prompt.NEVER`); no Sentry, Socorro, or Glean crash service is wired. The Sentry build config was removed.
- `BuildConfig.CRASH_REPORTING` is `true` only so that on-device crash logging can be enabled; it does not enable any upload path.
- Unsent crash traces stay locally on your device (Extra settings → Crash logs, and `about:crashes`) and are not automatically uploaded.

## 3. Data Stored Locally on Your Device

By default, the following data is stored in Android app-private storage. Network features described in Section 4 can send specific data off-device when you use them:

- Tabs, tab groups, history, bookmarks, downloads metadata, and site permissions
- Browser preferences, theme/accent selections, and custom theme backgrounds (`CustomThemeStore`)
- App Lock PIN salt and verification hash (`AppPinManager`), stored locally on-device
- **Encrypted local backups (`Extra settings -> Backup and restore`)**: Backups exported via Android's Storage Access Framework are encrypted locally using `PBKDF2WithHmacSHA256` (210,000 iterations) and AES-GCM with a passphrase only you choose. Canover has no server access to your backup files or passphrase.

## 4. Network Connections Made During Browsing

When you use Canover as a web browser, network connections occur for features you invoke or engine security mechanisms:

- **Websites & Search Engines:** Requests are sent directly to the URLs you visit and the search engine you select (including search suggestions if enabled in Settings).
- **Upstream providers:** Websites, search providers, DNS resolvers, and any AI gateway/model provider you choose receive the data needed to handle your requests. These providers may log, retain, or otherwise use that data under their own privacy terms; Canover does not control their practices. Their collection can occur even though Canover itself has no analytics service or analytics server.
- **Optional AI Page Assistant (BYOK):** Disabled by default. You must enable it, grant the displayed consent, configure your own API key, and submit a prompt on a supported non-private HTTP(S) page. The app sends your prompt (up to 2,000 characters) and a bounded page snapshot to the HTTPS OpenAI-compatible gateway and model you configured. The snapshot includes the page origin, title, up to 10,000 characters of visible page text, and up to 40 supported visible controls with labels and limited metadata. Cookies and form values are not included; detectable sensitive controls are excluded, but visible page text can still contain personal or sensitive information. Review the page before submitting. The default gateway is OpenRouter's free router; it may select an upstream model provider, so the gateway's and provider's data practices apply. Your API key is stored in Android secure preferences and sent in the authorization header to your configured gateway; Canover does not provide or proxy the key or request. Changing the gateway or model clears consent and requires you to consent again.
- **Mozilla account services:** Canover does not configure Sync engines and never syncs browsing data. Signing in is only reachable through the optional IP Protection feature, whose upstream authentication flow currently requests a Firefox Sync OAuth scope alongside the IP Protection scope; that scope is requested by the upstream flow and no Sync data is stored or transmitted by Canover. If you choose an account-based feature, the authentication provider may receive the information needed to provide that feature.
- **Browser engine and component services:** Browser engine components may contact their upstream providers for functionality you use, such as safe browsing or extension updates. Canover disables its Firefox Suggest ingestion, Mozilla Remote Settings search configuration, Nimbus experiment enrollment, and telemetry uploads.

## 5. Build-Time Dependency Disclosure

Canover disables Nimbus experiments (the Nimbus SDK is replaced with `NimbusDisabled`, so no experiments endpoint is contacted), telemetry (`TELEMETRY=false`), and official Mozilla gating (`MOZILLA_OFFICIAL=false`). Google Play Services FIDO/WebAuthn (passkeys) support was removed from GeckoView: `WebAuthnTokenManager` is stubbed to return NOT_SUPPORTED, `WebAuthnUtils` no longer depends on `com.google.android.gms.fido`, and the `play.services.fido` dependency was dropped. The Sentry crash-reporting SDK and the `lib-crash-sentry` module were removed, and the `SENTRY_TOKEN` build config was removed. Google/Firebase/Play Services proprietary components (Firebase push, Play Services Blockstore, Google Play Integrity, Play Store review/Play Core, Google OSS licenses plugin) were removed; push and Play Store review are disabled. Upstream Fenix Gradle dependencies may still declare transitive `com.google.android.gms`, `com.google.firebase`, and `com.google.android.play` artifacts (documented in `THIRD_PARTY_LICENSES.md`); no Firebase or Play telemetry/Push code path is activated by Canover's default configuration. Stripping unused Play/Firebase transitive dependencies for standalone F-Droid-clean builds is tracked before a public store release.

## 6. Device Permissions

Canover only requests Android runtime permissions when you use a feature or visit a website that requires them:

- **Camera & Microphone:** Used only for websites you grant media access to (such as video calls) or QR code scanning.
- **Location:** Used only for websites you explicitly allow to access your location.
- **Notifications:** Used for download progress, media playback controls, and site notifications you enable.
- **Files / Media (Storage Access Framework):** Used when you save downloads, upload files to websites, choose a custom theme background, or export/import encrypted local backups.
- **Biometrics / Device Credentials:** Used only if you enable App Lock or autofill authentication; biometric data is handled by Android and never read by Canover.

You can revoke any permission at any time in Android system settings or per-site in Canover's site settings.

## 7. Your Controls & Data Deletion

Because Canover stores your browsing data locally on your device, you have direct control over it:

- **Private Browsing:** Tabs opened in Private Browsing do not save history, cookies, or site data after you close the private session.
- **Delete Browsing Data:** You can clear history, cookies, cache, site permissions, and downloads at any time in `Settings -> Delete browsing data` (and optionally configure automatic deletion on quit).
- **Crash Logs:** Local crash traces can be viewed or cleared in `Extra settings -> Crash logs` or `about:crashes`.
- **Complete Removal:** Clearing app data in Android Settings or uninstalling Canover removes all locally stored app-private data. (Canover Browser and Canover Flex use separate Android package IDs and do not share local storage.)

## 8. Changes to This Policy

If Canover's privacy practices change, this policy will be updated in the source repository with a new "Effective / Last Updated" date at the top of the file.

## 9. Contact & Source Transparency

Canover is open-source software licensed under the Mozilla Public License 2.0 (`LICENSE` and `mobile/android/LICENSE`). You can inspect every network permission, build flag, and stripped telemetry stub directly in the source tree:

- **Source & Issues:** `https://github.com/daviddinh-vibes/Canover`
- **Privacy & General Contact:** `daxiddinh@gmail.com`
- **Security Vulnerabilities:** See `SECURITY.md` (report privately to `daxiddinh@gmail.com`; do not open public issues for security bugs).

