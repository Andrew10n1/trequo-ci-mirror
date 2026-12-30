package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * Five-beat visual teaching container for every lesson tier (T1 tactical,
 * T2 decision, T3 safety/laws/planning, T4 compact): (1) show the situation,
 * (2) guide attention / cause-effect, (3) learner commits before any answer
 * is visible, (4) reveal + replay + why, (5) transfer. The reveal surface is
 * GONE (not merely transparent) until commit, so no answer leaks through the
 * view hierarchy, TalkBack order or labels. Pause/replay/step controls are
 * supplied by the reader; this host owns only the commit gate and beat order.
 */
final class LessonVisualHost extends LinearLayout {
    enum Beat { SITUATION, ATTENTION, COMMIT, REVEAL, TRANSFER }

    private final FrameLayout situationSlot;
    private final FrameLayout commitSlot;
    private final FrameLayout revealSlot;
    private final FrameLayout transferSlot;
    private Beat beat = Beat.SITUATION;
    private boolean committed = false;
    private String lessonId;
    private String tier;

    LessonVisualHost(Context context) {
        super(context);
        setOrientation(VERTICAL);
        situationSlot = slot(context, "Situation");
        commitSlot = slot(context, "Your decision");
        revealSlot = slot(context, "What happened");
        transferSlot = slot(context, "Transfer");
        addView(situationSlot);
        addView(commitSlot);
        addView(revealSlot);
        addView(transferSlot);
        applyBeat();
    }

    private FrameLayout slot(Context context, String label) {
        FrameLayout f = new FrameLayout(context);
        f.setContentDescription(label);
        return f;
    }

    void bind(String lessonId, String tier, View situation, View commit, View reveal, View transfer) {
        this.lessonId = lessonId;
        this.tier = tier;
        replace(situationSlot, situation);
        replace(commitSlot, commit);
        replace(revealSlot, reveal);
        replace(transferSlot, transfer);
        beat = Beat.SITUATION;
        committed = false;
        applyBeat();
    }

    private void replace(FrameLayout slot, View child) {
        slot.removeAllViews();
        if (child != null) slot.addView(child);
    }

    String lessonId() { return lessonId; }
    String tier() { return tier; }
    Beat beat() { return beat; }
    boolean committed() { return committed; }
    boolean revealVisible() { return revealSlot.getVisibility() == View.VISIBLE; }

    void showAttention() {
        if (beat == Beat.SITUATION) { beat = Beat.ATTENTION; applyBeat(); }
    }

    void showCommit() {
        if (beat == Beat.SITUATION || beat == Beat.ATTENTION) { beat = Beat.COMMIT; applyBeat(); }
    }

    /** Learner commits; only now may the reveal exist in the hierarchy. */
    boolean commit() {
        if (beat != Beat.COMMIT && beat != Beat.ATTENTION && beat != Beat.SITUATION) return false;
        committed = true;
        beat = Beat.REVEAL;
        applyBeat();
        return true;
    }

    boolean showTransfer() {
        if (!committed) return false;
        beat = Beat.TRANSFER;
        applyBeat();
        return true;
    }

    /** Back within the lesson: reveal -> commit, choice stays locked, never leaks forward. */
    boolean backBeat() {
        switch (beat) {
            case TRANSFER: beat = Beat.REVEAL; break;
            case REVEAL: beat = Beat.COMMIT; break; // committed stays locked
            case COMMIT: beat = Beat.ATTENTION; break;
            case ATTENTION: beat = Beat.SITUATION; break;
            default: return false;
        }
        applyBeat();
        return true;
    }

    private void applyBeat() {
        situationSlot.setVisibility(View.VISIBLE);
        commitSlot.setVisibility(beat.ordinal() >= Beat.COMMIT.ordinal() ? View.VISIBLE : View.GONE);
        // Hard gate: reveal/transfer are GONE before commit.
        revealSlot.setVisibility(committed && beat.ordinal() >= Beat.REVEAL.ordinal()
                ? View.VISIBLE : View.GONE);
        transferSlot.setVisibility(committed && beat == Beat.TRANSFER ? View.VISIBLE : View.GONE);
    }
}
