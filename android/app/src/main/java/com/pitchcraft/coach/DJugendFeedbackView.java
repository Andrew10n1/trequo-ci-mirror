package com.pitchcraft.coach;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Feedback tab: evaluation of the last session, feedback per child, then the team coaching section. */
final class DJugendFeedbackView {
    private final MainActivity a;
    private final DJugendData data;

    DJugendFeedbackView(MainActivity a, DJugendData data) {
        this.a = a;
        this.data = data;
    }

    void render() {
        if (data.kv.get(DJugendRun.KEY_LAST_EVAL, "").isEmpty() == false) a.body.addView(DJugendUi.kicker(a, "Letzte Einheit"));
        String raw = data.kv.get(DJugendRun.KEY_LAST_EVAL, "");
        boolean shown = false;
        try {
            JSONObject ev = raw.isEmpty() ? null : new JSONObject(raw);
            if (ev != null) {
                a.body.addView(DJugendUi.title(a, ev.optString("date") + " · " + ev.optInt("delivered")
                        + " von " + ev.optInt("planned") + " min"));
                JSONArray lines = ev.optJSONArray("lines");
                for (int i = 0; lines != null && i < lines.length(); i++) {
                    a.body.addView(DJugendUi.body(a, germanLabel(lines.optString(i))));
                }
                shown = true;
            }
        } catch (org.json.JSONException ignored) {
            // damaged evaluation: shown as none
        }
        if (!shown) a.body.addView(DJugendUi.emptyState(a, "inspo_barcelona", "Letzte Einheit · Noch leer",
                "Wie war das Training?",
                "Starte eine Einheit im Planer und beende sie dort. Danach steht hier die Auswertung, und pro Kind eine Rückmeldung für die Eltern.",
                "Zum Planer", () -> { DJugendScreen.tab = "planer"; a.showPage("djugend"); }));

        renderReflection();
        List<JSONObject> players = data.players();
        String today = DailySessionStore.dateString(System.currentTimeMillis());
        if (!players.isEmpty()) {
            a.body.addView(DJugendUi.kicker(a, "Rückmeldung pro Kind"));
            TrequoWorld paper = TrequoWorld.PROFILE;
            for (JSONObject p : players) {
                android.widget.LinearLayout card = MockUi.col(a);
                card.setBackground(MockUi.round(paper.bg, 24, a));
                card.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, 18), PremiumUi.dp(a, 20), PremiumUi.dp(a, 18));
                card.addView(MockUi.kicker(a, "Rückmeldung für Eltern", MockUi.alpha(paper.fg, 0.6f)));
                card.addView(MockUi.disp(a, p.optString("alias", "Kind"), 28f, paper.fg));
                for (String line : DJugendSessionEngine.playerFeedback(p, today)) {
                    android.widget.TextView t = MockUi.sans(a, germanLabel(line), 14f, paper.fg, false);
                    t.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
                    card.addView(t);
                }
                android.widget.LinearLayout.LayoutParams cl = new android.widget.LinearLayout.LayoutParams(-1, -2);
                cl.topMargin = PremiumUi.dp(a, 12);
                a.body.addView(card, cl);
            }
        }
        DJugendCoachingView.render(a);
    }

    /** Guided 2-minute reflection: tap answers, saved on device, next focus carries to planner. */
    private void renderReflection() {
        a.body.addView(DJugendUi.kicker(a, "Reflexion · 2 Minuten als Co-Trainer"));
        for (String q : DJugendSessionEngine.reflectionPrompts()) a.body.addView(DJugendUi.body(a, "• " + q));
        String saved = data.kv.get(DJugendRun.KEY_REFLECTION, "");
        if (!saved.isEmpty()) a.body.addView(DJugendUi.body(a, "Gespeichert: " + saved));
        String[] worked = {"Hat funktioniert", "Gemischt", "Zu schwer / zu lang"};
        for (String w : worked) {
            a.body.addView(CreateStudiosUi.chip(a, w, saved.contains(w), w, () -> {
                data.kv.put(DJugendRun.KEY_REFLECTION,
                        DailySessionStore.dateString(System.currentTimeMillis()) + " · " + w);
                a.showPage("djugend");
            }));
        }
        a.body.addView(DJugendUi.body(a, "Nächster Schwerpunkt für die nächste Einheit:"));
        for (String id : DJugendDevelopment.AREAS) {
            a.body.addView(CreateStudiosUi.chip(a, DJugendUi.areaLabel(id),
                    id.equals(data.kv.get(DJugendRun.KEY_FOCUS, "")), DJugendUi.areaLabel(id), () -> {
                        data.kv.put(DJugendRun.KEY_FOCUS, id);
                        DJugendScreen.tab = "planer";
                        a.showPage("djugend");
                    }));
        }
    }

    /** Replaces the engine's English evidence tags with the German labels. */
    static String germanLabel(String line) {
        return line.replace("[measured]", "[gemessen]").replace("[thin]", "[dünn belegt]")
                .replace("[assumed]", "[angenommen]");
    }
}
