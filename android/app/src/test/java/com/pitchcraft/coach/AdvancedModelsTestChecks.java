package com.pitchcraft.coach;


/** Plain-main checks (JDK17 lane harness); merger ports to JUnit/Robolectric. */
public final class AdvancedModelsTestChecks {
    @org.junit.Test public void laneChecksPass() { main(new String[0]); }
    static int passed;
    static void ok(boolean c, String name) {
        if (!c) throw new AssertionError(name);
        passed++;
    }
    static void throws_(Runnable r, String name) {
        try { r.run(); } catch (RuntimeException e) { passed++; return; }
        throw new AssertionError("expected throw: " + name);
    }

    public static void main(String[] a) {
        // D-25 (solve-partials 2026-12-22): XtGrid/ActionValue duplicate
        // engines deleted; ExpectedThreat/VaepModel are the single surface
        // engines and carry their own tests (DataSolvePartialsTest).

        // SetPieceModel: prior labelled, measured replaces, thin flagged
        SetPieceModel sp = new SetPieceModel("Wyscout CC BY");
        ok(!sp.measured(SetPieceModel.Routine.CORNER_INSWING), "prior unmeasured");
        ok(sp.badge(SetPieceModel.Routine.CORNER_INSWING).contains("assumed"),
                "prior badge assumed");
        ok(sp.expectedGoals(SetPieceModel.Routine.PENALTY) > 0.7, "penalty prior");
        for (int i = 0; i < 200; i++)
            sp.record(SetPieceModel.Routine.CORNER_INSWING, i < 10 ? 0.5 : 0);
        ok(sp.measured(SetPieceModel.Routine.CORNER_INSWING), "measured after record");
        ok(Math.abs(sp.expectedGoals(SetPieceModel.Routine.CORNER_INSWING)
                - 0.025) < 1e-9, "measured mean");
        ok(sp.badge(SetPieceModel.Routine.CORNER_INSWING).contains("n=200"),
                "measured badge n");
        ok(!sp.thin(SetPieceModel.Routine.CORNER_INSWING), "n=200 not thin");
        sp.record(SetPieceModel.Routine.FK_WIDE, 0.2);
        ok(sp.thin(SetPieceModel.Routine.FK_WIDE), "n=1 thin");
        ok(sp.best() == SetPieceModel.Routine.PENALTY, "best routine");
        throws_(() -> sp.record(SetPieceModel.Routine.FK_WIDE, 2), "xG range");
        throws_(() -> new SetPieceModel(""), "source required");

        // GuidedModelRead: commit before reveal, cue budget, scaffold fade
        GuidedModelRead g = new GuidedModelRead("Where is threat building?",
                0.42, "n=87");
        ok(g.cue(GuidedModelRead.Scaffold.FULL).length() > 0, "cue guided");
        ok(g.cue(GuidedModelRead.Scaffold.NONE).isEmpty(), "cue fades");
        throws_(() -> g.reveal(0.1, 0.3), "no reveal before commit");
        g.commit(GuidedModelRead.Band.HIGH);
        ok(g.reveal(0.1, 0.3) == GuidedModelRead.Band.HIGH, "reveal band");
        ok(g.correct(0.1, 0.3), "correct call");
        ok(g.revealLine().contains("n=87"), "badge in reveal");
        throws_(() -> new GuidedModelRead("one two three four five six seven",
                0.1, "n=1"), "cue word budget");
        throws_(() -> new GuidedModelRead("Cue here", 0.1, " "), "badge required");
        ok(GuidedModelRead.scaffoldFor(0) == GuidedModelRead.Scaffold.FULL,
                "scaffold full new");
        ok(GuidedModelRead.scaffoldFor(3) == GuidedModelRead.Scaffold.CUE_ONLY,
                "scaffold cue at 3");
        ok(GuidedModelRead.scaffoldFor(8) == GuidedModelRead.Scaffold.NONE,
                "scaffold none at 8");

        System.out.println("AdvancedModelsTest: " + passed + " checks passed");
    }
}
