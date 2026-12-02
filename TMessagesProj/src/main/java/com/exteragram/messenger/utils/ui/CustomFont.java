/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.utils.ui;

import android.graphics.Typeface;
import android.os.Build;

import androidx.annotation.Nullable;

import com.exteragram.messenger.ExteraConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.File;

/**
 * User supplied font file.
 *
 * <p>Loading happens from the UI thread and from background threads alike, so every entry
 * point is synchronized: without the lock a thread could read a half-loaded set of faces
 * while another one is reloading, and Typeface.Builder on a file that is being replaced is
 * a hard native crash.
 */
public class CustomFont {

    private static final String FILE_NAME = "custom_font.ttf";
    private static final String LEGACY_FILE_NAME = "custom_font";

    private static final Object lock = new Object();

    private static Typeface regular;
    private static Typeface bold;
    private static Typeface italic;
    private static Typeface boldItalic;
    private static volatile boolean ready;
    private static volatile Typeface vRegular;
    private static volatile Typeface vBold;
    private static volatile Typeface vItalic;
    private static volatile Typeface vBoldItalic;
    private static volatile boolean vRealBold;
    private static volatile boolean vRealItalic;
    private static Boolean enabledCache;
    private static Boolean boldSupported;
    private static Boolean italicSupported;

    @Nullable
    public static File getFontFile() {
        try {
            if (ApplicationLoader.applicationContext == null) {
                return null;
            }
            File dir = ApplicationLoader.applicationContext.getFilesDir();
            File file = new File(dir, FILE_NAME);
            File legacy = new File(dir, LEGACY_FILE_NAME);
            if (legacy.exists() && !file.exists()) {
                legacy.renameTo(file);
            }
            return file;
        } catch (Throwable e) {
            return null;
        }
    }

    public static boolean hasFont() {
        File file = getFontFile();
        return file != null && file.exists() && file.length() > 0;
    }

    public static boolean isEnabled() {
        synchronized (lock) {
            if (enabledCache == null) {
                try {
                    enabledCache = ExteraConfig.getCustomFontEnabled() && hasFont();
                } catch (Throwable e) {
                    enabledCache = Boolean.FALSE;
                }
            }
            return enabledCache;
        }
    }

    public static String getFontName() {
        try {
            String name = ExteraConfig.getCustomFontName();
            return name == null ? "" : name;
        } catch (Throwable e) {
            return "";
        }
    }

    private static void ensureLoadedLocked() {
        if (regular != null) {
            return;
        }
        regular = load(0, false);
        if (regular == null) {
            enabledCache = Boolean.FALSE;
            return;
        }
        bold = load(600, false);
        italic = load(0, true);
        boldItalic = load(600, true);
    }

    @Nullable
    private static Typeface load(int weight, boolean isItalic) {
        File file = getFontFile();
        if (file == null || !file.exists() || file.length() <= 0) {
            return null;
        }
        try {
            Typeface base;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Typeface.Builder builder = new Typeface.Builder(file);
                if (weight > 0) {
                    builder.setWeight(weight);
                }
                if (isItalic) {
                    builder.setItalic(true);
                }
                base = builder.build();
            } else {
                base = Typeface.createFromFile(file);
            }
            if (base == null) {
                return null;
            }
            if (weight == 0 && !isItalic) {
                return base;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return Typeface.create(base, weight == 0 ? 400 : weight, isItalic);
            }
            return Typeface.create(base, isItalic ? Typeface.BOLD_ITALIC : Typeface.BOLD);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private static int stamp;

    /** Changes whenever the applied font set changes, so callers can skip repeated work. */
    public static int getStamp() {
        return stamp;
    }

    /** Publishes the loaded faces for the lock-free readers. */
    private static void publishLocked() {
        vRegular = regular;
        vBold = bold;
        vItalic = italic;
        vBoldItalic = boldItalic;
        if (boldSupported != null) {
            vRealBold = boldSupported;
        }
        if (italicSupported != null) {
            vRealItalic = italicSupported;
        }
        ready = regular != null;
    }

    @Nullable
    public static Typeface getTypeface(boolean wantBold, boolean wantItalic) {
        if (ready) {
            // Hot path: called from draw code on every frame, must not take the lock.
            if (wantBold && wantItalic && vBoldItalic != null) {
                return vBoldItalic;
            }
            if (wantBold) {
                return vBold != null ? vBold : vRegular;
            }
            if (wantItalic) {
                return vItalic != null ? vItalic : vRegular;
            }
            return vRegular;
        }
        synchronized (lock) {
            if (!isEnabled()) {
                return null;
            }
            ensureLoadedLocked();
            publishLocked();
            if (regular == null) {
                return null;
            }
            if (wantBold && wantItalic && boldItalic != null) {
                return boldItalic;
            }
            if (wantBold) {
                return bold != null ? bold : regular;
            }
            if (wantItalic) {
                return italic != null ? italic : regular;
            }
            return regular;
        }
    }

    @Nullable
    public static Typeface getRegular() {
        return getTypeface(false, false);
    }

    public static boolean hasRealBold() {
        if (boldSupported != null) {
            return boldSupported;
        }
        synchronized (lock) {
            if (!isEnabled()) {
                return true;
            }
            ensureLoadedLocked();
            if (boldSupported == null) {
                boldSupported = bold != null && regular != null
                        && FontUtils.rendersDifferently(regular, bold);
                publishLocked();
            }
            return boldSupported;
        }
    }

    public static boolean hasRealItalic() {
        if (italicSupported != null) {
            return italicSupported;
        }
        synchronized (lock) {
            if (!isEnabled()) {
                return true;
            }
            ensureLoadedLocked();
            if (italicSupported == null) {
                italicSupported = italic != null && regular != null
                        && FontUtils.rendersDifferently(regular, italic);
                publishLocked();
            }
            return italicSupported;
        }
    }

    public static boolean isPathBold(String assetPath) {
        if (assetPath == null) {
            return false;
        }
        String path = assetPath.toLowerCase();
        return path.contains("medium") || path.contains("bold") || path.contains("extrabold");
    }

    public static boolean isPathItalic(String assetPath) {
        return assetPath != null && assetPath.toLowerCase().contains("italic");
    }

    public static boolean isPathMono(String assetPath) {
        return assetPath != null && assetPath.toLowerCase().contains("mono");
    }

    @Nullable
    public static Typeface forAssetPath(String assetPath) {
        if (isPathMono(assetPath)) {
            return null;
        }
        return getTypeface(isPathBold(assetPath), isPathItalic(assetPath));
    }

    /**
     * Maps the typeface a view already has to the user font, keeping its weight.
     *
     * @return the replacement, or null when the view should keep what it has.
     */
    @Nullable
    public static Typeface resolve(@Nullable Typeface current) {
        if (!isEnabled() || (current != null && current.equals(Typeface.MONOSPACE))) {
            return null;
        }
        boolean bold = false;
        boolean italic = false;
        Typeface customBold = getTypeface(true, false);
        Typeface customRegular = getRegular();
        if (current != null && customBold != null && current.equals(customBold)) {
            return null;
        }
        if (current != null && customRegular != null && current.equals(customRegular)) {
            return null;
        }
        if (current != null && current.equals(AndroidUtilities.bundledBold())) {
            bold = true;
        } else if (current != null && !current.equals(Typeface.DEFAULT) && !current.equals(Typeface.SANS_SERIF)) {
            int style = current.getStyle();
            bold = style == Typeface.BOLD || style == Typeface.BOLD_ITALIC;
            italic = style == Typeface.ITALIC || style == Typeface.BOLD_ITALIC;
        }
        return getTypeface(bold, italic);
    }

    public static boolean shouldFakeBold(@Nullable Typeface applied) {
        if (applied == null) {
            return false;
        }
        Typeface customBold = getTypeface(true, false);
        return customBold != null && customBold.equals(applied) && !hasRealBold();
    }

    public static boolean isUsableFile(File file) {
        try {
            if (file == null || !file.exists() || file.length() <= 0) {
                return false;
            }
            Typeface typeface;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                typeface = new Typeface.Builder(file).build();
            } else {
                typeface = Typeface.createFromFile(file);
            }
            return typeface != null;
        } catch (Throwable e) {
            return false;
        }
    }

    public static void invalidate() {
        synchronized (lock) {
            enabledCache = null;
            clearTypefacesLocked();
        }
    }

    private static void clearTypefacesLocked() {
        stamp++;
        ready = false;
        vRegular = null;
        vBold = null;
        vItalic = null;
        vBoldItalic = null;
        vRealBold = false;
        vRealItalic = false;
        regular = null;
        bold = null;
        italic = null;
        boldItalic = null;
        boldSupported = null;
        italicSupported = null;
    }

    /** Drops every cached typeface so the client picks the new one up. */
    public static void reload() {
        synchronized (lock) {
            enabledCache = null;
            clearTypefacesLocked();
        }
        AndroidUtilities.clearTypefaceCache();
    }
}
