# Private DNS Menu Paths by Phone Brand

_Updated: 20 December 2026 · Machine-readable copy: [`phone_settings_map.json`](../phone_settings_map.json) and `app/src/main/assets/phone_settings_map.json`_

Private DNS (DNS-over-TLS, port 853) is built into **Android 9 (API 28) and newer**. Every brand hides it in a different menu. The app uses this map to choose the best Settings intent, menu labels, manual guide, and battery-saver steps.

> **Important:** The **Direct method** (`WRITE_SECURE_SETTINGS` granted once via ADB, Shizuku, or LADB) skips these menus completely and works the same on every Android 9+ phone.

## Brand table

| Brand / Skin | Android | Menu path (English) | On-screen labels (Off / Auto / Custom / Save) | Status & known quirks |
|---|---|---|---|---|
| **Samsung Galaxy** (One UI 1–7/8) | 9–16 | Settings → Connections → More connection settings → Private DNS | Off / Automatic (recommended) / Private DNS provider hostname / Save | Verified (S23 dump, S8 guide). Exposes clickable `private_dns_mode_*_layout` rows (0 RadioButtons). Hostname box disabled until 3rd row selected. |
| **Google Pixel / Stock / Android One** | 9–16 | Settings → Network & internet → *(Advanced on 9–11)* → Private DNS | Off / Automatic / Private DNS provider hostname / Save | Verified (Google Help). `ACTION_WIRELESS_SETTINGS` opens Network & internet. |
| **Xiaomi / Redmi / POCO** (MIUI 12–14, HyperOS 1–3) | 9–16 | HyperOS: Settings → More connectivity options → Private DNS · MIUI: Settings → Connection & sharing → Private DNS | Off / Automatic / Private DNS provider hostname / Save | Verified via guides. Some regional builds hide it or reset after reboot. `pm grant` requires **USB debugging (Security settings)** ON. |
| **Oppo** (ColorOS 7–15) | 9–16 | Settings → Connection & sharing → Private DNS *(older: Other wireless connections)* | Off / Auto / **Designated Private DNS** / Save | Verified (Oppo Community / TechBone). ColorOS 6 removed Private DNS. May need **Disable permission monitoring** for `pm grant`. Aggressive battery killer. |
| **Realme** (realme UI 1–6) | 9–16 | UI 2.0+: Connection & sharing → Private DNS · UI 1.0: Other wireless connections · R/Go: Network & internet | Off / Auto / **Designated private DNS** / Save | Verified (Realme FAQ). Same battery/ADB notes as Oppo. |
| **OnePlus** (OxygenOS 9–16) | 9–16 | Connection & sharing → Private DNS *(older: Wi-Fi & network; some OOS 16: Mobile network → More settings)* | Off / Auto / Designated Private DNS or **Specified Private DNS** / Save | Verified via community guides. Path changes often across versions — Settings search is safest. |
| **Vivo / iQOO** (Funtouch OS / OriginOS) | 9–16 | More connections → Private DNS *(older: Other networks and connections)* | Off / Automatic / Private DNS provider hostname / Save | Verified via Funtouch 15 / OriginOS 6 guides. Very aggressive battery killer (Autostart + high background power). |
| **Infinix / Tecno / itel** (XOS / HiOS / itel OS) | 9–15 | More connections → Private DNS · HOT 50 Pro+: Hotspot & Connections → **Other Connection** → Private DNS · Multi-Device Connection · Network & internet | Off / Automatic / Private DNS provider hostname / Save | Infinix verified in repo v1.x–v4.x notes; Tecno/itel exact HiOS/itel OS labels **not individually verified**. Phone Master / Power Marathon kills services. |
| **Motorola** (MyUX / Hello UI) | 9–15 | Settings → Network & internet → *(Advanced on 9–11)* → Private DNS | Off / Automatic / Private DNS provider hostname / Save | Verified (Motorola Help). |
| **Nothing** (Nothing OS) | 12–16 | Settings → Network & internet → Private DNS | Standard Android labels | Community-verified. Early Phone (1)/(2) builds had mobile-data Private DNS quirks. |
| **Huawei / Honor** (EMUI / MagicOS) | 9–16 | EMUI: Settings → More connections → Private DNS · MagicOS: **not verified** (use Settings search) | Configure Private DNS / **Specified encrypted DNS service** / Save *(or Back saves on EMUI 10)* | EMUI verified via TechBone; Honor MagicOS 10 confirmed working with `WRITE_SECURE_SETTINGS` direct write. |
| **Nokia/HMD, Sony, Asus, Lenovo, ZTE** | 9–16 | Usually Network & internet → *(Advanced)* → Private DNS | Standard Android labels | **Not individually verified** per skin version. Use Direct mode or Settings search. |

## Settings Intents verified on Android 11–16

| Intent / Component | Works reliably? | Notes |
|---|---|---|
| `android.settings.PRIVATE_DNS_SETTINGS` | **No** (often missing) | Many AOSP/OEM builds (incl. Android 14–17) do **not** declare an intent filter for it. App tries it first just in case. |
| `Settings.ACTION_WIRELESS_SETTINGS` (`android.settings.WIRELESS_SETTINGS`) | **Yes** | Opens Network & internet directly on Pixel / AOSP / Android 14–16. |
| `Settings.ACTION_SETTINGS` | **Yes** | Always opens main Settings home as safe fallback. |
| `com.android.settings/.network.PrivateDnsSettingsActivity` | **No** | Not exported on most Android 12+ builds (wrapped inside `SubSettings`). |

## Settings search keywords (multi-language)

EN: `Private DNS` · UR: `نجی DNS`, `پرائیویٹ DNS` · AR: `DNS الخاص` · HI: `निजी DNS` · ZH: `私人 DNS`, `私人DNS` · BN: `প্রাইভেট DNS` · FA: `DNS خصوصی` · ID: `DNS Pribadi` · TR: `Özel DNS` · RU: `Частный DNS`, `Приватный DNS` · ES/PT: `DNS privado` · FR: `DNS privé` · DE: `Privates DNS` · JA: `プライベート DNS` · KO: `프라이빗 DNS`

## Known Android limits & problems

- **Save button disabled:** Android rejects raw IP addresses (like `1.1.1.1` or `8.8.8.8`), `https://` prefixes, `tls://`, ports, and spaces. Enter only the domain hostname (e.g. `dns.adguard-dns.com`).
- **Work profile / MDM:** Enterprise policy `DISALLOW_CONFIG_PRIVATE_DNS` disables Private DNS completely.
- **VPN / Always-on VPN:** Active VPNs override or bypass Private DNS with their own DNS servers.
- **Parental controls / Family Link:** Supervised accounts may lock or revert Private DNS to Automatic.
- **Captive portals / blocked port 853:** Hotel/airport Wi-Fi sign-in pages and restrictive ISPs break strict hostname mode. Switch to **Automatic** temporarily to sign in.
- **Android 8.0 / 8.1 (API 26–27):** Private DNS does not exist. Use Android 9+ or configure static DNS per Wi-Fi network.
- **Old `dns.adguard.com`:** Outdated (AdGuard switched to `dns.adguard-dns.com` in 2022). **Mullvad DNS** (`*.dns.mullvad.net`) was **discontinued on 2 Nov 2026**.

## Sources

- Google Android Help: https://support.google.com/android/answer/9654714?hl=en
- Google Restricted Settings Help: https://support.google.com/android/answer/12623953?hl=en
- AdGuard DNS Knowledge Base: https://kb.adguard.com/en/general/dns-providers
- Motorola Support (Android 15): https://help.motorola.com/hc/7166/15/na/en-us/T0206876562.html
- realme FAQ: https://www.realme.com/in/support/kw/doc/2084102?articleIndex=9
- TechBone guides (Xiaomi / Oppo / Huawei): https://www.techbone.net/xiaomi/smartphone/dns-server · https://www.techbone.net/oppo/smartphone/private-dns · https://www.techbone.net/huawei/smartphone/private-dns
- Don't kill my app!: https://dontkillmyapp.com/tecno · https://dontkillmyapp.com/oppo
- PROXIES.SX DoT Measurement Registry (2026-09-24): https://www.proxies.sx/dns-resolvers/dns-over-tls
- Mullvad DNS shutdown (2 Nov 2026): https://www.ghacks.net/2026/11/08/mullvad-dns-shutdown-quad9/
