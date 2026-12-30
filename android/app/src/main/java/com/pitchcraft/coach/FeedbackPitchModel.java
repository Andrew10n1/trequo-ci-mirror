package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Data-to-visual mapping for the feedback pitch: what the user sees when the app checks their
 * reading against the log. The verdict lines stay (they are the data), but the picture is the
 * primary output — one glance at it should settle whether the call was right.
 *
 * What the log actually carries decides the picture. Logged events have a zone string
 * (defensive/middle/attacking) and a minute — no x/y coordinates anywhere (MatchClipStore
 * clips carry only a label, a URI and a minute too). So a dot's place inside its third is
 * schematic, never a true position: dots are spread deterministically inside their third from
 * the event's minute and its order in that third, so the same log always draws the same
 * picture. What the picture does show honestly is which third each event sits in, how many
 * sit in each third, and which third the reading claimed.
 *
 * The grid is TacticalPitch's 105 x 68 metres: thirds are 0-35 (defensive, our goal on the
 * left), 35-70 (middle), 70-105 (attacking). Dots plot the scoped side's events of the
 * claimed type — or every scoped event when the reading named no type. The distribution
 * strip counts every scoped event, of every type, per third: that is the actual distribution
 * the claim is judged against.
 */
final class FeedbackPitchModel {

    /** Grid the picture is drawn on: TacticalPitch metres, 105 long, 68 wide. */
    static final float GRID_W = 105f;
    static final float GRID_H = 68f;
    /** Third boundaries on that grid. */
    static final float THIRD_W = 35f;

    /** One plotted event. x/y are grid units; the dot's third is what the log actually says. */
    static final class Dot {
        final String team; // "us" or "them"
        final int zone; // 0 defensive, 1 middle, 2 attacking
        final float x;
        final float y;
        final int minute;

        Dot(String team, int zone, float x, float y, int minute) {
            this.team = team;
            this.zone = zone;
            this.x = x;
            this.y = y;
            this.minute = minute;
        }
    }

    /** Everything FeedbackPitchView draws, computed from a log and a check. */
    static final class Model {
        final List<Dot> dots;
        /** Scoped events per third, all types: the distribution strip. */
        final int[] zoneCounts;
        /** The third the reading claimed, or -1. */
        final int claimedZone;
        /** The first event type the reading named, or null. */
        final String claimedType;
        final FeedbackDataCheck.Verdict verdict;
        /** The one line the screen shows with the picture: the check's closing line. */
        final String oneLine;
        final boolean steady;

        Model(List<Dot> dots, int[] zoneCounts, int claimedZone, String claimedType,
                FeedbackDataCheck.Verdict verdict, String oneLine, boolean steady) {
            this.dots = dots;
            this.zoneCounts = zoneCounts;
            this.claimedZone = claimedZone;
            this.claimedType = claimedType;
            this.verdict = verdict;
            this.oneLine = oneLine;
            this.steady = steady;
        }

        /** Scoped events with a recorded third, all types. */
        int zonedTotal() {
            return zoneCounts[0] + zoneCounts[1] + zoneCounts[2];
        }

        /** Share of the zoned events sitting in one third, 0-100.
         * K4: an out-of-range third shares 0 instead of indexing out of bounds. */
        int zoneShare(int zone) {
            if (zone < 0 || zone >= zoneCounts.length) return 0;
            int total = zonedTotal();
            return total <= 0 ? 0 : (100 * zoneCounts[zone]) / total;
        }

        /** Share of the zoned events sitting in the claimed third, or -1 when none was claimed.
         * K4: an out-of-range claimed third is treated as none claimed. */
        int claimedZoneShare() {
            return claimedZone < 0 || claimedZone >= zoneCounts.length ? -1 : zoneShare(claimedZone);
        }

        /** How many plotted dots sit in one third. */
        int dotsInZone(int zone) {
            int n = 0;
            for (Dot d : dots) if (d.zone == zone) n++;
            return n;
        }
    }

    static Model from(List<MatchDataReport.Event> events, FeedbackDataCheck.Result check) {
        List<Dot> dots = new ArrayList<>();
        int[] zoneCounts = new int[3];
        int[] ordinalInZone = new int[3];
        String scope = check == null ? null : check.team;
        List<String> types = check == null ? null : check.types;
        int claimedZone = check == null ? -1 : check.zone;
        String claimedType = types == null || types.isEmpty() ? null : types.get(0);
        if (events != null) {
            for (MatchDataReport.Event e : events) {
                if (e == null) continue;
                int zone = MatchDataReport.zoneIndex(e.zone);
                // K4: bound-check both ways — zoneIndex promises -1/0/1/2, but a
                // future value outside that must not index zoneCounts out of bounds.
                if (zone < 0 || zone >= zoneCounts.length) continue;
                if (scope != null && !scope.equals(e.team)) continue;
                zoneCounts[zone]++;
                if (types != null && !types.isEmpty() && !types.contains(canonicalType(e.type))) continue;
                float[] at = place(zone, e.minute, ordinalInZone[zone]++);
                dots.add(new Dot(e.team, zone, at[0], at[1], e.minute));
            }
        }
        FeedbackDataCheck.Verdict verdict = check == null
                ? FeedbackDataCheck.Verdict.INCONCLUSIVE : check.verdict;
        String oneLine = check == null || check.lines.isEmpty()
                ? "" : check.lines.get(check.lines.size() - 1);
        boolean steady = check != null && check.steady;
        return new Model(dots, zoneCounts, claimedZone, claimedType, verdict, oneLine, steady);
    }

    /**
     * Schematic place inside a third: spread from the minute and the event's order in that
     * third, so identical minutes do not stack and the same log always draws the same picture.
     * The third is real; the spot inside it is not — the log carries no coordinates.
     */
    static float[] place(int zone, int minute, int ordinal) {
        float start = zone * THIRD_W;
        float h1 = frac(minute * 0.618034f + ordinal * 0.381966f + zone * 0.171f);
        float h2 = frac(minute * 0.381966f + ordinal * 0.754878f + zone * 0.317f);
        return new float[]{start + 3f + h1 * (THIRD_W - 6f), 6f + h2 * (GRID_H - 12f)};
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    /** A logged type string reduced to the canonical id the check matches on. */
    static String canonicalType(String type) {
        String t = type == null ? "" : type.trim().toLowerCase(java.util.Locale.ROOT);
        if (t.startsWith("recover")) return "recovery";
        if ("turnovers".equals(t)) return "turnover";
        if ("presses".equals(t)) return "press";
        if ("shots".equals(t)) return "shot";
        if ("chances".equals(t)) return "chance";
        if ("passes".equals(t)) return "pass";
        if ("tackles".equals(t)) return "tackle";
        if ("crosses".equals(t)) return "cross";
        if ("goals".equals(t)) return "goal";
        if ("line breaks".equals(t) || "line-breaks".equals(t)) return "linebreak";
        return t;
    }

    /** The logged events behind a stored match log, parsed the same way MatchDataReport does. */
    static List<MatchDataReport.Event> events(JSONArray raw) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        for (int i = 0; raw != null && i < raw.length(); i++) {
            JSONObject o = raw.optJSONObject(i);
            if (o == null) continue;
            out.add(new MatchDataReport.Event(o.optString("type"), o.optString("team"),
                    o.optString("zone"), o.optInt("minute", 0)));
        }
        return out;
    }
}
