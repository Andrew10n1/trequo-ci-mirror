package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Analyse → Study log. Visual logging for studying a PRO match on YouTube: tap the pitch
 * where it happens, tap the timeline (or let the video clock supply the time), pick the
 * moment from the coloured chip row, save. No forms: the only typing in the whole screen
 * is an optional one-word note and the name of a brand-new event type.
 *
 * <p>The screen logs against the current study match ({@link StudyLogStore#current()}), which
 * the StatsBomb-import / YouTube-player lane sets before navigating here — see
 * {@link #openFor}. Until a lane sets one, the screen shows an honest empty state instead
 * of logging against a match that does not exist. The video clock comes from
 * {@code MainActivity.studyVideoClock} ({@link VideoClock}); until the YouTube player lane
 * supplies one it is {@link VideoClock#NONE} and saved entries carry videoMs -1 / minute 0,
 * labelled "--:--" — the time is shown as unknown, never invented.</p>
 *
 * <p>Entries are rendered back as markers on the pitch (StudyLogPitchView) and ticks on the
 * timeline strip below it, so the log is read back visually, the same way it was captured.
 * The video+data lane renders the same entries as an overlay from
 * {@link StudyLogStore#forMatch} — see that class for the read shape.</p>
 */
final class StudyLogScreen {
    private final MainActivity a;
    private final StudyLogStore logs;
    private final CustomEventTypeStore types;
    private final VideoClock clock;

    private StudyLogStore.StudyMatch current;
    private String selectedTypeId;
    private Float pendingX;
    private Float pendingY;
    private Long tappedVideoMs;
    private int newTypeColourIndex;

    private LinearLayout chipRow;
    private LinearLayout newTypeRow;
    private EditText newTypeName;
    private LinearLayout swatchRow;
    private TextView pendingCaption;
    private TextView timeCaption;
    private Button saveButton;
    private EditText labelEdit;
    private StudyLogPitchView pitchView;
    private TimelineStripView timelineView;

    StudyLogScreen(MainActivity activity) {
        this.a = activity;
        this.logs = new StudyLogStore(new StoreKeyValue(activity.store));
        this.types = new CustomEventTypeStore(new StoreKeyValue(activity.store));
        this.clock = activity.studyVideoClock == null ? VideoClock.NONE : activity.studyVideoClock;
    }

    /** Lets the lane that picks a pro match open this screen for that match in one call. */
    static void openFor(MainActivity activity, StudyLogStore.StudyMatch match) {
        new StudyLogStore(new StoreKeyValue(activity.store)).setCurrent(match);
        activity.showPage("studylog");
    }

    private boolean german() {
        return "de".equals(java.util.Locale.getDefault().getLanguage());
    }

    void render() {
        a.body.removeAllViews();
        a.addButtonExplicit("\u2190 Analyse", false, () -> a.showPageBack("analyse"));
        a.addTitle(german() ? "Studienprotokoll" : "Study log");
        // Exhibit order (matchlab22): chain, uncertainty and
        // capability as framed plaques above pitch, timeline
        // and logged figures, EN+DE, gold nowhere added.
        a.body.addView(MatchLabExhibit.chainStrip(a, german()));
        a.body.addView(MatchLabExhibit.uncertaintyPlaque(a, german(), null));
        a.body.addView(MatchLabExhibit.capabilityPlaque(a, german()));
        current = logs.current();
        if (current == null) {
            a.body.addView(TrequoUi.stateCard(a, "empty", a.getString(R.string.uiux_nopromatch_title),
                    german() ? "W\u00e4hle zuerst ein Profispiel zum Studieren \u2014 die Videostudienliste setzt es \u2014 und protokolliere dann hier durch Tippen auf das Feld, was du siehst."
                            : "Pick a pro match to study first — the video study list sets it — then come back here and log what you see by tapping the pitch.",
                    german() ? "Zur\u00fcck zu Analyse" : "Back to Analyse", () -> a.showPageBack("analyse")));
            return;
        }
        paintMatchLine();
        paintPitch();
        paintChips();
        paintNewTypeRow();
        paintTimeline();
        paintSaveRow();
        paintLogged();
    }

    private void paintMatchLine() {
        String title = current.title.isEmpty()
                ? (german() ? "Profispiel-Studie" : "Pro match study") : current.title;
        a.body.addView(text(a, title, TrequoTheme.TEXT_BODY, INK, true));
        a.body.addView(text(a, german()
                        ? "Tippe auf dem Feld, wo es geschieht, w\u00e4hle den Moment, speichere. Die Zeit kommt von der Videouhr."
                        : "Tap the pitch where it happens, pick the moment, save. The time comes from the video clock.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    private void paintPitch() {
        LinearLayout card = card(a, a.body, TrequoTheme.accent());
        pitchView = new StudyLogPitchView(a);
        pitchView.setEntries(logs.forMatch(current.id));
        pitchView.setListener((x, y) -> {
            pendingX = x;
            pendingY = y;
            pitchView.setPending(x, y);
            pendingCaption.setText(pendingCaption.getContext().getString(R.string.lint_b_spot_set));
            refreshSaveState();
        });
        card.addView(pitchView, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 260)));
        pendingCaption = text(a, german() ? "Tippe auf das Feld, um den Ort zu setzen." : "Tap the pitch to set the spot.", TrequoTheme.TEXT_CAPTION, MUTED, false);
        card.addView(pendingCaption);
    }

    private void paintChips() {
        HorizontalScrollView scroll = new HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        // Not a focus stop (redfix86): unlabelled rail, chips are
        // the stops (see ProToolUi.hscroll).
        scroll.setFocusable(false);
        scroll.setFocusableInTouchMode(false);
        chipRow = column(a);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        scroll.addView(chipRow);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, PremiumUi.dp(a, 12), 0, 0);
        a.body.addView(scroll, lp);
        paintChipButtons();
    }

    private void paintChipButtons() {
        chipRow.removeAllViews();
        List<CustomEventTypeStore.EventType> all = types.all();
        if (selectedTypeId == null && !all.isEmpty()) selectedTypeId = all.get(0).id;
        for (CustomEventTypeStore.EventType t : all) {
            boolean selected = t.id.equals(selectedTypeId);
            TextView chip = TrequoUi.text(a, t.symbol + " \u00b7 " + t.name, TrequoTheme.TEXT_BODY,
                    selected ? TrequoTheme.BG : TrequoTheme.TEXT_SECONDARY, selected);
            chip.setBackground(selected
                    ? TrequoUi.fill(a, t.colour, 6, 0, 0)
                    : TrequoUi.fill(a, TrequoTheme.SURFACE, 6, t.colour, 1));
            chip.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
            chip.setMinHeight(PremiumUi.dp(a, 48));
            chip.setMinimumHeight(PremiumUi.dp(a, 48));
            chip.setGravity(android.view.Gravity.CENTER_VERTICAL);
            chip.setSelected(selected);
            chip.setContentDescription(t.name + (selected
                    ? (german() ? ", ausgew\u00e4hlt" : ", selected") : ""));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, 0, PremiumUi.dp(a, 8), 0);
            TrequoA11y.buttonRole(chip);
            chip.setOnClickListener(v -> {
                selectedTypeId = t.id;
                paintChipButtons();
                refreshSaveState();
            });
            chipRow.addView(chip, lp);
        }
        TextView add = TrequoUi.text(a, german() ? "+ Neuer Typ" : "+ New type",
                TrequoTheme.TEXT_BODY, TrequoTheme.accent(), false);
        add.setBackground(TrequoUi.fill(a, TrequoTheme.SURFACE, 6, TrequoTheme.accent(), 1));
        add.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 12), PremiumUi.dp(a, 8));
        add.setMinHeight(PremiumUi.dp(a, 48));
        add.setMinimumHeight(PremiumUi.dp(a, 48));
        add.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TrequoA11y.buttonRole(add);
        add.setOnClickListener(v -> {
            newTypeRow.setVisibility(newTypeRow.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        });
        chipRow.addView(add, new LinearLayout.LayoutParams(-2, -2));
    }

    private void paintNewTypeRow() {
        newTypeRow = column(a);
        newTypeRow.setVisibility(View.GONE);
        newTypeRow.addView(text(a, german()
                        ? "Benenne den Moment, den du immer wieder siehst \u2014 ein kurzer Name gen\u00fcgt."
                        : "Name the moment you keep seeing — one short name is enough.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        newTypeName = edit(a, german() ? "z. B. R\u00fcckpass, Dritter-Mann-Lauf" : "e.g. cutback, third-man run", "", 1);
        newTypeRow.addView(newTypeName);
        swatchRow = column(a);
        swatchRow.setOrientation(LinearLayout.HORIZONTAL);
        newTypeRow.addView(swatchRow);
        paintSwatches();
        LinearLayout actions = column(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button(a, german() ? "Typ hinzuf\u00fcgen" : "Add type", true, () -> {
            CustomEventTypeStore.EventType added = types.add(newTypeName.getText().toString(),
                    CustomEventTypeStore.PALETTE[newTypeColourIndex % CustomEventTypeStore.PALETTE.length]);
            if (added == null) {
                PremiumUi.toast(a, german() ? "Gib dem Typ zuerst einen kurzen Namen" : "Give the type a short name first");
                return;
            }
            selectedTypeId = added.id;
            newTypeName.setText("");
            newTypeRow.setVisibility(View.GONE);
            paintChipButtons();
            refreshSaveState();
        }));
        actions.addView(button(a, german() ? "Abbrechen" : "Cancel", false, () -> newTypeRow.setVisibility(View.GONE)));
        newTypeRow.addView(actions);
        a.body.addView(newTypeRow);
    }

    private void paintSwatches() {
        swatchRow.removeAllViews();
        for (int i = 0; i < CustomEventTypeStore.PALETTE.length; i++) {
            final int index = i;
            TextView dot = TrequoUi.text(a, i == newTypeColourIndex ? "\u25c9" : "\u25cf",
                    TrequoTheme.TEXT_TITLE, CustomEventTypeStore.PALETTE[i], false);
            dot.setPadding(PremiumUi.dp(a, 6), PremiumUi.dp(a, 4), PremiumUi.dp(a, 6), PremiumUi.dp(a, 4));
            // W5: colour dots are tappable swatches, not glyphs: 48dp floor both ways.
            dot.setMinWidth(PremiumUi.dp(a, 48));
            dot.setMinimumWidth(PremiumUi.dp(a, 48));
            dot.setMinHeight(PremiumUi.dp(a, 48));
            dot.setMinimumHeight(PremiumUi.dp(a, 48));
            dot.setGravity(android.view.Gravity.CENTER);
            dot.setSelected(i == newTypeColourIndex);
            dot.setContentDescription((german() ? "Farbe " : "Colour ") + (i + 1)
                    + (i == newTypeColourIndex
                            ? (german() ? ", ausgew\u00e4hlt" : ", selected") : ""));
            TrequoA11y.buttonRole(dot);
            dot.setOnClickListener(v -> {
                newTypeColourIndex = index;
                paintSwatches();
            });
            swatchRow.addView(dot);
        }
    }

    private void paintTimeline() {
        timelineView = new TimelineStripView(a);
        timelineView.setEntries(logs.forMatch(current.id));
        timelineView.setDurationMs(clock.durationMs());
        timelineView.setPlayheadMs(clock.currentPositionMs());
        timelineView.setListener(videoMs -> {
            tappedVideoMs = videoMs;
            refreshTimeCaption();
        });
        // W5: timeline strip is a tap target (seek): 48dp floor, was 44dp.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 48));
        lp.setMargins(0, PremiumUi.dp(a, 16), 0, 0);
        a.body.addView(timelineView, lp);
        timeCaption = text(a, "", TrequoTheme.TEXT_CAPTION, MUTED, false);
        a.body.addView(timeCaption);
        refreshTimeCaption();
    }

    private void refreshTimeCaption() {
        if (timeCaption == null) return;
        long videoMs = tappedVideoMs != null ? tappedVideoMs : clock.currentPositionMs();
        int minute = StudyLogTap.matchMinuteFor(videoMs, current.kickoffOffsetMs);
        String when = videoMs < 0
                ? (german() ? "Video --:-- \u00b7 noch keine Uhr verbunden"
                        : "Video --:-- \u00b7 no clock connected yet")
                : "Video " + StudyLogTap.clockLabel(videoMs) + (tappedVideoMs != null
                        ? (german() ? " (angetippt)" : " (tapped)")
                        : (german() ? " (jetzt)" : " (now)"));
        timeCaption.setText(timeCaption.getContext().getString(R.string.lint_b_match_time, when,
                minute <= 0 ? timeCaption.getContext().getString(R.string.lint_b_match_minute_unknown)
                        : timeCaption.getContext().getString(R.string.lint_b_match_minute, minute)));
    }

    private void paintSaveRow() {
        labelEdit = edit(a, german() ? "Ein-Wort-Notiz (optional)" : "One-word note (optional)", "", 1);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, PremiumUi.dp(a, 12), 0, 0);
        a.body.addView(labelEdit, lp);
        saveButton = button(a, german() ? "Protokoll speichern" : "Save log", true, () -> {
            if (pendingX == null || pendingY == null || selectedTypeId == null) return;
            CustomEventTypeStore.EventType type = types.byId(selectedTypeId);
            if (type == null) return;
            long videoMs = tappedVideoMs != null ? tappedVideoMs : clock.currentPositionMs();
            int minute = StudyLogTap.matchMinuteFor(videoMs, current.kickoffOffsetMs);
            StudyLogStore.Entry saved = logs.add(current.id, current.youtubeVideoId, type,
                    pendingX, pendingY, videoMs, minute, labelEdit.getText().toString());
            if (saved == null) {
                PremiumUi.toast(a, german() ? "Dieser Moment wurde nicht gespeichert" : "That moment was not saved");
                return;
            }
            render();
        });
        a.body.addView(saveButton);
        refreshSaveState();
    }

    private void refreshSaveState() {
        if (saveButton == null) return;
        saveButton.setEnabled(pendingX != null && pendingY != null && selectedTypeId != null);
    }

    private void paintLogged() {
        List<StudyLogStore.Entry> mine = logs.forMatch(current.id);
        LinearLayout card = card(a, a.body, TrequoTheme.accent());
        card.addView(text(a, german() ? "Protokollierte Momente" : "Logged moments", TrequoTheme.TEXT_LABEL, INK, true));
        if (mine.isEmpty()) {
            card.addView(text(a, german()
                            ? "Noch nichts protokolliert. Markierungen erscheinen auf Feld und Zeitleiste oben, sobald du protokollierst."
                            : "Nothing logged yet. Markers will sit on the pitch and the timeline above as you log them.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
            return;
        }
        for (StudyLogStore.Entry e : mine) {
            LinearLayout row = column(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            TextView dot = TrequoUi.text(a, e.symbol.isEmpty() ? "\u25cf" : e.symbol, TrequoTheme.TEXT_BODY,
                    TrequoTheme.BG, true);
            dot.setBackground(TrequoUi.fill(a, e.colour, 6, 0, 0));
            dot.setPadding(PremiumUi.dp(a, 10), PremiumUi.dp(a, 4), PremiumUi.dp(a, 10), PremiumUi.dp(a, 4));
            row.addView(dot);
            TextView line = text(a, StudyLogStore.line(e), TrequoTheme.TEXT_BODY, INK, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8), 0);
            row.addView(line, lp);
            row.addView(button(a, german() ? "Entfernen" : "Remove", false, () ->
                // Destructive, no undo (route audit (b) slice 7): confirm
                // first, naming the logged moment that goes.
                ActivityStage.confirmSheetDestructive(a,
                        german() ? "Diesen protokollierten Moment entfernen?" : "Remove this logged moment?",
                        StudyLogStore.line(e)
                                + (german() ? "\n\nEr verl\u00e4sst das Studienprotokoll dieses Spiels. Das kann nicht r\u00fcckg\u00e4ngig gemacht werden."
                                        : "\n\nIt leaves this match's study log. This cannot be undone."),
                        german() ? "Entfernen" : "Remove",
                        german() ? "Moment behalten" : "Keep moment", () -> {
                            logs.remove(e.id);
                            render();
                        })));
            card.addView(row);
        }
    }

    /**
     * The video timeline as a strip: duration as the track, logged moments as coloured ticks,
     * the playhead as a white line. A tap sets the log time for the next save (it wins over the
     * live clock). With no clock connected the strip says so instead of drawing a fake timeline.
     */
    static final class TimelineStripView extends View {
        interface OnTimelineTap {
            void onTimelineTap(long videoMs);
        }

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.ArrayList<StudyLogStore.Entry> entries = new java.util.ArrayList<>();
        private OnTimelineTap listener;
        private long durationMs;
        private long playheadMs = -1;
        private float downX;
        private final AccessibilityNodeProvider a11yProvider;

        private boolean german() {
            return "de".equals(java.util.Locale.getDefault().getLanguage());
        }

        TimelineStripView(android.content.Context context) {
            super(context);
            setFocusable(true);
            setClickable(true);
            // Composite canvas: the tap is positional (a time on the strip),
            // so TalkBack gets virtual descendants — time stops and logged
            // moments in chronological order — not a Button on the strip.
            a11yProvider = CompositeA11y.provider(this, this::a11yItems);
            refreshDescription();
        }

        @Override
        public AccessibilityNodeProvider getAccessibilityNodeProvider() {
            return a11yProvider;
        }

        /**
         * Virtual descendants in chronological order: "Set log time to
         * m:ss" stops (about twelve across the duration, whole minutes)
         * merged with each logged moment tick, which sets the log time to
         * that moment — the same callback a tap at that x reports. With no
         * clock connected there are no children; the host description says
         * so, exactly as the drawn strip does.
         */
        private java.util.List<CompositeA11y.Item> a11yItems() {
            java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
            if (durationMs <= 0) return out;
            float left = getPaddingLeft();
            float w = Math.max(1f, getWidth() - getPaddingLeft() - getPaddingRight());
            float half = 24f * getResources().getDisplayMetrics().density;
            java.util.List<long[]> stops = new java.util.ArrayList<>();
            long stepMs = Math.max(60_000L,
                    Math.round(durationMs / 12.0 / 60_000.0) * 60_000L);
            for (long ms = 0; ms <= durationMs; ms += stepMs) stops.add(new long[]{ms, -1});
            if (stops.get(stops.size() - 1)[0] != durationMs) {
                stops.add(new long[]{durationMs, -1});
            }
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).videoMs >= 0) {
                    stops.add(new long[]{entries.get(i).videoMs, i});
                }
            }
            stops.sort((x, y) -> Long.compare(x[0], y[0]));
            for (long[] stop : stops) {
                final long ms = stop[0];
                float cx = left + (float) Math.min(ms, durationMs) / durationMs * w;
                Rect bounds = CompositeA11y.around(cx, getHeight() / 2f, half);
                if (stop[1] >= 0) {
                    StudyLogStore.Entry e = entries.get((int) stop[1]);
                    String label = (german() ? "Protokollierter Moment " : "Logged moment ") + clock(ms)
                            + (e.typeName != null && !e.typeName.isEmpty()
                                    ? " " + e.typeName : "")
                            + (german() ? ". Protokollzeit setzen auf " : ". Set log time to ") + clock(ms);
                    out.add(CompositeA11y.Item.button(label, bounds,
                            () -> { if (listener != null) listener.onTimelineTap(ms); }));
                } else {
                    out.add(CompositeA11y.Item.button(
                            (german() ? "Protokollzeit setzen auf " : "Set log time to ") + clock(ms), bounds,
                            () -> { if (listener != null) listener.onTimelineTap(ms); }));
                }
            }
            return out;
        }

        /** TalkBack alternative for the drawn strip: what the ticks and
            playhead mean, updated whenever the drawn state changes. The
            canvas-only "clock not connected" line is spoken too. */
        private void refreshDescription() {
            if (durationMs <= 0) {
                setContentDescription(german()
                        ? "Video-Zeitleiste. Videouhr noch nicht verbunden \u2014 tippe auf das Feld, um den Ort zu protokollieren, die Zeit bleibt leer."
                        : "Video timeline. Video clock not connected yet"
                                + " \u2014 tap the pitch to log the spot, time stays blank.");
                return;
            }
            StringBuilder sb = new StringBuilder(german() ? "Video-Zeitleiste, " : "Video timeline, ")
                    .append(clock(durationMs)).append(german()
                            ? " lang. Tippen, um die Protokollzeit zu setzen."
                            : " long. Tap to set the log time.");
            int ticks = 0;
            StringBuilder moments = new StringBuilder();
            for (StudyLogStore.Entry e : entries) {
                if (e.videoMs < 0) continue;
                ticks++;
                if (moments.length() > 0) moments.append(", ");
                moments.append(clock(e.videoMs));
                if (e.typeName != null && !e.typeName.isEmpty()) {
                    moments.append(" ").append(e.typeName);
                }
            }
            if (ticks == 0) {
                sb.append(german() ? " Noch keine protokollierten Momente auf der Zeitleiste." : " No logged moments on the timeline yet.");
            } else {
                sb.append(" ").append(ticks)
                        .append(ticks == 1
                                ? (german() ? " protokollierter Moment: " : " logged moment: ")
                                : (german() ? " protokollierte Momente: " : " logged moments: "))
                        .append(moments).append(".");
            }
            if (playheadMs >= 0) {
                sb.append(german() ? " Abspielkopf bei " : " Playhead at ").append(clock(Math.min(playheadMs, durationMs))).append(".");
            }
            setContentDescription(sb.toString());
        }

        private static String clock(long ms) {
            long totalSeconds = Math.max(0, ms) / 1000;
            return (totalSeconds / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", totalSeconds % 60);
        }

        void setEntries(List<StudyLogStore.Entry> entries) {
            this.entries.clear();
            if (entries != null) this.entries.addAll(entries);
            refreshDescription();
            CompositeA11y.changed(this);
            invalidate();
        }

        void setDurationMs(long durationMs) {
            this.durationMs = Math.max(0, durationMs);
            refreshDescription();
            CompositeA11y.changed(this);
            invalidate();
        }

        void setPlayheadMs(long playheadMs) {
            this.playheadMs = playheadMs;
            refreshDescription();
            CompositeA11y.changed(this);
            invalidate();
        }

        void setListener(OnTimelineTap listener) {
            this.listener = listener;
        }

        private final RectF drawScratchRect0 = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth() - getPaddingLeft() - getPaddingRight();
            float h = getHeight() - getPaddingTop() - getPaddingBottom();
            if (w <= 0 || h <= 0) return;
            float left = getPaddingLeft();
            float top = getPaddingTop() + h * 0.35f;
            float trackH = Math.max(6f, h * 0.3f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.SURFACE_RAISED);
            drawScratchRect0.set(left, top, left + w, top + trackH);
            canvas.drawRoundRect(drawScratchRect0, trackH / 2f, trackH / 2f, paint);
            if (durationMs <= 0) {
                paint.setColor(TrequoTheme.TEXT_MUTED);
                paint.setTextSize(PremiumUi.LABEL_SP * getResources().getDisplayMetrics().scaledDensity);
                String msg = german() ? "Videouhr noch nicht verbunden \u2014 tippe auf das Feld, Zeit bleibt leer." : "Video clock not connected yet — tap the pitch to log the spot, time stays blank.";
                canvas.drawText(msg, left, top + trackH + paint.getTextSize() + 4f, paint);
                return;
            }
            for (StudyLogStore.Entry e : entries) {
                if (e.videoMs < 0) continue;
                float x = left + ((float) e.videoMs / durationMs) * w;
                paint.setColor(e.colour);
                paint.setStrokeWidth(Math.max(3f, w / 300f));
                canvas.drawLine(x, top - 4f, x, top + trackH + 4f, paint);
            }
            if (playheadMs >= 0) {
                float x = left + ((float) Math.min(playheadMs, durationMs) / durationMs) * w;
                paint.setColor(PremiumUi.WHITE);
                paint.setStrokeWidth(Math.max(2f, w / 400f));
                canvas.drawLine(x, top - 6f, x, top + trackH + 6f, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float tapSlop = 12f * getResources().getDisplayMetrics().density;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    return true;
                case MotionEvent.ACTION_UP: {
                    if (Math.abs(event.getX() - downX) <= tapSlop && listener != null && durationMs > 0) {
                        performClick();
                        float w = getWidth() - getPaddingLeft() - getPaddingRight();
                        float fraction = w <= 0 ? 0 : (event.getX() - getPaddingLeft()) / w;
                        listener.onTimelineTap(StudyLogTap.videoMsForTap(fraction, durationMs));
                    }
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }
    }
}
