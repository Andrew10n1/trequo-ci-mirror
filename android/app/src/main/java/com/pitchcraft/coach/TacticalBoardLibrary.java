package com.pitchcraft.coach;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Window;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Scenario library for the tactical board (extracted from
 * TacticalBoardScreen, build #72 C-13: the screen crossed 1000 lines).
 * Full-screen plate listing saved scenarios with thumbnails: open,
 * rename, duplicate, delete, plus the corrupt-library recovery state.
 * Board10 whole-family redesign: the library was the last
 * foreign room -- EN-only words, SP title/name/body, mono
 * phase meta, Close/Open re-sized in SP over the DIP cap,
 * and a darker slab ground than the exhibit room. Now one
 * plaque index on the room ground: numeral + phase caption
 * over the framed thumb, serif wall-label name, word
 * actions, EN+DE complete, gold nowhere (rail tab alone).
 * Behaviour is the screen's former library code verbatim; the screen
 * supplies {@code onOpened} (reset formation + repaint + sync after a
 * scenario loads) and {@code syncScreen} (refresh chrome after a rename).
 */
final class TacticalBoardLibrary {
    private final MainActivity a;
    private final PitchBoardView board;
    private final Runnable onOpened;
    private final Runnable syncScreen;

    TacticalBoardLibrary(MainActivity activity, PitchBoardView board,
                         Runnable onOpened, Runnable syncScreen) {
        this.a = activity;
        this.board = board;
        this.onOpened = onOpened;
        this.syncScreen = syncScreen;
    }

    void open() {
        // Premium full-screen plate, same host pattern as DrillPreviewPicker:
        // no stock window theme shell — the content carries the ground.
        final Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(PremiumUi.GROUND));
            w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
        }
        ScrollView scroll = new ScrollView(a);
        // Full-bleed floor, same narrow-column guard as PremiumShell.sheet.
        scroll.setMinimumWidth(TrequoUi.fullBleedMinWidthPx(a));
        scroll.setBackgroundColor(PremiumUi.GROUND);
        LinearLayout box = ProToolUi.column(a);
        box.setTag("board-library-room");
        int inset = BoardLayout.widthDp(a) <= 340 ? 14 : 20;
        box.setPadding(PremiumUi.dp(a, inset), PremiumUi.dp(a, 16),
                PremiumUi.dp(a, inset), PremiumUi.dp(a, 28));
        scroll.addView(box);
        dialog.setContentView(scroll);
        paintLibrary(dialog, box);
        dialog.show();
    }

    private void paintLibrary(Dialog dialog, LinearLayout box) {
        box.removeAllViews();
        LinearLayout head = ProToolUi.row(a);
        LinearLayout titles = ProToolUi.column(a);
        titles.addView(BoardActionRail.quietLabel(a, BoardExhibit.word(a, "Scenario library", "Szenario-Bibliothek"), ProToolUi.muted()));
        JSONArray lib = board.savedScenarios();
        TextView libraryTitle = ProToolUi.text(a, lib.length() + BoardExhibit.word(a,
                lib.length() == 1 ? " saved scenario" : " saved scenarios",
                lib.length() == 1 ? " gespeichertes Szenario" : " gespeicherte Szenarien"),
                32, PremiumUi.CREAM, false);
        libraryTitle.setTag("board-library-title");
        libraryTitle.setMaxLines(2);
        // Wall-label title (board10): DIP cap, not 32sp -- at
        // XL the SP title doubled and pushed Close off the
        // head row at 320-DE; long DE counts shrink/wrap whole.
        BoardExhibit.caption(libraryTitle, PremiumUi.CREAM, 32);
        titles.addView(TrequoA11y.heading(libraryTitle));
        head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = ProToolUi.action(a, BoardExhibit.word(a, "Close", "Schlie\u00dfen"),
                BoardExhibit.word(a, "Close the library", "Bibliothek schlie\u00dfen"), dialog::dismiss);
        close.setTag("board-library-close");
        BoardExhibit.wordAction(close);
        head.addView(close);
        box.addView(head);
        if (board.corruptLibraryStashed()) {
            // Recovery state (bugscan lane 2): the library blob is unreadable
            // and quarantined. Never present it as "nothing saved yet" and
            // never overwrite it except by this explicit choice; the kept
            // copy can be exported first and survives starting empty.
            TextView corrupt = ProToolUi.text(a, BoardExhibit.word(a,
                    "Your saved scenario library could not be read. It has not been "
                            + "overwritten \u2014 the unreadable copy is kept on this device. "
                            + "Export it for recovery, or start an empty library; the kept "
                            + "copy stays until you delete it.",
                    "Deine gespeicherte Szenario-Bibliothek konnte nicht gelesen werden. "
                            + "Sie wurde nicht \u00fcberschrieben \u2014 die unlesbare Kopie bleibt "
                            + "auf diesem Ger\u00e4t. Exportiere sie zur Wiederherstellung oder "
                            + "beginne eine leere Bibliothek; die Kopie bleibt, bis du sie l\u00f6schst."),
                    15, ProToolUi.secondary(), false);
            corrupt.setTag("board-library-corrupt");
            BoardExhibit.caption(corrupt, ProToolUi.secondary(), 15);
            corrupt.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 12));
            // Library recovery is room 00 (board12), as on
            // the board itself: the corrupt rows were
            // unnumbered plaque rows with a blank numeral
            // column, the last board state outside the
            // index. Same words, handlers, confirmations.
            box.addView(BoardExhibit.sectionHead(a, "00",
                    BoardExhibit.word(a, "Recovery",
                            "Wiederherstellung")),
                    ProToolUi.lp(-1, -2, a, 0, 16, 0, 4));
            box.addView(corrupt);
            box.addView(BoardExhibit.plaqueAction(a, BoardExhibit.word(a, "Export unreadable library", "Unlesbare Bibliothek exportieren"),
                    BoardExhibit.word(a, "Export the unreadable scenario library copy", "Die unlesbare Kopie der Szenario-Bibliothek exportieren"), () -> {
                        android.content.Intent send = new android.content.Intent(
                                android.content.Intent.ACTION_SEND);
                        send.setType("application/json");
                        send.putExtra(android.content.Intent.EXTRA_TEXT, board.corruptLibraryRaw());
                        a.startActivity(android.content.Intent.createChooser(send,
                                BoardExhibit.word(a, "Export unreadable library", "Unlesbare Bibliothek exportieren")));
                    }, PremiumUi.CREAM, "0.1"));
            box.addView(BoardExhibit.plaqueAction(a, BoardExhibit.word(a, "Start empty library", "Leere Bibliothek beginnen"),
                    BoardExhibit.word(a, "Start an empty scenario library, keeping the unreadable copy", "Eine leere Szenario-Bibliothek beginnen, die unlesbare Kopie bleibt"),
                    () -> ActivityStage.confirmSheetDestructive(a,
                            BoardExhibit.word(a, "Start an empty library?", "Eine leere Bibliothek beginnen?"),
                            BoardExhibit.word(a, "New saves go into a fresh library. The unreadable copy is "
                                    + "kept on this device for export until you delete it.",
                                    "Neue Speicherungen kommen in eine frische Bibliothek. Die unlesbare "
                                            + "Kopie bleibt auf diesem Ger\u00e4t zum Export, bis du sie l\u00f6schst."),
                            BoardExhibit.word(a, "Start empty", "Leer beginnen"), BoardExhibit.word(a, "Cancel", "Abbrechen"), () -> {
                                board.discardCorruptLibraryAndStartEmpty();
                                paintLibrary(dialog, box);
                            }), PremiumUi.CREAM, "0.2"));
            return;
        }
        if (lib.length() == 0) {
            TextView empty = ProToolUi.text(a, BoardExhibit.word(a, "Nothing saved yet. Build a scenario on the board and tap Save; it appears here with a preview.", "Noch nichts gespeichert. Baue ein Szenario auf der Tafel und tippe auf Speichern; es erscheint hier mit Vorschau."),
                    15, ProToolUi.secondary(), false);
            empty.setTag("board-library-empty");
            BoardExhibit.caption(empty, ProToolUi.secondary(), 15);
            empty.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 12));
            box.addView(empty);
            // Empty library is not a dead end (board12):
            // it was caption text plus Close alone, the
            // one board room with no indexed next step.
            // One plaque row back to the board; Close,
            // words above and storage are unchanged.
            box.addView(BoardExhibit.plaqueAction(a,
                    BoardExhibit.word(a, "Back to the board",
                            "Zur\u00fcck zur Tafel"),
                    BoardExhibit.word(a,
                            "Back to the board to build a scenario",
                            "Zur\u00fcck zur Tafel, ein Szenario bauen"),
                    dialog::dismiss, PremiumUi.CREAM, "01"));
            return;
        }
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(BoardLayout.libraryColumns(BoardLayout.widthDp(a), BoardLayout.fontScale(a)));
        int shown = 0;
        for (int i = lib.length() - 1; i >= 0; i--) {
            final int index = i;
            JSONObject entry = lib.optJSONObject(i);
            if (entry == null) continue;
            LinearLayout cell = ProToolUi.column(a);
            // Framed thumb over a hairline plaque, no plate box.
            cell.setPadding(0, PremiumUi.dp(a, 12), PremiumUi.dp(a, 8), PremiumUi.dp(a, 8));
            cell.setBackground(BoardExhibit.hairlineTop(a));
            shown++;
            // Plaque index head (board10): silent numeral in
            // the 44dp column + phase caption, as rooms 01-10;
            // was a mono SP line under the name.
            LinearLayout indexRow = ProToolUi.row(a);
            indexRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView num = BoardExhibit.numeral(a,
                    String.format(java.util.Locale.ROOT, "%02d", shown));
            num.setTag("board-library-index-" + shown);
            indexRow.addView(num, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, BoardExhibit.INDEX_NUMERAL_COL_DP), -2));
            JSONArray ph0 = entry.optJSONArray("phases");
            int phaseCount = ph0 == null ? 0 : ph0.length();
            TextView meta = new TextView(a);
            meta.setTag("board-library-meta");
            meta.setText(phaseCount + BoardExhibit.word(a,
                    phaseCount == 1 ? " phase" : " phases",
                    phaseCount == 1 ? " Phase" : " Phasen"));
            BoardExhibit.caption(meta, ProToolUi.muted(), 12);
            indexRow.addView(meta, new LinearLayout.LayoutParams(0, -2, 1));
            cell.addView(indexRow);
            BoardThumbView thumb = new BoardThumbView(a, entry);
            cell.addView(thumb, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 96)));
            TextView name = ProToolUi.text(a, entry.optString("name", BoardExhibit.word(a, "Scenario", "Szenario")), 19, PremiumUi.CREAM, false);
            name.setTag("board-library-name");
            BoardExhibit.caption(name, PremiumUi.CREAM, 19);
            name.setSingleLine(false);
            name.setMaxLines(2);
            name.setEllipsize(null);
            name.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
            cell.addView(name);
            LinearLayout actions = ProToolUi.row(a);
            TextView openAction = ProToolUi.action(a, BoardExhibit.word(a, "Open", "\u00d6ffnen"), BoardExhibit.word(a, "Open ", "") + entry.optString("name") + BoardExhibit.word(a, "", " \u00f6ffnen"), () -> {
                Runnable open = () -> {
                    if (board.loadScenario(index)) { dialog.dismiss(); onOpened.run(); }
                    else a.toastError(BoardExhibit.word(a, "That scenario could not be opened.", "Dieses Szenario konnte nicht ge\u00f6ffnet werden."));
                };
                if (board.isBlank()) open.run();
                   else ActivityStage.confirmSheetDestructive(a, BoardExhibit.word(a, "Replace the current board?", "Aktuelle Tafel ersetzen?"),
                        BoardExhibit.word(a, "Opening \u201c", "\u201e") + entry.optString("name")
                                + BoardExhibit.word(a, "\u201d replaces all ", "\u201c zu \u00f6ffnen ersetzt alle ")
                                + board.phaseCount() + BoardExhibit.word(a,
                                        " phases on the board. Undo is kept"
                                                + " on this device — save first to keep it.",
                                        " Phasen auf der Tafel. R\u00fcckg\u00e4ngig bleibt"
                                                + " auf diesem Ger\u00e4t \u2014 zuerst speichern, um sie zu behalten."),
                        BoardExhibit.word(a, "Open scenario", "Szenario \u00f6ffnen"), BoardExhibit.word(a, "Cancel", "Abbrechen"), open);
            });
            openAction.setTag("board-library-open");
            BoardExhibit.wordAction(openAction);
            openAction.setGravity(android.view.Gravity.CENTER_VERTICAL
                    | android.view.Gravity.START);
            actions.addView(openAction, new LinearLayout.LayoutParams(0, -2, 1));
            // Word action, not a bare ellipsis glyph
            // (board14); same menu, spoken name, handler.
            TextView moreAction = ProToolUi.action(a, BoardExhibit.word(a, "More", "Mehr"), BoardExhibit.word(a, "More actions for ", "Weitere Aktionen f\u00fcr ") + entry.optString("name"),
                    () -> libraryMenu(dialog, box, index, entry.optString("name")));
            moreAction.setTag("board-library-more");
            BoardExhibit.wordAction(moreAction);
            moreAction.setGravity(android.view.Gravity.CENTER_VERTICAL
                    | android.view.Gravity.END);
            actions.addView(moreAction, new LinearLayout.LayoutParams(-2, -2));
            cell.addView(actions, ProToolUi.lp(-1, -2, a, 0, 6, 0, 0));
            // Doorway cell (board14, board15): thumb and
            // name open the scenario on touch via the same
            // Open action (confirm included), but the cell
            // is one TalkBack stop, not three -- it stays
            // out of the accessibility tree; Open and More
            // inside it are the spoken actions.
            cell.setClickable(true);
            cell.setFocusable(false);
            cell.setImportantForAccessibility(
                    android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TrequoTheme.pressFeedback(cell);
            cell.setOnClickListener(v -> openAction.performClick());
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            gp.width = 0;
            gp.setMargins(PremiumUi.dp(a, 4), PremiumUi.dp(a, 4), PremiumUi.dp(a, 4), PremiumUi.dp(a, 4));
            grid.addView(cell, gp);
        }
        box.addView(grid, ProToolUi.lp(-1, -2, a, 0, 12, 0, 0));
    }

    private void libraryMenu(Dialog dialog, LinearLayout box, int index, String name) {
        final String[] items = {BoardExhibit.word(a, "Rename", "Umbenennen"), BoardExhibit.word(a, "Duplicate", "Duplizieren"), BoardExhibit.word(a, "Delete", "L\u00f6schen")};
        ActivityStage.choiceSheet(a, name, java.util.Arrays.asList(items), null, which -> {
            if (which == 0) {
                EditText input = a.edit(BoardExhibit.word(a, "Scenario name", "Szenarioname"));
                input.setText(name);
                ActivityStage.formSheet(a, BoardExhibit.word(a, "Rename scenario", "Szenario umbenennen"), input, BoardExhibit.word(a, "Save", "Speichern"), () -> {
                    String problem = board.renameSavedScenario(index, input.getText().toString());
                    if (problem != null) a.toast(problem);
                    syncScreen.run();
                    paintLibrary(dialog, box);
                }, BoardExhibit.word(a, "Cancel", "Abbrechen"));
            } else if (which == 1) {
                // Audit F-13 fixed: duplicate the stored entry; the board in
                // front of the coach is not loaded over or changed at all.
                if (board.duplicateLibraryEntry(index)) {
                    a.toast(BoardExhibit.word(a, "Duplicated \u201c", "Dupliziert \u201e") + name + "\u201d.");
                    paintLibrary(dialog, box);
                } else {
                    a.toastError(BoardExhibit.word(a, "That scenario could not be duplicated.", "Dieses Szenario konnte nicht dupliziert werden."));
                }
            } else {
                ActivityStage.confirmSheetDestructive(a, BoardExhibit.word(a, "Delete \u201c", "\u201e") + name + BoardExhibit.word(a, "\u201d?", "\u201c l\u00f6schen?"),
                        BoardExhibit.word(a, "This removes it from the library. The board in front of you is not changed.", "Das entfernt es aus der Bibliothek. Die Tafel vor dir bleibt unver\u00e4ndert."),
                        BoardExhibit.word(a, "Delete", "L\u00f6schen"), BoardExhibit.word(a, "Cancel", "Abbrechen"),
                        () -> { board.deleteScenario(index); paintLibrary(dialog, box); });
            }
        }, null, null);
    }
}
