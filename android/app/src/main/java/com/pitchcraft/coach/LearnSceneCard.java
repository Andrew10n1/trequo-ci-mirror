package com.pitchcraft.coach;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Learn hero: a flat illustration that builds one stage at a time on tap (pitch, our team, theirs,
 * the idea as an arrow), the big word of the lesson, and the lesson title. At the last stage the
 * button opens the lesson. Programmatic Views, original art, no photographs.
 */
final class LearnSceneCard {
    /** Exhibit grammar pins (whole-family redesign 2026-12-30):
     *  the pitch plate is the framed work in the room, square
     *  like the hero frame; the stage around it is an unframed
     *  room section (hairline rule + serif word + plaque row).
     *  No rounded card, no pill button, no progress dots. The
     *  old outer stage frame was dock-sliced in the first
     *  viewport at 320 and 411 (rp-320-learn, exact head
     *  a715ac80): its top and sides showed above the dock and
     *  its bottom never did, so the peek read as a cut box.
     *  With no outer frame the rule and the whole word peek
     *  above the dock and the framed plate (top at stage + 84)
     *  starts below it, scrolling in whole. */
    static final int STAGE_RADIUS_DP = 0;
    static final int STAGE_OUTER_FRAME_DP = 0;
    static final int PLATE_RADIUS_DP = 0;
    /** Word, plate and plaque row share the column edge: no
     *  inset box inside a box. */
    static final int PLATE_INSET_DP = 0;
    static final int WORD_INSET_DP = 0;
    static final int PLAQUE_MIN_DP = 56;

    private LearnSceneCard() {
    }

    private static float clampScale(float fontScale) {
        return Math.max(1f, Math.min(2f, fontScale));
    }

    /** Stage height: 384dp at 1.0x. The big word sits in the strip
     *  above the 288dp pitch plate; at XL type the word outgrew that
     *  84dp strip and overlapped the plate, so the stage grows. Pure. */
    static int stageHeightDp(float fontScale) {
        return 384 + Math.round(84f * (clampScale(fontScale) - 1f));
    }

    /** Chapter index (Learn7 whole-family, 2026-12-30): the
     *  chapter posters were a Netflix rail under the scene
     *  plate -- horizontal scroll, gradient shade, mono kicker,
     *  13sp title over the photo, English spoken label. They
     *  are now the same exhibit index as the catalogue: one
     *  framed plate per row on the room ground, sentence-case
     *  folio, display title whole at 320, EN+DE copy, no
     *  shade, no scroll-sliced third poster. Plate width is
     *  fixed so the title column keeps its width at XL; the
     *  row floor grows with type instead. Pure. */
    static final int CHAPTER_RADIUS_DP = 0;
    static final int CHAPTER_PLATE_DP = 88;

    static int chapterWidthDp(float fontScale) {
        return CHAPTER_PLATE_DP;
    }

    static int chapterMinHeightDp(float fontScale) {
        return 112 + Math.round(48f * (clampScale(fontScale) - 1f));
    }

    // LineBreaker.BREAK_STRATEGY_* are compile-time ints inlined at build;
    // setBreakStrategy itself is API 26 (= minSdk), so no API-29 call exists.
    @android.annotation.SuppressLint("InlinedApi")
    static View build(MainActivity a, String lessonName, Runnable openLesson) {
        String theme = SceneThemes.forText(lessonName);
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setTag("learn-scene-card");

        FrameLayout stage = new FrameLayout(a);
        stage.setTag("learn-scene-stage");
        // Unframed room section: transparent ground, one hairline
        // rule on top. The only frame in the scene is the pitch
        // plate's own, below the dock in the first viewport.
        stage.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        View rule = new View(a);
        TrequoA11y.decorative(rule);
        rule.setBackgroundColor(TrequoWorld.LEARN.hairline());
        stage.addView(rule, new FrameLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1)), Gravity.TOP));
        FlatSceneView art = new FlatSceneView(a);
        art.setTheme(theme);
        art.setQuietGold(true); // Learn CTA is the one gold
        art.setStep(1);
        // The pitch plate is the framed work: square hairline
        // frame on the column edge, aligned with the word above
        // and the plaque row below.
        FrameLayout artPlate = new FrameLayout(a);
        artPlate.setTag("learn-scene-plate");
        artPlate.setBackground(MockUi.stroke(TrequoWorld.BOARD_PITCH,
                TrequoWorld.LEARN.hairline(), PLATE_RADIUS_DP, a));
        artPlate.addView(art, new FrameLayout.LayoutParams(-1, -1));
        // Plate sits between word strip (84dp) and plaque row
        // (56dp + 20dp air): 384 - 84 - 76 = 224dp, never under
        // the action words.
        FrameLayout.LayoutParams artLp = new FrameLayout.LayoutParams(-1, PremiumUi.dp(a, 224), Gravity.BOTTOM);
        artLp.setMargins(PremiumUi.dp(a, PLATE_INSET_DP), 0,
                PremiumUi.dp(a, PLATE_INSET_DP), PremiumUi.dp(a, 76));
        stage.addView(artPlate, artLp);
        // The word has its own strip above the board (the stage is 84dp taller), so it overlaps nothing.
        TextView word = new TextView(a);
        word.setText(SceneThemes.bigWord(theme, AppLanguage.german(a)));
        // Exhibit plate title: serif, room grammar, on the
        // column edge over the framed plate. It is the framed
        // work's name, not a second hero: 28sp inside the same
        // 84dp strip, so stage geometry and the peek reserve
        // above the dock are unchanged.
        word.setTextSize(28f);
        word.setTypeface(TrequoType.display(a), Typeface.NORMAL);
        word.setTextColor(TrequoWorld.LEARN.fg);
        word.setPadding(PremiumUi.dp(a, WORD_INSET_DP), PremiumUi.dp(a, 20),
                PremiumUi.dp(a, WORD_INSET_DP), 0);
        // Full-width strip: a long word at XL wraps inside the stage
        // instead of running past its right edge.
        stage.addView(word, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.START));

        // Plaque action row on the room ground under the framed
        // work: mono stage counter + cream serif words. The old
        // accent pill + dots were app chrome inside an exhibit
        // room (exact-head a846d68a below-fold family).
        TextView counter = MockUi.mono(a, "", 12f, PremiumUi.LABEL_MUTED_LAVENDER);
        counter.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        Button next = new Button(a);
        next.setAllCaps(false);
        next.setTag("learn-scene-next");
        next.setTextColor(PremiumUi.CREAM);
        next.setMinHeight(PremiumUi.dp(a, PLAQUE_MIN_DP));
        next.setPadding(PremiumUi.dp(a, 4), PremiumUi.dp(a, 12), PremiumUi.dp(a, 4), PremiumUi.dp(a, 12));
        next.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        next.setTypeface(TrequoType.display(a));
        next.setTextSize(17f);
        next.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        LinearLayout bottom = new LinearLayout(a);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(0, 0, 0, PremiumUi.dp(a, 8));
        bottom.addView(counter, new LinearLayout.LayoutParams(0, -2, 1f));
        bottom.addView(next, new LinearLayout.LayoutParams(-2, -2));
        stage.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        int stageDp = stageHeightDp(a.getResources().getConfiguration().fontScale);
        LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, stageDp));
        stageLp.topMargin = PremiumUi.dp(a, 14);
        column.addView(stage, stageLp);

        TextView title = new TextView(a);
        title.setText(lessonName == null || lessonName.isEmpty() ? a.getString(R.string.lint_a_learn_pick_lesson) : lessonName);
        title.setTextSize(PremiumUi.HEADLINE_SP);
        title.setTypeface(TrequoType.headline(a), Typeface.NORMAL);
        title.setTextColor(TrequoWorld.LEARN.fg);
        title.setLineSpacing(0, 0.98f);
        title.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 8));
        title.setTag("learn-scene-title");
        title.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        column.addView(title);

        Runnable refresh = () -> {
            int step = art.step();
            counter.setText(String.format(java.util.Locale.ROOT, "%02d / %02d",
                    step, FlatSceneView.MAX_STEP));
            next.setText(step >= FlatSceneView.MAX_STEP ? R.string.lint_a_learn_open_lesson : R.string.lint_a_learn_next_step);
            // The counter is decoration; progress is spoken on the action.
            next.setContentDescription(next.getText() + " \u00b7 " + step + "/" + FlatSceneView.MAX_STEP);
        };
        refresh.run();
        next.setOnClickListener(v -> {
            if (art.step() >= FlatSceneView.MAX_STEP) {
                if (openLesson != null) openLesson.run();
                return;
            }
            art.setStep(art.step() + 1);
            refresh.run();
        });
        return column;
    }

    /**
     * First chapters of the next lesson's track as an exhibit
     * index: a hairline heading, then one plaque row per
     * chapter -- framed plate (photo or flat scene) on the
     * left, sentence-case folio and display title on the room
     * ground. Tapping a row opens that lesson. Returns null
     * when there is nothing to show.
     */
    static View chapters(MainActivity a, String nextLessonId) {
        // Stub titles in the app language (English t1-t8, German t9-t12
        // raw): read tracks through the same overlay as the catalogue.
        org.json.JSONArray tracks = a.curriculum == null ? null
                : TrackTranslations.forView(a, a.curriculum.tracks());
        org.json.JSONArray lessons = null;
        String trackNum = "";
        for (int i = 0; tracks != null && i < tracks.length(); i++) {
            org.json.JSONObject t = tracks.optJSONObject(i);
            org.json.JSONArray ls = t == null ? null : t.optJSONArray("lessons");
            for (int k = 0; ls != null && k < ls.length(); k++) {
                org.json.JSONObject l = ls.optJSONObject(k);
                if (l != null && nextLessonId.equals(l.optString("id"))) {
                    lessons = ls;
                    trackNum = String.valueOf(t.opt("num"));
                }
            }
        }
        if (lessons == null) return null;
        LinearLayout index = new LinearLayout(a);
        index.setOrientation(LinearLayout.VERTICAL);
        index.setTag("learn-chapters");
        float fs = a.getResources().getConfiguration().fontScale;
        // Heading in plaque grammar: hairline rule, then the
        // sentence-case room label. No kicker, no chevron.
        View headingRule = new View(a);
        TrequoA11y.decorative(headingRule);
        headingRule.setBackgroundColor(TrequoWorld.LEARN.hairline());
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1)));
        hrLp.topMargin = PremiumUi.dp(a, 20);
        index.addView(headingRule, hrLp);
        TextView heading = MockUi.sans(a,
                a.getString(R.string.learn_chapter_heading), 13f,
                PremiumUi.LABEL_MUTED_LAVENDER, false);
        heading.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 4));
        index.addView(heading);
        String[] photos = {"club_klopp", "", "coach_wenger"};
        float[][] focus = {{0.48f, 0.2f}, {0.5f, 0.5f}, {0.5f, 0.14f}};
        for (int i = 0; i < lessons.length() && i < 3; i++) {
            org.json.JSONObject l = lessons.optJSONObject(i);
            if (l == null) continue;
            final String id = l.optString("id");
            String name = l.optString("name");
            View rule = new View(a);
            TrequoA11y.decorative(rule);
            rule.setBackgroundColor(TrequoWorld.LEARN.hairline());
            index.addView(rule, new LinearLayout.LayoutParams(-1,
                    Math.max(1, PremiumUi.dp(a, 1))));
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(PremiumUi.dp(a, chapterMinHeightDp(fs)));
            row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            TrequoTheme.pressFeedback(row);
            // The framed plate: square hairline frame, photo or
            // flat scene inside, title never over the image.
            FrameLayout plate = new FrameLayout(a);
            plate.setBackground(MockUi.stroke(TrequoWorld.LEARN.surface(),
                    TrequoWorld.LEARN.hairline(), CHAPTER_RADIUS_DP, a));
            plate.setClipToOutline(true);
            if (!photos[i].isEmpty()) {
                plate.addView(MockUi.photo(a, photos[i], TrequoWorld.LEARN).focus(focus[i][0], focus[i][1]),
                        MockUi.fl(-1, -1));
            } else {
                FlatSceneView art = new FlatSceneView(a);
                art.setTheme(SceneThemes.forText(name));
                art.setQuietGold(true); // Learn CTA is the one gold
                plate.addView(art, MockUi.fl(-1, -1));
            }
            row.addView(plate, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, chapterWidthDp(fs)),
                    PremiumUi.dp(a, chapterMinHeightDp(fs) - 24)));
            LinearLayout copy = MockUi.col(a);
            copy.setPadding(PremiumUi.dp(a, 16), 0, 0, 0);
            String folio = a.getString(R.string.learn_chapter_folio,
                    trackNum.length() < 2 ? "0" + trackNum : trackNum,
                    String.valueOf(i + 1));
            copy.addView(MockUi.sans(a, folio, 13f,
                    PremiumUi.LABEL_MUTED_LAVENDER, false));
            TextView title = MockUi.disp(a, softBreak(name), 19,
                    TrequoWorld.LEARN.fg);
            LinearLayout.LayoutParams tl = MockUi.lp(-1, -2);
            tl.topMargin = PremiumUi.dp(a, 4);
            copy.addView(title, tl);
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));
            row.setContentDescription(a.getString(
                    R.string.learn_chapter_cd, i + 1, name));
            row.setOnClickListener(v -> a.learn.openLesson(id));
            index.addView(row);
        }
        return index;
    }

    /** Long compound words get one soft hyphen so a narrow tile breaks "Trainer-philosophie", never inside a syllable. */
    static String softBreak(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder();
        for (String w : s.split(" ", -1)) {
            if (out.length() > 0) out.append(' ');
            if (w.length() >= 12) {
                int cut = Math.round(w.length() * 0.4f);
                while (cut < w.length() - 4 && "aeiouäöüAEIOU".indexOf(w.charAt(cut - 1)) < 0) cut++;
                out.append(w, 0, cut).append('\u00AD').append(w, cut, w.length());
            } else {
                out.append(w);
            }
        }
        return out.toString();
    }
}
