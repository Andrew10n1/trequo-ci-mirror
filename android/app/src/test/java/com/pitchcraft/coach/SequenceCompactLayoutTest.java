package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** At compact width and large text the step label keeps most of the row; the move controls sit on their own row. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
public class SequenceCompactLayoutTest {
    private static final String JSON = "{\"id\":\"fx\",\"prompt\":\"Order\",\"instruction\":\"Use the arrows\",\"source\":\"S\","
            + "\"steps\":[{\"id\":\"a\",\"label\":\"Lunge to touch the ball before the attacker escapes sideways through a gate\",\"why\":\"w\"},"
            + "{\"id\":\"b\",\"label\":\"Retreat one metre\",\"why\":\"w\"},{\"id\":\"c\",\"label\":\"Wait at least five seconds\",\"why\":\"w\"}]}";

    private float labelShare(float fontScale) throws Exception {
        android.content.Context base = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.res.Configuration cfg = new android.content.res.Configuration(base.getResources().getConfiguration());
        cfg.fontScale = fontScale;
        android.content.Context ctx = base.createConfigurationContext(cfg);
        InteractiveSequenceView v = new InteractiveSequenceView(ctx, InteractiveSequenceView.parse(JSON), null);
        int w = ctx.getResources().getDisplayMetrics().widthPixels;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, w, v.getMeasuredHeight());
        float best = 0;
        for (View x : HubSmokeSupport.all(v)) {
            if (x instanceof TextView && ((TextView) x).getText().toString().startsWith("Lunge to touch")) best = x.getWidth();
        }
        return best / v.getWidth();
    }

    @Test public void labelKeepsMostOfTheRowAtTwiceTheFontSize() throws Exception {
        assertTrue("label share " + labelShare(2.0f), labelShare(2.0f) >= 0.6f);
    }

    @Test public void labelKeepsMostOfTheRowAtNormalTextOnANarrowPhone() throws Exception {
        assertTrue("label share " + labelShare(1.0f), labelShare(1.0f) >= 0.45f);
    }
}
