package com.pitchcraft.coach.upgrade;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Coach K challenge generator: tied to the user's actual weak themes,
 *  challenges ≤8 words (Coach K is terse), scaffold fades as mastery grows.
 *  No tracked data -> honest "starter" label, never fake personalisation. */
public final class CoachKChallenge {
    private CoachKChallenge() {}

    public enum Theme {
        PRESSING_TRIGGERS("Name your pressing trigger first", "Trigger = bad touch or back pass",
                "e.g. press when their full-back receives facing own goal"),
        REST_DEFENCE("Count your rest defence aloud", "Who stays if you lose it?",
                "e.g. 2 centre-backs + pivot behind the ball"),
        HALF_SPACES("Find the free half-space man", "Between full-back and centre-back",
                "e.g. your 10 drifting left of their pivot"),
        BUILD_UP("Beat first line, then breathe", "One pass through, then secure it",
                "e.g. bounce pass off the pivot, third man free"),
        SET_PIECES("Attack near post or edge?", "Pick one zone, commit runners",
                "e.g. inswinger, near-post flick, edge for seconds"),
        TRANSITIONS("Five seconds: counter or recover?", "Decide before you lose it",
                "e.g. nearest two counter-press, rest sprint back"),
        WIDTH("Stretch them before you switch", "Width first, switch second",
                "e.g. winger on touchline until ball crosses halfway"),
        COMPACTNESS("Shrink pitch when defending", "Ten metres between lines",
                "e.g. back line up, midfield drops, no gaps");
        final String challenge, hint, example;
        Theme(String c, String h, String e) { challenge = c; hint = h; example = e; }
    }

    public enum Scaffold { FULL, PARTIAL, NONE }

    /** weakness 0..1 (1 = weakest), recentScore 0..1 on this theme. */
    public record WeakTheme(Theme theme, double weakness, int attempts, double recentScore) {
        public WeakTheme {
            if (weakness < 0 || weakness > 1 || recentScore < 0 || recentScore > 1 || attempts < 0)
                throw new IllegalArgumentException("weak theme");
        }
    }

    public record Challenge(Theme theme, String text, int wordCount, Scaffold scaffold,
                            String support, String honesty) {
        public Challenge {
            if (wordCount > 8) throw new IllegalArgumentException("Coach K: ≤8 words");
        }
    }

    static int words(String s) { return s.isBlank() ? 0 : s.trim().split("\\s+").length; }

    /** Scaffold fade: full help early/struggling -> hint only -> bare challenge. */
    public static Scaffold scaffoldFor(WeakTheme w) {
        if (w.attempts() < 3 || w.recentScore() < 0.4) return Scaffold.FULL;
        if (w.recentScore() < 0.7) return Scaffold.PARTIAL;
        return Scaffold.NONE;
    }

    /** Pick the weakest theme (seeded tie-break), avoid repeating lastTheme
     *  when a near-as-weak alternative exists. Empty input = starter set. */
    public static Challenge generate(List<WeakTheme> weak, Theme lastTheme, long seed) {
        if (weak == null || weak.isEmpty()) {
            Theme t = Theme.values()[new Random(seed).nextInt(Theme.values().length)];
            return build(t, Scaffold.FULL, "Starter challenge - no tracked themes yet");
        }
        Random rng = new Random(seed);
        List<WeakTheme> ranked = weak.stream()
                .sorted(Comparator.comparingDouble((WeakTheme w) -> w.weakness() + rng.nextDouble() * 0.02)
                        .reversed())
                .collect(java.util.stream.Collectors.toList());
        WeakTheme pick = ranked.get(0);
        if (pick.theme() == lastTheme && ranked.size() > 1
                && ranked.get(1).weakness() >= pick.weakness() - 0.15) {
            pick = ranked.get(1);
        }
        return build(pick.theme(), scaffoldFor(pick), "From your tracked weak themes");
    }

    private static Challenge build(Theme t, Scaffold scaffold, String honesty) {
        String support = switch (scaffold) {
            case FULL -> t.hint + " · " + t.example;
            case PARTIAL -> t.hint;
            case NONE -> "";
        };
        return new Challenge(t, t.challenge, words(t.challenge), scaffold, support, honesty);
    }
}
