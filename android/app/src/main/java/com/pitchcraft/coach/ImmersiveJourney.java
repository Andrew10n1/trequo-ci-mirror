package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Shared staging for the connected journey: track photograph, editorial type and tokens are the same on
 * the Learn track, the lesson scene, the Reader opener and story mode. Nothing here invents lesson content,
 * progress or statistics: the kicker, title and question all come from the authored lesson.
 *
 * New Immersive* file in the learning-journey workstream. No new dependency, dark-mode tokens only.
 */
final class ImmersiveJourney {
    static final String SCENE_OPENER_TAG = "immersive.scene-opener";
    static final String PRACTICE_BRIDGE_TAG = "immersive.practice-bridge";
    static final String STORY_IDENTITY_TAG = "immersive.story-identity";
    static final String STORY_HANDOFF_TAG = "immersive.story-handoff";
    static final String HANDOFF_PREFIX = "story.handoff.";

    private ImmersiveJourney() {
    }

    static String handoffKey(String lessonId) {
        return HANDOFF_PREFIX + lessonId;
    }

    /**
     * Today's session lesson: the first lesson of the one daily plan, so Learn and Home name the same lesson.
     * Computes the plan, so call it once per render (LearnHub keeps the result in todaySessionId).
     */
    static String sessionLessonId(MainActivity a) {
        // The same lesson Home's cover opens: the first lesson of today's plan (TodayPlan), else the authored next lesson.
        TodayPlan.Result today = TodayPlan.compute(a, System.currentTimeMillis());
        JSONObject first = TodayPlan.firstLesson(today.plan.items, a.curriculum.tracks(), a.lessonsView());
        if (first != null && !first.optString("id").isEmpty()) return first.optString("id");
        JSONObject next = a.nextLesson();
        if (next != null && !next.optString("id").isEmpty()) return next.optString("id");
        return a.store.get("active.lesson", "");
    }

    /**
     * Type-safe read view of the existing "pitchcraft" preferences. Some genuine keys are stored as integers
     * (mastery, practice); the shared evidence reader asks for them as strings. Converting the real stored value
     * to its string form keeps the evidence honest and avoids a cast failure. No key is added, renamed or written
     * here; writes still go through the existing store.
     */
    static KeyValueStore readableStore(MainActivity a) {
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                Object value = a.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).getAll().get(key);
                if (value == null) return fallback;
                return value instanceof String ? (String) value : String.valueOf(value);
            }

            @Override public void put(String key, String value) {
                a.store.put(key, value);
            }
        };
    }

    /** The plan's own reason, written only from the coach's stored results and authored lesson data. */
    static String sessionReason(MainActivity a, CurriculumRepository curriculum, KeyValueStore store, String lessonId) {
        return ImmersivePhasePlan.build(curriculum, store, lessonId).reason;
    }

    /**
     * Editorial entry into the learning environment: one reason, one action. It sits above the track rail so
     * discovery stays immersive and the next step is explained, never counted as a vanity metric.
     * The card opens like an FM fixture card: Spieltag + today's date above the serif title.
     */
    static LinearLayout sessionEntry(MainActivity a, String lessonId, Runnable onOpen) {
        LinearLayout card = TrequoUi.card(a);
        card.setTag("immersive.session-entry");
        String reason = sessionReason(a, a.curriculum, new StoreKeyValue(a.store), lessonId);
        card.setContentDescription("Trequo intelligence. Why this is your next session. " + reason
                + " Enter the learning environment.");
        card.addView(kicker(a, "TREQUO INTELLIGENCE"));
        card.addView(fixtureLine(a));
        TextView title = heading(a, "Why this is your next session");
        card.addView(title);
        TextView why = TrequoUi.text(a, reason, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        why.setTypeface(TrequoType.body(a));
        why.setLineSpacing(0f, 1.15f);
        why.setPadding(0, TrequoTheme.space(a, 2), 0, 0);
        card.addView(why);
        TextView action = TrequoUi.primaryButton(a, "Enter the learning environment",
                onOpen == null ? () -> { } : onOpen);
        // The long label wraps beside the arrow disc instead of
        // shrinking/ellipsizing (LargerTextScan 1.3x, CI #1039: the
        // autosize-to-one-line label still ellipsized).
        for (View v : HubSmokeSupportLite.all(action)) {
            if (v instanceof TextView && "Enter the learning environment".contentEquals(((TextView) v).getText())) {
                TextView label = (TextView) v;
                label.setMaxLines(2);
                label.setEllipsize(null);
                label.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
            }
        }
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = TrequoTheme.space(a, 3);
        card.addView(action, ap);
        return card;
    }

    /**
     * Track number of a lesson from the already-loaded repository. Never construct a second
     * CurriculumRepository here: re-parsing the whole curriculum on every lesson render costs heap.
     */
    static int trackNumber(CurriculumRepository curriculum, String lessonId) {
        if (curriculum == null || lessonId == null) return 0;
        JSONObject track = curriculum.findTrackForLesson(lessonId);
        return track == null ? 0 : track.optInt("num");
    }

    /** The first authored assessment prompt, or the empty string. The Reader opener uses this same rule. */
    static String openingQuestion(JSONObject lesson) {
        JSONArray quiz = lesson == null ? null : lesson.optJSONArray("quiz");
        JSONObject first = quiz == null || quiz.length() == 0 ? null : quiz.optJSONObject(0);
        return first == null ? "" : first.optString("q", "").trim();
    }

    /**
     * The Reader's photographic opener language at lesson entry: same track photograph, display face, accent
     * kicker, authored question and one action. It is deliberately shorter than the Reader's full-bleed stage
     * so the animated pitch remains visible without a scroll. Copy is never invented.
     */
    static View sceneOpener(MainActivity a, String lessonId, JSONObject lesson, Runnable onEnter) {
        return sceneOpener(a, lessonId, lesson, onEnter, true);
    }

    /**
     * The scene opener. With {@code showTitle} false the editorial hero above already carries the lesson
     * title, so the card keeps only the opening question and the cream continuation.
     */
    static View sceneOpener(MainActivity a, String lessonId, JSONObject lesson, Runnable onEnter, boolean showTitle) {
        return buildSceneOpener(a, lessonId, lesson, onEnter, showTitle);
    }

    private static View buildSceneOpener(MainActivity a, String lessonId, JSONObject lesson, Runnable onEnter, boolean showTitle) {
        Context c = a;
        int photo = LearnHubText.trackHeroRes(trackNumber(a.curriculum, lessonId));
        String track = lesson == null ? "" : lesson.optString("track", "").trim();
        String title = lesson == null ? "" : lesson.optString("title", "").trim();
        String question = openingQuestion(lesson);
        float scale = c.getResources().getConfiguration().fontScale;
        boolean large = scale > 1.15f;

        // Exhibit room (whole Lesson family, 2026-12-30): the track
        // photograph is framed artwork inset on the dark room ground,
        // never a full-bleed wash behind type; copy is its plaque
        // below/over the frame foot, gold spent once on the CTA arrow.
        FrameLayout opener = new FrameLayout(c);
        opener.setBackgroundColor(ExhibitRoom.GROUND);
        if (photo != 0) {
            ImageView image = new ImageView(c);
            PhotoPanel.gradedPhoto(image, photo,
                    PhotoDecode.HERO_W, PhotoDecode.HERO_H);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int inset = PremiumUi.dp(c, ExhibitRoom.COPY_COL_DP);
            FrameLayout.LayoutParams photoLp =
                    new FrameLayout.LayoutParams(-1, -1);
            photoLp.setMargins(inset, PremiumUi.dp(c, 18), inset, 0);
            opener.addView(image, photoLp);
            FrameLayout.LayoutParams scrimLp =
                    new FrameLayout.LayoutParams(-1, -1);
            scrimLp.setMargins(inset, PremiumUi.dp(c, 18), inset, 0);
            opener.addView(scrim(c), scrimLp);
            View frame = new View(c);
            frame.setTag("lesson-opener-frame");
            GradientDrawable frameBg = new GradientDrawable();
            frameBg.setColor(android.graphics.Color.TRANSPARENT);
            frameBg.setStroke(Math.max(1, PremiumUi.dp(c, 1)),
                    PremiumUi.HAIRLINE);
            frame.setBackground(frameBg);
            frame.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            frame.setClickable(false);
            FrameLayout.LayoutParams frameLp =
                    new FrameLayout.LayoutParams(-1, -1);
            frameLp.setMargins(inset, PremiumUi.dp(c, 18), inset, 0);
            opener.addView(frame, frameLp);
        }

        LinearLayout copy = new LinearLayout(c);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.BOTTOM);
        int pad = TrequoTheme.space(c, 4);
        copy.setPadding(pad, pad, pad, pad);
        copy.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (!track.isEmpty()) {
            TextView kick = kicker(c, track.toUpperCase(Locale.ROOT));
            kick.setTextColor(TrequoTheme.TEXT_MUTED);
            copy.addView(kick);
        }

        if (showTitle) {
            TextView heading = TrequoUi.text(c, title, large ? 15f : 18f, TrequoTheme.TEXT, true);
            ExhibitRoom.exhibitHeadline(heading, 34);
            heading.setMaxLines(3);
            heading.setIncludeFontPadding(false);
            heading.setLineSpacing(0f, 1.04f);
            copy.addView(heading);
        } else {
            // The lesson's own opener carries the display title under the photograph, as the mockup does.
            TextView heading = TrequoUi.text(c, title, large ? 26f : 30f, TrequoTheme.TEXT, true);
            ExhibitRoom.exhibitHeadline(heading, 44);
            heading.setMaxLines(3);
            heading.setIncludeFontPadding(false);
            heading.setLineSpacing(0f, .98f);
            copy.addView(heading);
        }

        if (!question.isEmpty()) {
            View rule = new View(c);
            rule.setBackgroundColor(PremiumUi.HAIRLINE);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    Math.round(24 * c.getResources().getDisplayMetrics().density),
                    Math.max(2, Math.round(2 * c.getResources().getDisplayMetrics().density)));
            rp.topMargin = TrequoTheme.space(c, 2);
            copy.addView(rule, rp);
            TextView q = TrequoUi.text(c, question, large ? TrequoTheme.TEXT_BODY : 14f,
                    TrequoTheme.TEXT, false);
            q.setTypeface(TrequoType.body(c));
            q.setLineSpacing(0f, 1.12f);
            q.setPadding(0, TrequoTheme.space(c, 1), 0, TrequoTheme.space(c, 2));
            copy.addView(q);
        }
        // Gold slab deleted: Enter is the exhibit hairline CTA row;
        // the one gold on the opener is its arrow. Primary tag and
        // handler kept, so the one-primary grammar is unchanged.
        TextView enter = TrequoUi.primaryButton(c,
                c.getString(R.string.cd_enter_scene),
                onEnter == null ? () -> { } : onEnter);
        ExhibitRoom.exhibitCta(enter, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, true);
        copy.addView(enter, new LinearLayout.LayoutParams(-1, -2));
        if (!showTitle) {
            TextView button = (TextView) copy.getChildAt(copy.getChildCount() - 1);
            button.setTag("scene-enter");
            button.setContentDescription(button.getContext().getString(R.string.cd_enter_scene));
            if (onEnter != null) button.setOnClickListener(v -> onEnter.run());
        }
        opener.addView(copy, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        opener.setTag(SCENE_OPENER_TAG);
        opener.setContentDescription((track.isEmpty() ? "" : track + ". ") + title + ". "
                + question + " " + c.getString(R.string.cd_enter_scene) + ".");
        return opener;
    }

    /**
     * One visible handoff from the scene into the active coaching decision. It sits above the source notes,
     * so the learner does not scroll through editorial meta before the first thing they actually do.
     */
    static LinearLayout practiceBridge(Context c, String situationCap, Runnable onEnter) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable plaque = new GradientDrawable();
        plaque.setColor(android.graphics.Color.TRANSPARENT);
        plaque.setStroke(Math.max(1, PremiumUi.dp(c, 1)),
                PremiumUi.HAIRLINE);
        root.setBackground(plaque);
        int plaquePad = PremiumUi.dp(c, 16);
        root.setPadding(plaquePad, plaquePad, plaquePad, plaquePad);
        root.setTag(PRACTICE_BRIDGE_TAG);
        root.setContentDescription("Next in this journey. Your coaching decision. "
                + (situationCap == null ? "" : situationCap) + " Enter the decision.");
        TextView bridgeKick = kicker(c, "NEXT IN THIS JOURNEY");
        bridgeKick.setTextColor(TrequoTheme.TEXT_MUTED);
        root.addView(bridgeKick);
        TextView bridgeHead = heading(c, "Your coaching decision");
        ExhibitRoom.exhibitHeadline(bridgeHead, 28);
        root.addView(bridgeHead);
        if (situationCap != null && !situationCap.trim().isEmpty()) {
            TextView detail = TrequoUi.text(c, situationCap.trim(), TrequoTheme.TEXT_BODY,
                    TrequoTheme.TEXT_SECONDARY, false);
            detail.setTypeface(TrequoType.body(c));
            detail.setLineSpacing(0f, 1.15f);
            detail.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
            root.addView(detail);
        }
        TextView action = TrequoUi.secondaryButton(c, "Enter the decision \u203A", onEnter == null ? () -> { } : onEnter);
        ExhibitRoom.exhibitCta(action, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        root.addView(action, new LinearLayout.LayoutParams(-1, -2));
        root.setClickable(onEnter != null);
        TrequoA11y.buttonRole(root);
        root.setFocusable(onEnter != null);
        if (onEnter != null) root.setOnClickListener(v -> onEnter.run());
        TrequoTheme.pressFeedback(root);
        return root;
    }

    /** Identity line shared with story mode: the real track name and lesson title, never a progress claim. */
    static LinearLayout storyIdentity(Context c, String track, String title) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setTag(STORY_IDENTITY_TAG);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (track != null && !track.trim().isEmpty()) root.addView(kicker(c, track.trim().toUpperCase(Locale.ROOT)));
        if (title != null && !title.trim().isEmpty()) {
            TextView storyHead = heading(c, title.trim());
            ExhibitRoom.exhibitHeadline(storyHead, 34);
            storyHead.setMaxLines(3);
            root.addView(storyHead);
        }
        root.setContentDescription((track == null ? "" : track + ". ")
                + (title == null ? "" : title + "."));
        return root;
    }

    /** The final scene's one forward action. It records a handoff the lesson screen consumes exactly once. */
    static TextView storyHandoff(Context c, String lessonId, Runnable onAction) {
        TextView action = TrequoUi.primaryButton(c, "Continue to practice",
                onAction == null ? () -> { } : onAction);
        ExhibitRoom.exhibitCta(action, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, true);
        action.setTag(STORY_HANDOFF_TAG);
        action.setId(View.generateViewId());
        return action;
    }

    /** Scrim built from the same background token as the Reader opener; used only behind type, never decoration. */
    static View scrim(Context c) {
        View scrim = new View(c);
        // Text starts near the top on these stages, so the upper stop must carry it on light photographs too.
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                withAlpha(TrequoTheme.BG, 0.40f),
                withAlpha(TrequoTheme.BG, 0.58f),
                withAlpha(TrequoTheme.BG, 0.94f)}));
        scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return scrim;
    }

    /** Display type for a scene caption: the same face the track hero and Reader opener use. */
    static TextView caption(Context c, String text, float sp) {
        TextView t = TrequoUi.text(c, text, sp, TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.display(c));
        t.setIncludeFontPadding(false);
        t.setContentDescription(text);
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    /** "SPIELTAG · 11 December 2026" — today's issue date, never invented. */
    private static TextView fixtureLine(MainActivity a) {
        String line = a.getString(R.string.session_spieltag).toUpperCase(Locale.ROOT)
                + " · " + SessionDesignEngine.displayDate(SessionDesignEngine.today());
        TextView t = TrequoUi.text(a, line, TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        t.setLetterSpacing(0.12f);
        return t;
    }

    private static TextView kicker(Context c, String text) {
        TextView k = TrequoUi.text(c, text, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        k.setLetterSpacing(0.12f);
        k.setPadding(0, 0, 0, TrequoTheme.space(c, 1));
        k.setTag("trequo-kicker");
        return k;
    }

    private static TextView heading(Context c, String text) {
        TextView t = TrequoUi.text(c, text, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.display(c));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0f, 1.06f);
        return t;
    }

    private static int withAlpha(int color, float a) {
        return android.graphics.Color.argb(Math.round(255 * Math.max(0f, Math.min(1f, a))),
                android.graphics.Color.red(color), android.graphics.Color.green(color),
                android.graphics.Color.blue(color));
    }

    /** Flat list of a view and everything under it. */
    private static final class HubSmokeSupportLite {
        static java.util.List<View> all(View root) {
            java.util.List<View> out = new java.util.ArrayList<>();
            out.add(root);
            if (root instanceof android.view.ViewGroup) {
                android.view.ViewGroup g = (android.view.ViewGroup) root;
                for (int i = 0; i < g.getChildCount(); i++) out.addAll(all(g.getChildAt(i)));
            }
            return out;
        }
    }
}
