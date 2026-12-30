package com.pitchcraft.coach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Lesson whole-family exhibit redesign pin (2026-12-30): framed
 * opener artwork, framed stage, scene rail and log plaque on the
 * real lesson screen; Enter keeps its label/handler at the 56dp
 * exhibit CTA floor with the gold slab deleted (hairline row).
 * Structure only; after-frames are judged same train it lands.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class LessonExhibitRedesignTest {
    private static View tagged(View root, String tag) {
        for (View v : HubSmokeSupport.all(root)) {
            if (tag.equals(v.getTag())) return v;
        }
        return null;
    }

    @Test public void lessonEntryIsOneExhibitRoom() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        assertNotNull("opener", tagged(a.body, "immersive.scene-opener"));
        assertNotNull("framed opener artwork",
                tagged(a.body, "lesson-opener-frame"));
        assertNotNull("framed stage artwork",
                tagged(a.body, "lesson-stage-frame"));
        assertNotNull("scene rail", tagged(a.body, "lesson-scene-rail"));
        assertNotNull("log plaque row", tagged(a.body, "scene.log"));
        TextView enter = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof TextView
                    && "Enter the scene".contentEquals(
                            ((TextView) v).getText())) {
                enter = (TextView) v;
            }
        }
        assertNotNull("Enter the scene kept", enter);
        assertTrue("exhibit CTA 56dp floor",
                enter.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertTrue("Enter stays clickable", enter.isClickable());
    }

    @Test public void quizIsFramedDuotonePlaque() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13", 3);
        ShadowLooper.idleMainLooper();
        assertNotNull("framed quiz artwork",
                tagged(a.body, "quiz-photo-frame"));
        View band = tagged(a.body, "quiz-photo-band");
        assertNotNull("quiz photo band kept", band);
        assertTrue("quiz photo duotone-graded, no raw colour strip",
                band instanceof ImageView
                        && ((ImageView) band).getColorFilter() != null);
        assertNotNull("serif question plaque",
                tagged(a.body, "quiz-question-plaque"));
    }

    @Test public void unavailableIsSquarePlaqueHairlineCta() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("lesson3-missing");
        ShadowLooper.idleMainLooper();
        assertNotNull("unavailable plaque",
                tagged(a.body, "lesson-unavailable-poster"));
        View back = tagged(a.body, "lesson-unavailable-back");
        assertNotNull("back to tracks kept", back);
        assertTrue("back stays clickable", back.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                back.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertTrue("back label kept", back instanceof TextView
                && "Back to tracks".contentEquals(
                        ((TextView) back).getText()));
    }

    @Test public void quizResultIsExhibitVerdictPlaque() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13", 4);
        ShadowLooper.idleMainLooper();
        assertNotNull("serif score headline",
                tagged(a.body, "quiz-result-score"));
        assertNotNull("mastery in words",
                tagged(a.body, "quiz-result-mastery"));
        assertNotNull("verdict fact plaque",
                tagged(a.body, "quiz-result-verdict"));
        assertNotNull("honesty plaque",
                tagged(a.body, "quiz-result-honesty"));
        View transfer = tagged(a.body, "quiz-result-transfer");
        assertNotNull("transfer way-on kept", transfer);
        assertTrue("transfer stays clickable", transfer.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                transfer.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertNotNull("return way-on kept",
                tagged(a.body, "quiz-result-return"));
        boolean knowledge = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof TextView && ((TextView) v).getText() != null
                    && ((TextView) v).getText().toString()
                            .startsWith("Knowledge:")) {
                knowledge = true;
            }
        }
        assertTrue("knowledge fact kept in words", knowledge);
    }

    @Test public void decideStepIsExhibitRoom() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13", 1);
        ShadowLooper.idleMainLooper();
        assertNotNull("serif decide headline",
                tagged(a.body, "lesson-decide-headline"));
        assertNotNull("illustrative-positions note plaque",
                tagged(a.body, "lesson-decide-note"));
        View save = tagged(a.body, "lesson-decide-save");
        assertNotNull("save way-on in words", save);
        assertTrue("save stays clickable", save.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                save.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertTrue("save label kept in words", save instanceof TextView
                && "Save and see critique".contentEquals(
                        ((TextView) save).getText()));
        assertNotNull("Coach K ask kept as hairline row",
                tagged(a.body, "lesson-decide-coachk"));
    }

    @Test public void applyStepIsExhibitRoomWithPracticeIndex() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13", 2);
        ShadowLooper.idleMainLooper();
        assertNotNull("serif apply headline",
                tagged(a.body, "lesson-apply-headline"));
        assertNotNull("practical task plaque",
                tagged(a.body, "lesson-apply-task"));
        assertNotNull("practice index plaque",
                tagged(a.body, "lesson-practice-index"));
        for (String route : new String[]{"boardpro", "matchlab",
                "session", "model"}) {
            View row = tagged(a.body, "lesson-practice-" + route);
            assertNotNull("practice route " + route, row);
            assertTrue("practice route clickable " + route,
                    row.isClickable());
            assertTrue("practice row 56dp floor " + route,
                    row.getMinimumHeight() >= PremiumUi.dp(a, 56));
        }
        View assess = tagged(a.body, "lesson-apply-assessment");
        assertNotNull("assessment way-on in words", assess);
        assertTrue("assessment stays clickable", assess.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                assess.getMinimumHeight() >= PremiumUi.dp(a, 56));
    }

    @Test public void transferCheckIsExhibitRoom() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("l1-2");
        ShadowLooper.idleMainLooper();
        a.learn.openTransferCheck("");
        ShadowLooper.idleMainLooper();
        assertNotNull("serif transfer headline",
                tagged(a.body, "lesson-transfer-headline"));
        assertNotNull("match plaque",
                tagged(a.body, "lesson-transfer-match"));
        assertNotNull("question plaque",
                tagged(a.body, "lesson-transfer-question"));
        assertNotNull("option index plaque",
                tagged(a.body, "lesson-transfer-options"));
        int optionRows = 0;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v.getTag() instanceof String
                    && ((String) v.getTag()).startsWith(
                            "lesson-transfer-option-")) {
                optionRows++;
                assertTrue("option row clickable", v.isClickable());
                assertTrue("option row 56dp floor",
                        v.getMinimumHeight() >= PremiumUi.dp(a, 56));
            }
        }
        assertTrue("at least two options in words", optionRows >= 2);
        for (String field : new String[]{"cue", "cost", "change",
                "response"}) {
            assertNotNull("reasoning field " + field,
                    tagged(a.body, "lesson-transfer-field-" + field));
        }
        View submit = tagged(a.body, "lesson-transfer-submit");
        assertNotNull("submit way-on in words", submit);
        assertTrue("submit stays clickable", submit.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                submit.getMinimumHeight() >= PremiumUi.dp(a, 56));
    }

    @Test public void spreadIsExhibitRoomAllModes() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        a.learn.openSpread();
        ShadowLooper.idleMainLooper();
        assertNotNull("serif spread headline",
                tagged(a.body, "lesson-spread-headline"));
        assertNotNull("mode index plaque",
                tagged(a.body, "lesson-spread-modes"));
        for (int i = 0; i < 3; i++) {
            View row = tagged(a.body, "lesson-spread-mode-" + i);
            assertNotNull("mode row " + i, row);
            assertTrue("mode row clickable " + i, row.isClickable());
            assertTrue("mode row 56dp floor " + i,
                    row.getMinimumHeight() >= PremiumUi.dp(a, 56));
        }
        tagged(a.body, "lesson-spread-mode-1").performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("do headline",
                tagged(a.body, "lesson-spread-do-headline"));
        View practice = tagged(a.body, "lesson-spread-practice");
        assertNotNull("practice way-on in words", practice);
        assertTrue("practice stays clickable", practice.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                practice.getMinimumHeight() >= PremiumUi.dp(a, 56));
        tagged(a.body, "lesson-spread-mode-2").performClick();
        ShadowLooper.idleMainLooper();
        assertNotNull("check headline",
                tagged(a.body, "lesson-spread-check-headline"));
        assertNotNull("assessment score plaque",
                tagged(a.body, "lesson-spread-assessment-score"));
        View retake = tagged(a.body, "lesson-spread-retake");
        assertNotNull("retake way-on in words", retake);
        assertTrue("retake stays clickable", retake.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                retake.getMinimumHeight() >= PremiumUi.dp(a, 56));
    }

    @Test public void transferAssessmentWritingIsPlaque() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        a.learn.renderTransferAssessment();
        ShadowLooper.idleMainLooper();
        assertNotNull("writing plaque",
                tagged(a.body, "lesson-transfer-response-plaque"));
        assertNotNull("response field kept",
                tagged(a.body, "lesson-transfer-response"));
        View coachk = tagged(a.body, "lesson-transfer-coachk");
        assertNotNull("Coach K way-on in words", coachk);
        assertTrue("Coach K stays clickable", coachk.isClickable());
        assertTrue("exhibit CTA 56dp floor",
                coachk.getMinimumHeight() >= PremiumUi.dp(a, 56));
    }

    @Test public void sceneReadingRoomIsExhibit() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        assertNotNull("step index in words",
                tagged(a.body, "lesson-step-index"));
        assertNotNull("serif scene headline",
                tagged(a.body, "lesson-scene-headline"));
        View next = tagged(a.body, "lesson-scene-next");
        assertNotNull("scene way-on in words", next);
        assertTrue("scene way-on clickable", next.isClickable());
        assertTrue("scene way-on 56dp floor",
                next.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertTrue("scene way-on label kept in words",
                next instanceof TextView
                        && ((TextView) next).getText().toString()
                                .contains("scene")
                        || next instanceof TextView
                        && ((TextView) next).getText().toString()
                                .contains("decision"));
        a.learn.renderTransferAssessment();
        ShadowLooper.idleMainLooper();
        View back = tagged(a.body, "lesson-back");
        assertNotNull("back in words", back);
        assertTrue("back clickable", back.isClickable());
        assertTrue("back 56dp floor",
                back.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertTrue("back label kept in words", back instanceof TextView
                && ((TextView) back).getText().toString()
                        .contains("Assessment result"));
    }

    @Test public void openingAndWayfindingAreExhibit() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13", 1);
        ShadowLooper.idleMainLooper();
        assertNotNull("framed opening artwork",
                tagged(a.body, "lesson.reader-hero"));
        View artwork = tagged(a.body, "lesson-opening-artwork");
        assertNotNull("opening artwork kept", artwork);
        assertTrue("opening artwork duotone-graded",
                artwork instanceof ImageView
                        && ((ImageView) artwork).getColorFilter() != null);
        View headline = tagged(a.body, "lesson-opening-headline");
        assertNotNull("serif lesson title under the frame", headline);
        assertTrue("lesson title kept in words",
                headline instanceof TextView
                        && ((TextView) headline).getText().length() > 0);
        assertNotNull("opening caption in words",
                tagged(a.body, "lesson-opening-caption"));
        assertNotNull("journey index plaque",
                tagged(a.body, "learn.journey-strip"));
        for (int i = 0; i < 4; i++) {
            View stop = tagged(a.body, "learn.journey-stop-" + i);
            assertNotNull("journey stop " + i + " in words", stop);
            assertTrue("journey stop " + i + " 56dp floor",
                    stop.getMinimumHeight() >= PremiumUi.dp(a, 56));
            assertTrue("journey stop " + i + " named for TalkBack",
                    stop.getContentDescription() != null
                            && stop.getContentDescription().length() > 0);
        }
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        View railCell = tagged(a.body, "scene-rail-1");
        assertNotNull("scene rail cell kept", railCell);
        assertTrue("scene rail cell clickable", railCell.isClickable());
        assertTrue("scene rail TalkBack names the scene in words",
                railCell.getContentDescription() != null
                        && (railCell.getContentDescription().toString()
                                .startsWith("Scene 1")
                            || railCell.getContentDescription().toString()
                                .startsWith("Szene 1")));
    }

    @Test public void instrumentSurfaceIsExhibitIndexInWords() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        assertNotNull("transport index plaque",
                tagged(a.body, "lesson-transport-index"));
        String[] cells = {"lesson-transport-start", "lesson-transport-play",
                "lesson-transport-replay", "lesson-transport-end",
                "lesson-transport-speed"};
        for (String tag : cells) {
            View cell = tagged(a.body, tag);
            assertNotNull(tag + " cell kept", cell);
            assertTrue(tag + " clickable", cell.isClickable());
            assertTrue(tag + " 64dp floor",
                    cell.getMinimumHeight() >= PremiumUi.dp(a, 64));
            assertTrue(tag + " named in words for TalkBack",
                    cell.getContentDescription() != null
                            && cell.getContentDescription().length() > 0);
            View label = tagged(a.body, tag + "-label");
            assertNotNull(tag + " word label", label);
            assertTrue(tag + " label in words, never icon-only",
                    label instanceof TextView
                            && ((TextView) label).getText().length() > 0);
        }
        View log = tagged(a.body, "scene.log");
        assertNotNull("log plaque kept", log);
        assertTrue("log plaque 64dp floor",
                log.getMinimumHeight() >= PremiumUi.dp(a, 64));
        assertNotNull("log caption names the scene in words",
                tagged(a.body, "scene.log.caption"));
        View term = tagged(a.body, "lesson-glossary-term");
        if (term != null) {
            term.performClick();
            ShadowLooper.idleMainLooper();
            assertTrue("glossary term selected", term.isSelected());
            assertTrue("selected state named in words",
                    term.getContentDescription() != null
                            && (term.getContentDescription().toString()
                                    .contains("selected")
                                || term.getContentDescription().toString()
                                    .contains("ausgew")));
        }
    }

    @Test public void decisionSurfaceIsCreamInWordsGoldOnce() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson("f-13");
        ShadowLooper.idleMainLooper();
        String[] cells = {"lesson-surface-back", "lesson-surface-play",
                "lesson-surface-replay", "lesson-surface-step",
                "lesson-surface-next"};
        for (String tag : cells) {
            View cell = tagged(a.body, tag);
            if (cell == null) continue;
            assertTrue(tag + " named in words, never glyph-only",
                    cell instanceof TextView
                            && ((TextView) cell).getText().length() > 1);
            assertTrue(tag + " 64dp floor",
                    cell.getMinimumHeight() >= PremiumUi.dp(a, 64));
            assertTrue(tag + " TalkBack name in words",
                    cell.getContentDescription() != null
                            && cell.getContentDescription().length() > 1);
        }
    }
}
