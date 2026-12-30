package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** A Session Builder block can open the Drill Library with its name already in the search box. It is a search, not a claimed match. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DrillSearchHandoffTest {
    private static EditText searchBox(View v) {
        List<View> all = HubSmokeSupport.all(v);
        for (View x : all) if (x instanceof EditText && "Search drills".contentEquals(((EditText) x).getHint())) return (EditText) x;
        return null;
    }

    @Test public void libraryPrefillsSearchFromIntent() {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), DrillLibraryActivity.class);
        i.putExtra(DrillLibraryActivity.EXTRA_SEARCH, "rondo");
        DrillLibraryActivity a = Robolectric.buildActivity(DrillLibraryActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        EditText s = searchBox(HubSmokeSupport.content(a));
        assertTrue("search box exists", s != null);
        assertEquals("rondo", s.getText().toString());
    }
}
