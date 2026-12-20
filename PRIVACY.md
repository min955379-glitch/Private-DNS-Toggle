# Privacy Policy

**Private DNS Toggle** collects **zero personal data**.

- **No ads, no analytics, no tracking, no accounts, no telemetry servers.**
- **Local storage only**: selected DNS provider, custom hostname, theme preference, and optional last-run debug log (`dns_debug`) stay strictly inside your phone's private app storage (`allowBackup="false"` and empty Android 12+ data extraction rules).
- **Accessibility Service**: used **only** when you tap Turn ON / Automatic / Turn OFF without Direct mode. It is restricted in XML and Java to Android Settings packages only, and it never reads messages, passwords, browsers, banking apps, or any other app.
- **Clipboard**: when writing a hostname via Accessibility fallback, the previous clipboard text is saved and restored shortly after pasting. In Manual mode or when you tap Copy hostname/command/debug report, the requested text is copied only for your use.
- **Internet permission**: used in only two user-initiated situations (plus a cooldown-limited update check when opening the app):
  1. **Check for updates**: connects over HTTPS to `github.com` (`min955379-glitch/Private-DNS-Toggle/releases/latest/download/latest.json` and the `.apk` release asset).
  2. **Test my DNS**: resolves `example.com` and tests TCP port 853 reachability to your selected DNS provider.
- **Debug report**: never uploaded anywhere. It is copied to your clipboard only when you tap **Copy debug report**.
