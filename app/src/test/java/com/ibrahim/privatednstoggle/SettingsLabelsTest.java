package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class SettingsLabelsTest {
    @Test public void multiLanguageLabelsAndOemWording() {
        assertTrue(SettingsLabels.matches("Other Connection", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("Connection & sharing", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("More connectivity options", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("Specify private DNS provider", SettingsLabels.Category.PROVIDER));
        assertTrue(SettingsLabels.matches("Specified encrypted DNS service", SettingsLabels.Category.PROVIDER));
        assertTrue(SettingsLabels.matches("Designated Private DNS", SettingsLabels.Category.PROVIDER));
        assertTrue(SettingsLabels.matches("Aus", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("বন্ধ", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("خاموش", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("关闭", SettingsLabels.Category.OFF));
        assertTrue(SettingsLabels.matches("منتخب", SettingsLabels.Category.PROVIDER) == false);
        assertTrue(SettingsLabels.matches("Speichern", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("محفوظ کریں", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Apply", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Confirm", SettingsLabels.Category.SAVE));
        assertTrue(SettingsLabels.matches("Wireless & networks", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("More connections", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("Connections and Sharing", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("Other network & connections", SettingsLabels.Category.NAV));
        assertTrue(SettingsLabels.matches("Specified DNS", SettingsLabels.Category.PROVIDER));
    }

    @Test public void privateDnsRowRejectsProviderOption() {
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS"));
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS: dns.adguard-dns.com"));
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS\nOff"));
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS, Automatic"));
        assertTrue(SettingsLabels.isPrivateDnsRow("Private DNS dns.adguard-dns.com"));
        assertFalse(SettingsLabels.isPrivateDnsRow("Private DNS provider hostname"));
    }

    @Test public void classifyViewIdDoesNotConfuseDataSaverWithSave() {
        assertNull(SettingsLabels.classifyViewId("com.android.settings:id/data_saver_switch"));
        assertNull(SettingsLabels.classifyViewId("com.android.settings:id/power_save_mode"));
        assertEquals(SettingsLabels.Category.SAVE,
                SettingsLabels.classifyViewId("android:id/button1"));
        assertEquals(SettingsLabels.Category.PROVIDER,
                SettingsLabels.classifyViewId("com.android.settings:id/private_dns_mode_provider_hostname"));
    }

    @Test public void searchHelpersRecognizeSearchUi() {
        assertTrue(SettingsLabels.isSearchTriggerText("Search settings"));
        assertTrue(SettingsLabels.isSearchTriggerText("ترتیبات تلاش کریں"));
        assertTrue(SettingsLabels.isSearchTriggerText("搜索设置"));
        assertTrue(SettingsLabels.isSearchViewId("com.android.settings.intelligence:id/search_src_text"));
        assertTrue(SettingsLabels.isSearchViewId("com.android.settings:id/open_search_view_edit_text"));
        assertFalse(SettingsLabels.isSearchViewId("com.android.settings:id/private_dns_mode_off"));
    }
}
