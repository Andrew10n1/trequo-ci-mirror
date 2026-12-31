package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * MatchLab simulator whole-family redesign (2026-12-30, base
 * 5c81116c, MatchLab internal 9/20): score, team talk,
 * decision index, guided forecast, stretch, half-time and
 * feed speak one plaque grammar -- data as plaque, no boxed
 * cards, no score bug/momentum bar, no gold pill/glyph,
 * gold only as the selected row hairline. Render assertions
 * for the judge subset at 411/320/XL/320-DE; behaviour,
 * tags, labels and handlers pinned by MatchSimulatorScreenTest
 * / MatchSimulatorHalfTimeViewTest beside this.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp")
public class MatchLabSimulatorExhibitTest {

    private static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out);
            }
        }
    }

    private static void assertPlaqueGrammar(View root, String where) {
        int plaques = 0;
        for (View v : all(root)) {
            assertFalse(where + ": no boxed card fill on " + v.getTag(),
                    v.getBackground() instanceof GradientDrawable);
            if ("matchlab-plaque".equals(v.getTag())
                    || "matchlab-score-plaque".equals(v.getTag())
                    || "matchlab-data-row".equals(v.getTag())
                    || "matchlab-uncertainty-plaque".equals(v.getTag())
                    || "matchlab-index-row".equals(v.getTag())
                    || "matchlab-empty-plaque".equals(v.getTag())
                    || "matchlab-plaque-line".equals(v.getTag())) {
                plaques++;
                assertTrue(where + ": plaque hairline " + v.getTag(),
                        v.getBackground() instanceof LayerDrawable);
            }
            if (v instanceof TextView) {
                assertNotEquals(where + ": no gold text "
                                + ((TextView) v).getText(),
                        PremiumUi.MARK_GOLD,
                        ((TextView) v).getCurrentTextColor());
                assertNotEquals(where + ": no gold text "
                                + ((TextView) v).getText(),
                        EditorialUi.GOLD,
                        ((TextView) v).getCurrentTextColor());
            }
        }
        assertTrue(where + ": plaques present", plaques > 0);
    }

    @Test public void plaqueGeometryPins() {
        assertEquals(0, MatchLabExhibit.PLAQUE_RADIUS_DP);
        assertTrue(MatchLabExhibit.PLAQUE_MIN_DP >= 48);
        assertEquals(44, MatchLabExhibit.INDEX_NUMERAL_COL_DP);
    }

    @Test public void scoreIsPlaqueNotBug() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout score = MatchLabExhibit.scorePlaque(c, "You",
                "2 – 1", "Opponent", "67' · 4-3-3 · Subs 2/5",
                "You 2 – 1 Opponent, 67'");
        assertEquals("matchlab-score-plaque", score.getTag());
        assertNotNull(score.getContentDescription());
        assertPlaqueGrammar(score, "score");
    }

    @Test public void halfTimeIsPlaqueFamily() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("buildUp", "goalKick", "playThrough");
        model.add("defend", "backPass", "press");
        model.add("transDef", "ballLoss", "counterPress");
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(model, "highPress",
                "training match", MatchSetup.GAME_STATE_LEVEL,
                20261203L, 3);
        MatchState state = engine.initial(setup);
        SimMoment halfTime = null;
        for (SimMoment m : engine.moments(setup)) {
            if (SimMoment.KIND_HALF_TIME.equals(m.kind)) halfTime = m;
        }
        assertNotNull(halfTime);
        SimStretch first = engine.resolve(state, new SimDecision(
                MatchSimulatorEngine.MOMENT_KICK_OFF,
                MatchSimulatorEngine.OPTION_PRESS_HIGH, ""));
        MatchSimulatorHalfTimeView view = new MatchSimulatorHalfTimeView(
                RuntimeEnvironment.getApplication(), first.nextState,
                halfTime, List.of(first),
                List.of("Pressing with no declared cover"), d -> { });
        assertPlaqueGrammar(view, "halftime");
        int min = Math.round(56 * view.getResources()
                .getDisplayMetrics().density);
        assertFalse(view.optionCards().isEmpty());
        for (LinearLayout option : view.optionCards()) {
            assertTrue("option plaque target",
                    option.getMinimumHeight() >= min);
            assertTrue("option hairline",
                    option.getBackground() instanceof LayerDrawable);
        }
        // Selecting moves the one gold hairline, nothing else.
        view.optionCards().get(0).performClick();
        assertTrue(view.optionCards().get(0).getBackground()
                instanceof LayerDrawable);
        assertPlaqueGrammar(view, "halftime-selected");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void optionRowSurvives320Xl() {
        Context c = RuntimeEnvironment.getApplication();
        SimOption option = new SimOption(
                MatchSimulatorEngine.OPTION_PRESS_HIGH,
                "Press high together", "Lock the far side");
        LinearLayout row = MatchSimulatorOptionCard.optionCard(
                c, option, false, false);
        row.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL row has height", row.getMeasuredHeight() > 0);
        assertPlaqueGrammar(row, "option-320xl");
    }

    @Test public void uncertaintyPlaqueHonestEnDe() {
        Context c = RuntimeEnvironment.getApplication();
        assertTrue(MatchLabExhibit.uncertaintyHead(false)
                .contains("not a prediction"));
        assertTrue(MatchLabExhibit.uncertaintyBody(false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.uncertaintyHead(true)
                .contains("keine Prognose"));
        assertTrue(MatchLabExhibit.uncertaintyBody(true)
                .contains("zurückgehalten statt erfunden"));
        LinearLayout en = MatchLabExhibit.uncertaintyPlaque(c, false,
                "Chance rates calibrated on 54 StatsBomb matches");
        assertEquals("matchlab-uncertainty-plaque", en.getTag());
        assertNotNull(en.getContentDescription());
        assertTrue(en.getContentDescription().toString()
                .contains("Uncertainty"));
        assertPlaqueGrammar(en, "uncertainty-en");
        LinearLayout de = MatchLabExhibit.uncertaintyPlaque(c, true, "");
        assertTrue(de.getContentDescription().toString()
                .contains("Unsicherheit"));
        assertPlaqueGrammar(de, "uncertainty-de");
    }

    @Test public void indexRowNumeralNoGlyph() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout row = MatchLabExhibit.indexRow(c, "01",
                "Press high together", "Lock the far side", true);
        assertEquals("matchlab-index-row", row.getTag());
        assertTrue(row.getBackground() instanceof LayerDrawable);
        for (View v : all(row)) {
            if (v instanceof TextView) {
                String t = String.valueOf(((TextView) v).getText());
                assertFalse(t.contains("●"));
                assertFalse(t.contains("○"));
                assertFalse(t.contains("◆"));
            }
        }
        assertPlaqueGrammar(row, "index-row");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void uncertaintyPlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout plaque = MatchLabExhibit.uncertaintyPlaque(c, true,
                "Chancenraten kalibriert an 54 StatsBomb-Spielen "
                        + "(1274 Schüsse); keine Prognose.");
        plaque.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE uncertainty plaque has height",
                plaque.getMeasuredHeight() > 0);
        assertPlaqueGrammar(plaque, "uncertainty-320xl-de");
    }

    @Test public void deskGrammarWordsNotGlyphs() {
        assertEquals("Shots", MatchLabExhibit.stripGlyphEdges("\u25ce Shots"));
        assertEquals("Decide", MatchLabExhibit.stripGlyphEdges("Decide \u2192"));
        assertEquals("Back", MatchLabExhibit.stripGlyphEdges("\u2190 Back"));
        assertEquals("\u2715", MatchLabExhibit.stripGlyphEdges("\u2715"));
        assertEquals("0\u201315", MatchLabExhibit.stripGlyphEdges("0\u201315"));
        assertFalse(MatchLabExhibit.legendWords(false).contains("\u25cf"));
        assertFalse(MatchLabExhibit.legendWords(true).contains("\u25cb"));
        assertTrue(MatchLabExhibit.legendWords(true).contains("Markierung"));
        assertEquals("Held", MatchLabExhibit.statusWord("held", false));
        assertEquals("Offengelegt", MatchLabExhibit.statusWord("exposed", true));
        assertEquals("Nicht getestet", MatchLabExhibit.statusWord("x", true));
        assertEquals(MatchLabExhibit.legendWords(true),
                MatchSimulatorChrome.legend(true));
    }

    @Test public void deskIndexAndChoiceTabPlaque() {
        Context c = RuntimeEnvironment.getApplication();
        final boolean[] hit = {false};
        LinearLayout row = MatchLabExhibit.indexAction(c, "01",
                "Video study", "Open video study", () -> hit[0] = true);
        assertEquals("matchlab-index-row", row.getTag());
        assertTrue(row.isClickable());
        assertEquals("Open video study",
                String.valueOf(row.getContentDescription()));
        row.performClick();
        assertTrue(hit[0]);
        assertPlaqueGrammar(row, "desk-index");
        TextView chosen = MatchLabExhibit.choiceTab(c,
                "\u25ce Sch\u00fcsse", true, true, () -> { });
        assertEquals("Sch\u00fcsse", String.valueOf(chosen.getText()));
        assertTrue(String.valueOf(chosen.getContentDescription())
                .contains("ausgew\u00e4hlt"));
        assertTrue(chosen.getBackground() instanceof LayerDrawable);
        assertTrue(chosen.getMinimumHeight() >= Math.round(56
                * c.getResources().getDisplayMetrics().density));
        LinearLayout empty = MatchLabExhibit.emptyPlaque(c,
                "No match events yet", "Log events first.");
        assertEquals("matchlab-empty-plaque", empty.getTag());
        assertPlaqueGrammar(empty, "desk-empty");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void deskIndexSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout row = MatchLabExhibit.indexAction(c, "11",
                "Spiel-Simulator", "Spiel-Simulator \u00f6ffnen", () -> { });
        row.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE desk index has height",
                row.getMeasuredHeight() > 0);
        assertPlaqueGrammar(row, "desk-index-320xl-de");
    }

    @Test public void markerAndKindWordsNotColourOrGlyph() {
        assertEquals("Goal, us", MatchLabExhibit.markerWord("goal", true, false));
        assertEquals("Tor, Gegner", MatchLabExhibit.markerWord("goal", false, true));
        assertEquals("Karte", MatchLabExhibit.markerWord("card", false, true));
        assertEquals("Offenlegung, wir",
                MatchLabExhibit.markerWord("exposure", true, true));
        assertTrue(MatchLabExhibit.legendWords(false).contains("Cream: us"));
        assertTrue(MatchLabExhibit.legendWords(true).contains("Creme: wir"));
        SimOption press = new SimOption(
                MatchSimulatorEngine.OPTION_PRESS_HIGH, "Press", "");
        assertEquals("Forward", MatchSimulatorOptionCard.kindWord(press, false));
        assertEquals("Vorw\u00e4rts", MatchSimulatorOptionCard.kindWord(press, true));
        assertFalse(MatchSimulatorOptionCard.iconFor(press).contains("\u25b2"));
    }

    @Test public void artworkFrameAndNumberedOption() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout frame = MatchLabExhibit.artworkFrame(c,
                MatchLabExhibit.legendWords(true));
        assertEquals("matchlab-artwork-frame", frame.getTag());
        assertTrue(frame.getBackground() instanceof LayerDrawable);
        SimOption option = new SimOption(
                MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS,
                "Fresh legs", "Wide players");
        LinearLayout row = MatchSimulatorOptionCard.optionCard(
                c, option, true, false, "03");
        String desc = String.valueOf(row.getContentDescription());
        assertTrue(desc.startsWith("03. "));
        assertTrue(desc.contains("Fresh legs"));
        boolean numeralShown = false;
        for (View v : all(row)) {
            if (v instanceof TextView
                    && "03".equals(String.valueOf(((TextView) v).getText()))) {
                numeralShown = true;
            }
        }
        assertTrue("numeral column shown", numeralShown);
        assertPlaqueGrammar(row, "numbered-option");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void artworkFrameSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout frame = MatchLabExhibit.artworkFrame(c,
                MatchLabExhibit.legendWords(true));
        frame.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE artwork frame has height",
                frame.getMeasuredHeight() > 0);
    }

    @Test public void debriefCaptionAndActionWordsEnDe() {
        assertTrue(MatchLabExhibit.debriefCaption(false)
                .contains("Cream: our events"));
        assertTrue(MatchLabExhibit.debriefCaption(true)
                .contains("Creme: unsere Ereignisse"));
        assertFalse(MatchLabExhibit.debriefCaption(false).contains("Gold"));
        assertFalse(MatchLabExhibit.debriefCaption(true).contains("Gold"));
        assertEquals("Mark as the decisive moment",
                MatchLabExhibit.actionWord("markDecisive", false));
        assertEquals("Als entscheidenden Moment markieren",
                MatchLabExhibit.actionWord("markDecisive", true));
        assertEquals("Clip speichern",
                MatchLabExhibit.actionWord("saveClip", true));
        assertEquals("Abbrechen", MatchLabExhibit.actionWord("cancel", true));
    }

    @Test public void debriefArtworkFrameCaptionWhole() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout frame = MatchLabExhibit.artworkFrame(c,
                MatchLabExhibit.debriefCaption(true));
        assertEquals("matchlab-artwork-frame", frame.getTag());
        boolean caption = false;
        for (View v : all(frame)) {
            if ("matchlab-artwork-caption".equals(v.getTag())) {
                caption = String.valueOf(((TextView) v).getText())
                        .contains("Rote Kreuze");
            }
        }
        assertTrue("DE debrief caption in frame", caption);
        assertPlaqueGrammar(frame, "debrief-artwork");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void debriefArtworkSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout frame = MatchLabExhibit.artworkFrame(c,
                MatchLabExhibit.debriefCaption(true));
        frame.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE debrief artwork has height",
                frame.getMeasuredHeight() > 0);
    }

    @Test public void studyRoomWordsEnDe() {
        assertEquals("Reveal the freeze frame",
                MatchLabExhibit.roomWord("ffReveal", false));
        assertEquals("Standbild zeigen",
                MatchLabExhibit.roomWord("ffReveal", true));
        assertTrue(MatchLabExhibit.roomWord("selfMarkBody", true)
                .contains("keine Expertennote"));
        assertTrue(MatchLabExhibit.roomWord("youtubeLine", true)
                .contains("nichts heruntergeladen"));
        assertEquals("Schwung", MatchSimulatorChrome.momentumWord(true));
        assertEquals("Momentum", MatchSimulatorChrome.momentumWord(false));
    }

    @Test public void figuresSpokenNamesBothTeamsEnDe() {
        assertEquals("Shots: France 14, Croatia 15",
                MatchLabExhibit.figuresSpoken("Shots", "14", "15", false));
        assertEquals("Schüsse: Frankreich 14, Kroatien 15",
                MatchLabExhibit.figuresSpoken("Schüsse", "14", "15", true));
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void studyRoomPlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.roomWord("studyClipsHead", true)));
        room.addView(MatchLabExhibit.plaqueLine(c, null,
                MatchLabExhibit.roomWord("studyClipsBody", true)));
        room.addView(MatchLabExhibit.indexRow(c, "01",
                MatchLabExhibit.roomWord("ffStep1", true), null, false));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE study room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "study-room-320xl-de");
    }

    @Test public void clipRoomWordsEnDe() {
        assertEquals("Save in / out",
                MatchLabExhibit.clipWord("saveInOut", false));
        assertEquals("Ein / Aus speichern",
                MatchLabExhibit.clipWord("saveInOut", true));
        assertTrue(MatchLabExhibit.clipWord("tickSaw", true)
                .contains("keine Note"));
        assertTrue(MatchLabExhibit.clipWord("noOutcomeYet", true)
                .contains("entworfen, nicht getestet"));
        assertEquals("Studien-Clip",
                MatchLabExhibit.clipWord("studyClip", true));
        assertEquals("Stage 3 \u2014 Feedback",
                MatchLabExhibit.clipWord("ffStage3", false));
    }

    @Test public void clipRoomHonestyKeptEnDe() {
        assertTrue(MatchLabExhibit.clipWord("designRoutine", false)
                .contains("can't be rehearsed here"));
        assertTrue(MatchLabExhibit.clipWord("ffNotRecorded", true)
                .contains("unveraendert".replace("ae", "\u00e4")));
        assertTrue(MatchLabExhibit.clipWord("practiceIntro", true)
                .contains("Portfolio"));
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void clipRoomPlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.clipWord("whatHappened", true)));
        room.addView(MatchLabExhibit.plaqueLine(c, null,
                MatchLabExhibit.clipWord("designRoutine", true)));
        room.addView(MatchLabExhibit.indexRow(c, "03",
                MatchLabExhibit.clipWord("ffStage3", true), null, false));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.clipWord("noMomentsHead", true),
                MatchLabExhibit.clipWord("noMomentsBody", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE clip room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "clip-room-320xl-de");
    }

    @Test public void fullTimeWordsEnDe() {
        assertTrue(MatchLabExhibit.fullTimeWord("reportState", false)
                .contains("not a"));
        assertTrue(MatchLabExhibit.fullTimeWord("reportState", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.fullTimeWord("reportState", true)
                .contains("keine Prognose"));
        assertTrue(MatchLabExhibit.fullTimeWord("reportState", true)
                .contains("zur\u00fcckgehalten statt erfunden"));
        assertTrue(MatchLabExhibit.fullTimeWord("oppCaption", false)
                .contains("Cream dots"));
        assertTrue(MatchLabExhibit.fullTimeWord("oppCaption", true)
                .contains("Cremefarbene Punkte"));
        assertEquals("How they adapted",
                MatchLabExhibit.fullTimeWord("oppTimeline", false));
        assertEquals("So haben sie sich angepasst",
                MatchLabExhibit.fullTimeWord("oppTimeline", true));
        assertTrue(MatchLabExhibit.fullTimeWord("declaredRule", true)
                .contains("keine versteckten"));
    }

    @Test public void fullTimeRoomsPlaqueGrammar() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout timeline = OpponentBriefView.timelineCard(c, null);
        assertEquals("sim.opponent.timeline", timeline.getTag());
        assertPlaqueGrammar(timeline, "opp-timeline-empty");
        LinearLayout figure = MatchdayReportView.statCell(c,
                "Illustrative xG", "1.20\u20130.80");
        assertPlaqueGrammar(figure, "report-figure");
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, false,
                MatchLabExhibit.fullTimeWord("reportState", false)));
        room.addView(MatchLabExhibit.artworkFrame(c,
                MatchLabExhibit.fullTimeWord("oppCaption", false)));
        assertPlaqueGrammar(room, "fulltime-room");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void fullTimePlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.fullTimeWord("oppTimeline", true)));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true,
                MatchLabExhibit.fullTimeWord("reportState", true)));
        room.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.fullTimeWord("adaptationResponse", true),
                "50%"));
        room.addView(MatchLabExhibit.indexRow(c, "01",
                MatchLabExhibit.fullTimeWord("oppNever", true),
                MatchLabExhibit.fullTimeWord("declaredRule", true),
                false));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE full-time room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "fulltime-320xl-de");
    }

    @Test public void liveWordsEnDe() {
        assertEquals("Counted by hand",
                MatchLabExhibit.liveWord("countedLabel", false));
        assertTrue(MatchLabExhibit.liveWord("countedLabel", true)
                .contains("Von Hand"));
        assertTrue(MatchLabExhibit.liveWord("countedBody", false)
                .contains("not measured tracking"));
        assertTrue(MatchLabExhibit.liveWord("countedBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.liveWord("countedBody", true)
                .contains("kein gemessenes"));
        assertTrue(MatchLabExhibit.liveWord("countedBody", true)
                .contains("statt erfunden"));
        assertTrue(MatchLabExhibit.liveWord("zoneNone", true)
                .contains("Keine Zone"));
        assertEquals("selected",
                MatchLabExhibit.liveWord("selected", false));
    }

    @Test public void liveRoomPlaqueGrammar() {
        Context c = RuntimeEnvironment.getApplication();
        java.util.Map<String, String> values =
                new java.util.HashMap<>();
        KeyValueStore kv = new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String v = values.get(key);
                return v == null ? fallback : v;
            }
            @Override public void put(String key, String value) {
                values.put(key, value);
            }
        };
        LinearLayout room = LiveMatchdayView.create(c, kv,
                () -> { }, () -> { });
        assertPlaqueGrammar(room, "live-room");
        boolean counted = false;
        for (View v : all(room)) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().contains(
                    "withheld rather than invented")) counted = true;
            if (v instanceof TextView) {
                assertNotEquals("live: no gold clock/next text",
                        PremiumUi.GOLD,
                        ((TextView) v).getCurrentTextColor());
            }
        }
        assertTrue("live: uncertainty above figures", counted);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void livePlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.liveWord("countedLabel", true)));
        room.addView(MatchLabExhibit.plaqueLine(c, null,
                MatchLabExhibit.liveWord("countedBody", true)));
        room.addView(MatchLabExhibit.scorePlaque(c, "Wir", "1 \u2013 0",
                "Gegner", "Spielstand",
                MatchLabExhibit.liveWord("figuresSpoken", true)));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.liveWord("nextStep", true),
                MatchLabExhibit.liveWord("zoneNone", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE live room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "live-room-320xl-de");
    }

    @Test public void halfWordsEnDe() {
        assertEquals("The interval read",
                MatchLabExhibit.halfWord("readLabel", false));
        assertTrue(MatchLabExhibit.halfWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.halfWord("readBody", true)
                .contains("statt erfunden"));
        assertEquals("selected",
                MatchLabExhibit.halfWord("selected", false));
        assertTrue(MatchLabExhibit.halfWord("blockedWord", true)
                .contains("Noch nicht"));
        assertTrue(MatchLabExhibit.halfWord("figuresSpoken", true)
                .contains("Halbzeit"));
    }

    @Test public void intervalRoomUncertaintyAboveFigures() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("buildUp", "goalKick", "playThrough");
        model.add("defend", "backPass", "press");
        model.add("transDef", "ballLoss", "counterPress");
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(model, "highPress",
                "training match", MatchSetup.GAME_STATE_LEVEL,
                20261203L, 3);
        MatchState state = engine.initial(setup);
        SimMoment halfTime = null;
        for (SimMoment m : engine.moments(setup)) {
            if (SimMoment.KIND_HALF_TIME.equals(m.kind)) halfTime = m;
        }
        assertNotNull(halfTime);
        SimStretch first = engine.resolve(state, new SimDecision(
                MatchSimulatorEngine.MOMENT_KICK_OFF,
                MatchSimulatorEngine.OPTION_PRESS_HIGH, ""));
        MatchSimulatorHalfTimeView view = new MatchSimulatorHalfTimeView(
                RuntimeEnvironment.getApplication(), first.nextState,
                halfTime, List.of(first), List.of(), d -> { });
        assertPlaqueGrammar(view, "interval-room");
        int uncertaintyAt = -1, scoreAt = -1, at = 0;
        boolean emptyPlaque = false;
        for (View v : all(view)) {
            if ("matchlab-uncertainty-plaque".equals(v.getTag())
                    && uncertaintyAt < 0) uncertaintyAt = at;
            if ("matchlab-score-plaque".equals(v.getTag())
                    && scoreAt < 0) scoreAt = at;
            if ("matchlab-empty-plaque".equals(v.getTag())) {
                emptyPlaque = true;
            }
            at++;
        }
        assertTrue("uncertainty present", uncertaintyAt >= 0);
        assertTrue("score plaque present", scoreAt >= 0);
        assertTrue("uncertainty above figures",
                uncertaintyAt < scoreAt);
        assertTrue("failing empty is plaque", emptyPlaque);
        view.optionCards().get(0).performClick();
        boolean chosenWord = false;
        for (View v : all(view.optionCards().get(0))) {
            if ("sim.halftime.selectedWord".equals(v.getTag())
                    && v.getVisibility() == View.VISIBLE) {
                chosenWord = true;
            }
        }
        assertTrue("selected word visible, not gold only", chosenWord);
        assertPlaqueGrammar(view, "interval-room-selected");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void intervalPlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.displayHead(c, "Halbzeit"));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true,
                MatchLabExhibit.halfWord("readBody", true)));
        room.addView(MatchLabExhibit.scorePlaque(c, "Du", "1 \u2013 0",
                "Gegner", "45'",
                MatchLabExhibit.halfWord("figuresSpoken", true)));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.halfWord("blockedWord", true),
                MatchLabExhibit.halfWord("defendLabel", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE interval room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "interval-room-320xl-de");
    }

    @Test public void guideWordsEnDe() {
        assertEquals("The guided decision",
                MatchLabExhibit.guideWord("roomHead", false));
        assertTrue(MatchLabExhibit.guideWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.guideWord("readBody", true)
                .contains("statt erfunden"));
        assertEquals("selected",
                MatchLabExhibit.guideWord("selected", false));
        assertEquals("Schwung",
                MatchLabExhibit.guideWord("momentumLabel", true));
        assertTrue(MatchLabExhibit.guideWord("outcomeHead", true)
                .contains("Sequenzen"));
    }

    @Test public void guidedRoomUncertaintyAboveForecast() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("defend", "backPass", "press");
        OpponentProfile opp = new OpponentProfile("counter",
                "Counter-attacking", "4-4-2", "counter", "authored",
                "training opponent", 0.4, "", new String[0]);
        MatchState state = new MatchState(45, 1, 1, 0, 55, 40, 1,
                "4-3-3", m, opp, 3, 42L);
        List<SimOption> opts = new ArrayList<>();
        opts.add(new SimOption(
                MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE,
                "Add rest defence", ""));
        SimMoment moment = new SimMoment("half-time", 45,
                SimMoment.KIND_HALF_TIME, "Half-time", "Situation", opts);
        LinearLayout card = GuidedDecisionView.guidanceCard(
                RuntimeEnvironment.getApplication(),
                ScaffoldingPolicy.Stage.GUIDED,
                ScaffoldingPolicy.TYPE_HALF_TIME_TALK, state, moment,
                moment.options.get(0), false, null);
        assertPlaqueGrammar(card, "guided-room");
        int uncertaintyAt = -1, frameAt = -1, at = 0;
        for (View v : all(card)) {
            if ("matchlab-uncertainty-plaque".equals(v.getTag())
                    && uncertaintyAt < 0) uncertaintyAt = at;
            if ("matchlab-artwork-frame".equals(v.getTag())
                    && frameAt < 0) frameAt = at;
            at++;
        }
        assertTrue("uncertainty present", uncertaintyAt >= 0);
        assertTrue("pitch strip framed", frameAt >= 0);
        assertTrue("uncertainty above forecast artwork",
                uncertaintyAt < frameAt);
        LinearLayout talks = GuidedDecisionView.talkPicker(
                RuntimeEnvironment.getApplication(),
                ScaffoldingPolicy.Stage.GUIDED, state,
                DecisionForecast.TALK_CALM_FIX, false, id -> { });
        assertPlaqueGrammar(talks, "guided-talk");
        boolean chosenWord = false;
        for (View v : all(talks)) {
            if (v instanceof TextView && ((TextView) v).getText() != null
                    && ((TextView) v).getText().toString()
                            .contains("selected")) {
                chosenWord = true;
            }
        }
        assertTrue("selected word visible, not gold only", chosenWord);
        LinearLayout empty = GuidedDecisionView.decisionTimeline(
                RuntimeEnvironment.getApplication(), new ArrayList<>());
        boolean emptyPlaque = false;
        for (View v : all(empty)) {
            if ("matchlab-empty-plaque".equals(v.getTag())) {
                emptyPlaque = true;
            }
        }
        assertTrue("empty timeline is plaque", emptyPlaque);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void guidePlaqueSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.guideWord("roomHead", true)));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true,
                MatchLabExhibit.guideWord("readBody", true)));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.guideWord("momentumLabel", true),
                MatchLabExhibit.guideWord("figuresSpoken", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE guided room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "guided-room-320xl-de");
    }

    @Test public void playWordsEnDe() {
        assertEquals("The decision",
                MatchLabExhibit.playWord("decisionLabel", false));
        assertEquals("Die Entscheidung",
                MatchLabExhibit.playWord("decisionLabel", true));
        assertEquals("Choose one adjustment",
                MatchLabExhibit.playWord("chooseHead", false));
        assertTrue(MatchLabExhibit.playWord("chooseHead", true)
                .contains("Anpassung"));
        assertTrue(MatchLabExhibit.playWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.playWord("readBody", true)
                .contains("statt erfunden"));
        assertEquals("selected",
                MatchLabExhibit.playWord("selected", false));
    }

    @Test public void selectedOptionKindAndWordVisible() {
        Context c = RuntimeEnvironment.getApplication();
        SimOption option = new SimOption(
                MatchSimulatorEngine.OPTION_PRESS_HIGH,
                "Press high", "Trigger on the back pass");
        LinearLayout row = MatchSimulatorOptionCard.optionCard(
                c, option, false, false, "01", true);
        boolean kind = false;
        for (View v : all(row)) {
            if ("sim.option.kind".equals(v.getTag())) {
                String t = String.valueOf(((TextView) v).getText());
                kind = t.contains("Forward") && t.contains("selected");
            }
        }
        assertTrue("kind + selected word visible", kind);
        assertTrue(String.valueOf(row.getContentDescription())
                .contains("Selected"));
        assertPlaqueGrammar(row, "selected-option");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void playRoomSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.playWord("decisionLabel", true)));
        room.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.playWord("chooseHead", true)));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true,
                MatchLabExhibit.playWord("readBody", true)));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.playWord("emptyHead", true),
                MatchLabExhibit.playWord("nextStep", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE play room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "play-room-320xl-de");
    }

    @Test public void recordWordsEnDe() {
        assertEquals("Your own record",
                MatchLabExhibit.recordWord("trendsLabel", false));
        assertEquals("Die eigene Bilanz",
                MatchLabExhibit.recordWord("trendsLabel", true));
        assertTrue(MatchLabExhibit.recordWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.recordWord("readBody", true)
                .contains("statt erfunden"));
        assertEquals("selected",
                MatchLabExhibit.recordWord("selected", false));
        assertEquals("H\u00f6chster Wert",
                MatchLabExhibit.recordWord("best", true));
        assertEquals("Eingetragen",
                MatchLabExhibit.recordWord("doneLabel", true));
    }

    @Test public void verdictAndCountedBoardArePlaques() {
        Context c = RuntimeEnvironment.getApplication();
        View verdict = MatchInsightViews.verdictChip(c, "TOO_THIN", true);
        assertNotNull(verdict);
        assertPlaqueGrammar(verdict, "verdict-plaque-de");
        assertTrue(String.valueOf(verdict.getContentDescription())
                .contains("zu wenig daten"));
        java.util.List<StatsBombAnalysis.PlayerCount> rows =
                new ArrayList<>();
        rows.add(new StatsBombAnalysis.PlayerCount("A", 9));
        rows.add(new StatsBombAnalysis.PlayerCount("B", 3));
        View board = MatchInsightViews.leaderboard(c, "Most pressures", rows);
        assertNotNull(board);
        assertPlaqueGrammar(board, "counted-board");
        int uncertaintyAt = -1, dataAt = -1, at = 0;
        for (View v : all(board)) {
            if ("matchlab-uncertainty-plaque".equals(v.getTag())
                    && uncertaintyAt < 0) uncertaintyAt = at;
            if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) {
                dataAt = at;
            }
            at++;
        }
        assertTrue("uncertainty present", uncertaintyAt >= 0);
        assertTrue("uncertainty above counted figures",
                uncertaintyAt < dataAt);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void recordRoomSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.recordWord("trendsLabel", true)));
        room.addView(MatchLabExhibit.head(c,
                MatchLabExhibit.recordWord("opponentLabel", true)));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true,
                MatchLabExhibit.recordWord("readBody", true)));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.recordWord("emptyHead", true),
                MatchLabExhibit.recordWord("nextStep", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE record room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "record-room-320xl-de");
    }

    @Test public void entryWordsEnDe() {
        assertEquals("Match simulator \u00b7 Setup",
                MatchLabExhibit.entryWord("setupLabel", false));
        assertEquals("Spiel-Simulator \u00b7 Einrichtung",
                MatchLabExhibit.entryWord("setupLabel", true));
        assertTrue(MatchLabExhibit.entryWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.entryWord("readBody", true)
                .contains("statt erfunden"));
        assertEquals("selected",
                MatchLabExhibit.entryWord("selected", false));
        assertEquals("ausgew\u00e4hlt",
                MatchLabExhibit.entryWord("selected", true));
        assertEquals("Deine Lesart",
                MatchLabExhibit.entryWord("readingLabel", true));
    }

    @Test public void entryRoomsArePlaquesSelectedWordVisible() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.entryWord("setupLabel", false)));
        room.addView(MatchLabExhibit.displayHead(c,
                "Set up the match"));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, false,
                MatchLabExhibit.entryWord("readBody", false)));
        TextView chosen = MatchLabExhibit.choiceTab(c,
                "League game \u00b7 " + MatchLabExhibit.entryWord(
                        "selected", false), true, false, () -> { });
        chosen.setTag("matchsim.context.league");
        room.addView(chosen);
        room.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.entryWord("figuresSpoken", false),
                "3 \u2013 1"));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                "No events logged", "Log events first."));
        assertPlaqueGrammar(room, "entry-room");
        assertTrue(String.valueOf(chosen.getText())
                .contains("selected"));
        assertTrue(String.valueOf(chosen.getContentDescription())
                .contains("selected"));
        int uncertaintyAt = -1, dataAt = -1, at = 0;
        for (View v : all(room)) {
            if ("matchlab-uncertainty-plaque".equals(v.getTag())
                    && uncertaintyAt < 0) uncertaintyAt = at;
            if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) {
                dataAt = at;
            }
            at++;
        }
        assertTrue("uncertainty above figures",
                uncertaintyAt >= 0 && uncertaintyAt < dataAt);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void entryRoomSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.entryWord("reviewLabel", true)));
        room.addView(MatchLabExhibit.displayHead(c,
                "Spiel-R\u00fcckblick"));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true,
                MatchLabExhibit.entryWord("readBody", true)));
        room.addView(MatchLabExhibit.choiceTab(c,
                "Neue R\u00fcckschau \u00b7 " + MatchLabExhibit
                        .entryWord("selected", true),
                true, true, () -> { }));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.entryWord("emptyHead", true),
                MatchLabExhibit.entryWord("nextStep", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE entry room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "entry-room-320xl-de");
    }

    @Test public void searchWordsEnDeWhole() {
        assertEquals("Match search \u00b7 Catalogue",
                MatchLabExhibit.searchWord("roomLabel", false));
        assertEquals("Spielsuche \u00b7 Katalog",
                MatchLabExhibit.searchWord("roomLabel", true));
        assertTrue(MatchLabExhibit.searchWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.searchWord("readBody", true)
                .contains("statt erfunden"));
        assertEquals("selected",
                MatchLabExhibit.searchWord("selected", false));
        assertEquals("ausgew\u00e4hlt",
                MatchLabExhibit.searchWord("selected", true));
        assertTrue(MatchLabExhibit.searchWord("hubLabel", true)
                .contains("pers\u00f6nliche Bildung"));
    }

    @Test public void searchRoomReadAboveRowsSelectedVisible() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.searchWord("roomLabel", false)));
        room.addView(MatchLabExhibit.displayHead(c, "Find a match"));
        LinearLayout read = MatchLabExhibit.plaque(c);
        read.setTag("matchlab-search-read-plaque");
        read.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.searchWord("readLabel", false)));
        room.addView(read);
        TextView chosen = MatchLabExhibit.choiceTab(c,
                "Bundesliga \u00b7 " + MatchLabExhibit.searchWord(
                        "selected", false), true, false, () -> { });
        room.addView(chosen);
        room.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.searchWord("figuresSpoken", false),
                "80"));
        assertPlaqueGrammar(room, "search-room");
        assertTrue(String.valueOf(chosen.getText())
                .contains("selected"));
        int readAt = -1, dataAt = -1, at = 0;
        for (View v : all(room)) {
            if ("matchlab-search-read-plaque".equals(v.getTag())
                    && readAt < 0) readAt = at;
            if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) {
                dataAt = at;
            }
            at++;
        }
        assertTrue("read above counted rows",
                readAt >= 0 && readAt < dataAt);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void searchRoomSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.searchWord("roomLabel", true)));
        room.addView(MatchLabExhibit.displayHead(c, "Spiel finden"));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.searchWord("readLabel", true),
                MatchLabExhibit.searchWord("readBody", true)));
        room.addView(MatchLabExhibit.choiceTab(c,
                "Bundesliga \u00b7 " + MatchLabExhibit.searchWord(
                        "selected", true), true, true, () -> { }));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.searchWord("emptyHead", true),
                MatchLabExhibit.searchWord("nextStep", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE search room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "search-room-320xl-de");
    }

    @Test public void guidedWordsEnDeWhole() {
        assertEquals("Analyse \u00b7 Guided match analysis",
                MatchLabExhibit.guidedWord("roomLabel", false));
        assertTrue(MatchLabExhibit.guidedWord("roomLabel", true)
                .contains("Gef\u00fchrte Spielanalyse"));
        assertTrue(MatchLabExhibit.guidedWord("readBody", false)
                .contains("Commit before anything is revealed"));
        assertTrue(MatchLabExhibit.guidedWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.guidedWord("readBody", true)
                .contains("statt erfunden"));
        assertTrue(MatchLabExhibit.guidedWord("stageSolo", false)
                .contains("no reveal before the full report"));
        assertTrue(MatchLabExhibit.guidedWord("stageSolo", true)
                .contains("keine Aufl\u00f6sung vor dem Bericht"));
        assertEquals("selected",
                MatchLabExhibit.guidedWord("selected", false));
        assertEquals("ausgew\u00e4hlt",
                MatchLabExhibit.guidedWord("selected", true));
    }

    @Test public void guidedRoomReadAboveChoicesSelectedVisible() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.guidedWord("roomLabel", false)));
        room.addView(MatchLabExhibit.displayHead(c,
                "Analyse a match"));
        LinearLayout read = MatchLabExhibit.plaque(c);
        read.setTag("matchlab-guided-read-plaque");
        read.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.guidedWord("readLabel", false),
                MatchLabExhibit.guidedWord("readBody", false)));
        room.addView(read);
        TextView chosen = MatchLabExhibit.choiceTab(c,
                "Full match \u00b7 " + MatchLabExhibit.guidedWord(
                        "selected", false), true, false, () -> { });
        room.addView(chosen);
        room.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.guidedWord("figuresSpoken", false),
                "3 / 5"));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.guidedWord("emptyHead", false),
                MatchLabExhibit.guidedWord("nextStep", false)));
        assertPlaqueGrammar(room, "guided-room");
        assertTrue(String.valueOf(chosen.getText())
                .contains("selected"));
        assertTrue(String.valueOf(chosen.getContentDescription())
                .contains("selected"));
        int readAt = -1, dataAt = -1, at = 0;
        for (View v : all(room)) {
            if ("matchlab-guided-read-plaque".equals(v.getTag())
                    && readAt < 0) readAt = at;
            if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) {
                dataAt = at;
            }
            at++;
        }
        assertTrue("read above counted figures",
                readAt >= 0 && readAt < dataAt);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void guidedRoomSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.guidedWord("roomLabel", true)));
        room.addView(MatchLabExhibit.displayHead(c,
                "Spiel analysieren"));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.guidedWord("readLabel", true),
                MatchLabExhibit.guidedWord("readBody", true)));
        room.addView(MatchLabExhibit.choiceTab(c,
                "Ganzes Spiel \u00b7 " + MatchLabExhibit.guidedWord(
                        "selected", true), true, true, () -> { }));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.guidedWord("figuresSpoken", true),
                MatchLabExhibit.guidedWord("stageSolo", true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE guided room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "guided-room-320xl-de");
    }

    @Test public void filmWordsEnDeWholeLoopVisible() {
        assertEquals("Analyse \u00b7 Film room",
                MatchLabExhibit.filmWord("roomLabel", false));
        assertTrue(MatchLabExhibit.filmWord("readBody", false)
                .contains("withheld rather than invented"));
        assertTrue(MatchLabExhibit.filmWord("readBody", true)
                .contains("zur\u00fcckgehalten statt erfunden"));
        assertTrue(MatchLabExhibit.filmWord("loopBody", false)
                .contains("Game Lab stress-tests the model"));
        assertTrue(MatchLabExhibit.filmWord("loopBody", false)
                .contains("no note stays dead text"));
        assertTrue(MatchLabExhibit.filmWord("loopBody", true)
                .contains("keine Notiz bleibt toter Text"));
        assertEquals("selected",
                MatchLabExhibit.filmWord("selected", false));
        assertEquals("ausgew\u00e4hlt",
                MatchLabExhibit.filmWord("selected", true));
    }

    @Test public void filmRoomReadLoopAboveEvidenceSelectedVisible() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.filmWord("roomLabel", false)));
        room.addView(MatchLabExhibit.displayHead(c, "France v Croatia"));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.filmWord("readLabel", false),
                MatchLabExhibit.filmWord("readBody", false)));
        room.addView(MatchLabExhibit.loopPlaque(c, false));
        TextView chosen = MatchLabExhibit.choiceTab(c,
                "Moment 1 \u00b7 " + MatchLabExhibit.filmWord(
                        "selected", false), true, false, () -> { });
        room.addView(chosen);
        room.addView(MatchLabExhibit.dataRow(c,
                MatchLabExhibit.filmWord("figuresSpoken", false),
                "3"));
        room.addView(MatchLabExhibit.emptyPlaque(c,
                MatchLabExhibit.filmWord("emptyHead", false),
                MatchLabExhibit.filmWord("nextStep", false)));
        assertPlaqueGrammar(room, "film-room");
        assertTrue(String.valueOf(chosen.getText())
                .contains("selected"));
        int loopAt = -1, dataAt = -1, at = 0;
        for (View v : all(room)) {
            if ("matchlab-gamelab-loop-plaque".equals(v.getTag())
                    && loopAt < 0) loopAt = at;
            if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) {
                dataAt = at;
            }
            at++;
        }
        assertTrue("loop above counted evidence",
                loopAt >= 0 && loopAt < dataAt);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void filmRoomSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.filmWord("studyLabel", true)));
        room.addView(MatchLabExhibit.displayHead(c,
                "Profispiele studieren"));
        room.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.filmWord("readLabel", true),
                MatchLabExhibit.filmWord("readBody", true)));
        room.addView(MatchLabExhibit.loopPlaque(c, true));
        room.addView(MatchLabExhibit.choiceTab(c,
                "Moment 1 \u00b7 " + MatchLabExhibit.filmWord(
                        "selected", true), true, true, () -> { }));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE film room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "film-room-320xl-de");
    }

    @Test public void chainWordsEnDeWholeWithin25Words() {
        for (boolean german : new boolean[]{false, true}) {
            String chain = MatchLabExhibit.chainWord("chainLabel", german)
                    + " " + MatchLabExhibit.chainWord("chainBody", german);
            String cap = MatchLabExhibit.chainWord(
                    "capabilityLabel", german) + " "
                    + MatchLabExhibit.chainWord("capabilityBody", german);
            assertTrue("chain <=25 words",
                    chain.trim().split("\\s+").length <= 25);
            assertTrue("capability <=25 words",
                    cap.trim().split("\\s+").length <= 25);
        }
        assertTrue(MatchLabExhibit.chainWord("chainBody", false)
                .contains("Game Lab simulation"));
        assertTrue(MatchLabExhibit.chainWord("chainBody", false)
                .contains("feedback revises both"));
        assertTrue(MatchLabExhibit.chainWord("chainBody", true)
                .contains("Game-Lab-Simulation"));
        assertTrue(MatchLabExhibit.chainWord("capabilityBody", false)
                .contains("withheld where none does"));
        assertTrue(MatchLabExhibit.chainWord("capabilityBody", true)
                .contains("sonst zur\u00fcckgehalten"));
    }

    @Test public void chainStripAboveFiguresCapabilityVisible() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.displayHead(c, "Analyse"));
        room.addView(MatchLabExhibit.chainStrip(c, false));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, false, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, false));
        room.addView(MatchLabExhibit.dataRow(c, "Shots", "3"));
        assertPlaqueGrammar(room, "chain-room");
        int chainAt = -1, capAt = -1, dataAt = -1, at = 0;
        for (View v : all(room)) {
            if ("matchlab-chain-strip".equals(v.getTag())
                    && chainAt < 0) chainAt = at;
            if ("matchlab-capability-plaque".equals(v.getTag())
                    && capAt < 0) capAt = at;
            if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) {
                dataAt = at;
            }
            at++;
        }
        assertTrue("chain above figures",
                chainAt >= 0 && chainAt < dataAt);
        assertTrue("capability above figures",
                capAt >= 0 && capAt < dataAt);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void chainStripSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.displayHead(c, "Analyse"));
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE chain room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "chain-room-320xl-de");
    }

    @Test public void remainingRoomsChainCapabilityAboveFigures() {
        // matchlab20: play, half-time, week, trends, day-report
        // rooms share the desk order -- chain, capability and
        // uncertainty above score/figures/actions, EN and DE.
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.displayHead(c,
                    german ? "Spiel" : "Match"));
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.dataRow(c,
                    german ? "Sch\u00fcsse" : "Shots", "3"));
            assertPlaqueGrammar(room, "remaining-rooms-chain");
            int chainAt = -1, capAt = -1, uncAt = -1, dataAt = -1, at = 0;
            for (View v : all(room)) {
                if ("matchlab-chain-strip".equals(v.getTag()) && chainAt < 0) chainAt = at;
                if ("matchlab-capability-plaque".equals(v.getTag()) && capAt < 0) capAt = at;
                if ("matchlab-uncertainty-plaque".equals(v.getTag()) && uncAt < 0) uncAt = at;
                if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) dataAt = at;
                at++;
            }
            assertTrue("chain above figures", chainAt >= 0 && chainAt < dataAt);
            assertTrue("capability above figures", capAt >= 0 && capAt < dataAt);
            assertTrue("uncertainty above figures", uncAt >= 0 && uncAt < dataAt);
        }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void remainingRoomsSurvive320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE remaining room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "remaining-rooms-320xl-de");
    }

    @Test public void gameLabLiveChainCapabilityAboveFigures() {
        // matchlab21: Game Lab and live matchday rooms share
        // the desk order -- chain, uncertainty, capability
        // above pitch/score/figures, EN and DE, DE whole and
        // each plaque at most 25 visible words, gold nowhere.
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            room.addView(MatchLabExhibit.dataRow(c,
                    german ? "Tore" : "Goals", "1"));
            assertPlaqueGrammar(room, "gamelab-live-chain");
            int chainAt = -1, capAt = -1, uncAt = -1, dataAt = -1, at = 0;
            for (View v : all(room)) {
                if ("matchlab-chain-strip".equals(v.getTag()) && chainAt < 0) chainAt = at;
                if ("matchlab-capability-plaque".equals(v.getTag()) && capAt < 0) capAt = at;
                if ("matchlab-uncertainty-plaque".equals(v.getTag()) && uncAt < 0) uncAt = at;
                if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) dataAt = at;
                at++;
            }
            assertTrue("chain above figures", chainAt >= 0 && chainAt < dataAt);
            assertTrue("uncertainty above figures", uncAt >= 0 && uncAt < dataAt);
            assertTrue("capability above figures", capAt >= 0 && capAt < dataAt);
            String chain = MatchLabExhibit.chainWord("chainLabel", german)
                    + " " + MatchLabExhibit.chainWord("chainBody", german);
            String cap = MatchLabExhibit.chainWord("capabilityLabel", german)
                    + " " + MatchLabExhibit.chainWord("capabilityBody", german);
            assertTrue("chain <=25 words", chain.trim().split("\\s+").length <= 25);
            assertTrue("capability <=25 words", cap.trim().split("\\s+").length <= 25);
        }
    }

    @Test public void studyRoomsChainCapabilityAboveFigures() {
        // matchlab22: study log, study video and video embed
        // rooms share the desk order -- chain, uncertainty,
        // capability above pitch/player/notes, EN and DE,
        // each plaque at most 25 visible words, gold nowhere.
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            room.addView(MatchLabExhibit.dataRow(c,
                    german ? "Momente" : "Moments", "1"));
            assertPlaqueGrammar(room, "study-rooms-chain");
            int chainAt = -1, capAt = -1, uncAt = -1, dataAt = -1, at = 0;
            for (View v : all(room)) {
                if ("matchlab-chain-strip".equals(v.getTag()) && chainAt < 0) chainAt = at;
                if ("matchlab-capability-plaque".equals(v.getTag()) && capAt < 0) capAt = at;
                if ("matchlab-uncertainty-plaque".equals(v.getTag()) && uncAt < 0) uncAt = at;
                if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) dataAt = at;
                at++;
            }
            assertTrue("chain above figures", chainAt >= 0 && chainAt < dataAt);
            assertTrue("uncertainty above figures", uncAt >= 0 && uncAt < dataAt);
            assertTrue("capability above figures", capAt >= 0 && capAt < dataAt);
            String chain = MatchLabExhibit.chainWord("chainLabel", german)
                    + " " + MatchLabExhibit.chainWord("chainBody", german);
            String cap = MatchLabExhibit.chainWord("capabilityLabel", german)
                    + " " + MatchLabExhibit.chainWord("capabilityBody", german);
            assertTrue("chain <=25 words", chain.trim().split("\\s+").length <= 25);
            assertTrue("capability <=25 words", cap.trim().split("\\s+").length <= 25);
            // Fixture next step states uncertainty in both
            // languages and invents no data where none exists.
            String none = new FixtureAutoMatch.Result(
                    java.util.Collections.emptyList()).nextStep(german);
            assertTrue("next step present", none.length() > 20);
            assertTrue("no invented data", german
                    ? none.contains("keine Daten werden erfunden")
                    : none.contains("no data will be invented"));
        }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void studyRoomsSurvive320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE study room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "study-rooms-320xl-de");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void gameLabLiveSurvive320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE gamelab/live room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "gamelab-live-320xl-de");
    }

    @Test public void playerOverlayResourcesChainAboveFigures() {
        // matchlab23: clip desk, study overlay and resources
        // panel share the desk order -- chain, uncertainty,
        // capability above stage/pitch/resource figures, EN
        // and DE, each plaque at most 25 visible words.
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            room.addView(MatchLabExhibit.dataRow(c,
                    german ? "Momente" : "Moments", "1"));
            assertPlaqueGrammar(room, "player-overlay-resources-chain");
            int chainAt = -1, capAt = -1, uncAt = -1, dataAt = -1, at = 0;
            for (View v : all(room)) {
                if ("matchlab-chain-strip".equals(v.getTag()) && chainAt < 0) chainAt = at;
                if ("matchlab-capability-plaque".equals(v.getTag()) && capAt < 0) capAt = at;
                if ("matchlab-uncertainty-plaque".equals(v.getTag()) && uncAt < 0) uncAt = at;
                if ("matchlab-data-row".equals(v.getTag()) && dataAt < 0) dataAt = at;
                at++;
            }
            assertTrue("chain above figures", chainAt >= 0 && chainAt < dataAt);
            assertTrue("uncertainty above figures", uncAt >= 0 && uncAt < dataAt);
            assertTrue("capability above figures", capAt >= 0 && capAt < dataAt);
            String chain = MatchLabExhibit.chainWord("chainLabel", german)
                    + " " + MatchLabExhibit.chainWord("chainBody", german);
            assertTrue("chain <=25 words", chain.trim().split("\\s+").length <= 25);
            // Resource step words whole in both languages; the
            // EN forms stay byte-identical for stored kinds.
            assertTrue("step label present",
                    StudyResourcesPanel.label("explain", german).length() > 3);
            assertTrue("handoff present",
                    StudyResourcesPanel.handoffLabel("session", german).length() > 3);
            if (german) {
                assertTrue("DE step label", StudyResourcesPanel
                        .label("session", true).contains("Einheit"));
                assertTrue("DE handoff", StudyResourcesPanel
                        .handoffLabel("review", true).contains("Spiel"));
            } else {
                assertTrue("EN step label unchanged", "Design a session"
                        .equals(StudyResourcesPanel.label("session", false)));
                assertTrue("EN handoff unchanged", "Open Session Builder"
                        .equals(StudyResourcesPanel.handoffLabel("session", false)));
            }
        }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void playerOverlayResourcesSurvive320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE player/overlay/resources room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "player-overlay-resources-320xl-de");
    }

    @Test public void overlayBelowPitchWordsWhole() {
        // matchlab24: below-pitch mission/set-piece/compare/
        // reads chrome DE whole; pick display words translate
        // while stored grading options stay byte-identical,
        // and resource source lines are labelled untranslated
        // in DE and unlabelled (unchanged) in EN.
        String[] stored = {"near post", "far post", "penalty spot",
                "edge of the box", "attacking", "defending",
                "swing attacks that zone", "their routine targets it",
                "second ball at the edge"};
        for (String option : stored) {
            assertTrue("EN pick unchanged",
                    option.equals(StudyOverlayActivity.pickLabel(option, false)));
            String de = StudyOverlayActivity.pickLabel(option, true);
            assertTrue("DE pick whole", de.length() > 3 && !de.equals(option));
        }
        assertTrue("unknown pick passes through",
                "x".equals(StudyOverlayActivity.pickLabel("x", true)));
        assertTrue("EN source caption empty",
                StudyResourcesPanel.sourceCaption(false).isEmpty());
        assertTrue("DE source caption honest",
                StudyResourcesPanel.sourceCaption(true)
                        .contains("Originalsprache"));
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            room.addView(MatchLabExhibit.dataRow(c,
                    german ? "Schüsse" : "Shots", "1"));
            assertPlaqueGrammar(room, "overlay-below-pitch-chain");
        }
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void overlayBelowPitchSurvive320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE below-pitch room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "overlay-below-pitch-320xl-de");
    }

    @Test public void studyVideoMissionWordsWhole() {
        // matchlab25: study-video mission room DE whole
        // below the player, chain/uncertainty/capability
        // above figures, gold nowhere added, stored coded
        // values unchanged in both languages.
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            StudyMission.Mission m = StudyMission.defaultMission(0);
            room.addView(MatchLabExhibit.dataRow(c,
                    StudyMission.stageLabel(
                            StudyMission.STAGE_GUIDED, german),
                    m.displayTitle(german)));
            assertPlaqueGrammar(room, "study-video-mission-chain");
            String prompt = StudyMission.promptFor(m,
                    StudyMission.STAGE_GUIDED, german);
            assertTrue("prompt <=25 words",
                    prompt.trim().split("\\s+").length <= 25);
            if (german) {
                assertTrue("DE reveal honest",
                        m.revealLabel(true).contains("keine Aussage"));
                assertTrue("DE rubric whole",
                        StudyMission.rubricLine("", true)
                                .contains("Bewertung"));
            } else {
                assertEquals("Track their rest defence",
                        m.displayTitle(false));
            }
        }
        assertEquals("Chance created", StudyMission.OUTCOMES[0]);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 2.0f)
    public void studyVideoMissionSurvives320XlDe() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout room = MatchLabExhibit.plaque(c);
        room.addView(MatchLabExhibit.chainStrip(c, true));
        room.addView(MatchLabExhibit.uncertaintyPlaque(c, true, null));
        room.addView(MatchLabExhibit.capabilityPlaque(c, true));
        StudyMission.Mission m = StudyMission.defaultMission(0);
        room.addView(MatchLabExhibit.dataRow(c,
                m.displayTitle(true), m.displayPurpose(true)));
        room.measure(View.MeasureSpec.makeMeasureSpec(
                        Math.round(320 * c.getResources()
                                .getDisplayMetrics().density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,
                        View.MeasureSpec.UNSPECIFIED));
        assertTrue("320XL DE study-video mission room has height",
                room.getMeasuredHeight() > 0);
        assertPlaqueGrammar(room, "study-video-mission-320xl-de");
    }

    @Test public void libraryMissionPlaquesSurvive320XlDe() {
        // matchlab26: study-match library room, mission as framed
        // plaques (watch/predict/check/example), DE whole, chain +
        // uncertainty + capability above, gold nowhere added.
        for (boolean german : new boolean[]{false, true}) {
            Context c = RuntimeEnvironment.getApplication();
            LinearLayout room = MatchLabExhibit.plaque(c);
            room.addView(MatchLabExhibit.chainStrip(c, german));
            room.addView(MatchLabExhibit.uncertaintyPlaque(c, german, null));
            room.addView(MatchLabExhibit.capabilityPlaque(c, german));
            for (MatchLibrary.Entry e : MatchLibrary.all()) {
                room.addView(MatchLabExhibit.plaqueLine(c,
                        german ? "Beobachten" : "Watch",
                        e.displayWatch(german)));
                room.addView(MatchLabExhibit.plaqueLine(c,
                        german ? "Vorhersagen" : "Predict",
                        e.displayPredict(german)));
                room.addView(MatchLabExhibit.plaqueLine(c,
                        german ? "Pr\u00fcfen" : "Check",
                        e.displayCheck(german)));
                room.addView(MatchLabExhibit.plaqueLine(c,
                        german ? "Beispiel" : "Worked example",
                        e.displayWorkedExample(german)));
                if (german) {
                    assertFalse(e.displayWhy(true).equals(e.why));
                    assertTrue(e.label(true).contains("Finale"));
                }
            }
            room.measure(View.MeasureSpec.makeMeasureSpec(
                            Math.round(320 * c.getResources()
                                    .getDisplayMetrics().density),
                            View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0,
                            View.MeasureSpec.UNSPECIFIED));
            assertTrue("320XL library mission room has height",
                    room.getMeasuredHeight() > 0);
            assertPlaqueGrammar(room, german
                    ? "library-mission-320xl-de" : "library-mission-320xl-en");
        }
    }
}
