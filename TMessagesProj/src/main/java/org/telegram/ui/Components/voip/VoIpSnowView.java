package org.telegram.ui.Components.voip;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import com.exteragram.messenger.ExteraConfig;

import org.telegram.messenger.LiteMode;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.SnowCustomEffect;
import org.telegram.ui.Components.SnowflakesEffect;

public class VoIpSnowView extends View {
    private SnowflakesEffect snowflakesEffect;
    private boolean isPaused;

    public VoIpSnowView(Context context) {
        super(context);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isPaused || !LiteMode.isEnabled(LiteMode.FLAG_CALLS_ANIMATIONS)) {
            return;
        }
        final boolean winter = Theme.getEventType() == 0 || ExteraConfig.getForceSnow();
        if (snowflakesEffect == null) {
            if (!winter) {
                return;
            }
            snowflakesEffect = new SnowflakesEffect(0);
            snowflakesEffect.setSnowZone(SnowCustomEffect.ZONE_CALL);
        }
        if (winter) {
            snowflakesEffect.onDraw(this, canvas);
        }
    }

    public void setState(boolean isPaused) {
        this.isPaused = isPaused;
        invalidate();
    }
}
