package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 10/10 polish pins for Profile / Settings / Backup (4 Dec 2026, worker 6).
 * Pins the observable parts of the polish pass: the dead Settings preview row is gone, the
 * backup card names the file the picker will suggest, the Profile cover kicker is muted, the
 * Add-goal action is secondary (the next-step pill is the screen's one primary), and the
 * evidence-chip captions fit inside their 12dp insets. Written, not run — no Java/Android
 * toolchain on this VM.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProfileSettingsPolishTest {

    private static List<TextView> texts(View root) {
        List<TextView> out = new ArrayList<>();
        if (root instanceof TextView) out.add((TextView) root);
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) out.addAll(texts(g.getChildAt(i)));
        }
        return out;
    }

    private static TextView findText(View root, String exact) {
        for (TextView t : texts(root)) {
            if (exact.equals(String.valueOf(t.getText()))) return t;
        }
        return null;
    }

    private static TextView findTextStarting(View root, String prefix) {
        for (TextView t : texts(root)) {
            if (String.valueOf(t.getText()).startsWith(prefix)) return t;
        }
        return null;
    }

    private static MainActivity activity() {
        // The curriculum parses off the main thread; Profile only builds once it is loaded, so wait for it.
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        return a;
    }

    private static void showPage(MainActivity a, String page) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, page);
        ShadowLooper.idleMainLooper();
    }

    private static LinearLayout renderSettings(MainActivity a) {
        // Settings is an index plus one page per topic (16 Dec 2026): render every page into one tree.
        LinearLayout all = new LinearLayout(a);
        for (String section : new String[]{"", "appearance", "notifications", "learning", "coach", "data", "about"}) {
            LinearLayout body = new LinearLayout(a);
            SettingsScreen.render(a, body, new StoreKeyValue(a.store), () -> {
            }, () -> {
            }, section);
            all.addView(body);
        }
        return all;
    }

    /** The dead preview row is gone: no "PREVIEW" label and no no-op "Primary" pill. */
    @Test
    public void settingsHasNoDeadPreview() {
        MainActivity a = activity();
        LinearLayout body = renderSettings(a);
        for (TextView t : texts(body)) {
            String s = String.valueOf(t.getText());
            assertTrue("dead preview row must be gone: " + s, !"PREVIEW".equals(s) && !"Primary".equals(s));
        }
    }

    /** The backup card names the file the picker will suggest, with today's date. */
    @Test
    public void settingsShowsBackupFilename() {
        MainActivity a = activity();
        LinearLayout body = renderSettings(a);
        TextView file = findTextStarting(body, "File: trequo-backup-");
        assertNotNull("backup card names the file the picker will suggest", file);
        assertTrue("filename ends .json: " + file.getText(),
                String.valueOf(file.getText()).endsWith(".json"));
    }

    /** The Profile cover kicker is muted — gold is reserved for the primary action and key value. */
    @Test
    public void profileCoverKickerIsMuted() throws Exception {
        MainActivity a = activity();
        showPage(a, "profile");
        TextView kicker = findText(a.getWindow().getDecorView(), "Cover story · next step");
        assertNotNull(kicker);
        assertEquals("muted on the dark profile world", ProfileHubArt.labelInk(), kicker.getCurrentTextColor());
    }

    /** "Add goal" is a secondary action: the next-step pill is this screen's one primary. */
    @Test
    public void addGoalIsSecondaryNotPrimary() throws Exception {
        MainActivity a = activity();
        showPage(a, "profile");
        TextView add = findText(a.getWindow().getDecorView(), "Add goal");
        assertNotNull(add);
        assertEquals("secondary: ink text on paper, not the accent pill", TrequoWorld.PROFILE.fg, add.getCurrentTextColor());
    }

    /** Every drawn chip-caption line fits inside the cell's 12dp left/right insets. */
    @Test
    public void chipCaptionLinesFitTheirInsets() {
        MainActivity a = activity();
        LinearLayout host = new LinearLayout(a);
        host.setOrientation(LinearLayout.VERTICAL);
        host.setBackgroundColor(TrequoTheme.BG);
        int pad = TrequoTheme.space(a, 3);
        host.setPadding(pad, pad, pad, pad);
        List<ProfileEvidenceChipRow.Chip> chips = Arrays.asList(
                new ProfileEvidenceChipRow.Chip("TACTICS", "Age-Appropriate pressing trigger recorded", 1f),
                new ProfileEvidenceChipRow.Chip("DECIDE", "No decision attempts are stored here", 0.08f),
                new ProfileEvidenceChipRow.Chip("ANALYSE", "0 logged events", 0.08f));
        ProfileEvidenceChipRow row = new ProfileEvidenceChipRow(a, chips, index -> {
        });
        host.addView(row, new LinearLayout.LayoutParams(-1, -2));
        int w = 1080;
        host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        host.layout(0, 0, w, host.getMeasuredHeight());
        float density = a.getResources().getDisplayMetrics().density;
        float scaled = a.getResources().getDisplayMetrics().scaledDensity;
        float column = (row.getWidth() - 8 * density * (chips.size() - 1)) / chips.size();
        float maxLine = column - 2 * 12 * density;
        Paint p = new Paint();
        p.setTextSize(TrequoTheme.TEXT_CAPTION * scaled);
        for (int i = 0; i < chips.size(); i++) {
            for (String line : row.drawnLines(i)) {
                assertTrue("caption line must fit its 12dp insets: " + line,
                        p.measureText(line) <= maxLine + 0.5f);
            }
        }
    }
}
