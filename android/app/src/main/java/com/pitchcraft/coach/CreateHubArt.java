package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Art direction for the Create hub (mandate rows 1, 4, 20): one focal "session plan" strip. It draws only what the saved
 * session holds: one segment per block, width proportional to its minutes, over a faint pitch plan. With no blocks it
 * shows an empty plan outline, not invented content. Header, groups and rows reuse the Analyse hub helpers.
 */
final class CreateHubArt {
    private CreateHubArt() {
    }

    /** Segment widths as fractions of the strip (sum 1). Blocks with no minutes count as 1 so they stay visible. */
    static float[] fractions(JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        float[] f = new float[n];
        float total = 0f;
        for (int i = 0; i < n; i++) {
            JSONObject b = blocks.optJSONObject(i);
            f[i] = Math.max(1, b == null ? 0 : b.optInt("minutes"));
            total += f[i];
        }
        for (int i = 0; i < n; i++) f[i] = total == 0f ? 0f : f[i] / total;
        return f;
    }

    /** Returns a new array with block i swapped with its neighbour (delta -1 or 1). Out-of-range moves return a copy. */
    static JSONArray move(JSONArray blocks, int i, int delta) {
        int n = blocks.length();
        int j = i + delta;
        JSONArray out = new JSONArray();
        for (int k = 0; k < n; k++) out.put(blocks.opt(k));
        if (i < 0 || j < 0 || i >= n || j >= n) return out;
        try {
            out.put(i, blocks.opt(j));
            out.put(j, blocks.opt(i));
        } catch (org.json.JSONException ignored) { /* Indices bounds-checked above; on failure the unswapped copy is returned. */ }
        return out;
    }

    /** Copy of the blocks with an optional library drill id set on block i (null or empty clears it). Other keys are kept. */
    static JSONArray setDrill(JSONArray blocks, int i, String drillId) {
        JSONArray out = new JSONArray();
        for (int k = 0; k < blocks.length(); k++) {
            Object o = blocks.opt(k);
            if (k == i && o instanceof JSONObject) {
                try {
                    JSONObject copy = new JSONObject(o.toString());
                    if (drillId == null || drillId.isEmpty()) copy.remove("drillId"); else copy.put("drillId", drillId);
                    out.put(copy);
                    continue;
                } catch (org.json.JSONException ignored) { /* Copy failed: fall through and keep the original block unchanged. */ }
            }
            out.put(o);
        }
        return out;
    }

/** Returns a new array without block i. An invalid index returns a copy. */
    static JSONArray remove(JSONArray blocks, int i) {
        JSONArray out = new JSONArray();
        for (int k = 0; k < blocks.length(); k++) if (k != i) out.put(blocks.opt(k));
        return out;
    }

    static int totalMinutes(JSONArray blocks) {
        int t = 0;
        for (int i = 0; blocks != null && i < blocks.length(); i++) {
            JSONObject b = blocks.optJSONObject(i);
            if (b != null) t += b.optInt("minutes");
        }
        return t;
    }

    static String summary(JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        if (n == 0) return "No session planned yet. Your blocks appear here as rows.";
        return n + (n == 1 ? " block, " : " blocks, ") + totalMinutes(blocks) + " minutes in total. Each row is sized by its minutes.";
    }

    /** Localized spoken summary (pure EN helper above stays for
     *  unit pins; the room speaks the chosen language). */
    static String summary(Context c, JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        if (n == 0) return c.getString(R.string.create_lead_summary_empty);
        // Spoken whole (iteration 11): the plaque hid its rows
        // behind a count, so TalkBack heard "4 blocks, 70
        // minutes" and never the plan. Every block now speaks
        // name, minutes and start, EN+DE, in row order.
        StringBuilder out = new StringBuilder(c.getResources()
                .getQuantityString(R.plurals.create_lead_summary,
                        n, n, totalMinutes(blocks)));
        int[] start = starts(blocks);
        for (int i = 0; i < n; i++) {
            JSONObject b = blocks.optJSONObject(i);
            if (b == null) continue;
            String name = b.optString("name").trim();
            out.append(" ").append(c.getResources().getQuantityString(
                    R.plurals.create_lead_block_spoken, b.optInt("minutes"), i + 1,
                    name.isEmpty() ? c.getString(
                            R.string.create_lead_block_fallback, i + 1)
                            : name,
                    b.optInt("minutes"), start[i]));
            String focus = b.optString("focus").trim();
            if (!focus.isEmpty()) out.append(" ").append(focus).append(".");
        }
        return out.toString();
    }

    /** Most blocks listed as ruled rows in the lead; the rest are counted. */
    static final int MAX_ROWS = 4;
    static final String LEAD_TAG = "create-lead";
    static final String ROW_TAG = "create-lead-row";

    /** Start minute of each block: the running total of the blocks before it. Blocks with no minutes add 0. */
    static int[] starts(JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        int[] out = new int[n];
        int t = 0;
        for (int i = 0; i < n; i++) {
            out[i] = t;
            JSONObject b = blocks.optJSONObject(i);
            if (b != null) t += b.optInt("minutes");
        }
        return out;
    }

    /** Number of blocks not listed in the lead rows. */
    static int hiddenCount(JSONArray blocks) {
        int n = blocks == null ? 0 : blocks.length();
        return Math.max(0, n - MAX_ROWS);
    }

    /**
     * Lead composition for Create: the saved session as one focal panel. A faint pitch plan sits behind a display total, a strip
     * of segments sized by minutes, and a ruled list of the first blocks (start minute, name, minutes). Draws only session.blocks.
     * With no blocks it says "No session yet" over the empty plan. Tapping it runs onOpen (the session page). Not compiled or run when written.
     */
    static final class Focal extends LinearLayout {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        Focal(Context c) { this(c, new org.json.JSONArray()); }

        Focal(Context c, JSONArray blocks) {
            this(c, blocks, null);
        }

        Focal(Context c, JSONArray blocks, Runnable onOpen) {
            super(c);
            setTag(LEAD_TAG);
            setOrientation(VERTICAL);
            setWillNotDraw(false);
            float d = c.getResources().getDisplayMetrics().density;
            // Exhibit plaque, not a boxed focal panel: hairline top
            // on the room ground, no surface fill, no pitch outline.
            setPadding(0, Math.round(16 * d), 0, Math.round(16 * d));
            View rule = new View(c);
            rule.setBackgroundColor(PremiumUi.HAIRLINE);
            rule.setImportantForAccessibility(
                    IMPORTANT_FOR_ACCESSIBILITY_NO);
            LayoutParams ruleLp = new LayoutParams(-1,
                    Math.max(1, Math.round(d)));
            ruleLp.bottomMargin = Math.round(16 * d);
            addView(rule, ruleLp);
            int n = blocks == null ? 0 : blocks.length();
            int total = totalMinutes(blocks);
            // Quiet sentence-case mono label, untracked (was caps residue).
            TextView label = CreateStudiosUi.label(c,
                    c.getString(R.string.create_lead_label), TrequoTheme.TEXT_MUTED);
            addView(label);
            if (n == 0) {
                // Empty plan hangs the empty frame (iteration
                // 20): a void with words was the hero-void
                // failure in miniature.
                LinearLayout emptyRow = new LinearLayout(c);
                emptyRow.setOrientation(HORIZONTAL);
                emptyRow.setGravity(Gravity.TOP);
                emptyRow.setPadding(0, Math.round(10 * d), 0,
                        Math.round(14 * d));
                CreateBentoView.CataloguePainting painting =
                        new CreateBentoView.CataloguePainting(c, "gap");
                painting.setTag("create-detail-lead-empty");
                LayoutParams paintLp = new LayoutParams(
                        PremiumUi.dp(c, CreateBentoView.CATALOGUE_W_DP),
                        PremiumUi.dp(c, CreateBentoView.CATALOGUE_H_DP));
                paintLp.setMarginEnd(Math.round(16 * d));
                emptyRow.addView(painting, paintLp);
                LinearLayout emptyCopy = new LinearLayout(c);
                emptyCopy.setOrientation(VERTICAL);
                TextView empty = TrequoUi.text(c, c.getString(R.string.create_lead_empty), TrequoTheme.TEXT_DISPLAY, TrequoTheme.TEXT, true);
                empty.setEllipsize(null);
                empty.setSingleLine(false);
                empty.setHyphenationFrequency(
                        android.text.Layout.HYPHENATION_FREQUENCY_NONE);
                empty.setTypeface(TrequoType.display(c));
                empty.setIncludeFontPadding(false);
                emptyCopy.addView(empty);
                TextView hint = TrequoUi.text(c, c.getString(R.string.create_lead_hint),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                hint.setEllipsize(null);
                hint.setPadding(0, Math.round(6 * d), 0, 0);
                emptyCopy.addView(hint);
                emptyRow.addView(emptyCopy, new LayoutParams(0, -2, 1));
                addView(emptyRow);
            } else {
                // Total over its unit (iteration 9): the unit
                // squeezed beside the giant numeral at 320dp.
                LinearLayout top = new LinearLayout(c);
                top.setOrientation(VERTICAL);
                top.setPadding(0, Math.round(6 * d), 0, Math.round(14 * d));
                TextView num = TrequoUi.text(c, String.valueOf(total), 56, TrequoTheme.TEXT, true);
                num.setTypeface(TrequoType.display(c));
                num.setIncludeFontPadding(false);
                top.addView(num);
                TextView unit = TrequoUi.text(c, c.getResources().getQuantityString(
                                R.plurals.create_lead_unit, n, n),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                unit.setEllipsize(null);
                unit.setPadding(0, Math.round(4 * d), 0, 0);
                top.addView(unit);
                addView(top);
            }
            // No sideways strip + squeezed under-labels
            // (iteration 9): the plan already stands as the
            // stacked route index on this page; the strip
            // duplicated it in a second, sideways genre and
            // its labels wrapped inside narrow shares.
            float[] frac = fractions(blocks);
            int[] start = starts(blocks);
            // Every block listed (iteration 9): capping at
            // four rows hid the rest of the coach's plan
            // behind a count. The index is the plan.
            for (int i = 0; i < n; i++) {
                JSONObject b = blocks.optJSONObject(i);
                if (b == null) continue;
                LinearLayout row = new LinearLayout(c);
                row.setTag(ROW_TAG);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(Math.round(56 * d)); // plaque floor, was 44dp
                // Detail gallery (iteration 20): plan rows
                // hang each block's own work over its numeral,
                // the hub catalogue grammar in room 02.
                LinearLayout idxCol = new LinearLayout(c);
                idxCol.setOrientation(VERTICAL);
                CreateBentoView.CataloguePainting painting =
                        new CreateBentoView.CataloguePainting(c,
                                CreateBentoView.detailKind(
                                        b.optString("name"),
                                        b.optString("focus")));
                painting.setTag("create-detail-lead-" + i);
                idxCol.addView(painting, new LayoutParams(
                        PremiumUi.dp(c, CreateBentoView.CATALOGUE_W_DP),
                        PremiumUi.dp(c, CreateBentoView.CATALOGUE_H_DP)));
                TextView idx = TrequoUi.text(c, String.format(Locale.ROOT, "%02d", i + 1), 18, TrequoTheme.TEXT_MUTED, true);
                idx.setTypeface(TrequoType.display(c));
                idx.setIncludeFontPadding(false);
                idx.setPadding(0, Math.round(4 * d), 0, 0);
                idxCol.addView(idx);
                LayoutParams idxLp = new LayoutParams(
                        PremiumUi.dp(c, CreateBentoView.CATALOGUE_W_DP), -2);
                idxLp.setMarginEnd(Math.round(16 * d));
                row.addView(idxCol, idxLp);
                String name = b.optString("name").trim();
                TextView nm = TrequoUi.text(c, name.isEmpty()
                                ? c.getString(R.string.create_lead_block_fallback, i + 1) : name,
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true);
                nm.setTypeface(TrequoType.display(c));
                // Wrap whole: a long German block name at 320dp/XL
                // is the plan, not a truncation candidate.
                nm.setEllipsize(null);
                nm.setSingleLine(false);
                nm.setHyphenationFrequency(
                        android.text.Layout.HYPHENATION_FREQUENCY_NONE);
                // Name over its minutes (iteration 8): the
                // right-hand minutes column squeezed long
                // German block names at 320dp/XL.
                LinearLayout nameCol = new LinearLayout(c);
                nameCol.setOrientation(VERTICAL);
                nameCol.addView(nm);
                TextView mins = TrequoUi.text(c, c.getString(
                                R.string.create_lead_from_min, start[i], b.optInt("minutes")),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
                mins.setEllipsize(null);
                mins.setPadding(0, Math.round(2 * d), 0, 0);
                nameCol.addView(mins);
                // Focus stands on the row (iteration 11): it was
                // stored on every block and thrown away here, so
                // the plan plaque named chapters without saying
                // what any of them trains.
                String focus = b.optString("focus").trim();
                if (!focus.isEmpty()) {
                    TextView focusView = TrequoUi.text(c, focus,
                            TrequoTheme.TEXT_CAPTION,
                            TrequoTheme.TEXT_MUTED, false);
                    focusView.setEllipsize(null);
                    focusView.setPadding(0, Math.round(2 * d), 0, 0);
                    nameCol.addView(focusView);
                }
                // Proportion as a track under the copy, sized
                // by this block's share of the session.
                LinearLayout track = new LinearLayout(c);
                track.setOrientation(HORIZONTAL);
                View fill = new View(c);
                fill.setBackgroundColor(TrequoTheme.TEXT_MUTED);
                float fillShare = i < frac.length
                        ? Math.max(0.02f, Math.min(1f, frac[i])) : 0.02f;
                track.addView(fill, new LayoutParams(
                        0, Math.round(6 * d), fillShare));
                if (fillShare < 1f) {
                    track.addView(new View(c), new LayoutParams(
                            0, Math.round(6 * d), 1f - fillShare));
                }
                LayoutParams trackLp = new LayoutParams(-1, -2);
                trackLp.topMargin = Math.round(8 * d);
                nameCol.addView(track, trackLp);
                row.addView(nameCol, new LayoutParams(0, -2, 1));
                row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                View rowRule = new View(c);
                rowRule.setBackgroundColor(TrequoTheme.BORDER);
                if (i == 0) {
                    View top0 = new View(c);
                    top0.setBackgroundColor(TrequoTheme.BORDER);
                    LayoutParams lp0 = new LayoutParams(-1, Math.max(1, Math.round(d / 2)));
                    lp0.topMargin = Math.round(12 * d);
                    addView(top0, lp0);
                }
                addView(row);
                addView(rowRule, new LayoutParams(-1, Math.max(1, Math.round(d / 2))));
            }
            // One TalkBack stop for the whole plaque: label,
            // total, strip, rows and overflow are the words the
            // summary speaks; children are not separate stops.
            for (int i = 0; i < getChildCount(); i++) {
                getChildAt(i).setImportantForAccessibility(
                        IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
            setFocusable(true);
            setContentDescription(summary(c, blocks) + (onOpen == null ? ""
                    : c.getString(R.string.create_lead_opens_session)));
            if (onOpen != null) {
                setClickable(true);
                TrequoA11y.buttonRole(this);
                setFocusable(true);
                setOnClickListener(v -> onOpen.run());
                TrequoTheme.pressFeedback(this);
            }
        }

        // No pitch outline behind the plaque (whole-family
        // redesign): the strip and ruled rows carry the plan.
    }

    /** A minutes label is drawn only when it fits with 6dp clear on each side of the segment; a narrow segment shows no label. */
    static boolean labelFits(float textWidth, float segmentWidth, float density) {
        return textWidth + 12 * density <= segmentWidth;
    }

    /** Segment strip: one segment per block, width proportional to minutes; a dashed baseline when empty. */
    static final class Strip extends View {
        private final JSONArray blocks;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        Strip(Context c) { this(c, new org.json.JSONArray()); }

        private final android.graphics.DashPathEffect emptyDash;

        Strip(Context c, JSONArray blocks) {
            super(c);
            float dashD = c.getResources().getDisplayMetrics().density;
            emptyDash = new android.graphics.DashPathEffect(new float[]{6 * dashD, 6 * dashD}, 0);
            this.blocks = blocks;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

    private final Paint drawScratch_label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF drawScratch_r = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth(), h = getHeight(), gap = 3 * d;
            float[] f = fractions(blocks);
            if (f.length == 0) {
                // Empty plan: a dashed baseline with end ticks. No box, so it cannot read as a field or button.
                p.setStyle(Paint.Style.STROKE);
                p.setColor(TrequoTheme.TEXT_MUTED);
                p.setStrokeWidth(1.5f * d);
                p.setPathEffect(emptyDash);
                c.drawLine(0, h / 2f, w, h / 2f, p);
                p.setPathEffect(null);
                c.drawLine(1 * d, h / 2f - 6 * d, 1 * d, h / 2f + 6 * d, p);
                c.drawLine(w - 1 * d, h / 2f - 6 * d, w - 1 * d, h / 2f + 6 * d, p);
                return;
            }
            p.setStyle(Paint.Style.FILL);
            float x = 0;
            // Muted violet segments; gold is not spent per block.
            int[] ramp = {PremiumUi.HAIRLINE, TrequoTheme.TEXT_MUTED};
            for (int i = 0; i < f.length; i++) {
                float segW = f[i] * w;
                RectF r = drawScratch_r; r.set(x, 0, x + segW - (i < f.length - 1 ? gap : 0f), h);
                p.setColor(ramp[i % ramp.length]);
                c.drawRect(r, p); // square segment, one-piece grammar
                x += segW;
            }
        }
    }
}
