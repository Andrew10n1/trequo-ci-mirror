package com.pitchcraft.coach.tracking;

/** Plain main-style test, run with javac and java (no Android or Robolectric needed). */
public class ReplayPlaybackTest {
    @org.junit.Test public void laneChecksPass() { main(new String[0]); }
    static int pass = 0, fail = 0;
    static void t(String n, boolean b) { if (b) pass++; else { fail++; System.out.println("FAIL " + n); } }

    public static void main(String[] a) {
        // Even 25 fps spacing at 1x is 40 ms, from timestamps not the fps field.
        t("even spacing", ReplayPlayback.delayMillis(10.0, 10.04, 25.0, 1.0) == 40L);
        // Sparse usable frames (unusable ones removed) keep real time: 0.4 s gap.
        t("sparse gap keeps real time",
                ReplayPlayback.delayMillis(10.0, 10.4, 25.0, 1.0) == 400L);
        // Speed scales the real gap both ways.
        t("half speed doubles", ReplayPlayback.delayMillis(10.0, 10.4, 25.0, 0.5) == 800L);
        t("double speed halves", ReplayPlayback.delayMillis(10.0, 10.4, 25.0, 2.0) == 200L);
        // Loop wrap / non-increasing timestamps fall back to 1/fps.
        t("wrap falls back to fps", ReplayPlayback.delayMillis(90.0, 0.0, 25.0, 1.0) == 40L);
        t("equal timestamps fall back", ReplayPlayback.delayMillis(5.0, 5.0, 10.0, 1.0) == 100L);
        // Untrusted inputs never produce a stall or a busy loop.
        t("nan time falls back", ReplayPlayback.delayMillis(Double.NaN, 1.0, 25.0, 1.0) == 40L);
        t("bad fps falls back to 25", ReplayPlayback.delayMillis(5.0, 5.0, 0.0, 1.0) == 40L);
        t("bad speed treated as 1x", ReplayPlayback.delayMillis(10.0, 10.4, 25.0, 0.0) == 400L);
        // Period-break gaps are capped; high speed keeps a UI floor.
        t("long gap capped", ReplayPlayback.delayMillis(0.0, 900.0, 25.0, 0.25) == 2000L);
        t("floor at high speed", ReplayPlayback.delayMillis(10.0, 10.04, 25.0, 4.0) == 16L);

        System.out.println("ReplayPlaybackTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) throw new AssertionError(fail + " checks failed");
    }
}
