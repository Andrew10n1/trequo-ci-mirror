package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** MockUi.section recolours shared violet components, including views added after the row was built. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MockUiReskinTest {
    @Test public void sectionRecoloursBuiltAndLaterViews() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        a.setContentView(body);
        final LinearLayout[] host = new LinearLayout[1];
        View header = MockUi.section(a, body, TrequoWorld.COACH, "T", "S", true, () -> {
            host[0] = new LinearLayout(a);
            TextView built = TrequoUi.text(a, "built", 14, TrequoTheme.TEXT, false);
            host[0].addView(built);
            body.addView(host[0]);
        });
        TextView built = (TextView) host[0].getChildAt(0);
        assertEquals(TrequoWorld.COACH.fg, built.getCurrentTextColor());

        TextView later = TrequoUi.text(a, "later", 14, TrequoTheme.TEXT, false);
        Button primary = new Button(a);
        TrequoUi.actionButton(primary, "Go", true, TrequoTheme.accent(), () -> { });
        host[0].addView(later);
        host[0].addView(primary);
        body.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
        body.layout(0, 0, 1000, 2000);
        ShadowLooper.idleMainLooper();
        assertEquals(TrequoWorld.COACH.fg, later.getCurrentTextColor());
        assertEquals(TrequoWorld.COACH.onAccent, primary.getCurrentTextColor());
        assertEquals(header.getTag(), "coach-section");
    }
}
