package com.pitchcraft.coach.upgrade;

import java.util.List;

/**
 * One own-words lesson seed: short cue (<=90 chars, premium not text-heavy),
 * a visual diagram in pitch coordinates (x 0..100 left-to-right attacking,
 * y 0..100 top-to-bottom), and a commit question answered BEFORE reveal
 * (guided -> commit -> feedback). Content gate fields are mandatory:
 * source must be OWN_WORDS and evidenceStatus UNREVIEWED until a qualified
 * reviewer signs off - no invented sign-off, no copied text.
 */
public record LessonSeed(String id, String track, String home, String title, String cue,
                         List<Point> diagram, String commitQuestion,
                         String source, String evidenceStatus) {
    public record Point(int x, int y, String label) {}

    public static final String SOURCE_OWN_WORDS = "OWN_WORDS";
    public static final String UNREVIEWED = "UNREVIEWED";
    public static final int MAX_CUE_CHARS = 90;

    public static Point p(int x, int y, String label) { return new Point(x, y, label); }

    public static LessonSeed seed(String id, String track, String home, String title,
                                  String cue, List<Point> diagram, String commitQuestion) {
        return new LessonSeed(id, track, home, title, cue, diagram, commitQuestion,
                SOURCE_OWN_WORDS, UNREVIEWED);
    }
}
