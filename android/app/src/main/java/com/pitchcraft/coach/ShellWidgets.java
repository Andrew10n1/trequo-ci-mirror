package com.pitchcraft.coach;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.Locale;

/**
 * View-building helpers shared by every page (MainActivity split, 16 Dec 2026): titles, buttons, cards,
 * grids and the dp/text/background factories. Pure layout code with no page logic; MainActivity extends this,
 * so hubs keep calling {@code a.addTitle(...)} unchanged.
 */
abstract class ShellWidgets extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    /** The scrolling page column every add* helper appends to. */
    LinearLayout body;
    static final int BACKGROUND = TrequoTheme.BG;
    static final int NAVY = TrequoTheme.TEXT;
    static final int INK = TrequoTheme.TEXT_SECONDARY;
    static final int PAPER = TrequoTheme.SURFACE;
    static final int MUTED = TrequoTheme.TEXT_MUTED;
    /** Primary language of the lesson currently on screen; set by the lesson renderer. */
    /** Empty = device language; the lesson renderer sets it per lesson
     *  and MainActivity clears it off-lesson (P1-07: the device
     *  fallback was dead code while this initialised to EN). */
    String chromeLang = "";

    /** Chrome label: the Settings language choice (AppLanguage,
     *  English by default, Deutsch only when chosen) on every
     *  surface. The lesson body keeps its primary language where
     *  no translation exists, but the chrome around it must not
     *  flip to German just because a German body landed (build
     *  #69 ImmersiveJourney: f-13 step 1 read "Trainer-Szenario"
     *  under the default-English choice). chromeLang still
     *  carries the lesson primary for the body surface. */
    String chrome(String english, String german) {
        return LessonChrome.pick(AppLanguage.current(this), english, german);
    }

    /** Device-language label for non-lesson screens (P1-07). */
    String ui(String english, String german) {
        return "de".equals(Locale.getDefault().getLanguage()) ? german : english;
    }

    abstract HomeHub homeHub();
    abstract LearnHub learnHub();
    /** In-app banner host; null before the shell is built. */
    LinearLayout bannerHost;

    void addTitle(String value) {
        // Premium shell header: feature icon + hairline + 32sp serif display
        // + gold rule. No caps kicker beside the icon: it repeated the
        // headline verbatim ("MATCH ANALYSIS" over "Match analysis"), the
        // same duplicated-title defect fixed in addSectionTitle. The icon
        // still signals the screen's domain at a glance, the hairline
        // carries the row across the width the kicker used to fill, and
        // the headline below is the single heading, spoken once.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(PremiumUi.dp(this, 20), PremiumUi.dp(this, 10), PremiumUi.dp(this, 20), PremiumUi.dp(this, 6));

        // No icon row: masthead + headline + rule was three chrome bands
        // before any content. The headline alone names the screen; the
        // poster/hero below is the bright moment.
        TextView view = TrequoA11y.heading(text(value, PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true));
        view.setTag("page-title");
        view.setTypeface(EditorialUi.display(this));
        view.setIncludeFontPadding(false);
        view.setLineSpacing(0, 0.98f);
        view.setPadding(0, PremiumUi.dp(this, 4), 0, 0);
        header.addView(view);

        View rule = TrequoA11y.decorative(new View(this));
        rule.setBackgroundColor(TrequoTokens.GOLD);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(PremiumUi.dp(this, 24), Math.max(1, PremiumUi.dp(this, 1)));
        rp.topMargin = PremiumUi.dp(this, 6);
        header.addView(rule, rp);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, PremiumUi.dp(this, 16));
        body.addView(header, params);
    }

    String visualForTitle(String title) {
        String value = title.toLowerCase(Locale.ROOT);
        // External study resources (FIFA, UEFA, DFB, Spielverlagerung) are reading, not sessions or matches.
        if (value.contains("fifa") || value.contains("uefa") || value.contains("dfb") || value.contains("spielverlagerung")
                || value.contains("study resource")) return "lesson";
        if (value.contains("match") || value.contains("event")) return "analyse";
        if (value.contains("board") || value.contains("scenario")) return "board";
        if (value.contains("session") || value.contains("training")) return "session";
        if (value.contains("model") || value.contains("phase")) return "model";
        if (value.contains("coach")) return "tutor";
        if (value.contains("growth") || value.contains("progress") || value.contains("assessment")) return "growth";
        if (value.contains("sync") || value.contains("cloud")) return "cloud";
        if (value.contains("notebook") || value.contains("feed") || value.contains("lesson")
                || value.contains("learning") || value.contains("academy")) return "lesson";
        return "track";
    }

    /** Slim lesson bar: a 48dp back target on the left and a one-line label on the right. */
    void addLessonTopBar(String backLabel, Runnable back, String label) {
        LinearLayout bar = row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView backView = text(backLabel, 14, TrequoTheme.TEXT_MUTED, true);
        backView.setGravity(Gravity.CENTER_VERTICAL);
        backView.setMinHeight(PremiumUi.dp(this, PremiumUi.TOUCH_DP));
        backView.setMinWidth(PremiumUi.dp(this, PremiumUi.TOUCH_DP));
        backView.setPadding(0, 0, PremiumUi.dp(this, 12), 0);
        backView.setClickable(true);
        TrequoA11y.buttonRole(backView);
        backView.setFocusable(true);
        backView.setContentDescription(backLabel.replace("←", "").trim() + ", go back");
        backView.setOnClickListener(v -> back.run());
        bar.addView(backView);
        TextView eyebrow = text(label, PremiumUi.LABEL_SP, MUTED, true);
        eyebrow.setMaxLines(3);
        eyebrow.setEllipsize(android.text.TextUtils.TruncateAt.END);
        eyebrow.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        bar.addView(eyebrow, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    void addCompactLessonTitle(String value) {
        LinearLayout titleRow = row(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        String icon = visualForTitle(value);
        titleRow.addView(new PremiumVisuals.FeatureIcon(this, icon, actionColor(icon)),
                new LinearLayout.LayoutParams(PremiumUi.dp(this, 36), PremiumUi.dp(this, 36)));
        TextView view = TrequoA11y.heading(text(value, 19, NAVY, true));
        view.setPadding(PremiumUi.dp(this, 12), 0, 0, 0);
        titleRow.addView(view, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 2), 0, PremiumUi.dp(this, 4));
        body.addView(titleRow, params);
    }

    void addEyebrow(String value) {
        TextView view = text(value, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        view.setLetterSpacing(.08f);
        view.setPadding(0, 0, 0, PremiumUi.dp(this, 4));
        body.addView(view);
    }

    /**
     * Editorial section marker: a short gold rule above a serif title. The four redesigned hubs
     * use this rhythm, so every other page gets the same one instead of a second heading style.
     */
    void addSectionTitle(String value) {
        // Premium section head: one display headline and a quiet hairline rule.
        // No eyebrow above it: the old kicker repeated the headline verbatim in
        // caps (run-867 capture-reader-settled: "YOUR COACHING DECISION" over
        // "Your coaching decision"), which read as a duplicated title, not a
        // section label. The headline alone is the heading, spoken once.
        TextView view = new TextView(this);
        view.setTag("section-title");
        view.setText(value);
        // Section heads sit under the page headline: title size, not a
        // second 32sp headline competing with it on every screen.
        view.setTextSize(PremiumUi.TITLE_SP);
        view.setTypeface(EditorialUi.display(this));
        view.setTextColor(TrequoTheme.TEXT);
        view.setIncludeFontPadding(false);
        view.setPadding(0, PremiumUi.dp(this, 12), 0, PremiumUi.dp(this, 8));
        view.setLineSpacing(0, 0.98f);
        TrequoA11y.heading(view);
        body.addView(view);
        View rule = TrequoA11y.decorative(new View(this));
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(PremiumUi.dp(this, 24), Math.max(1, PremiumUi.dp(this, 1)));
        ruleParams.topMargin = PremiumUi.dp(this, 8);
        ruleParams.bottomMargin = PremiumUi.dp(this, 16);
        body.addView(rule, ruleParams);
    }

    ProgressBar progressBar(int max, int value, int color) {
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(false);
        bar.setMax(Math.max(1, max));
        bar.setProgress(Math.max(0, Math.min(value, Math.max(1, max))));
        bar.setProgressTintList(ColorStateList.valueOf(color));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(TrequoTheme.BORDER));
        return bar;
    }

    void addLessonRow(LinearLayout parent, int number, String title, String status,
                              boolean proficient, boolean unlocked, Runnable action) {
        LinearLayout item = row(this);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 8), PremiumUi.dp(this, 12), PremiumUi.dp(this, 8));
        item.setBackground(TrequoUi.withStates(this, glassBackground(PremiumUi.RADIUS_DP)));
        item.setMinimumHeight(PremiumUi.dp(this, 56));
        item.setClickable(true);
        TrequoA11y.buttonRole(item);
        item.setFocusable(true);
        TextView marker = text(String.format(Locale.ROOT, "%02d", number), PremiumUi.LABEL_SP,
                proficient ? BACKGROUND : (unlocked ? BACKGROUND : MUTED), true);
        marker.setGravity(Gravity.CENTER);
        marker.setBackground(round(proficient ? TrequoTheme.SUCCESS : (unlocked ? TrequoTheme.accent() : TrequoTheme.MARKER_LOCKED), 18));
        item.addView(marker, new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
        LinearLayout copy = column(this);
        copy.setPadding(PremiumUi.dp(this, 12), 0, 0, 0);
        TextView lessonTitle = text(title, 14, NAVY, true);
        copy.addView(lessonTitle);
        TextView lessonStatus = text(unlocked ? status : "Locked · complete the previous lesson", PremiumUi.LABEL_SP, MUTED, false);
        lessonStatus.setPadding(0, PremiumUi.dp(this, 2), 0, 0);
        copy.addView(lessonStatus);
        item.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        item.setContentDescription(title + ". " + (unlocked ? status : "Locked. Complete the previous lesson to unlock."));
        item.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(item);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 3), 0, PremiumUi.dp(this, 3));
        parent.addView(item, params);
    }

    /** Action-grid columns: 2 at design width/scale, else 1. */
    static int actionGridColumns(int widthDp, float fontScale) {
        return (fontScale > 1.3f || (widthDp > 0 && widthDp < 360)) ? 1 : 2;
    }

    /** Shortcut pair stacks at large text or 320dp half-width tiles. */
    static boolean shortcutPairStacked(int widthDp, float fontScale) {
        return fontScale > 1.15f || (widthDp > 0 && widthDp < 360);
    }

    void addActionGrid(String[][] actions) {
        // Two tiles per row break words mid-word at large font scales and at
        // 320dp (icon + padding leaves ~66dp of heading); stack in both cases.
        final int cols = actionGridColumns(
                getResources().getConfiguration().screenWidthDp,
                getResources().getConfiguration().fontScale);
        for (int i = 0; i < actions.length; i += cols) {
            LinearLayout gridRow = row(this);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, PremiumUi.dp(this, 2), 0, PremiumUi.dp(this, 2));
            for (int j = i; j < Math.min(i + cols, actions.length); j++) {
                String[] action = actions[j];
                LinearLayout tile = row(this);
                tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 12), PremiumUi.dp(this, 8), PremiumUi.dp(this, 12));
                tile.setBackground(TrequoUi.withStates(this, glassBackground(PremiumUi.RADIUS_DP)));
                tile.setMinimumHeight(PremiumUi.dp(this, 64));
                String icon = "analyse".equals(action[2]) ? "analyse"
                        : "board".equals(action[2]) ? "board"
                        : "session".equals(action[2]) ? "session" : "model";
                tile.addView(new PremiumVisuals.FeatureIcon(this, icon, actionColor(action[2])),
                        new LinearLayout.LayoutParams(PremiumUi.dp(this, 42), PremiumUi.dp(this, 42)));
                LinearLayout copy = column(this);
                copy.setPadding(PremiumUi.dp(this, 8), 0, 0, 0);
                TextView heading = text(action[0], 14, NAVY, true);
                copy.addView(heading);
                // Description stays in the content description only: a
                // title+subtitle+chevron tile is the old menu list.

                tile.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
                tile.setContentDescription(action[0] + ". " + action[1]);
                tile.setClickable(true);
                TrequoA11y.buttonRole(tile);
                tile.setFocusable(true);
                tile.setOnClickListener(v -> homeHub().openHomeTool(action[2]));
                TrequoTheme.pressFeedback(tile);
                LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(0, -2, 1);
                tileParams.setMargins(PremiumUi.dp(this, 4), PremiumUi.dp(this, 4), PremiumUi.dp(this, 4), PremiumUi.dp(this, 4));
                gridRow.addView(tile, tileParams);
            }
            if (cols == 2 && actions.length % 2 != 0 && i + 1 >= actions.length) {
                gridRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            }
            body.addView(gridRow, rowParams);
        }
    }

    void addShortcutCard(String title, String subtitle, String icon, Runnable action) {
        LinearLayout shortcut = row(this);
        shortcut.setGravity(Gravity.CENTER_VERTICAL);
        shortcut.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 12), PremiumUi.dp(this, 16), PremiumUi.dp(this, 12));
        shortcut.setBackground(TrequoUi.withStates(this, glassBackground(PremiumUi.RADIUS_DP)));
        shortcut.setMinimumHeight(PremiumUi.dp(this, 64));
        shortcut.setClickable(true);
        TrequoA11y.buttonRole(shortcut);
        shortcut.setFocusable(true);
        shortcut.setContentDescription(title + ". " + subtitle);
        shortcut.addView(new PremiumVisuals.FeatureIcon(this, icon, actionColor(icon)),
                new LinearLayout.LayoutParams(PremiumUi.dp(this, 44), PremiumUi.dp(this, 44)));
        LinearLayout copy = column(this);
        copy.setPadding(PremiumUi.dp(this, 12), 0, 0, 0);
        addTextTo(copy, title, TrequoTheme.TEXT_HEADING, NAVY, true);
        addTextTo(copy, subtitle, TrequoTheme.TEXT_CAPTION, MUTED, false);
        shortcut.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        shortcut.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(shortcut);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 7), 0, PremiumUi.dp(this, 7));
        body.addView(shortcut, params);
    }

    /** Two compact shortcut tiles side by side (each at least 48dp tall). */
    void addShortcutPair(String t1, String s1, String i1, Runnable a1,
                                 String t2, String s2, String i2, Runnable a2) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 4), 0, PremiumUi.dp(this, 4));
        if (shortcutPairStacked(getResources().getConfiguration().screenWidthDp,
                getResources().getConfiguration().fontScale)) {
            // large text or 320dp: stack the two tiles at full width instead of breaking words in half-width tiles
            body.addView(compactShortcut(t1, s1, i1, a1), params);
            body.addView(compactShortcut(t2, s2, i2, a2), params);
            return;
        }
        LinearLayout pair = PremiumUi.pair(this, compactShortcut(t1, s1, i1, a1), compactShortcut(t2, s2, i2, a2), 8);
        body.addView(pair, params);
    }

    LinearLayout compactShortcut(String title, String subtitle, String icon, Runnable action) {
        LinearLayout tile = row(this);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setMinimumHeight(PremiumUi.dp(this, 56));
        tile.setPadding(PremiumUi.dp(this, 8), PremiumUi.dp(this, 8), PremiumUi.dp(this, 8), PremiumUi.dp(this, 8));
        tile.setBackground(TrequoUi.withStates(this, glassBackground(PremiumUi.RADIUS_DP)));
        tile.setClickable(true);
        TrequoA11y.buttonRole(tile);
        tile.setFocusable(true);
        tile.setContentDescription(title + ". " + subtitle);
        tile.addView(new PremiumVisuals.FeatureIcon(this, icon, actionColor(icon)),
                new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
        LinearLayout copy = column(this);
        copy.setPadding(PremiumUi.dp(this, 8), 0, 0, 0);
        TextView heading = text(title, 13, NAVY, true);
        copy.addView(heading);
        // Subtitle spoken via content description, not a second text line.

        tile.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        tile.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(tile);
        return tile;
    }

    /** One restrained track colour: the visual direction rules out per-track rainbow colours. */
    int trackColor(int track) {
        return TrequoTheme.accent();
    }

    /** Feature icons share one ivory tone; the accent stays for the primary session action and active states. */
    int actionColor(String action) {
        return "session".equals(action) ? TrequoTheme.accent() : TrequoTheme.TEXT_SECONDARY;
    }


    void addText(String value) {
        TextView view = text(value, TrequoTheme.TEXT_BODY, INK, false);
        view.setPadding(0, PremiumUi.dp(this, 4), 0, PremiumUi.dp(this, 8));
        body.addView(view);
    }

    void addCardButton(String title, String subtitle, Runnable action) {
        LinearLayout box = row(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 11), PremiumUi.dp(this, 12), PremiumUi.dp(this, 11));
        box.setBackground(TrequoUi.withStates(this, glassBackground(PremiumUi.RADIUS_DP)));
        box.setMinimumHeight(PremiumUi.dp(this, 64));
        box.setClickable(true);
        TrequoA11y.buttonRole(box);
        box.setFocusable(true);
        box.setContentDescription(title + (subtitle == null || subtitle.isEmpty() ? "" : ". " + subtitle));
        String icon = visualForTitle(title);
        box.addView(new PremiumVisuals.FeatureIcon(this, icon, actionColor(icon)),
                new LinearLayout.LayoutParams(PremiumUi.dp(this, 48), PremiumUi.dp(this, 48)));
        LinearLayout copy = column(this);
        copy.setPadding(PremiumUi.dp(this, 12), 0, PremiumUi.dp(this, 4), 0);
        TextView heading = text(title, TrequoTheme.TEXT_HEADING, NAVY, true);
        copy.addView(heading);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView detail = text(subtitle, TrequoTheme.TEXT_CAPTION, MUTED, false);
            detail.setPadding(0, PremiumUi.dp(this, 2), 0, 0);
            copy.addView(detail);
        }
        box.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        box.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(box);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 8), 0, PremiumUi.dp(this, 8));
        body.addView(box, params);
    }

    void addPrimaryButton(String value, Runnable action) {
        body.addView(button(value, action, true));
    }

    void addButton(String value, Runnable action) {
        addButtonTo(body, value, action);
    }

    /** Explicit primary (N-04): callers state intent, no label heuristic. */
    void addButtonExplicit(String value, boolean primary, Runnable action) {
        addButtonTo(body, value, primary, action);
    }

    void addButtonTo(LinearLayout parent, String value, Runnable action) {
        addButtonTo(parent, value, isPrimaryAction(value), action);
    }

    void addButtonTo(LinearLayout parent, String value, boolean primary, Runnable action) {
        // One bright moment per screen (P1-01): a second primary demotes
        // to the quiet pill instead of stacking another gold menu row.
        if (primary && hasPrimary(parent)) primary = false;
        Button button = button(value, action, primary);
        if (value.startsWith("\u2190") || value.startsWith("\u2190 ")) {
            // Back navigation reads as a plain text link, not a boxed
            // button: still a Button, 48dp target, pill-clipped ripple.
            button.setBackground(TrequoButtons.background(this, null, PremiumUi.TRANSPARENT, 0,
                    PremiumUi.CREAM, TrequoButtons.withAlpha(PremiumUi.WHITE, 0.14f)));
            button.setTextColor(TrequoButtons.labelColors(TrequoTheme.TEXT_MUTED,
                    TrequoButtons.withAlpha(TrequoTheme.TEXT_MUTED, 0.45f)));
            button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            button.setMinHeight(PremiumUi.dp(this, TrequoButtons.CHIP_H_DP));
            button.setMinimumHeight(PremiumUi.dp(this, TrequoButtons.CHIP_H_DP));
            button.setPadding(PremiumUi.dp(this, 4), PremiumUi.dp(this, 8), PremiumUi.dp(this, 16), PremiumUi.dp(this, 8));
            parent.addView(button, new LinearLayout.LayoutParams(-2, -2));
            return;
        }
        // Secondary actions are quiet wrap-content pills, not full-width
        // menu rows; only the one primary spans the column (P1-01).
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                primary ? -1 : -2, -2);
        if (!primary) lp.gravity = Gravity.START;
        parent.addView(button, lp);
    }

    private static boolean hasPrimary(View v) {
        if (Boolean.TRUE.equals(v.getTag(TrequoUi.TAG_PRIMARY_ACTION))) return true;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasPrimary(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    Button button(String value, Runnable action) {
        return button(value, action, isPrimaryAction(value));
    }

    Button button(String value, Runnable action, boolean primary) {
        // Delegate to the one action builder: identical pill geometry,
        // gold primary, quiet secondary, press feedback and a11y role.
        // This copy had drifted (gradient secondary, radius 14, no role).
        return TrequoUi.actionButton(new Button(this), value, primary, NAVY, action);
    }

    LinearLayout card() {
        LinearLayout box = column(this);
        box.setPadding(PremiumUi.dp(this, 16), PremiumUi.dp(this, 16), PremiumUi.dp(this, 16), PremiumUi.dp(this, 16));
        box.setBackground(glassBackground(PremiumUi.RADIUS_DP));
        // Flat: depth from surface step + hairline, not shadow on dark.

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 8), 0, PremiumUi.dp(this, 8));
        box.setLayoutParams(params);
        return box;
    }

    void addTextTo(LinearLayout parent, String value, float size, int color, boolean bold) {
        TextView view = text(value, size, color, bold);
        view.setPadding(0, PremiumUi.dp(this, 3), 0, PremiumUi.dp(this, 4));
        parent.addView(view);
    }

    void addCallout(String label, String value) {
        LinearLayout callout = card();
        callout.setBackground(TrequoUi.fill(this, TrequoTheme.CALLOUT_FILL, 3, PremiumUi.HAIRLINE, 1));
        addTextTo(callout, label, PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
        // Kicker-style label (tracked, muted), headline-size value. Short statements read as
        // headlines; longer why-it-matters read as body text — never a paragraph wall.
        boolean shortValue = value != null && value.length() <= 120;
        addTextTo(callout, value, shortValue ? PremiumUi.HEADLINE_SP : PremiumUi.BODY_SP, shortValue ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, shortValue);
        body.addView(callout);
    }

    void addDisclosure(LinearLayout parent, String title, String value) {
        LinearLayout disclosure = column(this);
        disclosure.setPadding(0, PremiumUi.dp(this, 10), 0, PremiumUi.dp(this, 10));
        disclosure.setBackground(TrequoUi.withStates(this,
                TrequoUi.fill(this, PremiumUi.RAISED, 3, PremiumUi.HAIRLINE, 1)));
        LinearLayout heading = row(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        // Kicker label: tracked, small, muted — demoted so the disclosed value leads.
        TextView label = PremiumUi.kicker(this, title);
        // Track titles are data-driven and long ("Track 1 · football intelligence &
        // tactical theory"): wrap to two lines at large type instead of ellipsising.
        label.setSingleLine(false);
        label.setMaxLines(4);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1f);
        labelParams.rightMargin = PremiumUi.dp(this, 8);
        heading.addView(label, labelParams);
        TextView toggle = PremiumUi.kicker(this, "+");
        toggle.setTextColor(TrequoTheme.accent());
        toggle.setTextSize(PremiumUi.SUBTITLE_SP);
        toggle.setTypeface(TrequoType.sansSemibold(this));
        toggle.setGravity(Gravity.CENTER);
        int toggleSize = Math.max(PremiumUi.dp(this, 48), Math.round(PremiumUi.dp(this, 26) * Math.max(1f, getResources().getConfiguration().fontScale)));
        // Wrap in height: a square box clips the glyph's line once the text scale grows past it.
        toggle.setIncludeFontPadding(false);
        toggle.setMinHeight(toggleSize);
        toggle.setMinWidth(toggleSize);
        // TextView keeps its own minimum; the View contract is what accessibility tooling reads.
        toggle.setMinimumHeight(toggleSize);
        toggle.setMinimumWidth(toggleSize);
        heading.addView(toggle, new LinearLayout.LayoutParams(toggleSize, -2));
        disclosure.addView(heading);
        // Disclosed value: body type, secondary, hidden until tapped.
        TextView details = TrequoUi.text(this, value, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        details.setPadding(0, PremiumUi.dp(this, 8), 0, PremiumUi.dp(this, 2));
        details.setVisibility(View.GONE);
        disclosure.addView(details);
        disclosure.setContentDescription(title + ui(". Tap to expand.", ". Tippen zum Ausklappen."));
        TrequoA11y.heading(disclosure);
        disclosure.setClickable(true);
        TrequoA11y.buttonRole(disclosure);
        disclosure.setFocusable(true);
        disclosure.setOnClickListener(v -> {
            boolean expanded = details.getVisibility() != View.VISIBLE;
            details.setVisibility(expanded ? View.VISIBLE : View.GONE);
            toggle.setText(getString(expanded ? R.string.lint_b_collapse_minus : R.string.lint_b_expand_plus));
            disclosure.setContentDescription(title + (expanded ? ui(". Tap to collapse.", ". Tippen zum Einklappen.") : ui(". Tap to expand.", ". Tippen zum Ausklappen.")));
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 4), 0, PremiumUi.dp(this, 4));
        parent.addView(disclosure, params);
    }



    void addPracticeGrid() {
        String[][] options = {
                {chrome("Tactical Board", "Taktiktafel"), chrome("Sketch the decision", "Entwurf skizzieren"), "boardpro", "boardpro"},
                {chrome("Match Study", "Spielanalyse"), chrome("Find the evidence", "Belege finden"), "analyse", "matchlab"},
                {chrome("Session", "Trainingseinheit"), chrome("Today's session", "Heutige Einheit"), "session", "session"},
                {chrome("Game Model", "Spielmodell"), chrome("Connect your principles", "Prinzipien verbinden"), "model", "model"}
        };
        for (int i = 0; i < options.length; i += 2) {
            LinearLayout gridRow = row(this);
            for (int j = i; j < i + 2; j++) {
                String[] option = options[j];
                LinearLayout tile = column(this);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(PremiumUi.dp(this, 8), PremiumUi.dp(this, 11), PremiumUi.dp(this, 8), PremiumUi.dp(this, 12));
                tile.setBackground(TrequoUi.withStates(this, glassBackground(PremiumUi.RADIUS_DP)));
                tile.addView(new PremiumVisuals.FeatureIcon(this, option[2], actionColor(option[2])),
                        new LinearLayout.LayoutParams(PremiumUi.dp(this, 42), PremiumUi.dp(this, 42)));
                TextView label = text(option[0], 12, NAVY, true);
                label.setGravity(Gravity.CENTER);
                label.setPadding(0, PremiumUi.dp(this, 4), 0, 0);
                tile.addView(label);
                tile.setContentDescription(option[0] + ". " + option[1]);
                tile.setClickable(true);
                TrequoA11y.buttonRole(tile);
                tile.setFocusable(true);
                tile.setOnClickListener(v -> learnHub().openPractice(option[3]));
                LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(0, -2, 1);
                tileParams.setMargins(PremiumUi.dp(this, 4), PremiumUi.dp(this, 3), PremiumUi.dp(this, 4), PremiumUi.dp(this, 3));
                gridRow.addView(tile, tileParams);
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.setMargins(0, PremiumUi.dp(this, 2), 0, PremiumUi.dp(this, 2));
            body.addView(gridRow, rowParams);
        }
    }

    /** Field with a persistent label above it (P2-05): the hint alone
     *  vanishes once typed. Adds label + field to the body. */
    EditText editLabeled(String label, String hint) {
        TextView caption = text(label, PremiumUi.LABEL_SP, MUTED, true);
        caption.setLetterSpacing(0.08f);
        body.addView(caption);
        EditText input = edit(hint);
        input.setContentDescription(label);
        body.addView(input);
        return input;
    }

    /** Inline validation (P2-05): error on the field, spoken once. */
    static void fieldError(EditText input, String message) {
        if (input == null) return;
        input.setError(message);
        TrequoA11y.announce(input, message);
        input.requestFocus();
    }

    EditText edit(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setContentDescription(hint);
        input.setTextColor(NAVY);
        input.setHintTextColor(MUTED);
        input.setTextSize(TrequoTheme.TEXT_CONTROL);
        input.setPadding(PremiumUi.dp(this, 16), PremiumUi.dp(this, 12), PremiumUi.dp(this, 16), PremiumUi.dp(this, 12));
        input.setMinHeight(PremiumUi.dp(this, PremiumUi.TOUCH_DP));
        input.setMinimumHeight(PremiumUi.dp(this, PremiumUi.TOUCH_DP));
        input.setBackground(TrequoUi.fieldBackground(this, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, PremiumUi.dp(this, 4), 0, PremiumUi.dp(this, 7));
        input.setLayoutParams(params);
        return input;
    }

    /** Premium choice field (stock Spinner dropdown retired, 21 Dec 2026). */
    ActivityStage.ChoiceField spinner(String headline, String[] items) {
        return ActivityStage.choiceField(this, headline, items, 0, null);
    }

    TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(PremiumUi.dp(this, 2), 1.08f);
        view.setTypeface(bold ? TrequoType.sansMedium(this) : TrequoType.sans(this));
        return view;
    }


    LinearLayout column(Activity context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    LinearLayout row(Activity context) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.HORIZONTAL);
        return view;
    }

    GradientDrawable round(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(PremiumUi.dp(this, TrequoTheme.snapRadiusDp(radius)));
        return drawable;
    }

    GradientDrawable outlinedBackground(int color, int radius, int strokeColor) {
        GradientDrawable drawable = round(color, radius);
        drawable.setStroke(PremiumUi.dp(this, 1), strokeColor);
        return drawable;
    }

    GradientDrawable glassBackground(int radius) {
        // Quiet chrome: one flat surface, hairline edge, the one radius
        // ladder (10 small / 18 card). Was a TL-BR gradient at caller-chosen
        // radii (14/16/17/20) -- every tile/card/button glowed differently.
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(TrequoTheme.SURFACE);
        drawable.setCornerRadius(PremiumUi.dp(this, radius <= 14
                ? PremiumUi.RADIUS_SMALL_DP : PremiumUi.RADIUS_DP));
        drawable.setStroke(PremiumUi.dp(this, 1), TrequoTheme.BORDER);
        return drawable;
    }

    GradientDrawable gradientSurface(boolean featured) {
        // Flat, like glassBackground: the featured card is the one bright
        // moment via its content, not a three-stop surface gradient.
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(featured ? TrequoTheme.FEATURED_A : TrequoTheme.SURFACE);
        drawable.setCornerRadius(PremiumUi.dp(this, PremiumUi.RADIUS_DP));
        drawable.setStroke(PremiumUi.dp(this, 1), featured ? TrequoTheme.FEATURED_BORDER : TrequoTheme.BORDER);
        return drawable;
    }

    /** Primary actions use the selected accent as a solid surface, never a fixed-colour gradient. */
    GradientDrawable accentBackground() {
        // Accent surfaces are pills like every other action (was radius 14).
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColors(new int[]{
                TrequoButtons.blend(TrequoTheme.accent(), PremiumUi.WHITE, 0.14f),
                TrequoButtons.blend(TrequoTheme.accent(), PremiumUi.BLACK, 0.08f)});
        drawable.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        drawable.setCornerRadius(PremiumUi.dp(this, TrequoButtons.ACTION_RADIUS_DP)); // DESIGN-GATE flat
        return drawable;
    }

    boolean isPrimaryAction(String value) {
        String label = value.toLowerCase(Locale.ROOT);
        return label.startsWith("start coaching cycle")
                || label.startsWith("save and see critique")
                || label.startsWith("save response")
                || label.startsWith("save plan")
                || label.startsWith("complete cycle")
                || label.startsWith("submit practical work")
                || label.startsWith("ask coach k to assess")
                || label.startsWith("finish assessment")
                || label.startsWith("continue to ")
                || label.startsWith("continue ·")
                // DE labels (P1-07): shell chrome must not depend on EN.
                || label.startsWith("weiter")
                || label.startsWith("speichern")
                || label.startsWith("zyklus abschlie")
                || label.startsWith("coach k fragen");
    }
}
