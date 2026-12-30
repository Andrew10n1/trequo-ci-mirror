package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/**
 * The clarity map is only worth having if it cannot drift from the navigation. Every home it names
 * is checked against the page keys MainActivity.showPage really handles, read from source.
 */
public class ClarityMapTest {

    @Test public void everyHomeIsAPageTheActivityOpens() throws Exception {
        Set<String> pages = MainActivityPageKeys.read();
        assertTrue("showPage cases were not read", pages.size() > 10);
        for (String page : ClarityMap.HOME_PAGE.values()) {
            assertTrue(page + " is not a showPage case", pages.contains(page));
        }
    }

    @Test public void oneTopLevelDoorPerHomeAndChildrenSitInsideTheirs() {
        assertTrue(ClarityMap.uniqueHomes());
        assertTrue(ClarityMap.childrenInsideOwnedHome());
        assertEquals(4, ClarityMap.HOME_PAGE.size());
    }

    @Test public void labelsAndCuesStayInsideTheBudget() {
        assertTrue(ClarityMap.textBudget());
        assertTrue(ClarityMap.uniqueLabels());
        assertEquals(ClarityMap.ALL.size(),
                ClarityMap.ALL.stream().map(ClarityMap.Surface::verb).distinct().count());
    }

    @Test public void myTeamIsOneHomeWithFourDoors() {
        assertEquals(1, ClarityMap.ALL.stream().filter(s -> s.label().equals("My team")).count());
        assertEquals(4, ClarityMap.ALL.stream()
                .filter(s -> s.home().equals("My team") && s.child()).count());
        assertTrue(ClarityMap.ALL.stream()
                .anyMatch(s -> s.label().equals("Drills") && s.home().equals("Plan training")));
    }

    @Test public void retiredNamesStillLandOnARealHome() {
        for (String old : ClarityMap.RETIRED.keySet()) {
            String now = ClarityMap.label(old);
            boolean known = ClarityMap.HOME_PAGE.containsKey(now)
                    || ClarityMap.ALL.stream().anyMatch(s -> s.label().equals(now));
            assertTrue(old + " maps to unknown surface " + now, known);
        }
    }

    /** Reads the page keys out of MainActivity source so the map is pinned to the real switch. */
    static final class MainActivityPageKeys {
        static Set<String> read() throws Exception {
            Path source = Paths.get("src/main/java/com/pitchcraft/coach/MainActivity.java");
            if (!Files.exists(source)) {
                source = Paths.get("android/app/src/main/java/com/pitchcraft/coach/MainActivity.java");
            }
            String text = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
            Set<String> keys = new HashSet<>();
            int at = text.indexOf("void showPage(");
            int end = text.indexOf("void ", at + 10);
            String block = text.substring(at, end < 0 ? text.length() : end);
            java.util.regex.Matcher m =
                    java.util.regex.Pattern.compile("case \"([a-z0-9]+)\"").matcher(block);
            while (m.find()) keys.add(m.group(1));
            return keys;
        }
    }
}
