package com.ibrahim.privatednstoggle;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Layer 2: accessibility automation inside the Settings app only.
 *
 *  - Restricted to Settings packages in accessibility_config.xml and
 *    re-checked here at runtime; events from other apps are ignored.
 *  - Only runs after the user presses ON/OFF (a fresh "pending" request).
 *  - Matches controls by multi-language label, view-id and structure
 *    (checkable radio rows, editable hostname field, button class).
 *  - Waits on window-change events instead of fixed polling delays; a
 *    single re-check is scheduled after each action in case no event
 *    arrives. There is no fixed total time cap: a progress watchdog
 *    gives up only after 90s with no progress, with a manual-steps
 *    fallback message, leaving the user in Settings.
 *  - Verifies the real Settings.Global state before claiming success.
 *  - Never taps Install/Update or anything outside Settings. */
public class DnsAccessibilityService extends AccessibilityService {

    /** Keep in sync with res/xml/accessibility_config.xml packageNames. */
    static final Set<String> SETTINGS_PACKAGES = new HashSet<>();
    static {
        String[] pkgs = {
            "com.android.settings", "com.samsung.android.settings",
            "com.miui.settings", "com.xiaomi.settings",
            "com.coloros.settings", "com.oppo.settings",
            "com.realme.settings", "com.oneplus.settings",
            "com.vivo.settings", "com.iqoo.settings",
            "com.huawei.settings", "com.hihonor.settings",
            "com.motorola.settings", "com.lge.settings",
            "com.sony.settings", "com.sonymobile.settings",
            "com.asus.settings", "com.nothing.settings",
            "com.transsion.settings", "com.infinix.settings",
            "com.google.android.settings"
        };
        for (String p : pkgs) SETTINGS_PACKAGES.add(p);
    }

    static final long PROGRESS_TIMEOUT_MS = 90_000;
    static final long PENDING_FRESH_MS = 120_000;
    static final int MAX_OPTION_TAPS = 8;
    static final int MAX_SAVE_TAPS = 8;
    static final int MAX_WRITE_TRIES = 8;
    static final int MAX_SCROLLS = 10;
    static final int MAX_BACKS = 3;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private boolean wantOn;
    private String wantHost = "";
    private long lastProgressAt;
    private long lastRowTapAt;
    private long lastNavTapAt;
    private String lastNavLabel = "";
    private String lastSignature = "";
    private int scrolls, backs, optionTaps, saveTaps, writeTries;

    private final Runnable stepRunnable = () -> {
        if (!running) return;
        try { step(); } catch (Exception ignored) {}
    };
    private final Runnable watchdogRunnable = new Runnable() {
        public void run() {
            if (!running) return;
            if (System.currentTimeMillis() - lastProgressAt > PROGRESS_TIMEOUT_MS) {
                finish(false, getString(R.string.automation_timeout));
                return;
            }
            handler.postDelayed(this, 10_000);
        }
    };

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !SETTINGS_PACKAGES.contains(pkg.toString())) return;

        if (running) {
            // Window changed: act on the new screen (debounced settle).
            scheduleStep(300);
            return;
        }
        SharedPreferences p = Prefs.get(this);
        String pending = p.getString(Prefs.KEY_PENDING, null);
        if (pending == null) return;
        if (System.currentTimeMillis() - p.getLong(Prefs.KEY_PENDING_AT, 0)
                > PENDING_FRESH_MS) {
            p.edit().remove(Prefs.KEY_PENDING)
                    .remove(Prefs.KEY_ACTIVE_AT).apply();
            return;
        }
        p.edit().remove(Prefs.KEY_PENDING).apply();
        wantOn = "on".equals(pending);
        String host = p.getString(Prefs.KEY_PENDING_HOST, null);
        wantHost = (host != null && DnsProfiles.isValidHostname(host))
                ? host : Prefs.host(this);
        running = true;
        scrolls = backs = optionTaps = saveTaps = writeTries = 0;
        lastNavLabel = "";
        lastSignature = "";
        lastRowTapAt = 0;
        markProgress();
        handler.postDelayed(watchdogRunnable, 10_000);
        scheduleStep(300);
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        running = false;
        handler.removeCallbacks(stepRunnable);
        handler.removeCallbacks(watchdogRunnable);
        super.onDestroy();
    }

    private void scheduleStep(long delayMs) {
        handler.removeCallbacks(stepRunnable);
        handler.postDelayed(stepRunnable, delayMs);
    }

    private void markProgress() {
        lastProgressAt = System.currentTimeMillis();
    }

    private void finish(boolean ok, String msg) {
        running = false;
        handler.removeCallbacks(stepRunnable);
        handler.removeCallbacks(watchdogRunnable);
        Prefs.get(this).edit()
                .remove(Prefs.KEY_PENDING)
                .remove(Prefs.KEY_ACTIVE_AT)
                .apply();
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        DnsWidget.updateAll(this);
        if (ok) performGlobalAction(GLOBAL_ACTION_HOME);
        // On failure the user stays in Settings to finish manually.
    }

    private void step() {
        // Verify-after-change / already-done check on the real state.
        if (DnsController.readState(this).verify(wantOn, wantHost)) {
            finish(true, wantOn
                    ? getString(R.string.done_on, Prefs.profileName(this))
                    : getString(R.string.done_off));
            return;
        }

        List<AccessibilityNodeInfo> roots = settingsRoots();
        if (roots.isEmpty()) { scheduleStep(1200); return; }

        String signature = signature(roots);
        if (!signature.equals(lastSignature)) {
            lastSignature = signature;
            markProgress();
        }

        AccessibilityNodeInfo save = findSave(roots);
        AccessibilityNodeInfo provider = findOption(roots,
                SettingsLabels.Category.PROVIDER, save);
        AccessibilityNodeInfo off = findOption(roots,
                SettingsLabels.Category.OFF, save);
        AccessibilityNodeInfo automatic = findOption(roots,
                SettingsLabels.Category.AUTOMATIC, save);
        boolean hasEdit = !edits(roots).isEmpty();
        boolean dialogOrPage = (provider != null || off != null)
                && (save != null || automatic != null || hasEdit
                    || (provider != null && off != null));

        if (dialogOrPage) {
            handleDialog(roots, save, wantOn ? provider : off);
            return;
        }

        // "Private DNS" row (label or view-id), not the provider option.
        AccessibilityNodeInfo row = findPrivateDnsRow(roots);
        if (row != null) {
            if (System.currentTimeMillis() - lastRowTapAt < 3000) {
                scheduleStep(1200); // dialog/page is opening
                return;
            }
            lastRowTapAt = System.currentTimeMillis();
            tap(row, false);
            markProgress();
            scheduleStep(1500);
            return;
        }

        // Navigation rows towards Network/Connections (label priority).
        for (String label : SettingsLabels.NAV) {
            if (label.equals(lastNavLabel)
                    && System.currentTimeMillis() - lastNavTapAt < 4000) continue;
            AccessibilityNodeInfo nav = findByExactLabel(roots, label);
            if (nav != null) {
                tap(nav, false);
                lastNavLabel = label;
                lastNavTapAt = System.currentTimeMillis();
                scrolls = 0;
                markProgress();
                scheduleStep(1500);
                return;
            }
        }

        if (scrolls < MAX_SCROLLS) {
            scrolls++;
            if (!scrollForward(roots)) swipeScreen();
            markProgress();
            scheduleStep(1200);
            return;
        }
        if (backs < MAX_BACKS) {
            backs++;
            scrolls = 0;
            lastNavLabel = "";
            performGlobalAction(GLOBAL_ACTION_BACK);
            markProgress();
            scheduleStep(1500);
            return;
        }
        finish(false, getString(R.string.automation_not_found));
    }

    private void handleDialog(List<AccessibilityNodeInfo> roots,
                              AccessibilityNodeInfo save,
                              AccessibilityNodeInfo option) {
        if (option == null) { scheduleStep(1200); return; }

        if (!isChecked(option)) {
            if (optionTaps >= MAX_OPTION_TAPS) {
                finish(false, getString(R.string.automation_not_found));
                return;
            }
            optionTaps++;
            tap(option, optionTaps % 2 == 0);
            markProgress();
            scheduleStep(1200);
            return;
        }

        if (wantOn && !hostIsSet(roots)) {
            if (writeTries >= MAX_WRITE_TRIES) {
                finish(false, getString(R.string.verify_failed));
                return;
            }
            writeTries++;
            writeHost(roots);
            markProgress();
            scheduleStep(1200);
            return;
        }

        if (save == null) {
            // Full-screen page with no Save: selection may apply at once.
            // The verify check at the top of step() decides success.
            scheduleStep(1500);
            return;
        }
        if (saveTaps >= MAX_SAVE_TAPS) {
            finish(false, getString(R.string.verify_failed));
            return;
        }
        saveTaps++;
        tap(save, saveTaps % 2 == 0);
        markProgress();
        // Window events normally drive the next step; this re-check also
        // runs the real-state verification after the dialog closes.
        scheduleStep(1500);
    }

    // ---- node search -------------------------------------------------

    private List<AccessibilityNodeInfo> settingsRoots() {
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (AccessibilityWindowInfo w : windows) {
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r != null && r.getPackageName() != null
                            && SETTINGS_PACKAGES.contains(
                                    r.getPackageName().toString())) {
                        out.add(r);
                    }
                }
            }
        } catch (Exception ignored) {}
        if (out.isEmpty()) {
            AccessibilityNodeInfo r = getRootInActiveWindow();
            if (r != null && r.getPackageName() != null
                    && SETTINGS_PACKAGES.contains(r.getPackageName().toString())) {
                out.add(r);
            }
        }
        return out;
    }

    private void collect(AccessibilityNodeInfo node,
                         List<AccessibilityNodeInfo> out, int[] budget) {
        if (node == null || budget[0]-- <= 0) return;
        out.add(node);
        for (int i = 0; i < node.getChildCount(); i++) {
            collect(node.getChild(i), out, budget);
        }
    }

    private List<AccessibilityNodeInfo> allNodes(
            List<AccessibilityNodeInfo> roots) {
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        int[] budget = {2500};
        for (AccessibilityNodeInfo r : roots) collect(r, out, budget);
        return out;
    }

    private static boolean visible(AccessibilityNodeInfo n) {
        if (!n.isVisibleToUser()) return false;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        return r.width() > 0 && r.height() > 0;
    }

    private static String textOf(AccessibilityNodeInfo n) {
        CharSequence t = n.getText();
        if (t != null && t.length() > 0) return t.toString();
        CharSequence d = n.getContentDescription();
        return d == null ? null : d.toString();
    }

    /** Option node by label or view-id; prefers checkable rows and,
     *  when a Save button exists, options above it. */
    private AccessibilityNodeInfo findOption(List<AccessibilityNodeInfo> roots,
            SettingsLabels.Category cat, AccessibilityNodeInfo save) {
        Rect saveBounds = null;
        if (save != null) {
            saveBounds = new Rect();
            save.getBoundsInScreen(saveBounds);
        }
        AccessibilityNodeInfo best = null;
        int bestScore = -1;
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            if (!visible(n)) continue;
            boolean byLabel = SettingsLabels.matches(textOf(n), cat);
            boolean byId = SettingsLabels.classifyViewId(
                    n.getViewIdResourceName()) == cat;
            if (!byLabel && !byId) continue;
            Rect b = new Rect();
            n.getBoundsInScreen(b);
            if (saveBounds != null && b.top >= saveBounds.top) continue;
            int score = b.top;
            if (checkableNear(n)) score += 100_000;
            if (byLabel && byId) score += 10_000;
            if (score > bestScore) { bestScore = score; best = n; }
        }
        return best;
    }

    private AccessibilityNodeInfo findSave(List<AccessibilityNodeInfo> roots) {
        AccessibilityNodeInfo best = null;
        int bestScore = -1;
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            if (!visible(n) || !n.isEnabled()) continue;
            boolean byLabel = SettingsLabels.matches(
                    textOf(n), SettingsLabels.Category.SAVE);
            boolean byId = SettingsLabels.classifyViewId(
                    n.getViewIdResourceName()) == SettingsLabels.Category.SAVE;
            if (!byLabel && !byId) continue;
            CharSequence cls = n.getClassName();
            boolean isButton = cls != null
                    && cls.toString().contains("Button");
            // A bare "OK"/"Done" text that is not a button is not Save.
            if (!isButton && !n.isClickable() && !byId) continue;
            int score = (isButton ? 100_000 : 0) + (byLabel ? 10_000 : 0);
            if (score > bestScore) { bestScore = score; best = n; }
        }
        return best;
    }

    private AccessibilityNodeInfo findPrivateDnsRow(
            List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            if (!visible(n)) continue;
            if (SettingsLabels.isPrivateDnsRow(textOf(n))) return n;
            if (SettingsLabels.classifyViewId(n.getViewIdResourceName())
                    == SettingsLabels.Category.PRIVATE_DNS) return n;
        }
        return null;
    }

    private AccessibilityNodeInfo findByExactLabel(
            List<AccessibilityNodeInfo> roots, String label) {
        String want = SettingsLabels.normalize(label);
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            if (!visible(n)) continue;
            String t = textOf(n);
            if (t != null && want.equals(SettingsLabels.normalize(t))) return n;
        }
        return null;
    }

    private List<AccessibilityNodeInfo> edits(List<AccessibilityNodeInfo> roots) {
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            if (n.isEditable() && visible(n)) {
                Rect b = new Rect();
                n.getBoundsInScreen(b);
                if (b.height() <= 300) out.add(n);
            }
        }
        return out;
    }

    private boolean hostIsSet(List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo n : edits(roots)) {
            CharSequence t = n.getText();
            if (t != null && t.toString().trim().equalsIgnoreCase(wantHost)) {
                return true;
            }
        }
        return false;
    }

    private void writeHost(List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo n : edits(roots)) {
            Bundle args = new Bundle();
            args.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    wantHost);
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                return;
            }
        }
    }

    private String signature(List<AccessibilityNodeInfo> roots) {
        StringBuilder sb = new StringBuilder();
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            String t = textOf(n);
            if (t != null) sb.append(t).append('|');
            if (sb.length() > 4000) break;
        }
        return String.valueOf(sb.toString().hashCode());
    }

    // ---- node state / actions ----------------------------------------

    private boolean checkableNear(AccessibilityNodeInfo n) {
        if (n.isCheckable()) return true;
        AccessibilityNodeInfo p = n.getParent();
        if (p == null) return false;
        if (p.isCheckable()) return true;
        for (int i = 0; i < p.getChildCount(); i++) {
            AccessibilityNodeInfo c = p.getChild(i);
            if (c != null && c.isCheckable()) return true;
        }
        return false;
    }

    private boolean isChecked(AccessibilityNodeInfo n) {
        if (n.isChecked() || n.isSelected()) return true;
        AccessibilityNodeInfo p = n.getParent();
        if (p != null) {
            if (p.isChecked() || p.isSelected()) return true;
            Rect nr = new Rect();
            n.getBoundsInScreen(nr);
            for (int i = 0; i < p.getChildCount(); i++) {
                AccessibilityNodeInfo c = p.getChild(i);
                if (c == null || !c.isCheckable()) continue;
                Rect cr = new Rect();
                c.getBoundsInScreen(cr);
                if (Math.abs(cr.centerY() - nr.centerY())
                        < Math.max(nr.height(), 60)) {
                    return c.isChecked();
                }
            }
        }
        CharSequence d = n.getContentDescription();
        if (d != null) {
            String s = d.toString().toLowerCase(java.util.Locale.ROOT);
            return s.contains("selected") && !s.contains("not selected");
        }
        return false;
    }

    private void tap(AccessibilityNodeInfo node, boolean forceGesture) {
        if (!forceGesture) {
            AccessibilityNodeInfo n = node;
            for (int i = 0; i < 6 && n != null; i++) {
                if (n.isClickable()
                        && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return;
                }
                n = n.getParent();
            }
        }
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        gesture(r.centerX(), r.centerY());
    }

    private boolean scrollForward(List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            if (n.isScrollable() && n.performAction(
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                return true;
            }
        }
        return false;
    }

    private void gesture(int x, int y) {
        Path p = new Path();
        p.moveTo(x, y);
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 60))
                .build(), null, null);
    }

    private void swipeScreen() {
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        Path p = new Path();
        p.moveTo(w / 2f, h * 0.75f);
        p.lineTo(w / 2f, Math.max(0, h * 0.75f - 700));
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 250))
                .build(), null, null);
    }
}
