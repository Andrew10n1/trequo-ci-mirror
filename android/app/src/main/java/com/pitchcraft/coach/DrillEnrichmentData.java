package com.pitchcraft.coach;

/* Drill enrichment reader (Nov 26 2026, Instinct). IMPLEMENTED, NOT COMPILED OR RUN.
   Contract (content worker I, relayed): root {"schemaVersion": 1, "drills": {"<drillId>": {"<field>": {"value": ..., "provenance": {...}}}}}.
   String fields: area, equipment, organization, rules, scoring, transfer. String-array fields: progressions,
   regressions, variations, commonMistakes, coachingDemands (items prefixed Tactical:/Technical:/Physical:, shown as written).
   provenance.basis is mandatory: "book" (source, locator, authored=false: page read), "registry" (source, locator, claimId,
   independentlyVerified=false: indirect, unverified), or "authored" (authored=true: Trequo-written, not source-backed).
   A field with a missing or unknown basis is NOT shown: no provenance, no display. Missing fields show nothing.
   No entry-wide source heading; each field carries its own line. Loading: ensureLoaded(Context) reads assets/drill-enrichment.json once. */

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DrillEnrichmentData {
    static final String[] FIELD_ORDER = {"area", "equipment", "organization", "rules", "scoring",
            "progressions", "regressions", "variations", "commonMistakes", "coachingDemands", "transfer"};
    static final String[] FIELD_LABELS = {"Area", "Equipment", "Organization", "Rules", "Scoring",
            "Progressions", "Regressions", "Variations", "Common mistakes", "Coaching demands", "Match transfer"};

    static final class Field {
        final String text;          // single string value or null
        final List<String> items;   // list value, possibly empty
        final String basis;         // "book", "registry" or "authored"
        final String source;        // citation or null
        final String locator;       // page/section or null

        Field(String text, List<String> items, String basis, String source, String locator) {
            this.text = text;
            this.items = Collections.unmodifiableList(items);
            this.basis = basis;
            this.source = source;
            this.locator = locator;
        }

        /* the per-field provenance line shown under the field */
        String provenanceLine() {
            if ("book".equals(basis)) return "Source (page read): " + (source == null ? "" : source) + (locator == null ? "" : ", " + locator);
            if ("registry".equals(basis)) return "Indirect source, not independently verified: " + (source == null ? "" : source) + (locator == null ? "" : ", " + locator);
            return "Written by Trequo, not source-backed";
        }

        /** What a learner may see: a book citation only. Review status ("not source-backed", "indirect") is internal and returns empty. */
        String displayLine() {
            return "book".equals(basis) ? provenanceLine() : "";
        }

        boolean isEmpty() {
            return (text == null || text.isEmpty()) && items.isEmpty();
        }
    }

    private static final Map<String, Map<String, Field>> DRILLS = new LinkedHashMap<>();

    /* Fields of one drill in FIELD_ORDER, empty fields dropped. Never null. */
    static synchronized Map<String, Field> get(String drillId) {
        Map<String, Field> m = DRILLS.get(drillId);
        return m == null ? Collections.<String, Field>emptyMap() : m;
    }

    static synchronized boolean has(String drillId) {
        return !get(drillId).isEmpty();
    }

    private static boolean assetsTried;

    /* Reads the asset once per process. The integrator copies content/drill-enrichment.json
       into assets under this name (ASSET_NAME) or changes the constant. A missing or unreadable asset leaves the
       library showing only source drill data, with no error. */
    static final String ASSET_NAME = "drill-enrichment.json";

    static synchronized void ensureLoaded(android.content.Context context) {
        if (context == null || assetsTried) return;
        assetsTried = true;
        try (java.io.InputStream in = context.getAssets().open(ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            load(new JSONObject(out.toString("UTF-8")));
        } catch (Exception ignored) {
            // no asset yet, or invalid JSON: nothing is shown
        }
    }

    static synchronized void load(JSONObject file) {
        if (file == null || file.optInt("schemaVersion", 0) != 1) return;
        JSONObject root = file.optJSONObject("drills");
        if (root == null) return;
        Iterator<String> ids = root.keys();
        while (ids.hasNext()) {
            String id = ids.next();
            JSONObject d = root.optJSONObject(id);
            if (d == null) continue;
            Map<String, Field> fields = new LinkedHashMap<>();
            for (String name : FIELD_ORDER) {
                Field f = parse(d.opt(name));
                if (f != null && !f.isEmpty()) fields.put(name, f);
            }
            if (fields.isEmpty()) DRILLS.remove(id); else DRILLS.put(id, fields);
        }
    }

    private static Field parse(Object v) {
        if (!(v instanceof JSONObject)) return null;
        JSONObject o = (JSONObject) v;
        JSONObject p = o.optJSONObject("provenance");
        if (p == null) return null;
        String basis = p.optString("basis", "");
        boolean authored = p.optBoolean("authored", false);
        if ("book".equals(basis) || "registry".equals(basis)) {
            if (authored) return null; // contradictory provenance: do not show
        } else if ("authored".equals(basis)) {
            if (!authored) return null;
        } else {
            return null;
        }
        String source = clean(p.optString("source", null));
        String locator = clean(p.optString("locator", null));
        if (!"authored".equals(basis) && (source == null || locator == null)) return null; // sourced basis needs source and locator
        if ("registry".equals(basis) && clean(p.optString("claimId", null)) == null) return null; // registry needs its claim id
        Object val = o.opt("value");
        String text = null;
        List<String> items = new ArrayList<>();
        if (val instanceof String) text = (String) val;
        else if (val instanceof JSONArray) items = strings((JSONArray) val);
        else return null;
        return new Field(text, items, basis, source, locator);
    }

    private static String clean(String s) {
        return s == null || s.isEmpty() || "null".equals(s) ? null : s;
    }

    private static List<String> strings(JSONArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            String s = a.optString(i, "");
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
