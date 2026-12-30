package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Half-time team-talk trainer (transform lane 7a, P3-11, 11 Dec 2026).
 *
 * <p>One real moment: half-time of the 2018 World Cup final, France–Croatia, from the
 * bundled StatsBomb sample ({@link StatsBombStore#SAMPLE_ASSET}) plus the real France
 * bench from the substitution exercise ({@code substitution_sample.json}, loaded through
 * {@link SubstitutionTrainer#parse(String)}). The coach picks one of four talks, defends
 * it in a line, and the verdict reads the talk against what the second half actually
 * produced — provider xG and goals from the sample's shot records. The verdict is a
 * word, never a score, and the numbers describe what followed; they do not show that
 * the talk caused them, and no coach rationale is claimed anywhere (neither source
 * gives Deschamps' reason).
 *
 * <p>Honesty notes, stated in the UI too: the bundled sample carries every shot (23),
 * so the first-half provider xG below comes from those shots. The 18' own goal that
 * opened the scoring was not a shot, so it is not in the sample's shot list — the
 * half-time score ({@link #HALF_TIME_HOME_GOALS}–{@link #HALF_TIME_AWAY_GOALS}) is the
 * recorded half-time score of the final (Mandžukić own goal 18', Perišić 28',
 * Griezmann penalty 38'), not a number the sample's shots add up to. The full-time
 * score in the sample's match record (4–2) is the recorded full-time score.
 *
 * <p>Pure Java, no Android imports — the verdict logic is unit-tested without Robolectric.
 */
final class TeamTalkTrainer {
    private TeamTalkTrainer() {}

    /** The four talks. Ids are stable; labels live in strings.xml, mapped by the screen. */
    static final String TALK_PROTECT = "protect";
    static final String TALK_INTENSITY = "intensity";
    static final String TALK_CHANGE = "change";
    static final String TALK_TRUST = "trust";

    static final String[] TALK_IDS = {TALK_PROTECT, TALK_INTENSITY, TALK_CHANGE, TALK_TRUST};

    /**
     * Recorded half-time score of the 2018 World Cup final, France–Croatia: 2–1.
     * See the class Javadoc — this is the match record, not a sum of the sample's shots.
     */
    static final int HALF_TIME_HOME_GOALS = 2;
    static final int HALF_TIME_AWAY_GOALS = 1;

    /** First minute of the next-15 window after a half-time talk (45:00–60:00). */
    static final int NEXT_15_START = 45;
    static final int NEXT_15_END = 60;

    /** Shots and provider xG for one team in one window. Goals count shot-goals only. */
    static final class TeamTotals {
        int shots;
        int goals;
        double xg;
    }

    /** One goal from the sample's shot records: who, and when. */
    static final class Goal {
        final int minute;
        final String player;

        Goal(int minute, String player) {
            this.minute = minute;
            this.player = player == null ? "" : player;
        }
    }

    /** Everything the screen needs: the moment, the numbers, and the real bench. */
    static final class Scenario {
        String home = "";
        String away = "";
        String competition = "";
        String date = "";
        String title = "";
        /** Recorded full-time score from the sample's match record. */
        Integer fullTimeHomeGoals;
        Integer fullTimeAwayGoals;
        TeamTotals firstHalfHome = new TeamTotals();
        TeamTotals firstHalfAway = new TeamTotals();
        TeamTotals secondHalfHome = new TeamTotals();
        TeamTotals secondHalfAway = new TeamTotals();
        TeamTotals next15Home = new TeamTotals();
        TeamTotals next15Away = new TeamTotals();
        /** 55:00–70:00, the window after the recorded substitution (from the exercise sample). */
        TeamTotals changeWindowHome = new TeamTotals();
        TeamTotals changeWindowAway = new TeamTotals();
        List<Goal> secondHalfGoalsHome = new ArrayList<>();
        List<Goal> secondHalfGoalsAway = new ArrayList<>();
        /** The real France bench, from the substitution exercise sample. */
        List<SubstitutionTrainer.BenchPlayer> bench = new ArrayList<>();
        /** The recorded change, from the exercise sample (playerOn / playerOff / minute). */
        String recordedPlayerOn = "";
        String recordedPlayerOff = "";
        int recordedChangeMinute = -1;
        /** True when the sample's shot records cover the moment (23 shots present). */
        boolean hasShotRecords;
    }

    /**
     * Builds the half-time scenario from the bundled StatsBomb sample match and the
     * substitution exercise sample. Returns null when either input is missing or has no
     * shot records — the screen shows an error instead of inventing a moment.
     */
    static Scenario build(StatsBombStore.Match match, SubstitutionTrainer.Sample sample) {
        if (match == null || sample == null) return null;
        Scenario s = new Scenario();
        s.home = match.homeTeam == null || match.homeTeam.isEmpty()
                ? sample.match.optString("home", "") : match.homeTeam;
        s.away = match.awayTeam == null || match.awayTeam.isEmpty()
                ? sample.match.optString("away", "") : match.awayTeam;
        s.competition = match.competition == null ? "" : match.competition;
        s.date = match.date == null ? "" : match.date;
        s.title = sample.match.optString("title", "");
        s.fullTimeHomeGoals = match.homeScore;
        s.fullTimeAwayGoals = match.awayScore;
        List<StatsBombStore.Event> events = match.events;
        s.firstHalfHome = totals(events, s.home, 1, 0, 46);
        s.firstHalfAway = totals(events, s.away, 1, 0, 46);
        s.secondHalfHome = totals(events, s.home, 2, 45, 91);
        s.secondHalfAway = totals(events, s.away, 2, 45, 91);
        s.next15Home = totals(events, s.home, 2, NEXT_15_START, NEXT_15_END);
        s.next15Away = totals(events, s.away, 2, NEXT_15_START, NEXT_15_END);
        int changeStart = sample.window.optInt("startMinute", -1);
        int changeEnd = sample.window.optInt("endMinuteExclusive", -1);
        if (changeStart >= 0 && changeEnd > changeStart) {
            s.changeWindowHome = totals(events, s.home, 2, changeStart, changeEnd);
            s.changeWindowAway = totals(events, s.away, 2, changeStart, changeEnd);
        }
        s.secondHalfGoalsHome = goals(events, s.home, 2, 45, 91);
        s.secondHalfGoalsAway = goals(events, s.away, 2, 45, 91);
        s.hasShotRecords = s.firstHalfHome.shots + s.firstHalfAway.shots
                + s.secondHalfHome.shots + s.secondHalfAway.shots > 0;
        if (!s.hasShotRecords) return null;
        if (sample.bench != null) s.bench.addAll(sample.bench);
        s.recordedPlayerOn = sample.actual.optString("playerOn", "");
        s.recordedPlayerOff = sample.actual.optString("playerOff", "");
        s.recordedChangeMinute = sample.actual.optInt("minute", -1);
        return s;
    }

    /**
     * Shots, shot-goals and provider xG for one team in one period/minute window.
     * Minutes are [startInclusive, endExclusive); period 1 is the first half, 2 the second.
     * Only shot events count — the sample's passes, carries and duels carry no xG.
     */
    static TeamTotals totals(List<StatsBombStore.Event> events, String team,
                             int period, int startMinuteInclusive, int endMinuteExclusive) {
        TeamTotals t = new TeamTotals();
        if (events == null || team == null) return t;
        for (StatsBombStore.Event e : events) {
            if (e == null || !"Shot".equals(e.type) || !team.equals(e.team)) continue;
            if (e.period != period || e.minute < startMinuteInclusive || e.minute >= endMinuteExclusive) continue;
            t.shots++;
            if (StatsBombStore.isGoal(e)) t.goals++;
            if (e.xg != null) t.xg += e.xg.doubleValue();
        }
        return t;
    }

    /** Shot-goals for one team in one period/minute window, in minute order. */
    static List<Goal> goals(List<StatsBombStore.Event> events, String team,
                            int period, int startMinuteInclusive, int endMinuteExclusive) {
        List<Goal> out = new ArrayList<>();
        if (events == null || team == null) return out;
        for (StatsBombStore.Event e : events) {
            if (e == null || !StatsBombStore.isGoal(e) || !team.equals(e.team)) continue;
            if (e.period != period || e.minute < startMinuteInclusive || e.minute >= endMinuteExclusive) continue;
            out.add(new Goal(e.minute, e.player));
        }
        out.sort((a, b) -> Integer.compare(a.minute, b.minute));
        return out;
    }

    /** "Pogba 59′, Mbappé 65′" — goal scorers from the sample's shot records, or "" when none. */
    static String goalsLine(List<Goal> goals) {
        if (goals == null || goals.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Goal g : goals) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(g.player).append(" ").append(g.minute).append("′");
        }
        return sb.toString();
    }

    /** Which team created more in the second half, by provider xG: home, away, or "" when level. */
    static String secondHalfXgLeader(Scenario s) {
        if (s == null) return "";
        if (s.secondHalfHome.xg > s.secondHalfAway.xg + 0.005) return s.home;
        if (s.secondHalfAway.xg > s.secondHalfHome.xg + 0.005) return s.away;
        return "";
    }

    /**
     * The verdict word for a talk — a read of the talk's posture against what the second
     * half actually produced, never a score. The screen localises the word through
     * strings.xml; this returns the stable key the screen switches on.
     */
    static String verdictWordKey(String talkId) {
        if (talkId == null) return "patient";
        switch (talkId) {
            case TALK_PROTECT: return "measured";
            case TALK_INTENSITY: return "bold";
            case TALK_CHANGE: return "proactive";
            case TALK_TRUST: return "patient";
            default: return "patient";
        }
    }

    /** True when the talk id is one of the four offered talks. */
    static boolean isKnownTalk(String talkId) {
        for (String id : TALK_IDS) if (id.equals(talkId)) return true;
        return false;
    }

    /** "0.78" — two decimals, US locale, so the stats strip reads the same everywhere. */
    static String formatXg(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    /** "+0.48" / "−0.48" / "0.00" — signed xG difference, always with the unit added by the caller. */
    static String signedXg(double value) {
        if (value > 0.005) return "+" + formatXg(value);
        if (value < -0.005) return "−" + formatXg(Math.abs(value));
        return formatXg(0.0);
    }
}
