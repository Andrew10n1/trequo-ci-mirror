package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Coach K whole-family exhibit redesign (2026-12-30): framed artwork,
 * plaque question/rows, counter clear of shell chrome, German hero
 * text for all five usable scenarios, numbered plaque index.
 * Pure geometry/copy pins; frames judged same train it lands.
 */
public class CoachKExhibitRedesignTest {

    @Test
    public void roomGeometryKeepsCounterClearOfShellChrome() {
        assertTrue("shell reserve covers search+TQ", MockCoach.SHELL_RESERVE_DP >= 96);
        assertTrue("framed artwork cap, not poster", MockCoach.FRAME_H_DP <= 300);
        assertTrue("mat inside frame", MockCoach.MAT_DP >= 8);
        assertTrue("plaque row touch floor", MockCoach.PLAQUE_ROW_DP >= 64);
        assertTrue("ask row touch floor", MockCoach.ASK_ROW_DP >= 64);
    }

    @Test
    public void roomGeometryWholeAboveDockCoachk2() {
        // Tall room 411x823 (891 - dock): framed work sized from
        // the room with the verdict/defend block reserved whole
        // (coachk3), choices + ask whole above dock.
        assertEquals(121, CoachKExhibitGeometry.frameHeightDp(823, 411, 1f));
        assertTrue("choices whole 411",
                CoachKExhibitGeometry.choicesBottomDp(823, 411, 1f) <= 823);
        assertTrue("ask whole 411",
                CoachKExhibitGeometry.askBottomDp(823, 411, 1f) <= 823);
        // Coachk25: at 411 XL the frame holds its floor and
        // choices stay whole; the ask row is the scroll cue.
        assertEquals(CoachKExhibitGeometry.FRAME_MIN_DP,
                CoachKExhibitGeometry.frameHeightDp(823, 411, 1.3f));
        assertTrue("choices whole 411 XL1.3",
                CoachKExhibitGeometry.choicesBottomDp(823, 411, 1.3f) <= 823);
        // Short room 320x572 (640 - dock): frame floor, A-C whole.
        assertEquals(CoachKExhibitGeometry.FRAME_MIN_DP,
                CoachKExhibitGeometry.frameHeightDp(572, 320, 1f));
        assertTrue("choices whole 320",
                CoachKExhibitGeometry.choicesBottomDp(572, 320, 1f) <= 572);
        // 320-XL: choice A whole above dock (was dock-sliced),
        // question autosize cap shrinks, row floor grows.
        assertTrue("choice A whole 320XL",
                CoachKExhibitGeometry.choiceABottomDp(572, 320, 2f) <= 572);
        assertEquals(34, CoachKExhibitGeometry.questionSp(411, 1f));
        assertEquals(28, CoachKExhibitGeometry.questionSp(320, 1f));
        assertEquals(26, CoachKExhibitGeometry.questionSp(320, 2f));
        assertTrue("row floor XL",
                CoachKExhibitGeometry.plaqueRowDp(2f)
                        > CoachKExhibitGeometry.plaqueRowDp(1f));
        assertTrue("duotone", CoachKExhibitGeometry.ART_DESAT >= 0.8f);
        assertEquals(CoachKExhibitGeometry.ART_DESAT, MockCoach.PHOTO_DESAT, 0f);
    }

    @Test
    public void verdictBlockReservedSoSelectionMovesNothingCoachk3() {
        // Reserved block = 3 verdict lines + defend row, at every
        // font scale; the frame, not the choices, absorbs XL.
        assertEquals(139, CoachKExhibitGeometry.feedbackBlockDp(1f));
        assertEquals(CoachKExhibitGeometry.FEEDBACK_DP,
                CoachKExhibitGeometry.feedbackBlockDp(1f));
        assertTrue("block grows XL",
                CoachKExhibitGeometry.feedbackBlockDp(2f)
                        > CoachKExhibitGeometry.feedbackBlockDp(1f));
        assertEquals(64, CoachKExhibitGeometry.DEFEND_DP);
        assertEquals(3, CoachKExhibitGeometry.FEEDBACK_LINES);
        // Ask whole at 411 1.0x, choices whole at 411 XL
        // and 320 with the honest reserve; choice A whole
        // at 320-XL.
        assertTrue("ask whole 411 coachk3",
                CoachKExhibitGeometry.askBottomDp(823, 411, 1f) <= 823);
        assertTrue("choices whole 411 XL1.3 coachk3",
                CoachKExhibitGeometry.choicesBottomDp(823, 411, 1.3f) <= 823);
        assertTrue("choices whole 320 coachk3",
                CoachKExhibitGeometry.choicesBottomDp(572, 320, 1f) <= 572);
        assertTrue("choice A whole 320XL coachk3",
                CoachKExhibitGeometry.choiceABottomDp(572, 320, 2f) <= 572);
        // Frame stays a work, never a strip, at the tall room.
        assertTrue("frame is a work",
                CoachKExhibitGeometry.frameHeightDp(823, 411, 1f)
                        >= CoachKExhibitGeometry.FRAME_MIN_DP);
    }

    @Test
    public void germanHeroTextCoversAllFiveUsableScenarios() {
        String[][] shown = {
                {"final-cold", "outside-cutback", "inside-pass", "inside-shot"},
                {"build-cold-2", "wide-winger", "long-pin", "short-pivot"},
                {"trans-cold-2", "drive-pass", "drive-carry", "secure-side"},
                {"read-guided", "cutback-week", "split", "cross-week"},
                {"read-cold", "recreate-b", "recreate-a", "both-equal"},
        };
        for (String[] scenario : shown) {
            for (String field : new String[]{"theme", "question"}) {
                String de = MockCoach.germanText(scenario[0], field, "EN-FALLBACK");
                assertFalse(scenario[0] + " " + field + " German", "EN-FALLBACK".equals(de));
                assertFalse(de.trim().isEmpty());
            }
            for (int i = 1; i < scenario.length; i++) {
                for (String kind : new String[]{"opt:", "why:", "cost:"}) {
                    String de = MockCoach.germanText(scenario[0], kind + scenario[i], "EN-FALLBACK");
                    assertFalse(scenario[0] + " " + kind + scenario[i],
                            "EN-FALLBACK".equals(de));
                    assertFalse(de.trim().isEmpty());
                }
            }
        }
        assertEquals("unknown scenario degrades to fallback, never blank",
                "EN", MockCoach.germanText("nope", "question", "EN"));
    }

    @Test
    public void vivaHeadlineIsGermanAndTwoLinesCoachk4() {
        assertEquals("Defend the decision.\nOut loud.",
                CoachKVivaScreen.vivaHeadline(false));
        assertEquals("Verteidige die Entscheidung.\nLaut.",
                CoachKVivaScreen.vivaHeadline(true));
    }

    @Test
    public void challengeCommitAndOfflineLabelCoachk5() {
        assertEquals("I used it today", UpgradePanels.challengeCommitLabel(false));
        assertEquals("Heute genutzt", UpgradePanels.challengeCommitLabel(true));
        // Regression: coachk4 offlineLabel recursed into itself;
        // EN must be the engine constant, DE its translation.
        assertEquals(CoachKViva.OFFLINE_LABEL,
                CoachKVivaScreen.offlineLabelText(false));
        assertTrue(CoachKVivaScreen.offlineLabelText(true)
                .contains("nicht verf\u00fcgbar"));
        assertFalse(CoachKVivaScreen.offlineLabelText(true)
                .contains("not available"));
    }

    @Test
    public void replyAiLabelCoachk6() {
        // EN is the safeguards constant verbatim; DE translation,
        // never the EN label in the DE frame.
        assertEquals(CoachSafeguards.AI_LABEL,
                CoachKScreen.aiLabelText(false));
        assertTrue(CoachKScreen.aiLabelText(true).contains("ungepr\u00fcft"));
        assertFalse(CoachKScreen.aiLabelText(true).contains("unverified"));
    }

    @Test
    public void vivaUnavailableStateCoachk7() {
        assertEquals("Coach K returned no question. ",
                CoachKVivaScreen.noQuestionText(false));
        assertTrue(CoachKVivaScreen.noQuestionText(true).contains("keine Frage"));
        assertFalse(CoachKVivaScreen.noQuestionText(true).contains("returned"));
    }

    @Test
    public void vivaVerdictAndRubricTotalCoachk8() {
        // Verdict/total lines EN+DE; weakest named by label,
        // never the raw engine id in either frame.
        assertTrue(CoachKVivaScreen.verdictLine(false, 63, 4)
                .contains("63%"));
        assertTrue(CoachKVivaScreen.verdictLine(true, 63, 4)
                .contains("Deterministische Rubrik"));
        assertFalse(CoachKVivaScreen.verdictLine(true, 63, 4)
                .contains("Deterministic rubric"));
        assertTrue(CoachKVivaScreen.rubricTotalLine(false, 5, 8,
                CoachKViva.Element.EVIDENCE.label).contains("5/8"));
        assertTrue(CoachKVivaScreen.rubricTotalLine(true, 5, 8,
                CoachKViva.Element.EVIDENCE.label).contains("Zug gesamt"));
        assertFalse(CoachKVivaScreen.rubricTotalLine(true, 5, 8,
                CoachKViva.Element.EVIDENCE.label).contains("Turn total"));
    }

    @Test
    public void openGalleryStateLineCoachk9() {
        // State in words EN+DE, ready and not set up; the next
        // room is named and nothing is folded in either frame.
        assertTrue(CoachKScreen.stateLine(false, true)
                .contains("Coach K is set up"));
        assertTrue(CoachKScreen.stateLine(false, true)
                .contains("room 01"));
        assertTrue(CoachKScreen.stateLine(false, false)
                .contains("not set up"));
        assertTrue(CoachKScreen.stateLine(false, false)
                .contains("room 04"));
        assertTrue(CoachKScreen.stateLine(true, true)
                .contains("ist eingerichtet"));
        assertTrue(CoachKScreen.stateLine(true, false)
                .contains("noch nicht eingerichtet"));
        assertFalse(CoachKScreen.stateLine(true, false)
                .contains("not set up"));
        assertTrue(CoachKScreen.stateLine(true, true)
                .contains("Raum 01"));
    }

    @Test
    public void galleryPlanRoomOfLineCoachk10() {
        // Place in the gallery in words EN+DE, every room.
        for (int n = 1; n <= 5; n++) {
            assertEquals("Room 0" + n + " of 05",
                    CoachKScreen.roomOfLine(false, n));
            assertEquals("Raum 0" + n + " von 05",
                    CoachKScreen.roomOfLine(true, n));
        }
        assertFalse(CoachKScreen.roomOfLine(true, 1).contains("Room"));
    }

    @Test
    public void thresholdFootLoopCopyCoachk11() {
        // End-of-room in words EN+DE for every room; room 05
        // closes the gallery; plan row never leaks EN in DE.
        for (int n = 1; n < 5; n++) {
            assertEquals("End of room 0" + n + ".",
                    CoachKScreen.footLine(false, n));
            assertEquals("Ende von Raum 0" + n + ".",
                    CoachKScreen.footLine(true, n));
        }
        assertEquals("End of the gallery.",
                CoachKScreen.footLine(false, 5));
        assertEquals("Ende der Galerie.",
                CoachKScreen.footLine(true, 5));
        assertTrue(CoachKScreen.planLine(false)
                .contains("gallery plan"));
        assertTrue(CoachKScreen.planLine(true)
                .contains("Galerieplan"));
        assertFalse(CoachKScreen.planLine(true)
                .contains("Back to"));
        assertFalse(CoachKScreen.footLine(true, 1)
                .contains("End of"));
    }

    @Test
    public void roomProgrammeOneHeadlineCoachk12() {
        // Programme in words EN+DE for every room, no EN leak
        // in DE; the one interior head size sits below the
        // room headline (38) so no exhibit outranks its room.
        for (int n = 1; n <= 5; n++) {
            // Coachk14: programme is wall text, no repeated
            // prefix in either language.
            assertFalse(CoachKScreen.programmeLine(false, n)
                    .startsWith("On this wall:"));
            assertFalse(CoachKScreen.programmeLine(true, n)
                    .startsWith("An dieser Wand:"));
            assertFalse(CoachKScreen.programmeLine(true, n)
                    .contains("On this wall"));
            assertTrue(CoachKScreen.programmeLine(false, n)
                    .length() > 30);
        }
        assertTrue(CoachKScreen.programmeLine(false, 1)
                .contains("the thread"));
        assertTrue(CoachKScreen.programmeLine(true, 3)
                .contains("Belegtafel"));
        assertTrue(CoachKScreen.EXHIBIT_HEAD_SP < 32);
        assertEquals(22, CoachKScreen.EXHIBIT_HEAD_SP);
    }

    @Test
    public void captionNotRepetitionDisclosureCoachk13() {
        // Rooms 03/04 captions differ from their room titles
        // EN+DE; disclosure partitions the same facts into
        // always / sharing-only / never with no EN leak in DE.
        assertEquals("Your words, kept verbatim.",
                CoachKScreen.exhibitCaption(false, 3));
        assertEquals("Your endpoint. Your choice.",
                CoachKScreen.exhibitCaption(false, 4));
        assertFalse(CoachKScreen.exhibitCaption(false, 3)
                .contains("remembers"));
        assertFalse(CoachKScreen.exhibitCaption(false, 4)
                .contains("Set up"));
        assertTrue(CoachKScreen.exhibitCaption(true, 3)
                .contains("wortw\u00f6rtlich"));
        assertTrue(CoachKScreen.exhibitCaption(true, 4)
                .contains("Endpunkt"));
        assertFalse(CoachKScreen.exhibitCaption(true, 3)
                .contains("Your"));
        for (int part = 0; part <= 4; part++) {
            assertTrue("disclosure EN " + part,
                    CoachKScreen.disclosureLine(false, part)
                            .length() > 20);
            assertTrue("disclosure DE " + part,
                    CoachKScreen.disclosureLine(true, part)
                            .length() > 20);
        }
        assertTrue(CoachKScreen.disclosureLine(false, 1)
                .contains("open lesson"));
        assertTrue(CoachKScreen.disclosureLine(false, 2)
                .contains("300 characters"));
        assertTrue(CoachKScreen.disclosureLine(false, 3)
                .contains("Welfare"));
        assertTrue(CoachKScreen.disclosureLine(true, 3)
                .contains("Welfare-Daten"));
        assertFalse(CoachKScreen.disclosureLine(true, 1)
                .contains("Counts"));
        assertFalse(CoachKScreen.disclosureLine(true, 4)
                .contains("What you type"));
        assertTrue(CoachKScreen.programmeLine(false, 5)
                .contains("session builder"));
        assertTrue(CoachKScreen.programmeLine(true, 5)
                .contains("Sitzungsbauer"));
    }

    @Test
    public void entranceOneNumberOneGoldCoachk14() {
        // Threshold title carries words only EN+DE for every
        // room; the numeral is the one number. Unnumbered
        // titles pass through untouched.
        for (int n = 1; n <= 5; n++) {
            for (boolean german : new boolean[]{false, true}) {
                String stripped = CoachKScreen.roomTitleLine(
                        MockCoach.sectionTitle(n, german));
                assertFalse("title number " + n + " " + german,
                        stripped.startsWith("0" + n));
                assertTrue("title words " + n + " " + german,
                        stripped.length() > 5);
            }
        }
        assertEquals("Work through this moment",
                CoachKScreen.roomTitleLine(
                        "01  Work through this moment"));
        assertEquals("Plain title",
                CoachKScreen.roomTitleLine("Plain title"));
        // Entrance plan label EN+DE, no EN leak in DE.
        assertEquals("Gallery plan",
                CoachKScreen.galleryPlanLabel(false));
        assertEquals("Galerieplan",
                CoachKScreen.galleryPlanLabel(true));
        assertFalse(CoachKScreen.galleryPlanLabel(true)
                .contains("Gallery"));
        // Programme wall text still names each wall's work.
        assertTrue(CoachKScreen.programmeLine(false, 1)
                .contains("the thread"));
        assertTrue(CoachKScreen.programmeLine(true, 4)
                .contains("Endpunkt"));
        assertFalse(CoachKScreen.programmeLine(true, 1)
                .contains("The moment"));
    }

    @Test
    public void threeVoicesHungEntriesCoachk15() {
        // Three voices: stage below exhibit below threshold,
        // never a stage rivalling its exhibit caption.
        assertEquals(17, CoachKScreen.STAGE_HEAD_SP);
        assertTrue(CoachKScreen.STAGE_HEAD_SP
                < CoachKScreen.EXHIBIT_HEAD_SP);
        assertTrue(CoachKScreen.EXHIBIT_HEAD_SP < 38);
        // Figure hangs as a captioned exhibit EN+DE, no EN
        // leak in DE; caption names title and kind; legend
        // is one line naming both sides in both languages.
        assertEquals("The moment.",
                CoachKScreen.figureHeadLine(false));
        assertEquals("Der Moment.",
                CoachKScreen.figureHeadLine(true));
        assertFalse(CoachKScreen.figureHeadLine(true)
                .contains("The"));
        assertEquals("Pressing trap \u00b7 Decision",
                CoachKScreen.figureCaptionLine(
                        "Pressing trap", "Decision"));
        assertTrue(CoachKScreen.figureLegendLine(false)
                .contains("Your team"));
        assertTrue(CoachKScreen.figureLegendLine(false)
                .contains("Opponent"));
        assertTrue(CoachKScreen.figureLegendLine(true)
                .contains("Dein Team"));
        assertTrue(CoachKScreen.figureLegendLine(true)
                .contains("Gegner"));
        assertFalse(CoachKScreen.figureLegendLine(true)
                .contains("Your"));
    }

    @Test
    public void oneReadingVoiceOneMeasureCoachk16() {
        // Reading voice above wall text, below the stage
        // voice's rival range: passage = BODY+4 exactly,
        // one measure/entry/floor for the whole gallery.
        assertEquals(TrequoTheme.TEXT_BODY + 4,
                CoachKScreen.PASSAGE_SP);
        assertTrue(CoachKScreen.PASSAGE_SP
                > TrequoTheme.TEXT_BODY);
        assertEquals(24, CoachKScreen.WALL_SIDE_DP);
        assertEquals(14, CoachKScreen.ROW_INSET_DP);
        assertEquals(16, CoachKScreen.ENTRY_TOP_DP);
        assertEquals(64, CoachKScreen.TOUCH_FLOOR_DP);
        // Warning ink only for a problem, never when ready.
        assertFalse(CoachKScreen.statusIsWarning(true));
        assertTrue(CoachKScreen.statusIsWarning(false));
        // Challenge row words EN+DE, set up and not, no EN
        // leak in DE; the row's label is its TalkBack name.
        assertTrue(CoachKScreen.challengeLabel(false, true)
                .contains("Challenge me"));
        assertTrue(CoachKScreen.challengeLabel(true, true)
                .contains("Fordere mich heraus"));
        assertFalse(CoachKScreen.challengeLabel(true, true)
                .contains("Challenge"));
        assertTrue(CoachKScreen.challengeLabel(false, false)
                .contains("not set up"));
        assertTrue(CoachKScreen.challengeLabel(true, false)
                .contains("nicht eingerichtet"));
        assertFalse(CoachKScreen.challengeLabel(true, false)
                .contains("not set up"));
    }

    @Test
    public void noSmallPrintFocusLandsCoachk17() {
        // No small print: wall words at wall size, above the
        // label voice, below the passage voice.
        assertEquals(TrequoTheme.TEXT_BODY,
                CoachKScreen.WALL_SP);
        assertTrue(CoachKScreen.WALL_SP
                < CoachKScreen.PASSAGE_SP);
        // Long jump cuts, short hop glides, either direction;
        // a zero viewport never cuts.
        assertTrue(CoachKScreen.scrollIsJump(2001, 1000));
        assertTrue(CoachKScreen.scrollIsJump(-2001, 1000));
        assertFalse(CoachKScreen.scrollIsJump(2000, 1000));
        assertFalse(CoachKScreen.scrollIsJump(500, 1000));
        assertFalse(CoachKScreen.scrollIsJump(5000, 0));
        // Warning ink still means a problem only, EN+DE
        // challenge words unchanged by the voice change.
        assertFalse(CoachKScreen.statusIsWarning(true));
        assertTrue(CoachKScreen.challengeLabel(true, false)
                .contains("nicht eingerichtet"));
        assertFalse(CoachKScreen.challengeLabel(true, false)
                .contains("not set up"));
    }

    @Test
    public void oneBreathingRhythmCoachk18() {
        // Air says rank: room > exhibit > stage > entry >
        // row > item > label, strict descent on the 4dp
        // grid, no ad-hoc literal between ranks.
        assertEquals(36, CoachKScreen.ROOM_AIR_DP);
        assertEquals(28, CoachKScreen.EXHIBIT_AIR_DP);
        assertEquals(24, CoachKScreen.STAGE_AIR_DP);
        assertTrue(CoachKScreen.ROOM_AIR_DP
                > CoachKScreen.EXHIBIT_AIR_DP);
        assertTrue(CoachKScreen.EXHIBIT_AIR_DP
                > CoachKScreen.STAGE_AIR_DP);
        assertTrue(CoachKScreen.STAGE_AIR_DP
                > CoachKScreen.ENTRY_TOP_DP);
        assertTrue(CoachKScreen.ENTRY_TOP_DP
                > CoachKScreen.ROW_AIR_DP);
        assertTrue(CoachKScreen.ROW_AIR_DP
                > CoachKScreen.ITEM_GAP_DP);
        assertTrue(CoachKScreen.ITEM_GAP_DP
                > CoachKScreen.LABEL_GAP_DP);
        for (int dp : new int[] {CoachKScreen.ROOM_AIR_DP,
                CoachKScreen.ROOM_FOOT_DP,
                CoachKScreen.EXHIBIT_AIR_DP,
                CoachKScreen.EXHIBIT_GAP_DP,
                CoachKScreen.STAGE_AIR_DP,
                CoachKScreen.STAGE_GAP_DP,
                CoachKScreen.ROW_AIR_DP,
                CoachKScreen.ITEM_GAP_DP,
                CoachKScreen.LABEL_GAP_DP,
                CoachKScreen.BLOCK_TOP_DP,
                CoachKScreen.BLOCK_FOOT_DP}) {
            assertEquals(0, dp % 4);
        }
        // Two leadings: reading breathes wider than wall.
        assertEquals(1.45f, CoachKScreen.READING_LEADING, 0.001f);
        assertEquals(1.35f, CoachKScreen.WALL_LEADING, 0.001f);
        assertTrue(CoachKScreen.READING_LEADING
                > CoachKScreen.WALL_LEADING);
        // Words unchanged by the rhythm change, EN+DE.
        assertTrue(CoachKScreen.challengeLabel(true, false)
                .contains("nicht eingerichtet"));
        assertFalse(CoachKScreen.challengeLabel(true, false)
                .contains("not set up"));
    }

    @Test
    public void firstWallStatePlaqueRevealCoachk19() {
        // Entrance wall <=25 words whole, EN+DE, ready or
        // not; index one word per room, no EN leak in DE.
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue("entrance words " + german + ready,
                        CoachKScreen.entranceWords(german, ready)
                                <= 25);
        assertEquals("Ask", CoachKScreen.indexLabel(false, 1));
        assertEquals("Set up", CoachKScreen.indexLabel(false, 4));
        assertEquals("Fragen", CoachKScreen.indexLabel(true, 1));
        assertFalse(CoachKScreen.indexLabel(true, 3)
                .contains("Memory"));
        // Offline plaque says nothing sent, EN+DE; live is
        // gated wording, never a fake reply promise.
        assertTrue(CoachKScreen.tutorStateLabel(false, false)
                .contains("nothing sent"));
        assertTrue(CoachKScreen.tutorStateLabel(true, false)
                .contains("nichts wird gesendet"));
        assertFalse(CoachKScreen.tutorStateLabel(true, false)
                .contains("nothing"));
        assertEquals("Live tutor",
                CoachKScreen.tutorStateLabel(false, true));
        // Reveal poses move and rest: legible start, small
        // rise, reduced motion rests at once.
        assertTrue(CoachKScreen.REVEAL_FROM_ALPHA > 0f
                && CoachKScreen.REVEAL_FROM_ALPHA < 1f);
        assertEquals(8, CoachKScreen.REVEAL_RISE_DP);
        assertEquals(180L, CoachKScreen.revealSettleMs(false));
        assertEquals(0L, CoachKScreen.revealSettleMs(true));
        // Short state lines keep the next room named.
        assertTrue(CoachKScreen.stateLine(false, false)
                .contains("room 04"));
        assertTrue(CoachKScreen.stateLine(true, false)
                .contains("Raum 04"));
    }

    @Test
    public void decisionIsTheExhibitCoachk20() {
        // Hero chrome is a caption; counter is a numeral.
        assertEquals("1 / 5", MockCoach.heroCounter(0, 5));
        assertEquals("0 / 0", MockCoach.heroCounter(0, 0));
        assertTrue(CoachKScreen.wordCount(
                MockCoach.heroChrome(false)) <= 6);
        assertTrue(CoachKScreen.wordCount(
                MockCoach.heroChrome(true)) <= 6);
        // Every programme <=8 words EN+DE, keywords kept.
        for (int n = 1; n <= 5; n++)
            for (boolean german : new boolean[]{false, true})
                assertTrue("programme " + n + german,
                        CoachKScreen.wordCount(
                                CoachKScreen.programmeLine(german, n)) <= 8);
        assertTrue(CoachKScreen.programmeLine(false, 1)
                .contains("the thread"));
        assertTrue(CoachKScreen.programmeLine(true, 3)
                .contains("Belegtafel"));
        assertTrue(CoachKScreen.programmeLine(true, 5)
                .contains("Sitzungsbauer"));
        // Viva entrance honest, short, no EN leak in DE;
        // offline still says nothing is a Coach K reply.
        assertTrue(CoachKScreen.wordCount(
                CoachKVivaScreen.vivaEntranceLine(false)) <= 12);
        assertTrue(CoachKScreen.wordCount(
                CoachKVivaScreen.vivaEntranceLine(true)) <= 12);
        assertTrue(CoachKVivaScreen.vivaEntranceLine(true)
                .contains("keine Lizenzpr\u00fcfung"));
        assertFalse(CoachKVivaScreen.vivaEntranceLine(true)
                .contains("Preparation"));
        assertTrue(CoachKScreen.tutorStateLabel(true, false)
                .contains("nichts wird gesendet"));
        // Entrance wall still <=25 words whole.
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen.entranceWords(german, ready) <= 25);
    }

    @Test
    public void everyHeadStepsEveryRevealRisesCoachk21() {
        // 1.0x unchanged at every width.
        for (int base : new int[]{44, 40, 38, 28, 22, 17, 16, 14, 12}) {
            assertEquals(base, CoachKExhibitGeometry.steppedSp(base, 411, 1f));
            assertEquals(base, CoachKExhibitGeometry.steppedSp(base, 320, 1f));
        }
        // XL caps: hierarchy holds, DE titles under numeral.
        assertEquals(34, CoachKExhibitGeometry.steppedSp(44, 411, 1.3f));
        assertEquals(32, CoachKExhibitGeometry.steppedSp(44, 320, 1.3f));
        assertEquals(31, CoachKExhibitGeometry.steppedSp(38, 411, 1.3f));
        assertEquals(29, CoachKExhibitGeometry.steppedSp(38, 320, 1.3f));
        assertEquals(31, CoachKExhibitGeometry.steppedSp(40, 411, 1.3f));
        assertEquals(24, CoachKExhibitGeometry.steppedSp(28, 411, 1.3f));
        assertEquals(19, CoachKExhibitGeometry.steppedSp(22, 411, 1.3f));
        assertEquals(15, CoachKExhibitGeometry.steppedSp(17, 411, 1.3f));
        assertEquals(14, CoachKExhibitGeometry.steppedSp(16, 320, 1.3f));
        assertEquals(11, CoachKExhibitGeometry.steppedSp(12, 320, 1.3f));
        // Effective size still grows at XL; 2.0x clamps to cap.
        assertTrue(CoachKExhibitGeometry.steppedSp(38, 411, 1.3f) * 1.3f > 38);
        assertEquals(CoachKExhibitGeometry.steppedSp(38, 320, 1.3f),
                CoachKExhibitGeometry.steppedSp(38, 320, 2f));
        assertTrue(CoachKExhibitGeometry.steppedSp(44, 320, 1.3f)
                > CoachKExhibitGeometry.steppedSp(38, 320, 1.3f));
        // Empty hero hangs a programme, never a void; DE whole.
        assertEquals("Ask Coach K below.", MockCoach.emptyProgramme(false));
        assertEquals("Frage Coach K unten.", MockCoach.emptyProgramme(true));
        assertTrue(CoachKScreen.wordCount(MockCoach.emptyProgramme(true)) <= 4);
        // One reveal grammar family-wide.
        assertEquals(180L, CoachKScreen.revealSettleMs(false));
        assertEquals(0L, CoachKScreen.revealSettleMs(true));
    }

    @Test
    public void everyWordWholeStateHonestCoachk22() {
        // Longest DE copy the hero can show: answer 99
        // chars, verdict 185 + joiners, question 72.
        // Coachk26 measure: inset 100 (wall+row+index),
        // wall leading reserved per line.
        assertEquals(3, CoachKExhibitGeometry.wholeLines(
                99, 411, 16, 1f,
                CoachKExhibitGeometry.OPTION_INSET_DP));
        assertEquals(4, CoachKExhibitGeometry.wholeLines(
                99, 320, 16, 1f,
                CoachKExhibitGeometry.OPTION_INSET_DP));
        assertEquals(89, CoachKExhibitGeometry.optionRowDp(
                99, 411, 1f));
        assertEquals(110, CoachKExhibitGeometry.optionRowDp(
                99, 320, 1f));
        assertTrue(CoachKExhibitGeometry.optionRowDp(99, 320, 1f)
                > CoachKExhibitGeometry.plaqueRowDp(1f));
        // Coachk26: verdict at reading leading, every
        // line reserved whole.
        assertEquals(116, CoachKExhibitGeometry
                .wholeFeedbackTextDp(225, 411, 1f));
        assertEquals(156, CoachKExhibitGeometry
                .wholeFeedbackTextDp(225, 320, 1f));
        assertTrue(CoachKExhibitGeometry
                .wholeFeedbackTextDp(225, 320, 1f)
                > CoachKExhibitGeometry.feedbackTextDp(1f));
        // Legacy reserve, coachk25 hand and coachk26
        // reading leading paid by the frame.
        assertEquals(121, CoachKExhibitGeometry
                .frameHeightDp(823, 411, 1f));
        // Whole DE copy: frame gives height back (floor
        // 104 held at 411 and 320), choice A whole above the dock
        // at 411 and 320 1.0x; at 320-XL the whole answer
        // is the scroll cue, never an ellipsis.
        assertEquals(104, CoachKExhibitGeometry.frameHeightDp(
                823, 411, 1f, 14, 72, 236, 116));
        assertEquals(104, CoachKExhibitGeometry.frameHeightDp(
                572, 320, 1f, 14, 72, 276, 156));
        assertTrue(CoachKExhibitGeometry.choiceABottomDp(
                823, 411, 1f, 14, 72, 236, 116, 89) <= 823);
        assertTrue(CoachKExhibitGeometry.choiceABottomDp(
                572, 320, 1f, 14, 72, 276, 156, 110) <= 572);
        // Question autosize floor steps with font scale.
        assertEquals(20, CoachKExhibitGeometry.questionFloorSp(1f));
        assertEquals(15, CoachKExhibitGeometry.questionFloorSp(1.3f));
        assertEquals(12, CoachKExhibitGeometry.questionFloorSp(2f));
        // Ask row says where it goes, EN+DE, <=4 words.
        assertEquals("Ask Coach K", MockCoach.askBarLabel(false, true));
        assertEquals("Set up Coach K", MockCoach.askBarLabel(false, false));
        assertEquals("Coach K fragen", MockCoach.askBarLabel(true, true));
        assertEquals("Coach K einrichten", MockCoach.askBarLabel(true, false));
        // Viva source honesty: deterministic is not offline
        // when set up; offline only when not set up; AI
        // keeps its label in both languages.
        assertTrue(CoachKVivaScreen.questionSourceLine(
                false, false, true).contains("Coach K is set up"));
        assertTrue(CoachKVivaScreen.questionSourceLine(
                true, false, true).contains("eingerichtet"));
        assertEquals(CoachKVivaScreen.offlineLabelText(false),
                CoachKVivaScreen.questionSourceLine(false, false, false));
        assertEquals(CoachKVivaScreen.offlineLabelText(true),
                CoachKVivaScreen.questionSourceLine(true, false, false));
        assertTrue(CoachKVivaScreen.questionSourceLine(
                false, true, true).contains("AI"));
        assertTrue(CoachKVivaScreen.questionSourceLine(
                true, true, false).contains("KI"));
        // Entrance budget and gold grammar untouched.
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen.entranceWords(german, ready) <= 25);
    }

    @Test
    public void everyStateSpeaksCoachk23() {
        // Empty programme follows the ask row's truth.
        assertEquals("Ask Coach K below.",
                MockCoach.emptyProgramme(false, true));
        assertEquals("Set up Coach K below.",
                MockCoach.emptyProgramme(false, false));
        assertEquals("Frage Coach K unten.",
                MockCoach.emptyProgramme(true, true));
        assertEquals("Coach K unten einrichten.",
                MockCoach.emptyProgramme(true, false));
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen.wordCount(
                        MockCoach.emptyProgramme(german, ready)) <= 5);
        // Counter is an action only with a next situation;
        // its caption never promises one at one or none.
        assertTrue(MockCoach.counterIsAction(5));
        assertTrue(!MockCoach.counterIsAction(1));
        assertTrue(!MockCoach.counterIsAction(0));
        assertEquals("Question 1 of 1.",
                MockCoach.counterDescription(false, 0, 1));
        assertEquals("Frage 1 von 1.",
                MockCoach.counterDescription(true, 0, 1));
        assertEquals("No situation loaded.",
                MockCoach.counterDescription(false, 0, 0));
        assertEquals("Keine Situation geladen.",
                MockCoach.counterDescription(true, 0, 0));
        // Viva endpoint state as provable in that room:
        // ready / saved-unproven / none-or-invalid.
        assertEquals(2, CoachKVivaScreen.endpointKind(
                "https://example.invalid/api/tutor"));
        assertEquals(1, CoachKVivaScreen.endpointKind(
                "https://example.invalid/other"));
        assertEquals(0, CoachKVivaScreen.endpointKind(""));
        assertEquals(0, CoachKVivaScreen.endpointKind(
                "http://example.invalid/api/tutor"));
        assertEquals(0, CoachKVivaScreen.endpointKind("not a url"));
        // Saved-unproven is neither set-up nor offline.
        assertTrue(CoachKVivaScreen.questionSourceLine(
                false, false, 1).contains("endpoint is saved"));
        assertTrue(CoachKVivaScreen.questionSourceLine(
                true, false, 1).contains("Endpunkt ist"));
        assertTrue(!CoachKVivaScreen.questionSourceLine(
                false, false, 1).contains("is set up"));
        assertTrue(CoachKVivaScreen.questionSourceLine(
                false, false, 2).contains("Coach K is set up"));
        assertEquals(CoachKVivaScreen.offlineLabelText(false),
                CoachKVivaScreen.questionSourceLine(false, false, 0));
        assertEquals(CoachKVivaScreen.offlineLabelText(true),
                CoachKVivaScreen.questionSourceLine(true, false, 0));
        // Entrance budget untouched.
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen.entranceWords(german, ready) <= 25);
    }

    @Test
    public void everyLandingLandsCoachk24() {
        // Unseen rows never act; chosen rows do.
        assertFalse(MockCoach.defendActs(false, true));
        assertTrue(MockCoach.defendActs(true, true));
        assertFalse(MockCoach.defendActs(true, false));
        assertFalse(MockCoach.askBarActs(false));
        assertTrue(MockCoach.askBarActs(true));
        // Counter swap speaks the new situation whole.
        assertEquals("Question 2 of 5. Inside or outside?",
                MockCoach.situationAnnouncement(false, 1, 5,
                        "Inside or outside?"));
        assertEquals("Frage 2 von 5. Innen oder au\u00dfen?",
                MockCoach.situationAnnouncement(true, 1, 5,
                        "Innen oder au\u00dfen?"));
        assertEquals("Question 1 of 1.",
                MockCoach.situationAnnouncement(false, 0, 1, ""));
        // Jumps measure the whole wall, nested or not.
        assertEquals(0, CoachKScreen.landingOffset());
        assertEquals(120, CoachKScreen.landingOffset(120));
        assertEquals(920, CoachKScreen.landingOffset(40, 800, 80));
        // Drafts: own key per field/room, draft over saved,
        // saved stands when no draft, never blank-null.
        assertEquals("coach.draft.attempt.free|Moment",
                CoachKScreen.draftKey("attempt", "free|Moment"));
        assertEquals("coach.draft.memory.",
                CoachKScreen.draftKey("memory", null));
        assertEquals("typed", CoachKScreen.restoredDraft(
                "typed", "saved"));
        assertEquals("saved", CoachKScreen.restoredDraft(
                "", "saved"));
        assertEquals("", CoachKScreen.restoredDraft(null, null));
        // Abandon asks only when words stand, EN+DE whole.
        assertFalse(CoachKVivaScreen.abandonNeedsConfirm(0, true));
        assertTrue(CoachKVivaScreen.abandonNeedsConfirm(0, false));
        assertTrue(CoachKVivaScreen.abandonNeedsConfirm(2, true));
        assertEquals("Abandon this viva?",
                CoachKVivaScreen.abandonTitle(false));
        assertEquals("Dieses Viva abbrechen?",
                CoachKVivaScreen.abandonTitle(true));
        assertTrue(CoachKVivaScreen.abandonBody(false, 1)
                .contains("1 committed turn and"));
        assertTrue(CoachKVivaScreen.abandonBody(false, 3)
                .contains("3 committed turns and"));
        assertTrue(CoachKVivaScreen.abandonBody(true, 2)
                .contains("2 festgelegte Z\u00fcge"));
        assertTrue(CoachKVivaScreen.abandonBody(true, 0)
                .contains("getippte Verteidigung"));
        // Entrance budget untouched.
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen.entranceWords(german, ready) <= 25);
    }

    @Test
    public void oneHandSixtyFourEverywhereCoachk25() {
        // One floor for hero, entrance, rooms and viva:
        // counter/defend/caption, ask, answers, plaque
        // rows/fields (viva actions ride plaqueButton).
        assertEquals(64, CoachKExhibitGeometry.TOUCH_DP);
        assertEquals(64, CoachKExhibitGeometry.CAPTION_DP);
        assertEquals(64, CoachKExhibitGeometry.DEFEND_DP);
        assertEquals(88, CoachKExhibitGeometry.ASK_DP);
        assertEquals(64, MockCoach.ASK_ROW_DP);
        assertEquals(64, MockCoach.OPTION_MIN_DP);
        assertEquals(64, MockCoach.PLAQUE_ROW_DP);
        assertEquals(64, CoachKScreen.TOUCH_FLOOR_DP);
        assertTrue(CoachKExhibitGeometry.plaqueRowDp(1f) >= 64);
        assertTrue(CoachKExhibitGeometry.optionRowDp(1, 411, 1f) >= 64);
        assertTrue(CoachKExhibitGeometry.captionDp(1, 411, 1f) >= 64);
        // The frame pays, never the dock: ask ends whole
        // at the tall room foot, choices whole at 320.
        assertEquals(823, CoachKExhibitGeometry.askBottomDp(823, 411, 1f));
        assertTrue(CoachKExhibitGeometry.choicesBottomDp(572, 320, 1f) <= 572);
        assertTrue(CoachKExhibitGeometry.frameHeightDp(823, 411, 1f)
                >= CoachKExhibitGeometry.FRAME_MIN_DP);
        // Entrance budget and gold grammar untouched.
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen.entranceWords(german, ready) <= 25);
    }

    @Test
    public void oneMeasureOneLeadingCoachk26() {
        // One measure: hero, entrance, rooms and viva
        // share the wall side, row inset and row air.
        assertEquals(24, CoachKExhibitGeometry.WALL_SIDE_DP);
        assertEquals(14, CoachKExhibitGeometry.ROW_INSET_DP);
        assertEquals(12, CoachKExhibitGeometry.ROW_AIR_DP);
        assertEquals(CoachKExhibitGeometry.WALL_SIDE_DP,
                CoachKScreen.WALL_SIDE_DP);
        assertEquals(CoachKExhibitGeometry.ROW_INSET_DP,
                CoachKScreen.ROW_INSET_DP);
        assertEquals(CoachKExhibitGeometry.ROW_AIR_DP,
                CoachKScreen.ROW_AIR_DP);
        assertEquals(100, CoachKExhibitGeometry.OPTION_INSET_DP);
        // Two leadings, shared pins, reading over wall.
        assertEquals(1.35f, CoachKExhibitGeometry.WALL_LEADING,
                0.001f);
        assertEquals(1.45f,
                CoachKExhibitGeometry.READING_LEADING, 0.001f);
        assertEquals(CoachKExhibitGeometry.WALL_LEADING,
                CoachKScreen.WALL_LEADING, 0.001f);
        assertEquals(CoachKExhibitGeometry.READING_LEADING,
                CoachKScreen.READING_LEADING, 0.001f);
        // The frame pays for the verdict leading: ask
        // whole at the tall room foot, choices whole
        // at 320, frame still a work at 411.
        assertEquals(121, CoachKExhibitGeometry
                .frameHeightDp(823, 411, 1f));
        assertEquals(823, CoachKExhibitGeometry
                .askBottomDp(823, 411, 1f));
        assertTrue(CoachKExhibitGeometry
                .choicesBottomDp(572, 320, 1f) <= 572);
        assertTrue(CoachKExhibitGeometry
                .choiceABottomDp(572, 320, 2f) <= 572);
        // 64dp hand and entrance budget untouched.
        assertEquals(64, CoachKExhibitGeometry.TOUCH_DP);
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen
                        .entranceWords(german, ready) <= 25);
    }

    @Test
    public void oneInkOneRuleCoachk27() {
        // Two ink tiers, label quieter than wall, both
        // readable; reading voice is full ink (no pin).
        assertEquals(0.85f,
                CoachKExhibitGeometry.WALL_INK_ALPHA, 0.001f);
        assertEquals(0.70f,
                CoachKExhibitGeometry.LABEL_INK_ALPHA, 0.001f);
        assertTrue(CoachKExhibitGeometry.LABEL_INK_ALPHA
                < CoachKExhibitGeometry.WALL_INK_ALPHA);
        // One rule: 1dp hairline, 3dp bar, shared pins
        // hero/entrance/rooms/viva; mat on the 4dp grid
        // at row air, frame height itself unmoved.
        assertEquals(1, CoachKExhibitGeometry.HAIRLINE_DP);
        assertEquals(3, CoachKExhibitGeometry.BAR_DP);
        assertEquals(CoachKExhibitGeometry.HAIRLINE_DP,
                CoachKScreen.HAIRLINE_DP);
        assertEquals(CoachKExhibitGeometry.BAR_DP,
                CoachKScreen.BAR_DP);
        assertEquals(12, CoachKExhibitGeometry.MAT_DP);
        assertEquals(CoachKExhibitGeometry.ROW_AIR_DP,
                MockCoach.MAT_DP);
        assertEquals(0, MockCoach.MAT_DP % 4);
        // Geometry paid nothing: frame/ask/choices hold
        // at 411, 320 and 320-XL exactly as coachk26.
        assertEquals(121, CoachKExhibitGeometry
                .frameHeightDp(823, 411, 1f));
        assertEquals(823, CoachKExhibitGeometry
                .askBottomDp(823, 411, 1f));
        assertTrue(CoachKExhibitGeometry
                .choicesBottomDp(572, 320, 1f) <= 572);
        assertTrue(CoachKExhibitGeometry
                .choiceABottomDp(572, 320, 2f) <= 572);
        assertTrue(CoachKExhibitGeometry
                .frameHeightDp(572, 320, 1f)
                >= CoachKExhibitGeometry.FRAME_MIN_DP);
        // 64dp hand and entrance budget untouched.
        assertEquals(64, CoachKExhibitGeometry.TOUCH_DP);
        for (boolean german : new boolean[]{false, true})
            for (boolean ready : new boolean[]{false, true})
                assertTrue(CoachKScreen
                        .entranceWords(german, ready) <= 25);
    }

    @Test
    public void plaqueIndexIsNumberedAndGerman() {
        assertEquals("01  Work through this moment", MockCoach.sectionTitle(1, false));
        assertEquals("01  Diesen Moment durcharbeiten", MockCoach.sectionTitle(1, true));
        assertEquals("03  Was Coach K sich merkt", MockCoach.sectionTitle(3, true));
        assertEquals("05  Herausforderung von heute", MockCoach.sectionTitle(5, true));
    }
}
