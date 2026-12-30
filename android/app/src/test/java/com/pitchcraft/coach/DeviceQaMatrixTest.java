package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Device QA matrix (repeatable, rerun with tools/device-qa/run_device_qa.sh).
 *
 * Renders the core pages at 390 dp and 768 dp, at font scale 1.0 and 2.0, writes one PNG per page and
 * appends findings to build/device-qa/findings.txt. Checks: touch targets under 48 dp, text contrast
 * against the nearest solid background (WCAG AA), and text clipped by its view height.
 *
 * It asserts nothing about the findings: the shell script prints the counts and fails only with --strict.
 * Robolectric renders are not a device or emulator run. Empty, loading and error states are NOT generated
 * here, because each screen builds those differently; they still need per-screen fixtures.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DeviceQaMatrixTest {

    /** Core pages visited in every pass. Missing or throwing pages are recorded as findings, not failures. */
    static final String[] PAGES = {
        "home", "learn", "create", "session", "board", "study", "coach", "decide", "profile", "settings", "feed", "djugend"
    };

    private static final File OUT = new File("build/device-qa");

    @Test @Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
    public void phone390_scale1() throws Exception { pass("w390-f1.0"); }

    @Test @Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi", fontScale = 2.0f)
    public void phone390_scale2() throws Exception { pass("w390-f2.0"); }

    @Test @Config(sdk = 34, qualifiers = "w768dp-h1024dp-xxhdpi")
    public void tablet768_scale1() throws Exception { pass("w768-f1.0"); }

    @Test @Config(sdk = 34, qualifiers = "w768dp-h1024dp-xxhdpi", fontScale = 2.0f)
    public void tablet768_scale2() throws Exception { pass("w768-f2.0"); }

    private void pass(String tag) throws Exception {
        File dir = new File(OUT, tag);
        dir.mkdirs();
        List<String> findings = new ArrayList<>();
        MainActivity a = HubSmokeSupport.boot();
        for (String page : PAGES) {
            try {
                a.showPage(page);
                ShadowLooper.idleMainLooper();
                View root = a.getWindow().getDecorView();
                int w = a.getResources().getDisplayMetrics().widthPixels;
                root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                int h = Math.max(1, root.getMeasuredHeight());
                root.layout(0, 0, w, h);
                ShadowLooper.idleMainLooper();
                checkTargets(page, root, findings, a.getResources().getDisplayMetrics().density);
                checkText(page, root, findings, a.getResources().getDisplayMetrics());
                save(root, w, h, new File(dir, page + ".png"));
            } catch (Throwable t) {
                findings.add(page + "\trender\tthrew " + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }
        try (PrintWriter pw = new PrintWriter(new java.io.FileWriter(new File(OUT, "findings.txt"), true))) {
            pw.println("## " + tag);
            for (String f : findings) pw.println(f);
        }
    }

    private static void checkTargets(String page, View root, List<String> out, float density) {
        for (View v : HubSmokeSupport.all(root)) {
            if (!v.isShown() || !v.isClickable() || v.getVisibility() != View.VISIBLE) continue;
            float wDp = v.getWidth() / density, hDp = v.getHeight() / density;
            if (wDp <= 0 || hDp <= 0) continue;
            if (wDp < 48f || hDp < 48f) {
                out.add(page + "\ttarget\t" + v.getClass().getSimpleName() + " " + Math.round(wDp) + "x"
                        + Math.round(hDp) + "dp " + label(v));
            }
        }
    }

    private static void checkText(String page, View root, List<String> out, android.util.DisplayMetrics dm) {
        for (View v : HubSmokeSupport.all(root)) {
            if (!(v instanceof TextView) || !v.isShown()) continue;
            TextView tv = (TextView) v;
            if (tv.getText() == null || tv.getText().toString().trim().isEmpty()) continue;
            if (tv.getLayout() != null && v.getHeight() > 0 && v.getHeight() + 1 < tv.getLayout().getHeight()) {
                out.add(page + "\tclipped\t" + label(v) + " text " + tv.getLayout().getHeight() + "px in view " + v.getHeight() + "px"
                        + fixedAncestor(v, dm.density));
            }
            int bg = solidBackground(v);
            if (bg == 0) continue; // no solid background found: not checked, not counted as a pass
            int fg = tv.getCurrentTextColor();
            if (Color.alpha(fg) < 255) fg = composite(fg, bg);
            double ratio = contrast(fg, bg);
            float sp = tv.getTextSize() / dm.scaledDensity;
            boolean bold = tv.getTypeface() != null && tv.getTypeface().isBold();
            double need = (sp >= 18f || (sp >= 14f && bold)) ? 3.0 : 4.5;
            if (ratio < need) {
                out.add(page + "\tcontrast\t" + label(v) + " " + String.format("%.2f", ratio) + ":1 needs " + need + ":1 \""
                        + shorten(tv.getText().toString()) + "\"");
            }
        }
    }

    /**
     * Background of the nearest ancestor (or the view itself) that paints one. Only solid ColorDrawables are
     * read; gradients, shapes and images return 0 (unchecked) instead of a misleading paler ancestor colour.
     */
    private static int solidBackground(View v) {
        View p = v;
        while (p != null) {
            if (p.getBackground() != null) {
                if (p.getBackground() instanceof ColorDrawable) {
                    int c = ((ColorDrawable) p.getBackground()).getColor();
                    if (Color.alpha(c) == 0) return 0;
                    return Color.alpha(c) == 255 ? c : composite(c, 0xFFFFFFFF);
                }
                return 0;
            }
            p = p.getParent() instanceof View ? (View) p.getParent() : null;
        }
        return 0;
    }

    private static int composite(int fg, int bg) {
        int a = Color.alpha(fg);
        int r = (Color.red(fg) * a + Color.red(bg) * (255 - a)) / 255;
        int g = (Color.green(fg) * a + Color.green(bg) * (255 - a)) / 255;
        int b = (Color.blue(fg) * a + Color.blue(bg) * (255 - a)) / 255;
        return Color.rgb(r, g, b);
    }

    static double contrast(int fg, int bg) {
        double l1 = luminance(fg), l2 = luminance(bg);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    static double luminance(int c) {
        double r = lin(Color.red(c) / 255.0), g = lin(Color.green(c) / 255.0), b = lin(Color.blue(c) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lin(double x) {
        return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4);
    }

    private static String label(View v) {
        if (v.getContentDescription() != null) return "\"" + shorten(v.getContentDescription().toString()) + "\"";
        if (v instanceof TextView && ((TextView) v).getText() != null) return "\"" + shorten(((TextView) v).getText().toString()) + "\"";
        return "(no label)";
    }

    private static String shorten(String s) {
        String t = s.replace('\n', ' ').replace('\t', ' ').trim();
        return t.length() > 40 ? t.substring(0, 40) + "..." : t;
    }

    private static void save(View root, int w, int h, File file) throws Exception {
        int capped = Math.min(h, 6000);
        Bitmap bmp = Bitmap.createBitmap(w, capped, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        try (FileOutputStream out = new FileOutputStream(file)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    /** Names the nearest ancestor with a fixed pixel height, the usual cause of clipped text, to speed up the fix. */
    private static String fixedAncestor(View v, float density) {
        String own = "";
        if (v.getLayoutParams() != null && v.getLayoutParams().height > 0) {
            own = " [own height " + Math.round(v.getLayoutParams().height / density) + "dp]";
        }
        if (v instanceof TextView && ((TextView) v).getMaxLines() < 100) {
            own += " [maxLines " + ((TextView) v).getMaxLines() + "]";
        }
        if (v.getParent() instanceof View) own += " [parent " + v.getParent().getClass().getSimpleName() + "]";
        return own + fixedAncestor0(v, density);
    }

    private static String fixedAncestor0(View v, float density) {
        for (android.view.ViewParent p = v.getParent(); p instanceof View; p = p.getParent()) {
            View pv = (View) p;
            if (pv.getLayoutParams() != null && pv.getLayoutParams().height > 0) {
                return " [fixed " + Math.round(pv.getLayoutParams().height / density) + "dp: " + pv.getClass().getSimpleName()
                        + (pv.getTag() != null ? " tag=" + pv.getTag() : "") + "]";
            }
        }
        return "";
    }
}
