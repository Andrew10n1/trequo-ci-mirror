package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stage capstones (P3-4, built 12 Dec 2026, Lane E). Until now a capstone was only a
 * disclosure line of text on four track cards (LearnTrackPanel): no unlock rule, no
 * submission, no stored evidence. This protocol makes it an assessment the app can
 * actually run, built from machinery that already exists:
 *
 * <ul>
 *   <li>One capstone per licence-stage track in the curriculum (t9 Foundation — UEFA C,
 *       t10 UEFA B, t11 UEFA A, t12 UEFA Pro). The task text itself is NOT duplicated
 *       here: the screen shows the track's own {@code capstone} and
 *       {@code masteryCriteria} strings from the curriculum asset verbatim.</li>
 *   <li>Components are the P3-4 shapes (analyse a canonical match; microcycle +
 *       simulator half; opposition plan + briefing + post-match audit; game-model
 *       stress test + development case; organisation case), each naming the existing
 *       in-app surface where the work is done. No new content is invented.</li>
 *   <li>Unlock (P3-4: "transfer passes + axes at level"): a stage capstone opens when
 *       the learner has transferred at least the stage's number of principles in the
 *       transfer protocol AND is proficient (mastery &gt;= 2, the app-wide threshold)
 *       in at least half the stage track's lessons. Both numbers are starting values,
 *       labelled as such in-product, not fitted constants.</li>
 *   <li>Submission is a completeness check, honestly labelled: every component
 *       ticked plus a written artefact of at least {@link #MIN_ARTEFACT_CHARS}
 *       characters. It records judged evidence for the portfolio; it does not grade
 *       quality, and it is not an assessed practice session.</li>
 * </ul>
 *
 * Honest labelling, stated in-product wherever a capstone appears ({@link #LICENCE_LABEL}):
 * Trequo prepares for UEFA licences, it does not grant them. Delivery, relationships
 * and live leadership need a real team and a human assessor; no capstone here
 * substitutes for that.
 *
 * Storage is additive key {@code capstone.v1}: one record per stage, resubmission
 * replaces the stage's record and keeps a submission count.
 */
final class CapstoneProtocol {
    static final String KEY = "capstone.v1";
    /** A written artefact shorter than this is a note, not a capstone artefact. */
    static final int MIN_ARTEFACT_CHARS = 280;
    /** Proficient share of the stage track's lessons needed to unlock. Starting value. */
    static final double MIN_PROFICIENT_SHARE = 0.5;
    static final String LICENCE_LABEL =
            "Preparation, not a licence: Trequo prepares you for the UEFA pathway, it does not "
            + "grant UEFA licences. A capstone here is judged evidence of your analysis and "
            + "planning; assessed practice with a real team, observed by a human assessor, "
            + "still belongs to the association course.";
    static final String COMPLETENESS_LABEL =
            "Submission checks completeness (every component done, a real written artefact), "
            + "not quality. Nobody grades this but you - read it back against the mastery "
            + "criteria before you call it done.";

    /** Licence honesty label for display; the stored record keeps
     *  {@link #LICENCE_LABEL} unchanged. */
    static String licenceLabel(boolean german) {
        return german
                ? "Vorbereitung, keine Lizenz: Trequo bereitet dich auf den UEFA-Weg vor, "
                        + "vergibt aber keine UEFA-Lizenzen. Eine Abschlussarbeit hier ist "
                        + "beurteilte Evidenz deiner Analyse und Planung; bewertete Praxis "
                        + "mit einer echten Mannschaft, beobachtet von einem menschlichen "
                        + "Prüfer, gehört weiterhin zum Verbandslehrgang."
                : LICENCE_LABEL;
    }

    /** Completeness honesty label for display, German when requested. */
    static String completenessLabel(boolean german) {
        return german
                ? "Die Einreichung prüft Vollständigkeit (jeder Baustein erledigt, ein "
                        + "echtes schriftliches Artefakt), nicht Qualität. Niemand "
                        + "bewertet das außer dir — lies es gegen die Mastery-Kriterien, "
                        + "bevor du es fertig nennst."
                : COMPLETENESS_LABEL;
    }

    enum Status { LOCKED, READY, SUBMITTED }

    static final class Definition {
        final String stageId;
        final String trackId;
        final String stageLabel;
        /** Transferred principles needed to unlock. Starting value, rises per stage. */
        final int minTransferredPrinciples;
        final String[] components;

        Definition(String stageId, String trackId, String stageLabel,
                   int minTransferredPrinciples, String[] components) {
            this.stageId = stageId;
            this.trackId = trackId;
            this.stageLabel = stageLabel;
            this.minTransferredPrinciples = minTransferredPrinciples;
            this.components = components;
        }
    }

    private static final Definition[] DEFINITIONS = {
            new Definition("foundation-c", "t9", "Foundation — UEFA C", 1, new String[]{
                    "Analyse one canonical match in Match Study: log ten events and name the pattern",
                    "Write the session plan that follows from that analysis (Session Builder)",
                    "Review the plan against what the match actually showed (Match Review)"}),
            new Definition("uefa-b", "t10", "UEFA B", 2, new String[]{
                    "Build a one-week microcycle in the Session Builder, goalkeeper and set pieces included",
                    "Play one Match Simulator half and keep the debrief",
                    "Audit the microcycle against the simulator debrief: what changes next week"}),
            new Definition("uefa-a", "t11", "UEFA A", 3, new String[]{
                    "Opposition plan from a real match in Match Study (data + video, sources named)",
                    "Briefing artefact: the plan as you would present it to staff and players",
                    "Post-match audit: plan versus what actually happened, misses named"}),
            new Definition("uefa-pro", "t12", "UEFA Pro", 4, new String[]{
                    "Game-model stress test in Game Model: where does your model break, and what is the adaptation",
                    "Development case: one player, a season plan, checkpoints and evidence",
                    "Organisation case: staff, communication and the honesty card - who observes you, who gives feedback"}),
    };

    private final KeyValueStore store;

    CapstoneProtocol(KeyValueStore store) {
        this.store = store;
    }

    static List<Definition> definitions() {
        List<Definition> out = new ArrayList<>();
        Collections.addAll(out, DEFINITIONS);
        return Collections.unmodifiableList(out);
    }

    static Definition definition(String stageId) {
        if (stageId == null) return null;
        for (Definition d : DEFINITIONS) if (d.stageId.equals(stageId)) return d;
        return null;
    }

    static Definition forTrack(String trackId) {
        if (trackId == null) return null;
        for (Definition d : DEFINITIONS) if (d.trackId.equals(trackId)) return d;
        return null;
    }

    /** Proficient lessons needed for a track of {@code totalLessons} (at least one). */
    static int requiredProficient(int totalLessons) {
        if (totalLessons <= 0) return 0;
        return Math.max(1, (int) Math.ceil(totalLessons * MIN_PROFICIENT_SHARE));
    }

    /**
     * Why a capstone is locked, in learner words; empty when it is open. The two gates
     * are reported separately so the learner sees exactly what is missing - never a
     * bare "locked".
     */
    static List<String> lockReasons(Definition def, int transferredPrinciples,
                                    int proficientLessons, int totalLessons) {
        return lockReasons(def, transferredPrinciples, proficientLessons, totalLessons, false);
    }

    /** As above, in German when {@code german} is set; same gates. */
    static List<String> lockReasons(Definition def, int transferredPrinciples,
                                    int proficientLessons, int totalLessons, boolean german) {
        List<String> reasons = new ArrayList<>();
        if (def == null) return reasons;
        if (transferredPrinciples < def.minTransferredPrinciples) {
            reasons.add(german
                    ? "Übertrage " + def.minTransferredPrinciples + " Prinzip"
                            + (def.minTransferredPrinciples == 1 ? "" : "ien")
                            + " in den Transfer-Checks (du hast " + transferredPrinciples
                            + "). Ein Prinzip ist übertragen nach zwei bestandenen "
                            + "Erstversuchen in ungesehenen Situationen."
                    : "Transfer " + def.minTransferredPrinciples + " principle"
                            + (def.minTransferredPrinciples == 1 ? "" : "s")
                            + " in the transfer checks (you have " + transferredPrinciples
                            + "). A principle transfers after two first-attempt passes on "
                            + "unseen situations.");
        }
        int required = requiredProficient(totalLessons);
        if (proficientLessons < required) {
            reasons.add(german
                    ? "Erreiche „Sicher“ in " + required + " der " + totalLessons
                            + " Lektionen dieses Tracks (du hast " + proficientLessons + ")."
                    : "Reach Proficient in " + required + " of this track's " + totalLessons
                            + " lessons (you have " + proficientLessons + ").");
        }
        return reasons;
    }

    Status status(Definition def, int transferredPrinciples, int proficientLessons, int totalLessons) {
        if (def != null && submission(def.stageId) != null) return Status.SUBMITTED;
        return lockReasons(def, transferredPrinciples, proficientLessons, totalLessons).isEmpty()
                ? Status.READY : Status.LOCKED;
    }

    /** The stored submission for a stage, or null. */
    JSONObject submission(String stageId) {
        JSONObject all = readAll();
        JSONObject record = all.optJSONObject(stageId);
        return record == null || record.optLong("at", 0) <= 0 ? null : record;
    }

    /**
     * Records a capstone submission. Refuses (returns null, stores nothing) when the
     * stage is unknown, not every component is ticked, or the artefact is too short -
     * the same completeness floor SkillGate uses for practice artefacts, scaled to a
     * capstone. Unlock gates are the caller's check via {@link #status}; a submission
     * is never silently accepted for a locked stage by the screen.
     */
    JSONObject submit(String stageId, boolean[] componentsDone, String artefact, long now) {
        Definition def = definition(stageId);
        if (def == null || componentsDone == null
                || componentsDone.length != def.components.length) return null;
        for (boolean done : componentsDone) if (!done) return null;
        String text = artefact == null ? "" : artefact.trim();
        if (text.length() < MIN_ARTEFACT_CHARS) return null;
        JSONObject all = readAll();
        JSONObject previous = all.optJSONObject(stageId);
        int count = previous == null ? 1 : previous.optInt("submissions", 0) + 1;
        JSONObject record = new JSONObject();
        try {
            record.put("stageId", stageId);
            record.put("trackId", def.trackId);
            JSONArray components = new JSONArray();
            for (String c : def.components) components.put(c);
            record.put("components", components);
            record.put("artefact", text);
            record.put("at", now);
            record.put("submissions", count);
            record.put("label", LICENCE_LABEL);
            all.put(stageId, record);
        } catch (JSONException e) {
            // Fresh in-memory objects; same wrap as TransferProtocol.PrincipleStatus.
            throw new IllegalStateException(e);
        }
        store.put(KEY, all.toString());
        return record;
    }

    /** Stages with a stored submission, in definition order. For the portfolio shelf. */
    List<String> submittedStages() {
        List<String> out = new ArrayList<>();
        for (Definition d : DEFINITIONS) if (submission(d.stageId) != null) out.add(d.stageId);
        return out;
    }

    private JSONObject readAll() {
        try {
            return new JSONObject(store.get(KEY, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }
}
