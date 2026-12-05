/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.components.snowflake;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.SnowCustomEffect;

/**
 * Snow layer for the NixGram settings page. It sits behind the list, so the
 * section cards keep the rows clean and the flakes are only visible on the page
 * background. The custom snow engine is used directly and pinned to snowflakes,
 * so changing the snow type elsewhere does not turn this page into sakura or
 * matrix. The page is branded, so its snow does not depend on the holiday date
 * or the chat zone toggle; only power saving can stop it.
 */
public class SnowfallBackgroundView extends View {

    private final SnowCustomEffect effect;
    private boolean paused = true;
    private int appliedColor;
    private Utilities.Callback<Boolean> powerSaverCallback;

    public SnowfallBackgroundView(Context context) {
        super(context);
        effect = new SnowCustomEffect(1);
        effect.setZone(SnowCustomEffect.ZONE_CHAT);
        effect.setForcedMode(SnowCustomEffect.MODE_SNOWFLAKE);
        effect.setIgnoreZone(true);
        updateSnowColor();
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * The page is light in light themes and dark in dark ones, so plain white
     * flakes would disappear over the white section cards. Use the same icy
     * accent as the old header sparkles; custom snow colors still override it.
     */
    private void updateSnowColor() {
        final int page = Theme.getColor(Theme.key_windowBackgroundWhite);
        final int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        final int color = ColorUtils.calculateLuminance(page) > 0.5f
                ? ColorUtils.blendARGB(accent, Color.BLACK, 0.28f)
                : ColorUtils.blendARGB(Color.WHITE, accent, 0.22f);
        if (color != appliedColor) {
            appliedColor = color;
            effect.setThemeColor(color);
        }
    }

    public void setPaused(boolean paused) {
        if (this.paused == paused) {
            return;
        }
        this.paused = paused;
        if (!paused) {
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (paused || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        updateSnowColor();
        effect.onDraw(this, canvas);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LiteMode.addOnPowerSaverAppliedListener(powerSaverCallback = enabled -> {
            if (!paused) {
                invalidate();
            }
        });
    }

    @Override
    protected void onDetachedFromWindow() {
        if (powerSaverCallback != null) {
            LiteMode.removeOnPowerSaverAppliedListener(powerSaverCallback);
            powerSaverCallback = null;
        }
        super.onDetachedFromWindow();
    }
}
