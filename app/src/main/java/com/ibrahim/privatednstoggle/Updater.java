package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.os.StatFs;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Self-updater powered by GitHub Releases (latest.json + direct .apk asset):
 *  - HTTPS only with strict redirect cap (no HTTP downgrade)
 *  - Streamed download to disk with resume (HTTP Range), retries, progress bar
 *  - org.json parsing, SHA-256 verification, and signing-key match check
 *  - PackageInstaller Session API with USER_ACTION_NOT_REQUIRED on Android 12+
 *    (falls back to ACTION_VIEW only if PackageInstaller cannot start)
 *  - Survives "Install unknown apps" permission trip via onResume(). */
public final class Updater {
    private Updater() {}

    public static final String RELEASES_PAGE_URL =
            "https://github.com/min955379-glitch/Private-DNS-Toggle/releases/latest";
    public static final String LATEST_JSON_URL =
            "https://github.com/min955379-glitch/Private-DNS-Toggle/releases/latest/download/latest.json";

    private static final int TIMEOUT_MS = 15_000;
    private static final long AUTO_CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1000L;
    private static final String KEY_LAST_CHECK_AT = "last_update_check_at";

    private static volatile boolean checking;
    private static volatile boolean downloading;
    private static volatile boolean cancelRequested;

    public static void check(Activity activity, boolean manual) {
        if (activity == null || activity.isFinishing()) return;
        if (checking || downloading) {
            if (manual) toast(activity, activity.getString(R.string.update_busy));
            return;
        }
        long now = System.currentTimeMillis();
        long last = Prefs.get(activity).getLong(KEY_LAST_CHECK_AT, 0L);
        if (!manual && now - last < AUTO_CHECK_COOLDOWN_MS) return;

        checking = true;
        final WeakReference<Activity> ref = new WeakReference<>(activity);
        final Context app = activity.getApplicationContext();
        final int current = currentVersionCode(app);
        if (manual) toast(activity, activity.getString(R.string.update_checking));

        new Thread(() -> {
            UpdateLogic.VersionInfo found = null;
            String err = null;
            try {
                String json = fetchString(LATEST_JSON_URL);
                UpdateLogic.VersionInfo info = UpdateLogic.parseVersionJson(json);
                if (info == null) {
                    err = app.getString(R.string.update_bad_manifest);
                } else {
                    Prefs.get(app).edit().putLong(KEY_LAST_CHECK_AT, System.currentTimeMillis()).apply();
                    if (UpdateLogic.isNewer(info.versionCode, current)) {
                        found = info;
                    }
                }
            } catch (Exception e) {
                err = app.getString(R.string.update_check_failed);
            } finally {
                checking = false;
            }
            final UpdateLogic.VersionInfo info = found;
            final String error = err;
            runOnUi(ref, a -> {
                if (info != null) {
                    showUpdateDialog(a, info);
                } else if (manual) {
                    if (error != null) toast(a, error);
                    else toast(a, a.getString(R.string.update_up_to_date));
                }
            });
        }, "pdt-update-check").start();
    }

    /** Called from MainActivity.onResume(): if the user just allowed "Install
     *  unknown apps" and a verified APK is waiting in cache, resume install. */
    public static void resumePendingInstallIfReady(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        String pendingSha = Prefs.get(activity).getString(Prefs.KEY_PENDING_INSTALL_SHA, "");
        String pendingName = Prefs.get(activity).getString(Prefs.KEY_PENDING_INSTALL_NAME, "");
        if (pendingSha.isEmpty()) return;
        if (!canRequestInstalls(activity)) return;

        File apk = apkFile(activity);
        if (!apk.exists()) {
            clearPendingInstall(activity);
            return;
        }
        try (FileInputStream in = new FileInputStream(apk)) {
            if (!UpdateLogic.verifySha256Hex(UpdateLogic.sha256Hex(in), pendingSha)) {
                apk.delete();
                clearPendingInstall(activity);
                return;
            }
        } catch (IOException e) {
            return;
        }
        if (!verifySameSigner(activity, apk)) {
            clearPendingInstall(activity);
            showCertMismatchDialog(activity, pendingName);
            return;
        }
        clearPendingInstall(activity);
        installApk(activity, apk, pendingName);
    }

    private static void showUpdateDialog(Activity a, UpdateLogic.VersionInfo info) {
        if (a.isFinishing()) return;
        String sizeNote = info.sizeBytes > 0
                ? String.format(Locale.ROOT, " (%.2f MB)", info.sizeBytes / (1024.0 * 1024.0))
                : "";
        String msg = a.getString(R.string.update_message,
                info.versionName + sizeNote,
                info.changelog == null || info.changelog.isEmpty()
                        ? a.getString(R.string.update_default_notes)
                        : info.changelog);
        new AlertDialog.Builder(a)
                .setTitle(R.string.update_title)
                .setMessage(msg)
                .setPositiveButton(R.string.update_now,
                        (d, w) -> downloadAndInstall(a, info))
                .setNeutralButton(R.string.update_open_page,
                        (d, w) -> DnsController.openUrl(a, RELEASES_PAGE_URL))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private static void downloadAndInstall(Activity activity,
                                           UpdateLogic.VersionInfo info) {
        if (downloading) return;
        File dir = new File(activity.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) {
            toast(activity, activity.getString(R.string.update_no_space));
            return;
        }
        long need = info.sizeBytes > 0 ? info.sizeBytes * 2L + 2_000_000L : 20_000_000L;
        if (availableBytes(dir) < need) {
            toast(activity, activity.getString(R.string.update_no_space));
            return;
        }

        downloading = true;
        cancelRequested = false;

        int pad = dp(activity, 20);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad / 2);

        TextView statusTv = new TextView(activity);
        statusTv.setText(activity.getString(R.string.update_downloading_pct, 0));
        statusTv.setTextSize(15);
        box.addView(statusTv);

        ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(info.sizeBytes <= 0);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = dp(activity, 12);
        box.addView(bar, barLp);

        final AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.update_downloading_title)
                .setView(box)
                .setCancelable(false)
                .setNegativeButton(R.string.cancel, (d, w) -> cancelRequested = true)
                .create();
        progressDialog.show();

        final WeakReference<Activity> ref = new WeakReference<>(activity);
        final Context app = activity.getApplicationContext();

        new Thread(() -> {
            File part = new File(dir, UpdateFileProvider.APK_NAME + ".part");
            File target = apkFile(app);
            String err = null;
            boolean ok = false;
            try {
                // Retry up to 2 times with HTTP Range resume.
                IOException lastIo = null;
                for (int attempt = 1; attempt <= 2; attempt++) {
                    try {
                        streamDownloadWithResume(info.apkUrl, part, info.sizeBytes,
                                (done, total) -> runOnUi(ref, a -> {
                                    if (total > 0) {
                                        int pct = (int) Math.min(100, (done * 100L) / total);
                                        bar.setIndeterminate(false);
                                        bar.setProgress(pct);
                                        statusTv.setText(a.getString(
                                                R.string.update_downloading_pct, pct));
                                    } else {
                                        bar.setIndeterminate(true);
                                        statusTv.setText(a.getString(
                                                R.string.update_downloading_kb, done / 1024L));
                                    }
                                }));
                        lastIo = null;
                        break;
                    } catch (IOException e) {
                        lastIo = e;
                        if (cancelRequested) break;
                        if (attempt < 2) {
                            try { Thread.sleep(1000L); } catch (InterruptedException ignored) {}
                        }
                    }
                }
                if (cancelRequested) {
                    part.delete();
                    err = app.getString(R.string.update_cancelled);
                } else if (lastIo != null) {
                    err = app.getString(R.string.update_download_failed);
                } else {
                    String actualSha;
                    try (FileInputStream fis = new FileInputStream(part)) {
                        actualSha = UpdateLogic.sha256Hex(fis);
                    }
                    if (!UpdateLogic.verifySha256Hex(actualSha, info.sha256)) {
                        part.delete();
                        err = app.getString(R.string.update_bad_hash);
                    } else {
                        if (target.exists()) target.delete();
                        if (!part.renameTo(target)) {
                            copyFile(part, target);
                            part.delete();
                        }
                        ok = true;
                    }
                }
            } catch (Exception e) {
                err = app.getString(R.string.update_download_failed);
            } finally {
                downloading = false;
            }

            final boolean success = ok;
            final String error = err;
            runOnUi(ref, a -> {
                try { progressDialog.dismiss(); } catch (Exception ignored) {}
                if (!success) {
                    if (error != null) toast(a, error);
                    return;
                }
                if (!verifySameSigner(a, target)) {
                    showCertMismatchDialog(a, info.versionName);
                    return;
                }
                if (!canRequestInstalls(a)) {
                    Prefs.get(a).edit()
                            .putString(Prefs.KEY_PENDING_INSTALL_SHA, info.sha256)
                            .putString(Prefs.KEY_PENDING_INSTALL_NAME, info.versionName)
                            .putInt(Prefs.KEY_PENDING_INSTALL_CODE, info.versionCode)
                            .apply();
                    toast(a, a.getString(R.string.update_allow_install));
                    try {
                        Intent s = new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + a.getPackageName()));
                        a.startActivity(s);
                    } catch (Exception ignored) {}
                    return;
                }
                installApk(a, target, info.versionName);
            });
        }, "pdt-update-dl").start();
    }

    private interface ProgressCb { void onProgress(long done, long total); }

    private static void streamDownloadWithResume(String url, File part,
                                                 long expectedSize, ProgressCb cb)
            throws IOException {
        long existing = part.exists() ? part.length() : 0L;
        if (existing > 0 && expectedSize > 0 && existing > expectedSize) {
            part.delete();
            existing = 0L;
        }
        HttpURLConnection conn = openHttps(url, existing > 0 ? existing : -1L);
        try {
            int code = conn.getResponseCode();
            boolean append = false;
            long total = expectedSize;
            if (code == 206 && existing > 0) {
                append = true;
                long contentLen = conn.getContentLengthLong();
                if (contentLen > 0) total = existing + contentLen;
            } else if (code == 200) {
                existing = 0L;
                long contentLen = conn.getContentLengthLong();
                if (contentLen > 0) total = contentLen;
            } else if (code == 416 && existing > 0 && expectedSize > 0
                    && existing == expectedSize) {
                return;
            } else {
                throw new IOException("HTTP " + code);
            }
            if (total > UpdateLogic.MAX_APK_BYTES) {
                throw new IOException("File too large");
            }
            try (InputStream in = conn.getInputStream();
                 OutputStream out = new FileOutputStream(part, append)) {
                byte[] buf = new byte[16 * 1024];
                long done = existing;
                int n;
                long lastUi = 0;
                while ((n = in.read(buf)) > 0) {
                    if (cancelRequested) throw new IOException("cancelled");
                    done += n;
                    if (done > UpdateLogic.MAX_APK_BYTES) {
                        throw new IOException("File exceeded cap");
                    }
                    out.write(buf, 0, n);
                    long now = System.currentTimeMillis();
                    if (cb != null && now - lastUi > 120) {
                        lastUi = now;
                        cb.onProgress(done, total);
                    }
                }
                out.flush();
                if (cb != null) cb.onProgress(done, total > 0 ? total : done);
            }
        } finally {
            conn.disconnect();
        }
    }

    private static HttpURLConnection openHttps(String startUrl, long rangeStart)
            throws IOException {
        String current = startUrl;
        for (int hops = 0; hops <= UpdateLogic.MAX_REDIRECTS; hops++) {
            if (!UpdateLogic.isHttpsUrl(current)) {
                throw new IOException("Non-HTTPS URL blocked");
            }
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "PrivateDnsToggle-Android/6.0");
            if (rangeStart > 0) {
                conn.setRequestProperty("Range", "bytes=" + rangeStart + "-");
            }
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new IOException("Empty redirect");
                URL resolved = new URL(new URL(current), loc);
                current = resolved.toString();
                continue;
            }
            return conn;
        }
        throw new IOException("Too many redirects");
    }

    private static String fetchString(String url) throws IOException {
        HttpURLConnection conn = openHttps(url, -1L);
        try {
            int code = conn.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            try (InputStream in = conn.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n, total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 256 * 1024) throw new IOException("Manifest too large");
                    out.write(buf, 0, n);
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void installApk(Activity a, File apk, String versionName) {
        if (installViaPackageInstaller(a, apk, versionName)) return;
        // Fallback: ACTION_VIEW via UpdateFileProvider.
        try {
            Uri uri = Uri.parse("content://" + a.getPackageName()
                    + ".fileprovider/" + UpdateFileProvider.APK_NAME);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            toast(a, a.getString(R.string.update_install_failed, "fallback failed"));
        }
    }

    private static boolean installViaPackageInstaller(Context c, File apk,
                                                      String versionName) {
        PackageInstaller.Session session = null;
        try {
            PackageInstaller installer = c.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(c.getPackageName());
            params.setSize(apk.length());
            if (Build.VERSION.SDK_INT >= 31) {
                params.setRequireUserAction(
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            }
            int sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                session.fsync(out);
            }
            Intent cbIntent = new Intent(c, UpdateInstallReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(
                    c, sessionId, cbIntent, flags);
            session.commit(pi.getIntentSender());
            toast(c, c.getString(R.string.update_installing, versionName));
            return true;
        } catch (Exception e) {
            if (session != null) {
                try { session.abandon(); } catch (Exception ignored) {}
            }
            return false;
        }
    }

    /** Compare installed signing certificate SHA-256 against the downloaded APK.
     *  Returns false ONLY when both certs can be read and genuinely differ. */
    private static boolean verifySameSigner(Context c, File apk) {
        try {
            String installed = installedCertSha256(c);
            String candidate = archiveCertSha256(c, apk);
            if (installed.isEmpty() || candidate.isEmpty()) return true;
            return installed.equalsIgnoreCase(candidate);
        } catch (Exception e) {
            return true;
        }
    }

    private static void showCertMismatchDialog(Activity a, String versionName) {
        if (a.isFinishing()) return;
        new AlertDialog.Builder(a)
                .setTitle(R.string.update_cert_mismatch_title)
                .setMessage(a.getString(R.string.update_cert_mismatch_body,
                        versionName == null || versionName.isEmpty() ? "new version" : versionName))
                .setPositiveButton(R.string.update_open_page,
                        (d, w) -> DnsController.openUrl(a, RELEASES_PAGE_URL))
                .setNegativeButton(R.string.ok, null)
                .show();
    }

    @SuppressWarnings("deprecation")
    private static String installedCertSha256(Context c) throws Exception {
        PackageManager pm = c.getPackageManager();
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo info = pm.getPackageInfo(
                    c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            SigningInfo si = info.signingInfo;
            if (si == null) return "";
            Signature[] sigs = si.hasMultipleSigners()
                    ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
            return firstSigSha256(sigs);
        }
        PackageInfo info = pm.getPackageInfo(
                c.getPackageName(), PackageManager.GET_SIGNATURES);
        return firstSigSha256(info.signatures);
    }

    @SuppressWarnings("deprecation")
    private static String archiveCertSha256(Context c, File apk) {
        PackageManager pm = c.getPackageManager();
        if (Build.VERSION.SDK_INT >= 28) {
            PackageInfo info = pm.getPackageArchiveInfo(
                    apk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
            if (info == null || info.signingInfo == null) return "";
            SigningInfo si = info.signingInfo;
            Signature[] sigs = si.hasMultipleSigners()
                    ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
            return firstSigSha256(sigs);
        }
        PackageInfo info = pm.getPackageArchiveInfo(
                apk.getAbsolutePath(), PackageManager.GET_SIGNATURES);
        return info == null ? "" : firstSigSha256(info.signatures);
    }

    private static String firstSigSha256(Signature[] sigs) {
        if (sigs == null || sigs.length == 0) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean canRequestInstalls(Context c) {
        return Build.VERSION.SDK_INT < 26
                || c.getPackageManager().canRequestPackageInstalls();
    }

    private static File apkFile(Context c) {
        return new File(new File(c.getCacheDir(), "updates"),
                UpdateFileProvider.APK_NAME);
    }

    private static void clearPendingInstall(Context c) {
        Prefs.get(c).edit()
                .remove(Prefs.KEY_PENDING_INSTALL_SHA)
                .remove(Prefs.KEY_PENDING_INSTALL_NAME)
                .remove(Prefs.KEY_PENDING_INSTALL_CODE)
                .apply();
    }

    private static void copyFile(File src, File dst) throws IOException {
        try (InputStream in = new FileInputStream(src);
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static long availableBytes(File dir) {
        try {
            return new StatFs(dir.getAbsolutePath()).getAvailableBytes();
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    @SuppressWarnings("deprecation")
    public static int currentVersionCode(Context c) {
        try {
            PackageInfo info = Build.VERSION.SDK_INT >= 33
                    ? c.getPackageManager().getPackageInfo(
                            c.getPackageName(),
                            PackageManager.PackageInfoFlags.of(0))
                    : c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28
                    ? (int) info.getLongVersionCode()
                    : info.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private static void runOnUi(WeakReference<Activity> ref, UiTask task) {
        Activity a = ref.get();
        if (a == null || a.isFinishing()) return;
        a.runOnUiThread(() -> {
            Activity cur = ref.get();
            if (cur != null && !cur.isFinishing()) task.run(cur);
        });
    }

    private interface UiTask { void run(Activity a); }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }
}
