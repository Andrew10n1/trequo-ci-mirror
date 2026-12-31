package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Home environment map (degraded-path entries), extracted
 * from HomeHub in the CI-1135 god-file debt paydown.
 * Redesign16: room 02 continued in the one exhibit
 * grammar -- room head, numbered index entries for the
 * four lanes, decision line, load cells with selected
 * state as a word, hairline custom-load input, plaque
 * doors for IDP and the three environments. No section
 * title/head, old buttons, filled-dot marker, boxed
 * input or photo/slim tiles; destinations, load keys,
 * custom range and IDP logic unchanged, words EN+DE.
 */
final class HomeEnvironmentMap {
    private final MainActivity a;
    private final HomeHub home;

    HomeEnvironmentMap(MainActivity activity, HomeHub home) {
        this.a = activity;
        this.home = home;
    }

    void addEnvironmentMap() {
        boolean german = "de".equals(
                Locale.getDefault().getLanguage());
        // The scenarios asset is bundled and immutable;
        // parse once per activity lifetime (cache on
        // HomeHub), due count fresh from stored attempts.
        if (home.decisionScenarios == null) {
            try {
                JSONArray parsed = new JSONObject(
                        DecisionTrainerScreen.readAsset(a,
                                "decision_scenarios.json"))
                        .optJSONArray("scenarios");
                if (parsed != null)
                    home.decisionScenarios = parsed;
            } catch (Exception ignored) {
                // keep the plain wording when unreadable
            }
        }
        int due = 0;
        int struggling = 0;
        try {
            DecisionEngine engine = new DecisionEngine(
                    home.decisionScenarios,
                    new StoreKeyValue(a.store));
            if (engine.hasAttempts()) {
                due = engine.dueReviewCount(
                        System.currentTimeMillis());
                struggling = engine.struggles().size();
            }
        } catch (Exception ignored) {
            // keep the plain wording when unreadable
        }

        // Room 02: the personal route, same number and
        // head as the healthy first-use route.
        boolean firstUse =
                a.store.get("route.seen.v1", "").isEmpty();
        LinearLayout.LayoutParams headParams =
                new LinearLayout.LayoutParams(-1, -2);
        headParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.ROOM_GAP_DP);
        a.body.addView(HomeExhibit.roomHead(a, "02",
                firstUse ? a.getString(
                                R.string.home_route_title_start)
                        : a.getString(
                                R.string.personal_route_title),
                a.getString(
                        R.string.home_route_work_title)),
                headParams);
        if (firstUse) {
            // Not marked seen here: this degraded fallback
            // may render below the fold; only the healthy
            // route's explicit dismiss retires it.
            TextView lanesLine = HomeExhibit.wallLabel(a,
                    a.getString(R.string
                            .home_route_four_lanes_below));
            LinearLayout.LayoutParams lanesParams =
                    new LinearLayout.LayoutParams(-1, -2);
            lanesParams.topMargin = PremiumUi.dp(a,
                    HomeExhibit.COPY_GAP_DP);
            a.body.addView(lanesLine, lanesParams);
        }

        boolean djRun =
                !a.store.get("djugend.run.v1", "").isEmpty();
        boolean boardSaved =
                a.store.getArray("board.scenarios").length() > 0;
        String[] lanes = {
                a.getString(R.string.home_route_lane_licence),
                "D-Jugend",
                a.getString(R.string.home_route_lane_analysis),
                a.getString(R.string.home_route_lane_board)};
        String[] nexts = {
                a.getString(R.string.home_route_next_licence),
                djRun ? a.getString(R.string
                                .home_route_next_djugend_run)
                        : a.getString(R.string
                                .home_route_next_djugend_plan),
                a.getString(R.string.home_route_next_analysis),
                boardSaved ? a.getString(R.string
                                .home_route_next_board_saved)
                        : a.getString(R.string
                                .home_route_next_board_new)};
        Runnable[] doors = {
                () -> a.showPage("learn"),
                () -> a.showPage("djugend"),
                () -> a.showPage("study"),
                () -> a.showPage("boardpro")};
        for (int i = 0; i < lanes.length; i++) {
            LinearLayout entry = HomeExhibit.indexEntry(a,
                    String.format(Locale.ROOT, "%02d", i + 1),
                    lanes[i],
                    HomeExhibit.routeDetail(nexts[i]),
                    true,
                    lanes[i] + ". " + nexts[i],
                    doors[i]);
            entry.setTag("home-route-lane-" + i);
            a.body.addView(entry);
        }

        TextView decision = HomeExhibit.wallLabel(a,
                HomeExhibit.decisionLine(german, due,
                        struggling));
        LinearLayout.LayoutParams decisionParams =
                new LinearLayout.LayoutParams(-1, -2);
        decisionParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
        a.body.addView(decision, decisionParams);

        // Load label (redesign18): degraded room 02
        // never got the healthy room 02 load label
        // (redesign17); same words, same tag, one grammar.
        TextView loadHead = HomeExhibit.wallLabel(a,
                HomeExhibit.loadHeadLabel(german));
        loadHead.setTag("home-route-load-label");
        LinearLayout.LayoutParams loadHeadParams =
                new LinearLayout.LayoutParams(-1, -2);
        loadHeadParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
        a.body.addView(loadHead, loadHeadParams);
        LinearLayout loadRow = a.row(a);
        for (int mins : new int[]{15, 25, 35}) {
            final int load = mins;
            boolean on = DailySession.budgetMin(
                    new StoreKeyValue(a.store)) == load;
            String loadLabel = HomeExhibit.loadLabel(german,
                    a.getString(
                            R.string.home_route_load_today,
                            load),
                    on);
            TextView cell = HomeExhibit.plaqueCell(a,
                    loadLabel, on, () -> {
                        a.store.putInt(
                                DailySession.KEY_BUDGET, load);
                        a.toast(a.getResources()
                                .getQuantityString(R.plurals
                                                .home_route_load_toast,
                                        load, load));
                        a.showPage("home");
                    });
            loadRow.addView(cell,
                    new LinearLayout.LayoutParams(0, -2, 1));
        }
        a.body.addView(loadRow);

        // Custom load: any 5..120 minutes, same budget key.
        android.widget.EditText customLoad =
                HomeExhibit.loadInput(a, a.getString(
                        R.string.coaching_custom_load));
        customLoad.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams customParams =
                new LinearLayout.LayoutParams(-1, -2);
        customParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.COPY_GAP_DP);
        a.body.addView(customLoad, customParams);
        LinearLayout.LayoutParams customDoorParams =
                new LinearLayout.LayoutParams(-1, -2);
        customDoorParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.COPY_GAP_DP);
        a.body.addView(HomeExhibit.plaqueAction(a,
                german ? "Eigene Belastung \u00FCbernehmen"
                        : "Set custom load",
                () -> {
                    try {
                        int mins = Integer.parseInt(customLoad
                                .getText().toString().trim());
                        if (mins < 5 || mins > 120) {
                            a.toast(a.getString(R.string
                                    .home_route_custom_range));
                            return;
                        }
                        a.store.putInt(
                                DailySession.KEY_BUDGET, mins);
                        a.toast(a.getResources()
                                .getQuantityString(R.plurals
                                                .home_route_load_toast,
                                        mins, mins));
                        a.showPage("home");
                    } catch (NumberFormatException ex) {
                        a.toast(a.getString(R.string
                                .home_route_custom_number));
                    }
                }), customDoorParams);

        // IDP reviews due surface on Home, not only in IDP.
        try {
            String rawIdp = a.getSharedPreferences(
                    "pitchcraft_playerdev",
                    android.content.Context.MODE_PRIVATE)
                    .getString(PlayerIdp.KEY, "");
            int idpDue = 0;
            String today = DailySessionStore.dateString(
                    System.currentTimeMillis());
            final String idpBlob =
                    rawIdp == null ? "" : rawIdp;
            KeyValueStore idpKv = new KeyValueStore() {
                @Override public String get(String key,
                                            String fallback) {
                    return idpBlob;
                }
                @Override public void put(String key,
                                          String value) { }
            };
            for (PlayerIdp.Plan p
                    : new PlayerIdp(idpKv).all())
                idpDue += p.reviewsDue(today);
            if (idpDue > 0) {
                LinearLayout.LayoutParams idpParams =
                        new LinearLayout.LayoutParams(-1, -2);
                idpParams.topMargin = PremiumUi.dp(a,
                        HomeExhibit.COPY_GAP_DP);
                a.body.addView(HomeExhibit.plaqueAction(a,
                        a.getResources().getQuantityString(
                                R.plurals.home_route_idp_due,
                                idpDue, idpDue),
                        () -> a.showPage("idp")), idpParams);
            }
        } catch (RuntimeException ignored) {
            // IDP due line is additive; Home must not fail.
        }

        // The three environments as numbered index
        // entries continuing room 02; tags and spoken
        // names keep the env-treatment contract, words
        // now follow the frame language.
        TextView envHead = HomeExhibit.wallLabel(a,
                HomeExhibit.envHeadLabel(german));
        envHead.setTag("home-env-label");
        LinearLayout.LayoutParams envHeadParams =
                new LinearLayout.LayoutParams(-1, -2);
        envHeadParams.topMargin = PremiumUi.dp(a,
                HomeExhibit.BLOCK_GAP_DP);
        a.body.addView(envHead, envHeadParams);
        String[] kinds = {"spatial", "workshop",
                "intelligence"};
        Runnable[] envDoors = {
                () -> a.showPage("boardpro"),
                () -> a.showPage("model"),
                () -> a.showPage("coach")};
        for (int i = 0; i < kinds.length; i++) {
            LinearLayout entry = HomeExhibit.indexEntry(a,
                    String.format(Locale.ROOT, "%02d", i + 5),
                    HomeExhibit.envDoorTitle(german,
                            kinds[i]),
                    HomeExhibit.envDoorDetail(german,
                            kinds[i]),
                    true,
                    HomeExhibit.envDoorCd(german, kinds[i]),
                    envDoors[i]);
            entry.setTag("env-treatment:" + kinds[i]);
            a.body.addView(entry);
        }
    }
}
