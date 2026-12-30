package com.pitchcraft.coach;

/* F3 (2026-12-04): a mistyped Session Designer key must degrade, not crash.
   A wrong-typed value under pitchcraft.sessiondesign.v1 or
   pitchcraft.sessiondesign.import.v1 (e.g. from a hand-edited backup) used to
   throw ClassCastException from a raw prefs.getString outside any try — on
   open (loadStoreRoot / restoreLifecycleState / parkDraftForExplicitChoice),
   on resume (consumeImportKey) and in the save-draft flow (clearDraftIfClean).
   Written, not run here (no Java/Android toolchain on this VM). */

import static org.junit.Assert.*;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionDesignStoreHardeningTest {
    private Context ctx;
    private SharedPreferences prefs;

    @Before public void setUp() {
        ctx = RuntimeEnvironment.getApplication();
        prefs = ctx.getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
    }

    @Test public void consumeImportKeyWithMistypedKeyReturnsNullInsteadOfCrashing() {
        prefs.edit().putInt(SessionDesignStore.IMPORT_KEY, 7).commit();
        assertNull(new SessionDesignStore(ctx).consumeImportKey());
        assertFalse("a mistyped import key is dropped, not left to poison every resume",
                prefs.contains(SessionDesignStore.IMPORT_KEY));
    }

    @Test public void storeReadsWithMistypedStoreKeyDegradeToEmpty() {
        prefs.edit().putInt(SessionDesignStore.STORE_KEY, 7).commit();
        SessionDesignStore store = new SessionDesignStore(ctx);
        assertTrue(store.savedPlans().isEmpty());
        assertNull(store.latestPlan());
        assertTrue(store.reviews().isEmpty());
        assertFalse("a mistyped store key is dropped on first read",
                prefs.contains(SessionDesignStore.STORE_KEY));
    }

    @Test public void activityOpensAndResumesWithMistypedKeys() {
        prefs.edit().putInt(SessionDesignStore.STORE_KEY, 7).commit();
        prefs.edit().putInt(SessionDesignStore.IMPORT_KEY, 3).commit();
        ActivityController<SessionDesignActivity> c = Robolectric.buildActivity(SessionDesignActivity.class)
                .create().start().resume();
        ShadowLooper.idleMainLooper();
        assertNotNull(c.get());
        c.pause().saveInstanceState(new Bundle()).stop().destroy();
    }
}
