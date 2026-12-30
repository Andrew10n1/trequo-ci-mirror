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
 * <p>Accessibility: every interactive target is at least 48dp tall, text is
 * sp and wraps (200% text reflows; self-assessment stacks vertically),
 * TalkBack order is pinned prompt → field → commit → reveal heading →
 * markers → answer → quote → sources → edit → self-assessment via explicit
 * traversal links (child order already matches; links keep it true if the
 * redesign reorders layout), headings are marked via {@link TrequoA11y},
 * focus moves to the Reveal button on commit and to the reveal heading on
 * reveal, and outcome moments punctuate (haptic + announcement, settle only
 * when motion is allowed).
 *
 * <p>Draft text is persisted on every change under the additive key
 * {@code quiz_predict_<itemId>.draft} so rotation/process death mid-typing
 * loses nothing; landing should fold draft access into QuizPredictStore.
 */
final class QuizPredictUi {
    private QuizPredictUi() {
    }

    static final int MIN_TARGET_DP = 48;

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
            // room ground. Gold is spent once on the commit/reveal
            // way-on, never on the frame around the whole section.
            root.setBackground(TrequoUi.fill(activity, TrequoTheme.SURFACE_DEEP, 0,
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

            TextView heading = text(s(QuizPredictStrings.HEADING), 27f);
            heading.setTypeface(TrequoType.headline(activity));
            heading.setTextColor(TrequoTheme.TEXT);
            TrequoA11y.heading(heading);
            add(order, heading);
            // Content is German-primary as authored; label it in the chrome language.
            TextView lang = text(s(QuizPredictStrings.CONTENT_LANGUAGE), 11f);
            lang.setTypeface(TrequoType.monoMedium(activity));
            // Quiet label: untracked, muted. Gold belongs to the one
            // CTA, not the language eyebrow.
            lang.setLetterSpacing(0f);
            lang.setTextColor(TrequoTheme.TEXT_MUTED);
            add(order, lang);
            TextView prompt = text(item.prompt, 19f);
            prompt.setTypeface(TrequoType.headline(activity));
            prompt.setLineSpacing(0, 1.18f);
            add(order, prompt);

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
            TextView label = text(s(QuizPredictStrings.COMMIT_LABEL), 16f);
            add(order, label);
            final EditText field = new EditText(activity);
            ActivityStage.styleInput(field);
            field.setId(View.generateViewId());
            label.setLabelFor(field.getId());
            field.setHint(s(QuizPredictStrings.COMMIT_HINT));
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
            TextView committedHeading = text(s(QuizPredictStrings.COMMITTED_HEADING), 16f);
            TrequoA11y.heading(committedHeading);
            add(order, committedHeading);
            add(order, text(QuizPredictStore.committedText(kv, item.id), 16f));
            add(order, text(s(QuizPredictStrings.COMMITTED_NOTE), 14f));
            String edit = QuizPredictStore.editedText(kv, item.id);
            if (!edit.trim().isEmpty()) {
                add(order, text(s(QuizPredictStrings.EDIT_LABEL), 14f));
                add(order, text(edit, 16f));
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
            TextView revealHeading = text(s(QuizPredictStrings.REVEAL_HEADING), 24f);
            revealHeading.setTypeface(TrequoType.headline(activity));
            revealHeading.setTextColor(TrequoTheme.TEXT);
            TrequoA11y.heading(revealHeading);
            add(order, revealHeading);
            if (rubric == null) {
                add(order, text(s(QuizPredictStrings.UNAVAILABLE), 16f));
                return revealHeading;
            }
            if (item.checkNeeded) add(order, text(s(QuizPredictStrings.CHECK_NEEDED), 14f));
            if (item.accrualExcluded) add(order, text(s(QuizPredictStrings.BLOCKER), 14f));
            if (rubric.synthesisLabelled) {
                // Verbatim label; modelAnswer below is shown unmodified and
                // carries the same label inline where authored.
                add(order, text(s(QuizPredictStrings.SYNTHESIS_LABEL), 14f));
            }
            add(order, text(rubric.modelAnswer, 16f));
            if (!rubric.exactQuote.trim().isEmpty()) {
                add(order, text(s(QuizPredictStrings.QUOTE_LABEL), 14f));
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
            TextView label = text(s(QuizPredictStrings.EDIT_LABEL), 14f);
            add(order, label);
            final EditText field = new EditText(activity);
            ActivityStage.styleInput(field);
            field.setId(View.generateViewId());
            label.setLabelFor(field.getId());
            field.setContentDescription(s(QuizPredictStrings.EDIT_LABEL));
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
            TextView heading = text(s(QuizPredictStrings.SELF_HEADING), 16f);
            TrequoA11y.heading(heading);
            add(order, heading);
            add(order, text(s(QuizPredictStrings.SELF_NOTE), 14f));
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
            add(order, text(s(nextStepKey(item, current)), 15f));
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
            return t;
        }

        Button button(String label) { return button(label, false); }

        Button button(String label, boolean primary) {
            // Premium plate (TrequoUi.actionButton), not the stock Material
            // button; commit/reveal are the screen's one gold action.
            Button b = TrequoUi.actionButton(new Button(activity), label, primary,
                    TrequoTheme.TEXT, () -> { });
            b.setMinHeight(PremiumUi.dp(activity, MIN_TARGET_DP));
            b.setMinimumHeight(PremiumUi.dp(activity, MIN_TARGET_DP));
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
