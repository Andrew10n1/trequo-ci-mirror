package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

/**
 * T4 short/gated compact: the same five beats compressed into one scene
 * card (mini pitch when players exist, subject rows otherwise), one commit,
 * one reveal, one transfer card (host-owned). Gated content is an honest
 * unavailable state with progress preserved -- never a thumbnail-only or
 * empty shell, and locked scenes expose no beat/option text at all.
 *
 * Video standard: same grammar compressed -- mini-pitch layers
 * parallax, subject rows cadence through the hard mask, host peek rail
 * shows the next beat, playback runs at cover-expand timing
 * (LessonVisualChoreography). Locked state cadences its honest label
 * only; no scene content is masked-in behind the gate.
 */
final class CompactLessonSurfaceView extends LessonTierSurfaceView {

    private final TextView lockedLabel;
    private final TacticalPitchSurfaceView miniPitch;
    private final SubjectSurfaceView miniSubject;

    CompactLessonSurfaceView(Context context) {
        super(context);
        lockedLabel = new TextView(context);
        exhibitPlaque(lockedLabel, true, "lesson-compact-locked");
        addView(lockedLabel);
        miniPitch = new TacticalPitchSurfaceView(context, false);
        miniPitch.setVideoParallax(true);
        addView(miniPitch);
        miniSubject = new SubjectSurfaceView(context, LessonVisual.Mechanic.STEP_DIAGRAM);
        addView(miniSubject);
    }

    @Override protected void rebuild() {
        boolean locked = data.locked;
        lockedLabel.setVisibility(locked ? View.VISIBLE : View.GONE);
        lockedLabel.setText(LessonSurfaceModel.Chrome.LOCKED.text(locale));
        lockedLabel.setContentDescription(lockedLabel.getText());
        if (locked) {
            exhibitEntrance(lockedLabel, 0);
            TypeCadence.reveal(java.util.Collections.singletonList(lockedLabel));
        }
        boolean pitch = !locked && !data.players.isEmpty();
        miniPitch.setVisibility(pitch ? View.VISIBLE : View.GONE);
        miniSubject.setVisibility(!locked && !pitch ? View.VISIBLE : View.GONE);
        if (pitch) miniPitch.bind(data, locale);
        else if (!locked) miniSubject.bind(data, locale);
        miniPitch.setSelectionListener(this::reportSelection);
        miniSubject.setSelectionListener(this::reportSelection);
    }

    @Override protected void refresh() {
        miniPitch.setBeat(beat);
        miniPitch.setFraction(fraction);
        miniPitch.setRevealed(revealed);
        miniPitch.setSelectedChoiceId(selectedChoiceId);
        miniSubject.setBeat(beat);
        miniSubject.setFraction(fraction);
        miniSubject.setRevealed(revealed);
        miniSubject.setSelectedChoiceId(selectedChoiceId);
    }
}
