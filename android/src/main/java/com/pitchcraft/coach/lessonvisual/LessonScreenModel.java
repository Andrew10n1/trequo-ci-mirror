package com.pitchcraft.coach.lessonvisual;

import java.util.List;

/**
 * Lesson + tab screens — pure model (lane E). No Android imports.
 * One lesson, four plain tabs, four states (empty / loading / normal / error).
 * The Android factory {@code LessonScreens} renders exactly this spec with
 * programmatic Views; SVG mocks render the same states for review.
 */
public final class LessonScreenModel {
    private LessonScreenModel() {}

    public enum State { EMPTY, LOADING, NORMAL, ERROR }

    /** Plain labels, one job each. Board = tactical animation, Try = your call. */
    public enum Tab {
        WATCH("Watch"), BOARD("Board"), TRY("Try it"), CHECK("Check");
        public final String label;
        Tab(String label) { this.label = label; }
    }

    public record Lesson(String id, String headline, String cue, int minutes,
                         Tab startTab, boolean hasBoard, boolean hasVideo) {
        public Lesson {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("lesson id required");
            if (!UiUxSpec.textOk(headline, cue))
                throw new IllegalArgumentException("headline/cue over text budget");
            if (minutes <= 0 || minutes > 60) throw new IllegalArgumentException("minutes 1..60");
            if (startTab == null) startTab = Tab.WATCH;
        }
        public boolean tabAvailable(Tab t) {
            return switch (t) {
                case WATCH -> hasVideo;
                case BOARD -> hasBoard;
                case TRY, CHECK -> true;
            };
        }
        /** First available tab at/after the preferred start tab. */
        public Tab firstAvailableTab() {
            Tab[] tabs = Tab.values();
            for (int i = startTab.ordinal(); i < tabs.length; i++)
                if (tabAvailable(tabs[i])) return tabs[i];
            for (Tab t : tabs) if (tabAvailable(t)) return t;
            return Tab.TRY;
        }
    }

    /** What one state shows: message, primary action, whether pitch/tabs render. */
    public record ScreenSpec(State state, String headline, String cue, String primaryAction,
                             boolean showTabs, boolean showPitch, boolean showProgress,
                             boolean primaryIsRetry) {
        public boolean ok() {
            return UiUxSpec.textOk(headline, cue)
                && primaryAction != null && !primaryAction.isBlank()
                && primaryAction.length() <= UiUxSpec.LABEL_MAX_CHARS;
        }
        /** Screen-reader announcement when the state changes. */
        public String announcement() {
            return switch (state) {
                case EMPTY -> headline + ". " + cue;
                case LOADING -> "Loading lesson.";
                case NORMAL -> headline + ". " + cue;
                case ERROR -> "Something went wrong. " + cue;
            };
        }
    }

    public static ScreenSpec specFor(State state, Lesson lesson) {
        return switch (state) {
            case EMPTY -> new ScreenSpec(state, "No lesson yet",
                "Pick a problem and your first lesson lands here.",
                "Pick a problem", false, false, false, false);
            case LOADING -> new ScreenSpec(state, "Loading your lesson",
                "One moment — setting up the board.",
                "Cancel", false, false, true, false);
            case NORMAL -> {
                if (lesson == null) throw new IllegalArgumentException("NORMAL needs a lesson");
                yield new ScreenSpec(state, lesson.headline(), lesson.cue(),
                    "Start lesson", true, lesson.hasBoard(), false, false);
            }
            case ERROR -> new ScreenSpec(state, "Lesson did not load",
                "Check your connection, then try again.",
                "Try again", false, false, false, true);
        };
    }

    public static final Lesson SAMPLE = new Lesson(
        "switch-cutback-01", "Switch, drive, cutback",
        "Move the block, then attack the far lane.", 6, Tab.BOARD, true, true);

    /** Tab bar spec: every tab is a >=48dp touch target, selected never colour-only. */
    public record TabSpec(Tab tab, boolean selected, boolean enabled,
                          int touchWidthDp, int touchHeightDp, String contentDescription) {
        public boolean ok() {
            return UiUxSpec.touchOk(touchWidthDp, touchHeightDp)
                && contentDescription != null && !contentDescription.isBlank();
        }
    }

    public static List<TabSpec> tabBar(Lesson lesson, Tab selected, int screenWidthDp) {
        int w = Math.max(UiUxSpec.MIN_TOUCH_DP, screenWidthDp / Tab.values().length);
        return java.util.Arrays.stream(Tab.values()).map(t -> new TabSpec(
            t, t == selected, lesson.tabAvailable(t), w, UiUxSpec.MIN_TOUCH_DP,
            t.label + (t == selected ? ", selected" : "") + (lesson.tabAvailable(t) ? "" : ", unavailable")
        )).toList();
    }

    /** Contrast pairs the screens actually use — all must pass AA for text. */
    public record ContrastPair(String name, int fg, int bg, boolean largeOnly) {
        public boolean ok() {
            return largeOnly ? UiUxSpec.largeContrastOk(fg, bg) : UiUxSpec.textContrastOk(fg, bg);
        }
    }
    public static final List<ContrastPair> CONTRAST_PAIRS = List.of(
        new ContrastPair("type on ground", UiUxSpec.TYPE, UiUxSpec.GROUND, false),
        new ContrastPair("type on raised", UiUxSpec.TYPE, UiUxSpec.GROUND_RAISED, false),
        new ContrastPair("accent on ground", UiUxSpec.ACCENT, UiUxSpec.GROUND, false),
        new ContrastPair("on-accent on accent", UiUxSpec.ON_ACCENT, UiUxSpec.ACCENT, false),
        new ContrastPair("type on pitch", UiUxSpec.TYPE, UiUxSpec.PITCH, false),
        new ContrastPair("type on pitch deep", UiUxSpec.TYPE, UiUxSpec.PITCH_DEEP, false),
        new ContrastPair("accent on pitch", UiUxSpec.ACCENT, UiUxSpec.PITCH, false));
}
