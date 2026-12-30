package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Visual daily session debrief (feedback loop, Lane E, 3 Dec 2026).
 *
 * <p>MERGE (Job 4, 6 Dec 2026): on main this class was named SessionDebriefView; the redesign
 * (ui-ux-transformation) added a different class of the same name (the editor's verdict page,
 * pinned by SessionDebriefViewTest). Renamed here so both survive; behaviour unchanged.</p>
 *
 * <p>Show it, don't write a wall of text. One screen, one-line labels only:</p>
 * <ul>
 *   <li>the session headline ("Session 7/10 · 4 exercises"),</li>
 *   <li>the four rubric domains as a radar — Lane C's {@link FeedbackRubricView}, fed with
 *       this session's mean scores: its radius IS the 0-10 score, and it says so. The
 *       competency radar ({@code CompetencyRadarView}) is deliberately NOT used here: it
 *       plots evidence coverage and its caption says the radius is not a score, so drawing
 *       rubric means on it would mislabel the shape. Per-domain bars underneath carry the
 *       numbers,</li>
 *   <li>each bar labelled with its delta vs the last session ("+1 vs last session",
 *       "same as last session", "first session"), coloured by the semantic tokens:
 *       {@link TrequoTheme#SUCCESS} improved, {@link TrequoTheme#WARNING} declined,</li>
 *   <li>one data-verdict line ("Data · 2 confirmed · 1 challenged · 1 unavailable"),</li>
 *   <li>the next-session focus: the weakest domains and their recommended exercise types,
 *       with a "Start next session" button when the caller supplies the action.</li>
 * </ul>
 *
 * <p>Visual language is the app's own editorial language, not a new one: cream text
 * ({@link TrequoTheme#TEXT} / {@link TrequoTheme#TEXT_SECONDARY}) on the dark ink surfaces,
 * the current accent for fills and section labels — gold when the amber palette is selected —
 * and {@link TrequoTheme} type and spacing tokens throughout. No score is invented: a session
 * with no rubric results shows "No rubric scores" and no radar, and a first session says
 * "first session" instead of a delta.</p>
 *
 * <p>Wiring (12 Dec 2026): {@link #build} is shown read-only on the immersive
 * session's Finish closing page ({@code ImmersivePhaseSession.showDebrief}), under
 * {@code DebriefPlanView}'s today-debrief, for the most recent scored session in
 * the portfolio history. {@link #finishAndShow} / {@link #finishAndShowFromStore}
 * remain for flows that actually produce rubric loop results — they record the
 * debrief in the portfolio and show this view as an overlay. The immersive lesson
 * must not call them: it produces retrieval evidence only, and recording its
 * empty debrief would pollute the history the deltas compare against.</p>
 */
final class FeedbackLoopDebriefView {
    static final String TAG = "session-debrief";
    static final String OVERLAY_TAG = "session-debrief-overlay";
    static final String RADAR_TAG = "session-debrief-radar";
    static final String RATINGS_TAG = "session-debrief-ratings";
    static final String BARS_TAG = "session-debrief-bars";
    static final String FOCUS_TAG = "session-debrief-focus";

    private FeedbackLoopDebriefView() {
    }

    /**
     * Builds the debrief card. {@code previous} is the debrief before this one, for the
     * deltas; pass null for a first session. {@code onNextSession} may be null, in which
     * case no "Start next session" button is shown.
     */
    static LinearLayout build(Context c, SessionDebrief debrief, SessionDebrief previous,
                              Runnable onNextSession) {
        LinearLayout card = TrequoUi.card(c);
        card.setTag(TAG);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = TrequoTheme.space(c, 4);
        card.setPadding(pad, pad, pad, pad);

        TextView label = sectionLabel(c, "SESSION DEBRIEF");
        card.addView(label);
        card.addView(headline(c, debrief));
        if (debrief != null && debrief.finishedAt > 0) {
            TextView date = TrequoUi.text(c,
                    java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                            .format(new java.util.Date(debrief.finishedAt)),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            card.addView(date);
        }

        if (debrief != null && debrief.hasRubric()) {
            card.addView(radar(c, debrief));
            card.addView(ratingsTable(c, debrief, previous));
            card.addView(bars(c, debrief, previous));
            card.addView(verdictLine(c, debrief));
            card.addView(challengeLines(c, debrief));
        } else {
            TextView empty = TrequoUi.text(c, "No feedback recorded this session.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            empty.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
            card.addView(empty);
        }
        card.addView(focusSection(c, debrief, onNextSession));
        card.setContentDescription(spokenSummary(debrief, previous));
        return card;
    }

    static LinearLayout build(Context c, SessionDebrief debrief, SessionDebrief previous) {
        return build(c, debrief, previous, null);
    }

    /**
     * Full end-of-session step for the session flow: build the debrief from this session's
     * loop results, record it in the portfolio (which also stores the next-session focus),
     * and show it as an overlay on the activity. The "Done" button dismisses the overlay.
     * Returns the debrief that was recorded.
     */
    static SessionDebrief finishAndShow(Activity activity, KeyValueStore store, String sessionId,
                                        List<SessionDebrief.LoopResult> results, long finishedAt,
                                        Runnable onNextSession) {
        SessionDebrief previous = null;
        if (store != null) {
            List<SessionDebrief> history = SessionDebrief.history(store);
            if (!history.isEmpty()) previous = history.get(history.size() - 1);
        }
        SessionDebrief debrief = SessionDebrief.closeSession(store, sessionId, results, finishedAt);
        if (activity == null) return debrief;
        showOverlay(activity, debrief, previous, onNextSession);
        return debrief;
    }

    private static void showOverlay(Activity activity, SessionDebrief debrief,
                                    SessionDebrief previous, Runnable onNextSession) {
        LinearLayout card = build(activity, debrief, previous, onNextSession);
        TextView done = TrequoUi.secondaryButton(activity, "Done", () -> dismiss(activity));
        LinearLayout.LayoutParams doneParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        doneParams.topMargin = TrequoTheme.space(activity, 3);
        card.addView(done, doneParams);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(card);
        FrameLayout overlay = new FrameLayout(activity);
        overlay.setTag(OVERLAY_TAG);
        overlay.setBackgroundColor(TrequoTheme.BG);
        overlay.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ((ViewGroup) ShellInsets.decorView(activity)).addView(overlay,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /**
     * Stored-records variant of {@link #finishAndShow}: same overlay, but the debrief is
     * built from the records Lane C wrote ({@link SessionDebrief#closeSessionFromStore}),
     * for sessions that did not keep the in-memory Lane D results. Verdicts read
     * unavailable on this path (neither stored record carries the data verdict).
     */
    static SessionDebrief finishAndShowFromStore(Activity activity, KeyValueStore store,
                                                 String sessionId, List<String> exerciseIds,
                                                 long sessionStartedAt, long finishedAt,
                                                 Runnable onNextSession) {
        SessionDebrief previous = null;
        if (store != null) {
            List<SessionDebrief> history = SessionDebrief.history(store);
            if (!history.isEmpty()) previous = history.get(history.size() - 1);
        }
        SessionDebrief debrief = SessionDebrief.closeSessionFromStore(
                store, sessionId, exerciseIds, sessionStartedAt, finishedAt);
        if (activity == null) return debrief;
        showOverlay(activity, debrief, previous, onNextSession);
        return debrief;
    }

    static void dismiss(Activity activity) {
        if (activity == null) return;
        ViewGroup decor = (ViewGroup) ShellInsets.decorView(activity);
        for (int i = decor.getChildCount() - 1; i >= 0; i--) {
            if (OVERLAY_TAG.equals(decor.getChildAt(i).getTag())) {
                decor.removeViewAt(i);
                return;
            }
        }
    }

    private static TextView sectionLabel(Context c, String value) {
        TextView label = TrequoUi.text(c, value, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        label.setLetterSpacing(0.12f);
        return label;
    }

    private static TextView headline(Context c, SessionDebrief debrief) {
        String text = debrief == null ? "No session to debrief." : debrief.headline();
        TextView title = TrequoUi.text(c, text, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        title.setIncludeFontPadding(false);
        title.setLineSpacing(0f, 1.06f);
        title.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        return title;
    }

    /**
     * The session's mean rubric scores as a {@link FeedbackRubricView}: four axes, radius is
     * the 0-10 score. The notes are one short label per axis ("Observe 7/10"); the numeric
     * means also sit on the bars below, so nothing here depends on reading the shape alone.
     */
    private static View radar(Context c, SessionDebrief debrief) {
        int[] mean = new int[SessionDebrief.DOMAINS.length];
        String[] notes = new String[SessionDebrief.DOMAINS.length];
        for (int i = 0; i < SessionDebrief.DOMAINS.length; i++) {
            mean[i] = (int) Math.round(debrief.domainMean[i]);
            notes[i] = SessionDebrief.labelFor(i, FeedbackRubricView.german()) + " " + mean[i] + "/10";
        }
        FeedbackRubric.RubricResult result = new FeedbackRubric.RubricResult(
                mean[0], mean[1], mean[2], mean[3], notes[0], notes[1], notes[2], notes[3]);
        LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView caption = TrequoUi.text(c, FeedbackRubricView.captionFor(FeedbackRubricView.german()),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        caption.setLetterSpacing(0.12f);
        caption.setPadding(0, TrequoTheme.space(c, 2), 0, 0);
        wrap.addView(caption);
        FeedbackRubricView radar = new FeedbackRubricView(c, result);
        radar.setTag(RADAR_TAG);
        radar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, PremiumUi.dp(c, 280)));
        wrap.addView(radar);
        return wrap;
    }

    /**
     * The session's domain means as an FM match-report / player-ratings table
     * (transform-session-player, 11 Dec 2026): one row per domain, the mean as a large
     * gold serif numeral, zebra rows, thin purple rules — the same table language as
     * SessionDebriefView's rubric table. The delta vs the last session stays on the
     * bars below (domainLine), so the table carries the rating, not a second copy.
     * The overall mean heads the table. No score is invented: a domain with no mean
     * has no row, and a session with no overall score has no overall row.
     */
    private static View ratingsTable(Context c, SessionDebrief debrief, SessionDebrief previous) {
        LinearLayout table = new LinearLayout(c);
        table.setOrientation(LinearLayout.VERTICAL);
        table.setTag(RATINGS_TAG);
        TextView title = sectionLabel(c, c.getString(R.string.debrief_ratings_title));
        title.setPadding(0, TrequoTheme.space(c, 3), 0, TrequoTheme.space(c, 1));
        table.addView(title);
        java.util.List<View> rows = new java.util.ArrayList<>();
        if (debrief != null && debrief.overallScore() >= 0) {
            rows.add(ratingRow(c, c.getString(R.string.debrief_ratings_overall), debrief.overallScore(),
                    "Session overall: " + debrief.overallScore() + " of 10."));
        }
        if (debrief != null) {
            for (int i = 0; i < SessionDebrief.DOMAINS.length; i++) {
                if (debrief.domainMean[i] < 0) continue;
                int score = (int) Math.round(debrief.domainMean[i]);
                rows.add(ratingRow(c, SessionDebrief.label(i), score, debrief.domainLine(i, previous)));
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) table.addView(AnalyseHubArt.rule(c));
            if (i % 2 == 1) rows.get(i).setBackgroundColor(TrequoTheme.SURFACE_RAISED);
            table.addView(rows.get(i));
        }
        return table;
    }

    /** One ratings row: label left, large gold serif numeral + " / 10" right. */
    private static LinearLayout ratingRow(Context c, String label, int score, String spoken) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        int pad = TrequoTheme.space(c, 2);
        row.setPadding(pad, pad, pad, pad);
        TextView name = TrequoUi.text(c, label.toUpperCase(java.util.Locale.ROOT),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_SECONDARY, true);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView numeral = TrequoUi.text(c, String.valueOf(score),
                TrequoTheme.TEXT_TITLE, TrequoTokens.GOLD, true);
        numeral.setTypeface(TrequoType.display(c));
        row.addView(numeral);
        TextView scale = TrequoUi.text(c, " / 10", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(-2, -2);
        scp.leftMargin = TrequoTheme.space(c, 1);
        row.addView(scale, scp);
        row.setContentDescription(spoken);
        return row;
    }

    private static View bars(Context c, SessionDebrief debrief, SessionDebrief previous) {
        LinearLayout bars = new LinearLayout(c);
        bars.setTag(BARS_TAG);
        bars.setOrientation(LinearLayout.VERTICAL);
        double[] delta = debrief.deltaVs(previous);
        for (int i = 0; i < SessionDebrief.DOMAINS.length; i++) {
            TextView line = TrequoUi.text(c, debrief.domainLine(i, previous),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
            line.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 1));
            bars.addView(line);
            bars.addView(bar(c, (float) (debrief.domainMean[i] / 10.0),
                    deltaColor(delta, i)));
        }
        return bars;
    }

    /** One horizontal bar: gold fill on the raised track, width is the mean over 10. */
    private static View bar(Context c, float fraction, int fillColor) {
        float f = Math.max(0f, Math.min(1f, fraction));
        LinearLayout track = new LinearLayout(c);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(TrequoUi.fill(c, TrequoTheme.SURFACE_RAISED, 3, 0, 0));
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, PremiumUi.dp(c, 8));
        trackParams.bottomMargin = TrequoTheme.space(c, 1);
        track.setLayoutParams(trackParams);
        View fill = new View(c);
        fill.setBackground(TrequoUi.fill(c, fillColor, 3, 0, 0));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, f));
        View rest = new View(c);
        track.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f - f));
        return track;
    }

    private static int deltaColor(double[] delta, int domainIndex) {
        if (delta == null) return TrequoTheme.accent();
        if (delta[domainIndex] >= SessionDebrief.CHANGE_THRESHOLD) return TrequoTheme.SUCCESS;
        if (delta[domainIndex] <= -SessionDebrief.CHANGE_THRESHOLD) return TrequoTheme.WARNING;
        return TrequoTheme.accent();
    }

    private static TextView verdictLine(Context c, SessionDebrief debrief) {
        TextView line = TrequoUi.text(c, debrief.verdictLine(),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        line.setPadding(0, TrequoTheme.space(c, 3), 0, 0);
        return line;
    }

    private static View challengeLines(Context c, SessionDebrief debrief) {
        LinearLayout out = new LinearLayout(c);
        out.setOrientation(LinearLayout.VERTICAL);
        int shown = 0;
        for (String challenge : debrief.challenges) {
            if (shown >= SessionDebrief.MAX_CHALLENGES_SHOWN) break;
            TextView line = TrequoUi.text(c, "Challenge · " + clip(challenge, 120),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
            line.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
            out.addView(line);
            shown++;
        }
        return out;
    }

    private static View focusSection(Context c, SessionDebrief debrief, Runnable onNextSession) {
        LinearLayout section = new LinearLayout(c);
        section.setTag(FOCUS_TAG);
        section.setOrientation(LinearLayout.VERTICAL);
        TextView label = sectionLabel(c, "NEXT SESSION");
        label.setPadding(0, TrequoTheme.space(c, 3), 0, TrequoTheme.space(c, 1));
        section.addView(label);
        if (debrief == null || debrief.focus == null || debrief.focus.isEmpty()) {
            section.addView(TrequoUi.text(c, "No focus yet — finish a scored session first.",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            return section;
        }
        for (String line : debrief.focus.lines(debrief)) {
            section.addView(TrequoUi.text(c, line, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
        }
        for (String type : debrief.focus.exerciseTypes) {
            TextView t = TrequoUi.text(c, "·  " + type,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            t.setPadding(0, 0, 0, TrequoTheme.space(c, 1));
            section.addView(t);
        }
        if (onNextSession != null) {
            TextView start = TrequoUi.primaryButton(c, "Start next session", onNextSession);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.topMargin = TrequoTheme.space(c, 3);
            section.addView(start, params);
        }
        return section;
    }

    private static String spokenSummary(SessionDebrief debrief, SessionDebrief previous) {
        if (debrief == null) return "Session debrief. No session to debrief.";
        StringBuilder out = new StringBuilder("Session debrief. ").append(debrief.headline()).append(". ");
        if (debrief.hasRubric()) {
            for (int i = 0; i < SessionDebrief.DOMAINS.length; i++) {
                out.append(debrief.domainLine(i, previous)).append(". ");
            }
            out.append(debrief.verdictLine()).append(". ");
        }
        if (debrief.focus != null && !debrief.focus.isEmpty()) {
            out.append("Next session focus: ");
            for (String line : debrief.focus.lines(debrief)) out.append(line).append(". ");
        }
        return out.toString();
    }

    private static String clip(String value, int max) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > max ? trimmed.substring(0, max - 1) + "…" : trimmed;
    }

}
