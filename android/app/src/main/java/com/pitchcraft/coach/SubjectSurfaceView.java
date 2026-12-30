package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * T3 subject surfaces, one mechanic per lesson, same five-beat host/gate:
 *  - STEP_DIAGRAM: numbered steps arrive with the playback fraction;
 *    checklist rows the learner can tick (transfer task saved by caller).
 *  - DECISION_TREE: tap a branch, the chosen path highlights; the draft
 *    selection is the deepest tapped node.
 *  - EDITABLE_TIMELINE: drag (premium scrub slider, >=48dp) load blocks; values are
 *    draft state, constraint feedback only arrives via the reveal.
 *  - COMPARISON_MASK: before/after mask slider; the "after" side is
 *    covered until commit, then the slider uncovers it.
 *  - SOURCE_MEDIA: honest placeholder; permitted source media opens through
 *    the existing reader routes (ArticleWebActivity exception), never an
 *    embedded WebView shell here.
 * All controls are >=48dp and TalkBack-labelled in the active locale.
 *
 * Video standard (LessonVisualChoreography): every row sits in a
 * MaskRevealView and arrives through the hard Awwwards occlusion edge
 * at DATA_STAGGER_MS cadence -- never an alpha fade, never a GONE pop.
 * The next step peeks as a sliver (NEIGHBOUR_PEEK_FRACTION of the row
 * width) that is disabled and absent from TalkBack until its step
 * arrives; it is situation content only, never reveal copy.
 * COMPARISON_MASK is a real feathered mask front (MASK_FEATHER_DP)
 * driven by the slider after commit; before commit the slider is
 * disabled -- a movable control that does nothing is filler -- and the
 * after side has no text, label or mask opening. Decision-tree
 * off-path nodes stay fully legible; selected state marks the path,
 * alpha dimming is gone. Animator scale 0 settles every mask
 * instantly with the same rows, order and gate (stepped equivalent).
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SubjectSurfaceView extends LessonTierSurfaceView {

    private final LessonVisual.Mechanic mechanic;
    private final Set<String> checked = new LinkedHashSet<>();
    private final Map<String, Float> values = new LinkedHashMap<>();
    private final List<String> treePath = new ArrayList<>();
    private final List<MaskRevealView> rowMasks = new ArrayList<>();
    private float comparisonMask = 0f; // 0 = before only, 1 = after fully shown
    private TextView comparisonAfter;
    private MaskRevealView comparisonAfterMask;
    private SeekBar comparisonSlider;
    // Timeline phase pitch (pitch-true progression above the blocks).
    private TacticalPitchSurfaceView phasePitch;
    private TextView phaseLabel;
    private SeekBar phaseScrub;
    private boolean syncingPhase;
    private String comparisonAfterLabel;
    private boolean settleRows; // restore: masks settle, no cadence replay
    private int cadencedShown = -1; // step rows already cadence-revealed

    SubjectSurfaceView(Context context, LessonVisual.Mechanic mechanic) {
        super(context);
        this.mechanic = mechanic;
    }

    @Override protected void rebuild() {
        removeAllViews();
        rowMasks.clear();
        comparisonAfter = null;
        comparisonAfterMask = null;
        comparisonSlider = null;
        phasePitch = null;
        phaseLabel = null;
        phaseScrub = null;
        cadencedShown = -1;
        values.clear();
        for (LessonSurfaceModel.SubjectItem item : data.items) {
            values.put(item.id, item.value);
        }
        switch (mechanic) {
            case DECISION_TREE: buildTree(); break;
            case EDITABLE_TIMELINE: buildTimeline(); break;
            case COMPARISON_MASK: buildComparison(); break;
            case SOURCE_MEDIA: buildSourceMedia(); break;
            case STEP_DIAGRAM:
            default: buildSteps(); break;
        }
        // Step rows cadence as the fraction admits them (refresh);
        // comparison rows are mask-driven. Everything else cadences in
        // on bind, image -> label -> controls order = row order.
        if (mechanic != LessonVisual.Mechanic.STEP_DIAGRAM
                && mechanic != LessonVisual.Mechanic.COMPARISON_MASK) {
            cadenceRows(0, rowMasks.size());
        }
    }

    /** Wrap one row in its hard-occlusion mask; rows are the cadence unit. */
    private MaskRevealView addRow(View row) {
        MaskRevealView mask = new MaskRevealView(getContext());
        mask.setDirection(MaskRevealView.Direction.LEFT_TO_RIGHT);
        mask.setFraction(settleRows ? 1f : 0f);
        mask.addView(row, new FrameLayout.LayoutParams(-1, -2));
        addView(mask);
        rowMasks.add(mask);
        return mask;
    }

    /** Stagger rows [from, to) in at DATA_STAGGER_MS, hard edge, anchored. */
    private void cadenceRows(int from, int to) {
        LessonVisualChoreography.Spec spec =
                LessonVisualChoreography.forMechanic(mechanic);
        int start = Math.max(0, from);
        for (int i = start; i < Math.min(to, rowMasks.size()); i++) {
            MaskRevealView mask = rowMasks.get(i);
            if (settleRows || !MotionTokens.animationsEnabled(getContext())) {
                mask.cancel();
                mask.setFraction(1f);
            } else if (mask.fraction() < 1f) {
                mask.revealDelayed(MotionTokens.TYPE_REVEAL_MS,
                        (long) spec.staggerMs * (i - start),
                        spec.typeFeatherDp, null);
            }
        }
    }

    @Override protected void refresh() {
        if (mechanic == LessonVisual.Mechanic.STEP_DIAGRAM) {
            refreshSteps();
        }
        if (comparisonAfter != null) {
            refreshComparison();
        }
        if (phasePitch != null) {
            refreshPhase();
        }
    }

    /**
     * Host transport (play/step/replay) and the phase scrub share one
     * fraction: scrubbing moves the pitch, playback moves the scrub.
     * The phase label is real text so TalkBack reads the phase without
     * depending on the canvas.
     */
    private void refreshPhase() {
        phasePitch.setFraction(fraction);
        phasePitch.setBeat(beat);
        phasePitch.setRevealed(revealed);
        int phase = phasePitch.currentPhase();
        if (phase >= 0 && phaseLabel != null) {
            String text = LessonSurfaceModel.Chrome.PHASE.text(locale)
                    + " " + (phase + 1) + "/" + data.phaseLabels.size()
                    + " · " + data.phaseLabels.get(phase);
            if (!text.equals(String.valueOf(phaseLabel.getText()))) {
                phaseLabel.setText(text);
                phaseLabel.setContentDescription(text);
            }
        }
        if (phaseScrub != null && !syncingPhase) {
            syncingPhase = true;
            phaseScrub.setProgress(Math.round(fraction * 100));
            syncingPhase = false;
        }
    }

    /**
     * Step visibility follows the fraction (stepped equivalent included):
     * shown rows cadence in, the next row peeks disabled and
     * TalkBack-absent, later rows are GONE. Reveal admits every row.
     */
    private void refreshSteps() {
        int total = rowMasks.size();
        int shown = revealed ? total
                : 1 + (int) Math.floor(fraction * Math.max(0, total - 1));
        shown = Math.min(shown, total);
        LessonVisualChoreography.Spec spec =
                LessonVisualChoreography.forMechanic(mechanic);
        for (int i = 0; i < total; i++) {
            MaskRevealView mask = rowMasks.get(i);
            View row = mask.getChildAt(0);
            if (i < shown) {
                mask.setVisibility(View.VISIBLE);
                row.setEnabled(true);
                row.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            } else if (i == shown) {
                // Peek: spatial cue that the world continues, no content
                // access -- disabled, unlabelled, out of TalkBack order.
                mask.cancel();
                mask.setVisibility(View.VISIBLE);
                mask.setFraction(spec.peekFraction);
                row.setEnabled(false);
                row.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            } else {
                mask.cancel();
                mask.setVisibility(View.GONE);
            }
        }
        if (shown != cadencedShown) {
            cadenceRows(Math.max(0, cadencedShown), shown);
            cadencedShown = shown;
        }
    }

    private void refreshComparison() {
        // The "after" side does not exist in text/labels/mask before commit.
        if (revealed) {
            comparisonAfter.setText(getContext().getString(R.string.lint_b_label_colon,
                    LessonSurfaceModel.Chrome.AFTER.text(locale), comparisonAfterLabel));
            comparisonAfter.setContentDescription(comparisonAfter.getText());
            if (comparisonSlider != null) comparisonSlider.setEnabled(true);
            if (comparisonAfterMask != null) {
                comparisonAfterMask.setFraction(comparisonMask);
            }
        } else {
            comparisonAfter.setText(getContext().getString(R.string.lint_b_label_colon_ellipsis,
                    LessonSurfaceModel.Chrome.AFTER.text(locale)));
            comparisonAfter.setContentDescription(
                    LessonSurfaceModel.Chrome.AFTER.text(locale));
            if (comparisonSlider != null) comparisonSlider.setEnabled(false);
            if (comparisonAfterMask != null) {
                comparisonAfterMask.cancel();
                comparisonAfterMask.setFraction(0f);
            }
        }
    }

    private TextView text(String s, boolean heading) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setMinHeight(minTargetPx());
        if (heading) TrequoA11y.heading(t);
        return t;
    }

    private void buildSteps() {
        addRow(text(LessonSurfaceModel.Chrome.CHECKLIST.text(locale), true));
        int step = 1;
        for (final LessonSurfaceModel.SubjectItem item : data.items) {
            // Premium tick row, not the stock CheckBox: same numbered
            // label, checked state, listener and TalkBack semantics.
            ActivityStage.TickRow box = ActivityStage.tickRow(getContext());
            box.setText(getContext().getString(R.string.lint_b_step_label, step,
                    label(item.labelEn, item.labelDe)));
            box.setMinimumHeight(minTargetPx());
            box.setChecked(checked.contains(item.id));
            box.setContentDescription(box.getText());
            box.setOnCheckedChangeListener((v, isChecked) -> {
                if (isChecked) checked.add(item.id); else checked.remove(item.id);
            });
            addRow(box);
            step++;
        }
    }

    private void buildTree() {
        for (final LessonSurfaceModel.SubjectItem item : data.items) {
            // Premium secondary plate, not the stock Material button;
            // the click listener below replaces the factory no-op.
            Button node = TrequoUi.actionButton(new Button(getContext()),
                    label(item.labelEn, item.labelDe), false,
                    TrequoTheme.TEXT, () -> { });
            // Depth indent is layout, not leading spaces in the label.
            node.setPadding(PremiumUi.dp(getContext(), 16) + depthOf(item) * PremiumUi.dp(getContext(), 24), 0, PremiumUi.dp(getContext(), 16), 0);
            node.setMinHeight(minTargetPx());
            node.setContentDescription(label(item.labelEn, item.labelDe));
            node.setOnClickListener(v -> {
                treePath.clear();
                String cursor = item.id;
                while (cursor != null) {
                    treePath.add(0, cursor);
                    cursor = parentOf(cursor);
                }
                highlightTree();
                reportSelection(item.id);
            });
            node.setTag(item.id);
            addRow(node);
        }
        highlightTree();
    }

    private void highlightTree() {
        for (MaskRevealView mask : rowMasks) {
            View node = mask.getChildAt(0);
            boolean onPath = treePath.contains(String.valueOf(node.getTag()));
            // Path is marked by selected state alone; off-path branches
            // remain fully legible and tappable (no alpha dimming).
            node.setSelected(onPath);
        }
    }

    private int depthOf(LessonSurfaceModel.SubjectItem item) {
        int depth = 0;
        String parent = item.parentId;
        while (parent != null && depth < 8) { depth++; parent = parentOf(parent); }
        return depth;
    }

    private String parentOf(String id) {
        for (LessonSurfaceModel.SubjectItem item : data.items) {
            if (item.id.equals(id)) return item.parentId;
        }
        return null;
    }

    private void buildTimeline() {
        // Pitch-true phase progression: the lesson's scenes as phase
        // keyframes on the flat pitch, scrub/step through phases, the
        // editable blocks below unchanged. Absent phase data (flagged
        // timeline) keeps the blocks-only honest surface.
        if (data.phaseLabels.size() >= 2 && !data.players.isEmpty()) {
            LinearLayout phaseBlock = new LinearLayout(getContext());
            phaseBlock.setOrientation(LinearLayout.VERTICAL);
            phasePitch = new TacticalPitchSurfaceView(getContext(), false);
            phasePitch.setPhaseMode(true);
            phasePitch.setPitchHeightDp(256);
            phasePitch.bind(data, locale);
            phaseBlock.addView(phasePitch);
            phaseLabel = text("", true);
            phaseBlock.addView(phaseLabel);
            phaseScrub = ActivityStage.scrub(getContext());
            phaseScrub.setMax(100);
            phaseScrub.setProgress(Math.round(fraction * 100));
            phaseScrub.setMinimumHeight(minTargetPx());
            phaseScrub.setContentDescription(
                    LessonSurfaceModel.Chrome.PHASE_SCRUB.text(locale));
            phaseScrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    if (!fromUser || syncingPhase) return;
                    // Scrub drives the same fraction the host transport
                    // uses; refresh() fans it back to pitch + label.
                    fraction = p / 100f;
                    refreshPhase();
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
            phaseBlock.addView(phaseScrub);
            addRow(phaseBlock);
        }
        for (final LessonSurfaceModel.SubjectItem item : data.items) {
            LinearLayout block = new LinearLayout(getContext());
            block.setOrientation(LinearLayout.VERTICAL);
            block.addView(text(label(item.labelEn, item.labelDe), false));
            // Premium scrub factory (accent track/thumb, 48dp); the
            // native SeekBar slider semantics are kept.
            SeekBar bar = ActivityStage.scrub(getContext());
            bar.setMax(100);
            bar.setProgress(Math.round(item.value * 100));
            bar.setMinimumHeight(minTargetPx());
            bar.setContentDescription(label(item.labelEn, item.labelDe));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    values.put(item.id, p / 100f);
                    if (fromUser) reportSelection(item.id);
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
            bar.setTag(item.id);
            block.addView(bar);
            addRow(block);
        }
    }

    private void buildComparison() {
        String before = data.items.size() > 0
                ? label(data.items.get(0).labelEn, data.items.get(0).labelDe) : "";
        String after = data.items.size() > 1
                ? label(data.items.get(1).labelEn, data.items.get(1).labelDe) : "";
        addRow(text(LessonSurfaceModel.Chrome.BEFORE.text(locale) + ": " + before, false));
        comparisonAfterLabel = after;
        comparisonAfter = text(LessonSurfaceModel.Chrome.AFTER.text(locale) + ": …", false);
        comparisonAfterMask = addRow(comparisonAfter);
        // Soft Qatar feather: this mask is the mechanic, not decoration.
        comparisonAfterMask.setFraction(0f);
        SeekBar mask = ActivityStage.scrub(getContext());
        mask.setMax(100);
        mask.setMinimumHeight(minTargetPx());
        mask.setContentDescription(
                LessonSurfaceModel.Chrome.BEFORE.text(locale) + " / "
                        + LessonSurfaceModel.Chrome.AFTER.text(locale));
        mask.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                comparisonMask = p / 100f;
                refresh();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        comparisonSlider = mask;
        addRow(mask);
        // Before side + slider chrome cadence in; the after mask stays
        // shut until commit, then the slider drives its feathered front.
        cadenceRows(0, 1);
        if (rowMasks.size() > 2) cadenceRows(2, 3);
    }

    private void buildSourceMedia() {
        // No WebView shell: the reader route owns permitted source media.
        addRow(text(LessonSurfaceModel.Chrome.SOURCE_MEDIA.text(locale), false));
        buildStepsIntoChecklist();
    }

    private void buildStepsIntoChecklist() {
        for (final LessonSurfaceModel.SubjectItem item : data.items) {
            ActivityStage.TickRow box = ActivityStage.tickRow(getContext());
            box.setText(label(item.labelEn, item.labelDe));
            box.setMinimumHeight(minTargetPx());
            box.setChecked(checked.contains(item.id));
            box.setOnCheckedChangeListener((v, isChecked) -> {
                if (isChecked) checked.add(item.id); else checked.remove(item.id);
            });
            addRow(box);
        }
    }

    @Override void captureEdits(Set<String> checkedIds, Map<String, Float> itemValues,
                                String[] treePathOut) {
        checkedIds.addAll(checked);
        itemValues.putAll(values);
        if (treePathOut != null && treePathOut.length > 0) {
            StringBuilder sb = new StringBuilder();
            for (String id : treePath) {
                if (sb.length() > 0) sb.append(',');
                sb.append(id);
            }
            treePathOut[0] = sb.length() == 0 ? null : sb.toString();
        }
    }

    @Override void restoreEdits(Set<String> checkedIds, Map<String, Float> itemValues,
                                String restoredTreePath) {
        checked.clear();
        if (checkedIds != null) checked.addAll(checkedIds);
        if (itemValues != null) values.putAll(itemValues);
        treePath.clear();
        if (restoredTreePath != null && !restoredTreePath.isEmpty()) {
            for (String id : restoredTreePath.split(",")) treePath.add(id);
        }
        settleRows = true;
        rebuild();
        settleRows = false;
        // Re-apply restored values onto the rebuilt controls (rows are
        // mask-wrapped: timeline SeekBars live inside their block row).
        for (MaskRevealView mask : rowMasks) {
            applyRestoredValue(mask.getChildAt(0));
        }
        highlightTree();
        refresh();
    }

    private void applyRestoredValue(View view) {
        Object tag = view.getTag();
        if (view instanceof SeekBar && tag != null && values.containsKey(tag)) {
            ((SeekBar) view).setProgress(Math.round(values.get(tag) * 100));
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyRestoredValue(group.getChildAt(i));
            }
        }
    }
}
