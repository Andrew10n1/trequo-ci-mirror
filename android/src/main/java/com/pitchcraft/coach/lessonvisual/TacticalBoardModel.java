package com.pitchcraft.coach.lessonvisual;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tactical board animation — pure change model (lane D). No Android imports.
 *
 * A board animation is keyframes of {@link PitchModel.Frame}. Between
 * keyframes, markers present in both interpolate (ease-in-out); markers only
 * in the later keyframe appear at that keyframe (no scale-from-zero, per
 * UiUxSpec ENTER_FROM_SCALE); arrows/zones/caption switch at keyframes so
 * the teaching point is never mid-blur.
 *
 * Reduced motion (UiUxSpec 16 Dec 2026): NOT fade-only. Playback becomes
 * STEP_THROUGH — instant cuts keyframe to keyframe, every instructional
 * change still shown, zero decorative interpolation. {@link Playback}
 * implements both modes; the Android view only renders {@link #sample}.
 */
public final class TacticalBoardModel {
    private TacticalBoardModel() {}

    public record Keyframe(long atMs, PitchModel.Frame frame) {
        public Keyframe { if (atMs < 0) throw new IllegalArgumentException("atMs >= 0"); }
    }

    public record BoardAnimation(String title, List<Keyframe> keyframes) {
        public BoardAnimation {
            if (title == null || title.isBlank() || title.length() > UiUxSpec.HEADLINE_MAX_CHARS)
                throw new IllegalArgumentException("title within headline budget");
            if (keyframes == null || keyframes.size() < 2)
                throw new IllegalArgumentException("need >=2 keyframes (before/after)");
            keyframes = List.copyOf(keyframes);
            if (keyframes.get(0).atMs() != 0) throw new IllegalArgumentException("first keyframe at 0ms");
            for (int i = 1; i < keyframes.size(); i++)
                if (keyframes.get(i).atMs() <= keyframes.get(i - 1).atMs())
                    throw new IllegalArgumentException("keyframes strictly increasing");
        }
        public long durationMs() { return keyframes.get(keyframes.size() - 1).atMs(); }
        public int keyframeCount() { return keyframes.size(); }

        /**
         * Frame at time t. Normal: interpolated. Reduced motion: snapped to
         * the latest keyframe at or before t (instant cut, change shown).
         */
        public PitchModel.Frame sample(long tMs, boolean reducedMotion) {
            long t = Math.max(0, Math.min(durationMs(), tMs));
            int i = segmentIndex(t);
            if (reducedMotion || i == keyframes.size() - 1) return keyframes.get(i).frame();
            Keyframe a = keyframes.get(i), b = keyframes.get(i + 1);
            double raw = (double) (t - a.atMs()) / (b.atMs() - a.atMs());
            if (raw <= 0) return a.frame();
            if (raw >= 1) return b.frame();
            double e = easeInOut(raw);
            List<PitchModel.Marker> markers = new ArrayList<>();
            for (PitchModel.Marker m : a.frame().markers()) {
                PitchModel.Marker target = b.frame().marker(m.id());
                markers.add(target == null ? m : m.movedTo(m.at().lerp(target.at(), e)));
            }
            // Arrows/zones/caption belong to the state being left until arrival,
            // then the new state's — the caption never describes a half-state.
            return new PitchModel.Frame(markers, a.frame().arrows(), a.frame().zones(), a.frame().caption());
        }

        /** Index of latest keyframe at or before t. */
        public int segmentIndex(long tMs) {
            int i = 0;
            while (i + 1 < keyframes.size() && keyframes.get(i + 1).atMs() <= tMs) i++;
            return i;
        }
        public long keyframeTime(int index) { return keyframes.get(index).atMs(); }
    }

    public static double easeInOut(double t) {
        double c = Math.max(0, Math.min(1, t));
        return c < 0.5 ? 2 * c * c : 1 - Math.pow(-2 * c + 2, 2) / 2;
    }
    public static double easeOut(double t) {
        double c = Math.max(0, Math.min(1, t));
        return 1 - Math.pow(1 - c, 3);
    }

    // ---- Change model: what actually changed between two frames ----------
    public record Move(String markerId, String label, double distanceM) {}
    public record Change(List<Move> moves, List<String> addedIds, List<String> removedIds,
                         boolean arrowsChanged, boolean captionChanged) {
        public boolean isEmpty() {
            return moves.isEmpty() && addedIds.isEmpty() && removedIds.isEmpty()
                && !arrowsChanged && !captionChanged;
        }
        /** Plain-words summary for captions / screen readers / Coach K feedback. */
        public String describe() {
            if (isEmpty()) return "No change.";
            StringBuilder sb = new StringBuilder();
            for (Move mv : moves)
                sb.append(mv.label()).append(" moves ")
                  .append(String.format("%.0f", mv.distanceM())).append(" m. ");
            if (!addedIds.isEmpty()) sb.append(addedIds.size()).append(" player(s) enter. ");
            if (!removedIds.isEmpty()) sb.append(removedIds.size()).append(" player(s) leave. ");
            return sb.toString().trim();
        }
    }

    /** Moves below this are jitter, not teaching points. */
    public static final double MIN_MOVE_M = 1.0;

    public static Change diff(PitchModel.Frame before, PitchModel.Frame after) {
        Map<String, PitchModel.Marker> b = new LinkedHashMap<>(), a = new LinkedHashMap<>();
        before.markers().forEach(m -> b.put(m.id(), m));
        after.markers().forEach(m -> a.put(m.id(), m));
        List<Move> moves = new ArrayList<>();
        List<String> added = new ArrayList<>(), removed = new ArrayList<>();
        for (var e : a.entrySet()) {
            PitchModel.Marker prev = b.get(e.getKey());
            if (prev == null) added.add(e.getKey());
            else {
                double d = prev.at().distanceM(e.getValue().at());
                if (d >= MIN_MOVE_M) moves.add(new Move(e.getKey(), e.getValue().label(), d));
            }
        }
        for (String id : b.keySet()) if (!a.containsKey(id)) removed.add(id);
        moves.sort((x, y) -> Double.compare(y.distanceM(), x.distanceM()));
        boolean captionChanged = !java.util.Objects.equals(before.caption(), after.caption());
        return new Change(List.copyOf(moves), List.copyOf(added), List.copyOf(removed),
            !before.arrows().equals(after.arrows()), captionChanged);
    }

    // ---- Playback state machine -------------------------------------------
    public enum PlayState { IDLE, PLAYING, PAUSED, FINISHED }

    /**
     * Drives a BoardAnimation. Normal mode: time advances with tick().
     * Reduced motion: play() does not animate — next()/previous() step
     * instantly between keyframes and the final state is always reachable.
     * Either way the instructional change is shown; nothing fades away.
     */
    public static final class Playback {
        private final BoardAnimation anim;
        private final boolean reducedMotion;
        private PlayState state = PlayState.IDLE;
        private long positionMs = 0;
        private int keyframeIndex = 0;

        public Playback(BoardAnimation anim, boolean reducedMotion) {
            this.anim = anim; this.reducedMotion = reducedMotion;
        }
        public PlayState state() { return state; }
        public boolean reducedMotion() { return reducedMotion; }
        public UiUxSpec.Presentation presentation() {
            return UiUxSpec.presentation(reducedMotion, UiUxSpec.MotionKind.INSTRUCTIONAL);
        }
        public long positionMs() { return reducedMotion ? anim.keyframeTime(keyframeIndex) : positionMs; }
        public int keyframeIndex() {
            return reducedMotion ? keyframeIndex : anim.segmentIndex(positionMs);
        }
        public PitchModel.Frame currentFrame() { return anim.sample(positionMs(), reducedMotion); }

        /** Normal: start/resume animation. Reduced: no-op animation — stays stepped (use next()). */
        public void play() {
            if (reducedMotion) { // step-through only; never auto-advance, never fade
                state = keyframeIndex >= anim.keyframeCount() - 1 ? PlayState.FINISHED : PlayState.PAUSED;
                return;
            }
            if (state == PlayState.FINISHED) positionMs = 0;
            state = PlayState.PLAYING;
        }
        public void pause() { if (state == PlayState.PLAYING) state = PlayState.PAUSED; }

        /** Advance clock (normal mode only). Returns true while still playing. */
        public boolean tick(long deltaMs) {
            if (reducedMotion || state != PlayState.PLAYING) return false;
            positionMs = Math.min(anim.durationMs(), positionMs + Math.max(0, deltaMs));
            if (positionMs >= anim.durationMs()) { state = PlayState.FINISHED; return false; }
            return true;
        }

        /** Instant cut to next keyframe — the reduced-motion "play". Also valid paused. */
        public boolean next() {
            int i = keyframeIndex();
            if (i >= anim.keyframeCount() - 1) { state = PlayState.FINISHED; return false; }
            keyframeIndex = i + 1;
            positionMs = anim.keyframeTime(keyframeIndex);
            state = keyframeIndex >= anim.keyframeCount() - 1 ? PlayState.FINISHED : PlayState.PAUSED;
            return true;
        }
        public boolean previous() {
            int i = keyframeIndex();
            if (i <= 0) return false;
            keyframeIndex = i - 1;
            positionMs = anim.keyframeTime(keyframeIndex);
            state = PlayState.PAUSED;
            return true;
        }
        public void restart() {
            positionMs = 0; keyframeIndex = 0; state = PlayState.IDLE;
        }
        /** Scrub (normal) snaps to keyframe under reduced motion. */
        public void seek(long tMs) {
            if (reducedMotion) {
                keyframeIndex = anim.segmentIndex(Math.max(0, Math.min(anim.durationMs(), tMs)));
                positionMs = anim.keyframeTime(keyframeIndex);
            } else {
                positionMs = Math.max(0, Math.min(anim.durationMs(), tMs));
            }
            if (state == PlayState.FINISHED && positionMs() < anim.durationMs()) state = PlayState.PAUSED;
        }
        public double progress() {
            return anim.durationMs() == 0 ? 1 : (double) positionMs() / anim.durationMs();
        }
    }

    /** Sample 3-keyframe lesson: switch of play (used by mocks/default board). */
    public static BoardAnimation sampleAnimation() {
        PitchModel.Frame start = PitchModel.sampleFrame();
        List<PitchModel.Marker> shifted = new ArrayList<>();
        for (PitchModel.Marker m : start.markers()) {
            if (m.id().equals("h8")) shifted.add(m.movedTo(new PitchModel.Pt(.70, .16)));
            else if (m.id().equals("h9")) shifted.add(m.movedTo(new PitchModel.Pt(.76, .40)));
            else if (m.id().equals("a4")) shifted.add(m.movedTo(new PitchModel.Pt(.80, .66)));
            else shifted.add(m);
        }
        PitchModel.Frame mid = new PitchModel.Frame(shifted,
            List.of(new PitchModel.Arrow(new PitchModel.Pt(.70,.16), new PitchModel.Pt(.84,.30),
                    PitchModel.ArrowKind.PASS, "cutback")),
            List.of(PitchModel.halfSpace(true)),
            "Winger drives, striker attacks the cutback lane");
        List<PitchModel.Marker> end = new ArrayList<>();
        for (PitchModel.Marker m : shifted)
            end.add(m.id().equals("h9") ? m.movedTo(new PitchModel.Pt(.86, .46)) : m);
        PitchModel.Frame finish = new PitchModel.Frame(end,
            List.of(new PitchModel.Arrow(new PitchModel.Pt(.86,.46), new PitchModel.Pt(.98,.50),
                    PitchModel.ArrowKind.SHOT, "finish")),
            List.of(), "First-time finish across the keeper");
        return new BoardAnimation("Switch, drive, cutback", List.of(
            new Keyframe(0, start), new Keyframe(1600, mid), new Keyframe(3200, finish)));
    }
}
