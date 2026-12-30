package com.pitchcraft.coach.lessonvisual;
public class UiUxSpecTest {
    static int pass = 0, fail = 0;
    static void t(String n, boolean b) { if (b) pass++; else { fail++; System.out.println("FAIL " + n); } }
    public static void main(String[] a) {
        // Palette + shape per owner brief 16 Dec 2026
        t("ground violet", UiUxSpec.GROUND == 0xFF201438);
        t("type", UiUxSpec.TYPE == 0xFFF3EDF8);
        t("accent", UiUxSpec.ACCENT == 0xFFB896FF);
        t("radii 6/4", UiUxSpec.RADIUS_CARD_DP == 6 && UiUxSpec.RADIUS_CHIP_DP == 4);
        // Gradients/glow ALLOWED (ban removed) with guardrails
        t("gradient allowed AA stops", UiUxSpec.decorativeAllowed(UiUxSpec.Decor.GRADIENT,
            UiUxSpec.TYPE, new int[]{UiUxSpec.GROUND, UiUxSpec.GROUND_RAISED}, false));
        t("glow allowed", UiUxSpec.decorativeAllowed(UiUxSpec.Decor.GLOW,
            UiUxSpec.TYPE, new int[]{UiUxSpec.PITCH, UiUxSpec.PITCH_DEEP}, false));
        t("gradient rejected if a stop breaks AA", !UiUxSpec.decorativeAllowed(UiUxSpec.Decor.GRADIENT,
            UiUxSpec.TYPE, new int[]{UiUxSpec.GROUND, 0xFFFFFFFF}, false));
        t("glow never sole state signal", !UiUxSpec.decorativeAllowed(UiUxSpec.Decor.GLOW,
            UiUxSpec.TYPE, new int[]{UiUxSpec.GROUND}, true));
        t("gradient needs 2 stops", UiUxSpec.gradientOk(new int[]{1, 2}) && !UiUxSpec.gradientOk(new int[]{1}));
        // Reduced motion: instant/step, NOT fade-only; change still shown
        t("reduced decorative dropped", UiUxSpec.presentation(true, UiUxSpec.MotionKind.DECORATIVE)
            == UiUxSpec.Presentation.DROPPED);
        t("reduced instructional step-through", UiUxSpec.presentation(true, UiUxSpec.MotionKind.INSTRUCTIONAL)
            == UiUxSpec.Presentation.STEP_THROUGH);
        t("reduced feedback instant cut", UiUxSpec.presentation(true, UiUxSpec.MotionKind.ESSENTIAL_FEEDBACK)
            == UiUxSpec.Presentation.INSTANT_CUT);
        t("normal motion animated", UiUxSpec.presentation(false, UiUxSpec.MotionKind.INSTRUCTIONAL)
            == UiUxSpec.Presentation.ANIMATED);
        t("no fade-only presentation exists", java.util.Arrays.stream(UiUxSpec.Presentation.values())
            .noneMatch(p -> p.name().contains("FADE")));
        t("reduced duration 0 not capped fade", UiUxSpec.durationMs(true, UiUxSpec.MotionKind.INSTRUCTIONAL, 220) == 0);
        t("normal duration kept", UiUxSpec.durationMs(false, UiUxSpec.MotionKind.INSTRUCTIONAL, 220) == 220);
        t("instructional change still shown reduced", UiUxSpec.changeStillShown(true, UiUxSpec.MotionKind.INSTRUCTIONAL));
        t("decorative change may drop", !UiUxSpec.changeStillShown(true, UiUxSpec.MotionKind.DECORATIVE));
        // Motion basics kept
        t("motion UI <300", UiUxSpec.motionOk(UiUxSpec.ENTER_MS, false) && !UiUxSpec.motionOk(400, false));
        t("exit faster than enter", UiUxSpec.EXIT_MS < UiUxSpec.ENTER_MS);
        t("press scale subtle, never 0", UiUxSpec.PRESS_SCALE >= 0.95 && UiUxSpec.ENTER_FROM_SCALE >= 0.9);
        // Accessibility
        t("touch 48", UiUxSpec.MIN_TOUCH_DP == 48 && UiUxSpec.touchOk(48, 48) && !UiUxSpec.touchOk(47, 48));
        t("meta >=14sp, pitchside >=20", UiUxSpec.MIN_META_SP >= 14 && UiUxSpec.CUE_PITCHSIDE_MIN_SP >= 20);
        t("type on ground AA+", UiUxSpec.contrastRatio(UiUxSpec.TYPE, UiUxSpec.GROUND) >= 7);
        t("accent on ground AA text", UiUxSpec.textContrastOk(UiUxSpec.ACCENT, UiUxSpec.GROUND));
        t("on-accent on accent AA", UiUxSpec.textContrastOk(UiUxSpec.ON_ACCENT, UiUxSpec.ACCENT));
        t("type on pitch AA", UiUxSpec.textContrastOk(UiUxSpec.TYPE, UiUxSpec.PITCH)
            && UiUxSpec.textContrastOk(UiUxSpec.TYPE, UiUxSpec.PITCH_DEEP));
        t("contrast symmetric, max 21", Math.abs(UiUxSpec.contrastRatio(0xFF000000, 0xFFFFFFFF) - 21) < 0.1);
        t("text container sp+wrap", UiUxSpec.textContainerOk(true, false)
            && !UiUxSpec.textContainerOk(true, true) && !UiUxSpec.textContainerOk(false, false));
        t("font scale 2.0 supported", UiUxSpec.MAX_FONT_SCALE_SUPPORTED >= 2.0);
        // Kept rules
        t("text budget", UiUxSpec.textOk("Hold it", "One cue.") && !UiUxSpec.textOk("x", "a\n\nb"));
        t("hero cap", UiUxSpec.heroOk(0.32) && !UiUxSpec.heroOk(0.55));
        t("unverified photos hidden", java.util.Arrays.stream(UiUxSpec.SLOTS).noneMatch(UiUxSpec.PhotoSlot::show));
        t("nav plain one-home", UiUxSpec.navOk(new String[]{"Heute", "Analyse", "My team", "Plan", "Coach K"}));
        System.out.println("UiUxSpecTest " + pass + "/" + (pass + fail));
        if (fail > 0) System.exit(1);
    }
}
