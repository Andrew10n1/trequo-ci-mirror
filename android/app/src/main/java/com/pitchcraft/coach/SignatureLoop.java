package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Audit signature loop (14 Dec 2026): pure logic for the one-door
 * problem -> plan -> pitch -> debrief loop. No Android imports, so every
 * rule here is JVM-testable. The plan object is always the existing
 * {@link SessionDesignEngine.Plan}; nothing here invents a parallel model.
 */
final class SignatureLoop {

    private SignatureLoop() {
    }

    // Last-use chip memory (SharedPreferences "pitchcraft", SessionDesignStore.PREFS).
    static final String KEY_BAND = "signature.band";
    static final String KEY_MINUTES = "signature.minutes";
    static final String KEY_SQUAD = "signature.squad";
    /** Problem carried from the debrief answer into the next session's field. */
    static final String KEY_NEXT_PROBLEM = "signature.nextProblem";

    static final int[] MINUTE_OPTIONS = {60, 75, 90, 105};
    static final int[] SQUAD_OPTIONS = {8, 10, 12, 14, 16, 18, 20};
    static final String DEFAULT_BAND = "u15";
    static final int DEFAULT_MINUTES = 75;
    static final int DEFAULT_SQUAD = 12;

    static final String[] DEBRIEF_ANSWERS = {"Yes", "Partly", "No"};
    static final String DEBRIEF_QUESTION = "Did it hold under pressure?";

    /** A stored band id is only trusted when the engine still knows it. */
    static String saneBand(String stored) {
        if (stored != null) {
            for (SessionDesignEngine.AgeBand b : SessionDesignEngine.AGE_BANDS) {
                if (b.id.equals(stored)) return b.id;
            }
        }
        return DEFAULT_BAND;
    }

    static int saneChoice(int stored, int[] options, int fallback) {
        for (int o : options) if (o == stored) return stored;
        return fallback;
    }

    static String bandShortLabel(String bandId) {
        for (SessionDesignEngine.AgeBand b : SessionDesignEngine.AGE_BANDS) {
            if (b.id.equals(bandId)) return b.label;
        }
        return bandId == null ? "" : bandId;
    }

    /** "U14–U16 · 16 · 90" — the brief as numbers, for the door and summary. */
    static String briefLine(String bandId, int squad, int minutes) {
        return bandShortLabel(bandId) + " \u00b7 " + squad + " \u00b7 " + minutes;
    }

    /* ---------- minute rail ---------- */

    /** One rail segment: a step, the unallocated gap, or the over-target tail. */
    static final class Segment {
        final int stepIndex;   // -1 for gap/over
        final int minutes;
        final boolean gap;
        final boolean over;

        Segment(int stepIndex, int minutes, boolean gap, boolean over) {
            this.stepIndex = stepIndex;
            this.minutes = minutes;
            this.gap = gap;
            this.over = over;
        }
    }

    static int totalMinutes(SessionDesignEngine.Plan plan) {
        int total = 0;
        if (plan != null) for (SessionDesignEngine.Step s : plan.steps) total += Math.max(0, s.minutes);
        return total;
    }

    /**
     * Rail segments against the target. Unallocated time is a visible gap
     * segment (never just a sentence); over-target time is its own tail
     * segment so the rail never silently rescales the truth away.
     * Segment minutes always sum to max(total, target) when target > 0.
     */
    static List<Segment> railSegments(SessionDesignEngine.Plan plan, int target) {
        List<Segment> out = new ArrayList<>();
        if (plan == null) return out;
        for (int i = 0; i < plan.steps.size(); i++) {
            out.add(new Segment(i, Math.max(0, plan.steps.get(i).minutes), false, false));
        }
        int total = totalMinutes(plan);
        if (target > 0 && total < target) out.add(new Segment(-1, target - total, true, false));
        if (target > 0 && total > target) out.add(new Segment(-1, total - target, false, true));
        return out;
    }

    static int unallocated(SessionDesignEngine.Plan plan, int target) {
        return target <= 0 ? 0 : target - totalMinutes(plan);
    }

    /** Proportional shares for segments; a tiny segment stays visible. */
    static float[] segmentShares(List<Segment> segments) {
        float[] out = new float[segments == null ? 0 : segments.size()];
        int total = 0;
        if (segments != null) for (Segment s : segments) total += Math.max(0, s.minutes);
        for (int i = 0; i < out.length; i++) {
            out[i] = total <= 0 ? 1f / out.length
                    : Math.max(0.04f, Math.max(0, segments.get(i).minutes) / (float) total);
        }
        return out;
    }

    /* ---------- pitch chapter ---------- */

    /** Chapter advance, clamped: Next on the last chapter stays (debrief shows). */
    static int advance(int index, int delta, int count) {
        if (count <= 0) return 0;
        return Math.max(0, Math.min(count - 1, index + delta));
    }

    static boolean isLastChapter(int index, int count) {
        return count > 0 && index >= count - 1;
    }

    /** The one cue: first coaching point, else the detail's first line. */
    static String cue(SessionDesignEngine.Step step) {
        if (step == null) return "";
        if (step.points != null) {
            for (String p : step.points) {
                if (p != null && !p.trim().isEmpty()) return firstLine(p);
            }
        }
        return firstLine(step.detail);
    }

    /** Setup line: players + coach-written area when present. Never invented. */
    static String setupLine(SessionDesignEngine.Step step) {
        if (step == null) return "";
        StringBuilder sb = new StringBuilder();
        if (step.players != null) sb.append(step.players).append(" players");
        String area = step.coachExtra == null ? null : step.coachExtra.get("area");
        if (area != null && !area.trim().isEmpty()) {
            if (sb.length() > 0) sb.append(" \u00b7 ");
            sb.append(area.trim());
        }
        return sb.toString();
    }

    static String firstLine(String s) {
        if (s == null) return "";
        String t = s.trim();
        int nl = t.indexOf('\n');
        if (nl >= 0) t = t.substring(0, nl).trim();
        return t;
    }

    /* ---------- PDF report from the same Plan ---------- */

    static String reportTitle(SessionDesignEngine.Input input) {
        String problem = input == null ? "" : nz(input.problem).trim();
        return problem.isEmpty() ? "Training session" : "Session \u2014 " + truncate(problem, 64);
    }

    /**
     * Plain-text report built from the designed Plan itself (the object the
     * coach sees on the rail and in pitch mode), so the PDF can never drift
     * from the plan. Minutes, name, setup and cue per step; detail behind
     * the cue line only when it adds something the cue did not say.
     */
    static String report(SessionDesignEngine.Plan plan, SessionDesignEngine.Input input) {
        StringBuilder sb = new StringBuilder();
        sb.append(reportTitle(input)).append("\n");
        if (input != null) {
            sb.append(briefLine(input.band, input.squad, input.minutes)).append(" min\n");
            if (!nz(input.problem).trim().isEmpty()) {
                sb.append("Problem: ").append(input.problem.trim()).append("\n");
            }
        }
        if (plan == null || plan.steps.isEmpty()) {
            sb.append("\nNo steps yet.\n");
            return sb.toString();
        }
        int total = totalMinutes(plan);
        int target = input == null ? 0 : input.minutes;
        sb.append("Total: ").append(total).append(" min");
        if (target > 0) sb.append(" of ").append(target).append(" min target");
        sb.append("\n");
        int at = 0;
        for (int i = 0; i < plan.steps.size(); i++) {
            SessionDesignEngine.Step s = plan.steps.get(i);
            sb.append("\n").append(i + 1).append(". ")
                    .append(nz(s.name).trim().isEmpty() ? "Step" : s.name.trim())
                    .append(" \u2014 ").append(Math.max(0, s.minutes)).append(" min")
                    .append(" (from ").append(at).append("')\n");
            at += Math.max(0, s.minutes);
            String setup = setupLine(s);
            if (!setup.isEmpty()) sb.append("   Setup: ").append(setup).append("\n");
            String cue = cue(s);
            if (!cue.isEmpty()) sb.append("   Cue: ").append(cue).append("\n");
            String detail = nz(s.detail).trim();
            if (!detail.isEmpty() && !detail.equals(cue)) {
                sb.append("   ").append(detail.replace("\n", "\n   ")).append("\n");
            }
        }
        if (target > 0 && total < target) {
            sb.append("\nUnallocated: ").append(target - total).append(" min\n");
        }
        if (!nz(plan.coachObjective).trim().isEmpty()) {
            sb.append("\nObjective (yours): ").append(plan.coachObjective.trim()).append("\n");
        }
        if (!nz(plan.coachSuccess).trim().isEmpty()) {
            sb.append("Success looks like (yours): ").append(plan.coachSuccess.trim()).append("\n");
        }
        return sb.toString();
    }

    /* ---------- debrief loop ---------- */

    static boolean isDebriefAnswer(String answer) {
        for (String a : DEBRIEF_ANSWERS) if (a.equals(answer)) return true;
        return false;
    }

    /**
     * Stores the one-tap answer on the plan's existing fields: the issue
     * debrief line and the coach reflection (both persisted by
     * SessionDesignStore.recordPlan). Re-answering replaces the previous
     * signature line instead of stacking duplicates. Returns the problem
     * text to prefill for the next session ("" when there is none).
     */
    static String applyDebriefAnswer(SessionDesignEngine.Plan plan, String answer, String problem) {
        if (plan == null || !isDebriefAnswer(answer)) return "";
        String line = DEBRIEF_QUESTION + " " + answer + ".";
        plan.debrief = line;
        String reflection = nz(plan.coachReflection).trim();
        StringBuilder kept = new StringBuilder();
        for (String part : reflection.split("\n")) {
            String t = part.trim();
            if (t.isEmpty() || t.startsWith(DEBRIEF_QUESTION)) continue;
            if (kept.length() > 0) kept.append("\n");
            kept.append(t);
        }
        plan.coachReflection = kept.length() == 0 ? line : kept + "\n" + line;
        return nz(problem).trim();
    }

    /** The stored answer for a plan, or "" when unanswered. */
    static String debriefAnswer(SessionDesignEngine.Plan plan) {
        if (plan == null) return "";
        String d = nz(plan.debrief).trim();
        for (String a : DEBRIEF_ANSWERS) {
            if (d.equals(DEBRIEF_QUESTION + " " + a + ".")) return a;
        }
        return "";
    }

    static String timerLabel(long elapsedSeconds, int chapterMinutes) {
        long e = Math.max(0, elapsedSeconds);
        String base = String.format(Locale.ROOT, "%d:%02d", e / 60, e % 60);
        return chapterMinutes > 0 ? base + " / " + chapterMinutes + ":00" : base;
    }

    private static String truncate(String s, int max) {
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, Math.max(0, max - 1)).trim() + "\u2026";
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
