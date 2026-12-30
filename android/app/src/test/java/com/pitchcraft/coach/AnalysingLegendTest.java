package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Legend, reading and source lines for the Analysing diagrams (spec §3.5).
 * Runs on the repo's own test fixture ({@link StatsBombAnalysisTest#FIXTURE}):
 * France v Croatia, 28 events, sample of a 2,978-event match — so every number below
 * is computed from that fixture, never invented. The bundled 78-event sample's own
 * numbers (source line "Sample: 78 of 2,978 events.", pressing empty state) are verified
 * against the real sample file by the lane's sample check, not by this fixture test.
 */
// Runs under Robolectric, like the other StatsBomb tests: the checks use org.json, which is
// the Android-framework copy in this project, so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalysingLegendTest {

    private static List<StatsBombStore.Event> events() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertTrue(m != null);
        return m.events;
    }

    private static StatsBombStore.Match fixtureMatch() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertTrue(m != null);
        return m;
    }

    @Test public void sourceLineStatesTheSampleBase() {
        assertEquals("Event data: StatsBomb Open Data — France v Croatia, 2018 FIFA World Cup, Final. "
                + "Sample: 28 of 2,978 events.", AnalysingLegend.sourceLine(fixtureMatch()));
    }

    @Test public void sourceLineStatesTheFullMatchBase() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "France";
        m.awayTeam = "Croatia";
        m.competition = "FIFA World Cup";
        m.season = "2018";
        m.stage = "Final";
        m.sample = false;
        m.events.add(new StatsBombStore.Event());
        m.events.add(new StatsBombStore.Event());
        assertEquals("Event data: StatsBomb Open Data — France v Croatia, 2018 FIFA World Cup, Final. "
                + "Full match: 2 events.", AnalysingLegend.sourceLine(m));
    }

    @Test public void sourceLineIsEmptyWithoutAMatch() {
        assertEquals("", AnalysingLegend.sourceLine(null));
        StatsBombStore.Match m = new StatsBombStore.Match();
        assertEquals("", AnalysingLegend.sourceLine(m));
    }

    @Test public void networkLegendListsEveryLinkWithItsCount() {
        StatsBombPitchOverlays.PassNetworkOverlay overlay =
                StatsBombPitchOverlays.passNetwork(events(), "France");
        List<String> lines = AnalysingLegend.networkLines(overlay);
        assertEquals(4, lines.size()); // weight key + 3 links
        assertEquals("Line weight is the link count \u2014 1: 1.5 dp \u00b7 2\u20134: 2.5 dp \u00b7 "
                + "5\u20139: 3.5 dp \u00b7 10\u201319: 5 dp \u00b7 20+: 6.5 dp.", lines.get(0));
        String joined = AnalysingLegend.joinLines(lines);
        assertTrue(joined.contains("Paul Pogba → Antoine Griezmann: 2 times"));
        assertTrue(joined.contains("Antoine Griezmann → Kylian Mbappé: 1 time"));
        assertTrue(joined.contains("N'Golo Kanté → Paul Pogba: 1 time"));
    }

    @Test public void networkLegendEmptyStateIsTheReading() {
        StatsBombPitchOverlays.PassNetworkOverlay overlay =
                StatsBombPitchOverlays.passNetwork(events(), "Croatia");
        List<String> lines = AnalysingLegend.networkLines(overlay);
        assertEquals(1, lines.size());
        assertEquals("No pass link to draw \u2014 no pass was followed by a receipt.", lines.get(0));
    }

    @Test public void topLinksAreMostUsedFirst() {
        StatsBombPitchOverlays.PassNetworkOverlay overlay =
                StatsBombPitchOverlays.passNetwork(events(), "France");
        List<StatsBombPitchOverlays.NetworkEdgeLine> top = AnalysingLegend.topLinks(overlay, 3);
        assertEquals(3, top.size());
        assertEquals("Paul Pogba", top.get(0).from);
        assertEquals("Antoine Griezmann", top.get(0).to);
        assertEquals(2, top.get(0).count);
    }

    @Test public void pressingLegendStatesHeatKeyAndTurnoverRule() {
        StatsBombPitchOverlays.PressingHeatOverlay overlay =
                StatsBombPitchOverlays.pressingHeat(events(), "France");
        List<String> lines = AnalysingLegend.pressingLines(overlay);
        assertEquals(2, lines.size());
        assertEquals("Heat = Pressure events only. Each cell = 1/24 of the pitch."
                + " Hottest cell: 1.", lines.get(0));
        assertEquals("Press forced 1 turnover. Turnover = a recovery or failed"
                + " opponent pass/duel within 5s of a press.", lines.get(1));
        // The reading carries the same turnover number beside the heat (spec §3.8).
        assertTrue(overlay.reading().contains("Press forced 1 turnover."));
    }

    @Test public void pressingLegendEmptyStateIsTheReading() {
        StatsBombPitchOverlays.PressingHeatOverlay overlay =
                StatsBombPitchOverlays.pressingHeat(events(), "Croatia");
        assertTrue(overlay.isEmpty());
        assertEquals(0, overlay.forcedTurnovers);
        List<String> lines = AnalysingLegend.pressingLines(overlay);
        assertEquals(1, lines.size());
        assertEquals("No pressure recorded for this team \u2014 nothing to heat.", lines.get(0));
    }

    @Test public void shotXgLegendHasSizeKeyTotalAndTopThree() {
        StatsBombPitchOverlays.ShotXgOverlay overlay =
                StatsBombPitchOverlays.shotXg(events(), "France");
        List<String> lines = AnalysingLegend.shotXgLines(overlay);
        assertEquals(5, lines.size()); // size key + total + 3 chances
        assertEquals("Dot size = xG — 0.05: 3.45 dp · 0.25: 5.25 dp · 0.75: 9.75 dp.", lines.get(0));
        assertEquals("Total 0.55 xG.", lines.get(1));
        assertEquals("Antoine Griezmann 20' — 0.25 xG (goal)", lines.get(2));
        assertEquals("Olivier Giroud 35' — 0.12 xG", lines.get(3));
        assertEquals("Kylian Mbappé 25' — 0.10 xG", lines.get(4));
    }

    @Test public void topShotsAreBiggestXgFirst() {
        StatsBombPitchOverlays.ShotXgOverlay overlay =
                StatsBombPitchOverlays.shotXg(events(), "France");
        List<StatsBombPitchOverlays.XgShotPoint> top = AnalysingLegend.topShots(overlay, 3);
        assertEquals(3, top.size());
        assertEquals("Antoine Griezmann", top.get(0).player);
        assertEquals(0.25, top.get(0).xg, 0.001);
        assertEquals("Olivier Giroud", top.get(1).player);
        assertEquals("Kylian Mbappé", top.get(2).player);
    }

    @Test public void blockSkipsBlanksAndKeepsOrder() {
        StatsBombPitchOverlays.PassNetworkOverlay overlay =
                StatsBombPitchOverlays.passNetwork(events(), "France");
        List<String> block = AnalysingLegend.block(AnalysingLegend.networkLines(overlay),
                overlay.reading(), AnalysingLegend.sourceLine(fixtureMatch()));
        assertEquals(4 + 1 + 1, block.size());
        assertTrue(block.get(0).contains("Line weight"));
        assertTrue(block.get(4).contains("Paul Pogba → Antoine Griezmann 2 times"));
        assertTrue(block.get(5).contains("Sample: 28 of 2,978 events."));
        assertEquals("", AnalysingLegend.joinLines(null));
        assertEquals("", AnalysingLegend.joinLines(java.util.Collections.<String>emptyList()));
    }

    // German legend (proof-1601): every builder has a Settings-language form;
    // no silent English under a German study page. Numbers stay the fixture's.

    @Test public void sourceLineGermanStatesTheSampleBase() {
        assertEquals("Ereignisdaten: StatsBomb Open Data — France gegen Croatia, "
                + "2018 FIFA World Cup, Final. Stichprobe: 28 von 2.978 Ereignissen.",
                AnalysingLegend.sourceLine(fixtureMatch(), true));
    }

    @Test public void networkPressingAndShotXgLinesGerman() {
        List<String> network = AnalysingLegend.networkLines(
                StatsBombPitchOverlays.passNetwork(events(), "France"), true);
        assertEquals("Linienstärke ist die Verbindungsanzahl — 1: 1,5 dp · 2–4: 2,5 dp · "
                + "5–9: 3,5 dp · 10–19: 5 dp · 20+: 6,5 dp.", network.get(0));
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(
                "Paul Pogba → Antoine Griezmann: 2 Mal",
                "Antoine Griezmann → Kylian Mbappé: 1 Mal",
                "N'Golo Kanté → Paul Pogba: 1 Mal")),
                new java.util.HashSet<>(network.subList(1, network.size())));
        List<String> pressing = AnalysingLegend.pressingLines(
                StatsBombPitchOverlays.pressingHeat(events(), "France"), true);
        assertEquals("Hitze = nur Pressure-Ereignisse. Jede Zelle = 1/24 des Spielfelds. "
                + "Heißeste Zelle: 1.", pressing.get(0));
        assertEquals("Pressing erzwang 1 Ballgewinn. Ballgewinn = eine Balleroberung oder "
                + "ein fehlgeschlagener gegnerischer Pass/ein verlorenes Duell innerhalb "
                + "von 5 s nach einem Pressing.", pressing.get(1));
        List<String> xg = AnalysingLegend.shotXgLines(
                StatsBombPitchOverlays.shotXg(events(), "France"), true);
        assertEquals("Punktgröße = xG — 0,05: 3,45 dp · 0,25: 5,25 dp · 0,75: 9,75 dp.",
                xg.get(0));
        assertEquals("Gesamt 0,55 xG.", xg.get(1));
        assertEquals("Antoine Griezmann 20' — 0,25 xG (Tor)", xg.get(2));
    }

    private static MatchLabSequences.Report report(boolean fullStream, int focusTouches,
            int otherTouches, int sequenceCount) {
        java.util.List<MatchLabSequences.Sequence> sequences =
                new java.util.ArrayList<>();
        for (int i = 0; i < sequenceCount; i++) {
            sequences.add(new MatchLabSequences.Sequence("France", 1, i, 0, 4, 3, 9.0,
                    20, 40, 90, 40, true, false, 2.0, null));
        }
        java.util.List<MatchLabSequences.Pattern> patterns =
                new java.util.ArrayList<>();
        patterns.add(new MatchLabSequences.Pattern("defensive", "attacking", 4));
        return new MatchLabSequences.Report("France", "Croatia", fullStream, 28,
                focusTouches, otherTouches, 0, 0, sequences,
                java.util.Collections.<MatchLabSequences.Sequence>emptyList(), patterns,
                5, 3, 7, 2, 4, 1,
                java.util.Collections.<double[]>emptyList(),
                java.util.Collections.<double[]>emptyList());
    }

    @Test public void tiltLinesAndReadingGerman() {
        MatchLabSequences.Report r = report(true, 12, 8, 0);
        List<String> lines = AnalysingLegend.tiltLines(r, true);
        assertEquals("Goldene Punkte = Kontakte von France im letzten Drittel, gedämpft = "
                + "Croatia. Ein Kontakt ist ein Pass, eine Ballführung, eine Ballannahme, "
                + "ein Dribbling oder ein Schuss, der im letzten Drittel beginnt "
                + "(x ≥ 80). Die Bandfärbung ist der Anteil jeder Seite.", lines.get(0));
        assertEquals("France 12 · Croatia 8 von 20 Kontakten. Eintritte ins letzte "
                + "Drittel: France 5, Croatia 3.", lines.get(1));
        String reading = AnalysingLegend.tiltReadingLine(r, true);
        assertEquals("Anteil der Kontakte im letzten Drittel 60% France — 12 von 20 "
                + "Kontakten im letzten Drittel. Gelebtes Territorium, keine Pitch "
                + "Control: Ereignisdaten haben kein Tracking.", reading);
        // Thin data: the German reason only, no invented share.
        List<String> thin = AnalysingLegend.tiltLines(report(true, 1, 0, 0), true);
        assertEquals(1, thin.size());
        assertEquals("Zu dünn, um Tilt zu lesen: 1 Kontakte im letzten Drittel "
                + "gespeichert, 20 nötig. Es wird kein Anteil gezeigt statt eines "
                + "erfundenen.", thin.get(0));
    }

    @Test public void sequenceLinesGermanAndUnavailableReasons() {
        List<String> lines = AnalysingLegend.sequenceLines(report(true, 12, 8, 10), true);
        assertEquals("Jeder Pfad ist eine abgeleitete Sequenz (aufeinanderfolgende "
                + "Ereignisse am Ball von France; die gespeicherten Daten haben keine "
                + "Ballbesitz-ID). Gold erreichte das letzte Drittel. Die längsten 12 "
                + "gezeichnet.", lines.get(0));
        assertEquals("Aufbaumuster: defensives Drittel → angreifendes Drittel 4×",
                lines.get(1));
        assertEquals("Progressiv: 7 Pässe, 4 Ballführungen (10+ Yards Richtung Tor). "
                + "Die direkte Geschwindigkeit schließt 0 Sequenzen unter 3 s aus.",
                lines.get(2));
        // Trimmed sample and too-few branches, German, with their bases.
        List<String> sample = AnalysingLegend.sequenceLines(report(false, 0, 0, 0), true);
        assertEquals(1, sample.size());
        assertEquals("Sequenzen brauchen den vollständigen Ereignisstrom — dies ist "
                + "eine gekürzte Stichprobe (28 gespeicherte Ereignisse), also waren "
                + "benachbarte gespeicherte Ereignisse im Spiel keine Nachbarn. "
                + "Importiere das vollständige Spiel, um Sequenzen zu lesen.",
                sample.get(0));
        List<String> few = AnalysingLegend.sequenceLines(report(true, 0, 0, 3), true);
        assertEquals("Nur 3 Sequenzen für France — mindestens 10 sind nötig, bevor "
                + "ein Profil etwas bedeutet.", few.get(0));
    }
}
