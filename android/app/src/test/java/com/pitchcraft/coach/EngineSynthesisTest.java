package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cross-engine synthesis (premium20 Analyse): triage over the five
 * envelopes — readable vs withheld, rival per readable read, unlock
 * route per withheld read, no importance score, EN/DE same claims.
 * Behaviour assertions only (pin-audit ceiling): flags, counts,
 * routes and line shapes, not exact copy.
 */
public class EngineSynthesisTest {

    private static int linesWith(List<String> lines, String needle) {
        int n = 0;
        for (String line : lines) if (line.contains(needle)) n++;
        return n;
    }

    @Test public void synthesisFirstThenFiveEnginesInOrder() {
        List<EngineSurfaceModel.Section> sections =
                EngineSurfaceModel.build(new EngineSurfaceModel.Inputs());
        assertEquals(6, sections.size());
        assertEquals(EngineInsight.Engine.SYNTHESIS, sections.get(0).engine);
        EngineInsight.Engine[] order = {
                EngineInsight.Engine.MATCH, EngineInsight.Engine.PLAYER,
                EngineInsight.Engine.PREDICTIVE, EngineInsight.Engine.TRAINING,
                EngineInsight.Engine.COACHING};
        for (int i = 0; i < order.length; i++)
            assertEquals(order[i], sections.get(i + 1).engine);
        List<EngineInsight> insights = new ArrayList<>();
        for (EngineSurfaceModel.Section s : sections) insights.add(s.insight);
        assertTrue("envelope complete incl. synthesis",
                EngineInsight.audit(insights).isEmpty());
    }

    @Test public void emptyInputsWithholdFourAndNameUnlockRoutes() {
        List<EngineSurfaceModel.Section> sections =
                EngineSurfaceModel.build(new EngineSurfaceModel.Inputs());
        // No-data reads are refusals now, not generic readable headlines.
        for (int i = 1; i <= 4; i++)
            assertTrue(sections.get(i).titleEn + " refused",
                    sections.get(i).insight.refused);
        assertFalse("coaching default step stays readable",
                sections.get(5).insight.refused);
        EngineSurfaceModel.Section syn = sections.get(0);
        // Headline counts match the envelopes: 1 readable, 4 withheld.
        assertTrue(Character.isDigit(syn.insight.headlineEn.charAt(0)));
        assertEquals(4, linesWith(syn.lines(false), "withheld —"));
        assertEquals(4, linesWith(syn.lines(true), "zurückgehalten —"));
        assertEquals(4, linesWith(syn.lines(false), "Unlock:"));
        assertEquals(1, linesWith(syn.lines(false), "Rival:"));
        assertEquals(1, linesWith(syn.lines(true), "Rivale:"));
        // Next action unlocks the first withheld engine (match -> study).
        assertEquals(sections.get(1).route, syn.route);
        assertEquals("study", syn.route);
        // Visible-line cap on the hub card is 8; synthesis fits whole.
        assertTrue(syn.lines(false).size() <= 8);
        assertEquals(syn.lines(false).size(), syn.lines(true).size());
        for (String line : syn.lines(false)) assertFalse(line.trim().isEmpty());
        for (String line : syn.lines(true)) assertFalse(line.trim().isEmpty());
        // Uncertainty and provenance are stated, both languages.
        assertFalse(syn.insight.uncertaintyEn.trim().isEmpty());
        assertFalse(syn.insight.uncertaintyDe.trim().isEmpty());
        assertFalse(syn.insight.provenanceEn.trim().isEmpty());
        assertFalse(syn.insight.provenanceDe.trim().isEmpty());
    }

    @Test public void nullAndEmptySynthesisRefuseWithRoute() {
        for (List<EngineSurfaceModel.Section> in :
                new List[]{null, Collections.emptyList()}) {
            EngineSurfaceModel.Section syn = EngineSynthesis.triage(in);
            assertTrue(syn.insight.refused);
            assertFalse(syn.route.trim().isEmpty());
            assertFalse(syn.lines(false).isEmpty());
            assertFalse(syn.lines(true).isEmpty());
        }
    }

    @Test public void allReadableSynthesisArguesRivalsNotUnlocks() {
        List<EngineSurfaceModel.Section> engines = new ArrayList<>();
        EngineInsight.Engine[] order = {
                EngineInsight.Engine.MATCH, EngineInsight.Engine.PLAYER,
                EngineInsight.Engine.PREDICTIVE, EngineInsight.Engine.TRAINING,
                EngineInsight.Engine.COACHING};
        for (EngineInsight.Engine e : order) {
            EngineSurfaceModel.Section s = new EngineSurfaceModel.Section(
                    e, e.name() + " engine", e.name() + "-Engine", "study",
                    "Open", "Öffnen",
                    EngineInsight.of(e, e.name().toLowerCase(),
                            "Headline " + e.name(), "Schlagzeile " + e.name(),
                            "uncertainty", "Unsicherheit",
                            "provenance", "Herkunft",
                            "next check", "nächste Prüfung"));
            s.add("line", "Zeile");
            engines.add(s);
        }
        EngineSurfaceModel.Section syn = EngineSynthesis.triage(engines);
        assertFalse(syn.insight.refused);
        assertEquals(0, linesWith(syn.lines(false), "withheld —"));
        assertEquals(0, linesWith(syn.lines(false), "Unlock:"));
        // Every readable read carries its rival, both languages.
        assertEquals(5, linesWith(syn.lines(false), "Rival:"));
        assertEquals(5, linesWith(syn.lines(true), "Rivale:"));
        // First line reads first the first readable engine.
        assertTrue(syn.lines(false).get(0).contains(order[0].name()));
        assertEquals(syn.lines(false).size(), syn.lines(true).size());
    }
}
