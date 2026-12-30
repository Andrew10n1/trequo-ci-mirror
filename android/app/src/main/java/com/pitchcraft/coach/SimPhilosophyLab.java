package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Philosophy lab (owner direction 27 Dec 2026): "Simulation should allow me to
 * test my ideas, decisions, game tactics, philosophy building and get feedback."
 *
 * <p>The coach names a variant — their game model (principles, formations,
 * roles), optional decision-policy preferences per moment kind, and optional
 * written philosophy areas — and the lab plays it against a baseline variant
 * (their saved model, or an empty model) across every training opponent and
 * difficulty, with <b>paired seeds and common random numbers</b>: the same
 * match seed and the same per-stretch RNG seed for both variants, so the only
 * difference is the idea itself. Decisions are made by a policy derived from
 * the variant's own principles (press principle → press high; rest defence →
 * add cover at half-time; and so on), overridable per moment kind, so what is
 * tested is the philosophy as written, not a lucky set of clicks.
 *
 * <p>Feedback, all labelled as the training model it is (illustrative xG,
 * never a prediction, goals reported but never scored):
 * <ul>
 *   <li>paired process difference vs baseline with a nominal 95% range and
 *       a noise band — inside the band the lab says so instead of flattering.
 *       The range pools opponent/difficulty cells, so it is nominal, not
 *       calibrated coverage; strongest/weakest opponent and the ablation
 *       ranking are picked after seeing every line (selection), so their
 *       extremes are labelled nominal with their own ranges, never a proven
 *       ranking;</li>
 *   <li>per-opponent breakdown: where the idea holds and where it breaks
 *       first, including opponent-adaptation and exposure rates;</li>
 *   <li>principle ablation: each principle removed in turn (paired subset),
 *       ranked by what the philosophy loses without it — which ideas carry
 *       the model and which are decoration;</li>
 *   <li>coherence tensions from {@link GameModelRules} plus structural gaps
 *       (press without a cue, press without cover, one build-up idea);</li>
 *   <li>one concrete next experiment, chosen from the biggest measured
 *       driver, in EN and DE.</li>
 * </ul>
 *
 * <p>Pure Java, no Android imports, deterministic for a given config.
 */
public final class SimPhilosophyLab {

    private SimPhilosophyLab() {
    }

    public enum Verdict { STRONGER, WEAKER, WITHIN_NOISE, UNTESTED }

    /** One testable idea: a named model plus optional policy and written areas. */
    public static final class Variant {
        public final String name;
        public final GameLabEngine.Model model;
        /** Moment kind (SimMoment.KIND_*) → preferred option id. May be empty. */
        public final Map<String, String> policy;
        /** Written philosophy areas (GameModelRules area id → text). May be empty. */
        public final Map<String, String> areas;

        public Variant(String name, GameLabEngine.Model model,
                       Map<String, String> policy, Map<String, String> areas) {
            this.name = name == null || name.trim().isEmpty() ? "Your idea" : name.trim();
            this.model = model == null ? new GameLabEngine.Model() : model;
            this.policy = policy == null ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(policy));
            this.areas = areas == null ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(areas));
        }

        public static Variant of(String name, GameLabEngine.Model model) {
            return new Variant(name, model, null, null);
        }
    }

    /** Test matrix. Defaults: 4 opponents × difficulties {2,4} × 10 seeds = 80 paired matches. */
    public static final class Config {
        public final List<String> opponents;
        public final int[] difficulties;
        public final int seedsPerCell;
        public final long baseSeed;
        public final boolean ablate;

        public Config(List<String> opponents, int[] difficulties, int seedsPerCell,
                      long baseSeed, boolean ablate) {
            List<String> opp = new ArrayList<>();
            if (opponents != null) {
                for (String o : opponents) if (o != null && !o.isEmpty()) opp.add(o);
            }
            if (opp.isEmpty()) {
                for (String k : GameLabEngine.OPP_KEYS) opp.add(k);
            }
            this.opponents = Collections.unmodifiableList(opp);
            this.difficulties = difficulties == null || difficulties.length == 0
                    ? new int[]{2, 4} : difficulties.clone();
            this.seedsPerCell = Math.max(2, Math.min(60, seedsPerCell));
            this.baseSeed = baseSeed;
            this.ablate = ablate;
        }

        public static Config defaults() {
            return new Config(null, null, 10, 20261227L, true);
        }

        /** Small matrix for the debrief hook: still paired, still every opponent. */
        public static Config debrief() {
            return new Config(null, new int[]{3}, 6, 20261227L, false);
        }

        int matches() {
            return opponents.size() * difficulties.length * seedsPerCell;
        }
    }

    /** Aggregated outcome of one variant over the matrix. Goals never scored. */
    public static final class Profile {
        public final String name;
        public final int matches;
        public final double meanProcess;      // mean rubric /10 per stretch
        public final double meanExposure;     // rest-defence exposures per match
        public final double meanTriggerDiff;  // triggers won minus lost per match
        public final double meanXgDiffIllustrative;
        public final double meanEndFatigue;
        public final double adaptationRate;   // matches where opponent adapted
        public final double downToTenRate;
        public final double meanGoalDiff;     // reported, never scored

        Profile(String name, int matches, double meanProcess, double meanExposure,
                double meanTriggerDiff, double meanXgDiffIllustrative, double meanEndFatigue,
                double adaptationRate, double downToTenRate, double meanGoalDiff) {
            this.name = name;
            this.matches = matches;
            this.meanProcess = meanProcess;
            this.meanExposure = meanExposure;
            this.meanTriggerDiff = meanTriggerDiff;
            this.meanXgDiffIllustrative = meanXgDiffIllustrative;
            this.meanEndFatigue = meanEndFatigue;
            this.adaptationRate = adaptationRate;
            this.downToTenRate = downToTenRate;
            this.meanGoalDiff = meanGoalDiff;
        }
    }

    /** Paired result against one opponent. */
    public static final class OpponentLine {
        public final String opponentId;
        public final String opponentName;
        public final int matches;
        public final double processDiff;   // variant minus baseline, paired
        public final double processStandardError;
        public final double exposureDiff;  // variant minus baseline (negative is better)
        public final double variantProcess;

        OpponentLine(String opponentId, String opponentName, int matches,
                     double processDiff, double exposureDiff, double variantProcess) {
            this(opponentId, opponentName, matches, processDiff, Double.NaN,
                    exposureDiff, variantProcess);
        }

        OpponentLine(String opponentId, String opponentName, int matches,
                     double processDiff, double processStandardError,
                     double exposureDiff, double variantProcess) {
            this.opponentId = opponentId;
            this.opponentName = opponentName;
            this.matches = matches;
            this.processDiff = processDiff;
            this.processStandardError = processStandardError;
            this.exposureDiff = exposureDiff;
            this.variantProcess = variantProcess;
        }

        /** Low end of the nominal paired 95% range for {@link #processDiff}. */
        public double processRangeLow() {
            return processDiff - 1.96 * processStandardError;
        }

        /** High end of the nominal paired 95% range for {@link #processDiff}. */
        public double processRangeHigh() {
            return processDiff + 1.96 * processStandardError;
        }

        /** True only when the nominal range excludes zero (honestly separable). */
        public boolean separableFromZero() {
            return !Double.isNaN(processStandardError)
                    && Math.abs(processDiff) > 1.96 * processStandardError;
        }
    }

    /** What the philosophy loses when one principle is removed (paired subset). */
    public static final class PrincipleValue {
        public final String phase;
        public final String trigger;
        public final String action;
        /** Process lost without it; positive = the principle carries weight. */
        public final double value;
        public final double standardError;
        /** Paired ablation matches behind value/standardError; 0 = not recorded. */
        public final int matches;

        PrincipleValue(String phase, String trigger, String action,
                       double value, double standardError) {
            this(phase, trigger, action, value, standardError, 0);
        }

        PrincipleValue(String phase, String trigger, String action,
                       double value, double standardError, int matches) {
            this.phase = phase;
            this.trigger = trigger;
            this.action = action;
            this.value = value;
            this.standardError = standardError;
            this.matches = matches;
        }

        /** Low end of the nominal paired 95% range for {@link #value}. */
        public double rangeLow() {
            return value - 1.96 * standardError;
        }

        /** High end of the nominal paired 95% range for {@link #value}. */
        public double rangeHigh() {
            return value + 1.96 * standardError;
        }

        /** True only when the nominal range excludes zero (honestly separable). */
        public boolean separableFromZero() {
            return !Double.isNaN(standardError)
                    && Math.abs(value) > 1.96 * standardError;
        }

        public String principleLabel(boolean german) {
            int ai = GameLabEngine.indexOf(GameLabEngine.ACTIONS, action);
            int ti = GameLabEngine.indexOf(GameLabEngine.TRIGGERS, trigger);
            String a = ai >= 0 ? GameLabEngine.actionText(ai, german) : action;
            String t = ti >= 0 ? GameLabEngine.TRIGGER_TEXT[ti] : trigger;
            return german ? a + " (" + t + ")" : a + " when " + t;
        }
    }

    /** The full feedback artefact. */
    public static final class Report {
        public final Verdict verdict;
        public final Profile variant;
        public final Profile baseline;
        /** Paired process difference, variant minus baseline. */
        public final double processDiff;
        public final double processStandardError;
        /** Paired exposure difference, variant minus baseline (negative is better). */
        public final double exposureDiff;
        public final double exposureStandardError;
        public final List<OpponentLine> opponents;
        /** Ablation ranking, most valuable principle first. Empty when not run. */
        public final List<PrincipleValue> principles;
        /** Coherence tensions and structural gaps, plain words (EN). */
        public final List<String> tensions;
        /** Same tensions in German; DE feedback must not embed EN lines. */
        public final List<String> tensionsDe;
        public final int matches;

        Report(Verdict verdict, Profile variant, Profile baseline, double processDiff,
               double processStandardError, List<OpponentLine> opponents,
               List<PrincipleValue> principles, List<String> tensions, int matches) {
            this(verdict, variant, baseline, processDiff, processStandardError,
                    Double.NaN, Double.NaN, opponents, principles, tensions,
                    tensions, matches);
        }

        /** Compat: DE tensions default to the EN list until supplied. */
        Report(Verdict verdict, Profile variant, Profile baseline, double processDiff,
               double processStandardError, double exposureDiff,
               double exposureStandardError, List<OpponentLine> opponents,
               List<PrincipleValue> principles, List<String> tensions, int matches) {
            this(verdict, variant, baseline, processDiff, processStandardError,
                    exposureDiff, exposureStandardError, opponents, principles,
                    tensions, tensions, matches);
        }

        Report(Verdict verdict, Profile variant, Profile baseline, double processDiff,
               double processStandardError, double exposureDiff,
               double exposureStandardError, List<OpponentLine> opponents,
               List<PrincipleValue> principles, List<String> tensions,
               List<String> tensionsDe, int matches) {
            this.verdict = verdict;
            this.variant = variant;
            this.baseline = baseline;
            this.processDiff = processDiff;
            this.processStandardError = processStandardError;
            this.exposureDiff = exposureDiff;
            this.exposureStandardError = exposureStandardError;
            this.opponents = Collections.unmodifiableList(new ArrayList<>(opponents));
            this.principles = Collections.unmodifiableList(new ArrayList<>(principles));
            this.tensions = Collections.unmodifiableList(new ArrayList<>(tensions));
            this.tensionsDe = Collections.unmodifiableList(
                    new ArrayList<>(tensionsDe == null ? tensions : tensionsDe));
            this.matches = matches;
        }

        /** Opponent line where the idea holds best, or null. */
        public OpponentLine strongest() {
            OpponentLine best = null;
            for (OpponentLine o : opponents) {
                if (best == null || o.processDiff > best.processDiff) best = o;
            }
            return best;
        }

        /** Opponent line where the idea breaks first, or null. */
        public OpponentLine weakest() {
            OpponentLine worst = null;
            for (OpponentLine o : opponents) {
                if (worst == null || o.processDiff < worst.processDiff) worst = o;
            }
            return worst;
        }

        /** Low end of the nominal paired 95% range for {@link #processDiff}. */
        public double processRangeLow() {
            return processDiff - 1.96 * processStandardError;
        }

        /** High end of the nominal paired 95% range for {@link #processDiff}. */
        public double processRangeHigh() {
            return processDiff + 1.96 * processStandardError;
        }

        /** Low end of the nominal paired 95% range for {@link #exposureDiff}. */
        public double exposureRangeLow() {
            return exposureDiff - 1.96 * exposureStandardError;
        }

        /** High end of the nominal paired 95% range for {@link #exposureDiff}. */
        public double exposureRangeHigh() {
            return exposureDiff + 1.96 * exposureStandardError;
        }

        /** One-line verdict, EN or DE, honesty label included. */
        public String summaryLine(boolean german) {
            if (verdict == Verdict.UNTESTED) {
                return german
                        ? "Philosophie-Labor: Urteil zurückgehalten — keine "
                                + "gepaarten Spiele gelaufen, also keine Stichprobe. "
                                + "Nächster Schritt: Labor mit Modell und Basis laufen lassen."
                        : "Philosophy lab: verdict withheld — no paired matches "
                                + "ran, so there is no sample. Next step: run the "
                                + "lab with a model and a baseline.";
            }
            String diff = fmt(processDiff);
            String range = fmt(processRangeLow()) + " to " + fmt(processRangeHigh());
            String rangeDe = fmt(processRangeLow()) + " bis " + fmt(processRangeHigh());
            String se = fmt(processStandardError);
            if (german) {
                String v = verdict == Verdict.STRONGER ? "stärker als die Basis"
                        : verdict == Verdict.WEAKER ? "schwächer als die Basis"
                        : "innerhalb des Rauschens der Basis — nicht ehrlich trennbar";
                return "Philosophie-Labor: „" + variant.name + "“ ist " + v
                        + " (Prozess " + diff + ", nominaler 95%-Bereich " + rangeDe
                        + ", gepaarter SE " + se + ", " + matches
                        + " gepaarte Spiele; Unsicherheit: Gegner-/"
                        + "Schwierigkeitszellen gepoolt, Bereich nominal, keine "
                        + "kalibrierte Abdeckung; stärker/schwächer braucht auch "
                        + "|Differenz| > 0.05. Trainingsmodell, xG illustrativ).";
            }
            String v = verdict == Verdict.STRONGER ? "stronger than the baseline"
                    : verdict == Verdict.WEAKER ? "weaker than the baseline"
                    : "within noise of the baseline — not honestly separable";
            return "Philosophy lab: \"" + variant.name + "\" is " + v
                    + " (process " + diff + ", nominal 95% range " + range
                    + ", paired SE " + se + ", " + matches
                    + " paired matches; uncertainty: opponent/difficulty cells "
                    + "pooled, so the range is nominal, not calibrated coverage; "
                    + "stronger/weaker also needs |diff| > 0.05. training model, "
                    + "illustrative xG).";
        }

        /** Feedback lines: verdict, where it holds/breaks, drivers, tensions, next experiment. */
        public List<String> feedbackLines(boolean german) {
            List<String> out = new ArrayList<>();
            out.add(summaryLine(german));
            if (verdict == Verdict.UNTESTED) return out;
            OpponentLine strong = strongest();
            OpponentLine weak = weakest();
            if (strong != null && weak != null && strong == weak
                    && opponents.size() > 1) {
                out.add(german
                        ? "Keine Gegner-Trennung: alle " + opponents.size()
                                + " Gegner nominal bei " + fmt(strong.processDiff)
                                + " (nominaler 95%-Bereich "
                                + fmt(strong.processRangeLow()) + " bis "
                                + fmt(strong.processRangeHigh()) + ", "
                                + strong.matches + " gepaarte Spiele je Gegner) — "
                                + "Extreme fallen zusammen, also keine ehrliche "
                                + "Rangfolge (Unsicherheit)."
                        : "No opponent separation: all " + opponents.size()
                                + " opponents nominally at " + fmt(strong.processDiff)
                                + " (nominal 95% range "
                                + fmt(strong.processRangeLow()) + " to "
                                + fmt(strong.processRangeHigh()) + ", "
                                + strong.matches + " paired matches each) — the "
                                + "extremes coincide, so there is no honest "
                                + "ranking (uncertainty).");
            }
            if (strong != null && weak != null && strong != weak) {
                out.add(german
                        ? "Nominal hält es am besten gegen " + strong.opponentName
                                + " (" + fmt(strong.processDiff) + ", nominaler 95%-Bereich "
                                + fmt(strong.processRangeLow()) + " bis "
                                + fmt(strong.processRangeHigh()) + ", " + strong.matches
                                + " gepaarte Spiele"
                                + (strong.separableFromZero() ? ""
                                        : ", nicht ehrlich von der Basis trennbar")
                                + "); nominal bricht es zuerst gegen " + weak.opponentName
                                + " (" + fmt(weak.processDiff) + ", nominaler 95%-Bereich "
                                + fmt(weak.processRangeLow()) + " bis "
                                + fmt(weak.processRangeHigh()) + ", " + weak.matches
                                + " gepaarte Spiele, Exposition " + fmt(weak.exposureDiff)
                                + (weak.separableFromZero() ? ""
                                        : ", nicht ehrlich von der Basis trennbar")
                                + "). Unsicherheit: Extreme sind nach allen "
                                + opponents.size() + " Gegnern gewählt, also überzeichnen "
                                + "sie den Abstand — Untergrenze der Unsicherheit, "
                                + "keine bewiesene Rangfolge."
                        : "Nominally holds best against " + strong.opponentName
                                + " (" + fmt(strong.processDiff) + ", nominal 95% range "
                                + fmt(strong.processRangeLow()) + " to "
                                + fmt(strong.processRangeHigh()) + ", " + strong.matches
                                + " paired matches"
                                + (strong.separableFromZero() ? ""
                                        : ", not honestly separable from the baseline")
                                + "); nominally breaks first against " + weak.opponentName
                                + " (" + fmt(weak.processDiff) + ", nominal 95% range "
                                + fmt(weak.processRangeLow()) + " to "
                                + fmt(weak.processRangeHigh()) + ", " + weak.matches
                                + " paired matches, exposure " + fmt(weak.exposureDiff)
                                + (weak.separableFromZero() ? ""
                                        : ", not honestly separable from the baseline")
                                + "). Uncertainty: extremes are picked after seeing all "
                                + opponents.size() + " opponents, so they overstate the "
                                + "gap — a floor on uncertainty, not a proven ranking.");
            }
            out.add(german
                    ? "Exposition hinter der Linie: " + fmt(variant.meanExposure)
                            + " pro Spiel (Basis " + fmt(baseline.meanExposure)
                            + "; gepaarte Differenz " + fmt(exposureDiff)
                            + ", nominaler 95%-Bereich " + fmt(exposureRangeLow())
                            + " bis " + fmt(exposureRangeHigh())
                            + "); Gegner-Anpassung in " + pct(variant.adaptationRate)
                            + " dieser " + matches + " Spiele (Stichprobe, kein "
                            + "Unsicherheitsbereich); Endmüdigkeit "
                            + Math.round(variant.meanEndFatigue) + "."
                    : "Exposure behind the line: " + fmt(variant.meanExposure)
                            + " per match (baseline " + fmt(baseline.meanExposure)
                            + "; paired diff " + fmt(exposureDiff)
                            + ", nominal 95% range " + fmt(exposureRangeLow())
                            + " to " + fmt(exposureRangeHigh())
                            + "); opponent adapted in " + pct(variant.adaptationRate)
                            + " of these " + matches + " matches (sample share, no "
                            + "uncertainty range); end fatigue "
                            + Math.round(variant.meanEndFatigue) + ".");
            if (!principles.isEmpty()) {
                PrincipleValue top = principles.get(0);
                PrincipleValue last = principles.get(principles.size() - 1);
                String ablation = top.matches > 0
                        ? (german ? ", Ablation auf " + top.matches + " gepaarten Spielen"
                                : ", ablation on " + top.matches + " paired matches")
                        : "";
                out.add(german
                        ? (top.separableFromZero() && top.value > 0
                                ? "Tragendes Prinzip: " : "Nominal tragendes Prinzip: ")
                                + top.principleLabel(true) + " (" + fmt(top.value)
                                + " ohne es verloren, nominaler 95%-Bereich "
                                + fmt(top.rangeLow()) + " bis " + fmt(top.rangeHigh())
                                + (top.separableFromZero() ? ""
                                        : ", nicht ehrlich von null trennbar")
                                + "). Nominal schwächstes: " + last.principleLabel(true)
                                + " (" + fmt(last.value) + ", nominaler 95%-Bereich "
                                + fmt(last.rangeLow()) + " bis " + fmt(last.rangeHigh())
                                + (last.separableFromZero() ? ""
                                        : ", nicht ehrlich von null trennbar")
                                + "). Unsicherheit: Rangfolge unter " + principles.size()
                                + " Prinzipien ist nach allen Werten gewählt" + ablation
                                + "; Abstände zwischen Nachbarn sind nicht getestet, "
                                + "also keine bewiesene Rangfolge."
                        : (top.separableFromZero() && top.value > 0
                                ? "Load-bearing principle: "
                                : "Nominally load-bearing principle: ")
                                + top.principleLabel(false) + " (" + fmt(top.value)
                                + " lost without it, nominal 95% range "
                                + fmt(top.rangeLow()) + " to " + fmt(top.rangeHigh())
                                + (top.separableFromZero() ? ""
                                        : ", not honestly separable from zero")
                                + "). Nominally weakest: " + last.principleLabel(false)
                                + " (" + fmt(last.value) + ", nominal 95% range "
                                + fmt(last.rangeLow()) + " to " + fmt(last.rangeHigh())
                                + (last.separableFromZero() ? ""
                                        : ", not honestly separable from zero")
                                + "). Uncertainty: ranking among " + principles.size()
                                + " principles is picked after seeing every value"
                                + ablation + "; gaps between neighbours are not "
                                + "tested, so this is not a proven ranking.");
            }
            for (String t : german ? tensionsDe : tensions) out.add(t);
            out.add(nextExperiment(german));
            return out;
        }

        /** One concrete next experiment, from the biggest measured driver. */
        public String nextExperiment(boolean german) {
            OpponentLine weak = weakest();
            if (variant.meanExposure > baseline.meanExposure + 0.25
                    || variant.meanExposure >= 1.5) {
                return german
                        ? "Nächstes Experiment: Restverteidigung hinzufügen (Prinzip + Holding Six) und erneut gegen "
                                + (weak == null ? "den schwächsten Gegner" : weak.opponentName) + " testen."
                        : "Next experiment: add rest defence (principle + holding six) and retest against "
                                + (weak == null ? "the weakest opponent" : weak.opponentName) + ".";
            }
            if (variant.adaptationRate >= 0.5) {
                return german
                        ? "Nächstes Experiment: eine zweite Aufbau-Idee ergänzen — der Gegner stellt sich in "
                                + pct(variant.adaptationRate) + " der Spiele darauf ein."
                        : "Next experiment: add a second build-up idea — the opponent adapts in "
                                + pct(variant.adaptationRate) + " of matches.";
            }
            if (variant.meanEndFatigue >= 70) {
                return german
                        ? "Nächstes Experiment: Intensität dosieren (späterer Pressing-Trigger oder frische Beine früher) — Endmüdigkeit "
                                + Math.round(variant.meanEndFatigue) + "."
                        : "Next experiment: dose the intensity (later pressing trigger or earlier fresh legs) — end fatigue "
                                + Math.round(variant.meanEndFatigue) + ".";
            }
            if (!principles.isEmpty()
                    && principles.get(principles.size() - 1).value <= 0.0) {
                PrincipleValue last = principles.get(principles.size() - 1);
                if (last.separableFromZero()) {
                    return german
                            ? "Nächstes Experiment: „" + last.principleLabel(true)
                                    + "“ streichen oder schärfen — ohne es läuft es "
                                    + "messbar besser (nominaler 95%-Bereich "
                                    + fmt(last.rangeLow()) + " bis "
                                    + fmt(last.rangeHigh()) + ")."
                            : "Next experiment: cut or sharpen \""
                                    + last.principleLabel(false)
                                    + "\" — the model measurably runs better without "
                                    + "it (nominal 95% range " + fmt(last.rangeLow())
                                    + " to " + fmt(last.rangeHigh()) + ").";
                }
                return german
                        ? "Nächstes Experiment: „" + last.principleLabel(true)
                                + "“ nominal trägt es nichts, aber der nominale "
                                + "95%-Bereich " + fmt(last.rangeLow()) + " bis "
                                + fmt(last.rangeHigh()) + " enthält null — nicht "
                                + "ehrlich trennbar. Erst mit mehr Seeds erneut "
                                + "testen, dann streichen oder schärfen."
                        : "Next experiment: \"" + last.principleLabel(false)
                                + "\" nominally carries nothing, but its nominal "
                                + "95% range " + fmt(last.rangeLow()) + " to "
                                + fmt(last.rangeHigh()) + " includes zero — not "
                                + "honestly separable. Retest with more seeds "
                                + "before you cut or sharpen it.";
            }
            if (verdict == Verdict.WITHIN_NOISE) {
                return german
                        ? "Nächstes Experiment: dieselbe Matrix mit mehr Seeds "
                                + "erneut laufen lassen (eine Änderung auf einmal) — "
                                + "der Abstand liegt im Rauschband, also noch keine "
                                + "ehrliche Rangfolge; baue die Philosophie nicht "
                                + "darauf um."
                        : "Next experiment: rerun the same matrix with more seeds "
                                + "(one change at a time) — the gap sits inside the "
                                + "noise band, so there is no honest ranking yet; "
                                + "do not rebuild the philosophy on it.";
            }
            return german
                    ? "Nächstes Experiment: dieselbe Philosophie eine Schwierigkeitsstufe höher testen und prüfen, ob der Vorsprung hält."
                    : "Next experiment: test the same philosophy one difficulty higher and check the edge holds.";
        }
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%+.2f", v);
    }

    private static String pct(double rate) {
        return Math.round(rate * 100.0) + "%";
    }

    // ---- Policy: the philosophy decides, not clicks ----

    /**
     * Option the variant's philosophy picks at a moment: explicit policy first,
     * then derived from its principles, then keep-shape / first offered.
     */
    static String choose(Variant variant, SimMoment moment) {
        String preferred = variant.policy.get(moment.kind);
        if (preferred != null && offered(moment, preferred)) return preferred;
        GameLabEngine.Model m = variant.model;
        String derived = null;
        switch (moment.kind) {
            case SimMoment.KIND_KICK_OFF:
                if (m.withTrigger("defend", "press") || m.anyHas("counterPress")) {
                    derived = MatchSimulatorEngine.OPTION_PRESS_HIGH;
                } else if (m.anyHas("dropBlock")) {
                    derived = MatchSimulatorEngine.OPTION_DROP_DEEP;
                } else if (m.anyHas("holdPossession")) {
                    derived = MatchSimulatorEngine.OPTION_HOLD_POSSESSION;
                }
                break;
            case SimMoment.KIND_ADJUSTMENT:
                if (m.anyHas("longBall")) derived = MatchSimulatorEngine.OPTION_GO_LONG;
                else if (m.anyHas("switchPlay")) derived = MatchSimulatorEngine.OPTION_SWITCH_PLAY;
                else if (m.anyHas("playThrough")) derived = MatchSimulatorEngine.OPTION_PLAY_THROUGH;
                else if (m.anyHas("holdPossession")) derived = MatchSimulatorEngine.OPTION_HOLD_POSSESSION;
                break;
            case SimMoment.KIND_HALF_TIME:
                if (!m.coverProvided()) derived = MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE;
                else if (m.anyHas("switchPlay")) derived = MatchSimulatorEngine.OPTION_SWITCH_PLAY;
                break;
            case SimMoment.KIND_RED_CARD:
                derived = m.anyHas("counterPress") || m.withTrigger("defend", "press")
                        ? MatchSimulatorEngine.OPTION_PULL_BACK
                        : MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS;
                break;
            case SimMoment.KIND_CHASE:
                if (m.anyHas("crowdBox") || m.anyHas("overload")) {
                    derived = MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL;
                } else if (m.anyHas("switchPlay")) {
                    derived = MatchSimulatorEngine.OPTION_SWITCH_PLAY;
                } else if (m.anyHas("longBall")) {
                    derived = MatchSimulatorEngine.OPTION_GO_LONG;
                }
                break;
            case SimMoment.KIND_PROTECT:
                if (m.anyHas("holdPossession")) derived = MatchSimulatorEngine.OPTION_HOLD_POSSESSION;
                else if (m.anyHas("dropBlock")) derived = MatchSimulatorEngine.OPTION_DROP_DEEP;
                else derived = MatchSimulatorEngine.OPTION_PROTECT_LEAD;
                break;
            default:
                break;
        }
        if (derived != null && offered(moment, derived)) return derived;
        if (offered(moment, MatchSimulatorEngine.OPTION_KEEP_SHAPE)) {
            return MatchSimulatorEngine.OPTION_KEEP_SHAPE;
        }
        return moment.options.get(0).id;
    }

    private static boolean offered(SimMoment moment, String optionId) {
        for (SimOption o : moment.options) if (o.id.equals(optionId)) return true;
        return false;
    }

    // ---- Running the matrix ----

    private static final class MatchResult {
        double process;
        double exposure;
        double triggerDiff;
        double xgDiff;
        double endFatigue;
        double adapted;
        double downToTen;
        double goalDiff;
    }

    /** One full match under the variant's policy, common RNG seeds per stretch. */
    static MatchResult playMatch(MatchSimulatorEngine engine, Variant variant,
                                 String opponentId, int difficulty, long seed) {
        MatchSetup setup = new MatchSetup(variant.model, opponentId, "",
                MatchSetup.GAME_STATE_LEVEL, seed, difficulty);
        List<SimMoment> moments = engine.moments(setup);
        MatchState state = engine.initial(setup, difficulty);
        MatchResult r = new MatchResult();
        double rubricSum = 0;
        int stretches = 0;
        for (SimMoment moment : moments) {
            String optionId = choose(variant, moment);
            SimDecision decision = new SimDecision(moment.id, optionId,
                    moment.requiresDefendedNote()
                            ? "Philosophy lab: playing the model as written." : "");
            long rngSeed = seed * 31L + moment.minute * 7919L;
            SimStretch stretch = engine.resolve(state, decision, rngSeed);
            rubricSum += SimLearningStages.rubricScore(decision, stretch);
            stretches++;
            r.exposure += stretch.restDefenceExposed;
            r.triggerDiff += stretch.triggersFor - stretch.triggersAgainst;
            r.xgDiff += stretch.xgIllustrativeFor - stretch.xgIllustrativeAgainst;
            state = stretch.nextState;
        }
        r.process = stretches == 0 ? 0 : rubricSum / stretches;
        r.endFatigue = state.fatigueFor;
        r.adapted = (state.opponentGoneLong || state.opponentPinning) ? 1 : 0;
        r.downToTen = state.downToTen ? 1 : 0;
        r.goalDiff = state.goalsFor - state.goalsAgainst;
        return r;
    }

    private static List<MatchResult> runMatrix(MatchSimulatorEngine engine, Variant variant,
                                               Config config) {
        List<MatchResult> out = new ArrayList<>();
        for (String opponent : config.opponents) {
            for (int difficulty : config.difficulties) {
                for (int s = 0; s < config.seedsPerCell; s++) {
                    long seed = config.baseSeed + s * 104729L
                            + difficulty * 1299709L + opponent.hashCode();
                    out.add(playMatch(engine, variant, opponent, difficulty, seed));
                }
            }
        }
        return out;
    }

    private static Profile profile(String name, List<MatchResult> results) {
        int n = results.size();
        double process = 0, exposure = 0, triggers = 0, xg = 0, fatigue = 0;
        double adapted = 0, ten = 0, goals = 0;
        for (MatchResult r : results) {
            process += r.process;
            exposure += r.exposure;
            triggers += r.triggerDiff;
            xg += r.xgDiff;
            fatigue += r.endFatigue;
            adapted += r.adapted;
            ten += r.downToTen;
            goals += r.goalDiff;
        }
        if (n == 0) return new Profile(name, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return new Profile(name, n, process / n, exposure / n, triggers / n, xg / n,
                fatigue / n, adapted / n, ten / n, goals / n);
    }

    private static double[] pairedDiff(List<MatchResult> a, List<MatchResult> b) {
        return pairedDiff(a, b, false);
    }

    private static double[] pairedDiff(List<MatchResult> a, List<MatchResult> b,
                                       boolean exposure) {
        int n = Math.min(a.size(), b.size());
        if (n == 0) return new double[]{0, 0};
        double mean = 0;
        double[] diffs = new double[n];
        for (int i = 0; i < n; i++) {
            diffs[i] = exposure ? a.get(i).exposure - b.get(i).exposure
                    : a.get(i).process - b.get(i).process;
            mean += diffs[i];
        }
        mean /= n;
        double var = 0;
        for (double d : diffs) var += (d - mean) * (d - mean);
        double se = n > 1 ? Math.sqrt(var / (n - 1)) / Math.sqrt(n) : 0;
        return new double[]{mean, se};
    }

    /** Copy of a model with one principle removed (ablation). */
    static GameLabEngine.Model withoutPrinciple(GameLabEngine.Model model,
                                                String phase, int index) {
        GameLabEngine.Model copy = GameLabEngine.Model.parse(model.serialize());
        List<GameLabEngine.Principle> list = copy.principles.get(phase);
        if (list != null && index >= 0 && index < list.size()) list.remove(index);
        return copy;
    }

    private static List<String> tensions(Variant variant) {
        return tensions(variant, false);
    }

    /**
     * Structural tensions EN or DE. Written-model findings come from
     * {@link GameModelRules#check(java.util.Map, boolean)} in the same
     * language, so DE feedback carries no EN tension lines; the rules
     * are keyword heuristics in both languages, not proof.
     */
    private static List<String> tensions(Variant variant, boolean german) {
        List<String> out = new ArrayList<>();
        GameLabEngine.Model m = variant.model;
        if (m.has("defend", "press") && !m.withTrigger("defend", "press")) {
            out.add(german
                    ? "Spannung: Du presst, aber kein Prinzip nennt den Auslöser — das Pressing startet spät oder in Teilen."
                    : "Tension: you press, but no principle names the cue — the press starts late or in pieces.");
        }
        if ((m.has("defend", "press") || m.anyHas("counterPress")) && !m.coverProvided()) {
            out.add(german
                    ? "Spannung: Pressing-Philosophie ohne Restverteidigung — der Raum hinter dem Pressing gehört niemandem."
                    : "Tension: pressing philosophy with no rest defence — space behind the press is unowned.");
        }
        int buildIdeas = 0;
        for (String action : new String[]{"playThrough", "longBall", "switchPlay", "holdPossession"}) {
            if (m.anyHas(action)) buildIdeas++;
        }
        if (buildIdeas <= 1) {
            out.add(german
                    ? "Spannung: eine Aufbau-Idee — nach der Anpassung des Gegners gibt es keine zweite Antwort."
                    : "Tension: one build-up idea — after the opponent's adjustment there is no second answer.");
        }
        boolean anyPrinciple = false;
        for (String phase : GameLabEngine.PHASES) {
            if (!m.principles.get(phase).isEmpty()) anyPrinciple = true;
        }
        if (!anyPrinciple) {
            out.add(german
                    ? "Noch keine Prinzipien geschrieben — das Labor kann nur die Form testen, keine Philosophie."
                    : "No principles written yet — the lab can only test the shape, not a philosophy.");
        }
        if (!variant.areas.isEmpty()) {
            for (GameModelRules.Finding f : GameModelRules.check(variant.areas, german)) {
                out.add((german ? "Geschriebenes Modell: " : "Written model: ") + f.text);
            }
        }
        return out;
    }

    /**
     * Test a variant against a baseline. Baseline may be the saved model or an
     * empty model; both run the identical matrix with paired seeds.
     */
    public static Report test(MatchSimulatorEngine engine, Variant variant,
                              Variant baseline, Config config) {
        if (engine == null) engine = new MatchSimulatorEngine();
        if (variant == null) variant = Variant.of("Your idea", null);
        if (baseline == null) baseline = Variant.of("Empty model", null);
        if (config == null) config = Config.defaults();

        List<MatchResult> variantResults = runMatrix(engine, variant, config);
        List<MatchResult> baselineResults = runMatrix(engine, baseline, config);
        double[] paired = pairedDiff(variantResults, baselineResults);
        double diff = paired[0];
        double se = paired[1];
        double[] pairedExposure = pairedDiff(variantResults, baselineResults, true);
        Verdict verdict;
        if (variantResults.isEmpty()) {
            verdict = Verdict.UNTESTED;
        } else if (diff > 1.96 * se && diff > 0.05) {
            verdict = Verdict.STRONGER;
        } else if (diff < -1.96 * se && diff < -0.05) {
            verdict = Verdict.WEAKER;
        } else {
            verdict = Verdict.WITHIN_NOISE;
        }

        // Per-opponent paired lines (matrix order: opponent, difficulty, seed).
        List<OpponentLine> lines = new ArrayList<>();
        int perOpponent = config.difficulties.length * config.seedsPerCell;
        for (int oi = 0; oi < config.opponents.size(); oi++) {
            String opponentId = config.opponents.get(oi);
            double pDiff = 0, eDiff = 0, vProcess = 0;
            int count = 0;
            for (int i = oi * perOpponent; i < (oi + 1) * perOpponent
                    && i < variantResults.size() && i < baselineResults.size(); i++) {
                pDiff += variantResults.get(i).process - baselineResults.get(i).process;
                eDiff += variantResults.get(i).exposure - baselineResults.get(i).exposure;
                vProcess += variantResults.get(i).process;
                count++;
            }
            if (count == 0) continue;
            double meanDiff = pDiff / count;
            double var = 0;
            for (int i = oi * perOpponent; i < (oi + 1) * perOpponent
                    && i < variantResults.size() && i < baselineResults.size(); i++) {
                double d = variantResults.get(i).process
                        - baselineResults.get(i).process - meanDiff;
                var += d * d;
            }
            double opponentSe = count > 1
                    ? Math.sqrt(var / (count - 1)) / Math.sqrt(count) : 0;
            int idx = GameLabEngine.indexOf(GameLabEngine.OPP_KEYS, opponentId);
            String name = idx >= 0 ? GameLabEngine.OPP_NAMES[idx] : opponentId;
            lines.add(new OpponentLine(opponentId, name, count,
                    meanDiff, opponentSe, eDiff / count, vProcess / count));
        }

        // Principle ablation on a paired subset (one difficulty, fewer seeds).
        List<PrincipleValue> principles = new ArrayList<>();
        if (config.ablate) {
            Config subset = new Config(config.opponents,
                    new int[]{config.difficulties[config.difficulties.length - 1]},
                    Math.min(6, config.seedsPerCell), config.baseSeed, false);
            List<MatchResult> fullSubset = runMatrix(engine, variant, subset);
            for (String phase : GameLabEngine.PHASES) {
                List<GameLabEngine.Principle> list = variant.model.principles.get(phase);
                for (int i = 0; i < list.size() && principles.size() < 16; i++) {
                    GameLabEngine.Principle p = list.get(i);
                    Variant ablated = new Variant(variant.name,
                            withoutPrinciple(variant.model, phase, i),
                            variant.policy, variant.areas);
                    List<MatchResult> ablatedResults = runMatrix(engine, ablated, subset);
                    double[] value = pairedDiff(fullSubset, ablatedResults);
                    principles.add(new PrincipleValue(phase, p.trigger, p.action,
                            value[0], value[1], fullSubset.size()));
                }
            }
            principles.sort((a, b) -> Double.compare(b.value, a.value));
        }

        return new Report(verdict, profile(variant.name, variantResults),
                profile(baseline.name, baselineResults), diff, se,
                pairedExposure[0], pairedExposure[1], lines, principles,
                tensions(variant, false), tensions(variant, true),
                variantResults.size());
    }
}
