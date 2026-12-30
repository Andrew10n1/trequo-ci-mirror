package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The session as an editorial sequence (Lane C, ui-ux-transformation, Dec 2026).
 *
 * Magazine frame: a training feature is a sequence of chapters, not a board.
 * Each block is one chapter — serif numeral, width proportional to its
 * minutes — on a quiet rule. Tap a chapter to open it; drag a chapter
 * sideways to move it in the sequence. The form never appears here: it
 * appears only when one chapter is being edited, in the chapter itself.
 *
 * Gold appears exactly once: the selected chapter's numeral and rule.
 * Nothing else on this strip is gold — chapter order is not a status.
 *
 * Pure helpers ({@link #dropIndex}, {@link #chapterEdges}) carry the
 * drag maths so unit tests can pin them without a view. Widths reuse
 * {@link CreateHubArt#fractions(JSONArray)} — the same minutes the
 * store holds, so the strip can never disagree with the saved session.
 */
// Programmatic-only view (this app inflates no XML layouts); the required-data constructor is the
// only entry point, so a tools constructor would need invented data.
@android.annotation.SuppressLint("ViewConstructor")
final class SessionSequenceView extends View {

    interface Listener {
        void onSelect(int index);
        void onReorder(int from, int to);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.DashPathEffect emptyDash;
    private final List<Integer> minutes = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private int selected = -1;
    private Listener listener;

    // drag state
    private int dragFrom = -1;
    private float downX;
    private float downY;
    private boolean dragging;

    private final android.view.accessibility.AccessibilityNodeProvider a11yProvider;

    SessionSequenceView(Context context, JSONArray blocks, int selected, Listener listener) {
        super(context);
        float dashD = context.getResources().getDisplayMetrics().density;
        emptyDash = new android.graphics.DashPathEffect(new float[]{6 * dashD, 6 * dashD}, 0);
        a11yProvider = CompositeA11y.provider(this, this::a11yItems);
        this.selected = selected;
        this.listener = listener;
        if (blocks != null) {
            for (int i = 0; i < blocks.length(); i++) {
                JSONObject b = blocks.optJSONObject(i);
                minutes.add(b == null ? 0 : Math.max(0, b.optInt("minutes")));
                names.add(b == null ? "" : b.optString("name").trim());
            }
        }
        int total = 0;
        for (int m : minutes) total += m;
        setContentDescription(minutes.isEmpty()
                ? "Empty session. No chapters yet."
                : "Session sequence: " + minutes.size() + (minutes.size() == 1 ? " chapter, " : " chapters, ")
                + total + " minutes. Tap a chapter to open it; drag a chapter sideways to move it.");
        setMinimumHeight(Math.round(heightDp(context.getResources().getConfiguration().fontScale) * getResources().getDisplayMetrics().density));
    }

    void setSelected(int index) {
        selected = index;
        CompositeA11y.changed(this);
        invalidate();
    }

    @Override
    public android.view.accessibility.AccessibilityNodeProvider
            getAccessibilityNodeProvider() {
        return a11yProvider;
    }

    private java.util.List<CompositeA11y.Item> a11yItems() {
        java.util.List<CompositeA11y.Item> out = new java.util.ArrayList<>();
        float d = getResources().getDisplayMetrics().density;
        float left = 8 * d, right = Math.max(left + 1, getWidth() - 8 * d);
        float[] edges = chapterEdges(left, right, fractions(), MIN_CHAPTER_DP * d);
        for (int i = 0; i < names.size(); i++) {
            final int index = i;
            String label = "Chapter " + (i + 1) + ": "
                    + (names.get(i).isEmpty() ? "Untitled" : names.get(i))
                    + ", " + minutes.get(i) + " minutes"
                    + (i == selected ? ", selected" : "");
            android.graphics.Rect bounds = new android.graphics.Rect(
                    Math.round(edges[i]), 0, Math.round(edges[i + 1]), getHeight());
            out.add(i == selected
                    ? CompositeA11y.Item.selectedButton(label, bounds,
                            () -> { if (listener != null) listener.onSelect(index); })
                    : CompositeA11y.Item.button(label, bounds,
                            () -> { if (listener != null) listener.onSelect(index); }));
        }
        return out;
    }

    /** Strip height (dp): 104 at 1.0x, growing with font scale so the
     *  scaled numeral/name/minutes keep their own lines. Pure. */
    static int heightDp(float fontScale) {
        float extra = Math.max(0f, Math.min(1f, fontScale - 1f));
        return 104 + Math.round(56f * extra);
    }

    /** Minimum chapter width (dp): a short chapter still gets a real
     *  touch/TalkBack target instead of a ~15dp sliver. */
    static final int MIN_CHAPTER_DP = 48;

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = Math.round(heightDp(getResources().getConfiguration().fontScale)
                * getResources().getDisplayMetrics().density);
        setMeasuredDimension(View.MeasureSpec.getSize(widthSpec), h);
    }

    /** Chapter boundaries in px, from fractions over [left, right]. Length count + 1. */
    static float[] chapterEdges(float left, float right, float[] fractions) {
        float[] edges = new float[fractions.length + 1];
        edges[0] = left;
        float x = left;
        for (int i = 0; i < fractions.length; i++) {
            x += fractions[i] * (right - left);
            edges[i + 1] = x;
        }
        edges[fractions.length] = right;
        return edges;
    }

    /** Chapter boundaries with a minimum chapter width: every chapter
     *  keeps at least {@code minWidthPx} (when the strip can afford it)
     *  and the remaining width stays proportional to minutes, so a
     *  2-minute chapter beside a 40-minute one is still tappable.
     *  Falls back to plain proportional when it cannot. Pure. */
    static float[] chapterEdges(float left, float right, float[] fractions,
                                float minWidthPx) {
        int n = fractions.length;
        float width = right - left;
        if (n == 0 || minWidthPx <= 0 || n * minWidthPx >= width) {
            return chapterEdges(left, right, fractions);
        }
        float[] edges = new float[n + 1];
        edges[0] = left;
        float x = left;
        float rest = width - n * minWidthPx;
        for (int i = 0; i < n; i++) {
            x += minWidthPx + fractions[i] * rest;
            edges[i + 1] = x;
        }
        edges[n] = right;
        return edges;
    }

    /** Index the dragged chapter lands in when dropped at x. Pure: unit-tested. */
    static int dropIndex(float x, float[] edges) {
        if (edges == null || edges.length < 2) return 0;
        if (x <= edges[0]) return 0;
        for (int i = 1; i < edges.length; i++) {
            if (x < edges[i]) {
                // nearest boundary wins: past the middle of a chapter, it moves after it
                float mid = (edges[i - 1] + edges[i]) / 2f;
                return x < mid ? i - 1 : i;
            }
        }
        return edges.length - 2;
    }

    /** New array with the block at {@code from} moved to {@code to}, others
     *  keeping their order. Out-of-range indices return a copy unchanged.
     *  (CreateHubArt.move only swaps neighbours; a drag needs a real move.) */
    static JSONArray moveTo(JSONArray blocks, int from, int to) {
        JSONArray out = new JSONArray();
        if (blocks == null) return out;
        int n = blocks.length();
        for (int k = 0; k < n; k++) out.put(blocks.opt(k));
        if (from < 0 || to < 0 || from >= n || to >= n || from == to) return out;
        try {
            Object moving = blocks.opt(from);
            JSONArray rest = new JSONArray();
            for (int k = 0; k < n; k++) if (k != from) rest.put(blocks.opt(k));
            JSONArray done = new JSONArray();
            for (int k = 0; k <= rest.length(); k++) {
                if (k == to) done.put(moving);
                if (k < rest.length()) done.put(rest.opt(k));
            }
            return done;
        } catch (RuntimeException ignored) {
            return out;
        }
    }

    private float[] fractions() {
        JSONArray blocks = new JSONArray();
        for (int m : minutes) {
            try { blocks.put(new JSONObject().put("minutes", m)); } catch (org.json.JSONException ignored) { /* Skip the unserialisable block; fractions come from the rest. */ }
        }
        return CreateHubArt.fractions(blocks);
    }

    private int chapterAt(float x) {
        float d = getResources().getDisplayMetrics().density;
        float left = 8 * d, right = getWidth() - 8 * d;
        float[] edges = chapterEdges(left, right, fractions(), MIN_CHAPTER_DP * d);
        for (int i = 0; i + 1 < edges.length; i++) if (x >= edges[i] && x < edges[i + 1]) return i;
        return minutes.isEmpty() ? -1 : minutes.size() - 1;
    }

    private final RectF drawScratch_ghost = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;
        // Canvas text in sp, not dp: density alone ignored the user's
        // font scale, so XL readers got 1.0x type on this strip.
        float sp = getResources().getDisplayMetrics().scaledDensity;
        float extra = Math.max(0f, Math.min(1f,
                getResources().getConfiguration().fontScale - 1f));
        float w = getWidth(), h = getHeight();
        float left = 8 * d, right = w - 8 * d;
        float top = 14 * d, ruleY = h - 26 * d;
        if (minutes.isEmpty()) {
            // Empty feature: a dashed rule and one quiet line. No invented chapters.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * d);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setPathEffect(emptyDash);
            canvas.drawLine(left, h / 2f, right, h / 2f, paint);
            paint.setPathEffect(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setTextSize(PremiumUi.LABEL_SP * sp);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextAlign(Paint.Align.CENTER);
            String empty = "NO CHAPTERS YET — ADD THE FIRST ONE BELOW";
            while (paint.measureText(empty) > w - 16 * d
                    && paint.getTextSize() > 9 * sp) {
                paint.setTextSize(paint.getTextSize() * 0.95f);
            }
            canvas.drawText(empty, w / 2f, h / 2f - 8 * d, paint);
            paint.setTextAlign(Paint.Align.LEFT);
            return;
        }
        float[] f = fractions();
        float[] edges = chapterEdges(left, right, f, MIN_CHAPTER_DP * d);
        float gap = 3 * d;
        for (int i = 0; i < minutes.size(); i++) {
            float x0 = edges[i] + (i == 0 ? 0 : gap / 2f);
            float x1 = edges[i + 1] - (i == minutes.size() - 1 ? 0 : gap / 2f);
            boolean isDragged = dragging && i == dragFrom;
            boolean isSelected = i == selected;
            float lift = isDragged ? -6 * d : 0f;
            // chapter rule: quiet cream hairline; selected chapter gets the one gold rule
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(isSelected ? 2.5f * d : 1.2f * d);
            paint.setColor(isSelected ? TrequoTokens.GOLD : TrequoTheme.TEXT_MUTED);
            canvas.drawLine(x0, ruleY + lift, x1, ruleY + lift, paint);
            // serif numeral
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(TrequoType.display(getContext()));
            paint.setTextSize(PremiumUi.HEADLINE_SP * sp);
            paint.setColor(isSelected ? TrequoTokens.GOLD : TrequoTheme.TEXT);
            String num = String.format(Locale.ROOT, "%02d", i + 1);
            // XL numeral in a minimum-width chapter shrinks to its own
            // chapter instead of drawing over the neighbour.
            while (paint.measureText(num) > (x1 - x0)
                    && paint.getTextSize() > 18 * sp) {
                paint.setTextSize(paint.getTextSize() * 0.95f);
            }
            float numY = top + (24 + 28f * extra) * d + lift;
            if (isDragged) {
                // dragged chapter lifts off the page: soft shadow under its numeral
                paint.setColor(PremiumUi.ALPHA_33);
                canvas.drawText(num, x0 + 2 * d, numY + 3 * d, paint);
                paint.setColor(isSelected ? TrequoTokens.GOLD : TrequoTheme.TEXT);
            }
            canvas.drawText(num, x0, numY, paint);
            // minutes under the rule, in the chapter's own voice
            paint.setTypeface(Typeface.DEFAULT);
            paint.setTextSize(PremiumUi.LABEL_SP * sp);
            paint.setColor(isSelected ? TrequoTokens.GOLD : TrequoTheme.TEXT_MUTED);
            String mins = minutes.get(i) + "′";
            float tw = paint.measureText(mins);
            // A narrow chapter shows no minutes label: the old clamped
            // centre let neighbours' labels collide on short chapters.
            if (tw + 4 * d <= (x1 - x0)) {
                float cx = Math.min(Math.max((x0 + x1) / 2f, left + tw / 2f), right - tw / 2f);
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(mins, cx, h - 8 * d, paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
            // chapter name, small, only where it fits — never clipped mid-word
            String name = names.get(i);
            if (!name.isEmpty()) {
                paint.setTextSize(PremiumUi.LABEL_SP * sp);
                paint.setTypeface(isSelected ? TrequoType.display(getContext()) : Typeface.DEFAULT);
                paint.setColor(TrequoTheme.TEXT_SECONDARY);
                float avail = (x1 - x0) - 4 * d;
                if (paint.measureText(name) <= avail) {
                    canvas.drawText(name, x0, top + (40 + 48f * extra) * d + lift, paint);
                }
            }
            if (isDragged) {
                // the gap it left: a faint outline where it will land back if dropped
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1f * d);
                paint.setColor(TrequoTheme.TEXT_MUTED);
                RectF ghost = drawScratch_ghost; ghost.set(x0, top, x1, ruleY);
                canvas.drawRoundRect(ghost, 6 * d, 6 * d, paint);
            }
        }
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (minutes.isEmpty()) return false;
        float x = e.getX(), y = e.getY();
        float d = getResources().getDisplayMetrics().density;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                dragFrom = chapterAt(x);
                dragging = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragFrom < 0) return true;
                if (!dragging && Math.abs(x - downX) > 12 * d) dragging = true;
                if (dragging) {
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP: {
                if (dragFrom < 0) return true;
                if (dragging) {
                    float left = 8 * d, right = getWidth() - 8 * d;
                    int to = dropIndex(x, chapterEdges(left, right, fractions(), MIN_CHAPTER_DP * d));
                    to = Math.max(0, Math.min(minutes.size() - 1, to));
                    int from = dragFrom;
                    dragFrom = -1;
                    dragging = false;
                    invalidate();
                    if (to != from && listener != null) listener.onReorder(from, to);
                    else if (listener != null) listener.onSelect(from);
                } else {
                    int at = chapterAt(downX);
                    dragFrom = -1;
                    if (listener != null && at >= 0) listener.onSelect(at);
                }
                performClick();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                dragFrom = -1;
                dragging = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }
}
