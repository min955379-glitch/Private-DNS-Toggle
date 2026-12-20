# Testing Guide (`v6.0`)

## 1. Automated Checks (GitHub Actions CI)

The sandbox that built this code does not have JDK, Android SDK, or an emulator, so **every real compile, unit test, and Lint check runs on GitHub Actions** once `docs/workflows/ci.yml` is copied to `.github/workflows/ci.yml` (see `docs/SIGNING_KEY_GUIDE.md` Step 0):

1. `diff -u phone_settings_map.json app/src/main/assets/phone_settings_map.json` — prevents brand-map drift.
2. `./gradlew testDebugUnitTest` — runs all 13 JUnit suites:
   - `DnsProfilesTest` (10 providers, AdGuard default, IP/scheme/port rejection, NextDNS)
   - `DnsStateTest` (`OFF`, `AUTOMATIC`, `HOSTNAME`, missing default)
   - `PhoneBrandMapTest` (real JSON parse, 12 brand groups, RTL search keywords)
   - `SettingsLabelsTest` (`Other Connection`, OEM phrasing, ZH/BN/FA/DE/UR, `data_saver` guard)
   - `OptionSelectionTest` (`ON` / `AUTOMATIC` / `OFF` safety)
   - `DialogLogicTest` (Samsung dump fixture, row/radio modes, keyboard/Save logic)
   - `OemDialogLayoutsTest` (Infinix high-DPI, unrelated 3-radio rejection, Urdu markers)
   - `HostWriteLogicTest` & `HostWriteStepTest` (sync + non-blocking step machine)
   - `AccessibilitySyncTest` (XML ↔ Java ↔ Manifest package sync)
   - `UpdateLogicTest` (`org.json`, HTTPS-only, rejects `.b64`, streaming SHA-256)
   - `ThemePaletteTest` (`colors.xml` ↔ Java constants)
   - `DebugLogTest`
3. `./gradlew lintDebug` — fails on Android API, RTL, resource, or manifest errors.
4. `./gradlew assembleDebug assembleRelease` — verifies R8 minification & resource shrinking.

## 2. Manual Real-Phone Test Checklist

Test at least one phone per group before tagging a public release:

| Check | Expected result |
|---|---|
| Fresh install on Android 9–16 | Opens cleanly; no text clipped under status/nav bars on Android 15/16. |
| Android 8 / 8.1 device | Shows red banner: needs Android 9+. |
| Dark / Light toggle | Switches theme immediately, updates widget, does **not** trigger GitHub update spam. |
| Large font (Settings → Display → Font size max) | All buttons wrap text cleanly; nothing clipped vertically. |
| Urdu phone language (`ur-PK`) | UI flips RTL cleanly; all buttons & provider names readable. |
| Custom DNS input | Rejects `1.1.1.1`, `https://dns.google`, `dns.google:853`; accepts `abc123.dns.nextdns.io`. |
| Layer 1 (PC ADB grant) | Turn ON → `dns.adguard-dns.com`, Automatic → `opportunistic`, Turn OFF → `off` in 1 tap. |
| Layer 1 (No-PC Shizuku / LADB) | Same command works without a PC. |
| Layer 2 (Accessibility, no Direct grant) | Opens Settings, finds Private DNS (or uses Search fallback), selects option, types hostname once, taps Save. |
| Layer 2 safety | Unrelated 3-radio Settings popup is never tapped. |
| Layer 3 (no Direct, no Accessibility) | Copies hostname, displays exact brand path, opens Settings. |
| VPN active | Shows orange warning banner & short toast. |
| Test my DNS | Shows internet, active Private DNS server, lookup ms, port 853 result, VPN status. |
| Home-screen widget (`3×1`) | Shows real state; ON/OFF buttons trigger toggle cleanly. |
| Updater check (bottom button) | Checks `latest.json`, downloads `.apk` with progress bar, verifies SHA-256 & signing key, opens PackageInstaller. |
| Auto-update switch (default ON) | Schedules 12h `UpdateJobService` job; checks on launch (1h cooldown), auto-downloads & invokes PackageInstaller (or defers cleanly to `onResume()` if closed), and reschedules itself after `MY_PACKAGE_REPLACED`. |
| First update from v5.5 debug-signed APK | Shows clear "One-time reinstall needed" message instead of cryptic system error. |

## 3. OEMs to Confirm Manually
- Samsung One UI (Android 13–16)
- Infinix XOS / TECNO HiOS / itel OS (`Other Connection` & `Designated Private DNS`)
- Xiaomi / Redmi / POCO (MIUI / HyperOS + `USB debugging (Security settings)`)
- Oppo / realme / OnePlus (ColorOS / realme UI / OxygenOS + `Disable permission monitoring`)
- Google Pixel (Android 14–16)
- vivo / iQOO (Funtouch OS / OriginOS)
