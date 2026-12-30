/* Test fixture: the pre-compaction view (b20f927), renamed, so the compact view can be compared against it. Instinct, 2026-11-25. */
package com.pitchcraft.coach;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import java.util.ArrayList;
import java.util.List;

/* Player development and welfare screen (Instinct, 2026-11-25). NOT COMPILED OR RUN ON A DEVICE:
   the author's environment had no Android SDK. Logic is in PlayerDevelopmentLogic (compiled and
   checked with plain javac). Data lives in its own SharedPreferences file "pitchcraft_playerdev",
   deliberately outside PitchCraftStore so it is not part of its snapshot/backup/sync. */
final class OrigPlayerDevelopmentView {
    private static final int INK = Color.rgb(243, 247, 255);
    private static final int MUTED = Color.rgb(151, 165, 201);
    private static final int GREEN = Color.rgb(47, 227, 122);
    private static final int RED = Color.rgb(255, 84, 112);
    private static final String FILE = "pitchcraft_playerdev";
    private static final String KEY = "data.v1";

    private final Context context;
    private final SharedPreferences prefs;
    private final LinearLayout root;
    private JSONObject data;

    private OrigPlayerDevelopmentView(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        this.root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        load();
        render();
    }

    /** Returns a view to add to the page body. */
    static View create(Context context) { return new OrigPlayerDevelopmentView(context).root; }

    private void load() {
        try { data = new JSONObject(prefs.getString(KEY, "{}")); } catch (JSONException e) { data = new JSONObject(); }
        try {
            if (!data.has("players")) data.put("players", new JSONArray());
            if (!data.has("safeguarding")) data.put("safeguarding", new JSONObject());
        } catch (JSONException ignored) { }
    }

    private void save() { prefs.edit().putString(KEY, data.toString()).apply(); }

    private int dp(int v) { return Math.round(v * context.getResources().getDisplayMetrics().density); }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(15), dp(14), dp(15), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(40, 255, 255, 255));
        bg.setCornerRadius(dp(18));
        box.setBackground(bg);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, dp(8), 0, dp(8));
        box.setLayoutParams(p);
        return box;
    }

    private EditText edit(String hint) {
        EditText e = new EditText(context);
        e.setHint(hint);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setTextSize(14);
        e.setSingleLine(true);
        return e;
    }

    private Button button(String label, int color, View.OnClickListener l) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(color);
        b.setOnClickListener(l);
        return b;
    }

    private void confirm(String message, Runnable yes) {
        new AlertDialog.Builder(context).setMessage(message)
            .setPositiveButton("Delete", (d, w) -> yes.run())
            .setNegativeButton("Cancel", null).show();
    }

    private void render() {
        root.removeAllViews();
        root.addView(text("Player development & welfare", 22, INK, true));
        root.addView(text("Plan one step at a time and check how players feel. Notes stay on this device. Use aliases or initials only.", 14, MUTED, false));

        LinearLayout warn = card();
        warn.addView(text(PlayerDevelopmentLogic.NOT_COMPLIANCE, 13, Color.rgb(255, 176, 61), false));
        root.addView(warn);

        // players
        LinearLayout players = card();
        players.addView(text("Players (aliases)", 16, INK, true));
        EditText alias = edit("Alias, e.g. Player 7");
        Spinner age = new Spinner(context);
        age.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, PlayerDevelopmentLogic.AGE_LABELS));
        TextView err = text("", 13, RED, false);
        players.addView(alias);
        players.addView(age);
        players.addView(button("Add player", GREEN, v -> {
            String problem = PlayerDevelopmentLogic.checkAlias(alias.getText().toString());
            if (problem != null) { err.setText(problem); return; }
            try {
                JSONObject p = new JSONObject();
                p.put("alias", alias.getText().toString().trim());
                p.put("id", "p" + Long.toString(System.currentTimeMillis(), 36) + data.getJSONArray("players").length());
                p.put("ageBand", PlayerDevelopmentLogic.AGE_IDS[age.getSelectedItemPosition()]);
                p.put("goals", new JSONArray());
                p.put("playerGoal", "");
                p.put("checkins", new JSONArray());
                p.put("reviewNote", "");
                data.getJSONArray("players").put(p);
                save();
                render();
            } catch (JSONException e) { err.setText("Could not save."); }
        }));
        players.addView(err);
        JSONArray arr = data.optJSONArray("players");
        for (int i = 0; arr != null && i < arr.length(); i++) players.addView(playerBlock(arr.optJSONObject(i), i, err));
        root.addView(players);

        // load check
        LinearLayout load = card();
        load.addView(text("Weekly load conversation check", 16, INK, true));
        load.addView(text("Questions to ask players and parents. Not limits, not medical clearance, not injury prediction.", 13, MUTED, false));
        for (String q : PlayerDevelopmentLogic.LOAD_QUESTIONS) load.addView(text("\u2022 " + q, 13, INK, false));
        EditText rest = edit("Full days off football per week"); rest.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); rest.setText("2");
        EditText off = edit("Weeks off football per year"); off.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); off.setText("8");
        EditText other = edit("Other teams"); other.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); other.setText("0");
        LinearLayout out = new LinearLayout(context); out.setOrientation(LinearLayout.VERTICAL);
        load.addView(rest); load.addView(off); load.addView(other);
        load.addView(button("Check", GREEN, v -> {
            out.removeAllViews();
            for (String f : PlayerDevelopmentLogic.loadCheck(num(rest), num(off), num(other))) out.addView(text(f, 13, INK, false));
        }));
        load.addView(out);
        root.addView(load);

        // safeguarding
        LinearLayout sg = card();
        sg.addView(text("Safeguarding self-check", 16, INK, true));
        sg.addView(text("Reflection prompts, not a certificate. Rules differ by country and club. FIFA's toolkit is written for associations; your own duties come from your association, club and national law.", 13, MUTED, false));
        JSONObject ticks = data.optJSONObject("safeguarding");
        for (int i = 0; i < PlayerDevelopmentLogic.SAFEGUARDING_IDS.length; i++) {
            final String id = PlayerDevelopmentLogic.SAFEGUARDING_IDS[i];
            CheckBox cb = new CheckBox(context);
            cb.setText(PlayerDevelopmentLogic.SAFEGUARDING_QUESTIONS[i]);
            cb.setTextColor(INK);
            cb.setTextSize(13);
            cb.setChecked(ticks != null && ticks.optBoolean(id, false));
            cb.setOnCheckedChangeListener((b, checked) -> {
                try { data.getJSONObject("safeguarding").put(id, checked); save(); } catch (JSONException ignored) { }
            });
            sg.addView(cb);
        }
        root.addView(sg);

        // data
        LinearLayout dc = card();
        dc.addView(text("Your data on this device", 16, INK, true));
        dc.addView(text("Stored only on this phone, outside the app's general backup. Free-text notes can still be sensitive even with aliases. The input filter catches a few obvious things and is not privacy protection. Export shares a JSON file as text through the Android share sheet, only when you choose it.", 13, MUTED, false));
        dc.addView(button("Export JSON (share)", GREEN, v -> shareWithWarning(exportJson(), "PitchCraft player development export")));
        dc.addView(button("Clear everything", RED, v -> confirm("Delete all player notes and safeguarding ticks from this device? This cannot be undone.", () -> {
            prefs.edit().remove(KEY).apply(); load(); render();
        })));
        root.addView(dc);

        LinearLayout lim = card();
        lim.addView(text("Know your limits", 16, INK, true));
        for (String l : PlayerDevelopmentLogic.LIMITS) lim.addView(text("\u2022 " + l, 13, INK, false));
        root.addView(lim);

        LinearLayout src = card();
        src.addView(text("Sources read 2026-11-25", 16, INK, true));
        src.addView(text("IOC consensus statement on youth athletic development, BJSM 2015;49:843 (full text). AAP 2016 specialization report (AAP News summary only). FIFA Guardians toolkit (via a mirror; written for member associations). CDC HEADS UP coaches fact sheet. Age-group prompts are coach judgement informed by these.", 13, MUTED, false));
        root.addView(src);
    }

    private View playerBlock(JSONObject p, int index, TextView err) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(10), 0, dp(10));
        JSONArray checkins = p.optJSONArray("checkins");
        List<Integer> ratings = new ArrayList<>();
        for (int i = 0; checkins != null && i < checkins.length(); i++) ratings.add(checkins.optJSONObject(i).optInt("enjoyment", 3));
        box.addView(text(p.optString("alias") + " \u00b7 " + ageLabel(p.optString("ageBand")), 15, INK, true));
        box.addView(text("Age-group prompts are coach judgement informed by IOC 2015 and AAP 2016 (News summary). Children of the same age mature at very different rates.", 12, MUTED, false));
        box.addView(text(PlayerDevelopmentLogic.enjoymentPrompt(ratings), 13, Color.rgb(212, 247, 74), false));

        EditText playerGoal = edit("Player's own goal (in their words)");
        playerGoal.setText(p.optString("playerGoal"));
        EditText review = edit("Planned review, e.g. after 6 sessions");
        review.setText(p.optString("reviewNote"));
        box.addView(playerGoal);
        box.addView(review);
        box.addView(button("Save goal and review notes", GREEN, v -> {
            String pg = playerGoal.getText().toString();
            String rv = review.getText().toString();
            String problem = pg.trim().isEmpty() ? null : PlayerDevelopmentLogic.checkText(pg);
            if (problem == null && !rv.trim().isEmpty()) problem = PlayerDevelopmentLogic.checkText(rv);
            if (problem != null) { err.setText(problem); return; }
            try { p.put("playerGoal", pg.trim()); p.put("reviewNote", rv.trim()); save(); err.setText("Saved."); } catch (JSONException e) { err.setText("Could not save."); }
        }));

        JSONArray goals = p.optJSONArray("goals");
        for (int i = 0; goals != null && i < goals.length(); i++) {
            final int gi = i;
            final JSONObject g = goals.optJSONObject(i);
            box.addView(text(areaLabel(g.optString("area")) + ("done".equals(g.optString("status")) ? " (done)" : ""), 12, GREEN, true));
            EditText ge = edit("Goal");
            ge.setText(g.optString("text"));
            box.addView(ge);
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(button("Save edit", GREEN, v -> {
                String problem = PlayerDevelopmentLogic.checkText(ge.getText().toString());
                if (problem != null) { err.setText(problem); ge.setText(g.optString("text")); return; }
                try { g.put("text", ge.getText().toString().trim()); save(); err.setText("Saved."); } catch (JSONException e) { err.setText("Could not save."); }
            }));
            row.addView(button("done".equals(g.optString("status")) ? "Reopen" : "Done", INK, v -> {
                try { g.put("status", "done".equals(g.optString("status")) ? "open" : "done"); save(); render(); } catch (JSONException e) { err.setText("Could not save."); }
            }));
            row.addView(button("Delete", RED, v -> { goals.remove(gi); save(); render(); }));
            box.addView(row);
        }
        Spinner area = new Spinner(context);
        area.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_spinner_dropdown_item, PlayerDevelopmentLogic.AREA_LABELS));
        EditText goal = edit("One small, observable step (max 3 goals)");
        box.addView(area);
        box.addView(goal);
        box.addView(button("Add goal", GREEN, v -> {
            String problem = PlayerDevelopmentLogic.checkText(goal.getText().toString());
            if (problem == null && goals != null && goals.length() >= 3) problem = "Keep to 3 goals at a time. Finish or drop one first.";
            if (problem != null) { err.setText(problem); return; }
            try {
                JSONObject g = new JSONObject();
                g.put("area", PlayerDevelopmentLogic.AREA_IDS[area.getSelectedItemPosition()]);
                g.put("text", goal.getText().toString().trim());
                g.put("status", "open");
                p.getJSONArray("goals").put(g);
                save(); render();
            } catch (JSONException e) { err.setText("Could not save."); }
        }));

        box.addView(text("Check-in: what did I see (fact) and what do I think it means (interpretation)?", 13, MUTED, false));
        EditText enjoy = edit("Enjoyment 1-5"); enjoy.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        EditText fact = edit("What I saw (fact)");
        EditText interp = edit("What I think it means");
        EditText next = edit("Next step agreed");
        box.addView(enjoy); box.addView(fact); box.addView(interp); box.addView(next);
        box.addView(button("Save check-in", GREEN, v -> {
            int e = num(enjoy);
            String problem = PlayerDevelopmentLogic.checkText(fact.getText().toString());
            if (problem == null && !interp.getText().toString().trim().isEmpty()) problem = PlayerDevelopmentLogic.checkText(interp.getText().toString());
            if (problem == null && !next.getText().toString().trim().isEmpty()) problem = PlayerDevelopmentLogic.checkText(next.getText().toString());
            if (problem == null && (e < 1 || e > 5)) problem = "Rate enjoyment 1 to 5.";
            if (problem != null) { err.setText(problem); return; }
            try {
                JSONObject c = new JSONObject();
                c.put("enjoyment", e);
                c.put("fact", fact.getText().toString().trim());
                c.put("interpretation", interp.getText().toString().trim());
                c.put("nextStep", next.getText().toString().trim());
                c.put("at", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
                p.getJSONArray("checkins").put(c);
                save(); render();
            } catch (JSONException ex) { err.setText("Could not save."); }
        }));
        for (int i = 0; checkins != null && i < checkins.length(); i++) {
            final int ci = i;
            JSONObject c = checkins.optJSONObject(i);
            LinearLayout row = new LinearLayout(context);
            TextView t = text(c.optString("at") + " \u00b7 enjoyment " + c.optInt("enjoyment") + "/5 \u00b7 saw: " + c.optString("fact")
                + (c.optString("interpretation").isEmpty() ? "" : " \u00b7 thinks: " + c.optString("interpretation"))
                + (c.optString("nextStep").isEmpty() ? "" : " \u00b7 next: " + c.optString("nextStep")), 12, MUTED, false);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(t);
            row.addView(button("Delete", RED, v -> { checkins.remove(ci); save(); render(); }));
            box.addView(row);
        }
        box.addView(button("Share plan text", INK, v -> {
            List<String> lines = new ArrayList<>();
            for (int i = 0; goals != null && i < goals.length(); i++) lines.add(goals.optJSONObject(i).optString("area") + ": " + goals.optJSONObject(i).optString("text"));
            shareWithWarning(PlayerDevelopmentLogic.planText(p.optString("alias"), ageLabel(p.optString("ageBand")), p.optString("playerGoal"), lines, p.optString("reviewNote")),
                "Development plan");
        }));
        final JSONArray all = data.optJSONArray("players");
        box.addView(button("Delete player", RED, v -> confirm("Delete this player and all their notes from this device?", () -> { all.remove(index); save(); render(); })));
        return box;
    }

    private static String ageLabel(String id) {
        for (int i = 0; i < PlayerDevelopmentLogic.AGE_IDS.length; i++) if (PlayerDevelopmentLogic.AGE_IDS[i].equals(id)) return PlayerDevelopmentLogic.AGE_LABELS[i];
        return id;
    }

    private static String areaLabel(String id) {
        for (int i = 0; i < PlayerDevelopmentLogic.AREA_IDS.length; i++) if (PlayerDevelopmentLogic.AREA_IDS[i].equals(id)) return PlayerDevelopmentLogic.AREA_LABELS[i];
        return id;
    }

    /** Same shape as the web export. */
    private String exportJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("app", "pitchcraft-player-development");
            o.put("exported", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
            o.put("players", data.optJSONArray("players"));
            o.put("safeguarding", data.optJSONObject("safeguarding"));
            return o.toString(2);
        } catch (JSONException e) { return "{}"; }
    }

    private void shareWithWarning(String payload, String subject) {
        new AlertDialog.Builder(context).setMessage(PlayerDevelopmentLogic.SHARE_WARNING)
            .setPositiveButton("Choose where to share", (d, w) -> {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_SUBJECT, subject);
                send.putExtra(Intent.EXTRA_TEXT, payload);
                Intent chooser = Intent.createChooser(send, subject);
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(chooser);
            })
            .setNegativeButton("Cancel", null).show();
    }

    private static int num(EditText e) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException ex) { return 0; }
    }
}
