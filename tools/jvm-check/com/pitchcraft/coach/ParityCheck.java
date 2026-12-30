package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** JVM parity check (not shipped): Java engines vs fixtures generated from the web engines. */
public class ParityCheck {
    static int fails = 0, checks = 0;

    static void eq(String what, Object a, Object b) {
        checks++;
        if (!String.valueOf(a).equals(String.valueOf(b))) { fails++; System.out.println("MISMATCH " + what + "\n  java: " + a + "\n  web:  " + b); }
    }

    static class Mem implements KeyValueStore {
        Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
        public void put(String k, String v) { m.put(k, v); }
    }

    static String read(String p) throws Exception { return new String(Files.readAllBytes(Paths.get(p)), "UTF-8"); }

    static JSONObject counts(JSONObject o, String... keys) throws Exception {
        JSONObject r = new JSONObject();
        for (String k : keys) r.put(k, o.optInt(k));
        return r;
    }

    public static void main(String[] a) throws Exception {
        String assets = a[0];
        JSONObject fx = new JSONObject(read(a[1]));
        JSONArray scenarios = new JSONObject(read(assets + "/decision_scenarios.json")).optJSONArray("scenarios");
        JSONArray problems = new JSONObject(read(assets + "/match_review_templates.json")).optJSONArray("problems");
        Mem kv = new Mem();
        DecisionEngine de = new DecisionEngine(scenarios, kv);
        JSONArray cases = fx.optJSONArray("decision");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.optJSONObject(i);
            List<String> cues = new ArrayList<>();
            for (int j = 0; j < c.optJSONArray("cues").length(); j++) cues.add(c.optJSONArray("cues").optString(j));
            JSONObject fb = de.review(c.optString("s"), c.optString("o"), cues, c.optString("why"));
            String tag = c.optString("s") + "/" + c.optString("o") + "/" + cues.size() + "/" + c.optString("why").length();
            eq(tag + " verdict", fb.optString("verdict"), c.optString("verdict"));
            eq(tag + " cueReading", fb.optString("cueReading"), c.optString("cueReading"));
            eq(tag + " prompts", fb.optJSONArray("prompts"), c.optJSONArray("prompts"));
            eq(tag + " alts", fb.optJSONArray("alternatives").length(), c.optJSONArray("alts").length());
        }
        // short reasoning rejected, record + spacing
        try { de.review("press-trigger", "hold", new ArrayList<String>(), "meh"); eq("short reasoning throws", "no", "yes"); } catch (IllegalArgumentException e) { eq("short reasoning throws", "yes", "yes"); }
        List<String> keys = new ArrayList<>(); keys.add("back"); keys.add("dist"); keys.add("cover");
        JSONObject rec = de.record("press-trigger", "press-curve", keys, "Press but the cost is space behind.", 1000L);
        eq("box up", rec.optJSONObject("attempt").optInt("box"), 1);
        eq("not due", de.isDue("press-trigger", 1000L + 3600000L), false);
        eq("due later", de.isDue("press-trigger", 1000L + 2 * 86400000L), true);
        de.record("two-v-one", "wait", new ArrayList<String>(), "Wait but they recover quickly.", 1000L);
        eq("struggles", de.struggles(), "[two-v-one]");
        eq("queue hides strong-not-due", de.queue(2000L).contains("press-trigger"), false);
        eq("queue untried before struggle", de.queue(2000L).indexOf("build-vs-press") < de.queue(2000L).indexOf("two-v-one"), true);
        DecisionEngine again = new DecisionEngine(scenarios, kv);
        eq("persisted", again.triedCount(), 2);
        eq("corrupt store", new DecisionEngine(scenarios, new Mem() {{ m.put("decision.v1", "{broken"); }}).triedCount(), 0);

        JSONObject rv = fx.optJSONObject("review");
        Mem kv2 = new Mem();
        MatchReviewEngine me = new MatchReviewEngine(problems, kv2);
        JSONObject f = me.facts(rv.optJSONArray("androidEvents"));
        JSONObject wf = rv.optJSONObject("facts");
        String[] types = MatchReviewEngine.TYPES;
        eq("facts n", f.optInt("n"), wf.optInt("n"));
        eq("facts us", counts(f.optJSONObject("us"), types), counts(wf.optJSONObject("us"), types));
        eq("facts them", counts(f.optJSONObject("them"), types), counts(wf.optJSONObject("them"), types));
        for (String h : new String[]{"1", "2"}) eq("half " + h, counts(f.optJSONObject("half").optJSONObject(h), "us", "them"), counts(wf.optJSONObject("half").optJSONObject(h), "us", "them"));
        for (String t : new String[]{"us", "them"}) eq("zones " + t, counts(f.optJSONObject("zones").optJSONObject(t), "defensive", "middle", "attacking"), counts(wf.optJSONObject("zones").optJSONObject(t), "defensive", "middle", "attacking"));
        eq("enough", f.optBoolean("enough"), wf.optBoolean("enough"));
        eq("suggest", me.suggest(f), rv.optJSONArray("suggest").toString().replace("\"", "").replace(",", ", "));
        JSONObject in = rv.optJSONObject("input");
        in.put("facts", f);
        JSONObject chk = me.check(in);
        eq("check ok", chk.optBoolean("ok"), rv.optJSONObject("check").optBoolean("ok"));
        StringBuilder w = new StringBuilder();
        for (int i = 0; i < chk.optJSONArray("warnings").length(); i++) w.append(i > 0 ? "," : "").append(chk.optJSONArray("warnings").optJSONObject(i).optString("id"));
        StringBuilder ww = new StringBuilder();
        JSONArray wa = rv.optJSONObject("check").optJSONArray("warnings");
        for (int i = 0; i < wa.length(); i++) ww.append(i > 0 ? "," : "").append(wa.optString(i));
        eq("warning ids", w, ww);
        JSONObject blank = new JSONObject(in.toString()); blank.put("alternative", ""); blank.put("disprove", "");
        eq("blocking flags", me.check(blank).optJSONArray("flags").length(), rv.optJSONObject("check").optJSONArray("flagsBlank").length());
        JSONObject r = me.build(in, 1000L);
        JSONObject wb = rv.optJSONObject("build");
        eq("params", r.optJSONObject("params"), wb.optJSONObject("params"));
        for (int i = 0; i < 3; i++) eq("form " + i, r.optJSONObject("action").optJSONArray("steps").optJSONObject(i).optString("form"), wb.optJSONArray("forms").optString(i));
        eq("constraint", r.optJSONObject("action").optString("constraint"), wb.optString("constraint"));
        for (String k : new String[]{"principle", "testA", "testB", "against", "baseline"}) eq("linked " + k, r.optJSONObject("action").optJSONObject("linked").optString(k), wb.optJSONObject("linked").optString(k));
        eq("matched", r.optJSONObject("action").optJSONArray("matched").length(), wb.optJSONArray("matched").length());
        JSONObject p = new JSONObject(); p.put("touches", 1); p.put("secs", 8);
        JSONObject u = me.setParams(r.optString("id"), p);
        JSONObject ws = rv.optJSONObject("setParams");
        for (int i = 0; i < 3; i++) eq("setParams form " + i, u.optJSONObject("action").optJSONArray("steps").optJSONObject(i).optString("form"), ws.optJSONArray("forms").optString(i));
        eq("setParams constraint", u.optJSONObject("action").optString("constraint"), ws.optString("constraint"));
        JSONObject f2 = me.facts(rv.optJSONArray("followUpEvents"));
        JSONObject fu = me.followUp(r.optString("id"), f2, "ok", 2000L);
        eq("followUp", fu.optJSONObject("followUp").optString("comparison"), rv.optString("followUp"));
        eq("coach summary", MatchReviewEngine.coachSummary(fu).substring(0, 80), rv.optString("coach"));
        eq("persisted review", new MatchReviewEngine(problems, kv2).reviews().length(), 1);
        kv2.put("model.transitions", "Loss: nearest two swarm");
        eq("principles", me.principles("turnovers").size(), 1);
        try { me.build(blank, 3000L); eq("blocked build throws", "no", "yes"); } catch (IllegalArgumentException e) { eq("blocked build throws", "yes", "yes"); }
        System.out.println(checks + " checks, " + fails + " mismatches");
        System.exit(fails == 0 ? 0 : 1);
    }
}
