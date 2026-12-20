package com.ibrahim.privatednstoggle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.File;

/** Fires after the app replaces itself during an update. Records the new
 *  version so MainActivity shows a friendly "Updated to vX.Y.Z" banner,
 *  cleans cached APKs, and keeps the periodic auto-update job scheduled. */
public class PackageReplacedReceiver extends BroadcastReceiver {
    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context context, Intent intent) {
        if (intent == null
                || !Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            return;
        }
        String vName = "";
        int vCode = 0;
        try {
            PackageInfo info = Build.VERSION.SDK_INT >= 33
                    ? context.getPackageManager().getPackageInfo(
                            context.getPackageName(),
                            android.content.pm.PackageManager.PackageInfoFlags.of(0))
                    : context.getPackageManager().getPackageInfo(
                            context.getPackageName(), 0);
            vName = info.versionName == null ? "" : info.versionName;
            vCode = Build.VERSION.SDK_INT >= 28
                    ? (int) info.getLongVersionCode()
                    : info.versionCode;
        } catch (Exception ignored) {}

        Prefs.get(context).edit()
                .putString(Prefs.KEY_JUST_UPDATED_NAME, vName)
                .putInt(Prefs.KEY_LAST_VERSION_CODE, vCode)
                .putLong(Prefs.KEY_LAST_CHECK_AT, System.currentTimeMillis())
                .remove(Prefs.KEY_PENDING_INSTALL_NAME)
                .remove(Prefs.KEY_PENDING_INSTALL_SHA)
                .remove(Prefs.KEY_PENDING_INSTALL_CODE)
                .remove(Prefs.KEY_PENDING_USER_CONFIRM)
                .remove(Prefs.KEY_UPDATE_ERROR)
                .apply();

        // Clean cached APKs after successful update.
        File dir = new File(context.getCacheDir(), "updates");
        File apk = new File(dir, UpdateFileProvider.APK_NAME);
        File part = new File(dir, UpdateFileProvider.APK_NAME + ".part");
        if (apk.exists()) apk.delete();
        if (part.exists()) part.delete();

        // Refresh home-screen widgets so updated PendingIntents take effect immediately.
        DnsWidget.updateAll(context);

        // Ensure future releases continue auto-updating after every update.
        UpdateJobService.syncSchedule(context);
    }
}
