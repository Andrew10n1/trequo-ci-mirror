package com.pitchcraft.coach.lessonvisual;
import com.pitchcraft.coach.lessonvisual.LessonScreenModel.*;
public class LessonScreenModelTest {
    static int pass = 0, fail = 0;
    static void t(String n, boolean b) { if (b) pass++; else { fail++; System.out.println("FAIL " + n); } }
    static boolean throwsIae(Runnable r) { try { r.run(); return false; } catch (IllegalArgumentException e) { return true; } }
    public static void main(String[] a) {
        Lesson lesson = LessonScreenModel.SAMPLE;
        for (State s : State.values()) {
            ScreenSpec spec = LessonScreenModel.specFor(s, lesson);
            t(s + " spec ok", spec.ok());
            t(s + " announcement", !spec.announcement().isBlank());
        }
        t("empty: no tabs/pitch, has CTA", !LessonScreenModel.specFor(State.EMPTY, lesson).showTabs()
            && LessonScreenModel.specFor(State.EMPTY, lesson).primaryAction().equals("Pick a problem"));
        t("loading: progress, no pitch", LessonScreenModel.specFor(State.LOADING, lesson).showProgress()
            && !LessonScreenModel.specFor(State.LOADING, lesson).showPitch());
        t("normal: tabs+pitch", LessonScreenModel.specFor(State.NORMAL, lesson).showTabs()
            && LessonScreenModel.specFor(State.NORMAL, lesson).showPitch());
        t("error: retry primary", LessonScreenModel.specFor(State.ERROR, lesson).primaryIsRetry()
            && LessonScreenModel.specFor(State.ERROR, lesson).primaryAction().equals("Try again"));
        t("normal needs lesson", throwsIae(() -> LessonScreenModel.specFor(State.NORMAL, null)));
        t("lesson text budget enforced", throwsIae(() -> new Lesson("x", "h".repeat(43), "cue", 5, Tab.WATCH, true, true)));
        t("tab availability", lesson.tabAvailable(Tab.BOARD) && lesson.tabAvailable(Tab.WATCH));
        Lesson noVideo = new Lesson("y", "Headline", "Cue.", 5, Tab.WATCH, true, false);
        t("first available skips missing video", noVideo.firstAvailableTab() == Tab.BOARD);
        var tabs = LessonScreenModel.tabBar(lesson, Tab.BOARD, 360);
        t("tab bar 4 plain tabs", tabs.size() == 4 && tabs.get(0).tab().label.equals("Watch"));
        t("all tabs >=48dp + described", tabs.stream().allMatch(TabSpec::ok));
        t("selected tab described", tabs.stream().filter(TabSpec::selected)
            .allMatch(x -> x.contentDescription().contains("selected")));
        t("narrow screen tabs still 48", LessonScreenModel.tabBar(lesson, Tab.WATCH, 120)
            .stream().allMatch(x -> x.touchWidthDp() >= 48 && x.touchHeightDp() >= 48));
        t("all contrast pairs AA", LessonScreenModel.CONTRAST_PAIRS.stream().allMatch(ContrastPair::ok));
        System.out.println("LessonScreenModelTest " + pass + "/" + (pass + fail));
        if (fail > 0) System.exit(1);
    }
}
