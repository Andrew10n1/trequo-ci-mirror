package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Football Notebook route (notes, search, entries).
 * Split out of ProfileHub (Phase 6 god-file split, 2026-12-23) with no
 * behaviour change: ProfileHub keeps a delegating method with the same
 * name/signature, and this section instance lives as long as the hub, so
 * gate/busy state lifetime is unchanged.
 *
 * Profile9 whole-family redesign (2026-12-30): the Notebook was
 * the last Profile sub-room in old grammar -- boxed back/save/
 * export buttons, a plain title, caps entry labels and
 * hard-coded English doors in both languages. It now opens as
 * the family exhibit: plaque back door, numbered plate heads,
 * a fold door for the new note (open when the book is empty,
 * as before), plaque save/export/show-more doors, numbered
 * sentence-case entries and plaque action cells instead of the
 * 2x2 boxed buttons. Routes, storage keys, drafts, search,
 * pagination and every handler are unchanged; copy resolves
 * EN/DE via ProfileDeepExhibit, gold stays out of this room.
 *
 * Profile23 whole-family redesign (2026-12-31): this room was
 * held out of Profile22, so it kept the old fixed-size grammar
 * the rest of the family shed -- plate ignoring font scale,
 * 24/20/15sp serif titles fixed, new-note fold snapping open.
 * Plate and every door/record title now step at XL under the
 * plate (doorTitleSp), and the fold rises 16dp/260ms like
 * every family door. 1.0x sizes, routes, storage, drafts,
 * search, pagination, spoken labels and gold-zero unchanged.
 *
 * Profile28 whole-family redesign (2026-12-31): the last
 * fixed sizes in the family stood in this room -- 9 quiet
 * lines (plate/row numerals, captions, state, scope,
 * kicker, empty/excerpt body) and 2 glyphs (plaque arrow,
 * fold) stayed 14/15/16/20sp while every other Profile
 * room stepped at XL (profile26/27), so at 320-DE-XL the
 * footnote read as loud as its stepped door and the
 * pointer outranked it. Every site now takes captionSp/
 * recordSp/bodySp/glyphSp(fontScale()): 1.0x identical,
 * XL effective still grows, hierarchy restored, DE whole
 * words keep their width. Routes, storage, drafts,
 * search, pagination, spoken labels, >=48dp plaque rows
 * and gold-zero unchanged; no fixed text size remains
 * anywhere in the Profile family.
 */
final class ProfileNotebookSection {
    private final MainActivity a;

    ProfileNotebookSection(MainActivity activity) {
        this.a = activity;
    }

    private boolean german() {
        return AppLanguage.german(a);
    }

    private String lab(String en, String de) {
        return ProfileDeepExhibit.label(en, de, german());
    }

    private int plate = ProfileDeepExhibit.FIRST_PLATE;

    private int widthDp() {
        return Math.round(a.getResources().getDisplayMetrics()
                .widthPixels
                / a.getResources().getDisplayMetrics().density);
    }

    private float fontScale() {
        return a.getResources().getConfiguration().fontScale;
    }

    /** Exhibit plate head: hairline, muted numeral, headline
     *  title -- same grammar as the Profile deep rooms. */
    private LinearLayout exhibitPlate(String key) {
        LinearLayout plateView = a.column(a);
        plateView.setTag("profile-notebook-plate");
        plateView.setPadding(0, PremiumUi.dp(a, 28), 0,
                PremiumUi.dp(a, 16));
        plateView.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 16), 0, 0);
        TextView numeral = TrequoUi.text(a,
                ProfileDeepExhibit.plateNumeral(plate++),
                ProfileDeepExhibit.recordSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        numeral.setTypeface(TrequoType.monoMedium(a));
        numeral.setTag("profile-notebook-plate-numeral");
        row.addView(numeral, new LinearLayout.LayoutParams(
                PremiumUi.dp(a,
                        ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
        int titleSp = ProfileDeepExhibit.plateTitleSp(
                widthDp(), true, fontScale());
        TextView title = TrequoUi.text(a,
                ProfileDeepExhibit.plateLabel(key, german()),
                titleSp, TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(title, titleSp);
        title.setTag("profile-notebook-plate-title");
        TrequoA11y.heading(title);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        plateView.addView(row);
        return plateView;
    }

    /** Plaque door: headline title, quiet caption, muted arrow,
     *  hairline above. Replaces the boxed buttons. */
    private View plaqueAction(String title, String caption,
            Runnable action) {
        LinearLayout wrap = a.column(a);
        wrap.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setTag("profile-notebook-plaque-action");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 12));
        row.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.plaqueRowDp(
                        a.getResources().getConfiguration()
                                .fontScale)));
        LinearLayout words = a.column(a);
        TextView t = TrequoUi.text(a, title,
                ProfileDeepExhibit.doorTitleSp(20, widthDp(),
                        fontScale()),
                TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.headline(a));
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(t);
        if (caption != null && !caption.isEmpty()) {
            TextView cap = EditorialUi.italic(a, caption,
                    ProfileDeepExhibit.captionSp(fontScale()),
                    TrequoTheme.TEXT_SECONDARY);
            cap.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            cap.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(cap);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView go = TrequoUi.text(a, "\u2192",
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        go.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        go.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(go, new LinearLayout.LayoutParams(-2, -2));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setContentDescription(caption == null
                || caption.isEmpty() ? title
                : title + ". " + caption);
        row.setOnClickListener(v -> action.run());
        wrap.addView(row);
        return wrap;
    }

    /** One note action as a plaque cell (two per row, hairline
     *  above): readable at 320/XL/DE, no boxed button. */
    private View plaqueCell(String title, Runnable action) {
        TextView cell = TrequoUi.text(a, title,
                ProfileDeepExhibit.doorTitleSp(15, widthDp(),
                        fontScale()),
                TrequoTheme.TEXT, true);
        cell.setTypeface(TrequoType.headline(a));
        cell.setTag("profile-notebook-action");
        cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.setPadding(0, PremiumUi.dp(a, 10),
                PremiumUi.dp(a, 12), PremiumUi.dp(a, 10));
        cell.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.evidenceRowDp(
                        a.getResources().getConfiguration()
                                .fontScale)));
        cell.setClickable(true);
        TrequoA11y.buttonRole(cell);
        cell.setFocusable(true);
        cell.setContentDescription(title);
        cell.setOnClickListener(v -> action.run());
        return cell;
    }

    /** Plaque empty room (profile18): an empty notebook /
     *  no-results room stands in the exhibit -- serif title,
     *  italic body, one plaque door when there is a way out --
     *  replacing the shared GuidedUx empty card. Words are
     *  the same string resources (EN+DE by locale). */
    private View plaqueEmpty(int titleRes, int bodyRes,
            int actionRes, Runnable action) {
        LinearLayout room = a.column(a);
        room.setTag("profile-notebook-plaque-empty");
        room.setPadding(0, PremiumUi.dp(a, 8), 0,
                PremiumUi.dp(a, 12));
        int emptySp = ProfileDeepExhibit.doorTitleSp(24,
                widthDp(), fontScale());
        TextView title = TrequoUi.text(a, a.getString(titleRes),
                emptySp, TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(title, emptySp);
        TrequoA11y.heading(title);
        room.addView(title);
        TextView body = EditorialUi.italic(a,
                a.getString(bodyRes),
                ProfileDeepExhibit.bodySp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        body.setPadding(0, PremiumUi.dp(a, 8), 0,
                PremiumUi.dp(a, 8));
        room.addView(body);
        if (action != null && actionRes != 0) {
            room.addView(plaqueAction(a.getString(actionRes),
                    "", action));
        }
        return room;
    }

    /** Plaque edit (profile25): a stored-record field under
     *  a stepped serif label, hairline above, one spoken
     *  label on the field itself -- the mounting ProfileHub
     *  rooms took in Profile16, now family-wide. The shared
     *  field is unchanged; callers keep read/write/drafts. */
    private EditText addPlaqueEdit(LinearLayout parent,
            String label, String hint) {
        LinearLayout wrap = a.column(a);
        wrap.setTag("profile-notebook-plaque-edit");
        wrap.addView(AnalyseHubArt.rule(a));
        TextView head = TrequoUi.text(a, label,
                ProfileDeepExhibit.doorTitleSp(
                        ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP,
                        widthDp(), fontScale()),
                TrequoTheme.TEXT, true);
        head.setTypeface(TrequoType.headline(a));
        head.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 4));
        head.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wrap.addView(head);
        EditText field = a.edit(hint);
        field.setContentDescription(label);
        field.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.PLAQUE_EDIT_MIN_DP));
        wrap.addView(field);
        parent.addView(wrap);
        return field;
    }

    void render(String query) {
        plate = ProfileDeepExhibit.FIRST_PLATE;
        a.body.removeAllViews();
        if (!"profile".equals(a.page) && !"create".equals(a.page))
            a.body.addView(plaqueAction(
                    lab("\u2190 Profile", "\u2190 Profil"),
                    lab("Back to your file",
                            "Zur\u00FCck zu deiner Akte"),
                    () -> a.showPageBack("profile")));
        a.body.addView(exhibitPlate("notebook"));
        // Connected chain strip: notes are station 1 of 5, never a dead room.
        a.body.addView(ChainStripView.build(a, new StoreKeyValue(a.store),
                german(), () -> a.showPage(
                        ChainState.read(new StoreKeyValue(a.store)).route())));
        EditText search = addPlaqueEdit(a.body,
                lab("Search", "Suche"),
                a.getString(R.string.coaching_notebook_search));
        search.setText(query);
        JSONArray existingNotes = a.store.getArray("notebook.entries");
        // New-note fold door: serif title, visible state word,
        // quiet glyph; open when the book is empty, as the old
        // compact section was. Fields/save live inside the fold.
        final boolean german = german();
        LinearLayout noteContent = a.column(a);
        noteContent.setTag("profile-notebook-new-group");
        noteContent.setVisibility(existingNotes.length() == 0
                ? View.VISIBLE : View.GONE);
        LinearLayout noteDoor = a.row(a);
        noteDoor.setTag("profile-notebook-new-toggle");
        noteDoor.setGravity(Gravity.CENTER_VERTICAL);
        noteDoor.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 12));
        noteDoor.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.plaqueRowDp(
                        a.getResources().getConfiguration()
                                .fontScale)));
        LinearLayout doorWords = a.column(a);
        int doorSp = ProfileDeepExhibit.doorTitleSp(24,
                widthDp(), fontScale());
        TextView doorTitle = TrequoUi.text(a,
                a.getString(R.string.coaching_notebook_new), doorSp,
                TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(doorTitle, doorSp);
        doorTitle.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        doorWords.addView(doorTitle);
        TextView doorCaption = EditorialUi.italic(a,
                ProfileDeepExhibit.notebookNewCaption(german),
                ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        doorCaption.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        doorCaption.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        doorWords.addView(doorCaption);
        final TextView doorState = EditorialUi.italic(a,
                ProfileDeepExhibit.foldStateWord(
                        existingNotes.length() == 0, german),
                ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        doorState.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        doorState.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        doorWords.addView(doorState);
        noteDoor.addView(doorWords,
                new LinearLayout.LayoutParams(0, -2, 1));
        final TextView doorGlyph = TrequoUi.text(a,
                ProfileDeepExhibit.foldGlyph(
                        existingNotes.length() == 0),
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        doorGlyph.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        doorGlyph.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        noteDoor.addView(doorGlyph,
                new LinearLayout.LayoutParams(-2, -2));
        noteDoor.setClickable(true);
        TrequoA11y.buttonRole(noteDoor);
        noteDoor.setFocusable(true);
        noteDoor.setContentDescription(ProfileDeepExhibit.foldSpoken(
                a.getString(R.string.coaching_notebook_new),
                existingNotes.length() == 0, german));
        noteDoor.setOnClickListener(v -> {
            boolean show = noteContent.getVisibility()
                    != View.VISIBLE;
            noteContent.animate().cancel();
            noteContent.setVisibility(show ? View.VISIBLE
                    : View.GONE);
            if (show) {
                // Profile23: the last family fold rises like
                // every other door -- 16dp/260ms decelerate,
                // end state exact so stills judge unmoved.
                noteContent.setAlpha(0f);
                noteContent.setTranslationY(PremiumUi.dp(a,
                        ProfileExhibitGeometry.DRAWER_RISE_DP));
                noteContent.animate().alpha(1f).translationY(0f)
                        .setDuration(ProfileExhibitGeometry
                                .DRAWER_SETTLE_MS)
                        .setInterpolator(
                                new android.view.animation
                                        .DecelerateInterpolator())
                        .start();
            } else {
                noteContent.setAlpha(1f);
                noteContent.setTranslationY(0f);
            }
            doorState.setText(ProfileDeepExhibit.foldStateWord(
                    show, german));
            doorGlyph.setText(ProfileDeepExhibit.foldGlyph(show));
            noteDoor.setContentDescription(
                    ProfileDeepExhibit.foldSpoken(
                            a.getString(
                                    R.string.coaching_notebook_new),
                            show, german));
        });
        a.body.addView(AnalyseHubArt.rule(a));
        a.body.addView(noteDoor);
        EditText tags = addPlaqueEdit(noteContent,
                lab("Tags", "Schlagw\u00F6rter"),
                a.getString(R.string.coaching_notebook_tags));
        EditText text = addPlaqueEdit(noteContent,
                lab("Note", "Notiz"),
                a.getString(R.string.coaching_notebook_text));
        text.setMinLines(3);
        DraftField.attach(a.store, text, "notebook.note");
        DraftField.attach(a.store, tags, "notebook.tags"); // F-28: both drafts or neither
        noteContent.addView(plaqueAction(
                a.getString(R.string.coaching_notebook_save), "", () -> {
            if (text.getText().toString().trim().isEmpty()) {
                a.toast(a.getString(R.string.coaching_notebook_empty_edit)); return;
            }
            JSONArray notes = a.store.getArray("notebook.entries");
            JSONObject note = new JSONObject();
            try {
                note.put("text", text.getText().toString().trim());
                note.put("tags", tags.getText().toString().trim());
                note.put("created", System.currentTimeMillis());
                notes.put(note);
            } catch (JSONException e) {
                a.toastError(ProfileDeepExhibit.notebookSaveError(german()));
                return;
            }
            a.store.put("notebook.entries", notes.toString());
            DraftField.clear(a.store, "notebook.note");
            DraftField.clear(a.store, "notebook.tags");
            render(needleFor(search));
        }));
        a.body.addView(noteContent);
        a.body.addView(plaqueAction(
                a.getString(R.string.coaching_notebook_export),
                lab("Notes and lesson answers in one file",
                        "Notizen und Lektionsantworten in einer Datei"),
                () -> {
            // F-09: export scope matches search scope (notes + lesson answers).
            JSONArray answers = new JSONArray();
            for (String id : a.lessonIds()) {
                String answer = a.store.get("answer." + id, "");
                if (answer.isEmpty()) continue;
                JSONObject lesson = a.curriculum == null ? null : a.curriculum.lesson(id);
                try {
                    answers.put(new JSONObject()
                            .put("title", lesson == null ? id : lesson.optString("title", id))
                            .put("answer", answer));
                } catch (JSONException ignored) {
                    // Skip one unexportable answer; export the rest.
                }
            }
            android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(android.content.Intent.EXTRA_TEXT, CoachingHandoffs.notebookExport(
                    a.store.getArray("notebook.entries"), answers,
                    german()));
            a.startActivity(android.content.Intent.createChooser(send,
                    a.getString(R.string.coaching_notebook_export)));
                }));
        TextView scope = EditorialUi.italic(a,
                a.getString(R.string.coaching_notebook_scope),
                ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        scope.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
        a.body.addView(scope);
        a.body.addView(exhibitPlate("notebook-entries"));
        LinearLayout results = a.column(a);
        a.body.addView(results);
        final int pageSize = 6;
        boolean[] showAll = {false};
        Runnable[] filter = new Runnable[1];
        filter[0] = () -> {
            results.removeAllViews();
            String needle = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            JSONArray notes = a.store.getArray("notebook.entries");
            int shown = 0;
            int hidden = 0;
            for (int i = notes.length() - 1; i >= 0; i--) {
                JSONObject note = notes.optJSONObject(i);
                if (note == null) continue;
                String noteText = note.optString("text");
                String noteTags = note.optString("tags");
                if (needle.isEmpty() || (noteText + " " + noteTags).toLowerCase(Locale.ROOT).contains(needle)) {
                    if (!showAll[0] && shown >= pageSize) { hidden++; continue; }
                    final int noteIndex = i;
                    addNotebookCard(results, shown + 1,
                            ProfileDeepExhibit.notebookEntryLabel(
                                    noteTags,
                                    CoachingHandoffs.dateLabel(
                                            note.optLong("created", 0)),
                                    german()),
                            noteText,
                            ProfileDeepExhibit.notebookOpenWord(
                                    false, german()));
                    // Renderfix 2026-12-25: four weighted buttons in
                    // one row left ~21dp of text per cell at 320dp --
                    // every label ellipsised to fragments. Two rows
                    // of two keep each action readable at 320/XL/DE.
                    LinearLayout noteActions = a.column(a);
                    LinearLayout noteRowTop = a.row(a);
                    LinearLayout noteRowBottom = a.row(a);
                    noteActions.addView(noteRowTop);
                    noteActions.addView(noteRowBottom);
                    noteRowTop.addView(plaqueCell(a.getString(R.string.coaching_notebook_edit), () -> {
                        // F-09: edit covers tags too; empty text is refused.
                        LinearLayout form = a.column(a);
                        EditText editTags = addPlaqueEdit(form,
                                lab("Tags", "Schlagw\u00F6rter"),
                                a.getString(R.string.coaching_notebook_tags));
                        editTags.setText(noteTags);
                        EditText edit = addPlaqueEdit(form,
                                lab("Note", "Notiz"),
                                a.getString(R.string.coaching_notebook_text));
                        edit.setText(noteText);
                        ActivityStage.formSheet(a, a.getString(R.string.coaching_notebook_edit),
                                form, a.getString(R.string.coaching_save), () -> {
                            if (edit.getText().toString().trim().isEmpty()) {
                                a.toast(a.getString(R.string.coaching_notebook_empty_edit));
                                return;
                            }
                            JSONArray all = a.store.getArray("notebook.entries");
                            JSONObject n = all.optJSONObject(noteIndex);
                            if (n == null) return;
                            try {
                                n.put("text", edit.getText().toString().trim());
                                n.put("tags", editTags.getText().toString().trim());
                                n.put("edited", System.currentTimeMillis());
                                all.put(noteIndex, n);
                            } catch (JSONException e) {
                                a.toastError(ProfileDeepExhibit.notebookSaveError(german()));
                                return;
                            }
                            a.store.put("notebook.entries", all.toString());
                            render(needleFor(search));
                        }, a.getString(R.string.coaching_cancel));
                    }), new LinearLayout.LayoutParams(0, -2, 1));
                    noteRowTop.addView(plaqueCell(a.getString(R.string.coaching_delete), () ->
                            ActivityStage.confirmSheetDestructive(a,
                                    a.getString(R.string.coaching_notebook_delete_title),
                                    a.getString(R.string.coaching_notebook_delete_body),
                                    a.getString(R.string.coaching_delete),
                                    a.getString(R.string.coaching_cancel), () -> {
                                        JSONArray all = a.store.getArray("notebook.entries");
                                        JSONArray kept = new JSONArray();
                                        for (int k = 0; k < all.length(); k++) {
                                            if (k != noteIndex) kept.put(all.opt(k));
                                        }
                                        a.store.put("notebook.entries", kept.toString());
                                        render(needleFor(search));
                                    })), new LinearLayout.LayoutParams(0, -2, 1));
                    noteRowBottom.addView(plaqueCell(a.getString(R.string.coaching_notebook_session_focus), () -> {
                        JSONArray added = new JSONArray().put(CoachingHandoffs.block(
                                "Notebook focus", 10, noteText, ""));
                        int fresh = CoachingHandoffs.newBlockCount(
                                a.store.getArray("session.blocks"), added);
                        a.store.put("session.blocks", CoachingHandoffs.appendBlocks(
                                a.store.getArray("session.blocks"), added).toString());
                        a.toast(fresh == 0
                                ? a.getString(R.string.coaching_already_in_session)
                                : a.getString(R.string.coaching_added_to_session));
                        a.showPage("session");
                    }), new LinearLayout.LayoutParams(0, -2, 1));
                    // F-09: link a note to the IDP surface as check-in evidence
                    // reference (alias-only, local; coach writes the check-in there).
                    noteRowBottom.addView(plaqueCell(a.getString(R.string.coaching_notebook_link_idp),
                            () -> {
                                a.getSharedPreferences("pitchcraft_playerdev",
                                                android.content.Context.MODE_PRIVATE)
                                        .edit().putString(PlayerIdp.EVIDENCE_DRAFT_KEY,
                                        CoachingHandoffs.evidenceRef("note",
                                                String.valueOf(note.optLong("created", 0)),
                                                "Notebook " + CoachingHandoffs.dateLabel(
                                                        note.optLong("created", 0))
                                                        + ": " + noteText))
                                        .apply();
                                a.showPage("idp");
                            }), new LinearLayout.LayoutParams(0, -2, 1));
                    results.addView(noteActions);
                    shown++;
                }
            }
            for (String id : a.lessonIds()) {
                String answer = a.store.get("answer." + id, "");
                /* The title is read only for lessons with a written answer, one copy each. */
                JSONObject lesson = answer.isEmpty() ? null
                        : (a.curriculum == null ? null : a.curriculum.lesson(id));
                String title = lesson == null ? "" : lesson.optString("title");
                if (!answer.isEmpty() && (needle.isEmpty() || (answer + title).toLowerCase(Locale.ROOT).contains(needle))) {
                    if (!showAll[0] && shown >= pageSize) { hidden++; continue; }
                    addNotebookCard(results, shown + 1,
                            ProfileDeepExhibit.notebookLessonLabel(
                                    german()),
                            title + "\n\n" + answer,
                            ProfileDeepExhibit.notebookOpenWord(
                                    true, german()));
                    shown++;
                }
            }
            if (shown == 0 && needle.isEmpty()) {
                results.addView(plaqueEmpty(R.string.guided_notebook_empty_title,
                        R.string.guided_notebook_empty_body, 0, null));
            } else if (shown == 0) {
                // Search with no results used to render blank; name it and offer the way out.
                results.addView(plaqueEmpty(R.string.guided_no_results_title,
                        R.string.guided_no_results_body, R.string.guided_clear_search,
                        () -> search.setText("")));
            }
            if (hidden > 0) {
                final int hiddenCount = hidden;
                results.addView(plaqueAction(
                        ProfileDeepExhibit.notebookShowMore(
                                hiddenCount, german()), "", () -> {
                    showAll[0] = true;
                    filter[0].run();
                }));
            }
        };
        search.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> filter[0].run()));
        filter[0].run();
    }

    String needleFor(EditText field) {
        return field.getText().toString();
    }

    void addNotebookCard(LinearLayout parent, int index,
            String label, String content, String action) {
        // Numbered plaque entry: hairline above, muted numeral,
        // sentence-case kicker, serif excerpt, disclosure door
        // for the full text. No box, no icon tile, no caps.
        LinearLayout entry = a.column(a);
        entry.setTag("profile-notebook-entry");
        entry.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 8));
        entry.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setPadding(0, PremiumUi.dp(a, 12), 0, 0);
        TextView numeral = TrequoUi.text(a,
                String.format(Locale.ROOT, "%02d", index),
                ProfileDeepExhibit.captionSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        numeral.setTypeface(TrequoType.monoMedium(a));
        row.addView(numeral, new LinearLayout.LayoutParams(
                PremiumUi.dp(a,
                        ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
        LinearLayout words = a.column(a);
        // Profile18: entry label is an italic plaque line,
        // never a 12sp kicker; whole at 320/XL/DE.
        TextView kicker = EditorialUi.italic(a,
                ProfileCoachSection.clip(label, 48),
                ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        kicker.setTag("profile-notebook-plaque-line");
        words.addView(kicker);
        TextView excerpt = EditorialUi.italic(a,
                ProfileCoachSection.clip(content, 170),
                ProfileDeepExhibit.bodySp(fontScale()),
                TrequoTheme.TEXT);
        excerpt.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        words.addView(excerpt);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        entry.addView(row);
        a.addDisclosure(entry, action, content);
        parent.addView(entry);
    }

}
