package com.pitchcraft.coach;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ThreatModelTest {

    private static StatsBombStore.Event event(String type, double x, double y,
                                              double endX, double endY, boolean goal) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = goal ? "Goal" : "";
        return e;
    }

    private static List<StatsBombStore.Event> synthetic() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        // A dangerous central box (col 11, row 4): ten shots, five goals.
        for (int i = 0; i < 10; i++) events.add(event("Shot", 110, 40, 0, 0, i < 5));
        // Moves into that box from midfield.
        for (int i = 0; i < 30; i++) events.add(event("Pass", 60, 40, 110, 40, false));
        // Actions in midfield with no shots.
        for (int i = 0; i < 20; i++) events.add(event("Pass", 60, 40, 65, 42, false));
        return events;
    }

    @Test public void theBoxIsWorthMoreThanMidfield() {
        ThreatModel.Grid g = ThreatModel.build(synthetic());
        double box = g.zone(110, 40);
        double midfield = g.zone(60, 40);
        assertTrue("box " + box + " should beat midfield " + midfield, box > midfield);
        assertTrue(box > 0 && box <= 1);
        assertTrue(midfield >= 0 && midfield <= 1);
    }

    @Test public void threatAddedIsPositiveForAMoveIntoTheBox() {
        ThreatModel.Grid g = ThreatModel.build(synthetic());
        assertTrue(g.threatAdded(60, 40, 110, 40) > 0);
        assertTrue(g.threatAdded(110, 40, 60, 40) < 0);
    }

    @Test public void sampleCountsAndTheLimitationLineAreReported() {
        ThreatModel.Grid g = ThreatModel.build(synthetic());
        assertEquals(60, g.locatedEvents);
        assertEquals(10, g.locatedShots);
        assertEquals(5, g.locatedGoals);
        assertEquals(60, g.sampleAt(60, 40) + g.sampleAt(110, 40));
        String line = g.limitationLine(8658L);
        assertTrue(line.contains("60 located events"));
        assertTrue(line.contains("10 shots"));
        assertTrue(line.contains("8658"));
        assertTrue(line.contains("not a benchmark"));
    }

    @Test public void zonesClampAtThePitchEdges() {
        assertEquals(0, ThreatModel.col(-20));
        assertEquals(ThreatModel.COLS - 1, ThreatModel.col(400));
        assertEquals(0, ThreatModel.row(-5));
        assertEquals(ThreatModel.ROWS - 1, ThreatModel.row(120));
    }

    @Test public void noDataMeansNoInventedThreat() {
        ThreatModel.Grid g = ThreatModel.build(null);
        assertEquals(0, g.locatedEvents);
        assertEquals(0, g.locatedShots);
        assertEquals(0.0, g.zone(110, 40), 0.0001);
        assertTrue(g.limitationLine(8658L).contains("0 located events"));
    }
    @Test
    public void namesTheBusiestWellSampledCellInPitchWords() {
        ThreatModel.Grid g = new ThreatModel.Grid();
        g.locatedShots = 2;
        g.actions[10][7] = 12;
        g.shots[10][7] = 2;
        g.value[10][7] = 0.42;
        g.actions[2][1] = 5;
        g.value[2][1] = 0.10;
        String read = ThreatModel.threatRead(g);
        // col 10 = x (final third), row 7 = y (right channel): axes not swapped.
        assertTrue(read, read.contains("the right channel"));
        assertTrue(read, read.contains("in the attacking final third"));
        assertTrue(read, read.contains("0.42"));
        assertTrue(read, read.contains("12 located actions"));
        assertTrue(read, read.contains("2 of them shots"));
    }

    @Test
    public void staysSilentWhenEveryCellIsThin() {
        ThreatModel.Grid g = new ThreatModel.Grid();
        g.locatedShots = 1;
        g.actions[5][5] = ThreatModel.MIN_READ_ACTIONS - 1;
        g.value[5][5] = 0.9;
        assertEquals("", ThreatModel.threatRead(g));
        assertEquals("", ThreatModel.threatRead(null));
    }

    @Test
    public void zonesAreNamedByChannelAndThird() {
        assertEquals("the left channel, deep in their own third", ThreatModel.zoneName(0, 0));
        assertEquals("the central channel, in the middle third", ThreatModel.zoneName(6, 4));
        assertEquals("the right channel, in the attacking final third", ThreatModel.zoneName(11, 7));
        // Off-diagonal cells prove col=third (x) and row=channel (y).
        assertEquals("the left channel, in the attacking final third", ThreatModel.zoneName(11, 0));
        assertEquals("the right channel, deep in their own third", ThreatModel.zoneName(0, 7));
    }

    private static StatsBombStore.Event event(String id, String type, Double x, Double y,
                                              Double endX, Double endY, boolean goal) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = id;
        e.type = type;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = goal ? "Goal" : "";
        return e;
    }

    @Test public void locatedEventWithoutEndDoesNotCrashOrInventAMove() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("p1", "Pressure", 60.0, 40.0, null, null, false));
        events.add(event("s1", "Shot", 110.0, 40.0, null, null, true));
        ThreatModel.Grid g = ThreatModel.build(events);
        assertEquals(2, g.locatedEvents);
        assertEquals(1, g.locatedShots);
    }

    @Test public void nonFiniteAndOffPitchLocationsAreExcludedNotClamped() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(event("a", "Shot", Double.NaN, 40.0, 0.0, 0.0, true));
        events.add(event("b", "Shot", 400.0, 40.0, 0.0, 0.0, true));
        events.add(event("c", "Pass", 60.0, 40.0, Double.NaN, Double.NaN, false));
        events.add(event("d", "Shot", 110.0, 40.0, 0.0, 0.0, true));
        ThreatModel.Grid g = ThreatModel.build(events);
        assertEquals(2, g.locatedEvents);
        assertEquals(1, g.locatedShots);
        assertEquals(2, g.excludedInvalid);
        assertTrue(Double.isNaN(g.zone(Double.NaN, 40)));
        assertTrue(Double.isNaN(g.zone(400, 40)));
        assertEquals(-1, g.sampleAt(400, 40));
        assertEquals("Trequo-computed xT from 2 located events and 1 shots in match 1. "
                + "Sparse cells are smoothed towards the match average; one match is "
                + "illustrative, not a benchmark. Excluded: 2 invalidly located, 0 duplicates.",
                g.limitationLine(1L));
        assertEquals("Von Trequo berechnetes xT aus 2 verorteten Ereignissen und 1 "
                + "Sch\u00fcssen in Spiel 1. D\u00fcnn besetzte Zellen werden zum "
                + "Spieldurchschnitt gegl\u00e4ttet; ein Spiel ist illustrativ, "
                + "kein Ma\u00dfstab. Ausgeschlossen: 2 ung\u00fcltig verortet, 0 Duplikate.",
                g.limitationLine(1L, true));
    }

    @Test public void duplicateEventIdsCountOnce() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            events.add(event("same", "Shot", 110.0, 40.0, 0.0, 0.0, true));
        }
        ThreatModel.Grid g = ThreatModel.build(events);
        assertEquals(1, g.locatedEvents);
        assertEquals(1, g.locatedShots);
        assertEquals(11, g.excludedDuplicates);
        assertEquals("", ThreatModel.threatRead(g));
    }

    @Test public void noLocatedShotsMeansNoQuotedThreat() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            events.add(event("p" + i, "Pass", 60.0, 40.0, 110.0, 40.0, false));
        }
        ThreatModel.Grid g = ThreatModel.build(events);
        assertEquals(0, g.locatedShots);
        assertEquals(0.0, g.zone(60, 40), 0.0001);
        assertEquals("", ThreatModel.threatRead(g));
        assertEquals("", ThreatModel.threatRead(g, true));
        assertEquals("Trequo-computed xT from 30 located events and 0 shots in match 1. "
                + "Sparse cells are smoothed towards the match average; one match is "
                + "illustrative, not a benchmark. No located shots: no threat is quoted.",
                g.limitationLine(1L));
        assertEquals("Von Trequo berechnetes xT aus 30 verorteten Ereignissen und 0 "
                + "Sch\u00fcssen in Spiel 1. D\u00fcnn besetzte Zellen werden zum "
                + "Spieldurchschnitt gegl\u00e4ttet; ein Spiel ist illustrativ, "
                + "kein Ma\u00dfstab. Keine verorteten Sch\u00fcsse: keine Bedrohung zitiert.",
                g.limitationLine(1L, true));
    }

    @Test public void germanReadNamesZoneAndCounts() {
        ThreatModel.Grid g = new ThreatModel.Grid();
        g.locatedShots = 2;
        g.actions[10][7] = 12;
        g.shots[10][7] = 2;
        g.value[10][7] = 0.42;
        assertEquals("Trequo-Bedrohungsraster: die wertvollste gut besetzte Zone war "
                + "der rechte Kanal, im Angriffsdrittel \u2014 Bedrohung 0.42 aus "
                + "12 verorteten Aktionen, 2 davon Sch\u00fcsse.",
                ThreatModel.threatRead(g, true));
    }
}
