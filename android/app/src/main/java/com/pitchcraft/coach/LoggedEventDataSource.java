package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * A MatchDataSource backed by a MatchDataReport: the counts the check reads are the counts
 * the report already computed from the logged events. A null report reads as an empty log,
 * never as a crash.
 */
final class LoggedEventDataSource implements MatchDataSource {

    private final MatchDataReport report;

    LoggedEventDataSource(MatchDataReport report) {
        this.report = report == null ? MatchDataReport.of(null) : report;
    }

    /** The report this source reads from. */
    MatchDataReport report() {
        return report;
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
    public int countOfTypeInZone(String type, String team, int zoneIndex) {
        return report.countOfTypeInZone(type, team, zoneIndex);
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
}
