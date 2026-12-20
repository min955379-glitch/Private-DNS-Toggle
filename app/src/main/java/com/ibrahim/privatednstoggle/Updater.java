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
 *  - Auto-update ON by default: checks on launch (1h cooldown) AND every 12h
 *    via JobScheduler (UpdateJobService), downloads, verifies SHA-256 + signing
 *    key, and invokes PackageInstaller (USER_ACTION_NOT_REQUIRED on Android 12+).
 *  - Manual check button always available at the bottom of MainActivity.
 *  - HTTPS only with strict redirect cap (no HTTP downgrade)
 *  - Streamed download to disk with resume (HTTP Range), retries, progress bar
 *  - Survives "Install unknown apps" trip and background deferral via onResume(). */
public final class Updater {
    private Updater() {}

    public static final String RELEASES_PAGE_URL =
            "https://github.com/min955379-glitch/Private-DNS-Toggle/releases/latest";
    public static final String LATEST_JSON_URL =
            "https://github.com/min955379-glitch/Private-DNS-Toggle/releases/latest/download/latest.json";

    public enum BgResult { DONE, RETRY_LATER }

    private static final int TIMEOUT_MS = 15_000;
    private static final long AUTO_CHECK_COOLDOWN_MS = 60L * 60L * 1000L; // 1 hour

    private static volatile boolean checking;
    private static volatile boolean downloading;
    private static volatile boolean cancelRequested;

    public static void check(Activity activity, boolean manual) {
        if (activity == null || activity.isFinishing()) return;
        boolean autoEnabled = Prefs.autoUpdateEnabled(activity);
        if (!manual && !autoEnabled) return;
        if (checking || downloading) {
            if (manual) toast(activity, activity.getString(R.string.update_busy));
            return;
        }
        long now = System.currentTimeMillis();
        long last = Prefs.get(activity).getLong(Prefs.KEY_LAST_CHECK_AT, 0L);
        if (!manual && !UpdateLogic.isAutoCheckDue(last, now, AUTO_CHECK_COOLDOWN_MS)) {
            return;
        }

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
                    Prefs.get(app).edit()
                            .putLong(Prefs.KEY_LAST_CHECK_AT, System.currentTimeMillis())
                            .apply();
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
                    if (!manual && UpdateLogic.shouldAutoInstall(
                            Prefs.autoUpdateEnabled(a), canRequestInstalls(a), true)) {
                        toast(a, a.getString(R.string.update_auto_downloading, info.versionName));
                        downloadAndInstall(a, info, true);
                    } else {
                        showUpdateDialog(a, info);
                    }
                } else if (manual) {
                    if (error != null) toast(a, error);
                    else toast(a, a.getString(R.string.update_up_to_date));
                }
            });
        }, "pdt-update-check").start();
    }

    /** Called by UpdateJobService every 12h when Auto-update is ON.
     *  Downloads & verifies the APK in the background and commits PackageInstaller
     *  immediately; if Android requires user confirmation while closed, defers
     *  cleanly to MainActivity.onResume() via KEY_PENDING_USER_CONFIRM. */
    public static BgResult checkAndAutoUpdateInBackground(Context app) {
        if (app == null || !Prefs.autoUpdateEnabled(app)) return BgResult.DONE;
        if (checking || downloading) return BgResult.DONE;

        checking = true;
        UpdateLogic.VersionInfo info = null;
        try {
            String json = fetchString(LATEST_JSON_URL);
            UpdateLogic.VersionInfo parsed = UpdateLogic.parseVersionJson(json);
            if (parsed == null) return BgResult.DONE;
            Prefs.get(app).edit()
                    .putLong(Prefs.KEY_LAST_CHECK_AT, System.currentTimeMillis())
                    .apply();
            int current = currentVersionCode(app);
            if (UpdateLogic.isNewer(parsed.versionCode, current)) {
                info = parsed;
            }
        } catch (Exception e) {
            return BgResult.RETRY_LATER;
        } finally {
            checking = false;
        }
        if (info == null) return BgResult.DONE;

        File apk = apkFile(app);
        int savedCode = Prefs.get(app).getInt(Prefs.KEY_PENDING_INSTALL_CODE, 0);
        String savedSha = Prefs.get(app).getString(Prefs.KEY_PENDING_INSTALL_SHA, "");
        boolean alreadyReady = apk.exists()
                && savedCode == info.versionCode
                && UpdateLogic.verifySha256Hex(fileSha256(apk), info.sha256)
                && savedSha.equalsIgnoreCase(info.sha256);

        if (!alreadyReady) {
            String err = downloadAndVerify(app, info, null);
            if (err != null) {
                return err.equals(app.getString(R.string.update_download_failed))
                        ? BgResult.RETRY_LATER : BgResult.DONE;
            }
        }

        if (!verifySameSigner(app, apk)) {
            Prefs.get(app).edit()
                    .putString(Prefs.KEY_UPDATE_ERROR,
                            app.getString(R.string.update_cert_mismatch))
                    .apply();
            return BgResult.DONE;
        }

        Prefs.get(app).edit()
                .putString(Prefs.KEY_PENDING_INSTALL_SHA, info.sha256)
                .putString(Prefs.KEY_PENDING_INSTALL_NAME, info.versionName)
                .putInt(Prefs.KEY_PENDING_INSTALL_CODE, info.versionCode)
                .apply();

        if (!canRequestInstalls(app)) {
            Prefs.get(app).edit()
                    .putBoolean(Prefs.KEY_PENDING_USER_CONFIRM, true)
                    .apply();
            return BgResult.DONE;
        }

        if (UpdateLogic.shouldAutoInstall(true, true, true)) {
            boolean started = installViaPackageInstaller(app, apk, info.versionName, false);
            if (!started) {
                Prefs.get(app).edit()
                        .putBoolean(Prefs.KEY_PENDING_USER_CONFIRM, true)
                        .apply();
            }
        }
        return BgResult.DONE;
    }

    /** Called from MainActivity.onResume(): finishes any pending verified install
     *  after returning from "Install unknown apps" or after a background download
     *  waited for foreground confirmation. */
    public static void resumePendingInstallIfReady(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        String pendingSha = Prefs.get(activity).getString(Prefs.KEY_PENDING_INSTALL_SHA, "");
        String pendingName = Prefs.get(activity).getString(Prefs.KEY_PENDING_INSTALL_NAME, "");
        boolean waitingConfirm = Prefs.get(activity).getBoolean(Prefs.KEY_PENDING_USER_CONFIRM, false);
        if (pendingSha.isEmpty()) return;

        File apk = apkFile(activity);
        if (!apk.exists()) {
            clearPendingInstall(activity);
            return;
        }
        if (!UpdateLogic.verifySha256Hex(fileSha256(apk), pendingSha)) {
            apk.delete();
            clearPendingInstall(activity);
            return;
        }
        if (!verifySameSigner(activity, apk)) {
            clearPendingInstall(activity);
            showCertMismatchDialog(activity, pendingName);
            return;
        }
        if (!canRequestInstalls(activity)) {
            if (waitingConfirm) {
                // Only clear the confirm flag so we do not loop opening Settings.
                Prefs.get(activity).edit().remove(Prefs.KEY_PENDING_USER_CONFIRM).apply();
                toast(activity, activity.getString(R.string.update_allow_install));
            }
            return;
        }
        if (waitingConfirm) {
            toast(activity, activity.getString(R.string.update_auto_ready_tap, pendingName));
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
                        (d, w) -> downloadAndInstall(a, info, false))
                .setNeutralButton(R.string.update_open_page,
                        (d, w) -> DnsController.openUrl(a, RELEASES_PAGE_URL))
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private static void downloadAndInstall(Activity activity,
                                           UpdateLogic.VersionInfo info,
                                           boolean silentMode) {
        if (downloading) return;
        File dir = new File(activity.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) {
            if (!silentMode) toast(activity, activity.getString(R.string.update_no_space));
            return;
        }
        long need = info.sizeBytes > 0 ? info.sizeBytes * 2L + 2_000_000L : 20_000_000L;
        if (availableBytes(dir) < need) {
            if (!silentMode) toast(activity, activity.getString(R.string.update_no_space));
            return;
        }

        final WeakReference<Activity> ref = new WeakReference<>(activity);
        final Context app = activity.getApplicationContext();

        final AlertDialog progressDialog;
        final ProgressBar bar;
        final TextView statusTv;

        if (!silentMode) {
            int pad = dp(activity, 20);
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, pad, pad, pad / 2);

            statusTv = new TextView(activity);
            statusTv.setText(activity.getString(R.string.update_downloading_pct, 0));
            statusTv.setTextSize(15);
            box.addView(statusTv);

            bar = new ProgressBar(activity, null,
                    android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setIndeterminate(info.sizeBytes <= 0);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            barLp.topMargin = dp(activity, 12);
            box.addView(bar, barLp);

            progressDialog = new AlertDialog.Builder(activity)
                    .setTitle(R.string.update_downloading_title)
                    .setView(box)
                    .setCancelable(false)
                    .setNegativeButton(R.string.cancel, (d, w) -> cancelRequested = true)
                    .create();
            progressDialog.show();
        } else {
            progressDialog = null;
            bar = null;
            statusTv = null;
        }

        new Thread(() -> {
            ProgressCb cb = (bar == null || statusTv == null) ? null
                    : (done, total) -> runOnUi(ref, a -> {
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
                    });
            String err = downloadAndVerify(app, info, cb);
            File target = apkFile(app);
            runOnUi(ref, a -> {
                if (progressDialog != null) {
                    try { progressDialog.dismiss(); } catch (Exception ignored) {}
                }
                if (err != null) {
                    if (!silentMode) toast(a, err);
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

    /** Shared download + SHA-256 verification helper used by foreground UI and
     *  background JobScheduler. Returns null on success or an error message. */
    private static String downloadAndVerify(Context app,
                                            UpdateLogic.VersionInfo info,
                                            ProgressCb cb) {
        if (downloading) return app.getString(R.string.update_busy);
        File dir = new File(app.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) {
            return app.getString(R.string.update_no_space);
        }
        long need = info.sizeBytes > 0 ? info.sizeBytes * 2L + 2_000_000L : 20_000_000L;
        if (availableBytes(dir) < need) {
            return app.getString(R.string.update_no_space);
        }

        downloading = true;
        cancelRequested = false;
        File part = new File(dir, UpdateFileProvider.APK_NAME + ".part");
        File target = apkFile(app);
        try {
            IOException lastIo = null;
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    streamDownloadWithResume(info.apkUrl, part, info.sizeBytes, cb);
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
                return app.getString(R.string.update_cancelled);
            }
            if (lastIo != null) {
                return app.getString(R.string.update_download_failed);
            }
            String actualSha = fileSha256(part);
            if (!UpdateLogic.verifySha256Hex(actualSha, info.sha256)) {
                part.delete();
                return app.getString(R.string.update_bad_hash);
            }
            if (target.exists()) target.delete();
            if (!part.renameTo(target)) {
                copyFile(part, target);
                part.delete();
            }
            return null;
        } catch (Exception e) {
            return app.getString(R.string.update_download_failed);
        } finally {
            downloading = false;
        }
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
        if (installViaPackageInstaller(a, apk, versionName, true)) return;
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
                                                      String versionName,
                                                      boolean showToast) {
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
            if (showToast) toast(c, c.getString(R.string.update_installing, versionName));
            return true;
        } catch (Exception e) {
            if (session != null) {
                try { session.abandon(); } catch (Exception ignored) {}
            }
            return false;
        }
    }

    private static String fileSha256(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            return UpdateLogic.sha256Hex(in);
        } catch (IOException e) {
            return "";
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
                .remove(Prefs.KEY_PENDING_USER_CONFIRM)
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
