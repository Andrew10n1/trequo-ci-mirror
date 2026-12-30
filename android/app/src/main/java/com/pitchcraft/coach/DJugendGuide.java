package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The D-Jugend guide: development by age, motivation and group handling, tactics for 7 against 7
 * and 9 against 9, season plan and matchday guidance. Every item says where it comes from: a DFB
 * source (with its reference) or Trequo practice, which is not a source.
 *
 * <p>Pure logic, no Android imports. The content is djugend-guide.json.
 */
final class DJugendGuide {

    static final String SECTION_DEVELOPMENT = "entwicklung";
    static final String SECTION_MOTIVATION = "motivation";
    static final String SECTION_TACTICS = "taktik";
    static final String SECTION_SEASON = "saison";
    static final String SECTION_MATCHDAY = "spieltag";
    static final String SECTION_TRAINING = "training";
    static final List<String> SECTIONS = Collections.unmodifiableList(Arrays.asList(
            SECTION_DEVELOPMENT, SECTION_MOTIVATION, SECTION_TACTICS, SECTION_SEASON, SECTION_MATCHDAY,
            SECTION_TRAINING));

    /** Age tag for items that apply to every age. */
    static final String AGE_ALL = "alle";
    static final String BASIS_SOURCE = "quelle";
    static final String BASIS_PRACTICE = "praxis";

    private DJugendGuide() {
    }

    /** One guide item with its basis. */
    static final class Item {
        final String id;
        final String section;
        final String age;
        final String title;
        final String text;
        /** "quelle" or "praxis". */
        final String basisType;
        /** Source name for a quelle item, "" for practice. */
        final String basisRef;

        Item(String id, String section, String age, String title, String text,
             String basisType, String basisRef) {
            this.id = id;
            this.section = section;
            this.age = age;
            this.title = title;
            this.text = text;
            this.basisType = basisType;
            this.basisRef = basisRef;
        }

        boolean cited() {
            return BASIS_SOURCE.equals(basisType);
        }
    }

    /** All items of the guide, in file order. Items with an unreadable section are dropped. */
    static List<Item> load(JSONObject guide) {
        List<Item> out = new ArrayList<>();
        JSONObject sections = guide == null ? null : guide.optJSONObject("sections");
        if (sections == null) return out;
        for (String section : SECTIONS) {
            JSONArray arr = sections.optJSONArray(section);
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                JSONObject basis = o.optJSONObject("basis");
                String type = basis == null ? BASIS_PRACTICE : basis.optString("type", BASIS_PRACTICE);
                String ref = basis == null ? "" : basis.optString("ref", "");
                out.add(new Item(o.optString("id"), section, o.optString("age", AGE_ALL),
                        o.optString("title"), o.optString("text"), type, ref));
            }
        }
        return out;
    }

    static List<Item> section(List<Item> all, String section) {
        List<Item> out = new ArrayList<>();
        for (Item i : all) if (i.section.equals(section)) out.add(i);
        return out;
    }

    /**
     * Items for one age, such as "U 11": items tagged with that age, items tagged with a range
     * containing it (such as "U 10 bis U 11"), and items for every age.
     */
    static List<Item> forAge(List<Item> all, String age) {
        List<Item> out = new ArrayList<>();
        for (Item i : all) {
            if (AGE_ALL.equals(i.age) || i.age.contains(age)) out.add(i);
        }
        return out;
    }
}
