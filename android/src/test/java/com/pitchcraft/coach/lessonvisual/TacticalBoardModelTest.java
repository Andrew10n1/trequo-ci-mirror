package com.pitchcraft.coach.lessonvisual;
import com.pitchcraft.coach.lessonvisual.TacticalBoardModel.*;
public class TacticalBoardModelTest {
    static int pass = 0, fail = 0;
    static void t(String n, boolean b) { if (b) pass++; else { fail++; System.out.println("FAIL " + n); } }
    static boolean throwsIae(Runnable r) { try { r.run(); return false; } catch (IllegalArgumentException e) { return true; } }
    public static void main(String[] a) {
        BoardAnimation anim = TacticalBoardModel.sampleAnimation();
        t("3 keyframes 3200ms", anim.keyframeCount() == 3 && anim.durationMs() == 3200);
        t("needs >=2 keyframes", throwsIae(() -> new BoardAnimation("x",
            java.util.List.of(new Keyframe(0, PitchModel.sampleFrame())))));
        t("first keyframe at 0", throwsIae(() -> new BoardAnimation("x", java.util.List.of(
            new Keyframe(10, PitchModel.sampleFrame()), new Keyframe(20, PitchModel.sampleFrame())))));
        t("keyframes increasing", throwsIae(() -> new BoardAnimation("x", java.util.List.of(
            new Keyframe(0, PitchModel.sampleFrame()), new Keyframe(0, PitchModel.sampleFrame())))));
        // Interpolation: striker h9 moves .62->.76 in segment 1; mid-time eased .5
        var mid = anim.sample(800, false);
        t("interpolated halfway", Math.abs(mid.marker("h9").at().x() - 0.69) < 0.01);
        t("caption is leaving-state mid-flight", mid.caption().contains("Switch to the far winger"));
        t("end frame exact", anim.sample(3200, false).caption().contains("First-time finish"));
        t("sample clamps", anim.sample(-50, false).equals(anim.sample(0, false))
            && anim.sample(99999, false).equals(anim.sample(3200, false)));
        // Reduced motion: snap to keyframe, change still shown, no interpolation
        var snapped = anim.sample(800, true);
        t("reduced snaps to keyframe 0", snapped.equals(anim.sample(0, false)));
        t("reduced at 1600 shows change", anim.sample(1600, true).caption().contains("cutback lane"));
        t("reduced final state reachable", anim.sample(3200, true).caption().contains("First-time finish"));
        t("easing endpoints", TacticalBoardModel.easeInOut(0) == 0 && TacticalBoardModel.easeInOut(1) == 1
            && Math.abs(TacticalBoardModel.easeInOut(.5) - .5) < 1e-9);
        // Change model
        Change c = TacticalBoardModel.diff(anim.sample(0, false), anim.sample(1600, false));
        t("diff finds moves sorted desc", !c.moves().isEmpty()
            && c.moves().get(0).distanceM() >= c.moves().get(c.moves().size() - 1).distanceM());
        t("diff caption+arrows changed", c.captionChanged() && c.arrowsChanged());
        t("diff describe plain words", c.describe().contains("moves") && c.describe().contains("m."));
        t("diff identity empty", TacticalBoardModel.diff(anim.sample(0, false), anim.sample(0, false)).isEmpty());
        // Playback normal
        Playback p = new Playback(anim, false);
        t("playback idle->playing", p.state() == PlayState.IDLE);
        p.play(); t("playing", p.state() == PlayState.PLAYING);
        t("tick advances", p.tick(1600) && p.positionMs() == 1600);
        p.pause(); t("pause holds", p.state() == PlayState.PAUSED && !p.tick(500) && p.positionMs() == 1600);
        p.play(); t("tick to finish", !p.tick(5000) && p.state() == PlayState.FINISHED && p.progress() == 1);
        p.restart(); t("restart", p.state() == PlayState.IDLE && p.positionMs() == 0);
        // Playback reduced: step-through only
        Playback r = new Playback(anim, true);
        t("reduced presentation step-through", r.presentation() == UiUxSpec.Presentation.STEP_THROUGH);
        r.play(); t("reduced play does not animate", r.state() != PlayState.PLAYING && r.positionMs() == 0);
        t("reduced tick no-op", !r.tick(1000) && r.positionMs() == 0);
        t("reduced next cuts instantly", r.next() && r.positionMs() == 1600
            && r.currentFrame().caption().contains("cutback lane"));
        t("reduced next to finish", r.next() && r.state() == PlayState.FINISHED
            && r.currentFrame().caption().contains("First-time finish"));
        t("reduced next at end false", !r.next());
        t("reduced previous steps back", r.previous() && r.positionMs() == 1600);
        r.seek(3000); t("reduced seek snaps to keyframe", r.positionMs() == 1600);
        System.out.println("TacticalBoardModelTest " + pass + "/" + (pass + fail));
        if (fail > 0) System.exit(1);
    }
}
