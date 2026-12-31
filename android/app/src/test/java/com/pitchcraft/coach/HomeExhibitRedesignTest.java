package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Home whole-family exhibit redesign (2026-12-30, base
 * a715ac80): one grammar under the framed hero — square,
 * hairline plaque rows, cream serif words, muted numerals,
 * no boxed cards/buttons, no gold circle/slab. Pure pins
 * only; the look is judged on exact-head frames same train,
 * never here.
 */
public class HomeExhibitRedesignTest {
    @Test public void squareEverywhereNoPillsOrCards() {
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void plaqueTargetsStayAboveTouchFloor() {
        assertTrue(HomeExhibit.PLAQUE_MIN_DP >= 48);
        assertTrue(HomeExhibit.FOOTER_MIN_DP >= 48);
    }

    @Test public void numeralColumnMatchesExhibitIndex() {
        assertEquals(44, HomeExhibit.INDEX_NUMERAL_COL_DP);
    }

    @Test public void footerCaptionOneLineAt320() {
        // D-Jugend wrapped at the hyphen (train37 judge): the
        // caption cell must stay wide and the autosize floor
        // low enough for one line, never ellipsised.
        assertTrue(HomeExhibit.footerCaptionWidthDp(320) >= 72);
        assertTrue(HomeExhibit.footerCaptionWidthDp(411) >= 96);
        assertEquals(14, HomeExhibit.FOOTER_CAPTION_MIN_SP);
        assertEquals(22, HomeExhibit.FOOTER_CAPTION_MAX_SP);
        assertTrue(HomeExhibit.FOOTER_CELL_PAD_DP <= 2);
    }

    @Test public void closingAndCoverPlaquePins() {
        assertEquals(190, HomeExhibit.CLOSING_PHOTO_H_DP);
        assertTrue(HomeExhibit.COVER_PLAQUE_MIN_DP >= 96);
        // Redesign4: closing plate mat matches hero mat;
        // cover title autosize floor stays readable.
        assertEquals(10, HomeExhibit.CLOSING_MAT_DP);
        assertTrue(HomeExhibit.COVER_TITLE_MIN_SP >= 22);
        assertTrue(HomeExhibit.COVER_TITLE_MAX_SP
                > HomeExhibit.COVER_TITLE_MIN_SP);
    }

    @Test public void redesign5NumberedRoomPins() {
        // One room-head grammar, fixed gallery numbers.
        assertEquals(30, HomeExhibit.ROOM_TITLE_SP);
        assertTrue(HomeExhibit.INDEX_TITLE_SP >= 20);
        assertEquals(10, HomeExhibit.CLUB_MAT_DP);
        // Club plate is a landscape frame at every phone
        // width, never the fixed 260dp band.
        assertEquals(198, HomeExhibit.clubPlateHeightDp(320));
        assertEquals(255, HomeExhibit.clubPlateHeightDp(411));
        assertTrue(HomeExhibit.clubPlateHeightDp(320)
                < HomeExhibit.clubPlateHeightDp(411));
        assertEquals(220, HomeExhibit.clubPlateHeightDp(0));
        // Follow rows EN+DE, numbered, state as a word.
        assertEquals("01  Pressing \u2014 follow",
                HomeExhibit.followLabel(false, 0, "Pressing", false));
        assertEquals("02  Pressing \u2014 gefolgt",
                HomeExhibit.followLabel(true, 1, "Pressing", true));
        assertEquals("Folgen: Pressing",
                HomeExhibit.followCd(true, "Pressing", false));
        assertEquals("Unfollow Pressing",
                HomeExhibit.followCd(false, "Pressing", true));
    }

    @Test public void redesign6OneWallPins() {
        // Fifteen rooms, each number once, scroll order.
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals("01", HomeExhibit.roomNumeral(1));
        assertEquals("09", HomeExhibit.roomNumeral(9));
        assertEquals("15", HomeExhibit.roomNumeral(15));
        assertEquals("15", HomeExhibit.roomNumeral(99));
        // One wall-label size, one statement size.
        assertEquals(15, HomeExhibit.WALL_LABEL_SP);
        assertEquals(26, HomeExhibit.STATEMENT_SP);
        // Closing plate landscape by width, like the club plate.
        assertEquals(176, HomeExhibit.closingPlateHeightDp(320));
        assertEquals(226, HomeExhibit.closingPlateHeightDp(411));
        assertTrue(HomeExhibit.closingPlateHeightDp(320)
                < HomeExhibit.closingPlateHeightDp(411));
        assertEquals(190, HomeExhibit.closingPlateHeightDp(0));
    }

    @Test public void redesign7OneHangOneScalePins() {
        // One hang interval, one head pad, one copy gap.
        assertEquals(40, HomeExhibit.ROOM_GAP_DP);
        assertEquals(16, HomeExhibit.HEAD_PAD_DP);
        assertEquals(8, HomeExhibit.COPY_GAP_DP);
        // One scale: numeral, plaque words, wall label/meta,
        // body -- hero plaque and below-fold actions agree.
        assertEquals(22, HomeExhibit.NUMERAL_SP);
        assertEquals(21, HomeExhibit.PLAQUE_SP);
        assertEquals(HomeExhibit.WALL_LABEL_SP,
                HomeExhibit.ROOM_META_SP);
        assertEquals(17, HomeExhibit.BODY_SP);
        assertTrue(HomeExhibit.PLAQUE_SP
                < HomeExhibit.INDEX_TITLE_SP);
        assertTrue(HomeExhibit.BODY_SP
                > HomeExhibit.WALL_LABEL_SP);
    }

    @Test public void redesign8OneCopyColumnPins() {
        // Every word below the hero hangs under its room
        // title: copy column == numeral column, plaque pad
        // one value, copy column leaves a readable measure
        // at 320dp inside the 20dp page edge.
        assertEquals(HomeExhibit.INDEX_NUMERAL_COL_DP,
                HomeExhibit.COPY_COL_DP);
        assertEquals(44, HomeExhibit.COPY_COL_DP);
        assertEquals(12, HomeExhibit.PLAQUE_PAD_DP);
        assertTrue(320 - 40 - HomeExhibit.COPY_COL_DP >= 220);
        assertTrue(HomeExhibit.COPY_COL_DP
                > HomeExhibit.HEAD_PAD_DP);
    }

    @Test public void redesign9OneMeasureOneLeadingPins() {
        // Copy stops short of the right wall at the same
        // interval the room head breathes; measure at 320
        // stays readable inside page edge + copy column.
        assertEquals(HomeExhibit.HEAD_PAD_DP,
                HomeExhibit.MEASURE_DP);
        assertEquals(220, HomeExhibit.copyMeasureDp(320));
        assertEquals(311, HomeExhibit.copyMeasureDp(411));
        assertTrue(HomeExhibit.copyMeasureDp(320) >= 210);
        // One leading rule at every role size, body calmer.
        assertEquals(3, HomeExhibit.leadingExtraDp(
                HomeExhibit.WALL_LABEL_SP));
        assertEquals(4, HomeExhibit.leadingExtraDp(
                HomeExhibit.PLAQUE_SP));
        assertEquals(5, HomeExhibit.leadingExtraDp(
                HomeExhibit.STATEMENT_SP));
        assertEquals(6, HomeExhibit.leadingExtraDp(
                HomeExhibit.ROOM_TITLE_SP));
        assertTrue(HomeExhibit.BODY_LEADING_DP
                > HomeExhibit.leadingExtraDp(
                        HomeExhibit.BODY_SP));
        // Internal rhythm scale only: copy < plaque < head
        // < block < room, no literal intervals between.
        assertTrue(HomeExhibit.COPY_GAP_DP
                < HomeExhibit.PLAQUE_PAD_DP);
        assertTrue(HomeExhibit.PLAQUE_PAD_DP
                < HomeExhibit.HEAD_PAD_DP);
        assertTrue(HomeExhibit.HEAD_PAD_DP
                < HomeExhibit.BLOCK_GAP_DP);
        assertTrue(HomeExhibit.BLOCK_GAP_DP
                < HomeExhibit.ROOM_GAP_DP);
        assertEquals(20, HomeExhibit.BLOCK_GAP_DP);
    }

    @Test public void redesign10OneInkOneVoiceOneHangPins() {
        // Ink by role only: four roles, state-off is body
        // ink (state also spoken as a word, never ink-only).
        assertEquals(HomeExhibit.INK_BODY,
                HomeExhibit.INK_STATE_OFF);
        assertTrue(HomeExhibit.INK_TITLE
                != HomeExhibit.INK_BODY);
        assertTrue(HomeExhibit.INK_BODY
                != HomeExhibit.INK_LABEL);
        assertTrue(HomeExhibit.INK_LABEL
                != HomeExhibit.INK_NUMERAL);
        // One hang: first line top-hung under the hairline,
        // never centre-floated in the row minimum.
        assertEquals(android.view.Gravity.TOP,
                HomeExhibit.hangGravity()
                        & android.view.Gravity
                                .VERTICAL_GRAVITY_MASK);
        assertEquals(android.view.Gravity.START,
                HomeExhibit.hangGravity()
                        & android.view.Gravity.START);
        // Counter baseline sits beside the room title.
        assertEquals(7, HomeExhibit.counterBaselinePadDp());
        assertTrue(HomeExhibit.counterBaselinePadDp()
                < HomeExhibit.HEAD_PAD_DP);
    }

    @Test public void footerGridAndPlaqueWrapPins() {
        // 2x2 closing index: half-width cells hold DE/XL
        // captions on one line at 320.
        assertEquals(2, HomeExhibit.FOOTER_COLS);
        // Redesign11: real cell width accounts the page
        // edge -- 136dp at 320, still one whole caption.
        assertEquals(136, HomeExhibit.footerCaptionWidthDp(320));
        assertEquals(181, HomeExhibit.footerCaptionWidthDp(411));
        assertTrue(HomeExhibit.SESSION_ROW_MIN_DP >= 64);
        // Hero plaque label wraps whole at 320/XL, one line
        // only where it fits whole.
        assertEquals(2, HomeExhibit.plaqueLabelMaxLines(320, 1f));
        assertEquals(2, HomeExhibit.plaqueLabelMaxLines(411, 1.3f));
        assertEquals(1, HomeExhibit.plaqueLabelMaxLines(411, 1f));
    }

    @Test public void redesign11OneCaptionUnderEveryPlatePins() {
        // Plate wash: violet, present, never opaque/gold.
        assertTrue(HomeExhibit.PLATE_WASH_ALPHA > 0.15f);
        assertTrue(HomeExhibit.PLATE_WASH_ALPHA < 0.45f);
        assertEquals(2, HomeExhibit.CAPTION_MAX_LINES);
        // Footer caption one whole line at every judged
        // size: D-Jugend (8) and Einstellungen (13) at
        // 411/320, XL (1.3) and 320-DE -- sized, not wrapped.
        assertEquals(22, HomeExhibit.footerCaptionSp(411, 1f, 8));
        assertEquals(22, HomeExhibit.footerCaptionSp(320, 1f, 8));
        assertEquals(22, HomeExhibit.footerCaptionSp(320, 1.3f, 8));
        assertTrue(HomeExhibit.footerCaptionSp(320, 1f, 13) >= 18);
        assertTrue(HomeExhibit.footerCaptionSp(320, 1.3f, 13) >= 14);
        assertTrue(HomeExhibit.footerCaptionSp(320, 1.3f, 13)
                < HomeExhibit.footerCaptionSp(320, 1f, 13));
        // Estimated caption width never exceeds the cell.
        for (int w : new int[]{320, 411}) {
            for (float fs : new float[]{1f, 1.3f}) {
                for (int len : new int[]{8, 13}) {
                    float est = 0.5f * len * fs
                            * HomeExhibit.footerCaptionSp(w, fs, len);
                    assertTrue(est <= HomeExhibit
                            .footerCaptionWidthDp(w) + 1f);
                }
            }
        }
    }

    @Test public void redesign12OneDoorNoCutWordsPins() {
        // Load cells: three across inside the page edge,
        // sized whole EN+DE at 411/320, floored at XL.
        assertEquals(3, HomeExhibit.LOAD_COLS);
        assertEquals(93, HomeExhibit.loadCellWidthDp(320));
        assertEquals(123, HomeExhibit.loadCellWidthDp(411));
        // "25 min \u2014 today" (14) / "25 Min. \u2014 heute" (15)
        assertEquals(15, HomeExhibit.loadCellSp(411, 1f, 14));
        assertEquals(13, HomeExhibit.loadCellSp(320, 1f, 14));
        assertEquals(12, HomeExhibit.loadCellSp(320, 1f, 15));
        assertTrue(HomeExhibit.loadCellSp(320, 1.3f, 15) >= 12);
        for (int w : new int[]{320, 411}) {
            for (int len : new int[]{14, 15}) {
                float est = 0.5f * len
                        * HomeExhibit.loadCellSp(w, 1f, len);
                assertTrue(est <= HomeExhibit
                        .loadCellWidthDp(w) + 1f);
            }
        }
        // Plate caption: two lines where whole, three at
        // 320/XL so a long DE session title is never cut.
        assertEquals(2, HomeExhibit.captionMaxLines(411, 1f));
        assertEquals(3, HomeExhibit.captionMaxLines(320, 1f));
        assertEquals(3, HomeExhibit.captionMaxLines(411, 1.3f));
        assertEquals(3, HomeExhibit.captionMaxLines(320, 1.3f));
        // Doors keep the touch floor; load cells are plaque
        // doors, never smaller targets than the plaque.
        assertTrue(HomeExhibit.PLAQUE_MIN_DP >= 48);
    }

    @Test public void redesign13OneFactoryEverySurfacePins() {
        // Entry/cell/hero-plaque touch floors from the one
        // factory scale; hero plaque taller than a door.
        assertTrue(HomeExhibit.INDEX_ENTRY_MIN_DP >= 64);
        assertEquals(HomeExhibit.SESSION_ROW_MIN_DP,
                HomeExhibit.INDEX_ENTRY_MIN_DP);
        assertEquals(84, HomeExhibit.FOOTER_CELL_MIN_DP);
        assertEquals(64, HomeExhibit.HERO_PLAQUE_MIN_DP);
        assertTrue(HomeExhibit.HERO_PLAQUE_MIN_DP
                > HomeExhibit.PLAQUE_MIN_DP);
        // Entry detail drops only the spoken kicker prefix,
        // EN+DE; a detail equal to the kicker is not shown.
        assertEquals("Pressing",
                HomeExhibit.entryDetail("Lesson: Pressing",
                        "Lesson"));
        assertEquals("Pressing",
                HomeExhibit.entryDetail("Lektion: Pressing",
                        "Lektion"));
        assertEquals("", HomeExhibit.entryDetail(
                "Lesson: Lesson", "Lesson"));
        assertEquals("Whole line",
                HomeExhibit.entryDetail("Whole line", "Lesson"));
        // Disclosure state is a spoken word, EN+DE.
        assertTrue(HomeExhibit.disclosureCd(
                "Why this session", false, false)
                .contains("collapsed"));
        assertTrue(HomeExhibit.disclosureCd(
                "Why this session", false, true)
                .contains("expanded"));
        assertTrue(HomeExhibit.disclosureCd(
                "Warum diese Einheit", true, false)
                .contains("geschlossen"));
        assertTrue(HomeExhibit.disclosureCd(
                "Warum diese Einheit", true, true)
                .contains("ge\u00F6ffnet"));
    }

    @Test public void redesign14NoForeignRoomPins() {
        // Ledger rhythm from the one interval scale.
        assertEquals(HomeExhibit.COPY_GAP_DP,
                HomeExhibit.LEDGER_LINE_GAP_DP);
        // Editor's-note words EN+DE, setup as a word.
        assertEquals("COACH K \u00B7 THE EDITOR'S NOTE",
                HomeExhibit.noteKicker(false));
        assertTrue(HomeExhibit.noteKicker(true)
                .contains("REDAKTEURS"));
        assertEquals("From your stored evidence: 3 reads",
                HomeExhibit.noteGrounding(false, "3 reads"));
        assertTrue(HomeExhibit.noteGrounding(true, "3")
                .startsWith("Aus deinen"));
        assertEquals("Ask the editor",
                HomeExhibit.noteAskLabel(false, true));
        assertTrue(HomeExhibit.noteAskLabel(false, false)
                .contains("setup needed"));
        assertTrue(HomeExhibit.noteAskLabel(true, false)
                .contains("Einrichtung"));
        assertTrue(HomeExhibit.noteSetupLine(true)
                .contains("Coach K"));
        assertTrue(HomeExhibit.noteQuestion(true, "Warum?")
                .startsWith("Die Frage des Redakteurs:"));
        assertTrue(HomeExhibit.noteCd(false, "H", "S", "V",
                true).startsWith("Coach K, the editor's note."));
        assertTrue(HomeExhibit.noteCd(true, "H", "S", "V",
                false).startsWith("Coach K, die Notiz"));
        // Ledger spoken block: title + each line once.
        assertEquals("Axes. One. Two. ",
                HomeExhibit.ledgerCd("Axes",
                        java.util.Arrays.asList("One", "Two")));
        assertEquals("Axes. ",
                HomeExhibit.ledgerCd("Axes", null));
    }

    @Test public void redesign15IssueRoomPins() {
        // Room 08 continued: title/meta/contents EN+DE,
        // denominators in the meta line.
        assertEquals("Today's issue",
                HomeExhibit.issueTitle(false));
        assertEquals("Die heutige Ausgabe",
                HomeExhibit.issueTitle(true));
        assertTrue(HomeExhibit.issueMeta(false, 3, "1 Jan",
                25, 1, 4).contains("1 of 4 parts done"));
        assertTrue(HomeExhibit.issueMeta(true, 3, "1. Jan.",
                25, 1, 4).contains("1 von 4 Teilen erledigt"));
        assertEquals("In this issue",
                HomeExhibit.issueContents(false));
        assertTrue(HomeExhibit.issueContents(true)
                .contains("Ausgabe"));
        // State as a word, never tick glyph/ink alone.
        assertEquals("Lesson \u00B7 ~8 min \u00B7 open",
                HomeExhibit.issueDetail(false, "lesson", 8,
                        false));
        assertTrue(HomeExhibit.issueDetail(true, "decision",
                5, true).contains("erledigt"));
        assertTrue(HomeExhibit.issuePartCd(false, 2, 4,
                "Pressing", true).contains(", done"));
        assertTrue(HomeExhibit.issuePartCd(true, 2, 4,
                "Pressen", false).contains("offen"));
        // Pin/skip state words EN+DE.
        assertEquals("Pin", HomeExhibit.issueControlLabel(
                false, false, false));
        assertEquals("Pinned", HomeExhibit.issueControlLabel(
                false, false, true));
        assertEquals("Skip today",
                HomeExhibit.issueControlLabel(false, true,
                        false));
        assertTrue(HomeExhibit.issueControlLabel(true, true,
                true).contains("bersprungen"));
        // Primary door EN verbatim, DE whole, no arrow.
        assertEquals("Begin today's issue",
                HomeExhibit.issueActionLabel(false, false,
                        false));
        assertEquals("Continue today's issue",
                HomeExhibit.issueActionLabel(false, false,
                        true));
        assertTrue(HomeExhibit.issueActionLabel(false, true,
                true).startsWith("Close today's issue"));
        assertTrue(HomeExhibit.issueActionLabel(true, false,
                false).contains("beginnen"));
        assertFalse(HomeExhibit.issueActionLabel(true, true,
                true).contains("\u2192"));
        // Resume/focus lines EN+DE.
        assertTrue(HomeExhibit.issueResume(false, "Pressing",
                2, 4).contains("part 2 of 4"));
        assertTrue(HomeExhibit.issueResume(true, "Pressen",
                2, 4).contains("Teil 2 von 4"));
        assertTrue(HomeExhibit.issueFocus(true, "Scanning")
                .startsWith("Fokus von gestern:"));
        // Control cells keep the plaque touch floor.
        assertTrue(HomeExhibit.PLAQUE_MIN_DP >= 48);
    }
    @Test public void redesign16DegradedHomePins() {
        // Insight wall label EN verbatim, DE whole.
        assertEquals("TREQUO INTELLIGENCE \u00B7 HOME",
                HomeExhibit.insightLabel(false, "HOME"));
        assertTrue(HomeExhibit.insightLabel(true, "HOME")
                .contains("STARTSEITE"));
        // Evidence as a sentence with denominator, no dots.
        assertEquals("Evidence: 2 of 4 areas present.",
                HomeExhibit.evidenceLine(false, 2, 4));
        assertEquals("Belege: 1 von 4 Bereichen vorhanden.",
                HomeExhibit.evidenceLine(true, 1, 4));
        assertTrue(HomeExhibit.insightCd(false, "C.", 2, 4)
                .startsWith("Trequo intelligence, "
                        + "compact summary. C."));
        assertTrue(HomeExhibit.insightCd(true, "C.", 1, 4)
                .contains("kompakte Zusammenfassung"));
        // Disclosure state as a word EN+DE, no chevron.
        assertEquals("Show detail",
                HomeExhibit.insightDetailLabel(false, false));
        assertEquals("Hide detail",
                HomeExhibit.insightDetailLabel(false, true));
        assertTrue(HomeExhibit.insightDetailLabel(true, false)
                .contains("zeigen"));
        assertFalse(HomeExhibit.insightDetailLabel(true, true)
                .contains("\u203A"));
        // Decision line EN+DE, singular/plural/empty.
        assertEquals("1 situation to review",
                HomeExhibit.decisionLine(false, 1, 0));
        assertTrue(HomeExhibit.decisionLine(true, 2, 0)
                .contains("Situationen"));
        assertEquals("No review due",
                HomeExhibit.decisionLine(false, 0, 0));
        assertTrue(HomeExhibit.decisionLine(true, 0, 0)
                .contains("Keine Wiederholung"));
        // Load selected state as a word, never a dot marker.
        assertEquals("25 min today",
                HomeExhibit.loadLabel(false, "25 min today",
                        false));
        assertTrue(HomeExhibit.loadLabel(false, "25 min today",
                true).contains("selected"));
        assertTrue(HomeExhibit.loadLabel(true, "25 Min. heute",
                true).contains("hlt"));
        assertFalse(HomeExhibit.loadLabel(false, "25 min today",
                true).contains("\u25CF"));
        // Route detail keeps the next-step clause whole.
        assertEquals("next step: continue",
                HomeExhibit.routeDetail(
                        "Licence path \u2014 next step: continue"));
        assertEquals("Whole", HomeExhibit.routeDetail("Whole"));
        // Environment doors follow the frame language.
        assertEquals("Tactical Board",
                HomeExhibit.envDoorTitle(false, "spatial"));
        assertEquals("Taktiktafel",
                HomeExhibit.envDoorTitle(true, "spatial"));
        assertEquals("Game Model",
                HomeExhibit.envDoorTitle(false, "workshop"));
        assertTrue(HomeExhibit.envDoorTitle(true, "workshop")
                .contains("Gestalten"));
        assertEquals("Coach K",
                HomeExhibit.envDoorTitle(false, "intelligence"));
        assertEquals("Tactical Board. "
                        + "Record a match situation",
                HomeExhibit.envDoorCd(false, "spatial"));
        assertTrue(HomeExhibit.envDoorCd(true, "intelligence")
                .startsWith("Coach K."));
        assertTrue(HomeExhibit.envDoorDetail(true, "workshop")
                .contains("Mannschaft"));
    }

    @Test public void redesign17NoOrphanBlockPins() {
        // Masthead is one caption sentence; empty parts
        // never leave a dangling separator.
        assertEquals("Issue \u00B7 Eyebrow",
                HomeExhibit.mastheadLine("Issue", "Eyebrow"));
        assertEquals("Issue",
                HomeExhibit.mastheadLine("Issue", ""));
        assertEquals("Eyebrow",
                HomeExhibit.mastheadLine(null, "Eyebrow"));
        assertEquals("",
                HomeExhibit.mastheadLine(null, null));
        assertFalse(HomeExhibit.mastheadLine("Issue",
                "Eyebrow").contains("\u2192"));
        // Closing caption in the frame language, DE
        // inscription verbatim.
        assertEquals("Disziplin schafft Freiheit",
                HomeExhibit.closingCaption(true));
        assertEquals("Discipline creates freedom",
                HomeExhibit.closingCaption(false));
        // Follow state as a detail word EN+DE.
        assertEquals("following",
                HomeExhibit.followDetail(false, true));
        assertEquals("follow",
                HomeExhibit.followDetail(false, false));
        assertEquals("gefolgt",
                HomeExhibit.followDetail(true, true));
        assertEquals("folgen",
                HomeExhibit.followDetail(true, false));
        // Load cells name their job EN+DE.
        assertEquals("Today's load",
                HomeExhibit.loadHeadLabel(false));
        assertTrue(HomeExhibit.loadHeadLabel(true)
                .contains("Belastung"));
        // Entries keep the touch floor; rooms stay 15.
        assertTrue(HomeExhibit.INDEX_ENTRY_MIN_DP >= 64);
        assertEquals(15, HomeExhibit.ROOM_COUNT);
    }

    @Test public void redesign18EveryRoomLabelledPins() {
        // Every formerly empty-meta room names its job
        // EN+DE; unknown rooms stay empty, never invented.
        for (int room : new int[]{1, 5, 11, 13, 14, 15}) {
            assertFalse(HomeExhibit.roomMeta(false, room)
                    .isEmpty());
            assertFalse(HomeExhibit.roomMeta(true, room)
                    .isEmpty());
            assertFalse(HomeExhibit.roomMeta(false, room)
                    .equals(HomeExhibit.roomMeta(true, room)));
        }
        assertEquals("", HomeExhibit.roomMeta(false, 99));
        assertTrue(HomeExhibit.roomMeta(false, 1)
                .contains("No lesson is shown"));
        assertTrue(HomeExhibit.roomMeta(true, 11)
                .contains("Belege"));
        // Absence caption honest EN+DE, no fake lesson.
        assertTrue(HomeExhibit.absenceCaption(false)
                .startsWith("Empty frame"));
        assertTrue(HomeExhibit.absenceCaption(true)
                .startsWith("Leerer Rahmen"));
        // Retry spoken words name what reloads EN+DE.
        assertTrue(HomeExhibit.retryCd(false)
                .contains("reload the academy content"));
        assertTrue(HomeExhibit.retryCd(true)
                .contains("neu laden"));
        // Degraded room 02 doors name their job EN+DE.
        assertEquals("The three rooms",
                HomeExhibit.envHeadLabel(false));
        assertTrue(HomeExhibit.envHeadLabel(true)
                .contains("R\u00E4ume"));
        // Empty plate hangs at the closing plate height
        // at every phone width, square, no gold role.
        assertEquals(HomeExhibit.closingPlateHeightDp(320),
                176);
        assertEquals(HomeExhibit.closingPlateHeightDp(411),
                226);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
        assertEquals(15, HomeExhibit.ROOM_COUNT);
    }

    @Test public void redesign19OneSpokenGalleryPins() {
        // Rooms 04/10 complete the labelled heads EN+DE;
        // mission minutes are the scheduler's real ones,
        // never invented when unnamed.
        for (int room : new int[]{4, 10}) {
            assertFalse(HomeExhibit.roomMeta(false, room)
                    .isEmpty());
            assertFalse(HomeExhibit.roomMeta(true, room)
                    .isEmpty());
            assertFalse(HomeExhibit.roomMeta(false, room)
                    .equals(HomeExhibit.roomMeta(true, room)));
        }
        assertTrue(HomeExhibit.missionMeta(false, 12)
                .startsWith("12 min"));
        assertTrue(HomeExhibit.missionMeta(true, 12)
                .startsWith("12 Min."));
        assertFalse(HomeExhibit.missionMeta(false, 0)
                .contains("min"));
        assertFalse(HomeExhibit.missionMeta(true, -3)
                .contains("Min."));
        // Disclosure state is a visible word EN+DE, both
        // states, label kept whole at the front.
        assertEquals("Why this session \u2014 collapsed",
                HomeExhibit.disclosureLabel(
                        "Why this session", false, false));
        assertEquals("Why this session \u2014 expanded",
                HomeExhibit.disclosureLabel(
                        "Why this session", false, true));
        assertTrue(HomeExhibit.disclosureLabel(
                "Warum", true, false).endsWith("geschlossen"));
        assertTrue(HomeExhibit.disclosureLabel(
                "Warum", true, true)
                .endsWith("ge\u00F6ffnet"));
        // Spoken club position matches the visible
        // counter, clamped, EN+DE with denominator.
        assertEquals("Photo 1 of 5 at this place.",
                HomeExhibit.clubPosition(false, 0, 5));
        assertEquals("Photo 5 of 5 at this place.",
                HomeExhibit.clubPosition(false, 99, 5));
        assertTrue(HomeExhibit.clubPosition(true, 1, 3)
                .contains("2 von 3"));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign20HeroVoidNamedPins() {
        // Word ceiling: separator tokens never count,
        // dock reserved, budget floors at a clause.
        assertEquals(25, HomeExhibit.ABOVE_FOLD_MAX_WORDS);
        assertEquals(3, HomeExhibit.wordCount(
                "See the game."));
        assertEquals(3, HomeExhibit.wordCount(
                "Start \u00B7 20 min"));
        assertEquals(0, HomeExhibit.wordCount(null));
        int budget = HomeExhibit.captionWordBudget(
                "See the game.", "Start \u00B7 20 min");
        assertEquals(14, budget);
        assertTrue(3 + budget + 3
                + HomeExhibit.DOCK_WORDS <= 25);
        // Whole title fits whole EN+DE.
        assertEquals("Pressing triggers",
                HomeExhibit.heroCaption("Pressing triggers",
                        "See the game.", "Start \u00B7 20 min",
                        false));
        assertEquals("Pressing-Ausl\u00F6ser erkennen",
                HomeExhibit.heroCaption(
                        "Pressing-Ausl\u00F6ser erkennen",
                        "Sieh das Spiel.",
                        "Starten \u00B7 20 Min.", true));
        // Over budget: first whole clause, never a cut.
        String longTitle = "Pressing triggers: when the"
                + " full back receives facing his own goal"
                + " under pressure from the winger";
        assertEquals("Pressing triggers",
                HomeExhibit.heroCaption(longTitle,
                        "See the game.", "Start \u00B7 20 min",
                        false));
        // No clause fits: honest absence, EN+DE, and an
        // empty title never invents a topic.
        String noClause = "one two three four five six"
                + " seven eight nine ten eleven twelve"
                + " thirteen fourteen fifteen sixteen";
        assertEquals(HomeExhibit.heroAbsenceCaption(false),
                HomeExhibit.heroCaption(noClause,
                        "See the game.", "Start \u00B7 20 min",
                        false));
        assertTrue(HomeExhibit.heroCaption("", "Sieh das"
                + " Spiel.", "Starten \u00B7 20 Min.", true)
                .startsWith("Noch keine Einheit"));
        assertTrue(HomeExhibit.heroCaption(null,
                "See the game.", "Start \u00B7 20 min", false)
                .startsWith("No session yet"));
        // Every visible caption stays inside the ceiling.
        for (String title : new String[]{"Pressing"
                + " triggers", longTitle, noClause, ""}) {
            String cap = HomeExhibit.heroCaption(title,
                    "See the game.", "Start \u00B7 20 min",
                    false);
            assertTrue(3 + HomeExhibit.wordCount(cap) + 3
                    + HomeExhibit.DOCK_WORDS <= 25);
        }
        // Empty plaque is a door with honest words EN+DE;
        // spoken plaque carries the full real title.
        assertTrue(HomeExhibit.heroAbsencePlaque(false, 20)
                .startsWith("Open session"));
        assertTrue(HomeExhibit.heroAbsencePlaque(true, 20)
                .contains("\u00F6ffnen"));
        assertEquals("Start \u00B7 20 min. " + longTitle,
                HomeExhibit.heroPlaqueCd(
                        "Start \u00B7 20 min", longTitle));
        assertEquals("Open session \u00B7 20 min",
                HomeExhibit.heroPlaqueCd(
                        "Open session \u00B7 20 min", ""));
        // One named pose per state, empty outranks swap.
        assertEquals("home-pose-empty",
                HomeExhibit.heroPose(false, true));
        assertEquals("home-pose-swap",
                HomeExhibit.heroPose(true, true));
        assertEquals("home-pose-settled",
                HomeExhibit.heroPose(true, false));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign21HeroMeasurePins() {
        // Caption line budget: room 2, narrow/XL 3.
        assertEquals(2, HomeExhibit.captionMaxLines(411, 1f));
        assertEquals(3, HomeExhibit.captionMaxLines(320, 1f));
        assertEquals(3, HomeExhibit.captionMaxLines(411, 1.3f));
        // Estimator: whole-word wrap, long word counted whole.
        assertEquals(1, HomeExhibit.estimatedLines(
                "Pressing triggers", 300, 15, 1f));
        assertTrue(HomeExhibit.estimatedLines(
                "Pressing-Ausl\u00F6ser erkennen und nutzen",
                200, 15, 1.3f) >= 2);
        assertEquals(0, HomeExhibit.estimatedLines(
                "", 300, 15, 1f));
        // Long DE title inside word budget but past the line
        // budget falls to its whole clause, never a cut.
        String deLong = "Gemeinsames Pressing: die ganze"
                + " Mannschaft schiebt geschlossen nach vorne"
                + " und sichert den R\u00FCckraum ab";
        String cap = HomeExhibit.heroCaption(deLong,
                "Sieh das Spiel.", "Starten \u00B7 20 Min.",
                true, 320, 1.3f);
        assertTrue(HomeExhibit.estimatedLines(cap, 320 - 40
                - HomeExhibit.MEASURE_DP,
                HomeExhibit.WALL_LABEL_SP, 1.3f)
                <= HomeExhibit.captionMaxLines(320, 1.3f));
        assertTrue(3 + HomeExhibit.wordCount(cap) + 3
                + HomeExhibit.DOCK_WORDS <= 25);
        // Plaque reserve honours a third DE/XL line and the
        // real XL line height, so caption/dock stay clear.
        int lines = HomeExhibit.plaqueReserveLines(
                "Einheit \u00F6ffnen \u00B7 20 Min.", 320, 1.3f);
        assertTrue(lines >= 2);
        assertTrue(HomeExhibit.plaqueLineDp(1.3f)
                > HomeExhibit.plaqueLineDp(1f));
        assertTrue(HomeExhibit.heroBlockReserveDp(3, 1.3f)
                > HomeExhibit.heroBlockReserveDp(1, 1f));
        assertEquals(22 + HomeExhibit.HERO_PLAQUE_MIN_DP + 18,
                HomeExhibit.heroBlockReserveDp(1, 1f));
        // DE headline: longest word fits whole at 320/XL,
        // type shrinks instead of breaking the compound.
        float sp = HomeExhibit.headlineFitSp(
                "Spielverst\u00E4ndnis w\u00E4chst", 320, 1.3f, 52f);
        assertTrue(sp < 52f && sp >= 24f);
        assertTrue(0.5f * 15 * sp * 1.3f <= 320 - 40 + 1f);
        assertEquals(52f, HomeExhibit.headlineFitSp(
                "See the game.", 411, 1f, 52f), 0.01f);
        // Motion movement by pose (redesign23: settled
        // moves too, short settle).
        assertEquals(18, HomeExhibit.heroMotionDp(
                "home-pose-swap"));
        assertEquals(10, HomeExhibit.heroMotionDp(
                "home-pose-empty"));
        assertEquals(6, HomeExhibit.heroMotionDp(
                "home-pose-settled"));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign22NeverVoidPins() {
        // Ceiling absolute: budget floors at 0, absence
        // caption budgeted whole/short/silent, total
        // above-fold words never past 25 EN+DE.
        assertEquals(0, HomeExhibit.captionWordBudget(
                "one two three four five six seven eight"
                        + " nine ten eleven twelve",
                "thirteen fourteen fifteen sixteen"
                        + " seventeen eighteen"));
        assertEquals(HomeExhibit.heroAbsenceCaption(true),
                HomeExhibit.absenceCaptionWithin(5, true));
        assertEquals("Noch keine Einheit",
                HomeExhibit.absenceCaptionWithin(3, true));
        assertEquals("", HomeExhibit.absenceCaptionWithin(
                2, false));
        String cap = HomeExhibit.heroCaption("",
                "one two three four five six seven eight"
                        + " nine ten eleven",
                "zwoelf dreizehn vierzehn fuenfzehn"
                        + " sechzehn siebzehn", true, 320, 1.3f);
        assertTrue(HomeExhibit.aboveFoldWords(
                "one two three four five six seven eight"
                        + " nine ten eleven", cap,
                "zwoelf dreizehn vierzehn fuenfzehn"
                        + " sechzehn siebzehn") <= 25);
        assertEquals(17, HomeExhibit.aboveFoldWords(
                "See the game.", "Pressing triggers",
                "Start \u00B7 20 min"));
        // Fallback replaces a missing/undecodable photo;
        // ink is label lavender, never gold.
        assertTrue(HomeExhibit.heroFallbackNeeded(0, true));
        assertTrue(HomeExhibit.heroFallbackNeeded(7, false));
        assertTrue(!HomeExhibit.heroFallbackNeeded(7, true));
        assertEquals(HomeExhibit.INK_LABEL,
                HomeExhibit.FALLBACK_INK);
        // Poster short label: long DE first word whole,
        // never cut mid-word at the char budget.
        assertEquals("Gegenpressingausl\u00F6ser",
                MockHome.orbitShortLabel(
                        "Gegenpressingausl\u00F6ser kompakt halten"));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign23NoFalseCaptionPins() {
        // Every pose moves; settled shortest.
        assertTrue(HomeExhibit.heroMotionDp(
                "home-pose-settled") > 0);
        assertTrue(HomeExhibit.heroMotionDp(
                "home-pose-swap")
                > HomeExhibit.heroMotionDp(
                        "home-pose-empty"));
        assertTrue(HomeExhibit.heroMotionDp(
                "home-pose-empty")
                > HomeExhibit.heroMotionDp(
                        "home-pose-settled"));
        // Fallback pitch orientation by plate shape.
        assertTrue(HomeExhibit.fallbackPortrait(411, 700));
        assertTrue(!HomeExhibit.fallbackPortrait(700, 411));
        assertTrue(!HomeExhibit.fallbackPortrait(400, 400));
        // A real title past both budgets is silent,
        // never captioned as no session (EN+DE, both
        // overloads); absence words only for no title.
        String longEn = "one two three four five six"
                + " seven eight nine ten eleven twelve"
                + " thirteen fourteen fifteen sixteen";
        assertEquals("", HomeExhibit.heroCaption(longEn,
                "See the game.", "Start \u00B7 20 min",
                false));
        assertEquals("", HomeExhibit.heroCaption(longEn,
                "See the game.", "Start \u00B7 20 min",
                false, 320, 1.3f));
        String longDe = "Gemeinsames Gegenpressing"
                + " Mannschaft geschlossen vorschieben"
                + " Rueckraum sichern Restverteidigung"
                + " Staffelung Kompaktheit Tiefe Breite";
        assertEquals("", HomeExhibit.heroCaption(longDe,
                "Sieh das Spiel.", "Starten \u00B7 20 Min.",
                true, 320, 1.3f));
        assertEquals(HomeExhibit.heroAbsenceCaption(false),
                HomeExhibit.heroCaption("",
                        "See the game.",
                        "Start \u00B7 20 min", false));
        // Silent caption keeps the ceiling absolute.
        assertTrue(HomeExhibit.aboveFoldWords(
                "See the game.", "",
                "Start \u00B7 20 min") <= 25);
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign24NoInventedWorkPins() {
        // Room 01 hangs real titled work only, capped
        // at the three-entry index; empty stays empty.
        assertEquals(0, HomeExhibit.sessionRowCount(0));
        assertEquals(0, HomeExhibit.sessionRowCount(-2));
        assertEquals(1, HomeExhibit.sessionRowCount(1));
        assertEquals(3, HomeExhibit.sessionRowCount(3));
        assertEquals(3, HomeExhibit.sessionRowCount(9));
        // Head counts what is hung; empty names absence
        // EN+DE, never minutes or a floored step.
        assertEquals("No session yet",
                HomeExhibit.sessionIndexMeta(false, 20, 0));
        assertEquals("Noch keine Einheit",
                HomeExhibit.sessionIndexMeta(true, 20, 0));
        assertEquals("20 min \u00B7 1 step",
                HomeExhibit.sessionIndexMeta(false, 20, 1));
        assertEquals("20 Min. \u00B7 3 Schritte",
                HomeExhibit.sessionIndexMeta(true, 20, 3));
        // Empty-index door names the absence whole EN+DE.
        assertTrue(HomeExhibit.sessionAbsenceLine(false)
                .startsWith("No session planned yet"));
        assertTrue(HomeExhibit.sessionAbsenceLine(true)
                .startsWith("Noch keine Einheit geplant"));
        // Every fallback plate its own tag; hero default.
        assertEquals("home-hero-fallback",
                HomeExhibit.fallbackTag("hero"));
        assertEquals("home-hero-fallback-outgoing",
                HomeExhibit.fallbackTag("outgoing"));
        assertEquals("home-poster-fallback",
                HomeExhibit.fallbackTag("poster"));
        assertEquals("home-absence-empty",
                HomeExhibit.fallbackTag("absence"));
        // Pose agrees with caption/plaque: no titled work
        // poses empty and still moves.
        assertEquals("home-pose-empty",
                HomeExhibit.heroPose(false, true));
        assertTrue(HomeExhibit.heroMotionDp(
                HomeExhibit.heroPose(false, false)) > 0);
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign25HungNumbersNamedDoorsPins() {
        // Row minutes: missing estimates silent, never
        // floored to an invented minute.
        assertEquals(0, HomeExhibit.rowMinutes(0f));
        assertEquals(0, HomeExhibit.rowMinutes(-3f));
        assertEquals(0, HomeExhibit.rowMinutes(Float.NaN));
        assertEquals(0, HomeExhibit.rowMinutes(
                Float.POSITIVE_INFINITY));
        assertEquals(5, HomeExhibit.rowMinutes(4.6f));
        // Head minutes are the hung rows' own sum.
        assertEquals(12, HomeExhibit.hungMinutes(
                5f, 0f, 7f));
        assertEquals(0, HomeExhibit.hungMinutes());
        assertEquals(0, HomeExhibit.hungMinutes(
                (float[]) null));
        // Overflow named whole EN+DE; unproven minutes
        // silent; absence never claims minutes.
        assertEquals("12 min \u00B7 3 of 5 steps",
                HomeExhibit.sessionIndexMeta(
                        false, 12, 3, 5));
        assertEquals("12 Min. \u00B7 3 von 5 Schritten",
                HomeExhibit.sessionIndexMeta(
                        true, 12, 3, 5));
        assertEquals("3 of 5 steps",
                HomeExhibit.sessionIndexMeta(
                        false, 0, 3, 5));
        assertEquals("1 Schritt",
                HomeExhibit.sessionIndexMeta(true, 0, 1));
        assertEquals("No session yet",
                HomeExhibit.sessionIndexMeta(
                        false, 20, 0, 0));
        assertEquals("Open session",
                HomeExhibit.heroAbsencePlaque(false, 0));
        assertEquals("Einheit \u00F6ffnen",
                HomeExhibit.heroAbsencePlaque(true, -1));
        assertEquals("Open session \u00B7 20 min",
                HomeExhibit.heroAbsencePlaque(false, 20));
        // Doors: spoken words never "null", a door is
        // tappable only named with an action.
        assertEquals("5 min: Pressing",
                HomeExhibit.doorWords("5 min", "Pressing"));
        assertEquals("Pressing",
                HomeExhibit.doorWords("", " Pressing "));
        assertEquals("", HomeExhibit.doorWords(null, null));
        assertTrue(HomeExhibit.namedDoor(
                "Pressing", () -> { }));
        assertFalse(HomeExhibit.namedDoor(
                "  ", () -> { }));
        assertFalse(HomeExhibit.namedDoor(
                "Pressing", null));
        // 411 / 320 / XL / 320-DE: above-fold words
        // <=25 EN+DE, caption inside line budget, DE
        // whole words (no hyphen cut in head meta).
        int[] widths = {411, 320, 411, 320};
        float[] scales = {1f, 1f, 1.3f, 1.3f};
        for (int i = 0; i < widths.length; i++) {
            boolean de = i == 3;
            String headline = de ? "Sieh das Spiel."
                    : "See the game.";
            String plaque = HomeExhibit
                    .heroAbsencePlaque(de, 0);
            String caption = HomeExhibit.heroCaption(
                    "", headline, plaque, de,
                    widths[i], scales[i]);
            assertTrue(HomeExhibit.aboveFoldWords(
                    headline, caption, plaque) <= 25);
            assertTrue(HomeExhibit.estimatedLines(
                    caption, Math.max(80, widths[i] - 40
                            - HomeExhibit.MEASURE_DP),
                    HomeExhibit.WALL_LABEL_SP, scales[i])
                    <= HomeExhibit.captionMaxLines(
                            widths[i], scales[i]));
            assertTrue(HomeExhibit.plaqueReserveLines(
                    plaque, widths[i], scales[i]) >= 1);
            assertTrue(HomeExhibit.headlineFitSp(
                    headline, widths[i], scales[i], 52f)
                    >= 24f);
        }
        assertFalse(HomeExhibit.sessionIndexMeta(
                true, 12, 3, 5).contains("-"));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign26NoUnnamedDoorNoNullPins() {
        // Spoken builders never say null, never invent.
        assertEquals("", HomeExhibit.cleanWords(null));
        assertEquals("Pressing",
                HomeExhibit.heroPlaqueCd(null, " Pressing "));
        assertEquals("Start",
                HomeExhibit.heroPlaqueCd("Start", null));
        assertEquals("", HomeExhibit.disclosureLabel(
                " ", false, false));
        assertEquals("", HomeExhibit.disclosureCd(
                null, true, true));
        assertEquals("", HomeExhibit.clubPosition(
                false, 0, 0));
        assertEquals("", HomeExhibit.noteGrounding(
                false, null));
        assertEquals("", HomeExhibit.noteQuestion(
                true, " "));
        assertFalse(HomeExhibit.noteCd(false, null,
                "S", null, true).contains("null"));
        assertEquals("", HomeExhibit.ledgerCd(null,
                java.util.Arrays.asList(null, " ")));
        assertEquals("Axes.",
                HomeExhibit.ledgerCd("Axes", null));
        // Issue numbers only where proven, clamped.
        assertFalse(HomeExhibit.issueMeta(false, 0,
                null, 0, 9, 0).contains("0"));
        assertTrue(HomeExhibit.issueMeta(true, 3,
                "1. Jan.", 20, 9, 4).contains(
                        "4 von 4 Teilen"));
        assertFalse(HomeExhibit.issueDetail(false,
                "lesson", 0, false).contains("0 min"));
        assertFalse(HomeExhibit.issuePartCd(false, 9,
                0, null, false).contains("null"));
        assertEquals("", HomeExhibit.issueResume(
                false, null, 1, 3));
        assertEquals("", HomeExhibit.issueFocus(
                true, " "));
        // Evidence clamped to its total; no total, silent.
        assertEquals("", HomeExhibit.evidenceLine(
                false, 2, 0));
        assertTrue(HomeExhibit.evidenceLine(false, 9, 4)
                .contains("4 of 4"));
        assertFalse(HomeExhibit.insightCd(true, null,
                0, 0).contains("null"));
        assertEquals("TREQUO INTELLIGENCE",
                HomeExhibit.insightLabel(false, null));
        assertEquals(HomeExhibit.decisionLine(false, 0, 0),
                HomeExhibit.decisionLine(false, -2, -1));
        assertEquals("", HomeExhibit.loadLabel(
                false, null, true));
        assertEquals("", HomeExhibit.followLabel(
                false, 0, null, false));
        assertEquals("", HomeExhibit.followCd(
                true, " ", true));
        assertEquals("", HomeExhibit.entryDetail(
                null, null));
        // Orbit doors/headline: untitled is no door,
        // headline never void.
        assertEquals("", MockHome.orbitLabel(null, true));
        assertEquals("", MockHome.orbitLabel(" ", false));
        assertEquals(MockHome.INITIAL_HEADLINE,
                MockHome.orbitHeadline(null, false));
        assertEquals(MockHome.INITIAL_HEADLINE,
                MockHome.orbitHeadline("Pressing", true, null));
        // 411 / 320 / XL / 320-DE: ceiling + DE whole.
        int[] widths = {411, 320, 411, 320};
        float[] scales = {1f, 1f, 1.3f, 1.3f};
        for (int i = 0; i < widths.length; i++) {
            boolean de = i == 3;
            String headline = de ? "Sieh das Spiel."
                    : "See the game.";
            String plaque = HomeExhibit
                    .heroAbsencePlaque(de, 0);
            String caption = HomeExhibit.heroCaption(
                    "", headline, plaque, de,
                    widths[i], scales[i]);
            assertTrue(HomeExhibit.aboveFoldWords(
                    headline, caption, plaque) <= 25);
            assertTrue(HomeExhibit.plaqueReserveLines(
                    plaque, widths[i], scales[i]) >= 1);
            assertTrue(HomeExhibit.headlineFitSp(
                    headline, widths[i], scales[i], 52f)
                    >= 24f);
            assertTrue(HomeExhibit.PLAQUE_MIN_DP >= 48);
            assertTrue(HomeExhibit.HERO_PLAQUE_MIN_DP >= 48);
        }
        assertFalse(HomeExhibit.disclosureLabel(
                "Belege", true, false).contains("-"));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign27CeilingAbsolutePins() {
        // Headline never a void, never past the ceiling.
        assertEquals("Today's work",
                HomeExhibit.heroHeadline(null, false));
        assertEquals("Die heutige Einheit",
                HomeExhibit.heroHeadline("  ", true));
        assertEquals("See the game.",
                HomeExhibit.heroHeadline(
                        " See   the game. ", false));
        String longHeadline = "one two three four five six"
                + " seven eight nine ten eleven twelve"
                + " thirteen";
        assertTrue(HomeExhibit.wordCount(
                HomeExhibit.heroHeadline(longHeadline, false))
                <= HomeExhibit.HEADLINE_MAX_WORDS);
        // Plaque names its state: real work starts even
        // where minutes are unproven; absence only where
        // no work is named; blank resource falls back.
        assertEquals("Start session",
                HomeExhibit.heroPlaqueLabel(
                        false, true, 0, ""));
        assertEquals("Einheit starten",
                HomeExhibit.heroPlaqueLabel(
                        true, true, -5, null));
        assertEquals("Start session \u00B7 20 min",
                HomeExhibit.heroPlaqueLabel(
                        false, true, 20, " "));
        assertEquals("Open session",
                HomeExhibit.heroPlaqueLabel(
                        false, false, 0, "Start session"));
        // Ceiling absolute beside any headline, EN+DE,
        // at 411/320/XL/320-DE geometries.
        int[] widths = {411, 320, 411, 320};
        float[] scales = {1f, 1f, 1.3f, 1.3f};
        for (int i = 0; i < widths.length; i++) {
            boolean de = i == 3;
            String headline = HomeExhibit.heroHeadline(
                    longHeadline, de);
            String plaque = HomeExhibit.heroPlaqueWithin(
                    "a very long resource label with far too"
                            + " many words to hang above"
                            + " the dock at all",
                    headline, de, true);
            String caption = HomeExhibit.heroCaption(
                    "Pressing", headline, plaque, de,
                    widths[i], scales[i]);
            assertTrue(HomeExhibit.aboveFoldWords(
                    headline, caption, plaque) <= 25);
            assertTrue(HomeExhibit.plaqueReserveLines(
                    plaque, widths[i], scales[i]) >= 1);
            assertTrue(HomeExhibit.headlineFitSp(
                    headline, widths[i], scales[i], 52f)
                    >= 24f);
            assertTrue(HomeExhibit.heroMotionDp(
                    HomeExhibit.heroPose(true, false)) > 0);
            assertTrue(HomeExhibit.heroMotionDp(
                    HomeExhibit.heroPose(true, true)) > 0);
            assertTrue(HomeExhibit.heroMotionDp(
                    HomeExhibit.heroPose(false, false)) > 0);
        }
        // Literal null is no words; whitespace collapses.
        assertEquals("", HomeExhibit.cleanWords("null"));
        assertEquals("a b",
                HomeExhibit.cleanWords(" a\n  b "));
        assertEquals("", HomeExhibit.doorWords(
                "null", null));
        assertFalse(HomeExhibit.namedDoor(
                "null", () -> { }));
        assertEquals("Pressing-Analyse",
                MockHome.orbitShortLabel(
                        "  Pressing-Analyse   heute "));
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }

    @Test public void redesign28VisibleDoorNoNullWorkPins() {
        // Literal null is no work, whole or edge-joined;
        // a plain-space title is kept whole.
        assertFalse(HomeExhibit.titled("null"));
        assertFalse(HomeExhibit.titled(" null "));
        assertTrue(HomeExhibit.titled("Pressing"));
        assertEquals("Pressing",
                HomeExhibit.cleanWords("null: Pressing"));
        assertEquals("Pressing",
                HomeExhibit.cleanWords("Pressing \u00B7 null"));
        assertEquals("null hypothesis",
                HomeExhibit.cleanWords("null hypothesis"));
        assertEquals("", HomeExhibit.visibleWords("null"));
        assertEquals("Pressing",
                HomeExhibit.visibleWords(
                        "null \u2014 Pressing"));
        assertEquals(0, HomeExhibit.wordCount("null"));
        // Hero caption never hangs the word null; an
        // absence is named instead, EN+DE.
        assertTrue(HomeExhibit.heroCaption("null",
                "See the game.", "Open session", false)
                .contains("No session"));
        assertTrue(HomeExhibit.heroCaption(
                "null: Pressing", "See the game.",
                "Start session", false).equals("Pressing"));
        assertEquals("Eyebrow",
                HomeExhibit.mastheadLine("null", "Eyebrow"));
        assertEquals("Pressing",
                HomeExhibit.routeDetail(
                        "Lane \u2014 Pressing"));
        assertEquals("", HomeExhibit.routeDetail("null"));
        // Orbit: null topic is no door, headline not void.
        assertEquals("", MockHome.orbitLabel("null", true));
        assertEquals(MockHome.INITIAL_HEADLINE,
                MockHome.orbitHeadline("null", false));
        // Visible door = spoken door + action.
        assertTrue(HomeExhibit.visibleDoor(
                "Pressing", "Pressing", () -> { }));
        assertFalse(HomeExhibit.visibleDoor(
                "", "Pressing", () -> { }));
        assertFalse(HomeExhibit.visibleDoor(
                "null", "Pressing", () -> { }));
        assertFalse(HomeExhibit.visibleDoor(
                "Pressing", "", () -> { }));
        assertFalse(HomeExhibit.visibleDoor(
                "Pressing", "Pressing", null));
        // Measure absolute: non-finite scale is 1.0,
        // plaque reserve uncapped, long DE compound
        // fits whole below the old 24sp floor.
        assertEquals(1f, HomeExhibit.safeFontScale(
                Float.NaN), 0.001f);
        assertEquals(1f, HomeExhibit.safeFontScale(
                Float.POSITIVE_INFINITY), 0.001f);
        assertEquals(HomeExhibit.plaqueLineDp(1f),
                HomeExhibit.plaqueLineDp(Float.NaN));
        String longLabel = "Einheit starten und die"
                + " naechste Spielsituation gemeinsam"
                + " vorbereiten heute";
        assertTrue(HomeExhibit.plaqueReserveLines(
                longLabel, 320, 1.3f) > 4);
        String compound =
                "Spielverstaendnisentwicklung";
        float fit = HomeExhibit.headlineFitSp(
                compound, 320, 1.3f, 52f);
        assertTrue(0.5f * compound.length() * fit * 1.3f
                <= 320 - 40 + 1f);
        // 411 / 320 / XL / 320-DE: ceiling + doors.
        int[] widths = {411, 320, 411, 320};
        float[] scales = {1f, 1f, 1.3f, 1.3f};
        for (int i = 0; i < widths.length; i++) {
            boolean de = i == 3;
            String headline = HomeExhibit.heroHeadline(
                    de ? "Sieh das Spiel."
                            : "See the game.", de);
            String plaque = HomeExhibit.heroPlaqueWithin(
                    HomeExhibit.heroPlaqueLabel(de, true, 0,
                            ""), headline, de, true);
            String caption = HomeExhibit.heroCaption(
                    "null", headline, plaque, de,
                    widths[i], scales[i]);
            assertTrue(HomeExhibit.aboveFoldWords(
                    headline, caption, plaque) <= 25);
            assertTrue(HomeExhibit.plaqueReserveLines(
                    plaque, widths[i], scales[i]) >= 1);
            assertTrue(HomeExhibit.headlineFitSp(
                    headline, widths[i], scales[i], 52f)
                    >= 24f);
            assertTrue(HomeExhibit.PLAQUE_MIN_DP >= 48);
            assertTrue(HomeExhibit.HERO_PLAQUE_MIN_DP >= 48);
        }
        assertEquals(15, HomeExhibit.ROOM_COUNT);
        assertEquals(0, HomeExhibit.PLAQUE_RADIUS_DP);
    }
}
