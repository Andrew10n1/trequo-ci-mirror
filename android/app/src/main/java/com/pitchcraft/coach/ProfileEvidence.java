package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Evidence summary for the Profile hub (Trequo profile lane, Instinct, 2026-11-26).
 * Pure logic over {@link KeyValueStore} and the curriculum tracks. It only counts evidence the app
 * already stores (quiz result, assessed practice passes, saved answer, mastery level). It invents no
 * competency scores and treats opening a lesson as no evidence at all.
 * Implemented, not compiled or run.
 */
final class ProfileEvidence {
    /** Quiz share below this is listed as "worth revisiting". Same 60% line LearnHub uses for Developing. */
    static final double REVISIT_BELOW = 0.6;

    static final class Track {
        String id = "";
        String name = "";
        String stage = "";
        int lessons;
        int quizzed;
        int applied;
        int proficient;
        int mastered;
        final List<String> revisit = new ArrayList<>();
        final List<String> strengths = new ArrayList<>();
    }

    static final class Summary {
        final List<Track> tracks = new ArrayList<>();
        int lessons;
        int quizzed;
        int applied;
        int proficient;
        int mastered;
        int cycles;
        int assessedCycles;
    }

    /**
     * One item of proof for the Profile "evidence of learning" section: a stored record the
     * coach can point at, newest first. Kinds: "practice" (assessed practice attempt),
     * "cycle" (completed coaching cycle), "plan" (saved session plan), "review" (match
     * review), "clip" (video clip linked to a match),
     * "study-mission" (coded moment from the YouTube study player). Counts only; nothing is estimated, and
     * an undated count sorts last (at == 0). Decision Trainer attempts are not counted here:
     * their store keys live behind DecisionEngine, which the feedback-loop lane owns.
     */
    static final class Proof {
        String kind = "";
        String label = "";
        String detail = "";
        /** Milliseconds; 0 when the record carries no date (a bare count). */
        long at;

        Proof(String kind, String label, String detail, long at) {
            this.kind = kind;
            this.label = label;
            this.detail = detail;
            this.at = at;
        }
    }

    /** Newest first, undated counts last, at most 6 items: the Profile proof section shows 4. */
    static List<Proof> recentProof(KeyValueStore store, List<String> lessonIds,
                                   int sessionPlans, int matchClips, int matchReviews) {
        List<Proof> proof = new ArrayList<>();
        List<String> ids = lessonIds == null ? new ArrayList<String>() : lessonIds;
        for (AssessmentHistory.Entry entry : AssessmentHistory.collect(ids, store, Integer.MAX_VALUE)) {
            proof.add(new Proof("practice", "Assessed practice",
                    entry.passed ? "Passed at the time of assessment" : "Attempt recorded", entry.at));
        }
        for (org.json.JSONObject cycle : cycles(store)) {
            if (cycle == null) continue;
            long at = Math.max(cycle.optLong("completedAt", 0L), cycle.optLong("updatedAt", 0L));
            String problem = cycle.optString("problem", "").trim();
            proof.add(new Proof("cycle", "Coaching cycle",
                    problem.isEmpty() ? "Completed cycle" : problem, at));
        }
        // Study Mission evidence (upgrade lane 3, 12 Dec 2026): coded pro-match moments
        // filed from the YouTube study player, read back as competency proof.
        String missionLine = StudyMission.latestProofLine(store);
        if (!missionLine.isEmpty()) {
            proof.add(new Proof("study-mission", "Study mission", missionLine,
                    StudyMission.latestEvidenceAt(store)));
        }
        if (sessionPlans > 0) proof.add(new Proof("plan", sessionPlans + (sessionPlans == 1 ? " saved session plan" : " saved session plans"), "", 0));
        if (matchReviews > 0) proof.add(new Proof("review", matchReviews + (matchReviews == 1 ? " match review" : " match reviews"), "", 0));
        if (matchClips > 0) proof.add(new Proof("clip", matchClips + (matchClips == 1 ? " video clip" : " video clips") + " linked to a match", "", 0));
        proof.sort((x, y) -> {
            if ((x.at == 0) != (y.at == 0)) return x.at == 0 ? 1 : -1;
            return Long.compare(y.at, x.at);
        });
        return proof.size() > 6 ? new ArrayList<>(proof.subList(0, 6)) : proof;
    }

    private static List<org.json.JSONObject> cycles(KeyValueStore store) {
        List<org.json.JSONObject> out = new ArrayList<>();
        JSONArray cycles = parseArray(store.get("workflow.cycles", "[]"));
        for (int i = 0; i < cycles.length(); i++) {
            org.json.JSONObject cycle = cycles.optJSONObject(i);
            if (cycle != null) out.add(cycle);
        }
        return out;
    }

    /**
     * The one next step Profile's primary action points at. Honest and stored-evidence only:
     * a first quiz, a lesson worth revisiting, a first assessed practice task, otherwise keep
     * learning. Never a score, a level or a promise of progress.
     */
    static String nextStep(Summary s) {
        return nextStep(s, false);
    }

    /** EN+DE same slice: Profile next step follows Settings language. */
    static String nextStep(Summary s, boolean german) {
        if (s.quizzed == 0) return german
                ? "Starte dein erstes Lektionsquiz"
                : "Start your first lesson quiz";
        for (Track track : s.tracks) {
            if (!track.revisit.isEmpty()) return (german ? "Wiederhole " : "Revisit ") + track.revisit.get(0);
        }
        if (s.applied == 0) return german
                ? "Versuche eine bewertete Praxisaufgabe"
                : "Try an assessed practice task";
        return german ? "Weiter lernen" : "Continue learning";
    }

    private ProfileEvidence() {
    }

    static Summary compute(JSONArray tracks, KeyValueStore store) {
        Summary summary = new Summary();
        if (tracks == null) return summary;
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject json = tracks.optJSONObject(i);
            if (json == null) continue;
            Track track = new Track();
            track.id = json.optString("id");
            track.name = json.optString("name");
            track.stage = json.optString("stage");
            JSONArray items = json.optJSONArray("lessons");
            if (items != null) {
                for (int j = 0; j < items.length(); j++) {
                    JSONObject item = items.optJSONObject(j);
                    if (item == null) continue;
                    String id = item.optString("id");
                    track.lessons++;
                    /* Typed reads: mastery and practice are stored as ints (putInt). Reading them
                       as strings threw ClassCastException and deleted the key on every compute —
                       every Profile render wiped the learner's progress. See KeyValueStore.getInt. */
                    int mastery = store.getInt("mastery." + id, 0);
                    int practice = store.getInt("practice." + id, 0);
                    double ratio = quizRatio(store.get("quiz." + id, ""));
                    boolean quizzed = ratio >= 0;
                    if (quizzed) track.quizzed++;
                    if (practice > 0) track.applied++;
                    if (mastery >= 2) {
                        track.proficient++;
                        if (track.strengths.size() < 3) track.strengths.add(item.optString("name"));
                    }
                    if (mastery >= 3) track.mastered++;
                    if (quizzed && ratio < REVISIT_BELOW && track.revisit.size() < 5) track.revisit.add(item.optString("name"));
                }
            }
            summary.lessons += track.lessons;
            summary.quizzed += track.quizzed;
            summary.applied += track.applied;
            summary.proficient += track.proficient;
            summary.mastered += track.mastered;
            summary.tracks.add(track);
        }
        JSONArray cycles = parseArray(store.get("workflow.cycles", "[]"));
        for (int i = 0; i < cycles.length(); i++) {
            JSONObject cycle = cycles.optJSONObject(i);
            if (cycle == null) continue;
            summary.cycles++;
            if (cycle.optJSONObject("assessment") != null) summary.assessedCycles++;
        }
        return summary;
    }

    /** Returns the quiz share in 0..1, or -1 when the lesson has no completed quiz. */
    static double quizRatio(String stored) {
        if (stored == null) return -1;
        String[] parts = stored.split("/");
        if (parts.length != 2) return -1;
        int right = parseInt(parts[0]);
        int total = parseInt(parts[1]);
        if (total <= 0) return -1;
        return Math.min(1.0, (double) right / total);
    }

    /** One honest line per track. Says plainly when there is no evidence yet. */
    static String trackLine(Track track) {
        if (track.quizzed == 0 && track.applied == 0) return "No evidence yet · " + track.lessons + " lessons";
        return track.quizzed + " of " + track.lessons + " quizzed · " + track.applied + " with assessed practice · "
                + track.proficient + " proficient or higher";
    }

    static String overallLine(Summary s) {
        if (s.quizzed == 0 && s.applied == 0 && s.cycles == 0) {
            return "No evidence recorded yet. Finishing a lesson quiz or an assessed practice task adds it. Opening lessons does not.";
        }
        return s.quizzed + " of " + s.lessons + " lessons quizzed · " + s.applied + " with assessed practice · "
                + s.proficient + " proficient or higher · " + s.mastered + " at Master";
    }

    static String cyclesLine(Summary s) {
        if (s.cycles == 0) return "No coaching cycles completed yet.";
        return s.cycles + " coaching cycle" + (s.cycles == 1 ? "" : "s") + " completed · " + s.assessedCycles
                + " with an AI assessment estimate";
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static JSONArray parseArray(String value) {
        try {
            return new JSONArray(value == null || value.isEmpty() ? "[]" : value);
        } catch (org.json.JSONException e) {
            return new JSONArray();
        }
    }
}
