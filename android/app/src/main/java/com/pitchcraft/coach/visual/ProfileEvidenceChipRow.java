package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * Profile evidence chips with word-safe text.
 *
 * <p>The older chip row let Android wrap a caption at any character, so at 1.3 font scale a domain such as
 * "Age-Appropriate" became "Age-App / ropriate" in a one-third-width cell. This component draws each caption on a
 * single line and shortens it only at a real word boundary (space, hyphen or slash), then adds an ellipsis. A word is
 * therefore never split at a space, hyphen or slash; only a single word wider than its cell is cut by character, and
 * that cut is marked with an ellipsis. No caption is cut off unmarked, and every value stays the caller's stored
 * evidence: no score, grade or inferred mastery is introduced.</p>
 *
 * <p>Wired into ProfileHub as the Profile lead row (tag {@code dashboard-competency-chips}); it is the single row
 * that replaces the old three-cell chip group.</p>
 *
 * <p>Magazine (Lane F, 3 Dec 2026): chips are glass regions with gold labels, rules and coverage
 * bars — gold is the restrained editorial accent for evidence markers. The word-safe clip
 * contract below is unchanged.</p>
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
public final class ProfileEvidenceChipRow extends View {
    /** One chip: a short label, one stored observation and the coverage bar fraction (0..1). */
    public static final class Chip {
        public final String label;
        public final String evidence;
        public final float coverage;

        public Chip(String label, String evidence, float coverage) {
            this.label = label == null ? "" : label;
            this.evidence = evidence == null ? "" : evidence;
            this.coverage = Math.max(0f, Math.min(1f, coverage));
        }
    }

    public interface OnChipListener {
        void onChip(int index);
    }

    private final List<Chip> chips = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private OnChipListener listener;
    private int pressed = -1;
    private final AccessibilityNodeProvider a11yProvider;

    public ProfileEvidenceChipRow(Context c, List<Chip> chips, OnChipListener listener) {
        super(c);
        if (chips != null) this.chips.addAll(chips);
        this.listener = listener;
        setClickable(true);
        // Composite canvas: one drawn row, several chips — TalkBack gets a
        // virtual descendant per chip (its label + stored evidence, the
        // coverage bar in words) instead of one Button for the whole row.
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        StringBuilder spoken = new StringBuilder("Evidence chips. ");
        for (Chip chip : this.chips) spoken.append(chip.label).append(": ").append(chip.evidence).append(". ");
        setContentDescription(spoken.toString());
    }

    public void setOnChipListener(OnChipListener listener) {
        this.listener = listener;
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    /**
     * One virtual button per drawn chip, in row order, bounds exactly the
     * drawn chip box. The label is the chip's own label and stored
     * evidence (never clipped the way the drawn caption may be) plus the
     * coverage bar as a percentage — the bar is drawn, so it is spoken.
     * Activation runs the same onChip(index) a tap on that chip runs.
     */
    private List<CompositeA11y.Item> a11yItems() {
        List<CompositeA11y.Item> out = new ArrayList<>();
        float column = columnWidth();
        for (int i = 0; i < chips.size(); i++) {
            final int index = i;
            Chip chip = chips.get(i);
            float left = i * (column + PremiumUi.dpFloat(getContext(), 8));
            Rect bounds = new Rect(Math.round(left), Math.round(PremiumUi.dpFloat(getContext(), 2)),
                    Math.round(left + column), Math.round(getHeight() - PremiumUi.dpFloat(getContext(), 2)));
            String label = chip.label + ": " + chip.evidence
                    + ". Coverage " + Math.round(chip.coverage * 100f) + " percent";
            out.add(CompositeA11y.Item.button(label, bounds,
                    () -> { if (listener != null) listener.onChip(index); }));
        }
        return out;
    }

    /**
     * Same three real domains and the same stored observation as the existing chip row, in the new word-safe view.
     * This is the only adapter a caller needs; wiring is a single replacement of the old chip-view call.
     */
    public static ProfileEvidenceChipRow fromModel(Context c, DashboardCompetencyModel.Model model, OnChipListener listener) {
        List<Chip> chips = new ArrayList<>();
        for (DashboardCompetencyChips.Chip old : DashboardCompetencyChips.chips(model)) {
            chips.add(new Chip(old.label, old.evidence, old.coverage));
        }
        return new ProfileEvidenceChipRow(c, chips, listener);
    }

    /** How many chips this row draws. */
    public int chipCount() {
        return chips.size();
    }

    /** Public for JVM render tests: the caption lines drawn in chip {@code index}, joined by " / ". */
    public String drawnCaption(int index) {
        return joinLines(drawnLines(index));
    }

    /** Public for JVM render tests: the exact word-safe caption lines drawn in chip {@code index}. */
    public java.util.List<String> drawnLines(int index) {
        if (index < 0 || index >= chips.size()) return new ArrayList<>();
        float column = columnWidth();
        if (column <= 0) return java.util.Collections.singletonList(chips.get(index).evidence);
        TextPaintHolder holder = textPaint(TrequoTheme.TEXT_CAPTION, false);
        // 12dp insets, not 8dp (10/10 polish, 4 Dec 2026): onDraw starts the caption at left + 12dp
        // and the coverage bar ends 12dp from the right edge, so the wrap width must match —
        // measured wider, a caption could run 8dp into the cell's right padding.
        return wordLines(chips.get(index).evidence, holder.paint, column - 2 * PremiumUi.dpFloat(getContext(), 12), 2);
    }

    private static String joinLines(java.util.List<String> lines) {
        StringBuilder out = new StringBuilder();
        for (String line : lines) {
            if (out.length() > 0) out.append(" / ");
            out.append(line);
        }
        return out.toString();
    }

    /** Wrap at spaces, hyphens and slashes only; the last line is ellipsized at a word boundary if it still overflows. */
    public static java.util.List<String> wordLines(String text, Paint paint, float maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.trim().isEmpty() || paint == null || maxWidth <= 0) return lines;
        String remaining = text.trim();
        for (int line = 0; line < maxLines && !remaining.isEmpty(); line++) {
            if (paint.measureText(remaining) <= maxWidth) {
                lines.add(remaining);
                return lines;
            }
            int cut = 0;
            for (int i = 0; i < remaining.length(); i++) {
                char ch = remaining.charAt(i);
                if (!Character.isWhitespace(ch) && ch != '-' && ch != '/') continue;
                boolean joiner = ch == '-' || ch == '/';
                String candidate = remaining.substring(0, joiner ? i + 1 : i).trim();
                if (candidate.isEmpty() || paint.measureText(candidate) > maxWidth) break;
                cut = joiner ? i + 1 : i;
            }
            if (cut == 0 || line == maxLines - 1) {
                lines.add(lastLine(remaining, paint, maxWidth));
                return lines;
            }
            lines.add(remaining.substring(0, cut).trim());
            remaining = remaining.substring(cut).trim();
        }
        return lines;
    }

    /**
     * The last caption line. When the first word fits but not with an ellipsis after it, the whole word is drawn
     * rather than clipping it by character (the 12dp insets of 154d2434 made "Appropriat\u2026" at 1.3x).
     */
    private static String lastLine(String remaining, Paint paint, float maxWidth) {
        int end = 0;
        while (end < remaining.length()) {
            char ch = remaining.charAt(end);
            if (Character.isWhitespace(ch)) break;
            end++;
            if (ch == '-' || ch == '/') break;
        }
        String first = remaining.substring(0, end).trim();
        if (!first.isEmpty() && first.length() < remaining.length()
                && paint.measureText(first + "\u2026") > maxWidth && paint.measureText(first) <= maxWidth) {
            return first;
        }
        return wordSafeClip(remaining, paint, maxWidth);
    }

    /**
     * Shorten only at a real word boundary. Returns the original text when it fits; otherwise the longest prefix that
     * ends on a space, hyphen or slash, followed by an ellipsis. A single unbreakable word is clipped by character and
     * ellipsized, but no hyphen or partial suffix is invented.
     */
    public static String wordSafeClip(String text, Paint paint, float maxWidth) {
        if (text == null || text.isEmpty()) return "";
        if (paint == null || maxWidth <= 0) return text;
        String ellipsis = "\u2026";
        if (paint.measureText(text) <= maxWidth) return text;
        float available = maxWidth - paint.measureText(ellipsis);
        if (available <= 0) return ellipsis;
        int boundary = -1;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (!Character.isWhitespace(ch) && ch != '-' && ch != '/') continue;
            boolean joiner = ch == '-' || ch == '/';
            String candidate = text.substring(0, joiner ? i + 1 : i).trim();
            if (candidate.isEmpty()) continue;
            if (paint.measureText(candidate) > available) break;
            boundary = joiner ? i + 1 : i;
        }
        if (boundary > 0) return text.substring(0, boundary).trim() + ellipsis;
        int end = 0;
        while (end < text.length() && paint.measureText(text.substring(0, end + 1)) <= available) end++;
        return text.substring(0, end).trim() + ellipsis;
    }


    private float sp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }

    /** Font-scale excess over 1.0, clamped: 0 at the design point, 1 at XL. */
    private float fontExtra() {
        float scale = getResources().getConfiguration().fontScale;
        return Math.max(0f, Math.min(1f, scale - 1f));
    }

    /** Row height (dp): 112 at 1.0x, growing with font scale so the doubled
     *  XL label/caption text keeps its own lines above the coverage bar
     *  instead of overlapping inside a fixed 112dp canvas. Pure. */
    static int rowHeightDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return 112 + Math.round(64f * extra);
    }

    private float columnWidth() {
        int n = Math.max(1, chips.size());
        return (getWidth() - PremiumUi.dpFloat(getContext(), 8) * (n - 1)) / n;
    }

    private static final class TextPaintHolder {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    }

    private TextPaintHolder textPaint(float sizeSp, boolean bold) {
        TextPaintHolder holder = new TextPaintHolder();
        holder.paint.setColor(TrequoTheme.TEXT);
        holder.paint.setTextSize(sp(sizeSp));
        holder.paint.setTypeface(bold ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
        return holder;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int desired = Math.round(PremiumUi.dpFloat(getContext(),
                rowHeightDp(getResources().getConfiguration().fontScale)));
        int height;
        switch (MeasureSpec.getMode(heightSpec)) {
            case MeasureSpec.EXACTLY: height = MeasureSpec.getSize(heightSpec); break;
            case MeasureSpec.AT_MOST: height = Math.min(desired, MeasureSpec.getSize(heightSpec)); break;
            default: height = desired; break;
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = chips.size();
        if (n == 0) return;
        float column = columnWidth();
        float top = PremiumUi.dpFloat(getContext(), 2), bottom = getHeight() - PremiumUi.dpFloat(getContext(), 2);
        for (int i = 0; i < n; i++) {
            Chip chip = chips.get(i);
            float left = i * (column + PremiumUi.dpFloat(getContext(), 8));
            box.set(left, top, left + column, bottom);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.SURFACE);
            canvas.drawRoundRect(box, PremiumUi.dpFloat(getContext(), 10), PremiumUi.dpFloat(getContext(), 10), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, PremiumUi.dpFloat(getContext(), 1) / 2f));
            paint.setColor(pressed == i ? TrequoTheme.accent() : TrequoTheme.BORDER);
            canvas.drawRoundRect(box, PremiumUi.dpFloat(getContext(), 10), PremiumUi.dpFloat(getContext(), 10), paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(chip.coverage > 0.1f ? TrequoTokens.GOLD : TrequoTheme.BORDER);
            float ruleEnd = left + Math.max(PremiumUi.dpFloat(getContext(), 24), column * Math.max(0.12f, chip.coverage));
            canvas.drawRect(left + PremiumUi.dpFloat(getContext(), 8), top + PremiumUi.dpFloat(getContext(), 8), Math.min(box.right - PremiumUi.dpFloat(getContext(), 8), ruleEnd), top + PremiumUi.dpFloat(getContext(), 10), paint);

            TextPaintHolder labelPaint = textPaint(TrequoTheme.TEXT_LABEL, true);
            labelPaint.paint.setColor(TrequoTokens.GOLD);
            // Signature (10/10 polish, 4 Dec 2026): the chip labels speak in the screen's display
            // serif, like the licence numerals and the cover headline — same voice, small caps.
            labelPaint.paint.setTypeface(TrequoType.display(getContext()));
            labelPaint.paint.setLetterSpacing(0.08f);
            float textLeft = left + PremiumUi.dpFloat(getContext(), 12);
            float textWidth = column - 2 * PremiumUi.dpFloat(getContext(), 12);
            // XL: the doubled label outgrew its chip and drew unclipped into
            // the neighbour. Shrink it to the chip first (floor 9sp), then
            // word-safe clip as the last resort; the spoken label is whole.
            while (labelPaint.paint.measureText(chip.label) > textWidth
                    && labelPaint.paint.getTextSize() > sp(9f)) {
                labelPaint.paint.setTextSize(labelPaint.paint.getTextSize() * 0.95f);
            }
            String label = wordSafeClip(chip.label, labelPaint.paint, textWidth);
            float extra = fontExtra();
            float baseline = top + PremiumUi.dpFloat(getContext(), 30 + 18f * extra);
            // Hard clip to this chip: no glyph can bleed into a neighbour
            // whatever the label, caption or font scale.
            int save = canvas.save();
            canvas.clipRect(box);
            canvas.drawText(label, textLeft, baseline, labelPaint.paint);

            TextPaintHolder valuePaint = textPaint(TrequoTheme.TEXT_CAPTION, false);
            valuePaint.paint.setColor(TrequoTheme.TEXT);
            java.util.List<String> lines = drawnLines(i);
            float captionTop = PremiumUi.dpFloat(getContext(), 23 + 14f * extra);
            float captionStep = PremiumUi.dpFloat(getContext(), 19 + 13f * extra);
            for (int line = 0; line < lines.size(); line++) {
                canvas.drawText(lines.get(line), textLeft, baseline + captionTop + line * captionStep, valuePaint.paint);
            }
            canvas.restoreToCount(save);

            float barTop = bottom - PremiumUi.dpFloat(getContext(), 12);
            paint.setColor(TrequoTheme.SURFACE_RAISED);
            canvas.drawRect(textLeft, barTop, box.right - PremiumUi.dpFloat(getContext(), 12), barTop + PremiumUi.dpFloat(getContext(), 3), paint);
            paint.setColor(chip.coverage > 0.1f ? TrequoTokens.GOLD : TrequoTheme.BORDER);
            canvas.drawRect(textLeft, barTop, textLeft + (box.right - PremiumUi.dpFloat(getContext(), 12) - textLeft) * chip.coverage, barTop + PremiumUi.dpFloat(getContext(), 3), paint);
        }
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = -1;
        if (event.getX() >= 0 && event.getX() <= getWidth()) {
            float column = columnWidth();
            int guessed = (int) (event.getX() / Math.max(1f, column + PremiumUi.dpFloat(getContext(), 8)));
            if (guessed >= 0 && guessed < chips.size() && event.getX() <= guessed * (column + PremiumUi.dpFloat(getContext(), 8)) + column) index = guessed;
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (pressed != index) {
                pressed = index;
                invalidate();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) {
            boolean inside = pressed >= 0 && pressed == index;
            pressed = -1;
            invalidate();
            if (inside && listener != null) listener.onChip(index);
            performClick();
            return true;
        }
        pressed = -1;
        invalidate();
        return super.onTouchEvent(event);
    }
}
