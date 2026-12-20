package com.ibrahim.privatednstoggle;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.ByteArrayInputStream;

public class UpdateLogicTest {
    private static final String VALID_SHA =
            "96956157d77981b871a6cd423b9089f1764ca735b0da31c6a0829237c6a284c3";

    @Test public void parsesValidLatestJsonAndIgnoresTrickyChangelogText() {
        String json = "{"
                + "\"versionCode\": 51,"
                + "\"versionName\": \"6.0.1\","
                + "\"apkUrl\": \"https://github.com/min955379-glitch/Private-DNS-Toggle/releases/download/v6.0.1/PrivateDnsToggle.apk\","
                + "\"sha256\": \"" + VALID_SHA + "\","
                + "\"sizeBytes\": 123456,"
                + "\"changelog\": \"Fixed bug where \\\"versionCode\\\": 999 broke old parser\""
                + "}";
        UpdateLogic.VersionInfo v = UpdateLogic.parseVersionJson(json);
        assertNotNull(v);
        assertEquals(51, v.versionCode);
        assertEquals("6.0.1", v.versionName);
        assertEquals(123456L, v.sizeBytes);
        assertTrue(UpdateLogic.isNewer(v.versionCode, 50));
        assertFalse(UpdateLogic.isNewer(50, 50));
    }

    @Test public void rejectsHttpB64BadShaAndOversizedApk() {
        String http = "{\"versionCode\":51,\"versionName\":\"6.0.1\","
                + "\"apkUrl\":\"http://github.com/a/b.apk\",\"sha256\":\"" + VALID_SHA + "\"}";
        assertNull(UpdateLogic.parseVersionJson(http));

        String b64 = "{\"versionCode\":51,\"versionName\":\"6.0.1\","
                + "\"apkUrl\":\"https://github.com/a/b.apk.b64\",\"sha256\":\"" + VALID_SHA + "\"}";
        assertNull(UpdateLogic.parseVersionJson(b64));

        String badSha = "{\"versionCode\":51,\"versionName\":\"6.0.1\","
                + "\"apkUrl\":\"https://github.com/a/b.apk\",\"sha256\":\"1234\"}";
        assertNull(UpdateLogic.parseVersionJson(badSha));

        String huge = "{\"versionCode\":51,\"versionName\":\"6.0.1\","
                + "\"apkUrl\":\"https://github.com/a/b.apk\",\"sha256\":\"" + VALID_SHA
                + "\",\"sizeBytes\":99999999}";
        assertNull(UpdateLogic.parseVersionJson(huge));
    }

    @Test public void streamingSha256MatchesByteArraySha256() throws Exception {
        byte[] data = "hello private dns toggle v6.0".getBytes("UTF-8");
        String hex = UpdateLogic.sha256Hex(data);
        String streamHex = UpdateLogic.sha256Hex(new ByteArrayInputStream(data));
        assertEquals(hex, streamHex);
        assertTrue(UpdateLogic.verifySha256(data, hex));
        assertFalse(UpdateLogic.verifySha256(data, VALID_SHA));
    }

    @Test public void autoInstallAndCooldownDecisions() {
        assertTrue(UpdateLogic.shouldAutoInstall(true, true, true));
        assertFalse(UpdateLogic.shouldAutoInstall(false, true, true));
        assertFalse(UpdateLogic.shouldAutoInstall(true, false, true));
        assertFalse(UpdateLogic.shouldAutoInstall(true, true, false));

        long hour = 60L * 60L * 1000L;
        assertTrue(UpdateLogic.isAutoCheckDue(0L, 10_000L, hour));
        assertTrue(UpdateLogic.isAutoCheckDue(50_000L, 10_000L, hour));
        assertFalse(UpdateLogic.isAutoCheckDue(10_000L, 10_000L + hour - 1, hour));
        assertTrue(UpdateLogic.isAutoCheckDue(10_000L, 10_000L + hour, hour));
    }
}
