package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Verifies phone_settings_map.json parses cleanly, matches the asset copy,
 *  and routes all major Android brands accurately. */
public class PhoneBrandMapTest {

    private File locate(String relFromRoot) {
        File f = new File(relFromRoot);
        if (f.exists()) return f;
        return new File("../" + relFromRoot);
    }

    @Test public void rootMapAndAssetCopyAreIdenticalAndParse() throws Exception {
        String rootJson = new String(
                Files.readAllBytes(locate("phone_settings_map.json").toPath()),
                StandardCharsets.UTF_8);
        String assetJson = new String(
                Files.readAllBytes(locate("app/src/main/assets/phone_settings_map.json").toPath()),
                StandardCharsets.UTF_8);
        assertEquals("phone_settings_map.json and asset copy drifted", rootJson, assetJson);

        PhoneBrandMap map = PhoneBrandMap.parse(assetJson);
        assertTrue(map.brands.size() >= 12);
        assertEquals("samsung", map.match("Samsung", "samsung").id);
        assertEquals("google", map.match("Google", "google").id);
        assertEquals("xiaomi", map.match("Xiaomi", "Redmi").id);
        assertEquals("xiaomi", map.match("Xiaomi", "POCO").id);
        assertEquals("oppo", map.match("OPPO", "OPPO").id);
        assertEquals("realme", map.match("realme", "realme").id);
        assertEquals("oneplus", map.match("OnePlus", "OnePlus").id);
        assertEquals("vivo", map.match("vivo", "iQOO").id);
        assertEquals("transsion", map.match("INFINIX", "Infinix").id);
        assertEquals("transsion", map.match("TECNO", "TECNO").id);
        assertEquals("transsion", map.match("itel", "itel").id);
        assertEquals("motorola", map.match("motorola", "motorola").id);
        assertEquals("nothing", map.match("Nothing", "Nothing").id);
        assertEquals("huawei_honor", map.match("HUAWEI", "HUAWEI").id);
        assertEquals("other", map.match("UnknownOEM", "Mystery").id);

        PhoneBrandMap.BrandProfile inf = map.match("INFINIX", "Infinix");
        assertTrue("Infinix nav must include Other Connection",
                inf.navLabels.contains("Other Connection"));
        assertTrue("Infinix nav must include More connections and Multi-Device Connection",
                inf.navLabels.contains("More connections")
                && inf.navLabels.contains("Multi-Device Connection"));
        assertTrue("Transsion nav must include Connection & sharing, Connections and Sharing, Connections, More connectivity",
                inf.navLabels.contains("Connection & sharing")
                && inf.navLabels.contains("Connections and Sharing")
                && inf.navLabels.contains("Connections")
                && inf.navLabels.contains("More connectivity"));
        assertFalse("Infinix intents must skip broken WIRELESS_SETTINGS stub",
                inf.intents.contains("android.settings.WIRELESS_SETTINGS"));
        assertEquals("android.settings.SETTINGS", inf.intents.get(1));
        assertTrue("Vivo nav must include Other network & connections",
                map.match("vivo", "vivo").navLabels.contains("Other network & connections"));
        assertTrue("Huawei/Honor skin must include HarmonyOS",
                map.match("HUAWEI", "HUAWEI").skin.contains("HarmonyOS"));
        assertTrue("Xiaomi adbNote must mention Security settings",
                map.match("Xiaomi", "Xiaomi").adbNote.toLowerCase().contains("security"));
    }

    @Test public void preferredSearchKeywordSupportsRtlAndMajorLocales() throws Exception {
        String json = new String(
                Files.readAllBytes(locate("app/src/main/assets/phone_settings_map.json").toPath()),
                StandardCharsets.UTF_8);
        PhoneBrandMap map = PhoneBrandMap.parse(json);
        assertEquals("Private DNS", map.preferredSearchKeyword("en-US"));
        assertEquals("نجی DNS", map.preferredSearchKeyword("ur-PK"));
        assertEquals("DNS الخاص", map.preferredSearchKeyword("ar"));
        assertEquals("私人 DNS", map.preferredSearchKeyword("zh-CN"));
        assertEquals("DNS Pribadi", map.preferredSearchKeyword("id-ID"));
    }
}
