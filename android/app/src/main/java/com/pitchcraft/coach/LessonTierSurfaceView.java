package com.pitchcraft.coach;

import android.content.Context;
import android.widget.LinearLayout;

import java.util.Map;
import java.util.Set;

/**
 * Base for the per-tier lesson surfaces (T1 pitch/anchored figures, T2
 * freeze-frame, T3 subject, T4 compact). The host
 * ({@link LessonSurfaceView}) owns the five beats and the commit gate; a
 * tier surface only renders the scene for the current beat/fraction and
 * reports draft selections. It never receives reveal text: {@code revealed}
 * is a boolean flipped by the host after commit.
 */
abstract class LessonTierSurfaceView extends LinearLayout {

    interface SelectionListener { void onDraftSelected(String choiceId); }

    protected LessonSurfaceModel.SceneData data = LessonSurfaceModel.SceneData.empty(false);
    protected LessonVisual.Locale locale = LessonVisual.Locale.EN;
    protected LessonVisual.BeatKind beat = LessonVisual.BeatKind.SITUATION;
    protected float fraction = 0f;
    protected boolean revealed = false;
    protected String selectedChoiceId;
    protected String alternateChoiceId; // T2 post-commit alternate replay only
    protected boolean reducedMotion = false; // host-owned; stepped end states
    private SelectionListener selectionListener;

    LessonTierSurfaceView(Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    final void setSelectionListener(SelectionListener l) { selectionListener = l; }

    protected final void reportSelection(String choiceId) {
        selectedChoiceId = choiceId;
        if (selectionListener != null) selectionListener.onDraftSelected(choiceId);
        refresh();
    }

    void bind(LessonSurfaceModel.SceneData scene, LessonVisual.Locale loc) {
        data = scene == null ? LessonSurfaceModel.SceneData.empty(false) : scene;
        locale = loc;
        rebuild();
        refresh();
    }

    void setBeat(LessonVisual.BeatKind b) { beat = b; refresh(); }
    void setFraction(float f) { fraction = LessonSurfaceModel.clamp01(f); refresh(); }
    void setRevealed(boolean r) { revealed = r; refresh(); }
    void setSelectedChoiceId(String id) { selectedChoiceId = id; refresh(); }
    void setAlternateChoiceId(String id) { alternateChoiceId = id; refresh(); }
    void setReducedMotion(boolean r) { reducedMotion = r; refresh(); }

    /** Subject-edit state (checklist/timeline/tree); empty for pitch tiers. */
    void captureEdits(Set<String> checkedIds, Map<String, Float> itemValues,
                      String[] treePathOut) {}
    void restoreEdits(Set<String> checkedIds, Map<String, Float> itemValues,
                      String treePath) {}

    protected abstract void rebuild();
    protected abstract void refresh();


    /** Minimum touch target for every interactive element on the surfaces. */
    protected final int minTargetPx() { return PremiumUi.dp(getContext(), 48); }

    protected final String label(String en, String de) {
        return LessonSurfaceModel.resolvePlain(en, de, locale).text;
    }
}
