package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Collections as an editorial shelf (R8 sub-lane C, 12 Dec 2026) —
 * additive presentation for Lane C's cross-track collections; the
 * {@link CollectionsModel} parse and every unlock rule are untouched.
 *
 * <p>ANCHOR (do not overwrite R2's LearnHub wholesale): in R2's
 * {@code LearnHub} landing render, immediately after
 * {@code addRevisionDueCard();} and before the search field, insert the
 * single line {@code CollectionsShelf.add(a, this::openLesson);} and
 * delete Lane C's old {@code addCollectionsCard()} call/method if the
 * 3-way brings it in. Nothing else in LearnHub changes.
 *
 * <p>A collection is a view, never a renumbering: members keep home
 * tracks and unlock order, locked members name the lesson to finish
 * first instead of opening, stale ids are skipped from rows and counts
 * alike, and an absent collections array renders nothing.
 */
final class CollectionsShelf {

    private CollectionsShelf() {
    }

    static void add(MainActivity a, Consumer<String> openLesson) {
        if (a == null || a.curriculum == null || openLesson == null) return;
        List<CollectionsModel.Collection> collections =
                CollectionsModel.parse(a.curriculum.collections());
        for (CollectionsModel.Collection collection : collections) {
            List<String> ids = new ArrayList<>();
            List<String> titles = new ArrayList<>();
            List<String> trackNames = new ArrayList<>();
            List<String> lockHints = new ArrayList<>();
            int proficient = 0;
            for (String id : collection.lessonIds) {
                JSONObject lesson = a.curriculum.lesson(id);
                if (lesson == null) continue;
                JSONObject track = a.curriculum.findTrackForLesson(id);
                ids.add(id);
                titles.add(LearnHubText.str(lesson, "title", id));
                trackNames.add(track == null ? "" : LearnHubText.str(track, "name", ""));
                lockHints.add(lockHint(a, track, id));
                if (MainActivity.isProficient(a.store.getInt("mastery." + id, 0))) proficient++;
            }
            if (ids.isEmpty()) continue;

            LinearLayout section = new LinearLayout(a);
            section.setOrientation(LinearLayout.VERTICAL);
            section.setTag("learn.collection." + collection.id);
            section.setContentDescription(a.getResources().getQuantityString(R.plurals.collections_card_desc,
                    ids.size(), collection.title, ids.size(), proficient));
            a.body.addView(section);

            section.addView(PremiumUi.kicker(a, "COLLECTION · ACROSS YOUR TRACKS"));
            section.addView(LabStage.shelf(a, collection.title,
                    shelfSub(proficient, ids.size())));
            section.addView(PremiumUi.momentumBar(a,
                    ids.isEmpty() ? 0f : proficient / (float) ids.size(), "PROFICIENT"));
            StringBuilder viewNote = new StringBuilder(
                    a.getResources().getQuantityString(R.plurals.collections_view_line, ids.size(), ids.size()));
            if (!collection.workedMatchTitle.isEmpty()) {
                viewNote.append('\n').append(a.getString(
                        R.string.collections_worked_match, collection.workedMatchTitle));
            }
            section.addView(LabStage.drawer(a, "A VIEW, NOT A RENUMBERING",
                    viewNote.toString()));

            final int shownFirst = Math.min(5, ids.size());
            final List<View> rows = new ArrayList<>();
            for (int i = 0; i < ids.size(); i++) {
                final String id = ids.get(i);
                final String hint = lockHints.get(i);
                boolean locked = !hint.isEmpty();
                LinearLayout row = LabStage.shelf(a, titles.get(i),
                        rowSub(trackNames.get(i), locked));
                row.setMinimumHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
                row.setClickable(true);
                TrequoA11y.buttonRole(row);
                row.setFocusable(true);
                row.setContentDescription(locked ? hint
                        : a.getString(R.string.collections_open_desc,
                                titles.get(i), trackNames.get(i)));
                row.setOnClickListener(v -> {
                    if (locked) { a.toast(hint); return; }
                    openLesson.accept(id);
                });
                if (i >= shownFirst) row.setVisibility(View.GONE);
                section.addView(row);
                rows.add(row);
            }
            if (ids.size() > shownFirst) {
                final boolean[] expanded = {false};
                TextView toggle = TrequoUi.secondaryButton(a,
                        a.getString(R.string.collections_show_more, ids.size() - shownFirst),
                        () -> { });
                toggle.setMinimumHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
                toggle.setContentDescription(a.getResources().getQuantityString(
                        R.plurals.collections_show_all_desc, ids.size(), ids.size(), collection.title));
                toggle.setOnClickListener(v -> {
                    expanded[0] = !expanded[0];
                    for (int i = shownFirst; i < rows.size(); i++) {
                        rows.get(i).setVisibility(expanded[0] ? View.VISIBLE : View.GONE);
                    }
                    toggle.setText(expanded[0]
                            ? a.getString(R.string.collections_show_less)
                            : a.getString(R.string.collections_show_more,
                                    ids.size() - shownFirst));
                });
                section.addView(toggle);
            }
        }
    }

    /** Shelf standfirst: the numerals carry it, no sentence. */
    static String shelfSub(int proficient, int total) {
        return proficient + "/" + total + " PROFICIENT · " + total
                + " LESSONS · HOME TRACKS KEPT";
    }

    static String rowSub(String trackName, boolean locked) {
        String track = trackName == null ? "" : trackName.toUpperCase(Locale.ROOT);
        if (locked) return track.isEmpty() ? "LOCKED" : track + " · LOCKED";
        return track;
    }

    /** "" when unlocked in its home track, else the finish-first hint.
     *  Same rule as Lane C: first, or predecessor proficient. Never bypassed. */
    private static String lockHint(MainActivity a, JSONObject track, String lessonId) {
        if (track == null) return "";
        JSONArray items = track.optJSONArray("lessons");
        if (items == null) return "";
        for (int j = 0; j < items.length(); j++) {
            JSONObject item = items.optJSONObject(j);
            if (item == null || !lessonId.equals(item.optString("id"))) continue;
            String blockId = LessonGate.blocker(item, j == 0 ? null : items.optJSONObject(j - 1),
                    id -> a.store.getInt("mastery." + id, 0));
            if (blockId == null) return "";
            return a.getString(R.string.collections_locked_hint, LessonGate.nameOf(a, track, blockId));
        }
        return "";
    }

}
