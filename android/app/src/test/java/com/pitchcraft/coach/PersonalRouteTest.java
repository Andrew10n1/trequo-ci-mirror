package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Owner personal route: four strands, rotating next step, load-weighted.
 *  Lanes: 0 licence backbone, 1 D-Jugend parallel, 2 weekly match analysis,
 *  3 tactics/board in sessions. Loads: 0 paused .. 3 heavy. */
public class PersonalRouteTest {

    @Test
    public void equalLoadsRotateThroughAllFourStrands() {
        int[] loads = {2, 2, 2, 2};
        int[] week = CurriculumRepository.personalRoutePreview(0, loads, 8);
        assertArrayEquals(new int[]{0, 1, 2, 3, 0, 1, 2, 3}, week);
    }

    @Test
    public void pausedLaneNeverGetsTodaysTurn() {
        int[] loads = {2, 0, 2, 2};
        for (int day = 0; day < 30; day++) {
            assertNotEquals(1, CurriculumRepository.personalRouteLane(day, loads));
        }
    }

    @Test
    public void heavyLaneComesRoundMoreOftenThanLight() {
        int[] loads = {3, 1, 0, 0};
        int[] cycle = CurriculumRepository.personalRoutePreview(0, loads, 4);
        int heavy = 0, light = 0;
        for (int lane : cycle) { if (lane == 0) heavy++; if (lane == 1) light++; }
        assertEquals(3, heavy);
        assertEquals(1, light);
    }

    @Test
    public void allPausedMeansNoTurn() {
        assertEquals(-1, CurriculumRepository.personalRouteLane(5, new int[]{0, 0, 0, 0}));
        assertEquals(-1, CurriculumRepository.personalRouteLane(5, null));
    }

    @Test
    public void loadsAreClampedAndRotationIsDeterministic() {
        assertEquals(0, CurriculumRepository.clampLoad(-2));
        assertEquals(3, CurriculumRepository.clampLoad(9));
        int[] loads = {3, 2, 1, 2};
        assertEquals(CurriculumRepository.personalRouteLane(12345, loads),
                CurriculumRepository.personalRouteLane(12345, loads));
        // Same position in the next cycle gives the same lane.
        assertEquals(CurriculumRepository.personalRouteLane(3, loads),
                CurriculumRepository.personalRouteLane(3 + 8, loads));
    }
}
