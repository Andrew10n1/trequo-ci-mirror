package com.pitchcraft.coach;

import android.view.View;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Guide tab: six sections of coaching guidance, each item with its basis, tactics split by 7 and 9 gegen 9. */
final class DJugendGuideView {
    static String section = DJugendGuide.SECTION_TRAINING;
    static String format = "";

    private final MainActivity a;
    private final DJugendData data;
    private final Runnable redraw;
    private final Set<String> open = new HashSet<>();

    DJugendGuideView(MainActivity a, DJugendData data, Runnable redraw) {
        this.a = a;
        this.data = data;
        this.redraw = redraw;
    }

    static String sectionLabel(String id) {
        switch (id) {
            case DJugendGuide.SECTION_DEVELOPMENT: return "Entwicklung";
            case DJugendGuide.SECTION_MOTIVATION: return "Motivation";
            case DJugendGuide.SECTION_TACTICS: return "Taktik";
            case DJugendGuide.SECTION_SEASON: return "Saison";
            case DJugendGuide.SECTION_MATCHDAY: return "Spieltag";
            default: return "Training";
        }
    }

    /** Items for a section; in tactics the format ("7 gegen 7", "9 gegen 9" or "") narrows by title or age. */
    static List<DJugendGuide.Item> items(List<DJugendGuide.Item> all, String section, String format) {
        List<DJugendGuide.Item> out = new ArrayList<>();
        for (DJugendGuide.Item i : DJugendGuide.section(all, section)) {
            if (DJugendGuide.SECTION_TACTICS.equals(section) && !format.isEmpty()) {
                boolean mine = i.title.startsWith(format) || i.title.contains(format);
                boolean sevenOnly = i.id.startsWith("t-7-") || i.title.startsWith("7 gegen 7");
                boolean nineOnly = i.id.startsWith("t-9-") || i.title.startsWith("9 gegen 9");
                boolean generic = !sevenOnly && !nineOnly;
                if (!(mine || generic || (format.startsWith("7") && sevenOnly) || (format.startsWith("9") && nineOnly))) continue;
            }
            out.add(i);
        }
        return out;
    }

    void render() {
        List<String> labels = new ArrayList<>();
        for (String s : DJugendGuide.SECTIONS) labels.add(sectionLabel(s));
        a.body.addView(DJugendUi.kicker(a, "Leitfaden · " + data.guide().size() + " Punkte"));
        a.body.addView(DJugendUi.rail(a, labels, DJugendGuide.SECTIONS.indexOf(section), i -> {
            section = DJugendGuide.SECTIONS.get(i);
            redraw.run();
        }));
        if (DJugendGuide.SECTION_TACTICS.equals(section)) {
            List<String> f = new ArrayList<>();
            f.add("Alle");
            f.add("7 gegen 7");
            f.add("9 gegen 9");
            a.body.addView(DJugendUi.rail(a, f, format.isEmpty() ? 0 : f.indexOf(format), i -> {
                format = i == 0 ? "" : f.get(i);
                redraw.run();
            }));
        }
        for (DJugendGuide.Item it : items(data.guide(), section, format)) {
            View text = DJugendUi.body(a, it.text);
            View basis = DJugendUi.body(a, (it.cited() ? "Quelle: " : "Trequo-Praxis, ") + it.basisRef);
            View age = DJugendUi.body(a, "Alter: " + it.age);
            a.body.addView(CreateStudiosUi.drawer(a, open, "dj-guide-" + it.id, it.title, it.age, false,
                    text, age, basis));
        }
    }
}
