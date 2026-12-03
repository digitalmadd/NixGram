/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.utils.ui;

import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.os.Build;

import androidx.annotation.Nullable;

import com.exteragram.messenger.ExteraConfig;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.io.File;

/**
 * User supplied font file, or one of the fonts shipped with the app.
 *
 * <p>Loading happens from the UI thread and from background threads alike, so every entry
 * point is synchronized: without the lock a thread could read a half-loaded set of faces
 * while another one is reloading, and Typeface.Builder on a file that is being replaced is
 * a hard native crash.
 */
public class CustomFont {

    private static final String FILE_NAME = "custom_font.ttf";
    private static final String LEGACY_FILE_NAME = "custom_font";

    public static final String FONT_ID_SYSTEM = "system";
    public static final String FONT_ID_CUSTOM = "custom";
    public static final String FONT_ID_ROBOTO = "roboto";
    public static final String FONT_ID_INTER = "inter";
    public static final String FONT_ID_ONEST = "onest";
    public static final String FONT_ID_MANROPE = "manrope";
    public static final String FONT_ID_RUBIK = "rubik";
    public static final String FONT_ID_NUNITO = "nunito";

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
    private static volatile Boolean enabledCache;
    private static volatile Boolean boldSupported;
    private static volatile Boolean italicSupported;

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

    /**
     * Identifier of the font that should be applied, {@code system} when nothing is chosen.
     */
    public static String getFontId() {
        String id = ExteraConfig.getCustomFontId();
        if (id == null) {
            return FONT_ID_SYSTEM;
        }
        if (FONT_ID_SYSTEM.equals(id) || FONT_ID_ROBOTO.equals(id) || FONT_ID_INTER.equals(id)
                || FONT_ID_ONEST.equals(id) || FONT_ID_MANROPE.equals(id) || FONT_ID_RUBIK.equals(id)
                || FONT_ID_NUNITO.equals(id) || FONT_ID_CUSTOM.equals(id)) {
            return id;
        }
        return FONT_ID_SYSTEM;
    }

    /**
     * Identifier that is actually applied: a saved custom font with no file left falls back to
     * the system font.
     */
    public static String getEffectiveFontId() {
        String id = getFontId();
        if (FONT_ID_CUSTOM.equals(id) && !hasFont()) {
            return FONT_ID_SYSTEM;
        }
        return id;
    }

    public static boolean isEnabled() {
        synchronized (lock) {
            if (enabledCache == null) {
                enabledCache = !FONT_ID_SYSTEM.equals(getEffectiveFontId());
                if (enabledCache) {
                    ensureLoadedLocked();
                }
            }
            return enabledCache;
        }
    }

    public static String getFontName() {
        String id = getEffectiveFontId();
        if (FONT_ID_CUSTOM.equals(id)) {
            String name = getCustomFontName();
            return name.isEmpty() ? LocaleController.getString(R.string.CustomFont) : name;
        }
        return getFontNameForId(id);
    }

    /**
     * Display name of the saved custom font, no matter which font is applied right now.
     * Empty when no name was stored.
     */
    public static String getCustomFontName() {
        try {
            String name = ExteraConfig.getCustomFontName();
            if (name == null) {
                return "";
            }
            int dot = name.lastIndexOf('.');
            return dot > 0 ? name.substring(0, dot) : name;
        } catch (Throwable e) {
            return "";
        }
    }

    /** Localized display name of a built-in font. */
    public static String getFontNameForId(String id) {
        String name;
        if (FONT_ID_ROBOTO.equals(id)) {
            name = LocaleController.getString(R.string.FontRoboto);
        } else if (FONT_ID_INTER.equals(id)) {
            name = LocaleController.getString(R.string.FontInter);
        } else if (FONT_ID_ONEST.equals(id)) {
            name = LocaleController.getString(R.string.FontOnest);
        } else if (FONT_ID_MANROPE.equals(id)) {
            name = LocaleController.getString(R.string.FontManrope);
        } else if (FONT_ID_RUBIK.equals(id)) {
            name = LocaleController.getString(R.string.FontRubik);
        } else if (FONT_ID_NUNITO.equals(id)) {
            name = LocaleController.getString(R.string.FontNunito);
        } else {
            name = LocaleController.getString(R.string.FontSystem);
        }
        return name;
    }

    private static void ensureLoadedLocked() {
        if (regular != null) {
            return;
        }
        final String id = getEffectiveFontId();
        if (FONT_ID_ROBOTO.equals(id)) {
            regular = loadRobotoFace(false, false);
            bold = loadRobotoFace(true, false);
            italic = loadRobotoFace(false, true);
            boldItalic = loadRobotoFace(true, true);
        } else if (FONT_ID_INTER.equals(id)) {
            regular = loadVariableFace("fonts/Inter.ttf", 400, false);
            bold = loadVariableFace("fonts/Inter.ttf", 700, false);
            italic = loadVariableFace("fonts/Inter-Italic.ttf", 400, true);
            boldItalic = loadVariableFace("fonts/Inter-Italic.ttf", 700, true);
        } else if (FONT_ID_ONEST.equals(id)) {
            regular = loadVariableFace("fonts/Onest.ttf", 400, false);
            bold = loadVariableFace("fonts/Onest.ttf", 700, false);
            italic = loadVariableFace("fonts/Onest.ttf", 400, true);
            boldItalic = loadVariableFace("fonts/Onest.ttf", 700, true);
        } else if (FONT_ID_MANROPE.equals(id)) {
            regular = loadVariableFace("fonts/Manrope.ttf", 400, false);
            bold = loadVariableFace("fonts/Manrope.ttf", 700, false);
            italic = loadVariableFace("fonts/Manrope.ttf", 400, true);
            boldItalic = loadVariableFace("fonts/Manrope.ttf", 700, true);
        } else if (FONT_ID_RUBIK.equals(id)) {
            regular = loadVariableFace("fonts/Rubik.ttf", 400, false);
            bold = loadVariableFace("fonts/Rubik.ttf", 700, false);
            italic = loadVariableFace("fonts/Rubik-Italic.ttf", 400, true);
            boldItalic = loadVariableFace("fonts/Rubik-Italic.ttf", 700, true);
        } else if (FONT_ID_NUNITO.equals(id)) {
            regular = loadVariableFace("fonts/Nunito.ttf", 400, false);
            bold = loadVariableFace("fonts/Nunito.ttf", 700, false);
            italic = loadVariableFace("fonts/Nunito-Italic.ttf", 400, true);
            boldItalic = loadVariableFace("fonts/Nunito-Italic.ttf", 700, true);
        } else if (FONT_ID_CUSTOM.equals(id)) {
            File file = getFontFile();
            if (file == null || !file.exists() || file.length() <= 0) {
                enabledCache = Boolean.FALSE;
                return;
            }
            regular = load(0, false);
            bold = load(600, false);
            italic = load(0, true);
            boldItalic = load(600, true);
        } else {
            enabledCache = Boolean.FALSE;
            return;
        }
        if (regular == null) {
            enabledCache = Boolean.FALSE;
            return;
        }
    }

    private static Typeface loadRobotoFace(boolean bold, boolean useItalic) {
        try {
            AssetManager assets = ApplicationLoader.applicationContext.getAssets();
            Typeface.Builder builder = new Typeface.Builder(assets, bold ? "fonts/rmedium.ttf" : "fonts/rregular.ttf");
            builder.setWeight(bold ? 700 : 400);
            if (useItalic) {
                builder.setItalic(true);
            }
            Typeface result = builder.build();
            if (useItalic) {
                Typeface.Builder regularItalicBuilder = new Typeface.Builder(assets, "fonts/ritalic.ttf");
                regularItalicBuilder.setWeight(400);
                regularItalicBuilder.setItalic(true);
                italic = regularItalicBuilder.build();
                if (bold) {
                    Typeface.Builder boldItalicBuilder = new Typeface.Builder(assets, "fonts/rmediumitalic.ttf");
                    boldItalicBuilder.setWeight(700);
                    boldItalicBuilder.setItalic(true);
                    boldItalic = boldItalicBuilder.build();
                }
            }
            return result;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private static Typeface loadVariableFace(String assetPath, int weight, boolean italic) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AssetManager assets = ApplicationLoader.applicationContext.getAssets();
                Typeface.Builder builder = new Typeface.Builder(assets, assetPath);
                builder.setWeight(weight);
                builder.setFontVariationSettings("'wght' " + weight);
                if (italic) {
                    builder.setItalic(true);
                }
                return builder.build();
            }
            Typeface base = Typeface.createFromAsset(ApplicationLoader.applicationContext.getAssets(), assetPath);
            return Typeface.create(base, weight, italic);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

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
