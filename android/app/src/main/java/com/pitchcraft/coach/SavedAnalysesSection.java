package com.pitchcraft.coach;

import android.app.Dialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * "Saved analyses" on Profile (mockup "Profile"): the moments the coach saved from Analyse, newest first, each with
 * its evidence lines and their Measured or Detected labels. Shown only once something is saved, so Profile stays
 * quiet until there is proof to show.
 *
 * <p>Partial #4 (23 Dec 2026): a saved finding is tappable. The card is
 * one TalkBack stop (title, status, note, and what double-tap does)
 * and opens the settle sheet: confirm/refute an open finding, or
 * reopen/flip a settled one, with an explicit keep-as-is exit that
 * writes nothing. The verdict persists through
 * {@link SavedAnalysisStore#setStatus}, which stamps the revisit, so
 * settling also clears the finding from the revisit queue. Opening
 * the sheet alone stamps nothing — looking is not settling.
 */
final class SavedAnalysesSection {
    private static final int SHOWN = 3;
    /** Touch floor for the card and every sheet action. */
    private static final int TOUCH_MIN_DP = 48;

    private SavedAnalysesSection() {
    }

    static void render(MainActivity a) {
        KeyValueStore kv = new StoreKeyValue(a.store);
        SavedAnalysisStore store = new SavedAnalysisStore(kv);
        List<SavedAnalysisStore.Saved> saved = store.all();
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        if (saved.isEmpty()) return;
        LinearLayout.LayoutParams head = new LinearLayout.LayoutParams(-1, -2);
        head.topMargin = PremiumUi.dp(a, 20);
        a.body.addView(AnalyseUi.kicker(a, "SAVED ANALYSES"), head);
        int shown = Math.min(SHOWN, saved.size());
        for (int i = 0; i < shown; i++) {
            a.body.addView(card(a, store, saved.get(i)), cardParams(a));
        }
        int due = store.revisitQueue(System.currentTimeMillis()).size();
        if (due > 0) {
            View revisit = AnalyseUi.body(a, german
                    ? due + " offene Befunde warten auf Wiedervorlage (älteste zuerst)."
                    : due + " open finding(s) due a revisit (oldest first).", true);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.topMargin = PremiumUi.dp(a, 6);
            a.body.addView(revisit, rlp);
        }
        View export = AnalyseUi.secondary(a,
                german ? "Befunde exportieren (JSON)" : "Export findings (JSON)",
                () -> CoachingExportShare.shareTextFile(a, "trequo-findings.json",
                        store.exportJson(),
                        german ? "Befunde exportieren" : "Export findings"));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = PremiumUi.dp(a, 8);
        a.body.addView(export, elp);
        if (saved.size() > shown) {
            View more = AnalyseUi.body(a, "+" + (saved.size() - shown) + " more saved analyses", true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = PremiumUi.dp(a, 6);
            a.body.addView(more, lp);
        }
    }

    private static LinearLayout.LayoutParams cardParams(MainActivity a) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 8);
        return lp;
    }

    /** One finding card: the whole card is the settle target. */
    private static LinearLayout card(MainActivity a, SavedAnalysisStore store,
                                     SavedAnalysisStore.Saved s) {
        LinearLayout card = TrequoUi.card(a);
        card.addView(TrequoUi.text(a, s.matchTitle, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        String meta = (s.momentLabel.isEmpty() ? "" : s.momentLabel + " · ") + basisText(s.basis) + " · "
                + new SimpleDateFormat("d MMM yyyy", Locale.UK).format(new Date(s.savedAt));
        card.addView(TrequoUi.text(a, meta, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        card.addView(TrequoUi.text(a, s.note, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        String statusLine = a.getString(R.string.finding_status_line, statusLabel(a, s.status))
                + (s.metricId.isEmpty() ? "" : " · " + s.metricId)
                + (s.nextCheck.isEmpty() ? ""
                        : " · " + a.getString(R.string.finding_next_check, s.nextCheck));
        card.addView(TrequoUi.text(a, statusLine, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_MUTED, false));
        for (String line : s.evidenceLines) {
            card.addView(TrequoUi.text(a, line, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false));
        }
        boolean settled = SavedAnalysisStore.isSettled(s.status);
        card.addView(TrequoUi.text(a,
                a.getString(settled ? R.string.finding_tap_reopen
                        : R.string.finding_tap_settle),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, true));
        card.setTag("saved-finding-" + s.id);
        card.setMinimumHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        card.setClickable(true);
        card.setFocusable(true);
        TrequoA11y.buttonRole(card);
        TrequoTheme.pressFeedback(card);
        // One TalkBack stop: title, verdict, note, and the double-tap
        // outcome; the visible children are not read out again.
        TrequoA11y.oneStop(card, a.getString(
                settled ? R.string.finding_card_cd_settled
                        : R.string.finding_card_cd,
                s.matchTitle, statusLabel(a, s.status), s.note));
        card.setOnClickListener(v -> showSettleSheet(a, store, s));
        return card;
    }

    /**
     * Settle sheet for one finding: the note, its next check and the
     * evidence as saved, then the verdicts allowed from its current
     * status ({@link SavedAnalysisStore#allowedTransitions}) plus a
     * keep-as-is exit. Back/outside-tap dismiss writes nothing.
     */
    private static void showSettleSheet(MainActivity a, SavedAnalysisStore store,
                                        SavedAnalysisStore.Saved s) {
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(TrequoUi.text(a,
                a.getString(R.string.finding_status_line, statusLabel(a, s.status)),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true));
        content.addView(TrequoUi.text(a, s.note, TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false));
        if (!s.nextCheck.isEmpty()) {
            content.addView(TrequoUi.text(a,
                    a.getString(R.string.finding_next_check, s.nextCheck),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false));
        }
        for (String line : s.evidenceLines) {
            content.addView(TrequoUi.text(a, line, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false));
        }
        boolean settled = SavedAnalysisStore.isSettled(s.status);
        TextView prompt = TrequoUi.text(a,
                a.getString(settled ? R.string.finding_sheet_prompt_settled
                        : R.string.finding_sheet_prompt_open),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
        LinearLayout.LayoutParams promptLp = new LinearLayout.LayoutParams(-1, -2);
        promptLp.topMargin = PremiumUi.dp(a, 12);
        promptLp.bottomMargin = PremiumUi.dp(a, 8);
        content.addView(prompt, promptLp);

        final Dialog[] holder = new Dialog[1];
        List<String> transitions = SavedAnalysisStore.allowedTransitions(s.status);
        for (int i = 0; i < transitions.size(); i++) {
            final String next = transitions.get(i);
            String label = actionLabel(a, s.status, next);
            Runnable apply = () -> {
                if (holder[0] != null) holder[0].dismiss();
                applyVerdict(a, store, s, next);
            };
            TextView action = i == 0
                    ? TrequoUi.primaryButton(a, label, apply)
                    : TrequoUi.secondaryButton(a, label, apply);
            action.setTag("finding-action-" + next);
            action.setContentDescription(a.getString(
                    R.string.finding_action_cd, label, s.matchTitle));
            action.setMinHeight(Math.max(action.getMinimumHeight(),
                    PremiumUi.dp(a, TOUCH_MIN_DP)));
            content.addView(action, new LinearLayout.LayoutParams(-1, -2));
        }
        String keepText = keepLabel(a, s.status);
        TextView keep = TrequoUi.secondaryButton(a, keepText,
                () -> {
                    if (holder[0] != null) holder[0].dismiss();
                });
        keep.setTag("finding-action-keep");
        keep.setContentDescription(a.getString(R.string.finding_action_cd,
                keepText, s.matchTitle));
        keep.setMinHeight(Math.max(keep.getMinimumHeight(),
                PremiumUi.dp(a, TOUCH_MIN_DP)));
        content.addView(keep, new LinearLayout.LayoutParams(-1, -2));

        Dialog dialog = PremiumShell.sheet(a, s.matchTitle, content);
        holder[0] = dialog;
        dialog.show();
    }

    /**
     * Persist the verdict, re-render Profile so the card, revisit
     * count and export all read the new state, then announce the
     * outcome. A finding deleted since render changes nothing and
     * says so instead of pretending the verdict landed.
     */
    private static void applyVerdict(MainActivity a, SavedAnalysisStore store,
                                     SavedAnalysisStore.Saved s, String next) {
        boolean done = store.setStatus(s.id, next, System.currentTimeMillis());
        a.showPage("profile");
        if (!done) {
            ActivityStage.banner(a, a.getString(R.string.finding_done_failed), true);
            return;
        }
        int message = SavedAnalysisStore.STATUS_CONFIRMED.equals(next)
                ? R.string.finding_done_confirmed
                : SavedAnalysisStore.STATUS_REFUTED.equals(next)
                        ? R.string.finding_done_refuted
                        : R.string.finding_done_reopened;
        ActivityStage.banner(a, a.getString(message, s.matchTitle));
    }

    /** Coach-facing label for a stored status; unknown reads as open. */
    static String statusLabel(MainActivity a, String status) {
        if (SavedAnalysisStore.STATUS_CONFIRMED.equals(status)) {
            return a.getString(R.string.finding_status_confirmed);
        }
        if (SavedAnalysisStore.STATUS_REFUTED.equals(status)) {
            return a.getString(R.string.finding_status_refuted);
        }
        return a.getString(R.string.finding_status_open);
    }

    private static String actionLabel(MainActivity a, String from, String next) {
        if (SavedAnalysisStore.STATUS_OPEN.equals(next)) {
            return a.getString(R.string.finding_action_reopen);
        }
        if (SavedAnalysisStore.STATUS_CONFIRMED.equals(next)) {
            return a.getString(SavedAnalysisStore.isSettled(from)
                    ? R.string.finding_action_confirm_instead
                    : R.string.finding_action_confirm);
        }
        return a.getString(SavedAnalysisStore.isSettled(from)
                ? R.string.finding_action_refute_instead
                : R.string.finding_action_refute);
    }

    private static String keepLabel(MainActivity a, String status) {
        if (SavedAnalysisStore.STATUS_CONFIRMED.equals(status)) {
            return a.getString(R.string.finding_action_keep_confirmed);
        }
        if (SavedAnalysisStore.STATUS_REFUTED.equals(status)) {
            return a.getString(R.string.finding_action_keep_refuted);
        }
        return a.getString(R.string.finding_action_keep_open);
    }

    static String basisText(String basis) {
        if ("tracking".equals(basis)) return "from tracking";
        if ("events".equals(basis)) return "from event data";
        return "your note, watched on the official site";
    }
}
