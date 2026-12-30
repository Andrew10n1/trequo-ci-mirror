package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import java.util.Arrays;

/**
 * Wiring slice hooks (patch2). Exact call sites, verified against tree names:
 *  - MainActivity.showPage: before swap call saveRoute(outgoing); after render
 *    restoreRoute(incoming). Shared-object routes only use SharedElementHost.
 *  - MainActivity.backInApp: if consumeBackToLearn(page, lessonId) then
 *    showPage("learn") (Back coupling: the lesson opened from a cover returns
 *    to the strip, card/scroll restored) before page-history fallback. The
 *    Inside Run flow reverse (onPilotBack) is separate and only consumes Back
 *    while its scene is actually showing.
 *  - MainActivity.onSaveInstanceState: savePilot(out); restore in
 *    restorePageState. Existing keys never dropped/renamed.
 *  - MainActivity.openLesson(id, originBounds) -> LearnHub.openLesson(id,
 *    originBounds): origin from CoverStripView.boundsOnScreenOf; the plain
 *    openLesson(id) clears any origin (deep link = settled hero, no fake expand).
 *  - Reader expand (ReaderExpand/SharedElementHost, driven by MainActivity):
 *    the cover tap records the exact origin bounds, the cover snapshot
 *    (photo bitmap or typographic data) and the Learn page scroll; the
 *    overlay grows cover -> reader opener, swapping pages at the swap
 *    fraction, and Back reverses the exact path restoring strip
 *    selection/scroll and page scroll. Bitmap/snapshot are runtime-only
 *    (never in a Bundle); after process death Back falls back to the
 *    instant coupled return with selection/scroll still restored.
 *  - LearnHub catalogue: bindLearnLibrary(ctx, parent, entries, listener)
 *    with real LearnCoverBinding entries (track/lesson ids, titles, existing
 *    photos or typographic covers). Tapping a cover does NOT advance the
 *    Inside Run scene flow: that scene belongs to its own pilot lesson, and
 *    attaching it to every track would fabricate content.
 *  - LearnHub reader: bindReaderScene(scene, board, photo, listener) before
 *    text/quiz; commit gates reveal (LessonVisualHost).
 *  - HomeHub.cover: heroSwap(mask, incoming) Qatar mask, dock/pill anchored
 *    outside the mask so controls stay legible; no whole-screen crossfade.
 *  - PremiumShell.transitionIn: durations via MotionTokens.scaledMs.
 * No feature removal, no prefs key changes, dark mode untouched.
 */
final class PilotWiring {
    static final String KEY_PILOT = "pilot_flow";
    static final String KEY_COVER_INDEX = "pilot_cover_index";
    static final String KEY_COVER_SCROLL = "pilot_cover_scroll";
    static final String KEY_COVER_TRACK = "pilot_cover_track";
    static final String KEY_ORIGIN_LESSON = "pilot_origin_lesson";
    static final String KEY_ORIGIN_BOUNDS = "pilot_origin_bounds";
    static final String KEY_LEARN_SCROLL_Y = "pilot_learn_scroll_y";

    /** What a cover tap asks LearnHub to do (real lesson, or expand the track). */
    interface LearnListener {
        void onOpenLesson(LearnCoverBinding.Entry entry, Rect originBoundsOnScreen,
                          android.graphics.Bitmap coverBitmap);
        void onExpandTrack(LearnCoverBinding.Entry entry);
        void onCoverFocused(LearnCoverBinding.Entry entry);
    }

    private final PilotFlowController flow = new PilotFlowController();
    private final RouteStateStore routes = new RouteStateStore();
    private CoverStripView strip;
    private java.util.List<LearnCoverBinding.Entry> entries = java.util.Collections.emptyList();
    // Selection restored before the strip exists (recreate) or after it is gone.
    private int pendingIndex = -1;
    private int pendingScroll = 0;
    private String pendingTrackId = "";
    // Origin of the lesson currently open from a cover (Back coupling).
    private String originLessonId;
    private String originTrackId;
    private Rect originBounds;
    // Reader-expand runtime state (not persisted: bitmaps do not belong
    // in a Bundle; selection/scroll/origin bounds below do).
    private ReaderExpand.Snapshot originSnapshot;
    private int learnScrollY = 0;
    private ReaderExpand.State expandState = ReaderExpand.State.IDLE;
    // Qatar topic swap: last hero topic (and its art) per surface, so a
    // swap fires only when the subject changes; same-topic re-entry is
    // the settled hold. Persisted so rotation/process death cannot
    // replay a swap for the topic already showing.
    private final java.util.Map<String, String> heroTopics = new java.util.HashMap<>();
    private final java.util.Map<String, String> heroTopicArt = new java.util.HashMap<>();
    private static final String[] HERO_SURFACES = {"home", "home-cover", "learn"};

    PilotFlowController flow() { return flow; }
    boolean pilotActive() { return flow.step() != PilotFlowController.Step.LIBRARY; }

    String restoredTrackId() {
        if (strip != null) {
            CoverStripView.Cover c = strip.coverAt(strip.focusedIndex());
            if (c != null) return c.id;
        }
        return pendingTrackId;
    }

    int restoredScrollPx() { return strip != null ? strip.scrollOffsetPx() : pendingScroll; }
    int restoredIndex() { return strip != null ? strip.focusedIndex() : pendingIndex; }
    Rect originBounds() { return originBounds == null ? null : new Rect(originBounds); }
    String originLessonId() { return originLessonId; }
    String originTrackId() { return originTrackId; }
    ReaderExpand.Snapshot originSnapshot() { return originSnapshot; }
    int learnScrollY() { return learnScrollY; }
    ReaderExpand.State expandState() { return expandState; }
    void setExpandState(ReaderExpand.State state) {
        expandState = state == null ? ReaderExpand.State.IDLE : state;
    }
    CoverStripView strip() { return strip; }
    java.util.List<LearnCoverBinding.Entry> entries() { return entries; }

    /**
     * LearnHub catalogue: Netflix strip fed real track entries. Focus/scroll
     * restore from route state (matched by track id), else the caller's
     * initial index (expanded/next-lesson track). The caller adds layout
     * params; this adds the strip to {@code parent}.
     */
    CoverStripView bindLearnLibrary(android.content.Context ctx, ViewGroup parent,
            java.util.List<LearnCoverBinding.Entry> nextEntries, int initialIndex,
            int coverTargetWidthPx, LearnListener listener) {
        entries = nextEntries == null ? java.util.Collections.emptyList() : nextEntries;
        strip = new CoverStripView(ctx);
        strip.setTag("learn.cover-strip");
        int index = initialIndex;
        int scroll = 0;
        Bundle saved = routes.restore("learn");
        if (saved != null) {
            int byTrack = LearnCoverBinding.indexOfTrack(entries,
                    saved.getString(KEY_COVER_TRACK, ""));
            if (byTrack >= 0) index = byTrack;
            else if (saved.containsKey(KEY_COVER_INDEX)) index = saved.getInt(KEY_COVER_INDEX, index);
            scroll = saved.getInt(KEY_COVER_SCROLL, 0);
        } else if (pendingIndex >= 0 || !pendingTrackId.isEmpty()) {
            int byTrack = LearnCoverBinding.indexOfTrack(entries, pendingTrackId);
            index = byTrack >= 0 ? byTrack : pendingIndex;
            scroll = pendingScroll;
        }
        java.util.List<CoverStripView.Cover> covers = new java.util.ArrayList<>();
        for (LearnCoverBinding.Entry e : entries) covers.add(e.toCover(ctx, coverTargetWidthPx));
        strip.setCovers(covers, index, scroll);
        strip.setListener(new CoverStripView.Listener() {
            @Override public void onCoverFocused(int i) {
                rememberSelection(i);
                if (listener != null && i >= 0 && i < entries.size()) {
                    listener.onCoverFocused(entries.get(i));
                }
            }
            @Override public void onCoverTapped(int i, Rect bounds) {
                if (i < 0 || i >= entries.size()) return;
                rememberSelection(i);
                saveRoute("learn");
                LearnCoverBinding.Entry entry = entries.get(i);
                if (listener == null) return;
                CoverStripView.Cover cover = strip.coverAt(i);
                if (entry.openableLessonId() != null) {
                    listener.onOpenLesson(entry, bounds,
                            cover == null ? null : cover.bitmap);
                }
                else listener.onExpandTrack(entry);
            }
        });
        parent.addView(strip);
        return strip;
    }

    private void rememberSelection(int index) {
        pendingIndex = index;
        pendingScroll = strip == null ? pendingScroll : strip.scrollOffsetPx();
        if (index >= 0 && index < entries.size()) pendingTrackId = entries.get(index).trackId;
    }

    /** Record that {@code lessonId} was opened from a cover at these screen bounds. */
    void recordOrigin(String lessonId, String trackId, Rect boundsOnScreen) {
        originLessonId = lessonId;
        originTrackId = trackId;
        originBounds = boundsOnScreen == null ? null : new Rect(boundsOnScreen);
        if (trackId != null && !trackId.isEmpty()) pendingTrackId = trackId;
    }

    /**
     * Record a cover tap for the reader expand: exact origin bounds, the
     * cover snapshot the overlay will draw (existing photo bitmap, or
     * typographic data when the track photo is flagged), and the Learn
     * page scroll Back must restore. Selection/scroll of the strip are
     * already remembered by the tap handler.
     */
    void recordOrigin(LearnCoverBinding.Entry entry,
                      android.graphics.Bitmap coverBitmap,
                      Rect boundsOnScreen, int pageScrollY) {
        if (entry == null) return;
        recordOrigin(entry.openableLessonId(), entry.trackId, boundsOnScreen);
        // Photographic expand: a track with an approved photo must not
        // expand as a flat typographic surface because the strip decode
        // came back null; retry the same existing photo at origin width.
        android.graphics.Bitmap bitmap = coverBitmap;
        if ((bitmap == null || bitmap.isRecycled()) && entry.photoRes != 0
                && strip != null) {
            bitmap = AssetPhoto.loadResourceBitmap(strip.getContext(),
                    entry.photoRes,
                    boundsOnScreen == null ? 0 : boundsOnScreen.width());
        }
        originSnapshot = new ReaderExpand.Snapshot(bitmap, entry.num,
                entry.title,
                strip == null ? entry.subtitle()
                        : entry.subtitle(strip.getContext()),
                entry.progressLabel(),
                entry.totalLessons == 0 ? 0f
                        : (float) entry.proficient / entry.totalLessons);
        // Gallery scatter stills are the real neighbouring covers.
        if (strip != null) {
            int idx = LearnCoverBinding.indexOfTrack(entries, entry.trackId);
            if (idx >= 0) originSnapshot.related = strip.relatedCovers(idx);
        }
        learnScrollY = Math.max(0, pageScrollY);
        expandState = ReaderExpand.State.IDLE;
    }

    void clearOrigin() {
        originLessonId = null;
        originTrackId = null;
        originBounds = null;
        originSnapshot = null;
        expandState = ReaderExpand.State.IDLE;
    }

    /** True when Back from the showing lesson belongs to a cover origin
     *  (peek only; the animated reverse clears the origin on landing,
     *  the instant path clears it in consumeBackToLearn). */
    boolean hasCoverOrigin(String page, String lessonId) {
        return "lesson".equals(page) && originLessonId != null
                && originLessonId.equals(lessonId);
    }

    /**
     * Back coupling: true exactly when the showing lesson is the one opened
     * from a cover, so MainActivity returns to showPage("learn") and the
     * re-rendered strip restores the selected track/scroll. Consumes the
     * origin; any other Back falls through to history/parent unchanged.
     */
    boolean consumeBackToLearn(String page, String lessonId) {
        if (!"lesson".equals(page) || originLessonId == null
                || !originLessonId.equals(lessonId)) return false;
        if (originTrackId != null && !originTrackId.isEmpty()) pendingTrackId = originTrackId;
        clearOrigin();
        return true;
    }

    /** Reader scene: flat board, TalkBack lanes wired, settled at once.
     *  The Planets dome timeline, neighbour peek and photo underlay are
     *  deleted, not bypassed (P1-05). */
    ScenePitchView bindReaderScene(android.content.Context ctx, ViewGroup parent,
            BoardState board, ScenePitchView.LaneListener listener) {
        ScenePitchView scene = new ScenePitchView(ctx);
        scene.setTag("lesson.reader-scene");
        scene.setMinimumHeight(Math.round(300f
                * ctx.getResources().getDisplayMetrics().density));
        scene.setBoard(board);
        scene.setLaneListener(lane -> {
            BoardState cur = flow.board() == null ? board : flow.board();
            flow.advance(cur.withChoice(lane)); // gate: reveal unreachable before commit
            listener.onLaneChosen(lane);
        });
        parent.addView(scene);
        settleSceneBoard(scene);
        return scene;
    }

    /** The flat board settles instantly; no camera ride (P1-05). */
    static void settleSceneBoard(ScenePitchView scene) {
        if (scene != null) scene.setCameraFraction(1f);
    }

    /** HomeHub Qatar hero swap: foreground mask uncovers, chrome anchored.
     *  No hard TypeCadence reveal on top of the feathered mask: type
     *  inside the mask uncovers with the photo front. */
    void heroSwap(MaskRevealView mask, View incoming) {
        mask.setDirection(MaskRevealView.Direction.LEFT_TO_RIGHT);
        mask.setFraction(0f);
        mask.reveal(MotionTokens.HERO_SWAP_MS, null);
    }

    /** Previous topic art for a surface (drawable res name or MockUi photo name), or "". */
    String previousHeroArt(String surface) {
        String art = heroTopicArt.get(surface);
        return art == null ? "" : art;
    }

    /** True when this surface's hero topic differs from the one showing. */
    boolean heroTopicChanged(String surface, String topicKey) {
        return HeroTopicSwap.shouldSwap(heroTopics.get(surface), topicKey);
    }

    /**
     * Topic-keyed Qatar swap: on a topic change the incoming hero is
     * uncovered through the feathered mask (850ms) over the outgoing
     * topic's hero and its type cadences in; on the same topic the
     * hero is settled immediately (hold, no replay). Records the new
     * topic/art either way. {@code stack} settles (outgoing layer
     * dropped) when the mask lands. Returns true when a swap ran.
     */
    boolean heroSwapTopic(String surface, String topicKey, String art,
                          HeroTopicSwap.Stack stack, View incomingType) {
        boolean swap = heroTopicChanged(surface, topicKey);
        if (topicKey != null && !topicKey.isEmpty()) heroTopics.put(surface, topicKey);
        if (art != null && !art.isEmpty()) heroTopicArt.put(surface, art);
        if (!swap) {
            HeroTopicSwap.settle(stack);
            return false;
        }
        stack.mask.setFraction(0f);
        stack.mask.reveal(MotionTokens.HERO_SWAP_MS, () -> HeroTopicSwap.settle(stack));
        if (incomingType != null) TypeCadence.reveal(Arrays.asList(incomingType));
        return true;
    }

    /** Inside Run scene Back: exact reverse step, only while the scene shows.
        Library/lesson Back is consumeBackToLearn + page history, never this. */
    boolean onPilotBack() {
        if (!pilotActive()) return false;
        boolean moved = flow.back();
        if (moved && strip != null
                && flow.step() == PilotFlowController.Step.LIBRARY) {
            Bundle saved = routes.restore("learn");
            if (saved != null) strip.restoreScroll(
                    saved.getInt(KEY_COVER_INDEX, 0),
                    saved.getInt(KEY_COVER_SCROLL, 0));
            strip.setExpandFraction(0f);
        }
        return moved;
    }

    void saveRoute(String route) {
        // Only the Learn route owns strip state; snapshotting it under every
        // route key (previous slice) let a stale copy shadow the real one.
        if (!"learn".equals(route) || strip == null) return;
        rememberSelection(strip.focusedIndex());
        Bundle b = new Bundle();
        b.putInt(KEY_COVER_INDEX, pendingIndex);
        b.putInt(KEY_COVER_SCROLL, pendingScroll);
        b.putString(KEY_COVER_TRACK, pendingTrackId);
        routes.save(route, b);
    }

    Bundle restoreRoute(String route) { return routes.restore(route); }

    void savePilot(Bundle out) {
        out.putBundle(KEY_PILOT, flow.save());
        if (strip != null) rememberSelection(strip.focusedIndex());
        out.putInt(KEY_COVER_INDEX, pendingIndex);
        out.putInt(KEY_COVER_SCROLL, pendingScroll);
        out.putString(KEY_COVER_TRACK, pendingTrackId);
        for (String surface : HERO_SURFACES) {
            String topic = heroTopics.get(surface);
            if (topic != null) out.putString("pilot_hero_topic." + surface, topic);
            String art = heroTopicArt.get(surface);
            if (art != null) out.putString("pilot_hero_art." + surface, art);
        }
        if (originLessonId != null) {
            out.putString(KEY_ORIGIN_LESSON, originLessonId);
            if (originBounds != null) out.putString(KEY_ORIGIN_BOUNDS,
                    originBounds.flattenToString());
            out.putInt(KEY_LEARN_SCROLL_Y, learnScrollY);
        }
    }

    void restorePilot(Bundle in) {
        if (in == null) return;
        flow.restore(in.getBundle(KEY_PILOT));
        // Keep selection as pending: restore runs before renderLearn rebuilds
        // the strip, so applying it to a (stale or absent) strip would lose it.
        pendingIndex = in.getInt(KEY_COVER_INDEX, -1);
        pendingScroll = in.getInt(KEY_COVER_SCROLL, 0);
        pendingTrackId = in.getString(KEY_COVER_TRACK, "");
        originLessonId = in.getString(KEY_ORIGIN_LESSON);
        learnScrollY = in.getInt(KEY_LEARN_SCROLL_Y, 0);
        // Snapshot/bitmap are runtime-only: after recreate the reader is
        // settled and Back uses the instant coupled return.
        originSnapshot = null;
        expandState = ReaderExpand.State.IDLE;
        String flat = in.getString(KEY_ORIGIN_BOUNDS);
        originBounds = flat == null ? null : Rect.unflattenFromString(flat);
        originTrackId = pendingTrackId.isEmpty() ? null : pendingTrackId;
        for (String surface : HERO_SURFACES) {
            String topic = in.getString("pilot_hero_topic." + surface);
            if (topic != null) heroTopics.put(surface, topic);
            String art = in.getString("pilot_hero_art." + surface);
            if (art != null) heroTopicArt.put(surface, art);
        }
        Bundle b = new Bundle();
        b.putInt(KEY_COVER_INDEX, pendingIndex);
        b.putInt(KEY_COVER_SCROLL, pendingScroll);
        b.putString(KEY_COVER_TRACK, pendingTrackId);
        routes.save("learn", b);
    }
}
