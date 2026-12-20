package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

/** Layered toggle flow (v5.0):
 *  1. Direct WRITE_SECURE_SETTINGS write + verify, when granted via ADB.
 *  2. Accessibility automation in the official Private DNS settings
 *     screen (fallback: Settings home), when the service is enabled.
 *  3. Fallback: open Settings with clear manual steps (dialog/toast).
 *  The real state is read first and verified after every change. */
public final class DnsAction {
    private DnsAction() {}

    public enum Result { ALREADY, DIRECT_DONE, ACCESSIBILITY_STARTED,
                         FALLBACK_MANUAL, BUSY, ACCESSIBILITY_NOT_RUNNING }

    // Single-trigger guard: one tap = one run. The accessibility service
    // clears it when it finishes; it also expires so an interrupted run
    // can never block the next tap forever.
    static final long ACTIVE_MS = 240_000;

    public static Result start(Context c, boolean on) {
        String host = Prefs.host(c);
        DnsState state = DnsController.readState(c);
        DebugLog.add(c, "start request on=" + on + " host=" + host
                + " realState " + state.describe());

        if (state.matchesTarget(on, host)) {
            DebugLog.add(c, "already-target shortcut: " + state.describe());
            toast(c, on ? c.getString(R.string.already_on, Prefs.profileName(c))
                        : c.getString(R.string.already_off));
            DnsWidget.updateAll(c);
            return Result.ALREADY;
        }

        // Layer 1: direct write when the ADB grant is present.
        if (DnsController.hasDirectPermission(c)
                && DnsController.setDirect(c, on, host)) {
            toast(c, on ? c.getString(R.string.done_on, Prefs.profileName(c))
                        : c.getString(R.string.done_off));
            DnsWidget.updateAll(c);
            return Result.DIRECT_DONE;
        }

        DebugLog.start(c, on ? "ON host=" + host : "OFF");
        // Layer 2: accessibility automation inside Settings.
        if (DnsController.isAccessibilityOn(c)
                && !DnsController.isAccessibilityRunning()) {
            DebugLog.add(c, "blocked: accessibility setting on but service not running");
            toast(c, c.getString(R.string.accessibility_not_running));
            return Result.ACCESSIBILITY_NOT_RUNNING;
        }
        if (DnsController.isAccessibilityOn(c)) {
            SharedPreferences p = Prefs.get(c);
            long now = System.currentTimeMillis();
            if (now - p.getLong(Prefs.KEY_ACTIVE_AT, 0) < ACTIVE_MS) {
                DebugLog.add(c, "blocked: BUSY guard, another toggle active");
                toast(c, c.getString(R.string.busy_retry));
                return Result.BUSY;
            }
            // Pending only once accessibility is really on, so enabling it
            // in Settings cannot fire a stale toggle.
            p.edit().putString(Prefs.KEY_PENDING, on ? "on" : "off")
                    .putString(Prefs.KEY_PENDING_HOST, host)
                    .putLong(Prefs.KEY_PENDING_AT, now)
                    .putLong(Prefs.KEY_ACTIVE_AT, now)
                    .apply();
            toast(c, c.getString(on ? R.string.turning_on : R.string.turning_off));
            DnsController.openPrivateDnsSettings(c);
            return Result.ACCESSIBILITY_STARTED;
        }

        // Layer 3: manual fallback with clear steps.
        showManualFallback(c, on, host);
        return Result.FALLBACK_MANUAL;
    }

    /** Clear a stuck pending/active state so the user can retry. */
    public static void clearStuck(Context c) {
        Prefs.get(c).edit().remove(Prefs.KEY_PENDING)
                .remove(Prefs.KEY_ACTIVE_AT).apply();
        DebugLog.add(c, "stuck state cleared by user");
        toast(c, c.getString(R.string.stuck_cleared));
    }

    /** Open Settings plus step-by-step instructions. Uses a dialog when an
     *  Activity context is available, otherwise a toast + Settings. */
    public static void showManualFallback(Context c, boolean on, String host) {
        String steps = on
                ? c.getString(R.string.manual_steps_on, host)
                : c.getString(R.string.manual_steps_off);
        if (c instanceof Activity && !((Activity) c).isFinishing()) {
            final Activity a = (Activity) c;
            new AlertDialog.Builder(a)
                    .setTitle(R.string.manual_title)
                    .setMessage(steps)
                    .setPositiveButton(R.string.manual_open_settings, (d, w) -> {
                        toast(a, a.getString(R.string.fallback_opening));
                        DnsController.openPrivateDnsSettings(a);
                        if (a instanceof ToggleActivity) a.finish();
                    })
                    .setNegativeButton(R.string.cancel, (d, w) -> {
                        if (a instanceof ToggleActivity) a.finish();
                    })
                    .setOnCancelListener(d -> {
                        if (a instanceof ToggleActivity) a.finish();
                    })
                    .show();
        } else {
            toast(c, c.getString(R.string.fallback_opening) + "\n" + steps);
            DnsController.openPrivateDnsSettings(c);
        }
    }

    static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }
}
