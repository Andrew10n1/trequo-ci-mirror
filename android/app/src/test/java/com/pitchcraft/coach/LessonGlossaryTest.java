package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Glossary + next-step wiring (fix-all lane 3): assets parse, parity, chain. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonGlossaryTest {

    private static String asset(String name) throws Exception {
        // W4 integration: glossary/next-step single-sourced from content/
        // (gradle copySingleSourceAssets ships them as assets); read the
        // authoring source in unit tests.
        String[] roots = {
            "content/", "../content/",
            "android/app/src/main/assets/", "app/src/main/assets/",
            "src/main/assets/", "../android/app/src/main/assets/"};
        for (String r : roots) {
            java.nio.file.Path p = Paths.get(r + name);
            if (Files.exists(p)) return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        }
        // CI runs from repo root or android/; walk up a few levels.
        java.nio.file.Path dir = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++, dir = dir.getParent()) {
            for (String rel : new String[]{"android/app/src/main/assets/", "content/"}) {
                java.nio.file.Path p = dir.resolve(rel + name);
                if (Files.exists(p)) return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
            }
        }
        fail("asset not found: " + name);
        return "";
    }

    @Test public void glossary109TermsParityAndLessonLinks() throws Exception {
        LessonGlossary g = LessonGlossary.parse(
                asset("glossary.json"), asset("lesson-next-step.json"));
        assertEquals(133, g.allTerms().size()); // 85 W1 + 24 specialist + 24 content-depth
        assertTrue("EN/DE definition parity", g.definitionsParity());
        assertTrue("EN/DE misconception parity 133/133", g.misconceptionsParity());
        int moduleOnly = 0;
        for (LessonGlossary.Term t : g.allTerms()) {
            assertFalse(t.definition(true).trim().isEmpty());
            assertFalse(t.definition(false).trim().isEmpty());
            if (t.lessons.isEmpty()) { moduleOnly++; continue; } // labelled module-only
            assertFalse(t.explainerLines(true, t.lessons.get(0)).get(1).isEmpty());
            assertFalse(t.explainerLines(false, t.lessons.get(0)).get(1).isEmpty());
            assertTrue(t.explainerLines(true, t.lessons.get(0)).get(2)
                    .startsWith("Häufiger Irrtum: "));
            assertTrue(t.explainerLines(false, t.lessons.get(0)).get(2)
                    .startsWith("Common misconception: "));
            assertTrue(g.termsForLesson(t.lessons.get(0)).contains(t));
        }
        assertEquals("module-only terms", 51, moduleOnly); // 27 W1 + 24 checklist; content-depth 24 all lesson-linked (82 linked)
        assertTrue(g.termsForLesson("no-such-lesson").isEmpty());
        assertTrue(g.termsForLesson(null).isEmpty());
    }

    @Test public void nextStep570ChainNoDeadEnds() throws Exception {
        LessonGlossary g = LessonGlossary.parse(
                asset("glossary.json"), asset("lesson-next-step.json"));
        assertEquals(570, g.nextStepCount()); // 338 legacy derived + 232 licence
        int terminals = 0;
        LessonGlossary.NextStep cur = g.nextStepFor("l1");
        assertNotNull(cur);
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (cur != null) {
            assertTrue("visited once: " + cur.id, seen.add(cur.id));
            assertFalse(cur.artefact.trim().isEmpty());
            assertFalse(cur.feedbackPrompt.trim().isEmpty());
            assertFalse(cur.cardLines(true).isEmpty());
            assertFalse(cur.cardLines(false).isEmpty());
            if (cur.terminal()) { terminals++; break; }
            cur = g.nextStepFor(cur.nextId);
            assertNotNull("next resolves", cur);
        }
        assertEquals(570, seen.size());
        assertEquals(1, terminals);
        assertNull(g.nextStepFor("legacy-001"));
    }

    @Test public void glossaryWordsCappedDeWholeHeroSp() {
        // Lesson18: visible caps whole (head 4 + hero prompt 8 +
        // first index row 3x3 = 21 <= 25 above the fold; explainer
        // title 4 + body 14; next-step head 3 + headline 8),
        // DE compounds step the hero size down, never mid-word.
        assertEquals("one two three\u2026",
                LessonGlossaryPanel.visibleWords("one two three four", 3));
        assertEquals("short",
                LessonGlossaryPanel.visibleWords(" short ", 8));
        assertEquals(24f, LessonGlossaryPanel.heroSpFor("Kurzer Begriff", 1f), 0.01f);
        assertEquals(20f, LessonGlossaryPanel.heroSpFor(
                "Pressingausloeser erkennen", 1f), 0.01f);
        assertEquals(18f, LessonGlossaryPanel.heroSpFor(
                "Verteidigungsverbundverschiebung erkennen", 1f), 0.01f);
        assertTrue(LessonGlossaryPanel.heroSpFor("Begriff", 1.85f) < 24f);
    }

    @Test public void malformedAssetsFailClosed() {
        LessonGlossary g = LessonGlossary.parse("{broken", null);
        assertTrue(g.allTerms().isEmpty());
        assertEquals(0, g.nextStepCount());
        assertFalse(g.definitionsParity());
        assertFalse(g.misconceptionsParity());
    }
}
