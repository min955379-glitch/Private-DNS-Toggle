package com.ibrahim.privatednstoggle;

import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Pure-Java updater logic (unit-testable with org.json):
 *  GitHub Releases latest.json parsing, HTTPS enforcement, direct .apk URL
 *  checks, size limit, and streaming SHA-256 verification. */
public final class UpdateLogic {
    private UpdateLogic() {}

    public static final long MAX_APK_BYTES = 50L * 1024L * 1024L;
    public static final int MAX_REDIRECTS = 5;

    public static final class VersionInfo {
        public final int versionCode;
        public final String versionName;
        public final String apkUrl;
        public final String sha256;
        public final long sizeBytes;
        public final String changelog;

        public VersionInfo(int c, String n, String u, String s, long size, String log) {
            versionCode = c;
            versionName = n;
            apkUrl = u;
            sha256 = s;
            sizeBytes = size;
            changelog = log;
        }
    }

    public static boolean isNewer(int remoteCode, int currentCode) {
        return remoteCode > currentCode;
    }

    /** True when the updater should silently download & hand off to PackageInstaller
     *  without asking the user to tap "Update now". */
    public static boolean shouldAutoInstall(boolean autoUpdateEnabled,
                                            boolean canRequestInstalls,
                                            boolean certMatches) {
        return autoUpdateEnabled && canRequestInstalls && certMatches;
    }

    /** True when enough time has passed since the previous automatic check. */
    public static boolean isAutoCheckDue(long lastCheckMs, long nowMs, long cooldownMs) {
        if (lastCheckMs <= 0L || nowMs < lastCheckMs) return true;
        return (nowMs - lastCheckMs) >= cooldownMs;
    }

    public static boolean isHttpsUrl(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.ROOT);
        return u.startsWith("https://") && u.length() > 8
                && !u.contains(" ") && !u.contains("\n") && !u.contains("\r");
    }

    public static boolean isAllowedApkUrl(String url) {
        if (!isHttpsUrl(url)) return false;
        String u = url.trim().toLowerCase(Locale.ROOT);
        int q = u.indexOf('?');
        String path = q >= 0 ? u.substring(0, q) : u;
        return path.endsWith(".apk");
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(data));
        } catch (Exception e) {
            return "";
        }
    }

    public static String sha256Hex(InputStream in) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            return toHex(md.digest());
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("SHA-256 unavailable", e);
        }
    }

    private static String toHex(byte[] digest) {
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return sb.toString();
    }

    public static boolean isValidSha256(String s) {
        if (s == null) return false;
        String v = s.trim().toLowerCase(Locale.ROOT);
        if (v.length() != 64) return false;
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
        }
        return true;
    }

    public static boolean verifySha256Hex(String actualHex, String expectedHex) {
        if (!isValidSha256(actualHex) || !isValidSha256(expectedHex)) return false;
        String actual = actualHex.trim().toLowerCase(Locale.ROOT);
        String expected = expectedHex.trim().toLowerCase(Locale.ROOT);
        int diff = actual.length() ^ expected.length();
        for (int i = 0; i < actual.length(); i++) {
            diff |= actual.charAt(i) ^ expected.charAt(i);
        }
        return diff == 0;
    }

    public static boolean verifySha256(byte[] data, String expectedHex) {
        if (data == null || !isValidSha256(expectedHex)) return false;
        return verifySha256Hex(sha256Hex(data), expectedHex);
    }

    /** Parse GitHub Releases latest.json using org.json (safe against embedded keys
     *  inside changelog text). Required: versionCode (>0), versionName,
     *  apkUrl (HTTPS .apk), sha256 (64 hex chars). */
    public static VersionInfo parseVersionJson(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(json);
            if (!obj.has("versionCode") || obj.isNull("versionCode")) return null;
            int code = obj.getInt("versionCode");
            if (code <= 0) return null;
            String name = obj.optString("versionName", "").trim();
            if (name.isEmpty()) return null;
            String url = obj.optString("apkUrl", "").trim();
            if (!isAllowedApkUrl(url)) return null;
            String sha = obj.optString("sha256", "").trim().toLowerCase(Locale.ROOT);
            if (!isValidSha256(sha)) return null;
            long size = obj.optLong("sizeBytes", 0L);
            if (size < 0 || size > MAX_APK_BYTES) return null;
            String log = obj.optString("changelog", "");
            return new VersionInfo(code, name, url, sha, size, log);
        } catch (Exception e) {
            return null;
        }
    }

    public static byte[] utf8(String s) {
        return s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
    }
}
