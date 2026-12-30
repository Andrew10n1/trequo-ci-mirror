package com.pitchcraft.coach;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/**
 * The one shell for standalone activities (P1-09): edge-to-edge + insets
 * (status/nav/IME/cutout), the UiGrammar post-render pass, press feedback
 * and generic scroll/draft/selection save-restore. EditorialReader,
 * Every standalone activity adopts it (PitchMode via applyGrammar,
 * keeping its own insets). No second shell
 * behaviour may be hand-rolled in an activity again.
 */
final class ActivityShell {
    private ActivityShell() {}

    static void apply(Activity activity, View root) {
        if (activity == null || root == null) return;
        ShellInsets.edgeToEdge(activity);
        ShellInsets.applyOverlay(root, root, root, root);
        TrequoTheme.applyPressFeedback(root);
        root.post(() -> UiGrammar.apply(root));
    }

    /** Grammar + press feedback only, for activities that already
     *  own their insets (PitchMode): still one shell behaviour. */
    static void applyGrammar(Activity activity, View root) {
        if (activity == null || root == null) return;
        TrequoTheme.applyPressFeedback(root);
        root.post(() -> UiGrammar.apply(root));
    }

    static void save(Bundle out, View root) {
        if (out == null || root == null) return;
        ScrollView scroll = firstScroll(root);
        if (scroll != null) out.putInt("uiux.scrollY", scroll.getScrollY());
        List<EditText> fields = new ArrayList<>();
        collectFields(root, fields);
        // Same bounds RouteStateStore.snapshot enforces: an unbounded
        // draft (a huge paste) in the instance-state Bundle can throw
        // TransactionTooLargeException when the activity backgrounds.
        // Overlong drafts are skipped, not truncated; repeated labels
        // are disambiguated by occurrence so restore cannot land the
        // first field's text in every same-labelled field.
        List<String> baseKeys = new ArrayList<>();
        for (EditText f : fields) {
            baseKeys.add(RouteStateStore.isSensitiveField(f.getInputType(),
                    f.getHint(), f.getContentDescription()) ? null
                    : RouteStateStore.draftKey(f.getHint(),
                            f.getContentDescription(), f.getInputType()));
        }
        List<String> occurrence = RouteStateStore.occurrenceKeys(baseKeys);
        ArrayList<String> keys = new ArrayList<>();
        ArrayList<String> values = new ArrayList<>();
        for (int i = 0; i < fields.size() && keys.size() < RouteStateStore.MAX_DRAFTS; i++) {
            String key = occurrence.get(i);
            if (key == null) continue;
            String value = fields.get(i).getText() == null
                    ? "" : fields.get(i).getText().toString();
            if (value.length() > RouteStateStore.MAX_DRAFT_CHARS) continue;
            keys.add(key);
            values.add(value);
        }
        out.putStringArrayList("uiux.draftKeys", keys);
        out.putStringArrayList("uiux.draftValues", values);
        ArrayList<String> selected = new ArrayList<>();
        collectSelected(root, selected);
        out.putStringArrayList("uiux.selected", selected);
    }

    static void restore(Bundle in, View root) {
        if (in == null || root == null) return;
        int y = in.getInt("uiux.scrollY", 0);
        ScrollView scroll = firstScroll(root);
        if (scroll != null && y > 0) scroll.post(() -> scroll.scrollTo(0, y));
        ArrayList<String> keys = in.getStringArrayList("uiux.draftKeys");
        ArrayList<String> values = in.getStringArrayList("uiux.draftValues");
        if (keys != null && values != null) {
            List<EditText> fields = new ArrayList<>();
            collectFields(root, fields);
            List<String> baseKeys = new ArrayList<>();
            for (EditText f : fields) {
                baseKeys.add(RouteStateStore.isSensitiveField(f.getInputType(),
                        f.getHint(), f.getContentDescription()) ? null
                        : RouteStateStore.draftKey(f.getHint(),
                                f.getContentDescription(), f.getInputType()));
            }
            List<String> occurrence = RouteStateStore.occurrenceKeys(baseKeys);
            for (int fi = 0; fi < fields.size(); fi++) {
                EditText f = fields.get(fi);
                String key = occurrence.get(fi);
                int i = key == null ? -1 : keys.indexOf(key);
                // Fall back to the pre-occurrence key shape so a Bundle
                // saved by the previous build still restores.
                if (i < 0 && baseKeys.get(fi) != null) i = keys.indexOf(baseKeys.get(fi));
                if (i >= 0 && i < values.size() && values.get(i) != null
                        && (f.getText() == null || f.getText().length() == 0)) {
                    f.setText(values.get(i));
                    f.setSelection(values.get(i).length());
                }
            }
        }
        ArrayList<String> selected = in.getStringArrayList("uiux.selected");
        if (selected != null && !selected.isEmpty()) {
            root.post(() -> restoreSelected(root, selected));
        }
    }

    private static ScrollView firstScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView s = firstScroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    private static void collectFields(View v, List<EditText> out) {
        if (v instanceof EditText) out.add((EditText) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectFields(g.getChildAt(i), out);
        }
    }

    private static void collectSelected(View v, List<String> out) {
        if (v.isSelected() && v.getContentDescription() != null
                && v.getContentDescription().length() > 0 && out.size() < 40) {
            out.add(v.getContentDescription().toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectSelected(g.getChildAt(i), out);
        }
    }

    private static void restoreSelected(View v, List<String> selected) {
        if (v.getContentDescription() != null
                && selected.contains(v.getContentDescription().toString())) {
            v.setSelected(true);
            v.refreshDrawableState();
            v.invalidate();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) restoreSelected(g.getChildAt(i), selected);
        }
    }
}
