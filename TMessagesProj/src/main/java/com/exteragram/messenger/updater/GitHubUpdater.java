/*
 * This is the source code of SnowGram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright SnowGram, 2026.
 */

package com.exteragram.messenger.updater;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Checks the latest GitHub release of the project. The exteraGram builds publish
 * their updates as messages in a Telegram channel; a fork that ships through
 * GitHub Releases has no such channel, so the release feed is the source of truth.
 */
public class GitHubUpdater {

    public static final String REPO = "digitalmadd/SnowGram";
    public static final String LATEST_RELEASE_API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 15000;

    public static class Release {
        public String tagName;
        public String name;
        public String body;
        public String pageUrl;
        public String apkUrl;
        public long apkSize;
    }

    public interface Callback {
        void onResult(Release release, String error);
    }

    public static void check(Callback callback) {
        Utilities.globalQueue.postRunnable(() -> {
            try {
                callback.onResult(parseRelease(fetch(LATEST_RELEASE_API)), null);
            } catch (Exception e) {
                FileLog.e(e);
                callback.onResult(null, e.getMessage() == null ? "NO_RELEASE" : e.getMessage());
            }
        });
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(READ_TIMEOUT);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("User-Agent", "SnowGram-Updater");
        try {
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("HTTP " + code);
            }
            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                StringBuilder builder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line).append('\n');
                }
                return builder.toString();
            }
        } finally {
            connection.disconnect();
        }
    }

    private static Release parseRelease(String json) throws Exception {
        JSONObject object = new JSONObject(json);
        Release release = new Release();
        release.tagName = object.optString("tag_name", "");
        release.name = object.optString("name", "");
        release.body = object.optString("body", "");
        release.pageUrl = object.optString("html_url", RELEASES_PAGE);
        JSONArray assets = object.optJSONArray("assets");
        if (assets != null) {
            JSONObject best = null;
            int bestScore = -1;
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) {
                    continue;
                }
                String name = asset.optString("name", "").toLowerCase();
                if (!name.endsWith(".apk")) {
                    continue;
                }
                int score = 0;
                if (name.contains("arm64")) {
                    score += 2;
                }
                if (name.contains("full")) {
                    score += 1;
                }
                if (score > bestScore) {
                    bestScore = score;
                    best = asset;
                }
            }
            if (best != null) {
                fillAsset(release, best);
            }
        }
        if (release.tagName.isEmpty()) {
            throw new IllegalStateException("NO_TAG");
        }
        return release;
    }

    private static void fillAsset(Release release, JSONObject asset) {
        release.apkUrl = asset.optString("browser_download_url", null);
        release.apkSize = asset.optLong("size", 0);
    }

    /**
     * Compares two dotted version strings. The tag may carry a "v" prefix and a
     * suffix such as "-beta"; only the leading numeric parts are compared.
     */
    public static int compareVersions(String left, String right) {
        int[] a = parseVersion(left);
        int[] b = parseVersion(right);
        int count = Math.max(a.length, b.length);
        for (int i = 0; i < count; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return x < y ? -1 : 1;
            }
        }
        return 0;
    }

    private static int[] parseVersion(String version) {
        if (version == null) {
            return new int[0];
        }
        String trimmed = version.trim();
        int start = 0;
        while (start < trimmed.length() && !Character.isDigit(trimmed.charAt(start))) {
            start++;
        }
        int end = start;
        while (end < trimmed.length() && (Character.isDigit(trimmed.charAt(end)) || trimmed.charAt(end) == '.')) {
            end++;
        }
        if (start == end) {
            return new int[0];
        }
        String[] parts = trimmed.substring(start, end).split("\\.");
        int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                result[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                result[i] = 0;
            }
        }
        return result;
    }

    public static boolean isNewer(Release release) {
        return release != null && compareVersions(release.tagName, BuildVars.BUILD_VERSION_STRING) > 0;
    }
}
