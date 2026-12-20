package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ThemePaletteTest {
    @Test public void darkSlateAndAmber() {
        assertEquals("#1B1F23", ThemePalette.Dark.BG);
        assertEquals("#252A30", ThemePalette.Dark.CARD);
        assertEquals("#E8E6E1", ThemePalette.Dark.TEXT);
        assertEquals("#9AA0A6", ThemePalette.Dark.SECONDARY);
        assertEquals("#D9972B", ThemePalette.Dark.ON_BG);
        assertEquals("#1B1F23", ThemePalette.Dark.ON_TEXT);
        assertEquals("#5B6470", ThemePalette.Dark.OFF_BG);
        assertEquals("#F2F0EB", ThemePalette.Dark.OFF_TEXT);
        assertEquals("#343A41", ThemePalette.Dark.BORDER);
        assertEquals("#3FA66A", ThemePalette.Dark.OK);
        assertEquals("#D9822B", ThemePalette.Dark.WARN);
        assertEquals("#D9534F", ThemePalette.Dark.ERR);
    }

    @Test public void lightPaperAndInk() {
        assertEquals("#F5F1EA", ThemePalette.Light.BG);
        assertEquals("#FFFFFF", ThemePalette.Light.CARD);
        assertEquals("#1F2328", ThemePalette.Light.TEXT);
        assertEquals("#6B6F73", ThemePalette.Light.SECONDARY);
        assertEquals("#1F5F5B", ThemePalette.Light.ON_BG);
        assertEquals("#FFFFFF", ThemePalette.Light.ON_TEXT);
        assertEquals("#8A8F94", ThemePalette.Light.OFF_BG);
        assertEquals("#FFFFFF", ThemePalette.Light.OFF_TEXT);
        assertEquals("#DDD6C8", ThemePalette.Light.BORDER);
        assertEquals("#1E7A46", ThemePalette.Light.OK);
        assertEquals("#B5630A", ThemePalette.Light.WARN);
        assertEquals("#B3261E", ThemePalette.Light.ERR);
    }

    @Test public void colorsXmlMatchesJavaConstants() throws Exception {
        File f = new File("src/main/res/values/colors.xml");
        if (!f.exists()) f = new File("app/src/main/res/values/colors.xml");
        String xml = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertTrue(xml.contains(ThemePalette.Dark.BG));
        assertTrue(xml.contains(ThemePalette.Dark.ON_BG));
        assertTrue(xml.contains(ThemePalette.Dark.OK));
        assertTrue(xml.contains(ThemePalette.Light.BG));
        assertTrue(xml.contains(ThemePalette.Light.ON_BG));
        assertTrue(xml.contains(ThemePalette.Light.ERR));
    }

    @Test public void flatRadiusAndTouchTargets() {
        assertEquals(12, ThemePalette.CORNER_RADIUS_DP);
        assertEquals(48, ThemePalette.MIN_TOUCH_DP);
        assertTrue(ThemePalette.isLight("light"));
        assertFalse(ThemePalette.isLight("dark"));
        assertFalse(ThemePalette.isLight(null));
    }
}
