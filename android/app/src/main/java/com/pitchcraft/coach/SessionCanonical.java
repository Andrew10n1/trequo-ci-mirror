package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One session, two surfaces (F-06 solved, 22 Dec 2026): the session
 * page's {@code session.blocks} chapter list is the canonical session.
 * A Designer plan is a detailed template whose steps are mirrored into
 * that list as chapters tagged with the plan id, so saving in the
 * Designer updates the session and editing a tagged chapter on the
 * session page reconciles back into the Designer plan. Untagged
 * chapters (drill/notebook/manual) are never touched by a mirror.
 * Pure JSON, JVM-testable; nothing is deleted except a plan's own
 * previously-mirrored chapters when that plan is saved again.
 */
final class SessionCanonical {
    private SessionCanonical() {}

    static String planId(JSONObject plan) {
        if (plan == null) return "";
        String sid = plan.optString("sid", "");
        return sid.isEmpty() ? "legacy-" + plan.optLong("at", 0) : sid;
    }

    /** Designer plan steps as tagged canonical chapters. */
    static JSONArray chaptersFromPlan(JSONObject plan) {
        JSONArray out = new JSONArray();
        if (plan == null) return out;
        JSONArray steps = plan.optJSONArray("steps");
        if (steps == null) return out;
        String sid = planId(plan);
        for (int i = 0; i < steps.length(); i++) {
            JSONObject s = steps.optJSONObject(i);
            if (s == null) continue;
            String name = s.optString("name", s.optString("label", ""));
            if (name.trim().isEmpty()) continue;
            JSONObject b = CoachingHandoffs.block(name, s.optInt("minutes", 10),
                    s.optString("detail", ""), s.optString("drillId", ""));
            try {
                b.put("sourcePlanId", sid);
                b.put("sourceStep", i);
            } catch (Exception ignored) {
                // Plain values.
            }
            out.put(b);
        }
        return out;
    }

    /**
     * Mirror a Designer save into the canonical chapters: the plan's old
     * tagged chapters are replaced in place (at their first position),
     * every other chapter keeps its place. First mirror appends.
     */
    static JSONArray mirrorPlan(JSONArray blocks, JSONObject plan) {
        JSONArray chapters = chaptersFromPlan(plan);
        String sid = planId(plan);
        JSONArray out = new JSONArray();
        int insertAt = -1;
        if (blocks != null) {
            for (int i = 0; i < blocks.length(); i++) {
                JSONObject b = blocks.optJSONObject(i);
                if (b != null && sid.equals(b.optString("sourcePlanId", ""))) {
                    if (insertAt < 0) insertAt = out.length();
                    continue;
                }
                out.put(blocks.opt(i));
            }
        }
        if (insertAt < 0) insertAt = out.length();
        JSONArray merged = new JSONArray();
        for (int i = 0; i < out.length(); i++) {
            if (i == insertAt) for (int k = 0; k < chapters.length(); k++) merged.put(chapters.opt(k));
            merged.put(out.opt(i));
        }
        if (insertAt >= out.length()) {
            for (int k = 0; k < chapters.length(); k++) merged.put(chapters.opt(k));
        }
        return merged;
    }

    /**
     * One-time migration: an empty canonical session adopts the latest
     * Designer plan's chapters (tagged, so later saves mirror). A
     * non-empty session is left exactly as the coach built it.
     */
    static JSONArray migrateLatestIfEmpty(JSONArray blocks, JSONObject latestPlan) {
        if (blocks != null && blocks.length() > 0) return blocks;
        if (latestPlan == null) return blocks == null ? new JSONArray() : blocks;
        return chaptersFromPlan(latestPlan);
    }

    /**
     * Session-page edits to tagged chapters flow back into the Designer
     * plan's steps (name/minutes/detail/drillId). Returns the updated
     * plan, or null when nothing changed or no tagged chapter remains
     * (a cleared session must not wipe the Designer template).
     */
    static JSONObject reconcilePlan(JSONObject plan, JSONArray blocks) {
        if (plan == null || blocks == null) return null;
        String sid = planId(plan);
        JSONArray steps = plan.optJSONArray("steps");
        if (steps == null) return null;
        boolean anyTagged = false;
        boolean changed = false;
        for (int i = 0; i < blocks.length(); i++) {
            JSONObject b = blocks.optJSONObject(i);
            if (b == null || !sid.equals(b.optString("sourcePlanId", ""))) continue;
            anyTagged = true;
            int at = b.optInt("sourceStep", -1);
            if (at < 0 || at >= steps.length()) continue;
            JSONObject s = steps.optJSONObject(at);
            if (s == null) continue;
            try {
                if (!s.optString("name", "").equals(b.optString("name", ""))) {
                    s.put("name", b.optString("name", ""));
                    changed = true;
                }
                if (s.optInt("minutes", 0) != b.optInt("minutes", 0)) {
                    s.put("minutes", b.optInt("minutes", 0));
                    changed = true;
                }
                if (!s.optString("detail", "").equals(b.optString("focus", ""))) {
                    s.put("detail", b.optString("focus", ""));
                    changed = true;
                }
                String drill = b.optString("drillId", "");
                if (!drill.equals(s.optString("drillId", ""))) {
                    if (drill.isEmpty()) s.remove("drillId");
                    else s.put("drillId", drill);
                    changed = true;
                }
            } catch (Exception ignored) {
                // Plain values.
            }
        }
        return anyTagged && changed ? plan : null;
    }
}
