package com.pitchcraft.coach;

import android.text.InputType;
import android.widget.EditText;

import com.pitchcraft.coach.upgrade.ConstraintDrillDesigner;

import org.json.JSONArray;

import java.util.Locale;

/**
 * Constraint drill designer surface (audit F-21: the engine existed with no
 * screen). Commit-predict-compare: name the target behaviour, set space /
 * numbers / rule, read the ASSUMED prediction, then send it to the session
 * page as a chapter to test on the pitch. Predictions are labelled
 * ASSUMED/UNREVIEWED everywhere; nothing is presented as measured.
 */
final class ConstraintDrillScreen {
    private final MainActivity a;

    ConstraintDrillScreen(MainActivity activity) {
        this.a = activity;
    }

    void render() {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        a.addButtonExplicit(german ? "← Gestalten" : "← Create", false, () -> a.showPageBack("create"));
        a.addTitle(a.getString(R.string.uiux_constraint_title));
        a.addText(german
                ? "Raum, Zahlen, Regeln: eine Stellschraube ändern, Wirkung vorhersagen, auf dem Platz testen. "
                        + "Die Vorhersage ist ein ANGENOMMENES Modell (UNREVIEWED), keine Messung."
                : "Space, numbers, rules: change one lever, predict the effect, test it on the pitch. "
                        + "The prediction is an ASSUMED model (UNREVIEWED), not a measurement.");
        // Persistent labels, never hint-as-label (P2-05).
        EditText behaviour = a.editLabeled(
                german ? "Zielverhalten" : "Target behaviour",
                german ? "z. B. Spiel verlagern" : "e.g. switch play");
        EditText length = number(german ? "Länge (m)" : "Length (m)", "40");
        EditText width = number(german ? "Breite (m)" : "Width (m)", "30");
        EditText attackers = number(german ? "Angreifer" : "Attackers", "5");
        EditText defenders = number(german ? "Verteidiger" : "Defenders", "4");
        EditText neutrals = number(german ? "Neutrale" : "Neutrals", "2");
        String[] rules = german
                ? new String[]{"Freies Spiel", "Zwei Kontakte", "Ein Kontakt",
                        "Durch Tore punkten", "Vor dem Punkt verlagern"}
                : new String[]{"Free play", "Two touch", "One touch",
                        "Score through gates", "Must switch before score"};
        ActivityStage.ChoiceField rule = ActivityStage.choiceField(a,
                german ? "Regel" : "Rule", rules, 0, null);
        rule.setMinHeight(PremiumUi.dp(a, 48));
        a.body.addView(rule);
        // One result host: re-tapping replaces, never stacks (N-03).
        android.widget.LinearLayout result = new android.widget.LinearLayout(a);
        result.setOrientation(android.widget.LinearLayout.VERTICAL);
        result.addView(TrequoUi.stateCard(a, "empty",
                german ? "Noch keine Vorhersage" : "No prediction yet",
                german ? "Eine Stellschraube ändern, dann die Vorhersage zeigen."
                        : "Change one lever, then show the prediction.",
                null, null));
        a.body.addView(result);
        a.addButtonExplicit(german ? "Vorhersage zeigen" : "Show prediction", true, () -> {
            if (behaviour.getText().toString().trim().isEmpty()) {
                ShellWidgets.fieldError(behaviour, german
                        ? "Zielverhalten eintragen." : "Name the target behaviour.");
                return;
            }
            try {
                ConstraintDrillDesigner.DrillSpec spec = new ConstraintDrillDesigner.DrillSpec(
                        parse(length, 40), parse(width, 30), parse(attackers, 5),
                        parse(defenders, 4), parse(neutrals, 0),
                        ConstraintDrillDesigner.Rule.values()[rule.getSelectedItemPosition()],
                        behaviour.getText().toString().trim());
                ConstraintDrillDesigner.Prediction p = ConstraintDrillDesigner.predict(spec, german);
                result.removeAllViews();
                result.addView(a.text(p.modelLabel(),
                        PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true));
                result.addView(a.text(String.format(Locale.ROOT, german
                        ? "%.0f m²/Spieler · Druck %d · Kontakte %d · Breite %d · Umschalten %d"
                        : "%.0f m²/player · pressure %d · touches %d · width %d · transition %d",
                        p.areaPerPlayerM2(), p.decisionPressure0to100(), p.touchOpportunity0to100(),
                        p.widthIncentive0to100(), p.transitionLoad0to100()),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
                for (String fx : p.predictedEffects()) {
                    result.addView(a.text(fx, TrequoTheme.TEXT_BODY,
                            TrequoTheme.TEXT_SECONDARY, false));
                }
                result.addView(a.text(p.commitQuestion(), TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT, true));
                result.addView(TrequoUi.primaryButton(a,
                        german ? "Als Kapitel in die Einheit" : "Send to session as a chapter", () -> {
                    JSONArray blocks = CoachingHandoffs.appendBlocks(
                            a.store.getArray("session.blocks"),
                            new JSONArray().put(CoachingHandoffs.block(
                                    "Constraint: " + spec.targetBehaviour(), 12,
                                    rules[rule.getSelectedItemPosition()] + " · "
                                            + spec.lengthM() + "x" + spec.widthM() + "m · "
                                            + spec.attackers() + "v" + spec.defenders()
                                            + "+" + spec.neutrals() + " — count: " + p.commitQuestion(),
                                    "")));
                    a.store.put("session.blocks", blocks.toString());
                    ActivityStage.banner(a, german ? "Kapitel hinzugefügt."
                            : "Chapter added to your session.", false);
                    a.showPage("session");
                }));
            } catch (IllegalArgumentException e) {
                // Plain words, persistent, never the raw exception (P1-11).
                ActivityStage.bannerError(a, german
                        ? "Diese Werte ergeben kein spielbares Feld. Zahlen prüfen und erneut versuchen."
                        : "Those values do not make a playable pitch. Check the numbers and try again.",
                        null);
            }
        });
    }

    private EditText number(String hint, String value) {
        EditText f = a.editLabeled(hint, hint);
        f.setInputType(InputType.TYPE_CLASS_NUMBER);
        f.setText(value);
        f.setContentDescription(hint);
        return f;
    }

    private static int parse(EditText f, int fallback) {
        try {
            return Integer.parseInt(f.getText().toString().trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
