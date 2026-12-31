package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Smoke test for the Profile hub: evidence card, honest empty-store wording, and the six destination cards. Authored, not run. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeProfileTest {
    private static MainActivity profile() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Profile");
        assertEquals("profile", a.page);
        return a;
    }

    @Test public void showsEvidenceCardAndDestinations() {
        MainActivity a = profile();
        assertTrue(HubSmokeSupport.hasText(a.body, "Profile"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Skills"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Evidence by track"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Notebook: 0 saved entries."));
        // Growth & progress is now a section of this page (not its own item), so no route row for it.
        // Test updated to the redesign (19fec325 ProfileHub.java:127-135, "demote, never delete"):
        // Coach K is a principal nav tab, and Cloud Sync + Settings live in "Settings & backup" (settings),
        // whose Cloud Sync button opens the sync page (SettingsScreen "Open Cloud Sync →").
        for (String t : new String[]{"Football Notebook", "Players & Welfare", "Practical portfolio", "Settings & backup"}) {
            HubSmokeSupport.nonNull(t, HubSmokeSupport.descStarting(a.body, t));
        }
        HubSmokeSupport.nonNull("Coach K nav tab", HubSmokeSupport.descStarting(a.getWindow().getDecorView(), "Coach K"));
    }

    @Test public void eachDestinationOpensAndProfileTabReturns() {
        MainActivity a = profile();
        // Updated to the redesign (19fec325 ProfileHub.java:127-135): Coach K / Cloud Sync / Settings are
        // reached as "Settings & backup" (settings) here; Cloud Sync is one tap further, from Settings.
        String[][] routes = {{"Football Notebook", "notebook"}, {"Players & Welfare", "players"},
                {"Practical portfolio", "portfolio"}, {"Settings & backup", "settings"}};
        for (String[] r : routes) {
            assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(r[0], HubSmokeSupport.descStarting(a.body, r[0]))));
            assertEquals(r[1], a.page);
            assertTrue("page rendered nothing: " + r[1], a.body.getChildCount() > 0);
            HubSmokeSupport.tapNav(a, "Profile");
            assertEquals("profile", a.page);
        }
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Settings & backup", HubSmokeSupport.descStarting(a.body, "Settings & backup"))));
        // Settings is an index of pages (16 Dec 2026): Cloud Sync sits under "Your data".
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Your data page", HubSmokeSupport.descStarting(a.body, "Your data"))));
        View sync = HubSmokeSupport.textContaining(a.body, "Open Cloud Sync");
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Cloud Sync button", sync)));
        assertEquals("sync", a.page);
    }

    @Test public void deepRoomsAreExhibitPlatesWithPlaqueRows() {
        // Profile3: every room below Exhibit 02 is a numbered
        // exhibit plate; More is a plaque index, folds are 72dp
        // plaque rows, evidence sits on numbered plaque lines.
        MainActivity a = profile();
        int plates = 0, plaqueActions = 0, evidenceRows = 0;
        float density = a.getResources().getDisplayMetrics().density;
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if ("profile-deep-plate".equals(tag)) plates++;
            if ("profile-plaque-action".equals(tag)) {
                plaqueActions++;
                assertTrue("plaque row below 72dp floor",
                        v.getMinimumHeight() >= Math.round(72 * density) - 1
                                || v instanceof android.widget.Button);
            }
            if ("profile-evidence-row".equals(tag)) evidenceRows++;
        }
        assertTrue("deep plates present: " + plates, plates >= 6);
        assertTrue("plaque actions present: " + plaqueActions, plaqueActions >= 4);
        assertTrue("evidence rows present: " + evidenceRows, evidenceRows >= 6);
        HubSmokeSupport.nonNull("more index", a.body.findViewWithTag("profile-more-index"));
        for (String fold : new String[]{"profile.licence-studios-toggle",
                "profile.evidence-tail-toggle"}) {
            View toggle = HubSmokeSupport.nonNull(fold, a.body.findViewWithTag(fold));
            assertTrue(fold + " below 72dp plaque floor",
                    toggle.getMinimumHeight() >= Math.round(72 * density) - 1);
        }
        // Profile12: evidence is a numbered plaque index under
        // its own plate, not boxed gold chips; three rows,
        // each a spoken door into the six-domains drawer.
        HubSmokeSupport.nonNull("evidence index",
                a.body.findViewWithTag("profile-evidence-index"));
        assertTrue("evidence plate present",
                HubSmokeSupport.hasText(a.body, "The evidence, up close"));
        int evidenceIndexRows = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-evidence-index-row".equals(v.getTag())) {
                evidenceIndexRows++;
                assertTrue("evidence row spoken door",
                        v.getContentDescription() != null
                                && v.getContentDescription().toString()
                                        .endsWith("Open all six domains."));
            }
        }
        assertEquals("three evidence rows", 3, evidenceIndexRows);
        assertTrue("boxed chips gone",
                a.body.findViewWithTag("dashboard-competency-chips") == null);
        // Fold doors are plaque rows with a visible state word and
        // one spoken stop naming the room, not a bare chevron.
        for (String fold : new String[]{"profile.licence-studios-toggle",
                "profile.evidence-tail-toggle"}) {
            View toggle = a.body.findViewWithTag(fold);
            assertTrue(fold + " spoken state",
                    toggle.getContentDescription() != null
                            && toggle.getContentDescription().toString()
                                    .startsWith("Show: "));
            assertTrue(fold + " visible state word",
                    HubSmokeSupport.hasText((android.view.ViewGroup) toggle, "Show"));
        }
        // Profile14: the five drawers are plaque fold doors,
        // not DashboardVisualDrawer accent labels with an
        // English "Show detail" spoken label; content stays
        // closed by default and the six-domains door tap
        // (evidence-index rows) opens it.
        assertTrue("old drawer grammar gone",
                a.body.findViewWithTag("dashboard-visual-drawer") == null);
        int plaqueDrawers = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-plaque-drawer-door".equals(v.getTag())) {
                plaqueDrawers++;
                assertTrue("drawer door below 72dp plaque floor",
                        v.getMinimumHeight()
                                >= Math.round(72 * density) - 1);
                assertTrue("drawer door spoken state",
                        v.getContentDescription() != null
                                && v.getContentDescription().toString()
                                        .startsWith("Show: ")
                                && !v.getContentDescription().toString()
                                        .contains("Show detail"));
            }
        }
        assertEquals("five plaque drawers", 5, plaqueDrawers);
        // Profile15: evidence-by-track disclosures are plaque
        // fold doors (own tag, five drawers stay five), each
        // >=72dp with a spoken Show state and no old
        // disclosure chrome; first door opens its record.
        int disclosureDoors = 0;
        View firstDisclosure = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-plaque-disclosure-door".equals(v.getTag())) {
                disclosureDoors++;
                if (firstDisclosure == null) firstDisclosure = v;
                assertTrue("disclosure door below 72dp floor",
                        v.getMinimumHeight()
                                >= Math.round(72 * density) - 1);
                assertTrue("disclosure door spoken state",
                        v.getContentDescription() != null
                                && v.getContentDescription().toString()
                                        .startsWith("Show: ")
                                && !v.getContentDescription().toString()
                                        .contains("Show detail"));
            }
        }
        assertTrue("plaque disclosure doors present: "
                + disclosureDoors, disclosureDoors >= 6);
        View disclosureRoot = HubSmokeSupport.nonNull(
                "plaque disclosure",
                a.body.findViewWithTag("profile-plaque-disclosure"));
        View disclosureBody = disclosureRoot.findViewWithTag(
                "dashboard-drawer-content");
        HubSmokeSupport.nonNull("disclosure body", disclosureBody);
        assertEquals("disclosure closed by default",
                View.GONE, disclosureBody.getVisibility());
        firstDisclosure.performClick();
        assertEquals("disclosure door opens record",
                View.VISIBLE, disclosureBody.getVisibility());
        View sixDomains = HubSmokeSupport.nonNull("six domains",
                a.body.findViewWithTag("dashboard-competency-drawer"));
        View sixContent = sixDomains.findViewWithTag(
                "dashboard-drawer-content");
        HubSmokeSupport.nonNull("six domains content", sixContent);
        assertEquals("drawer closed by default",
                View.GONE, sixContent.getVisibility());
        View sixDoor = sixDomains.findViewWithTag(
                "profile-plaque-drawer-door");
        HubSmokeSupport.nonNull("six domains door", sixDoor);
        sixDoor.performClick();
        assertEquals("evidence-index tap opens drawer",
                View.VISIBLE, sixContent.getVisibility());
        // Licence rows exist inside the fold, gold-free grammar
        // is asserted in ProfileDeepExhibitTest (pure).
        HubSmokeSupport.nonNull("licence row",
                a.body.findViewWithTag("profile-licence-row"));
    }

    @Test public void invitationCtaUsesPrimaryAnatomyAndTrimmedCopy() {
        MainActivity a = profile();
        // Empty-store invitation: trimmed copy, one primary CTA pill
        // with trailing disc (compound drawable) at 56dp floor.
        assertTrue(HubSmokeSupport.hasText(a.body, "One quiz. First skill."));
        View go = HubSmokeSupport.textContaining(a.body, "Start lesson");
        HubSmokeSupport.nonNull("Start lesson CTA", go);
        TextView cta = (TextView) go;
        assertTrue("trailing disc missing", cta.getCompoundDrawables()[2] != null);
        int floor = Math.round(56 * a.getResources().getDisplayMetrics().density);
        assertTrue("CTA below 56dp primary floor", cta.getMinimumHeight() >= floor);
    }

    @Test public void belowHeroBandIsVioletAndRoutesStay() {
        MainActivity a = profile();
        // UI lane 2: hero violet continues full-bleed under the rail,
        // honesty line and next step; the paper remainder and the
        // settings/notebook routes are untouched.
        View honest = HubSmokeSupport.nonNull("honesty line",
                HubSmokeSupport.textContaining(a.body, "Judged evidence only. Opening counts for nothing."));
        View band = (View) honest.getParent();
        assertEquals(PaperSkin.KEEP, band.getTag());
        assertTrue(band.getBackground() instanceof ColorDrawable);
        assertEquals(TrequoWorld.PROFILE.bg, ((ColorDrawable) band.getBackground()).getColor());
        // Band is body child 1, directly under the hero, so it stays
        // full width in the wide two-column reflow.
        assertEquals(band, a.body.getChildAt(1));
        assertEquals(4, ((ViewGroup) band).getChildCount()); // train31 redesign: duplicate below-hero CTA deleted, plaque next-step in room
        // Trimmed destination captions, same titles/routes.
        HubSmokeSupport.nonNull("notebook caption",
                HubSmokeSupport.descStarting(a.body, "Football Notebook. Notes and lesson solutions"));
        HubSmokeSupport.nonNull("settings caption",
                HubSmokeSupport.descStarting(a.body, "Settings & backup. Backup, settings and Cloud Sync"));
        // Dock clearance: reserved dock band (ui-redesign-a) ends the
        // scroll viewport above the pill, so 28dp reading air only.
        View clearance = a.body.findViewWithTag("profile-dock-clearance");
        HubSmokeSupport.nonNull("dock clearance", clearance);
        int expected = Math.round(28 * a.getResources().getDisplayMetrics().density);
        assertEquals(expected, clearance.getLayoutParams().height);
    }

    @Test public void playersRoomDoorsAndRecordLinesRender() {
        // Profile6 render assertions: Players sub-room doors
        // render in the room language (EN here), the evidence
        // record lines sit on numbered plaque rows, and the
        // notebook line is the pure-helper EN line.
        MainActivity a = profile();
        HubSmokeSupport.nonNull("evidence lines",
                a.body.findViewWithTag("profile-evidence-lines"));
        // Profile7: week plan + attributes are numbered rows
        // with model lines rebuilt in the room language (EN
        // here, byte-identical to the model lines).
        assertTrue(HubSmokeSupport.hasText(a.body,
                "No completed sessions in the last 7 days."));
        assertTrue(HubSmokeSupport.hasText(a.body,
                "Attacking \u00B7 Unrated \u00B7 from Decision Trainer, in-possession principles"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Notebook: 0 saved entries."));
        // Profile8: competency overview row renders the model
        // line in the room language (EN byte-identical here,
        // empty store); Skills index domain names resolve
        // through the same pure table (DE pinned in
        // ProfileDeepExhibitTest).
        assertTrue(HubSmokeSupport.hasText(a.body,
                "Nothing recorded yet. A finished quiz, a decision attempt, an assessed practice task or a logged match creates evidence."));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("players",
                HubSmokeSupport.descStarting(a.body, "Players & Welfare"))));
        assertEquals("players", a.page);
        assertTrue(HubSmokeSupport.hasText(a.body, "My team"));
        // Profile7: Players opens as an exhibit plate with a
        // plaque back door, not old button + title chrome.
        HubSmokeSupport.nonNull("players plate",
                a.body.findViewWithTag("profile-deep-plate"));
        HubSmokeSupport.nonNull("players back plaque",
                HubSmokeSupport.descStarting(a.body, "\u2190 Profile"));
        for (String door : new String[]{"Squad", "Tactics", "Season", "Decisions"}) {
            assertTrue("door " + door, HubSmokeSupport.hasText(a.body, door));
        }
        // No goal rows on an empty store; the goals plate still
        // renders its invitation instead of a dead end.
        HubSmokeSupport.tapNav(a, "Profile");
        assertEquals("profile", a.page);
        assertTrue(HubSmokeSupport.hasText(a.body, "Your current goals"));
    }

    @Test public void notebookRoomIsExhibitWithPlaqueDoors() {
        // Profile9 render assertion: Notebook opens as numbered
        // plates with plaque doors, not boxed buttons + title.
        MainActivity a = profile();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(
                "notebook", HubSmokeSupport.descStarting(
                        a.body, "Football Notebook"))));
        assertEquals("notebook", a.page);
        assertTrue(HubSmokeSupport.hasText(a.body,
                "Football Notebook"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Entries"));
        int plates = 0, doors = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if ("profile-notebook-plate".equals(tag)) plates++;
            if ("profile-notebook-plaque-action".equals(tag)) doors++;
        }
        assertTrue("notebook plates: " + plates, plates >= 2);
        assertTrue("notebook plaque doors: " + doors, doors >= 2);
        int plaqueEmpties = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-notebook-plaque-empty".equals(v.getTag())) {
                plaqueEmpties++;
            }
        }
        assertTrue("notebook plaque empties: " + plaqueEmpties,
                plaqueEmpties >= 1);
        HubSmokeSupport.nonNull("new-note fold door",
                a.body.findViewWithTag(
                        "profile-notebook-new-toggle"));
        // No caps entry labels in the room grammar.
        assertTrue(!HubSmokeSupport.hasText(a.body,
                "COACHING NOTE"));
        assertTrue(!HubSmokeSupport.hasText(a.body,
                "LESSON RESPONSE"));
    }

    @Test public void syncRoomIsExhibitWithPlaqueDoors() {
        // Profile10 render assertion: Cloud Sync opens as
        // numbered plates with plaque doors, not boxed buttons
        // + plain title.
        MainActivity a = profile();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(
                "Settings & backup", HubSmokeSupport.descStarting(
                        a.body, "Settings & backup"))));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(
                "Your data page", HubSmokeSupport.descStarting(
                        a.body, "Your data"))));
        View sync = HubSmokeSupport.textContaining(
                a.body, "Open Cloud Sync");
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(
                "Cloud Sync button", sync)));
        assertEquals("sync", a.page);
        assertTrue(HubSmokeSupport.hasText(a.body, "Cloud Sync"));
        assertTrue(HubSmokeSupport.hasText(
                a.body, "Your connection"));
        assertTrue(HubSmokeSupport.hasText(
                a.body, "Move your data"));
        int plates = 0, doors = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if ("profile-sync-plate".equals(tag)) plates++;
            if ("profile-sync-plaque-action".equals(tag)) doors++;
        }
        assertTrue("sync plates: " + plates, plates >= 3);
        assertTrue("sync plaque doors: " + doors, doors >= 4);
        int plaqueLines = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-sync-plaque-line".equals(v.getTag())) {
                plaqueLines++;
            }
        }
        assertTrue("sync plaque lines: " + plaqueLines,
                plaqueLines >= 2);
        HubSmokeSupport.nonNull("requirements fold door",
                a.body.findViewWithTag(
                        "profile-sync-fold-toggle"));
    }

    @Test public void trackIndexIsPlaqueRowsNotGoldBarChart() {
        // Profile11 render assertion: track record opens as a
        // numbered plate + plaque rows; no chart legend, no
        // English-only bar caption in the room.
        MainActivity a = profile();
        assertTrue(HubSmokeSupport.hasText(a.body,
                "The record by track"));
        int rows = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-track-index-row".equals(v.getTag())) rows++;
        }
        assertTrue("track index rows: " + rows, rows >= 1);
        HubSmokeSupport.nonNull("track index",
                a.body.findViewWithTag("profile-track-index"));
        assertTrue(!HubSmokeSupport.hasText(a.body,
                "Upper bar: lessons with a finished quiz"));
        assertTrue(!HubSmokeSupport.hasText(a.body,
                "Lower bar: proficient or higher"));
    }

    @Test public void roomsIsolatedAndResiduesPlaque() {
        // Profile16: no whole-family error card, footnotes are
        // plaque notes, record fields sit under serif plaque
        // labels with a spoken label, Players doors are plaque
        // rows (no slimEntry accent/gold grammar).
        MainActivity a = profile();
        assertTrue("no error card",
                !HubSmokeSupport.hasText(a.body,
                        "This page could not open"));
        int notes = 0, edits = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-plaque-note".equals(v.getTag())) notes++;
            if ("profile-plaque-edit".equals(v.getTag())) {
                edits++;
                boolean spoken = false;
                for (View inner : HubSmokeSupport.all(
                        (android.view.ViewGroup) v)) {
                    if (inner instanceof android.widget.EditText
                            && inner.getContentDescription() != null
                            && inner.getContentDescription()
                                    .length() > 0) spoken = true;
                }
                assertTrue("plaque edit spoken label", spoken);
            }
        }
        assertTrue("plaque notes: " + notes, notes >= 3);
        assertTrue("plaque edits: " + edits, edits >= 4);
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(
                "Players & Welfare", HubSmokeSupport.descStarting(
                        a.body, "Players & Welfare"))));
        assertEquals("players", a.page);
        HubSmokeSupport.nonNull("players doors",
                a.body.findViewWithTag("profile-players-doors"));
        int doors = 0;
        float density = a.getResources().getDisplayMetrics().density;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-plaque-action".equals(v.getTag())) {
                doors++;
                assertTrue("players door below 72dp floor",
                        v.getMinimumHeight()
                                >= Math.round(72 * density) - 1
                                || v instanceof android.widget.Button);
            }
        }
        assertTrue("players plaque doors: " + doors, doors >= 5);
        for (String t : new String[]{"Squad", "Tactics",
                "Season", "Decisions"}) {
            HubSmokeSupport.nonNull(t,
                    HubSmokeSupport.descStarting(a.body, t));
        }
    }

    @Test public void emptyRoomsAndCaptionsArePlaque() {
        // Profile17 render assertion: empty proof/practice
        // rooms are plaque empties (serif title + plaque door,
        // no GuidedUx card), captions/status are plaque lines,
        // licence rows are one spoken stop each.
        MainActivity a = profile();
        int empties = 0, captions = 0, statuses = 0;
        int licenceSpoken = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if ("profile-plaque-empty".equals(tag)) empties++;
            if ("profile-plaque-caption".equals(tag)) captions++;
            if ("profile-plaque-status".equals(tag)) statuses++;
            if ("profile-licence-row".equals(tag)
                    && v.getContentDescription() != null
                    && v.getContentDescription().length() > 0) {
                licenceSpoken++;
            }
        }
        assertTrue("plaque empties: " + empties, empties >= 1);
        assertTrue("plaque captions: " + captions, captions >= 4);
        assertTrue("plaque statuses: " + statuses, statuses >= 1);
        assertTrue("licence spoken rows: " + licenceSpoken,
                licenceSpoken >= 4);
    }

    @Test public void firstRoomReadsWholeNoTruncationNoCaption() {
        // Profile19: plates/honesty are italic plaque lines,
        // plaque + index values wrap whole (no maxLines /
        // ellipsize / single-line cap), seam is a hairline.
        MainActivity a = profile();
        for (String tag : new String[]{"profile-kicker",
                "profile-exhibit-plate", "profile-skills-plate",
                "profile-honesty-line", "profile-paper-seam",
                "profile-next-step"}) {
            HubSmokeSupport.nonNull(tag, a.body.findViewWithTag(tag));
        }
        int values = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("profile-index-value".equals(v.getTag())) {
                values++;
                TextView t = (TextView) v;
                assertTrue("index value ellipsised",
                        t.getEllipsize() == null);
                assertTrue("index value single-line",
                        t.getMaxLines() > 1);
            }
            if ("profile-next-step".equals(v.getTag())) {
                TextView t = (TextView) v;
                assertTrue("plaque ellipsised",
                        t.getEllipsize() == null);
                assertTrue("plaque capped",
                        t.getMaxLines() > 2);
            }
        }
        assertTrue("index values present: " + values, values >= 1);
    }

    @Test public void profile20ArtworkHangsNeverVoid() {
        // Photograph or painting, the frame always hangs a
        // work: tag present, scenery for TalkBack (plate is
        // the first stop), in the room.
        MainActivity a = profile();
        View art = a.body.findViewWithTag("profile-artwork");
        HubSmokeSupport.nonNull("profile-artwork", art);
        assertTrue("artwork is a TalkBack stop",
                art.getImportantForAccessibility()
                        == View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        HubSmokeSupport.nonNull("profile-room",
                a.body.findViewWithTag("profile-room"));
    }
}
