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
}
