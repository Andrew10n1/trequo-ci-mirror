package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * Tests for {@link SimAgentLayer}: the agent layer under the stretch shell.
 * Plain JUnit 4, no Robolectric — the layer is pure Java. Every claim in
 * the lane report maps to a test here, including the second-agent checker
 * breaks B1-B10 (2026-12-31) as deterministic cases; behaviour comparisons
 * aggregate several seeds and vary one field at a time (unconfounded) so
 * they test the policy, not one lucky run or a bundle of differences.
 */
public class SimAgentLayerTest {

    private static GameLabEngine.Model answeredModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("attack", "wideReceiver", "switchPlay");
        m.add("attack", "ballLoss", "restDefence");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        return m;
    }

    private static OpponentProfile opponent(String style, double line) {
        return new OpponentProfile("test", "Test", "4-4-2", style,
                "authored", "test fixture", line, "restDefence", new String[0]);
    }

    private static SimAgentLayer layer(GameLabEngine.Model m, String style, long seed) {
        return SimAgentLayer.create("4-3-3", "4-4-2",
                SimAgentLayer.policyFromModel(m),
                SimAgentLayer.policyFromOpponent(opponent(style, 0.5)),
                seed, 1.0);
    }

    private static SimAgentLayer.Agent agent(SimAgentLayer layer, int team, int slot) {
        for (SimAgentLayer.Agent a : layer.agents()) {
            if (a.team == team && a.slot == slot) return a;
        }
        throw new AssertionError("no agent " + team + "/" + slot);
    }

    private static SimAgentLayer.Lane laneTo(SimAgentLayer layer, int slot) {
        for (SimAgentLayer.Lane l : layer.perceiveLanes()) {
            if (l.receiverSlot == slot) return l;
        }
        throw new AssertionError("no lane to slot " + slot);
    }

    /** Park every opponent far from the y=34 corridor except one slot. */
    private static void parkOpponents(SimAgentLayer layer, int exceptSlot) {
        for (int slot = 0; slot < 11; slot++) {
            if (slot != exceptSlot) layer.moveAgent(1, slot, 2.0 + slot, 3.0 + slot * 1.5);
        }
    }

    @Test
    public void twentyTwoAgentsTickSecondBySecondInsideThePitch() {
        SimAgentLayer layer = layer(answeredModel(), "possession", 42L);
        assertEquals(22, layer.agentCount());
        SimAgentLayer.Summary s = layer.run(600);
        assertEquals(600, s.ticks);
        assertEquals(600.0, s.seconds, 0.001);
        assertEquals(22, s.agentCount);
        for (SimAgentLayer.Agent a : layer.agents()) {
            assertTrue("x in bounds", a.x >= 0 && a.x <= SimAgentLayer.PITCH_LENGTH);
            assertTrue("y in bounds", a.y >= 0 && a.y <= SimAgentLayer.PITCH_WIDTH);
            assertTrue("fatigue in range", a.fatigue >= 0 && a.fatigue <= 100);
            assertTrue("heading finite", Double.isFinite(a.heading));
            assertTrue("speed never above fatigue cap", a.speed <= a.speedCap() + 0.001);
        }
        assertTrue("passes happen", s.passesAttempted > 20);
        assertTrue("most passes complete", s.passesCompleted > s.passesAttempted / 2);
    }

    /** B7: 0.5s (and 0.25s) ticks are the same model at the same rates as 1s. */
    @Test
    public void halfSecondTickRatesMatchOneSecond() {
        SimAgentLayer.Summary one = null;
        for (double dt : new double[]{1.0, 0.5, 0.25}) {
            SimAgentLayer layer = SimAgentLayer.create("4-3-3", "4-4-2",
                    SimAgentLayer.policyFromModel(answeredModel()),
                    SimAgentLayer.policyFromOpponent(opponent("counter", 0.4)),
                    7L, dt);
            SimAgentLayer.Summary s = layer.run(600);
            assertEquals((int) Math.round(600 / dt), s.ticks);
            assertEquals(600.0, layer.clock(), 0.001);
            if (one == null) {
                one = s;
            } else {
                // Fixed internal integration step: identical rates, not a band.
                assertEquals("passes attempted dt=" + dt, one.passesAttempted, s.passesAttempted);
                assertEquals("passes completed dt=" + dt, one.passesCompleted, s.passesCompleted);
                assertEquals("turnovers dt=" + dt, one.turnovers, s.turnovers);
                assertEquals("shot-zone dt=" + dt,
                        one.shotZoneEntriesFor + one.shotZoneEntriesAgainst,
                        s.shotZoneEntriesFor + s.shotZoneEntriesAgainst);
            }
        }
    }

    @Test
    public void sameSeedSameFutureAndSnapshotBranchReproduces() {
        SimAgentLayer a = layer(answeredModel(), "highPress", 99L);
        SimAgentLayer b = layer(answeredModel(), "highPress", 99L);
        SimAgentLayer.Summary sa = a.run(300);
        SimAgentLayer.Summary sb = b.run(300);
        assertEquals(sa.passesAttempted, sb.passesAttempted);
        assertEquals(sa.turnovers, sb.turnovers);
        assertEquals(a.ballX(), b.ballX(), 0.0);

        // Pause, branch with an intervention, restore: the original future returns.
        SimAgentLayer.Snapshot snap = a.snapshot();
        a.moveAgent(0, 9, 80, 34);
        a.setInstruction(MatchSimulatorEngine.OPTION_DROP_DEEP);
        SimAgentLayer.Summary branched = a.run(120);
        a.restore(snap);
        SimAgentLayer.Summary restored = a.run(120);
        SimAgentLayer c = layer(answeredModel(), "highPress", 99L);
        c.run(300);
        SimAgentLayer.Summary plain = c.run(120);
        assertEquals(plain.passesAttempted, restored.passesAttempted);
        assertEquals(plain.turnovers, restored.turnovers);
        assertTrue("branch is a real branch, not a no-op",
                branched.passesAttempted != plain.passesAttempted
                        || branched.turnovers != plain.turnovers
                        || branched.avgDefLineFor != plain.avgDefLineFor);
    }

    /** B1: identical teams, kickoff both ways, split within stated tolerance. */
    @Test
    public void identicalTeamsAreSymmetricWithKickoffSwap() {
        int szFor = 0, szAgainst = 0, attFor = 0, attAgainst = 0;
        for (long seed = 1; seed <= 16; seed++) {
            for (int kickOff = 0; kickOff < 2; kickOff++) {
                SimAgentLayer layer = SimAgentLayer.create("4-3-3", "4-3-3",
                        SimAgentLayer.policyFromModel(answeredModel()),
                        SimAgentLayer.policyFromModel(answeredModel()),
                        seed, 1.0);
                layer.kickOff(kickOff);
                SimAgentLayer.Summary s = layer.run(900);
                szFor += s.shotZoneEntriesFor;
                szAgainst += s.shotZoneEntriesAgainst;
                attFor += s.passesAttemptedFor;
                attAgainst += s.passesAttemptedAgainst;
            }
        }
        int szTotal = szFor + szAgainst;
        // Tolerance stated up front: binomial 2.5 sigma on the split.
        // (The v1 sequential-movement bias was 130/59, far outside this.)
        assertTrue("shot-zone split " + szFor + "/" + szAgainst
                        + " within 2.5*sqrt(total)=" + (2.5 * Math.sqrt(szTotal)),
                Math.abs(szFor - szAgainst) <= 2.5 * Math.sqrt(szTotal));
        int attTotal = attFor + attAgainst;
        assertTrue("passes attempted split " + attFor + "/" + attAgainst + " within 10%",
                Math.abs(attFor - attAgainst) <= 0.10 * attTotal);
    }

    /** B2: offside cap applied last; support and crowdBox cannot override it. */
    @Test
    public void offsideCapAppliedLastOverSupportAndCrowdBox() {
        SimAgentLayer.Policy ours = SimAgentLayer.policyFromModel(answeredModel());
        ours.crowdBox = true;
        SimAgentLayer layer = SimAgentLayer.create("4-3-3", "4-4-2", ours,
                SimAgentLayer.policyFromOpponent(opponent("lowBlock", 0.25)), 5L, 1.0);
        // Opponent second-last at x=65 (GK deep at 102): offside line 65.
        layer.moveAgent(1, 0, 102, 34);
        for (int slot = 1; slot <= 4; slot++) layer.moveAgent(1, slot, 65, 10 + slot * 12);
        for (int slot = 5; slot < 11; slot++) layer.moveAgent(1, slot, 40, 6 + slot * 5);
        // Ball at 60: crowdBox wants 88, support wants 64; cap is 64.5.
        layer.moveAgent(0, 6, 60, 34);
        layer.debugPlaceBall(0, 6);
        double[] target = layer.targetFor(agent(layer, 0, 9), 0);
        assertTrue("crowdBox/support capped at offside line, target x=" + target[0],
                target[0] <= 64.5 + 0.001);
        // Ball at 70 (ahead of the line): level with the ball is onside,
        // but support's ball+4=74 must not happen.
        layer.moveAgent(0, 6, 70, 34);
        target = layer.targetFor(agent(layer, 0, 9), 0);
        assertTrue("support capped level with ball, target x=" + target[0],
                target[0] <= 70.0 + 0.001);
    }

    /** B2/B6: receiver beyond the line at pass start is offside on receipt. */
    @Test
    public void offsideOnReceiptTurnsBallOver() {
        SimAgentLayer layer = layer(answeredModel(), "lowBlock", 5L);
        layer.moveAgent(1, 0, 100, 34);
        for (int slot = 1; slot <= 4; slot++) layer.moveAgent(1, slot, 70, 8 + slot * 13);
        for (int slot = 5; slot < 11; slot++) layer.moveAgent(1, slot, 30, 4 + slot * 5);
        layer.moveAgent(0, 6, 60, 34);
        layer.moveAgent(0, 9, 80, 34);
        layer.debugPlaceBall(0, 6);
        layer.debugPassTo(9);
        SimAgentLayer.Summary s = layer.run(3);
        assertEquals(1, s.offsides);
        assertEquals(0, s.passesCompletedFor);
        assertTrue(s.turnoversFor >= 1);
    }

    /** B3: GK occludes; opponent behind the carrier does not block ahead. */
    @Test
    public void perceptionOcclusionGkAndBehindCarrier() {
        SimAgentLayer layer = layer(answeredModel(), "possession", 5L);
        SimAgentLayer.Agent carrier = null;
        for (SimAgentLayer.Agent a : layer.agents()) {
            if (a.team == 0 && Math.hypot(a.x - layer.ballX(), a.y - layer.ballY()) < 0.01) carrier = a;
        }
        assertTrue(carrier != null);
        parkOpponents(layer, 5);
        layer.moveAgent(0, 8, carrier.x + 20, carrier.y);
        // Opponent on the corridor occludes.
        layer.moveAgent(1, 5, carrier.x + 10, carrier.y);
        assertTrue(laneTo(layer, 8).visible);
        assertTrue("opponent on corridor occludes", laneTo(layer, 8).openness < 0.1);
        // Opponent 0.5m BEHIND the carrier must not block the lane ahead.
        layer.moveAgent(1, 5, carrier.x - 0.5, carrier.y);
        assertTrue("man behind carrier does not block ahead: " + laneTo(layer, 8).openness,
                laneTo(layer, 8).openness > 0.8);
        // Goalkeeper on the corridor occludes too.
        parkOpponents(layer, 0);
        layer.moveAgent(1, 0, carrier.x + 10, carrier.y);
        assertTrue("GK on corridor occludes", laneTo(layer, 8).openness < 0.1);
        // Behind the body is outside the field of view.
        layer.moveAgent(0, 7, carrier.x - 15, carrier.y);
        assertFalse(laneTo(layer, 7).visible);
    }

    /** B4: empty model = absent behaviour; unmapped principles reported. */
    @Test
    public void principlesBecomePolicyAndAbsentPrinciplesDoNot() {
        SimAgentLayer.Policy answered = SimAgentLayer.policyFromModel(answeredModel());
        assertTrue(answered.pressOnTrigger);
        assertTrue(answered.counterPressSeconds > 0);
        assertEquals(3, answered.restDefenceMin);
        assertTrue(answered.switchBias > 0);
        assertTrue(answered.directCounter);
        assertTrue(answered.unmappedPrinciples.isEmpty());

        SimAgentLayer.Policy empty = SimAgentLayer.policyFromModel(new GameLabEngine.Model());
        assertFalse(empty.pressOnTrigger);
        assertFalse(empty.pressAlways);
        assertEquals(0.0, empty.pressIntensity, 0.0);
        assertEquals(0.0, empty.counterPressSeconds, 0.0);
        assertEquals(0, empty.restDefenceMin);
        assertEquals(0.0, empty.lineHeight, 0.0);
        assertEquals(0.0, empty.widthTarget, 0.0);
        assertEquals(0.0, empty.lineDistanceTarget, 0.0);
        assertFalse(empty.contain);
        assertFalse(empty.zonalMark);
        assertFalse(empty.supportRuns);
        assertEquals(0.0, empty.throughBias, 0.0);

        // Press written on a non-cue trigger: no press, and it is reported.
        GameLabEngine.Model nonCue = new GameLabEngine.Model();
        nonCue.add("defend", "opponentOverload", "press");
        SimAgentLayer.Policy p = SimAgentLayer.policyFromModel(nonCue);
        assertFalse(p.pressOnTrigger);
        assertEquals(0.0, p.pressIntensity, 0.0);
        assertEquals(1, p.unmappedPrinciples.size());
        assertTrue(p.unmappedPrinciples.get(0).contains("without a cue trigger"));

        // Previously silent gaps now map or report explicitly.
        GameLabEngine.Model gaps = new GameLabEngine.Model();
        gaps.add("attack", "ballWon", "longBall");
        gaps.add("buildUp", "wideReceiver", "overload");
        gaps.add("transAtt", "ballWon", "crowdBox");
        gaps.add("defend", "ballWon", "directCounter");
        gaps.add("defend", "opponentOverload", "zonalMark");
        gaps.add("attack", "ballLoss", "manMark");
        gaps.add("setPiece", "setPieceFor", "crowdBox");
        SimAgentLayer.Policy g = SimAgentLayer.policyFromModel(gaps);
        assertTrue(g.longBias > 0);
        assertTrue(g.overloadBallSide);
        assertTrue(g.crowdBox);
        assertTrue(g.directCounter);
        assertTrue(g.zonalMark);
        assertEquals(2, g.unmappedPrinciples.size());
        String report = g.unmappedPrinciples.toString();
        assertTrue(report.contains("manMark"));
        assertTrue(report.contains("setPiece"));

        // The summary carries the unmapped report, never silent.
        SimAgentLayer.Summary s = SimAgentLayer.create("4-3-3", "4-4-2", g,
                SimAgentLayer.policyFromOpponent(opponent("counter", 0.4)), 1L, 1.0).run(60);
        assertEquals(2, s.unmappedPrinciplesFor.size());

        SimAgentLayer.Policy instructed = SimAgentLayer.policyFromModel(new GameLabEngine.Model());
        SimAgentLayer.applyInstruction(instructed, MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE);
        assertEquals(4, instructed.restDefenceMin);
        SimAgentLayer.applyInstruction(instructed, "not-a-real-option");
        assertEquals(4, instructed.restDefenceMin);
    }

    /** B4: press only inside a written-trigger window; intensity alone never presses. */
    @Test
    public void pressOnlyOnWrittenTrigger() {
        // Nearest defender target is the carrier only inside the window.
        SimAgentLayer layer = layer(answeredModel(), "possession", 5L);
        layer.moveAgent(1, 9, 52.5, 34);
        layer.debugPlaceBall(1, 9);
        layer.moveAgent(0, 6, 49, 34);
        double[] noWindow = layer.targetFor(agent(layer, 0, 6), 1);
        assertTrue("contain, not press, without a trigger",
                Math.hypot(noWindow[0] - 52.5, noWindow[1] - 34) > 1.0);
        layer.debugSetPressWindow(0, layer.clock() + 4);
        double[] window = layer.targetFor(agent(layer, 0, 6), 1);
        assertEquals(52.5, window[0], 0.001);
        assertEquals(34.0, window[1], 0.001);

        // High intensity with no trigger and no contain: shape, not press.
        SimAgentLayer.Policy hot = new SimAgentLayer.Policy();
        hot.pressIntensity = 0.95;
        SimAgentLayer hotLayer = SimAgentLayer.create("4-3-3", "4-4-2", hot,
                new SimAgentLayer.Policy(), 5L, 1.0);
        hotLayer.moveAgent(1, 9, 52.5, 34);
        hotLayer.debugPlaceBall(1, 9);
        hotLayer.moveAgent(0, 6, 49, 34);
        double[] target = hotLayer.targetFor(agent(hotLayer, 0, 6), 1);
        assertTrue("intensity alone does not press",
                Math.hypot(target[0] - 52.5, target[1] - 34) > 1.0);
    }

    @Test
    public void pressTriggerFiresOnlyWithThePrinciple() {
        int withPrinciple = 0, without = 0;
        for (long seed = 1; seed <= 4; seed++) {
            withPrinciple += layer(answeredModel(), "possession", seed).run(600).pressTriggersFiredFor;
            without += layer(new GameLabEngine.Model(), "possession", seed).run(600).pressTriggersFiredFor;
        }
        assertTrue("written trigger fires in play", withPrinciple > 0);
        assertEquals("no principle, no trigger behaviour", 0, without);
    }

    /** B4 in play: an empty model is measurably exposed, not secretly organised. */
    @Test
    public void emptyModelIsExposedInPlay() {
        int emptyAgainst = 0, answeredAgainst = 0;
        for (long seed = 1; seed <= 4; seed++) {
            SimAgentLayer.Summary empty = layer(new GameLabEngine.Model(), "possession", seed).run(600);
            emptyAgainst += empty.shotZoneEntriesAgainst;
            for (SimAgentLayer.Break b : empty.breaks) {
                assertFalse("no rest minimum written, no rest break for us",
                        b.team == 0 && "rest-defence-exposed".equals(b.kind));
            }
            answeredAgainst += layer(answeredModel(), "possession", seed)
                    .run(600).shotZoneEntriesAgainst;
        }
        assertTrue("empty " + emptyAgainst + " vs answered " + answeredAgainst,
                emptyAgainst > answeredAgainst);
    }

    /** B5: directCounter keys to our ball-win, not the opponent's window. */
    @Test
    public void directCounterKeyedToOwnBallWin() {
        // Opponent counter-press window active, we did not just win it: pass normally.
        SimAgentLayer a = directCounterSetup();
        a.debugSetCounterPressWindow(1, a.clock() + 10);
        assertEquals(1, a.run(1).passesAttempted);
        // We just won it: drive first, no non-line-breaking pass.
        SimAgentLayer b = directCounterSetup();
        b.debugSetBallWonAt(0, b.clock());
        assertEquals(0, b.run(1).passesAttempted);
    }

    private static SimAgentLayer directCounterSetup() {
        SimAgentLayer layer = layer(answeredModel(), "possession", 5L);
        // Carrier at 40, one open non-line-breaking lane ahead to slot 8;
        // every other team-mate behind the carrier (not visible).
        for (int slot = 0; slot < 11; slot++) {
            if (slot != 6 && slot != 8) layer.moveAgent(0, slot, 25, 8 + slot * 4);
        }
        layer.moveAgent(0, 6, 40, 34);
        layer.moveAgent(0, 8, 55, 34);
        for (int slot = 0; slot < 11; slot++) layer.moveAgent(1, slot, 95, 4 + slot * 5);
        layer.debugPlaceBall(0, 6);
        return layer;
    }

    /** B6: line-broken recorded on receipt, with replay + what to try. */
    @Test
    public void lineBrokenRecordedOnReceiptWithReplay() {
        SimAgentLayer layer = layer(answeredModel(), "possession", 5L);
        // Opponent midfield line at x=60 (wide, off the corridor), back
        // line deep at x=90 so the receiver at 75 is onside.
        for (int slot = 0; slot < 11; slot++) {
            if (slot <= 4) layer.moveAgent(1, slot, 90, 8 + slot * 13);
            else if (slot <= 8) layer.moveAgent(1, slot, 60, slot < 7 ? 4 : 64);
            else layer.moveAgent(1, slot, 30, 10 + slot * 5);
        }
        layer.moveAgent(0, 6, 40, 34);
        layer.moveAgent(0, 8, 75, 34);
        layer.debugPlaceBall(0, 6);
        assertTrue(laneTo(layer, 8).lineBreaking);
        layer.debugPassTo(8);
        assertTrue(layer.debugBallInFlight());
        assertTrue("no break before the pass arrives", layer.run(0).breaks.isEmpty());
        SimAgentLayer.Summary s = layer.run(4);
        SimAgentLayer.Break found = null;
        for (SimAgentLayer.Break b : s.breaks) if ("line-broken".equals(b.kind)) found = b;
        assertTrue("line-broken on receipt", found != null);
        assertTrue(found.second > 0);
        assertTrue(found.whatToTry.length() > 10);
        assertTrue("replay snapshot present", found.replay != null);
        layer.restore(found.replay);
        layer.run(30); // replay from the break second runs cleanly
    }

    /** B6: press-beaten is observed escape, not a random roll. */
    @Test
    public void pressBeatenIsObservedEscape() {
        SimAgentLayer layer = layer(answeredModel(), "highPress", 5L);
        for (int slot = 0; slot < 11; slot++) {
            if (slot != 6) layer.moveAgent(0, slot, 25, 8 + slot * 4);
            if (slot != 6) layer.moveAgent(1, slot, 95, 4 + slot * 5);
        }
        layer.moveAgent(0, 6, 52.5, 34);
        layer.moveAgent(1, 6, 54, 34);
        layer.debugPlaceBall(0, 6);
        layer.debugSetDecisionCooldown(30);
        layer.debugSetPressWindow(1, layer.clock() + 10);
        SimAgentLayer.Summary engaged = layer.run(1);
        for (SimAgentLayer.Break b : engaged.breaks) {
            assertFalse("no press-beaten while still engaged", "press-beaten".equals(b.kind));
        }
        // Presser beaten: carrier still has it, presser now far behind.
        layer.moveAgent(1, 6, 30, 34);
        SimAgentLayer.Summary escaped = layer.run(1);
        boolean found = false;
        for (SimAgentLayer.Break b : escaped.breaks) if ("press-beaten".equals(b.kind)) found = true;
        assertTrue("observed escape recorded", found);
    }

    /** B6: turnover accounting exact, interceptions and tackles included. */
    @Test
    public void turnoverAccountingIsExact() {
        for (long seed = 1; seed <= 4; seed++) {
            SimAgentLayer.Summary s = layer(answeredModel(), "highPress", seed).run(900);
            assertEquals(s.turnovers,
                    s.interceptions + s.tacklesWon + s.misplacedPasses + s.offsides);
            assertEquals(s.turnovers, s.turnoversFor + s.turnoversAgainst);
            assertEquals(s.passesAttempted, s.passesAttemptedFor + s.passesAttemptedAgainst);
            assertEquals(s.passesCompleted, s.passesCompletedFor + s.passesCompletedAgainst);
            for (SimAgentLayer.Break b : s.breaks) {
                assertTrue(b.whatToTry.length() > 10);
                assertTrue(b.replay != null);
            }
        }
    }

    /** B8: Summary is per-call; negative durations refused. */
    @Test
    public void summaryIsPerCallAndNegativeRefused() {
        SimAgentLayer layer = layer(answeredModel(), "counter", 8L);
        SimAgentLayer.Summary first = layer.run(300);
        SimAgentLayer.Summary second = layer.run(120);
        assertEquals(120, second.ticks);
        assertEquals(120.0, second.seconds, 0.001);
        for (SimAgentLayer.Break b : first.breaks) assertTrue(b.second <= 300);
        for (SimAgentLayer.Break b : second.breaks) {
            assertTrue("second-call breaks belong to second call", b.second > 300 && b.second <= 420);
        }
        assertTrue("second call counters are not cumulative",
                second.passesAttempted < first.passesAttempted);
        SimAgentLayer.Summary zero = layer.run(0.4);
        assertEquals(0, zero.ticks);
        assertEquals(0.0, zero.seconds, 0.001);
        try {
            layer.run(-10);
            fail("negative duration refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            layer.run(Double.NaN);
            fail("NaN duration refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    /** B9: rest metric measures the designated rest group, unconfounded. */
    @Test
    public void restDefenceGroupMetricUnconfounded() {
        double withGroup = 0, withoutGroup = 0, depth = 0;
        for (long seed = 1; seed <= 4; seed++) {
            SimAgentLayer.Policy cover = SimAgentLayer.policyFromModel(answeredModel());
            cover.restDefenceMin = 4;
            SimAgentLayer.Policy exposed = SimAgentLayer.policyFromModel(answeredModel());
            exposed.restDefenceMin = 0;
            SimAgentLayer.Summary a = SimAgentLayer.create("4-3-3", "4-4-2", cover,
                    SimAgentLayer.policyFromOpponent(opponent("counter", 0.4)), seed, 1.0).run(600);
            SimAgentLayer.Summary b = SimAgentLayer.create("4-3-3", "4-4-2", exposed,
                    SimAgentLayer.policyFromOpponent(opponent("counter", 0.4)), seed, 1.0).run(600);
            withGroup += a.avgRestDefenceFor;
            withoutGroup += b.avgRestDefenceFor;
            depth += a.avgRestGroupDepthFor;
        }
        assertEquals(0.0, withoutGroup, 0.001);
        assertTrue("rest group held goal-side: " + withGroup / 4, withGroup / 4 > 3.5);
        assertTrue("rest group depth measured", depth / 4 > 5);
    }

    /** B9: drop-block vs press-high line separation, one field varied. */
    @Test
    public void dropBlockSitsMeasurablyDeeperThanHighLine() {
        double deep = 0, high = 0;
        for (long seed = 1; seed <= 4; seed++) {
            SimAgentLayer.Policy deepPolicy = SimAgentLayer.policyFromModel(answeredModel());
            deepPolicy.lineHeight = 24;
            SimAgentLayer.Policy highPolicy = SimAgentLayer.policyFromModel(answeredModel());
            highPolicy.lineHeight = 48;
            deep += SimAgentLayer.create("4-3-3", "4-4-2", deepPolicy,
                    SimAgentLayer.policyFromOpponent(opponent("possession", 0.6)), seed, 1.0)
                    .run(600).avgDefLineFor;
            high += SimAgentLayer.create("4-3-3", "4-4-2", highPolicy,
                    SimAgentLayer.policyFromOpponent(opponent("possession", 0.6)), seed, 1.0)
                    .run(600).avgDefLineFor;
        }
        assertTrue("separation " + (high - deep) / 4 + "m (deep " + deep / 4
                + " vs high " + high / 4 + ")", (high - deep) / 4 >= 4.0);
    }

    @Test
    public void widthTargetMovesMeasuredWidth() {
        double narrow = 0, wide = 0;
        for (long seed = 1; seed <= 4; seed++) {
            SimAgentLayer.Policy n = SimAgentLayer.policyFromModel(answeredModel());
            n.widthTarget = 24;
            SimAgentLayer.Policy w = SimAgentLayer.policyFromModel(answeredModel());
            w.widthTarget = 66;
            narrow += SimAgentLayer.create("4-3-3", "4-4-2", n,
                    SimAgentLayer.policyFromOpponent(opponent("possession", 0.6)), seed, 1.0)
                    .run(600).avgWidthFor;
            wide += SimAgentLayer.create("4-3-3", "4-4-2", w,
                    SimAgentLayer.policyFromOpponent(opponent("possession", 0.6)), seed, 1.0)
                    .run(600).avgWidthFor;
        }
        assertTrue("width " + narrow / 4 + " -> " + wide / 4, wide - narrow > 16);
    }

    @Test
    public void fatigueAccumulatesAndCapsSpeed() {
        SimAgentLayer layer = layer(answeredModel(), "highPress", 11L);
        SimAgentLayer.Summary s = layer.run(900);
        double maxFatigue = 0, totalDistance = 0;
        for (int slot = 0; slot < 11; slot++) {
            maxFatigue = Math.max(maxFatigue, s.fatigueBySlotFor[slot]);
            totalDistance += s.distanceBySlotFor[slot];
        }
        assertTrue("someone tires over 15 minutes", maxFatigue > 3.0);
        assertTrue("team covers real distance", totalDistance > 3000);
        for (SimAgentLayer.Agent a : layer.agents()) {
            if (a.fatigue > 1) assertTrue(a.speedCap() < a.maxSpeed);
            assertTrue(a.speed <= a.speedCap() + 0.001);
        }
    }

    /** B9: body orientation constrains movement, not only perception. */
    @Test
    public void headingConstrainsMovement() {
        SimAgentLayer layer = SimAgentLayer.create("4-3-3", "4-4-2",
                new SimAgentLayer.Policy(), new SimAgentLayer.Policy(), 5L, 1.0);
        layer.moveAgent(0, 6, 60, 34); // heading east, shape target west
        layer.run(1);
        SimAgentLayer.Agent moved = agent(layer, 0, 6);
        double displacement = Math.hypot(moved.x - 60, moved.y - 34);
        assertTrue("moved toward shape: " + displacement, displacement > 0.1);
        assertTrue("not full-speed against heading: " + displacement,
                displacement < moved.maxSpeed * 0.75);
    }

    @Test
    public void shapeMetricsAreMeasuredAndSane() {
        SimAgentLayer layer = layer(answeredModel(), "lowBlock", 3L);
        SimAgentLayer.Summary s = layer.run(600);
        assertTrue(s.avgWidthFor > 20 && s.avgWidthFor < SimAgentLayer.PITCH_WIDTH);
        assertTrue(s.avgCompactnessFor > 10 && s.avgCompactnessFor < SimAgentLayer.PITCH_LENGTH);
        assertTrue(s.avgLineDistanceFor > 3 && s.avgLineDistanceFor < 45);
        assertTrue(s.avgOffsideLineFor > 40 && s.avgOffsideLineFor <= SimAgentLayer.PITCH_LENGTH);
        assertTrue(s.avgVisibleLanes > 0 && s.avgVisibleLanes <= 10);
        SimAgentLayer.Shape shape = layer.shapeOf(0);
        assertTrue(shape.defLineX < shape.midLineX);
        assertTrue(shape.midLineX < shape.fwdLineX);
    }

    @Test
    public void fromMatchStateHonoursTenMenFatigueAndInstruction() {
        MatchState state = new MatchState(60, 1, 0, 0, 55, 40, 1, "4-3-3",
                answeredModel(), opponent("counter", 0.4), 3, 1234L);
        state.downToTen = true;
        SimAgentLayer layer = SimAgentLayer.fromMatchState(state,
                new SimDecision(MatchSimulatorEngine.MOMENT_RED_CARD_60,
                        MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE, ""), 1.0);
        assertEquals(21, layer.agentCount());
        assertEquals(4, layer.policy(0).restDefenceMin);
        for (SimAgentLayer.Agent a : layer.agents()) {
            if (a.team == 0) assertEquals(55.0, a.fatigue, 0.001);
        }
        // B10: the sent-off player cannot be moved.
        int sentOff = -1;
        for (SimAgentLayer.Agent a : layer.agents()) if (!a.active) sentOff = a.slot;
        assertTrue(sentOff >= 0);
        try {
            layer.moveAgent(0, sentOff, 52.5, 34);
            fail("sent-off player immovable");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        SimAgentLayer.Summary s = layer.run(300);
        assertEquals(21, s.agentCount);
    }

    /** B10: foreign snapshot refused, defensive copies, instruction replace. */
    @Test
    public void apiIsolationHolds() {
        SimAgentLayer layer = layer(answeredModel(), "counter", 8L);
        SimAgentLayer foreign = SimAgentLayer.create("3-5-2", "4-4-2",
                SimAgentLayer.policyFromModel(answeredModel()),
                SimAgentLayer.policyFromOpponent(opponent("counter", 0.4)), 8L, 0.5);
        try {
            layer.restore(foreign.snapshot());
            fail("foreign snapshot refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        SimAgentLayer.Policy copy = layer.policy(0);
        copy.restDefenceMin = 9;
        assertTrue(layer.policy(0).restDefenceMin != 9);

        double beforeX = agent(layer, 0, 6).x;
        SimAgentLayer.Agent agentCopy = agent(layer, 0, 6);
        agentCopy.x = 1;
        assertEquals(beforeX, agent(layer, 0, 6).x, 0.0);

        layer.setInstruction(MatchSimulatorEngine.OPTION_HOLD_POSSESSION);
        assertEquals(0.95, layer.policy(0).holdBias, 0.001);
        layer.setInstruction(MatchSimulatorEngine.OPTION_GO_LONG);
        assertEquals("hold bias does not ratchet", 0.0, layer.policy(0).holdBias, 0.001);
        assertEquals(0.95, layer.policy(0).longBias, 0.001);
        layer.setInstruction(MatchSimulatorEngine.OPTION_PULL_BACK);
        double pulledOnce = layer.policy(0).lineHeight;
        layer.setInstruction(MatchSimulatorEngine.OPTION_PULL_BACK);
        assertEquals("pull-back bounded by replace semantics",
                pulledOnce, layer.policy(0).lineHeight, 0.001);

        // Opponent line height capped at halfway; unknown style reported.
        assertTrue(SimAgentLayer.policyFromOpponent(opponent("highPress", 1.0)).lineHeight <= 50);
        SimAgentLayer.Policy unknown = SimAgentLayer.policyFromOpponent(opponent("mystery", 0.5));
        assertEquals(0, unknown.restDefenceMin);
        assertEquals(0.0, unknown.pressIntensity, 0.0);
        assertFalse(unknown.unmappedPrinciples.isEmpty());
    }

    @Test
    public void createValidatesInputs() {
        try {
            SimAgentLayer.create("9-9-9", "4-4-2", new SimAgentLayer.Policy(),
                    new SimAgentLayer.Policy(), 1L, 1.0);
            fail("unknown formation refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            SimAgentLayer.create("4-3-3", "4-4-2", null, new SimAgentLayer.Policy(), 1L, 1.0);
            fail("null policy refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            SimAgentLayer.create("4-3-3", "4-4-2", new SimAgentLayer.Policy(),
                    new SimAgentLayer.Policy(), 1L, 0);
            fail("zero tick refused");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void summaryIsLabelledAssumptionDrivenAndNeverCalibrated() {
        SimAgentLayer.Summary s = layer(answeredModel(), "counter", 8L).run(300);
        assertFalse(s.calibrated);
        assertTrue(s.assumptionLabel.contains("assumption-driven"));
        assertTrue(s.assumptionLabel.contains("calibrated event layer"));
        for (SimAgentLayer.Break b : s.breaks) {
            assertTrue(b.second > 0 && b.second <= 300);
            assertTrue(b.cause.length() > 10);
            assertTrue(b.whatToTry.length() > 10);
            assertTrue(b.replay != null);
        }
    }

    @Test
    public void linesForFormations() {
        int[] lines = SimAgentLayer.linesFor("4-2-3-1");
        assertEquals(0, lines[0]);
        assertEquals(1, lines[4]);
        assertEquals(2, lines[5]);
        assertEquals(3, lines[10]);
        int[] fallback = SimAgentLayer.linesFor("nonsense");
        assertEquals(11, fallback.length);
    }

    /** Checker v2 finite-input guards: infinity/NaN refused, never poison state. */
    @Test
    public void nonFiniteInputsAreRefused() {
        SimAgentLayer layer = layer(answeredModel(), "counter", 8L);
        try { layer.run(Double.POSITIVE_INFINITY); fail("run(+inf) refused"); }
        catch (IllegalArgumentException expected) { }
        try { layer.moveAgent(0, 9, Double.NaN, 34); fail("moveAgent(NaN) refused"); }
        catch (IllegalArgumentException expected) { }
        try { layer.moveAgent(0, 9, 52.5, Double.POSITIVE_INFINITY); fail("moveAgent(+inf) refused"); }
        catch (IllegalArgumentException expected) { }
        try {
            SimAgentLayer.create("4-3-3", "4-4-2",
                    new SimAgentLayer.Policy(), new SimAgentLayer.Policy(),
                    1L, Double.POSITIVE_INFINITY);
            fail("create(tick=+inf) refused");
        } catch (IllegalArgumentException expected) { }
        // State unpoisoned: a normal run still works after refused inputs.
        assertTrue(layer.run(60).ticks > 0);
    }
}
