package com.pitchcraft.coach;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Coach K exhibit room (whole-family redesign 2026-12-30, owner 2/20,
 * redesign phase, no polish): the photograph is a framed exhibit on a
 * calm violet wall, the question is its plaque below the frame, the
 * three answers are plaque rows on the room ground (no slab, no pill),
 * and the sections below are a numbered plaque index (CoachKScreen).
 * Fixes judged at 118f34f9 (edit-coach frames): the "1 of 5 today"
 * counter sat top-right under the shell search/TQ chrome and collided
 * with it -- it is now the frame caption, clear of the shell; the DE
 * frame showed EN theme/question/choices/feedback/accordions -- every
 * hero string and all five usable scenarios now have German text
 * ({@link #germanText}); accordions were text-heavy title+subtitle
 * rows -- now numbered title-only plaque rows. The questions are the
 * authored Decision Trainer situations; a tap shows the build's
 * coaching verdict and the reason, and records nothing (an attempt
 * that counts is made in the Decision Trainer, with written reasoning).
 * Gold is spent once: the selected plaque row's bar. Ask arrow and
 * frame stay lavender.
 */
final class MockCoach {
    private MockCoach() {
    }

    private static final TrequoWorld W = TrequoWorld.COACH;
    private static final int MAX_TODAY = 5;

    // Premium slice 2026-12-26: subject on the right third,
    // question in calm space on the left, options as quiet
    // hairline rows in the screen's one glass panel. Photo
    // colour near-true (desat only, no orange wash); violet
    // lives in the shadow scrim, clear over the subject.
    static final float PHOTO_FOCUS_X = 0.30f, PHOTO_FOCUS_Y = 0.40f;
    // Density redesign (owner 2026-12-27): one huge quiet question,
    // three airy answer rows, nothing else competing in the hero.
    static final int QUESTION_SP = 34;
    static final int OPTION_MIN_DP = CoachKExhibitGeometry.TOUCH_DP; // coachk25
    static final int OPTION_LABEL_SP = 16;
    // Exhibit room geometry (pure, pinned by CoachKExhibitRedesignTest):
    static final int FRAME_H_DP = CoachKExhibitGeometry.FRAME_MAX_DP; // cap; room-sized
    static final int MAT_DP = CoachKExhibitGeometry.MAT_DP; // coachk27: mat = row air, on grid
    static final int SHELL_RESERVE_DP = 96; // head-row reserve for shell search/TQ
    static final int PLAQUE_ROW_DP = CoachKExhibitGeometry.TOUCH_DP; // answer plaque floor
    static final int ASK_ROW_DP = CoachKExhibitGeometry.TOUCH_DP; // hairline ask row floor
    static final float PHOTO_DESAT = CoachKExhibitGeometry.ART_DESAT; // duotone, coachk2
    static final float[] SCRIM_POS = {0f, 0.18f, 0.34f, 0.58f, 0.82f, 1f};
    static final float[] SCRIM_ALPHA = {0.66f, 0.34f, 0.12f, 0.42f, 0.86f, 0.97f};

    /** Scrim alpha at a normalised hero height. Pure. */
    static float scrimAlphaAt(float pos) {
        float f = Math.max(0f, Math.min(1f, pos));
        for (int i = 1; i < SCRIM_POS.length; i++) {
            if (f <= SCRIM_POS[i]) {
                float t = (f - SCRIM_POS[i - 1]) / (SCRIM_POS[i] - SCRIM_POS[i - 1]);
                return SCRIM_ALPHA[i - 1] + t * (SCRIM_ALPHA[i] - SCRIM_ALPHA[i - 1]);
            }
        }
        return SCRIM_ALPHA[SCRIM_ALPHA.length - 1];
    }

    static int[] scrimColors() {
        int[] colors = new int[SCRIM_ALPHA.length];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = (Math.round(255f * SCRIM_ALPHA[i]) << 24) | 0x201438;
        }
        return colors;
    }

    /** Numbered plaque-index title for a Coach K section. Pure. */
    /** Coachk20: hero chrome words (kicker + caption +
     *  ask row) stay a caption, never a paragraph -- the
     *  authored question/options are the exhibit itself.
     *  Pure pins. */
    static String heroCounter(int index, int total) {
        return total <= 0 ? "0 / 0" : (index + 1) + " / " + total;
    }
    /** Empty hero programme (coachk21): no situation loaded
     *  still hangs a whole plaque -- headline, this line and
     *  the ask row, never a void under the frame. Pure. */
    static String emptyProgramme(boolean german) {
        return emptyProgramme(german, true);
    }
    /** Empty programme says where the ask row goes
     *  (coachk23): not set up, it said Ask over a set-up
     *  scroll -- the coachk22 ask-row lie, one line up.
     *  Pure pin. */
    static String emptyProgramme(boolean german, boolean ready) {
        if (ready) return german ? "Frage Coach K unten."
                : "Ask Coach K below.";
        return german ? "Coach K unten einrichten."
                : "Set up Coach K below.";
    }
    /** The counter is an action only when there is a next
     *  situation (coachk23): at one or none it was a
     *  focusable button promising a next question that
     *  does not exist ("Question 1 of 0"). Pure pins. */
    static boolean counterIsAction(int total) { return total > 1; }
    static String counterDescription(boolean german,
            int index, int total) {
        if (total <= 0) return german
                ? "Keine Situation geladen."
                : "No situation loaded.";
        return german ? "Frage " + (index + 1) + " von " + total + "."
                : "Question " + (index + 1) + " of " + total + ".";
    }
    /** The defend row acts only once an answer is chosen
     *  (coachk24): reserved INVISIBLE, it was still a live
     *  48dp tap target -- an unseen row navigated away
     *  before any answer stood. Pure pin. */
    static boolean defendActs(boolean chosen, boolean hasDecide) {
        return chosen && hasDecide;
    }
    /** The ask bar is an action only with somewhere to go
     *  (coachk24): with no handler it wore a button role
     *  over a dead tap, the counter lie of coachk23 one
     *  row down. Pure pin. */
    static boolean askBarActs(boolean hasHandler) {
        return hasHandler;
    }
    /** What a counter swap says (coachk24): the swap
     *  removed the focused counter and said nothing, so
     *  TalkBack lost its place in the room. Pure pin. */
    static String situationAnnouncement(boolean german,
            int index, int total, String question) {
        String head = counterDescription(german, index, total);
        return question == null || question.isEmpty()
                ? head : head + " " + question;
    }
    static String heroChrome(boolean german) {
        return "Coach K " + (german ? "Coach K fragen" : "Ask Coach K");
    }
    /** Ask-row words say where the row actually goes
     *  (coachk22): not set up, the row scrolls to set-up,
     *  so it says set up -- never "Ask" over an offline
     *  room. Four words at most, gold untouched. Pure. */
    static String askBarLabel(boolean german, boolean ready) {
        if (ready) return german ? "Coach K fragen" : "Ask Coach K";
        return german ? "Coach K einrichten" : "Set up Coach K";
    }
    static String sectionTitle(int number, boolean german) {
        String title;
        switch (number) {
            case 1: title = german ? "Diesen Moment durcharbeiten" : "Work through this moment"; break;
            case 2: title = "Viva"; break;
            case 3: title = german ? "Was Coach K sich merkt" : "What Coach K remembers"; break;
            case 4: title = german ? "Coach K einrichten" : "Set up Coach K"; break;
            default: title = german ? "Herausforderung von heute" : "Today's challenge"; break;
        }
        return "0" + number + "  " + title;
    }

    /** Adds the exhibit room at the top of the Coach K page. {@code onAsk} scrolls to the ask field. */
    static void add(Activity a, LinearLayout body, KeyValueStore kv, Runnable onAsk, Runnable onDecide) {
        // Coachk23: provable readiness only -- a saved but
        // invalid or tokenless endpoint is not "ready" over
        // a set-up scroll (paint() passes the token-aware
        // state; this legacy form has no token access).
        add(a, body, kv, onAsk, onDecide, kv != null
                && CoachApi.isReady(CoachApi.setupState(
                        kv.get("coach.endpoint", ""), "", "")));
    }

    static void add(Activity a, LinearLayout body, KeyValueStore kv, Runnable onAsk, Runnable onDecide,
            boolean ready) {
        final boolean german = AppLanguage.german(a);
        List<JSONObject> qs = questions(a, kv);
        int top = ShellInsets.lastTopPx;
        LinearLayout room = MockUi.col(a);
        room.setTag("coach-hero");
        // Coachk2: frame sized from the room (viewport minus
        // dock), reserves first -- fixed 208dp left empty wall
        // on tall phones and sliced choice A at 320-XL.
        final float fontScale = a.getResources().getConfiguration().fontScale;
        final int roomWidthDp = HeroState.windowWidthDp(a);
        final int roomDp = Math.max(0, HeroState.windowHeightDp(a)
                - TrequoTokens.NAV_PILL_DP);
        // Coachk22 whole words: size the frame from the
        // longest copy the counter can show (DE answers to
        // 99 chars, verdicts to 185+), so no answer or
        // verdict is ellipsised and no swap moves the room.
        int themeChars = 0, questionChars = 0;
        int optionRowsDp = 0, verdictChars = 0;
        for (JSONObject s : qs) {
            String sid = s.optString("id");
            String theme = german
                    ? germanText(sid, "theme", s.optString("theme"))
                    : s.optString("theme");
            String question = german
                    ? germanText(sid, "question", s.optString("question"))
                    : s.optString("question");
            themeChars = Math.max(themeChars, theme.length());
            questionChars = Math.max(questionChars, question.length());
            int rowsDp = 0;
            for (JSONObject o : three(s)) {
                String oid = o.optString("id");
                String label = german
                        ? germanText(sid, "opt:" + oid, o.optString("t"))
                        : o.optString("t");
                String why = german
                        ? germanText(sid, "why:" + oid, o.optString("why"))
                        : o.optString("why");
                String cost = german
                        ? germanText(sid, "cost:" + oid, o.optString("cost"))
                        : o.optString("cost");
                rowsDp += CoachKExhibitGeometry.optionRowDp(
                        label.length(), roomWidthDp, fontScale);
                // Verdict word + why/cost joiners ride along.
                verdictChars = Math.max(verdictChars,
                        why.length() + cost.length() + 40);
            }
            optionRowsDp = Math.max(optionRowsDp, rowsDp);
        }
        if (optionRowsDp == 0) optionRowsDp = 3
                * CoachKExhibitGeometry.plaqueRowDp(fontScale);
        final int verdictReserveDp = CoachKExhibitGeometry
                .wholeFeedbackTextDp(verdictChars, roomWidthDp,
                        fontScale);
        final int frameHeightDp = CoachKExhibitGeometry.frameHeightDp(
                roomDp, roomWidthDp, fontScale, themeChars,
                questionChars, optionRowsDp, verdictReserveDp);
        // Coachk26: hero on the family measure -- 24dp
        // wall side, row air over the head, stage gap
        // at the foot; no hero-only literals.
        room.setPadding(PremiumUi.dp(a,
                        CoachKExhibitGeometry.WALL_SIDE_DP),
                top + PremiumUi.dp(a,
                        CoachKExhibitGeometry.ROW_AIR_DP),
                PremiumUi.dp(a,
                        CoachKExhibitGeometry.WALL_SIDE_DP),
                PremiumUi.dp(a, CoachKScreen.STAGE_GAP_DP));

        // Head row: the room label only. The right side stays empty
        // under the shell search/TQ chrome (96dp reserve); the
        // counter no longer lives here, so nothing can collide.
        LinearLayout head = MockUi.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, PremiumUi.dp(a, SHELL_RESERVE_DP), 0);
        TextView k = MockUi.mono(a, "Coach K",
                CoachKExhibitGeometry.steppedSp(12, roomWidthDp, fontScale), W.fg);
        k.setLetterSpacing(0f);
        k.setAlpha(CoachKExhibitGeometry.LABEL_INK_ALPHA);
        head.addView(k);
        room.addView(head, MockUi.lp(-1, PremiumUi.dp(a, 48)));

        // Framed artwork: mat + lavender hairline, square corners,
        // no text over the photograph, no scrim wash.
        FrameLayout frame = new FrameLayout(a);
        frame.setTag("coach-photo-frame");
        frame.setPadding(PremiumUi.dp(a, MAT_DP), PremiumUi.dp(a, MAT_DP),
                PremiumUi.dp(a, MAT_DP), PremiumUi.dp(a, MAT_DP));
        frame.setBackground(MockUi.stroke(PremiumUi.TRANSPARENT, W.hairline(), 0, a));
        MockUi.Photo photo = MockUi.photo(a, "club_bielsa", W)
                .focus(PHOTO_FOCUS_X, PHOTO_FOCUS_Y)
                .grade(PHOTO_DESAT, 0);
        photo.setTag("coach-photo");
        photo.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        frame.addView(photo, MockUi.fl(-1, -1));
        LinearLayout.LayoutParams fp = MockUi.lp(-1, PremiumUi.dp(a, frameHeightDp));
        fp.topMargin = PremiumUi.dp(a,
                CoachKExhibitGeometry.ROW_AIR_DP);
        room.addView(frame, fp);

        final LinearLayout cardHost = MockUi.col(a);
        room.addView(cardHost, MockUi.lp(-1, -2));
        room.addView(askBar(a, onAsk, german, ready), askLp(a));

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(-body.getPaddingLeft(), 0, -body.getPaddingRight(),
                PremiumUi.dp(a, CoachKScreen.ENTRY_TOP_DP));
        body.addView(room, cp);

        final int[] idx = {0};
        final Runnable[] show = new Runnable[1];
        show[0] = () -> {
            cardHost.removeAllViews();
            JSONObject s = qs.isEmpty() ? null : qs.get(idx[0]);
            // Frame caption plaque: theme left, counter right. The
            // counter is a quiet text row at the 64dp touch
            // floor (coachk25), never a chip
            // under the shell chrome.
            LinearLayout caption = MockUi.row(a);
            caption.setGravity(Gravity.CENTER_VERTICAL);
            String themeEn = s == null ? "Today" : s.optString("theme", "Your decision");
            String theme = german && s != null
                    ? germanText(s.optString("id"), "theme", themeEn)
                    : (german && s == null ? "Heute" : themeEn);
            TextView themeView = MockUi.mono(a, theme,
                    CoachKExhibitGeometry.steppedSp(12, roomWidthDp, fontScale),
                    PremiumUi.LABEL_MUTED_LAVENDER);
            themeView.setLetterSpacing(0f);
            // Coachk22: the theme wraps whole beside the
            // counter, never ellipsised; the caption reserve
            // already paid for its lines in the frame size.
            themeView.setEllipsize(null);
            themeView.setTag("coach-caption-theme");
            caption.addView(themeView, new LinearLayout.LayoutParams(0, -2, 1f));
            final TextView counter = MockUi.mono(a, "",
                    CoachKExhibitGeometry.steppedSp(12, roomWidthDp, fontScale),
                    MockUi.alpha(W.fg,
                            CoachKExhibitGeometry.LABEL_INK_ALPHA));
            counter.setTag("coach-counter");
            counter.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            counter.setSingleLine(true);
            counter.setPadding(PremiumUi.dp(a,
                    CoachKExhibitGeometry.ROW_INSET_DP), 0, 0, 0);
            counter.setText(heroCounter(idx[0], qs.size()));
            counter.setMinHeight(PremiumUi.dp(a,
                    CoachKExhibitGeometry.TOUCH_DP));
            counter.setMinimumHeight(PremiumUi.dp(a,
                    CoachKExhibitGeometry.TOUCH_DP));
            counter.setMinWidth(PremiumUi.dp(a,
                    CoachKExhibitGeometry.TOUCH_DP));
            counter.setMinimumWidth(PremiumUi.dp(a,
                    CoachKExhibitGeometry.TOUCH_DP));
            // Coachk23: one or no situation, the counter is
            // a caption, never a button to nowhere -- no
            // button role, no keyboard stop, no next promised.
            boolean counterAction = counterIsAction(qs.size());
            counter.setContentDescription(counterAction
                    ? a.getString(R.string.lint_a_mock_question_cd,
                            idx[0] + 1, qs.size())
                            + (german
                                    ? ". N\u00e4chste Situation anzeigen."
                                    : ". Show the next situation.")
                    : counterDescription(german, idx[0], qs.size()));
            if (counterAction) TrequoA11y.buttonRole(counter);
            counter.setFocusable(counterAction);
            counter.setOnClickListener(counterAction ? v -> {
                idx[0] = (idx[0] + 1) % qs.size();
                show[0].run();
                // Coachk24: the swap rebuilt the plaque under
                // the focused counter -- land focus on the
                // new counter and say the new situation, so
                // the room never drops its visitor at the
                // door. Motion unchanged (reveal settle).
                View landed = cardHost.findViewWithTag(
                        "coach-counter");
                View asked = cardHost.findViewWithTag(
                        "coach-question");
                if (landed != null) landed.requestFocus();
                TrequoA11y.announce(cardHost,
                        situationAnnouncement(german, idx[0],
                                qs.size(), asked instanceof TextView
                                        ? ((TextView) asked)
                                                .getText().toString()
                                        : ""));
            } : null);
            counter.setClickable(counterAction);
            caption.addView(counter);
            caption.setTag("coach-caption");
            cardHost.addView(caption, MockUi.lp(-1, -2));
            cardHost.addView(card(a, s, german, ready, verdictReserveDp, () -> {
                idx[0] = (idx[0] + 1) % qs.size();
                show[0].run();
            }, onDecide));
            // Coachk21: the next situation rises into the
            // frame's plaque like every wall (8dp/180ms,
            // rest exact); a counter tap never snaps.
            CoachKScreen.revealSettle(a, cardHost);
        };
        show[0].run();
    }

    /** A folded section in the Coach world; see {@link MockUi#section}. */
    static View section(Activity a, LinearLayout body, String title, String sub, boolean open, Runnable build) {
        return MockUi.section(a, body, W, title, sub, open, build);
    }

    static void expand(View header) {
        MockUi.expand(header);
    }

    private static LinearLayout.LayoutParams askLp(Activity a) {
        LinearLayout.LayoutParams l = MockUi.lp(-1, PremiumUi.dp(a, ASK_ROW_DP));
        l.topMargin = PremiumUi.dp(a, CoachKScreen.STAGE_AIR_DP);
        return l;
    }

    /** Up to five authored situations with at least three options, the due or weakest first. */
    static List<JSONObject> questions(Activity a, KeyValueStore kv) {
        List<JSONObject> out = new ArrayList<>();
        try {
            JSONArray all = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
            if (all == null) return out;
            DecisionEngine engine = new DecisionEngine(all, kv);
            for (String id : engine.queue(System.currentTimeMillis())) {
                JSONObject s = engine.get(id);
                if (usable(s)) out.add(s);
                if (out.size() >= MAX_TODAY) return out;
            }
            for (int i = 0; i < all.length() && out.size() < MAX_TODAY; i++) {
                JSONObject s = all.optJSONObject(i);
                if (usable(s) && !out.contains(s)) out.add(s);
            }
        } catch (Exception ignored) { /* Scenario list unreadable: return whatever was collected so far. */ }
        return out;
    }

    private static boolean usable(JSONObject s) {
        JSONArray o = s == null ? null : s.optJSONArray("options");
        return o != null && o.length() >= 3 && !s.optString("question").isEmpty() && DecisionEngine.rungOfScenario(s) != 1
                && !s.optString("question").startsWith("Worked example") && s.optString("question").length() <= 70
                && fits(s);
    }

    private static boolean fits(JSONObject s) {
        for (JSONObject o : three(s)) if (o.optString("t").length() > 70) return false;
        return true;
    }

    /** Three answers: the strong option and two others, in an order that does not always put the strong one first. */
    static List<JSONObject> three(JSONObject s) {
        JSONArray o = s.optJSONArray("options");
        JSONObject strong = null;
        List<JSONObject> rest = new ArrayList<>();
        for (int i = 0; i < o.length(); i++) {
            JSONObject x = o.optJSONObject(i);
            if (x == null) continue;
            if (strong == null && "strong".equals(x.optString("v"))) strong = x; else rest.add(x);
        }
        List<JSONObject> pick = new ArrayList<>();
        for (int i = 0; i < rest.size() && pick.size() < 2; i++) pick.add(rest.get(i));
        int slot = Math.floorMod(s.optString("id").hashCode(), 3);
        if (strong != null) pick.add(Math.min(slot, pick.size()), strong);
        return pick;
    }

    /** Quiet option row ground: transparent with a bottom
     *  hairline; selected adds only the 3dp gold left
     *  bar. No card-in-card. */
    private static LayerDrawable rowGround(Activity a, int selected) {
        LayerDrawable layers = new LayerDrawable(
                new android.graphics.drawable.Drawable[]{
                        new ColorDrawable(PremiumUi.TRANSPARENT),
                        new ColorDrawable(W.hairline()),
                        new ColorDrawable(selected)});
        layers.setLayerHeight(1, Math.max(1, PremiumUi.dp(a,
                CoachKExhibitGeometry.HAIRLINE_DP)));
        layers.setLayerGravity(1, Gravity.BOTTOM);
        layers.setLayerWidth(2, selected == 0 ? 0 : PremiumUi.dp(a,
                CoachKExhibitGeometry.BAR_DP));
        layers.setLayerGravity(2, Gravity.START);
        return layers;
    }

    private static View card(Activity a, JSONObject s, boolean german, boolean ready, int verdictReserveDp, Runnable next, Runnable onDecide) {
        // Plaque below the frame: huge question on calm ground,
        // then three plaque rows. No slab panel, no glass.
        LinearLayout block = MockUi.col(a);
        block.setTag("coach-card");
        if (s == null) {
            float emptyScale = a.getResources().getConfiguration().fontScale;
            TextView t = MockUi.disp(a, german ? "Keine Situation geladen." : "No situation is loaded.",
                    CoachKExhibitGeometry.questionSp(
                            HeroState.windowWidthDp(a), emptyScale), W.fg);
            TrequoA11y.heading(t);
            block.addView(t, withTop(a,
                    CoachKExhibitGeometry.ROW_AIR_DP));
            TextView programme = MockUi.sans(a, emptyProgramme(german, ready),
                    CoachKExhibitGeometry.steppedSp(16,
                            HeroState.windowWidthDp(a), emptyScale),
                    MockUi.alpha(W.fg,
                            CoachKExhibitGeometry.WALL_INK_ALPHA), false);
            programme.setTag("coach-empty-programme");
            programme.setLineSpacing(0,
                    CoachKExhibitGeometry.WALL_LEADING);
            block.addView(programme, withTop(a,
                    CoachKExhibitGeometry.ROW_AIR_DP));
            return block;
        }
        String id = s.optString("id");
        String question = german ? germanText(id, "question", s.optString("question"))
                : s.optString("question");
        float fontScale = a.getResources().getConfiguration().fontScale;
        TextView q = MockUi.disp(a, question,
                CoachKExhibitGeometry.questionSp(
                        HeroState.windowWidthDp(a), fontScale), W.fg);
        q.setTag("coach-question");
        TrequoA11y.heading(q);
        // Coachk22: autosize over four whole lines with a
        // stepped floor -- a fixed 20sp floor is 40dp
        // effective at 2.0x and clipped the DE question.
        q.setMaxLines(4);
        q.setEllipsize(null);
        q.setAutoSizeTextTypeUniformWithConfiguration(
                CoachKExhibitGeometry.questionFloorSp(fontScale),
                CoachKExhibitGeometry.questionSp(
                        HeroState.windowWidthDp(a), fontScale), 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams qp = MockUi.lp(-1, -2);
        qp.topMargin = PremiumUi.dp(a, CoachKScreen.STAGE_GAP_DP);
        block.addView(q, qp);

        LinearLayout panel = MockUi.col(a);
        panel.setTag("coach-options");
        LinearLayout.LayoutParams pp = MockUi.lp(-1, -2);
        pp.topMargin = PremiumUi.dp(a, CoachKScreen.STAGE_AIR_DP);
        block.addView(panel, pp);

        final TextView defend = MockUi.sans(a,
                german ? "Verteidige es schriftlich \u2192" : "Defend it in writing \u2192",
                CoachKExhibitGeometry.steppedSp(14,
                        HeroState.windowWidthDp(a), fontScale),
                MockUi.alpha(W.fg,
                            CoachKExhibitGeometry.WALL_INK_ALPHA), true);
        defend.setTag("coach-defend");
        defend.setContentDescription(defend.getText());
        // Reserved INVISIBLE, never GONE: picking an answer
        // must not shove the ask row down (coachk3).
        defend.setVisibility(onDecide == null ? View.GONE : View.INVISIBLE);
        // Coachk20: verdict space reserved blank -- no
        // instruction paragraph competing with the question;
        // the live region speaks only a real verdict.
        final TextView fb = MockUi.sans(a, "",
                CoachKExhibitGeometry.steppedSp(14,
                        HeroState.windowWidthDp(a), fontScale),
                W.fg, false);
        fb.setTag("coach-feedback");
        // Coachk26: the verdict is reading voice, at
        // the passage/quote leading; the geometry
        // reserve pays for every line of it.
        fb.setLineSpacing(0,
                CoachKExhibitGeometry.READING_LEADING);
        // Reserved verdict block: fixed lines + min height so
        // the room geometry is honest before and after a tap;
        // full why/cost in the live region (coachk3).
        TrequoA11y.liveRegion(fb);
        // Coachk22: the verdict hangs whole (why+cost, no
        // three-line ellipsis); the reserve is the longest
        // verdict the counter can show, so a tap or swap
        // never moves the ask row.
        fb.setEllipsize(null);
        fb.setMinHeight(PremiumUi.dp(a, verdictReserveDp));
        fb.setMinimumHeight(PremiumUi.dp(a, verdictReserveDp));
        final List<View> rows = new ArrayList<>();
        // Coachk23: the chosen answer is a state, not only
        // a gold bar -- radio semantics carry it to
        // TalkBack, gold stays the one visual accent.
        final int[] chosen = {-1};
        List<JSONObject> opts = three(s);
        String[] letters = {"A", "B", "C"};
        for (int i = 0; i < opts.size(); i++) {
            final JSONObject o = opts.get(i);
            String optId = o.optString("id");
            String labelText = german ? germanText(id, "opt:" + optId, o.optString("t"))
                    : o.optString("t");
            LinearLayout row = MockUi.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            // Coachk26: answer rows on the plaque
            // measure (14 inset, 12 air both sides),
            // lining up with entrance/room/viva rows.
            row.setPadding(PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_INSET_DP),
                    PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_AIR_DP),
                    PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_INSET_DP),
                    PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_AIR_DP));
            row.setMinimumHeight(PremiumUi.dp(a,
                    CoachKExhibitGeometry.optionRowDp(
                            labelText.length(),
                            HeroState.windowWidthDp(a), fontScale)));
            row.setBackground(rowGround(a, 0));
            TextView b = MockUi.mono(a, letters[i],
                    CoachKExhibitGeometry.steppedSp(12,
                            HeroState.windowWidthDp(a), fontScale),
                    MockUi.alpha(W.fg,
                            CoachKExhibitGeometry.LABEL_INK_ALPHA));
            row.addView(b, MockUi.lp(PremiumUi.dp(a,
                    CoachKExhibitGeometry.INDEX_COL_DP), -2));
            TextView label = MockUi.sans(a, labelText,
                    CoachKExhibitGeometry.steppedSp(OPTION_LABEL_SP,
                            HeroState.windowWidthDp(a), fontScale), W.fg, false);
            // Coachk22: the answer hangs whole on its
            // plaque, every line; the content description
            // still carries the full label for TalkBack.
            label.setEllipsize(null);
            label.setLineSpacing(0,
                    CoachKExhibitGeometry.WALL_LEADING);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
            final int rowIndex = i;
            row.setClickable(true);
            TrequoA11y.checkableRole(row, true,
                    () -> chosen[0] == rowIndex);
            row.setFocusable(true);
            row.setContentDescription(a.getString(
                    R.string.lint_a_mock_answer_cd, letters[i], labelText));
            MockUi.press(row);
            row.setOnClickListener(v -> {
                chosen[0] = rowIndex;
                for (View r : rows) {
                    r.setBackground(rowGround(a, 0));
                    r.setSelected(r == row);
                }
                String verdict = o.optString("v");
                // Gold once, on the selected plaque row; the verdict
                // word in the feedback carries strong/risky, so no
                // green/red is spent here.
                row.setBackground(rowGround(a, ExhibitRoom.GOLD));
                String label2 = "strong".equals(verdict)
                        ? (german ? "Starke Lesart." : "Strong read.")
                        : "risky".equals(verdict)
                        ? (german ? "Riskant." : "Risky.")
                        : (german ? "Vertretbar." : "Defensible.");
                String why = german ? germanText(id, "why:" + optId, o.optString("why"))
                        : o.optString("why");
                String cost = german ? germanText(id, "cost:" + optId, o.optString("cost"))
                        : o.optString("cost");
                // Coachk24: chosen -- now the row may act.
                defend.setEnabled(defendActs(true, onDecide != null));
                defend.setClickable(defendActs(true, onDecide != null));
                defend.setFocusable(defendActs(true, onDecide != null));
                defend.setVisibility(onDecide == null ? View.GONE : View.VISIBLE);
                if (onDecide != null) CoachKScreen.revealSettle(a, defend);
                String verdictText = a.getString(R.string.lint_a_mock_why_cost, label2, why, cost.isEmpty() ? "" : a.getString(R.string.lint_a_mock_cost, cost));
                fb.setText(verdictText);
                fb.setContentDescription(verdictText);
            });
            rows.add(row);
            panel.addView(row, MockUi.lp(-1, -2));
        }
        panel.addView(fb, withTop(a,
                CoachKExhibitGeometry.ROW_AIR_DP));
        if (onDecide != null) {
            defend.setPadding(PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_INSET_DP),
                    PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_AIR_DP),
                    PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_INSET_DP),
                    PremiumUi.dp(a,
                            CoachKExhibitGeometry.ROW_AIR_DP));
            defend.setLineSpacing(0,
                    CoachKExhibitGeometry.WALL_LEADING);
            defend.setGravity(Gravity.CENTER_VERTICAL);
            defend.setMinHeight(PremiumUi.dp(a,
                    CoachKExhibitGeometry.TOUCH_DP));
            defend.setMinimumHeight(PremiumUi.dp(a,
                    CoachKExhibitGeometry.TOUCH_DP));
            // Coachk24: reserved space, never a reserved
            // action -- inert until an answer is chosen.
            defend.setEnabled(defendActs(false, true));
            defend.setClickable(defendActs(false, true));
            defend.setFocusable(defendActs(false, true));
            TrequoA11y.buttonRole(defend);
            defend.setOnClickListener(v -> onDecide.run());
            panel.addView(defend, withTop(a,
                    CoachKScreen.LABEL_GAP_DP));
        }
        return block;
    }

    private static LinearLayout.LayoutParams withTop(Activity a, int dp) {
        LinearLayout.LayoutParams l = MockUi.lp(-1, -2);
        l.topMargin = PremiumUi.dp(a, dp);
        return l;
    }

    private static View askBar(Activity a, Runnable onAsk, boolean german, boolean ready) {
        // Exhibit hairline row, square: no pill, no orb disc.
        // Gold stays on the selected plaque row; arrow lavender.
        FrameLayout bar = new FrameLayout(a);
        bar.setTag("coach-ask-bar");
        bar.setBackground(rowGround(a, 0));
        // Coachk26: ask row on the plaque measure;
        // its label edge lines up with the answers.
        bar.setPadding(PremiumUi.dp(a,
                        CoachKExhibitGeometry.ROW_INSET_DP),
                PremiumUi.dp(a,
                        CoachKExhibitGeometry.ROW_AIR_DP),
                PremiumUi.dp(a,
                        CoachKExhibitGeometry.ROW_INSET_DP),
                PremiumUi.dp(a,
                        CoachKExhibitGeometry.ROW_AIR_DP));
        TextView t = MockUi.sans(a, askBarLabel(german, ready),
                CoachKExhibitGeometry.steppedSp(16, HeroState.windowWidthDp(a),
                        a.getResources().getConfiguration().fontScale),
                MockUi.alpha(W.fg,
                            CoachKExhibitGeometry.WALL_INK_ALPHA), false);
        t.setLineSpacing(0, CoachKExhibitGeometry.WALL_LEADING);
        bar.addView(t, MockUi.fl(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START));
        TextView arrow = MockUi.sans(a, "\u2192",
                CoachKExhibitGeometry.steppedSp(20,
                        HeroState.windowWidthDp(a),
                        a.getResources().getConfiguration().fontScale),
                W.fg, true);
        arrow.setGravity(Gravity.CENTER);
        bar.addView(arrow, MockUi.fl(
                PremiumUi.dp(a, CoachKExhibitGeometry.TOUCH_DP),
                PremiumUi.dp(a, CoachKExhibitGeometry.TOUCH_DP),
                Gravity.CENTER_VERTICAL | Gravity.END));
        // Coachk24: no handler, no button -- a caption
        // row, never a live-looking dead tap.
        boolean acts = askBarActs(onAsk != null);
        bar.setClickable(acts);
        if (acts) TrequoA11y.buttonRole(bar);
        bar.setFocusable(acts);
        bar.setContentDescription(askBarLabel(german, ready));
        if (acts) bar.setOnClickListener(v -> onAsk.run());
        return bar;
    }

    /**
     * German hero text for the five usable scenarios (the only ones
     * {@link #questions} can show: question and shown options fit).
     * Field is theme | question | opt:&lt;optionId&gt; | why:&lt;id&gt;
     * | cost:&lt;id&gt;. Unknown id/field returns the EN fallback, so a
     * future scenario degrades to English chrome-complete, never blank.
     * Pure; coverage pinned by CoachKExhibitRedesignTest.
     */
    static String germanText(String scenarioId, String field, String fallback) {
        String key = scenarioId + "|" + field;
        switch (key) {
            case "final-cold|theme": return "Letztes Drittel";
            case "final-cold|question": return "Innen, außen oder quer zum Stürmer?";
            case "final-cold|opt:outside-cutback": return "Außen an ihm vorbei, flach auf den Lauf des Stürmers zurücklegen";
            case "final-cold|why:outside-cutback": return "Verweigert die Falle: außen schlägt seine Körperstellung, und der Rückpass findet den Stürmer mit Blick zum Tor.";
            case "final-cold|cost:outside-cutback": return "Erholt er sich, bist du an der Linie festgesetzt, der Verfolger kommt an.";
            case "final-cold|opt:inside-pass": return "Innen annehmen, aber vor dem Schuss quer zum Stürmer passen";
            case "final-cold|why:inside-pass": return "Nutzt seine Einladung gegen ihn — der Pass, nicht der Schuss mit dem schwachen Fuß.";
            case "final-cold|cost:inside-pass": return "Sein Partner steht torseitig zum Stürmer und kann abfangen.";
            case "final-cold|opt:inside-shot": return "Nach innen ziehen und mit dem rechten Fuß schießen";
            case "final-cold|why:inside-shot": return "Ein Schuss ist ein Schuss, aber genau der Abschluss, für den er und der Torwart geprobt haben.";
            case "final-cold|cost:inside-shot": return "Schuss mit dem schwachen Fuß in die gesetzte Position des Torwarts.";
            case "build-cold-2|theme": return "Spielaufbau";
            case "build-cold-2|question": return "Lang auf den Stürmer, breit zum Flügel oder kurz zum markierten Sechser?";
            case "build-cold-2|opt:wide-winger": return "Breit rechts zum freien Flügelspieler clippen, Team rückt dahinter nach";
            case "build-cold-2|why:wide-winger": return "Spielt dorthin, wo der Bogen nicht ist, zum freien Mann, und gewinnt Raum bei Führung.";
            case "build-cold-2|cost:wide-winger": return "Ein geclippter Ball kann ins Aus driften oder zurück geköpft werden.";
            case "build-cold-2|opt:long-pin": return "Lang in den festgesetzten Stürmer für den Flick-on treiben";
            case "build-cold-2|why:long-pin": return "Fast so gut: der Stürmer macht daraus einen Zweikampf, den du gewinnen kannst, und das Team ruht.";
            case "build-cold-2|cost:long-pin": return "Der zweite Ball ist ein Münzwurf an der Mittellinie.";
            case "build-cold-2|opt:short-pivot": return "Kurz zum Sechser rollen, trotz des Markierers";
            case "build-cold-2|why:short-pivot": return "Hält den Ball, wenn er seinen Mann dreht, aber er empfängt mit Blick zum eigenen Tor unter Kontakt.";
            case "build-cold-2|cost:short-pivot": return "Eine schwere Annahme ist eine Chance gegen dich.";
            case "trans-cold-2|theme": return "Umschalten";
            case "trans-cold-2|question": return "Konter fahren oder Ballbesitz sichern?";
            case "trans-cold-2|opt:drive-pass": return "Vorwärts fahren, den Flügelspieler hinter seinen Außenverteidiger stecken, bevor sie sich sortieren";
            case "trans-cold-2|why:drive-pass": return "Nutzt den festgesetzten Mann und den gleichauf laufenden Läufer im Zwei-Sekunden-Fenster.";
            case "trans-cold-2|cost:drive-pass": return "Ein loser Pass ist ein 2-gegen-2 gegen dich.";
            case "trans-cold-2|opt:drive-carry": return "Vorwärts tragen, den Pass verzögern, bis ein Verteidiger sich festlegt";
            case "trans-cold-2|why:drive-carry": return "Gleicher Angriff, mehr Kontrolle — aber jede Berührung lässt ihr Mittelfeld zurückkommen.";
            case "trans-cold-2|cost:drive-carry": return "Aus dem 3-gegen-3 wird ein 3-gegen-5.";
            case "trans-cold-2|opt:secure-side": return "Seitwärts zum Außenverteidiger spielen und sauber aufbauen";
            case "trans-cold-2|why:secure-side": return "Sicherer Ballbesitz, aber er gibt einen Konter zurück, den die meisten Teams nehmen würden.";
            case "trans-cold-2|cost:secure-side": return "Sie sortieren sich wieder in ihren Block.";
            case "read-guided|theme": return "Spiel lesen";
            case "read-guided|question": return "Geführt: Hinweise ankreuzen, dann wählen, wohin die Einheiten gehen.";
            case "read-guided|opt:cutback-week": return "Beide Einheiten: Rückpass-Muster und die Läufe, die sie erzeugen";
            case "read-guided|why:cutback-week": return "Investiert knappe Zeit in das Muster mit 0,30 xG pro Schuss und die Bewegungen dahinter.";
            case "read-guided|cost:cutback-week": return "Das Flankenvolumen sinkt; Gegner bleiben vielleicht von der Grundlinie weg.";
            case "read-guided|opt:split": return "Eine Einheit Rückpässe, eine Einheit Flanken und Kopfbälle";
            case "read-guided|why:split": return "Sichert ab, halbiert aber die Wiederholungen des Musters, das sich auszahlt.";
            case "read-guided|cost:split": return "Kein Muster ist bis zum Spieltag eingeschliffen.";
            case "read-guided|opt:cross-week": return "Beide Einheiten: Flankenqualität und Angriffskopfbälle";
            case "read-guided|why:cross-week": return "Verbessert ein echtes Muster, aber von einer Basis von 0,09 xG pro Schuss.";
            case "read-guided|cost:cross-week": return "Bessere Flanken enden weiter in umkämpften Kopfbällen.";
            case "read-cold|theme": return "Spiel lesen";
            case "read-cold|question": return "Kalt: Die Zahlen liegen nah beieinander. Was entscheidet?";
            case "read-cold|opt:recreate-b": return "B nachbauen: Rückpass zum Abschluss mit dem starken Fuß gegen einen bewegten Torwart";
            case "read-cold|why:recreate-b": return "Der Kontext dreht die Schlagzeilen-Zahlen: B ist die wiederholbarere, ausführbarere Chance.";
            case "read-cold|cost:recreate-b": return "Rückpässe brauchen Zugang zur Grundlinie, den Gegner verteidigen werden.";
            case "read-cold|opt:recreate-a": return "A nachbauen: zentrale Stürmerchancen, dem höheren xG vertrauen";
            case "read-cold|why:recreate-a": return "Zentrale Chancen aus 12 m sind allgemein Gold — aber der Kontext hier ist die harte Version.";
            case "read-cold|cost:recreate-a": return "Abschlüsse mit dem schwachen Fuß unter Druck bleiben niedrig in der Verwertung.";
            case "read-cold|opt:both-equal": return "Beide als gleich behandeln und beide Muster gleich trainieren";
            case "read-cold|why:both-equal": return "Ehrlich zur Unsicherheit, aber Trainingszeit ist knapp und die Kontexte unterscheiden sich.";
            case "read-cold|cost:both-equal": return "Teilt Wiederholungen zwischen einer harten und einer leichten Ausführung.";
            default: return fallback;
        }
    }

}
