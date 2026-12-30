package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Churn guard (2026-12-29 exact-head DE lesson frame): the scene
 *  schematic note must never render silent English in German. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnimatedSceneViewSchematicNoteTest {
    private static String noteIn(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config).getString(R.string.scene_schematic_note);
    }

    @Test public void schematicNoteIsLocalisedEnAndDe() {
        assertEquals("Schematic, not to scale", noteIn("en"));
        assertEquals("Schematisch, nicht maßstabsgetreu", noteIn("de"));
        assertNotEquals(noteIn("en"), noteIn("de"));
    }
}
