/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.tos;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * Settings of the ToS section.
 *
 * <p>Everything that affects what other people see about you is stored per account, so two
 * accounts can have different answers. Keys end with the account index; the defaults are the
 * ones a fresh install should have, not the ones the UI shows first.
 */
public final class TosConfig {

    private static final String PREFS_NAME = "tos_settings";

    private TosConfig() {
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static String key(String name, int account) {
        return name + "_" + account;
    }

    public static boolean getBoolean(String name, int account, boolean def) {
        try {
            return prefs().getBoolean(key(name, account), def);
        } catch (Throwable e) {
            return def;
        }
    }

    public static void setBoolean(String name, int account, boolean value) {
        try {
            prefs().edit().putBoolean(key(name, account), value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static int getInt(String name, int account, int def) {
        try {
            return prefs().getInt(key(name, account), def);
        } catch (Throwable e) {
            return def;
        }
    }

    public static void setInt(String name, int account, int value) {
        try {
            prefs().edit().putInt(key(name, account), value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static String getString(String name, int account, String def) {
        try {
            String value = prefs().getString(key(name, account), def);
            return value == null ? def : value;
        } catch (Throwable e) {
            return def;
        }
    }

    public static void setString(String name, int account, String value) {
        try {
            prefs().edit().putString(key(name, account), value).apply();
        } catch (Throwable ignored) {
        }
    }

    // Master switch. Turning it on or off also flips the five options below, so the counter in
    // the header always matches what is actually applied.
    public static boolean ghostEnabled(int account) {
        return getBoolean("ghost_master", account, false);
    }

    public static void setGhostEnabled(int account, boolean value) {
        setBoolean("ghost_master", account, value);
        if (!isGhostLocked(account, "online")) setBoolean("ghost_online", account, value);
        if (!isGhostLocked(account, "offline")) setBoolean("ghost_offline", account, value);
        if (!isGhostLocked(account, "typing")) setBoolean("ghost_typing", account, value);
        if (!isGhostLocked(account, "reading")) setBoolean("ghost_reading", account, value);
        if (!isGhostLocked(account, "stories")) setBoolean("ghost_stories", account, value);
    }

    /** A pinned option keeps its value when the master switch is flipped. */
    public static boolean isGhostLocked(int account, String option) {
        return getBoolean("ghost_lock_" + option, account, false);
    }

    public static void setGhostLocked(int account, String option, boolean value) {
        setBoolean("ghost_lock_" + option, account, value);
    }

    public static boolean ghostHideOnline(int account) {
        return getBoolean("ghost_online", account, true);
    }

    public static void setGhostHideOnline(int account, boolean value) {
        setBoolean("ghost_online", account, value);
    }

    public static boolean ghostImmediateOffline(int account) {
        return getBoolean("ghost_offline", account, true);
    }

    public static void setGhostImmediateOffline(int account, boolean value) {
        setBoolean("ghost_offline", account, value);
    }

    public static boolean ghostHideTyping(int account) {
        return getBoolean("ghost_typing", account, true);
    }

    public static void setGhostHideTyping(int account, boolean value) {
        setBoolean("ghost_typing", account, value);
    }

    public static boolean ghostHideReading(int account) {
        return getBoolean("ghost_reading", account, true);
    }

    public static void setGhostHideReading(int account, boolean value) {
        setBoolean("ghost_reading", account, value);
    }

    public static boolean ghostNoReadStories(int account) {
        return getBoolean("ghost_stories", account, true);
    }

    public static void setGhostNoReadStories(int account, boolean value) {
        setBoolean("ghost_stories", account, value);
    }

    public static int ghostOptionsCount(int account) {
        int count = 0;
        if (ghostHideOnline(account)) count++;
        if (ghostImmediateOffline(account)) count++;
        if (ghostHideTyping(account)) count++;
        if (ghostHideReading(account)) count++;
        if (ghostNoReadStories(account)) count++;
        return count;
    }

    public static boolean ghostAnyOption(int account) {
        return ghostOptionsCount(account) > 0;
    }

    public static boolean readOnInteract(int account) {
        return getBoolean("read_on_interact", account, false);
    }

    public static void setReadOnInteract(int account, boolean value) {
        setBoolean("read_on_interact", account, value);
    }

    public static boolean useSchedule(int account) {
        return getBoolean("use_schedule", account, false);
    }

    public static void setUseSchedule(int account, boolean value) {
        setBoolean("use_schedule", account, value);
    }

    /** 0 - never, 1 - always, 2 - only while ghost mode is on. */
    public static int sendSilence(int account) {
        return getInt("send_silence", account, 0);
    }

    public static void setSendSilence(int account, int value) {
        setInt("send_silence", account, value);
    }

    public static boolean ghostMenuButton(int account) {
        return getBoolean("ghost_menu", account, true);
    }

    public static void setGhostMenuButton(int account, boolean value) {
        setBoolean("ghost_menu", account, value);
    }
}
