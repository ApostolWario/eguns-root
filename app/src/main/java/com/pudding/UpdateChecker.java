package com.pudding;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Checks GitHub releases for newer versions of eGUNS root (including pre-releases).
 */
public final class UpdateChecker {

    public static final String RELEASES_PAGE_URL =
            "https://github.com/ApostolWario/eguns-root/releases";
    private static final String RELEASES_API_URL =
            "https://api.github.com/repos/ApostolWario/eguns-root/releases?per_page=10";

    public static final class ReleaseInfo {
        public final String tagName;
        public final String version;
        public final String htmlUrl;
        public final String apkUrl;
        public final String notes;
        public final boolean prerelease;
        public final boolean isNewer;

        ReleaseInfo(String tagName, String version, String htmlUrl, String apkUrl,
                    String notes, boolean prerelease, boolean isNewer) {
            this.tagName = tagName;
            this.version = version;
            this.htmlUrl = htmlUrl;
            this.apkUrl = apkUrl;
            this.notes = notes;
            this.prerelease = prerelease;
            this.isNewer = isNewer;
        }
    }

    private UpdateChecker() {
    }

    public static ReleaseInfo checkLatest(String currentVersion) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(RELEASES_API_URL).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10_000);
        conn.setReadTimeout(10_000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "eGUNS-root/" + currentVersion);
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new Exception("GitHub API returned HTTP " + code);
            }
            String body = readStream(conn.getInputStream());
            JSONArray arr = new JSONArray(body);

            ReleaseInfo best = null;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject rel = arr.optJSONObject(i);
                if (rel == null || rel.optBoolean("draft", false)) {
                    continue;
                }
                String tag = rel.optString("tag_name", "").trim();
                if (tag.isEmpty()) {
                    continue;
                }
                String ver = normalizeVersion(tag);
                String html = rel.optString("html_url", RELEASES_PAGE_URL);
                String notes = rel.optString("body", "").trim();
                boolean pre = rel.optBoolean("prerelease", false);
                String apkUrl = findApkUrl(rel.optJSONArray("assets"));

                ReleaseInfo cand = new ReleaseInfo(
                        tag, ver, html, apkUrl, notes, pre,
                        compareVersions(ver, currentVersion) > 0);
                if (best == null || compareVersions(cand.version, best.version) > 0) {
                    best = cand;
                }
            }
            if (best == null) {
                throw new Exception("No published releases found on GitHub.");
            }
            return best;
        } finally {
            conn.disconnect();
        }
    }

    private static String findApkUrl(JSONArray assets) {
        if (assets == null) {
            return null;
        }
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) {
                continue;
            }
            String name = asset.optString("name", "").toLowerCase(Locale.ROOT);
            String url = asset.optString("browser_download_url", "").trim();
            if (name.endsWith(".apk") && !url.isEmpty()) {
                return url;
            }
        }
        return null;
    }

    private static String readStream(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    static String normalizeVersion(String raw) {
        if (raw == null) {
            return "0.0.0";
        }
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        return s;
    }

    /**
     * Compares semver-like versions (e.g. 1.0.3-beta > 1.0.2-beta; 1.0.2 > 1.0.2-beta).
     */
    static int compareVersions(String aRaw, String bRaw) {
        String a = normalizeVersion(aRaw);
        String b = normalizeVersion(bRaw);
        String[] aParts = a.split("-", 2);
        String[] bParts = b.split("-", 2);

        String[] aNums = aParts[0].split("\\.");
        String[] bNums = bParts[0].split("\\.");
        int len = Math.max(aNums.length, bNums.length);
        for (int i = 0; i < len; i++) {
            int ai = i < aNums.length ? parseLeadingInt(aNums[i]) : 0;
            int bi = i < bNums.length ? parseLeadingInt(bNums[i]) : 0;
            if (ai != bi) {
                return Integer.compare(ai, bi);
            }
        }
        boolean aPre = aParts.length > 1 && !aParts[1].isEmpty();
        boolean bPre = bParts.length > 1 && !bParts[1].isEmpty();
        if (!aPre && bPre) {
            return 1;
        }
        if (aPre && !bPre) {
            return -1;
        }
        if (aPre && bPre) {
            return aParts[1].compareToIgnoreCase(bParts[1]);
        }
        return 0;
    }

    private static int parseLeadingInt(String s) {
        int val = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                val = val * 10 + (c - '0');
            } else {
                break;
            }
        }
        return val;
    }
}
