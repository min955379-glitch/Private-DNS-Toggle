# Changelog

All notable changes to Private DNS Toggle. Dates are the build/release dates
recorded during development (all v1.x–v4.x work happened on 20 Dec 2026).

## 5.2 — 20 Dec 2026

- Fix Turn ON stuck with "Automatic (recommended)" selected and the hostname
  field greyed out. Root causes in v5.1: checked-state used the nearest
  radio in a multi-radio subtree (could read Automatic's checked state as
  the provider's), tapping used the first checkable in the parent subtree,
  option scoring preferred the lowest duplicate match (could pick the
  hostname field), and click-climbing could reach the dialog container.
- Now: exact-label options (all supported languages) associated with their
  own radio structurally (single-radio row) or by row-band assignment;
  ambiguity stops without tapping. Turn ON selects only "Private DNS
  provider hostname", never Automatic/Off (hard guard); retries in order
  radio click → row click → parent click → radio gesture → row gesture →
  label gesture, re-reading the screen before each. Hostname field is used
  only after the provider radio is verified checked and the field enabled;
  correct hostname is not retyped. Save only after verification; Home only
  after dialog closed + real `private_dns_mode`/`private_dns_specifier`
  verified. Failures name the step and leave the dialog open; if a wrong
  option becomes checked, automation stops and says so.
- Option-selection unit tests added (`OptionSelectionTest`).

## 5.1 — 20 Dec 2026

- Fix Samsung/generic Turn ON regression: nearest-radio checked detection, radio/row tap, robust hostname typing (focus, SET_TEXT, clipboard paste fallback, read-back, hint handling), keyboard-hidden Save handling.
- Real accessibility running flag, no silent BUSY, reset stuck toggle, specific stopped reasons, Copy debug report (local only).
- PRIVACY.md corrected: app never taps Install.

## 5.0 — 20 Dec 2026

- **Direct method (ADB):** one-time
  `adb shell pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS`
  lets the app write Android's Private DNS setting directly — instant, no
  Settings screens, brand-independent. Accessibility method remains as the
  no-computer fallback.
- **New themes:** Slate & Amber (dark) and Paper & Ink (light), replacing the
  old navy/blue look. Exact colours are tabled in README.md; design mockups
  in `docs/screenshots/` (mockups, not device screenshots).
- **Docs/QA:** rewritten README (install, both setup methods, honest
  compatibility matrix, troubleshooting, build instructions), PRIVACY.md,
  MIT LICENSE, .gitignore (keystore/secrets/build output), QA_CHECKLIST.md.
- **Honesty note:** v5.0 had not been re-verified on physical phones at the
  time these docs were written, and no emulator was available in the build
  environment (no emulator package or system images in the SDK). See the
  compatibility matrix in README.md and run QA_CHECKLIST.md before calling
  this release verified.

## Prior releases (summary)

### 4.1 — update-repo move prepared
Updater checks the new `Private-DNS-Toggle` repo first, falls back to the
DailyMB repo folder, so auto-update never breaks during the move.

### 4.0 — DNS profiles, NOTE 50, auto-update
Five-profile dropdown in the app (Ad Blocking default, Family / Adult
Blocking, Fast Web Loading, All Tracking Blocking, Security / Malware
Blocking; hostnames hidden in UI, saved choice used by app + widget).
Infinix NOTE 50 path added. Pakistan-common brand label paths researched.
In-app auto-update (check on open + button, downloads APK, opens installer).

### 3.2 — single trigger
One tap = one Settings launch: duplicate triggers ignored while a toggle is
active, Private DNS row tap cooldown while the dialog opens. Fixes Settings
opening 2–3 times per tap.

### 3.1 — recents cleanup removed
Removed the Recents card-dismiss feature added in 2.1; after verified Save
the app simply goes Home.

### 3.0 — rebuilt simple
Accessibility service rewritten small and simple (~200 lines): one step every
350 ms, verified Save before Home, 45 s cap, honest toast on failure. Same
package/signature, installs as a direct update. (Samsung install failure
traced to download/Auto Blocker, not a signature change.)

### 2.1 — recents cleanup + wider compatibility
Best-effort Recents cleanup after a toggle (removed again in 3.1). Label
paths added for itel/Tecno, Vivo, Oppo/Realme/OnePlus, Xiaomi/Redmi/POCO.

### 2.0 — dialog-stuck fix, full audit
Scans all accessibility windows (Samsung bottom sheet / HOT 10 dialog),
full-tree exact-label search, click escalation (ACTION_CLICK → gesture taps),
checked-state detection, generation token per press, 15 s deadline with
honest toast. Added `canPerformGestures` (toggle accessibility OFF→ON once
after updating).

### 1.9 — verified Save before Home
Polls until the target option is checked, hostname verified, Save tapped
until the dialog is confirmed closed, summary re-checked, one redo on
mismatch. Home + success toast only after verification.

### 1.8 — Network & Internet stuck fix
Removed the wireless-settings intent that stranded automation; safety net
handles that screen (scroll / Advanced / Back) instead of getting stuck.

### 1.7 — speed
Direct Private DNS settings intent when the phone resolves it, delays cut
throughout. (Partly rebalanced in 1.9/3.0 in favour of correctness.)

### 1.6 — tiny 2×1 widget
Compact pill widget, about two app-icons wide, resizable in both directions,
no empty area.

### 1.5 — compact widget
Widget height/padding reduced; remove-and-re-add note for already-placed
widgets.

### 1.4 — install fix (Samsung S23 / HOT 50 Pro+)
Explicit `minSdk 26 / targetSdk 35`; without them new Android versions
refused the APK as incompatible.

### 1.3 — Infinix HOT 50 Pro+ support
`Hotspot & Connections → Other Connection → Private DNS` path; existing
AdGuard hostname preserved.

### 1.2 — Samsung Galaxy S23 support
`Connections → More connection settings → Private DNS` path, exact-label
matching, screen-driven navigation.

### 1.1 — widget fix + redesign
Removed unsupported `<Space>` view ("Problem loading widget"), scrollable
compact main screen.

### 1.0 — first release
Infinix HOT 10: app + widget, two buttons, accessibility automation toggling
Private DNS between Off and the AdGuard hostname.
