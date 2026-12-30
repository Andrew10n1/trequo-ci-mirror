package com.pitchcraft.coach;

import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Drill library tab: filter by area and search the aim, then a detail page with coaching points. */
final class DJugendDrillsView {
    static String areaFilter = "";
    static String query = "";
    static String openDrill = "";

    private final MainActivity a;
    private final DJugendData data;
    private final Runnable redraw;

    DJugendDrillsView(MainActivity a, DJugendData data, Runnable redraw) {
        this.a = a;
        this.data = data;
        this.redraw = redraw;
    }

    /** Drills that match an area ("" for all) and a query on name or aim. */
    static List<DJugendDrillLibrary.Drill> filter(List<DJugendDrillLibrary.Drill> all, String area, String q) {
        List<DJugendDrillLibrary.Drill> out = new ArrayList<>();
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.GERMAN);
        for (DJugendDrillLibrary.Drill d : all) {
            if (!area.isEmpty() && !d.areas.contains(area)) continue;
            if (!needle.isEmpty() && !d.nameDe.toLowerCase(Locale.GERMAN).contains(needle)
                    && !d.aim.toLowerCase(Locale.GERMAN).contains(needle)
                    && !d.category.toLowerCase(Locale.GERMAN).contains(needle)
                    && !areaText(d).toLowerCase(Locale.GERMAN).contains(needle)) continue;
            out.add(d);
        }
        return out;
    }

    /** DE+EN area names for search and card descriptions; content text is unchanged. */
    static String areaText(DJugendDrillLibrary.Drill d) {
        StringBuilder s = new StringBuilder();
        for (String id : d.areas) {
            if (s.length() > 0) s.append(", ");
            s.append(DJugendUi.areaLabelBilingual(id));
        }
        return s.toString();
    }

    static String drillDescription(DJugendDrillLibrary.Drill d) {
        return "Drill " + d.nameDe + " \u00F6ffnen"
                + (d.aim.isEmpty() ? "" : ". Ziel: " + d.aim)
                + (d.areas.isEmpty() ? "" : ". Bereich: " + areaText(d))
                + ". " + (d.estMinutes > 0 ? d.estMinutes + " Minuten" : "Dauer offen")
                + (d.playersMax > 0
                        ? ". H\u00F6chstens " + d.playersMax + " pro Feld (Trequo-Ziel, keine Regel)"
                        : "")
                + (d.sourceReleased ? ". Planbar"
                        : ". Gesperrt \u2014 nicht im Plan \u00B7 Blocked, not planned");
    }

    void render() {
        if (!openDrill.isEmpty()) {
            for (DJugendDrillLibrary.Drill d : data.library()) {
                if (d.id.equals(openDrill)) {
                    renderDetail(d);
                    return;
                }
            }
            openDrill = "";
        }
        renderList();
    }

    private void renderList() {
        a.body.addView(DJugendUi.kicker(a, "Bereich \u00B7 Area"));
        List<String> labels = new ArrayList<>();
        labels.add("Alle \u00B7 All");
        for (String id : DJugendDevelopment.AREAS) labels.add(DJugendUi.areaLabelBilingual(id));
        int chosen = areaFilter.isEmpty() ? 0 : DJugendDevelopment.AREAS.indexOf(areaFilter) + 1;
        a.body.addView(DJugendUi.rail(a, labels, chosen, i -> {
            areaFilter = i == 0 ? "" : DJugendDevelopment.AREAS.get(i - 1);
            redraw.run();
        }));
        EditText search = new EditText(a);
        search.setHint("Ziel, Name oder Bereich suchen \u00B7 Search aim, name or area");
        search.setMinHeight(PremiumUi.dp(a, 48));
        search.setContentDescription(search.getContext().getString(R.string.cd_search_drills));
        search.setSingleLine();
        search.setText(query);
        search.setTextColor(TrequoWorld.DJUGEND.fg);
        search.setHintTextColor(MockUi.alpha(TrequoWorld.DJUGEND.fg, 0.5f));
        search.setBackground(MockUi.stroke(PremiumUi.WHITE_08, TrequoWorld.DJUGEND.controlRim(), 16, a));
        search.setPadding(PremiumUi.dp(a, 14), PremiumUi.dp(a, 12), PremiumUi.dp(a, 14), PremiumUi.dp(a, 12));
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, actionId, ev) -> {
            query = v.getText().toString();
            redraw.run();
            return true;
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = PremiumUi.dp(a, 10);
        a.body.addView(search, slp);

        List<DJugendDrillLibrary.Drill> shown = filter(data.library(), areaFilter, query);
        int plannable = 0;
        for (DJugendDrillLibrary.Drill d : data.library()) if (d.plannable()) plannable++;
        int blocked = data.library().size() - plannable;
        TextView count = DJugendUi.body(a, shown.size() + " von " + data.library().size() + " Drills"
                + " \u00B7 " + plannable + " planbar \u00B7 " + blocked + " gesperrt (nicht im Plan)"
                + (areaFilter.isEmpty() ? "" : " \u00B7 " + DJugendUi.areaLabelBilingual(areaFilter))
                + (query.trim().isEmpty() ? "" : " \u00B7 \u201C" + query.trim() + "\u201D"));
        count.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        a.body.addView(count);
        if (!query.trim().isEmpty() || !areaFilter.isEmpty()) {
            a.body.addView(DJugendUi.rail(a, java.util.Collections.singletonList("Filter zur\u00FCcksetzen \u00B7 Reset filters"), -1, i -> {
                areaFilter = ""; query = ""; redraw.run();
            }));
        }
        if (shown.isEmpty()) {
            a.body.addView(DJugendUi.emptyState(a, "cones", "Drills \u00B7 Keine Treffer",
                    "Nichts gefunden.",
                    "Kein Drill passt zu Bereich und Suche. Setze die Filter zur\u00FCck, dann stehen wieder alle Drills hier. \u00B7 No drill matches; reset the filters to see all drills again.",
                    "Filter zur\u00FCcksetzen", () -> { areaFilter = ""; query = ""; redraw.run(); }));
            return;
        }
        TrequoWorld w = TrequoWorld.DJUGEND;
        if (!shown.isEmpty()) {
            final DJugendDrillLibrary.Drill f = shown.get(0);
            android.widget.FrameLayout hero = new android.widget.FrameLayout(a);
            hero.addView(MockUi.photo(a, "cones", w).radius(24).grade(0.25f, PremiumUi.GROUND_20).scrim(new int[]{PremiumUi.TRANSPARENT, PremiumUi.PAGE_GROUND_80}, new float[]{0.3f, 1f}),
                    new android.widget.FrameLayout.LayoutParams(-1, -1));
            LinearLayout tx = MockUi.col(a);
            tx.setPadding(PremiumUi.dp(a, 18), PremiumUi.dp(a, 18), PremiumUi.dp(a, 18), PremiumUi.dp(a, 18));
            // First filtered result only; never claim a weekly pick that was not made.
            tx.addView(MockUi.chip(a, "Erster Treffer \u00B7 First match", true, w), new LinearLayout.LayoutParams(-2, -2));
            tx.addView(MockUi.spacer(a, 10));
            tx.addView(DJugendUi.heading(MockUi.disp(a, f.nameDe, 30f, w.fg)));
            if (!f.aim.isEmpty()) {
                TextView aim = MockUi.sans(a, "Ziel: " + f.aim, 14f, MockUi.alpha(w.fg, 0.9f), false);
                // Longest aim is 93 chars: wrap whole, hero grows (below).
                aim.setEllipsize(null);
                aim.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
                tx.addView(aim);
            }
            tx.addView(MockUi.spacer(a, 4));
            tx.addView(MockUi.mono(a, (f.estMinutes > 0 ? f.estMinutes + " MIN" : "DAUER OFFEN")
                    + (f.areas.isEmpty() ? "" : " \u00B7 " + areaText(f).toUpperCase(Locale.GERMAN)), 10f, MockUi.alpha(w.fg, 0.8f)));
            hero.addView(tx, new android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
            hero.setClickable(true);
            TrequoA11y.buttonRole(hero);
            hero.setFocusable(true);
            MockUi.press(hero);
            MockUi.lift(hero, w.accent, 12);
            hero.setContentDescription(drillDescription(f));
            DJugendUi.enter(hero, 2);
            hero.setOnClickListener(v -> { openDrill = f.id; redraw.run(); });
            hero.setMinimumHeight(PremiumUi.dp(a, 200));
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
            hl.topMargin = PremiumUi.dp(a, 12);
            a.body.addView(hero, hl);
        }
        LinearLayout rowL = null;
        for (int i = 1; i < shown.size(); i++) {
            final DJugendDrillLibrary.Drill d = shown.get(i);
            if ((i - 1) % 2 == 0) {
                rowL = MockUi.row(a);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.topMargin = PremiumUi.dp(a, 10);
                a.body.addView(rowL, rl);
            }
            LinearLayout cell = MockUi.col(a);
            cell.setPadding(PremiumUi.dp(a, 10), PremiumUi.dp(a, 10), PremiumUi.dp(a, 10), PremiumUi.dp(a, 12));
            cell.setBackground(MockUi.stroke(w.glass(), w.controlRim(), 20, a));
            cell.addView(new DJugendDiagramView(a, d.setup, d.nameDe + " " + d.explanation).compact(), new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 104)));
            cell.addView(MockUi.spacer(a, 8));
            TextView cardName = MockUi.disp(a, d.nameDe, 18f, w.fg);
            // Half-width cell, names to 54 chars: wrap whole, cell grows.
            cardName.setEllipsize(null);
            cell.addView(cardName);
            if (!d.aim.isEmpty()) {
                TextView aim = MockUi.sans(a, "Ziel: " + d.aim, 12.5f, MockUi.alpha(w.fg, 0.78f), false);
                aim.setEllipsize(null);
                aim.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
                cell.addView(aim);
            }
            if (!d.areas.isEmpty()) {
                TextView area = MockUi.mono(a, areaText(d).toUpperCase(Locale.GERMAN), 9f, w.accent);
                area.setEllipsize(null);
                area.setPadding(0, PremiumUi.dp(a, 6), 0, 0);
                cell.addView(area);
            }
            cell.addView(MockUi.spacer(a, 6));
            // Stacked, not side by side: minutes + "nicht im Plan" chips
            // overflow a half-width cell at 320dp and clip the second chip.
            LinearLayout tags = MockUi.col(a);
            tags.addView(MockUi.chip(a, d.estMinutes > 0 ? d.estMinutes + " min" : "offen", false, w), new LinearLayout.LayoutParams(-2, -2));
            if (!d.sourceReleased) {
                TextView np = MockUi.chip(a, "nicht im Plan", false, w);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
                nlp.topMargin = PremiumUi.dp(a, 4);
                tags.addView(np, nlp);
            }
            cell.addView(tags);
            cell.setClickable(true);
            TrequoA11y.buttonRole(cell);
            cell.setFocusable(true);
            cell.setMinimumHeight(PremiumUi.dp(a, 48));
            MockUi.press(cell);
            MockUi.lift(cell, w.accent, 6);
            cell.setContentDescription(drillDescription(d));
            DJugendUi.enter(cell, Math.min(i, 6));
            cell.setOnClickListener(v -> { openDrill = d.id; redraw.run(); });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -1, 1f);
            if ((i - 1) % 2 == 0) cl.rightMargin = PremiumUi.dp(a, 5); else cl.leftMargin = PremiumUi.dp(a, 5);
            rowL.addView(cell, cl);
        }
    }

    private void renderDetail(final DJugendDrillLibrary.Drill d) {
        a.body.addView(a.button("← Alle Drills", () -> {
            openDrill = "";
            redraw.run();
        }));
        a.body.addView(DJugendUi.title(a, d.nameDe));
        if (!d.sourceReleased) {
            // Blocked stays blocked (wire-all W3): visible + TalkBack, never plannable.
            TextView blockedBanner = DJugendUi.body(a,
                    "Gesperrt \u2014 nicht im Plan. Quelle nicht freigegeben; der Planer"
                    + " und der Tausch w\u00E4hlen diesen Drill nie."
                    + " \u00B7 Blocked \u2014 not planned; source not released.");
            blockedBanner.setFocusable(true);
            blockedBanner.setContentDescription(blockedBanner.getText());
            a.body.addView(blockedBanner);
        }
        // Opt-in English: the icon and sheet appear only in the drill detail, and show nothing until tapped.
        StringBuilder pointsDe = new StringBuilder();
        for (String p : d.coachingPoints) {
            if (pointsDe.length() > 0) pointsDe.append('\n');
            pointsDe.append("\u2022 ").append(p);
        }
        LessonLanguageControl language = DJugendLanguage.forDrill(a, d.id, d.nameDe, d.explanation, d.setup, pointsDe.toString());
        if (language != null) {
            a.body.addView(language.iconView());
            a.body.addView(language.sheetView());
        }
        LinearLayout tags = CreateStudiosUi.row(a);
        tags.addView(DJugendUi.tag(a, d.estMinutes > 0 ? d.estMinutes + " min" : "Dauer offen", TrequoTheme.TEXT_MUTED));
        for (String ar : d.areas) tags.addView(DJugendUi.tag(a, DJugendUi.areaLabel(ar), TrequoTheme.accent()));
        a.body.addView(tags);
        a.body.addView(DJugendUi.body(a, language == null
                ? "Sprache \u00B7 Language: Deutsch. Keine englische Fassung hinterlegt."
                : "Sprache \u00B7 Language: Deutsch ist die Hauptfassung; Englisch steht oben bereit, wenn hinterlegt."));
        if (!d.aim.isEmpty()) {
            a.body.addView(DJugendUi.enter(DJugendUi.card(a, true,
                    DJugendUi.kicker(a, "Ziel \u00B7 Aim"), DJugendUi.body(a, d.aim)), 1));
        }
        a.body.addView(new DJugendDiagramView(a, d.setup, d.nameDe + " " + d.explanation));
        a.body.addView(DJugendUi.kicker(a, "Auf dem Platz \u00B7 Pitch facts"));
        a.body.addView(DJugendUi.body(a, "Kategorie: " + (d.category.isEmpty() ? "offen" : d.category)
                + " · Phase: " + DJugendSessionEngine.phase(d)
                + " · Kinder: " + (d.playersMin > 0 ? "mindestens " + d.playersMin : "Mindestzahl nicht angegeben")
                + (d.playersIdeal > 0 ? ", ideal " + d.playersIdeal : "")
                + (d.playersMax > 0 ? ", höchstens " + d.playersMax + " pro Feld (Trequo-Ziel, keine Regel)" : "")
                + " · Ball Größe 4 leicht (350 g)"));
        if (!d.safety.isEmpty()) {
            a.body.addView(DJugendUi.kicker(a, "Sicherheit \u00B7 Safety"));
            a.body.addView(DJugendUi.body(a, d.safety));
        }
        if (!d.rest.isEmpty()) {
            a.body.addView(DJugendUi.kicker(a, "Belastung & Pausen \u00B7 Rest"));
            a.body.addView(DJugendUi.body(a, d.rest));
        }
        a.body.addView(DJugendUi.body(a, "Skizze: Positionen sind illustrativ, Aufbau-Text gilt."));
        a.body.addView(DJugendUi.kicker(a, "So geht es \u00B7 How it works"));
        a.body.addView(DJugendUi.body(a, d.explanation));
        if (!d.setup.isEmpty()) {
            a.body.addView(DJugendUi.kicker(a, "Aufbau \u00B7 Setup"));
            a.body.addView(DJugendUi.body(a, d.setup));
        }
        a.body.addView(DJugendUi.kicker(a, "Coaching-Punkte \u00B7 Coaching points"));
        int pointNo = 1;
        for (String p : d.coachingPoints) a.body.addView(DJugendUi.body(a, (pointNo++) + ". " + p));
        a.body.addView(DJugendUi.kicker(a, "Typische Fehler \u00B7 Common mistakes"));
        if (d.commonMistakes.isEmpty()) a.body.addView(DJugendUi.body(a, "Noch nicht in den Quellen."));
        for (String p : d.commonMistakes) a.body.addView(DJugendUi.body(a, "• " + p));
        a.body.addView(DJugendUi.kicker(a, "Steigerungen \u00B7 Progressions"));
        if (d.progressions.isEmpty()) a.body.addView(DJugendUi.body(a, "Noch nicht in den Quellen."));
        for (String p : d.progressions) a.body.addView(DJugendUi.body(a, "• " + p));
        if (!d.sourceNote.isEmpty()) {
            a.body.addView(DJugendUi.kicker(a, "Quelle \u00B7 Source"));
            a.body.addView(DJugendUi.body(a, d.sourceNote));
        }
        if (DJugendDrillLibrary.VIDEO_OFFICIAL.equals(d.videoKind)) {
            a.body.addView(a.button("Offizielles Video öffnen", () ->
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(d.videoUrl)))));
        } else {
            a.body.addView(DJugendUi.body(a, "Kein Video hinterlegt."));
        }
    }
}
