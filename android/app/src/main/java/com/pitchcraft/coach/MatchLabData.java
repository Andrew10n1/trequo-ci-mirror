package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure data helpers for the study workbench, extracted unchanged in behaviour from
 * {@link MatchLabScreen} (audit item 6, 10 Dec 2026, base main b2d535b). MatchLabScreen keeps
 * the screens and calls these qualified; this class owns only the functions that need no
 * Activity or View, so they can be unit-tested directly.
 *
 * <p>Programmatic Views are a deliberate choice and are unchanged by this extraction.
 */
final class MatchLabData {

    /**
     * Goals for one team, counted from the parsed goals. The own goal carries its team in the
     * asset (Mandžukić 17' is a France goal), so France counts 4 and Croatia 2 — the 4–2
     * scoreline, not the 3–2 goals-from-shots. Pure, so the table's honesty is unit-tested
     * (see StudyWorkbenchTest).
     */
    static int goalsForTeam(List<StudyMatchSample.Goal> goals, String team) {
        int n = 0;
        if (goals == null) return 0;
        for (StudyMatchSample.Goal g : goals) if (g != null && team.equals(g.team)) n++;
        return n;
    }

    /** Strip the " (n)" count off a top-passer label ("Brozovic (99)" -> "Brozovic"). */
    static String passName(String label) {
        int i = label.lastIndexOf(" (");
        return i > 0 ? label.substring(0, i) : label;
    }

    /** The session your match belongs to: the day its latest event was logged, or today. */
    static String mineSession(JSONArray events) {
        long latest = 0;
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject o = events.optJSONObject(i);
            if (o == null) continue;
            latest = Math.max(latest, o.optLong("time", o.optLong("t", 0)));
        }
        return latest > 0 ? StudySession.key(latest) : StudySession.today();
    }

    /** The identities of this log's events, the rule Match Analysis Notes already uses. */
    static Set<String> matchIds(JSONArray events) {
        Set<String> ids = new HashSet<>();
        if (events == null) return ids;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            long ts = e.optLong("time", e.optLong("t", 0));
            if (ts > 0) ids.add(MatchReviewEngine.eventId(ts, e));
        }
        return ids;
    }
}
