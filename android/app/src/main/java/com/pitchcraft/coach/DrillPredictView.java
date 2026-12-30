package com.pitchcraft.coach;

import android.app.Activity;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;

/**
 * Drill detail predict gate UI (programme item 6, 12 Dec 2026). Shown before the drill's
 * diagram/coaching points when this drill has not been predicted yet. Commit a prediction
 * to reveal the diff; or take the labelled skip. First drill of a category is guided.
 */
final class DrillPredictView {

    private DrillPredictView() {
    }

    private static boolean german() {
        return MetricExplainerView.german();
    }

    private static String t(boolean german, String english, String deutsch) {
        return german ? deutsch : english;
    }

    /**
     * Renders the gate into {@code root} when the drill is gated.
     *
     * @return true when gated (caller must not render the detail yet)
     */
    static boolean renderIfGated(Activity activity, LinearLayout root, DrillLibraryData.Drill drill,
                                 KeyValueStore kv, Runnable reveal) {
        if (DrillPredict.gateCleared(kv, drill.id)) return false;
        boolean german = german();
        String cat = DrillPredict.categoryLabel(drill.cat, german);
        boolean guided = DrillPredict.guidedFor(DrillPredict.predictedOfCategory(kv, drill.cat));
        LinearLayout card = TrequoUi.card(activity);
        card.addView(TrequoUi.text(activity,
                t(german, "Predict before reveal — ", "Vorhersagen vor der Auflösung — ") + drill.name,
                TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        card.addView(TrequoUi.text(activity, (guided
                        ? t(german, "1 · Guided — first " + cat + " drill you predict. ",
                                "1 · Geführt — erste " + cat + "-Übung, die du vorhersagst. ")
                        : t(german, "2 · Try on my own — " + cat + " scaffolding faded. ",
                                "2 · Allein versuchen — " + cat + "-Hilfe ist weggefallen. "))
                        + t(german, "Commit your prediction, then the drill answers.",
                                "Lege deine Vorhersage fest, dann antwortet die Übung."),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        card.addView(TrequoUi.text(activity, DrillPredict.honesty(german),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        if (guided) {
            for (String line : DrillPredict.workedExample(german)) {
                card.addView(TrequoUi.text(activity, line, TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT_SECONDARY, false));
            }
        }
        for (String prompt : DrillPredict.prompts(guided, german)) {
            card.addView(TrequoUi.text(activity, prompt, TrequoTheme.TEXT_CAPTION,
                    TrequoTheme.TEXT_SECONDARY, false));
        }
        EditText points = field(activity, t(german, "Predicted coaching points (two or three)",
                "Vorhergesagte Coaching-Punkte (zwei oder drei)"));
        EditText players = field(activity, t(german, "Predicted number of players",
                "Vorhergesagte Spielerzahl"));
        players.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText space = field(activity, t(german, "Predicted space (e.g. 20x15 m, half pitch)",
                "Vorhergesagter Raum (z. B. 20x15 m, halbes Feld)"));
        EditText constraint = field(activity, t(german, "Predicted constraint — the rule that forces it",
                "Vorhergesagte Regel — die Regel, die es erzwingt"));
        EditText progression = field(activity, t(german, "Predicted progression — harder, then easier",
                "Vorhergesagte Steigerung — schwerer, dann leichter"));
        card.addView(points);
        card.addView(players);
        card.addView(space);
        card.addView(constraint);
        card.addView(progression);
        card.addView(TrequoUi.primaryButton(activity,
                t(german, "Commit prediction — reveal the drill",
                        "Vorhersage festlegen — Übung zeigen"), () -> {
            DrillPredict.Prediction p = new DrillPredict.Prediction();
            p.coachingPoints = points.getText().toString().trim();
            try {
                p.players = Integer.parseInt(players.getText().toString().trim());
            } catch (NumberFormatException e) {
                p.players = 0;
            }
            p.space = space.getText().toString().trim();
            p.constraint = constraint.getText().toString().trim();
            p.progression = progression.getText().toString().trim();
            if (!p.committed()) {
                ActivityStage.banner(activity, t(german,
                        "Commit all five: coaching points, players, space, constraint, progression.",
                        "Alle fünf festlegen: Coaching-Punkte, Spieler, Raum, Regel, Steigerung."));
                return;
            }
            DrillPredict.Diff diff = DrillPredict.diff(drill, p, german);
            DrillPredict.record(kv, drill, p, diff, System.currentTimeMillis());
            lastDiffDrillId = drill.id;
            lastDiffText = t(german, "3 · Feedback — ", "3 · Rückmeldung — ")
                    + DrillPredict.summary(diff, german) + "\n"
                    + String.join("\n", diff.lines)
                    + (diff.misconception.isEmpty() ? "" : "\n" + diff.misconception)
                    + "\n" + DrillPredict.nextStep(diff, drill.cat, german);
            reveal.run();
        }));
        card.addView(TrequoUi.secondaryButton(activity,
                t(german, "Just show me — skip the prediction (labelled, recorded as a skip)",
                        "Einfach zeigen — Vorhersage überspringen (gekennzeichnet, als "
                                + "Überspringen gespeichert)"), () -> {
                    DrillPredict.recordSkip(kv, drill, System.currentTimeMillis());
                    lastDiffDrillId = drill.id;
                    lastDiffText = german
                            ? "Vorhersage übersprungen — für diese Übung ist kein Beleg gespeichert. "
                                    + "Sage die nächste " + cat + "-Übung vorher, um den Abgleich "
                                    + "zu bekommen."
                            : "Prediction skipped — no evidence recorded for this drill. "
                                    + "Predict the next " + cat + " drill to get the diff.";
                    reveal.run();
                }));
        root.addView(card);
        return true;
    }

    // Diff shown at the top of the revealed detail, once, for the drill just predicted.
    private static String lastDiffDrillId = "";
    private static String lastDiffText = "";

    static void renderLastDiff(Activity activity, LinearLayout root, DrillLibraryData.Drill drill) {
        if (!drill.id.equals(lastDiffDrillId) || lastDiffText.isEmpty()) return;
        LinearLayout card = TrequoUi.card(activity);
        card.addView(TrequoUi.text(activity, lastDiffText, TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT, false));
        root.addView(card);
    }

    private static EditText field(Activity activity, String hint) {
        EditText input = new EditText(activity);
        ActivityStage.styleInput(input);
        input.setHint(hint);
        input.setHintTextColor(TrequoTheme.TEXT_MUTED);
        input.setTextColor(TrequoTheme.TEXT);
        input.setMinLines(2);
        input.setMinHeight(Math.round(48 * activity.getResources().getDisplayMetrics().density));
        return input;
    }
}
