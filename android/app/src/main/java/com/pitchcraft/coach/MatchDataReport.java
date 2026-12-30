package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deeper read of a match log than the headline counts: how the events spread across fifteen-minute
 * bands, which event types dominate each side, and how the play sits across the three thirds.
 *
 * Everything here is arithmetic over what the coach logged. A "read" is a question the numbers
 * raise, never a finding, a cause or a prescription, and a log short of {@link #STEADY_LOG} events
 * says so rather than producing a pattern.
 */
final class MatchDataReport {
    /** Below this many events, any spread is noise; the report says so instead of scoring it. */
    static final int STEADY_LOG = 30;
    static final int BANDS = 6;

    static final class Event {
        String type = "";
        String team = "us";
        String zone = "";
        int minute;
        /** StatsBomb provider xG for a shot (0 when the event carries none or an
         * unusable value — non-finite or outside [0,1] joins the no-xG bucket and
         * is counted outside the totals, never clamped; a hand-logged event never
         * gets an invented xG). Only "shot" and "goal" events count toward xG. */
        double xg;
        /** Passer and receiver for pass/linebreak events. The passer is the event's player
         * (the Android log stores it under "player"; StatsBomb passes carry it too). The
         * receiver is logged only for Key pass / Line break; every other event has "".
         * Only an explicitly logged pair makes a pass-network edge (see passNetwork). */
        String passer = "";
        String receiver = "";

        Event() {
        }

        Event(String type, String team, String zone, int minute) {
            this(type, team, zone, minute, 0);
        }

        Event(String type, String team, String zone, int minute, double xg) {
            this(type, team, zone, minute, xg, "", "");
        }

        Event(String type, String team, String zone, int minute, double xg, String passer, String receiver) {
            this.type = type == null ? "" : type;
            this.team = "them".equals(team) ? "them" : "us";
            this.zone = zone == null ? "" : zone;
            this.minute = Math.max(0, minute);
            this.xg = Double.isFinite(xg) && xg >= 0.0 && xg <= 1.0 ? xg : 0.0;
            this.passer = passer == null ? "" : passer.trim();
            this.receiver = receiver == null ? "" : receiver.trim();
        }

        int band() {
            if (minute <= 0) return -1;
            return Math.min(BANDS - 1, (minute - 1) / 15);
        }
    }

    static final String[][] BAND_LABELS = {
            {"0\u201315", "15\u201330", "30\u201345", "45\u201360", "60\u201375", "75\u201390"}
    };

    int n;
    int unknownMinute;
    /** The events themselves, kept so the pitch map can plot them; same order as logged. */
    final List<Event> logged = new ArrayList<>();
    /** Totals per (third, band), either side — the pitch heat grid. */
    final int[][] heatCounts = new int[3][BANDS];
    final int[][] bandCounts = new int[BANDS][2]; // [band][0=us, 1=them]
    final Map<String, int[]> byType = new LinkedHashMap<>();
    final int[] zonesUs = new int[3];
    final int[] zonesThem = new int[3];
    int usTotal;
    int themTotal;
    /**
     * The events this report was built from, in log order (Lane 6 deepening 2). The
     * aggregates above cannot answer a type inside a zone — this list can, so the
     * cross-tabulation ({@link #countOfTypeInZone}) reads it, not the aggregates.
     */
    final List<Event> events = new ArrayList<>();

    /** Provider xG totals (shots + goals only; 0 when no shot carries xG). */
    double xgUs;
    double xgThem;
    /** Provider xG per half: [half 0 = minute <= 45, half 1 = minute > 45][side 0 = us, 1 = them]. */
    final double[][] xgByHalf = new double[2][2];
    /** Cumulative provider xG after each shot, in minute order. */
    final List<XgPoint> xgTimeline = new ArrayList<>();
    /** Provider xG value of every shot that carries one, per side, for the
     * approx. goal-count range ({@link AnalysisConfidence#xgSum}). Shots
     * without provider xG are counted separately and never given a value. */
    final List<Double> xgShotValuesUs = new ArrayList<>();
    final List<Double> xgShotValuesThem = new ArrayList<>();
    int shotsWithoutXgUs;
    int shotsWithoutXgThem;

    /** One point on the cumulative-xG curve: the totals after the shot at this minute. */
    static final class XgPoint {
        final int minute;
        final double us;
        final double them;

        XgPoint(int minute, double us, double them) {
            this.minute = minute;
            this.us = us;
            this.them = them;
        }
    }

    /** True when any shot carries provider xG. Hand-logged events never do. */
    boolean hasXg() {
        return xgUs > 0 || xgThem > 0;
    }

    /** Approx. goal-count range around one side's provider xG total. */
    AnalysisConfidence.XgSum xgUncertainty(String team) {
        return AnalysisConfidence.xgSum(
                "them".equals(team) ? xgShotValuesThem : xgShotValuesUs);
    }

    /** Share of events with a minute recorded, or NaN when the log is empty. */
    double minuteCoverage() {
        return n == 0 ? Double.NaN : (double) (n - unknownMinute) / n;
    }

    /** Share of events with a zone recorded, or NaN when the log is empty. */
    double zoneCoverage() {
        if (n == 0) return Double.NaN;
        int placed = zonesUs[0] + zonesUs[1] + zonesUs[2]
                + zonesThem[0] + zonesThem[1] + zonesThem[2];
        return (double) placed / n;
    }

    /**
     * Field-completeness coverage for the reliability grade: the worse of
     * minute and zone completeness. This is completeness of the fields in
     * this report, never completeness of the match, which a hand log (or a
     * trimmed sample) cannot know from inside.
     */
    double fieldCoverage() {
        if (n == 0) return Double.NaN;
        return Math.min(minuteCoverage(), zoneCoverage());
    }

    AnalysisConfidence.Grade reliabilityGrade() {
        return AnalysisConfidence.grade(n, fieldCoverage());
    }

    /** One line: n, field coverage and the reliability grade for this report. */
    String confidenceLine() {
        return confidenceLine(AnalysisConfidence.german());
    }

    String confidenceLine(boolean german) {
        return AnalysisConfidence.reliabilityReading(
                MatchDataReportCopy.copy(german, MatchDataReportCopy.C_THIS_REPORT), n,
                fieldCoverage(),
                MatchDataReportCopy.copy(german, MatchDataReportCopy.C_COVERAGE_LABEL), german);
    }

    /**
     * Calibration of provider xG against goals on the shots in this report
     * (both sides). One match is far too few shots to judge a provider
     * model; the reading says so through its n and instability caveat.
     */
    AnalysisConfidence.Calibration xgCalibration() {
        List<Double> probabilities = new ArrayList<>();
        List<Boolean> outcomes = new ArrayList<>();
        for (Event e : events) {
            if (e == null || !isShotForXg(e.type) || e.xg <= 0) continue;
            probabilities.add(Math.min(1.0, e.xg));
            outcomes.add("goal".equals(e.type.trim().toLowerCase(java.util.Locale.ROOT)));
        }
        double[] p = new double[probabilities.size()];
        boolean[] y = new boolean[outcomes.size()];
        for (int i = 0; i < p.length; i++) {
            p[i] = probabilities.get(i);
            y[i] = outcomes.get(i);
        }
        return AnalysisConfidence.calibration(p, y, 10);
    }

    /** Provider xG total for one side ("us" or "them"). */
    double xg(String team) {
        return "them".equals(team) ? xgThem : xgUs;
    }

    /** Provider xG for one side in one half (1 = minute <= 45, 2 = minute > 45). */
    double xg(String team, int half) {
        int h = half == 2 ? 1 : 0;
        return xgByHalf[h]["them".equals(team) ? 1 : 0];
    }

    /** Cumulative provider xG after each shot, in minute order (a copy). */
    List<XgPoint> cumulativeXgByMinute() {
        return new ArrayList<>(xgTimeline);
    }

    /** True when this event type is a shot for xG purposes: a shot, or a goal (a shot that scored). */
    static boolean isShotForXg(String type) {
        String t = type == null ? "" : type.trim().toLowerCase(java.util.Locale.ROOT);
        return "shot".equals(t) || "goal".equals(t);
    }

    static MatchDataReport of(List<Event> events) {
        MatchDataReport r = new MatchDataReport();
        if (events == null) return r;
        for (Event e : events) {
            if (e == null) continue;
            r.events.add(e);
            r.n++;
            r.logged.add(e);
            int side = "them".equals(e.team) ? 1 : 0;
            if (side == 0) r.usTotal++;
            else r.themTotal++;
            int band = e.band();
            if (band < 0) r.unknownMinute++;
            else r.bandCounts[band][side]++;
            String type = e.type.trim().toLowerCase(java.util.Locale.ROOT);
            if (!type.isEmpty()) {
                int[] counts = r.byType.get(type);
                if (counts == null) {
                    counts = new int[2];
                    r.byType.put(type, counts);
                }
                counts[side]++;
            }
            int zone = zoneIndex(e.zone);
            if (zone >= 0) {
                if (side == 0) r.zonesUs[zone]++;
                else r.zonesThem[zone]++;
                if (band >= 0) r.heatCounts[zone][band]++;
            }
            if (isShotForXg(e.type) && e.xg > 0) {
                int half = e.minute > 45 ? 1 : 0;
                if (side == 0) {
                    r.xgUs += e.xg;
                    r.xgShotValuesUs.add(e.xg);
                } else {
                    r.xgThem += e.xg;
                    r.xgShotValuesThem.add(e.xg);
                }
                r.xgByHalf[half][side] += e.xg;
            } else if (isShotForXg(e.type)) {
                if (side == 0) r.shotsWithoutXgUs++;
                else r.shotsWithoutXgThem++;
            }
        }
        // Cumulative xG curve: shots in minute order (stable — equal minutes keep log order).
        List<Event> shots = new ArrayList<>();
        for (Event e : events) if (e != null && isShotForXg(e.type) && e.xg > 0) shots.add(e);
        shots.sort((a, b) -> Integer.compare(a.minute, b.minute));
        double cumUs = 0, cumThem = 0;
        for (Event e : shots) {
            if ("them".equals(e.team)) cumThem += e.xg;
            else cumUs += e.xg;
            r.xgTimeline.add(new XgPoint(e.minute, cumUs, cumThem));
        }
        return r;
    }

    static MatchDataReport fromEvents(JSONArray events) {
        return of(parseEvents(events));
    }

    /** The logged-event list for a stored JSONArray (the shape fromEvents reads). */
    static List<Event> parseEvents(JSONArray events) {
        List<Event> list = new ArrayList<>();
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject o = events.optJSONObject(i);
            if (o == null) continue;
            String zone = o.optString("zone");
            if (zone == null || zone.trim().isEmpty()) zone = zoneFromX(o.optDouble("x", Double.NaN));
            String type = o.optString("type");
            // Passer/receiver only for pass/linebreak events: the passer is the logged player
            // (or an explicit "passer" key when present); anything else has no passer.
            String passer = "";
            String receiver = "";
            if (isLinkType(type)) {
                passer = o.optString("passer");
                if (passer == null || passer.trim().isEmpty()) passer = o.optString("player");
                receiver = o.optString("receiver");
            }
            list.add(new Event(type, o.optString("team"), zone, o.optInt("minute", 0),
                    o.optDouble("xg", 0), passer, receiver));
        }
        return list;
    }

    /**
     * Zone from a 0–100 x coordinate, the same thirds as {@code js/match.js zones()}:
     * x &lt; 100/3 defensive, x &lt; 200/3 middle, else attacking. Only used when the event
     * carries no zone string — an Android-logged zone is never overwritten. Out-of-range
     * or missing x gives "" (no zone). StatsBomb events use the 120-scale thirds in
     * {@link StatsBombStore#third} via {@link StatsBombReportAdapter}, not this method.
     */
    static String zoneFromX(double x) {
        if (Double.isNaN(x) || x < 0 || x > 100) return "";
        if (x < 100.0 / 3.0) return "Defensive third";
        if (x < 200.0 / 3.0) return "Middle third";
        return "Attacking third";
    }

    static int zoneIndex(String zone) {
        String z = zone == null ? "" : zone.toLowerCase(java.util.Locale.ROOT);
        if (z.startsWith("defensive")) return 0;
        if (z.startsWith("middle")) return 1;
        if (z.startsWith("attacking")) return 2;
        return -1;
    }

    boolean steady() {
        return n >= STEADY_LOG;
    }

    String caution() {
        return caution(AnalysisConfidence.german());
    }

    String caution(boolean german) {
        if (steady()) return "";
        return MatchDataReportCopy.fmt(german,
                n == 1 ? MatchDataReportCopy.C_CAUTION_ONE : MatchDataReportCopy.C_CAUTION_MANY,
                n, STEADY_LOG);
    }

    int busiestBand() {
        int best = -1, bestCount = 0;
        for (int i = 0; i < BANDS; i++) {
            int total = bandCounts[i][0] + bandCounts[i][1];
            if (total > bestCount) {
                bestCount = total;
                best = i;
            }
        }
        return bestCount == 0 ? -1 : best;
    }

    int emptiestBand() {
        boolean any = false;
        int worst = -1, worstCount = Integer.MAX_VALUE;
        for (int i = 0; i < BANDS; i++) {
            int total = bandCounts[i][0] + bandCounts[i][1];
            if (total == 0) continue;
            any = true;
            if (total < worstCount) {
                worstCount = total;
                worst = i;
            }
        }
        return any ? worst : -1;
    }

    /** The type with the most events for one side ("us" or "them"), or null when nothing is logged. */
    String topType(String team) {
        int side = "them".equals(team) ? 1 : 0;
        String best = null;
        int bestCount = 0;
        for (Map.Entry<String, int[]> e : byType.entrySet()) {
            if (e.getValue()[side] > bestCount) {
                bestCount = e.getValue()[side];
                best = e.getKey();
            }
        }
        return best;
    }

    int countOf(String type, String team) {
        int[] counts = byType.get(type == null ? "" : type.toLowerCase(java.util.Locale.ROOT));
        if (counts == null) return 0;
        return counts["them".equals(team) ? 1 : 0];
    }

    /**
     * One reading: a stable key the screen can act on, the question text, and the
     * numbers behind it. The key is what a practice task is built from
     * ({@link MatchReportPractice}); the text is what the learner reads. A read is
     * still a question the numbers raise, never a finding, a cause or a
     * prescription — the task it earns is the learner's, not the app's verdict.
     */
    static final class Read {
        final String key;
        final String text;
        /** The band the read is about (0-5), or -1 when it is not about a band. */
        final int band;
        /** The count the read is about (events in the quiet band, events without a
         * minute, events logged so far), or 0 when it is not about a count. */
        final int count;

        Read(String key, String text, int band, int count) {
            this.key = key == null ? "" : key;
            this.text = text == null ? "" : text;
            this.band = band;
            this.count = count;
        }
    }

    /**
     * Cross-tabulation (Lane 6 deepening 2): how many events of one type one side
     * logged in one third. Read off the stored events — the aggregates above cannot
     * answer it, which is why the report keeps the list. Zone index: 0 defensive,
     * 1 middle, 2 attacking; anything else reads 0.
     */
    int countOfTypeInZone(String type, String team, int zoneIndex) {
        if (zoneIndex < 0 || zoneIndex > 2) return 0;
        String want = type == null ? "" : type.trim().toLowerCase(java.util.Locale.ROOT);
        if (want.isEmpty()) return 0;
        String side = "them".equals(team) ? "them" : "us";
        int n = 0;
        for (Event e : events) {
            if (e == null) continue;
            if (!want.equals(e.type.trim().toLowerCase(java.util.Locale.ROOT))) continue;
            if (!side.equals(e.team)) continue;
            if (zoneIndex(e.zone) == zoneIndex) n++;
        }
        return n;
    }

    /** Plain-language readings of the spread. Each is a question the numbers raise. */
    List<String> reads() {
        return reads(AnalysisConfidence.german());
    }

    List<String> reads(boolean german) {
        List<String> out = new ArrayList<>();
        for (Read r : structuredReads(german)) out.add(r.text);
        return out;
    }

    /** The same readings, structured so each one can earn a practice task. */
    List<Read> structuredReads() {
        return structuredReads(AnalysisConfidence.german());
    }

    List<Read> structuredReads(boolean german) {
        List<Read> out = new ArrayList<>();
        if (n == 0) {
            out.add(new Read("empty-log",
                    MatchDataReportCopy.copy(german, MatchDataReportCopy.C_EMPTY), -1, 0));
            return out;
        }
        int band = busiestBand();
        int empty = emptiestBand();
        if (band >= 0 && empty >= 0 && band != empty) {
            int high = bandCounts[band][0] + bandCounts[band][1];
            int low = bandCounts[empty][0] + bandCounts[empty][1];
            if (high >= low * 2) {
                out.add(new Read("band-swing",
                        MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_BAND_SWING,
                                BAND_LABELS[0][band], high, BAND_LABELS[0][empty], low),
                        empty, low));
            }
        }
        if (unknownMinute > 0) {
            out.add(new Read("no-minute",
                    MatchDataReportCopy.fmt(german,
                            unknownMinute == 1 ? MatchDataReportCopy.C_NO_MINUTE_ONE
                                    : MatchDataReportCopy.C_NO_MINUTE_MANY,
                            unknownMinute),
                    -1, unknownMinute));
        }
        String ourTop = topType("us");
        String theirTop = topType("them");
        if (ourTop != null && theirTop != null) {
            out.add(new Read("type-asymmetry",
                    MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_TYPE_ASYMMETRY,
                            ourTop, countOf(ourTop, "us"), theirTop, countOf(theirTop, "them")),
                    -1, countOf(ourTop, "us")));
        }
        int usZones = zonesUs[0] + zonesUs[1] + zonesUs[2];
        if (hasXg()) {
            out.add(new Read("xg-split",
                    MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_XG_SPLIT,
                            fmt(xgUs), fmt(xgThem), fmt(xgByHalf[0][0]), fmt(xgByHalf[0][1]),
                            fmt(xgByHalf[1][0]), fmt(xgByHalf[1][1])),
                    -1, 0));
            int shotsWithoutXg = shotsWithoutXgUs + shotsWithoutXgThem;
            out.add(new Read("xg-uncertainty",
                    xgUncertainty("us").reading(
                                    MatchDataReportCopy.copy(german, MatchDataReportCopy.C_YOUR_XG),
                                    german) + " "
                            + xgUncertainty("them").reading(
                                    MatchDataReportCopy.copy(german, MatchDataReportCopy.C_THEIR_XG),
                                    german)
                            + " " + xgCalibration().reading(
                                    MatchDataReportCopy.copy(german,
                                            MatchDataReportCopy.C_XG_CALIBRATION_LABEL), german)
                            + (shotsWithoutXg > 0
                                    ? MatchDataReportCopy.fmt(german,
                                            shotsWithoutXg == 1
                                                    ? MatchDataReportCopy.C_SHOTS_NO_XG_ONE
                                                    : MatchDataReportCopy.C_SHOTS_NO_XG_MANY,
                                            shotsWithoutXg)
                                    : ""),
                    -1, xgShotValuesUs.size() + xgShotValuesThem.size()));
        }
        if (usZones > 0) {
            int top = zonesUs[2] >= zonesUs[0] && zonesUs[2] >= zonesUs[1] ? 2 : (zonesUs[0] >= zonesUs[1] ? 0 : 1);
            String name = MatchDataReportCopy.copy(german,
                    top == 0 ? MatchDataReportCopy.C_ZONE_DEF_YOURS
                            : (top == 1 ? MatchDataReportCopy.C_ZONE_MID
                                    : MatchDataReportCopy.C_ZONE_ATT));
            out.add(new Read("zone-cluster",
                    MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_ZONE_CLUSTER,
                            name, zonesUs[top], usZones,
                            AnalysisConfidence.proportionReading(
                                    MatchDataReportCopy.fmt(german,
                                            MatchDataReportCopy.C_ZONE_SHARE_LABEL, name),
                                    zonesUs[top], usZones, german),
                            AnalysisConfidence.shrinkageReading(
                                    MatchDataReportCopy.fmt(german,
                                            MatchDataReportCopy.C_ZONE_SHARE_SHORT, name),
                                    zonesUs[top], usZones, 1.0 / 3.0, STEADY_LOG,
                                    MatchDataReportCopy.copy(german,
                                            MatchDataReportCopy.C_EQUAL_THIRDS_PRIOR), german)),
                    -1, zonesUs[top]));
        }
        out.add(new Read("confidence", confidenceLine(german) + " "
                + AnalysisConfidence.proportionReading(
                        MatchDataReportCopy.copy(german,
                                MatchDataReportCopy.C_CONFIDENCE_SHARE_LABEL),
                        usTotal, n, german),
                -1, n));
        out.add(new Read("guided-interpretation", AnalysisConfidence.interpretation(
                MatchDataReportCopy.copy(german, MatchDataReportCopy.C_INTERP_MEANS),
                MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_INTERP_NOT,
                        AnalysisConfidence.eventDataCaveat(german)),
                MatchDataReportCopy.copy(german, MatchDataReportCopy.C_INTERP_NEXT),
                german).text(),
                -1, n));
        if (!steady()) out.add(new Read("thin-log", caution(german), -1, n));
        return out;
    }

    /**
     * The same readings, plus a "vs last match" delta against the most recent archived
     * summary. A null previous summary reads exactly like {@link #reads()}.
     */
    List<String> reads(MatchHistoryStore.Summary prev) {
        return reads(prev, AnalysisConfidence.german());
    }

    List<String> reads(MatchHistoryStore.Summary prev, boolean german) {
        List<String> out = reads(german);
        String delta = previousMatchRead(prev, german);
        if (!delta.isEmpty()) out.add(delta);
        return out;
    }

    /**
     * The "vs last match" delta sentence alone, or "" when there is no previous summary.
     * Kept separate so the screen can show it after the structured reads without
     * repeating every read twice.
     */
    String previousMatchRead(MatchHistoryStore.Summary prev) {
        return previousMatchRead(prev, AnalysisConfidence.german());
    }

    String previousMatchRead(MatchHistoryStore.Summary prev, boolean german) {
        if (prev == null || n == 0) return "";
        int shotsUs = countOf("shot", "us") + countOf("goal", "us");
        return MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_PREV_MATCH,
                prev.opponent.isEmpty()
                        ? MatchDataReportCopy.copy(german, MatchDataReportCopy.C_UNNAMED)
                        : prev.opponent,
                date(prev.at, german),
                prev.shotsUs, shotsUs, signed(shotsUs - prev.shotsUs),
                fmt(prev.xgUs), fmt(xgUs), signed2(xgUs - prev.xgUs),
                prev.goalsUs, countOf("goal", "us"),
                signed(countOf("goal", "us") - prev.goalsUs));
    }

    private static String date(long at, boolean german) {
        if (at <= 0) return MatchDataReportCopy.copy(german, MatchDataReportCopy.C_UNDATED);
        return new java.text.SimpleDateFormat("d MMM yyyy",
                german ? java.util.Locale.GERMAN : java.util.Locale.UK)
                .format(new java.util.Date(at));
    }

    private static String signed(int d) {
        return d > 0 ? "+" + d : String.valueOf(d);
    }

    private static String signed2(double d) {
        return (d > 0 ? "+" : "") + String.format(java.util.Locale.ROOT, "%.2f", d);
    }

    /**
     * Export-quality report text for share / PDF: headline counts with n,
     * band spread, every read (intervals and guided interpretation included),
     * xG uncertainty, and the methods / provenance / caveats footer.
     * sourceLabel names where the events came from; the no-arg form says
     * plainly that the report object does not record it, rather than
     * inventing a provenance.
     */
    String exportText() {
        return exportText("", AnalysisConfidence.german());
    }

    String exportText(boolean german) {
        return exportText("", german);
    }

    String exportText(String sourceLabel) {
        return exportText(sourceLabel, AnalysisConfidence.german());
    }

    String exportText(String sourceLabel, boolean german) {
        StringBuilder out = new StringBuilder();
        out.append(MatchDataReportCopy.copy(german, MatchDataReportCopy.C_EXPORT_TITLE))
                .append("\n");
        out.append("=================\n\n");
        if (n == 0) {
            out.append(MatchDataReportCopy.copy(german, MatchDataReportCopy.C_EMPTY))
                    .append("\n");
        } else {
            out.append(MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_EXPORT_COUNTS,
                    n, usTotal, themTotal)).append("\n");
            for (int band = 0; band < BANDS; band++) {
                String line = bandLine(band, german);
                if (line != null) out.append(line).append("\n");
            }
            if (!caution(german).isEmpty()) out.append(caution(german)).append("\n");
            for (String read : reads(german)) out.append(read).append("\n");
        }
        String source = sourceLabel == null || sourceLabel.isEmpty()
                ? MatchDataReportCopy.copy(german, MatchDataReportCopy.C_EXPORT_SOURCE_MISSING)
                : sourceLabel;
        return AnalysisConfidence.withMethodsFooter(out.toString(), source, n, fieldCoverage(),
                MatchDataReportCopy.copy(german, MatchDataReportCopy.C_EXPORT_SAMPLE_NOTE),
                german);
    }

    /** A compact "us \u00b7 them" line for one band, or null when the band holds nothing. */
    String bandLine(int band) {
        return bandLine(band, AnalysisConfidence.german());
    }

    String bandLine(int band, boolean german) {
        if (band < 0 || band >= BANDS) return null;
        int us = bandCounts[band][0], them = bandCounts[band][1];
        if (us + them == 0) return null;
        return MatchDataReportCopy.fmt(german, MatchDataReportCopy.C_BAND_LINE,
                BAND_LABELS[0][band], us, them);
    }

    // ---- Pitch-map geometry (UI/UX transformation, Dec 2026). Pure arithmetic over the same log:
    // the board plots events instead of listing them. Nothing above changes. ----

    /** One plotted event. x runs 0..1 from our goal to theirs; y runs 0..1 across the board. */
    static final class PlotPoint {
        String type = "";
        String team = "us";
        int minute;
        double x;
        double y;
        boolean goal;
        /** Expected goals of the chance, when the event carries it; 0 for a hand-logged event. */
        double xg;
        /** False when the event has no minute: plotted by third, never as if timed. */
        boolean timed;
    }

    /** Third names in the coach's language. Zone 0 defensive, 1 middle, 2 attacking. */
    static String thirdName(int zone) {
        return thirdName(zone, AnalysisConfidence.german());
    }

    static String thirdName(int zone, boolean german) {
        return MatchDataReportCopy.copy(german,
                zone == 0 ? MatchDataReportCopy.C_THIRD_DEF
                        : zone == 2 ? MatchDataReportCopy.C_THIRD_ATT
                                : MatchDataReportCopy.C_THIRD_MID);
    }

    /**
     * Every event as a point on the board. The log records a third, never an exact spot, so a point
     * sits at its third's centre line and is spread down the board by a fixed golden-ratio stagger —
     * deterministic, so the same log always draws the same board, and honest: the board says
     * "placed by third, not exact spot" next to it. Events with no minute are still plotted.
     */
    List<PlotPoint> plotPoints() {
        List<PlotPoint> out = new ArrayList<>();
        int[] seen = new int[3];
        for (Event e : logged) {
            PlotPoint p = new PlotPoint();
            p.type = e.type;
            p.team = e.team;
            p.minute = e.minute;
            p.timed = e.minute > 0;
            p.goal = "goal".equals(e.type.trim().toLowerCase(java.util.Locale.ROOT));
            int zone = zoneIndex(e.zone);
            int slot = zone < 0 ? 1 : zone;
            p.x = zone == 0 ? 1.0 / 6 : zone == 2 ? 5.0 / 6 : 0.5;
            double frac = (seen[slot] * 0.61803398875) % 1.0;
            p.y = 0.16 + 0.68 * frac;
            seen[slot]++;
            out.add(p);
        }
        return out;
    }

    /** Band totals normalised to the busiest band (0..1) — the chalk bars on the timeline. */
    float[] bandHeights() {
        float[] h = new float[BANDS];
        int max = 0;
        for (int i = 0; i < BANDS; i++) max = Math.max(max, bandCounts[i][0] + bandCounts[i][1]);
        if (max == 0) return h;
        for (int i = 0; i < BANDS; i++) h[i] = (float) (bandCounts[i][0] + bandCounts[i][1]) / max;
        return h;
    }

    /** Events in one third (0 defensive, 1 middle, 2 attacking) and one 15-minute band, either side. */
    int heat(int third, int band) {
        if (third < 0 || third > 2 || band < 0 || band >= BANDS) return 0;
        return heatCounts[third][band];
    }

    /** Events for one side ("us"/"them") in one third. */
    int zoneCount(String team, int zone) {
        if (zone < 0 || zone > 2) return 0;
        return "them".equals(team) ? zonesThem[zone] : zonesUs[zone];
    }

    /** True when this event type is a pass or line break for network purposes: the Android
     * log's "Key pass" / "Line break" and the adapter's "pass" / "linebreak" spellings. */
    static boolean isLinkType(String type) {
        String t = type == null ? "" : type.trim().toLowerCase(java.util.Locale.ROOT);
        return "pass".equals(t) || "key pass".equals(t) || "linebreak".equals(t) || "line break".equals(t);
    }

    /** One player in a pass network, with how many pass/linebreak events they are in. */
    static final class PassNode {
        final String player;
        final int count;

        PassNode(String player, int count) {
            this.player = player;
            this.count = count;
        }
    }

    /** One directed passer → receiver link, with how many times it was logged. */
    static final class PassEdge {
        final String from;
        final String to;
        final int count;

        PassEdge(String from, String to, int count) {
            this.from = from;
            this.to = to;
            this.count = count;
        }
    }

    /** A pass network: nodes, directed edges, and the top-3 outgoing links per player. */
    static final class PassNetwork {
        final List<PassNode> nodes;
        final List<PassEdge> edges;
        final Map<String, List<PassEdge>> top;

        PassNetwork(List<PassNode> nodes, List<PassEdge> edges, Map<String, List<PassEdge>> top) {
            this.nodes = nodes;
            this.edges = edges;
            this.top = top;
        }
    }

    /**
     * Pass network for one side ("us" or "them"), from explicitly logged passer → receiver
     * pairs only — the same rule as {@code js/match.js passNetwork()}. An event without a
     * receiver contributes its passer as a node with no edge; a pair is never inferred from
     * sequence, and a shot or any other type never makes an edge. Nodes carry no location
     * (Android-logged events have a zone, not coordinates).
     */
    static PassNetwork passNetwork(List<Event> events, String team) {
        String side = "them".equals(team) ? "them" : "us";
        Map<String, Integer> nodeCounts = new LinkedHashMap<>();
        Map<String, Integer> edgeCounts = new LinkedHashMap<>();
        if (events != null) {
            for (Event e : events) {
                if (e == null || !side.equals(e.team) || !isLinkType(e.type)) continue;
                if (!e.passer.isEmpty()) {
                    Integer c = nodeCounts.get(e.passer);
                    nodeCounts.put(e.passer, c == null ? 1 : c + 1);
                }
                if (!e.receiver.isEmpty()) {
                    Integer c = nodeCounts.get(e.receiver);
                    nodeCounts.put(e.receiver, c == null ? 1 : c + 1);
                }
                if (!e.passer.isEmpty() && !e.receiver.isEmpty()) {
                    String key = e.passer + "→" + e.receiver;
                    Integer c = edgeCounts.get(key);
                    edgeCounts.put(key, c == null ? 1 : c + 1);
                }
            }
        }
        List<PassNode> nodes = new ArrayList<>();
        for (Map.Entry<String, Integer> n : nodeCounts.entrySet()) nodes.add(new PassNode(n.getKey(), n.getValue()));
        nodes.sort((a, b) -> b.count != a.count ? b.count - a.count : a.player.compareTo(b.player));
        List<PassEdge> edges = new ArrayList<>();
        for (Map.Entry<String, Integer> n : edgeCounts.entrySet()) {
            String[] parts = n.getKey().split("→", -1);
            edges.add(new PassEdge(parts[0], parts[1], n.getValue()));
        }
        edges.sort((a, b) -> b.count != a.count ? b.count - a.count
                : (a.from.equals(b.from) ? a.to.compareTo(b.to) : a.from.compareTo(b.from)));
        Map<String, List<PassEdge>> top = new LinkedHashMap<>();
        for (PassEdge e : edges) {
            List<PassEdge> list = top.get(e.from);
            if (list == null) {
                list = new ArrayList<>();
                top.put(e.from, list);
            }
            if (list.size() < 3) list.add(e);
        }
        return new PassNetwork(nodes, edges, top);
    }

    /** The pass network for a stored event JSONArray (the shape fromEvents reads). */
    static PassNetwork passNetwork(JSONArray events, String team) {
        return passNetwork(parseEvents(events), team);
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
