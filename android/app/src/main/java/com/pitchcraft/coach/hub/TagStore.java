package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.List;

/**
 * Saves and loads tags per match, offline, through {@link HubStorage}. One line per tag, fields separated by
 * '|'. Text fields are escaped so a note can hold any character. Unreadable lines are skipped, never guessed at.
 */
public final class TagStore {

    static final String PREFIX = "hub.tags.v1.";

    private final HubStorage storage;

    public TagStore(HubStorage storage) {
        if (storage == null) {
            throw new IllegalArgumentException("storage must not be null");
        }
        this.storage = storage;
    }

    public void save(MatchRef match, List<Tag> tags) {
        StringBuilder out = new StringBuilder();
        for (Tag tag : tags) {
            if (!tag.matchKey().equals(match.key())) {
                throw new IllegalArgumentException("tag belongs to a different match");
            }
            out.append(Double.toString(tag.seconds())).append('|')
                    .append(escape(tag.kind())).append('|')
                    .append(Double.toString(tag.x())).append('|')
                    .append(Double.toString(tag.y())).append('|')
                    .append(tag.origin().name()).append('|')
                    .append(escape(tag.note())).append('\n');
        }
        storage.put(PREFIX + match.key(), out.toString());
    }

    public List<Tag> load(MatchRef match) {
        String raw = storage.get(PREFIX + match.key(), "");
        List<Tag> tags = new ArrayList<>();
        if (raw.isEmpty()) {
            return tags;
        }
        for (String line : raw.split("\n")) {
            Tag tag = parse(match, line);
            if (tag != null) {
                tags.add(tag);
            }
        }
        return tags;
    }

    private static Tag parse(MatchRef match, String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length != 6) {
            return null;
        }
        try {
            return new Tag(match.key(),
                    Double.parseDouble(parts[0]),
                    unescape(parts[1]),
                    Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3]),
                    unescape(parts[5]),
                    Tag.Origin.valueOf(parts[4]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String escape(String value) {
        return value.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n").replace("\r", "\\r");
    }

    static String unescape(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                switch (next) {
                    case 'p': out.append('|'); break;
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    default: out.append(next); break;
                }
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
