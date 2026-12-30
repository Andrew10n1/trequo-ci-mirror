package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * D-Jugend tab (page "djugend"): a menu of collapsible sections. Lessons, the decision scenario,
 * German drills with video, the observation sheet, the plan and the sourced draft each fold away
 * until opened. Players and tactics pages are linked from the plan section; nothing is copied.
 * shortcut: D-Jugend content is U12/U13, but stored player bands have no u13 (see
 * DJugendCoaching.BANDS), so u12/u13/u14 are accepted; upgrade when a team age is stored.
 */
final class DJugendScreen {
    private static final List<String> PLAYER_BANDS = DJugendCoaching.BANDS;
    private static final String PLAYER_FILE = "pitchcraft_playerdev";
    private static final String PLAYER_KEY = "data.v1";

    private final MainActivity a;
    private final Set<String> open = new HashSet<>();
    private final DJugendTrack track;

    DJugendScreen(MainActivity a) {
        this.a = a;
        this.track = new DJugendTrack(a, this::render, open);
    }

    static String tab = "planer";
    static final String[] TABS = {"planer", "drills", "leitfaden", "entwicklung", "feedback", "mehr"};
    static final String[] TAB_LABELS = {"Planer", "Drills", "Leitfaden", "Entwicklung", "Feedback", "Mehr"};
    static final String[] TAB_LABELS_EN = {"Planner", "Drills", "Guide", "Development", "Feedback", "More"};
    // One-line job of each tab, DE primary with EN chrome; no content claim is added.
    static final String[] TAB_SUBTITLES = {
            "Woche, Einheit und Ablauf \u00B7 Week, session and running order",
            "Ziel zuerst, dann Aufbau und Coaching \u00B7 Aim first, then setup and coaching",
            "Punkte mit Quelle und Alter \u00B7 Points with source and age",
            "Gemessen getrennt von Trainer-Sicht \u00B7 Measured kept apart from coach view",
            "Auswertung und R\u00FCckmeldung pro Kind \u00B7 Review and feedback per child",
            "Lektionen, Szenario, Beobachtung und Quellen \u00B7 Lessons, scenario, observation and sources"};

    void render() {
        a.body.removeAllViews();
        DJugendData data = new DJugendData(a);
        int chosen = Arrays.asList(TABS).indexOf(tab);
        String[] heads = {"Diese Woche", "Drill-Bibliothek", "Leitfaden", "Entwicklung", "Nach dem Training", "Mehr"};
        TrequoWorld w = TrequoWorld.DJUGEND;
        android.widget.FrameLayout head = new android.widget.FrameLayout(a);
        LinearLayout titles = MockUi.col(a);
        int sel = Math.max(0, chosen);
        // Lane D de-text: one kicker, one headline, one line. The tab name
        // was repeated three times (kicker DE+EN, headline, bilingual
        // subtitle, bilingual rail). Visible copy is DE-primary (approved
        // personal DE); the full bilingual line stays as the subtitle's
        // content description, and EN tab names stay in TAB_LABELS_EN.
        titles.addView(DJugendUi.heading(MockUi.kicker(a, "D-Jugend", w.fg)));
        titles.addView(DJugendUi.heading(MockUi.disp(a, heads[sel], 44, w.fg)), MockUi.lp(-2, -2));
        ((LinearLayout.LayoutParams) titles.getChildAt(1).getLayoutParams()).topMargin = PremiumUi.dp(a, 6);
        String subtitleDe = TAB_SUBTITLES[sel].split(" \u00B7 ")[0];
        TextView subtitle = MockUi.sans(a, subtitleDe, 13f, MockUi.alpha(w.fg, 0.75f), false);
        subtitle.setContentDescription(TAB_SUBTITLES[sel]);
        subtitle.setPadding(0, PremiumUi.dp(a, 6), PremiumUi.dp(a, PremiumUi.CHROME_PAIR_CLEAR_DP), 0); // clear chrome pair
        titles.addView(subtitle);
        head.addView(titles, MockUi.fl(-1, -2, android.view.Gravity.CENTER_VERTICAL));
        // Profile entry is the shell top-chrome disc (26 Dec 2026).
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = ShellInsets.lastTopPx + PremiumUi.dp(a, 12);
        hp.bottomMargin = PremiumUi.dp(a, 12);
        a.body.addView(DJugendUi.enter(head, 0), hp);
        java.util.List<String> tabLabels = new ArrayList<>(Arrays.asList(TAB_LABELS));
        a.body.addView(DJugendUi.enter(DJugendUi.rail(a, tabLabels, chosen, i -> {
            tab = TABS[i];
            render();
        }), 1));
        switch (tab) {
            case "drills": new DJugendDrillsView(a, data, this::render).render(); break;
            case "leitfaden": new DJugendGuideView(a, data, this::render).render(); break;
            case "entwicklung": new DJugendDevelopmentView(a, data, this::render).render(); break;
            case "feedback": new DJugendFeedbackView(a, data).render(); break;
            case "mehr": renderMore(); break;
            default: new DJugendPlannerView(a, data, this::render, () -> { tab = "feedback"; render(); }).render();
        }
    }

    /** The earlier sections: lessons, decision scenario, German drill notes, observation sheet, plan links, sources. */
    /** Safeguarding next step (audit C-10 residual), DE primary + EN. */
    static final String SAFEGUARDING_NEXT_STEP_DE =
            "Kinderschutz — nächster Schritt: Erkennen, dokumentieren, melden. "
            + "Hör zu, schreib auf, was das Kind gesagt hat (Wortlaut, Datum, Uhrzeit), "
            + "und melde es sofort der verantwortlichen Person im Verein. "
            + "Untersuche nichts selbst und versprich keine Geheimhaltung.";
    static final String SAFEGUARDING_NEXT_STEP_EN =
            "Safeguarding — next step: recognise, document, report. Listen, write down "
            + "what the child said (exact words, date, time), and report it at once to "
            + "the club's responsible person. Do not investigate alone and never promise secrecy.";

    private void renderMore() {
        // Safeguarding was two caption walls at the top of "Mehr". One
        // gold-edged plate: DE primary at reading size, EN quiet beneath.
        LinearLayout guard = DJugendUi.card(a, true);
        TextView guardDe = DJugendUi.body(a, SAFEGUARDING_NEXT_STEP_DE);
        guardDe.setTextColor(TrequoWorld.DJUGEND.fg);
        guard.addView(guardDe);
        TextView guardEn = DJugendUi.body(a, SAFEGUARDING_NEXT_STEP_EN);
        guardEn.setTextSize(13);
        guard.addView(guardEn);
        a.body.addView(guard);
        track.renderLessons();
        track.renderScenario();
        track.renderDrills();
        track.renderObservation();
        renderPlan();
        renderSourcedDraft();
        ResourceHubView.render(a);
        a.body.addView(CoachKSurfaceEntry.card(a, () -> CoachKSurfaceEntry.dJugendContext(a.store.getArray("session.blocks"))));
    }

    /** Session, players, tactics and the Learn lessons for the D-Jugend bands, as one collapsed section. */
    private void renderPlan() {
        List<View> rows = new ArrayList<>();
        rows.add(a.button(a.getString(R.string.djugend_plan_session), () -> a.showPage("session")));
        List<String> players = playerAliases();
        rows.add(CreateStudiosUi.caption(a, players.isEmpty()
                ? a.getString(R.string.djugend_players_none)
                : a.getResources().getQuantityString(R.plurals.djugend_players_count, players.size(), players.size())));
        rows.add(a.button(a.getString(R.string.djugend_open_players), () -> a.showPage("players")));
        rows.add(a.button(a.getString(R.string.djugend_open_board), () -> a.showPage("boardpro")));
        rows.add(a.button(a.getString(R.string.djugend_open_model), () -> a.showPage("model")));
        JSONObject lessons = a.lessonsView();
        List<View> learn = new ArrayList<>();
        learn.add(CreateStudiosUi.caption(a, a.getString(R.string.djugend_lessons_note)));
        for (String id : DJugendLessons.ids(a)) {
            String title = lessons.optJSONObject(id) == null ? id : lessons.optJSONObject(id).optString("title", id);
            learn.add(a.button(title, () -> a.learn.openLesson(id)));
        }
        rows.add(CreateStudiosUi.drawer(a, open, "dj-learn-lessons", a.getString(R.string.djugend_section_lessons),
                a.getString(R.string.djugend_menu_learn_summary), false, learn.toArray(new View[0])));
        a.body.addView(CreateStudiosUi.drawer(a, open, "dj-plan", a.getString(R.string.djugend_menu_plan),
                a.getString(R.string.djugend_menu_plan_summary), false, rows.toArray(new View[0])));
    }

    /** DFB-sourced draft (assets/djugend_de.json), collapsed. Every item shows its evidence type and source; nothing is marked approved. */
    private void renderSourcedDraft() {
        JSONObject doc;
        try (InputStream in = a.getAssets().open("djugend_de.json")) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
            doc = new JSONObject(buf.toString("UTF-8"));
        } catch (IOException | JSONException e) {
            a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.djugend_draft_missing)));
            return;
        }
        List<View> rows = new ArrayList<>();
        rows.add(CreateStudiosUi.caption(a, a.getString(R.string.djugend_draft_status)));
        JSONObject sources = doc.optJSONObject("sources");
        JSONArray sections = doc.optJSONArray("sections");
        for (int i = 0; sections != null && i < sections.length(); i++) {
            JSONObject sec = sections.optJSONObject(i);
            if (sec == null) continue;
            JSONArray items = sec.optJSONArray("items");
            List<View> lines = new ArrayList<>();
            for (int j = 0; items != null && j < items.length(); j++) {
                JSONObject it = items.optJSONObject(j);
                if (it == null) continue;
                lines.add(CreateStudiosUi.caption(a, it.optString("text")));
                lines.add(CreateStudiosUi.caption(a, evidenceLabel(it.optString("type")) + sourceLabel(sources, it)));
            }
            rows.add(CreateStudiosUi.drawer(a, open, "dj-draft-" + sec.optString("id"), sec.optString("title"),
                    "", false, lines.toArray(new View[0])));
        }
        a.body.addView(CreateStudiosUi.drawer(a, open, "dj-draft", a.getString(R.string.djugend_menu_draft),
                a.getString(R.string.djugend_menu_draft_summary), false, rows.toArray(new View[0])));
    }

    private String evidenceLabel(String type) {
        switch (type) {
            case "quelle": return a.getString(R.string.djugend_ev_quelle);
            case "übertragung": return a.getString(R.string.djugend_ev_uebertragung);
            case "zahl": return a.getString(R.string.djugend_ev_zahl);
            default: return a.getString(R.string.djugend_ev_praxis);
        }
    }

    private static String sourceLabel(JSONObject sources, JSONObject item) {
        String ref = item.optString("ref");
        JSONObject src = sources == null ? null : sources.optJSONObject(item.optString("source"));
        if (src == null) return ref.isEmpty() ? "" : " · " + ref;
        String name = src.optString("name");
        return " · " + name + (ref.isEmpty() ? "" : ", " + ref);
    }

    /** Aliases of stored player files whose age band is one of PLAYER_BANDS; empty if the store is unreadable. */
    private List<String> playerAliases() {
        List<String> out = new ArrayList<>();
        SharedPreferences prefs = a.getSharedPreferences(PLAYER_FILE, Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONObject(prefs.getString(PLAYER_KEY, "{}")).optJSONArray("players");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject p = arr.optJSONObject(i);
                if (p != null && PLAYER_BANDS.contains(p.optString("ageBand"))) out.add(p.optString("alias"));
            }
        } catch (JSONException e) {
            return new ArrayList<>(); // corrupt store: show no players rather than crash
        }
        return out;
    }
}
