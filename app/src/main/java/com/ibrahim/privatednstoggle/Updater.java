package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Base64;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** In-app updater (v5.0):
 *  - One official HTTPS version.json source only.
 *  - The APK is shipped base64-encoded (.b64); after decoding, its
 *    SHA-256 must match version.json or the file is discarded.
 *  - Shows the changelog before downloading, and the user presses
 *    Install themselves. Nothing is auto-tapped.
 *  - Friendly, specific error messages. */
public final class Updater {
    private Updater() {}

    static final String VERSION_URL =
            "https://raw.githubusercontent.com/min955379-glitch/"
            + "Private-DNS-Toggle/main/version.json";

    private static boolean checking = false;

    public static int currentVersionCode(Activity a) {
        try {
            PackageInfo info = a.getPackageManager()
                    .getPackageInfo(a.getPackageName(), 0);
            return (int) (Build.VERSION.SDK_INT >= 28
                    ? info.getLongVersionCode() : info.versionCode);
        } catch (Exception e) {
            return 0;
        }
    }

    public static String currentVersionName(Activity a) {
        try {
            PackageInfo info = a.getPackageManager()
                    .getPackageInfo(a.getPackageName(), 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (Exception e) {
            return "";
        }
    }

    public static void check(Activity a, boolean manual) {
        if (checking) return;
        checking = true;
        if (manual) {
            Toast.makeText(a, R.string.checking_update,
                    Toast.LENGTH_SHORT).show();
        }
        new Thread(() -> {
            try {
                String json = new String(fetch(VERSION_URL),
                        StandardCharsets.UTF_8);
                UpdateLogic.VersionInfo info =
                        UpdateLogic.parseVersionJson(json);
                if (info == null) {
                    if (manual) showError(a, R.string.update_error_data);
                    return;
                }
                if (!UpdateLogic.isNewer(info.versionCode,
                        currentVersionCode(a))) {
                    if (manual) {
                        a.runOnUiThread(() -> Toast.makeText(a,
                                a.getString(R.string.up_to_date,
                                        currentVersionName(a)),
                                Toast.LENGTH_LONG).show());
                    }
                    return;
                }
                a.runOnUiThread(() -> showUpdateDialog(a, info));
            } catch (IOException e) {
                if (manual) showError(a, R.string.update_error_network);
            } catch (Exception e) {
                if (manual) showError(a, R.string.update_error_server);
            } finally {
                checking = false;
            }
        }).start();
    }

    private static void showUpdateDialog(Activity a,
                                         UpdateLogic.VersionInfo info) {
        if (a.isFinishing()) return;
        String changelog = info.changelog.trim().isEmpty()
                ? a.getString(R.string.update_no_changelog)
                : info.changelog.trim();
        new AlertDialog.Builder(a)
                .setTitle(R.string.update_available_title)
                .setMessage(a.getString(R.string.update_available_message,
                        info.versionName, changelog))
                .setPositiveButton(R.string.update_download,
                        (d, w) -> download(a, info))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private static void download(Activity a, UpdateLogic.VersionInfo info) {
        Toast.makeText(a, R.string.update_downloading,
                Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                String b64 = new String(fetch(info.apkUrl),
                        StandardCharsets.UTF_8).replaceAll("\\s", "");
                byte[] apk = Base64.decode(b64, Base64.DEFAULT);
                if (!UpdateLogic.verifySha256(apk, info.sha256)) {
                    showError(a, R.string.update_error_checksum);
                    return;
                }
                File dir = new File(a.getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, UpdateFileProvider.APK_NAME);
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(apk);
                }
                a.runOnUiThread(() -> showInstallDialog(a, info, f));
            } catch (Exception e) {
                showError(a, R.string.update_error_download);
            }
        }).start();
    }

    /** The user presses Install; the system installer then confirms. */
    private static void showInstallDialog(Activity a,
                                          UpdateLogic.VersionInfo info,
                                          File apk) {
        if (a.isFinishing()) return;
        new AlertDialog.Builder(a)
                .setTitle(R.string.update_ready_title)
                .setMessage(a.getString(R.string.update_ready_message,
                        info.versionName))
                .setPositiveButton(R.string.update_install,
                        (d, w) -> install(a, apk))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private static void install(Activity a, File apk) {
        if (Build.VERSION.SDK_INT >= 26
                && !a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, R.string.update_allow_install,
                    Toast.LENGTH_LONG).show();
            Intent i = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + a.getPackageName()));
            try { a.startActivity(i); } catch (Exception ignored) {}
            return;
        }
        Uri uri = Uri.parse("content://" + a.getPackageName()
                + ".fileprovider/updates/" + apk.getName());
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            a.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(a, R.string.update_installer_failed,
                    Toast.LENGTH_LONG).show();
        }
    }

    private static void showError(Activity a, int messageRes) {
        a.runOnUiThread(() -> {
            if (!a.isFinishing()) {
                Toast.makeText(a, messageRes, Toast.LENGTH_LONG).show();
            }
        });
    }

    /** HTTPS-only fetch; plain HTTP and redirects to HTTP are refused. */
    static byte[] fetch(String url) throws IOException {
        if (!UpdateLogic.isHttpsUrl(url)) {
            throw new IOException("Refusing non-HTTPS URL");
        }
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(10_000);
        c.setReadTimeout(30_000);
        c.setRequestProperty("Cache-Control", "no-cache");
        int code = c.getResponseCode();
        if (code >= 300 && code < 400) {
            String location = c.getHeaderField("Location");
            c.disconnect();
            if (location != null && UpdateLogic.isHttpsUrl(location)) {
                return fetch(location);
            }
            throw new IOException("Refusing insecure redirect");
        }
        if (code != 200) {
            c.disconnect();
            throw new IOException("HTTP " + code);
        }
        try (InputStream in = c.getInputStream();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
