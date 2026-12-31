package com.pitchcraft.coach;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Full-time report room for a SIMULATED match (matchlab9
 * whole-family redesign, 2026-12-30, base 5a829549): the
 * newspaper card, gold masthead, gold score and gold stats
 * strip are gone. The room speaks the MatchLab exhibit
 * grammar -- muted label, huge cream serif headline, score
 * as plaque, uncertainty/capability plaque in words EN+DE
 * above the figures, data only as plaque lines, events as a
 * numbered index, the record as plaque lines, gold nowhere
 * (it stays the selected decision row only). Nothing here
 * is a real match: the report is labelled simulated on
 * every read, and every xG number is the engine's
 * illustrative training number, withheld rather than
 * invented where the data cannot carry a verdict. Same
 * strings, tags, handler and counted values as before.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class MatchdayReportView extends LinearLayout {
    static final int BG = TrequoTheme.BG;
    static final int CREAM = EditorialUi.CREAM;
    static final int GOLD = EditorialUi.GOLD;

    MatchdayReportView(Context context, MatchState state, List<SimStretch> log,
                       List<SimDecision> decisions, String teamTalkLabel, String dateLine,
                       Runnable onDebrief) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(0, PremiumUi.dp(context, 16), 0,
                PremiumUi.dp(context, 16));
        setBackground(MatchLabExhibit.hairlineTop(context));
        setTag("sim.report");
        boolean german = AppLanguage.german(context);

        MatchdayReport.Stats stats = MatchdayReport.summarise(log,
                state == null ? 0 : state.goalsFor,
                state == null ? 0 : state.goalsAgainst,
                state == null ? 0 : state.subsUsed,
                state == null ? 0 : state.momentum);

        addView(MatchLabExhibit.label(context, "Trequo"));
        addView(MatchLabExhibit.label(context,
                context.getString(R.string.matchday_spieltag,
                        dateLine == null ? "" : dateLine)));
        addView(MatchLabExhibit.label(context,
                context.getString(R.string.report_kicker)));
        addView(MatchLabExhibit.displayHead(context,
                headlineFor(context, stats)));

        addView(MatchLabExhibit.chainStrip(context, german));
        addView(MatchLabExhibit.capabilityPlaque(context, german));
        addView(MatchLabExhibit.uncertaintyPlaque(context, german,
                MatchLabExhibit.fullTimeWord("reportState", german)));
        addView(MatchLabExhibit.scorePlaque(context,
                context.getString(R.string.report_row_score),
                stats.goalsFor + " – " + stats.goalsAgainst,
                MatchdayReport.resultLetter(stats),
                context.getString(R.string.report_simulated),
                context.getString(R.string.report_row_score) + " "
                        + stats.goalsFor + " – " + stats.goalsAgainst
                        + ". " + context.getString(
                                R.string.report_simulated)));
        addView(statsPlaque(context, stats));

        LinearLayout events = MatchLabExhibit.plaque(context);
        events.addView(MatchLabExhibit.head(context,
                context.getString(R.string.report_events_title)));
        if (stats.events.isEmpty()) {
            events.addView(MatchLabExhibit.plaqueLine(context, null,
                    "—"));
        } else {
            for (SimEvent e : stats.events) {
                events.addView(MatchLabExhibit.indexRow(context,
                        e.minute + "'",
                        e.text == null ? "" : e.text, "", false));
            }
        }
        addView(events);

        LinearLayout record = MatchLabExhibit.plaque(context);
        record.addView(MatchLabExhibit.head(context,
                context.getString(R.string.report_talk_title)));
        record.addView(MatchLabExhibit.plaqueLine(context, null,
                teamTalkLabel == null || teamTalkLabel.isEmpty()
                        ? context.getString(R.string.report_talk_none)
                        : teamTalkLabel));
        record.addView(MatchLabExhibit.head(context,
                context.getString(R.string.report_halftime_title)));
        String note = defendedHalfTimeNote(decisions);
        if (note == null) {
            record.addView(MatchLabExhibit.plaqueLine(context, null,
                    context.getString(R.string.report_halftime_none)));
        } else {
            record.addView(MatchLabExhibit.plaqueLine(context,
                    context.getString(
                            R.string.report_halftime_note_label),
                    "“" + note + "”"));
        }
        addView(record);

        TextView debrief = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.primaryButton(context,
                        context.getString(R.string.report_debrief),
                        onDebrief));
        debrief.setTag("sim.fulltime.debrief");
        addView(debrief);
    }

    /** Headline for the report, localised; the key comes from the pure report logic. */
    static String headlineFor(Context context, MatchdayReport.Stats stats) {
        switch (MatchdayReport.headlineKey(stats)) {
            case MatchdayReport.HEADLINE_WIN_CLEAN: return context.getString(R.string.report_headline_win_clean);
            case MatchdayReport.HEADLINE_WIN_OPEN: return context.getString(R.string.report_headline_win_open);
            case MatchdayReport.HEADLINE_DRAW_HELD: return context.getString(R.string.report_headline_draw_held);
            case MatchdayReport.HEADLINE_DRAW_LEAKED: return context.getString(R.string.report_headline_draw_leaked);
            case MatchdayReport.HEADLINE_LOSS_EXPOSED: return context.getString(R.string.report_headline_loss_exposed);
            case MatchdayReport.HEADLINE_LOSS_NARROW: return context.getString(R.string.report_headline_loss_narrow);
            default: return context.getString(R.string.report_headline_draw_held);
        }
    }

    /** The defended half-time note, verbatim from the decisions — null when none was recorded. */
    static String defendedHalfTimeNote(List<SimDecision> decisions) {
        if (decisions == null) return null;
        for (SimDecision d : decisions) {
            if (d == null) continue;
            if (MatchSimulatorEngine.MOMENT_HALF_TIME.equals(d.momentId) && d.hasDefendedNote()) {
                return d.defendedNote;
            }
        }
        return null;
    }

    /** Figures as plaque data rows: muted label, cream serif
     *  value, one TalkBack stop per fact. Same six counted
     *  values, no gold strip, no cockpit cells. */
    private LinearLayout statsPlaque(Context context,
            MatchdayReport.Stats stats) {
        LinearLayout strip = MatchLabExhibit.plaque(context);
        strip.addView(MatchLabExhibit.head(context,
                context.getString(R.string.report_stats_title)));
        strip.addView(statCell(context,
                context.getString(R.string.report_row_score),
                stats.goalsFor + "–" + stats.goalsAgainst));
        strip.addView(statCell(context,
                context.getString(R.string.report_row_xg),
                fmt(stats.xgIllustrativeFor) + "–"
                        + fmt(stats.xgIllustrativeAgainst)));
        strip.addView(statCell(context,
                context.getString(R.string.report_row_triggers),
                stats.triggersFor + "–" + stats.triggersAgainst));
        strip.addView(statCell(context,
                context.getString(R.string.report_row_exposed),
                String.valueOf(stats.restDefenceExposed)));
        strip.addView(statCell(context,
                context.getString(R.string.report_row_subs),
                stats.subsUsed + "/5"));
        strip.addView(statCell(context,
                context.getString(R.string.report_row_momentum),
                signed(stats.momentum)));
        return strip;
    }

    /** One figure as a plaque data row (kept name/signature
     *  for callers): label and value in words, no gold cell. */
    static LinearLayout statCell(Context context, String label,
            String value) {
        return MatchLabExhibit.dataRow(context, label, value);
    }

    private static String fmt(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private static String signed(int value) {
        if (value > 0) return "+" + value;
        return String.valueOf(value);
    }
}
