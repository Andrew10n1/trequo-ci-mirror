package com.pitchcraft.coach;

import android.content.Intent;
import android.net.Uri;
import android.util.Log;

/**
 * Resources hub surface (21 Dec 2026): renders {@link ResourceHub} so
 * every usable resource for this personal, unpublished, non-profit
 * education app is reachable in-app with its tier, how to use it and
 * its next step — no dead ends. Links open the official source;
 * personal-use data stays on this device and is never redistributed.
 */
final class ResourceHubView {

    private ResourceHubView() {}

    static void render(MainActivity a) {
        a.body.addView(DJugendUi.kicker(a, "Ressourcen · Resources hub"));
        a.body.addView(DJugendUi.body(a, PersonalUsePolicy.LABEL));
        a.body.addView(DJugendUi.body(a, PersonalUsePolicy.DISTRIBUTION_BLOCK));
        GuidedFlow.Step step = GuidedFlow.resources(
                ResourceHub.Category.values().length, false);
        a.body.addView(DJugendUi.card(a, true,
                DJugendUi.title(a, step.title), DJugendUi.body(a, step.body)));
        a.body.addView(a.button(step.actionLabel, () -> a.showPage(step.route), true));
        for (ResourceHub.Category c : ResourceHub.Category.values()) {
            a.body.addView(DJugendUi.kicker(a, ResourceHub.categoryTitle(c)));
            for (ResourceHub.Resource r : ResourceHub.byCategory(c)) {
                MatchSourceRegister.Entry entry =
                        MatchSourceRegister.require(r.sourceId);
                a.body.addView(DJugendUi.card(a, false,
                        DJugendUi.title(a, r.title),
                        DJugendUi.body(a, r.wiring.label),
                        DJugendUi.body(a, r.gives),
                        DJugendUi.body(a, r.how),
                        DJugendUi.body(a, "Next: " + r.nextStep),
                        DJugendUi.body(a, entry.attribution + ". "
                                + entry.licence),
                        DJugendUi.body(a, PersonalUsePolicy.rowLabel(r.sourceId))));
                a.body.addView(a.button("Öffnen · Open: " + r.title,
                        () -> open(a, r)));
                String search = ResourceHub.searchUrl(r.sourceId, "Zamalek");
                if (!search.equals(r.url) && search.startsWith("https://")) {
                    a.body.addView(a.button("Zamalek suchen · Search: " + r.title,
                            () -> ArticleWebActivity.open(a, search, r.title,
                                    entry.name, r.label())));
                }
            }
        }
        renderCatalogue(a);
    }

    /**
     * Checklist catalogue rows: every row names detail, label and next
     * step, and every row has a working button (open inside only for
     * owner-confirmed trusted domains + official video hosts; other
     * hosts open at the source in the browser until confirmed; rows
     * without a URL route to Analyse/guided or an official clip
     * search). An empty catalogue is a labelled fallback, not silence.
     */
    private static void renderCatalogue(MainActivity a) {
        ResourceCatalogue.ensureLoaded(a);
        if (ResourceCatalogue.totalRows() == 0) {
            a.body.addView(DJugendUi.card(a, false,
                    DJugendUi.title(a, "Katalog · Catalogue unavailable"),
                    DJugendUi.body(a, "The bundled resource catalogue did "
                            + "not load. The wired hub rows above still work; "
                            + "next: Analyse home search, guided match "
                            + "analysis, or the official clip search on a "
                            + "picked fixture — no dead end.")));
            a.body.addView(a.button("Analyse öffnen · Open Analyse",
                    () -> a.showPage("analysehome")));
            return;
        }
        a.body.addView(DJugendUi.title(a,
                "Katalog · Catalogue (" + ResourceCatalogue.totalRows() + ")"));
        // Snapshot date + age from the catalogue data itself, so
        // staleness is visible instead of implied-fresh.
        java.util.Calendar now = java.util.Calendar.getInstance();
        String today = String.format(java.util.Locale.ROOT,
                "%04d-%02d-%02d", now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH) + 1,
                now.get(java.util.Calendar.DAY_OF_MONTH));
        a.body.addView(DJugendUi.body(a, ResourceCatalogue.stalenessLine(
                ResourceCatalogue.catalogueDate(), today)));
        // Link-sweep result from the catalogue data itself, so link
        // freshness is stated with counts instead of implied.
        String linkCheck = ResourceCatalogue.linkCheckLine();
        if (!linkCheck.isEmpty()) {
            a.body.addView(DJugendUi.body(a, linkCheck));
        }
        a.body.addView(DJugendUi.body(a,
                "Nur persönliche Bildung, keine Weitergabe. Nur Link/Einbettung; "
                        + "neue Artikel-Hosts öffnen am Original, bis bestätigt. "
                        + "Personal education use, no distribution. Link/embed "
                        + "only; new article hosts open at the source until "
                        + "confirmed."));
        // Wire the catalogue's own honesty labels into the hub header so
        // they are shown, not just stored (personal-use / open-at-source
        // / link-only). Empty when the catalogue did not load.
        for (String key : new String[] {"personal_use_only",
                "open_at_source", "link_only"}) {
            String text = ResourceCatalogue.labelText(key);
            if (!text.isEmpty()) a.body.addView(DJugendUi.body(a, text));
        }
        // Catalogue filter: 276 cards in one scroll is a search hole,
        // so the hub filters in place (accent-folded, EN+DE fields).
        // The query survives leaving and returning to this page.
        android.widget.EditText filter = AnalyseUi.field(a,
                "Katalog filtern · Filter catalogue (z. B. Zamalek 2002)");
        if (!savedFilter.isEmpty()) filter.setText(savedFilter);
        a.body.addView(filter);
        android.widget.LinearLayout results =
                new android.widget.LinearLayout(a);
        results.setOrientation(android.widget.LinearLayout.VERTICAL);
        a.body.addView(a.button("Filtern · Filter", () -> {
            savedFilter = filter.getText().toString();
            renderCatalogueRows(a, results);
        }));
        a.body.addView(a.button("Alle zeigen · Show all", () -> {
            savedFilter = "";
            filter.setText("");
            renderCatalogueRows(a, results);
        }));
        a.body.addView(results);
        renderCatalogueRows(a, results);
        renderFallbacks(a);
    }

    /** Filter query kept across visits to this embedded hub page. */
    private static String savedFilter = "";

    /**
     * Catalogue rows for the current filter, grouped by section.
     * No hits is the catalogue's own empty-search fallback (broaden:
     * drop the year, try an alias) with a route onward, not a blank.
     */
    private static void renderCatalogueRows(MainActivity a,
            android.widget.LinearLayout results) {
        results.removeAllViews();
        java.util.List<ResourceCatalogue.Hit> hits =
                ResourceCatalogue.search(savedFilter);
        if (hits.isEmpty()) {
            results.addView(DJugendUi.card(a, false,
                    DJugendUi.title(a,
                            "Keine Treffer · No catalogue matches"),
                    DJugendUi.body(a,
                            "Weiter: Jahr weglassen, Alias versuchen "
                                    + "(z. B. Zamalek statt Zamalek SC), "
                                    + "oder alle Einträge zeigen. "
                                    + "Next: drop the year, try an alias "
                                    + "term, or show all entries — the "
                                    + "famous rail and Analyse search "
                                    + "stay one tap away.")));
            results.addView(a.button("Alle zeigen · Show all", () -> {
                savedFilter = "";
                renderCatalogueRows(a, results);
            }));
            results.addView(a.button("Analyse öffnen · Open Analyse",
                    () -> a.showPage("analysehome")));
            return;
        }
        if (!savedFilter.trim().isEmpty()) {
            results.addView(DJugendUi.body(a,
                    hits.size() + " Treffer · matches"));
        }
        String section = null;
        for (ResourceCatalogue.Hit hit : hits) {
            if (!hit.section.equals(section)) {
                section = hit.section;
                int count = 0;
                for (ResourceCatalogue.Hit h : hits) {
                    if (h.section.equals(section)) count++;
                }
                results.addView(DJugendUi.title(a,
                        sectionTitle(section) + " (" + count + ")"));
            }
            renderCatalogueRow(a, results, hit.section, hit.row);
        }
    }

    /** One catalogue card plus its working button (never a dead end). */
    private static void renderCatalogueRow(MainActivity a,
            android.widget.LinearLayout results, String section,
            org.json.JSONObject row) {
        boolean german = german(a);
        String title = ResourceCatalogue.rowText(row, "title", german);
        String url = row.optString("url");
        // Rows the link sweep could not prove live carry an honest
        // linkStatus (blocked/unchecked/maintenance, EN+DE); it is
        // shown on the card, never silently dropped.
        String linkStatus = ResourceCatalogue.rowText(row,
                "linkStatus", german);
        if (linkStatus.isEmpty()) {
            results.addView(DJugendUi.card(a, false,
                    DJugendUi.title(a, title),
                    DJugendUi.body(a, ResourceCatalogue.rowText(row,
                            "detail", german)),
                    DJugendUi.body(a, "Weiter \u00b7 Next: "
                            + ResourceCatalogue.rowText(row, "next",
                                    german)),
                    DJugendUi.body(a, ResourceCatalogue.rowLabel(row,
                            german))));
        } else {
            results.addView(DJugendUi.card(a, false,
                    DJugendUi.title(a, title),
                    DJugendUi.body(a, ResourceCatalogue.rowText(row,
                            "detail", german)),
                    DJugendUi.body(a, linkStatus),
                    DJugendUi.body(a, "Weiter \u00b7 Next: "
                            + ResourceCatalogue.rowText(row, "next",
                                    german)),
                    DJugendUi.body(a, ResourceCatalogue.rowLabel(row,
                            german))));
        }
        if (openable(url)) {
            boolean inside = opensInside(url);
            results.addView(a.button((inside
                            ? "Öffnen · Open: "
                            : "Am Original öffnen · Open at source: ")
                            + title,
                    () -> openCatalogueRow(a, url, title,
                            ResourceCatalogue.rowLabel(row, german(a)))));
        } else if ("methods".equals(section)
                || "guidedTypes".equals(section)) {
            results.addView(a.button("Geführt starten · Start guided: "
                    + title, () -> a.showPage("analysehome")));
        } else {
            // Search stays on the English title: official clip
            // titles are indexed in English even in DE locale.
            String clipSearch = ResourceHub.searchUrl("youtube",
                    row.optString("title") + " highlights");
            results.addView(a.button(
                    "Offizielle Clips suchen · Official clip search: "
                            + title,
                    () -> ArticleWebActivity.open(a, clipSearch, title,
                            "YouTube",
                            "Official-channel clip search. Link only; "
                                    + "nothing is downloaded. "
                                    + ResourceCatalogue.rowLabel(
                                            row, german(a)))));
        }
    }

    /** True when the device locale is German (labelDe selection). */
    private static boolean german(MainActivity a) {
        return "de".equals(a.getResources().getConfiguration()
                .getLocales().get(0).getLanguage());
    }

    /** Bilingual catalogue section heading, DE first (house style). */
    private static String sectionTitle(String section) {
        switch (section) {
            case "additions": return "Erg\u00e4nzungen \u00b7 Additions";
            case "famous": return "Ber\u00fchmte Spiele \u00b7 Famous matches";
            case "methods": return "Methoden \u00b7 Methods";
            case "data": return "Daten \u00b7 Data";
            case "video": return "Video \u00b7 Video";
            case "tools": return "Werkzeuge \u00b7 Tools";
            case "matches": return "Spiele \u00b7 Matches";
            case "zamalek": return "Zamalek \u00b7 Zamalek";
            case "zamalekFamous":
                return "Zamalek-Klassiker \u00b7 Zamalek famous";
            case "guidedTypes":
                return "Gef\u00fchrte Analysen \u00b7 Guided analyses";
            default: return section;
        }
    }

    /** The 20 offline/empty/error/link-rot states, each with its next steps. */
    private static void renderFallbacks(MainActivity a) {
        java.util.List<org.json.JSONObject> fallbacks =
                ResourceCatalogue.fallbacks();
        if (fallbacks.isEmpty()) return;
        a.body.addView(DJugendUi.title(a,
                "Wenn etwas fehlt · If something is missing ("
                        + fallbacks.size() + ")"));
        for (org.json.JSONObject f : fallbacks) {
            // Title is the bilingual catalogue label for this state, not
            // the raw state id; the id stays as a small provenance line.
            String label = ResourceCatalogue.labelText(f.optString("labelKey"));
            boolean german = german(a);
            a.body.addView(DJugendUi.card(a, false,
                    DJugendUi.title(a, label.isEmpty()
                            ? f.optString("state") : label),
                    DJugendUi.body(a, f.optString("state")),
                    DJugendUi.body(a, "Weiter \u00b7 Next: "
                            + ResourceCatalogue.rowText(
                                    f, "primaryNext", german)),
                    DJugendUi.body(a, "Oder \u00b7 Or: "
                            + ResourceCatalogue.rowText(
                                    f, "secondaryNext", german))));
        }
    }

    /**
     * Open-inside rule: owner-confirmed trusted domains (the four
     * confirmed 2026-12-24 plus the five already registered) and
     * official video hosts. Every other catalogue host — including
     * the 11 new article hosts the owner has NOT confirmed — opens
     * at the source in the browser, never inside, until confirmed.
     */
    static boolean opensInside(String url) {
        if (url == null || !url.startsWith("https://")) return false;
        String host = Uri.parse(url).getHost();
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.ROOT);
        String[] inside = {"fifa.com", "dfb.de", "uefa.com", "thefa.com",
                "theifab.com", "englandfootball.com", "dfb-akademie.de",
                "fussball.de", "fifatrainingcentre.com", "youtube.com",
                "youtu.be", "uefa.tv"};
        for (String domain : inside) {
            if (host.equals(domain) || host.endsWith("." + domain)) return true;
        }
        return false;
    }

    private static void openCatalogueRow(MainActivity a, String url,
                                         String title, String label) {
        if (opensInside(url)) {
            ArticleWebActivity.open(a, url, title, "Resource catalogue", label);
            return;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException e) {
            // No browser: the card still names detail/next/label, and
            // Analyse/guided routes remain — not a dead end.
            Log.w("ResourceHubView", "no browser for catalogue row", e);
        }
    }

    /** HTTPS only, except the one documented http source (ClubElo). */
    static boolean openable(String url) {
        return url != null && (url.startsWith("https://")
                || url.startsWith("http://clubelo.com/"));
    }

    private static void open(MainActivity a, ResourceHub.Resource r) {
        if (!openable(r.url)) return;
        // Owner rule: articles/videos open inside the app. Only the
        // one documented http source (ClubElo, cleartext blocked in
        // the WebView) goes to the external browser.
        if (r.url.startsWith("https://")) {
            ArticleWebActivity.open(a, r.url, r.title,
                    MatchSourceRegister.require(r.sourceId).name, r.label());
            return;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(r.url)));
        } catch (RuntimeException ignored) {
            // No browser available: the card above still names the source
            // and its next step, so the resource is not a dead end.
        }
    }
}
