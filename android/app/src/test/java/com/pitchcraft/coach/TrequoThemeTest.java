package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** F2 regression: a mistyped (int) accent value in an edited backup must not crash launch. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrequoThemeTest {
    @Test
    public void mistypedAccentValueDoesNotCrashApplyAccentTheme() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.getSharedPreferences("pitchcraft", Context.MODE_PRIVATE).edit()
                .putInt(TrequoTheme.ACCENT_KEY, 3).commit();
        TrequoTheme.applyAccentTheme(activity); // must not throw; falls back to the default theme
    }
}
