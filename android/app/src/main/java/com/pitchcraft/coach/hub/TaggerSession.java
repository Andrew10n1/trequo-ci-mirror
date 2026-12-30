package com.pitchcraft.coach.hub;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Logic behind the tagger screen, with no Android code: timecode, one-tap tagging, undo and note edits.
 * Every change is kept in memory until {@link #snapshot()} is saved, so the screen can save on each tap.
 */
public final class TaggerSession {

    private final MatchRef match;
    private final List<Tag> tags = new ArrayList<>();
    private final List<List<Tag>> undo = new ArrayList<>();
    private double seconds;

    public TaggerSession(MatchRef match) {
        if (match == null) {
            throw new IllegalArgumentException("match must not be null");
        }
        this.match = match;
    }

    public MatchRef match() {
        return match;
    }

    public double seconds() {
        return seconds;
    }

    /** Set the timecode from the official player. Negative times are refused. */
    public void setSeconds(double value) {
        if (Double.isNaN(value) || value < 0) {
            throw new IllegalArgumentException("timecode must be zero or more");
        }
        this.seconds = value;
    }

    /** Move the timecode by a nudge (for example +1, -5, +10). The result is never below zero. */
    public void nudge(double delta) {
        setSeconds(Math.max(0, seconds + delta));
    }

    /** One tap: record an event at the current timecode. Position and note are optional. */
    public Tag tap(String kind, double x, double y, String note) {
        if (!TagKinds.isKnown(kind)) {
            throw new IllegalArgumentException("unknown tag kind: " + kind);
        }
        Tag tag = new Tag(match.key(), seconds, kind, x, y, note == null ? "" : note, Tag.Origin.USER);
        remember();
        tags.add(tag);
        return tag;
    }

    /** Remove the most recent change. Returns false when there is nothing to undo. */
    public boolean undo() {
        if (undo.isEmpty()) {
            return false;
        }
        tags.clear();
        tags.addAll(undo.remove(undo.size() - 1));
        return true;
    }

    /** Change the note of one tag. Keeps position and time. */
    public void editNote(int index, String note) {
        Tag old = tagAt(index);
        remember();
        tags.set(index, new Tag(old.matchKey(), old.seconds(), old.kind(), old.x(), old.y(),
                note == null ? "" : note, old.origin()));
    }

    /** Load previously saved tags for this match. Replaces the current list and clears undo history. */
    public void restore(List<Tag> saved) {
        for (Tag tag : saved) {
            if (!tag.matchKey().equals(match.key())) {
                throw new IllegalArgumentException("tag belongs to a different match");
            }
        }
        tags.clear();
        tags.addAll(saved);
        undo.clear();
    }

    /** Tags in time order, as they would be saved. */
    public List<Tag> snapshot() {
        List<Tag> sorted = new ArrayList<>(tags);
        sorted.sort(Comparator.comparingDouble(Tag::seconds));
        return List.copyOf(sorted);
    }

    public int size() {
        return tags.size();
    }

    private Tag tagAt(int index) {
        if (index < 0 || index >= tags.size()) {
            throw new IndexOutOfBoundsException("no tag at " + index);
        }
        return tags.get(index);
    }

    private void remember() {
        undo.add(new ArrayList<>(tags));
    }
}
