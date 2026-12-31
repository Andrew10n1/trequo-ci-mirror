package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Search whole-family catalogue redesign 2 (2026-12-30, base dcbec33b):
 *  results were text-heavy (3-line titles, ellipsised kickers, snippets
 *  opening mid-word) and 320dp/XL wrapped concept rows into headlines.
 *  Pins the pure catalogue rules; frames judged same train it lands. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class SearchCatalogueRedesignTest {

    @Test public void kickerIsOneShortLine() {
        assertEquals("Player Development · Locked",
                GlobalSearchScreen.kickerLine(
                        "Player Development, Talent & Pathways", true, true, "", false));
        assertEquals("UEFA A · Gesperrt",
                GlobalSearchScreen.kickerLine(
                        "UEFA A — Daten, Sportwissenschaft, Psychologie",
                        true, true, "", true));
        assertEquals("Tactics · Growing",
                GlobalSearchScreen.kickerLine("Tactics", true, false, "Growing", false));
        assertEquals("Rondo",
                GlobalSearchScreen.kickerLine("Rondo · Small-sided", false, false, "", false));
        assertEquals("Locked",
                GlobalSearchScreen.kickerLine("", true, true, "", false));
        assertEquals("", GlobalSearchScreen.kickerLine(null, false, false, null, false));
    }

    @Test public void snippetNeverOpensMidWord() {
        assertEquals("Teams Drills 24 to 26 are through-pass forms…",
                GlobalSearchScreen.cleanSnippet(
                        "…nd Teams Drills 24 to 26 are through-pass forms…"));
        assertEquals("der Ball ist: Dort verdichten…",
                GlobalSearchScreen.cleanSnippet("…o der Ball ist: Dort verdichten…"));
        assertEquals("Pressing braucht Deckung.",
                GlobalSearchScreen.cleanSnippet("Pressing braucht Deckung."));
        assertEquals("", GlobalSearchScreen.cleanSnippet(null));
        assertEquals(2, GlobalSearchScreen.TITLE_MAX_LINES);
        assertEquals(2, GlobalSearchScreen.SNIPPET_MAX_LINES);
        assertTrue(GlobalSearchScreen.SNIPPET_MAX_CHARS <= 96);
    }

    @Test public void typeCapsAtXlAndHintFits() {
        assertEquals(19f, GlobalSearchScreen.cappedSp(19f, 1f, 23f), 0.001f);
        float xl = GlobalSearchScreen.cappedSp(19f, 1.3f, 23f);
        assertTrue("effective <= 23sp at XL: " + xl, xl * 1.3f <= 23.001f);
        assertEquals(18f, GlobalSearchScreen.cappedSp(18f, 0.85f, 22f), 0.001f);
        assertTrue(GlobalSearchScreen.fieldHint(false).length() <= 20);
        assertTrue(GlobalSearchScreen.fieldHint(true).length() <= 20);
        assertFalse(GlobalSearchScreen.fieldHint(false)
                .equals(GlobalSearchScreen.fieldHint(true)));
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
        assertTrue(GlobalSearchScreen.SUGGESTION_MIN_DP >= 52);
    }

    /** Search exhibit-index redesign (2026-12-30, base 5c81116c):
     *  judged residuals were the orphan action arrow, the clipped
     *  320XL hint, concept 03 sliced by the dock and text-dense
     *  entries. Pins the pure rules that remove each one. */
    @Test public void exhibitIndexRules() {
        // Headline effective size capped at XL (was 28 nominal = 56 eff).
        assertEquals(34f, GlobalSearchScreen.searchHeadlineSp(1f), 0.001f);
        float xl = GlobalSearchScreen.searchHeadlineSp(2f);
        assertTrue("headline effective <= 36sp at XL: " + xl, xl * 2f <= 36.001f);
        // Short visible actions, full names stay in TalkBack.
        GlobalSearchIndex.Entry locked = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.LESSON, "l1", "Pressing", "", "", "", -1);
        locked.locked = true;
        assertEquals("Unlock first", GlobalSearchScreen.visibleOpenLabel(locked, false));
        assertEquals("Freischalten", GlobalSearchScreen.visibleOpenLabel(locked, true));
        assertEquals("Open unlocking lesson", GlobalSearchScreen.openLabel(locked, false));
        GlobalSearchIndex.Entry drill = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.DRILL, "d1", "Rondo", "", "", "", -1);
        assertEquals("Open", GlobalSearchScreen.visibleOpenLabel(drill, false));
        assertEquals("\u00d6ffnen", GlobalSearchScreen.visibleOpenLabel(drill, true));
        assertTrue(GlobalSearchScreen.visibleProveLabel(false).length() <= 12);
        assertTrue(GlobalSearchScreen.visibleProveLabel(true).length() <= 16);
        // Lead entry carries the snippet; the rest is index only.
        assertTrue(GlobalSearchScreen.snippetShown(1));
        assertFalse(GlobalSearchScreen.snippetShown(2));
        assertFalse(GlobalSearchScreen.snippetShown(6));
        assertTrue(GlobalSearchScreen.SNIPPET_MAX_CHARS <= 72);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<View> tagged(MainActivity a, String tag) {
        List<View> all = new ArrayList<>();
        collect(a.body, all);
        List<View> out = new ArrayList<>();
        for (View v : all) if (tag.equals(v.getTag())) out.add(v);
        return out;
    }

    private static void awaitIndex(MainActivity a) throws Exception {
        for (int i = 0; i < 100; i++) {
            ShadowLooper.idleMainLooper();
            boolean indexing = false;
            List<View> all = new ArrayList<>();
            collect(a.body, all);
            for (View v : all) {
                if (v instanceof TextView && ((TextView) v).getText() != null
                        && ((TextView) v).getText().toString()
                                .contains("Indexing the catalogue")) indexing = true;
            }
            if (!indexing) return;
            Thread.sleep(100);
        }
        throw new AssertionError("search index never settled");
    }

    /** Render assertions (411): one-line headline, unboxed capped
     *  field, concept index rows, single-line entry actions with no
     *  orphan-arrow label anywhere visible. */
    @Test public void exhibitIndexRenders411() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        TextView headline = (TextView) a.body.findViewWithTag("search-headline");
        assertNotNull(headline);
        assertEquals("Find it. Prove it.", headline.getText().toString());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertNotNull("exhibit field", field);
        assertEquals(GlobalSearchScreen.fieldHint(false),
                String.valueOf(field.getHint()));
        assertNotNull("field hairline", a.body.findViewWithTag("search-field-rule"));
        assertTrue("concept index rows", tagged(a, "search-concept-row").size() >= 3);
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> opens = tagged(a, "search-action-open");
        List<View> proves = tagged(a, "search-action-prove");
        assertFalse("entries render", opens.isEmpty());
        assertEquals(opens.size(), proves.size());
        for (View v : opens) {
            // Reading room (search3): the whole entry text opens;
            // no stacked action row, full TalkBack name kept.
            assertTrue("entry content is the open target", v.isClickable());
            assertNotNull("full TalkBack name kept", v.getContentDescription());
            assertTrue("open name names the kind: " + v.getContentDescription(),
                    v.getContentDescription().toString().contains(":"));
        }
        for (View v : proves) {
            TextView t = (TextView) v;
            assertEquals("prove exit wraps whole", 2, t.getMaxLines());
            assertEquals(GlobalSearchScreen.proveExitLabel(false),
                    t.getText().toString());
        }
    }

    /** Render assertions (320dp/XL): headline and field type stay
     *  capped effective, hint is the short form, concept index starts. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void exhibitIndexRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        TextView headline = (TextView) a.body.findViewWithTag("search-headline");
        assertNotNull(headline);
        // px / density = effective sp (fontScale already inside px).
        float density = a.getResources().getDisplayMetrics().density;
        assertTrue("headline effective <= 36sp: " + headline.getTextSize() / density,
                headline.getTextSize() / density <= 36.5f);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertNotNull(field);
        assertTrue("field effective <= 20sp: " + field.getTextSize() / density,
                field.getTextSize() / density <= 20.5f);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
    }

    /** Search reading-room redesign (2026-12-30, base dbd4a51a):
     *  whole-family next iteration beyond the exhibit index. The
     *  entry action stack, green/pink reveal, accent clock, old
     *  back button and clipped DE group heads are removed; pins
     *  the pure rules, frames judged same train it lands. */
    @Test public void readingRoomRules() {
        assertEquals("Prove \u00b7 60s \u2192",
                GlobalSearchScreen.proveExitLabel(false));
        assertEquals("Beweisen \u00b7 60 s \u2192",
                GlobalSearchScreen.proveExitLabel(true));
        assertEquals("\u2190 Results", GlobalSearchScreen.visibleBackLabel(false));
        assertEquals("\u2190 Ergebnisse", GlobalSearchScreen.visibleBackLabel(true));
        assertEquals("Clear search", GlobalSearchScreen.clearLabel(false));
        assertEquals("Suche l\u00f6schen", GlobalSearchScreen.clearLabel(true));
        assertEquals("A", GlobalSearchScreen.proveOptionLetter(0));
        assertEquals("D", GlobalSearchScreen.proveOptionLetter(3));
        assertEquals("D", GlobalSearchScreen.proveOptionLetter(9));
        assertEquals(TrequoTheme.TEXT, GlobalSearchScreen.revealInk(true));
        assertEquals(TrequoTheme.TEXT_MUTED, GlobalSearchScreen.revealInk(false));
        assertFalse("reveal never green",
                GlobalSearchScreen.revealInk(true) == TrequoTheme.SUCCESS);
        assertFalse("reveal never pink",
                GlobalSearchScreen.revealInk(false) == TrequoTheme.ERROR_TEXT);
        assertEquals(2, GlobalSearchScreen.CONCEPT_MAX_LINES);
        assertTrue(GlobalSearchScreen.proveExitLabel(false).contains("60s"));
    }

    /** Render assertions (411): quiet rail, clear mark only with
     *  text, group heads wrap to two lines, nomatch plaque framed. */
    @Test public void readingRoomRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("rail", a.body.findViewWithTag("search-rail"));
        TextView back = (TextView) a.body.findViewWithTag("search-back");
        assertNotNull(back);
        assertEquals("\u2190 Back", back.getText().toString());
        assertNotNull("catalogue label",
                a.body.findViewWithTag("search-catalogue-label"));
        View clear = a.body.findViewWithTag("search-clear");
        assertNotNull("clear mark", clear);
        assertEquals("clear hidden while empty", View.GONE, clear.getVisibility());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertEquals("clear shown with text", View.VISIBLE, clear.getVisibility());
        assertEquals("Clear search", String.valueOf(clear.getContentDescription()));
        List<View> heads = tagged(a, "search-group-head");
        assertFalse("group heads render", heads.isEmpty());
        for (View head : heads) {
            TextView label = (TextView) ((ViewGroup) head).getChildAt(0);
            assertEquals("group head wraps, never clips", 2, label.getMaxLines());
        }
        assertTrue("no prove rail divider (search12)",
                tagged(a, "search-prove-divider").isEmpty());
        clear.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("clear empties the field", "", field.getText().toString());
        assertEquals(View.GONE, clear.getVisibility());
        field.setText("zzzzqqnomatch");
        ShadowLooper.idleMainLooper();
        assertNotNull("nomatch plaque framed",
                a.body.findViewWithTag("search-plaque"));
        assertNotNull("plaque headline",
                a.body.findViewWithTag("search-plaque-headline"));
    }

    /** Render assertions (DE 411): rail, clear name and prove rail
     *  are German, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void readingRoomRendersDe411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        // DE indexing plaque does not contain the EN await string;
        // wait for the concept index itself to settle.
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView back = (TextView) a.body.findViewWithTag("search-back");
        assertNotNull(back);
        assertEquals("\u2190 Zur\u00fcck", back.getText().toString());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        View clear = a.body.findViewWithTag("search-clear");
        assertEquals("Suche l\u00f6schen",
                String.valueOf(clear.getContentDescription()));
        List<View> proves = tagged(a, "search-action-prove");
        assertFalse("entries render DE", proves.isEmpty());
        assertEquals("Beweisen \u00b7 60 s \u2192",
                ((TextView) proves.get(0)).getText().toString());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    @Test public void searchHeadlineAndGoldRuleRender() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        assertEquals("search", a.page);
        assertNotNull("search headline", a.body.findViewWithTag("search-headline"));
        assertNotNull("one gold rule", a.body.findViewWithTag("search-gold-rule"));
    }

    /** Search exhibit-wall redesign (2026-12-30, base b0b7d0b2):
     *  whole-family next iteration beyond the reading room. Head,
     *  question and verdict hang in spine frames; the lead entry of
     *  each kind is the featured exhibit and quiet entries lose the
     *  repeated open hint. Pins pure rules; frames judged same train. */
    @Test public void exhibitWallRules() {
        assertEquals("Exhibit 01 \u00b7 Search", GlobalSearchScreen.exhibitKicker(false));
        assertEquals("Exponat 01 \u00b7 Suche", GlobalSearchScreen.exhibitKicker(true));
        assertTrue(GlobalSearchScreen.featuredEntry(1));
        assertFalse(GlobalSearchScreen.featuredEntry(2));
        assertFalse(GlobalSearchScreen.featuredEntry(6));
        assertEquals(26f, GlobalSearchScreen.entryTitleSp(1), 0.001f);
        assertEquals(19f, GlobalSearchScreen.entryTitleSp(2), 0.001f);
        assertTrue(GlobalSearchScreen.entryTitleSp(1)
                > GlobalSearchScreen.entryTitleSp(6));
        assertEquals("01 \u00b7 Search \u2192",
                GlobalSearchScreen.conceptExitLabel("01", 0, false));
        assertEquals("B \u00b7 Compact",
                GlobalSearchScreen.optionIndexLabel(1, "Compact"));
        assertTrue(GlobalSearchScreen.SUGGESTION_MIN_DP >= 56);
        assertTrue(GlobalSearchScreen.snippetShown(1));
        assertFalse(GlobalSearchScreen.snippetShown(2));
    }

    /** Render assertions (411): framed head with exhibit kicker and
     *  one gold rule, featured-only open hints, framed prove question. */
    @Test public void exhibitWallRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("head frame", a.body.findViewWithTag("search-head-frame"));
        TextView kicker = (TextView) a.body.findViewWithTag("search-catalogue-label");
        assertNotNull(kicker);
        assertEquals("Catalogue \u00b7 Exhibit 01 \u00b7 Search",
                kicker.getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> opens = tagged(a, "search-action-open");
        List<View> hints = tagged(a, "search-entry-destination");
        List<View> heads = tagged(a, "search-group-head");
        assertFalse("entries render", opens.isEmpty());
        assertFalse("room heads render", heads.isEmpty());
        assertEquals("destination on every entry (search11)",
                opens.size(), hints.size());
        List<View> proves = tagged(a, "search-action-prove");
        // First entries may be locked/no-check plaques; walk the
        // rails until a real check question hangs in its frame.
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertNotNull("prove frame", a.body.findViewWithTag("search-prove-frame"));
        assertNotNull("prove question",
                a.body.findViewWithTag("search-prove-question"));
        assertTrue("lettered options",
                tagged(a, "search-prove-option").size() >= 2);
    }

    /** Render assertions (320dp/XL): framed head and concept wall
     *  start whole, gold once, hint short form kept. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void exhibitWallRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("head frame", a.body.findViewWithTag("search-head-frame"));
        assertNotNull("catalogue plaque line",
                a.body.findViewWithTag("search-catalogue-label"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertEquals(GlobalSearchScreen.fieldHint(false),
                String.valueOf(field.getHint()));
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
    }

    /** Render assertions (DE 411): exhibit kicker German, never
     *  silent English on the wall head. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void exhibitWallRendersDe411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        TextView kicker = (TextView) a.body.findViewWithTag("search-catalogue-label");
        assertNotNull(kicker);
        assertEquals("Katalog \u00b7 Exponat 01 \u00b7 Suche",
                kicker.getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Search gallery-rooms redesign (2026-12-30, base 5aa46c44):
     *  whole-family next iteration beyond the exhibit wall. Head
     *  carries the Find/Prove/Review sequence, kinds hang as gallery
     *  rooms, featured entry framed, quiet entries number+title only,
     *  lead concept featured. Pins pure rules; frames judged same
     *  train it lands. */
    @Test public void galleryRoomRules() {
        assertEquals("01 \u00b7 Find", GlobalSearchScreen.sequenceStep(0, false));
        assertEquals("02 \u00b7 Prove", GlobalSearchScreen.sequenceStep(1, false));
        assertEquals("03 \u00b7 Review", GlobalSearchScreen.sequenceStep(2, false));
        assertEquals("01 \u00b7 Finden", GlobalSearchScreen.sequenceStep(0, true));
        assertEquals("02 \u00b7 Beweisen", GlobalSearchScreen.sequenceStep(1, true));
        assertEquals("03 \u00b7 Wiederholen", GlobalSearchScreen.sequenceStep(2, true));
        assertEquals("01 exhibit", GlobalSearchScreen.roomCountLabel(1, false));
        assertEquals("06 exhibits", GlobalSearchScreen.roomCountLabel(6, false));
        assertEquals("01 Exponat", GlobalSearchScreen.roomCountLabel(1, true));
        assertEquals("06 Exponate", GlobalSearchScreen.roomCountLabel(6, true));
        assertEquals(26f, GlobalSearchScreen.conceptTitleSp(0), 0.001f);
        assertEquals(19f, GlobalSearchScreen.conceptTitleSp(1), 0.001f);
        assertEquals(19f, GlobalSearchScreen.conceptTitleSp(-1), 0.001f);
        assertTrue(GlobalSearchScreen.kickerShown(1));
        assertFalse(GlobalSearchScreen.kickerShown(2));
        assertFalse(GlobalSearchScreen.kickerShown(6));
    }

    /** Render assertions (411): sequence steps, gallery room heads,
     *  one featured frame + kicker per kind, gold once. */
    @Test public void galleryRoomRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("sequence", a.body.findViewWithTag("search-sequence"));
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertNotNull("lead concept featured",
                a.body.findViewWithTag("search-concept-featured"));
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> heads = tagged(a, "search-group-head");
        assertFalse("room heads render", heads.isEmpty());
        assertEquals("room title per head", heads.size(),
                tagged(a, "search-group-title").size());
        assertEquals("room count per head", heads.size(),
                tagged(a, "search-room-count").size());
        assertEquals("one featured frame per kind", heads.size(),
                tagged(a, "search-entry-featured").size());
        assertTrue("kickers only on featured entries",
                tagged(a, "search-entry-kicker").size() <= heads.size());
        assertEquals("gold once in results", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): sequence and wall start whole,
     *  gold once, concept rows render. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void galleryRoomRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertNotNull("room title",
                a.body.findViewWithTag("search-group-title"));
    }

    /** Render assertions (DE 411): sequence German, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void galleryRoomRendersDe411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        TextView route = (TextView) a.body.findViewWithTag("search-sequence");
        assertNotNull("route line", route);
        assertEquals(GlobalSearchScreen.sequenceLine(true),
                route.getText().toString());
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Search floor-plan redesign (2026-12-30, base 787e614f):
     *  whole-family next iteration beyond gallery rooms. One wall
     *  axis, framed plates, quiet entries as one index line,
     *  prove room without a second room title, spoken route /
     *  position / letter / clock. Pins pure rules; frames judged
     *  same train it lands. */
    @Test public void floorPlanRules() {
        assertEquals(12, GlobalSearchScreen.axisDp(320));
        assertEquals(16, GlobalSearchScreen.axisDp(411));
        assertEquals(16, GlobalSearchScreen.axisDp(0));
        assertEquals(24f, GlobalSearchScreen.roomTitleSp(320), 0.001f);
        assertEquals(26f, GlobalSearchScreen.roomTitleSp(411), 0.001f);
        assertTrue(GlobalSearchScreen.conceptArrowShown(0));
        assertFalse(GlobalSearchScreen.conceptArrowShown(1));
        assertFalse(GlobalSearchScreen.conceptArrowShown(-1));
        assertEquals("Route: find, prove, review.",
                GlobalSearchScreen.sequenceDescription(false));
        assertEquals("Route: finden, beweisen, wiederholen.",
                GlobalSearchScreen.sequenceDescription(true));
        assertEquals("Exhibit 2 of 6. ",
                GlobalSearchScreen.entryPositionLabel(2, 6, false));
        assertEquals("Exponat 2 von 6. ",
                GlobalSearchScreen.entryPositionLabel(2, 6, true));
        assertEquals("",
                GlobalSearchScreen.entryPositionLabel(1, 1, false));
        assertEquals("B. Compact shape",
                GlobalSearchScreen.proveOptionDescription(1, "Compact shape"));
        assertEquals("60 seconds left",
                GlobalSearchScreen.clockDescription(60, false));
        assertEquals("42 Sekunden \u00fcbrig",
                GlobalSearchScreen.clockDescription(42, true));
    }

    /** Render assertions (411): framed head plate, spoken route,
     *  lead concept plate with the only arrow, quiet index lines,
     *  gold once, prove plate without a second room title. */
    @Test public void floorPlanRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("cover plate framed (search13)",
                a.body.findViewWithTag("search-head-frame").getBackground());
        View sequence = a.body.findViewWithTag("search-sequence");
        assertNotNull("sequence", sequence);
        assertEquals("You are here: step 1 of 3, Find. "
                        + "Route: find, prove, review.",
                String.valueOf(sequence.getContentDescription()));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertEquals("one lead concept plate", 1,
                tagged(a, "search-concept-plate").size());
        assertEquals("destination on every guided row",
                tagged(a, "search-concept-row").size(),
                tagged(a, "search-concept-destination").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> opens = tagged(a, "search-action-open");
        List<View> heads = tagged(a, "search-group-head");
        assertFalse("entries render", opens.isEmpty());
        assertEquals("exits under every entry", opens.size(),
                tagged(a, "search-entry-exits").size());
        assertEquals("no number margin column (search12)", 0,
                tagged(a, "search-entry-index-line").size());
        assertEquals("featured frame bottom per kind", heads.size(),
                tagged(a, "search-entry-frame-bottom").size());
        assertEquals("gold once in results", 1,
                tagged(a, "search-gold-rule").size());
        boolean positioned = false;
        for (View open : opens) {
            String name = String.valueOf(open.getContentDescription());
            if (name.startsWith("Room ")) positioned = true;
        }
        assertTrue("TalkBack position spoken", positioned);
        List<View> proves = tagged(a, "search-action-prove");
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertNotNull("question plate framed (search13)",
                a.body.findViewWithTag("search-prove-frame").getBackground());
        assertEquals("no second room title over prove plate", 0,
                tagged(a, "search-group-head").size());
        List<View> options = tagged(a, "search-prove-option");
        assertTrue("lettered options", options.size() >= 2);
        assertTrue("option spoken with letter and place",
                String.valueOf(options.get(0).getContentDescription())
                        .startsWith("Option A, 1 of "));
        View clock = a.body.findViewWithTag("search-prove-clock");
        assertNotNull("prove clock", clock);
        assertEquals("60 seconds left",
                String.valueOf(clock.getContentDescription()));
    }

    /** Render assertions (320dp/XL): narrow axis room still starts
     *  whole, sequence + gold once, concept index renders. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void floorPlanRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("destination on every guided row narrow",
                tagged(a, "search-concept-row").size(),
                tagged(a, "search-concept-destination").size());
        assertNotNull("room title",
                a.body.findViewWithTag("search-group-title"));
    }

    /** Render assertions (DE 320dp): German route, hint and room
     *  in the narrow room, never silent English, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void floorPlanRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        View sequence = a.body.findViewWithTag("search-sequence");
        assertNotNull("sequence", sequence);
        assertEquals("Du bist hier: Schritt 1 von 3, Finden. "
                        + "Route: finden, beweisen, wiederholen.",
                String.valueOf(sequence.getContentDescription()));
        assertEquals(GlobalSearchScreen.sequenceLine(true),
                ((TextView) sequence).getText().toString());
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertEquals(GlobalSearchScreen.fieldHint(true),
                String.valueOf(field.getHint()));
        assertNotNull("DE room title",
                a.body.findViewWithTag("search-group-title"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Catalogue ledger rules (search7): numbered rooms, counted
     *  ledger lines, framed thresholds, spoken concept/history
     *  positions, one strong prove rail per room. Pure. */
    @Test public void ledgerRules() {
        assertEquals("Room 01 \u00b7 06 exhibits",
                GlobalSearchScreen.roomPlaqueLabel(1, 6, 411, false));
        assertEquals("Raum 02 \u00b7 01 Exponat",
                GlobalSearchScreen.roomPlaqueLabel(2, 1, 411, true));
        assertEquals("03 \u00b7 06 exhibits",
                GlobalSearchScreen.roomPlaqueLabel(3, 6, 320, false));
        assertEquals("12 exhibits \u00b7 3 rooms",
                GlobalSearchScreen.ledgerSummaryLabel(12, 3, false));
        assertEquals("1 Exponat \u00b7 1 Raum",
                GlobalSearchScreen.ledgerSummaryLabel(1, 1, true));
        assertEquals("Guided start \u00b7 6 concepts",
                GlobalSearchScreen.guidedLedgerLabel(6, 0, false));
        assertEquals("Gef\u00fchrter Start \u00b7 4 Konzepte \u00b7 2 zuletzt",
                GlobalSearchScreen.guidedLedgerLabel(4, 2, true));
        assertEquals("All 12 lessons \u00b7 6 shown",
                GlobalSearchScreen.thresholdLabel(false, 12, 6,
                        "lessons", false));
        assertEquals("Weniger zeigen \u00b7 12 gezeigt",
                GlobalSearchScreen.thresholdLabel(true, 12, 6,
                        "lektionen", true));
        assertEquals("Concept 2 of 6. Search for Pressing",
                GlobalSearchScreen.conceptDescription(1, 6,
                        "Pressing", false));
        assertEquals("Konzept 1 von 4. Suche nach Pressing",
                GlobalSearchScreen.conceptDescription(0, 4,
                        "Pressing", true));
        assertEquals("Search again for pressing",
                GlobalSearchScreen.historyDescription("pressing", false));
        assertEquals("Erneut suchen nach Pressing",
                GlobalSearchScreen.historyDescription("Pressing", true));
        assertTrue(GlobalSearchScreen.proveExitStrong(1));
        assertFalse(GlobalSearchScreen.proveExitStrong(2));
        assertEquals("02 \u00b7 Prove",
                GlobalSearchScreen.proveRoomLabel(false));
        assertEquals("02 \u00b7 Beweisen",
                GlobalSearchScreen.proveRoomLabel(true));
    }

    /** Render assertions (411): guided ledger line, numbered room
     *  plaque, spoken concept position, results ledger summary,
     *  prove room label, option rules, gold once. */
    @Test public void ledgerRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View summary = a.body.findViewWithTag("search-ledger-summary");
        assertNotNull("guided ledger summary", summary);
        assertTrue(String.valueOf(summary.getContentDescription())
                .startsWith("Guided start"));
        assertNotNull("ledger rule",
                a.body.findViewWithTag("search-ledger-rule"));
        List<View> counts = tagged(a, "search-room-count");
        assertFalse("room plaques render", counts.isEmpty());
        assertTrue("first room numbered",
                ((TextView) counts.get(0)).getText().toString()
                        .startsWith("Room 01"));
        List<View> concepts = tagged(a, "search-concept-row");
        assertTrue("concept position spoken",
                String.valueOf(concepts.get(0).getContentDescription())
                        .startsWith("Concept 1 of "));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        View resultsSummary =
                a.body.findViewWithTag("search-ledger-summary");
        assertNotNull("results ledger summary", resultsSummary);
        assertTrue(String.valueOf(resultsSummary.getContentDescription())
                .contains("exhibits"));
        assertTrue(String.valueOf(resultsSummary.getContentDescription())
                .contains("rooms"));
        List<View> proves = tagged(a, "search-action-prove");
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        View proveRoom = a.body.findViewWithTag("search-prove-room");
        assertNotNull("prove room label", proveRoom);
        assertEquals("02 \u00b7 Prove",
                ((TextView) proveRoom).getText().toString());
        List<View> options = tagged(a, "search-prove-option");
        assertEquals("option rule per option plus close",
                options.size() + 1,
                tagged(a, "search-prove-option-rule").size());
        assertEquals("gold once in prove", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): short room plaque keeps its
     *  number, ledger summary and gold once in the narrow room. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void ledgerRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("ledger summary",
                a.body.findViewWithTag("search-ledger-summary"));
        List<View> counts = tagged(a, "search-room-count");
        assertFalse("room plaques render", counts.isEmpty());
        assertTrue("short plaque keeps number",
                ((TextView) counts.get(0)).getText().toString()
                        .startsWith("01 \u00b7"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
    }

    /** Render assertions (DE 320dp): German guided ledger, short
     *  numbered plaque, gold once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void ledgerRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        View summary = a.body.findViewWithTag("search-ledger-summary");
        assertNotNull("DE ledger summary", summary);
        assertTrue(String.valueOf(summary.getContentDescription())
                .startsWith("Gef\u00fchrter Start"));
        List<View> counts = tagged(a, "search-room-count");
        assertFalse("DE room plaques render", counts.isEmpty());
        assertTrue("DE short plaque keeps number",
                ((TextView) counts.get(0)).getText().toString()
                        .startsWith("01 \u00b7"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Wayfinding route rules (search8): every state names its
     *  step, entries/history/options spoken with room+place,
     *  clock urgency ink, clear named where room allows. Pure. */
    @Test public void routeRules() {
        assertEquals("01 \u00b7 Find",
                GlobalSearchScreen.findRoomLabel(false));
        assertEquals("01 \u00b7 Finden",
                GlobalSearchScreen.findRoomLabel(true));
        assertEquals("03 \u00b7 Review",
                GlobalSearchScreen.reviewRoomLabel(false));
        assertEquals("03 \u00b7 Wiederholen",
                GlobalSearchScreen.reviewRoomLabel(true));
        assertEquals("02 \u00b7 Prove",
                GlobalSearchScreen.routeStepLabel(1, false));
        assertEquals("Step 1 of 3: Find. ",
                GlobalSearchScreen.routePositionDescription(0, false));
        assertEquals("Schritt 3 von 3: Wiederholen. ",
                GlobalSearchScreen.routePositionDescription(2, true));
        assertEquals("Room 2, exhibit 1 of 6. ",
                GlobalSearchScreen.entryRoomPositionLabel(2, 1, 6, false));
        assertEquals("Raum 1, Exponat 3 von 4. ",
                GlobalSearchScreen.entryRoomPositionLabel(1, 3, 4, true));
        assertEquals("Room 1. ",
                GlobalSearchScreen.entryRoomPositionLabel(1, 1, 1, false));
        assertEquals("Recent 2 of 3. Search again for pressing",
                GlobalSearchScreen.historyPositionDescription(1, 3,
                        "pressing", false));
        assertEquals("Zuletzt 1 von 2. Erneut suchen nach Pressing",
                GlobalSearchScreen.historyPositionDescription(0, 2,
                        "Pressing", true));
        assertEquals("Option B, 2 of 4. Compact",
                GlobalSearchScreen.proveOptionPositionDescription(1, 4,
                        "Compact", false));
        assertEquals("Option A, 1 von 3. Kompakt",
                GlobalSearchScreen.proveOptionPositionDescription(0, 3,
                        "Kompakt", true));
        assertTrue(GlobalSearchScreen.clockUrgent(10));
        assertFalse(GlobalSearchScreen.clockUrgent(11));
        assertEquals("Clear",
                GlobalSearchScreen.clearExitLabel(false));
        assertEquals("L\u00f6schen",
                GlobalSearchScreen.clearExitLabel(true));
        assertEquals("Why", GlobalSearchScreen.verdictWhyLabel(false));
        assertEquals("Warum", GlobalSearchScreen.verdictWhyLabel(true));
    }

    /** Render assertions (411): route step opens guided+results
     *  ledger lines, entry spoken with room, prove options spoken
     *  with place, verdict at 03 Review in a framed exit, gold 1. */
    @Test public void routeRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View step = a.body.findViewWithTag("search-route-step");
        assertNotNull("route step on guided ledger", step);
        assertEquals("01 \u00b7 Find", ((TextView) step).getText().toString());
        assertTrue(String.valueOf(step.getContentDescription())
                .startsWith("Step 1 of 3: Find. "));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertNotNull("route step on results ledger",
                a.body.findViewWithTag("search-route-step"));
        List<View> opens = tagged(a, "search-action-open");
        assertFalse("entries render", opens.isEmpty());
        assertTrue("entry spoken with room",
                String.valueOf(opens.get(0).getContentDescription())
                        .startsWith("Room 1, exhibit 1 of "));
        List<View> proves = tagged(a, "search-action-prove");
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("prove options render", options.isEmpty());
        assertTrue("option spoken with place",
                String.valueOf(options.get(0).getContentDescription())
                        .startsWith("Option A, 1 of "));
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        View review = a.body.findViewWithTag("search-review-room");
        assertNotNull("verdict review room", review);
        assertEquals("03 \u00b7 Review",
                ((TextView) review).getText().toString());
        assertNotNull("framed exit top",
                a.body.findViewWithTag("search-exit-frame-top"));
        assertNotNull("framed exit bottom",
                a.body.findViewWithTag("search-exit-frame-bottom"));
        assertEquals("gold once in verdict", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): route step and short plaque
     *  keep their numbers, clear stays glyph-only, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void routeRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View step = a.body.findViewWithTag("search-route-step");
        assertNotNull("route step narrow", step);
        assertEquals("01 \u00b7 Find", ((TextView) step).getText().toString());
        View clear = a.body.findViewWithTag("search-clear");
        assertNotNull("clear renders", clear);
        assertEquals("Clear", ((TextView) clear).getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
    }

    /** Render assertions (DE 320dp): German route step opens the
     *  ledger line, never silent English, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void routeRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        View step = a.body.findViewWithTag("search-route-step");
        assertNotNull("DE route step", step);
        assertEquals("01 \u00b7 Finden",
                ((TextView) step).getText().toString());
        assertTrue(String.valueOf(step.getContentDescription())
                .startsWith("Schritt 1 von 3: Finden. "));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** State-in-words rules (search9): current route step, entry
     *  state, prove lock, threshold expansion, clock urgency,
     *  reveal outcome, next review, faded guidance and the results
     *  announcement are all named in words EN+DE. Pure. */
    @Test public void stateRules() {
        assertTrue(GlobalSearchScreen.sequenceStepCurrent(0, 0));
        assertFalse(GlobalSearchScreen.sequenceStepCurrent(1, 0));
        assertTrue(GlobalSearchScreen.sequenceStepCurrent(2, 9));
        assertEquals("You are here: step 2 of 3, Prove. "
                        + "Route: find, prove, review.",
                GlobalSearchScreen.routeStateDescription(1, false));
        assertEquals("Du bist hier: Schritt 3 von 3, Wiederholen. "
                        + "Route: finden, beweisen, wiederholen.",
                GlobalSearchScreen.routeStateDescription(2, true));
        assertEquals("Locked",
                GlobalSearchScreen.entryStateLabel(true, false));
        assertEquals("Gesperrt",
                GlobalSearchScreen.entryStateLabel(true, true));
        assertEquals("", GlobalSearchScreen.entryStateLabel(false, false));
        assertEquals(". Locked: finish the unlocking lesson first.",
                GlobalSearchScreen.proveStateSuffix(true, false));
        assertEquals(". Gesperrt: beende zuerst die freischaltende Lektion.",
                GlobalSearchScreen.proveStateSuffix(true, true));
        assertEquals("", GlobalSearchScreen.proveStateSuffix(false, false));
        assertEquals("All 12 lessons \u00b7 6 shown. 6 shown first.",
                GlobalSearchScreen.thresholdDescription(false, 12, 6,
                        "lessons", false));
        assertEquals("Show fewer \u00b7 12 shown. All 12 shown.",
                GlobalSearchScreen.thresholdDescription(true, 12, 6,
                        "lessons", false));
        assertEquals("Weniger zeigen \u00b7 12 gezeigt. Alle 12 gezeigt.",
                GlobalSearchScreen.thresholdDescription(true, 12, 6,
                        "lektionen", true));
        assertEquals("60s", GlobalSearchScreen.clockVisibleLabel(60, false));
        assertEquals("10s left",
                GlobalSearchScreen.clockVisibleLabel(10, false));
        assertEquals("9 s \u00fcbrig",
                GlobalSearchScreen.clockVisibleLabel(9, true));
        assertEquals("0s left", GlobalSearchScreen.clockVisibleLabel(0, false));
        assertEquals(" Not the correct answer.",
                GlobalSearchScreen.revealStateSuffix(false, false, false));
        assertEquals(" Nicht die richtige Antwort.",
                GlobalSearchScreen.revealStateSuffix(false, false, true));
        assertEquals("Next review",
                GlobalSearchScreen.verdictNextLabel(false));
        assertEquals("N\u00e4chste Wiederholung",
                GlobalSearchScreen.verdictNextLabel(true));
        assertEquals("Guidance faded \u00b7 3 recent",
                GlobalSearchScreen.guidedLedgerLabel(0, 3, false));
        assertEquals("Anleitung ausgeblendet \u00b7 2 zuletzt",
                GlobalSearchScreen.guidedLedgerLabel(0, 2, true));
        assertEquals("12 results for pressing \u00b7 3 rooms",
                GlobalSearchScreen.resultsAnnouncement(12, 3,
                        "pressing", false));
        assertEquals("1 Ergebnis f\u00fcr Pressing \u00b7 1 Raum",
                GlobalSearchScreen.resultsAnnouncement(1, 1,
                        "Pressing", true));
    }

    /** Render assertions (411): current step lit and spoken,
     *  prove spoken with room, clock in words, verdict next-review
     *  labelled, unchosen options state their outcome, gold 1. */
    @Test public void stateRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View sequence = a.body.findViewWithTag("search-sequence");
        assertNotNull("sequence", sequence);
        assertTrue(String.valueOf(sequence.getContentDescription())
                .startsWith("You are here: step 1 of 3, Find."));
        assertEquals(GlobalSearchScreen.sequenceLine(false),
                ((TextView) sequence).getText().toString());
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> proves = tagged(a, "search-action-prove");
        assertFalse("prove rails render", proves.isEmpty());
        assertTrue("prove spoken with room",
                String.valueOf(proves.get(0).getContentDescription())
                        .startsWith("Room 1, exhibit 1 of "));
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertTrue("prove step stated",
                String.valueOf(a.body.findViewWithTag("search-sequence")
                        .getContentDescription())
                        .startsWith("You are here: step 2 of 3, Prove."));
        TextView clock = (TextView) a.body.findViewWithTag("search-prove-clock");
        assertNotNull("clock", clock);
        assertEquals("60s", clock.getText().toString());
        List<View> options = tagged(a, "search-prove-option");
        assertTrue("options render", options.size() >= 2);
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("review step stated",
                String.valueOf(a.body.findViewWithTag("search-sequence")
                        .getContentDescription())
                        .startsWith("You are here: step 3 of 3, Review."));
        View nextLabel = a.body.findViewWithTag("search-verdict-next-label");
        assertNotNull("next review labelled", nextLabel);
        assertEquals("Next review", ((TextView) nextLabel).getText().toString());
        assertNotNull("next review line",
                a.body.findViewWithTag("search-verdict-next"));
        boolean unchosenStated = false;
        for (View option : tagged(a, "search-prove-option")) {
            if (String.valueOf(option.getContentDescription())
                    .contains("Not the correct answer.")) {
                unchosenStated = true;
            }
        }
        assertTrue("unchosen outcome in words", unchosenStated);
        assertEquals("gold once in verdict", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): current step stated, clear
     *  glyph-only in the narrow room, gold once, concepts render. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void stateRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View sequence = a.body.findViewWithTag("search-sequence");
        assertNotNull("sequence narrow", sequence);
        assertTrue(String.valueOf(sequence.getContentDescription())
                .startsWith("You are here: step 1 of 3, Find."));
        assertTrue("no step columns narrow (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        View clear = a.body.findViewWithTag("search-clear");
        assertNotNull("clear renders", clear);
        assertEquals("Clear", ((TextView) clear).getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
    }

    /** Render assertions (DE 320dp): current step stated in
     *  German, never silent English, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void stateRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        View sequence = a.body.findViewWithTag("search-sequence");
        assertNotNull("DE sequence", sequence);
        assertTrue(String.valueOf(sequence.getContentDescription())
                .startsWith("Du bist hier: Schritt 1 von 3, Finden."));
        assertEquals(GlobalSearchScreen.sequenceLine(true),
                ((TextView) sequence).getText().toString());
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    private static boolean hasAncestorTag(View v, String tag) {
        android.view.ViewParent parent = v.getParent();
        while (parent instanceof View) {
            if (tag.equals(((View) parent).getTag())) return true;
            parent = parent.getParent();
        }
        return false;
    }

    /** Cover, contents, closing wall rules (search10): guided
        destinations in words, every wall without an exit closes
        with a counted end line naming the next step EN+DE. Pure. */
    @Test public void coverRules() {
        assertEquals("Search \u2192",
                GlobalSearchScreen.conceptDestinationLabel(0, false));
        assertEquals("Suchen \u2192",
                GlobalSearchScreen.conceptDestinationLabel(0, true));
        assertEquals("Search",
                GlobalSearchScreen.conceptDestinationLabel(2, false));
        assertEquals("Suchen",
                GlobalSearchScreen.conceptDestinationLabel(2, true));
        assertEquals("Again",
                GlobalSearchScreen.conceptDestinationLabel(-1, false));
        assertEquals("Erneut",
                GlobalSearchScreen.conceptDestinationLabel(-1, true));
        assertEquals("End of the wall \u00b7 12 exhibits \u00b7 3 rooms"
                        + " \u00b7 prove one, or clear the search",
                GlobalSearchScreen.wallEndResultsLabel(12, 3, false));
        assertEquals("Ende der Wand \u00b7 1 Exponat \u00b7 1 Raum"
                        + " \u00b7 beweise eines oder l\u00f6sche die Suche",
                GlobalSearchScreen.wallEndResultsLabel(1, 1, true));
        assertEquals("End of the guided start \u00b7 Guided start"
                        + " \u00b7 4 concepts \u00b7 2 recent"
                        + " \u00b7 or type one word",
                GlobalSearchScreen.wallEndGuidedLabel(4, 2, false));
        assertEquals("Ende des gef\u00fchrten Starts \u00b7 Anleitung"
                        + " ausgeblendet \u00b7 3 zuletzt"
                        + " \u00b7 oder tippe ein Wort",
                GlobalSearchScreen.wallEndGuidedLabel(0, 3, true));
        assertEquals("End of the guided start \u00b7 type one word",
                GlobalSearchScreen.wallEndGuidedLabel(0, 0, false));
        assertEquals("End of this wall \u00b7 nearest exhibit and"
                        + " concepts hung \u00b7 try one word from the idea",
                GlobalSearchScreen.wallEndNomatchLabel(true, 4, false));
        assertEquals("Ende dieser Wand \u00b7 nichts geh\u00e4ngt"
                        + " \u00b7 versuch ein Wort aus der Idee",
                GlobalSearchScreen.wallEndNomatchLabel(false, 0, true));
        assertEquals("End of the options \u00b7 choose one answer",
                GlobalSearchScreen.wallEndProveLabel(false));
        assertEquals("Ende der Optionen \u00b7 w\u00e4hle eine Antwort",
                GlobalSearchScreen.wallEndProveLabel(true));
        assertEquals(2, GlobalSearchScreen.WALL_END_MAX_LINES);
    }

    /** Render assertions (411): writing plate inside the cover
        frame before the route sequence, destinations on guided
        rows, stacked room heads, closing wall in guided, results,
        nomatch and prove, gold once throughout. */
    @Test public void coverRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View plate = a.body.findViewWithTag("search-writing-plate");
        assertNotNull("writing plate", plate);
        assertTrue("plate inside cover frame",
                hasAncestorTag(plate, "search-head-frame"));
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertTrue("field inside writing plate",
                hasAncestorTag(field, "search-writing-plate"));
        assertTrue("clear inside writing plate", hasAncestorTag(
                a.body.findViewWithTag("search-clear"),
                "search-writing-plate"));
        assertNotNull("plate top rule",
                a.body.findViewWithTag("search-writing-plate-top"));
        assertEquals("destination per guided row",
                tagged(a, "search-concept-row").size(),
                tagged(a, "search-concept-destination").size());
        assertEquals("01 \u00b7 Search \u2192", ((TextView) tagged(a,
                "search-concept-destination").get(0)).getText().toString());
        TextView guidedEnd = (TextView) a.body.findViewWithTag(
                "search-wall-end");
        assertNotNull("guided closing wall", guidedEnd);
        assertTrue(guidedEnd.getText().toString()
                .startsWith("End of the guided start"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> heads = tagged(a, "search-group-head");
        assertFalse("room heads render", heads.isEmpty());
        for (View head : heads) {
            assertEquals("room head stacked", LinearLayout.VERTICAL,
                    ((LinearLayout) head).getOrientation());
            assertEquals("room title child 0", "search-group-title",
                    ((ViewGroup) head).getChildAt(0).getTag());
            assertEquals("room count under title", "search-room-count",
                    ((ViewGroup) head).getChildAt(1).getTag());
        }
        TextView resultsEnd = (TextView) a.body.findViewWithTag(
                "search-wall-end");
        assertNotNull("results closing wall", resultsEnd);
        assertTrue(resultsEnd.getText().toString()
                .startsWith("End of the wall"));
        assertTrue(resultsEnd.getText().toString()
                .contains("prove one, or clear the search"));
        List<View> proves = tagged(a, "search-action-prove");
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertNotNull("prove frame",
                a.body.findViewWithTag("search-prove-frame"));
        TextView proveEnd = (TextView) a.body.findViewWithTag(
                "search-wall-end");
        assertNotNull("prove closing wall", proveEnd);
        assertEquals("End of the options \u00b7 choose one answer",
                proveEnd.getText().toString());
        assertEquals("gold once in prove", 1,
                tagged(a, "search-gold-rule").size());
        field.setText("zzzzqqnomatch");
        ShadowLooper.idleMainLooper();
        TextView nomatchEnd = (TextView) a.body.findViewWithTag(
                "search-wall-end");
        assertNotNull("nomatch closing wall", nomatchEnd);
        assertTrue(nomatchEnd.getText().toString()
                .startsWith("End of this wall"));
    }

    /** Render assertions (320dp/XL): cover plate, destinations and
        closing wall start whole in the narrow room, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void coverRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("writing plate narrow",
                a.body.findViewWithTag("search-writing-plate"));
        assertTrue("field in plate narrow", hasAncestorTag(
                a.body.findViewWithTag("search-field"),
                "search-writing-plate"));
        assertEquals("destination per guided row narrow",
                tagged(a, "search-concept-row").size(),
                tagged(a, "search-concept-destination").size());
        assertNotNull("closing wall narrow",
                a.body.findViewWithTag("search-wall-end"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German destinations and
        closing wall in the narrow room, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void coverRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        assertEquals("01 \u00b7 Suchen \u2192", ((TextView) tagged(a,
                "search-concept-destination").get(0)).getText().toString());
        TextView end = (TextView) a.body.findViewWithTag("search-wall-end");
        assertNotNull("DE closing wall", end);
        assertTrue(end.getText().toString()
                .startsWith("Ende des gef\u00fchrten Starts"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Full-measure label wall rules (search11): destination on
        every entry, verdict wall-end and stopped clock in words,
        labels wrap whole at two lines, EN+DE. Pure. */
    @Test public void labelRules() {
        GlobalSearchIndex.Entry open = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.LESSON, "l1", "Pressing", "", "", "", -1);
        GlobalSearchIndex.Entry locked = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.LESSON, "l2", "Pressing", "", "", "", -1);
        locked.locked = true;
        assertEquals("Open \u2192",
                GlobalSearchScreen.entryDestinationLabel(open, false));
        assertEquals("\u00d6ffnen \u2192",
                GlobalSearchScreen.entryDestinationLabel(open, true));
        assertEquals("Unlock first \u2192",
                GlobalSearchScreen.entryDestinationLabel(locked, false));
        assertEquals("Freischalten \u2192",
                GlobalSearchScreen.entryDestinationLabel(locked, true));
        assertTrue(GlobalSearchScreen.wallEndReviewLabel(false)
                .startsWith("End of the options"));
        assertTrue(GlobalSearchScreen.wallEndReviewLabel(false)
                .contains("answer marked above"));
        assertTrue(GlobalSearchScreen.wallEndReviewLabel(true)
                .startsWith("Ende der Optionen"));
        assertTrue(GlobalSearchScreen.wallEndReviewLabel(true)
                .contains("Antwort oben markiert"));
        assertFalse(GlobalSearchScreen.wallEndReviewLabel(false)
                .contains("choose one answer"));
        assertEquals("Done", GlobalSearchScreen.clockDoneLabel(false));
        assertEquals("Fertig", GlobalSearchScreen.clockDoneLabel(true));
        assertTrue(GlobalSearchScreen.clockDoneDescription(false)
                .startsWith("Clock stopped"));
        assertTrue(GlobalSearchScreen.clockDoneDescription(true)
                .startsWith("Uhr gestoppt"));
        assertEquals(2, GlobalSearchScreen.LABEL_MAX_LINES);
    }

    /** Render assertions (411): stacked ledger, destination under
        guided title and on every entry, stacked prove head with
        title at full measure, verdict wall-end truthful and clock
        Done, stacked exits, gold once. */
    @Test public void labelRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View ledger = a.body.findViewWithTag("search-ledger-line");
        assertNotNull("ledger", ledger);
        assertEquals("ledger stacked", LinearLayout.VERTICAL,
                ((LinearLayout) ledger).getOrientation());
        assertEquals("route step child 0", "search-route-step",
                ((ViewGroup) ledger).getChildAt(0).getTag());
        assertEquals("summary under step", "search-ledger-summary",
                ((ViewGroup) ledger).getChildAt(1).getTag());
        TextView summary = (TextView) a.body.findViewWithTag(
                "search-ledger-summary");
        assertEquals("summary wraps whole", 2, summary.getMaxLines());
        assertEquals("destination per guided row",
                tagged(a, "search-concept-row").size(),
                tagged(a, "search-concept-destination").size());
        for (View destination : tagged(a, "search-concept-destination")) {
            assertTrue("destination under title",
                    hasAncestorTag(destination, "search-concept-label"));
        }
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertEquals("destination on every entry",
                tagged(a, "search-action-open").size(),
                tagged(a, "search-entry-destination").size());
        assertFalse("entries render",
                tagged(a, "search-entry-destination").isEmpty());
        List<View> proves = tagged(a, "search-action-prove");
        for (View prove : proves) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        View proveHead = a.body.findViewWithTag("search-prove-head");
        assertNotNull("prove head", proveHead);
        assertEquals("prove head stacked", LinearLayout.VERTICAL,
                ((LinearLayout) proveHead).getOrientation());
        assertEquals("plaque line child 0", "search-prove-plaque-line",
                ((ViewGroup) proveHead).getChildAt(0).getTag());
        assertEquals("title under plaque line", "search-prove-title",
                ((ViewGroup) proveHead).getChildAt(1).getTag());
        TextView proveTitle = (TextView) a.body.findViewWithTag(
                "search-prove-title");
        assertEquals("prove title wraps whole", 2,
                proveTitle.getMaxLines());
        assertNotNull("clock on plaque line", a.body.findViewWithTag(
                "search-prove-clock"));
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("options render", options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        TextView clock = (TextView) a.body.findViewWithTag(
                "search-prove-clock");
        assertEquals("clock done in verdict", "Done",
                clock.getText().toString());
        TextView end = (TextView) a.body.findViewWithTag("search-wall-end");
        assertNotNull("verdict wall end", end);
        assertTrue(end.getText().toString()
                .contains("answer marked above"));
        assertFalse(end.getText().toString()
                .contains("choose one answer"));
        View exits = a.body.findViewWithTag("search-open-back-row");
        assertNotNull("exits", exits);
        assertEquals("exits stacked", LinearLayout.VERTICAL,
                ((LinearLayout) exits).getOrientation());
        assertEquals("open child 0", "search-plaque-open",
                ((ViewGroup) exits).getChildAt(0).getTag());
        assertEquals("return under open", "search-back-results",
                ((ViewGroup) exits).getChildAt(1).getTag());
        assertEquals("gold once in verdict", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): stacked ledger and guided
        destinations start whole in the narrow room, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void labelRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View ledger = a.body.findViewWithTag("search-ledger-line");
        assertNotNull("ledger narrow", ledger);
        assertEquals("ledger stacked narrow", LinearLayout.VERTICAL,
                ((LinearLayout) ledger).getOrientation());
        assertEquals("destination per guided row narrow",
                tagged(a, "search-concept-row").size(),
                tagged(a, "search-concept-destination").size());
        TextView route = (TextView) a.body.findViewWithTag("search-sequence");
        assertNotNull("route line narrow", route);
        assertEquals("route line wraps whole", 2, route.getMaxLines());
        assertTrue("no step columns (search13)",
                tagged(a, "search-sequence-step").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German stacked ledger and
        destinations, never silent English, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void labelRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        View ledger = a.body.findViewWithTag("search-ledger-line");
        assertNotNull("DE ledger", ledger);
        assertEquals("DE ledger stacked", LinearLayout.VERTICAL,
                ((LinearLayout) ledger).getOrientation());
        assertEquals("01 \u00b7 Suchen \u2192", ((TextView) tagged(a,
                "search-concept-destination").get(0)).getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Single-axis catalogue rules (search12): no side column
        anywhere; number/letter ride in the exit/answer line,
        prove and clear are exits under the label EN+DE. Pure. */
    @Test public void axisRules() {
        GlobalSearchIndex.Entry open = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.LESSON, "l1", "Pressing", "", "", "", -1);
        GlobalSearchIndex.Entry locked = new GlobalSearchIndex.Entry(
                GlobalSearchIndex.Kind.LESSON, "l2", "Pressing", "", "", "", -1);
        locked.locked = true;
        assertEquals("01 \u00b7 Open \u2192",
                GlobalSearchScreen.entryExitLabel(1, open, false));
        assertEquals("02 \u00b7 \u00d6ffnen \u2192",
                GlobalSearchScreen.entryExitLabel(2, open, true));
        assertEquals("03 \u00b7 Unlock first \u2192",
                GlobalSearchScreen.entryExitLabel(3, locked, false));
        assertEquals("03 \u00b7 Freischalten \u2192",
                GlobalSearchScreen.entryExitLabel(3, locked, true));
        assertEquals("Prove \u00b7 60s \u2192",
                GlobalSearchScreen.proveExitLabel(false));
        assertEquals("Beweisen \u00b7 60 s \u2192",
                GlobalSearchScreen.proveExitLabel(true));
        assertEquals("01 \u00b7 Search \u2192",
                GlobalSearchScreen.conceptExitLabel("01", 0, false));
        assertEquals("02 \u00b7 Suchen",
                GlobalSearchScreen.conceptExitLabel("02", 1, true));
        assertEquals("\u21ba \u00b7 Again",
                GlobalSearchScreen.conceptExitLabel("\u21ba", -1, false));
        assertEquals("A \u00b7 Compact",
                GlobalSearchScreen.optionIndexLabel(0, "Compact"));
        assertEquals("D \u00b7 Kompakt",
                GlobalSearchScreen.optionIndexLabel(3, "Kompakt"));
        assertEquals("Clear", GlobalSearchScreen.clearExitLabel(false));
        assertEquals("L\u00f6schen",
                GlobalSearchScreen.clearExitLabel(true));
        assertTrue(GlobalSearchScreen.proveExitStrong(1));
        assertFalse(GlobalSearchScreen.proveExitStrong(2));
    }

    /** Render assertions (411): guided label full measure with
        numbered destination under it, entry exits under the
        label (no rail/divider/number column), lettered answer
        at full measure, gold once. */
    @Test public void axisRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        for (View row : tagged(a, "search-concept-row")) {
            assertEquals("guided label stacked", LinearLayout.VERTICAL,
                    ((LinearLayout) row).getOrientation());
        }
        assertEquals("01 \u00b7 Search \u2192", ((TextView) tagged(a,
                "search-concept-destination").get(0)).getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertEquals("exits per entry",
                tagged(a, "search-action-open").size(),
                tagged(a, "search-entry-exits").size());
        assertEquals("prove exit per entry",
                tagged(a, "search-action-open").size(),
                tagged(a, "search-action-prove").size());
        assertTrue("no rail divider",
                tagged(a, "search-prove-divider").isEmpty());
        assertTrue("no number column",
                tagged(a, "search-entry-index-line").isEmpty());
        for (View prove : tagged(a, "search-action-prove")) {
            assertTrue("prove under label",
                    hasAncestorTag(prove, "search-entry-exits"));
            assertEquals("Prove \u00b7 60s \u2192",
                    ((TextView) prove).getText().toString());
        }
        TextView clear = (TextView) a.body.findViewWithTag("search-clear");
        assertEquals("clear named in words", "Clear",
                clear.getText().toString());
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("options render", options.isEmpty());
        for (View option : options) {
            assertEquals("one answer line per option", 1,
                    ((ViewGroup) option).getChildCount());
        }
        assertTrue("letter in answer line",
                ((TextView) ((ViewGroup) options.get(0)).getChildAt(0))
                        .getText().toString().startsWith("A \u00b7 "));
        assertEquals("gold once in prove", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): single axis holds in the
        narrow room, destinations numbered, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void axisRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        for (View row : tagged(a, "search-concept-row")) {
            assertEquals("guided label stacked narrow",
                    LinearLayout.VERTICAL,
                    ((LinearLayout) row).getOrientation());
        }
        assertFalse("destinations render narrow",
                tagged(a, "search-concept-destination").isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German numbered destination
        and clear exit, never silent English, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void axisRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        assertEquals("01 \u00b7 Suchen \u2192", ((TextView) tagged(a,
                "search-concept-destination").get(0)).getText().toString());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        TextView clear = (TextView) a.body.findViewWithTag("search-clear");
        assertEquals("DE clear named in words", "L\u00f6schen",
                clear.getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Framed-plate catalogue rules (search13): plates framed on
        four sides with a narrow-room pad, route as one line with
        exact step span ranges EN+DE. Pure. */
    @Test public void plateRules() {
        assertEquals(1, GlobalSearchScreen.PLATE_STROKE_DP);
        assertEquals(12, GlobalSearchScreen.platePadDp(320));
        assertEquals(16, GlobalSearchScreen.platePadDp(411));
        assertEquals(16, GlobalSearchScreen.platePadDp(0));
        assertEquals("01 \u00b7 Find \u2014 02 \u00b7 Prove"
                        + " \u2014 03 \u00b7 Review",
                GlobalSearchScreen.sequenceLine(false));
        assertEquals("01 \u00b7 Finden \u2014 02 \u00b7 Beweisen"
                        + " \u2014 03 \u00b7 Wiederholen",
                GlobalSearchScreen.sequenceLine(true));
        for (boolean de : new boolean[] {false, true}) {
            String line = GlobalSearchScreen.sequenceLine(de);
            for (int step = 0; step < 3; step++) {
                assertEquals(GlobalSearchScreen.sequenceStep(step, de),
                        line.substring(
                                GlobalSearchScreen.sequenceStepStart(step, de),
                                GlobalSearchScreen.sequenceStepEnd(step, de)));
            }
        }
        assertEquals(0, GlobalSearchScreen.sequenceStepStart(0, false));
        assertEquals(GlobalSearchScreen.sequenceLine(false).length(),
                GlobalSearchScreen.sequenceStepEnd(2, false));
        assertEquals(GlobalSearchScreen.sequenceLine(true).length(),
                GlobalSearchScreen.sequenceStepEnd(9, true));
    }

    /** Render assertions (411): cover plate framed, route one
        line, lead concept plate framed, featured entry plate per
        kind, exits stacked open over prove, question and verdict
        plates framed, gold once. */
    @Test public void plateRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("cover plate framed",
                a.body.findViewWithTag("search-head-frame").getBackground());
        TextView route = (TextView) a.body.findViewWithTag("search-sequence");
        assertEquals(GlobalSearchScreen.sequenceLine(false),
                route.getText().toString());
        assertTrue("no step columns",
                tagged(a, "search-sequence-step").isEmpty());
        assertNotNull("lead concept plate framed",
                a.body.findViewWithTag("search-concept-plate").getBackground());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> heads = tagged(a, "search-group-head");
        assertFalse("room heads render", heads.isEmpty());
        assertEquals("featured plate per kind", heads.size(),
                tagged(a, "search-entry-featured").size());
        for (View featured : tagged(a, "search-entry-featured")) {
            assertNotNull("featured plate framed", featured.getBackground());
        }
        for (View exits : tagged(a, "search-entry-exits")) {
            assertEquals("exits stacked", LinearLayout.VERTICAL,
                    ((LinearLayout) exits).getOrientation());
            assertEquals("open over prove", "search-entry-destination",
                    ((ViewGroup) exits).getChildAt(0).getTag());
            assertEquals("prove under open", "search-action-prove",
                    ((ViewGroup) exits).getChildAt(1).getTag());
        }
        assertEquals("gold once in results", 1,
                tagged(a, "search-gold-rule").size());
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertNotNull("question plate framed",
                a.body.findViewWithTag("search-prove-frame").getBackground());
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("options render", options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("verdict plate framed",
                a.body.findViewWithTag("search-verdict-frame").getBackground());
        assertEquals("gold once in verdict", 1,
                tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): plates and route line hold
        in the narrow room, gold once, concepts render. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void plateRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertNotNull("cover plate framed narrow",
                a.body.findViewWithTag("search-head-frame").getBackground());
        TextView route = (TextView) a.body.findViewWithTag("search-sequence");
        assertNotNull("route line narrow", route);
        assertEquals("route line wraps whole", 2, route.getMaxLines());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German route line and plate,
        never silent English, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void plateRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView route = (TextView) a.body.findViewWithTag("search-sequence");
        assertEquals(GlobalSearchScreen.sequenceLine(true),
                route.getText().toString());
        assertNotNull("cover plate framed DE",
                a.body.findViewWithTag("search-head-frame").getBackground());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Chrome-band threshold + dock-clear rhythm (search14):
        mirror frames train61 showed the right-aligned Catalogue
        title colliding with the floating search/TQ pair at
        320dp/XL and the index starting sliced above an
        oversized dock. Pins the pure geometry that removes
        both. Pure. */
    @Test public void chromeBandRules() {
        assertEquals(116, GlobalSearchScreen.CHROME_PAIR_RESERVE_DP);
        assertEquals(58, GlobalSearchScreen.CHROME_BAND_DP);
        assertEquals("Catalogue \u00b7 Exhibit 01 \u00b7 Search",
                GlobalSearchScreen.catalogueTitleLabel(false));
        assertEquals("Katalog \u00b7 Exponat 01 \u00b7 Suche",
                GlobalSearchScreen.catalogueTitleLabel(true));
        assertTrue(GlobalSearchScreen.compactRoom(320, 1f));
        assertTrue(GlobalSearchScreen.compactRoom(411, 2f));
        assertTrue(GlobalSearchScreen.compactRoom(411, 1.3f));
        assertFalse(GlobalSearchScreen.compactRoom(411, 1f));
        assertFalse(GlobalSearchScreen.compactRoom(0, 1f));
        assertEquals(8, GlobalSearchScreen.platePadVerticalDp(true));
        assertEquals(12, GlobalSearchScreen.platePadVerticalDp(false));
        float xl = GlobalSearchScreen.headlineSp(320, 2f);
        assertTrue("compact headline effective <= 32sp: " + xl,
                xl * 2f <= 32.001f);
        assertEquals(34f, GlobalSearchScreen.headlineSp(411, 1f), 0.001f);
        assertEquals(52, GlobalSearchScreen.fieldMinHeightDp(true));
        assertEquals(60, GlobalSearchScreen.fieldMinHeightDp(false));
        assertEquals(8, GlobalSearchScreen.ledgerTopPadDp(true));
        assertEquals(14, GlobalSearchScreen.ledgerTopPadDp(false));
        assertEquals(12, GlobalSearchScreen.groupHeadTopPadDp(true));
        assertEquals(20, GlobalSearchScreen.groupHeadTopPadDp(false));
        assertEquals(60, GlobalSearchScreen.conceptRowMinDp(0, true));
        assertEquals(52, GlobalSearchScreen.conceptRowMinDp(1, true));
        assertEquals(68, GlobalSearchScreen.conceptRowMinDp(0, false));
        assertEquals(56, GlobalSearchScreen.conceptRowMinDp(1, false));
        assertEquals(56, GlobalSearchScreen.optionRowMinDp(true));
        assertEquals(64, GlobalSearchScreen.optionRowMinDp(false));
        assertEquals(8, GlobalSearchScreen.wallEndPadVerticalDp(true));
        assertEquals(12, GlobalSearchScreen.wallEndPadVerticalDp(false));
        // Touch floors never drop under 48dp in the compact room.
        assertTrue(GlobalSearchScreen.conceptRowMinDp(1, true) >= 48);
        assertTrue(GlobalSearchScreen.optionRowMinDp(true) >= 48);
        assertTrue(GlobalSearchScreen.fieldMinHeightDp(true) >= 48);
    }

    /** Render assertions (411): rail holds Back alone with the
        chrome pair's width reserved empty at the end, catalogue
        title is the cover plate's plaque line, gold once. */
    @Test public void chromeBandRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        float density = a.getResources().getDisplayMetrics().density;
        View rail = a.body.findViewWithTag("search-rail");
        assertNotNull("rail", rail);
        assertEquals("rail holds Back alone", 1,
                ((ViewGroup) rail).getChildCount());
        assertTrue("chrome reserve at rail end: " + rail.getPaddingRight(),
                rail.getPaddingRight()
                        >= GlobalSearchScreen.CHROME_PAIR_RESERVE_DP * density - 1);
        assertTrue("rail is the chrome band: " + rail.getMinimumHeight(),
                rail.getMinimumHeight()
                        >= GlobalSearchScreen.CHROME_BAND_DP * density - 1);
        TextView title = (TextView) a.body.findViewWithTag(
                "search-catalogue-label");
        assertNotNull("catalogue title", title);
        assertEquals(GlobalSearchScreen.catalogueTitleLabel(false),
                title.getText().toString());
        assertTrue("title inside cover plate, below the band",
                hasAncestorTag(title, "search-head-frame"));
        assertEquals("title spoken whole",
                GlobalSearchScreen.catalogueTitleLabel(false),
                String.valueOf(title.getContentDescription()));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
    }

    /** Render assertions (320dp/XL): no title in the chrome
        band, compact headline/field, concept index starts,
        gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void chromeBandRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        float density = a.getResources().getDisplayMetrics().density;
        View rail = a.body.findViewWithTag("search-rail");
        assertEquals("rail holds Back alone narrow", 1,
                ((ViewGroup) rail).getChildCount());
        assertTrue("chrome reserve narrow",
                rail.getPaddingRight()
                        >= GlobalSearchScreen.CHROME_PAIR_RESERVE_DP * density - 1);
        TextView title = (TextView) a.body.findViewWithTag(
                "search-catalogue-label");
        assertTrue("title in cover plate narrow",
                hasAncestorTag(title, "search-head-frame"));
        assertEquals("title wraps whole narrow", 2, title.getMaxLines());
        TextView headline = (TextView) a.body.findViewWithTag("search-headline");
        assertTrue("headline effective <= 32sp narrow: "
                        + headline.getTextSize() / density,
                headline.getTextSize() / density <= 32.5f);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertTrue("compact field floor narrow",
                field.getMinimumHeight()
                        <= GlobalSearchScreen.fieldMinHeightDp(true) * density + 1);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German catalogue plaque
        line in the cover plate, Back alone in the band, gold
        once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void chromeBandRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        View rail = a.body.findViewWithTag("search-rail");
        assertEquals("rail holds Back alone DE", 1,
                ((ViewGroup) rail).getChildCount());
        TextView title = (TextView) a.body.findViewWithTag(
                "search-catalogue-label");
        assertEquals(GlobalSearchScreen.catalogueTitleLabel(true),
                title.getText().toString());
        assertTrue("DE title in cover plate",
                hasAncestorTag(title, "search-head-frame"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Ceilinged plaque wall + closing reserve (search15): plaque
        labels were the family's one uncapped text (12sp shared
        label = 24sp effective at XL, wrapping into ellipsize and
        pushing the index under the dock at 320dp/XL); the narrow
        headline still wrapped DE to two lines at the 32sp cap;
        featured exits hung outside their plate; the closing line
        had no family air under it against the oversized XL dock.
        Pins the pure ceiling/reserve/plate rules. Pure. */
    @Test public void ceilingRules() {
        assertEquals(12f, GlobalSearchScreen.LABEL_SP, 0.001f);
        assertEquals(15f, GlobalSearchScreen.LABEL_MAX_EFFECTIVE_SP,
                0.001f);
        assertEquals(12f, GlobalSearchScreen.labelSp(1f), 0.001f);
        assertEquals(12f, GlobalSearchScreen.labelSp(0.85f), 0.001f);
        assertTrue("label effective <= 15sp at 1.3x",
                GlobalSearchScreen.labelSp(1.3f) * 1.3f <= 15.001f);
        assertEquals(7.5f, GlobalSearchScreen.labelSp(2f), 0.001f);
        assertTrue("label effective <= 15sp at XL",
                GlobalSearchScreen.labelSp(2f) * 2f <= 15.001f);
        assertTrue("narrow headline effective <= 28sp",
                GlobalSearchScreen.headlineSp(320, 2f) * 2f <= 28.001f);
        assertEquals(28f, GlobalSearchScreen.headlineSp(320, 1f),
                0.001f);
        assertTrue("wide XL headline effective <= 32sp",
                GlobalSearchScreen.headlineSp(411, 2f) * 2f <= 32.001f);
        assertEquals(34f, GlobalSearchScreen.headlineSp(411, 1f),
                0.001f);
        assertEquals(28, GlobalSearchScreen.closingReserveDp(true));
        assertEquals(20, GlobalSearchScreen.closingReserveDp(false));
        assertTrue(GlobalSearchScreen.exitsInsidePlate(1));
        assertFalse(GlobalSearchScreen.exitsInsidePlate(2));
        assertFalse(GlobalSearchScreen.exitsInsidePlate(0));
    }

    /** Render assertions (411): plaque labels at resting size,
        closing reserve under the wall, featured exits inside
        their plate, gold once. */
    @Test public void ceilingRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        float density = a.getResources().getDisplayMetrics().density;
        TextView title = (TextView) a.body.findViewWithTag(
                "search-catalogue-label");
        assertTrue("title label ceiling resting: "
                        + title.getTextSize() / density,
                title.getTextSize() / density <= 15.5f);
        TextView route = (TextView) a.body.findViewWithTag(
                "search-sequence");
        assertTrue("route label ceiling resting",
                route.getTextSize() / density <= 15.5f);
        TextView end = (TextView) a.body.findViewWithTag(
                "search-wall-end");
        assertNotNull("wall end", end);
        assertTrue("wall-end label ceiling resting",
                end.getTextSize() / density <= 15.5f);
        View results = a.body.findViewWithTag("search-results");
        assertNotNull("results column", results);
        assertTrue("closing reserve resting: "
                        + results.getPaddingBottom(),
                results.getPaddingBottom()
                        >= GlobalSearchScreen.closingReserveDp(false)
                                * density - 1);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        boolean featuredExitsInside = false;
        for (View exits : tagged(a, "search-entry-exits")) {
            if (hasAncestorTag(exits, "search-entry-featured")) {
                featuredExitsInside = true;
            }
        }
        assertTrue("featured exits inside plate", featuredExitsInside);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): every plaque label under
        the 15sp ceiling (was 24sp effective), narrow headline
        one exhibit line, compact closing reserve against the
        oversized dock, concept index starts, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void ceilingRenders320Xl() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        float density = a.getResources().getDisplayMetrics().density;
        for (String tag : new String[] {"search-catalogue-label",
                "search-sequence", "search-ledger-summary",
                "search-wall-end"}) {
            TextView label = (TextView) a.body.findViewWithTag(tag);
            assertNotNull(tag, label);
            assertTrue(tag + " effective <= 15sp: "
                            + label.getTextSize() / density,
                    label.getTextSize() / density <= 15.5f);
        }
        TextView headline = (TextView) a.body.findViewWithTag(
                "search-headline");
        assertTrue("narrow headline effective <= 28sp: "
                        + headline.getTextSize() / density,
                headline.getTextSize() / density <= 28.5f);
        View results = a.body.findViewWithTag("search-results");
        assertTrue("compact closing reserve: "
                        + results.getPaddingBottom(),
                results.getPaddingBottom()
                        >= GlobalSearchScreen.closingReserveDp(true)
                                * density - 1);
        View rail = a.body.findViewWithTag("search-rail");
        assertEquals("rail holds Back alone narrow", 1,
                ((ViewGroup) rail).getChildCount());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German catalogue title
        whole under the ceiling, compact closing reserve, gold
        once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void ceilingRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        float density = a.getResources().getDisplayMetrics().density;
        TextView title = (TextView) a.body.findViewWithTag(
                "search-catalogue-label");
        assertEquals(GlobalSearchScreen.catalogueTitleLabel(true),
                title.getText().toString());
        assertTrue("DE title label ceiling",
                title.getTextSize() / density <= 15.5f);
        View results = a.body.findViewWithTag("search-results");
        assertTrue("DE compact closing reserve",
                results.getPaddingBottom()
                        >= GlobalSearchScreen.closingReserveDp(true)
                                * density - 1);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** One hierarchy ceiling + one touch floor (search16): in
        the narrow room at XL the verdict (31sp effective),
        plaque headline, room title and featured entry title
        (30sp) all rendered over the cover headline's 28sp
        narrow ceiling, and the quiet entry label -- the whole
        open surface, title only -- had no 48dp floor while
        every exit around it held one. Pins the pure ceiling
        and floor rules. Pure. */
    @Test public void hierarchyRules() {
        assertEquals(28f, GlobalSearchScreen.displayCeilingSp(320, 2f),
                0.001f);
        assertEquals(28f, GlobalSearchScreen.displayCeilingSp(320, 1f),
                0.001f);
        assertEquals(32f, GlobalSearchScreen.displayCeilingSp(411, 2f),
                0.001f);
        assertEquals(36f, GlobalSearchScreen.displayCeilingSp(411, 1f),
                0.001f);
        // Narrow XL: no display text over the cover's 28sp.
        assertTrue("verdict narrow XL <= 28sp effective",
                GlobalSearchScreen.displaySp(28f, 31f, 320, 2f) * 2f
                        <= 28.001f);
        assertTrue("plaque narrow XL <= 28sp effective",
                GlobalSearchScreen.displaySp(28f, 30f, 320, 2f) * 2f
                        <= 28.001f);
        assertTrue("room narrow XL <= 28sp effective",
                GlobalSearchScreen.displaySp(24f, 30f, 320, 2f) * 2f
                        <= 28.001f);
        assertTrue("featured entry narrow XL <= 28sp effective",
                GlobalSearchScreen.displaySp(26f, 30f, 320, 2f) * 2f
                        <= 28.001f);
        assertTrue("question narrow XL under the ceiling",
                GlobalSearchScreen.displaySp(24f, 27f, 320, 2f) * 2f
                        <= 27.001f);
        assertTrue("quiet entry narrow XL <= 22sp effective",
                GlobalSearchScreen.displaySp(19f, 22f, 320, 2f) * 2f
                        <= 22.001f);
        // Resting sizes unchanged in every room.
        assertEquals(30f, GlobalSearchScreen.displaySp(30f, 34f, 411, 1f),
                0.001f);
        assertEquals(28f, GlobalSearchScreen.displaySp(28f, 30f, 320, 1f),
                0.001f);
        assertEquals(26f, GlobalSearchScreen.displaySp(26f, 30f, 411, 1f),
                0.001f);
        assertEquals(24f, GlobalSearchScreen.displaySp(24f, 30f, 320, 1f),
                0.001f);
        // Wide XL keeps its own lower caps under the 32sp ceiling.
        assertTrue("verdict wide XL <= 31sp effective",
                GlobalSearchScreen.displaySp(28f, 31f, 411, 2f) * 2f
                        <= 31.001f);
        assertEquals(48, GlobalSearchScreen.TOUCH_MIN_DP);
        assertTrue(GlobalSearchScreen.conceptRowMinDp(1, true)
                >= GlobalSearchScreen.TOUCH_MIN_DP);
        assertTrue(GlobalSearchScreen.optionRowMinDp(true)
                >= GlobalSearchScreen.TOUCH_MIN_DP);
        assertTrue(GlobalSearchScreen.fieldMinHeightDp(true)
                >= GlobalSearchScreen.TOUCH_MIN_DP);
    }

    /** Render assertions (411): featured concept under its
        cap, every entry open surface holding the touch floor,
        room titles under the ceiling, gold once. */
    @Test public void hierarchyRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        float density = a.getResources().getDisplayMetrics().density;
        TextView featured = (TextView) a.body.findViewWithTag(
                "search-concept-featured");
        assertNotNull("featured concept", featured);
        assertTrue("featured concept <= 28sp resting: "
                        + featured.getTextSize() / density,
                featured.getTextSize() / density <= 28.5f);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertFalse("entry open surfaces render",
                tagged(a, "search-action-open").isEmpty());
        for (View open : tagged(a, "search-action-open")) {
            assertTrue("entry open touch floor: "
                            + open.getMinimumHeight(),
                    open.getMinimumHeight()
                            >= GlobalSearchScreen.TOUCH_MIN_DP * density - 1);
        }
        assertFalse("room titles render",
                tagged(a, "search-group-title").isEmpty());
        for (View room : tagged(a, "search-group-title")) {
            assertTrue("room title under ceiling resting",
                    ((TextView) room).getTextSize() / density <= 30.5f);
        }
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): room titles and featured
        concept at or under the narrow 28sp ceiling (room was
        30sp effective), entry open surfaces holding the touch
        floor in the compact room, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void hierarchyRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        float density = a.getResources().getDisplayMetrics().density;
        TextView featured = (TextView) a.body.findViewWithTag(
                "search-concept-featured");
        assertNotNull("featured concept narrow", featured);
        assertTrue("featured concept narrow XL <= 28sp effective: "
                        + featured.getTextSize() / density,
                featured.getTextSize() / density <= 28.5f);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertFalse("room titles render narrow",
                tagged(a, "search-group-title").isEmpty());
        for (View room : tagged(a, "search-group-title")) {
            assertTrue("room title narrow XL <= 28sp effective: "
                            + ((TextView) room).getTextSize() / density,
                    ((TextView) room).getTextSize() / density <= 28.5f);
        }
        assertFalse("entry open surfaces render narrow",
                tagged(a, "search-action-open").isEmpty());
        for (View open : tagged(a, "search-action-open")) {
            assertTrue("entry open touch floor narrow XL",
                    open.getMinimumHeight()
                            >= GlobalSearchScreen.TOUCH_MIN_DP * density - 1);
        }
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German featured concept
        and room titles under the narrow ceiling, entry open
        surfaces holding the floor, gold once, never silent
        English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void hierarchyRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        float density = a.getResources().getDisplayMetrics().density;
        TextView featured = (TextView) a.body.findViewWithTag(
                "search-concept-featured");
        assertNotNull("DE featured concept", featured);
        assertTrue("DE featured concept <= 28sp: "
                        + featured.getTextSize() / density,
                featured.getTextSize() / density <= 28.5f);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertFalse("DE room titles render",
                tagged(a, "search-group-title").isEmpty());
        for (View room : tagged(a, "search-group-title")) {
            assertTrue("DE room title <= 28sp narrow",
                    ((TextView) room).getTextSize() / density <= 28.5f);
        }
        assertFalse("DE entry open surfaces render",
                tagged(a, "search-action-open").isEmpty());
        for (View open : tagged(a, "search-action-open")) {
            assertTrue("DE entry open touch floor",
                    open.getMinimumHeight()
                            >= GlobalSearchScreen.TOUCH_MIN_DP * density - 1);
        }
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Room change settles and speaks (search17): the family
        had no motion and no spoken room change -- prove
        opened silent, the verdict appended silent under
        disabled options, state plaques never announced, the
        cover headline was not a heading. Pins the pure
        settle/announcement rules. Pure. */
    @Test public void roomChangeRules() {
        assertEquals(180L, GlobalSearchScreen.ROOM_SETTLE_MS);
        assertEquals(8, GlobalSearchScreen.ROOM_RISE_DP);
        assertEquals(180L, GlobalSearchScreen.roomSettleMs(false, false));
        assertEquals(0L, GlobalSearchScreen.roomSettleMs(true, false));
        assertEquals(0L, GlobalSearchScreen.roomSettleMs(false, true));
        assertEquals(0L, GlobalSearchScreen.roomSettleMs(true, true));
        assertEquals("Prove it: Pressing. 60 seconds, 4 options.",
                GlobalSearchScreen.proveAnnouncement("Pressing", 4, false));
        assertEquals("Beweise es: Pressing. 60 Sekunden, 1 Antwort.",
                GlobalSearchScreen.proveAnnouncement("Pressing", 1, true));
        assertEquals("Proved. Correct answer: Compact.",
                GlobalSearchScreen.verdictAnnouncement(0, true,
                        "Compact", false));
        assertEquals("Noch nicht. Richtige Antwort: Kompakt.",
                GlobalSearchScreen.verdictAnnouncement(1, false,
                        "Kompakt", true));
        assertEquals("Zeit um. Richtige Antwort: Kompakt.",
                GlobalSearchScreen.verdictAnnouncement(-1, false,
                        "Kompakt", true));
        assertEquals("Locked. Finish Pressing first.",
                GlobalSearchScreen.stateAnnouncement("Locked",
                        "Finish Pressing first."));
        assertEquals("Gesperrt",
                GlobalSearchScreen.stateAnnouncement("Gesperrt", ""));
        assertEquals("", GlobalSearchScreen.stateAnnouncement(null, null));
    }

    /** Render assertions (411): cover headline is a heading,
        field carries the search IME action, prove question
        and verdict hang as headings at rest alpha, options
        disabled after reveal, gold once. */
    @Test public void roomChangeRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View headline = a.body.findViewWithTag("search-headline");
        assertNotNull("cover headline", headline);
        assertTrue("cover headline is a heading",
                headline.isAccessibilityHeading());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH,
                field.getImeOptions()
                        & android.view.inputmethod.EditorInfo.IME_MASK_ACTION);
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        View question = a.body.findViewWithTag("search-prove-question");
        assertNotNull("prove question", question);
        assertTrue("question is a heading",
                question.isAccessibilityHeading());
        View frame = a.body.findViewWithTag("search-prove-frame");
        assertTrue("question plate never dimmer than settle floor",
                frame.getAlpha() >= 0.55f);
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("prove options render", options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        View verdict = a.body.findViewWithTag("search-verdict");
        assertNotNull("verdict", verdict);
        assertTrue("verdict is a heading", verdict.isAccessibilityHeading());
        for (View option : tagged(a, "search-prove-option")) {
            assertFalse("option disabled after reveal", option.isEnabled());
        }
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): cover heading and search
        IME action hold in the narrow room, concept index
        starts, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void roomChangeRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View headline = a.body.findViewWithTag("search-headline");
        assertNotNull("cover headline narrow", headline);
        assertTrue("cover headline heading narrow",
                headline.isAccessibilityHeading());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH,
                field.getImeOptions()
                        & android.view.inputmethod.EditorInfo.IME_MASK_ACTION);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German cover heading,
        search IME action, concept index settled, gold once,
        never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void roomChangeRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        View headline = a.body.findViewWithTag("search-headline");
        assertNotNull("DE cover headline", headline);
        assertTrue("DE cover headline is a heading",
                headline.isAccessibilityHeading());
        assertEquals("Finde es. Beweise es.",
                ((TextView) headline).getText().toString());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertEquals(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH,
                field.getImeOptions()
                        & android.view.inputmethod.EditorInfo.IME_MASK_ACTION);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Search match-light redesign (2026-12-31, base 91827d87):
        the catalogue answered a query with unmarked text, so the
        learner could not see why an exhibit was hung or find
        their own word on the wall. Pins the pure lit ranges
        EN+DE; frames judged same train it lands. */
    private static String rangeText(String text, int[] range) {
        return text.substring(range[0], range[1]);
    }

    @Test public void matchLightRules() {
        assertEquals(3, GlobalSearchScreen.MATCH_MIN_TERM);
        List<int[]> exact = GlobalSearchScreen.matchRanges(
                "Pressing together", "pressing");
        assertEquals(1, exact.size());
        assertEquals("Pressing", rangeText("Pressing together",
                exact.get(0)));
        List<int[]> prefix = GlobalSearchScreen.matchRanges(
                "Pressing together", "press");
        assertEquals(1, prefix.size());
        assertEquals("Pressing", rangeText("Pressing together",
                prefix.get(0)));
        List<int[]> carried = GlobalSearchScreen.matchRanges(
                "Press the ball", "pressing");
        assertEquals(1, carried.size());
        assertEquals("Press", rangeText("Press the ball",
                carried.get(0)));
        List<int[]> german = GlobalSearchScreen.matchRanges(
                "Gemeinsam pressen", "pressen");
        assertEquals(1, german.size());
        assertEquals("pressen", rangeText("Gemeinsam pressen",
                german.get(0)));
        List<int[]> folded = GlobalSearchScreen.matchRanges(
                "Übung am Flügel", "ubung flugel");
        assertEquals(2, folded.size());
        assertEquals("Übung", rangeText("Übung am Flügel",
                folded.get(0)));
        assertEquals("Flügel", rangeText("Übung am Flügel",
                folded.get(1)));
        assertTrue("stopwords never lit", GlobalSearchScreen
                .matchRanges("The press and the cover", "the and")
                .isEmpty());
        assertTrue("fragments never lit", GlobalSearchScreen
                .matchRanges("Pressing", "pr").isEmpty());
        assertTrue("null text", GlobalSearchScreen
                .matchRanges(null, "pressing").isEmpty());
        assertTrue("null query", GlobalSearchScreen
                .matchRanges("Pressing", null).isEmpty());
        assertEquals("Pressing together", GlobalSearchScreen
                .litText("Pressing together", "pressing").toString());
        assertEquals("", GlobalSearchScreen
                .litText(null, "pressing").toString());
    }

    private static int litSpanCount(View view) {
        if (!(view instanceof TextView)) return 0;
        CharSequence text = ((TextView) view).getText();
        if (!(text instanceof android.text.Spanned)) return 0;
        return ((android.text.Spanned) text).getSpans(0,
                text.length(),
                android.text.style.UnderlineSpan.class).length;
    }

    /** Render assertions (411): results carry the query's
        light in entry titles, prove question and options carry
        none (no cue), gold once. */
    @Test public void matchLightRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        List<View> titles = tagged(a, "search-entry-title");
        assertFalse("entry titles render", titles.isEmpty());
        int lit = 0;
        for (View title : titles) lit += litSpanCount(title);
        assertTrue("query word lit in results: " + lit, lit >= 1);
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        View question = a.body.findViewWithTag("search-prove-question");
        assertNotNull("prove question", question);
        assertEquals("question never cued", 0, litSpanCount(question));
        for (View option : tagged(a, "search-prove-option")) {
            assertEquals("option never cued", 0, litSpanCount(option));
        }
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): lit titles hold in the
        narrow room, concept index starts, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void matchLightRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        int lit = 0;
        for (View title : tagged(a, "search-entry-title")) {
            lit += litSpanCount(title);
        }
        assertTrue("query word lit narrow: " + lit, lit >= 1);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German cover, lit results
        under it, gold once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void matchLightRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        int lit = 0;
        for (View title : tagged(a, "search-entry-title")) {
            lit += litSpanCount(title);
        }
        assertTrue("query word lit DE room: " + lit, lit >= 1);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Search lit-plate redesign (2026-12-31, base 03f965e4):
        every plate was a transparent frame on the page ground
        (cover hero text in a void) and only the entry title
        broke balanced, so DE display serif could break
        mid-word. Pins the pooled-light plate and the
        whole-word display rule; frames judged same train. */
    @Test public void litPlateRules() {
        assertEquals(PremiumUi.RAISED,
                GlobalSearchScreen.PLATE_LIGHT_TOP);
        assertEquals(PremiumUi.PAGE_GROUND,
                GlobalSearchScreen.PLATE_LIGHT_BOTTOM);
        assertEquals(2, GlobalSearchScreen.plateLightColors().length);
        assertEquals(PremiumUi.RAISED,
                GlobalSearchScreen.plateLightColors()[0]);
        assertEquals(PremiumUi.PAGE_GROUND,
                GlobalSearchScreen.plateLightColors()[1]);
        assertTrue("light pools, never flat void",
                GlobalSearchScreen.PLATE_LIGHT_TOP
                        != GlobalSearchScreen.PLATE_LIGHT_BOTTOM);
        assertEquals(android.graphics.text.LineBreaker
                        .BREAK_STRATEGY_BALANCED,
                GlobalSearchScreen.displayBreakStrategy());
        assertEquals(android.text.Layout
                        .HYPHENATION_FREQUENCY_NONE,
                GlobalSearchScreen.displayHyphenation());
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
        assertEquals(180L, GlobalSearchScreen.roomSettleMs(false, false));
    }

    private static boolean wholeWord(View view) {
        if (!(view instanceof TextView)) return false;
        TextView text = (TextView) view;
        return text.getBreakStrategy()
                        == GlobalSearchScreen.displayBreakStrategy()
                && text.getHyphenationFrequency()
                        == GlobalSearchScreen.displayHyphenation();
    }

    private static boolean litPlate(View view) {
        return view != null && view.getBackground()
                instanceof android.graphics.drawable.GradientDrawable;
    }

    /** Render assertions (411): cover plate lit and settling
        with movement, headline/concept/room/entry/question/
        option/verdict serif whole-word, featured plate lit,
        gold once. */
    @Test public void litPlateRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View headFrame = a.body.findViewWithTag("search-head-frame");
        assertTrue("cover plate lit, not void", litPlate(headFrame));
        assertTrue("cover settles from settle floor",
                headFrame.getAlpha() >= 0.55f);
        assertTrue("cover movement within rise",
                headFrame.getTranslationY()
                        <= PremiumUi.dp(a,
                                GlobalSearchScreen.ROOM_RISE_DP) + 1);
        assertTrue("headline whole-word",
                wholeWord(a.body.findViewWithTag("search-headline")));
        assertTrue("lead concept whole-word", wholeWord(
                a.body.findViewWithTag("search-concept-featured")));
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertTrue("room title whole-word", wholeWord(
                a.body.findViewWithTag("search-group-title")));
        assertTrue("entry title whole-word", wholeWord(
                a.body.findViewWithTag("search-entry-title")));
        assertTrue("featured plate lit", litPlate(
                a.body.findViewWithTag("search-entry-featured")));
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertTrue("question plate lit", litPlate(
                a.body.findViewWithTag("search-prove-frame")));
        assertTrue("question whole-word", wholeWord(
                a.body.findViewWithTag("search-prove-question")));
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("prove options render", options.isEmpty());
        assertTrue("option whole-word", wholeWord(
                ((LinearLayout) options.get(0)).getChildAt(0)));
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("verdict plate lit", litPlate(
                a.body.findViewWithTag("search-verdict-frame")));
        assertTrue("verdict whole-word", wholeWord(
                a.body.findViewWithTag("search-verdict")));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): lit cover, whole-word
        headline at two lines max, concept index starts whole,
        gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void litPlateRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("cover plate lit narrow", litPlate(
                a.body.findViewWithTag("search-head-frame")));
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertTrue("headline whole-word narrow", wholeWord(headline));
        assertEquals(2, headline.getMaxLines());
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        never mid-word, lit cover, concept index settled,
        gold once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void litPlateRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        assertTrue("DE cover plate lit", litPlate(
                a.body.findViewWithTag("search-head-frame")));
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        assertTrue("DE headline whole-word", wholeWord(headline));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    @Test public void hungPlateRules() {
        assertEquals(6, GlobalSearchScreen.PLATE_HANG_DP);
        assertEquals(6, GlobalSearchScreen.plateHangDp());
        assertEquals(0xFF120A24, GlobalSearchScreen.PLATE_SHADOW);
        assertEquals(0xFF120A24,
                GlobalSearchScreen.plateShadowColor());
        assertTrue("hang lifts, never flush",
                GlobalSearchScreen.plateHangDp() > 0);
        assertTrue("shadow is room darkness, never gold",
                GlobalSearchScreen.plateShadowColor()
                        != PremiumUi.GOLD);
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
        assertEquals(180L, GlobalSearchScreen.roomSettleMs(false, false));
    }

    private static boolean hungPlate(android.app.Activity a, View view) {
        return view != null
                && view.getElevation() == PremiumUi.dp(a,
                        GlobalSearchScreen.plateHangDp())
                && view.getBackground()
                        instanceof android.graphics.drawable
                                .GradientDrawable;
    }

    /** Render assertions (411): cover/featured/question/
        verdict plates hang lit off the wall, gold once. */
    @Test public void hungPlateRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("cover plate hangs",
                hungPlate(a, a.body.findViewWithTag("search-head-frame")));
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertTrue("featured plate hangs", hungPlate(a,
                a.body.findViewWithTag("search-entry-featured")));
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        assertTrue("question plate hangs", hungPlate(a,
                a.body.findViewWithTag("search-prove-frame")));
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("prove options render", options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("verdict plate hangs", hungPlate(a,
                a.body.findViewWithTag("search-verdict-frame")));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): cover hangs narrow,
        concept index starts whole, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void hungPlateRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("cover plate hangs narrow", hungPlate(a,
                a.body.findViewWithTag("search-head-frame")));
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        cover hangs, gold once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void hungPlateRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        assertTrue("DE cover plate hangs", hungPlate(a,
                a.body.findViewWithTag("search-head-frame")));
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    @Test public void touchWashRules() {
        assertEquals(0x2EB896FF, GlobalSearchScreen.TOUCH_WASH);
        assertEquals(0x2EB896FF, GlobalSearchScreen.touchWashColor());
        assertEquals(0x40B896FF, GlobalSearchScreen.TOUCH_FOCUS_WASH);
        assertEquals(0x40B896FF, GlobalSearchScreen.touchFocusColor());
        assertTrue("wash is violet, never gold",
                GlobalSearchScreen.touchWashColor() != PremiumUi.GOLD
                        && GlobalSearchScreen.touchFocusColor()
                                != PremiumUi.GOLD);
        assertTrue("focus wash stronger than touch wash",
                (GlobalSearchScreen.touchFocusColor() >>> 24)
                        > (GlobalSearchScreen.touchWashColor() >>> 24));
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
        assertEquals(180L, GlobalSearchScreen.roomSettleMs(false, false));
    }

    private static boolean answersHand(View view) {
        return view != null && view.getBackground()
                instanceof android.graphics.drawable.RippleDrawable;
    }

    /** Render assertions (411): Back, writing line and lead
        concept answer the hand on the cover; entry label,
        exits and prove options answer it in results/prove;
        gold once. */
    @Test public void touchWashRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("back answers hand",
                answersHand(a.body.findViewWithTag("search-back")));
        assertTrue("writing line answers hand",
                answersHand(a.body.findViewWithTag("search-field")));
        assertTrue("concept answers hand",
                answersHand(a.body.findViewWithTag("search-concept-row")));
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertTrue("entry answers hand",
                answersHand(a.body.findViewWithTag("search-action-open")));
        assertTrue("exit answers hand", answersHand(
                a.body.findViewWithTag("search-entry-destination")));
        for (View prove : tagged(a, "search-action-prove")) {
            assertTrue("prove exit answers hand", answersHand(prove));
            prove.performClick();
            ShadowLooper.idleMainLooper();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
        }
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("prove options render", options.isEmpty());
        assertTrue("option answers hand", answersHand(options.get(0)));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): Back and concept wash
        narrow, concept index starts whole, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void touchWashRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue("back answers hand narrow",
                answersHand(a.body.findViewWithTag("search-back")));
        assertTrue("concept answers hand narrow",
                answersHand(a.body.findViewWithTag("search-concept-row")));
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        concept wash, gold once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void touchWashRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        assertTrue("DE concept answers hand",
                answersHand(a.body.findViewWithTag("search-concept-row")));
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Whole wall settles (search22): room kinds, change-only
        settle, capped stagger. Pure. */
    @Test public void wholeWallSettleRules() {
        assertEquals(GlobalSearchScreen.ROOM_GUIDED,
                GlobalSearchScreen.roomKind(true, true));
        assertEquals(GlobalSearchScreen.ROOM_GUIDED,
                GlobalSearchScreen.roomKind(true, false));
        assertEquals(GlobalSearchScreen.ROOM_RESULTS,
                GlobalSearchScreen.roomKind(false, false));
        assertEquals(GlobalSearchScreen.ROOM_NOMATCH,
                GlobalSearchScreen.roomKind(false, true));
        assertTrue(GlobalSearchScreen.roomChangeSettles(
                -1, GlobalSearchScreen.ROOM_GUIDED));
        assertTrue(GlobalSearchScreen.roomChangeSettles(
                GlobalSearchScreen.ROOM_GUIDED,
                GlobalSearchScreen.ROOM_RESULTS));
        assertTrue(GlobalSearchScreen.roomChangeSettles(
                GlobalSearchScreen.ROOM_RESULTS,
                GlobalSearchScreen.ROOM_NOMATCH));
        assertFalse("typing refinement never re-settles",
                GlobalSearchScreen.roomChangeSettles(
                        GlobalSearchScreen.ROOM_RESULTS,
                        GlobalSearchScreen.ROOM_RESULTS));
        assertFalse(GlobalSearchScreen.roomChangeSettles(
                GlobalSearchScreen.ROOM_GUIDED,
                GlobalSearchScreen.ROOM_GUIDED));
        assertEquals(0L, GlobalSearchScreen.staggerMs(0));
        assertEquals(0L, GlobalSearchScreen.staggerMs(-2));
        assertEquals(30L, GlobalSearchScreen.staggerMs(1));
        assertEquals(90L, GlobalSearchScreen.staggerMs(3));
        assertEquals(120L, GlobalSearchScreen.staggerMs(4));
        assertEquals("stagger capped", 120L,
                GlobalSearchScreen.staggerMs(40));
        assertEquals(180L, GlobalSearchScreen.roomSettleMs(false, false));
        assertEquals(0L, GlobalSearchScreen.roomSettleMs(true, false));
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
    }

    private static boolean settling(View view) {
        return view != null && view.getAlpha() >= 0.55f
                && (view.getAlpha() < 1f
                        || view.getTranslationY() > 0f);
    }

    private static void motionOn(MainActivity a) {
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .ANIMATOR_DURATION_SCALE, 1f);
        android.provider.Settings.Global.putFloat(
                a.getContentResolver(),
                android.provider.Settings.Global
                        .TRANSITION_ANIMATION_SCALE, 1f);
    }

    /** Render assertions (411): guided->results wall settles
        whole, typing refinement rests at once, prove head +
        options stagger, verdict exits settle, gold once. */
    @Test public void wholeWallSettleRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        motionOn(a);
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        View wall = a.body.findViewWithTag("search-results");
        assertTrue("results wall settles whole", settling(wall));
        field.setText("press");
        assertTrue("typing refinement rests wall",
                wall.getAlpha() == 1f && wall.getTranslationY() == 0f);
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
            ShadowLooper.idleMainLooper();
        }
        assertTrue("prove head settles",
                settling(a.body.findViewWithTag("search-prove-head")));
        List<View> options = tagged(a, "search-prove-option");
        assertFalse("prove options render", options.isEmpty());
        assertTrue("first option staggers in", settling(options.get(0)));
        options.get(0).performClick();
        assertTrue("verdict exits settle",
                settling(a.body.findViewWithTag("search-exit-frame")));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): results wall settles
        narrow, concept index whole, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void wholeWallSettleRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        motionOn(a);
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        assertTrue("results wall settles narrow",
                settling(a.body.findViewWithTag("search-results")));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        guided wall present, gold once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void wholeWallSettleRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        motionOn(a);
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.setText("pressing");
        assertTrue("DE results wall settles",
                settling(a.body.findViewWithTag("search-results")));
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Focus lands where the room lands (search23): landing
        per action, transfer only from a destroyed wall stop,
        revealed options reading-only. Pure. */
    @Test public void focusLandingRules() {
        assertEquals(GlobalSearchScreen.LAND_STAY,
                GlobalSearchScreen.landingFor(
                        GlobalSearchScreen.ACTION_TYPING));
        assertEquals(GlobalSearchScreen.LAND_FIELD,
                GlobalSearchScreen.landingFor(
                        GlobalSearchScreen.ACTION_CONCEPT));
        assertEquals(GlobalSearchScreen.LAND_FIELD,
                GlobalSearchScreen.landingFor(
                        GlobalSearchScreen.ACTION_CLEAR));
        assertEquals(GlobalSearchScreen.LAND_THRESHOLD,
                GlobalSearchScreen.landingFor(
                        GlobalSearchScreen.ACTION_THRESHOLD));
        assertEquals(GlobalSearchScreen.LAND_WALL_HEAD,
                GlobalSearchScreen.landingFor(
                        GlobalSearchScreen.ACTION_RETURN));
        assertEquals(GlobalSearchScreen.LAND_ROOM_HEAD,
                GlobalSearchScreen.landingFor(
                        GlobalSearchScreen.ACTION_ROOM));
        assertEquals(GlobalSearchScreen.LAND_STAY,
                GlobalSearchScreen.landingFor(99));
        assertTrue(GlobalSearchScreen.focusTransfers(true, false));
        assertFalse("typing never moves focus",
                GlobalSearchScreen.focusTransfers(true, true));
        assertFalse(GlobalSearchScreen.focusTransfers(false, false));
        assertFalse(GlobalSearchScreen.focusTransfers(false, true));
        assertFalse("revealed option leaves input order",
                GlobalSearchScreen.optionInputStopAfterReveal());
        assertTrue("revealed option stays a reading stop",
                GlobalSearchScreen.optionReadingStopAfterReveal());
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
    }

    /** Render assertions (411): cover headline is a landing,
        a focused concept lands input focus on the writing
        line, prove question and verdict are landings, a
        revealed option is reading-only, back-to-results
        lands on the wall head, gold once. */
    @Test public void focusLandingRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        View headline = a.body.findViewWithTag("search-headline");
        assertTrue("cover headline landing",
                headline.isScreenReaderFocusable());
        View concept = a.body.findViewWithTag("search-concept-row");
        assertNotNull(concept);
        concept.requestFocus();
        assertTrue("concept holds input focus", concept.isFocused());
        concept.performClick();
        ShadowLooper.idleMainLooper();
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertTrue("concept lands on writing line", field.isFocused());
        assertFalse(field.getText().toString().trim().isEmpty());
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
            ShadowLooper.idleMainLooper();
        }
        View question = a.body.findViewWithTag("search-prove-question");
        assertNotNull("prove question renders", question);
        assertTrue("question landing",
                question.isScreenReaderFocusable());
        List<View> options = tagged(a, "search-prove-option");
        assertFalse(options.isEmpty());
        options.get(0).requestFocus();
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        View verdict = a.body.findViewWithTag("search-verdict");
        assertNotNull(verdict);
        assertTrue("verdict landing", verdict.isScreenReaderFocusable());
        assertTrue("verdict takes input focus from option",
                verdict.isFocused());
        assertFalse("option leaves input order",
                options.get(0).isFocusable());
        assertFalse("option no longer clickable",
                options.get(0).isClickable());
        assertTrue("option stays reading stop",
                options.get(0).isScreenReaderFocusable());
        View back = a.body.findViewWithTag("search-back-results");
        assertNotNull(back);
        back.requestFocus();
        back.performClick();
        ShadowLooper.idleMainLooper();
        View wallHead = a.body.findViewWithTag("search-route-step");
        assertNotNull("results wall head renders", wallHead);
        assertTrue("return lands on wall head", wallHead.isFocused());
        assertTrue("wall head landing",
                wallHead.isScreenReaderFocusable());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): concept index whole, a
        touch concept tap never steals input focus or opens
        the keyboard over the wall, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void focusLandingRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        assertTrue(tagged(a, "search-concept-row").size() >= 3);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.clearFocus();
        View concept = a.body.findViewWithTag("search-concept-row");
        concept.clearFocus();
        concept.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("touch concept never steals input focus",
                field.isFocused());
        assertFalse(field.getText().toString().trim().isEmpty());
        assertTrue("headline landing narrow",
                a.body.findViewWithTag("search-headline")
                        .isScreenReaderFocusable());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole
        and a landing, concept sets the writing line, gold
        once, never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void focusLandingRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        assertTrue("DE headline landing",
                headline.isScreenReaderFocusable());
        a.body.findViewWithTag("search-concept-row").performClick();
        ShadowLooper.idleMainLooper();
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertFalse(field.getText().toString().trim().isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Search room-lands-in-view redesign (search24): focus
        landed (search23) but the sighted wall never scrolled,
        so prove/verdict/concept/return hung off-viewport over
        void. Pins the pure scroll grammar. */
    @Test public void roomInViewRules() {
        assertEquals(GlobalSearchScreen.SCROLL_STAY,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_TYPING));
        assertEquals(GlobalSearchScreen.SCROLL_STAY,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_THRESHOLD));
        assertEquals(GlobalSearchScreen.SCROLL_WALL,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_CONCEPT));
        assertEquals(GlobalSearchScreen.SCROLL_WALL,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_RETURN));
        assertEquals(GlobalSearchScreen.SCROLL_WALL,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_ROOM));
        assertEquals(GlobalSearchScreen.SCROLL_WALL,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_SUBMIT));
        assertEquals(GlobalSearchScreen.SCROLL_TOP,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_CLEAR));
        assertEquals(GlobalSearchScreen.SCROLL_TOP,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_ENTRY));
        assertEquals(GlobalSearchScreen.SCROLL_EXHIBIT,
                GlobalSearchScreen.scrollFor(
                        GlobalSearchScreen.ACTION_VERDICT));
        assertEquals(GlobalSearchScreen.SCROLL_STAY,
                GlobalSearchScreen.scrollFor(99));
        assertEquals(492, GlobalSearchScreen.wallScrollY(500, 8));
        assertEquals(0, GlobalSearchScreen.wallScrollY(4, 8));
        assertEquals(0, GlobalSearchScreen.wallScrollY(0, 8));
        // Verdict already whole: stay. Below fold: smallest
        // move. Taller than room: frame top less air.
        assertEquals(100, GlobalSearchScreen.exhibitScrollY(
                600, 800, 900, 100, 8));
        assertEquals(300, GlobalSearchScreen.exhibitScrollY(
                900, 1200, 900, 0, 8));
        assertEquals(892, GlobalSearchScreen.exhibitScrollY(
                900, 2000, 900, 0, 8));
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
    }

    private static ScrollView scrollOf(MainActivity a) {
        View v = a.body;
        while (v != null && !(v instanceof ScrollView)) {
            v = v.getParent() instanceof View
                    ? (View) v.getParent() : null;
        }
        return (ScrollView) v;
    }

    private static void layoutWall(MainActivity a) {
        ScrollView scroll = scrollOf(a);
        assertNotNull("wall hangs in a ScrollView", scroll);
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        scroll.measure(View.MeasureSpec.makeMeasureSpec(
                        w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(
                        h, View.MeasureSpec.EXACTLY));
        scroll.layout(0, 0, w, h);
    }

    private static int wallLandingY(MainActivity a) {
        View results = a.body.findViewWithTag("search-results");
        int y = 0;
        View v = results;
        while (v != null && !(v.getParent() instanceof ScrollView)) {
            y += v.getTop();
            v = v.getParent() instanceof View
                    ? (View) v.getParent() : null;
        }
        if (v != null) y += v.getTop();
        float density = a.getResources().getDisplayMetrics().density;
        return Math.max(0, y - Math.round(
                GlobalSearchScreen.SCROLL_AIR_DP * density));
    }

    /** Render assertions (411): a deep concept tap lands the
        wall head in view, typing never moves the wall, prove
        lands its room, the verdict frame is revealed whole,
        back-to-results lands the wall head, gold once. */
    @Test public void roomInViewRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        layoutWall(a);
        ScrollView scroll = scrollOf(a);
        int landing = wallLandingY(a);
        assertTrue("wall head below cover", landing > 0);
        scroll.scrollTo(0, landing + 400);
        View concept = a.body.findViewWithTag("search-concept-row");
        assertNotNull(concept);
        concept.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("concept lands wall head in view",
                landing, scroll.getScrollY());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        int beforeTyping = scroll.getScrollY();
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertEquals("typing never moves the wall",
                beforeTyping, scroll.getScrollY());
        layoutWall(a);
        scroll.scrollTo(0, wallLandingY(a) + 400);
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
            ShadowLooper.idleMainLooper();
        }
        assertNotNull("prove question renders",
                a.body.findViewWithTag("search-prove-question"));
        assertEquals("prove lands its room in view",
                wallLandingY(a), scroll.getScrollY());
        List<View> options = tagged(a, "search-prove-option");
        assertFalse(options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        View verdictFrame = a.body.findViewWithTag("search-verdict-frame");
        assertNotNull(verdictFrame);
        layoutWall(a);
        ShadowLooper.idleMainLooper();
        int verdictTop = 0;
        View v = verdictFrame;
        while (v != null && !(v.getParent() instanceof ScrollView)) {
            verdictTop += v.getTop();
            v = v.getParent() instanceof View
                    ? (View) v.getParent() : null;
        }
        if (v != null) verdictTop += v.getTop();
        float density = a.getResources().getDisplayMetrics().density;
        assertEquals("verdict revealed by smallest move",
                GlobalSearchScreen.exhibitScrollY(verdictTop,
                        verdictTop + verdictFrame.getHeight(),
                        scroll.getHeight(), wallLandingY(a),
                        Math.round(GlobalSearchScreen.SCROLL_AIR_DP
                                * density)),
                scroll.getScrollY());
        assertTrue("verdict frame whole in viewport",
                verdictTop + verdictFrame.getHeight()
                        - scroll.getScrollY() <= scroll.getHeight());
        View back = a.body.findViewWithTag("search-back-results");
        assertNotNull(back);
        back.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("return lands wall head in view",
                wallLandingY(a), scroll.getScrollY());
        layoutWall(a);
        scroll.scrollTo(0, wallLandingY(a) + 400);
        View clear = a.body.findViewWithTag("search-clear");
        assertNotNull(clear);
        clear.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("clear lands cover top", 0, scroll.getScrollY());
        assertTrue("clear empties writing line",
                field.getText().toString().trim().isEmpty());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): concept lands the wall
        head in the narrow tall-type room, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void roomInViewRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        layoutWall(a);
        ScrollView scroll = scrollOf(a);
        scroll.scrollTo(0, wallLandingY(a) + 400);
        View concept = a.body.findViewWithTag("search-concept-row");
        assertNotNull(concept);
        concept.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("320XL concept lands wall head",
                wallLandingY(a), scroll.getScrollY());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        concept lands the wall head, gold once, never silent
        English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void roomInViewRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        layoutWall(a);
        ScrollView scroll = scrollOf(a);
        scroll.scrollTo(0, wallLandingY(a) + 400);
        a.body.findViewWithTag("search-concept-row").performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("DE 320 concept lands wall head",
                wallLandingY(a), scroll.getScrollY());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    @Test public void keyboardLeavesRoomRules() {
        assertEquals(GlobalSearchScreen.KEYBOARD_KEEP,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_TYPING));
        assertEquals(GlobalSearchScreen.KEYBOARD_KEEP,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_CONCEPT));
        assertEquals(GlobalSearchScreen.KEYBOARD_KEEP,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_CLEAR));
        assertEquals(GlobalSearchScreen.KEYBOARD_KEEP,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_THRESHOLD));
        assertEquals(GlobalSearchScreen.KEYBOARD_DISMISS,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_ENTRY));
        assertEquals(GlobalSearchScreen.KEYBOARD_DISMISS,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_RETURN));
        assertEquals(GlobalSearchScreen.KEYBOARD_DISMISS,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_ROOM));
        assertEquals(GlobalSearchScreen.KEYBOARD_DISMISS,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_VERDICT));
        assertEquals(GlobalSearchScreen.KEYBOARD_DISMISS,
                GlobalSearchScreen.keyboardFor(
                        GlobalSearchScreen.ACTION_SUBMIT));
        assertEquals(GlobalSearchScreen.KEYBOARD_KEEP,
                GlobalSearchScreen.keyboardFor(99));
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
    }

    /** Render assertions (411): entry and a concept touch never
        force the writing line, typing keeps it, submit and prove
        release it before their room lands, verdict and return
        keep it released, gold once. */
    @Test public void keyboardLeavesRoomRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertNotNull(field);
        assertFalse("entry never forces writing line", field.isFocused());
        View concept = a.body.findViewWithTag("search-concept-row");
        assertNotNull(concept);
        concept.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("concept touch never forces keyboard",
                field.isFocused());
        field.requestFocus();
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertTrue("typing keeps writing line", field.isFocused());
        field.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
        ShadowLooper.idleMainLooper();
        assertFalse("submit releases writing line", field.isFocused());
        layoutWall(a);
        field.requestFocus();
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
            ShadowLooper.idleMainLooper();
        }
        assertNotNull("prove question renders",
                a.body.findViewWithTag("search-prove-question"));
        assertFalse("prove releases writing line", field.isFocused());
        List<View> options = tagged(a, "search-prove-option");
        assertFalse(options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("verdict renders",
                a.body.findViewWithTag("search-verdict-frame"));
        assertFalse("verdict keeps writing line released",
                field.isFocused());
        View back = a.body.findViewWithTag("search-back-results");
        assertNotNull(back);
        back.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("return keeps writing line released",
                field.isFocused());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): concept touch never forces
        the keyboard in the narrow tall-type room, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void keyboardLeavesRoomRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertFalse("320XL entry never forces writing line",
                field.isFocused());
        a.body.findViewWithTag("search-concept-row").performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("320XL concept never forces keyboard",
                field.isFocused());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        concept touch never forces the keyboard, gold once,
        never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void keyboardLeavesRoomRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertFalse("DE entry never forces writing line",
                field.isFocused());
        a.body.findViewWithTag("search-concept-row").performClick();
        ShadowLooper.idleMainLooper();
        assertFalse("DE concept never forces keyboard",
                field.isFocused());
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }

    /** Search26 pure speech grammar: typing settles, deliberate
        taps and room changes speak now, the threshold render
        stays quiet, guided speaks on return only, EN+DE. */
    @Test public void roomSpeaksOnceRules() {
        assertEquals(GlobalSearchScreen.SPEAK_SETTLED,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_TYPING));
        assertEquals(GlobalSearchScreen.SPEAK_QUIET,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_THRESHOLD));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_CONCEPT));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_CLEAR));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_RETURN));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_ROOM));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_VERDICT));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(
                        GlobalSearchScreen.ACTION_SUBMIT));
        assertEquals(GlobalSearchScreen.SPEAK_NOW,
                GlobalSearchScreen.speakFor(99));
        assertEquals(600L, GlobalSearchScreen.ANNOUNCE_SETTLE_MS);
        assertFalse(GlobalSearchScreen.guidedSpeaks(true));
        assertTrue(GlobalSearchScreen.guidedSpeaks(false));
        assertEquals("Guided wall. Guided start \u00b7 4 concepts"
                        + " \u00b7 2 recent",
                GlobalSearchScreen.guidedAnnouncement(4, 2, false));
        assertEquals("Gef\u00fchrte Wand. Gef\u00fchrter Start"
                        + " \u00b7 4 Konzepte \u00b7 2 zuletzt",
                GlobalSearchScreen.guidedAnnouncement(4, 2, true));
        assertEquals(56, GlobalSearchScreen.GOLD_RULE_DP);
    }

    /** Render assertions (411): a rapid typing run lands the
        final wall whole, clear returns the guided wall, a
        concept tap re-hangs results, prove/verdict/return keep
        the room whole, gold once. */
    @Test public void roomSpeaksOnceRenders411() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        assertNotNull(field);
        assertNotNull("guided wall on entry",
                a.body.findViewWithTag("search-concept-row"));
        field.requestFocus();
        field.setText("p");
        field.setText("pr");
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertTrue("typing keeps writing line", field.isFocused());
        assertNotNull("final wall hangs whole",
                a.body.findViewWithTag("search-ledger-summary"));
        View clear = a.body.findViewWithTag("search-clear");
        assertNotNull(clear);
        clear.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("", field.getText().toString());
        assertNotNull("guided wall returns on clear",
                a.body.findViewWithTag("search-concept-row"));
        a.body.findViewWithTag("search-concept-row").performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("concept re-hangs results",
                a.body.findViewWithTag("search-ledger-summary"));
        layoutWall(a);
        for (View prove : tagged(a, "search-action-prove")) {
            prove.performClick();
            if (a.body.findViewWithTag("search-prove-frame") != null) break;
            ShadowLooper.idleMainLooper();
        }
        assertNotNull("prove question renders",
                a.body.findViewWithTag("search-prove-question"));
        List<View> options = tagged(a, "search-prove-option");
        assertFalse(options.isEmpty());
        options.get(0).performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("verdict renders",
                a.body.findViewWithTag("search-verdict-frame"));
        View back = a.body.findViewWithTag("search-back-results");
        assertNotNull(back);
        back.performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("return re-hangs results",
                a.body.findViewWithTag("search-ledger-summary"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (320dp/XL): typing then clear returns
        the guided wall in the narrow tall-type room, gold once. */
    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void roomSpeaksOnceRenders320Xl() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        awaitIndex(a);
        EditText field = (EditText) a.body.findViewWithTag("search-field");
        field.requestFocus();
        field.setText("pressing");
        ShadowLooper.idleMainLooper();
        assertNotNull("320XL results hang",
                a.body.findViewWithTag("search-ledger-summary"));
        a.body.findViewWithTag("search-clear").performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("320XL guided wall returns",
                a.body.findViewWithTag("search-concept-row"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
    }

    /** Render assertions (DE 320dp): German headline whole,
        concept then clear returns the guided wall, gold once,
        never silent English. */
    @Test
    @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void roomSpeaksOnceRendersDe320() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("search");
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 100
                && tagged(a, "search-concept-row").size() < 3; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(100);
        }
        assertTrue("DE 320 concept index settled",
                tagged(a, "search-concept-row").size() >= 3);
        TextView headline = (TextView) a.body
                .findViewWithTag("search-headline");
        assertEquals("Finde es. Beweise es.",
                headline.getText().toString());
        a.body.findViewWithTag("search-concept-row").performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("DE results hang",
                a.body.findViewWithTag("search-ledger-summary"));
        a.body.findViewWithTag("search-clear").performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("DE guided wall returns",
                a.body.findViewWithTag("search-concept-row"));
        assertEquals("gold once", 1, tagged(a, "search-gold-rule").size());
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }
}
