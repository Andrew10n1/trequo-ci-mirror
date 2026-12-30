package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-time newspaper report for a SIMULATED match (transform lane 7a, P3-2, 11 Dec 2026).
 *
 * <p>Pure Java, no Android imports. The report covers the simulated match only — every
 * number comes from the stretch log and the final {@link MatchState} values the caller
 * passes in, and every xG number is illustrative (the engine's {@code xgIllustrative*}
 * fields), labelled as such by the view. No real-match score is ever printed here: the
 * fixture is the coach's own training model against a training opponent. The headline
 * is chosen from the result and from what the log shows — a win whose rest defence was
 * never exposed reads differently from a win that leaked chances — and the story line
 * under it is data, not adjectives.
 *
 * <p>The view ({@link MatchdayReportView}) localises the headline and labels through
 * strings.xml; this class returns stable keys and the numbers.
 */
final class MatchdayReport {
    private MatchdayReport() {}

    /** Headline keys; the view maps each to a localised headline in strings.xml. */
    static final String HEADLINE_WIN_CLEAN = "win-clean";
    static final String HEADLINE_WIN_OPEN = "win-open";
    static final String HEADLINE_DRAW_HELD = "draw-held";
    static final String HEADLINE_DRAW_LEAKED = "draw-leaked";
    static final String HEADLINE_LOSS_EXPOSED = "loss-exposed";
    static final String HEADLINE_LOSS_NARROW = "loss-narrow";

    /** The numbers the newspaper prints, all from the stretch log and the final state. */
    static final class Stats {
        int goalsFor;
        int goalsAgainst;
        double xgIllustrativeFor;
        double xgIllustrativeAgainst;
        int triggersFor;
        int triggersAgainst;
        int restDefenceExposed;
        int subsUsed;
        int momentum;
        int stretches;
        int goalsForSecondHalf;
        int goalsAgainstSecondHalf;
        /** Every event of the match, in minute order, for the minute-by-minute column. */
        List<SimEvent> events = new ArrayList<>();
    }

    /**
     * Summarises a finished simulated match. The caller passes the final state's
     * scoreboard values (the log alone cannot know a level/leading/trailing kick-off
     * score); everything else is summed from the log. Second-half goals are counted
     * from stretch events at minute 45 or later.
     */
    static Stats summarise(List<SimStretch> log, int goalsFor, int goalsAgainst,
                           int subsUsed, int momentum) {
        Stats s = new Stats();
        s.goalsFor = Math.max(0, goalsFor);
        s.goalsAgainst = Math.max(0, goalsAgainst);
        s.subsUsed = Math.max(0, Math.min(5, subsUsed));
        s.momentum = Math.max(-5, Math.min(5, momentum));
        if (log != null) {
            for (SimStretch stretch : log) {
                if (stretch == null) continue;
                s.stretches++;
                s.xgIllustrativeFor += stretch.xgIllustrativeFor;
                s.xgIllustrativeAgainst += stretch.xgIllustrativeAgainst;
                s.triggersFor += stretch.triggersFor;
                s.triggersAgainst += stretch.triggersAgainst;
                s.restDefenceExposed += stretch.restDefenceExposed;
                if (stretch.events != null) {
                    for (SimEvent e : stretch.events) {
                        if (e == null) continue;
                        s.events.add(e);
                        if (SimEvent.TYPE_GOAL.equals(e.type) && e.minute >= 45) {
                            if ("us".equals(e.team)) s.goalsForSecondHalf++;
                            else if ("them".equals(e.team)) s.goalsAgainstSecondHalf++;
                        }
                    }
                }
            }
        }
        s.events.sort((a, b) -> Integer.compare(a.minute, b.minute));
        return s;
    }

    /**
     * The headline key for the report. A win reads clean only when the rest defence was
     * never exposed; a loss reads exposed when the log shows the model leaking, narrow
     * when the scoreboard was close and the model mostly held.
     */
    static String headlineKey(Stats s) {
        if (s == null) return HEADLINE_DRAW_HELD;
        if (s.goalsFor > s.goalsAgainst) {
            return s.restDefenceExposed == 0 ? HEADLINE_WIN_CLEAN : HEADLINE_WIN_OPEN;
        }
        if (s.goalsFor == s.goalsAgainst) {
            return s.restDefenceExposed == 0 ? HEADLINE_DRAW_HELD : HEADLINE_DRAW_LEAKED;
        }
        if (s.restDefenceExposed > 0 && s.goalsAgainst - s.goalsFor >= 2) return HEADLINE_LOSS_EXPOSED;
        return HEADLINE_LOSS_NARROW;
    }

    /** "W" / "D" / "L" for the result — the paper's verdict column, not a score. */
    static String resultLetter(Stats s) {
        if (s == null) return "D";
        if (s.goalsFor > s.goalsAgainst) return "W";
        if (s.goalsFor < s.goalsAgainst) return "L";
        return "D";
    }

    /** True when the coach's model won the press in the log (more triggers won than lost). */
    static boolean pressWon(Stats s) {
        return s != null && s.triggersFor > s.triggersAgainst;
    }
}
