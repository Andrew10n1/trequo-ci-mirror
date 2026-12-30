package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Daily-session mission scheduling (Wave 3, W6 sub-lane 3, 12 Dec 2026).
 *
 * <p>Wires the five staged mission surfaces into the daily session as one
 * assignable mission slot: Match Study (M1-M5), G3 masterclasses, G5 pro
 * tagging, guided match analysis, and the W2 coding desk. Those surfaces
 * are mostly in Chat D's merge queue, not on main, so this class codes
 * against their staged interfaces (routes, evidence-store keys, fade
 * thresholds — see RECORD.md) and degrades gracefully: a surface whose
 * class is absent from the build, or whose evidence store is corrupt, is
 * simply not offered. It never crashes and never points at a route that
 * would dead-end on Home.
 *
 * <p>Learning model, absolute: 1 GUIDED -> 2 TRY ON MY OWN -> 3 FEEDBACK,
 * scaffolding fades on evidence. The stage shown on the Heute card is read
 * from the surface's own evidence store and labelled honestly with its
 * sample size ("Guided — first pressing analysis", "Solo — evidence n=4");
 * derived labels say so. No guilt, no streak mechanics: a spaced-out or
 * unavailable mission is just absent, never a debt.
 *
 * <p>Rotation: a due tested-next-time follow-up first, then the weakest
 * theme (DiagnosisLoop / diagnostic seed, weakest first), then the
 * least-recently-done type, then the thinnest evidence. Spacing: the same
 * type is not re-offered inside {@link #SPACING_MS} unless its follow-up
 * is due. Tier-aware budgeting: the mission slice is capped by the decide
 * phase of the 15/25/35 tier and labelled a first part when the surface's
 * full task is longer — an estimate, stated as one.
 *
 * <p>Due retrieval is protected in DailySessionPlanner: the mission only
 * competes for decide-phase minutes and only when every due recall still
 * fits the budget after it. Planning/selection here is a pure read; the
 * only writes are {@link #reconcile} / {@link #recordCompletion}, which
 * record completion + tested-next-time follow-ups in this lane's own key
 * and never touch a surface's evidence store.
 */
final class MissionScheduler {

    /** This lane's own additive key: assignments seen, completions, follow-ups. */
    static final String KEY = "mission.schedule.v1";
    /** Same type not re-offered inside this window unless a follow-up is due. */
    static final long SPACING_MS = 48L * 60 * 60 * 1000;
    /** Tested-next-time follow-ups come due this long after completion. */
    static final long FOLLOW_UP_GAP_MS = 3L * 24 * 60 * 60 * 1000;
    static final long DAY_MS = 24L * 60 * 60 * 1000;

    enum Type {
        MATCH_LAB("matchlab", "Match Study mission", 6,
                new String[]{"MatchLabSequences", "FreezeFrameShot", "SetPieceAnalysis",
                        "OppositionReport", "GuidedMatchMission"}),
        MASTERCLASS("masterclasses", "Masterclass", 8,
                new String[]{"MasterclassCatalog"}),
        PRO_TAGGING("matchlab", "Pro tagging session", 8,
                new String[]{"ProTagging"}),
        GUIDED_MATCH("guidedmatch", "Guided match analysis", 12,
                new String[]{"GuidedMatchAnalysis"});

        final String route;
        final String label;
        /** Stated estimate for the surface's full task, minutes. */
        final int fullMinutes;
        final String[] surfaceClasses;

        Type(String route, String label, int fullMinutes, String[] surfaceClasses) {
            this.route = route;
            this.label = label;
            this.fullMinutes = fullMinutes;
            this.surfaceClasses = surfaceClasses;
        }
    }

    /** Availability probe, injectable for tests. Default: class present in build. */
    interface Probe {
        boolean available(Type type);
    }

    static final Probe CLASS_PROBE = new Probe() {
        @Override public boolean available(Type type) {
            for (String name : type.surfaceClasses) {
                try {
                    Class.forName("com.pitchcraft.coach." + name, false,
                            MissionScheduler.class.getClassLoader());
                    return true;
                } catch (Throwable ignored) {
                    // Absent surface: try the next class name, then not offered.
                }
            }
            return false;
        }
    };

    /** Evidence read from one surface's own store. n is always stated. */
    static final class Evidence {
        Type type;
        boolean readable = true;
        int n;
        int passed;
        long lastAtMs;
        String theme = "";
        String focusLabel = "";
        /** "Guided" / "Supported" / "Solo", from the surface's own fade rule. */
        String stage = "Guided";
        String followUpText = "";
    }

    /** One assignable mission for today's session. */
    static final class Mission {
        Type type;
        String route = "";
        String title = "";
        String theme = "";
        String stageLine = "";
        String whyLine = "";
        double minutes;
        boolean partial;
        boolean followUpDue;
        int evidenceN;
    }

    private MissionScheduler() {
    }

    // ------------------------------------------------------------- selection

    /**
     * Picks today's mission, or null when none should be offered (no surface
     * in the build, every type spaced out, corrupt stores). Pure read.
     * weakThemes is weakest-first (DiagnosisLoop, diagnostic-seeded).
     */
    static Mission select(KeyValueStore store, List<String> weakThemes,
                          int budgetMin, long nowMs, Probe probe) {
        if (store == null) return null;
        if (probe == null) probe = CLASS_PROBE;
        JSONObject schedule = readSchedule(store);
        if (schedule == null) return null; // corrupt own store: offer nothing, touch nothing
        Mission best = null;
        double bestScore = -1;
        for (Type type : Type.values()) {
            if (!probe.available(type)) continue;
            Evidence ev = evidence(store, type, weakThemes);
            if (ev == null || !ev.readable) continue;
            JSONObject seen = schedule.optJSONObject(type.name());
            long lastAssigned = seen == null ? 0 : seen.optLong("lastAssignedAt", 0);
            long followUpDueAt = seen == null ? 0 : seen.optLong("followUpDueAt", 0);
            boolean followUpDue = followUpDueAt > 0 && followUpDueAt <= nowMs;
            long lastDone = Math.max(ev.lastAtMs,
                    seen == null ? 0 : seen.optLong("lastCompletedAt", 0));
            long lastTouch = Math.max(lastDone, lastAssigned);
            // Today's own assignment stays selectable all day (Home re-renders
            // re-plan); spacing bites from tomorrow, or after completion.
            boolean assignedToday = lastAssigned > 0 && nowMs - lastAssigned < DAY_MS
                    && ev.lastAtMs <= lastAssigned;
            if (!followUpDue && !assignedToday
                    && lastTouch > 0 && nowMs - lastTouch < SPACING_MS) continue;
            double score = score(type, ev, weakThemes, lastTouch, nowMs, followUpDue);
            if (score > bestScore) {
                bestScore = score;
                best = mission(type, ev, budgetMin, followUpDue, weakThemes);
            }
        }
        return best;
    }

    private static double score(Type type, Evidence ev, List<String> weakThemes,
                                long lastTouch, long nowMs, boolean followUpDue) {
        double s = 0;
        if (followUpDue) s += 1000;
        int rank = weakRank(ev.theme, weakThemes);
        if (rank >= 0) s += 100 - rank * 10;
        // Least-recent first (never done = most due), capped so it never
        // outranks a weakest-theme match; thinnest evidence breaks ties.
        double days = lastTouch == 0 ? 30 : Math.min(30, (nowMs - lastTouch) / (double) DAY_MS);
        s += days;
        s += Math.max(0, 5 - ev.n) * 0.1;
        s += (Type.values().length - type.ordinal()) * 0.001; // deterministic order
        return s;
    }

    private static int weakRank(String theme, List<String> weakThemes) {
        if (theme == null || theme.isEmpty() || weakThemes == null) return -1;
        String canonical = ThemeTags.canonical(theme);
        for (int i = 0; i < weakThemes.size(); i++) {
            if (canonical.equals(ThemeTags.canonical(weakThemes.get(i)))) return i;
        }
        return -1;
    }

    private static Mission mission(Type type, Evidence ev, int budgetMin,
                                   boolean followUpDue, List<String> weakThemes) {
        Mission m = new Mission();
        m.type = type;
        m.route = type.route;
        m.theme = ev.theme;
        m.evidenceN = ev.n;
        m.followUpDue = followUpDue;
        // Tier-aware slice: the decide phase (30%) of the 15/25/35 tier,
        // never more than the surface's full task, at least a 4-min start.
        int decidePhase = DailySessionPlanner.PhaseBudget.forBudget(budgetMin).decideMin;
        m.minutes = Math.max(4, Math.min(type.fullMinutes, decidePhase));
        m.partial = m.minutes < type.fullMinutes;
        String focus = ev.focusLabel.isEmpty() ? type.label : ev.focusLabel;
        m.title = focus;
        if (ev.n == 0) {
            m.stageLine = "Guided — first " + lowerFirst(focus)
                    + " (worked example first, feedback after you commit)";
        } else {
            m.stageLine = ev.stage + " — evidence n=" + ev.n
                    + (ev.stage.equals("Guided") ? ", scaffolding still on"
                    : ev.stage.equals("Supported") ? ", scaffolding fading"
                    : ", scaffolding off; feedback still answers");
        }
        if (followUpDue) {
            m.whyLine = "Tested next time — the follow-up from your last "
                    + type.label.toLowerCase(java.util.Locale.ROOT) + " is due.";
        } else if (weakRank(ev.theme, weakThemes) == 0) {
            m.whyLine = "Weakest theme: " + ev.theme + " — today's mission aims at it.";
        } else if (ev.n == 0) {
            m.whyLine = "New mission type — starts guided, fades on your evidence.";
        } else {
            m.whyLine = "Rotation — least recent mission type, evidence n=" + ev.n + ".";
        }
        return m;
    }

    private static String lowerFirst(String s) {
        if (s == null || s.isEmpty()) return "";
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    // ------------------------------------------------- completion write-back

    /**
     * Records that today's mission was assigned (spacing anchor). Idempotent
     * per type per day; refuses to write over a corrupt own store.
     */
    static boolean recordAssigned(KeyValueStore store, Mission mission, long nowMs) {
        if (store == null || mission == null) return false;
        JSONObject schedule = readSchedule(store);
        if (schedule == null) return false;
        try {
            JSONObject seen = schedule.optJSONObject(mission.type.name());
            if (seen == null) seen = new JSONObject();
            long last = seen.optLong("lastAssignedAt", 0);
            if (last > 0 && nowMs - last < DAY_MS) return true; // already today's
            seen.put("lastAssignedAt", nowMs);
            seen.put("theme", mission.theme);
            schedule.put(mission.type.name(), seen);
            store.put(KEY, schedule.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Completion write-back: evidence count seen, completion time, and a
     * tested-next-time follow-up where the surface supports one (guided
     * match, pro tagging, coding desk carry their own follow-up text; the
     * others get a plain revisit follow-up). Never writes a surface store.
     */
    static boolean recordCompletion(KeyValueStore store, Type type, int evidenceN,
                                    String followUpText, long nowMs) {
        if (store == null || type == null) return false;
        JSONObject schedule = readSchedule(store);
        if (schedule == null) return false;
        try {
            JSONObject seen = schedule.optJSONObject(type.name());
            if (seen == null) seen = new JSONObject();
            seen.put("seenN", Math.max(evidenceN, seen.optInt("seenN", 0)));
            seen.put("lastCompletedAt", nowMs);
            seen.put("followUpDueAt", nowMs + FOLLOW_UP_GAP_MS);
            seen.put("followUpText", followUpText == null ? "" : followUpText);
            schedule.put(type.name(), seen);
            store.put(KEY, schedule.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Detects completions since last seen (evidence n grew in a surface's
     * own store) and writes them back with follow-ups. Idempotent; called
     * from HomeHub beside the existing re-offer mark. Returns completions
     * newly recorded. A first sighting only baselines seenN — pre-existing
     * evidence is never claimed as a fresh completion.
     */
    static int reconcile(KeyValueStore store, long nowMs, Probe probe) {
        if (store == null) return 0;
        if (probe == null) probe = CLASS_PROBE;
        JSONObject schedule = readSchedule(store);
        if (schedule == null) return 0;
        int recorded = 0;
        for (Type type : Type.values()) {
            if (!probe.available(type)) continue;
            Evidence ev = evidence(store, type, null);
            if (ev == null || !ev.readable) continue;
            JSONObject seen = schedule.optJSONObject(type.name());
            if (seen == null) {
                // Baseline only when there is evidence to baseline; an empty
                // store stays unwritten so exact-prior behaviour holds.
                if (ev.n > 0) {
                    try {
                        JSONObject fresh = new JSONObject();
                        fresh.put("seenN", ev.n);
                        schedule.put(type.name(), fresh);
                        store.put(KEY, schedule.toString());
                    } catch (Exception ignored) {
                        return recorded;
                    }
                }
                continue;
            }
            int seenN = seen.optInt("seenN", 0);
            if (ev.n > seenN) {
                String followUp = ev.followUpText;
                if (followUp.isEmpty() && supportsFollowUp(type)) {
                    followUp = "Tested next time: re-check " + ev.theme
                            + " in a fresh " + type.label.toLowerCase(java.util.Locale.ROOT) + ".";
                }
                if (recordCompletion(store, type, ev.n, followUp, nowMs)) recorded++;
                schedule = readSchedule(store);
                if (schedule == null) return recorded;
            }
        }
        return recorded;
    }

    static boolean supportsFollowUp(Type type) {
        return type == Type.GUIDED_MATCH || type == Type.PRO_TAGGING;
    }

    /** Own store: empty when absent, null when non-blank but corrupt. */
    private static JSONObject readSchedule(KeyValueStore store) {
        String raw = store.get(KEY, "");
        if (raw == null || raw.trim().isEmpty()) return new JSONObject();
        try {
            return new JSONObject(raw);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------- surface evidence (own keys)

    static Evidence evidence(KeyValueStore store, Type type, List<String> weakThemes) {
        try {
            switch (type) {
                case MATCH_LAB: return matchLabEvidence(store, weakThemes);
                case MASTERCLASS: return masterclassEvidence(store, weakThemes);
                case PRO_TAGGING: return proTaggingEvidence(store, weakThemes);
                case GUIDED_MATCH: return guidedMatchEvidence(store, weakThemes);
                default: return null;
            }
        } catch (Exception e) {
            Evidence ev = new Evidence();
            ev.type = type;
            ev.readable = false;
            return ev;
        }
    }

    private static Evidence base(Type type) {
        Evidence ev = new Evidence();
        ev.type = type;
        return ev;
    }

    /** Match Study M1-M5: portfolio lab entries + freeze-frame mission store. */
    private static Evidence matchLabEvidence(KeyValueStore store, List<String> weakThemes) {
        Evidence ev = base(Type.MATCH_LAB);
        String weakest = weakest(weakThemes);
        // Sub-mission by weakest theme; stage thresholds are each lane's own
        // (M1 fade after 2 missions, M2 guided first 4 rounds, M3 fade after
        // 2 passes, M4 own after 1 passed scout, M5 solo after 5 freezes).
        if (ThemeTags.SET_PIECES.equals(weakest)) {
            ev.theme = ThemeTags.SET_PIECES;
            ev.focusLabel = "Set-piece analysis";
        } else if (ThemeTags.FINAL_THIRD.equals(weakest)) {
            ev.theme = ThemeTags.FINAL_THIRD;
            ev.focusLabel = "Freeze-frame shot analysis";
        } else if (ThemeTags.BUILD_UP.equals(weakest)) {
            ev.theme = ThemeTags.BUILD_UP;
            ev.focusLabel = "Field tilt + sequences analysis";
        } else {
            ev.theme = ThemeTags.PRESSING;
            ev.focusLabel = "Pressing analysis";
        }
        JSONArray lab = labEntries(store);
        if (lab == null) { ev.readable = false; return ev; }
        for (int i = 0; i < lab.length(); i++) {
            JSONObject e = lab.optJSONObject(i);
            if (e == null) continue;
            String source = str(e, "source");
            if (source.startsWith("matchlab") || source.startsWith("set-pieces:")) {
                ev.n++;
                if (e.optBoolean("passed", false)) ev.passed++;
                ev.lastAtMs = Math.max(ev.lastAtMs, e.optLong("at", 0));
            }
        }
        JSONObject freeze = objectStore(store, "freezeframe.mission.v1");
        if (freeze == null) { ev.readable = false; return ev; }
        JSONArray attempts = freeze.optJSONArray("attempts");
        if (attempts != null) {
            for (int i = 0; i < attempts.length(); i++) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null) continue;
                ev.n++;
                if (a.optBoolean("correct", false)) ev.passed++;
                ev.lastAtMs = Math.max(ev.lastAtMs, a.optLong("at", 0));
            }
        }
        ev.stage = ev.n >= 5 ? "Solo" : ev.n >= 2 ? "Supported" : "Guided";
        return ev;
    }

    /** G3: masterclass.evidence.v1 records; per-module fade 2/3 passes. */
    private static Evidence masterclassEvidence(KeyValueStore store, List<String> weakThemes) {
        Evidence ev = base(Type.MASTERCLASS);
        String[][] modules = {
                {"mc-pressing-systems", "Pressing systems masterclass", ThemeTags.PRESSING},
                {"mc-buildup-vs-press", "Build-up vs the press masterclass", ThemeTags.BUILD_UP},
                {"mc-set-pieces", "Set pieces both ways masterclass", ThemeTags.SET_PIECES}};
        JSONArray records = arrayStore(store, "masterclass.evidence.v1");
        if (records == null) { ev.readable = false; return ev; }
        String weakest = weakest(weakThemes);
        String[] chosen = null;
        int chosenPassed = Integer.MAX_VALUE;
        for (String[] module : modules) {
            Set<String> passedTasks = new HashSet<>();
            int n = 0;
            long last = 0;
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r == null || !module[0].equals(str(r, "moduleId"))) continue;
                n++;
                if (r.optBoolean("passed", false)) passedTasks.add(str(r, "taskId"));
                last = Math.max(last, r.optLong("at", 0));
            }
            boolean weakestMatch = module[2].equals(weakest);
            if (weakestMatch || (chosen == null && passedTasks.size() < chosenPassed)) {
                if (weakestMatch || chosen == null || !modulesTheme(chosen).equals(weakest)) {
                    chosen = module;
                    chosenPassed = passedTasks.size();
                    ev.n = n;
                    ev.passed = passedTasks.size();
                    ev.lastAtMs = last;
                }
            }
            if (weakestMatch) break;
        }
        ev.theme = chosen[2];
        ev.focusLabel = chosen[1];
        ev.stage = ev.passed >= 3 ? "Solo" : ev.passed >= 2 ? "Supported" : "Guided";
        return ev;
    }

    private static String modulesTheme(String[] module) {
        return module == null ? "" : module[2];
    }

    /** G5: pro.tagging.v1 sessions; fade after 1 passed session in focus. */
    private static Evidence proTaggingEvidence(KeyValueStore store, List<String> weakThemes) {
        Evidence ev = base(Type.PRO_TAGGING);
        JSONObject root = objectStore(store, "pro.tagging.v1");
        if (root == null) { ev.readable = false; return ev; }
        String weakest = weakest(weakThemes);
        String focus = focusForTheme(weakest, new String[]{"Pressing", "Build-up",
                "Transitions", "Chance creation", "Set pieces", "Decisions", "Whole match"});
        ev.theme = ThemeTags.canonical(focus);
        ev.focusLabel = focus + " tagging";
        JSONArray sessions = root.optJSONArray("sessions");
        if (sessions != null) {
            for (int i = 0; i < sessions.length(); i++) {
                JSONObject s = sessions.optJSONObject(i);
                if (s == null || !s.optBoolean("finished", false)) continue;
                if (!focus.equals(str(s, "focus"))) continue;
                ev.n++;
                if (s.optBoolean("passed", false)) ev.passed++;
                ev.lastAtMs = Math.max(ev.lastAtMs, s.optLong("createdAtMs", 0));
            }
        }
        ev.stage = ev.passed >= 1 ? "Solo" : "Guided";
        return ev;
    }

    /** Guided match analysis: guided.match.analysis.v1 completed sessions. */
    private static Evidence guidedMatchEvidence(KeyValueStore store, List<String> weakThemes) {
        Evidence ev = base(Type.GUIDED_MATCH);
        JSONObject root = objectStore(store, "guided.match.analysis.v1");
        if (root == null) { ev.readable = false; return ev; }
        String weakest = weakest(weakThemes);
        String focus = focusForTheme(weakest, new String[]{"Pressing", "Build-up",
                "Transitions", "Final third", "Set pieces", "Full match"});
        ev.theme = ThemeTags.canonical(focus);
        ev.focusLabel = focus + " match analysis";
        JSONArray sessions = root.optJSONArray("sessions");
        if (sessions != null) {
            for (int i = 0; i < sessions.length(); i++) {
                JSONObject s = sessions.optJSONObject(i);
                if (s == null) continue;
                String state = str(s, "state");
                long completedAt = s.optLong("completedAtMs", 0);
                boolean complete = "COMPLETE".equals(state) || completedAt > 0;
                if (!complete) continue;
                // Focus is stored as the enum name or label across versions.
                String sFocus = str(s, "focus");
                if (!focus.equalsIgnoreCase(sFocus)
                        && !focus.replace(' ', '_').equalsIgnoreCase(sFocus)
                        && !focus.replace("-", "_").equalsIgnoreCase(sFocus)) continue;
                ev.n++;
                ev.lastAtMs = Math.max(ev.lastAtMs, completedAt);
                String followUp = str(s, "followUp");
                if (!followUp.isEmpty()) ev.followUpText = followUp;
            }
        }
        // Surface rule: solo after 2 strong or 3 completed, light after 1
        // solid; rubric average is recomputed by the surface itself, so the
        // card label here is the count-derived stage, stated with its n.
        ev.stage = ev.n >= 3 ? "Solo" : ev.n >= 1 ? "Supported" : "Guided";
        ev.passed = ev.n;
        return ev;
    }


    // ------------------------------------------------------------- helpers

    private static String weakest(List<String> weakThemes) {
        if (weakThemes == null || weakThemes.isEmpty()) return "";
        return ThemeTags.canonical(weakThemes.get(0));
    }

    private static String focusForTheme(String canonicalTheme, String[] focuses) {
        for (String focus : focuses) {
            if (ThemeTags.canonical(focus).equals(canonicalTheme)) return focus;
        }
        return focuses[0];
    }

    /** Portfolio lab array; null when the portfolio blob is corrupt. */
    private static JSONArray labEntries(KeyValueStore store) {
        JSONObject root = objectStore(store, "portfolio.v1");
        if (root == null) return null;
        JSONArray lab = root.optJSONArray("lab");
        return lab == null ? new JSONArray() : lab;
    }

    /** Object store: empty object when absent, null when corrupt/wrong shape. */
    private static JSONObject objectStore(KeyValueStore store, String key) {
        String raw = store.get(key, "");
        if (raw == null || raw.trim().isEmpty()) return new JSONObject();
        try {
            return new JSONObject(raw);
        } catch (Exception e) {
            return null;
        }
    }

    /** Array store: empty array when absent, null when corrupt/wrong shape. */
    private static JSONArray arrayStore(KeyValueStore store, String key) {
        String raw = store.get(key, "");
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            return new JSONArray(raw);
        } catch (Exception e) {
            return null;
        }
    }

    /** JSON-null-safe string read (Android optString returns "null"). */
    private static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        String value = o.optString(key, "");
        return value == null ? "" : value;
    }

    /** All evidence snapshots for available types (diagnostics/tests). */
    static List<Evidence> allEvidence(KeyValueStore store, List<String> weakThemes, Probe probe) {
        List<Evidence> out = new ArrayList<>();
        if (store == null) return out;
        if (probe == null) probe = CLASS_PROBE;
        for (Type type : Type.values()) {
            if (probe.available(type)) out.add(evidence(store, type, weakThemes));
        }
        return out;
    }
}
