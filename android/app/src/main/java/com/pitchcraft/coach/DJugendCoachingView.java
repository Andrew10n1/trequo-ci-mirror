package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.List;
import java.util.Map;

/**
 * The D-Jugend tab's coaching section: team indicators, the engine's next actions with pin / skip,
 * and individual feedback per player. Reads the player file the coach already keeps; adds no
 * data. Android view code over DJugendCoaching (pure logic).
 */
final class DJugendCoachingView {
    private static final String PLAYER_FILE = "pitchcraft_playerdev";
    private static final String PLAYER_KEY = "data.v1";

    private DJugendCoachingView() {
    }

    static void render(final MainActivity a) {
        String today = DailySessionStore.dateString(System.currentTimeMillis());
        List<JSONObject> players = DJugendCoaching.youthPlayers(loadData(a));
        if (!players.isEmpty()) a.addSectionTitle("Team-Coaching");
        if (players.isEmpty()) {
            a.addText("Team-Coaching erscheint, sobald Kinder angelegt sind (Bereich Spieler & Wohlbefinden).");
            return;
        }
        for (String line : DJugendCoaching.teamIndicators(players, today)) a.addText(line);

        a.addSectionTitle("Nächste Schritte");
        KeyValueStore kv = new StoreKeyValue(a.store);
        Map<String, String> controls = DJugendCoaching.controls(kv, today);
        List<String> actions = DJugendCoaching.applyControls(
                DJugendCoaching.nextActions(players, today), controls);
        if (actions.isEmpty()) a.addText("Heute ist nichts fällig.");
        for (final String action : actions) {
            String state = DJugendCoaching.PIN.equals(controls.get(action)) ? " (pinned)" : "";
            a.addText(action + state);
            a.addButtonExplicit("Anheften", false, () -> {
                DJugendCoaching.setControl(kv, today, action,
                        DJugendCoaching.PIN.equals(controls.get(action)) ? "" : DJugendCoaching.PIN);
                a.showPage("djugend");
            });
            a.addButtonExplicit("Heute überspringen", false, () -> {
                DJugendCoaching.setControl(kv, today, action,
                        DJugendCoaching.SKIP.equals(controls.get(action)) ? "" : DJugendCoaching.SKIP);
                a.showPage("djugend");
            });
        }

        a.addSectionTitle("Rückmeldung zu einzelnen Kindern");
        for (JSONObject p : players) {
            DJugendCoaching.PlayerFeedback f = DJugendCoaching.forPlayer(p, today);
            a.addText(f.alias);
            for (String line : f.lines) a.addText(line);
            a.addText("Technische Beobachtung aus der heutigen Einheit festhalten:");
            for (final String focus : TechnicalObservations.FOCI) {
                final String playerId = p.optString("id");
                final String alias = f.alias;
                a.addButtonExplicit(focus, false, () -> chooseLevel(a, kv, today, playerId, alias, focus));
            }
        }
    }

    /** Asks the coach for the level on one focus, then stores it as a judged observation. */
    private static void chooseLevel(final MainActivity a, final KeyValueStore kv, final String today,
                                    final String playerId, String alias, final String focus) {
        ActivityStage.choiceSheet(a, alias + " · " + focus,
                TechnicalObservations.LEVEL_LABELS, null, which -> {
                    TechnicalObservations.add(kv, playerId, focus, which + 1, today);
                    a.showPage("djugend");
                }, null, null);
    }

    /** The stored player file, or null when it is missing or unreadable (the tab then shows no players). */
    static JSONObject loadData(MainActivity a) {
        SharedPreferences prefs = a.getSharedPreferences(PLAYER_FILE, Context.MODE_PRIVATE);
        String raw = prefs.getString(PLAYER_KEY, "{}");
        try {
            return new JSONObject(raw);
        } catch (Exception e) {
            // Corrupt player file: quarantine the only copy, never read-as-empty.
            PitchCraftStore.quarantineIn(prefs, PLAYER_KEY, raw);
            return null;
        }
    }
}
