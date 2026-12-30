package com.pitchcraft.coach;

import java.util.List;

/** Plain-main checks (JDK17). Robolectric suite is merger gate. */
public final class LivePitchUpgradeTestChecks {
    @org.junit.Test public void laneChecksPass() { main(new String[0]); }
    static int passed = 0;
    static void check(boolean c, String name) {
        if (!c) throw new AssertionError(name);
        passed++; System.out.println("ok " + name);
    }
    public static void main(String[] args) {
        var d1 = List.of(new EventReplay.Dot(10, 40, true, true),
                         new EventReplay.Dot(90, 40, false, false));
        var d2 = List.of(new EventReplay.Dot(30, 40, true, true),
                         new EventReplay.Dot(70, 40, false, false));
        var e1 = new EventReplay.Event(0, "Pass", 10, 40, 30, 40, d1);
        var e2 = new EventReplay.Event(10, "Shot", 100, 40, 120, 40, d2);
        var replay = new EventReplay(EventReplay.Source.STATSBOMB, List.of(e2, e1));
        check(replay.eventCount() == 2, "sorted events");
        check(replay.honestyLabel().contains("Event data"), "honesty label");
        check(replay.notTrackingLabel().equals("Not tracking"), "not tracking");
        check(!replay.frameAt(0).interpolated(), "exact frame not interpolated");
        var mid = replay.frameAt(5);
        check(mid.interpolated(), "mid interpolated flagged");
        check(Math.abs(mid.dots().get(0).x() - 20) < 0.001, "interpolated x");
        check(replay.duration() == 10, "duration");
        var wyscout = new EventReplay(EventReplay.Source.WYSCOUT_CC_BY, List.of(e1));
        check(wyscout.honestyLabel().contains("CC BY"), "wyscout licence label");

        var net = new PassNetworkAnimation(List.of(
            new PassNetworkAnimation.Pass(1, "A", "B", 20, 40, 40, 40),
            new PassNetworkAnimation.Pass(2, "A", "B", 22, 42, 42, 42),
            new PassNetworkAnimation.Pass(3, "B", "C", 40, 40, 80, 40)));
        check(net.nodesAt(1).size() == 2, "reveal nodes early");
        check(net.nodesAt(3).size() == 3, "reveal nodes full");
        check(net.edgesAt(3, 2).size() == 1 && net.edgesAt(3, 2).get(0).count() == 2,
              "edge weight filter");
        check(net.edgesAt(1, 2).isEmpty(), "no edge before reveal");

        var mom = new PossessionMomentum(List.of(
            new EventReplay.Event(60, "Pass", 90, 40, 100, 40, null),
            new EventReplay.Event(120, "Pass", 95, 40, 105, 40, null),
            new EventReplay.Event(180, "Pass", 20, 40, 30, 40, null)), 5);
        check(Math.abs(mom.homeShareAt(3) - 2.0 / 3) < 0.001, "momentum share");
        check(mom.homeShareAt(0.5) == -1, "absent data -1");
        check(PossessionMomentum.shareLabel(-1).equals("—"), "absent renders dash");
        check(PossessionMomentum.shareLabel(0.62).equals("62%"), "share label");
        check(PossessionMomentum.goldMinute(67.9).equals("67"), "gold minute");
        var chapters = List.of(new PossessionMomentum.Chapter(0, "Press"),
                               new PossessionMomentum.Chapter(60, "Rest defence"));
        check(mom.chapterAt(chapters, 67).cue().equals("Rest defence"), "chapter sync");
        check(mom.timeline(1, 3).size() == 3, "timeline points");
        // Momentum honesty 2026-12-30: invalid inputs fail fast, the
        // share is territorial (events carry no team), counts and the
        // guided EN+DE reading state the sample size.
        check(mom.countsAt(3).finalThird() == 2 && mom.countsAt(3).total() == 3,
              "momentum counts disclosed");
        check(Math.abs(mom.territorialShareAt(3) - 2.0 / 3) < 0.001,
              "territorial share name");
        check(mom.reading(3, false).contains("2 of 3")
              && mom.reading(3, false).contains("not home possession")
              && mom.reading(3, false).contains("Next step"),
              "momentum reading EN guided");
        check(mom.reading(3, true).contains("2 von 3")
              && mom.reading(3, true).contains("nicht Ballbesitz")
              && mom.reading(3, true).contains("Nächster Schritt"),
              "momentum reading DE guided");
        check(mom.reading(0.5, false).startsWith("—")
              && mom.reading(0.5, true).startsWith("—"),
              "momentum no-data dash EN+DE");
        check(mom.chapterAt(List.of(chapters.get(1), chapters.get(0)), 67)
              .cue().equals("Rest defence"), "chapter order independent");
        check(throwsIae(() -> mom.homeShareAt(Double.NaN)), "NaN minute rejected");
        check(throwsIae(() -> PossessionMomentum.shareLabel(Double.NaN)),
              "NaN share not 0%");
        check(throwsIae(() -> PossessionMomentum.shareLabel(1.5)),
              "share above 1 rejected");
        check(throwsIae(() -> PossessionMomentum.goldMinute(
              Double.POSITIVE_INFINITY)), "infinite minute rejected");
        check(throwsIae(() -> new PossessionMomentum(List.of(
              new EventReplay.Event(60, "Pass", 90, 40, 100, 40, null)),
              Double.NaN)), "NaN window rejected");
        check(throwsIae(() -> new PossessionMomentum(List.of(
              new EventReplay.Event(Double.NaN, "Pass", 90, 40, 100, 40, null)),
              5)), "NaN event time rejected");
        check(throwsIae(() -> mom.timeline(0, 90)), "zero timeline step rejected");
        System.out.println(passed + "/" + passed + " passed");
    }

    static boolean throwsIae(Runnable r) {
        try { r.run(); return false; }
        catch (IllegalArgumentException e) { return true; }
    }
}
