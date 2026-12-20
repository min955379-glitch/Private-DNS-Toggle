# Privacy Policy — Private DNS Toggle

_Last updated: 20 December 2026 (v5.3)_

Short version: **this app collects nothing.** No account, no ads, no
analytics, no tracking, no data sent to the developer.

## What the app stores (on your phone only)

In the app's private storage, never uploaded:

- Your chosen DNS profile.
- Your theme choice.
- Short-lived internal state for a toggle in progress (e.g. "turning ON",
  timestamps used to ignore duplicate taps).

Uninstalling the app deletes all of it. Android backup is disabled for this
app (`allowBackup=false`).

## Network use

- **Update check only.** On open (and when you tap Check Update) the app
  fetches a small `version.json` from GitHub
  (`raw.githubusercontent.com`) and, if you accept an update, downloads the
  new APK from GitHub. As with any web request, GitHub sees your IP address
  and standard request headers. Nothing else is sent.
- The DNS toggle itself works fully offline.

## Accessibility service

If you enable it, the accessibility service exists for one job: after **you**
tap Turn ON/OFF, it taps the Private DNS options inside the Settings app
for you. It works only inside Settings. The app never taps Install or
Update in the system installer; when an update is downloaded, you press
Install yourself. The service does not read your messages, passwords, or
other apps' content, and it sends nothing anywhere. The in-app
**Copy debug report** button copies the last run's step log and the last
Settings screen structure (text, view ID, class, checkable/checked,
editable, clickable, bounds, window) to your clipboard only when you
press it; it is never sent anywhere by the app. You can disable the
service at any time in Settings → Accessibility, and the direct (ADB)
method works without it.

## Direct method (ADB grant)

If you run the one-time `pm grant … WRITE_SECURE_SETTINGS` command, the app
can write Android's Private DNS settings directly. It uses that permission
only for the Private DNS mode/hostname values when you tap ON/OFF.

## Your DNS provider sees your DNS queries

Turning Private DNS ON sends your DNS lookups, encrypted (DNS-over-TLS), to
the provider you selected — AdGuard, Mullvad, Cloudflare (`one.one.one.one`)
or Quad9, depending on the profile. That provider can see the domain names
your phone looks up, under **their** privacy policies, which you should read
if this matters to you. This is true of any Private DNS use, with or without
this app. Turning Private DNS OFF returns lookups to your network's default
resolver (usually your ISP/carrier or router).

## Contact

Questions: open an issue on the project repository, or contact the developer,
Muhammad Ibrahim.
