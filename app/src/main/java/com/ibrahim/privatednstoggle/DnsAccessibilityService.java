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
 *  Structure-first (v5.3, see DialogLogic): the Private DNS dialog is
 *  detected by 3 radio-like nodes in one Settings window (or an editable
 *  field plus a positive button), options are mapped by on-screen order
 *  (Off, Automatic, Provider hostname), labels/view-IDs only confirm,
 *  visibility is bounds-only, and checked state comes from the real
 *  radio node. A node inside an open dialog is never tapped as the
 *  "Private DNS" settings row (the v5.2 title-tap loop). Every phase is
 *  bounded: after a few retries automation stops, leaves the dialog
 *  open, and shows which step failed. There is no silent long wait.
 *  Home is shown only after the dialog closed and the real
 *  Settings.Global state verified. Never taps Install/Update or
 *  anything outside Settings. */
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

    static final long PENDING_FRESH_MS = 120_000;
    static final int MAX_STEPS = 120;
    static final int MAX_DIALOG_READS = 4;
    static final int MAX_FIELD_WAITS = 6;
    static final int MAX_WRITE_TRIES = 2;
    static final int MAX_SAVE_TAPS = 4;
    static final int MAX_VERIFY_READS = 4;
    static final int MAX_ROW_TAPS = 4;
    static final int MAX_NAV_TAPS = 12;
    static final int MAX_SCROLLS = 10;
    static final int MAX_BACKS = 3;
    static final int MAX_NO_ROOTS = 6;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private boolean wantOn;
    private String wantHost = "";
    private long lastRowTapAt;
    private long lastNavTapAt;
    private String lastNavLabel = "";
    private int steps, noRoots, dialogBadReads, optionAttempts;
    private int fieldWaits, writeTries, saveSearches, saveTaps;
    private int verifyReads, rowTaps, navTaps, scrolls, backs;
    private int initialCheckedIndex = -2;
    private boolean targetWasChecked;

    /** Real running state: set in onServiceConnected, cleared in
     *  onUnbind/onDestroy. The enabled-services setting alone can say
     *  ON while the service is not actually running after an update. */
    private static volatile boolean connected;
    public static boolean isConnected() { return connected; }
    @Override public void onServiceConnected() { connected = true; }
    @Override public boolean onUnbind(android.content.Intent intent) {
        connected = false;
        return super.onUnbind(intent);
    }

    private final Runnable stepRunnable = () -> {
        if (!running) return;
        try {
            step();
        } catch (Exception e) {
            DebugLog.add(this, "unexpected error: " + e);
            finish(false, getString(R.string.stopped_unexpected));
        }
    };

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !SETTINGS_PACKAGES.contains(pkg.toString())) return;
        if (running) {
            scheduleStep(300); // window changed: re-read the new screen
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
        steps = noRoots = dialogBadReads = optionAttempts = 0;
        fieldWaits = writeTries = saveSearches = saveTaps = 0;
        verifyReads = rowTaps = navTaps = scrolls = backs = 0;
        initialCheckedIndex = -2;
        targetWasChecked = false;
        lastNavLabel = "";
        lastRowTapAt = 0;
        DebugLog.add(this, "service started pending=" + pending
                + " host=" + wantHost);
        scheduleStep(300);
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        connected = false;
        running = false;
        handler.removeCallbacks(stepRunnable);
        super.onDestroy();
    }

    private void scheduleStep(long delayMs) {
        handler.removeCallbacks(stepRunnable);
        handler.postDelayed(stepRunnable, delayMs);
    }

    private void finish(boolean ok, String msg) {
        running = false;
        handler.removeCallbacks(stepRunnable);
        Prefs.get(this).edit()
                .remove(Prefs.KEY_PENDING)
                .remove(Prefs.KEY_ACTIVE_AT)
                .apply();
        DebugLog.add(this, "finish ok=" + ok + " msg=" + msg);
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        DnsWidget.updateAll(this);
        if (ok) performGlobalAction(GLOBAL_ACTION_HOME);
        // On failure the dialog/screen is left open to finish manually.
    }

    private void step() {
        if (++steps > MAX_STEPS) {
            finish(false, getString(R.string.stopped_too_many_steps));
            return;
        }
        // Real-state shortcut / verify-after-change. Home only from here
        // (finish(true)) or not at all.
        DnsState real = DnsController.readState(this);
        if (real.verify(wantOn, wantHost)) {
            DebugLog.add(this, "real state verified " + real.describe());
            finish(true, wantOn
                    ? getString(R.string.done_on, Prefs.profileName(this))
                    : getString(R.string.done_off));
            return;
        }

        List<ANode> roots = snapshotRoots();
        if (roots.isEmpty()) {
            if (++noRoots >= MAX_NO_ROOTS) {
                finish(false, getString(R.string.stopped_no_settings_screen));
                return;
            }
            DebugLog.add(this, "no Settings window yet try=" + noRoots);
            scheduleStep(800);
            return;
        }
        noRoots = 0;
        DebugLog.dump(this, structureDump(roots));

        DialogLogic.Dialog dialog = DialogLogic.detect(asNodes(roots));
        if (dialog != null) {
            handleDialog(dialog);
            return;
        }

        // Dialog closed after Save (or after selecting in an auto-apply
        // dialog): short bounded grace for the real state, then honest
        // failure. Never Home on an unverified change.
        if (saveTaps > 0 || targetWasChecked) {
            if (++verifyReads <= MAX_VERIFY_READS) {
                DebugLog.add(this, "dialog gone, verifying real state try="
                        + verifyReads);
                scheduleStep(1000);
                return;
            }
            finish(false, getString(R.string.stopped_verify_after_save));
            return;
        }

        // Not in the dialog: find the "Private DNS" row. DialogLogic
        // guarantees a dialog/title node is never treated as the row.
        ANode row = findPrivateDnsRow(roots);
        if (row != null) {
            if (System.currentTimeMillis() - lastRowTapAt < 3000) {
                scheduleStep(1000); // dialog/page is opening
                return;
            }
            if (rowTaps >= MAX_ROW_TAPS) {
                finish(false, getString(R.string.stopped_could_not_open_dialog));
                return;
            }
            rowTaps++;
            lastRowTapAt = System.currentTimeMillis();
            DebugLog.add(this, "tap Private DNS row try=" + rowTaps
                    + " text=" + row.text() + " bounds=" + row.bounds());
            tapNodeOrGesture(row);
            scheduleStep(1500);
            return;
        }

        for (String label : SettingsLabels.NAV) {
            if (label.equals(lastNavLabel)
                    && System.currentTimeMillis() - lastNavTapAt < 4000) {
                continue;
            }
            ANode nav = findByExactLabel(roots, label);
            if (nav != null) {
                if (navTaps >= MAX_NAV_TAPS) break;
                navTaps++;
                DebugLog.add(this, "tap nav row " + label + " try=" + navTaps);
                tapNodeOrGesture(nav);
                lastNavLabel = label;
                lastNavTapAt = System.currentTimeMillis();
                scrolls = 0;
                scheduleStep(1500);
                return;
            }
        }

        if (scrolls < MAX_SCROLLS) {
            scrolls++;
            if (!scrollForward(roots)) swipeScreen();
            scheduleStep(1200);
            return;
        }
        if (backs < MAX_BACKS) {
            backs++;
            scrolls = 0;
            lastNavLabel = "";
            performGlobalAction(GLOBAL_ACTION_BACK);
            scheduleStep(1500);
            return;
        }
        finish(false, getString(R.string.automation_not_found));
    }

    private void handleDialog(DialogLogic.Dialog dialog) {
        int checked = dialog.checkedIndex();
        DebugLog.add(this, "dialog window=" + dialog.window
                + " byStructure=" + dialog.byStructure
                + " kind=" + dialog.optionKind
                + " options=" + dialog.options.size()
                + " radios=" + dialog.radios.size()
                + " checkedIndex=" + checked
                + " labels=" + dialog.labelCategories
                + " labelDisagreesWithOrder=" + dialog.labelDisagreesWithOrder
                + " editable=" + (dialog.editable != null
                        ? "enabled=" + dialog.editable.enabled() : "null")
                + " save=" + (dialog.save != null));
        if (dialog.labelDisagreesWithOrder) {
            DebugLog.add(this, "labels disagree with order; trusting order "
                    + "(Off, Automatic, Provider)");
        }
        if (!dialog.hasThreeOptions()) {
            // Named, bounded failure — never a silent retry loop, and
            // never fall through to tapping the dialog title.
            if (++dialogBadReads >= MAX_DIALOG_READS) {
                finish(false, getString(wantOn
                        ? R.string.stopped_could_not_select_provider
                        : R.string.stopped_could_not_select_off));
                return;
            }
            DebugLog.add(this, "dialog without 3 options, re-read try="
                    + dialogBadReads);
            scheduleStep(800);
            return;
        }
        dialogBadReads = 0;
        if (initialCheckedIndex == -2) initialCheckedIndex = checked;
        int targetIndex = dialog.targetIndex(wantOn);
        // Never silently leave a different option selected by our tap.
        if (optionAttempts > 0 && checked >= 0
                && initialCheckedIndex >= 0
                && checked != initialCheckedIndex
                && checked != targetIndex) {
            DebugLog.add(this, "wrong option became checked index=" + checked
                    + " initial=" + initialCheckedIndex);
            finish(false, getString(R.string.stopped_wrong_option,
                    DialogLogic.Dialog.categoryForIndex(checked).name()));
            return;
        }

        // 1) Select ONLY the target option (3rd for ON, 1st for OFF).
        // Row mode with no readable Selected markers: after clicking
        // the exact target row + both gestures, OFF proceeds to Save
        // and real-state verification decides (ON is gated by the
        // hostname field becoming enabled instead).
        boolean selectionUnverifiable = dialog.rowMode()
                && !dialog.selectionKnown() && optionAttempts >= 3
                && !wantOn;
        if (selectionUnverifiable) {
            DebugLog.add(this, "row selection marker unreadable after "
                    + optionAttempts + " attempts on target row; "
                    + "proceeding to Save + real-state verify");
        }
        if (!dialog.targetChecked(wantOn) && !selectionUnverifiable) {
            if (!DialogLogic.shouldRetryOption(optionAttempts)) {
                finish(false, getString(wantOn
                        ? R.string.stopped_could_not_select_provider
                        : R.string.stopped_could_not_select_off));
                return;
            }
            optionAttempts++;
            DialogLogic.TapMethod method = DialogLogic.tapMethod(
                    optionAttempts, dialog.rowMode());
            ANode target = (ANode) dialog.targetOption(wantOn);
            DebugLog.add(this, "select target index=" + targetIndex
                    + " attempt=" + optionAttempts + " method=" + method
                    + " kind=" + dialog.optionKind
                    + " bounds=" + target.bounds()
                    + " id=" + target.viewId()
                    + " text=" + target.text());
            boolean acted = false;
            switch (method) {
                case RADIO_CLICK:
                case OPTION_ROW_CLICK:
                    acted = target.info.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK);
                    break;
                case ROW_CLICK: {
                    DialogLogic.Node row =
                            DialogLogic.clickableRowParent(target);
                    if (row != null) {
                        acted = ((ANode) row).info.performAction(
                                AccessibilityNodeInfo.ACTION_CLICK);
                    }
                    break;
                }
                case RADIO_GESTURE:
                case ROW_GESTURE_CENTRE:
                    gesture(target.centerX(), target.centerY());
                    acted = true;
                    break;
                case ROW_GESTURE_LEFT:
                    gesture(DialogLogic.rowGestureLeftX(target),
                            DialogLogic.rowGestureY(target));
                    acted = true;
                    break;
            }
            DebugLog.add(this, "tap acted=" + acted
                    + "; re-reading screen to verify checked");
            scheduleStep(900); // re-read before any retry
            return;
        }
        targetWasChecked = true;

        // 2) ON: hostname field, only after the provider radio is checked.
        ANode field = (ANode) dialog.editable;
        if (wantOn) {
            String hint = field == null ? null : field.hint();
            DialogLogic.FieldAction action =
                    DialogLogic.fieldAction(field, hint, wantHost);
            DebugLog.add(this, "field action=" + action
                    + " text=" + (field == null ? null : field.text())
                    + " hint=" + hint);
            switch (action) {
                case NO_FIELD:
                    if (++fieldWaits >= MAX_FIELD_WAITS) {
                        finish(false, getString(
                                R.string.stopped_no_hostname_field));
                        return;
                    }
                    scheduleStep(800);
                    return;
                case WAIT_ENABLED:
                    if (++fieldWaits >= MAX_FIELD_WAITS) {
                        finish(false, getString(
                                R.string.stopped_field_disabled));
                        return;
                    }
                    DebugLog.add(this, "field disabled, waiting try="
                            + fieldWaits);
                    scheduleStep(800);
                    return;
                case TYPE:
                    fieldWaits = 0;
                    if (writeTries >= MAX_WRITE_TRIES) {
                        finish(false, getString(
                                R.string.stopped_could_not_type));
                        return;
                    }
                    writeTries++;
                    boolean wrote = writeHost(field);
                    DebugLog.add(this, "writeHost try=" + writeTries
                            + " result=" + wrote);
                    scheduleStep(900); // re-read + read-back verify
                    return;
                case SKIP_ALREADY_SET:
                    fieldWaits = 0;
                    break; // correct hostname already there: do not retype
            }
        }

        // 3) Save: button1 / Save label / right-most dialog button.
        boolean keyboardLikely = writeTries > 0
                || (field != null && field.info.isFocused());
        ANode save = (ANode) dialog.save;
        DialogLogic.SaveAction saveAction =
                DialogLogic.saveAction(save, keyboardLikely, saveSearches);
        DebugLog.add(this, "save action=" + saveAction
                + " searches=" + saveSearches + " taps=" + saveTaps
                + " keyboardLikely=" + keyboardLikely);
        switch (saveAction) {
            case HIDE_KEYBOARD_THEN_REREAD:
                saveSearches++;
                if (field != null) {
                    field.info.performAction(
                            AccessibilityNodeInfo.ACTION_CLEAR_FOCUS);
                } else {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                }
                scheduleStep(900);
                return;
            case SCROLL_THEN_REREAD:
                saveSearches++;
                if (!scrollForward(snapshotRoots())) swipeScreen();
                scheduleStep(1000);
                return;
            case STOP_SAVE_NOT_FOUND:
                finish(false, getString(R.string.stopped_save_not_found));
                return;
            case TAP_SAVE:
                if (saveTaps >= MAX_SAVE_TAPS) {
                    finish(false, getString(
                            R.string.stopped_save_not_closed));
                    return;
                }
                saveTaps++;
                boolean clicked = save.info.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK);
                if (!clicked && save.clickableAncestor() != null) {
                    clicked = save.clickableAncestor().info.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK);
                }
                if (!clicked && !keyboardLikely) {
                    gesture(save.centerX(), save.centerY());
                    clicked = true;
                }
                DebugLog.add(this, "tap Save try=" + saveTaps
                        + " clicked=" + clicked);
                // Next step: dialog-closed + real-state verification;
                // Home only after both pass.
                scheduleStep(1500);
                return;
        }
    }

    // ---- snapshot adapter ---------------------------------------------

    /** AccessibilityNodeInfo adapted to DialogLogic.Node. Children and
     *  bounds are captured once per read; every retry re-reads fresh. */
    static final class ANode implements DialogLogic.Node {
        final AccessibilityNodeInfo info;
        final ANode parent;
        final int window;
        final Rect rect = new Rect();
        final List<DialogLogic.Node> kids = new ArrayList<>();

        ANode(AccessibilityNodeInfo info, ANode parent, int window) {
            this.info = info;
            this.parent = parent;
            this.window = window;
            info.getBoundsInScreen(rect);
        }

        public String text() {
            CharSequence t = info.getText();
            if (t != null && t.length() > 0) return t.toString();
            CharSequence d = info.getContentDescription();
            return d == null ? null : d.toString();
        }
        public String hint() {
            CharSequence h = info.getHintText();
            return h == null ? null : h.toString();
        }
        public String viewId() { return info.getViewIdResourceName(); }
        public String className() {
            CharSequence c = info.getClassName();
            return c == null ? null : c.toString();
        }
        public boolean checkable() { return info.isCheckable(); }
        public boolean checked() { return info.isChecked(); }
        public boolean editable() { return info.isEditable(); }
        public boolean clickable() { return info.isClickable(); }
        public boolean enabled() { return info.isEnabled(); }
        public boolean visibleToUser() { return info.isVisibleToUser(); }
        public int left() { return rect.left; }
        public int top() { return rect.top; }
        public int right() { return rect.right; }
        public int bottom() { return rect.bottom; }
        public int window() { return window; }
        public DialogLogic.Node parent() { return parent; }
        public List<DialogLogic.Node> children() { return kids; }
        String bounds() { return rect.toShortString(); }
        int centerX() { return rect.centerX(); }
        int centerY() { return rect.centerY(); }

        /** Nearest clickable ancestor with a row-sized height, so a tap
         *  never climbs into a whole list/dialog container. */
        ANode clickableAncestor() {
            ANode p = parent;
            for (int i = 0; i < 4 && p != null; i++) {
                if (p.clickable() && p.rect.height() <= 600) return p;
                p = p.parent;
            }
            return null;
        }
    }

    private List<ANode> snapshotRoots() {
        List<ANode> roots = new ArrayList<>();
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (AccessibilityWindowInfo w : windows) {
                    AccessibilityNodeInfo r = w.getRoot();
                    if (r != null && r.getPackageName() != null
                            && SETTINGS_PACKAGES.contains(
                                    r.getPackageName().toString())) {
                        roots.add(build(r, null, w.getId(),
                                new int[]{3000}));
                    }
                }
            }
        } catch (Exception ignored) {}
        if (roots.isEmpty()) {
            AccessibilityNodeInfo r = getRootInActiveWindow();
            if (r != null && r.getPackageName() != null
                    && SETTINGS_PACKAGES.contains(
                            r.getPackageName().toString())) {
                roots.add(build(r, null, 0, new int[]{3000}));
            }
        }
        return roots;
    }

    private ANode build(AccessibilityNodeInfo info, ANode parent,
                        int window, int[] budget) {
        ANode node = new ANode(info, parent, window);
        if (budget[0]-- <= 0) return node;
        for (int i = 0; i < info.getChildCount(); i++) {
            AccessibilityNodeInfo child = info.getChild(i);
            if (child != null) node.kids.add(build(child, node, window, budget));
        }
        return node;
    }

    private static List<DialogLogic.Node> asNodes(List<ANode> roots) {
        return new ArrayList<DialogLogic.Node>(roots);
    }

    private ANode findPrivateDnsRow(List<ANode> roots) {
        List<DialogLogic.Node> nodes = DialogLogic.flatten(asNodes(roots));
        ANode best = null;
        for (DialogLogic.Node n : nodes) {
            ANode a = (ANode) n;
            if (!DialogLogic.boundsVisible(a) || a.editable()
                    || a.checkable()) continue;
            boolean match = SettingsLabels.isPrivateDnsRow(a.text())
                    || SettingsLabels.classifyViewId(a.viewId())
                            == SettingsLabels.Category.PRIVATE_DNS;
            if (!match) continue;
            // Never a node inside an open dialog (title-tap loop guard).
            if (DialogLogic.isInsideDialog(asNodes(roots), a)) return null;
            if (best == null
                    || (a.visibleToUser() && !best.visibleToUser())
                    || (a.visibleToUser() == best.visibleToUser()
                        && area(a) < area(best))) {
                best = a;
            }
        }
        return best;
    }

    private ANode findByExactLabel(List<ANode> roots, String label) {
        String want = SettingsLabels.normalize(label);
        ANode best = null;
        for (DialogLogic.Node n : DialogLogic.flatten(asNodes(roots))) {
            ANode a = (ANode) n;
            if (!DialogLogic.boundsVisible(a) || a.editable()) continue;
            String t = a.text();
            if (t == null || !want.equals(SettingsLabels.normalize(t))) {
                continue;
            }
            if (best == null
                    || (a.visibleToUser() && !best.visibleToUser())) {
                best = a;
            }
        }
        return best;
    }

    private static long area(ANode a) {
        return (long) a.rect.width() * a.rect.height();
    }

    /** Fresh hostname-field node: re-read the screen for every field
     *  operation so bounds/text/selection are never stale (the v5.4
     *  duplication bug reused a stale selection bundle). */
    private ANode freshField(String viewId) {
        ANode fallback = null;
        for (DialogLogic.Node n
                : DialogLogic.flatten(asNodes(snapshotRoots()))) {
            ANode a = (ANode) n;
            if (!a.editable() || !DialogLogic.boundsVisible(a)) continue;
            if (viewId != null && viewId.equals(a.viewId())) return a;
            String id = a.viewId() == null ? "" : a.viewId();
            if (id.contains("hostname") || id.contains("private_dns")) {
                if (fallback == null) fallback = a;
            } else if (fallback == null && a.enabled()) {
                fallback = a;
            }
        }
        return fallback;
    }

    /** v5.5: clear-verify-empty before any write, SET_TEXT exact,
     *  paste once per verified-clear cycle only, exact read-back.
     *  Never appends to existing text, so the hostname can never be
     *  duplicated; Save is reached only on exact equality (the
     *  caller's fieldAction re-checks before the Save phase). */
    private boolean writeHost(ANode field) {
        final String viewId = field.viewId();
        ClipboardManager cm = null;
        ClipData oldClip = null;
        try {
            cm = (ClipboardManager) getSystemService(
                    Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                oldClip = cm.getPrimaryClip();
                cm.setPrimaryClip(ClipData.newPlainText("host", wantHost));
            }
        } catch (Exception e) {
            DebugLog.add(this, "clipboard unavailable: " + e);
            cm = null;
        }
        try {
            HostWriteLogic.Field adapter = new HostWriteLogic.Field() {
                public boolean focus() {
                    ANode f = freshField(viewId);
                    if (f == null) return false;
                    boolean ok = f.info.performAction(
                            AccessibilityNodeInfo.ACTION_FOCUS);
                    if (!f.info.isFocused()) {
                        ok = f.info.performAction(
                                AccessibilityNodeInfo.ACTION_CLICK) || ok;
                    }
                    return ok;
                }
                public boolean selectAll() {
                    ANode f = freshField(viewId);
                    if (f == null) return false;
                    CharSequence cur = f.info.getText();
                    Bundle sel = new Bundle();
                    sel.putInt(AccessibilityNodeInfo
                            .ACTION_ARGUMENT_SELECTION_START_INT, 0);
                    sel.putInt(AccessibilityNodeInfo
                            .ACTION_ARGUMENT_SELECTION_END_INT,
                            cur == null ? 0 : cur.length());
                    return f.info.performAction(
                            AccessibilityNodeInfo.ACTION_SET_SELECTION, sel);
                }
                public boolean setText(String text) {
                    ANode f = freshField(viewId);
                    if (f == null) return false;
                    Bundle args = new Bundle();
                    args.putCharSequence(AccessibilityNodeInfo
                            .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
                    return f.info.performAction(
                            AccessibilityNodeInfo.ACTION_SET_TEXT, args);
                }
                public boolean paste() {
                    ANode f = freshField(viewId);
                    if (f == null) return false;
                    return f.info.performAction(
                            AccessibilityNodeInfo.ACTION_PASTE);
                }
                public String text() {
                    ANode f = freshField(viewId);
                    if (f == null || f.info.getText() == null) return null;
                    return f.info.getText().toString();
                }
                public String hint() {
                    ANode f = freshField(viewId);
                    return f == null ? null : f.hint();
                }
            };
            return HostWriteLogic.writeExact(adapter, wantHost,
                    msg -> DebugLog.add(this, msg));
        } finally {
            try {
                if (cm != null && oldClip != null) {
                    cm.setPrimaryClip(oldClip);
                }
            } catch (Exception ignored) {}
        }
    }

    private String structureDump(List<ANode> roots) {
        StringBuilder sb = new StringBuilder();
        for (DialogLogic.Node n : DialogLogic.flatten(asNodes(roots))) {
            ANode a = (ANode) n;
            sb.append("window=").append(a.window)
              .append(" text=").append(a.text())
              .append(" id=").append(a.viewId())
              .append(" class=").append(a.className())
              .append(" checkable=").append(a.checkable())
              .append(" checked=").append(a.checked())
              .append(" editable=").append(a.editable())
              .append(" clickable=").append(a.clickable())
              .append(" enabled=").append(a.enabled())
              .append(" visibleToUser=").append(a.visibleToUser())
              .append(" bounds=").append(a.bounds())
              .append("\n");
            if (sb.length() > 19000) break;
        }
        return sb.toString();
    }

    private void tapNodeOrGesture(ANode node) {
        if (node.clickable()
                && node.info.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK)) {
            return;
        }
        ANode ancestor = node.clickableAncestor();
        if (ancestor != null && ancestor.info.performAction(
                AccessibilityNodeInfo.ACTION_CLICK)) {
            return;
        }
        gesture(node.centerX(), node.centerY());
    }

    private boolean scrollForward(List<ANode> roots) {
        for (DialogLogic.Node n : DialogLogic.flatten(asNodes(roots))) {
            ANode a = (ANode) n;
            if (a.info.isScrollable() && a.info.performAction(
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
