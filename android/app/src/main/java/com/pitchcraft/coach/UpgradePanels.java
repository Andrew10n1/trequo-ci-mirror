package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pitchcraft.coach.upgrade.CoachKChallenge;
import com.pitchcraft.coach.upgrade.OpponentAdaptation;
import com.pitchcraft.coach.upgrade.PeriodisationWeekBuilder;
import com.pitchcraft.coach.upgrade.PlayerState;
import com.pitchcraft.coach.upgrade.RestDefenceShapes;
import com.pitchcraft.coach.upgrade.SeasonConsequences;
import com.pitchcraft.coach.upgrade.SetPieceRoutines;
import com.pitchcraft.coach.upgrade.TransferBudget;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PremiumUi-only hosts for the staged 15 Dec 2026 upgrade lanes.
 *
 * Every panel is built from the design kit (PremiumUi / TrequoUi / TrequoTheme) and nothing else,
 * so no other UI path is touched. Honesty rules: counts come from what the coach actually logged;
 * where an engine's threshold is unmet the panel shows the refusal, never a number. Seeded blocks
 * are labelled as simulations. The Content lane has no surface: its seeds are UNREVIEWED and must
 * never display as lessons, so it lands as a gate only.
 */
final class UpgradePanels {

    private UpgradePanels() {
    }

    private static double num(PitchCraftStore store, String key, double fallback) {
        try {
            return Double.parseDouble(store.get(key, String.valueOf(fallback)));
        } catch (Exception e) {
            return fallback;
        }
    }

    private static LinearLayout block(MainActivity a) {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = TrequoTheme.space(a, 4);
        l.setPadding(0, pad, 0, pad);
        return l;
    }

    private static TextView caption(MainActivity a, String s) {
        // UI/UX spec 15 Dec 2026: meta text is at least 14sp on every new surface.
        TextView t = TrequoUi.text(a, s, UiUxSpec.MIN_META_SP, TrequoTheme.TEXT_MUTED, false);
        // Pin the pixel size from the sp value with this view's own metrics, so a metrics reload
        // cannot silently round 14sp down when the font scale changes at runtime.
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                UiUxSpec.MIN_META_SP * t.getResources().getDisplayMetrics().scaledDensity);
        t.setPadding(0, TrequoTheme.space(a, 2), 0, 0);
        t.setTag("upgrade.meta");
        return t;
    }

    private static View tile(MainActivity a, String kicker, String value, String detail, int accent) {
        LinearLayout l = PremiumUi.dataTile(a, kicker, value, detail, accent);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = TrequoTheme.space(a, 2);
        l.setLayoutParams(lp);
        return l;
    }

    private static LinearLayout row(MainActivity a) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, TrequoTheme.space(a, 2), 0, 0);
        return r;
    }

    /** Equal-width chip in a horizontal row; kit buttons default to match-parent width. */
    private static void chip(LinearLayout row, View v) {
        // Kit buttons carry 24dp side padding; in a third-width chip at
        // 320dp/2.0x that left no room for the label and it ellipsized
        // ("● 2 up"). Chips get slim padding and may wrap to three lines.
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            int slim = TrequoTheme.space(v.getContext(), 2);
            t.setPadding(slim, t.getPaddingTop(), slim, t.getPaddingBottom());
            t.setMaxLines(3);
        }
        row.addView(v);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        lp.width = 0;
        lp.weight = 1f;
        int gap = TrequoTheme.space(v.getContext(), 1);
        lp.setMargins(gap, lp.topMargin, gap, lp.bottomMargin);
        v.setLayoutParams(lp);
    }

    /** Analyse lane: counts from the logged events, refusals where a threshold is unmet. */
    static View analyse(MainActivity a) {
        JSONArray events = a.store.getArray("match.events");
        int n = events.length();
        int ourShots = 0;
        int theirShots = 0;
        for (int i = 0; i < n; i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null || !e.optString("type").contains("shot")) continue;
            if ("us".equals(e.optString("team"))) ourShots++;
            else theirShots++;
        }
        LinearLayout p = block(a);
        p.addView(PremiumUi.sectionHead(a, "N", "Numbers inside the game"));
        p.addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(n), "LOGGED EVENTS"},
                {String.valueOf(ourShots), "OUR SHOTS"},
                {String.valueOf(theirShots), "THEIR SHOTS"}}));
        p.addView(tile(a, "PRESSING \u00b7 PPDA", n == 0 ? "Nothing to read" : "Refused",
                "A zone needs " + com.pitchcraft.coach.upgrade.PressingTraps.MIN_OPP_PASSES_PER_ZONE
                        + " opponent passes with outcomes; this log holds none.",
                PremiumUi.WARNING));
        p.addView(tile(a, "VALUE CHAIN", "Refused",
                "A chain needs " + com.pitchcraft.coach.upgrade.PossessionValueChain.MIN_STEPS
                        + " positioned steps; positions are not recorded in the match log.",
                PremiumUi.WARNING));
        p.addView(caption(a, "Read only amplified, never invented. Empty stays empty until the evidence exists."));
        return p;
    }

    /** My team lane: a committed season decision, scored on process before any result. */
    static View myTeam(final MainActivity a) {
        final double rotation = num(a.store, "upgrade.myteam.rotation", 0.4);
        final int youth = (int) num(a.store, "upgrade.myteam.youth", 45);
        final double spend = num(a.store, "upgrade.myteam.spend", 0);

        LinearLayout p = block(a);
        p.addView(PremiumUi.sectionHead(a, "Your season decision"));
        p.addView(PremiumUi.statRow(a, new String[][]{
                {rotation >= 0.5 ? "High" : "Set", "Rotation"},
                {String.valueOf(youth), "Youth"},
                {"\u00a3" + (int) spend + "m", "Spend"}}));

        LinearLayout rotRow = row(a);
        chip(rotRow, TrequoUi.secondaryButton(a, rotation >= 0.5 ? "\u25cf Rotate" : "Rotate", () -> {
            a.store.put("upgrade.myteam.rotation", "0.6");
            a.showPage("players");
        }));
        chip(rotRow, TrequoUi.secondaryButton(a, rotation < 0.5 ? "\u25cf Settled" : "Settled", () -> {
            a.store.put("upgrade.myteam.rotation", "0.2");
            a.showPage("players");
        }));
        p.addView(rotRow);

        LinearLayout youthRow = row(a);
        chip(youthRow, TrequoUi.secondaryButton(a, youth == 45 ? "\u25cf 45 min" : "45 min", () -> {
            a.store.put("upgrade.myteam.youth", "45");
            a.showPage("players");
        }));
        chip(youthRow, TrequoUi.secondaryButton(a, youth == 90 ? "\u25cf 90 min" : "90 min", () -> {
            a.store.put("upgrade.myteam.youth", "90");
            a.showPage("players");
        }));
        p.addView(youthRow);

        LinearLayout spendRow = row(a);
        chip(spendRow, TrequoUi.secondaryButton(a, spend == 0 ? "\u25cf No spend" : "No spend", () -> {
            a.store.put("upgrade.myteam.spend", "0");
            a.showPage("players");
        }));
        chip(spendRow, TrequoUi.secondaryButton(a, spend == 25 ? "\u25cf \u00a325m" : "\u00a325m", () -> {
            a.store.put("upgrade.myteam.spend", "25");
            a.showPage("players");
        }));
        p.addView(spendRow);

        p.addView(caption(a, "Model squad of eleven, entered fatigue 70%. The rubric is scored before any result."));

        final LinearLayout out = new LinearLayout(a);
        out.setOrientation(LinearLayout.VERTICAL);
        p.addView(TrequoUi.primaryButton(a, "Commit the block", () -> {
            out.removeAllViews();
            List<PlayerState> squad = new ArrayList<>();
            for (int i = 0; i < 11; i++) squad.add(new PlayerState("Slot " + (i + 1), 24 + i % 8, 74, 60, 70));
            SeasonConsequences.Decision d = new SeasonConsequences.Decision(
                    rotation, youth, spend, OpponentAdaptation.Tactic.DIRECT, 2);
            SeasonConsequences.Feedback f = SeasonConsequences.commit(d, squad,
                    new TransferBudget(50, 1000, 700), new OpponentAdaptation(), 7L, 6);
            out.addView(PremiumUi.statRow(a, new String[][]{
                    {String.valueOf(f.rubric().total()), "Process /25"},
                    {String.valueOf(f.injuries()), "Injuries"},
                    {f.wins() + "-" + f.draws() + "-" + f.losses(), "Sim form"}}));
            StringBuilder why = new StringBuilder();
            for (int i = 0; i < f.rubric().reasons().size() && i < 3; i++) {
                if (why.length() > 0) why.append(" \u00b7 ");
                why.append(f.rubric().reasons().get(i));
            }
            out.addView(caption(a, why.length() == 0 ? "No rubric flags." : why.toString()));
            out.addView(caption(a, "Form is a seeded simulation, not a prediction. Process score is what transfers."));
        }));
        p.addView(out);

        p.addView(PremiumUi.sectionHead(a, "Rest defence"));
        final int[] threats = {2};
        final boolean[] chasing = {false};
        final LinearLayout read = new LinearLayout(a);
        read.setOrientation(LinearLayout.VERTICAL);
        Runnable paint = () -> {
            read.removeAllViews();
            RestDefenceShapes.Assessment s = RestDefenceShapes.assessCanonical(
                    RestDefenceShapes.recommend(threats[0], chasing[0]), threats[0]);
            read.addView(PremiumUi.statRow(a, new String[][]{
                    {String.valueOf(s.spareMan()), "Spare man"},
                    {String.valueOf(Math.round(s.score() * 100)), "Geometry"}}));
            read.addView(caption(a, s.shape().name().replace('_', '-').toLowerCase(Locale.US) + " \u2014 " + s.plainLine()));
        };
        paint.run();
        LinearLayout threatRow = row(a);
        for (int t = 1; t <= 3; t++) {
            final int value = t;
            chip(threatRow, TrequoUi.secondaryButton(a, threats[0] == t ? "\u25cf " + t + " up" : t + " up", () -> {
                threats[0] = value;
                paint.run();
            }));
        }
        p.addView(threatRow);
        LinearLayout chaseRow = row(a);
        chip(chaseRow, TrequoUi.secondaryButton(a, chasing[0] ? "\u25cf Chasing" : "Chasing", () -> {
            chasing[0] = !chasing[0];
            paint.run();
        }));
        p.addView(chaseRow);
        p.addView(read);
        p.addView(caption(a, "Measured geometry over assumed weights; no opponent data claimed."));
        return p;
    }

    /** Plan lane: the teaching week, capped and labelled, never medical advice. */
    static View plan(MainActivity a) {
        int previous = (int) num(a.store, "upgrade.plan.previous", 240);
        PeriodisationWeekBuilder.WeekPlan w = PeriodisationWeekBuilder.build(previous, 20, false);
        LinearLayout p = block(a);
        p.addView(PremiumUi.sectionHead(a, "W", "Teaching week"));
        p.addView(PremiumUi.statRow(a, new String[][]{
                {String.valueOf(w.totalLoad()), "LOAD UNITS"},
                {String.format(Locale.US, "%+.0f%%", w.changePercent()), "CHANGE"},
                {String.format(Locale.US, "%.2f", w.monotony()), "MONOTONY"}}));
        for (PeriodisationWeekBuilder.DayPlan d : w.days()) {
            // Match-day code as coaches write it (MD-4), never the
            // enum name shouted on screen ("MD MINUS 4").
            p.addView(PremiumUi.dataStatCell(a,
                    d.day().name().replace("MD_MINUS_", "MD-")
                            .replace("MD_PLUS_", "MD+")
                            .replace("MATCH", "Match day"),
                    d.focus().name().replace('_', ' ').toLowerCase(Locale.US) + " \u00b7 " + d.loadUnits() + "u"));
        }
        for (String warning : w.warnings()) p.addView(caption(a, warning));
        p.addView(tile(a, "MODEL", w.evidenceStatus(), w.modelLabel(), PremiumUi.WARNING));
        p.addView(caption(a, "A teaching trade-off, not a prescription. Your staff override it."));
        p.addView(setPieces(a));
        return p;
    }

    /** Commit label for the challenge room (coachk5), EN/DE pinned. */
    static String challengeCommitLabel(boolean german) {
        return german ? "Heute genutzt" : "I used it today";
    }

    /** Coach K lane: one \u22648-word challenge on the weakest theme, scaffold fading with use.
     *  Coachk5 whole-family: section 05 was the last old-grammar room
     *  (sectionHead slab, gold headline, statRow, primary slab, EN-only).
     *  Now the shared plaque room: quiet kicker, serif challenge as the
     *  work, words/used as one caption line, support as a labelled
     *  passage, gold once on the commit plaque row. Storage keys,
     *  scaffold logic and handler identical; challenge/support bodies
     *  stay the engine's EN text (content scope, named in report). */
    static View coachK(final MainActivity a) {
        final CoachKChallenge.Theme theme = CoachKChallenge.Theme.REST_DEFENCE;
        final String key = "upgrade.coachk." + theme.name().toLowerCase(Locale.US);
        final int attempts = (int) num(a.store, key + ".attempts", 0);
        double recent = num(a.store, key + ".recent", 0.2);
        CoachKChallenge.WeakTheme weak = new CoachKChallenge.WeakTheme(theme, 1.0, attempts, recent);
        CoachKChallenge.Challenge ch = CoachKChallenge.generate(List.of(weak), null, 11L);
        LinearLayout p = CoachKScreen.plaqueRoom(a);
        p.setTag("coach-challenge-room");
        p.addView(TrequoUi.text(a, CoachKScreen.tr(a,
                "Coach K \u00b7 Today's challenge",
                "Coach K \u00b7 Herausforderung von heute"),
                TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
        TextView headline = TrequoA11y.heading(
                TrequoUi.text(a, ch.text(), 34, TrequoTheme.TEXT, true));
        headline.setTypeface(TrequoType.headlineUpright(a));
        p.addView(headline);
        p.addView(TrequoUi.text(a, CoachKScreen.tr(a,
                ch.wordCount() + " words \u00b7 used " + attempts + "\u00d7",
                ch.wordCount() + " W\u00f6rter \u00b7 " + attempts + "\u00d7 genutzt"),
                TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
        // Plain words, never an enum name on screen (unslop: internal
        // jargon is not a label the coach can act on).
        if (!ch.support().isEmpty()) {
            p.addView(TrequoUi.text(a, CoachKScreen.tr(a, "Support", "St\u00fctze"),
                    TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
            p.addView(TrequoUi.text(a, ch.support(),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        }
        p.addView(caption(a, CoachKScreen.tr(a, ch.honesty(),
                "From your tracked weak themes".equals(ch.honesty())
                        ? "Aus deinen erfassten schwachen Themen" : ch.honesty())));
        android.widget.Button commit = new android.widget.Button(a);
        commit.setText(challengeCommitLabel(AppLanguage.german(a)));
        commit.setContentDescription(commit.getText());
        commit.setTag("coach-challenge-commit");
        commit.setOnClickListener(v -> {
            int next = attempts + 1;
            a.store.put(key + ".attempts", String.valueOf(next));
            a.store.put(key + ".recent", next >= 3 ? "0.8" : "0.3");
            a.showPage("coach");
        });
        p.addView(CoachKScreen.plaqueButton(a, commit, true));
        p.addView(caption(a, CoachKScreen.tr(a,
                "Support fades as you use it: full, then hint, then the bare challenge.",
                "Die St\u00fctze verblasst mit der Nutzung: voll, dann Hinweis, "
                + "dann die blanke Herausforderung.")));
        return p;
    }

    /** Set pieces: three authored routines, labelled as teaching priors, not measured outcomes. */
    static View setPieces(MainActivity a) {
        LinearLayout p = block(a);
        p.addView(PremiumUi.sectionHead(a, "S", "Set-piece shelf"));
        for (SetPieceRoutines.Routine r : SetPieceRoutines.library()) {
            p.addView(PremiumUi.dataTile(a, "ROUTINE", r.name(), r.oneLine(), PremiumUi.GOLD));
            p.addView(caption(a, r.coachingCue()));
        }
        p.addView(caption(a, "Authored teaching routines, not measured outcomes. "
                + "Judge them by what your players do with them."));
        return p;
    }
}
