package com.pitchcraft.coach;

import org.json.JSONObject;

/**
 * Client shaping for api/match-search-proxy.js (audit R-02: the Settings
 * proxy field was a dead end — nothing ever called the proxy). The proxy
 * holds provider keys server-side and answers {data: <upstream JSON>};
 * callers unwrap to the exact body the direct parsers already consume, so
 * FixtureSearch/YouTubeVideoSearch need no proxy-specific paths.
 * Network + bearer handling live in MatchSearchFetcher.fetchProxy
 * (HTTPS only, redirects refused, capped) — the token is never logged.
 */
final class MatchSearchProxy {
    private MatchSearchProxy() {}

    static String fixturesRequest(String provider, String date, String from, String to) {
        try {
            JSONObject body = new JSONObject();
            body.put("op", "fixtures");
            body.put("provider", provider);
            if (date != null && !date.isEmpty()) body.put("date", date);
            else {
                body.put("dateFrom", from == null ? "" : from);
                body.put("dateTo", to == null ? "" : to);
            }
            return body.toString();
        } catch (Exception e) {
            return null;
        }
    }

    static String youtubeSearchRequest(String query, int maxResults) {
        try {
            JSONObject body = new JSONObject();
            body.put("op", "youtube-search");
            body.put("q", query == null ? "" : query);
            body.put("maxResults", Math.max(1, Math.min(50, maxResults)));
            return body.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** {data: X} -> X as text; null on error/malformed (caller shows the
        same plain-words failure as a direct fetch failure). */
    static String unwrapData(String proxyBody) {
        if (proxyBody == null) return null;
        try {
            JSONObject root = new JSONObject(proxyBody);
            if (!root.has("data") || root.isNull("data")) return null;
            Object data = root.get("data");
            return data instanceof String ? (String) data : data.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
