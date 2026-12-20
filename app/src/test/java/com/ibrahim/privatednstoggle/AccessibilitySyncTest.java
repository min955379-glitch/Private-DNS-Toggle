package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Prevents package-list drift between accessibility_config.xml,
 *  DnsAccessibilityService.SETTINGS_PACKAGES, and AndroidManifest.xml <queries>. */
public class AccessibilitySyncTest {

    private File locate(String relFromApp) {
        File f = new File(relFromApp);
        if (f.exists()) return f;
        return new File("app/" + relFromApp);
    }

    @Test public void accessibilityXmlMatchesServicePackageSetExactly() throws Exception {
        String xml = new String(
                Files.readAllBytes(locate("src/main/res/xml/accessibility_config.xml").toPath()),
                StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("android:packageNames=\"([^\"]+)\"").matcher(xml);
        assertTrue("packageNames attribute missing", m.find());
        Set<String> xmlPkgs = new HashSet<>(Arrays.asList(m.group(1).split(",")));
        assertEquals("XML packageNames must match SETTINGS_PACKAGES 1:1",
                DnsAccessibilityService.SETTINGS_PACKAGES, xmlPkgs);
        assertTrue(xmlPkgs.contains("com.tecno.settings"));
        assertTrue(xmlPkgs.contains("com.itel.settings"));
        assertTrue(xmlPkgs.contains("com.oplus.settings"));
        assertTrue(xmlPkgs.contains("com.oplus.wirelesssettings"));
        assertTrue(xmlPkgs.contains("com.coloros.wirelesssettings"));
        assertTrue(xmlPkgs.contains("com.transsion.settings.intelligence"));
        assertTrue(xmlPkgs.contains("com.android.settings.intelligence"));
    }

    @Test public void manifestQueriesIncludeWirelessSettingsAndKeyOems() throws Exception {
        String manifest = new String(
                Files.readAllBytes(locate("src/main/AndroidManifest.xml").toPath()),
                StandardCharsets.UTF_8);
        assertTrue(manifest.contains("android.settings.WIRELESS_SETTINGS"));
        assertTrue(manifest.contains("android.settings.PRIVATE_DNS_SETTINGS"));
        assertTrue(manifest.contains("android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION"));
        assertTrue(manifest.contains("android.permission.ACCESS_NETWORK_STATE"));
        assertTrue(manifest.contains("com.tecno.settings"));
        assertTrue(manifest.contains("com.itel.settings"));
        assertTrue(manifest.contains("com.oplus.settings"));
        assertTrue(manifest.contains("com.oplus.wirelesssettings"));
        assertTrue(manifest.contains("UpdateInstallReceiver"));
        assertTrue(manifest.contains("UpdateJobService"));
        assertTrue(manifest.contains("android.permission.BIND_JOB_SERVICE"));
        assertTrue(manifest.contains("PackageReplacedReceiver"));
        assertTrue(manifest.contains("WidgetToggleReceiver"));
        assertTrue(manifest.contains("android:taskAffinity=\"\""));
        assertTrue(manifest.contains("android:supportsRtl=\"true\""));
    }
}
