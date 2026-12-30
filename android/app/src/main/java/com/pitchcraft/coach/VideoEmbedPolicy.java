package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Decides whether a URL may load in the restricted official-embed WebView (AGENTS.md section 2, R11). Pure logic.
 *
 * <p>A URL is allowed only when it is https, has no user info, uses port 443 or no port, and its host is an
 * allowlisted host or a subdomain of one. An empty allowlist denies everything. The allowlist is owner-edited in
 * content/video-embed-hosts.json; a host is added only after its terms are checked.
 */
final class VideoEmbedPolicy {

    enum Verdict { ALLOW, DENY }

    /** The decision and the reason shown to the coach. */
    static final class Result {
        final Verdict verdict;
        final String reason;

        Result(Verdict verdict, String reason) {
            this.verdict = verdict;
            this.reason = reason;
        }

        boolean allowed() {
            return verdict == Verdict.ALLOW;
        }
    }

    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private VideoEmbedPolicy() {
    }

    /** Shape only: https, no user info, port 443 or none. Used for the link the coach opens outside the app. */
    static Result checkUrl(String url) {
        if (url == null) return deny("no link");
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (Exception e) {
            return deny("not a valid link");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) return deny("only https links are allowed");
        if (uri.getRawUserInfo() != null) return deny("user info is not allowed in a link");
        if (uri.getHost() == null) return deny("the link has no host");
        if (uri.getPort() != -1 && uri.getPort() != 443) return deny("only port 443 is allowed");
        return new Result(Verdict.ALLOW, "https link");
    }

    /** Full decision for the embed WebView: the shape rules, then the host allowlist. Hosts must be normalised. */
    static Result check(String url, Set<String> allowedHosts) {
        Result shape = checkUrl(url);
        if (!shape.allowed()) return shape;
        if (allowedHosts == null || allowedHosts.isEmpty()) return deny("no embed hosts are allowlisted");
        String host = URI.create(url.trim()).getHost().toLowerCase(Locale.ROOT);
        for (String allowed : allowedHosts) {
            if (host.equals(allowed) || host.endsWith("." + allowed)) {
                return new Result(Verdict.ALLOW, "host " + host + " is on the allowlist");
            }
        }
        return deny("host " + host + " is not on the allowlist");
    }

    /**
     * Official embed URL for a provider and video ID, or null when the provider has no known embed pattern.
     * The result still needs {@link #check} before it loads.
     */
    static String embedUrl(String providerId, String videoId, Map<String, String> providers) {
        if (providerId == null || videoId == null || providers == null) return null;
        String template = providers.get(providerId);
        if (template == null || !VIDEO_ID.matcher(videoId).matches()) return null;
        if (!template.contains("{id}")) return null;
        String url = template.replace("{id}", videoId);
        return checkUrl(url).allowed() ? url : null;
    }

    /**
     * Provider and video ID from an official YouTube or Vimeo page link, or null. Pure text matching; nothing is
     * fetched. Only the exact hosts of those sites count.
     */
    static String[] detectProvider(String pageUrl) {
        if (!checkUrl(pageUrl).allowed()) return null;
        URI uri = URI.create(pageUrl.trim());
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        String id = null;
        if (host.equals("youtu.be")) {
            id = path.startsWith("/") ? path.substring(1) : path;
            return VIDEO_ID.matcher(id).matches() ? new String[] {"youtube", id} : null;
        }
        if (host.equals("youtube.com") || host.equals("www.youtube.com") || host.equals("m.youtube.com")) {
            if (path.equals("/watch")) {
                for (String part : query.split("&")) {
                    if (part.startsWith("v=")) id = part.substring(2);
                }
            } else if (path.startsWith("/embed/") || path.startsWith("/shorts/")) {
                id = path.substring(path.indexOf('/', 1) + 1);
            }
            return id != null && VIDEO_ID.matcher(id).matches() ? new String[] {"youtube", id} : null;
        }
        if (host.equals("vimeo.com") || host.equals("www.vimeo.com")) {
            id = path.startsWith("/") ? path.substring(1) : path;
            return id.matches("[0-9]{1,12}") ? new String[] {"vimeo", id} : null;
        }
        return null;
    }

    /** Parses content/video-embed-hosts.json (the copy in assets). Hosts are lower-cased; bad entries are dropped. */
    static Set<String> parseHosts(String json) {
        Set<String> hosts = new HashSet<>();
        if (json == null) return hosts;
        try {
            JSONArray arr = new JSONObject(json).optJSONArray("hosts");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    String host = arr.optString(i, "").trim().toLowerCase(Locale.ROOT);
                    if (TrustedSources.isPlainDomain(host)) hosts.add(host);
                }
            }
        } catch (JSONException ignored) {
            // unreadable allowlist: nothing is allowed
        }
        return Collections.unmodifiableSet(hosts);
    }

    /** Parses content/video-providers.json (the copy in assets) into provider ID to embed template. */
    static Map<String, String> parseProviders(String json) {
        Map<String, String> providers = new HashMap<>();
        if (json == null) return providers;
        try {
            JSONArray arr = new JSONObject(json).optJSONArray("providers");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String id = o.optString("id", "").trim();
                    String template = o.optString("embedTemplate", "").trim();
                    if (!id.isEmpty() && !template.isEmpty()) providers.put(id, template);
                }
            }
        } catch (JSONException ignored) {
            // unreadable table: no provider has an embed
        }
        return Collections.unmodifiableMap(providers);
    }

    private static Result deny(String reason) {
        return new Result(Verdict.DENY, reason);
    }
}
