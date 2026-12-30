package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * UI residuals after the why-wrap/analytics lane: the insight, pitch-side,
 * engines and disclosure cards keep their whole action/setup/headline text
 * at 320dp with XL font instead of ellipsizing it, speak the evidence and
 * setup counts to TalkBack in EN/DE, and keep a 48dp detail toggle.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w320dp-h640dp", fontScale = 1.3f)
public class InsightCardWrapTest {

    private static void measure320(View v) {
        int w = View.MeasureSpec.makeMeasureSpec(
                PremiumUi.dp(v.getContext(), 320), View.MeasureSpec.EXACTLY);
        int h = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        v.measure(w, h);
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
    }

    private static void assertWrapsWhole(TextView t) {
        assertNull("no ellipsize: " + t.getText(), t.getEllipsize());
        assertEquals("no line cap: " + t.getText(),
                Integer.MAX_VALUE, t.getMaxLines());
        assertNotNull(t.getLayout());
        int last = t.getLayout().getLineCount() - 1;
        assertEquals("every glyph laid out: " + t.getText(),
                t.getText().length(), t.getLayout().getLineEnd(last));
    }

    private static void assertSpoken(CharSequence description, String part) {
        String spoken = String.valueOf(description);
        assertTrue(spoken + " should speak: " + part, spoken.contains(part));
    }

    private static TextView findText(View root, String exact) {
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof TextView
                    && exact.equals(((TextView) v).getText().toString())) {
                return (TextView) v;
            }
        }
        return null;
    }

    private static View findTag(View root, String tag) {
        for (View v : HubSmokeSupport.all(root)) {
            if (tag.equals(v.getTag())) return v;
        }
        return null;
    }

    @Test
    public void pitchSideSetupWrapsAndDiagramSpeaksSetupCueMinutes() {
        Context c = RuntimeEnvironment.getApplication();
        String setup = "18 players plus two goalkeepers in a 40 by 30 metre "
                + "area with four wide channels and a central scoring zone";
        String cue = "First touch away from pressure, then play forward early";
        LinearLayout card = PitchSideCard.create(c,
                new PitchSideCard.Step(setup, cue, 12, "Drawer detail."),
                null, "Next exercise please", () -> { });
        measure320(card);
        TextView setupView = (TextView) findTag(card, PitchSideCard.TAG_SETUP);
        assertNotNull(setupView);
        assertWrapsWhole(setupView);
        View diagram = findTag(card, PitchSideCard.TAG_DIAGRAM);
        assertSpoken(diagram.getContentDescription(), setup);
        assertSpoken(diagram.getContentDescription(), cue);
        String minutes = "12 minutes";
        assertSpoken(diagram.getContentDescription(), minutes);
        View next = findTag(card, PitchSideCard.TAG_NEXT);
        assertTrue("next is a 48dp target",
                next.getMeasuredHeight() >= PremiumUi.dp(c, 48));
        View toggle = findTag(card, PitchSideCard.TAG_DETAILS_TOGGLE);
        assertTrue("details toggle is a 48dp target",
                toggle.getMeasuredHeight() >= PremiumUi.dp(c, 48));
    }

    @Test
    public void insightConnectionWrapsEvidenceSpokenToggle48() {
        Context c = RuntimeEnvironment.getApplication();
        CoachIntelligenceEvidence.Snapshot s =
                new CoachIntelligenceEvidence.Snapshot();
        s.quizzed = 3;
        s.practiced = 2;
        CoachIntelligenceEvidence.Recommendation r =
                new CoachIntelligenceEvidence.Recommendation();
        r.connection = "Your stored quiz work on reading the press connects "
                + "to the board scenarios you practised this week, and both "
                + "point at the same next step on the pitch.";
        s.recommendations.add(r);
        ExperienceCoachInsight insight = ExperienceCoachInsight.create(
                c, s, CoachIntelligenceEvidence.ENV_HOME);
        measure320(insight);
        TextView connection = findText(insight, r.connection);
        assertNotNull("connection rendered whole", connection);
        assertWrapsWhole(connection);
        String evidence = "Evidence: 2 of 4 areas present.";
        assertSpoken(insight.getContentDescription(), evidence);
        assertSpoken(insight.getContentDescription(), r.connection);
        View toggle = findTag(insight, "insight-detail-toggle");
        assertNotNull(toggle);
        assertTrue("detail toggle is a 48dp target",
                toggle.getMeasuredHeight() >= PremiumUi.dp(c, 48));
    }

    @Test
    public void disclosureDetailHeadlineWrapsWhole() {
        Context c = RuntimeEnvironment.getApplication();
        String title = "How the second line of pressure changes the "
                + "passing lane into the far half-space";
        TextView body = new TextView(c);
        body.setText("detail");
        LinearLayout box = PremiumUi.disclosure(c,
                PremiumUi.DisclosureStyle.DETAIL, title,
                "A very long kicker that also has to wrap whole",
                body, false, null, null);
        measure320(box);
        TextView headline = findText(box, title);
        assertNotNull("full headline rendered, not shortCaption", headline);
        assertWrapsWhole(headline);
        assertSpoken(box.getChildAt(0).getContentDescription(), title);
        assertTrue("disclosure head is a 48dp target",
                box.getChildAt(0).getMeasuredHeight() >= PremiumUi.dp(c, 48));
    }

    @Test
    public void enginesNextStepWrapsWholeAndIsSpoken() {
        MainActivity a = HubSmokeSupport.boot();
        EnginesPanel.addCard(a);
        View root = HubSmokeSupport.content(a);
        View step = findTag(root, "engines-next-step");
        assertNotNull("engines step rendered", step);
        measure320((View) step.getParent());
        assertWrapsWhole((TextView) step);
        String stepText = ((TextView) step).getText().toString();
        assertTrue("step has real text", stepText.length() > 10);
        assertSpoken(((View) step.getParent()).getContentDescription(), stepText);
    }

    @Test
    public void germanSpokenEvidenceAndMinutes() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMAN);
            Context c = RuntimeEnvironment.getApplication();
            CoachIntelligenceEvidence.Snapshot s =
                    new CoachIntelligenceEvidence.Snapshot();
            s.matchEvents = 5;
            CoachIntelligenceEvidence.Recommendation r =
                    new CoachIntelligenceEvidence.Recommendation();
            r.connection = "Verbindung aus gespeicherten Belegen.";
            s.recommendations.add(r);
            ExperienceCoachInsight insight = ExperienceCoachInsight.create(
                    c, s, CoachIntelligenceEvidence.ENV_HOME);
            String evidenceDe = "Belege: 1 von 4 Bereichen vorhanden.";
            assertSpoken(insight.getContentDescription(), evidenceDe);

            LinearLayout card = PitchSideCard.create(c,
                    new PitchSideCard.Step("16 Spieler", "Erste Berührung", 9, ""),
                    null, "Weiter", () -> { });
            View diagram = findTag(card, PitchSideCard.TAG_DIAGRAM);
            String minutesDe = "9 Minuten";
            assertSpoken(diagram.getContentDescription(), minutesDe);
        } finally {
            Locale.setDefault(before);
        }
    }
}
