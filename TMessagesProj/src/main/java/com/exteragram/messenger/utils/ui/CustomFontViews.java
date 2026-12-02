/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.utils.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.Nullable;

import org.telegram.messenger.FileLog;

/**
 * Applies the user font to views that never asked for one explicitly.
 *
 * <p>This runs on every screen resume, so it must stay cheap and must not leave anything
 * behind on the views: no attach listeners, no hierarchy listeners, no tags. Earlier versions
 * added a listener per text view and the listeners re-registered themselves on attach, which
 * grew without bound and eventually froze the app when navigating between chats and settings.
 */
public class CustomFontViews {

    /** Guards against re-entering the tree walk from our own setTypeface calls. */
    private static boolean applying;

    public static void applyToTree(View root) {
        if (root == null || applying || !CustomFont.isEnabled()) {
            return;
        }
        applying = true;
        try {
            walk(root);
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            applying = false;
        }
    }

    private static void walk(View view) {
        if (view == null) {
            return;
        }
        applyToOne(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            final int count = group.getChildCount();
            for (int i = 0; i < count; i++) {
                walk(group.getChildAt(i));
            }
        }
    }

    private static void applyToOne(View view) {
        if (view instanceof TextView) {
            applyToTextView((TextView) view);
        } else if (view instanceof org.telegram.ui.ActionBar.SimpleTextView) {
            org.telegram.ui.ActionBar.SimpleTextView textView = (org.telegram.ui.ActionBar.SimpleTextView) view;
            if (textView.getTextPaint() == null) {
                return;
            }
            Typeface current = textView.getTextPaint().getTypeface();
            Typeface desired = CustomFont.resolve(current);
            if (desired != null && !desired.equals(current)) {
                textView.setTypeface(desired);
                textView.getTextPaint().setFakeBoldText(CustomFont.shouldFakeBold(desired));
                textView.invalidate();
            }
        }
    }

    private static void applyToTextView(TextView textView) {
        try {
            Typeface current = textView.getTypeface();
            Typeface desired = CustomFont.resolve(current);
            if (desired == null || desired.equals(current)) {
                return;
            }
            textView.setTypeface(desired);
            textView.getPaint().setFakeBoldText(CustomFont.shouldFakeBold(desired));
            textView.invalidate();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public static void install(Activity activity) {
        if (activity == null || !CustomFont.isEnabled()) {
            return;
        }
        View content = activity.findViewById(android.R.id.content);
        if (content != null) {
            applyToTree(content);
        }
    }

    /** Re-applies the font across the interface after the setting changed. */
    public static void refreshAll(Activity activity) {
        install(activity);
    }

    /** Kept for callers that pass a plain text value. */
    public static boolean isEmpty(CharSequence text) {
        return TextUtils.isEmpty(text);
    }
}
