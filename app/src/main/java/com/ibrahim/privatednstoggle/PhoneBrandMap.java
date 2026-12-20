package com.ibrahim.privatednstoggle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Pure-Java reader for phone_settings_map.json (unit-testable with org.json).
 *  Maps device manufacturer/brand to exact Private DNS menu path, intent list,
 *  option mode, ADB notes, battery-saver steps, and multi-language search keywords. */
public final class PhoneBrandMap {

    public static final String ASSET_NAME = "phone_settings_map.json";

    public static final class BrandProfile {
        public final String id;
        public final String displayName;
        public final List<String> manufacturers;
        public final String skin;
        public final String androidVersions;
        public final List<String> path;
        public final List<List<String>> altPaths;
        public final List<String> intents;
        public final String optionMode;
        public final List<String> navLabels;
        public final String adbNote;
        public final String batteryGuide;
        public final String notes;

        public BrandProfile(String id, String displayName,
                            List<String> manufacturers, String skin,
                            String androidVersions, List<String> path,
                            List<List<String>> altPaths, List<String> intents,
                            String optionMode, List<String> navLabels,
                            String adbNote, String batteryGuide, String notes) {
            this.id = id;
            this.displayName = displayName;
            this.manufacturers = manufacturers;
            this.skin = skin;
            this.androidVersions = androidVersions;
            this.path = path;
            this.altPaths = altPaths;
            this.intents = intents;
            this.optionMode = optionMode;
            this.navLabels = navLabels;
            this.adbNote = adbNote;
            this.batteryGuide = batteryGuide;
            this.notes = notes;
        }

        public String pathText() {
            return join(path, " \u2192 ");
        }

        public String pathWithoutSettingsPrefix() {
            if (path.size() > 1 && "Settings".equalsIgnoreCase(path.get(0))) {
                return join(path.subList(1, path.size()), " \u2192 ");
            }
            return pathText();
        }
    }

    public final List<BrandProfile> brands;
    public final List<String> searchKeywords;
    public final List<String> defaultIntents;

    private PhoneBrandMap(List<BrandProfile> brands,
                          List<String> searchKeywords,
                          List<String> defaultIntents) {
        this.brands = brands;
        this.searchKeywords = searchKeywords;
        this.defaultIntents = defaultIntents;
    }

    public static PhoneBrandMap parse(String json) {
        if (json == null || json.trim().isEmpty()) return fallback();
        try {
            JSONObject root = new JSONObject(json);
            List<String> defaultIntents = stringList(root.optJSONArray("defaultIntents"));
            if (defaultIntents.isEmpty()) defaultIntents = builtInIntents();

            List<String> keywords = stringList(root.optJSONArray("searchKeywords"));
            if (keywords.isEmpty()) keywords = Collections.singletonList("Private DNS");

            List<BrandProfile> profiles = new ArrayList<>();
            JSONArray arr = root.optJSONArray("brands");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    List<String> path = stringList(o.optJSONArray("path"));
                    List<List<String>> altPaths = new ArrayList<>();
                    JSONArray alts = o.optJSONArray("altPaths");
                    if (alts != null) {
                        for (int j = 0; j < alts.length(); j++) {
                            List<String> ap = stringList(alts.optJSONArray(j));
                            if (!ap.isEmpty()) altPaths.add(ap);
                        }
                    }
                    List<String> nav = extractNavLabels(path, altPaths);
                    List<String> intents = stringList(o.optJSONArray("intents"));
                    if (intents.isEmpty()) intents = new ArrayList<>(defaultIntents);
                    profiles.add(new BrandProfile(
                            o.optString("id", "other"),
                            o.optString("displayName", "Android Phone"),
                            lowerList(stringList(o.optJSONArray("manufacturers"))),
                            o.optString("skin", "Android"),
                            o.optString("androidVersions", "9-16"),
                            path,
                            altPaths,
                            intents,
                            o.optString("optionMode", "auto"),
                            nav,
                            o.optString("adbNote", "Standard USB or Wireless debugging works directly."),
                            o.optString("batteryGuide", "Settings > Apps > Private DNS Toggle > Battery > Unrestricted."),
                            o.optString("notes", "")
                    ));
                }
            }
            if (profiles.isEmpty()) return fallback();
            return new PhoneBrandMap(profiles, keywords, defaultIntents);
        } catch (Exception e) {
            return fallback();
        }
    }

    public BrandProfile match(String manufacturer, String brand) {
        String m = manufacturer == null ? "" : manufacturer.trim().toLowerCase(Locale.ROOT);
        String b = brand == null ? "" : brand.trim().toLowerCase(Locale.ROOT);
        for (BrandProfile p : brands) {
            for (String key : p.manufacturers) {
                if (!key.isEmpty() && (m.contains(key) || b.contains(key))) {
                    return p;
                }
            }
        }
        for (BrandProfile p : brands) {
            if ("other".equals(p.id)) return p;
        }
        return brands.get(0);
    }

    public String preferredSearchKeyword(String languageTag) {
        String lang = languageTag == null ? "en" : languageTag.toLowerCase(Locale.ROOT);
        if (lang.startsWith("ur")) return findKeyword("نجی DNS", "Private DNS");
        if (lang.startsWith("ar")) return findKeyword("DNS الخاص", "Private DNS");
        if (lang.startsWith("hi")) return findKeyword("निजी DNS", "Private DNS");
        if (lang.startsWith("zh")) return findKeyword("私人 DNS", "Private DNS");
        if (lang.startsWith("bn")) return findKeyword("প্রাইভেট DNS", "Private DNS");
        if (lang.startsWith("fa")) return findKeyword("DNS خصوصی", "Private DNS");
        if (lang.startsWith("id") || lang.startsWith("in")) return findKeyword("DNS Pribadi", "Private DNS");
        if (lang.startsWith("tr")) return findKeyword("Özel DNS", "Private DNS");
        if (lang.startsWith("ru")) return findKeyword("Частный DNS", "Private DNS");
        if (lang.startsWith("es") || lang.startsWith("pt")) return findKeyword("DNS privado", "Private DNS");
        if (lang.startsWith("fr")) return findKeyword("DNS privé", "Private DNS");
        if (lang.startsWith("de")) return findKeyword("Privates DNS", "Private DNS");
        if (lang.startsWith("ja")) return findKeyword("プライベート DNS", "Private DNS");
        if (lang.startsWith("ko")) return findKeyword("프라이빗 DNS", "Private DNS");
        return "Private DNS";
    }

    private String findKeyword(String preferred, String fallback) {
        for (String k : searchKeywords) {
            if (preferred.equals(k)) return k;
        }
        return fallback;
    }

    public static PhoneBrandMap fallback() {
        List<String> intents = builtInIntents();
        List<String> path = new ArrayList<>();
        path.add("Settings");
        path.add("Network & internet");
        path.add("Private DNS");
        List<String> nav = extractNavLabels(path, Collections.<List<String>>emptyList());
        BrandProfile other = new BrandProfile(
                "other", "Android Phone", Collections.<String>emptyList(),
                "Android", "9-16", path,
                Collections.<List<String>>emptyList(), intents, "auto", nav,
                "Standard USB or Wireless debugging works directly.",
                "Settings > Apps > Private DNS Toggle > Battery > Unrestricted.",
                "Use Settings search for Private DNS if the menu path differs.");
        return new PhoneBrandMap(
                Collections.singletonList(other),
                Collections.singletonList("Private DNS"),
                intents);
    }

    private static List<String> builtInIntents() {
        List<String> l = new ArrayList<>();
        l.add("android.settings.PRIVATE_DNS_SETTINGS");
        l.add("android.settings.WIRELESS_SETTINGS");
        l.add("android.settings.SETTINGS");
        return l;
    }

    /** Extract intermediate submenu names (skipping "Settings" and "Private DNS"). */
    private static List<String> extractNavLabels(List<String> path,
                                                 List<List<String>> altPaths) {
        List<String> out = new ArrayList<>();
        addNavSteps(path, out);
        for (List<String> ap : altPaths) addNavSteps(ap, out);
        return out;
    }

    private static void addNavSteps(List<String> path, List<String> out) {
        for (String s : path) {
            if (s == null) continue;
            String t = s.trim();
            if (t.isEmpty() || "Settings".equalsIgnoreCase(t)
                    || "Private DNS".equalsIgnoreCase(t)
                    || "Configure Private DNS".equalsIgnoreCase(t)) continue;
            if (!out.contains(t)) out.add(t);
        }
    }

    private static List<String> stringList(JSONArray arr) {
        List<String> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, null);
            if (s != null && !s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    private static List<String> lowerList(List<String> in) {
        List<String> out = new ArrayList<>(in.size());
        for (String s : in) out.add(s.toLowerCase(Locale.ROOT));
        return out;
    }

    private static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(items.get(i));
        }
        return sb.toString();
    }
}
