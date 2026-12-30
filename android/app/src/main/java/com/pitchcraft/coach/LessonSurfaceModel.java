package com.pitchcraft.coach;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure-Java scene data + playback + locale + restore state for the T1-T4
 * lesson surfaces (LESSON-TEMPLATES.md). LessonVisual carries only the
 * five-beat structure; the concrete scene (tracked players, spatial options,
 * subject items) is supplied by the caller from the lesson's own verified
 * material. Nothing here invents lesson content, claims or keys.
 *
 * No-answer-leakage rule, enforced by construction: {@link Option} has no
 * correctness field and {@link SceneData} has no reveal text. Reveal content
 * exists only behind {@link RevealProvider}, which the host invokes for the
 * first time after a successful commit.
 */
final class LessonSurfaceModel {

    private LessonSurfaceModel() {}

    /** One commit choice. Deliberately carries no correctness/answer flag. */
    static final class Option {
        final String id;
        final String labelEn; // nullable -> other locale shown with fallback label
        final String labelDe;
        final float x, y;     // spatial position 0..1, or -1 when not spatial
        Option(String id, String labelEn, String labelDe, float x, float y) {
            this.id = Objects.requireNonNull(id);
            this.labelEn = labelEn; this.labelDe = labelDe; this.x = x; this.y = y;
        }
        Option(String id, String labelEn, String labelDe) { this(id, labelEn, labelDe, -1f, -1f); }
        boolean spatial() { return x >= 0f && y >= 0f; }
    }

    /**
     * Tracked player: identity (number/team) plus the authored run path
     * (x,y pairs, pitch-normalised). Position follows the polyline by arc
     * length (T1PitchMotion.pathPointAt), not the start->end chord: most
     * authored T1 runs curve through intermediate points.
     */
    static final class PlayerMark {
        final int number;
        final boolean ours;
        final float x0, y0, x1, y1;
        final float[] path; // x,y pairs, at least the endpoints
        PlayerMark(int number, boolean ours, float x0, float y0, float x1, float y1) {
            this(number, ours, new float[]{x0, y0, x1, y1});
        }
        PlayerMark(int number, boolean ours, float[] path) {
            this.number = number; this.ours = ours;
            this.path = path == null || path.length < 4
                    ? new float[]{0.5f, 0.5f, 0.5f, 0.5f} : path.clone();
            this.x0 = this.path[0]; this.y0 = this.path[1];
            this.x1 = this.path[this.path.length - 2];
            this.y1 = this.path[this.path.length - 1];
        }
        boolean moves() {
            for (int i = 2; i + 1 < path.length; i += 2) {
                if (Math.abs(path[i] - x0) > 0.001f
                        || Math.abs(path[i + 1] - y0) > 0.001f) return true;
            }
            return false;
        }
        float xAt(float f) { return T1PitchMotion.pathPointAt(path, f)[0]; }
        float yAt(float f) { return T1PitchMotion.pathPointAt(path, f)[1]; }
    }

    /** T3 subject item: step / tree node / timeline block / comparison side. */
    static final class SubjectItem {
        final String id;
        final String labelEn, labelDe;
        final float value;      // 0..1: timeline load, comparison weight, bar length
        final String parentId;  // decision-tree parent, else null
        final float anchorX, anchorY; // pitch-normalised anchor, -1 = unanchored
        SubjectItem(String id, String labelEn, String labelDe, float value, String parentId) {
            this(id, labelEn, labelDe, value, parentId, -1f, -1f);
        }
        SubjectItem(String id, String labelEn, String labelDe, float value) {
            this(id, labelEn, labelDe, value, null);
        }
        SubjectItem(String id, String labelEn, String labelDe, float value,
                    String parentId, float anchorX, float anchorY) {
            this.id = Objects.requireNonNull(id);
            this.labelEn = labelEn; this.labelDe = labelDe;
            this.value = clamp01(value); this.parentId = parentId;
            this.anchorX = anchorX; this.anchorY = anchorY;
        }
        boolean anchored() { return anchorX >= 0f && anchorY >= 0f; }
    }

    /** Everything a tier surface may show before commit. No reveal content. */
    static final class SceneData {
        final List<Option> options;
        final List<PlayerMark> players;
        final List<SubjectItem> items;
        final float ballX0, ballY0, ballX1, ballY1;
        final boolean ballPresent; // false = no ball entity; never draw a fake one
        final float[] ballPath;    // authored ball polyline (x,y pairs) or null
        final boolean locked; // gated lesson: honest unavailable state (T4)
        final LessonAuthoredScene authoredScene; // 570/570 individual scene, or null
        // EDITABLE_TIMELINE phase pitch: one label per phase keyframe
        // (the lesson's own scene captions, primary locale); player/ball
        // paths then carry one point per phase. Empty for other mechanics.
        final List<String> phaseLabels;
        SceneData(List<Option> options, List<PlayerMark> players, List<SubjectItem> items,
                  float ballX0, float ballY0, float ballX1, float ballY1, boolean locked) {
            this(options, players, items, ballX0, ballY0, ballX1, ballY1, locked,
                    true, new float[]{ballX0, ballY0, ballX1, ballY1});
        }
        SceneData(List<Option> options, List<PlayerMark> players, List<SubjectItem> items,
                  float ballX0, float ballY0, float ballX1, float ballY1, boolean locked,
                  boolean ballPresent, float[] ballPath) {
            this.options = immutable(options);
            this.players = immutable(players);
            this.items = immutable(items);
            this.ballX0 = ballX0; this.ballY0 = ballY0;
            this.ballX1 = ballX1; this.ballY1 = ballY1;
            this.locked = locked;
            this.ballPresent = ballPresent;
            this.ballPath = ballPath == null ? null : ballPath.clone();
            this.authoredScene = null;
            this.phaseLabels = Collections.emptyList();
        }
        SceneData(List<Option> options, List<PlayerMark> players, List<SubjectItem> items,
                  float ballX0, float ballY0, float ballX1, float ballY1, boolean locked,
                  boolean ballPresent, float[] ballPath, LessonAuthoredScene authoredScene) {
            this(options, players, items, ballX0, ballY0, ballX1, ballY1, locked,
                    ballPresent, ballPath, authoredScene, null);
        }
        SceneData(List<Option> options, List<PlayerMark> players, List<SubjectItem> items,
                  float ballX0, float ballY0, float ballX1, float ballY1, boolean locked,
                  boolean ballPresent, float[] ballPath, LessonAuthoredScene authoredScene,
                  List<String> phaseLabels) {
            this.options = immutable(options);
            this.players = immutable(players);
            this.items = immutable(items);
            this.ballX0 = ballX0; this.ballY0 = ballY0;
            this.ballX1 = ballX1; this.ballY1 = ballY1;
            this.locked = locked;
            this.ballPresent = ballPresent;
            this.ballPath = ballPath == null ? null : ballPath.clone();
            this.authoredScene = authoredScene;
            this.phaseLabels = immutable(phaseLabels);
        }
        static SceneData empty(boolean locked) {
            return new SceneData(null, null, null, 0.5f, 0.5f, 0.5f, 0.5f, locked,
                    false, null);
        }
        Option option(String id) {
            if (id == null) return null;
            for (Option o : options) if (o.id.equals(id)) return o;
            return null;
        }
    }

    /** Reveal/transfer copy, resolved by the caller from lesson data/keys. */
    static final class RevealData {
        final String whyEn, whyDe, transferEn, transferDe;
        RevealData(String whyEn, String whyDe, String transferEn, String transferDe) {
            this.whyEn = whyEn; this.whyDe = whyDe;
            this.transferEn = transferEn; this.transferDe = transferDe;
        }
    }

    /**
     * Invoked by the host only after commit succeeds (and again on restore
     * of an already-committed state). Never called pre-commit, so reveal
     * text cannot leak into the hierarchy, labels or TalkBack order early.
     */
    interface RevealProvider {
        RevealData reveal(String committedChoiceId);
    }

    static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }

    private static <T> List<T> immutable(List<T> in) {
        return in == null ? Collections.<T>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(in));
    }

    // ------------------------------------------------------------------
    // Playback: fraction-driven, so animated and stepped modes share state.
    // ------------------------------------------------------------------
    static final class Playback {
        static final int STEP_COUNT = 4; // stepped frames 0, .25, .5, .75, 1
        private float fraction = 0f;
        private boolean playing = false;
        float fraction() { return fraction; }
        boolean playing() { return playing; }
        int stepIndex() { return Math.round(fraction * STEP_COUNT); }
        void play() { if (fraction >= 1f) fraction = 0f; playing = true; }
        void pause() { playing = false; }
        void toggle() { if (playing) pause(); else play(); }
        void replay() { fraction = 0f; playing = true; }
        /** Reduced-motion / TalkBack stepped equivalent: same frames, no motion. */
        void stepForward() { pause(); fraction = clamp01((stepIndex() + 1) / (float) STEP_COUNT); }
        void stepBack() { pause(); fraction = clamp01((stepIndex() - 1) / (float) STEP_COUNT); }
        void setFraction(float f) { fraction = clamp01(f); }
        /** Advance by elapsed time; returns true when the replay finished. */
        boolean advance(long elapsedMs, long durationMs) {
            if (!playing) return fraction >= 1f;
            if (durationMs <= 0) { fraction = 1f; playing = false; return true; }
            fraction = clamp01(fraction + elapsedMs / (float) durationMs);
            if (fraction >= 1f) { playing = false; return true; }
            return false;
        }
        void restore(float f) { fraction = clamp01(f); playing = false; }
    }

    // ------------------------------------------------------------------
    // Locale resolution with honest fallback (CONSOLIDATION-ABCD.md):
    // populated requested locale wins; else the populated other locale is
    // shown WITH a visible fallback label; both pending = honest pending
    // label, never invented or machine-translated lesson text.
    // ------------------------------------------------------------------
    static final class Resolved {
        final String text;
        final boolean fallback; // shown in the other language
        final boolean pending;  // neither locale populated yet
        Resolved(String text, boolean fallback, boolean pending) {
            this.text = text; this.fallback = fallback; this.pending = pending;
        }
    }

    static Resolved resolve(LessonVisual.LocalizedText en, LessonVisual.LocalizedText de,
                            LessonVisual.Locale locale) {
        LessonVisual.LocalizedText want = locale == LessonVisual.Locale.DE ? de : en;
        LessonVisual.LocalizedText other = locale == LessonVisual.Locale.DE ? en : de;
        if (want != null && want.isPopulated()) return new Resolved(want.text, false, false);
        if (other != null && other.isPopulated()) return new Resolved(other.text, true, false);
        return new Resolved(pendingLabel(locale), false, true);
    }

    static Resolved resolvePlain(String en, String de, LessonVisual.Locale locale) {
        String want = locale == LessonVisual.Locale.DE ? de : en;
        String other = locale == LessonVisual.Locale.DE ? en : de;
        if (want != null && !want.trim().isEmpty()) return new Resolved(want, false, false);
        if (other != null && !other.trim().isEmpty()) return new Resolved(other, true, false);
        return new Resolved(pendingLabel(locale), false, true);
    }

    static String pendingLabel(LessonVisual.Locale locale) {
        return locale == LessonVisual.Locale.DE
                ? "Text in dieser Sprache noch nicht verfügbar."
                : "Text not yet available in this language.";
    }

    /** Visible label whenever fallback text is on screen. */
    static String fallbackLabel(LessonVisual.Locale locale) {
        return locale == LessonVisual.Locale.DE
                ? "Auf Englisch angezeigt – deutscher Text ausstehend"
                : "Shown in German – English text pending";
    }

    /** UI chrome (not lesson content), EN/DE pairs. */
    enum Chrome {
        SITUATION("Situation", "Situation"),
        ATTENTION("Watch this", "Achte darauf"),
        COMMIT("Your decision", "Deine Entscheidung"),
        REVEAL("What happened", "Was passiert ist"),
        TRANSFER("Transfer", "Übertragung"),
        NEXT("Next", "Weiter"),
        BACK("Back", "Zurück"),
        PLAY("Play", "Abspielen"),
        PAUSE("Pause", "Pause"),
        REPLAY("Replay", "Wiederholen"),
        STEP("Step", "Schritt"),
        COMMIT_BUTTON("Commit my decision", "Entscheidung festlegen"),
        SELECT_FIRST("Choose an option first", "Wähle zuerst eine Option"),
        LOCKED_LABEL("Locked", "Gesperrt"),
        LOCKED("This lesson is not unlocked yet. Your progress is saved.",
                "Diese Lektion ist noch nicht freigeschaltet. Dein Fortschritt ist gespeichert."),
        REPLAY_ALTERNATE("Replay the other option", "Andere Option wiederholen"),
        CHECKLIST("Checklist", "Checkliste"),
        SOURCE_MEDIA("Source material opens in the reader.",
                "Quellenmaterial öffnet sich im Lesebereich."),
        BEFORE("Before", "Vorher"),
        AFTER("After", "Nachher"),
        PHASE("Phase", "Phase"),
        PHASE_SCRUB("Scrub through the phases", "Durch die Phasen scrubben");
        final String en, de;
        Chrome(String en, String de) { this.en = en; this.de = de; }
        String text(LessonVisual.Locale locale) {
            return locale == LessonVisual.Locale.DE ? de : en;
        }
    }

    static Chrome chromeForBeat(LessonVisual.BeatKind beat) {
        switch (beat) {
            case SITUATION: return Chrome.SITUATION;
            case ATTENTION: return Chrome.ATTENTION;
            case COMMIT: return Chrome.COMMIT;
            case REVEAL: return Chrome.REVEAL;
            default: return Chrome.TRANSFER;
        }
    }

    // ------------------------------------------------------------------
    // Restore state: rotation / background / process death re-render the
    // same beat, gate, draft, playback frame and subject edits. Playback
    // never auto-resumes (playing is not persisted).
    // ------------------------------------------------------------------
    static final class State {
        String lessonId;
        LessonVisual.BeatKind beat = LessonVisual.BeatKind.SITUATION;
        boolean committed = false;
        String committedChoiceId;
        String draftChoiceId;
        float fraction = 0f;
        LessonVisual.Locale locale = LessonVisual.Locale.EN;
        final Set<String> checkedIds = new LinkedHashSet<>();
        final Map<String, Float> itemValues = new LinkedHashMap<>();
        String treePath; // comma-joined selected node ids, T3 decision tree

        String encode() {
            StringBuilder sb = new StringBuilder("lsv1");
            put(sb, lessonId);
            put(sb, beat.name());
            put(sb, committed ? "1" : "0");
            put(sb, committedChoiceId);
            put(sb, draftChoiceId);
            put(sb, Float.toString(fraction));
            put(sb, locale.name());
            put(sb, join(checkedIds));
            StringBuilder vals = new StringBuilder();
            for (Map.Entry<String, Float> e : itemValues.entrySet()) {
                if (vals.length() > 0) vals.append(',');
                vals.append(enc(e.getKey())).append('=').append(e.getValue());
            }
            put(sb, vals.toString());
            put(sb, treePath);
            return sb.toString();
        }

        static State decode(String raw) {
            if (raw == null) return null;
            String[] p = raw.split("\\|", -1);
            if (p.length != 11 || !"lsv1".equals(p[0])) return null;
            try {
                State s = new State();
                s.lessonId = dec(p[1]);
                s.beat = LessonVisual.BeatKind.valueOf(dec(p[2]));
                s.committed = "1".equals(dec(p[3]));
                s.committedChoiceId = dec(p[4]);
                s.draftChoiceId = dec(p[5]);
                s.fraction = clamp01(Float.parseFloat(dec(p[6])));
                s.locale = LessonVisual.Locale.valueOf(dec(p[7]));
                String checked = dec(p[8]);
                if (checked != null && !checked.isEmpty()) {
                    for (String id : checked.split(",")) s.checkedIds.add(id);
                }
                String vals = dec(p[9]);
                if (vals != null && !vals.isEmpty()) {
                    for (String pair : vals.split(",")) {
                        int eq = pair.lastIndexOf('=');
                        if (eq > 0) s.itemValues.put(dec(pair.substring(0, eq)),
                                clamp01(Float.parseFloat(pair.substring(eq + 1))));
                    }
                }
                s.treePath = dec(p[10]);
                // Gate invariant: an uncommitted state can never restore
                // into reveal/transfer, whatever was persisted.
                if (!s.committed && s.beat.ordinal() > LessonVisual.BeatKind.COMMIT.ordinal()) {
                    s.beat = LessonVisual.BeatKind.COMMIT;
                    s.committedChoiceId = null;
                }
                if (s.committed && s.committedChoiceId == null) {
                    s.committed = false;
                    s.beat = LessonVisual.BeatKind.COMMIT;
                }
                return s;
            } catch (RuntimeException e) {
                return null;
            }
        }

        private static void put(StringBuilder sb, String v) {
            sb.append('|').append(v == null ? "" : enc(v));
        }
        private static String join(Set<String> ids) {
            StringBuilder sb = new StringBuilder();
            for (String id : ids) {
                if (sb.length() > 0) sb.append(',');
                sb.append(id);
            }
            return sb.toString();
        }
        private static String enc(String v) {
            try { return URLEncoder.encode(v, "UTF-8"); }
            catch (UnsupportedEncodingException e) { return v; }
        }
        private static String dec(String v) {
            if (v == null || v.isEmpty()) return null;
            try { return URLDecoder.decode(v, "UTF-8"); }
            catch (UnsupportedEncodingException e) { return v; }
        }
    }
}
