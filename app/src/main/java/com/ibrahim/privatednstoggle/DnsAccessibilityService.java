package com.ibrahim.privatednstoggle;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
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
    private int scrolls, backs, optionTaps, saveTaps, writeTries, saveMissing, fieldDisabled;
    private String initialChecked = "";
    private static volatile boolean connected;
    public static boolean isConnected() { return connected; }
    @Override public void onServiceConnected() { connected = true; }
    @Override public boolean onUnbind(android.content.Intent intent) {
        connected = false; return super.onUnbind(intent);
    }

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
        scrolls = backs = optionTaps = saveTaps = writeTries = saveMissing = fieldDisabled = 0;
        initialChecked = "";
        DebugLog.add(this, "service started pending=" + pending + " host=" + wantHost);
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
        connected = false;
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
        DebugLog.add(this, "finish ok=" + ok + " msg=" + msg);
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

        DebugLog.dump(this, structureDump(roots));
        String signature = signature(roots);
        if (!signature.equals(lastSignature)) {
            lastSignature = signature;
            markProgress();
        }

        AccessibilityNodeInfo save = findSave(roots);
        List<OptionInfo> options = findOptions(roots, save);
        OptionInfo target = null;
        boolean hasProvider=false, hasOff=false, hasAuto=false;
        String checkedCat = "";
        for (OptionInfo o : options) {
            if (o.category == SettingsLabels.Category.PROVIDER) hasProvider=true;
            if (o.category == SettingsLabels.Category.OFF) hasOff=true;
            if (o.category == SettingsLabels.Category.AUTOMATIC) hasAuto=true;
            if (o.checked()) checkedCat = o.category.name();
            if (o.category == OptionSelection.targetCategory(wantOn)) target = o;
        }
        boolean hasEdit = !edits(roots).isEmpty();
        boolean dialogOrPage = (hasProvider || hasOff)
                && (save != null || hasAuto || hasEdit || (hasProvider && hasOff));
        if (dialogOrPage && initialChecked.isEmpty() && !checkedCat.isEmpty())
            initialChecked = checkedCat;
        // Never silently leave a different option selected by our tap:
        // if a forbidden option became checked that was not checked at
        // the start, stop at once, keep the dialog open, say so.
        if (dialogOrPage && optionTaps > 0 && !checkedCat.isEmpty()
                && !checkedCat.equals(initialChecked)
                && !checkedCat.equals(OptionSelection.targetCategory(wantOn).name())) {
            DebugLog.add(this, "wrong option became checked: " + checkedCat
                    + " initial=" + initialChecked);
            finish(false, getString(R.string.stopped_wrong_option, checkedCat));
            return;
        }
        DebugLog.add(this, "screen dialog=" + dialogOrPage + " provider="
                + hasProvider + " off=" + hasOff + " auto=" + hasAuto
                + " checked=" + checkedCat + " save=" + (save != null)
                + " edit=" + hasEdit);
        if (dialogOrPage) {
            handleDialog(roots, save, target);
            return;
        }
        if (saveTaps > 0 && !dialogOrPage) {
            // Save was tapped and the dialog is gone, but the real state
            // (checked at top of step) does not match yet: give Android a
            // short grace, then fail honestly instead of going Home.
            if (++fieldDisabled <= 4) { scheduleStep(1000); return; }
            finish(false, getString(R.string.stopped_verify_after_save));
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
                              AccessibilityNodeInfo save, OptionInfo option) {
        // Step 1-2: select ONLY the target option, verify its own radio.
        if (option == null) {
            if (++optionTaps >= MAX_OPTION_TAPS) {
                finish(false, getString(wantOn
                        ? R.string.stopped_no_hostname_option
                        : R.string.stopped_no_off_option));
                return;
            }
            DebugLog.add(this, "target option not found try=" + optionTaps);
            scheduleStep(800); return;
        }
        DebugLog.add(this, "target=" + option.category + " text=" + textOf(option.label)
                + " radio=" + (option.radio != null)
                + " checked=" + option.checked() + " ambiguous=" + option.ambiguous);
        if (!option.checked()) {
            if (option.ambiguous) {
                finish(false, getString(R.string.stopped_ambiguous_option));
                return;
            }
            if (optionTaps >= MAX_OPTION_TAPS) {
                finish(false, getString(R.string.stopped_option_not_selected));
                return;
            }
            optionTaps++;
            // Fresh nodes were read this step; bounds are current. The
            // next step re-reads the whole screen before any retry.
            tapOption(option, optionTaps);
            markProgress();
            scheduleStep(900);
            return;
        }
        // Step 3 (ON): hostname field only after provider radio checked.
        if (wantOn && !hostIsSet(roots)) {
            List<AccessibilityNodeInfo> fields = edits(roots);
            boolean anyEnabled = false;
            for (AccessibilityNodeInfo f : fields) if (f.isEnabled()) anyEnabled = true;
            if (!fields.isEmpty() && !anyEnabled) {
                if (++fieldDisabled >= 4) {
                    finish(false, getString(R.string.stopped_field_disabled));
                    return;
                }
                DebugLog.add(this, "hostname field disabled try=" + fieldDisabled);
                scheduleStep(800); return;
            }
            fieldDisabled = 0;
            if (writeTries >= MAX_WRITE_TRIES) {
                finish(false, getString(R.string.stopped_could_not_type));
                return;
            }
            writeTries++;
            boolean wrote = writeHost(roots);
            DebugLog.add(this, "writeHost try=" + writeTries + " result=" + wrote
                    + " readbackSet=" + hostIsSet(settingsRoots()));
            markProgress();
            scheduleStep(900);
            return;
        }
        // Step 4: Save, only with target checked (and hostname verified).
        if (save == null) {
            saveMissing++;
            DebugLog.add(this, "save not found try=" + saveMissing
                    + " (keyboard may hide it)");
            if (saveMissing == 2 || saveMissing == 4) {
                performGlobalAction(GLOBAL_ACTION_BACK); // hide keyboard
            } else if (!scrollForward(roots)) {
                swipeScreen();
            }
            if (saveMissing >= MAX_SAVE_TAPS) {
                finish(false, getString(R.string.stopped_save_not_found));
                return;
            }
            markProgress();
            scheduleStep(1000);
            return;
        }
        saveMissing = 0;
        if (saveTaps >= MAX_SAVE_TAPS) {
            finish(false, getString(R.string.stopped_save_not_closed));
            return;
        }
        saveTaps++;
        DebugLog.add(this, "tap Save try=" + saveTaps);
        tap(save, saveTaps % 2 == 0);
        markProgress();
        // Next step verifies dialog closed + real private_dns_mode /
        // private_dns_specifier; HOME only happens in finish(true).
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

    /** One dialog option: exact-label node + ITS OWN radio + row.
     *  Association is structural first (smallest ancestor containing the
     *  label and exactly one checkable), then row-band assignment via
     *  OptionSelection. Never first/nearest checkable in a multi-radio
     *  subtree — that was the v5.1 bug (Automatic's radio read/tapped
     *  as the provider radio, field stayed disabled). */
    private static final class OptionInfo {
        SettingsLabels.Category category;
        AccessibilityNodeInfo label, radio, row;
        boolean ambiguous;
        boolean checked() {
            if (label != null && label.isCheckable()) return label.isChecked();
            return radio != null && radio.isChecked();
        }
    }

    private List<OptionInfo> findOptions(List<AccessibilityNodeInfo> roots,
                                         AccessibilityNodeInfo save) {
        Rect saveBounds = null;
        if (save != null) { saveBounds = new Rect(); save.getBoundsInScreen(saveBounds); }
        List<AccessibilityNodeInfo> nodes = allNodes(roots);
        // Candidate label nodes: exact label (any supported language) or
        // checkable/clickable view-id match. Editable fields excluded —
        // a hostname EditText id contains "hostname" but is not an option.
        java.util.Map<SettingsLabels.Category, AccessibilityNodeInfo> labels =
                new java.util.EnumMap<>(SettingsLabels.Category.class);
        List<AccessibilityNodeInfo> radios = new ArrayList<>();
        for (AccessibilityNodeInfo n : nodes) {
            if (!visible(n)) continue;
            if (n.isCheckable()) radios.add(n);
            if (n.isEditable()) continue;
            SettingsLabels.Category cat = null;
            for (SettingsLabels.Category c : new SettingsLabels.Category[]{
                    SettingsLabels.Category.OFF, SettingsLabels.Category.AUTOMATIC,
                    SettingsLabels.Category.PROVIDER}) {
                if (SettingsLabels.matches(textOf(n), c)) { cat = c; break; }
            }
            if (cat == null && (n.isCheckable() || n.isClickable())) {
                SettingsLabels.Category byId =
                        SettingsLabels.classifyViewId(n.getViewIdResourceName());
                if (byId == SettingsLabels.Category.OFF
                        || byId == SettingsLabels.Category.AUTOMATIC
                        || byId == SettingsLabels.Category.PROVIDER) cat = byId;
            }
            if (cat == null) continue;
            Rect b = new Rect(); n.getBoundsInScreen(b);
            if (saveBounds != null && b.top >= saveBounds.top) continue;
            AccessibilityNodeInfo prev = labels.get(cat);
            // Prefer a checkable label node, then the smaller (tighter)
            // node; never prefer by screen position.
            if (prev == null || (n.isCheckable() && !prev.isCheckable())
                    || (n.isCheckable() == prev.isCheckable()
                        && area(b) < area(boundsOf(prev)))) {
                labels.put(cat, n);
            }
        }
        List<OptionInfo> out = new ArrayList<>();
        List<OptionSelection.Label> pureLabels = new ArrayList<>();
        List<OptionInfo> ordered = new ArrayList<>();
        for (java.util.Map.Entry<SettingsLabels.Category, AccessibilityNodeInfo> e
                : labels.entrySet()) {
            OptionInfo o = new OptionInfo();
            o.category = e.getKey(); o.label = e.getValue();
            Rect b = boundsOf(o.label);
            pureLabels.add(new OptionSelection.Label(o.category,
                    new OptionSelection.Box(b.top, b.bottom)));
            ordered.add(o);
        }
        List<OptionSelection.Box> pureRadios = new ArrayList<>();
        for (AccessibilityNodeInfo r : radios) {
            Rect b = boundsOf(r);
            pureRadios.add(new OptionSelection.Box(b.top, b.bottom));
        }
        for (int i = 0; i < ordered.size(); i++) {
            OptionInfo o = ordered.get(i);
            if (o.label.isCheckable()) {
                o.radio = o.label; o.row = o.label;
            } else {
                // Structural: smallest ancestor with exactly one radio
                // and no other option label.
                o.row = singleRadioRow(o.label, o.category);
                if (o.row != null) o.radio = onlyCheckable(o.row);
                if (o.radio == null) {
                    int idx = OptionSelection.chooseRadio(pureLabels, i, pureRadios);
                    if (idx >= 0) { o.radio = radios.get(idx); o.row = commonRow(o); }
                    else o.ambiguous = !radios.isEmpty();
                }
            }
            out.add(o);
        }
        return out;
    }

    private static Rect boundsOf(AccessibilityNodeInfo n) {
        Rect r = new Rect(); n.getBoundsInScreen(r); return r;
    }
    private static long area(Rect r) { return (long) r.width() * r.height(); }

    private AccessibilityNodeInfo singleRadioRow(AccessibilityNodeInfo label,
            SettingsLabels.Category own) {
        AccessibilityNodeInfo p = label.getParent();
        for (int depth = 0; depth < 5 && p != null; depth++) {
            List<AccessibilityNodeInfo> sub = new ArrayList<>();
            collect(p, sub, new int[]{400});
            int checkables = 0; boolean otherLabel = false;
            for (AccessibilityNodeInfo c : sub) {
                if (c.isCheckable()) checkables++;
                for (SettingsLabels.Category c2 : new SettingsLabels.Category[]{
                        SettingsLabels.Category.OFF, SettingsLabels.Category.AUTOMATIC,
                        SettingsLabels.Category.PROVIDER})
                    if (c2 != own && SettingsLabels.matches(textOf(c), c2))
                        otherLabel = true;
            }
            if (checkables == 1 && !otherLabel) return p;
            if (checkables > 1 || otherLabel) return null;
            p = p.getParent();
        }
        return null;
    }

    private AccessibilityNodeInfo onlyCheckable(AccessibilityNodeInfo row) {
        List<AccessibilityNodeInfo> sub = new ArrayList<>();
        collect(row, sub, new int[]{400});
        AccessibilityNodeInfo found = null;
        for (AccessibilityNodeInfo c : sub) if (c.isCheckable()) {
            if (found != null) return null;
            found = c;
        }
        return found;
    }

    private AccessibilityNodeInfo commonRow(OptionInfo o) {
        // Row = label's parent (bounded tap target); never the dialog.
        AccessibilityNodeInfo p = o.label.getParent();
        return p != null ? p : o.label;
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
            CharSequence h = n.getHintText();
            if (DebugLog.hostTextMatches(t == null ? null : t.toString(),
                    h == null ? null : h.toString(), wantHost)) return true;
        }
        return false;
    }

    private boolean writeHost(List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo n : edits(roots)) {
            if (!n.isEnabled()) continue;
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            Bundle sel = new Bundle();
            sel.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0);
            CharSequence cur = n.getText();
            sel.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                    cur == null ? 0 : cur.length());
            n.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel);
            Bundle args = new Bundle();
            args.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    wantHost);
            boolean ok = n.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            n.refresh();
            if (ok && hostIsSet(settingsRoots())) return true;
            // Clipboard paste fallback (restore old clip after).
            try {
                ClipboardManager cm = (ClipboardManager)
                        getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData old = cm == null ? null : cm.getPrimaryClip();
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("host", wantHost));
                    n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                    n.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel);
                    ok = n.performAction(AccessibilityNodeInfo.ACTION_PASTE);
                    n.refresh();
                    if (old != null) cm.setPrimaryClip(old);
                    if (ok && hostIsSet(settingsRoots())) return true;
                }
            } catch (Exception e) {
                DebugLog.add(this, "paste fallback failed: " + e);
            }
        }
        return hostIsSet(settingsRoots());
    }

    private String structureDump(List<AccessibilityNodeInfo> roots) {
        StringBuilder sb = new StringBuilder();
        for (AccessibilityNodeInfo n : allNodes(roots)) {
            sb.append("text=").append(textOf(n))
              .append(" id=").append(n.getViewIdResourceName())
              .append(" class=").append(n.getClassName())
              .append(" checkable=").append(n.isCheckable())
              .append(" checked=").append(n.isChecked())
              .append(" editable=").append(n.isEditable())
              .append(" clickable=").append(n.isClickable())
              .append("\n");
            if (sb.length() > 19000) break;
        }
        return sb.toString();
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

    private void tapOption(OptionInfo o, int attempt) {
        // Hard guard: never tap Automatic, and never the opposite option.
        if (OptionSelection.isForbidden(wantOn, o.category)) {
            DebugLog.add(this, "REFUSED forbidden tap category=" + o.category);
            return;
        }
        OptionSelection.TapMethod m = OptionSelection.tapMethod(attempt);
        DebugLog.add(this, "tapOption attempt=" + attempt + " method=" + m
                + " category=" + o.category + " labelBounds=" + boundsOf(o.label)
                + " radioBounds=" + (o.radio == null ? "null" : boundsOf(o.radio)));
        switch (m) {
            case RADIO_CLICK:
                if (o.radio != null && clickWithin(o.radio, o.row)) return;
                if (clickWithin(o.label, o.row)) return;
                break;
            case ROW_CLICK:
                if (o.row != null && clickWithin(o.row, o.row)) return;
                if (clickWithin(o.label, o.row)) return;
                break;
            case PARENT_CLICK: {
                AccessibilityNodeInfo p = o.radio != null
                        ? o.radio.getParent() : o.label.getParent();
                if (p != null && clickWithin(p, o.row)) return;
                if (o.row != null && clickWithin(o.row, o.row)) return;
                break;
            }
            case RADIO_GESTURE:
                if (o.radio != null) {
                    Rect r = boundsOf(o.radio);
                    if (r.width() > 0) { gesture(r.centerX(), r.centerY()); return; }
                }
                break;
            case ROW_GESTURE:
                if (o.row != null) {
                    Rect r = boundsOf(o.row);
                    if (r.width() > 0) { gesture(r.centerX(), r.centerY()); return; }
                }
                break;
            default: // LABEL_GESTURE
                Rect r = boundsOf(o.label);
                if (r.width() > 0) { gesture(r.centerX(), r.centerY()); return; }
        }
        // Fallback within the same row only.
        if (o.radio != null) {
            Rect r = boundsOf(o.radio);
            if (r.width() > 0) gesture(r.centerX(), r.centerY());
        }
    }

    /** ACTION_CLICK on node or a clickable ancestor, but never climbing
     *  above the option row (climbing to the dialog container can select
     *  the currently-checked Automatic row). */
    private boolean clickWithin(AccessibilityNodeInfo node,
                                AccessibilityNodeInfo boundary) {
        AccessibilityNodeInfo n = node;
        for (int i = 0; i < 6 && n != null; i++) {
            String t = textOf(n);
            if (SettingsLabels.matches(t, SettingsLabels.Category.AUTOMATIC)
                    || (wantOn && SettingsLabels.matches(t, SettingsLabels.Category.OFF))
                    || (!wantOn && SettingsLabels.matches(t, SettingsLabels.Category.PROVIDER))) {
                return false;
            }
            if (n.isClickable()
                    && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            if (n == boundary) break;
            n = n.getParent();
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
