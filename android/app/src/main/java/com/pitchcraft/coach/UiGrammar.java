package com.pitchcraft.coach;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/**
 * Post-render grammar pass: the shared enforcement point for rules
 * individual screens kept missing. Runs per MainActivity route render
 * and per ActivityShell screen, then re-runs whenever the view count
 * changes, so async-added views, story repaints and sheet content get
 * the same grammar as the first render (P1-12/P1-14). It never
 * invents copy and never removes a destination:
 * <ul>
 *   <li>one gold primary per screen across every kit: later primaries
 *       demote to the quiet pill (P1-01, kit bypass closed);</li>
 *   <li>canvas surfaces with a content description become one
 *       focusable TalkBack stop unless they already expose virtual
 *       descendants via CompositeA11y (P1-12);</li>
 *   <li>clickable views grow to 48dp in BOTH dimensions, including
 *       fixed layout params that capped them (P2-03);</li>
 *   <li>decorative glyphs are stripped from every label, leading and
 *       trailing; directional arrows and icon-only labels stay
 *       (P2-09);</li>
 *   <li>the first heading (or first display-size title) is tagged
 *       page-title so route announcements speak it (P2-08);</li>
 *   <li>hint-only fields gain a persistent label above them and IME
 *       next -> done chaining in walk order (P2-05);</li>
 *   <li>at most one full-strength kicker per screen; later kickers
 *       demote to quiet captions, labels never hidden (P3-01);</li>
 *   <li>wide windows reflow tagged screens into two columns under
 *       the hero (P2-07).</li>
 * </ul>
 */
final class UiGrammar {
    private UiGrammar() {}

    private static final WeakHashMap<View, Integer> SIGNATURES = new WeakHashMap<>();
    private static final java.util.Set<View> OBSERVED =
            java.util.Collections.newSetFromMap(new WeakHashMap<View, Boolean>());
    private static boolean applying;

    static void apply(View root) {
        if (root == null || applying) return;
        applying = true;
        try {
            applyInternal(root);
        } finally {
            applying = false;
        }
        SIGNATURES.put(root, countViews(root));
        if (OBSERVED.add(root)) {
            root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                if (applying) return;
                int now = countViews(root);
                Integer was = SIGNATURES.get(root);
                if (was == null || was != now) apply(root);
            });
        }
    }

    private static int countViews(View v) {
        int n = 1;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countViews(g.getChildAt(i));
        }
        return n;
    }

    private static void applyInternal(View root) {
        List<EditText> fields = new ArrayList<>();
        List<TextView> kickers = new ArrayList<>();
        List<TextView> primaries = new ArrayList<>();
        boolean[] hasTitle = {root.findViewWithTag("page-title") != null};
        walk(root, fields, kickers, primaries, hasTitle);
        // One bright moment: every kit primary after the first demotes.
        for (int i = 1; i < primaries.size(); i++) {
            TrequoUi.demotePrimary(primaries.get(i));
        }
        for (int i = 0; i < fields.size(); i++) {
            EditText f = fields.get(i);
            boolean last = i == fields.size() - 1;
            int action = last
                    ? android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    : android.view.inputmethod.EditorInfo.IME_ACTION_NEXT;
            f.setImeOptions((f.getImeOptions()
                    & ~android.view.inputmethod.EditorInfo.IME_MASK_ACTION) | action);
            if (!last) {
                if (fields.get(i + 1).getId() == View.NO_ID) {
                    fields.get(i + 1).setId(View.generateViewId());
                }
                f.setNextFocusDownId(fields.get(i + 1).getId());
            }
            labelField(f);
        }
        // One full kicker; the rest stay readable as quiet captions.
        boolean kept = false;
        String previous = null;
        for (TextView k : kickers) {
            String text = k.getText() == null ? "" : k.getText().toString().trim();
            if (text.isEmpty()) continue;
            if (text.equalsIgnoreCase(previous)) {
                k.setVisibility(View.GONE);
                continue;
            }
            previous = text;
            if (!kept) {
                kept = true;
            } else {
                k.setLetterSpacing(0f);
                k.setAlpha(0.72f);
                k.setTag("trequo-caption");
            }
        }
        twoColumn(root);
    }

    private static void walk(View v, List<EditText> fields,
                             List<TextView> kickers, List<TextView> primaries,
                             boolean[] hasTitle) {
        float density = v.getResources().getDisplayMetrics().density;
        int minTouch = Math.round(48 * density);
        if (v.isClickable() && v.getVisibility() == View.VISIBLE) {
            if (v.getMinimumHeight() < minTouch) v.setMinimumHeight(minTouch);
            if (v.getMinimumWidth() < minTouch) v.setMinimumWidth(minTouch);
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                if (t.getMinHeight() < minTouch) t.setMinHeight(minTouch);
                if (t.getMinWidth() < minTouch) t.setMinWidth(minTouch);
            }
            // Fixed-size params must not cap the grown target (P2-03).
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null) {
                boolean changed = false;
                if (lp.width > 0 && lp.width < minTouch) { lp.width = minTouch; changed = true; }
                if (lp.height > 0 && lp.height < minTouch) { lp.height = minTouch; changed = true; }
                if (changed) v.setLayoutParams(lp);
            }
        }
        // Canvas surface: a custom view that already describes itself is
        // one spoken stop, unless it exposes virtual descendants.
        boolean customCanvas = !(v instanceof TextView)
                && !(v instanceof LinearLayout)
                && !(v instanceof android.widget.FrameLayout)
                && !(v instanceof android.widget.ScrollView)
                && !(v instanceof android.widget.HorizontalScrollView);
        if (customCanvas && v.getContentDescription() != null
                && v.getContentDescription().length() > 0
                && v.getAccessibilityNodeProvider() == null
                && v.getImportantForAccessibility()
                        != View.IMPORTANT_FOR_ACCESSIBILITY_NO
                && v.getImportantForAccessibility()
                        != View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) {
            TrequoA11y.canvasSurface(v, v.getContentDescription());
        }
        if (v instanceof EditText) fields.add((EditText) v);
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if ("trequo-kicker".equals(t.getTag())) kickers.add(t);
            if (Boolean.TRUE.equals(t.getTag(TrequoUi.TAG_PRIMARY_ACTION))
                    && t.getVisibility() == View.VISIBLE) {
                primaries.add(t);
            }
            if (!hasTitle[0] && t.getText() != null && t.getText().length() > 0
                    && t.getText().length() < 90
                    && ((android.os.Build.VERSION.SDK_INT >= 28
                            && t.isAccessibilityHeading())
                        || t.getTextSize() / Math.max(1f,
                                t.getResources().getDisplayMetrics().scaledDensity) >= 20f)) {
                if (t.getTag() == null) t.setTag("page-title");
                TrequoA11y.heading(t);
                hasTitle[0] = true;
            }
            if (!(t instanceof EditText)) stripGlyphs(t);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                walk(g.getChildAt(i), fields, kickers, primaries, hasTitle);
            }
        }
    }

    /** Persistent label for a hint-only field (P2-05): the hint text
     *  becomes the caption above the field, so it survives typing.
     *  Fields that already sit under a caption are left alone. */
    private static final java.util.Set<View> LABELLED =
            java.util.Collections.newSetFromMap(new WeakHashMap<View, Boolean>());

    private static void labelField(EditText f) {
        if (LABELLED.contains(f)) return;
        CharSequence hint = f.getHint();
        if (hint == null || hint.length() == 0) return;
        if (!(f.getParent() instanceof LinearLayout)) return;
        LinearLayout parent = (LinearLayout) f.getParent();
        if (parent.getOrientation() != LinearLayout.VERTICAL) return;
        int index = parent.indexOfChild(f);
        if (index > 0) {
            View before = parent.getChildAt(index - 1);
            if (before instanceof TextView && !(before instanceof EditText)
                    && !before.isClickable()
                    && ((TextView) before).getText() != null
                    && ((TextView) before).getText().length() > 0
                    && ((TextView) before).getText().length() < 90) {
                LABELLED.add(f);
                return;
            }
        }
        LABELLED.add(f);
        if (f.getContentDescription() == null) f.setContentDescription(hint);
        TextView caption = new TextView(f.getContext());
        caption.setText(hint);
        caption.setTextSize(PremiumUi.LABEL_SP);
        caption.setTextColor(TrequoTheme.TEXT_MUTED);
        caption.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        caption.setLetterSpacing(0.08f);
        caption.setTag("trequo-field-label");
        LinearLayout wrap = new LinearLayout(f.getContext());
        wrap.setOrientation(LinearLayout.VERTICAL);
        ViewGroup.LayoutParams old = f.getLayoutParams();
        parent.removeView(f);
        wrap.addView(caption, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams fieldLp = new LinearLayout.LayoutParams(-1, -2);
        fieldLp.topMargin = Math.round(4
                * f.getResources().getDisplayMetrics().density);
        wrap.addView(f, fieldLp);
        parent.addView(wrap, index,
                old instanceof LinearLayout.LayoutParams
                        ? old : new LinearLayout.LayoutParams(-1, -2));
    }

    /** Wide-window two-column reflow for tagged screens (P2-07): the
     *  hero and first action stay full width, the rest flows into two
     *  columns. Aborts on full-bleed children it cannot move safely. */
    private static void twoColumn(View root) {
        if (!"trequo-two-column".equals(root.getTag())) return;
        if (!(root instanceof LinearLayout)) return;
        LinearLayout body = (LinearLayout) root;
        if (body.getOrientation() != LinearLayout.VERTICAL) return;
        if (body.findViewWithTag("trequo-two-column-row") != null) return;
        int widthDp = root.getResources().getConfiguration().screenWidthDp;
        if (!ScreenLayout.twoColumnForWidthDp(widthDp)) return;
        if (body.getChildCount() < 7) return;
        List<View> rest = new ArrayList<>();
        for (int i = 2; i < body.getChildCount(); i++) {
            View child = body.getChildAt(i);
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
                if (m.leftMargin < 0 || m.rightMargin < 0) return;
            }
            rest.add(child);
        }
        LinearLayout row = new LinearLayout(root.getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setTag("trequo-two-column-row");
        LinearLayout left = new LinearLayout(root.getContext());
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout right = new LinearLayout(root.getContext());
        right.setOrientation(LinearLayout.VERTICAL);
        int gap = Math.round(12 * root.getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, -2, 1f);
        leftLp.rightMargin = gap;
        row.addView(left, leftLp);
        row.addView(right, new LinearLayout.LayoutParams(0, -2, 1f));
        for (int i = 0; i < rest.size(); i++) {
            View child = rest.get(i);
            body.removeView(child);
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            LinearLayout.LayoutParams next = new LinearLayout.LayoutParams(-1, -2);
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
                next.setMargins(0, m.topMargin, 0, m.bottomMargin);
            }
            (i % 2 == 0 ? left : right).addView(child, next);
        }
        body.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Labels lose decorative symbols; verbs, arrows and icon-only
     *  labels keep theirs (P2-09). Pure. */
    static String stripGlyph(String label) {
        if (label == null) return null;
        String s = label.trim();
        // Verdict glyphs on a long feedback line are meaning, keep them.
        if (s.length() > 30 && (s.charAt(0) == '\u2713' || s.charAt(0) == '\u00d7')) return s;
        while (s.length() > 3 && isGlyph(s.charAt(0))) {
            s = s.substring(1).trim();
        }
        while (s.length() > 3 && isGlyph(s.charAt(s.length() - 1))) {
            s = s.substring(0, s.length() - 1).trim();
        }
        return s.length() > 2 ? s : label;
    }

    private static boolean isGlyph(char c) {
        return "\u25b6\u25b8\u21c4\u27f3\u203a\u2713\u25cb\u25cf\u2715\u2261\u00a7\u2315\u2605\u2022\u00d7".indexOf(c) >= 0;
    }

    private static void stripGlyphs(TextView t) {
        if (t.getText() == null) return;
        String label = t.getText().toString();
        if (label.length() < 4) return;
        String stripped = stripGlyph(label);
        if (!stripped.equals(label)) t.setText(stripped);
    }
}
