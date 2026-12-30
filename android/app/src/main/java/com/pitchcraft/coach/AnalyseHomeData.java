package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure data helpers for the Analyse front door, split out of
 * {@link AnalyseHomeScreen} when its German chrome pushed that file
 * past the god-file cap: TSV index-row cache, home ordering, ISO
 * date bound check and fetched-match merging. Behaviour is the
 * moved code verbatim; the screen keeps delegating wrappers for
 * its existing callers and tests.
 */
final class AnalyseHomeData {
    private AnalyseHomeData() {
    }

    /** TSV index-row cache: date, competition, season, stage, home, away, sources. */
    static String serialiseIndexRows(List<IndexedMatch> rows) {
        StringBuilder sb = new StringBuilder();
        for (IndexedMatch m : rows) {
            sb.append(clean(m.date)).append('\t').append(clean(m.competition)).append('\t')
                    .append(clean(m.season)).append('\t').append(clean(m.stage)).append('\t')
                    .append(clean(m.home)).append('\t').append(clean(m.away));
            for (SourceAvailability s : m.sources()) {
                sb.append('\t').append(clean(s.sourceId)).append('|').append(s.kind.name())
                        .append('|').append(clean(s.ref)).append('|').append(clean(s.note))
                        .append('|').append(s.storeMatchId);
            }
            sb.append('\n');
        }
        return sb.toString();
    }
    static List<IndexedMatch> deserialiseIndexRows(String raw) {
        List<IndexedMatch> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            String[] f = line.split("\t", -1);
            if (f.length < 6) continue;
            IndexedMatch m = new IndexedMatch(f[0], f[1], f[2], f[3], f[4], f[5], null, null);
            for (int i = 6; i < f.length; i++) {
                String[] s = f[i].split("\\|", -1);
                if (s.length < 4) continue;
                try {
                    long storeId = 0;
                    if (s.length > 4) {
                        try { storeId = Long.parseLong(s[4]); }
                        catch (NumberFormatException ignored) { storeId = 0; }
                    }
                    m.addSource(new SourceAvailability(s[0],
                            SourceAvailability.Kind.valueOf(s[1]), true, s[2], "", s[3], storeId));
                } catch (IllegalArgumentException skipped) {
                    // Unregistered source rows are dropped, not trusted.
                }
            }
            out.add(m);
        }
        return out;
    }
    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('|', '/');
    }
    /**
     * First screen of matches: played/dated-up-to-today first (the search order is already
     * recent-first), then undated, then future fixtures — capped. Without this the fresh
     * catalogues' future fixtures would fill the whole first screen.
     */
    static List<IndexedMatch> homeFirst(List<IndexedMatch> all, String todayIso, int limit) {
        List<IndexedMatch> played = new ArrayList<>();
        List<IndexedMatch> undated = new ArrayList<>();
        List<IndexedMatch> future = new ArrayList<>();
        for (IndexedMatch m : all) {
            if (m.date.isEmpty()) undated.add(m);
            else if (todayIso == null || m.date.compareTo(todayIso) <= 0) played.add(m);
            else future.add(m);
        }
        List<IndexedMatch> out = new ArrayList<>(played);
        out.addAll(undated);
        out.addAll(future);
        int cap = Math.max(1, limit);
        return out.size() > cap ? new ArrayList<>(out.subList(0, cap)) : out;
    }

    static String todayIso() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
                .format(new java.util.Date());
    }

    static boolean isIsoDateOrEmpty(String value) {
        if (value == null || value.isEmpty()) return true;
        if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) return false;
        int year = Integer.parseInt(value.substring(0, 4));
        int month = Integer.parseInt(value.substring(5, 7));
        int day = Integer.parseInt(value.substring(8, 10));
        if (month < 1 || month > 12 || day < 1) return false;
        // Lane C: real calendar — Feb 31 (and Apr 31, Feb 29 in a
        // non-leap year) must not pass as a search bound.
        int maxDay = month == 2
                ? (((year % 4 == 0 && year % 100 != 0) || year % 400 == 0)
                        ? 29 : 28)
                : (month == 4 || month == 6 || month == 9 || month == 11)
                        ? 30 : 31;
        return day <= maxDay;
    }

    static List<IndexedMatch> mergeFetched(List<IndexedMatch> old, List<IndexedMatch> more) {
        List<IndexedMatch> out = new ArrayList<>(old);
        for (IndexedMatch m : more) {
            boolean seen = false;
            for (IndexedMatch e : out) {
                if (e.title().equals(m.title()) && e.date.equals(m.date)
                        && e.competition.equals(m.competition)) { seen = true; break; }
            }
            if (!seen) out.add(m);
        }
        return out;
    }

}
