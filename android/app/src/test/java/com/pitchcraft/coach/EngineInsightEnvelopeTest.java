package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Envelope identity: no engine/id or duplicate id never audits clean. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EngineInsightEnvelopeTest {

    private static EngineInsight good(String id) {
        return EngineInsight.of(EngineInsight.Engine.MATCH, id,
                "Headline", "Schlagzeile", "n=10, thin", "n=10, dünn",
                "event data", "Ereignisdaten", "watch video", "Video ansehen");
    }

    @Test
    public void missingEngineOrIdIsRefused() {
        EngineInsight noEngine = EngineInsight.of(null, "a",
                "H", "S", "u", "u", "p", "p", "n", "n");
        assertTrue(noEngine.refused);
        assertEquals(Boolean.TRUE, noEngine.headlineEn.contains("engine"));
        EngineInsight noId = EngineInsight.of(
                EngineInsight.Engine.MATCH, "  ",
                "H", "S", "u", "u", "p", "p", "n", "n");
        assertTrue(noId.refused);
        assertEquals(Boolean.TRUE, noId.headlineEn.contains("id"));
    }

    @Test
    public void auditFlagsDuplicateAndUnidentified() {
        assertEquals(1, EngineInsight.audit(
                Arrays.asList(good("dup"), good("dup"))).size());
        assertEquals(1, EngineInsight.audit(Arrays.asList(
                EngineInsight.refused(null, "x", "r", "r", "p", "p"))).size());
        assertTrue(EngineInsight.audit(
                Arrays.asList(good("a"), good("b"))).isEmpty());
    }
}
