# Private DNS Toggle

A small, free, ad-free Android app (plain Java, zero third-party runtime libraries) that switches your phone's **Private DNS** (encrypted DNS-over-TLS) in one tap — with **AdGuard DNS** (`dns.adguard-dns.com`) as the default.

## Download

Get the latest APK from **GitHub Releases**:
https://github.com/min955379-glitch/Private-DNS-Toggle/releases/latest

> **Upgrading from v5.5 or older?**
> Old v5.5 builds were signed with a temporary Android debug key. When v6.0 is published with a real release key, Android asks you to **uninstall the old app once**, then install v6.0. After that, every future update installs in place smoothly.

## Features (v6.0)

- **10 verified DNS providers** (AdGuard DNS default, AdGuard Family, AdGuard Non-filtering, Cloudflare Fast / Security / Family, Google Public DNS, Quad9, DNS4EU Child + NoAds, Control D Ads & Tracking) — Mullvad DNS and legacy `dns.adguard.com` are excluded.
- **Custom DNS** (NextDNS-friendly, e.g. `abc123.dns.nextdns.io`) with strict validation that blocks raw IP addresses (`1.1.1.1`), `https://`, ports, and spaces.
- **3-layer switching engine**:
  1. **Direct mode** (`WRITE_SECURE_SETTINGS`, one-time setup via PC ADB or no-PC Shizuku/LADB) — instant on any Android 9+ phone.
  2. **Smart Accessibility backup** — Settings packages only, brand-aware navigation (`phone_settings_map.json`), Settings search fallback, non-blocking hostname entry, delayed clipboard restore.
  3. **Guided manual mode** — zero permissions needed; copies the hostname automatically and shows your phone's exact menu path.
- **Turn ON, Automatic, Turn OFF, and Test my DNS** (checks active Private DNS, DNS lookup speed, port 853 reachability, and VPN status).
- **Your phone card** — detects your brand/model, menu path, ADB tip, and battery-saver keep-alive guide.
- **Safety warnings** — Android 8 or older, VPN active, work profile / MDM / parental-control lock.
- **Auto-updating self-updater** (default **ON**, toggle at bottom of screen) — checks on launch (1h cooldown) and every 12 hours via built-in `JobScheduler`, downloads direct `.apk` from GitHub Releases (`latest.json`), verifies SHA-256 and signing key, installs via `PackageInstaller` (`USER_ACTION_NOT_REQUIRED` on Android 12+), and reschedules itself after every update. *(Manual "Check for updates" button stays at the bottom too.)*
- **Home-screen widget** (`3×1`, ON / OFF buttons, 48dp touch targets).
- **Flat dark & light themes** + **English & Urdu (RTL)** + **Android 15/16 edge-to-edge** + large-font safe buttons.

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
6. Reopen the app — **Layer 1 — Direct mode: ON** appears. You can turn USB debugging back off.

### Option B: No PC (Shizuku / LADB over Wi-Fi)
1. Install Shizuku: https://github.com/RikkaApps/Shizuku/releases
2. Connect to Wi-Fi, turn on **Wireless debugging**, pair Shizuku with the 6-digit code, and start Shizuku.
3. Run in a Shizuku terminal (or LADB):
   ```
   pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS
   ```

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

Workflow templates are stored in `docs/workflows/ci.yml` and `docs/workflows/release.yml` (copy them into `.github/workflows/` on GitHub.com — see [Signing Key & Release Guide](docs/SIGNING_KEY_GUIDE.md) Step 0). Once enabled:
- Every push runs unit tests, Android Lint, and APK builds on GitHub Actions.
- Merging a version bump in `app/build.gradle` into `main` (or pushing a `v*` tag / running manually) automatically builds, signs, and publishes `PrivateDnsToggle.apk` + `latest.json` to GitHub Releases.

Local build (requires JDK 17 + Android SDK 35):
```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

## License

MIT — see [LICENSE](LICENSE).
