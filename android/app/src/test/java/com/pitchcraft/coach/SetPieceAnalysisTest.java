package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Lane M3 set-piece depth + guided loop, hand-computed fixtures.
 *
 * <p>Fixture (team A vs B, all period 1):
 * <ol>
 *   <li>10:00 A corner, right foot, recorded Inswinging, (120,2) -&gt; (114,34)
 *       near post; 10:03 A Shot (From Corner, xG 0.20, Goal) = attacking
 *       first contact, linked shot.</li>
 *   <li>20:00 A corner, left foot, no technique, (120,78) -&gt; (115,34):
 *       left foot from the right side infers inswinging; end y 34 is the far
 *       side from a right-side corner = far post; 20:04 B Clearance =
 *       defending first contact.</li>
 *   <li>30:00 A free kick, right foot, (100,20) -&gt; (106,40) penalty spot;
 *       right foot from left infers inswinging; 30:05 A Ball Receipt* =
 *       attacking; 30:10 A Shot (From Free Kick, xG 0.10, Saved) linked.</li>
 *   <li>40:00 A corner, right foot, (120,2) -&gt; (99,40) edge of the box;
 *       next event 40:40 (outside 15s) = first contact unknown.</li>
 *   <li>50:00 B corner, left foot, (120,78) -&gt; (114,46) near post for B;
 *       50:03 B Shot (From Corner, xG 0.30, Saved).</li>
 * </ol>
 * So A: 4 deliveries (3 corners, 1 FK), contact known 3, attacking first 2,
 * modal zone tie near/far/penalty/edge at 1 each -&gt; near post wins the
 * deterministic order. Threat A: shots for 2, xG 0.30, goals 1; against 1,
 * xG 0.30, goals 0. Clusters A: four groups of 1, all thin.
 * Worked example = delivery 1; mission = delivery 2 (far post, defending);
 * stage-2 mission = delivery 3 (penalty spot, attacking).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SetPieceAnalysisTest {

    private static StatsBombStore.Event ev(String type, String team, String player,
                                          int minute, int second, double x, double y) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = player;
        e.period = 1;
        e.minute = minute;
        e.second = second;
        e.x = x;
        e.y = y;
        return e;
    }

    private static StatsBombStore.Event delivery(String passType, String team,
                                                 String player, int minute,
                                                 double x, double y,
                                                 double endX, double endY,
                                                 String foot, String technique) {
        StatsBombStore.Event e = ev("Pass", team, player, minute, 0, x, y);
        e.endX = endX;
        e.endY = endY;
        e.passType = passType;
        e.passBodyPart = foot;
        e.passTechnique = technique;
        e.playPattern = "Corner".equals(passType) ? "From Corner" : "From Free Kick";
        return e;
    }

    private static StatsBombStore.Event shot(String team, String player, int minute,
                                             int second, String pattern, double xg,
                                             String outcome) {
        StatsBombStore.Event e = ev("Shot", team, player, minute, second, 114, 38);
        e.playPattern = pattern;
        e.xg = xg;
        e.outcome = outcome;
        return e;
    }

    private static List<StatsBombStore.Event> fixture() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(delivery("Corner", "A", "Taker One", 10, 120, 2, 114, 34,
                "Right Foot", "Inswinging"));
        events.add(shot("A", "Striker", 10, 3, "From Corner", 0.20, "Goal"));
        events.add(delivery("Corner", "A", "Taker Two", 20, 120, 78, 115, 34,
                "Left Foot", ""));
        StatsBombStore.Event clearance = ev("Clearance", "B", "Centre Back", 20, 4, 115, 34);
        clearance.playPattern = "From Corner";
        events.add(clearance);
        events.add(delivery("Free Kick", "A", "Taker One", 30, 100, 20, 106, 40,
                "Right Foot", ""));
        StatsBombStore.Event receipt = ev("Ball Receipt*", "A", "Midfielder", 30, 5, 106, 40);
        receipt.playPattern = "From Free Kick";
        events.add(receipt);
        events.add(shot("A", "Midfielder", 30, 10, "From Free Kick", 0.10, "Saved"));
        events.add(delivery("Corner", "A", "Taker One", 40, 120, 2, 99, 40,
                "Right Foot", ""));
        events.add(ev("Pass", "B", "Keeper", 40, 40, 10, 40));
        events.add(delivery("Corner", "B", "B Taker", 50, 120, 78, 114, 46,
                "Left Foot", "Outswinging"));
        events.add(shot("B", "B Striker", 50, 3, "From Corner", 0.30, "Saved"));
        return events;
    }

    @Test
    public void deliveriesZonesSwingAndFirstContact() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(fixture(), "A");
        assertEquals(4, r.deliveries.size());
        assertEquals(3, r.corners());
        assertEquals(1, r.freeKicks());
        assertEquals(1, r.against.size());
        assertFalse(r.passTypeMissing);

        SetPieceAnalysis.Delivery d1 = r.deliveries.get(0);
        assertEquals(SetPieceAnalysis.ZONE_NEAR, d1.zone);
        assertEquals("inswinging", d1.swing);
        assertFalse(d1.swingInferred);
        assertEquals("attacking", d1.firstContact);
        assertEquals(1, d1.linkedShots);
        assertEquals(0.20, d1.linkedXg, 1e-9);
        assertEquals(1, d1.linkedGoals);

        SetPieceAnalysis.Delivery d2 = r.deliveries.get(1);
        assertEquals(SetPieceAnalysis.ZONE_FAR, d2.zone);
        assertEquals("inswinging", d2.swing);
        assertTrue(d2.swingInferred);
        assertEquals("defending", d2.firstContact);
        assertEquals("Centre Back", d2.firstContactPlayer);

        SetPieceAnalysis.Delivery d3 = r.deliveries.get(2);
        assertEquals(SetPieceAnalysis.ZONE_PENALTY_SPOT, d3.zone);
        assertEquals("inswinging", d3.swing);
        assertTrue(d3.swingInferred);
        assertEquals("attacking", d3.firstContact);
        assertEquals(1, d3.linkedShots);
        assertEquals(0.10, d3.linkedXg, 1e-9);

        SetPieceAnalysis.Delivery d4 = r.deliveries.get(3);
        assertEquals(SetPieceAnalysis.ZONE_EDGE, d4.zone);
        assertEquals("unknown", d4.firstContact);
        assertFalse(d4.contactKnown());

        assertEquals(3, r.contactKnown());
        assertEquals(2, r.attackingFirst());
        assertEquals(SetPieceAnalysis.ZONE_NEAR, r.modalZone());
        assertTrue(r.reading().contains("Attacking first contact 2 of 3"));
    }

    @Test
    public void threatForAgainstAndOutcomes() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(fixture(), "A");
        assertEquals(2, r.threat.shotsFor);
        assertEquals(0.30, r.threat.xgFor, 1e-9);
        assertEquals(1, r.threat.goalsFor);
        assertEquals(1, r.threat.shotsAgainst);
        assertEquals(0.30, r.threat.xgAgainst, 1e-9);
        assertEquals(0, r.threat.goalsAgainst);
        assertEquals(Integer.valueOf(1), r.threat.outcomesFor.get("Goal"));
        assertEquals(Integer.valueOf(1), r.threat.outcomesFor.get("Saved"));
        assertTrue(r.threat.reading("A").contains("Phase shots"));
    }

    @Test
    public void clustersAreHonestAndThin() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(fixture(), "A");
        assertEquals(4, r.clusters.size());
        for (SetPieceAnalysis.Cluster c : r.clusters) {
            assertEquals(1, c.deliveries);
            assertTrue(c.thin());
            assertTrue(c.reading().contains("too thin"));
        }
    }

    @Test
    public void zoneAndSwingRules() {
        assertEquals(SetPieceAnalysis.ZONE_SHORT,
                SetPieceAnalysis.zoneOf(2, 90.0, 40.0, ""));
        assertEquals(SetPieceAnalysis.ZONE_OUT,
                SetPieceAnalysis.zoneOf(2, 114.0, 34.0, "Out"));
        assertEquals(SetPieceAnalysis.ZONE_UNKNOWN,
                SetPieceAnalysis.zoneOf(2, null, null, ""));
        // Central free kick, right foot: swing unknown, never inferred.
        assertEquals("unknown", SetPieceAnalysis.swingOf(
                "", "right foot", 40.0, SetPieceAnalysis.KIND_FREE_KICK)[0]);
        // Unknown foot: unknown.
        assertEquals("unknown", SetPieceAnalysis.swingOf(
                "", "unknown foot", 2.0, SetPieceAnalysis.KIND_CORNER)[0]);
        // Right foot from the right side: outswinging, inferred.
        String[] swing = SetPieceAnalysis.swingOf(
                "", "right foot", 78.0, SetPieceAnalysis.KIND_CORNER);
        assertEquals("outswinging", swing[0]);
        assertEquals("inferred", swing[1]);
    }

    @Test
    public void missingPassTypeInfersCornerOnlyAndSaysSo() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        StatsBombStore.Event corner = ev("Pass", "A", "Taker", 5, 0, 120, 1);
        corner.endX = 114.0;
        corner.endY = 34.0;
        corner.playPattern = "From Corner";
        events.add(corner);
        StatsBombStore.Event phasePass = ev("Pass", "A", "Mid", 6, 0, 100, 20);
        phasePass.endX = 106.0;
        phasePass.endY = 40.0;
        phasePass.playPattern = "From Free Kick";
        events.add(phasePass);
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(events, "A");
        assertTrue(r.passTypeMissing);
        assertEquals(1, r.deliveries.size());
        assertTrue(r.deliveries.get(0).inferredDelivery);
        assertEquals("unknown", r.deliveries.get(0).swing);

        SetPieceAnalysis.Report empty = SetPieceAnalysis.report(
                new ArrayList<StatsBombStore.Event>(), "A");
        assertTrue(empty.reading().contains("never invented")
                || empty.reading().contains("No corner"));
        assertNull(SetPieceAnalysis.mission(empty));
        assertEquals("", SetPieceAnalysis.workedExample(empty));
    }

    @Test
    public void guidedLoopWorkedExampleMissionAndGrading() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(fixture(), "A");
        String example = SetPieceAnalysis.workedExample(r);
        assertTrue(example.contains("Worked example"));
        assertTrue(example.contains("10'"));

        List<SetPieceAnalysis.Mission> missions = SetPieceAnalysis.missions(r);
        assertEquals(2, missions.size());
        SetPieceAnalysis.Mission guided = missions.get(0);
        assertEquals(20, guided.delivery.minute);
        assertFalse(guided.prompt().contains("far post zone"));
        SetPieceAnalysis.Grade right = guided.grade(
                SetPieceAnalysis.ZONE_FAR, "defending",
                SetPieceAnalysis.ZONE_NEAR, "inswing attacks that zone");
        assertEquals(3, right.score);
        assertTrue(right.passed());
        assertTrue(right.explanation.contains("Coach K challenge"));
        assertTrue(right.evidence.contains("Score 3/3"));

        SetPieceAnalysis.Grade wrong = guided.grade(
                SetPieceAnalysis.ZONE_NEAR, "attacking",
                SetPieceAnalysis.ZONE_EDGE, "");
        assertEquals(0, wrong.score);
        assertFalse(wrong.passed());
        assertTrue(wrong.explanation.contains("Zone missed"));
        assertTrue(wrong.explanation.contains("base rate"));

        // Stage 2: unaided, next delivery, no hints in the prompt.
        SetPieceAnalysis.Mission unaided = missions.get(1);
        assertEquals(30, unaided.delivery.minute);
        assertTrue(unaided.unaidedPrompt().contains("no hints"));
        assertEquals(2, SetPieceAnalysis.FADE_AFTER_PASSES);
    }

    @Test
    public void parserKeepsPassTypeTechniqueAndFoot() throws Exception {
        String json = "{\"id\":\"x\",\"index\":1,\"period\":1,\"minute\":10,\"second\":0,"
                + "\"type\":{\"name\":\"Pass\"},\"team\":{\"name\":\"A\"},"
                + "\"player\":{\"name\":\"Taker\"},\"play_pattern\":{\"name\":\"From Corner\"},"
                + "\"location\":[120.0,2.0],\"pass\":{\"type\":{\"name\":\"Corner\"},"
                + "\"technique\":{\"name\":\"Inswinging\"},"
                + "\"body_part\":{\"name\":\"Right Foot\"},"
                + "\"end_location\":[114.0,34.0]}}";
        StatsBombStore.Event e = StatsBombStore.parseEvent(new JSONObject(json));
        assertNotNull(e);
        assertEquals("Corner", e.passType);
        assertEquals("Inswinging", e.passTechnique);
        assertEquals("Right Foot", e.passBodyPart);
        // Round-trip through the stored shape, incl. JSON-null safety.
        StatsBombStore.Event back = StatsBombStore.parseEvent(
                StatsBombStore.eventToJson(e));
        assertEquals("Corner", back.passType);
        JSONObject nulled = new JSONObject(json);
        nulled.put("passType", JSONObject.NULL);
        assertEquals("", StatsBombStore.optStringOrEmpty(nulled, "passType"));
        // Fixed-pitch flip keeps the new fields.
        StatsBombStore.Event flipped = StatsBombStore.fixedEvent(e, true);
        assertEquals("Corner", flipped.passType);
        assertEquals(0.0, flipped.x.doubleValue(), 1e-9);
    }

    @Test
    public void germanReadingsTranslateTokensAndDecimals() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(fixture(), "A");
        String de = r.reading(true);
        assertTrue(de.contains("3 Ecken, 1 Freistoßhereingabe"));
        assertTrue(de.contains("Angreifender erster Kontakt 2 von 3 bekannt"));
        assertTrue(de.contains("0,30 xG"));
        assertTrue(de.contains("Tor ×1"));
        assertFalse(de.contains("Attacking first contact"));
        assertTrue(r.deliveries.get(0).reading(true).contains("Ecke"));
        assertTrue(r.deliveries.get(0).reading(true).contains("kurzer Pfosten"));
        String exampleDe = SetPieceAnalysis.workedExample(r, true);
        String prefixDe = "Durchgerechnetes Beispiel \u2014 lies es mit sichtbarer Antwort. ";
        assertEquals(prefixDe, exampleDe.substring(0, prefixDe.length()));
        if (!r.clusters.isEmpty()) {
            assertFalse(r.clusters.get(0).reading(true).contains("deliveries"));
        }
    }

    @Test
    public void nullAndEmptyDegrade() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(null, null);
        assertTrue(r.deliveries.isEmpty());
        assertEquals(0, r.threat.shotsFor);
        assertNull(SetPieceAnalysis.mission(r));
    }


    @Test
    public void germanMissionPromptAndGrade() {
        SetPieceAnalysis.Report r = SetPieceAnalysis.report(fixture(), "A");
        List<SetPieceAnalysis.Mission> missions = SetPieceAnalysis.missions(r);
        assertEquals("Mission \u2014 wo wird diese Hereingabe angegriffen? 20' Ecke, A, "
                + "ausgef\u00fchrt von Taker Two (linker Fu\u00df, hereindrehend (aus Fu\u00df + Seite erschlossen)). Lege dich "
                + "auf eine Zone und ein Team f\u00fcr den ersten Kontakt fest und sage "
                + "warum \u2014 dann aufdecken. Zuerst die Team-Lesart: Welche Zone "
                + "greifen sie in dieser Datei am h\u00e4ufigsten an?",
                missions.get(0).prompt(true));
        assertEquals("Versuch es allein \u2014 diesmal keine Hinweise. 30' Freisto\u00df, "
                + "ausgef\u00fchrt von Taker One (rechter Fu\u00df, hereindrehend (aus Fu\u00df + Seite erschlossen)). Lege "
                + "die volle Lesart fest: angegriffene Zone, Team mit erstem Kontakt und "
                + "ihre Routinezone. Dann aufdecken.",
                missions.get(1).unaidedPrompt(true));
        SetPieceAnalysis.Grade right = missions.get(0).grade(
                SetPieceAnalysis.ZONE_FAR, "defending",
                SetPieceAnalysis.ZONE_NEAR, "Hereindrehend greift diese Zone an", true);
        assertEquals(3, right.score);
        assertEquals("Standard-Mission 3/3 \u2014 die Lesart hat gehalten.",
                right.headline());
        assertEquals("Vorhersage langer Pfosten / verteidigend erster Kontakt / "
                + "Modalzone kurzer Pfosten; tats\u00e4chlich langer Pfosten / "
                + "verteidigend / Modalzone kurzer Pfosten (20' Ecke, 4 Hereingaben "
                + "in der Datei). Punktzahl 3/3. Warum: Hereindrehend greift diese "
                + "Zone an", right.evidence);
        String[] deMarkers = {"Coach-K-Challenge"};
        for (String marker : deMarkers) {
            assertTrue(marker, right.explanation.contains(marker));
        }
        String[] enMarkers = {"Zone right"};
        for (String marker : enMarkers) {
            assertFalse(marker, right.explanation.contains(marker));
        }
        SetPieceAnalysis.Grade wrong = missions.get(0).grade(
                SetPieceAnalysis.ZONE_NEAR, "attacking",
                SetPieceAnalysis.ZONE_EDGE, "", true);
        String prefix = "Zone verfehlt. Sie ging in die Zone langer Pfosten, nicht "
                + "kurzer Pfosten \u2014 A griff die Zone langer Pfosten 1 von 4 Mal ";
        assertEquals(prefix, wrong.explanation.substring(0, prefix.length()));
        // EN defaults unchanged.
        String[] enPromptMarkers = {"where will this"};
        for (String marker : enPromptMarkers) {
            assertTrue(marker, missions.get(0).prompt().contains(marker));
        }
        assertEquals("Set-piece mission 3/3 \u2014 the read held up.",
                missions.get(0).grade(SetPieceAnalysis.ZONE_FAR, "defending",
                        SetPieceAnalysis.ZONE_NEAR, "").headline());
    }
}
