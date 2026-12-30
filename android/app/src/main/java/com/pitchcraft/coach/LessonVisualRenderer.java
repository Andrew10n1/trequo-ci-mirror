package com.pitchcraft.coach;

import java.util.EnumMap;
import java.util.Map;

/**
 * Renderer mapping: ledger tier + mechanic -> code structure.
 *
 *   T1 TACTICAL_PITCH        -> ScenePitchView (tracked numbered players,
 *                               scrub/play/pause/step, lane/zone masks,
 *                               camera-to-board) inside LessonVisualHost
 *   T1 ANCHORED_FIGURES_DATA -> anchored-figures/data-layer surface inside
 *                               LessonVisualHost (Batch 1 a-01..a-12 subtype;
 *                               figures from the lesson's own verified
 *                               material or labelled recreation, never invented)
 *   T2 DECISION_FREEZE_FRAME -> freeze-frame + spatial options, commit locks,
 *                               consequence replay + alternate (BoardState)
 *   T3 STEP_DIAGRAM / DECISION_TREE / EDITABLE_TIMELINE / COMPARISON_MASK /
 *      SOURCE_MEDIA          -> subject surface per mechanic, same host/gate
 *   T4 COMPACT_SCENE         -> one scene, one commit, one reveal, one
 *                               transfer card; gated = honest unavailable
 *
 * Every tier renders through the same five-beat host and commit gate
 * (LessonVisualHost in pilot-wiring). This class is the pure-Java dispatch +
 * gate state machine; the Android Surface implementation binds beats to
 * LessonVisualHost slots and must keep reveal/transfer GONE (absent from
 * hierarchy and TalkBack order) until commit() succeeds.
 */
final class LessonVisualRenderer {

    /** Android side binds these to LessonVisualHost slots / tier surfaces. */
    interface Surface {
        void showBeat(LessonVisual.BeatKind beat, LessonVisual lesson);
        void setRevealPresent(boolean present);   // GONE vs VISIBLE, never alpha
        void setTransferPresent(boolean present);
        void announceStep(LessonVisual.BeatKind beat, LessonVisual.Locale locale);
    }

    enum SurfaceKind {
        SCENE_PITCH, ANCHORED_FIGURES, DECISION_FREEZE_FRAME,
        STEP_DIAGRAM, DECISION_TREE, EDITABLE_TIMELINE, COMPARISON_MASK,
        SOURCE_MEDIA, COMPACT_SCENE
    }

    private static final Map<LessonVisual.Mechanic, SurfaceKind> BY_MECHANIC =
            new EnumMap<>(LessonVisual.Mechanic.class);
    static {
        BY_MECHANIC.put(LessonVisual.Mechanic.TACTICAL_PITCH, SurfaceKind.SCENE_PITCH);
        BY_MECHANIC.put(LessonVisual.Mechanic.ANCHORED_FIGURES_DATA, SurfaceKind.ANCHORED_FIGURES);
        BY_MECHANIC.put(LessonVisual.Mechanic.DECISION_FREEZE_FRAME, SurfaceKind.DECISION_FREEZE_FRAME);
        BY_MECHANIC.put(LessonVisual.Mechanic.STEP_DIAGRAM, SurfaceKind.STEP_DIAGRAM);
        BY_MECHANIC.put(LessonVisual.Mechanic.DECISION_TREE, SurfaceKind.DECISION_TREE);
        BY_MECHANIC.put(LessonVisual.Mechanic.EDITABLE_TIMELINE, SurfaceKind.EDITABLE_TIMELINE);
        BY_MECHANIC.put(LessonVisual.Mechanic.COMPARISON_MASK, SurfaceKind.COMPARISON_MASK);
        BY_MECHANIC.put(LessonVisual.Mechanic.SOURCE_MEDIA, SurfaceKind.SOURCE_MEDIA);
        BY_MECHANIC.put(LessonVisual.Mechanic.COMPACT_SCENE, SurfaceKind.COMPACT_SCENE);
    }

    /** Tier/mechanic consistency: a mechanic may only render in its tier. */
    static SurfaceKind surfaceFor(LessonVisual lesson) {
        boolean ok;
        switch (lesson.tier) {
            case T1:
                ok = lesson.mechanic == LessonVisual.Mechanic.TACTICAL_PITCH
                        || lesson.mechanic == LessonVisual.Mechanic.ANCHORED_FIGURES_DATA;
                break;
            case T2:
                ok = lesson.mechanic == LessonVisual.Mechanic.DECISION_FREEZE_FRAME;
                break;
            case T3:
                ok = lesson.mechanic == LessonVisual.Mechanic.STEP_DIAGRAM
                        || lesson.mechanic == LessonVisual.Mechanic.DECISION_TREE
                        || lesson.mechanic == LessonVisual.Mechanic.EDITABLE_TIMELINE
                        || lesson.mechanic == LessonVisual.Mechanic.COMPARISON_MASK
                        || lesson.mechanic == LessonVisual.Mechanic.SOURCE_MEDIA;
                break;
            case T4:
            default:
                ok = lesson.mechanic == LessonVisual.Mechanic.COMPACT_SCENE;
                break;
        }
        if (!ok) {
            throw new IllegalArgumentException(lesson.lessonId + ": mechanic "
                    + lesson.mechanic + " does not belong to tier " + lesson.tier);
        }
        return BY_MECHANIC.get(lesson.mechanic);
    }

    /**
     * Five-beat gate state machine (mirrors LessonVisualHost beat logic).
     * Reveal/transfer are unreachable before commit in every tier, in
     * TalkBack stepped mode and in reduced-motion stepped mode alike --
     * stepping changes presentation, never the gate.
     */
    static final class Session {
        private final LessonVisual lesson;
        private final Surface surface;
        private LessonVisual.BeatKind beat = LessonVisual.BeatKind.SITUATION;
        private boolean committed = false;
        private String committedChoiceId; // assessment key itself stays in lesson data

        Session(LessonVisual lesson, Surface surface) {
            this.lesson = lesson; this.surface = surface;
            surfaceFor(lesson); // fail fast on tier/mechanic mismatch
            apply();
        }

        LessonVisual.BeatKind beat() { return beat; }
        boolean committed() { return committed; }
        String committedChoiceId() { return committedChoiceId; }

        /**
         * Restore a persisted session (rotation/process death). The gate
         * invariant is re-validated here, not trusted from storage: an
         * uncommitted restore can never land on reveal/transfer, and a
         * committed restore must carry its locked choice.
         */
        void restore(LessonVisual.BeatKind restoredBeat, boolean restoredCommitted,
                     String restoredChoiceId) {
            if (restoredCommitted && restoredChoiceId != null && !restoredChoiceId.isEmpty()) {
                committed = true;
                committedChoiceId = restoredChoiceId;
                beat = restoredBeat.ordinal() >= LessonVisual.BeatKind.REVEAL.ordinal()
                        ? restoredBeat : LessonVisual.BeatKind.REVEAL;
            } else {
                committed = false;
                committedChoiceId = null;
                beat = restoredBeat.ordinal() > LessonVisual.BeatKind.COMMIT.ordinal()
                        ? LessonVisual.BeatKind.COMMIT : restoredBeat;
            }
            apply();
        }
        boolean revealPresent() {
            return committed && beat.ordinal() >= LessonVisual.BeatKind.REVEAL.ordinal();
        }
        boolean transferPresent() {
            return committed && beat == LessonVisual.BeatKind.TRANSFER;
        }

        void showAttention() {
            if (beat == LessonVisual.BeatKind.SITUATION) {
                beat = LessonVisual.BeatKind.ATTENTION; apply();
            }
        }

        void showCommit() {
            if (beat.ordinal() < LessonVisual.BeatKind.COMMIT.ordinal()) {
                beat = LessonVisual.BeatKind.COMMIT; apply();
            }
        }

        /** Learner commits; only now may reveal/transfer exist. Choice locks. */
        boolean commit(String choiceId) {
            if (committed || choiceId == null) return false;
            if (beat.ordinal() > LessonVisual.BeatKind.COMMIT.ordinal()) return false;
            committed = true;
            committedChoiceId = choiceId;
            beat = LessonVisual.BeatKind.REVEAL;
            apply();
            return true;
        }

        boolean showTransfer() {
            if (!committed) return false;
            beat = LessonVisual.BeatKind.TRANSFER; apply();
            return true;
        }

        /** Back: reveal -> commit keeps the choice locked (no re-decide after reveal). */
        boolean backBeat() {
            switch (beat) {
                case TRANSFER: beat = LessonVisual.BeatKind.REVEAL; break;
                case REVEAL:
                    // Choice stays locked: COMMIT re-renders read-only via apply().
                    beat = LessonVisual.BeatKind.COMMIT;
                    break;
                case COMMIT: beat = LessonVisual.BeatKind.ATTENTION; break;
                case ATTENTION: beat = LessonVisual.BeatKind.SITUATION; break;
                default: return false;
            }
            apply();
            return true;
        }

        private void apply() {
            surface.setRevealPresent(revealPresent());
            surface.setTransferPresent(transferPresent());
            surface.showBeat(beat, lesson);
        }
    }
}
