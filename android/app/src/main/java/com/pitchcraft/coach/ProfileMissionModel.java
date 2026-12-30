package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Honest radar encoding + domain missions for Profile (12 Dec 2026, lane 9).
 *
 * Superset of PR #62 FP-19: FP-19 replaced the invented
 * 0.12 + 0.44/0.15/0.15/0.14 weights with present/4. That proportion is kept
 * here, but only as the COVERAGE ring/opacity. Radius is a different claim:
 * radius = recency-weighted judged level / 3, and only where judged evidence
 * exists. No base radius, and a recorded weakness never enlarges the polygon
 * (it only counts as a present field in coverage, like any other field).
 * Merge order vs PR #62: if #62 lands first, this replaces its ProfileHub
 * radar block and keeps present/4 as coverage; if this lands first, #62's
 * FP-19 hunk is superseded and should be dropped on rebase (its other items
 * are unaffected).
 *
 * Honest labels: mission completion is a completeness record, not quality;
 * keyword-rubric levels are not a validated grade. No fake ±%: uncertainty is
 * shown as n, spread (min–max judged level), last date and a stale flag.
 * Pure Java (org.json only) so the encoding is unit-tested on the JVM.
 */
final class ProfileMissionModel {
    static final String SNAPSHOT_KEY = "profile.radar.snapshots.v1";
    static final String MISSION_EVIDENCE_KEY = "profile.mission.evidence.v1";
    static final String WEEKLY_FOCUS_KEY = "profile.mission.weeklyFocus.v1";
    static final long DAY_MS = 24L * 60 * 60 * 1000;
    static final long HALF_LIFE_MS = 30 * DAY_MS;
    static final long STALE_AFTER_MS = 30 * DAY_MS;
    static final int MAX_SNAPSHOTS = 12;

    private ProfileMissionModel() {
    }

    /** One radar axis: judged level (radius) kept separate from coverage. */
    static final class Axis {
        final String domain;
        /** Recency-weighted judged level 1..3, or -1 when nothing judged. */
        final double judgedLevel;
        final int n;
        final int spread;
        final long lastAt;
        final boolean stale;
        /** Present stored fields / 4 (PR #62 FP-19), coverage only. */
        final float coverage;
        final String next;

        Axis(String domain, double judgedLevel, int n, int spread, long lastAt,
             boolean stale, float coverage, String next) {
            this.domain = domain == null ? "" : domain;
            this.judgedLevel = judgedLevel;
            this.n = Math.max(0, n);
            this.spread = Math.max(0, spread);
            this.lastAt = lastAt;
            this.stale = stale;
            this.coverage = Math.max(0f, Math.min(1f, coverage));
            this.next = next == null ? "" : next;
        }

        boolean hasJudged() {
            return n > 0 && judgedLevel > 0;
        }

        /** Radius claim: judged level only. No base, weakness never adds. */
        float radius() {
            return radiusFor(judgedLevel, n);
        }

        float freshness(long now) {
            return freshnessFor(lastAt, now, hasJudged());
        }
    }

    static float radiusFor(double judgedLevel, int n) {
        if (n <= 0 || judgedLevel <= 0) return 0f;
        return (float) Math.max(0.0, Math.min(1.0, judgedLevel / 3.0));
    }

    /** PR #62 FP-19 proportion: present fields of evidence/strength/weakness/improving. */
    static float coverageFor(boolean evidence, String strength, String weakness, String improving) {
        int present = 0;
        if (evidence) present++;
        if (strength != null && !strength.trim().isEmpty()) present++;
        if (weakness != null && !weakness.trim().isEmpty()) present++;
        if (improving != null && !improving.trim().isEmpty()) present++;
        return present / 4f;
    }

    /** 1.0 within a week, fading linearly to 0.35 at 90+ days; 0 with no judged record. */
    static float freshnessFor(long lastAt, long now, boolean hasJudged) {
        if (!hasJudged || lastAt <= 0) return 0f;
        long age = Math.max(0L, now - lastAt);
        if (age <= 7 * DAY_MS) return 1f;
        if (age >= 90 * DAY_MS) return 0.35f;
        double t = (age - 7.0 * DAY_MS) / (83.0 * DAY_MS);
        return (float) (1.0 - 0.65 * t);
    }

    static boolean isStale(long lastAt, long now, int n) {
        return n > 0 && (lastAt <= 0 || now - lastAt >= STALE_AFTER_MS);
    }

    /** Recency-weighted judged level, 30-day half-life. -1 when no records. */
    static double weightedLevel(List<Integer> levels, List<Long> ats, long now) {
        if (levels == null || ats == null) return -1;
        double sum = 0, weights = 0;
        int count = Math.min(levels.size(), ats.size());
        for (int i = 0; i < count; i++) {
            Integer level = levels.get(i);
            Long at = ats.get(i);
            if (level == null || level <= 0 || at == null || at <= 0) continue;
            double age = Math.max(0L, now - at);
            double w = Math.pow(0.5, age / (double) HALF_LIFE_MS);
            sum += w * Math.min(3, level);
            weights += w;
        }
        return weights == 0 ? -1 : sum / weights;
    }

    /** Uncertainty as facts, never a fake ±%: n, spread, last date, stale. */
    static String uncertaintyLine(Axis axis, long now) {
        if (axis == null || !axis.hasJudged()) {
            return "No judged evidence yet · coverage " + Math.round(axis == null ? 0 : axis.coverage * 4)
                    + " of 4 stored fields · radius stays at the centre";
        }
        String date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, Locale.UK)
                .format(new java.util.Date(axis.lastAt));
        return String.format(Locale.ROOT,
                "Judged level %.1f of 3 (recency-weighted, keyword rubric — not a validated grade)"
                        + " · n=%d · spread %d · last %s%s",
                axis.judgedLevel, axis.n, axis.spread, date,
                axis.stale ? " · stale — re-check" : "");
    }

    /** Guidance fades as evidence grows: 0 guided, 1 try-own, 2 feedback-only. */
    static int guidanceStage(int n) {
        if (n < 2) return 0;
        if (n < 5) return 1;
        return 2;
    }

    static String gapLine(int selfRate, Axis axis) {
        if (axis == null || !axis.hasJudged()) {
            return "You predicted level " + selfRate + "; there is no judged evidence to compare yet — "
                    + "the mission below creates the first record.";
        }
        double gap = selfRate - axis.judgedLevel;
        if (Math.abs(gap) < 0.5) return "Your prediction matches the judged evidence (gap under half a level).";
        return gap > 0
                ? String.format(Locale.ROOT, "You predicted %.1f levels above the judged evidence — check what the records actually show.", gap)
                : String.format(Locale.ROOT, "You predicted %.1f levels below the judged evidence — the records are stronger than your read.", -gap);
    }

    /** One 10-minute domain mission + the page it deep-links into. */
    static final class Mission {
        final String domain;
        final String task;
        final String page;
        final int minutes = 10;

        Mission(String domain, String task, String page) {
            this.domain = domain;
            this.task = task;
            this.page = page;
        }
    }

    static Mission missionFor(Axis axis) {
        String domain = axis == null ? "" : axis.domain;
        String next = axis == null ? "" : axis.next.trim();
        String d = domain.toLowerCase(Locale.ROOT);
        String page = "learn";
        String task;
        if (d.contains("decision")) {
            page = "analyse";
            task = "One Decision Trainer scenario, first attempt unaided: name the cue, the cost and the opponent response before you pick.";
        } else if (d.contains("analysis")) {
            page = "analyse";
            task = "Log one match moment and write one observation: what happened, where, and what it changed.";
        } else if (d.contains("training")) {
            page = "create";
            task = "In the session planner, write one objective and one block that serves it; check the block really trains the objective.";
        } else if (d.contains("player")) {
            page = "players";
            task = "Open one player plan and write the next observable step and how you would know it worked.";
        } else if (d.contains("model")) {
            page = "model";
            task = "Write or repair one Game Model principle for one phase and link it to a drill, scenario or lesson.";
        } else if (d.contains("tactical") || d.contains("skill gain")) {
            page = "learn";
            task = "Answer the due recall checks first, then one lesson quiz; note the one idea you could not retrieve.";
        } else {
            task = "Do the next stored-evidence step for this domain and save the artefact.";
        }
        if (!next.isEmpty()) task = task + " Stored next priority: " + next;
        return new Mission(domain, task, page);
    }

    static String slug(String domain) {
        return domain == null ? "" : domain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
    }

    static void saveSelfRate(KeyValueStore store, String domain, int level, long now) {
        if (store == null) return;
        try {
            store.put("profile.mission.selfRate." + slug(domain),
                    new JSONObject().put("level", Math.max(0, Math.min(3, level))).put("at", now).toString());
        } catch (Exception ignored) {
            // A failed self-rate write must not break Profile rendering.
        }
    }

    static int selfRate(KeyValueStore store, String domain) {
        if (store == null) return -1;
        try {
            JSONObject o = new JSONObject(store.get("profile.mission.selfRate." + slug(domain), "{}"));
            return o.has("level") ? o.optInt("level", -1) : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    /** Weekly-focus producer: the planner's weeklyFocusIds had no writer before this lane. */
    static void setWeeklyFocus(KeyValueStore store, Mission mission, long now) {
        if (store == null || mission == null) return;
        try {
            store.put(WEEKLY_FOCUS_KEY, new JSONObject()
                    .put("domain", mission.domain).put("task", mission.task)
                    .put("page", mission.page).put("setAt", now)
                    .put("expiresAt", now + 7 * DAY_MS).toString());
        } catch (Exception e) {
                android.util.Log.w("TrequoCode", "Weekly focus not saved: "
                        + e.getClass().getSimpleName());
            }
    }

    /**
     * Completion writes evidence — a completeness record (judged=false), never a
     * quality level, so it moves coverage/n, not the judged radius.
     */
    static int recordMissionCompletion(KeyValueStore store, Mission mission, long now) {
        if (store == null || mission == null) return 0;
        try {
            JSONArray all = new JSONArray(store.get(MISSION_EVIDENCE_KEY, "[]"));
            all.put(new JSONObject().put("domain", mission.domain).put("task", mission.task)
                    .put("at", now).put("kind", "mission-completion").put("judged", false)
                    .put("note", "Completeness only — finishing the mission is not a quality grade."));
            store.put(MISSION_EVIDENCE_KEY, all.toString());
            return all.length();
        } catch (Exception e) {
            return 0;
        }
    }

    static int missionCompletions(KeyValueStore store, String domain) {
        if (store == null) return 0;
        try {
            JSONArray all = new JSONArray(store.get(MISSION_EVIDENCE_KEY, "[]"));
            int count = 0;
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.optJSONObject(i);
                if (o != null && slug(domain).equals(slug(o.optString("domain")))) count++;
            }
            return count;
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * Records a real snapshot of today's radii and returns the previous stored
     * snapshot's radii as the ghost polygon (empty when none exists). Snapshots
     * start now; history is never backfilled or invented. A new snapshot is
     * appended only when the radius vector changed or a week passed.
     */
    static List<Float> recordSnapshotAndGhost(KeyValueStore store, List<Axis> axes, long now) {
        List<Float> ghost = new ArrayList<>();
        if (store == null || axes == null || axes.isEmpty()) return ghost;
        try {
            JSONArray all = new JSONArray(store.get(SNAPSHOT_KEY, "[]"));
            JSONArray radii = new JSONArray();
            JSONArray domains = new JSONArray();
            for (Axis axis : axes) {
                domains.put(axis.domain);
                radii.put((double) axis.radius());
            }
            JSONObject last = all.length() == 0 ? null : all.optJSONObject(all.length() - 1);
            boolean changed = last == null || !radii.toString().equals(last.optJSONArray("radii") == null
                    ? "" : last.optJSONArray("radii").toString());
            boolean weekPassed = last != null && now - last.optLong("at", 0) >= 7 * DAY_MS;
            if (changed || weekPassed) {
                if (last != null) ghost = radiiOf(last, axes);
                all.put(new JSONObject().put("at", now).put("domains", domains).put("radii", radii));
                while (all.length() > MAX_SNAPSHOTS) all.remove(0);
                store.put(SNAPSHOT_KEY, all.toString());
            } else if (all.length() >= 2) {
                ghost = radiiOf(all.optJSONObject(all.length() - 2), axes);
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return ghost;
    }

    private static List<Float> radiiOf(JSONObject snapshot, List<Axis> axes) {
        List<Float> out = new ArrayList<>();
        if (snapshot == null) return out;
        JSONArray domains = snapshot.optJSONArray("domains");
        JSONArray radii = snapshot.optJSONArray("radii");
        if (domains == null || radii == null || domains.length() != axes.size()) return out;
        for (int i = 0; i < axes.size(); i++) {
            if (!axes.get(i).domain.equals(domains.optString(i))) return new ArrayList<>();
            out.add((float) radii.optDouble(i, 0));
        }
        return out;
    }
}
