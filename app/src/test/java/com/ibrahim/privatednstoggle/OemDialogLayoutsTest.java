package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;

/** Simulates OEM-specific Private DNS dialogs, safety guards against unrelated
 *  3-radio Settings popups, Urdu markers, and high-DPI scaling. */
public class OemDialogLayoutsTest {

    private static DialogLogicTest.Fake node(String text, String id, String cls,
                                             boolean clickable, boolean checkable,
                                             boolean checked, boolean editable,
                                             int l, int t, int r, int b) {
        DialogLogicTest.Fake f = new DialogLogicTest.Fake(text, t).bounds(l, t, r, b);
        f.viewId = id; f.cls = cls; f.clickable = clickable;
        f.checkable = checkable; f.checked = checked; f.editable = editable;
        return f;
    }

    @Test public void unrelatedThreeRadioDialogIsRejectedSafely() {
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 0, 1080, 900);
        root.add(node("Preferred network type", null, "android.widget.TextView",
                false, false, false, false, 40, 20, 700, 90));
        root.add(node("5G/LTE/3G", null, "android.widget.RadioButton",
                true, true, true, false, 40, 140, 900, 240));
        root.add(node("LTE/3G", null, "android.widget.RadioButton",
                true, true, false, false, 40, 260, 900, 360));
        root.add(node("2G only", null, "android.widget.RadioButton",
                true, true, false, false, 40, 380, 900, 480));
        root.add(node("Save", "android:id/button1", "android.widget.Button",
                true, false, false, false, 700, 600, 960, 700));
        assertNull("Unrelated 3-radio dialog MUST NOT match",
                DialogLogic.detect(Arrays.<DialogLogic.Node>asList(root), 2.5f));
    }

    @Test public void infinixDesignatedDnsDialogMatchesAtHighDensity() {
        float density = 3.0f;
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 0, 1080, 1600);
        root.add(node("Private DNS", null, "android.widget.TextView",
                false, false, false, false, 60, 100, 800, 200));
        root.add(node("Off", null, "android.widget.RadioButton",
                true, true, false, false, 60, 240, 980, 380));
        root.add(node("Automatic", null, "android.widget.RadioButton",
                true, true, true, false, 60, 400, 980, 540));
        root.add(node("Designated Private DNS", null, "android.widget.RadioButton",
                true, true, false, false, 60, 560, 980, 700));
        root.add(node("dns.adguard-dns.com", "com.android.settings:id/hostname",
                "android.widget.EditText", true, false, false, true, 60, 740, 980, 900));
        root.add(node("Save", "android:id/button1", "android.widget.Button",
                true, false, false, false, 700, 1000, 980, 1140));

        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root), density);
        assertNotNull(d);
        assertTrue(d.hasThreeRadios());
        assertEquals(SettingsLabels.Category.PROVIDER, d.labelCategories.get(2));
        assertTrue(d.targetChecked(DnsState.Target.AUTOMATIC));
        assertFalse(d.targetChecked(DnsState.Target.ON));
    }

    @Test public void urduSelectedMarkersAreParsedCorrectly() {
        DialogLogicTest.Fake sel = node("بند منتخب", null, "android.widget.LinearLayout",
                true, false, false, false, 0, 0, 800, 120);
        DialogLogicTest.Fake notSel = node("خودکار منتخب نہیں", null, "android.widget.LinearLayout",
                true, false, false, false, 0, 120, 800, 240);
        assertEquals(Boolean.TRUE, DialogLogic.selectedMarker(sel));
        assertEquals(Boolean.FALSE, DialogLogic.selectedMarker(notSel));
    }

    @Test public void xosHiddenEditTextAndPlainRowsMatchSafely() {
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 0, 720, 1600);
        root.add(node("Private DNS", null, "android.widget.TextView",
                false, false, false, false, 48, 220, 500, 290));
        DialogLogicTest.Fake off = node(null, null, "android.widget.LinearLayout",
                true, false, false, false, 48, 320, 672, 430);
        off.add(node("Off", null, "android.widget.TextView",
                false, false, false, false, 80, 340, 400, 410));
        root.add(off);
        DialogLogicTest.Fake auto = node(null, null, "android.widget.LinearLayout",
                true, false, false, false, 48, 440, 672, 550);
        auto.add(node("Automatic", null, "android.widget.TextView",
                false, false, false, false, 80, 460, 400, 530));
        root.add(auto);
        DialogLogicTest.Fake prov = node(null, null, "android.widget.LinearLayout",
                true, false, false, false, 48, 560, 672, 670);
        prov.add(node("Private DNS provider hostname", null, "android.widget.TextView",
                false, false, false, false, 80, 580, 620, 650));
        root.add(prov);
        // Clickable TextView Save button (common on XOS/MIUI/ColorOS sheets).
        root.add(node("Save", null, "android.widget.TextView",
                true, false, false, false, 480, 720, 650, 810));

        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root), 2.0f);
        assertNotNull("Dialog with hidden EditText and clickable TextView Save must match", d);
        assertTrue(d.rowMode());
        assertTrue(d.hasThreeOptions());
        assertNotNull(d.save);
        assertEquals("Save", d.save.text());
        assertEquals(SettingsLabels.Category.OFF, d.labelCategories.get(0));
        assertEquals(SettingsLabels.Category.AUTOMATIC, d.labelCategories.get(1));
        assertEquals(SettingsLabels.Category.PROVIDER, d.labelCategories.get(2));
    }

    @Test public void fourCheckableWidgetsStillPickThreeDnsRadios() {
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 0, 1080, 1800);
        root.add(node("Private DNS", null, "android.widget.TextView",
                false, false, false, false, 60, 100, 800, 190));
        root.add(node("Extra toggle", null, "android.widget.RadioButton",
                true, true, false, false, 60, 220, 980, 320));
        root.add(node("Off", null, "android.widget.RadioButton",
                true, true, false, false, 60, 340, 980, 440));
        root.add(node("Automatic", null, "android.widget.RadioButton",
                true, true, true, false, 60, 460, 980, 560));
        root.add(node("Private DNS provider hostname", null, "android.widget.RadioButton",
                true, true, false, false, 60, 580, 980, 680));
        root.add(node("Save", "android:id/button1", "android.widget.Button",
                true, false, false, false, 700, 800, 980, 920));

        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root), 2.5f);
        assertNotNull(d);
        assertTrue(d.hasThreeRadios());
        assertEquals(1, d.checkedIndex());
        assertEquals("Private DNS provider hostname", d.targetOption(DnsState.Target.ON).text());
    }

    @Test public void searchEditTextIsNotMistakenForDnsDialogOrBlocker() {
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 0, 1080, 1920);
        root.add(node("Private DNS", "com.android.settings.intelligence:id/search_src_text",
                "android.widget.EditText", true, false, false, true, 60, 80, 980, 180));
        DialogLogicTest.Fake resultRow = node("Private DNS", null, "android.widget.TextView",
                true, false, false, false, 60, 260, 980, 360);
        root.add(resultRow);
        assertFalse("Search box must not mark search results screen as a dialog",
                DialogLogic.isInsideDialog(
                        Arrays.<DialogLogic.Node>asList(root), resultRow, 2.5f));
    }

    @Test public void rowSelectedStateReadsChildRadioChecked() {
        DialogLogicTest.Fake row = node(null, null, "android.widget.LinearLayout",
                true, false, false, false, 0, 0, 800, 120);
        row.add(node("Off", null, "android.widget.TextView",
                false, false, false, false, 40, 20, 400, 100));
        row.add(node(null, null, "android.widget.RadioButton",
                false, true, true, false, 680, 20, 760, 100));
        assertEquals(Boolean.TRUE, DialogLogic.rowSelectedState(row));
    }

    @Test public void infinixHot10ToolbarTitleIsNotClickableRow() {
        // Exact structure from Infinix HOT 10 (X682B, Android 10) debug dump.
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 0, 720, 1600);
        DialogLogicTest.Fake title = node("Network & internet", null, "android.widget.TextView",
                false, false, false, false, 120, 90, 420, 178);
        root.add(title);
        assertFalse("Static ActionBar title must never be treated as clickable nav row",
                DialogLogic.hasClickableAncestor(title));

        DialogLogicTest.Fake row = node(null, null, "android.widget.LinearLayout",
                true, false, false, false, 0, 220, 720, 340);
        DialogLogicTest.Fake rowTitle = node("More connections", "android:id/title",
                "android.widget.TextView", false, false, false, false, 120, 240, 500, 300);
        row.add(rowTitle);
        root.add(row);
        assertTrue("Settings row title inside clickable LinearLayout must pass",
                DialogLogic.hasClickableAncestor(rowTitle));
        assertFalse(DialogLogic.isToolbarNode(rowTitle));

        DialogLogicTest.Fake toolbar = node(null, "com.android.settings:id/action_bar",
                "android.widget.Toolbar", true, false, false, false, 0, 60, 720, 180);
        DialogLogicTest.Fake tbTitle = node("Network & internet", null,
                "android.widget.TextView", false, false, false, false, 120, 90, 420, 178);
        toolbar.add(tbTitle);
        assertTrue("Title inside Toolbar must be blocked even if Toolbar is clickable",
                DialogLogic.isToolbarNode(tbTitle));
    }

    @Test public void infinixNote50SelectPrivateDnsModeDialogMatches() {
        DialogLogicTest.Fake root = node(null, null, "android.widget.FrameLayout",
                false, false, false, false, 0, 800, 1080, 2340);
        root.add(node("Select Private DNS Mode", null, "android.widget.TextView",
                false, false, false, false, 120, 900, 960, 990));
        root.add(node("Off", null, "android.widget.RadioButton",
                true, true, true, false, 60, 1040, 1020, 1180));
        root.add(node("Automatic", null, "android.widget.RadioButton",
                true, true, false, false, 60, 1200, 1020, 1340));
        root.add(node("Private DNS provider hostname", null, "android.widget.RadioButton",
                true, true, false, false, 60, 1360, 1020, 1520));
        root.add(node("DNS.adguard.com", null, "android.widget.EditText",
                true, false, false, true, 60, 1560, 1020, 1680));
        root.add(node("Cancel", null, "android.widget.Button",
                true, false, false, false, 60, 1980, 520, 2120));
        root.add(node("Save", null, "android.widget.Button",
                true, false, false, false, 560, 1980, 1020, 2120));

        DialogLogic.Dialog d = DialogLogic.detect(
                Arrays.<DialogLogic.Node>asList(root), 2.75f);
        assertNotNull(d);
        assertTrue(d.hasThreeRadios());
        assertEquals(0, d.checkedIndex());
        assertEquals("Save", d.save.text());
        assertEquals("Private DNS provider hostname", d.targetOption(DnsState.Target.ON).text());
    }
}
