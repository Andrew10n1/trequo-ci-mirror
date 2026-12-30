package com.pitchcraft.coach;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.List;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): the editor's note, as it appears on Heute.
 *
 * The magazine's cover story is always the next learning step, and this is its slot: the editor
 * (Coach K) writes one note a day, grounded in the coach's own stored evidence, in an editorial
 * voice. It is a column, not a chat: a kicker, a serif headline, a standfirst, the grounding line,
 * the labelled editor's view, and one question. No photo — the Coach K cover
 * (photo_track_t5.webp) belongs to the Coach K screen alone, and Coach K has no face in this app. The visual beside the note is the board
 * instrument: the latest decision drawn on the pitch, where the decision happened.
 *
 * Lane A wires this slot into Heute (see CONTRACT.md): content comes from {@link EditorsNote},
 * the fallback when there is nothing to say is the note itself (it says so, honestly), and the
 * note works with Coach K unconfigured because it is deterministic — the "Ask the editor" button
 * is the only part that needs the endpoint, and it says so when there is none.
 *
 * T4 (dark-purple redesign, 4 Dec 2026): chrome only — the kicker reads muted and the
 * headline and question in the text token. Gold on Heute is reserved for the fixture
 * card's round arrow and route numbers, so this note takes no gold: its kicker stays
 * muted and its action is the outlined secondary treatment, not a second primary.
 * The data wiring is exactly as Lane E left it: the note
 * still comes from {@link EditorsNote#derive} over stored evidence only, and the editor's view stays
 * labelled and number-free. No logic, store-key, page-key or copy changes.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class EditorsNoteView extends LinearLayout {
    /** Host routing for the note slot. Lane A implements this on Heute. */
    interface Host {
        /** Open Coach K with the note's moment as context. */
        void askEditor(CoachKContext context);

        /** Open the Decision Trainer (used by the fallback, when there is nothing to write about yet). */
        void openDecide();
    }

    private EditorsNoteView(Context c, EditorsNote.Note note, boolean coachConfigured, Host host) {
        super(c);
        setOrientation(LinearLayout.VERTICAL);
        setTag("editors-note-view");
        // Exhibit plaque column, not a boxed card: hairline rule
        // on the room ground, serif headline, plaque action
        // (whole-family redesign 2026-12-30, base a715ac80).
        LinearLayout page = new LinearLayout(c);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackground(HomeExhibit.hairlineTop(c));
        page.setPadding(0, PremiumUi.dp(c, 18), 0, 0);
        page.addView(TrequoUi.text(c, "COACH K · THE EDITOR'S NOTE", TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true));
        if (!note.sessionLabel.isEmpty()) {
            TextView session = TrequoUi.text(c, note.sessionLabel.toUpperCase(java.util.Locale.ROOT),
                    TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
            session.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
            page.addView(session);
        }
        TextView headline = TrequoUi.text(c, note.headline, TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        headline.setTypeface(TrequoType.display(c));
        page.addView(headline);
        page.addView(TrequoUi.text(c, note.standfirst, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        if (note.hasEvidence) {
            page.addView(TrequoUi.text(c, "From your stored evidence: " + note.grounding,
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            TextView view = EditorialUi.italic(c, note.view, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY);
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
            vp.topMargin = TrequoTheme.space(c, 3);
            page.addView(view, vp);
            // The question is the note's punchline: set it in italic serif, the editorial voice.
            page.addView(EditorialUi.italic(c,
                    ("de".equals(java.util.Locale.getDefault().getLanguage())
                            ? "Die Frage des Redakteurs: " : "The editor's question: ")
                            + note.question,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT));
        }
        if (host != null) {
            if (note.hasEvidence) {
                page.addView(HomeExhibit.plaqueAction(c, coachConfigured ? "Ask the editor" : "Ask the editor — setup needed", () -> host.askEditor(note.context)));
                if (!coachConfigured) {
                    page.addView(TrequoUi.text(c, "Coach K is not set up yet, so the editor cannot answer. The note above is written from your stored evidence and needs no setup.",
                            TrequoTheme.TEXT_CAPTION, TrequoTheme.WARNING, false));
                }
            } else {
                page.addView(HomeExhibit.plaqueAction(c,
                        "de".equals(java.util.Locale.getDefault().getLanguage())
                                ? "Erstes Szenario entscheiden"
                                : "Decide your first scenario", host::openDecide));
            }
        }
        StringBuilder spoken = new StringBuilder("Coach K, the editor's note. ").append(note.headline).append(" ").append(note.standfirst);
        if (note.hasEvidence) spoken.append(" ").append(note.view);
        page.setContentDescription(spoken.toString());
        addView(page);
        // The note arrives alive (owner: more life, 3 Dec 2026): a short fade-and-rise on first
        // appearance, on the page-motion token — and not at all when reduced motion is on.
        if (!TrequoTheme.reduceMotion(c)) {
            setAlpha(0f);
            setTranslationY(TrequoTheme.space(c, 3));
            animate().alpha(1f).translationY(0f).setDuration(TrequoTheme.MOTION_PAGE_MS).start();
        }
    }

    /**
     * Build the Heute slot from stored records. {@code titleOf} resolves a lesson id to its title
     * (or null, in which case the id is shown); {@code host} may be null (read-only preview).
     */
    static EditorsNoteView view(Context c, KeyValueStore store, JSONArray scenarios,
                                List<AssessmentHistory.Entry> history, List<String> lessonIds,
                                java.util.function.Function<String, String> titleOf,
                                boolean coachConfigured, Host host) {
        DecisionEngine engine = null;
        try {
            if (scenarios != null) engine = new DecisionEngine(scenarios, store);
        } catch (Exception ignored) {
            engine = null;
        }
        AssessmentHistory.Entry latest = history == null || history.isEmpty() ? null : history.get(0);
        int due = 0;
        String lowQuizTitle = "";
        try {
            due = LessonReview.dueLessons(lessonIds, store, System.currentTimeMillis()).size();
            if (lessonIds != null) {
                for (String id : lessonIds) {
                    double ratio = ProfileEvidence.quizRatio(store.get("quiz." + id, ""));
                    if (ratio >= 0 && ratio < ProfileEvidence.REVISIT_BELOW) {
                        String title = titleOf == null ? null : titleOf.apply(id);
                        lowQuizTitle = title == null || title.trim().isEmpty() ? id : title;
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
            due = 0;
        }
        EditorsNote.Note note = EditorsNote.derive(engine, scenarios, latest, due, lowQuizTitle, System.currentTimeMillis());
        return new EditorsNoteView(c, note, coachConfigured, host);
    }

    /** Build the slot from an already-derived note (tests and previews). */
    static EditorsNoteView fromNote(Context c, EditorsNote.Note note, boolean coachConfigured, Host host) {
        return new EditorsNoteView(c, note == null ? new EditorsNote.Note() : note, coachConfigured, host);
    }
}
