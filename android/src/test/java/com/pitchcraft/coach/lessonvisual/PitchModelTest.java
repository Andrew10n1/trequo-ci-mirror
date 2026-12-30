package com.pitchcraft.coach.lessonvisual;
import com.pitchcraft.coach.lessonvisual.PitchModel.*;
public class PitchModelTest {
    static int pass = 0, fail = 0;
    static void t(String n, boolean b) { if (b) pass++; else { fail++; System.out.println("FAIL " + n); } }
    static boolean throwsIae(Runnable r) { try { r.run(); return false; } catch (IllegalArgumentException e) { return true; } }
    public static void main(String[] a) {
        t("aspect 105/68", Math.abs(PitchModel.ASPECT - 105.0 / 68.0) < 1e-9);
        t("pt bounds enforced", throwsIae(() -> new Pt(1.1, .5)) && throwsIae(() -> new Pt(.5, -0.1)));
        t("lerp midpoint + clamp", new Pt(0, 0).lerp(new Pt(1, 1), .5).equals(new Pt(.5, .5))
            && new Pt(0, 0).lerp(new Pt(1, 1), 2).equals(new Pt(1, 1)));
        t("distance metres anisotropic", Math.abs(new Pt(0, .5).distanceM(new Pt(1, .5)) - 105) < 1e-6
            && Math.abs(new Pt(.5, 0).distanceM(new Pt(.5, 1)) - 68) < 1e-6);
        t("marker label <=3", throwsIae(() -> new Marker("x", Team.HOME, new Pt(.5, .5), "LONG", false)));
        t("zero arrow rejected", throwsIae(() -> new Arrow(new Pt(.5, .5), new Pt(.5, .5), ArrowKind.PASS, "")));
        t("run/press dashed, pass solid", new Arrow(new Pt(0,0), new Pt(1,1), ArrowKind.RUN, "").dashed()
            && !new Arrow(new Pt(0,0), new Pt(1,1), ArrowKind.PASS, "").dashed());
        Frame f = PitchModel.sampleFrame();
        t("sample 11v11", f.markers().size() == 22);
        t("duplicate ids rejected", throwsIae(() -> new Frame(
            java.util.List.of(f.markers().get(0), f.markers().get(0)),
            java.util.List.of(), java.util.List.of(), "x")));
        t("caption budget enforced", throwsIae(() -> new Frame(
            java.util.List.of(), java.util.List.of(), java.util.List.of(), "x".repeat(65))));
        String summary = f.accessibilitySummary();
        t("a11y summary counts+caption", summary.contains("11 home") && summary.contains("11 away")
            && summary.contains("Switch to the far winger"));
        t("penalty box geometry", Math.abs(PitchModel.penaltyBox(true).x1() - 16.5 / 105) < 1e-9
            && Math.abs(PitchModel.penaltySpot(true).x() - 11.0 / 105) < 1e-9);
        t("thirds partition", PitchModel.third(0).x1() == PitchModel.third(1).x0()
            && PitchModel.third(2).x1() == 1.0 && throwsIae(() -> PitchModel.third(3)));
        t("half-space contains", PitchModel.halfSpace(true).contains(new Pt(.5, .3))
            && !PitchModel.halfSpace(true).contains(new Pt(.5, .5)));
        Viewport vp = new Viewport(800, 600, 8);
        double[] px = vp.toPx(new Pt(.5, .5));
        t("viewport centre", Math.abs(px[0] - 400) < 1 && Math.abs(px[1] - 300) < 1);
        t("viewport roundtrip", vp.fromPx(px[0], px[1]).distanceM(new Pt(.5, .5)) < 0.1);
        t("viewport tap clamped", vp.fromPx(-100, 9999).equals(new Pt(0, 1)));
        t("viewport aspect kept", Math.abs(vp.pitchW() / vp.pitchH() - PitchModel.ASPECT) < 1e-9);
        System.out.println("PitchModelTest " + pass + "/" + (pass + fail));
        if (fail > 0) System.exit(1);
    }
}
