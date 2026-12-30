package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The allowlist of trusted official sources (AGENTS.md section 3, 2026-12-16). Pure logic, no Android.
 *
 * <p>A URL is fetched only when it is https, has no user info or explicit port, and its host is an
 * allowlisted domain or a subdomain of one. IP addresses and localhost never match. Unlisted domains
 * are never fetched, so they cannot reach a session.
 */
final class TrustedSources {

    /** One allowlisted domain with its display name. */
    static final class Source {
        final String domain;
        final String name;

        Source(String domain, String name) {
            this.domain = domain;
            this.name = name;
        }
    }

    private final List<Source> sources;

    private TrustedSources(List<Source> sources) {
        this.sources = Collections.unmodifiableList(sources);
    }

    /** Parses content/trusted-sources.json (the copy in assets). Malformed entries are dropped. */
    static TrustedSources parse(String json) {
        List<Source> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONObject(json).optJSONArray("sources");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String domain = o.optString("domain", "").trim().toLowerCase(Locale.ROOT);
                    if (isPlainDomain(domain)) out.add(new Source(domain, o.optString("name", domain)));
                }
            }
        } catch (JSONException ignored) {
            // unreadable allowlist: nothing is trusted
        }
        return new TrustedSources(out);
    }

    List<Source> sources() {
        return sources;
    }

    /** True when the URL may be fetched: https, no user info, default port, allowlisted host. */
    boolean allows(String url) {
        return matchedDomain(url) != null;
    }

    /** The allowlisted domain the URL belongs to, or null. */
    String matchedDomain(String url) {
        if (url == null) return null;
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (Exception e) {
            return null;
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) return null;
        if (uri.getRawUserInfo() != null || uri.getPort() != -1) return null;
        String host = uri.getHost();
        if (host == null) return null;
        host = host.toLowerCase(Locale.ROOT);
        for (Source s : sources) {
            if (host.equals(s.domain) || host.endsWith("." + s.domain)) return s.domain;
        }
        return null;
    }

    /** A plain registrable domain: letters, digits, dots and hyphens; at least one dot; no IP literal. */
    static boolean isPlainDomain(String domain) {
        if (domain == null || domain.isEmpty() || domain.length() > 253) return false;
        if (!domain.contains(".") || domain.startsWith(".") || domain.endsWith(".")) return false;
        for (int i = 0; i < domain.length(); i++) {
            char c = domain.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-';
            if (!ok) return false;
        }
        return true;
    }
}
