package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Profile3 deep exhibit grammar: pure, runs standalone before
 * enqueue. Rendered-frame assertions live in HubSmokeProfileTest.
 */
public class ProfileDeepExhibitTest {
    @Test public void platesNumberFromExhibit03() {
        assertEquals(3, ProfileDeepExhibit.FIRST_PLATE);
        assertEquals("03", ProfileDeepExhibit.plateNumeral(3));
        assertEquals("09", ProfileDeepExhibit.plateNumeral(9));
        assertEquals("10", ProfileDeepExhibit.plateNumeral(10));
        // A stale counter can never renumber a deep room into
        // the Exhibit 02 portrait room above it.
        assertEquals("03", ProfileDeepExhibit.plateNumeral(1));
    }

    @Test public void plaqueRowsAreTouchSafeAndGrowWithScale() {
        assertEquals(72, ProfileDeepExhibit.plaqueRowDp(1.0f));
        assertTrue(ProfileDeepExhibit.plaqueRowDp(1.3f) > 72);
        assertEquals(ProfileDeepExhibit.plaqueRowDp(1.3f),
                ProfileDeepExhibit.plaqueRowDp(2.0f));
        assertTrue(ProfileDeepExhibit.plaqueRowDp(0.8f) >= 72);
    }

    @Test public void evidenceRowsKeepReadableFloor() {
        assertEquals(56, ProfileDeepExhibit.evidenceRowDp(1.0f));
        assertTrue(ProfileDeepExhibit.evidenceRowDp(1.3f) > 56);
        assertTrue(ProfileDeepExhibit.evidenceRowDp(0.8f) >= 56);
    }

    @Test public void plateTitlesShrinkCapOnNarrowRoomsOnly() {
        assertEquals(30, ProfileDeepExhibit.plateTitleSp(411, false));
        assertEquals(26, ProfileDeepExhibit.plateTitleSp(320, false));
        assertEquals(24, ProfileDeepExhibit.plateTitleSp(411, true));
        assertEquals(24, ProfileDeepExhibit.plateTitleSp(320, true));
    }

    @Test public void goldStaysInFirstRoomOnly() {
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
        assertTrue(ProfileDeepExhibit.NUMERAL_WIDTH_DP >= 40);
    }

    @Test public void trackIndexSpeaksBothLanguages() {
        // Profile11: plaque track index replaces the gold-bar
        // chart; plate, row fallback and empty line EN+DE,
        // stored track names verbatim in both languages.
        assertEquals("The record by track",
                ProfileDeepExhibit.plateLabel("track-index", false));
        assertEquals("Die Akte je Weg",
                ProfileDeepExhibit.plateLabel("track-index", true));
        assertEquals("Track 3",
                ProfileDeepExhibit.trackRowName("  ", 2, false));
        assertEquals("Weg 3",
                ProfileDeepExhibit.trackRowName(null, 2, true));
        assertEquals("Foundations",
                ProfileDeepExhibit.trackRowName(" Foundations ", 0, true));
        assertTrue(ProfileDeepExhibit.trackIndexEmpty(false)
                .contains("open Learn"));
        assertTrue(ProfileDeepExhibit.trackIndexEmpty(true)
                .contains("Lernen"));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void evidenceIndexSpeaksBothLanguages() {
        // Profile12: plaque evidence index replaces the boxed
        // gold chips; plate, row names, empty line and spoken
        // door EN+DE, stored clauses verbatim.
        assertEquals("The evidence, up close",
                ProfileDeepExhibit.plateLabel("evidence-index", false));
        assertEquals("Die Nachweise im Blick",
                ProfileDeepExhibit.plateLabel("evidence-index", true));
        assertEquals("Decide",
                ProfileDeepExhibit.evidenceIndexName("DECIDE", false));
        assertEquals("Entscheiden",
                ProfileDeepExhibit.evidenceIndexName("DECIDE", true));
        assertEquals("Spieler",
                ProfileDeepExhibit.evidenceIndexName("PLAYERS", true));
        assertEquals("Evidence",
                ProfileDeepExhibit.evidenceIndexName("  ", false));
        assertEquals("No evidence recorded yet",
                ProfileDeepExhibit.evidenceIndexLine(
                        "No evidence recorded", false));
        assertEquals("Noch kein Nachweis gespeichert",
                ProfileDeepExhibit.evidenceIndexLine("", true));
        assertEquals("Weak on rest defence",
                ProfileDeepExhibit.evidenceIndexLine(
                        " Weak on rest defence ", true));
        assertTrue(ProfileDeepExhibit.evidenceIndexSpoken(
                "Decide", "No evidence recorded yet", false)
                .endsWith("Open all six domains."));
        assertTrue(ProfileDeepExhibit.evidenceIndexSpoken(
                "Entscheiden", "Noch kein Nachweis gespeichert", true)
                .contains("sechs Bereiche"));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void everyPlateSpeaksGermanNotEnglish() {
        // Profile5: no hard-coded English plate under a German
        // Exhibit 02. Every key resolves, DE is a real German
        // label (never the English one, never the raw key).
        for (String key : ProfileDeepExhibit.PLATE_KEYS) {
            String en = ProfileDeepExhibit.plateLabel(key, false);
            String de = ProfileDeepExhibit.plateLabel(key, true);
            assertFalse(key + " EN blank", en.isEmpty());
            assertFalse(key + " DE blank", de.isEmpty());
            assertFalse(key + " DE is raw key", de.equals(key));
            assertFalse(key + " DE leaks EN: " + de, de.equals(en));
        }
        assertEquals("Missionskarte",
                ProfileDeepExhibit.plateLabel("mission-map", true));
        assertEquals("Mission map",
                ProfileDeepExhibit.plateLabel("mission-map", false));
        assertEquals("Nachweise, R\u00FCckblick & Wachstum",
                ProfileDeepExhibit.plateLabel("evidence-tail", true));
    }

    @Test public void foldDoorStateWordAndSpokenBothLanguages() {
        assertEquals("Show", ProfileDeepExhibit.foldStateWord(false, false));
        assertEquals("Hide", ProfileDeepExhibit.foldStateWord(true, false));
        assertEquals("Anzeigen", ProfileDeepExhibit.foldStateWord(false, true));
        assertEquals("Ausblenden", ProfileDeepExhibit.foldStateWord(true, true));
        assertEquals("Show: Licence & studios",
                ProfileDeepExhibit.foldSpoken("Licence & studios", false, false));
        assertEquals("Ausblenden: Lizenz & Studios",
                ProfileDeepExhibit.foldSpoken("Lizenz & Studios", true, true));
        assertFalse(ProfileDeepExhibit.foldGlyph(false)
                .equals(ProfileDeepExhibit.foldGlyph(true)));
    }

    @Test public void recordBodySpeaksBothLanguages() {
        // Profile6: body under the plates, not just titles.
        // EN notebook line byte-identical (pinned in HubSmoke).
        assertEquals("Notebook: 0 saved entries.",
                ProfileDeepExhibit.notebookLine(0, false));
        assertEquals("Notizbuch: 3 gespeicherte Eintr\u00E4ge.",
                ProfileDeepExhibit.notebookLine(3, true));
        assertTrue(ProfileDeepExhibit.goalsEmptyLine(5, false)
                .startsWith("No goals yet. Add up to 5"));
        assertTrue(ProfileDeepExhibit.goalsEmptyLine(5, true)
                .startsWith("Noch keine Ziele."));
        assertTrue(ProfileDeepExhibit.goalsFullLine(5, true)
                .contains("offene Ziele"));
        assertEquals("Show 4 more lessons",
                ProfileDeepExhibit.showMoreLine(4, true, false));
        assertEquals("4 weitere Versuche anzeigen",
                ProfileDeepExhibit.showMoreLine(4, false, true));
        assertEquals("Assessed practice",
                ProfileDeepExhibit.proofKindLabel("practice", false));
        assertEquals("Bewertete Praxis",
                ProfileDeepExhibit.proofKindLabel("practice", true));
        assertEquals("Evidence",
                ProfileDeepExhibit.proofKindLabel("unknown", false));
        assertEquals("Zustimmen",
                ProfileDeepExhibit.verdictWord("agree", true));
        assertEquals("Agree",
                ProfileDeepExhibit.verdictWord("agree", false));
        assertEquals("custom",
                ProfileDeepExhibit.verdictWord("custom", true));
    }

    @Test public void goalRowsStateActionAndSpokenBothLanguages() {
        assertEquals("Open", ProfileDeepExhibit.goalStateWord(false, false));
        assertEquals("Erledigt", ProfileDeepExhibit.goalStateWord(true, true));
        assertEquals("Done", ProfileDeepExhibit.goalActionWord(false, false));
        assertEquals("Wieder \u00F6ffnen",
                ProfileDeepExhibit.goalActionWord(true, true));
        assertEquals("Mark goal done: Scan earlier",
                ProfileDeepExhibit.goalSpoken(false, "Scan earlier", false));
        assertEquals("Ziel wieder \u00F6ffnen: Scan earlier",
                ProfileDeepExhibit.goalSpoken(true, "Scan earlier", true));
        assertEquals("Ziel entfernen: Scan earlier",
                ProfileDeepExhibit.goalRemoveSpoken("Scan earlier", true));
        // Goal rows reuse the evidence-row floor: 56dp at 1.0,
        // growing with font scale, never a small text button.
        assertTrue(ProfileDeepExhibit.evidenceRowDp(1.3f) > 56);
    }

    @Test public void modelLinesSpeakBothLanguagesEnIdentical() {
        // Profile7: EN byte-identical to the model lines,
        // DE real German, numbers unchanged.
        assertEquals("No completed sessions in the last 7 days.",
                ProfileDeepExhibit.weeklyLine(0, 7, 0, false));
        assertEquals("Completed 3 of the last 7 days, about 40 minutes of work.",
                ProfileDeepExhibit.weeklyLine(3, 7, 40, false));
        assertTrue(ProfileDeepExhibit.weeklyLine(3, 7, 40, true)
                .startsWith("3 der letzten 7 Tage"));
        assertEquals("Recurring: Scanning was your debrief focus on 3 of the last 7 days, still coming up.",
                ProfileDeepExhibit.recurringLine("Scanning", 3, 7, true, false));
        assertTrue(ProfileDeepExhibit.recurringLine("Scanning", 3, 7, true, true)
                .startsWith("Wiederkehrend: Scanning"));
        assertEquals("Attacking \u00B7 Unrated \u00B7 from Decision Trainer, in-possession principles",
                ProfileDeepExhibit.attributeLine("Attacking", -1, 9, 0,
                        "Decision Trainer, in-possession principles", false));
        assertEquals("Angriff \u00B7 Ohne Wertung \u00B7 aus Entscheidungs-Trainer, Prinzipien in Ballbesitz",
                ProfileDeepExhibit.attributeLine("Attacking", -1, 9, 0,
                        "Decision Trainer, in-possession principles", true));
        assertEquals("Tactical \u00B7 Competent 11/20 \u00B1 4 \u00B7 n=2 \u00B7 from Decision Trainer, all attempts",
                ProfileDeepExhibit.attributeLine("Tactical", 11, 4, 2,
                        "Decision Trainer, all attempts", false));
        assertTrue(ProfileDeepExhibit.attributeLine("Tactical", 11, 4, 2,
                "Decision Trainer, all attempts", true).startsWith("Taktik \u00B7 Kompetent 11/20"));
        assertEquals("No coaching cycles completed yet.",
                ProfileDeepExhibit.cyclesLine(0, 0, false));
        assertEquals("2 coaching cycles completed \u00B7 1 with an AI assessment estimate",
                ProfileDeepExhibit.cyclesLine(2, 1, false));
        assertTrue(ProfileDeepExhibit.cyclesLine(2, 1, true)
                .contains("Coaching-Zyklen abgeschlossen"));
        assertEquals("No evidence yet \u00B7 12 lessons",
                ProfileDeepExhibit.trackLine(0, 12, 0, 0, false));
        assertEquals("3 of 12 quizzed \u00B7 1 with assessed practice \u00B7 2 proficient or higher",
                ProfileDeepExhibit.trackLine(3, 12, 1, 2, false));
        assertTrue(ProfileDeepExhibit.trackLine(3, 12, 1, 2, true)
                .contains("mit Quiz"));
        assertEquals("Session Designer: no saved session plans yet.",
                ProfileDeepExhibit.sessionLine(0, 0, 0, "", false));
        assertEquals("Session Designer: 2 saved plans \u00B7 1 older entry without an id (may repeat one session) \u00B7 1 review logged \u00B7 last plan saved 1 Jan 2027. Plans are planned, not delivered.",
                ProfileDeepExhibit.sessionLine(2, 1, 1, "1 Jan 2027", false));
        assertTrue(ProfileDeepExhibit.sessionLine(2, 1, 1, "1. Jan. 2027", true)
                .startsWith("Einheiten-Designer: 2 gespeicherte Pl\u00E4ne"));
        assertEquals("Scanning \u00B7 date not recorded \u00B7 passed (AI estimate) \u00B7 application 7/10, specificity 6.5/10, evidence 8/10, reflection 5/10",
                ProfileDeepExhibit.historyLine("Scanning", "", "", true, true,
                        7, 6.5, 8, 5, false));
        assertTrue(ProfileDeepExhibit.historyLine("Scanning", "", "", true, true,
                7, 6.5, 8, 5, true).contains("bestanden (KI-Sch\u00E4tzung)"));
        assertEquals("Level 2 \u00B7 Proficient \u00B7 missing: quiz at 80% or more",
                ProfileDeepExhibit.ladderLine(2, "Proficient", false,
                        ProfileDeepExhibit.ladderMissing("quiz at 80% or more", false), false));
        assertEquals("Niveau 2 \u00B7 Kompetent \u00B7 fehlt: Quiz mit 80 % oder mehr",
                ProfileDeepExhibit.ladderLine(2, "Proficient", false,
                        ProfileDeepExhibit.ladderMissing("quiz at 80% or more", true), true));
        assertTrue(ProfileDeepExhibit.ladderMissing(
                "a practice artefact (completeness floor: 120+ char explanation, 80+ char artefact \u2014 completeness, not quality)", true)
                .startsWith("ein Praxis-Artefakt (Vollst\u00E4ndigkeitsgrenze: 120+ Zeichen"));
        assertTrue(ProfileDeepExhibit.ladderNextTask(
                "Save a practice artefact for this lesson.", true)
                .startsWith("Speichere ein Praxis-Artefakt"));
        assertEquals("unknown phrase",
                ProfileDeepExhibit.ladderMissing("unknown phrase", true));
        assertEquals("nicht bewertet",
                ProfileDeepExhibit.quizStateWord("not assessed", true));
        assertEquals("not assessed",
                ProfileDeepExhibit.quizStateWord("not assessed", false));
        assertEquals("Meine Mannschaft",
                ProfileDeepExhibit.plateLabel("my-team", true));
    }

    @Test public void lastModelLinesSpeakBothLanguagesEnIdentical() {
        // Profile8: domain names, overview, mastery,
        // uncertainty, gap and mission. EN byte-identical
        // to the model lines, DE real German, same counts.
        for (String domain : ProfileDeepExhibit.DOMAINS) {
            assertEquals(domain,
                    ProfileDeepExhibit.domainName(domain, false));
            String de = ProfileDeepExhibit.domainName(domain, true);
            assertFalse(domain + " DE leaks EN", de.equals(domain));
            assertFalse(de.isEmpty());
        }
        assertEquals("Entscheidungsfindung",
                ProfileDeepExhibit.domainName("Decision-making", true));
        assertEquals("Custom domain",
                ProfileDeepExhibit.domainName("Custom domain", true));
        String raw = "3 decision scenarios attempted \u00B7 1 due for review \u00B7 "
                + "2 assessed practice passes \u00B7 1 completed coaching cycles. "
                + "Counts of evidence, not a score or a completion percentage.";
        assertEquals(raw, ProfileDeepExhibit.overviewLine(
                raw, 3, 1, 2, 1, false));
        assertTrue(ProfileDeepExhibit.overviewLine(
                raw, 3, 1, 2, 1, true).startsWith(
                        "3 Entscheidungsszenarien versucht"));
        assertTrue(ProfileDeepExhibit.overviewLine(
                "Nothing recorded yet. A finished quiz, a decision attempt, "
                        + "an assessed practice task or a logged match creates evidence.",
                0, 0, 0, 0, true).startsWith("Noch nichts eingetragen."));
        assertEquals("Novice", ProfileDeepExhibit.masteryWord(0, false));
        assertEquals("Developing", ProfileDeepExhibit.masteryWord(1, false));
        assertEquals("Proficient", ProfileDeepExhibit.masteryWord(2, false));
        assertEquals("Master", ProfileDeepExhibit.masteryWord(3, false));
        assertEquals("Einsteiger", ProfileDeepExhibit.masteryWord(0, true));
        assertEquals("Kompetent", ProfileDeepExhibit.masteryWord(2, true));
        assertEquals("Meister", ProfileDeepExhibit.masteryWord(3, true));
        assertEquals("No judged evidence yet \u00B7 coverage 2 of 4 stored fields \u00B7 radius stays at the centre",
                ProfileDeepExhibit.uncertaintyLine(
                        false, 2, -1, 0, 0, "", false, false));
        assertTrue(ProfileDeepExhibit.uncertaintyLine(
                false, 2, -1, 0, 0, "", false, true)
                .startsWith("Noch keine beurteilten Nachweise"));
        assertEquals("Judged level 2.5 of 3 (recency-weighted, keyword rubric \u2014 not a validated grade) \u00B7 n=4 \u00B7 spread 1 \u00B7 last 1 Jan 2027 \u00B7 stale \u2014 re-check",
                ProfileDeepExhibit.uncertaintyLine(
                        true, 4, 2.5, 4, 1, "1 Jan 2027", true, false));
        assertTrue(ProfileDeepExhibit.uncertaintyLine(
                true, 4, 2.5, 4, 1, "01.01.2027", true, true)
                .startsWith("Beurteiltes Niveau 2,5 von 3"));
        assertEquals("You predicted level 2; there is no judged evidence to compare yet \u2014 the mission below creates the first record.",
                ProfileDeepExhibit.gapLine(2, false, -1, false));
        assertTrue(ProfileDeepExhibit.gapLine(2, false, -1, true)
                .startsWith("Du hast Niveau 2 vorhergesagt"));
        assertEquals("Your prediction matches the judged evidence (gap under half a level).",
                ProfileDeepExhibit.gapLine(2, true, 2.4, false));
        assertEquals("You predicted 1.0 levels above the judged evidence \u2014 check what the records actually show.",
                ProfileDeepExhibit.gapLine(3, true, 2.0, false));
        assertEquals("You predicted 1.0 levels below the judged evidence \u2014 the records are stronger than your read.",
                ProfileDeepExhibit.gapLine(1, true, 2.0, false));
        assertTrue(ProfileDeepExhibit.gapLine(3, true, 2.0, true)
                .startsWith("Du hast 1,0 Niveaus \u00FCber"));
        assertEquals("One Decision Trainer scenario, first attempt unaided: name the cue, the cost and the opponent response before you pick. Stored next priority: Revisit scanning.",
                ProfileDeepExhibit.missionTask(
                        "Decision-making", "Revisit scanning.", false));
        assertTrue(ProfileDeepExhibit.missionTask(
                "Decision-making", "Revisit scanning.", true)
                .startsWith("Ein Szenario im Entscheidungs-Trainer"));
        assertTrue(ProfileDeepExhibit.missionTask(
                "Game analysis", "", true)
                .startsWith("Trage einen Spielmoment ein"));
        assertTrue(ProfileDeepExhibit.missionTask(
                "Skill gain", "", true)
                .startsWith("Beantworte zuerst die f\u00E4lligen"));
        assertEquals("Do the next stored-evidence step for this domain and save the artefact.",
                ProfileDeepExhibit.missionTask("Unknown", "", false));
    }

    @Test public void notebookRoomSpeaksBothLanguages() {
        // Profile9: Notebook plates/doors/entries EN+DE, user
        // tags verbatim sentence-case, never caps-shouted.
        assertEquals("Football Notebook",
                ProfileDeepExhibit.plateLabel("notebook", false));
        assertEquals("Fu\u00DFball-Notizbuch",
                ProfileDeepExhibit.plateLabel("notebook", true));
        assertEquals("Entries",
                ProfileDeepExhibit.plateLabel("notebook-entries", false));
        assertEquals("Eintr\u00E4ge",
                ProfileDeepExhibit.plateLabel("notebook-entries", true));
        assertEquals("Coaching note \u00B7 1 Jan 2027",
                ProfileDeepExhibit.notebookEntryLabel(
                        "", "1 Jan 2027", false));
        assertEquals("Trainernotiz \u00B7 01.01.2027",
                ProfileDeepExhibit.notebookEntryLabel(
                        "  ", "01.01.2027", true));
        assertEquals("Pressing, D-Jugend \u00B7 1 Jan 2027",
                ProfileDeepExhibit.notebookEntryLabel(
                        "Pressing, D-Jugend", "1 Jan 2027", true));
        assertEquals("Lesson response",
                ProfileDeepExhibit.notebookLessonLabel(false));
        assertEquals("Lektionsantwort",
                ProfileDeepExhibit.notebookLessonLabel(true));
        assertEquals("Open note",
                ProfileDeepExhibit.notebookOpenWord(false, false));
        assertEquals("Notiz \u00F6ffnen",
                ProfileDeepExhibit.notebookOpenWord(false, true));
        assertEquals("Read response",
                ProfileDeepExhibit.notebookOpenWord(true, false));
        assertEquals("Antwort lesen",
                ProfileDeepExhibit.notebookOpenWord(true, true));
        assertEquals("Tags and a short observation",
                ProfileDeepExhibit.notebookNewCaption(false));
        assertFalse(ProfileDeepExhibit.notebookNewCaption(true)
                .equals(ProfileDeepExhibit.notebookNewCaption(false)));
        assertEquals("Show 3 more",
                ProfileDeepExhibit.notebookShowMore(3, false));
        assertEquals("3 weitere anzeigen",
                ProfileDeepExhibit.notebookShowMore(3, true));
        assertEquals("Could not save the note.",
                ProfileDeepExhibit.notebookSaveError(false));
        assertFalse(ProfileDeepExhibit.notebookSaveError(true)
                .equals(ProfileDeepExhibit.notebookSaveError(false)));
    }

    @Test public void savedFindingsSpeakBothLanguages() {
        // Profile13: saved findings are a numbered plaque
        // index under their own plate, not boxed cards under
        // an English caps kicker; basis/revisit/more/export
        // lines speak the room's language, EN unchanged.
        assertEquals("Saved findings",
                ProfileDeepExhibit.plateLabel("saved-findings", false));
        assertEquals("Gespeicherte Befunde",
                ProfileDeepExhibit.plateLabel("saved-findings", true));
        assertEquals("from tracking",
                ProfileDeepExhibit.findingBasisLine("tracking", false));
        assertEquals("aus Tracking-Daten",
                ProfileDeepExhibit.findingBasisLine("tracking", true));
        assertEquals("from event data",
                ProfileDeepExhibit.findingBasisLine("events", false));
        assertEquals("aus Ereignisdaten",
                ProfileDeepExhibit.findingBasisLine("events", true));
        assertEquals("your note, watched on the official site",
                ProfileDeepExhibit.findingBasisLine("note", false));
        assertFalse(ProfileDeepExhibit.findingBasisLine("note", true)
                .equals(ProfileDeepExhibit.findingBasisLine(
                        "note", false)));
        assertEquals("2 open finding(s) due a revisit (oldest first).",
                ProfileDeepExhibit.findingRevisitLine(2, false));
        assertTrue(ProfileDeepExhibit.findingRevisitLine(2, true)
                .contains("Wiedervorlage"));
        assertEquals("+3 more saved analyses",
                ProfileDeepExhibit.findingMoreLine(3, false));
        assertEquals("+3 weitere gespeicherte Analysen",
                ProfileDeepExhibit.findingMoreLine(3, true));
        assertEquals("Export findings (JSON)",
                ProfileDeepExhibit.findingExportLabel(false));
        assertEquals("Befunde exportieren (JSON)",
                ProfileDeepExhibit.findingExportLabel(true));
    }

    @Test public void syncRoomSpeaksBothLanguages() {
        assertEquals("Cloud Sync",
                ProfileDeepExhibit.plateLabel("cloud-sync", false));
        assertEquals("Cloud-Sync",
                ProfileDeepExhibit.plateLabel("cloud-sync", true));
        assertEquals("Your connection",
                ProfileDeepExhibit.plateLabel(
                        "sync-connection", false));
        assertEquals("Deine Verbindung",
                ProfileDeepExhibit.plateLabel(
                        "sync-connection", true));
        assertEquals("Move your data",
                ProfileDeepExhibit.plateLabel("sync-move", false));
        assertEquals("Deine Daten bewegen",
                ProfileDeepExhibit.plateLabel("sync-move", true));
        for (String key : new String[]{"requirements", "save",
                "push", "restore"}) {
            assertFalse(key, ProfileDeepExhibit
                    .syncDoorCaption(key, false).isEmpty());
            assertFalse(key, ProfileDeepExhibit
                    .syncDoorCaption(key, true)
                    .equals(ProfileDeepExhibit
                            .syncDoorCaption(key, false)));
        }
        assertEquals("Undo last import",
                ProfileDeepExhibit.syncUndoLabel("import", false));
        assertEquals("R\u00FCckg\u00E4ngig: import",
                ProfileDeepExhibit.syncUndoLabel("import", true));
        assertEquals("Cancel",
                ProfileDeepExhibit.syncCancel(false));
        assertEquals("Abbrechen",
                ProfileDeepExhibit.syncCancel(true));
    }

    @Test public void plaqueDrawersSpeakBothLanguages() {
        // Profile14: five drawers leave the accent-label /
        // chevron / English "Show detail" grammar; caption
        // keeps the stored summary whole plus a visible state
        // word, spoken label is one stop in the room language.
        assertEquals("Stored evidence \u00B7 Show",
                ProfileDeepExhibit.drawerCaption(
                        "Stored evidence", false, false));
        assertEquals("Gespeicherte Nachweise \u00B7 Ausblenden",
                ProfileDeepExhibit.drawerCaption(
                        "Gespeicherte Nachweise", true, true));
        assertEquals("Show",
                ProfileDeepExhibit.drawerCaption("", false, false));
        assertEquals("Anzeigen",
                ProfileDeepExhibit.drawerCaption(null, false, true));
        assertEquals("Show: Six domains. Stored evidence",
                ProfileDeepExhibit.drawerSpoken(
                        "Six domains", "Stored evidence", false, false));
        assertEquals("Ausblenden: Sechs Bereiche",
                ProfileDeepExhibit.drawerSpoken(
                        "Sechs Bereiche", "", true, true));
        assertFalse(ProfileDeepExhibit.drawerSpoken(
                "Sechs Bereiche", "Nachweise", false, true)
                .contains("Show detail"));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void plaqueDisclosuresSummariseOwnRecord() {
        // Profile15: four addDisclosure records + earlier
        // cycles leave the shared disclosure / CompactSection
        // chrome; summary is the record's own first line,
        // body paragraphs read whole, empty says so EN+DE.
        assertEquals("Stored evidence line",
                ProfileDeepExhibit.disclosureSummary(
                        "\nStored evidence line\nStage: x", false));
        assertEquals("Nothing stored yet",
                ProfileDeepExhibit.disclosureSummary("", false));
        assertEquals("Noch nichts gespeichert",
                ProfileDeepExhibit.disclosureSummary(null, true));
        // Profile21: summary reads whole at every length,
        // caption wraps -- no 90-char ellipsis cut, the
        // family's last truncation site.
        StringBuilder longLine = new StringBuilder();
        for (int i = 0; i < 30; i++) longLine.append("evidence ");
        String whole = ProfileDeepExhibit.disclosureSummary(
                longLine.toString(), false);
        assertEquals(longLine.toString().trim(), whole);
        assertFalse(whole.contains("\u2026"));
        // Plate caps step down at XL, unchanged at 1.0x.
        assertEquals(30, ProfileDeepExhibit.plateTitleSp(411, false, 1f));
        assertEquals(25, ProfileDeepExhibit.plateTitleSp(411, false, 1.3f));
        assertEquals(21, ProfileDeepExhibit.plateTitleSp(320, false, 1.3f));
        assertEquals(20, ProfileDeepExhibit.plateTitleSp(411, true, 1.3f));
        assertEquals(18, ProfileDeepExhibit.plateTitleSp(320, true, 1.3f));
        assertArrayEquals(
                new String[]{"First\nStage: x", "Second"},
                ProfileDeepExhibit.disclosureParagraphs(
                        "First\nStage: x\n\n  Second  \n\n"));
        assertEquals(0, ProfileDeepExhibit
                .disclosureParagraphs("  ").length);
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile22DoorTitlesStepWithPlate() {
        // 1.0x door sizes unchanged at both widths.
        assertEquals(24, ProfileDeepExhibit.doorTitleSp(24, 411, 1f));
        assertEquals(24, ProfileDeepExhibit.doorTitleSp(24, 320, 1f));
        assertEquals(20, ProfileDeepExhibit.doorTitleSp(20, 411, 1f));
        assertEquals(20, ProfileDeepExhibit.doorTitleSp(20, 320, 1f));
        // XL: 24sp door = sub-plate cap, 20sp row steps;
        // effective size still grows, never over its plate.
        assertEquals(20, ProfileDeepExhibit.doorTitleSp(24, 411, 1.3f));
        assertEquals(18, ProfileDeepExhibit.doorTitleSp(24, 320, 1.3f));
        assertEquals(16, ProfileDeepExhibit.doorTitleSp(20, 320, 1.3f));
        assertEquals(16, ProfileDeepExhibit.doorTitleSp(20, 411, 2f));
        assertTrue(ProfileDeepExhibit.doorTitleSp(24, 320, 1.3f)
                <= ProfileDeepExhibit.plateTitleSp(320, false, 1.3f));
        assertTrue(ProfileDeepExhibit.doorTitleSp(24, 320, 1.3f) * 1.3f
                > 24f);
        assertTrue(ProfileDeepExhibit.doorTitleSp(20, 320, 1.3f) * 1.3f
                > 20f);
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void unavailableRoomSpeaksBothLanguages() {
        // Profile16: one failed room stands as an honest
        // unavailable plaque EN+DE, never the whole-family
        // error card; saved work named untouched.
        assertEquals("This room is unavailable",
                ProfileDeepExhibit.sectionUnavailableTitle(false));
        assertEquals("Dieser Raum ist nicht verf\u00FCgbar",
                ProfileDeepExhibit.sectionUnavailableTitle(true));
        assertTrue(ProfileDeepExhibit
                .sectionUnavailableLine(false)
                .contains("saved work is untouched"));
        assertTrue(ProfileDeepExhibit
                .sectionUnavailableLine(true)
                .contains("unver\u00E4ndert"));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void unavailableRoomSpeaksAsOneStop() {
        // Profile18: fallback plaque is one spoken stop EN+DE.
        assertTrue(ProfileDeepExhibit.unavailableSpoken(false)
                .startsWith("This room is unavailable. "));
        assertTrue(ProfileDeepExhibit.unavailableSpoken(true)
                .startsWith("Dieser Raum ist nicht verf\u00FCgbar. "));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void recordRowsSpeakAsOneStop() {
        // Profile17: proof/licence rows are one TalkBack stop;
        // empty parts drop, DE words pass through untouched.
        assertEquals("Quiz. Pressing. Detail. 1 Jan 2026",
                ProfileDeepExhibit.recordSpoken(
                        "Quiz", "Pressing", "Detail",
                        "1 Jan 2026"));
        assertEquals("UEFA B. Nicht eingetragen",
                ProfileDeepExhibit.recordSpoken(
                        "UEFA B", "Nicht eingetragen", "", null));
        assertEquals("", ProfileDeepExhibit.recordSpoken(
                null, " ", "", ""));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile23LastRoomsStepWithPlate() {
        // Notebook plate now passes fontScale: sub-plate cap
        // steps at XL instead of reading 24sp x 1.3 effective.
        assertEquals(24, ProfileDeepExhibit.plateTitleSp(411, true, 1f));
        assertEquals(20, ProfileDeepExhibit.plateTitleSp(411, true, 1.3f));
        assertEquals(18, ProfileDeepExhibit.plateTitleSp(320, true, 1.3f));
        // Notebook plaque/empty/door + saved-finding titles:
        // 1.0x unchanged, XL stepped, effective still grows.
        assertEquals(15, ProfileDeepExhibit.doorTitleSp(15, 320, 1f));
        assertEquals(12, ProfileDeepExhibit.doorTitleSp(15, 320, 1.3f));
        assertEquals(12, ProfileDeepExhibit.doorTitleSp(15, 411, 2f));
        assertEquals(20, ProfileDeepExhibit.doorTitleSp(20, 0, 1f));
        assertEquals(16, ProfileDeepExhibit.doorTitleSp(20, 0, 1.3f));
        assertTrue(ProfileDeepExhibit.doorTitleSp(15, 320, 1.3f) * 1.3f
                > 15f);
        assertTrue(ProfileDeepExhibit.doorTitleSp(24, 320, 1.3f)
                <= ProfileDeepExhibit.plateTitleSp(320, true, 1.3f));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile24YourFileTitlesStepUnderPlate() {
        // Token-named titles missed by the literal sweep:
        // cover/feature 22sp and standfirst/dek 17sp step
        // at XL, 1.0x unchanged, effective still grows and
        // never reads over the plate above the room.
        assertEquals(22, ProfileDeepExhibit.doorTitleSp(22, 411, 1f));
        assertEquals(18, ProfileDeepExhibit.doorTitleSp(22, 411, 1.3f));
        assertEquals(18, ProfileDeepExhibit.doorTitleSp(22, 320, 1.3f));
        assertEquals(17, ProfileDeepExhibit.doorTitleSp(17, 320, 1f));
        assertEquals(14, ProfileDeepExhibit.doorTitleSp(17, 320, 1.3f));
        assertEquals(18, ProfileDeepExhibit.doorTitleSp(22, 320, 2f));
        assertTrue(ProfileDeepExhibit.doorTitleSp(22, 320, 1.3f) * 1.3f
                > 22f);
        assertTrue(ProfileDeepExhibit.doorTitleSp(22, 320, 1.3f)
                <= ProfileDeepExhibit.plateTitleSp(320, false, 1.3f));
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile25PlaqueEditFamilyWide() {
        // Every Profile field stands under a stepped serif
        // label: 18sp at 1.0x, stepped at XL/320, effective
        // still grows, never over the sub-plate above it,
        // 56dp touch floor, no bare field, gold still zero.
        assertEquals(18, ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP);
        assertEquals(18, ProfileDeepExhibit.doorTitleSp(
                ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP, 411, 1f));
        assertEquals(15, ProfileDeepExhibit.doorTitleSp(
                ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP, 320, 1.3f));
        assertEquals(15, ProfileDeepExhibit.doorTitleSp(
                ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP, 411, 2f));
        assertTrue(ProfileDeepExhibit.doorTitleSp(
                ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP, 320, 1.3f)
                * 1.3f > 18f);
        assertTrue(ProfileDeepExhibit.doorTitleSp(
                ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP, 320, 1.3f)
                <= ProfileDeepExhibit.plateTitleSp(320, true, 1.3f));
        assertEquals(56, ProfileDeepExhibit.PLAQUE_EDIT_MIN_DP);
        assertEquals(0, ProfileDeepExhibit.BARE_EDIT_FIELDS);
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile26QuietGlyphStepsWithDoor() {
        // The pointer never outranks its door: glyph 20sp
        // at 1.0x, stepped 16 at XL/320 and at 2.0x clamp,
        // effective still grows, never over the stepped
        // door title or sub-plate; remove glyph 16 -> 13
        // inside its 48dp stop; held Notebook residue
        // closed in profile28 (0), gold still zero.
        assertEquals(20, ProfileDeepExhibit.QUIET_GLYPH_SP);
        assertEquals(20, ProfileDeepExhibit.glyphSp(1f));
        assertEquals(16, ProfileDeepExhibit.glyphSp(1.3f));
        assertEquals(16, ProfileDeepExhibit.glyphSp(2f));
        assertTrue(ProfileDeepExhibit.glyphSp(1.3f) * 1.3f
                > 20f);
        assertTrue(ProfileDeepExhibit.glyphSp(1.3f)
                <= ProfileDeepExhibit.doorTitleSp(20, 320, 1.3f));
        assertTrue(ProfileDeepExhibit.glyphSp(1.3f)
                < ProfileDeepExhibit.plateTitleSp(320, true, 1.3f));
        assertEquals(16, ProfileDeepExhibit.REMOVE_GLYPH_SP);
        assertEquals(16, ProfileDeepExhibit.removeGlyphSp(1f));
        assertEquals(13, ProfileDeepExhibit.removeGlyphSp(1.3f));
        assertTrue(ProfileDeepExhibit.removeGlyphSp(1.3f)
                * 1.3f > 16f);
        assertEquals(0,
                ProfileDeepExhibit.HELD_NOTEBOOK_FIXED_GLYPHS);
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile27QuietLineStepsUnderDoor() {
        // The footnote never shouts as loud as its door:
        // caption 14 -> 11, record 15 -> 12, body 16 -> 13
        // at XL and at the 2.0x clamp, effective still
        // grows past the 1.0x size, every quiet line stays
        // under the stepped door title and sub-plate, and
        // the held Notebook residue closed in profile28
        // (0 quiet + 0 glyphs), gold still zero.
        assertEquals(14, ProfileDeepExhibit.CAPTION_SP);
        assertEquals(14, ProfileDeepExhibit.captionSp(1f));
        assertEquals(11, ProfileDeepExhibit.captionSp(1.3f));
        assertEquals(11, ProfileDeepExhibit.captionSp(2f));
        assertEquals(15, ProfileDeepExhibit.RECORD_SP);
        assertEquals(15, ProfileDeepExhibit.recordSp(1f));
        assertEquals(12, ProfileDeepExhibit.recordSp(1.3f));
        assertEquals(16, ProfileDeepExhibit.BODY_SP);
        assertEquals(16, ProfileDeepExhibit.bodySp(1f));
        assertEquals(13, ProfileDeepExhibit.bodySp(1.3f));
        assertEquals(13, ProfileDeepExhibit.bodySp(2f));
        assertTrue(ProfileDeepExhibit.captionSp(1.3f) * 1.3f
                > 14f);
        assertTrue(ProfileDeepExhibit.recordSp(1.3f) * 1.3f
                > 15f);
        assertTrue(ProfileDeepExhibit.bodySp(1.3f) * 1.3f
                > 16f);
        assertTrue(ProfileDeepExhibit.bodySp(1.3f)
                < ProfileDeepExhibit.doorTitleSp(20, 320, 1.3f));
        assertTrue(ProfileDeepExhibit.captionSp(1.3f)
                < ProfileDeepExhibit.bodySp(1.3f));
        assertTrue(ProfileDeepExhibit.recordSp(1.3f)
                < ProfileDeepExhibit.plateTitleSp(320, true, 1.3f));
        assertEquals(0,
                ProfileDeepExhibit.HELD_NOTEBOOK_FIXED_QUIET);
        assertEquals(0,
                ProfileDeepExhibit.HELD_NOTEBOOK_FIXED_GLYPHS);
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }

    @Test public void profile28NotebookJoinsTheStep() {
        // Last room, same hierarchy: Notebook plate numeral
        // record 15 -> 12, captions/state/scope/kicker/row
        // numeral 14 -> 11, empty/excerpt body 16 -> 13,
        // plaque arrow/fold glyph 20 -> 16 at XL and at
        // the 2.0x clamp; effective sizes still grow past
        // 1.0x, quiet lines stay under their stepped door
        // title, glyph never over it, and no fixed text
        // size remains family-wide (0 + 0), gold zero.
        assertEquals(12, ProfileDeepExhibit.recordSp(1.3f));
        assertEquals(11, ProfileDeepExhibit.captionSp(1.3f));
        assertEquals(13, ProfileDeepExhibit.bodySp(1.3f));
        assertEquals(16, ProfileDeepExhibit.glyphSp(1.3f));
        assertEquals(16, ProfileDeepExhibit.glyphSp(2f));
        assertTrue(ProfileDeepExhibit.recordSp(1.3f) * 1.3f
                > 15f);
        assertTrue(ProfileDeepExhibit.captionSp(1.3f) * 1.3f
                > 14f);
        assertTrue(ProfileDeepExhibit.bodySp(1.3f) * 1.3f
                > 16f);
        assertTrue(ProfileDeepExhibit.glyphSp(1.3f) * 1.3f
                > 20f);
        assertTrue(ProfileDeepExhibit.bodySp(1.3f)
                < ProfileDeepExhibit.doorTitleSp(20, 320, 1.3f));
        assertTrue(ProfileDeepExhibit.glyphSp(1.3f)
                <= ProfileDeepExhibit.doorTitleSp(20, 320, 1.3f));
        assertEquals(0,
                ProfileDeepExhibit.HELD_NOTEBOOK_FIXED_QUIET);
        assertEquals(0,
                ProfileDeepExhibit.HELD_NOTEBOOK_FIXED_GLYPHS);
        assertEquals(0, ProfileDeepExhibit.GOLD_BELOW_FIRST_ROOM);
    }
}
