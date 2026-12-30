package com.pitchcraft.coach.hub;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TagKindsTest {

    @Test
    public void knownKindsAreAccepted() {
        assertTrue(TagKinds.isKnown("press"));
        assertTrue(TagKinds.isKnown("pressing-trigger"));
        assertTrue(TagKinds.isKnown("note"));
    }

    @Test
    public void shotOnTargetIsATaggableKindForS1() {
        assertTrue(TagKinds.isKnown("shot-on-target"));
        assertTrue(TagKinds.ALL.contains(TagRules2.KIND_SHOT_ON_TARGET));
    }

    @Test
    public void unknownOrMissingKindsAreRefused() {
        assertFalse(TagKinds.isKnown("expected-goals"));
        assertFalse(TagKinds.isKnown(""));
        assertFalse(TagKinds.isKnown(null));
    }
}
