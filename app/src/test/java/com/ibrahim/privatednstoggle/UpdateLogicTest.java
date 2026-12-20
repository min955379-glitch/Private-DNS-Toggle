package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;

public class UpdateLogicTest {
    private static final String SHA =
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    @Test public void versionComparison() {
        assertTrue(UpdateLogic.isNewer(40, 31));
        assertFalse(UpdateLogic.isNewer(40, 40));
        assertFalse(UpdateLogic.isNewer(31, 40));
    }

    @Test public void httpsOnly() {
        assertTrue(UpdateLogic.isHttpsUrl("https://example.com/a.b64"));
        assertFalse(UpdateLogic.isHttpsUrl("http://example.com/a.b64"));
        assertFalse(UpdateLogic.isHttpsUrl("example.com/a.b64"));
        assertFalse(UpdateLogic.isHttpsUrl(null));
    }

    @Test public void sha256OfEmpty() {
        assertEquals(SHA, UpdateLogic.sha256Hex(new byte[0]));
        assertTrue(UpdateLogic.verifySha256(new byte[0], SHA.toUpperCase()));
        assertFalse(UpdateLogic.verifySha256(new byte[]{1}, SHA));
        assertFalse(UpdateLogic.verifySha256(new byte[0], "not-a-hash"));
    }

    @Test public void parseValidVersionJson() {
        String json = "{\"versionCode\":40,\"versionName\":\"5.0\","
                + "\"apkUrl\":\"https://raw.githubusercontent.com/x/y/main/"
                + "PrivateDnsToggle.apk.b64\",\"sha256\":\"" + SHA + "\","
                + "\"changelog\":\"Line one\\nLine two\"}";
        UpdateLogic.VersionInfo info = UpdateLogic.parseVersionJson(json);
        assertNotNull(info);
        assertEquals(40, info.versionCode);
        assertEquals("5.0", info.versionName);
        assertEquals(SHA, info.sha256);
        assertEquals("Line one\nLine two", info.changelog);
    }

    @Test public void parseRejectsUnsafeOrIncomplete() {
        // Missing sha256.
        assertNull(UpdateLogic.parseVersionJson(
                "{\"versionCode\":40,\"versionName\":\"5.0\","
                + "\"apkUrl\":\"https://example.com/a.b64\"}"));
        // Plain HTTP apk URL.
        assertNull(UpdateLogic.parseVersionJson(
                "{\"versionCode\":40,\"versionName\":\"5.0\","
                + "\"apkUrl\":\"http://example.com/a.b64\","
                + "\"sha256\":\"" + SHA + "\"}"));
        // Non-.b64 apk URL.
        assertNull(UpdateLogic.parseVersionJson(
                "{\"versionCode\":40,\"versionName\":\"5.0\","
                + "\"apkUrl\":\"https://example.com/a.apk\","
                + "\"sha256\":\"" + SHA + "\"}"));
        assertNull(UpdateLogic.parseVersionJson("not json"));
        assertNull(UpdateLogic.parseVersionJson(null));
    }
}
