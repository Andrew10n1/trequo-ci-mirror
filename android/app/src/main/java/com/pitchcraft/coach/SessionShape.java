package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Two session shapes (state-of-the-art review, I-2; 6 Dec 2026).
 *
 * <p>A learner who is struggling needs the opposite of what a learner who is flying needs: a short
 * session that repeats one cue until it sticks, or a longer interleaved one that keeps mixing ideas
 * so each retrieval has to work for it. One fixed shape cannot serve both.
 *
 * <p>The shape comes from the rolling first-attempt accuracy of the last {@value #WINDOW} first
 * attempts (P0-1's metric). Below {@value #STRUGGLING_BELOW} it is {@code struggling}, above
 * {@value #STRONG_ABOVE} it is {@code strong}, otherwise {@code steady}. With fewer than
 * {@value #MIN_SAMPLES} attempts there is no evidence either way, so the shape stays {@code steady}
 * and the line says the sample is too small — an early wrong guess is not a diagnosis.
 */
final class SessionShape {

    static final String STRUGGLING = "struggling";
    static final String STEADY = "steady";
    static final String STRONG = "strong";

    static final int WINDOW = 10;
    static final int MIN_SAMPLES = 4;
    static final double STRUGGLING_BELOW = 0.40;
    static final double STRONG_ABOVE = 0.70;

    private SessionShape() {
    }

    /** Rolling accuracy over first attempts, or -1 when the sample is too small to report. */
    static double accuracy(JSONArray attempts) {
        int seen = 0, strong = 0;
        if (attempts != null) {
            for (int i = attempts.length() - 1; i >= 0 && seen < WINDOW; i--) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null || !a.optBoolean("first", false)) continue;
                String v = a.optString("verdict", "");
                if (!"strong".equals(v) && !"defensible".equals(v) && !"risky".equals(v) && !"weak".equals(v)) continue;
                seen++;
                if ("strong".equals(v)) strong++;
            }
        }
        return seen < MIN_SAMPLES ? -1 : (double) strong / seen;
    }

    /** The shape and its concrete plan: minutes, how many concepts, and whether to interleave. */
    static JSONObject plan(JSONArray attempts) {
        double acc = accuracy(attempts);
        String shape = acc < 0 ? STEADY : acc < STRUGGLING_BELOW ? STRUGGLING : acc > STRONG_ABOVE ? STRONG : STEADY;
        int minutes, concepts;
        boolean interleave;
        switch (shape) {
            case STRUGGLING: minutes = 10; concepts = 1; interleave = false; break;
            case STRONG: minutes = 25; concepts = 4; interleave = true; break;
            default: minutes = 15; concepts = 2; interleave = false; break;
        }
        JSONObject out = new JSONObject();
        try {
            out.put("shape", shape);
            out.put("accuracy", acc < 0 ? JSONObject.NULL : Math.round(acc * 100) / 100.0);
            out.put("minutes", minutes);
            out.put("concepts", concepts);
            out.put("interleave", interleave);
            out.put("line", line(shape, acc, minutes, concepts));
        } catch (Exception ignored) {
            // Primitives cannot fail to store; an unexpected JVM gets the empty plan.
        }
        return out;
    }

    /** What the learner reads, in plain words and their own numbers. */
    static String line(String shape, double accuracy, int minutes, int concepts) {
        if (accuracy < 0) {
            return "Too little first-attempt evidence yet, so this session is the steady shape: "
                    + minutes + " min, " + concepts + " concepts, no interleaving.";
        }
        int pct = (int) Math.round(accuracy * 100);
        if (STRUGGLING.equals(shape)) {
            return "Struggling shape (" + pct + "% strong first attempts): " + minutes + " min on one cue, "
                    + "repeated until it sticks. No new concepts this session.";
        }
        if (STRONG.equals(shape)) {
            return "Strong shape (" + pct + "% strong first attempts): " + minutes + " min, " + concepts
                    + " concepts interleaved, so each retrieval has to work.";
        }
        return "Steady shape (" + pct + "% strong first attempts): " + minutes + " min, " + concepts
                + " concepts, one at a time.";
    }
}
