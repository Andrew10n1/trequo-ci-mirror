package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reader cue-card extraction (design audit 14 Dec 2026, section 3).
 *
 * <p>Long-form is the reader's job at the desk; pitch-side the coach needs
 * the cues. The coaching-cues section already exists in
 * {@code EditorialReaderActivity} (the {@code teachingPoints} block at the
 * staged line ~515: the first point is the pull quote, points 1..n are the
 * cue deck). This extracts exactly those cues — no new content, nothing
 * invented — and surfaces them one at a time as a {@link PitchSideCard}:
 * setup line, ONE cue at arm's length, Next.
 *
 * <p>IVORY CONFLICT — FLAGGED, NOT OVERRIDDEN: the owner said keep the ivory
 * Editorial reader; the staged code removed the ivory "paper mode" page
 * (whole app dark purple, EditorialReaderActivity header). This class takes
 * no side: it changes no reader palette, defines no colour of its own, and
 * renders through {@link TrequoTheme} tokens like the rest of the app, so
 * whichever way the owner settles the reader, the cue cards follow.
 */
final class ReaderCueCards {

    private ReaderCueCards() {}

    /**
     * Cues from a lesson's teaching points, mirroring the reader's own rule:
     * point 0 is the pull quote, points 1..n are cues. Blank/null entries are
     * dropped; a lesson with fewer than two points has no cue deck (the
     * reader shows none either) and yields an empty list.
     */
    static List<String> extractCues(List<String> teachingPoints) {
        if (teachingPoints == null || teachingPoints.size() < 2) return Collections.emptyList();
        List<String> cues = new ArrayList<>();
        for (int i = 1; i < teachingPoints.size(); i++) {
            String cue = teachingPoints.get(i);
            if (cue == null) continue;
            // Android org.json optString on a JSON null yields the literal
            // "null" (AGENTS.md trap) — never show that as a coaching cue.
            cue = cue.trim();
            if (!cue.isEmpty() && !"null".equals(cue)) cues.add(cue);
        }
        return cues;
    }

    /** One cue as a pitch card. Diagram slot may be null (empty plate). */
    static View cueCard(Context ctx, String setup, String cue, int minutes,
                        View diagram, String nextLabel, Runnable onNext) {
        return PitchSideCard.create(ctx,
                new PitchSideCard.Step(setup, cue, minutes, ""), diagram, nextLabel, onNext);
    }

    /**
     * The extracted cue deck, one cue at a time: Next walks the cues, the
     * last Next finishes (back to the lesson / session). Empty deck renders
     * nothing — the caller keeps the reader as the surface.
     */
    static final class CueDeckView extends FrameLayout {
        private final String setup;
        private final List<String> cues;
        private final int minutes;
        private final Runnable onFinish;
        private int index;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        CueDeckView(Context c) { this(c, "", java.util.Collections.emptyList(), 0, () -> { }); }

        CueDeckView(Context ctx, String setup, List<String> teachingPoints,
                    int minutes, Runnable onFinish) {
            super(ctx);
            this.setup = setup == null ? "" : setup;
            this.cues = extractCues(teachingPoints);
            this.minutes = minutes;
            this.onFinish = onFinish;
            show(0);
        }

        int cueCount() { return cues.size(); }
        int currentIndex() { return index; }

        private void show(int at) {
            removeAllViews();
            if (cues.isEmpty()) return;
            index = Math.max(0, Math.min(at, cues.size() - 1));
            boolean last = index == cues.size() - 1;
            boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());
            setTag("lesson-cue-deck");
            setContentDescription((german ? "Hinweis " : "Cue ") + (index + 1)
                    + (german ? " von " : " of ") + cues.size());
            // Visible index in words EN+DE, so position is never
            // TalkBack-only; setup kept verbatim after the index.
            String indexLine = (german ? "Hinweis " : "Cue ") + (index + 1)
                    + (german ? " von " : " of ") + cues.size()
                    + (setup.isEmpty() ? "" : " · " + setup);
            // Next replaces the whole card (and the focused button with it);
            // announce the new cue so TalkBack focus loss is not silence.
            if (at > 0) TrequoA11y.announce(this,
                    (german ? "Hinweis " : "Cue ") + (index + 1)
                            + (german ? " von " : " of ") + cues.size()
                            + ". " + cues.get(index));
            addView(cueCard(getContext(), indexLine, cues.get(index), minutes, null,
                    last ? (german ? "Fertig" : "Done")
                            : (german ? "Nächster Hinweis" : "Next cue"),
                    () -> {
                        if (last) { if (onFinish != null) onFinish.run(); }
                        else show(index + 1);
                    }), new LayoutParams(-1, -2));
        }
    }
}
