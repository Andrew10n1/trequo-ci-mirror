package com.pitchcraft.coach;

import android.os.Bundle;
import android.text.InputType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Per-route scroll/selection/draft/playback snapshots for the redesign.
 * Outgoing route state is recorded before a page swap and restored after the
 * render, so Back returns the exact card, scroll offset, selection, playback
 * position and unsaved draft. Backed by instance state (Bundle) plus this
 * in-memory map; existing preference keys are never renamed or removed.
 *
 * <p>Two owners, deliberately separate: {@link PilotWiring} keeps the Learn
 * cover-strip snapshot (cover index/scroll/track) in its own store, while
 * {@link MainActivity} keeps the generic snapshot for every other route —
 * page scroll plus the text of identified draft fields already on screen.
 * Generic snapshots never invent persistence for picked/imported objects or
 * network lists: a field that cannot be identified stably across renders,
 * and any credential-shaped field, is simply not captured.
 */
final class RouteStateStore {
    // Insertion-ordered so writeTo can keep the most recently captured
    // routes when the Bundle budget forces a choice.
    private final Map<String, Bundle> byRoute = new LinkedHashMap<>();

    void save(String route, Bundle state) {
        if (route == null) return;
        if (state == null) byRoute.remove(route);
        else byRoute.put(route, new Bundle(state));
    }

    Bundle restore(String route) {
        Bundle b = route == null ? null : byRoute.get(route);
        return b == null ? null : new Bundle(b);
    }

    boolean has(String route) { return route != null && byRoute.containsKey(route); }
    void clear(String route) { if (route != null) byRoute.remove(route); }

    private static final String K_PREFIX = "routeState.";

    /** Total draft chars written to instance state across all routes.
        Each route alone may hold MAX_DRAFTS x MAX_DRAFT_CHARS chars;
        writing every visited route unbounded can exceed the ~1 MB
        Binder transaction limit and crash on backgrounding
        (TransactionTooLargeException). Newest routes win. */
    static final int MAX_TOTAL_DRAFT_CHARS = 120_000;

    void writeTo(Bundle out) {
        if (out == null) return;
        List<Map.Entry<String, Bundle>> entries =
                new ArrayList<>(byRoute.entrySet());
        int budget = MAX_TOTAL_DRAFT_CHARS;
        // Walk newest-first, marking what fits; write in route order.
        java.util.Set<String> keep = new java.util.HashSet<>();
        for (int i = entries.size() - 1; i >= 0; i--) {
            int cost = draftChars(entries.get(i).getValue());
            if (cost <= budget) {
                keep.add(entries.get(i).getKey());
                budget -= cost;
            }
        }
        for (Map.Entry<String, Bundle> e : entries) {
            if (keep.contains(e.getKey())) {
                out.putBundle(K_PREFIX + e.getKey(), new Bundle(e.getValue()));
            }
        }
    }

    private static int draftChars(Bundle snapshot) {
        if (snapshot == null) return 0;
        ArrayList<String> values = snapshot.getStringArrayList(K_DRAFT_VALUES);
        if (values == null) return 0;
        int total = 0;
        for (String v : values) if (v != null) total += v.length();
        return total;
    }

    void readFrom(Bundle in) {
        if (in == null) return;
        for (String key : in.keySet()) {
            if (key.startsWith(K_PREFIX)) {
                Bundle b = in.getBundle(key);
                if (b != null) byRoute.put(key.substring(K_PREFIX.length()), new Bundle(b));
            }
        }
    }

    // ---- Generic route snapshot: scroll + identified draft fields ----

    private static final String K_SCROLL_Y = "generic.scrollY";
    private static final String K_RAIL_KEYS = "generic.railKeys";
    private static final String K_RAIL_X = "generic.railX";
    private static final String K_DRAFT_KEYS = "generic.draftKeys";
    private static final String K_DRAFT_VALUES = "generic.draftValues";
    /** Bounds so a snapshot can never bloat the instance-state Bundle. */
    static final int MAX_DRAFTS = 40;
    static final int MAX_DRAFT_CHARS = 8_000;
    static final int MAX_SCROLL_Y = 10_000_000;

    /**
     * Routes the generic snapshot covers. Learn and lesson own richer
     * mechanisms (PilotWiring cover strip, lesson surface/quiz state) and a
     * second scroll restore would fight them; Settings carries a section
     * sub-state the snapshot does not hold, so restoring across sections
     * could land a draft or scroll offset on the wrong sub-page. Every
     * other route — home, study, create, coach, notebook, players, search,
     * review, session, board, djugend, matchvideo, … — is generic.
     */
    static boolean isGenericRoute(String route) {
        if (route == null || route.isEmpty()) return false;
        return !"learn".equals(route) && !"lesson".equals(route)
                && !"settings".equals(route);
    }

    /**
     * Restore only when the coach is coming back — System/in-app Back, or a
     * recreate restoring the page they were on. A fresh forward entry
     * starts at the top with the render's own field values, so a draft the
     * coach saved and cleared is never resurrected by a tab tap.
     */
    static boolean shouldRestore(String route, boolean navigatingBack,
                                 boolean restoringRecreate, boolean entering) {
        return entering && (navigatingBack || restoringRecreate)
                && isGenericRoute(route);
    }

    /**
     * Credential-shaped fields are never captured, in memory or in the
     * instance-state Bundle: password input variations, and fields whose
     * hint or content description names a token/secret/key. The Coach K
     * token field is the live example.
     */
    static boolean isSensitiveField(int inputType, CharSequence hint,
                                    CharSequence contentDescription) {
        int inputClass = inputType & InputType.TYPE_MASK_CLASS;
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        if (inputClass == InputType.TYPE_CLASS_TEXT
                && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                        || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            return true;
        }
        if (inputClass == InputType.TYPE_CLASS_NUMBER
                && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return true;
        }
        String label = ((hint == null ? "" : hint.toString()) + " "
                + (contentDescription == null ? "" : contentDescription.toString()))
                .toLowerCase(Locale.ROOT);
        return label.contains("password") || label.contains("passwort")
                || label.contains("token") || label.contains("secret")
                || label.contains("api key") || label.contains("api-key")
                || label.contains("apikey") || label.contains("credential");
    }

    /**
     * Stable identity of a draft field across renders of the same route:
     * hint + content description + input class. ShellWidgets.edit sets both
     * labels from the same hint, so most fields qualify. A field with
     * neither label returns null — it cannot be told apart from its
     * neighbours after a re-render, so it is not captured rather than
     * restored into the wrong field.
     */
    static String draftKey(CharSequence hint, CharSequence contentDescription,
                           int inputType) {
        String h = hint == null ? "" : hint.toString().trim();
        String d = contentDescription == null ? "" : contentDescription.toString().trim();
        if (h.isEmpty() && d.isEmpty()) return null;
        return h + "\u0001" + d + "\u0001" + (inputType & InputType.TYPE_MASK_CLASS);
    }

    /**
     * Disambiguates repeated base keys by traversal occurrence ("Minute"
     * twice on one route) while preserving positions: nulls stay null and
     * do not consume an occurrence, so capture and restore — which walk
     * the same rendered tree — assign identical keys.
     */
    static List<String> occurrenceKeys(List<String> baseKeys) {
        List<String> out = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        if (baseKeys != null) {
            for (String base : baseKeys) {
                if (base == null) { out.add(null); continue; }
                int n = seen.containsKey(base) ? seen.get(base) : 0;
                seen.put(base, n + 1);
                out.add(base + "#" + n);
            }
        }
        return out;
    }

    /**
     * Builds one route snapshot. Draft values are kept verbatim, including
     * an intentionally cleared field (empty string), so Back restores what
     * the coach actually left. Overlong drafts are skipped, not truncated.
     */
    static Bundle snapshot(int scrollY, List<String> draftKeys,
                           List<String> draftValues) {
        Bundle b = new Bundle();
        b.putInt(K_SCROLL_Y, Math.max(0, Math.min(MAX_SCROLL_Y, scrollY)));
        ArrayList<String> keys = new ArrayList<>();
        ArrayList<String> values = new ArrayList<>();
        if (draftKeys != null && draftValues != null) {
            int n = Math.min(draftKeys.size(), draftValues.size());
            for (int i = 0; i < n && keys.size() < MAX_DRAFTS; i++) {
                String key = draftKeys.get(i);
                String value = draftValues.get(i);
                if (key == null || value == null
                        || value.length() > MAX_DRAFT_CHARS) continue;
                keys.add(key);
                values.add(value);
            }
        }
        b.putStringArrayList(K_DRAFT_KEYS, keys);
        b.putStringArrayList(K_DRAFT_VALUES, values);
        return b;
    }

    static int scrollY(Bundle snapshot) {
        if (snapshot == null) return 0;
        return Math.max(0, Math.min(MAX_SCROLL_Y, snapshot.getInt(K_SCROLL_Y, 0)));
    }

    static Map<String, String> drafts(Bundle snapshot) {
        Map<String, String> out = new HashMap<>();
        if (snapshot == null) return out;
        ArrayList<String> keys = snapshot.getStringArrayList(K_DRAFT_KEYS);
        ArrayList<String> values = snapshot.getStringArrayList(K_DRAFT_VALUES);
        if (keys == null || values == null) return out;
        int n = Math.min(keys.size(), values.size());
        for (int i = 0; i < n; i++) {
            if (keys.get(i) != null && values.get(i) != null) {
                out.put(keys.get(i), values.get(i));
            }
        }
        return out;
    }
}
