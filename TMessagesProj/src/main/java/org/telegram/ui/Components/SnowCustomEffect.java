package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import com.exteragram.messenger.ExteraConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.Utilities;

import java.util.ArrayList;

/**
 * Native port of the custom_snow plugin renderer.
 * Owns its own particle simulation so the stock SnowflakesEffect can stay untouched
 * when the feature is disabled.
 */
public class SnowCustomEffect {

    public static final int MODE_SNOWFLAKE = 0;
    public static final int MODE_SAKURA = 1;
    public static final int MODE_MATRIX = 2;
    public static final int MODE_LEAVES = 3;
    public static final int MODE_ORIGINAL = 4;

    public static final int ZONE_HEADER = 0;
    public static final int ZONE_CHAT = 1;
    public static final int ZONE_CALL = 2;

    private static final int[] CYCLE_COLORS = {
            0xFF8FC7F0, 0xFFC4A7F0, 0xFFF7A8C4, 0xFF8FE8D8
    };
    private static final long CYCLE_PERIOD_MS = 12000L;
    private static final long COLOR_TRANSITION_MS = 600L;

    private static class Particle {
        float x, y;
        float vx, vy;
        float velocity;
        float alpha;
        float lifeTime;
        float currentTime;
        float scale;
        int hash;
        float depth;
        int paintType;
    }

    private final ArrayList<Particle> particles = new ArrayList<>();
    private final ArrayList<Particle> freeParticles = new ArrayList<>();
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final int viewType;
    private int zone;
    private int forcedMode = -1;
    private boolean ignoreZone;
    private boolean preview;
    private int themeColor = 0xFFFFFFFF;
    private int topInset;
    private long lastAnimationTime;
    private float spawnAccumulator;
    private boolean prefilled;

    private int colorFrom = 0xFFFFFFFF;
    private int colorTo = 0xFFFFFFFF;
    private long colorTransitionStart;

    public SnowCustomEffect(int viewType) {
        this.viewType = viewType;
        this.zone = viewType == 1 ? ZONE_CHAT : ZONE_HEADER;
        dotPaint.setStrokeCap(Paint.Cap.ROUND);
        dotPaint.setStyle(Paint.Style.STROKE);
        for (int a = 0; a < 20; a++) {
            freeParticles.add(new Particle());
        }
    }

    public void setZone(int zone) {
        this.zone = zone;
    }

    /** Overrides the user's particle type, e.g. the NixGram page always wants snowflakes. */
    public void setForcedMode(int mode) {
        this.forcedMode = mode;
    }

    /** Keeps decorative snow running even when the matching zone toggle is off. */
    public void setIgnoreZone(boolean ignoreZone) {
        this.ignoreZone = ignoreZone;
    }

    public void setPreview(boolean preview) {
        this.preview = preview;
    }

    public void setThemeColor(int color) {
        this.themeColor = color;
    }

    public void setTopInset(int topInset) {
        this.topInset = topInset;
    }

    private boolean isZoneEnabled(int zone) {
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

    private int zoneColor(int zone) {
        switch (zone) {
            case ZONE_CHAT:
                return ExteraConfig.getSnowColorChat();
            case ZONE_CALL:
                return ExteraConfig.getSnowColorCall();
            case ZONE_HEADER:
            default:
                return ExteraConfig.getSnowColorHeader();
        }
    }

    public void onDraw(View parent, Canvas canvas) {
        if (parent == null || canvas == null) {
            return;
        }
        if (!preview) {
            if ((!ignoreZone && !isZoneEnabled(zone)) || !LiteMode.isEnabled(LiteMode.FLAG_CHAT_BACKGROUND)) {
                return;
            }
        }

        final int mode = clampMode(forcedMode >= 0 ? forcedMode : ExteraConfig.getSnowMode());
        final float fallSpeed = Utilities.clamp(ExteraConfig.getSnowSpeed(), 5f, 0.05f);
        final float rotationSpeed = Utilities.clamp(ExteraConfig.getSnowRotationSpeed(), 5f, 0.05f);
        final float alphaMultiplier = Utilities.clamp(ExteraConfig.getSnowAlpha() / 100f, 1f, 0f);
        final float particleSize = Utilities.clamp(ExteraConfig.getSnowSize(), 4f, 0.1f);
        final float windStrength = Utilities.clamp(ExteraConfig.getSnowWind(), 1f, -1f);
        final int colorMode = clampColorMode(ExteraConfig.getSnowColorMode());
        final boolean depthEnabled = ExteraConfig.getSnowDepth();
        final long now = SystemClock.uptimeMillis();

        final int maxCount = Utilities.clamp(ExteraConfig.getSnowCount(), 1000, 1);
        final float parentArea = Math.max(1, parent.getMeasuredWidth() * parent.getMeasuredHeight());
        final float screenArea = Math.max(1, AndroidUtilities.displaySize.x * AndroidUtilities.displaySize.y);
        final float areaScale = viewType == 1 ? Math.max(0.12f, Math.min(1.0f, parentArea / screenArea)) : 1.0f;
        final int targetMaxCount = Math.max(1, Math.round(maxCount * areaScale));

        final int color = currentColor(colorMode, now);

        long newTime = SystemClock.elapsedRealtime();
        final long dt = lastAnimationTime == 0 ? 16 : Utilities.clamp(newTime - lastAnimationTime, 17, 0);
        lastAnimationTime = newTime;

        if (preview) {
            if (!prefilled) {
                prefilled = true;
                for (int i = 0; i < targetMaxCount; i++) {
                    particles.add(spawnParticle(parent, true));
                }
            } else if (particles.size() > targetMaxCount) {
                recycleParticle(particles.remove(particles.size() - 1));
            }
        }

        final int count = particles.size();
        for (int a = 0; a < count; a++) {
            Particle particle = particles.get(a);
            float fall = depthEnabled ? 0.70f + 0.45f * particle.depth : 1.0f;
            float fade = depthEnabled ? 0.62f + 0.38f * particle.depth : 1.0f;
            float spin = depthEnabled ? 0.70f + 0.50f * particle.depth : 1.0f;
            float sizeScale = depthEnabled ? 0.62f + 0.66f * particle.depth : 1.0f;

            float x = particle.x;
            float y = particle.y;
            float alpha = particle.alpha * fade;

            if (mode == MODE_ORIGINAL) {
                float width = AndroidUtilities.dp(particle.paintType == 0 ? 2.5f : 1.0f) * particleSize * sizeScale;
                dotPaint.setStrokeWidth(width);
                dotPaint.setColor(color);
                dotPaint.setAlpha((int) (255 * Utilities.clamp01(alpha * alphaMultiplier)));
                canvas.drawPoint(x, y, dotPaint);
            } else {
                SnowParticleRenderer.drawParticle(canvas, x, y, alpha, particle.scale,
                        particle.currentTime, mode, particle.hash,
                        fallSpeed * fall, rotationSpeed * spin,
                        alphaMultiplier, color, particleSize * sizeScale);
            }
        }

        if (preview) {
            final int deficit = targetMaxCount - particles.size();
            for (int i = 0; i < deficit; i++) {
                particles.add(spawnParticle(parent, false));
            }
        } else if (particles.size() < targetMaxCount) {
            // Keep a steady population: spawn exactly as many as die, spread over frames.
            final float averageLife = viewType == 0 ? 2300f : 4000f;
            spawnAccumulator += targetMaxCount * (dt / averageLife);
            int toSpawn = (int) spawnAccumulator;
            spawnAccumulator -= toSpawn;
            toSpawn = Math.min(toSpawn, targetMaxCount - particles.size());
            for (int i = 0; i < toSpawn; i++) {
                particles.add(spawnParticle(parent, false));
            }
        } else {
            spawnAccumulator = 0f;
        }

        for (int a = 0; a < particles.size(); a++) {
            Particle particle = particles.get(a);
            if (particle.currentTime >= particle.lifeTime) {
                recycleParticle(particle);
                particles.remove(a);
                a--;
                continue;
            }
            if (particle.currentTime < 200.0f) {
                particle.alpha = AndroidUtilities.accelerateInterpolator.getInterpolation(particle.currentTime / 200.0f);
            } else if (viewType == 0) {
                particle.alpha = 1.0f - AndroidUtilities.decelerateInterpolator.getInterpolation(
                        (particle.currentTime - 200.0f) / (particle.lifeTime - 200.0f));
            } else if (particle.lifeTime - particle.currentTime < 2000) {
                particle.alpha = AndroidUtilities.decelerateInterpolator.getInterpolation(
                        (particle.lifeTime - particle.currentTime) / 2000);
            } else {
                particle.alpha = 1.0f;
            }

            float depthFall = depthEnabled ? 0.70f + 0.45f * particle.depth : 1.0f;
            particle.x += (particle.vx + windStrength * 1.6f * depthFall)
                    * particle.velocity * fallSpeed * dt / 500.0f;
            particle.y += particle.vy * particle.velocity * fallSpeed * depthFall * dt / 500.0f;
            particle.currentTime += dt;
        }

        parent.invalidate();
    }

    private Particle spawnParticle(View parent, boolean prefill) {
        float cx = Utilities.random.nextFloat() * parent.getMeasuredWidth();
        float cy;
        if (viewType == 0) {
            cy = topInset + Utilities.random.nextFloat()
                    * Math.max(1, parent.getMeasuredHeight() - AndroidUtilities.dp(20) - topInset);
        } else {
            cy = Utilities.random.nextFloat() * parent.getMeasuredHeight();
        }
        int angle = Utilities.random.nextInt(40) - 20 + 90;
        float vx = (float) Math.cos(Math.PI / 180.0 * angle);
        float vy = (float) Math.sin(Math.PI / 180.0 * angle);

        Particle particle;
        if (!freeParticles.isEmpty()) {
            particle = freeParticles.remove(0);
        } else {
            particle = new Particle();
        }
        particle.x = cx;
        particle.y = cy;
        particle.vx = vx;
        particle.vy = vy;
        particle.alpha = 0.0f;
        particle.currentTime = 0.0f;
        particle.scale = Utilities.random.nextFloat() * 1.2f;
        particle.paintType = Utilities.random.nextInt(2);
        particle.hash = Utilities.random.nextInt() & 0x7FFFFFFF;
        particle.depth = depthOf(particle.hash);
        if (viewType == 0) {
            // Slight spread: neighbouring particles should not die in the same frame.
            particle.lifeTime = 1900 + Utilities.random.nextInt(900);
        } else {
            particle.lifeTime = 3000 + Utilities.random.nextInt(2500);
        }
        particle.velocity = 20.0f + Utilities.random.nextFloat() * 4.0f;
        if (prefill) {
            particle.currentTime = Utilities.random.nextFloat() * particle.lifeTime * 0.8f;
        }
        return particle;
    }

    private void recycleParticle(Particle particle) {
        if (freeParticles.size() < 40) {
            freeParticles.add(particle);
        }
    }

    private int currentColor(int colorMode, long now) {
        if (colorMode == 2) {
            int cycle = cycleColor(now);
            colorFrom = cycle;
            colorTo = cycle;
            return cycle;
        }
        int desired = colorMode == 1 ? zoneColor(zone) : themeColor;
        if (desired < 0) {
            desired = themeColor;
        }
        if (desired != colorTo) {
            int current = colorTo;
            if (colorTransitionStart != 0) {
                float oldT = (now - colorTransitionStart) / (float) COLOR_TRANSITION_MS;
                if (oldT > 0f && oldT < 1f) {
                    oldT = oldT * oldT * (3f - 2f * oldT);
                    current = interpolateColor(colorFrom, colorTo, oldT);
                }
            }
            colorFrom = current;
            colorTo = desired;
            colorTransitionStart = now;
        }
        float t = (now - colorTransitionStart) / (float) COLOR_TRANSITION_MS;
        if (t >= 1f) {
            return colorTo;
        }
        if (t <= 0f) {
            return colorFrom;
        }
        t = t * t * (3f - 2f * t);
        return interpolateColor(colorFrom, colorTo, t);
    }

    private int cycleColor(long now) {
        float speed = Utilities.clamp(ExteraConfig.getSnowCycleSpeed(), 5f, 0.05f);
        float position = ((now * speed) % CYCLE_PERIOD_MS) / (float) CYCLE_PERIOD_MS;
        float scaled = position * CYCLE_COLORS.length;
        int index = (int) scaled;
        if (index >= CYCLE_COLORS.length) {
            index = CYCLE_COLORS.length - 1;
        }
        float fraction = scaled - index;
        return interpolateColor(CYCLE_COLORS[index], CYCLE_COLORS[(index + 1) % CYCLE_COLORS.length], fraction);
    }

    private static int interpolateColor(int from, int to, float fraction) {
        float a = ((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * fraction;
        float r = ((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * fraction;
        float g = ((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * fraction;
        float b = (from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * fraction;
        return ((int) a << 24) | ((int) r << 16) | ((int) g << 8) | (int) b;
    }

    private static float depthOf(int hash) {
        return (((hash >>> 4) & 0xFF) + ((hash >>> 12) & 0xFF) + ((hash >>> 20) & 0xFF)) / 765f;
    }

    private static int clampMode(int mode) {
        return mode < MODE_SNOWFLAKE || mode > MODE_ORIGINAL ? MODE_SNOWFLAKE : mode;
    }

    private static int clampColorMode(int mode) {
        return mode < 0 || mode > 2 ? 0 : mode;
    }
}
