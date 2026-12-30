package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Capability-verdict evidence frames (content/data flip criterion 4,
 * 2026-12-30): the StatsBomb xG-allowed / Wyscout xG-withheld verdict
 * pair rendered EN + DE, inspected frames owed. cap-* prefix is grouped
 * first by render_contact_sheet.py and prioritised first by the Sengi
 * publish step so these frames survive the capped subset.
 *
 * Honest scope: the only production verdictLines renderer is
 * MatchLabOutcomeCard on the StatsBomb sample study card, whose
 * provenance line is hardcoded "StatsBomb Open Data" — there is no
 * reachable Wyscout match-card route to screenshot, and rendering a
 * Wyscout fixture through that card would print false provenance.
 * This harness therefore renders the verdict block with the exact
 * kicker/text calls MatchLabOutcomeCard.render uses, fed by the
 * production MatchCapability.ofStoredEvents builder on StatsBomb-like
 * events (provider xG on shots) and Wyscout-like events (shots, no
 * provider xG), mirroring MatchLabOutcomeTest fixtures. It proves the
 * verdict text renders EN/DE; it does not prove a Wyscout card route.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CapabilityVerdictShotsTest {

    private static int nextIndex;

    private static StatsBombStore.Event ev(String type, String team,
                                           int minute, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.index = nextIndex++;
        e.id = "ev-" + e.index;
        e.period = 1;
        e.minute = minute;
        e.second = 0;
        e.type = type;
        e.team = team;
        e.player = "P";
        e.x = "Shot".equals(type) ? 90.0 : 10.0;
        e.y = 40.0;
        e.xg = xg;
        return e;
    }

    /** StatsBomb-like: named players, provider xG on shots, score. */
    private static MatchCapability statsBomb() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            events.add(ev("Pass", "A", i * 4, null));
            events.add(ev("Shot", "A", i * 4, 0.40));
            events.add(ev("Pass", "B", i * 4 + 2, null));
            events.add(ev("Shot", "B", i * 4 + 2, 0.20));
        }
        return MatchCapability.ofStoredEvents(events, 2, 1);
    }

    /** Wyscout-like: same shots, no provider xG, no score. */
    private static MatchCapability wyscout() {
        nextIndex = 0;
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            events.add(ev("Pass", "A", i * 4, null));
            events.add(ev("Shot", "A", i * 4, null));
            events.add(ev("Pass", "B", i * 4 + 2, null));
            events.add(ev("Shot", "B", i * 4 + 2, null));
        }
        return MatchCapability.ofStoredEvents(events, null, null);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static String visibleTexts(MainActivity a) {
        List<View> all = new ArrayList<>();
        collect(a.getWindow().getDecorView(), all);
        StringBuilder sb = new StringBuilder();
        for (View v : all) {
            if (v.getVisibility() != View.VISIBLE) continue;
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null) sb.append(t).append('\n');
            }
        }
        return sb.toString();
    }

    private static TextView textContaining(MainActivity a, String part) {
        List<View> all = new ArrayList<>();
        collect(a.body, all);
        for (View v : all) {
            if (v instanceof TextView
                    && ((TextView) v).getText().toString().contains(part)) {
                return (TextView) v;
            }
        }
        return null;
    }

    private static int absTop(View v, View root) {
        int y = 0;
        View c = v;
        while (c != null && c != root) {
            y += c.getTop();
            if (c.getParent() instanceof ScrollView) {
                y -= ((ScrollView) c.getParent()).getScrollY();
            }
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        return y;
    }

    /** Render one verdict block into the shell body, assert the exact
     *  xG verdict line is present (and its opposite absent), scroll it
     *  into the viewport, and shoot. */
    private static void verdictFrame(MainActivity a, String heading,
                                     MatchCapability capability,
                                     boolean german, String xgLine,
                                     String oppositeLine, String name)
            throws Exception {
        a.body.removeAllViews();
        a.body.addView(ReviewUi.text(a, heading,
                TrequoTheme.TEXT_BODY, ReviewUi.INK, true));
        a.body.addView(PremiumUi.kicker(a, german
                ? "WAS DIESES SPIEL TRÄGT" : "WHAT THIS MATCH CAN SUPPORT"));
        for (String verdict : capability.verdictLines(german)) {
            a.body.addView(ReviewUi.text(a, verdict,
                    TrequoTheme.TEXT_CAPTION, ReviewUi.MUTED, false));
        }
        ShadowLooper.idleMainLooper();
        String texts = visibleTexts(a);
        assertTrue(name + " heading rendered", texts.contains(heading));
        assertTrue(name + " xG verdict rendered: " + xgLine,
                texts.contains(xgLine));
        assertFalse(name + " opposite xG verdict must not render",
                texts.contains(oppositeLine));
        assertEquals(name + " verdict count", 8,
                capability.verdictLines(german).size());

        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        View root = a.getWindow().getDecorView();
        for (int pass = 0; pass < 2; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            ShadowLooper.idleMainLooper();
        }
        TextView xg = textContaining(a, xgLine);
        assertNotNull(name + " xG verdict view", xg);
        if (a.pageScroll != null) {
            int top = absTop(xg, root);
            if (top < 0 || top > h - xg.getHeight()) {
                a.pageScroll.scrollTo(0, Math.max(0,
                        a.pageScroll.getScrollY() + top - h / 3));
                ShadowLooper.idleMainLooper();
                root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, w, h);
                ShadowLooper.idleMainLooper();
            }
        }
        int top = absTop(xg, root);
        assertTrue(name + " xG verdict inside frame top=" + top + " h=" + h,
                top >= 0 && top < h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        System.out.println("CAP-SHOT " + name + " " + w + "x" + h
                + " " + out.length() + "B xgTop=" + top);
        assertTrue(name + " shot non-empty", out.length() > 0);
    }

    private static void pair(MainActivity a, boolean german, String suffix)
            throws Exception {
        MatchCapability sb = statsBomb();
        MatchCapability ws = wyscout();
        assertTrue("StatsBomb xG allowed",
                sb.verdict(MatchCapability.Analysis.XG_STORY).allowed);
        assertFalse("Wyscout xG withheld",
                ws.verdict(MatchCapability.Analysis.XG_STORY).allowed);
        String allowed = german
                ? "xG-Geschichte: möglich — Anbieter-xG bei Schüssen; Chancenqualität lesbar"
                : "xG story: allowed — provider xG on shots; chance quality can be read";
        String withheld = german
                ? "xG-Geschichte: zurückgehalten — kein Anbieter-xG für dieses Spiel; Schusszahlen sind kein xG und keines wird anmodelliert. Nächster Schritt: StatsBomb-Spiel oder eigener xG-Import"
                : "xG story: withheld — no provider xG for this match; shot counts are not xG and none is modelled on. Next: StatsBomb-covered match or own xG import";
        verdictFrame(a, german
                        ? "StatsBomb-Ereignisse · Anbieter-xG"
                        : "StatsBomb events · provider xG",
                sb, german, allowed, withheld,
                "cap-statsbomb-xg-allowed-" + suffix);
        verdictFrame(a, german
                        ? "Wyscout-Ereignisse · kein Anbieter-xG"
                        : "Wyscout events · no provider xG",
                ws, german, withheld, allowed,
                "cap-wyscout-xg-withheld-" + suffix);
    }

    @Test
    public void en411CapabilityVerdictPair() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        pair(HubSmokeSupport.boot(), false, "411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void de411CapabilityVerdictPair() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        pair(HubSmokeSupport.boot(), true, "de411");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void en320XlCapabilityVerdictPair() throws Exception {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        pair(HubSmokeSupport.boot(), false, "320xl");
    }
}
