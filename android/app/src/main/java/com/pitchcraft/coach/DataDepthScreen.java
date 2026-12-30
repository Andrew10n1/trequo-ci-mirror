package com.pitchcraft.coach;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Analyse data-depth hub (route {@code datadepth}, wire-all W2):
 * guided modules (recruitment funnel, radar honesty, uncertainty,
 * event/tracking literacy, coding, video validation), unguided
 * protocols, the 30 depth explainers, 26 worked examples
 * (commit-before-reveal, EXAMPLE_NOT_MEASUREMENT), 19 graded
 * artefacts (self-graded, ceiling named), the 82-item
 * predict-commit-reveal quiz, vocabulary and the five engine
 * envelopes into the engines hub. Content is the generated pack
 * {@code assets/data_depth_pack.json} (laneC + laneE, Trequo-authored,
 * synthetic only); every card ends in a route on — no dead ends.
 * Progress (module done, quiz answers, artefact self-grades) is
 * persisted on-device. EN/DE chrome + content; TalkBack headings,
 * button roles, live announcements on reveal/answer.
 */
final class DataDepthScreen {
    private final MainActivity a;
    private final KeyValueStore kv;
    private final boolean german;

    DataDepthScreen(MainActivity activity) {
        this.a = activity;
        this.kv = new StoreKeyValue(activity.store);
        this.german = "de".equals(Locale.getDefault().getLanguage());
    }

    private String s(int res, Object... args) { return a.getString(res, args); }

    void render() {
        a.body.removeAllViews();
        a.body.addView(RoutePills.strip(a,
                new String[]{s(R.string.datadepth_back), s(R.string.engines_entry_short)},
                new String[]{s(R.string.datadepth_back_desc), s(R.string.engines_entry_desc)},
                new Runnable[]{() -> a.showPageBack("analysehome"),
                        () -> a.showPage("engines")}));
        TextView title = AnalyseUi.title(a, s(R.string.datadepth_title));
        AnalyseUi.addSpaced(a, title, 10);
        AnalyseUi.addSpaced(a, AnalyseUi.body(a, s(R.string.datadepth_subtitle), true), 4);
        JSONObject pack = load();
        if (pack == null) { // fail visibly, route on — never a blank dead end
            AnalyseUi.addSpaced(a, AnalyseUi.body(a, s(R.string.datadepth_missing), false), 12);
            AnalyseUi.addSpaced(a, AnalyseUi.primary(a, s(R.string.engines_entry_short),
                    () -> a.showPage("engines")), 8);
            AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, s(R.string.datadepth_learn),
                    () -> a.showPage("analysislearn")), 4);
            return;
        }
        JSONObject honesty = pack.optJSONObject("honesty");
        if (honesty != null) {
            LinearLayout card = AnalyseUi.card(a);
            card.addView(AnalyseUi.mono(a, s(R.string.datadepth_honesty_kicker),
                    TrequoTokens.MONO_KICKER_SP, AnalyseUi.world(a).accent));
            card.addView(AnalyseUi.body(a,
                    honesty.optString(german ? "de" : "en"), false));
            card.setContentDescription(s(R.string.datadepth_honesty_kicker) + ". "
                    + honesty.optString(german ? "de" : "en"));
            AnalyseUi.addSpaced(a, card, 12);
        }
        // One open section, the rest folded: eight stacked sections
        // was an endless menu wall. Counts stay on the folded pills.
        packSection(pack, "guided", R.string.datadepth_guided, true);
        packSection(pack, "unguided", R.string.datadepth_unguided, false);
        packSection(pack, "engineCards", R.string.datadepth_engines, false);
        packSection(pack, "explainers", R.string.datadepth_explainers, false);
        packSection(pack, "examples", R.string.datadepth_examples, false);
        packSection(pack, "artefacts", R.string.datadepth_artefacts, false);
        packSection(pack, "quiz", R.string.datadepth_quiz, false);
        packSection(pack, "vocabulary", R.string.datadepth_vocabulary, false);
        AnalyseUi.addSpaced(a, AnalyseUi.secondary(a, s(R.string.datadepth_back),
                () -> a.showPageBack("analysehome")), 16);
    }

    private JSONObject load() {
        try (InputStream in = a.getAssets().open(DataDepthModel.ASSET)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    private void packSection(JSONObject pack, String key, int titleRes, boolean open) {
        JSONArray items = pack.optJSONArray(key);
        if (items == null || items.length() == 0) return;
        final LinearLayout section = new LinearLayout(a);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setTag("datadepth-section-" + key);
        section.setVisibility(open ? View.VISIBLE : View.GONE);
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = PremiumUi.dp(a, 8);
                section.addView(itemCard(item), lp);
            }
        }
        final TextView h = AnalyseUi.secondary(a,
                s(titleRes) + " (" + items.length() + ")" + (open ? "  \u2039" : "  \u203A"), () -> { });
        h.setTag("datadepth-section-toggle-" + key);
        h.setContentDescription(s(titleRes) + ", " + items.length());
        h.setOnClickListener(v -> {
            boolean show = section.getVisibility() != View.VISIBLE;
            section.setVisibility(show ? View.VISIBLE : View.GONE);
            h.setText(s(R.string.datadepth_section_count, s(titleRes), items.length(), show ? "  \u2039" : "  \u203A"));
        });
        AnalyseUi.addSpaced(a, h, 16);
        AnalyseUi.addSpaced(a, section, 0);
    }

    private View itemCard(JSONObject item) {
        String id = item.optString("id");
        String kind = item.optString("kind");
        String title = item.optString(german ? "titleDe" : "titleEn");
        String body = item.optString(german ? "bodyDe" : "bodyEn");
        String meta = item.optString("meta");
        String route = item.optString("route");
        LinearLayout card = AnalyseUi.card(a);
        card.setTag("datadepth-" + id);
        TextView head = AnalyseUi.heading(a, title);
        TrequoA11y.heading(head);
        card.addView(head);
        if (!meta.isEmpty()) {
            TextView metaView = AnalyseUi.body(a, meta, true);
            // Honesty meta wraps whole (<=3 lines): single-line showed
            // only its first clause at 320dp/XL.
            metaView.setSingleLine(false);
            metaView.setMaxLines(3);
            metaView.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            metaView.setEllipsize(null);
            card.addView(metaView);
        }
        final LinearLayout detail = new LinearLayout(a);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setVisibility(View.GONE);
        if ("quiz".equals(kind)) addQuiz(detail, item);
        else if ("example".equals(kind)) addExample(detail, item, body);
        else if (!body.isEmpty()) detail.addView(AnalyseUi.body(a, body, false));
        if ("guided".equals(kind) || "unguided".equals(kind)) addDone(detail, id);
        if ("artefact".equals(kind)) addSelfGrade(detail, id);
        if (DataDepthModel.routeAllowed(route) && !DataDepthModel.ROUTE.equals(route)) {
            detail.addView(AnalyseUi.secondary(a,
                    s(R.string.datadepth_next) + " › " + route,
                    () -> a.showPage(route)));
        } else if (DataDepthModel.ROUTE.equals(route)) {
            // Self-routed cards (quiz/explainer/example answered in
            // place) still end in a route on — never a dead end.
            detail.addView(AnalyseUi.secondary(a,
                    s(R.string.datadepth_next) + " › engines",
                    () -> a.showPage("engines")));
        }
        card.addView(detail);
        final TextView toggle = AnalyseUi.secondary(a, s(R.string.datadepth_open), () -> { });
        toggle.setContentDescription(s(R.string.datadepth_open) + ": " + title);
        toggle.setOnClickListener(v -> {
            boolean show = detail.getVisibility() != View.VISIBLE;
            detail.setVisibility(show ? View.VISIBLE : View.GONE);
            toggle.setText(show ? s(R.string.datadepth_close) : s(R.string.datadepth_open));
            toggle.setContentDescription((show ? s(R.string.datadepth_close)
                    : s(R.string.datadepth_open)) + ": " + title);
        });
        card.addView(toggle);
        card.setContentDescription(title + ". " + meta);
        return card;
    }

    private void addDone(LinearLayout detail, String id) {
        String key = "datadepth.done." + id;
        final TextView done = AnalyseUi.secondary(a, doneLabel(key), () -> { });
        done.setOnClickListener(v -> {
            boolean now = !"1".equals(kv.get(key, ""));
            kv.put(key, now ? "1" : "");
            done.setText(doneLabel(key));
            TrequoA11y.announce(done, doneLabel(key));
        });
        detail.addView(done);
    }

    private String doneLabel(String key) {
        return "1".equals(kv.get(key, ""))
                ? s(R.string.datadepth_done_yes) : s(R.string.datadepth_done_no);
    }

    private void addSelfGrade(LinearLayout detail, String id) {
        String key = "datadepth.grade." + id;
        String[] levels = {s(R.string.datadepth_grade_none),
                "Developing", "Proficient", "Master"};
        final TextView grade = AnalyseUi.secondary(a,
                s(R.string.datadepth_grade_label, levels[gradeIndex(key)]), () -> { });
        grade.setOnClickListener(v -> {
            int next = (gradeIndex(key) + 1) % levels.length;
            kv.put(key, String.valueOf(next));
            grade.setText(s(R.string.datadepth_grade_label, levels[next]));
            TrequoA11y.announce(grade, grade.getText());
        });
        detail.addView(grade);
        detail.addView(AnalyseUi.body(a, s(R.string.datadepth_grade_ceiling), true));
    }

    private int gradeIndex(String key) {
        try {
            int v = Integer.parseInt(kv.get(key, "0"));
            return v < 0 || v > 3 ? 0 : v;
        } catch (NumberFormatException e) { return 0; }
    }

    private void addExample(LinearLayout detail, JSONObject item, String body) {
        String commit = item.optString(german ? "commitDe" : "commitEn");
        if (!commit.isEmpty()) detail.addView(AnalyseUi.body(a, commit, false));
        final TextView revealBody = AnalyseUi.body(a, body, false);
        revealBody.setVisibility(View.GONE);
        final TextView reveal = AnalyseUi.primary(a, s(R.string.datadepth_reveal), () -> { });
        reveal.setOnClickListener(v -> {
            revealBody.setVisibility(View.VISIBLE);
            reveal.setVisibility(View.GONE);
            TrequoA11y.announce(revealBody, body);
        });
        detail.addView(reveal);
        detail.addView(revealBody);
    }

    private void addQuiz(LinearLayout detail, JSONObject item) {
        String id = item.optString("id");
        JSONArray options = item.optJSONArray(german ? "optionsDe" : "optionsEn");
        int answer = item.optInt("answer", -1);
        String why = item.optString(german ? "whyDe" : "whyEn");
        final TextView feedback = AnalyseUi.body(a, "", false);
        TrequoA11y.liveRegion(feedback);
        if (options != null) {
            for (int i = 0; i < options.length(); i++) {
                final int pick = i;
                String label = options.optString(i);
                TextView opt = AnalyseUi.secondary(a, label, () -> { });
                opt.setContentDescription(s(R.string.datadepth_answer) + ": " + label);
                opt.setOnClickListener(v -> {
                    boolean correct = pick == answer;
                    kv.put("datadepth.quiz." + id, correct ? "1" : "0");
                    feedback.setText(s(R.string.datadepth_feedback,
                            correct ? s(R.string.datadepth_correct)
                                    : s(R.string.datadepth_wrong), why));
                    TrequoA11y.announce(feedback, feedback.getText());
                });
                detail.addView(opt);
            }
        }
        detail.addView(feedback);
    }
}
