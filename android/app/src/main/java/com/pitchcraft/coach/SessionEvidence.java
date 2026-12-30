package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Counts from the Session Designer store for Profile (Trequo profile lane, Instinct, 2026-11-26).
 * Reads only counts and timestamps from the stored JSON. It never reads or returns free text such as the
 * problem, coach notes or review text. Planned is not delivered, and a review count is not training done.
 * Implemented, not compiled or run.
 */
final class SessionEvidence {
    static final String STORE_KEY = "pitchcraft.sessiondesign.v1";

    int plansWithId;
    /** Older entries saved before stable ids. They can be repeated edit snapshots of one session, so this is not a session count. */
    int legacyEntries;
    int imported;
    int reviews;
    long latestPlanMillis;

    private SessionEvidence() {
    }

    static SessionEvidence parse(String stored) {
        SessionEvidence out = new SessionEvidence();
        if (stored == null || stored.trim().isEmpty()) return out;
        JSONObject root;
        try {
            root = new JSONObject(stored);
        } catch (JSONException e) {
            return out;
        }
        JSONArray plans = root.optJSONArray("plans");
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        if (plans != null) {
            for (int i = 0; i < plans.length(); i++) {
                JSONObject plan = plans.optJSONObject(i);
                if (plan == null) continue;
                String sid = plan.optString("sid", "").trim();
                if (sid.isEmpty()) out.legacyEntries++;
                else ids.add(sid);
                if (plan.optBoolean("imported", false)) out.imported++;
                long at = plan.optLong("at", 0L);
                if (at > out.latestPlanMillis) out.latestPlanMillis = at;
            }
        }
        out.plansWithId = ids.size();
        JSONArray reviews = root.optJSONArray("reviews");
        out.reviews = reviews == null ? 0 : reviews.length();
        return out;
    }

    boolean isEmpty() {
        return plansWithId == 0 && legacyEntries == 0 && reviews == 0;
    }

    String line(String latestDate) {
        if (isEmpty()) return "Session Designer: no saved session plans yet.";
        StringBuilder out = new StringBuilder("Session Designer: ").append(plansWithId).append(plansWithId == 1 ? " saved plan" : " saved plans");
        if (legacyEntries > 0) {
            out.append(" · ").append(legacyEntries).append(" older ").append(legacyEntries == 1 ? "entry" : "entries")
                    .append(" without an id (may repeat one session)");
        }
        if (reviews > 0) out.append(" · ").append(reviews).append(reviews == 1 ? " review" : " reviews").append(" logged");
        if (latestDate != null && !latestDate.isEmpty()) out.append(" · last plan saved ").append(latestDate);
        out.append(". Plans are planned, not delivered.");
        return out.toString();
    }
}
