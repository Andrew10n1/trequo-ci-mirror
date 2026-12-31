package com.pitchcraft.coach;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * "Saved findings" on Profile: the moments the coach saved from
 * Analyse, newest first, each with its evidence lines and their
 * Measured or Detected labels. Shown only once something is
 * saved, so Profile stays quiet until there is proof to show.
 *
 * <p>Profile13 (2026-12-30) whole-family redesign: this was the
 * last boxed surface in the family -- an unnumbered English
 * caps kicker in both languages, TrequoUi.card boxes with a
 * small-sans caption stack, English basis/more lines and a UK
 * date under a German room, language read from the device
 * locale instead of the app setting, and a settle sheet of
 * primary/secondary slab buttons. It is now a numbered plaque
 * index under its own exhibit plate (ProfileHub owns the plate
 * numeral): muted numeral, serif match title, italic note
 * whole, hairline, quiet arrow, one TalkBack stop per finding;
 * the settle sheet is plaque doors in the same grammar. Same
 * stored findings, verdicts, tags, spoken labels and routes;
 * no card, no slab, no gold below Exhibit 02.
 *
 * <p>Partial #4 (23 Dec 2026): a saved finding is tappable. The
 * row is one TalkBack stop (title, status, note, and what
 * double-tap does) and opens the settle sheet: confirm/refute
 * an open finding, or reopen/flip a settled one, with an
 * explicit keep-as-is exit that writes nothing. The verdict
 * persists through {@link SavedAnalysisStore#setStatus}, which
 * stamps the revisit, so settling also clears the finding from
 * the revisit queue. Opening the sheet alone stamps nothing --
 * looking is not settling.
 */
final class SavedAnalysesSection {
    private static final int SHOWN = 3;
    /** Touch floor for the row and every sheet door. */
    private static final int TOUCH_MIN_DP = 48;

    private SavedAnalysesSection() {
    }

    /** True once a finding is saved; ProfileHub numbers the
     *  saved-findings plate only then. */
    static boolean hasSaved(MainActivity a) {
        return !new SavedAnalysisStore(
                new StoreKeyValue(a.store)).all().isEmpty();
    }

    static void render(MainActivity a) {
        KeyValueStore kv = new StoreKeyValue(a.store);
        SavedAnalysisStore store = new SavedAnalysisStore(kv);
        List<SavedAnalysisStore.Saved> saved = store.all();
        boolean german = AppLanguage.german(a);
        if (saved.isEmpty()) return;
        LinearLayout index = new LinearLayout(a);
        index.setOrientation(LinearLayout.VERTICAL);
        index.setTag("profile-saved-findings");
        int shown = Math.min(SHOWN, saved.size());
        for (int i = 0; i < shown; i++) {
            index.addView(row(a, store, saved.get(i), i, german));
        }
        a.body.addView(index, new LinearLayout.LayoutParams(-1, -2));
        int due = store.revisitQueue(System.currentTimeMillis()).size();
        if (due > 0) {
            TextView revisit = EditorialUi.italic(a,
                    ProfileDeepExhibit.findingRevisitLine(due, german), ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale), TrequoTheme.TEXT_SECONDARY);
            revisit.setTag("profile-saved-revisit");
            revisit.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
            a.body.addView(revisit,
                    new LinearLayout.LayoutParams(-1, -2));
        }
        a.body.addView(plaqueDoor(a,
                ProfileDeepExhibit.findingExportLabel(german),
                "profile-saved-export",
                ProfileDeepExhibit.findingExportLabel(german),
                () -> CoachingExportShare.shareTextFile(a,
                        "trequo-findings.json", store.exportJson(),
                        german ? "Befunde exportieren"
                                : "Export findings")));
        if (saved.size() > shown) {
            TextView more = EditorialUi.italic(a,
                    ProfileDeepExhibit.findingMoreLine(
                            saved.size() - shown, german), ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale), TrequoTheme.TEXT_SECONDARY);
            more.setTag("profile-saved-more");
            more.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
            a.body.addView(more, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** One finding on the plaque: numeral, serif match title,
     *  italic note whole (wraps at 320/XL/DE, never a caption
     *  stack in a box), meta/status/evidence lines, quiet
     *  arrow, hairline below. The whole row is the settle
     *  target and one TalkBack stop. */
    private static LinearLayout row(MainActivity a,
            SavedAnalysisStore store, SavedAnalysisStore.Saved s,
            int index, boolean german) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        float scale = a.getResources().getConfiguration().fontScale;
        row.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.plaqueRowDp(scale)));
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        TextView numeral = TrequoUi.text(a,
                String.format(Locale.ROOT, "%02d", index + 1), ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale), ProfileHubArt.labelInk(), true);
        numeral.setTypeface(TrequoType.monoMedium(a));
        numeral.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(numeral, new LinearLayout.LayoutParams(
                PremiumUi.dp(a, ProfileDeepExhibit.NUMERAL_WIDTH_DP),
                -2));
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        // Profile23: record title steps at XL like every
        // family door (held out of Profile22); 1.0x unchanged.
        TextView title = TrequoUi.text(a, s.matchTitle,
                ProfileDeepExhibit.doorTitleSp(20, 0, scale),
                TrequoTheme.TEXT, true);
        title.setTypeface(TrequoType.headline(a));
        title.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(title);
        if (!s.note.isEmpty()) {
            TextView note = EditorialUi.italic(a, s.note, ProfileDeepExhibit.bodySp(a.getResources().getConfiguration().fontScale),
                    TrequoTheme.TEXT);
            note.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            note.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(note);
        }
        String meta = (s.momentLabel.isEmpty() ? ""
                : s.momentLabel + " \u00B7 ")
                + ProfileDeepExhibit.findingBasisLine(s.basis, german)
                + " \u00B7 " + new SimpleDateFormat("d MMM yyyy",
                        german ? Locale.GERMAN : Locale.UK)
                        .format(new Date(s.savedAt));
        words.addView(quietLine(a, meta));
        String statusLine = a.getString(R.string.finding_status_line,
                statusLabel(a, s.status))
                + (s.metricId.isEmpty() ? "" : " \u00B7 " + s.metricId)
                + (s.nextCheck.isEmpty() ? ""
                        : " \u00B7 " + a.getString(
                                R.string.finding_next_check,
                                s.nextCheck));
        words.addView(quietLine(a, statusLine));
        for (String line : s.evidenceLines) {
            TextView evidence = EditorialUi.italic(a, line, ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale),
                    TrequoTheme.TEXT_SECONDARY);
            evidence.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            evidence.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(evidence);
        }
        boolean settled = SavedAnalysisStore.isSettled(s.status);
        words.addView(quietLine(a, a.getString(settled
                ? R.string.finding_tap_reopen
                : R.string.finding_tap_settle)));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView arrow = TrequoUi.text(a, "\u203A",
                ProfileDeepExhibit.glyphSp(scale),
                ProfileHubArt.labelInk(), true);
        arrow.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        arrow.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow, new LinearLayout.LayoutParams(-2, -2));
        wrap.addView(row);
        wrap.addView(AnalyseHubArt.rule(a));
        wrap.setTag("saved-finding-" + s.id);
        wrap.setMinimumHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        wrap.setClickable(true);
        wrap.setFocusable(true);
        TrequoA11y.buttonRole(wrap);
        TrequoTheme.pressFeedback(wrap);
        // One TalkBack stop: title, verdict, note, and the
        // double-tap outcome; the visible children are not
        // read out again.
        TrequoA11y.oneStop(wrap, a.getString(
                settled ? R.string.finding_card_cd_settled
                        : R.string.finding_card_cd,
                s.matchTitle, statusLabel(a, s.status), s.note));
        wrap.setOnClickListener(v -> showSettleSheet(a, store, s));
        return wrap;
    }

    /** Italic plaque line, never caption grammar and never
     *  its own TalkBack stop (the row speaks once). */
    private static TextView quietLine(MainActivity a, String text) {
        TextView line = EditorialUi.italic(a, text, ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT_SECONDARY);
        line.setTag("saved-finding-plaque-line");
        line.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        line.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return line;
    }

    /** Plaque door: hairline above, serif label, quiet arrow.
     *  Replaces the export secondary button and the settle
     *  sheet's primary/secondary slabs; tag, spoken label and
     *  48dp floor unchanged. */
    private static LinearLayout plaqueDoor(MainActivity a,
            String label, String tag, String spoken,
            Runnable action) {
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(AnalyseHubArt.rule(a));
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        float scale = a.getResources().getConfiguration().fontScale;
        row.setMinimumHeight(PremiumUi.dp(a,
                Math.max(TOUCH_MIN_DP,
                        ProfileDeepExhibit.plaqueRowDp(scale))));
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        TextView title = TrequoUi.text(a, label,
                ProfileDeepExhibit.doorTitleSp(20, 0, scale),
                TrequoTheme.TEXT, true);
        title.setTypeface(TrequoType.headline(a));
        title.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView arrow = TrequoUi.text(a, "\u203A",
                ProfileDeepExhibit.glyphSp(scale),
                ProfileHubArt.labelInk(), true);
        arrow.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        arrow.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow, new LinearLayout.LayoutParams(-2, -2));
        wrap.addView(row);
        wrap.setTag(tag);
        wrap.setMinimumHeight(PremiumUi.dp(a, TOUCH_MIN_DP));
        wrap.setClickable(true);
        wrap.setFocusable(true);
        TrequoA11y.buttonRole(wrap);
        TrequoTheme.pressFeedback(wrap);
        wrap.setContentDescription(spoken);
        wrap.setOnClickListener(v -> action.run());
        return wrap;
    }

    /**
     * Settle sheet for one finding: the note, its next check and
     * the evidence as saved, then the verdicts allowed from its
     * current status ({@link SavedAnalysisStore#allowedTransitions})
     * plus a keep-as-is exit, as plaque doors. Back/outside-tap
     * dismiss writes nothing.
     */
    private static void showSettleSheet(MainActivity a,
            SavedAnalysisStore store, SavedAnalysisStore.Saved s) {
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(EditorialUi.italic(a,
                a.getString(R.string.finding_status_line,
                        statusLabel(a, s.status)), ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale), TrequoTheme.TEXT_SECONDARY));
        TextView note = EditorialUi.italic(a, s.note, ProfileDeepExhibit.bodySp(a.getResources().getConfiguration().fontScale),
                TrequoTheme.TEXT);
        note.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
        content.addView(note);
        if (!s.nextCheck.isEmpty()) {
            content.addView(EditorialUi.italic(a,
                    a.getString(R.string.finding_next_check,
                            s.nextCheck), ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale), TrequoTheme.TEXT_SECONDARY));
        }
        for (String line : s.evidenceLines) {
            TextView evidence = EditorialUi.italic(a, line, ProfileDeepExhibit.captionSp(a.getResources().getConfiguration().fontScale),
                    TrequoTheme.TEXT_SECONDARY);
            evidence.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            content.addView(evidence);
        }
        boolean settled = SavedAnalysisStore.isSettled(s.status);
        // Profile24: sheet prompt is an italic plaque line,
        // never 14sp sans under the finding title.
        TextView prompt = EditorialUi.italic(a,
                a.getString(settled
                        ? R.string.finding_sheet_prompt_settled
                        : R.string.finding_sheet_prompt_open), ProfileDeepExhibit.bodySp(a.getResources().getConfiguration().fontScale), TrequoTheme.TEXT);
        LinearLayout.LayoutParams promptLp =
                new LinearLayout.LayoutParams(-1, -2);
        promptLp.topMargin = PremiumUi.dp(a, 12);
        promptLp.bottomMargin = PremiumUi.dp(a, 8);
        content.addView(prompt, promptLp);

        final Dialog[] holder = new Dialog[1];
        List<String> transitions =
                SavedAnalysisStore.allowedTransitions(s.status);
        for (int i = 0; i < transitions.size(); i++) {
            final String next = transitions.get(i);
            String label = actionLabel(a, s.status, next);
            Runnable apply = () -> {
                if (holder[0] != null) holder[0].dismiss();
                applyVerdict(a, store, s, next);
            };
            content.addView(plaqueDoor(a, label,
                    "finding-action-" + next,
                    a.getString(R.string.finding_action_cd, label,
                            s.matchTitle),
                    apply), new LinearLayout.LayoutParams(-1, -2));
        }
        String keepText = keepLabel(a, s.status);
        content.addView(plaqueDoor(a, keepText, "finding-action-keep",
                a.getString(R.string.finding_action_cd, keepText,
                        s.matchTitle),
                () -> {
                    if (holder[0] != null) holder[0].dismiss();
                }), new LinearLayout.LayoutParams(-1, -2));

        Dialog dialog = PremiumShell.sheet(a, s.matchTitle, content);
        holder[0] = dialog;
        dialog.show();
    }

    /**
     * Persist the verdict, re-render Profile so the row, revisit
     * count and export all read the new state, then announce the
     * outcome. A finding deleted since render changes nothing and
     * says so instead of pretending the verdict landed.
     */
    private static void applyVerdict(MainActivity a,
            SavedAnalysisStore store, SavedAnalysisStore.Saved s,
            String next) {
        boolean done = store.setStatus(s.id, next,
                System.currentTimeMillis());
        a.showPage("profile");
        if (!done) {
            ActivityStage.banner(a,
                    a.getString(R.string.finding_done_failed), true);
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

    private static String actionLabel(MainActivity a, String from,
            String next) {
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
        return ProfileDeepExhibit.findingBasisLine(basis, false);
    }
}
