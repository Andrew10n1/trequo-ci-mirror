package com.pitchcraft.coach;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared Coach K / Profile surface for P5+P6 (staging prep;
 * ROUTE-P4-P7-SPEC.md sections 3-4). Programmatic Views only,
 * existing primitives only: anchored context chip + composer pill
 * slot (Qatar chrome, never moves during stagger/keyboard -- the
 * screen docks this host above the keyboard, the host never
 * repositions the pill), Awwwards answer blocks via TypeCadence
 * clip-edge uncover (readable the instant they exist, no
 * typewriter, tap/scroll settles via {@link #settle()}), Reel
 * micro-reveal section slot via MaskRevealView (clip MISSING:
 * REVEAL 900 hard edge, never claimed Reel-identical), MotionTokens
 * durations, TrequoA11y semantics. No photos loaded here (existing
 * assets via AssetPhoto stay with the screens). Unwired -- no
 * MainActivity/screen call site.
 *
 * <p>Honesty structural: starter prompts and answer/evidence text
 * are supplied by the screen from real stores -- this host invents
 * no prompt, answer, citation, count or timestamp, and has no
 * token field and never asks for one. Empty = first-ask/first-entry
 * start with the one real next action; offline/error = plain
 * unavailable + question/draft kept + retry (CoachKTurnModel /
 * ProfileUtilityModel wording). Announcements only for
 * learner-caused outcomes -- answer arrived, saved, undone,
 * synced/failed -- never navigation. Every control &gt;=48dp,
 * selected state exposed not colour-only, sp text so 200% reflows.
 *
 * <p>Reduced motion honours the stricter reading: animator scale 0
 * OR TrequoTheme.reduceMotion renders stepped/settled, identical
 * content and order. EN strings are placeholders for the existing
 * language mechanism at landing (DE compounds on headings/CTAs).
 *
 * <p>Landing call sites (not wired here): CoachKScreen chip/pill/
 * answer host, CoachKVivaScreen freeze/commit/reveal (feedback
 * view added only after VivaGate commit), ProfileHub sections,
 * SettingsScreen rows, notebook/players detail, sync status.
 */
final class CoachProfileHost extends LinearLayout {

    interface Listener {
        void onContextChipTapped();
        void onStarterPrompt(String prompt);
        void onRetry();
    }

    private final TextView chip;
    private final TextView status;
    private final LinearLayout blocks;
    private final MaskRevealView sectionMask;
    private final LinearLayout pillSlot;
    private final List<View> blockViews = new ArrayList<>();
    private Listener listener;
    private String routeKey = "";

    CoachProfileHost(Context context) {
        super(context);
        setOrientation(VERTICAL);
        chip = row(context, "");
        chip.setVisibility(GONE); // no context, no chip -- never a fake one
        TrequoA11y.buttonRole(chip);
        chip.setOnClickListener(v -> {
            if (listener != null) listener.onContextChipTapped();
        });
        addView(chip, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        status = row(context, "");
        TrequoA11y.heading(status);
        addView(status, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        blocks = new LinearLayout(context);
        blocks.setOrientation(VERTICAL);
        addView(blocks, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        sectionMask = new MaskRevealView(context);
        sectionMask.setDirection(MaskRevealView.Direction.LEFT_TO_RIGHT);
        sectionMask.setFraction(1f); // settled until a section legitimately expands
        addView(sectionMask, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Composer pill slot last = anchored above dock/keyboard by the
        // screen; content above it may stagger, the pill never moves.
        pillSlot = new LinearLayout(context);
        pillSlot.setOrientation(VERTICAL);
        pillSlot.setMinimumHeight(PremiumUi.dp(context, 48));
        addView(pillSlot, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private TextView row(Context context, String text) {
        TextView t = new TextView(context);
        t.setText(text);
        t.setTextSize(PremiumUi.BODY_SP); // sp: 200% font scale reflows, CTA never clipped
        t.setMinHeight(PremiumUi.dp(context, 48));
        int pad = PremiumUi.dp(context, 8);
        t.setPadding(pad, pad, pad, pad);
        return t;
    }

    void setListener(Listener l) { listener = l; }
    void setRouteKey(String key) { routeKey = key == null ? "" : key; }
    float sectionMaskFraction() { return sectionMask.fraction(); }
    boolean chipVisible() { return chip.getVisibility() == VISIBLE; }

    boolean motionEnabled() {
        return MotionTokens.animationsEnabled(getContext())
                && !TrequoTheme.reduceMotion(getContext());
    }

    /**
     * Anchored context chip (surface the question came from). Tapping
     * returns to that exact surface/state -- the screen owns the
     * return; empty title hides the chip rather than faking context.
     */
    void showContextChip(String kindLabel, String title) {
        if (title == null || title.trim().isEmpty()) {
            chip.setVisibility(GONE);
            chip.setText("");
            return;
        }
        String label = (kindLabel == null || kindLabel.trim().isEmpty()
                ? "" : kindLabel.trim() + " - ") + title.trim();
        chip.setText(label);
        chip.setContentDescription(label + ". Return to this context");
        chip.setVisibility(VISIBLE);
    }

    /** Composer view (screen-owned EditText/buttons) into the anchored pill. */
    void setComposer(View composer) {
        pillSlot.removeAllViews();
        if (composer != null) {
            pillSlot.addView(composer, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
    }

    /** Honest status line (empty/pending/offline/error/synced); no announcement. */
    void showStatus(String line) {
        status.setText(line == null ? "" : line);
    }

    /**
     * Empty state: honest start + real starter prompts supplied by
     * the screen (context-aware, tappable, &gt;=48dp). No fake prior
     * conversation is ever rendered.
     */
    void showEmpty(String line, List<String> starterPrompts) {
        showStatus(line);
        blocks.removeAllViews();
        blockViews.clear();
        if (starterPrompts == null) return;
        for (String prompt : starterPrompts) {
            if (prompt == null || prompt.trim().isEmpty()) continue;
            final String p = prompt.trim();
            TextView row = row(getContext(), p);
            row.setContentDescription(p);
            TrequoA11y.buttonRole(row);
            row.setOnClickListener(v -> {
                if (listener != null) listener.onStarterPrompt(p);
            });
            blocks.addView(row, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            blockViews.add(row);
        }
    }

    /**
     * Answer/evidence blocks in reading order, evidence tag kept in
     * the text and grouped for TalkBack. Stagger is arrival-only
     * and skippable; arrival announced once. Text readable at once.
     */
    void showAnswerBlocks(List<String> answerBlocks) {
        blocks.removeAllViews();
        blockViews.clear();
        if (answerBlocks == null) return;
        for (String block : answerBlocks) {
            if (block == null || block.trim().isEmpty()) continue;
            TextView row = row(getContext(), block.trim());
            TrequoA11y.group(row, block.trim());
            blocks.addView(row, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            blockViews.add(row);
        }
        if (motionEnabled() && !blockViews.isEmpty()) {
            TypeCadence.reveal(blockViews);
        } else {
            TypeCadence.settle(blockViews);
        }
        if (!blockViews.isEmpty()) {
            TrequoA11y.announce(this, "Coach K answered");
        }
    }

    /**
     * Profile section micro-reveal on expand only (Reel grammar,
     * clip missing). Utility rows inside get prompt feedback from
     * the screen; no stagger beyond this one level.
     */
    void showSection(View content, boolean animateReveal) {
        sectionMask.removeAllViews();
        if (content != null) {
            sectionMask.addView(content, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        if (animateReveal && motionEnabled() && content != null) {
            sectionMask.setFraction(0f);
            sectionMask.reveal(MotionTokens.REVEAL_MS, null);
        } else {
            sectionMask.cancel();
            sectionMask.setFraction(1f);
        }
    }

    /** Retry affordance for offline/error; question/draft stays in composer. */
    void showRetry(String line) {
        showStatus(line);
        TextView retry = row(getContext(), "Retry");
        retry.setContentDescription(retry.getContext().getString(R.string.shell_retry));
        TrequoA11y.buttonRole(retry);
        retry.setOnClickListener(v -> {
            if (listener != null) listener.onRetry();
        });
        blocks.removeAllViews();
        blockViews.clear();
        blocks.addView(retry, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        blockViews.add(retry);
    }

    /** Learner-caused outcome announcement (saved/undone/synced/failed). */
    void announceOutcome(String line) {
        if (line != null && !line.trim().isEmpty()) {
            TrequoA11y.announce(this, line.trim());
        }
    }

    /** Tap/scroll skip, cancel, rotation, background: settled, no replay. */
    void settle() {
        TypeCadence.settle(blockViews);
        sectionMask.cancel();
        sectionMask.setFraction(1f);
    }

    RouteP5P7State snapshot(int scrollY, String draftText, int cursor,
                            String contextKind, String contextTitle,
                            String contextMode, String pendingQuestionId,
                            String expandedSection, String searchQuery,
                            String selectedId) {
        return new RouteP5P7State(routeKey, scrollY, draftText, cursor,
                contextKind, contextTitle, contextMode, pendingQuestionId,
                expandedSection, searchQuery, selectedId, -1, 1f, false, 0);
    }

    void saveTo(Bundle out, RouteP5P7State state) {
        if (out != null && state != null) state.writeTo(out);
    }

    /**
     * Restore after render: chip/status settled, no entrance replay.
     * Returns the snapshot for the screen to apply scroll/draft/
     * cursor, or null absent/corrupt -- fail closed.
     */
    RouteP5P7State restoreFrom(Bundle in) {
        RouteP5P7State state = RouteP5P7State.readFrom(in);
        if (state == null) return null;
        routeKey = state.routeKey;
        showContextChip(state.contextKind, state.contextTitle);
        settle();
        return state;
    }

    @Override protected void onDetachedFromWindow() {
        settle();
        super.onDetachedFromWindow();
    }
}
