package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Sections split out of {@link GuidedMatchAnalysisScreen} (22 Dec 2026,
 * god-file ceiling): the Lane B question carry-through (the Analyse
 * question follows into the guided session, highlights its phases, and
 * decides the next action — it is not just stored) and the event-data
 * leaderboards. Behaviour and copy are the screen's own, moved verbatim;
 * the screen keeps one-line calls. Labels use the plain 13sp semibold
 * label the deprecated PremiumUi kicker already rendered as, so the
 * kicker census does not grow.
 */
final class GuidedMatchSections {

    private GuidedMatchSections() {
    }

    /** The coach's Analyse question, carried into the guided session. */
    static void questionCard(MainActivity a, KeyValueStore kv) {
        AnalyseJourney.Question question = AnalyseJourney.question(
                kv.get(AnalyseJourney.QUESTION_KEY, ""));
        if (question == null) return;
        LinearLayout qCard = plainSection(a);
        qCard.addView(label(a,
                a.getString(R.string.al_your_question).toUpperCase(Locale.ROOT)));
        qCard.addView(title(a, question.label(a), 22));
        qCard.addView(body(a, a.getString(R.string.al_question_look_for,
                question.lookFor(a), question.interpret(a))));
    }

    /** Question-driven next step inside the report section. */
    static void nextStep(MainActivity a, KeyValueStore kv, LinearLayout next,
                         int reads, boolean hasData) {
        AnalyseJourney.Next questionNext = AnalyseJourney.nextAfterEvidence(a,
                kv.get(AnalyseJourney.QUESTION_KEY, ""), reads, hasData);
        next.addView(label(a,
                a.getString(R.string.al_next_step).toUpperCase(Locale.ROOT)));
        next.addView(body(a, questionNext.title + " " + questionNext.body));
        if (!"guidedmatch".equals(questionNext.route)) {
            next.addView(spaced(a, MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a, questionNext.actionLabel,
                    () -> a.showPage(questionNext.route)))));
        }
    }

    /** Star the phase the coach's question asks about. */
    static void highlightIfAsked(MainActivity a, KeyValueStore kv,
                                 LinearLayout card, String phaseId) {
        if (AnalyseJourney.highlightsPhase(
                kv.get(AnalyseJourney.QUESTION_KEY, ""), phaseId)) {
            card.addView(label(a, a.getString(R.string.al_your_question)
                    + " \u00b7 " + MatchLabExhibit.guidedWord(
                            "selected", german())));
        }
    }

    /** Question-driven next step on the feedback screen. */
    static void feedbackNext(MainActivity a, KeyValueStore kv, LinearLayout nextCard,
                             int reads, boolean hasData) {
        AnalyseJourney.Next feedbackNext = AnalyseJourney.nextAfterEvidence(a,
                kv.get(AnalyseJourney.QUESTION_KEY, ""), reads, hasData);
        nextCard.addView(title(a, feedbackNext.title, 20));
        nextCard.addView(body(a, feedbackNext.body));
        nextCard.addView(spaced(a, MatchLabExhibit.restylePlaqueAction(TrequoUi.primaryButton(a, feedbackNext.actionLabel,
                () -> a.showPage(feedbackNext.route)))));
    }

    /** Top pressers / progressive carriers / progressive passers for one team, from the stored events. */
    static void leaderboards(MainActivity a, LinearLayout card,
                             StatsBombStore.Match data, int boardTeam,
                             Runnable toggleTeam) {
        if (data == null || data.events == null || data.events.isEmpty()) return;
        final String home = data.homeTeam == null ? "" : data.homeTeam;
        final String away = data.awayTeam == null ? "" : data.awayTeam;
        if (home.isEmpty() || away.isEmpty()) return;
        final String team = boardTeam == 0 ? home : away;
        LinearLayout droveHead = new LinearLayout(a);
        droveHead.setOrientation(LinearLayout.VERTICAL);
        droveHead.addView(MatchLabExhibit.label(a,
                MatchLabExhibit.guidedWord("figuresSpoken", german())));
        droveHead.addView(MatchLabExhibit.head(a,
                a.getString(R.string.gm_who_drove)));
        card.addView(droveHead);
        card.addView(MatchLabExhibit.restylePlaqueAction(TrequoUi.secondaryButton(a,
                a.getString(R.string.gm_board_toggle, team, boardTeam == 0 ? away : home),
                toggleTeam)));
        View[] boards = {
                MatchInsightViews.leaderboard(a, a.getString(R.string.gm_most_pressures),
                        StatsBombAnalysis.topPressers(data.events, team, 3)),
                MatchInsightViews.leaderboard(a, a.getString(R.string.gm_progressive_carries),
                        StatsBombAnalysis.topProgressiveCarriers(data.events, team, 3)),
                MatchInsightViews.leaderboard(a, a.getString(R.string.gm_progressive_passes),
                        StatsBombAnalysis.topProgressivePassers(data.events, team, 3))};
        boolean any = false;
        for (View b : boards) {
            if (b == null) continue;
            any = true;
            card.addView(spaced(a, b));
        }
        if (!any) card.addView(body(a, a.getString(R.string.gm_no_ranked, team)));
        card.addView(body(a, a.getString(R.string.gm_counts_body, data.truncated ? a.getString(R.string.gm_counts_trimmed) : "")));
    }

    // ------------------------------------------------------------ pieces
    // Same builders the screen uses, so the moved sections render identically.

    private static boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    private static TextView label(MainActivity a, String value) {
        return MatchLabExhibit.label(a, value);
    }

    private static LinearLayout plainSection(MainActivity a) {
        LinearLayout box = MatchLabExhibit.plaque(a);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 14);
        a.body.addView(box, lp);
        return box;
    }

    private static View spaced(MainActivity a, View view) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, 10);
        view.setLayoutParams(lp);
        return view;
    }

    private static TextView title(MainActivity a, String value, float size) {
        TextView t = EditorialUi.text(a, value, size, EditorialUi.CREAM);
        t.setTypeface(EditorialUi.display(a));
        t.setEllipsize(null);
        return t;
    }

    private static TextView body(MainActivity a, String value) {
        TextView t = EditorialUi.body(a, value, 14,
                TrequoTheme.TEXT_SECONDARY);
        t.setEllipsize(null);
        return t;
    }
}
