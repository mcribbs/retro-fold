package dev.retrofold.launcher;

/** Uses the full active display, not the app window (which can be split-screen). */
public final class ModePolicy {
    private ModePolicy() {}
    public static boolean isExpanded(String override, int displayShortSideDp, int thresholdDp) {
        if ("outer".equals(override)) return false;
        if ("inner".equals(override)) return true;
        return displayShortSideDp >= thresholdDp;
    }
    public static boolean needsPause(boolean expanded, boolean enabled, boolean favorite) {
        return !expanded && enabled && !favorite;
    }
}
