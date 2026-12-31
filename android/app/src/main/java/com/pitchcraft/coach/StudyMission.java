package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Study Mission mode for the YouTube study player (upgrade lane 3, 12 Dec 2026).
 *
 * <p>The player was pure playback: embed, +/-10s, clock, Open in YouTube. A mission turns
 * watching into the learning loop the rest of the app uses: a mission card before play
 * (derived from a {@link ClipPlaylist} seed purpose and the {@link ClipGuided} prompts),
 * pauses at seeded moments where the learner predicts and one-tap codes the moment
 * (phase / trigger / outcome, reusing the ClipGuided phase vocabulary), then a reveal,
 * a rubric line, a Coach K challenge entry, and evidence filed to the competency store
 * ({@link ProfileEvidence} reads it back as proof).
 *
 * <p>Honesty rules, enforced here rather than in the screen:
 * <ul>
 *   <li>The reveal is labelled. {@link #REVEAL_LINKED_DATA} only when the caller actually
 *       linked data for this video moment and supplied its text; otherwise the reveal is
 *       {@link #REVEAL_AUTHORED_NOTE} — a coaching note about what to check, never a claim
 *       about what happened in this video. No StatsBomb fact is invented for a moment the
 *       data is not linked to.</li>
 *   <li>The learner's prediction is stored as a prediction, never merged into the reveal.</li>
 *   <li>Only timestamps and codes are stored. No downloading, hosting or frames — playback
 *       stays the official YouTube embed in {@link StudyVideoActivity}.</li>
 * </ul>
 *
 * <p>Three stages, and scaffolding fades as mission evidence grows:
 * GUIDED (specific prompt, every seeded pause, first-ever mission pre-shows the worked
 * example), TRY (short prompt, every seeded pause, model answer only after the attempt),
 * UNAIDED (generic prompt, first and last seeded pause only). The fade is driven by the
 * count of filed mission evidence, so it is earned, not timed.
 *
 * <p>Pure logic over {@link KeyValueStore}; JSON-null guarded on every read (Android
 * optString on a JSON null returns the literal "null", so isNull is checked first).
 */
final class StudyMission {

    static final String EVIDENCE_KEY = "trequo.studyMission.evidence.v1";
    static final String COACH_K_KEY = "trequo.studyMission.coachK.v1";
    static final String DAILY_KEY_PREFIX = "trequo.studyMission.daily.";
    static final int MAX_EVIDENCE = 200;

    static final String STAGE_GUIDED = "guided";
    static final String STAGE_TRY = "try";
    static final String STAGE_UNAIDED = "unaided";

    static final String REVEAL_LINKED_DATA = "linked-data";
    static final String REVEAL_AUTHORED_NOTE = "authored-note";

    /** One-tap trigger vocabulary for coding a paused moment. */
    static final String[] TRIGGERS = {
            "Bad touch", "Back pass", "Switch of play", "Line break",
            "Full-back inverts", "Runner behind", "Set piece", "Second ball"};

    /** One-tap outcome vocabulary; the learner's prediction is one of these. */
    static final String[] OUTCOMES = {
            "Chance created", "Turnover", "Reset / keep ball",
            "Foul / dead ball", "Goal", "Nothing — shape holds"};

    /** Phase chips reuse the ClipGuided phase ids, in ClipGuided's own words. */
    static final String[] PHASES = {
            ClipGuided.PHASE_IN_POSSESSION,
            ClipGuided.PHASE_OUT_OF_POSSESSION,
            ClipGuided.PHASE_ATTACKING_TRANSITION,
            ClipGuided.PHASE_DEFENSIVE_TRANSITION,
            ClipGuided.PHASE_SET_PIECE};

    static String phaseLabel(String phase) {
        if (ClipGuided.PHASE_IN_POSSESSION.equals(phase)) return "In possession";
        if (ClipGuided.PHASE_OUT_OF_POSSESSION.equals(phase)) return "Out of possession";
        if (ClipGuided.PHASE_ATTACKING_TRANSITION.equals(phase)) return "Attacking transition";
        if (ClipGuided.PHASE_DEFENSIVE_TRANSITION.equals(phase)) return "Defensive transition";
        if (ClipGuided.PHASE_SET_PIECE.equals(phase)) return "Set piece";
        return phase == null ? "" : phase;
    }

    private StudyMission() {
    }

    // ---- Mission definition ----

    /** A mission: what to track, where it pauses, and what the reveal may honestly say. */
    static final class Mission {
        String id = "";
        String title = "";
        /** Viewing instruction, e.g. a ClipPlaylist seed purpose. */
        String purpose = "";
        /** ClipGuided phase id the mission is keyed to ("" = structures). */
        String phase = "";
        /** Seeded pause moments, video ms, ascending. */
        final List<Long> pauseAtMs = new ArrayList<>();
        /** Caller-supplied linked-data text for the reveal; "" when nothing is linked. */
        String linkedDataNote = "";
        /** Authored coaching note shown when no data is linked. Never a video claim. */
        String authoredNote = "";
        /** Model answer for the worked example / after-attempt reveal. */
        String modelAnswer = "";

        String revealKind() {
            return linkedDataNote != null && !linkedDataNote.trim().isEmpty()
                    ? REVEAL_LINKED_DATA : REVEAL_AUTHORED_NOTE;
        }

        String revealText() {
            return REVEAL_LINKED_DATA.equals(revealKind()) ? linkedDataNote.trim()
                    : (authoredNote == null ? "" : authoredNote.trim());
        }

        String revealLabel() { return revealLabel(false); }

        // matchlab25: display words only. Stored id, title,
        // codes, evidence and grading values never change
        // with language; caller/clip source text is labelled
        // untranslated in DE instead of implied translated.
        String revealLabel(boolean german) {
            if (!german) return REVEAL_LINKED_DATA.equals(revealKind())
                    ? "What the linked data says happened next"
                    : "Authored coaching note — not a claim about this video";
            return REVEAL_LINKED_DATA.equals(revealKind())
                    ? "Was die verknüpften Daten als Nächstes zeigen"
                    : "Verfasste Trainernotiz — keine Aussage zu diesem Video";
        }

        String displayTitle(boolean german) {
            if (!german) return title;
            if ("rest-defence".equals(id)) return "Ihre Restverteidigung verfolgen";
            if ("Study mission".equals(title)) return "Studienmission";
            return title;
        }

        String displayPurpose(boolean german) {
            if (german && "rest-defence".equals(id)) {
                return "Sage voraus, was geschieht, wenn der Außenverteidiger "
                        + "einrückt: Wer deckt den Raum, den er verlässt, und was "
                        + "bricht zuerst, wenn der Ball verloren geht?";
            }
            return purpose;
        }

        String displayModelAnswer(boolean german) {
            if (!german) return modelAnswer;
            if ("rest-defence".equals(id)) {
                return "Modell: Phase = in Ballbesitz, Auslöser = Außenverteidiger "
                        + "rückt ein, Ergebnis = Neuaufbau / Ball halten, wenn der "
                        + "freie Mann hält; geht der Ball ohne Deckung verloren, "
                        + "kodiere Defensivumschalten und nenne, wer restverteidigt hat.";
            }
            if (id != null && id.startsWith("seed-")) {
                return "Modell: Nenne zuerst die Phase, dann den Auslöser, den du "
                        + "gesehen hast, dann ob deine Vorhersage die nächsten "
                        + "fünf Sekunden überstanden hat.";
            }
            return modelAnswer;
        }

        String displayRevealText(boolean german) {
            if (!german || REVEAL_LINKED_DATA.equals(revealKind())) {
                return revealText();
            }
            if ("rest-defence".equals(id)) {
                return "Prüfe die beiden Innenverteidiger und den defensiven "
                        + "Mittelfeldspieler: Eine gute Restverteidigung hält einen "
                        + "freien Mann hinter dem Ball und schließt die ferne Seite. "
                        + "Sind beide Außenverteidiger vor dem Ball ohne Deckung, "
                        + "greift der Konter den Raum an, den sie verlassen haben — "
                        + "das ist der Moment zum Kodieren.";
            }
            if (id != null && id.startsWith("seed-")) {
                return "Aus der Zweckzeile des Clips verfasst. Keine Ereignisdaten "
                        + "sind mit diesem Videomoment verknüpft; vergleiche deine "
                        + "Vorhersage mit dem, was du beim Fortsetzen wirklich siehst "
                        + "— die Notiz sagt nicht, was geschehen ist.";
            }
            return revealText();
        }
    }

    /**
     * The default mission when a caller supplies none: track the rest defence, keyed to the
     * ClipGuided structures question. Pauses are seeded relative to the opening position;
     * the screen only arms a pause the video actually reaches. The reveal is an authored
     * note because no event data is linked to an arbitrary study video.
     */
    static Mission defaultMission(long startAtMs) {
        Mission m = new Mission();
        m.id = "rest-defence";
        m.title = "Track their rest defence";
        m.purpose = "Predict what happens when the full-back inverts: who covers the space "
                + "he leaves, and what breaks first if the ball is lost?";
        m.phase = ClipGuided.PHASE_IN_POSSESSION;
        long base = Math.max(0, startAtMs);
        m.pauseAtMs.add(base + 60_000L);
        m.pauseAtMs.add(base + 150_000L);
        m.pauseAtMs.add(base + 240_000L);
        m.authoredNote = "Check the two centre-backs and the holding midfielder: a sound rest "
                + "defence keeps a spare man behind the ball and locks the far side. If both "
                + "full-backs are ahead of the ball with no cover, the counter attacks the "
                + "space they left — that is the moment to code.";
        m.modelAnswer = "Model: phase = in possession, trigger = full-back inverts, outcome = "
                + "reset / keep ball if the spare man holds; if the ball is lost with no cover, "
                + "code defensive transition and name who rest-defended.";
        return m;
    }

    /** A mission derived from a seeded clip: its purpose is the mission, its window pauses. */
    static Mission fromSeedClip(ClipPlaylist.Clip clip, String phase) {
        Mission m = new Mission();
        if (clip == null) return defaultMission(0);
        m.id = "seed-" + (clip.kind == null || clip.kind.isEmpty() ? "clip" : clip.kind)
                + "-" + clip.minute;
        m.title = clip.label == null || clip.label.isEmpty() ? "Study mission" : clip.label;
        m.purpose = clip.purpose == null ? "" : clip.purpose;
        m.phase = phase == null ? "" : phase;
        // Pause just before the seeded moment resolves, then at its end: predict, then check.
        m.pauseAtMs.add(Math.max(0, clip.endMs - ClipPlaylist.AFTER_MS));
        m.pauseAtMs.add(clip.endMs);
        m.authoredNote = "Authored from the clip's purpose line. No event data is linked to "
                + "this video moment, so compare your prediction with what you actually saw "
                + "when you resume — the note does not tell you what happened.";
        m.modelAnswer = "Model: name the phase first, then the trigger you saw, then whether "
                + "your predicted outcome survived the next five seconds.";
        return m;
    }

    // ---- Scaffolding fade ----

    /** Stage from filed evidence: 0-1 guided, 2-4 try your own, 5+ unaided. */
    static String stageFor(int evidenceCount) {
        if (evidenceCount >= 5) return STAGE_UNAIDED;
        if (evidenceCount >= 2) return STAGE_TRY;
        return STAGE_GUIDED;
    }

    static String stageLabel(String stage) { return stageLabel(stage, false); }

    static String stageLabel(String stage, boolean german) {
        if (!german) {
            if (STAGE_UNAIDED.equals(stage)) return "Stage 3 · Unaided";
            if (STAGE_TRY.equals(stage)) return "Stage 2 · Try your own";
            return "Stage 1 · Guided";
        }
        if (STAGE_UNAIDED.equals(stage)) return "Stufe 3 · Allein";
        if (STAGE_TRY.equals(stage)) return "Stufe 2 · Selbst versuchen";
        return "Stufe 1 · Geführt";
    }

    /** DE-only honesty caption for caller/clip/linked source lines. */
    static String sourceCaption(boolean german) {
        return german ? "Quellentext in Originalsprache, nicht übersetzt." : "";
    }

    /**
     * Prompt specificity fades with the stage: guided asks the full ClipGuided question for
     * the mission's phase, try asks it short, unaided asks only for a prediction.
     */
    static String promptFor(Mission mission, String stage) {
        return promptFor(mission, stage, false);
    }

    static String promptFor(Mission mission, String stage, boolean german) {
        if (german) {
            if (STAGE_UNAIDED.equals(stage)) {
                return "Sage voraus, was als Nächstes geschieht, dann kodiere es.";
            }
            if (STAGE_TRY.equals(stage)) {
                return "Beobachte die Form, sage voraus und kodiere den Moment.";
            }
            return "Beobachte Phase und Auslöser. Sage voraus, bevor du fortsetzt.";
        }
        if (STAGE_UNAIDED.equals(stage)) return "Predict what happens next, then code it.";
        String question = ClipGuided.guidedQuestion(mission == null ? "" : mission.phase);
        if (STAGE_TRY.equals(stage)) {
            int cut = question.indexOf(" — ");
            return (cut > 0 ? question.substring(0, cut) : question)
                    + " — predict, then code the moment.";
        }
        return question + " Predict before you resume.";
    }

    /** Pause frequency fades too: unaided keeps only the first and last seeded pause. */
    static List<Long> pausesFor(Mission mission, String stage) {
        List<Long> all = mission == null ? new ArrayList<Long>() : mission.pauseAtMs;
        if (!STAGE_UNAIDED.equals(stage) || all.size() <= 2) return new ArrayList<>(all);
        List<Long> out = new ArrayList<>();
        out.add(all.get(0));
        out.add(all.get(all.size() - 1));
        return out;
    }

    /** The first-ever mission is a worked example: the model answer is pre-shown, labelled. */
    static boolean preShowModel(int evidenceCount) {
        return evidenceCount <= 0;
    }

    // ---- State machine ----

    enum State {BRIEFING, WATCHING, PAUSED_PREDICT, REVEALED, DONE}

    /**
     * One mission run. BRIEFING (card before play) -> WATCHING -> PAUSED_PREDICT at each
     * seeded moment -> REVEALED after prediction + coding -> WATCHING or DONE. A reveal is
     * refused until a prediction and a phase code exist: predicting after seeing the answer
     * is not evidence.
     */
    static final class Run {
        final Mission mission;
        final String stage;
        final List<Long> pauses;
        State state = State.BRIEFING;
        int pauseIndex = -1;
        String prediction = "";
        String phaseCode = "";
        String triggerCode = "";
        int codedMoments;
        int predictionsMade;

        Run(Mission mission, int evidenceCount) {
            this.mission = mission == null ? defaultMission(0) : mission;
            this.stage = stageFor(evidenceCount);
            this.pauses = pausesFor(this.mission, stage);
        }

        void start() {
            if (state == State.BRIEFING) state = State.WATCHING;
        }

        /** True when playback reached the next seeded pause; the screen pauses the embed. */
        boolean reachedPause(long positionMs) {
            if (state != State.WATCHING) return false;
            int next = pauseIndex + 1;
            if (next >= pauses.size() || positionMs < pauses.get(next)) return false;
            pauseIndex = next;
            prediction = "";
            phaseCode = "";
            triggerCode = "";
            state = State.PAUSED_PREDICT;
            return true;
        }

        boolean canReveal() {
            return state == State.PAUSED_PREDICT
                    && !prediction.isEmpty() && !phaseCode.isEmpty();
        }

        boolean reveal() {
            if (!canReveal()) return false;
            predictionsMade++;
            codedMoments++;
            state = State.REVEALED;
            return true;
        }

        /** Resume after a reveal, or finish when the seeded pauses are used up. */
        State resume() {
            if (state != State.REVEALED) return state;
            state = pauseIndex + 1 >= pauses.size() ? State.DONE : State.WATCHING;
            return state;
        }

        /** Skipping a pause is allowed and files no evidence for that moment. */
        State skip() {
            if (state != State.PAUSED_PREDICT) return state;
            state = pauseIndex + 1 >= pauses.size() ? State.DONE : State.WATCHING;
            return state;
        }

        long currentPauseMs() {
            return pauseIndex >= 0 && pauseIndex < pauses.size() ? pauses.get(pauseIndex) : -1;
        }
    }

    /** Rubric line for the reveal: the ClipGuided challenge line for the coded phase. */
    static String rubricLine(String phaseCode) { return rubricLine(phaseCode, false); }

    static String rubricLine(String phaseCode, boolean german) {
        if (german) {
            return "Bewertung: Nenne Phase, Auslöser und was sich danach verändert hat.";
        }
        ClipGuided.Challenge c = null;
        if (ClipGuided.PHASE_DEFENSIVE_TRANSITION.equals(phaseCode)
                || ClipGuided.PHASE_OUT_OF_POSSESSION.equals(phaseCode)) {
            c = ClipGuided.CHALLENGES[0];
        } else if (ClipGuided.PHASE_IN_POSSESSION.equals(phaseCode)) {
            c = ClipGuided.CHALLENGES[1];
        } else if (ClipGuided.PHASE_ATTACKING_TRANSITION.equals(phaseCode)
                || ClipGuided.PHASE_SET_PIECE.equals(phaseCode)) {
            c = ClipGuided.CHALLENGES[2];
        }
        if (c == null || c.evaluate.length == 0) {
            return "Rubric: name the phase, the trigger, and what changed next.";
        }
        return "Rubric (" + c.title + "): " + c.evaluate[0];
    }

    /** The Coach K challenge entry filed at reveal: a question, not an answer. */
    static String coachKChallenge(Mission mission, Run run) {
        String title = mission == null ? "Study mission" : mission.title;
        String coded = run == null ? "" : phaseLabel(run.phaseCode)
                + (run.triggerCode.isEmpty() ? "" : " · " + run.triggerCode)
                + (run.prediction.isEmpty() ? "" : " · predicted: " + run.prediction);
        return "Challenge my study mission \"" + title + "\""
                + (coded.isEmpty() ? "" : " (" + coded + ")")
                + ": was my prediction defensible from the shape at the pause, and what "
                + "should I have seen first?";
    }

    // ---- Evidence store (competency profile reads this back) ----

    static List<JSONObject> evidence(KeyValueStore store) {
        List<JSONObject> out = new ArrayList<>();
        if (store == null) return out;
        try {
            JSONArray arr = new JSONArray(store.get(EVIDENCE_KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(o);
            }
        } catch (Exception ignored) {
            // Malformed payload reads as no evidence, never as a crash.
        }
        return out;
    }

    static int evidenceCount(KeyValueStore store) {
        return evidence(store).size();
    }

    private static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return v == null ? "" : v;
    }

    /**
     * Files one coded moment as competency evidence: timestamp + codes + prediction +
     * reveal kind only. Returns false when the store is missing or the write fails.
     */
    static boolean fileEvidence(KeyValueStore store, String videoId, Mission mission,
                                Run run, long atMs) {
        if (store == null || mission == null || run == null) return false;
        try {
            JSONObject o = new JSONObject()
                    .put("mission", mission.id)
                    .put("title", mission.title)
                    .put("videoId", videoId == null ? "" : videoId)
                    .put("pauseMs", run.currentPauseMs())
                    .put("stage", run.stage)
                    .put("phase", run.phaseCode)
                    .put("trigger", run.triggerCode)
                    .put("prediction", run.prediction)
                    .put("revealKind", mission.revealKind())
                    .put("competency", competencyFor(run.phaseCode))
                    .put("at", atMs);
            JSONArray arr = new JSONArray();
            List<JSONObject> existing = evidence(store);
            int from = Math.max(0, existing.size() - (MAX_EVIDENCE - 1));
            for (int i = from; i < existing.size(); i++) arr.put(existing.get(i));
            arr.put(o);
            store.put(EVIDENCE_KEY, arr.toString());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Competency tag per coded phase — reading the game, in the phase's own terms. */
    static String competencyFor(String phaseCode) {
        return competencyFor(phaseCode, false);
    }

    /** Display form; evidence storage keeps the EN tag above. */
    static String competencyFor(String phaseCode, boolean german) {
        if (ClipGuided.PHASE_SET_PIECE.equals(phaseCode)) {
            return german ? "Standardsituationen lesen" : "Set-piece reading";
        }
        if (ClipGuided.PHASE_ATTACKING_TRANSITION.equals(phaseCode)
                || ClipGuided.PHASE_DEFENSIVE_TRANSITION.equals(phaseCode)) {
            return german ? "Umschaltmomente lesen" : "Transition reading";
        }
        if (ClipGuided.PHASE_OUT_OF_POSSESSION.equals(phaseCode)) {
            return german ? "Defensiv lesen" : "Defensive reading";
        }
        return german ? "Spiel lesen" : "Reading the game";
    }

    /** Stored EN competency tag in display words; storage unchanged. */
    static String competencyLabel(String stored, boolean german) {
        if (!german || stored == null) return stored == null ? "" : stored;
        switch (stored) {
            case "Set-piece reading": return "Standardsituationen lesen";
            case "Transition reading": return "Umschaltmomente lesen";
            case "Defensive reading": return "Defensiv lesen";
            case "Reading the game": return "Spiel lesen";
            default: return stored;
        }
    }

    /** Latest evidence as a one-line proof for the profile, "" when none is filed. */
    static String latestProofLine(KeyValueStore store) {
        return latestProofLine(store, false);
    }

    static String latestProofLine(KeyValueStore store, boolean german) {
        List<JSONObject> all = evidence(store);
        if (all.isEmpty()) return "";
        JSONObject o = all.get(all.size() - 1);
        String title = str(o, "title");
        String competency = competencyLabel(str(o, "competency"), german);
        if (german && "Track their rest defence".equals(title)) {
            title = "Ihre Restverteidigung verfolgen";
        }
        if (german && "Study mission".equals(title)) title = "Studienmission";
        return (title.isEmpty() ? (german ? "Studienmission" : "Study mission") : title)
                + (competency.isEmpty() ? "" : " · " + competency)
                + " · " + all.size() + (german
                        ? (all.size() == 1 ? " kodierter Moment" : " kodierte Momente")
                        : (all.size() == 1 ? " coded moment" : " coded moments"));
    }

    static long latestEvidenceAt(KeyValueStore store) {
        List<JSONObject> all = evidence(store);
        return all.isEmpty() ? 0 : all.get(all.size() - 1).optLong("at", 0L);
    }

    /** Files the Coach K challenge entry; Coach K navigation itself lives in MainActivity. */
    static boolean fileCoachKChallenge(KeyValueStore store, String challenge) {
        if (store == null || challenge == null || challenge.trim().isEmpty()) return false;
        try {
            store.put(COACH_K_KEY, challenge.trim());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    static String pendingCoachKChallenge(KeyValueStore store) {
        if (store == null) return "";
        String v = store.get(COACH_K_KEY, "");
        return v == null ? "" : v;
    }

    // ---- Daily-session hook ----

    /**
     * Daily-session slot hook: marks today's mission done and reports whether a mission
     * still belongs in today's session. Full planner integration (DailySessionPlanner
     * ordering) is a stated remainder — this flag is the contract it will read.
     */
    static boolean missionDueToday(KeyValueStore store, String dateString) {
        if (store == null || dateString == null || dateString.isEmpty()) return false;
        return !"done".equals(store.get(DAILY_KEY_PREFIX + dateString, ""));
    }

    static void markMissionDoneToday(KeyValueStore store, String dateString) {
        if (store == null || dateString == null || dateString.isEmpty()) return;
        store.put(DAILY_KEY_PREFIX + dateString, "done");
    }

    static String dailySlotLabel(KeyValueStore store, String dateString) {
        return dailySlotLabel(store, dateString, false);
    }

    static String dailySlotLabel(KeyValueStore store, String dateString,
                                 boolean german) {
        if (german) {
            return missionDueToday(store, dateString)
                    ? "Studienmission · Profispiel voraussagen und kodieren"
                    : "Studienmission heute abgeschlossen";
        }
        return missionDueToday(store, dateString)
                ? "Study mission · predict and code a pro match"
                : "Study mission done today";
    }
}
