# QA Checklist — Private DNS Toggle (manual, per release)

Run on real phones before calling a release verified. Record: date, tester,
APK versionCode/versionName, signing cert SHA-256, device model, Android
version, method (direct/accessibility), pass/fail per section, screenshots
of any failure screen.

> Environment note (20 Dec 2026): the build VM has **no emulator** —
> `~/tools/android-sdk` contains platform-tools (adb 37.0.1), build-tools
> 34.0.0/35.0.0 and platforms android-34/35, but no `emulator/` package, no
> `system-images/`, and no AVDs. So emulator rows below are **blocked**, not
> passed, until an emulator + system image are installed. Physical-device
> testing is the source of truth for this app anyway (OEM Settings labels).

## 0. Build / package sanity

- [ ] `aapt2 dump badging` (or Android Studio APK analyser): package
      `com.ibrahim.privatednstoggle`, expected versionCode/versionName,
      `minSdk 26`, `targetSdk 35`, no unexpected permissions, no native libs.
- [ ] Signature v2+v3 verified (`apksigner verify --verbose`); cert SHA-256
      matches previous release (same key = update installs over old version).
- [ ] APK installs as an **update** over the previous version (no uninstall),
      profile choice + accessibility enablement + ADB grant all survive.
- [ ] Fresh install on a clean device/profile also works.

## 1. First run / setup

- [ ] App opens, shows correct version, status line honestly reflects
      accessibility OFF / direct grant missing (no fake "ready").
- [ ] Accessibility: enable via in-app button; status flips to ready on return.
- [ ] Android 13+ sideload: restricted-setting flow works (Allow restricted
      settings → enable).
- [ ] Direct: `adb shell pm grant com.ibrahim.privatednstoggle
      android.permission.WRITE_SECURE_SETTINGS` succeeds; app reports direct
      method available; survives reboot.

## 2. Toggle — direct method (grant given, accessibility OFF)

- [ ] Turn ON: instant, no Settings screen opens;
      `adb shell settings get global private_dns_mode` = `hostname`,
      `private_dns_specifier` = selected profile hostname.
- [ ] Settings → Private DNS screen (opened manually) shows the same state.
- [ ] Turn OFF: mode = `off`, verified the same way.
- [ ] Each of the 5 profiles: select, Turn ON, specifier matches the table
      in README.md exactly.
- [ ] Widget ON/OFF work with the app closed / swiped from Recents.
- [ ] Rapid double-tap ON, ON+OFF together: single result, no stuck state,
      final state matches last intended tap or fails honestly.

## 3. Toggle — accessibility method (no ADB grant)

Per device (minimum: Infinix HOT 10, Samsung Galaxy S23, Infinix HOT 50
Pro+; add NOTE 50 and any newly claimed brand before claiming support):

- [ ] Turn ON from app: Settings navigates itself, provider option selected,
      correct hostname written/kept, Save tapped, dialog closes, summary
      verified, returns Home, success toast. Time it.
- [ ] Turn OFF from app: same, ends Off + Home.
- [ ] Turn ON/OFF from widget: same, exactly one Settings opening.
- [ ] Already ON → tap ON again: no keyboard pop-up, no loop, ends verified.
- [ ] Already OFF → tap OFF again: same.
- [ ] Hostname field pre-filled with a different/wrong value → ON overwrites
      with selected profile; pre-filled correct → kept.
- [ ] v5.5 hostname write: field pre-filled with another profile host,
      switch profile, Turn ON: field ends with the exact new hostname
      ONCE (never repeated/duplicated), Save tapped, dialog closes.
      Repeat for each of the 5 profiles (incl. Fast Web Loading
      `one.one.one.one` from an AdGuard-filled field).
- [ ] v5.5 profiles resolve: after Turn ON per profile, browse a site;
      Family (`family.adguard-dns.com`) and All Tracking
      (`child-noads.joindns4.eu`) must load pages (old Mullvad hosts
      were discontinued 2 Nov 2026 and must not appear anywhere).
- [ ] Keyboard covering Save after typing: keyboard hides / Save is
      tapped, dialog closes, real state verified before Home.
- [ ] Interrupt mid-run (Back / Home / incoming call): no stuck loop, next
      tap works, state is either old or new — never half-saved silently.
- [ ] Failure honesty: break it on purpose (e.g. accessibility on but
      Settings labels changed / airplane of steps) → honest toast, stays on
      screen, does NOT go Home claiming success. Deadline fires (no infinite
      tapping).

## 4. Profiles & persistence

- [ ] Dropdown shows 5 names only (no hostnames in UI), default Ad Blocking.
- [ ] Selection survives app restart, reboot, and app update.
- [ ] Widget uses the saved profile after changing it in the app.

## 5. Widget

- [ ] Add widget: default 2×1, no "Problem loading widget", ON/OFF readable.
- [ ] Resize smaller/larger both directions: layout stretches, no empty
      dead area, buttons still tappable, labels not clipped badly.
- [ ] Remove + re-add after update gets the new default size.
- [ ] Widget works after reboot (before opening the app) and after launcher
      restart.

## 6. Themes / UI

- [ ] Slate & Amber dark: colours match README table (spot-check background
      `#1B1F23`, accent `#D9972B`); text readable.
- [ ] Paper & Ink light: background `#F5F1EA`, accent `#1F5F5B`; readable in
      bright light; dropdown + status + widget follow the theme.
- [ ] Theme choice survives restart/reboot/update; switching is instant.
- [ ] Small screen / large font (display size + font size max): both buttons
      fully visible or scrollable, nothing cut off.
- [ ] Replace `docs/screenshots/*.png` mockups with real device screenshots
      once captured, and update the README honesty note.

## 7. Update flow

- [ ] Check Update with no update available: says so, no crash.
- [ ] With a newer `version.json` published: prompt → download → installer →
      update installs over old version, setup preserved.
- [ ] Offline / GitHub unreachable: graceful failure, toggle still works.

## 8. Regression / edge cases

- [ ] Captive-portal Wi-Fi: OFF lets portal load; ON after joining works.
- [ ] Network that blocks port 853: failure is visible to user (no silent
      "connected, no internet" confusion beyond Android's own warning).
- [ ] Battery optimisation / autostart restrictions (Infinix/Tecno/Xiaomi):
      service not killed, or user is told how to exempt it.
- [ ] Accessibility turned off by system/update → app status shows it and
      re-enable path works (OFF→ON once if gesture capability needs it).
- [ ] Uninstall removes app + widget cleanly; Private DNS setting itself is
      left as-is (documented behaviour — user turns it off in Settings).

## 9. Emulator (blocked until SDK has emulator + system images)

- [ ] API 26, 28, 33, 35, latest: install, launch, both themes, widget add.
- [ ] Direct method on emulator via `adb pm grant`.
- [ ] Accessibility method on AOSP Settings labels.

## Sign-off

| Device | Android | Method | Result | Tester / date |
|---|---|---|---|---|
| Infinix HOT 10 | | | ☐ pass ☐ fail | |
| Samsung Galaxy S23 | | | ☐ pass ☐ fail | |
| Infinix HOT 50 Pro+ | | | ☐ pass ☐ fail | |
| Infinix NOTE 50 | | | ☐ pass ☐ fail | |
| Emulator | | | ☐ blocked (no system images) | |

- [ ] v5.1: Turn ON/OFF from app and widget, direct and accessibility modes, Samsung One UI and other skins.
- [ ] Accessibility setting on but service not running shows turn OFF/ON message.
- [ ] BUSY shows message; Reset stuck toggle allows retry.
- [ ] Copy debug report copies log + Settings structure only on press.

- [ ] v5.2: from Automatic-selected dialog, Turn ON selects only the third
      provider-hostname option, field enables, hostname verified, Save,
      dialog closes, real mode/specifier verified, then Home. Automatic and
      Off are never tapped during Turn ON; Turn OFF selects only Off.
- [ ] v5.2: pre-filled correct hostname is not retyped; wrong hostname is
      replaced and read back.
- [ ] v5.2: failure leaves dialog open with step-specific stopped message;
      Copy debug report shows target/radio bounds and tap method per attempt.

- [ ] v5.3: Samsung One UI, Automatic selected: Turn ON selects only the
      3rd provider option, field enables, hostname verified, Save, dialog
      closes, real state verified, then Home. Repeat from app and widget,
      direct and accessibility modes; Turn OFF selects only Off.
- [ ] v5.3: unknown/other-language Settings labels still work by radio
      order; dialog title is never tapped in a loop.
- [ ] v5.3: forced failure (e.g. wrong hostname that Settings rejects)
      stops with a named step, dialog left open, no 90-second silent wait.
- [ ] v5.3: Copy debug report shows step log plus structure dump with
      bounds and window; copied only on press, never sent.
- [ ] v5.3: accessibility setting ON but service not running shows
      turn OFF/ON message; BUSY shows "A change is already running" and
      Reset stuck toggle allows retry.

- [ ] v5.4: Samsung One UI dialog with no radio nodes (clickable
      private_dns_mode_*_layout rows, Off Selected, field disabled):
      Turn ON clicks only the provider row, Selected marker flips,
      field enables, correct hostname not retyped, Save, dialog
      closes, real mode/specifier verified, then Home. App + widget.
- [ ] v5.4: Turn OFF clicks only the Off row, Save, verify, Home.
- [ ] v5.4: with mode=off but hostname retained, Turn ON does NOT
      say "already ON"; debug log shows raw mode/specifier at start.

## v6.1.0 physical-device release gate

- Install over signed v6.0.9 without uninstalling; confirm saved provider, method, theme and the **existing** home-screen widget placement survive.
- On Samsung S23 and Infinix HOT 10, test Direct and Accessibility ON/OFF/Automatic as available. Widget buttons must not open the app; check Accessibility returns home.
- Resize the original widget to its smallest and largest allowed sizes; check both themes, English/Urdu, large fonts, status, latency, refresh and taps. Test the separate compact widget.
- Check configured provider vs unapplied dropdown selection; check OFF and Automatic do not show provider latency. Test refresh, loss/change of network and a provider that cannot be reached. Results must not be attributed to a different provider or network.
- Check Settings, updates, privacy, debug report, More tools, setup, test details and provider check page.
- Record device model, Android and launcher versions, upgrade source, test results and any screenshots. **Do not merge or release while any check is failing or uncertain.**
