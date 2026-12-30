package com.pitchcraft.coach;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.TeamSide;
import com.pitchcraft.coach.tracking.TrackingAnalytics;
import com.pitchcraft.coach.tracking.TrackingImportSummary;
import com.pitchcraft.coach.tracking.TrackingPhysicalAnalytics;
import com.pitchcraft.coach.tracking.TrackingProvenance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Guided tracking interpretation (Lane D, data-10, 22 Dec 2026):
 * Question → Evidence → Interpret → Next, with a commit-before-reveal
 * check so the coach predicts before the number anchors them.
 *
 * <p>Text-light by design: one question, three commit options, then
 * evidence with its denominator and provenance, one interpretation,
 * and one next action (session or board) — no dead end. When a
 * quality gate refuses the underlying claim, the evidence <em>is</em>
 * the refusal with its counts, and "can't tell yet" is the correct
 * commit. Detected data is never worded as measured here; every read
 * carries the clip's {@link TrackingProvenance} label.
 *
 * <p>Also carries the {@link MetricExplainer} entries for tracking
 * speed, distance and space control, in the same six-part shape as
 * the hub metrics, so a tracking number is never shown without its
 * limits. (Kept here rather than editing MetricExplainer, which the
 * data-layer lane owns; the Explanation type is shared.)
 *
 * <p>English and German carry the same claims. German is
 * CHECKED_PERSONAL_USE (native review 0).
 */
final class TrackingGuidedInterpretation {

    /** Frames needed in a phase before a compactness read is claimed. */
    static final int MIN_PHASE_FRAMES = 10;
    /** Compactness difference (m) below which the read is "can't tell". */
    static final double COMPACTNESS_DEADBAND_M = 0.5;
    /** Line height above this (m over own goal) reads "high" (ASSUMED). */
    static final double LINE_HIGH_M = 28.0;
    /** Space-share difference below which the read is "even". */
    static final double SPACE_DEADBAND = 0.05;

    private TrackingGuidedInterpretation() {
    }

    /** One guided question with its commit options and next action. */
    static final class Question {
        final String id;
        final String questionEn;
        final String questionDe;
        final String[] optionsEn;
        final String[] optionsDe;
        final String nextLabelEn;
        final String nextLabelDe;
        /** Page key for the one next action (session / board). */
        final String nextPage;

        Question(String id, String questionEn, String questionDe,
                 String[] optionsEn, String[] optionsDe,
                 String nextLabelEn, String nextLabelDe, String nextPage) {
            this.id = id;
            this.questionEn = questionEn;
            this.questionDe = questionDe;
            this.optionsEn = optionsEn;
            this.optionsDe = optionsDe;
            this.nextLabelEn = nextLabelEn;
            this.nextLabelDe = nextLabelDe;
            this.nextPage = nextPage;
        }
    }

    static final List<Question> QUESTIONS = Arrays.asList(
            new Question("compact_without_ball",
                    "Are we compact without the ball?",
                    "Sind wir ohne Ball kompakt?",
                    new String[]{"More compact without the ball",
                            "Stretched without the ball", "Can't tell yet"},
                    new String[]{"Ohne Ball kompakter",
                            "Ohne Ball auseinandergezogen", "Noch nicht sagbar"},
                    "Next: plan a compact-block session",
                    "Weiter: eine Kompaktblock-Einheit planen", "session"),
            new Question("most_ground_at_speed",
                    "Who covers the most ground at speed?",
                    "Wer legt die meiste Strecke mit Tempo zurück?",
                    new String[]{"A home player", "An away player", "Can't tell yet"},
                    new String[]{"Ein Heimspieler", "Ein Auswärtsspieler",
                            "Noch nicht sagbar"},
                    "Next: check the load in the session plan",
                    "Weiter: die Belastung im Einheitenplan prüfen", "session"),
            new Question("defensive_line",
                    "How high is our defensive line?",
                    "Wie hoch steht unsere Abwehrlinie?",
                    new String[]{"High line (over " + (int) LINE_HIGH_M + " m)",
                            "Deep line (" + (int) LINE_HIGH_M + " m or under)",
                            "Can't tell yet"},
                    new String[]{"Hohe Linie (über " + (int) LINE_HIGH_M + " m)",
                            "Tiefe Linie (" + (int) LINE_HIGH_M + " m oder darunter)",
                            "Noch nicht sagbar"},
                    "Next: draw the line height on the board",
                    "Weiter: die Linienhöhe auf dem Board zeichnen", "boardpro"),
            new Question("space_control",
                    "Who controls more space?",
                    "Wer kontrolliert mehr Raum?",
                    new String[]{"Home controls more space",
                            "Away controls more space", "Even — or can't tell"},
                    new String[]{"Heim kontrolliert mehr Raum",
                            "Auswärts kontrolliert mehr Raum",
                            "Ausgeglichen — oder nicht sagbar"},
                    "Next: set up the shape on the board",
                    "Weiter: die Form auf dem Board aufstellen", "boardpro"));

    static Question question(String id) {
        for (Question q : QUESTIONS) {
            if (q.id.equals(id)) return q;
        }
        return QUESTIONS.get(0);
    }

    /**
     * Commit-before-reveal state for one question. Evidence may only
     * be revealed after a commit; changing the question resets both.
     */
    static final class Session {
        private String questionId;
        private int committed = -1;
        private boolean revealed;

        Session(String questionId) {
            this.questionId = question(questionId).id;
        }

        String questionId() {
            return questionId;
        }

        void select(String id) {
            questionId = question(id).id;
            committed = -1;
            revealed = false;
        }

        void commit(int optionIndex) {
            Question q = question(questionId);
            if (optionIndex < 0 || optionIndex >= q.optionsEn.length) return;
            committed = optionIndex;
            revealed = false;
        }

        int committed() {
            return committed;
        }

        boolean canReveal() {
            return committed >= 0;
        }

        /** False (and no state change) when nothing is committed yet. */
        boolean reveal() {
            if (!canReveal()) return false;
            revealed = true;
            return true;
        }

        boolean revealed() {
            return revealed;
        }
    }

    /** Evidence + interpretation for one question on one clip. */
    static final class Read {
        final Question question;
        final String evidenceEn;
        final String evidenceDe;
        final String interpretEn;
        final String interpretDe;
        /** Index of the option the evidence supports. */
        final int correctOption;

        Read(Question question, String evidenceEn, String evidenceDe,
             String interpretEn, String interpretDe, int correctOption) {
            this.question = question;
            this.evidenceEn = evidenceEn;
            this.evidenceDe = evidenceDe;
            this.interpretEn = interpretEn;
            this.interpretDe = interpretDe;
            this.correctOption = correctOption;
        }

        String verdictEn(int committed) {
            if (committed < 0) return "Commit to an answer first, then reveal.";
            return committed == correctOption
                    ? "Your commit matches the evidence."
                    : "Your commit was \"" + question.optionsEn[committed]
                            + "\" — the evidence supports \""
                            + question.optionsEn[correctOption] + "\".";
        }

        String verdictDe(int committed) {
            if (committed < 0) return "Lege dich erst fest, dann decke auf.";
            return committed == correctOption
                    ? "Deine Festlegung passt zur Evidenz."
                    : "Deine Festlegung war \"" + question.optionsDe[committed]
                            + "\" — die Evidenz stützt \""
                            + question.optionsDe[correctOption] + "\".";
        }
    }

    /** Evaluate every question against one clip. */
    static List<Read> evaluate(PitchReplayClip.Clip clip) {
        TrackingImportSummary.Summary summary = TrackingImportSummary.of(clip);
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                clip.frames, clip.match, clip::usable, clip.homeAttacksStated);
        List<Read> reads = new ArrayList<>();
        for (Question q : QUESTIONS) {
            reads.add(readFor(q, clip, summary, report));
        }
        return reads;
    }

    static Read readFor(String questionId, PitchReplayClip.Clip clip) {
        TrackingImportSummary.Summary summary = TrackingImportSummary.of(clip);
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                clip.frames, clip.match, clip::usable, clip.homeAttacksStated);
        return readFor(question(questionId), clip, summary, report);
    }

    private static Read readFor(Question q, PitchReplayClip.Clip clip,
                                TrackingImportSummary.Summary summary,
                                TrackingPhysicalAnalytics.Report report) {
        switch (q.id) {
            case "most_ground_at_speed":
                return mostGround(q, summary, report);
            case "defensive_line":
                return defensiveLine(q, summary, report);
            case "space_control":
                return spaceControl(q, summary, report);
            case "compact_without_ball":
            default:
                return compactWithoutBall(q, summary, report);
        }
    }

    private static String provenanceTag(TrackingImportSummary.Summary s, boolean german) {
        return german ? s.provenance.shortLabelDe() : s.provenance.shortLabelEn();
    }

    private static Read compactWithoutBall(Question q,
                                           TrackingImportSummary.Summary s,
                                           TrackingPhysicalAnalytics.Report r) {
        TrackingPhysicalAnalytics.TeamLine home = r.home;
        if (!s.shapeGate.allowed) {
            return new Read(q,
                    s.shapeGate.refusalEn("Compactness read") + " ("
                            + provenanceTag(s, false) + ")",
                    s.shapeGate.refusalDe("Kompaktheits-Lesart") + " ("
                            + provenanceTag(s, true) + ")",
                    "No compactness claim from this file yet. Import a longer or "
                            + "better-covered window, then ask again.",
                    "Noch keine Kompaktheits-Behauptung aus dieser Datei. Importiere "
                            + "ein längeres oder besser abgedecktes Fenster und frage erneut.",
                    2);
        }
        String evidenceEn = "Home compactness (mean distance of visible players to "
                + "their centroid; smaller = more compact): without ball "
                + num(home.compactnessWithoutBallM, 1) + " m over "
                + home.withoutBallFrames + " frames, with ball "
                + num(home.compactnessWithBallM, 1) + " m over " + home.withBallFrames
                + " frames; mean " + num(home.meanVisible, 1)
                + " visible home players/frame. " + provenanceTag(s, false) + ".";
        String evidenceDe = "Heim-Kompaktheit (mittlerer Abstand sichtbarer Spieler zu "
                + "ihrem Schwerpunkt; kleiner = kompakter): ohne Ball "
                + num(home.compactnessWithoutBallM, 1) + " m über "
                + home.withoutBallFrames + " Frames, mit Ball "
                + num(home.compactnessWithBallM, 1) + " m über " + home.withBallFrames
                + " Frames; im Mittel " + num(home.meanVisible, 1)
                + " sichtbare Heimspieler/Frame. " + provenanceTag(s, true) + ".";
        if (home.withBallFrames < MIN_PHASE_FRAMES
                || home.withoutBallFrames < MIN_PHASE_FRAMES) {
            return new Read(q, evidenceEn, evidenceDe,
                    "Too few frames in one phase (floor " + MIN_PHASE_FRAMES
                            + " each) to compare. A longer window answers this.",
                    "Zu wenige Frames in einer Phase (Schwelle je " + MIN_PHASE_FRAMES
                            + ") für den Vergleich. Ein längeres Fenster beantwortet das.",
                    2);
        }
        double diff = home.compactnessWithoutBallM - home.compactnessWithBallM;
        int correct = diff < -COMPACTNESS_DEADBAND_M ? 0
                : diff > COMPACTNESS_DEADBAND_M ? 1 : 2;
        String interpretEn = correct == 0
                ? "Descriptive for this window: the visible home block sits tighter "
                        + "without the ball. Off-camera players are absent from both "
                        + "means, so check the clip before coaching the shape."
                : correct == 1
                        ? "Descriptive for this window: the visible home block is more "
                                + "stretched without the ball than with it. Check whether "
                                + "that is pressing, rest-defence spacing, or players "
                                + "leaving the frame."
                        : "The two phases sit within " + num(COMPACTNESS_DEADBAND_M, 1)
                                + " m of each other — no compactness difference to coach "
                                + "from in this window.";
        String interpretDe = correct == 0
                ? "Beschreibend für dieses Fenster: Der sichtbare Heimblock steht ohne "
                        + "Ball enger. Spieler außerhalb des Bildes fehlen in beiden "
                        + "Mitteln, also prüfe den Clip, bevor du die Form coachst."
                : correct == 1
                        ? "Beschreibend für dieses Fenster: Der sichtbare Heimblock ist "
                                + "ohne Ball auseinandergezogener als mit Ball. Prüfe, ob "
                                + "das Pressing, Restverteidigungs-Abstände oder Spieler "
                                + "sind, die das Bild verlassen."
                        : "Die beiden Phasen liegen innerhalb von "
                                + num(COMPACTNESS_DEADBAND_M, 1)
                                + " m beieinander — kein Kompaktheits-Unterschied, aus dem "
                                + "sich in diesem Fenster coachen ließe.";
        return new Read(q, evidenceEn, evidenceDe, interpretEn, interpretDe, correct);
    }

    private static Read mostGround(Question q, TrackingImportSummary.Summary s,
                                   TrackingPhysicalAnalytics.Report r) {
        if (!s.physicalGate.allowed) {
            return new Read(q,
                    s.physicalGate.refusalEn("Speed/distance read") + " ("
                            + provenanceTag(s, false) + ")",
                    s.physicalGate.refusalDe("Tempo-/Distanz-Lesart") + " ("
                            + provenanceTag(s, true) + ")",
                    "No ground-at-speed claim from this file yet. Coverage or "
                            + "identity quality has to clear the gate first.",
                    "Noch keine Strecke-mit-Tempo-Behauptung aus dieser Datei. "
                            + "Abdeckung oder Identitätsqualität muss erst die "
                            + "Schwelle schaffen.",
                    2);
        }
        TrackingPhysicalAnalytics.PlayerLine top = r.topByHighSpeedDistance();
        if (top == null || top.highSpeedDistanceM <= 0) {
            return new Read(q,
                    "No high-speed distance (≥"
                            + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1)
                            + " m/s) was recorded in " + r.usableFrames
                            + " usable frames. " + provenanceTag(s, false) + ".",
                    "Keine Hochgeschwindigkeits-Distanz (≥"
                            + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1)
                            + " m/s) in " + r.usableFrames
                            + " nutzbaren Frames aufgezeichnet. "
                            + provenanceTag(s, true) + ".",
                    "Nobody reached the high-speed band in this window — that is a "
                            + "fact about the window, not about fitness.",
                    "Niemand erreichte in diesem Fenster das Hochgeschwindigkeits-Band "
                            + "— das ist eine Tatsache über das Fenster, nicht über Fitness.",
                    2);
        }
        String evidenceEn = top.label + " (" + (top.team == TeamSide.HOME ? "home" : "away")
                + ") covered " + num(top.highSpeedDistanceM, 0) + " m at ≥"
                + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1) + " m/s in "
                + top.highSpeedEfforts + " efforts, top speed "
                + num(top.topSpeedSmoothedMps, 1) + " m/s smoothed over "
                + num(TrackingPhysicalAnalytics.SMOOTH_WINDOW_S, 1)
                + " s; player coverage " + pct(top.coverage) + " ("
                + top.observedFrames + "/" + top.usableFrames + " frames). "
                + provenanceTag(s, false) + ".";
        String evidenceDe = top.label + " (" + (top.team == TeamSide.HOME ? "Heim" : "Auswärts")
                + ") legte " + num(top.highSpeedDistanceM, 0) + " m mit ≥"
                + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1) + " m/s in "
                + top.highSpeedEfforts + " Läufen zurück, Top-Tempo "
                + num(top.topSpeedSmoothedMps, 1) + " m/s geglättet über "
                + num(TrackingPhysicalAnalytics.SMOOTH_WINDOW_S, 1)
                + " s; Spielerabdeckung " + pct(top.coverage) + " ("
                + top.observedFrames + "/" + top.usableFrames + " Frames). "
                + provenanceTag(s, true) + ".";
        return new Read(q, evidenceEn, evidenceDe,
                "Descriptive for this window: most ground at speed is not most "
                        + "distance, and a player who leaves the frame stops "
                        + "accumulating. Compare coverage before comparing players.",
                "Beschreibend für dieses Fenster: Meiste Strecke mit Tempo ist nicht "
                        + "meiste Distanz, und ein Spieler, der das Bild verlässt, "
                        + "sammelt nichts mehr. Vergleiche die Abdeckung, bevor du "
                        + "Spieler vergleichst.",
                top.team == TeamSide.HOME ? 0 : 1);
    }

    private static Read defensiveLine(Question q, TrackingImportSummary.Summary s,
                                      TrackingPhysicalAnalytics.Report r) {
        TrackingPhysicalAnalytics.TeamLine home = r.home;
        if (!s.shapeGate.allowed || !r.directionKnown
                || !Double.isFinite(home.defensiveLineHeightM)
                || home.lineFramesUsed < MIN_PHASE_FRAMES) {
            String whyEn = !s.shapeGate.allowed
                    ? s.shapeGate.refusalEn("Line-height read")
                    : !r.directionKnown
                            ? "Line height refused: the producer did not state the "
                                    + "attacking direction, so \"above own goal\" is unknown"
                            : "Line height refused: only " + home.lineFramesUsed
                                    + " frames with at least "
                                    + TrackingPhysicalAnalytics.LINE_PLAYERS
                                    + " visible home players (floor " + MIN_PHASE_FRAMES + ")";
            String whyDe = !s.shapeGate.allowed
                    ? s.shapeGate.refusalDe("Linienhöhen-Lesart")
                    : !r.directionKnown
                            ? "Linienhöhe verweigert: Der Erzeuger hat die "
                                    + "Angriffsrichtung nicht angegeben, also ist "
                                    + "\"über der eigenen Torlinie\" unbekannt"
                            : "Linienhöhe verweigert: nur " + home.lineFramesUsed
                                    + " Frames mit mindestens "
                                    + TrackingPhysicalAnalytics.LINE_PLAYERS
                                    + " sichtbaren Heimspielern (Schwelle "
                                    + MIN_PHASE_FRAMES + ")";
            return new Read(q,
                    whyEn + ". Deepest-" + TrackingPhysicalAnalytics.LINE_PLAYERS
                            + " mean x " + num(home.deepestFourMeanX, 1) + " m over "
                            + home.lineFramesUsed + " frames. "
                            + provenanceTag(s, false) + ".",
                    whyDe + ". Mittel-x der tiefsten "
                            + TrackingPhysicalAnalytics.LINE_PLAYERS + " "
                            + num(home.deepestFourMeanX, 1) + " m über "
                            + home.lineFramesUsed + " Frames. "
                            + provenanceTag(s, true) + ".",
                    "No line-height claim yet. State the attacking direction in the "
                            + "pipeline export, or import a window with more of the "
                            + "back line in frame.",
                    "Noch keine Linienhöhen-Behauptung. Gib die Angriffsrichtung im "
                            + "Pipeline-Export an oder importiere ein Fenster mit mehr "
                            + "Abwehrlinie im Bild.",
                    2);
        }
        String evidenceEn = "Home defensive line (deepest "
                + TrackingPhysicalAnalytics.LINE_PLAYERS + " visible) averaged "
                + num(home.defensiveLineHeightM, 1) + " m above own goal over "
                + home.lineFramesUsed + " frames; mean " + num(home.meanVisible, 1)
                + " visible home players/frame. " + provenanceTag(s, false) + ".";
        String evidenceDe = "Heim-Abwehrlinie (tiefste "
                + TrackingPhysicalAnalytics.LINE_PLAYERS + " sichtbare) im Mittel "
                + num(home.defensiveLineHeightM, 1) + " m über der eigenen Torlinie, "
                + "über " + home.lineFramesUsed + " Frames; im Mittel "
                + num(home.meanVisible, 1) + " sichtbare Heimspieler/Frame. "
                + provenanceTag(s, true) + ".";
        int correct = home.defensiveLineHeightM > LINE_HIGH_M ? 0 : 1;
        return new Read(q, evidenceEn, evidenceDe,
                "Descriptive for this window, against the stated " + (int) LINE_HIGH_M
                        + " m split (ASSUMED coaching default). A mean hides the "
                        + "moments the line dropped or stepped; check those frames "
                        + "before coaching it.",
                "Beschreibend für dieses Fenster, gegen die angegebene "
                        + (int) LINE_HIGH_M + "-m-Teilung (ANGENOMMENER Coaching-Standard). "
                        + "Ein Mittel versteckt die Momente, in denen die Linie fiel "
                        + "oder vorrückte; prüfe diese Frames, bevor du sie coachst.",
                correct);
    }

    private static Read spaceControl(Question q, TrackingImportSummary.Summary s,
                                     TrackingPhysicalAnalytics.Report r) {
        if (!s.shapeGate.allowed
                || !Double.isFinite(r.home.spaceControlShare)
                || !Double.isFinite(r.away.spaceControlShare)) {
            return new Read(q,
                    (s.shapeGate.allowed
                            ? "Space control refused: no sampled frame had observed "
                                    + "players on both sides"
                            : s.shapeGate.refusalEn("Space-control read"))
                            + " (" + provenanceTag(s, false) + ")",
                    (s.shapeGate.allowed
                            ? "Raumkontrolle verweigert: Kein abgetasteter Frame hatte "
                                    + "beobachtete Spieler auf beiden Seiten"
                            : s.shapeGate.refusalDe("Raumkontroll-Lesart"))
                            + " (" + provenanceTag(s, true) + ")",
                    "No space-control claim from this file yet.",
                    "Noch keine Raumkontroll-Behauptung aus dieser Datei.",
                    2);
        }
        String evidenceEn = "Space control (nearest observed player, "
                + TrackingPhysicalAnalytics.SPACE_COLS + "×"
                + TrackingPhysicalAnalytics.SPACE_ROWS + " grid, "
                + r.home.spaceFramesSampled + " frames sampled): home "
                + pct(r.home.spaceControlShare) + " of cells, away "
                + pct(r.away.spaceControlShare) + "; mean visible home "
                + num(r.home.meanVisible, 1) + ", away " + num(r.away.meanVisible, 1)
                + " players/frame. " + provenanceTag(s, false) + ".";
        String evidenceDe = "Raumkontrolle (nächster beobachteter Spieler, "
                + TrackingPhysicalAnalytics.SPACE_COLS + "×"
                + TrackingPhysicalAnalytics.SPACE_ROWS + "-Raster, "
                + r.home.spaceFramesSampled + " Frames abgetastet): Heim "
                + pct(r.home.spaceControlShare) + " der Zellen, Auswärts "
                + pct(r.away.spaceControlShare) + "; sichtbar im Mittel Heim "
                + num(r.home.meanVisible, 1) + ", Auswärts "
                + num(r.away.meanVisible, 1) + " Spieler/Frame. "
                + provenanceTag(s, true) + ".";
        double diff = r.home.spaceControlShare - r.away.spaceControlShare;
        int correct = diff > SPACE_DEADBAND ? 0 : diff < -SPACE_DEADBAND ? 1 : 2;
        return new Read(q, evidenceEn, evidenceDe,
                "Nearest-player Voronoi is not professional pitch control: it "
                        + "ignores velocity, reaction time and who is facing where, "
                        + "and off-camera players control nothing here. Read it as "
                        + "\"who is nearer to more of the pitch\", nothing more.",
                "Nächster-Spieler-Voronoi ist keine professionelle Raumkontrolle: "
                        + "Es ignoriert Geschwindigkeit, Reaktionszeit und Blickrichtung, "
                        + "und Spieler außerhalb des Bildes kontrollieren hier nichts. "
                        + "Lies es als \"wer mehr vom Platz näher ist\", nicht mehr.",
                correct);
    }

    // ------------------------------------------- metric explainer entries --

    /**
     * Speed explainer. {@code gateAllowed=false} turns the read into
     * the refusal with its counts; the number is not shown as a claim.
     */
    static MetricExplainer.Explanation trackingSpeed(
            TrackingPhysicalAnalytics.PlayerLine player,
            TrackingImportSummary.Summary summary) {
        String provenanceEn = "source: " + summary.provenance.labelEn()
                + "; definition: fastest mean speed over a "
                + num(TrackingPhysicalAnalytics.SMOOTH_WINDOW_S, 1)
                + " s window from observed positions, raw segment peak beside it.";
        String provenanceDe = "Quelle: " + summary.provenance.labelDe()
                + "; Definition: schnellstes mittleres Tempo über ein "
                + num(TrackingPhysicalAnalytics.SMOOTH_WINDOW_S, 1)
                + "-s-Fenster aus beobachteten Positionen, roher Segment-Peak daneben.";
        if (!summary.physicalGate.allowed || player == null) {
            return new MetricExplainer.Explanation("tracking-speed",
                    summary.physicalGate.refusalEn("Top-speed claim"),
                    summary.physicalGate.refusalDe("Top-Tempo-Behauptung"),
                    "anything about this player's speed; an unclaimed number is not a zero.",
                    "irgendetwas über das Tempo dieses Spielers; eine nicht behauptete "
                            + "Zahl ist keine Null.",
                    "coverage " + pct(summary.physicalGate.effectiveCoverage)
                            + " against the " + pct(TrackingProvenance.MIN_PHYSICAL_COVERAGE)
                            + " floor; " + summary.counts.observedPositions
                            + " observed positions in " + summary.counts.usableFrames
                            + " usable frames.",
                    "Abdeckung " + pct(summary.physicalGate.effectiveCoverage)
                            + " gegen die Schwelle von "
                            + pct(TrackingProvenance.MIN_PHYSICAL_COVERAGE) + "; "
                            + summary.counts.observedPositions
                            + " beobachtete Positionen in " + summary.counts.usableFrames
                            + " nutzbaren Frames.",
                    "import a better-covered window or fix calibration/identity "
                            + "quality in the pipeline, then read speed.",
                    "ein besser abgedecktes Fenster importieren oder Kalibrier-/"
                            + "Identitätsqualität in der Pipeline verbessern, dann Tempo lesen.",
                    "What would this clip need before a top speed could be claimed?",
                    "Was bräuchte dieser Clip, bevor ein Top-Tempo behauptet werden könnte?",
                    provenanceEn, provenanceDe);
        }
        return new MetricExplainer.Explanation("tracking-speed",
                player.label + " reached " + num(player.topSpeedSmoothedMps, 1)
                        + " m/s smoothed over "
                        + num(TrackingPhysicalAnalytics.SMOOTH_WINDOW_S, 1)
                        + " s (raw segment peak " + num(player.topSpeedRawMps, 1)
                        + " m/s) in this window.",
                player.label + " erreichte " + num(player.topSpeedSmoothedMps, 1)
                        + " m/s geglättet über "
                        + num(TrackingPhysicalAnalytics.SMOOTH_WINDOW_S, 1)
                        + " s (roher Segment-Peak " + num(player.topSpeedRawMps, 1)
                        + " m/s) in diesem Fenster.",
                "that this is the player's true top speed: smoothing lowers peaks, "
                        + "a short window may contain no maximal effort, and detected "
                        + "positions carry calibration error inside the number.",
                "dass dies das wahre Top-Tempo des Spielers ist: Glättung senkt Peaks, "
                        + "ein kurzes Fenster enthält vielleicht keine maximale "
                        + "Anstrengung, und erkannte Positionen tragen Kalibrierfehler "
                        + "in der Zahl.",
                "player coverage " + pct(player.coverage) + " (" + player.observedFrames
                        + "/" + player.usableFrames + " frames), "
                        + player.jumpSegmentsExcluded
                        + " jump segments excluded as probable ID switches.",
                "Spielerabdeckung " + pct(player.coverage) + " (" + player.observedFrames
                        + "/" + player.usableFrames + " Frames), "
                        + player.jumpSegmentsExcluded
                        + " Sprungsegmente als wahrscheinliche ID-Wechsel ausgeschlossen.",
                "watch the fastest effort on video and compare windows before "
                        + "ranking players by speed.",
                "den schnellsten Lauf im Video ansehen und Fenster vergleichen, bevor "
                        + "Spieler nach Tempo gereiht werden.",
                "Would this number survive a different smoothing window — and is the "
                        + "raw peak close enough to trust the shape of the effort?",
                "Würde diese Zahl ein anderes Glättungsfenster überleben — und liegt "
                        + "der rohe Peak nah genug, um der Form des Laufs zu trauen?",
                provenanceEn, provenanceDe);
    }

    /** Distance explainer, same gate/refusal shape as speed. */
    static MetricExplainer.Explanation trackingDistance(
            TrackingPhysicalAnalytics.PlayerLine player,
            TrackingImportSummary.Summary summary) {
        String provenanceEn = "source: " + summary.provenance.labelEn()
                + "; definition: sum of accepted segment distances between "
                + "observed positions; gaps over "
                + num(TrackingPhysicalAnalytics.MAX_GAP_S, 1)
                + " s and jump segments excluded and counted.";
        String provenanceDe = "Quelle: " + summary.provenance.labelDe()
                + "; Definition: Summe akzeptierter Segmentdistanzen zwischen "
                + "beobachteten Positionen; Lücken über "
                + num(TrackingPhysicalAnalytics.MAX_GAP_S, 1)
                + " s und Sprungsegmente ausgeschlossen und gezählt.";
        if (!summary.physicalGate.allowed || player == null) {
            return new MetricExplainer.Explanation("tracking-distance",
                    summary.physicalGate.refusalEn("Distance claim"),
                    summary.physicalGate.refusalDe("Distanz-Behauptung"),
                    "anything about this player's running volume; an unclaimed "
                            + "number is not a zero.",
                    "irgendetwas über das Laufpensum dieses Spielers; eine nicht "
                            + "behauptete Zahl ist keine Null.",
                    "coverage " + pct(summary.physicalGate.effectiveCoverage)
                            + " against the " + pct(TrackingProvenance.MIN_PHYSICAL_COVERAGE)
                            + " floor; " + summary.counts.observedPositions
                            + " observed positions in " + summary.counts.usableFrames
                            + " usable frames.",
                    "Abdeckung " + pct(summary.physicalGate.effectiveCoverage)
                            + " gegen die Schwelle von "
                            + pct(TrackingProvenance.MIN_PHYSICAL_COVERAGE) + "; "
                            + summary.counts.observedPositions
                            + " beobachtete Positionen in " + summary.counts.usableFrames
                            + " nutzbaren Frames.",
                    "import a better-covered window, then read distance.",
                    "ein besser abgedecktes Fenster importieren, dann Distanz lesen.",
                    "Whose distance would this file mostly measure — the players', "
                            + "or the camera's field of view?",
                    "Wessen Distanz würde diese Datei hauptsächlich messen — die der "
                            + "Spieler oder die des Kamerabilds?",
                    provenanceEn, provenanceDe);
        }
        return new MetricExplainer.Explanation("tracking-distance",
                player.label + " covered " + num(player.distanceM, 0) + " m in "
                        + num(player.trackedSeconds, 1) + " tracked seconds ("
                        + num(player.highSpeedDistanceM, 0) + " m at ≥"
                        + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1) + " m/s, "
                        + num(player.sprintDistanceM, 0) + " m at ≥"
                        + num(TrackingAnalytics.SPRINT_SPEED_MPS, 1) + " m/s).",
                player.label + " legte " + num(player.distanceM, 0) + " m in "
                        + num(player.trackedSeconds, 1) + " getrackten Sekunden zurück ("
                        + num(player.highSpeedDistanceM, 0) + " m mit ≥"
                        + num(TrackingAnalytics.HIGH_INTENSITY_SPEED_MPS, 1) + " m/s, "
                        + num(player.sprintDistanceM, 0) + " m mit ≥"
                        + num(TrackingAnalytics.SPRINT_SPEED_MPS, 1) + " m/s).",
                "a match total or a fitness judgement: this is one window, "
                        + "off-camera running is missing, and identity switches "
                        + "split one player into several tracks.",
                "eine Spielsumme oder ein Fitnessurteil: Das ist ein Fenster, "
                        + "Laufen außerhalb des Bildes fehlt, und ID-Wechsel teilen "
                        + "einen Spieler in mehrere Tracks.",
                "player coverage " + pct(player.coverage) + " (" + player.observedFrames
                        + "/" + player.usableFrames + " frames), " + player.gapsSkipped
                        + " gaps skipped, " + player.jumpSegmentsExcluded
                        + " jump segments excluded.",
                "Spielerabdeckung " + pct(player.coverage) + " (" + player.observedFrames
                        + "/" + player.usableFrames + " Frames), " + player.gapsSkipped
                        + " Lücken übersprungen, " + player.jumpSegmentsExcluded
                        + " Sprungsegmente ausgeschlossen.",
                "compare distance per tracked minute and coverage before comparing "
                        + "players or windows.",
                "Distanz pro getrackter Minute und Abdeckung vergleichen, bevor "
                        + "Spieler oder Fenster verglichen werden.",
                "If this player left the frame for a minute, what would the total "
                        + "do — and would you notice from the number alone?",
                "Wenn dieser Spieler eine Minute aus dem Bild wäre, was täte die "
                        + "Summe — und würdest du es an der Zahl allein merken?",
                provenanceEn, provenanceDe);
    }

    /** Space-control explainer (nearest-player Voronoi, stated as such). */
    static MetricExplainer.Explanation spaceControl(
            TrackingPhysicalAnalytics.Report report,
            TrackingImportSummary.Summary summary) {
        String provenanceEn = "source: " + summary.provenance.labelEn()
                + "; definition: share of " + TrackingPhysicalAnalytics.SPACE_COLS
                + "×" + TrackingPhysicalAnalytics.SPACE_ROWS
                + " grid cells whose nearest observed player is on each team, "
                + "averaged over sampled frames. Not time-to-intercept pitch control.";
        String provenanceDe = "Quelle: " + summary.provenance.labelDe()
                + "; Definition: Anteil der " + TrackingPhysicalAnalytics.SPACE_COLS
                + "×" + TrackingPhysicalAnalytics.SPACE_ROWS
                + "-Rasterzellen, deren nächster beobachteter Spieler je Team "
                + "angehört, gemittelt über abgetastete Frames. Keine "
                + "Time-to-Intercept-Raumkontrolle.";
        if (!summary.shapeGate.allowed || report == null
                || !Double.isFinite(report.home.spaceControlShare)) {
            return new MetricExplainer.Explanation("tracking-pitch-control",
                    summary.shapeGate.allowed
                            ? "Space-control claim refused: no sampled frame had "
                                    + "observed players on both sides."
                            : summary.shapeGate.refusalEn("Space-control claim"),
                    summary.shapeGate.allowed
                            ? "Raumkontroll-Behauptung verweigert: Kein abgetasteter "
                                    + "Frame hatte beobachtete Spieler auf beiden Seiten."
                            : summary.shapeGate.refusalDe("Raumkontroll-Behauptung"),
                    "anything about which team controlled space.",
                    "irgendetwas darüber, welches Team Raum kontrollierte.",
                    "coverage " + pct(summary.shapeGate.effectiveCoverage)
                            + " against the " + pct(TrackingProvenance.MIN_SHAPE_COVERAGE)
                            + " floor; " + summary.counts.usableFrames + " usable frames.",
                    "Abdeckung " + pct(summary.shapeGate.effectiveCoverage)
                            + " gegen die Schwelle von "
                            + pct(TrackingProvenance.MIN_SHAPE_COVERAGE) + "; "
                            + summary.counts.usableFrames + " nutzbare Frames.",
                    "import a window with both teams in frame, then read space.",
                    "ein Fenster mit beiden Teams im Bild importieren, dann Raum lesen.",
                    "Who is missing from this picture, and whose space would they take?",
                    "Wer fehlt in diesem Bild, und wessen Raum nähme er?",
                    provenanceEn, provenanceDe);
        }
        return new MetricExplainer.Explanation("tracking-pitch-control",
                "Home is nearest to " + pct(report.home.spaceControlShare)
                        + " of cells, away to " + pct(report.away.spaceControlShare)
                        + ", averaged over " + report.home.spaceFramesSampled
                        + " sampled frames.",
                "Heim ist " + pct(report.home.spaceControlShare)
                        + " der Zellen am nächsten, Auswärts "
                        + pct(report.away.spaceControlShare) + ", gemittelt über "
                        + report.home.spaceFramesSampled + " abgetastete Frames.",
                "professional pitch control: nearest-player Voronoi ignores "
                        + "velocity, reaction time, body orientation and the ball, "
                        + "and off-camera players control nothing here.",
                "professionelle Raumkontrolle: Nächster-Spieler-Voronoi ignoriert "
                        + "Geschwindigkeit, Reaktionszeit, Körperausrichtung und den "
                        + "Ball, und Spieler außerhalb des Bildes kontrollieren hier nichts.",
                "mean visible home " + num(report.home.meanVisible, 1) + ", away "
                        + num(report.away.meanVisible, 1)
                        + " players/frame — the denominator is visible players, "
                        + "not 11 v 11.",
                "sichtbar im Mittel Heim " + num(report.home.meanVisible, 1)
                        + ", Auswärts " + num(report.away.meanVisible, 1)
                        + " Spieler/Frame — der Nenner ist sichtbare Spieler, "
                        + "nicht 11 gegen 11.",
                "check the moments behind the mean on the replay before coaching "
                        + "the shape.",
                "die Momente hinter dem Mittel im Replay prüfen, bevor die Form "
                        + "gecoacht wird.",
                "If the far-side winger is off-camera, whose share is inflated?",
                "Wenn der Flügelspieler auf der fernen Seite außerhalb des Bildes "
                        + "ist, wessen Anteil ist aufgebläht?",
                provenanceEn, provenanceDe);
    }

    private static String pct(double share) {
        if (!Double.isFinite(share)) return "unknown";
        return Math.round(share * 100.0) + "%";
    }

    private static String num(double value, int decimals) {
        if (!Double.isFinite(value)) return "unknown";
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
