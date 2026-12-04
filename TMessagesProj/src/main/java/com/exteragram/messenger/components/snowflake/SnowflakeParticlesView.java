/*

 This is the source code of SnowGram for Android.

 Licensed under the GNU GPL v. 3 or later.

*/

package com.exteragram.messenger.components.snowflake;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.Components.SnowParticleRenderer;

import java.util.ArrayList;

/**
 * Sparkles around the 3D snowflake, drawn with the same snowflake shape as
 * the force-snow feature ({@link SnowParticleRenderer}, mode 0).
 */
public class SnowflakeParticlesView extends View {

    private static final class Particle {
        float x;
        float y;
        float radius;
        float vx;
        float vy;
        float phase;
        float twinkleSpeed;
        float baseAlpha;
        float rotationSpeed;
        int hash;
    }

    private final ArrayList<Particle> particles = new ArrayList<>();
    private final int color;
    private final int maxCount;
    private final long startTime = SystemClock.uptimeMillis();

    private long lastFrameTime;
    private float burst;
    private float burstStrength;
    private ValueAnimator burstAnimator;
    private Utilities.Callback<Boolean> powerSaverCallback;

    public SnowflakeParticlesView(Context context, int color) {
        super(context);
        this.color = color;
        this.maxCount = switch (SharedConfig.getDevicePerformanceClass()) {
            case SharedConfig.PERFORMANCE_CLASS_HIGH -> 24;
            case SharedConfig.PERFORMANCE_CLASS_AVERAGE -> 16;
            default -> 10;
        };
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        particles.clear();
        if (w <= 0 || h <= 0) {
            return;
        }
        for (int i = 0; i < maxCount; i++) {
            particles.add(createParticle(w, h, true));
        }
    }

    private Particle createParticle(int w, int h, boolean anywhere) {
        final Particle p = new Particle();
        p.x = Utilities.random.nextFloat() * w;
        p.y = anywhere ? Utilities.random.nextFloat() * h : -AndroidUtilities.dp(6);
        p.radius = AndroidUtilities.dp(1.3f + Utilities.random.nextFloat() * 2.4f);
        p.vx = AndroidUtilities.dp(Utilities.random.nextFloat() * 4f - 2f);
        p.vy = AndroidUtilities.dp(3f + Utilities.random.nextFloat() * 5f);
        p.phase = Utilities.random.nextFloat() * 6.2832f;
        p.twinkleSpeed = 0.8f + Utilities.random.nextFloat() * 1.6f;
        p.baseAlpha = 0.35f + Utilities.random.nextFloat() * 0.55f;
        p.rotationSpeed = 0.4f + Utilities.random.nextFloat() * 0.9f;
        p.hash = Utilities.random.nextInt() & 0x7FFFFFFF;
        return p;
    }

    private void updatePowerSaver() {
        if (LiteMode.isEnabled(LiteMode.FLAG_PARTICLES)) {
            // resume the animation loop once power saving is turned off
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LiteMode.addOnPowerSaverAppliedListener(powerSaverCallback = b -> updatePowerSaver());
    }

    public void fling(float power) {
        burstStrength = Utilities.clamp(power / 120f, 1f, 0.35f);
        if (burstAnimator != null) {
            burstAnimator.cancel();
        }
        burst = 1f;
        burstAnimator = ValueAnimator.ofFloat(1f, 0f);
        burstAnimator.setDuration(1100);
        burstAnimator.setInterpolator(new DecelerateInterpolator(1.7f));
        burstAnimator.addUpdateListener(a -> {
            burst = (float) a.getAnimatedValue();
            invalidate();
        });
        burstAnimator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!LiteMode.isEnabled(LiteMode.FLAG_PARTICLES) || particles.isEmpty()) {
            return;
        }
        final long now = SystemClock.uptimeMillis();
        final float dt = lastFrameTime == 0 ? 16f : Math.min(50f, now - lastFrameTime);
        lastFrameTime = now;

        final int w = getWidth();
        final int h = getHeight();
        final float cx = w / 2f;
        final float cy = h / 2f;

        for (Particle p : particles) {
            p.x += p.vx * dt / 1000f;
            p.y += p.vy * dt / 1000f;
            if (p.y - p.radius > h) {
                final Particle fresh = createParticle(w, h, false);
                p.x = fresh.x;
                p.y = fresh.y;
                p.radius = fresh.radius;
                p.vx = fresh.vx;
                p.vy = fresh.vy;
                p.phase = fresh.phase;
                p.twinkleSpeed = fresh.twinkleSpeed;
                p.baseAlpha = fresh.baseAlpha;
                p.rotationSpeed = fresh.rotationSpeed;
                p.hash = fresh.hash;
            }
            if (p.x < -p.radius) {
                p.x = w + p.radius;
            } else if (p.x > w + p.radius) {
                p.x = -p.radius;
            }

            float alpha = p.baseAlpha * (0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin((now - startTime) * 0.001f * p.twinkleSpeed + p.phase)));
            float radius = p.radius;
            float drawX = p.x;
            float drawY = p.y;

            if (burst > 0.001f) {
                float dx = p.x - cx;
                float dy = p.y - cy;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (len < 1f) {
                    dx = 0f;
                    dy = -1f;
                    len = 1f;
                }
                final float offset = burst * burstStrength * AndroidUtilities.dp(18f);
                drawX += dx / len * offset;
                drawY += dy / len * offset;
                radius *= 1f + burst * 0.35f;
                alpha = Math.min(1f, alpha + burst * 0.25f);
            }

            // radius is in pixels; renderer treats size as radius / 6
            SnowParticleRenderer.drawParticle(canvas, drawX, drawY, alpha, 1f, now - startTime,
                    0, p.hash, 0f, p.rotationSpeed, 1f, color, radius / 6f);
        }

        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (powerSaverCallback != null) {
            LiteMode.removeOnPowerSaverAppliedListener(powerSaverCallback);
            powerSaverCallback = null;
        }
        if (burstAnimator != null) {
            burstAnimator.cancel();
            burstAnimator = null;
        }
    }
}
