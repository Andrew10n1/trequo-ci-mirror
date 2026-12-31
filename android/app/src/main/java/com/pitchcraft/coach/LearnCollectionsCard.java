package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.Locale;
import org.json.JSONObject;

/**
 * Learn collections card, extracted from LearnHub in the CI-1135
 * god-file debt paydown. A collection stays a view over home tracks:
 * members keep their unlock order and locked members never bypass it.
 */
final class LearnCollectionsCard {
    private final MainActivity a;

    LearnCollectionsCard(MainActivity activity) {
        this.a = activity;
    }

    /**
     * Collections card (Lane C, 12 Dec 2026): cross-track collections from the
     * curriculum asset (content/collections.json via the exporter — today one,
     * "Data & Video", 22 lessons, on PR #58). A collection is a view: members keep
     * their home tracks and unlock order, and the card says so. When the asset
     * carries no collections (main today) this renders nothing and Learn is
     * unchanged; the card lights up when PR #58's regenerated asset merges.
     * Modelled on addRevisionDueCard; sits before the search field so it stays on
     * the landing view (the search watcher does not hide it, same as revision-due).
     * Locked members do not bypass the unlock rule: tapping one names the lesson
     * to finish first instead of opening it.
     */
    void addCollectionsCard() {
        if (a.curriculum == null) return;
        java.util.List<CollectionsModel.Collection> collections =
                CollectionsModel.parse(a.curriculum.collections());
        for (CollectionsModel.Collection collection : collections) {
            // Resolve members first: a stale id (lesson missing from the asset) is
            // skipped from rows and counts alike, never a crash or a padded total.
            java.util.List<String> ids = new java.util.ArrayList<>();
            java.util.List<String> titles = new java.util.ArrayList<>();
            java.util.List<String> trackNames = new java.util.ArrayList<>();
            java.util.List<String> lockHints = new java.util.ArrayList<>();
            int proficient = 0;
            for (String id : collection.lessonIds) {
                JSONObject lesson = a.curriculum.lesson(id);
                if (lesson == null) continue;
                JSONObject track = TrackTranslations.forView(a,
                        a.curriculum.findTrackForLesson(id));
                ids.add(id);
                titles.add(LearnHubText.str(lesson, "title", id));
                trackNames.add(track == null ? "" : LearnHubText.str(track, "name", ""));
                lockHints.add(collectionLockHint(track, id));
                if (MainActivity.isProficient(a.store.getInt("mastery." + id, 0))) proficient++;
            }
            if (ids.isEmpty()) continue;
            // Exhibit plaque section (whole-family redesign
            // 2026-12-30): hairline + serif title on the room
            // ground, numbered index rows. No card, no uppercase
            // kicker, no lock emoji, no secondary-button rows.
            LinearLayout card = a.column(a);
            card.setTag("learn.collection." + collection.id);
            card.setPadding(0, PremiumUi.dp(a, 20), 0, PremiumUi.dp(a, 8));
            View hairline = new View(a);
            hairline.setBackgroundColor(TrequoWorld.LEARN.hairline());
            hairline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(hairline, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1))));
            a.body.addView(card);
            TextView header = a.text(collectionTitle(collection), 24, PremiumUi.CREAM, true);
            header.setTypeface(TrequoType.display(a));
            header.setPadding(0, PremiumUi.dp(a, 16), 0, 0);
            card.addView(header);
            TextView viewLine = a.text(a.getResources().getQuantityString(R.plurals.collections_view_line, ids.size(), ids.size()),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            viewLine.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            card.addView(viewLine);
            TextView numerals = a.text(proficient + "/" + ids.size(),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
            numerals.setTypeface(TrequoType.display(a));
            numerals.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            numerals.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(numerals);
            card.setContentDescription(a.getResources().getQuantityString(R.plurals.collections_card_desc,
                    ids.size(), collectionTitle(collection), ids.size(), proficient));
            final int shownFirst = Math.min(3, ids.size());
            final java.util.List<TextView> rows = new java.util.ArrayList<>();
            for (int i = 0; i < ids.size(); i++) {
                final String id = ids.get(i);
                final String hint = lockHints.get(i);
                boolean locked = !hint.isEmpty();
                // Title only: the finish-first hint lives in the toast and content description, so a locked row no
                // longer wraps to five lines of run-on text. A lock glyph + dimming carries the state; no ellipsis (large-text scan).
                TextView row = a.text(String.format(Locale.ROOT, "%02d  ", i + 1) + titles.get(i),
                        17, locked ? TrequoTheme.TEXT_MUTED : PremiumUi.CREAM, true);
                row.setTypeface(TrequoType.display(a));
                row.setClickable(true);
                TrequoA11y.buttonRole(row);
                row.setFocusable(true);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setOnClickListener(v -> {
                    if (locked) { a.toast(hint); return; }
                    a.openLesson(id);
                });
                if (locked) row.setAlpha(.6f);
                row.setContentDescription(locked ? hint
                        : a.getString(R.string.collections_open_desc, titles.get(i),
                                trackNames.get(i)));
                row.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
                row.setMinimumHeight(PremiumUi.dp(a, LearnHubSizing.COLLECTION_ROW_MIN_DP));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                params.setMargins(0, PremiumUi.dp(a, 8), 0, 0);
                if (i >= shownFirst) row.setVisibility(View.GONE);
                card.addView(row, params);
                rows.add(row);
            }
            if (ids.size() > shownFirst) {
                final boolean[] expanded = {false};
                TextView toggle = a.text(
                        a.getString(R.string.collections_show_more, ids.size() - shownFirst),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, true);
                toggle.setLetterSpacing(0f);
                toggle.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
                toggle.setMinimumHeight(PremiumUi.dp(a, LearnHubSizing.COLLECTION_ROW_MIN_DP));
                toggle.setClickable(true);
                TrequoA11y.buttonRole(toggle);
                toggle.setFocusable(true);
                toggle.setContentDescription(a.getResources().getQuantityString(
                        R.plurals.collections_show_all_desc, ids.size(), ids.size(), collectionTitle(collection)));
                toggle.setOnClickListener(v -> {
                    expanded[0] = !expanded[0];
                    for (int i = shownFirst; i < rows.size(); i++) {
                        rows.get(i).setVisibility(expanded[0] ? View.VISIBLE : View.GONE);
                    }
                    toggle.setText(expanded[0]
                            ? a.getString(R.string.collections_show_less)
                            : a.getString(R.string.collections_show_more, ids.size() - shownFirst));
                });
                card.addView(toggle);
            }
            if (!collection.workedMatchTitle.isEmpty()) {
                TextView worked = a.text(a.getString(R.string.collections_worked_match,
                        TrackTranslations.collectionText(a, collection.id,
                                "workedMatchTitle", collection.workedMatchTitle)),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                worked.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
                card.addView(worked);
            }
        }
    }

    /** Collection title in the view language (collections overlay),
        primary title until the overlay merges. */
    private String collectionTitle(CollectionsModel.Collection collection) {
        return TrackTranslations.collectionText(a, collection.id, "title",
                collection.title);
    }

    /** "" when the lesson is unlocked in its home track, else the finish-first hint.
     *  Same rule as addTrackLessonRow: unlocked when first, or the predecessor in
     *  the home track is proficient. Collections never bypass it. */
    private String collectionLockHint(JSONObject track, String lessonId) {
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
