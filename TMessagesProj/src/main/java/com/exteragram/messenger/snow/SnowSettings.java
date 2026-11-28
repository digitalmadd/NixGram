package com.exteragram.messenger.snow;

import android.graphics.Color;

import com.exteragram.messenger.ExteraConfig;

/**
 * SnowGram: single source of truth for the customizable forced snow.
 *
 * All values come from ExteraConfig (Kotlin prefs) and are already clamped there,
 * so this class only translates them into units the engine understands.
 */
public final class SnowSettings {

    public static final int MODE_SNOWFLAKE = 0;
    public static final int MODE_SAKURA = 1;
    public static final int MODE_LEAVES = 2;
    public static final int MODE_ORIGINAL = 3;

    public static final int COLOR_THEME = 0;
    public static final int COLOR_CUSTOM = 1;
    public static final int COLOR_CYCLING = 2;

    public static final int ZONE_HEADER = 0;
    public static final int ZONE_CHAT = 1;
    public static final int ZONE_CALL = 2;

    public static final int DEFAULT_COLOR = 0xFFFFFFFF;

    private SnowSettings() {
    }

    /** Master switch: the engine only takes over when forced snow is enabled. */
    public static boolean isActive() {
        return ExteraConfig.getForceSnow();
    }

    public static boolean isZoneEnabled(int zone) {
        switch (zone) {
            case ZONE_HEADER:
                return ExteraConfig.getSnowZoneHeader();
            case ZONE_CHAT:
                return ExteraConfig.getSnowZoneChat();
            case ZONE_CALL:
                return ExteraConfig.getSnowZoneCall();
            default:
                return true;
        }
    }

    public static int mode() {
        return ExteraConfig.getSnowMode();
    }

    /** True when the color picker is meaningful for the current particle type. */
    public static boolean supportsCustomColor() {
        final int mode = mode();
        return mode == MODE_SNOWFLAKE || mode == MODE_ORIGINAL;
    }

    public static int colorMode() {
        return ExteraConfig.getSnowColorMode();
    }

    public static int count() {
        return ExteraConfig.getSnowCount();
    }

    /** 0.7 .. 2.0 */
    public static float size() {
        return ExteraConfig.getSnowSize() / 100f;
    }

    /** 0.2 .. 3.0 */
    public static float fallSpeed() {
        return ExteraConfig.getSnowFallSpeed() / 100f;
    }

    /** 0.2 .. 3.0 */
    public static float rotationSpeed() {
        return ExteraConfig.getSnowRotationSpeed() / 100f;
    }

    /** 0.1 .. 1.0 */
    public static float alpha() {
        return ExteraConfig.getSnowAlpha() / 100f;
    }

    /** -1 .. 1 */
    public static float wind() {
        return ExteraConfig.getSnowWind() / 100f;
    }

    /** 0.2 .. 3.0 */
    public static float cycleSpeed() {
        return ExteraConfig.getSnowCycleSpeed() / 100f;
    }

    public static boolean depth() {
        return ExteraConfig.getSnowDepth();
    }

    public static int zoneColor(int zone) {
        final int color;
        switch (zone) {
            case ZONE_CHAT:
                color = ExteraConfig.getSnowColorChat();
                break;
            case ZONE_CALL:
                color = ExteraConfig.getSnowColorCall();
                break;
            case ZONE_HEADER:
            default:
                color = ExteraConfig.getSnowColorHeader();
                break;
        }
        return color == 0 ? DEFAULT_COLOR : color;
    }

    public static void setZoneColor(int zone, int color) {
        final int value = color == DEFAULT_COLOR ? 0 : color;
        switch (zone) {
            case ZONE_CHAT:
                ExteraConfig.setSnowColorChat(value);
                break;
            case ZONE_CALL:
                ExteraConfig.setSnowColorCall(value);
                break;
            case ZONE_HEADER:
            default:
                ExteraConfig.setSnowColorHeader(value);
                break;
        }
    }

    /**
     * Resolves the particle color for a zone.
     *
     * @param themeColor color that the stock client would use (action bar title / white)
     * @param timeMs     frame time, used by the cycling mode
     */
    public static int resolveColor(int zone, int themeColor, long timeMs) {
        if (!supportsCustomColor()) {
            return themeColor;
        }
        switch (colorMode()) {
            case COLOR_CUSTOM:
                return zoneColor(zone);
            case COLOR_CYCLING: {
                final float speed = cycleSpeed();
                final float zoneOffset = zone * 0.18f;
                float hue = (timeMs * 0.00006f * speed + zoneOffset) % 1f;
                if (hue < 0f) {
                    hue += 1f;
                }
                return Color.HSVToColor(new float[]{hue * 360f, 0.55f, 1f});
            }
            case COLOR_THEME:
            default:
                return themeColor;
        }
    }

    /** Restores every snow preference to its default value. */
    public static void resetToDefaults() {
        ExteraConfig.setSnowMode(MODE_SNOWFLAKE);
        ExteraConfig.setSnowCount(100);
        ExteraConfig.setSnowSize(100);
        ExteraConfig.setSnowFallSpeed(100);
        ExteraConfig.setSnowRotationSpeed(100);
        ExteraConfig.setSnowAlpha(100);
        ExteraConfig.setSnowWind(0);
        ExteraConfig.setSnowDepth(true);
        ExteraConfig.setSnowColorMode(COLOR_THEME);
        ExteraConfig.setSnowColorHeader(0);
        ExteraConfig.setSnowColorChat(0);
        ExteraConfig.setSnowColorCall(0);
        ExteraConfig.setSnowCycleSpeed(100);
        ExteraConfig.setSnowZoneHeader(true);
        ExteraConfig.setSnowZoneChat(true);
        ExteraConfig.setSnowZoneCall(true);
    }
}
