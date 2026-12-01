package org.telegram.ui.Components;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;

public final class SnowParticleRenderer {

    /*
     * Формы один раз рисуются в маленькие Bitmap и потом только масштабируются.
     * Векторная отрисовка (canvas.scale + drawPath со STROKE) каждый кадр
     * заново тесселировала 20-40 отрезков на частицу — это и был главный
     * источник лагов. Растеризация в битмап стоит один раз при загрузке класса.
     */

    private static final int PX_FLAKE_SIMPLE = 96;
    private static final int PX_FLAKE_DETAIL = 128;
    private static final int PX_SAKURA = 96;
    private static final int PX_LEAF = 96;

    /* Формы строятся в координатах [-1, 1]; с запасом по краям — 2.24 юнита. */
    private static final float UNIT_SPAN = 2.24f;

    private static final int COLOR_SNOWFLAKE = 0xFFE6E6E6;

    private static final int[] SAKURA_COLORS = {0xFFFFC7D4, 0xFFFFB7C5, 0xFFFFA8BA};
    private static final int COLOR_MATRIX = 0xFF00FF66;
    private static final int COLOR_MATRIX_HEAD = 0xFFD9FFDF;

    private static final String MATRIX_CHARS =
            "\uFF66\uFF67\uFF68\uFF69\uFF6A\uFF6B\uFF6C\uFF6D\uFF6E\uFF6F\uFF70"
            + "\uFF71\uFF72\uFF73\uFF74\uFF75\uFF76\uFF77\uFF78\uFF79\uFF7A\uFF7B"
            + "\uFF7C\uFF7D\uFF7E\uFF7F\uFF80\uFF81\uFF82\uFF83\uFF84\uFF85\uFF86"
            + "\uFF87\uFF88\uFF89\uFF8A\uFF8B\uFF8C\uFF8D\uFF8E\uFF8F\uFF90\uFF91"
            + "\uFF92\uFF93\uFF94\uFF95\uFF96\uFF97\uFF98\uFF99\uFF9A\uFF9B\uFF9C"
            + "0123456789:.*+-=<>|";
    private static final String[] MATRIX_GLYPHS = new String[MATRIX_CHARS.length()];
    private static final int[] LEAF_COLORS = {0xFFE65100, 0xFFD50000, 0xFFFF8F00, 0xFFC62828, 0xFFEF6C00};

    private static final float[] MAPLE_POINTS = {
            0.987f, 0.160f, 0.815f, 0.101f, 0.964f, -0.196f, 0.673f, -0.155f,
            0.658f, -0.370f, 0.334f, -0.135f, 0.396f, -0.717f, 0.185f, -0.651f,
            0.000f, -0.987f, -0.185f, -0.651f, -0.396f, -0.717f, -0.334f, -0.135f,
            -0.658f, -0.370f, -0.673f, -0.155f, -0.964f, -0.196f, -0.815f, 0.101f,
            -0.987f, 0.160f, -0.494f, 0.476f, -0.626f, 0.654f, -0.055f, 0.601f,
            -0.054f, 0.940f, 0.054f, 0.940f, 0.055f, 0.601f, 0.626f, 0.654f,
            0.494f, 0.476f, 0.987f, 0.160f
    };

    private static final float ROTATION_DEG_PER_MS = 0.045f;

    private static final Paint shapePaint =
            new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint matrixPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Matrix drawMatrix = new Matrix();

    /* Кэш цветовых фильтров: цвет частицы постоянен в пределах кадра,
       поэтому хватает нескольких ячеек. */
    private static final int FILTER_CACHE_SIZE = 8;
    private static final int[] filterColors = new int[FILTER_CACHE_SIZE];
    private static final PorterDuffColorFilter[] filterValues =
            new PorterDuffColorFilter[FILTER_CACHE_SIZE];
    private static int filterCursor = 0;

    private static Bitmap flakeSimple;
    private static Bitmap flakeDetailed;
    private static Bitmap sakuraFan;
    private static Bitmap sakuraCurl;
    private static Bitmap leafMaple;
    private static Bitmap leafBirch;

    static {
        for (int i = 0; i < MATRIX_CHARS.length(); i++) {
            MATRIX_GLYPHS[i] = String.valueOf(MATRIX_CHARS.charAt(i));
        }

        Path path = new Path();
        buildMaplePath(path);
        leafMaple = rasterize(path, PX_LEAF, 0f);

        Path birch = new Path();
        buildBirchPath(birch);
        leafBirch = rasterize(birch, PX_LEAF, 0f);

        Path simple = new Path();
        buildSnowflakePath(simple, 0.28f, new float[]{0.66f}, new float[]{0.26f});
        flakeSimple = rasterize(simple, PX_FLAKE_SIMPLE, 0.20f);

        Path detailed = new Path();
        buildSnowflakePath(detailed, 0.30f, new float[]{0.55f, 0.85f},
                new float[]{0.30f, 0.13f});
        flakeDetailed = rasterize(detailed, PX_FLAKE_DETAIL, 0.20f);

        Path sakura = new Path();
        buildSakuraFan(sakura);
        sakuraFan = rasterize(sakura, PX_SAKURA, 0f);

        Path curl = new Path();
        buildSakuraCurl(curl);
        sakuraCurl = rasterize(curl, PX_SAKURA, 0f);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeWidth(1.45f);

        matrixPaint.setTextSize(24.0f);
    }

    /** Рисует форму в квадратный битмап. strokeUnits <= 0 — заливка. */
    private static Bitmap rasterize(Path path, int px, float strokeUnits) {
        Bitmap bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFFFFFFFF);
        if (strokeUnits > 0f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeUnits);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        } else {
            paint.setStyle(Paint.Style.FILL);
        }
        float scale = px / UNIT_SPAN;
        canvas.translate(px * 0.5f, px * 0.5f);
        canvas.scale(scale, scale);
        canvas.drawPath(path, paint);
        return bitmap;
    }

    public static void drawParticle(Canvas canvas, float x, float y, float alpha, float scale,
                                    float age, int mode, int hash,
                                    float fallSpeed, float rotSpeed, float alphaMultiplier,
                                    int themeColor, float size) {
        float a = alpha * alphaMultiplier;
        if (a < 0f) {
            a = 0f;
        } else if (a > 1f) {
            a = 1f;
        }
        if (a <= 0.002f) {
            return;
        }
        switch (mode) {
            case 0:
                drawSnowflake(canvas, x, y, a, scale, hash, age, rotSpeed, themeColor, size);
                break;
            case 1:
                drawSakura(canvas, x, y, a, scale, hash, age, rotSpeed, size);
                break;
            case 2:
                drawMatrix(canvas, x, y, a, scale, hash, age, fallSpeed, size);
                break;
            case 3:
                drawLeaves(canvas, x, y, a, scale, hash, age, rotSpeed, size);
                break;
            default:
                break;
        }
    }

    private static float rotation(int hash, float age, float rotSpeed, float factor) {
        float base = Math.abs(hash % 360);
        float delta = age * rotSpeed * ROTATION_DEG_PER_MS * factor;
        return (base + delta) % 360.0f;
    }

    private static float swayOffset(int hash, float age, float radius,
                                    float amplitude, float speedBase) {
        int h = hash & 0x7FFFFFFF;
        float phase = (h % 628) * 0.01f;
        float speed = speedBase + (h % 7) * 0.00008f;
        float t = age * speed + phase;

        float wave = (float) (Math.sin(t) * 0.88
                + Math.sin(t * 1.45f + phase * 0.50f) * 0.12);
        return wave * radius * amplitude;
    }

    private static PorterDuffColorFilter filterFor(int color) {
        int rgb = color | 0xFF000000;
        if (rgb == 0xFFFFFFFF) {
            return null;
        }
        for (int i = 0; i < FILTER_CACHE_SIZE; i++) {
            if (filterColors[i] == rgb) {
                return filterValues[i];
            }
        }
        PorterDuffColorFilter filter =
                new PorterDuffColorFilter(rgb, PorterDuff.Mode.SRC_IN);
        filterColors[filterCursor] = rgb;
        filterValues[filterCursor] = filter;
        filterCursor = (filterCursor + 1) % FILTER_CACHE_SIZE;
        return filter;
    }

    /** Один drawBitmap вместо save/scale/rotate/drawPath/restore. */
    private static void drawShape(Canvas canvas, Bitmap bitmap, float x, float y,
                                  float radius, float angle, float alpha, int color) {
        float span = radius * UNIT_SPAN;
        float width = bitmap.getWidth();
        float scale = span / width;

        drawMatrix.reset();
        drawMatrix.postTranslate(-width * 0.5f, -width * 0.5f);
        drawMatrix.postScale(scale, scale);
        if (angle != 0f) {
            drawMatrix.postRotate(angle);
        }
        drawMatrix.postTranslate(x, y);

        int colorAlpha = (color >>> 24) & 0xFF;
        shapePaint.setAlpha((int) (alpha * 255.0f * (colorAlpha / 255.0f)));
        shapePaint.setColorFilter(filterFor(color));
        canvas.drawBitmap(bitmap, drawMatrix, shapePaint);
    }

    private static void buildSnowflakePath(Path path, float coreRadius,
                                           float[] marks, float[] lens) {
        path.reset();
        double toRad = Math.PI / 180.0;
        float branchAngle = 42.0f;

        for (int arm = 0; arm < 6; arm++) {
            double angle = arm * 60.0 * toRad;
            float c = (float) Math.cos(angle);
            float s = (float) Math.sin(angle);

            path.moveTo(0.0f, 0.0f);
            path.lineTo(c, s);

            for (int i = 0; i < marks.length; i++) {
                float px = c * marks[i];
                float py = s * marks[i];
                for (int side = -1; side <= 1; side += 2) {
                    double b = angle + side * branchAngle * toRad;
                    path.moveTo(px, py);
                    path.lineTo(px + (float) Math.cos(b) * lens[i],
                            py + (float) Math.sin(b) * lens[i]);
                }
            }
        }

        for (int i = 0; i < 6; i++) {
            double a1 = i * 60.0 * toRad;
            double a2 = (i + 1) * 60.0 * toRad;
            path.moveTo((float) Math.cos(a1) * coreRadius, (float) Math.sin(a1) * coreRadius);
            path.lineTo((float) Math.cos(a2) * coreRadius, (float) Math.sin(a2) * coreRadius);
        }
    }

    private static void drawSnowflake(Canvas canvas, float x, float y, float alpha, float scale,
                                      int hash, float age, float rotSpeed, int themeColor, float size) {
        float radius = scale * 6.0f * size;
        if (radius <= 0.4f) {
            return;
        }
        int color = themeColor != 0 ? themeColor : COLOR_SNOWFLAKE;
        if (radius < 4.6f) {
            /* Совсем мелкие — три штриха: дешевле любой текстуры. */
            int alphaByte = (int) (alpha * 255.0f);
            linePaint.setColor((alphaByte << 24) | (color & 0xFFFFFF));
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(rotation(hash, age, rotSpeed, 0.4f));
            for (int i = 0; i < 3; i++) {
                canvas.drawLine(-radius, 0.0f, radius, 0.0f, linePaint);
                canvas.rotate(60.0f);
            }
            canvas.restore();
            return;
        }
        Bitmap bitmap = radius < 11.5f ? flakeSimple : flakeDetailed;
        drawShape(canvas, bitmap, x, y, radius,
                rotation(hash, age, rotSpeed, 0.4f), alpha, color);
    }

    private static void buildSakuraFan(Path path) {
        path.reset();
        path.moveTo(0.0f, -1.0f);
        path.cubicTo(-0.13f, -0.86f, -0.36f, -0.34f, -0.44f, 0.16f);
        path.cubicTo(-0.48f, 0.50f, -0.40f, 0.72f, -0.22f, 0.75f);
        path.cubicTo(-0.11f, 0.77f, -0.03f, 0.70f, 0.0f, 0.60f);
        path.cubicTo(0.03f, 0.70f, 0.11f, 0.77f, 0.22f, 0.75f);
        path.cubicTo(0.40f, 0.72f, 0.48f, 0.50f, 0.44f, 0.16f);
        path.cubicTo(0.36f, -0.34f, 0.13f, -0.86f, 0.0f, -1.0f);
        path.close();
    }

    private static void buildSakuraCurl(Path path) {
        path.reset();
        path.moveTo(0.0f, -1.0f);
        path.cubicTo(-0.16f, -0.82f, -0.44f, -0.28f, -0.46f, 0.18f);
        path.cubicTo(-0.47f, 0.48f, -0.34f, 0.70f, -0.16f, 0.70f);
        path.cubicTo(-0.07f, 0.70f, -0.02f, 0.63f, 0.0f, 0.55f);
        path.cubicTo(0.05f, 0.68f, 0.18f, 0.80f, 0.34f, 0.76f);
        path.cubicTo(0.52f, 0.70f, 0.54f, 0.42f, 0.40f, 0.10f);
        path.cubicTo(0.20f, -0.42f, 0.08f, -0.86f, 0.0f, -1.0f);
        path.close();
    }

    private static void drawSakura(Canvas canvas, float x, float y, float alpha, float scale,
                                   int hash, float age, float rotSpeed, float size) {
        float radius = scale * 8.0f * size;
        if (radius <= 0.3f) {
            return;
        }
        int color = SAKURA_COLORS[(hash >>> 3) % SAKURA_COLORS.length];
        float sx = x + swayOffset(hash, age, radius, 0.62f, 0.0025f);
        drawShape(canvas, (hash & 3) == 0 ? sakuraCurl : sakuraFan, sx, y, radius,
                rotation(hash, age, rotSpeed, 0.5f), alpha, color);
    }

    private static void drawMatrix(Canvas canvas, float x, float y, float alpha, float scale,
                                   int hash, float age, float fallSpeed, float size) {
        int h = hash & 0x7FFFFFFF;
        float textSize = 24.0f * size;
        matrixPaint.setTextSize(textSize);

        int flicker = (int) (age / 150.0f);
        long indexLong = ((long) h + (long) flicker * 7L) % MATRIX_GLYPHS.length;
        if (indexLong < 0L) {
            indexLong += MATRIX_GLYPHS.length;
        }
        String glyph = MATRIX_GLYPHS[(int) indexLong];

        boolean head = (h % 17) == 0;
        matrixPaint.setColor(head ? COLOR_MATRIX_HEAD : COLOR_MATRIX);

        if ((h & 1) == 0) {
            matrixPaint.setAlpha((int) (alpha * 0.30f * 255.0f));
            canvas.drawText(glyph, x, y - textSize * 1.02f, matrixPaint);
        }

        matrixPaint.setAlpha((int) (alpha * 255.0f));
        if (head) {
            matrixPaint.setFakeBoldText(true);
            canvas.drawText(glyph, x, y, matrixPaint);
            matrixPaint.setFakeBoldText(false);
        } else {
            canvas.drawText(glyph, x, y, matrixPaint);
        }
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
        path.moveTo(0.0f, -1.0f);
        path.cubicTo(0.44f, -0.60f, 0.40f, 0.34f, 0.07f, 0.74f);
        path.lineTo(0.05f, 0.96f);
        path.lineTo(-0.05f, 0.96f);
        path.lineTo(-0.07f, 0.74f);
        path.cubicTo(-0.40f, 0.34f, -0.44f, -0.60f, 0.0f, -1.0f);
        path.close();
    }

    private static void drawLeaves(Canvas canvas, float x, float y, float alpha, float scale,
                                   int hash, float age, float rotSpeed, float size) {
        int color = LEAF_COLORS[(hash & 0x7FFFFFFF) % LEAF_COLORS.length];
        float radius = scale * 10.5f * size;
        if (radius <= 0.3f) {
            return;
        }
        float sx = x + swayOffset(hash, age, radius, 0.48f, 0.0019f);
        drawShape(canvas, (hash % 3) == 0 ? leafBirch : leafMaple, sx, y, radius,
                rotation(hash, age, rotSpeed, 0.6f), alpha, color);
    }
}
