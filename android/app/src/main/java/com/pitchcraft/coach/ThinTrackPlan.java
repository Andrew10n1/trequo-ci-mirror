package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin-track content depth plan (gap audit: l8=3, l1=4, l5=7 lessons).
 * Own-words only, source-labelled, NO invented expert sign-off:
 * reviewStatus stays UNREVIEWED until a real reviewer exists; tracks
 * without evidence are honestly demoted, never padded.
 */
public final class ThinTrackPlan {
    public enum Review { UNREVIEWED } // only honest value today
    public enum Action { BUILD, DEMOTE }

    public static final class Track {
        public final String id; public final int lessons, target;
        public final Action action; public final Review review = Review.UNREVIEWED;
        public Track(String id, int lessons, int target, boolean evidenced) {
            if (id == null || id.trim().isEmpty() || lessons < 0 || target < lessons)
                throw new IllegalArgumentException("track");
            this.id = id.trim(); this.lessons = lessons; this.target = target;
            action = evidenced ? Action.BUILD : Action.DEMOTE;
        }
        public int gap() { return target - lessons; }
        public String badge() {
            return id + " · " + lessons + "→" + target + " · unreviewed"
                    + (action == Action.DEMOTE ? " · demoted" : "");
        }
    }

    /** Lesson seed: own-words cue <= 8 words + source label mandatory. */
    public static final class Seed {
        public final String trackId, cue, sourceLabel;
        public Seed(String trackId, String cue, String source) {
            if (cue == null || cue.trim().split("\\s+").length > 8
                    || source == null || source.trim().isEmpty()
                    || trackId == null || trackId.trim().isEmpty())
                throw new IllegalArgumentException("seed: short cue + source");
            this.trackId = trackId.trim(); this.cue = cue.trim();
            sourceLabel = source.trim();
        }
    }

    private final List<Track> tracks = new ArrayList<>();
    private final List<Seed> seeds = new ArrayList<>();
    public ThinTrackPlan add(Track t) { tracks.add(t); return this; }
    public ThinTrackPlan add(Seed s) {
        for (Track t : tracks)
            if (t.id.equals(s.trackId) && t.action == Action.DEMOTE)
                throw new IllegalArgumentException("no seeds for demoted track");
        seeds.add(s); return this;
    }
    public List<Track> tracks() { return java.util.Collections.unmodifiableList(tracks); }
    public int totalGap() { int g = 0; for (Track t : tracks) if (t.action == Action.BUILD) g += t.gap(); return g; }
    public int seedCount(String trackId) {
        int n = 0; for (Seed s : seeds) if (s.trackId.equals(trackId)) n++; return n;
    }
    /** Coverage honesty: seeds vs gap, never claimed complete early. */
    public boolean covered(String trackId) {
        for (Track t : tracks) if (t.id.equals(trackId))
            return t.action == Action.BUILD && seedCount(trackId) >= t.gap();
        return false;
    }
}
