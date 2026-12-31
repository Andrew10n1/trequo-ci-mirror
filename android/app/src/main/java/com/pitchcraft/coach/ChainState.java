package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;

/**
 * The connected chain, read from persisted state only (t71-content,
 * 2026-12-31): match notes -> principles -> game model -> Game Lab
 * simulation/stress-test -> feedback revision -> retest.
 *
 * <p>Before this, the five-step loop was visible only inside
 * GameLabScreen, while the daily session used a separate crude
 * three-state tactics slot (thin model / never tested / board) that
 * knew nothing about notebook notes, open flags or recorded revisions.
 * The same coach could be told "write your model" by Today and
 * "record a revision" by GameLab on the same morning. This class is
 * the one reader every surface shares: daily issue, notebook, model,
 * GameLab and feedback all name the same step, the same next move and
 * the same destination route, in English and German.
 *
 * <p>Honesty: counts are the coach's own stored counts (notebook
 * entries, GameLab principles, model area lines, covered phases,
 * stored exposed/partial scenarios and sparring flags). No score, no
 * percentage, no invented probability. Corrupt stored JSON degrades
 * to zero for that count, never a crash and never a guessed step
 * beyond what the readable evidence supports. Reading never writes;
 * the two record methods are the only writes and they append to the
 * same notebook store every other surface reads, so a restart (new
 * process, same store) resumes the chain exactly where it stopped.
 */
final class ChainState {

    final GameLabLoop.Step step;
    final int notes;
    final int principles;
    final int modelLines;
    final int phasesCovered;
    final int phasesTotal;
    final int openFlags;
    final long evidenceAt;
    final long revisionAt;
    final String newestNote;
    /** First GameLab phase with no principle yet, or "" when all covered. */
    final String firstEmptyPhase;

    private ChainState(GameLabLoop.Step step, int notes, int principles, int modelLines,
                       int phasesCovered, int phasesTotal, int openFlags,
                       long evidenceAt, long revisionAt, String newestNote,
                       String firstEmptyPhase) {
        this.step = step;
        this.notes = notes;
        this.principles = principles;
        this.modelLines = modelLines;
        this.phasesCovered = phasesCovered;
        this.phasesTotal = phasesTotal;
        this.openFlags = openFlags;
        this.evidenceAt = evidenceAt;
        this.revisionAt = revisionAt;
        this.newestNote = newestNote == null ? "" : newestNote;
        this.firstEmptyPhase = firstEmptyPhase == null ? "" : firstEmptyPhase;
    }

    /** Snapshot from stored evidence only. A null store reads as a fresh device. */
    static ChainState read(KeyValueStore store) {
        int notes = 0;
        String newest = "";
        int principles = 0;
        int covered = 0;
        int modelLines = 0;
        int openFlags = 0;
        String firstEmptyPhase = "";
        long evidenceAt = 0;
        long revisionAt = 0;
        if (store != null) {
            try {
                JSONArray entries = new JSONArray(store.get("notebook.entries", "[]"));
                notes = entries.length();
                if (notes > 0) {
                    JSONObject last = entries.optJSONObject(notes - 1);
                    if (last != null) newest = last.optString("text").trim();
                }
            } catch (Exception ignored) {
                notes = 0;
            }
            try {
                GameModelStore model = GameModelStore.peek(store);
                for (GameModelRules.Area area : GameModelRules.AREAS) {
                    modelLines += GameModelRules.lineCount(model.areaText(area.id));
                }
                GameLabEngine.Model parsed =
                        GameLabEngine.Model.parse(model.gameLabRaw());
                int[] perPhaseCounts = GameLabEngine.principlesPerPhase(parsed);
                for (int i = 0; i < perPhaseCounts.length; i++) {
                    principles += perPhaseCounts[i];
                    if (perPhaseCounts[i] > 0) {
                        covered++;
                    } else if (firstEmptyPhase.isEmpty()) {
                        firstEmptyPhase = GameLabEngine.PHASES[i];
                    }
                }
            } catch (Exception ignored) {
                // Unreadable model state counts as unwritten, never a crash.
            }
            try {
                JSONObject aggregate = GameLabResults.aggregate(store);
                JSONObject scenarios = aggregate.optJSONObject("scenarios");
                if (scenarios != null) {
                    Iterator<String> ids = scenarios.keys();
                    while (ids.hasNext()) {
                        JSONObject entry = scenarios.optJSONObject(ids.next());
                        if (entry != null) {
                            evidenceAt = Math.max(evidenceAt, entry.optLong("at", 0));
                        }
                    }
                }
                JSONObject sparring = aggregate.optJSONObject("sparring");
                if (sparring != null) {
                    evidenceAt = Math.max(evidenceAt, sparring.optLong("at", 0));
                    JSONArray flags = sparring.optJSONArray("flags");
                    if (flags != null) openFlags += flags.length();
                }
                JSONArray exposed = aggregate.optJSONArray("exposed");
                JSONArray partial = aggregate.optJSONArray("partial");
                if (exposed != null) openFlags += exposed.length();
                if (partial != null) openFlags += partial.length();
            } catch (Exception ignored) {
                // Unreadable evidence is no evidence; the step stays honest.
            }
            try {
                revisionAt = Long.parseLong(
                        store.get(GameLabLoop.REVISION_KEY, "0").trim());
            } catch (Exception ignored) {
                revisionAt = 0;
            }
        }
        // A written model (area lines) with no GameLab principles yet is
        // still principles written down: the chain is at MODEL (cover the
        // phases), not back at PRINCIPLE. The visible counts stay separate.
        int principlesForStep = principles > 0 ? principles : (modelLines > 0 ? 1 : 0);
        GameLabLoop.Step step = GameLabLoop.step(notes, principlesForStep, covered,
                GameLabEngine.PHASES.length, openFlags, evidenceAt, revisionAt);
        return new ChainState(step, notes, principles, modelLines, covered,
                GameLabEngine.PHASES.length, openFlags, evidenceAt, revisionAt, newest,
                firstEmptyPhase);
    }

    /** The route where the current step is actually done. */
    String route() {
        switch (step) {
            case OBSERVE: return "notebook";
            case PRINCIPLE:
            case MODEL: return "model";
            case STRESS:
            case REVISE:
            default: return "gamelab";
        }
    }

    /** Daily-session title for the chain slot, naming the real next move. */
    String title(boolean german) {
        switch (step) {
            case OBSERVE:
                return german ? "Kette 1/5: Eine Spielbeobachtung notieren"
                        : "Chain 1/5: Note one match observation";
            case PRINCIPLE:
                return german ? "Kette 2/5: Aus einer Notiz ein Prinzip machen"
                        : "Chain 2/5: Turn a note into a principle";
            case MODEL:
                return german ? "Kette 3/5: Spielmodell vervollständigen ("
                        + phasesCovered + "/" + phasesTotal + " Phasen)"
                        : "Chain 3/5: Cover your game model ("
                        + phasesCovered + "/" + phasesTotal + " phases)";
            case REVISE:
                return german ? "Kette 5/5: Feedback als Revision festhalten"
                        : "Chain 5/5: Record the feedback as a revision";
            case STRESS:
            default:
                return german ? "Kette 4/5: Modell im Game Lab stress-testen"
                        : "Chain 4/5: Stress-test your model in Game Lab";
        }
    }

    /** Why this step, from the stored counts only. */
    String why(boolean german) {
        String base = GameLabLoop.explain(step, notes,
                principles > 0 ? principles : modelLines,
                phasesCovered, phasesTotal, openFlags, german);
        // Connected hand-off (content-next87): at the principle station
        // the coach's own newest note is quoted back, so the principle
        // is written from their observation, not from a count alone.
        String carry = ChainGuide.carryForward(step, newestNote, german);
        return carry.isEmpty() ? base : base + " " + carry;
    }

    /** Exit criterion for the current station (ChainGuide), EN/DE. */
    String doneWhen(boolean german) {
        String done = ChainGuide.doneWhen(step, german);
        if (step == GameLabLoop.Step.MODEL && !firstEmptyPhase.isEmpty()) {
            done += german
                    ? " Erste Phase ohne Prinzip: "
                            + ChainGuide.phaseName(firstEmptyPhase, true) + "."
                    : " First phase without a principle: "
                            + ChainGuide.phaseName(firstEmptyPhase, false) + ".";
        }
        if (step == GameLabLoop.Step.STRESS) {
            done += " " + ChainGuide.stressKind(evidenceAt, revisionAt, german);
        }
        return done;
    }

    /** Weak-versus-strong contrast for the current station, EN/DE. */
    String contrast(boolean german) {
        return ChainGuide.weak(step, german) + " " + ChainGuide.strong(step, german);
    }

    /** Self-check question plus answer guidance for this station. */
    String check(boolean german) {
        return ChainGuide.check(step, german) + " "
                + ChainGuide.checkAnswer(step, german);
    }

    /** One visible line: the five stations with the current one marked. */
    String stripLine(boolean german) {
        return GameLabLoop.stepLine(step, german);
    }

    /** TalkBack line: step, counts and next move, no glyphs to guess at. */
    String talkBack(boolean german) {
        int at = step.ordinal() + 1;
        if (german) {
            return "GameLab-Kette, Schritt " + at + " von 5. " + title(true)
                    + ". " + notes + " Notizen, " + principles + " Prinzipien, "
                    + phasesCovered + " von " + phasesTotal + " Phasen abgedeckt, "
                    + openFlags + " offene Punkte. " + GameLabLoop.next(step, true)
                    + " " + doneWhen(true) + " " + ChainGuide.check(step, true);
        }
        return "GameLab chain, step " + at + " of 5. " + title(false)
                + ". " + notes + " notes, " + principles + " principles, "
                + phasesCovered + " of " + phasesTotal + " phases covered, "
                + openFlags + " open points. " + GameLabLoop.next(step, false)
                + " " + doneWhen(false) + " " + ChainGuide.check(step, false);
    }

    /**
     * Records an observation into the shared notebook. Returns false on
     * empty text or unreadable store; never invents a note.
     */
    static boolean recordObservation(KeyValueStore store, String text, long nowMs) {
        return appendNote(store, text, nowMs);
    }

    /**
     * Records feedback as a revision: notebook entry plus the revision
     * timestamp, so the next read moves REVISE back to STRESS (retest)
     * instead of leaving feedback as dead text. Survives restart
     * because both writes are in the persisted store.
     */
    static boolean recordRevision(KeyValueStore store, String text, long nowMs) {
        if (!appendNote(store, text, nowMs)) return false;
        store.put(GameLabLoop.REVISION_KEY, String.valueOf(nowMs));
        return true;
    }

    private static boolean appendNote(KeyValueStore store, String text, long nowMs) {
        if (store == null || text == null || text.trim().isEmpty()) return false;
        try {
            JSONArray entries;
            try {
                entries = new JSONArray(store.get("notebook.entries", "[]"));
            } catch (Exception corrupt) {
                return false;
            }
            JSONObject note = new JSONObject();
            // Stable note id so principles/evidence can point at this
            // exact observation (principle chain identity).
            // Unique id: same text/millisecond/length after a deletion
            // must never duplicate an earlier note id.
            note.put("id", "n-" + java.util.UUID.randomUUID());
            note.put("text", text.trim());
            note.put("tags", GameLabLoop.NOTE_TAG);
            note.put("created", nowMs);
            entries.put(note);
            store.put("notebook.entries", entries.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
