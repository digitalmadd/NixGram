package com.exteragram.messenger.snow;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Live preview of the current snow settings.
 *
 * It runs the same engine as the real surfaces, on a fixed dark backdrop so that
 * every particle color stays visible in both light and dark themes.
 */
public class SnowPreviewView extends View {

    private static final int BACKDROP_COLOR = 0xFF1B2733;

    private final SnowEngine engine = new SnowEngine(1, SnowSettings.ZONE_CHAT, true);
    private final Paint backdropPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF backdropRect = new RectF();
    private final int radius = dp(14f);

    public SnowPreviewView(Context context) {
        super(context);
        backdropPaint.setColor(BACKDROP_COLOR);
        setWillNotDraw(false);
    }

    /** Recreates the particles, e.g. after switching the particle type. */
    public void restart() {
        engine.reset();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        backdropRect.set(0f, 0f, getWidth(), getHeight());
        canvas.drawRoundRect(backdropRect, radius, radius, backdropPaint);

        final int save = canvas.save();
        canvas.clipRect(backdropRect);
        engine.draw(canvas, getWidth(), getHeight(), 0xFFFFFFFF);
        canvas.restoreToCount(save);

        postInvalidateOnAnimation();
    }
}
