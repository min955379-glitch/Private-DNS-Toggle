package com.ibrahim.privatednstoggle;

/** Pure-Java theme palette constants (unit-testable). Kept in sync with
 *  res/values/colors.xml (verified by ThemePaletteTest). */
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
        public static final String OK = "#3FA66A";
        public static final String WARN = "#D9822B";
        public static final String ERR = "#D9534F";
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
        public static final String OK = "#1E7A46";
        public static final String WARN = "#B5630A";
        public static final String ERR = "#B3261E";
    }

    public static boolean isLight(String stored) {
        return "light".equals(stored);
    }
}
