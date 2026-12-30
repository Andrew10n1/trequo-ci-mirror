package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;

import com.pitchcraft.coach.upgrade.PitchCanvas.Point;
import com.pitchcraft.coach.upgrade.PitchCanvas.Zone;

/** Test runner: plain main() assertions, no JUnit/Android deps. */
public final class AdvancedTechniquesTest {
    private static int checks;
    private static void ok(boolean c, String name) {
        checks++; if (!c) throw new AssertionError("FAIL: " + name);
    }
    private static void near(double a, double b, String name) { ok(Math.abs(a - b) < 1e-9, name + " " + a + " vs " + b); }
    private static void throws_(Runnable r, String name) {
        checks++; try { r.run(); } catch (RuntimeException e) { return; }
        throw new AssertionError("FAIL (no throw): " + name);
    }
    private static Point p(double x, double y) { return new Point(x, y); }

    public static void main(String[] args) {
        // PitchCanvas
        ok(p(95, 34).inBox() && !p(80, 34).inBox(), "box geometry");
        ok(p(102, 34).inSixYardBox(), "six-yard geometry");
        ok(p(75, 34).inFinalThird() && !p(60, 34).inFinalThird(), "final third");
        near(p(0, 0).distanceTo(p(3, 4)), 5.0, "distance");
        throws_(() -> p(106, 34), "off pitch rejected");
        throws_(() -> new PitchCanvas.Scene("bad", List.of(
                new PitchCanvas.Arrow("a", PitchCanvas.MoveKind.RUN, p(50, 34), p(60, 34), 2, "x"),
                new PitchCanvas.Arrow("b", PitchCanvas.MoveKind.RUN, p(50, 34), p(60, 34), 1, "y")),
                List.of()), "arrows out of time order rejected");

        // Set-piece library
        var lib = SetPieceRoutines.library();
        ok(lib.size() == 3, "3 routines");
        ok(lib.stream().allMatch(r -> r.basis() == SetPieceRoutines.Basis.ASSUMED_TEACHING_PRIOR),
                "assumed prior labelled on every routine");
        ok(lib.stream().allMatch(r -> !r.scene().arrows().isEmpty()
                && !r.counterItInvites().isBlank() && !r.coachingCue().isBlank()),
                "every routine drawable + counter + cue");
        var flick = SetPieceRoutines.byId(SetPieceRoutines.RoutineId.NEAR_POST_FLICK);
        ok(flick.targetZone().contains(p(99, 27)), "flick target at near post");
        ok(flick.scene().arrows().stream().anyMatch(a -> a.role().equals("edge guard")),
                "flick routine guards the edge");
        var edge = SetPieceRoutines.byId(SetPieceRoutines.RoutineId.EDGE_SECOND_BALL);
        ok(edge.targetZone().centre().x() < 88.5, "second-ball zone is outside the box");
        var hybrid = SetPieceRoutines.byId(SetPieceRoutines.RoutineId.HYBRID_MARKING_DEFENCE);
        ok(hybrid.scene().arrows().stream().filter(a -> a.role().contains("zonal")).count() == 3,
                "hybrid has 3 zonal");
        ok(hybrid.scene().arrows().stream().filter(a -> a.role().startsWith("marker")).count() == 2,
                "hybrid has 2 man-markers");
        ok(SetPieceRoutines.recommend(SetPieceRoutines.OpponentTendency.THIN_NEAR_POST) == flick
                || SetPieceRoutines.recommend(SetPieceRoutines.OpponentTendency.THIN_NEAR_POST)
                        .id() == SetPieceRoutines.RoutineId.NEAR_POST_FLICK, "recommend flick vs thin near post");
        ok(SetPieceRoutines.recommend(SetPieceRoutines.OpponentTendency.UNKNOWN) == null,
                "unknown tendency refused, no invented read");

        // Rest-defence shapes
        var twoThree = RestDefenceShapes.assessCanonical(RestDefenceShapes.Shape.TWO_THREE, 2);
        ok(twoThree.restCount() == 5 && twoThree.spareMan() == 3, "2-3 vs 2 up: spare men");
        ok(!twoThree.exposed() && twoThree.score() > 0.8, "2-3 covered vs 2");
        var allIn = RestDefenceShapes.assessCanonical(RestDefenceShapes.Shape.ALL_IN, 2);
        ok(allIn.exposed(), "all-in exposed vs 2 counters");
        ok(allIn.score() < twoThree.score(), "all-in scores below 2-3");
        ok(twoThree.plainLine().contains("assumed weights"), "weights labelled assumed");
        ok(RestDefenceShapes.assessCanonical(RestDefenceShapes.Shape.TWO_TWO, 4).exposed(),
                "2-2 vs 4 up exposed (no spare man)");
        ok(RestDefenceShapes.recommend(1, false) != RestDefenceShapes.Shape.ALL_IN,
                "never recommends all-in vs a counter threat");
        ok(RestDefenceShapes.recommend(2, true) != RestDefenceShapes.Shape.THREE_TWO,
                "chasing game drops the heaviest rest shape");
        throws_(() -> RestDefenceShapes.assess(RestDefenceShapes.Shape.TWO_TWO, List.of(), List.of()),
                "empty rest-defence rejected");

        // Overload creation
        ok(OverloadCreation.principles().size() == 5, "5 principle cards");
        ok(OverloadCreation.principles().stream().allMatch(c -> !c.freeManWhere().isBlank()
                && !c.ifTheyShift().isBlank()), "every principle names free man + shift answer");
        Zone wide = new Zone("left wide", p(78, 10), 14);
        var real = OverloadCreation.readZone(
                List.of(p(80, 6), p(74, 12), p(70, 8), p(66, 30)), // 3 in zone + exit man
                List.of(p(82, 8), p(76, 14)), wide, 25);
        ok(real.realOverload() && real.advantage() == 1, "3v2 with exit is a real overload");
        var congested = OverloadCreation.readZone(
                List.of(p(80, 6), p(74, 12), p(70, 8)),
                List.of(p(82, 8), p(76, 14)), wide, 5);
        ok(congested.congestion() && !congested.realOverload(), "no exit = congestion, not overload");
        var outnumbered = OverloadCreation.readZone(
                List.of(p(80, 6)), List.of(p(82, 8), p(76, 14)), wide, 25);
        ok(outnumbered.advantage() == -1 && !outnumbered.realOverload(), "outnumbered read honestly");

        // Commit -> feedback scoring
        var challenge = new TechniqueCommitScoring.Challenge(
                TechniqueCommitScoring.Domain.SET_PIECE,
                "Corner vs thin near post. Your routine?",
                List.of("Near-post flick", "Edge second ball", "Short corner recycle"),
                0, 1, "defender stepping out frees the penalty spot",
                "Flick wins first contact; runners attack the drop.");
        var attempt = new TechniqueCommitScoring.Attempt(challenge);
        throws_(attempt::score, "feedback before commit blocked");
        attempt.commit(0, true, 4);
        throws_(() -> attempt.commit(1, false, 4), "second commit blocked (immutable)");
        var fb = attempt.score();
        near(fb.score(), 1.0, "perfect attempt scores 1");
        ok(fb.feedbackLine().contains("assumed rubric"), "rubric labelled assumed");
        throws_(attempt::score, "double scoring blocked");
        var blind = new TechniqueCommitScoring.Attempt(challenge);
        blind.commit(0, false, 4);
        var blindFb = blind.score();
        near(blindFb.score(), 0.75, "right call, counter missed: risk part lost");
        ok(blindFb.verdict().contains("blind to the counter"), "counter gap named in feedback");
        var slow = new TechniqueCommitScoring.Attempt(challenge);
        slow.commit(1, true, 30);
        near(slow.score().timingPart(), 0.0, "30s decision: no timing marks");
        throws_(() -> new TechniqueCommitScoring.Rubric(0.5, 0.5, 0.5), "rubric must sum to 1");
        List<TechniqueCommitScoring.Attempt.Feedback> hist = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            var a = new TechniqueCommitScoring.Attempt(challenge);
            a.commit(0, true, 5); hist.add(a.score());
        }
        ok(!TechniqueCommitScoring.summarise(hist).refused(), "summary readable at n=8");
        ok(TechniqueCommitScoring.summarise(hist.subList(0, 3)).refused(),
                "summary small n refused");

        System.out.println("AdvancedTechniquesTest: " + checks + " checks passed");
    }
}
