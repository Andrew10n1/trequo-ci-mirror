package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Collections;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Create whole-family exhibit redesign (2026-12-30): one plaque
 * grammar from hero index to session chapters to teaching week.
 * Targeted family test + render assertions for the integrator's
 * combined preflight; exact-head frames judge the pixels.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CreateExhibitRedesignTest {

    @Test
    public void indexGeometryPeeksFirstPlaqueWhole() {
        assertEquals(140, CreateBentoView.INDEX_HEAD_DP);
        assertEquals(88, CreateBentoView.indexPeekDp(1f));
        // Below-hero reserve = row + primary + row + head + section
        // + first plaque row, so row 01 ends above the dock band.
        assertEquals(16 + 56 + 16 + 140 + 40 + 88,
                CreateBentoView.belowHeroDp(1f));
        assertEquals(343, CreateBentoView.heroHeightDp(891, 0, 1f));
        assertTrue(CreateBentoView.heroHeightDp(891, 0, 2f) >= 240);
        assertTrue(CreateBentoView.plaqueRowDp(1f) >= 48);
    }

    @Test
    public void heroPaintingFillsTheFrameNeverAVoid() {
        // Iteration 17 hero-void fix: at 411x891 the framed
        // painting is 255dp of the 467dp hero (was a 199dp
        // photo strip that stubbed to blank ground on mirror
        // frames); 320/DE keeps the same plane, XL shrinks
        // the frame before it ever crushes the wall label.
        assertEquals(132, CreateBentoView.heroCopyReserveDp(411, 1f));
        assertEquals(255, CreateBentoView.frameHeightDp(467, 0, 411, 1f));
        assertEquals(254, CreateBentoView.frameHeightDp(467, 0, 320, 1f));
        assertEquals(135, CreateBentoView.frameHeightDp(375, 0, 411, 2f));
        assertTrue(CreateBentoView.frameHeightDp(300, 24, 320, 2f) >= 112);
        // Rendered hub + session: guaranteed native painting
        // present, decorative, wall label under the frame.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        View painting = a.body.findViewWithTag(
                "create-hero-board-painting");
        assertTrue("hub painting present", painting != null);
        assertTrue("painting decorative",
                painting.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        assertTrue("painting not a target", !painting.isClickable());
        assertTrue("wall label present", a.body.findViewWithTag(
                "create-hero-wall-label") != null);
        a.showPage("session");
        assertTrue("session painting present", a.body.findViewWithTag(
                "session-hero-board-painting") != null);
    }

    @Test
    public void studiosSurfacesAreUnboxedPlaques() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout plate = CreateStudiosUi.plate(c, false);
        LinearLayout drawer = CreateStudiosUi.proseDrawer(c,
                new HashSet<>(), "why", "Why this door", "One line",
                false, Collections.singletonList("Full text."));
        LinearLayout icon = CreateStudiosUi.iconAction(c,
                SessionIcons.Kind.SHARE, "PDF", "Export PDF", () -> { });
        LinearLayout route = CreateStudiosUi.routeBar(c,
                new int[]{15, 20}, 0, 0, at -> { });
        for (LinearLayout v : new LinearLayout[]{plate, drawer, icon, route}) {
            assertEquals("create-plaque-surface", v.getTag());
            assertTrue("boxed surface: " + v.getBackground(),
                    !(v.getBackground() instanceof GradientDrawable));
        }
        for (LinearLayout v : new LinearLayout[]{plate, drawer, route}) {
            View rule = v.getChildAt(0);
            assertTrue("first child not hairline: " + rule.getBackground(),
                    rule.getBackground() instanceof ColorDrawable);
        }
        // Icon action is a plaque row: hairline first, full
        // width, 56dp floor (iteration 7, tile deleted).
        assertTrue(icon.getChildAt(0).getBackground()
                instanceof ColorDrawable);
        assertEquals(-1, icon.getLayoutParams().width);
        TextView chip = CreateStudiosUi.chip(c, "Press", false,
                "Press choice", () -> { });
        assertTrue(!(chip.getBackground() instanceof GradientDrawable));
        assertEquals(TrequoTheme.TEXT_MUTED, chip.getCurrentTextColor());
        // Choice row, not a chip: full width, wraps whole, one stop.
        assertEquals("create-choice-row", chip.getTag());
        assertTrue(!chip.isSingleLine() && chip.getEllipsize() == null);
        assertEquals(-1, chip.getLayoutParams().width);
    }

    @Test
    public void headlineNeverClipsAt320OrXl() {
        assertEquals(64, CreateBentoView.headlineSp(411, 1f));
        assertEquals(44, CreateBentoView.headlineSp(320, 1f));
        assertEquals(48, CreateBentoView.headlineSp(411, 2f));
        assertEquals(44, CreateBentoView.headlineSp(320, 2f));
    }

    @Test
    public void drillCardWhyStandsOnThePlaqueWhole() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout card = CreateStudiosUi.drillCard(c, 0, "Pressing",
                "Rondo", "15 min", "Reason line.", "Why paragraph.");
        assertTrue(card.isFocusable());
        assertTrue(String.valueOf(card.getContentDescription())
                .contains("Why paragraph."));
        boolean whyVisible = false;
        for (int i = 0; i < card.getChildCount(); i++) {
            View v = card.getChildAt(i);
            if (v instanceof TextView && "Why paragraph.".equals(
                    ((TextView) v).getText().toString())) whyVisible = true;
        }
        assertTrue("why paragraph hidden from sighted coaches", whyVisible);
    }

    @Test
    public void doorIsUnboxedPlaqueSpeakingOnce() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout door = CreateStudiosUi.door(c, "Save chapter",
                "Name, minutes and focus stay in this session",
                true, () -> { });
        assertEquals("create-door", door.getTag());
        assertTrue("door boxed: " + door.getBackground(),
                !(door.getBackground() instanceof GradientDrawable));
        assertTrue(door.isClickable() && door.isFocusable());
        assertEquals("Save chapter. Name, minutes and focus stay in this session",
                String.valueOf(door.getContentDescription()));
        // Hairline rule first; gold spent once, on the arrow.
        assertTrue(door.getChildAt(0).getBackground()
                instanceof ColorDrawable);
        assertEquals(PremiumUi.HAIRLINE,
                ((ColorDrawable) door.getChildAt(0).getBackground()).getColor());
        LinearLayout row = (LinearLayout) door.getChildAt(1);
        TextView arrow = (TextView) row.getChildAt(1);
        assertEquals(TrequoTokens.EXHIBIT_GOLD, arrow.getCurrentTextColor());
        LinearLayout quiet = CreateStudiosUi.door(c, "Open Drill Library",
                "Every drill, searchable", false, () -> { });
        TextView quietArrow = (TextView)
                ((LinearLayout) quiet.getChildAt(1)).getChildAt(1);
        assertEquals(TrequoTheme.TEXT_MUTED, quietArrow.getCurrentTextColor());
    }

    @Test
    public void sessionChromeSpeaksGerman() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        assertEquals("Kapitel hinzufügen",
                deCtx.getString(R.string.create_door_add_chapter));
        assertEquals("← Erstellen",
                deCtx.getString(R.string.create_door_back));
        assertEquals("Kapitel 1: Rondo, 12 Minuten, ab Minute 0",
                deCtx.getResources().getQuantityString(
                        R.plurals.create_hub_chapter_cd, 12, 1, "Rondo", 12, 0));
        assertEquals("Noch keine Kapitel",
                CreateStudiosUi.routeCaption(deCtx, 0, 0));
        assertEquals("Show Worked example · 4 lines",
                CreateStudiosUi.drawerLabel(c, false, "Worked example", 4));
    }

    @Test
    public void sessionPlanFocalIsUnboxedPlaque() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        JSONArray blocks = new JSONArray(
                "[{\"name\":\"Warm-up\",\"minutes\":15},"
                        + "{\"name\":\"Rondo\",\"minutes\":20}]");
        CreateHubArt.Focal focal = new CreateHubArt.Focal(c, blocks, () -> { });
        assertEquals(CreateHubArt.LEAD_TAG, focal.getTag());
        assertTrue("focal boxed: " + focal.getBackground(),
                !(focal.getBackground() instanceof GradientDrawable));
        assertTrue(focal.getChildAt(0).getBackground()
                instanceof ColorDrawable);
        assertTrue(String.valueOf(focal.getContentDescription())
                .contains("35 minutes"));
        // One TalkBack stop: children hidden behind the summary.
        for (int i = 0; i < focal.getChildCount(); i++) {
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                    focal.getChildAt(i).getImportantForAccessibility());
        }
    }

    @Test
    public void choiceIndexStacksEveryOptionInTheRoom() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout row = CreateStudiosUi.row(c);
        row.addView(CreateStudiosUi.chip(c, "Tactical", true,
                "Tactical chapter type, selected", () -> { }));
        row.addView(CreateStudiosUi.chip(c, "Technical", false,
                "Technical chapter type", () -> { }));
        LinearLayout index = CreateStudiosUi.chipRail(c, row);
        // No sideways rail: index stacks vertical, hairline over
        // every choice, nothing hidden off the right edge.
        assertEquals(LinearLayout.VERTICAL, row.getOrientation());
        assertEquals("create-choice-index", row.getTag());
        assertEquals(4, row.getChildCount());
        assertTrue(row.getChildAt(0).getBackground()
                instanceof ColorDrawable);
        assertEquals("create-choice-row", row.getChildAt(1).getTag());
        // Iteration 6: no scroll container at all -- the index
        // itself is the surface, no sideways TalkBack trap.
        assertTrue(index == row);
        assertTrue(!((android.view.View) index instanceof android.widget.ScrollView));
    }

    @Test
    public void sessionPlanSpeaksGerman() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        JSONArray blocks = new JSONArray(
                "[{\"name\":\"Aufwärmen\",\"minutes\":15}]");
        CreateHubArt.Focal focal = new CreateHubArt.Focal(deCtx, blocks, () -> { });
        assertTrue(String.valueOf(focal.getContentDescription())
                .contains("15 Minuten insgesamt"));
        assertTrue(String.valueOf(focal.getContentDescription())
                .contains("Öffnet die Einheit."));
        assertEquals("Trainingsplan",
                deCtx.getString(R.string.create_lead_label));
    }

    @Test
    public void plaqueCaptionsWrapWholeNeverTruncated() {
        Context c = RuntimeEnvironment.getApplication();
        String longCaption = "A long German plaque caption that must "
                + "wrap whole at 320dp XL instead of truncating";
        android.widget.TextView cap =
                CreateStudiosUi.caption(c, longCaption);
        assertEquals(longCaption, cap.getText().toString());
        assertTrue(!cap.isSingleLine());
        assertEquals(null, cap.getEllipsize());
        android.widget.TextView lab = CreateStudiosUi.label(
                c, longCaption, TrequoTheme.TEXT_MUTED);
        assertEquals(longCaption, lab.getText().toString());
        assertTrue(!lab.isSingleLine());
        assertEquals(null, lab.getEllipsize());
        // Door caption visible whole (was oneLine-truncated at 72).
        LinearLayout door = CreateStudiosUi.door(
                c, "Door", longCaption, false, () -> { });
        assertTrue(String.valueOf(door.getContentDescription())
                .contains(longCaption));
    }

    @Test
    public void workingSurfacesJoinTheExhibit() {
        Context c = RuntimeEnvironment.getApplication();
        // Choice disc is drawn, not a glyph inside the text;
        // chosen state also stands in words under the choice.
        TextView chip = CreateStudiosUi.chip(c, "Press", true,
                "Press choice", () -> { });
        assertEquals("Press\nChosen", chip.getText().toString());
        assertTrue(chip.getCompoundDrawables()[0] != null);
        // Route chapters are full-width stacked plaque rows
        // (iteration 9), never sideways segments: 56dp floor,
        // whole width, state in words on the row.
        LinearLayout route = CreateStudiosUi.routeBar(c,
                new int[]{5, 40}, 0, 0, at -> { });
        LinearLayout first = (LinearLayout) route.getChildAt(1);
        assertEquals("rail-step-0", first.getTag());
        assertEquals(-1, first.getLayoutParams().width);
        assertTrue(first.getMinimumHeight() >= PremiumUi.dp(c, 56));
        assertTrue(first.isClickable());
        // Field plate labels its field and floors it at 56dp.
        android.widget.EditText field = new android.widget.EditText(c);
        LinearLayout plate = CreateStudiosUi.fieldPlate(c, 0, "Name", field);
        LinearLayout head = (LinearLayout) plate.getChildAt(1);
        TextView label = (TextView) head.getChildAt(1);
        assertEquals(field.getId(), label.getLabelFor());
        assertEquals(PremiumUi.dp(c, 56), field.getMinHeight());
        // Drawer speaks its summary once, never title twice.
        LinearLayout drawer = CreateStudiosUi.proseDrawer(c,
                new HashSet<>(), "why2", "Why", "Summary line",
                false, Collections.singletonList("Full."));
        LinearLayout drawerHead = (LinearLayout) drawer.getChildAt(1);
        String spoken = String.valueOf(drawerHead.getContentDescription());
        assertTrue(spoken.contains("Summary line"));
        assertTrue(spoken.indexOf("Why") == spoken.lastIndexOf("Why"));
    }

    @Test
    public void stateInWordsAndLeadRowsStackWhole() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // State is words, not disc fill / ink alone, EN + DE.
        assertEquals("Done", c.getString(R.string.create_state_done));
        assertEquals("Erledigt", deCtx.getString(R.string.create_state_done));
        assertEquals("Als Nächstes", deCtx.getString(R.string.create_state_next));
        assertEquals("Aktuelle Stufe", deCtx.getString(R.string.create_state_current));
        assertEquals("Offen", deCtx.getString(R.string.create_state_upcoming));
        assertEquals("2 von 4 Schritten erledigt",
                deCtx.getResources().getQuantityString(
                        R.plurals.create_journey_progress, 4, 2, 4));
        // Lead rows: 56dp plaque floor, name over minutes.
        JSONArray blocks = new JSONArray(
                "[{\"name\":\"Aufwärmen mit Ball\",\"minutes\":15}]");
        CreateHubArt.Focal focal = new CreateHubArt.Focal(deCtx, blocks, () -> { });
        boolean rowSeen = false;
        for (int i = 0; i < focal.getChildCount(); i++) {
            View v = focal.getChildAt(i);
            if (CreateHubArt.ROW_TAG.equals(v.getTag())) {
                rowSeen = true;
                assertTrue(v.getMinimumHeight() >= PremiumUi.dp(deCtx, 56));
                LinearLayout row = (LinearLayout) v;
                // index + stacked name/minutes column, no
                // right-hand minutes squeeze column.
                assertEquals(2, row.getChildCount());
                assertEquals(LinearLayout.VERTICAL,
                        ((LinearLayout) row.getChildAt(1)).getOrientation());
            }
        }
        assertTrue(rowSeen);
        // Giant numeral keeps German noun capitals spoken.
        LinearLayout cell = CreateStudiosUi.giantNumeral(
                deCtx, "20", "Minuten", TrequoTheme.TEXT);
        assertEquals("20 Minuten", String.valueOf(cell.getContentDescription()));
    }

    @Test
    public void stateWordsStandOnEveryPlaqueEnDe() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        assertEquals("Chosen", c.getString(R.string.create_state_chosen));
        assertEquals("Ausgewählt", deCtx.getString(R.string.create_state_chosen));
        assertEquals("Geöffnet", deCtx.getString(R.string.create_state_open));
        assertEquals("Geschlossen", deCtx.getString(R.string.create_state_closed));
        assertEquals("Über dem Ziel", deCtx.getString(R.string.create_state_over));
        assertEquals("15 Minuten · ab Minute 0",
                deCtx.getResources().getQuantityString(
                        R.plurals.create_route_chapter_line, 15, 15, 0));
        assertEquals("Noch nicht", deCtx.getString(R.string.create_rubric_score_0));
        assertEquals("Teilweise", deCtx.getString(R.string.create_rubric_score_1));
        assertEquals("Stark", deCtx.getString(R.string.create_rubric_score_2));
        // Drawer open state is a visible word, EN + DE.
        LinearLayout drawer = CreateStudiosUi.proseDrawer(deCtx,
                new HashSet<>(), "state9", "Warum", "Kurz",
                false, Collections.singletonList("Lang."));
        LinearLayout head = (LinearLayout) drawer.getChildAt(1);
        LinearLayout copy = (LinearLayout) head.getChildAt(0);
        TextView state = (TextView) copy.getChildAt(copy.getChildCount() - 1);
        assertEquals("Geschlossen — tippen zum Zeigen",
                state.getText().toString());
        // Lead lists every block; nothing hides behind a count.
        JSONArray six = new JSONArray(
                "[{\"name\":\"A\",\"minutes\":5},{\"name\":\"B\",\"minutes\":5},"
                + "{\"name\":\"C\",\"minutes\":5},{\"name\":\"D\",\"minutes\":5},"
                + "{\"name\":\"E\",\"minutes\":5},{\"name\":\"F\",\"minutes\":5}]");
        CreateHubArt.Focal focal = new CreateHubArt.Focal(c, six, () -> { });
        int rows = 0;
        for (int i = 0; i < focal.getChildCount(); i++) {
            if (CreateHubArt.ROW_TAG.equals(focal.getChildAt(i).getTag())) rows++;
        }
        assertEquals(6, rows);
    }

    @Test
    public void goldOnceAndLowerRoomCompleteEnDe() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // Raised plate rule is ink, never gold: gold once per room
        // stays on the primary door arrow (asserted above).
        LinearLayout raised = CreateStudiosUi.plate(c, true);
        assertEquals(TrequoTheme.TEXT,
                ((ColorDrawable) raised.getChildAt(0).getBackground()).getColor());
        // Over-target track is ink + words, no warning/green fill.
        LinearLayout route = CreateStudiosUi.routeBar(c,
                new int[]{50}, -1, 40, at -> { });
        LinearLayout over = (LinearLayout) route.getChildAt(2);
        LinearLayout track = (LinearLayout) over.getChildAt(1);
        assertEquals(TrequoTheme.TEXT,
                ((ColorDrawable) track.getChildAt(0).getBackground()).getColor());
        // Lower room complete EN+DE: no-plan index, week cue/commit,
        // routine trigger/counter/basis, closing next step.
        assertEquals("Noch kein Plan \u2014 n\u00e4chster Schritt: Einheit oben starten",
                deCtx.getString(R.string.create_index_no_plan));
        assertTrue(deCtx.getString(R.string.create_week_cue_0).contains("Zweik\u00e4mpfe"));
        assertTrue(deCtx.getString(R.string.create_week_commit_5).startsWith("Festlegen"));
        assertEquals("12 Belastungseinheiten \u00b7 Intensit\u00e4tsgrenze 85%",
                deCtx.getResources().getQuantityString(
                        R.plurals.create_week_load_units, 12, 12, 85));
        assertTrue(deCtx.getString(R.string.create_routine_near_trigger)
                .contains("kurzen Pfosten"));
        assertTrue(deCtx.getString(R.string.create_routine_basis)
                .contains("angenommene Lehrprioritaet")
                || deCtx.getString(R.string.create_routine_basis)
                        .contains("angenommene Lehrpriorit\u00e4t"));
        assertEquals("Zur\u00fcck zur Einheit",
                deCtx.getString(R.string.create_closing_title));
        assertEquals("Back to the session",
                c.getString(R.string.create_closing_title));
        // Drill plaque stacks numeral over category (no sideways squeeze).
        LinearLayout drill = CreateStudiosUi.drillCard(deCtx, 0,
                "Pressing im Halbfeld", "Rondo", "15 min", "Grund.", "Warum.");
        assertEquals("01", ((TextView) drill.getChildAt(1)).getText().toString());
        assertEquals("Pressing im Halbfeld",
                ((TextView) drill.getChildAt(2)).getText().toString());
    }

    @Test
    public void oneCompleteIndexPerRoomEnDe() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // Named route index: chapter name + focus stand on the
        // row and in its spoken label, EN + DE (was nameless).
        LinearLayout route = CreateStudiosUi.routeBar(deCtx,
                new int[]{15, 20}, -1, 0, at -> { },
                new String[]{"Aufwärmen", "Rondo"},
                new String[]{"Passrhythmus", "Pressingauslöser"});
        LinearLayout first = (LinearLayout) route.getChildAt(1);
        assertEquals("rail-step-0", first.getTag());
        assertTrue(String.valueOf(first.getContentDescription())
                .contains("Aufwärmen"));
        LinearLayout copy = (LinearLayout) ((LinearLayout)
                first.getChildAt(0)).getChildAt(1);
        assertEquals("Aufwärmen",
                ((TextView) copy.getChildAt(0)).getText().toString());
        // Widths: full-width row, 56dp floor, name wraps whole
        // at 320dp/XL/DE instead of squeezing beside minutes.
        assertEquals(-1, first.getLayoutParams().width);
        assertTrue(first.getMinimumHeight() >= PremiumUi.dp(deCtx, 56));
        assertTrue(!((TextView) copy.getChildAt(0)).isSingleLine());
        assertEquals(null, ((TextView) copy.getChildAt(0)).getEllipsize());
        assertEquals("Pressingauslöser",
                ((TextView) ((LinearLayout) ((LinearLayout) ((LinearLayout) route
                        .getChildAt(2)).getChildAt(0)).getChildAt(1))
                        .getChildAt(3)).getText().toString());
        // Plan plaque speaks every block whole, not a count.
        JSONArray blocks = new JSONArray(
                "[{\"name\":\"Aufwärmen\",\"minutes\":15,\"focus\":\"Passrhythmus\"},"
                + "{\"name\":\"Rondo\",\"minutes\":20}]");
        CreateHubArt.Focal focal = new CreateHubArt.Focal(deCtx, blocks, () -> { });
        String spoken = String.valueOf(focal.getContentDescription());
        assertTrue(spoken.contains("Block 1: Aufwärmen, 15 Minuten, ab Minute 0"));
        assertTrue(spoken.contains("Passrhythmus"));
        assertTrue(spoken.contains("Block 2: Rondo, 20 Minuten, ab Minute 15"));
        // Journey/ladder/scenario rooms complete EN+DE.
        assertEquals("Als Nächstes: Entscheidung",
                deCtx.getString(R.string.create_journey_next_stop, "Entscheidung"));
        assertEquals("Stufe 2 von 3",
                deCtx.getString(R.string.create_ladder_stage_of, 2, 3));
        assertEquals("Taktik",
                deCtx.getString(R.string.create_ladder_type_tactical));
        assertEquals("No saved scenarios yet",
                c.getString(R.string.create_scenarios_empty));
        assertTrue(deCtx.getString(R.string.create_session_empty_next)
                .contains("Kapiteltreppe"));
        assertEquals("Szenario 2: Angriff, Breite halten",
                deCtx.getString(R.string.create_scenario_spoken,
                        2, "Angriff", "Breite halten"));
    }

    @Test
    public void ladderAndChoicesSpeakChosenLanguage() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // Ladder authored content DE, same honesty (iteration 12).
        assertTrue(CreateLadder.honesty(true).contains("hypothetisch"));
        assertTrue(CreateLadder.honesty(true).contains("deterministische"));
        for (String type : CreateLadder.TYPES) {
            String example = String.join("\n", CreateLadder.workedExample(type, true));
            assertTrue(example, example.contains("hypothetisch"));
            assertTrue(example, !example.contains("Worked example"));
            assertEquals(3, CreateLadder.predictOptions(type, true).size());
            assertEquals(3, CreateLadder.constraintChoices(type, true).size());
        }
        assertTrue(CreateLadder.predictReveal("tactical", 0, true)
                .contains("vorhergesagt"));
        assertTrue(CreateLadder.predictReveal("tactical", 1, true)
                .contains("Irrtum"));
        assertEquals(5, CreateLadder.prompts(CreateLadder.GUIDED, true).size());
        // German chapter scores on German markers, rubric DE.
        CreateLadder.Chapter ch = new CreateLadder.Chapter();
        ch.type = "tactical";
        ch.name = "Durch das Pressing spielen";
        ch.minutes = 18;
        ch.organisation = "8 gegen 6 in zwei Zonen auf halbem Feld, 20x15 m";
        ch.constraint = "Nur durch einen Zielspieler punkten, Kontaktbegrenzung beachten";
        ch.progression = "Dann enger machen, wenn es zusammenbricht breiter und passiv";
        ch.success = "Scannen und Breite halten, Kopf oben, erster Kontakt in den Raum";
        ch.drillReason = "Weil die Übung das Verhalten erzwingt und zum Kapitel passt";
        java.util.List<CreateLadder.RubricLine> lines = CreateLadder.rubric(ch, true);
        assertEquals(6, lines.size());
        assertTrue("DE rubric total " + CreateLadder.rubricTotal(lines),
                CreateLadder.rubricTotal(lines) >= 10);
        assertEquals("Kapitel benannt und zeitlich geplant", lines.get(0).criterion);
        assertTrue(CreateLadder.focusText(ch, true).contains("Taktik-Kapitel"));
        assertTrue(CreateLadder.focusText(ch, true).contains("Regel:"));
        // Coaching ideas + reasons DE; canonical key unchanged.
        assertEquals("Gemeinsam pressen",
                deCtx.getString(R.string.create_concept_pressing));
        assertEquals("Pressing together",
                c.getString(R.string.create_concept_pressing));
        assertTrue(deCtx.getString(R.string.create_concept_reason_pressing)
                .contains("trainiert"));
        assertEquals("Spielphase", deCtx.getString(R.string.create_hub_phase));
    }

    @Test
    public void oneDoorPerDestinationGuidedIndexEnDe() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // Iteration 15 (unit-512 R4): the index is complete --
        // six tools including the Session builder plaque; the
        // primary above is the act-now door, not a substitute
        // for naming the tool. Count + next step EN+DE.
        assertEquals(6, CreateBentoView.PLAQUE_COUNT);
        assertEquals("6 tools", c.getString(R.string.create_bento_tools_count));
        assertEquals("6 Werkzeuge", deCtx.getString(R.string.create_bento_tools_count));
        assertEquals("No plan yet \u2014 next step: start a session above",
                c.getString(R.string.create_index_no_plan));
        assertEquals("next step: continue the plan above",
                c.getString(R.string.create_index_next_plan));
        assertEquals("n\u00e4chster Schritt: Plan oben fortsetzen",
                deCtx.getString(R.string.create_index_next_plan));
        assertTrue(CreateBentoView.plaqueRowDp(1f) >= 72);
    }

    @Test
    public void threeRoomsItineraryEnDe() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // Iteration 14: hub is three rooms named in the
        // itinerary head; no gold numbered section heads.
        assertEquals(3, CreateBentoView.ROOM_COUNT);
        assertEquals("Three rooms", c.getString(R.string.create_rooms_title));
        assertEquals("Drei R\u00e4ume", deCtx.getString(R.string.create_rooms_title));
        assertEquals("Plan and problem", c.getString(R.string.create_room_plan_problem));
        assertEquals("Plan und Problem", deCtx.getString(R.string.create_room_plan_problem));
        assertEquals("Reference and week", c.getString(R.string.create_room_reference_week));
        assertEquals("Referenz und Woche", deCtx.getString(R.string.create_room_reference_week));
        assertTrue(deCtx.getString(R.string.create_rooms_line).contains("Woche"));
    }

    @Test
    public void itineraryRoomsOneIndexGrammarEnDe() {
        Context c = RuntimeEnvironment.getApplication();
        android.content.res.Configuration de =
                new android.content.res.Configuration(c.getResources().getConfiguration());
        de.setLocale(java.util.Locale.GERMAN);
        Context deCtx = c.createConfigurationContext(de);
        // Chapter action groups speak both languages (iteration 16).
        assertEquals("Drill", c.getString(R.string.create_act_group_drill));
        assertEquals("Chapter", c.getString(R.string.create_act_group_chapter));
        assertEquals("\u00dcbung", deCtx.getString(R.string.create_act_group_drill));
        assertEquals("Kapitel", deCtx.getString(R.string.create_act_group_chapter));
        // Rendered hub: numbered rooms, reference rows in the tool
        // plaque grammar (tagged, >=56dp, one spoken stop), week
        // load+model one plaque, disclosures after their index.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        java.util.List<View> all = HubSmokeSupport.all(a.body);
        int weekToggle = -1, routineToggle = -1, lastDay = -1, lastRoutine = -1;
        boolean room2 = false, room3 = false;
        for (int i = 0; i < all.size(); i++) {
            View v = all.get(i);
            if ("create-week-detail-toggle".equals(v.getTag())) weekToggle = i;
            if ("create-routine-detail-toggle".equals(v.getTag())) routineToggle = i;
            if ("create-plaque-surface".equals(v.getTag())) lastDay = i;
            if (String.valueOf(v.getTag()).startsWith("create-routine-")
                    && !"create-routine-detail".equals(v.getTag())
                    && !"create-routine-detail-toggle".equals(v.getTag())) lastRoutine = i;
            if (v instanceof TextView) {
                String text = String.valueOf(((TextView) v).getText());
                if (text.contains("02 \u00b7 Plan and problem")) room2 = true;
                if (text.contains("03 \u00b7 Reference and week")) room3 = true;
            }
        }
        assertTrue("room 02 head", room2);
        assertTrue("room 03 head", room3);
        for (String tag : new String[]{"create-reference-1",
                "create-reference-2", "create-reference-3"}) {
            View ref = a.body.findViewWithTag(tag);
            assertTrue(tag + " present", ref != null);
            assertTrue(tag + " 56dp floor",
                    ref.getMinimumHeight() >= PremiumUi.dp(a, 56));
            assertTrue(tag + " clickable", ref.isClickable());
            assertTrue(tag + " spoken",
                    String.valueOf(ref.getContentDescription()).contains("."));
        }
        View load = a.body.findViewWithTag("create-week-load");
        View model = a.body.findViewWithTag("create-week-model");
        assertTrue("week plaque", load != null && model != null);
        assertTrue("model inside load plaque",
                String.valueOf(load.getContentDescription())
                        .contains(c.getString(R.string.create_week_evidence)));
        assertTrue("week disclosure after day index",
                weekToggle > 0 && lastDay > 0 && weekToggle > lastDay);
        assertTrue("routine disclosure after routine index",
                routineToggle > 0 && lastRoutine > 0
                        && routineToggle > lastRoutine);
    }

    @Test
    public void cataloguePaintingsHangEveryIndexRow() {
        // Iteration 18 gallery catalogue: all six tools and all
        // three reference doors hang a framed native painting
        // beside their wall label -- no text-only index rows, no
        // asset that can stub to a void. Painting geometry stays
        // under the text column so hero/peek pins are unchanged.
        assertEquals(84, CreateBentoView.CATALOGUE_W_DP);
        assertEquals(56, CreateBentoView.CATALOGUE_H_DP);
        assertTrue(CreateBentoView.CATALOGUE_H_DP
                <= CreateBentoView.plaqueRowDp(1f));
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        for (String kind : new String[]{"session", "clipimport",
                "djugend", "modelstudio", "drillnew", "coach",
                "library", "notebook", "constraint"}) {
            View painting = a.body.findViewWithTag(
                    "create-catalogue-" + kind);
            assertTrue(kind + " painting present", painting != null);
            assertTrue(kind + " decorative",
                    painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            assertTrue(kind + " not a target",
                    !painting.isClickable() && !painting.isFocusable());
            assertEquals(kind + " width", PremiumUi.dp(a, 84),
                    painting.getLayoutParams().width);
            assertEquals(kind + " height", PremiumUi.dp(a, 56),
                    painting.getLayoutParams().height);
        }
        // Rows still speak once and stay the tap target.
        for (String page : new String[]{"session", "clipimport",
                "djugend", "modelstudio", "drillnew", "coach"}) {
            View row = a.body.findViewWithTag("create-plaque-" + page);
            assertTrue(page + " row clickable", row.isClickable());
            assertTrue(page + " row spoken",
                    String.valueOf(row.getContentDescription())
                            .contains("."));
        }
    }

    @Test
    public void weekGalleryHangsEveryPlaque() {
        // Iteration 19: no text-only plaque left in the hub --
        // problem door, week load (real builder bars), six
        // day focuses, three routines and the closing loop
        // each hang a framed work beside their wall label.
        float[] bars = CreateBentoView.normalizeLoadBars(
                new int[]{10, 40, 20});
        assertEquals(3, bars.length);
        assertEquals(0.25f, bars[0], 0.001f);
        assertEquals(1f, bars[1], 0.001f);
        assertEquals(0.5f, bars[2], 0.001f);
        assertEquals(0, CreateBentoView.normalizeLoadBars(
                new int[0]).length);
        assertEquals(0f, CreateBentoView.normalizeLoadBars(
                new int[]{0, 0})[1], 0.001f);
        // Motion: detail settles open only, rest otherwise.
        assertEquals(180L, CreateHub.gallerySettleMs(true, false));
        assertEquals(0L, CreateHub.gallerySettleMs(false, false));
        assertEquals(0L, CreateHub.gallerySettleMs(true, true));
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        String[] tags = {"create-catalogue-problem",
                "create-catalogue-weekload",
                "create-catalogue-week-0", "create-catalogue-week-1",
                "create-catalogue-week-2", "create-catalogue-week-3",
                "create-catalogue-week-4", "create-catalogue-week-5",
                "create-catalogue-routine-nearpost",
                "create-catalogue-routine-edgeball",
                "create-catalogue-routine-hybrid",
                "create-catalogue-closing"};
        for (String tag : tags) {
            View painting = a.body.findViewWithTag(tag);
            assertTrue(tag + " present", painting != null);
            assertTrue(tag + " decorative",
                    painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO
                            || painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            assertTrue(tag + " not a target",
                    !painting.isClickable() && !painting.isFocusable());
            assertEquals(tag + " width", PremiumUi.dp(a, 84),
                    painting.getLayoutParams().width);
            assertEquals(tag + " height", PremiumUi.dp(a, 56),
                    painting.getLayoutParams().height);
        }
        // Plaques still speak once; disclosure opens detail
        // whole (settle forced to rest, never dim at capture).
        View door = a.body.findViewWithTag("create-problem-door");
        assertTrue("door present", door != null);
        View closing = a.body.findViewWithTag(
                "create-closing-plaque");
        assertTrue("closing spoken",
                String.valueOf(closing.getContentDescription())
                        .contains("."));
        View toggle = a.body.findViewWithTag(
                "create-week-detail-toggle");
        assertTrue("week toggle present", toggle != null);
        toggle.performClick();
        int visibleDetail = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("create-week-detail".equals(v.getTag())
                    && v.getVisibility() == View.VISIBLE) {
                visibleDetail++;
            }
        }
        assertEquals("all day detail opens", 6, visibleDetail);
    }

    @Test
    public void detailGalleryHangsEveryDetailSurface() throws Exception {
        assertEquals("pressing", CreateBentoView.detailKind(
                "Pressingausl\u00f6ser", null));
        assertEquals("rondo", CreateBentoView.detailKind(
                "Ballbesitz", "Passrhythmus"));
        assertEquals("finishing", CreateBentoView.detailKind(
                "Torabschluss", null));
        assertEquals("defending", CreateBentoView.detailKind(
                "Verteidigen im Block", null));
        assertEquals("activation", CreateBentoView.detailKind(
                "Aufw\u00e4rmen mit Ball", null));
        assertEquals("session", CreateBentoView.detailKind(
                null, "  "));
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout route = CreateStudiosUi.routeBar(c,
                new int[]{15, 20}, 0, 50, at -> { },
                new String[]{"Aufw\u00e4rmen", "Rondo"},
                new String[]{"Passrhythmus", "Pressing"});
        for (String tag : new String[]{"create-detail-route-0",
                "create-detail-route-1", "create-detail-route-gap"}) {
            View painting = route.findViewWithTag(tag);
            assertTrue(tag + " present", painting != null);
            assertTrue(tag + " decorative",
                    painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO
                            || painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            assertTrue(tag + " not a target",
                    !painting.isClickable() && !painting.isFocusable());
            assertEquals(tag + " width", PremiumUi.dp(c, 84),
                    painting.getLayoutParams().width);
            assertEquals(tag + " height", PremiumUi.dp(c, 56),
                    painting.getLayoutParams().height);
        }
        LinearLayout first = (LinearLayout) route.getChildAt(1);
        LinearLayout copy = (LinearLayout) ((LinearLayout)
                first.getChildAt(0)).getChildAt(1);
        assertTrue("numeral in state line",
                ((TextView) copy.getChildAt(1)).getText().toString()
                        .startsWith("01"));
        assertEquals("DE name no hyphenation",
                android.text.Layout.HYPHENATION_FREQUENCY_NONE,
                ((TextView) copy.getChildAt(0))
                        .getHyphenationFrequency());
        LinearLayout drill = CreateStudiosUi.drillCard(c, 0,
                "Defending", "Block halten", "15 min",
                "Reason.", "Why whole.");
        View drillPainting = drill.findViewWithTag(
                "create-detail-drill");
        assertTrue("drill painting", drillPainting != null);
        assertEquals(PremiumUi.dp(c, 84),
                drillPainting.getLayoutParams().width);
        JSONArray blocks = new JSONArray(
                "[{\"name\":\"Rondo\",\"minutes\":15,"
                + "\"focus\":\"Pressing\"}]");
        CreateHubArt.Focal focal = new CreateHubArt.Focal(
                c, blocks, null);
        assertTrue("lead painting",
                focal.findViewWithTag("create-detail-lead-0") != null);
        CreateHubArt.Focal empty = new CreateHubArt.Focal(
                c, new JSONArray(), null);
        assertTrue("empty lead painting",
                empty.findViewWithTag(
                        "create-detail-lead-empty") != null);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("session");
        assertTrue("session route painting",
                a.body.findViewWithTag("create-detail-route-0")
                        != null
                        || a.body.findViewWithTag(
                                "create-detail-session-empty")
                                != null);
    }

    @Test
    public void closingGalleryHangsEveryClosingRoom() {
        // Iteration 21: twelve coaching ideas + model phases
        // each hang their own work, EN+DE; specific phrases
        // beat generic stems (past a press != pressing).
        assertEquals("breakpress", CreateBentoView.detailKind(
                "Getting past a press"));
        assertEquals("breakpress", CreateBentoView.detailKind(
                "Pressing \u00fcberspielen"));
        assertEquals("compact", CreateBentoView.detailKind(
                "Compact defensive shape"));
        assertEquals("compact", CreateBentoView.detailKind(
                "Kompakt verteidigen"));
        assertEquals("buildup", CreateBentoView.detailKind(
                "Building up from the back"));
        assertEquals("buildup", CreateBentoView.detailKind(
                "Spielaufbau"));
        assertEquals("overlap", CreateBentoView.detailKind(
                "Overlapping runs on the wing"));
        assertEquals("switching", CreateBentoView.detailKind(
                "Seitenwechsel"));
        assertEquals("thirdman", CreateBentoView.detailKind(
                "Third-man and combination play"));
        assertEquals("scanning", CreateBentoView.detailKind(
                "Scanning and quick decisions"));
        assertEquals("overload", CreateBentoView.detailKind(
                "Passing under an overload"));
        assertEquals("overload", CreateBentoView.detailKind(
                "\u00dcberzahl ausspielen"));
        assertEquals("finishing", CreateBentoView.detailKind(
                "Angriff"));
        assertEquals("pressing", CreateBentoView.detailKind(
                "Pressing together"));
        // Model room: saved-scenario empty state hangs the
        // empty frame (or scenario rows hang their works),
        // decorative, exact catalogue size, never a target.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("model");
        View work = a.body.findViewWithTag(
                "create-closing-scenarios-empty");
        if (work == null) {
            work = a.body.findViewWithTag(
                    "create-closing-scenario-0");
        }
        assertTrue("closing scenario work present", work != null);
        assertTrue("closing work decorative",
                work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        || work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        assertTrue("closing work not a target",
                !work.isClickable() && !work.isFocusable());
        assertEquals(PremiumUi.dp(a, 84),
                work.getLayoutParams().width);
        assertEquals(PremiumUi.dp(a, 56),
                work.getLayoutParams().height);
    }

    @Test
    public void journeyAndLadderRoomsHangTheirWorks() {
        // Iteration 22: journey stops + ladder stages each
        // hang their own work; progress/rubric paintings draw
        // the real stored states and 0/1/2 scores.
        assertEquals("journeylesson",
                CreateBentoView.journeyStopKind(0));
        assertEquals("journeymatch",
                CreateBentoView.journeyStopKind(1));
        assertEquals("journeydecision",
                CreateBentoView.journeyStopKind(2));
        assertEquals("journeydebrief",
                CreateBentoView.journeyStopKind(3));
        float[] states = CreateBentoView.journeyStates(
                new boolean[]{true, false, false, false}, 1);
        assertEquals(1f, states[0], 0.001f);
        assertEquals(0.5f, states[1], 0.001f);
        assertEquals(0f, states[3], 0.001f);
        assertEquals(0f, CreateBentoView.journeyStates(
                null, -1)[0], 0.001f);
        assertEquals("guided",
                CreateBentoView.ladderStageKind(0));
        assertEquals("constrained",
                CreateBentoView.ladderStageKind(1));
        assertEquals("free",
                CreateBentoView.ladderStageKind(2));
        float[] bars = CreateBentoView.rubricBars(
                new int[]{0, 1, 2, 9});
        assertEquals(0f, bars[0], 0.001f);
        assertEquals(0.5f, bars[1], 0.001f);
        assertEquals(1f, bars[2], 0.001f);
        assertEquals(1f, bars[3], 0.001f);
        assertEquals(0, CreateBentoView.rubricBars(null).length);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("session");
        for (String tag : new String[]{"create-journey-work",
                "create-journey-work-0", "create-journey-work-1",
                "create-journey-work-2", "create-journey-work-3",
                "create-ladder-work-stage"}) {
            View painting = a.body.findViewWithTag(tag);
            assertTrue(tag + " present", painting != null);
            assertTrue(tag + " decorative",
                    painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO
                            || painting.getImportantForAccessibility()
                            == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            assertTrue(tag + " not a target",
                    !painting.isClickable()
                            && !painting.isFocusable());
            assertEquals(tag + " width", PremiumUi.dp(a, 84),
                    painting.getLayoutParams().width);
            assertEquals(tag + " height", PremiumUi.dp(a, 56),
                    painting.getLayoutParams().height);
        }
        View progress = a.body.findViewWithTag(
                "create-journey-progress");
        assertTrue("journey progress spoken",
                String.valueOf(progress.getContentDescription())
                        .contains("."));
        View stage = a.body.findViewWithTag(
                "create-ladder-stage");
        assertTrue("ladder stage spoken",
                String.valueOf(stage.getContentDescription())
                        .contains("."));
    }

    @Test
    public void choiceIndexesHangTheirWorks() {
        // Iteration 23: every choice index hangs its work --
        // semantic choices picture what they name, phases and
        // ladder types map by place in both languages, and
        // predict options hang position works only so the
        // painting can never hint the model answer.
        assertEquals("pressing",
                CreateBentoView.choiceKind("Pressing together"));
        assertEquals("scanning",
                CreateBentoView.choiceKind("Scanning and quick decisions"));
        assertEquals("buildup", CreateBentoView.phaseKind(0));
        assertEquals("finishing", CreateBentoView.phaseKind(1));
        assertEquals("defending", CreateBentoView.phaseKind(2));
        assertEquals("endurance", CreateBentoView.phaseKind(3));
        assertEquals("activation",
                CreateBentoView.ladderTypeKind(0));
        assertEquals("rondo", CreateBentoView.ladderTypeKind(1));
        assertEquals("pressing",
                CreateBentoView.ladderTypeKind(2));
        assertEquals("matchday",
                CreateBentoView.ladderTypeKind(3));
        assertEquals("finishing",
                CreateBentoView.ladderTypeKind(4));
        assertEquals("journeylesson",
                CreateBentoView.optionKind(0));
        assertEquals("journeydecision",
                CreateBentoView.optionKind(2));
        assertEquals("journeylesson",
                CreateBentoView.optionKind(4));
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("session");
        View work = a.body.findViewWithTag("create-choice-work");
        assertTrue("choice work present", work != null);
        assertTrue("choice work decorative",
                work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        || work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        assertTrue("choice work not a target",
                !work.isClickable() && !work.isFocusable());
        assertEquals("choice work width", PremiumUi.dp(a, 84),
                work.getLayoutParams().width);
        assertEquals("choice work height", PremiumUi.dp(a, 56),
                work.getLayoutParams().height);
        View row = a.body.findViewWithTag("create-choice-row");
        assertTrue("choice row present", row != null);
        assertTrue("choice row is the one stop",
                row.isClickable() && row.isFocusable());
        assertTrue("choice row spoken",
                String.valueOf(row.getContentDescription())
                        .length() > 0);
    }

    @Test
    public void controlRoomsHangTheirWorks() {
        // Iteration 24: field plates, drawer heads and
        // disclosure rows hang the work their label names,
        // EN+DE; order traps pinned (DE focus label also
        // names the constraint, routine detail says detail).
        assertEquals("notebook",
                CreateBentoView.controlKind("Chapter name"));
        assertEquals("notebook",
                CreateBentoView.controlKind("Kapitelname"));
        assertEquals("weekload",
                CreateBentoView.controlKind("Minutes"));
        assertEquals("weekload",
                CreateBentoView.controlKind("Minuten"));
        assertEquals("scanning", CreateBentoView.controlKind(
                "Trainingsfokus / Einschr\u00e4nkung"));
        assertEquals("constrained",
                CreateBentoView.controlKind("Constraint"));
        assertEquals("free",
                CreateBentoView.controlKind("Organisation"));
        assertEquals("guided",
                CreateBentoView.controlKind("Progression"));
        assertEquals("reveal", CreateBentoView.controlKind(
                "Erfolg \u2014 was du sehen wirst"));
        assertEquals("library",
                CreateBentoView.controlKind("\u00dcbungswahl"));
        assertEquals("finishing",
                CreateBentoView.controlKind("Lernziel"));
        assertEquals("session",
                CreateBentoView.controlKind("Einheitendetails"));
        assertEquals("nearpost", CreateBentoView.controlKind(
                "Routinedetails zeigen"));
        assertEquals("weekload", CreateBentoView.controlKind(
                "Belastung, Hinweise und Zusagen zeigen"));
        assertEquals("rubric", CreateBentoView.controlKind(
                "Konsistenzpr\u00fcfung"));
        assertEquals("coach", CreateBentoView.controlKind(
                "Bevor etwas gesendet wird"));
        Context c = RuntimeEnvironment.getApplication();
        // Exhibit field plate: work hangs, label still names
        // the field, floor unchanged, work decorative.
        android.widget.EditText field =
                new android.widget.EditText(c);
        LinearLayout plate = CreateStudiosUi.exhibitFieldPlate(
                c, 1, "Minutes", field);
        View fieldWork = plate.findViewWithTag("create-field-work");
        assertTrue("field work present", fieldWork != null);
        assertTrue("field work decorative",
                fieldWork.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        || fieldWork.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        assertTrue("field work not a target",
                !fieldWork.isClickable() && !fieldWork.isFocusable());
        assertEquals("field work width", PremiumUi.dp(c, 84),
                fieldWork.getLayoutParams().width);
        assertEquals("field work height", PremiumUi.dp(c, 56),
                fieldWork.getLayoutParams().height);
        assertEquals(PremiumUi.dp(c, 56), field.getMinHeight());
        // Exhibit drawer: work quiet closed, full ink open,
        // head still the one spoken stop.
        LinearLayout drawer = CreateStudiosUi.exhibitProseDrawer(
                c, new HashSet<>(), "why24", "Worked example",
                "Summary line", false,
                Collections.singletonList("Full."));
        View drawerWork = drawer.findViewWithTag("create-drawer-work");
        assertTrue("drawer work present", drawerWork != null);
        assertEquals("drawer work quiet closed", 0.55f,
                drawerWork.getAlpha(), 0.001f);
        LinearLayout drawerHead = (LinearLayout) drawer.getChildAt(1);
        drawerHead.performClick();
        assertEquals("drawer work lit open", 1f,
                drawerWork.getAlpha(), 0.001f);
        assertTrue("drawer head spoken",
                String.valueOf(drawerHead.getContentDescription())
                        .contains("Summary line"));
        // Rendered rooms: hub disclosures and session fields
        // hang works; disclosure toggle still opens detail.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        View weekWork = a.body.findViewWithTag(
                "create-week-detail-toggle-work");
        assertTrue("week disclosure work", weekWork != null);
        assertEquals("week work width", PremiumUi.dp(a, 84),
                weekWork.getLayoutParams().width);
        View why = a.body.findViewWithTag("create-problem-door-why");
        assertTrue("door why row", why != null && why.isClickable()
                && why.getMinimumHeight() >= PremiumUi.dp(a, 56));
        a.showPage("session");
        assertTrue("session field work",
                a.body.findViewWithTag("create-field-work") != null);
        assertTrue("session drawer work",
                a.body.findViewWithTag("create-drawer-work") != null);
    }

    @Test
    public void roomHeadsHangTheirWorks() {
        // Iteration 25: every room head hangs the work its
        // title names, EN+DE; order traps pinned (reference
        // and week before teaching week, session design
        // before the session, drills for this plan before
        // the plan room). No head falls back to a generic
        // tile and no numeral spends gold.
        String[][] cases = {
                {"02 \u00b7 Plan and problem", "problem"},
                {"02 \u00b7 Plan und Problem", "problem"},
                {"03 \u00b7 Reference and week", "library"},
                {"03 \u00b7 Referenz und Woche", "library"},
                {"Teaching week", "weekload"},
                {"Trainingswoche", "weekload"},
                {"Set-piece shelf", "nearpost"},
                {"Standardsituationen", "nearpost"},
                {"Session design", "notebook"},
                {"Einheitenentwurf", "notebook"},
                {"The session", "session"},
                {"Die Einheit", "session"},
                {"Just create", "drillnew"},
                {"Einfach erstellen", "drillnew"},
                {"To the pitch", "matchday"},
                {"Auf den Platz", "matchday"},
                {"Coaching cycle", "modelstudio"},
                {"Trainerzyklus", "modelstudio"},
                {"Drills for this plan", "library"},
                {"\u00dcbungen f\u00fcr diesen Plan", "library"},
                {"Saved scenarios", "notebook"},
                {"Gespeicherte Szenarien", "notebook"},
                {"Chapter ladder", "guided"},
                {"Kapiteltreppe", "guided"},
                {"Predict first", "scanning"},
                {"Zuerst vorhersagen", "scanning"},
                {"Feedback", "coach"},
                {"R\u00fcckmeldung", "coach"},
        };
        for (String[] c : cases) {
            assertEquals(c[0], c[1],
                    CreateBentoView.roomKind(c[0]));
        }
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout head = CreateStudiosUi.roomHead(
                c, "03", "Chapter ladder");
        assertEquals("create-room-head", head.getTag());
        View work = head.findViewWithTag("create-room-work");
        assertTrue("room work present", work != null);
        assertTrue("room work decorative",
                work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        assertTrue("room work not a target",
                !work.isClickable() && !work.isFocusable());
        assertEquals("room work width", PremiumUi.dp(c, 84),
                work.getLayoutParams().width);
        assertEquals("room work height", PremiumUi.dp(c, 56),
                work.getLayoutParams().height);
        assertEquals("room work full ink", 1f, work.getAlpha(),
                0.001f);
        assertTrue("room head not a target",
                !head.isClickable() && !head.isFocusable());
        // Rendered rooms: hub and session heads hang works.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        assertTrue("hub room head",
                a.body.findViewWithTag("create-room-head") != null);
        assertTrue("hub room work",
                a.body.findViewWithTag("create-room-work") != null);
        a.showPage("session");
        assertTrue("session room head",
                a.body.findViewWithTag("create-room-head") != null);
        assertTrue("session room work",
                a.body.findViewWithTag("create-room-work") != null);
    }

    @Test
    public void doorsHangTheirWorks() {
        // Iteration 26: every Create door hangs the work its
        // title names, EN+DE; order traps pinned (commit
        // before Coach K, PDF before game model, stores
        // before model, plan/principle before save). No door
        // falls back to a generic tile; gold stays once, on
        // the primary arrow; legacy door() stays workless
        // for other families.
        String[][] cases = {
                {"\u2190 Create", "closing"},
                {"\u2190 Erstellen", "closing"},
                {"Save chapter", "notebook"},
                {"Kapitel speichern", "notebook"},
                {"Add chapter", "drillnew"},
                {"Kapitel hinzuf\u00fcgen", "drillnew"},
                {"Save plan \u2192 Game Model", "modelstudio"},
                {"Plan speichern \u2192 Spielmodell",
                        "modelstudio"},
                {"Open Drill Library", "library"},
                {"\u00dcbungsbibliothek \u00f6ffnen", "library"},
                {"Open the Game Model studio", "modelstudio"},
                {"Das Spielmodell-Studio \u00f6ffnen",
                        "modelstudio"},
                {"Check consistency (rule-based)", "rubric"},
                {"Konsistenz pr\u00fcfen (regelbasiert)",
                        "rubric"},
                {"Ask Coach K to critique (AI)", "coach"},
                {"Coach K um Kritik bitten (KI)", "coach"},
                {"Export Game Model as PDF", "notebook"},
                {"Spielmodell als PDF exportieren", "notebook"},
                {"One game model \u2014 all stores together",
                        "library"},
                {"Ein Spielmodell \u2014 alle Ablagen zusammen",
                        "library"},
                {"Done \u00b7 return to lesson", "journeylesson"},
                {"Fertig \u00b7 zur\u00fcck zur Lektion",
                        "journeylesson"},
                {"Save principle \u2192 Growth", "modelstudio"},
                {"Prinzip speichern \u2192 Wachstum",
                        "modelstudio"},
                {"Commit chapter \u2014 rubric + Coach K feedback",
                        "rubric"},
                {"Kapitel festschreiben \u2014 Rubrik + "
                        + "R\u00fcckmeldung von Coach K", "rubric"},
                {"Commit chapter \u2014 get rubric feedback",
                        "rubric"},
                {"Kapitel festschreiben \u2014 "
                        + "Rubrik-R\u00fcckmeldung erhalten",
                        "rubric"},
                {"Coach K challenge on this chapter (AI mentor)",
                        "coach"},
                {"Coach-K-Herausforderung zu diesem Kapitel "
                        + "(KI-Mentor)", "coach"},
                {"Try again", "reveal"},
                {"Erneut versuchen", "reveal"},
        };
        for (String[] c : cases) {
            assertEquals(c[0], c[1],
                    CreateBentoView.doorKind(c[0]));
        }
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout door = CreateStudiosUi.exhibitDoor(c,
                "Commit chapter \u2014 get rubric feedback",
                "Saved into the session above", true, () -> { });
        assertEquals("create-door", door.getTag());
        View work = door.findViewWithTag("create-door-work");
        assertTrue("door work present", work != null);
        assertTrue("door work decorative",
                work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        assertTrue("door work not a target",
                !work.isClickable() && !work.isFocusable());
        assertEquals("door work width", PremiumUi.dp(c, 84),
                work.getLayoutParams().width);
        assertEquals("door work height", PremiumUi.dp(c, 56),
                work.getLayoutParams().height);
        assertEquals("primary door work lit", 1f,
                work.getAlpha(), 0.001f);
        assertTrue("door still one stop",
                door.isClickable() && door.isFocusable());
        assertEquals("Commit chapter \u2014 get rubric "
                        + "feedback. Saved into the session above",
                String.valueOf(door.getContentDescription()));
        // Gold once: primary arrow gold, work carries none;
        // quiet door rests at 0.8 ink, arrow muted.
        LinearLayout row = (LinearLayout) door.getChildAt(1);
        TextView arrow = (TextView) row.getChildAt(
                row.getChildCount() - 1);
        assertEquals(TrequoTokens.EXHIBIT_GOLD,
                arrow.getCurrentTextColor());
        LinearLayout quiet = CreateStudiosUi.exhibitDoor(c,
                "Open Drill Library", "Every drill, searchable",
                false, () -> { });
        View quietWork = quiet.findViewWithTag("create-door-work");
        assertEquals("quiet door work at rest", 0.8f,
                quietWork.getAlpha(), 0.001f);
        // Legacy door for other families: no work hung.
        LinearLayout legacy = CreateStudiosUi.door(c,
                "Save chapter", "", true, () -> { });
        assertTrue("legacy door workless",
                legacy.findViewWithTag("create-door-work")
                        == null);
        // Rendered rooms: session back door + model doors
        // hang works in the real scroll.
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("session");
        assertTrue("session door work",
                a.body.findViewWithTag("create-door-work")
                        != null);
        a.showPage("model");
        assertTrue("model door work",
                a.body.findViewWithTag("create-door-work")
                        != null);
    }

    @Test
    public void actionsHangTheirWorks() {
        // Iteration 27: every Create icon action hangs the
        // work its word names, EN+DE; order traps pinned
        // (unlink before link, down before run, decision
        // and open-Learn before lesson). No action falls
        // back to a generic tile; no gold on the action;
        // legacy iconAction stays glyph-only for other
        // families.
        String[][] cases = {
                {"Find", "scanning"},
                {"Finden", "scanning"},
                {"Run", "speed"},
                {"Starten", "speed"},
                {"Unlink", "gap"},
                {"L\u00f6sen", "gap"},
                {"Link", "thirdman"},
                {"Verkn\u00fcpfen", "thirdman"},
                {"Up", "activation"},
                {"Hoch", "activation"},
                {"Down", "recovery"},
                {"Runter", "recovery"},
                {"Edit", "notebook"},
                {"Bearbeiten", "notebook"},
                {"Remove", "over"},
                {"Entfernen", "over"},
                {"Close", "closing"},
                {"Schlie\u00dfen", "closing"},
                {"Add", "drillnew"},
                {"Hinzuf\u00fcgen", "drillnew"},
                {"PDF", "notebook"},
                {"Drill", "drillnew"},
                {"\u00dcbung", "drillnew"},
                {"Lesson", "journeylesson"},
                {"Lektion", "journeylesson"},
                {"Open the lesson", "journeylesson"},
                {"Die Lektion \u00f6ffnen", "journeylesson"},
                {"Open Learn to choose today's lesson",
                        "library"},
                {"Lernen \u00f6ffnen, um die heutige "
                        + "Lektion zu w\u00e4hlen", "library"},
                {"Review the decision in the lesson",
                        "journeydecision"},
                {"Die Entscheidung in der Lektion ansehen",
                        "journeydecision"},
                {"Go to the decision in the lesson",
                        "journeydecision"},
                {"Zur Entscheidung in der Lektion",
                        "journeydecision"},
        };
        for (String[] c : cases) {
            assertEquals(c[0], c[1],
                    CreateBentoView.actionKind(c[0]));
        }
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout action = CreateStudiosUi.exhibitIconAction(
                c, SessionIcons.Kind.SEARCH, "Find",
                "Find drills", () -> { });
        View work = action.findViewWithTag("create-action-work");
        assertTrue("action work present", work != null);
        assertTrue("action work decorative",
                work.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        assertTrue("action work not a target",
                !work.isClickable() && !work.isFocusable());
        assertEquals("action work width", PremiumUi.dp(c, 84),
                work.getLayoutParams().width);
        assertEquals("action work height", PremiumUi.dp(c, 56),
                work.getLayoutParams().height);
        assertEquals("action work at rest", 0.8f,
                work.getAlpha(), 0.001f);
        assertTrue("action still one stop",
                action.isClickable() && action.isFocusable());
        assertEquals("Find drills",
                String.valueOf(action.getContentDescription()));
        // No gold on the action: arrow stays muted, gold
        // once remains the room primary door's alone.
        LinearLayout line = (LinearLayout) action.getChildAt(1);
        TextView arrow = (TextView) line.getChildAt(
                line.getChildCount() - 1);
        assertEquals(TrequoTheme.TEXT_MUTED,
                arrow.getCurrentTextColor());
        // Legacy action for other families: glyph only.
        LinearLayout legacy = CreateStudiosUi.iconAction(
                c, SessionIcons.Kind.SEARCH, "Find",
                "Find drills", () -> { });
        assertTrue("legacy action workless",
                legacy.findViewWithTag("create-action-work")
                        == null);
        // Rendered room: session actions hang works in the
        // real scroll (add-chapter action always stands).
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("session");
        assertTrue("session action work",
                a.body.findViewWithTag("create-action-work")
                        != null);
    }
}
