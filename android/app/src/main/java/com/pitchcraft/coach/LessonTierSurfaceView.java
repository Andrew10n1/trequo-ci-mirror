package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Map;
import java.util.Set;

/**
 * Lesson22 whole-family Exhibit redesign (tier surfaces T1-T4):
 * every tier stands on the deep-violet room ground, every
 * interactive target at the 64dp exhibit floor (was 48dp, so
 * Subject rows/boxes/nodes/scrubs, the Tactical hit radius, the
 * Compact locked plaque and the Freeze badge all rise together),
 * and the two formerly unstyled default-Android labels (locked,
 * freeze) are square hairline exhibit plaques in cream/muted,
 * gold 0 here (gold once stays on the reader way-on), DE whole
 * words only, entrance rise+settle to the exact rest pose.
 * Gate, beats, selection and destinations are unchanged.
 *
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

    /** Exhibit touch floor for every tier surface. Pure, pinned. */
    static final int MIN_TARGET_DP = 64;
    /** Visible words on the freeze plaque, EN and DE. Pure, pinned. */
    static final int FREEZE_VISIBLE_WORDS = 1;

    LessonTierSurfaceView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setBackgroundColor(ExhibitRoom.GROUND);
        setTag("lesson-tier-surface");
    }

    /** Square hairline exhibit plaque, never a rounded raised
        card or default-Android label: cream when primary, muted
        otherwise, gold 0, whole DE words, 64dp floor. */
    protected final void exhibitPlaque(TextView view, boolean primary,
                                       String tag) {
        view.setTag(tag);
        view.setTextSize(16f);
        view.setTypeface(TrequoType.sans(getContext()));
        view.setTextColor(primary ? PremiumUi.CREAM
                : TrequoTheme.TEXT_MUTED);
        view.setMinHeight(minTargetPx());
        view.setMinimumHeight(minTargetPx());
        int pad = PremiumUi.dp(getContext(), 16);
        view.setPadding(pad, pad, pad, pad);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ExhibitRoom.GROUND);
        g.setStroke(Math.max(1, PremiumUi.dp(getContext(), 1)),
                primary ? PremiumUi.CREAM : PremiumUi.HAIRLINE);
        view.setBackground(g);
        SceneTimelineControls.wholeWords(view);
    }

    /** Entrance pose moves and rests exact; reduced motion
        unchanged (shared transport grammar). */
    protected final void exhibitEntrance(android.view.View view,
                                         long delayMs) {
        if (!reducedMotion) {
            SceneTimelineControls.entrance(view, delayMs);
        }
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
    protected final int minTargetPx() {
        return PremiumUi.dp(getContext(), MIN_TARGET_DP);
    }

    protected final String label(String en, String de) {
        return LessonSurfaceModel.resolvePlain(en, de, locale).text;
    }
}
