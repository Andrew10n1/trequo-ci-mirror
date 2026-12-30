package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Game model import + guided builder (Lane 2). Pure-logic tests run under Robolectric so the
 * store round-trip uses a real PitchCraftStore, like GameLabTabsTest.
 *
 * Written, not run here — no Android SDK / Gradle in this environment. Run with
 * ./gradlew :app:testDebugUnitTest before trusting it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GameModelAdapterTest {

    private PitchCraftStore freshStore() {
        PitchCraftStore store = new PitchCraftStore(RuntimeEnvironment.getApplication());
        store.put(GameModelAdapter.MODEL_KEY, "");
        store.put(MatchSetupScreen.SETUP_KEY, "");
        return store;
    }

    @Test
    public void emptyStoreLoadsEmptyModel() {
        GameLabEngine.Model m = GameModelAdapter.load(freshStore());
        assertTrue(GameModelAdapter.isEmpty(m));
        assertEquals(0, GameModelAdapter.totalPrinciples(m));
        assertEquals("No model yet", GameModelAdapter.summaryLine(m));
    }

    @Test
    public void isEmptyNeedsPrinciplesOrNonDefaultShape() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        assertTrue(GameModelAdapter.isEmpty(m));

        // A principle alone makes it non-empty, even in the default shape.
        m.add("buildUp", "goalKick", "playThrough");
        assertFalse(GameModelAdapter.isEmpty(m));

        // A changed shape alone makes it non-empty, even with no principles.
        GameLabEngine.Model shaped = new GameLabEngine.Model();
        shaped.formation.put("defend", "5-3-2");
        assertFalse(GameModelAdapter.isEmpty(shaped));

        // Roles alone do not count: a role without a principle is not a plan.
        GameLabEngine.Model roleOnly = new GameLabEngine.Model();
        roleOnly.roles.get("defend").put(5, "holdingSix");
        assertTrue(GameModelAdapter.isEmpty(roleOnly));
    }

    @Test
    public void buildStarterProducesValidModel() {
        GameLabEngine.Model m = GameModelAdapter.buildStarter("4-2-3-1",
                "goalKick", "playThrough", "backPass", "press", "holdingSix");
        assertFalse(GameModelAdapter.isEmpty(m));
        for (String ph : GameLabEngine.PHASES) assertEquals("4-2-3-1", m.formation.get(ph));
        assertEquals(1, GameModelAdapter.principleCount(m, "buildUp"));
        assertEquals(1, GameModelAdapter.principleCount(m, "defend"));
        assertEquals(2, GameModelAdapter.totalPrinciples(m));
        assertTrue(m.has("buildUp", "playThrough"));
        assertTrue(m.has("defend", "press"));
        assertTrue(m.hasRole("holdingSix", "defend"));
        assertTrue(m.misplacedRoles().isEmpty());
        assertEquals("4-2-3-1 · 2 principles across " + GameLabEngine.PHASES.length + " phases", GameModelAdapter.summaryLine(m));

        // Serialize / parse round-trip keeps it.
        GameLabEngine.Model back = GameLabEngine.Model.parse(m.serialize());
        assertFalse(GameModelAdapter.isEmpty(back));
        assertEquals(2, GameModelAdapter.totalPrinciples(back));
        assertTrue(back.hasRole("holdingSix", "defend"));
    }

    @Test
    public void buildStarterPutsSweeperKeeperInBuildUp() {
        GameLabEngine.Model m = GameModelAdapter.buildStarter("4-3-3",
                "keeperHolds", "playThrough", "poorTouch", "press", "sweeperKeeper");
        assertTrue(m.hasRole("sweeperKeeper", "buildUp"));
        assertFalse(m.hasRole("sweeperKeeper", "defend"));
        assertTrue(m.misplacedRoles().isEmpty());
    }

    @Test
    public void buildStarterRejectsInventedValues() {
        try {
            GameModelAdapter.buildStarter("3-4-3", "goalKick", "playThrough", "backPass", "press", "holdingSix");
            org.junit.Assert.fail("unknown formation must throw");
        } catch (IllegalArgumentException expected) { }
        try {
            GameModelAdapter.buildStarter("4-3-3", "goalKick", "playThrough", "backPass", "press", "libero");
            org.junit.Assert.fail("unknown role must throw");
        } catch (IllegalArgumentException expected) { }
        try {
            GameModelAdapter.buildStarter("4-3-3", "rainDelay", "playThrough", "backPass", "press", "holdingSix");
            org.junit.Assert.fail("unknown trigger must throw");
        } catch (IllegalArgumentException expected) { }
        try {
            GameModelAdapter.buildStarter("4-3-3", "goalKick", "tikiTaka", "backPass", "press", "holdingSix");
            org.junit.Assert.fail("unknown action must throw");
        } catch (IllegalArgumentException expected) { }
    }

    @Test
    public void saveLoadRoundTripThroughStore() {
        PitchCraftStore store = freshStore();
        GameLabEngine.Model m = GameModelAdapter.buildStarter("3-5-2",
                "goalKick", "longBall", "wideReceiver", "dropBlock", "coverDefender");
        GameModelAdapter.save(store, m);
        GameLabEngine.Model back = GameModelAdapter.load(store);
        assertFalse(GameModelAdapter.isEmpty(back));
        assertEquals("3-5-2", back.formation.get("attack"));
        assertTrue(back.has("buildUp", "longBall"));
        assertTrue(back.has("defend", "dropBlock"));
        assertTrue(back.hasRole("coverDefender", "defend"));
    }

    @Test
    public void matchSetupSerializesAndParses() {
        MatchSetupScreen.MatchSetup s =
                new MatchSetupScreen.MatchSetup("croatia-2018-final", "cup", "behind", 12345L);
        MatchSetupScreen.MatchSetup back = MatchSetupScreen.MatchSetup.parse(s.serialize());
        assertNotNull(back);
        assertEquals("croatia-2018-final", back.opponentId);
        assertEquals("cup", back.context);
        assertEquals("behind", back.gameState);
        assertEquals(12345L, back.seed);
    }

    @Test
    public void matchSetupParseRejectsBadInput() {
        assertNull(MatchSetupScreen.MatchSetup.parse(null));
        assertNull(MatchSetupScreen.MatchSetup.parse(""));
        assertNull(MatchSetupScreen.MatchSetup.parse("high-press;league;level"));
        assertNull(MatchSetupScreen.MatchSetup.parse("no-such-opponent;league;level;1"));
        assertNull(MatchSetupScreen.MatchSetup.parse("high-press;friendly;level;1"));
        assertNull(MatchSetupScreen.MatchSetup.parse("high-press;league;winning;1"));
        assertNull(MatchSetupScreen.MatchSetup.parse("high-press;league;level;not-a-number"));
    }

    @Test
    public void principlesPerPhaseCountsInPhaseOrder() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("buildUp", "keeperHolds", "longBall");
        m.add("transAtt", "ballWon", "directCounter");
        int[] counts = GameModelAdapter.principlesPerPhase(m);
        assertEquals(GameLabEngine.PHASES.length, counts.length);
        assertEquals(2, counts[0]); // buildUp
        assertEquals(0, counts[1]); // attack
        assertEquals(0, counts[2]); // defend
        assertEquals(1, counts[3]); // transAtt
        assertEquals(0, counts[4]); // transDef
        assertEquals(0, counts[5]); // setPiece
    }
}
