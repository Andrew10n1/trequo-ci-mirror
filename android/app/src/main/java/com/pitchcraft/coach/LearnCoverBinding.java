package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * Real data binding for the Learn library cover strip (Inside Run redesign,
 * Lane A). One cover per track returned by {@link CurriculumRepository#tracks()},
 * in the same stage order the library table uses ({@link LearnModel#orderByStage}).
 * Nothing here is invented:
 * <ul>
 *   <li>id/title/purpose/stage/lesson stubs come from the track JSON;</li>
 *   <li>the photo is {@link LearnHubText#trackHeroRes(int)} — the existing,
 *       owner-audited track-to-photo map. Tracks whose photo was flagged as
 *       not-learning (1, 2, 6, 7, 8) return 0 and get a typographic cover,
 *       exactly as their library rows open typographically. No other photo
 *       is substituted and no cover is generated;</li>
 *   <li>the tap target is the track's first unfinished lesson
 *       ({@link LearnJourneyModel#firstOpenIndex}) only when
 *       {@link LessonGate} says it is unlocked; a locked or finished track
 *       has no lesson target and expands in the library instead, so the
 *       strip can never bypass the unlock rule;</li>
 *   <li>progress is the same proficient (mastery &ge; 2) count the table row
 *       shows, from the caller's mastery lookup.</li>
 * </ul>
 * Pure JSON/data logic apart from {@link Entry#toCover(Context)} decoding the
 * already-bundled drawable at cover size via {@link AssetPhoto}.
 */
final class LearnCoverBinding {

    /** One track cover: real ids/titles, existing photo res (0 = typographic). */
    static final class Entry {
        final String trackId;
        final int num;
        final String title;
        final String purpose;
        final String stage;
        final int totalLessons;
        final int proficient;
        /** First unfinished lesson id, or null when the track is finished. */
        final String nextLessonId;
        final String nextLessonTitle;
        /** True only when LessonGate unlocks {@link #nextLessonId}. */
        final boolean nextUnlocked;
        /** Blocking lesson id when locked, else null. */
        final String blockerId;
        /** Existing drawable res from trackHeroRes, or 0 (typographic cover). */
        final int photoRes;

        Entry(String trackId, int num, String title, String purpose, String stage,
              int totalLessons, int proficient, String nextLessonId, String nextLessonTitle,
              boolean nextUnlocked, String blockerId, int photoRes) {
            this.trackId = trackId;
            this.num = num;
            this.title = title;
            this.purpose = purpose;
            this.stage = stage;
            this.totalLessons = totalLessons;
            this.proficient = proficient;
            this.nextLessonId = nextLessonId;
            this.nextLessonTitle = nextLessonTitle;
            this.nextUnlocked = nextUnlocked;
            this.blockerId = blockerId;
            this.photoRes = photoRes;
        }

        /** Lesson a tap may open, or null (locked/finished: expand the track). */
        String openableLessonId() {
            return nextUnlocked ? nextLessonId : null;
        }

        String subtitle() {
            if (nextLessonId == null) return "Track complete";
            if (!nextUnlocked) return "Locked · " + nextLessonTitle;
            return "Next · " + nextLessonTitle;
        }

        /** Cover subtitle in the app language (Learn3): the
         *  English subtitle() above stays for the reader-expand
         *  snapshot in PilotWiring; the drawn cover localises. */
        String subtitle(Context context) {
            if (nextLessonId == null) {
                return context.getString(R.string.learn_cover_complete);
            }
            if (!nextUnlocked) {
                return context.getString(R.string.learn_cover_locked,
                        nextLessonTitle);
            }
            return context.getString(R.string.learn_catalogue_next,
                    nextLessonTitle);
        }

        String progressLabel() {
            return proficient + "/" + totalLessons;
        }

        /** Short visible neighbour-peek / gallery label (Planets
         *  VENUS/MARS grammar): track number + title only. The full
         *  contentLabel sentence is TalkBack copy; drawing it rotated
         *  in a 9.5%W peek overflowed the cover height at both ends
         *  and rendered as no legible label (VIDEO-CHECK 2026-12-21). */
        String peekLabel() {
            // The peek is a 9.5%W rotated strip: the full track titles
            // run 42-69 chars with the number and overflow it (the
            // capture gate caps the label at 32). Keep the whole title
            // when it fits; otherwise the title's first segment (before
            // " & ", " \u2014 " or ", ") — real title words only, never
            // invented short names. The full title stays in
            // contentLabel() for TalkBack and on the cover itself.
            String full = twoDigit(num) + " \u00b7 " + title;
            if (full.length() <= 32) return full;
            String head = title;
            for (String sep : new String[] {" & ", " \u2014 ", ", "}) {
                int at = head.indexOf(sep);
                if (at > 0) head = head.substring(0, at);
            }
            return twoDigit(num) + " \u00b7 " + head.trim();
        }

        String contentLabel() {
            return "Track " + num + ", " + title + ". " + proficient + " of "
                    + totalLessons + " lessons proficient or above. " + subtitle() + ".";
        }

        /** Spoken cover label in the app language (Learn3). */
        String contentLabel(Context context) {
            return context.getResources().getQuantityString(
                    R.plurals.learn_cover_cd, totalLessons, num, title,
                    proficient, totalLessons, subtitle(context));
        }

        /** Decode the existing photo at cover size; null keeps the typographic cover. */
        CoverStripView.Cover toCover(Context context, int targetWidthPx) {
            Bitmap bitmap = photoRes == 0 ? null
                    : AssetPhoto.loadResourceBitmap(context, photoRes, targetWidthPx);
            return new CoverStripView.Cover(trackId, openableLessonId(), bitmap,
                    peekLabel(), contentLabel(context), num, title,
                    subtitle(context), progressLabel(),
                    totalLessons == 0 ? 0f : (float) proficient / totalLessons);
        }
    }

    private LearnCoverBinding() {
    }

    /**
     * Build entries from the curriculum tracks array. {@code mastery} reads the
     * saved mastery level (0-3) for a lesson id, as LearnHub does from the store.
     * Tracks with no id are skipped rather than given a fabricated identity.
     */
    static List<Entry> entries(JSONArray tracks, ToIntFunction<String> mastery) {
        List<Entry> out = new ArrayList<>();
        for (JSONObject track : LearnModel.orderByStage(tracks)) {
            String trackId = track.optString("id");
            if (trackId.isEmpty()) continue;
            JSONArray items = track.optJSONArray("lessons");
            int total = items == null ? 0 : items.length();
            int[] levels = new int[total];
            for (int j = 0; j < total; j++) {
                JSONObject item = items.optJSONObject(j);
                levels[j] = item == null ? 0 : mastery.applyAsInt(item.optString("id"));
            }
            int nextIndex = LearnJourneyModel.firstOpenIndex(levels);
            String nextId = null;
            String nextTitle = "";
            String blockerId = null;
            boolean unlocked = false;
            if (nextIndex >= 0 && items != null) {
                JSONObject next = items.optJSONObject(nextIndex);
                if (next != null) {
                    nextId = next.optString("id");
                    if (nextId.isEmpty()) nextId = null;
                    nextTitle = LearnHubText.str(next, "name", nextId == null ? "" : nextId);
                    JSONObject prev = nextIndex == 0 ? null : items.optJSONObject(nextIndex - 1);
                    blockerId = LessonGate.blocker(next, prev, mastery);
                    unlocked = blockerId == null && nextId != null;
                }
            }
            int num = track.optInt("num");
            out.add(new Entry(trackId, num,
                    LearnHubText.str(track, "name", trackId),
                    track.optString("purpose"),
                    LearnModel.stageLabelOf(track),
                    total,
                    LearnJourneyModel.proficientCount(levels),
                    nextId, nextTitle, unlocked, blockerId,
                    LearnHubText.trackHeroRes(num)));
        }
        return out;
    }

    /**
     * Which cover starts focused: the restored selection (matched by track id,
     * so a reordered catalogue cannot restore the wrong track), else the
     * expanded track, else the track holding the next lesson, else the first.
     */
    static int initialIndex(List<Entry> entries, String restoredTrackId,
                            String expandedTrackId, String nextLessonTrackId) {
        int byRestored = indexOfTrack(entries, restoredTrackId);
        if (byRestored >= 0) return byRestored;
        int byExpanded = indexOfTrack(entries, expandedTrackId);
        if (byExpanded >= 0) return byExpanded;
        int byNext = indexOfTrack(entries, nextLessonTrackId);
        if (byNext >= 0) return byNext;
        return entries.isEmpty() ? -1 : 0;
    }

    static int indexOfTrack(List<Entry> entries, String trackId) {
        if (entries == null || trackId == null || trackId.isEmpty()) return -1;
        for (int i = 0; i < entries.size(); i++) {
            if (trackId.equals(entries.get(i).trackId)) return i;
        }
        return -1;
    }

    static String twoDigit(int num) {
        return String.format(Locale.ROOT, "%02d", num);
    }
}
