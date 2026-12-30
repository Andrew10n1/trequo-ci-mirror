package com.pitchcraft.coach;

import java.util.List;

public class GameLabEngineTest {
    static int n = 0;
    static void check(boolean c, String name) { if (!c) throw new AssertionError(name); n++; System.out.println("ok " + name); }
    static GameLabEngine.Result get(GameLabEngine.Model m, String id) {
        for (GameLabEngine.Scenario s : GameLabEngine.SCENARIOS) if (s.id.equals(id)) return GameLabEngine.run(m, s);
        throw new IllegalStateException(id);
    }
    public static void main(String[] a) {
        GameLabEngine.Model m = new GameLabEngine.Model();
        check(get(m, "hp-buildup").status.equals("exposed"), "empty model has no answer vs high press");
        m.add("buildUp", "goalKick", "playThrough"); m.add("buildUp", "keeperHolds", "longBall");
        check(get(m, "hp-buildup").status.equals("covered"), "two build-up options answered");
        GameLabEngine.Model c = new GameLabEngine.Model();
        c.add("defend", "backPass", "press"); c.add("transDef", "ballLoss", "counterPress");
        check(!c.coverProvided() && get(c, "ct-loss").status.equals("exposed"), "counter-press without declared cover");
        boolean flagged = false; for (String[] f : GameLabEngine.critique(c, -1)) flagged |= f[1].contains("declared cover");
        check(flagged, "critique flags missing declared cover");
        c.roles.get("transDef").put(9, "holdingSix");
        check(!c.coverProvided() && c.coverNote().contains("advanced position"), "holding role on striker slot does not count");
        c.roles.get("transDef").put(6, "holdingSix");
        check(c.coverProvided() && !get(c, "ct-loss").status.equals("exposed"), "deep midfielder role counts");
        GameLabEngine.Model f = new GameLabEngine.Model(); f.formation.put("transDef", "4-2-3-1"); f.roles.get("transDef").put(7, "holdingSix");
        check(!f.coverProvided(), "validity follows phase formation");
        GameLabEngine.Model low = new GameLabEngine.Model(); low.add("defend", "backPass", "dropBlock");
        check(!low.coverProvided(), "low block alone is not cover");
        GameLabEngine.Model rt = GameLabEngine.Model.parse(c.serialize());
        check(rt.serialize().equals(c.serialize()), "serialize round trip");
        check(GameLabEngine.Model.parse("garbage\nfoo;bar;baz;1").serialize().equals(new GameLabEngine.Model().serialize()), "parse ignores garbage");
        try { m.add("x", "backPass", "press"); check(false, "reject"); } catch (IllegalArgumentException e) { check(true, "invalid phase rejected"); }
        check(GameLabEngine.SCENARIOS.size() == 21, "twenty-one scenarios");
        check(GameLabEngine.opponentPositions(1)[0][0] > GameLabEngine.opponentPositions(0)[0][0], "low block deeper than high press");
        GameLabEngine.Model d = new GameLabEngine.Model(); d.roles.get("transDef").put(6, "holdingSix");
        check(d.coverProvided(), "deep six counts before drag");
        d.pos.get("transDef").put(6, new int[]{62, 32});
        check(!d.coverProvided() && d.coverNote().contains("advanced"), "dragged-forward six no longer counts");
        d.pos.get("transDef").put(6, new int[]{30, 32});
        check(d.coverProvided(), "dragged-deep player counts");
        GameLabEngine.Model dr = GameLabEngine.Model.parse(d.serialize());
        check(dr.pos.get("transDef").get(6)[0] == 30 && dr.serialize().equals(d.serialize()), "positions round trip");
        check(GameLabEngine.Model.parse("buildUp;4-3-3;;;6=500/-9").pos.get("buildUp").get(6)[0] == 97, "positions clamped");
        check(GameLabEngine.opponentPositions(0, "5-3-2").length == 11 && GameLabEngine.opponentPositions(0, "bogus").length == 11, "opponent shape selectable, bogus falls back");
        GameLabEngine.Model o = new GameLabEngine.Model(); o.opp.put("defend", "5-3-2");
        GameLabEngine.Model o2 = GameLabEngine.Model.parse(o.serialize());
        check(o2.oppShape("defend").equals("5-3-2") && o2.oppShape("attack").equals("4-4-2") && o2.serialize().equals(o.serialize()), "opponent shape per phase round trip");
        check(GameLabEngine.Model.parse("defend;4-3-3;;;;bogus").oppShape("defend").equals("4-4-2"), "bogus opponent shape ignored");
        check(GameLabEngine.Model.parse("defend;4-3-3;;").serialize().length() > 0, "old 4-field save still parses");
        // quality fixes (web parity)
        GameLabEngine.Model e = new GameLabEngine.Model();
        check(get(e, "late-game").status.equals("na") && get(e, "late-game").open.isEmpty(), "empty model: minute-75 plan is not tested");
        GameLabEngine.Model pr = new GameLabEngine.Model(); pr.add("defend", "backPass", "press"); pr.add("transDef", "ballLoss", "counterPress");
        check(get(pr, "late-game").status.equals("exposed"), "press without fallback is exposed");
        pr.add("defend", "ballLoss", "dropBlock");
        check(get(pr, "late-game").status.equals("covered"), "fallback covers it");
        GameLabEngine.Model k = new GameLabEngine.Model(); k.roles.get("buildUp").put(5, "sweeperKeeper");
        check(!k.hasRole("sweeperKeeper") && k.misplacedRoles().size() == 1, "sweeper keeper on an outfield slot does not count");
        boolean flag = false; for (String[] cf : GameLabEngine.critique(k, -1)) flag |= cf[1].contains("wrong kind");
        check(flag, "critique flags a role on the wrong slot");
        k.roles.get("buildUp").clear(); k.roles.get("buildUp").put(0, "sweeperKeeper");
        check(k.hasRole("sweeperKeeper", "buildUp") && k.misplacedRoles().isEmpty(), "keeper role on slot 0 counts");
        GameLabEngine.Model ph = new GameLabEngine.Model(); ph.roles.get("defend").put(0, "sweeperKeeper");
        check(!ph.hasRole("sweeperKeeper", "buildUp"), "role from another phase does not count");
        GameLabEngine.Model gk = new GameLabEngine.Model(); gk.add("buildUp", "poorTouch", "longBall");
        check(get(gk, "hp-buildup").status.equals("exposed"), "goal-kick scenario needs a goal-kick trigger");
        gk.add("buildUp", "goalKick", "longBall");
        check(!get(gk, "hp-buildup").status.equals("exposed"), "goal-kick trigger answers it");
        GameLabEngine.Model pt = new GameLabEngine.Model(); pt.add("defend", "ballLoss", "press");
        check(!pt.withTrigger("defend", "press"), "press tied to our own ball loss has no opponent cue");
        pt.add("defend", "backPass", "press");
        check(pt.withTrigger("defend", "press"), "press on a back pass has an opponent cue");
        // set pieces (3 Dec 2026): sixth phase, new triggers/actions/roles, three new scenarios
        check(GameLabEngine.PHASES.length == 6 && GameLabEngine.PHASES[5].equals("setPiece"), "six phases incl set pieces");
        GameLabEngine.Model old = GameLabEngine.Model.parse("buildUp;4-3-3;goalKick:playThrough;;\nattack;4-4-2;;;;\ndefend;4-3-3;;;;\ntransAtt;4-3-3;;;;\ntransDef;4-3-3;;;;\n");
        check(old.formation.get("setPiece").equals("4-3-3") && old.principles.get("setPiece").isEmpty() && old.serialize().split("\n").length == 6, "old five-phase save parses, set pieces default");
        GameLabEngine.Model sp = new GameLabEngine.Model();
        sp.add("setPiece", "setPieceFor", "crowdBox"); sp.add("setPiece", "setPieceAgainst", "zonalMark");
        sp.roles.get("setPiece").put(10, "aerialThreat"); sp.roles.get("setPiece").put(9, "setPieceTaker");
        GameLabEngine.Model sp2 = GameLabEngine.Model.parse(sp.serialize());
        check(sp2.serialize().equals(sp.serialize()) && sp2.hasRole("aerialThreat", "setPiece") && sp2.hasRole("setPieceTaker", "setPiece"), "set-piece vocabulary round trip");
        check(get(sp, "sp-for").status.equals("partial"), "set-piece attack without cover is partial");
        sp.roles.get("attack").put(5, "holdingSix");
        check(get(sp, "sp-for").status.equals("covered"), "set-piece attack with cover is covered");
        GameLabEngine.Model sa = new GameLabEngine.Model();
        sa.add("setPiece", "setPieceAgainst", "manMark"); sa.roles.get("setPiece").put(3, "coverDefender"); sa.add("transAtt", "ballWon", "directCounter");
        check(get(sa, "sp-against").status.equals("covered"), "set-piece defence with cover and outlet is covered");
        check(get(new GameLabEngine.Model(), "red-card").status.equals("exposed"), "empty model has no ten-man plan");
        GameLabEngine.Model rc = new GameLabEngine.Model();
        rc.add("defend", "backPass", "dropBlock"); rc.add("buildUp", "goalKick", "longBall");
        check(get(rc, "red-card").status.equals("covered"), "drop block plus long ball covers ten men");
        // trigger fit: a moment belongs to exactly one phase
        check(GameLabEngine.triggerFitsPhase("buildUp", "goalKick") && !GameLabEngine.triggerFitsPhase("defend", "goalKick"), "goal kick only in build-up");
        check(GameLabEngine.triggerFitsPhase("transDef", "ballLoss") && !GameLabEngine.triggerFitsPhase("defend", "ballLoss"), "ball loss only in lose the ball");
        check(GameLabEngine.triggerFitsPhase("setPiece", "setPieceFor") && !GameLabEngine.triggerFitsPhase("attack", "setPieceFor"), "set piece only in set pieces");
        check(GameLabEngine.triggerFitsPhase("defend", "backPass") && !GameLabEngine.triggerFitsPhase("buildUp", "backPass"), "opponent cue not in build-up");
        check(GameLabEngine.triggerFitsPhase("attack", "bogusTrigger"), "unknown trigger fits everywhere");
        // validation: conflicts, wrong phase, duplicate spots, empty model, readiness
        GameLabEngine.Model cf = new GameLabEngine.Model();
        cf.add("defend", "backPass", "press"); cf.add("defend", "backPass", "dropBlock");
        check(GameLabEngine.triggerConflicts(cf).size() == 1, "one trigger two answers detected");
        boolean cfHigh = false; for (String[] v : GameLabEngine.validate(cf)) cfHigh |= "high".equals(v[0]) && v[1].contains("two different answers");
        check(cfHigh, "conflict is a blocking validation issue");
        check(!GameLabEngine.readyForSimulation(cf), "conflicted model is not ready to simulate");
        boolean cfFlag = false; for (String[] f : GameLabEngine.critique(cf, -1)) cfFlag |= f[1].contains("two different answers");
        check(cfFlag, "sparring flags the conflict too");
        GameLabEngine.Model wp = new GameLabEngine.Model();
        wp.add("buildUp", "poorTouch", "longBall");
        check(GameLabEngine.wrongPhasePrinciples(wp).size() == 1, "poor touch in build-up is the wrong phase");
        boolean wpFlag = false; for (String[] v : GameLabEngine.validate(wp)) wpFlag |= v[1].contains("wrong phase");
        check(wpFlag, "wrong phase is a validation issue");
        GameLabEngine.Model dp = new GameLabEngine.Model();
        dp.pos.get("transDef").put(6, new int[]{30, 32}); dp.pos.get("transDef").put(7, new int[]{30, 32});
        check(GameLabEngine.duplicateSpots(dp).size() == 1, "two players on one spot detected");
        check(GameLabEngine.validate(new GameLabEngine.Model()).size() == 1 && GameLabEngine.validate(new GameLabEngine.Model())[0][0].equals("high"), "empty model reports one blocking issue");
        check(!GameLabEngine.readyForSimulation(new GameLabEngine.Model()), "empty model is not ready");
        GameLabEngine.Model rd = new GameLabEngine.Model();
        rd.add("buildUp", "goalKick", "playThrough"); rd.add("defend", "backPass", "dropBlock");
        check(GameLabEngine.readyForSimulation(rd), "build-up plus defence is ready to simulate");
        boolean spFlag = false; for (String[] f : GameLabEngine.critique(rd, -1)) spFlag |= f[1].contains("set-piece");
        check(spFlag, "sparring flags a missing set-piece plan");
        String challenge = GameLabEngine.summaryWithChallenge(cf, -1);
        check(challenge.contains("One trigger") && challenge.contains("Open questions") && challenge.endsWith("Do not praise the model."), "Coach K challenge carries validation and open questions");
        check(GameLabEngine.summary(cf, -1).contains("Challenge my thinking: what will an opponent do to exploit this?"), "plain summary unchanged");
        // deepening (3 Dec 2026): six more scenarios, groups, assessed practice
        check(GameLabEngine.withTag("set-piece").size() == 4, "four set-piece scenarios");
        check(GameLabEngine.withTag("red-card").size() == 3, "three red-card scenarios");
        check(GameLabEngine.withTag("game-state").size() == 3, "three game-state scenarios");
        check(GameLabEngine.withTag("nope").isEmpty(), "unknown tag matches nothing");
        GameLabEngine.Model ss = new GameLabEngine.Model();
        ss.add("setPiece", "setPieceFor", "switchPlay"); ss.roles.get("setPiece").put(9, "setPieceTaker");
        ss.roles.get("attack").put(5, "holdingSix");
        check(get(ss, "sp-short").status.equals("covered"), "second set-piece routine with taker and cover is covered");
        GameLabEngine.Model sf = new GameLabEngine.Model();
        sf.add("setPiece", "setPieceAgainst", "manMark"); sf.roles.get("setPiece").put(3, "coverDefender");
        sf.add("transAtt", "ballWon", "directCounter");
        check(get(sf, "sp-flick").status.equals("covered"), "near-post flick covered by marking, far-post guard and outlet");
        GameLabEngine.Model ra = new GameLabEngine.Model();
        ra.add("attack", "wideReceiver", "overload"); ra.add("buildUp", "goalKick", "longBall");
        check(get(ra, "red-attack").status.equals("covered"), "ten men can still create and relieve pressure");
        GameLabEngine.Model rd2 = new GameLabEngine.Model();
        rd2.add("defend", "backPass", "dropBlock"); rd2.add("buildUp", "goalKick", "longBall");
        rd2.add("setPiece", "setPieceAgainst", "zonalMark");
        check(get(rd2, "red-defend").status.equals("covered"), "ten men protecting a lead with a set-piece plan is covered");
        GameLabEngine.Model ch = new GameLabEngine.Model();
        ch.add("attack", "wideReceiver", "overload"); ch.add("defend", "backPass", "press");
        ch.add("setPiece", "setPieceFor", "crowdBox");
        check(get(ch, "chase-80").status.equals("covered"), "chasing late has a way through, a press and a set-piece route");
        check(get(new GameLabEngine.Model(), "chase-80").status.equals("exposed"), "empty model has no chasing gear");
        GameLabEngine.Model pr2 = new GameLabEngine.Model();
        pr2.add("defend", "backPass", "dropBlock"); pr2.add("buildUp", "goalKick", "longBall");
        pr2.add("setPiece", "setPieceAgainst", "manMark");
        check(get(pr2, "protect-20").status.equals("covered"), "protecting a two-goal lead with a set-piece plan is covered");
        GameLabEngine.Model empty = new GameLabEngine.Model();
        GameLabEngine.AssessedRun ar = GameLabEngine.assess(empty, GameLabEngine.SCENARIOS.get(0));
        check(!ar.passed && ar.highIssues == 1 && ar.verdict().contains("No answer"), "empty model fails assessment with a blocking issue");
        check(ar.checksTotal == 3 && ar.checksPassed == 0, "assessed run counts its checks");
        GameLabEngine.AssessedRun ok = GameLabEngine.assess(m, GameLabEngine.SCENARIOS.get(0));
        check(ok.passed && ok.highIssues == 0 && ok.verdict().contains("Passed"), "answered model with no blocking issue passes");
        check(ok.summaryLine().contains("3/3 checks") && ok.summaryLine().contains("no blocking issues"), "assessed summary line reads the verdict");
        GameLabEngine.Model conflicted = new GameLabEngine.Model();
        conflicted.add("buildUp", "goalKick", "playThrough"); conflicted.add("buildUp", "keeperHolds", "longBall");
        conflicted.add("defend", "backPass", "press"); conflicted.add("defend", "backPass", "dropBlock");
        GameLabEngine.AssessedRun bad = GameLabEngine.assess(conflicted, GameLabEngine.SCENARIOS.get(0));
        check("covered".equals(bad.result.status) && !bad.passed && bad.highIssues == 1, "answered but self-contradicting model does not pass");
        check(bad.verdict().contains("blocking issue"), "contradiction verdict names the blocking issue");
        GameLabEngine.AssessedRun na = GameLabEngine.assess(empty, GameLabEngine.SCENARIOS.get(4));
        check("na".equals(na.result.status) && !na.passed && na.verdict().contains("does not apply"), "not-applicable run is neither passed nor failed");
        List<GameLabEngine.AssessedRun> all = GameLabEngine.assessAll(empty);
        check(all.size() == 21 && GameLabEngine.passedCount(all) == 0, "full assessed run over an empty model passes nothing");
        check(GameLabEngine.applicableCount(all) == 20, "one scenario does not apply to an empty model");
        // deepening 4 (4 Dec 2026): six more scenarios in two new groups, a focus per scenario,
        // and the sparring partner attacking the weakest phase.
        check(GameLabEngine.withTag("transition").size() == 3, "three transition scenarios");
        check(GameLabEngine.withTag("build-up").size() == 3, "three build-up scenarios");
        check(GameLabEngine.withTag("set-piece").size() == 4, "set-piece group unchanged");
        for (GameLabEngine.Scenario s : GameLabEngine.SCENARIOS) {
            check(s.focus != null && GameLabEngine.indexOf(GameLabEngine.PHASES, s.focus) >= 0, "every scenario has a phase focus: " + s.id);
        }
        check(GameLabEngine.scenarioById("tr-win") != null && GameLabEngine.scenarioById("nope") == null, "scenario lookup by id");
        GameLabEngine.Model tw = new GameLabEngine.Model();
        tw.add("transAtt", "ballWon", "directCounter"); tw.roles.get("transAtt").put(8, "widePlayer"); tw.roles.get("transAtt").put(6, "holdingSix");
        check(get(tw, "tr-win").status.equals("covered"), "winning it high with width and cover is covered");
        check(get(new GameLabEngine.Model(), "tr-win").status.equals("exposed"), "empty model has no answer when it wins it high");
        GameLabEngine.Model tl = new GameLabEngine.Model();
        tl.add("transDef", "ballLoss", "counterPress"); tl.roles.get("transDef").put(6, "holdingSix"); tl.roles.get("buildUp").put(0, "sweeperKeeper");
        check(get(tl, "tr-lose-deep").status.equals("covered"), "losing it deep with a press, cover and sweeping keeper is covered");
        GameLabEngine.Model ts = new GameLabEngine.Model();
        ts.add("transDef", "ballLoss", "counterPress"); ts.roles.get("transDef").put(6, "ballWinner"); ts.roles.get("transDef").put(5, "holdingSix");
        check(get(ts, "tr-second").status.equals("covered"), "second ball with a press, a ball-winner and cover is covered");
        GameLabEngine.Model bt = new GameLabEngine.Model();
        bt.add("buildUp", "goalKick", "switchPlay"); bt.add("buildUp", "keeperHolds", "playThrough"); bt.roles.get("buildUp").put(1, "invertedFB");
        check(get(bt, "bu-trap").status.equals("covered"), "trapped wide with a switch, a keeper option and help inside is covered");
        GameLabEngine.Model bp = new GameLabEngine.Model();
        bp.add("buildUp", "goalKick", "longBall"); bp.add("buildUp", "keeperHolds", "switchPlay"); bp.roles.get("buildUp").put(5, "holdingSix");
        check(get(bp, "bu-pivot").status.equals("covered"), "marked pivot with a bypass, a named pivot and a switch is covered");
        GameLabEngine.Model bi = new GameLabEngine.Model();
        bi.add("buildUp", "goalKick", "playThrough"); bi.add("buildUp", "keeperHolds", "switchPlay"); bi.roles.get("buildUp").put(5, "holdingSix");
        check(get(bi, "bu-invite").status.equals("covered"), "invited centre-backs with a way through, cover and a switch is covered");
        // Trigger fit widened only where the moment can happen while attacking: a wide ball and
        // an opponent overload. A back pass or a poor touch still cannot happen while we have it.
        check(GameLabEngine.triggerFitsPhase("attack", "wideReceiver") && GameLabEngine.triggerFitsPhase("attack", "opponentOverload"), "wide ball and overload fit attack");
        check(!GameLabEngine.triggerFitsPhase("attack", "backPass") && !GameLabEngine.triggerFitsPhase("attack", "poorTouch"), "opponent back pass and poor touch do not fit attack");
        check(GameLabEngine.wrongPhasePrinciples(bi).isEmpty(), "a build-up model answering the invitation is not wrong-phase");
        // Weakest phase: a model strong in build-up only. Set pieces score highest (four
        // situations, ten failed checks, nothing written there), so they are the weakest phase —
        // the analysis counts the model's own record, it does not guess. Note the model also
        // carries a trigger conflict in build-up (goal kick answered two ways); that is a
        // validation issue, and the phase report counts scenario checks, not validation.
        GameLabEngine.Model strong = new GameLabEngine.Model();
        strong.add("buildUp", "goalKick", "playThrough"); strong.add("buildUp", "keeperHolds", "longBall"); strong.add("buildUp", "goalKick", "switchPlay");
        strong.roles.get("buildUp").put(1, "invertedFB"); strong.roles.get("buildUp").put(5, "holdingSix");
        check(GameLabEngine.weakestPhase(strong).equals("setPiece"), "weakest phase is set pieces when only build-up is written");
        check(GameLabEngine.weakestPhaseLine(strong).contains("Set pieces"), "weakest-phase line names set pieces");
        GameLabEngine.PhaseReport bu = null;
        for (GameLabEngine.PhaseReport r : GameLabEngine.phaseReports(strong)) if ("buildUp".equals(r.phase)) bu = r;
        check(bu != null && bu.checksTotal == 12 && bu.checksPassed == 12, "build-up answers all twelve of its checks");
        boolean weakestFlag = false;
        for (String[] f : GameLabEngine.critique(strong, -1)) weakestFlag |= f[1].contains("Weakest phase");
        check(weakestFlag, "sparring flags the weakest phase");
        check(GameLabEngine.summaryWithChallenge(strong, -1).contains("Weakest phase"), "Coach K challenge names the weakest phase");
        check(GameLabEngine.weakestPhase(new GameLabEngine.Model()).equals("defend"), "empty model is weakest in defence");
        check(GameLabEngine.weakestPhaseLine(new GameLabEngine.Model()).contains("Weakest phase: Defend"), "empty-model weakest-phase line names defence");
        System.out.println(n + "/" + n + " passed");
    }
}
