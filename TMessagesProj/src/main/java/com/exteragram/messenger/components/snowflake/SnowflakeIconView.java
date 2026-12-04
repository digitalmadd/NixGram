/*

 This is the source code of SnowGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.components.snowflake;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.GLIcon.GLIconRenderer;
import org.telegram.ui.Components.Premium.GLIcon.GLIconTextureView;
import org.telegram.ui.Components.Premium.GLIcon.Icon3D;

/**
 * Small interactive 3D snowflake used in the SnowGram settings header.
 * Touch rotation is driven here (the GL view itself stays disabled) so that
 * vertical drags still scroll the settings list.
 */
public class SnowflakeIconView extends FrameLayout {

    public final GLIconTextureView iconView;
    public final SnowflakeParticlesView particlesView;

    private float lastX;
    private float lastY;
    private float gestureAmount;
    private boolean rotating;

    public SnowflakeIconView(Context context, Theme.ResourcesProvider resourcesProvider, int tileColor, int baseColor) {
        super(context);
        setClipChildren(false);

        iconView = new GLIconTextureView(context, GLIconRenderer.DIALOG_STYLE, Icon3D.TYPE_SNOWFLAKE) {
            @Override
            public boolean onTouchEvent(MotionEvent event) {
                // GLIconTextureView.onTouchEvent() ignores the disabled flag and
                // would disallow parent interception, breaking list scrolling.
                return false;
            }

            @Override
            protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                setPaused(false);
            }

            @Override
            protected void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                setPaused(true);
            }
        };
        // Disabled so GLIconTextureView does not steal touches from the list;
        // rotation is applied manually in onTouchEvent below.
        iconView.setEnabled(false);
        iconView.mRenderer.resourcesProvider = resourcesProvider;
        iconView.mRenderer.headerTilt = 8f;

        final int accentColor = Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider);
        final int highlightColor = ColorUtils.blendARGB(baseColor, Color.WHITE, 0.55f);
        iconView.mRenderer.setColors(
                highlightColor,
                ColorUtils.blendARGB(baseColor, accentColor, 0.30f)
        );

        Bitmap background = Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888);
        background.eraseColor(tileColor);
        iconView.setBackgroundBitmap(background);

        // Flakes have to read on the page background as well as on the tile:
        // darker on a light settings page, light ice on a dark one.
        final int pageBackground = Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
        final boolean lightPage = ColorUtils.calculateLuminance(pageBackground) > 0.5f;
        final int particleColor = lightPage
                ? ColorUtils.blendARGB(accentColor, Color.BLACK, 0.28f)
                : ColorUtils.blendARGB(Color.WHITE, accentColor, 0.22f);
        particlesView = new SnowflakeParticlesView(context, particleColor);
        addView(particlesView, LayoutHelper.createFrame(164, 100, Gravity.CENTER));
        addView(iconView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = event.getX();
                lastY = event.getY();
                gestureAmount = 0f;
                rotating = false;
                iconView.cancelIdleAnimation();
                iconView.cancelAnimatons();
                return true;
            case MotionEvent.ACTION_MOVE: {
                final float x = event.getX();
                final float y = event.getY();
                final float dx = x - lastX;
                final float dy = y - lastY;
                gestureAmount += Math.abs(dx) + Math.abs(dy);
                if (!rotating && gestureAmount > AndroidUtilities.touchSlop) {
                    // Rotate only for horizontal drags, let the parent list scroll vertically.
                    rotating = Math.abs(dx) > Math.abs(dy);
                }
                if (rotating) {
                    final GLIconRenderer renderer = iconView.mRenderer;
                    renderer.angleX = clamp(renderer.angleX + dx * 0.6f, -65f, 65f);
                    renderer.angleY = clamp(renderer.angleY + dy * 0.12f, -40f, 40f);
                }
                lastX = x;
                lastY = y;
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (rotating) {
                    iconView.startBackAnimation();
                    particlesView.fling(gestureAmount);
                } else if (gestureAmount < AndroidUtilities.touchSlop) {
                    // a simple tap pokes the snowflake, like the Premium badge
                    final float rad = getWidth() / 2f;
                    final GLIconRenderer renderer = iconView.mRenderer;
                    renderer.angleX = 34f * (rad - event.getX()) / rad;
                    renderer.angleY = 20f * (rad - event.getY()) / rad;
                    iconView.startBackAnimation();
                    particlesView.fling(60f);
                } else {
                    iconView.scheduleIdleAnimation(2000);
                }
                rotating = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (rotating) {
                    iconView.startBackAnimation();
                    particlesView.fling(gestureAmount);
                } else {
                    iconView.scheduleIdleAnimation(2000);
                }
                rotating = false;
                return true;
        }
        return true;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
