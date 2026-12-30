package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * A {@link MatchDataSource} backed by simulated match events (Lane 4, debrief, 2026-12-03).
 *
 * <p>Same shape as {@link LoggedEventDataSource}: the counts the data check reads are the
 * counts a {@link MatchDataReport} already computed from the events. The only mapping is
 * sim event to report event — type and team pass through unchanged, the zone is derived
 * from the sim {@code x} coordinate (0..100, our goal on the left, as on
 * {@link TacticalPitch}): x &lt; 34 is the defensive third, x &lt; 67 the middle third,
 * anything else the attacking third. Recorded sim facts only, never invented: an event
 * with no usable position still counts in the totals, it simply has no zone.
 *
 * <p>Honest limit, inherited from the check: the sim's event types are
 * {@code chance} / {@code goal} / {@code trigger} / {@code exposure} / {@code setpiece} /
 * {@code card} / {@code sub} (see {@link SimEvent}), while the data check only recognises
 * its own type words (turnover, press, shot, chance, pass, tackle, recovery, cross,
 * linebreak, goal). A sim type the check does not recognise is still counted in the
 * totals and plotted, but the check cannot verify a claim about it — the verdict lines
 * say so rather than pretending otherwise.
 */
final class SimDataSource implements MatchDataSource {

    private final MatchDataReport report;
    private final List<MatchDataReport.Event> events;

    SimDataSource(List<SimEvent> simEvents) {
        this.events = toReportEvents(simEvents);
        this.report = MatchDataReport.of(events);
    }

    /** The report this source reads from. */
    MatchDataReport report() {
        return report;
    }

    /** The report events behind this source, in log order; a copy, never the stored list. */
    List<MatchDataReport.Event> events() {
        return new ArrayList<>(events);
    }

    @Override
    public int totalEvents() {
        return report.n;
    }

    @Override
    public boolean steady() {
        return report.steady();
    }

    @Override
    public int countOf(String type, String team) {
        return report.countOf(type, team);
    }

    @Override
    public int zoneCount(String team, int zoneIndex) {
        if (zoneIndex < 0 || zoneIndex > 2) return 0;
        return "them".equals(team) ? report.zonesThem[zoneIndex] : report.zonesUs[zoneIndex];
    }

    @Override
    public int bandCount(int band, String team) {
        if (band < 0 || band >= MatchDataReport.BANDS) return 0;
        return report.bandCounts[band]["them".equals(team) ? 1 : 0];
    }

    @Override
    public List<String> eventTypes() {
        return new ArrayList<>(report.byType.keySet());
    }

    /** One sim event as one report event. A null list reads as an empty log, never a crash. */
    static List<MatchDataReport.Event> toReportEvents(List<SimEvent> simEvents) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        if (simEvents == null) return out;
        for (SimEvent e : simEvents) {
            if (e == null) continue;
            out.add(new MatchDataReport.Event(
                    e.type == null ? "" : e.type,
                    e.team,
                    zoneForX(e.x),
                    e.minute));
        }
        return out;
    }

    /** Third for a sim x coordinate (0..100, our goal on the left). */
    static String zoneForX(int x) {
        if (x < 34) return "defensive";
        if (x < 67) return "middle";
        return "attacking";
    }
}
