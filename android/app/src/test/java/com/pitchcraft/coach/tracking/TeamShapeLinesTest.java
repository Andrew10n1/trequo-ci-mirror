package com.pitchcraft.coach.tracking;

import static com.pitchcraft.coach.tracking.MatchAnalysisFixtures.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class TeamShapeLinesTest {

    /** Back four at x=-30, midfield three at x=0, front two at x=25, plus a keeper at x=-50. */
    private static TrackingFrame shapeFrame() {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("K", seen(-50, 0));
        double[] backY = {-20, -7, 7, 20};
        for (int i = 0; i < backY.length; i++) players.put("B" + i, seen(-30, backY[i]));
        double[] midY = {-15, 0, 15};
        for (int i = 0; i < midY.length; i++) players.put("M" + i, seen(0, midY[i]));
        players.put("F0", seen(25, -10));
        players.put("F1", seen(25, 10));
        return new TrackingFrame(1, 0.04, 1, players, null, null, null);
    }

    private static TrackedMatch homeMatch() {
        List<TrackedPlayer> players = new ArrayList<>();
        players.add(player("K", TeamSide.HOME, "TW"));
        for (int i = 0; i < 4; i++) players.add(player("B" + i, TeamSide.HOME, "CB"));
        for (int i = 0; i < 3; i++) players.add(player("M" + i, TeamSide.HOME, "CM"));
        players.add(player("F0", TeamSide.HOME, "ST"));
        players.add(player("F1", TeamSide.HOME, "ST"));
        return match(players.toArray(new TrackedPlayer[0]));
    }

    @Test
    public void widthDepthAndLinesOfAKnownShape() {
        TeamShapeLines shape = TeamShapeLines.of(shapeFrame(), TeamSide.HOME, homeMatch());
        assertTrue(shape.sufficient);
        assertEquals(9, shape.outfieldDetected);
        assertEquals(40.0, shape.widthM, 1e-9);   // y from -20 to 20
        assertEquals(55.0, shape.depthM, 1e-9);   // x from -30 to 25; keeper excluded
        assertEquals(Arrays.asList(4, 3, 2), shape.lineSizes);
        assertEquals(Arrays.asList(-30.0, 0.0, 25.0), shape.lineCentresX);
        assertEquals(Arrays.asList(30.0, 25.0), shape.lineSpacingM);
        assertTrue(shape.hullAreaM2 > 0);
    }

    @Test
    public void tooFewObservedOutfieldPlayersIsInsufficient() {
        TrackingFrame f = frame(1, 0.04, null, null,
                "B0", seen(-30, 0), "B1", seen(-30, 5), "M0", seen(0, 0),
                "M1", seen(0, 5), "F0", seen(25, 0), "F1", seen(25, 5));
        TeamShapeLines shape = TeamShapeLines.of(f, TeamSide.HOME, homeMatch());
        assertFalse(shape.sufficient);
        assertEquals(6, shape.outfieldDetected);
    }

    @Test
    public void extrapolatedPlayersAreNotCounted() {
        TrackingFrame base = shapeFrame();
        Map<String, TrackedObject> players = new LinkedHashMap<>(base.players);
        players.put("F1", unseen(25, 10));
        TrackingFrame withGap = new TrackingFrame(base.frameIndex, base.timeSeconds, base.period,
                players, null, null, null);
        TeamShapeLines shape = TeamShapeLines.of(withGap, TeamSide.HOME, homeMatch());
        assertEquals(8, shape.outfieldDetected);
        assertEquals(Arrays.asList(4, 3, 1), shape.lineSizes);
        assertEquals(55.0, shape.depthM, 1e-9);   // F0 at x=25 still sets the front
        assertEquals(40.0, shape.widthM, 1e-9);   // back line still spans y=-20 to 20
    }
}
