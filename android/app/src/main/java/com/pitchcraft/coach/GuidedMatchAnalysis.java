package com.pitchcraft.coach;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
/**
 * Guided Match Analysis (12 Dec 2026): choose any match — including a new one —
 * and learn to analyse it by deciding, committing, and getting answered.
 *
 * <p>The learning model is the owner's three stages, in code:
 * <ol>
 *   <li><b>GUIDED</b> — pre-match brief, worked example, phase prompts and hints.
 *       Predictions are committed before any data reveal; each phase read is
 *       committed before its evidence line is shown.</li>
 *   <li><b>TRY ON MY OWN</b> — the same match-analysis job with scaffolding
 *       removed: no worked example, no hints, no phase reveals until the full
 *       report is committed.</li>
 *   <li><b>FEEDBACK</b> — event-data checks where StatsBomb data exists, a
 *       Coach K challenge context, the existing four-axis reasoning rubric,
 *       evidence recorded to the competency profile, and a "Tested next time"
 *       follow-up scheduled for a later imported match.</li>
 * </ol>
 *
 * <p>Scaffolding fades with competency evidence from completed analyses of the
 * same focus type. The first analysis of a new type always starts guided, even
 * if another type has already faded to solo. The fade thresholds are explicit
 * starting rules, not validated learning science; the stored history is the
 * evidence a later calibration can use.
 *
 * <p>New-match mode is honest by construction: with no event data the session
 * is labelled video-only, feedback judges reasoning quality only, and the
 * committed reads stay stored. When a matching StatsBomb match is imported
 * later, {@link #recheckPending} checks those same reads against the data.
 * Event data is never fabricated for a match that has none.
 *
 * <p>Data source where present: StatsBomb Open Data under the StatsBomb
 * Public Data User Agreement. Video is the official YouTube embed only
 * (see StudyMatchVerification / StudyVideoActivity); nothing is downloaded
 * or hosted. Pure logic + JSON storage; the screen is
 * {@link GuidedMatchAnalysisScreen}.
 */
final class GuidedMatchAnalysis {
    static final String KEY = "guided.match.analysis.v1";
    static final int MAX_SESSIONS = 50;
    static final int MIN_READS_FOR_REPORT = 3;
    static final long ASSIGNMENT_GAP_MS = 3L * 24 * 60 * 60 * 1000;
    enum Focus {
        FULL_MATCH("Full match", GuidedMatchModelCopy.C_FOCUS_FULL_MATCH),
        BUILD_UP("Build-up", GuidedMatchModelCopy.C_FOCUS_BUILD_UP),
        PRESSING("Pressing", GuidedMatchModelCopy.C_FOCUS_PRESSING),
        TRANSITIONS("Transitions", GuidedMatchModelCopy.C_FOCUS_TRANSITIONS),
        FINAL_THIRD("Final third", GuidedMatchModelCopy.C_FOCUS_FINAL_THIRD),
        SET_PIECES("Set pieces", GuidedMatchModelCopy.C_FOCUS_SET_PIECES),
        OPPOSITION_REPORT("Opposition report", GuidedMatchModelCopy.C_FOCUS_OPPOSITION);
        /** English label, kept for existing callers; never stored/compared. */
        final String label;
        private final int copyIndex;
        Focus(String label, int copyIndex) {
            this.label = label;
            this.copyIndex = copyIndex;
        }
        String label(boolean german) { return copy(german, copyIndex); }
    }
    /** The owner's three stages. FEEDBACK follows both guided and solo attempts. */
    enum Stage { GUIDED, SOLO, FEEDBACK }
    /** How much help the attempt carries. Fades with evidence; see progression. */
    enum Scaffold { FULL, LIGHT, NONE }

    enum State { BRIEF, WALKTHROUGH, REPORT, FEEDBACK, COMPLETE }

    enum DataMode { EVENT_DATA, VIDEO_ONLY }

    enum Verdict { CONFIRMED, PARTLY, REFUTED, UNCHECKABLE, PENDING_DATA }

    private GuidedMatchAnalysis() { }

    // ------------------------------------------------------------ copy (DE)

    /** Device-locale German, matching MetricExplainerView.german(). */
    static boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    private static String copy(boolean german, int index) {
        return GuidedMatchModelCopy.copy(german, index);
    }

    private static String fmt(boolean german, int index, Object... args) {
        return GuidedMatchModelCopy.fmt(german, index, args);
    }

    // ------------------------------------------------------------------ model

    /** A match the learner chose, from search/import, catalogue, study list or manual entry. */
    static final class Choice {
        String key = "";
        String title = "";
        String home = "";
        String away = "";
        String competition = "";
        String date = "";
        String sourceLabel = "";
        String youtubeId = "";
        String channel = "";
        /** StudyMatchVerification.Status name, or "" when no video check applies. */
        String verificationStatus = "";
        long statsBombMatchId;
        String importedSourceId = "";
        String importedSourceMatchId = "";
        boolean canonical;
        String brief = "";
        String teaches = "";
        String archetype = "";
        boolean hasEventData;

        String title() {
            if (!title.isEmpty()) return title;
            return home + " v " + away;
        }

        DataMode dataMode() {
            return hasEventData ? DataMode.EVENT_DATA : DataMode.VIDEO_ONLY;
        }

        String dataLabel() { return dataLabel(german()); }

        String dataLabel(boolean german) {
            return copy(german, hasEventData ? GuidedMatchModelCopy.C_DATA_LABEL_EVENT : GuidedMatchModelCopy.C_DATA_LABEL_VIDEO);
        }
    }

    /**
     * D-15 single match report: guided reads + report + provenance in
     * markdown, shareable as text and printable via PdfExporter.printAnalysis
     * (previously dead). No invented numbers: only what the session holds.
     */
    static String reportMarkdown(Session s) { return reportMarkdown(s, german()); }

    static String reportMarkdown(Session s, boolean german) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(s.choice.title()).append("\n\n");
        if (!s.choice.competition.isEmpty()) sb.append(s.choice.competition);
        if (!s.choice.date.isEmpty()) sb.append(" · ").append(s.choice.date);
        sb.append("\n").append(fmt(german, GuidedMatchModelCopy.C_REPORT_DATA, s.choice.dataLabel(german)))
                .append("\n").append(fmt(german, GuidedMatchModelCopy.C_REPORT_SOURCE, s.choice.sourceLabel))
                .append("\n\n");
        sb.append(copy(german, GuidedMatchModelCopy.C_REPORT_PHASE_READS)).append("\n");
        for (Read r : s.reads) {
            sb.append("- ").append(r.phaseId).append(": ").append(r.observation)
                    .append(" [").append(r.verdict).append("]");
            sb.append("\n");
        }
        sb.append("\n").append(copy(german, GuidedMatchModelCopy.C_REPORT_HEADING)).append("\n");
        sb.append(fmt(german, GuidedMatchModelCopy.C_REPORT_OBSERVATION, s.report.observation)).append("\n");
        sb.append(fmt(german, GuidedMatchModelCopy.C_REPORT_INTERPRETATION, s.report.interpretation)).append("\n");
        sb.append(fmt(german, GuidedMatchModelCopy.C_REPORT_FALSIFICATION, s.report.falsification)).append("\n");
        if (!s.feedbackLines.isEmpty()) {
            sb.append("\n").append(copy(german, GuidedMatchModelCopy.C_REPORT_FEEDBACK)).append("\n");
            for (String line : s.feedbackLines) sb.append("- ").append(line).append("\n");
        }
        sb.append("\n").append(copy(german, GuidedMatchModelCopy.C_REPORT_METHODS)).append("\n");
        return sb.toString();
    }

    static Choice fromImported(ImportedMatches.Record r, StatsBombStore.Match data) { return fromImported(r, data, german()); }

    static Choice fromImported(ImportedMatches.Record r, StatsBombStore.Match data,
                               boolean german) {
        Choice c = new Choice();
        if (r == null) return c;
        c.key = "imported:" + r.sourceId + ":" + r.sourceMatchId;
        c.home = safe(r.homeTeam);
        c.away = safe(r.awayTeam);
        c.competition = safe(r.competition);
        c.date = safe(r.date);
        c.sourceLabel = fmt(german, GuidedMatchModelCopy.C_SOURCE_IMPORTED, safe(r.sourceId),
                r.snapshotLabel == null || r.snapshotLabel.isEmpty()
                        ? "" : " · " + r.snapshotLabel);
        c.youtubeId = safe(r.youtubeId);
        c.statsBombMatchId = r.storeMatchId;
        c.importedSourceId = safe(r.sourceId);
        c.importedSourceMatchId = safe(r.sourceMatchId);
        c.hasEventData = data != null && !data.events.isEmpty();
        if (data != null) {
            if (c.home.isEmpty()) c.home = safe(data.homeTeam);
            if (c.away.isEmpty()) c.away = safe(data.awayTeam);
            if (c.date.isEmpty()) c.date = safe(data.date);
            if (c.competition.isEmpty()) c.competition = safe(data.competition);
            c.statsBombMatchId = data.id;
        }
        return c;
    }

    static Choice fromStored(StatsBombStore.Match m) { return fromStored(m, german()); }

    static Choice fromStored(StatsBombStore.Match m, boolean german) {
        Choice c = new Choice();
        if (m == null) return c;
        c.key = "statsbomb:" + m.id;
        c.home = safe(m.homeTeam);
        c.away = safe(m.awayTeam);
        c.competition = safe(m.competition);
        c.date = safe(m.date);
        c.sourceLabel = copy(german, GuidedMatchModelCopy.C_SOURCE_STORED);
        c.statsBombMatchId = m.id;
        c.hasEventData = !m.events.isEmpty();
        return c;
    }

    static Choice fromStudy(StudyMatches.Match m, StatsBombStore.Match data) { return fromStudy(m, data, german()); }

    static Choice fromStudy(StudyMatches.Match m, StatsBombStore.Match data,
                            boolean german) {
        Choice c = new Choice();
        if (m == null) return c;
        c.key = "study:" + safe(m.id);
        c.title = safe(m.title);
        c.home = safe(m.home);
        c.away = safe(m.away);
        c.competition = safe(m.competition);
        c.date = safe(m.date);
        c.sourceLabel = copy(german, GuidedMatchModelCopy.C_SOURCE_STUDY);
        c.youtubeId = safe(m.youtubeId);
        c.channel = safe(m.channel);
        c.brief = safe(m.note);
        if (data != null && sameTeams(c.home, c.away, data.homeTeam, data.awayTeam)) {
            c.statsBombMatchId = data.id;
            c.hasEventData = !data.events.isEmpty();
            c.sourceLabel += copy(german, GuidedMatchModelCopy.C_SOURCE_STUDY_EVENT);
        }
        return c;
    }

    static Choice fromCanonical(CanonicalLibrary.Match m, StatsBombStore.Match data) { return fromCanonical(m, data, german()); }

    static Choice fromCanonical(CanonicalLibrary.Match m, StatsBombStore.Match data,
                                boolean german) {
        Choice c = new Choice();
        if (m == null) return c;
        c.key = "canonical:" + m.matchId;
        c.home = safe(m.home);
        c.away = safe(m.away);
        c.competition = safe(m.competition);
        c.date = safe(m.date);
        c.sourceLabel = copy(german, GuidedMatchModelCopy.C_SOURCE_CANONICAL);
        c.statsBombMatchId = m.matchId;
        c.canonical = true;
        c.brief = safe(m.brief);
        c.teaches = safe(m.teaches);
        c.archetype = safe(m.archetype);
        c.hasEventData = data != null && data.id == m.matchId && !data.events.isEmpty();
        return c;
    }

    /**
     * A new/recent match entered by hand. The caller must have verified the
     * YouTube video against the expected official channel first
     * (StudyMatchVerification); this factory refuses an unverified video so a
     * manual entry can never silently become "official".
     */
    static Choice manual(String home, String away, String date, String competition,
                         String youtubeId, String channel, String verificationStatus) {
        return manual(home, away, date, competition, youtubeId, channel,
                verificationStatus, german());
    }

    static Choice manual(String home, String away, String date, String competition,
                         String youtubeId, String channel, String verificationStatus,
                         boolean german) {
        if (home == null || home.trim().isEmpty() || away == null || away.trim().isEmpty()) return null;
        if (!"VERIFIED".equals(verificationStatus)) return null;
        Choice c = new Choice();
        c.home = home.trim();
        c.away = away.trim();
        c.date = safe(date).trim();
        c.competition = safe(competition).trim();
        c.youtubeId = safe(youtubeId).trim();
        c.channel = safe(channel).trim();
        c.verificationStatus = verificationStatus;
        c.key = "manual:" + normalise(c.home) + "-v-" + normalise(c.away)
                + (c.date.isEmpty() ? "" : ":" + c.date);
        c.sourceLabel = copy(german, GuidedMatchModelCopy.C_SOURCE_MANUAL);
        c.hasEventData = false;
        return c;
    }

    /**
     * D-03: a catalogue pick (scores/link only) as a guided VIDEO-ONLY
     * choice. No verified-video claim is made (unlike manual()); the
     * session is honest video analysis until event data is imported.
     * Title is "Home v Away" as shown in the index.
     */
    static Choice fromCatalogue(String title, String competition, String date) { return fromCatalogue(title, competition, date, german()); }

    static Choice fromCatalogue(String title, String competition, String date,
                                boolean german) {
        Choice c = new Choice();
        String t = safe(title).trim();
        int sep = t.indexOf(" v ");
        c.home = sep > 0 ? t.substring(0, sep).trim() : t;
        c.away = sep > 0 ? t.substring(sep + 3).trim() : "";
        c.title = t;
        c.competition = safe(competition).trim();
        c.date = safe(date).trim();
        c.key = "catalogue:" + normalise(c.home) + "-v-" + normalise(c.away)
                + (c.date.isEmpty() ? "" : ":" + c.date);
        c.sourceLabel = copy(german, GuidedMatchModelCopy.C_SOURCE_CATALOGUE);
        c.hasEventData = false;
        return c;
    }

    /** Pending catalogue pick handed from Analyse/MatchVideo to this screen. */
    static final String PENDING_KEY = "guided.pending.catalogue.v1";

    static void savePendingCatalogue(KeyValueStore kv, String title,
            String competition, String date) {
        if (kv == null) return;
        kv.put(PENDING_KEY, safe(title) + "\n" + safe(competition) + "\n" + safe(date));
    }

    static Choice pendingCatalogue(KeyValueStore kv) { return pendingCatalogue(kv, german()); }

    static Choice pendingCatalogue(KeyValueStore kv, boolean german) {
        if (kv == null) return null;
        String raw = kv.get(PENDING_KEY, "");
        if (raw == null || raw.trim().isEmpty()) return null;
        String[] parts = raw.split("\n", -1);
        return fromCatalogue(parts[0], parts.length > 1 ? parts[1] : "",
                parts.length > 2 ? parts[2] : "", german);
    }

    static void clearPendingCatalogue(KeyValueStore kv) {
        if (kv != null) kv.remove(PENDING_KEY);
    }

    /** One guided phase: watch, decide, commit — then (guided + data) get answered. */
    static final class Phase {
        final String id;
        final String title;
        final String watchPrompt;
        final String decidePrompt;
        final String hint;
        final String workedExample;

        Phase(String id, String title, String watchPrompt, String decidePrompt,
              String hint, String workedExample) {
            this.id = id;
            this.title = title;
            this.watchPrompt = watchPrompt;
            this.decidePrompt = decidePrompt;
            this.hint = hint;
            this.workedExample = workedExample;
        }
    }

    static List<Phase> phasesFor(Focus focus) { return phasesFor(focus, german()); }

    static List<Phase> phasesFor(Focus focus, boolean german) {
        List<Phase> out = new ArrayList<>();
        if (focus == Focus.OPPOSITION_REPORT) {
            out.add(phase("shape", copy(german, GuidedMatchModelCopy.C_OPP_SHAPE_TITLE),
                    copy(german, GuidedMatchModelCopy.C_OPP_SHAPE_WATCH),
                    copy(german, GuidedMatchModelCopy.C_OPP_SHAPE_DECIDE),
                    copy(german, GuidedMatchModelCopy.C_OPP_SHAPE_HINT),
                    copy(german, GuidedMatchModelCopy.C_OPP_SHAPE_EXAMPLE)));
            out.add(phase("buildup", copy(german, GuidedMatchModelCopy.C_OPP_BUILDUP_TITLE),
                    copy(german, GuidedMatchModelCopy.C_OPP_BUILDUP_WATCH),
                    copy(german, GuidedMatchModelCopy.C_OPP_BUILDUP_DECIDE),
                    copy(german, GuidedMatchModelCopy.C_OPP_BUILDUP_HINT),
                    copy(german, GuidedMatchModelCopy.C_OPP_BUILDUP_EXAMPLE)));
            out.add(phase("press", copy(german, GuidedMatchModelCopy.C_OPP_PRESS_TITLE),
                    copy(german, GuidedMatchModelCopy.C_OPP_PRESS_WATCH),
                    copy(german, GuidedMatchModelCopy.C_OPP_PRESS_DECIDE),
                    copy(german, GuidedMatchModelCopy.C_OPP_PRESS_HINT),
                    copy(german, GuidedMatchModelCopy.C_OPP_PRESS_EXAMPLE)));
            out.add(phase("chances", copy(german, GuidedMatchModelCopy.C_OPP_CHANCES_TITLE),
                    copy(german, GuidedMatchModelCopy.C_OPP_CHANCES_WATCH),
                    copy(german, GuidedMatchModelCopy.C_OPP_CHANCES_DECIDE),
                    copy(german, GuidedMatchModelCopy.C_OPP_CHANCES_HINT),
                    copy(german, GuidedMatchModelCopy.C_OPP_CHANCES_EXAMPLE)));
            out.add(phase("setpieces", copy(german, GuidedMatchModelCopy.C_OPP_SETPIECES_TITLE),
                    copy(german, GuidedMatchModelCopy.C_OPP_SETPIECES_WATCH),
                    copy(german, GuidedMatchModelCopy.C_OPP_SETPIECES_DECIDE),
                    copy(german, GuidedMatchModelCopy.C_OPP_SETPIECES_HINT),
                    copy(german, GuidedMatchModelCopy.C_OPP_SETPIECES_EXAMPLE)));
            out.add(phase("gameplan", copy(german, GuidedMatchModelCopy.C_OPP_GAMEPLAN_TITLE),
                    copy(german, GuidedMatchModelCopy.C_OPP_GAMEPLAN_WATCH),
                    copy(german, GuidedMatchModelCopy.C_OPP_GAMEPLAN_DECIDE),
                    copy(german, GuidedMatchModelCopy.C_OPP_GAMEPLAN_HINT),
                    copy(german, GuidedMatchModelCopy.C_OPP_GAMEPLAN_EXAMPLE)));
            return out;
        }
        out.add(phase("buildup", copy(german, GuidedMatchModelCopy.C_MAIN_BUILDUP_TITLE),
                copy(german, GuidedMatchModelCopy.C_MAIN_BUILDUP_WATCH),
                copy(german, GuidedMatchModelCopy.C_MAIN_BUILDUP_DECIDE),
                copy(german, GuidedMatchModelCopy.C_MAIN_BUILDUP_HINT),
                copy(german, GuidedMatchModelCopy.C_MAIN_BUILDUP_EXAMPLE)));
        out.add(phase("pressing", copy(german, GuidedMatchModelCopy.C_MAIN_PRESSING_TITLE),
                copy(german, GuidedMatchModelCopy.C_MAIN_PRESSING_WATCH),
                copy(german, GuidedMatchModelCopy.C_MAIN_PRESSING_DECIDE),
                copy(german, GuidedMatchModelCopy.C_MAIN_PRESSING_HINT),
                copy(german, GuidedMatchModelCopy.C_MAIN_PRESSING_EXAMPLE)));
        out.add(phase("transitions", copy(german, GuidedMatchModelCopy.C_MAIN_TRANSITIONS_TITLE),
                copy(german, GuidedMatchModelCopy.C_MAIN_TRANSITIONS_WATCH),
                copy(german, GuidedMatchModelCopy.C_MAIN_TRANSITIONS_DECIDE),
                copy(german, GuidedMatchModelCopy.C_MAIN_TRANSITIONS_HINT),
                copy(german, GuidedMatchModelCopy.C_MAIN_TRANSITIONS_EXAMPLE)));
        out.add(phase("finalthird", copy(german, GuidedMatchModelCopy.C_MAIN_FINALTHIRD_TITLE),
                copy(german, GuidedMatchModelCopy.C_MAIN_FINALTHIRD_WATCH),
                copy(german, GuidedMatchModelCopy.C_MAIN_FINALTHIRD_DECIDE),
                copy(german, GuidedMatchModelCopy.C_MAIN_FINALTHIRD_HINT),
                copy(german, GuidedMatchModelCopy.C_MAIN_FINALTHIRD_EXAMPLE)));
        out.add(phase("setpieces", copy(german, GuidedMatchModelCopy.C_MAIN_SETPIECES_TITLE),
                copy(german, GuidedMatchModelCopy.C_MAIN_SETPIECES_WATCH),
                copy(german, GuidedMatchModelCopy.C_MAIN_SETPIECES_DECIDE),
                copy(german, GuidedMatchModelCopy.C_MAIN_SETPIECES_HINT),
                copy(german, GuidedMatchModelCopy.C_MAIN_SETPIECES_EXAMPLE)));
        out.add(phase("gamestate", copy(german, GuidedMatchModelCopy.C_MAIN_GAMESTATE_TITLE),
                copy(german, GuidedMatchModelCopy.C_MAIN_GAMESTATE_WATCH),
                copy(german, GuidedMatchModelCopy.C_MAIN_GAMESTATE_DECIDE),
                copy(german, GuidedMatchModelCopy.C_MAIN_GAMESTATE_HINT),
                copy(german, GuidedMatchModelCopy.C_MAIN_GAMESTATE_EXAMPLE)));
        if (focus != null && focus != Focus.FULL_MATCH) {
            // Focus sessions keep the full-match spine but lead with the focus phase,
            // so a first set-piece analysis still starts from match context.
            String leadId = focus == Focus.BUILD_UP ? "buildup"
                    : focus == Focus.PRESSING ? "pressing"
                    : focus == Focus.TRANSITIONS ? "transitions"
                    : focus == Focus.FINAL_THIRD ? "finalthird"
                    : "setpieces";
            for (int i = 0; i < out.size(); i++) {
                if (leadId.equals(out.get(i).id)) {
                    Phase lead = out.remove(i);
                    out.add(0, lead);
                    break;
                }
            }
        }
        return out;
    }

    private static Phase phase(String id, String title, String watch, String decide,
                               String hint, String example) {
        return new Phase(id, title, watch, decide, hint, example);
    }

    /** A committed pre-match prediction. Choice is home / away / even. */
    static final class Prediction {
        String id = "";
        String question = "";
        String choice = "";
        String reasoning = "";
        long committedAtMs;
        Verdict verdict = Verdict.PENDING_DATA;
        String evidenceLine = "";
    }

    static List<Prediction> predictionQuestions(Choice choice) { return predictionQuestions(choice, german()); }

    static List<Prediction> predictionQuestions(Choice choice, boolean german) {
        String home = choice == null || choice.home.isEmpty()
                ? copy(german, GuidedMatchModelCopy.C_PRED_HOME) : choice.home;
        String away = choice == null || choice.away.isEmpty()
                ? copy(german, GuidedMatchModelCopy.C_PRED_AWAY) : choice.away;
        List<Prediction> out = new ArrayList<>();
        out.add(prediction("territory", copy(german, GuidedMatchModelCopy.C_PRED_TERRITORY), home, away, german));
        out.add(prediction("chances", copy(german, GuidedMatchModelCopy.C_PRED_CHANCES), home, away, german));
        out.add(prediction("setpieces", copy(german, GuidedMatchModelCopy.C_PRED_SETPIECES), home, away, german));
        out.add(prediction("pressing", copy(german, GuidedMatchModelCopy.C_PRED_PRESSING), home, away, german));
        return out;
    }

    private static Prediction prediction(String id, String question, String home,
                                         String away, boolean german) {
        Prediction p = new Prediction();
        p.id = id;
        p.question = fmt(german, GuidedMatchModelCopy.C_PRED_FORMAT, question, home, away);
        return p;
    }

    /** One structured phase read, committed before any reveal for that phase. */
    static final class Read {
        String phaseId = "";
        int minute = -1;
        String observation = "";
        /** home / away / even / change-home / change-away. */
        String decision = "";
        String adjustment = "";
        int confidence; // 1..5, 0 = not stated
        long committedAtMs;
        Verdict verdict = Verdict.PENDING_DATA;
        String evidenceLine = "";
    }

    /** The full report committed before feedback. Fields map to FeedbackRubric axes. */
    static final class Report {
        String observation = "";
        String interpretation = "";
        String falsification = "";
        String principle = "";
        String adjustment = "";
        String outcomeTitle = "";
        String outcomeTeam = "";
        String outcomeMetric = "";
        double outcomeThreshold = Double.NaN;
        boolean outcomeAtLeast = true;
        long committedAtMs;
    }

    static final class Session {
        String id = "";
        long createdAtMs;
        long updatedAtMs;
        long completedAtMs;
        Focus focus = Focus.FULL_MATCH;
        /** Support level of the attempt: GUIDED or SOLO. FEEDBACK is the post-commit stage. */
        Stage attemptStage = Stage.GUIDED;
        Scaffold scaffold = Scaffold.FULL;
        State state = State.BRIEF;
        Choice choice = new Choice();
        String homeShapeGuess = "";
        String awayShapeGuess = "";
        final List<Prediction> predictions = new ArrayList<>();
        final List<Read> reads = new ArrayList<>();
        Report report = new Report();
        final List<String> feedbackLines = new ArrayList<>();
        /** StatsBombClaimCheck.Verdict name for the committed observation; "" when there was no claim or no data. */
        String claimVerdict = "";
        int rubricObservation = -1;
        int rubricInterpretation = -1;
        int rubricFalsification = -1;
        int rubricPrinciple = -1;
        String rubricNotes = "";
        boolean evidenceRecorded;
        String outcomeStatus = ""; // SCHEDULED / ACTIVATED / CHECKED / ""
        String outcomeCheckId = "";
        boolean pendingData;
        long dataRecheckedAtMs;
        String assignmentDate = "";

        Stage currentStage() {
            return state == State.FEEDBACK || state == State.COMPLETE
                    ? Stage.FEEDBACK : attemptStage;
        }

        double rubricAverage() {
            if (rubricObservation < 0) return -1;
            return (rubricObservation + rubricInterpretation + rubricFalsification + rubricPrinciple) / 4.0;
        }

        String title() { return title(german()); }

        String title(boolean german) {
            // A fresh session holds an empty Choice (non-null); its title
            // would be " v ", so fall back to the session title until a
            // match is actually chosen.
            if (choice == null || (choice.title.isEmpty()
                    && choice.home.isEmpty() && choice.away.isEmpty())) {
                return copy(german, GuidedMatchModelCopy.C_SESSION_TITLE);
            }
            return choice.title();
        }
    }

    static final class Progression {
        final Stage stage;
        final Scaffold scaffold;
        final int completedSameFocus;
        final double averageRubric;
        final String reason;

        Progression(Stage stage, Scaffold scaffold, int completed, double avg, String reason) {
            this.stage = stage;
            this.scaffold = scaffold;
            this.completedSameFocus = completed;
            this.averageRubric = avg;
            this.reason = reason;
        }
    }

    static final class Assignment {
        final boolean due;
        final Focus focus;
        final Progression progression;
        final String sessionId;
        final String title;
        final String line;

        Assignment(boolean due, Focus focus, Progression progression, String sessionId,
                   String title, String line) {
            this.due = due;
            this.focus = focus;
            this.progression = progression;
            this.sessionId = sessionId == null ? "" : sessionId;
            this.title = title;
            this.line = line;
        }
    }

    // ------------------------------------------------------------- progression

    /**
     * Scaffolding fade, from competency evidence of the same focus type only.
     * First of a type: GUIDED/FULL, always. Then LIGHT guided after one solid
     * completed analysis; SOLO/NONE after two strong or three completed.
     * Weak rubric evidence keeps full scaffolding. Starting rule, labelled as
     * such in the UI; not a validated threshold.
     */
    static Progression progressionFor(List<Session> sessions, Focus focus) { return progressionFor(sessions, focus, german()); }

    static Progression progressionFor(List<Session> sessions, Focus focus,
                                      boolean german) {
        int completed = 0;
        double sum = 0;
        int scored = 0;
        if (sessions != null) {
            for (Session s : sessions) {
                if (s == null || s.focus != focus || s.state != State.COMPLETE) continue;
                completed++;
                double avg = s.rubricAverage();
                if (avg >= 0) { sum += avg; scored++; }
            }
        }
        double avg = scored == 0 ? -1 : sum / scored;
        if (completed == 0) {
            return new Progression(Stage.GUIDED, Scaffold.FULL, 0, avg,
                    fmt(german, GuidedMatchModelCopy.C_PROG_FIRST, german ? focus.label(true)
                            : focus.label.toLowerCase(Locale.ROOT)));
        }
        if (avg >= 0 && avg < 5.0) {
            return new Progression(Stage.GUIDED, Scaffold.FULL, completed, avg,
                    fmt(german, GuidedMatchModelCopy.C_PROG_THIN, fmt(avg)));
        }
        if (completed >= 3 || (completed >= 2 && avg >= 7.0)) {
            return new Progression(Stage.SOLO, Scaffold.NONE, completed, avg,
                    copy(german, GuidedMatchModelCopy.C_PROG_SOLO));
        }
        return new Progression(Stage.GUIDED, Scaffold.LIGHT, completed, avg,
                copy(german, GuidedMatchModelCopy.C_PROG_FADE));
    }

    static Progression progression(KeyValueStore store, Focus focus) { return progression(store, focus, german()); }

    static Progression progression(KeyValueStore store, Focus focus, boolean german) {
        return progressionFor(all(store), focus, german);
    }

    // ------------------------------------------------------------------- store

    static List<Session> all(KeyValueStore store) {
        List<Session> parsed = parseStrict(store == null ? "" : store.get(KEY, ""));
        return parsed == null ? new ArrayList<>() : parsed;
    }

    static Session byId(KeyValueStore store, String id) {
        if (id == null) return null;
        for (Session s : all(store)) if (id.equals(s.id)) return s;
        return null;
    }

    static Session active(KeyValueStore store) {
        for (Session s : all(store)) {
            if (s.state != State.COMPLETE) return s;
        }
        return null;
    }

    static List<Session> history(KeyValueStore store) {
        List<Session> out = new ArrayList<>();
        for (Session s : all(store)) if (s.state == State.COMPLETE) out.add(s);
        return out;
    }

    /** Creates and stores a session at the evidence-based stage. Null on bad input/corrupt store. */
    static Session create(KeyValueStore store, Choice choice, Focus focus, long nowMs) {
        return create(store, choice, focus, nowMs, null);
    }

    /**
     * Creates a session, optionally requesting GUIDED refresh or SOLO challenge.
     * A first-of-type analysis cannot be forced solo: it starts guided.
     */
    static Session create(KeyValueStore store, Choice choice, Focus focus, long nowMs,
                          Stage requestedStage) { return create(store, choice, focus, nowMs, requestedStage, german()); }

    static Session create(KeyValueStore store, Choice choice, Focus focus, long nowMs,
                          Stage requestedStage, boolean german) {
        if (store == null || choice == null || focus == null) return null;
        if (choice.home.isEmpty() || choice.away.isEmpty()) return null;
        List<Session> sessions = parseStrict(store.get(KEY, ""));
        if (sessions == null) return null;
        Progression p = progressionFor(sessions, focus, german);
        Session s = new Session();
        s.id = "gma-" + nowMs + "-" + sessions.size();
        s.createdAtMs = nowMs;
        s.updatedAtMs = nowMs;
        s.focus = focus;
        s.attemptStage = p.stage;
        s.scaffold = p.scaffold;
        if (requestedStage == Stage.GUIDED) {
            s.attemptStage = Stage.GUIDED;
            if (s.scaffold == Scaffold.NONE) s.scaffold = Scaffold.LIGHT;
        } else if (requestedStage == Stage.SOLO && p.completedSameFocus > 0) {
            s.attemptStage = Stage.SOLO;
            s.scaffold = Scaffold.NONE;
        }
        s.state = State.BRIEF;
        s.choice = choice;
        s.pendingData = !choice.hasEventData;
        s.predictions.addAll(predictionQuestions(choice, german));
        sessions.add(0, s);
        while (sessions.size() > MAX_SESSIONS) sessions.remove(sessions.size() - 1);
        return write(store, sessions) ? s : null;
    }

    static boolean save(KeyValueStore store, Session session) {
        if (store == null || session == null || session.id.isEmpty()) return false;
        List<Session> sessions = parseStrict(store.get(KEY, ""));
        if (sessions == null) return false;
        boolean found = false;
        for (int i = 0; i < sessions.size(); i++) {
            if (session.id.equals(sessions.get(i).id)) {
                sessions.set(i, session);
                found = true;
            }
        }
        if (!found) sessions.add(0, session);
        while (sessions.size() > MAX_SESSIONS) sessions.remove(sessions.size() - 1);
        return write(store, sessions);
    }

    // ------------------------------------------------------------ state machine

    /** Brief → walkthrough. Every prediction needs a committed choice first. */
    static Session commitPredictions(KeyValueStore store, String id, List<Prediction> predictions,
                                     String homeShapeGuess, String awayShapeGuess, long nowMs) {
        Session s = byId(store, id);
        if (s == null || s.state != State.BRIEF || predictions == null) return null;
        Map<String, Prediction> byId = new LinkedHashMap<>();
        for (Prediction p : predictions) if (p != null) byId.put(p.id, p);
        for (Prediction required : s.predictions) {
            Prediction given = byId.get(required.id);
            if (given == null || !isTeamChoice(given.choice)) return null;
            required.choice = given.choice;
            required.reasoning = safe(given.reasoning).trim();
            required.committedAtMs = nowMs;
            required.verdict = Verdict.PENDING_DATA;
            required.evidenceLine = "";
        }
        s.homeShapeGuess = safe(homeShapeGuess).trim();
        s.awayShapeGuess = safe(awayShapeGuess).trim();
        s.state = State.WALKTHROUGH;
        s.updatedAtMs = nowMs;
        return save(store, s) ? s : null;
    }

    /** Adds/replaces one phase read. Reads cannot be logged before predictions commit. */
    static Session addRead(KeyValueStore store, String id, Read read, long nowMs) {
        Session s = byId(store, id);
        if (s == null || read == null) return null;
        if (s.state != State.WALKTHROUGH && s.state != State.REPORT) return null;
        if (read.phaseId == null || read.phaseId.isEmpty()) return null;
        if (read.observation == null || read.observation.trim().isEmpty()) return null;
        if (!isReadDecision(read.decision)) return null;
        read.observation = read.observation.trim();
        read.adjustment = safe(read.adjustment).trim();
        read.confidence = Math.max(0, Math.min(5, read.confidence));
        read.committedAtMs = nowMs;
        read.verdict = Verdict.PENDING_DATA;
        read.evidenceLine = "";
        boolean replaced = false;
        for (int i = 0; i < s.reads.size(); i++) {
            if (read.phaseId.equals(s.reads.get(i).phaseId)) {
                s.reads.set(i, read);
                replaced = true;
            }
        }
        if (!replaced) s.reads.add(read);
        s.updatedAtMs = nowMs;
        return save(store, s) ? s : null;
    }

    static Session beginReport(KeyValueStore store, String id, long nowMs) {
        Session s = byId(store, id);
        if (s == null || s.state != State.WALKTHROUGH) return null;
        if (s.reads.size() < MIN_READS_FOR_REPORT) return null;
        s.state = State.REPORT;
        s.updatedAtMs = nowMs;
        return save(store, s) ? s : null;
    }

    /**
     * Report → feedback. This is the reveal point: solo attempts get no data
     * verdicts before this call. Computes data feedback when a matching event
     * match is supplied, scores reasoning with FeedbackRubric, records evidence
     * once, and schedules the Tested-next-time follow-up as an intent that
     * activates on a later import (never judged on an older match by accident).
     */
    static Session commitReport(KeyValueStore store, String id, Report report,
                                StatsBombStore.Match data, long nowMs) {
        return commitReport(store, id, report, data, null, nowMs);
    }

    /** Pool-aware commit: xT lines fit on every imported match (D-07). */
    static Session commitReport(KeyValueStore store, String id, Report report,
                                StatsBombStore.Match data,
                                List<StatsBombStore.Match> pool, long nowMs) { return commitReport(store, id, report, data, pool, nowMs, german()); }

    static Session commitReport(KeyValueStore store, String id, Report report,
                                StatsBombStore.Match data,
                                List<StatsBombStore.Match> pool, long nowMs,
                                boolean german) {
        Session s = byId(store, id);
        if (s == null || report == null) return null;
        if (s.state != State.REPORT && s.state != State.WALKTHROUGH) return null;
        if (s.reads.size() < MIN_READS_FOR_REPORT) return null;
        if (isBlank(report.observation) || isBlank(report.interpretation)
                || isBlank(report.falsification) || isBlank(report.principle)) return null;
        report.observation = report.observation.trim();
        report.interpretation = report.interpretation.trim();
        report.falsification = report.falsification.trim();
        report.principle = report.principle.trim();
        report.adjustment = safe(report.adjustment).trim();
        report.committedAtMs = nowMs;
        s.report = report;

        boolean hasData = data != null && !data.events.isEmpty()
                && sameTeams(s.choice.home, s.choice.away, data.homeTeam, data.awayTeam);
        if (hasData) {
            s.choice.hasEventData = true;
            s.choice.statsBombMatchId = data.id;
            s.pendingData = false;
            applyDataFeedback(s, data, pool, german);
        } else {
            s.pendingData = true;
            for (Prediction p : s.predictions) {
                p.verdict = Verdict.PENDING_DATA;
                p.evidenceLine = copy(german, GuidedMatchModelCopy.C_FB_NO_DATA_PRED);
            }
            for (Read r : s.reads) {
                r.verdict = Verdict.PENDING_DATA;
                r.evidenceLine = copy(german, GuidedMatchModelCopy.C_FB_VIDEO_READ);
            }
            s.feedbackLines.clear();
            s.feedbackLines.add(copy(german, GuidedMatchModelCopy.C_FB_NO_DATA_1));
            s.feedbackLines.add(copy(german, GuidedMatchModelCopy.C_FB_NO_DATA_2));
        }

        FeedbackRubric.RubricResult rubric = new FeedbackRubric(store).score(
                report.observation, report.interpretation, report.falsification, report.principle);
        s.rubricObservation = rubric.observation;
        s.rubricInterpretation = rubric.interpretation;
        s.rubricFalsification = rubric.falsification;
        s.rubricPrinciple = rubric.principle;
        s.rubricNotes = FeedbackRubric.feedbackLine(rubric);
        if (!s.evidenceRecorded) {
            new FeedbackRubric(store).record(rubric, s.id,
                    fmt(german, GuidedMatchModelCopy.C_EVIDENCE_TITLE, s.focus.label(german)));
            s.evidenceRecorded = true;
        }
        if (!isBlank(report.outcomeTitle) && !isBlank(report.outcomeTeam)
                && !isBlank(report.outcomeMetric) && Double.isFinite(report.outcomeThreshold)) {
            s.outcomeStatus = "SCHEDULED";
        }
        s.state = State.FEEDBACK;
        s.updatedAtMs = nowMs;
        return save(store, s) ? s : null;
    }

    static Session complete(KeyValueStore store, String id, long nowMs) {
        Session s = byId(store, id);
        if (s == null || s.state != State.FEEDBACK) return null;
        s.state = State.COMPLETE;
        s.completedAtMs = nowMs;
        s.updatedAtMs = nowMs;
        return save(store, s) ? s : null;
    }

    /**
     * Re-checks video-only sessions against newly imported StatsBomb matches.
     * A match must be the same team pair; date must agree when the session has
     * one, otherwise the team pair must be unique. Returns changed sessions.
     */
    static List<Session> recheckPending(KeyValueStore store, List<StatsBombStore.Match> matches,
                                        long nowMs) { return recheckPending(store, matches, nowMs, german()); }

    static List<Session> recheckPending(KeyValueStore store, List<StatsBombStore.Match> matches,
                                        long nowMs, boolean german) {
        List<Session> changed = new ArrayList<>();
        if (store == null || matches == null) return changed;
        List<Session> sessions = parseStrict(store.get(KEY, ""));
        if (sessions == null) return changed;
        boolean dirty = false;
        for (Session s : sessions) {
            if (!s.pendingData) continue;
            if (s.state != State.FEEDBACK && s.state != State.COMPLETE) continue;
            StatsBombStore.Match match = findRecheckMatch(s, matches);
            if (match == null) continue;
            s.choice.hasEventData = true;
            s.choice.statsBombMatchId = match.id;
            s.pendingData = false;
            s.dataRecheckedAtMs = nowMs;
            applyDataFeedback(s, match, matches, german);
            s.feedbackLines.add(0, copy(german, GuidedMatchModelCopy.C_FB_RECHECK));
            s.updatedAtMs = nowMs;
            changed.add(s);
            dirty = true;
        }
        if (dirty) write(store, sessions);
        return changed;
    }

    private static StatsBombStore.Match findRecheckMatch(Session s,
                                                         List<StatsBombStore.Match> matches) {
        StatsBombStore.Match found = null;
        for (StatsBombStore.Match m : matches) {
            if (m == null || m.events.isEmpty()) continue;
            if (s.choice.statsBombMatchId != 0 && m.id == s.choice.statsBombMatchId) return m;
            if (!sameTeams(s.choice.home, s.choice.away, m.homeTeam, m.awayTeam)) continue;
            if (!s.choice.date.isEmpty() && !s.choice.date.equals(safe(m.date))) continue;
            if (found != null && found.id != m.id) return null; // ambiguous pair, no date
            found = m;
        }
        return found;
    }

    /**
     * Activates scheduled Tested-next-time intents when a later imported match
     * for the outcome team exists. importedAtByMatchId supplies import times;
     * a match refreshed/imported before the report was committed never judges it.
     */
    static List<Session> activateOutcomeChecks(KeyValueStore store,
                                               List<StatsBombStore.Match> matches,
                                               Map<Long, Long> importedAtByMatchId,
                                               long nowMs) {
        List<Session> changed = new ArrayList<>();
        if (store == null || matches == null) return changed;
        List<Session> sessions = parseStrict(store.get(KEY, ""));
        if (sessions == null) return changed;
        boolean dirty = false;
        for (Session s : sessions) {
            if (!"SCHEDULED".equals(s.outcomeStatus) || s.report == null) continue;
            OutcomeCheck.Metric metric = metricNamed(s.report.outcomeMetric);
            if (metric == null) continue;
            StatsBombStore.Match judge = null;
            long judgeImportedAt = Long.MAX_VALUE;
            for (StatsBombStore.Match m : matches) {
                if (m == null || m.events.isEmpty()) continue;
                if (m.id == s.choice.statsBombMatchId) continue;
                if (!s.report.outcomeTeam.equals(m.homeTeam)
                        && !s.report.outcomeTeam.equals(m.awayTeam)) continue;
                long importedAt = importedAtByMatchId == null ? m.refreshedAtMs
                        : importedAtByMatchId.containsKey(m.id)
                        ? importedAtByMatchId.get(m.id) : m.refreshedAtMs;
                if (importedAt <= s.report.committedAtMs) continue;
                if (importedAt < judgeImportedAt) {
                    judge = m;
                    judgeImportedAt = importedAt;
                }
            }
            if (judge == null) continue;
            OutcomeCheck.Check check = OutcomeCheck.record(store, nowMs,
                    "guided-match:" + s.id, s.report.outcomeTitle, s.report.outcomeTeam,
                    metric, s.report.outcomeThreshold, s.report.outcomeAtLeast,
                    judge.id, s.choice.statsBombMatchId);
            if (check == null) continue;
            s.outcomeStatus = "ACTIVATED";
            s.outcomeCheckId = check.id;
            s.updatedAtMs = nowMs;
            changed.add(s);
            dirty = true;
        }
        if (dirty) write(store, sessions);
        return changed;
    }

    // -------------------------------------------------------------- assignment

    /** Daily-session assignment: continue active work, else assign the next focus when due. */
    static Assignment assignment(KeyValueStore store, long nowMs) { return assignment(store, nowMs, german()); }

    static Assignment assignment(KeyValueStore store, long nowMs, boolean german) {
        List<Session> sessions = all(store);
        for (Session s : sessions) {
            if (s.state != State.COMPLETE) {
                return new Assignment(true, s.focus,
                        progressionFor(sessions, s.focus, german), s.id,
                        fmt(german, GuidedMatchModelCopy.C_ASSIGN_CONTINUE, s.title(german)),
                        stageLine(s, german) + " · " + s.focus.label(german)
                                + " · " + s.choice.dataLabel(german));
            }
        }
        long lastCompleted = 0;
        for (Session s : sessions) lastCompleted = Math.max(lastCompleted, s.completedAtMs);
        Focus next = nextFocus(sessions);
        Progression p = progressionFor(sessions, next, german);
        boolean due = lastCompleted == 0 || nowMs - lastCompleted >= ASSIGNMENT_GAP_MS;
        return new Assignment(due, next, p, "",
                fmt(german, due ? GuidedMatchModelCopy.C_ASSIGN_TODAY : GuidedMatchModelCopy.C_ASSIGN_NEXT, next.label(german)),
                fmt(german, GuidedMatchModelCopy.C_ASSIGN_LINE, p.reason));
    }

    private static Focus nextFocus(List<Session> sessions) {
        Focus[] order = {Focus.FULL_MATCH, Focus.SET_PIECES, Focus.OPPOSITION_REPORT,
                Focus.PRESSING, Focus.BUILD_UP, Focus.TRANSITIONS, Focus.FINAL_THIRD};
        Focus best = Focus.FULL_MATCH;
        int bestCompleted = Integer.MAX_VALUE;
        long bestLast = Long.MAX_VALUE;
        for (Focus f : order) {
            int completed = 0;
            long last = 0;
            for (Session s : sessions) {
                if (s.focus == f && s.state == State.COMPLETE) {
                    completed++;
                    last = Math.max(last, s.completedAtMs);
                }
            }
            if (completed < bestCompleted || (completed == bestCompleted && last < bestLast)) {
                best = f;
                bestCompleted = completed;
                bestLast = last;
            }
        }
        return best;
    }

    static String stageLine(Session s) { return stageLine(s, german()); }

    static String stageLine(Session s, boolean german) {
        if (s == null) return "";
        switch (s.currentStage()) {
            case GUIDED:
                return copy(german, s.scaffold == Scaffold.FULL
                        ? GuidedMatchModelCopy.C_STAGE_GUIDED_FULL : GuidedMatchModelCopy.C_STAGE_GUIDED_FADING);
            case SOLO:
                return copy(german, GuidedMatchModelCopy.C_STAGE_SOLO);
            default:
                return copy(german, GuidedMatchModelCopy.C_STAGE_FEEDBACK);
        }
    }

    // ---------------------------------------------------------------- feedback

    /** Guided phase reveal after a committed read; "" for solo or video-only. */
    static String phaseReveal(Session s, StatsBombStore.Match data, String phaseId) {
        return phaseReveal(s, data, phaseId, null);
    }

    /** Pool-aware reveal: the xT line fits on the imported pool (D-07). */
    static String phaseReveal(Session s, StatsBombStore.Match data, String phaseId,
                              List<StatsBombStore.Match> pool) { return phaseReveal(s, data, phaseId, pool, german()); }

    static String phaseReveal(Session s, StatsBombStore.Match data, String phaseId,
                              List<StatsBombStore.Match> pool, boolean german) {
        if (s == null || s.attemptStage != Stage.GUIDED) return "";
        if (data == null || data.events.isEmpty()) return "";
        return phaseEvidenceLine(s, data, phaseId, pool, german);
    }

    private static void applyDataFeedback(Session s, StatsBombStore.Match data,
                                          List<StatsBombStore.Match> pool,
                                          boolean german) {
        String home = s.choice.home;
        String away = s.choice.away;
        // Team names in the event file are the authority for metric calls.
        if (sameTeams(home, away, data.awayTeam, data.homeTeam)
                && !sameTeams(home, away, data.homeTeam, data.awayTeam)) {
            home = data.awayTeam;
            away = data.homeTeam;
        } else {
            home = data.homeTeam;
            away = data.awayTeam;
        }
        for (Prediction p : s.predictions) {
            judgePrediction(s, p, data, home, away, pool, german);
        }
        for (Read r : s.reads) {
            String leader = phaseLeader(r.phaseId, data, home, away);
            r.evidenceLine = phaseEvidenceLine(s, data, r.phaseId, pool, german);
            if (leader.isEmpty()) {
                r.verdict = Verdict.UNCHECKABLE;
            } else if ("change-home".equals(r.decision) || "change-away".equals(r.decision)) {
                String teamNeedingChange = "change-home".equals(r.decision) ? "home" : "away";
                r.verdict = leader.equals(teamNeedingChange) ? Verdict.REFUTED
                        : "even".equals(leader) ? Verdict.PARTLY : Verdict.CONFIRMED;
            } else {
                r.verdict = verdictFor(r.decision, leader);
            }
        }
        s.feedbackLines.clear();
        s.feedbackLines.addAll(dataFeedbackLines(s, data, home, away, pool, german));
    }

    private static void judgePrediction(Session s, Prediction p, StatsBombStore.Match data,
                                        String home, String away,
                                        List<StatsBombStore.Match> pool,
                                        boolean german) {
        String leader;
        String line;
        if ("territory".equals(p.id)) {
            double hs = territoryShare(data.events, home);
            double as = territoryShare(data.events, away);
            leader = leader(hs, as, 0.05);
            int[] homeCounts = territoryCounts(data.events, home);
            int[] awayCounts = territoryCounts(data.events, away);
            line = fmt(german, GuidedMatchModelCopy.C_JUDGE_TERRITORY, home, pct(hs), away, pct(as),
                    AnalysisConfidence.proportionReading(
                            fmt(german, GuidedMatchModelCopy.C_JUDGE_SHARE_LABEL, home),
                            homeCounts[0], homeCounts[1], german),
                    AnalysisConfidence.proportionReading(
                            fmt(german, GuidedMatchModelCopy.C_JUDGE_SHARE_LABEL, away),
                            awayCounts[0], awayCounts[1], german));
        } else if ("chances".equals(p.id)) {
            double hx = xg(data.events, home);
            double ax = xg(data.events, away);
            leader = leader(hx, ax, 0.25);
            // Lane 5: evidence carries the full six-part guided read for
            // xG (both teams), xA and VAEP — not headline fragments.
            String source = copy(german, GuidedMatchModelCopy.C_JUDGE_STORED_SOURCE);
            line = fmt(german, GuidedMatchModelCopy.C_JUDGE_CHANCES,
                    StatsBombAnalysis.teamXgReading(data.events, home, german),
                    StatsBombAnalysis.teamXgReading(data.events, away, german),
                    StatsBombAnalysis.xgExplanation(data.events, home, source).textEn(),
                    StatsBombAnalysis.xgExplanation(data.events, away, source).textEn(),
                    StatsBombAnalysis.xaExplanation(data.events, source).textEn(),
                    StatsBombAnalysis.vaepExplanation(data.events,
                            home + " vs " + away, data.truncated, pool,
                            source).textEn());
        } else if ("setpieces".equals(p.id)) {
            double hx = setPieceXg(data.events, home);
            double ax = setPieceXg(data.events, away);
            leader = leader(hx, ax, 0.15);
            line = fmt(german, GuidedMatchModelCopy.C_JUDGE_SETPIECES, home, fmt(hx), away, fmt(ax));
        } else if ("pressing".equals(p.id)) {
            double hp = pressingScore(data.events, home);
            double ap = pressingScore(data.events, away);
            leader = leader(hp, ap, 1.0);
            line = fmt(german, GuidedMatchModelCopy.C_JUDGE_PRESSING, home, Math.round(hp),
                    away, Math.round(ap));
        } else {
            leader = "";
            line = copy(german, GuidedMatchModelCopy.C_JUDGE_NONE);
        }
        p.evidenceLine = line;
        p.verdict = leader.isEmpty() ? Verdict.UNCHECKABLE : verdictFor(p.choice, leader);
    }

    private static Verdict verdictFor(String predicted, String actualLeader) {
        if (predicted == null || actualLeader == null || actualLeader.isEmpty()) {
            return Verdict.UNCHECKABLE;
        }
        if (predicted.equals(actualLeader)) return Verdict.CONFIRMED;
        if ("even".equals(predicted) || "even".equals(actualLeader)) return Verdict.PARTLY;
        return Verdict.REFUTED;
    }

    private static String leader(double homeValue, double awayValue, double evenBand) {
        if (Math.abs(homeValue - awayValue) <= evenBand) return "even";
        return homeValue > awayValue ? "home" : "away";
    }

    private static String phaseLeader(String phaseId, StatsBombStore.Match data,
                                      String home, String away) {
        if ("buildup".equals(phaseId)) {
            return leader(StatsBombAnalysis.progressivePasses(data.events, home).size(),
                    StatsBombAnalysis.progressivePasses(data.events, away).size(), 2);
        }
        if ("pressing".equals(phaseId) || "press".equals(phaseId)) {
            return leader(pressingScore(data.events, home), pressingScore(data.events, away), 1);
        }
        if ("transitions".equals(phaseId)) {
            return leader(transitionShots(data.events, home),
                    transitionShots(data.events, away), 0);
        }
        if ("finalthird".equals(phaseId) || "chances".equals(phaseId)) {
            return leader(xg(data.events, home), xg(data.events, away), 0.25);
        }
        if ("setpieces".equals(phaseId)) {
            return leader(setPieceXg(data.events, home), setPieceXg(data.events, away), 0.15);
        }
        if ("gamestate".equals(phaseId) || "gameplan".equals(phaseId) || "shape".equals(phaseId)) {
            return leader(goals(data.events, home), goals(data.events, away), 0);
        }
        return "";
    }

    /**
     * Phase evidence with its guided interpretation attached (means / does
     * not prove / next check). The numbers alone are in
     * {@link #phaseEvidenceNumbers}; no caller should show them without the
     * interpretation, so this wrapper is the public entry point.
     */
    static String phaseEvidenceLine(Session s, StatsBombStore.Match data, String phaseId) {
        return phaseEvidenceLine(s, data, phaseId, null);
    }

    static String phaseEvidenceLine(Session s, StatsBombStore.Match data,
                                    String phaseId,
                                    List<StatsBombStore.Match> pool) { return phaseEvidenceLine(s, data, phaseId, pool, german()); }

    static String phaseEvidenceLine(Session s, StatsBombStore.Match data,
                                    String phaseId,
                                    List<StatsBombStore.Match> pool,
                                    boolean german) {
        String numbers = phaseEvidenceNumbers(s, data, phaseId, pool, german);
        if (numbers.isEmpty()) return "";
        return numbers + " " + phaseInterpretation(phaseId, german).text();
    }

    /** What a phase's numbers mean, what they do not prove, and the next check. */
    static AnalysisConfidence.Interpretation phaseInterpretation(String phaseId) { return phaseInterpretation(phaseId, german()); }

    static AnalysisConfidence.Interpretation phaseInterpretation(String phaseId,
                                                                 boolean german) {
        String id = phaseId == null ? "" : phaseId;
        if ("buildup".equals(id)) {
            return AnalysisConfidence.interpretation(
                    copy(german, GuidedMatchModelCopy.C_INTERP_BUILDUP_MEANS),
                    copy(german, GuidedMatchModelCopy.C_INTERP_BUILDUP_NOT),
                    copy(german, GuidedMatchModelCopy.C_INTERP_BUILDUP_NEXT), german);
        }
        if ("pressing".equals(id) || "press".equals(id)) {
            return AnalysisConfidence.interpretation(
                    copy(german, GuidedMatchModelCopy.C_INTERP_PRESSING_MEANS),
                    copy(german, GuidedMatchModelCopy.C_INTERP_PRESSING_NOT),
                    copy(german, GuidedMatchModelCopy.C_INTERP_PRESSING_NEXT), german);
        }
        if ("transitions".equals(id)) {
            return AnalysisConfidence.interpretation(
                    copy(german, GuidedMatchModelCopy.C_INTERP_TRANSITIONS_MEANS),
                    copy(german, GuidedMatchModelCopy.C_INTERP_TRANSITIONS_NOT),
                    copy(german, GuidedMatchModelCopy.C_INTERP_TRANSITIONS_NEXT), german);
        }
        if ("finalthird".equals(id) || "chances".equals(id)) {
            return AnalysisConfidence.interpretation(
                    copy(german, GuidedMatchModelCopy.C_INTERP_FINALTHIRD_MEANS),
                    copy(german, GuidedMatchModelCopy.C_INTERP_FINALTHIRD_NOT),
                    copy(german, GuidedMatchModelCopy.C_INTERP_FINALTHIRD_NEXT), german);
        }
        if ("setpieces".equals(id)) {
            return AnalysisConfidence.interpretation(
                    copy(german, GuidedMatchModelCopy.C_INTERP_SETPIECES_MEANS),
                    copy(german, GuidedMatchModelCopy.C_INTERP_SETPIECES_NOT),
                    copy(german, GuidedMatchModelCopy.C_INTERP_SETPIECES_NEXT), german);
        }
        if ("gamestate".equals(id) || "gameplan".equals(id) || "shape".equals(id)) {
            return AnalysisConfidence.interpretation(
                    copy(german, GuidedMatchModelCopy.C_INTERP_GAMESTATE_MEANS),
                    copy(german, GuidedMatchModelCopy.C_INTERP_GAMESTATE_NOT),
                    copy(german, GuidedMatchModelCopy.C_INTERP_GAMESTATE_NEXT), german);
        }
        return AnalysisConfidence.interpretation(
                copy(german, GuidedMatchModelCopy.C_INTERP_DEFAULT_MEANS),
                fmt(german, GuidedMatchModelCopy.C_INTERP_DEFAULT_NOT, AnalysisConfidence.eventDataCaveat(german)),
                copy(german, GuidedMatchModelCopy.C_INTERP_DEFAULT_NEXT), german);
    }

    private static String phaseEvidenceNumbers(Session s, StatsBombStore.Match data,
                                               String phaseId,
                                               List<StatsBombStore.Match> pool,
                                               boolean german) {
        if (s == null || data == null || data.events.isEmpty()) return "";
        String home = data.homeTeam;
        String away = data.awayTeam;
        if ("buildup".equals(phaseId)) {
            return fmt(german, GuidedMatchModelCopy.C_EV_PROGRESSIVE, home,
                    StatsBombAnalysis.progressivePasses(data.events, home).size(), away,
                    StatsBombAnalysis.progressivePasses(data.events, away).size(),
                    StatsBombAnalysis.passDirectionAndLanes(data.events, home).reading(german));
        }
        if ("pressing".equals(phaseId) || "press".equals(phaseId)) {
            return StatsBombAnalysis.pressingReading(
                    StatsBombAnalysis.pressingTriggers(data.events, home),
                    StatsBombAnalysis.pressures(data.events, home).size(), home, german)
                    + " " + StatsBombAnalysis.pressingReading(
                    StatsBombAnalysis.pressingTriggers(data.events, away),
                    StatsBombAnalysis.pressures(data.events, away).size(), away, german);
        }
        if ("transitions".equals(phaseId)) {
            return fmt(german, GuidedMatchModelCopy.C_EV_TRANSITIONS, home,
                    transitionShots(data.events, home), away,
                    transitionShots(data.events, away), home,
                    StatsBombAnalysis.forcedTurnovers(data.events, home).size(), away,
                    StatsBombAnalysis.forcedTurnovers(data.events, away).size());
        }
        if ("finalthird".equals(phaseId) || "chances".equals(phaseId)) {
            String xt = xtLine(data, home, away, pool, german);
            List<StatsBombAnalysis.ShotContext> shots = StatsBombAnalysis.xgContext(data.events, home);
            shots.addAll(StatsBombAnalysis.xgContext(data.events, away));
            StatsBombAnalysis.ShotContext best = null;
            for (StatsBombAnalysis.ShotContext shot : shots) {
                if (best == null || shot.xg > best.xg) best = shot;
            }
            return StatsBombAnalysis.teamXgReading(data.events, home, german) + " "
                    + StatsBombAnalysis.teamXgReading(data.events, away, german)
                    + (xt.isEmpty() ? "" : " " + xt)
                    + (best == null ? "" : fmt(german, GuidedMatchModelCopy.C_EV_BEST_CHANCE, best.reading(german)));
        }
        if ("setpieces".equals(phaseId)) {
            return setPieceLine(data, home, german) + " " + setPieceLine(data, away, german);
        }
        if ("gamestate".equals(phaseId) || "gameplan".equals(phaseId) || "shape".equals(phaseId)) {
            return fmt(german, GuidedMatchModelCopy.C_EV_GOALS, home, goals(data.events, home), away,
                    goals(data.events, away),
                    StatsBombAnalysis.tempoByBlock(data.events, home).reading(german),
                    StatsBombAnalysis.tempoByBlock(data.events, away).reading(german));
        }
        return "";
    }

    private static List<String> dataFeedbackLines(Session s, StatsBombStore.Match data,
                                                  String home, String away,
                                                  List<StatsBombStore.Match> pool,
                                                  boolean german) {
        List<String> lines = new ArrayList<>();
        lines.add(fmt(german, GuidedMatchModelCopy.C_FB_EVENT_DATA, data.events.size(),
                data.truncated ? copy(german, GuidedMatchModelCopy.C_FB_TRIMMED) : ""));
        double coverage = data.totalEvents > 0
                ? (double) data.events.size() / data.totalEvents : Double.NaN;
        lines.add(AnalysisConfidence.reliabilityReading(
                        copy(german, GuidedMatchModelCopy.C_FB_THIS_FILE), data.events.size(), coverage,
                        copy(german, GuidedMatchModelCopy.C_FB_STORED_SHARE), german)
                + " " + AnalysisConfidence.eventDataCaveat(german)
                + " " + AnalysisConfidence.oneMatchCaveat(german));
        lines.add(fmt(german, GuidedMatchModelCopy.C_FB_TERRITORY, home,
                pct(territoryShare(data.events, home)), away,
                pct(territoryShare(data.events, away))));
        lines.add(fmt(german, GuidedMatchModelCopy.C_FB_SEQUENCES, sequenceSummary(data.events, home),
                sequenceSummary(data.events, away)));
        String xt = xtLine(data, home, away, pool, german);
        if (!xt.isEmpty()) lines.add(xt);
        lines.add(phaseEvidenceLine(s, data, "finalthird", pool, german));
        lines.add(phaseEvidenceLine(s, data, "setpieces", pool, german));
        // ClaimCheck: the coach's own reading against the stored events. Verdicts, citations
        // and the sample-size gate come from the tested engine; nothing is invented here.
        String claim = s.report == null ? "" : s.report.observation;
        s.claimVerdict = "";
        if (!claim.trim().isEmpty()) {
            StatsBombClaimCheck.Result cc = StatsBombClaimCheck.check(
                    claim, data.events, home, away, data.sample, data.totalEvents, german);
            s.claimVerdict = cc.verdict.name();
            for (String line : cc.lines) lines.add(fmt(german, GuidedMatchModelCopy.C_FB_CLAIM, line));
        }
        return lines;
    }

    // ------------------------------------------------------------------ metrics

    // Metrics bodies live in GuidedMatchMetrics (god-file split); signatures here unchanged.
    static int[] territoryCounts(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.territoryCounts(events, team);
    }
    static double territoryShare(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.territoryShare(events, team);
    }
    static double xg(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.xg(events, team);
    }
    static double setPieceXg(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.setPieceXg(events, team);
    }
    static double pressingScore(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.pressingScore(events, team);
    }
    static int transitionShots(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.transitionShots(events, team);
    }
    static int goals(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.goals(events, team);
    }
    static String sequenceSummary(List<StatsBombStore.Event> events, String team) {
        return GuidedMatchMetrics.sequenceSummary(events, team);
    }
    private static String setPieceLine(StatsBombStore.Match data, String team,
                                       boolean german) {
        return GuidedMatchMetrics.setPieceLine(data, team, german);
    }
    private static String xtLine(StatsBombStore.Match data, String home, String away,
                                 java.util.List<StatsBombStore.Match> pool, boolean german) {
        return GuidedMatchMetrics.xtLine(data, home, away, pool, german);
    }
    /** Average event location by recorded position — an event shape, not tracking formation. */
    static final class ShapePoint {
        final String position;
        final double x;
        final double y;
        final int count;

        ShapePoint(String position, double x, double y, int count) {
            this.position = position;
            this.x = x;
            this.y = y;
            this.count = count;
        }
    }

    static List<ShapePoint> shapePoints(StatsBombStore.Match data, String team) { return shapePoints(data, team, german()); }

    static List<ShapePoint> shapePoints(StatsBombStore.Match data, String team,
                                        boolean german) {
        Map<String, double[]> sums = new LinkedHashMap<>();
        if (data != null && team != null) {
            boolean flip = team.equals(data.awayTeam);
            for (StatsBombStore.Event e : data.events) {
                if (e == null || !team.equals(e.team) || !e.hasLocation()) continue;
                String position = e.position == null || e.position.isEmpty()
                        ? copy(german, GuidedMatchModelCopy.C_SHAPE_UNKNOWN) : e.position;
                double[] fixed = StatsBombStore.fixedPoint(e.x, e.y, flip);
                double[] sum = sums.get(position);
                if (sum == null) {
                    sum = new double[3];
                    sums.put(position, sum);
                }
                sum[0] += fixed[0];
                sum[1] += fixed[1];
                sum[2] += 1;
            }
        }
        List<ShapePoint> out = new ArrayList<>();
        for (Map.Entry<String, double[]> e : sums.entrySet()) {
            double n = e.getValue()[2];
            if (n > 0) out.add(new ShapePoint(e.getKey(), e.getValue()[0] / n,
                    e.getValue()[1] / n, (int) n));
        }
        return out;
    }

    // ------------------------------------------------------------- brief/coach

    static List<String> briefQuestions(Choice choice, Focus focus) { return briefQuestions(choice, focus, german()); }

    static List<String> briefQuestions(Choice choice, Focus focus, boolean german) {
        String home = choice == null || choice.home.isEmpty()
                ? copy(german, GuidedMatchModelCopy.C_PRED_HOME) : choice.home;
        String away = choice == null || choice.away.isEmpty()
                ? copy(german, GuidedMatchModelCopy.C_PRED_AWAY) : choice.away;
        List<String> out = new ArrayList<>();
        out.add(fmt(german, GuidedMatchModelCopy.C_BRIEF_SHAPES, home, away));
        out.add(copy(german, GuidedMatchModelCopy.C_BRIEF_KEY_TERRITORY));
        out.add(copy(german, GuidedMatchModelCopy.C_BRIEF_KEY_CHANCES));
        if (focus == Focus.SET_PIECES) {
            out.add(copy(german, GuidedMatchModelCopy.C_BRIEF_SETPIECE_LENS));
        } else if (focus == Focus.OPPOSITION_REPORT) {
            out.add(copy(german, GuidedMatchModelCopy.C_BRIEF_OPPOSITION_LENS));
        } else if (focus == Focus.PRESSING) {
            out.add(copy(german, GuidedMatchModelCopy.C_BRIEF_PRESSING_LENS));
        } else {
            out.add(copy(german, GuidedMatchModelCopy.C_BRIEF_COMMIT));
        }
        return out;
    }

    static String workedExample(Choice choice, Focus focus) { return workedExample(choice, focus, german()); }

    static String workedExample(Choice choice, Focus focus, boolean german) {
        if (choice != null && choice.canonical && !choice.brief.isEmpty()) {
            return fmt(german, GuidedMatchModelCopy.C_WORKED_CANONICAL, choice.title(), choice.brief)
                    + (choice.teaches.isEmpty() ? ""
                            : fmt(german, GuidedMatchModelCopy.C_WORKED_TEACHES, choice.teaches));
        }
        Phase lead = phasesFor(focus, german).get(0);
        return fmt(german, GuidedMatchModelCopy.C_WORKED_PHASE, lead.title, lead.workedExample);
    }

    /** Coach K challenge context: recorded facts only, data mode stated plainly. */
    static CoachKContext coachContext(Session s) { return coachContext(s, german()); }

    static CoachKContext coachContext(Session s, boolean german) {
        List<String> lines = new ArrayList<>();
        if (s == null) {
            return CoachKContext.forMatchMoment(copy(german, GuidedMatchModelCopy.C_SESSION_TITLE), lines);
        }
        lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_MATCH, s.title(german),
                s.focus.label(german), s.choice.dataLabel(german)));
        lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_STAGE, stageLine(s, german)));
        lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_LIMITS,
                AnalysisConfidence.eventDataCaveat(german),
                AnalysisConfidence.oneMatchCaveat(german)));
        for (Prediction p : s.predictions) {
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_PREDICTION, p.id, p.choice,
                    p.reasoning.isEmpty() ? ""
                            : fmt(german, GuidedMatchModelCopy.C_COACH_BECAUSE, p.reasoning),
                    p.verdict,
                    p.evidenceLine.isEmpty() ? "" : " · " + p.evidenceLine));
        }
        for (Read r : s.reads) {
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_READ, r.phaseId,
                    r.minute >= 0 ? r.minute + "' " : "", r.observation, r.decision,
                    r.adjustment.isEmpty() ? ""
                            : fmt(german, GuidedMatchModelCopy.C_COACH_ADJUSTMENT, r.adjustment),
                    r.verdict));
        }
        if (s.report != null && !s.report.observation.isEmpty()) {
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_REPORT_OBS, s.report.observation));
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_REPORT_INTERP, s.report.interpretation));
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_REPORT_FALS, s.report.falsification));
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_REPORT_PRINCIPLE, s.report.principle));
        }
        if (s.rubricObservation >= 0) {
            lines.add(fmt(german, GuidedMatchModelCopy.C_COACH_RUBRIC, s.rubricObservation,
                    s.rubricInterpretation, s.rubricFalsification, s.rubricPrinciple));
        }
        return CoachKContext.forMatchMoment(
                fmt(german, GuidedMatchModelCopy.C_COACH_TITLE, s.title(german)), lines);
    }

    static List<String> timelineLines(Session s, StatsBombStore.Match data) { return timelineLines(s, data, german()); }

    static List<String> timelineLines(Session s, StatsBombStore.Match data,
                                      boolean german) {
        List<String> out = new ArrayList<>();
        if (s != null) {
            List<Read> reads = new ArrayList<>(s.reads);
            Collections.sort(reads, (a, b) -> Integer.compare(
                    a.minute < 0 ? 999 : a.minute, b.minute < 0 ? 999 : b.minute));
            for (Read r : reads) {
                out.add((r.minute >= 0 ? r.minute + "' · " : "— · ") + r.phaseId
                        + " · " + r.decision + " · " + r.observation);
            }
        }
        if (data != null) {
            for (StatsBombStore.Event e : StatsBombAnalysis.ordered(data.events)) {
                if (e != null && StatsBombStore.isGoal(e)) {
                    out.add(fmt(german, GuidedMatchModelCopy.C_TIMELINE_GOAL, e.minute, e.team,
                            e.player == null || e.player.isEmpty()
                                    ? "" : " · " + e.player));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------- persistence

    private static boolean write(KeyValueStore store, List<Session> sessions) {
        try {
            JSONArray arr = new JSONArray();
            for (Session s : sessions) arr.put(toJson(s));
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("sessions", arr);
            store.put(KEY, root.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Strict read: null when non-blank but corrupt/wrong shape, so save can refuse. */
    static List<Session> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("sessions");
            if (arr == null) return null;
            List<Session> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Session s = fromJson(o);
                if (s != null) out.add(s);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static JSONObject toJson(Session s) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("createdAtMs", s.createdAtMs);
        o.put("updatedAtMs", s.updatedAtMs);
        o.put("completedAtMs", s.completedAtMs);
        o.put("focus", s.focus.name());
        o.put("attemptStage", s.attemptStage.name());
        o.put("scaffold", s.scaffold.name());
        o.put("state", s.state.name());
        o.put("choice", choiceToJson(s.choice));
        o.put("homeShapeGuess", s.homeShapeGuess);
        o.put("awayShapeGuess", s.awayShapeGuess);
        JSONArray predictions = new JSONArray();
        for (Prediction p : s.predictions) {
            JSONObject po = new JSONObject();
            po.put("id", p.id);
            po.put("question", p.question);
            po.put("choice", p.choice);
            po.put("reasoning", p.reasoning);
            po.put("committedAtMs", p.committedAtMs);
            po.put("verdict", p.verdict.name());
            po.put("evidenceLine", p.evidenceLine);
            predictions.put(po);
        }
        o.put("predictions", predictions);
        JSONArray reads = new JSONArray();
        for (Read r : s.reads) {
            JSONObject ro = new JSONObject();
            ro.put("phaseId", r.phaseId);
            ro.put("minute", r.minute);
            ro.put("observation", r.observation);
            ro.put("decision", r.decision);
            ro.put("adjustment", r.adjustment);
            ro.put("confidence", r.confidence);
            ro.put("committedAtMs", r.committedAtMs);
            ro.put("verdict", r.verdict.name());
            ro.put("evidenceLine", r.evidenceLine);
            reads.put(ro);
        }
        o.put("reads", reads);
        JSONObject report = new JSONObject();
        if (s.report != null) {
            report.put("observation", s.report.observation);
            report.put("interpretation", s.report.interpretation);
            report.put("falsification", s.report.falsification);
            report.put("principle", s.report.principle);
            report.put("adjustment", s.report.adjustment);
            report.put("outcomeTitle", s.report.outcomeTitle);
            report.put("outcomeTeam", s.report.outcomeTeam);
            report.put("outcomeMetric", s.report.outcomeMetric);
            if (Double.isFinite(s.report.outcomeThreshold)) {
                report.put("outcomeThreshold", s.report.outcomeThreshold);
            }
            report.put("outcomeAtLeast", s.report.outcomeAtLeast);
            report.put("committedAtMs", s.report.committedAtMs);
        }
        o.put("report", report);
        JSONArray feedback = new JSONArray();
        for (String line : s.feedbackLines) feedback.put(line);
        o.put("feedbackLines", feedback);
        o.put("claimVerdict", s.claimVerdict);
        o.put("rubricObservation", s.rubricObservation);
        o.put("rubricInterpretation", s.rubricInterpretation);
        o.put("rubricFalsification", s.rubricFalsification);
        o.put("rubricPrinciple", s.rubricPrinciple);
        o.put("rubricNotes", s.rubricNotes);
        o.put("evidenceRecorded", s.evidenceRecorded);
        o.put("outcomeStatus", s.outcomeStatus);
        o.put("outcomeCheckId", s.outcomeCheckId);
        o.put("pendingData", s.pendingData);
        o.put("dataRecheckedAtMs", s.dataRecheckedAtMs);
        o.put("assignmentDate", s.assignmentDate);
        return o;
    }

    private static JSONObject choiceToJson(Choice c) throws JSONException {
        JSONObject o = new JSONObject();
        if (c == null) return o;
        o.put("key", c.key);
        o.put("title", c.title);
        o.put("home", c.home);
        o.put("away", c.away);
        o.put("competition", c.competition);
        o.put("date", c.date);
        o.put("sourceLabel", c.sourceLabel);
        o.put("youtubeId", c.youtubeId);
        o.put("channel", c.channel);
        o.put("verificationStatus", c.verificationStatus);
        o.put("statsBombMatchId", c.statsBombMatchId);
        o.put("importedSourceId", c.importedSourceId);
        o.put("importedSourceMatchId", c.importedSourceMatchId);
        o.put("canonical", c.canonical);
        o.put("brief", c.brief);
        o.put("teaches", c.teaches);
        o.put("archetype", c.archetype);
        o.put("hasEventData", c.hasEventData);
        return o;
    }

    private static Session fromJson(JSONObject o) {
        Session s = new Session();
        s.id = str(o, "id");
        if (s.id.isEmpty()) return null;
        s.createdAtMs = o.optLong("createdAtMs", 0);
        s.updatedAtMs = o.optLong("updatedAtMs", 0);
        s.completedAtMs = o.optLong("completedAtMs", 0);
        s.focus = enumValue(Focus.class, str(o, "focus"), Focus.FULL_MATCH);
        s.attemptStage = enumValue(Stage.class, str(o, "attemptStage"), Stage.GUIDED);
        if (s.attemptStage == Stage.FEEDBACK) s.attemptStage = Stage.GUIDED;
        s.scaffold = enumValue(Scaffold.class, str(o, "scaffold"), Scaffold.FULL);
        s.state = enumValue(State.class, str(o, "state"), State.BRIEF);
        JSONObject co = o.optJSONObject("choice");
        if (co != null) {
            Choice c = new Choice();
            c.key = str(co, "key");
            c.title = str(co, "title");
            c.home = str(co, "home");
            c.away = str(co, "away");
            c.competition = str(co, "competition");
            c.date = str(co, "date");
            c.sourceLabel = str(co, "sourceLabel");
            c.youtubeId = str(co, "youtubeId");
            c.channel = str(co, "channel");
            c.verificationStatus = str(co, "verificationStatus");
            c.statsBombMatchId = co.optLong("statsBombMatchId", 0);
            c.importedSourceId = str(co, "importedSourceId");
            c.importedSourceMatchId = str(co, "importedSourceMatchId");
            c.canonical = co.optBoolean("canonical", false);
            c.brief = str(co, "brief");
            c.teaches = str(co, "teaches");
            c.archetype = str(co, "archetype");
            c.hasEventData = co.optBoolean("hasEventData", false);
            s.choice = c;
        }
        s.homeShapeGuess = str(o, "homeShapeGuess");
        s.awayShapeGuess = str(o, "awayShapeGuess");
        JSONArray predictions = o.optJSONArray("predictions");
        if (predictions != null) {
            for (int i = 0; i < predictions.length(); i++) {
                JSONObject po = predictions.optJSONObject(i);
                if (po == null) continue;
                Prediction p = new Prediction();
                p.id = str(po, "id");
                p.question = str(po, "question");
                p.choice = str(po, "choice");
                p.reasoning = str(po, "reasoning");
                p.committedAtMs = po.optLong("committedAtMs", 0);
                p.verdict = enumValue(Verdict.class, str(po, "verdict"), Verdict.PENDING_DATA);
                p.evidenceLine = str(po, "evidenceLine");
                s.predictions.add(p);
            }
        }
        JSONArray reads = o.optJSONArray("reads");
        if (reads != null) {
            for (int i = 0; i < reads.length(); i++) {
                JSONObject ro = reads.optJSONObject(i);
                if (ro == null) continue;
                Read r = new Read();
                r.phaseId = str(ro, "phaseId");
                r.minute = ro.optInt("minute", -1);
                r.observation = str(ro, "observation");
                r.decision = str(ro, "decision");
                r.adjustment = str(ro, "adjustment");
                r.confidence = ro.optInt("confidence", 0);
                r.committedAtMs = ro.optLong("committedAtMs", 0);
                r.verdict = enumValue(Verdict.class, str(ro, "verdict"), Verdict.PENDING_DATA);
                r.evidenceLine = str(ro, "evidenceLine");
                s.reads.add(r);
            }
        }
        JSONObject report = o.optJSONObject("report");
        if (report != null) {
            s.report.observation = str(report, "observation");
            s.report.interpretation = str(report, "interpretation");
            s.report.falsification = str(report, "falsification");
            s.report.principle = str(report, "principle");
            s.report.adjustment = str(report, "adjustment");
            s.report.outcomeTitle = str(report, "outcomeTitle");
            s.report.outcomeTeam = str(report, "outcomeTeam");
            s.report.outcomeMetric = str(report, "outcomeMetric");
            s.report.outcomeThreshold = report.has("outcomeThreshold")
                    ? report.optDouble("outcomeThreshold", Double.NaN) : Double.NaN;
            s.report.outcomeAtLeast = report.optBoolean("outcomeAtLeast", true);
            s.report.committedAtMs = report.optLong("committedAtMs", 0);
        }
        s.claimVerdict = o.optString("claimVerdict", "");
        JSONArray feedback = o.optJSONArray("feedbackLines");
        if (feedback != null) {
            for (int i = 0; i < feedback.length(); i++) {
                String line = feedback.isNull(i) ? "" : feedback.optString(i, "");
                if (!line.isEmpty()) s.feedbackLines.add(line);
            }
        }
        s.rubricObservation = o.optInt("rubricObservation", -1);
        s.rubricInterpretation = o.optInt("rubricInterpretation", -1);
        s.rubricFalsification = o.optInt("rubricFalsification", -1);
        s.rubricPrinciple = o.optInt("rubricPrinciple", -1);
        s.rubricNotes = str(o, "rubricNotes");
        s.evidenceRecorded = o.optBoolean("evidenceRecorded", false);
        s.outcomeStatus = str(o, "outcomeStatus");
        s.outcomeCheckId = str(o, "outcomeCheckId");
        s.pendingData = o.optBoolean("pendingData", !s.choice.hasEventData);
        s.dataRecheckedAtMs = o.optLong("dataRecheckedAtMs", 0);
        s.assignmentDate = str(o, "assignmentDate");
        return s;
    }

    // ------------------------------------------------------------------ helpers

    private static boolean isTeamChoice(String choice) {
        return "home".equals(choice) || "away".equals(choice) || "even".equals(choice);
    }

    private static boolean isReadDecision(String decision) {
        return isTeamChoice(decision) || "change-home".equals(decision)
                || "change-away".equals(decision);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    /** JSON-null-safe string read (Android optString would return literal "null"). */
    private static String str(JSONObject o, String key) {
        return o == null || o.isNull(key) ? "" : o.optString(key, "");
    }

    private static <E extends Enum<E>> E enumValue(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static OutcomeCheck.Metric metricNamed(String name) {
        if (name == null) return null;
        for (OutcomeCheck.Metric m : OutcomeCheck.Metric.values()) {
            if (m.name().equals(name) || m.label.equals(name)) return m;
        }
        return null;
    }

    static boolean sameTeams(String homeA, String awayA, String homeB, String awayB) {
        return (normalise(homeA).equals(normalise(homeB))
                && normalise(awayA).equals(normalise(awayB)))
                || (normalise(homeA).equals(normalise(awayB))
                && normalise(awayA).equals(normalise(homeB)));
    }

    static String normalise(String value) {
        return safe(value).trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").trim();
    }

    static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String pct(double share) {
        return Math.round(share * 100.0) + "%";
    }
}
