package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Opt-in second language for one lesson: a small icon, and a sheet that appears only when the
 * icon is tapped. Until then it takes no layout space and shows nothing.
 *
 * <p>The sheet shows the lesson's title and claim in the other language, with the German or
 * English word for any glossary term found in them. Tapping a term shows its gloss beneath the
 * chips. Missing translations fall back to the lesson's own text. Lesson-page placement is the
 * caller's job; this class only builds the views.
 */
final class LessonLanguageControl {
    private final Context c;
    private JSONObject translations;
    private final JSONObject languageMap;
    private final JSONArray glossary;
    private final String lessonId;
    private final String primaryTitle;
    private final String primaryClaim;
    private final String primary;
    private String view;

    private TextView iconView;
    private LinearLayout sheetView;
    private TextView titleView;
    private TextView claimView;
    private TextView termView;
    /** Extra sheet fields, in order: key and the primary-language text. Added before the sheet is built. */
    private final java.util.List<String> extraKeys = new java.util.ArrayList<>();
    private final java.util.List<String> extraPrimary = new java.util.ArrayList<>();
    private final java.util.List<TextView> extraViews = new java.util.ArrayList<>();

    LessonLanguageControl(Context c, JSONObject translations, JSONObject languageMap, JSONArray glossary,
                          String lessonId, String primaryTitle, String primaryClaim) {
        this.c = c;
        this.translations = translations;
        this.languageMap = languageMap;
        this.glossary = glossary;
        this.lessonId = lessonId;
        this.primaryTitle = primaryTitle == null ? "" : primaryTitle;
        this.primaryClaim = primaryClaim == null ? "" : primaryClaim;
        this.primary = LessonTranslations.primaryLanguage(translations, languageMap, lessonId);
        this.view = primary;
    }

    /** Binds translations that were loaded off the UI thread. Safe before or after the views exist. */
    void setTranslations(JSONObject translations) {
        this.translations = translations == null ? new JSONObject() : translations;
        render();
    }

    /** Language the sheet currently shows: the primary language until the icon is tapped. */
    String view() {
        return view;
    }

    /**
     * Adds a field to the sheet, after the claim, such as "setup" or "points". Call before sheetView().
     * The text comes from translations[id][view][key], with primaryText as the fallback.
     */
    void addField(String key, String primaryText) {
        if (sheetView != null || key == null || key.trim().isEmpty()) return;
        extraKeys.add(key);
        extraPrimary.add(primaryText == null ? "" : primaryText);
    }

    /** The small icon, labelled with the other language. Its tap reveals or hides the sheet. */
    View iconView() {
        if (iconView == null) {
            iconView = TrequoUi.text(c, LessonTranslations.otherLanguage(primary), TrequoTheme.TEXT_LABEL,
                    TrequoTheme.TEXT_SECONDARY, true);
            iconView.setGravity(Gravity.CENTER);
            iconView.setMinWidth(PremiumUi.dp(c, 48));
            iconView.setMinHeight(PremiumUi.dp(c, 48));
            // Compact, not full width: a 56 x 48 dp target (the minimum touch size), left aligned.
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(PremiumUi.dp(c, 56), PremiumUi.dp(c, 48));
            iconParams.topMargin = PremiumUi.dp(c, 4);
            iconView.setLayoutParams(iconParams);
            iconView.setBackground(TrequoUi.fill(c, TrequoTheme.SURFACE, 3, TrequoTheme.BORDER, 1));
            iconView.setContentDescription("Show this lesson in " + languageName(LessonTranslations.otherLanguage(primary)));
            iconView.setClickable(true);
            TrequoA11y.buttonRole(iconView);
            iconView.setFocusable(true);
            iconView.setOnClickListener(v -> toggle());
        }
        return iconView;
    }

    /** The reveal sheet. Hidden (GONE) until the icon is tapped, so it takes no space by default. */
    View sheetView() {
        if (sheetView == null) {
            sheetView = new LinearLayout(c);
            sheetView.setOrientation(LinearLayout.VERTICAL);
            sheetView.setVisibility(View.GONE);
            titleView = TrequoUi.text(c, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
            claimView = TrequoUi.text(c, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            termView = TrequoUi.text(c, "", TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_SECONDARY, false);
            sheetView.addView(titleView);
            sheetView.addView(claimView);
            for (int i = 0; i < extraKeys.size(); i++) {
                TextView extra = TrequoUi.text(c, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                extraViews.add(extra);
                sheetView.addView(extra);
            }
            sheetView.addView(termView);
            termView.setVisibility(View.GONE);
            LinearLayout chips = new LinearLayout(c);
            chips.setOrientation(LinearLayout.VERTICAL);
            sheetView.addView(chips);
            addTermChips(chips);
            render();
        }
        return sheetView;
    }

    /** Flips between the primary text and the other language. Called by the icon. */
    void toggle() {
        String other = LessonTranslations.otherLanguage(primary);
        view = view.equals(primary) ? other : primary;
        if (sheetView == null) sheetView();
        sheetView.setVisibility(view.equals(primary) ? View.GONE : View.VISIBLE);
        if (iconView != null) {
            // The label names the language a tap switches to: "EN" while German shows, "DE" while English shows.
            iconView.setText(LessonTranslations.otherLanguage(view));
            iconView.setContentDescription(view.equals(primary)
                    ? "Show this lesson in " + languageName(other)
                    : "Hide the " + languageName(other) + " text");
        }
        render();
    }

    private void render() {
        if (titleView == null) return;
        titleView.setText(LessonTranslations.textFor(translations, lessonId, view, primary, "title", primaryTitle));
        claimView.setText(LessonTranslations.textFor(translations, lessonId, view, primary, "claim", primaryClaim));
        for (int i = 0; i < extraViews.size(); i++) {
            extraViews.get(i).setText(LessonTranslations.textFor(translations, lessonId, view, primary,
                    extraKeys.get(i), extraPrimary.get(i)));
        }
        // Only the fallback is shown to the learner. The review status stays internal (AGENTS.md).
        if (!view.equals(primary) && !LessonTranslations.hasTranslation(translations, lessonId, view, "title")) {
            termView.setText(c.getString(R.string.lint_a_lesson_not_translated, languageName(view)));
            termView.setVisibility(View.VISIBLE);
        } else {
            termView.setText("");
            termView.setVisibility(View.GONE);
        }
    }

    /** Chip columns, same rule as the glossary panel: fewer, wider chips
     *  at 320dp / XL so terms wrap whole and stay reachable. */
    static int chipColumns(int widthDp, float fontScale) {
        return LessonGlossaryPanel.chipColumns(widthDp, fontScale);
    }

    /** Chips for glossary terms that appear in this lesson's title or claim.
     *  Wrapped in weighted rows: a single horizontal row pushed later
     *  chips off-screen, unreachable by touch or TalkBack, at 320dp/XL. */
    private void addTermChips(LinearLayout chips) {
        if (glossary == null) return;
        String haystack = (primaryTitle + " " + primaryClaim).toLowerCase(java.util.Locale.ROOT);
        int cols = chipColumns(c.getResources().getConfiguration().screenWidthDp,
                c.getResources().getConfiguration().fontScale);
        LinearLayout row = null;
        int placed = 0;
        for (int i = 0; i < glossary.length(); i++) {
            JSONObject entry = glossary.optJSONObject(i);
            if (entry == null) continue;
            String en = entry.optString("en", "").trim();
            String de = entry.optString("de", "").trim();
            String word = en.isEmpty() ? de : en;
            if (word.isEmpty() || !haystack.contains(word.toLowerCase(java.util.Locale.ROOT))) continue;
            TextView chip = TrequoUi.text(c, word, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT, false);
            chip.setMinHeight(PremiumUi.dp(c, 48));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(PremiumUi.dp(c, 12), 0, PremiumUi.dp(c, 12), 0);
            chip.setBackground(TrequoUi.fill(c, TrequoTheme.SURFACE, 3, TrequoTheme.BORDER, 1));
            chip.setClickable(true);
            TrequoA11y.buttonRole(chip);
            chip.setFocusable(true);
            chip.setContentDescription("Show the translation of " + word);
            chip.setOnClickListener(v -> {
                termView.setText(LessonTranslations.termLine(entry, view));
                termView.setVisibility(View.VISIBLE);
            });
            if (placed % cols == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                chips.addView(row);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(PremiumUi.dp(c, 3), PremiumUi.dp(c, 3),
                    PremiumUi.dp(c, 3), PremiumUi.dp(c, 3));
            row.addView(chip, lp);
            placed++;
        }
    }


    private static String languageName(String lang) {
        return LessonTranslations.DE.equals(LessonTranslations.normalize(lang)) ? "German" : "English";
    }
}
