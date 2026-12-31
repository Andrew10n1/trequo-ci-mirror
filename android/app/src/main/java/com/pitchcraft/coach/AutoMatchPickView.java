package com.pitchcraft.coach;

import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Auto-match on pick, pick-screen surface (resources wiring,
 * 2026-12-24). Kept out of MatchSearchActivity so that file stays
 * under its god-file ceiling. Checks the on-device event indexes
 * (famous missions/classics + cached StatsBomb/Wyscout index rows)
 * for the picked fixture and offers the import here instead of a
 * manual hunt. Never silent: exact gets an Import tap, fuzzy needs
 * an explicit confirm first, several get a picker, none keeps the
 * guided/clip/11footy next steps on the pick screen. No network, so
 * the match note is never blocked. Personal education use only.
 */
final class AutoMatchPickView {

    private AutoMatchPickView() {}

    static void render(MatchSearchActivity a, LinearLayout col,
                       KeyValueStore store, IndexedMatch picked,
                       String confirmedKey, Consumer<String> onConfirm,
                       Consumer<StatsBombCatalogue.CatalogueMatch> onImport,
                       Consumer<String> onError) {
        boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
        List<IndexedMatch> indexRows = new ArrayList<>(FamousMatches.all());
        indexRows.addAll(AnalyseHomeScreen.deserialiseIndexRows(
                store.get(AnalyseHomeScreen.STATS_BOMB_INDEX_KEY, "")));
        indexRows.addAll(AnalyseHomeScreen.deserialiseIndexRows(
                store.get(AnalyseHomeScreen.WYSCOUT_INDEX_KEY, "")));
        FixtureAutoMatch.Result result = FixtureAutoMatch.match(picked, indexRows);
        col.addView(TrequoUi.text(a, result.nextStep(german),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        for (FixtureAutoMatch.Candidate c : result.candidates) {
            if (!c.exact && !c.key().equals(confirmedKey)) {
                a.addCatalogueAction((german ? "Gleiches Spiel best\u00e4tigen: " : "Confirm same fixture: ") + c.identityLabel(),
                        () -> onConfirm.accept(c.key()));
                continue;
            }
            if ("StatsBomb".equals(c.provider)) {
                a.addCatalogueAction((german ? "Ereignisdaten importieren: " : "Import event data: ") + c.identityLabel(), () -> {
                    StatsBombCatalogue.CatalogueMatch cat =
                            new StatsBombCatalogue.CatalogueMatch();
                    try {
                        cat.matchId = Long.parseLong(c.ref);
                    } catch (NumberFormatException e) {
                        onError.accept(german ? "Diese StatsBomb-ID ist unlesbar \u2014 Katalogsuche "
                                + "oder gef\u00fchrtes Nur-Video nutzen."
                                : "That StatsBomb id is unreadable — use "
                                + "the catalogue search or guided video-only.");
                        return;
                    }
                    cat.date = c.match.date;
                    cat.competitionName = c.match.competition;
                    cat.seasonName = c.match.season;
                    cat.stage = c.match.stage;
                    cat.homeTeam = c.match.home;
                    cat.awayTeam = c.match.away;
                    cat.homeScore = c.match.homeScore;
                    cat.awayScore = c.match.awayScore;
                    cat.status = "available";
                    onImport.accept(cat);
                });
            } else {
                col.addView(TrequoUi.text(a, c.identityLabel()
                        + (german ? " \u2014 \u00fcber die Analyse-Suche \u00f6ffnen und Ereignisse "
                        + "importieren, oder unten gef\u00fchrt/Clip/11footy weiter."
                        : " — open it from Analyse home search to import its "
                        + "events, or continue guided/clip/11footy below."),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false));
            }
        }
    }
}
