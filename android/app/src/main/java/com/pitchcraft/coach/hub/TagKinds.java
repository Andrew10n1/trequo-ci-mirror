package com.pitchcraft.coach.hub;

import java.util.List;

/**
 * The fixed vocabulary of things a user can tag, shared by the tagger and the detectors.
 * Kept short on purpose: a fast tagger needs few buttons. Words match the terms already used in the app.
 */
public final class TagKinds {

    private TagKinds() {
    }

    public static final List<String> ALL = List.of(
            "press",
            "pressing-trigger",
            "turnover",
            "pass",
            "cross",
            "dribble",
            "shot",
            "shot-on-target",
            "goal",
            "counter",
            "transition",
            "set-piece",
            "goalkeeping",
            "foul",
            "note");

    public static boolean isKnown(String kind) {
        return kind != null && ALL.contains(kind);
    }
}
