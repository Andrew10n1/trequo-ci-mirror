package com.pitchcraft.coach;

/* Session Designer persistence + review-import handoff boundary
   (added 2026-11-25, Instinct).
   Owns SharedPreferences keys "pitchcraft.sessiondesign.v1" (plans + reviews)
   and the one-time import key "pitchcraft.sessiondesign.import.v1". Never reads
   or writes "pitchcraft.session.v1" (the Session Builder's store), and imported
   drafts are appended as new editable plans — existing plans are never
   overwritten. JSON handling (org.json) lives here only, so
   SessionDesignEngine stays JVM-testable. */

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class SessionDesignStore {

    static final String STORE_KEY = "pitchcraft.sessiondesign.v1";
    static final String IMPORT_KEY = "pitchcraft.sessiondesign.import.v1";
    static final String PREFS = "pitchcraft";
    private static final int MAX_PLANS = 30; // one entry per saved session since stable ids (was 10 edit-snapshots)
    private static final int MAX_REVIEWS = 30;
    static final int MAX_ARCHIVE = 200;

    private final SharedPreferences prefs;

    SessionDesignStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /* ---------- import contract (2026-11-25, Instinct), native side ----------
       The review worker hands over a draft as a JSON object under IMPORT_KEY:
       {
         "version": 1,                    required
         "source": "match-review",        required-ish (defaults to "external")
         "problem": "...",                required, >= 12 chars
         "principle": "...",              required, >= 8 chars
         "interpretation": "...",         optional, <= 600 chars kept
         "rival": "...",                  optional, <= 600
         "disconfirming": "...",          optional, <= 600
         "measure": "...",                optional, <= 300
         "approach": "game-first"|"ladder", optional, default game-first
         "band": "u15", "minutes": 75, "squad": 12,   optional
         "date": "2026-12-03", "lessonId": "...", "matchRef": "...",
         "decision": "...", "debrief": "...", optional — the session's issue fields
         "steps": [ {"name": "...", "minutes": 15, "detail": "...", "drillId": "press"} ]
                                          optional; explicit order is preserved verbatim,
                                          unknown drillIds degrade to text steps
       }
       Returns the built plan, or null when no draft is waiting or it is invalid.
       The handoff key is consumed (deleted) once the draft imported successfully; a draft that
       fails validation stays in place so it can be inspected or replaced. */
    SessionDesignEngine.Plan consumeImportKey() {
        try {
            String raw = prefs.getString(IMPORT_KEY, null);
            if (raw == null) return null;
            SessionDesignEngine.Draft draft = parseDraft(new JSONObject(raw));
            SessionDesignEngine.Plan plan = SessionDesignEngine.importDraft(draft);
            recordPlan(plan, inputFromDraft(draft));
            prefs.edit().remove(IMPORT_KEY).apply();
            return plan;
        } catch (JSONException | IllegalArgumentException e) {
            // The key stays in place: a draft that could not be read must not disappear silently.
            return null;
        } catch (ClassCastException e) {
            // A mistyped value can never be a valid draft: drop it so every resume
            // does not keep tripping over the same unreadable key.
            android.util.Log.w("TrequoSessions", "Dropped mistyped preference '" + IMPORT_KEY + "': " + e.getMessage());
            prefs.edit().remove(IMPORT_KEY).apply();
            return null;
        }
    }

    /* Import a draft that arrived in-process (no SharedPreferences hop). */
    SessionDesignEngine.Plan importDraft(JSONObject draftJson) {
        SessionDesignEngine.Draft draft = parseDraft(draftJson);
        SessionDesignEngine.Plan plan = SessionDesignEngine.importDraft(draft);
        recordPlan(plan, inputFromDraft(draft));
        return plan;
    }

    private static SessionDesignEngine.Input inputFromDraft(SessionDesignEngine.Draft d) {
        SessionDesignEngine.Input in = new SessionDesignEngine.Input();
        in.problem = d.problem == null ? "" : d.problem.trim();
        in.approach = d.approach;
        in.band = d.band == null ? "u15" : d.band;
        in.minutes = d.minutes <= 0 ? 75 : d.minutes;
        in.squad = d.squad <= 0 ? 12 : d.squad;
        return in;
    }

    private static SessionDesignEngine.Draft parseDraft(JSONObject j) {
        SessionDesignEngine.Draft d = new SessionDesignEngine.Draft();
        d.version = j.optInt("version", 0);
        d.source = j.optString("source", null);
        d.problem = j.optString("problem", null);
        d.principle = j.optString("principle", null);
        d.interpretation = j.optString("interpretation", null);
        d.rival = j.optString("rival", null);
        d.disconfirming = j.optString("disconfirming", null);
        d.measure = j.optString("measure", null);
        d.approach = j.optString("approach", null);
        d.band = j.optString("band", null);
        d.minutes = j.optInt("minutes", 0);
        d.squad = j.optInt("squad", 0);
        d.date = j.optString("date", null);
        d.lessonId = j.optString("lessonId", null);
        d.matchRef = j.optString("matchRef", null);
        d.decision = j.optString("decision", null);
        d.debrief = j.optString("debrief", null);
        JSONArray steps = j.optJSONArray("steps");
        if (steps != null && steps.length() > 0) {
            d.steps = new ArrayList<>();
            for (int i = 0; i < steps.length() && i < 10; i++) {
                JSONObject sj = steps.optJSONObject(i);
                if (sj == null) continue;
                SessionDesignEngine.DraftStep ds = new SessionDesignEngine.DraftStep();
                ds.name = sj.optString("name", null);
                ds.minutes = sj.optInt("minutes", 0);
                ds.detail = sj.optString("detail", null);
                ds.drillId = sj.optString("drillId", null);
                d.steps.add(ds);
            }
        }
        return d;
    }

    /* ---------- plans + reviews persistence ---------- */

    /* Saves a session. A plan gets a stable id on its first save and every later save of
       the same plan REPLACES its own entry, so minute edits, swaps and notes no longer
       flood the history with intermediate copies. Entries saved before ids existed have no
       "sid"; they are never rewritten, they stay as distinct historical sessions. */
    void recordPlan(SessionDesignEngine.Plan plan, SessionDesignEngine.Input input) {
        lastSaveFailed = !writePlan(plan, input);
    }

    /** True when the last session was persisted on this device; false means it lives only in memory. */
    boolean lastSaveFailed;

    private boolean writePlan(SessionDesignEngine.Plan plan, SessionDesignEngine.Input input) {
        if (corrupt()) return false; // never overwrite an unreadable store
        try {
            JSONObject root = loadRoot();
            JSONArray plans = root.optJSONArray("plans");
            if (plans == null) { plans = new JSONArray(); root.put("plans", plans); }
            long now = System.currentTimeMillis();
            if (plan.sid == null) plan.sid = "sd-" + now;
            int existing = -1;
            long created = now;
            for (int i = 0; i < plans.length(); i++) {
                JSONObject e = plans.optJSONObject(i);
                if (e != null && plan.sid.equals(e.optString("sid", null))) { existing = i; created = e.optLong("created", now); break; }
            }
            JSONObject p = new JSONObject();
            p.put("at", now);
            p.put("sid", plan.sid);
            p.put("created", created);
            p.put("approach", plan.approach == null ? "" : plan.approach);
            p.put("shortOk", plan.shortOk);
            p.put("imported", plan.imported);
            JSONObject issue = new JSONObject();
            issue.put("date", plan.date == null ? "" : plan.date);
            issue.put("lessonId", plan.lessonId == null ? "" : plan.lessonId);
            issue.put("matchRef", plan.matchRef == null ? "" : plan.matchRef);
            issue.put("decision", plan.decision == null ? "" : plan.decision);
            issue.put("debrief", plan.debrief == null ? "" : plan.debrief);
            p.put("issue", issue);
            JSONObject notes = new JSONObject();
            notes.put("objective", plan.coachObjective == null ? "" : plan.coachObjective);
            notes.put("success", plan.coachSuccess == null ? "" : plan.coachSuccess);
            notes.put("reflection", plan.coachReflection == null ? "" : plan.coachReflection);
            JSONObject extra = new JSONObject();
            for (java.util.Map.Entry<String, String> en : plan.coachExtra.entrySet()) {
                if (en.getValue() != null && !en.getValue().isEmpty()) extra.put(en.getKey(), en.getValue());
            }
            notes.put("extra", extra);
            p.put("coachNotes", notes);
            if (input != null) {
                JSONObject in = new JSONObject();
                in.put("problem", input.problem);
                in.put("approach", input.approach);
                in.put("band", input.band);
                in.put("minutes", input.minutes);
                in.put("squad", input.squad);
                p.put("input", in);
            }
            if (plan.reviewContext != null) {
                SessionDesignEngine.ReviewContext c = plan.reviewContext;
                JSONObject rc = new JSONObject();
                rc.put("source", c.source);
                rc.put("principle", c.principle);
                rc.put("interpretation", c.interpretation);
                rc.put("rival", c.rival);
                rc.put("disconfirming", c.disconfirming);
                rc.put("measure", c.measure);
                p.put("reviewContext", rc);
            }
            JSONArray steps = new JSONArray();
            for (SessionDesignEngine.Step s : plan.steps) {
                JSONObject sj = new JSONObject();
                sj.put("step", s.step);
                sj.put("label", s.label);
                sj.put("kind", s.kind);
                sj.put("name", s.name);
                sj.put("minutes", s.minutes);
                sj.put("detail", s.detail);
                if (s.players != null) sj.put("players", s.players.intValue());
                sj.put("hiddenRelaxed", s.hiddenRelaxed);
                if (s.drillId != null) sj.put("drillId", s.drillId);
                sj.put("lessonIds", new JSONArray(s.lessonIds));
                sj.put("points", new JSONArray(s.points));
                sj.put("alternatives", new JSONArray(s.alternatives));
                JSONObject sx = new JSONObject();
                for (java.util.Map.Entry<String, String> en : s.coachExtra.entrySet()) {
                    if (en.getValue() != null && !en.getValue().isEmpty()) sx.put(en.getKey(), en.getValue());
                }
                if (sx.length() > 0) sj.put("coach", sx);
                steps.put(sj);
            }
            p.put("steps", steps);
            if (existing >= 0) plans.put(existing, p); else plans.put(p);
            // F-04: overflow moves to archivedPlans, never silently deleted.
            JSONArray archivedPlans = root.optJSONArray("archivedPlans");
            if (archivedPlans == null) { archivedPlans = new JSONArray(); root.put("archivedPlans", archivedPlans); }
            // Bounded archive (F-04): refuse the save rather than grow forever
            // or delete; caller surfaces the failure, plan stays on screen.
            if (!CoachingHandoffs.archiveCanHold(archivedPlans.length(),
                    CoachingHandoffs.overflowOf(plans.length(), MAX_PLANS),
                    MAX_ARCHIVE)) return false;
            while (plans.length() > MAX_PLANS) { archivedPlans.put(plans.opt(0)); plans.remove(0); }
            prefs.edit().putString(STORE_KEY, root.toString()).apply();
            // F-06 one session: mirror this plan's steps into the
            // canonical session chapters (tagged; other chapters kept).
            try {
                JSONArray blocks = new JSONArray(prefs.getString("session.blocks", "[]"));
                prefs.edit().putString("session.blocks",
                        SessionCanonical.mirrorPlan(blocks, p).toString()).apply();
            } catch (Exception ignored) {
                // Corrupt canonical blocks are left untouched, not wiped.
            }
            return true;
        } catch (Exception e) {
            // The plan is still in memory and on screen; the caller says so rather than claiming a save.
            android.util.Log.w("TrequoSessions", "Session not persisted: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /* Saved sessions, newest first. Includes old entries without a sid. */
    List<JSONObject> savedPlans() {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray plans = loadRoot().optJSONArray("plans");
            if (plans != null) {
                for (int i = plans.length() - 1; i >= 0; i--) {
                    JSONObject p = plans.optJSONObject(i);
                    if (p != null) out.add(p);
                }
            }
        } catch (Exception e) {
            // A corrupt plans blob reads as an empty list; log it so a lost plan is diagnosable.
            android.util.Log.w("TrequoSessions", "Saved plans unreadable, showing none: " + e.getClass().getSimpleName());
        }
        return out;
    }

    /* Rebuilds an editable plan from a saved entry. Entries saved by the earlier version hold
       only step id, name, minutes and drill id: for those, coaching points, lessons and the
       connection line are read again from the drill library for the same drill id, and the
       plan is flagged legacyRestore so the screen says so. Nothing is invented. */
    /* Never throws: an unreadable saved entry returns null and the screen says so. */
    SessionDesignEngine.Plan restorePlan(JSONObject p) {
        try {
            return restorePlanUnsafe(p);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /* How many saved sessions use a drill (by drillId). Read-only; for the drill library. */
    int sessionsUsingDrill(String drillId) {
        int n = 0;
        for (JSONObject p : savedPlans()) {
            JSONArray steps = p.optJSONArray("steps");
            if (steps == null) continue;
            for (int i = 0; i < steps.length(); i++) {
                JSONObject s = steps.optJSONObject(i);
                if (s != null && drillId.equals(s.optString("drillId", null))) { n++; break; }
            }
        }
        return n;
    }

    private SessionDesignEngine.Plan restorePlanUnsafe(JSONObject p) {
        if (p == null) return null;
        SessionDesignEngine.Plan plan = new SessionDesignEngine.Plan();
        JSONObject in = p.optJSONObject("input");
        String approachId = p.optString("approach", "");
        if (approachId.isEmpty() && in != null) approachId = in.optString("approach", "game-first");
        plan.approachMeta = SessionDesignEngine.approach(approachId);
        plan.approach = plan.approachMeta.id;
        plan.sid = p.optString("sid", null);
        plan.shortOk = p.optBoolean("shortOk", false);
        plan.imported = p.optBoolean("imported", false);
        JSONObject issue = p.optJSONObject("issue");
        if (issue != null) {
            plan.date = issue.optString("date", "");
            plan.lessonId = issue.optString("lessonId", "");
            plan.matchRef = issue.optString("matchRef", "");
            plan.decision = issue.optString("decision", "");
            plan.debrief = issue.optString("debrief", "");
        }
        JSONObject notes = p.optJSONObject("coachNotes");
        if (notes != null) {
            plan.coachObjective = notes.optString("objective", "");
            plan.coachSuccess = notes.optString("success", "");
            plan.coachReflection = notes.optString("reflection", "");
            readExtra(notes.optJSONObject("extra"), plan.coachExtra);
        }
        JSONObject rc = p.optJSONObject("reviewContext");
        if (rc != null) {
            SessionDesignEngine.ReviewContext c = new SessionDesignEngine.ReviewContext();
            c.source = rc.optString("source", "");
            c.principle = rc.optString("principle", "");
            c.interpretation = rc.optString("interpretation", "");
            c.rival = rc.optString("rival", "");
            c.disconfirming = rc.optString("disconfirming", "");
            c.measure = rc.optString("measure", "");
            plan.reviewContext = c;
        }
        boolean legacy = false; // true when any step lacks the full data saved by newer versions
        JSONArray steps = p.optJSONArray("steps");
        if (steps != null) {
            for (int i = 0; i < steps.length(); i++) {
                JSONObject sj = steps.optJSONObject(i);
                if (sj == null) continue;
                SessionDesignEngine.Step s = new SessionDesignEngine.Step();
                s.step = sj.optString("step", "");
                s.label = sj.optString("label", s.step);
                s.kind = sj.optString("kind", sj.has("drillId") ? "drill" : "empty");
                s.name = sj.optString("name", "");
                s.minutes = sj.optInt("minutes", 10);
                s.drillId = sj.has("drillId") ? sj.optString("drillId") : null;
                s.hiddenRelaxed = sj.optInt("hiddenRelaxed", 0);
                if (sj.has("players")) s.players = Integer.valueOf(sj.optInt("players"));
                String detail = sj.optString("detail", null);
                DrillLinkData.DrillLink link = s.drillId == null ? null : DrillLinkData.entry(s.drillId);
                if (detail == null || "null".equals(detail)) {
                    detail = link != null ? link.linkWhy
                            : (s.drillId == null ? "Saved without details by an older version of the Session Designer." : "");
                }
                s.detail = detail;
                fillList(sj.optJSONArray("lessonIds"), s.lessonIds, link == null ? null : link.lessons);
                fillList(sj.optJSONArray("points"), s.points, link == null ? null : link.points);
                fillList(sj.optJSONArray("alternatives"), s.alternatives, null);
                readExtra(sj.optJSONObject("coach"), s.coachExtra); // absent in older saves: stays empty
                if (s.players == null && link != null) s.players = Integer.valueOf(link.players);
                plan.steps.add(s);
                if (!sj.has("detail") || !sj.has("points")) legacy = true;
            }
        }
        plan.legacyRestore = legacy;
        return plan;
    }

    private static void readExtra(JSONObject src, java.util.Map<String, String> dst) {
        if (src == null) return;
        java.util.Iterator<String> keys = src.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            String v = src.optString(k, "");
            if (!v.isEmpty()) dst.put(k, v);
        }
    }

    private static void fillList(JSONArray src, List<String> dst, List<String> fallback) {
        if (src != null) {
            for (int i = 0; i < src.length(); i++) dst.add(src.optString(i));
            if (!dst.isEmpty() || fallback == null) return;
        }
        if (fallback != null) dst.addAll(fallback);
    }

    void recordReview(String saw, String changeNext) {
        String sawT = saw == null ? "" : saw.trim();
        String nextT = changeNext == null ? "" : changeNext.trim();
        if (sawT.length() < 10) {
            throw new IllegalArgumentException("Write what you actually saw in at least 10 characters.");
        }
        if (corrupt()) {
            throw new IllegalStateException(
                    "Saved sessions could not be read; nothing was overwritten.");
        }
        try {
            JSONObject root = loadRoot();
            JSONArray reviews = root.optJSONArray("reviews");
            if (reviews == null) { reviews = new JSONArray(); root.put("reviews", reviews); }
            JSONObject r = new JSONObject();
            r.put("at", System.currentTimeMillis());
            r.put("saw", sawT);
            r.put("next", nextT);
            reviews.put(r);
            JSONArray archivedReviews = root.optJSONArray("archivedReviews");
            if (archivedReviews == null) { archivedReviews = new JSONArray(); root.put("archivedReviews", archivedReviews); }
            if (!CoachingHandoffs.archiveCanHold(archivedReviews.length(),
                    CoachingHandoffs.overflowOf(reviews.length(), MAX_REVIEWS),
                    MAX_ARCHIVE)) {
                throw new IllegalStateException(
                        "Review archive is full. Export or delete archived reviews first.");
            }
            while (reviews.length() > MAX_REVIEWS) { archivedReviews.put(reviews.opt(0)); reviews.remove(0); }
            prefs.edit().putString(STORE_KEY, root.toString()).apply();
        } catch (Exception e) {
            // A review that did not reach disk must not look saved: the caller shows the reason.
            android.util.Log.w("TrequoSessions", "Review not persisted: " + e.getClass().getSimpleName());
            throw new IllegalStateException("The review could not be saved on this device.", e);
        }
    }

    /**
     * Persist a plan JSON reconciled from canonical session chapters
     * (F-06). Matches by sid (legacy plans by at); never creates a plan,
     * never writes over a corrupt root. Returns true when stored.
     */
    boolean replacePlanJson(JSONObject updated) {
        if (updated == null || corrupt()) return false;
        try {
            JSONObject root = loadRoot();
            JSONArray plans = root.optJSONArray("plans");
            if (plans == null) return false;
            String sid = updated.optString("sid", "");
            long at = updated.optLong("at", 0);
            for (int i = 0; i < plans.length(); i++) {
                JSONObject p = plans.optJSONObject(i);
                if (p == null) continue;
                boolean same = !sid.isEmpty()
                        ? sid.equals(p.optString("sid", ""))
                        : at != 0 && at == p.optLong("at", 0);
                if (same) {
                    plans.put(i, updated);
                    prefs.edit().putString(STORE_KEY, root.toString()).apply();
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            android.util.Log.w("TrequoSessions",
                    "Reconciled plan not persisted: " + e.getClass().getSimpleName());
            return false;
        }
    }

    JSONObject latestPlan() {
        try {
            JSONArray plans = loadRoot().optJSONArray("plans");
            if (plans == null || plans.length() == 0) return null;
            return plans.optJSONObject(plans.length() - 1);
        } catch (Exception e) {
            return null;
        }
    }

    List<JSONObject> reviews() {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray reviews = loadRoot().optJSONArray("reviews");
            if (reviews != null) {
                for (int i = 0; i < reviews.length(); i++) {
                    JSONObject r = reviews.optJSONObject(i);
                    if (r != null) out.add(r);
                }
            }
        } catch (Exception e) {
            android.util.Log.w("TrequoSessions", "Saved reviews unreadable, showing none: " + e.getClass().getSimpleName());
        }
        return out;
    }

    /* Archived plans/reviews (F-04): reachable, restorable, deletable. */
    List<JSONObject> archivedPlans() { return archivedList("archivedPlans"); }
    List<JSONObject> archivedReviews() { return archivedList("archivedReviews"); }

    private List<JSONObject> archivedList(String key) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray arr = loadRoot().optJSONArray(key);
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) out.add(o);
                }
            }
        } catch (Exception ignored) {
            // Corrupt archive JSON reads as empty; raw key is preserved.
        }
        return out;
    }

    boolean restoreArchivedPlan(int archiveIndex) {
        return moveArchived("archivedPlans", "plans", archiveIndex, MAX_PLANS);
    }

    boolean restoreArchivedReview(int archiveIndex) {
        return moveArchived("archivedReviews", "reviews", archiveIndex, MAX_REVIEWS);
    }

    /** Raw store JSON for export; corrupt blob exported as-is, never dropped. */
    String exportRaw() {
        String raw = prefs.getString(STORE_KEY, "");
        return raw == null ? "" : raw;
    }

    boolean deleteArchivedPlan(int archiveIndex) {
        return deleteArchived("archivedPlans", archiveIndex);
    }

    boolean deleteArchivedReview(int archiveIndex) {
        return deleteArchived("archivedReviews", archiveIndex);
    }

    private boolean moveArchived(String from, String to, int index, int cap) {
        try {
            JSONObject root = loadRoot();
            JSONArray src = root.optJSONArray(from);
            JSONArray dst = root.optJSONArray(to);
            if (src == null || index < 0 || index >= src.length()) return false;
            if (dst == null) { dst = new JSONArray(); root.put(to, dst); }
            if (dst.length() >= cap) return false;
            dst.put(src.opt(index));
            src.remove(index);
            prefs.edit().putString(STORE_KEY, root.toString()).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean deleteArchived(String key, int index) {
        try {
            JSONObject root = loadRoot();
            JSONArray src = root.optJSONArray(key);
            if (src == null || index < 0 || index >= src.length()) return false;
            src.remove(index);
            prefs.edit().putString(STORE_KEY, root.toString()).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private JSONObject loadRoot() {
        try {
            String raw = prefs.getString(STORE_KEY, null);
            if (raw == null) return new JSONObject();
            return new JSONObject(raw);
        } catch (ClassCastException e) {
            // A mistyped value can never be a valid store root: drop it so the
            // designer degrades to an empty plan list instead of crashing on open.
            android.util.Log.w("TrequoSessions", "Dropped mistyped preference '" + STORE_KEY + "': " + e.getMessage());
            prefs.edit().remove(STORE_KEY).apply();
            return new JSONObject();
        } catch (Exception e) {
            // Corrupt root: stash the raw blob once and refuse to pretend
            // the store is empty — a later write must not overwrite it.
            String raw = prefs.getString(STORE_KEY, "");
            if (raw != null && !raw.isEmpty()
                    && prefs.getString(STORE_KEY + ".corrupt", "").isEmpty()) {
                prefs.edit().putString(STORE_KEY + ".corrupt", raw).apply();
            }
            android.util.Log.w("TrequoSessions", "Designer store corrupt; raw copy stashed.");
            return new JSONObject();
        }
    }

    /** True when the stored root is unreadable (writes are refused). */
    boolean corrupt() {
        String raw = prefs.getString(STORE_KEY, null);
        if (raw == null || raw.isEmpty()) return false;
        try {
            new JSONObject(raw);
            return false;
        } catch (Exception e) {
            return true;
        }
    }

}
