# Privacy Policy

**Private DNS Toggle** collects **zero personal data**.

- **No ads, no analytics, no tracking, no accounts, no telemetry servers.**
- **Local storage only**: selected DNS provider, custom hostname, theme preference, and optional last-run debug log (`dns_debug`) stay strictly inside your phone's private app storage (`allowBackup="false"` and empty Android 12+ data extraction rules).
- **Accessibility Service**: used **only** when you tap Turn ON / Automatic / Turn OFF without Direct mode. It is restricted in XML and Java to Android Settings packages only, and it never reads messages, passwords, browsers, banking apps, or any other app.
- **Clipboard**: when writing a hostname via Accessibility fallback, the previous clipboard text is saved and restored shortly after pasting. In Manual mode or when you tap Copy hostname/command/debug report, the requested text is copied only for your use.
- **Internet permission**:
  1. **Updates**: manual and automatic checks connect to GitHub Releases over HTTPS; automatic checks may run on launch or in the background.
  2. **Test my DNS**: resolves `example.com` and tests TCP port 853 reachability to the selected provider.
  3. **Latency**: when the app or widget observes a designated provider/network change or you refresh, it sends a fresh random `example.com` subdomain as a DNS-over-TLS query to the configured provider. Your provider and potentially authoritative DNS operators can see the query and network address. Results are stored locally; there is no periodic latency polling.
- **Debug report**: never uploaded anywhere. It is copied to your clipboard only when you tap **Copy debug report**.
