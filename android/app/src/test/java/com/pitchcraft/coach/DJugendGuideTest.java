package com.pitchcraft.coach;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendGuideTest {

    private static List<DJugendGuide.Item> guide() {
        return DJugendGuide.load(DJugendTestData.json("djugend_guide.json"));
    }

    @Test
    public void sectionCountsMatchTheContent() {
        List<DJugendGuide.Item> all = guide();
        assertEquals(20, DJugendGuide.section(all, DJugendGuide.SECTION_DEVELOPMENT).size());
        assertEquals(14, DJugendGuide.section(all, DJugendGuide.SECTION_MOTIVATION).size());
        assertEquals(17, DJugendGuide.section(all, DJugendGuide.SECTION_TACTICS).size());
        assertEquals(10, DJugendGuide.section(all, DJugendGuide.SECTION_SEASON).size());
        assertEquals(10, DJugendGuide.section(all, DJugendGuide.SECTION_MATCHDAY).size());
        assertEquals(13, DJugendGuide.section(all, DJugendGuide.SECTION_TRAINING).size());
        assertEquals(84, all.size());
    }

    @Test
    public void everyItemHasTitleTextAndABasis() {
        for (DJugendGuide.Item i : guide()) {
            assertFalse(i.id, i.title.isEmpty());
            assertFalse(i.id, i.text.isEmpty());
            assertTrue(i.id, DJugendGuide.BASIS_SOURCE.equals(i.basisType)
                    || DJugendGuide.BASIS_PRACTICE.equals(i.basisType));
            if (i.cited()) assertFalse(i.id, i.basisRef.isEmpty());
        }
    }

    @Test
    public void citedItemsNameTheirSource() {
        int cited = 0;
        for (DJugendGuide.Item i : guide()) if (i.cited()) cited++;
        assertTrue("some items are cited", cited >= 5);
    }

    @Test
    public void ageFilterIncludesRangesAndEveryAgeItems() {
        List<DJugendGuide.Item> u11 = DJugendGuide.forAge(guide(), "U 11");
        boolean hasRange = false;
        for (DJugendGuide.Item i : u11) if (i.age.contains("bis")) hasRange = true;
        assertTrue("range item for U 11", hasRange);
        for (DJugendGuide.Item i : u11) {
            assertTrue(i.id, DJugendGuide.AGE_ALL.equals(i.age) || i.age.contains("U 11"));
        }
    }

    @Test
    public void emptyOrMissingGuideLoadsNothing() throws Exception {
        assertTrue(DJugendGuide.load(null).isEmpty());
        assertTrue(DJugendGuide.load(new JSONObject("{}")).isEmpty());
    }
}
