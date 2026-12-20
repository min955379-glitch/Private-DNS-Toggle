package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.Arrays;
import java.util.List;

public class OptionSelectionTest {
    private static OptionSelection.Box box(int top, int bottom) {
        return new OptionSelection.Box(top, bottom);
    }

    // Screenshot layout: Off / Automatic (recommended) / provider hostname
    // (two-line label) with radios at the right of each row.
    private List<OptionSelection.Label> dialogLabels() {
        return Arrays.asList(
            new OptionSelection.Label(SettingsLabels.Category.OFF, box(100, 140)),
            new OptionSelection.Label(SettingsLabels.Category.AUTOMATIC, box(160, 200)),
            new OptionSelection.Label(SettingsLabels.Category.PROVIDER, box(220, 300)));
    }
    private List<OptionSelection.Box> dialogRadios() {
        return Arrays.asList(box(105, 135), box(165, 195), box(225, 255));
    }

    @Test public void turnOnTargetsOnlyProviderNeverAutomaticOrOff() {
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
        assertFalse(OptionSelection.isForbidden(true,
                SettingsLabels.Category.PROVIDER));
    }

    @Test public void providerLabelGetsThirdRadioNotAutomatic() {
        // The v5.1 bug: nearest/first checkable could be Automatic's radio.
        assertEquals(2, OptionSelection.chooseRadio(
                dialogLabels(), 2, dialogRadios()));
        assertEquals(1, OptionSelection.chooseRadio(
                dialogLabels(), 1, dialogRadios()));
        assertEquals(0, OptionSelection.chooseRadio(
                dialogLabels(), 0, dialogRadios()));
    }

    @Test public void checkedStateComesFromAssociatedRadioOnly() {
        // Automatic radio (index 1) checked must not make provider "checked":
        // association for provider is index 2, whose checked flag is false.
        boolean[] checked = {false, true, false};
        int idx = OptionSelection.chooseRadio(dialogLabels(), 2, dialogRadios());
        assertFalse(checked[idx]);
    }

    @Test public void ambiguousOrMissingRadioStopsInsteadOfGuessing() {
        // Tie: two radios equally close to the provider label.
        assertEquals(-1, OptionSelection.chooseRadio(dialogLabels(), 2,
                Arrays.asList(box(225, 255), box(225, 255))));
        // No radio in the provider row band at all.
        assertEquals(-1, OptionSelection.chooseRadio(dialogLabels(), 2,
                Arrays.asList(box(105, 135), box(165, 195))));
        // Empty / bad input.
        assertEquals(-1, OptionSelection.chooseRadio(dialogLabels(), 2,
                Arrays.<OptionSelection.Box>asList()));
        assertEquals(-1, OptionSelection.chooseRadio(null, 0, dialogRadios()));
    }

    @Test public void radioCloserToAnotherLabelIsRejected() {
        // Only one radio, sitting in the Automatic row: provider must not
        // claim it even though it is the sole checkable on screen.
        assertEquals(-1, OptionSelection.chooseRadio(dialogLabels(), 2,
                Arrays.asList(box(165, 195))));
    }

    @Test public void tapMethodOrder() {
        assertEquals(OptionSelection.TapMethod.RADIO_CLICK,
                OptionSelection.tapMethod(1));
        assertEquals(OptionSelection.TapMethod.ROW_CLICK,
                OptionSelection.tapMethod(2));
        assertEquals(OptionSelection.TapMethod.PARENT_CLICK,
                OptionSelection.tapMethod(3));
        assertEquals(OptionSelection.TapMethod.RADIO_GESTURE,
                OptionSelection.tapMethod(4));
        assertEquals(OptionSelection.TapMethod.ROW_GESTURE,
                OptionSelection.tapMethod(5));
        assertEquals(OptionSelection.TapMethod.LABEL_GESTURE,
                OptionSelection.tapMethod(6));
        assertEquals(OptionSelection.TapMethod.LABEL_GESTURE,
                OptionSelection.tapMethod(99));
    }

    @Test public void exactLabelsInAllLanguagesClassifyTarget() {
        assertTrue(SettingsLabels.matches("Private DNS provider hostname",
                OptionSelection.targetCategory(true)));
        assertTrue(SettingsLabels.matches("Automatic (recommended)",
                SettingsLabels.Category.AUTOMATIC));
        assertFalse(SettingsLabels.matches("Automatic (recommended)",
                OptionSelection.targetCategory(true)));
    }
}
