package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Editorial Learn landing. Featured concepts, real stored-evidence focus and authored tactical challenges
 * replace a wall of 344 lesson rows. Every label is authored lesson data or an explicit statement of a
 * saved result; no weakness, progress or score is inferred.
 */
final class ImmersiveDiscovery {
    static final String TAG = "learn.discovery";
    static final String FEATURED_TAG = "learn.featured";
    static final String FOCUS_TAG = "learn.focus";
    static final String CHALLENGE_TAG = "learn.challenge";
    private static final double REVISIT_BELOW = 0.75;

    private ImmersiveDiscovery() {
    }

    static void add(MainActivity a) {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setTag(TAG);
        root.setContentDescription(root.getContext().getString(R.string.cd_editorial_discovery));
        addFeatured(a, root);
        addFocus(a, root);
        addChallenges(a, root);
        a.body.addView(root, new LinearLayout.LayoutParams(-1, -2));
    }

    private static void addFeatured(MainActivity a, LinearLayout root) {
        root.addView(sectionLabel(a, "Featured concepts"));
        List<JSONObject> ordered = LearnModel.orderByStage(a.curriculum.tracks());
        HorizontalScrollView scroller = new HorizontalScrollView(a);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        LinearLayout strip = a.row(a);
        int[] photos = {R.drawable.photo_ball_grass, R.drawable.photo_stadium_aerial};
        int[] widths = {290, 240};
        int n = Math.min(2, ordered.size());
        for (int i = 0; i < n; i++) {
            JSONObject track = ordered.get(i);
            String lessonId = nextLessonId(a, track);
            if (lessonId.isEmpty()) continue;
            FrameLayout panel = new FrameLayout(a);
            panel.setTag(FEATURED_TAG);
            ImageView photo = new ImageView(a);
            PhotoPanel.gradedPhoto(photo, photos[i % photos.length],
                    PhotoDecode.BAND_W, PhotoDecode.BAND_H);
            photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            panel.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            panel.addView(ImmersiveJourney.scrim(a), new FrameLayout.LayoutParams(-1, -1));
            LinearLayout copy = new LinearLayout(a);
            copy.setOrientation(LinearLayout.VERTICAL);
            copy.setGravity(Gravity.BOTTOM);
            int p = TrequoTheme.space(a, 4);
            copy.setPadding(p, p, p, p);
            copy.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView kicker = TrequoUi.text(a, String.format(Locale.ROOT, "%02d  ·  %s",
                    track.optInt("num"), LearnModel.stageOf(track).toUpperCase(Locale.ROOT)),
                    TrequoTheme.TEXT_LABEL, PremiumUi.LABEL_MUTED_LAVENDER, true);
            kicker.setLetterSpacing(0f);
            copy.addView(kicker);
            TextView name = TrequoUi.text(a, track.optString("name"), TrequoTheme.TEXT_TITLE,
                    TrequoTheme.TEXT, true);
            name.setTypeface(TrequoType.display(a));
            name.setIncludeFontPadding(false);
            copy.addView(name);
            JSONArray outcomes = track.optJSONArray("outcomes");
            if (outcomes != null && outcomes.length() > 0) {
                TextView outcome = TrequoUi.text(a, outcomes.optString(0), TrequoTheme.TEXT_CAPTION,
                        TrequoTheme.TEXT_SECONDARY, false);
                copy.addView(outcome);
            }
            copy.addView(action(a, "Enter the concept", () -> ImmersivePhaseSession.open(a, lessonId)),
                    new LinearLayout.LayoutParams(-1, -2));
            panel.addView(copy, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
            final String id = lessonId;
            panel.setContentDescription("Enter the concept, " + track.optString("name") + ". Opens the authored lesson sequence.");
            panel.setClickable(true);
            TrequoA11y.buttonRole(panel);
            panel.setFocusable(true);
            panel.setOnClickListener(v -> ImmersivePhaseSession.open(a, id));
            TrequoTheme.pressFeedback(panel);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(PremiumUi.dp(a, widths[i % widths.length]), TrequoTokens.scaledPx(a, 240));
            lp.rightMargin = PremiumUi.dp(a, 10);
            strip.addView(panel, lp);
        }
        scroller.addView(strip);
        root.addView(scroller);
    }

    private static void addFocus(MainActivity a, LinearLayout root) {
        root.addView(sectionLabel(a, "Where to focus"));
        List<String> ids = focusLessons(a);
        if (ids.isEmpty()) {
            TextView none = TrequoUi.text(a, "No saved quiz result yet. Finish one to see a real focus.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            none.setTag(FOCUS_TAG);
            root.addView(none);
            return;
        }
        for (String id : ids) {
            JSONObject lesson = a.curriculum.lesson(id);
            if (lesson == null) continue;
            int[] score = LearnRetrieval.parseScore(a.store.get("quiz." + id, ""));
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setTag(FOCUS_TAG);
            row.setPadding(0, TrequoTheme.space(a, 2), 0, TrequoTheme.space(a, 2));
            TextView name = TrequoUi.text(a, lesson.optString("title"), TrequoTheme.TEXT_HEADING,
                    TrequoTheme.TEXT, true);
            name.setTypeface(TrequoType.display(a));
            row.addView(name);
            row.addView(TrequoUi.text(a, score[0] + " of " + score[1] + " correct in your saved quiz",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            row.addView(action(a, "Revisit this", () -> ImmersivePhaseSession.open(a, id)));
            row.setContentDescription("Saved quiz result. " + lesson.optString("title") + ". "
                    + score[0] + " of " + score[1] + " correct. Revisit this.");
            root.addView(row);
        }
    }

    private static void addChallenges(MainActivity a, LinearLayout root) {
        root.addView(sectionLabel(a, "Tactical challenges"));
        List<String> ids = focusLessons(a);
        boolean authoredOnly = ids.isEmpty();
        if (authoredOnly) {
            for (JSONObject t : LearnModel.orderByStage(a.curriculum.tracks())) {
                JSONArray items = t.optJSONArray("lessons");
                for (int i = 0; items != null && i < items.length() && ids.size() < 2; i++) {
                    JSONObject ref = items.optJSONObject(i);
                    if (ref != null && a.curriculum.lesson(ref.optString("id")) != null
                            && a.curriculum.lesson(ref.optString("id")).optJSONObject("situationScene") != null) {
                        ids.add(ref.optString("id"));
                    }
                }
            }
        }
        for (String id : ids) {
            JSONObject lesson = a.curriculum.lesson(id);
            JSONObject situation = lesson == null ? null : lesson.optJSONObject("situationScene");
            if (situation == null) continue;
            JSONArray critique = lesson.optJSONArray("critique");
            // a critique entry that is not an array has no prompt (same J8 shape
            // as the lessons arrays: a single bad element never NPEs the screen)
            JSONArray firstCritique = critique == null || critique.length() == 0 ? null : critique.optJSONArray(0);
            String prompt = firstCritique == null ? "" : firstCritique.optString(0, "").trim();
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setTag(CHALLENGE_TAG);
            row.setPadding(0, TrequoTheme.space(a, 2), 0, TrequoTheme.space(a, 3));
            row.addView(TrequoUi.text(a, authoredOnly ? "Authored starting point · not a weakness"
                            : "From your saved result", TrequoTheme.TEXT_LABEL, PremiumUi.LABEL_MUTED_LAVENDER, true));
            TextView cap = TrequoUi.text(a, situation.optString("cap"), TrequoTheme.TEXT_BODY,
                    TrequoTheme.TEXT, false);
            cap.setTypeface(TrequoType.body(a));
            row.addView(cap);
            if (!prompt.isEmpty()) row.addView(TrequoUi.text(a, prompt, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false));
            row.addView(action(a, "Take the decision", () -> ImmersivePhaseSession.open(a, id)));
            row.setContentDescription((authoredOnly ? "Authored starting point, not a weakness. " : "From your saved result. ")
                    + situation.optString("cap") + ". Take the decision.");
            root.addView(row);
        }
    }

    private static List<String> focusLessons(MainActivity a) {
        List<String> out = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (JSONObject track : LearnModel.orderByStage(a.curriculum.tracks())) {
            JSONArray items = track.optJSONArray("lessons");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject ref = items.optJSONObject(i);
                if (ref != null) ids.add(ref.optString("id"));
            }
        }
        double worst = REVISIT_BELOW;
        String best = "";
        for (String id : ids) {
            int[] score = LearnRetrieval.parseScore(a.store.get("quiz." + id, ""));
            if (score == null) continue;
            double ratio = (double) score[0] / score[1];
            if (ratio < worst) { worst = ratio; best = id; }
        }
        if (!best.isEmpty()) out.add(best);
        return out;
    }

    private static String nextLessonId(MainActivity a, JSONObject track) {
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && a.store.getInt("mastery." + item.optString("id"), 0) < 2) return item.optString("id");
        }
        JSONObject first = items == null || items.length() == 0 ? null : items.optJSONObject(0);
        return first == null ? "" : first.optString("id");
    }

    private static TextView sectionLabel(MainActivity a, String label) {
        TextView t = TrequoUi.text(a, label, TrequoTheme.TEXT_LABEL, PremiumUi.LABEL_MUTED_LAVENDER, true);
        t.setLetterSpacing(0f);
        t.setPadding(0, TrequoTheme.space(a, 5), 0, TrequoTheme.space(a, 2));
        return t;
    }

    private static TextView action(MainActivity a, String label, Runnable runnable) {
        // Exhibit plaque row, not a boxed primary button: the
        // discovery actions are below-fold family, same grammar
        // as the hero plaque (whole-family residual 2026-12-30).
        TextView t = LearnHubBlocks.plaqueAction(a, label, runnable);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(a, 2);
        t.setLayoutParams(lp);
        return t;
    }
}
