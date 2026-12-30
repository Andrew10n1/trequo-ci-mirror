package com.pitchcraft.coach;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * The magazine's section index (Lane B, ui-ux-transformation, 3 Dec 2026).
 *
 * <p>A track is a section of the magazine; each lesson is one feature in it. The index is
 * editorial, not a list of rows: a state icon leads, the feature's own serif headline follows,
 * one muted line carries only the stored quiz score (and a review glyph when a recall check is
 * due), and a hairline separates features. The next feature leads — larger headline, gold disc,
 * gold rule — because it is the cover story's continuation. Done features sit quiet in muted
 * numerals. Nothing here is a card, a dashboard stat, or a repeated template: the section's
 * character comes from its photograph (when it has one that reads as learning) and its
 * typography.
 *
 * <p>Icon-first (owner, 3 Dec 2026, 17:57): the state is the icon. The disc shows a check for
 * done, a play arrow for the next stop, and the feature's number for open and locked stops (a
 * locked number reads muted with no chevron). The state word, the unlock hint and the review
 * wording live only in the content description. Headlines and standfirsts are never iconified
 * (owner clarification, 17:58) — the feature's title stays in words, always. A stop that is
 * today's session lesson carries a gold dot before its headline.
 *
 * <p>Photography rule (owner, Dec 2026): only real photos, and only photos that say learning —
 * and, since the life direction (3 Dec 2026, 18:02), only photos with life in them (players in
 * motion, a duel, a coach teaching). This view draws no photography itself — LearnHub supplies
 * the track photo or none — and it never invents an image for a track that has none.
 *
 * <p>The view takes ready-made {@link LearnJourneyModel.Stop} values and a tap handler. It never
 * reads the store and never decides the unlock rule: LearnHub builds the stops (it owns the rule)
 * and handles the tap (open the lesson, or jump to the lesson that unlocks it).
 */
final class LearnJourneyView {

    /** Tag on a journey section, so tests and callers can find it. */
    static final String TAG_JOURNEY = "learn.journey";
    /** Tag on one index entry. */
    static final String TAG_STOP = "learn.journey-stop";
    /** Tag on the scene folio under a lesson stage. */
    static final String TAG_SCENE_FOLIO = "lesson.scene-folio";
    /** Exhibit index pins (whole-family redesign 2026-12-30):
     *  mono numeral column, serif titles, hairlines, one gold
     *  rule on the current stop. No state discs, no chevrons,
     *  no gold dot. Learn6: the current rule and scene-folio
     *  segments are cream, never accent/gold below the hero
     *  frame; folio and spoken state copy resolve EN+DE. */
    static final int NUMERAL_COL_DP = 44;
    static final int INDEX_RADIUS_DP = 0;

    private LearnJourneyView() {
    }

    /**
     * One feature in the section index. The state icon leads: a gold disc with a check (done),
     * a gold disc with a play arrow (next), or the feature's number in a hollow disc (open and
     * locked — locked reads muted, with no chevron). The headline is the lesson's own title in
     * display serif, always in words; the current feature leads at 19sp with a gold rule. The
     * muted line carries only the stored quiz score, prefixed by a review glyph when a recall
     * check is due — the state word and the unlock hint live only in the content description.
     * A stop that is today's session lesson carries a gold dot before its headline.
     */
    static LinearLayout addStop(MainActivity a, LinearLayout parent, LearnJourneyModel.Stop stop,
                                boolean isFirst, boolean isLast, Runnable onTap) {
        LearnJourneyModel.StopState state = stop.state;
        boolean done = LearnJourneyModel.isProficient(state);
        boolean current = state == LearnJourneyModel.StopState.CURRENT;
        boolean locked = state == LearnJourneyModel.StopState.LOCKED;

        LinearLayout entry = a.column(a);
        entry.setTag(TAG_STOP);
        entry.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        entry.setClickable(true);
        TrequoA11y.buttonRole(entry);
        entry.setFocusable(true);
        if (!isFirst) {
            View hairline = new View(a);
            hairline.setBackgroundColor(TrequoTheme.BORDER);
            entry.addView(hairline, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1) / 2)));
        }

        LinearLayout row = a.row(a);
        row.setGravity(Gravity.TOP);
        row.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
        // Mono numeral / state glyph in a quiet column: the
        // exhibit index number, never a filled disc.
        String glyph = LearnJourneyModel.stateGlyph(state);
        boolean showsNumber = LearnJourneyModel.showsNumber(state);
        TextView disc = a.text(showsNumber ? String.format(Locale.ROOT, "%02d", stop.number) : glyph,
                13, locked ? TrequoTheme.TEXT_MUTED
                        : current ? PremiumUi.CREAM : TrequoTheme.TEXT_SECONDARY, true);
        disc.setTypeface(TrequoType.monoMedium(a));
        disc.setGravity(Gravity.START);
        disc.setIncludeFontPadding(false);
        disc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(disc, new LinearLayout.LayoutParams(PremiumUi.dp(a, NUMERAL_COL_DP), -2));
        LinearLayout copy = a.column(a);
        copy.setPadding(0, 0, PremiumUi.dp(a, 8), 0);
        LinearLayout titleRow = a.row(a);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        if (stop.session) {
            TextView sessionDot = a.text("\u00B7", 16, PremiumUi.CREAM, true);
            sessionDot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            sessionDot.setPadding(0, 0, PremiumUi.dp(a, 6), 0);
            titleRow.addView(sessionDot, new LinearLayout.LayoutParams(-2, -2));
        }
        TextView title = a.text(stop.title, current ? 21 : 17, locked ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT, true);
        title.setTypeface(TrequoType.display(a));
        title.setLineSpacing(0, 1.05f);
        title.setPadding(0, 0, 0, PremiumUi.dp(a, 2));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        copy.addView(titleRow);
        // Muted line: score numerals and a review glyph only — no state words (the disc says it).
        StringBuilder detail = new StringBuilder();
        if (stop.reviewDue) detail.append("\u21BB  ");
        if (!stop.score.isEmpty()) detail.append(stop.score);
        if (detail.length() > 0) {
            TextView meta = a.text(detail.toString(), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            copy.addView(meta);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        entry.addView(row);

        if (current) {
            View rule = new View(a);
            rule.setBackgroundColor(PremiumUi.CREAM);
            LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(PremiumUi.dp(a, 40), PremiumUi.dp(a, 2));
            ruleParams.setMargins(PremiumUi.dp(a, NUMERAL_COL_DP), PremiumUi.dp(a, 8), 0, 0);
            entry.addView(rule, ruleParams);
        }

        String description = stop.title + ". " + stateWord(a, state)
                + (stop.score.isEmpty() ? "" : ", " + stop.score)
                + (stop.reviewDue ? ", " + a.getString(R.string.learn_journey_review_due) : "")
                + (stop.session ? ". " + a.getString(R.string.learn_journey_session_today) : "")
                + (stop.hint.isEmpty() ? "" : ". " + stop.hint)
                + ". " + a.getString(locked
                        ? R.string.learn_journey_tap_unlock
                        : R.string.learn_journey_tap_open);
        entry.setContentDescription(description);
        if (onTap != null) entry.setOnClickListener(v -> onTap.run());
        parent.addView(entry, new LinearLayout.LayoutParams(-1, -2));
        return entry;
    }

    /** Spoken stop state in the app language (Learn6); the
     *  pure English LearnJourneyModel.stateWord stays for
     *  non-UI callers/tests. */
    private static String stateWord(MainActivity a,
            LearnJourneyModel.StopState state) {
        switch (state) {
            case DONE: return a.getString(R.string.learn_journey_state_done);
            case REVIEW_DUE: return a.getString(R.string.learn_journey_state_review);
            case CURRENT: return a.getString(R.string.learn_journey_state_next);
            case OPEN: return a.getString(R.string.learn_journey_state_open);
            case LOCKED: return a.getString(R.string.learn_journey_state_locked);
            default: return "";
        }
    }

    /** Adds every feature of a track (or of a chapter's slice of it) to a section index. */
    static void addStops(MainActivity a, LinearLayout parent, List<LearnJourneyModel.Stop> stops,
                         java.util.function.Consumer<Integer> onTapIndex) {
        for (int i = 0; i < stops.size(); i++) {
            final int index = i;
            addStop(a, parent, stops.get(i), i == 0, i == stops.size() - 1,
                    onTapIndex == null ? null : () -> onTapIndex.accept(index));
        }
    }

    /**
     * Scene folio under a lesson stage: sentence-case "Scene 02 of 05" (EN+DE from
     * resources) over a segmented rule — one segment per scene, cream up to the scene
     * being read, never accent/gold below the hero frame. Position, not decoration:
     * the folio answers "where am I in this feature" at a glance. Tapping between scenes stays
     * with the scene rail above it; the folio itself does not navigate.
     */
    static LinearLayout addSceneFolio(MainActivity a, LinearLayout parent, int count, int current) {
        LinearLayout folio = a.column(a);
        folio.setTag(TAG_SCENE_FOLIO);
        folio.setPadding(0, PremiumUi.dp(a, 10), 0, PremiumUi.dp(a, 2));
        TextView label = a.text(a.getString(R.string.learn_scene_folio,
                        String.format(Locale.ROOT, "%02d", current + 1),
                        String.format(Locale.ROOT, "%02d", count)),
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        label.setContentDescription(a.getString(
                R.string.learn_scene_folio_cd, current + 1, count));
        folio.addView(label);
        LinearLayout segments = a.row(a);
        segments.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
        for (int i = 0; i < count; i++) {
            View segment = new View(a);
            segment.setBackgroundColor(i <= current ? PremiumUi.CREAM : TrequoTheme.BORDER);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, PremiumUi.dp(a, 3), 1f);
            if (i < count - 1) params.setMargins(0, 0, PremiumUi.dp(a, 4), 0);
            segments.addView(segment, params);
        }
        folio.addView(segments, new LinearLayout.LayoutParams(-1, -2));
        parent.addView(folio, new LinearLayout.LayoutParams(-1, -2));
        return folio;
    }
}
