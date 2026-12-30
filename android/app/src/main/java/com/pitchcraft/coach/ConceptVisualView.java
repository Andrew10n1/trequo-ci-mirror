package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Code-rendered conceptual visuals (spec 18 B): comparison, tree and before/after. Text comes only from the lesson data,
 * nothing is generated. Built from TrequoTheme and TrequoUi so it matches the rest of the app. Schema: docs/visual-content-schema.md.
 * Implemented, not verified: not compiled, not drawn on a screen, not used by any lesson yet. Instinct, 2026-11-26.
 */
final class ConceptVisualView extends LinearLayout {
    static final int MAX_COLUMNS = 3;
    static final int MAX_ITEMS = 6;
    static final int MAX_NODES = 12;
    static final int MAX_DEPTH = 3;

    ConceptVisualView(Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    /** Returns null when the spec is valid, otherwise a short reason. Pure, no Android calls except JSON, so content checks can use it. */
    static String validate(JSONObject spec) {
        if (spec == null) return "no spec";
        String type = spec.optString("type");
        switch (type) {
            case "comparison": {
                JSONArray cols = spec.optJSONArray("columns");
                if (cols == null || cols.length() < 2 || cols.length() > MAX_COLUMNS) return "comparison needs 2 or 3 columns";
                for (int i = 0; i < cols.length(); i++) {
                    JSONObject c = cols.optJSONObject(i);
                    if (c == null || c.optString("label").isEmpty()) return "column without label";
                    JSONArray items = c.optJSONArray("items");
                    if (items == null || items.length() == 0 || items.length() > MAX_ITEMS) return "column needs 1 to " + MAX_ITEMS + " items";
                }
                return null;
            }
            case "beforeafter": {
                for (String side : new String[]{"before", "after"}) {
                    JSONObject s = spec.optJSONObject(side);
                    if (s == null || s.optString("label").isEmpty()) return side + " needs a label";
                    JSONArray pts = s.optJSONArray("points");
                    if (pts == null || pts.length() == 0 || pts.length() > MAX_ITEMS) return side + " needs 1 to " + MAX_ITEMS + " points";
                }
                return null;
            }
            case "tree": {
                JSONObject root = spec.optJSONObject("root");
                if (root == null || root.optString("label").isEmpty()) return "tree needs a root label";
                int[] count = {0};
                return validateNode(root, 1, count);
            }
            default:
                return "unknown type";
        }
    }

    private static String validateNode(JSONObject node, int depth, int[] count) {
        if (node.optString("label").isEmpty()) return "node without label";
        if (++count[0] > MAX_NODES) return "more than " + MAX_NODES + " nodes";
        if (depth > MAX_DEPTH) return "deeper than " + MAX_DEPTH + " levels";
        JSONArray kids = node.optJSONArray("children");
        for (int i = 0; kids != null && i < kids.length(); i++) {
            JSONObject k = kids.optJSONObject(i);
            if (k == null) return "bad child";
            String err = validateNode(k, depth + 1, count);
            if (err != null) return err;
        }
        return null;
    }

    /** Renders the spec. Returns false and shows nothing when the spec is invalid, so a bad record never draws wrong content. */
    boolean setSpec(JSONObject spec) {
        removeAllViews();
        if (validate(spec) != null) return false;
        String title = spec.optString("title");
        if (!title.isEmpty()) addView(TrequoUi.text(getContext(), title, TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        switch (spec.optString("type")) {
            case "comparison": renderComparison(spec); break;
            case "beforeafter": renderBeforeAfter(spec); break;
            default: renderTree(spec.optJSONObject("root")); break;
        }
        String caption = spec.optString("caption");
        if (!caption.isEmpty()) addView(TrequoUi.text(getContext(), caption, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        setContentDescription(describe(spec));
        return true;
    }

    private LinearLayout panel(String label, JSONArray items, int labelColor) {
        Context c = getContext();
        LinearLayout box = TrequoUi.card(c);
        box.addView(TrequoUi.text(c, label.toUpperCase(java.util.Locale.ROOT), TrequoTheme.TEXT_LABEL, labelColor, true));
        for (int i = 0; i < items.length(); i++) {
            TextView t = TrequoUi.text(c, items.optString(i), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            t.setPadding(0, Math.round(4 * c.getResources().getDisplayMetrics().density), 0, 0);
            box.addView(t);
        }
        return box;
    }

    private void renderComparison(JSONObject spec) {
        JSONArray cols = spec.optJSONArray("columns");
        LinearLayout row = new LinearLayout(getContext());
        // Three columns on a phone break words mid-line (seen in the native render of l4-31), so 3 columns stack instead.
        boolean stacked = cols.length() > 2;
        row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        for (int i = 0; i < cols.length(); i++) {
            JSONObject col = cols.optJSONObject(i);
            LayoutParams lp = stacked ? new LayoutParams(-1, -2) : new LayoutParams(0, -2, 1);
            int gap = Math.round(4 * getResources().getDisplayMetrics().density);
            if (stacked) lp.setMargins(0, gap, 0, gap);
            else lp.setMargins(i == 0 ? 0 : gap, gap, i == cols.length() - 1 ? 0 : gap, gap);
            row.addView(panel(col.optString("label"), col.optJSONArray("items"), TrequoTheme.accent()), lp);
        }
        addView(row);
    }

    private void renderBeforeAfter(JSONObject spec) {
        JSONObject before = spec.optJSONObject("before"), after = spec.optJSONObject("after");
        // Colours carry no meaning here beyond position: before is muted, after follows the accent.
        addView(panel(before.optString("label"), before.optJSONArray("points"), TrequoTheme.TEXT_MUTED));
        TextView arrow = TrequoUi.text(getContext(), "\u2193", TrequoTheme.TEXT_TITLE, TrequoTheme.accent(), true);
        arrow.setGravity(Gravity.CENTER);
        addView(arrow, new LayoutParams(-1, -2));
        addView(panel(after.optString("label"), after.optJSONArray("points"), TrequoTheme.accent()));
    }

    private void renderTree(JSONObject root) {
        addNode(root, 0);
    }

    private void addNode(JSONObject node, int depth) {
        Context c = getContext();
        float d = c.getResources().getDisplayMetrics().density;
        TextView t = TrequoUi.text(c, node.optString("label"), depth == 0 ? TrequoTheme.TEXT_HEADING : TrequoTheme.TEXT_BODY,
                depth == 0 ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, depth == 0);
        t.setBackground(TrequoUi.fill(c, depth == 0 ? TrequoTheme.SURFACE_RAISED : TrequoTheme.SURFACE, 2,
                depth == 0 ? TrequoTheme.accent() : TrequoTheme.BORDER, 1));
        t.setPadding(Math.round(10 * d), Math.round(6 * d), Math.round(10 * d), Math.round(6 * d));
        LayoutParams lp = new LayoutParams(-2, -2);
        lp.setMargins(Math.round(depth * 18 * d), Math.round(4 * d), 0, 0);
        addView(t, lp);
        JSONArray kids = node.optJSONArray("children");
        for (int i = 0; kids != null && i < kids.length(); i++) addNode(kids.optJSONObject(i), depth + 1);
    }

    private static String describe(JSONObject spec) {
        StringBuilder sb = new StringBuilder(spec.optString("title", spec.optString("type")));
        collect(spec, sb);
        return sb.toString();
    }

    private static void collect(Object o, StringBuilder sb) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            java.util.Iterator<String> it = j.keys();
            while (it.hasNext()) {
                String k = it.next();
                if ("type".equals(k)) continue;
                collect(j.opt(k), sb);
            }
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) collect(a.opt(i), sb);
        } else if (o instanceof String && !((String) o).isEmpty()) {
            sb.append(". ").append((String) o);
        }
    }
}
