package com.pitchcraft.coach;

import android.os.Build;
import android.widget.LinearLayout;

import java.util.List;
import java.util.Locale;

/**
 * Card surface for the lane-8 engines (match / player / predictive /
 * training / coaching): the coaching engine's top next step with its
 * evidence reason, the load read, and the honesty line — following the
 * {@link RetentionForecastCard} pattern exactly (a.card(), TrequoTheme
 * only, heading marked for TalkBack, full detail as the card's content
 * description so it is one accessibility stop, visible text kept to
 * heading + next step under the poster grammar).
 *
 * <p>Signals are read, never invented: match-week state and sRPE loads
 * from {@link MatchWeek}, retention counts from {@link RetentionForecast},
 * game-model gaps/findings from the stored model texts, IDP due/overdue
 * counts from the playerdev preferences, and the unreviewed-match flag
 * (stored match + no saved review) — completed in fix-all lane 3 via
 * {@link EngineHubScreen#completeSignal}. Nothing writes to the store.
 * Tapping the card opens the engines hub (route {@code engines}).
 */
final class EnginesPanel {

    private EnginesPanel() {}

    static void addCard(final MainActivity a) {
        if (a == null) return;
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        final KeyValueStore store = new StoreKeyValue(a.store);

        List<MatchWeek.Week> weeks = new MatchWeek(store).all();
        EngineSurfaceModel.Inputs inputs = new EngineSurfaceModel.Inputs();
        inputs.weeks = weeks;
        inputs.matches = new StatsBombStore(store).all();
        for (GameModelRules.Area area : GameModelRules.AREAS)
            inputs.modelTexts.put(area.id, store.get(area.key, ""));
        CoachingEngine.Signal signal =
                new EngineHubScreen(a).completeSignal(store, inputs);
        PredictiveEngine.LoadRead load =
                PredictiveEngine.loadRead(TrainingEngine.dailyLoads(weeks));

        List<CoachingEngine.Recommendation> steps = CoachingEngine.nextSteps(signal);
        CoachingEngine.Recommendation top = steps.get(0);

        final LinearLayout card = a.card();
        a.body.addView(card);
        String heading = german ? "ENGINES · NÄCHSTER SCHRITT" : "ENGINES · NEXT STEP";
        a.addTextTo(card, heading, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        if (card.getChildCount() > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            TrequoA11y.heading(card.getChildAt(card.getChildCount() - 1));
        }
        android.widget.TextView step = new android.widget.TextView(a);
        step.setText(top.line(german));
        step.setTextSize(TrequoTheme.TEXT_BODY);
        step.setTextColor(TrequoTheme.TEXT);
        step.setTypeface(TrequoType.sansMedium(a));
        // Whole next step: the card grows at 320dp / XL font instead of
        // ellipsizing the action the card exists to surface.
        step.setTag("engines-next-step");
        step.setEllipsize(null);
        step.setLineSpacing(0f, 1.25f);
        card.addView(step);
        a.addTextTo(card, german ? "ENGINES \u00d6FFNEN  \u203A" : "OPEN ENGINES  \u203A",
                TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);

        StringBuilder description = new StringBuilder(heading);
        for (CoachingEngine.Recommendation r : steps) {
            description.append(". ").append(r.line(german));
        }
        description.append(". ").append(load.line(german));
        // Phase 5 elite: every engine insight renders through the
        // envelope (uncertainty + provenance + next check, or refusal).
        description.append(". ").append(
                EngineInsight.fromRecommendation(top).text(german));
        description.append(". ").append(
                EngineInsight.fromLoadRead(load).text(german));
        description.append(german
                ? ". Spiel-, Spieler-, Prognose-, Trainings- und Coaching-Engine: jede Zahl mit n und Intervall, Prognosen nur mit Kalibrierungszeile, Belastungs-Flags sind Heuristiken, keine Medizin."
                : ". Match, player, predictive, training and coaching engines: every number with n and interval, forecasts only with their calibration line, load flags are heuristics, not medicine.");
        card.setContentDescription(description.toString()
                + (german ? ". Tippen: Engines-Hub öffnen." : ". Tap: open the engines hub."));
        card.setOnClickListener(v -> a.showPage("engines"));
        TrequoA11y.buttonRole(card);
        // Lane H made the card actionable; fix-all lane 3 points it at the
        // engines hub, whose Coaching card routes on to the top step.
        card.setClickable(true);
        card.setFocusable(true);
    }
}
