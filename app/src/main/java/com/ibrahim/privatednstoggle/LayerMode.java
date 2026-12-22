package com.ibrahim.privatednstoggle;

/** User's preferred automation layer; unknown values preserve the original default. */
public enum LayerMode {
    DIRECT, ACCESSIBILITY;

    public static LayerMode fromIndex(int index) {
        return index == 1 ? ACCESSIBILITY : DIRECT;
    }

    public int index() {
        return this == ACCESSIBILITY ? 1 : 0;
    }

    /** Accessibility selection bypasses direct writes even when permission is granted. */
    public boolean tryDirect() {
        return this == DIRECT;
    }

    /** Never run a second toggle while Settings automation may still write the first. */
    public static boolean isBusy(boolean hasPending, long activeAt, long now, long timeout) {
        return hasPending && activeAt > 0 && now - activeAt < timeout;
    }
}
