package com.ibrahim.privatednstoggle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

/** Receives PackageInstaller session status callbacks for self-updates.
 *  When Android requires confirmation (first install or system policy),
 *  STATUS_PENDING_USER_ACTION supplies the exact confirmation Intent. */
public class UpdateInstallReceiver extends BroadcastReceiver {

    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        int status = intent.getIntExtra(
                PackageInstaller.EXTRA_STATUS,
                PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = Build.VERSION.SDK_INT >= 33
                    ? intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class)
                    : intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                } catch (Exception e) {
                    saveAndToast(context,
                            context.getString(R.string.update_install_failed,
                                    "cannot open installer prompt"));
                }
            }
            return;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) {
            Prefs.get(context).edit()
                    .remove(Prefs.KEY_UPDATE_ERROR)
                    .remove(Prefs.KEY_PENDING_INSTALL_SHA)
                    .apply();
            return;
        }
        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            saveAndToast(context, context.getString(R.string.update_cancelled));
            return;
        }
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        if (status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) {
            saveAndToast(context, context.getString(R.string.update_cert_mismatch));
        } else if (status == PackageInstaller.STATUS_FAILURE_STORAGE) {
            saveAndToast(context, context.getString(R.string.update_no_space));
        } else {
            saveAndToast(context, context.getString(R.string.update_install_failed,
                    msg == null || msg.isEmpty() ? ("code " + status) : msg));
        }
    }

    private void saveAndToast(Context c, String msg) {
        Prefs.get(c).edit().putString(Prefs.KEY_UPDATE_ERROR, msg).apply();
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }
}
