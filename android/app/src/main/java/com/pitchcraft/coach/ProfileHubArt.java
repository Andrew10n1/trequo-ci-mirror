package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * Profile hub art helpers. Profile11 (2026-12-30): the track
 * record is a numbered plaque index, not a chart. The old
 * Progress canvas drew two bars per track with a gold bar per
 * track (gold many times below Exhibit 02, where the family
 * budget is zero), an English-only legend, caption, empty
 * line and spoken summary in both languages, mounted with no
 * plate head between the why-step drawer and More -- the last
 * cockpit surface in the family. Now each track is one plaque
 * row under the track-index plate: muted numeral, serif track
 * name, italic evidence line (ProfileDeepExhibit.trackLine,
 * EN+DE), hairline. Same stored counts, nothing scored or
 * invented, opening a lesson counts for nothing; no bars, no
 * legend, no gold, no slab/card, no green.
 *
 * Profile12 (2026-12-30): the three evidence chips under the
 * mission-map radar join the same index grammar (see
 * ProfileDeepExhibit). EvidenceIndex below replaces the boxed
 * glass chip row in ProfileHub; the chip canvas itself stays
 * for its shots test, unmounted from the family.
 */
final class ProfileHubArt {
    private ProfileHubArt() {
    }

    /** Quiet label ink (Coach K / Settings / Search pattern): muted lavender,
     *  so gold belongs to the one key value, not every section label. */
    static int labelInk() { return PremiumUi.LABEL_MUTED_LAVENDER; }

    /** Below-fold section label: sentence case as authored (a lesson-name
     *  suffix keeps its case), untracked, muted lavender, hairline under.
     *  Replaces AnalyseHubArt.groupHeader on Profile, whose kicker kept
     *  authored caps and would lowercase a mixed-case suffix whole. */
    static LinearLayout quietHeader(Context c, String label) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, TrequoTheme.space(c, 5), 0, 0);
        TextView t = EditorialUi.label(c, label, labelInk());
        t.setMaxLines(4);
        t.setPadding(0, 0, 0, TrequoTheme.space(c, 2));
        TrequoA11y.heading(t);
        box.addView(t);
        box.addView(AnalyseHubArt.rule(c));
        return box;
    }

    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class EvidenceIndex extends LinearLayout {
        EvidenceIndex(Context c,
                DashboardCompetencyModel.Model model,
                boolean german, Runnable openDetails) {
            super(c);
            setOrientation(VERTICAL);
            setTag("profile-evidence-index");
            java.util.List<DashboardCompetencyChips.Chip> chips =
                    DashboardCompetencyChips.chips(model);
            for (int i = 0; i < chips.size(); i++) {
                DashboardCompetencyChips.Chip chip = chips.get(i);
                String name = ProfileDeepExhibit
                        .evidenceIndexName(chip.label, german);
                String line = ProfileDeepExhibit
                        .evidenceIndexLine(chip.evidence, german);
                addView(row(c, i, name, line, german, openDetails));
            }
        }

        /** One plaque door: hairline, muted numeral, serif
         *  domain name, italic stored-evidence line whole
         *  (wraps at 320/XL/DE, never clipped to a third of
         *  the room), quiet arrow. One TalkBack stop; tap
         *  opens the six-domains drawer, as the chips did.
         *  No box, no coverage bar, no gold. */
        private View row(Context c, int index, String name,
                String line, boolean german,
                Runnable openDetails) {
            LinearLayout wrap = new LinearLayout(c);
            wrap.setOrientation(VERTICAL);
            wrap.setTag("profile-evidence-index-row");
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            float scale = c.getResources()
                    .getConfiguration().fontScale;
            row.setMinimumHeight(PremiumUi.dp(c,
                    ProfileDeepExhibit.plaqueRowDp(scale)));
            row.setPadding(0, PremiumUi.dp(c, 12), 0,
                    PremiumUi.dp(c, 12));
            TextView numeral = TrequoUi.text(c,
                    String.format(Locale.ROOT, "%02d", index + 1),
                    14, labelInk(), true);
            numeral.setTypeface(TrequoType.monoMedium(c));
            numeral.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(
                    PremiumUi.dp(c,
                            ProfileDeepExhibit.NUMERAL_WIDTH_DP),
                    -2));
            LinearLayout words = new LinearLayout(c);
            words.setOrientation(VERTICAL);
            TextView title = TrequoUi.text(c, name, 20,
                    TrequoTheme.TEXT, true);
            title.setTypeface(TrequoType.headline(c));
            title.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(title);
            TextView detail = EditorialUi.italic(c, line, 14,
                    TrequoTheme.TEXT_SECONDARY);
            detail.setPadding(0, PremiumUi.dp(c, 4), 0, 0);
            detail.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(detail);
            row.addView(words,
                    new LinearLayout.LayoutParams(0, -2, 1f));
            TextView arrow = TrequoUi.text(c, "\u203A", 20,
                    labelInk(), true);
            arrow.setPadding(PremiumUi.dp(c, 12), 0, 0, 0);
            arrow.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(arrow,
                    new LinearLayout.LayoutParams(-2, -2));
            wrap.addView(row);
            wrap.addView(AnalyseHubArt.rule(c));
            wrap.setClickable(true);
            TrequoA11y.buttonRole(wrap);
            wrap.setFocusable(true);
            wrap.setContentDescription(ProfileDeepExhibit
                    .evidenceIndexSpoken(name, line, german));
            if (openDetails != null) {
                wrap.setOnClickListener(v -> openDetails.run());
            }
            return wrap;
        }
    }

    // Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class Progress extends LinearLayout {
        static final int NAME_MAX_LINES = 3;

        static android.text.StaticLayout wrap(String value,
                android.text.TextPaint paint, int width, int maxLines) {
            return android.text.StaticLayout.Builder
                    .obtain(value, 0, value.length(), paint, width)
                    .setMaxLines(maxLines)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .build();
        }

        static String rowName(ProfileEvidence.Track t, int index) {
            return t.name == null || t.name.trim().isEmpty()
                    ? "Track " + (index + 1) : t.name;
        }

        static String rowCaption(ProfileEvidence.Track t) {
            return t.quizzed + " of " + t.lessons + " quizzed";
        }

        static String clip(String value, android.graphics.Paint paint, float maxWidth) {
            if (paint.measureText(value) <= maxWidth) return value;
            String ellipsis = "\u2026";
            int end = value.length();
            while (end > 0 && paint.measureText(value.substring(0, end) + ellipsis) > maxWidth) end--;
            return value.substring(0, end).trim() + ellipsis;
        }

        Progress(Context c, ProfileEvidence.Summary s) {
            this(c, s, false);
        }

        Progress(Context c, ProfileEvidence.Summary s, boolean german) {
            super(c);
            setOrientation(VERTICAL);
            setTag("profile-track-index");
            if (s.tracks.isEmpty()) {
                addView(row(c, 0,
                        ProfileDeepExhibit.trackIndexEmpty(german),
                        "", german));
                return;
            }
            for (int i = 0; i < s.tracks.size(); i++) {
                ProfileEvidence.Track t = s.tracks.get(i);
                String name = ProfileDeepExhibit.trackRowName(
                        t.name, i, german);
                String line = ProfileDeepExhibit.trackLine(
                        t.quizzed, t.lessons, t.applied,
                        t.proficient, german);
                addView(row(c, i, name, line, german));
            }
        }

        /** One plaque row: hairline, muted numeral, serif name,
         *  italic evidence line. One TalkBack stop per row,
         *  spoken as the wall label reads; record, not a door,
         *  so no chevron and no click. */
        private View row(Context c, int index, String name,
                String line, boolean german) {
            LinearLayout wrap = new LinearLayout(c);
            wrap.setOrientation(VERTICAL);
            wrap.setTag("profile-track-index-row");
            wrap.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_YES);
            wrap.setContentDescription(line.isEmpty() ? name
                    : name + ". " + line);
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            float scale = c.getResources()
                    .getConfiguration().fontScale;
            row.setMinimumHeight(PremiumUi.dp(c,
                    ProfileDeepExhibit.plaqueRowDp(scale)));
            row.setPadding(0, PremiumUi.dp(c, 12), 0,
                    PremiumUi.dp(c, 12));
            TextView numeral = TrequoUi.text(c,
                    String.format(Locale.ROOT, "%02d", index + 1),
                    14, labelInk(), true);
            numeral.setTypeface(TrequoType.monoMedium(c));
            numeral.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(
                    PremiumUi.dp(c,
                            ProfileDeepExhibit.NUMERAL_WIDTH_DP),
                    -2));
            LinearLayout words = new LinearLayout(c);
            words.setOrientation(VERTICAL);
            TextView title = TrequoUi.text(c, name, 20,
                    TrequoTheme.TEXT, true);
            title.setTypeface(TrequoType.headline(c));
            title.setMaxLines(2);
            title.setEllipsize(
                    android.text.TextUtils.TruncateAt.END);
            title.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(title);
            if (!line.isEmpty()) {
                TextView detail = EditorialUi.italic(c, line, 14,
                        TrequoTheme.TEXT_SECONDARY);
                detail.setMaxLines(3);
                detail.setEllipsize(
                        android.text.TextUtils.TruncateAt.END);
                detail.setPadding(0, PremiumUi.dp(c, 4), 0, 0);
                detail.setImportantForAccessibility(
                        IMPORTANT_FOR_ACCESSIBILITY_NO);
                words.addView(detail);
            }
            row.addView(words,
                    new LinearLayout.LayoutParams(0, -2, 1f));
            wrap.addView(row);
            wrap.addView(AnalyseHubArt.rule(c));
            return wrap;
        }
    }
}
