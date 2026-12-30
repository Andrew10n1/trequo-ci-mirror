package com.pitchcraft.coach;

/**
 * Guided flows (21 Dec 2026): every surface answers "what next?" with
 * one concrete step and a route to it — no dead ends. Pure logic; the
 * UI renders the step and navigates on tap. Steps only describe
 * actions the app already supports; they add no content claim.
 */
final class GuidedFlow {

    static final class Step {
        final String title;
        final String body;
        final String actionLabel;
        final String route; // page id for MainActivity.showPage, or tab id

        Step(String title, String body, String actionLabel, String route) {
            this.title = title; this.body = body;
            this.actionLabel = actionLabel; this.route = route;
        }
    }

    private GuidedFlow() {}

    /** D-Jugend co-trainer: days -> plan -> run -> feedback -> learn. */
    static Step dJugend(boolean hasTrainingDays, boolean trainingToday,
            boolean sessionRunning, boolean allDrillsDone, boolean hasLastEval) {
        if (!hasTrainingDays) {
            return new Step("Nächster Schritt · Next step",
                    "Wähle oben eure Trainingstage. Dann plant Trequo die Woche "
                            + "und die heutige Einheit für dich.",
                    "Trainingstage wählen", "planer");
        }
        if (sessionRunning && allDrillsDone) {
            return new Step("Einheit fertig · Session done",
                    "Alle Drills sind abgehakt. Beende die Einheit und nimm dir "
                            + "zwei Minuten Reflexion: was hat funktioniert?",
                    "Auswerten und reflektieren", "feedback");
        }
        if (sessionRunning) {
            return new Step("Einheit läuft · Session running",
                    "Timer läuft für den aktuellen Drill. Pause, +2 Minuten oder "
                            + "Drill tauschen geht direkt am Drill. Anhören geht auch.",
                    "Zum aktuellen Drill", "planer");
        }
        if (trainingToday) {
            return new Step("Heute ist Training",
                    "Prüfe Kinderzahl, Dauer und Material, dann Start. "
                            + "Vor Ort Sicherheit und Alter prüfen.",
                    "Einheit prüfen und starten", "planer");
        }
        if (!hasLastEval) {
            return new Step("Bis zum nächsten Training",
                    "Hör dir die geplante Einheit an oder lies eine D-Jugend-Lektion. "
                            + "So kommst du vorbereitet auf den Platz.",
                    "Lektionen und Quellen öffnen", "mehr");
        }
        return new Step("Woche im Blick",
                "Letzte Einheit ist ausgewertet. Plane die Woche: Schwerpunkt "
                        + "rotiert pro Trainingstag, Material steht bereit.",
                "Wochenplan ansehen", "planer");
    }

    /** Resources hub: pick a category, then the resource's own next step. */
    static Step resources(int categoryCount, boolean hasQuery) {
        if (hasQuery) {
            return new Step("Suche läuft · Search ready",
                    "Öffne ein Ergebnis in der offiziellen Quelle, dann bring "
                            + "einen Coaching-Punkt zurück in die Analyse oder den Planer.",
                    "Zur Analyse", "analysehome");
        }
        return new Step("Ressourcen nutzen · Use resources",
                categoryCount + " Bereiche: Spiele, Clips, Daten, Statistiken, "
                        + "geführte Analyse. Jede Quelle nennt Tier und nächsten Schritt. "
                        + "Persönliche Nutzung, nicht weiterverbreiten.",
                "Match suchen", "analysehome");
    }

    /** Generic no-dead-end fallback for any route. */
    static Step fallback(String route) {
        if ("learn".equals(route)) {
            return new Step("Weiter lernen", "Öffne die nächste Lektion oder "
                    + "wiederhole eine fällige Karte.", "Zum Lernen", "learn");
        }
        if ("analysehome".equals(route)) {
            return new Step("Match analysieren", "Suche ein Spiel, neu oder alt, "
                    + "und analysiere es geführt in der App.", "Match suchen", "analysehome");
        }
        return new Step("Nächster Schritt", "Zurück zur Übersicht und den "
                + "nächsten Schritt wählen.", "Übersicht", "home");
    }
}
