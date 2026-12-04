/*

 This is the source code of NixGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.components.snowflake;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.Premium.GLIcon.GLIconRenderer;
import org.telegram.ui.Components.Premium.GLIcon.GLIconTextureView;
import org.telegram.ui.Components.Premium.GLIcon.Icon3D;

/**
 * Interactive 3D snowflake used in the NixGram settings header.
 * Touch handling mirrors the Premium 3D badge: a tap tilts the model towards
 * the finger and springs back, a horizontal drag spins it, a long press holds
 * it tilted. Vertical drags are left to the settings list so scrolling still
 * works.
 */
public class SnowflakeIconView extends FrameLayout {

    public final GLIconTextureView iconView;
    public final SnowflakeParticlesView particlesView;

    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private float gestureAmount;
    private boolean rotating;
    private boolean longPressed;
    private boolean pressed;

    private AnimatorSet touchAnimator;

    private final Runnable longPressRunnable = () -> {
        if (!pressed || rotating) {
            return;
        }
        longPressed = true;
        playHold(downX, downY);
    };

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
        addView(particlesView, LayoutHelper.createFrame(240, 140, Gravity.CENTER));
        addView(iconView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = event.getX();
                downY = lastY = event.getY();
                gestureAmount = 0f;
                rotating = false;
                longPressed = false;
                pressed = true;
                cancelTouchAnimation();
                iconView.cancelIdleAnimation();
                iconView.cancelAnimatons();
                postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE: {
                final float x = event.getX();
                final float y = event.getY();
                final float dx = x - lastX;
                final float dy = y - lastY;
                gestureAmount += Math.abs(dx) + Math.abs(dy);
                if (!rotating && gestureAmount > AndroidUtilities.touchSlop) {
                    removeCallbacks(longPressRunnable);
                    if (Math.abs(x - downX) > Math.abs(y - downY) * 1.15f) {
                        // Horizontal gesture: spin the snowflake and keep the list still.
                        rotating = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    // Otherwise leave the event alone and let the settings list scroll.
                }
                if (rotating) {
                    final GLIconRenderer renderer = iconView.mRenderer;
                    renderer.angleX += dx * 0.5f;
                    renderer.angleY -= dy * 0.08f;
                }
                lastX = x;
                lastY = y;
                return true;
            }
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                pressed = false;
                if (rotating) {
                    cancelTouchAnimation();
                    iconView.startBackAnimation();
                    particlesView.fling(gestureAmount);
                } else if (longPressed) {
                    cancelTouchAnimation();
                    iconView.startBackAnimation();
                    particlesView.fling(80f + gestureAmount);
                } else if (gestureAmount < AndroidUtilities.touchSlop) {
                    // A tap pokes the snowflake exactly like the Premium badge:
                    // tilt towards the touch point, then spring back.
                    playTap(event.getX(), event.getY());
                    particlesView.fling(70f);
                } else {
                    iconView.scheduleIdleAnimation(2000);
                }
                rotating = false;
                longPressed = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                pressed = false;
                if (rotating || longPressed) {
                    cancelTouchAnimation();
                    iconView.startBackAnimation();
                    particlesView.fling(gestureAmount);
                } else {
                    iconView.scheduleIdleAnimation(2000);
                }
                rotating = false;
                longPressed = false;
                return true;
        }
        return true;
    }

    /** Premium-style tap: strong tilt towards the finger, then an overshoot return. */
    private void playTap(float x, float y) {
        cancelTouchAnimation();
        final GLIconRenderer renderer = iconView.mRenderer;
        final float toAngleX = (40 + Utilities.random.nextInt(30)) * normalizedX(x);
        final float toAngleY = (40 + Utilities.random.nextInt(30)) * normalizedY(y);

        final AnimatorSet set = new AnimatorSet();
        final int inTime = 220;

        ValueAnimator v1 = ValueAnimator.ofFloat(renderer.angleX, toAngleX);
        v1.addUpdateListener(a -> renderer.angleX = (float) a.getAnimatedValue());
        v1.setDuration(inTime);
        v1.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);

        ValueAnimator v2 = ValueAnimator.ofFloat(toAngleX, 0);
        v2.addUpdateListener(a -> renderer.angleX = (float) a.getAnimatedValue());
        v2.setStartDelay(inTime);
        v2.setDuration(600);
        v2.setInterpolator(AndroidUtilities.overshootInterpolator);

        ValueAnimator v3 = ValueAnimator.ofFloat(renderer.angleY, toAngleY);
        v3.addUpdateListener(a -> renderer.angleY = (float) a.getAnimatedValue());
        v3.setDuration(inTime);
        v3.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);

        ValueAnimator v4 = ValueAnimator.ofFloat(toAngleY, 0);
        v4.addUpdateListener(a -> renderer.angleY = (float) a.getAnimatedValue());
        v4.setStartDelay(inTime);
        v4.setDuration(600);
        v4.setInterpolator(AndroidUtilities.overshootInterpolator);

        set.playTogether(v1, v2, v3, v4);
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (touchAnimator != animation) {
                    return;
                }
                renderer.angleX = 0;
                renderer.angleY = 0;
                touchAnimator = null;
                iconView.scheduleIdleAnimation(2000);
            }
        });
        touchAnimator = set;
        set.start();
    }

    /** A held finger keeps the snowflake tilted towards it until release. */
    private void playHold(float x, float y) {
        cancelTouchAnimation();
        final GLIconRenderer renderer = iconView.mRenderer;
        float toAngleX = 55f * normalizedX(x);
        float toAngleY = 45f * normalizedY(y);
        if (Math.abs(toAngleX) < 12f && Math.abs(toAngleY) < 12f) {
            toAngleX = 45f * (Utilities.random.nextBoolean() ? 1f : -1f);
            toAngleY = 35f * (Utilities.random.nextBoolean() ? 1f : -1f);
        }

        final AnimatorSet set = new AnimatorSet();
        ValueAnimator v1 = ValueAnimator.ofFloat(renderer.angleX, toAngleX);
        v1.addUpdateListener(a -> renderer.angleX = (float) a.getAnimatedValue());
        ValueAnimator v2 = ValueAnimator.ofFloat(renderer.angleY, toAngleY);
        v2.addUpdateListener(a -> renderer.angleY = (float) a.getAnimatedValue());
        v1.setDuration(280);
        v2.setDuration(280);
        v1.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        v2.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        set.playTogether(v1, v2);
        touchAnimator = set;
        set.start();
    }

    /**
     * The touchable tile is smaller than this view (the GL surface overhangs it),
     * so normalize the finger position by the tile radius, not by the view.
     */
    private float normalizedX(float x) {
        return clamp((getWidth() / 2f - x) / tileRadius(), -1f, 1f);
    }

    private float normalizedY(float y) {
        return clamp((getHeight() / 2f - y) / tileRadius(), -1f, 1f);
    }

    private float tileRadius() {
        final View parent = getParent() instanceof View ? (View) getParent() : null;
        final float radius = parent != null && parent.getWidth() > 0 ? parent.getWidth() / 2f : getWidth() / 2f;
        return Math.max(1f, radius);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private void cancelTouchAnimation() {
        if (touchAnimator != null) {
            touchAnimator.removeAllListeners();
            touchAnimator.cancel();
            touchAnimator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(longPressRunnable);
        cancelTouchAnimation();
        super.onDetachedFromWindow();
    }
}
