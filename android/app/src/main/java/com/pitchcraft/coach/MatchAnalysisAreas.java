package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The seventeen match-analysis areas of spec 10, filled only from what the Match Study log can say
 * (2026-11-26, Instinct; implemented, not compiled or run). Each area has one of three honest states:
 * LOGGED (counts from the log, with the mapping stated), NOT_RECORDED (the app has no input for it) or
 * JUDGEMENT (only the coach can write it). Counts are of logged events, not of the match, and no rating,
 * heatmap, network or player statistic is produced. The mapping of event types to an area is this build's
 * pointer, not a football standard.
 *
 * <p>Display copy is EN/DE via MatchAnalysisAreasCopy (27 Dec 2026): the no-flag build/questions
 * delegate on device locale de, EN byte-identical otherwise. Area.state stays the canonical EN
 * constant (compared, never localised); Area.stateLabel is its display form. Ids, counts, ordering
 * and stored event values are unchanged.
 */
final class MatchAnalysisAreas {
    static final String LOGGED = "Logged evidence";
    static final String NOT_RECORDED = "Not recorded";
    static final String JUDGEMENT = "Your judgement only";

    static final class Area {
        final String id;
        final String label;
        final String hint;
        String state = NOT_RECORDED;
        String stateLabel;
        String mapping = "";
        final List<String> lines = new ArrayList<>();

        Area(String id, String label, String hint) {
            this.id = id;
            this.label = label;
            this.hint = hint;
        }
    }

    /** Area ids in spec order; label/hint copy indices follow in MatchAnalysisAreasCopy. */
    private static final String[] IDS = {
            "context", "structures", "inpossession", "buildup", "progression", "chances",
            "finalthird", "outofpossession", "pressing", "block", "transitions", "setpieces",
            "individual", "patterns", "weaknesses", "opportunities", "recommendations",
    };

    private static void setState(Area a, String state, boolean german) {
        a.state = state;
        a.stateLabel = MatchAnalysisAreasCopy.copy(german,
                LOGGED.equals(state) ? MatchAnalysisAreasCopy.C_STATE_LOGGED
                        : JUDGEMENT.equals(state) ? MatchAnalysisAreasCopy.C_STATE_JUDGEMENT
                        : MatchAnalysisAreasCopy.C_STATE_NOT_RECORDED);
    }

    static List<Area> build(JSONArray events) {
        return build(events, AnalysisConfidence.german());
    }

    static List<Area> build(JSONArray events, boolean german) {
        int n = events == null ? 0 : events.length();
        Map<String, Area> by = new HashMap<>();
        List<Area> out = new ArrayList<>();
        for (int i = 0; i < IDS.length; i++) {
            Area a = new Area(IDS[i],
                    MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_CONTEXT_LABEL + 2 * i),
                    MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_CONTEXT_HINT + 2 * i));
            setState(a, NOT_RECORDED, german);
            by.put(IDS[i], a);
            out.add(a);
        }
        boolean any = n > 0;

        Area ctx = by.get("context");
        ctx.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_CONTEXT_MAPPING);
        if (any) {
            int min = Integer.MAX_VALUE, max = 0, us = 0, them = 0, h1 = 0, h2 = 0;
            for (int i = 0; i < n; i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null) continue;
                int m = e.optInt("minute");
                min = Math.min(min, m);
                max = Math.max(max, m);
                if ("us".equals(e.optString("team"))) us++; else them++;
                if (e.optInt("period") == 1) h1++; else h2++;
            }
            setState(ctx, LOGGED, german);
            ctx.lines.add(MatchAnalysisAreasCopy.fmt(german,
                    n == 1 ? MatchAnalysisAreasCopy.C_CONTEXT_EVENTS_ONE
                            : MatchAnalysisAreasCopy.C_CONTEXT_EVENTS_OTHER,
                    n, min, max));
            ctx.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_CONTEXT_SPLIT, us, them, h1, h2));
        } else {
            ctx.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_NO_EVENTS));
        }

        notRecorded(by.get("structures"), MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_STRUCTURES_NOT), german);
        notRecorded(by.get("outofpossession"), MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_OUTOFPOSSESSION_NOT), german);
        notRecorded(by.get("setpieces"), MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_SETPIECES_NOT), german);

        Area ip = by.get("inpossession");
        ip.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_INPOSSESSION_MAPPING);
        counted(ip, any, german, MatchAnalysisAreasCopy.C_KEY_PASSES, count(events, "us", "Key pass", null),
                MatchAnalysisAreasCopy.C_LINE_BREAKS, count(events, "us", "Line break", null),
                MatchAnalysisAreasCopy.C_CROSSES, count(events, "us", "Cross", null));

        Area bu = by.get("buildup");
        bu.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_BUILDUP_MAPPING);
        counted(bu, any, german, MatchAnalysisAreasCopy.C_LINE_BREAKS_DEFENSIVE, count(events, "us", "Line break", 0),
                MatchAnalysisAreasCopy.C_LINE_BREAKS_MIDDLE, count(events, "us", "Line break", 1),
                MatchAnalysisAreasCopy.C_TURNOVERS_DEFENSIVE, count(events, "us", "Turnover", 0));

        Area pr = by.get("progression");
        pr.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_PROGRESSION_MAPPING);
        if (any) {
            setState(pr, LOGGED, german);
            pr.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_PROGRESSION_LINE_BREAKS,
                    count(events, "us", "Line break", 0), count(events, "us", "Line break", 1), count(events, "us", "Line break", 2)));
            pr.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_PROGRESSION_KEY_PASSES,
                    count(events, "us", "Key pass", 0), count(events, "us", "Key pass", 1), count(events, "us", "Key pass", 2)));
            pr.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_ZERO_MEANS));
        } else {
            pr.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_NO_EVENTS));
        }

        Area ch = by.get("chances");
        ch.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_CHANCES_MAPPING);
        counted(ch, any, german, MatchAnalysisAreasCopy.C_SHOTS, count(events, "us", "Shot", null),
                MatchAnalysisAreasCopy.C_CHANCES_COUNT, count(events, "us", "Chance", null),
                MatchAnalysisAreasCopy.C_GOALS, count(events, "us", "Goal", null));
        if (any) ch.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_CHANCES_EXTRA,
                count(events, "us", "Key pass", null),
                count(events, "them", "Shot", null) + count(events, "them", "Chance", null) + count(events, "them", "Goal", null)));

        Area ft = by.get("finalthird");
        ft.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_FINALTHIRD_MAPPING);
        if (any) {
            setState(ft, LOGGED, german);
            ft.lines.add(typesIn(events, "us", 2, german));
        }

        Area pg = by.get("pressing");
        pg.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_PRESSING_MAPPING);
        if (any) {
            setState(pg, LOGGED, german);
            pg.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_PRESSING_LINE,
                    count(events, "us", "Press won", 0), count(events, "us", "Press won", 1), count(events, "us", "Press won", 2)));
        }

        Area db = by.get("block");
        db.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_BLOCK_MAPPING);
        counted(db, any, german, MatchAnalysisAreasCopy.C_OUR_TACKLES, count(events, "us", "Tackle", null),
                MatchAnalysisAreasCopy.C_OUR_RECOVERIES, count(events, "us", "Recovery", null),
                MatchAnalysisAreasCopy.C_OPPONENT_CROSSES, count(events, "them", "Cross", null));
        if (any) db.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_BLOCK_EXTRA,
                count(events, "them", "Shot", null) + count(events, "them", "Chance", null) + count(events, "them", "Goal", null)));

        Area tr = by.get("transitions");
        tr.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_TRANSITIONS_MAPPING);
        if (any) {
            int turnovers = count(events, "us", "Turnover", null);
            setState(tr, LOGGED, german);
            tr.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_TRANSITIONS_COUNTS,
                    turnovers, count(events, "us", "Recovery", null)));
            tr.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_TRANSITIONS_FOLLOWED,
                    turnoversFollowed(events), turnovers));
        }

        Area ind = by.get("individual");
        ind.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_INDIVIDUAL_MAPPING);
        List<String> players = byPlayer(events, german);
        if (!players.isEmpty()) {
            setState(ind, LOGGED, german);
            ind.lines.addAll(players);
        } else {
            ind.lines.add(MatchAnalysisAreasCopy.copy(german,
                    any ? MatchAnalysisAreasCopy.C_INDIVIDUAL_NO_NUMBERS : MatchAnalysisAreasCopy.C_NO_EVENTS));
        }

        Area pa = by.get("patterns");
        setState(pa, JUDGEMENT, german);
        pa.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_PATTERNS_MAPPING);
        if (any) pa.lines.addAll(AnalysisReadout.ofFor(events, german).notes);
        judgement(by.get("weaknesses"), MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_WEAKNESSES_LINE), german);
        judgement(by.get("opportunities"), MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_OPPORTUNITIES_LINE), german);
        judgement(by.get("recommendations"), MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_RECOMMENDATIONS_LINE), german);
        for (Area ar : out) if (ar.lines.isEmpty() && !JUDGEMENT.equals(ar.state)) ar.lines.add(MatchAnalysisAreasCopy.copy(german,
                any ? MatchAnalysisAreasCopy.C_NOTHING_MAPS : MatchAnalysisAreasCopy.C_NO_EVENTS));
        return out;
    }

    /**
     * The five questions spec 10 says the analysis should help the coach answer, in the spec's order. Only the first can come
     * from the log. Why, what it means tactically and what to investigate are the coach's judgement, so they carry a note field
     * and no generated answer. Reuses Area; ids are prefixed q- so they never collide with the seventeen areas.
     * Pass areas built with the same german flag, so the not-recorded list reads in one language.
     */
    static List<Area> questions(JSONArray events, List<Area> areas) {
        return questions(events, areas, AnalysisConfidence.german());
    }

    static List<Area> questions(JSONArray events, List<Area> areas, boolean german) {
        int n = events == null ? 0 : events.length();
        List<Area> out = new ArrayList<>();
        Area happened = question("q-happened", MatchAnalysisAreasCopy.C_Q_HAPPENED_LABEL, german);
        happened.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_Q_HAPPENED_MAPPING);
        if (n > 0) {
            AnalysisReadout r = AnalysisReadout.ofFor(events, german);
            setState(happened, LOGGED, german);
            happened.lines.add(MatchAnalysisAreasCopy.fmt(german,
                    n == 1 ? MatchAnalysisAreasCopy.C_Q_EVENTS_ONE
                            : MatchAnalysisAreasCopy.C_Q_EVENTS_OTHER,
                    n, r.us, r.them));
            if (!r.breakdown.isEmpty()) happened.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_Q_MOST_LOGGED,
                    String.join(", ", r.breakdown.subList(0, Math.min(3, r.breakdown.size())))));
        } else {
            happened.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_NO_EVENTS));
        }
        out.add(happened);

        Area why = question("q-why", MatchAnalysisAreasCopy.C_Q_WHY_LABEL, german);
        setState(why, JUDGEMENT, german);
        why.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_Q_WHY_MAPPING);
        out.add(why);

        Area pattern = question("q-pattern", MatchAnalysisAreasCopy.C_Q_PATTERN_LABEL, german);
        setState(pattern, JUDGEMENT, german);
        pattern.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_Q_PATTERN_MAPPING);
        if (n > 0) pattern.lines.addAll(AnalysisReadout.ofFor(events, german).notes);
        out.add(pattern);

        Area tactical = question("q-tactical", MatchAnalysisAreasCopy.C_Q_TACTICAL_LABEL, german);
        setState(tactical, JUDGEMENT, german);
        tactical.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_Q_TACTICAL_MAPPING);
        out.add(tactical);

        Area next = question("q-next", MatchAnalysisAreasCopy.C_Q_NEXT_LABEL, german);
        setState(next, JUDGEMENT, german);
        StringBuilder missing = new StringBuilder();
        for (Area a : areas) {
            if (NOT_RECORDED.equals(a.state)) {
                if (missing.length() > 0) missing.append(", ");
                missing.append(a.label);
            }
        }
        if (missing.length() > 0) next.lines.add(MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_Q_NEXT_MISSING, missing.toString()));
        next.mapping = MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_Q_NEXT_MAPPING);
        out.add(next);
        return out;
    }

    private static Area question(String id, int labelIndex, boolean german) {
        Area a = new Area(id, MatchAnalysisAreasCopy.copy(german, labelIndex),
                MatchAnalysisAreasCopy.copy(german, labelIndex + 1));
        setState(a, NOT_RECORDED, german);
        return a;
    }

    private static void notRecorded(Area a, String line, boolean german) {
        setState(a, NOT_RECORDED, german);
        a.mapping = line;
        a.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_NOT_RECORDED_LINE));
    }

    private static void judgement(Area a, String line, boolean german) {
        setState(a, JUDGEMENT, german);
        a.mapping = line;
    }

    /** Fills up to three labelled counts. Zero means not logged, not that it did not happen. */
    private static void counted(Area a, boolean any, boolean german, int l1, int c1, int l2, int c2, int l3, int c3) {
        if (!any) {
            a.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_NO_EVENTS));
            return;
        }
        setState(a, LOGGED, german);
        a.lines.add(MatchAnalysisAreasCopy.copy(german, l1) + " " + c1 + "  \u00b7  "
                + MatchAnalysisAreasCopy.copy(german, l2) + " " + c2
                + (l3 < 0 ? "" : "  \u00b7  " + MatchAnalysisAreasCopy.copy(german, l3) + " " + c3));
        a.lines.add(MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_ZERO_MEANS));
    }

    /** Count of logged events for a team and type. third null = any pitch third. */
    static int count(JSONArray events, String team, String type, Integer third) {
        int c = 0;
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null || !team.equals(e.optString("team")) || !type.equals(e.optString("type"))) continue;
            if (third != null && AnalysisReadout.thirdIndex(e.optString("zone")) != third) continue;
            c++;
        }
        return c;
    }

    private static String typesIn(JSONArray events, String team, int third, boolean german) {
        Map<String, Integer> m = new java.util.TreeMap<>();
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null || !team.equals(e.optString("team")) || AnalysisReadout.thirdIndex(e.optString("zone")) != third) continue;
            String t = e.optString("type");
            m.put(t, m.containsKey(t) ? m.get(t) + 1 : 1);
        }
        if (m.isEmpty()) return MatchAnalysisAreasCopy.copy(german, MatchAnalysisAreasCopy.C_FINALTHIRD_NONE);
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, Integer> en : m.entrySet()) {
            if (!first) sb.append("  \u00b7  ");
            sb.append(en.getKey()).append(' ').append(en.getValue());
            first = false;
        }
        return MatchAnalysisAreasCopy.fmt(german, MatchAnalysisAreasCopy.C_FINALTHIRD_LINE, sb.toString());
    }

    private static int turnoversFollowed(JSONArray events) {
        int followed = 0;
        for (int i = 0; i < events.length(); i++) {
            JSONObject t = events.optJSONObject(i);
            if (t == null || !"us".equals(t.optString("team")) || !"Turnover".equals(t.optString("type"))) continue;
            int m = t.optInt("minute"), p = t.optInt("period");
            boolean hit = false;
            for (int k = 0; k < events.length() && !hit; k++) {
                JSONObject o = events.optJSONObject(k);
                if (o == null || !"them".equals(o.optString("team")) || o.optInt("period") != p) continue;
                String ty = o.optString("type");
                if (!("Shot".equals(ty) || "Chance".equals(ty) || "Goal".equals(ty))) continue;
                int om = o.optInt("minute");
                if (om == m || om == m + 1) hit = true;
            }
            if (hit) followed++;
        }
        return followed;
    }

    private static List<String> byPlayer(JSONArray events, boolean german) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null || !"us".equals(e.optString("team"))) continue;
            String p = e.optString("player", "").trim();
            if (p.isEmpty()) continue;
            m.put(p, m.containsKey(p) ? m.get(p) + 1 : 1);
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(m.entrySet());
        java.util.Collections.sort(sorted, (x, y) -> {
            int c = y.getValue().compareTo(x.getValue());
            return c != 0 ? c : x.getKey().compareTo(y.getKey());
        });
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(8, sorted.size()); i++) {
            Map.Entry<String, Integer> en = sorted.get(i);
            out.add(MatchAnalysisAreasCopy.fmt(german,
                    en.getValue() == 1 ? MatchAnalysisAreasCopy.C_PLAYER_EVENTS_ONE : MatchAnalysisAreasCopy.C_PLAYER_EVENTS_OTHER,
                    en.getKey(), en.getValue()));
        }
        if (sorted.size() > 8) out.add(MatchAnalysisAreasCopy.fmt(german,
                sorted.size() - 8 == 1 ? MatchAnalysisAreasCopy.C_MORE_NUMBERS_ONE
                        : MatchAnalysisAreasCopy.C_MORE_NUMBERS_OTHER,
                sorted.size() - 8));
        return out;
    }
}
