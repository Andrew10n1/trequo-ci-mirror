package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Guided worked-example surfaces (Lane 7, 2026-12-22): the in-lesson card
 * and the filterable example library. All logic lives in
 * {@link GuidedExample}; this class only extracts lesson JSON into plain
 * data and renders the seven steps with TalkBack labels on every control.
 *
 * <p>Placement: lesson step 0, directly under the scene stage and before
 * the analyst read, so the example is met as a question before it is met
 * as an answer. Nothing existing is removed; the card is additive and
 * writes only its own {@code guidedex.v1.*} keys.
 */
final class GuidedExampleScreen {

    private GuidedExampleScreen() {}

    private static final int LIBRARY_ROW_CAP = 60;

    private static boolean german(MainActivity a) {
        // Settings choice, like all chrome (default English); the
        // lesson primary language governs the body, not this card.
        return AppLanguage.german(a);
    }

    private static KeyValueStore kv(MainActivity a) {
        return new StoreKeyValue(a.store);
    }

    // ------------------------------------------------------------- extraction

    /** Lesson JSON -> plain data. Reads only; never mutates the lesson. */
    static GuidedExample.LessonData extract(JSONObject lesson, JSONObject track,
                                            String lessonId, String nextId,
                                            String nextTitle) {
        GuidedExample.LessonData d = new GuidedExample.LessonData();
        if (lesson == null) return d;
        d.id = lessonId == null ? lesson.optString("id") : lessonId;
        d.title = lesson.optString("title");
        d.trackName = track == null ? lesson.optString("track") : track.optString("name");
        d.stage = track == null ? "" : track.optString("stage");
        d.trackNum = track == null ? 0 : track.optInt("num");
        d.outcome = lesson.optString("outcome");
        JSONObject situation = lesson.optJSONObject("situationScene");
        if (situation != null) {
            d.situationCap = situation.optString("cap");
            d.situationRead = situation.optString("read");
        }
        JSONArray scenes = lesson.optJSONArray("scenes");
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject scene = scenes.optJSONObject(i);
            if (scene != null) {
                d.scenes.add(new GuidedExample.Beat(
                        scene.optString("cap"), scene.optString("read")));
            }
        }
        JSONArray points = lesson.optJSONArray("teachingPoints");
        for (int i = 0; points != null && i < points.length(); i++) {
            d.teachingPoints.add(points.optString(i));
        }
        JSONArray critique = lesson.optJSONArray("critique");
        for (int i = 0; critique != null && i < critique.length(); i++) {
            JSONArray pair = critique.optJSONArray(i);
            if (pair != null) {
                d.critique.add(new String[]{pair.optString(0), pair.optString(1)});
            }
        }
        JSONArray apply = lesson.optJSONArray("apply");
        for (int i = 0; apply != null && i < apply.length(); i++) {
            d.apply.add(apply.optString(i));
        }
        d.practicalTask = lesson.optString("practicalTask");
        d.transferChallenge = lesson.optString("transferChallenge");
        JSONObject professional = lesson.optJSONObject("professional");
        d.professionalStandard = professional == null ? "" : professional.optString("standard");
        JSONArray quiz = lesson.optJSONArray("quiz");
        d.hasQuiz = quiz != null && quiz.length() > 0;
        d.nextLessonId = nextId == null ? "" : nextId;
        d.nextLessonTitle = nextTitle == null ? "" : nextTitle;
        return d;
    }

    /** Next lesson stub in the owning track, or {"",""} at the track end. */
    private static String[] nextInTrack(JSONObject track, String lessonId) {
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && lessonId != null
                    && lessonId.equals(item.optString("id")) && i + 1 < items.length()) {
                JSONObject next = items.optJSONObject(i + 1);
                if (next != null) {
                    return new String[]{next.optString("id"), next.optString("name")};
                }
            }
        }
        return new String[]{"", ""};
    }

    // ------------------------------------------------------------- lesson card

    /**
     * Add the guided worked-example card for this lesson to {@code parent}.
     * Returns the card, or null when the lesson has no usable example
     * material (no situation / no beats) — nothing is faked for it.
     */
    private static GuidedExample.Example exampleFor(MainActivity a, JSONObject lesson) {
        if (a == null || lesson == null || a.curriculum == null) return null;
        JSONObject track = a.curriculum.findTrackForLesson(a.lessonId);
        String[] next = nextInTrack(track, a.lessonId);
        GuidedExample.Example example = GuidedExample.fromLesson(
                extract(lesson, track, a.lessonId, next[0], next[1]), german(a));
        return example != null && example.usable() ? example : null;
    }

    /**
     * True when the card will render for this lesson. The card does
     * not repeat the situation (problem) line: callers show it once
     * as the bridge caption above the primary.
     */
    static boolean willShowInLesson(MainActivity a, JSONObject lesson) {
        return exampleFor(a, lesson) != null;
    }

    static View addToLesson(MainActivity a, LinearLayout parent, JSONObject lesson) {
        if (parent == null) return null;
        GuidedExample.Example example = exampleFor(a, lesson);
        if (example == null) return null;
        LinearLayout host = a.column(a);
        host.setTag("guided-example");
        parent.addView(host, new LinearLayout.LayoutParams(-1, -2));
        renderCard(a, host, example);
        return host;
    }

    private static void renderCard(MainActivity a, LinearLayout host,
                                   GuidedExample.Example ex) {
        boolean de = german(a);
        KeyValueStore kv = kv(a);
        host.removeAllViews();
        GuidedExample.Step step = GuidedExample.stepOf(kv, ex.lessonId);
        if (step.ordinal() > GuidedExample.Step.PREDICT.ordinal()
                && !GuidedExample.canReveal(kv, ex.lessonId)) {
            step = GuidedExample.Step.PREDICT;
        }

        TextView title = TrequoUi.text(a, GuidedExample.str(de, GuidedExample.S_TITLE),
                PremiumUi.SUBTITLE_SP, TrequoTheme.TEXT, true);
        TrequoA11y.heading(title);
        host.addView(title);
        host.addView(body(a, metaLine(ex, de), TrequoTheme.TEXT_MUTED));
        host.addView(body(a, GuidedExample.str(de, GuidedExample.S_PROVENANCE),
                TrequoTheme.TEXT_MUTED));

        String stepLabel = GuidedExample.str(de, GuidedExample.S_STEP_OF)
                .replace("{n}", String.valueOf(step.ordinal() + 1))
                .replace("{name}", GuidedExample.stepName(step, de));
        TextView stepView = PremiumUi.kicker(a, stepLabel);
        stepView.setContentDescription(stepLabel);
        host.addView(stepView);
        TrequoA11y.announce(host, stepLabel);

        final GuidedExample.Step currentStep = step;
        switch (step) {
            case SITUATION:
                // No situation body here: the bridge caption above
                // the primary (or the five-beat surface / scene
                // headline) already shows that exact line on this
                // screen; repeating it in the card was the l1-2
                // duplicate (build #69 LessonStage repeats=1).
                host.addView(primary(a, GuidedExample.str(de, GuidedExample.S_CONTINUE),
                        () -> { GuidedExample.goTo(kv, ex.lessonId,
                                GuidedExample.Step.PREDICT); renderCard(a, host, ex); }));
                break;
            case PREDICT:
                // Situation line stays single-sourced above the
                // primary (see SITUATION); the question is the card's.
                host.addView(body(a, ex.question, TrequoTheme.TEXT));
                if (!ex.optionsAuthored) {
                    host.addView(body(a, GuidedExample.str(de, GuidedExample.S_STANCE),
                            TrequoTheme.TEXT_MUTED));
                }
                for (String option : ex.options) {
                    host.addView(secondary(a, option, () -> {
                        GuidedExample.commit(kv, ex.lessonId, option);
                        renderCard(a, host, ex);
                    }));
                }
                host.addView(body(a, GuidedExample.str(de, GuidedExample.S_COMMIT_HINT),
                        TrequoTheme.TEXT_MUTED));
                break;
            case REVEAL: {
                host.addView(body(a, GuidedExample.str(de, GuidedExample.S_MY_COMMIT)
                        + ": " + GuidedExample.commitOf(kv, ex.lessonId),
                        TrequoTheme.TEXT_MUTED));
                int beat = Math.min(GuidedExample.beatOf(kv, ex.lessonId),
                        ex.beats.size() - 1);
                for (int i = 0; i <= beat; i++) {
                    GuidedExample.Beat b = ex.beats.get(i);
                    String label = GuidedExample.str(de, GuidedExample.S_BEAT)
                            .replace("{n}", String.valueOf(i + 1))
                            .replace("{total}", String.valueOf(ex.beats.size()));
                    TextView beatTitle = PremiumUi.kicker(a,
                            label + (b.caption.isEmpty() ? "" : " · " + b.caption));
                    beatTitle.setContentDescription(beatTitle.getText());
                    host.addView(beatTitle);
                    if (!b.read.isEmpty()) host.addView(body(a, b.read, TrequoTheme.TEXT));
                }
                if (beat < ex.beats.size() - 1) {
                    host.addView(primary(a,
                            GuidedExample.str(de, GuidedExample.S_NEXT_BEAT), () -> {
                                GuidedExample.advanceBeat(kv, ex);
                                renderCard(a, host, ex);
                            }));
                } else {
                    host.addView(primary(a, GuidedExample.str(de, GuidedExample.S_CONTINUE),
                            () -> { GuidedExample.goTo(kv, ex.lessonId,
                                    GuidedExample.Step.WHY); renderCard(a, host, ex); }));
                }
                break;
            }
            case WHY:
                if (!ex.optionsAuthored) {
                    host.addView(body(a, GuidedExample.str(de, GuidedExample.S_STANCE),
                            TrequoTheme.TEXT_MUTED));
                } else {
                    host.addView(body(a, GuidedExample.str(de, GuidedExample.S_TRAPS),
                            TrequoTheme.TEXT_MUTED));
                }
                for (String line : ex.why) {
                    host.addView(body(a, "•  " + line, TrequoTheme.TEXT));
                }
                host.addView(primary(a, GuidedExample.str(de, GuidedExample.S_CONTINUE),
                        () -> { GuidedExample.goTo(kv, ex.lessonId,
                                GuidedExample.Step.TRY); renderCard(a, host, ex); }));
                break;
            case TRY:
                if (!ex.tryTask.isEmpty()) {
                    host.addView(body(a, ex.tryTask, TrequoTheme.TEXT));
                }
                host.addView(body(a, tryHint(ex.tryKind, de), TrequoTheme.TEXT_MUTED));
                host.addView(secondary(a, tryHint(ex.tryKind, de), () -> openTry(a, ex)));
                host.addView(primary(a, GuidedExample.str(de, GuidedExample.S_CONTINUE),
                        () -> { GuidedExample.goTo(kv, ex.lessonId,
                                GuidedExample.Step.FEEDBACK); renderCard(a, host, ex); }));
                break;
            case FEEDBACK: {
                host.addView(body(a, GuidedExample.str(de, GuidedExample.S_RUBRIC)
                        + " (" + GuidedExample.str(de, GuidedExample.S_SELF_CHECK) + ")",
                        TrequoTheme.TEXT));
                boolean[] rubric = GuidedExample.rubricOf(kv, ex.lessonId);
                for (int i = 0; i < GuidedExample.RUBRIC_COUNT; i++) {
                    final int index = i;
                    String label = (rubric[i] ? "✓  " : "○  ")
                            + GuidedExample.str(de, GuidedExample.S_RUBRIC_1 + i);
                    TextView row = secondary(a, label, () -> {
                        GuidedExample.toggleRubric(kv, ex.lessonId, index);
                        renderCard(a, host, ex);
                    });
                    final boolean checked = rubric[i];
                    TrequoA11y.checkableRole(row, false, () -> checked);
                    row.setContentDescription(label);
                    host.addView(row);
                }
                host.addView(body(a, GuidedExample.str(de, GuidedExample.S_CEILING),
                        TrequoTheme.TEXT_MUTED));
                host.addView(secondary(a,
                        GuidedExample.str(de, GuidedExample.S_ASK_COACH), () -> {
                            a.pendingCoachContext = CoachKContext.forLesson(
                                    ex.title, ex.trackName,
                                    GuidedExample.coachPrompt(kv, ex, de));
                            a.showPage("coach");
                        }));
                host.addView(primary(a, GuidedExample.str(de, GuidedExample.S_FINISH),
                        () -> { GuidedExample.finish(kv, ex, de);
                                renderCard(a, host, ex); }));
                break;
            }
            default: // NEXT
                host.addView(body(a, GuidedExample.str(de, GuidedExample.S_DONE),
                        TrequoTheme.TEXT));
                String artefact = GuidedExample.artefactOf(kv, ex.lessonId);
                if (!artefact.isEmpty()) {
                    host.addView(body(a, artefact, TrequoTheme.TEXT_SECONDARY));
                }
                if (!ex.nextLessonId.isEmpty()) {
                    String label = GuidedExample.str(de, GuidedExample.S_NEXT_EXAMPLE)
                            + (ex.nextLessonTitle.isEmpty()
                                    ? "" : ": " + ex.nextLessonTitle);
                    host.addView(primary(a, label,
                            () -> a.learn.openLesson(ex.nextLessonId)));
                }
                host.addView(secondary(a,
                        GuidedExample.str(de, GuidedExample.S_LIBRARY),
                        () -> a.showPage("examples")));
                host.addView(secondary(a, GuidedExample.str(de, GuidedExample.S_REDO),
                        () -> { GuidedExample.redo(kv, ex.lessonId);
                                renderCard(a, host, ex); }));
                break;
        }
        if (step != GuidedExample.Step.SITUATION && step != GuidedExample.Step.NEXT) {
            host.addView(secondary(a, GuidedExample.str(de, GuidedExample.S_BACK),
                    () -> {
                        GuidedExample.goTo(kv, ex.lessonId,
                                GuidedExample.Step.values()[currentStep.ordinal() - 1]);
                        renderCard(a, host, ex);
                    }));
        }
    }

    private static String metaLine(GuidedExample.Example ex, boolean de) {
        StringBuilder sb = new StringBuilder();
        if (ex.level > 0) sb.append('L').append(ex.level).append(" · ");
        sb.append(ex.subphase > 0
                ? (de ? GuidedExample.SUBPHASE_DE[ex.subphase]
                        : GuidedExample.SUBPHASE_EN[ex.subphase])
                : GuidedExample.phaseName(ex.phase, de));
        sb.append(" · ").append(GuidedExample.focusName(ex.focus, de));
        sb.append(" · ").append(GuidedExample.subjectName(ex.subject, de));
        String tier = GuidedExample.dataTierName(ex.dataTier, de);
        if (!tier.isEmpty()) sb.append(" · ").append(tier);
        sb.append(" (").append(GuidedExample.str(de, GuidedExample.S_CLASSIFIED)).append(')');
        return sb.toString();
    }

    private static String tryHint(GuidedExample.TryKind kind, boolean de) {
        switch (kind) {
            case TAGGING: return GuidedExample.str(de, GuidedExample.S_TRY_TAGGING);
            case BOARD: return GuidedExample.str(de, GuidedExample.S_TRY_BOARD);
            case QUIZ: return GuidedExample.str(de, GuidedExample.S_TRY_QUIZ);
            default: return GuidedExample.str(de, GuidedExample.S_TRY_PRACTICE);
        }
    }

    private static void openTry(MainActivity a, GuidedExample.Example ex) {
        switch (ex.tryKind) {
            case TAGGING: a.showPage("tagger"); break;
            case BOARD: a.showPage("boardpro"); break;
            case QUIZ: a.learn.openLesson(ex.lessonId, 3); break;
            default: a.learn.openLesson(ex.lessonId, 2); break;
        }
    }

    // ------------------------------------------------------------- library page

    /** Learn-hub entry row for the example library. */
    static void addLibraryEntry(MainActivity a, LinearLayout parent) {
        boolean de = german(a);
        TextView entry = secondary(a,
                GuidedExample.str(de, GuidedExample.S_LIBRARY) + " · L1-L5",
                () -> a.showPage("examples"));
        entry.setTag("learn.guided-examples");
        parent.addView(entry, new LinearLayout.LayoutParams(-1, -2));
    }

    /**
     * The example library: every lesson as a guided example, filterable by
     * phase, focus, subject and L1-L5 level. Built from the read-only
     * lessons view (no per-lesson copies); rows capped with an honest count.
     */
    static void renderLibrary(MainActivity a) {
        boolean de = german(a);
        KeyValueStore kv = kv(a);
        a.addSectionTitle(GuidedExample.str(de, GuidedExample.S_LIBRARY));
        a.addText(GuidedExample.str(de, GuidedExample.S_PATHWAY));
        a.addText(GuidedExample.str(de, GuidedExample.S_CEILING));

        List<GuidedExample.Example> all = buildAll(a, de);
        for (int level = 1; level <= 5; level++) {
            a.addText(GuidedExample.levelClaim(level, de) + " ("
                    + GuidedExample.countLevel(all, level) + ")");
        }

        GuidedExample.Phase phase = phaseFilter(kv);
        GuidedExample.Focus focus = focusFilter(kv);
        GuidedExample.Subject subject = subjectFilter(kv);
        int level = levelFilter(kv);

        addFilterRow(a, de, phaseLabels(de), phase == null ? 0 : phase.ordinal() + 1,
                index -> {
                    kv.put("guidedex.filter.phase", index == 0 ? ""
                            : GuidedExample.Phase.values()[index - 1].name());
                    a.showPage("examples");
                });
        addFilterRow(a, de, focusLabels(de), focus == null ? 0 : focus.ordinal() + 1,
                index -> {
                    kv.put("guidedex.filter.focus", index == 0 ? ""
                            : GuidedExample.Focus.values()[index - 1].name());
                    a.showPage("examples");
                });
        addFilterRow(a, de, subjectLabels(de),
                subject == null ? 0 : subject.ordinal() + 1, index -> {
                    kv.put("guidedex.filter.subject", index == 0 ? ""
                            : GuidedExample.Subject.values()[index - 1].name());
                    a.showPage("examples");
                });
        String[] levels = new String[6];
        levels[0] = GuidedExample.str(de, GuidedExample.S_FILTER_ALL);
        for (int i = 1; i <= 5; i++) levels[i] = "L" + i;
        addFilterRow(a, de, levels, level, index -> {
            kv.put("guidedex.filter.level", String.valueOf(index));
            a.showPage("examples");
        });

        List<GuidedExample.Example> shown =
                GuidedExample.filter(all, phase, focus, subject, level);
        int rows = Math.min(shown.size(), LIBRARY_ROW_CAP);
        for (int i = 0; i < rows; i++) {
            GuidedExample.Example ex = shown.get(i);
            String label = (ex.level > 0 ? "L" + ex.level + " · " : "") + ex.title
                    + "\n" + metaLine(ex, de)
                    + (GuidedExample.isDone(kv, ex.lessonId) ? " · ✓" : "");
            TextView row = secondary(a, label, () -> a.learn.openLesson(ex.lessonId));
            row.setContentDescription(GuidedExample.str(de, GuidedExample.S_OPEN_LESSON)
                    + ": " + ex.title + ". " + metaLine(ex, de));
            a.body.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        if (shown.size() > rows) {
            a.addText(GuidedExample.str(de, GuidedExample.S_SHOWING)
                    .replace("{n}", String.valueOf(rows))
                    .replace("{total}", String.valueOf(shown.size())));
        }
    }

    private static List<GuidedExample.Example> buildAll(MainActivity a, boolean de) {
        List<GuidedExample.Example> all = new ArrayList<>();
        if (a.curriculum == null) return all;
        JSONObject lessons = a.curriculum.lessonsView();
        JSONArray tracks = a.curriculum.tracks();
        for (int t = 0; tracks != null && t < tracks.length(); t++) {
            JSONObject track = tracks.optJSONObject(t);
            JSONArray items = track == null ? null : track.optJSONArray("lessons");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id");
                JSONObject lesson = lessons.optJSONObject(id);
                if (lesson == null) continue;
                String[] next = nextInTrack(track, id);
                GuidedExample.Example ex = GuidedExample.fromLesson(
                        extract(lesson, track, id, next[0], next[1]), de);
                if (ex != null && ex.usable()) all.add(ex);
            }
        }
        return all;
    }

    private interface FilterPick { void pick(int index); }

    private static void addFilterRow(MainActivity a, boolean de, String[] labels,
                                     int selected, FilterPick pick) {
        LinearLayout row = a.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            String label = (i == selected ? "✓ " : "") + labels[i];
            TextView chip = secondary(a, label, () -> pick.pick(index));
            final boolean chipChecked = i == selected;
            TrequoA11y.checkableRole(chip, true, () -> chipChecked);
            chip.setContentDescription(labels[i]);
            row.addView(chip, new LinearLayout.LayoutParams(-2, -2));
        }
        a.body.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private static String[] phaseLabels(boolean de) {
        GuidedExample.Phase[] values = GuidedExample.Phase.values();
        String[] out = new String[values.length + 1];
        out[0] = GuidedExample.str(de, GuidedExample.S_FILTER_ALL);
        for (int i = 0; i < values.length; i++) {
            out[i + 1] = GuidedExample.phaseName(values[i], de);
        }
        return out;
    }

    private static String[] focusLabels(boolean de) {
        GuidedExample.Focus[] values = GuidedExample.Focus.values();
        String[] out = new String[values.length + 1];
        out[0] = GuidedExample.str(de, GuidedExample.S_FILTER_ALL);
        for (int i = 0; i < values.length; i++) {
            out[i + 1] = GuidedExample.focusName(values[i], de);
        }
        return out;
    }

    private static String[] subjectLabels(boolean de) {
        GuidedExample.Subject[] values = GuidedExample.Subject.values();
        String[] out = new String[values.length + 1];
        out[0] = GuidedExample.str(de, GuidedExample.S_FILTER_ALL);
        for (int i = 0; i < values.length; i++) {
            out[i + 1] = GuidedExample.subjectName(values[i], de);
        }
        return out;
    }

    private static GuidedExample.Phase phaseFilter(KeyValueStore kv) {
        String raw = kv.get("guidedex.filter.phase", "");
        for (GuidedExample.Phase p : GuidedExample.Phase.values()) {
            if (p.name().equals(raw)) return p;
        }
        return null;
    }

    private static GuidedExample.Focus focusFilter(KeyValueStore kv) {
        String raw = kv.get("guidedex.filter.focus", "");
        for (GuidedExample.Focus f : GuidedExample.Focus.values()) {
            if (f.name().equals(raw)) return f;
        }
        return null;
    }

    private static GuidedExample.Subject subjectFilter(KeyValueStore kv) {
        String raw = kv.get("guidedex.filter.subject", "");
        for (GuidedExample.Subject s : GuidedExample.Subject.values()) {
            if (s.name().equals(raw)) return s;
        }
        return null;
    }

    private static int levelFilter(KeyValueStore kv) {
        try {
            int level = Integer.parseInt(kv.get("guidedex.filter.level", "0"));
            return level >= 0 && level <= 5 ? level : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------- small views

    private static TextView body(MainActivity a, String text, int color) {
        TextView view = TrequoUi.text(a, text == null ? "" : text,
                PremiumUi.BODY_SP, color, false);
        view.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 4));
        return view;
    }

    private static TextView primary(MainActivity a, String label, Runnable action) {
        TextView button = TrequoUi.primaryButton(a, label, action);
        button.setContentDescription(label);
        button.setMinHeight(PremiumUi.dp(a, 48));
        return button;
    }

    private static TextView secondary(MainActivity a, String label, Runnable action) {
        TextView button = TrequoUi.secondaryButton(a, label, action);
        button.setContentDescription(label);
        button.setMinHeight(PremiumUi.dp(a, 48));
        return button;
    }
}
