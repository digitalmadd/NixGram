package com.exteragram.messenger.snow;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.view.View;

import com.exteragram.messenger.preferences.components.PreviewBackgroundDrawable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/**
 * Live preview of the current snow settings.
 *
 * The backdrop is the same rounded card that other previews in the settings use
 * (see {@link PreviewBackgroundDrawable}), so the panel blends with the screen
 * exactly like the preview in the old plugin did.
 */
public class SnowPreviewView extends View {

    private final SnowEngine engine = new SnowEngine(1, SnowSettings.ZONE_CHAT, true);
    private final Path clipPath = new Path();
    /** Same corner radius as the other preview cards in the settings. */
    private final float cornerRadius = AndroidUtilities.dp(12f);

    public SnowPreviewView(Context context) {
        super(context);
        setBackground(new PreviewBackgroundDrawable(12f));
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

        final int save = canvas.save();
        clipPath.rewind();
        clipPath.addRoundRect(0f, 0f, getWidth(), getHeight(),
                cornerRadius, cornerRadius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        final int color = Theme.getColor(Theme.key_actionBarDefaultTitle) & 0xffe6e6e6;
        engine.draw(canvas, getWidth(), getHeight(), color);

        canvas.restoreToCount(save);
        postInvalidateOnAnimation();
    }
}
