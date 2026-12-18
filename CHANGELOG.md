# Changelog

## Unreleased

### Changed

- Canover (normal edition) now includes the floating action button (FAB) with tab switching, reload, tabs tray, and settings.
- Extra settings now has a "FAB bolt" toggle that swaps the floating action button icon to a minimal lightning bolt.
- Canover Flex main menu trigger now uses a "+" icon instead of the hamburger icon, so it no longer looks like the FAB.
- Canover Flex FAB and its radial menu now share the same screen coordinate space, fixing the mismatch between FAB position and menu position.
- Removed Google/Firebase/Play Services proprietary components from the build (Firebase push, Play Services Blockstore, Google Play Integrity, Play Store review/Play Core, Google OSS licenses plugin). Push and Play Store review are disabled in this build.
- Removed Google Play Services FIDO/WebAuthn (passkeys) support from GeckoView: WebAuthnTokenManager is now stubbed to return NOT_SUPPORTED, WebAuthnUtils no longer depends on com.google.android.gms.fido, and the play.services.fido dependency was dropped.
- Removed Sentry crash-reporting SDK and the unused lib-crash-sentry module, removed SENTRY_TOKEN build config, and removed the Google Play Services ads ID test dependency.

### Removed

- Removed the Play Install Referrer support from Canover and Flex: `DefaultInstallReferrerClient`, `InstallReferrerClientWrapper`, and `InstallReferrerHandlingService` are removed, and HomeActivity, DistributionTools, and the onboarding code no longer start the install referrer service.
- Removed the Gemini Nano (LLM) module (`llm-gemininano`) and its Gradle/version catalog entries.
- The build now rejects dependencies from the Install Referrer, Play Billing, Play Services, Play Core, Firebase, and ML Kit groups.
- Removed the "Use strong password" prompt from Canover and Canover Flex: the suggestion bar and its confirmation dialog no longer appear when you focus a password field on a signup form.

### Fixed

- Canover Flex on phones now uses a phone-optimised layout instead of the tablet/workspaces layout: full-width page, always-visible address bar, and panel as overlay. Devices with smallest screen width 600dp or more keep the full Flex docked layout.
- Flex phone bottom bar now fits all main actions without scrolling (Back, Forward, Reload, Bookmarks, Tabs, Workspaces, Settings, Menu each share equal width); labels use string resources.
- Default-browser onboarding card no longer appears on either edition (Canover vanilla and Canover Flex). The card was always enabled even though the app already forces it off.
- Flex on phones now opens the workspace after onboarding ends (same as later cold starts), and its phone bottom bar sits above the system navigation bar with icon and label for all eight actions fully visible (Back, Forward, Reload, Bookmarks, Tabs, Workspaces, Settings, Menu).
- Flex phone tab strip no longer sits under the status bar. The top bar and the phone side panel now stay below the status bar, so taps on the tabs reach the tabs.
- FAB tab ring: tab chips are now tappable, the drag hit area covers all wrapped rows so lower tab rows are reachable, and selecting a tab no longer also triggers a FAB menu action.
