package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Fake node trees for the structure-first dialog logic (v5.3). */
public class DialogLogicTest {

    static final class Fake implements DialogLogic.Node {
        String text, viewId, cls = "android.widget.TextView";
        boolean checkable, checked, editable, clickable, enabled = true;
        boolean visible = true;
        int l, t, r, b, window = 1;
        Fake parent;
        List<DialogLogic.Node> kids = new ArrayList<>();

        Fake(String text, int top) {
            this.text = text; this.t = top; this.b = top + 40;
            this.l = 0; this.r = 800;
        }
        Fake bounds(int l, int t, int r, int b) {
            this.l = l; this.t = t; this.r = r; this.b = b; return this;
        }
        Fake radio(boolean checked) {
            cls = "android.widget.RadioButton"; checkable = true;
            this.checked = checked; clickable = true; return this;
        }
        Fake add(Fake child) {
            child.parent = this; child.window = window; kids.add(child);
            return this;
        }
        public String text() { return text; }
        public String viewId() { return viewId; }
        public String className() { return cls; }
        public boolean checkable() { return checkable; }
        public boolean checked() { return checked; }
        public boolean editable() { return editable; }
        public boolean clickable() { return clickable; }
        public boolean enabled() { return enabled; }
        public boolean visibleToUser() { return visible; }
        public int left() { return l; }
        public int top() { return t; }
        public int right() { return r; }
        public int bottom() { return b; }
        public int window() { return window; }
        public DialogLogic.Node parent() { return parent; }
        public List<DialogLogic.Node> children() { return kids; }
    }

    private static Fake row(String label, int top, boolean checked) {
        Fake row = new Fake(null, top).bounds(0, top, 1000, top + 120);
        row.cls = "android.widget.LinearLayout"; row.clickable = true;
        row.add(new Fake(label, top + 10).bounds(40, top + 10, 700, top + 60));
        row.add(new Fake(null, top + 10).bounds(850, top + 10, 950, top + 110)
                .radio(checked));
        return row;
    }

    private static Fake field(boolean enabled, String text) {
        Fake f = new Fake(text, 560).bounds(40, 560, 960, 640);
        f.cls = "android.widget.EditText"; f.editable = true;
        f.enabled = enabled; f.viewId = "com.android.settings:id/hostname";
        return f;
    }

    private static Fake button(String text, String id, int l, int r) {
        Fake b = new Fake(text, 700).bounds(l, 700, r, 780);
        b.cls = "android.widget.Button"; b.clickable = true; b.viewId = id;
        return b;
    }

    /** Samsung-style dialog: title, 3 rows (Automatic checked), disabled
     *  hostname field, Cancel/Save. */
    private static Fake dialog(String[] labels, boolean fieldEnabled) {
        Fake root = new Fake(null, 0).bounds(0, 0, 1080, 900);
        root.cls = "android.widget.FrameLayout";
        root.add(new Fake("Private DNS", 20).bounds(40, 20, 600, 90));
        root.add(row(labels[0], 120, false));
        root.add(row(labels[1], 260, true));
        root.add(row(labels[2], 400, false));
        root.add(field(fieldEnabled, null));
        root.add(button("Cancel", "android:id/button2", 500, 720));
        root.add(button("Save", "android:id/button1", 740, 1000));
        return root;
    }

    private static final String[] EN = {"Off", "Automatic (recommended)",
            "Private DNS provider hostname"};

    @Test public void threeRadiosWithLabelsOrderMapping() {
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(dialog(EN, false)));
        assertNotNull(d);
        assertTrue(d.byStructure);
        assertTrue(d.hasThreeRadios());
        assertEquals(1, d.checkedIndex()); // Automatic
        assertFalse(d.targetChecked(true));  // provider not checked
        assertFalse(d.targetChecked(false)); // Off not checked
        assertEquals(SettingsLabels.Category.OFF, d.labelCategories.get(0));
        assertEquals(SettingsLabels.Category.AUTOMATIC,
                d.labelCategories.get(1));
        assertEquals(SettingsLabels.Category.PROVIDER,
                d.labelCategories.get(2));
        assertFalse(d.labelDisagreesWithOrder);
        assertNotNull(d.editable);
        assertEquals("Save", d.save.text());
    }

    @Test public void threeRadiosUnknownLabelsOrderOnly() {
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(
                        dialog(new String[]{"Xyz", "Abc", "Qqq"}, false)));
        assertNotNull(d);
        assertTrue(d.hasThreeRadios());
        assertEquals(2, d.targetIndex(true));
        assertEquals(0, d.targetIndex(false));
        assertNull(d.labelCategories.get(2));
        assertFalse(d.labelDisagreesWithOrder);
    }

    @Test public void labelsDisagreeingWithOrderTrustOrder() {
        // Labels swapped: order mapping still wins, disagreement logged.
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(dialog(new String[]{
                        "Private DNS provider hostname", "Off",
                        "Automatic (recommended)"}, false)));
        assertNotNull(d);
        assertTrue(d.labelDisagreesWithOrder);
        assertEquals(2, d.targetIndex(true));
        assertFalse(d.targetChecked(true));
    }

    @Test public void radioFarFromLabelStillOwnRowAndChecked() {
        // Multi-line provider row: label at top, radio centre far below
        // (the old distance tolerance would miss it).
        Fake root = new Fake(null, 0).bounds(0, 0, 1080, 1200);
        root.cls = "android.widget.FrameLayout";
        root.add(row("Off", 100, false));
        root.add(row("Automatic (recommended)", 240, false));
        Fake providerRow = new Fake(null, 380).bounds(0, 380, 1000, 900);
        providerRow.cls = "android.widget.LinearLayout";
        providerRow.clickable = true;
        providerRow.add(new Fake("Private DNS provider hostname", 390)
                .bounds(40, 390, 700, 450));
        providerRow.add(new Fake(null, 760).bounds(850, 760, 950, 860)
                .radio(true));
        root.add(providerRow);
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root));
        assertNotNull(d);
        assertTrue(d.targetChecked(true));
        assertEquals(SettingsLabels.Category.PROVIDER,
                d.labelCategories.get(2));
        assertNotNull(DialogLogic.clickableRowParent(d.targetRadio(true)));
    }

    @Test public void dialogTitleNeverTappedAsRow() {
        Fake root = dialog(EN, false);
        Fake title = (Fake) root.kids.get(0);
        assertEquals("Private DNS", title.text());
        assertTrue(DialogLogic.isInsideDialog(
                Arrays.<DialogLogic.Node>asList(root), title));
        // Even when labels are unknown, structure detects the dialog, so
        // the title still cannot fall through to the row tap.
        Fake unknown = dialog(new String[]{"X", "Y", "Z"}, false);
        assertTrue(DialogLogic.isInsideDialog(
                Arrays.<DialogLogic.Node>asList(unknown),
                (Fake) unknown.kids.get(0)));
        // A plain settings list (no dialog parts) is not inside a dialog.
        Fake list = new Fake(null, 0).bounds(0, 0, 1080, 900);
        Fake rowNode = new Fake("Private DNS", 100);
        list.add(rowNode);
        assertFalse(DialogLogic.isInsideDialog(
                Arrays.<DialogLogic.Node>asList(list), rowNode));
    }

    @Test public void boundsOnlyVisibilityIgnoresVisibleToUser() {
        Fake root = dialog(EN, false);
        for (DialogLogic.Node n : DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root))) {
            ((Fake) n).visible = false; // Samsung dialog reporting
        }
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root));
        assertNotNull(d);
        assertTrue(d.hasThreeRadios());
        assertEquals(1, d.checkedIndex());
    }

    @Test public void disabledFieldWaitsEnabledFieldDecisions() {
        Fake disabled = field(false, null);
        assertEquals(DialogLogic.FieldAction.WAIT_ENABLED,
                DialogLogic.fieldAction(disabled,
                        "Enter hostname of DNS provider",
                        "dns.adguard-dns.com"));
        Fake correct = field(true, "dns.adguard-dns.com");
        assertEquals(DialogLogic.FieldAction.SKIP_ALREADY_SET,
                DialogLogic.fieldAction(correct,
                        "Enter hostname of DNS provider",
                        "dns.adguard-dns.com"));
        // Hint shown as text is not a typed value.
        Fake hintOnly = field(true, "Enter hostname of DNS provider");
        assertEquals(DialogLogic.FieldAction.TYPE,
                DialogLogic.fieldAction(hintOnly,
                        "Enter hostname of DNS provider",
                        "dns.adguard-dns.com"));
        assertEquals(DialogLogic.FieldAction.NO_FIELD,
                DialogLogic.fieldAction(null, null, "dns.adguard-dns.com"));
    }

    @Test public void keyboardCoveringSaveHidesThenTaps() {
        Fake save = button("Save", "android:id/button1", 740, 1000);
        save.visible = false; // behind keyboard, but real bounds
        assertEquals(DialogLogic.SaveAction.HIDE_KEYBOARD_THEN_REREAD,
                DialogLogic.saveAction(save, true, 0));
        // After hiding/re-reading, tap it (bounds-only visibility).
        assertEquals(DialogLogic.SaveAction.TAP_SAVE,
                DialogLogic.saveAction(save, true, 1));
        // No keyboard: visibleToUser=false alone never blocks the tap.
        assertEquals(DialogLogic.SaveAction.TAP_SAVE,
                DialogLogic.saveAction(save, false, 0));
        // Save missing entirely: bounded search, then named stop.
        assertEquals(DialogLogic.SaveAction.HIDE_KEYBOARD_THEN_REREAD,
                DialogLogic.saveAction(null, true, 0));
        assertEquals(DialogLogic.SaveAction.STOP_SAVE_NOT_FOUND,
                DialogLogic.saveAction(null, true,
                        DialogLogic.MAX_SAVE_SEARCHES));
    }

    @Test public void failedTapRetriesInOrderThenStops() {
        assertEquals(DialogLogic.TapMethod.RADIO_CLICK,
                DialogLogic.tapMethod(1));
        assertEquals(DialogLogic.TapMethod.ROW_CLICK,
                DialogLogic.tapMethod(2));
        assertEquals(DialogLogic.TapMethod.RADIO_GESTURE,
                DialogLogic.tapMethod(3));
        assertEquals(DialogLogic.TapMethod.RADIO_CLICK,
                DialogLogic.tapMethod(4));
        assertTrue(DialogLogic.shouldRetryOption(0));
        assertTrue(DialogLogic.shouldRetryOption(
                DialogLogic.MAX_OPTION_ATTEMPTS - 1));
        assertFalse(DialogLogic.shouldRetryOption(
                DialogLogic.MAX_OPTION_ATTEMPTS));
    }

    @Test public void editablePlusPositiveButtonDetectsDialog() {
        Fake root = new Fake(null, 0).bounds(0, 0, 1080, 900);
        root.add(new Fake("Private DNS", 20));
        root.add(field(true, null));
        root.add(button("Save", "android:id/button1", 740, 1000));
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root));
        assertNotNull(d);
        assertFalse(d.byStructure);
        assertFalse(d.hasThreeRadios()); // caller stops, named step
        assertNull(d.targetRadio(true));
    }

    @Test public void saveByLabelAndRightmostPairNeverCancel() {
        // No button1 id: Save label wins.
        Fake root = new Fake(null, 0).bounds(0, 0, 1080, 900);
        root.add(button("Cancel", null, 500, 720));
        root.add(button("Save", null, 740, 1000));
        assertEquals("Save", DialogLogic.findSave(DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root)), 1).text());
        // Unknown labels: right-most of the bottom button pair.
        Fake root2 = new Fake(null, 0).bounds(0, 0, 1080, 900);
        root2.add(button("Xyz", "android:id/button2", 500, 720));
        root2.add(button("Abc", null, 740, 1000));
        assertEquals("Abc", DialogLogic.findSave(DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root2)), 1).text());
        // A lone stray button is never Save.
        Fake root3 = new Fake(null, 0).bounds(0, 0, 1080, 900);
        root3.add(button("Learn more", null, 740, 1000));
        assertNull(DialogLogic.findSave(DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root3)), 1));
    }

    @Test public void turnOnNeverTargetsAutomaticOrOff() {
        assertEquals(SettingsLabels.Category.PROVIDER,
                OptionSelection.targetCategory(true));
        assertEquals(SettingsLabels.Category.OFF,
                OptionSelection.targetCategory(false));
        assertTrue(OptionSelection.isForbidden(true,
                SettingsLabels.Category.AUTOMATIC));
        assertTrue(OptionSelection.isForbidden(true,
                SettingsLabels.Category.OFF));
        assertTrue(OptionSelection.isForbidden(false,
                SettingsLabels.Category.AUTOMATIC));
        assertTrue(OptionSelection.isForbidden(false,
                SettingsLabels.Category.PROVIDER));
    }

    // ---- v5.4: exact real dump fixture (radios=0, row containers) ----

    private static Fake dumpNode(String text, String id, String cls,
                                 boolean clickable, boolean editable,
                                 boolean enabled,
                                 int l, int t, int r, int b) {
        Fake f = new Fake(text, t).bounds(l, t, r, b);
        f.viewId = id; f.cls = cls; f.clickable = clickable;
        f.editable = editable; f.enabled = enabled; f.window = 16995;
        return f;
    }

    /** Node-for-node copy of Ibrahim's v5.3 debug dump (20 Dec 2026):
     *  no radio nodes; three clickable LinearLayout mode rows, Off
     *  Selected, hostname field disabled with the correct host. */
    private static Fake exactDumpDialog() {
        Fake root = dumpNode(null, null, "android.widget.FrameLayout",
                false, false, true, 0, 785, 1080, 2298);
        root.add(dumpNode("Private DNS",
                "com.android.settings:id/alertTitle",
                "android.widget.TextView", false, false, true,
                96, 875, 984, 941));
        Fake scroll = dumpNode(null, null, "android.widget.ScrollView",
                false, false, true, 28, 941, 1052, 2119);
        root.add(scroll);
        scroll.add(dumpNode("Private DNS uses a secure DNS connection "
                + "that can prevent others on your network from seeing "
                + "the websites you visit.",
                "com.android.settings:id/private_dns_base_summary",
                "android.widget.TextView", false, false, true,
                90, 975, 990, 1133));
        Fake off = dumpNode("Off Selected Use your network's default "
                + "DNS servers, which may or may not be secure.",
                "com.android.settings:id/private_dns_mode_off_layout",
                "android.widget.LinearLayout", true, false, true,
                73, 1144, 990, 1381);
        off.add(dumpNode("Off",
                "com.android.settings:id/radio_summary_one",
                "android.widget.TextView", false, false, true,
                202, 1183, 922, 1249));
        off.add(dumpNode("Use your network's default DNS servers, "
                + "which may or may not be secure.",
                "com.android.settings:id/private_dns_mode_off_summary",
                "android.widget.TextView", false, false, true,
                202, 1249, 922, 1342));
        scroll.add(off);
        Fake auto = dumpNode("Automatic (recommended) Not selected Use "
                + "your network's default DNS servers, which may or "
                + "may not be secure.",
                "com.android.settings:id/private_dns_mode_opportunistic_layout",
                "android.widget.LinearLayout", true, false, true,
                73, 1384, 990, 1667);
        auto.add(dumpNode("Automatic (recommended)",
                "com.android.settings:id/radio_summary_two",
                "android.widget.TextView", false, false, true,
                202, 1423, 922, 1489));
        auto.add(dumpNode("Use recommended secure DNS servers. If the "
                + "secure DNS servers aren't available, your network's "
                + "default servers will be used instead.",
                "com.android.settings:id/private_dns_mode_opportunistic_summary",
                "android.widget.TextView", false, false, true,
                202, 1489, 922, 1628));
        scroll.add(auto);
        Fake provider = dumpNode("Use recommended secure DNS servers. "
                + "If the secure DNS servers aren't available, your "
                + "network's default servers will be used instead. Not "
                + "selected Set your own private DNS provider. If the "
                + "DNS provider you set is unavailable, your phone "
                + "won't be able to connect to the internet at all.",
                "com.android.settings:id/private_dns_mode_provider_layout",
                "android.widget.LinearLayout", true, false, true,
                73, 1670, 990, 1953);
        provider.add(dumpNode("Private DNS provider hostname",
                "com.android.settings:id/radio_summary_three",
                "android.widget.TextView", false, false, true,
                202, 1709, 922, 1775));
        provider.add(dumpNode("Set your own private DNS provider. If "
                + "the DNS provider you set is unavailable, your phone "
                + "won't be able to connect to the internet at all.",
                "com.android.settings:id/private_dns_mode_provider_summary",
                "android.widget.TextView", false, false, true,
                202, 1775, 922, 1914));
        scroll.add(provider);
        scroll.add(dumpNode("dns.adguard-dns.com",
                "com.android.settings:id/private_dns_mode_provider_hostname",
                "android.widget.EditText", true, true, false,
                73, 1984, 990, 2119));
        root.add(dumpNode("Cancel", "android:id/button2",
                "android.widget.Button", true, false, true,
                96, 2119, 561, 2220));
        root.add(dumpNode("Save", "android:id/button1",
                "android.widget.Button", true, false, true,
                564, 2119, 984, 2220));
        return root;
    }

    @Test public void exactDumpRowContainersNoRadios() {
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(exactDumpDialog()));
        assertNotNull(d);
        assertTrue(d.byStructure);
        assertEquals(DialogLogic.OptionKind.ROW, d.optionKind);
        assertEquals(0, d.radios.size());
        assertTrue(d.hasThreeOptions());
        assertEquals(0, d.checkedIndex()); // Off Selected
        assertTrue(d.targetChecked(false));
        assertFalse(d.targetChecked(true));
        // Turn ON target is ONLY the provider row, never Off/Automatic.
        assertEquals("com.android.settings:id/private_dns_mode_provider_layout",
                d.targetOption(true).viewId());
        assertEquals("com.android.settings:id/private_dns_mode_off_layout",
                d.targetOption(false).viewId());
        assertEquals(SettingsLabels.Category.OFF, d.labelCategories.get(0));
        assertEquals(SettingsLabels.Category.AUTOMATIC,
                d.labelCategories.get(1));
        assertEquals(SettingsLabels.Category.PROVIDER,
                d.labelCategories.get(2));
        assertFalse(d.labelDisagreesWithOrder);
        // Disabled field with correct host: wait, never type into it.
        assertNotNull(d.editable);
        assertFalse(d.editable.enabled());
        assertEquals(DialogLogic.FieldAction.WAIT_ENABLED,
                DialogLogic.fieldAction(d.editable,
                        "Enter hostname of DNS provider",
                        "dns.adguard-dns.com"));
        assertEquals("Save", d.save.text());
        // Gesture points land inside the provider row bounds.
        DialogLogic.Node row = d.targetOption(true);
        int gx = DialogLogic.rowGestureLeftX(row);
        int gy = DialogLogic.rowGestureY(row);
        assertTrue(gx > row.left() && gx < row.right());
        assertTrue(gy > row.top() && gy < row.bottom());
    }

    @Test public void exactDumpAfterProviderTapSelectedAndFieldEnabled() {
        Fake root = exactDumpDialog();
        // Simulate the tap result: markers flip, field enables, host
        // already correct so it must not be retyped.
        for (DialogLogic.Node n : DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root))) {
            Fake f = (Fake) n;
            if (f.viewId != null && f.viewId.endsWith("_off_layout")) {
                f.text = "Off Not selected summary";
            }
            if (f.viewId != null && f.viewId.endsWith("_provider_layout")) {
                f.text = "Private DNS provider hostname Selected summary";
            }
            if (f.editable) f.enabled = true;
        }
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root));
        assertNotNull(d);
        assertEquals(2, d.checkedIndex());
        assertTrue(d.targetChecked(true));
        assertEquals(DialogLogic.FieldAction.SKIP_ALREADY_SET,
                DialogLogic.fieldAction(d.editable,
                        "Enter hostname of DNS provider",
                        "dns.adguard-dns.com"));
    }

    @Test public void rowIdsOnlyUnknownLabels() {
        Fake root = exactDumpDialog();
        for (DialogLogic.Node n : DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root))) {
            Fake f = (Fake) n;
            if (f.text != null && f.text.contains("Selected")) {
                f.text = "Xyz Selected";
            } else if (f.text != null && f.text.contains("Not selected")) {
                f.text = "Xyz Not selected";
            } else if (!f.editable) {
                f.text = "Xyz";
            }
        }
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root));
        assertNotNull(d);
        assertTrue(d.rowMode());
        assertEquals(0, d.checkedIndex());
        assertTrue(d.targetOption(true).viewId()
                .endsWith("private_dns_mode_provider_layout"));
    }

    @Test public void rowLabelsOnlyNoModeIds() {
        Fake root = exactDumpDialog();
        for (DialogLogic.Node n : DialogLogic.flatten(
                Arrays.<DialogLogic.Node>asList(root))) {
            Fake f = (Fake) n;
            if (f.viewId != null && f.viewId.contains("_layout")) {
                f.viewId = null;
            }
        }
        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root));
        assertNotNull(d);
        assertTrue(d.rowMode());
        assertEquals(0, d.checkedIndex());
        assertEquals(2, d.targetIndex(true));
        assertEquals(SettingsLabels.Category.PROVIDER,
                d.labelCategories.get(2));
    }

    @Test public void selectedMarkerParsing() {
        Fake sel = new Fake("Off Selected summary", 0);
        Fake notSel = new Fake("Automatic Not selected summary", 0);
        Fake none = new Fake("Off summary", 0);
        assertEquals(Boolean.TRUE, DialogLogic.selectedMarker(sel));
        assertEquals(Boolean.FALSE, DialogLogic.selectedMarker(notSel));
        assertNull(DialogLogic.selectedMarker(none));
    }

    @Test public void rowTapOrderClickCentreLeft() {
        assertEquals(DialogLogic.TapMethod.OPTION_ROW_CLICK,
                DialogLogic.tapMethod(1, true));
        assertEquals(DialogLogic.TapMethod.ROW_GESTURE_CENTRE,
                DialogLogic.tapMethod(2, true));
        assertEquals(DialogLogic.TapMethod.ROW_GESTURE_LEFT,
                DialogLogic.tapMethod(3, true));
        assertEquals(DialogLogic.TapMethod.OPTION_ROW_CLICK,
                DialogLogic.tapMethod(4, true));
        // Radio mode order unchanged.
        assertEquals(DialogLogic.TapMethod.RADIO_CLICK,
                DialogLogic.tapMethod(1, false));
    }
}
