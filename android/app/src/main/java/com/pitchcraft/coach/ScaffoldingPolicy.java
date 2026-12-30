package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shared scaffolding policy for every guided learning surface (Lane S4, 12 Dec 2026).
 *
 * <p>Owner learning model, three stages everywhere: 1 GUIDED (walkthroughs,
 * assistant-coach prompts, predicted-impact hints, worked examples), 2 TRY ON MY OWN
 * (full control, scaffolding removed), 3 FEEDBACK (consequence + debrief). This class
 * owns stage 1 vs 2: how much scaffolding a surface shows for one <em>decision type</em>,
 * driven by scored evidence, not by time served. Stage 3 (feedback/debrief) always runs.
 *
 * <p><b>The rule (the contract other lanes adopt on merge).</b> Evidence is a list of
 * {@link Record}s: one per scored decision, with its decision type, an optional novelty
 * context, and a rubric score 0..10 (decision quality, never outcome — see
 * {@link DecisionDebrief}). For a decision type:
 * <ul>
 *   <li>fewer than {@link #GUIDED_BELOW} (3) scored decisions of that type: {@link Stage#GUIDED}
 *       — prompts and predicted-impact hints shown by default;</li>
 *   <li>{@link #GUIDED_BELOW}..{@link #OWN_FROM}-1 (3–9): {@link Stage#FADING}
 *       — no prompts by default, hints available on demand;</li>
 *   <li>{@link #OWN_FROM} (10) or more <em>and</em> rubric average at or above
 *       {@link #OWN_RUBRIC_AVERAGE} (6.0/10): {@link Stage#OWN} — scaffolding removed,
 *       the coach's calls alone. Ten or more with the average below the threshold stays
 *       FADING: volume alone never graduates anyone, and nobody is sent back to GUIDED
 *       for a rough patch (no guilt, no demotion theatre).</li>
 * </ul>
 *
 * <p><b>New decision type / new context.</b> A first cup final, a first relegation
 * fight, a first red-card crisis is a new <em>context</em> for a known decision type
 * (or a wholly new type, which simply starts at zero evidence). Guidance returns
 * briefly: the first {@link #NOVEL_GUIDED_COUNT} (2) scored decisions in that context
 * are GUIDED whatever the base stage, then it re-fades faster than the first time —
 * if the base type is already OWN, two FADING decisions in the context are enough to
 * return to OWN (4 context decisions total instead of 10); if the base type is not yet
 * OWN, the normal type-level rule applies after the 2 guided ones. Contexts are
 * caller-supplied stable ids ({@link #CONTEXT_CUP_FINAL} etc.); "" / null /
 * {@link #CONTEXT_STANDARD} mean no novelty.
 *
 * <p><b>How a surface uses it.</b>
 * <pre>
 *   List&lt;ScaffoldingPolicy.Record&gt; evidence = ScaffoldingEvidenceStore.records(store);
 *   ScaffoldingPolicy.Stage stage = ScaffoldingPolicy.stageFor(
 *           ScaffoldingPolicy.TYPE_SUBSTITUTION, contextId, evidence);
 *   boolean showPrompts = ScaffoldingPolicy.promptsByDefault(stage);
 *   boolean showHints = ScaffoldingPolicy.hintsVisible(stage, learnerAskedForHint);
 *   // after the debrief scores the decision:
 *   ScaffoldingEvidenceStore.record(store, new ScaffoldingPolicy.Record(
 *           ScaffoldingPolicy.TYPE_SUBSTITUTION, contextId, rubricScore, now, firstAttempt));
 * </pre>
 * Only first-attempt scored decisions should be recorded as evidence (day-scale rule:
 * a same-day retry is practice, not evidence — see {@link DecisionCommitGate}); the
 * store enforces that, this class counts what it is given. Lanes that implemented the
 * same thresholds locally should delete the local copy and call this class on merge;
 * the thresholds above are the single source of truth.
 *
 * <p>Pure Java, no Android, no JSON. Persistence lives in {@link ScaffoldingEvidenceStore}.
 */
final class ScaffoldingPolicy {

    private ScaffoldingPolicy() {
    }

    /** How much scaffolding a surface shows for one decision type right now. */
    enum Stage {
        /** Walkthroughs, assistant-coach prompts, predicted-impact hints, worked examples. */
        GUIDED,
        /** Prompts off by default; predicted-impact hints on demand only. */
        FADING,
        /** Try on my own: full control, scaffolding removed. Feedback still always runs. */
        OWN
    }

    // ---- Decision types (stable ids; surfaces may add their own, same rule applies) ----

    /** Half-time team talk: tone + message. */
    static final String TYPE_HALF_TIME_TALK = "half-time-talk";
    /** A substitution: who, when, and what it costs in rhythm. */
    static final String TYPE_SUBSTITUTION = "substitution";
    /** In-match tactical switch: shape, pressing height, tempo. */
    static final String TYPE_TACTICAL_SWITCH = "tactical-switch";
    /** Set-piece routine choice: delivery, target, rest-defence cost. */
    static final String TYPE_SET_PIECE = "set-piece";
    /** Crisis decision: red card, injury, sudden game-state swing. */
    static final String TYPE_CRISIS = "crisis";
    /** Late game-state decision: chase a goal or protect a lead. */
    static final String TYPE_GAME_STATE = "game-state";
    /** Kick-off approach / starting plan. */
    static final String TYPE_KICK_OFF = "kick-off";

    // ---- Novelty contexts (stable ids; "" means standard, no novelty) ----

    static final String CONTEXT_STANDARD = "";
    static final String CONTEXT_CUP_FINAL = "cup-final";
    static final String CONTEXT_RELEGATION_FIGHT = "relegation-fight";
    static final String CONTEXT_RED_CARD_CRISIS = "red-card-crisis";
    static final String CONTEXT_TITLE_RACE = "title-race";
    static final String CONTEXT_DERBY = "derby";

    // ---- Thresholds (single source of truth; see class Javadoc) ----

    /** Fewer scored decisions of a type than this: GUIDED. */
    static final int GUIDED_BELOW = 3;
    /** At least this many scored decisions (plus the rubric bar): OWN. */
    static final int OWN_FROM = 10;
    /** Rubric average (0..10, decision quality) needed to graduate to OWN. */
    static final double OWN_RUBRIC_AVERAGE = 6.0;
    /** Guided decisions when a known type appears in a new context. */
    static final int NOVEL_GUIDED_COUNT = 2;
    /**
     * Context decisions after which an already-OWN type returns to OWN in a new
     * context: 2 guided + 2 fading. The re-fade is faster than the first fade
     * because the underlying skill is already evidenced.
     */
    static final int NOVEL_OWN_FROM = 4;

    /** One scored decision: the unit of evidence. Immutable. */
    static final class Record {
        /** Decision type id, e.g. {@link #TYPE_SUBSTITUTION}. Never null. */
        final String type;
        /** Novelty context id, "" for standard. Never null. */
        final String context;
        /** Rubric score for decision quality, 0..10. Outcome luck is not scored here. */
        final double rubricScore;
        /** When the decision was scored (epoch ms); 0 when not recorded. */
        final long at;
        /** True when this was a first attempt under the day-scale rule. */
        final boolean firstAttempt;

        Record(String type, String context, double rubricScore, long at, boolean firstAttempt) {
            this.type = type == null ? "" : type.trim();
            this.context = context == null ? "" : context.trim();
            this.rubricScore = Math.max(0.0, Math.min(10.0, rubricScore));
            this.at = Math.max(0L, at);
            this.firstAttempt = firstAttempt;
        }
    }

    /** Evidence summary for one decision type: count + rubric average + stage. */
    static final class Summary {
        final String type;
        final String context;
        final int scored;
        final int scoredInContext;
        /** Rubric average over the type, or -1 when there is no evidence yet. */
        final double rubricAverage;
        final Stage stage;

        Summary(String type, String context, int scored, int scoredInContext,
                double rubricAverage, Stage stage) {
            this.type = type;
            this.context = context;
            this.scored = scored;
            this.scoredInContext = scoredInContext;
            this.rubricAverage = rubricAverage;
            this.stage = stage;
        }

        /** Plain line for the learner, e.g. "Substitutions · guided · 2 scored decisions". */
        String line() {
            return line(false);
        }

        /** German twin of {@link #line()} (german-engine3); numbers identical. */
        String line(boolean german) {
            String label = typeLabel(type, german);
            if (scored == 0) {
                return german
                        ? label + " · geführt · noch keine bewerteten Entscheidungen"
                        : label + " · guided · no scored decisions yet";
            }
            String avg = rubricAverage < 0 ? "" : (german ? " · Bewertungsdurchschnitt " : " · rubric average ")
                    + String.format(java.util.Locale.US, "%.1f", rubricAverage) + "/10";
            if (german) {
                return label + " · " + stageWord(stage, true) + " · " + scored
                        + (scored == 1 ? " bewertete Entscheidung" : " bewertete Entscheidungen") + avg;
            }
            return label + " · " + stageWord(stage) + " · " + scored
                    + " scored decision" + (scored == 1 ? "" : "s") + avg;
        }
    }

    /**
     * The stage for {@code type} in {@code context} given the evidence so far.
     * Records of other types never count; a blank type is always GUIDED (an unknown
     * decision kind gets guidance, never the benefit of the doubt).
     */
    static Stage stageFor(String type, String context, List<Record> evidence) {
        return summarise(type, context, evidence).stage;
    }

    /** Full summary behind {@link #stageFor}, for surfaces that show the evidence. */
    static Summary summarise(String type, String context, List<Record> evidence) {
        String t = type == null ? "" : type.trim();
        String ctx = context == null ? "" : context.trim();
        int scored = 0;
        int inContext = 0;
        double total = 0.0;
        if (evidence != null) {
            for (Record r : evidence) {
                if (r == null || t.isEmpty() || !t.equals(r.type)) continue;
                scored++;
                total += r.rubricScore;
                if (!ctx.isEmpty() && ctx.equals(r.context)) inContext++;
            }
        }
        double average = scored == 0 ? -1.0 : total / scored;
        return new Summary(t, ctx, scored, inContext, average,
                stage(t, ctx, scored, inContext, average));
    }

    private static Stage stage(String type, String context, int scored, int inContext,
                               double average) {
        if (type.isEmpty() || scored < GUIDED_BELOW) return Stage.GUIDED;
        boolean baseOwn = scored >= OWN_FROM && average >= OWN_RUBRIC_AVERAGE;
        if (!context.isEmpty()) {
            // New context for a known type: guidance returns briefly, then re-fades fast.
            if (inContext < NOVEL_GUIDED_COUNT) return Stage.GUIDED;
            if (baseOwn) return inContext >= NOVEL_OWN_FROM ? Stage.OWN : Stage.FADING;
            // Base not yet OWN: fall through to the normal type-level rule.
        }
        if (baseOwn) return Stage.OWN;
        return Stage.FADING;
    }

    /** Assistant-coach prompts / walkthroughs shown without being asked. GUIDED only. */
    static boolean promptsByDefault(Stage stage) {
        return stage == Stage.GUIDED;
    }

    /**
     * Predicted-impact hints: always in GUIDED, on demand in FADING, never in OWN
     * (try on my own means the hint button goes too — feedback after the decision
     * is where the learning lands).
     */
    static boolean hintsVisible(Stage stage, boolean learnerAsked) {
        if (stage == Stage.GUIDED) return true;
        if (stage == Stage.FADING) return learnerAsked;
        return false;
    }

    /** Worked examples (e.g. the worked-example half-time): GUIDED only. */
    static boolean workedExampleVisible(Stage stage) {
        return stage == Stage.GUIDED;
    }

    /** Learner-facing stage word. Never a rank, never a judgement. */
    static String stageWord(Stage stage) {
        return stageWord(stage, false);
    }

    static String stageWord(Stage stage, boolean german) {
        if (stage == Stage.GUIDED) return german ? "gef\u00FChrt" : "guided";
        if (stage == Stage.FADING) {
            return german ? "Hinweise auf Abruf" : "hints on demand";
        }
        return german ? "auf dich gestellt" : "on your own";
    }

    /** Human label for a decision type id; unknown ids are humanised, never hidden. */
    static String typeLabel(String type) {
        return typeLabel(type, false);
    }

    static String typeLabel(String type, boolean german) {
        if (type == null) return german ? "Entscheidung" : "Decision";
        switch (type) {
            case TYPE_HALF_TIME_TALK:
                return german ? "Halbzeitansprache" : "Half-time talk";
            case TYPE_SUBSTITUTION:
                return german ? "Auswechslungen" : "Substitutions";
            case TYPE_TACTICAL_SWITCH:
                return german ? "Taktische Umstellungen" : "Tactical switches";
            case TYPE_SET_PIECE:
                return german ? "Standardsituationen" : "Set-piece routines";
            case TYPE_CRISIS:
                return german ? "Krisenentscheidungen" : "Crisis decisions";
            case TYPE_GAME_STATE:
                return german ? "Sp\u00E4te Spielstand-Entscheidungen"
                        : "Late game-state calls";
            case TYPE_KICK_OFF:
                return german ? "Ansto\u00DFpl\u00E4ne" : "Kick-off plans";
            default:
                String s = type.replace('-', ' ').trim();
                if (s.isEmpty()) return german ? "Entscheidung" : "Decision";
                return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }

    /**
     * Decision type for a simulator moment, from its kind and the chosen option:
     * a fresh-legs option is a substitution wherever it appears; the half-time
     * moment is a team talk; red-card is crisis; chase/protect are game-state;
     * everything else is a tactical switch. Null moment: tactical switch.
     */
    static String typeForMoment(SimMoment moment, String optionId) {
        if (MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS.equals(optionId)) {
            return TYPE_SUBSTITUTION;
        }
        if (moment == null || moment.kind == null) return TYPE_TACTICAL_SWITCH;
        switch (moment.kind) {
            case SimMoment.KIND_HALF_TIME: return TYPE_HALF_TIME_TALK;
            case SimMoment.KIND_RED_CARD: return TYPE_CRISIS;
            case SimMoment.KIND_CHASE:
            case SimMoment.KIND_PROTECT: return TYPE_GAME_STATE;
            case SimMoment.KIND_KICK_OFF: return TYPE_KICK_OFF;
            default: return TYPE_TACTICAL_SWITCH;
        }
    }

    /**
     * Novelty context for a match-setup context string (free text from the setup
     * screen, e.g. "Cup final", "relegation six-pointer"). Recognised stakes map
     * to the CONTEXT_* ids; anything else is standard — guidance never returns
     * for a context the policy does not recognise, and never invents stakes.
     */
    static String contextForMatchContext(String matchContext) {
        if (matchContext == null) return CONTEXT_STANDARD;
        String c = matchContext.toLowerCase(java.util.Locale.US);
        if (c.contains("final")) return CONTEXT_CUP_FINAL;
        if (c.contains("relegation")) return CONTEXT_RELEGATION_FIGHT;
        if (c.contains("derby")) return CONTEXT_DERBY;
        if (c.contains("title")) return CONTEXT_TITLE_RACE;
        return CONTEXT_STANDARD;
    }

    /** Records of one type, oldest first. Defensive copy; never null. */
    static List<Record> ofType(String type, List<Record> evidence) {
        List<Record> out = new ArrayList<>();
        if (evidence != null && type != null) {
            for (Record r : evidence) {
                if (r != null && type.equals(r.type)) out.add(r);
            }
        }
        return Collections.unmodifiableList(out);
    }
}
