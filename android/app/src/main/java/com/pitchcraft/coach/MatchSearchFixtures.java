package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fixture search across API-Football / football-data.org (direct key
 * or Coach K proxy), extracted from MatchSearchActivity in the
 * CI-1135 god-file debt paydown. Quota guard (7 date calls max) and
 * generation/source staleness checks unchanged.
 */
final class MatchSearchFixtures {
    private final MatchSearchActivity a;

    MatchSearchFixtures(MatchSearchActivity activity) {
        this.a = activity;
    }

    void searchFixtures(final String team, final String from, final String to) {
        final int gen = a.nextGen();
        final String source = a.fixtureSource;
        new Thread(() -> {
            String body;
            List<FixtureSearch.Fixture> found;
            Map<String, String> headers = new HashMap<>();
            String planError = "";
            if ("api-football".equals(a.fixtureSource) && !a.keys.hasApiFootballKey()
                    && a.keys.hasValidProxy()) {
                // R-02 proxy path: provider key stays server-side. One
                // date-range call (proxy op a.fixtures), same parser.
                body = MatchSearchProxy.unwrapData(MatchSearchFetcher.fetchProxy(
                        a.keys.proxyUrl(), a.keys.proxyToken(),
                        MatchSearchProxy.fixturesRequest("api-football", null, from, to)));
                planError = body == null ? "" : FixtureSearch.ApiFootball.planError(body);
                found = FixtureSearch.forTeam(
                        body == null ? new ArrayList<>() : FixtureSearch.ApiFootball.parse(body),
                        team);
            } else if ("api-football".equals(a.fixtureSource)) {
                headers.put(FixtureSearch.ApiFootball.KEY_HEADER, a.keys.apiFootballKey());
                // D-05: honour from..to (one ?date= call per day, capped at
                // 7 days to protect the 100/day quota); plan errors surface.
                List<FixtureSearch.Fixture> all = new ArrayList<>();
                body = null;
                String day = from;
                for (int i = 0; i < 7 && day != null && !day.isEmpty(); i++) {
                    String b = MatchSearchFetcher.fetchText(
                            FixtureSearch.ApiFootball.fixturesByDateUrl(day), headers);
                    if (b == null) break;
                    body = b;
                    planError = FixtureSearch.ApiFootball.planError(b);
                    if (!planError.isEmpty()) break;
                    all.addAll(FixtureSearch.ApiFootball.parse(b));
                    if (to == null || to.isEmpty() || day.compareTo(to) >= 0) break;
                    day = MatchIndex.shiftDate(day, 1);
                }
                found = FixtureSearch.forTeam(all, team);
            } else if (!a.keys.hasFootballDataKey() && a.keys.hasValidProxy()) {
                body = MatchSearchProxy.unwrapData(MatchSearchFetcher.fetchProxy(
                        a.keys.proxyUrl(), a.keys.proxyToken(),
                        MatchSearchProxy.fixturesRequest("football-data.org", null, from, to)));
                found = FixtureSearch.FootballDataOrg.parse(body);
                found = FixtureSearch.forTeam(found, team);
            } else {
                headers.put(FixtureSearch.FootballDataOrg.KEY_HEADER, a.keys.footballDataKey());
                body = MatchSearchFetcher.fetchText(
                        FixtureSearch.FootballDataOrg.matchesUrl(from, to), headers);
                found = FixtureSearch.FootballDataOrg.parse(body);
                found = FixtureSearch.forTeam(found, team);
            }
            final List<FixtureSearch.Fixture> out = found;
            final boolean failed = body == null;
            final String plan = planError;
            a.runOnUiThread(() -> {
                if (!a.onRoute(gen, 1) || !source.equals(a.fixtureSource)) return;
                a.fixtures = out;
                a.status = !plan.isEmpty()
                        ? FixtureSearch.ApiFootball.planBlockMessage(plan,
                                FixtureSearch.ApiFootball.FREE_PLAN_LAST_SEASON)
                        : failed ? "Couldn't search a.fixtures — check the connection and the key."
                        : out.isEmpty() ? "No a.fixtures found for that search." : "";
                a.render();
            });
        }).start();
    }
}
