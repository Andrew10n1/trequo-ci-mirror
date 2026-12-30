package com.pitchcraft.coach.hub;

import java.util.Objects;

/**
 * Identifies one real match: the source it comes from, the competition, the season and the fixture.
 * The fixture date and both team names are the minimum check before any import.
 */
public record MatchRef(String sourceId, String competition, String season, String date, String home, String away) {

    public MatchRef {
        requireText(sourceId, "sourceId");
        requireText(competition, "competition");
        requireText(season, "season");
        requireText(date, "date");
        requireText(home, "home");
        requireText(away, "away");
    }

    /** Stable key for storing tags against this match. */
    public String key() {
        return sourceId + "|" + competition + "|" + season + "|" + date + "|" + home + "-" + away;
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
