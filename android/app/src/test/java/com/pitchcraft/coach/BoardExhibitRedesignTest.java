package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Board whole-family redesign (2026-12-30, base 349eeb4e,
 * Board 9/20): rooms under the framed flat pitch speak one
 * plaque grammar. Render assertions for the judge subset:
 * action sheet is a numbered plaque index (no Save pill /
 * tiles / discs), moment link carries no second gold,
 * workflow fields are writing lines, edit/timeline labels
 * and targets survive. Exact labels/handlers are pinned by
 * BoardToolStripTest / BoardQuietChromeTest beside this.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class BoardExhibitRedesignTest {
    @Test public void plaqueGeometryPins() {
        assertEquals(0, BoardExhibit.PLAQUE_RADIUS_DP);
        assertTrue(BoardExhibit.PLAQUE_MIN_DP >= 48);
        assertEquals(44, BoardExhibit.INDEX_NUMERAL_COL_DP);
        assertTrue(BoardExhibit.FIELD_MIN_DP >= 48);
    }

    @Test public void boardRoomsArePlaqueIndexNotBoxes() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        assertEquals("boardpro", a.page);
        int min = Math.round(56 * a.getResources()
                .getDisplayMetrics().density);
        int plaqueActions = 0;
        boolean sheet = false;
        boolean moment = false;
        int workflowFields = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("board-action-sheet".equals(v.getTag())) sheet = true;
            if ("board-plaque-action".equals(v.getTag())) {
                plaqueActions++;
                TextView t = (TextView) v;
                assertTrue("plaque target " + t.getText(),
                        t.getMinimumHeight() >= min);
                assertTrue("plaque hairline " + t.getText(),
                        ((View) t.getParent()).getBackground()
                                instanceof LayerDrawable);
                assertNotEquals("no gold plaque " + t.getText(),
                        PremiumUi.MARK_GOLD, t.getCurrentTextColor());
            }
            if ("board-moment-link".equals(v.getTag())) {
                moment = true;
                assertNotEquals("moment is not a second gold",
                        PremiumUi.MARK_GOLD,
                        ((TextView) v).getCurrentTextColor());
            }
            if (v instanceof EditText
                    && String.valueOf(v.getTag())
                            .startsWith("board-workflow-")
                    && !String.valueOf(v.getTag())
                            .contains("counter")
                    && !"board-workflow-progress".equals(v.getTag())) {
                workflowFields++;
                assertTrue("writing line " + v.getTag(),
                        v.getBackground() instanceof LayerDrawable);
            }
        }
        assertTrue("action sheet present", sheet);
        // Save+Copy+New, 6 exports, 3 scenario, 2 danger.
        assertEquals(14, plaqueActions);
        assertTrue("moment link present", moment);
        assertEquals(7, workflowFields);
        // Numbered section index + surviving room labels.
        for (String label : new String[]{"Scenario", "Export",
                "Phase & template", "Danger zone", "Timeline",
                "Save", "Undo", "Redo", "Number", "Delete",
                "Restart", "Previous phase", "Play",
                "Next phase"}) {
            HubSmokeSupport.nonNull(label,
                    HubSmokeSupport.textButton(a.body, label) != null
                            ? HubSmokeSupport.textButton(a.body, label)
                            : findText(a, label));
        }
    }

    @Test public void deckOrderGoldOnceAndPoseCaption() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int railAt = -1, statusAt = -1, formationAt = -1;
        int goldRailTabs = 0;
        String pose = null;
        int min = Math.round(48 * a.getResources()
                .getDisplayMetrics().density);
        java.util.List<View> all = HubSmokeSupport.all(a.body);
        for (int i = 0; i < all.size(); i++) {
            View v = all.get(i);
            if ("board-rail".equals(v.getTag())) {
                railAt = i;
                LinearLayout rail = (LinearLayout) v;
                assertEquals(4, rail.getChildCount());
                for (int j = 0; j < rail.getChildCount(); j++) {
                    TextView tab = (TextView) rail.getChildAt(j);
                    if (tab.getCurrentTextColor()
                            == PremiumUi.MARK_GOLD) goldRailTabs++;
                    assertTrue("rail tab 48dp " + tab.getText(),
                            tab.getMinimumHeight() >= min);
                }
            }
            if ("board-tool-status".equals(v.getTag())) statusAt = i;
            if ("board-formation-room".equals(v.getTag())) {
                formationAt = i;
            }
            if ("board-phase-caption".equals(v.getTag())) {
                pose = String.valueOf(((TextView) v).getText());
            }
        }
        // Working deck above the fold, formation room below
        // the tool index; gold exactly once, on the rail tab.
        assertTrue("rail before status", railAt >= 0
                && statusAt > railAt);
        assertTrue("formation below tool deck",
                formationAt > statusAt);
        // The formation deck is named (board13): a wall
        // label head, not an anonymous glyph/shape band.
        TextView formationHead = null;
        for (View v : all) {
            if ("board-formation-head".equals(v.getTag())) {
                formationHead = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("formation head", formationHead);
        assertEquals("Formation",
                String.valueOf(formationHead.getText()));
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                formationHead.getAutoSizeTextType());
        assertNotEquals("formation head not gold",
                PremiumUi.MARK_GOLD,
                formationHead.getCurrentTextColor());
        assertEquals("gold once on selected rail tab",
                1, goldRailTabs);
        assertTrue("pose caption names the phase",
                pose != null && pose.startsWith("Phase 1"));
        // Tool index cells: plaque hairline, 48dp, never gold.
        for (String label : new String[]{"Select", "Us",
                "Them", "Erase"}) {
            TextView cell = HubSmokeSupport.nonNull(label,
                    HubSmokeSupport.textButton(a.body, label));
            assertTrue(label + " plaque hairline",
                    cell.getBackground() instanceof LayerDrawable);
            assertTrue(label + " 48dp target",
                    cell.getMinimumHeight() >= min);
            assertNotEquals(label + " not gold",
                    PremiumUi.MARK_GOLD,
                    cell.getCurrentTextColor());
        }
    }

    @Test public void oneRoomIndexUnderTheRope() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        // One continuous numbered index, no restarted
        // numerals: 01 Timeline, 02 Moment, 03 Edit, the
        // sheet 04-07, then 08 Coach K, 09 workflow,
        // 10 Analyse, each exactly once, in order.
        java.util.List<String> rooms = new java.util.ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            String tag = String.valueOf(v.getTag());
            if (tag.startsWith("board-room-")) rooms.add(tag);
        }
        assertEquals(java.util.Arrays.asList("board-room-01",
                "board-room-02", "board-room-03", "board-room-04",
                "board-room-05", "board-room-06", "board-room-07",
                "board-room-08", "board-room-09", "board-room-10"),
                rooms);
        for (String label : new String[]{"Moment", "Edit",
                "Copy", "New", "Coach K", "Analyse"}) {
            HubSmokeSupport.nonNull(label, findText(a, label));
        }
        // Every action room carries the sub-index on the
        // one numeral column: 1.1-1.5 transport, 2.1
        // moment, 3.1-3.4 edit, 4.1-4.3, 5.1-5.6,
        // 6.1-6.3, 7.1-7.2, each exactly once, in tree
        // order (board14: transport words, no glyphs).
        java.util.List<String> indexes = new java.util.ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            String tag = String.valueOf(v.getTag());
            if (tag.startsWith("board-plaque-index-")) {
                indexes.add(tag.substring("board-plaque-index-".length()));
            }
        }
        assertEquals(java.util.Arrays.asList("1.1", "1.2",
                "1.3", "1.4", "1.5", "2.1", "3.1", "3.2", "3.3", "3.4",
                "4.1", "4.2", "4.3",
                "5.1", "5.2", "5.3", "5.4", "5.5", "5.6",
                "6.1", "6.2", "6.3", "7.1", "7.2"), indexes);
    }

    @Test public void formationAndPhaseCellsArePlaqueIndex() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int min = Math.round(48 * a.getResources()
                .getDisplayMetrics().density);
        // Deck + timeline selection grammar is one (board7):
        // formation words, library cell and phase numerals
        // are hairline plaque index cells like the tools,
        // 48dp, never gold; handlers/labels unchanged.
        for (String label : new String[]{"4-3-3",
                "Opponent 4-4-2"}) {
            TextView cell = HubSmokeSupport.nonNull(label,
                    findText(a, label));
            assertTrue(label + " plaque hairline",
                    cell.getBackground() instanceof LayerDrawable);
            assertTrue(label + " 48dp target",
                    cell.getMinimumHeight() >= min);
            assertNotEquals(label + " not gold",
                    PremiumUi.MARK_GOLD,
                    cell.getCurrentTextColor());
        }
        TextView phase = null;
        TextView library = null;
        TextView caption = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            String cd = String.valueOf(v.getContentDescription());
            if (cd.startsWith("Phase 1 / ")) phase = (TextView) v;
            if ("board-library".equals(v.getTag())) {
                library = (TextView) v;
            }
            if ("board-phase-caption".equals(v.getTag())) {
                caption = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("phase 1 cell", phase);
        assertTrue("phase plaque hairline",
                phase.getBackground() instanceof LayerDrawable);
        assertTrue("phase 48dp target",
                phase.getMinimumHeight() >= min);
        assertNotEquals("phase not gold", PremiumUi.MARK_GOLD,
                phase.getCurrentTextColor());
        HubSmokeSupport.nonNull("library cell", library);
        assertTrue("library plaque hairline",
                library.getBackground() instanceof LayerDrawable);
        HubSmokeSupport.nonNull("phase caption", caption);
        assertEquals("caption on numeral column",
                Math.round(BoardExhibit.INDEX_NUMERAL_COL_DP
                        * a.getResources().getDisplayMetrics().density),
                caption.getPaddingLeft());
    }

    @Test public void railAndCaptionsAreWallLabelGrammar() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int gold = 0;
        TextView status = null;
        TextView caption = null;
        TextView progress = null;
        TextView more = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("board-rail".equals(v.getTag())) {
                LinearLayout rail = (LinearLayout) v;
                for (int j = 0; j < rail.getChildCount(); j++) {
                    TextView tab = (TextView) rail.getChildAt(j);
                    // Every tab is a hairline index cell
                    // (board8), start-aligned on the deck
                    // inset; gold word exactly once.
                    assertTrue("rail hairline " + tab.getText(),
                            tab.getBackground()
                                    instanceof LayerDrawable);
                    assertTrue("rail start-aligned " + tab.getText(),
                            (tab.getGravity()
                                    & android.view.Gravity.START) != 0);
                    assertEquals("rail autosize " + tab.getText(),
                            1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                            tab.getAutoSizeTextType());
                    if (tab.getCurrentTextColor()
                            == PremiumUi.MARK_GOLD) gold++;
                }
            }
            if ("board-tool-status".equals(v.getTag())) {
                status = (TextView) v;
            }
            if ("board-phase-caption".equals(v.getTag())) {
                caption = (TextView) v;
            }
            if ("board-workflow-progress".equals(v.getTag())) {
                progress = (TextView) v;
            }
            if ("board-formation-more".equals(v.getTag())) {
                more = (TextView) v;
            }
        }
        assertEquals("gold once on selected rail tab", 1, gold);
        // Captions are DIP-capped wall labels, not SP sans:
        // autosize uniform on status/pose/progress, status
        // on the 8dp deck inset under the rail words.
        HubSmokeSupport.nonNull("tool status", status);
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                status.getAutoSizeTextType());
        assertEquals(Math.round(8 * a.getResources()
                        .getDisplayMetrics().density),
                status.getPaddingLeft());
        HubSmokeSupport.nonNull("pose caption", caption);
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                caption.getAutoSizeTextType());
        HubSmokeSupport.nonNull("workflow progress", progress);
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                progress.getAutoSizeTextType());
        // Formation scroll cue, when the strip mode shows
        // it, is a hairline index cell like the words.
        if (more != null) {
            assertTrue("formation cue hairline",
                    more.getBackground() instanceof LayerDrawable);
            assertNotEquals("formation cue not gold",
                    PremiumUi.MARK_GOLD, more.getCurrentTextColor());
        }
    }


    @Test public void numeralGlyphAndStateGrammar() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int gold = 0;
        int numerals = 0;
        TextView phaseTime = null;
        TextView library = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            String tag = String.valueOf(v.getTag());
            if (tag.startsWith("board-plaque-index-")) {
                numerals++;
                TextView num = (TextView) v;
                // One DIP numeral grammar (board9): autosize
                // uniform, silent, never gold.
                assertEquals("numeral autosize " + tag,
                        1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                        num.getAutoSizeTextType());
                assertEquals("numeral silent " + tag,
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                        num.getImportantForAccessibility());
                assertNotEquals("numeral not gold " + tag,
                        PremiumUi.MARK_GOLD,
                        num.getCurrentTextColor());
            }
            if ("board-phase-time".equals(tag)) {
                phaseTime = (TextView) v;
            }
            if ("board-library".equals(tag)) {
                library = (TextView) v;
            }
            if ("board-rail".equals(tag)) {
                LinearLayout rail = (LinearLayout) v;
                for (int j = 0; j < rail.getChildCount(); j++) {
                    if (((TextView) rail.getChildAt(j))
                            .getCurrentTextColor()
                            == PremiumUi.MARK_GOLD) gold++;
                }
            }
        }
        assertEquals(24, numerals);
        HubSmokeSupport.nonNull("phase time numeral", phaseTime);
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                phaseTime.getAutoSizeTextType());
        // Glyph cell centred like the formation chevron.
        HubSmokeSupport.nonNull("library glyph cell", library);
        assertTrue("library word centred",
                (library.getGravity()
                        & android.view.Gravity.CENTER_HORIZONTAL) != 0);
        // No glyph-only controls (board14): library,
        // back and transport read as words; moment row
        // is a labelled doorway to the same sheet.
        assertEquals("Library", String.valueOf(library.getText()));
        TextView back = null, momentEdit = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("board-back".equals(v.getTag())) back = (TextView) v;
            if ("board-moment-edit".equals(v.getTag())) {
                momentEdit = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("back word", back);
        assertTrue("back reads as a word",
                String.valueOf(back.getText()).contains("Back"));
        assertNotEquals("back not gold", PremiumUi.MARK_GOLD,
                back.getCurrentTextColor());
        HubSmokeSupport.nonNull("moment edit", momentEdit);
        View momentRow = (View) momentEdit.getParent();
        assertTrue("moment row doorway clickable",
                momentRow.isClickable());
        // One TalkBack stop (board15): the doorway row is
        // touch-only; the Edit word is the spoken action.
        assertEquals("moment row not a second stop",
                View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                momentRow.getImportantForAccessibility());
        assertTrue("moment edit spoken",
                String.valueOf(momentEdit.getContentDescription())
                        .length() > 1);
        for (String label : new String[]{"Previous phase",
                "Play", "Next phase", "+ Phase"}) {
            TextView cell = HubSmokeSupport.nonNull(label,
                    findText(a, label));
            assertNotEquals(label + " not gold",
                    PremiumUi.MARK_GOLD,
                    cell.getCurrentTextColor());
        }
        // Gold exactly once, on the selected rail tab; the
        // dead gold helpers are gone, no second gold spot.
        assertEquals("gold once", 1, gold);
        // Disabled edit words read muted at full alpha, not
        // cream-but-dead; enabled words stay cream.
        for (String label : new String[]{"Undo", "Redo",
                "Number", "Delete"}) {
            TextView cell = HubSmokeSupport.nonNull(label,
                    HubSmokeSupport.textButton(a.body, label));
            assertEquals(label + " full alpha", 1f,
                    cell.getAlpha(), 0.001f);
            assertEquals(label + " ink follows enabled state",
                    cell.isEnabled() ? PremiumUi.CREAM
                            : ProToolUi.muted(),
                    cell.getCurrentTextColor());
        }
        // Speed speaks the same state grammar (board12):
        // ink follows enabled, full alpha, never gold.
        TextView speed = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof TextView && "Playback speed".equals(
                    String.valueOf(v.getContentDescription()))) {
                speed = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("speed cell", speed);
        assertEquals("speed full alpha", 1f, speed.getAlpha(), 0.001f);
        assertEquals("speed ink follows enabled state",
                speed.isEnabled() ? PremiumUi.CREAM
                        : ProToolUi.muted(),
                speed.getCurrentTextColor());
    }

    @Test public void selectableCellsSpeakTheirState() {
        // Board15 state grammar: rail, tool, formation and
        // phase cells carry isSelected and speak context +
        // ", selected" when on; sheet words are words, no
        // glyph labels survive.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int railSelected = 0, toolSelected = 0;
        int formationSelected = 0, phaseSelected = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            String cd = String.valueOf(v.getContentDescription());
            if ("board-rail".equals(v.getTag())) {
                LinearLayout rail = (LinearLayout) v;
                for (int j = 0; j < rail.getChildCount(); j++) {
                    TextView tab = (TextView) rail.getChildAt(j);
                    if (tab.isSelected()) {
                        railSelected++;
                        assertTrue("rail speaks selected",
                                String.valueOf(tab
                                        .getContentDescription())
                                        .endsWith(", selected"));
                    }
                }
            }
            if (v instanceof TextView
                    && java.util.Arrays.asList("Select", "Us",
                            "Them", "Erase").contains(
                            String.valueOf(((TextView) v)
                                    .getText()))
                    && v.isSelected()) {
                toolSelected++;
                assertTrue("tool speaks selected",
                        cd.endsWith(", selected"));
            }
            if (v instanceof TextView
                    && String.valueOf(((TextView) v).getText())
                            .matches("[0-9]-[0-9].*")
                    && v.isSelected()) {
                formationSelected++;
                assertTrue("formation speaks selected",
                        cd.endsWith(", selected"));
            }
            if (cd.startsWith("Phase ") && v.isSelected()) {
                phaseSelected++;
                assertTrue("phase speaks selected",
                        cd.endsWith(", selected"));
            }
            if ("board-plaque-action".equals(v.getTag())) {
                assertTrue("plaque word not glyph",
                        String.valueOf(((TextView) v).getText())
                                .length() > 1);
            }
        }
        assertEquals("one rail tab selected", 1, railSelected);
        assertEquals("one tool selected", 1, toolSelected);
        assertTrue("at most one formation selected",
                formationSelected <= 1);
        assertEquals("one phase selected", 1, phaseSelected);
    }

    @Test public void libraryRoomIsPlaqueGrammar() {
        // Board10: scenario library joins the plaque index --
        // DIP wall-label title/empty, word-action Close (no SP
        // re-size over the cap), 48dp target, gold nowhere.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        TextView library = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("board-library".equals(v.getTag())) library = (TextView) v;
        }
        HubSmokeSupport.nonNull("library cell", library);
        library.performClick();
        android.app.Dialog dialog = org.robolectric.shadows
                .ShadowDialog.getLatestDialog();
        assertTrue("library dialog", dialog != null);
        java.util.List<View> room = new java.util.ArrayList<>();
        collect(dialog.getWindow().getDecorView(), room);
        TextView title = null, close = null, empty = null;
        int gold = 0;
        for (View v : room) {
            String tag = String.valueOf(v.getTag());
            if ("board-library-title".equals(tag)) title = (TextView) v;
            if ("board-library-close".equals(tag)) close = (TextView) v;
            if ("board-library-empty".equals(tag)) empty = (TextView) v;
            if (v instanceof TextView && ((TextView) v)
                    .getCurrentTextColor() == PremiumUi.MARK_GOLD) gold++;
        }
        HubSmokeSupport.nonNull("library title", title);
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                title.getAutoSizeTextType());
        HubSmokeSupport.nonNull("library close", close);
        assertEquals("Close", String.valueOf(close.getText()));
        assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                close.getAutoSizeTextType());
        assertTrue("close 48dp", close.getMinimumHeight() >= Math.round(
                48 * a.getResources().getDisplayMetrics().density));
        assertNotEquals("close not gold", PremiumUi.MARK_GOLD,
                close.getCurrentTextColor());
        // Empty state is a wall label, not SP sans body text;
        // a seeded library instead shows numeral index rows.
        if (empty != null) {
            assertEquals(1 /* AUTOSIZE_TEXT_TYPE_UNIFORM */,
                    empty.getAutoSizeTextType());
            assertTrue(String.valueOf(empty.getText())
                    .startsWith("Nothing saved yet"));
            // Empty library carries an indexed next step
            // (board12), not caption + Close alone.
            boolean nextStep = false;
            for (View v : room) {
                if ("board-plaque-index-01".equals(
                        String.valueOf(v.getTag()))) nextStep = true;
                if (v instanceof TextView && "Back to the board"
                        .equals(String.valueOf(
                                ((TextView) v).getText()))) {
                    assertNotEquals("next step not gold",
                            PremiumUi.MARK_GOLD,
                            ((TextView) v).getCurrentTextColor());
                }
            }
            assertTrue("empty library next step indexed", nextStep);
        }
        assertEquals("gold nowhere in library", 0, gold);
        dialog.dismiss();
    }

    @Test public void writingLinesAndGameModelWords() {
        // Board11: workflow fields speak the DIP writing
        // voice (17dp, not SP doubled at XL), hairline
        // below, cream ink; game-model choice words are
        // EN+DE while the stored phase stays canonical EN.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int fields = 0;
        float wantPx = 17 * a.getResources()
                .getDisplayMetrics().density;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof EditText
                    && String.valueOf(v.getTag())
                            .startsWith("board-workflow-")
                    && !String.valueOf(v.getTag())
                            .contains("counter")) {
                fields++;
                EditText field = (EditText) v;
                assertEquals("writing line DIP " + v.getTag(),
                        wantPx, field.getTextSize(), 0.6f);
                assertEquals("writing line cream " + v.getTag(),
                        PremiumUi.CREAM,
                        field.getCurrentTextColor());
                assertTrue("writing line hairline " + v.getTag(),
                        field.getBackground()
                                instanceof LayerDrawable);
            }
        }
        assertEquals(7, fields);
        assertEquals("Build-up", TacticalBoardTools
                .gameModelPhaseLabel("Build-up", false));
        assertEquals("Spielaufbau", TacticalBoardTools
                .gameModelPhaseLabel("Build-up", true));
        assertEquals("Angriffsspiel", TacticalBoardTools
                .gameModelPhaseLabel("Attacking play", true));
        assertEquals("Verteidigen", TacticalBoardTools
                .gameModelPhaseLabel("Defending", true));
        assertEquals("Umschalten", TacticalBoardTools
                .gameModelPhaseLabel("Transitions", true));
        // Pose caption never repeats the default phase name.
        TextView caption = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("board-phase-caption".equals(v.getTag())) {
                caption = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("phase caption", caption);
        assertTrue("pose has no duplicated default name",
                !String.valueOf(caption.getText())
                        .contains("\u00b7 Phase "));
    }

    @Test public void wholePlaqueIsTheTouchSurface() {
        // Board16: every plaque row (sheet, transport,
        // edit) is one touch doorway -- numeral column
        // included -- while the word stays the single
        // TalkBack stop; disabled words disable their row;
        // workflow stage heads focus their writing line.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        int plaqueRows = 0;
        int workflowHeads = 0;
        View firstHead = null;
        EditText firstField = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("board-plaque-action".equals(v.getTag())) {
                View row = (View) v.getParent();
                assertTrue("plaque row doorway " + ((TextView) v).getText(),
                        row.isClickable());
                assertEquals("plaque row one stop "
                                + ((TextView) v).getText(),
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                        row.getImportantForAccessibility());
                assertTrue("plaque row not focusable",
                        !row.isFocusable());
                assertTrue("plaque word spoken stop",
                        v.isClickable()
                                && String.valueOf(
                                        v.getContentDescription())
                                        .length() > 1);
                plaqueRows++;
            }
            String tag = String.valueOf(v.getTag());
            if (tag.startsWith("board-workflow-head-")) {
                workflowHeads++;
                assertTrue("stage head doorway " + tag,
                        v.isClickable());
                assertEquals("stage head one stop " + tag,
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                        v.getImportantForAccessibility());
                if (firstHead == null) firstHead = v;
            }
            if ("board-workflow-problem".equals(tag)) {
                firstField = (EditText) v;
            }
        }
        assertEquals(14, plaqueRows);
        assertEquals(7, workflowHeads);
        // Disabled edit/transport words disable the row.
        for (String label : new String[]{"Undo", "Redo",
                "Number", "Delete", "Previous phase",
                "Next phase", "Restart"}) {
            TextView cell = HubSmokeSupport.nonNull(label,
                    HubSmokeSupport.textButton(a.body, label));
            View row = (View) cell.getParent();
            assertEquals(label + " row follows word",
                    cell.isEnabled(), row.isClickable());
            assertEquals(label + " row enabled follows word",
                    cell.isEnabled(), row.isEnabled());
        }
        HubSmokeSupport.nonNull("first stage head", firstHead);
        HubSmokeSupport.nonNull("first workflow field", firstField);
        firstHead.performClick();
        assertTrue("stage head focuses its field",
                firstField.isFocused());
    }

    @Test public void stateReadableAndNoDeadCue() {
        // Board17: workflow index shows written state
        // (cream numeral + spoken state, EN), and the
        // formation cue is never a dead "More": visible
        // cue words match their spoken direction, a
        // hidden cue hides its fade with it.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        EditText problem = null;
        TextView problemNum = null;
        TextView more = null;
        View fade = null;
        int fields = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            String tag = String.valueOf(v.getTag());
            if (v instanceof EditText
                    && tag.startsWith("board-workflow-")
                    && !tag.contains("counter")
                    && !tag.contains("head")
                    && !"board-workflow-progress".equals(tag)) {
                fields++;
                String cd = String.valueOf(
                        v.getContentDescription());
                assertTrue("field speaks state " + tag,
                        cd.endsWith(", empty")
                                || cd.endsWith(", written"));
                if ("board-workflow-problem".equals(tag)) {
                    problem = (EditText) v;
                }
            }
            if ("board-workflow-index-problem".equals(tag)) {
                problemNum = (TextView) v;
            }
            if ("board-formation-more".equals(tag)) {
                more = (TextView) v;
            }
            if ("board-formation-fade".equals(tag)) fade = v;
        }
        assertEquals(7, fields);
        HubSmokeSupport.nonNull("problem field", problem);
        HubSmokeSupport.nonNull("problem numeral", problemNum);
        assertNotEquals("numeral never gold",
                PremiumUi.MARK_GOLD,
                problemNum.getCurrentTextColor());
        problem.setText("Pressing trap on the left");
        assertTrue("written spoken",
                String.valueOf(problem.getContentDescription())
                        .endsWith(", written"));
        assertEquals("written numeral cream",
                PremiumUi.CREAM,
                problemNum.getCurrentTextColor());
        problem.setText("");
        assertTrue("empty spoken",
                String.valueOf(problem.getContentDescription())
                        .endsWith(", empty"));
        assertNotEquals("empty numeral not cream",
                PremiumUi.CREAM,
                problemNum.getCurrentTextColor());
        if (more != null) {
            if (more.getVisibility() == View.VISIBLE) {
                String word = String.valueOf(more.getText());
                String cd = String.valueOf(
                        more.getContentDescription());
                assertTrue("cue word/direction agree",
                        ("More".equals(word)
                                && "More formations".equals(cd))
                        || ("Start".equals(word)
                                && "Back to the first formations"
                                        .equals(cd)));
                assertTrue("cue clickable", more.isClickable());
            } else {
                assertTrue("hidden cue hides fade",
                        fade == null
                                || fade.getVisibility()
                                        != View.VISIBLE);
            }
        }
    }

    @Test public void timelineTruthNoDeadTransport() {
        // Board18: transport rows enable exactly when a
        // tap would move the pose and speak the boundary
        // reason; the phase strip carries the same
        // state-aware cue as formations and speaks coach
        // phase names; gold stays on the rail tab only.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        PitchBoardView board = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        while (board.phaseCount() < 3) {
            HubSmokeSupport.nonNull("add phase",
                    findText(a, "+ Phase")).performClick();
        }
        // Adding phases lands on the last one.
        assertEquals(2, board.activePhase());
        TextView prev = HubSmokeSupport.nonNull("prev",
                findText(a, "Previous phase"));
        TextView next = HubSmokeSupport.nonNull("next",
                findText(a, "Next phase"));
        TextView restart = HubSmokeSupport.nonNull("restart",
                findText(a, "Restart"));
        assertTrue("prev live at last phase", prev.isEnabled());
        assertTrue("next dead at last phase", !next.isEnabled());
        assertTrue("next speaks reason",
                String.valueOf(next.getContentDescription())
                        .endsWith(", last phase"));
        assertTrue("restart live at last phase",
                restart.isEnabled());
        assertNotEquals("next never gold",
                PremiumUi.MARK_GOLD, next.getCurrentTextColor());
        // Named phase is spoken in the strip index.
        board.renamePhase("Pressing trap");
        boolean namedSpoken = false;
        boolean selectedSpoken = false;
        TextView phaseMore = null;
        View phaseFade = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            String cd = String.valueOf(v.getContentDescription());
            if (cd.contains("Pressing trap")) namedSpoken = true;
            if (cd.startsWith("Phase 3 of 3")
                    && cd.endsWith(", selected")) {
                selectedSpoken = true;
            }
            if ("board-phase-more".equals(v.getTag())) {
                phaseMore = (TextView) v;
            }
            if ("board-phase-fade".equals(v.getTag())) {
                phaseFade = v;
            }
        }
        assertTrue("phase name spoken in strip", namedSpoken);
        assertTrue("selected phase spoken with count",
                selectedSpoken);
        HubSmokeSupport.nonNull("phase cue present", phaseMore);
        if (phaseMore.getVisibility() == View.VISIBLE) {
            String word = String.valueOf(phaseMore.getText());
            String cd = String.valueOf(
                    phaseMore.getContentDescription());
            assertTrue("phase cue word/direction agree",
                    ("More".equals(word)
                            && "More phases".equals(cd))
                    || ("Start".equals(word)
                            && "Back to the first phases"
                                    .equals(cd)));
        } else {
            assertTrue("hidden phase cue hides fade",
                    phaseFade == null
                            || phaseFade.getVisibility()
                                    != View.VISIBLE);
        }
        // Step to the middle: both directions live and
        // name their destination phase (board26); then
        // to the start: Previous and Restart read dead
        // with their reasons.
        prev.performClick();
        assertEquals(1, board.activePhase());
        assertTrue("prev live mid-sequence", prev.isEnabled());
        assertTrue("next live mid-sequence", next.isEnabled());
        assertEquals("Previous phase, Phase 1 of 3",
                String.valueOf(prev.getContentDescription()));
        prev.performClick();
        assertEquals(0, board.activePhase());
        assertTrue("prev dead at first phase", !prev.isEnabled());
        assertTrue("prev speaks reason",
                String.valueOf(prev.getContentDescription())
                        .endsWith(", first phase"));
        assertTrue("restart dead at start", !restart.isEnabled());
        assertTrue("restart speaks reason",
                String.valueOf(restart.getContentDescription())
                        .contains("already at the first phase"));
        assertTrue("next live at first phase", next.isEnabled());
        // Disabled words disable their plaque doorways.
        assertEquals("prev row follows word", prev.isEnabled(),
                ((View) prev.getParent()).isClickable());
        assertEquals("restart row follows word",
                restart.isEnabled(),
                ((View) restart.getParent()).isClickable());
    }

    @Test public void motionContinuousNoJumpCut() {
        // Board19: mirror motion seq board-step failed
        // firstMid=23.75 midLast=0.0 (jump cut, then still).
        // Entry: the exhibit stage carries the reveal tag
        // and transform-only motion; stepping glides the
        // pose continuously to its destination, boundary
        // truth reads the destination while travelling,
        // gold stays on the rail tab only.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        PitchBoardView board = null;
        View stage = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-exhibit-stage".equals(v.getTag())) {
                stage = v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("exhibit stage", stage);
        while (board.phaseCount() < 3) {
            HubSmokeSupport.nonNull("add phase",
                    findText(a, "+ Phase")).performClick();
        }
        board.selectPhase(0);
        TextView next = HubSmokeSupport.nonNull("next",
                findText(a, "Next phase"));
        next.performClick();
        assertTrue("step glides", board.isGliding());
        assertEquals("destination active at once",
                1, board.activePhase());
        assertTrue("pose between phases",
                board.playbackPosition() < 1f);
        // Rapid second step retargets from destination.
        next.performClick();
        assertEquals(2, board.glideTarget());
        TextView nextAfter = HubSmokeSupport.nonNull("next",
                findText(a, "Next phase"));
        assertTrue("next dead at destination",
                !nextAfter.isEnabled());
        assertTrue(String.valueOf(
                nextAfter.getContentDescription())
                .endsWith(", last phase"));
        board.finishPhaseGlide();
        assertEquals(2f, board.playbackPosition(), 0.0001f);
        assertTrue("editing unlocked after glide",
                !board.isPlaybackPoseShown());
    }

    @Test public void poseMorphNoTeleportOnReplace() {
        // Board20: formation/undo/redo/library/import
        // teleported every marker; entry reveal could
        // burn before attach (train74 exhibit-reveal
        // jump cut). Now the pose travels and the room
        // reveal starts on the first attached frame.
        MainActivity a = HubSmokeSupport.boot();
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .ANIMATOR_DURATION_SCALE, 1f);
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .TRANSITION_ANIMATION_SCALE, 1f);
        a.showPage("board");
        PitchBoardView board = null;
        View stage = null;
        View plaqueTitle = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-exhibit-stage".equals(v.getTag())) {
                stage = v;
            }
            if ("board-plaque-title-room".equals(v.getTag())) {
                plaqueTitle = v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("exhibit stage", stage);
        HubSmokeSupport.nonNull("plaque title room",
                plaqueTitle);
        // Reveal has not settled before attach/first
        // frame: the room is still travelling or lit
        // only part-way, never a settled jump cut.
        assertTrue("reveal in progress at entry",
                stage.getAlpha() < 1f
                        || plaqueTitle.getAlpha() < 1f);
        // Formation replace travels, destination stored
        // at once, editing intent lands it.
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        assertTrue("formation morphs", board.isMorphing());
        assertEquals("destination phase stored", 0,
                board.activePhase());
        assertTrue("pose shown while travelling",
                board.isPlaybackPoseShown());
        board.finishPoseMorph();
        assertTrue("morph landed", !board.isMorphing());
        assertTrue("editing unlocked after morph",
                !board.isPlaybackPoseShown());
        // Undo and redo travel too, never teleport.
        assertTrue("undo available", board.canUndo());
        assertTrue(board.undo());
        assertTrue("undo morphs", board.isMorphing());
        board.finishPoseMorph();
        assertTrue(board.redo());
        assertTrue("redo morphs", board.isMorphing());
        board.finishPoseMorph();
        // Re-applying the same pose does not fake motion.
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        assertTrue("identical pose holds still",
                !board.isMorphing());
    }

    @Test public void nothingVanishesOrSnaps() {
        // Board21: clear/delete/new used to vanish the
        // pose in one frame (morph skipped empty sides),
        // doodles dropped out of every blend, TalkBack
        // scroll swapped phases instantly, settle snapped
        // from the blend, and the rooms below the plaque
        // arrived settled while the artwork still lit.
        MainActivity a = HubSmokeSupport.boot();
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .ANIMATOR_DURATION_SCALE, 1f);
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .TRANSITION_ANIMATION_SCALE, 1f);
        a.showPage("board");
        PitchBoardView board = null;
        View timelineRoom = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-timeline-room".equals(v.getTag())) {
                timelineRoom = v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("timeline room",
                timelineRoom);
        assertTrue("lower rooms still lighting",
                timelineRoom.getAlpha() < 1f
                        || timelineRoom.getTranslationY() > 0f);
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        board.finishPoseMorph();
        // Clear fade-travels; stored board empty at once.
        board.clearBoard();
        assertTrue("clear travels, not vanishes",
                board.isMorphing());
        assertEquals("stored pose empty at once", 0,
                board.snapshot().optJSONArray("phases")
                        .optJSONObject(0)
                        .optJSONArray("objects").length());
        board.finishPoseMorph();
        assertTrue("editing unlocked after clear",
                !board.isPlaybackPoseShown());
        // Undo of the clear fades back in from empty.
        assertTrue(board.undo());
        assertTrue("undo from empty travels",
                board.isMorphing());
        board.finishPoseMorph();
        // Delete-phase travels to the surviving pose.
        board.addPhase();
        board.clearBoard();
        board.finishPoseMorph();
        board.deletePhase();
        assertTrue("delete-phase travels",
                board.isMorphing());
        assertEquals(1, board.phaseCount());
        board.finishPoseMorph();
        // Doodles ride blends instead of dropping out.
        org.json.JSONArray strokes =
                new org.json.JSONArray().put(
                        new org.json.JSONObject());
        assertEquals(1, PitchFrameBlender
                .crossfadeDoodles(strokes, null, 0.5f)
                .length());
        assertEquals(1, PitchFrameBlender
                .crossfadeDoodles(null, strokes, 0.5f)
                .length());
        // TalkBack scroll glides like the step buttons,
        // destination active and spoken at once.
        board.addPhase();
        board.selectPhase(1);
        assertTrue(board.selectNextObject(true));
        assertTrue(board.nudgeSelected(5, 0));
        board.selectPhase(0);
        assertTrue(board.performAccessibilityAction(
                android.view.accessibility
                        .AccessibilityNodeInfo
                        .ACTION_SCROLL_FORWARD, null));
        assertEquals("destination active at once", 1,
                board.activePhase());
        assertTrue("TalkBack scroll glides",
                board.isGliding());
        board.finishPhaseGlide();
        // Settle travels from the shown blend.
        board.seekPlayback(0.5f);
        board.settlePlayback();
        assertEquals(1, board.activePhase());
        assertTrue("settle travels, not snaps",
                board.isMorphing());
        board.finishPoseMorph();
        assertTrue("editing unlocked after settle",
                !board.isPlaybackPoseShown());
    }

    @Test public void restartAndLoopTravelNotTeleport()
            throws Exception {
        // Board22: Play from the last phase snapped to
        // phase 1, a looping sequence snapped end->start,
        // and rooms 08-11 arrived settled while the rest
        // of the room was still lighting. Restart/loop
        // now travel through the pose blend and the
        // reveal finishes the whole room.
        MainActivity a = HubSmokeSupport.boot();
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .ANIMATOR_DURATION_SCALE, 1f);
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .TRANSITION_ANIMATION_SCALE, 1f);
        a.showPage("board");
        PitchBoardView board = null;
        View coachRoom = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-room-08".equals(v.getTag())) {
                coachRoom = v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("coach room", coachRoom);
        assertTrue("final rooms still lighting",
                coachRoom.getAlpha() < 1f
                        || coachRoom.getTranslationY() > 0f);
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        board.finishPoseMorph();
        while (board.phaseCount() < 3) board.addPhase();
        // Last pose differs from the first, so a restart
        // has somewhere to travel from.
        board.selectPhase(2);
        assertTrue(board.selectNextObject(true));
        assertTrue(board.nudgeSelected(5, 0));
        // Play from the last phase travels home first,
        // position truth still at the last phase.
        assertTrue(board.play());
        assertTrue("restart travels, not teleports",
                board.isRestartTravelling());
        assertEquals(0, board.restartTarget());
        assertTrue(board.isPlaying());
        assertEquals(2f, board.playbackPosition(), 0.0001f);
        board.finishRestartTravel();
        assertEquals(0f, board.playbackPosition(), 0.0001f);
        assertTrue("playing after restart lands",
                board.isPlaying());
        board.pausePlayback();
        assertTrue(!board.isPlaying());
        // A looping sequence travels end->start as one
        // more segment instead of snapping to phase 1.
        board.setLoop(true);
        board.seekPlayback(1.99f);
        assertTrue(board.play());
        java.lang.reflect.Field f = PitchBoardView.class
                .getDeclaredField("lastFrameNanos");
        f.setAccessible(true);
        f.setLong(board,
                System.nanoTime() - 5_000_000_000L);
        java.lang.reflect.Method t = PitchBoardView.class
                .getDeclaredMethod("tick");
        t.setAccessible(true);
        t.invoke(board);
        assertTrue("loop travels, not teleports",
                board.isRestartTravelling());
        assertTrue(board.isPlaying());
        assertTrue("position not snapped to start",
                board.playbackPosition() > 1.5f);
        board.finishRestartTravel();
        assertEquals(0f, board.playbackPosition(), 0.0001f);
        assertTrue(board.isPlaying());
        board.pausePlayback();
        board.setLoop(false);
    }

    @Test public void crossfadeAndRoomOrderNotTeleport()
            throws Exception {
        // Board23: unmatched markers popped at the blend
        // midpoint, delete/nudge/place teleported, room
        // 10's panels rendered below room 11, and the
        // entry wall arrived settled. Crossfade in
        // place, accessible edits travel, panels adopted
        // in index order, entry lights with the room.
        org.json.JSONArray from = new org.json.JSONArray()
                .put(new org.json.JSONObject()
                        .put("type", "player").put("team", "us")
                        .put("label", "1").put("x", 10)
                        .put("y", 30))
                .put(new org.json.JSONObject()
                        .put("type", "player").put("team", "us")
                        .put("label", "2").put("x", 20)
                        .put("y", 30));
        org.json.JSONArray to = new org.json.JSONArray()
                .put(new org.json.JSONObject()
                        .put("type", "player").put("team", "us")
                        .put("label", "1").put("x", 30)
                        .put("y", 30))
                .put(new org.json.JSONObject()
                        .put("type", "player").put("team", "us")
                        .put("label", "3").put("x", 40)
                        .put("y", 30));
        org.json.JSONArray mid = PitchFrameBlender
                .crossfadeObjects(from, to, 0.5f);
        assertEquals("union, no midpoint swap", 3,
                mid.length());
        assertEquals("matched travels", 20.0,
                mid.optJSONObject(0).optDouble("x"), 0.001);
        assertEquals(1.0, mid.optJSONObject(0)
                .optDouble("alpha"), 0.001);
        assertEquals("leaving fades", 0.5,
                mid.optJSONObject(1).optDouble("alpha"),
                0.001);
        assertEquals("entering fades", 0.5,
                mid.optJSONObject(2).optDouble("alpha"),
                0.001);
        assertTrue("stored poses never written",
                !from.optJSONObject(0).has("alpha")
                        && !to.optJSONObject(0).has("alpha"));
        org.json.JSONArray strokes =
                new org.json.JSONArray().put(
                        new org.json.JSONObject()
                                .put("x", new org.json.JSONArray()
                                        .put(1)));
        assertEquals("identical doodles stay whole", 1,
                PitchFrameBlender.crossfadeDoodles(
                        strokes, strokes, 0.5f).length());
        assertEquals("changed doodles crossfade", 2,
                PitchFrameBlender.crossfadeDoodles(
                        strokes, new org.json.JSONArray()
                                .put(new org.json.JSONObject()
                                        .put("x",
                                                new org.json.JSONArray()
                                                        .put(2))),
                        0.5f).length());

        MainActivity a = HubSmokeSupport.boot();
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .ANIMATOR_DURATION_SCALE, 1f);
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .TRANSITION_ANIMATION_SCALE, 1f);
        a.showPage("board");
        PitchBoardView board = null;
        View back = null;
        int analyseHeadAt = -1, analysePanelAt = -1;
        int lessonHeadAt = -1;
        java.util.List<View> all =
                HubSmokeSupport.all(a.body);
        for (int i = 0; i < all.size(); i++) {
            View v = all.get(i);
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-back".equals(v.getTag())) back = v;
            if ("board-room-10".equals(v.getTag())) {
                analyseHeadAt = i;
            }
            if ("board-analyse-panel".equals(v.getTag())
                    && analysePanelAt < 0) {
                analysePanelAt = i;
            }
            if ("board-room-11".equals(v.getTag())) {
                lessonHeadAt = i;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("back row", back);
        assertTrue("entry wall still lighting",
                back.getAlpha() < 1f
                        || back.getTranslationY() > 0f);
        assertTrue("room 10 head present",
                analyseHeadAt >= 0);
        assertTrue("room 10 panels adopted after head",
                analysePanelAt > analyseHeadAt);
        assertTrue("room 10 panels before room 11",
                lessonHeadAt < 0
                        || analysePanelAt < lessonHeadAt);
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        board.finishPoseMorph();
        int objects = board.snapshot()
                .optJSONArray("phases").optJSONObject(0)
                .optJSONArray("objects").length();
        // Accessible nudge travels, stored pose final.
        assertTrue(board.selectNextObject(true));
        assertTrue(board.nudgeSelected(5, 0));
        assertTrue("nudge travels, not teleports",
                board.isMorphing());
        board.finishPoseMorph();
        // Delete fades the marker where it stood.
        assertTrue(board.selectNextObject(true));
        assertTrue(board.deleteSelected());
        assertTrue("delete fades, not pops",
                board.isMorphing());
        assertEquals("stored board final at once",
                objects - 1, board.snapshot()
                        .optJSONArray("phases")
                        .optJSONObject(0)
                        .optJSONArray("objects").length());
        board.finishPoseMorph();
        assertTrue("editing unlocked after delete",
                !board.isPlaybackPoseShown());
        // Centre place fades in.
        assertTrue(board.placeAtCentre());
        assertTrue("place fades in, not pops",
                board.isMorphing());
        board.finishPoseMorph();
    }

    @Test public void sequenceCrossfadesAndCaptionFollowsPose()
            throws Exception {
        // Board24: phase playback still midpoint-swapped
        // unmatched items (board23 residual) and the
        // plaque caption froze on the active phase for
        // the whole sequence, then jumped at settle.
        // The sequence now crossfades a -> b whole and
        // caption/numeral follow the nearest pose.
        MainActivity a = HubSmokeSupport.boot();
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .ANIMATOR_DURATION_SCALE, 1f);
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .TRANSITION_ANIMATION_SCALE, 1f);
        a.showPage("board");
        PitchBoardView board = null;
        TextView caption = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-phase-caption".equals(v.getTag())
                    && v instanceof TextView) {
                caption = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("phase caption", caption);
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        board.finishPoseMorph();
        int objects = board.snapshot()
                .optJSONArray("phases").optJSONObject(0)
                .optJSONArray("objects").length();
        // Phase 2 loses one marker: it exists only in
        // phase 1, the old midpoint-pop case.
        board.addPhase();
        assertTrue(board.selectNextObject(true));
        assertTrue(board.deleteSelected());
        board.finishPoseMorph();
        board.selectPhase(0);
        // Early in the segment the leaving marker is
        // still mostly present, caption on phase 1.
        board.seekPlayback(0.25f);
        org.json.JSONArray early = board.displayedPose()
                .optJSONArray("objects");
        assertEquals("union early, nothing dropped",
                objects, early.length());
        double earlyAlpha = minAlpha(early);
        assertTrue("leaving marker fading, not popped",
                earlyAlpha > 0.0 && earlyAlpha < 1.0);
        assertTrue("caption follows pose, phase 1: "
                        + caption.getText(),
                caption.getText().toString()
                        .startsWith("Phase 1"));
        // Late in the segment the same union is still on
        // the board (no midpoint swap dropped it), the
        // leaving marker nearly gone, caption phase 2.
        board.seekPlayback(0.75f);
        org.json.JSONArray late = board.displayedPose()
                .optJSONArray("objects");
        assertEquals("union late, no midpoint swap",
                objects, late.length());
        double lateAlpha = minAlpha(late);
        assertTrue("leaving marker fades through",
                lateAlpha >= 0.0 && lateAlpha < earlyAlpha);
        assertTrue("caption follows pose, phase 2: "
                        + caption.getText(),
                caption.getText().toString()
                        .startsWith("Phase 2"));
        // Stored phases never carry frame alpha.
        assertTrue("stored pose unwritten",
                !board.snapshot().optJSONArray("phases")
                        .optJSONObject(0)
                        .optJSONArray("objects")
                        .optJSONObject(0).has("alpha"));
        board.stopPlayback();
    }

    @Test public void kickerAndStripFollowShownPose()
            throws Exception {
        // Board25: caption/numeral followed the pose
        // (board24) but the back-row kicker and the
        // phase strip still named/lit the active phase
        // for the whole sequence, then jumped at settle.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        PitchBoardView board = null;
        TextView kicker = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
            if ("board-kicker".equals(v.getTag())
                    && v instanceof TextView) {
                kicker = (TextView) v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        HubSmokeSupport.nonNull("kicker", kicker);
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        board.finishPoseMorph();
        board.addPhase();
        board.selectPhase(0);
        // Strip cells re-collected after each seek:
        // settle sync rebuilds the strip, playback
        // repaints it in place; either way the lit
        // cell must name the shown pose.
        board.seekPlayback(0.25f);
        java.util.List<TextView> cells = phaseCells(a);
        assertEquals("two phase cells", 2, cells.size());
        assertEquals("kicker phase 1 early",
                a.getString(R.string.lint_b_board_frame,
                        1, 2),
                kicker.getText().toString());
        assertTrue("strip lights phase 1 early",
                cells.get(0).isSelected()
                        && !cells.get(1).isSelected());
        board.seekPlayback(0.75f);
        cells = phaseCells(a);
        assertEquals("kicker follows pose, phase 2",
                a.getString(R.string.lint_b_board_frame,
                        2, 2),
                kicker.getText().toString());
        assertTrue("strip lights phase 2 late",
                !cells.get(0).isSelected()
                        && cells.get(1).isSelected());
        assertTrue("strip speaks selected state",
                cells.get(1).getContentDescription()
                        .toString().contains("selected")
                        || cells.get(1)
                                .getContentDescription()
                                .toString()
                                .contains("ausgew"));
        board.stopPlayback();
    }

    @Test public void phaseDoorwaysNameDestination() {
        // Board26: caption/kicker/strip name the pose
        // on the wall (board24/25), but the controls
        // that leave or edit it spoke only a direction
        // or a bare count. Previous/Next/Restart name
        // their destination phase (coach name included),
        // + Phase names the phase it creates, and the
        // boundary reasons still close the name.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        PitchBoardView board = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        while (board.phaseCount() < 3) {
            HubSmokeSupport.nonNull("add phase",
                    findText(a, "+ Phase")).performClick();
        }
        // Adding phases lands on the last one; name it
        // so Next must speak the coach name, not only
        // the count.
        assertEquals(2, board.activePhase());
        board.renamePhase("Pressing trap");
        TextView prev = HubSmokeSupport.nonNull("prev",
                findText(a, "Previous phase"));
        TextView next = HubSmokeSupport.nonNull("next",
                findText(a, "Next phase"));
        TextView restart = HubSmokeSupport.nonNull("restart",
                findText(a, "Restart"));
        TextView add = HubSmokeSupport.nonNull("add",
                findText(a, "+ Phase"));
        assertEquals("Previous phase, Phase 2 of 3",
                String.valueOf(prev.getContentDescription()));
        assertTrue("next dead names reason, no destination",
                String.valueOf(next.getContentDescription())
                        .endsWith(", last phase"));
        assertTrue("restart names first phase",
                String.valueOf(restart.getContentDescription())
                        .endsWith(", Phase 1 of 3"));
        assertTrue("add names the phase it creates",
                String.valueOf(add.getContentDescription())
                        .endsWith(", Phase 4 of 4"));
        // Step back: Next now names the named phase it
        // returns to; gold stays off every doorway.
        prev.performClick();
        assertEquals(1, board.activePhase());
        TextView nextBack = HubSmokeSupport.nonNull("next",
                findText(a, "Next phase"));
        assertEquals("Next phase, Phase 3 of 3"
                        + " \u00b7 Pressing trap",
                String.valueOf(
                        nextBack.getContentDescription()));
        assertNotEquals("doorway never gold",
                PremiumUi.MARK_GOLD,
                nextBack.getCurrentTextColor());
    }

    @Test public void eraseAndEditNameTheirTarget() {
        // Board27: delete-phase named its phase
        // (board26), but clear/new asked about a bare
        // count, and room 03 spoke only of a "selected
        // marker/item". Every erase sheet opens with
        // the named work; edit doorways name kind +
        // label, or the boundary reason.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        PitchBoardView board = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) {
                board = (PitchBoardView) v;
            }
        }
        HubSmokeSupport.nonNull("board", board);
        board.setScenarioName("Pressing plan");
        TextView number = HubSmokeSupport.nonNull("number",
                findText(a, "Number"));
        TextView delete = HubSmokeSupport.nonNull("delete",
                findText(a, "Delete"));
        assertTrue("number boundary reason",
                String.valueOf(number.getContentDescription())
                        .endsWith(", nothing selected"));
        assertTrue("delete boundary reason",
                String.valueOf(delete.getContentDescription())
                        .endsWith(", nothing selected"));
        board.applyTemplate(BoardFormations
                .templatePhases("4-4-2", true, "4-4-2"), true);
        board.finishPoseMorph();
        board.setScenarioName("Pressing plan");
        assertTrue(board.selectNextObject(true));
        String target = board.selectedKind();
        assertTrue("selection present", !target.isEmpty());
        TextView numberAfter = HubSmokeSupport.nonNull(
                "number", findText(a, "Number"));
        TextView deleteAfter = HubSmokeSupport.nonNull(
                "delete", findText(a, "Delete"));
        String numberCd = String.valueOf(
                numberAfter.getContentDescription());
        String deleteCd = String.valueOf(
                deleteAfter.getContentDescription());
        assertTrue("number names target: " + numberCd,
                numberCd.contains(", own player")
                        || numberCd.contains(", opponent")
                        || numberCd.contains(", note")
                        || numberCd.contains(", ball")
                        || numberCd.contains(", cone"));
        assertTrue("delete names same target: " + deleteCd,
                deleteCd.substring(deleteCd.lastIndexOf(", "))
                        .equals(numberCd.substring(
                                numberCd.lastIndexOf(", "))));
        assertNotEquals("edit doorway never gold",
                PremiumUi.MARK_GOLD,
                deleteAfter.getCurrentTextColor());
        // Clear sheet opens with the named work.
        HubSmokeSupport.nonNull("clear", findText(a,
                a.getString(R.string.coaching_board_clear)))
                .performClick();
        android.app.Dialog dialog =
                org.robolectric.shadows.ShadowDialog
                        .getLatestDialog();
        org.junit.Assert.assertNotNull("clear dialog", dialog);
        java.util.List<View> sheet = new java.util.ArrayList<>();
        collect(dialog.getWindow().getDecorView(), sheet);
        boolean named = false;
        for (View v : sheet) {
            if (v instanceof TextView
                    && String.valueOf(((TextView) v).getText())
                            .startsWith("\u201cPressing plan\u201d")) {
                named = true;
            }
        }
        assertTrue("clear sheet names the work", named);
        dialog.dismiss();
    }

    private static java.util.List<TextView> phaseCells(
            MainActivity a) {
        java.util.List<TextView> cells =
                new java.util.ArrayList<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof TextView
                    && v.getContentDescription() != null
                    && v.getContentDescription().toString()
                            .startsWith("Phase ")
                    && ("1".equals(String.valueOf(
                            ((TextView) v).getText()))
                        || "2".equals(String.valueOf(
                            ((TextView) v).getText())))) {
                cells.add((TextView) v);
            }
        }
        return cells;
    }

    private static double minAlpha(
            org.json.JSONArray items) {
        double min = 1.0;
        for (int i = 0; i < items.length(); i++) {
            min = Math.min(min, items.optJSONObject(i)
                    .optDouble("alpha", 1.0));
        }
        return min;
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out);
            }
        }
    }

    private static TextView findText(MainActivity a, String label) {
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof TextView
                    && label.equals(String.valueOf(
                            ((TextView) v).getText()))) {
                return (TextView) v;
            }
        }
        return null;
    }
}
