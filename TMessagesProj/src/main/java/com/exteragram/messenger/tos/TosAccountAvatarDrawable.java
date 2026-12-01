/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.tos;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.AvatarDrawable;

/**
 * Round avatar of an account, sized for an action bar button.
 *
 * <p>The action bar only accepts a Drawable, so the photo is drawn through an ImageReceiver:
 * it loads the same cached avatar the drawer uses and falls back to the initials placeholder
 * until the photo arrives.
 */
public class TosAccountAvatarDrawable extends Drawable {

    private final ImageReceiver imageReceiver = new ImageReceiver();
    private final AvatarDrawable placeholder = new AvatarDrawable();

    public TosAccountAvatarDrawable() {
        imageReceiver.setInvalidateAll(true);
        imageReceiver.setDelegate((receiver, set, thumb, memCache) -> invalidateSelf());
    }

    /** Gives the receiver a view to report invalidations to. */
    public void bind(@Nullable View parent) {
        imageReceiver.setParentView(parent);
    }

    public void update(int account) {
        TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();
        imageReceiver.setCurrentAccount(account);
        if (user != null) {
            placeholder.setInfo(user);
            imageReceiver.setForUserOrChat(user, placeholder);
        } else {
            imageReceiver.setImageBitmap((Drawable) placeholder);
        }
    }

    @Override
    public void setBounds(int left, int top, int right, int bottom) {
        super.setBounds(left, top, right, bottom);
        imageReceiver.setImageCoords(left, top, right - left, bottom - top);
        imageReceiver.setRoundRadius((right - left) / 2);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        imageReceiver.draw(canvas);
    }

    @Override
    public void setAlpha(int alpha) {
        imageReceiver.setAlpha(alpha / 255f);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
