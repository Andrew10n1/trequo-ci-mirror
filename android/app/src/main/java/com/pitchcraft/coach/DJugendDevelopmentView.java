package com.pitchcraft.coach;

import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Player development tab: radar (Gemessen or Trainer-Sicht), area lines and a way to record observations. */
final class DJugendDevelopmentView {
    static int playerIndex = 0;
    static boolean coachView = false;
    static String obsArea = "";

    private final MainActivity a;
    private final DJugendData data;
    private final Runnable redraw;

    DJugendDevelopmentView(MainActivity a, DJugendData data, Runnable redraw) {
        this.a = a;
        this.data = data;
        this.redraw = redraw;
    }

    void render() {
        List<JSONObject> players = data.players();
        if (players.isEmpty()) {
            a.body.addView(DJugendUi.emptyState(a, "club_dortmund", "Entwicklung · Noch leer",
                    "Jedes Kind, ein Profil.",
                    "Lege Kinder im Bereich Spieler und Wohlbefinden an. Nach ein paar Einheiten zeigt hier ein Netz, wo jedes Kind wächst. Die Daten bleiben auf diesem Gerät.",
                    "Kind anlegen", () -> a.showPage("players")));
            return;
        }
        if (playerIndex >= players.size()) playerIndex = 0;
        List<String> names = new ArrayList<>();
        for (JSONObject p : players) names.add(p.optString("alias", "Kind"));
        final JSONObject player = players.get(playerIndex);
        TrequoWorld w = TrequoWorld.DJUGEND;
        android.widget.FrameLayout hero = new android.widget.FrameLayout(a);
        hero.addView(MockUi.photo(a, "club_dortmund", w).radius(24).grade(0.3f, PremiumUi.GROUND_20)
                        .scrim(new int[]{PremiumUi.GROUND_20, PremiumUi.TRANSPARENT, PremiumUi.PAGE_GROUND_90}, new float[]{0f, 0.35f, 1f}),
                new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout ht = MockUi.col(a);
        ht.setPadding(PremiumUi.dp(a, 18), 0, PremiumUi.dp(a, 18), PremiumUi.dp(a, 16));
        ht.addView(MockUi.kicker(a, "D-Jugend \u00B7 Entwicklung", w.fg));
        ht.addView(MockUi.disp(a, player.optString("alias", "Kind"), 40f, w.fg));
        hero.addView(ht, new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 190));
        hl.bottomMargin = PremiumUi.dp(a, 14);
        MockUi.lift(hero, w.accent, 12);
        a.body.addView(DJugendUi.enter(hero, 2), hl);
        a.body.addView(DJugendUi.avatarRail(a, names, playerIndex, i -> {
            playerIndex = i;
            redraw.run();
        }));
        String today = DailySessionStore.dateString(System.currentTimeMillis());
        DJugendDevelopment.Development dev = DJugendDevelopment.forPlayer(player, today);

        a.body.addView(DJugendUi.kicker(a, "Sicht \u00B7 View"));
        a.body.addView(DJugendUi.rail(a, java.util.Arrays.asList("Gemessen \u00B7 Measured", "Trainer-Sicht \u00B7 Coach view"), coachView ? 1 : 0, i -> {
            coachView = i == 1;
            redraw.run();
        }));
        a.body.addView(DJugendUi.body(a, coachView
                ? "Trainer-Sicht: zeigt auch dünn belegte Bereiche, als Eindruck und nicht als Urteil."
                : "Gemessen: zeigt nur Bereiche mit mindestens " + DJugendDevelopment.MEASURED_MIN_OBSERVATIONS
                + " Beobachtungen an " + DJugendDevelopment.MEASURED_MIN_DATES + " Tagen."));
        a.body.addView(new DJugendRadarView(a, dev, coachView));
        a.body.addView(DJugendUi.kicker(a, "Bereiche \u00B7 Areas"));
        for (DJugendDevelopment.AreaSummary s0 : dev.areas) {
            boolean measured = DJugendDevelopment.EVIDENCE_MEASURED.equals(s0.evidence);
            a.body.addView(DJugendUi.bandRow(a, DJugendUi.areaLabelBilingual(s0.area), DJugendRadarView.plotted(s0, coachView),
                    DJugendDevelopment.evidenceLabel(s0.evidence), measured));
        }
        for (String line : dev.lines) a.body.addView(DJugendUi.body(a, line));

        renderObservations(player, today);
    }

    private void renderObservations(final JSONObject player, final String today) {
        List<DJugendDevelopment.Observation> all = DJugendDevelopment.observations(player);
        a.body.addView(DJugendUi.kicker(a, "Beobachtung festhalten \u00B7 Record observation"));
        JSONObject sheet = data.observationSheet();
        JSONArray areas = sheet == null ? null : sheet.optJSONArray("areas");
        if (areas == null) {
            a.body.addView(DJugendUi.body(a, "Der Beobachtungsbogen fehlt."));
            return;
        }
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < areas.length(); i++) labels.add(areas.optJSONObject(i).optString("label"));
        int chosen = -1;
        for (int i = 0; i < areas.length(); i++) {
            if (areas.optJSONObject(i).optString("id").equals(obsArea)) chosen = i;
        }
        a.body.addView(DJugendUi.rail(a, labels, chosen, i -> {
            obsArea = areas.optJSONObject(i).optString("id");
            redraw.run();
        }));
        if (chosen >= 0) {
            JSONArray items = areas.optJSONObject(chosen).optJSONArray("items");
            for (int j = 0; items != null && j < items.length(); j++) {
                final String item = items.optString(j);
                a.body.addView(DJugendUi.body(a, item));
                LinearLayout row = CreateStudiosUi.row(a);
                for (final String state : DJugendDevelopment.STATES) {
                    row.addView(CreateStudiosUi.chip(a, state, false, item + ": " + state, () -> {
                        JSONObject updated = DJugendDevelopment.withObservations(player, Collections.singletonList(
                                new DJugendDevelopment.Observation(today, obsArea, item, state, "")));
                        data.savePlayer(updated);
                        redraw.run();
                    }));
                }
                a.body.addView(CreateStudiosUi.chipRail(a, row));
            }
        }
        a.body.addView(DJugendUi.body(a, all.size() + " Beobachtungen insgesamt, gespeichert nur auf diesem Gerät."));
    }
}
