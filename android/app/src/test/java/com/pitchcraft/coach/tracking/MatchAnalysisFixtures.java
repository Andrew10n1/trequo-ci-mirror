package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Synthetic match and frame builders for the analysis tests. Geometry is exact, not sampled. */
final class MatchAnalysisFixtures {

    private MatchAnalysisFixtures() {
    }

    static TrackedPlayer player(String id, TeamSide team, String position) {
        return new TrackedPlayer(id, team, team == TeamSide.HOME ? "H" : "A", null, id, position, true);
    }

    static TrackedMatch match(TrackedPlayer... players) {
        return new TrackedMatch(
                TrackingSource.IDSSE, "test", "Home", "Away", "H", "A", null, null, null,
                Pitch.STANDARD, Arrays.asList(players), 10.0, AttackDirection.PLUS_X,
                new SnapshotInfo(TrackingSource.IDSSE, "test", "2026-12-16", "2026-12-16",
                        "test only", "test only", "none"));
    }

    static TrackedObject seen(double x, double y) {
        return new TrackedObject(new PitchPoint(x, y), true, null);
    }

    static TrackedObject unseen(double x, double y) {
        return new TrackedObject(new PitchPoint(x, y), false, null);
    }

    /** A frame from id/object pairs, with the ball at {@code ball}. */
    static TrackingFrame frame(long index, double time, TrackedObject ball, String possessionId,
                               Object... idAndObject) {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        for (int i = 0; i < idAndObject.length; i += 2) {
            players.put((String) idAndObject[i], (TrackedObject) idAndObject[i + 1]);
        }
        return new TrackingFrame(index, time, 1, players, ball, null, possessionId);
    }

    static List<TrackingFrame> list(TrackingFrame... frames) {
        return new ArrayList<>(Arrays.asList(frames));
    }
}
