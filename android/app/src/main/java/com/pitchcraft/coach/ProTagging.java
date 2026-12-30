package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lane G5 (12 Dec 2026) — pro-workflow manual event tagging, guided.
 *
 * <p>The analyst workflow the pro tools win on: watch a match, one-tap tag
 * moments / phases / decisions as they happen, build a live timeline, draw
 * telestration-lite annotations on a pitch canvas (never on downloaded
 * footage), export a clean tagged report, and get feedback on the tagging
 * itself. This class is the pure engine; {@link ProTaggingView} is the surface.
 *
 * <p><b>Video rules.</b> Footage is never downloaded, hosted or circumvented.
 * The video stays in the official YouTube embed ({@link StudyVideoActivity},
 * IFrame API). That embed <em>does</em> expose a clock —
 * {@code getCurrentTime()}, polled every 500 ms into {@link StudyClockBridge}
 * — so a tag can capture the real video position. Honest limits, stated here
 * and on screen: the polled clock is not frame-accurate (up to ~0.5 s stale),
 * it says nothing before the player is ready, and a video position is not a
 * match minute until the kick-off point is calibrated
 * ({@link EventVideoSync}). When the clock is unavailable or uncalibrated,
 * capture falls back to a manual match clock the coach starts/pauses and
 * nudges — the tag records which source its timestamp came from, so a manual
 * estimate is never presented as a synced time.
 *
 * <p><b>Accuracy, honestly.</b> Where imported StatsBomb event data exists for
 * the same match, tags in mappable categories are matched to events of the
 * mapped type(s) (and team, when the tag names one) within a stated time
 * tolerance, greedy by smallest gap, each tag/event used once. Matched /
 * missed / false-positive counts, precision, recall and mean timing error are
 * reported with sample sizes. Subjective categories (decision, phase change,
 * custom) have no event equivalent and are excluded from scoring, never
 * counted as errors. Event data is a reference, not absolute truth: a
 * "missed" pressure may be a judgement call the data provider coded
 * differently, and the report says so. StatsBomb data is under the StatsBomb
 * Public Data User Agreement.
 *
 * <p><b>Learning loop.</b> Three stages, no naked tool: (1) guided tag-along
 * with prompts and labelled model tags, (2) try on my own — unaided tagging
 * of a segment, (3) feedback — accuracy vs event data where it exists, a
 * rubric, a Coach K challenge hook, portfolio/competency evidence and a
 * "tested next time" follow-up. Scaffolding fades on evidence per tagging
 * focus: a new focus always starts guided.
 *
 * <p><b>Persistence.</b> One JSON record under {@link #KEY} in the app
 * {@link KeyValueStore}; the local backup snapshot includes it automatically
 * (it is not a secret/sync/draft key). A corrupt blob is never overwritten.
 * Sessions + tags export/import as JSON round-trip. Pure Java except JSON;
 * reads use {@code opt()} + {@code instanceof} / {@code isNull} guards, never
 * bare {@code optString} on a possibly-null field.
 */
final class ProTagging {

    static final String KEY = "pro.tagging.v1";
    static final int MAX_TAGS = 2000;
    static final int MAX_SESSIONS = 100;
    static final int MAX_NOTE = 280;
    static final int MAX_LABEL = 80;
    /** Default matching window either side of a tag, stated wherever accuracy is shown. */
    static final int DEFAULT_TOLERANCE_SECONDS = 15;
    /** Passed sessions in the same focus before scaffolding fades to unaided. */
    static final int FADE_AFTER_PASSED = 1;

    static final int STAGE_GUIDED = 1;
    static final int STAGE_SOLO = 2;
    // Stage 3 is feedback, reached by finishing a session, not a scaffold level.

    /** Tagging focuses; evidence (and fading) is counted per focus. */
    static final String[] FOCUSES = {
            "Pressing", "Build-up", "Transitions", "Chance creation",
            "Set pieces", "Decisions", "Whole match"
    };

    static final String[] PHASES = {
            "In possession", "Out of possession", "Transition to attack",
            "Transition to defence", "Set piece", "Restart"
    };

    static final String[] QUALITIES = {"Good", "Mixed", "Poor", "Not judged"};

    /**
     * One-tap categories. {@code eventTypes} is the StatsBomb mapping used for
     * accuracy scoring; an empty mapping means subjective — tagged and
     * exported, never scored against event data.
     */
    enum Category {
        PRESS_TRIGGER("Press trigger", "Pressure"),
        RECOVERY("Ball won", "Ball Recovery", "Interception"),
        CHANCE("Chance / shot", "Shot"),
        GOAL("Goal", "Shot"),
        SET_PIECE("Set piece", "Pass", "Shot"),
        BUILD_UP("Build-up moment", "Pass", "Carry"),
        TURNOVER("Turnover", "Dispossessed", "Miscontrol", "Error"),
        DECISION("Decision"),
        PHASE_CHANGE("Phase change"),
        CUSTOM("Custom");

        final String label;
        final String[] eventTypes;

        Category(String label, String... eventTypes) {
            this.label = label;
            this.eventTypes = eventTypes;
        }

        boolean mappable() {
            return eventTypes.length > 0;
        }

        static Category byName(String name) {
            if (name != null) {
                for (Category c : values()) if (c.name().equals(name)) return c;
            }
            return CUSTOM;
        }
    }

    /** Telestration-lite marks on a pitch canvas (StatsBomb 120x80 coordinates). */
    enum MarkKind { ARROW, ZONE, HIGHLIGHT, MARKER }

    static final class Mark {
        MarkKind kind = MarkKind.MARKER;
        double x1, y1, x2, y2;
        String label = "";

        Mark() {
        }

        Mark(MarkKind kind, double x1, double y1, double x2, double y2, String label) {
            this.kind = kind == null ? MarkKind.MARKER : kind;
            this.x1 = clampX(x1); this.y1 = clampY(y1);
            this.x2 = clampX(x2); this.y2 = clampY(y2);
            this.label = clean(label, MAX_LABEL);
        }

        static double clampX(double v) { return Math.max(0, Math.min(120, v)); }
        static double clampY(double v) { return Math.max(0, Math.min(80, v)); }
    }

    static final class Tag {
        String id = "";
        String sessionId = "";
        /** Match-clock milliseconds (StatsBomb minute/second basis). */
        long matchMs;
        /** Video position captured, or -1 when no video clock said. */
        long videoMs = -1;
        int period = 1;
        Category category = Category.CUSTOM;
        String phase = "";
        String team = "";
        String theme = "";
        String quality = "Not judged";
        String label = "";
        String note = "";
        /** The coach's read / decision at this moment, in their words. */
        String read = "";
        /** Where matchMs came from: "video-clock", "manual-clock" or "model". */
        String timeSource = "manual-clock";
        long createdAtMs;
        final List<Mark> marks = new ArrayList<>();

        String clockLabel() {
            long s = Math.max(0, matchMs) / 1000;
            return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
        }
    }

    static final class Session {
        String id = "";
        String title = "";
        /** Imported StatsBomb match id, or 0 for a free (video-only) session. */
        long matchId;
        String videoId = "";
        String focus = FOCUSES[0];
        int stage = STAGE_GUIDED;
        long segmentStartMs;
        long segmentEndMs;
        long createdAtMs;
        boolean finished;
        boolean passed;
        String accuracyLine = "";
    }

    static final class Data {
        final List<Session> sessions = new ArrayList<>();
        final List<Tag> tags = new ArrayList<>();

        Session session(String id) {
            for (Session s : sessions) if (s.id.equals(id)) return s;
            return null;
        }

        List<Tag> tagsOf(String sessionId) {
            List<Tag> out = new ArrayList<>();
            for (Tag t : tags) if (t.sessionId.equals(sessionId)) out.add(t);
            out.sort(Comparator.comparingLong(t -> t.matchMs));
            return out;
        }
    }

    private ProTagging() {
    }

    static String clean(String v, int cap) {
        if (v == null) return "";
        String t = v.trim();
        return t.length() > cap ? t.substring(0, cap) : t;
    }

    // ---- Manual match clock + capture -------------------------------------

    /**
     * The fallback clock: the coach starts it at a known match minute, pauses
     * at half-time / stoppages, nudges ±10 s. Pure value object; the view
     * supplies wall time.
     */
    static final class ManualClock {
        long baseMatchMs;
        long startedWallMs = -1;

        boolean running() { return startedWallMs >= 0; }

        long nowMs(long wallMs) {
            return Math.max(0, baseMatchMs + (running() ? Math.max(0, wallMs - startedWallMs) : 0));
        }

        void start(long wallMs) { if (!running()) startedWallMs = wallMs; }

        void pause(long wallMs) {
            baseMatchMs = nowMs(wallMs);
            startedWallMs = -1;
        }

        void set(long matchMs, long wallMs) {
            baseMatchMs = Math.max(0, matchMs);
            if (running()) startedWallMs = wallMs;
        }

        void nudge(long deltaMs, long wallMs) { set(nowMs(wallMs) + deltaMs, wallMs); }
    }

    static final class Capture {
        final long matchMs;
        final long videoMs;
        final String source;
        final boolean calibrated;

        Capture(long matchMs, long videoMs, String source, boolean calibrated) {
            this.matchMs = matchMs;
            this.videoMs = videoMs;
            this.source = source;
            this.calibrated = calibrated;
        }

        String honestyLine() {
            if ("video-clock".equals(source)) {
                return "Timestamp from the YouTube player clock (polled, not frame-accurate), "
                        + "kick-off calibrated.";
            }
            return "Timestamp from your manual match clock — an estimate until the "
                    + "video kick-off point is calibrated.";
        }
    }

    /**
     * Decides a tag's timestamp. A calibrated video clock wins; an
     * uncalibrated or absent one never invents a match minute — the manual
     * clock is used and labelled as such.
     */
    static Capture capture(long videoMs, Long kickoffOffsetMs, ManualClock manual, long wallMs) {
        if (videoMs >= 0 && kickoffOffsetMs != null) {
            return new Capture(EventVideoSync.matchMsAtVideoMs(videoMs, kickoffOffsetMs),
                    videoMs, "video-clock", true);
        }
        long m = manual == null ? 0 : manual.nowMs(wallMs);
        return new Capture(m, videoMs, "manual-clock", false);
    }

    // ---- Guided progression -------------------------------------------------

    /** Scaffold level for a focus: guided until evidence in that focus passes. */
    static int stageFor(int passedSessionsInFocus) {
        return passedSessionsInFocus >= FADE_AFTER_PASSED ? STAGE_SOLO : STAGE_GUIDED;
    }

    static String stageLabel(int stage) {
        return stage == STAGE_SOLO
                ? "Stage 2 · Try on my own (unaided)"
                : "Stage 1 · Guided tag-along";
    }

    /** Prompts shown only while guided; solo tagging removes them. */
    static List<String> guidedPrompts(String focus) {
        List<String> out = new ArrayList<>();
        out.add("Watch one phase at a time. Tag the trigger, not the outcome.");
        if ("Pressing".equals(focus)) {
            out.add("Tag the moment the press starts — the cue (back pass, loose touch, "
                    + "receiver facing his own goal), not the tackle after it.");
            out.add("Note who jumps, who covers, and whether the trap side is set.");
        } else if ("Build-up".equals(focus)) {
            out.add("Tag where the spare man is created, and the pass that finds him.");
            out.add("Note the shape before the ball moves, not after.");
        } else if ("Transitions".equals(focus)) {
            out.add("Tag the first action after the ball changes hands — forward, "
                    + "secure, or foul — and judge it.");
        } else if ("Chance creation".equals(focus)) {
            out.add("Tag the action that creates the chance, two passes before the shot.");
        } else if ("Set pieces".equals(focus)) {
            out.add("Tag the routine: delivery zone, blockers, first contact, second ball.");
        } else if ("Decisions".equals(focus)) {
            out.add("Tag the decision point before you know the outcome. Write your "
                    + "read first, judge the quality after.");
        } else {
            out.add("Tag moments, phase changes and decisions. Label each one in "
                    + "three words or fewer while play continues.");
        }
        out.add("One tap now, note later: the timeline builds live and every tag "
                + "can be edited, annotated or undone.");
        return out;
    }

    /**
     * Worked-example model tags for the guided stage. Authored and labelled
     * hypothetical — they teach the shape of a good tag, they are not a real
     * match and are never scored.
     */
    static List<Tag> modelTags(String focus) {
        List<Tag> out = new ArrayList<>();
        out.add(model(12 * 60_000L + 20_000, Category.PRESS_TRIGGER, "Out of possession",
                "Pressing", "Good", "Back-pass cue, trap set",
                "Striker curves the run, winger locks the touchline.",
                "Jump on the back pass; the far winger tucks in."));
        out.add(model(23 * 60_000L + 5_000, Category.DECISION, "In possession",
                "Decisions", "Mixed", "Switch or recycle?",
                "Far side free but the switch is slow.",
                "Recycle once, then switch when the block shifts."));
        out.add(model(37 * 60_000L + 40_000, Category.PHASE_CHANGE, "Transition to attack",
                focus == null ? "" : focus, "Not judged", "Rest defence holds",
                "Two plus one behind the ball as the attack commits.",
                ""));
        for (Tag t : out) t.timeSource = "model";
        return out;
    }

    private static Tag model(long ms, Category c, String phase, String theme,
                             String quality, String label, String note, String read) {
        Tag t = new Tag();
        t.matchMs = ms;
        t.category = c;
        t.phase = phase;
        t.theme = theme;
        t.quality = quality;
        t.label = label;
        t.note = note;
        t.read = read;
        return t;
    }

    // ---- Filter / group -----------------------------------------------------

    static List<Tag> filter(List<Tag> tags, String phase, String team,
                            String theme, String quality, Category category) {
        List<Tag> out = new ArrayList<>();
        if (tags == null) return out;
        for (Tag t : tags) {
            if (phase != null && !phase.isEmpty() && !phase.equals(t.phase)) continue;
            if (team != null && !team.isEmpty() && !team.equals(t.team)) continue;
            if (theme != null && !theme.isEmpty() && !theme.equals(t.theme)) continue;
            if (quality != null && !quality.isEmpty() && !quality.equals(t.quality)) continue;
            if (category != null && category != t.category) continue;
            out.add(t);
        }
        out.sort(Comparator.comparingLong(t -> t.matchMs));
        return out;
    }

    /** Groups by "phase" / "team" / "theme" / "quality" / "category", time-ordered inside. */
    static Map<String, List<Tag>> groupBy(List<Tag> tags, String dimension) {
        Map<String, List<Tag>> out = new LinkedHashMap<>();
        if (tags == null) return out;
        List<Tag> sorted = new ArrayList<>(tags);
        sorted.sort(Comparator.comparingLong(t -> t.matchMs));
        for (Tag t : sorted) {
            String key;
            if ("team".equals(dimension)) key = t.team.isEmpty() ? "No team named" : t.team;
            else if ("theme".equals(dimension)) key = t.theme.isEmpty() ? "No theme" : t.theme;
            else if ("quality".equals(dimension)) key = t.quality;
            else if ("category".equals(dimension)) key = t.category.label;
            else key = t.phase.isEmpty() ? "No phase named" : t.phase;
            out.computeIfAbsent(key, k -> new ArrayList<>()).add(t);
        }
        return out;
    }

    // ---- Accuracy vs StatsBomb events ----------------------------------------

    static final class Accuracy {
        int matched;
        int missed;
        int falsePositives;
        int subjectiveExcluded;
        int referenceEvents;
        int scoredTags;
        int toleranceSeconds;
        double meanTimingErrorSeconds = -1;
        final Map<String, int[]> byCategory = new LinkedHashMap<>(); // label -> {matched, missed, fp}
        final List<String> missedLines = new ArrayList<>();
        final List<String> falsePositiveLines = new ArrayList<>();

        double precision() {
            return scoredTags == 0 ? -1 : matched / (double) scoredTags;
        }

        double recall() {
            return referenceEvents == 0 ? -1 : matched / (double) referenceEvents;
        }

        String summaryLine() {
            if (referenceEvents == 0 && scoredTags == 0) {
                return "No mappable tags or reference events in this segment — "
                        + "accuracy not scored (subjective tags are never scored).";
            }
            return String.format(Locale.US,
                    "Matched %d · missed %d · false positives %d "
                            + "(reference events n=%d, scored tags n=%d, tolerance ±%ds, "
                            + "category + team must match). Precision %s, recall %s%s. "
                            + "%d subjective tag(s) excluded from scoring.",
                    matched, missed, falsePositives, referenceEvents, scoredTags,
                    toleranceSeconds, pct(precision()), pct(recall()),
                    meanTimingErrorSeconds < 0 ? ""
                            : String.format(Locale.US, ", mean timing error %.1fs",
                                    meanTimingErrorSeconds),
                    subjectiveExcluded);
        }

        private static String pct(double v) {
            return v < 0 ? "n/a" : String.format(Locale.US, "%.0f%%", v * 100);
        }
    }

    private static boolean eventMatchesCategory(Category c, StatsBombStore.Event e) {
        if (e == null || e.type == null) return false;
        if (c == Category.GOAL) {
            return "Shot".equals(e.type) && "Goal".equals(e.outcome);
        }
        if (c == Category.SET_PIECE) {
            String p = e.playPattern == null ? "" : e.playPattern;
            return p.startsWith("From Corner") || p.startsWith("From Free Kick")
                    || p.startsWith("From Throw In") || p.startsWith("From Keeper");
        }
        for (String type : c.eventTypes) if (type.equals(e.type)) return true;
        return false;
    }

    private static boolean teamMatches(Tag t, StatsBombStore.Event e) {
        return t.team.isEmpty() || (e.team != null && t.team.equalsIgnoreCase(e.team));
    }

    /**
     * Scores tags against reference events in the segment. Reference events are
     * those matching at least one mappable category the learner tagged (so
     * recall is about what they were looking for, not every pass in the match).
     * Greedy smallest-gap matching within tolerance; each side used once.
     */
    static Accuracy score(List<Tag> tags, List<StatsBombStore.Event> events,
                          long segmentStartMs, long segmentEndMs, int toleranceSeconds) {
        Accuracy acc = new Accuracy();
        acc.toleranceSeconds = Math.max(0, toleranceSeconds);
        List<Tag> scored = new ArrayList<>();
        Set<Category> categories = new LinkedHashSet<>();
        if (tags != null) {
            for (Tag t : tags) {
                if (t.category.mappable()) {
                    scored.add(t);
                    categories.add(t.category);
                } else {
                    acc.subjectiveExcluded++;
                }
            }
        }
        acc.scoredTags = scored.size();
        List<StatsBombStore.Event> reference = new ArrayList<>();
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                long ms = EventVideoSync.matchMs(e);
                if (ms < segmentStartMs || (segmentEndMs > segmentStartMs && ms > segmentEndMs)) {
                    continue;
                }
                for (Category c : categories) {
                    if (eventMatchesCategory(c, e)) {
                        reference.add(e);
                        break;
                    }
                }
            }
        }
        acc.referenceEvents = reference.size();

        // Candidate pairs sorted by gap, greedy assignment.
        List<long[]> pairs = new ArrayList<>(); // {tagIndex, eventIndex, gapMs}
        long tolMs = acc.toleranceSeconds * 1000L;
        for (int i = 0; i < scored.size(); i++) {
            for (int j = 0; j < reference.size(); j++) {
                Tag t = scored.get(i);
                StatsBombStore.Event e = reference.get(j);
                if (!eventMatchesCategory(t.category, e) || !teamMatches(t, e)) continue;
                long gap = Math.abs(t.matchMs - EventVideoSync.matchMs(e));
                if (gap <= tolMs) pairs.add(new long[]{i, j, gap});
            }
        }
        pairs.sort(Comparator.comparingLong(p -> p[2]));
        boolean[] tagUsed = new boolean[scored.size()];
        boolean[] eventUsed = new boolean[reference.size()];
        long gapSum = 0;
        for (long[] p : pairs) {
            int ti = (int) p[0];
            int ei = (int) p[1];
            if (tagUsed[ti] || eventUsed[ei]) continue;
            tagUsed[ti] = true;
            eventUsed[ei] = true;
            acc.matched++;
            gapSum += p[2];
            bump(acc, scored.get(ti).category.label, 0);
        }
        if (acc.matched > 0) acc.meanTimingErrorSeconds = gapSum / 1000.0 / acc.matched;
        for (int j = 0; j < reference.size(); j++) {
            if (eventUsed[j]) continue;
            acc.missed++;
            StatsBombStore.Event e = reference.get(j);
            for (Category c : categories) {
                if (eventMatchesCategory(c, e)) {
                    bump(acc, c.label, 1);
                    break;
                }
            }
            if (acc.missedLines.size() < 12) {
                acc.missedLines.add(String.format(Locale.US, "%d:%02d %s — %s (%s)",
                        e.minute, e.second, e.type, e.player, e.team));
            }
        }
        for (int i = 0; i < scored.size(); i++) {
            if (tagUsed[i]) continue;
            acc.falsePositives++;
            Tag t = scored.get(i);
            bump(acc, t.category.label, 2);
            if (acc.falsePositiveLines.size() < 12) {
                acc.falsePositiveLines.add(t.clockLabel() + " " + t.category.label
                        + (t.label.isEmpty() ? "" : " — " + t.label));
            }
        }
        return acc;
    }

    private static void bump(Accuracy acc, String label, int slot) {
        acc.byCategory.computeIfAbsent(label, k -> new int[3])[slot]++;
    }

    static final String ACCURACY_LIMIT =
            "Event data is a reference, not absolute truth: providers code borderline "
                    + "moments differently, and subjective decisions have no event "
                    + "equivalent, so they are excluded rather than scored as errors. "
                    + "StatsBomb data: StatsBomb Public Data User Agreement.";

    // ---- Rubric + tested next time -------------------------------------------

    static final class Rubric {
        final List<String> lines = new ArrayList<>();
        int score;
        int max;
        boolean passed() { return max > 0 && score >= (max + 1) / 2; }
    }

    /** Completeness-of-craft rubric; the bar is stated, it is not a mastery grade. */
    static Rubric rubric(List<Tag> tags, Accuracy acc) {
        Rubric r = new Rubric();
        int n = tags == null ? 0 : tags.size();
        int labelled = 0, noted = 0, reads = 0, annotated = 0, judged = 0;
        if (tags != null) {
            for (Tag t : tags) {
                if (!t.label.isEmpty()) labelled++;
                if (!t.note.isEmpty()) noted++;
                if (!t.read.isEmpty()) reads++;
                if (!t.marks.isEmpty()) annotated++;
                if (!"Not judged".equals(t.quality)) judged++;
            }
        }
        add(r, n >= 8, "Coverage: " + n + " tags (bar: 8+ in a segment)");
        add(r, n > 0 && labelled * 2 >= n, "Labels: " + labelled + "/" + n + " labelled");
        add(r, n > 0 && noted * 2 >= n, "Notes: " + noted + "/" + n + " with a quick note");
        add(r, reads >= 2, "Decisions: " + reads + " reads written (bar: 2+)");
        add(r, judged >= 2, "Judgement: " + judged + " tags quality-judged (bar: 2+)");
        add(r, annotated >= 1, "Telestration: " + annotated + " annotated tag(s) (bar: 1+)");
        if (acc != null && acc.referenceEvents > 0) {
            add(r, acc.recall() >= 0.5,
                    "Accuracy vs event data: " + acc.summaryLine());
        }
        return r;
    }

    private static void add(Rubric r, boolean ok, String line) {
        r.max++;
        if (ok) r.score++;
        r.lines.add((ok ? "✓ " : "· ") + line);
    }

    static final class FollowUp {
        String text = "";
        /** OutcomeCheck metric when the follow-up is testable in event data, else null. */
        OutcomeCheck.Metric metric;
        String team = "";
        double threshold;
    }

    /** "Tested next time": the weakest scored category becomes the next check. */
    static FollowUp testedNextTime(Session session, List<Tag> tags, Accuracy acc) {
        FollowUp f = new FollowUp();
        String focus = session == null ? "" : session.focus;
        String weakest = "";
        int worstMissed = 0;
        if (acc != null) {
            for (Map.Entry<String, int[]> e : acc.byCategory.entrySet()) {
                if (e.getValue()[1] > worstMissed) {
                    worstMissed = e.getValue()[1];
                    weakest = e.getKey();
                }
            }
        }
        if (!weakest.isEmpty()) {
            f.text = "Next tagging session (" + focus + "): hunt \"" + weakest
                    + "\" first — " + worstMissed + " reference event(s) went untagged "
                    + "this time. Tag the trigger, then compare again.";
        } else {
            f.text = "Next tagging session (" + focus + "): tag a fresh segment "
                    + "unaided, then compare against the event data where it exists.";
        }
        // A testable OutcomeCheck where the focus maps to a real metric and a
        // team is named on the tags; otherwise the follow-up stays text-only.
        String team = "";
        if (tags != null) {
            for (Tag t : tags) if (!t.team.isEmpty()) { team = t.team; break; }
        }
        if (!team.isEmpty()) {
            if ("Pressing".equals(focus)) {
                f.metric = OutcomeCheck.Metric.PRESSING_TRIGGERS;
                f.threshold = 5;
            } else if ("Chance creation".equals(focus)) {
                f.metric = OutcomeCheck.Metric.SHOTS;
                f.threshold = 10;
            } else if ("Build-up".equals(focus)) {
                f.metric = OutcomeCheck.Metric.PROGRESSIVE_PASSES;
                f.threshold = 20;
            }
            if (f.metric != null) f.team = team;
        }
        return f;
    }

    // ---- Export ---------------------------------------------------------------

    static String exportText(Session s, List<Tag> tags, Accuracy acc, FollowUp followUp) {
        StringBuilder out = new StringBuilder();
        out.append("TAGGED ANALYSIS — ").append(s == null ? "" : s.title).append('\n');
        if (s != null) {
            out.append("Focus: ").append(s.focus)
                    .append(" · ").append(stageLabel(s.stage))
                    .append(" · segment ").append(clock(s.segmentStartMs))
                    .append("–").append(s.segmentEndMs > s.segmentStartMs
                            ? clock(s.segmentEndMs) : "end").append('\n');
        }
        out.append("Tags: ").append(tags == null ? 0 : tags.size())
                .append(". Timestamps are the coach's tags (video-clock where "
                        + "calibrated, manual-clock estimates otherwise, labelled per tag). "
                        + "No footage is included or hosted.\n\nTIMELINE\n");
        if (tags != null) {
            for (Tag t : tags) out.append(tagLine(t)).append('\n');
        }
        out.append("\nBY PHASE\n");
        for (Map.Entry<String, List<Tag>> e : groupBy(tags, "phase").entrySet()) {
            out.append(e.getKey()).append(" (").append(e.getValue().size()).append(")\n");
            for (Tag t : e.getValue()) out.append("  ").append(tagLine(t)).append('\n');
        }
        out.append("\nKEY MOMENTS & READS\n");
        boolean any = false;
        if (tags != null) {
            for (Tag t : tags) {
                if (t.read.isEmpty() && !"Good".equals(t.quality)
                        && !"Poor".equals(t.quality)) continue;
                any = true;
                out.append(tagLine(t));
                if (!t.read.isEmpty()) out.append("\n  Read: ").append(t.read);
                out.append('\n');
            }
        }
        if (!any) out.append("No reads or quality judgements recorded yet.\n");
        if (acc != null) {
            out.append("\nTAGGING ACCURACY\n").append(acc.summaryLine()).append('\n')
                    .append(ACCURACY_LIMIT).append('\n');
            if (!acc.missedLines.isEmpty()) {
                out.append("Missed reference events:\n");
                for (String l : acc.missedLines) out.append("  ").append(l).append('\n');
            }
        }
        if (followUp != null && !followUp.text.isEmpty()) {
            out.append("\nTESTED NEXT TIME\n").append(followUp.text).append('\n');
        }
        return out.toString();
    }

    static String tagLine(Tag t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.clockLabel()).append(' ').append(t.category.label);
        if (!t.label.isEmpty()) sb.append(" — ").append(t.label);
        if (!t.team.isEmpty()) sb.append(" [").append(t.team).append(']');
        if (!t.phase.isEmpty()) sb.append(" · ").append(t.phase);
        if (!t.theme.isEmpty()) sb.append(" · ").append(t.theme);
        if (!"Not judged".equals(t.quality)) sb.append(" · ").append(t.quality);
        sb.append(" (").append(t.timeSource).append(')');
        if (!t.note.isEmpty()) sb.append("\n  ").append(t.note);
        for (Mark m : t.marks) {
            sb.append("\n  ⌖ ").append(m.kind.name().toLowerCase(Locale.US))
                    .append(' ').append(markCoords(m));
            if (!m.label.isEmpty()) sb.append(" — ").append(m.label);
        }
        return sb.toString();
    }

    static String markCoords(Mark m) {
        return String.format(Locale.US, "(%.0f,%.0f)->(%.0f,%.0f)", m.x1, m.y1, m.x2, m.y2);
    }

    static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    /** Standalone HTML report with inline SVG pitch diagrams for annotated tags. */
    static String exportHtml(Session s, List<Tag> tags, Accuracy acc, FollowUp followUp) {
        StringBuilder out = new StringBuilder();
        out.append("<!DOCTYPE html><html><head><meta charset='utf-8'><title>Tagged analysis — ")
                .append(esc(s == null ? "" : s.title))
                .append("</title><style>body{font-family:Georgia,serif;background:#201438;"
                        + "color:#F3EDF8;margin:2em}h1{color:#B896FF}.tag{border-top:1px solid #4A2E68;"
                        + "padding:.6em 0}.muted{color:#9C8BB5}svg{background:#1d3a24}</style></head><body>");
        out.append("<h1>Tagged analysis — ").append(esc(s == null ? "" : s.title)).append("</h1>");
        if (s != null) {
            out.append("<p class='muted'>Focus: ").append(esc(s.focus)).append(" · ")
                    .append(esc(stageLabel(s.stage))).append(" · No footage included or hosted.</p>");
        }
        if (tags != null) {
            for (Tag t : tags) {
                out.append("<div class='tag'><strong>").append(t.clockLabel()).append(' ')
                        .append(esc(t.category.label)).append("</strong>");
                if (!t.label.isEmpty()) out.append(" — ").append(esc(t.label));
                out.append("<div class='muted'>").append(esc(t.phase));
                if (!t.team.isEmpty()) out.append(" · ").append(esc(t.team));
                if (!"Not judged".equals(t.quality)) out.append(" · ").append(esc(t.quality));
                out.append(" · ").append(esc(t.timeSource)).append("</div>");
                if (!t.note.isEmpty()) out.append("<div>").append(esc(t.note)).append("</div>");
                if (!t.read.isEmpty()) {
                    out.append("<div><em>Read:</em> ").append(esc(t.read)).append("</div>");
                }
                if (!t.marks.isEmpty()) out.append(svgFor(t));
                out.append("</div>");
            }
        }
        if (acc != null) {
            out.append("<h2>Tagging accuracy</h2><p>").append(esc(acc.summaryLine()))
                    .append("</p><p class='muted'>").append(esc(ACCURACY_LIMIT)).append("</p>");
        }
        if (followUp != null && !followUp.text.isEmpty()) {
            out.append("<h2>Tested next time</h2><p>").append(esc(followUp.text)).append("</p>");
        }
        out.append("</body></html>");
        return out.toString();
    }

    /** One pitch diagram (SVG) carrying a tag's telestration marks. */
    static String svgFor(Tag t) {
        StringBuilder sb = new StringBuilder();
        sb.append("<svg viewBox='0 0 120 80' width='360' height='240' "
                + "xmlns='http://www.w3.org/2000/svg' role='img' aria-label='")
                .append(esc("Pitch diagram for tag at " + t.clockLabel())).append("'>");
        sb.append("<rect x='0' y='0' width='120' height='80' fill='none' stroke='#F3E9D2'/>")
                .append("<line x1='60' y1='0' x2='60' y2='80' stroke='#F3E9D2'/>")
                .append("<circle cx='60' cy='40' r='9' fill='none' stroke='#F3E9D2'/>")
                .append("<rect x='0' y='18' width='18' height='44' fill='none' stroke='#F3E9D2'/>")
                .append("<rect x='102' y='18' width='18' height='44' fill='none' stroke='#F3E9D2'/>");
        for (Mark m : t.marks) {
            if (m.kind == MarkKind.ARROW) {
                sb.append(String.format(Locale.US,
                        "<line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f' stroke='" + TrequoTokens.GOLD_HEX + "' "
                                + "stroke-width='1.2' marker-end='url(#ah)'/>",
                        m.x1, m.y1, m.x2, m.y2));
            } else if (m.kind == MarkKind.ZONE) {
                sb.append(String.format(Locale.US,
                        "<rect x='%.1f' y='%.1f' width='%.1f' height='%.1f' fill='" + TrequoTokens.GOLD_HEX + "' "
                                + "fill-opacity='0.25' stroke='" + TrequoTokens.GOLD_HEX + "'/>",
                        Math.min(m.x1, m.x2), Math.min(m.y1, m.y2),
                        Math.abs(m.x2 - m.x1), Math.abs(m.y2 - m.y1)));
            } else if (m.kind == MarkKind.HIGHLIGHT) {
                sb.append(String.format(Locale.US,
                        "<circle cx='%.1f' cy='%.1f' r='5' fill='none' stroke='" + TrequoTokens.GOLD_HEX + "' "
                                + "stroke-width='1.2'/>", m.x1, m.y1));
            } else {
                sb.append(String.format(Locale.US,
                        "<circle cx='%.1f' cy='%.1f' r='1.8' fill='" + TrequoTokens.GOLD_HEX + "'/>", m.x1, m.y1));
            }
            if (!m.label.isEmpty()) {
                sb.append(String.format(Locale.US,
                        "<text x='%.1f' y='%.1f' fill='#F3E9D2' font-size='4'>%s</text>",
                        m.x1 + 2, Math.max(4, m.y1 - 2), esc(m.label)));
            }
        }
        sb.append("<defs><marker id='ah' markerWidth='6' markerHeight='6' refX='5' refY='3' "
                + "orient='auto'><path d='M0,0 L6,3 L0,6 z' fill='" + TrequoTokens.GOLD_HEX + "'/></marker></defs>");
        sb.append("</svg>");
        return sb.toString();
    }

    static String esc(String v) {
        if (v == null) return "";
        return v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    // ---- Persistence (CRUD, undo, import/export round-trip) -------------------

    /** Null when the stored blob exists but is unreadable: never overwrite it. */
    static Data loadStrict(KeyValueStore store) {
        if (store == null) return new Data();
        String raw = store.get(KEY, "");
        if (raw == null || raw.trim().isEmpty()) return new Data();
        return parse(raw);
    }

    static Data load(KeyValueStore store) {
        Data d = loadStrict(store);
        return d == null ? new Data() : d;
    }

    static boolean save(KeyValueStore store, Data data) {
        if (store == null || data == null) return false;
        if (loadStrict(store) == null) return false; // corrupt blob: keep hands off
        try {
            store.put(KEY, toJson(data).toString());
            Data back = loadStrict(store);
            return back != null && back.tags.size() == data.tags.size()
                    && back.sessions.size() == data.sessions.size();
        } catch (JSONException e) {
            return false;
        }
    }

    static Session newSession(KeyValueStore store, String title, long matchId,
                              String videoId, String focus, int stage, long nowMs) {
        Data data = loadStrict(store);
        if (data == null || data.sessions.size() >= MAX_SESSIONS) return null;
        Session s = new Session();
        s.id = "tag-session-" + nowMs + "-" + data.sessions.size();
        s.title = clean(title, MAX_LABEL);
        if (s.title.isEmpty()) s.title = "Tagging session";
        s.matchId = matchId;
        s.videoId = clean(videoId, 32);
        s.focus = focus == null || focus.isEmpty() ? FOCUSES[0] : focus;
        s.stage = stage;
        s.createdAtMs = nowMs;
        data.sessions.add(s);
        return save(store, data) ? s : null;
    }

    static Tag addTag(KeyValueStore store, Tag tag, long nowMs) {
        Data data = loadStrict(store);
        if (data == null || tag == null || data.tags.size() >= MAX_TAGS) return null;
        if (data.session(tag.sessionId) == null) return null;
        tag.id = "tag-" + nowMs + "-" + data.tags.size();
        tag.createdAtMs = nowMs;
        tag.label = clean(tag.label, MAX_LABEL);
        tag.note = clean(tag.note, MAX_NOTE);
        tag.read = clean(tag.read, MAX_NOTE);
        data.tags.add(tag);
        return save(store, data) ? tag : null;
    }

    static boolean updateTag(KeyValueStore store, Tag tag) {
        Data data = loadStrict(store);
        if (data == null || tag == null) return false;
        for (int i = 0; i < data.tags.size(); i++) {
            if (data.tags.get(i).id.equals(tag.id)) {
                tag.label = clean(tag.label, MAX_LABEL);
                tag.note = clean(tag.note, MAX_NOTE);
                tag.read = clean(tag.read, MAX_NOTE);
                data.tags.set(i, tag);
                return save(store, data);
            }
        }
        return false;
    }

    /** Deletes and returns the tag, so undo can restore exactly what was removed. */
    static Tag deleteTag(KeyValueStore store, String tagId) {
        Data data = loadStrict(store);
        if (data == null || tagId == null) return null;
        for (int i = 0; i < data.tags.size(); i++) {
            if (data.tags.get(i).id.equals(tagId)) {
                Tag removed = data.tags.remove(i);
                return save(store, data) ? removed : null;
            }
        }
        return null;
    }

    /** Undo of a delete (or of the last add, by deleting it): restores verbatim. */
    static boolean restoreTag(KeyValueStore store, Tag tag) {
        Data data = loadStrict(store);
        if (data == null || tag == null || data.tags.size() >= MAX_TAGS) return false;
        for (Tag t : data.tags) if (t.id.equals(tag.id)) return false;
        data.tags.add(tag);
        return save(store, data);
    }

    static boolean finishSession(KeyValueStore store, String sessionId,
                                 boolean passed, String accuracyLine) {
        Data data = loadStrict(store);
        if (data == null) return false;
        Session s = data.session(sessionId);
        if (s == null) return false;
        s.finished = true;
        s.passed = passed;
        s.accuracyLine = clean(accuracyLine, MAX_NOTE);
        return save(store, data);
    }

    static int passedSessions(KeyValueStore store, String focus) {
        int n = 0;
        for (Session s : load(store).sessions) {
            if (s.finished && s.passed && s.focus.equals(focus)) n++;
        }
        return n;
    }

    /** JSON export of one session + its tags (annotations included). */
    static String exportJson(Session s, List<Tag> tags) {
        try {
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("kind", "trequo-tagged-analysis");
            if (s != null) root.put("session", sessionJson(s));
            JSONArray arr = new JSONArray();
            if (tags != null) for (Tag t : tags) arr.put(tagJson(t));
            root.put("tags", arr);
            return root.toString(2);
        } catch (JSONException e) {
            return "";
        }
    }

    /** Imports an exported session, replacing same-id records. Returns tag count, -1 on refusal. */
    static int importJson(KeyValueStore store, String raw) {
        if (store == null || raw == null || raw.trim().isEmpty()) return -1;
        Data incoming;
        try {
            JSONObject root = new JSONObject(raw);
            if (!"trequo-tagged-analysis".equals(str(root, "kind"))) return -1;
            incoming = new Data();
            JSONObject so = root.optJSONObject("session");
            if (so != null) incoming.sessions.add(parseSession(so));
            JSONArray arr = root.optJSONArray("tags");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) incoming.tags.add(parseTag(o));
                }
            }
        } catch (JSONException e) {
            return -1;
        }
        Data data = loadStrict(store);
        if (data == null) return -1;
        for (Session s : incoming.sessions) {
            data.sessions.removeIf(x -> x.id.equals(s.id));
            data.sessions.add(s);
        }
        for (Tag t : incoming.tags) {
            data.tags.removeIf(x -> x.id.equals(t.id));
            data.tags.add(t);
        }
        if (data.tags.size() > MAX_TAGS || data.sessions.size() > MAX_SESSIONS) return -1;
        return save(store, data) ? incoming.tags.size() : -1;
    }

    static JSONObject toJson(Data data) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("v", 1);
        JSONArray sessions = new JSONArray();
        for (Session s : data.sessions) sessions.put(sessionJson(s));
        root.put("sessions", sessions);
        JSONArray tags = new JSONArray();
        for (Tag t : data.tags) tags.put(tagJson(t));
        root.put("tags", tags);
        return root;
    }

    private static JSONObject sessionJson(Session s) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("title", s.title);
        o.put("matchId", s.matchId);
        o.put("videoId", s.videoId);
        o.put("focus", s.focus);
        o.put("stage", s.stage);
        o.put("segmentStartMs", s.segmentStartMs);
        o.put("segmentEndMs", s.segmentEndMs);
        o.put("createdAtMs", s.createdAtMs);
        o.put("finished", s.finished);
        o.put("passed", s.passed);
        o.put("accuracyLine", s.accuracyLine);
        return o;
    }

    private static JSONObject tagJson(Tag t) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", t.id);
        o.put("sessionId", t.sessionId);
        o.put("matchMs", t.matchMs);
        o.put("videoMs", t.videoMs);
        o.put("period", t.period);
        o.put("category", t.category.name());
        o.put("phase", t.phase);
        o.put("team", t.team);
        o.put("theme", t.theme);
        o.put("quality", t.quality);
        o.put("label", t.label);
        o.put("note", t.note);
        o.put("read", t.read);
        o.put("timeSource", t.timeSource);
        o.put("createdAtMs", t.createdAtMs);
        JSONArray marks = new JSONArray();
        for (Mark m : t.marks) {
            JSONObject mo = new JSONObject();
            mo.put("kind", m.kind.name());
            mo.put("x1", m.x1); mo.put("y1", m.y1);
            mo.put("x2", m.x2); mo.put("y2", m.y2);
            mo.put("label", m.label);
            marks.put(mo);
        }
        o.put("marks", marks);
        return o;
    }

    private static Data parse(String raw) {
        try {
            JSONObject root = new JSONObject(raw);
            Data data = new Data();
            JSONArray sessions = root.optJSONArray("sessions");
            if (sessions != null) {
                for (int i = 0; i < sessions.length(); i++) {
                    JSONObject o = sessions.optJSONObject(i);
                    if (o != null) data.sessions.add(parseSession(o));
                }
            }
            JSONArray tags = root.optJSONArray("tags");
            if (tags != null) {
                for (int i = 0; i < tags.length(); i++) {
                    JSONObject o = tags.optJSONObject(i);
                    if (o != null) data.tags.add(parseTag(o));
                }
            }
            return data;
        } catch (JSONException e) {
            return null;
        }
    }

    private static Session parseSession(JSONObject o) {
        Session s = new Session();
        s.id = str(o, "id");
        s.title = str(o, "title");
        s.matchId = o.optLong("matchId", 0);
        s.videoId = str(o, "videoId");
        s.focus = str(o, "focus");
        if (s.focus.isEmpty()) s.focus = FOCUSES[0];
        s.stage = o.optInt("stage", STAGE_GUIDED);
        s.segmentStartMs = o.optLong("segmentStartMs", 0);
        s.segmentEndMs = o.optLong("segmentEndMs", 0);
        s.createdAtMs = o.optLong("createdAtMs", 0);
        s.finished = o.optBoolean("finished", false);
        s.passed = o.optBoolean("passed", false);
        s.accuracyLine = str(o, "accuracyLine");
        return s;
    }

    private static Tag parseTag(JSONObject o) {
        Tag t = new Tag();
        t.id = str(o, "id");
        t.sessionId = str(o, "sessionId");
        t.matchMs = o.optLong("matchMs", 0);
        t.videoMs = o.optLong("videoMs", -1);
        t.period = o.optInt("period", 1);
        t.category = Category.byName(str(o, "category"));
        t.phase = str(o, "phase");
        t.team = str(o, "team");
        t.theme = str(o, "theme");
        t.quality = str(o, "quality");
        if (t.quality.isEmpty()) t.quality = "Not judged";
        t.label = str(o, "label");
        t.note = str(o, "note");
        t.read = str(o, "read");
        t.timeSource = str(o, "timeSource");
        if (t.timeSource.isEmpty()) t.timeSource = "manual-clock";
        t.createdAtMs = o.optLong("createdAtMs", 0);
        JSONArray marks = o.optJSONArray("marks");
        if (marks != null) {
            for (int i = 0; i < marks.length(); i++) {
                JSONObject mo = marks.optJSONObject(i);
                if (mo == null) continue;
                MarkKind kind;
                try {
                    kind = MarkKind.valueOf(str(mo, "kind"));
                } catch (IllegalArgumentException e) {
                    kind = MarkKind.MARKER;
                }
                t.marks.add(new Mark(kind, mo.optDouble("x1", 0), mo.optDouble("y1", 0),
                        mo.optDouble("x2", 0), mo.optDouble("y2", 0), str(mo, "label")));
            }
        }
        return t;
    }

    /** Null-safe string read: a JSON null reads as "", never the literal "null". */
    private static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        Object v = o.opt(key);
        return v instanceof String ? (String) v : "";
    }

    static List<Tag> sorted(List<Tag> tags) {
        List<Tag> out = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
        out.sort(Comparator.comparingLong(t -> t.matchMs));
        return Collections.unmodifiableList(out);
    }
}
