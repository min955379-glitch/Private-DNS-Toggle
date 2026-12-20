# Signing Key & First Release Guide (Beginner Friendly)

Older `v5.5` APKs were signed with a temporary **Android debug key**. Real apps use your own private **release keystore** (`.jks` file). Keep this file secret and **never upload it to GitHub code**.

## Step 0 — Enable the 2 GitHub Actions workflows (one time, 2 minutes)

Arena's GitHub connection is not allowed to push files inside `.github/workflows/` directly, so the ready-to-use files are saved at `docs/workflows/ci.yml` and `docs/workflows/release.yml`.

1. Open your repo on GitHub:
   https://github.com/min955379-glitch/Private-DNS-Toggle
2. Click **Add file → Create new file**.
3. Type `.github/workflows/ci.yml` in the file name box, paste the full contents of `docs/workflows/ci.yml`, and click **Commit changes... → Commit changes**.
4. Repeat for `.github/workflows/release.yml` using the full contents of `docs/workflows/release.yml`.

## Step 1 — Create your release keystore (one time only)

Open a terminal (Command Prompt / PowerShell on Windows, or Terminal on Mac/Linux) where Java JDK 17 is installed, and run:

```bash
keytool -genkeypair -v \
  -keystore private-dns-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias privatedns
```

It asks for:
- **Keystore password** (pick a strong password and save it in your password manager)
- **Your name / city / country** (e.g. Muhammad Ibrahim, Abbottabad, PK)
- **Key password** (press Enter to reuse the keystore password, or enter a separate one)

> **Important:** Back up `private-dns-release.jks` + its password in two safe private places (for example, an encrypted drive and your password manager). If you lose it, users will have to uninstall the app once again to update.

## Step 2 — Convert the `.jks` file to Base64 text

- **Linux / macOS:**
  ```bash
  base64 -w 0 private-dns-release.jks > keystore.b64.txt
  ```
  *(On macOS, remove `-w 0`: `base64 -i private-dns-release.jks | tr -d '\n' > keystore.b64.txt`)*
- **Windows PowerShell:**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("private-dns-release.jks")) | Set-Content keystore.b64.txt
  ```

Delete `keystore.b64.txt` after pasting it in Step 3.

## Step 3 — Add 4 GitHub Secrets

1. Open your repository:
   https://github.com/min955379-glitch/Private-DNS-Toggle/settings/secrets/actions
2. Click **New repository secret** four times and add:

| Secret name | Value |
|---|---|
| `KEYSTORE_BASE64` | Full single-line text from `keystore.b64.txt` |
| `KEYSTORE_PASSWORD` | Your keystore password |
| `KEY_ALIAS` | `privatedns` (or whatever alias you chose) |
| `KEY_PASSWORD` | Your key password |

## Step 4 — Publish a signed release (GitHub Actions does the rest!)

After merging this PR to `main`, create and push tag `v6.0.0`:

```bash
git checkout main
git pull
git tag v6.0.0
git push origin v6.0.0
```

Wait 2–3 minutes. Open:
https://github.com/min955379-glitch/Private-DNS-Toggle/releases

GitHub Actions (`.github/workflows/release.yml`) automatically:
- Runs all unit tests & Lint
- Builds and R8-shrinks the signed APK
- Computes `sha256` and `sizeBytes`
- Publishes `PrivateDnsToggle.apk`, `latest.json`, and `PrivateDnsToggle.apk.sha256`

## Step 5 — One-time note for v5.5 users

Because `v5.5` used the debug key and `v6.0.0` uses your new real key, Android will ask existing `v5.5` users to **uninstall `v5.5` once**, then install `v6.0.0`. Every future release (`v6.0.1`, `v6.1.0`, etc.) signed with the same `.jks` updates smoothly in place.
