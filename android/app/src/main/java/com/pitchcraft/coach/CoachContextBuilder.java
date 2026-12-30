package com.pitchcraft.coach;

/**
 * Builds the context string sent to Coach K (Trequo profile lane, Instinct, 2026-11-26).
 * Pure logic. Rules: label every fact, say "not recorded" for anything missing so the model has nothing
 * to fill in, send private notes only when the user opted in, never send welfare or player data, and stay
 * under the tutor endpoint's 2000 character system-message cap with the most important facts first.
 * Implemented, not compiled or run.
 */
final class CoachContextBuilder {
    /** The tutor endpoint cuts a system message at 2000 characters. Leave room for the guard text in CoachApi. */
    static final int MAX_CHARS = 1500;
    static final String NOT_RECORDED = "not recorded";

    static final class Inputs {
        int lessonCount;
        int mastered;
        String currentLessonTitle = "";
        String currentTrackName = "";
        /** Curriculum titles of up to 3 lessons whose finished quiz was under 60%. Titles only, no user text. */
        java.util.List<String> revisitLessons = new java.util.ArrayList<>();
        int quizzedLessons;
        String gameModelBuild = "";
        String gameModelAttack = "";
        String gameModelDefence = "";
        String gameModelTransitions = "";
        String sessionObjective = "";
        /**
         * Opt-in. When true, the track name, titles of up to 3 weak-quiz lessons, the lesson answer (300 characters), the four Game Model lines and the session objective (200 characters each) are added.
         * Match logs, notebook text, coaching-cycle text and Players and Welfare data are never sent, even when true.
         */
        boolean shareNotes;
        String lessonAnswer = "";
        int matchEventCount;
        int notebookCount;
    }

    private CoachContextBuilder() {
    }

    static String build(Inputs in) {
        StringBuilder out = new StringBuilder();
        out.append("Recorded facts from the app. Anything marked ").append(NOT_RECORDED)
                .append(" is unknown. Do not estimate it.\n");
        out.append("Curriculum: ").append(in.lessonCount).append(" lessons, ").append(in.mastered)
                .append(" at Master level (quiz plus applied evidence).\n");
        out.append("Current lesson: ").append(orMissing(in.currentLessonTitle)).append(".\n");
        out.append("Lessons with a finished quiz: ").append(in.quizzedLessons).append(".\n");
        out.append("Logged match events: ").append(in.matchEventCount).append(" (content never shared). Notebook entries: ")
                .append(in.notebookCount).append(" (content never shared). ");
        if (!in.shareNotes) {
            out.append("The user has not shared their lesson answer, Game Model, session objective, track or weak-quiz lesson titles, so they are not included.\n");
        } else {
            out.append("The user chose to share the items below.\n");
            out.append("Current track: ").append(orMissing(in.currentTrackName)).append(". Quiz under 60% in: ");
            if (in.quizzedLessons == 0) out.append("no quizzes finished yet");
            else if (in.revisitLessons.isEmpty()) out.append("none");
            else out.append(String.join("; ", in.revisitLessons));
            out.append(". Quiz results show completion, not competency.\n");
            out.append("Lesson answer: ").append(orMissing(clip(in.lessonAnswer, 300))).append("\n");
            out.append("Game Model build-up: ").append(orMissing(clip(in.gameModelBuild, 200))).append("\n");
            out.append("Game Model attacking: ").append(orMissing(clip(in.gameModelAttack, 200))).append("\n");
            out.append("Game Model defending: ").append(orMissing(clip(in.gameModelDefence, 200))).append("\n");
            out.append("Game Model transitions: ").append(orMissing(clip(in.gameModelTransitions, 200))).append("\n");
            out.append("Session objective: ").append(orMissing(clip(in.sessionObjective, 200))).append("\n");
        }
        String text = out.toString();
        // Never hand Coach K a sentence cut in half without saying so: the mark lets the model
        // treat the tail as incomplete instead of reading a clipped word as the coach's own.
        return text.length() <= MAX_CHARS ? text : clip(text, MAX_CHARS - 1) + "…";
    }

    static String orMissing(String value) {
        return value == null || value.trim().isEmpty() ? NOT_RECORDED : value.trim();
    }

    static String clip(String value, int limit) {
        if (value == null) return "";
        return value.length() <= limit ? value : value.substring(0, limit);
    }
}
