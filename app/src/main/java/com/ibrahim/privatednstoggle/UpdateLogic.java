package com.ibrahim.privatednstoggle;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Pure-Java updater logic (unit-testable): version comparison, HTTPS
 *  enforcement, SHA-256 verification and version.json field extraction. */
public final class UpdateLogic {
    private UpdateLogic() {}

    public static final class VersionInfo {
        public final int versionCode;
        public final String versionName;
        public final String apkUrl;
        public final String sha256;
        public final String changelog;
        public VersionInfo(int c, String n, String u, String s, String log) {
            versionCode = c; versionName = n; apkUrl = u; sha256 = s; changelog = log;
        }
    }

    public static boolean isNewer(int remoteCode, int currentCode) {
        return remoteCode > currentCode;
    }

    public static boolean isHttpsUrl(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(Locale.ROOT);
        return u.startsWith("https://") && u.length() > 8
                && !u.contains(" ") && !u.contains("\n");
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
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

    /** Constant-work comparison of the downloaded APK hash vs the manifest. */
    public static boolean verifySha256(byte[] data, String expectedHex) {
        if (data == null || !isValidSha256(expectedHex)) return false;
        String actual = sha256Hex(data);
        String expected = expectedHex.trim().toLowerCase(Locale.ROOT);
        int diff = actual.length() ^ expected.length();
        int n = Math.min(actual.length(), expected.length());
        for (int i = 0; i < n; i++) diff |= actual.charAt(i) ^ expected.charAt(i);
        return diff == 0;
    }

    /** Parse version.json without org.json so the logic is unit-testable.
     *  Returns null when required fields are missing/invalid. Required:
     *  versionCode (int), versionName, apkUrl (HTTPS .b64), sha256.
     *  changelog is optional (defaults to ""). */
    public static VersionInfo parseVersionJson(String json) {
        if (json == null) return null;
        Integer code = extractInt(json, "versionCode");
        String name = extractString(json, "versionName");
        String url = extractString(json, "apkUrl");
        String sha = extractString(json, "sha256");
        String log = extractString(json, "changelog");
        if (code == null || code <= 0) return null;
        if (name == null || name.trim().isEmpty()) return null;
        if (!isHttpsUrl(url)) return null;
        if (!url.trim().toLowerCase(Locale.ROOT).endsWith(".b64")) return null;
        if (!isValidSha256(sha)) return null;
        return new VersionInfo(code, name.trim(), url.trim(),
                sha.trim().toLowerCase(Locale.ROOT), log == null ? "" : log);
    }

    static Integer extractInt(String json, String key) {
        int i = findKey(json, key);
        if (i < 0) return null;
        int p = i;
        while (p < json.length() && (json.charAt(p) == ' ' || json.charAt(p) == ':'
                || json.charAt(p) == '\t' || json.charAt(p) == '\n')) p++;
        int start = p;
        if (p < json.length() && json.charAt(p) == '-') p++;
        while (p < json.length() && Character.isDigit(json.charAt(p))) p++;
        if (p == start) return null;
        try { return Integer.parseInt(json.substring(start, p)); }
        catch (NumberFormatException e) { return null; }
    }

    static String extractString(String json, String key) {
        int i = findKey(json, key);
        if (i < 0) return null;
        int p = i;
        while (p < json.length() && json.charAt(p) != '"') {
            if (json.charAt(p) == '}' ) return null;
            p++;
        }
        if (p >= json.length()) return null;
        p++; // opening quote
        StringBuilder sb = new StringBuilder();
        while (p < json.length()) {
            char c = json.charAt(p++);
            if (c == '"') return sb.toString();
            if (c == '\\' && p < json.length()) {
                char e = json.charAt(p++);
                switch (e) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'u':
                        if (p + 4 <= json.length()) {
                            try {
                                sb.append((char) Integer.parseInt(
                                        json.substring(p, p + 4), 16));
                            } catch (NumberFormatException ignored) {}
                            p += 4;
                        }
                        break;
                    default: sb.append(e); break;
                }
            } else {
                sb.append(c);
            }
        }
        return null;
    }

    private static int findKey(String json, String key) {
        String needle = "\"" + key + "\"";
        int i = json.indexOf(needle);
        if (i < 0) return -1;
        int colon = json.indexOf(':', i + needle.length());
        return colon < 0 ? -1 : colon + 1;
    }

    public static byte[] utf8(String s) {
        return s == null ? new byte[0] : s.getBytes(StandardCharsets.UTF_8);
    }
}
