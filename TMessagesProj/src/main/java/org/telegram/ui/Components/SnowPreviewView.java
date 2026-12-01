package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

public class SnowPreviewView extends View {

    private static final int HEIGHT_DP = 168;

    private final SnowCustomEffect effect;

    public SnowPreviewView(Context context) {
        super(context);
        effect = new SnowCustomEffect(0);
        effect.setPreview(true);
        effect.setZone(SnowCustomEffect.ZONE_HEADER);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, AndroidUtilities.dp(HEIGHT_DP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        effect.setThemeColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        effect.onDraw(this, canvas);
    }
}
