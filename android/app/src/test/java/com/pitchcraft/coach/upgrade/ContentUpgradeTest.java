package com.pitchcraft.coach.upgrade;

import java.util.List;
import java.util.Map;

/** Plain main() assertion runner - no test framework needed. */
public final class ContentUpgradeTest {
    private static int checks = 0;
    private static void ok(boolean cond, String name) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + name);
    }
    public static void main(String[] args) {
        List<LessonSeed> seeds = LessonSeeds.ALL;
        List<String> errors = ContentGate.validate(seeds);
        ok(errors.isEmpty(), "gate passes all seeds: " + errors);
        ok(seeds.size() >= 24, "at least 24 seeds, got " + seeds.size());
        Map<String, Integer> byTrack = ContentGate.countByTrack(seeds);
        for (String track : List.of("l1", "l5", "l8", "set-piece", "goalkeeping", "reflective"))
            ok(byTrack.getOrDefault(track, 0) >= 4, "track " + track + " has >=4 seeds: " + byTrack);
        ok(seeds.stream().allMatch(s -> s.cue().length() <= 90), "every cue <= 90 chars");
        ok(seeds.stream().allMatch(s -> s.diagram().size() >= 3), "every seed has a diagram");
        ok(seeds.stream().allMatch(s -> "OWN_WORDS".equals(s.source())), "all own-words");
        ok(seeds.stream().allMatch(s -> "UNREVIEWED".equals(s.evidenceStatus())),
                "all UNREVIEWED - no invented sign-off");
        ok(seeds.stream().map(LessonSeed::id).distinct().count() == seeds.size(), "ids unique");

        // Gate must actually reject bad content (negative checks)
        var badCue = new LessonSeed("bad-cue", "l1", "Drills shelf", "T", "x".repeat(91),
                List.of(LessonSeed.p(1,1,"a"), LessonSeed.p(2,2,"b"), LessonSeed.p(3,3,"c")),
                "Commit: ok?", "OWN_WORDS", "UNREVIEWED");
        ok(!ContentGate.validate(List.of(badCue)).isEmpty(), "gate rejects cue > 90 chars");
        var badSource = new LessonSeed("bad-src", "l1", "Drills shelf", "T", "short cue",
                List.of(LessonSeed.p(1,1,"a"), LessonSeed.p(2,2,"b"), LessonSeed.p(3,3,"c")),
                "Commit: ok?", "COPIED", "REVIEWED");
        ok(ContentGate.validate(List.of(badSource)).size() == 2,
                "gate rejects non-own-words source and invented review status");
        var badPoint = new LessonSeed("bad-pt", "l5", "My team", "T", "short cue",
                List.of(LessonSeed.p(101,1,"a"), LessonSeed.p(2,2,"b"), LessonSeed.p(3,3,"c")),
                "Commit: ok?", "OWN_WORDS", "UNREVIEWED");
        ok(!ContentGate.validate(List.of(badPoint)).isEmpty(), "gate rejects off-pitch diagram point");

        String json = ContentGate.toJson(seeds);
        ok(json.startsWith("[") && json.contains("\"evidenceStatus\":\"UNREVIEWED\"")
                && json.contains("\"source\":\"OWN_WORDS\""), "JSON export carries gate fields");
        System.out.println("ContentUpgradeTest: " + checks + "/" + checks + " checks passed; seeds="
                + seeds.size() + " byTrack=" + byTrack);
    }
}
