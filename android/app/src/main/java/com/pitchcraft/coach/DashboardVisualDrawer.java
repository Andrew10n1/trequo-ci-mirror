package com.pitchcraft.coach;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Compact disclosure used where a full evidence panel would become a text wall. A one-line title and summary stay
 * visible; the detail view starts hidden and opens on tap. No content is changed, hidden data is still in the tree,
 * and the whole component uses tokens from TrequoTheme only.
 */
final class DashboardVisualDrawer {
    private DashboardVisualDrawer() {
    }

    static View view(Context c, String title, String summary, View content) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("dashboard-visual-drawer");
        int pv = TrequoTheme.space(c, 3);
        box.setPadding(0, pv, 0, 0);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setMinimumHeight(Math.round(48 * c.getResources().getDisplayMetrics().density));
        head.setBackground(TrequoUi.withStates(TrequoUi.fill(c, android.graphics.Color.TRANSPARENT, 0, 0, 0)));
        TextView chevron = TrequoUi.text(c, "\u25b8", 18, TrequoTheme.accent(), true);
        chevron.setPadding(0, 0, TrequoTheme.space(c, 2), 0);
        head.addView(chevron, new LinearLayout.LayoutParams(-2, -2));
        TextView label = TrequoUi.text(c, title, TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        label.setLetterSpacing(0.12f);
        head.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(TrequoUi.text(c, "\u203a", 20, TrequoTheme.TEXT_MUTED, false), new LinearLayout.LayoutParams(-2, -2));

        View detailLine = AnalyseHubArt.rule(c);
        box.addView(head);
        box.addView(detailLine);

        if (content != null) {
            content.setTag("dashboard-drawer-content");
            content.setVisibility(View.GONE);
            box.addView(content, new LinearLayout.LayoutParams(-1, -2));
        }
        String closed = title + ". " + summary + ". Show detail.";
        String open = title + ". " + summary + ". Hide detail.";
        head.setContentDescription(closed);
        TrequoA11y.heading(head);
        head.setOnClickListener(v -> {
            boolean openNow = content != null && content.getVisibility() != View.VISIBLE;
            if (content != null) content.setVisibility(openNow ? View.VISIBLE : View.GONE);
            chevron.setText(openNow ? "\u25be" : "\u25b8");
            head.setContentDescription(openNow ? open : closed);
        });
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setFocusable(true);
        return box;
    }

    /** True when the detail view is on screen. Used by tests; never changes state. */
    static boolean isExpanded(View drawer) {
        if (drawer == null) return false;
        View content = find(drawer);
        return content != null && content.getVisibility() == View.VISIBLE;
    }

    private static View find(View v) {
        if ("dashboard-drawer-content".equals(v.getTag())) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = find(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
