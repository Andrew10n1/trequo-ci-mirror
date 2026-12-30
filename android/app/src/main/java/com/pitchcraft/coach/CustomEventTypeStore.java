package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * User-defined event types for the study log. The user is NOT limited to a fixed list: these
 * are the types they log with, and adding one is a single tap on the "+ New type" chip
 * (one short name, a colour picked from the palette, done — no form).
 *
 * <p>Storage follows the MatchClipStore pattern: one JSON string under one additive key
 * ({@value #KEY}) in the KeyValueStore, fail-soft parse, UUID ids, capped counts.
 * The four defaults are seeded only the first time the key is read (key never written) —
 * deleting every type on purpose stays deleted, and a corrupt stored value is left
 * untouched: reads return no types and writes refuse, instead of re-seeding the defaults
 * over the user's types (J11, the F6 wipe class).</p>
 *
 * <p>A type is a colour + a one-or-two-character symbol, so the chip row and the pitch
 * markers read visually: colour first, symbol second, name only as the short caption.</p>
 */
final class CustomEventTypeStore {
    static final String KEY = "study.eventTypes.v1";
    static final int MAX_TYPES = 40;
    static final int MAX_NAME = 24;

    /** Colours offered for a new custom type, in order. All are existing theme tokens. */
    static final int[] PALETTE = {
            TrequoTheme.WARNING, TrequoTheme.INFO, TrequoTheme.SUCCESS, TrequoTheme.TEAM_OPPONENT,
            TrequoTheme.TEAM_HOME, TrequoTheme.TEAM_THIRD, TrequoTheme.PASS, TrequoTheme.TEAM_NEUTRAL,
    };

    static final class EventType {
        String id = "";
        String name = "";
        int colour;
        String symbol = "";
        /** True for the four seeded defaults; false for types the user added. */
        boolean builtIn;

        EventType() {}
    }

    private final KeyValueStore store;

    CustomEventTypeStore(KeyValueStore store) {
        this.store = store;
    }

    /** All types, defaults first. Seeds the defaults on first read (key never written yet). */
    List<EventType> all() {
        String raw = store.get(KEY, "");
        if (raw == null || raw.trim().isEmpty()) {
            List<EventType> defaults = defaults();
            write(defaults);
            return defaults;
        }
        List<EventType> parsed = parse(raw);
        if (parsed == null) {
            // J11: corrupt written value — re-seed ONLY when the key was never written,
            // never over a written value that fails to parse. Return no types and leave
            // the blob untouched so a repaired value can still recover the user's types.
            return new ArrayList<>();
        }
        return parsed;
    }

    /**
     * True when the stored value was written but cannot be parsed. Writers refuse in
     * that case instead of writing back only what they know about (the F6 wipe class).
     */
    private boolean corrupt() {
        String raw = store.get(KEY, "");
        return raw != null && !raw.trim().isEmpty() && parse(raw) == null;
    }

    EventType byId(String id) {
        if (id == null) return null;
        for (EventType t : all()) {
            if (id.equals(t.id)) return t;
        }
        return null;
    }

    /** Adds a user type; colour cycles the palette, symbol is the name's first letter. Null on bad input or at the cap. */
    EventType add(String name) {
        return add(name, PALETTE[all().size() % PALETTE.length]);
    }

    /** Adds a user type with an explicit colour. Null on bad input or at the cap. */
    EventType add(String name, int colour) {
        String cleanName = cleanName(name);
        if (cleanName.isEmpty()) return null;
        if (corrupt()) return null; // J11: refuse rather than overwrite a corrupt value
        List<EventType> types = all();
        if (types.size() >= MAX_TYPES) return null;
        EventType t = new EventType();
        t.id = UUID.randomUUID().toString();
        t.name = cleanName;
        t.colour = colour;
        t.symbol = cleanName.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        t.builtIn = false;
        types.add(t);
        write(types);
        return t;
    }

    /** Renames / recolours a type. Returns false when the id is unknown or the name is empty. */
    boolean update(String id, String name, int colour, String symbol) {
        if (corrupt()) return false; // J11: refuse rather than overwrite a corrupt value
        List<EventType> types = all();
        for (EventType t : types) {
            if (id != null && id.equals(t.id)) {
                String cleanName = cleanName(name);
                if (cleanName.isEmpty()) return false;
                t.name = cleanName;
                t.colour = colour;
                t.symbol = cleanSymbol(symbol, cleanName);
                write(types);
                return true;
            }
        }
        return false;
    }

    void remove(String id) {
        if (id == null) return;
        if (corrupt()) return; // J11: refuse rather than overwrite a corrupt value
        List<EventType> types = all();
        for (int i = types.size() - 1; i >= 0; i--) {
            if (id.equals(types.get(i).id)) types.remove(i);
        }
        write(types);
    }

    /** Adds back any seeded default that is missing (e.g. after the user deleted one). */
    void restoreDefaults() {
        if (corrupt()) return; // J11: refuse rather than overwrite a corrupt value
        List<EventType> types = all();
        List<EventType> defaults = defaults();
        boolean changed = false;
        for (EventType d : defaults) {
            boolean present = false;
            for (EventType t : types) {
                if (d.name.equals(t.name)) { present = true; break; }
            }
            if (!present) {
                types.add(d);
                changed = true;
            }
        }
        if (changed) write(types);
    }

    /** The four seeded defaults: pressing trigger, rest defence, second ball, overload. */
    static List<EventType> defaults() {
        List<EventType> out = new ArrayList<>();
        out.add(type("pressing trigger", TrequoTheme.WARNING, "P", true));
        out.add(type("rest defence", TrequoTheme.INFO, "R", true));
        out.add(type("second ball", TrequoTheme.SUCCESS, "2", true));
        out.add(type("overload", TrequoTheme.TEAM_OPPONENT, "O", true));
        return out;
    }

    private static EventType type(String name, int colour, String symbol, boolean builtIn) {
        EventType t = new EventType();
        t.id = "default-" + name.replace(' ', '-');
        t.name = name;
        t.colour = colour;
        t.symbol = symbol;
        t.builtIn = builtIn;
        return t;
    }

    private void write(List<EventType> types) {
        try {
            JSONArray out = new JSONArray();
            for (EventType t : types) {
                JSONObject o = new JSONObject();
                o.put("id", t.id);
                o.put("name", t.name);
                o.put("colour", t.colour);
                o.put("symbol", t.symbol);
                o.put("builtIn", t.builtIn);
                out.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("types", out);
            store.put(KEY, root.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoStudyLog", "Event types not saved");
        }
    }

    /** Parses the stored JSON. Returns null when the value is corrupt (callers return no types and refuse to overwrite it); never null otherwise. */
    static List<EventType> parse(String raw) {
        List<EventType> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("types");
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                EventType t = new EventType();
                t.id = o.optString("id", "");
                t.name = cleanName(o.optString("name", ""));
                if (t.id.isEmpty() || t.name.isEmpty()) continue;
                t.colour = o.optInt("colour", TrequoTheme.WARNING);
                t.symbol = cleanSymbol(o.optString("symbol", ""), t.name);
                t.builtIn = o.optBoolean("builtIn", false);
                out.add(t);
            }
        } catch (Exception e) {
            return null;
        }
        return out;
    }

    private static String cleanName(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        return trimmed.length() > MAX_NAME ? trimmed.substring(0, MAX_NAME) : trimmed;
    }

    private static String cleanSymbol(String symbol, String name) {
        if (symbol != null && !symbol.trim().isEmpty()) {
            String s = symbol.trim();
            return s.length() > 2 ? s.substring(0, 2) : s;
        }
        return name.isEmpty() ? "" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }
}
