package com.pitchcraft.coach;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.robolectric.Robolectric;
import org.robolectric.shadows.ShadowLooper;

/** Shared helpers for the HubSmoke*Test classes. Test-only, no production dependency beyond package-private MainActivity members. */
final class HubSmokeSupport {
    private HubSmokeSupport() { }

    static MainActivity boot() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        return a;
    }

    static View content(Activity a) {
        return a.findViewById(android.R.id.content);
    }

    static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    static String desc(View v) {
        return v.getContentDescription() == null ? "" : v.getContentDescription().toString();
    }

    /** First TextView whose text equals the given string, or null. */
    static TextView textExact(View root, String text) {
        for (View v : all(root)) if (v instanceof TextView && !(v instanceof EditText) && text.contentEquals(((TextView) v).getText())) return (TextView) v;
        return null;
    }

    /** First TextView whose text contains the given string, or null. */
    static TextView textContaining(View root, String part) {
        for (View v : all(root)) if (v instanceof TextView && !(v instanceof EditText) && ((TextView) v).getText().toString().contains(part)) return (TextView) v;
        return null;
    }

    /** Latest premium sheet/dialog shown (stock AlertDialog retired 21 Dec 2026). */
    static android.app.Dialog latestSheet() {
        return org.robolectric.shadows.ShadowDialog.getLatestDialog();
    }

    /** All text inside the latest sheet, one view per line. */
    static String sheetText() {
        android.app.Dialog d = latestSheet();
        if (d == null || d.getWindow() == null) return "";
        StringBuilder sb = new StringBuilder();
        for (View v : all(d.getWindow().getDecorView())) {
            if (v instanceof TextView) sb.append(((TextView) v).getText()).append('\n');
        }
        return sb.toString();
    }

    /** Tap the sheet action/row whose label equals {@code label}. */
    static void tapSheet(String label) {
        android.app.Dialog d = latestSheet();
        if (d == null) throw new AssertionError("no sheet showing for " + label);
        TextView t = textExact(d.getWindow().getDecorView(), label);
        if (t == null) throw new AssertionError("sheet has no '" + label + "': " + sheetText());
        // Choice rows carry the click on the row, actions on the label itself.
        View target = t.isClickable() ? t : (View) t.getParent().getParent();
        target.performClick();
        ShadowLooper.idleMainLooper();
    }

    static boolean hasText(View root, String part) {
        return textContaining(root, part) != null;
    }

    /** Any view whose accessibility description contains the given string. */
    static boolean hasDescWith(View root, String part) {
        for (View v : all(root)) if (desc(v).contains(part)) return true;
        return false;
    }

    /** First Button whose accessibility description equals the string, or null. */
    static Button buttonByDesc(View root, String label) {
        for (View v : all(root)) if (v instanceof Button && label.contentEquals(desc(v))) return (Button) v;
        return null;
    }

    /** First Button whose label equals the string, or null. */
    static Button button(View root, String label) {
        for (View v : all(root)) if (v instanceof Button && label.contentEquals(((Button) v).getText())) return (Button) v;
        return null;
    }

    static Button buttonStarting(View root, String prefix) {
        for (View v : all(root)) if (v instanceof Button && ((Button) v).getText().toString().startsWith(prefix)) return (Button) v;
        return null;
    }

    static EditText editWithHint(View root, String hintPrefix) {
        for (View v : all(root)) {
            if (v instanceof EditText && ((EditText) v).getHint() != null && ((EditText) v).getHint().toString().startsWith(hintPrefix)) return (EditText) v;
        }
        return null;
    }

    /**
     * A field of the just-create chapter form, matched by its exact hint. The ladder card above it
     * repeats the form's "Minutes" hint and carries longer ones ("Chapter name — the behaviour it
     * trains") that also start with the form's labels, so the form's field is the last exact match:
     * the form is added after the ladder in view order.
     */
    /** The just-create chapter form: the container that holds both "Chapter name" and "Add chapter". */
    private static View justCreateForm(View root) {
        View anchor = null;
        for (View v : all(root)) {
            if (v instanceof EditText && ((EditText) v).getHint() != null
                    && "Chapter name".contentEquals(((EditText) v).getHint())) anchor = v;
        }
        View cur = anchor;
        while (cur != null) {
            for (View v : all(cur)) {
                if (v instanceof Button && "Add chapter".contentEquals(((Button) v).getText())) return cur;
            }
            cur = cur.getParent() instanceof View ? (View) cur.getParent() : null;
        }
        return null;
    }

    static EditText justCreateField(View root, String exactHint) {
        View scope = justCreateForm(root);
        EditText found = null;
        for (View v : all(scope == null ? root : scope)) {
            if (v instanceof EditText && ((EditText) v).getHint() != null && exactHint.contentEquals(((EditText) v).getHint())) found = (EditText) v;
        }
        return found;
    }

    /** The numeral shown against a stat label ("Chapters", "Minutes") in the header stat row. */
    static String statValue(View root, String label) {
        for (View v : all(root)) {
            if (!(v instanceof TextView) || !label.contentEquals(((TextView) v).getText())) continue;
            ViewGroup parent = v.getParent() instanceof ViewGroup ? (ViewGroup) v.getParent() : null;
            if (parent == null) continue;
            for (int i = 0; i < parent.getChildCount(); i++) {
                View sib = parent.getChildAt(i);
                if (sib instanceof TextView && sib != v) {
                    String t = ((TextView) sib).getText().toString().trim();
                    if (!t.isEmpty() && t.matches("\\d+")) return t;
                }
            }
        }
        return null;
    }

    static View descStarting(View root, String prefix) {        for (View v : all(root)) if (desc(v).startsWith(prefix)) return v;
        return null;
    }

    static View descExact(View root, String exact) {
        for (View v : all(root)) if (desc(v).equals(exact)) return v;
        return null;
    }

    /** Clicks the view or its nearest clickable ancestor. Returns false when none exists. */
    static boolean tap(View v) {
        View cur = v;
        while (cur != null) {
            if (cur.isClickable()) {
                cur.performClick();
                ShadowLooper.idleMainLooper();
                return true;
            }
            cur = cur.getParent() instanceof View ? (View) cur.getParent() : null;
        }
        return false;
    }

    /** First clickable TextView whose text equals the label (pro-tool chips/actions), or null. */
    static TextView textButton(View root, String label) {
        for (View v : all(root)) if (v instanceof TextView && !(v instanceof EditText)
                && v.isClickable() && label.contentEquals(((TextView) v).getText())) return (TextView) v;
        return null;
    }

    /** First clickable view whose accessibility description equals the label, or null. */
    static View descButton(View root, String label) {
        for (View v : all(root)) if (v.isClickable() && label.contentEquals(desc(v))) return v;
        return null;
    }

    static <T extends View> T nonNull(String what, T v) {
        if (v == null) throw new AssertionError("Not found on screen: " + what);
        return v;
    }

    /** Taps a bottom-navigation tab. Its description is the label, plus ", selected" when active.
     * Test setup updated to the redesign (19fec325, MainActivity.java NAV_TABS = Lernen / Studium /
     * Entscheiden / Feedback / Coach K; header comment: "Home is the front door, not a tab: the TREQUO
     * wordmark returns to it"; "Create tools, settings and backup are secondary, below the fold").
     * Legacy labels used by the pre-redesign smoke tests follow the redesign's own routes:
     * Home = the wordmark; Profile = the Home footer's "Profil" entry (HomeHub addFooterIcon);
     * Analyse = main's analyse hub, reached from the Studium tab's "← Back" link (MatchLabScreen index
     * header -> showPage("analyse")); Create = the Create hub, reached from the Home footer's "Session
     * Builder" entry and that page's "← Create" link (main's coach-hub card "Einheiten-Planer" left with
     * ProfileHub.renderCoach, which has no caller in the redesign). Every route is a real tap path. */
    static void tapNav(MainActivity a, String label) {
        switch (label) {
            case "Home":
                tapWordmark(a);
                return;
            case "Profile":
                tapWordmark(a);
                View profil = nonNull("Home footer entry Profil", descStarting(a.body, "Profil"));
                if (!tap(profil)) throw new AssertionError("Profil footer entry not clickable");
                ShadowLooper.idleMainLooper();
                return;
            case "Study":
                // Study sits under Analyse (16 Dec 2026): the Analyse tab, then its "Match study" tile.
                tapTab(a, "Analyse");
                View tile = nonNull("Match study tile", descStarting(a.body, "Match study"));
                if (!tap(tile)) throw new AssertionError("Match study tile not clickable");
                ShadowLooper.idleMainLooper();
                return;
            case "Decide":
                // Decide sits under Learn (16 Dec 2026).
                tapTab(a, "Learn");
                View decide = nonNull("Decide row", textContaining(a.body, "Decide \u2014"));
                if (!tap(decide)) throw new AssertionError("Decide row not clickable");
                ShadowLooper.idleMainLooper();
                return;
            default:
                break;
        }
        tapTab(a, label);
    }

    /** Taps the bottom-nav tab for a label (not a route switch); used by tapNav and the Create route. */
    static void tapTab(MainActivity a, String label) {
        View root = a.getWindow().getDecorView();
        String tabLabel = legacyTab(label);
        View tab = null;
        for (View v : all(root)) {
            String d = desc(v);
            if (d.equals(tabLabel) || d.equals(tabLabel + ", selected")) { tab = v; break; }
        }
        nonNull("nav tab " + label, tab);
        if (!tab.isClickable()) throw new AssertionError("Nav tab not clickable: " + label);
        tab.performClick();
        ShadowLooper.idleMainLooper();
    }

    /** The redesign's way home: the TREQUO wordmark in the header (MainActivity "TREQUO — zur Startseite"). */
    /**
     * Renders Home's degraded path: the curriculum-error state, the only place the redesign kept the
     * environment map and the compact Coach K insight (19fec325 HomeHub "Heute is an issue"; live
     * HomeHub.java:70-75 calls addHomeTools() only when the curriculum is missing, and the
     * addEnvironmentMap doc says "used ONLY by the degraded path"). The curriculum is restored after.
     */
    static void renderDegradedHome(MainActivity a) {
        CurriculumRepository loaded = a.curriculum;
        a.curriculum = null;
        try {
            a.body.removeAllViews();
            a.home.renderHome();
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
        } finally {
            a.curriculum = loaded;
        }
    }

    static void tapWordmark(MainActivity a) {
        View root = a.getWindow().getDecorView();
        View brand = null;
        for (View v : all(root)) if (desc(v).startsWith("TREQUO")) { brand = v; break; }
        nonNull("TREQUO wordmark", brand);
        brand.performClick();
        ShadowLooper.idleMainLooper();
    }

    private static String legacyTab(String label) {
        switch (label) {
            case "Learn": return "Learn";
            default: return label;
        }
    }

    static View screen(MainActivity a) {
        return a.body;
    }

    static int visibleCount(View root, String tag) {
        int n = 0;
        for (View v : all(root)) if (tag.equals(v.getTag()) && v.getVisibility() == View.VISIBLE) n++;
        return n;
    }
}
