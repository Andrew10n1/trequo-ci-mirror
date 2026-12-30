package com.pitchcraft.coach.hub;

import java.util.Objects;

/**
 * One timestamped observation on a match. Coordinates are normalised to the pitch (0..1, x along the length,
 * y across the width). Tags come from the user (origin USER) or a licensed or open source (origin DATA).
 */
public record Tag(String matchKey, double seconds, String kind, double x, double y, String note, Origin origin) {

    public enum Origin { USER, DATA }

    public static final int NOTE_MAX_CHARS = 280;

    public Tag {
        Objects.requireNonNull(matchKey, "matchKey");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(origin, "origin");
        if (matchKey.isBlank()) {
            throw new IllegalArgumentException("matchKey must not be blank");
        }
        if (kind.isBlank()) {
            throw new IllegalArgumentException("kind must not be blank");
        }
        if (Double.isNaN(seconds) || seconds < 0) {
            throw new IllegalArgumentException("seconds must be zero or more");
        }
        if (Double.isNaN(x) || x < 0 || x > 1 || Double.isNaN(y) || y < 0 || y > 1) {
            throw new IllegalArgumentException("coordinates must be between 0 and 1");
        }
        if (note == null) {
            note = "";
        }
        if (note.length() > NOTE_MAX_CHARS) {
            throw new IllegalArgumentException("note is longer than " + NOTE_MAX_CHARS + " characters");
        }
    }
}
