package app.noam.extension.chesscom.burnin;

import android.content.SharedPreferences;
import android.graphics.Color;

import app.noam.extension.chesscom.Features;

/** The values of the Burn-in protection page, and the board colour of any moment. */
public final class BurnInSettings {
    public static final String FADE = "burn_in_fade";
    public static final String BOARD = "burn_in_board";
    public static final String SOFT_ARROWS = "burn_in_soft_arrows";
    public static final String SHADES = "burn_in_shades";
    public static final String CLOCK_BOXES = "burn_in_clock_boxes";
    public static final String HIDE_CAPTURED = "burn_in_hide_captured";

    public static final String FADE_SECONDS = "burn_in_fade_seconds";
    public static final String REVEAL_SECONDS = "burn_in_reveal_seconds";
    public static final String CYCLE_SECONDS = "burn_in_cycle_seconds";
    public static final String STRENGTH = "burn_in_strength";
    public static final String BRIGHTNESS = "burn_in_brightness";
    public static final String SHADE_RANGE = "burn_in_shade_range";

    /** Your own colours: dark squares first, then light squares, three of each. */
    private static final int[] DARK_DEFAULTS = {0xFF779952, 0xFF4E7D4A, 0xFF5F8F6B};
    private static final int[] LIGHT_DEFAULTS = {0xFFC9CBB0, 0xFFB8C4A8, 0xFFC4C0A4};
    public static final int COLORS = 3;
    private static final String BASE_DARK = "burn_in_base_dark";
    private static final String BASE_LIGHT = "burn_in_base_light";

    private BurnInSettings() {}

    public static boolean enabled() {
        return Features.burnInPatched() && Features.isEnabled(Features.BURN_IN);
    }

    /** One of the page's switches; all on by default except shades and hiding captured pieces. */
    public static boolean on(String key) {
        SharedPreferences preferences = Features.preferences();
        boolean fallback = !SHADES.equals(key) && !HIDE_CAPTURED.equals(key);
        return preferences == null ? fallback : preferences.getBoolean(key, fallback);
    }

    public static int number(String key) {
        int fallback = FADE_SECONDS.equals(key) ? 10 : REVEAL_SECONDS.equals(key) ? 5
            : CYCLE_SECONDS.equals(key) ? 20 : STRENGTH.equals(key) ? 70 : BRIGHTNESS.equals(key) ? 85 : 12;
        SharedPreferences preferences = Features.preferences();
        return preferences == null ? fallback : preferences.getInt(key, fallback);
    }

    public static void setNumber(String key, int value) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt(key, value).apply();
    }

    public static int color(boolean dark, int index) {
        int fallback = (dark ? DARK_DEFAULTS : LIGHT_DEFAULTS)[index];
        SharedPreferences preferences = Features.preferences();
        return preferences == null ? fallback : preferences.getInt(colorKey(dark, index), fallback);
    }

    public static void setColor(boolean dark, int index, int color) {
        setNumber(colorKey(dark, index), color | 0xFF000000);
    }

    private static String colorKey(boolean dark, int index) {
        return (dark ? "burn_in_dark_" : "burn_in_light_") + index;
    }

    public static int base(boolean dark) {
        int fallback = dark ? DARK_DEFAULTS[0] : LIGHT_DEFAULTS[0];
        SharedPreferences preferences = Features.preferences();
        return preferences == null ? fallback : preferences.getInt(dark ? BASE_DARK : BASE_LIGHT, fallback);
    }

    public static void setBase(boolean dark, int color) {
        setNumber(dark ? BASE_DARK : BASE_LIGHT, color | 0xFF000000);
    }

    /**
     * The opaque colour of the dark or light squares at a time: it glides from one colour to the
     * next, one step per cycle, either through your colours or through shades of a base colour.
     */
    public static int squareColor(boolean dark, long millis) {
        long step = Math.max(1, number(CYCLE_SECONDS)) * 1000L;
        int index = (int) (millis / step % COLORS);
        float part = (millis % step) / (float) step;
        int from = stop(dark, index), to = stop(dark, (index + 1) % COLORS);
        float brightness = number(BRIGHTNESS) / 100f;
        return Color.rgb(
            mix(Color.red(from), Color.red(to), part, brightness),
            mix(Color.green(from), Color.green(to), part, brightness),
            mix(Color.blue(from), Color.blue(to), part, brightness));
    }

    private static int stop(boolean dark, int index) {
        if (!on(SHADES)) return color(dark, index);
        float[] hsv = new float[3];
        Color.colorToHSV(base(dark), hsv);
        float range = number(SHADE_RANGE);
        // Three neighbours of the base colour: a little to each side in hue and brightness.
        float offset = index == 0 ? 0 : index == 1 ? 1 : -1;
        hsv[0] = (hsv[0] + offset * range + 360) % 360;
        hsv[2] = Math.max(0, Math.min(1, hsv[2] - offset * range / 200f));
        return Color.HSVToColor(hsv);
    }

    private static int mix(int from, int to, float part, float brightness) {
        return Math.round((from + (to - from) * part) * brightness);
    }
}
