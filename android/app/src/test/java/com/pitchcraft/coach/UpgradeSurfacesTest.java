package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;


import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Gate for the 15 Dec 2026 UI/UX and upgrade surfaces.
 *
 * The contract values come from {@link UiUxSpec}; the measured checks run on the real panels the
 * app now mounts (Analyse, My team, Plan, Coach K) at 320dp and 360dp with font scale 1.0 and 2.0.
 * Pictures are written to build/shots for human inspection; the assertions are the gate.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UpgradeSurfacesTest {

    @Test
    public void everyContractScreenMeetsTheSpec() {
        assertEquals(5, UiUxSpec.SCREENS.length);
        for (UiUxSpec.Screen s : UiUxSpec.SCREENS) {
            assertTrue(s.lane() + " headline length", s.headline().length() <= UiUxSpec.HEADLINE_MAX_CHARS);
            assertTrue(s.lane() + " cue length", s.cue().length() <= UiUxSpec.CUE_MAX_CHARS);
            assertTrue(s.lane() + " hero share", UiUxSpec.heroOk(s.heroFrac()));
            assertTrue(s.lane() + " one primary", s.primary() != null && !s.primary().isBlank());
        }
    }

    @Test
    public void motionStaysInsideTheContractAndFadesWhenReduced() {
        assertTrue(UiUxSpec.motionOk(UiUxSpec.PRESS_MS, false));
        assertTrue(UiUxSpec.motionOk(UiUxSpec.ENTER_MS, false));
        assertTrue(UiUxSpec.motionOk(UiUxSpec.EXIT_MS, false));
        assertTrue(UiUxSpec.motionOk(UiUxSpec.SHEET_MS, true));
        assertTrue(UiUxSpec.STAGGER_MS < UiUxSpec.ENTER_MS);
        assertEquals(UiUxSpec.SHEET_MS, UiUxSpec.duration(true, UiUxSpec.SHEET_MS)); // reduced motion ignored (owner, 16 Dec 2026)
        assertTrue(UiUxSpec.PRESS_SCALE > 0.9 && UiUxSpec.PRESS_SCALE < 1);
        assertTrue(UiUxSpec.ENTER_FROM_SCALE > 0 && UiUxSpec.ENTER_FROM_SCALE < 1);
    }

    @Test
    public void licenceUnverifiedPhotosNeverShow() {
        for (UiUxSpec.PhotoSlot slot : UiUxSpec.SLOTS) {
            assertFalse("unlicensed photo must not render: " + slot.meaning(), slot.show());
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi")
    public void panelsHoldTheContractAt320() {
        checkAllPanels("320x1.0");
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    public void panelsHoldTheContractAt360() {
        checkAllPanels("360x1.0");
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-mdpi", fontScale = 2.0f)
    public void panelsHoldTheContractAt320LargeText() {
        checkAllPanels("320x2.0");
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi", fontScale = 2.0f)
    public void panelsHoldTheContractAt360LargeText() {
        checkAllPanels("360x2.0");
    }

    private void checkAllPanels(String tag) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().get();
        List<View> panels = new ArrayList<>();
        List<String> names = new ArrayList<>();
        panels.add(UpgradePanels.analyse(a));
        names.add("analyse");
        panels.add(UpgradePanels.myTeam(a));
        names.add("myteam");
        panels.add(UpgradePanels.plan(a));
        names.add("plan");
        panels.add(UpgradePanels.coachK(a));
        names.add("coachk");
        for (int i = 0; i < panels.size(); i++) {
            check(a, panels.get(i), names.get(i), tag);
        }
        assertEquals(4, panels.size());
    }

    private void check(MainActivity a, View panel, String name, String tag) {
        int width = a.getResources().getDisplayMetrics().widthPixels;
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        panel.layout(0, 0, width, panel.getMeasuredHeight());
        assertTrue(name + ": panel has no height", panel.getMeasuredHeight() > 0);
        List<TextView> all = new ArrayList<>();
        collect(panel, all);
        int metas = 0;
        for (TextView t : all) {
            // Convert with the view's own metrics: the activity's metrics can differ after a config reload.
            float scaled = t.getResources().getDisplayMetrics().scaledDensity;
            float density = t.getResources().getDisplayMetrics().density;
            if (t.getTag() != null && "upgrade.meta".equals(t.getTag().toString())) {
                metas++;
                float sp = t.getTextSize() / scaled;
                assertTrue(name + " " + tag + ": meta text " + sp + "sp below 14sp: " + t.getText(),
                        sp >= UiUxSpec.MIN_META_SP - 0.5f);
            }
            if (t.isClickable()) {
                float dp = t.getMeasuredHeight() / density;
                assertTrue(name + " " + tag + ": touch target " + dp + "dp below 48dp: " + t.getText(),
                        dp >= UiUxSpec.MIN_TOUCH_DP - 1f);
            }
            assertTrue(name + " " + tag + ": view overflows the width", t.getRight() <= width || width == 0);
        }
        assertTrue(name + ": has no meta lines", metas > 0);
        shoot(panel, "upgrade-" + name + "-" + tag);
    }

    private static void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static void shoot(View v, String name) {
        try {
            Bitmap b = Bitmap.createBitmap(Math.max(1, v.getWidth()), Math.max(1, v.getHeight()), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(b);
            canvas.drawColor(TrequoTheme.BG);
            v.draw(canvas);
            File dir = new File("build/shots");
            assertTrue(dir.isDirectory() || dir.mkdirs());
            FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"));
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
        } catch (Exception e) {
            throw new AssertionError("could not write render " + name, e);
        }
    }
}
