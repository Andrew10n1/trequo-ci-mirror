package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Written for the profile lane. Not run: testing was paused when this was authored. Plain JVM, no Android classes. */
public class CoachSafeguardsTest {
    @Test
    public void flagsPercentageNotInContext() {
        assertTrue(CoachSafeguards.hasUnverifiedClaims("Teams that press win 62% more often.", "How do I press?", "ctx"));
    }

    @Test
    public void allowsPercentageTheUserSupplied() {
        assertFalse(CoachSafeguards.hasUnverifiedClaims("Your 60% duel rate is low.", "We won 60% of duels", "ctx"));
    }

    @Test
    public void flagsResearchClaim() {
        assertTrue(CoachSafeguards.hasUnverifiedClaims("Studies show small sided games work.", "q", "c"));
        assertFalse(CoachSafeguards.hasUnverifiedClaims("Try a 4v4 with two goals.", "q", "c"));
    }

    @Test
    public void welfareQuestionGetsNotice() {
        String shown = CoachSafeguards.present("Talk to someone.", "A player told me about abuse", "c");
        assertTrue(shown.contains("safeguarding route"));
        assertFalse(CoachSafeguards.present("Fine.", "How to press?", "c").contains("safeguarding route"));
    }

    @Test
    public void germanWelfareTermsTriggerNotice() {
        // Audit C-10: German disclosures must trip the same safeguard.
        String[] german = {
                "Ein Spieler hat mir von Missbrauch erzählt",
                "Es geht um Kinderschutz im Verein",
                "Sie spricht über Suizid",
                "Selbstverletzung nach dem Spiel",
                "Gehirnerschütterung im Training",
                "Er hat blaue Flecken am Arm",
                "Vernachlässigung zu Hause",
        };
        for (String q : german) {
            assertTrue(q, CoachSafeguards.touchesWelfare(q));
            assertTrue(q, CoachSafeguards.present("Antwort.", q, "c")
                    .contains("Kinderschutz-Weg"));
        }
        assertFalse(CoachSafeguards.touchesWelfare("Wie presse ich hoch?"));
    }

    @Test
    public void replyTextIsNotRewritten() {
        assertTrue(CoachSafeguards.present("Hello coach.", "q", "c").startsWith("Hello coach."));
    }

    @Test
    public void structuredModesPassThroughUntouched() {
        assertEquals("{\"a\":1}", CoachSafeguards.presentForMode("assessor", "{\"a\":1}", "q", "c"));
        assertTrue(CoachSafeguards.presentForMode("challenger", "Try it.", "q", "c").endsWith(CoachSafeguards.AI_LABEL));
    }

    @Test
    public void contextBuilderHidesAnswerByDefaultAndNeverSendsLogs() {
        CoachContextBuilder.Inputs in = new CoachContextBuilder.Inputs();
        in.lessonCount = 278;
        in.lessonAnswer = "secret answer";
        in.gameModelBuild = "secret model";
        in.matchEventCount = 4;
        in.notebookCount = 2;
        String ctx = CoachContextBuilder.build(in);
        assertFalse(ctx.contains("secret"));
        assertFalse(ctx.contains("Game Model build-up"));
        assertTrue(ctx.contains("not recorded"));
        assertTrue(ctx.contains("content never shared"));
        in.shareNotes = true;
        String shared = CoachContextBuilder.build(in);
        assertTrue(shared.contains("secret answer"));
        assertTrue(shared.contains("secret model"));
        assertTrue(shared.length() <= CoachContextBuilder.MAX_CHARS);
    }

    @Test
    public void germanPercentageAndSubstringFiguresAreFlagged() {
        assertTrue(CoachSafeguards.hasUnverifiedClaims("Nur 8 Prozent der Pässe kamen an.", "Wie war das Passspiel?", "ctx"));
        assertTrue(CoachSafeguards.hasUnverifiedClaims("You created 20 chances.", "q", "Season 2026"));
        assertFalse(CoachSafeguards.hasUnverifiedClaims("Nur 8 Prozent kamen an.", "Wir hatten 8 Prozent", "ctx"));
    }

    @Test
    public void unverifiedNoticeIsBilingual() {
        String shown = CoachSafeguards.present("Teams win 62% more often.", "How do I press?", "ctx");
        assertEquals("Teams win 62% more often.\n\n"
                + "Note: this reply contains figures or research claims the app cannot check. Treat them as unverified. "
                + "Hinweis: Diese Antwort enthält Zahlen oder Forschungsbehauptungen, die die App nicht prüfen kann. "
                + "Behandle sie als ungeprüft.\n\n"
                + "AI-generated and unverified. Not medical or safeguarding advice.", shown);
    }
}
