package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;
import java.util.Locale;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/**
 * Connected journey: the lesson scene must carry the same full-bleed photographic opener as the Reader,
 * offer one visible step into the active coaching decision, and let story mode hand off to practice.
 * JVM/Robolectric structure checks only; no pixel or device claim.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class ImmersiveJourneyTest {
    private static final String LESSON = "f-13";

    private static View tagged(View root, String tag) {
        for (View v : HubSmokeSupport.all(root)) if (tag.equals(v.getTag())) return v;
        return null;
    }

    private static MainActivity lessonScreen() {
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson(LESSON);
        ShadowLooper.idleMainLooper();
        assertEquals("lesson", a.page);
        assertEquals(0, a.lessonStep);
        return a;
    }

    private static StoryModeActivity story() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(),
                StoryModeActivity.class).putExtra(StoryModeActivity.EXTRA_LESSON, LESSON);
        return Robolectric.buildActivity(StoryModeActivity.class, i).create().start().resume().visible().get();
    }

    private static TextView withText(View root, String text) {
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return (TextView) v;
        }
        return null;
    }

    @Test public void lessonSceneOpensWithSharedPhotoAndRealAuthoredQuestion() {
        MainActivity a = lessonScreen();
        View opener = tagged(a.body, "immersive.scene-opener");
        assertNotNull("lesson scene must open with the shared immersive opener", opener);

        boolean photo = false;
        for (View v : HubSmokeSupport.all(opener)) {
            if (v instanceof ImageView && ((ImageView) v).getDrawable() != null) photo = true;
        }
        assertTrue("opener must use the track photograph", photo);

        JSONObject lesson = a.curriculum.lesson(LESSON);
        // f-13 is DE-primary with a curated EN overlay (train 10): the default-EN
        // opener must show the curated English title/question, not the DE source.
        JSONObject overlay = TranslationAssets.load(a, "translations/djugend.json")
                .optJSONObject("lessons").optJSONObject(LESSON).optJSONObject("en");
        assertTrue("opener title must be the authored lesson title",
                HubSmokeSupport.hasText(opener, overlay.optString("title")));
        String kicker = lesson.optString("track").toUpperCase(Locale.ROOT);
        assertTrue("opener kicker must be the real track name, got: " + kicker,
                HubSmokeSupport.hasText(opener, kicker));
        String question = overlay.optJSONArray("quiz").optJSONObject(0).optString("q");
        assertTrue("opener question must be the lesson's own first assessment prompt",
                HubSmokeSupport.hasText(opener, question));
        assertNotNull("exactly one primary action", withText(opener, "Enter the scene"));
    }

    @Test public void practiceBridgeSitsAboveSourceNotesAndEntersTheCoachingDecision() {
        MainActivity a = lessonScreen();
        // fix162 P1-06: duplicate bridge card merged into one verb primary.
        View bridge = tagged(a.body, "lesson-continue");
        assertNotNull("one visible primary from the scene into the active step", bridge);
        assertEquals(View.VISIBLE, bridge.getVisibility());
        assertTrue("primary carries a verb, not arrows only",
                HubSmokeSupport.hasText(bridge, "move")
                        || HubSmokeSupport.hasText(bridge, "Zug"));

        List<View> children = HubSmokeSupport.all(a.body);
        int bridgeIndex = children.indexOf(bridge);
        int sourceIndex = -1;
        for (int i = 0; i < children.size(); i++) {
            if (children.get(i) instanceof TextView
                    && ((TextView) children.get(i)).getText().toString().contains("Source notes")) {
                sourceIndex = i;
                break;
            }
        }
        assertTrue("bridge must appear before the source/process meta block",
                sourceIndex < 0 || bridgeIndex < sourceIndex);

        assertTrue("situation caption survives above the primary",
                HubSmokeSupport.hasText(a.body, a.curriculum.lesson(LESSON).optJSONObject("situationScene").optString("cap")));

        assertTrue(HubSmokeSupport.tap(bridge));
        ShadowLooper.idleMainLooper();
        assertEquals("bridge must land on the coaching decision step, not skip it", 1, a.lessonStep);
        // Default English + quiet sentence-case label (ui-redesign-d):
        // the German tracked-caps pin died with the language switch.
        assertTrue(HubSmokeSupport.hasText(a.body, "Coaching scenario"));
        assertNotNull(HubSmokeSupport.editWithHint(a.body, "Write your diagnosis"));
    }

    @Test public void storyCarriesRealTrackIdentityAndHandsOffToPractice() throws Exception {
        StoryModeActivity a = story();
        View identity = tagged(a.getWindow().getDecorView(), "immersive.story-identity");
        assertNotNull("story mode must keep the track identity visible", identity);
        JSONObject lesson = new CurriculumRepository(a).lesson(LESSON);
        assertTrue(HubSmokeSupport.hasText(identity, lesson.optString("track").toUpperCase(Locale.ROOT)));

        for (int i = 0; i < a.pageCount() + 2; i++) HubSmokeSupport.button(a.getWindow().getDecorView(), "Next").performClick();
        assertEquals(a.pageCount() - 1, a.currentPage());

        TextView handoff = withText(a.getWindow().getDecorView(), "Continue to practice");
        assertNotNull("the last scene must offer the next step, not a dead end", handoff);
        handoff.performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("handoff must leave story mode", a.isFinishing());
        assertEquals("practice", new PitchCraftStore(a).get("story.handoff." + LESSON, ""));
    }

    @Test public void storyHandoffOpensTheLessonAtThePracticeStep() throws Exception {
        new PitchCraftStore(androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .put("story.handoff." + LESSON, "practice");
        MainActivity a = HubSmokeSupport.boot();
        a.learn.openLesson(LESSON);
        ShadowLooper.idleMainLooper();
        assertEquals("a returning story learner resumes at the practical task", 2, a.lessonStep);
        assertFalse("handoff is consumed once",
                "practice".equals(new PitchCraftStore(a).get("story.handoff." + LESSON, "")));
        assertTrue(HubSmokeSupport.hasText(a.body, new CurriculumRepository(a).lesson(LESSON).optString("practicalTask")));
    }
}
