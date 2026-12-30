package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening (deeper StatsBomb analysis), video + data study, 2026-12-03.
 * Plain JVM, no Android classes. Written, not run: no compile / test / device / CI is
 * possible in this environment.
 *
 * Fixture: France v Croatia, 28 events in match order — progressive and incomplete
 * passes, receipts (so the network has edges), a progressive carry, two pressures
 * (one forced error, one played through), five shots with xG, a duel, a recovery,
 * a clearance, an interception and a foul, plus a corner that produces a shot, a
 * free kick and a throw-in. Same fixture as tests/statsbomb-analysis.test.js.
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombAnalysisTest {

    static final String FIXTURE = "{"
            + "\"format\":\"statsbomb-normalized.v1\",\"sample\":true,"
            + "\"match\":{\"id\":8658,\"date\":\"2018-07-15\",\"competition\":\"FIFA World Cup\","
            + "\"season\":\"2018\",\"stage\":\"Final\",\"home_team\":\"France\",\"away_team\":\"Croatia\","
            + "\"home_score\":4,\"away_score\":2},"
            + "\"total_events\":2978,"
            + "\"events\":["
            + "{\"id\":\"p1\",\"index\":1,\"period\":1,\"minute\":1,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":60,\"y\":40,\"endX\":80,\"endY\":42,\"outcome\":\"\"},"
            + "{\"id\":\"r1\",\"index\":2,\"period\":1,\"minute\":1,\"second\":1,\"type\":\"Ball Receipt*\","
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":80,\"y\":42},"
            + "{\"id\":\"p2\",\"index\":3,\"period\":1,\"minute\":5,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":30,\"y\":20,\"endX\":32,\"endY\":22,\"outcome\":\"Incomplete\"},"
            + "{\"id\":\"p3\",\"index\":4,\"period\":1,\"minute\":10,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":70,\"y\":30,\"endX\":90,\"endY\":35,\"outcome\":\"\"},"
            + "{\"id\":\"r2\",\"index\":5,\"period\":1,\"minute\":10,\"second\":1,\"type\":\"Ball Receipt*\","
            + "\"team\":\"France\",\"player\":\"Kylian Mbappé\",\"x\":90,\"y\":35},"
            + "{\"id\":\"p4\",\"index\":6,\"period\":1,\"minute\":12,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":50,\"y\":40,\"endX\":55,\"endY\":42,\"outcome\":\"\"},"
            + "{\"id\":\"r3\",\"index\":7,\"period\":1,\"minute\":12,\"second\":1,\"type\":\"Ball Receipt*\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":55,\"y\":42},"
            + "{\"id\":\"p5\",\"index\":8,\"period\":1,\"minute\":15,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":85,\"y\":38,\"endX\":100,\"endY\":40,\"outcome\":\"\"},"
            + "{\"id\":\"r4\",\"index\":9,\"period\":1,\"minute\":15,\"second\":1,\"type\":\"Ball Receipt*\","
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":100,\"y\":40},"
            + "{\"id\":\"c1\",\"index\":10,\"period\":1,\"minute\":18,\"second\":0,\"type\":\"Carry\","
            + "\"team\":\"France\",\"player\":\"Kylian Mbappé\",\"x\":90,\"y\":30,\"endX\":105,\"endY\":35},"
            + "{\"id\":\"s1\",\"index\":11,\"period\":1,\"minute\":20,\"second\":0,\"type\":\"Shot\","
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":105,\"y\":40,\"endX\":120,\"endY\":40,"
            + "\"outcome\":\"Goal\",\"xg\":0.25,\"bodyPart\":\"Head\"},"
            + "{\"id\":\"s2\",\"index\":12,\"period\":1,\"minute\":25,\"second\":0,\"type\":\"Shot\","
            + "\"team\":\"France\",\"player\":\"Kylian Mbappé\",\"x\":100,\"y\":30,\"endX\":120,\"endY\":35,"
            + "\"outcome\":\"Saved\",\"xg\":0.10,\"bodyPart\":\"Right Foot\"},"
            + "{\"id\":\"s3\",\"index\":13,\"period\":1,\"minute\":28,\"second\":0,\"type\":\"Shot\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":95,\"y\":50,\"endX\":120,\"endY\":45,"
            + "\"outcome\":\"Off T\",\"xg\":0.05,\"bodyPart\":\"Left Foot\"},"
            + "{\"id\":\"s4\",\"index\":14,\"period\":1,\"minute\":30,\"second\":0,\"type\":\"Shot\","
            + "\"team\":\"France\",\"player\":\"Olivier Giroud\",\"x\":100,\"y\":65,\"endX\":120,\"endY\":55,"
            + "\"outcome\":\"Blocked\",\"xg\":0.03,\"bodyPart\":\"Right Foot\"},"
            + "{\"id\":\"pr1\",\"index\":15,\"period\":1,\"minute\":30,\"second\":0,\"type\":\"Pressure\","
            + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":45,\"y\":40},"
            + "{\"id\":\"pm1\",\"index\":16,\"period\":1,\"minute\":30,\"second\":2,\"type\":\"Pass\","
            + "\"team\":\"Croatia\",\"player\":\"Luka Modric\",\"x\":45,\"y\":40,\"endX\":40,\"endY\":45,\"outcome\":\"Incomplete\"},"
            + "{\"id\":\"pr2\",\"index\":17,\"period\":1,\"minute\":50,\"second\":0,\"type\":\"Pressure\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":60,\"y\":40},"
            + "{\"id\":\"pr2p\",\"index\":18,\"period\":1,\"minute\":50,\"second\":2,\"type\":\"Pass\","
            + "\"team\":\"Croatia\",\"player\":\"Ivan Rakitic\",\"x\":60,\"y\":40,\"endX\":70,\"endY\":38,\"outcome\":\"\"},"
            + "{\"id\":\"d1\",\"index\":19,\"period\":1,\"minute\":55,\"second\":0,\"type\":\"Duel\","
            + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":40,\"y\":40},"
            + "{\"id\":\"br1\",\"index\":20,\"period\":1,\"minute\":58,\"second\":0,\"type\":\"Ball Recovery\","
            + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":55,\"y\":45},"
            + "{\"id\":\"cl1\",\"index\":21,\"period\":1,\"minute\":60,\"second\":0,\"type\":\"Clearance\","
            + "\"team\":\"France\",\"player\":\"Raphael Varane\",\"x\":20,\"y\":40},"
            + "{\"id\":\"i1\",\"index\":22,\"period\":1,\"minute\":62,\"second\":0,\"type\":\"Interception\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":65,\"y\":35},"
            + "{\"id\":\"f1\",\"index\":23,\"period\":1,\"minute\":65,\"second\":0,\"type\":\"Foul Committed\","
            + "\"team\":\"France\",\"player\":\"Blaise Matuidi\",\"x\":70,\"y\":50},"
            + "{\"id\":\"pm2\",\"index\":24,\"period\":1,\"minute\":10,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"Croatia\",\"player\":\"Luka Modric\",\"x\":40,\"y\":45,\"endX\":35,\"endY\":50,\"outcome\":\"\"},"
            // Set-piece events: a corner that produces a shot, a free kick and a throw-in that do not.
            + "{\"id\":\"sp1\",\"index\":25,\"period\":1,\"minute\":35,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Antoine Griezmann\",\"x\":120,\"y\":0,\"endX\":105,\"endY\":40,"
            + "\"outcome\":\"\",\"playPattern\":\"From Corner\"},"
            + "{\"id\":\"sp2\",\"index\":26,\"period\":1,\"minute\":35,\"second\":0,\"type\":\"Shot\","
            + "\"team\":\"France\",\"player\":\"Olivier Giroud\",\"x\":108,\"y\":40,\"endX\":120,\"endY\":40,"
            + "\"outcome\":\"Saved\",\"xg\":0.12,\"bodyPart\":\"Head\",\"playPattern\":\"From Corner\"},"
            + "{\"id\":\"sp3\",\"index\":27,\"period\":1,\"minute\":70,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"Paul Pogba\",\"x\":60,\"y\":60,\"endX\":55,\"endY\":55,"
            + "\"outcome\":\"\",\"playPattern\":\"From Free Kick\"},"
            + "{\"id\":\"sp4\",\"index\":28,\"period\":1,\"minute\":75,\"second\":0,\"type\":\"Pass\","
            + "\"team\":\"France\",\"player\":\"N'Golo Kanté\",\"x\":80,\"y\":70,\"endX\":85,\"endY\":65,"
            + "\"outcome\":\"\",\"playPattern\":\"From Throw In\"}"
            + "]}";

    private static List<StatsBombStore.Event> events() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    // ---- Progressive passes and carries ----

    @Test
    public void progressivePassesAreTheTenYardOnes() {
        List<StatsBombStore.MapPoint> prog = StatsBombAnalysis.progressivePasses(events(), "France");
        assertEquals(3, prog.size()); // p1 (+20), p3 (+20), p5 (+15); p4 (+5) and p2 (+2) are not
        List<StatsBombAnalysis.PlayerCount> top =
                StatsBombAnalysis.topProgressivePassers(events(), "France", 5);
        assertEquals(2, top.size());
        assertEquals("Paul Pogba", top.get(0).player);
        assertEquals(2, top.get(0).count);
        assertEquals("Antoine Griezmann", top.get(1).player);
        assertEquals(1, top.get(1).count);
    }

    @Test
    public void carriesMeasureDistanceAndProgression() {
        List<StatsBombAnalysis.CarryStat> carries = StatsBombAnalysis.carries(events(), "France");
        assertEquals(1, carries.size());
        StatsBombAnalysis.CarryStat carry = carries.get(0);
        assertEquals("Kylian Mbappé", carry.player);
        assertEquals(15.81, carry.distance, 0.01);
        assertTrue(carry.progressive);
        List<StatsBombAnalysis.PlayerCount> top =
                StatsBombAnalysis.topProgressiveCarriers(events(), "France", 5);
        assertEquals(1, top.size());
        assertEquals("Kylian Mbappé", top.get(0).player);
    }

    // ---- Pressures and pressing triggers ----

    @Test
    public void pressuresCountByTeam() {
        assertEquals(2, StatsBombAnalysis.pressures(events(), "France").size());
        assertEquals(0, StatsBombAnalysis.pressures(events(), "Croatia").size());
        List<StatsBombAnalysis.PlayerCount> top = StatsBombAnalysis.topPressers(events(), "France", 5);
        assertEquals(2, top.size());
    }

    @Test
    public void pressingTriggersSeparateForcedErrorsFromPlayedThrough() {
        List<StatsBombAnalysis.PressingTrigger> triggers =
                StatsBombAnalysis.pressingTriggers(events(), "France");
        assertEquals(2, triggers.size());
        StatsBombAnalysis.PressingTrigger first = triggers.get(0);
        assertEquals("N'Golo Kanté", first.pressurePlayer);
        assertEquals("Luka Modric", first.pressedPlayer);
        assertEquals("forced error", first.outcome);
        assertEquals("pm1", first.eventId);
        assertEquals(30, first.minute);
        StatsBombAnalysis.PressingTrigger second = triggers.get(1);
        assertEquals("Paul Pogba", second.pressurePlayer);
        assertEquals("Ivan Rakitic", second.pressedPlayer);
        assertEquals("played through", second.outcome);
        String reading = StatsBombAnalysis.pressingReading(triggers, 2, "France");
        assertTrue(reading.contains("2 presses met the ball"));
        assertTrue(reading.contains("1 forced an error"));
    }

    @Test
    public void pressingReadingSaysSoWhenNoPressMetTheBall() {
        String reading = StatsBombAnalysis.pressingReading(
                StatsBombAnalysis.pressingTriggers(events(), "Croatia"), 0, "Croatia");
        assertTrue(reading.contains("no press met the ball"));
    }

    @Test
    public void pressingReadingCountsForcedErrorsInThePlural() {
        // Deepening 4: "0 forced errors", never "0 forced an error"; "1 press",
        // never "1 presses".
        List<StatsBombAnalysis.PressingTrigger> playedThrough = new ArrayList<>();
        playedThrough.add(new StatsBombAnalysis.PressingTrigger(
                "N'Golo Kanté", "Luka Modric", 30, 2, "played through", 45.0, 40.0, "pm1"));
        String reading = StatsBombAnalysis.pressingReading(playedThrough, 1, "France");
        assertTrue(reading.contains("pressed 1 time; 1 press met the ball, and 0 forced errors"));
        // One forced error still reads singular.
        String oneForced = StatsBombAnalysis.pressingReading(
                StatsBombAnalysis.pressingTriggers(events(), "France"), 2, "France");
        assertTrue(oneForced.contains("1 forced an error"));
    }

    @Test
    public void xgContextReadsOneYardInTheSingular() throws Exception {
        List<StatsBombStore.Event> tapIn = new ArrayList<>();
        tapIn.add(StatsBombStore.parseEvent(new JSONObject(
                "{\"id\":\"s1\",\"index\":1,\"period\":1,\"minute\":10,\"second\":0,\"type\":\"Shot\","
                + "\"team\":\"France\",\"player\":\"Olivier Giroud\",\"x\":119,\"y\":40,\"endX\":120,\"endY\":40,"
                + "\"outcome\":\"Goal\",\"xg\":0.9,\"bodyPart\":\"Right Foot\"}")));
        List<StatsBombAnalysis.ShotContext> shots = StatsBombAnalysis.xgContext(tapIn, "France");
        assertEquals(1, shots.size());
        assertTrue(shots.get(0).reading().contains("from 1 yard, central"));
    }

    @Test
    public void pressingHeatCoversOnlyPressureEvents() {
        List<StatsBombStore.HeatCell> heat = StatsBombAnalysis.pressingHeat(events(), "France");
        assertEquals(24, heat.size());
        int total = 0;
        for (StatsBombStore.HeatCell cell : heat) total += cell.count;
        assertEquals(2, total);
    }

    // ---- Pass network ----

    @Test
    public void passNetworkLinksPasserToReceiverByReceipt() {
        StatsBombAnalysis.PassNetwork network = StatsBombAnalysis.passNetwork(events(), "France");
        assertEquals(3, network.nodes.size());
        assertEquals(3, network.edges.size());
        StatsBombAnalysis.NetworkEdge top = network.edges.get(0);
        assertEquals("Paul Pogba", top.from);
        assertEquals("Antoine Griezmann", top.to);
        assertEquals(2, top.count);
        // Nodes sit at the average pass origin: Pogba's four passes start (60,40), (30,20), (85,38), (60,60).
        StatsBombAnalysis.NetworkNode pogba = null;
        for (StatsBombAnalysis.NetworkNode node : network.nodes) {
            if ("Paul Pogba".equals(node.player)) pogba = node;
        }
        assertNotNull(pogba);
        assertEquals(4, pogba.passes);
        assertEquals(58.75, pogba.x, 0.01);
        assertEquals(39.5, pogba.y, 0.01);
        assertTrue(network.reading().contains("Paul Pogba → Antoine Griezmann 2 times"));
        assertTrue(network.reading().contains("lower bound"));
    }

    @Test
    public void passNetworkWithNoReceiptHasNoEdgesAndSaysSo() {
        // Croatia's passes are never followed by a receipt.
        StatsBombAnalysis.PassNetwork network = StatsBombAnalysis.passNetwork(events(), "Croatia");
        assertTrue(network.edges.isEmpty());
        assertTrue(network.reading().contains("No completed pass link"));
    }

    // ---- xG context ----

    @Test
    public void xgContextReadsEachShotInPlainLanguage() {
        List<StatsBombAnalysis.ShotContext> shots = StatsBombAnalysis.xgContext(events(), "France");
        assertEquals(5, shots.size());
        StatsBombAnalysis.ShotContext header = shots.get(0);
        assertEquals("Antoine Griezmann", header.player);
        assertEquals(0.25, header.xg, 0.001);
        assertEquals(15.0, header.distanceYards, 0.01);
        assertTrue(header.central);
        assertTrue(header.goal);
        assertTrue(header.reading().contains("Head from 15 yards, central"));
        assertTrue(header.reading().contains("0.25 xG"));
        assertTrue(header.reading().contains("once in 4 tries"));
        assertTrue(header.reading().contains("After a Kylian Mbappé carry"));
        assertTrue(header.reading().contains("And it went in."));
        // The wide shot: Giroud from 32 yards, wide, 0.03 xG.
        StatsBombAnalysis.ShotContext wide = shots.get(3);
        assertFalse(wide.central);
        assertEquals(32.0, wide.distanceYards, 0.5);
        assertTrue(wide.reading().contains("wide"));
        assertTrue(wide.reading().contains("once in 33 tries"));
    }

    @Test
    public void goalAngleIsWidestCloseAndCentral() {
        double close = StatsBombAnalysis.goalAngle(105.0, 40.0);
        double far = StatsBombAnalysis.goalAngle(60.0, 40.0);
        assertTrue(close > far);
        assertEquals(29.86, close, 0.1);
    }

    @Test
    public void teamXgReadingTotalsShotsAndGoals() {
        String reading = StatsBombAnalysis.teamXgReading(events(), "France");
        assertTrue(reading.contains("0.55 xG from 5 shots"));
        assertTrue(reading.contains("one goal's worth"));
        assertTrue(reading.contains("scored 1"));
        assertTrue(StatsBombAnalysis.teamXgReading(events(), "Croatia").contains("no shots"));
    }

    @Test
    public void teamXgReadingGermanKeepsRangeGateAndRefusals() {
        String de = StatsBombAnalysis.teamXgReading(events(), "France", true);
        assertTrue(de, de.contains("0,55 xG aus 5 Schüssen"));
        assertTrue(de, de.contains("etwa ein Tor an Chancen"));
        assertTrue(de, de.contains("erzielte 1 Tor."));
        // Calibration gate refusal stays, with its count, in DE.
        assertTrue(de, de.contains("Kalibrierung nicht gezeigt: 5 Schüsse sind"
                + " zu wenige für Brier/ECE (200 gepoolt nötig)."));
        assertFalse(de, de.contains("Calibration not shown"));
        assertFalse(de, de.contains("created"));
        assertFalse(de, de.contains("0.55 xG"));
        assertTrue(StatsBombAnalysis.teamXgReading(events(), "Croatia", true)
                .contains("hatte in dieser Datei keine Schüsse."));
        assertTrue(StatsBombAnalysis.teamXgReading(null, "France", true)
                .contains("keine Schüsse"));
    }

    @Test
    public void phaseEvidenceReadingsGermanKeepIntervalsAndCaveats() {
        // Pressing: counts, derived-rule label and Wilson interval stay in DE.
        String pressing = StatsBombAnalysis.pressingReading(
                StatsBombAnalysis.pressingTriggers(events(), "France"), 2, "France", true);
        assertTrue(pressing, pressing.contains("presste 2-mal"));
        assertTrue(pressing, pressing.contains("2 Pressings erreichten den Ball"));
        assertTrue(pressing, pressing.contains("1 erzwang einen Fehler"));
        assertTrue(pressing, pressing.contains("abgeleitete Regel"));
        assertFalse(pressing, pressing.contains("met the ball"));
        String noPress = StatsBombAnalysis.pressingReading(
                StatsBombAnalysis.pressingTriggers(events(), "Croatia"), 0, "Croatia", true);
        assertTrue(noPress, noPress.contains("kein Pressing erreichte den Ball"));
        assertTrue(noPress, noPress.contains("3 Sekunden und 10 Yards"));

        // Direction/lanes: forward share keeps its interval label in DE.
        String direction = StatsBombAnalysis.passDirectionAndLanes(events(), "France")
                .reading(true);
        assertTrue(direction, direction.contains("passte am meisten"));
        assertTrue(direction, direction.contains("gingen nach vorne"));
        assertTrue(direction, direction.contains("Vorwärtsanteil"));
        assertFalse(direction, direction.contains("went forward"));
        assertTrue(StatsBombAnalysis.passDirectionAndLanes(events(), "Nobody")
                .reading(true).contains("keine Pässe mit Ort"));

        // Tempo: n and the trimmed-sample caveat stay in DE.
        String tempo = StatsBombAnalysis.tempoByBlock(events(), "France").reading(true);
        assertTrue(tempo, tempo.contains("am aktivsten"));
        assertTrue(tempo, tempo.contains("Ereignisse mit Minute"));
        assertTrue(tempo, tempo.contains("gekürzten Stichprobe"));
        assertFalse(tempo, tempo.contains("were busiest"));
        assertTrue(StatsBombAnalysis.tempoByBlock(null, "France").reading(true)
                .contains("keine Ereignisse mit Minute"));

        // Best chance: body part, decimal comma, frequency and preceding
        // action in DE; the no-xG refusal is kept, never a fake zero.
        StatsBombAnalysis.ShotContext header =
                StatsBombAnalysis.xgContext(events(), "France").get(0);
        String shot = header.reading(true);
        assertTrue(shot, shot.contains("Kopfball aus 15 Yards, zentral"));
        assertTrue(shot, shot.contains("0,25 xG"));
        assertTrue(shot, shot.contains("einmal in 4 Versuchen"));
        assertTrue(shot, shot.contains("Davor Dribbling von Kylian Mbappé"));
        assertTrue(shot, shot.contains("Und er war drin."));
        assertFalse(shot, shot.contains("Head from"));
        StatsBombAnalysis.ShotContext noXg = new StatsBombAnalysis.ShotContext(
                "X", 10, 0, 0.0, false, 12.0, 20.0, "Head", "", false, true, "s9");
        assertTrue(noXg.reading(true).contains("Kein xG für diesen Schuss"));
        assertFalse(noXg.reading(true).contains("0,00"));

        // Set-piece line: DE header/empty case; group xG honesty rides along.
        StatsBombStore.Match match = new StatsBombStore.Match();
        match.events.addAll(events());
        String setPieces = GuidedMatchMetrics.setPieceLine(match, "France", true);
        assertTrue(setPieces, setPieces.contains("Standardsituationen:"));
        assertFalse(setPieces, setPieces.contains("set pieces:"));
        assertTrue(GuidedMatchMetrics.setPieceLine(match, "Nobody", true)
                .contains("keine Ereignisse aus Standardsituationen"));
        // EN pins unchanged.
        assertTrue(header.reading().contains("Head from 15 yards, central"));
        assertTrue(StatsBombAnalysis.tempoByBlock(events(), "France").reading()
                .contains("were busiest"));
    }

    @Test
    public void deepReadXgCoverageAndGermanVaepXaReadings() {
        // Recorded 0.00 is provider xG; null/NaN/out-of-[0,1] are counted
        // outside the total, never clamped into it (EN+DE sample lines).
        List<StatsBombStore.Event> shots = new ArrayList<>();
        Double[] xgs = {0.0, 0.5, null, Double.NaN, 1.5, -0.2};
        for (Double xg : xgs) {
            StatsBombStore.Event e = new StatsBombStore.Event();
            e.type = "Shot";
            e.team = "France";
            e.xg = xg;
            shots.add(e);
        }
        MetricExplainer.Explanation xg = StatsBombAnalysis.xgExplanation(
                shots, "France", "test file");
        assertTrue(xg.sampleEn, xg.sampleEn.contains(
                "n=2 shots with provider xG of 6 shots (4 without provider xG"));
        assertTrue(xg.sampleDe, xg.sampleDe.contains(
                "n=2 Schüsse mit Anbieter-xG von 6 Schüssen (4 ohne Anbieter-xG"));
        assertTrue(xg.meansEn, xg.meansEn.contains("0.50") || xg.meansEn.contains("0,50"));
        // VAEP/xA headline readings were EN-only in DeepRead although both
        // engines carry DE: DE refusal keeps its counts, EN pins unchanged.
        String xaDe = StatsBombAnalysis.xaReading(null, true);
        assertTrue(xaDe, xaDe.contains("xA nicht gelesen: keine Schüsse"));
        assertTrue(xaDe, xaDe.contains("Nächste Prüfung:"));
        assertFalse(xaDe, xaDe.contains("xA not read"));
        assertTrue(StatsBombAnalysis.xaReading(null).contains("xA not read"));
        String vaepDe = StatsBombAnalysis.vaepReading(null, null, false, true);
        assertFalse(vaepDe, vaepDe.contains("does not prove"));
        assertTrue(vaepDe, vaepDe.contains("beweist"));
        assertTrue(StatsBombAnalysis.vaepReading(null, null, false)
                .contains("does not prove"));
    }

    @Test
    public void emptyAndNullInputsStaySafe() {
        assertTrue(StatsBombAnalysis.progressivePasses(null, "France").isEmpty());
        assertTrue(StatsBombAnalysis.carries(null, "France").isEmpty());
        // K16: a null team degrades to empty instead of NPE-ing on team.equals(e.team)
        // (StatsBombScenarios calls carries() outside its null-team guard).
        assertTrue(StatsBombAnalysis.carries(events(), null).isEmpty());
        assertTrue(StatsBombAnalysis.xgContext(events(), null).isEmpty());
        assertTrue(StatsBombAnalysis.pressingTriggers(null, "France").isEmpty());
        assertTrue(StatsBombAnalysis.xgContext(null, "France").isEmpty());
        assertTrue(StatsBombAnalysis.passNetwork(null, "France").edges.isEmpty());
        assertTrue(StatsBombAnalysis.teamXgReading(null, "France").contains("no shots"));
    }
}
