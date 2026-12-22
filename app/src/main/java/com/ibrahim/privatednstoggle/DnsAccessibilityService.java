package com.ibrahim.privatednstoggle;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Layer 2 Smart Accessibility automation (Settings packages ONLY).
 *  v6.0 upgrades:
 *  - Synced with accessibility_config.xml (incl. Tecno, itel, Lenovo, ZTE,
 *    and Settings Search intelligence packages).
 *  - Uses PhoneBrandStore nav labels + Settings Search fallback when the
 *    brand menu path differs or scrolls out of view.
 *  - Non-blocking HostWriteLogic.StepSession driven by Handler.postDelayed()
 *    (zero Thread.sleep, waits for frames, restores clipboard AFTER paste settles).
 *  - Density-independent (dp) checks + DNS-window safety guard via DialogLogic.
 *  - Supports ON, AUTOMATIC, and OFF targets.
 *  - Real GestureResultCallback logging + cancelActive() support. */
public class DnsAccessibilityService extends AccessibilityService {

    /** Kept in exact sync with res/xml/accessibility_config.xml. */
    static final Set<String> SETTINGS_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.settings",
            "com.samsung.android.settings",
            "com.miui.settings",
            "com.xiaomi.settings",
            "com.coloros.settings",
            "com.coloros.wirelesssettings",
            "com.oplus.settings",
            "com.oplus.wirelesssettings",
            "com.heytap.settings",
            "com.oppo.settings",
            "com.realme.settings",
            "com.oneplus.settings",
            "com.vivo.settings",
            "com.bbk.settings",
            "com.iqoo.settings",
            "com.huawei.settings",
            "com.hihonor.settings",
            "com.motorola.settings",
            "com.lge.settings",
            "com.sony.settings",
            "com.sonymobile.settings",
            "com.asus.settings",
            "com.nothing.settings",
            "com.transsion.settings",
            "com.infinix.settings",
            "com.tecno.settings",
            "com.itel.settings",
            "com.lenovo.settings",
            "com.zte.settings",
            "com.nubia.settings",
            "com.meizu.settings",
            "com.htc.settings",
            "com.hmd.settings",
            "com.sharp.settings",
            "com.google.android.settings",
            "com.android.settings.intelligence",
            "com.android.settings.search",
            "com.google.android.settings.intelligence",
            "com.samsung.android.settings.intelligence",
            "com.miui.settings.intelligence",
            "com.xiaomi.settings.intelligence",
            "com.oplus.settings.intelligence",
            "com.oppo.settings.intelligence",
            "com.coloros.settings.intelligence",
            "com.huawei.settings.intelligence",
            "com.hihonor.settings.intelligence",
            "com.vivo.settings.intelligence",
            "com.transsion.settings.intelligence"));

    private static volatile DnsAccessibilityService instance;
    public static boolean isConnected() { return instance != null; }

    public static void cancelActive() {
        DnsAccessibilityService svc = instance;
        if (svc != null) svc.finishRun(null, false);
    }

    /** Launch Private DNS Settings using the bound AccessibilityService
     *  context when available so Android 14/15 BAL rules never block
     *  widget-broadcast launches. */
    static boolean openSettingsOrFallback(android.content.Context c) {
        DnsAccessibilityService svc = instance;
        boolean opened = DnsController.openPrivateDnsSettings(svc != null ? svc : c);
        if (svc != null) svc.handler.post(svc::beginPendingRun);
        return opened;
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastActionAt;
    private long optionRetryAfter;
    private long writeRetryAfter;
    private long navRetryAfter;
    private int saveVerifyCount;
    private int navScrolls;
    private int optionAttempts;
    private int saveSearches;
    private int searchStage; // 0=not tried, 1=tapped trigger, 2=typed localized, 3=typed EN
    private String searchKeywordUsed = "";
    private boolean saveClicked;
    private boolean backSaveTried;
    private boolean dumpedOnce;
    private boolean stoppedThisRun;
    private boolean openedRootSettings;
    private long runStartedAt;
    private final Set<String> visitedNav = new HashSet<>();
    private HostWriteLogic.StepSession writeSession;
    private ClipData savedClipboard;
    private boolean clipboardModified;
    private long writeTickScheduledAt;

    private final Runnable timeoutRunnable = () -> {
        SharedPreferences p = Prefs.get(this);
        if (!stoppedThisRun && p.getLong(Prefs.KEY_PENDING_AT, 0) == runStartedAt
                && Prefs.parsePendingTarget(p.getString(Prefs.KEY_PENDING, null)) != null) {
            DebugLog.add(this, "timeout without verifying target");
            stopFailed(R.string.auto_timeout);
        }
    };

    private final Runnable tickRunnable = () -> {
        writeTickScheduledAt = 0;
        if (pendingTarget() == null || stoppedThisRun) return;
        step();
    };

    /** Start even if an OEM Settings screen emits no accessibility event. */
    private void beginPendingRun() {
        if (pendingTarget() == null) return;
        prepareRun();
        if (!stoppedThisRun && writeTickScheduledAt == 0) scheduleTick(250);
    }

    private void prepareRun() {
        SharedPreferences p = Prefs.get(this);
        long started = p.getLong(Prefs.KEY_PENDING_AT, 0);
        if (started == runStartedAt) return;
        runStartedAt = started;
        lastActionAt = 0;
        optionRetryAfter = 0;
        writeRetryAfter = 0;
        navRetryAfter = 0;
        saveVerifyCount = 0;
        navScrolls = 0;
        optionAttempts = 0;
        saveSearches = 0;
        searchStage = 0;
        searchKeywordUsed = "";
        saveClicked = false;
        backSaveTried = false;
        dumpedOnce = false;
        stoppedThisRun = false;
        openedRootSettings = false;
        visitedNav.clear();
        writeSession = null;
        writeTickScheduledAt = 0;
        restoreClipboardNow();
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(timeoutRunnable);
        long remaining = AccessibilityRunPolicy.remainingMillis(started, System.currentTimeMillis());
        handler.postDelayed(timeoutRunnable, remaining);
        DebugLog.add(this, "service accepted run target=" + pendingTarget()
                + " host=" + p.getString(Prefs.KEY_PENDING_HOST, ""));
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private int dp(int v) {
        return Math.round(v * density());
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        DebugLog.add(this, "accessibility service connected");
        beginPendingRun();
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        restoreClipboardLater(0);
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        restoreClipboardNow();
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !SETTINGS_PACKAGES.contains(pkg.toString())) return;

        SharedPreferences p = Prefs.get(this);
        DnsState.Target target = pendingTarget();
        if (target == null) return;

        prepareRun();
        if (stoppedThisRun) return;
        long now = System.currentTimeMillis();
        if (saveClicked) {
            String host = p.getString(Prefs.KEY_PENDING_HOST, Prefs.host(this));
            if (DnsController.readState(this).matchesTarget(target, host)) {
                DebugLog.add(this, "verified real state matches target=" + target);
                finishRun(doneMessage(target), true);
                return;
            }
            if (writeTickScheduledAt > now) return;
            step();
            return;
        }
        boolean windowChanged =
                event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        if (!windowChanged && writeTickScheduledAt > now) return;
        if (!windowChanged && now - lastActionAt < 60) return;
        if (windowChanged && now - lastActionAt < 40) return;
        step();
    }

    private DnsState.Target pendingTarget() {
        SharedPreferences p = Prefs.get(this);
        long started = p.getLong(Prefs.KEY_PENDING_AT, 0);
        if (System.currentTimeMillis() - started > 50_000) return null;
        return Prefs.parsePendingTarget(p.getString(Prefs.KEY_PENDING, null));
    }

    private void scheduleTick(long delayMs) {
        long at = System.currentTimeMillis() + delayMs;
        writeTickScheduledAt = at;
        handler.removeCallbacks(tickRunnable);
        handler.postDelayed(tickRunnable, delayMs);
    }

    private void step() {
        DnsState.Target target = pendingTarget();
        if (target == null || stoppedThisRun) return;
        SharedPreferences p = Prefs.get(this);
        String host = p.getString(Prefs.KEY_PENDING_HOST, Prefs.host(this));

        if (DnsController.readState(this).matchesTarget(target, host)) {
            DebugLog.add(this, "verified real state matches target=" + target);
            finishRun(doneMessage(target), true);
            return;
        }

        if (saveClicked) {
            saveVerifyCount++;
            scheduleTick(saveVerifyCount <= 10 ? 60 : 250);
            return;
        }

        List<AccessibilityNodeInfo> rawRoots = collectRoots();
        if (rawRoots.isEmpty()) {
            scheduleTick(300);
            return;
        }
        List<DialogLogic.Node> roots = new ArrayList<>();
        for (int i = 0; i < rawRoots.size(); i++) {
            roots.add(wrap(rawRoots.get(i), null, i));
        }

        if (!dumpedOnce) {
            dumpedOnce = true;
            DebugLog.dump(this, dumpTree(roots));
        }

        // Priority 1: Private DNS dialog/page already open.
        DialogLogic.Dialog d = DialogLogic.detect(roots, density());
        if (d != null && d.hasThreeOptions()) {
            handleDialog(d, target, host);
            return;
        }

        long now = System.currentTimeMillis();
        if (now < navRetryAfter) {
            scheduleTick(60);
            return;
        }

        // Priority 3: "Private DNS" row visible on current screen.
        AccessibilityNodeInfo row = findPrivateDnsRow(rawRoots);
        if (row != null && !DialogLogic.isInsideDialog(roots, wrap(row, null, 0), density())) {
            DebugLog.add(this, "clicking Private DNS row: " + labelOf(row));
            lastActionAt = System.currentTimeMillis();
            navRetryAfter = lastActionAt + 260;
            clickNodeOrAncestor(row);
            scheduleTick(120);
            return;
        }

        // Priority 4: If Settings Search box is open (stage 1 -> localized keyword,
        // stage 2 -> retry English "Private DNS" if phone Settings UI is English).
        if (searchStage == 1) {
            DialogLogic.Node searchField = DialogLogic.findSearchField(roots);
            if (searchField instanceof Wrap) {
                PhoneBrandMap map = PhoneBrandStore.get(this);
                String kw = map.preferredSearchKeyword(
                        Locale.getDefault().toLanguageTag());
                typeSearchKeyword(((Wrap) searchField).info, kw);
                searchKeywordUsed = kw;
                searchStage = "Private DNS".equalsIgnoreCase(kw) ? 3 : 2;
                lastActionAt = System.currentTimeMillis();
                navRetryAfter = lastActionAt + 260;
                scheduleTick(220);
                return;
            }
        }

        // Priority 5: Brand-specific submenu path step (skip already visited).
        PhoneBrandMap.BrandProfile brand = PhoneBrandStore.currentBrand(this);
        AccessibilityNodeInfo nav = findNavRow(rawRoots, brand.navLabels);
        if (nav != null) {
            String lbl = SettingsLabels.normalize(labelOf(nav));
            visitedNav.add(lbl);
            DebugLog.add(this, "navigating into submenu: " + labelOf(nav));
            lastActionAt = System.currentTimeMillis();
            navRetryAfter = lastActionAt + 260;
            clickNodeOrAncestor(nav);
            navScrolls = 0;
            scheduleTick(180);
            return;
        }

        // Priority 5b: If a non-English Settings Search query yielded no hit,
        // retry with English "Private DNS" (common on dual-language phones).
        if (searchStage == 2 && !"Private DNS".equalsIgnoreCase(searchKeywordUsed)) {
            DialogLogic.Node searchField = DialogLogic.findSearchField(roots);
            if (searchField instanceof Wrap) {
                typeSearchKeyword(((Wrap) searchField).info, "Private DNS");
                searchKeywordUsed = "Private DNS";
                searchStage = 3;
                lastActionAt = System.currentTimeMillis();
                navRetryAfter = lastActionAt + 260;
                scheduleTick(220);
                return;
            }
        }

        // Priority 6: Try Settings Search fallback before endless scrolling.
        if (searchStage == 0) {
            DialogLogic.Node searchBtn = DialogLogic.findSearchTrigger(roots);
            if (searchBtn instanceof Wrap) {
                DebugLog.add(this, "opening Settings search fallback");
                lastActionAt = System.currentTimeMillis();
                navRetryAfter = lastActionAt + 260;
                searchStage = 1;
                clickNodeOrAncestor(((Wrap) searchBtn).info);
                scheduleTick(200);
                return;
            }
        }

        // Priority 7: Scroll down to reveal hidden rows.
        if (navScrolls < 4) {
            // Dead-end WIRELESS_SETTINGS subpage recovery (e.g. legacy Android 10
            // stub pages with no Private DNS, no nav row, and no Search button):
            // jump back to root Settings once instead of scrolling endlessly.
            if (!openedRootSettings && navScrolls >= 2 && searchStage == 0) {
                openedRootSettings = true;
                navScrolls = 0;
                visitedNav.clear();
                DebugLog.add(this, "dead-end subpage detected; opening root Settings");
                lastActionAt = System.currentTimeMillis();
                navRetryAfter = lastActionAt + 350;
                DnsController.openRootSettings(this);
                scheduleTick(300);
                return;
            }
            navScrolls++;
            DebugLog.add(this, "scroll screen #" + navScrolls);
            lastActionAt = System.currentTimeMillis();
            navRetryAfter = lastActionAt + 300;
            if (!scrollFirstScrollable(rawRoots)) {
                swipeScreen(0.75f, 0.30f);
            }
            scheduleTick(260);
            return;
        }

        if (!openedRootSettings) {
            openedRootSettings = true;
            navScrolls = 0;
            visitedNav.clear();
            DebugLog.add(this, "retrying from root Settings");
            lastActionAt = System.currentTimeMillis();
            navRetryAfter = lastActionAt + 350;
            DnsController.openRootSettings(this);
            scheduleTick(300);
            return;
        }

        DebugLog.add(this, "could not find Private DNS row after nav + search + scrolls");
        stopFailed(R.string.auto_could_not_find);
    }

    private void handleDialog(DialogLogic.Dialog d, DnsState.Target target, String host) {
        if (saveClicked) {
            saveVerifyCount++;
            scheduleTick(saveVerifyCount <= 10 ? 60 : 250);
            return;
        }

        // 1) Make sure the target option (Off / Automatic / Provider) is selected.
        if (!d.targetChecked(target)) {
            boolean markerlessRowDone = d.rowMode() && !d.selectionKnown()
                    && target != DnsState.Target.ON
                    && optionAttempts >= 1
                    && d.save != null && d.save.enabled()
                    && System.currentTimeMillis() >= optionRetryAfter;
            if (!markerlessRowDone) {
                if (System.currentTimeMillis() < optionRetryAfter) {
                    scheduleTick(60);
                    return;
                }
                if (!DialogLogic.shouldRetryOption(optionAttempts)) {
                    DebugLog.add(this, "option selection retries exhausted");
                    stopFailed(R.string.auto_could_not_select);
                    return;
                }
                optionAttempts++;
                DialogLogic.Node opt = d.targetOption(target);
                DialogLogic.TapMethod method =
                        DialogLogic.tapMethod(optionAttempts, d.rowMode());
                DebugLog.add(this, "option attempt #" + optionAttempts
                        + " target=" + target + " method=" + method);
                lastActionAt = System.currentTimeMillis();
                optionRetryAfter = lastActionAt + 260;
                if (opt instanceof Wrap) {
                    performOptionTap(((Wrap) opt).info, opt, method);
                    safeRefresh(((Wrap) opt).info);
                }
                if (!d.targetChecked(target)) {
                    scheduleTick(60);
                    return;
                }
            }
        }

        // 2) For ON target, fill hostname using non-blocking StepSession
        //    with synchronous refresh() fast path when OEM updates immediately.
        boolean wroteThisStep = false;
        if (target == DnsState.Target.ON) {
            if (d.editable == null) {
                scheduleTick(60);
                return;
            }
            AccessibilityNodeInfo edit = ((Wrap) d.editable).info;
            safeRefresh(edit);
            if (!d.editable.enabled()) {
                DebugLog.add(this, "waiting for hostname field to become enabled");
                scheduleTick(60);
                return;
            }
            String curText = textOf(edit);
            String hint = hintOf(edit);
            if (writeSession == null || !writeSession.host.equals(host)) {
                writeSession = new HostWriteLogic.StepSession(host);
                writeRetryAfter = 0;
            }
            if (!HostWriteLogic.exactMatch(curText, hint, host)) {
                HostWriteLogic.StepOp phase = writeSession.phase();
                boolean waitingClear = (phase == HostWriteLogic.StepOp.VERIFY_CLEAR_FOR_SET
                        || phase == HostWriteLogic.StepOp.VERIFY_CLEAR_FOR_PASTE)
                        && !HostWriteLogic.isEmpty(curText, hint);
                boolean waitingWrite = phase == HostWriteLogic.StepOp.VERIFY_SET
                        || phase == HostWriteLogic.StepOp.VERIFY_PASTE;
                if ((waitingClear || waitingWrite) && System.currentTimeMillis() < writeRetryAfter) {
                    scheduleTick(60);
                    return;
                }
            }
            HostWriteLogic.StepOp op = writeSession.next(curText, hint);
            DebugLog.add(this, "writeStep cycle=" + writeSession.cycle()
                    + " op=" + op + " cur=" + curText);
            if (op == HostWriteLogic.StepOp.FAILED) {
                stopFailed(R.string.auto_could_not_type);
                return;
            }
            if (op != HostWriteLogic.StepOp.DONE) {
                wroteThisStep = true;
                lastActionAt = System.currentTimeMillis();
                runWriteOp(edit, op, host);
                safeRefresh(edit);
                String afterText = textOf(edit);
                if ((op == HostWriteLogic.StepOp.CLEAR
                        || op == HostWriteLogic.StepOp.CLEAR_FOR_PASTE)
                        && HostWriteLogic.isEmpty(afterText, hint)) {
                    HostWriteLogic.StepOp nextOp = writeSession.next(afterText, hint);
                    DebugLog.add(this, "writeFast cycle=" + writeSession.cycle()
                            + " op=" + nextOp + " cur=" + afterText);
                    if (nextOp == HostWriteLogic.StepOp.FAILED) {
                        stopFailed(R.string.auto_could_not_type);
                        return;
                    }
                    if (nextOp != HostWriteLogic.StepOp.DONE) {
                        runWriteOp(edit, nextOp, host);
                        safeRefresh(edit);
                        afterText = textOf(edit);
                        op = nextOp;
                    }
                }
                if (HostWriteLogic.exactMatch(afterText, hint, host)) {
                    writeSession.next(afterText, hint);
                } else {
                    writeRetryAfter = System.currentTimeMillis() + 300;
                    scheduleTick(op == HostWriteLogic.StepOp.PASTE_ONCE ? 100 : 60);
                    return;
                }
            }
            // Exact match achieved! Schedule short clipboard restore after paste settles.
            if (clipboardModified) restoreClipboardLater(300);
        }

        // 3) Tap Save / OK.
        if (d.save instanceof Wrap) {
            safeRefresh(((Wrap) d.save).info);
        }
        if (wroteThisStep && (d.save == null || !d.save.enabled())) {
            scheduleTick(60);
            return;
        }
        if (d.save != null && DialogLogic.boundsVisible(d.save) && !d.save.enabled()) {
            scheduleTick(60);
            return;
        }
        boolean keyboardLikely = target == DnsState.Target.ON && d.editable != null;
        DialogLogic.SaveAction sa =
                DialogLogic.saveAction(d.save, keyboardLikely, saveSearches);
        if (sa == DialogLogic.SaveAction.TAP_SAVE && d.save instanceof Wrap) {
            DebugLog.add(this, "tapping Save button: " + d.save.text());
            saveClicked = true;
            saveVerifyCount = 0;
            lastActionAt = System.currentTimeMillis();
            clickNodeOrAncestor(((Wrap) d.save).info);
            if (DnsController.readState(this).matchesTarget(target, host)) {
                DebugLog.add(this, "verified real state matches target=" + target);
                finishRun(doneMessage(target), true);
                return;
            }
            scheduleTick(60);
            return;
        }
        saveSearches++;
        if (sa == DialogLogic.SaveAction.HIDE_KEYBOARD_THEN_REREAD) {
            DebugLog.add(this, "hiding keyboard to expose Save (#" + saveSearches + ")");
            lastActionAt = System.currentTimeMillis();
            performGlobalAction(GLOBAL_ACTION_BACK);
            scheduleTick(180);
        } else if (sa == DialogLogic.SaveAction.SCROLL_THEN_REREAD) {
            DebugLog.add(this, "scrolling dialog for Save (#" + saveSearches + ")");
            lastActionAt = System.currentTimeMillis();
            swipeScreen(0.65f, 0.35f);
            scheduleTick(220);
        } else {
            if (!backSaveTried && d.save == null
                    && "huawei_honor".equals(PhoneBrandStore.currentBrand(this).id)) {
                backSaveTried = true;
                saveClicked = true;
                saveVerifyCount = 0;
                DebugLog.add(this, "Huawei/Honor Back-to-save fallback");
                lastActionAt = System.currentTimeMillis();
                performGlobalAction(GLOBAL_ACTION_BACK);
                if (DnsController.readState(this).matchesTarget(target, host)) {
                    DebugLog.add(this, "verified real state matches target=" + target);
                    finishRun(doneMessage(target), true);
                    return;
                }
                scheduleTick(120);
                return;
            }
            DebugLog.add(this, "Save button not found after retries");
            stopFailed(R.string.auto_could_not_save);
        }
    }

    private void runWriteOp(AccessibilityNodeInfo edit,
                            HostWriteLogic.StepOp op, String host) {
        edit.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        switch (op) {
            case CLEAR:
            case CLEAR_FOR_PASTE: {
                selectAll(edit);
                Bundle b = new Bundle();
                b.putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "");
                edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                break;
            }
            case SET_HOST: {
                selectAll(edit);
                Bundle b = new Bundle();
                b.putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, host);
                edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                break;
            }
            case PASTE_ONCE: {
                putHostOnClipboard(host);
                selectAll(edit);
                edit.performAction(AccessibilityNodeInfo.ACTION_PASTE);
                restoreClipboardLater(2000);
                break;
            }
            default:
                break;
        }
    }

    private void selectAll(AccessibilityNodeInfo edit) {
        String t = textOf(edit);
        Bundle sel = new Bundle();
        sel.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0);
        sel.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                t == null ? 0 : t.length());
        edit.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel);
    }

    private void putHostOnClipboard(String host) {
        try {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (cm == null) return;
            if (!clipboardModified) {
                savedClipboard = cm.getPrimaryClip();
                clipboardModified = true;
            }
            cm.setPrimaryClip(ClipData.newPlainText("dns_host", host));
        } catch (Exception ignored) {}
    }

    private void restoreClipboardLater(long delayMs) {
        if (!clipboardModified) return;
        handler.postDelayed(this::restoreClipboardNow, Math.max(0, delayMs));
    }

    private void restoreClipboardNow() {
        if (!clipboardModified) return;
        try {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && savedClipboard != null) {
                cm.setPrimaryClip(savedClipboard);
            }
        } catch (Exception ignored) {}
        savedClipboard = null;
        clipboardModified = false;
    }

    private void performOptionTap(AccessibilityNodeInfo info,
                                  DialogLogic.Node node,
                                  DialogLogic.TapMethod method) {
        switch (method) {
            case RADIO_CLICK:
            case OPTION_ROW_CLICK:
                clickNodeOrAncestor(info);
                break;
            case ROW_CLICK: {
                DialogLogic.Node row = DialogLogic.clickableRowParent(node);
                if (row instanceof Wrap) {
                    ((Wrap) row).info.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK);
                } else {
                    clickNodeOrAncestor(info);
                }
                break;
            }
            case RADIO_GESTURE:
            case ROW_GESTURE_CENTRE:
                gestureTap((node.left() + node.right()) / 2f,
                        DialogLogic.rowGestureY(node, density()));
                break;
            case ROW_GESTURE_LEFT:
                gestureTap(DialogLogic.rowGestureLeftX(node, density()),
                        DialogLogic.rowGestureY(node, density()));
                break;
        }
    }

    private void gestureTap(float x, float y) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gd = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 60))
                .build();
        boolean dispatched = dispatchGesture(gd, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription desc) {
                DebugLog.add(DnsAccessibilityService.this,
                        "gesture completed (" + Math.round(x) + "," + Math.round(y) + ")");
            }

            @Override
            public void onCancelled(GestureDescription desc) {
                DebugLog.add(DnsAccessibilityService.this,
                        "gesture cancelled (" + Math.round(x) + "," + Math.round(y) + ")");
            }
        }, null);
        if (!dispatched) {
            DebugLog.add(this, "gesture rejected by system");
        }
    }

    private void swipeScreen(float fromFracY, float toFracY) {
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        Path path = new Path();
        path.moveTo(w / 2f, h * fromFracY);
        path.lineTo(w / 2f, h * toFracY);
        GestureDescription gd = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 260))
                .build();
        dispatchGesture(gd, null, null);
    }

    private boolean scrollFirstScrollable(List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo r : roots) {
            AccessibilityNodeInfo s = findScrollable(r);
            if (s != null && s.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                return true;
            }
        }
        return false;
    }

    private AccessibilityNodeInfo findScrollable(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (n.isScrollable()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo got = findScrollable(n.getChild(i));
            if (got != null) return got;
        }
        return null;
    }

    private AccessibilityNodeInfo findPrivateDnsRow(List<AccessibilityNodeInfo> roots) {
        for (AccessibilityNodeInfo r : roots) {
            AccessibilityNodeInfo hit = walkPrivateDnsRow(r);
            if (hit != null) return hit;
        }
        return null;
    }

    private void typeSearchKeyword(AccessibilityNodeInfo field, String kw) {
        DebugLog.add(this, "typing search keyword: " + kw);
        field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle b = new Bundle();
        b.putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, kw);
        field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    private boolean isClickableSettingsRow(AccessibilityNodeInfo n) {
        if (n == null) return false;
        AccessibilityNodeInfo cur = n;
        for (int depth = 0; depth < 4 && cur != null; depth++) {
            CharSequence clsCs = cur.getClassName();
            String cls = clsCs == null ? "" : clsCs.toString().toLowerCase(Locale.ROOT);
            String rawId = cur.getViewIdResourceName();
            String id = "";
            if (rawId != null) {
                int slash = rawId.lastIndexOf('/');
                id = (slash >= 0 ? rawId.substring(slash + 1) : rawId).toLowerCase(Locale.ROOT);
            }
            if (cls.contains("toolbar") || cls.contains("actionbar")
                    || id.contains("toolbar") || id.contains("action_bar")
                    || id.equals("collapsing_toolbar")) {
                return false;
            }
            cur = cur.getParent();
        }
        cur = n;
        for (int depth = 0; depth < 6 && cur != null; depth++) {
            if (cur.isClickable()) return true;
            cur = cur.getParent();
        }
        return false;
    }

    private AccessibilityNodeInfo walkPrivateDnsRow(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (!n.isEditable()
                && !SettingsLabels.isSearchViewId(n.getViewIdResourceName())
                && SettingsLabels.isPrivateDnsRow(labelOf(n))
                && isClickableSettingsRow(n)) {
            return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = walkPrivateDnsRow(n.getChild(i));
            if (hit != null) return hit;
        }
        return null;
    }

    private AccessibilityNodeInfo findNavRow(List<AccessibilityNodeInfo> roots,
                                             List<String> brandLabels) {
        // First pass: prefer exact match from the device's brand map!
        for (String want : brandLabels) {
            String nw = SettingsLabels.normalize(want);
            if (visitedNav.contains(nw)) continue;
            for (AccessibilityNodeInfo r : roots) {
                AccessibilityNodeInfo hit = walkExactNav(r, nw);
                if (hit != null) return hit;
            }
        }
        // Second pass: general multi-language NAV list.
        for (AccessibilityNodeInfo r : roots) {
            AccessibilityNodeInfo hit = walkGeneralNav(r);
            if (hit != null) return hit;
        }
        // Third pass: OEM rows that merge title + summary into contentDescription.
        for (String want : brandLabels) {
            String nw = SettingsLabels.normalize(want);
            if (visitedNav.contains(nw)) continue;
            for (AccessibilityNodeInfo r : roots) {
                AccessibilityNodeInfo hit = walkNavWithSummary(r, nw);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private AccessibilityNodeInfo walkExactNav(AccessibilityNodeInfo n, String normTarget) {
        if (n == null) return null;
        String lbl = SettingsLabels.normalize(labelOf(n));
        if (!n.isEditable() && lbl.equals(normTarget) && !visitedNav.contains(lbl)
                && isClickableSettingsRow(n)) {
            return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = walkExactNav(n.getChild(i), normTarget);
            if (hit != null) return hit;
        }
        return null;
    }

    private AccessibilityNodeInfo walkNavWithSummary(AccessibilityNodeInfo n, String normTarget) {
        if (n == null) return null;
        String raw = labelOf(n);
        String lbl = SettingsLabels.normalize(raw);
        if (!n.isEditable() && !visitedNav.contains(normTarget)
                && !visitedNav.contains(lbl) && lbl.startsWith(normTarget)
                && isClickableSettingsRow(n)) {
            String rest = lbl.substring(normTarget.length());
            if (rest.startsWith(",") || rest.startsWith(":") || rest.startsWith(" -")
                    || rest.startsWith(" ·") || rest.startsWith(" —")
                    || (rest.startsWith(" ") && raw.contains("\n"))) {
                return n;
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = walkNavWithSummary(n.getChild(i), normTarget);
            if (hit != null) return hit;
        }
        return null;
    }

    private AccessibilityNodeInfo walkGeneralNav(AccessibilityNodeInfo n) {
        if (n == null) return null;
        String raw = labelOf(n);
        String lbl = SettingsLabels.normalize(raw);
        if (!n.isEditable() && !lbl.isEmpty() && !visitedNav.contains(lbl)
                && SettingsLabels.matches(raw, SettingsLabels.Category.NAV)
                && isClickableSettingsRow(n)) {
            return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = walkGeneralNav(n.getChild(i));
            if (hit != null) return hit;
        }
        return null;
    }

    private void clickNodeOrAncestor(AccessibilityNodeInfo n) {
        if (n == null) return;
        if (n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        AccessibilityNodeInfo p = n.getParent();
        for (int i = 0; i < 6 && p != null; i++) {
            if (p.isClickable() && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
            p = p.getParent();
        }
        Rect b = new Rect();
        n.getBoundsInScreen(b);
        if (b.width() > 0 && b.height() > 0) {
            gestureTap(b.exactCenterX(), b.exactCenterY());
        }
    }

    private List<AccessibilityNodeInfo> collectRoots() {
        List<AccessibilityNodeInfo> out = new ArrayList<>();
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (AccessibilityWindowInfo w : windows) {
                    if (w == null) continue;
                    AccessibilityNodeInfo root = w.getRoot();
                    if (isSettingsRoot(root)) out.add(root);
                }
            }
        } catch (Exception ignored) {}
        if (out.isEmpty()) {
            AccessibilityNodeInfo r = getRootInActiveWindow();
            if (isSettingsRoot(r)) out.add(r);
        }
        return out;
    }

    private boolean isSettingsRoot(AccessibilityNodeInfo root) {
        if (root == null || root.getPackageName() == null) return false;
        return isSettingsPackage(root.getPackageName().toString());
    }

    static boolean isSettingsPackage(String name) {
        return name != null && SETTINGS_PACKAGES.contains(name);
    }

    private void stopFailed(int msgRes) {
        stoppedThisRun = true;
        DnsState.Target t = Prefs.parsePendingTarget(
                Prefs.get(this).getString(Prefs.KEY_PENDING, null));
        String host = Prefs.get(this).getString(Prefs.KEY_PENDING_HOST, Prefs.host(this));
        finishRun(getString(msgRes), false);
        if (t != null) {
            DnsAction.showManualFallback(this, t, host);
        }
    }

    private void finishRun(String toastMsg, boolean goHome) {
        handler.removeCallbacks(tickRunnable);
        handler.removeCallbacks(timeoutRunnable);
        writeTickScheduledAt = 0;
        restoreClipboardLater(300);
        // Record the outcome without changing the automation or navigation path.
        DnsState.Target attempted = Prefs.parsePendingTarget(
                Prefs.get(this).getString(Prefs.KEY_PENDING, null));
        String attemptedHost = Prefs.get(this).getString(Prefs.KEY_PENDING_HOST, "");
        if (attempted != null) {
            boolean verified = goHome && DnsController.readState(this).matchesTarget(attempted, attemptedHost);
            SwitchHistory.record(this, LayerMode.ACCESSIBILITY, verified, verified ? "VERIFIED" : "NOT_VERIFIED");
        }
        Prefs.get(this).edit()
                .remove(Prefs.KEY_PENDING)
                .remove(Prefs.KEY_ACTIVE_AT)
                .apply();
        writeSession = null;
        saveClicked = false;
        stoppedThisRun = true;
        if (goHome) {
            boolean homeOk = performGlobalAction(GLOBAL_ACTION_HOME);
            DebugLog.add(this, "returned to home screen ok=" + homeOk);
        }
        DnsWidget.updateAll(this);
        if (toastMsg != null && !toastMsg.isEmpty()) {
            Toast.makeText(this, toastMsg, Toast.LENGTH_LONG).show();
        }
    }

    private static void safeRefresh(AccessibilityNodeInfo n) {
        if (n == null) return;
        try { n.refresh(); } catch (Exception ignored) {}
    }

    private String doneMessage(DnsState.Target t) {
        if (t == DnsState.Target.ON) return getString(R.string.done_on, Prefs.profileName(this));
        if (t == DnsState.Target.AUTOMATIC) return getString(R.string.done_auto);
        return getString(R.string.done_off);
    }

    private static String labelOf(AccessibilityNodeInfo n) {
        if (n == null) return "";
        String t = n.getText() == null ? "" : n.getText().toString().trim();
        if (!t.isEmpty()) return t;
        return n.getContentDescription() == null
                ? "" : n.getContentDescription().toString().trim();
    }

    private static String textOf(AccessibilityNodeInfo n) {
        if (n == null || n.getText() == null) return "";
        return n.getText().toString();
    }

    private static String hintOf(AccessibilityNodeInfo n) {
        if (n == null) return "";
        if (Build.VERSION.SDK_INT >= 26 && n.getHintText() != null) {
            return n.getHintText().toString();
        }
        return "";
    }

    private static String dumpTree(List<DialogLogic.Node> roots) {
        StringBuilder sb = new StringBuilder();
        List<DialogLogic.Node> all = DialogLogic.flatten(roots);
        int limit = Math.min(all.size(), 180);
        for (int i = 0; i < limit; i++) {
            DialogLogic.Node n = all.get(i);
            sb.append("w").append(n.window())
              .append(" ").append(n.className())
              .append(" id=").append(n.viewId())
              .append(" clk=").append(n.clickable())
              .append(" chk=").append(n.checkable()).append("/").append(n.checked())
              .append(" edt=").append(n.editable())
              .append(" txt=\"").append(n.text()).append("\"\n");
        }
        return sb.toString();
    }

    private Wrap wrap(AccessibilityNodeInfo info, Wrap parent, int window) {
        return new Wrap(info, parent, window);
    }

    private static final class Wrap implements DialogLogic.Node {
        final AccessibilityNodeInfo info;
        final Wrap parent;
        final int window;
        final Rect rect = new Rect();
        List<DialogLogic.Node> kids;

        Wrap(AccessibilityNodeInfo info, Wrap parent, int window) {
            this.info = info;
            this.parent = parent;
            this.window = window;
            info.getBoundsInScreen(rect);
        }

        @Override public String text() { return labelOf(info); }
        @Override public String viewId() { return info.getViewIdResourceName(); }
        @Override public String className() {
            return info.getClassName() == null ? "" : info.getClassName().toString();
        }
        @Override public boolean checkable() { return info.isCheckable(); }
        @Override public boolean checked() { return info.isChecked(); }
        @Override public boolean editable() { return info.isEditable(); }
        @Override public boolean clickable() { return info.isClickable(); }
        @Override public boolean enabled() { return info.isEnabled(); }
        @Override public boolean visibleToUser() { return info.isVisibleToUser(); }
        @Override public int left() { return rect.left; }
        @Override public int top() { return rect.top; }
        @Override public int right() { return rect.right; }
        @Override public int bottom() { return rect.bottom; }
        @Override public int window() { return window; }
        @Override public DialogLogic.Node parent() { return parent; }

        @Override public List<DialogLogic.Node> children() {
            if (kids != null) return kids;
            kids = new ArrayList<>();
            int count = info.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo c = info.getChild(i);
                if (c != null) kids.add(new Wrap(c, this, window));
            }
            return kids;
        }
    }
}
