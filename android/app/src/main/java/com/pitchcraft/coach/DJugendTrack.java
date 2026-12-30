package com.pitchcraft.coach;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * D-Jugend track sections, shown as collapsible drawers so the tab reads as a menu: lessons,
 * one decision scenario, German drill notes with optional video, the development observation
 * sheet and the sources. All text comes from sourced JSON assets; nothing is marked approved.
 * Open drawers live in the owning screen's set, so they survive a redraw.
 */
final class DJugendTrack {
    // Audit C-05: observation notes about minors live in the local-only
    // welfare file (excluded from Auto Backup / transfer / export / sync),
    // not the general pitchcraft prefs. Legacy copies migrate on read.
    private static final String PREFS = "pitchcraft_playerdev";
    private static final String LEGACY_PREFS = "pitchcraft";
    private static final String OBS_KEY = "djugend.observation.v1";

    private final MainActivity a;
    private final Runnable redraw;
    private final Set<String> open;
    private String chosenOption;
    /** Graded quiz choices, key lessonId:index, value chosen option index. */
    private final Map<String, Integer> quizChoices = new HashMap<>();

    DJugendTrack(MainActivity a, Runnable redraw, Set<String> open) {
        this.a = a;
        this.redraw = redraw;
        this.open = open;
    }

    static JSONObject load(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
            return new JSONObject(buf.toString("UTF-8"));
        } catch (IOException | JSONException e) {
            return null;
        }
    }

    /** Lessons: one drawer per lesson, closed until opened. */
    void renderLessons() {
        JSONObject doc = load(a, "djugend_track.json");
        if (doc == null) { a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.djugend_draft_missing))); return; }
        JSONObject sources = doc.optJSONObject("sources");
        JSONArray lessons = doc.optJSONArray("lessons");
        List<View> rows = new ArrayList<>();
        // Wire-all W3 honesty line, verbatim from content: personal DE use,
        // EN curated/not native-reviewed, Lane F units owner-sight pending.
        // Existing labels only; no official rule is invented here.
        String status = doc.optString("status");
        if (!status.isEmpty()) rows.add(CreateStudiosUi.caption(a, status
                + " \u00B7 Englisch: kuratierte \u00DCbersetzung, nicht nativ gepr\u00FCft"
                + " \u00B7 English: curated translation, not native-reviewed."));
        String laneNote = doc.optString("laneFNote");
        if (!laneNote.isEmpty()) rows.add(CreateStudiosUi.caption(a, laneNote));
        for (int i = 0; lessons != null && i < lessons.length(); i++) {
            JSONObject l = lessons.optJSONObject(i);
            if (l == null) continue;
            List<View> body = new ArrayList<>();
            body.add(line(a.getString(R.string.djugend_lbl_objective), l.optString("objective")));
            body.add(line(a.getString(R.string.djugend_lbl_why), l.optString("why")));
            body.add(line(a.getString(R.string.djugend_lbl_example), l.optString("example")));
            body.add(line(a.getString(R.string.djugend_lbl_check), l.optString("check")));
            body.add(line(a.getString(R.string.djugend_lbl_lookfor), l.optString("lookFor")));
            body.add(line(a.getString(R.string.djugend_lbl_basis), basisLabels(l.optJSONArray("basis"), sources)));
            addQuiz(body, l);
            LessonLanguageControl language = DJugendLanguage.forLesson(a, l.optString("id"),
                    l.optString("title"), l.optString("objective"), l.optString("why"),
                    l.optString("example"), l.optString("check"), l.optString("lookFor"),
                    quizText(l));
            if (language != null) {
                body.add(language.iconView());
                body.add(language.sheetView());
            }
            rows.add(CreateStudiosUi.drawer(a, open, "dj-lesson-" + l.optString("id"), l.optString("title"),
                    l.optString("objective"), false, body.toArray(new View[0])));
        }
        a.body.addView(CreateStudiosUi.drawer(a, open, "dj-lessons",
                a.getString(R.string.djugend_section_track), a.getResources().getQuantityString(R.plurals.djugend_menu_lessons_summary, lessons == null ? 0 : lessons.length(), lessons == null ? 0 : lessons.length()),
                false, rows.toArray(new View[0])));
    }

    /**
     * Graded check per lesson (content64): two questions, four options each,
     * tap to commit, then correct/wrong plus the guided explanation. Choice
     * state lives in quizChoices so a redraw keeps the feedback visible.
     */
    private void addQuiz(List<View> body, JSONObject lesson) {
        JSONArray quiz = lesson.optJSONArray("quiz");
        String lessonId = lesson.optString("id");
        for (int i = 0; quiz != null && i < quiz.length(); i++) {
            JSONObject item = quiz.optJSONObject(i);
            if (item == null) continue;
            body.add(CreateStudiosUi.caption(a, "Quiz " + (i + 1) + ": " + item.optString("q")));
            JSONArray opts = item.optJSONArray("opts");
            String key = lessonId + ":" + i;
            for (int j = 0; opts != null && j < opts.length(); j++) {
                final int choice = j;
                body.add(a.button(opts.optString(j), () -> {
                    quizChoices.put(key, choice);
                    redraw.run();
                }));
            }
            Integer chosen = quizChoices.get(key);
            if (chosen != null) {
                int correct = item.optInt("correct", -1);
                String verdict = a.getString(chosen == correct
                        ? R.string.datadepth_correct : R.string.datadepth_wrong);
                String answer = opts == null ? "" : opts.optString(correct);
                body.add(CreateStudiosUi.caption(a, verdict + " " + answer
                        + "\n" + item.optString("why")));
            }
        }
    }

    /** Plain-text quiz (question, options, answer, explanation) for the EN sheet. */
    private static String quizText(JSONObject lesson) {
        JSONArray quiz = lesson.optJSONArray("quiz");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; quiz != null && i < quiz.length(); i++) {
            JSONObject item = quiz.optJSONObject(i);
            if (item == null) continue;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append("Quiz ").append(i + 1).append(": ").append(item.optString("q"));
            JSONArray opts = item.optJSONArray("opts");
            for (int j = 0; opts != null && j < opts.length(); j++) {
                sb.append("\n").append(j + 1).append(". ").append(opts.optString(j));
            }
            int correct = item.optInt("correct", -1);
            sb.append("\n").append(opts == null ? "" : opts.optString(correct));
            sb.append("\n").append(item.optString("why"));
        }
        return sb.toString();
    }

    /** One decision: situation, four answers, feedback with its basis after a choice. */
    void renderScenario() {
        JSONObject sc = load(a, "djugend_scenario.json");
        if (sc == null) { a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.djugend_draft_missing))); return; }
        JSONObject trackDoc = load(a, "djugend_track.json");
        JSONObject sources = trackDoc == null ? null : trackDoc.optJSONObject("sources");
        JSONArray opts = sc.optJSONArray("options");
        List<View> body = new ArrayList<>();
        body.add(CreateStudiosUi.caption(a, sc.optString("situation")));
        body.add(CreateStudiosUi.caption(a, sc.optString("question")));
        for (int i = 0; opts != null && i < opts.length(); i++) {
            JSONObject o = opts.optJSONObject(i);
            if (o == null) continue;
            String oid = o.optString("id");
            body.add(a.button(o.optString("label"), () -> {
                chosenOption = oid;
                redraw.run();
            }));
        }
        for (int i = 0; chosenOption != null && opts != null && i < opts.length(); i++) {
            JSONObject o = opts.optJSONObject(i);
            if (o == null || !o.optString("id").equals(chosenOption)) continue;
            body.add(CreateStudiosUi.caption(a, o.optString("feedback")));
            body.add(line(a.getString(R.string.djugend_lbl_basis), basisLabel(o.optJSONObject("basis"), sources)));
        }
        if (chosenOption != null) {
            body.add(CreateStudiosUi.caption(a, a.getString(R.string.djugend_scenario_look) + " " + sc.optString("keyQuestion")));
            body.add(a.button(a.getString(R.string.djugend_scenario_reset), () -> {
                chosenOption = null;
                redraw.run();
            }));
        }
        a.body.addView(CreateStudiosUi.drawer(a, open, "dj-scenario",
                a.getString(R.string.djugend_section_scenario), sc.optString("title"), false, body.toArray(new View[0])));
    }

    /** Drills in German: one drawer per drill, with a video when a valid YouTube ID is stored. */
    void renderDrills() {
        JSONObject doc = load(a, "djugend_drills_de.json");
        if (doc == null) { a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.djugend_draft_missing))); return; }
        JSONObject sources = doc.optJSONObject("sources");
        JSONArray drills = doc.optJSONArray("drills");
        List<View> rows = new ArrayList<>();
        for (int i = 0; drills != null && i < drills.length(); i++) {
            JSONObject d = drills.optJSONObject(i);
            if (d == null) continue;
            List<View> body = new ArrayList<>();
            body.add(CreateStudiosUi.caption(a, d.optString("explanation")));
            body.add(line(a.getString(R.string.djugend_lbl_setup), d.optString("setup")));
            JSONArray points = d.optJSONArray("coachingPoints");
            for (int j = 0; points != null && j < points.length(); j++) body.add(CreateStudiosUi.caption(a, "• " + points.optString(j)));
            body.add(line(a.getString(R.string.djugend_lbl_basis), basisLabel(d.optJSONObject("basis"), sources)));
            String yt = d.optString("youtubeId", "");
            if (yt.matches("[A-Za-z0-9_-]{11}")) {
                body.add(videoView(yt));
            } else if (videoUrl(d).startsWith("https://")) {
                String url = videoUrl(d);
                body.add(a.button(a.getString(R.string.djugend_video_open), () ->
                        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)))));
            } else {
                body.add(CreateStudiosUi.caption(a, a.getString(R.string.djugend_video_none)));
            }
            rows.add(CreateStudiosUi.drawer(a, open, "dj-drill-" + d.optString("id"), d.optString("nameDe"),
                    d.optString("explanation"), false, body.toArray(new View[0])));
        }
        rows.add(a.button(a.getString(R.string.djugend_open_library), () ->
                TrequoTheme.startScreen(a, new Intent(a, DrillLibraryActivity.class))));
        a.body.addView(CreateStudiosUi.drawer(a, open, "dj-drills",
                a.getString(R.string.djugend_section_drills_de), a.getResources().getQuantityString(R.plurals.djugend_menu_drills_summary,
                        drills == null ? 0 : drills.length(), drills == null ? 0 : drills.length()),
                false, rows.toArray(new View[0])));
    }

    /** Observation sheet: one drawer per development area, five areas in total. */
    void renderObservation() {
        JSONObject doc = load(a, "djugend_observation.json");
        if (doc == null) { a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.djugend_draft_missing))); return; }
        JSONArray states = doc.optJSONArray("states");
        JSONObject saved = readObservation();
        JSONArray areas = doc.optJSONArray("areas");
        List<View> rows = new ArrayList<>();
        rows.add(CreateStudiosUi.caption(a, doc.optString("sourceNote")));
        rows.add(CreateStudiosUi.caption(a, a.getString(R.string.djugend_obs_note)));
        for (int i = 0; areas != null && i < areas.length(); i++) {
            JSONObject area = areas.optJSONObject(i);
            if (area == null) continue;
            List<View> items = new ArrayList<>();
            JSONArray its = area.optJSONArray("items");
            for (int j = 0; its != null && j < its.length(); j++) {
                final String key = area.optString("id") + "/" + j;
                final int current = saved.optInt(key, -1);
                final int next = current + 1 >= (states == null ? 0 : states.length()) ? -1 : current + 1;
                String stateText = current < 0 || states == null ? a.getString(R.string.djugend_obs_unset) : states.optString(current);
                items.add(a.button(its.optString(j) + " — " + stateText, () -> {
                    saveObservation(key, next);
                    redraw.run();
                }));
            }
            rows.add(CreateStudiosUi.drawer(a, open, "dj-area-" + area.optString("id"), area.optString("label"),
                    "", false, items.toArray(new View[0])));
        }
        a.body.addView(CreateStudiosUi.drawer(a, open, "dj-observation",
                a.getString(R.string.djugend_section_observation), a.getString(R.string.djugend_menu_observation_summary),
                false, rows.toArray(new View[0])));
    }

    private static String videoUrl(JSONObject drill) {
        JSONObject video = drill.optJSONObject("video");
        return video == null ? "" : video.optString("url", "");
    }

    // JavaScript is required by the official embed/publisher player this WebView exists for;
    // file/content access stays off and navigation is host-gated (see settings/client below).
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private View videoView(String youtubeId) {
        // Audit C-21: same restricted-embed discipline as VideoEmbedPolicy.
        // The id is interpolated into HTML, so it must be a bare video id.
        if (youtubeId == null || !youtubeId.matches("[A-Za-z0-9_-]{6,20}")) {
            return line("Video", "unavailable");
        }
        WebView web = new WebView(a);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setMixedContentMode(
                android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebViewClient(new android.webkit.WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(
                    WebView view, android.webkit.WebResourceRequest request) {
                String host = request.getUrl() == null ? "" : request.getUrl().getHost();
                return host == null || !(host.equals("www.youtube.com")
                        || host.equals("www.youtube-nocookie.com")
                        || host.endsWith(".youtube.com"));
            }
        });
        web.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                web.stopLoading();
                web.destroy();
            }
        });
        String html = "<iframe width='100%' height='220' src='https://www.youtube.com/embed/" + youtubeId
                + "?playsinline=1&rel=0' frameborder='0' allowfullscreen></iframe>";
        web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null);
        return web;
    }

    /** A label and its text on one caption line. */
    private View line(String label, String value) {
        return CreateStudiosUi.caption(a, label + ": " + value);
    }

    private String evidence(String type) {
        switch (type) {
            case "quelle": return a.getString(R.string.djugend_ev_quelle);
            case "übertragung": return a.getString(R.string.djugend_ev_uebertragung);
            case "zahl": return a.getString(R.string.djugend_ev_zahl);
            default: return a.getString(R.string.djugend_ev_praxis);
        }
    }

    private String basisLabels(JSONArray basis, JSONObject sources) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; basis != null && i < basis.length(); i++) {
            JSONObject b = basis.optJSONObject(i);
            if (b == null) continue;
            if (sb.length() > 0) sb.append("; ");
            sb.append(basisOne(b, sources));
        }
        return sb.length() == 0 ? a.getString(R.string.djugend_basis_none) : sb.toString();
    }

    private String basisLabel(JSONObject basis, JSONObject sources) {
        return basis == null ? a.getString(R.string.djugend_basis_none) : basisOne(basis, sources);
    }

    private String basisOne(JSONObject b, JSONObject sources) {
        String key = b.optString("source");
        JSONObject src = sources == null ? null : sources.optJSONObject(key);
        String name = src == null ? key : src.optString("name", key);
        String ref = b.optString("ref");
        return evidence(b.optString("type")) + " · " + name + (ref.isEmpty() ? "" : ", " + ref);
    }

    /** C-05: move any legacy observation copy out of the Auto-Backed-up
        general prefs at app start (MainActivity.onCreate), committed in
        order: local copy on disk before the legacy copy is removed.
        Idempotent; also called on read as a backstop. */
    // Synchronous on purpose: the legacy key is removed only after the migrated copy is
    // committed above, and the removal must not be reordered behind a later write.
    @android.annotation.SuppressLint("ApplySharedPref")
    static void migrateLegacyObservation(Context context) {
        android.content.SharedPreferences local =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        android.content.SharedPreferences legacy =
                context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE);
        String raw = legacy.getString(OBS_KEY, null);
        if (raw == null) return;
        if (local.getString(OBS_KEY, null) == null) {
            if (!local.edit().putString(OBS_KEY, raw).commit()) return;
        }
        legacy.edit().remove(OBS_KEY).commit();
    }

    private JSONObject readObservation() {
        migrateLegacyObservation(a);
        android.content.SharedPreferences local =
                a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = local.getString(OBS_KEY, null);
        try {
            return new JSONObject(raw == null ? "{}" : raw);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private void saveObservation(String key, int value) {
        JSONObject o = readObservation();
        try {
            if (value < 0) o.remove(key);
            else o.put(key, value);
        } catch (JSONException e) {
            return;
        }
        a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(OBS_KEY, o.toString()).apply();
    }
}
