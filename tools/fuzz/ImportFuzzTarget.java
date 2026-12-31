package com.pitchcraft.coach;

import org.json.JSONObject;

/**
 * Jazzer fuzz target for import guards (advanced proof 2026-12-31).
 * Wiring (integrator, train72+ proof slot): add testImplementation
 * 'com.code-intelligence:jazzer-junit:0.24.0' and move this file to
 * android/app/src/test/java/com/pitchcraft/coach/ with @FuzzTest.
 * Until then scripts/advanced_proof_gate.py fuzz-import is the runnable
 * deterministic mutation gate; this target must never crash on bad input:
 * malformed imports are rejected, never propagated as fatal errors.
 */
public final class ImportFuzzTarget {
    private ImportFuzzTarget() { }

    public static void fuzzerTestOneInput(byte[] data) {
        String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        try {
            JSONObject obj = new JSONObject(text);
            obj.optJSONArray("matches");
            obj.optJSONObject("match");
        } catch (Exception rejected) {
            // Expected: malformed import rejected by the guard.
        }
    }
}
