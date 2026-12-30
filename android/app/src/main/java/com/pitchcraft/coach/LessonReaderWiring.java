package com.pitchcraft.coach;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import java.util.Locale;
import java.util.function.ToIntFunction;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Reader wiring for the T1-T4 lesson surfaces (enabled by owner,
 * 2026-12-21).
 *
 * Placement: reader step 0 (scenes), directly under the scene player and
 * before the analyst read. Nothing existing is removed or reordered: the
 * five-beat surface is additive, reader steps 0-4 keep their numbers,
 * free-text decision (step 1), coach view (step 2), quiz (step 3) and
 * result (step 4) are untouched, and the surface writes NO progress,
 * mastery or quiz store keys -- committing on the surface is a prediction,
 * not assessment evidence.
 *
 * Owner decision (2026-12-21): enable the reader visuals, and no
 * separate reduced-motion mode is needed -- it is not a blocker and no
 * in-app toggle is added. Placement chosen with that decision: this
 * five-beat surface is the primary teaching visual directly under the
 * scene player; the Planets dome board is only a fallback for a T1
 * lesson whose surface cannot bind, so the reader never stacks two
 * boards. The commit policy stays NEUTRAL (no quiz-Q1 duplication,
 * reveal never reads quiz[0].why), the exporter fail-closes on 570
 * lessons / 12 tracks so no lesson body is unshipped, and
 * LessonVisualCatalog is the single data-home seam. QUIZ_FIRST and
 * moving the catalog data home off the Java batches remain explicit
 * future opt-ins, not enablement blockers.
 *
 * State: the encoded surface state (beat/gate/draft/frame/edits, never
 * reveal text or the answer) is cached per lesson across reader re-renders
 * (scene stepping re-renders step 0) and round-trips through one additive
 * Bundle key for rotation/process death. System Back steps beats back
 * before it leaves the lesson; cover-origin reverse still wins while an
 * expand/reverse animation is in flight (MainActivity ordering).
 */
final class LessonReaderWiring {

    private LessonReaderWiring() {}

    /** Activation gate: enabled by owner decision, 2026-12-21. */
    static final boolean ENABLED = true;

    static final String STATE_KEY = "trequo.lessonSurface";

    /**
     * Commit options source; see LessonSceneAdapter.CommitPolicy. NEUTRAL
     * is the safe default: the surface commit is a prediction on the
     * situation, quiz Q1 is neither shown nor answered before the step-3
     * assessment, and the reveal reads the situation analyst read, never
     * quiz[0].why. QUIZ_FIRST remains available as an explicit owner
     * opt-in (it reintroduces the Q1 duplication and score inflation).
     */
    static final LessonSceneAdapter.CommitPolicy COMMIT_POLICY =
            LessonSceneAdapter.CommitPolicy.NEUTRAL;

    /**
     * Per-reader host: owns the live surface view and its cached state.
     * LearnHub holds one instance; MainActivity forwards save/restore/Back.
     */
    static final class Host {
        private LessonSurfaceView view;
        private String lessonId;
        private String cachedState;   // encoded, survives re-render
        private String pendingState;  // from Bundle, applied on next attach

        /**
         * Attach the surface for {@code lessonId} to {@code parent} when
         * enabled and bindable. Returns the view, or null when disabled,
         * unknown lesson, or the lesson body is missing. The exporter
         * fail-closes on 570 lessons / 12 tracks, so a missing body is an
         * asset/track mismatch, not an unshipped lesson; no surface is
         * faked for it and the existing reader behaviour stands.
         */
        View attach(MainActivity activity, LinearLayout parent, String lessonId,
                    JSONObject lesson, JSONObject translationEntry, String primary,
                    boolean locked) {
            detachCachingState();
            if (!ENABLED || activity == null || parent == null || lesson == null) {
                return null;
            }
            LessonVisual visual = LessonVisualCatalog.byId(lessonId);
            if (visual == null) return null;
            LessonSceneAdapter.Bound bound = LessonSceneAdapter.bind(
                    visual, lesson, translationEntry, primary, locked, COMMIT_POLICY);
            if (bound == null) return null;
            LessonSurfaceView surface = new LessonSurfaceView(activity, bound.visual,
                    bound.scene, bound.revealProvider,
                    requestedLocale(activity), reducedMotion(activity));
            surface.setTag("lesson.surface");
            // Restore: Bundle state wins over the re-render cache; both are
            // gate-clamped inside LessonSurfaceView/Session.restore, and a
            // wrong-lesson state is ignored there.
            String restore = pendingState != null ? pendingState : cachedState;
            pendingState = null;
            if (restore != null) {
                surface.restoreState(LessonSurfaceModel.State.decode(restore));
            }
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = PremiumUi.dp(activity, 12);
            parent.addView(surface, params);
            view = surface;
            this.lessonId = lessonId;
            return surface;
        }

        /** Cache the live state before the reader re-renders or leaves. */
        void detachCachingState() {
            if (view != null) {
                cachedState = view.saveState().encode();
                view = null;
            }
        }

        /** A different lesson opens: cached beat state must not carry over. */
        void onLessonOpened(String newLessonId) {
            detachCachingState();
            if (newLessonId == null || !newLessonId.equals(lessonId)) {
                cachedState = null;
                pendingState = null;
                lessonId = newLessonId;
            }
        }

        /**
         * System Back inside the surface: step one beat back (reveal ->
         * commit re-closes the gate and clears reveal text). False at the
         * situation beat / no surface, so Back leaves the lesson as before.
         */
        boolean onBack() {
            return ENABLED && view != null
                    && view.beat() != LessonVisual.BeatKind.SITUATION
                    && view.goBack();
        }

        void saveTo(Bundle out) {
            detachCachingState();
            if (out != null && cachedState != null) {
                out.putString(STATE_KEY, cachedState);
            }
        }

        void restoreFrom(Bundle state) {
            if (state != null) pendingState = state.getString(STATE_KEY);
        }

        // Test/inspect.
        LessonSurfaceView view() { return view; }
        String cachedState() { return cachedState; }
    }

    /**
     * Requested surface locale follows the device (chrome language), while
     * lesson body text stays primary-language with the honest fallback chip
     * when the device language has no verified translation (ENDE hybrid).
     */
    static LessonVisual.Locale requestedLocale(Context context) {
        String language = context == null ? ""
                : context.getResources().getConfiguration().getLocales()
                        .get(0).getLanguage();
        if (language == null || language.isEmpty()) {
            language = Locale.getDefault().getLanguage();
        }
        return "de".equalsIgnoreCase(language)
                ? LessonVisual.Locale.DE : LessonVisual.Locale.EN;
    }

    /**
     * No separate reduced-motion mode is needed (owner, 2026-12-21):
     * that requirement is removed as a blocker and no toggle is added.
     * The already-built stepped equivalent still applies when Android's
     * own animator scale is 0 (MotionTokens) or TrequoTheme.reduceMotion
     * says motion off, per AGENTS.md / docs/ui-rules.md section 1 --
     * honouring the system zero-animation setting, nothing more.
     */
    static boolean reducedMotion(Context context) {
        return context != null
                && reducedMotion(MotionTokens.animationsEnabled(context),
                        TrequoTheme.reduceMotion(context));
    }

    /** Pure union rule, pinned by LessonReaderWiringTest. */
    static boolean reducedMotion(boolean animationsEnabled,
                                 boolean themeReduceMotion) {
        return !animationsEnabled || themeReduceMotion;
    }

    /**
     * Locked = the existing LessonGate rule for this lesson's track entry.
     * A lesson not listed in its track (asset/track mismatch) is not locked
     * here: the reader already shows it, and wiring must not invent a gate.
     */
    static boolean isLocked(JSONObject track, String lessonId,
                            ToIntFunction<String> mastery) {
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        JSONObject prev = null;
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && lessonId != null
                    && lessonId.equals(item.optString("id"))) {
                return LessonGate.blocker(item, prev, mastery) != null;
            }
            if (item != null) prev = item;
        }
        return false;
    }
}
