package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Loads the shipped D-Jugend assets for the engine tests. Read-only. */
final class DJugendTestData {
    static final String ASSETS = "src/main/assets/";

    private DJugendTestData() {
    }

    // C-20: guide/drills/library are single-sourced from content/djugend
    // and copied into the APK at build time; read the source copy here.
    private static String sourcePath(String name) {
        switch (name) {
            case "djugend_guide.json": return "../../content/djugend/djugend-guide.json";
            case "djugend_drills_de.json": return "../../content/djugend/djugend-drills-de.json";
            case "djugend_drill_library.json": return "../../content/djugend/djugend-drill-library.json";
            default: return ASSETS + name;
        }
    }

    static JSONObject json(String name) {
        try {
            return new JSONObject(new String(Files.readAllBytes(Paths.get(sourcePath(name))),
                    StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("cannot read " + name, e);
        }
    }

    static JSONObject player(String alias) throws JSONException {
        return new JSONObject().put("alias", alias).put("ageBand", "u12")
                .put("goals", new JSONArray()).put("checkins", new JSONArray());
    }

    /** One observation entry for a player file. */
    static JSONObject obs(String at, String area, String state) throws JSONException {
        return new JSONObject().put("at", at).put("area", area).put("item", "x").put("state", state);
    }
}
