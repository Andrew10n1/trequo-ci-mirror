package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Audit item 3 (10 Dec 2026): Expected Threat fitted on imported StatsBomb
 * events. Written, not run: no compile / test / device / CI is possible in
 * this environment.
 *
 * The fit fixture is built by hand (105 located actions: 90 completed
 * passes moving the ball forward, 5 incomplete passes, 10 shots with real
 * xG) — synthetic test data for the model, never presented as a real match.
 * The thin-data case reuses the 28-event StatsBombAnalysisTest fixture.
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ExpectedThreatTest {

    static StatsBombStore.Event pass(String player, String team, double x, double y,
                                     double endX, double endY, String outcome, int minute) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Pass";
        e.team = team;
        e.player = player;
        e.x = x;
        e.y = y;
        e.endX = endX;
        e.endY = endY;
        e.outcome = outcome;
        e.minute = minute;
        e.second = 0;
        e.period = 1;
        return e;
    }

    static StatsBombStore.Event shot(String player, String team, double x, double y,
                                     double xg, String outcome, int minute) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Shot";
        e.team = team;
        e.player = player;
        e.x = x;
        e.y = y;
        e.endX = 120.0;
        e.endY = 40.0;
        e.outcome = outcome;
        e.xg = xg;
        e.minute = minute;
        e.second = 0;
        e.period = 1;
        return e;
    }

    /**
     * 193 located actions with a real threat gradient. Every zone starts
     * passes — two per zone, one forward a zone and one sideways — so value
     * propagates from the shot zones (last two columns) back through the
     * pitch instead of jumping flat; plus 2 incomplete passes and 12 shots
     * with real xG. That is how a real match's ~900 passes cover the pitch.
     */
    static List<StatsBombStore.Event> fitEvents() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        int minute = 1;
        for (int col = 0; col <= 10; col++) {
            for (int row = 0; row < 8; row++) {
                double x = col * 10.0 + 5.0;
                double y = row * 10.0 + 5.0;
                events.add(pass("Playmaker", "France", x, y,
                        Math.min(115.0, x + 10.0), y, "", minute++));
                events.add(pass("Playmaker", "France", x, y,
                        x, Math.min(75.0, y + 10.0), "", minute++));
            }
        }
        for (int i = 0; i < 2; i++) {
            events.add(pass("Playmaker", "France",
                    60.0, 40.0, 70.0, 40.0, "Incomplete", 80 + i));
        }
        for (int i = 0; i < 12; i++) {
            events.add(shot("Striker", "France",
                    105 + (i % 2) * 10.0, 30 + (i % 3) * 10.0, 0.08 + 0.02 * i, "Saved", 20 + i));
        }
        // D-07 pooled-scale fixture: 30 copies = 5700 actions, 360 xG shots.
        List<StatsBombStore.Event> pooled = new ArrayList<>();
        for (int i = 0; i < 30; i++) pooled.addAll(events);
        return pooled;
    }

    private static List<StatsBombStore.Event> thinEvents() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    // ---- Fit ----

    @Test
    public void fitNeedsEnoughActions() {
        ExpectedThreat.Fit thin = ExpectedThreat.fit(thinEvents());
        assertFalse(thin.available);
        assertTrue(thin.unavailableReason.contains("xT not fitted"));
        assertTrue(thin.unavailableReason.contains("pooled across imported matches"));

        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        assertTrue(fit.available);
        assertEquals(5700, fit.fitActions);
        assertEquals(360, fit.fitShots);
        assertTrue(fit.maxValue() > 0.0);
    }

    @Test
    public void attackingZonesAreWorthMoreThanDeepOnes() {
        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        assertTrue(fit.valueAt(105, 40) > 0.0);
        assertTrue(fit.valueAt(105, 40) > fit.valueAt(30, 40));
        assertEquals(0.0, fit.valueAt(-5, -5), 0.0);
    }

    @Test
    public void zoneOfClampsOntoThePitch() {
        assertEquals(0, ExpectedThreat.zoneOf(-5, -5));
        assertEquals(ExpectedThreat.ZONES - 1, ExpectedThreat.zoneOf(120, 80));
        assertEquals(0, ExpectedThreat.zoneOf(0, 0));
    }

    // ---- Values ----

    @Test
    public void forwardPassGainsThreatAndIncompletePassLosesIt() {
        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        StatsBombStore.Event forward = pass("Playmaker", "France",
                60, 40, 105, 40, "", 80);
        assertTrue(ExpectedThreat.valueOf(fit, forward) > 0.0);
        StatsBombStore.Event lost = pass("Playmaker", "France",
                105, 40, 115, 40, "Incomplete", 81);
        assertTrue(ExpectedThreat.valueOf(fit, lost) < 0.0);
        // A duel is not a possession-value action.
        StatsBombStore.Event duel = new StatsBombStore.Event();
        duel.type = "Duel";
        duel.team = "France";
        duel.player = "Playmaker";
        duel.x = 60.0;
        duel.y = 40.0;
        assertEquals(0.0, ExpectedThreat.valueOf(fit, duel), 0.0);
    }

    /**
     * A team's total xT is the sum of its players' xT — a team can genuinely
     * create negative xT (losing the ball in dangerous areas, shooting from
     * low-value spots), so the total is checked for additivity, not for
     * being positive. The gradient is asserted in
     * {@link #attackingZonesAreWorthMoreThanDeepOnes}.
     */
    @Test
    public void teamTotalIsTheSumOfPlayerTotals() {
        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        List<StatsBombStore.Event> events = fitEvents();
        List<ExpectedThreat.PlayerXt> players = ExpectedThreat.playerXt(fit, events, "France");
        assertFalse(players.isEmpty());
        double sum = 0.0;
        for (ExpectedThreat.PlayerXt p : players) sum += p.xt;
        assertEquals(ExpectedThreat.teamXt(fit, events, "France"), sum, 0.0001);
        assertTrue(Double.isFinite(ExpectedThreat.teamXt(fit, events, "France")));
        // Most valuable first.
        for (int i = 1; i < players.size(); i++) {
            assertTrue(players.get(i - 1).xt >= players.get(i).xt);
        }
        // Thin data: no value at all, never a made-up number.
        ExpectedThreat.Fit thin = ExpectedThreat.fit(thinEvents());
        assertEquals(0.0, ExpectedThreat.teamXt(thin, thinEvents(), "France"), 0.0);
        assertTrue(ExpectedThreat.playerXt(thin, thinEvents(), "France").isEmpty());
    }

    @Test
    public void topPassesAreCompletedForwardPassesMostValuableFirst() {
        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        List<ExpectedThreat.ValuedPass> top =
                ExpectedThreat.topPasses(fit, fitEvents(), "France", 3);
        assertEquals(3, top.size());
        assertTrue(top.get(0).value >= top.get(1).value);
        assertTrue(top.get(1).value >= top.get(2).value);
        assertTrue(top.get(0).value > 0.0);
        assertTrue(top.get(0).complete);
        assertTrue(ExpectedThreat.topPasses(fit, fitEvents(), "Croatia", 5).isEmpty());
    }

    // ---- Zone share (event share, not pitch control) ----

    @Test
    public void zoneShareSumsToOne() {
        List<ExpectedThreat.ZoneShare> share = ExpectedThreat.zoneShare(fitEvents(), "France");
        assertEquals(StatsBombStore.HEAT_COLS * StatsBombStore.HEAT_ROWS, share.size());
        double total = 0.0;
        for (ExpectedThreat.ZoneShare z : share) total += z.share;
        assertEquals(1.0, total, 0.001);
        assertTrue(ExpectedThreat.zoneShare(null, "France").get(0).share == 0.0);
    }

    // ---- Reading ----

    @Test
    public void readingStatesTheFitSize() {
        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        String reading = ExpectedThreat.reading(fit, fitEvents(), "France");
        assertTrue(reading.contains("in-sample"));
        assertTrue(ExpectedThreat.reading(ExpectedThreat.fit(thinEvents()),
                thinEvents(), "France").contains("xT not fitted"));
    }

    @Test
    public void germanReadingsCarryNoSilentEnglish() {
        ExpectedThreat.Fit thin = ExpectedThreat.fit(thinEvents());
        String deThin = ExpectedThreat.reading(thin, thinEvents(), "France", true);
        String expectedThin = "xT nicht angepasst: " + thin.fitActions
                + " verortete Aktionen (nötig 5000) und " + thin.fitShots
                + " Schüsse mit Anbieter-xG (nötig 200), über importierte "
                + "Spiele gepoolt. Ein Spiel ist In-Sample-Rauschen für 96 "
                + "Zonen; mehr StatsBomb-Spiele importieren. Bis dahin wird "
                + "keine xT-Zahl gezeigt.";
        assertEquals(expectedThin, deThin);
        assertEquals(expectedThin, thin.fitLabel(true));
        assertEquals("xT-Validierung nicht gezeigt: "
                        + ExpectedThreat.fitPooled(java.util.Collections.emptyList())
                                .unavailableReason(true),
                ExpectedThreat.validationReading(null, true));

        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        String de = ExpectedThreat.reading(fit, fitEvents(), "France", true);
        java.util.List<ExpectedThreat.PlayerXt> tops =
                ExpectedThreat.playerXt(fit, fitEvents(), "France");
        String deTotal = String.format(java.util.Locale.ROOT, "%.2f",
                ExpectedThreat.teamXt(fit, fitEvents(), "France"))
                .replace('.', ',');
        String expectedDe = (tops.isEmpty()
                ? "France erzeugte " + deTotal + " xT. " + fit.fitLabel(true)
                : "France erzeugte " + deTotal + " xT — am meisten von "
                        + tops.get(0).player + " ("
                        + String.format(java.util.Locale.ROOT, "%.2f",
                                tops.get(0).xt).replace('.', ',')
                        + "). " + fit.fitLabel(true))
                + ExpectedThreat.Fit.boundaryNote(true);
        assertEquals(expectedDe, de);
        assertEquals("Raster in-sample auf diesem einen Spiel angepasst ("
                        + fit.fitActions + " Aktionen, " + fit.fitShots
                        + " xG-Schüsse, geglättet) — beschreibend lesen, "
                        + "nicht über Spiele vergleichbar.",
                fit.fitLabel(true));
        // EN delegates stay byte-identical to the explicit-EN path.
        assertEquals(ExpectedThreat.reading(fit, fitEvents(), "France"),
                ExpectedThreat.reading(fit, fitEvents(), "France", false));
        assertEquals(fit.fitLabel(), fit.fitLabel(false));
    }

    @Test
    public void transferReadingPinsExternalEvidenceEnAndDe() {
        assertEquals(150, ExpectedThreat.XT_TRANSFER_MATCHES);
        assertEquals(281691, ExpectedThreat.XT_TRANSFER_ACTIONS);
        assertTrue(ExpectedThreat.XT_TRANSFER_AUC_MIN > 0.5);
        String en = ExpectedThreat.transferReading(false);
        for (String marker : new String[] {"AUC 0.730-0.748", "150 unseen matches",
                "281691 actions", "not a calibrated goal probability", "Youth/D-Jugend"}) {
            assertTrue(marker, en.contains(marker));
        }
        String de = ExpectedThreat.transferReading(true);
        for (String marker : new String[] {"AUC 0,730-0,748", "150 ungesehenen Spielen",
                "281691 Aktionen", "keine kalibrierte Torwahrscheinlichkeit", "Jugend/D-Jugend"}) {
            assertTrue(marker, de.contains(marker));
        }
        assertFalse(de.contains("unseen" + " matches"));
    }

    @Test
    public void goalLineAndTouchlineTakeEdgeZoneValueNeverZero() {
        // onPitch admits x=120/y=80 and zoneOf maps them to the edge
        // zone; valueAt must agree, or a pass to the goal line prices
        // as losing all threat and a shot there gains its full xG.
        ExpectedThreat.Fit fit = ExpectedThreat.fit(fitEvents());
        assertTrue(fit.available);
        assertEquals(fit.valueAt(119.9, 40), fit.valueAt(120, 40), 0.0);
        assertTrue(fit.valueAt(120, 40) > 0.0);
        assertEquals(fit.valueAt(105, 79.9), fit.valueAt(105, 80), 0.0);
        assertEquals(fit.valueAt(119.9, 79.9), fit.valueAt(120, 80), 0.0);
        // Just past the line, and non-finite points, stay unvalued:
        // NaN is unknown, never silently zone 0.
        assertEquals(0.0, fit.valueAt(120.01, 40), 0.0);
        assertEquals(0.0, fit.valueAt(105, 80.01), 0.0);
        assertEquals(0.0, fit.valueAt(Double.NaN, 40), 0.0);
        assertEquals(0.0, fit.valueAt(105, Double.NaN), 0.0);
        assertEquals(0.0, fit.valueAt(Double.POSITIVE_INFINITY, 40), 0.0);
        // Event level: a completed pass ending on the goal line gains
        // the edge-zone value over its start, an incomplete pass from
        // the goal line loses that value, a shot there is xG minus it.
        StatsBombStore.Event toLine = pass("Playmaker", "France",
                60, 40, 120, 40, "", 95);
        assertTrue(ExpectedThreat.isValued(fit, toLine));
        assertEquals(fit.valueAt(120, 40) - fit.valueAt(60, 40),
                ExpectedThreat.valueOf(fit, toLine), 1e-12);
        assertTrue(ExpectedThreat.valueOf(fit, toLine) > 0.0);
        StatsBombStore.Event lostOnLine = pass("Playmaker", "France",
                120, 40, 115, 40, "Incomplete", 96);
        assertEquals(-fit.valueAt(120, 40),
                ExpectedThreat.valueOf(fit, lostOnLine), 1e-12);
        StatsBombStore.Event shotOnLine = shot("Striker", "France",
                120, 40, 0.9, "Goal", 97);
        assertEquals(0.9 - fit.valueAt(120, 40),
                ExpectedThreat.valueOf(fit, shotOnLine), 1e-12);
        // The rule is stated where the total is read, EN+DE.
        assertTrue(ExpectedThreat.reading(fit, fitEvents(), "France")
                .contains("Goal-line/touchline points (x=120 or y=80)"));
        assertTrue(ExpectedThreat.reading(fit, fitEvents(), "France", true)
                .contains("Tor-/Seitenlinie (x=120 oder y=80)"));
    }

    @Test
    public void offPitchEventsNeverFitOrValue() {
        // Off-pitch events must not count toward the fit floors or be
        // clamped into an edge zone: fit counts equal the clean pool.
        List<StatsBombStore.Event> clean = fitEvents();
        List<StatsBombStore.Event> dirty = fitEvents();
        dirty.add(pass("Playmaker", "France", 200, -10, 110, 40, "", 90));
        dirty.add(pass("Playmaker", "France", 60, 40, 130, 40, "", 91));
        dirty.add(shot("Striker", "France", -5, 40, 0.9, "Goal", 92));
        ExpectedThreat.Fit cleanFit = ExpectedThreat.fit(clean);
        ExpectedThreat.Fit dirtyFit = ExpectedThreat.fit(dirty);
        assertTrue(cleanFit.available);
        assertTrue(dirtyFit.available);
        assertEquals(cleanFit.fitActions, dirtyFit.fitActions);
        assertEquals(cleanFit.fitShots, dirtyFit.fitShots);
        assertEquals(ExpectedThreat.teamXt(cleanFit, clean, "France"),
                ExpectedThreat.teamXt(dirtyFit, dirty, "France"), 1e-12);
        assertFalse(ExpectedThreat.isValued(dirtyFit,
                pass("P", "France", 200, -10, 110, 40, "", 93)));
        assertFalse(ExpectedThreat.isValued(dirtyFit,
                pass("P", "France", 60, 40, 130, 40, "", 94)));
        for (ExpectedThreat.ValuedPass v
                : ExpectedThreat.topPasses(dirtyFit, dirty, "France", 5)) {
            assertTrue(VaepModel.onPitch(v.startX, v.startY));
            assertTrue(VaepModel.onPitch(v.endX, v.endY));
        }
        double share = 0;
        for (ExpectedThreat.ZoneShare z
                : ExpectedThreat.zoneShare(dirty, "France")) {
            share += z.share;
        }
        assertEquals(1.0, share, 1e-9);
    }

}
