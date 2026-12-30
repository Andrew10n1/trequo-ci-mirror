package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reader-wiring catalog seam over the 570 generated {@link LessonVisual}s
 * (Batch1/2/3 + Lessons201To370 + Lessons371To570, in that order).
 *
 * Data-home decision (fix101 C-17): Java batch classes stay the visual
 * spec home for this personal-use build; curriculum.json carries bodies
 * and coverage, CurriculumContentOverlay derives held fields at parse.
 * This class is the single lookup point so the reader never depends on
 * the batch classes directly. The index is built lazily on first
 * lookup (constructing 570 visuals is not free) and is immutable after.
 *
 * The consolidated curriculum asset carries all 570 lesson bodies
 * (exporter-verified 2026-12-20). Callers must still check the lesson JSON
 * and treat a missing body as unavailable, never invent one.
 */
final class LessonVisualCatalog {

    private LessonVisualCatalog() {}

    private static volatile Map<String, LessonVisual> index;

    private static Map<String, LessonVisual> index() {
        Map<String, LessonVisual> local = index;
        if (local == null) {
            synchronized (LessonVisualCatalog.class) {
                local = index;
                if (local == null) {
                    Map<String, LessonVisual> built = new LinkedHashMap<>();
                    addAll(built, Batch1LessonVisuals.all());
                    addAll(built, Batch2LessonVisuals.all());
                    addAll(built, Batch3LessonVisuals.all());
                    addAll(built, Lessons201To370Visuals.all());
                    addAll(built, Lessons371To570Visuals.all());
                    local = Collections.unmodifiableMap(built);
                    index = local;
                }
            }
        }
        return local;
    }

    private static void addAll(Map<String, LessonVisual> into, List<LessonVisual> visuals) {
        for (LessonVisual visual : visuals) {
            // Duplicate ids would silently shadow a lesson; fail fast instead.
            if (into.put(visual.lessonId, visual) != null) {
                throw new IllegalStateException("duplicate LessonVisual id " + visual.lessonId);
            }
        }
    }

    /** The visual for a lesson id, or null when the id is not in the 570. */
    static LessonVisual byId(String lessonId) {
        return lessonId == null ? null : index().get(lessonId);
    }

    static int size() {
        return index().size();
    }

    /** All visuals in ledger/batch order (unmodifiable copy of the values). */
    static List<LessonVisual> all() {
        return Collections.unmodifiableList(new ArrayList<>(index().values()));
    }

    /**
     * Ledger tier counts (T1 376/T2 35/T3 107/T4 52). These are spec counts,
     * NOT visual coverage: many T1 lessons author no tracked players or
     * figures. Truthful ID-by-ID coverage is lesson.visualCoverage in the
     * curriculum asset (exporter-derived) and LessonSceneAdapter.Coverage
     * at bind time; never report tierCounts as video-standard coverage.
     */
    static Map<LessonVisual.Tier, Integer> tierCounts() {
        Map<LessonVisual.Tier, Integer> counts = new LinkedHashMap<>();
        for (LessonVisual visual : index().values()) {
            Integer n = counts.get(visual.tier);
            counts.put(visual.tier, n == null ? 1 : n + 1);
        }
        return counts;
    }
}
