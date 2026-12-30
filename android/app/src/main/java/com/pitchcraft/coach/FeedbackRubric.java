package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Feedback-loop rubric scorer (Lane C, 3 Dec 2026).
 *
 * Scores one written loop answer on four axes, each 0-10, with a one-line note per axis. The
 * scorer is deterministic and local: it checks the written text against the criteria below, with
 * no network, no AI and no invented match data. It is a coaching check on the answer as written,
 * not the Coach K assessor, and its numbers are rubric feedback only.
 *
 * SCORING CRITERIA (each axis 0-10)
 * - observation: stated from logged events only, no cause claimed. Points for a concrete logged
 *   detail: a number (+3), a minute marker (+2), a side named (+1), an event word such as pass,
 *   cross, shot or tackle (+2), a zone such as attacking third or wide (+1). A bare claim with no
 *   logged detail scores 3. Any causal language ("because", "caused", "due to", "led to",
 *   "resulted in", "that's why", "therefore") caps the axis at 4: the observation claims a cause
 *   instead of reporting what was logged.
 * - interpretation: a claim tied to the observation. No claim marker ("suggests", "shows",
 *   "means", "indicates", "reads as", ...) scores 3; a claim that shares no content word with
 *   the observation scores 4; a claim that reuses an observed detail scores 8, and 9 when it is
 *   stated as a reading rather than a fact ("suggests", "could", "might", "looks like").
 * - falsification: a concrete observable that would show the reading wrong. Nothing stated
 *   scores 0. A check named with no observable detail scores 5; a check with a concrete
 *   observable (a number, a minute, a count, an event) scores 8, and 9 when it names what would
 *   make the reading wrong. Text with no test marker at all scores 2.
 * - principle: a stated intended principle. No principle named scores 3 (4 when an action is
 *   stated but no principle behind it). Naming a principle ("principle", "our model", "we aim",
 *   "we want", "intend") scores 7, +1 when it reuses an observed detail, +1 when it names a
 *   concrete action (attack, press, stay compact, overload, cover, track).
 *
 * MAPPING ONTO THE EXISTING SCALES (no second scoring system is invented)
 * The app already assesses on 0-10 scales. The loop axes map onto the practice-assessor scale
 * (api/tutor.js, practice-assessor mode; LearnHub stores it under practice.submissions) and onto
 * the cycle-assessor scale (api/tutor.js, cycle-assessor mode; js/workflow.js):
 *   loop axis      -> practice-assessor key -> cycle-assessor key
 *   observation    -> evidence             -> evidence
 *   interpretation -> application          -> reasoning
 *   falsification  -> reflection           -> transfer
 *   principle      -> specificity          -> application
 * The mapping is what record() stores: the submission rubric uses the practice-assessor keys
 * application/specificity/evidence/reflection, because that is the shape AssessmentHistory reads
 * and LearnHub writes. The cycle-assessor column is the same four ideas in the loop's own
 * assessor vocabulary: evidence is scored only from saved events, transfer only from adaptation
 * to a changed condition, and a falsification test is exactly such a changed-condition probe.
 *
 * PASS RULE (reused, not reinvented)
 * LearnHub (LearnHub.java, practice-assessor reply) passes a submission when application &gt;= 7,
 * evidence &gt;= 7, specificity &gt;= 6 and reflection &gt;= 6. In loop terms that is
 * interpretation &gt;= 7, observation &gt;= 7, principle &gt;= 6 and falsification &gt;= 6.
 * {@link RubricResult#passed()} applies exactly that rule to the mapped axes. A pass only ever
 * means "this written answer met the rubric bar (AI estimate)"; it never sets a mastery level.
 *
 * MASTERY AND RADAR CONTRACTS (preserved)
 * - Mastery levels 0-3 (Developing / Proficient / Master) still move only through the LearnHub
 *   quiz / practice / transfer flow (mastery.&lt;id&gt;); no rubric score here ever writes a
 *   mastery key or claims a level.
 * - The competency radar plots evidence coverage from stored fields, never a raw rubric score
 *   (CompetencyRadarView; ProfileHub caption "EVIDENCE MAP - COVERAGE OF STORED RECORDS, NOT A
 *   SCORE"). record() feeds the radar only by creating a stored evidence record; the score
 *   itself is never drawn as a radius and never presented as mastery. The visual for the score
 *   is FeedbackRubricView, a separate four-axis shape whose radius IS the 0-10 score, labelled
 *   as rubric feedback.
 */
final class FeedbackRubric implements RubricScorer {
    private static final int MAX_SCORE = 10;
    /** How many submissions LearnHub keeps per lesson; record() retains the same window. */
    private static final int KEEP_SUBMISSIONS = 10;
    private static final int MAX_MODULE_TEXT = 80;

    private static final String[] CAUSAL_MARKERS = {
            "because", "caused", "due to", "led to", "resulted in", "that's why", "therefore", "blame",
            "weil", "dadurch", "führte zu", "deshalb", "darum", "verursacht", "aufgrund"
    };
    private static final String[] CLAIM_MARKERS = {
            "means", "shows", "suggests", "indicates", "reads as", "tells us", "points to",
            "i think", "in my view", "i read",
            "bedeutet", "zeigt", "deutet", "meiner ansicht", "ich lese", "spricht dafür"
    };
    private static final String[] QUALIFIERS = {
            "suggests", "could", "might", "looks like", "possibly", "maybe", "seems",
            "könnte", "vielleicht", "scheint", "wirkt wie", "möglicherweise"
    };
    private static final String[] TEST_MARKERS = {
            "if ", "would", "unless", "wrong if", "check", "look for", "watch for", "count",
            "would show", "would expect", "test",
            "wenn ", "würde", "falsch, wenn", "prüfe", "achte auf", "zähle", "widerleg"
    };
    private static final String[] PRINCIPLE_MARKERS = {
            "principle", "our model", "we aim", "we want", "intend", "rule is",
            "prinzip", "unser modell", "wir wollen", "wir zielen", "regel ist"
    };
    private static final String[] ACTION_VERBS = {
            // "keep" mirrors German "halten" (keep rest defence / keep the
            // ball are authored actions); "fallen" / "hält" / "überläd" mirror
            // drop / holds / overloads in the authored trigger and action
            // tables, so a German principle scores its action verb exactly
            // when the English one does (german-debrief parity).
            "attack", "press", "compact", "overload", "cover", "track", "drop", "push", "hold", "stay", "keep",
            "angreif", "pressen", "kompakt", "überlad", "überläd", "absichern", "verfolg",
            "fallen lassen", "fallen", "halten", "hält"
    };
    private static final String[] EVENT_WORDS = {
            "goal", "pass", "shot", "cross", "tackle", "press", "save", "corner", "foul",
            "turnover", "received", "dribble", "header", "clearance",
            "tor", "pass", "schuss", "flanke", "zweikampf", "parade", "ecke", "foul",
            "ballgewinn", "kopfball", "klärt", "dribbling"
    };
    private static final String[] ZONE_WORDS = {
            "third", "wide", "central", "box", "half", "flank", "channel",
            "drittel", "breit", "zentral", "strafraum", "hälfte", "flügel", "halbraum"
    };
    private static final String[] SIDE_WORDS = {"our", "opposition", "us", "them", "their",
            "unser", "gegner", "uns", "ihnen", "ihre"};
    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "the", "and", "was", "were", "with", "from", "that", "this", "their", "they", "them",
            "then", "than", "when", "what", "which", "have", "has", "had", "been", "being", "will",
            "would", "into", "over", "under", "after", "before", "there", "here", "your", "you",
            "because", "caused",
            "und", "war", "waren", "mit", "von", "dass", "dies", "ihre", "sie", "ihnen",
            "dann", "als", "wenn", "was", "welche", "haben", "hat", "hatte", "wird",
            "würde", "über", "unter", "nach", "vor", "dort", "hier", "deine", "weil"
    ));

    /** One scored loop answer: four 0-10 axes, each with a one-line note. */
    static final class RubricResult {
        final int observation;
        final int interpretation;
        final int falsification;
        final int principle;
        final String observationNote;
        final String interpretationNote;
        final String falsificationNote;
        final String principleNote;

        RubricResult(int observation, int interpretation, int falsification, int principle,
                     String observationNote, String interpretationNote,
                     String falsificationNote, String principleNote) {
            this.observation = clamp(observation);
            this.interpretation = clamp(interpretation);
            this.falsification = clamp(falsification);
            this.principle = clamp(principle);
            this.observationNote = observationNote == null ? "" : observationNote;
            this.interpretationNote = interpretationNote == null ? "" : interpretationNote;
            this.falsificationNote = falsificationNote == null ? "" : falsificationNote;
            this.principleNote = principleNote == null ? "" : principleNote;
        }

        /**
         * The LearnHub pass rule on the mapped axes: interpretation (application) &gt;= 7,
         * observation (evidence) &gt;= 7, principle (specificity) &gt;= 6 and
         * falsification (reflection) &gt;= 6. "Passed" here means the written answer met the
         * rubric bar (AI estimate); it is not a coaching qualification and never sets mastery.
         */
        boolean passed() {
            return interpretation >= 7 && observation >= 7 && principle >= 6 && falsification >= 6;
        }

        private static int clamp(int value) {
            return Math.max(0, Math.min(MAX_SCORE, value));
        }
    }

    private final KeyValueStore store;
    /** Display language for axis notes; scoring, keys and thresholds never depend on it. */
    private final boolean german;

    FeedbackRubric(KeyValueStore store) {
        this(store, "de".equals(Locale.getDefault().getLanguage()));
    }

    FeedbackRubric(KeyValueStore store, boolean german) {
        this.store = store;
        this.german = german;
    }

    private String t(String english, String germanText) {
        return german ? germanText : english;
    }

    @Override
    public RubricResult score(String observation, String interpretation,
                              String falsification, String principle) {
        String obs = text(observation);
        String inter = text(interpretation);
        String fals = text(falsification);
        String princ = text(principle);

        int obsScore;
        String obsNote;
        if (obs.isEmpty()) {
            obsScore = 0;
            obsNote = t("No observation stated.", "Keine Beobachtung genannt.");
        } else if (containsAny(lower(obs), CAUSAL_MARKERS)) {
            obsScore = Math.min(observationDetail(obs), 4);
            obsNote = t("Causal claim flagged: states a cause, not only what was logged.",
                    "Ursachenbehauptung markiert: nennt eine Ursache, nicht nur das Protokollierte.");
        } else {
            obsScore = observationDetail(obs);
            obsNote = obsScore >= 8
                    ? t("Grounded in a logged event (minute/detail stated), no cause claimed.",
                            "In einem protokollierten Ereignis verankert (Minute/Detail genannt), keine Ursache behauptet.")
                    : obsScore >= 5
                    ? t("States a logged event but with little detail.",
                            "Nennt ein protokolliertes Ereignis, aber mit wenig Detail.")
                    : t("Vague: no logged event, minute or detail stated.",
                            "Vage: kein protokolliertes Ereignis, keine Minute, kein Detail genannt.");
        }

        int interScore;
        String interNote;
        if (inter.isEmpty()) {
            interScore = 0;
            interNote = t("No interpretation stated.", "Keine Deutung genannt.");
        } else if (!containsAny(lower(inter), CLAIM_MARKERS)) {
            interScore = 3;
            interNote = t("No claim made about what the observation means.",
                    "Keine Aussage darüber, was die Beobachtung bedeutet.");
        } else if (!sharesContentWord(inter, obs)) {
            interScore = 4;
            interNote = t("Claim not tied to the observation.", "Aussage nicht an die Beobachtung gebunden.");
        } else if (containsAny(lower(inter), QUALIFIERS)) {
            interScore = 9;
            interNote = t("Claim tied to the observation, stated as a reading not a fact.",
                    "Aussage an die Beobachtung gebunden, als Deutung formuliert, nicht als Fakt.");
        } else {
            interScore = 8;
            interNote = t("Claim tied to the observation.", "Aussage an die Beobachtung gebunden.");
        }

        int falsScore;
        String falsNote;
        if (fals.isEmpty()) {
            falsScore = 0;
            falsNote = t("No falsification stated: nothing observable would show this wrong.",
                    "Keine Widerlegung genannt: Nichts Beobachtbares würde dies als falsch zeigen.");
        } else if (!containsAny(lower(fals), TEST_MARKERS)) {
            falsScore = 2;
            falsNote = t("States no test: no observable check is named.",
                    "Nennt keinen Test: keine beobachtbare Prüfung genannt.");
        } else if (hasConcreteObservable(fals)) {
            falsScore = (contains(lower(fals), "wrong") || contains(lower(fals), "falsch")) ? 9 : 8;
            falsNote = t("Names an observable that would show the reading wrong.",
                    "Nennt etwas Beobachtbares, das die Deutung als falsch zeigen würde.");
        } else {
            falsScore = 5;
            falsNote = t("Names a check but not an observable one.",
                    "Nennt eine Prüfung, aber keine beobachtbare.");
        }

        int princScore;
        String princNote;
        if (princ.isEmpty()) {
            princScore = 0;
            princNote = t("No principle stated.", "Kein Prinzip genannt.");
        } else if (!containsAny(lower(princ), PRINCIPLE_MARKERS)) {
            if (containsAny(lower(princ), ACTION_VERBS)) {
                princScore = 4;
                princNote = t("States an action but no principle behind it.",
                        "Nennt eine Handlung, aber kein Prinzip dahinter.");
            } else {
                princScore = 3;
                princNote = t("No principle stated.", "Kein Prinzip genannt.");
            }
        } else {
            princScore = 7;
            if (sharesContentWord(princ, obs)) princScore += 1;
            if (containsAny(lower(princ), ACTION_VERBS)) princScore += 1;
            princNote = princScore >= 9
                    ? t("States a principle and ties it to the situation.",
                            "Nennt ein Prinzip und bindet es an die Situation.")
                    : t("States a principle.", "Nennt ein Prinzip.");
        }

        return new RubricResult(obsScore, interScore, falsScore, princScore,
                obsNote, interNote, falsNote, princNote);
    }

    /**
     * Writes the scored exercise as an evidence record in two places, in this order:
     * 1. {@code practice.submissions.<exerciseId>} — one submission in the exact shape LearnHub
     *    writes (module, rubric with the practice-assessor keys, feedback, passed, assessedAt),
     *    last 10 kept. This is the input AssessmentHistory collects, PracticalPortfolioStore
     *    .evidence() counts as assessed/passed attempts, and the competency model's Training
     *    methodology row reads. A passed result also increments {@code practice.<exerciseId>},
     *    exactly as LearnHub does, so ProfileEvidence counts the lesson as applied.
     * 2. {@code portfolio.v1} — a RubricExercise record (exercise id, domain, time, the four
     *    loop scores, passed) appended by PracticalPortfolioStore, so the portfolio itself holds
     *    the scored exercise with its domain.
     * Only the record's presence counts as evidence downstream: the competency radar still plots
     * coverage from stored fields and never plots these scores. Never throws.
     */
    @Override
    public void record(RubricResult result, String exerciseId, String domain) {
        record(result, exerciseId, domain, null);
    }

    /**
     * Records one scored exercise with the data verdict behind it (see
     * {@link RubricScorer#record(FeedbackRubric.RubricResult, String, String,
     * FeedbackDataCheck.Result)}): the verdict word and its summary lines are stored on the
     * portfolio record alongside the rubric scores, so a debrief read back from storage sees
     * them exactly as the in-memory path does. A null check records exactly like the
     * three-argument form. The submission keeps LearnHub's exact shape.
     */
    @Override
    public void record(RubricResult result, String exerciseId, String domain,
                       FeedbackDataCheck.Result check) {
        record(result, exerciseId, domain, check, "");
    }

    /**
     * Records one scored exercise with its track (Lane 6 deepening 5): the global record
     * above, plus the run's weakest axis on the track's own history (see
     * {@link WeakestAxisTracker#recordForTrack}). A blank track id records exactly like
     * the four-argument form. Never throws.
     */
    @Override
    public void record(RubricResult result, String exerciseId, String domain,
                       FeedbackDataCheck.Result check, String trackId) {
        if (result == null || store == null) return;
        String id = exerciseId == null ? "" : exerciseId.trim();
        if (id.isEmpty()) return;
        String module = cleanModule(domain);
        long now = System.currentTimeMillis();
        boolean passed = result.passed();
        try {
            JSONObject rubric = new JSONObject();
            rubric.put("application", result.interpretation);
            rubric.put("specificity", result.principle);
            rubric.put("evidence", result.observation);
            rubric.put("reflection", result.falsification);
            JSONObject submission = new JSONObject();
            submission.put("module", module);
            submission.put("rubric", rubric);
            submission.put("feedback", feedbackLine(result, german));
            submission.put("passed", passed);
            submission.put("assessedAt", now);
            JSONArray attempts = readArray(store.get("practice.submissions." + id, ""));
            JSONArray retained = new JSONArray();
            for (int i = Math.max(0, attempts.length() - (KEEP_SUBMISSIONS - 1)); i < attempts.length(); i++) {
                retained.put(attempts.opt(i));
            }
            retained.put(submission);
            store.put("practice.submissions." + id, retained.toString());
            if (passed) {
                // Typed read/write: practice.<id> is stored as an int by LearnHub. Reading it
                // through get() asks SharedPreferences for a String, which throws
                // ClassCastException and — via the store's drop() defence — DELETES the key,
                // silently resetting the earned count to 1 (J3, 4 Dec 2026; same class as F1).
                int count = store.getInt("practice." + id, 0);
                store.putInt("practice." + id, count + 1);
            }
        } catch (Exception e) {
            android.util.Log.w("TrequoRubric", "Rubric submission not recorded");
            return;
        }
        try {
            PracticalPortfolioStore portfolioStore = new PracticalPortfolioStore(store);
            PracticalPortfolio portfolio = portfolioStore.load();
            PracticalPortfolio.RubricExercise exercise = new PracticalPortfolio.RubricExercise();
            exercise.exerciseId = id;
            exercise.domain = module;
            exercise.at = now;
            exercise.observation = result.observation;
            exercise.interpretation = result.interpretation;
            exercise.falsification = result.falsification;
            exercise.principle = result.principle;
            exercise.passed = passed;
            if (check != null && check.verdict != null) {
                exercise.dataVerdict = normaliseVerdict(check.verdict);
                if (check.lines != null) {
                    for (String line : check.lines) {
                        if (line != null && !line.trim().isEmpty()) {
                            exercise.verdictLines.add(line);
                        }
                    }
                }
            }
            portfolio.rubricExercises.add(exercise);
            portfolioStore.save(portfolio);
        } catch (Exception e) {
            android.util.Log.w("TrequoRubric", "Rubric exercise not saved to portfolio");
        }
        // Lane 6 deepening 4: every recorded run also feeds the weakest-axis tracker,
        // so the next challenge and the next practice task can press on the axis that
        // keeps coming up weakest. Best-effort and last: the record above already
        // landed, and tracking never changes it. Runs that were never recorded (null
        // result, blank id, failed submission above) never count — the early return
        // above skips this tail, so a failed submission feeds neither tracker.
        // Lane 6 deepening 5: the same run also feeds the track's own history, so
        // steering can read the track first.
        try {
            String weakest = WeakestAxisTracker.weakestAxisOf(
                    result.observation, result.interpretation,
                    result.falsification, result.principle);
            WeakestAxisTracker.record(store, weakest);
            WeakestAxisTracker.recordForTrack(store,
                    trackId == null ? "" : trackId, weakest);
        } catch (Exception ignored) {
            // Tracking is best-effort; the record above already landed.
        }
    }

    /**
     * The tracked weakest axis for one track (Lane 6 deepening 5).
     * Never null; empty when nothing has been recorded for that track yet.
     */
    @Override
    public WeakestAxisTracker.Summary weakestAxisSummaryForTrack(String trackId) {
        try {
            return WeakestAxisTracker.readForTrack(store, trackId);
        } catch (Exception ignored) {
            return WeakestAxisTracker.Summary.empty();
        }
    }

    /**
     * The tracked weakest axis across the runs this scorer recorded (Lane 6 deepening 4).
     * Never null; empty when nothing has been recorded yet.
     */
    @Override
    public WeakestAxisTracker.Summary weakestAxisSummary() {
        try {
            return WeakestAxisTracker.read(store);
        } catch (Exception ignored) {
            return WeakestAxisTracker.Summary.empty();
        }
    }

    /**
     * Attaches the stage-2 outcome to the stored portfolio record for one exercise (see
     * {@link RubricScorer#recordChallenge(String, long, Challenger.Challenge, String)}): the
     * Coach K challenge (text + anchor) when one arrived, or the plain unavailable reason
     * when it did not. Matches the record for {@code exerciseId} at {@code at} (the stage-1
     * run time); when no record matches that time exactly, the latest record for the
     * exercise; when there is no record at all, a no-op. Never throws, never invents a
     * challenge. A debrief built from storage before stage 2 landed will not retroactively
     * gain the challenge — debriefs are snapshots, so only runs recorded after this change
     * carry it.
     */
    @Override
    public void recordChallenge(String exerciseId, long at, Challenger.Challenge challenge,
                                String unavailableReason) {
        if (store == null) return;
        String id = exerciseId == null ? "" : exerciseId.trim();
        if (id.isEmpty()) return;
        String reason = unavailableReason == null ? "" : unavailableReason.trim();
        boolean hasChallenge = challenge != null && challenge.text != null
                && !challenge.text.trim().isEmpty();
        if (!hasChallenge && reason.isEmpty()) return; // nothing to attach — leave the record alone.
        try {
            PracticalPortfolioStore portfolioStore = new PracticalPortfolioStore(store);
            PracticalPortfolio portfolio = portfolioStore.load();
            PracticalPortfolio.RubricExercise exact = null;
            PracticalPortfolio.RubricExercise latest = null;
            for (PracticalPortfolio.RubricExercise e : portfolio.rubricExercises) {
                if (e == null || !id.equals(e.exerciseId)) continue;
                latest = e;
                if (e.at == at) exact = e;
            }
            PracticalPortfolio.RubricExercise target = exact != null ? exact : latest;
            if (target == null) return;
            if (hasChallenge) {
                target.challengeText = challenge.text;
                target.challengeAnchor = challenge.anchor == null ? "" : challenge.anchor;
                target.challengeUnavailable = "";
            } else {
                target.challengeText = "";
                target.challengeAnchor = "";
                target.challengeUnavailable = reason;
            }
            portfolioStore.save(portfolio);
        } catch (Exception e) {
            android.util.Log.w("TrequoRubric", "Challenge outcome not saved to portfolio");
        }
    }

    /** Lane A verdict -> the word the debrief counts ("confirmed" / "challenged" / "unavailable"). */
    private static String normaliseVerdict(FeedbackDataCheck.Verdict verdict) {
        if (verdict == FeedbackDataCheck.Verdict.SUPPORTS) return "confirmed";
        if (verdict == FeedbackDataCheck.Verdict.CONTRADICTS) return "challenged";
        return "unavailable";
    }

    /** One line joining the four axis notes, stored as the submission feedback. */
    static String feedbackLine(RubricResult result) {
        return feedbackLine(result, false);
    }

    static String feedbackLine(RubricResult result, boolean german) {
        if (german) {
            return "Beobachtung " + result.observation + "/10: " + result.observationNote
                    + " Deutung " + result.interpretation + "/10: " + result.interpretationNote
                    + " Widerlegung " + result.falsification + "/10: " + result.falsificationNote
                    + " Prinzip " + result.principle + "/10: " + result.principleNote
                    + " (Rubrik-Rückmeldung, kein validiertes Maß.)";
        }
        return "Observation " + result.observation + "/10: " + result.observationNote
                + " Interpretation " + result.interpretation + "/10: " + result.interpretationNote
                + " Falsification " + result.falsification + "/10: " + result.falsificationNote
                + " Principle " + result.principle + "/10: " + result.principleNote
                + " (Rubric feedback, not a validated measure.)";
    }

    /** Logged-detail points for an observation: number, minute, side, event word, zone (max 9). */
    private static int observationDetail(String obs) {
        String low = lower(obs);
        int score = 0;
        if (hasDigit(obs)) score += 3;
        if (low.contains("minute") || low.contains("min ")) score += 2;
        if (containsAny(low, SIDE_WORDS)) score += 1;
        if (containsAny(low, EVENT_WORDS)) score += 2;
        if (containsAny(low, ZONE_WORDS)) score += 1;
        if (score == 0) return 3;
        return Math.min(9, score);
    }

    /** A falsification check is concrete when it names a number, a minute, a count or an event. */
    private static boolean hasConcreteObservable(String text) {
        String low = lower(text);
        return hasDigit(text) || low.contains("minute") || low.contains("min ")
                || low.contains("count") || containsAny(low, EVENT_WORDS);
    }

    /** True when the two texts share a content word (length 4+, not a stopword). */
    private static boolean sharesContentWord(String a, String b) {
        Set<String> aWords = contentWords(a);
        for (String word : contentWords(b)) if (aWords.contains(word)) return true;
        return false;
    }

    private static Set<String> contentWords(String text) {
        Set<String> out = new HashSet<>();
        for (String token : lower(text).split("[^a-zäöüß]+")) {
            if (token.length() >= 4 && !STOPWORDS.contains(token)) out.add(token);
        }
        return out;
    }

    private static boolean hasDigit(String text) {
        for (int i = 0; i < text.length(); i++) if (Character.isDigit(text.charAt(i))) return true;
        return false;
    }

    private static boolean contains(String haystack, String needle) {
        return haystack.contains(needle);
    }

    private static boolean containsAny(String haystack, String[] needles) {
        for (String needle : needles) if (haystack.contains(needle)) return true;
        return false;
    }

    private static String cleanModule(String domain) {
        if (domain == null) return "Training methodology";
        String trimmed = domain.trim();
        if (trimmed.isEmpty()) return "Training methodology";
        return trimmed.length() > MAX_MODULE_TEXT ? trimmed.substring(0, MAX_MODULE_TEXT) : trimmed;
    }

    private static JSONArray readArray(String raw) {
        try {
            return new JSONArray(raw == null || raw.trim().isEmpty() ? "[]" : raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static String lower(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
