package com.exteragram.messenger.snow;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;

import java.util.ArrayList;

/**
 * SnowGram particle engine.
 *
 * One instance owns one drawing surface (action bar, chat background or call screen)
 * and keeps its own particle pool, so zones never fight over shared state.
 */
public final class SnowEngine {

    private static final class Particle {
        float x;
        float y;
        float vx;
        float vy;
        float velocity;
        float alpha;
        float life;
        float current;
        float scale;
        float depth;
        float spin;
        float swayPhase;
        float swaySpeed;
        int shape;
        int colorIndex;
        int paintType;
    }

    private static final float ROTATION_DEG_PER_MS = 0.045f;
    private static final int MAX_PARTICLES = 400;

    /** Below this radius a flake is drawn as three strokes instead of a bitmap. */
    private static final float TINY_FLAKE_RADIUS = 4.6f;
    /** Above this radius the detailed flake bitmap is used. */
    private static final float DETAILED_FLAKE_RADIUS = 11.5f;

    private final int viewType;
    private final int zone;
    private final boolean preview;

    private final ArrayList<Particle> particles = new ArrayList<>();
    private final ArrayList<Particle> free = new ArrayList<>();

    private final Paint dotThick;
    private final Paint dotThin;

    private long lastTime;
    private float areaScale = 1f;

    public SnowEngine(int viewType, int zone) {
        this(viewType, zone, false);
    }

    public SnowEngine(int viewType, int zone, boolean preview) {
        this.viewType = viewType;
        this.zone = zone;
        this.preview = preview;

        dotThick = SnowShapes.newDotPaint();
        dotThick.setStrokeWidth(dp(2.5f));
        dotThin = SnowShapes.newDotPaint();
        dotThin.setStrokeWidth(dp(1f));
    }

    public int getZone() {
        return zone;
    }

    /** Drops all particles, e.g. after the settings changed drastically. */
    public void reset() {
        free.addAll(particles);
        particles.clear();
        lastTime = 0;
    }

    public void draw(Canvas canvas, int width, int height, int themeColor) {
        if (canvas == null || width <= 0 || height <= 0) {
            return;
        }
        final long now = SystemClock.elapsedRealtime();
        final float dt = lastTime == 0 ? 16f : Utilities.clamp((float) (now - lastTime), 40f, 1f);
        lastTime = now;

        final int mode = SnowSettings.mode();
        final int target = targetCount(width, height);
        spawn(target, width, height, mode);
        update(dt, mode);

        final int color = SnowSettings.resolveColor(zone, themeColor, now);
        drawParticles(canvas, mode, color);
    }

    public boolean isPreview() {
        return preview;
    }

    private int targetCount(int width, int height) {
        final float screenArea = Math.max(1f,
                AndroidUtilities.displaySize.x * (float) AndroidUtilities.displaySize.y);
        if (preview) {
            return Math.max(10, Math.min(120, Math.round(SnowSettings.count() * 0.8f)));
        }
        if (viewType == 1) {
            areaScale = Math.max(0.12f, Math.min(1f, width * (float) height / screenArea));
        } else {
            areaScale = 1f;
        }
        float count = SnowSettings.count() * areaScale;
        if (viewType == 0) {
            // The action bar is much smaller than the screen, but the stock client uses
            // the whole count there too, so keep it dense.
            count *= 0.9f;
        }
        return Math.max(1, Math.min(MAX_PARTICLES, Math.round(count)));
    }

    private void spawn(int target, int width, int height, int mode) {
        if (particles.size() >= target) {
            return;
        }
        final float perFrame = preview ? 2.5f : (viewType == 0 ? 2.5f : 10f) * areaScale;
        final int budget = Math.max(1, (int) perFrame);
        for (int i = 0; i < budget && particles.size() < target; i++) {
            if (!preview && Utilities.random.nextFloat() > 0.7f) {
                continue;
            }
            particles.add(obtain(width, height, mode));
        }
    }

    private Particle obtain(int width, int height, int mode) {
        final Particle particle;
        if (!free.isEmpty()) {
            particle = free.remove(free.size() - 1);
        } else {
            particle = new Particle();
        }

        particle.x = Utilities.random.nextFloat() * width;
        particle.y = Utilities.random.nextFloat() * height;

        final int angle = Utilities.random.nextInt(40) - 20 + 90;
        particle.vx = (float) Math.cos(Math.PI / 180.0 * angle);
        particle.vy = (float) Math.sin(Math.PI / 180.0 * angle);
        particle.velocity = 20f + Utilities.random.nextFloat() * 4f;

        particle.alpha = 0f;
        particle.current = 0f;
        particle.life = viewType == 0
                ? 2400f + Utilities.random.nextInt(800)
                : 3600f + Utilities.random.nextInt(3000);
        if (preview) {
            particle.current = Utilities.random.nextFloat() * particle.life;
        }

        // Same distribution as the stock client (0 .. 1.2): most flakes are tiny,
        // a few are big, which is what the old plugin looked like.
        particle.scale = Utilities.random.nextFloat() * 1.2f;
        particle.depth = SnowSettings.depth() ? 0.35f + Utilities.random.nextFloat() * 0.65f : 1f;
        particle.spin = 0.35f + Utilities.random.nextFloat() * 0.9f;
        particle.swayPhase = Utilities.random.nextFloat() * 6.28f;
        particle.swaySpeed = 0.0018f + Utilities.random.nextFloat() * 0.0016f;
        particle.paintType = Utilities.random.nextInt(2);

        switch (mode) {
            case SnowSettings.MODE_SAKURA:
                particle.shape = (Utilities.random.nextBoolean() ? SnowShapes.SHAPE_SAKURA_FAN
                        : SnowShapes.SHAPE_SAKURA_CURL);
                particle.colorIndex = Utilities.random.nextInt(SnowShapes.SAKURA_COLORS.length);
                break;
            case SnowSettings.MODE_LEAVES:
                particle.shape = Utilities.random.nextInt(3) == 0 ? SnowShapes.SHAPE_LEAF_BIRCH
                        : SnowShapes.SHAPE_LEAF_MAPLE;
                particle.colorIndex = Utilities.random.nextInt(SnowShapes.LEAF_COLORS.length);
                break;
            case SnowSettings.MODE_ORIGINAL:
                particle.shape = -1;
                break;
            case SnowSettings.MODE_SNOWFLAKE:
            default:
                particle.shape = Utilities.random.nextInt(3) == 0 ? SnowShapes.SHAPE_FLAKE_DETAILED
                        : SnowShapes.SHAPE_FLAKE_SIMPLE;
                break;
        }
        return particle;
    }

    private void update(float dt, int mode) {
        final float fallSpeed = SnowSettings.fallSpeed();
        final float wind = SnowSettings.wind();
        final int count = particles.size();
        for (int a = count - 1; a >= 0; a--) {
            final Particle particle = particles.get(a);
            if (particle.current >= particle.life) {
                if (free.size() < 60) {
                    free.add(particle);
                }
                particles.remove(a);
                continue;
            }
            particle.current += dt;

            final float fadeIn = 220f;
            final float fadeOut = viewType == 0 ? 900f : 2200f;
            if (particle.current < fadeIn) {
                particle.alpha = AndroidUtilities.accelerateInterpolator
                        .getInterpolation(particle.current / fadeIn);
            } else if (particle.life - particle.current < fadeOut) {
                particle.alpha = 1f - AndroidUtilities.decelerateInterpolator
                        .getInterpolation(1f - (particle.life - particle.current) / fadeOut);
            } else {
                particle.alpha = 1f;
            }

            final float depthFall = 0.6f + 0.5f * particle.depth;
            final float step = dt / 500f * fallSpeed * depthFall;
            particle.x += particle.vx * particle.velocity * step;
            particle.y += particle.vy * particle.velocity * step;
            if (wind != 0f) {
                particle.x += wind * 70f * dt / 500f;
            }
        }
    }

    private void drawParticles(Canvas canvas, int mode, int color) {
        final float size = SnowSettings.size();
        final float alphaMultiplier = SnowSettings.alpha();
        final float rotationSpeed = SnowSettings.rotationSpeed();
        final int count = particles.size();

        for (int a = 0; a < count; a++) {
            final Particle particle = particles.get(a);
            final float depthSize = 0.8f + 0.25f * particle.depth;
            final float depthAlpha = 0.45f + 0.55f * particle.depth;
            final float alpha = particle.alpha * alphaMultiplier * depthAlpha;
            if (alpha <= 0.004f) {
                continue;
            }

            float x = particle.x;
            final float y = particle.y;

            if (mode == SnowSettings.MODE_ORIGINAL) {
                drawDot(canvas, particle, x, y, alpha, color, size * depthSize);
                continue;
            }

            final float radius = baseRadius(mode) * size * depthSize * particle.scale;
            if (radius <= 0.4f) {
                continue;
            }
            final float angle = rotation(particle, rotationSpeed);

            if (mode == SnowSettings.MODE_SAKURA || mode == SnowSettings.MODE_LEAVES) {
                final float amplitude = mode == SnowSettings.MODE_SAKURA ? 0.62f : 0.48f;
                x += swayOffset(particle, radius, amplitude);
            } else if (radius < TINY_FLAKE_RADIUS) {
                // Very small flakes: three strokes instead of a bitmap, exactly like the old engine.
                drawTinyFlake(canvas, x, y, radius, angle, alpha, color);
                continue;
            }

            final int particleColor;
            if (mode == SnowSettings.MODE_SAKURA) {
                particleColor = SnowShapes.SAKURA_COLORS[particle.colorIndex];
            } else if (mode == SnowSettings.MODE_LEAVES) {
                particleColor = SnowShapes.LEAF_COLORS[particle.colorIndex];
            } else {
                particleColor = color;
            }
            final int shape = mode == SnowSettings.MODE_SNOWFLAKE
                    ? (radius < DETAILED_FLAKE_RADIUS ? SnowShapes.SHAPE_FLAKE_SIMPLE
                    : SnowShapes.SHAPE_FLAKE_DETAILED)
                    : particle.shape;
            SnowShapes.draw(canvas, shape, x, y, radius, angle, alpha, particleColor);
        }
    }

    private float swayOffset(Particle particle, float radius, float amplitude) {
        final float t = particle.swayPhase + particle.current * particle.swaySpeed;
        final float wave = (float) (Math.sin(t) * 0.88
                + Math.sin(t * 1.45f + particle.swayPhase * 0.5f) * 0.12);
        return wave * radius * amplitude;
    }

    private void drawTinyFlake(Canvas canvas, float x, float y, float radius,
                               float angle, float alpha, int color) {
        final int alphaByte = (int) (Utilities.clamp01(alpha) * 255f);
        dotThin.setColor((alphaByte << 24) | (color & 0xFFFFFF));
        dotThin.setStrokeWidth(1.45f);
        final int save = canvas.save();
        canvas.translate(x, y);
        canvas.rotate(angle);
        for (int i = 0; i < 3; i++) {
            canvas.drawLine(-radius, 0f, radius, 0f, dotThin);
            canvas.rotate(60f);
        }
        canvas.restoreToCount(save);
    }

    private void drawDot(Canvas canvas, Particle particle, float x, float y,
                         float alpha, int color, float size) {
        final Paint paint = particle.paintType == 0 ? dotThick : dotThin;
        final int alphaByte = (int) (Utilities.clamp01(alpha) * 255f);
        paint.setColor((alphaByte << 24) | (color & 0xFFFFFF));
        paint.setStrokeWidth(dp(particle.paintType == 0 ? 2.5f : 1f) * size);
        canvas.drawPoint(x, y, paint);
    }

    private float baseRadius(int mode) {
        // Pixel values, matching the old plugin: at 100% a flake is roughly 4-7 px
        // of radius on a typical phone, so most of them are tiny.
        switch (mode) {
            case SnowSettings.MODE_SAKURA:
                return 8.0f;
            case SnowSettings.MODE_LEAVES:
                return 10.5f;
            case SnowSettings.MODE_SNOWFLAKE:
            default:
                return 6.0f;
        }
    }

    private float rotation(Particle particle, float speed) {
        final float factor = particle.shape == SnowShapes.SHAPE_LEAF_MAPLE ? 0.6f : 0.45f;
        return (particle.swayPhase * 57.3f
                + particle.current * speed * ROTATION_DEG_PER_MS * factor
                + particle.spin * 180f) % 360f;
    }
}
