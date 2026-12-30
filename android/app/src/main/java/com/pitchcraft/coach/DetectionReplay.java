package com.pitchcraft.coach;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Detector output -> replay clip. Tracks are placed on the pitch with the calibrated corners, and written as
 * trequo.tracking-clip/1 JSON that PitchReplayClip.parse validates. Team sides are not known from detections,
 * so every track has role "unknown". Pure logic, no Android, except {@link #loadStored}.
 */
final class DetectionReplay {
    static final String STORED_FILE = "detected-clip.json";
    static final String SWAP_FILE = "detected-clip.swapped";
    static final String SOURCE = "Detected from video: RF-DETR Small INT8 on device, unverified against ground truth";
    private static final double HALF_LENGTH_M = PitchReplayClip.PITCH_LENGTH_M / 2.0;
    private static final double HALF_WIDTH_M = PitchReplayClip.PITCH_WIDTH_M / 2.0;

    private DetectionReplay() { }

    /** A tracked person in one sample: id, box in frame pixels, and the torso colour (null if unknown). */
    static final class Track {
        final int id;
        final double[] box;
        final double[] colour;

        Track(int id, double[] box, double[] colour) {
            this.id = id;
            this.box = box;
            this.colour = colour;
        }
    }

    /** One analysed sample: its index in the clip (also the frame number) and the tracks visible in it. */
    static final class Frame {
        final int index;
        final List<Track> tracks;

        Frame(int index, List<Track> tracks) {
            this.index = index;
            this.tracks = tracks;
        }
    }

    /** Masks the detections to the pitch and advances the tracker by one sample. No colours: all roles unknown. */
    static Frame frame(DetectionPipeline.State state, int index, List<DetectorPrePost.Det> dets,
                       PitchCornerCalibration pitch, int frameW, int frameH) {
        return frame(state, index, dets, null, pitch, frameW, frameH);
    }

    /**
     * Masks the detections to the pitch and advances the tracker by one sample. colours runs parallel to dets
     * (torso colour per detection, null entries allowed). Each track takes the colour of the detection it
     * overlaps most (IoU at least 0.3).
     */
    static Frame frame(DetectionPipeline.State state, int index, List<DetectorPrePost.Det> dets,
                       List<double[]> colours, PitchCornerCalibration pitch, int frameW, int frameH) {
        List<Object[]> visible = DetectionPipeline.processFrame(state, dets, pitch, frameW, frameH);
        List<Track> tracks = new ArrayList<>();
        for (Object[] v : visible) {
            double[] box = (double[]) v[1];
            double[] colour = null;
            if (colours != null) {
                double best = 0.3;
                for (int i = 0; i < dets.size(); i++) {
                    double iou = TrackerBoxKalman.iou(box, dets.get(i).box);
                    if (iou >= best) {
                        best = iou;
                        colour = colours.get(i);
                    }
                }
            }
            tracks.add(new Track((Integer) v[0], box, colour));
        }
        return new Frame(index, tracks);
    }

    /**
     * Role per track id: "home", "away", "referee" (outlier colour) or "unknown". Labels come from one
     * two-team split over every colour in the clip; each track takes the label it had most often.
     * Which cluster is home is arbitrary: the clip does not say, and the coach has to confirm it.
     */
    static java.util.Map<Integer, String> roles(List<Frame> frames) {
        List<double[]> colours = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        for (Frame f : frames) {
            for (Track t : f.tracks) {
                if (t.colour == null) continue;
                colours.add(t.colour);
                ids.add(t.id);
            }
        }
        int[] labels = TeamColours.assign(colours);
        java.util.Map<Integer, int[]> votes = new java.util.HashMap<>();
        for (int i = 0; i < labels.length; i++) {
            if (labels[i] == TeamColours.NONE) continue;
            votes.computeIfAbsent(ids.get(i), k -> new int[3])[labels[i]]++;
        }
        java.util.Map<Integer, String> roles = new java.util.HashMap<>();
        for (java.util.Map.Entry<Integer, int[]> e : votes.entrySet()) {
            int[] c = e.getValue();
            int best = 0;
            for (int k = 1; k < 3; k++) if (c[k] > c[best]) best = k;
            roles.put(e.getKey(), best == TeamColours.TEAM_A ? "home"
                    : best == TeamColours.TEAM_B ? "away" : "referee");
        }
        demoteTeamOverflow(frames, roles, votes);
        return roles;
    }

    /**
     * A team has 11 players, so a frame with more than 11 tracks in one kit
     * colour holds a fragment, a duplicate or a mis-clustered keeper/referee
     * — not a 12th player. The clip gate refuses such frames outright, which
     * would lose the whole detected clip, so the least-supported track ids
     * in the overflowing frames (fewest colour votes for that team, then
     * highest id) are demoted to "unknown" (absent from the map) until every
     * frame fits. Their positions stay in the clip; only the team claim is
     * withdrawn, consistently for the whole track.
     */
    private static void demoteTeamOverflow(List<Frame> frames,
                                           java.util.Map<Integer, String> roles,
                                           java.util.Map<Integer, int[]> votes) {
        for (String team : new String[] {"home", "away"}) {
            int label = "home".equals(team) ? TeamColours.TEAM_A : TeamColours.TEAM_B;
            while (true) {
                java.util.Set<Integer> overflowing = new java.util.HashSet<>();
                for (Frame f : frames) {
                    List<Integer> inFrame = new ArrayList<>();
                    for (Track t : f.tracks) {
                        if (team.equals(roles.get(t.id)) && !inFrame.contains(t.id)) {
                            inFrame.add(t.id);
                        }
                    }
                    if (inFrame.size() > PitchReplayClip.MAX_PER_TEAM_PER_FRAME) {
                        overflowing.addAll(inFrame);
                    }
                }
                if (overflowing.isEmpty()) break;
                int victim = -1;
                int victimVotes = Integer.MAX_VALUE;
                for (int id : overflowing) {
                    int[] c = votes.get(id);
                    int support = c == null ? 0 : c[label];
                    if (support < victimVotes || (support == victimVotes && id > victim)) {
                        victim = id;
                        victimVotes = support;
                    }
                }
                roles.remove(victim);
            }
        }
    }

    /**
     * Serialises the frames. Frame i is at time i / fps seconds. A track's position is its foot point mapped
     * to pitch metres and centred on the halfway line. Frames without tracks are left out, and the indices of
     * the rest are kept.
     */
    static String toClipJson(List<Frame> frames, PitchCornerCalibration pitch, int frameW, int frameH, double fps) {
        if (!(fps > 0)) throw new IllegalArgumentException("fps must be positive");
        int nFrames = 0;
        for (Frame f : frames) nFrames = Math.max(nFrames, f.index + 1);
        StringBuilder sb = new StringBuilder(4096);
        sb.append('{');
        sb.append("\"contract\":\"").append(PitchReplayClip.CONTRACT).append("\",");
        sb.append("\"fromContract\":\"").append(PitchReplayClip.FROM_CONTRACT).append("\",");
        sb.append("\"formatVersion\":").append(PitchReplayClip.FORMAT_VERSION).append(',');
        sb.append("\"fps\":").append(num(fps)).append(',');
        sb.append("\"nFrames\":").append(nFrames).append(',');
        sb.append("\"pitch\":{\"length\":").append(num(PitchReplayClip.PITCH_LENGTH_M))
                .append(",\"width\":").append(num(PitchReplayClip.PITCH_WIDTH_M)).append("},");
        sb.append("\"homeAttacks\":null,");
        sb.append("\"source\":\"").append(SOURCE).append("\",");
        sb.append("\"sourceVideo\":null,");
        sb.append("\"home\":{\"name\":\"Team A\",\"colour\":\"#E63946\"},");
        sb.append("\"away\":{\"name\":\"Team B\",\"colour\":\"#2A6FDB\"},");
        sb.append("\"segments\":[{\"startFrame\":0,\"endFrame\":").append(Math.max(0, nFrames - 1))
                .append(",\"usable\":true,\"reason\":null}],");
        sb.append("\"frames\":[");
        boolean firstFrame = true;
        java.util.Map<Integer, String> roles = roles(frames);
        for (Frame f : frames) {
            List<String> tracks = new ArrayList<>();
            for (Track t : f.tracks) {
                double[] b = t.box;
                double[] p = pitch.frameToPitch(((b[0] + b[2]) / 2.0) / frameW, b[3] / frameH);
                if (p == null || !pitch.containsFramePoint(((b[0] + b[2]) / 2.0) / frameW, b[3] / frameH)) continue;
                double x = p[0] - HALF_LENGTH_M;
                double y = p[1] - HALF_WIDTH_M;
                String role = roles.getOrDefault(t.id, "unknown");
                tracks.add("{\"id\":" + t.id + ",\"role\":\"" + role + "\",\"x\":" + num(x)
                        + ",\"y\":" + num(y) + ",\"observed\":true}");
            }
            if (tracks.isEmpty()) continue;
            if (!firstFrame) sb.append(',');
            firstFrame = false;
            sb.append("{\"frame\":").append(f.index).append(",\"t\":").append(num(f.index / fps))
                    .append(",\"tracks\":[").append(String.join(",", tracks)).append("]}");
        }
        sb.append("]}");
        return sb.toString();
    }

    /** Writes the clip to dir/STORED_FILE, replacing any earlier one. Validates it with the clip parser first. */
    static void store(File dir, String json) throws IOException {
        PitchReplayClip.parse(json);
        File tmp = new File(dir, STORED_FILE + ".part");
        Files.write(tmp.toPath(), json.getBytes(StandardCharsets.UTF_8));
        if (!tmp.renameTo(new File(dir, STORED_FILE))) {
            throw new IOException("could not replace " + STORED_FILE);
        }
    }

    /** The stored detected clip, or null when there is none or it no longer parses. Team swap is applied. */
    static PitchReplayClip.Clip loadStored(File dir) {
        File f = new File(dir, STORED_FILE);
        if (!f.isFile()) return null;
        try {
            String json = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            if (isSwapped(dir)) json = swapRoles(json);
            return PitchReplayClip.parse(json);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** True when a detected clip is stored, so the swap control has something to act on. */
    static boolean hasStored(File dir) {
        return new File(dir, STORED_FILE).isFile();
    }

    /** Whether the coach has swapped home and away for the stored clip. */
    static boolean isSwapped(File dir) {
        return new File(dir, SWAP_FILE).isFile();
    }

    /** Flips the home/away choice for the stored clip. Only the flag file changes; the clip is not rewritten. */
    static void toggleSwap(File dir) throws IOException {
        File f = new File(dir, SWAP_FILE);
        if (f.isFile()) {
            if (!f.delete()) throw new IOException("could not clear " + SWAP_FILE);
        } else {
            Files.write(f.toPath(), new byte[0]);
        }
    }

    /** Exchanges the "home" and "away" track roles in clip JSON. Other text is left as it is. */
    static String swapRoles(String json) {
        String marker = "\"role\":\"";
        StringBuilder out = new StringBuilder(json.length());
        int at = 0;
        while (true) {
            int i = json.indexOf(marker, at);
            if (i < 0) {
                out.append(json, at, json.length());
                break;
            }
            int start = i + marker.length();
            out.append(json, at, start);
            if (json.startsWith("home\"", start)) {
                out.append("away\"");
                at = start + "home\"".length();
            } else if (json.startsWith("away\"", start)) {
                out.append("home\"");
                at = start + "away\"".length();
            } else {
                at = start;
            }
        }
        return out.toString();
    }

    private static String num(double v) {
        return String.format(Locale.US, "%.3f", v);
    }
}
