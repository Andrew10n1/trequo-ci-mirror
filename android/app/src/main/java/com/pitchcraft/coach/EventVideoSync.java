package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Event-to-video sync (audit item 3, 10 Dec 2026): the two directions between a
 * StatsBomb event's match clock and a video player's clock.
 *
 * <p>What was already there: {@link StudySession#videoMsForEvent} and
 * {@link StudyOverlayActivity}'s seek already map an event to a video position
 * through the session's {@code kickoffOffsetMs} (0 = the video starts at
 * kick-off). What was missing was the other direction — a video position back
 * to the event happening then — and any record of whether the offset was ever
 * actually calibrated. This class adds both, as pure Java over the same rule:
 * {@code videoMs = kickoffOffsetMs + matchMs}, where {@code matchMs} is the
 * event's minute/second (StatsBomb minutes already count within the period,
 * so period 2 needs no extra offset).
 *
 * <p>Honest limit, stated in code and on screen: a YouTube or clip video
 * almost never starts at kick-off, so an uncalibrated offset of 0 is a guess,
 * not a sync. Nothing here guesses: {@link Calibration} records whether the
 * offset was set by the coach tapping "this is kick-off" while the video
 * played, and callers must show "not calibrated — set the kick-off point"
 * until it is. A seek with an uncalibrated offset still uses offset 0 (the
 * session's existing behaviour) but the sync layer reports it as
 * uncalibrated, so the screen never presents it as aligned.
 *
 * <p>Pure Java except for the JSON calibration record, which is stored under
 * {@link #KEY} in the same {@link KeyValueStore} as the rest of the app.
 * JSON reads use {@code opt()} + {@code instanceof} checks, never bare
 * {@code optString} on a possibly-null field (on Android that reads the
 * literal string "null").
 */
final class EventVideoSync {

    /** Calibration records: one per match + video. */
    static final String KEY = "event.video.sync.v1";

    /** How far, in seconds, a video position may be from an event and still count as "at" it. */
    static final int DEFAULT_TOLERANCE_SECONDS = 10;

    /** One calibration: the video position of minute 0, set by the coach. */
    static final class Calibration {
        final long matchId;
        final String videoId;
        /** Video position (ms) of match minute 0. */
        final long offsetMs;
        final long calibratedAtMs;
        /** Video position the coach was at when they tapped "this is kick-off". */
        final long videoMsAtCalibration;

        Calibration(long matchId, String videoId, long offsetMs, long calibratedAtMs,
                    long videoMsAtCalibration) {
            this.matchId = matchId;
            this.videoId = videoId == null ? "" : videoId;
            this.offsetMs = Math.max(0, offsetMs);
            this.calibratedAtMs = calibratedAtMs;
            this.videoMsAtCalibration = Math.max(0, videoMsAtCalibration);
        }
    }

    private EventVideoSync() {
    }

    /** Match-clock milliseconds of an event (minute/second, period already counted). */
    static long matchMs(StatsBombStore.Event e) {
        if (e == null) return 0;
        return Math.max(0, e.minute) * 60_000L + Math.max(0, e.second) * 1_000L;
    }

    /**
     * Video position of an event: the kick-off offset plus its match clock.
     * The offset must come from a {@link Calibration} (or the session's
     * kickoffOffsetMs); callers pass 0 only when they also report uncalibrated.
     */
    static long eventVideoMs(StatsBombStore.Event e, long kickoffOffsetMs) {
        return Math.max(0, kickoffOffsetMs) + matchMs(e);
    }

    /** Match-clock milliseconds at a video position, undoing the offset. */
    static long matchMsAtVideoMs(long videoMs, long kickoffOffsetMs) {
        return Math.max(0, videoMs - Math.max(0, kickoffOffsetMs));
    }

    /** Whole match minute at a video position, or 0 before kick-off. */
    static int minuteAtVideoMs(long videoMs, long kickoffOffsetMs) {
        return (int) (matchMsAtVideoMs(videoMs, kickoffOffsetMs) / 60_000L);
    }

    /**
     * The event happening at a video position: the closest event by match clock
     * within {@code toleranceSeconds} either side, earliest on a tie. Null when
     * there is no event that close — never the nearest event regardless of
     * distance, which would present a wrong moment as the moment.
     */
    static StatsBombStore.Event nearestEvent(List<StatsBombStore.Event> events,
                                             long videoMs, long kickoffOffsetMs,
                                             int toleranceSeconds) {
        if (events == null) return null;
        long at = matchMsAtVideoMs(videoMs, kickoffOffsetMs);
        long toleranceMs = Math.max(0, toleranceSeconds) * 1_000L;
        StatsBombStore.Event best = null;
        long bestGap = Long.MAX_VALUE;
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            long gap = Math.abs(matchMs(e) - at);
            if (gap <= toleranceMs && gap < bestGap) {
                bestGap = gap;
                best = e;
            }
        }
        return best;
    }

    /**
     * Index of the event happening at a video position — the "now playing"
     * highlight (M5, 12 Dec 2026). Same rule as {@link #nearestEvent} but
     * returns the list index the pitch and timeline highlight by, or -1 when
     * no event is within the tolerance: the highlight goes dark rather than
     * lighting the wrong moment. Polling callers compare with the previous
     * index so a seek, a pause and steady playback all land on the same
     * answer, and the views only redraw when the moment actually changes.
     */
    static int currentEventIndex(List<StatsBombStore.Event> events,
                                 long videoMs, long kickoffOffsetMs,
                                 int toleranceSeconds) {
        if (events == null) return -1;
        long at = matchMsAtVideoMs(videoMs, kickoffOffsetMs);
        long toleranceMs = Math.max(0, toleranceSeconds) * 1_000L;
        int best = -1;
        long bestGap = Long.MAX_VALUE;
        for (int i = 0; i < events.size(); i++) {
            StatsBombStore.Event e = events.get(i);
            if (e == null) continue;
            long gap = Math.abs(matchMs(e) - at);
            if (gap <= toleranceMs && gap < bestGap) {
                bestGap = gap;
                best = i;
            }
        }
        return best;
    }

    /** Every event within the tolerance of a video position, in match order. */
    static List<StatsBombStore.Event> eventsNearVideoMs(List<StatsBombStore.Event> events,
                                                        long videoMs, long kickoffOffsetMs,
                                                        int toleranceSeconds) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        if (events == null) return out;
        long at = matchMsAtVideoMs(videoMs, kickoffOffsetMs);
        long toleranceMs = Math.max(0, toleranceSeconds) * 1_000L;
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            if (Math.abs(matchMs(e) - at) <= toleranceMs) out.add(e);
        }
        return out;
    }

    /**
     * Records a calibration: the coach tapped "this is kick-off" while the video
     * was at {@code videoMsNow}, so that position IS minute 0. Replaces any
     * earlier calibration for the same match + video. Returns the record, or
     * null when the store write could not be read back.
     */
    static Calibration calibrate(KeyValueStore store, long matchId, String videoId,
                                 long videoMsNow, long nowMs) {
        if (store == null) return null;
        List<Calibration> all = all(store);
        for (int i = all.size() - 1; i >= 0; i--) {
            Calibration c = all.get(i);
            if (c.matchId == matchId && c.videoId.equals(videoId == null ? "" : videoId)) {
                all.remove(i);
            }
        }
        Calibration c = new Calibration(matchId, videoId, videoMsNow, nowMs, videoMsNow);
        all.add(c);
        return write(store, all) ? c : null;
    }

    /** The calibration for a match + video, or null when it was never calibrated. */
    static Calibration calibrationFor(KeyValueStore store, long matchId, String videoId) {
        if (store == null) return null;
        String want = videoId == null ? "" : videoId;
        for (Calibration c : all(store)) {
            if (c.matchId == matchId && c.videoId.equals(want)) return c;
        }
        return null;
    }

    static boolean isCalibrated(KeyValueStore store, long matchId, String videoId) {
        return calibrationFor(store, matchId, videoId) != null;
    }

    /** The kick-off offset to use: the calibration's, or 0 when uncalibrated. */
    static long offsetFor(KeyValueStore store, long matchId, String videoId) {
        Calibration c = calibrationFor(store, matchId, videoId);
        return c == null ? 0 : c.offsetMs;
    }

    static List<Calibration> all(KeyValueStore store) {
        List<Calibration> out = new ArrayList<>();
        if (store == null) return out;
        try {
            String raw = store.get(KEY, "");
            if (raw == null || raw.trim().isEmpty()) return out;
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("calibrations");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                out.add(new Calibration(o.optLong("matchId", 0), str(o, "videoId"),
                        o.optLong("offsetMs", 0), o.optLong("calibratedAtMs", 0),
                        o.optLong("videoMsAtCalibration", 0)));
            }
        } catch (JSONException e) {
            return out;
        }
        return out;
    }

    private static boolean write(KeyValueStore store, List<Calibration> all) {
        try {
            JSONObject root = new JSONObject();
            root.put("v", 1);
            JSONArray arr = new JSONArray();
            for (Calibration c : all) {
                JSONObject o = new JSONObject();
                o.put("matchId", c.matchId);
                o.put("videoId", c.videoId);
                o.put("offsetMs", c.offsetMs);
                o.put("calibratedAtMs", c.calibratedAtMs);
                o.put("videoMsAtCalibration", c.videoMsAtCalibration);
                arr.put(o);
            }
            root.put("calibrations", arr);
            store.put(KEY, root.toString());
            // Read back: the calibration must be there, or the save did not land.
            for (Calibration saved : all(store)) {
                if (saved.matchId == all.get(all.size() - 1).matchId
                        && saved.videoId.equals(all.get(all.size() - 1).videoId)) return true;
            }
            return false;
        } catch (JSONException e) {
            return false;
        }
    }

    /** Null-safe string read: a JSON null reads as "", never the literal "null". */
    private static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        Object v = o.opt(key);
        return v instanceof String ? (String) v : "";
    }
}
