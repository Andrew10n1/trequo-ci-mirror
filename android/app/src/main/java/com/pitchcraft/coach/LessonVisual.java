package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Lesson-visual data model for the Inside Run redesign (all 570 lessons).
 *
 * One LessonVisual per lesson ID. It carries only the visual-teaching
 * structure: tier, mechanic, the five beats, the commit gate, locale slots
 * and accessibility equivalents. It does NOT carry lesson claims, citations,
 * assessment keys, sequence or progress -- those stay in the existing lesson
 * data and are referenced by lessonId, unchanged.
 *
 * Locale rule: a LocalizedText slot is either populated verbatim from an
 * existing source (sourceRef names it) or explicitly PENDING_EXTRACTION.
 * Pending means "take the existing EN/DE lesson string at integration time";
 * it must never be filled with invented or machine-translated lesson content.
 * Pure Java (no Android imports) so the model and gate are unit-testable on
 * the JVM; Android views bind through LessonVisualRenderer.Surface.
 */
final class LessonVisual {

    /** Ledger tiers (LESSON-LEDGER.csv: T1 376 / T2 35 / T3 107 / T4 52). */
    enum Tier { T1, T2, T3, T4 }

    /** Visual mechanic; subtype refines T1 (Batch 1 note: a-01..a-12). */
    enum Mechanic {
        TACTICAL_PITCH,        // T1: ScenePitchView, tracked players, lane/zone masks
        ANCHORED_FIGURES_DATA, // T1 subtype: figures/data layers anchored to scene
        DECISION_FREEZE_FRAME, // T2: freeze-frame, spatial options, consequence replay
        STEP_DIAGRAM,          // T3
        DECISION_TREE,         // T3
        EDITABLE_TIMELINE,     // T3
        COMPARISON_MASK,       // T3: before/after mask slider
        SOURCE_MEDIA,          // T3: permitted source media embed
        COMPACT_SCENE          // T4: same five beats, one scene, gated honest state
    }

    /** The five beats, in order, for every tier (LESSON-TEMPLATES.md). */
    enum BeatKind { SITUATION, ATTENTION, COMMIT, REVEAL, TRANSFER }

    /** How the learner commits. Derived from the lesson spec's Commit line. */
    enum CommitKind {
        DRAG_POSITION, TAP_CHOICE, TAP_TARGET, ASSIGN,
        CHOOSE_OPTION, RANK, TAG, REWRITE, JUDGE, SCHEDULE
    }

    enum Locale { EN, DE }

    enum TextStatus { POPULATED, PENDING_EXTRACTION }

    /** One locale slot: verbatim existing text, or pending extraction. */
    static final class LocalizedText {
        final Locale locale;
        final String text;       // null iff status == PENDING_EXTRACTION
        final String sourceRef;  // e.g. "LESSON-LEDGER.csv:b-01:title"
        final TextStatus status;

        private LocalizedText(Locale locale, String text, String sourceRef, TextStatus status) {
            this.locale = locale; this.text = text;
            this.sourceRef = sourceRef; this.status = status;
        }
        static LocalizedText populated(Locale locale, String text, String sourceRef) {
            Objects.requireNonNull(text);
            return new LocalizedText(locale, text, sourceRef, TextStatus.POPULATED);
        }
        static LocalizedText pending(Locale locale, String sourceRef) {
            return new LocalizedText(locale, null, sourceRef, TextStatus.PENDING_EXTRACTION);
        }
        boolean isPopulated() { return status == TextStatus.POPULATED; }
    }

    /** One beat: spec text (EN, from LESSON-SPECS-BATCH*.md) + locale slots. */
    static final class Beat {
        final BeatKind kind;
        final LocalizedText en;
        final LocalizedText de;
        Beat(BeatKind kind, LocalizedText en, LocalizedText de) {
            this.kind = kind; this.en = en; this.de = de;
        }
    }

    /**
     * Commit gate contract, identical for T1-T4: reveal and transfer do not
     * exist in the view hierarchy / TalkBack order / labels before commit
     * (LessonVisualHost keeps those slots GONE); commit locks the choice;
     * going back from reveal to commit closes the gate again.
     */
    static final class CommitGate {
        final CommitKind commitKind;
        final boolean revealBeforeCommit = false;
        final boolean transferBeforeCommit = false;
        final boolean locksOnCommit = true;
        CommitGate(CommitKind commitKind) { this.commitKind = commitKind; }
    }

    /**
     * Accessibility equivalents. TalkBack narration and reduced-motion steps
     * follow the same five-beat order and teach the same thing; narration
     * text resolves from the beat locale slots at bind time (no separate
     * invented narration copy). Reduced motion = stepped Next/Back frames,
     * also the animator-duration-scale-0 end state (MotionTokens.scaledMs).
     */
    static final class Accessibility {
        final List<BeatKind> talkBackStepOrder;
        final List<BeatKind> reducedMotionSteps;
        final boolean pauseReplayStep; // where motion teaches (Batch 1 header)
        Accessibility(boolean pauseReplayStep) {
            List<BeatKind> order = new ArrayList<>();
            Collections.addAll(order, BeatKind.values());
            this.talkBackStepOrder = Collections.unmodifiableList(order);
            this.reducedMotionSteps = this.talkBackStepOrder;
            this.pauseReplayStep = pauseReplayStep;
        }
    }

    final String lessonId;
    final String track;
    final Tier tier;
    final Mechanic mechanic;
    final LocalizedText titleEn;
    final LocalizedText titleDe;
    final LocalizedText objectiveDe; // ledger objective; EN slot pending extraction
    final List<Beat> beats;          // exactly five, BeatKind order
    final CommitGate gate;
    final Accessibility accessibility;
    final String status;             // ledger status, e.g. "unresolved"
    final String verification;       // e.g. "not verified" until built+captured

    LessonVisual(String lessonId, String track, Tier tier, Mechanic mechanic,
                 LocalizedText titleEn, LocalizedText titleDe, LocalizedText objectiveDe,
                 List<Beat> beats, CommitGate gate, Accessibility accessibility,
                 String status, String verification) {
        if (beats.size() != BeatKind.values().length) {
            throw new IllegalArgumentException(lessonId + ": needs exactly five beats");
        }
        for (int i = 0; i < beats.size(); i++) {
            if (beats.get(i).kind != BeatKind.values()[i]) {
                throw new IllegalArgumentException(lessonId + ": beat " + i + " out of order");
            }
        }
        this.lessonId = lessonId; this.track = track; this.tier = tier;
        this.mechanic = mechanic; this.titleEn = titleEn; this.titleDe = titleDe;
        this.objectiveDe = objectiveDe;
        this.beats = Collections.unmodifiableList(new ArrayList<>(beats));
        this.gate = gate; this.accessibility = accessibility;
        this.status = status; this.verification = verification;
    }

    Beat beat(BeatKind kind) { return beats.get(kind.ordinal()); }
}
