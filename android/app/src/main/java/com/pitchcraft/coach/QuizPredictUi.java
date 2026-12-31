package com.pitchcraft.coach;

import android.app.Activity;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Phase 4 predict-commit-reveal UI (lane D staging draft, 2026-12-20).
 * Implements spec steps 4-8 on top of {@link QuizPredictStore}; styling is
 * deliberately neutral system Views — the redesign pilot owns palette/type
 * and should restyle these builders, not fork the state logic.
 *
 * <p>Stepped states, no animation required (works with motion off):
 * <ol>
 *   <li>PROMPT — heading, content-language label, prompt, commit field,
 *       Commit button. No rubric view exists in the hierarchy yet: reveal
 *       views are built fresh only after a stored commit <em>and</em> an
 *       explicit Reveal tap, so there is nothing answer-shaped for TalkBack,
 *       a view dump, or a screenshot to leak pre-commit. (UI gate only; the
 *       offline asset necessarily contains rubrics — not claimed as secrecy
 *       against APK extraction.)</li>
 *   <li>COMMITTED — original commit shown verbatim as locked, Reveal button.
 *       Restored as-is after rotation/process death; rubric still absent.</li>
 *   <li>REVEALED — checkNeeded marker and/or blocker marker first, synthesis
 *       label verbatim when {@code synthesisLabelled}, modelAnswer unmodified,
 *       exactQuote, HTTPS source buttons (ArticleWebActivity), edit-after-
 *       reveal (original preserved by the store), self-assessment
 *       matched/partly/missed as labelled self-report, never a score,
 *       then a guided next step so the flow never dead-ends.</li>
 * </ol>
 *
 * <p>Honesty: {@code checkNeeded} items show the pending marker and are never
 * presented as verified; blocker ({@code accrualExcluded}) items additionally
 * state they do not count toward completion, and {@link #countsTowardAccrual}
 * is the single gate any completion/mastery accrual must consult — this UI
 * writes no completion state itself. Flags are never cleared here.
 *
 * <p>Accessibility: every interactive target is at least 64dp tall, text is
 * sp and wraps (200% text reflows; self-assessment stacks vertically),
 * TalkBack order is pinned prompt → field → commit → reveal heading →
 * markers → answer → quote → sources → edit → self-assessment via explicit
 * traversal links (child order already matches; links keep it true if the
 * redesign reorders layout), headings are marked via {@link TrequoA11y},
 * focus moves to the Reveal button on commit and to the reveal heading on
 * reveal, and outcome moments punctuate (haptic + announcement, settle only
 * when motion is allowed).
 *
 * <p>Lesson19 whole-family Exhibit redesign: the prompt is the
 * framed hero plate (square hairline, mat, serif, never an empty
 * void -- a blank prompt falls back to the heading), the committed
 * answer and the model answer sit in the same framed plate
 * verbatim, gold 0 in the section (commit/reveal are cream
 * hairline exhibit rows, never a gold slab; gold once stays on
 * the reader way-on), visible words capped (heading <=3, language
 * <=3, hero prompt <=10, commit label <=4, hint <=4; first
 * viewport <=24, full text in content descriptions; learner and
 * model text verbatim), DE whole-word wrapping only, 64dp
 * targets, entrance/reveal motion that rests exact.
 *
 * <p>Draft text is persisted on every change under the additive key
 * {@code quiz_predict_<itemId>.draft} so rotation/process death mid-typing
 * loses nothing; landing should fold draft access into QuizPredictStore.
 */
final class QuizPredictUi {
    private QuizPredictUi() {
    }

    static final int MIN_TARGET_DP = 64;

    enum Phase { PROMPT, COMMITTED, REVEALED }

    /** Pure: phase from stored state. Reveal is a session act, never auto-restored. */
    static Phase phase(boolean hasCommit, boolean revealedThisSession) {
        if (!hasCommit) return Phase.PROMPT;
        return revealedThisSession ? Phase.REVEALED : Phase.COMMITTED;
    }

    /** Pure: the accrual gate. Blockers never count, whatever the self-report. */
    static boolean countsTowardAccrual(QuizPredictStore.Item item) {
        return item != null && !item.accrualExcluded;
    }

    /**
     * Pure: guided next step after the reveal, as a string resource id. This is
     * the production caller of {@link #countsTowardAccrual}: a matched
     * blocker-pending item is told honestly that it does not count yet,
     * while an eligible matched item is only called eligible for credit
     * as self-report — this UI records no completion/mastery itself, so
     * nothing here claims credit was already accrued.
     */
    static int nextStepKey(QuizPredictStore.Item item, String selfAssessment) {
        if (QuizPredictStore.SELF_MATCHED.equals(selfAssessment)) {
            return countsTowardAccrual(item)
                    ? QuizPredictStrings.NEXT_MATCHED
                    : QuizPredictStrings.NEXT_MATCHED_BLOCKER;
        }
        if (QuizPredictStore.SELF_PARTLY.equals(selfAssessment)) {
            return QuizPredictStrings.NEXT_PARTLY;
        }
        if (QuizPredictStore.SELF_MISSED.equals(selfAssessment)) {
            return QuizPredictStrings.NEXT_MISSED;
        }
        return QuizPredictStrings.NEXT_CHOOSE;
    }

    /** Pure: draft key, same additive prefix family as the store's keys. */
    static String draftKey(String itemId) {
        return QuizPredictStore.KEY_PREFIX + itemId + ".draft";
    }

    /**
     * Build the section for one item, or null when the feature is unavailable
     * (store not READY / unknown item) so the lesson flow is unaffected and
     * no fake item is shown. Caller must have called
     * {@link QuizPredictStore#ensureLoaded} off the render path.
     */
    static View build(Activity activity, KeyValueStore kv, QuizPredictStore.Item item) {
        if (activity == null || kv == null || item == null) return null;
        if (QuizPredictStore.state() != QuizPredictStore.State.READY) return null;
        if (QuizPredictStore.byId(item.id) == null) return null;
        return new Section(activity, kv, item).root;
    }


    /** Visible words capped whole; full text stays in the content
     *  description. Pure, pinned. */
    static String visibleWords(String value, int maxWords) {
        String text = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) return text;
        String[] words = text.split(" ");
        if (words.length <= maxWords) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < maxWords; i++) {
            if (i > 0) out.append(' ');
            out.append(words[i]);
        }
        return out.append("\u2026").toString();
    }

    /** DE compounds never break mid-word: long words step the hero
     *  size down (floor kept). Pure, pinned. */
    static float heroSpFor(String value, float fontScale) {
        int longest = 0;
        if (value != null) {
            for (String word : value.trim().split("\\s+")) {
                longest = Math.max(longest, word.length());
            }
        }
        float cap = longest > 18 ? 18f : longest > 14 ? 20f : 24f;
        float base = Math.max(18f, Math.min(24f, 32f / Math.max(0.5f, fontScale)));
        return Math.min(base, cap);
    }

    /** Whole-word wrapping only: no hyphenation, balanced lines. */
    static void wholeWords(TextView view) {
        view.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        view.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        view.setIncludeFontPadding(true);
    }

    /** Entrance/reveal pose moves (rise + settle) and rests exact;
     *  reduced motion unchanged. */
    static void entrance(View view, long delayMs) {
        if (view == null || TrequoTheme.reduceMotion(view.getContext())) return;
        view.setAlpha(0f);
        view.setTranslationY(PremiumUi.dp(view.getContext(), 28));
        view.setScaleX(.985f);
        view.setScaleY(.985f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(Math.max(0, delayMs))
                .setDuration(TrequoTheme.MOTION_PAGE_MS)
                .start();
    }

    private static final class Section {
        final Activity activity;
        final KeyValueStore kv;
        final QuizPredictStore.Item item;
        final Locale locale;
        final LinearLayout root;
        boolean revealed;

        Section(Activity activity, KeyValueStore kv, QuizPredictStore.Item item) {
            this.activity = activity;
            this.kv = kv;
            this.item = item;
            this.locale = activity.getResources().getConfiguration().getLocales().get(0);
            this.root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(PremiumUi.dp(activity, 20), PremiumUi.dp(activity, 20), PremiumUi.dp(activity, 20), PremiumUi.dp(activity, 20));
            // Exhibit plaque: square corners, violet hairline on the
            // room ground. Gold 0 in the section: commit/reveal are
            // cream hairline rows, gold once stays on the reader
            // way-on, never on this frame.
            root.setBackground(TrequoUi.fill(activity, ExhibitRoom.GROUND, 0,
                    PremiumUi.HAIRLINE, 1));
            render(false);
        }

        String s(int resId) {
            return activity.getString(resId);
        }

        void render(boolean moveFocus) {
            root.removeAllViews();
            List<View> order = new ArrayList<>();
            Phase phase = phase(QuizPredictStore.hasCommitted(kv, item.id), revealed);

            String headingText = s(QuizPredictStrings.HEADING);
            TextView heading = cappedText(headingText,
                    heroSpFor(headingText,
                            activity.getResources().getConfiguration().fontScale), 3);
            heading.setTypeface(TrequoType.headlineUpright(activity));
            heading.setTextColor(TrequoTheme.TEXT);
            TrequoA11y.heading(heading);
            add(order, heading);
            entrance(heading, 0);
            // Content is German-primary as authored; label it in the chrome language.
            TextView lang = cappedText(s(QuizPredictStrings.CONTENT_LANGUAGE), 11f, 3);
            lang.setTypeface(TrequoType.monoMedium(activity));
            // Quiet label: untracked, muted. Gold belongs to the one
            // CTA, not the language eyebrow.
            lang.setLetterSpacing(0f);
            lang.setTextColor(TrequoTheme.TEXT_MUTED);
            add(order, lang);
            // Framed hero plate first, never a void: the prompt is
            // the exhibit; a blank prompt falls back to the heading
            // words rather than leaving an empty frame.
            String promptText = item.prompt == null || item.prompt.trim().isEmpty()
                    ? headingText : item.prompt;
            TextView prompt = cappedText(promptText,
                    heroSpFor(promptText,
                            activity.getResources().getConfiguration().fontScale), 10);
            prompt.setTag("lesson-predict-hero");
            prompt.setTypeface(TrequoType.headlineUpright(activity));
            prompt.setTextColor(TrequoTheme.TEXT);
            prompt.setLineSpacing(0, 1.18f);
            framePlate(prompt);
            add(order, prompt);
            entrance(prompt, 40);

            View focusTarget;
            if (phase == Phase.PROMPT) {
                focusTarget = renderPrompt(order);
            } else {
                focusTarget = renderCommitted(order, phase);
            }
            pinTraversal(order);
            if (moveFocus && focusTarget != null) focus(focusTarget);
        }

        View renderPrompt(List<View> order) {
            TextView label = cappedText(s(QuizPredictStrings.COMMIT_LABEL), 16f, 4);
            add(order, label);
            final EditText field = new EditText(activity);
            ActivityStage.styleInput(field);
            field.setId(View.generateViewId());
            label.setLabelFor(field.getId());
            field.setHint(visibleWords(s(QuizPredictStrings.COMMIT_HINT), 4));
            field.setContentDescription(s(QuizPredictStrings.COMMIT_LABEL));
            wholeWords(field);
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            field.setMinLines(3);
            field.setMinHeight(PremiumUi.dp(activity, MIN_TARGET_DP));
            String draft = kv.get(draftKey(item.id), "");
            if (draft != null && !draft.isEmpty()) field.setText(draft);
            field.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
                public void onTextChanged(CharSequence c, int a, int b, int d) { }
                public void afterTextChanged(Editable e) {
                    kv.put(draftKey(item.id), e == null ? "" : e.toString());
                }
            });
            add(order, field);
            Button commit = button(s(QuizPredictStrings.COMMIT_BUTTON), true);
            commit.setOnClickListener(v -> {
                String text = field.getText() == null ? "" : field.getText().toString();
                if (text.trim().isEmpty()) {
                    field.setError(s(QuizPredictStrings.COMMIT_EMPTY));
                    TrequoA11y.announce(field, s(QuizPredictStrings.COMMIT_EMPTY));
                    focus(field);
                    return;
                }
                if (QuizPredictStore.commit(kv, item.id, text)) {
                    kv.put(draftKey(item.id), "");
                    render(true);
                    TrequoA11y.punctuate(root, TrequoA11y.Moment.PREDICTION_LOCKED,
                            s(QuizPredictStrings.COMMIT_ANNOUNCE));
                }
            });
            add(order, commit);
            return null; // no focus steal on first render
        }

        View renderCommitted(List<View> order, Phase phase) {
            TextView committedHeading = cappedText(
                    s(QuizPredictStrings.COMMITTED_HEADING), 16f, 4);
            TrequoA11y.heading(committedHeading);
            add(order, committedHeading);
            // The learner's own words, verbatim, in the framed plate.
            TextView committed = text(QuizPredictStore.committedText(kv, item.id), 16f);
            committed.setTag("lesson-predict-committed");
            framePlate(committed);
            add(order, committed);
            entrance(committed, 40);
            add(order, cappedText(s(QuizPredictStrings.COMMITTED_NOTE), 14f, 12));
            String edit = QuizPredictStore.editedText(kv, item.id);
            if (!edit.trim().isEmpty()) {
                add(order, cappedText(s(QuizPredictStrings.EDIT_LABEL), 14f, 8));
                TextView edited = text(edit, 16f);
                framePlate(edited);
                add(order, edited);
            }
            if (phase == Phase.COMMITTED) {
                Button reveal = button(s(QuizPredictStrings.REVEAL_BUTTON), true);
                reveal.setOnClickListener(v -> {
                    revealed = true;
                    render(true);
                    TrequoA11y.punctuate(root, TrequoA11y.Moment.REVEAL,
                            s(QuizPredictStrings.REVEAL_ANNOUNCE));
                });
                add(order, reveal);
                return reveal;
            }
            return renderRevealed(order);
        }

        View renderRevealed(List<View> order) {
            // The gate: rubric is fetched only now, after commit + explicit reveal.
            QuizPredictStore.Rubric rubric = QuizPredictStore.reveal(kv, item.id);
            String revealText = s(QuizPredictStrings.REVEAL_HEADING);
            TextView revealHeading = cappedText(revealText,
                    heroSpFor(revealText,
                            activity.getResources().getConfiguration().fontScale), 3);
            revealHeading.setTypeface(TrequoType.headlineUpright(activity));
            revealHeading.setTextColor(TrequoTheme.TEXT);
            TrequoA11y.heading(revealHeading);
            add(order, revealHeading);
            if (rubric == null) {
                add(order, cappedText(s(QuizPredictStrings.UNAVAILABLE), 16f, 10));
                return revealHeading;
            }
            if (item.checkNeeded) add(order, cappedText(s(QuizPredictStrings.CHECK_NEEDED), 14f, 12));
            if (item.accrualExcluded) add(order, cappedText(s(QuizPredictStrings.BLOCKER), 14f, 12));
            if (rubric.synthesisLabelled) {
                // Verbatim label; modelAnswer below is shown unmodified and
                // carries the same label inline where authored.
                add(order, cappedText(s(QuizPredictStrings.SYNTHESIS_LABEL), 14f, 6));
            }
            // Model answer verbatim in the framed hero plate.
            TextView model = text(rubric.modelAnswer, 16f);
            model.setTag("lesson-predict-model");
            framePlate(model);
            add(order, model);
            entrance(model, 40);
            if (!rubric.exactQuote.trim().isEmpty()) {
                add(order, cappedText(s(QuizPredictStrings.QUOTE_LABEL), 14f, 3));
                add(order, text("“" + rubric.exactQuote.trim() + "”", 16f));
            }
            for (final String link : rubric.sourceLinks) { // HTTPS-filtered by the store
                Button source = button(s(QuizPredictStrings.SOURCE_BUTTON));
                source.setContentDescription(s(QuizPredictStrings.SOURCE_BUTTON) + ": " + link);
                source.setOnClickListener(v ->
                        ArticleWebActivity.open(activity, link, s(QuizPredictStrings.REVEAL_HEADING), "", ""));
                add(order, source);
            }
            renderEdit(order);
            renderSelfAssessment(order);
            return revealHeading;
        }

        void renderEdit(List<View> order) {
            TextView label = cappedText(s(QuizPredictStrings.EDIT_LABEL), 14f, 8);
            add(order, label);
            final EditText field = new EditText(activity);
            ActivityStage.styleInput(field);
            field.setId(View.generateViewId());
            label.setLabelFor(field.getId());
            field.setContentDescription(s(QuizPredictStrings.EDIT_LABEL));
            wholeWords(field);
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            field.setMinLines(2);
            field.setMinHeight(PremiumUi.dp(activity, MIN_TARGET_DP));
            String existing = QuizPredictStore.editedText(kv, item.id);
            field.setText(existing.trim().isEmpty()
                    ? QuizPredictStore.committedText(kv, item.id) : existing);
            add(order, field);
            Button save = button(s(QuizPredictStrings.EDIT_BUTTON));
            save.setOnClickListener(v -> {
                String text = field.getText() == null ? "" : field.getText().toString();
                // Store keeps the first commit verbatim; this lands in .edit.
                if (!text.trim().isEmpty() && QuizPredictStore.commit(kv, item.id, text)) {
                    render(false);
                    TrequoA11y.announce(root, s(QuizPredictStrings.EDIT_SAVED));
                }
            });
            add(order, save);
        }

        void renderSelfAssessment(List<View> order) {
            TextView heading = cappedText(s(QuizPredictStrings.SELF_HEADING), 16f, 5);
            TrequoA11y.heading(heading);
            add(order, heading);
            add(order, cappedText(s(QuizPredictStrings.SELF_NOTE), 14f, 10));
            String current = QuizPredictStore.selfAssessment(kv, item.id);
            String[] optionValues = {
                    QuizPredictStore.SELF_MATCHED,
                    QuizPredictStore.SELF_PARTLY,
                    QuizPredictStore.SELF_MISSED,
            };
            int[] optionLabels = {
                    QuizPredictStrings.SELF_MATCHED,
                    QuizPredictStrings.SELF_PARTLY,
                    QuizPredictStrings.SELF_MISSED,
            };
            for (int oi = 0; oi < optionValues.length; oi++) {
                final String value = optionValues[oi];
                final String label = s(optionLabels[oi]);
                Button b = button(label);
                boolean selected = value.equals(current);
                b.setSelected(selected);
                b.setMinHeight(PremiumUi.dp(activity, 64));
                b.setMinimumHeight(PremiumUi.dp(activity, 64));
                if (selected) {
                    // Selected self-report reads at a glance as a cream
                    // frame + cream words (state already named in the
                    // TalkBack description); gold stays the way-on.
                    b.setBackground(TrequoUi.fill(activity,
                            android.graphics.Color.TRANSPARENT, 0,
                            PremiumUi.CREAM, 1));
                    b.setTextColor(PremiumUi.CREAM);
                }
                b.setContentDescription(selected
                        ? String.format(locale, s(QuizPredictStrings.SELF_SELECTED), label) : label);
                b.setOnClickListener(v -> {
                    if (QuizPredictStore.selfAssess(kv, item.id, value)) {
                        render(false);
                        TrequoA11y.announce(root, String.format(locale,
                                s(QuizPredictStrings.SELF_SELECTED), label));
                    }
                });
                add(order, b);
            }
            // Guided next step: always present after the reveal, updates
            // with the self-report, and consults the accrual gate so a
            // blocker-pending item never reads as counting.
            TextView nextStep = cappedText(s(nextStepKey(item, current)), 15f, 10);
            add(order, nextStep);
            entrance(nextStep, 80);
        }

        TextView text(String value, float sp) {
            TextView t = new TextView(activity);
            t.setText(value);
            t.setTextSize(sp);
            // Was: no colour, no typeface -- stock black on deep violet.
            t.setTextColor(sp <= 14f ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT);
            t.setTypeface(sp >= 16f ? TrequoType.sansMedium(activity) : TrequoType.sans(activity));
            t.setLineSpacing(0, 1.22f);
            t.setPadding(0, PremiumUi.dp(activity, 5), 0, PremiumUi.dp(activity, 5));
            wholeWords(t);
            return t;
        }

        /** Visible words capped whole; full text in the content
         *  description when capped. */
        TextView cappedText(String value, float sp, int maxWords) {
            String visible = visibleWords(value, maxWords);
            TextView t = text(visible, sp);
            if (value != null && !visible.equals(value.trim())) {
                t.setContentDescription(value);
            }
            return t;
        }

        /** Square hairline hero plate with mat, never a void. */
        void framePlate(TextView plate) {
            android.graphics.drawable.GradientDrawable bg =
                    new android.graphics.drawable.GradientDrawable();
            bg.setColor(ExhibitRoom.GROUND);
            bg.setStroke(Math.max(1, PremiumUi.dp(activity, 1)),
                    PremiumUi.HAIRLINE);
            plate.setBackground(bg);
            plate.setPadding(PremiumUi.dp(activity, 16), PremiumUi.dp(activity, 12),
                    PremiumUi.dp(activity, 16), PremiumUi.dp(activity, 12));
            plate.setMinimumHeight(PremiumUi.dp(activity, 96));
        }

        Button button(String label) { return button(label, false); }

        Button button(String label, boolean primary) {
            // Exhibit hairline row, never a gold slab and never the
            // stock Material button: primary (commit/reveal) is the
            // cream row, secondary the muted row; gold 0 here, gold
            // once stays on the reader way-on.
            Button b = TrequoUi.actionButton(new Button(activity),
                    visibleWords(label, 4), false,
                    TrequoTheme.TEXT, () -> { });
            ExhibitRoom.exhibitCta(b,
                    primary ? PremiumUi.CREAM : TrequoTheme.TEXT,
                    primary ? PremiumUi.CREAM : PremiumUi.HAIRLINE, false);
            if (label != null && !visibleWords(label, 4).equals(label.trim())) {
                b.setContentDescription(label);
            }
            wholeWords(b);
            b.setMinHeight(PremiumUi.dp(activity, MIN_TARGET_DP));
            b.setMinimumHeight(PremiumUi.dp(activity, MIN_TARGET_DP));
            if (primary) entrance(b, 80);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = PremiumUi.dp(activity, 8);
            b.setLayoutParams(lp);
            return b;
        }

        void add(List<View> order, View v) {
            if (v.getId() == View.NO_ID) v.setId(View.generateViewId());
            root.addView(v);
            order.add(v);
        }

        /** Pin TalkBack order regardless of future layout reordering. */
        void pinTraversal(List<View> order) {
            for (int i = 0; i + 1 < order.size(); i++) {
                order.get(i).setAccessibilityTraversalBefore(order.get(i + 1).getId());
                order.get(i + 1).setAccessibilityTraversalAfter(order.get(i).getId());
            }
        }

        // Deliberate: phase changes (commit/reveal) move TalkBack focus to the new phase's
        // heading/action so the stepped flow is followable without hunting.
        @android.annotation.SuppressLint("AccessibilityFocus")
        void focus(View v) {
            v.setFocusable(true);
            v.setFocusableInTouchMode(true);
            v.requestFocus();
            v.performAccessibilityAction(
                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
        }
    }
}
