package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Home environment map (degraded-path entries), extracted from HomeHub
 * in the CI-1135 god-file debt paydown. Destinations, photos and the
 * scenario-parse cache (held on HomeHub) are unchanged.
 */
final class HomeEnvironmentMap {
    private final MainActivity a;
    private final HomeHub home;

    HomeEnvironmentMap(MainActivity activity, HomeHub home) {
        this.a = activity;
        this.home = home;
    }

    /**
     * Five environment entries at deliberately different sizes and weights: a wide editorial panel,
     * a medium evidence panel, a narrow spatial panel, a split Create composition and a slim
     * intelligence tile. Only licensed photos and theme tokens are used; destinations are unchanged.
     * Lane A: used ONLY by the degraded path (addHomeTools, when the curriculum could not be read),
     * not by the issue. The photos here are the same real APK photos; see MANIFEST.md for the
     * photo → menu mapping.
     */
    void addEnvironmentMap() {
        a.addSectionTitle(a.getString(R.string.home_route_work_title));
        LinearLayout map = a.column(a);
        String decisionNote = "Practise your next situation";
        /* The scenarios asset is bundled and immutable, but this used to re-read the file and
           re-parse its JSON on every Home render. Parse once per activity lifetime; the due
           review count itself is still computed fresh from stored attempts on each render. */
        if (home.decisionScenarios == null) {
            try {
                JSONArray parsed = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json"))
                        .optJSONArray("scenarios");
                if (parsed != null) home.decisionScenarios = parsed;
            } catch (Exception ignored) {
                // keep the plain wording when the scenarios cannot be read
            }
        }
        try {
            DecisionEngine engine = new DecisionEngine(home.decisionScenarios, new StoreKeyValue(a.store));
            if (engine.hasAttempts()) {
                int due = engine.dueReviewCount(System.currentTimeMillis());
                int struggling = engine.struggles().size();
                decisionNote = due > 0 ? due + (due == 1 ? " situation to review" : " situations to review")
                        : struggling > 0 ? struggling + (struggling == 1 ? " situation to practise" : " situations to practise")
                        : "No review due";
            }
        } catch (Exception ignored) {
            // keep the plain wording when the scenarios cannot be read
        }
        // Audit F-22: one personal route — four lanes, each with its next
        // step from stored state, + today's load control (incl. custom).
        boolean firstUse = a.store.get("route.seen.v1", "").isEmpty();
        // Same route copy as HomeHub, from resources EN+DE:
        // hardcoded English here was silent English in the DE
        // degraded frame (proof-judge 2026-12-29, section D).
        a.body.addView(PremiumUi.sectionHead(a, "00",
                firstUse ? a.getString(R.string.home_route_title_start)
                        : a.getString(R.string.personal_route_title)));
        if (firstUse) {
            a.addText(a.getString(R.string.home_route_four_lanes_below));
            // Not marked seen here: this degraded fallback may render
            // below the fold; only the Home route's explicit dismiss
            // (addFirstUseRoute) retires the first-use route.
        }
        a.body.addView(a.button(a.getString(R.string.home_route_next_licence),
                () -> a.showPage("learn")));
        boolean djRun = !a.store.get("djugend.run.v1", "").isEmpty();
        a.body.addView(a.button(djRun
                        ? a.getString(R.string.home_route_next_djugend_run)
                        : a.getString(R.string.home_route_next_djugend_plan),
                () -> a.showPage("djugend")));
        a.body.addView(a.button(a.getString(R.string.home_route_next_analysis),
                () -> a.showPage("study")));
        boolean boardSaved = a.store.getArray("board.scenarios").length() > 0;
        a.body.addView(a.button(boardSaved
                        ? a.getString(R.string.home_route_next_board_saved)
                        : a.getString(R.string.home_route_next_board_new),
                () -> a.showPage("boardpro")));
        LinearLayout loadRow = a.row(a);
        for (int mins : new int[]{15, 25, 35}) {
            final int load = mins;
            boolean on = DailySession.budgetMin(new StoreKeyValue(a.store)) == load;
            loadRow.addView(a.button((on ? "\u25CF " : "")
                    + a.getString(R.string.home_route_load_today, load), () -> {
                a.store.putInt(DailySession.KEY_BUDGET, load);
                a.toast(a.getResources().getQuantityString(
                        R.plurals.home_route_load_toast, load, load));
                a.showPage("home");
            }), new LinearLayout.LayoutParams(0, -2, 1));
        }
        a.body.addView(loadRow);
        // F-22 custom load: any 5..120 minutes, same budget key.
        android.widget.EditText customLoad = a.edit(
                a.getString(R.string.coaching_custom_load));
        customLoad.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        a.body.addView(customLoad);
        a.body.addView(a.button(a.getString(R.string.coaching_custom_load), () -> {
            try {
                int mins = Integer.parseInt(customLoad.getText().toString().trim());
                if (mins < 5 || mins > 120) {
                    a.toast(a.getString(R.string.home_route_custom_range));
                    return;
                }
                a.store.putInt(DailySession.KEY_BUDGET, mins);
                a.toast(a.getResources().getQuantityString(
                        R.plurals.home_route_load_toast, mins, mins));
                a.showPage("home");
            } catch (NumberFormatException ex) {
                a.toast(a.getString(R.string.home_route_custom_number));
            }
        }));
        // Audit F-19: IDP reviews due surface on Home, not only inside IDP.
        try {
            String rawPlayers = a.getSharedPreferences("pitchcraft_playerdev", android.content.Context.MODE_PRIVATE)
                    .getString("data.v1", "");
            String rawIdp = a.getSharedPreferences("pitchcraft_playerdev", android.content.Context.MODE_PRIVATE)
                    .getString(PlayerIdp.KEY, "");
            int due = 0;
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            final String idpBlob = rawIdp == null ? "" : rawIdp;
            KeyValueStore idpKv = new KeyValueStore() {
                @Override public String get(String key, String fallback) { return idpBlob; }
                @Override public void put(String key, String value) { }
            };
            for (PlayerIdp.Plan p : new PlayerIdp(idpKv).all()) due += p.reviewsDue(today);
            if (due > 0) {
                a.body.addView(a.button(a.getResources().getQuantityString(
                                R.plurals.home_route_idp_due, due, due),
                        () -> a.showPage("idp")));
            }
        } catch (RuntimeException ignored) {
            // IDP due line is additive; Home must never fail because of it.
        }
        int gap = PremiumUi.dp(a, 10);
        addWeighted(map, ExperienceEnvironmentEntry.photoEntry(a, "Taktiktafel", "Tactical Board",
                "Eine Spielsituation aufzeichnen", "spatial", R.drawable.photo_pitch_aerial, () -> a.showPage("boardpro")), PremiumUi.dp(a, 228), PremiumUi.dp(a, 190), gap);

        addWeighted(map, ExperienceEnvironmentEntry.slimEntry(a, "Gestalten / Prinzipien", "Game Model",
                "Define how your team plays", "workshop", false, () -> a.showPage("model")), -1, PremiumUi.dp(a, 96), gap);

        addWeighted(map, ExperienceEnvironmentEntry.slimEntry(a, "Coach K", "Coach K",
                "Put your next decision to the test", "intelligence", true, () -> a.showPage("coach")), -1, PremiumUi.dp(a, 104), 0);
        a.body.addView(map, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addWeighted(LinearLayout parent, View view, int width, int height, int bottomMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.bottomMargin = bottomMargin;
        parent.addView(view, params);
    }
}
