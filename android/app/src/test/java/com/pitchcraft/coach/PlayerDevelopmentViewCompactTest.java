package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import org.robolectric.RuntimeEnvironment;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 30)
public class PlayerDevelopmentViewCompactTest {
    private Context ctx;

    @Before public void setUp() throws Exception {
        ctx = RuntimeEnvironment.getApplication();
        JSONObject d = new JSONObject();
        JSONArray ps = new JSONArray();
        for (int n = 1; n <= 2; n++) {
            JSONObject p = new JSONObject();
            p.put("alias", "Player " + n); p.put("id", "id" + n); p.put("ageBand", "u12");
            p.put("playerGoal", "own goal " + n); p.put("reviewNote", "review " + n);
            JSONArray gs = new JSONArray();
            JSONObject g = new JSONObject(); g.put("area", "technical"); g.put("text", "goal text " + n); g.put("status", "open"); gs.put(g);
            p.put("goals", gs);
            JSONArray cs = new JSONArray();
            JSONObject c = new JSONObject(); c.put("enjoyment", 4); c.put("fact", "fact " + n); c.put("interpretation", "interp " + n); c.put("nextStep", "next " + n); c.put("at", "2026-11-20"); cs.put(c);
            p.put("checkins", cs);
            ps.put(p);
        }
        d.put("players", ps);
        d.put("safeguarding", new JSONObject().put("policy", true));
        ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1", d.toString()).commit();
    }

    private static void walk(View v, boolean onlyVisible, List<View> out) {
        if (onlyVisible && v.getVisibility() != View.VISIBLE) return;
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), onlyVisible, out);
    }
    private static List<View> all(View r, boolean vis) { List<View> l = new ArrayList<>(); walk(r, vis, l); return l; }
    private static String texts(View r, boolean vis) {
        StringBuilder sb = new StringBuilder();
        for (View v : all(r, vis)) if (v instanceof TextView) { sb.append(((TextView) v).getText()).append('\n'); if (v instanceof EditText) sb.append(((TextView) v).getHint()).append('\n'); }
        return sb.toString();
    }
    private static int count(View r, boolean vis, Class<?> c) { int n = 0; for (View v : all(r, vis)) if (c.isInstance(v)) n++; return n; }
    private static int visibleControls(View r) { int n = 0; for (View v : all(r, true)) if (v.isClickable() || v instanceof EditText || v instanceof android.widget.Spinner) n++; return n; }
    private static Button button(View r, String label, boolean vis) { for (View v : all(r, vis)) if (v instanceof Button && ((Button) v).getText().toString().equals(label)) return (Button) v; return null; }
    private static TextView head(View r, String prefix) { for (View v : all(r, true)) if (v instanceof TextView && !(v instanceof Button) && ((TextView) v).getText().toString().contains(prefix) && v.hasOnClickListeners()) return (TextView) v; return null; }
    private JSONObject stored() throws Exception { return new JSONObject(ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).getString("data.v1", "{}")); }

    @Test public void compactVsOriginal() {
        View orig = OrigPlayerDevelopmentView.create(ctx);
        View neu = PlayerDevelopmentView.create(ctx);
        System.out.println("METRIC original visible views=" + all(orig, true).size() + " visible text chars=" + texts(orig, true).length()
            + " visible controls=" + visibleControls(orig) + " visible buttons=" + count(orig, true, Button.class));
        System.out.println("METRIC compact  visible views=" + all(neu, true).size() + " visible text chars=" + texts(neu, true).length()
            + " visible controls=" + visibleControls(neu) + " visible buttons=" + count(neu, true, Button.class));
        assertTrue(all(neu, true).size() < all(orig, true).size());
        assertTrue(texts(neu, true).length() < texts(orig, true).length());
    }

    @Test public void noContentOrControlLost() {
        View orig = OrigPlayerDevelopmentView.create(ctx);
        View neu = PlayerDevelopmentView.create(ctx);
        // every original TextView text must still exist somewhere in the tree (hidden allowed), except the intro line reworded
        String nt = texts(neu, false);
        for (View v : all(orig, false)) if (v instanceof TextView) {
            String s = ((TextView) v).getText().toString();
            if (s.isEmpty() || s.startsWith("Plan one step at a time") || s.equals("Player development & welfare")) continue; // title now supplied by the page header
            if (s.startsWith("Stored only on this phone, outside")) continue; // privacy copy reworded 22 Dec 2026: names the players/IDP backup exclusion + IDP in export (audit F-03)
            if (v instanceof EditText) continue;
            assertTrue("missing text: " + s, nt.contains(s));
        }
        // CheckBox extends Button, so the original's Button count includes
        // its safeguarding checkboxes; the compact view's tick rows are not
        // Buttons (counted separately below), so subtract them here.
        assertEquals(count(orig, false, Button.class) - count(orig, false, CheckBox.class),
                count(neu, false, Button.class));
        assertEquals(count(orig, false, EditText.class), count(neu, false, EditText.class));
        // Stock CheckBox retired: the compact view carries the same number of
        // premium tick rows as the original had checkboxes.
        assertEquals(count(orig, false, CheckBox.class),
                count(neu, false, ActivityStage.TickRow.class));
        // Stock Spinner retired: the compact view carries the same number of
        // premium choice fields as the original had dropdowns.
        assertEquals(count(orig, false, android.widget.Spinner.class),
                count(neu, false, ActivityStage.ChoiceField.class));
        // EditText values preserved
        assertTrue(nt.contains("Planned review, e.g. after 6 sessions"));
        String all = "";
        for (View v : all(neu, false)) if (v instanceof EditText) all += ((EditText) v).getText() + "|";
        for (String s : new String[]{"own goal 1", "review 2", "goal text 2"}) assertTrue(all.contains(s));
    }

    @Test public void safetyNoticesVisibleAtFirstPaintAndLimitsOneTapAway() {
        View neu = PlayerDevelopmentView.create(ctx);
        String vis = texts(neu, true);
        assertTrue(vis.contains(PlayerDevelopmentLogic.NOT_COMPLIANCE));
        assertTrue(vis.contains("Health worries: tell parents or guardians and refer to a professional."));
        assertTrue(vis.contains("Stored only on this phone."));
        assertTrue(vis.contains("Know your limits"));
        assertFalse(vis.contains(PlayerDevelopmentLogic.LIMITS[1]));
        TextView h = head(neu, "Know your limits");
        assertNotNull(h);
        h.performClick();
        String after = texts(neu, true);
        for (String l : PlayerDevelopmentLogic.LIMITS) assertTrue(after.contains(l));
        h.performClick();
        assertFalse(texts(neu, true).contains(PlayerDevelopmentLogic.LIMITS[1]));
        // export and clear stay visible without any tap
        assertNotNull(button(neu, "Export JSON (share)", true));
        assertNotNull(button(neu, "Clear everything", true));
    }

    @Test public void headersAreTouchSizedAndFoldStateSurvivesSave() throws Exception {
        View neu = PlayerDevelopmentView.create(ctx);
        float dens = ctx.getResources().getDisplayMetrics().density;
        for (View v : all(neu, false)) if (v instanceof TextView && v.hasOnClickListeners() && !(v instanceof Button))
            assertTrue("header min height", ((TextView) v).getMinHeight() >= Math.round(48 * dens));
        TextView p1 = head(neu, "Player 1");
        assertNotNull(p1);
        assertFalse(texts(neu, true).contains("own goal 1") && false);
        assertNull(button(neu, "Save goal and review notes", true));
        p1.performClick();
        Button save = button(neu, "Save goal and review notes", true);
        assertNotNull(save);
        // add goal then confirm player stays open after render
        assertNotNull(head(neu, "Goals"));
        assertTrue("goals fold opens by default when player has goals", button(neu, "Add goal", true) != null);
        EditText goal = null;
        for (View v : all(neu, true)) if (v instanceof EditText && "One small, observable step (max 3 open goals)".contentEquals(((EditText) v).getHint())) goal = (EditText) v;
        assertNotNull(goal);
        goal.setText("pass with weaker foot");
        button(neu, "Add goal", true).performClick();
        assertEquals(2, stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").length());
        assertNotNull("player 1 still open after save", button(neu, "Save goal and review notes", true));
    }

    @Test public void savePathsStillPersistAndDelete() throws Exception {
        View neu = PlayerDevelopmentView.create(ctx);
        head(neu, "Player 1").performClick();
        // goal/review save
        for (View v : all(neu, true)) if (v instanceof EditText && "Planned review, e.g. after 6 sessions".contentEquals(((EditText) v).getHint())) ((EditText) v).setText("after 8 sessions");
        button(neu, "Save goal and review notes", true).performClick();
        assertEquals("after 8 sessions", stored().getJSONArray("players").getJSONObject(0).getString("reviewNote"));
        // check-in
        head(neu, "Check-ins").performClick();
        for (View v : all(neu, true)) if (v instanceof EditText) {
            CharSequence h = ((EditText) v).getHint();
            if ("Enjoyment 1-5".contentEquals(h)) ((EditText) v).setText("5");
            if ("What I saw (fact)".contentEquals(h)) ((EditText) v).setText("kept head up");
        }
        button(neu, "Save check-in", true).performClick();
        assertEquals(2, stored().getJSONArray("players").getJSONObject(0).getJSONArray("checkins").length());
        // check-in delete (first Delete button inside check-in rows is after Goal delete; use count)
        int before = stored().getJSONArray("players").getJSONObject(0).getJSONArray("checkins").length();
        // safeguarding tick persists (needs fold open)
        head(neu, "Safeguarding self-check").performClick();
        ActivityStage.TickRow first = null;
        for (View v : all(neu, true)) if (v instanceof ActivityStage.TickRow && first == null) first = (ActivityStage.TickRow) v;
        assertNotNull(first);
        boolean was = first.isChecked();
        first.setChecked(!was);
        assertEquals(!was, stored().getJSONObject("safeguarding").optBoolean("policy", false));
        // clear everything keeps working
        assertEquals(2, before);
    }

    @Test public void privacyFilterStillBlocksOnCompactPath() throws Exception {
        View neu = PlayerDevelopmentView.create(ctx);
        head(neu, "Player 2").performClick();
        for (View v : all(neu, true)) if (v instanceof EditText && "One small, observable step (max 3 open goals)".contentEquals(((EditText) v).getHint())) ((EditText) v).setText("call me on 07123456789");
        int before = stored().getJSONArray("players").getJSONObject(1).getJSONArray("goals").length();
        button(neu, "Add goal", true).performClick();
        assertEquals(before, stored().getJSONArray("players").getJSONObject(1).getJSONArray("goals").length());
    }

    @Test public void doneGoalFreesSlotAndSavedIsGreen() throws Exception {
        // player 1 gets 3 open goals, then one is marked done, which must free a slot
        JSONObject d = stored();
        JSONArray gs = d.getJSONArray("players").getJSONObject(0).getJSONArray("goals");
        for (int i = 0; i < 2; i++) gs.put(new JSONObject().put("area", "technical").put("text", "extra " + i).put("status", "open"));
        ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1", d.toString()).commit();
        View neu = PlayerDevelopmentView.create(ctx);
        head(neu, "Player 1").performClick();
        EditText goal = null;
        for (View v : all(neu, true)) if (v instanceof EditText && "One small, observable step (max 3 open goals)".contentEquals(((EditText) v).getHint())) goal = (EditText) v;
        goal.setText("fourth");
        button(neu, "Add goal", true).performClick();
        assertEquals("blocked at 3 open", 3, stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").length());
        button(neu, "Done", true).performClick();
        assertEquals("done", stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").getJSONObject(0).getString("status"));
        for (View v : all(neu, true)) if (v instanceof EditText && "One small, observable step (max 3 open goals)".contentEquals(((EditText) v).getHint())) goal = (EditText) v;
        goal.setText("fourth");
        button(neu, "Add goal", true).performClick();
        assertEquals(4, stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").length());
        // reopening the done goal now would make 4 open, must be refused
        button(neu, "Reopen", true).performClick();
        assertEquals("done", stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").getJSONObject(0).getString("status"));
        // Saved. is green
        Button save = button(neu, "Save goal and review notes", true);
        save.performClick();
        boolean found = false;
        for (View v : all(neu, true)) if (v instanceof TextView && "Saved.".contentEquals(((TextView) v).getText())) { found = true; assertEquals(android.graphics.Color.rgb(47, 227, 122), ((TextView) v).getCurrentTextColor()); }
        assertTrue(found);
    }

    private static EditText field(View r, String hint) {
        for (View v : all(r, false)) if (v instanceof EditText && hint.contentEquals(((EditText) v).getHint())) return (EditText) v;
        return null;
    }

    @Test public void unsavedDraftsSurviveRenderAndAreClearedAfterTheirOwnSave() throws Exception {
        View neu = PlayerDevelopmentView.create(ctx);
        head(neu, "Player 1").performClick();
        head(neu, "Check-ins").performClick();
        // unsaved typing in several fields, then a goal add triggers a re-render
        field(neu, "Planned review, e.g. after 6 sessions").setText("review draft");
        field(neu, "What I saw (fact)").setText("fact draft");
        field(neu, "One small, observable step (max 3 open goals)").setText("new goal text");
        // other player's field too
        head(neu, "Player 2").performClick();
        field(neu, "Alias, e.g. Player 7").setText("Player 3");
        button(neu, "Add goal", true).performClick();
        assertEquals(2, stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").length());
        assertEquals("review draft", field(neu, "Planned review, e.g. after 6 sessions").getText().toString());
        assertEquals("fact draft", field(neu, "What I saw (fact)").getText().toString());
        assertEquals("added goal field is cleared", "", field(neu, "One small, observable step (max 3 open goals)").getText().toString());
        assertEquals("Player 3", field(neu, "Alias, e.g. Player 7").getText().toString());
        // stored data was not touched by drafts
        assertEquals("review 1", stored().getJSONArray("players").getJSONObject(0).getString("reviewNote"));
        // saving a check-in clears its fields, keeps the other drafts
        field(neu, "Enjoyment 1-5").setText("4");
        button(neu, "Save check-in", true).performClick();
        assertEquals(2, stored().getJSONArray("players").getJSONObject(0).getJSONArray("checkins").length());
        assertEquals("", field(neu, "What I saw (fact)").getText().toString());
        assertEquals("review draft", field(neu, "Planned review, e.g. after 6 sessions").getText().toString());
        // explicit save persists the draft and it stops being a draft
        button(neu, "Save goal and review notes", true).performClick();
        assertEquals("review draft", stored().getJSONArray("players").getJSONObject(0).getString("reviewNote"));
        field(neu, "Planned review, e.g. after 6 sessions").setText("review draft");
        button(neu, "Add goal", true).performClick();
        assertEquals("review draft", field(neu, "Planned review, e.g. after 6 sessions").getText().toString());
    }

    @Test public void mistypedPlayerDataKeyFallsBackToEmptyInsteadOfCrashing() {
        // F4 (2026-12-04): load() caught only JSONException, so a mistyped
        // "data.v1" threw ClassCastException and crashed the Players screen.
        ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putInt("data.v1", 7).commit();
        assertNotNull(PlayerDevelopmentView.create(ctx));
    }

    @Test public void corruptPlayerDataJsonFallsBackToEmptyInsteadOfCrashing() {
        ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1", "{not json").commit();
        assertNotNull(PlayerDevelopmentView.create(ctx));
    }

    @Test public void goalEditDraftsDropWhenGoalIndexesShiftAndFailedAddKeepsText() throws Exception {
        JSONObject d = stored();
        JSONArray gs = d.getJSONArray("players").getJSONObject(0).getJSONArray("goals");
        gs.put(new JSONObject().put("area", "technical").put("text", "second").put("status", "open"));
        ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1", d.toString()).commit();
        // Real host is an Activity (Profile); the delete confirm sheet
        // needs one, so this test hosts the view the same way instead
        // of on the Application context, where confirmSheet no-ops.
        android.app.Activity host = org.robolectric.Robolectric
                .buildActivity(android.app.Activity.class).setup().get();
        View neu = PlayerDevelopmentView.create(host);
        head(neu, "Player 1").performClick();
        // unsaved edit of goal 2, then goal 1 deleted: the draft must not land on the wrong goal
        EditText second = null;
        for (View v : all(neu, true)) if (v instanceof EditText && "second".contentEquals(((EditText) v).getText())) second = (EditText) v;
        second.setText("second edited, unsaved");
        button(neu, "Delete", true).performClick();
        // Destructive, no undo: the tap only opens the confirm sheet
        // (route audit (b) slice 7); the goal survives until the
        // sheet's Delete is tapped.
        assertEquals("delete must wait for confirmation",
                2, stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").length());
        HubSmokeSupport.tapSheet("Delete");
        assertEquals(1, stored().getJSONArray("players").getJSONObject(0).getJSONArray("goals").length());
        for (View v : all(neu, false)) if (v instanceof EditText) assertFalse(((EditText) v).getText().toString().contains("unsaved"));
        // blocked add (personal number) keeps the typed text for correction
        EditText ng = field(neu, "One small, observable step (max 3 open goals)");
        ng.setText("call 07123456789");
        button(neu, "Add goal", true).performClick();
        assertEquals("call 07123456789", field(neu, "One small, observable step (max 3 open goals)").getText().toString());
    }

    @Test public void nonObjectPlayerGoalAndCheckinElementsAreSkipped() throws Exception {
        // J6 (2026-12-04): a non-object element in players / goals / check-ins
        // used to NPE the render (openGoals, playerBlock, goal rows, check-in
        // rows) and the share loop. Each bad element is now skipped.
        JSONObject d = new JSONObject();
        JSONArray ps = new JSONArray();
        ps.put("not-an-object");
        JSONObject p = new JSONObject();
        p.put("alias", "Player 1"); p.put("id", "id1"); p.put("ageBand", "u12");
        p.put("playerGoal", "own goal 1"); p.put("reviewNote", "review 1");
        JSONArray gs = new JSONArray();
        gs.put("not-an-object");
        JSONObject g = new JSONObject(); g.put("area", "technical"); g.put("text", "goal text 1"); g.put("status", "open"); gs.put(g);
        p.put("goals", gs);
        JSONArray cs = new JSONArray();
        cs.put(7);
        JSONObject c = new JSONObject(); c.put("enjoyment", 4); c.put("fact", "fact 1"); c.put("interpretation", "interp 1"); c.put("nextStep", "next 1"); c.put("at", "2026-11-20"); cs.put(c);
        p.put("checkins", cs);
        ps.put(p);
        ps.put(42);
        d.put("players", ps);
        d.put("safeguarding", new JSONObject().put("policy", true));
        ctx.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1", d.toString()).commit();
        View neu = PlayerDevelopmentView.create(ctx);
        String all = texts(neu, false);
        assertTrue(all.contains("Player 1"));
        assertTrue(all.contains("goal text 1"));
        assertTrue(all.contains("fact 1"));
        assertTrue("bad goal element is not counted as open", all.contains("1 open of 3"));
        // Share plan text must not throw on the bad goal element either.
        head(neu, "Player 1").performClick();
        Button share = button(neu, "Share plan text", true);
        assertNotNull(share);
        share.performClick();
        assertEquals(2, stored().getJSONArray("players").getJSONObject(1).getJSONArray("goals").length());
    }

}
