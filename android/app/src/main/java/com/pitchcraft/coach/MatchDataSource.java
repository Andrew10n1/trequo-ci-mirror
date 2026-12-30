package com.pitchcraft.coach;

import java.util.List;

/**
 * The counts a feedback check reads from a match log. The check never sees raw events, only
 * these counts, so any source that can answer them — a logged report, a stored review, a
 * later StatsBomb-style feed — can be checked the same way.
 *
 * Zone indexes: 0 is the defensive third, 1 the middle third, 2 the attacking third.
 * Team is "us" or "them"; anything else reads as "us", the same rule MatchDataReport uses.
 */
interface MatchDataSource {

    /** How many events the log holds in total. */
    int totalEvents();

    /** True once the log holds enough events for a spread to mean anything. */
    boolean steady();

    /** How many events of this type one side logged. */
    int countOf(String type, String team);

    /**
     * How many events of this type one side logged in one third (0 defensive, 1 middle,
     * 2 attacking). Lane 6 deepening 2: the cross-tabulation the log check used to state
     * it could not do. The default answers -1 — "this source cannot answer it" — so
     * older sources keep compiling and the check falls back to the separate type count
     * plus zone spread; {@link LoggedEventDataSource} answers it from the stored events.
     */
    default int countOfTypeInZone(String type, String team, int zoneIndex) {
        return -1;
    }

    /** How many of one side's events sit in one third. */
    int zoneCount(String team, int zoneIndex);

    /** How many of one side's events sit in one fifteen-minute band (0-5). */
    int bandCount(int band, String team);

    /** The event types present in the log, in the order first logged. */
    List<String> eventTypes();
}
