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
}
