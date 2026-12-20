# Private DNS Toggle

**Version 5.0** · Android 8.0 (API 26) and newer · by Muhammad Ibrahim

One tap turns Android **Private DNS** (DNS-over-TLS) on with the profile you
chose, or off again — from the app or from a small home-screen widget. No
digging through Settings every time.

| Slate & Amber (dark) | Paper & Ink (light) |
|---|---|
| ![Slate & Amber dark theme](docs/screenshots/dark.png) | ![Paper & Ink light theme](docs/screenshots/light.png) |

> **Honest note on the images:** these are **design mockups** generated with
> Python/PIL (`docs/make_mockups.py`), not screenshots taken on a phone. They
> show the intended v5.0 layout and exact theme colours. Real device
> screenshots should replace them after on-device QA (see
> [QA_CHECKLIST.md](QA_CHECKLIST.md)).

## What it does

- **Turn ON DNS / Turn OFF DNS** buttons in the app, plus a compact,
  resizable **2×1 home-screen widget** with ON / OFF buttons.
- **Five DNS profiles** (choose in the app; the widget uses your saved choice):

  | Profile | Private DNS hostname |
  |---|---|
  | Ad Blocking (default) | `dns.adguard-dns.com` |
  | Family / Adult Blocking | `family.adguard-dns.com` |
  | Fast Web Loading | `one.one.one.one` |
  | All Tracking Blocking | `child-noads.joindns4.eu` |
  | Security / Malware Blocking | `dns.quad9.net` |

> Profile note (v5.5, 20 Dec 2026): Mullvad discontinued its public
> encrypted DNS on 2 Nov 2026, so the old Mullvad family/all hostnames
> stopped working and were replaced above (AdGuard Family and DNS4EU
> child-noads). The other three hostnames were re-verified unchanged.

- **Two ways to apply the change** (see one-time setup below):
  1. **Direct method (ADB grant, recommended)** — after a one-time computer
     command, the app writes the Private DNS setting directly. Instant, no
     Settings screens open, works the same on every brand.
  2. **Accessibility method (no computer)** — the app opens Settings and an
     accessibility service taps the exact Private DNS options for you, then
     verifies the change before going Home.
- **Two themes:** Slate & Amber (dark) and Paper & Ink (light).
- **In-app update check** on open, plus a Check Update button.
- No account, no ads, no analytics. See [PRIVACY.md](PRIVACY.md).

### Theme colours (exact)

| Role | Slate & Amber (dark) | Paper & Ink (light) |
|---|---|---|
| Background | `#1B1F23` | `#F5F1EA` |
| Surface / card | `#252A30` | `#FFFFFF` |
| Border | `#343A41` | `#DDD6C8` |
| Text | `#E8E6E1` | `#1F2328` |
| Muted text | `#9AA0A6` | `#6B6F73` |
| Accent (ON button) | `#D9972B` | `#1F5F5B` |
| Text on accent | `#1B1F23` | `#FFFFFF` |
| OFF button | `#5B6470` (text `#F2F0EB`) | `#8A8F94` (text `#FFFFFF`) |

## Install

1. Download `PrivateDnsToggle.apk`.
2. Open it on the phone. If Android asks, allow **install from this source**
   for the app you opened it from (Files, WhatsApp, browser…).
3. If Play Protect or a brand security feature (e.g. Samsung Auto Blocker)
   blocks the install, allow it there — this is a sideloaded app, not a Play
   Store app.
4. Updating: install the new APK over the old one. Same package and signing
   key, so your profile choice and setup stay. Do **not** uninstall first
   (uninstalling removes the accessibility enablement and the ADB grant).

## One-time setup

Pick **one** method. The direct method is faster and brand-independent; the
accessibility method needs no computer. You can also set up both — direct is
tried first, accessibility is the fallback.

### Method A — Direct (ADB, one time, recommended)

You need a computer with [Android platform-tools](https://developer.android.com/tools/releases/platform-tools)
(`adb`) and a USB cable (or wireless debugging).

1. On the phone: **Settings → About phone → tap Build number 7 times** to
   enable Developer options, then **Settings → Developer options → USB
   debugging → ON**.
2. Connect the phone, accept the "Allow USB debugging?" prompt.
3. Run this one command:

   ```sh
   adb shell pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS
   ```

4. Done. The grant survives reboots and app updates; it is only removed if
   you uninstall the app. No root needed.

What it allows: the app writes Android's `private_dns_mode` /
`private_dns_specifier` global settings directly — the same values the
Settings screen writes. It cannot be granted from inside the app; that is why
the one-time computer command exists.

Verify (optional):

```sh
adb shell settings get global private_dns_mode        # hostname / off / opportunistic
adb shell settings get global private_dns_specifier   # e.g. dns.adguard-dns.com
```

Manual equivalent (without the app), for reference:

```sh
adb shell settings put global private_dns_specifier dns.adguard-dns.com
adb shell settings put global private_dns_mode hostname   # ON
adb shell settings put global private_dns_mode off        # OFF
```

### Method B — Accessibility (no computer)

1. Open the app and tap **Open Accessibility Settings** (or go to
   **Settings → Accessibility → Installed apps → Private DNS Toggle**).
2. Turn it **ON** and confirm.
   - Sideloaded on Android 13+? If the toggle is greyed out ("Restricted
     setting"), first go to **Settings → Apps → Private DNS Toggle → ⋮ →
     Allow restricted settings**, then retry.
   - After an update that changes the accessibility config, Android may ask
     you to turn it OFF then ON once so the gesture capability is granted.
3. Add the widget: long-press the home screen → **Widgets → Private DNS**.

The service only acts after you tap ON/OFF: it navigates Settings using exact
labels, selects Off or the provider-hostname option, checks/writes the
hostname, taps Save, verifies the dialog closed and the summary matches, and
only then goes Home. If it cannot verify, it stays put and tells you — it
never pretends success.

## Supported devices

- **Android 8.0 (API 26) through the latest Android** — Private DNS itself
  exists from Android 9 (API 28); on API 26–27 the app installs but Android
  has no Private DNS setting to toggle. `targetSdk 35` (Android 15).
- Any brand: the direct method is brand-independent. The accessibility
  method knows the Settings label paths of Samsung, Infinix/Tecno/itel,
  Vivo/iQOO, Oppo/Realme/OnePlus, Xiaomi/Redmi/POCO, Honor/Huawei and stock
  Android, and falls back to scrolling/searching exact labels.
- No root, no VPN. This uses Android's built-in Private DNS, so it does not
  conflict with a VPN app the way a DNS-VPN would.

## Compatibility matrix (honest)

"Tested" below means confirmed working on a real phone by the developer
during the v1.x–v4.x line. **v5.0 itself has not yet been re-verified on
physical phones, and no emulator test was possible** (see note under the
table). Do not read "path known" as "tested".

| Device / family | Method | Status |
|---|---|---|
| Infinix HOT 10 | Accessibility | ✅ Tested (v1.0–v4.x, incl. "100% functional" report) |
| Samsung Galaxy S23 | Accessibility | ✅ Tested (v1.2–v4.x; dialog/bottom-sheet fixes in v2.0) |
| Infinix HOT 50 Pro+ | Accessibility | ✅ Tested (v1.3–v4.x; verified-Save fix in v1.9) |
| Infinix NOTE 50 | Accessibility | ⚠️ Settings path added in v4.0 (`Multi-Device Connection → Private DNS`); on-device confirmation not recorded |
| itel S23, Tecno Spark 20 | Accessibility | ⚠️ Label path researched (Transsion), not device-tested |
| Vivo Y100 / Y36, iQOO | Accessibility | ⚠️ Label path researched, not device-tested |
| Oppo / Realme / OnePlus | Accessibility | ⚠️ Label path researched, not device-tested |
| Xiaomi / Redmi / POCO | Accessibility | ⚠️ Label path researched, not device-tested |
| Honor / Huawei, stock Pixel/AOSP | Accessibility | ⚠️ Label path researched, not device-tested |
| Any Android 9+ phone | Direct (ADB grant) | ⚠️ Standard Android settings keys; **not yet verified on a physical phone for v5.0** — first user to run it should confirm with the `settings get` commands above |
| Android 16 (API 36) | Either | ❓ Untested — app targets API 35; expected to install and run, not verified |
| Emulator | Either | ❌ Not tested — no emulator available in the build environment (checked 20 Dec 2026: `~/tools/android-sdk` has platform-tools, build-tools 34/35 and platforms android-34/35, but **no `emulator/` package and no `system-images/`**, and no AVDs exist) |

If your phone's Settings labels differ and the accessibility method stops,
take a screenshot of the screen it stopped on and report it — exact labels
are what the navigation matches on.

## Troubleshooting

| Problem | Fix |
|---|---|
| "App isn't compatible" / won't install | Very old Android (< 8.0), a partial/corrupt download (re-download the APK), or Samsung Auto Blocker / Play Protect blocking sideloads — allow it in that feature's settings. |
| Accessibility toggle greyed out | Android 13+ restricted setting: **Settings → Apps → Private DNS Toggle → ⋮ → Allow restricted settings**, then enable accessibility. |
| Tap does nothing / asks for accessibility | Accessibility is off (an update or battery optimiser may have turned it off). Re-enable it, or set up the direct ADB method which does not need it. |
| Automation stops inside Settings | Your brand/version uses a different label. Note the exact screen text (screenshot) and report it. Meanwhile use the direct method, or set Private DNS manually in Settings. |
| It opened Settings 2–3 times | Fixed in v3.2 (single-trigger guard). Update the app; also remove and re-add an old widget. |
| Widget looks huge / "Problem loading widget" | Remove the widget and re-add it (old placed widgets keep their old size), then resize freely. Fixed layouts shipped since v1.1/v1.6. |
| DNS ON but ads still show / a site breaks | The profile is a filter list, not a guarantee: some ads are first-party, and some apps/sites break with strict blocking. Try another profile (e.g. Fast Web Loading) or turn OFF and retest. |
| "Couldn't connect" after turning ON | The chosen hostname may be unreachable on your network (some ISPs/carriers block DNS-over-TLS port 853, and captive portals need DNS OFF first). Turn OFF, join the network, then turn ON. |
| Direct method stopped working | The grant is lost on uninstall only. Re-run the `adb shell pm grant …` command. Check state with the `settings get` commands above. |
| Update check fails | It reads a small `version.json` from GitHub; no internet / GitHub blocked = no update prompt. The toggle itself works fully offline. |
| Battery optimiser kills the service | Exempt Private DNS Toggle from battery optimisation / autostart restrictions (common on Infinix/Tecno/Xiaomi). |

## Build instructions

Requirements: JDK 17, Android SDK platform 35 + build-tools 35 (platform 34 /
build-tools 34 also present in the dev environment). No third-party
dependencies; plain Java, no AndroidX.

```sh
# With Android Studio: open this folder, let it sync, Run / Build APK.
./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Notes, honestly:

- Gradle wrapper (`gradlew`) is checked in (AGP 8.5.2, see `build.gradle`).
- v5.0 release was built with `build-manual.sh`
  (`aapt2 → javac → R8 → zipalign → apksigner`) because the Gradle daemon
  could not run in the build VM; Gradle release config (R8 + shrink) is in
  `app/build.gradle` for normal machines. Either route produces the same app;
  what matters for updates is signing with the **same key** every time.
- **Never commit a keystore or signing passwords** — see `.gitignore`.
  Losing/changing the signing key means users must uninstall before
  updating (and redo setup), so back the keystore up privately.

## Privacy & licence

- [PRIVACY.md](PRIVACY.md) — short version: nothing is collected; the only
  network call is the GitHub update check; your DNS provider (AdGuard,
  DNS4EU, Cloudflare, Quad9) sees your DNS queries, as with any Private DNS.
- [LICENSE](LICENSE) — MIT, © Muhammad Ibrahim.
- [CHANGELOG.md](CHANGELOG.md) — release history.
- [QA_CHECKLIST.md](QA_CHECKLIST.md) — manual test checklist for each release.

## v5.1 debug report
If automation stops, open the app and tap **Copy debug report**, then paste it to the developer. It contains the last run log and last Settings screen structure, is copied only when you press the button, and is never sent anywhere by the app.
