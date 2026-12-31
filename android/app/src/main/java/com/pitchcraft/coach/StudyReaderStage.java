package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * R2 premium Study / reader presentation system (12 Dec 2026).
 *
 * <p>The owner rejected the rendered app as text-heavy and basic. This component therefore
 * treats every Study surface as a broadcast feature rather than a document: photography or a
 * tactical diagram owns the first viewport, typography behaves as graphic design, data is a
 * scoreboard, and prose is supporting detail revealed on demand. It owns presentation only;
 * learning state, lesson logic, evidence and honesty wording remain with their existing owners.
 *
 * <p>Text budget enforced here: a kicker, a headline, one short caption and numerals may be
 * visible at rest. Longer authored text remains complete and accessible, but starts behind a
 * labelled disclosure instead of competing with the visual.
 */
final class StudyReaderStage {

    static final int CAPTION_BUDGET_CHARS = 76;
    static final int HEADLINE_BUDGET_WORDS = 14;

    private StudyReaderStage() {
    }

    // ------------------------------------------------------------------ text budget

    /** First complete clause, capped for a lower-third. Full text stays in accessibility/detail. */
    static String shortCaption(String value) {
        String text = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (text.length() <= CAPTION_BUDGET_CHARS) return text;
        int clause = -1;
        for (String mark : new String[]{". ", "; ", ": ", " — ", " – "}) {
            int at = text.indexOf(mark);
            if (at >= 24 && at <= CAPTION_BUDGET_CHARS) clause = Math.max(clause, at);
        }
        if (clause > 0) return text.substring(0, clause + 1).trim();
        int cut = text.lastIndexOf(' ', CAPTION_BUDGET_CHARS - 1);
        if (cut < 32) cut = CAPTION_BUDGET_CHARS - 1;
        return text.substring(0, cut).trim() + "…";
    }

    /**
     * True when {@code caption} merely repeats {@code problem}: equal after
     * normalising case/whitespace/trailing punctuation, or one contains the
     * other. Containment only counts for substantial text, so a short shared
     * phrase never suppresses a distinct caption. Language-agnostic, so the
     * EN and DE lesson bodies dedupe the same way.
     */
    static boolean repeatsText(String caption, String problem) {
        String a = normalizeForRepeat(caption);
        String b = normalizeForRepeat(problem);
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        String shorter = a.length() <= b.length() ? a : b;
        String longer = shorter == a ? b : a;
        return shorter.length() >= 40 && longer.contains(shorter);
    }

    private static String normalizeForRepeat(String value) {
        if (value == null) return "";
        String text = value.trim().replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
        while (!text.isEmpty()
                && ".…:;!?".indexOf(text.charAt(text.length() - 1)) >= 0) {
            text = text.substring(0, text.length() - 1).trim();
        }
        return text;
    }

    static int wordCount(String value) {
        String text = value == null ? "" : value.trim();
        return text.isEmpty() ? 0 : text.split("\\s+").length;
    }

    static boolean withinHeadlineBudget(String value) {
        return wordCount(value) <= HEADLINE_BUDGET_WORDS;
    }

    /** Longest single word; German compounds must wrap whole, never mid-word. */
    static int longestWord(String value) {
        int longest = 0;
        if (value != null) {
            for (String word : value.trim().split("\\s+")) {
                longest = Math.max(longest, word.length());
            }
        }
        return longest;
    }

    /** Cap headline size so a long German compound fits one whole-word line. */
    static float headlineSpFor(String value, float sp) {
        int longest = longestWord(value);
        if (longest > 18) return Math.min(sp, 30f);
        if (longest > 14) return Math.min(sp, 34f);
        return sp;
    }

    /** Visible words capped; the full text stays in the content description. */
    static String visibleWords(String value, int maxWords) {
        String text = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (wordCount(text) <= maxWords) return text;
        String[] words = text.split(" ");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < maxWords; i++) {
            if (i > 0) out.append(' ');
            out.append(words[i]);
        }
        return out.append("\u2026").toString();
    }

    /** Scene position in full words, EN+DE, state named not colour-only. */
    static String sceneWords(boolean german, int number, int total, boolean current) {
        String base = german ? "Szene " + number + " von " + total
                : "Scene " + number + " of " + total;
        return current ? base + (german ? ", aktuelle Szene" : ", current scene") : base;
    }

    /** Whole-word wrapping only: no hyphenation, balanced lines (DE breaks 0). */
    private static void wholeWords(TextView view) {
        view.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        view.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        view.setIncludeFontPadding(true);
    }

    // ------------------------------------------------------------------ Study cover rail

    /**
     * The catalogue as an issue masthead: three oversized numerals over pitch geometry.
     * No explanatory paragraph; labels are single words and the numbers carry the information.
     */
    static View issueRail(Context context, int tracks, int lessons, int mastered) {
        FrameLayout stage = new FrameLayout(context);
        stage.setTag("r2.study.issue-rail");
        boolean de = AppLanguage.german(context);
        stage.setBackground(fill(TrequoTheme.SURFACE_DEEP, 0, TrequoTheme.BORDER, 1));
        stage.setContentDescription(de
                ? tracks + " Wege, " + lessons + " Lektionen, " + mastered + " gemeistert"
                : tracks + " tracks, " + lessons + " lessons, " + mastered + " mastered");
        stage.addView(new PitchBackdrop(context), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout content = column(context);
        content.setPadding(PremiumUi.dp(context, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(context, PremiumUi.PAGE_PAD_DP), PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP));
        TextView kicker = label(context, de ? "Akademie \u00b7 Index" : "Academy \u00b7 Index", TrequoTheme.TEXT_MUTED);
        content.addView(kicker);

        content.addView(PremiumUi.statRow(context, new String[][]{
                {String.format(Locale.ROOT, "%02d", tracks), de ? "Wege" : "Tracks"},
                {String.valueOf(lessons), de ? "Lektionen" : "Lessons"},
                {String.valueOf(mastered), de ? "Gemeistert" : "Mastered"}}));
        content.addView(PremiumUi.momentumBar(context,
                lessons <= 0 ? 0f : mastered / (float) lessons, de ? "Fortschritt" : "Mastery"));
        stage.addView(content, new FrameLayout.LayoutParams(-1, -2));
        entrance(stage, 0);
        return stage;
    }

    /** Segmented broadcast progress: information as rhythm, not another thin generic bar. */
    static View progressSegments(Context context, int done, int total, int segments) {
        LinearLayout rail = row(context);
        rail.setTag("r2.progress-segments");
        int safeTotal = Math.max(1, total);
        int safeSegments = Math.max(4, segments);
        int filled = Math.round(safeSegments * Math.min(1f, Math.max(0f, done / (float) safeTotal)));
        for (int i = 0; i < safeSegments; i++) {
            View segment = new View(context);
            segment.setBackgroundColor(i < filled ? PremiumUi.PAPER_CREAM : PremiumUi.RAISED_LIGHT);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, PremiumUi.dp(context, i == filled - 1 ? 7 : 4), 1f);
            if (i > 0) p.leftMargin = PremiumUi.dp(context, 3);
            rail.addView(segment, p);
        }
        rail.setContentDescription(AppLanguage.german(context) ? done + " von " + total : done + " of " + total);
        return rail;
    }

    // ------------------------------------------------------------------ feature typography

    /**
     * Asymmetric magazine opener. The ghost numeral is composition, the headline is the image,
     * and the standfirst is deliberately capped visually while remaining fully accessible.
     */
    static View featureHeader(Context context, String kicker, String headline,
                              String standfirst, int number) {
        FrameLayout stage = new FrameLayout(context);
        stage.setTag("r2.feature-header");
        stage.setClipToPadding(false);

        TextView ghost = text(context, String.format(Locale.ROOT, "%02d", Math.max(0, number)),
                118, PremiumUi.PAPER_CREAM, true);
        ghost.setTypeface(TrequoType.display(context));
        ghost.setIncludeFontPadding(false);
        ghost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams ghostParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.END);
        ghostParams.topMargin = PremiumUi.dp(context, 4);
        ghostParams.rightMargin = PremiumUi.dp(context, 12);
        stage.addView(ghost, ghostParams);

        LinearLayout copy = column(context);
        copy.setPadding(0, PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(context, 54), PremiumUi.dp(context, 8));
        if (kicker != null && !kicker.trim().isEmpty()) {
            copy.addView(label(context, kicker, TrequoTheme.TEXT_MUTED));
        }
        String headlineText = headline == null ? "" : headline.trim();
        TextView title = text(context, headlineText,
                headlineSpFor(headlineText, PremiumUi.DISPLAY_SP), TrequoTheme.TEXT, true);
        title.setTypeface(TrequoType.display(context));
        title.setLineSpacing(0, .96f);
        wholeWords(title);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = PremiumUi.dp(context, TrequoTokens.SPACE_ROW_DP);
        copy.addView(title, titleParams);

        View rule = new View(context);
        rule.setBackgroundColor(PremiumUi.PAPER_CREAM);
        LinearLayout.LayoutParams ruleParams = new LinearLayout.LayoutParams(PremiumUi.dp(context, 72), PremiumUi.dp(context, 3));
        ruleParams.topMargin = PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP);
        copy.addView(rule, ruleParams);

        // A standfirst that repeats the headline (the scene caption restating
        // the problem line) is omitted; the headline already carries it once.
        if (standfirst != null && !standfirst.trim().isEmpty()
                && !repeatsText(shortCaption(standfirst), headline)
                && !repeatsText(standfirst, headline)) {
            TextView stand = EditorialUi.italic(context, visibleWords(shortCaption(standfirst), 8), 18,
                    TrequoTheme.TEXT_SECONDARY);
            stand.setLineSpacing(0, 1.18f);
            stand.setMaxLines(3);
            stand.setEllipsize(TextUtils.TruncateAt.END);
            stand.setContentDescription(standfirst.trim());
            LinearLayout.LayoutParams standParams = new LinearLayout.LayoutParams(-1, -2);
            standParams.topMargin = PremiumUi.dp(context, TrequoTokens.SPACE_BLOCK_DP);
            copy.addView(stand, standParams);
        }
        stage.addView(copy, new FrameLayout.LayoutParams(-1, -2));
        entrance(stage, 0);
        return stage;
    }

    // ------------------------------------------------------------------ scene stage

    /**
     * A scene as a television frame: diagram/animation first, ghost scene numeral behind it,
     * one broadcast lower-third caption. The full caption is retained for accessibility.
     */
    static View sceneStage(Context context, int number, int total, String caption,
                           View visual, int heightDp) {
        FrameLayout stage = new FrameLayout(context);
        stage.setTag("r2.scene-stage");
        stage.setBackground(fill(TrequoTheme.SURFACE_DEEP, 0, TrequoTheme.BORDER, 1));
        stage.setClipToPadding(false);
        boolean de = AppLanguage.german(context);
        stage.setContentDescription(sceneWords(de, number, total, false)
                + (caption == null || caption.trim().isEmpty() ? "" : ": " + caption.trim()));
        stage.addView(new PitchBackdrop(context), new FrameLayout.LayoutParams(-1, -1));

        TextView ghost = text(context, String.format(Locale.ROOT, "%02d", number), 104,
                PremiumUi.STUDY_WASH_20, true);
        ghost.setTypeface(TrequoType.display(context));
        ghost.setIncludeFontPadding(false);
        ghost.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams ghostParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.END);
        ghostParams.setMargins(0, PremiumUi.dp(context, 8), PremiumUi.dp(context, 12), 0);
        stage.addView(ghost, ghostParams);

        // Framed artwork with a mat; no visual still gets a framed caption
        // plaque, so the hero is never an empty void.
        FrameLayout frame = new FrameLayout(context);
        frame.setTag("r2.scene-visual-frame");
        frame.setBackground(fill(TrequoTheme.SURFACE, 0, PremiumUi.PAPER_CREAM, 1));
        frame.setPadding(PremiumUi.dp(context, 12), PremiumUi.dp(context, 12),
                PremiumUi.dp(context, 12), PremiumUi.dp(context, 12));
        if (visual != null) {
            frame.addView(visual, new FrameLayout.LayoutParams(-1, -1));
        } else {
            TextView plaque = text(context, visibleWords(shortCaption(caption), 10),
                    PremiumUi.BODY_SP + 4, TrequoTheme.TEXT, true);
            plaque.setTypeface(TrequoType.display(context));
            plaque.setGravity(Gravity.CENTER);
            wholeWords(plaque);
            frame.addView(plaque, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        }
        FrameLayout.LayoutParams visualParams = new FrameLayout.LayoutParams(-1, -1);
        visualParams.setMargins(PremiumUi.dp(context, 14), PremiumUi.dp(context, 34), PremiumUi.dp(context, 14), PremiumUi.dp(context, 76));
        stage.addView(frame, visualParams);

        LinearLayout lowerThird = row(context);
        lowerThird.setGravity(Gravity.CENTER_VERTICAL);
        lowerThird.setPadding(PremiumUi.dp(context, 16), PremiumUi.dp(context, 10), PremiumUi.dp(context, 16), PremiumUi.dp(context, 12));
        lowerThird.setTag("r2.scene-caption-plaque");
        lowerThird.setBackground(fill(TrequoTheme.SURFACE_DEEP, 0, TrequoTheme.BORDER, 1));
        TextView index = text(context, String.format(Locale.ROOT, "%02d/%02d", number, total),
                13, PremiumUi.PAPER_CREAM, true);
        index.setFontFeatureSettings("tnum");
        lowerThird.addView(index);
        TextView cap = text(context, visibleWords(shortCaption(caption), 10), PremiumUi.BODY_SP, TrequoTheme.TEXT, true);
        cap.setTypeface(TrequoType.display(context));
        wholeWords(cap);
        cap.setMaxLines(2);
        cap.setEllipsize(TextUtils.TruncateAt.END);
        cap.setPadding(PremiumUi.dp(context, 14), 0, 0, 0);
        lowerThird.addView(cap, new LinearLayout.LayoutParams(0, -2, 1f));
        FrameLayout.LayoutParams lowerParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        stage.addView(lowerThird, lowerParams);

        stage.setMinimumHeight(PremiumUi.dp(context, Math.max(260, heightDp)));
        entrance(stage, 40);
        return stage;
    }

    /** Horizontal scene index: numbered frames, not a contents paragraph. */
    static View sceneIndex(Context context, int total, int current, IntConsumer onSelect) {
        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setTag("r2.scene-index");
        LinearLayout rail = row(context);
        rail.setPadding(PremiumUi.dp(context, 2), PremiumUi.dp(context, 6), PremiumUi.dp(context, 2), PremiumUi.dp(context, 6));
        for (int i = 0; i < total; i++) {
            final int index = i;
            boolean active = i == current;
            TextView frame = text(context, String.format(Locale.ROOT, "%02d", i + 1),
                    active ? 24 : 16, active ? TrequoTheme.SURFACE_DEEP : TrequoTheme.TEXT_MUTED, true);
            frame.setGravity(Gravity.CENTER);
            frame.setTypeface(TrequoType.display(context));
            frame.setBackground(fill(active ? PremiumUi.PAPER_CREAM : TrequoTheme.SURFACE,
                    0, active ? PremiumUi.PAPER_CREAM : TrequoTheme.BORDER, 1));
            frame.setContentDescription(sceneWords(AppLanguage.german(context), i + 1, total, active));
            frame.setSelected(active);
            frame.setClickable(onSelect != null);
            frame.setFocusable(onSelect != null);
            TrequoA11y.buttonRole(frame);
            if (onSelect != null) frame.setOnClickListener(v -> onSelect.accept(index));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    PremiumUi.dp(context, 64), PremiumUi.dp(context, 64));
            if (i > 0) p.leftMargin = PremiumUi.dp(context, 8);
            rail.addView(frame, p);
        }
        scroll.addView(rail);
        entrance(scroll, 0);
        return scroll;
    }

    // ------------------------------------------------------------------ detail on demand

    /**
     * Authored prose as an analyst drawer. At rest: number/kicker, one short headline, plus.
     * Tap reveals the complete text in place; nothing is deleted or paraphrased.
     */
    static View detail(Context context, String kicker, String headline, String body,
                       boolean expandedInitially) {
        TextView detailBody = text(context, body == null ? "" : body.trim(), 16,
                TrequoTheme.TEXT_SECONDARY, false);
        detailBody.setTypeface(TrequoType.body(context));
        detailBody.setLineSpacing(0, 1.32f);
        return detailView(context, kicker, headline, detailBody, expandedInitially);
    }

    /** Detail drawer preserving an interactive authored view (notes/highlights) inside it. */
    static View detailView(Context context, String kicker, String headline, View bodyView,
                           boolean expandedInitially) {
        LinearLayout box = column(context);
        box.setTag("r2.detail");
        box.setBackground(fill(TrequoTheme.SURFACE, 0, TrequoTheme.BORDER, 1));
        box.setPadding(PremiumUi.dp(context, 16), PremiumUi.dp(context, 8),
                PremiumUi.dp(context, 16), PremiumUi.dp(context, 14));

        LinearLayout head = row(context);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(PremiumUi.dp(context, 64));
        LinearLayout copy = column(context);
        if (kicker != null && !kicker.trim().isEmpty()) {
            copy.addView(label(context, kicker, TrequoTheme.TEXT_MUTED));
        }
        TextView title = text(context, visibleWords(shortCaption(headline), 10),
                headlineSpFor(headline, 19f), TrequoTheme.TEXT, true);
        title.setTypeface(TrequoType.display(context));
        wholeWords(title);
        // No line cap: the drawer headline is short by contract, and an ellipsis at large
        // text sizes hides authored text (LargerTextScanTest at 1.3x).
        copy.addView(title);
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView toggle = text(context, expandedInitially ? "\u2212" : "+", 28,
                PremiumUi.PAPER_CREAM, false);
        toggle.setGravity(Gravity.CENTER);
        toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        head.addView(toggle, new LinearLayout.LayoutParams(PremiumUi.dp(context, 64), PremiumUi.dp(context, 64)));
        box.addView(head);

        View detailBody = bodyView == null ? new View(context) : bodyView;
        detailBody.setPadding(PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(context, 8), PremiumUi.dp(context, 8), PremiumUi.dp(context, 4));
        detailBody.setVisibility(expandedInitially ? View.VISIBLE : View.GONE);
        box.addView(detailBody);

        View rule = new View(context);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        box.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(context, 1) / 2)));

        // The whole drawer is the control, not the header row: the description, click and
        // focus live on the box so the revealed body is a descendant of the described view.
        final String resting = (headline == null ? "Detail" : headline.trim());
        box.setClickable(true);
        TrequoA11y.buttonRole(box);
        box.setFocusable(true);
        box.setContentDescription(box.getContext().getString(expandedInitially
                ? R.string.ui_expanded_tap_collapse_cd : R.string.ui_tap_expand_cd, resting));
        box.setOnClickListener(v -> {
            boolean show = detailBody.getVisibility() != View.VISIBLE;
            detailBody.setVisibility(show ? View.VISIBLE : View.GONE);
            toggle.setText(toggle.getContext().getString(
                    show ? R.string.lint_b_collapse_minus : R.string.lint_b_expand_plus));
            box.setContentDescription(box.getContext().getString(show
                    ? R.string.ui_expanded_tap_collapse_cd : R.string.ui_tap_expand_cd, resting));
            if (show) entrance(detailBody, 0);
        });
        return box;
    }

    /** Coaching cues as a numbered visual deck; each cue opens independently. */
    static View cueDeck(Context context, List<String> cues) {
        LinearLayout deck = column(context);
        deck.setTag("r2.cue-deck");
        if (cues == null) return deck;
        for (int i = 0; i < cues.size(); i++) {
            String cue = cues.get(i) == null ? "" : cues.get(i).trim();
            if (cue.isEmpty()) continue;
            deck.addView(detail(context, (AppLanguage.german(context) ? "Hinweis " : "Cue ") + String.format(Locale.ROOT, "%02d", i + 1),
                    cue, cue, i == 0));
        }
        return deck;
    }

    // ------------------------------------------------------------------ spread / scoreboard

    /** Understand / Try / Check as broadcast chapters, not three generic segmented buttons. */
    static View modeRail(Context context, String[] labels, int active, IntConsumer onSelect) {
        LinearLayout rail = row(context);
        rail.setTag("r2.mode-rail");
        rail.setGravity(Gravity.BOTTOM);
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            boolean selected = i == active;
            LinearLayout chapter = column(context);
            chapter.setPadding(PremiumUi.dp(context, 2), PremiumUi.dp(context, 10), PremiumUi.dp(context, 8), PremiumUi.dp(context, 8));
            TextView number = text(context, String.format(Locale.ROOT, "%02d", i + 1),
                    selected ? 30 : 18, selected ? PremiumUi.PAPER_CREAM : TrequoTheme.TEXT_MUTED, true);
            number.setTypeface(TrequoType.display(context));
            number.setIncludeFontPadding(false);
            chapter.addView(number);
            TextView label = label(context, labels[i],
                    selected ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED);
            wholeWords(label);
            chapter.addView(label);
            View underline = new View(context);
            underline.setBackgroundColor(selected ? PremiumUi.PAPER_CREAM : TrequoTheme.BORDER);
            LinearLayout.LayoutParams underlineParams = new LinearLayout.LayoutParams(-1,
                    PremiumUi.dp(context, selected ? 3 : 1));
            underlineParams.topMargin = PremiumUi.dp(context, 8);
            chapter.addView(underline, underlineParams);
            chapter.setClickable(true);
            TrequoA11y.buttonRole(chapter);
            chapter.setFocusable(true);
            chapter.setMinimumHeight(PremiumUi.dp(context, 64));
            chapter.setContentDescription(labels[i] + (selected ? (AppLanguage.german(context) ? ", ausgew\u00e4hlt" : ", selected") : ""));
            chapter.setSelected(selected);
            chapter.setOnClickListener(v -> onSelect.accept(mode));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) p.leftMargin = PremiumUi.dp(context, 12);
            rail.addView(chapter, p);
        }
        entrance(rail, 0);
        return rail;
    }

    /** Evidence as a match scoreboard: giant fraction, segmented progress, one state line. */
    static View scoreboard(Context context, String label, int value, int total, String state) {
        FrameLayout stage = new FrameLayout(context);
        stage.setTag("r2.scoreboard");
        stage.setBackground(fill(TrequoTheme.SURFACE_DEEP, 0, TrequoTheme.BORDER, 1));
        stage.addView(new PitchBackdrop(context), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout content = column(context);
        content.setPadding(PremiumUi.dp(context, 20), PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP), PremiumUi.dp(context, 20), PremiumUi.dp(context, TrequoTokens.CARD_PAD_DP));
        content.addView(label(context, label, TrequoTheme.TEXT_MUTED));
        LinearLayout score = row(context);
        score.setGravity(Gravity.BOTTOM);
        TextView fraction = text(context, value + " / " + total, PremiumUi.NUMERAL_SP + 14, TrequoTheme.TEXT, true);
        fraction.setTypeface(TrequoType.display(context));
        fraction.setIncludeFontPadding(false);
        fraction.setFontFeatureSettings("tnum");
        score.addView(fraction);
        if (state != null && !state.trim().isEmpty()) {
            TextView stateView = EditorialUi.italic(context, shortCaption(state), 16,
                    TrequoTheme.TEXT_SECONDARY);
            stateView.setPadding(PremiumUi.dp(context, 16), 0, 0, PremiumUi.dp(context, 8));
            stateView.setMaxLines(2);
            stateView.setEllipsize(TextUtils.TruncateAt.END);
            stateView.setContentDescription(state.trim());
            score.addView(stateView, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        LinearLayout.LayoutParams scoreParams = new LinearLayout.LayoutParams(-1, -2);
        scoreParams.topMargin = PremiumUi.dp(context, 8);
        content.addView(score, scoreParams);
        content.addView(progressSegments(context, value, Math.max(1, total), 18), spaced(context, 14, 0));
        stage.addView(content, new FrameLayout.LayoutParams(-1, -2));
        stage.setContentDescription(label + ": " + value
                + (AppLanguage.german(context) ? " von " : " of ") + total
                + (state == null || state.trim().isEmpty() ? "" : ". " + state.trim()));
        entrance(stage, 0);
        return stage;
    }

    // ------------------------------------------------------------------ motion / primitives

    static void entrance(View view, long delayMs) {
        if (view == null || TrequoTheme.reduceMotion(view.getContext())) return;
        view.setAlpha(0f);
        view.setTranslationY(PremiumUi.dp(view.getContext(), 28));
        view.setScaleX(.985f);
        view.setScaleY(.985f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(Math.max(0, delayMs))
                .setDuration(TrequoTheme.MOTION_PAGE_MS)
                .start();
    }

    private static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    private static TextView text(Context context, String value, float sp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value == null ? "" : value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private static TextView label(Context context, String value, int color) {
        // Quiet label grammar: sentence case, untracked (was tracked caps).
        TextView view = text(context, PremiumUi.sentenceCase(value), 11, color, true);
        view.setLetterSpacing(0f);
        wholeWords(view);
        return view;
    }

    private static GradientDrawable fill(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radiusDp);
        if (strokeDp > 0) drawable.setStroke(strokeDp, strokeColor);
        return drawable;
    }

    private static LinearLayout.LayoutParams spaced(Context context, int topDp, int bottomDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(context, topDp);
        p.bottomMargin = PremiumUi.dp(context, bottomDp);
        return p;
    }


    /**
     * Layered purple depth with restrained pitch geometry. This is atmosphere behind real
     * photography/diagrams, never a substitute for either.
     */
    private static final class PitchBackdrop extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private android.graphics.Shader bgShader;
        private android.graphics.Shader shadeShader;

        PitchBackdrop(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            bgShader = new LinearGradient(0, 0, w, h,
                    new int[]{PremiumUi.RAISED, TrequoTheme.BG, PremiumUi.STUDY_PITCH_EDGE},
                    new float[]{0f, .68f, 1f}, Shader.TileMode.CLAMP);
            shadeShader = new LinearGradient(0, h * .45f, 0, h,
                    android.graphics.Color.TRANSPARENT, PremiumUi.DEEP_70, Shader.TileMode.CLAMP);
        }

    private final Path drawScratch_scan = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(bgShader);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, PremiumUi.dp(getContext(), 1)));
            paint.setColor(PremiumUi.PITCH_LINE_18);
            float inset = PremiumUi.dp(getContext(), 18);
            canvas.drawRect(inset, inset, w - inset, h - inset, paint);
            canvas.drawLine(w / 2f, inset, w / 2f, h - inset, paint);
            canvas.drawCircle(w / 2f, h / 2f, Math.min(w, h) * .18f, paint);
            canvas.drawRect(inset, h * .28f, w * .18f, h * .72f, paint);
            canvas.drawRect(w * .82f, h * .28f, w - inset, h * .72f, paint);

            paint.setColor(PremiumUi.PITCH_LINE_18);
            paint.setStrokeWidth(Math.max(1f, PremiumUi.dp(getContext(), 2)));
            Path scan = drawScratch_scan; scan.reset();
            scan.moveTo(w * .08f, h);
            scan.lineTo(w * .72f, 0);
            canvas.drawPath(scan, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(shadeShader);
            canvas.drawRect(0, h * .45f, w, h, paint);
            paint.setShader(null);
        }
    }
}
