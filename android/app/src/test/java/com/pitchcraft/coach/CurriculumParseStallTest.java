package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Parse-stall regression class (13 Dec 2026 emulator evidence: "Loading lessons"
 * forever, worker idle, no First-page log). The stall had three code causes, each
 * pinned here or in MainActivity's watchdog:
 *  1. parse inside SHARED_LOCK — a second construction blocked for the whole parse;
 *  2. every construction re-read + re-hashed the 12.4 MB asset before the cache check,
 *     on the main thread for Drill Library / Reader / SmartCoachBand;
 *  3. Exception-only catch in the load worker — an Error (OOM) killed the task with
 *     no callback, no latch release, infinite loading (watchdog + Throwable catch).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CurriculumParseStallTest {

    @Test
    public void secondConstructionDoesNotReReadTheAsset() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository first = new CurriculumRepository(c);
        assertTrue(first.lessonCount() > 0);
        int readsAfterFirst = CurriculumRepository.readCountForTest();
        int parsesAfterFirst = CurriculumRepository.parseCountForTest();
        CurriculumRepository second = new CurriculumRepository(c);
        assertEquals(first.lessonCount(), second.lessonCount());
        assertEquals("fast path must not re-read the 12.4 MB asset",
                readsAfterFirst, CurriculumRepository.readCountForTest());
        assertEquals("fast path must not re-parse",
                parsesAfterFirst, CurriculumRepository.parseCountForTest());
    }

    @Test
    public void concurrentConstructionsShareOneParseAndNeverBlockOnIt() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        int parsesBefore = CurriculumRepository.parseCountForTest();
        Thread[] threads = new Thread[4];
        final int[] counts = new int[4];
        for (int i = 0; i < threads.length; i++) {
            final int slot = i;
            threads[i] = new Thread(() -> {
                try {
                    counts[slot] = new CurriculumRepository(c).lessonCount();
                } catch (Exception e) {
                    counts[slot] = -1;
                }
            });
        }
        for (Thread t : threads) t.start();
        for (Thread t : threads) {
            t.join(30_000);
            assertTrue("construction must finish, never stall on the parse lock", !t.isAlive());
        }
        for (int count : counts) assertTrue(count > 0);
        assertTrue("concurrent constructions parse at most once between them",
                CurriculumRepository.parseCountForTest() - parsesBefore <= 1);
    }
}
