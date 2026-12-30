package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Content gate: a seed ships only if every field passes. Gate fields are
 * source=OWN_WORDS and evidenceStatus=UNREVIEWED (until a qualified
 * reviewer changes it through a real review - never invented here).
 */
public final class ContentGate {
    public static final Set<String> HOMES =
            Set.of("Plan training", "Drills shelf", "Analyse match", "My team");
    public static final Set<String> TRACKS =
            Set.of("l1", "l5", "l8", "set-piece", "goalkeeping", "reflective");

    private ContentGate() {}

    public static List<String> validate(List<LessonSeed> seeds) {
        List<String> errors = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (LessonSeed s : seeds) {
            String id = s.id() == null ? "<null>" : s.id();
            if (!ids.add(id)) errors.add(id + ": duplicate id");
            if (!TRACKS.contains(s.track())) errors.add(id + ": unknown track " + s.track());
            if (!HOMES.contains(s.home())) errors.add(id + ": home not a plain label: " + s.home());
            if (s.title() == null || s.title().isBlank()) errors.add(id + ": blank title");
            if (s.cue() == null || s.cue().isBlank()) errors.add(id + ": blank cue");
            else if (s.cue().length() > LessonSeed.MAX_CUE_CHARS)
                errors.add(id + ": cue " + s.cue().length() + " chars > " + LessonSeed.MAX_CUE_CHARS);
            if (s.diagram() == null || s.diagram().size() < 3)
                errors.add(id + ": diagram needs >= 3 points (visual, not text-heavy)");
            else for (LessonSeed.Point pt : s.diagram()) {
                if (pt.x() < 0 || pt.x() > 100 || pt.y() < 0 || pt.y() > 100)
                    errors.add(id + ": point out of pitch bounds " + pt);
                if (pt.label() == null || pt.label().isBlank())
                    errors.add(id + ": unlabelled diagram point");
            }
            if (s.commitQuestion() == null || !s.commitQuestion().startsWith("Commit")
                    || !s.commitQuestion().endsWith("?"))
                errors.add(id + ": commit question must start 'Commit' and end '?'");
            if (!LessonSeed.SOURCE_OWN_WORDS.equals(s.source()))
                errors.add(id + ": source must be OWN_WORDS, was " + s.source());
            if (!LessonSeed.UNREVIEWED.equals(s.evidenceStatus()))
                errors.add(id + ": evidenceStatus must be UNREVIEWED, was " + s.evidenceStatus());
        }
        return errors;
    }

    public static Map<String, Integer> countByTrack(List<LessonSeed> seeds) {
        Map<String, Integer> counts = new TreeMap<>();
        for (LessonSeed s : seeds) counts.merge(s.track(), 1, Integer::sum);
        return counts;
    }

    /** Minimal JSON export (no external deps) for wiring into the app later. */
    public static String toJson(List<LessonSeed> seeds) {
        StringBuilder b = new StringBuilder("[\n");
        for (int i = 0; i < seeds.size(); i++) {
            LessonSeed s = seeds.get(i);
            b.append("  {\"id\":\"").append(esc(s.id())).append("\",\"track\":\"").append(esc(s.track()))
             .append("\",\"home\":\"").append(esc(s.home())).append("\",\"title\":\"").append(esc(s.title()))
             .append("\",\"cue\":\"").append(esc(s.cue())).append("\",\"diagram\":[");
            for (int j = 0; j < s.diagram().size(); j++) {
                LessonSeed.Point pt = s.diagram().get(j);
                if (j > 0) b.append(",");
                b.append("{\"x\":").append(pt.x()).append(",\"y\":").append(pt.y())
                 .append(",\"label\":\"").append(esc(pt.label())).append("\"}");
            }
            b.append("],\"commitQuestion\":\"").append(esc(s.commitQuestion()))
             .append("\",\"source\":\"").append(esc(s.source()))
             .append("\",\"evidenceStatus\":\"").append(esc(s.evidenceStatus())).append("\"}");
            b.append(i < seeds.size() - 1 ? ",\n" : "\n");
        }
        return b.append("]\n").toString();
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
