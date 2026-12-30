package com.pitchcraft.coach.tracking;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the bundled IDSSE teaching samples (assets/tracking/idsse): for each of the seven
 * matches, the match metadata and one 10-second frame window of its positions. Parsing is done
 * by {@link IdsseParser}; the caller opens the streams, so this class has no Android dependency.
 *
 * <p>A sample is a window, not a match: see each match's sidecar JSON for the source, licence,
 * hashes and the exact transform. Attribution must travel with any output that uses it.
 */
public final class IdsseTeachingSample {

    public static final String LICENCE = "CC BY 4.0";
    public static final String ATTRIBUTION = TrackingLicences.IDSSE.attribution;

    /** match id -> {first frame, last frame}; frame numbers (DFL N) are inclusive. */
    private static final Map<String, long[]> WINDOWS;

    static {
        Map<String, long[]> w = new LinkedHashMap<>();
        w.put("DFL-MAT-J03WMX", new long[]{11500, 11749});
        w.put("DFL-MAT-J03WN1", new long[]{11556, 11805});
        w.put("DFL-MAT-J03WOH", new long[]{11460, 11709});
        w.put("DFL-MAT-J03WOY", new long[]{11481, 11730});
        w.put("DFL-MAT-J03WPY", new long[]{11475, 11724});
        w.put("DFL-MAT-J03WQQ", new long[]{11492, 11741});
        w.put("DFL-MAT-J03WR9", new long[]{11491, 11740});
        WINDOWS = Collections.unmodifiableMap(w);
    }

    public static final class Loaded {
        public final IdsseParser.MatchMeta meta;
        public final List<TrackingFrame> frames;

        Loaded(IdsseParser.MatchMeta meta, List<TrackingFrame> frames) {
            this.meta = meta;
            this.frames = frames;
        }
    }

    private IdsseTeachingSample() {
    }

    /** The sampled match ids, in sample order. */
    public static List<String> matchIds() {
        return Collections.unmodifiableList(new ArrayList<>(WINDOWS.keySet()));
    }

    /** First and last frame number kept for {@code matchId}. Throws for an id that is not sampled. */
    public static long[] window(String matchId) {
        long[] w = WINDOWS.get(matchId);
        if (w == null) throw new IllegalArgumentException("no IDSSE teaching sample for " + matchId);
        return w.clone();
    }

    public static Loaded load(String matchId, InputStream matchInformation, InputStream positions) throws Exception {
        long[] w = window(matchId);
        IdsseParser.MatchMeta meta = IdsseParser.parseMatchInformation(readUtf8(matchInformation));
        if (!matchId.equals(meta.matchId)) {
            throw new IllegalArgumentException("IDSSE sample is for " + meta.matchId + ", expected " + matchId);
        }
        IdsseParser.PositionsResult result = IdsseParser.parsePositions(positions, meta, w[0], w[1]);
        return new Loaded(meta, result.frames);
    }

    private static String readUtf8(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
