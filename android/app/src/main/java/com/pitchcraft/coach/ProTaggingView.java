package com.pitchcraft.coach;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Lane G5 surface (12 Dec 2026): guided pro-workflow tagging inside Match Study.
 *
 * <p>Stage 1 guided tag-along (prompts + labelled model tags) → stage 2 try on
 * my own (unaided segment) → stage 3 feedback (accuracy vs StatsBomb events
 * where they exist, rubric, Coach K challenge, portfolio evidence,
 * tested-next-time). Scaffolding fades per focus on passed evidence; a new
 * focus starts guided. The video itself stays in the official YouTube embed
 * ({@link StudyVideoActivity}); this screen captures its polled clock through
 * {@link StudyClockBridge} when kick-off is calibrated, and otherwise uses an
 * honest manual match clock. Nothing is downloaded or hosted, and annotations
 * are drawn on a pitch canvas, never on footage.
 */
final class ProTaggingView {

    private final MainActivity a;
    private final KeyValueStore kv;
    private Runnable rerender = () -> {};

    // Static: MatchLabScreen is recreated per showPage; tagging state must survive.
    private static String sessionId = "";
    private static String focus = ProTagging.FOCUSES[0];
    private static long pickedMatchId = 0;
    private static String pickedVideoId = "";
    private static final ProTagging.ManualClock manual = new ProTagging.ManualClock();
    private static String selectedTagId = "";
    private static ProTagging.Tag lastDeleted;
    private static String lastAddedId = "";
    private static String phaseFilter = "";
    private static String qualityFilter = "";
    private static String groupBy = "phase";
    private static String coachLine = "";
    private static boolean feedbackShown = false;
    private static boolean evidenceRecorded = false;
    private static ProTagging.MarkKind markKind = ProTagging.MarkKind.ARROW;
    private static double[] pendingMarkStart;

    ProTaggingView(MainActivity activity, KeyValueStore kv) {
        this.a = activity;
        this.kv = kv;
    }

    void render(LinearLayout parent, Runnable onBack, Runnable rerender) {
        this.rerender = rerender;
        header(a, parent, "MATCH STUDY · PRO TAGGING", "Tag it like an analyst", onBack);
        parent.addView(text(a, "One-tap tags while you watch, a live timeline, "
                + "telestration on the pitch canvas, then feedback on your tagging "
                + "itself. Video streams from YouTube's own player — never downloaded.",
                TrequoTheme.TEXT_BODY, MUTED, false));

        ProTagging.Data data = ProTagging.load(kv);
        ProTagging.Session session = data.session(sessionId);
        if (session == null) {
            setupCard(parent, data);
            return;
        }
        int stage = session.stage;
        parent.addView(text(a, ProTagging.stageLabel(stage)
                        + "  ·  Stage 3 · Feedback when you finish the segment",
                TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true));
        parent.addView(text(a, session.title + " · focus: " + session.focus,
                TrequoTheme.TEXT_HEADING, INK, true));

        if (stage == ProTagging.STAGE_GUIDED && !feedbackShown) guidedCard(parent, session);
        clockCard(parent, session);
        tagPad(parent, session);
        timelineCard(parent, session);
        selectedTagCard(parent, session);
        if (feedbackShown) feedbackCard(parent, session);
        else {
            parent.addView(button(a, "Finish segment → feedback", true, () -> {
                feedbackShown = true;
                rerender.run();
            }));
        }
        parent.addView(button(a, "End session (tags stay saved)", false, () -> {
            sessionId = "";
            feedbackShown = false;
            evidenceRecorded = false;
            coachLine = "";
            rerender.run();
        }));
    }

    // ---- Setup ---------------------------------------------------------------

    private void setupCard(LinearLayout parent, ProTagging.Data data) {
        LinearLayout card = card(a, parent, 0);
        card.addView(text(a, "New tagging session", TrequoTheme.TEXT_LABEL, MUTED, true));
        card.addView(text(a, "Pick a focus. New focuses start guided; scaffolding "
                + "fades after a passed session in the same focus.",
                TrequoTheme.TEXT_BODY, INK, false));
        int sel = 0;
        for (int i = 0; i < ProTagging.FOCUSES.length; i++) {
            if (ProTagging.FOCUSES[i].equals(focus)) sel = i;
        }
        chipRow(a, card, ProTagging.FOCUSES, sel, i -> {
            focus = ProTagging.FOCUSES[i];
            rerender.run();
        });
        int passed = ProTagging.passedSessions(kv, focus);
        int stage = ProTagging.stageFor(passed);
        card.addView(text(a, ProTagging.stageLabel(stage) + " for " + focus
                        + " (passed sessions in this focus: " + passed + ")",
                TrequoTheme.TEXT_CAPTION, MUTED, false));

        List<StatsBombStore.Match> matches = new StatsBombStore(kv).all();
        card.addView(text(a, "StatsBomb match for accuracy feedback (optional)",
                TrequoTheme.TEXT_LABEL, MUTED, true));
        if (matches.isEmpty()) {
            card.addView(text(a, "No imported StatsBomb matches yet — you can still "
                    + "tag a video session; accuracy scoring needs imported event data.",
                    TrequoTheme.TEXT_BODY, INK, false));
        } else {
            card.addView(button(a, "No event data — video only"
                    + (pickedMatchId == 0 ? " ✓" : ""), pickedMatchId == 0, () -> {
                pickedMatchId = 0;
                rerender.run();
            }));
            for (StatsBombStore.Match m : matches) {
                final long id = m.id;
                String label = m.homeTeam + " v " + m.awayTeam
                        + (m.truncated ? " (trimmed sample)" : "")
                        + (pickedMatchId == id ? " ✓" : "");
                card.addView(button(a, label, pickedMatchId == id, () -> {
                    pickedMatchId = id;
                    rerender.run();
                }));
            }
        }

        StudyMatches.ensureLoaded(a);
        List<StudyMatches.Match> videos = StudyMatches.verifiedOnly();
        if (!videos.isEmpty()) {
            card.addView(text(a, "Study video (official YouTube embed)",
                    TrequoTheme.TEXT_LABEL, MUTED, true));
            int shown = 0;
            for (StudyMatches.Match v : videos) {
                if (shown++ >= 6) break;
                final String vid = v.youtubeId;
                card.addView(button(a, "▶ " + v.title() + " · " + v.channel
                        + (vid.equals(pickedVideoId) ? " ✓" : ""),
                        vid.equals(pickedVideoId), () -> {
                            pickedVideoId = vid;
                            rerender.run();
                        }));
            }
        }

        final EditText title = edit(a, "Session title (e.g. Pressing — first half)", "", 1);
        card.addView(title);
        card.addView(button(a, "Start tagging", true, () -> {
            String t = title.getText() == null ? "" : title.getText().toString();
            if (t.trim().isEmpty()) t = focus + " tagging";
            ProTagging.Session s = ProTagging.newSession(kv, t, pickedMatchId,
                    pickedVideoId, focus, stage, System.currentTimeMillis());
            if (s == null) {
                PremiumUi.toast(a, "Session not saved on this device");
                return;
            }
            sessionId = s.id;
            feedbackShown = false;
            evidenceRecorded = false;
            coachLine = "";
            selectedTagId = "";
            manual.set(0, System.currentTimeMillis());
            manual.pause(System.currentTimeMillis());
            rerender.run();
        }));

        if (!data.sessions.isEmpty()) {
            LinearLayout past = card(a, parent, 0);
            past.addView(text(a, "Saved sessions", TrequoTheme.TEXT_LABEL, MUTED, true));
            for (ProTagging.Session s : data.sessions) {
                final String id = s.id;
                int n = data.tagsOf(id).size();
                past.addView(button(a, s.title + " · " + n + " tags"
                        + (s.finished ? (s.passed ? " · passed" : " · finished") : " · open"),
                        false, () -> {
                            sessionId = id;
                            feedbackShown = s.finished;
                            rerender.run();
                        }));
            }
        }
    }

    // ---- Guided stage ----------------------------------------------------------

    private void guidedCard(LinearLayout parent, ProTagging.Session session) {
        LinearLayout card = card(a, parent, TrequoTheme.accent());
        card.addView(text(a, "Guided tag-along", TrequoTheme.TEXT_LABEL,
                TrequoTheme.accent(), true));
        for (String prompt : ProTagging.guidedPrompts(session.focus)) {
            card.addView(text(a, "· " + prompt, TrequoTheme.TEXT_BODY, INK, false));
        }
        card.addView(text(a, "Model tags (authored example — hypothetical, not a "
                + "real match, never scored):", TrequoTheme.TEXT_CAPTION, MUTED, true));
        for (ProTagging.Tag t : ProTagging.modelTags(session.focus)) {
            card.addView(text(a, ProTagging.tagLine(t)
                    + (t.read.isEmpty() ? "" : "\n  Read: " + t.read),
                    TrequoTheme.TEXT_BODY, MUTED, false));
        }
    }

    // ---- Clock -------------------------------------------------------------------

    private void clockCard(LinearLayout parent, ProTagging.Session session) {
        LinearLayout card = card(a, parent, 0);
        long wall = System.currentTimeMillis();
        VideoClock bridge = StudyClockBridge.live();
        long videoMs = bridge == null ? -1 : bridge.currentPositionMs();
        EventVideoSync.Calibration cal = EventVideoSync.calibrationFor(
                kv, session.matchId, session.videoId);
        ProTagging.Capture capture = ProTagging.capture(videoMs,
                cal == null ? null : cal.offsetMs, manual, wall);
        card.addView(text(a, "Match clock " + ProTagging.clock(manual.nowMs(wall))
                        + (manual.running() ? " · running" : " · paused")
                        + "  ·  video " + (videoMs < 0 ? "not connected"
                                : ProTagging.clock(videoMs))
                        + (cal == null ? " · kick-off not calibrated" : " · calibrated"),
                TrequoTheme.TEXT_HEADING, INK, true));
        card.addView(text(a, capture.honestyLine() + " The YouTube clock is polled "
                + "(~0.5s), not frame-accurate; before the player is ready it says "
                + "nothing and the manual clock carries the tag.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(halfButton(manual.running() ? "Pause clock" : "Start clock", () -> {
            long now = System.currentTimeMillis();
            if (manual.running()) manual.pause(now); else manual.start(now);
            rerender.run();
        }));
        row.addView(halfButton("Refresh clock", rerender));
        card.addView(row);
        LinearLayout row2 = new LinearLayout(a);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(halfButton("−10s", () -> {
            manual.nudge(-10_000, System.currentTimeMillis());
            rerender.run();
        }));
        row2.addView(halfButton("+10s", () -> {
            manual.nudge(10_000, System.currentTimeMillis());
            rerender.run();
        }));
        card.addView(row2);
        if (!session.videoId.isEmpty()) {
            card.addView(button(a, "▶ Open study video (YouTube embed)", false,
                    () -> StudyVideoActivity.open(a, session.videoId, null, null,
                            Math.max(0, videoMs))));
            card.addView(button(a, "This video moment is kick-off (calibrate)", false, () -> {
                long pos = StudyClockBridge.live().currentPositionMs();
                if (pos < 0) {
                    ActivityStage.banner(a, "Player clock not connected yet — open the video first");
                    return;
                }
                EventVideoSync.Calibration saved = EventVideoSync.calibrate(
                        kv, session.matchId, session.videoId, pos,
                        System.currentTimeMillis());
                ActivityStage.banner(a, saved == null ? "Calibration not saved" : "Kick-off calibrated at video " + ProTagging.clock(pos));
                rerender.run();
            }));
        }
    }

    private android.widget.Button halfButton(String label, Runnable action) {
        android.widget.Button b = button(a, label, false, action);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return b;
    }

    // ---- One-tap tag pad -----------------------------------------------------------

    private void tagPad(LinearLayout parent, ProTagging.Session session) {
        LinearLayout card = card(a, parent, 0);
        card.addView(text(a, "One tap tags it now — label and note after",
                TrequoTheme.TEXT_LABEL, MUTED, true));
        ProTagging.Category[] cats = ProTagging.Category.values();
        for (int i = 0; i < cats.length; i += 2) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            final ProTagging.Category first = cats[i];
            row.addView(halfButton(first.label, () -> addTag(session, first)));
            if (i + 1 < cats.length) {
                final ProTagging.Category c = cats[i + 1];
                row.addView(halfButton(c.label, () -> addTag(session, c)));
            }
            card.addView(row);
        }
        if (!lastAddedId.isEmpty()) {
            card.addView(button(a, "Undo last tag", false, () -> {
                ProTagging.Tag removed = ProTagging.deleteTag(kv, lastAddedId);
                if (removed != null) lastDeleted = removed;
                lastAddedId = "";
                rerender.run();
            }));
        }
        if (lastDeleted != null) {
            card.addView(button(a, "Restore deleted tag (" + lastDeleted.clockLabel()
                    + " " + lastDeleted.category.label + ")", false, () -> {
                if (ProTagging.restoreTag(kv, lastDeleted)) lastDeleted = null;
                rerender.run();
            }));
        }
    }

    private void addTag(ProTagging.Session session, ProTagging.Category category) {
        long wall = System.currentTimeMillis();
        long videoMs = StudyClockBridge.live().currentPositionMs();
        EventVideoSync.Calibration cal = EventVideoSync.calibrationFor(
                kv, session.matchId, session.videoId);
        ProTagging.Capture capture = ProTagging.capture(videoMs,
                cal == null ? null : cal.offsetMs, manual, wall);
        ProTagging.Tag tag = new ProTagging.Tag();
        tag.sessionId = session.id;
        tag.matchMs = capture.matchMs;
        tag.videoMs = capture.videoMs;
        tag.period = capture.matchMs >= 45 * 60_000L ? 2 : 1;
        tag.category = category;
        tag.theme = session.focus;
        tag.timeSource = capture.source;
        ProTagging.Tag saved = ProTagging.addTag(kv, tag, wall);
        if (saved == null) {
            PremiumUi.toast(a, "Tag not saved on this device");
            return;
        }
        lastAddedId = saved.id;
        selectedTagId = saved.id;
        ActivityStage.banner(a, "Tagged " + saved.clockLabel() + " " + category.label + " (" + capture.source + ")");
        rerender.run();
    }

    // ---- Live timeline --------------------------------------------------------------

    private void timelineCard(LinearLayout parent, ProTagging.Session session) {
        ProTagging.Data data = ProTagging.load(kv);
        List<ProTagging.Tag> all = data.tagsOf(session.id);
        LinearLayout card = card(a, parent, 0);
        card.addView(text(a, "Timeline · " + all.size() + " tags (builds live)",
                TrequoTheme.TEXT_LABEL, MUTED, true));
        String[] phaseLabels = new String[ProTagging.PHASES.length + 1];
        phaseLabels[0] = "All phases";
        System.arraycopy(ProTagging.PHASES, 0, phaseLabels, 1, ProTagging.PHASES.length);
        int phaseSel = 0;
        for (int i = 0; i < ProTagging.PHASES.length; i++) {
            if (ProTagging.PHASES[i].equals(phaseFilter)) phaseSel = i + 1;
        }
        chipRow(a, card, phaseLabels, phaseSel, i -> {
            phaseFilter = i == 0 ? "" : ProTagging.PHASES[i - 1];
            rerender.run();
        });
        String[] qualityLabels = new String[ProTagging.QUALITIES.length + 1];
        qualityLabels[0] = "All quality";
        System.arraycopy(ProTagging.QUALITIES, 0, qualityLabels, 1,
                ProTagging.QUALITIES.length);
        int qualitySel = 0;
        for (int i = 0; i < ProTagging.QUALITIES.length; i++) {
            if (ProTagging.QUALITIES[i].equals(qualityFilter)) qualitySel = i + 1;
        }
        chipRow(a, card, qualityLabels, qualitySel, i -> {
            qualityFilter = i == 0 ? "" : ProTagging.QUALITIES[i - 1];
            rerender.run();
        });
        String[] groups = {"phase", "team", "theme", "quality", "category"};
        int groupSel = 0;
        for (int i = 0; i < groups.length; i++) if (groups[i].equals(groupBy)) groupSel = i;
        chipRow(a, card, new String[]{"By phase", "By team", "By theme", "By quality",
                "By category"}, groupSel, i -> {
            groupBy = groups[i];
            rerender.run();
        });

        List<ProTagging.Tag> shown = ProTagging.filter(all, phaseFilter, "",
                "", qualityFilter, null);
        if (shown.isEmpty()) {
            card.addView(text(a, all.isEmpty()
                    ? "No tags yet. Start the clock, watch, tap a category the moment "
                            + "it happens."
                    : "No tags match this filter.", TrequoTheme.TEXT_BODY, INK, false));
            return;
        }
        for (Map.Entry<String, List<ProTagging.Tag>> e
                : ProTagging.groupBy(shown, groupBy).entrySet()) {
            card.addView(text(a, e.getKey() + " (" + e.getValue().size() + ")",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.accent(), true));
            for (ProTagging.Tag t : e.getValue()) {
                final String id = t.id;
                card.addView(button(a, t.clockLabel() + " " + t.category.label
                        + (t.label.isEmpty() ? "" : " — " + t.label)
                        + (t.marks.isEmpty() ? "" : " ⌖" + t.marks.size())
                        + (id.equals(selectedTagId) ? " ✓" : ""),
                        id.equals(selectedTagId), () -> {
                            selectedTagId = id;
                            pendingMarkStart = null;
                            rerender.run();
                        }));
            }
        }
    }

    // ---- Edit + telestration -----------------------------------------------------------

    private void selectedTagCard(LinearLayout parent, ProTagging.Session session) {
        ProTagging.Data data = ProTagging.load(kv);
        ProTagging.Tag tag = null;
        for (ProTagging.Tag t : data.tagsOf(session.id)) {
            if (t.id.equals(selectedTagId)) tag = t;
        }
        if (tag == null) return;
        final ProTagging.Tag selected = tag;
        LinearLayout card = card(a, parent, TrequoTheme.accent());
        card.addView(text(a, "Tag " + selected.clockLabel() + " · "
                + selected.category.label + " (" + selected.timeSource + ")",
                TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true));
        final EditText label = edit(a, "Label (three words)", selected.label, 1);
        final EditText team = edit(a, "Team (exact name for accuracy matching)",
                selected.team, 1);
        final EditText note = edit(a, "Quick note — what happened", selected.note, 2);
        final EditText read = edit(a, "Your read / decision — what should happen",
                selected.read, 2);
        card.addView(label);
        card.addView(team);
        card.addView(note);
        card.addView(read);
        int phaseSel = 0;
        for (int i = 0; i < ProTagging.PHASES.length; i++) {
            if (ProTagging.PHASES[i].equals(selected.phase)) phaseSel = i;
        }
        chipRow(a, card, ProTagging.PHASES, phaseSel, i -> {
            selected.phase = ProTagging.PHASES[i];
            ProTagging.updateTag(kv, selected);
            rerender.run();
        });
        int qualitySel = ProTagging.QUALITIES.length - 1;
        for (int i = 0; i < ProTagging.QUALITIES.length; i++) {
            if (ProTagging.QUALITIES[i].equals(selected.quality)) qualitySel = i;
        }
        chipRow(a, card, ProTagging.QUALITIES, qualitySel, i -> {
            selected.quality = ProTagging.QUALITIES[i];
            ProTagging.updateTag(kv, selected);
            rerender.run();
        });
        card.addView(button(a, "Save tag edits", true, () -> {
            selected.label = textOf(label);
            selected.team = textOf(team);
            selected.note = textOf(note);
            selected.read = textOf(read);
            ActivityStage.banner(a, ProTagging.updateTag(kv, selected) ? "Tag saved" : "Tag not saved");
            rerender.run();
        }));
        card.addView(button(a, "Delete tag (undo available)", false, () -> {
            ProTagging.Tag removed = ProTagging.deleteTag(kv, selected.id);
            if (removed != null) lastDeleted = removed;
            selectedTagId = "";
            rerender.run();
        }));

        card.addView(text(a, "Telestration-lite — draw on the pitch, not the footage. "
                + "Pick a mark, tap the canvas (arrows/zones take two taps).",
                TrequoTheme.TEXT_CAPTION, MUTED, true));
        String[] kinds = {"Arrow", "Zone", "Highlight", "Marker"};
        chipRow(a, card, kinds, markKind.ordinal(), i -> {
            markKind = ProTagging.MarkKind.values()[i];
            pendingMarkStart = null;
            rerender.run();
        });
        PitchCanvas canvas = new PitchCanvas(selected, (x, y) -> {
            if (markKind == ProTagging.MarkKind.ARROW
                    || markKind == ProTagging.MarkKind.ZONE) {
                if (pendingMarkStart == null) {
                    pendingMarkStart = new double[]{x, y};
                    ActivityStage.banner(a, "Start set — tap the end point");
                    return;
                }
                selected.marks.add(new ProTagging.Mark(markKind,
                        pendingMarkStart[0], pendingMarkStart[1], x, y, selected.label));
                pendingMarkStart = null;
            } else {
                selected.marks.add(new ProTagging.Mark(markKind, x, y, x, y,
                        selected.label));
            }
            ProTagging.updateTag(kv, selected);
            rerender.run();
        });
        card.addView(canvas, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 200)));
        if (!selected.marks.isEmpty()) {
            card.addView(button(a, "Remove last mark", false, () -> {
                selected.marks.remove(selected.marks.size() - 1);
                ProTagging.updateTag(kv, selected);
                rerender.run();
            }));
        }
    }

    private static String textOf(EditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    /** Pitch canvas carrying one tag's marks; taps report 120x80 pitch coordinates. */
    final class PitchCanvas extends View {
        private final ProTagging.Tag tag;
        private final java.util.function.BiConsumer<Double, Double> onTap;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PitchCanvas(ProTagging.Tag tag, java.util.function.BiConsumer<Double, Double> onTap) {
            super(a);
            this.tag = tag;
            this.onTap = onTap;
            setMinimumHeight(PremiumUi.dp(a, 200));
            setContentDescription("Pitch canvas for tag at " + tag.clockLabel()
                    + " with " + tag.marks.size() + " annotation mark(s). "
                    + "Tap to place the selected mark.");
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.TAG_BOARD);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(PremiumUi.TAG_CHALK);
            paint.setStrokeWidth(2);
            canvas.drawRect(2, 2, w - 2, h - 2, paint);
            canvas.drawLine(w / 2, 0, w / 2, h, paint);
            canvas.drawCircle(w / 2, h / 2, h * 0.16f, paint);
            canvas.drawRect(0, h * 0.22f, w * 0.15f, h * 0.78f, paint);
            canvas.drawRect(w * 0.85f, h * 0.22f, w, h * 0.78f, paint);
            paint.setColor(TrequoTheme.accent());
            paint.setStrokeWidth(4);
            for (ProTagging.Mark m : tag.marks) {
                float x1 = (float) (m.x1 / 120 * w), y1 = (float) (m.y1 / 80 * h);
                float x2 = (float) (m.x2 / 120 * w), y2 = (float) (m.y2 / 80 * h);
                if (m.kind == ProTagging.MarkKind.ARROW) {
                    canvas.drawLine(x1, y1, x2, y2, paint);
                    canvas.drawCircle(x2, y2, 7, paint);
                } else if (m.kind == ProTagging.MarkKind.ZONE) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setAlpha(70);
                    canvas.drawRect(Math.min(x1, x2), Math.min(y1, y2),
                            Math.max(x1, x2), Math.max(y1, y2), paint);
                    paint.setAlpha(255);
                    paint.setStyle(Paint.Style.STROKE);
                } else if (m.kind == ProTagging.MarkKind.HIGHLIGHT) {
                    canvas.drawCircle(x1, y1, h * 0.09f, paint);
                } else {
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(x1, y1, 8, paint);
                    paint.setStyle(Paint.Style.STROKE);
                }
            }
            if (pendingMarkStart != null) {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle((float) (pendingMarkStart[0] / 120 * w),
                        (float) (pendingMarkStart[1] / 80 * h), 8, paint);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                double x = Math.max(0, Math.min(120, event.getX() / getWidth() * 120));
                double y = Math.max(0, Math.min(80, event.getY() / getHeight() * 80));
                onTap.accept(x, y);
                performClick();
                return true;
            }
            return true;
        }

        @Override public boolean performClick() {
            return super.performClick();
        }
    }

    // ---- Feedback -----------------------------------------------------------------------

    private void feedbackCard(LinearLayout parent, ProTagging.Session session) {
        ProTagging.Data data = ProTagging.load(kv);
        List<ProTagging.Tag> tags = data.tagsOf(session.id);
        StatsBombStore.Match match = null;
        for (StatsBombStore.Match m : new StatsBombStore(kv).all()) {
            if (m.id == session.matchId) match = m;
        }
        ProTagging.Accuracy acc = match == null ? null : ProTagging.score(tags,
                match.events, session.segmentStartMs, session.segmentEndMs,
                ProTagging.DEFAULT_TOLERANCE_SECONDS);
        ProTagging.Rubric rubric = ProTagging.rubric(tags, acc);
        ProTagging.FollowUp followUp = ProTagging.testedNextTime(session, tags, acc);

        LinearLayout card = card(a, parent, TrequoTheme.accent());
        card.addView(text(a, "Stage 3 · Feedback", TrequoTheme.TEXT_LABEL,
                TrequoTheme.accent(), true));
        if (acc == null) {
            card.addView(text(a, "No imported StatsBomb match linked, so tagging "
                    + "accuracy is not scored — the rubric below grades the craft, "
                    + "and nothing is invented.", TrequoTheme.TEXT_BODY, INK, false));
        } else {
            card.addView(text(a, acc.summaryLine(), TrequoTheme.TEXT_BODY, INK, false));
            card.addView(text(a, ProTagging.ACCURACY_LIMIT,
                    TrequoTheme.TEXT_CAPTION, MUTED, false));
            if (match.truncated) {
                card.addView(text(a, "⚠ This match is a trimmed sample: missed/false-"
                        + "positive counts cover only the events present on device.",
                        TrequoTheme.TEXT_BODY, TrequoTheme.WARNING, true));
            }
            for (Map.Entry<String, int[]> e : acc.byCategory.entrySet()) {
                int[] v = e.getValue();
                card.addView(text(a, e.getKey() + ": matched " + v[0]
                        + " · missed " + v[1] + " · false positives " + v[2],
                        TrequoTheme.TEXT_BODY, MUTED, false));
            }
            if (!acc.missedLines.isEmpty()) {
                card.addView(text(a, "Missed reference events:",
                        TrequoTheme.TEXT_CAPTION, MUTED, true));
                for (String line : acc.missedLines) {
                    card.addView(text(a, "· " + line, TrequoTheme.TEXT_BODY, INK, false));
                }
            }
        }
        card.addView(text(a, "Rubric " + rubric.score + "/" + rubric.max
                + " (bar: half — craft completeness, not a mastery grade)",
                TrequoTheme.TEXT_HEADING, INK, true));
        for (String line : rubric.lines) {
            card.addView(text(a, line, TrequoTheme.TEXT_BODY, INK, false));
        }
        card.addView(text(a, "Tested next time: " + followUp.text,
                TrequoTheme.TEXT_BODY, INK, false));

        if (!coachLine.isEmpty()) {
            card.addView(text(a, coachLine, TrequoTheme.TEXT_BODY, INK, false));
        }
        card.addView(button(a, "Coach K: challenge my tagging", false, () -> {
            List<String> dataLines = new ArrayList<>();
            dataLines.add("Focus: " + session.focus + ", tags: " + tags.size());
            if (acc != null) dataLines.add(acc.summaryLine());
            dataLines.add("Rubric " + rubric.score + "/" + rubric.max);
            String answer = tags.isEmpty() ? "No tags recorded."
                    : ProTagging.tagLine(tags.get(0));
            new CoachKChallenge(a.coachAsk()).request(answer,
                    "tagging:" + session.focus,
                    "Pro-workflow tagging session: " + session.title, dataLines,
                    new Challenger.Callback() {
                        @Override public void onChallenge(Challenger.Challenge challenge) {
                            coachLine = "Coach K: " + challenge.text;
                            rerender.run();
                        }

                        @Override public void onUnavailable(String reason) {
                            coachLine = reason + " — the feedback above still stands.";
                            rerender.run();
                        }
                    });
        }));

        card.addView(button(a, evidenceRecorded
                ? "Evidence recorded ✓" : "Record portfolio evidence + follow-up",
                !evidenceRecorded, () -> {
                    if (evidenceRecorded) return;
                    boolean passed = rubric.passed();
                    ProTagging.finishSession(kv, session.id, passed,
                            acc == null ? "" : acc.summaryLine());
                    PracticalPortfolio.LabEntry entry = PracticalPortfolio.lab(
                            PracticalPortfolio.LabEntry.KIND_ASSESSED,
                            "Pro tagging: " + session.focus,
                            session.title + " · " + tags.size() + " tags · rubric "
                                    + rubric.score + "/" + rubric.max
                                    + (acc == null ? "" : " · " + acc.summaryLine())
                                    + " · Next: " + followUp.text,
                            passed, "tagging:" + session.focus + ":" + session.id);
                    boolean saved = false;
                    if (entry != null) {
                        PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
                        PracticalPortfolio portfolio = store.load();
                        portfolio.labEntries.add(entry);
                        saved = store.save(portfolio);
                    }
                    String outcome = "";
                    if (followUp.metric != null) {
                        OutcomeCheck.Check check = OutcomeCheck.record(kv,
                                System.currentTimeMillis(), "tagging:" + session.id,
                                followUp.text, followUp.team, followUp.metric,
                                followUp.threshold, true, 0, session.matchId);
                        outcome = check == null ? " Follow-up kept as text (not testable yet)."
                                : " Tested-next-time check recorded for the next imported match.";
                    }
                    evidenceRecorded = saved;
                    ActivityStage.banner(a, (saved ? "Recorded in portfolio evidence." : "Evidence not saved on this device.") + outcome);
                    rerender.run();
                }));

        card.addView(button(a, "Share tagged report (text)", false, () -> share(
                "text/plain", ProTagging.exportText(session, tags, acc, followUp),
                "Share tagged analysis")));
        card.addView(button(a, "Share tagged report (HTML + pitch diagrams)", false,
                () -> share("text/html",
                        ProTagging.exportHtml(session, tags, acc, followUp),
                        "Share tagged analysis")));
        card.addView(button(a, "Share session data (JSON, re-importable)", false,
                () -> share("application/json", ProTagging.exportJson(session, tags),
                        "Share tagging session")));
    }

    private void share(String type, String body, String chooser) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(type);
        send.putExtra(Intent.EXTRA_SUBJECT, "Tagged analysis");
        send.putExtra(Intent.EXTRA_TEXT, body);
        try {
            a.startActivity(Intent.createChooser(send, chooser));
        } catch (Exception e) {
            ActivityStage.banner(a, "Nothing on this device can share this");
        }
    }
}
