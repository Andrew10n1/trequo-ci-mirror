package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Coach K viva — examiner-style spoken defence of the learner's own decisions
 * (Wave 3, lane W5.1, 12 Dec 2026). Pure logic over {@link KeyValueStore}:
 * no Android, no network, no speech code (that lives in the screen, where the
 * platform recogniser's real states can be shown honestly).
 *
 * <p>Distinct from the two neighbouring lanes, deliberately not duplicating
 * either: the Coach K Socratic thread
 * ({@code upgrade-coachk-thread-2026-12-12}) is a written worked → attempt →
 * challenge → revision loop with its own thread store and verbatim memory —
 * this class writes none of its keys. The G4 mentor layer reviews a session
 * plan and rehearses delivery — this is an examiner defence: one decision,
 * questioned turn by turn, each answer committed before the next question.
 *
 * <p>Learning model: 1 GUIDED (worked viva transcript, labelled an example,
 * plus sentence starters) → 2 TRY ON MY OWN (prompted viva with starters,
 * then unaided) → 3 FEEDBACK (deterministic rubric citing his committed
 * words, Coach K AI examiner questions/judgement kept visibly separate,
 * evidence to the competency record, a "tested next time" follow-up).
 * Scaffolding fades per decision type on rubric evidence, never on opens:
 * a new type always starts guided.
 *
 * <p>Honesty rules enforced here, not just in copy:
 * <ul>
 *   <li>Decision sources are read from stores the app already writes
 *       ({@code decision.v1}, {@code gamelab.results.v1},
 *       {@code match.analysis.v1}, the session-builder keys) and quoted as
 *       his. When nothing readable exists, only canonical scenarios are
 *       offered and every one is labelled hypothetical.</li>
 *   <li>The rubric is a deterministic presence/substance check over the
 *       committed text — claim, evidence, alternative considered,
 *       adjustment — labelled an estimate, never an AI grade. Coach K's
 *       examiner questions and final reading are AI output and are labelled
 *       as such wherever they appear; offline, the deterministic examiner
 *       questions are labelled Trequo's rules, never dressed as Coach K.
 *       There is no fake offline Coach K reply anywhere in this lane.</li>
 *   <li>Voice is a way to draft, not a way to be graded: the raw transcript
 *       is kept beside the committed text, the learner edits before
 *       committing, and grading cites the committed words only. Whether the
 *       transcript was edited is recorded, because transcription errors are
 *       the recogniser's, not the learner's.</li>
 *   <li>This is preparation with an AI examiner. It is not a licence viva,
 *       not observed coaching, and no score here is a qualification.</li>
 * </ul>
 */
final class CoachKViva {

    static final String SESSION_KEY = "viva.session.v1";
    static final String EVIDENCE_KEY = "viva.evidence.v1";
    static final String FOLLOWUP_KEY = "viva.followup.v1";

    /** Opening defence plus up to three follow-ups, then the viva closes. */
    static final int MAX_TURNS = 4;
    /** A defence shorter than this is a fragment, not an answer an examiner can probe. */
    static final int MIN_ANSWER_CHARS = 40;
    private static final int MAX_EVIDENCE = 200;
    private static final int MAX_SOURCE_CHARS = 900;

    static final String HONESTY =
            "AI examiner, spoken or typed. This is preparation for defending your decisions — "
            + "not a licence viva, not observed coaching, and no score here is a qualification. "
            + "The rubric is Trequo's deterministic check of your committed words; Coach K's "
            + "questions and reading are AI output and are labelled as such.";
    static final String VOICE_DISCLOSURE =
            "Voice uses this device's speech-recognition service. Depending on the service, "
            + "audio may be processed online by that service — Trequo asks for offline "
            + "recognition where the device supports it, but cannot guarantee it. "
            + "Transcription mishears names, numbers and tactics words: check and edit the "
            + "transcript before you commit. You are graded on the words you commit, "
            + "never on the raw transcript. Typing always works and counts the same.";
    static final String RUBRIC_LABEL =
            "Deterministic rubric — Trequo's rules checking your committed words for a claim, "
            + "evidence, an alternative considered and an adjustment. An estimate of structure, "
            + "not an AI grade and not an examiner's judgement.";
    static final String AI_LABEL =
            "Coach K (AI examiner) — AI-generated and unverified. It questions the words you "
            + "committed; it did not see the match, the session or you coach.";
    static final String OFFLINE_LABEL =
            "Coach K is unavailable, so these examiner questions come from Trequo's own rules, "
            + "aimed at the weakest part of your last answer. Nothing here is a Coach K reply.";

    private CoachKViva() {
    }

    // ------------------------------------------------------------ decision types

    enum DecisionType {
        DECISION("decision", "Decision Trainer call"),
        SIMULATOR("simulator", "Simulator / GameLab call"),
        MATCH_ANALYSIS("match-analysis", "Match-analysis read"),
        SESSION_PLAN("session-plan", "Session-plan choice"),
        CANONICAL("canonical", "Canonical scenario (hypothetical)");

        final String id;
        final String label;

        DecisionType(String id, String label) {
            this.id = id;
            this.label = label;
        }

        static DecisionType fromId(String id) {
            for (DecisionType t : values()) if (t.id.equals(id)) return t;
            return CANONICAL;
        }
    }

    /** Scaffold level for one decision type. Fades on evidence, per type. */
    enum Scaffold { GUIDED, PROMPTED, UNAIDED }

    // ------------------------------------------------------------ sources

    /** One defensible decision: his own where readable, canonical where not. */
    static final class Candidate {
        DecisionType type = DecisionType.CANONICAL;
        String title = "";
        /** His words / the scenario text, quoted — never paraphrased into fact. */
        String sourceText = "";
        /** Where it came from, with date where the store carries one. */
        String provenance = "";
        boolean hypothetical;
    }

    /** Delegates to {@link CoachKVivaCandidates} (C-13 split, solve-partials 2026-12-22). */
    static List<Candidate> candidates(KeyValueStore kv) {
        return CoachKVivaCandidates.candidates(kv);
    }

    static boolean hasOwnDecision(List<Candidate> candidates) {
        return CoachKVivaCandidates.hasOwnDecision(candidates);
    }

    static List<Candidate> canonicalCandidates() {
        return CoachKVivaCandidates.canonicalCandidates();
    }

    // ------------------------------------------------------------ rubric

    enum Element {
        CLAIM("claim", "Claim — the decision, stated plainly"),
        EVIDENCE("evidence", "Evidence — what you saw or measured"),
        ALTERNATIVE("alternative", "Alternative — what else you considered, and its cost"),
        ADJUSTMENT("adjustment", "Adjustment — what would make you change");

        final String id;
        final String label;

        Element(String id, String label) {
            this.id = id;
            this.label = label;
        }

        static Element fromId(String id) {
            for (Element e : values()) if (e.id.equals(id)) return e;
            return EVIDENCE;
        }
    }

    /** One element's deterministic verdict, citing the committed sentence it rests on. */
    static final class ElementScore {
        Element element;
        int score; // 0 absent, 1 present, 2 present with substance
        String citation = "";
        String nextStep = "";
    }

    static final class Rubric {
        final List<ElementScore> elements = new ArrayList<>();

        int total() {
            int t = 0;
            for (ElementScore e : elements) t += e.score;
            return t;
        }

        int max() {
            return elements.size() * 2;
        }

        int percent() {
            return max() == 0 ? 0 : Math.round(100f * total() / max());
        }

        ElementScore of(Element element) {
            for (ElementScore e : elements) if (e.element == element) return e;
            return null;
        }

        /**
         * The element the examiner challenges next: lowest score, ties broken
         * evidence → alternative → adjustment → claim, because an unsupported
         * claim is the first thing a real examiner pulls on.
         */
        Element weakest() {
            Element[] order = {Element.EVIDENCE, Element.ALTERNATIVE, Element.ADJUSTMENT, Element.CLAIM};
            Element weakest = Element.EVIDENCE;
            int lowest = Integer.MAX_VALUE;
            for (Element e : order) {
                ElementScore s = of(e);
                int score = s == null ? 0 : s.score;
                if (score < lowest) {
                    lowest = score;
                    weakest = e;
                }
            }
            return weakest;
        }

        String summaryLine() {
            StringBuilder sb = new StringBuilder();
            for (ElementScore e : elements) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(e.element.id).append(" ").append(e.score).append("/2");
            }
            return sb.toString();
        }
    }

    private static final Pattern CLAIM = Pattern.compile(
            "(?i)\\b(i (would |will |chose|choose|decided|decide|keep|kept|drop|dropped|press|pressed|switch|switched|bring|brought|start|started|protect|attack|train|trained|build|built)|my (call|decision|choice) is|we (press|drop|switch|build|protect|attack))\\b");
    private static final Pattern CLAIM_SCOPE = Pattern.compile(
            "(?i)\\b(when|if|against|until|for the (next|first|last)|minute|while|once|as long as)\\b");
    private static final Pattern EVIDENCE = Pattern.compile(
            "(?i)\\b(because|since|i saw|we saw|noticed|observed|the cue|trigger|space|overload|outnumber|second ball|cutback|channel|between the lines|their (full|wing|striker|midfield|keeper)|xg|shots?|possession|entries|regains?|duels?|data|numbers?|counted|measured)\\b|\\d");
    private static final Pattern EVIDENCE_STRONG = Pattern.compile(
            "(?i)(\\d+\\s*(%|percent|shots?|regains?|entries|minutes?|times|duels?)|xg|counted|measured|every time|three times|twice)");
    private static final Pattern ALTERNATIVE = Pattern.compile(
            "(?i)\\b(alternative|instead|rather than|other option|considered|could have|option [ab]|trade-?off|cost|risk|downside|but then|the danger|gives them|exposes)\\b");
    private static final Pattern ALTERNATIVE_COST = Pattern.compile(
            "(?i)\\b(cost|risk|downside|danger|exposes|gives them|leaves|but then|trade-?off)\\b");
    private static final Pattern ADJUSTMENT = Pattern.compile(
            "(?i)\\b(if .{3,60}(then|i|we)|would change|change (it|that|to)|adjust|switch to|drop back|stop (pressing|going)|plan b|trigger to change|what would change|once they|when they)\\b");
    private static final Pattern ADJUSTMENT_ACTION = Pattern.compile(
            "(?i)\\b(switch|drop|bring on|substitut|go (direct|long|compact)|press higher|sit off|change (shape|to)|add a|remove)\\b");

    /**
     * Deterministic rubric over one committed answer. Presence earns 1;
     * presence with substance (a number, a cost, a condition plus an action)
     * earns 2. The citation is his own sentence, quoted back — the check
     * never paraphrases him into a stronger answer than he gave.
     */
    static Rubric score(String committed) {
        String text = committed == null ? "" : committed.trim();
        Rubric rubric = new Rubric();
        rubric.elements.add(element(Element.CLAIM, text, CLAIM, CLAIM_SCOPE,
                "State the decision in one plain sentence first: “I would …”."));
        rubric.elements.add(element(Element.EVIDENCE, text, EVIDENCE, EVIDENCE_STRONG,
                "Name what you saw or counted — a cue, a number, a repeated pattern — not just the conclusion."));
        rubric.elements.add(element(Element.ALTERNATIVE, text, ALTERNATIVE, ALTERNATIVE_COST,
                "Name the other option you weighed and what it would have cost."));
        rubric.elements.add(element(Element.ADJUSTMENT, text, ADJUSTMENT, ADJUSTMENT_ACTION,
                "Name the trigger that would make you change, and the change itself."));
        return rubric;
    }

    private static ElementScore element(Element element, String text, Pattern present,
                                        Pattern substance, String nextStep) {
        ElementScore s = new ElementScore();
        s.element = element;
        s.nextStep = nextStep;
        for (String sentence : sentences(text)) {
            if (present.matcher(sentence).find()) {
                s.score = 1;
                s.citation = sentence;
                break;
            }
        }
        if (s.score == 1 && substance.matcher(text).find()) s.score = 2;
        return s;
    }

    static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String part : text.split("(?<=[.!?])\\s+")) {
            String s = part.trim();
            if (!s.isEmpty()) out.add(s);
        }
        if (out.isEmpty() && !text.trim().isEmpty()) out.add(text.trim());
        return out;
    }

    // ------------------------------------------------------------ transcript handling

    /** Normalise a recogniser result or typed draft: collapse whitespace, never rewrite words. */
    static String normalizeTranscript(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("\\s+", " ").trim();
    }

    /**
     * Append a newly recognised segment to the draft being edited. The draft
     * is his to edit; appending never overwrites what he already fixed.
     */
    static String appendSegment(String draft, String segment) {
        String d = draft == null ? "" : draft.trim();
        String s = normalizeTranscript(segment);
        if (s.isEmpty()) return d;
        if (d.isEmpty()) return s;
        String joiner = d.endsWith(".") || d.endsWith("!") || d.endsWith("?") ? " " : ". ";
        return d + joiner + s;
    }

    /** True when the committed text differs from the raw transcript — his edits, recorded as his. */
    static boolean wasEdited(String voiceRaw, String committed) {
        if (voiceRaw == null || voiceRaw.trim().isEmpty()) return false;
        return !normalizeTranscript(voiceRaw).equals(normalizeTranscript(committed));
    }

    /** Why an answer cannot be committed yet, or "" when it can. */
    static String commitProblem(String committed) {
        String text = normalizeTranscript(committed);
        if (text.isEmpty()) return "Say or type your defence first — the examiner needs words to question.";
        if (text.length() < MIN_ANSWER_CHARS) {
            return "That is a fragment (" + text.length() + " characters). A viva answer needs "
                    + "at least " + MIN_ANSWER_CHARS + " — the decision and one reason.";
        }
        return "";
    }

    // ------------------------------------------------------------ session state machine

    enum Phase { AWAITING_DEFENCE, COMPLETE }

    static final class Turn {
        String question = "";
        /** "rules" (Trequo's deterministic examiner) or "coachk" (AI). Never blurred. */
        String questionSource = "rules";
        String committed = "";
        String voiceRaw = "";
        boolean voiceUsed;
        boolean edited;
        Rubric rubric;
        long at;
    }

    static final class Session {
        DecisionType type = DecisionType.CANONICAL;
        String title = "";
        String sourceText = "";
        String provenance = "";
        boolean hypothetical;
        Scaffold scaffold = Scaffold.GUIDED;
        Phase phase = Phase.AWAITING_DEFENCE;
        final List<Turn> turns = new ArrayList<>();
        String pendingQuestion = "";
        String pendingSource = "rules";
        long startedAt;
        long completedAt;
        String aiJudgement = "";

        int percent() {
            int total = 0;
            int max = 0;
            for (Turn t : turns) {
                if (t.rubric == null) continue;
                total += t.rubric.total();
                max += t.rubric.max();
            }
            return max == 0 ? 0 : Math.round(100f * total / max);
        }

        Element weakestOverall() {
            int[] sums = new int[Element.values().length];
            for (Turn t : turns) {
                if (t.rubric == null) continue;
                for (ElementScore e : t.rubric.elements) sums[e.element.ordinal()] += e.score;
            }
            Element[] order = {Element.EVIDENCE, Element.ALTERNATIVE, Element.ADJUSTMENT, Element.CLAIM};
            Element weakest = Element.EVIDENCE;
            int lowest = Integer.MAX_VALUE;
            for (Element e : order) {
                if (sums[e.ordinal()] < lowest) {
                    lowest = sums[e.ordinal()];
                    weakest = e;
                }
            }
            return weakest;
        }
    }

    /** Start a viva on one candidate. The opening question is deterministic and labelled so. */
    static Session start(KeyValueStore kv, Candidate candidate, long now) {
        Session s = new Session();
        s.type = candidate.type;
        s.title = candidate.title;
        s.sourceText = candidate.sourceText;
        s.provenance = candidate.provenance;
        s.hypothetical = candidate.hypothetical;
        s.scaffold = scaffoldFor(kv, candidate.type);
        s.startedAt = now;
        s.pendingQuestion = openingQuestion(candidate);
        s.pendingSource = "rules";
        save(kv, s);
        return s;
    }

    static String openingQuestion(Candidate candidate) {
        switch (candidate.type) {
            case DECISION:
                return "Defend this call. What did you decide, what did you see that made it right, "
                        + "and what was the strongest alternative you rejected?";
            case SIMULATOR:
                return "Your model was stress-tested and this is what it left open. Defend the "
                        + "model: what is it trying to do, where is it exposed, and what would you change first?";
            case MATCH_ANALYSIS:
                return "These are your own observations. Defend the read behind them: what is the "
                        + "opponent doing, what is your evidence, and what would you do about it?";
            case SESSION_PLAN:
                return "Defend this session. What behaviour is it training, why this organisation "
                        + "and progression, and what did you deliberately leave out?";
            case CANONICAL:
            default:
                return "This scenario is hypothetical. Make your decision and defend it: the call, "
                        + "the evidence you are reading, the alternative you rejected, and what "
                        + "would make you change.";
        }
    }

    /**
     * Commit one defence. The rubric scores the committed words; the next
     * question challenges the weakest element of this answer. After
     * {@link #MAX_TURNS} turns the viva closes, evidence is filed and a
     * follow-up task is set. Returns the completed turn, or null when the
     * answer cannot be committed (see {@link #commitProblem}).
     */
    static Turn commit(KeyValueStore kv, Session session, String committed,
                       String voiceRaw, long now) {
        if (session == null || session.phase == Phase.COMPLETE) return null;
        if (!commitProblem(committed).isEmpty()) return null;
        Turn turn = new Turn();
        turn.question = session.pendingQuestion;
        turn.questionSource = session.pendingSource;
        turn.committed = normalizeTranscript(committed);
        turn.voiceRaw = normalizeTranscript(voiceRaw);
        turn.voiceUsed = !turn.voiceRaw.isEmpty();
        turn.edited = wasEdited(turn.voiceRaw, turn.committed);
        turn.rubric = score(turn.committed);
        turn.at = now;
        session.turns.add(turn);
        if (session.turns.size() >= MAX_TURNS) {
            session.phase = Phase.COMPLETE;
            session.completedAt = now;
            session.pendingQuestion = "";
            recordEvidence(kv, session, now);
            setFollowUp(kv, session, now);
        } else {
            session.pendingQuestion = followUpQuestion(turn);
            session.pendingSource = "rules";
        }
        save(kv, session);
        return turn;
    }

    /**
     * The deterministic follow-up: challenge the weakest rubric element of the
     * answer just committed, quoting his words back where the rubric found
     * them. Labelled Trequo's rules wherever shown — never Coach K.
     */
    static String followUpQuestion(Turn turn) {
        Element weakest = turn.rubric.weakest();
        ElementScore score = turn.rubric.of(weakest);
        String quote = score != null && !score.citation.isEmpty()
                ? " You said: “" + clip(score.citation, 160) + "”" : "";
        switch (weakest) {
            case CLAIM:
                return "I still do not have your decision in one sentence." + quote
                        + " State it plainly: what exactly do you do, and from when?";
            case EVIDENCE:
                return "That is a conclusion looking for its evidence." + quote
                        + " What did you actually see or count — which cue, how often, where on the pitch?";
            case ALTERNATIVE:
                return "You have defended one option as if it were the only one." + quote
                        + " What was the strongest alternative, and what would it have cost you?";
            case ADJUSTMENT:
            default:
                return "Every plan meets a moment it stops working." + quote
                        + " What is the trigger that tells you to change, and what do you change to?";
        }
    }

    /**
     * Replace the pending deterministic question with a Coach K examiner
     * question the learner asked for. The source flips to "coachk" so the
     * label on screen and in the record stays true.
     */
    static void acceptAiQuestion(KeyValueStore kv, Session session, String aiQuestion) {
        if (session == null || session.phase == Phase.COMPLETE) return;
        String q = normalizeTranscript(aiQuestion);
        if (q.isEmpty()) return;
        session.pendingQuestion = q;
        session.pendingSource = "coachk";
        save(kv, session);
    }

    /** Prompt for Coach K as examiner: one question, grounded in committed words only. */
    static String examinerPrompt(Session session) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are Coach K acting as an examiner in a practice viva. This is preparation, "
                + "not a licence assessment. Ask exactly ONE follow-up question that challenges "
                + "the weakest part of the learner's last committed answer. Quote their words "
                + "where you challenge them. Do not grade, do not answer your own question, do "
                + "not invent match facts, players or data that are not in the text below.\n\n");
        sb.append("Decision under examination: ").append(session.title).append("\n");
        sb.append(session.hypothetical ? "The scenario is hypothetical.\n" : "This is the learner's own recorded decision.\n");
        sb.append("Source: ").append(session.sourceText).append("\n\n");
        for (Turn t : session.turns) {
            sb.append("Examiner: ").append(t.question).append("\n");
            sb.append("Learner (committed words): ").append(t.committed).append("\n");
            if (t.rubric != null) {
                sb.append("Deterministic rubric (Trequo's rules, not your grade): ")
                        .append(t.rubric.summaryLine())
                        .append(" · weakest: ").append(t.rubric.weakest().id).append("\n");
            }
        }
        return sb.toString();
    }

    /** Prompt for Coach K's closing reading, kept apart from the deterministic rubric. */
    static String judgementPrompt(Session session) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are Coach K giving a closing reading of a practice viva. This is "
                + "preparation, not a licence assessment, and your reading sits beside — never "
                + "replaces — the deterministic rubric. Reply with exactly these three headed "
                + "sections: Strength / Gap / Next test. Ground every claim in the learner's "
                + "committed words below, quoted. Invent no match facts or data.\n\n");
        sb.append("Decision under examination: ").append(session.title).append("\n");
        sb.append("Source: ").append(session.sourceText).append("\n\n");
        for (Turn t : session.turns) {
            sb.append("Examiner: ").append(t.question).append("\n");
            sb.append("Learner (committed words): ").append(t.committed).append("\n");
        }
        return sb.toString();
    }

    /** True when an AI closing reading really carries the three headed sections. */
    static boolean hasJudgementSections(String reply) {
        if (reply == null) return false;
        String lower = reply.toLowerCase(Locale.ROOT);
        return lower.contains("strength") && lower.contains("gap") && lower.contains("next test");
    }

    static void abandon(KeyValueStore kv) {
        if (kv != null) kv.put(SESSION_KEY, "");
    }

    // ------------------------------------------------------------ persistence

    static void save(KeyValueStore kv, Session s) {
        if (kv == null || s == null) return;
        try {
            JSONArray turns = new JSONArray();
            for (Turn t : s.turns) {
                JSONObject o = new JSONObject()
                        .put("question", t.question)
                        .put("questionSource", t.questionSource)
                        .put("committed", t.committed)
                        .put("voiceRaw", t.voiceRaw)
                        .put("voiceUsed", t.voiceUsed)
                        .put("edited", t.edited)
                        .put("at", t.at);
                if (t.rubric != null) {
                    JSONObject r = new JSONObject();
                    for (ElementScore e : t.rubric.elements) r.put(e.element.id, e.score);
                    o.put("rubric", r);
                }
                turns.put(o);
            }
            JSONObject root = new JSONObject()
                    .put("type", s.type.id)
                    .put("title", s.title)
                    .put("sourceText", s.sourceText)
                    .put("provenance", s.provenance)
                    .put("hypothetical", s.hypothetical)
                    .put("scaffold", s.scaffold.name())
                    .put("phase", s.phase.name())
                    .put("pendingQuestion", s.pendingQuestion)
                    .put("pendingSource", s.pendingSource)
                    .put("startedAt", s.startedAt)
                    .put("completedAt", s.completedAt)
                    .put("aiJudgement", s.aiJudgement)
                    .put("turns", turns);
            kv.put(SESSION_KEY, root.toString());
        } catch (Exception ignored) {
            // Persistence failure must not break the viva in progress.
        }
    }

    /** The in-progress (or last completed) viva, or null when none/corrupt. */
    static Session load(KeyValueStore kv) {
        if (kv == null) return null;
        String raw = kv.get(SESSION_KEY, "");
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(raw);
            Session s = new Session();
            s.type = DecisionType.fromId(str(root, "type"));
            s.title = str(root, "title");
            s.sourceText = str(root, "sourceText");
            s.provenance = str(root, "provenance");
            s.hypothetical = root.optBoolean("hypothetical", false);
            try {
                s.scaffold = Scaffold.valueOf(str(root, "scaffold"));
            } catch (Exception ignored) {
                s.scaffold = Scaffold.GUIDED;
            }
            s.phase = "COMPLETE".equals(str(root, "phase")) ? Phase.COMPLETE : Phase.AWAITING_DEFENCE;
            s.pendingQuestion = str(root, "pendingQuestion");
            s.pendingSource = "coachk".equals(str(root, "pendingSource")) ? "coachk" : "rules";
            s.startedAt = root.optLong("startedAt", 0);
            s.completedAt = root.optLong("completedAt", 0);
            s.aiJudgement = str(root, "aiJudgement");
            JSONArray turns = root.optJSONArray("turns");
            for (int i = 0; turns != null && i < turns.length(); i++) {
                JSONObject o = turns.optJSONObject(i);
                if (o == null) continue;
                Turn t = new Turn();
                t.question = str(o, "question");
                t.questionSource = "coachk".equals(str(o, "questionSource")) ? "coachk" : "rules";
                t.committed = str(o, "committed");
                t.voiceRaw = str(o, "voiceRaw");
                t.voiceUsed = o.optBoolean("voiceUsed", false);
                t.edited = o.optBoolean("edited", false);
                t.at = o.optLong("at", 0);
                // Re-score from the committed words so citations are always
                // derived from what he committed, never from stored scores.
                t.rubric = score(t.committed);
                s.turns.add(t);
            }
            return s.title.isEmpty() && s.turns.isEmpty() ? null : s;
        } catch (Exception ignored) {
            return null;
        }
    }

    // ------------------------------------------------------------ evidence & follow-up

    static final class Evidence {
        String type = "";
        String title = "";
        boolean hypothetical;
        int percent;
        int turns;
        boolean voiceUsed;
        String weakest = "";
        long at;
    }

    static List<Evidence> evidence(KeyValueStore kv) {
        List<Evidence> out = new ArrayList<>();
        if (kv == null) return out;
        try {
            JSONArray arr = new JSONArray(kv.get(EVIDENCE_KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Evidence e = new Evidence();
                e.type = str(o, "type");
                e.title = str(o, "title");
                e.hypothetical = o.optBoolean("hypothetical", false);
                e.percent = o.optInt("percent", 0);
                e.turns = o.optInt("turns", 0);
                e.voiceUsed = o.optBoolean("voiceUsed", false);
                e.weakest = str(o, "weakest");
                e.at = o.optLong("at", 0);
                out.add(e);
            }
        } catch (Exception ignored) { /* Unreadable viva evidence list reads as empty; it is never repaired or overwritten here. */ }
        return out;
    }

    private static void recordEvidence(KeyValueStore kv, Session s, long now) {
        if (kv == null) return;
        List<Evidence> all = evidence(kv);
        Evidence e = new Evidence();
        e.type = s.type.id;
        e.title = s.title;
        e.hypothetical = s.hypothetical;
        e.percent = s.percent();
        e.turns = s.turns.size();
        for (Turn t : s.turns) if (t.voiceUsed) e.voiceUsed = true;
        e.weakest = s.weakestOverall().id;
        e.at = now;
        all.add(e);
        while (all.size() > MAX_EVIDENCE) all.remove(0);
        JSONArray arr = new JSONArray();
        for (Evidence x : all) {
            try {
                arr.put(new JSONObject()
                        .put("type", x.type).put("title", x.title)
                        .put("hypothetical", x.hypothetical).put("percent", x.percent)
                        .put("turns", x.turns).put("voiceUsed", x.voiceUsed)
                        .put("weakest", x.weakest).put("at", x.at));
            } catch (Exception ex) {
                android.util.Log.w("TrequoCode", "Viva evidence row not recorded: "
                        + ex.getClass().getSimpleName());
            }
        }
        kv.put(EVIDENCE_KEY, arr.toString());
        // A completed viva of the followed-up type is the "tested next time"
        // moment: close the loop here, where the evidence lands.
        JSONObject followUp = readFollowUp(kv);
        if (followUp != null && s.type.id.equals(str(followUp, "type"))
                && followUp.optLong("setAt", 0) < s.startedAt) {
            try {
                followUp.put("testedAt", now);
                kv.put(FOLLOWUP_KEY, followUp.toString());
            } catch (Exception ex) {
                android.util.Log.w("TrequoCode", "Viva follow-up tested-at mark not saved: "
                        + ex.getClass().getSimpleName());
            }
        }
    }

    /**
     * The follow-up task a completed viva sets: defend the same type again,
     * leading with the weakest element. Written to {@code viva.followup.v1}
     * for the daily session / portfolio to consume — that consumption is the
     * recorded seam (same pattern as the mentor layer's follow-up); the viva
     * page itself surfaces it and closes it when tested.
     */
    private static void setFollowUp(KeyValueStore kv, Session s, long now) {
        if (kv == null) return;
        Element weakest = s.weakestOverall();
        String text = "Tested next time: defend another " + s.type.label.toLowerCase(Locale.ROOT)
                + " and lead with the " + weakest.id + " — "
                + weakestNextStep(weakest);
        try {
            kv.put(FOLLOWUP_KEY, new JSONObject()
                    .put("text", text)
                    .put("type", s.type.id)
                    .put("weakest", weakest.id)
                    .put("setAt", now)
                    .put("testedAt", 0)
                    .toString());
        } catch (Exception e) {
                android.util.Log.w("TrequoCode", "Viva follow-up not saved: "
                        + e.getClass().getSimpleName());
            }
    }

    private static String weakestNextStep(Element weakest) {
        switch (weakest) {
            case CLAIM: return "state the decision in one sentence before anything else.";
            case EVIDENCE: return "open with what you saw or counted, not the conclusion.";
            case ALTERNATIVE: return "name the strongest alternative and its cost unprompted.";
            case ADJUSTMENT:
            default: return "name the trigger that would make you change, and the change.";
        }
    }

    private static JSONObject readFollowUp(KeyValueStore kv) {
        if (kv == null) return null;
        try {
            String raw = kv.get(FOLLOWUP_KEY, "");
            return raw == null || raw.trim().isEmpty() ? null : new JSONObject(raw);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** The open "tested next time" task, or "" when none / already tested. */
    static String openFollowUp(KeyValueStore kv) {
        JSONObject f = readFollowUp(kv);
        if (f == null || f.optLong("testedAt", 0) > 0) return "";
        return str(f, "text");
    }

    /**
     * Competency line with sample sizes, for the profile/portfolio surfaces:
     * completed vivas per type, average deterministic percent, and how often
     * each element was the weakest. Counts only filed evidence; n is always
     * shown so a single viva never reads as a level.
     */
    static String competencyLine(KeyValueStore kv, DecisionType type) {
        List<Evidence> mine = new ArrayList<>();
        for (Evidence e : evidence(kv)) if (type.id.equals(e.type)) mine.add(e);
        if (mine.isEmpty()) {
            return type.label + " · no viva evidence yet (n=0) — first defence starts guided.";
        }
        int total = 0;
        int voice = 0;
        for (Evidence e : mine) {
            total += e.percent;
            if (e.voiceUsed) voice++;
        }
        return type.label + " · n=" + mine.size() + " completed viva" + (mine.size() == 1 ? "" : "s")
                + " · deterministic rubric average " + (total / mine.size()) + "%"
                + " · spoken in " + voice + " of " + mine.size()
                + " · last weakest: " + mine.get(mine.size() - 1).weakest + ".";
    }

    // ------------------------------------------------------------ scaffolding

    /**
     * Scaffold for one decision type from its own filed evidence: GUIDED
     * below 2 completed vivas (a new type always starts guided, worked
     * transcript + starters), PROMPTED at 2–4 or while the average is weak
     * (starters only), UNAIDED from 5 at average ≥60%. Volume alone never
     * graduates: five weak defences stay prompted.
     */
    static Scaffold scaffoldFor(KeyValueStore kv, DecisionType type) {
        List<Evidence> mine = new ArrayList<>();
        for (Evidence e : evidence(kv)) if (type.id.equals(e.type)) mine.add(e);
        if (mine.size() < 2) return Scaffold.GUIDED;
        if (mine.size() < 5) return Scaffold.PROMPTED;
        int total = 0;
        for (Evidence e : mine) total += e.percent;
        return total / mine.size() >= 60 ? Scaffold.UNAIDED : Scaffold.PROMPTED;
    }

    static String scaffoldLine(KeyValueStore kv, DecisionType type) {
        int n = 0;
        for (Evidence e : evidence(kv)) if (type.id.equals(e.type)) n++;
        switch (scaffoldFor(kv, type)) {
            case GUIDED:
                return type.label + ": guided — worked viva first, sentence starters on ("
                        + n + " completed).";
            case PROMPTED:
                return type.label + ": prompted — sentence starters on, worked viva on request ("
                        + n + " completed).";
            case UNAIDED:
            default:
                return type.label + ": unaided — scaffolding faded on your evidence ("
                        + n + " completed).";
        }
    }

    /** Sentence starters for the prompted stage, one per rubric element. */
    static String[] starters() {
        return new String[]{
                "My call is …",
                "I saw … / I counted …",
                "The alternative was …, but it would have cost …",
                "If … happens, I will change to …"};
    }

    /**
     * Stage 1 GUIDED: a worked viva transcript. Labelled an example about a
     * hypothetical moment — it models the reasoning moves, it is not his
     * decision and not a model answer to copy.
     */
    static String workedExample() {
        return "Worked example (hypothetical — a made-up moment, shown so you can hear the shape "
                + "of a defence before you give one):\n\n"
                + "Examiner: You are 1–0 up with 20 minutes left and they have added a second "
                + "striker. Defend your call.\n\n"
                + "Defence: “My call is to drop into a compact 4-4-2 and protect the box, because "
                + "their last six attacks all came from direct balls into the channels and we won "
                + "only two of nine second balls in midfield. The alternative was pressing higher "
                + "to kill the game, but our midfield three is tired and pressing would expose the "
                + "space behind the full-backs. If they start finding their free man between the "
                + "lines instead, I will bring on the fresh holding midfielder and switch to a "
                + "back five.”\n\n"
                + "Why it holds: claim first, evidence counted, alternative named with its cost, "
                + "adjustment tied to a trigger. Your viva is scored on those four moves in your "
                + "own words — not on agreeing with this example.";
    }

    // ------------------------------------------------------------ helpers

    /** JSON-null-safe string read (Android optString coerces NULL to "null"). */
    static String str(JSONObject o, String key) {
        return o == null || o.isNull(key) ? "" : o.optString(key, "");
    }

    static String clip(String text) {
        return clip(text, MAX_SOURCE_CHARS);
    }

    static String clip(String text, int max) {
        String t = text == null ? "" : text.trim();
        return t.length() <= max ? t : t.substring(0, max - 1).trim() + "…";
    }

    static String dateSuffix(long atMillis) {
        if (atMillis <= 0) return "";
        return " · " + new SimpleDateFormat("d MMM yyyy", Locale.UK).format(new Date(atMillis));
    }
}
