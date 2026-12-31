package com.pitchcraft.coach;

import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Tactical board as one exhibit room (2026-12-30): violet pitch is the
 * framed artwork, scenario name the huge serif plaque title under it, all
 * controls one inset plaque block. Engine: {@link PitchBoardView}. */
final class TacticalBoardScreen {
    private final MainActivity a;
    private final PitchBoardView board;
    private final LinearLayout root;

    private TextView title, kicker, readout, phaseCaption;
    private LinearLayout timeline;
    private android.widget.HorizontalScrollView timelineScroll;
    private LinearLayout formations;
    private LinearLayout tools;
    private TextView undoButton, redoButton, labelButton, deleteButton, playButton;
    private TextView prevPhaseButton, nextPhaseButton, restartButton, speedButton;
    private boolean withOpponent;
    private String formation = "";
    // Board25: phase cells kept for in-place repaint as
    // the shown pose moves; lastShownPhase guards the
    // repaint so it runs once per nearest-phase change,
    // never per playback frame.
    private final java.util.List<TextView> phaseCells =
            new java.util.ArrayList<>();
    private int lastShownPhase = -1;

    TacticalBoardScreen(MainActivity activity) {
        this.a = activity;
        this.board = new PitchBoardView(activity, activity.store);
        this.root = ProToolUi.column(activity);
    }

    /** Renders into the activity body. */
    void render() {
        ProToolUi.use(TrequoWorld.BOARD);
        a.body.addView(root, new LinearLayout.LayoutParams(-1, -2));
        View statusGap = new View(a);
        root.addView(statusGap, new LinearLayout.LayoutParams(1, ShellInsets.lastTopPx));
        // Board23: the entry wall lights with the room --
        // back row and recovery room 00 used to arrive
        // settled in one frame above a still-lighting
        // artwork, the first jump cut of the visit.
        java.util.List<View> entryRooms =
                new java.util.ArrayList<>();
        View back = backRow();
        root.addView(back);
        entryRooms.add(back);
        // A fresh board opens with a loaded 4-3-3 against a 4-4-2, as in the mockup; a saved board is left alone.
        // F-10: never auto-template over a corrupt saved board.
        if (board.isBlank() && !board.corruptBoardStashed()) { withOpponent = true; formation = "4-3-3"; board.applyTemplate(BoardFormations.templatePhases("4-3-3", true, "4-3-3")); }
        if (board.corruptBoardStashed() || board.corruptStashPresent()) {
            // Recovery is room 00 of the one index (board11):
            // the corrupt rows were unnumbered plaque rows
            // floating over the artwork with no room head,
            // the one board state outside the exhibit index.
            // Same words, handlers and confirmations; delete
            // carries the danger ink of room 07.
            View recoveryHead = BoardExhibit.sectionHead(a, "00",
                    BoardExhibit.word(a, "Recovery",
                            "Wiederherstellung"));
            root.addView(recoveryHead,
                    ProToolUi.lp(-1, -2, a, 0, 16, 0, 4));
            entryRooms.add(recoveryHead);
            if (board.corruptBoardStashed()) {
                View recoveryStart = BoardExhibit.plaqueAction(a, a.getString(R.string.coaching_board_corrupt),
                        a.getString(R.string.coaching_board_start_empty),
                        () -> { board.discardCorruptAndStartEmpty(); a.showPage("boardpro"); },
                        PremiumUi.CREAM, "0.1");
                root.addView(recoveryStart,
                        ProToolUi.lp(-1, -2, a, 0, 4, 0, 8));
                entryRooms.add(recoveryStart);
            }
            View recoveryExport = BoardExhibit.plaqueAction(a, a.getString(R.string.coaching_board_export_corrupt),
                    a.getString(R.string.coaching_board_export_corrupt), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("application/json");
                        send.putExtra(android.content.Intent.EXTRA_TEXT, board.corruptBoardRaw());
                        a.startActivity(android.content.Intent.createChooser(send,
                                a.getString(R.string.coaching_board_export_corrupt)));
                    }, PremiumUi.CREAM, "0.2");
            root.addView(recoveryExport,
                    ProToolUi.lp(-1, -2, a, 0, 4, 0, 8));
            entryRooms.add(recoveryExport);
            // F-10: the kept unreadable copy can be deleted explicitly;
            // it is not kept forever with no way out.
            View recoveryDelete = BoardExhibit.plaqueAction(a,
                    a.getString(R.string.coaching_board_delete_corrupt),
                    a.getString(R.string.coaching_board_delete_corrupt), () ->
                            ActivityStage.confirmSheet(a,
                                    a.getString(R.string.coaching_board_delete_corrupt),
                                    a.getString(R.string.coaching_board_corrupt),
                                    a.getString(R.string.coaching_delete),
                                    a.getString(R.string.coaching_cancel), () -> {
                                        board.deleteCorruptStash();
                                        a.showPage("boardpro");
                                    }),
                            PremiumUi.ERROR_TEXT, "0.3");
            root.addView(recoveryDelete,
                    ProToolUi.lp(-1, -2, a, 0, 4, 0, 8));
            entryRooms.add(recoveryDelete);
        }
        for (View room : entryRooms) {
            room.setAlpha(0.35f);
            room.setTranslationY(PremiumUi.dp(a, 14));
        }
        // Portrait pitch, full width, as in the mockup: the landscape board is turned a quarter turn inside a frame.
        board.setBackground(new ColorDrawable(TrequoWorld.BOARD_PITCH));
        board.setChromeHidden(true);
        board.setDarkSkin(true);
        readout = ProToolUi.text(a, "", 12, ProToolUi.secondary(), false);
        readout.setGravity(Gravity.START);
        // Two lines, never truncated: the tool status is the only
        // spoken/visible confirmation of the active tool at 320dp/XL.
        readout.setSingleLine(false);
        // XL: the status wraps past 2 lines; never clip it
        // (proof matrix 2026-12-28 readout cut mid-sentence).
        readout.setMaxLines(4);
        readout.setEllipsize(null);
        readout.setTag("board-tool-status");
        readout.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        // Wall-label caption on the 8dp deck inset, aligned
        // under the rail/tool words (board8); DIP cap so
        // the status never doubles at XL and slices under
        // the dock. Live region and words unchanged.
        BoardExhibit.caption(readout, ProToolUi.secondary(), 13);
        readout.setPadding(PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8), 0);
        // Whole-screen redesign (owner 2026-12-27): the board is the
        // screen. It fills the full width edge to edge (flat violet,
        // own geometry); the old left plate stack (BOARD TOOLS /
        // PLACE / MOVE plates eating 60-88dp and cramping 320dp) is
        // gone. Tools live in one glass rail under the board --
        // sentence case, hairline, selected violet -- then the tool
        // chips of the open group. Nothing sits over the pitch.
        // Pitch height cap (build #69 RedesignShots: status bottom
        // 2512 > dock top 2433 at 411x891): 1.44x width = 592dp
        // plus 245dp of chrome (gap/top bar/formations/margins/
        // rail/status) put the tool status 26dp under the dock.
        // Cap the frame so board + rail + status end above the
        // reserved dock band with air; width stays full-bleed.
        int displayDp = Math.round(a.getResources().getDisplayMetrics().heightPixels
                / a.getResources().getDisplayMetrics().density);
        int windowDp = a.pageScroll != null && a.pageScroll.getHeight() > 0
                ? HeroState.windowHeightDp(a) : displayDp - 96;
        // Board hard-fail fix 2026-12-28: pitch >=65% of display at
        // 320dp; formation is one row and no longer subtracts from
        // the pitch. Rail/readout scroll below, never under dock.
        int maxPitchDp = BoardLayout.pitchFrameDp(
                BoardLayout.widthDp(a), windowDp, displayDp,
                BoardLayout.fontScale(a));
        RotatedFrame pitch = new RotatedFrame(a, board,
                PremiumUi.dp(a, maxPitchDp));
        // Exhibit room (owner reference 2026-12-29, level not
        // copy): the violet pitch is the framed artwork in a dark
        // room -- mat/frame hairlines, lit side columns, light
        // pool, reflective floor strip and a rope threshold --
        // then the formation index and tool rail sit under the
        // rope as quiet plaque rows. Pitch height is unchanged
        // (RotatedFrame keeps the capped height at the inset
        // width), so the >=65% pitch gate at 320dp still holds;
        // gold stays exactly once, on the selected rail tab.
        int insetDp = exhibitFrameInsetDp(BoardLayout.widthDp(a));
        int floorDp = exhibitFloorDp(windowDp);
        android.widget.FrameLayout stage = new android.widget.FrameLayout(a);
        stage.setTag("board-exhibit-stage");
        stage.addView(new BoardExhibitRoom(a, PremiumUi.GROUND,
                ProToolUi.fg(), insetDp, floorDp, false),
                new android.widget.FrameLayout.LayoutParams(-1, -1));
        android.widget.FrameLayout.LayoutParams pitchLp =
                new android.widget.FrameLayout.LayoutParams(-1, -2);
        pitchLp.setMargins(PremiumUi.dp(a, insetDp), PremiumUi.dp(a, 2),
                PremiumUi.dp(a, insetDp), PremiumUi.dp(a, floorDp));
        stage.addView(pitch, pitchLp);
        stage.addView(new BoardExhibitRoom(a, PremiumUi.GROUND,
                ProToolUi.fg(), insetDp, floorDp, true),
                new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(-a.body.getPaddingLeft(), 0,
                -a.body.getPaddingRight(), 0);
        root.addView(stage, sp);
        // Exhibit reveal (board19, reworked board20): the
        // room lights continuously -- stage rises 20dp,
        // scales 0.982->1, fades 0.45->1 over 1500ms on
        // the in-out curve. Board19 started the animator
        // during render(), before the stage was attached,
        // so it could burn unseen while the page built
        // and the mirror exhibit-reveal sequence still
        // read a jump cut (train74). The reveal now starts
        // on the first attached frame (postOnAnimation
        // queues until attach), and the plaque title and
        // control plaque rise in behind the artwork with
        // a short stagger, so the whole room -- not only
        // the frame -- is in progress at every sampled
        // instant (0/120/300/700/1200ms). Transform only:
        // layout, pitch >=65%, dock clearance, hero void,
        // above-fold words, DE breaks, gold once (rail
        // tab) and touch targets never move; animator
        // scale 0 lands the end state at once.
        stage.setAlpha(0.45f);
        stage.setTranslationY(PremiumUi.dp(a, 20));
        stage.setScaleX(0.982f);
        stage.setScaleY(0.982f);
        // Plaque title under the artwork, then ONE inset plaque
        // block for every control (no stacked control systems).
        View plaqueTitleView = plaqueTitle(insetDp);
        plaqueTitleView.setTag("board-plaque-title-room");
        root.addView(plaqueTitleView, fullBleedLp());
        LinearLayout plaque = ProToolUi.column(a);
        plaque.setTag("board-plaque-controls");
        plaque.setPadding(PremiumUi.dp(a, insetDp), 0, PremiumUi.dp(a, insetDp), 0);
        View plaqueRule = new View(a);
        plaqueRule.setBackgroundColor(ProToolUi.hairline());
        plaqueRule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        plaque.addView(plaqueRule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1))));
        // Deck order (board3 whole-family redesign): title,
        // tool rail (the one gold), status caption, tool
        // plaque index -- the working controls whole above
        // the dock -- then the formation room below the
        // fold. Formation is setup, tools are the work; the
        // old order taxed the fold 48dp and sliced the tool
        // row under the dock in the judged frame.
        plaque.addView(toolRail(), ProToolUi.lp(-1, -2, a, 0, 0, 0, 2));
        plaque.addView(readout, ProToolUi.lp(-1, -2, a, 4, 0, 4, 2)); // status line under the rail, never on the pitch
        plaque.addView(toolStrip());
        LinearLayout formationRoom = ProToolUi.column(a);
        formationRoom.setTag("board-formation-room");
        formationRoom.setBackground(BoardExhibit.hairlineTop(a));
        formationRoom.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
        // The formation deck is named (board13): it was
        // the one anonymous control band on the board --
        // a glyph cell and bare shape numerals with no
        // wall label saying what they set, while every
        // room under the rope carries a head. Quiet
        // caption on the 8dp deck inset, heading for
        // TalkBack, no numeral (the deck sits above
        // room 01, it does not restart the index) and
        // no gold. Below the tool index, so the tool
        // row above the dock is unmoved.
        TextView formationHead = BoardActionRail.quietLabel(a,
                BoardExhibit.word(a, "Formation", "Formation"),
                ProToolUi.muted());
        formationHead.setTag("board-formation-head");
        BoardExhibit.caption(formationHead, ProToolUi.muted(), 12);
        formationHead.setPadding(PremiumUi.dp(a, 8), 0, 0,
                PremiumUi.dp(a, 2));
        formationRoom.addView(TrequoA11y.heading(formationHead));
        formationRoom.addView(formationRow());
        plaque.addView(formationRoom, ProToolUi.lp(-1, -2, a, 0, 10, 0, 0));
        root.addView(plaque, fullBleedLp());
        plaqueTitleView.setAlpha(0.35f);
        plaqueTitleView.setTranslationY(PremiumUi.dp(a, 14));
        plaque.setAlpha(0.35f);
        plaque.setTranslationY(PremiumUi.dp(a, 18));
        stage.postOnAnimation(() -> {
            for (int i = 0; i < entryRooms.size(); i++) {
                entryRooms.get(i).animate().alpha(1f)
                        .translationY(0f).setDuration(900L)
                        .setStartDelay(80L * i)
                        .setInterpolator(input ->
                                SessionMotion.easeInOut(input))
                        .start();
            }
            stage.animate().alpha(1f).translationY(0f)
                    .scaleX(1f).scaleY(1f).setDuration(1500L)
                    .setInterpolator(input ->
                            SessionMotion.easeInOut(input))
                    .start();
            plaqueTitleView.animate().alpha(1f)
                    .translationY(0f).setDuration(1300L)
                    .setStartDelay(120L)
                    .setInterpolator(input ->
                            SessionMotion.easeInOut(input))
                    .start();
            plaque.animate().alpha(1f).translationY(0f)
                    .setDuration(1300L).setStartDelay(240L)
                    .setInterpolator(input ->
                            SessionMotion.easeInOut(input))
                    .start();
        });

        // Board21: the reveal reaches the rooms below
        // the plaque -- timeline, moment, edit and the
        // action sheet used to arrive settled in one
        // frame while the artwork was still lighting.
        // Same stagger grammar, transform only: layout,
        // words, DE breaks, gold once and every touch
        // target unmoved; animator scale 0 lands the
        // end state at once.
        View timelineRoom = timelinePanel();
        timelineRoom.setTag("board-timeline-room");
        View momentRoom = momentRow();
        View editRoom = editRow();
        View sheetRoom = actionSheet();
        View[] lowerRooms = {timelineRoom, momentRoom,
                editRoom, sheetRoom};
        for (View room : lowerRooms) {
            room.setAlpha(0.35f);
            room.setTranslationY(PremiumUi.dp(a, 18));
        }
        stage.postOnAnimation(() -> {
            for (int i = 0; i < lowerRooms.length; i++) {
                lowerRooms[i].animate().alpha(1f)
                        .translationY(0f)
                        .setDuration(900L)
                        .setStartDelay(300L + 80L * i)
                        .setInterpolator(input ->
                                SessionMotion.easeInOut(input))
                        .start();
            }
        });
        root.addView(timelineRoom);
        root.addView(momentRoom);
        root.addView(editRoom);
        root.addView(sheetRoom, ProToolUi.lp(-1, -2, a, 0, 8, 0, 8));
        // Board5: the scroll below the sheet is the same room
        // index, continued -- 08 Coach K, 09 workflow (inside
        // its panel), 10 Analyse. No headless foreign cards
        // after room 07, no restarted numerals.
        // Board22: the reveal finishes the room -- rooms
        // 08-11 used to arrive settled in one frame while
        // the artwork and rooms 01-07 were still lighting,
        // the last jump cut in the family. Same stagger
        // grammar, continuing the sequence; transform
        // only, so layout, words, DE breaks, gold once
        // and every touch target stay unmoved, and
        // animator scale 0 lands the end state at once.
        java.util.List<View> finalRooms =
                new java.util.ArrayList<>();
        View coachHead = BoardExhibit.sectionHead(a, "08",
                BoardExhibit.word(a, "Coach K", "Coach K"));
        root.addView(coachHead,
                ProToolUi.lp(-1, -2, a, 0, 24, 0, 4));
        finalRooms.add(coachHead);
        View coachCard = CoachKSurfaceEntry.card(a, () -> CoachKSurfaceEntry.boardContext(board.snapshot()));
        root.addView(coachCard);
        finalRooms.add(coachCard);
        // F-05: everything the classic board had lives on boardpro now —
        // coaching workflow notes and accessible controls follow the sheet.
        BoardWorkflowPanel workflowPanel = new BoardWorkflowPanel(a, board);
        View workflowRoom = workflowPanel.view();
        root.addView(workflowRoom);
        finalRooms.add(workflowRoom);
        a.analyse.setWorkflowRefresh(workflowPanel::refresh);
        View analyseHead = BoardExhibit.sectionHead(a, "10",
                BoardExhibit.word(a, "Analyse", "Analyse"));
        root.addView(analyseHead,
                ProToolUi.lp(-1, -2, a, 0, 24, 0, 4));
        finalRooms.add(analyseHead);
        // Board23: room 10's panels and the lesson
        // practice used to be appended to the activity
        // body AFTER this whole root, so they rendered
        // below room 11 and the dock spacer -- the room
        // index read 08, 09, 10 head, 11, then room 10's
        // own controls. Capture what those calls add to
        // the body and adopt it into the root here, in
        // index order, lighting with the final rooms.
        // Same views, words, handlers and layout params;
        // root carries no padding, so insets are the
        // body's own, unchanged.
        adoptPanels(captureBodyPanels(() -> {
            a.analyse.addAccessibleControls(board);
            a.analyse.renderBoardWorkflow(board);
        }), finalRooms, "board-analyse-panel");
        java.util.List<View> practicePanels =
                captureBodyPanels(() ->
                        a.learn.addPracticeAssessment(
                                "board", board::snapshot));
        if (a.learn.hasLessonPractice("board")) {
            // Lesson exit is room 11 (board12): the return
            // row was an unnumbered plaque floating after
            // room 10, the one exit outside the index.
            // Same words, handler and step; only the room
            // head and sub-index join the one index.
            View lessonHead = BoardExhibit.sectionHead(a, "11",
                    BoardExhibit.word(a, "Lesson", "Lektion"));
            root.addView(lessonHead,
                    ProToolUi.lp(-1, -2, a, 0, 24, 0, 4));
            finalRooms.add(lessonHead);
            View lessonRow = BoardExhibit.plaqueAction(a,
                    a.getString(R.string.coaching_board_done_lesson),
                    a.getString(R.string.coaching_board_done_lesson),
                    () -> { a.showPage("lesson"); a.lessonStep = 2; },
                    PremiumUi.CREAM, "11.1");
            root.addView(lessonRow,
                    ProToolUi.lp(-1, -2, a, 0, 4, 0, 16));
            finalRooms.add(lessonRow);
        }
        // Practice assessment completes room 11, after
        // its head and return row -- never below the
        // dock spacer as a foreign block.
        adoptPanels(practicePanels, finalRooms,
                "board-practice-panel");
        for (View room : finalRooms) {
            room.setAlpha(0.35f);
            room.setTranslationY(PremiumUi.dp(a, 18));
        }
        stage.postOnAnimation(() -> {
            for (int i = 0; i < finalRooms.size(); i++) {
                finalRooms.get(i).animate().alpha(1f)
                        .translationY(0f)
                        .setDuration(900L)
                        .setStartDelay(620L + 80L
                                * Math.min(i, 7))
                        .setInterpolator(input ->
                                SessionMotion.easeInOut(input))
                        .start();
            }
        });
        if (a.learn.hasLessonPractice("board")
                && "{}".equals(a.store.get("practice.baseline.board", "{}"))) {
            a.store.put("practice.baseline.board", board.snapshot().toString());
        }

        // Scroll-end air only: the reserved dock band (lane A) ends
        // the scroll viewport above the pill, so a full dock reserve
        // here would double-count as dead space.
        View dockSpacer = new View(a);
        dockSpacer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(dockSpacer, new LinearLayout.LayoutParams(-1,
                PremiumUi.dp(a, 28)));
        board.setOnBoardChangeListener(() -> {
            sync();
            a.analyse.refreshBoardPanels(board);
        });
        sync();
    }

    /** Views a foreign panel call appends to the
     *  activity body, detached in order (board23). */
    private java.util.List<View> captureBodyPanels(
            Runnable add) {
        int before = a.body.getChildCount();
        add.run();
        java.util.List<View> panels =
                new java.util.ArrayList<>();
        for (int i = before; i < a.body.getChildCount(); i++) {
            panels.add(a.body.getChildAt(i));
        }
        for (View panel : panels) a.body.removeView(panel);
        return panels;
    }

    /** Adopt captured panels into the room root at the
     *  current index position and light them with the
     *  final rooms. Layout params ride along; a tag is
     *  set only where the panel carries none. */
    private void adoptPanels(java.util.List<View> panels,
            java.util.List<View> reveal, String tag) {
        for (View panel : panels) {
            if (panel.getTag() == null) panel.setTag(tag);
            root.addView(panel);
            reveal.add(panel);
        }
    }

    /**
     * Every scenario action in one grouped sheet (ugly-fix lane C): primary
     * Save, copy/new companions, the export grid (image, GIF, MP4, PDF, JSON
     * share/import), template/phase rows, and delete/clear separated in the
     * danger zone. Replaces the old stack of full-width ghost pills; every
     * handler and confirmation below is the one the pills called.
     */
    private View actionSheet() {
        BoardActionRail.Action save = new BoardActionRail.Action(BoardExhibit.word(a, "Save", "Speichern"),
                BoardExhibit.word(a, "Save this scenario to the library", "Dieses Szenario in der Bibliothek speichern"), () -> {
                    if (board.saveScenario() < 0) {
                        a.toastError(BoardExhibit.word(a, "The saved scenario library could not be read, so nothing "
                                + "was saved over it. It is kept untouched for recovery.",
                                "Die gespeicherte Szenario-Bibliothek konnte nicht gelesen werden, "
                                + "also wurde nichts dar\u00fcber gespeichert. Sie bleibt unber\u00fchrt zur Wiederherstellung."));
                    } else {
                        a.toast(BoardExhibit.word(a, "Saved \u201c", "Gespeichert \u201e") + board.scenarioName() + "\u201d.");
                    }
                });
        BoardActionRail.Action[] companions = {
            new BoardActionRail.Action(BoardExhibit.word(a, "Copy", "Kopieren"),
                    BoardExhibit.word(a, "Duplicate: save a copy of this scenario", "Duplizieren: eine Kopie dieses Szenarios speichern"), () -> {
                        if (board.duplicateScenario() < 0) {
                            a.toastError(BoardExhibit.word(a, "The saved scenario library could not be read, so no "
                                    + "copy was saved over it. It is kept untouched for recovery.",
                                "Die gespeicherte Szenario-Bibliothek konnte nicht gelesen werden, "
                                    + "also wurde keine Kopie dar\u00fcber gespeichert. Sie bleibt unber\u00fchrt zur Wiederherstellung."));
                        } else {
                            a.toast(BoardExhibit.word(a, "Saved a copy as \u201c", "Kopie gespeichert als \u201e") + board.scenarioName() + "\u201d.");
                        }
                    }),
            new BoardActionRail.Action(BoardExhibit.word(a, "New", "Neu"),
                    BoardExhibit.word(a, "Start an empty scenario", "Ein leeres Szenario beginnen"), this::confirmNew),
        };
        BoardActionRail.Action[] exports = {
            new BoardActionRail.Action(BoardExhibit.word(a, "Export", "Export"),
                    BoardExhibit.word(a, "Share the board as an image",
                            "Die Tafel als Bild teilen"),
                    () -> a.analyse.shareBoardImage(board)),
            // Lane 6: real MP4 (MediaCodec) beside the GIF; honest GIF fallback.
            new BoardActionRail.Action(a.getString(R.string.coaching_board_mp4_share),
                    a.getString(R.string.coaching_board_mp4_share),
                    () -> a.analyse.shareBoardMp4(board)),
            new BoardActionRail.Action(a.getString(R.string.coaching_board_gif_share),
                    a.getString(R.string.coaching_board_gif_share),
                    () -> a.analyse.shareBoardGif(board)),
            new BoardActionRail.Action(a.getString(R.string.coaching_board_pdf),
                    a.getString(R.string.coaching_board_pdf), this::exportPdf),
            // F-12: the default board carries the same JSON share/import as
            // the classic board did.
            new BoardActionRail.Action(a.getString(R.string.coaching_board_json_share),
                    a.getString(R.string.coaching_board_json_share), this::shareJson),
            new BoardActionRail.Action(a.getString(R.string.coaching_board_json_import),
                    a.getString(R.string.coaching_board_json_import), this::importJson),
        };
        BoardActionRail.Action[] scenario = {
            new BoardActionRail.Action(a.getString(R.string.coaching_board_template),
                    a.getString(R.string.coaching_board_template), this::openTemplate),
            new BoardActionRail.Action(a.getString(R.string.coaching_board_rename_phase),
                    a.getString(R.string.coaching_board_rename_phase), this::renamePhase),
            new BoardActionRail.Action(a.getString(R.string.coaching_board_save_model),
                    a.getString(R.string.coaching_board_save_model), this::saveToGameModel),
        };
        BoardActionRail.Action[] danger = {
            new BoardActionRail.Action(a.getString(R.string.coaching_board_delete_phase),
                    a.getString(R.string.coaching_board_delete_phase), this::deletePhase),
            new BoardActionRail.Action(a.getString(R.string.coaching_board_clear),
                    a.getString(R.string.coaching_board_clear), this::clearBoard),
        };
        return BoardActionRail.sheet(a, save, companions, exports, scenario, danger);
    }

    private void shareJson() {
        android.content.Intent send = new android.content.Intent(
                android.content.Intent.ACTION_SEND);
        send.setType("application/json");
        send.putExtra(android.content.Intent.EXTRA_TEXT, board.exportScenarioJson());
        a.startActivity(android.content.Intent.createChooser(send,
                a.getString(R.string.coaching_board_json_share)));
    }

    private void importJson() {
        EditText input = a.edit(a.getString(R.string.coaching_board_json_import));
        ActivityStage.formSheet(a,
                a.getString(R.string.coaching_board_json_import), input,
                a.getString(R.string.coaching_import),
                () -> {
                    Runnable doImport = () -> {
                        if (board.importScenarioJson(input.getText().toString())) {
                            sync();
                            a.toast(a.getString(R.string.coaching_board_imported));
                        } else {
                            a.toast(a.getString(R.string.coaching_board_import_failed));
                        }
                    };
                    if (board.isBlank() && !board.corruptBoardStashed()) doImport.run();
                    else ActivityStage.confirmSheetDestructive(a,
                            a.getString(R.string.coaching_board_replace_title),
                            namedReplaceBody(),
                            a.getString(R.string.coaching_import),
                            a.getString(R.string.coaching_cancel), doImport);
                }, a.getString(R.string.coaching_cancel));
    }

    private void renamePhase() {
        EditText name = a.edit(a.getString(R.string.coaching_board_rename_phase));
        name.setText(board.phaseName());
        // Board26: rename edits the active phase, which
        // a sequence or glide may not be showing -- the
        // field names its phase (EN/DE, phaseSpoken) so
        // the sheet never renames a pose off the wall
        // in silence. Title/words/layout unmoved.
        name.setContentDescription(
                a.getString(R.string.coaching_board_rename_phase)
                        + ", " + phaseSpoken(Math.max(0, Math.min(
                                board.phaseCount() - 1,
                                board.activePhase()))));
        ActivityStage.formSheet(a,
                a.getString(R.string.coaching_board_rename_phase), name,
                a.getString(R.string.coaching_save), () -> {
                    board.renamePhase(name.getText().toString());
                    sync();
                }, a.getString(R.string.coaching_cancel));
    }

    /** Destructive: separated in the sheet and confirmed before deleting. */
    private void deletePhase() {
        if (board.phaseCount() < 2) {
            a.toast(a.getString(R.string.coaching_board_gif_needs_phase));
            return;
        }
        // Board26: the destructive sheet names the
        // phase it deletes first (active phase, EN/DE
        // phaseSpoken) -- it used to ask about a bare
        // count while caption/kicker/strip named a
        // shown pose the delete would not touch.
        ActivityStage.confirmSheetDestructive(a,
                a.getString(R.string.coaching_board_delete_phase),
                phaseSpoken(Math.max(0, Math.min(
                        board.phaseCount() - 1,
                        board.activePhase()))) + ". "
                        + a.getResources().getQuantityString(
                        R.plurals.coaching_board_replace_body,
                        board.phaseCount(), board.phaseCount()),
                a.getString(R.string.coaching_delete),
                a.getString(R.string.coaching_cancel), () -> {
                    board.deletePhase();
                    sync();
                });
    }

    /** Destructive: separated in the sheet and confirmed before clearing. */
    private void clearBoard() {
        ActivityStage.confirmSheetDestructive(a,
                a.getString(R.string.coaching_board_replace_title),
                namedReplaceBody(),
                a.getString(R.string.coaching_board_clear),
                a.getString(R.string.coaching_cancel), () -> {
                    board.clearBoard();
                    sync();
                });
    }

    private void exportPdf() {
        final String text = board.scenarioText();
        if (text == null || text.trim().isEmpty()) {
            a.toast(a.getString(R.string.coaching_board_pdf_empty));
            return;
        }
        final String title = board.scenarioName().isEmpty()
                ? a.getString(R.string.coaching_board_pdf) : board.scenarioName();
        java.util.ArrayList<byte[]> pngs = new java.util.ArrayList<>();
        long bytes = 0;
        final long maxBytes = 20L * 1024 * 1024;
        for (int i = 0; i < board.phaseCount(); i++) {
            android.graphics.Bitmap image = null;
            try {
                image = board.renderPhaseBitmap(i, 1200);
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                if (!image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) {
                    throw new IllegalStateException("compress");
                }
                byte[] png = out.toByteArray();
                bytes += png.length;
                if (bytes > maxBytes) {
                    a.toast(a.getString(R.string.coaching_board_pdf_too_big));
                    return;
                }
                pngs.add(png);
            } catch (RuntimeException | OutOfMemoryError ex) {
                a.toast(a.getString(R.string.coaching_board_pdf_failed));
                return;
            } finally {
                if (image != null) image.recycle();
            }
        }
        try {
            PdfExporter.printScenario(a, title, text, pngs);
        } catch (Exception ex) {
            a.toast(a.getString(R.string.coaching_board_pdf_failed));
        }
    }

    private void openTemplate() {
        JSONObject templates = a.curriculum.boardTemplates();
        java.util.List<String> names = a.keys(templates);
        if (names.isEmpty()) {
            a.toast(a.getString(R.string.coaching_board_template_none));
            return;
        }
        // german-residual6: choice words localise; the
        // canonical template key still selects the template.
        java.util.List<String> labels = new java.util.ArrayList<>();
        for (String name : names) {
            labels.add(TacticalBoardTools.boardTemplateLabel(
                    name, AppLanguage.german(a)));
        }
        ActivityStage.choiceSheet(a, a.getString(R.string.coaching_board_template),
                labels, null, which -> {
                    JSONArray template = templates.optJSONArray(names.get(which));
                    if (template == null) {
                        a.toast(a.getString(R.string.coaching_board_template_none));
                        return;
                    }
                    Runnable apply = () -> {
                        if (board.applyTemplate(template, true)) {
                            a.analyse.refreshBoardPanels(board);
                            sync();
                        } else {
                            a.toast(a.getString(R.string.coaching_board_template_none));
                        }
                    };
                    if (board.isBlank() && !board.corruptBoardStashed()) apply.run();
                    else ActivityStage.confirmSheet(a,
                            a.getString(R.string.coaching_board_replace_title),
                            namedReplaceBody(),
                            a.getString(R.string.coaching_import),
                            a.getString(R.string.coaching_cancel), apply);
                }, null, null);
    }

    private void saveToGameModel() {
        // Canonical EN phase values are what the game model
        // stores; only the choice words localise (board11).
        String[] phases = {"Build-up", "Attacking play", "Defending", "Transitions"};
        java.util.List<String> labels = new java.util.ArrayList<>();
        for (String phase : phases) {
            labels.add(TacticalBoardTools.gameModelPhaseLabel(
                    phase, AppLanguage.german(a)));
        }
        ActivityStage.choiceSheet(a, a.getString(R.string.coaching_board_save_model),
                labels, null, which -> {
                    GameModelStore model = GameModelStore.open(a.store);
                    JSONArray snapshots = model.snapshots();
                    try {
                        snapshots.put(new JSONObject()
                                .put("phase", phases[which])
                                .put("name", board.phaseName())
                                .put("date", System.currentTimeMillis())
                                .put("uid", "sc" + Long.toString(
                                        System.currentTimeMillis(), 36) + snapshots.length())
                                .put("board", board.snapshot()));
                        model.putSnapshots(snapshots);
                        a.toast(a.getString(R.string.coaching_board_saved_model));
                    } catch (Exception ex) {
                        a.toast(a.getString(R.string.coaching_board_pdf_failed));
                    }
                }, null, null);
    }

    /** Frame that shows a landscape view turned 90 degrees so the long axis runs top to bottom. Touches follow the turn. */
    static final class RotatedFrame extends android.widget.FrameLayout {
        private final View child;
        private final int maxHeightPx;

        /** Tools/preview constructor: empty frame, no landscape child yet. */
        RotatedFrame(android.content.Context c) {
            this(c, new View(c), 0);
        }

        RotatedFrame(android.content.Context c, View child) {
            this(c, child, 0);
        }

        RotatedFrame(android.content.Context c, View child, int maxHeightPx) {
            super(c);
            this.child = child;
            this.maxHeightPx = maxHeightPx;
            addView(child);
            child.setRotation(-90f);
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            // Exhibit inset: the frame mat narrows the pitch, the
            // capped height stays, so pitch height (>=65% at
            // 320dp) never shrinks for the room around it. The
            // cap never exceeds the old full-bleed aspect height
            // by more than the 65% floor, so no size grows.
            int h = maxHeightPx > 0 ? maxHeightPx
                    : Math.round(w * 1.44f);
            child.measure(MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY));
            setMeasuredDimension(w, h);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int w = r - l, h = b - t;
            child.layout((w - h) / 2, (h - w) / 2, (w - h) / 2 + h, (h - w) / 2 + w);
        }
    }

    /** Exhibit frame inset (dp): mat + columns need wall at
     *  411dp, a thinner mat at 320dp so the pitch stays focal. Pure. */
    static int exhibitFrameInsetDp(int widthDp) {
        return widthDp <= 340 ? 14 : 20;
    }

    /** Exhibit floor strip (dp) under the framed pitch: rope +
     *  reflection. Short windows get the shallow floor so the
     *  tool rail (the one gold) stays whole above the dock. Pure. */
    static int exhibitFloorDp(int windowDp) {
        return windowDp < 620 ? 14 : 22;
    }


    static int railWidthDp(float fontScale) {
        return TacticalBoardTools.railWidthDp(fontScale);
    }

    static int railWidthDp(float fontScale, int widthDp) {
        return TacticalBoardTools.railWidthDp(fontScale, widthDp);
    }

    /**
     * Bottom glass tool rail (owner 2026-12-27): four equal
     * sentence-case segments -- Place, Move, Defence, Space -- in
     * the screen's one glass panel, hairline rim, selected segment
     * violet. Replaces the left plate stack; the board above it
     * keeps the full width at 320dp and XL. TalkBack names and
     * handlers are the rail's exact former ones.
     */
    private View toolRail() {
        LinearLayout rail = ProToolUi.row(a);
        // Rail tabs are index cells (board8): each tab
        // carries its own hairline, so the rail needs no
        // rule of its own and no top padding -- the four
        // hairlines read as one segmented index line and
        // the deck is 4dp shorter above the dock.
        rail.setPadding(0, 0, 0, 0);
        String[] names = {a.getString(R.string.board_rail_place),
                a.getString(R.string.board_rail_move),
                a.getString(R.string.board_rail_defence),
                a.getString(R.string.board_rail_space)};
        int[] railCdRes = {R.string.board_rail_cd_place, R.string.board_rail_cd_movement,
                R.string.board_rail_cd_defence, R.string.board_rail_cd_space};
        for (int i = 0; i < 4; i++) {
            final int g = i;
            boolean on = i == railGroup;
            // 15sp rail (proof matrix 2026-12-29): at 13sp the
            // selected gold label sampled 0.00% at 320dp -- the
            // board's one gold must be legible in frame.
            TextView b = ProToolUi.text(a, names[i], 15,
                    on ? PremiumUi.MARK_GOLD : ProToolUi.secondary(), true);
            b.setAllCaps(false);
            b.setLetterSpacing(0f);
            b.setSingleLine(true);
            b.setMaxLines(1);
            b.setIncludeFontPadding(false);
            // Index cell, gold variant (board8): hairline,
            // start-aligned serif, muted inactive, DIP
            // 10-15 so XL/DE words shrink inside their
            // quarter, never clip ("Defence"/"Space").
            // Selected gold word + underline is the board's
            // exactly one gold.
            BoardExhibit.railCell(b, on);
            // Press state (board9): rail tabs were built by
            // the text factory, the one interactive cell with
            // no press feedback; every other cell answers.
            TrequoTheme.pressFeedback(b);
            b.setClickable(true);
            b.setFocusable(true);
            b.setSelected(on);
            TrequoA11y.buttonRole(b);
            BoardActionRail.selectable(a, b,
                    a.getString(railCdRes[i]), on);
            b.setOnClickListener(v -> {
                railGroup = g;
                paintTools();
                paintRail();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.setMargins(PremiumUi.dp(a, 4), 0, 0, 0);
            rail.addView(b, lp);
        }
        rail.setTag("board-rail");
        railView = rail;
        return rail;
    }

    private void paintRail() {
        if (railView == null) return;
        for (int i = 0; i < railView.getChildCount(); i++) {
            TextView b = (TextView) railView.getChildAt(i);
            boolean on = i == railGroup;
            BoardExhibit.railCell(b, on); // repaint = same cell grammar
            int[] railCdRes = {R.string.board_rail_cd_place,
                    R.string.board_rail_cd_movement,
                    R.string.board_rail_cd_defence,
                    R.string.board_rail_cd_space};
            BoardActionRail.selectable(a, b,
                    a.getString(railCdRes[i]), on);
        }
    }

    private TextView timeText;
    private int railGroup;
    private LinearLayout railView;

    // ---------------------------------------------------------------- chrome

    /** Slim wall row: bare back glyph + quiet kicker. */
    private View backRow() {
        LinearLayout bar = ProToolUi.row(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        // No glyph-only controls (board14): the back
        // chevron alone was the wall row's only wordless
        // control; it reads as a word now, same handler
        // and spoken destination.
        TextView back = ProToolUi.action(a,
                "\u2039 " + BoardExhibit.word(a, "Back", "Zur\u00fcck"),
                BoardExhibit.word(a, "Back to ", "Zur\u00fcck zu ") + ("analyse".equals(a.boardOrigin()) ? BoardExhibit.word(a, "Analyse", "Analyse") : BoardExhibit.word(a, "Create", "Erstellen")),
                () -> a.showPageBack(a.boardOrigin()));
        BoardExhibit.wordAction(back);
        back.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        back.setTag("board-back");
        bar.addView(back, new LinearLayout.LayoutParams(-2, -2));
        kicker = BoardActionRail.quietLabel(a, "", ProToolUi.muted());
        kicker.setGravity(Gravity.START);
        // One quiet line: autosize shrinks whole; end padding
        // clears the floating shell search/profile discs.
        int chromeClearDp = ScreenLayout.useRail(a) ? 60 : PremiumUi.CHROME_PAIR_CLEAR_DP;
        int endPadDp = Math.max(8, chromeClearDp - ScreenLayout.shellSidePadDp(a) + 8);
        kicker.setPadding(PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, endPadDp), 0);
        kicker.setSingleLine(true);
        kicker.setMaxLines(1);
        kicker.setTag("board-kicker");
        // Wall-label caption (board8): serif, DIP 10-12 --
        // the SP autosize doubled the kicker at XL.
        BoardExhibit.caption(kicker, ProToolUi.muted(), 12);
        bar.addView(kicker, new LinearLayout.LayoutParams(0, -2, 1));
        return bar;
    }

    /** Full-bleed row: plaque inset measured from screen edge. */
    private LinearLayout.LayoutParams fullBleedLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(-a.body.getPaddingLeft(), 0, -a.body.getPaddingRight(), 0);
        return lp;
    }

    /** Huge serif plaque title under the pitch, frame-inset aligned. */
    private View plaqueTitle(int insetDp) {
        boolean narrowTitle = BoardLayout.widthDp(a) <= 340;
        title = ProToolUi.display(a, "", 40, ProToolUi.fg());
        title.setGravity(Gravity.START);
        title.setSingleLine(false);
        title.setMaxLines(2);
        title.setEllipsize(null);
        // DIP, not SP: at XL an SP title doubled, wrapped to
        // two huge lines and pushed the tool deck under the
        // dock. The wall label keeps its 40dp cap at every
        // font scale; long names still wrap whole (2 lines).
        title.setAutoSizeTextTypeUniformWithConfiguration(
                narrowTitle ? 16 : 20, 40, 1,
                android.util.TypedValue.COMPLEX_UNIT_DIP);
        title.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        title.setMinHeight(PremiumUi.dp(a, 48));
        title.setClickable(true);
        title.setFocusable(true);
        TrequoTheme.pressFeedback(title); // plaque title answers press (board9)
        TrequoA11y.buttonRole(title);
        title.setOnClickListener(v -> renameCurrent());
        title.setContentDescription(title.getContext().getString(R.string.cd_scenario_name_rename));
        title.setTag("board-plaque-title");
        LinearLayout plaque = ProToolUi.column(a);
        plaque.setPadding(PremiumUi.dp(a, insetDp), PremiumUi.dp(a, 2),
                PremiumUi.dp(a, insetDp), PremiumUi.dp(a, 2)); // tight to artwork: status whole above dock
        plaque.addView(title);
        return plaque;
    }

    private View formationRow() {
        formations = ProToolUi.row(a);
        repaintFormations();
        return BoardActionRail.formationRow(a, formations, this::openLibrary);
    }

    private void repaintFormations() {
        BoardActionRail.paintFormations(a, formations, formation, withOpponent,
                this::applyFormation, this::openLibrary, () -> {
                    withOpponent = !withOpponent;
                    if (!formation.isEmpty()) applyFormation(formation,
                            () -> { withOpponent = !withOpponent; repaintFormations(); });
                    else repaintFormations();
                });
    }

    private void applyFormation(String name) { applyFormation(name, null); }

    /**
     * Formation tap replaces every phase (audit F-02): confirm first when
     * the board holds work. {@code onCancel} restores caller state (the
     * opponent toggle) when the coach backs out.
     */
    private void applyFormation(String name, Runnable onCancel) {
        Runnable apply = () -> {
            formation = name;
            // Confirmed choice: may replace a corrupt board explicitly.
            board.applyTemplate(BoardFormations.templatePhases(name, withOpponent, name), true);
            repaintFormations();
            sync();
        };
        if (board.isBlank() && !board.corruptBoardStashed()) { apply.run(); return; }
        ActivityStage.confirmSheetDestructive(a, a.getString(R.string.coaching_board_replace_title),
                namedReplaceBody(),
                a.getString(R.string.coaching_board_replace_confirm),
                a.getString(R.string.coaching_cancel), apply,
                () -> { repaintFormations(); if (onCancel != null) onCancel.run(); });
    }

    private View toolStrip() {
        tools = ProToolUi.column(a);
        paintTools();
        return tools;
    }

    private void paintTools() {
        BoardActionRail.paintTools(a, tools, railGroup, board.tool(), id -> {
            board.setTool(id); paintTools(); sync();
        });
    }

    /** Hudl moment link row: board <-> clip timestamp, hairline
     *  text row, tap to set/clear. No fake video claim. */
    private View momentRow() {
        LinearLayout room = ProToolUi.column(a);
        room.addView(BoardExhibit.sectionHead(a, "02",
                BoardExhibit.word(a, "Moment", "Moment")),
                ProToolUi.lp(-1, -2, a, 0, 24, 0, 4));
        LinearLayout row = ProToolUi.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        // Plaque row under the rope: hairline on top, no box,
        // and no second gold (gold is the rail tab only).
        row.setBackground(BoardExhibit.hairlineTop(a));
        row.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
        // Moment action carries its sub-index (board12):
        // room 02 was the only room whose action row had
        // a blank numeral column, so the index read
        // 01, 02, 03 heads then jumped to 4.1. Silent
        // numeral, same label/Edit words and handler.
        TextView momentNum = BoardExhibit.numeral(a, "2.1");
        momentNum.setTag("board-plaque-index-2.1");
        row.addView(momentNum, new LinearLayout.LayoutParams(
                PremiumUi.dp(a, BoardExhibit.INDEX_NUMERAL_COL_DP), -2));
        String clock = PitchBoardView.momentClock(board.momentVideoMs());
        String label = clock.isEmpty()
                ? BoardExhibit.word(a, "Link a clip moment", "Clip-Moment verkn\u00fcpfen")
                : BoardExhibit.word(a, "Clip moment ", "Clip-Moment ") + clock
                + (board.momentLabel().isEmpty() ? "" : " \u00b7 " + board.momentLabel());
        TextView t = ProToolUi.text(a, label, 17,
                clock.isEmpty() ? ProToolUi.secondary() : PremiumUi.CREAM, true);
        BoardExhibit.caption(t, clock.isEmpty()
                ? ProToolUi.secondary() : PremiumUi.CREAM, 17);
        // Label starts after the 2.1 numeral column, on
        // the same column as every plaque row below it.
        t.setPadding(0, 0, 0, 0);
        t.setTag("board-moment-link");
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView edit = ProToolUi.text(a, clock.isEmpty()
                ? BoardExhibit.word(a, "Link", "Verkn\u00fcpfen")
                : BoardExhibit.word(a, "Edit", "\u00c4ndern"), 17,
                PremiumUi.CREAM, true);
        edit.setTag("board-moment-edit");
        BoardExhibit.caption(edit, PremiumUi.CREAM, 17);
        edit.setMinWidth(PremiumUi.dp(a, BoardExhibit.TOUCH_MIN_DP));
        edit.setMinHeight(PremiumUi.dp(a, BoardExhibit.TOUCH_MIN_DP));
        edit.setMinimumHeight(PremiumUi.dp(a, BoardExhibit.TOUCH_MIN_DP));
        edit.setGravity(Gravity.CENTER);
        edit.setClickable(true); edit.setFocusable(true);
        TrequoTheme.pressFeedback(edit); // moment action answers press (board9)
        TrequoA11y.buttonRole(edit);
        edit.setContentDescription(BoardExhibit.word(a,
                "Set the clip timestamp this board explains",
                "Den Clip-Zeitpunkt setzen, den diese Tafel erkl\u00e4rt"));
        edit.setOnClickListener(v -> {
            android.widget.EditText input = ActivityStage.input(a, "38:12",
                    BoardExhibit.word(a, "Clip moment as minutes and seconds; empty clears the link",
                            "Clip-Moment als Minuten und Sekunden; leer l\u00f6st die Verkn\u00fcpfung"));
            input.setText(clock);
            input.setInputType(android.text.InputType.TYPE_CLASS_DATETIME
                    | android.text.InputType.TYPE_DATETIME_VARIATION_TIME);
            ActivityStage.formSheet(a, BoardExhibit.word(a, "Clip moment (m:ss)", "Clip-Moment (m:ss)"), input,
                    BoardExhibit.word(a, "Link", "Verkn\u00fcpfen"), () -> {
                String typed = input.getText().toString().trim();
                long ms = PitchBoardView.parseMomentClock(typed);
                if (typed.isEmpty()) board.setMomentLink(-1, "");
                else if (ms >= 0) board.setMomentLink(ms, "");
                a.showPage("boardpro");
            }, BoardExhibit.word(a, "Cancel", "Abbrechen"));
        });
        row.addView(edit);
        // Doorway row (board14, board15): the whole plaque
        // row opens the same sheet on touch, but it is one
        // TalkBack stop, not two -- the row itself stays
        // out of the accessibility tree and the Edit word
        // inside it is the single spoken action.
        row.setClickable(true);
        row.setFocusable(false);
        row.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        TrequoTheme.pressFeedback(row);
        row.setOnClickListener(v -> edit.performClick());
        room.addView(row);
        return room;
    }

    private View timelinePanel() {
        LinearLayout panel = ProToolUi.column(a);
        panel.setPadding(0, 0, 0, 0);
        View rule = new View(a);
        rule.setBackgroundColor(ProToolUi.hairline());
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        panel.addView(rule, ProToolUi.lp(-1, Math.max(1, PremiumUi.dp(a, 1)), a, 0, 12, 0, 12));
        // Transport joins the index (board14): previous/
        // play/next were glyph-only cockpit controls in
        // the room head, outside the sub-index restart/
        // speed already spoke. The head is now only the
        // room name + phase readout; every transport
        // action is a named plaque row 1.1-1.5 below the
        // pose caption, DE words whole at 320.
        LinearLayout head = ProToolUi.row(a);
        head.addView(BoardExhibit.sectionHead(a, "01", BoardExhibit.word(a, "Timeline", "Ablauf")), new LinearLayout.LayoutParams(0, -2, 1));
        // Phase readout in the one numeral grammar
        // (board9): DIP-capped mono, silent -- the pose
        // caption below it is the spoken phase line.
        timeText = BoardExhibit.numeral(a, "");
        timeText.setTag("board-phase-time");
        head.addView(timeText);
        panel.addView(head);
        timeline = ProToolUi.row(a);
        // Phase strip reads as a sequence (board18): the
        // same state-aware More/Start cue as formations --
        // a fading edge alone is sighted-only, so clipped
        // phases read as broken at 320dp and were invisible
        // to TalkBack. 64dp end padding so the last phase
        // scrolls clear of the cue, as formations do.
        timelineScroll = ProToolUi.hscroll(a, timeline);
        timelineScroll.setHorizontalFadingEdgeEnabled(true);
        timelineScroll.setFadingEdgeLength(PremiumUi.dp(a, 48));
        timelineScroll.setClipToPadding(false);
        timeline.setPadding(0, 0, PremiumUi.dp(a, 64), 0);
        panel.addView(BoardActionRail.stripCue(a, timelineScroll,
                "board-phase-fade", "board-phase-more",
                "More phases", "Weitere Phasen",
                "Back to the first phases",
                "Zur\u00fcck zu den ersten Phasen"),
                ProToolUi.lp(-1, -2, a, 0, 6, 0, 0));
        // Pose caption: which phase the framed board is
        // showing, in words under the numeral index -- the
        // animation poses read as a sequence, not bare
        // numerals. Live region so TalkBack hears the pose
        // change when stepping/playing phases.
        phaseCaption = ProToolUi.text(a, "", 15, ProToolUi.secondary(), false);
        BoardExhibit.caption(phaseCaption, ProToolUi.secondary(), 15);
        phaseCaption.setTag("board-phase-caption");
        phaseCaption.setEllipsize(null);
        // Caption words start on the room numeral column,
        // like the moment label and workflow fields; the
        // phase numerals themselves are the index at x=0.
        phaseCaption.setPadding(PremiumUi.dp(a,
                BoardExhibit.INDEX_NUMERAL_COL_DP), 0, 0, 0);
        phaseCaption.setAccessibilityLiveRegion(
                View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(phaseCaption, ProToolUi.lp(-1, -2, a, 0, 2, 0, 0));
        prevPhaseButton = ProToolUi.action(a, BoardExhibit.word(a, "Previous phase", "Vorherige Phase"), BoardExhibit.word(a, "Previous phase", "Vorherige Phase"), () -> stepPhase(-1));
        BoardLayout.wrapWhole(a, prevPhaseButton, 3);
        playButton = ProToolUi.action(a, BoardExhibit.word(a, "Play", "Abspielen"), BoardExhibit.word(a, "Play the phases in order", "Die Phasen der Reihe nach abspielen"), () -> {
            if (board.isPlaying()) board.pausePlayback();
            else if (!board.play()) a.toast(BoardExhibit.word(a, "Add a second phase to play the sequence.", "Eine zweite Phase hinzuf\u00fcgen, um die Abfolge abzuspielen."));
            sync();
        });
        BoardLayout.wrapWhole(a, playButton, 3);
        nextPhaseButton = ProToolUi.action(a, BoardExhibit.word(a, "Next phase", "N\u00e4chste Phase"), BoardExhibit.word(a, "Next phase", "N\u00e4chste Phase"), () -> stepPhase(1));
        BoardLayout.wrapWhole(a, nextPhaseButton, 3);
        restartButton = ProToolUi.action(a, BoardExhibit.word(a, "Restart", "Neustart"), BoardExhibit.word(a, "Restart playback from the first phase", "Wiedergabe ab der ersten Phase neu starten"), () -> {
            // Restart travels back through the poses (board19),
            // it does not jump-cut to phase 1.
            board.glideToPhase(0);
            sync();
        });
        BoardLayout.wrapWhole(a, restartButton, 3);
        speedButton = ProToolUi.action(a, BoardExhibit.word(a, "Speed 1x", "Tempo 1x"), BoardExhibit.word(a, "Playback speed", "Wiedergabegeschwindigkeit"), () -> {
            float cur = board.playbackSpeed();
            float next = cur < 0.4f ? 0.5f : cur < 0.75f ? 1f : cur < 1.5f ? 2f : 0.25f;
            board.setPlaybackSpeed(next);
            sync();
        });
        BoardLayout.wrapWhole(a, speedButton, 3);
        for (TextView b : new TextView[]{prevPhaseButton,
                playButton, nextPhaseButton, restartButton,
                speedButton}) {
            BoardExhibit.restylePlaque(b);
        }
        // One transport index (board14): 1.1 Previous,
        // 1.2 Play/Pause, 1.3 Next, 1.4 Restart, 1.5
        // Speed -- full-width named plaque rows, same
        // handlers, spoken names and state grammar as
        // the glyphs and rows they replace.
        panel.addView(BoardExhibit.indexedRow(a, "1.1",
                prevPhaseButton), ProToolUi.lp(-1, -2, a, 0, 6, 0, 0));
        panel.addView(BoardExhibit.indexedRow(a, "1.2",
                playButton));
        panel.addView(BoardExhibit.indexedRow(a, "1.3",
                nextPhaseButton));
        panel.addView(BoardExhibit.indexedRow(a, "1.4",
                restartButton));
        panel.addView(BoardExhibit.indexedRow(a, "1.5",
                speedButton));
        board.setOnPlaybackListener((position, playing) -> {
            playButton.setText(BoardExhibit.word(a,
                    playing ? "Pause" : "Play",
                    playing ? "Pause" : "Abspielen"));
            playButton.setContentDescription(BoardExhibit.word(a,
                    playing ? "Pause playback"
                            : "Play the phases in order",
                    playing ? "Wiedergabe anhalten"
                            : "Die Phasen der Reihe nach abspielen"));
            // Boundary state follows the pose while playing
            // (board18), not only on settle: Previous/Next/
            // Restart enable exactly when a tap would move.
            // Board24: the plaque caption and numeral follow
            // the pose too -- they used to freeze on the
            // active phase for the whole sequence, then jump
            // at settle, while the artwork had already moved.
            paintPoseCaption();
            syncTransport();
            if (!playing && !board.isGliding()) sync();
        });
        panel.setLayoutParams(ProToolUi.lp(-1, -2, a, 0, 0, 0, 8));
        return panel;
    }

    /** Step one whole phase, gliding through the pose blend
     * (board19): no jump cut. Mid-glide steps retarget from
     * the destination, so rapid Previous/Next walks the
     * sequence instead of fighting the pose on screen. */
    private void stepPhase(int delta) {
        if (board.phaseCount() < 2) return;
        int from = board.isGliding() ? board.glideTarget()
                : Math.round(board.playbackPosition());
        int target = Math.max(0, Math.min(board.phaseCount() - 1,
                from + delta));
        board.glideToPhase(target);
        sync();
    }

    /** Nearest phase to the pose on the wall (board25):
     *  the one shown-phase truth every plaque surface
     *  reads -- caption, numeral, kicker and the phase
     *  strip. playbackPosition reads the active phase
     *  when no blend shows, so at rest this is active. */
    private int shownPhase() {
        if (board.phaseCount() < 1) return 0;
        return Math.max(0, Math.min(
                board.phaseCount() - 1,
                Math.round(board.playbackPosition())));
    }

    /** Spoken phase name for the strip (board18),
     *  shared by the rebuild and the in-place repaint
     *  so the two can never drift. */
    private String phaseSpoken(int i) {
        String storedName = board.phaseNameAt(i);
        boolean defaultName = storedName.equals(
                "Phase " + (i + 1));
        return "Phase " + (i + 1)
                + (AppLanguage.german(a) ? " von " : " of ")
                + board.phaseCount()
                + (storedName.isEmpty() || defaultName
                        ? "" : " \u00b7 " + TacticalBoardTools
                                .boardTemplatePhaseLabel(storedName,
                                        AppLanguage.german(a)));
    }

    /** Board27: the work on the wall, named as the
     *  plaque names it (display name, EN/DE quotes as
     *  the save toast speaks them). Every sheet that
     *  can erase or replace the artwork opens with
     *  this name -- clear, new, formation, template
     *  and import used to ask about a bare phase
     *  count while the plaque title named a scenario
     *  the sheet never mentioned, so a coach could
     *  erase named work from an unnamed question.
     *  Delete-phase joined first (board26); the rest
     *  of the family joins here. */
    private String workNamed() {
        boolean german = AppLanguage.german(a);
        return BoardExhibit.word(a, "\u201c", "\u201e")
                + TacticalBoardTools.displayScenarioName(
                        board.scenarioName(), german)
                + "\u201d";
    }

    /** Replace-sheet body (board27): the named work
     *  first, then the existing phase-count body
     *  unchanged (EN/DE plurals untouched). */
    private String namedReplaceBody() {
        return workNamed() + ". "
                + a.getResources().getQuantityString(
                        R.plurals.coaching_board_replace_body,
                        board.phaseCount(),
                        board.phaseCount());
    }

    /** Selected marker spoken (board27): kind and
     *  current label EN/DE, "" when nothing is
     *  selected. Edit doorways and the label field
     *  name this target; they used to say only
     *  "selected marker/item" while the readout
     *  named its position. */
    private String selectionSpoken() {
        String kind = board.selectedKind();
        if (kind.isEmpty()) return "";
        String who;
        switch (kind) {
            case "player":
                who = BoardExhibit.word(a, "own player",
                        "eigener Spieler");
                break;
            case "them":
                who = BoardExhibit.word(a, "opponent",
                        "Gegner");
                break;
            case "note":
                who = BoardExhibit.word(a, "note", "Notiz");
                break;
            case "ball":
                who = BoardExhibit.word(a, "ball", "Ball");
                break;
            case "cone":
                who = BoardExhibit.word(a, "cone",
                        "H\u00fctchen");
                break;
            case "arrow":
                who = BoardExhibit.word(a, "arrow",
                        "Pfeil");
                break;
            case "zone":
                who = BoardExhibit.word(a, "zone", "Zone");
                break;
            default:
                who = kind;
                break;
        }
        String label = board.selectedLabel();
        return label == null || label.trim().isEmpty()
                ? who : who + " " + label.trim();
    }

    /** Repaint strip selection in place (board25): the
     *  strip used to keep the active phase lit for the
     *  whole sequence while caption and artwork moved,
     *  then jump at settle. Same cells, handlers, words
     *  EN/DE and 64dp targets; no rebuild, so TalkBack
     *  focus and strip scroll survive the repaint. */
    private void repaintPhaseCells(int shown) {
        for (int i = 0; i < phaseCells.size(); i++) {
            TextView cell = phaseCells.get(i);
            BoardExhibit.indexCell(cell, i == shown, 19);
            if (i != shown) {
                cell.setTextColor(ProToolUi.muted());
            }
            BoardActionRail.selectable(a, cell,
                    phaseSpoken(i), i == shown);
        }
    }

    private void paintTimeline() {
        timeline.removeAllViews();
        phaseCells.clear();
        int shown = shownPhase();
        lastShownPhase = shown;
        for (int i = 0; i < board.phaseCount(); i++) {
            final int index = i;
            TextView phase = ProToolUi.chip(a, String.valueOf(i + 1), i == shown, () -> {
                board.glideToPhase(index);
                sync();
            });
            // Phase index, not chips (board7): the same
            // plaque index cell as tools/formations -- muted
            // serif numeral on a hairline, active cream over
            // a violet underline, 19dp cap kept (gold stays
            // the rail tab's alone).
            BoardExhibit.indexCell(phase, i == shown, 19);
            if (i != shown) {
                phase.setTextColor(ProToolUi.muted());
            }
            // Phase index speaks names (board18): a coach-
            // named phase was silent in the strip -- only
            // the active caption named it -- so TalkBack
            // heard bare numerals for a named sequence.
            // Default "Phase N" names are not repeated.
            BoardActionRail.selectable(a, phase,
                    phaseSpoken(i), i == shown);
            phaseCells.add(phase);
            timeline.addView(phase, ProToolUi.lp(-2, -2, a, 0, 0, 6, 0));
        }
        // Word cell, not a bare + glyph (board14).
        TextView addPhase = ProToolUi.chip(a, "+ Phase", false, () -> {
            board.addPhase();
            sync();
        });
        // The add-phase cell closes the index row in the
        // same grammar, not as a bare glyph after it.
        BoardExhibit.indexCell(addPhase, false, 19);
        timeline.addView(addPhase);
        // Board26: the add cell names the phase it
        // creates and lands on (count+1 of count+1,
        // EN/DE) -- every other cell in the strip
        // already speaks its phase; the doorway to a
        // new one was the silent exception.
        int born = board.phaseCount() + 1;
        addPhase.setContentDescription(
                addPhase.getContext().getString(
                        R.string.cd_add_phase)
                        + ", Phase " + born
                        + (AppLanguage.german(a)
                                ? " von " : " of ") + born);
        // Selected phase stays in frame (board18): adding
        // or stepping to a late phase left the strip at
        // its start, so no selected cell was visible while
        // the caption claimed a late phase.
        ensurePhaseCellVisible(shown);
    }

    /** Keep the shown phase cell in frame, clear of the
     *  64dp cue (board18 grammar, board25 shown phase):
     *  instant scroll, only when the cell is outside. */
    private void ensurePhaseCellVisible(int shown) {
        if (timelineScroll != null) {
            final int active = shown;
            timelineScroll.post(() -> {
                if (active < 0
                        || active >= timeline.getChildCount()) {
                    return;
                }
                View cell = timeline.getChildAt(active);
                int width = timelineScroll.getWidth();
                if (width <= 0 || cell.getWidth() <= 0) return;
                int cue = PremiumUi.dp(a, 64);
                int x = timelineScroll.getScrollX();
                if (cell.getLeft() < x) {
                    timelineScroll.scrollTo(Math.max(0,
                            cell.getLeft() - PremiumUi.dp(a, 8)), 0);
                } else if (cell.getRight() > x + width - cue) {
                    timelineScroll.scrollTo(cell.getRight()
                            - width + cue + PremiumUi.dp(a, 8), 0);
                }
            });
        }
    }

    private View editRow() {
        undoButton = ProToolUi.action(a, BoardExhibit.word(a, "Undo", "R\u00fcckg\u00e4ngig"), BoardExhibit.word(a, "Undo the last change", "Die letzte \u00c4nderung r\u00fcckg\u00e4ngig machen"), () -> { if (!board.undo()) a.toast(BoardExhibit.word(a, "Nothing to undo.", "Nichts r\u00fcckg\u00e4ngig zu machen.")); });
        redoButton = ProToolUi.action(a, BoardExhibit.word(a, "Redo", "Wiederholen"), BoardExhibit.word(a, "Redo", "Wiederholen"), () -> { if (!board.redo()) a.toast(BoardExhibit.word(a, "Nothing to redo.", "Nichts zu wiederholen.")); });
        labelButton = ProToolUi.action(a, BoardExhibit.word(a, "Number", "Nummer"), BoardExhibit.word(a, "Set the number or text of the selected marker", "Nummer oder Text des gew\u00e4hlten Markers setzen"), this::labelSelected);
        deleteButton = ProToolUi.action(a, BoardExhibit.word(a, "Delete", "L\u00f6schen"), BoardExhibit.word(a, "Delete the selected item", "Das gew\u00e4hlte Element l\u00f6schen"), () -> {
            if (!board.deleteSelected()) a.toast(BoardExhibit.word(a, "Select something on the board first.", "Zuerst etwas auf der Tafel ausw\u00e4hlen."));
        });
        for (TextView b : new TextView[]{undoButton, redoButton, labelButton, deleteButton}) {
            BoardExhibit.restylePlaque(b); // hairline plaque cells, no boxed grid
        }
        LinearLayout room = ProToolUi.column(a);
        room.addView(BoardExhibit.sectionHead(a, "03",
                BoardExhibit.word(a, "Edit", "Bearbeiten")),
                ProToolUi.lp(-1, -2, a, 0, 24, 0, 4));
        // Edit joins the sub-index (board13): 3.1-3.4 as
        // full-width plaque rows, not a grid -- the grid
        // was the last boxed-cell system under the rope
        // and squeezed Rueckgaengig into a half-width
        // cell at 320-DE. Same buttons, words, handlers
        // and state grammar; only the room layout joins
        // the one index the sheet rows already speak.
        TextView[] editActions = {undoButton, redoButton,
                labelButton, deleteButton};
        for (int i = 0; i < editActions.length; i++) {
            room.addView(BoardExhibit.indexedRow(a,
                    "3." + (i + 1), editActions[i]));
        }
        return room;
    }

    // ---------------------------------------------------------------- state

    private void sync() {
        // A tool chosen outside the strip (template, undo, redo) opens
        // its group so the marked chip is on screen.
        String[][][] allGroups = {PitchBoardView.TOOLS_PLACE,
                PitchBoardView.TOOLS_MOVEMENT, PitchBoardView.TOOLS_DEFENCE,
                PitchBoardView.TOOLS_AREA};
        for (int g = 0; g < allGroups.length; g++) {
            for (String[] tool : allGroups[g]) {
                if (tool[0].equals(board.tool()) && g != railGroup) {
                    railGroup = g;
                    paintTools();
                    paintRail();
                }
            }
        }
        boolean german = AppLanguage.german(a);
        String displayName = TacticalBoardTools.displayScenarioName(
                board.scenarioName(), german);
        title.setText(displayName);
        // Narrow + short name: one line (autosize shrinks it
        // clear of the chrome discs); long typed names wrap.
        if (BoardLayout.widthDp(a) <= 340) {
            title.setMaxLines(displayName.length() <= 14 ? 1 : 2);
        }
        title.setContentDescription(displayName + ". "
                + title.getContext().getString(R.string.cd_scenario_name_rename));
        // Kicker reads the shown pose (board25), not the
        // active phase: above the fold it froze through
        // every sequence while the artwork moved.
        kicker.setText(kicker.getContext().getString(R.string.lint_b_board_frame,
                shownPhase() + 1, board.phaseCount()));
        float[] m = board.selectedMetres();
        String toolLine = m == null
                ? TacticalBoardTools.toolLabel(board.tool(), german)
                        + (german ? "  \u00b7  Marker antippen"
                                : "  \u00b7  tap a marker")
                : String.format(Locale.ROOT, "Position  x %.1f m  \u00b7  y %.1f m", m[0], m[1]);
        if (!toolLine.equals(readout.getText().toString())) readout.setText(toolLine);
        paintPoseCaption();
        paintTimeline();
        BoardExhibit.stateEnabled(undoButton, board.canUndo());
        BoardExhibit.stateEnabled(redoButton, board.canRedo());
        String kind = board.selectedKind();
        BoardExhibit.stateEnabled(labelButton, "player".equals(kind) || "them".equals(kind) || "note".equals(kind));
        BoardExhibit.stateEnabled(deleteButton, !kind.isEmpty());
        // Board27: edit doorways name their target
        // (kind + label EN/DE), boundary reason when
        // nothing is selected -- the transport grammar
        // (board18/26) reaches room 03. Visible words,
        // handlers, targets and gold unmoved.
        String target = selectionSpoken();
        labelButton.setContentDescription(
                BoardExhibit.word(a,
                        "Set the number or text of the selected marker",
                        "Nummer oder Text des gew\u00e4hlten Markers setzen")
                        + (target.isEmpty()
                                ? BoardExhibit.word(a,
                                        ", nothing selected",
                                        ", nichts ausgew\u00e4hlt")
                                : ", " + target));
        deleteButton.setContentDescription(
                BoardExhibit.word(a, "Delete the selected item",
                        "Das gew\u00e4hlte Element l\u00f6schen")
                        + (target.isEmpty()
                                ? BoardExhibit.word(a,
                                        ", nothing selected",
                                        ", nichts ausgew\u00e4hlt")
                                : ", " + target));
        playButton.setText(BoardExhibit.word(a,
                board.isPlaying() ? "Pause" : "Play",
                board.isPlaying() ? "Pause" : "Abspielen"));
        playButton.setContentDescription(BoardExhibit.word(a,
                board.isPlaying() ? "Pause playback"
                        : "Play the phases in order",
                board.isPlaying() ? "Wiedergabe anhalten"
                        : "Die Phasen der Reihe nach abspielen"));
        BoardExhibit.stateEnabled(playButton, board.phaseCount() > 1);
        if (prevPhaseButton != null) {
            syncTransport();
            float sp = board.playbackSpeed();
            speedButton.setText(speedButton.getContext().getString(R.string.lint_b_speed_labelled,
                    sp == Math.round(sp) ? String.valueOf(Math.round(sp)) : String.valueOf(sp)));
        }
    }

    /** Plaque caption + numeral for the pose on screen
     *  (board24): nearest phase to the playback position
     *  while a sequence, glide or scrub shows a blend,
     *  the active phase otherwise (playbackPosition reads
     *  the active phase when no frame shows). Same words
     *  EN/DE whole, same live region: text only changes
     *  when the nearest phase changes, so TalkBack hears
     *  each phase once, never a per-frame stream. Audit
     *  F-14 kept: real position, no invented clock. */
    private void paintPoseCaption() {
        if (phaseCaption == null || board.phaseCount() < 1) {
            return;
        }
        boolean german = AppLanguage.german(a);
        int shown = shownPhase();
        // Default phase name repeats the count ("Phase 1
        // of 2"): only a name the coach or template gave
        // earns the caption tail (board11).
        String phaseName = board.phaseNameAt(shown);
        boolean defaultName = phaseName.equals(
                "Phase " + (shown + 1));
        String pose = "Phase " + (shown + 1)
                + (german ? " von " : " of ")
                + board.phaseCount()
                + (phaseName.isEmpty() || defaultName ? ""
                        : " \u00b7 " + TacticalBoardTools
                                .boardTemplatePhaseLabel(phaseName, german));
        if (!pose.equals(phaseCaption.getText().toString())) {
            phaseCaption.setText(pose);
        }
        if (timeText != null) {
            String time = timeText.getContext().getString(
                    R.string.lint_b_phase_of, shown + 1,
                    board.phaseCount());
            if (!time.equals(timeText.getText().toString())) {
                timeText.setText(time);
            }
        }
        // Board25: the back-row kicker and the phase
        // strip join the caption -- they were the last
        // plaque surfaces still naming the active phase
        // while a sequence, glide or scrub showed another
        // pose, then jumping at settle. Same words EN/DE
        // whole, same cells and targets; strip repaint is
        // in place and runs once per nearest-phase
        // change, so focus/scroll survive and TalkBack
        // hears no per-frame stream (caption live region
        // already announces the phase once).
        if (kicker != null) {
            String kick = kicker.getContext().getString(
                    R.string.lint_b_board_frame, shown + 1,
                    board.phaseCount());
            if (!kick.equals(kicker.getText().toString())) {
                kicker.setText(kick);
            }
        }
        if (shown != lastShownPhase) {
            lastShownPhase = shown;
            repaintPhaseCells(shown);
            ensurePhaseCellVisible(shown);
        }
    }

    /**
     * Transport boundary truth (board18): Previous at the
     * first phase, Next at the last and Restart at the
     * start were cream, live and dead -- tap clamped and
     * nothing moved, the last dead controls under the
     * rope after the formation cue (board17). Now each
     * row enables exactly when a tap would move the pose
     * (fractional playback counts: stepping from a blend
     * still moves), reads muted at the boundary, and
     * speaks the reason EN+DE. Play wraps from the last
     * phase and Speed always cycles, so both stay live
     * whenever a sequence exists; their spoken names are
     * unchanged. No layout, order or handler change.
     */
    private void syncTransport() {
        if (prevPhaseButton == null) return;
        int count = board.phaseCount();
        float pos = board.isGliding() ? board.glideTarget()
                : board.playbackPosition();
        boolean multi = count > 1;
        boolean canPrev = multi && pos > 0.01f;
        boolean canNext = multi && pos < count - 1 - 0.01f;
        // Board26: every transport doorway names its
        // destination phase (EN/DE phaseSpoken, coach
        // name included) from the same origin stepPhase
        // steps from -- glide destination mid-travel,
        // nearest shown pose otherwise. Caption, kicker
        // and strip named the pose on the wall
        // (board24/25); the controls that leave it
        // spoke only a direction. Boundary reasons and
        // visible words unchanged; no gold, no layout.
        int from = Math.max(0, Math.min(count - 1,
                board.isGliding() ? board.glideTarget()
                        : Math.round(board.playbackPosition())));
        BoardExhibit.stateEnabled(prevPhaseButton, canPrev);
        prevPhaseButton.setContentDescription(
                BoardExhibit.word(a, "Previous phase",
                        "Vorherige Phase")
                        + (canPrev
                                ? ", " + phaseSpoken(Math.max(
                                        0, from - 1))
                                : multi
                                ? BoardExhibit.word(a,
                                        ", first phase",
                                        ", erste Phase") : ""));
        BoardExhibit.stateEnabled(nextPhaseButton, canNext);
        nextPhaseButton.setContentDescription(
                BoardExhibit.word(a, "Next phase",
                        "N\u00e4chste Phase")
                        + (canNext
                                ? ", " + phaseSpoken(Math.min(
                                        count - 1, from + 1))
                                : multi
                                ? BoardExhibit.word(a,
                                        ", last phase",
                                        ", letzte Phase") : ""));
        boolean canRestart = multi
                && (pos > 0.01f || board.isPlaying());
        BoardExhibit.stateEnabled(restartButton, canRestart);
        restartButton.setContentDescription(
                BoardExhibit.word(a,
                        "Restart playback from the first phase",
                        "Wiedergabe ab der ersten Phase neu starten")
                        + (canRestart
                                ? ", " + phaseSpoken(0)
                                : multi
                                ? BoardExhibit.word(a,
                                        ", already at the first phase",
                                        ", bereits bei der ersten Phase")
                                : ""));
        // Speed joins the state grammar (board12): live
        // exactly when a sequence exists to speed up.
        if (speedButton != null) {
            BoardExhibit.stateEnabled(speedButton, multi);
        }
    }

    static String toolLabel(String id) {
        return TacticalBoardTools.toolLabel(id);
    }

    // ---------------------------------------------------------------- dialogs

    private void labelSelected() {
        String kind = board.selectedKind();
        if (!"player".equals(kind) && !"them".equals(kind) && !"note".equals(kind)) {
            a.toast(BoardExhibit.word(a, "Select a player or note to label it.", "Einen Spieler oder eine Notiz ausw\u00e4hlen, um sie zu beschriften."));
            return;
        }
        EditText input = a.edit("note".equals(kind)
                ? BoardExhibit.word(a, "Note text", "Notiztext")
                : BoardExhibit.word(a, "Number (up to 3 characters)", "Nummer (bis zu 3 Zeichen)"));
        String cur = board.selectedLabel();
        input.setText(cur == null ? "" : cur);
        // Board27: the field names the marker it
        // labels (kind + current label), as rename
        // phase names its phase (board26).
        input.setContentDescription(
                BoardExhibit.word(a, "Label", "Beschriftung")
                        + ", " + selectionSpoken());
        ActivityStage.formSheet(a, BoardExhibit.word(a, "Label", "Beschriftung"), input,
                BoardExhibit.word(a, "Save", "Speichern"),
                () -> board.setSelectedLabel(input.getText().toString()),
                BoardExhibit.word(a, "Cancel", "Abbrechen"));
    }

    private void renameCurrent() {
        EditText input = a.edit(BoardExhibit.word(a, "Scenario name", "Szenarioname"));
        input.setText(board.scenarioName());
        // Board27: the field names the scenario it
        // renames, as the plaque title does.
        input.setContentDescription(
                BoardExhibit.word(a, "Scenario name",
                        "Szenarioname")
                        + ", " + workNamed());
        ActivityStage.formSheet(a, BoardExhibit.word(a, "Rename scenario", "Szenario umbenennen"), input,
                BoardExhibit.word(a, "Save", "Speichern"), () -> {
            String name = input.getText().toString();
            int saved = indexOfSaved(board.scenarioName());
            String problem = saved >= 0 ? board.renameSavedScenario(saved, name) : null;
            if (problem != null) { a.toast(problem); return; }
            if (saved < 0) board.setScenarioName(name);
            sync();
        }, BoardExhibit.word(a, "Cancel", "Abbrechen"));
    }

    private int indexOfSaved(String name) {
        JSONArray lib = board.savedScenarios();
        for (int i = 0; i < lib.length(); i++) {
            JSONObject o = lib.optJSONObject(i);
            if (o != null && name.equals(o.optString("name"))) return i;
        }
        return -1;
    }

    private void confirmNew() {
        ActivityStage.confirmSheetDestructive(a,
                BoardExhibit.word(a, "Start an empty scenario?", "Ein leeres Szenario beginnen?"),
                workNamed() + ". " + BoardExhibit.word(a, "The board is cleared. Save first to keep the current one. Undo brings it back.",
                        "Die Tafel wird geleert. Zuerst speichern, um die aktuelle zu behalten. R\u00fcckg\u00e4ngig bringt sie zur\u00fcck."),
                BoardExhibit.word(a, "Start empty", "Leer beginnen"),
                BoardExhibit.word(a, "Cancel", "Abbrechen"),
                () -> { formation = ""; repaintFormations(); board.newScenario(); sync(); });
    }

    // ---------------------------------------------------------------- library

    private void openLibrary() {
        new TacticalBoardLibrary(a, board,
                () -> { formation = ""; repaintFormations(); sync(); },
                this::sync).open();
    }

    /** Names of every tool offered by the strip, for tests. */
    static List<String> toolIds() {
        return TacticalBoardTools.toolIds();
    }

}
