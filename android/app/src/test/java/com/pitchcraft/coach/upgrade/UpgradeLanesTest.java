package com.pitchcraft.coach.upgrade;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Differential gate for the staged 15 Dec 2026 upgrade lanes.
 *
 * The staged runners are plain main() assertion harnesses that exit non-zero on failure and print
 * their check count. This test runs each one on the JVM inside the app module and pins the exact
 * count recorded in the package (222 total), so a lane that loses checks or starts throwing cannot
 * land silently.
 */
public class UpgradeLanesTest {

    private static int runAndCount(Class<?> runner, String counterField, int expected) throws Exception {
        Method main = runner.getMethod("main", String[].class);
        PrintStream original = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(captured, true, "UTF-8"));
            main.invoke(null, (Object) new String[0]);
        } catch (InvocationTargetException e) {
            System.setOut(original);
            Throwable cause = e.getCause();
            fail(runner.getSimpleName() + " failed: " + cause);
        } finally {
            System.setOut(original);
        }
        Field f = runner.getDeclaredField(counterField);
        f.setAccessible(true);
        int checks = f.getInt(null);
        assertEquals(runner.getSimpleName() + " check count", expected, checks);
        assertTrue(runner.getSimpleName() + " printed nothing", captured.toString("UTF-8").trim().length() > 0);
        return checks;
    }

    @Test
    public void analyseLaneHoldsFiftySevenChecks() throws Exception {
        assertEquals(57, runAndCount(AnalyseUpgradeTest.class, "checks", 57));
    }

    @Test
    public void myTeamLaneHoldsFortyChecks() throws Exception {
        assertEquals(40, runAndCount(MyTeamTest.class, "n", 40));
    }

    @Test
    public void advancedLaneHoldsFortyOneChecks() throws Exception {
        assertEquals(41, runAndCount(AdvancedTechniquesTest.class, "checks", 41));
    }

    @Test
    public void coachKLaneHoldsThirtyEightChecks() throws Exception {
        assertEquals(38, runAndCount(CoachKTest.class, "n", 38));
    }

    @Test
    public void planLaneHoldsTwentyNineChecks() throws Exception {
        assertEquals(29, runAndCount(PlanUpgradeTest.class, "checks", 29));
    }

    @Test
    public void contentLaneHoldsSeventeenChecks() throws Exception {
        assertEquals(17, runAndCount(ContentUpgradeTest.class, "checks", 17));
    }
}
