# Private DNS Toggle

A small, free, ad-free Android app (plain Java, zero third-party runtime libraries) that switches your phone's **Private DNS** (encrypted DNS-over-TLS) in one tap — with **AdGuard DNS** (`dns.adguard-dns.com`) as the default.

## Download

Get the latest APK from **GitHub Releases**:
https://github.com/min955379-glitch/Private-DNS-Toggle/releases/latest

> **Upgrading from v5.5 or older?**
> Old v5.5 builds were signed with a temporary Android debug key. When v6.0 is published with a real release key, Android asks you to **uninstall the old app once**, then install v6.0. After that, every future update installs in place smoothly.

## Features (v6.1)

- Five name-only provider choices: Ad Blocking, Family / Adult Blocking, Fast Web Loading, All Tracking Blocking, and Security / Malware Blocking. A choice is applied only when ON is tapped; no filter can guarantee blocking everything.
- Direct, Accessibility and guided manual switching, with ON, Automatic and OFF. Direct requires `WRITE_SECURE_SETTINGS`; failures are reported and never silently fall back to Accessibility. Settings shows permission, service connection and the last verified switch result per method. Existing permissions and provider selections remain in place when upgrading.
- The screen and original resizable widget show the configured provider and a DNS-over-TLS response measurement. The original widget retains its component and size; a separate compact one-button widget is also available.
- **Refresh** starts a one-shot measurement, with no periodic widget polling. Green is 0–100 ms, yellow 101–200 ms and red above 200 ms or no result. OFF and Automatic do not show provider latency.
- **Test my DNS**, the provider check page, setup guide, updates, privacy and tools remain available. Updates, privacy, debug report and More tools are under the settings gear.
- Light/dark themes and English/Urdu (RTL).

### How latency is measured

For an active designated provider, the app resolves its hostname, opens a certificate-verified TLS connection to port 853, and sends a DNS A query for a fresh random subdomain of `example.com`. The displayed time measures the query and complete response **after** TLS has connected, not DNS bootstrap or TLS setup. A valid NXDOMAIN is a response. The random name avoids an exact cached answer, but resolver caching of other data and network conditions can still affect the result. Your chosen resolver and, potentially, authoritative DNS infrastructure can observe this query and your network address. Probes run when the app or widget observes a change and on refresh; they do not run periodically. Android may delay background jobs. A failed bootstrap, connection, TLS verification, query, or response appears as no result; it does not identify the cause. A widget may show its last measurement until the next update or refresh, particularly after changes outside the app.

## Quick Setup (Direct mode — recommended)

### Option A: With a PC (USB cable)
1. Phone: **Settings → About phone → Build number** (tap 7 times).
2. Phone: **Settings → Developer options → USB debugging** → ON.
3. PC: Download Android Platform-Tools: https://developer.android.com/tools/releases/platform-tools
4. Plug in your phone, unlock it, and tap **Allow** on the phone popup.
5. Run in terminal inside the `platform-tools` folder:
   ```
   adb shell pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS
   ```
6. Reopen the app, select **Direct** under Switching method, and verify that switching works. You can turn USB debugging back off.

### Option B: No PC (Shizuku / LADB over Wi-Fi)
1. Install Shizuku: https://github.com/RikkaApps/Shizuku/releases
2. Connect to Wi-Fi, turn on **Wireless debugging**, pair Shizuku with the 6-digit code, and start Shizuku.
3. Run in a Shizuku terminal (or LADB):
   ```
   pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS
   ```

### Option C: Termux wireless debugging (Android 11+)
Install Termux from a trusted source and run `pkg install android-tools`. On the phone, enable Developer options and Wireless debugging. Use `adb pair` with the address and **pairing** port shown under Pair device with pairing code, then `adb connect` using the separate address and **connection** port on the Wireless debugging screen. Run the `adb shell pm grant …` command shown in the app’s Direct setup guide, which uses the installed package name. Return to the app to verify permission. Wireless debugging may be limited by the phone or network.

> **Xiaomi / Redmi / POCO:** Also enable **USB debugging (Security settings)** in Developer options.
> **Oppo / realme / OnePlus:** If permission grant fails, enable **Disable permission monitoring** in Developer options.
> **Android 13–16 sideload Accessibility:** Open **App Info → ⋮ (top right) → Allow restricted settings**.

## Honest Android Limits

- Android 8 and older do not have Private DNS (requires Android 9+).
- Active VPN apps usually override Private DNS while connected.
- Work profiles, school/company IT policies, or parental controls can lock Private DNS.
- Android may still ask for a tap during self-updates on the first install or if your phone manufacturer restricts background installs.

## Docs

- [Phone Settings Map](docs/PHONE_SETTINGS_MAP.md) (`phone_settings_map.json`)
- [Testing Checklist](docs/TESTING.md)
- [Signing Key & Release Guide](docs/SIGNING_KEY_GUIDE.md)
- [Privacy Policy](PRIVACY.md)
- [Changelog](CHANGELOG.md)

## Build & CI

The active GitHub Actions workflows are in `.github/workflows/`:
- Every push runs unit tests, Android Lint, and APK builds on GitHub Actions.
- Merging a version bump in `app/build.gradle` into `main` (or pushing a `v*` tag / running manually) automatically builds, signs, and publishes `PrivateDnsToggle.apk` + `latest.json` to GitHub Releases.

Local build (requires JDK 17 + Android SDK 35):
```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

## License

MIT — see [LICENSE](LICENSE).
