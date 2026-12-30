package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * D-Jugend player development: observations in the five development areas, each with an evidence
 * label.
 *
 * <p>Evidence labels, from how much was observed:
 * <ul>
 *   <li>{@link #EVIDENCE_MEASURED}: at least {@link #MEASURED_MIN_OBSERVATIONS} observations on at
 *       least {@link #MEASURED_MIN_DATES} different days in the area.</li>
 *   <li>{@link #EVIDENCE_THIN}: some observations, but fewer than that. An impression, not a rating.</li>
 *   <li>{@link #EVIDENCE_ASSUMED}: no observation at all. This says nothing about the child.</li>
 * </ul>
 * A child is never given a development focus from thin or assumed evidence, and a single observation
 * can never be measured. Observations older than {@link #WINDOW_DAYS} days are not counted.
 *
 * <p>Observations are stored on the player's own file as {@code observations}; they stay on the
 * device. Pure logic, no Android imports.
 */
final class DJugendDevelopment {

    static final String STATE_OBSERVED = "beobachtet";
    static final String STATE_PARTIAL = "teilweise";
    static final String STATE_NOT_YET = "noch nicht";
    static final List<String> STATES = Collections.unmodifiableList(
            Arrays.asList(STATE_OBSERVED, STATE_PARTIAL, STATE_NOT_YET));

    static final String EVIDENCE_MEASURED = "measured";
    static final String EVIDENCE_THIN = "thin";
    static final String EVIDENCE_ASSUMED = "assumed";

    static final int MEASURED_MIN_OBSERVATIONS = 3;
    static final int MEASURED_MIN_DATES = 3;
    static final int WINDOW_DAYS = 90;

    static final String KEY_OBSERVATIONS = "observations";

    /** The five development areas from the observation guide (djugend-observation.json). */
    static final List<String> AREAS = Collections.unmodifiableList(Arrays.asList(
            "technisch-koordinativ", "koerperlich", "kognitiv", "mental", "sozial"));

    private static final String DATE_FORMAT = "yyyy-MM-dd";

    private DJugendDevelopment() {
    }

    /** One observation of one development item. */
    static final class Observation {
        final String at;
        final String area;
        final String item;
        final String state;
        final String sessionId;

        Observation(String at, String area, String item, String state, String sessionId) {
            this.at = at;
            this.area = area;
            this.item = item;
            this.state = state;
            this.sessionId = sessionId == null ? "" : sessionId;
        }

        JSONObject toJson() {
            try {
                JSONObject o = new JSONObject();
                o.put("at", at);
                o.put("area", area);
                o.put("item", item);
                o.put("state", state);
                if (!sessionId.isEmpty()) o.put("sessionId", sessionId);
                return o;
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Evidence and facts for one area. */
    static final class AreaSummary {
        final String area;
        final String evidence;
        final int observed;
        final int partial;
        final int notYet;
        final int dates;
        /** Share of "observed" plus half of "partial", 0 to 1. -1 when there are no observations. */
        final double score;
        final String line;

        AreaSummary(String area, String evidence, int observed, int partial, int notYet, int dates,
                    double score, String line) {
            this.area = area;
            this.evidence = evidence;
            this.observed = observed;
            this.partial = partial;
            this.notYet = notYet;
            this.dates = dates;
            this.score = score;
            this.line = line;
        }

        int total() {
            return observed + partial + notYet;
        }
    }

    /** A player's development as of one day: five area summaries and one optional focus. */
    static final class Development {
        final String alias;
        final List<AreaSummary> areas = new ArrayList<>();
        /** Area to practise, or "" when no area has measured evidence with room to grow. */
        final String focusArea;
        final List<String> lines = new ArrayList<>();

        Development(String alias, String focusArea) {
            this.alias = alias;
            this.focusArea = focusArea;
        }

        AreaSummary summary(String area) {
            for (AreaSummary s : areas) {
                if (s.area.equals(area)) return s;
            }
            return null;
        }
    }

    static String evidenceLabel(String evidence) {
        if (EVIDENCE_MEASURED.equals(evidence)) return "gemessen";
        if (EVIDENCE_THIN.equals(evidence)) return "dünn belegt";
        return "angenommen";
    }

    /** Observations on the player file, oldest first. Invalid entries are dropped. */
    static List<Observation> observations(JSONObject player) {
        List<Observation> out = new ArrayList<>();
        JSONArray arr = player == null ? null : player.optJSONArray(KEY_OBSERVATIONS);
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String at = o.optString("at", "");
            String area = o.optString("area", "");
            String state = o.optString("state", "");
            if (!validDate(at) || !AREAS.contains(area) || !STATES.contains(state)) continue;
            out.add(new Observation(at, area, o.optString("item", ""), state, o.optString("sessionId", "")));
        }
        Collections.sort(out, new Comparator<Observation>() {
            @Override
            public int compare(Observation a, Observation b) {
                return a.at.compareTo(b.at);
            }
        });
        return out;
    }

    /** Returns a copy of the player with the new observations appended. Input is not modified. */
    static JSONObject withObservations(JSONObject player, List<Observation> added) {
        try {
            JSONObject copy = new JSONObject(player.toString());
            JSONArray arr = copy.optJSONArray(KEY_OBSERVATIONS);
            if (arr == null) {
                arr = new JSONArray();
                copy.put(KEY_OBSERVATIONS, arr);
            }
            for (Observation o : added) arr.put(o.toJson());
            return copy;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Development of one player as of {@code today} (yyyy-MM-dd). */
    static Development forPlayer(JSONObject player, String today) {
        List<Observation> all = observations(player);
        List<Observation> recent = new ArrayList<>();
        for (Observation o : all) {
            int age = DJugendCoaching.daysBetween(o.at, today);
            if (age >= 0 && age <= WINDOW_DAYS) recent.add(o);
        }

        List<AreaSummary> summaries = new ArrayList<>();
        for (String area : AREAS) {
            summaries.add(summarise(area, recent));
        }

        String focus = "";
        double lowest = Double.MAX_VALUE;
        for (AreaSummary s : summaries) {
            if (!EVIDENCE_MEASURED.equals(s.evidence)) continue;
            if (s.score >= 1.0) continue;
            if (s.score < lowest) {
                lowest = s.score;
                focus = s.area;
            }
        }

        Development dev = new Development(player == null ? "" : player.optString("alias"), focus);
        dev.areas.addAll(summaries);
        for (AreaSummary s : summaries) dev.lines.add(s.line);
        if (focus.isEmpty()) {
            dev.lines.add("Kein Entwicklungsschwerpunkt: Für keinen Bereich gibt es genug Beobachtungen.");
        } else {
            dev.lines.add("Entwicklungsschwerpunkt zum Üben: " + focus + " (gemessen).");
        }
        return dev;
    }

    private static AreaSummary summarise(String area, List<Observation> recent) {
        List<Observation> mine = new ArrayList<>();
        for (Observation o : recent) {
            if (o.area.equals(area)) mine.add(o);
        }
        int observed = 0, partial = 0, notYet = 0;
        Set<String> days = new HashSet<>();
        for (Observation o : mine) {
            days.add(o.at);
            if (STATE_OBSERVED.equals(o.state)) observed++;
            else if (STATE_PARTIAL.equals(o.state)) partial++;
            else notYet++;
        }
        int n = mine.size();
        String evidence;
        if (n == 0) evidence = EVIDENCE_ASSUMED;
        else if (n >= MEASURED_MIN_OBSERVATIONS && days.size() >= MEASURED_MIN_DATES) evidence = EVIDENCE_MEASURED;
        else evidence = EVIDENCE_THIN;

        double score = n == 0 ? -1 : (observed + 0.5 * partial) / n;
        String line;
        if (n == 0) {
            line = area + " (" + evidenceLabel(evidence) + "): Noch keine Beobachtung. Das sagt nichts über das Kind.";
        } else if (EVIDENCE_THIN.equals(evidence)) {
            line = area + " (" + evidenceLabel(evidence) + "): " + n + " Beobachtung(en) an "
                    + days.size() + " Tag(en). Ein Eindruck, kein Urteil.";
        } else {
            line = area + " (" + evidenceLabel(evidence) + "): " + observed + " beobachtet, "
                    + partial + " teilweise, " + notYet + " noch nicht, an " + days.size() + " Tagen.";
        }
        return new AreaSummary(area, evidence, observed, partial, notYet, days.size(), score, line);
    }

    private static boolean validDate(String at) {
        return DJugendCoaching.daysBetween(at, at) == 0;
    }
}
