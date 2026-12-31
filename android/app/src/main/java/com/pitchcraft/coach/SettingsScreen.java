package com.pitchcraft.coach;

import android.app.Dialog;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Settings (Lane F rebuild, 3 Dec 2026): the one quiet place for administration.
 * Dark mode only, so there is no theme toggle. Choosing a swatch saves it and calls
 * onChanged so the host re-renders with the new accent at once.
 *
 * <p>Demotion, not deletion: Profile's "More" list no longer carries Cloud Sync or Settings
 * as loud siblings of learning destinations. Everything administrative lives here and only
 * here — appearance, local backup (export / import / undo), and the single quiet row that
 * opens Cloud Sync. Nothing on this screen is a learning destination. The one deliberate
 * deletion here is erase-all (Your data page, own card, two-step confirmation — see
 * EraseAllData); import replaces local data only after the picker, and undo puts it back.
 *
 * <p>Magazine identity (owner direction, 3 Dec 2026): this screen is a quiet column page of
 * the issue — glass cards over ink, cream type, one gold rule. Gold is the restrained
 * editorial accent here, as everywhere in the magazine.
 * Implemented, not verified on a device.
 */
final class SettingsScreen {
    private SettingsScreen() {
    }

    // Settings22 whole-family redesign 2026-12-31: index and all
    // seven section pages are one exhibit room each (framed
    // duotone artwork grown, void shrunk, plate, huge serif,
    // gold once per page), numbered plaque index under the index
    // room, wall-label body type below every room. Deterministic
    // longest-word type fit (SettingsExhibit) ends the train74
    // DE mid-word breaks Erscheinung/sbild, Benachrichti/gungen,
    // Einstellun/gen at 320-DE/XL. No pills, cards or gradients;
    // routes, handlers, tags, storage keys and TalkBack labels
    // unchanged. Frames judged same train it lands.

    /** EN/DE copy for the section pages (SettingsCopy owns the
     *  index + language tables). German is the Settings choice,
     *  never the device locale. CHECKED_PERSONAL_USE, du-form. */
    private static String t(boolean german, String en, String de) {
        return german ? de : en;
    }


    /** Pages of the Settings area (design system, 16 Dec 2026): an index, then one page per topic. */
    static final String[][] SECTIONS = {
            {"appearance", "Appearance", "Accent, text size, motion"},
            {"language", "Language", "English default, Deutsch optional"},
            {"notifications", "Notifications", "Reminders and daily briefing"},
            {"learning", "Learning feel", "Haptics and quiet mode"},
            {"coach", "Coach K", "What is shared, connection"},
            {"data", "Your data", "Backup, restore, Cloud Sync, erase"},
            {"about", "About and privacy", "Version, credits, what leaves device"}};

    static boolean isSection(String key) {
        for (String[] s : SECTIONS) if (s[0].equals(key)) return true;
        return false;
    }

    /** The index page. */
    static void render(android.app.Activity c, LinearLayout body, KeyValueStore store, Runnable onBack, Runnable onChanged) {
        render(c, body, store, onBack, onChanged, "");
    }

    /** One Settings page: {@code section} is a key from {@link #SECTIONS}, or empty for the index. */
    static void render(android.app.Activity c, LinearLayout body, KeyValueStore store, Runnable onBack,
                       Runnable onChanged, String section) {
        MainActivity main = c instanceof MainActivity ? (MainActivity) c : null;
        body.removeAllViews();
        boolean index = !isSection(section);
        // One language source: the Settings choice (English default),
        // never the device locale. See AppLanguage.
        boolean german = AppLanguage.german(c);
        // Back is a quiet text link (secondaryButton's own grammar); the
        // full-width match() params turned it into an old menu pill.
        TextView back = settingsAction(c, SettingsCopy.copy(german,
                index ? SettingsCopy.C_BACK_PROFILE : SettingsCopy.C_BACK_SETTINGS), onBack);
        back.setBackground(null);
        body.addView(back);
        // No overline on any Settings page (settings22): it
        // repeated back + plate + title and spent the <=25
        // above-fold word budget on chrome. EN+DE same cut.
        String titleText = SettingsCopy.copy(german, SettingsCopy.C_TITLE);
        for (int j = 0; j < SECTIONS.length; j++) {
            if (SECTIONS[j][0].equals(section)) {
                titleText = SettingsCopy.copy(german, SettingsCopy.sectionNameIndex(j));
            }
        }
        // Huge serif exhibit headline, complete whole at
        // 411/320/XL/320-DE: sized deterministically from the
        // longest word + real width + fontScale, autosize OFF.
        // Autosize alone still split Einstellungen /
        // Benachrichtigungen / Erscheinungsbild mid-word in the
        // train74 320-DE frames; the fit cannot.
        int widthDp = c.getResources().getConfiguration().screenWidthDp;
        float fontScale = c.getResources().getConfiguration().fontScale;
        int headlineSp = SettingsExhibit.headlineSp(titleText, widthDp,
                fontScale, index ? 56 : 44);
        TextView title = TrequoA11y.heading(TrequoUi.text(c, titleText, headlineSp, TrequoTheme.TEXT, true));
        ExhibitRoom.exhibitHeadline(title, index ? 56 : 44);
        title.setAutoSizeTextTypeWithDefaults(
                android.widget.TextView.AUTO_SIZE_TEXT_TYPE_NONE);
        title.setTextSize(headlineSp);
        title.setMaxLines(2);
        title.setLineSpacing(0, 1.02f);
        if (index) {
            // Exhibit header: framed stadium artwork in a dark
            // spatial gallery (columns, ceiling light, shadow,
            // floor reflection, rope barrier), huge serif
            // low-left, tiny exhibit label in the right wall,
            // scroll cue low-right. Quiet hairline rows below;
            // no boxed alerts, no gold slab.
            body.setClipToPadding(false);
            android.widget.FrameLayout band = new android.widget.FrameLayout(c);
            band.setTag("settings-exhibit");
            int frameTopPx = PremiumUi.dp(c, 28);
            // One room, not a strip over a list: the band fills
            // the first viewport and the plaque index starts
            // below it. XL letterboxes frame+room as type grows
            // so the rope never crosses plate/title.
            int frameHeightDp = SettingsExhibit.frameHeightDp(fontScale);
            MockUi.Photo reflection = MockUi.photo(c, "nightstadium",
                    TrequoWorld.PROFILE)
                    .focus(0.5f, 0.45f).grade(SettingsExhibit.ART_DESAT, PremiumUi.withAlpha(TrequoWorld.PROFILE.bg, 0.22f)).lift(1.03f)
                    .scrim(new int[]{MockUi.alpha(TrequoWorld.PROFILE.bg, 0.97f),
                            MockUi.alpha(TrequoWorld.PROFILE.bg, 0.30f)},
                            new float[]{0f, 1f});
            MockUi.Photo img = MockUi.photo(c, "nightstadium",
                    TrequoWorld.PROFILE)
                    .focus(0.5f, 0.45f).grade(SettingsExhibit.ART_DESAT,
                            PremiumUi.withAlpha(TrequoWorld.PROFILE.bg, 0.22f))
                    .lift(1.03f)
                    .scrim(new int[]{
                            MockUi.alpha(TrequoWorld.PROFILE.bg, 0.16f),
                            MockUi.alpha(TrequoWorld.PROFILE.bg, 0f),
                            MockUi.alpha(TrequoWorld.PROFILE.bg, 0.26f)},
                            new float[]{0f, 0.4f, 1f});
            ExhibitPainter.mountExhibitBand(band, c, TrequoWorld.PROFILE.bg,
                    TrequoWorld.PROFILE.fg, frameTopPx, frameHeightDp, img, reflection);
            LinearLayout titleBox = new LinearLayout(c);
            titleBox.setOrientation(LinearLayout.VERTICAL);
            titleBox.setPadding(PremiumUi.dp(c, 24), 0,
                    PremiumUi.dp(c, 24), PremiumUi.dp(c, 18));
            titleBox.addView(title);
            band.addView(titleBox, MockUi.fl(-1, -2,
                    Gravity.BOTTOM | Gravity.START));
            // Plate above the title, never bottom-right: there it
            // collided with the full-width headline and the cue
            // (re-judge 980700fa). No scroll cue in this band.
            TextView exhibit = MockUi.mono(c,
                    german ? "Exponat 03" : "Exhibit 03", 12,
                    MockUi.alpha(TrequoWorld.PROFILE.fg, 0.66f));
            exhibit.setLetterSpacing(0f);
            exhibit.setEllipsize(null);
            exhibit.setSingleLine(true);
            exhibit.setPadding(0, 0, 0, PremiumUi.dp(c, 6));
            titleBox.addView(exhibit, 0);
            // Gold exactly once on the index: this short rule
            // under the plate. Frame, rope, plaque arrows and
            // numerals stay lavender/muted; no gold slab, no CTA.
            View goldRule = new View(c);
            goldRule.setTag("settings-gold-rule");
            goldRule.setBackgroundColor(PremiumUi.MARK_GOLD);
            goldRule.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams goldLp = new LinearLayout.LayoutParams(
                    PremiumUi.dp(c, 40), Math.max(1, PremiumUi.dp(c, 2)));
            goldLp.bottomMargin = PremiumUi.dp(c, 14);
            titleBox.addView(goldRule, 1, goldLp);
            LinearLayout.LayoutParams bandLp = new LinearLayout.LayoutParams(
                    -1, PremiumUi.dp(c, SettingsExhibit.roomHeightDp(fontScale)));
            bandLp.setMargins(-body.getPaddingLeft(), 0,
                    -body.getPaddingRight(), PremiumUi.dp(c, 8));
            body.addView(band, bandLp);
            // No learning CTA here: Settings is administration,
            // the plaque index below is the one next step.
            renderIndex(c, body, onChanged, german);
            // Dock reserve: last row scrolls whole above the dock.
            View clearance = new View(c);
            clearance.setTag("settings-dock-clearance");
            clearance.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            body.addView(clearance, new LinearLayout.LayoutParams(-1,
                    PremiumUi.dp(c, 28)));
            return;
        }
        sectionHeader(c, body, title, section, german);
        switch (section) {
            case "appearance": appearance(c, body, store, main, onChanged, german); break;
            case "language": language(c, body, german); break;
            case "notifications": notifications(c, body, store, main, onChanged, german); break;
            case "learning": learning(c, body, store, main, onChanged, german); break;
            case "coach": coach(c, body, store, main, onChanged, german); break;
            case "data": data(c, body, store, main, onChanged, german); break;
            default: about(c, body, store, main, onChanged, german); break;
        }
        // Dock reserve on every section page, same as the index:
        // the last plaque row scrolls whole above the dock.
        View clearance = new View(c);
        clearance.setTag("settings-dock-clearance");
        clearance.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        body.addView(clearance, new LinearLayout.LayoutParams(-1,
                PremiumUi.dp(c, 28)));
    }

    /** Section-page exhibit header: same gallery room as the
     *  index (framed duotone artwork, plate, huge serif low-left).
     *  The room fills the first viewport (settings22: 460dp,
     *  painting 232dp) so the page opens as an exhibit, not a
     *  form; wall-label controls start below it. No gold here:
     *  each section spends its one gold on its selected/primary
     *  mark, or not at all. */
    private static void sectionHeader(android.app.Activity c, LinearLayout body,
                                      TextView title, String section, boolean german) {
        body.setClipToPadding(false);
        android.widget.FrameLayout band = new android.widget.FrameLayout(c);
        band.setTag("settings-section-exhibit");
        float fontScale = c.getResources().getConfiguration().fontScale;
        MockUi.Photo reflection = MockUi.photo(c, "nightstadium", TrequoWorld.PROFILE)
                .focus(0.5f, 0.45f).grade(SettingsExhibit.ART_DESAT,
                        PremiumUi.withAlpha(TrequoWorld.PROFILE.bg, 0.22f))
                .lift(1.03f)
                .scrim(new int[]{MockUi.alpha(TrequoWorld.PROFILE.bg, 0.97f),
                        MockUi.alpha(TrequoWorld.PROFILE.bg, 0.30f)},
                        new float[]{0f, 1f});
        MockUi.Photo img = MockUi.photo(c, "nightstadium", TrequoWorld.PROFILE)
                .focus(0.5f, 0.45f).grade(SettingsExhibit.ART_DESAT,
                        PremiumUi.withAlpha(TrequoWorld.PROFILE.bg, 0.22f))
                .lift(1.03f)
                .scrim(new int[]{MockUi.alpha(TrequoWorld.PROFILE.bg, 0.16f),
                        MockUi.alpha(TrequoWorld.PROFILE.bg, 0f),
                        MockUi.alpha(TrequoWorld.PROFILE.bg, 0.26f)},
                        new float[]{0f, 0.4f, 1f});
        ExhibitPainter.mountExhibitBand(band, c, TrequoWorld.PROFILE.bg,
                TrequoWorld.PROFILE.fg, PremiumUi.dp(c, 16),
                SettingsExhibit.sectionFrameHeightDp(fontScale), img, reflection);
        LinearLayout titleBox = new LinearLayout(c);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(PremiumUi.dp(c, 24), 0,
                PremiumUi.dp(c, 24), PremiumUi.dp(c, 16));
        int order = 0;
        for (int j = 0; j < SECTIONS.length; j++) {
            if (SECTIONS[j][0].equals(section)) order = j + 1;
        }
        TextView plate = MockUi.mono(c,
                (german ? "Exponat 03 \u00b7 " : "Exhibit 03 \u00b7 ")
                        + (order < 10 ? "0" : "") + order,
                12, MockUi.alpha(TrequoWorld.PROFILE.fg, 0.66f));
        plate.setLetterSpacing(0f);
        plate.setEllipsize(null);
        plate.setSingleLine(true);
        plate.setPadding(0, 0, 0, PremiumUi.dp(c, 6));
        titleBox.addView(plate);
        titleBox.addView(title);
        band.addView(titleBox, MockUi.fl(-1, -2, Gravity.BOTTOM | Gravity.START));
        LinearLayout.LayoutParams bandLp = new LinearLayout.LayoutParams(
                -1, PremiumUi.dp(c, SettingsExhibit.sectionRoomHeightDp(fontScale)));
        bandLp.setMargins(-body.getPaddingLeft(), 0,
                -body.getPaddingRight(), PremiumUi.dp(c, 8));
        body.addView(band, bandLp);
    }

    private static void renderIndex(android.app.Activity c, LinearLayout body, Runnable onChanged,
                                    boolean german) {
        // Numbered plaque index under the room (CoachK/Profile
        // grammar): mono numeral, serif name, quiet arrow, hairline.
        // No glyph discs, no chevrons, no cards. Sub stays spoken
        // only so the first viewport holds the word budget.
        float den = c.getResources().getDisplayMetrics().density;
        for (int j = 0; j < SECTIONS.length; j++) {
            String[] s = SECTIONS[j];
            if (j > 0) {
                View hairline = new View(c);
                hairline.setBackgroundColor(TrequoTheme.BORDER);
                body.addView(hairline, new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(den))));
            }
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setClickable(true);
            TrequoA11y.buttonRole(row);
            row.setFocusable(true);
            row.setMinimumHeight(Math.round(SettingsExhibit.PLAQUE_ROW_DP * den));
            int padV = Math.round(14 * den);
            row.setPadding(0, padV, 0, padV);
            TextView numeral = MockUi.mono(c,
                    (j + 1 < 10 ? "0" : "") + (j + 1), 13,
                    TrequoTheme.TEXT_MUTED);
            numeral.setLetterSpacing(0f);
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    Math.round(40 * den), -2);
            row.addView(numeral, nlp);
            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(LinearLayout.VERTICAL);
            String sectionName = SettingsCopy.copy(german, SettingsCopy.sectionNameIndex(j));
            String sectionSub = SettingsCopy.copy(german, SettingsCopy.sectionNameIndex(j) + 1);
            // Name fitted whole (settings22): 21sp unfitted split
            // Erscheinungsbild / Benachrichtigungen mid-word at
            // 320-DE/XL in train74 frames.
            int nameSp = SettingsExhibit.plaqueNameSp(sectionName,
                    c.getResources().getConfiguration().screenWidthDp,
                    c.getResources().getConfiguration().fontScale);
            TextView name = TrequoUi.text(c, sectionName, nameSp, TrequoTheme.TEXT, true);
            name.setTypeface(TrequoType.headlineUpright(c));
            name.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            name.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
            name.setMaxLines(2);
            texts.addView(name);
            // Sub behind the tap (section-T above-fold <=25 words;
            // index counted ~45 with subs). TalkBack keeps name+sub
            // via the row content description below.
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView chevron = TrequoUi.text(c, "\u2192", 18, TrequoTheme.TEXT_MUTED, false);
            chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            // XL: subtitle text ran into the chevron; the affordance
            // keeps its own gutter at every font scale.
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.leftMargin = Math.round(12 * den);
            row.addView(chevron, clp);
            row.setContentDescription(sectionName + ". " + sectionSub);
            final String key = s[0];
            row.setOnClickListener(v -> {
                if (c instanceof MainActivity) {
                    ((MainActivity) c).settingsSection = key;
                    ((MainActivity) c).showPage("settings");
                }
            });
            body.addView(row, match(c, 0, 0, 0, 0));
        }
    }

    /**
     * Language page: English by default, Deutsch by choice (owner
     * decision 27 Dec 2026). Saving recreates the activity so every
     * surface re-reads AppLanguage at once; the device locale never
     * decides. Lesson bodies keep their own language where no
     * translation exists yet, and the note says so plainly.
     */
    private static void language(android.app.Activity c, LinearLayout body, boolean german) {
        LinearLayout card = settingsSection(c);
        card.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c,
                SettingsCopy.copy(german, SettingsCopy.C_LANGUAGE_KICKER))));
        card.addView(TrequoUi.text(c, SettingsCopy.copy(german, SettingsCopy.C_LANGUAGE_INTRO),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 1, 0, 3));
        card.addView(languageOption(c, german, AppLanguage.EN,
                SettingsCopy.C_ENGLISH_NAME, SettingsCopy.C_ENGLISH_SUB));
        card.addView(languageOption(c, german, AppLanguage.DE,
                SettingsCopy.C_GERMAN_NAME, SettingsCopy.C_GERMAN_SUB));
        card.addView(TrequoUi.text(c, SettingsCopy.copy(german, SettingsCopy.C_LANGUAGE_NOTE),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 3, 0, 0));
        body.addView(card, match(c, 0, 0, 0, 3));
    }

    private static LinearLayout languageOption(android.app.Activity c, boolean german,
                                               String language, int nameIndex, int subIndex) {
        boolean selected = AppLanguage.current(c).equals(language);
        float den = c.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setMinimumHeight(Math.round(64 * den));
        int padV = Math.round(12 * den);
        row.setPadding(0, padV, 0, padV);
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = TrequoUi.text(c, SettingsCopy.copy(german, nameIndex),
                17, TrequoTheme.TEXT, true);
        name.setTypeface(TrequoType.sansSemibold(c));
        texts.addView(name);
        texts.addView(TrequoUi.text(c, SettingsCopy.copy(german, subIndex),
                15, TrequoTheme.TEXT_MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView mark = TrequoUi.text(c, selected ? "\u2713" : "", 20, PremiumUi.MARK_GOLD, true);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(mark);
        row.setContentDescription(SettingsCopy.copy(german, nameIndex) + ". "
                + SettingsCopy.copy(german, subIndex)
                + (selected ? ". " + SettingsCopy.copy(german, SettingsCopy.C_SELECTED) : ""));
        row.setOnClickListener(v -> {
            if (!selected) {
                AppLanguage.set(c, language);
                c.recreate();
            }
        });
        return row;
    }

    private static void appearance(android.app.Activity c, LinearLayout body, KeyValueStore store, MainActivity main, Runnable onChanged, boolean german) {
        LinearLayout card = settingsSection(c);
        card.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Accent", "Akzent"))));
        card.addView(TrequoUi.text(c, c.getString(R.string.settings_accent_worlds) + " "
                + t(german, "Pitch, team, arrow and status colours never change.",
                        "Spielfeld-, Team-, Pfeil- und Statusfarben ändern sich nie."),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 1, 0, 3));

        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        AccentPalette selected = TrequoTheme.palette();
        int cols = swatchColumns(c.getResources().getConfiguration().screenWidthDp,
                c.getResources().getConfiguration().fontScale);
        LinearLayout row = null;
        for (int i = 0; i < AccentPalette.ALL.length; i++) {
            if (i % cols == 0) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row, match(c, 0, 0, 0, 2));
            }
            AccentPalette p = AccentPalette.ALL[i];
            row.addView(swatch(c, p, p == selected, store, onChanged),
                    new LinearLayout.LayoutParams(0, -2, 1));
        }
        // Last row keeps the column width (10/10 polish, 4 Dec 2026): the short
        // row gets silent spacers instead of stretched cells.
        int remainder = AccentPalette.ALL.length % cols;
        if (remainder != 0 && row != null) {
            for (int k = remainder; k < cols; k++) {
                row.addView(new View(c), new LinearLayout.LayoutParams(0, -2, 1));
            }
        }
        card.addView(grid);

        // No preview row (10/10 polish, 4 Dec 2026): it held two dead buttons, one a second cream
        // pill that duplicated this screen's one primary action (Export backup). The sentence above
        // already says which colours never change.

        card.addView(settingsAction(c, t(german, "Reset to default (", "Auf Standard zurücksetzen (") + AccentPalette.ALL[0].name + ")", () -> {
            TrequoTheme.resetAccent(store);
            onChanged.run();
        }), match(c, 0, 3, 0, 0));
        body.addView(card, match(c, 0, 0, 0, 3));

        // notification permission first, and the switch stays off if it is declined.
        // Accessibility discoverability (lane 10, 12 Dec 2026): reduced motion and
        // text size are system settings — Trequo honours both (animator scale 0,
        // fontScale) but never said so. This card states the current values and
        // deep-links to the system screens that own them; no duplicate in-app
        // toggles that could disagree with the system.
        LinearLayout a11y = settingsSection(c);
        a11y.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, c.getString(R.string.a11y_settings_title))));
        boolean reduced = TrequoTheme.reduceMotion(c);
        int textPercent = Math.round(c.getResources().getConfiguration().fontScale * 100f);
        a11y.addView(TrequoUi.text(c, c.getString(reduced
                        ? R.string.a11y_reduced_motion_on : R.string.a11y_reduced_motion_off)
                        + " " + c.getString(R.string.a11y_text_size_current, textPercent),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 1, 0, 3));
        a11y.addView(settingsAction(c, c.getString(R.string.a11y_open_accessibility), () ->
                openSystemSettings(c, android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)), match(c, 0, 0, 0, 2));
        a11y.addView(settingsAction(c, c.getString(R.string.a11y_open_display), () ->
                openSystemSettings(c, android.provider.Settings.ACTION_DISPLAY_SETTINGS)));
        body.addView(a11y, match(c, 0, 0, 0, 3));
    }

    private static void notifications(android.app.Activity c, LinearLayout body, KeyValueStore store, MainActivity main, Runnable onChanged, boolean german) {
        // Revision reminders (audit item 2, 10 Dec 2026): opt-in, off by default. When on, one
        // local notification is scheduled when a lesson recall check comes due. Nothing leaves
        // the device; the reminder is scheduled on the device only. Android 13+ asks for the
        // notification permission first, and the switch stays off if it is declined.
        // Accessibility discoverability (lane 10, 12 Dec 2026): reduced motion and
        // text size are system settings — Trequo honours both (animator scale 0,
        // fontScale) but never said so. This card states the current values and
        // deep-links to the system screens that own them; no duplicate in-app
        // toggles that could disagree with the system.
        LinearLayout reminders = settingsSection(c);
        reminders.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Revision reminders", "Wiederholungs-Erinnerungen"))));
        reminders.addView(TrequoUi.text(c, t(german, "Off by default. When on, Trequo sends one local notification "
                + "when a lesson recall check comes due, so a due lesson is not missed. No account, no server.",
                "Standardmäßig aus. Eingeschaltet sendet Trequo eine lokale Benachrichtigung, "
                + "wenn eine Wiederholung fällig wird. Kein Konto, kein Server."),
                15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        boolean remindersOn = ReviewReminders.isEnabled(store);
        reminders.addView(settingsAction(c,
                remindersOn ? t(german, "Reminders on — turn off", "Erinnerungen an — ausschalten") : t(german, "Turn on reminders", "Erinnerungen einschalten"), () -> {
                    if (ReviewReminders.isEnabled(store)) {
                        ReviewReminders.disable(c, store);
                    } else {
                        ReviewReminders.requestEnable(c, store,
                                main == null ? java.util.Collections.<String>emptyList() : main.lessonIds());
                    }
                    onChanged.run();
                }), match(c, 0, 0, 0, 0));
        if (remindersOn) {
            reminders.addView(settingsAction(c,
                    t(german, "Reminder hour: ", "Erinnerungsstunde: ") + hourLabel(ReviewReminders.reminderHour(store)) + t(german, " — change", " — ändern"),
                    () -> pickHour(c, t(german, "Reminder hour", "Erinnerungsstunde"), ReviewReminders.reminderHour(store), hour -> {
                        ReviewReminders.setReminderHour(c, store, hour);
                        onChanged.run();
                    })), match(c, 0, 2, 0, 0));
        }
        boolean briefingOn = ReviewReminders.isBriefingEnabled(store);
        reminders.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Daily briefing", "Tagesbriefing"))),
                match(c, 0, 3, 0, 0));
        reminders.addView(TrequoUi.text(c, t(german, "A separate opt-in: today's session, due recall "
                + "checks and one mission. Nothing waiting, nothing sent. On a day the briefing "
                + "already lists due lessons, it replaces that day's reminder.",
                "Getrennt wählbar: die heutige Einheit, fällige Wiederholungen "
                + "und eine Mission. Wartet nichts, wird nichts gesendet. Listet das Briefing "
                + "fällige Lektionen, ersetzt es die Erinnerung dieses Tages."),
                15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        reminders.addView(settingsAction(c,
                briefingOn ? t(german, "Briefing on — turn off", "Briefing an — ausschalten") : t(german, "Turn on daily briefing", "Tagesbriefing einschalten"), () -> {
                    if (ReviewReminders.isBriefingEnabled(store)) {
                        ReviewReminders.disableBriefing(c, store);
                    } else {
                        ReviewReminders.requestEnableBriefing(c, store);
                    }
                    onChanged.run();
                }), match(c, 0, 0, 0, 0));
        if (briefingOn) {
            reminders.addView(settingsAction(c,
                    t(german, "Briefing hour: ", "Briefingstunde: ") + hourLabel(ReviewReminders.briefingHour(store)) + t(german, " — change", " — ändern"),
                    () -> pickHour(c, t(german, "Briefing hour", "Briefingstunde"), ReviewReminders.briefingHour(store), hour -> {
                        ReviewReminders.setBriefingHour(c, store, hour);
                        onChanged.run();
                    })), match(c, 0, 2, 0, 0));
        }
        if (remindersOn || briefingOn) {
            reminders.addView(settingsAction(c,
                    t(german, "Quiet hours: ", "Ruhezeiten: ") + hourLabel(ReviewReminders.quietStartHour(store)) + "–"
                            + hourLabel(ReviewReminders.quietEndHour(store)) + t(german, " — change", " — ändern"),
                    () -> pickHour(c, t(german, "Quiet from", "Ruhe ab"), ReviewReminders.quietStartHour(store), start ->
                            pickHour(c, t(german, "Quiet until", "Ruhe bis"), ReviewReminders.quietEndHour(store), end -> {
                                ReviewReminders.setQuietHours(c, store, start, end);
                                onChanged.run();
                            }))), match(c, 0, 2, 0, 0));
            reminders.addView(TrequoUi.text(c, t(german, "Delivery is around the picked hour, not to the "
                    + "minute. At most one reminder and one briefing a day; snoozing to the "
                    + "evening is yours to ask for.",
                    "Zugestellt wird um die gewählte Stunde, nicht auf die "
                    + "Minute. Höchstens eine Erinnerung und ein Briefing pro Tag."),
                    15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 2, 0, 0));
        }
        body.addView(reminders, match(c, 0, 0, 0, 3));
    }

    private static void data(android.app.Activity c, LinearLayout body, KeyValueStore store, MainActivity main, Runnable onChanged, boolean german) {
        LinearLayout data = settingsSection(c);
        data.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Backup and restore", "Sicherung und Wiederherstellung"))));
        data.addView(TrequoUi.text(c, t(german, "Export writes one JSON file you choose the location for: match events, plans, "
                + "reflections, lesson progress, settings, drafts, Jugend D data and player/IDP data. "
                + "Keep the file private. Secrets, the sync token and match-search API keys are left out. "
                + "Importing a complete backup replaces that data on this device; an older backup without "
                + "Jugend D/player data keeps the Jugend D/player data already here. Imported tracking-clip "
                + "files are not in the backup.",
                "Der Export schreibt eine JSON-Datei an einen Ort deiner Wahl: Spielereignisse, Pläne, "
                + "Reflexionen, Lernfortschritt, Einstellungen, Entwürfe, Jugend-D-Daten und Spieler-/IDP-Daten. "
                + "Halte die Datei privat. Geheimnisse, Sync-Token und API-Schlüssel bleiben draußen. "
                + "Der Import einer vollständigen Sicherung ersetzt diese Daten auf diesem Gerät; eine ältere "
                + "Sicherung ohne Jugend-D-/Spielerdaten lässt die vorhandenen Jugend-D-/Spielerdaten bestehen. "
                + "Importierte Tracking-Clip-Dateien sind nicht in der Sicherung."), 15, TrequoTheme.TEXT, false),
                match(c, 0, 1, 0, 3));
        LinearLayout backup = new LinearLayout(c);
        // Plaque rows, no gold slab: export carries this page's
        // one gold in its label; import stays quiet lavender.
        backup.setOrientation(LinearLayout.VERTICAL);
        TextView export = settingsAction(c,
                t(german, "Export backup \u2192", "Sicherung exportieren \u2192"),
                () -> BackupActions.export(c));
        export.setTextColor(PremiumUi.MARK_GOLD);
        export.setTag("settings-export");
        backup.addView(export, match(c, 0, 0, 0, 1));
        backup.addView(settingsAction(c, t(german, "Import backup", "Sicherung importieren"), () -> BackupActions.importFrom(c)), match(c, 0, 0, 0, 0));
        data.addView(backup);
        // Signature, backup entry (10/10 polish, 4 Dec 2026): the file the picker will suggest,
        // named here so the export is never a surprise. Same date and name BackupActions builds.
        String stamp = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        data.addView(TrequoUi.text(c, t(german, "File: trequo-backup-", "Datei: trequo-backup-") + stamp + ".json", 13, TrequoTheme.TEXT_MUTED, false),
                match(c, 0, 2, 0, 0));
        // Backup health card + guided first reading (12 Dec 2026): last
        // export time/size, restore-test result, plain status + next step.
        // The guide fades to one line once a backup or sync exists.
        if (main != null) {
            for (String line : BackupHealth.guideLines(main.store)) {
                data.addView(TrequoUi.text(c, line, 15, TrequoTheme.TEXT_MUTED, false),
                        match(c, 0, 2, 0, 0));
            }
            long currentBytes = 0;
            try { currentBytes = main.store.snapshot().toString(2).getBytes("UTF-8").length; }
            catch (Exception unreadable) { currentBytes = -1; }
            for (String line : BackupHealth.healthLines(main.store,
                    System.currentTimeMillis(), currentBytes)) {
                data.addView(TrequoUi.text(c, line, 15, TrequoTheme.TEXT, false),
                        match(c, 0, 2, 0, 0));
            }
            data.addView(settingsAction(c, t(german, "Run restore test (applies nothing)", "Wiederherstellungs-Test (wendet nichts an)"), () -> {
                main.lastBackupMessage = BackupHealth.runHealthCheck(main.store);
                onChanged.run();
            }), match(c, 0, 2, 0, 0));
        }
        if (main != null && main.lastBackupMessage != null) {
            data.addView(TrequoUi.text(c, main.lastBackupMessage, 15, TrequoTheme.TEXT_MUTED, false),
                    match(c, 0, 2, 0, 0));
        }
        if (main != null && BackupActions.canUndo(main.store)) {
            data.addView(settingsAction(c,
                    t(german, "Undo last ", "Letzte rückgängig: ") + BackupActions.undoSource(main.store), main::undoLastImport),
                    match(c, 0, 2, 0, 0));
        }
        // The one quiet Cloud Sync row: the cloud page used to sit in Profile's "More" list next
        // to learning destinations. It lives here now, under backup, where administration belongs.
        // Portfolio data stays out of the general backup either way (portfolio.v1 exclusion).
        data.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Cloud sync", "Cloud-Sync"))), match(c, 0, 3, 0, 1));
        data.addView(TrequoUi.text(c, t(german, "Back up to a sync service you control. Endpoint and token stay on this device.", "Sichere auf einen Sync-Dienst unter deiner Kontrolle. Endpunkt und Token bleiben auf diesem Gerät."),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 0, 0, 2));
        if (main != null) {
            data.addView(settingsAction(c, t(german, "Open Cloud Sync \u2192", "Cloud-Sync öffnen \u2192"), () -> main.showPage("sync")),
                    match(c, 0, 0, 0, 0));
        }
        body.addView(data, match(c, 0, 0, 0, 3));

        // Diagnostics (audit item 7, 10 Dec 2026): opt-in, local-only crash/stall log. Off by
        // default; the toggle below is the only switch, and the log is read here, never uploaded.
        LinearLayout diagnostics = settingsSection(c);
        diagnostics.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Diagnostics (opt-in)", "Diagnose (optional)"))));
        diagnostics.addView(TrequoUi.text(c, t(german, "Off by default. When on, the app keeps a short log on this device only: "
                + "crashes and times the main thread stops responding, so a problem can be seen and described "
                + "instead of guessed. The log never leaves this device, is never uploaded, and is excluded "
                + "from backups and device transfer. It records error names and code locations only — never "
                + "your notes, answers or player data.",
                "Standardmäßig aus. Eingeschaltet führt die App ein kurzes Protokoll nur auf diesem Gerät: "
                + "Abstürze und Momente, in denen der Haupt-Thread nicht antwortet. Das Protokoll verlässt "
                + "das Gerät nie, wird nie hochgeladen und ist von Sicherungen ausgeschlossen. Es speichert "
                + "nur Fehlernamen und Code-Stellen — nie deine Notizen, Antworten oder Spielerdaten."), 15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        boolean diagnosticsOn = DiagnosticsLog.isOptedIn(store);
        diagnostics.addView(settingsAction(c, diagnosticsOn ? t(german, "Turn off diagnostics", "Diagnose ausschalten") : t(german, "Turn on diagnostics", "Diagnose einschalten"), () -> {
            DiagnosticsLog.setOptIn(c, store, !diagnosticsOn);
            onChanged.run();
        }), match(c, 0, 0, 0, 2));
        int diagnosticCount = DiagnosticsLog.count(c);
        diagnostics.addView(TrequoUi.text(c, diagnosticsOn
                        ? (diagnosticCount == 0 ? t(german, "Diagnostics on. No entries yet.", "Diagnose an. Noch keine Einträge.")
                        : t(german, "Diagnostics on. ", "Diagnose an. ") + diagnosticCount
                                + t(german, diagnosticCount == 1 ? " entry" : " entries",
                                        diagnosticCount == 1 ? " Eintrag" : " Einträge")
                                + t(german, " stored.", " gespeichert."))
                        : t(german, "Diagnostics off.", "Diagnose aus."),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 2, 0, 0));
        for (String line : DiagnosticsLog.recentLines(c, 3)) {
            diagnostics.addView(TrequoUi.text(c, line, 13, TrequoTheme.TEXT_MUTED, false), match(c, 0, 0, 0, 0));
        }
        if (diagnosticCount > 0) {
            // Route audit (b) slice 8 remainder: clearing the log is
            // destructive with no undo, so it confirms first like every
            // other no-undo deletion (slice 7 sweep).
            diagnostics.addView(settingsAction(c, t(german, "Clear diagnostics log", "Diagnoseprotokoll löschen"),
                    () -> ActivityStage.confirmSheetDestructive(c, t(german, "Clear the diagnostics log?", "Diagnoseprotokoll löschen?"),
                            diagnosticCount + t(german, diagnosticCount == 1 ? " entry" : " entries",
                                            diagnosticCount == 1 ? " Eintrag" : " Einträge")
                                    + t(german, " stored on this device will be removed. "
                                            + "This cannot be undone.",
                                            " auf diesem Gerät werden entfernt. "
                                            + "Das lässt sich nicht rückgängig machen."),
                            t(german, "Clear log", "Protokoll löschen"),
                            t(german, "Keep log", "Protokoll behalten"), () -> {
                                DiagnosticsLog.clear(c);
                                onChanged.run();
                            })), match(c, 0, 2, 0, 0));
        }
        body.addView(diagnostics, match(c, 0, 0, 0, 3));
        // Audit C-01: match-search keys finally have the Settings entry the
        // ApiKeyStore doc always claimed (masked, secret-store backed).
        if (main != null) body.addView(MatchSearchKeysCard.render(main, onChanged),
                match(c, 0, 0, 0, 3));

        // Erase-all (release slice): the one deliberate deletion on this screen, in its
        // own card after diagnostics, separated from backup export, behind two-step
        // confirmation. See EraseAllData for what is wiped and what honestly cannot be
        // (exported files, already-uploaded Auto Backup). secondaryButton is the
        // placeholder style — swap in the redesign destructive style when it exists;
        // never the primary/gold button.
        LinearLayout erase = settingsSection(c);
        erase.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, c.getString(R.string.erase_all_heading))));
        erase.addView(TrequoUi.text(c, c.getString(R.string.erase_all_card_body),
                15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 2));
        TextView eraseButton = settingsAction(c,
                c.getString(R.string.erase_all_button), () -> confirmEraseAll(c));
        eraseButton.setContentDescription(c.getString(R.string.erase_all_button_desc));
        erase.addView(eraseButton, match(c, 0, 0, 0, 0));
        body.addView(erase, match(c, 0, 0, 0, 3));
    }

    /** Erase-all step 1: what goes, what does not, export-first escape hatch. */
    private static void confirmEraseAll(android.app.Activity c) {
        ActivityStage.confirmSheet(c, c.getString(R.string.erase_all_confirm1_title),
                c.getString(R.string.erase_all_confirm1_body),
                c.getString(R.string.erase_all_continue),
                c.getString(R.string.erase_all_export_first),
                () -> BackupActions.export(c),
                c.getString(R.string.erase_all_cancel),
                () -> finalConfirmEraseAll(c));
    }

    /** One erase at a time: the async steps are awaited, so a second
     *  tap must not start a competing wipe while the first settles. */
    private static boolean eraseInFlight;

    /** Erase-all step 2: distinct tap, no typing. The wipe is async
     *  (work/cookie steps are awaited, not fired and forgotten), so a
     *  non-dismissible progress sheet holds the route until it settles;
     *  only then does the app restart. Partial failures are shown
     *  before restarting — never claim success on a partial failure. */
    private static void finalConfirmEraseAll(android.app.Activity c) {
        ActivityStage.confirmSheetDestructive(c, c.getString(R.string.erase_all_confirm2_title),
                c.getString(R.string.erase_all_confirm2_body),
                c.getString(R.string.erase_all_erase),
                c.getString(R.string.erase_all_cancel), () -> {
                    if (eraseInFlight) return;
                    eraseInFlight = true;
                    TextView progressBody = TrequoUi.text(c,
                            c.getString(R.string.erase_all_progress_body),
                            15, TrequoTheme.TEXT, false);
                    progressBody.setAccessibilityLiveRegion(
                            View.ACCESSIBILITY_LIVE_REGION_POLITE);
                    Dialog progress = PremiumShell.sheet(c,
                            c.getString(R.string.erase_all_progress_title),
                            progressBody);
                    progress.setCancelable(false);
                    progress.setCanceledOnTouchOutside(false);
                    progress.show();
                    EraseAllData.eraseAllAsync(c, failed -> {
                        eraseInFlight = false;
                        progress.dismiss();
                        if (failed.isEmpty()) {
                            EraseAllData.restartToLauncher(c);
                        } else {
                            ActivityStage.infoSheet(c,
                                    c.getString(R.string.erase_all_partial_title),
                                    c.getString(R.string.erase_all_partial_body,
                                            String.join(", ", failed)),
                                    c.getString(R.string.erase_all_restart),
                                    () -> EraseAllData.restartToLauncher(c));
                        }
                    });
                });
    }

    private static void learning(android.app.Activity c, LinearLayout body, KeyValueStore store, MainActivity main, Runnable onChanged, boolean german) {
        // Quiet (transform lane 4, Dec 2026): the one haptic switch. The app has exactly
        // one haptic — a short tick when a decision lands (AnimatedSceneView.answerHaptic).
        // Off by default; when on, that tick stays silent. It is a setting, not a
        // per-screen mute, so it lives here with the other opt-in switches.
        LinearLayout quiet = settingsSection(c);
        quiet.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, c.getString(R.string.quiet_title))));
        quiet.addView(TrequoUi.text(c, c.getString(R.string.quiet_detail), 15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        boolean quietOn = isQuiet(store);
        TextView quietToggle = settingsAction(c,
                c.getString(quietOn ? R.string.quiet_turn_off : R.string.quiet_turn_on), () -> {
                    setQuiet(store, !quietOn);
                    onChanged.run();
                });
        quietToggle.setContentDescription(c.getString(quietOn ? R.string.quiet_turn_off : R.string.quiet_turn_on));
        quiet.addView(quietToggle, match(c, 0, 0, 0, 0));
        if (quietOn) {
            quiet.addView(TrequoUi.text(c, c.getString(R.string.quiet_on_note), 15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 2, 0, 0));
        }
        body.addView(quiet, match(c, 0, 0, 0, 3));

        // Sound (Phase 6): the opt-in tones (UiSound + sound_* strings)
        // existed with no way to turn them on. Same card grammar as Quiet;
        // enabling plays the gated preview so the learner hears the tone.
        LinearLayout sound = settingsSection(c);
        sound.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, c.getString(R.string.sound_title))));
        sound.addView(TrequoUi.text(c, c.getString(R.string.sound_detail), 15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        boolean soundOn = UiSound.isEnabled(store);
        TextView soundToggle = settingsAction(c,
                c.getString(soundOn ? R.string.sound_turn_off : R.string.sound_turn_on), () -> {
                    UiSound.setEnabled(store, !soundOn);
                    if (!soundOn) UiSound.preview(c, store);
                    onChanged.run();
                });
        soundToggle.setContentDescription(c.getString(soundOn ? R.string.sound_turn_off : R.string.sound_turn_on));
        sound.addView(soundToggle, match(c, 0, 0, 0, 0));
        if (soundOn) {
            sound.addView(TrequoUi.text(c, c.getString(quietOn
                    ? R.string.sound_quiet_note : R.string.sound_on_note),
                    15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 2, 0, 0));
        }
        body.addView(sound, match(c, 0, 0, 0, 3));
    }

    private static void about(android.app.Activity c, LinearLayout body, KeyValueStore store, MainActivity main, Runnable onChanged, boolean german) {
        aboutHeader(c, body, german);
        // Professional use: quiet ruled text, not another card. It is a standing note, not a task.
        // The rule is a quiet border (Simplify, 4 Dec 2026): gold is reserved for the one primary
        // action and the one key value, and this note is neither.
        View rule = new View(c);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        // Full-width hairline, same grammar as every detail section.
        LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(
                -1, Math.max(1, Math.round(1 * c.getResources().getDisplayMetrics().density)));
        ruleParams.topMargin = TrequoTheme.space(c, 6);
        ruleParams.bottomMargin = TrequoTheme.space(c, 2);
        body.addView(rule, ruleParams);
        body.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Professional use", "Professionelle Nutzung"))), match(c, 0, 0, 0, 1));
        body.addView(TrequoUi.text(c, t(german, "Trequo supports continuing professional development. It is not a coaching "
                + "qualification and does not replace supervised practice, your club's safeguarding processes, or "
                + "qualified medical and performance staff.",
                "Trequo unterstützt deine berufliche Weiterentwicklung. Es ist keine Trainer-"
                + "Qualifikation und ersetzt keine betreute Praxis, keine Schutzprozesse deines Vereins "
                + "und kein qualifiziertes medizinisches oder Leistungs-Team."), 15, TrequoTheme.TEXT, false), match(c, 0, 0, 0, 3));
        body.addView(TrequoUi.text(c, t(german, "Coach K is an AI estimate drawn from the evidence you enter. Check it against "
                + "your own judgement and your club's policy before acting on it.",
                "Coach K ist eine KI-Schätzung aus den Belegen, die du eingibst. Prüfe sie gegen "
                + "dein eigenes Urteil und die Regeln deines Vereins, bevor du danach handelst."), 15, TrequoTheme.TEXT_MUTED, false),
                match(c, 0, 0, 0, 3));
        body.addView(TrequoUi.text(c, t(german, "Match events, plans, reflections and lesson progress stay on this device "
                + "unless you export a backup yourself. Only a Coach K question, with the short context shown beside it, "
                + "leaves the device.",
                "Spielereignisse, Pläne, Reflexionen und Lernfortschritt bleiben auf diesem Gerät, "
                + "außer du exportierst selbst eine Sicherung. Nur eine Coach-K-Frage mit dem kurzen "
                + "Kontext daneben verlässt das Gerät."), 15, TrequoTheme.TEXT_MUTED, false),
                match(c, 0, 0, 0, 0));
    }

    private static void coach(android.app.Activity c, LinearLayout body, KeyValueStore store, MainActivity main, Runnable onChanged, boolean german) {
        boolean connected = !store.get("coach.endpoint", "").trim().isEmpty();
        boolean sharing = "1".equals(store.get(ProfileHub.COACH_SHARE_KEY, "0"));
        LinearLayout status = settingsSection(c);
        status.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "Connection", "Verbindung"))));
        status.addView(TrequoUi.text(c, connected
                ? t(german, "Coach K is connected to the tutor endpoint saved on this device.",
                        "Coach K ist mit dem auf diesem Gerät gespeicherten Tutor-Endpunkt verbunden.")
                : t(german, "Coach K is not connected. Without an endpoint there is no reply: nothing is faked.",
                        "Coach K ist nicht verbunden. Ohne Endpunkt gibt es keine Antwort: nichts wird vorgetäuscht."),
                15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        if (main != null) {
            status.addView(settingsAction(c, connected ? t(german, "Open Coach K", "Coach K öffnen") : t(german, "Connect Coach K", "Coach K verbinden"),
                    () -> main.showPage("coach")), match(c, 0, 0, 0, 0));
        }
        body.addView(status, match(c, 0, 0, 0, 3));

        LinearLayout share = settingsSection(c);
        share.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, t(german, "What Coach K sees", "Was Coach K sieht"))));
        share.addView(TrequoUi.text(c, t(german, "Only a question, with the short context shown beside it, leaves the device. "
                + "Your saved notes join that context only if you switch this on.",
                "Nur eine Frage mit dem kurzen Kontext daneben verlässt das Gerät. "
                + "Deine gespeicherten Notizen kommen nur dazu, wenn du das einschaltest."), 15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 3));
        share.addView(settingsAction(c, sharing ? t(german, "Sharing notes \u2014 turn off", "Notizen werden geteilt \u2014 ausschalten") : t(german, "Share my notes with Coach K", "Meine Notizen mit Coach K teilen"), () -> {
            store.put(ProfileHub.COACH_SHARE_KEY, sharing ? "0" : "1");
            onChanged.run();
        }), match(c, 0, 0, 0, 0));
        body.addView(share, match(c, 0, 0, 0, 3));
        body.addView(TrequoUi.text(c, t(german, "Coach K is an AI estimate drawn from the evidence you enter. Check it against "
                + "your own judgement and your club's policy before acting on it.",
                "Coach K ist eine KI-Schätzung aus den Belegen, die du eingibst. Prüfe sie gegen "
                + "dein eigenes Urteil und die Regeln deines Vereins, bevor du danach handelst."), 15, TrequoTheme.TEXT_MUTED, false),
                match(c, 0, 0, 0, 0));
    }

    private static void aboutHeader(android.app.Activity c, LinearLayout body, boolean german) {
        LinearLayout card = settingsSection(c);
        card.addView(TrequoA11y.heading(PremiumUi.mastheadKicker(c, "Trequo")));
        String version = "";
        try {
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception unavailable) {
            version = "";
        }
        card.addView(TrequoUi.text(c, version.isEmpty() ? t(german, "Version not available", "Version nicht verfügbar") : t(german, "Version ", "Version ") + version,
                15, TrequoTheme.TEXT, false), match(c, 0, 1, 0, 2));
        card.addView(TrequoUi.text(c, t(german, "Type: Bodoni Moda, Hanken Grotesk, IBM Plex Mono, Source Serif 4 and Noto Serif "
                + "Display, all under the SIL Open Font License 1.1. Licence texts ship in the app's fonts folder.",
                "Schriften: Bodoni Moda, Hanken Grotesk, IBM Plex Mono, Source Serif 4 und Noto Serif "
                + "Display, alle unter der SIL Open Font License 1.1. Lizenztexte liegen im Schriften-Ordner der App."),
                15, TrequoTheme.TEXT_MUTED, false), match(c, 0, 0, 0, 2));
        card.addView(TrequoUi.text(c, t(german, "Photo credits: tap the i on any photograph.", "Fotonachweise: tippe auf das i an einem Foto."), 15, TrequoTheme.TEXT_MUTED, false),
                match(c, 0, 0, 0, 0));
        body.addView(card, match(c, 0, 0, 0, 3));
    }

    /** Opens a system settings screen; a device without it degrades to a toast, never a crash. */
    private static void openSystemSettings(Context c, String action) {
        try {
            c.startActivity(new android.content.Intent(action));
        } catch (RuntimeException e) {
            ActivityStage.banner(c, c.getString(R.string.a11y_settings_unavailable));
        }
    }

    /** Quiet flag (transform lane 4, Dec 2026): "1" silences the one haptic tick, "0" (default) keeps it. Stored as a string like the revision-reminders flag. */
    static final String QUIET_KEY = "quiet.haptics.v1";

    static boolean isQuiet(KeyValueStore store) {
        return store != null && "1".equals(store.get(QUIET_KEY, "0"));
    }

    static void setQuiet(KeyValueStore store, boolean quiet) {
        if (store != null) store.put(QUIET_KEY, quiet ? "1" : "0");
    }

    /** Swatch columns: 3 at design width/scale; 2 at 320dp or large text,
     *  where a third-width cell leaves the palette name ~70dp at doubled
     *  type. Same rule the settings tile grid above already uses. */
    static int swatchColumns(int widthDp, float fontScale) {
        return (fontScale > 1.15f || (widthDp > 0 && widthDp < 360)) ? 2 : 3;
    }

    private static View swatch(Context c, AccentPalette p, boolean selected, KeyValueStore store, Runnable onChanged) {
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        int pad = TrequoTheme.space(c, 2);
        cell.setPadding(pad, pad, pad, pad);
        // Flat cell, no box: selected reads by underline + full-strength
        // name (non-colour cue), never a filled card (section G).
        cell.setBackground(null);
        View dot = new View(c);
        // Square framed tile (settings22): the accent options
        // read as small framed colour studies on the wall, not
        // loose dots; hairline frame, radius 0, no pill.
        dot.setBackground(TrequoUi.fill(c, p.accent, 0, TrequoTheme.BORDER, 1));
        int size = Math.round(40 * c.getResources().getDisplayMetrics().density);
        cell.addView(dot, new LinearLayout.LayoutParams(size, size));
        TextView name = TrequoUi.text(c, p.name, 13, selected ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, selected);
        if (selected) {
            name.setPaintFlags(name.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            name.setTextColor(PremiumUi.MARK_GOLD); // this page's one gold
        }
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, TrequoTheme.space(c, 1), 0, 0);
        cell.addView(name);
        cell.setMinimumHeight(Math.round(84 * c.getResources().getDisplayMetrics().density));
        cell.setClickable(true);
        TrequoA11y.buttonRole(cell);
        cell.setFocusable(true);
        cell.setContentDescription(p.name + " accent" + (selected ? ", selected" : ""));
        cell.setOnClickListener(v -> {
            TrequoTheme.setAccent(store, p.id);
            onChanged.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        int m = TrequoTheme.space(c, 1);
        lp.setMargins(m, m, m, m);
        LinearLayout wrap = new LinearLayout(c);
        wrap.addView(cell, lp);
        return wrap;
    }

    private interface HourPick {
        void picked(int hour);
    }

    private static String hourLabel(int hour) {
        return (hour < 10 ? "0" : "") + hour + ":00";
    }

    /** Learner-picked hour (0–23) for reminder/briefing/quiet times. */
    private static void pickHour(android.app.Activity c, String title, int current, HourPick pick) {
        String[] labels = new String[24];
        for (int h = 0; h < 24; h++) labels[h] = hourLabel(h);
        ActivityStage.singleChoiceSheet(c, title, java.util.Arrays.asList(labels),
                Math.max(0, Math.min(23, current)), pick::picked);
    }


    /** Flat section on the ground: one top hairline, no card box, no fill. */
    private static LinearLayout settingsSection(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        float den = c.getResources().getDisplayMetrics().density;
        box.setPadding(0, Math.round(16 * den), 0, Math.round(8 * den));
        box.setBackground(SETTINGS_TOP_RULE.get());
        return box;
    }

    private static final java.util.function.Supplier<android.graphics.drawable.LayerDrawable>
            SETTINGS_TOP_RULE = () -> {
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{
                                new android.graphics.drawable.ColorDrawable((PremiumUi.ACCENT_VIOLET & PremiumUi.RGB_MASK) | (0x59 << 24))});
        layers.setLayerInset(0, 0, 0, 0, 100000);
        return layers;
    };

    /** Plaque action: hairline above, sentence-case label fitted
     *  whole at 320-DE/XL (settings22), 64dp target. */
    private static TextView settingsAction(Context c, String label, Runnable run) {
        int actionSp = SettingsExhibit.actionSp(label,
                c.getResources().getConfiguration().screenWidthDp,
                c.getResources().getConfiguration().fontScale);
        TextView t = TrequoUi.text(c, label, actionSp, TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.sansSemibold(c));
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);
        t.setLineSpacing(0, 1.15f);
        float den = c.getResources().getDisplayMetrics().density;
        t.setMinHeight(Math.round(SettingsExhibit.ACTION_DP * den));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(0, Math.round(10 * den), 0, Math.round(10 * den));
        t.setBackground(SETTINGS_TOP_RULE.get());
        t.setClickable(true);
        t.setFocusable(true);
        TrequoA11y.buttonRole(t);
        t.setOnClickListener(v -> run.run());
        return t;
    }


    private static LinearLayout.LayoutParams match(Context c, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(TrequoTheme.space(c, l), TrequoTheme.space(c, t), TrequoTheme.space(c, r), TrequoTheme.space(c, b));
        return lp;
    }
}
