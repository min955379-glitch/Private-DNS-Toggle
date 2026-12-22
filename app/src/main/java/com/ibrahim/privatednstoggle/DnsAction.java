package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

/** Layered 3-tier Private DNS engine:
 *  Layer 1 — Direct WRITE_SECURE_SETTINGS write + read-back verify.
 *  Layer 2 — Smart AccessibilityService automation (brand map + search fallback).
 *  Layer 3 — Guided manual steps with exact brand path & hostname copied. */
public final class DnsAction {
    private DnsAction() {}

    public enum Result {
        ALREADY, DIRECT_DONE, ACCESSIBILITY_STARTED,
        FALLBACK_MANUAL, BUSY, ACCESSIBILITY_NOT_RUNNING,
        UNSUPPORTED_ANDROID, ADMIN_LOCKED, INVALID_HOST, DIRECT_FAILED
    }

    static final long ACTIVE_MS = 180_000;

    public static Result start(Context c, boolean on) {
        return start(c, on ? DnsState.Target.ON : DnsState.Target.OFF);
    }

    public static Result start(Context c, DnsState.Target target) {
        LayerMode mode = Prefs.layerMode(c);
        if (!DnsController.isSupported()) {
            SwitchHistory.record(c, mode, false, "UNSUPPORTED");
            toast(c, c.getString(R.string.error_android_too_old));
            return Result.UNSUPPORTED_ANDROID;
        }
        if (DnsController.isPrivateDnsDisallowed(c)) {
            SwitchHistory.record(c, mode, false, "ADMIN_LOCKED");
            toast(c, c.getString(R.string.error_admin_locked));
            return Result.ADMIN_LOCKED;
        }

        String host = DnsProfiles.normalizeHostname(Prefs.host(c));
        if (target == DnsState.Target.ON && !DnsProfiles.isValidHostname(host)) {
            SwitchHistory.record(c, mode, false, "INVALID_HOST");
            toast(c, c.getString(R.string.error_invalid_host));
            return Result.INVALID_HOST;
        }

        SharedPreferences pending = Prefs.get(c);
        if (LayerMode.isBusy(Prefs.parsePendingTarget(
                    pending.getString(Prefs.KEY_PENDING, null)) != null,
                pending.getLong(Prefs.KEY_ACTIVE_AT, 0), System.currentTimeMillis(), ACTIVE_MS)) {
            SwitchHistory.record(c, mode, false, "BUSY");
            DebugLog.add(c, "blocked: BUSY guard, another toggle active");
            toast(c, c.getString(R.string.busy_retry));
            return Result.BUSY;
        }

        DnsState state = DnsController.readState(c);
        DebugLog.add(c, "start request target=" + target + " host=" + host
                + " realState " + state.describe());

        if (state.matchesTarget(target, host)) {
            DebugLog.add(c, "already-target shortcut: " + state.describe());
            toast(c, doneOrAlreadyText(c, target, true));
            DnsWidget.updateAll(c);
            return Result.ALREADY;
        }

        if (target == DnsState.Target.ON && DnsController.hasActiveVpn(c)) {
            toast(c, c.getString(R.string.vpn_warning_short));
        }

        // Direct is explicit: never silently invoke Accessibility on failure.
        if (mode == LayerMode.DIRECT) {
            DirectSwitch.Result result = DnsController.setDirectResult(c, target, host);
            boolean success = result == DirectSwitch.Result.SUCCESS;
            SwitchHistory.record(c, mode, success, result.name());
            if (success) {
                toast(c, doneOrAlreadyText(c, target, false));
                DnsWidget.updateAll(c);
                return Result.DIRECT_DONE;
            }
            toast(c, c.getString(directErrorMessage(result)));
            DnsWidget.updateAll(c);
            return Result.DIRECT_FAILED;
        }

        DebugLog.start(c, target + " host=" + host + " preferred=" + mode);

        // Layer 2: Accessibility automation inside Settings.
        boolean accessibilityEnabled = DnsController.isAccessibilityOn(c);
        if (accessibilityEnabled && !DnsController.isAccessibilityRunning()) {
            SwitchHistory.record(c, LayerMode.ACCESSIBILITY, false, "NOT_CONNECTED");
            DebugLog.add(c, "blocked: accessibility setting on but service not running");
            toast(c, c.getString(R.string.accessibility_not_running));
            return Result.ACCESSIBILITY_NOT_RUNNING;
        }
        if (accessibilityEnabled) {
            SharedPreferences p = Prefs.get(c);
            long now = System.currentTimeMillis();
            p.edit()
                    .putString(Prefs.KEY_PENDING, Prefs.targetToString(target))
                    .putString(Prefs.KEY_PENDING_HOST, host)
                    .putLong(Prefs.KEY_PENDING_AT, now)
                    .putLong(Prefs.KEY_ACTIVE_AT, now)
                    .apply();
            toast(c, turningText(c, target));
            DnsAccessibilityService.openSettingsOrFallback(c);
            return Result.ACCESSIBILITY_STARTED;
        }

        // Layer 3: Guided manual mode (auto-copies hostname + brand path).
        if (mode == LayerMode.ACCESSIBILITY) {
            SwitchHistory.record(c, LayerMode.ACCESSIBILITY, false, "OFF");
            toast(c, c.getString(R.string.accessibility_mode_off));
        }
        showManualFallback(c, target, host);
        return Result.FALLBACK_MANUAL;
    }

    public static void clearStuck(Context c) {
        DnsAccessibilityService.cancelActive();
        Prefs.get(c).edit()
                .remove(Prefs.KEY_PENDING)
                .remove(Prefs.KEY_ACTIVE_AT)
                .apply();
        DebugLog.add(c, "stuck state cleared by user");
        toast(c, c.getString(R.string.stuck_cleared));
    }

    public static void showManualFallback(Context c, DnsState.Target target, String host) {
        PhoneBrandMap.BrandProfile brand = PhoneBrandStore.currentBrand(c);
        String path = brand.pathWithoutSettingsPrefix();
        if (target == DnsState.Target.ON) {
            copyHost(c, host);
        }
        String steps;
        if (target == DnsState.Target.ON) {
            steps = c.getString(R.string.manual_steps_brand_on, path);
        } else if (target == DnsState.Target.AUTOMATIC) {
            steps = c.getString(R.string.manual_steps_brand_auto, path);
        } else {
            steps = c.getString(R.string.manual_steps_brand_off, path);
        }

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

    static int directErrorMessage(DirectSwitch.Result result) {
        switch (result) {
            case NO_PERMISSION: return R.string.direct_error_permission;
            case SECURITY_ERROR: return R.string.direct_error_security;
            case READ_FAILED: return R.string.direct_error_read;
            case VERIFY_MISMATCH: return R.string.direct_error_mismatch;
            case INVALID_HOST: return R.string.error_invalid_host;
            default: return R.string.direct_error_write;
        }
    }

    static void copyHost(Context c, String host) {
        try {
            ClipboardManager cm = (ClipboardManager)
                    c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && host != null && !host.isEmpty()) {
                cm.setPrimaryClip(ClipData.newPlainText("dns_host", host));
            }
        } catch (Exception ignored) {}
    }

    private static String doneOrAlreadyText(Context c, DnsState.Target t, boolean already) {
        if (t == DnsState.Target.ON) {
            return c.getString(already ? R.string.already_on : R.string.done_on,
                    Prefs.profileName(c));
        }
        if (t == DnsState.Target.AUTOMATIC) {
            return c.getString(already ? R.string.already_auto : R.string.done_auto);
        }
        return c.getString(already ? R.string.already_off : R.string.done_off);
    }

    private static String turningText(Context c, DnsState.Target t) {
        if (t == DnsState.Target.ON) return c.getString(R.string.turning_on);
        if (t == DnsState.Target.AUTOMATIC) return c.getString(R.string.turning_auto);
        return c.getString(R.string.turning_off);
    }

    static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }
}
