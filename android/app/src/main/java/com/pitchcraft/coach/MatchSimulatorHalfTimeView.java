package com.pitchcraft.coach;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Match Simulator half-time view (Lane 3, Match UI, 2026-12-03).
 *
 * <p>The half-time analysis moment: what the data says so far, what is failing, and ONE
 * adjustment decision the user must DEFEND in a short written note. The note is required —
 * an empty note blocks continuing (the Continue button stays disabled and
 * {@link #tryContinue()} refuses with a banner). The defended note travels back in the
 * {@link SimDecision} so Lane 4's debrief can hold the coach to what they claimed at the time.
 *
 * <p>All numbers come from the stretch log so far and the current {@link MatchState}; xG is
 * always labelled illustrative, and the screen states "Training model — not a prediction".
 * The "what is failing" lines are the engine's exposed principles, named plainly: the
 * Game Model critique of the coach's own model plus what the stretch log shows (rest-defence
 * exposure, the press being played through). Nothing here invents a cause the data does not
 * show.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class MatchSimulatorHalfTimeView extends LinearLayout {
    /** Editorial tokens for this lane: dark editorial, cream text, Antique Gold accent. */
    static final int BG = TrequoTheme.BG;
    static final int CREAM = EditorialUi.CREAM;
    static final int GOLD = EditorialUi.GOLD;
    static final int RED = TrequoTheme.ERROR;

    interface OnContinueListener {
        void onContinue(SimDecision decision);
    }

    private final Context context;
    private final boolean german;
    private final SimMoment moment;
    private final OnContinueListener listener;
    private final EditText noteEdit;
    private final TextView continueButton;
    private final List<LinearLayout> optionCards = new ArrayList<>();
    private String selectedOptionId = null;

    MatchSimulatorHalfTimeView(Context context, MatchState state, SimMoment moment,
                               List<SimStretch> logSoFar, List<String> failingPrinciples,
                               OnContinueListener listener) {
        super(context);
        this.context = context;
        this.german = AppLanguage.german(context);
        this.moment = moment;
        this.listener = listener;
        setOrientation(VERTICAL);
        int pad = TrequoTheme.space(context, 4);
        setPadding(pad, pad, pad, pad);
        setBackground(null);

        // Interval room (matchlab11): muted label, huge serif
        // title, next step in words, uncertainty plaque ABOVE
        // every figure, score as plaque -- not three stacked
        // cards with the honesty line buried under the data.
        addView(MatchLabExhibit.label(context, SimGuidedChrome.halfTimeKicker(german)));
        addView(MatchLabExhibit.displayHead(context, SimGuidedChrome.halfTimeTitle(german)));
        addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.halfWord("nextStep", german),
                SimGuidedChrome.halfTimeSub(german)));
        addView(MatchLabExhibit.uncertaintyPlaque(context, german,
                MatchLabExhibit.halfWord("readBody", german)));
        addView(MatchLabExhibit.chainStrip(context, german));
        addView(MatchLabExhibit.capabilityPlaque(context, german));
        addView(MatchLabExhibit.scorePlaque(context,
                MatchSimulatorChrome.you(german),
                state.goalsFor + " \u2013 " + state.goalsAgainst,
                MatchSimulatorChrome.opponent(german),
                state.minute + "' \u00b7 "
                        + MatchLabExhibit.halfWord("readLabel", german),
                MatchLabExhibit.halfWord("figuresSpoken", german)
                        + ": " + state.goalsFor + " \u2013 "
                        + state.goalsAgainst + ", " + state.minute + "'"));

        // ---- What the data says so far ----
        LinearLayout data = MatchLabExhibit.plaque(context);
        data.addView(MatchLabExhibit.head(context, SimGuidedChrome.dataHead(german)));
        int triggersFor = sumTriggersFor(logSoFar);
        int triggersAgainst = sumTriggersAgainst(logSoFar);
        int exposed = sumRestDefenceExposed(logSoFar);
        data.addView(row(SimGuidedChrome.triggersRow(german), String.valueOf(triggersFor)));
        data.addView(row(SimGuidedChrome.playedThroughRow(german), String.valueOf(triggersAgainst)));
        data.addView(row(SimGuidedChrome.restDefenceRow(german), String.valueOf(exposed)
                + (exposed > 0 ? SimGuidedChrome.restDefenceSuffix(german) : "")));
        data.addView(row(SimGuidedChrome.xgRow(german), fmt(sumXgFor(logSoFar)) + " – " + fmt(sumXgAgainst(logSoFar))));
        data.addView(row(MatchSimulatorChrome.momentumWord(german), fmt(state.momentum)));
        data.addView(row(SimGuidedChrome.fatigueRow(german), String.valueOf(state.fatigueFor) + " / " + String.valueOf(state.fatigueAgainst)));
        data.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.uncertaintyLabel(german),
                SimGuidedChrome.xgNote(german)));
        addView(data);

        // ---- What is failing ----
        LinearLayout failing = MatchLabExhibit.plaque(context);
        failing.addView(MatchLabExhibit.head(context, SimGuidedChrome.failingHead(german)));
        if (failingPrinciples == null || failingPrinciples.isEmpty()) {
            failing.addView(MatchLabExhibit.emptyPlaque(context,
                    SimGuidedChrome.failingHead(german),
                    SimGuidedChrome.failingEmpty(german)));
        } else {
            for (int i = 0; i < failingPrinciples.size(); i++) {
                failing.addView(MatchLabExhibit.indexRow(context,
                        String.format(java.util.Locale.US, "%02d", i + 1),
                        failingPrinciples.get(i), "", false));
            }
        }
        addView(failing);

        // ---- One adjustment, defended ----
        LinearLayout adjust = MatchLabExhibit.plaque(context);
        adjust.addView(MatchLabExhibit.head(context, SimGuidedChrome.adjustHead(german)));
        adjust.addView(MatchLabExhibit.head(context, moment != null && moment.title != null ? moment.title : SimGuidedChrome.adjustFallback(german)));
        if (moment != null && moment.situation != null && !moment.situation.isEmpty()) {
            adjust.addView(MatchLabExhibit.plaqueLine(context,
                    MatchLabExhibit.halfWord("readLabel", german),
                    moment.situation));
        }
        if (moment != null && moment.options != null) {
            int optionIndex = 0;
            for (SimOption o : moment.options) {
                if (o == null) continue;
                optionIndex++;
                boolean isSub = MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS.equals(o.id);
                boolean subExhausted = isSub && state != null && state.subsUsed >= MatchSimulatorScreen.MAX_SUBS;
                LinearLayout card = MatchSimulatorOptionCard.optionCard(context, o, isSub,
                        subExhausted, String.format(java.util.Locale.US, "%02d", optionIndex));
                card.setTag("sim.halftime.option." + o.id);
                TextView chosen = MatchLabExhibit.label(context,
                        MatchLabExhibit.halfWord("selected", german));
                chosen.setTag("sim.halftime.selectedWord");
                chosen.setVisibility(View.GONE);
                card.addView(chosen);
                final String id = o.id;
                if (!subExhausted) {
                    card.setOnClickListener(v -> {
                        selectedOptionId = id;
                        refreshOptionCards();
                        refreshContinue();
                    });
                }
                optionCards.add(card);
                adjust.addView(card);
            }
        }
        adjust.addView(MatchLabExhibit.label(context,
                MatchLabExhibit.halfWord("defendLabel", german)));
        adjust.addView(MatchLabExhibit.head(context,
                SimGuidedChrome.defendHead(german)));
        noteEdit = new EditText(context);
        noteEdit.setHint(SimGuidedChrome.noteHint(german));
        noteEdit.setContentDescription(noteEdit.getContext().getString(R.string.cd_defend_change_required));
        noteEdit.setHintTextColor(TrequoTheme.TEXT_MUTED);
        noteEdit.setTextColor(CREAM);
        noteEdit.setTextSize(TrequoTheme.TEXT_BODY);
        noteEdit.setMinLines(3);
        noteEdit.setBackground(MatchLabExhibit.hairlineBottom(context));
        int ip = TrequoTheme.space(context, 3);
        noteEdit.setPadding(0, ip, 0, ip);
        noteEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { refreshContinue(); }
        });
        adjust.addView(noteEdit);
        adjust.addView(MatchLabExhibit.plaqueLine(context,
                MatchLabExhibit.halfWord("blockedWord", german),
                SimGuidedChrome.noteRequired(german)));
        continueButton = MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(context, SimGuidedChrome.continueButton(german), this::tryContinue));
        continueButton.setTag("sim.halftime.continue");
        continueButton.setEnabled(false);
        continueButton.setAlpha(0.45f);
        adjust.addView(continueButton);
        addView(adjust);
        refreshOptionCards();
    }

    private LinearLayout row(String label, String value) {
        // Data as plaque line; one TalkBack stop per fact.
        return MatchLabExhibit.dataRow(context, label, value);
    }

    private void refreshOptionCards() {
        for (LinearLayout card : optionCards) {
            String tag = String.valueOf(card.getTag());
            boolean sel = selectedOptionId != null && tag.endsWith("." + selectedOptionId);
            MatchLabExhibit.rowChrome(card, sel);
            for (int i = 0; i < card.getChildCount(); i++) {
                View child = card.getChildAt(i);
                if ("sim.halftime.selectedWord".equals(child.getTag())) {
                    child.setVisibility(sel ? View.VISIBLE : View.GONE);
                }
            }
            // Selection was colour/border only; carry it in the description too.
            CharSequence desc = card.getContentDescription();
            String base = desc == null ? "" : desc.toString()
                    .replace(SimGuidedChrome.selectedCommaSuffix(german), "");
            card.setContentDescription(sel
                    ? base + SimGuidedChrome.selectedCommaSuffix(german) : base);
        }
    }

    private void refreshContinue() {
        boolean ok = canContinue();
        continueButton.setEnabled(ok);
        continueButton.setAlpha(ok ? 1f : 0.45f);
    }

    /** The defended note as typed, trimmed. Empty until the user writes something. */
    String defendedNote() {
        return noteEdit.getText() == null ? "" : noteEdit.getText().toString().trim();
    }

    /** True only when an adjustment is picked and the note is non-empty. */
    boolean canContinue() {
        return selectedOptionId != null && !defendedNote().isEmpty();
    }

    /**
     * Fires the listener with the defended decision when allowed; otherwise blocks with a
     * banner and returns false. The screen treats false as "stay on half-time".
     */
    boolean tryContinue() {
        if (selectedOptionId == null) {
            PremiumUi.toast(context, SimGuidedChrome.toastPickFirst(german));
            return false;
        }
        if (defendedNote().isEmpty()) {
            PremiumUi.toast(context, SimGuidedChrome.toastDefendFirst(german));
            return false;
        }
        if (listener != null) {
            listener.onContinue(new SimDecision(moment == null ? "" : moment.id, selectedOptionId, defendedNote()));
        }
        return true;
    }

    EditText noteEdit() {
        return noteEdit;
    }

    String selectedOptionId() {
        return selectedOptionId;
    }

    List<LinearLayout> optionCards() {
        return new ArrayList<>(optionCards);
    }

    // ---- Stretch-log sums (package-private for tests) ----
    static int sumTriggersFor(List<SimStretch> log) {
        int n = 0;
        if (log != null) for (SimStretch s : log) if (s != null) n += s.triggersFor;
        return n;
    }

    static int sumTriggersAgainst(List<SimStretch> log) {
        int n = 0;
        if (log != null) for (SimStretch s : log) if (s != null) n += s.triggersAgainst;
        return n;
    }

    static int sumRestDefenceExposed(List<SimStretch> log) {
        int n = 0;
        if (log != null) for (SimStretch s : log) if (s != null) n += s.restDefenceExposed;
        return n;
    }

    static double sumXgFor(List<SimStretch> log) {
        double n = 0;
        if (log != null) for (SimStretch s : log) if (s != null) n += s.xgIllustrativeFor;
        return n;
    }

    static double sumXgAgainst(List<SimStretch> log) {
        double n = 0;
        if (log != null) for (SimStretch s : log) if (s != null) n += s.xgIllustrativeAgainst;
        return n;
    }

    /** Formats a number without a trailing ".0", so int and double engine fields read the same. */
    static String fmt(Object number) {
        String s = String.valueOf(number);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
