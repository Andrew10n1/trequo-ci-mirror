package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Feedback-loop orchestrator (Lane D, exercise surfaces, 2026-12-03).
 *
 * <p>One entry point per exercise: {@link #run}. It runs, in order, the data check (Lane A),
 * the rubric (Lane C) and the Coach K challenge (Lane B), and reports the assembled result to
 * the listener in two stages: stage 1 (data verdict + rubric + both visuals) is delivered
 * synchronously on the calling thread, stage 2 (the challenge, or its unavailability) when
 * Coach K answers. The challenge is async and never blocks the data check or the rubric: a
 * missing, failing or silent challenger still delivers stage 1, records the rubric, and ends
 * stage 2 with a plain "Coach K is unavailable" note.
 *
 * <p>Visual-first: the result carries the visual payloads the result view renders — the pitch
 * model (Lane A: dots per event plotted by third, claimed zone, distribution strip, one-line
 * verdict) rendered by {@link FeedbackPitchView}, and the rubric visual (four axis scores) —
 * plus the challenge docked by anchor (Lane B anchor vocabulary). No wall of text, no chat
 * screen. Logged events carry zone + minute only, no x/y, so the pitch plots by third and the
 * claimed third is washed gold; the dot's spot inside its third is schematic (Lane A).
 *
 * <p>Structured and recordable (Lanes E/F): {@link Result} is a plain data object — exerciseId,
 * domain, ranAt, data check result, rubric result, challenge outcome (challenge text + anchor,
 * or the unavailable reason) — with a stable {@link Result#toJson()} so a session debrief
 * (Lane E) or track-level accumulation (Lane F) can aggregate it without parsing UI. Nothing
 * in this class touches Android classes, so it runs on a plain JVM.
 *
 * <p>Collaborator contracts (coded against as delivered; the assembler reconciles drift):
 * <ul>
 *   <li>Data check (Lane A, delivered): static {@code FeedbackDataCheck.check(interpretation,
 *       source)} returning {@code FeedbackDataCheck.Result} with fields {@code verdict} (enum
 *       SUPPORTS/CONTRADICTS/INCONCLUSIVE/TOO_THIN), {@code lines} (List&lt;String&gt;),
 *       {@code steady} (boolean), plus {@code types}, {@code zone} (0/1/2 or -1) and
 *       {@code team} so the pitch plots the same reading. Lane A ships no DataChecker
 *       interface, so this lane defines the one-method {@link DataChecker} interface and the
 *       {@link DataChecker.Adapter} that delegates to the static check — the constructor shape
 *       from the original brief is preserved and the check stays injectable in tests.</li>
 *   <li>Challenger (Lane B, delivered): {@code request(answer, anchor, exerciseContext,
 *       dataLines, cb)} with {@code Challenger.Challenge{text, anchor, isAnchored()}} and
 *       Callback {@code onChallenge(Challenge)} / {@code onUnavailable(String)}; the 4-arg
 *       form is the undocked form (empty anchor). Construction is this lane's job:
 *       {@code new CoachKReasoningChallenge(MainActivity.coachAsk())} — see
 *       {@link #withCoachAsk}. Lane 6 deepening 2 swapped the plain challenger for the
 *       reasoning challenger, so every surface challenges the reasoning behind the
 *       answer (falsification / alternative / mind-changer) instead of the answer alone.</li>
 *   <li>RubricScorer (Lane C, delivered): {@code FeedbackRubric.RubricResult
 *       score(observation, interpretation, falsification, principle)} (four 0-10 ints +
 *       one-line note per axis) and {@code record(RubricResult, exerciseId, domain)};
 *       constructed as {@code new FeedbackRubric(KeyValueStore)} — see {@link #withCoachAsk}.</li>
 * </ul>
 *
 * <p>Implemented, not compiled or run: no Java/Android toolchain, device or CI is available
 * in this environment.
 */
final class FeedbackLoop {

    /** Zone labels for anchors and JSON, index 0 defensive / 1 middle / 2 attacking. */
    static final String[] ZONE_LABELS = {"defensive-third", "middle-third", "attacking-third"};

    /** Where the challenge card docks, resolved from the anchor string. */
    enum DockTarget {
        /** Beside the pitch visual, near the named zone. */
        PITCH_ZONE,
        /** Immediately below the named rubric-axis row. */
        RUBRIC_AXIS,
        /** Beside the exercise / review card as a whole (also the fallback). */
        EXERCISE
    }

    /** Resolved docking for one anchor string, plus the zone / axis it names ("" when none). */
    static final class ResolvedAnchor {
        final DockTarget target;
        /** Zone label for PITCH_ZONE ("defensive-third", "middle-third", "attacking-third"). */
        final String zone;
        /** Axis name for RUBRIC_AXIS ("observation", "interpretation", "falsification", "principle"). */
        final String axis;

        ResolvedAnchor(DockTarget target, String zone, String axis) {
            this.target = target;
            this.zone = zone == null ? "" : zone;
            this.axis = axis == null ? "" : axis;
        }
    }

    /** Rubric visual payload: the four axis scores, ready for bars (Lane C radar/bars). */
    static final class RubricVisual {
        static final String[] LABELS = {"Observation", "Interpretation", "Falsification", "Principle"};
        static final String[] LABELS_DE = {"Beobachtung", "Deutung", "Widerlegung", "Prinzip"};

        static String labelFor(int i, boolean german) {
            return (german ? LABELS_DE : LABELS)[i];
        }
        static final String[] AXES = {"observation", "interpretation", "falsification", "principle"};

        final int[] scores;
        final String[] notes;

        RubricVisual(int[] scores, String[] notes) {
            this.scores = scores.clone();
            this.notes = notes.clone();
        }

        int total() {
            int t = 0;
            for (int s : scores) t += s;
            return t;
        }

        /** Index of the weakest axis (first on a tie), or -1 when there is no rubric. */
        int weakestAxis() {
            int worst = -1;
            for (int i = 0; i < scores.length; i++) {
                if (worst < 0 || scores[i] < scores[worst]) worst = i;
            }
            return worst;
        }
    }

    /**
     * The structured, recordable result (Lanes E/F read this, or {@link #toJson()}).
     * Immutable: arrays are copied on construction, stage 2 is a new Result, never a mutation.
     */
    static final class Result {
        final String exerciseId;
        final String domain;
        /** Epoch millis when stage 1 ran. */
        final long ranAt;
        /** Lane A check result; null when the data check threw (see {@link #dataCheckError}). */
        final FeedbackDataCheck.Result dataCheck;
        /** Non-null only when the data check itself failed; the loop still ran the rubric. */
        final String dataCheckError;
        /** Lane C rubric; null when scoring threw. */
        final FeedbackRubric.RubricResult rubric;
        /** Non-null only when {@code record()} threw; scoring itself still counts. */
        final String rubricRecordError;
        /** Lane A pitch model (dots by third, claimed zone, strip, one-line verdict); null when no check ran. */
        final FeedbackPitchModel.Model pitchModel;
        final RubricVisual rubricVisual;
        /** The anchor this run asked Coach K about ("" = undocked, beside the exercise). */
        final String challengeAnchorRequested;
        /** Lane B challenge once it arrives; null while pending or when unavailable. */
        final Challenger.Challenge challenge;
        /** Plain reason once Coach K is known unavailable; null otherwise. */
        final String challengeUnavailableReason;
        /**
         * The self-contained fallback challenge (Lane 6 deepening 5): written by the app
         * from the kind alone, shown together with the unavailable note when Coach K
         * could not answer — never a Coach K reply, and empty when a real challenge
         * arrived or is still pending.
         */
        final String fallbackChallenge;
        /** True until the challenge or the unavailable note arrives. */
        final boolean challengePending;

        private Result(String exerciseId, String domain, long ranAt,
                       FeedbackDataCheck.Result dataCheck, String dataCheckError,
                       FeedbackRubric.RubricResult rubric, String rubricRecordError,
                       FeedbackPitchModel.Model pitchModel, RubricVisual rubricVisual,
                       String challengeAnchorRequested,
                       Challenger.Challenge challenge, String challengeUnavailableReason,
                       boolean challengePending) {
            this(exerciseId, domain, ranAt, dataCheck, dataCheckError, rubric,
                    rubricRecordError, pitchModel, rubricVisual, challengeAnchorRequested,
                    challenge, challengeUnavailableReason, "", challengePending);
        }

        private Result(String exerciseId, String domain, long ranAt,
                       FeedbackDataCheck.Result dataCheck, String dataCheckError,
                       FeedbackRubric.RubricResult rubric, String rubricRecordError,
                       FeedbackPitchModel.Model pitchModel, RubricVisual rubricVisual,
                       String challengeAnchorRequested,
                       Challenger.Challenge challenge, String challengeUnavailableReason,
                       String fallbackChallenge, boolean challengePending) {
            this.exerciseId = exerciseId;
            this.domain = domain;
            this.ranAt = ranAt;
            this.dataCheck = dataCheck;
            this.dataCheckError = dataCheckError;
            this.rubric = rubric;
            this.rubricRecordError = rubricRecordError;
            this.pitchModel = pitchModel;
            this.rubricVisual = rubricVisual;
            this.challengeAnchorRequested = challengeAnchorRequested == null ? "" : challengeAnchorRequested;
            this.challenge = challenge;
            this.challengeUnavailableReason = challengeUnavailableReason;
            this.fallbackChallenge = fallbackChallenge == null ? "" : fallbackChallenge;
            this.challengePending = challengePending;
        }

        /** Verdict name ("SUPPORTS", "CONTRADICTS", "INCONCLUSIVE", "TOO_THIN"), or "" when no check ran. */
        String verdictName() {
            return dataCheck == null || dataCheck.verdict == null ? "" : String.valueOf(dataCheck.verdict);
        }

        /** Rubric total out of 40, or -1 when no rubric ran. */
        int rubricTotal() {
            return rubricVisual == null ? -1 : rubricVisual.total();
        }

        /** True once the challenge or the unavailable note has arrived (stage 2 complete). */
        boolean isComplete() {
            return !challengePending;
        }

        /** True when a real challenge arrived (as opposed to unavailable). */
        boolean hasChallenge() {
            return challenge != null;
        }

        /** Stage-2 copy carrying the arrived challenge. */
        Result withChallenge(Challenger.Challenge c) {
            return new Result(exerciseId, domain, ranAt, dataCheck, dataCheckError, rubric,
                    rubricRecordError, pitchModel, rubricVisual, challengeAnchorRequested, c, null, "", false);
        }

        /** Stage-2 copy carrying the unavailable note. No fallback: the challenge never arrived. */
        Result withUnavailable(String reason) {
            return withUnavailable(reason, "");
        }

        /** Stage-2 copy carrying the unavailable note plus the self-contained fallback challenge. */
        Result withUnavailable(String reason, String fallbackChallenge) {
            return new Result(exerciseId, domain, ranAt, dataCheck, dataCheckError, rubric,
                    rubricRecordError, pitchModel, rubricVisual, challengeAnchorRequested, null, reason,
                    fallbackChallenge, false);
        }

        /**
         * Stable JSON for aggregation (Lanes E/F). Keys: exerciseId, domain, ranAt, verdict,
         * verdictSteady, verdictLines, verdictTypes, verdictZone, verdictTeam, dataCheckError,
         * rubric {observation, observationNote, interpretation, interpretationNote, falsification,
         * falsificationNote, principle, principleNote, total}, rubricRecordError, pitch
         * {claimedZone, claimedZoneLabel, claimedType, zoneCounts, zonedTotal, claimedZoneShare,
         * oneLine, steady}, challengeAnchorRequested, challenge {text, anchor} (absent when none),
         * challengeUnavailable (absent when none), challengePending. Absent means null.
         */
        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("exerciseId", exerciseId);
                o.put("domain", domain);
                o.put("ranAt", ranAt);
                o.put("verdict", verdictName());
                o.put("verdictSteady", dataCheck != null && dataCheck.steady);
                JSONArray lines = new JSONArray();
                if (dataCheck != null && dataCheck.lines != null) {
                    for (String l : dataCheck.lines) lines.put(l);
                }
                o.put("verdictLines", lines);
                if (dataCheck != null) {
                    JSONArray types = new JSONArray();
                    if (dataCheck.types != null) {
                        for (String t : dataCheck.types) types.put(t);
                    }
                    o.put("verdictTypes", types);
                    o.put("verdictZone", dataCheck.zone);
                    if (dataCheck.team != null) o.put("verdictTeam", dataCheck.team);
                }
                if (dataCheckError != null) o.put("dataCheckError", dataCheckError);
                if (rubric != null) {
                    JSONObject r = new JSONObject();
                    r.put("observation", rubric.observation);
                    r.put("observationNote", rubric.observationNote);
                    r.put("interpretation", rubric.interpretation);
                    r.put("interpretationNote", rubric.interpretationNote);
                    r.put("falsification", rubric.falsification);
                    r.put("falsificationNote", rubric.falsificationNote);
                    r.put("principle", rubric.principle);
                    r.put("principleNote", rubric.principleNote);
                    r.put("total", rubricTotal());
                    o.put("rubric", r);
                }
                if (rubricRecordError != null) o.put("rubricRecordError", rubricRecordError);
                if (pitchModel != null) {
                    JSONObject p = new JSONObject();
                    p.put("claimedZone", pitchModel.claimedZone);
                    p.put("claimedZoneLabel", pitchModel.claimedZone >= 0 && pitchModel.claimedZone < ZONE_LABELS.length
                            ? ZONE_LABELS[pitchModel.claimedZone] : "");
                    if (pitchModel.claimedType != null) p.put("claimedType", pitchModel.claimedType);
                    p.put("zoneCounts", new JSONArray(Arrays.asList(
                            pitchModel.zoneCounts[0], pitchModel.zoneCounts[1], pitchModel.zoneCounts[2])));
                    p.put("zonedTotal", pitchModel.zonedTotal());
                    p.put("claimedZoneShare", pitchModel.claimedZoneShare());
                    p.put("oneLine", pitchModel.oneLine);
                    p.put("steady", pitchModel.steady);
                    o.put("pitch", p);
                }
                o.put("challengeAnchorRequested", challengeAnchorRequested);
                if (challenge != null) {
                    JSONObject c = new JSONObject();
                    c.put("text", challenge.text);
                    c.put("anchor", challenge.anchor);
                    o.put("challenge", c);
                }
                if (challengeUnavailableReason != null) o.put("challengeUnavailable", challengeUnavailableReason);
                if (fallbackChallenge != null && !fallbackChallenge.isEmpty()) {
                    o.put("fallbackChallenge", fallbackChallenge);
                }
                o.put("challengePending", challengePending);
            } catch (Exception ignored) {
                // toJson is a reporting convenience; a JSON failure must never break the loop.
            }
            return o;
        }
    }

    /** Receives the assembled result in stages: stage 1 immediately, stage 2 when Coach K answers. */
    interface Listener {
        /** Stage 1: data verdict + rubric + both visuals. Delivered synchronously by {@link #run}. */
        void onDataAndRubric(Result result);

        /** Stage 2 (final): the same result plus the challenge, or the unavailable note. */
        void onChallenge(Result result);
    }

    private final DataChecker dataChecker;
    private final Challenger challenger;
    private final RubricScorer rubricScorer;
    private final MatchDataSource source;
    /** Raw logged events the pitch model plots (zone + minute only, no x/y). */
    private final List<MatchDataReport.Event> pitchEvents;
    /**
     * The track this loop records under (Lane 6 deepening 5): "" means the run's domain
     * is the track (the Decision Trainer records under "decision", Match Review under
     * "match-review"). An explicit track id narrows it further where the caller knows it.
     */
    private final String trackId;

    FeedbackLoop(DataChecker dataChecker, Challenger challenger, RubricScorer rubricScorer,
                 MatchDataSource source, List<MatchDataReport.Event> pitchEvents) {
        this(dataChecker, challenger, rubricScorer, source, pitchEvents, "");
    }

    FeedbackLoop(DataChecker dataChecker, Challenger challenger, RubricScorer rubricScorer,
                 MatchDataSource source, List<MatchDataReport.Event> pitchEvents, String trackId) {
        if (dataChecker == null) throw new IllegalArgumentException("DataChecker must not be null.");
        if (rubricScorer == null) throw new IllegalArgumentException("RubricScorer must not be null.");
        if (source == null) throw new IllegalArgumentException("MatchDataSource must not be null.");
        this.dataChecker = dataChecker;
        // A null challenger is allowed: the loop then reports Coach K unavailable (see run()).
        this.challenger = challenger;
        this.rubricScorer = rubricScorer;
        this.source = source;
        this.pitchEvents = pitchEvents == null
                ? Collections.<MatchDataReport.Event>emptyList() : new ArrayList<>(pitchEvents);
        this.trackId = trackId == null ? "" : trackId;
    }

    /** Convenience form with no pitch events (the pitch then plots nothing). */
    FeedbackLoop(DataChecker dataChecker, Challenger challenger, RubricScorer rubricScorer,
                 MatchDataSource source) {
        this(dataChecker, challenger, rubricScorer, source, Collections.<MatchDataReport.Event>emptyList());
    }

    /**
     * Assembly point: builds a loop from the existing Coach K hook. Lane B deliberately did
     * not wire construction; this factory is where it happens. Lane 6 deepening 2 builds the
     * loop with the reasoning challenger ({@link CoachKReasoningChallenge}), so every
     * surface challenges the reasoning behind the answer — the default kind is the
     * alternative reading; the kind is chosen per run by the loop's weakest axis only
     * where a caller asks for it (see {@link CoachKReasoningChallenge#withKind}).
     *
     * @param coach the challenger-mode hook, MainActivity.coachAsk() (mode "challenger" is
     *     hardcoded there); null is tolerated and yields an unavailable challenge, never a crash.
     * @param events the logged match events as a JSONArray (kv "match.events"); null means no log.
     * @param store the store the rubric records into (Lane C: {@code new FeedbackRubric(store)});
     *     null is tolerated — the loop still answers, but recording is skipped.
     */
    static FeedbackLoop withCoachAsk(CoachAsk coach, JSONArray events, KeyValueStore store) {
        return withCoachAsk(coach, events, store, "");
    }

    /**
     * Assembly point with an explicit track id (Lane 6 deepening 5): the loop records
     * each run under this track as well as globally, and steers the challenge from the
     * track's history first. A blank track id behaves exactly like
     * {@link #withCoachAsk(CoachAsk, JSONArray, KeyValueStore)} — the run's domain is
     * the track.
     */
    static FeedbackLoop withCoachAsk(CoachAsk coach, JSONArray events, KeyValueStore store,
                                     String trackId) {
        Challenger c = null;
        if (coach != null) {
            try {
                c = new CoachKReasoningChallenge(coach);
            } catch (Exception ignored) {
                c = null; // construction failure degrades to "Coach K unavailable", never a crash.
            }
        }
        MatchDataReport report;
        List<MatchDataReport.Event> raw;
        try {
            report = MatchDataReport.fromEvents(events);
        } catch (Exception ignored) {
            report = MatchDataReport.of(null);
        }
        try {
            raw = FeedbackPitchModel.events(events);
        } catch (Exception ignored) {
            raw = Collections.emptyList();
        }
        RubricScorer scorer;
        try {
            scorer = new FeedbackRubric(store);
        } catch (Exception ignored) {
            return null; // no scorer, no loop — callers tolerate null via safeLoop.
        }
        return new FeedbackLoop(new DataChecker.Adapter(), c, scorer,
                new LoggedEventDataSource(report), raw, trackId);
    }

    /**
     * Runs one exercise through the loop. Stage 1 (data check + rubric + visuals) is delivered
     * synchronously to {@code listener} on the calling thread; the challenge is requested
     * afterwards and stage 2 arrives on whatever thread the challenger uses. A null listener is
     * tolerated: the check and the rubric still run and are recorded. Both stages also write
     * to storage at production time (stage 1: data verdict with the rubric scores; stage 2:
     * the challenge, or the unavailable note), so a debrief read back from storage sees them.
     */
    void run(String exerciseId, String domain, String observation, String interpretation,
             String falsification, String principle, String exerciseContext, Listener listener) {
        String id = exerciseId == null ? "" : exerciseId;
        String dom = domain == null ? "" : domain;
        String obs = observation == null ? "" : observation;
        String interp = interpretation == null ? "" : interpretation;
        String fals = falsification == null ? "" : falsification;
        String prin = principle == null ? "" : principle;
        String context = exerciseContext == null ? "" : exerciseContext;
        long now = System.currentTimeMillis();

        // 1. Data check (Lane A) — never lets a failure stop the rubric.
        FeedbackDataCheck.Result check = null;
        String dataError = null;
        try {
            check = dataChecker.check(interp, source);
        } catch (Exception e) {
            dataError = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }

        // 2. Rubric — scored and recorded even when the data check failed, and even when
        //    Coach K is unavailable. A record failure is noted, never thrown.
        FeedbackRubric.RubricResult rubric = null;
        String recordError = null;
        try {
            rubric = rubricScorer.score(obs, interp, fals, prin);
        } catch (Exception ignored) {
            rubric = null;
        }
        if (rubric != null) {
            try {
                // Stage 1 writes the verdict with the scores, so a debrief read back from
                // storage sees it exactly as the in-memory path does. Lane 6 deepening 5:
                // the run is also recorded under its track (this loop's track id, or the
                // run's domain when none was given), so steering can read the track first.
                String track = trackId.isEmpty() ? dom : trackId;
                rubricScorer.record(rubric, id, dom, check, track);
            } catch (Exception e) {
                recordError = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
        }

        // 3. Visual payloads, built from the same check the verdict is about.
        FeedbackPitchModel.Model pitchModel = null;
        try {
            pitchModel = FeedbackPitchModel.from(pitchEvents, check);
        } catch (Exception ignored) {
            pitchModel = null;
        }
        RubricVisual rubricVisual = rubric == null ? null : new RubricVisual(
                new int[]{rubric.observation, rubric.interpretation, rubric.falsification, rubric.principle},
                new String[]{rubric.observationNote, rubric.interpretationNote, rubric.falsificationNote, rubric.principleNote});

        // 4. The anchor this run disputes (Lane B vocabulary; the surface lane owns it).
        String anchor = chooseAnchor(id, dom, check, rubricVisual);

        Result stage1 = new Result(id, dom, now, check, dataError, rubric, recordError,
                pitchModel, rubricVisual, anchor, null, null, true);
        if (listener != null) listener.onDataAndRubric(stage1);

        // 5. Challenge — async, exactly-once stage 2, never blocking stages 1-4 above.
        // Lane 6 deepening 4: when the same axis has been weakest twice running, the
        // challenge goes deeper on that axis instead of repeating the default
        // alternative reading. A reasoning challenger takes the steered kind for this
        // run only; any other challenger keeps its own request path.
        // Lane 6 deepening 5: the fallback challenge is built from the kind this run
        // asked for, so an unavailable Coach K still leaves the learner with the
        // same thinking move to do themselves — labelled as the app's, never as his.
        CoachKReasoningChallenge.Kind steered = steeredKind(rubricVisual, dom);
        final CoachKReasoningChallenge.Kind askedKind = steered != null ? steered
                : (challenger instanceof CoachKReasoningChallenge
                        ? ((CoachKReasoningChallenge) challenger).kind()
                        : CoachKReasoningChallenge.DEFAULT_KIND);
        final String fallback = CoachKReasoningChallenge.fallbackChallenge(askedKind);
        List<String> dataLines = check != null && check.lines != null
                ? new ArrayList<>(check.lines) : Collections.<String>emptyList();
        final Listener out = listener;
        final AtomicBoolean delivered = new AtomicBoolean(false);
        Challenger.Callback cb = new Challenger.Callback() {
            @Override
            public void onChallenge(Challenger.Challenge c) {
                if (!delivered.compareAndSet(false, true)) return;
                if (out != null) out.onChallenge(stage1.withChallenge(c));
                // Stage 2 writes the challenge onto the stored record, so a debrief read
                // back from storage sees it — even with a null listener.
                persistChallenge(id, now, c, null);
            }

            @Override
            public void onUnavailable(String reason) {
                if (!delivered.compareAndSet(false, true)) return;
                String safeReason = reason == null || reason.isEmpty()
                        ? CoachKChallenge.UNAVAILABLE : reason;
                if (out != null) out.onChallenge(stage1.withUnavailable(safeReason, fallback));
                persistChallenge(id, now, null, safeReason);
            }
        };
        if (challenger == null) {
            cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
            return;
        }
        try {
            if (steered != null && challenger instanceof CoachKReasoningChallenge) {
                ((CoachKReasoningChallenge) challenger).requestKind(
                        steered, interp, anchor, context, dataLines, cb);
            } else {
                challenger.request(interp, anchor, context, dataLines, cb);
            }
        } catch (Exception e) {
            cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
        }
    }

    /**
     * The steered challenge kind for this run (Lane 6 deepening 4), or null when nothing
     * steers. The tracker already holds this run — it was recorded in step 2 above — so
     * a streak of two means this axis was weakest on the last two recorded runs in a
     * row, this run included. No rubric on this run means no steering: the challenge is
     * about this answer, and an unscored answer has no weakest axis to press on. A
     * scorer that predates tracking reports null, which also means no steering.
     * Lane 6 deepening 5: the track's summary is read first — a track that steers on
     * its own history wins over the global picture; anything else falls back to it.
     */
    private CoachKReasoningChallenge.Kind steeredKind(RubricVisual rubricVisual, String domain) {
        if (rubricVisual == null) return null;
        int weakest = rubricVisual.weakestAxis();
        if (weakest < 0 || weakest >= RubricVisual.AXES.length) return null;
        String axis = RubricVisual.AXES[weakest];
        String track = trackId.isEmpty() ? (domain == null ? "" : domain) : trackId;
        WeakestAxisTracker.Summary perTrack = null;
        try {
            perTrack = rubricScorer == null ? null
                    : rubricScorer.weakestAxisSummaryForTrack(track);
        } catch (Exception ignored) {
            perTrack = null;
        }
        if (perTrack != null) {
            String steersAt = perTrack.steersAt();
            if (!steersAt.isEmpty() && steersAt.equals(axis)) {
                return CoachKReasoningChallenge.kindForWeakestAxisDeep(axis, perTrack.streak);
            }
        }
        WeakestAxisTracker.Summary summary = null;
        try {
            summary = rubricScorer == null ? null : rubricScorer.weakestAxisSummary();
        } catch (Exception ignored) {
            summary = null;
        }
        if (summary == null) return null;
        String steersAt = summary.steersAt();
        if (steersAt.isEmpty() || !steersAt.equals(axis)) return null;
        return CoachKReasoningChallenge.kindForWeakestAxisDeep(axis, summary.streak);
    }

    /**
     * Persists the stage-2 outcome onto the stored record for this run (the challenge, or
     * the plain unavailable reason). Best effort and never throws: the challenge was already
     * delivered to the listener, so a persistence failure must not surface here. When the
     * scorer is the real rubric, the record is found by (exerciseId, run time); when there
     * is no stored record yet this is a no-op.
     */
    private void persistChallenge(String exerciseId, long at, Challenger.Challenge challenge,
                                  String unavailableReason) {
        try {
            rubricScorer.recordChallenge(exerciseId, at, challenge, unavailableReason);
        } catch (Exception ignored) {
            // Persistence is best-effort; the challenge was already delivered to the listener.
        }
    }

    /**
     * Anchor for this run (Lane B vocabulary, surface lane owns it):
     * a contradicted zone claim is disputed on the pitch; otherwise the weakest rubric axis
     * (score &le; 6) is disputed beside its row; otherwise the exercise / review card itself.
     * A quiz or decision with nothing specific to dispute is undocked ("", beside the exercise).
     * The claimed zone comes from Lane A's parse of the reading (check.zone), never re-parsed here.
     */
    static String chooseAnchor(String exerciseId, String domain, FeedbackDataCheck.Result check,
                               RubricVisual rubricVisual) {
        String name = check == null || check.verdict == null ? "" : String.valueOf(check.verdict);
        if ("CONTRADICTS".equals(name) && check.zone >= 0 && check.zone < ZONE_LABELS.length) {
            return "pitch-zone:" + ZONE_LABELS[check.zone];
        }
        if (rubricVisual != null) {
            int weakest = rubricVisual.weakestAxis();
            if (weakest >= 0 && rubricVisual.scores[weakest] <= 6) {
                return "rubric:" + RubricVisual.AXES[weakest];
            }
        }
        if ("match-review".equals(domain) && exerciseId != null && !exerciseId.isEmpty()) {
            return "match-review:" + exerciseId;
        }
        if ("decision".equals(domain) && exerciseId != null && exerciseId.startsWith("decision:")) {
            return "scenario:" + exerciseId.substring("decision:".length());
        }
        return "";
    }

    /**
     * Resolves an anchor string to a dock target. An unresolvable anchor falls back to the
     * exercise as a whole — never a floating chat bubble (Lane B CONTRACT.md §6).
     */
    static ResolvedAnchor resolveAnchor(String anchor) {
        String a = anchor == null ? "" : anchor.trim();
        if (a.startsWith("pitch-zone:")) {
            String zone = a.substring("pitch-zone:".length()).trim();
            for (String label : ZONE_LABELS) {
                if (label.equals(zone)) return new ResolvedAnchor(DockTarget.PITCH_ZONE, zone, "");
            }
            return new ResolvedAnchor(DockTarget.EXERCISE, "", "");
        }
        if (a.startsWith("rubric:")) {
            String axis = a.substring("rubric:".length()).trim();
            for (String known : RubricVisual.AXES) {
                if (known.equals(axis)) return new ResolvedAnchor(DockTarget.RUBRIC_AXIS, "", axis);
            }
            return new ResolvedAnchor(DockTarget.EXERCISE, "", "");
        }
        // scenario:<id>[:option:<id>], match-review:<id>, data-line:<label>, "" — all dock
        // beside the exercise / review card that already holds this result view.
        return new ResolvedAnchor(DockTarget.EXERCISE, "", "");
    }
}
