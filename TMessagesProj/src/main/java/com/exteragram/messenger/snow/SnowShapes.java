package com.exteragram.messenger.snow;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;

/**
 * Rasterized particle shapes and their palettes.
 *
 * Shapes are built once in [-1, 1] coordinates and stored as small bitmaps, so a
 * frame only needs one drawBitmap per particle. Drawing vector paths every frame
 * was the main source of jank in the old plugin engine.
 */
final class SnowShapes {

    static final int SHAPE_FLAKE_SIMPLE = 0;
    static final int SHAPE_FLAKE_DETAILED = 1;
    static final int SHAPE_SAKURA_FAN = 2;
    static final int SHAPE_SAKURA_CURL = 3;
    static final int SHAPE_LEAF_MAPLE = 4;
    static final int SHAPE_LEAF_BIRCH = 5;

    private static final int PX_SMALL = 96;
    private static final int PX_LARGE = 128;
    private static final float UNIT_SPAN = 2.24f;

    static final int[] SAKURA_COLORS = {0xFFFFC7D4, 0xFFFFB7C5, 0xFFFFA8BA};
    static final int[] LEAF_COLORS = {0xFFE65100, 0xFFD50000, 0xFFFF8F00, 0xFFC62828, 0xFFEF6C00};

    private static final float[] MAPLE_POINTS = {
            0.987f, 0.160f, 0.815f, 0.101f, 0.964f, -0.196f, 0.673f, -0.155f,
            0.658f, -0.370f, 0.334f, -0.135f, 0.396f, -0.717f, 0.185f, -0.651f,
            0.000f, -0.987f, -0.185f, -0.651f, -0.396f, -0.717f, -0.334f, -0.135f,
            -0.658f, -0.370f, -0.673f, -0.155f, -0.964f, -0.196f, -0.815f, 0.101f,
            -0.987f, 0.160f, -0.494f, 0.476f, -0.626f, 0.654f, -0.055f, 0.601f,
            -0.054f, 0.940f, 0.054f, 0.940f, 0.055f, 0.601f, 0.626f, 0.654f,
            0.494f, 0.476f, 0.987f, 0.160f
    };

    private static final Paint shapePaint =
            new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Matrix drawMatrix = new Matrix();

    private static final int FILTER_CACHE_SIZE = 8;
    private static final int[] filterColors = new int[FILTER_CACHE_SIZE];
    private static final PorterDuffColorFilter[] filterValues =
            new PorterDuffColorFilter[FILTER_CACHE_SIZE];
    private static int filterCursor;

    private static final Bitmap[] bitmaps = new Bitmap[6];

    private SnowShapes() {
    }

    private static void ensureBitmaps() {
        if (bitmaps[SHAPE_FLAKE_SIMPLE] != null) {
            return;
        }

        Path maple = new Path();
        buildMaplePath(maple);
        bitmaps[SHAPE_LEAF_MAPLE] = rasterize(maple, PX_SMALL, 0f);

        Path birch = new Path();
        buildBirchPath(birch);
        bitmaps[SHAPE_LEAF_BIRCH] = rasterize(birch, PX_SMALL, 0f);

        Path simple = new Path();
        buildSnowflakePath(simple, 0.28f, new float[]{0.66f}, new float[]{0.26f});
        bitmaps[SHAPE_FLAKE_SIMPLE] = rasterize(simple, PX_SMALL, 0.20f);

        Path detailed = new Path();
        buildSnowflakePath(detailed, 0.30f, new float[]{0.55f, 0.85f},
                new float[]{0.30f, 0.13f});
        bitmaps[SHAPE_FLAKE_DETAILED] = rasterize(detailed, PX_LARGE, 0.20f);

        Path fan = new Path();
        buildSakuraFan(fan);
        bitmaps[SHAPE_SAKURA_FAN] = rasterize(fan, PX_SMALL, 0f);

        Path curl = new Path();
        buildSakuraCurl(curl);
        bitmaps[SHAPE_SAKURA_CURL] = rasterize(curl, PX_SMALL, 0f);
    }

    /** Draws a shape centered at x/y with the given radius in pixels. */
    static void draw(Canvas canvas, int shape, float x, float y, float radius,
                     float angle, float alpha, int color) {
        if (radius <= 0.2f || alpha <= 0.002f) {
            return;
        }
        ensureBitmaps();
        final Bitmap bitmap = bitmaps[shape];
        if (bitmap == null) {
            return;
        }
        final float width = bitmap.getWidth();
        final float scale = radius * UNIT_SPAN / width;

        drawMatrix.reset();
        drawMatrix.postTranslate(-width * 0.5f, -width * 0.5f);
        drawMatrix.postScale(scale, scale);
        if (angle != 0f) {
            drawMatrix.postRotate(angle);
        }
        drawMatrix.postTranslate(x, y);

        final int colorAlpha = (color >>> 24) & 0xFF;
        final float effectiveAlpha = alpha * (colorAlpha == 0 ? 1f : colorAlpha / 255f);
        shapePaint.setAlpha((int) (effectiveAlpha * 255f));
        shapePaint.setColorFilter(filterFor(color));
        canvas.drawBitmap(bitmap, drawMatrix, shapePaint);
    }

    /** Reusable paint for the "original" dot mode. */
    static Paint newDotPaint() {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        return paint;
    }

    private static PorterDuffColorFilter filterFor(int color) {
        final int rgb = color | 0xFF000000;
        for (int i = 0; i < FILTER_CACHE_SIZE; i++) {
            if (filterColors[i] == rgb) {
                return filterValues[i];
            }
        }
        final PorterDuffColorFilter filter =
                new PorterDuffColorFilter(rgb, PorterDuff.Mode.SRC_IN);
        filterColors[filterCursor] = rgb;
        filterValues[filterCursor] = filter;
        filterCursor = (filterCursor + 1) % FILTER_CACHE_SIZE;
        return filter;
    }

    private static Bitmap rasterize(Path path, int px, float strokeUnits) {
        final Bitmap bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(bitmap);
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFFFFFFFF);
        if (strokeUnits > 0f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeUnits);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        } else {
            paint.setStyle(Paint.Style.FILL);
        }
        final float scale = px / UNIT_SPAN;
        canvas.translate(px * 0.5f, px * 0.5f);
        canvas.scale(scale, scale);
        canvas.drawPath(path, paint);
        return bitmap;
    }

    private static void buildSnowflakePath(Path path, float coreRadius,
                                           float[] marks, float[] lens) {
        path.reset();
        final double toRad = Math.PI / 180.0;
        final float branchAngle = 42.0f;

        for (int arm = 0; arm < 6; arm++) {
            final double angle = arm * 60.0 * toRad;
            final float c = (float) Math.cos(angle);
            final float s = (float) Math.sin(angle);

            path.moveTo(0f, 0f);
            path.lineTo(c, s);

            for (int i = 0; i < marks.length; i++) {
                final float px = c * marks[i];
                final float py = s * marks[i];
                for (int side = -1; side <= 1; side += 2) {
                    final double b = angle + side * branchAngle * toRad;
                    path.moveTo(px, py);
                    path.lineTo(px + (float) Math.cos(b) * lens[i],
                            py + (float) Math.sin(b) * lens[i]);
                }
            }
        }

        for (int i = 0; i < 6; i++) {
            final double a1 = i * 60.0 * toRad;
            final double a2 = (i + 1) * 60.0 * toRad;
            path.moveTo((float) Math.cos(a1) * coreRadius, (float) Math.sin(a1) * coreRadius);
            path.lineTo((float) Math.cos(a2) * coreRadius, (float) Math.sin(a2) * coreRadius);
        }
    }

    private static void buildSakuraFan(Path path) {
        path.reset();
        path.moveTo(0f, -1f);
        path.cubicTo(-0.13f, -0.86f, -0.36f, -0.34f, -0.44f, 0.16f);
        path.cubicTo(-0.48f, 0.50f, -0.40f, 0.72f, -0.22f, 0.75f);
        path.cubicTo(-0.11f, 0.77f, -0.03f, 0.70f, 0f, 0.60f);
        path.cubicTo(0.03f, 0.70f, 0.11f, 0.77f, 0.22f, 0.75f);
        path.cubicTo(0.40f, 0.72f, 0.48f, 0.50f, 0.44f, 0.16f);
        path.cubicTo(0.36f, -0.34f, 0.13f, -0.86f, 0f, -1f);
        path.close();
    }

    private static void buildSakuraCurl(Path path) {
        path.reset();
        path.moveTo(0f, -1f);
        path.cubicTo(-0.16f, -0.82f, -0.44f, -0.28f, -0.46f, 0.18f);
        path.cubicTo(-0.47f, 0.48f, -0.34f, 0.70f, -0.16f, 0.70f);
        path.cubicTo(-0.07f, 0.70f, -0.02f, 0.63f, 0f, 0.55f);
        path.cubicTo(0.05f, 0.68f, 0.18f, 0.80f, 0.34f, 0.76f);
        path.cubicTo(0.52f, 0.70f, 0.54f, 0.42f, 0.40f, 0.10f);
        path.cubicTo(0.20f, -0.42f, 0.08f, -0.86f, 0f, -1f);
        path.close();
    }

    private static void buildMaplePath(Path path) {
        path.reset();
        path.moveTo(MAPLE_POINTS[0], MAPLE_POINTS[1]);
        for (int i = 2; i < MAPLE_POINTS.length; i += 2) {
            path.lineTo(MAPLE_POINTS[i], MAPLE_POINTS[i + 1]);
        }
        path.close();
    }

    private static void buildBirchPath(Path path) {
        path.reset();
        path.moveTo(0f, -1f);
        path.cubicTo(0.44f, -0.60f, 0.40f, 0.34f, 0.07f, 0.74f);
        path.lineTo(0.05f, 0.96f);
        path.lineTo(-0.05f, 0.96f);
        path.lineTo(-0.07f, 0.74f);
        path.cubicTo(-0.40f, 0.34f, -0.44f, -0.60f, 0f, -1f);
        path.close();
    }
}
