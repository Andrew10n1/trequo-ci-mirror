package com.pitchcraft.coach;

/*JSON boundary for SmartScenarioEngine (2026-11-29). Reads only authored board
   templates from CurriculumRepository and the board's own snapshot; validates
   type, range and size at the boundary and invents nothing when a field is absent. */

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class SmartScenarioData {

    private static final int MAX_TEMPLATES = 12;
    private static final int MAX_PHASES = 8;
    private static final int MAX_MARKERS = 30;
    private static final int MAX_ARROWS = 40;

    static List<SmartScenarioEngine.Template> templates(JSONObject boardTemplates) {
        List<SmartScenarioEngine.Template> out = new ArrayList<>();
        if (boardTemplates == null) return out;
        java.util.Iterator<String> names = boardTemplates.keys();
        while (names.hasNext() && out.size() < MAX_TEMPLATES) {
            String name = names.next();
            JSONArray phases = boardTemplates.optJSONArray(name);
            if (name == null || phases == null) continue;
            List<SmartScenarioEngine.Phase> built = new ArrayList<>();
            for (int i = 0; i < phases.length() && i < MAX_PHASES; i++) {
                SmartScenarioEngine.Phase p = templatePhase(phases.optJSONObject(i), i);
                if (p != null) built.add(p);
            }
            if (!built.isEmpty()) out.add(new SmartScenarioEngine.Template(name, built));
        }
        return out;
    }

    private static SmartScenarioEngine.Phase templatePhase(JSONObject j, int index) {
        if (j == null) return null;
        String name = j.optString("name", "Phase " + (index + 1));
        if (name.length() > 40) name = name.substring(0, 40);
        return new SmartScenarioEngine.Phase(name,
                markers(j.optJSONArray("us"), false),
                markers(j.optJSONArray("them"), false),
                arrows(j.optJSONArray("arrows")),
                count(j.optJSONArray("cones")));
    }

    /* A board snapshot keeps both teams in one "objects" array with a "team" field. */
    static SmartScenarioEngine.Phase boardPhase(JSONObject phase, int index) {
        if (phase == null) return null;
        String name = phase.optString("name", "Phase " + (index + 1));
        if (name.length() > 40) name = name.substring(0, 40);
        JSONArray objects = phase.optJSONArray("objects");
        List<SmartScenarioEngine.Marker> us = new ArrayList<>();
        List<SmartScenarioEngine.Marker> them = new ArrayList<>();
        int cones = 0;
        if (objects != null) {
            for (int i = 0; i < objects.length() && i < MAX_MARKERS * 2; i++) {
                JSONObject o = objects.optJSONObject(i);
                if (o == null) continue;
                String type = o.optString("type", "");
                if ("cone".equals(type)) { cones++; continue; }
                if (!"player".equals(type)) continue;
                SmartScenarioEngine.Marker m = marker(o.optDouble("x", -1), o.optDouble("y", -1),
                        number(o.optString("label", ""), i + 1));
                if (m == null) continue;
                if ("them".equals(o.optString("team", ""))) them.add(m); else us.add(m);
            }
        }
        return new SmartScenarioEngine.Phase(name, trim(us), trim(them), arrows(phase.optJSONArray("arrows")), cones);
    }

    /* Picks the authored phase at the same position as the coach's active phase,
       clamped to the template's length; never fabricates a missing phase. */
    static SmartScenarioEngine.Phase authoredPhase(SmartScenarioEngine.Template template, int index) {
        if (template == null || template.phases.isEmpty()) return null;
        int i = Math.max(0, Math.min(index, template.phases.size() - 1));
        return template.phases.get(i);
    }

    private static List<SmartScenarioEngine.Marker> markers(JSONArray a, boolean legacy) {
        List<SmartScenarioEngine.Marker> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length() && i < MAX_MARKERS; i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            SmartScenarioEngine.Marker m = marker(o.optDouble("x", -1), o.optDouble("y", -1),
                    o.optInt("num", i + 1));
            if (m != null) out.add(m);
        }
        return out;
    }

    private static SmartScenarioEngine.Marker marker(double x, double y, int number) {
        // Template coordinates are authored on a 0-100 by 0-64 schematic grid.
        if (x < 0 || x > 100 || y < 0 || y > 64) return null;
        return new SmartScenarioEngine.Marker(x, y, number);
    }

    private static int number(String label, int fallback) {
        try {
            if (label == null || label.trim().isEmpty()) return fallback;
            return Integer.parseInt(label.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static List<SmartScenarioEngine.Arrow> arrows(JSONArray a) {
        List<SmartScenarioEngine.Arrow> out = new ArrayList<>();
        if (a == null) return out;
        for (int i = 0; i < a.length() && i < MAX_ARROWS; i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            JSONArray from = o.optJSONArray("from"), to = o.optJSONArray("to");
            if (from == null || to == null || from.length() < 2 || to.length() < 2) continue;
            double x1 = from.optDouble(0, -1), y1 = from.optDouble(1, -1);
            double x2 = to.optDouble(0, -1), y2 = to.optDouble(1, -1);
            if (x1 < 0 || x1 > 100 || x2 < 0 || x2 > 100 || y1 < 0 || y1 > 64 || y2 < 0 || y2 > 64) continue;
            String type = o.optString("type", "");
            if (type.isEmpty() || type.length() > 20) continue;
            out.add(new SmartScenarioEngine.Arrow(type, x1, y1, x2, y2));
        }
        return out;
    }

    private static int count(JSONArray a) { return a == null ? 0 : Math.min(a.length(), MAX_MARKERS); }

    private static <T> List<T> trim(List<T> list) {
        return list.size() > MAX_MARKERS ? new ArrayList<>(list.subList(0, MAX_MARKERS)) : list;
    }

    private SmartScenarioData() {}
}
