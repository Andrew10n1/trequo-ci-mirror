package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Startup cost of the bundled curriculum. The emulator run showed the 13 MB load taking 204 s on
 * a software-emulated device; one full serialise + re-parse of the lessons tree (the old
 * lessonsView priming) was a large share of it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CurriculumLoadCostTest {

    @Test
    public void lessonsViewIsTheSharedTreeAndMakesNoFullCopy() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(c);
        int copiesBefore = CurriculumRepository.copyCountForTest();
        JSONObject first = repo.lessonsView();
        JSONObject second = new CurriculumRepository(c).lessonsView();
        assertEquals("lessonsView must not serialise and re-parse the lessons tree",
                copiesBefore, CurriculumRepository.copyCountForTest());
        assertSame("every repository shares one lessons tree", first, second);
        assertTrue("the shared tree carries every shipped lesson", first.length() >= repo.lessonCount());
    }

    @Test
    public void callersThatMayMutateStillGetCopies() throws Exception {
        CurriculumRepository repo = new CurriculumRepository(RuntimeEnvironment.getApplication());
        String id = repo.lessonIds().get(0);
        JSONObject mine = repo.lesson(id);
        mine.put("scribble", "x");
        assertTrue(!repo.lessonsView().getJSONObject(id).has("scribble"));
        JSONObject all = repo.lessons();
        all.getJSONObject(id).put("scribble", "y");
        assertTrue(!repo.lessonsView().getJSONObject(id).has("scribble"));
    }

    @Test
    public void readParseAndViewStayWithinBudget() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        long start = System.nanoTime();
        CurriculumRepository repo = new CurriculumRepository(c);
        repo.lessonsView();
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("CurriculumLoadCostTest load+view ms=" + ms);
        /* Generous on purpose: a loaded CI JVM, not a phone. A regression that re-adds a full
           tree copy or a second parse shows up as a multiple of this, not a few percent. */
        assertTrue("curriculum load+view took " + ms + " ms", ms < 20_000);
    }
}
