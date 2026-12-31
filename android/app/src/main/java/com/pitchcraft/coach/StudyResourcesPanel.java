package com.pitchcraft.coach;

/* Shared UI for study resources (Nov 26 2026, Instinct). IMPLEMENTED, NOT COMPILED OR RUN.
   Hosts call one of: StudyResourcesPanel.addForTrack(a, "t3", showEmpty), addForLesson(a, lessonId, showEmpty), addAll(a).
   Each appends cards to a.body. Cards show: title, publisher, language, access, the status line (link-only label when not read),
   what it is (only when read), the mapped lessons count, an "Open link" button, and the loop steps with a note field and
   "Mark step done". Steps of kind session, coach and review also get a hand-off button to the matching page.
   Notes are stored on the device under study.resources.log.v1 and never sent to Coach K.
   Live liveness (Lane D, 3 Dec 2026): on open, every listed link is re-checked in the background
   (StudyResourceLinks — HEAD, GET fallback, 8s timeouts). A link confirmed dead (HTTP 404/410)
   is hidden from the panel and counted in the status line; a link that cannot be checked is
   flagged in the status line, never hidden, and still opens. The check never touches
   StudyResources' parsing, readStatus rules or log behaviour, and never deletes the user's
   notes: a hidden resource's log steps stay in study.resources.log.v1 and the resource reappears on
   the next open if its link works again. The panel never re-renders the host page when a
   check lands — cards are hidden in place and only the status line text changes, so scroll
   position and typed notes survive. */

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class StudyResourcesPanel {
    private StudyResourcesPanel() {
    }

    /** One link under check: its URL (the cache key) and the card holder to hide in place when it is confirmed dead. */
    private static final class CheckTarget {
        final String url;
        final LinearLayout holder;

        CheckTarget(String url, LinearLayout holder) {
            this.url = url;
            this.holder = holder;
        }
    }

    private static boolean german() {
        return AnalysisConfidence.german();
    }

    /** Exhibit plaques above the resource figures EN+DE. */
    private static void addPlaques(MainActivity a) {
        a.body.addView(MatchLabExhibit.chainStrip(a, german()));
        a.body.addView(MatchLabExhibit.uncertaintyPlaque(a, german(), null));
        a.body.addView(MatchLabExhibit.capabilityPlaque(a, german()));
    }

    static void addForTrack(MainActivity a, String trackId, boolean showEmpty) {
        StudyResources.ensureLoaded(a);
        render(a, StudyResources.forTrack(trackId), german() ? "Studienressourcen für diesen Pfad" : "Study resources for this track", showEmpty);
    }

    static void addForLesson(MainActivity a, String lessonId, boolean showEmpty) {
        StudyResources.ensureLoaded(a);
        List<StudyResources.LessonLink> links = StudyResources.linksForLesson(lessonId);
        List<StudyResources.Resource> mapped = StudyResources.forLesson(lessonId);
        if (links.isEmpty()) {
            render(a, mapped, german() ? "Studienressourcen für diese Lektion" : "Study resources for this lesson", showEmpty);
            return;
        }
        a.addSectionTitle(german() ? "Studienressourcen für diese Lektion" : "Study resources for this lesson");
        addPlaques(a);
        KeyValueStore store = new StoreKeyValue(a.store);
        List<StudyResources.LogEntry> log = StudyResources.readLog(store);
        Map<String, StudyResourceLinks.Result> cache = StudyResourceLinks.load(store);
        List<CheckTarget> targets = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        for (StudyResources.LessonLink l : links) {
            String[] t = StudyResources.target(l.resourceId);
            if (t == null) continue;
            urls.add(t[1]);
        }
        TextView statusView = addStatusLine(a, cache, urls);
        for (int i = 0; i < links.size(); i++) {
            if (i > 0) a.body.addView(ReviewUi.spacer(a, 10));
            final StudyResources.LessonLink l = links.get(i);
            final String[] t = StudyResources.target(l.resourceId);
            if (t == null) continue;
            StudyResourceLinks.Result cached = cache.get(t[1]);
            if (cached != null && cached.status == StudyResourceLinks.Status.DEAD) {
                // Confirmed dead on a previous check: hidden, counted in the status line,
                // still re-checked in the background so it can come back on the next open.
                targets.add(new CheckTarget(t[1], null));
                continue;
            }
            LinearLayout holder = a.column(a);
            String logId = lessonId + ":" + l.resourceId;
            holder.setTag("res.link." + logId);
            LinearLayout savedBody = a.body;
            a.body = holder;
            try {
                lessonLinkCard(a, lessonId, l, t, store, log, i);
            } finally {
                a.body = savedBody;
            }
            a.body.addView(holder);
            targets.add(new CheckTarget(t[1], holder));
        }
        verifyInBackground(a, store, targets, statusView);
    }

    static void addAll(MainActivity a) {
        StudyResources.ensureLoaded(a);
        render(a, StudyResources.all(), german() ? "Studienressourcen" : "Study resources", true);
    }

    private static void render(MainActivity a, List<StudyResources.Resource> list, String heading, boolean showEmpty) {
        if (list.isEmpty()) {
            if (!showEmpty) return;
            a.addSectionTitle(heading);
            addPlaques(a);
            String line = StudyResources.stateLine();
            a.addTextTo(a.body, line.isEmpty() ? (german() ? "Hier ist noch keine Ressource zugeordnet." : "No resource is mapped here yet.") : line, 12, TrequoTheme.TEXT_MUTED, false);
            return;
        }
        a.addSectionTitle(heading);
        addPlaques(a);
        KeyValueStore store = new StoreKeyValue(a.store);
        List<StudyResources.LogEntry> log = StudyResources.readLog(store);
        Map<String, StudyResourceLinks.Result> cache = StudyResourceLinks.load(store);
        List<String> urls = new ArrayList<>();
        for (StudyResources.Resource r : list) urls.add(r.url);
        TextView statusView = addStatusLine(a, cache, urls);
        List<CheckTarget> targets = new ArrayList<>();
        for (StudyResources.Resource r : list) {
            StudyResourceLinks.Result cached = cache.get(r.url);
            if (cached != null && cached.status == StudyResourceLinks.Status.DEAD) {
                // Confirmed dead on a previous check: hidden, counted in the status line,
                // still re-checked in the background so it can come back on the next open.
                targets.add(new CheckTarget(r.url, null));
                continue;
            }
            // One holder per card so a link confirmed dead by the background check can be
            // hidden in place (View.GONE) without re-rendering the host page. Same a.body
            // swap LearnHub uses for the track-details panel.
            LinearLayout holder = a.column(a);
            holder.setTag("res.card." + r.id);
            LinearLayout savedBody = a.body;
            a.body = holder;
            try {
                card(a, r, store, log);
            } finally {
                a.body = savedBody;
            }
            a.body.addView(holder);
            targets.add(new CheckTarget(r.url, holder));
        }
        verifyInBackground(a, store, targets, statusView);
    }

    /** The one honest line at the top of the panel: check state from the cache, updated in
        place when the background check lands. Returns the view so the background callback
        can update it without touching anything else on the page. */
    private static TextView addStatusLine(MainActivity a, Map<String, StudyResourceLinks.Result> cache, List<String> urls) {
        TextView statusView = a.text(initialStatus(cache, urls), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
        statusView.setTag("res.status");
        a.body.addView(statusView);
        return statusView;
    }

    /** Status text from the cache alone: "Checking resource links…" when nothing was ever
        checked, otherwise the last check date plus how many links are currently hidden. */
    private static String initialStatus(Map<String, StudyResourceLinks.Result> cache, List<String> urls) {
        long lastChecked = StudyResourceLinks.lastCheckedMs(cache);
        if (lastChecked <= 0) return german() ? "Ressourcen-Links werden geprüft\u2026" : "Checking resource links\u2026";
        int hidden = 0;
        for (String url : urls) {
            StudyResourceLinks.Result r = cache.get(url);
            if (r != null && r.status == StudyResourceLinks.Status.DEAD) hidden++;
        }
        if (german()) return "Links zuletzt geprüft " + StudyResourceLinks.formatCheckedDate(lastChecked) + "."
                + (hidden == 0 ? "" : " " + hidden + " " + (hidden == 1 ? "Link" : "Links") + " nicht mehr verfügbar \u2014 verborgen.");
        return "Links last checked " + StudyResourceLinks.formatCheckedDate(lastChecked) + "."
                + (hidden == 0 ? "" : " " + hidden + " " + plural(hidden, "link") + " no longer available \u2014 hidden.");
    }

    /**
     * Re-check every listed URL in the background and update the panel in place. Never
     * blocks the UI, never re-renders the host page (scroll position and typed notes
     * survive), and never touches the user's log. A link confirmed dead by this check has
     * its holder hidden on the spot; a link that cannot be checked stays visible and is
     * counted in the status line; a previously hidden link that works again reappears on
     * the next open (this pass only ever hides, it never rebuilds cards).
     */
    private static void verifyInBackground(final MainActivity a, final KeyValueStore store,
            final List<CheckTarget> targets, final TextView statusView) {
        if (targets.isEmpty()) return;
        final List<String> urls = new ArrayList<>();
        for (CheckTarget t : targets) urls.add(t.url);
        a.submitWorker(() -> {
            Map<String, StudyResourceLinks.Result> fresh = StudyResourceLinks.verifyAll(urls);
            Map<String, StudyResourceLinks.Result> merged = merge(StudyResourceLinks.load(store), fresh);
            StudyResourceLinks.save(store, merged);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || statusView.getParent() == null) return;
                for (CheckTarget t : targets) {
                    StudyResourceLinks.Result r = fresh.get(t.url);
                    if (r != null && r.status == StudyResourceLinks.Status.DEAD && t.holder != null) {
                        t.holder.setVisibility(View.GONE);
                    }
                }
                statusView.setText(statusSummary(targets, merged, fresh));
            });
        });
    }

    /** Merge a fresh check into the cache: UNKNOWN never overwrites a decisive cached
        verdict, so going offline never erases a good answer and never hides a link.
        Only ALIVE/DEAD replace what is stored. */
    private static Map<String, StudyResourceLinks.Result> merge(Map<String, StudyResourceLinks.Result> old,
            Map<String, StudyResourceLinks.Result> fresh) {
        Map<String, StudyResourceLinks.Result> out = new java.util.LinkedHashMap<>(old);
        for (Map.Entry<String, StudyResourceLinks.Result> e : fresh.entrySet()) {
            if (e.getValue() == null) continue;
            if (e.getValue().status == StudyResourceLinks.Status.UNKNOWN && out.containsKey(e.getKey())) continue;
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Status text after a background check: checked date, how many links are now hidden
        as confirmed dead, and how many could not be checked (still shown, flagged). */
    private static String statusSummary(List<CheckTarget> targets, Map<String, StudyResourceLinks.Result> merged,
            Map<String, StudyResourceLinks.Result> fresh) {
        int hidden = 0;
        for (CheckTarget t : targets) {
            StudyResourceLinks.Result r = merged.get(t.url);
            if (r != null && r.status == StudyResourceLinks.Status.DEAD) hidden++;
        }
        int unknown = 0;
        for (CheckTarget t : targets) {
            StudyResourceLinks.Result r = fresh.get(t.url);
            if (r != null && r.status == StudyResourceLinks.Status.UNKNOWN) unknown++;
        }
        String date = StudyResourceLinks.formatCheckedDate(StudyResourceLinks.lastCheckedMs(merged));
        if (german()) {
            String geprueft = date.isEmpty() ? "Links geprüft." : "Links geprüft " + date + ".";
            String weg = hidden + " " + (hidden == 1 ? "Link" : "Links") + " nicht mehr verfügbar \u2014 verborgen.";
            if (hidden > 0 && unknown > 0) return weg + " " + unknown + " konnten nicht geprüft werden \u2014 gespeicherte Liste wird gezeigt. " + geprueft;
            if (hidden > 0) return weg + " " + geprueft;
            if (unknown > 0) return "Links erneut geprüft " + date + " \u2014 " + unknown + " konnten nicht geprüft werden, gespeicherte Liste wird gezeigt.";
            return "Alle Links geprüft " + date + " \u2014 verfügbar.";
        }
        String checked = date.isEmpty() ? "Links checked." : "Links checked " + date + ".";
        if (hidden > 0 && unknown > 0) {
            return hidden + " " + plural(hidden, "link") + " no longer available \u2014 hidden. "
                    + unknown + " could not be checked \u2014 showing the saved list. " + checked;
        }
        if (hidden > 0) return hidden + " " + plural(hidden, "link") + " no longer available \u2014 hidden. " + checked;
        if (unknown > 0) return "Links re-checked " + date + " \u2014 " + unknown + " could not be checked, showing the saved list.";
        return "All links checked " + date + " \u2014 available.";
    }

    private static String plural(int n, String word) {
        return n == 1 ? word : word + "s";
    }

    /** One lesson-link block (card button + pairing + task + note + save button), rendered
        into the caller's a.body — the caller swaps a.body to the link's holder first. */
    private static void lessonLinkCard(final MainActivity a, final String lessonId, final StudyResources.LessonLink l,
            final String[] t, final KeyValueStore store, List<StudyResources.LogEntry> log, final int idx) {
        a.addCardButton(t[0], (l.item.isEmpty() ? "" : l.item + " \u00b7 ") + t[2], () -> ArticleWebActivity.open(a, t[1], t[0], "", ""));
        if (!l.pairing.isEmpty()) a.addTextTo(a.body, l.pairing, 11, TrequoTheme.TEXT_MUTED, false);
        a.addTextTo(a.body, l.task, 12, TrequoTheme.TEXT_SECONDARY, false);
        final String logId = lessonId + ":" + l.resourceId;
        boolean done = StudyResources.isDone(log, logId, idx);
        final EditText note = a.edit(german() ? "Deine Notiz (bleibt auf diesem Gerät)" : "Your note (stays on this device)");
        a.body.addView(note);
        final android.widget.TextView[] saveButton = new android.widget.TextView[1];
        saveButton[0] = TrequoUi.secondaryButton(a, done ? (german() ? "Erledigt, weitere Notiz speichern" : "Done, save another note") : (german() ? "Aufgabe als erledigt markieren" : "Mark task done"), () -> {
            StudyResources.logStep(store, logId, idx, note.getText().toString(), System.currentTimeMillis());
            a.toast(german() ? "Auf diesem Gerät gespeichert" : "Saved on this device");
            saveButton[0].setText(saveButton[0].getContext()
                    .getString(R.string.lint_b_saved_another_note));
        });
        a.body.addView(saveButton[0]);
    }

    private static void card(final MainActivity a, final StudyResources.Resource r, final KeyValueStore store, List<StudyResources.LogEntry> log) {
        // Short, scannable header; the full reading provenance and access limits sit in a disclosure right below.
        String shortStatus = r.pageRead ? (german() ? "Von Trequo gelesen" : "Read by Trequo") + (r.readOn.isEmpty() ? "" : " " + r.readOn)
                : (german() ? "Nur Link, nicht von Trequo geprüft" : StudyResources.NOT_REVIEWED_LABEL);
        String sub = r.publisher;
        if (!r.language.isEmpty()) sub += (sub.isEmpty() ? "" : " · ") + r.language.toUpperCase(java.util.Locale.ROOT);
        sub += (sub.isEmpty() ? "" : " · ") + (german() ? "Zugang " : "access ") + r.access + " · " + shortStatus;
        a.addCardButton(r.title, sub,
                () -> ArticleWebActivity.open(a, r.url, r.title, r.publisher, ""));
        a.addDisclosure(a.body, german() ? "Was Trequo gelesen hat und Zugangsgrenzen" : "What Trequo read and access limits", r.statusLine());
        if (!r.whatItIs.isEmpty()) a.addTextTo(a.body, r.whatItIs, 12, TrequoTheme.TEXT_SECONDARY, false);
        if (r.loop.isEmpty()) {
            a.addTextTo(a.body, german() ? "Für diese Ressource ist noch keine Studienaufgabe geschrieben." : "No study task is written for this resource yet.", 12, TrequoTheme.TEXT_MUTED, false);
            return;
        }
        for (int i = 0; i < r.loop.size(); i++) {
            if (i > 0) a.body.addView(ReviewUi.spacer(a, 10));
            final int step = i;
            StudyResources.Step s = r.loop.get(i);
            final boolean done = StudyResources.isDone(log, r.id, step);
            a.addTextTo(a.body, (i + 1) + ". " + label(s.kind, german()) + (done ? " \u2713" : ""), 13, TrequoTheme.TEXT, true);
            a.addTextTo(a.body, s.prompt, 12, TrequoTheme.TEXT_SECONDARY, false);
            final String page = pageFor(s.kind);
            if (page != null) a.addCardButton(handoffLabel(s.kind, german()), "", () -> a.showPage(page));
            final EditText note = a.edit(german() ? "Deine Notiz (bleibt auf diesem Gerät)" : "Your note (stays on this device)");
            a.body.addView(note);
            final android.widget.TextView[] saveButton = new android.widget.TextView[1];
            saveButton[0] = TrequoUi.secondaryButton(a, done ? (german() ? "Weitere Notiz speichern" : "Save another note") : (german() ? "Schritt als erledigt markieren" : "Mark step done"), () -> {
                // No page re-render: the lesson step, scroll position and other typed text stay as they are.
                StudyResources.logStep(store, r.id, step, note.getText().toString(), System.currentTimeMillis());
                a.toast(german() ? "Auf diesem Gerät gespeichert" : "Saved on this device");
                saveButton[0].setText(saveButton[0].getContext()
                    .getString(R.string.lint_b_saved_another_note));
            });
            a.body.addView(saveButton[0]);
        }
    }

    static String label(String kind, boolean german) {
        if (!german) return label(kind);
        switch (kind) {
            case "study": return "Studieren";
            case "explain": return "Erkläre es in eigenen Worten";
            case "session": return "Entwirf eine Einheit";
            case "coach": return "Coache es";
            default: return "Überprüfen";
        }
    }

    static String label(String kind) {
        switch (kind) {
            case "study": return "Study";
            case "explain": return "Explain it in your words";
            case "session": return "Design a session";
            case "coach": return "Coach it";
            default: return "Review";
        }
    }

    /** Page id for showPage, or null when the step has no hand-off. */
    static String pageFor(String kind) {
        if ("session".equals(kind)) return "session";
        if ("review".equals(kind)) return "review";
        return null;
    }

    static String handoffLabel(String kind, boolean german) {
        if (!german) return handoffLabel(kind);
        return "session".equals(kind) ? "Einheiten-Builder öffnen" : "Spielüberprüfung öffnen";
    }

    static String handoffLabel(String kind) {
        return "session".equals(kind) ? "Open Session Builder" : "Open Match Review";
    }
}

