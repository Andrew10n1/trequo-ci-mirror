package com.pitchcraft.coach;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* Player development and welfare screen (Instinct, 2026-11-25). NOT COMPILED OR RUN ON A DEVICE:
   the author's environment had no Android SDK. Logic is in PlayerDevelopmentLogic (compiled and
   checked with plain javac). Data lives in its own SharedPreferences file "pitchcraft_playerdev",
   deliberately outside PitchCraftStore so it is not part of its snapshot/backup/sync. */
final class PlayerDevelopmentView {
    private static final int INK = TrequoTheme.TEXT;
    private static final int MUTED = TrequoTheme.TEXT_MUTED;
    private static final int GREEN = TrequoTheme.SUCCESS;
    private static final int RED = TrequoTheme.ERROR;
    private static final String FILE = "pitchcraft_playerdev";
    private static final String KEY = "data.v1";

    private final Context context;
    private final SharedPreferences prefs;
    private final LinearLayout root;
    private JSONObject data;
    /* Unsaved typing survives a re-render (goal add, check-in save, player delete). A draft is {value the field showed when typed in, typed text}.
       It is applied only while the stored value is unchanged, so it never overwrites newer saved data. */
    private final Map<String, String[]> drafts = new HashMap<>();
    private final Map<String, String> shown = new HashMap<>();
    private String skipPrefix;
    /* Which folds are open. Kept across render() so saving does not collapse what the coach was working in. */
    private final Map<String, Boolean> openState = new HashMap<>();
    /* Spinner picks (add-player age band, new-goal focus area) survive a re-render the same way typing does,
       so an unrelated save or delete cannot silently reset a choice the coach already made. */
    private final Map<String, Integer> spinnerPicks = new HashMap<>();

    private PlayerDevelopmentView(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        this.root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        load();
        render();
    }

    /** Returns a view to add to the page body. */
    static View create(Context context) { return new PlayerDevelopmentView(context).root; }

    private void load() {
        String rawData = prefs.getString(KEY, "{}");
        try { data = new JSONObject(rawData); } catch (Exception e) {
            // Corrupt player file: quarantine before any save can overwrite it.
            PitchCraftStore.quarantineIn(prefs, KEY, rawData);
            data = new JSONObject();
        }
        try {
            if (!data.has("players")) data.put("players", new JSONArray());
            if (!data.has("safeguarding")) data.put("safeguarding", new JSONObject());
        } catch (JSONException e) {
                android.util.Log.w("TrequoCode", "Player-development store structure not initialised: "
                        + e.getClass().getSimpleName());
            }
    }

    private void save() { prefs.edit().putString(KEY, data.toString()).apply(); }


    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, PremiumUi.dp(context, 3), 0, PremiumUi.dp(context, 3));
        return t;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        // flat section: hairline above, no box (the safety notice below keeps its own tinted fill)
        android.view.View rule = new android.view.View(context);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        box.addView(rule, new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(context, 1) / 2)));
        box.setPadding(0, 0, 0, PremiumUi.dp(context, 2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(0, PremiumUi.dp(context, 2), 0, PremiumUi.dp(context, 2));
        box.setLayoutParams(p);
        return box;
    }

    private EditText edit(String hint) {
        EditText e = new EditText(context);
        e.setHint(hint);
        e.setSingleLine(true);
        // Deep plate + gold hairline, never the stock underline.
        ActivityStage.styleInput(e);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED);
        e.setTextSize(TrequoTheme.TEXT_BODY);
        return e;
    }

    private Button button(String label, int color, View.OnClickListener l) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        b.setMinHeight(PremiumUi.dp(context, 48));
        b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        b.setOnClickListener(l);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(PremiumUi.dp(context, TrequoTheme.snapRadiusDp(14)));
        if (color == GREEN) {
            // primary: filled accent
            bg.setColor(TrequoTheme.accent());
            b.setTextColor(TrequoTheme.onAccent());
            b.setBackground(bg);
        } else if (color == RED) {
            // destructive: outlined only, so it never matches the weight of a primary action
            bg.setColor(android.graphics.Color.TRANSPARENT);
            bg.setStroke(Math.max(1, PremiumUi.dp(context, 1)), RED);
            b.setTextColor(RED);
            b.setBackground(bg);
        } else {
            // secondary: plain text link
            b.setBackground(null);
            b.setTextColor(TrequoTheme.accent());
        }
        return b;
    }

    /** A tappable header with a body that shows or hides. Visibility only, so typed text is not lost when toggling. */
    private LinearLayout fold(LinearLayout parent, String key, String title, String summary, boolean defaultOpen) {
        final boolean[] on = { openState.containsKey(key) ? openState.get(key) : defaultOpen };
        final TextView head = text("", PremiumUi.BODY_SP, INK, true);
        head.setTypeface(TrequoType.display(context));
        head.setLetterSpacing(0f);
        head.setMinHeight(PremiumUi.dp(context, 52));
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        final Runnable paint = () -> {
            boolean hasSummary = summary != null && !summary.isEmpty();
            head.setText(head.getContext().getString(
                    on[0] ? (hasSummary ? R.string.lint_b_dev_fold_open_summary
                            : R.string.lint_b_dev_fold_open)
                            : (hasSummary ? R.string.lint_b_dev_fold_closed_summary
                            : R.string.lint_b_dev_fold_closed),
                    title, summary));
            body.setVisibility(on[0] ? View.VISIBLE : View.GONE);
            head.setContentDescription(head.getContext().getString(on[0] ? R.string.ui_expanded_cd
                    : R.string.ui_collapsed_cd, title));
        };
        head.setFocusable(true);
        head.setClickable(true);
        TrequoA11y.buttonRole(head);
        head.setOnClickListener(v -> { on[0] = !on[0]; openState.put(key, on[0]); paint.run(); });
        paint.run();
        parent.addView(head);
        parent.addView(body);
        return body;
    }

    /** Status line: green for a successful save, red for a problem. */
    private static void note(TextView t, String m) {
        t.setTextColor("Saved.".equals(m) ? GREEN : RED);
        t.setText(m);
    }

    private static int openGoals(JSONArray goals) {
        int n = 0;
        for (int i = 0; goals != null && i < goals.length(); i++) {
            JSONObject g = goals.optJSONObject(i);
            if (g == null) continue; // a non-object element is not a goal; skip it, do not crash
            if (!"done".equals(g.optString("status"))) n++;
        }
        return n;
    }

    private EditText keyed(EditText e, String key) {
        e.setTag(key);
        String base = e.getText().toString();
        shown.put(key, base);
        String[] d = drafts.get(key);
        if (d != null) { if (d[0].equals(base)) e.setText(d[1]); else drafts.remove(key); }
        return e;
    }

    private void captureDrafts(View v) {
        if (v instanceof ActivityStage.ChoiceField && v.getTag() instanceof String) {
            String key = (String) v.getTag();
            if (skipPrefix != null && key.startsWith(skipPrefix)) spinnerPicks.remove(key);
            else spinnerPicks.put(key, ((ActivityStage.ChoiceField) v).getSelectedItemPosition());
        }
        if (v instanceof EditText && v.getTag() instanceof String) {
            String key = (String) v.getTag();
            String now = ((EditText) v).getText().toString();
            String base = shown.get(key);
            if (skipPrefix != null && key.startsWith(skipPrefix)) drafts.remove(key);
            else if (base == null || now.equals(base)) drafts.remove(key);
            else drafts.put(key, new String[] { base, now });
        }
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) captureDrafts(((android.view.ViewGroup) v).getChildAt(i));
    }

    private ActivityStage.ChoiceField keyedSpinner(String key, String headline, String[] labels) {
        // ChoiceField label wraps to two lines beside the Add button at 320dp
        // with 2.0 text, as the stock dropdown's selected label did.
        Integer pick = spinnerPicks.get(key);
        ActivityStage.ChoiceField s = ActivityStage.choiceField(context, headline, labels,
                pick != null && pick >= 0 && pick < labels.length ? pick : 0, null);
        s.setMaxLines(2);
        s.setTag(key);
        return s;
    }

    private LinearLayout buttonRow(Button... buttons) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (Button b : buttons) row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        return row;
    }

    private void confirm(String message, Runnable yes) {
        ActivityStage.confirmSheetDestructive(context, "Delete?", message, "Delete", "Cancel", yes);
    }

    private void render() {
        captureDrafts(root);
        skipPrefix = null;
        shown.clear();
        root.removeAllViews();
        // FM player file (transform-session-player, 11 Dec 2026): the screen opens as a
        // file cover — kicker + serif title — before the privacy note.
        root.addView(PremiumUi.kicker(context, context.getString(R.string.player_file_kicker)));
        TextView fileTitle = text(context.getString(R.string.player_file_title), PremiumUi.HEADLINE_SP, INK, true);
        fileTitle.setTypeface(TrequoType.display(context));
        fileTitle.setIncludeFontPadding(false);
        fileTitle.setLineSpacing(0, 0.98f);
        root.addView(fileTitle);
        root.addView(text("Notes stay on this device. Use aliases or initials only. Plan one step at a time and check how players feel.", TrequoTheme.TEXT_BODY, MUTED, false));

        // Always visible: the not-a-compliance-tool notice and the two hard limits.
        LinearLayout warn = card();
        warn.removeViewAt(0);
        warn.setPadding(PremiumUi.dp(context, 14), PremiumUi.dp(context, 14), PremiumUi.dp(context, 14), PremiumUi.dp(context, 14));
        GradientDrawable warnBg = new GradientDrawable();
        warnBg.setColor(TrequoTheme.OVERLAY_WHITE_16);
        warnBg.setCornerRadius(PremiumUi.dp(context, TrequoTheme.snapRadiusDp(14)));
        warn.setBackground(warnBg);
        warn.addView(text(PlayerDevelopmentLogic.NOT_COMPLIANCE, 12, TrequoTheme.WARNING, false));
        warn.addView(text("Health worries: tell parents or guardians and refer to a professional. Safeguarding worries: use your club's reporting route. Details under Know your limits.", TrequoTheme.TEXT_CAPTION, INK, false));
        root.addView(warn);

        // players
        LinearLayout players = card();
        JSONArray arr = data.optJSONArray("players");
        int count = arr == null ? 0 : arr.length();
        int openGoals = 0, checkins = 0;
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject p = arr.optJSONObject(i);
                if (p == null) continue;
                JSONArray goals = p.optJSONArray("goals");
                if (goals != null) {
                    for (int g = 0; g < goals.length(); g++) {
                        JSONObject goal = goals.optJSONObject(g);
                        if (goal != null && !"done".equals(goal.optString("status"))) openGoals++;
                    }
                }
                JSONArray ci = p.optJSONArray("checkins");
                if (ci != null) checkins += ci.length();
            }
        }
        players.addView(PremiumUi.statRow(context, new String[][]{
                {String.valueOf(count), "Players (aliases)"},
                {String.valueOf(openGoals), "Open goals"},
                {String.valueOf(checkins), "Check-ins"}}));
        LinearLayout pbody = fold(players, "players", "Players (aliases)", count + (count == 1 ? " player" : " players"), true);
        EditText alias = keyed(edit("Alias, e.g. Player 7"), "alias");
        ActivityStage.ChoiceField age = keyedSpinner("add:age", "Age band", PlayerDevelopmentLogic.AGE_LABELS);
        TextView err = text("", TrequoTheme.TEXT_BODY, RED, false);
        pbody.addView(alias);
        Button addPlayer = button("Add player", GREEN, v -> {
            String problem = PlayerDevelopmentLogic.checkAlias(alias.getText().toString());
            if (problem != null) { note(err, problem); return; }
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
                alias.setText("");
                render();
            } catch (JSONException e) { note(err, "Could not save."); }
        });
        LinearLayout addRow = new LinearLayout(context);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        addRow.addView(age, new LinearLayout.LayoutParams(0, -2, 1f));
        addPlayer.setMinHeight(PremiumUi.dp(context, 48));
        addRow.addView(addPlayer, new LinearLayout.LayoutParams(-2, -2));
        pbody.addView(addRow);
        pbody.addView(err);
        for (int i = 0; arr != null && i < arr.length(); i++) {
            JSONObject p = arr.optJSONObject(i);
            if (p != null) pbody.addView(playerBlock(p, i)); // a non-object element is not a player; skip it
        }
        root.addView(players);

        // load check
        LinearLayout load = card();
        LinearLayout lbody = fold(load, "load", "Weekly load conversation check", "not medical clearance", false);
        lbody.addView(text("Questions to ask players and parents. Not limits, not medical clearance, not injury prediction.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        for (String q : PlayerDevelopmentLogic.LOAD_QUESTIONS) lbody.addView(text("\u2022 " + q, TrequoTheme.TEXT_BODY, INK, false));
        EditText rest = edit("Full days off football per week"); rest.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); rest.setText("2"); keyed(rest, "load:rest");
        EditText off = edit("Weeks off football per year"); off.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); off.setText("8"); keyed(off, "load:off");
        EditText other = edit("Other teams"); other.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); other.setText("0"); keyed(other, "load:other");
        LinearLayout out = new LinearLayout(context); out.setOrientation(LinearLayout.VERTICAL);
        lbody.addView(rest); lbody.addView(off); lbody.addView(other);
        lbody.addView(button("Check", GREEN, v -> {
            out.removeAllViews();
            for (String f : PlayerDevelopmentLogic.loadCheck(num(rest), num(off), num(other))) out.addView(text(f, TrequoTheme.TEXT_BODY, INK, false));
        }));
        lbody.addView(out);
        root.addView(load);

        // safeguarding
        LinearLayout sg = card();
        LinearLayout sbody = fold(sg, "safeguarding", "Safeguarding self-check", "prompts, not a certificate", false);
        sbody.addView(text("Reflection prompts, not a certificate. Rules differ by country and club. FIFA's toolkit is written for associations; your own duties come from your association, club and national law.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        JSONObject ticks = data.optJSONObject("safeguarding");
        int ticked = 0;
        if (ticks != null) {
            for (String id : PlayerDevelopmentLogic.SAFEGUARDING_IDS) if (ticks.optBoolean(id, false)) ticked++;
        }
        sbody.addView(PremiumUi.evidenceDots(context, ticked,
                PlayerDevelopmentLogic.SAFEGUARDING_IDS.length, "Prompts read · not a certificate"));
        for (int i = 0; i < PlayerDevelopmentLogic.SAFEGUARDING_IDS.length; i++) {
            final String id = PlayerDevelopmentLogic.SAFEGUARDING_IDS[i];
            ActivityStage.TickRow cb = ActivityStage.tickRow(context);
            cb.setText(PlayerDevelopmentLogic.SAFEGUARDING_QUESTIONS[i]);
            cb.setTextColor(INK);
            cb.setTextSize(TrequoTheme.TEXT_BODY);
            cb.setMinHeight(PremiumUi.dp(context, 48));
            cb.setChecked(ticks != null && ticks.optBoolean(id, false));
            cb.setOnCheckedChangeListener((b, checked) -> {
                try { data.getJSONObject("safeguarding").put(id, checked); save(); } catch (JSONException e) {
                android.util.Log.w("TrequoCode", "Safeguarding tick not saved: "
                        + e.getClass().getSimpleName());
            }
            });
            sbody.addView(cb);
        }
        root.addView(sg);

        // Safeguarding guidance (audit item 7, 10 Dec 2026): what UEFA, The FA, the DFB and FIFA
        // actually say, behind the self-check above. Reading, not a certificate.
        LinearLayout gd = card();
        LinearLayout gdBody = fold(gd, "safeguarding-guidance", "Safeguarding guidance", "UEFA · FA · DFB · FIFA", false);
        gdBody.addView(text("What the federations actually say — read this before you act on a concern. It does not replace your club or federation's policy, training or checks.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        for (SafeguardingGuidance.Section s : SafeguardingGuidance.SECTIONS) {
            gdBody.addView(text(s.title, TrequoTheme.TEXT_HEADING, INK, true));
            gdBody.addView(text(s.body, TrequoTheme.TEXT_BODY, INK, false));
            gdBody.addView(text("Source: " + s.source, TrequoTheme.TEXT_CAPTION, MUTED, false));
        }
        gdBody.addView(text(SafeguardingGuidance.NOT_COMPLIANCE, TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(gd);

        // data: export and clear stay one tap away, privacy line stays visible
        LinearLayout dc = card();
        dc.addView(text("Your data on this device", TrequoTheme.TEXT_HEADING, INK, true));
        dc.addView(text("Stored only on this phone. Notes can still be sensitive even with aliases.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        dc.addView(buttonRow(
            button("Export JSON (share)", INK, v -> shareWithWarning(exportJson(), "Trequo player development export")),
            button("Clear everything", RED, v -> confirm("Delete all player notes, IDP plans and safeguarding ticks from this device? This cannot be undone.", () -> {
                // IDP plans live in the same file under idp.v1/idp.selected:
                // "clear everything" must remove them too (audit F-03).
                // F-03: archived IDP plans are player data too — clear removes them.
                // R-1/R-2: evidence draft, selection, D-Jugend attendance
                // and groups are player data too — clear removes them all,
                // from the local-only file and any legacy general-store copy.
                android.content.SharedPreferences.Editor clear = prefs.edit()
                        .remove(KEY).remove(PlayerIdp.KEY)
                        .remove(PlayerIdp.ARCHIVE_KEY)
                        .remove(PlayerIdp.EVIDENCE_DRAFT_KEY)
                        .remove(PlayerIdp.SELECTED_KEY);
                for (String k : prefs.getAll().keySet()) {
                    if (k.startsWith("djugend.attendance.")
                            || k.startsWith("djugend.group.")
                            || k.startsWith("djugend.observation")) clear.remove(k);
                }
                clear.apply();
                PitchCraftStore general = new PitchCraftStore(context);
                for (String k : general.keys()) {
                    if (PitchCraftStore.isExcludedFromBackup(k)
                            && (k.startsWith("djugend.") || k.startsWith("idp."))) {
                        general.remove(k);
                    }
                }
                load(); skipPrefix = ""; drafts.clear(); spinnerPicks.clear(); render();
            }))));
        LinearLayout dbody = fold(dc, "privacy", "More about privacy", "", false);
        dbody.addView(text("Stored only on this phone, outside the app's general backup — the general backup does not include players or IDP plans. Free-text notes can still be sensitive even with aliases. The input filter catches a few obvious things and is not privacy protection. Export shares a JSON file (players, safeguarding ticks and IDP plans) as text through the Android share sheet, only when you choose it.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(dc);

        LinearLayout lim = card();
        LinearLayout limBody = fold(lim, "limits", "Know your limits", "health and safeguarding", false);
        for (String l : PlayerDevelopmentLogic.LIMITS) limBody.addView(text("\u2022 " + l, TrequoTheme.TEXT_BODY, INK, false));
        root.addView(lim);

        LinearLayout src = card();
        LinearLayout srcBody = fold(src, "sources", "Sources read 2026-11-25", "", false);
        srcBody.addView(text("IOC consensus statement on youth athletic development, BJSM 2015;49:843 (full text). AAP 2016 specialization report (AAP News summary only). FIFA Guardians toolkit (via a mirror; written for member associations). CDC HEADS UP coaches fact sheet. Age-group prompts are coach judgement informed by these. Safeguarding guidance added 10 Dec 2026 (UEFA Child Safeguarding Toolkit; The FA reporting and concussion guidance; DFB Safe Sport; FIFA Guardians Toolkit) — see Safeguarding guidance above.", TrequoTheme.TEXT_CAPTION, MUTED, false));
        root.addView(src);
    }

    private View playerBlock(JSONObject p, int index) {
        LinearLayout wrap = new LinearLayout(context);
        wrap.setOrientation(LinearLayout.VERTICAL);
        if (p == null) return wrap;
        JSONArray checkins = p.optJSONArray("checkins");
        JSONArray goals = p.optJSONArray("goals");
        List<Integer> ratings = new ArrayList<>();
        for (int i = 0; checkins != null && i < checkins.length(); i++) {
            JSONObject c = checkins.optJSONObject(i);
            if (c != null) ratings.add(c.optInt("enjoyment", 3)); // a non-object element is not a check-in; skip it
        }
        int ng = goals == null ? 0 : goals.length();
        int nc = checkins == null ? 0 : checkins.length();
        String pid = p.optString("id", "i" + index);
        LinearLayout box = fold(wrap, "p:" + pid, p.optString("alias") + " \u00b7 " + ageLabel(p.optString("ageBand")),
            ng + (ng == 1 ? " goal" : " goals") + ", " + nc + (nc == 1 ? " check-in" : " check-ins"), false);
        box.setPadding(0, 0, 0, PremiumUi.dp(context, 8));
        final TextView err = text("", TrequoTheme.TEXT_BODY, RED, false);
        box.addView(err);
        // Player-file masthead (transform-session-player, 11 Dec 2026): the file's kicker
        // and, when check-ins exist, the mean enjoyment as a gold serif rating — the
        // player's form figure, read off stored check-ins only, never invented.
        TextView playerKicker = text(context.getString(R.string.player_file_kicker) + " · " + ageLabel(p.optString("ageBand")), TrequoTheme.TEXT_LABEL, MUTED, true);
        playerKicker.setLetterSpacing(0f);
        box.addView(playerKicker);
        if (!ratings.isEmpty()) {
            double mean = 0;
            for (int r : ratings) mean += r;
            mean /= ratings.size();
            LinearLayout enjoyRow = new LinearLayout(context);
            enjoyRow.setOrientation(LinearLayout.HORIZONTAL);
            enjoyRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView enjoyLabel = text("Enjoyment", TrequoTheme.TEXT_LABEL, MUTED, true);
            enjoyRow.addView(enjoyLabel, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView enjoyNum = text(String.format(Locale.US, "%.1f", mean), TrequoTheme.TEXT_TITLE, TrequoTokens.GOLD, true);
            enjoyNum.setTypeface(TrequoType.display(context));
            enjoyRow.addView(enjoyNum);
            enjoyRow.addView(text(" / 5", TrequoTheme.TEXT_CAPTION, MUTED, false));
            enjoyRow.setContentDescription("Mean enjoyment " + String.format(Locale.US, "%.1f", mean) + " of 5 across " + ratings.size() + (ratings.size() == 1 ? " check-in." : " check-ins."));
            box.addView(enjoyRow);
        }
        box.addView(text(PlayerDevelopmentLogic.enjoymentPrompt(ratings), 13, TrequoTheme.TEXT_MUTED, false));
        box.addView(text("Age-group prompts are coach judgement informed by IOC 2015 and AAP 2016 (News summary). Children of the same age mature at very different rates.", TrequoTheme.TEXT_CAPTION, MUTED, false));

        EditText playerGoal = edit("Player's own goal (in their words)");
        playerGoal.setText(p.optString("playerGoal")); keyed(playerGoal, pid + ":pg");
        EditText review = edit("Planned review, e.g. after 6 sessions");
        review.setText(p.optString("reviewNote")); keyed(review, pid + ":rv");
        box.addView(playerGoal);
        box.addView(review);
        box.addView(button("Save goal and review notes", GREEN, v -> {
            String pg = playerGoal.getText().toString();
            String rv = review.getText().toString();
            String problem = pg.trim().isEmpty() ? null : PlayerDevelopmentLogic.checkText(pg);
            if (problem == null && !rv.trim().isEmpty()) problem = PlayerDevelopmentLogic.checkText(rv);
            if (problem != null) { note(err, problem); return; }
            try { p.put("playerGoal", pg.trim()); p.put("reviewNote", rv.trim()); save(); note(err, "Saved."); } catch (JSONException e) { note(err, "Could not save."); }
        }));

        // goals
        LinearLayout gb = fold(box, "g:" + pid, "Goals", openGoals(goals) + " open of 3", ng > 0);
        for (int i = 0; goals != null && i < goals.length(); i++) {
            final int gi = i;
            final JSONObject g = goals.optJSONObject(i);
            if (g == null) continue; // a non-object element is not a goal; skip it, do not crash
            gb.addView(text(areaLabel(g.optString("area")) + ("done".equals(g.optString("status")) ? " (done)" : ""), TrequoTheme.TEXT_CAPTION, GREEN, true));
            EditText ge = edit("Goal");
            ge.setText(g.optString("text")); keyed(ge, pid + ":ge:" + gi);
            gb.addView(ge);
            gb.addView(buttonRow(
                button("Save edit", GREEN, v -> {
                    String problem = PlayerDevelopmentLogic.checkText(ge.getText().toString());
                    if (problem != null) { note(err, problem); ge.setText(g.optString("text")); return; }
                    try { g.put("text", ge.getText().toString().trim()); save(); note(err, "Saved."); } catch (JSONException e) { note(err, "Could not save."); }
                }),
                button("done".equals(g.optString("status")) ? "Reopen" : "Done", INK, v -> {
                    if ("done".equals(g.optString("status")) && openGoals(goals) >= 3) { note(err, "Keep to 3 open goals at a time. Mark one done or delete one first."); return; }
                    try { g.put("status", "done".equals(g.optString("status")) ? "open" : "done"); save(); render(); } catch (JSONException e) { note(err, "Could not save."); }
                }),
                button("Delete", RED, v -> confirm(
                    // Destructive, no undo (route audit (b) slice 7); the
                    // player/clear-all deletes already confirmed, these did not.
                    "Delete this goal? \u201c" + g.optString("text")
                            + "\u201d will be removed from this player's file. This cannot be undone.",
                    () -> { goals.remove(gi); save(); skipPrefix = pid + ":ge:"; render(); }))));
        }
        ActivityStage.ChoiceField area = keyedSpinner(pid + ":na", "Focus area", PlayerDevelopmentLogic.AREA_LABELS);
        EditText goal = keyed(edit("One small, observable step (max 3 open goals)"), pid + ":ng");
        gb.addView(area);
        gb.addView(goal);
        gb.addView(button("Add goal", GREEN, v -> {
            String problem = PlayerDevelopmentLogic.checkText(goal.getText().toString());
            if (problem == null && openGoals(goals) >= 3) problem = "Keep to 3 open goals at a time. Mark one done or delete one first.";
            if (problem != null) { note(err, problem); return; }
            try {
                JSONObject g = new JSONObject();
                g.put("area", PlayerDevelopmentLogic.AREA_IDS[area.getSelectedItemPosition()]);
                g.put("text", goal.getText().toString().trim());
                g.put("status", "open");
                p.getJSONArray("goals").put(g);
                save(); goal.setText(""); render();
            } catch (JSONException e) { note(err, "Could not save."); }
        }));

        // check-ins
        LinearLayout cb = fold(box, "c:" + pid, "Check-ins", nc + " saved", false);
        cb.addView(text("Check-in: what did I see (fact) and what do I think it means (interpretation)?", TrequoTheme.TEXT_CAPTION, MUTED, false));
        EditText enjoy = keyed(edit("Enjoyment 1-5"), pid + ":ce"); enjoy.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        EditText fact = keyed(edit("What I saw (fact)"), pid + ":cf");
        EditText interp = keyed(edit("What I think it means"), pid + ":ci");
        EditText next = keyed(edit("Next step agreed"), pid + ":cn");
        cb.addView(enjoy); cb.addView(fact); cb.addView(interp); cb.addView(next);
        cb.addView(button("Save check-in", GREEN, v -> {
            int e = num(enjoy);
            String problem = PlayerDevelopmentLogic.checkText(fact.getText().toString());
            if (problem == null && !interp.getText().toString().trim().isEmpty()) problem = PlayerDevelopmentLogic.checkText(interp.getText().toString());
            if (problem == null && !next.getText().toString().trim().isEmpty()) problem = PlayerDevelopmentLogic.checkText(next.getText().toString());
            if (problem == null && (e < 1 || e > 5)) problem = "Rate enjoyment 1 to 5.";
            if (problem != null) { note(err, problem); return; }
            try {
                JSONObject c = new JSONObject();
                c.put("enjoyment", e);
                c.put("fact", fact.getText().toString().trim());
                c.put("interpretation", interp.getText().toString().trim());
                c.put("nextStep", next.getText().toString().trim());
                c.put("at", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
                p.getJSONArray("checkins").put(c);
                save(); enjoy.setText(""); fact.setText(""); interp.setText(""); next.setText(""); render();
            } catch (JSONException ex) { note(err, "Could not save."); }
        }));
        for (int i = 0; checkins != null && i < checkins.length(); i++) {
            final int ci = i;
            JSONObject c = checkins.optJSONObject(i);
            if (c == null) continue; // a non-object element is not a check-in; skip it, do not crash
            LinearLayout row = new LinearLayout(context);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView t = text(c.optString("at") + " \u00b7 enjoyment " + c.optInt("enjoyment") + "/5 \u00b7 saw: " + c.optString("fact")
                + (c.optString("interpretation").isEmpty() ? "" : " \u00b7 thinks: " + c.optString("interpretation"))
                + (c.optString("nextStep").isEmpty() ? "" : " \u00b7 next: " + c.optString("nextStep")), TrequoTheme.TEXT_CAPTION, MUTED, false);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(t);
            row.addView(button("Delete", RED, v -> confirm(
                    "Delete this check-in from " + c.optString("at")
                            + "? It will be removed from this player's file. This cannot be undone.",
                    () -> { checkins.remove(ci); save(); render(); })));
            cb.addView(row);
        }

        box.addView(buttonRow(
            button("Share plan text", INK, v -> {
                List<String> lines = new ArrayList<>();
                for (int i = 0; goals != null && i < goals.length(); i++) {
                    JSONObject g = goals.optJSONObject(i);
                    if (g == null) continue; // a non-object element is not a goal; skip it
                    lines.add(g.optString("area") + ": " + g.optString("text"));
                }
                shareWithWarning(PlayerDevelopmentLogic.planText(p.optString("alias"), ageLabel(p.optString("ageBand")), p.optString("playerGoal"), lines, p.optString("reviewNote")),
                    "Development plan");
            }),
            button("Delete player", RED, v -> { final JSONArray all = data.optJSONArray("players");
                confirm("Delete this player, all their notes and their IDP plan from this device?", () -> {
                    all.remove(index); save();
                    // The IDP plan must not survive the player (audit F-03).
                    new PlayerIdp(prefsKeyValue()).delete(pid);
                    if (pid.equals(prefs.getString(PlayerIdp.SELECTED_KEY, ""))) {
                        prefs.edit().remove(PlayerIdp.SELECTED_KEY).apply();
                    }
                    // R-2: attendance/group rows for this player go too,
                    // local-only file and any legacy general-store copy.
                    android.content.SharedPreferences.Editor att = prefs.edit();
                    for (String k : prefs.getAll().keySet()) {
                        if ((k.startsWith("djugend.attendance.")
                                || k.startsWith("djugend.group."))
                                && k.endsWith("." + pid)) att.remove(k);
                    }
                    att.apply();
                    PitchCraftStore general = new PitchCraftStore(context);
                    for (String k : general.keys()) {
                        if ((k.startsWith("djugend.attendance.")
                                || k.startsWith("djugend.group."))
                                && k.endsWith("." + pid)) general.remove(k);
                    }
                    skipPrefix = pid + ":"; render();
                }); })));
        return wrap;
    }

    private static String ageLabel(String id) {
        for (int i = 0; i < PlayerDevelopmentLogic.AGE_IDS.length; i++) if (PlayerDevelopmentLogic.AGE_IDS[i].equals(id)) return PlayerDevelopmentLogic.AGE_LABELS[i];
        return id;
    }

    private static String areaLabel(String id) {
        for (int i = 0; i < PlayerDevelopmentLogic.AREA_IDS.length; i++) if (PlayerDevelopmentLogic.AREA_IDS[i].equals(id)) return PlayerDevelopmentLogic.AREA_LABELS[i];
        return id;
    }

    /** KeyValueStore over the player-dev prefs file, for PlayerIdp. */
    private KeyValueStore prefsKeyValue() {
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                return prefs.getString(key, fallback);
            }
            @Override public void put(String key, String value) {
                prefs.edit().putString(key, value).apply();
            }
            @Override public void remove(String key) {
                prefs.edit().remove(key).apply();
            }
        };
    }

    /**
     * Player export: players, safeguarding and IDP plans. The IDP was
     * silently omitted before (audit F-03) — the one export a coach would
     * trust dropped every plan. A corrupt IDP blob is exported raw under
     * {@code idpRaw} rather than dropped, so nothing is lost silently.
     */
    private String exportJson() {
        return exportJson(data, prefs.getString(PlayerIdp.KEY, ""),
                prefs.getString(PlayerIdp.ARCHIVE_KEY, ""),
                prefs.getString(PlayerIdp.EVIDENCE_DRAFT_KEY, ""));
    }

    static String exportJson(JSONObject data, String idpRaw) {
        return exportJson(data, idpRaw, "");
    }

    static String exportJson(JSONObject data, String idpRaw, String idpArchiveRaw) {
        return exportJson(data, idpRaw, idpArchiveRaw, "");
    }

    static String exportJson(JSONObject data, String idpRaw, String idpArchiveRaw,
                             String evidenceDraft) {
        try {
            JSONObject o = new JSONObject();
            o.put("app", "pitchcraft-player-development");
            o.put("exported", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
            o.put("players", data.optJSONArray("players"));
            o.put("safeguarding", data.optJSONObject("safeguarding"));
            if (idpRaw == null || idpRaw.trim().isEmpty()) {
                o.put("idp", new JSONArray());
            } else {
                try {
                    o.put("idp", new JSONArray(idpRaw));
                } catch (JSONException corrupt) {
                    o.put("idpRaw", idpRaw);
                }
            }
            // F-03: archived plans belong in the trusted export too; a corrupt
            // archive is exported raw rather than dropped silently.
            if (idpArchiveRaw == null || idpArchiveRaw.trim().isEmpty()) {
                o.put("idpArchive", new JSONArray());
            } else {
                try {
                    o.put("idpArchive", new JSONArray(idpArchiveRaw));
                } catch (JSONException corrupt) {
                    o.put("idpArchiveRaw", idpArchiveRaw);
                }
            }
            // R-1: the notebook->IDP evidence draft is in the trusted
            // export too; it is never silently left behind.
            o.put("idpEvidenceDraft", evidenceDraft == null ? "" : evidenceDraft);
            return o.toString(2);
        } catch (JSONException e) { return "{}"; }
    }

    private void shareWithWarning(String payload, String subject) {
        ActivityStage.confirmSheet(context, "Share player data?",
                PlayerDevelopmentLogic.SHARE_WARNING, "Choose where to share", "Cancel", () -> {
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                send.putExtra(Intent.EXTRA_SUBJECT, subject);
                send.putExtra(Intent.EXTRA_TEXT, payload);
                Intent chooser = Intent.createChooser(send, subject);
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(chooser);
            });
    }

    private static int num(EditText e) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException ex) { return 0; }
    }
}
