package com.pitchcraft.coach;

/**
 * "Read the photo" missions (photo-immersion lane, 12 Dec 2026): the
 * photography stops being decoration and becomes the task. One real,
 * licence-verified photograph; the learner reads space, shape and intent
 * from the frame and commits before any reveal — guided first, then solo,
 * then feedback, per the app-wide learning model. No naked tools.
 *
 * <p>Honesty by construction: every mission states what the frame can
 * show and what it cannot prove (one still cannot prove a system, a
 * scoreline or an intention). Missions use verified photos only
 * ({@link PhotoLicence}); an unverified file can never enter the pipeline.
 *
 * <p>Pure Java state machine, unit-tested on a plain JVM. The host screen
 * renders the photo full-bleed, options as lettered plates, feedback as
 * verdict + evidence line.
 */
final class ReadPhotoMission {

    enum Phase { GUIDED, SOLO, FEEDBACK }

    static final class Mission {
        final String id;
        /** Verified drawable name; must pass PhotoLicence.shippable. */
        final String photo;
        final String headline;
        final String question;
        final String[] options;
        final int correct;
        /** Worked-example read shown in GUIDED, withheld in SOLO. */
        final String guidedRead;
        /** What the frame cannot prove — always shown at feedback. */
        final String cannotProve;

        Mission(String id, String photo, String headline, String question,
                String[] options, int correct, String guidedRead, String cannotProve) {
            this.id = id;
            this.photo = photo;
            this.headline = headline;
            this.question = question;
            this.options = options;
            this.correct = correct;
            this.guidedRead = guidedRead;
            this.cannotProve = cannotProve;
        }
    }

    static final Mission[] MISSIONS = {
            new Mission("read-tunnel", "photo_tunnel", "Read the tunnel.",
                    "What does this frame tell a coach before a ball is kicked?",
                    new String[]{"The away team's shape", "The occasion and the noise to prepare for",
                            "Who will win the midfield"},
                    1,
                    "Guided read: light, crowd, narrow exit — the frame is about arousal "
                            + "and routine. Prepare the first five minutes, not the system.",
                    "One tunnel frame cannot prove either team's shape or intent."),
            new Mission("read-night-pitch", "photo_pitch_night", "Read the pitch.",
                    "From this aerial frame, what is the first coaching question?",
                    new String[]{"Which boot sponsor is visible",
                            "Where is the space, and who owns it?",
                            "What is the exact scoreline?"},
                    1,
                    "Guided read: start with space, not players. Mark the free zones, "
                            + "then ask which team can reach them first.",
                    "A still cannot prove the scoreline, the minute or the system."),
            new Mission("read-board", "photo_track_t5", "Read the board.",
                    "A coach at the tactics board: what makes this moment work?",
                    new String[]{"More arrows", "One clear picture the players can repeat back",
                            "A louder voice"},
                    1,
                    "Guided read: the board works when a player can redraw it from memory. "
                            + "Clarity beats completeness.",
                    "The photo cannot prove the players understood — check by teach-back."),
            new Mission("read-ball-line", "hero_lesson", "Read the line.",
                    "Ball on the line, stadium behind: what is being decided here?",
                    new String[]{"Nothing — decoration", "Fine margins: restarts and set-piece detail",
                            "The transfer budget"},
                    1,
                    "Guided read: lines are where detail lives — restarts, offside, "
                            + "set pieces. Coach the margins you can control.",
                    "One frame cannot prove how often those margins decided matches."),
    };

    private final Mission mission;
    private Phase phase;
    private int committed = -1;

    ReadPhotoMission(Mission mission, boolean guided) {
        if (mission == null || !PhotoLicence.shippable(mission.photo)) {
            throw new IllegalArgumentException("mission photo must be licence-verified");
        }
        this.mission = mission;
        this.phase = guided ? Phase.GUIDED : Phase.SOLO;
    }

    Mission mission() { return mission; }
    Phase phase() { return phase; }
    boolean committed() { return committed >= 0; }

    /** Guided read is visible only in GUIDED; SOLO withholds it until feedback. */
    String visibleGuidedRead() {
        return phase == Phase.SOLO ? "" : mission.guidedRead;
    }

    /** Commit an answer. Reveal is impossible before this call. */
    boolean commit(int option) {
        if (phase == Phase.FEEDBACK || option < 0 || option >= mission.options.length) {
            return false;
        }
        committed = option;
        phase = Phase.FEEDBACK;
        return true;
    }

    /** -1 until committed; then 1 correct / 0 wrong. */
    int score() {
        if (committed < 0) return -1;
        return committed == mission.correct ? 1 : 0;
    }

    String feedbackLine() {
        if (phase != Phase.FEEDBACK) return "";
        return (score() == 1 ? "Right read. " : "Not this frame. ")
                + mission.guidedRead + " " + mission.cannotProve;
    }
}
