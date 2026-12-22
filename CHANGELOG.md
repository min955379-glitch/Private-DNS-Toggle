# Changelog

## v6.1.1 test revision (`versionCode 62`)

- Polish the two widgets with softer shapes, clearer spacing, balanced controls and a centered refresh icon in both themes. Switching behavior and existing widget components are unchanged.
- Direct and Accessibility switching were reported working by the user on the preceding test build; this widget revision still needs launcher testing.

## v6.1.0 test revision (`versionCode 61`) — pending device verification

- Add one-shot DNS-over-TLS response measurement and manual refresh to the app and existing widget.
- Add a separate compact one-button widget; retain the existing widget component and size settings.
- Move updates and utilities behind Settings, simplify test results, and update English and Urdu UI.
- Stop silently falling back from Direct to Accessibility; record and display verified switching outcomes and actionable failures. Accessibility navigation and updater behavior remain unchanged.
- Redesign the app, add a Direct setup guide including Termux wireless debugging, and improve widget layouts.
- Physical-device verification is required before release. Any later rollback must use a version code greater than 61.

## v6.0.0 (`versionCode 50`) — 2026-12-20

Full rebuild based on the v5.5 audit.

### Added
- **Brand settings map**: `phone_settings_map.json` (runtime asset) + `docs/PHONE_SETTINGS_MAP.md` covering 12 OEM groups (`samsung`, `google`, `xiaomi`, `oppo`, `realme`, `oneplus`, `vivo`, `transsion`, `motorola`, `nothing`, `huawei_honor`, `other`).
- **Custom DNS** option (NextDNS-friendly) with strict hostname validation rejecting raw IPv4/IPv6 addresses, numeric TLDs, schemes (`https://`, `tls://`), ports, paths, and spaces.
- **Automatic (`opportunistic`) mode** alongside Turn ON and Turn OFF in UI, direct engine, Accessibility service, and widget trampoline.
- **Test my DNS** diagnostics (internet status, active Private DNS server, `example.com` lookup latency, port-853 reachability, VPN check, and link to provider test page).
- **Your phone** card showing device brand/model, skin, exact menu path, ADB setup tip, and battery-saver keep-alive guide.
- **In-app Setup Wizard** for PC ADB, no-PC Shizuku/LADB, and Xiaomi/Oppo/Android 13–16 Restricted Settings notes.
- **Contextual warnings** for Android 8 or older, VPN active, and work profile / MDM / parental-control lock.
- **Urdu RTL translation** (`res/values-ur/strings.xml`) with `supportsRtl="true"`.
- **Android 15/16 edge-to-edge** `values-v35/themes.xml` and `WindowInsets` padding + `600dp` centered max-width layout.
- **GitHub Actions CI & Signed Release workflow templates** (`docs/workflows/ci.yml`, `docs/workflows/release.yml` — ready to copy into `.github/workflows/`), `docs/SIGNING_KEY_GUIDE.md`, and `docs/TESTING.md`.
- **Expanded unit tests**: `PhoneBrandMapTest`, `AccessibilitySyncTest`, `OemDialogLayoutsTest`, `HostWriteStepTest`, plus updated tests across all existing pure-Java suites.

### Fixed
- **Non-Samsung Accessibility support**: added missing `com.tecno.settings`, `com.itel.settings`, `com.lenovo.settings`, `com.zte.settings`, `com.nubia.settings`, and `settings.intelligence` packages to both `accessibility_config.xml` and `DnsAccessibilityService.SETTINGS_PACKAGES` (enforced by `AccessibilitySyncTest`).
- **Infinix HOT 50 Pro+ & OEM wording**: added `"Other Connection"`, `"Specify private DNS provider"`, `"Specified encrypted DNS service"`, plus ZH/BN/FA/DE labels and UR/ZH/BN/FA/AR/HI selected markers.
- **Settings Search fallback**: opens Settings search and enters localized Private DNS keyword when brand menu paths differ.
- **Hostname write reliability**: replaced blocking/synchronous readback with non-blocking `HostWriteLogic.StepSession` state machine and delayed clipboard restoration after `ACTION_PASTE`.
- **Dialog safety**: `DialogLogic.detect()` now uses `dp` scaling and verifies the window is actually Private DNS before matching 3 options (never taps unrelated 3-radio popups).
- **Settings launch fallback**: added `ACTION_WIRELESS_SETTINGS` and OEM `<queries>` in `AndroidManifest.xml`.
- **Updater overhaul**: switched from `.b64` on `raw.githubusercontent.com` to GitHub Releases `latest.json` + direct `.apk` streaming with HTTP `Range` resume, retries, progress bar, `org.json` parsing, HTTPS-only redirect cap, SHA-256 verification, signing-key mismatch detection, `PackageInstaller` session API (`USER_ACTION_NOT_REQUIRED` on Android 12+), `UpdateInstallReceiver`, `PackageReplacedReceiver`, `onResume()` continuation after allowing unknown sources, **Auto-update ON by default** with 1-hour launch check + 12-hour `JobScheduler` (`UpdateJobService`) background check, and automatic GitHub release trigger when `app/build.gradle` version changes on `main`.
- **UI & hygiene**: large-font safe buttons (`minHeight 48dp`, wrap height), separated `dns_debug` preferences file, removed `getIdentifier()`, fixed `UpdateFileProvider` canonical path separator check, fixed `isAccessibilityOn()` colon parsing, added 6-hour auto-update cooldown, added `GestureResultCallback` logging, removed hardcoded keystore password and committed `.apk`/`.b64` binaries from Git.

### Notes
- Upgrading from v5.5 (debug-signed) to a real release-key signed v6.0 APK requires a **one-time uninstall** of v5.5. See `docs/SIGNING_KEY_GUIDE.md`.

## v5.5 (`versionCode 45`)
- Prior Muse-built release using debug signing, `.b64` self-updater, and Samsung-tested dialog handling.
