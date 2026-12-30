package com.pitchcraft.coach;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Android host for the T1-T4 lesson surfaces: binds one {@link LessonVisual}
 * (570-lesson data model) to its tier renderer and runs the five beats --
 * situation, attention, commit-before-reveal, reveal/replay, transfer --
 * through {@link LessonVisualRenderer.Session}, the single commit gate.
 *
 * Guarantees:
 *  - Reveal/transfer views are GONE and their text is not set (provider not
 *    even invoked) before commit: no leakage via hierarchy, labels,
 *    TalkBack order or option ordering. Back from reveal re-closes the gate
 *    and clears the reveal text again.
 *  - Pause/replay/step playback is fraction-driven; reduced motion
 *    (animator duration scale 0, MotionTokens) renders the stepped
 *    Next/Back equivalent with the same beats and gate, no animator.
 *  - Every control is >=48dp; TalkBack announcements follow beat order.
 *  - EN/DE: populated locale wins, otherwise the other locale is shown
 *    with a visible fallback label; both pending shows an honest pending
 *    label, never invented lesson text.
 *  - State (beat/gate/draft/frame/subject edits) saves/restores via
 *    {@link LessonSurfaceModel.State}; playback never auto-resumes.
 *  - Video standard (LessonVisualChoreography, T2/T3/T4): beat copy,
 *    options and reveal/transfer blocks arrive through the hard
 *    type-cadence mask at DATA_STAGGER_MS -- never alpha fades (option
 *    selection is selected-state only). A labelled peek rail under the
 *    anchored controls shows the next beat's chrome label only (no
 *    content, decorative for TalkBack: beat order is announced), and
 *    parallaxes as the background layer while controls stay anchored.
 *    Playback duration is per-mechanic cadence, not one shared token.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class LessonSurfaceView extends LinearLayout
        implements LessonVisualRenderer.Surface {

    private final LessonVisual lesson;
    private final LessonSurfaceModel.SceneData data;
    private final LessonSurfaceModel.RevealProvider revealProvider;
    private final LessonVisual.Locale locale;
    private final boolean reducedMotion;
    private final LessonVisualRenderer.Session session;
    private final LessonSurfaceModel.Playback playback =
            new LessonSurfaceModel.Playback();
    private final LessonTierSurfaceView tierView;
    private final LessonAuthoredSceneView authoredSceneView;

    private final TextView titleView;
    private final TextView fallbackChip;
    private final TextView beatLabel;
    private final TextView beatText;
    private final LinearLayout optionsBox;
    private final Button commitButton;
    private final LinearLayout revealBox;
    private final TextView revealText;
    private final Button alternateButton;
    private final LinearLayout transferBox;
    private final TextView transferText;
    private final LinearLayout controlsBox;
    private final Button backButton;
    private final Button nextButton;
    private final Button playPauseButton;
    private final Button replayButton;
    private final Button stepButton;
    private final TextView peekLabel;
    private LessonVisual.BeatKind lastBeat;

    private String draftChoiceId;
    private LessonSurfaceModel.RevealData revealData; // null until commit
    private ValueAnimator animator;
    private int alternateIndex = -1;

    LessonSurfaceView(Context context, LessonVisual lesson,
                      LessonSurfaceModel.SceneData data,
                      LessonSurfaceModel.RevealProvider revealProvider,
                      LessonVisual.Locale locale) {
        this(context, lesson, data, revealProvider, locale,
                !MotionTokens.animationsEnabled(context));
    }

    LessonSurfaceView(Context context, LessonVisual lesson,
                      LessonSurfaceModel.SceneData data,
                      LessonSurfaceModel.RevealProvider revealProvider,
                      LessonVisual.Locale locale, boolean reducedMotion) {
        super(context);
        this.lesson = lesson;
        this.data = data == null ? LessonSurfaceModel.SceneData.empty(false) : data;
        this.revealProvider = revealProvider;
        this.locale = locale;
        this.reducedMotion = reducedMotion;
        setOrientation(VERTICAL);

        titleView = text(24);
        titleView.setTypeface(TrequoType.headlineUpright(context));
        TrequoA11y.heading(titleView);
        // The reader opener already titles the lesson; showing the same
        // long title again on the surface repeats it on one screen.
        titleView.setVisibility(View.GONE);
        fallbackChip = text(11);
        fallbackChip.setTypeface(TrequoType.monoMedium(context));
        fallbackChip.setTextColor(TrequoTheme.TEXT_MUTED);
        beatLabel = text(11);
        beatLabel.setTypeface(TrequoType.monoMedium(context));
        // Quiet label grammar (20/20 type): untracked sentence case,
        // muted ink. Gold once: the commit CTA is this surface's one
        // gold; the fallback honesty chip and beat eyebrow stay muted.
        beatLabel.setLetterSpacing(0f);
        beatLabel.setTextColor(TrequoTheme.TEXT_MUTED);
        TrequoA11y.heading(beatLabel);
        beatText = text(24);
        ExhibitRoom.exhibitHeadline(beatText, 30);
        beatText.setMaxLines(6);
        beatText.setLineSpacing(0, 1.18f);
        // Exhibit redesign (whole Lesson family, 2026-12-30): the
        // scene is the framed artwork and comes first in the room;
        // beat copy is its museum plaque below the frame, never a
        // text cockpit above a quarter-viewport scene. Order in the
        // room: kicker, framed scene, plaque, decision rows, hairline
        // commit, reveal/transfer plaque, quiet transport strip.
        // Handlers, tags, gate and spoken labels are unchanged.
        addView(titleView);
        addView(fallbackChip);
        LinearLayout sceneFrame = new LinearLayout(context);
        sceneFrame.setOrientation(VERTICAL);
        sceneFrame.setTag("lesson-scene-frame");
        sceneFrame.setBackground(frameDrawable(context, PremiumUi.HAIRLINE));
        int mat = PremiumUi.dp(context, ExhibitRoom.MAT_DP);
        sceneFrame.setPadding(mat, mat, mat, mat);
        authoredSceneView = new LessonAuthoredSceneView(context);
        sceneFrame.addView(authoredSceneView);
        tierView = createTierView(context, lesson);
        tierView.setReducedMotion(reducedMotion);
        tierView.setSelectionListener(id -> {
            draftChoiceId = id;
            refreshOptions();
        });
        sceneFrame.addView(tierView);
        addView(sceneFrame);
        LinearLayout plaque = new LinearLayout(context);
        plaque.setOrientation(VERTICAL);
        plaque.setTag("lesson-plaque");
        plaque.setPadding(0, PremiumUi.dp(context, 18), 0,
                PremiumUi.dp(context, 6));
        plaque.addView(beatLabel);
        plaque.addView(beatText);
        addView(plaque);

        optionsBox = new LinearLayout(context);
        optionsBox.setOrientation(VERTICAL);
        addView(optionsBox);
        commitButton = button(LessonSurfaceModel.Chrome.COMMIT_BUTTON.text(locale), true);
        // Commit is the exhibit hairline plaque row (primary tag
        // kept for the gate pin); selection is cream, gold is the
        // way-on only and never a slab or a selected state.
        ExhibitRoom.exhibitCta(commitButton, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        commitButton.setOnClickListener(v -> commitDraft());
        addView(commitButton);

        revealBox = new LinearLayout(context);
        revealBox.setOrientation(VERTICAL);
        revealText = text(17);
        revealText.setLineSpacing(0, 1.25f);
        alternateButton = button(LessonSurfaceModel.Chrome.REPLAY_ALTERNATE.text(locale));
        alternateButton.setContentDescription(
                LessonSurfaceModel.Chrome.REPLAY_ALTERNATE.text(locale));
        alternateButton.setOnClickListener(v -> replayAlternate());
        revealBox.addView(revealText);
        revealBox.addView(alternateButton);
        revealBox.setTag("lesson-reveal-plaque");
        revealBox.setBackground(frameDrawable(context, PremiumUi.HAIRLINE));
        int plaquePad = PremiumUi.dp(context, 16);
        revealBox.setPadding(plaquePad, plaquePad, plaquePad, plaquePad);
        ExhibitRoom.exhibitCta(alternateButton, TrequoTheme.TEXT,
                PremiumUi.HAIRLINE, false);
        revealBox.setVisibility(View.GONE); // gate: absent before commit
        addView(revealBox);

        transferBox = new LinearLayout(context);
        transferBox.setOrientation(VERTICAL);
        transferText = text(17);
        transferText.setLineSpacing(0, 1.25f);
        transferBox.addView(transferText);
        transferBox.setTag("lesson-transfer-plaque");
        transferBox.setBackground(frameDrawable(context, PremiumUi.HAIRLINE));
        transferBox.setPadding(plaquePad, plaquePad, plaquePad, plaquePad);
        transferBox.setVisibility(View.GONE);
        addView(transferBox);

        controlsBox = new LinearLayout(context);
        controlsBox.setOrientation(HORIZONTAL);
        // Exhibit index transport (lesson11, same grammar as the
        // StageTransportBar index plaque): every cell named in full
        // words EN+DE on screen, never a glyph whose meaning lives
        // only in its TalkBack description.
        backButton = iconButton(LessonSurfaceModel.Chrome.BACK);
        nextButton = iconButton(LessonSurfaceModel.Chrome.NEXT);
        playPauseButton = iconButton(LessonSurfaceModel.Chrome.PLAY);
        replayButton = iconButton(LessonSurfaceModel.Chrome.REPLAY);
        stepButton = iconButton(LessonSurfaceModel.Chrome.STEP);
        backButton.setTag("lesson-surface-back");
        playPauseButton.setTag("lesson-surface-play");
        replayButton.setTag("lesson-surface-replay");
        stepButton.setTag("lesson-surface-step");
        nextButton.setTag("lesson-surface-next");
        backButton.setOnClickListener(v -> goBack());
        nextButton.setOnClickListener(v -> goNext());
        playPauseButton.setOnClickListener(v -> togglePlay());
        replayButton.setOnClickListener(v -> replay());
        stepButton.setOnClickListener(v -> stepFrame());
        // The premium plate defaults to full width; the anchored control
        // row keeps its wrap-width geometry at the design point. Below
        // 360dp (or at XL, where the glyphs double) five wrap-width
        // plates demand ~315dp+ and squeeze/clip Next, so the row goes
        // compact: equal weighted cells, slim side padding, same height.
        // One quiet hairline index strip under the plaque, equal
        // cells at every width; words wrap whole (DE compounds) at
        // 320dp/XL instead of clipping, 64dp floor, no fill.
        controlsBox.setTag("lesson-transport");
        for (Button control : new Button[]{backButton, playPauseButton,
                replayButton, stepButton, nextButton}) {
            control.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            control.setBackground(new android.graphics.drawable.ColorDrawable(
                    android.graphics.Color.TRANSPARENT));
            control.setTextColor(TrequoTheme.TEXT);
            control.setMinHeight(PremiumUi.dp(context, 64));
            control.setMinimumHeight(PremiumUi.dp(context, 64));
            control.setTextSize(13);
            control.setSingleLine(false);
            control.setGravity(Gravity.CENTER);
            control.setMinWidth(0);
            control.setMinimumWidth(0);
        }
        controlsBox.addView(backButton);
        controlsBox.addView(playPauseButton);
        controlsBox.addView(replayButton);
        controlsBox.addView(stepButton);
        controlsBox.addView(nextButton);
        addView(controlsBox);

        // Peek rail: next beat's label peeking under anchored chrome
        // (Planets neighbour / Qatar rail). Chrome label only -- it can
        // never carry reveal content, and TalkBack beat announcements
        // already convey the order, so the rail itself is decorative.
        peekLabel = text(13);
        peekLabel.setTypeface(TrequoType.headlineUpright(context));
        peekLabel.setTextColor(TrequoTheme.TEXT_MUTED);
        peekLabel.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(peekLabel);

        bindTitle();
        authoredSceneView.bind(this.data.authoredScene, locale);
        tierView.bind(this.data, locale);
        buildOptions();
        // Session constructor applies SITUATION through the Surface callbacks.
        session = new LessonVisualRenderer.Session(lesson, this);
        if (this.data.locked) applyLocked();
    }

    /** Tier/mechanic dispatch; throws on mismatch (LessonVisualRenderer). */
    static LessonTierSurfaceView createTierView(Context context, LessonVisual lesson) {
        switch (LessonVisualRenderer.surfaceFor(lesson)) {
            case SCENE_PITCH:
                return new TacticalPitchSurfaceView(context, false);
            case ANCHORED_FIGURES:
                return new TacticalPitchSurfaceView(context, true);
            case DECISION_FREEZE_FRAME:
                return new DecisionFreezeSurfaceView(context);
            case STEP_DIAGRAM:
            case DECISION_TREE:
            case EDITABLE_TIMELINE:
            case COMPARISON_MASK:
            case SOURCE_MEDIA:
                return new SubjectSurfaceView(context, lesson.mechanic);
            case COMPACT_SCENE:
            default:
                return new CompactLessonSurfaceView(context);
        }
    }

    // ------------------------------------------------------------- beats
    @Override public void showBeat(LessonVisual.BeatKind beat, LessonVisual l) {
        tierView.setBeat(beat);
        // Reveal/transfer beats are only shown after commit, so the
        // authored end positions can never leak pre-commit.
        authoredSceneView.setBeat(beat,
                beat.ordinal() >= LessonVisual.BeatKind.REVEAL.ordinal());
        beatLabel.setText(LessonSurfaceModel.chromeForBeat(beat).text(locale));
        // Reveal/transfer beat text is only ever set once the gate opens
        // (setRevealPresent/setTransferPresent), never here pre-commit.
        if (beat.ordinal() <= LessonVisual.BeatKind.COMMIT.ordinal()) {
            LessonVisual.Beat b = lesson.beat(beat);
            LessonSurfaceModel.Resolved r =
                    LessonSurfaceModel.resolve(b.en, b.de, locale);
            beatText.setText(r.text);
            showFallback(r.fallback);
        }
        if (beat == LessonVisual.BeatKind.COMMIT) {
            // Decision moment freezes in every tier until commit.
            stopAnimator();
            playback.pause();
        }
        if (beat == LessonVisual.BeatKind.SITUATION
                && lesson.tier == LessonVisual.Tier.T1
                && !reducedMotion && !data.locked) {
            // Planets grammar: static hold, then the camera/run morph
            // plays itself; pause/step stay available, and restore
            // stops this animator and re-applies the saved frame.
            playback.replay();
            tierView.setFraction(0f);
            startAnimator(MotionTokens.GALLERY_ENTER_MS);
        }
        boolean commitBeat = beat == LessonVisual.BeatKind.COMMIT && !data.locked;
        optionsBox.setVisibility(commitBeat ? View.VISIBLE : View.GONE);
        commitButton.setVisibility(commitBeat ? View.VISIBLE : View.GONE);
        refreshOptions();
        refreshControls();
        updatePeek(beat);
        if (beat != lastBeat && !data.locked) {
            // Beat copy cadences in anchored slots (label -> text ->
            // options), hard occlusion, DATA_STAGGER_MS apart. Reveal
            // copy is only ever in beatText after the gate opened.
            List<View> blocks = new ArrayList<>();
            blocks.add(beatLabel);
            blocks.add(beatText);
            if (commitBeat) {
                for (int i = 0; i < optionsBox.getChildCount(); i++) {
                    blocks.add(optionsBox.getChildAt(i));
                }
            }
            TypeCadence.reveal(blocks);
        }
        lastBeat = beat;
    }

    /** Next-beat peek: label sliver only, GONE at transfer/locked. */
    private void updatePeek(LessonVisual.BeatKind beat) {
        LessonVisual.BeatKind next = data.locked ? null
                : LessonVisualChoreography.peekBeat(beat);
        if (next == null) {
            peekLabel.setVisibility(View.GONE);
            peekLabel.setText(null);
            return;
        }
        peekLabel.setVisibility(View.VISIBLE);
        peekLabel.setText(getContext().getString(R.string.ui_two_parts_dot,
                LessonSurfaceModel.Chrome.NEXT.text(locale),
                LessonSurfaceModel.chromeForBeat(next).text(locale)));
    }

    /** Fraction fan-out: tier scene + background-layer peek parallax. */
    private void applyFraction(float f) {
        tierView.setFraction(f);
        authoredSceneView.setFraction(f);
        peekLabel.setTranslationX(PremiumUi.dp(getContext(), 1) * LessonVisualChoreography
                .parallaxOffsetDp(LessonVisualChoreography.Layer.BACKGROUND, f));
    }

    @Override public void setRevealPresent(boolean present) {
        if (present) {
            if (revealData == null && revealProvider != null) {
                revealData = revealProvider.reveal(session.committedChoiceId());
            }
            LessonVisual.Beat b = lesson.beat(LessonVisual.BeatKind.REVEAL);
            LessonSurfaceModel.Resolved beatResolved =
                    LessonSurfaceModel.resolve(b.en, b.de, locale);
            LessonSurfaceModel.Resolved whyResolved = revealData == null ? null
                    : LessonSurfaceModel.resolvePlain(
                            revealData.whyEn, revealData.whyDe, locale);
            String why = whyResolved == null ? null : whyResolved.text;
            // Reader wiring binds reveal copy only behind the provider and
            // leaves the beat slot pending; provider text is then the beat
            // text (never a pending label). Beat copy still wins when the
            // caller populated it directly.
            beatText.setText(beatResolved.pending && why != null
                    ? why : beatResolved.text);
            revealText.setText(why == null ? beatResolved.text : why);
            showFallback(beatResolved.fallback
                    || (whyResolved != null && whyResolved.fallback));
            revealBox.setVisibility(View.VISIBLE);
            List<View> revealBlocks = new ArrayList<>();
            revealBlocks.add(revealText);
            TypeCadence.reveal(revealBlocks);
            alternateButton.setVisibility(
                    lesson.tier == LessonVisual.Tier.T2 && data.options.size() > 1
                            ? View.VISIBLE : View.GONE);
            tierView.setRevealed(true);
            replay();
        } else {
            // Gate closed: reveal content leaves the hierarchy entirely.
            revealData = null;
            alternateIndex = -1;
            revealText.setText(null);
            revealBox.setVisibility(View.GONE);
            tierView.setRevealed(false);
            tierView.setAlternateChoiceId(null);
            stopAnimator();
            playback.pause();
            playback.setFraction(0f);
            applyFraction(0f);
        }
        refreshControls();
    }

    @Override public void setTransferPresent(boolean present) {
        if (present) {
            LessonVisual.Beat b = lesson.beat(LessonVisual.BeatKind.TRANSFER);
            LessonSurfaceModel.Resolved beatResolved =
                    LessonSurfaceModel.resolve(b.en, b.de, locale);
            LessonSurfaceModel.Resolved transferResolved = revealData == null ? null
                    : LessonSurfaceModel.resolvePlain(
                            revealData.transferEn, revealData.transferDe, locale);
            String transfer = transferResolved == null ? null : transferResolved.text;
            beatText.setText(beatResolved.pending && transfer != null
                    ? transfer : beatResolved.text);
            transferText.setText(transfer == null ? beatResolved.text : transfer);
            showFallback(beatResolved.fallback
                    || (transferResolved != null && transferResolved.fallback));
            buildTransferChecklist();
            transferBox.setVisibility(View.VISIBLE);
            List<View> transferBlocks = new ArrayList<>();
            for (int i = 0; i < transferBox.getChildCount(); i++) {
                transferBlocks.add(transferBox.getChildAt(i));
            }
            TypeCadence.reveal(transferBlocks);
        } else {
            transferText.setText(null);
            while (transferBox.getChildCount() > 1) {
                transferBox.removeViewAt(1);
            }
            transferBox.setVisibility(View.GONE);
        }
        refreshControls();
    }

    @Override public void announceStep(LessonVisual.BeatKind beat,
                                       LessonVisual.Locale loc) {
        // Only reachable for the current beat; reveal narration therefore
        // cannot be announced before commit.
        TrequoA11y.announce(this,
                LessonSurfaceModel.chromeForBeat(beat).text(locale)
                        + ". " + beatText.getText());
    }

    // ------------------------------------------------------------ actions
    boolean goNext() {
        if (data.locked) return false;
        switch (session.beat()) {
            case SITUATION: session.showAttention(); break;
            case ATTENTION: session.showCommit(); break;
            case REVEAL: if (!session.showTransfer()) return false; break;
            default: return false; // COMMIT waits for commit; TRANSFER is last
        }
        announceStep(session.beat(), locale);
        return true;
    }

    boolean goBack() {
        if (data.locked) return false;
        stopAnimator();
        playback.pause();
        boolean moved = session.backBeat();
        if (moved) announceStep(session.beat(), locale);
        return moved;
    }

    /** Commit the draft; with no options the commit itself is the decision. */
    boolean commitDraft() {
        if (data.locked) return false;
        String choice = draftChoiceId;
        if (choice != null && !data.options.isEmpty()
                && data.option(choice) == null) {
            choice = null; // not a listed option: not committable
        }
        if (choice == null && !data.options.isEmpty()) {
            TrequoA11y.announce(this,
                    LessonSurfaceModel.Chrome.SELECT_FIRST.text(locale));
            return false;
        }
        if (choice == null) choice = "committed";
        boolean ok = session.commit(choice);
        if (ok) {
            TrequoA11y.punctuate(this, TrequoA11y.Moment.PREDICTION_LOCKED,
                    LessonSurfaceModel.Chrome.REVEAL.text(locale));
            announceStep(session.beat(), locale);
        }
        return ok;
    }

    void selectDraft(String choiceId) {
        draftChoiceId = choiceId;
        tierView.setSelectedChoiceId(choiceId);
        refreshOptions();
    }

    /** T2: replay another option's consequence; committed choice unchanged. */
    void replayAlternate() {
        if (!session.committed() || data.options.size() < 2) return;
        alternateIndex = (alternateIndex + 1) % data.options.size();
        LessonSurfaceModel.Option alt = data.options.get(alternateIndex);
        if (alt.id.equals(session.committedChoiceId())) {
            alternateIndex = (alternateIndex + 1) % data.options.size();
            alt = data.options.get(alternateIndex);
        }
        tierView.setAlternateChoiceId(alt.id);
        replay();
    }

    // ----------------------------------------------------------- playback
    void togglePlay() {
        if (session.beat() == LessonVisual.BeatKind.COMMIT
                && !session.committed()) return; // frozen decision moment
        if (reducedMotion) { stepFrame(); return; }
        playback.toggle();
        if (playback.playing()) startAnimator(); else stopAnimator();
        refreshControls();
    }

    void replay() {
        playback.replay();
        applyFraction(0f);
        if (reducedMotion) {
            playback.pause();
            playback.setFraction(0f);
        } else {
            startAnimator();
        }
        refreshControls();
    }

    /** Stepped frame advance: reduced-motion and TalkBack equivalent. */
    void stepFrame() {
        if (session.beat() == LessonVisual.BeatKind.COMMIT
                && !session.committed()) return;
        stopAnimator();
        playback.stepForward();
        applyFraction(playback.fraction());
        refreshControls();
    }

    private void startAnimator() { startAnimator(0L); }

    private void startAnimator(long startDelayMs) {
        stopAnimator();
        // Merged T1+T234: T1 keeps per-beat T1PitchMotion durations;
        // T2/T3/T4 use per-mechanic choreography (cadence total etc.).
        boolean t1 = lesson.tier == LessonVisual.Tier.T1;
        int tokenMs = t1 ? T1PitchMotion.durationMs(session == null
                ? LessonVisual.BeatKind.SITUATION : session.beat())
                : LessonVisualChoreography.playbackMs(lesson.mechanic,
                        data == null ? 0 : data.items.size());
        if (tokenMs <= 0) tokenMs = MotionTokens.APPROACH_MS;
        long duration = MotionTokens.scaledMs(getContext(), tokenMs);
        if (duration <= 0) { // animator scale 0: stepped end state
            playback.pause();
            applyFraction(playback.fraction());
            return;
        }
        final float from = playback.fraction();
        animator = ValueAnimator.ofFloat(from, 1f);
        animator.setStartDelay(startDelayMs);
        animator.setDuration(Math.max(1L, Math.round(duration * (1f - from))));
        // T1: linear time; T1PitchMotion eases players (ease-in-out) and
        // ball (fast-attack) once each. Easing here too would double-ease.
        animator.setInterpolator(t1 ? new LinearInterpolator()
                : MotionTokens.EASE_IN_OUT);
        animator.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            playback.setFraction(f);
            applyFraction(f);
            if (f >= 1f) { playback.pause(); refreshControls(); }
        });
        animator.start();
    }

    private void stopAnimator() {
        if (animator != null) { animator.cancel(); animator = null; }
    }

    @Override protected void onDetachedFromWindow() {
        stopAnimator();
        playback.pause();
        super.onDetachedFromWindow();
    }

    // -------------------------------------------------------------- state
    LessonSurfaceModel.State saveState() {
        LessonSurfaceModel.State s = new LessonSurfaceModel.State();
        s.lessonId = lesson.lessonId;
        s.beat = session.beat();
        s.committed = session.committed();
        s.committedChoiceId = session.committedChoiceId();
        s.draftChoiceId = draftChoiceId;
        s.fraction = playback.fraction();
        s.locale = locale;
        String[] tree = new String[1];
        tierView.captureEdits(s.checkedIds, s.itemValues, tree);
        s.treePath = tree[0];
        return s;
    }

    Bundle saveToBundle() {
        Bundle b = new Bundle();
        b.putString("lessonSurface.state", saveState().encode());
        return b;
    }

    /** Restore after rotation/process death; wrong-lesson state is ignored. */
    boolean restoreState(LessonSurfaceModel.State s) {
        if (s == null || !lesson.lessonId.equals(s.lessonId) || data.locked) {
            return false;
        }
        draftChoiceId = s.draftChoiceId;
        tierView.setSelectedChoiceId(draftChoiceId);
        tierView.restoreEdits(new LinkedHashSet<>(s.checkedIds),
                new LinkedHashMap<>(s.itemValues), s.treePath);
        // Session.restore re-applies the gate: reveal provider is invoked
        // only when the restored state is genuinely committed.
        session.restore(s.beat, s.committed, s.committedChoiceId);
        // Restore the saved frame AFTER the session: applying a committed
        // reveal beat calls replay(), which resets the fraction to 0 (and
        // starts an animator when motion is on), so restoring first lost
        // the saved frame. Playback still never auto-resumes: stop any
        // animator replay() started and restore paused at s.fraction.
        stopAnimator();
        playback.restore(s.fraction);
        applyFraction(playback.fraction());
        refreshOptions();
        refreshControls();
        return true;
    }

    boolean restoreFromBundle(Bundle b) {
        return b != null && restoreState(
                LessonSurfaceModel.State.decode(b.getString("lessonSurface.state")));
    }

    // ------------------------------------------------------------ helpers
    private void applyLocked() {
        // Locked copy is authored chrome in the Settings language, so a
        // fallback chip raised by the pre-lock beat/title would falsely
        // claim the German locked text is shown in English (and vice
        // versa). Clear it, text and spoken label alike.
        showFallback(false);
        fallbackChip.setText(null);
        fallbackChip.setContentDescription(null);
        beatLabel.setText(LessonSurfaceModel.Chrome.LOCKED_LABEL.text(locale));
        beatText.setText(LessonSurfaceModel.Chrome.LOCKED.text(locale));
        optionsBox.setVisibility(View.GONE);
        commitButton.setVisibility(View.GONE);
        revealBox.setVisibility(View.GONE);
        transferBox.setVisibility(View.GONE);
        controlsBox.setVisibility(View.GONE);
        peekLabel.setVisibility(View.GONE);
        peekLabel.setText(null);
    }

    private void bindTitle() {
        LessonSurfaceModel.Resolved r = LessonSurfaceModel.resolve(
                lesson.titleEn, lesson.titleDe, locale);
        titleView.setText(r.text);
        titleView.setContentDescription(r.text);
        showFallback(r.fallback);
    }

    private void showFallback(boolean fallback) {
        fallbackChip.setVisibility(fallback ? View.VISIBLE : View.GONE);
        if (fallback) {
            fallbackChip.setText(LessonSurfaceModel.fallbackLabel(locale));
            fallbackChip.setContentDescription(fallbackChip.getText());
        }
    }

    private void buildOptions() {
        optionsBox.removeAllViews();
        for (final LessonSurfaceModel.Option o : data.options) {
            LessonSurfaceModel.Resolved r = LessonSurfaceModel.resolvePlain(
                    o.labelEn, o.labelDe, locale);
            Button b = button(r.text);
            plaqueRow(b, false);
            b.setTag(o.id);
            b.setContentDescription(r.text);
            b.setOnClickListener(v -> selectDraft(o.id));
            optionsBox.addView(b);
        }
    }

    private void refreshOptions() {
        if (session == null) return; // Session ctor applies first beat
        for (int i = 0; i < optionsBox.getChildCount(); i++) {
            View child = optionsBox.getChildAt(i);
            boolean selected = String.valueOf(child.getTag()).equals(draftChoiceId);
            child.setSelected(selected);
            if (child instanceof Button) {
                // Selection is a plaque-row state change, never alpha.
                Button ob = (Button) child;
                // Chosen decision is cream (frame + words), never
                // gold: gold is spent once on the way-on, selection
                // is a state named in words for TalkBack EN+DE.
                plaqueRow(ob, selected);
                String name = ob.getText() == null ? ""
                        : ob.getText().toString();
                ob.setContentDescription(selected
                        ? name + (locale == LessonVisual.Locale.DE
                                ? ", ausgew\u00e4hlt" : ", selected")
                        : name);
            }
            // No alpha dimming: unselected options stay fully legible;
            // selection is selected-state only (video grammar: mask,
            // never opacity -- and legibility for every option).
            child.setEnabled(!session.committed());
        }
        commitButton.setEnabled(!session.committed()
                && (draftChoiceId != null || data.options.isEmpty()));
    }

    private void buildTransferChecklist() {
        while (transferBox.getChildCount() > 1) transferBox.removeViewAt(1);
        if (data.items.isEmpty()) return;
        TextView header = text(14);
        header.setText(LessonSurfaceModel.Chrome.CHECKLIST.text(locale));
        transferBox.addView(header);
        for (LessonSurfaceModel.SubjectItem item : data.items) {
            // Premium tick row, not the stock CheckBox: same label, same
            // checkable TalkBack semantics (ActivityStage.TickRow).
            ActivityStage.TickRow box = ActivityStage.tickRow(getContext());
            box.setText(LessonSurfaceModel.resolvePlain(
                    item.labelEn, item.labelDe, locale).text);
            box.setMinimumHeight(PremiumUi.dp(getContext(), 64));
            box.setContentDescription(box.getText());
            transferBox.addView(box);
        }
    }

    private void refreshControls() {
        if (session == null) return;
        backButton.setEnabled(session.beat() != LessonVisual.BeatKind.SITUATION);
        nextButton.setEnabled(session.beat() == LessonVisual.BeatKind.SITUATION
                || session.beat() == LessonVisual.BeatKind.ATTENTION
                || session.beat() == LessonVisual.BeatKind.REVEAL);
        boolean motionBeat = lesson.accessibility.pauseReplayStep;
        playPauseButton.setVisibility(motionBeat ? View.VISIBLE : View.GONE);
        replayButton.setVisibility(motionBeat ? View.VISIBLE : View.GONE);
        stepButton.setVisibility(View.VISIBLE);
        LessonSurfaceModel.Chrome playLabel = reducedMotion
                ? LessonSurfaceModel.Chrome.STEP
                : playback.playing()
                        ? LessonSurfaceModel.Chrome.PAUSE
                        : LessonSurfaceModel.Chrome.PLAY;
        playPauseButton.setText(playLabel.text(locale));
        playPauseButton.setContentDescription(playLabel.text(locale));
    }

    /** Framed-artwork / plaque border: transparent room, one
     *  hairline, square corners (exhibit grammar, no card radius). */
    private static GradientDrawable frameDrawable(Context context, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(android.graphics.Color.TRANSPARENT);
        d.setStroke(Math.max(1, PremiumUi.dp(context, 1)), stroke);
        return d;
    }

    /** Decision plaque row: hairline row, serif left-aligned copy,
     *  64dp floor; selected is a cream frame + cream words. */
    private void plaqueRow(Button b, boolean selected) {
        b.setBackground(frameDrawable(getContext(),
                selected ? PremiumUi.CREAM : PremiumUi.HAIRLINE));
        b.setTextColor(selected ? PremiumUi.CREAM : TrequoTheme.TEXT);
        b.setTypeface(TrequoType.headlineUpright(getContext()),
                selected ? android.graphics.Typeface.BOLD
                        : android.graphics.Typeface.NORMAL);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setMinHeight(PremiumUi.dp(getContext(), plaqueRowDp(
                getContext().getResources().getConfiguration().fontScale)));
        b.setMinimumHeight(PremiumUi.dp(getContext(), plaqueRowDp(
                getContext().getResources().getConfiguration().fontScale)));
        int pad = PremiumUi.dp(getContext(), 16);
        b.setPadding(pad, PremiumUi.dp(getContext(), 8), pad,
                PremiumUi.dp(getContext(), 8));
    }

    /** Pure: plaque decision rows never shrink under the touch
     *  floor and grow with type scale. */
    static int plaqueRowDp(float fontScale) {
        return Math.max(64, Math.round(64 * Math.max(1f, fontScale)));
    }

    private TextView text(int sp) {
        TextView t = new TextView(getContext());
        t.setTextSize(sp);
        // Was: no colour/typeface (stock black on violet) and a 48dp floor
        // on every text block, which stretched the beat into a text wall.
        // 48dp belongs to controls, not copy.
        t.setTextColor(sp <= 13 ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT);
        t.setTypeface(TrequoType.sans(getContext()));
        t.setLineSpacing(0, 1.22f);
        t.setPadding(0, PremiumUi.dp(getContext(), 4), 0, PremiumUi.dp(getContext(), 4));
        return t;
    }

    /** Narrow/XL transport geometry pin (equal cells in the strip
     *  make this informational). Pure. */
    static boolean compactTransport(int widthDp, float fontScale) {
        return (widthDp > 0 && widthDp < 360) || fontScale >= 1.6f;
    }

    private Button iconButton(LessonSurfaceModel.Chrome label) {
        Button b = button(label.text(locale));
        b.setContentDescription(label.text(locale));
        return b;
    }

    private Button button(String label) { return button(label, false); }

    private Button button(String label, boolean primary) {
        // Premium plate (TrequoUi.actionButton), not the stock Material
        // button; commit is the beat's one gold action, options/transport
        // stay ghost. Callers set their own click listener after.
        Button b = TrequoUi.actionButton(new Button(getContext()), label, primary,
                TrequoTheme.TEXT, () -> { });
        b.setMinHeight(PremiumUi.dp(getContext(), 48));
        b.setMinWidth(PremiumUi.dp(getContext(), 48));
        b.setContentDescription(label);
        return b;
    }


    // ------------------------------------------------------- test/inspect
    LessonVisual.BeatKind beat() { return session.beat(); }
    /** Locked surfaces show the locked label, not the situation text. */
    boolean locked() { return data.locked; }
    boolean committed() { return session.committed(); }
    String committedChoiceId() { return session.committedChoiceId(); }
    boolean revealPresent() { return revealBox.getVisibility() == View.VISIBLE; }
    boolean transferPresent() { return transferBox.getVisibility() == View.VISIBLE; }
    LessonTierSurfaceView tierView() { return tierView; }
    float playbackFraction() { return playback.fraction(); }
    boolean reducedMotion() { return reducedMotion; }
    String peekText() {
        return peekLabel.getVisibility() == View.VISIBLE
                ? String.valueOf(peekLabel.getText()) : null;
    }
}
