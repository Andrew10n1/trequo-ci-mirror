package com.pitchcraft.coach.tracking;

import com.pitchcraft.coach.tracking.ReplayAnnotations.Kind;

/** Plain main-style test, run with javac and java (no Android or Robolectric needed). */
public class ReplayAnnotationsTest {
    @org.junit.Test public void laneChecksPass() { main(new String[0]); }
    static int pass = 0, fail = 0;
    static void t(String n, boolean b) { if (b) pass++; else { fail++; System.out.println("FAIL " + n); } }
    static boolean throwsIae(Runnable r) { try { r.run(); return false; } catch (IllegalArgumentException e) { return true; } }

    static final double[][] ARROW = {{-10, 0}, {5, 3}};

    public static void main(String[] a) {
        ReplayAnnotations r = new ReplayAnnotations(100);
        r.add(Kind.ARROW, 10, 20, ARROW, "press");
        t("visible inside range", r.visibleAt(15).size() == 1);
        t("range is inclusive at both ends", r.visibleAt(10).size() == 1 && r.visibleAt(20).size() == 1);
        t("hidden outside range", r.visibleAt(9).isEmpty() && r.visibleAt(21).isEmpty());
        t("describe shows label", r.describeAt(15).equals("arrow press"));
        t("describe empty frame", r.describeAt(50).equals("no drawings at this frame"));

        ReplayAnnotations q = new ReplayAnnotations(100);
        double[][] pts = {{0, 0}, {1, 1}};
        q.add(Kind.LINE, 0, 99, pts, "");
        pts[0][0] = 40; // caller mutates its array after adding
        t("stored points are copied", q.visibleAt(0).get(0).points.get(0)[0] == 0);
        t("stored points are unmodifiable", throwsUoe(() -> q.visibleAt(0).get(0).points.add(new double[] {0, 0})));

        t("range past clip rejected", throwsIae(() -> r.add(Kind.LINE, 0, 100, ARROW, "")));
        t("reversed range rejected", throwsIae(() -> r.add(Kind.LINE, 5, 4, ARROW, "")));
        t("negative start rejected", throwsIae(() -> r.add(Kind.LINE, -1, 4, ARROW, "")));
        t("one point rejected", throwsIae(() -> r.add(Kind.LINE, 0, 1, new double[][] {{0, 0}}, "")));
        t("NaN rejected", throwsIae(() -> r.add(Kind.LINE, 0, 1, new double[][] {{Double.NaN, 0}, {1, 1}}, "")));
        t("circle needs exactly two points", throwsIae(() -> r.add(Kind.CIRCLE, 0, 1, new double[][] {{0, 0}, {1, 1}, {2, 2}}, "")));
        t("long label rejected", throwsIae(() -> r.add(Kind.LINE, 0, 1, ARROW, "x".repeat(41))));
        int before = r.size();
        t("blank label allowed", !throwsIae(() -> r.add(Kind.LINE, 0, 1, ARROW, "   ")) && r.size() == before + 1);

        t("undo removes last", r.undo() && r.size() == before && r.undo() && r.size() == before - 1);
        while (r.undo()) { }
        t("undo on empty returns false", !r.undo() && r.size() == 0);
        r.add(Kind.CIRCLE, 3, 4, new double[][] {{0, 0}, {2, 0}}, "");
        r.clear();
        t("clear empties", r.size() == 0);

        ReplayAnnotations full = new ReplayAnnotations(10);
        for (int i = 0; i < ReplayAnnotations.MAX_STROKES; i++) full.add(Kind.LINE, 0, 9, ARROW, "");
        t("budget enforced", throwsIae(() -> full.add(Kind.LINE, 0, 9, ARROW, "")));

        t("empty clip rejected", throwsIae(() -> new ReplayAnnotations(0)));

        System.out.println("ReplayAnnotationsTest " + pass + "/" + (pass + fail));
        // Lane F-01: AssertionError, not a process exit (exit kills the JUnit fork).
        if (fail > 0) throw new AssertionError(fail + " ReplayAnnotations checks failed");
    }

    static boolean throwsUoe(Runnable r) { try { r.run(); return false; } catch (UnsupportedOperationException e) { return true; } }
}
