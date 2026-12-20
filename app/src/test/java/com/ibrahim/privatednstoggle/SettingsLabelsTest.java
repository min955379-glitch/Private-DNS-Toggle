package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class SettingsLabelsTest {
    @Test public void englishLabels() {
        assertTrue(SettingsLabels.matches("Off", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("  automatic (recommended) ",
                SettingsLabels.Category.AUTOMATIC));
        assertTrue(SettingsLabels.matches("Private DNS provider hostname",
                SettingsLabels.Category.PROVIDER));
        assertTrue(SettingsLabels.matches("Save", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Private DNS",
                SettingsLabels.Category.PRIVATE_DNS));
        assertTrue(SettingsLabels.matches("Network & internet",
                SettingsLabels.Category.NAV));
    }

    @Test public void otherLanguages() {
        // UR, HI, AR, ES, FR, PT, ID, TR, RU samples per category.
        assertTrue(SettingsLabels.matches("بند", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("बंद", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("إيقاف", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("Desactivado",
                SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("Désactivé",
                SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("Desativado",
                SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("Mati", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("Kapalı", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("Выключено",
                SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("خودکار",
                SettingsLabels.Category.AUTOMATIC));
        assertTrue(SettingsLabels.matches("محفوظ کریں",
                SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Guardar",
                SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Enregistrer",
                SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Simpan", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Kaydet", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Сохранить",
                SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("نجی DNS",
                SettingsLabels.Category.PRIVATE_DNS));
        assertTrue(SettingsLabels.matches("Özel DNS",
                SettingsLabels.Category.PRIVATE_DNS));
        assertTrue(SettingsLabels.matches("Частный DNS",
                SettingsLabels.Category.PRIVATE_DNS));
        assertTrue(SettingsLabels.matches("Red e Internet",
                SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("Сеть и интернет",
                SettingsLabels.Category.NAV));
    }

    @Test public void noLooseSubstringMatching() {
        assertFalse(SettingsLabels.matches("Turn off Wi-Fi",
                SettingsLabels.Category.OFF));
        assertFalse(SettingsLabels.matches(null, SettingsLabels.Category.OFF));
        assertFalse(SettingsLabels.matches("", SettingsLabels.Category.SAVE));
    }

    @Test public void privateDnsRowDetection() {
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS"));
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS: Off"));
        assertFalse(SettingsLabels.isPrivateDnsRow(
                "Private DNS provider hostname"));
        assertFalse(SettingsLabels.isPrivateDnsRow("Wi-Fi"));
    }

    @Test public void viewIdClassification() {
        assertEquals(SettingsLabels.Category.PRIVATE_DNS,
                SettingsLabels.classifyViewId(
                        "com.android.settings:id/private_dns_settings"));
        assertEquals(SettingsLabels.Category.OFF,
                SettingsLabels.classifyViewId(
                        "com.android.settings:id/private_dns_mode_off"));
        assertEquals(SettingsLabels.Category.AUTOMATIC,
                SettingsLabels.classifyViewId(
                        "com.android.settings:id/private_dns_mode_opportunistic"));
        assertEquals(SettingsLabels.Category.PROVIDER,
                SettingsLabels.classifyViewId(
                        "com.android.settings:id/private_dns_mode_hostname"));
        assertEquals(SettingsLabels.Category.SAVE,
                SettingsLabels.classifyViewId("android:id/button1"));
        assertNull(SettingsLabels.classifyViewId("com.android.settings:id/title"));
        assertNull(SettingsLabels.classifyViewId(null));
    }
}
