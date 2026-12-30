package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 — Data Depth (P3-5, rungs 1–3): provider counts, team xG, PPDA and
 * field tilt, computed from the stored stream.
 *
 * <p>Every number here was read off the bundled France v Croatia 2018 final
 * sample (match 8658, 78 events) as parsed by {@link StatsBombStore}: France
 * 8 shots / 11 passes (9 completed) / 3 shot-goals / 1.098 xG; Croatia 15 /
 * 19 (17 completed) / 2 / 1.480. PPDA (correct per-team frames, audit
 * D-01): France pressing 9.0 (18 Croatia passes starting in Croatia's own
 * defensive 60%, x &lt;= 72 in Croatia's frame / 2 France defensive actions
 * at x &gt;= 48 in France's frame), Croatia pressing 3.667 (11 / 3) — both
 * unreadable, under the 5-action floor. Field tilt is
 * undefined on the sample: neither team has a final-third pass in the file.
 * Goals are shot-goals only: the Mandzukic own goal is invisible to the
 * shot stream, so France's 3 here is not the match's 4.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StatsBombAnalysisDepthTest {

    /** Candidate locations for the bundled sample, in the order tried. */
    static final String[] SAMPLE_PATHS = {
        "sample-france-croatia-2018-final.json",
        "src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        "android/app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        "harness-app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
    };

    /** The bundled sample, parsed once with the real parser. Fails loudly when missing. */
    static List<StatsBombStore.Event> sampleEvents() throws Exception {
        File found = null;
        List<String> tried = new ArrayList<>();
        for (String p : SAMPLE_PATHS) {
            tried.add(p);
            File f = new File(p);
            if (f.isFile()) { found = f; break; }
        }
        if (found == null) {
            File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
            for (int up = 0; up < 6 && found == null; up++) {
                File f = new File(dir, SAMPLE_PATHS[0]);
                tried.add(f.getPath());
                if (f.isFile()) found = f;
                dir = dir.getParentFile();
                if (dir == null) break;
            }
        }
        assertNotNull("Bundled sample not found. Tried: " + tried, found);
        String json = new String(Files.readAllBytes(found.toPath()), StandardCharsets.UTF_8);
        StatsBombStore.Match m = StatsBombStore.parseMatch(json);
        assertNotNull("Bundled sample did not parse", m);
        assertEquals(8658L, m.id);
        return m.events;
    }

    @Test
    public void providerCountsMatchTheVerifiedSample() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        StatsBombAnalysis.TeamCounts france = StatsBombAnalysis.providerCounts(events, "France");
        assertEquals(8, france.shots);
        assertEquals(11, france.passes);
        assertEquals(9, france.completePasses);
        assertEquals(3, france.goals); // shot-goals only: the own goal is invisible
        assertEquals(1.098, france.xg, 0.001);
        StatsBombAnalysis.TeamCounts croatia = StatsBombAnalysis.providerCounts(events, "Croatia");
        assertEquals(15, croatia.shots);
        assertEquals(19, croatia.passes);
        assertEquals(17, croatia.completePasses);
        assertEquals(2, croatia.goals);
        assertEquals(1.480, croatia.xg, 0.001);
        // The two teams' shots and xG sum to the sample totals.
        assertEquals(23, france.shots + croatia.shots);
        assertEquals(2.578, france.xg + croatia.xg, 0.001);
        // The reading names the file, the counts and the provenance.
        assertTrue(france.reading().contains("France"));
        assertTrue(france.reading().contains("8 shots"));
        assertTrue(france.reading().contains("Provider counts"));
        assertTrue(france.reading().contains("in this file"));
    }

    @Test
    public void teamXgIsTheProviderTotal() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals(1.098, StatsBombAnalysis.teamXg(events, "France"), 0.001);
        assertEquals(1.480, StatsBombAnalysis.teamXg(events, "Croatia"), 0.001);
        assertEquals(0.0, StatsBombAnalysis.teamXg(events, "Spain"), 0.0);
        assertEquals(0.0, StatsBombAnalysis.teamXg(null, "France"), 0.0);
        assertEquals(0.0, StatsBombAnalysis.teamXg(events, null), 0.0);
    }

    @Test
    public void ppdaOnTheSampleIsNotReadable() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        StatsBombAnalysis.Ppda france = StatsBombAnalysis.ppda(events, "France");
        assertEquals(18, france.opponentPasses);
        assertEquals(2, france.defensiveActions);
        assertEquals(9.0, france.value, 0.001);
        assertFalse(france.readable); // under the 5-action floor
        assertTrue(france.reading().contains("9.0"));
        assertTrue(france.reading().contains("too few"));
        assertTrue(france.reading().contains("Trequo-computed"));
        StatsBombAnalysis.Ppda croatia = StatsBombAnalysis.ppda(events, "Croatia");
        assertEquals(11, croatia.opponentPasses);
        assertEquals(3, croatia.defensiveActions);
        assertEquals(11.0 / 3, croatia.value, 0.001);
        assertFalse(croatia.readable);
        // A team with no defensive action in the final 60% has no PPDA.
        StatsBombAnalysis.Ppda none = StatsBombAnalysis.ppda(new ArrayList<>(), "France");
        assertEquals(0, none.opponentPasses);
        assertEquals(0, none.defensiveActions);
        assertEquals(-1.0, none.value, 0.0);
        assertFalse(none.readable);
        assertTrue(none.reading().contains("no PPDA"));
        assertEquals(-1.0, StatsBombAnalysis.ppda(null, "France").value, 0.0);
    }

    @Test
    public void fieldTiltIsUndefinedOnTheSample() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        StatsBombAnalysis.FieldTilt france = StatsBombAnalysis.fieldTilt(events, "France");
        assertEquals(0, france.teamFinalThirdPasses);
        assertEquals(0, france.opponentFinalThirdPasses);
        assertEquals(-1.0, france.tilt, 0.0);
        assertFalse(france.defined);
        assertTrue(france.reading().contains("no tilt"));
        StatsBombAnalysis.FieldTilt croatia = StatsBombAnalysis.fieldTilt(events, "Croatia");
        assertFalse(croatia.defined);
        // A synthetic stream with final-third passes tilts toward the team that has them.
        List<StatsBombStore.Event> synthetic = new ArrayList<>();
        synthetic.add(passAt("France", 90.0));
        synthetic.add(passAt("France", 85.0));
        synthetic.add(passAt("Croatia", 95.0));
        StatsBombAnalysis.FieldTilt tilt = StatsBombAnalysis.fieldTilt(synthetic, "France");
        assertTrue(tilt.defined);
        assertEquals(2, tilt.teamFinalThirdPasses);
        assertEquals(1, tilt.opponentFinalThirdPasses);
        assertEquals(2.0 / 3, tilt.tilt, 0.001);
        assertTrue(tilt.reading().contains("67%"));
        // A pass at x = 79 is not a final-third pass; x = 80 is.
        List<StatsBombStore.Event> edge = new ArrayList<>();
        edge.add(passAt("France", 79.9));
        assertFalse(StatsBombAnalysis.fieldTilt(edge, "France").defined);
        edge.add(passAt("France", 80.0));
        assertTrue(StatsBombAnalysis.fieldTilt(edge, "France").defined);
        assertEquals(-1.0, StatsBombAnalysis.fieldTilt(null, "France").tilt, 0.0);
    }

    @Test
    public void ppdaCountsOnlyTheFinalSixtyPercent() {
        // Known-answer frame test (audit D-01): StatsBomb orients each
        // event from the acting team's attacking direction, so the same
        // physical zone is x >= 48 for France's defensive actions and
        // x <= 72 for Croatia's passes. A Croatia pass at x=100 (near
        // France's goal, the old mirror-image zone) must NOT count; a
        // Croatia pass at x=10 (deep in Croatia's own third) MUST count.
        List<StatsBombStore.Event> events = new ArrayList<>();
        // Fifteen defensive actions make the press readable (D-26).
        for (int i = 0; i < 15; i++) events.add(defensiveAt("France", 50.0));
        // One defensive action before x = 48 does not count.
        events.add(defensiveAt("France", 47.9));
        // Ten opponent passes in their defensive 60% (x <= 72), incl. deep.
        for (int i = 0; i < 9; i++) events.add(passAt("Croatia", 60.0));
        events.add(passAt("Croatia", 10.0));
        // Boundary counts; beyond it (opponent final third) does not.
        events.add(passAt("Croatia", 72.0));
        events.add(passAt("Croatia", 100.0));
        StatsBombAnalysis.Ppda ppda = StatsBombAnalysis.ppda(events, "France");
        assertEquals(11, ppda.opponentPasses);
        assertEquals(15, ppda.defensiveActions);
        assertEquals(11.0 / 15, ppda.value, 0.001);
        assertTrue(ppda.readable);
        assertTrue(ppda.reading().contains("0.7"));
        assertFalse(ppda.reading().contains("too few"));
    }

    @Test
    public void emptyAndNullStreamsDegradeToEmpty() {
        StatsBombAnalysis.TeamCounts counts = StatsBombAnalysis.providerCounts(null, "France");
        assertEquals(0, counts.shots);
        assertEquals(0, counts.passes);
        assertEquals(0, counts.goals);
        assertEquals(0.0, counts.xg, 0.0);
        StatsBombAnalysis.TeamCounts unknown = StatsBombAnalysis.providerCounts(new ArrayList<>(), null);
        assertEquals("", unknown.team);
        assertEquals(0, unknown.shots);
    }


    private static StatsBombStore.Event shot(String team, Double xg, String pattern) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Shot"; e.team = team; e.xg = xg; e.playPattern = pattern;
        return e;
    }

    @Test public void scoreStateXgExcludesUnknownInsteadOfZeroingIt() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shot("A", 0.40, "Regular Play"));
        events.add(shot("A", null, "Regular Play"));
        events.add(shot("A", Double.NaN, "Regular Play"));
        events.add(shot("A", 1.70, "Regular Play"));
        String en = StatsBombAnalysis.scoreStateXgReading(events, "A");
        assertTrue(en, en.contains("drawing 0.40 (4)"));
        assertTrue(en, en.contains("xG covers 1 of 4 shots"));
        assertTrue(en, en.contains("never counted as 0"));
        assertTrue(en, en.contains("lower bound, not a comparable total"));
        String de = StatsBombAnalysis.scoreStateXgReading(events, "A", true);
        assertTrue(de, de.contains("unentschieden 0,40 (4)"));
        assertTrue(de, de.contains("nie als 0 gezählt"));
        assertFalse(de, de.contains("never counted"));
    }

    @Test public void setPieceXgExcludesUnknownInsteadOfZeroingIt() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shot("A", 0.25, "From Corner"));
        events.add(shot("A", null, "From Corner"));
        events.add(shot("A", -0.20, "From Corner"));
        List<StatsBombAnalysis.SetPieceGroup> groups =
                StatsBombAnalysis.setPieceGroups(events, "A");
        assertEquals(1, groups.size());
        assertEquals(0.25, groups.get(0).xg, 0.0001);
        assertEquals(2, groups.get(0).xgUnknownShots);
        String en = groups.get(0).reading();
        assertTrue(en, en.contains("0.25 xG"));
        assertTrue(en, en.contains("xG covers 1 of 3 shots"));
        String de = groups.get(0).reading(true);
        assertTrue(de, de.contains("0,25 xG"));
        assertTrue(de, de.contains("nie als 0 gezählt"));
        assertFalse(de, de.contains("never counted"));
    }

    @Test public void adjustedRatesGermanKeepsRefusalsAndCaveat() {
        String de = StatsBombAnalysis.adjustedRatesReading(new ArrayList<>(), "A", true);
        assertTrue(de, de.contains("bereinigt (roh daneben)"));
        assertTrue(de, de.contains("pro-100 verweigert"));
        assertTrue(de, de.contains("nicht um Gegnerstärke bereinigt"));
        assertFalse(de, de.contains("Not opponent-strength"));
    }

    @Test public void countsReadingGermanAndAllUnknownXgNeverZero() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shot("A", null, "Regular Play"));
        events.add(shot("A", Double.NaN, "Regular Play"));
        events.add(passAt("A", 50.0));
        StatsBombAnalysis.TeamCounts counts = StatsBombAnalysis.providerCounts(events, "A");
        String en = counts.reading();
        assertTrue(en, en.contains("xG unknown"));
        assertFalse(en, en.contains("0.00 xG"));
        assertTrue(en, en.contains("xG covers 0 of 2 shots"));
        assertTrue(en, en.contains("Pass completion in this file"));
        String de = counts.reading(true);
        assertTrue(de, de.contains("xG unbekannt"));
        assertFalse(de, de.contains("0,00 xG"));
        assertTrue(de, de.contains("nie als 0 gezählt"));
        assertTrue(de, de.contains("Passquote in dieser Datei"));
        assertTrue(de, de.contains("vergleiche dein Handprotokoll"));
        assertFalse(de, de.contains("Provider counts"));
        assertFalse(de, de.contains("Pass completion"));
    }

    @Test public void ppdaReadingGermanKeepsCaveatsAndDecimalComma() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(defensiveAt("A", 50.0));
        events.add(defensiveAt("A", 60.0));
        for (int i = 0; i < 18; i++) events.add(passAt("B", 60.0));
        StatsBombAnalysis.Ppda ppda = StatsBombAnalysis.ppda(events, "A");
        String en = ppda.reading();
        assertTrue(en, en.contains("PPDA 9.0 (lower presses harder)"));
        assertTrue(en, en.contains("too few"));
        String de = ppda.reading(true);
        assertTrue(de, de.contains("PPDA 9,0 (niedriger presst härter)"));
        assertTrue(de, de.contains("kein Tracking"));
        assertTrue(de, de.contains("zu wenige"));
        assertTrue(de, de.contains("diesem PPDA (Nenner: Defensivaktionen)"));
        assertFalse(de, de.contains("lower presses"));
        assertFalse(de, de.contains("this PPDA"));
        String noneDe = StatsBombAnalysis.ppda(new ArrayList<>(), "A").reading(true);
        assertTrue(noneDe, noneDe.contains("kein PPDA zu lesen"));
    }

    @Test public void fieldTiltReadingGermanKeepsCaveats() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(passAt("A", 90.0));
        events.add(passAt("A", 85.0));
        events.add(passAt("B", 95.0));
        StatsBombAnalysis.FieldTilt tilt = StatsBombAnalysis.fieldTilt(events, "A");
        String en = tilt.reading();
        assertTrue(en, en.contains("field tilt 67%"));
        assertTrue(en, en.contains("Field-tilt share"));
        String de = tilt.reading(true);
        assertTrue(de, de.contains("Feldneigung 67 %"));
        assertTrue(de, de.contains("Anteil Feldneigung"));
        assertTrue(de, de.contains("Nur Passorte, kein Tracking"));
        assertFalse(de, de.contains("field tilt"));
        assertFalse(de, de.contains("Pass locations only"));
        String noneDe = StatsBombAnalysis.fieldTilt(new ArrayList<>(), "A").reading(true);
        assertTrue(noneDe, noneDe.contains("keine Feldneigung zu lesen"));
    }

    @Test public void xgHeadlineAllUnknownAndNoShotsNeverFakeZero() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shot("A", null, "Regular Play"));
        events.add(shot("A", Double.NaN, "Regular Play"));
        StatsBombAnalysis.TeamCounts unknown = StatsBombAnalysis.providerCounts(events, "A");
        assertEquals("xG unknown", StatsBombAnalysis.xgHeadline(unknown, false));
        assertEquals("xG unbekannt", StatsBombAnalysis.xgHeadline(unknown, true));
        StatsBombAnalysis.TeamCounts none =
                StatsBombAnalysis.providerCounts(new ArrayList<>(), "A");
        assertEquals("no shots", StatsBombAnalysis.xgHeadline(none, false));
        assertEquals("keine Schüsse", StatsBombAnalysis.xgHeadline(none, true));
        List<StatsBombStore.Event> known = new ArrayList<>();
        known.add(shot("A", 0.55, "Regular Play"));
        known.add(shot("A", 0.55, "Regular Play"));
        StatsBombAnalysis.TeamCounts counts = StatsBombAnalysis.providerCounts(known, "A");
        assertEquals("1.10 xG", StatsBombAnalysis.xgHeadline(counts, false));
        assertEquals("1,10 xG", StatsBombAnalysis.xgHeadline(counts, true));
    }

    @Test public void setPieceAllUnknownXgNeverZero() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shot("A", null, "From Corner"));
        events.add(shot("A", -0.20, "From Corner"));
        List<StatsBombAnalysis.SetPieceGroup> groups =
                StatsBombAnalysis.setPieceGroups(events, "A");
        assertEquals(1, groups.size());
        String en = groups.get(0).reading();
        assertTrue(en, en.contains("xG unknown"));
        assertFalse(en, en.contains("0.00 xG"));
        assertTrue(en, en.contains("xG covers 0 of 2 shots"));
        String de = groups.get(0).reading(true);
        assertTrue(de, de.contains("xG unbekannt"));
        assertFalse(de, de.contains("0,00 xG"));
        assertTrue(de, de.contains("nie als 0 gezählt"));
        assertFalse(de, de.contains("never counted"));
    }

    @Test public void networkAndCentralityGermanKeepLowerBoundCaveats() {
        List<StatsBombAnalysis.NetworkEdge> edges = new ArrayList<>();
        edges.add(new StatsBombAnalysis.NetworkEdge("A", 3, "B"));
        edges.add(new StatsBombAnalysis.NetworkEdge("A", 1, "C"));
        edges.add(new StatsBombAnalysis.NetworkEdge("A", 1, "D"));
        edges.add(new StatsBombAnalysis.NetworkEdge("B", 1, "C"));
        StatsBombAnalysis.PassNetwork net =
                new StatsBombAnalysis.PassNetwork(new ArrayList<>(), edges);
        String en = net.reading();
        assertTrue(en, en.contains("A → B 3 times — the most-used link."));
        assertTrue(en, en.contains("lower bound"));
        String de = net.reading(true);
        assertTrue(de, de.contains("A → B 3-mal — die meistgenutzte Verbindung."));
        assertTrue(de, de.contains("Danach:"));
        assertTrue(de, de.contains("Untergrenze"));
        assertFalse(de, de.contains("most-used"));
        String hubEn = net.centralityReading();
        assertTrue(hubEn, hubEn.contains("Traced hub: A in 3 distinct links of 4, 83.3"));
        assertTrue(hubEn, hubEn.contains("never 'players beaten'"));
        String hubDe = net.centralityReading(true);
        assertTrue(hubDe, hubDe.contains(
                "Nachverfolgter Knotenpunkt: A in 3 verschiedenen Verbindungen von 4, 83,3"));
        assertTrue(hubDe, hubDe.contains("nie 'überspielte Spieler'"));
        assertTrue(hubDe, hubDe.contains("Ursprungs-Bias"));
        assertFalse(hubDe, hubDe.contains("Traced hub"));
        assertFalse(hubDe, hubDe.contains("lower bound"));
        StatsBombAnalysis.PassNetwork empty = new StatsBombAnalysis.PassNetwork(
                new ArrayList<>(), new ArrayList<>());
        assertTrue(empty.reading(true).contains("Keine abgeschlossene Passverbindung"));
        assertEquals("", empty.centralityReading(true));
    }

    @Test public void per90LeaderGermanKeepsSearchedAndEstimateCaveats() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 9; i++) events.add(pressure("A", "P1", i * 10));
        for (int i = 0; i < 5; i++) events.add(pressure("A", "P2", 10 + i * 10));
        String en = StatsBombAnalysis.per90LeaderReading(events, "A");
        assertTrue(en, en.contains("A pressures: volume leader P1 (9)."));
        assertTrue(en, en.contains("Per-90 leader (all 2 players with >=30 minutes"
                + " searched, not only the top 5 by volume)"));
        assertTrue(en, en.contains("P2 pressures: 5 in ~40 estimated minutes"
                + " = 11.25 per 90 (event-span estimate, not lineup minutes)."));
        assertTrue(en, en.contains("A shots: none recorded, no per-90 ranking."));
        String de = StatsBombAnalysis.per90LeaderReading(events, "A", true);
        assertTrue(de, de.contains("A Pressingaktionen: Spitzenreiter gesamt P1 (9)."));
        assertTrue(de, de.contains("Pro-90-Spitzenreiter (alle 2 Spieler mit"
                + " mindestens 30 Minuten durchsucht, nicht nur die Top 5 nach Volumen)"));
        assertTrue(de, de.contains("P2 Pressingaktionen: 5 in ~40 geschätzten Minuten"
                + " = 11,25 pro 90 (Schätzung aus der Ereignisspanne,"
                + " keine Aufstellungsminuten)."));
        assertTrue(de, de.contains("A Schüsse: keine aufgezeichnet,"
                + " keine Pro-90-Rangliste."));
        assertTrue(de, de.contains("A progressive Pässe: keine aufgezeichnet"));
        assertFalse(de, de.contains("volume leader"));
        assertFalse(de, de.contains("estimated minutes"));
        assertFalse(de, de.contains("none recorded"));
        String refusedDe = StatsBombAnalysis.per90Reading("P1", "pressures", 9, 20.0,
                false, true);
        assertTrue(refusedDe, refusedDe.contains("pro 90 unter 30 Minuten verweigert"));
        assertTrue(refusedDe, refusedDe.contains("würde irreführen"));
        String emptyDe = StatsBombAnalysis.per90LeaderReading(new ArrayList<>(), "A", true);
        assertTrue(emptyDe, emptyDe.contains("keine Pressingaktionen aufgezeichnet"));
    }

    @Test public void opponentAdjustedGermanKeepsRefusalAndAssumedKCaveats() {
        StatsBombStore.Match match = matchOf("A", "B", shot("A", 0.55, "Regular Play"));
        List<StatsBombStore.Match> thin = new ArrayList<>();
        thin.add(match);
        String en = StatsBombAnalysis.opponentAdjustedXgReading(thin, match, "A");
        assertTrue(en, en.contains("A opponent-adjusted xG not shown: 0 other"
                + " imported matches for B (need 3). Raw xG 0.55 stays unadjusted"));
        String de = StatsBombAnalysis.opponentAdjustedXgReading(thin, match, "A", true);
        assertTrue(de, de.contains("A gegnerbereinigtes xG nicht gezeigt: 0 andere"
                + " importierte Spiele für B (mindestens 3 nötig). Rohes xG 0,55"
                + " bleibt unbereinigt"));
        assertFalse(de, de.contains("opponent-adjusted"));
        assertFalse(de, de.contains("stays unadjusted"));
        assertTrue(StatsBombAnalysis.opponentAdjustedXgReading(null, match, "A", true)
                .contains("kein importierter Pool"));
        List<StatsBombStore.Match> pool = new ArrayList<>();
        pool.add(match);
        for (int i = 0; i < 3; i++) {
            pool.add(matchOf("B", "C", shot("C", 0.90, "Regular Play")));
        }
        String adjustedEn = StatsBombAnalysis.opponentAdjustedXgReading(pool, match, "A");
        assertTrue(adjustedEn, adjustedEn.contains("A xG 0.55 raw, 0.37"
                + " opponent-adjusted (ASSUMED shrinkage k=3"));
        assertTrue(adjustedEn, adjustedEn.contains(
                "Descriptive prior, not a fitted strength model."));
        String adjustedDe = StatsBombAnalysis.opponentAdjustedXgReading(pool, match,
                "A", true);
        assertTrue(adjustedDe, adjustedDe.contains("A xG 0,55 roh, 0,37"
                + " gegnerbereinigt (ANGENOMMENE Schrumpfung k=3"));
        assertTrue(adjustedDe, adjustedDe.contains("B ließ 0,90 xG/Spiel in 3 anderen"
                + " importierten Spielen zu, Pool 0,45"));
        assertTrue(adjustedDe, adjustedDe.contains(
                "Deskriptiver Prior, kein gefittetes Stärkemodell."));
        assertFalse(adjustedDe, adjustedDe.contains("opponent-adjusted"));
        assertFalse(adjustedDe, adjustedDe.contains("Descriptive"));
    }

    @Test public void lineHeightGermanAndUnknownXExcludedAndCounted() {
        // 20 located actions at x=50 (x only, no y: line height needs x alone),
        // plus recorded actions with no x, NaN x and out-of-frame x.
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 20; i++) events.add(defensiveAt("A", 50.0));
        StatsBombStore.Event noX = defensiveAt("A", 50.0); noX.x = null; events.add(noX);
        events.add(defensiveAt("A", Double.NaN));
        events.add(defensiveAt("A", 999.0));
        events.add(defensiveAt("B", 10.0));
        StatsBombAnalysis.LineHeight line = StatsBombAnalysis.defensiveLineHeight(events, "A");
        assertEquals(20, line.count);
        assertEquals(23, line.recorded);
        assertEquals(3, line.excluded);
        assertEquals(50.0, line.meanX, 0.001);
        assertEquals(50.0, line.highestX, 0.001);
        String en = line.reading();
        assertTrue(en, en.contains("A defended in the middle third"));
        assertTrue(en, en.contains("Figures cover 20 of 23 recorded defensive actions; 3"
                + " without a usable x were excluded, never assigned a place."));
        String de = line.reading(true);
        assertTrue(de, de.contains("A verteidigte im mittleren Drittel"));
        assertTrue(de, de.contains("20 Defensivaktionen lagen im Schnitt 50 Yards"
                + " vor dem eigenen Tor (höchste 50)"));
        assertTrue(de, de.contains("diese Linienhöhen-Lesung"));
        assertTrue(de, de.contains("Die Zahlen decken 20 von 23 aufgezeichneten"
                + " Defensivaktionen ab; 3 ohne brauchbares x wurden ausgeschlossen"));
        assertTrue(de, de.contains("nicht die getrackte Position der Abwehrlinie"));
        assertFalse(de, de.contains("defended"));
        assertFalse(de, de.contains("Event locations only"));
        // Full coverage: no coverage sentence, EN wording unchanged.
        List<StatsBombStore.Event> clean = new ArrayList<>();
        for (int i = 0; i < 15; i++) clean.add(defensiveAt("A", 30.0));
        String cleanEn = StatsBombAnalysis.defensiveLineHeight(clean, "A").reading();
        assertTrue(cleanEn, cleanEn.contains("A defended deep — 15 defensive actions"
                + " averaged 30 yards from their own goal (highest 30)."));
        assertFalse(cleanEn, cleanEn.contains("Figures cover"));
        // Thin + excluded: stated in both languages, never as zero recorded.
        List<StatsBombStore.Event> thin = new ArrayList<>();
        thin.add(defensiveAt("A", 30.0));
        StatsBombStore.Event thinNoX = defensiveAt("A", 30.0); thinNoX.x = null;
        thin.add(thinNoX);
        StatsBombAnalysis.LineHeight thinLine =
                StatsBombAnalysis.defensiveLineHeight(thin, "A");
        assertTrue(thinLine.reading().contains("has only 1 defensive action"
                + " with a usable x in this file — too few"));
        assertTrue(thinLine.reading().contains("Figures cover 1 of 2"));
        assertTrue(thinLine.reading(true).contains("nur 1 Defensivaktion"
                + " mit brauchbarem x — zu wenige"));
        assertTrue(thinLine.reading(true).contains("Die Zahlen decken 1 von 2"));
        // Unknown team / null inputs degrade to the thin reading, not a fake line.
        assertEquals(0, StatsBombAnalysis.defensiveLineHeight(events, null).count);
        assertTrue(StatsBombAnalysis.defensiveLineHeight(null, "A").reading(true)
                .contains("zu wenige"));
    }

    /** A Pressure event by {@code player} of {@code team} at {@code minute}. */
    private static StatsBombStore.Event pressure(String team, String player, int minute) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Pressure"; e.team = team; e.player = player; e.minute = minute;
        return e;
    }

    /** A stored match with one event, for opponent-adjustment pools. */
    private static StatsBombStore.Match matchOf(String home, String away,
                                                StatsBombStore.Event event) {
        StatsBombStore.Match match = new StatsBombStore.Match();
        match.homeTeam = home;
        match.awayTeam = away;
        match.events.add(event);
        return match;
    }

    /** A completed pass by {@code team} starting at x. */
    private static StatsBombStore.Event passAt(String team, double x) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Pass";
        e.team = team;
        e.x = x;
        e.outcome = "Complete";
        return e;
    }

    /** A defensive action (Ball Recovery) by {@code team} at x. */
    private static StatsBombStore.Event defensiveAt(String team, double x) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Ball Recovery";
        e.team = team;
        e.x = x;
        return e;
    }
}
