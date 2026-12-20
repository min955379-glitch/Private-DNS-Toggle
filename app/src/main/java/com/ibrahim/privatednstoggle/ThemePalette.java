package com.ibrahim.privatednstoggle;

/** Pure-Java theme palette constants (unit-testable). The same values are
 *  declared in res/values/colors.xml, which the UI actually resolves;
 *  tests pin these hex values so the two cannot silently drift in spec. */
public final class ThemePalette {
    private ThemePalette() {}

    public static final int CORNER_RADIUS_DP = 12;
    public static final int MIN_TOUCH_DP = 48;

    /** Dark theme "Slate & Amber" (default). */
    public static final class Dark {
        public static final String BG = "#1B1F23";
        public static final String CARD = "#252A30";
        public static final String TEXT = "#E8E6E1";
        public static final String SECONDARY = "#9AA0A6";
        public static final String ON_BG = "#D9972B";
        public static final String ON_TEXT = "#1B1F23";
        public static final String OFF_BG = "#5B6470";
        public static final String OFF_TEXT = "#F2F0EB";
        public static final String BORDER = "#343A41";
    }

    /** Light theme "Paper & Ink". */
    public static final class Light {
        public static final String BG = "#F5F1EA";
        public static final String CARD = "#FFFFFF";
        public static final String TEXT = "#1F2328";
        public static final String SECONDARY = "#6B6F73";
        public static final String ON_BG = "#1F5F5B";
        public static final String ON_TEXT = "#FFFFFF";
        public static final String OFF_BG = "#8A8F94";
        public static final String OFF_TEXT = "#FFFFFF";
        public static final String BORDER = "#DDD6C8";
    }

    public static boolean isLight(String stored) {
        return "light".equals(stored);
    }
}
