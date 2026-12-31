package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The default study-match library (Match Study M5, 12 Dec 2026): high-value
 * StatsBomb matches offered by default, each with a guided mission — never a
 * naked list. A match on its own teaches nothing; the mission says what to
 * watch, what to predict before the reveal, and what to check in the data.
 *
 * <p>Every entry was verified live on 12 Dec 2026 against the StatsBomb
 * open-data catalogue itself ({@code data/competitions.json} and the
 * {@code data/matches/<competitionId>/<seasonId>.json} file named in each
 * entry): match id, date, teams, score, stage and {@code match_status
 * "available"} all read from that file, never from memory. That check
 * mattered: the Champions League seasons in open data carry the final only,
 * so famous non-final games (Liverpool 4-0 Barcelona 2019, Barcelona 6-1
 * Paris Saint-Germain 2017) are NOT in the catalogue and are deliberately
 * not listed.
 *
 * <p>Size discipline: no event data is bundled. Bundling eight full matches
 * would add roughly 8 x ~2.5 MB (the per-match size {@link StatsBombRefresh}
 * documents) to the app and to every snapshot push. Instead an entry is
 * catalogue metadata plus a mission (this file, a few KB); the events are
 * fetched on first use through the existing {@link StatsBombRefresh} path
 * (fetch fresh, fail soft to the stored copy, hourly refresh after that).
 * App-size impact is therefore this file only; a fetched match costs its
 * ~2.5 MB on the device only once the coach actually opens it, and the
 * store cap ({@link StatsBombStore#MAX_MATCHES}) still applies.
 *
 * <p>Licence: StatsBomb Public Data User Agreement (non-commercial,
 * attribution) — see {@link StatsBombCatalogue#LICENCE}. Pure Java, no
 * Android classes, unit-tested directly.
 */
final class MatchLibrary {

    /** One library match: verified catalogue identity plus its guided mission. */
    static final class Entry {
        final long matchId;
        final int competitionId;
        final int seasonId;
        final String competition;
        final String season;
        final String stage;
        final String date;
        final String homeTeam;
        final String awayTeam;
        final int homeScore;
        final int awayScore;
        /** The side the mission studies first (the coach can still read both). */
        final String focusTeam;
        /** One line: why this match earns its place. */
        final String why;
        /** Guided mission: what to watch before pressing play. */
        final String watch;
        /** Guided mission: the prediction to commit to at the freeze points. */
        final String predict;
        /** Guided mission: what to check in the data after the reveal. */
        final String check;
        /** Worked example first: one moment read for the coach before they try. */
        final String workedExample;

        Entry(long matchId, int competitionId, int seasonId, String competition,
              String season, String stage, String date, String homeTeam, String awayTeam,
              int homeScore, int awayScore, String focusTeam, String why,
              String watch, String predict, String check, String workedExample) {
            this.matchId = matchId;
            this.competitionId = competitionId;
            this.seasonId = seasonId;
            this.competition = competition;
            this.season = season;
            this.stage = stage;
            this.date = date;
            this.homeTeam = homeTeam;
            this.awayTeam = awayTeam;
            this.homeScore = homeScore;
            this.awayScore = awayScore;
            this.focusTeam = focusTeam;
            this.why = why;
            this.watch = watch;
            this.predict = predict;
            this.check = check;
            this.workedExample = workedExample;
        }

        String title() {
            return homeTeam + " v " + awayTeam;
        }

        String label() {
            return competition + " " + season + ", " + stage + " · " + date
                    + " · " + homeScore + "-" + awayScore;
        }

        /** The catalogue file this entry was verified against. */
        String cataloguePath() {
            return "data/matches/" + competitionId + "/" + seasonId + ".json";
        }

        /** Mission text as shown on the card: watch, predict, check. */
        String missionLine() {
            return "Watch: " + watch + " Predict: " + predict + " Check: " + check;
        }

        // Exhibit room, DE whole: display-only German for every
        // library mission. Stored EN fields above stay byte-identical
        // (evidence, grading and fetch identity read them); only the
        // plaque words change with language. Unknown id falls back
        // to the authored EN rather than inventing a translation.
        private String[] germanMission() {
            switch ((int) matchId) {
                case 3869685L:
                    return new String[] {
                        "Das Finale, das zweimal kippte: Kontrolle, dann Chaos, dann Nerven.",
                        "Wie Argentinien die Mitte sch\u00fctzt, w\u00e4hrend Messi zwischen den Linien frei bleibt.",
                        "Bei jedem Stopp vor einem Schuss: Woher kommt die Gefahr \u2014 links, Mitte oder rechts?",
                        "Vergleiche danach die Schusskarte mit deinen Gefahrenrufen: Kamen die Chancen von dort, wohin du gezeigt hast?",
                        "Beispiel: Lies das erste Tor auf dem Feld zur\u00fcck \u2014 der Elfmeter kam aus einem Lauf in den Strafraum, nicht aus Dauerdruck. Gefahr kann ein Lauf sein, nicht zehn P\u00e4sse.",
                    };
                case 3943043L:
                    return new String[] {
                        "Positionsspiel mit Fl\u00fcgelspielern, die wirklich au\u00dfen gehen \u2014 die moderne Vorlage.",
                        "Wie Spaniens Au\u00dfenspieler die Au\u00dfenverteidiger binden, damit die Halbr\u00e4ume aufgehen.",
                        "Stopp vor einer Chance: Ist die n\u00e4chste Aktion R\u00fcckpass, Flanke oder Schuss?",
                        "Pr\u00fcfe die Passkarte: Wie viele spanische P\u00e4sse enden in den Halbr\u00e4umen, die du vorhergesagt hast?",
                        "Beispiel: Spaniens erstes Tor ist ein Fl\u00fcgelspieler, der au\u00dfen annimmt, dann der R\u00fcckpass \u2014 erst Breite, dann Gefahr. Suche diese Reihenfolge.",
                    };
                case 3906390L:
                    return new String[] {
                        "Ein 1:0-Finale, gewonnen durch Kontrolle: eine F\u00fchrung sch\u00fctzen, ohne sich einzuigeln.",
                        "Was Spanien in den f\u00fcnf Minuten nach dem Tor tut \u2014 pressen, Ball halten oder fallen lassen?",
                        "Bei jedem Stopp: Beschleunigt das n\u00e4chste Ereignis das Spiel oder bremst es?",
                        "Pr\u00fcfe die Zeitb\u00e4nder: Wo h\u00e4uften sich Englands Sch\u00fcsse, und hat Spaniens Kontrolle sie wirklich begrenzt?",
                        "Beispiel: Eine Ein-Tor-F\u00fchrung ist ein Spielstand, kein Ergebnis \u2014 beobachte Spaniens ersten Ballbesitz nach dem Tor und benenne seine Absicht.",
                    };
                case 18236L:
                    return new String[] {
                        "Guardiolas Barcelona auf dem H\u00f6hepunkt \u2014 die Referenz f\u00fcr positionelle Dominanz.",
                        "Wo Messi steht, wenn Barcelona aufbaut, und wen das aus der Position zieht.",
                        "Stopp vor einem Schuss: Welcher Barcelona-Spieler ist frei, und warum ist er frei?",
                        "Pr\u00fcfe das Passnetz: Ist der freie Mann, den du genannt hast, wirklich die Drehscheibe, die die Daten zeigen?",
                        "Beispiel: Die falsche Neun ist keine Position, sie ist eine Frage \u2014 frage bei jedem Stopp, wer sie beantworten muss.",
                    };
                case 2302764L:
                    return new String[] {
                        "Istanbul: 0:3 zur Halbzeit, in sechs Minuten ausgeglichen \u2014 Spielstand als Waffe.",
                        "Was sich an Liverpools Form und Risiko nach der Halbzeit \u00e4ndert.",
                        "Stopp vor jeder Chance in der zweiten Halbzeit: Druck, Standardsituation oder ein durch Druck erzwungener Fehler?",
                        "Pr\u00fcfe die Schuss-Zeitlinie: Wie gedr\u00e4ngt war die Aufholjagd, und was hat Milan aufgeh\u00f6rt zu tun?",
                        "Beispiel: Aufholjagden sind selten eine \u00c4nderung \u2014 z\u00e4hle die \u00c4nderungen (Form, Tempo, Risiko) vor dem ersten Anschlusstor.",
                    };
                case 18240L:
                    return new String[] {
                        "Klopps Dortmund gegen Heynckes' Bayern: Pressing gegen Kontrolle, beide in voller St\u00e4rke.",
                        "Wann Dortmund zum Pressen springt und wann es h\u00e4lt \u2014 was ist der Ausl\u00f6ser?",
                        "Stopp vor einem Ballgewinn: Wurde das Pressing durch eine schlechte Annahme, einen R\u00fcckpass oder die Seitenlinie ausgel\u00f6st?",
                        "Pr\u00fcfe die Pressing-Hitze: Wo hat Dortmund wirklich gewonnen, verglichen mit deiner Ausl\u00f6ser-Vorhersage?",
                        "Beispiel: Ein Pressing ist eine Falle mit Ausl\u00f6ser \u2014 benenne den Ausl\u00f6ser laut, bevor der Stopp endet.",
                    };
                case 22912L:
                    return new String[] {
                        "Ein fr\u00fcher Elfmeter, dann Spielverwaltung: Wie Klopps Liverpool ein Finale schloss.",
                        "Wie Liverpool eine F\u00fchrung verteidigt, ohne Tottenham das Spiel zu geben, das es will.",
                        "Stopp vor einer Tottenham-Chance: Hat Liverpool sie nach au\u00dfen gezwungen, oder brach Tottenham durch die Mitte?",
                        "Pr\u00fcfe die Schusskarte: Waren Tottenhams Chancen die Art, die Liverpool gern zugesteht?",
                        "Beispiel: Eine F\u00fchrung verteidigen hei\u00dft w\u00e4hlen, welche Chancen du zul\u00e4sst \u2014 beurteile die Chancen, nicht nur die Zahl.",
                    };
                case 18244L:
                    return new String[] {
                        "Ein Finale zweier Halbzeiten: Juventus presst, Real Madrid passt sich an und zieht davon.",
                        "Was Real Madrid nach der Halbzeit \u00e4ndert \u2014 Positionen, Tempo oder Risiko?",
                        "Stopp vor einer Chance in der zweiten Halbzeit: Kommt die Gefahr aus Flanke, R\u00fcckpass oder Konter?",
                        "Pr\u00fcfe die B\u00e4nder: Wann kippte die Schusszahl, und passt das zu der \u00c4nderung, die du gesehen hast?",
                        "Beispiel: Halbzeit-Anpassungen zeigen sich in den Daten, bevor sie auf der Anzeigetafel stehen \u2014 finde die Minute, in der das Muster wechselt.",
                    };
                default:
                    return null;
            }
        }

        String displayWhy(boolean german) {
            String[] de = german ? germanMission() : null;
            return de == null ? why : de[0];
        }

        String displayWatch(boolean german) {
            String[] de = german ? germanMission() : null;
            return de == null ? watch : de[1];
        }

        String displayPredict(boolean german) {
            String[] de = german ? germanMission() : null;
            return de == null ? predict : de[2];
        }

        String displayCheck(boolean german) {
            String[] de = german ? germanMission() : null;
            return de == null ? check : de[3];
        }

        String displayWorkedExample(boolean german) {
            String[] de = german ? germanMission() : null;
            return de == null ? workedExample : de[4];
        }

        String missionLine(boolean german) {
            if (!german) return missionLine();
            return "Beobachten: " + displayWatch(true)
                    + " Vorhersagen: " + displayPredict(true)
                    + " Pr\u00fcfen: " + displayCheck(true);
        }

        /** Plaque caption, DE whole; EN delegates byte-identical. */
        String label(boolean german) {
            if (!german) return label();
            String comp = competition
                    .replace("Women's World Cup", "Frauen-Weltmeisterschaft")
                    .replace("FIFA World Cup", "FIFA-Weltmeisterschaft")
                    .replace("UEFA Euro", "UEFA-Europameisterschaft")
                    .replace("Champions League", "Champions League");
            String st = "Final".equals(stage) ? "Finale" : stage;
            return comp + " " + season + ", " + st + " \u00b7 " + date
                    + " \u00b7 " + homeScore + "-" + awayScore;
        }

        /**
         * The stored-match shell the fetch-on-first-use path fills: verified
         * metadata, no events yet. {@link StatsBombRefresh#refreshSync} keeps
         * this metadata and replaces the events with the fetched file, so the
         * first open is the same code path as every later refresh.
         */
        StatsBombStore.Match toStoredMatch() {
            StatsBombStore.Match m = new StatsBombStore.Match();
            m.id = matchId;
            m.date = date;
            m.competition = competition;
            m.season = season;
            m.stage = stage;
            m.homeTeam = homeTeam;
            m.awayTeam = awayTeam;
            m.homeScore = homeScore;
            m.awayScore = awayScore;
            m.sample = false;
            m.totalEvents = 0;
            return m;
        }

        /** The study session for this entry once its data is stored. */
        StudySession toSession() {
            StudySession s = new StudySession();
            s.statsBombMatchId = matchId;
            s.homeTeam = homeTeam;
            s.awayTeam = awayTeam;
            s.focusTeam = focusTeam;
            s.id = String.valueOf(matchId);
            return s;
        }
    }

    private static final List<Entry> ALL = new ArrayList<>();

    static {
        // Verified 12 Dec 2026 in data/matches/43/106.json: Final, available.
        ALL.add(new Entry(3869685L, 43, 106, "FIFA World Cup", "2022", "Final",
                "2022-12-18", "Argentina", "France", 3, 3, "Argentina",
                "The final that swung twice: control, then chaos, then nerve.",
                "How Argentina protect the middle while Messi stays free between the lines.",
                "At each freeze before a shot: where is the danger coming from — left, centre or right?",
                "Afterwards, compare the shot map with your danger calls: did the chances come from where you pointed?",
                "Worked example: read the first goal back on the pitch — the penalty came from a run into the box, not from sustained pressure. Danger can be one run, not ten passes."));
        // Verified 12 Dec 2026 in data/matches/55/282.json: Final, available.
        ALL.add(new Entry(3943043L, 55, 282, "UEFA Euro", "2024", "Final",
                "2024-07-14", "Spain", "England", 2, 1, "Spain",
                "Positional play with wingers who actually go outside — the modern template.",
                "How Spain's wide players pin the full-backs so the half-spaces open.",
                "Freeze before a chance: is the next action a cutback, a cross or a shot?",
                "Check the pass map: how many Spain passes end in the half-spaces you predicted?",
                "Worked example: Spain's first goal is a winger receiving wide, then the cutback — width first, danger second. Look for that order."));
        // Verified 12 Dec 2026 in data/matches/72/107.json: Final, available.
        ALL.add(new Entry(3906390L, 72, 107, "Women's World Cup", "2023", "Final",
                "2023-08-20", "Spain Women's", "England Women's", 1, 0, "Spain Women's",
                "A 1-0 final won by control: how a lead is protected without sitting in.",
                "What Spain do in the five minutes after scoring — press, keep the ball, or drop?",
                "At each freeze: does the next event speed the game up or slow it down?",
                "Check the timeline bands: where did England's shots cluster, and did Spain's control actually limit them?",
                "Worked example: a one-goal lead is a game state, not a scoreline — watch the first Spain possession after the goal and name its intention."));
        // Verified 12 Dec 2026 in data/matches/16/22.json: Final, available.
        ALL.add(new Entry(18236L, 16, 22, "Champions League", "2010/2011", "Final",
                "2011-05-28", "Barcelona", "Manchester United", 3, 1, "Barcelona",
                "Guardiola's Barcelona at their peak — the reference for positional dominance.",
                "Where Messi stands when Barcelona build up, and who that drags out of position.",
                "Freeze before a shot: which Barcelona player is free, and why is he free?",
                "Check the pass network: is the free man you named actually the hub the data shows?",
                "Worked example: the false nine is not a position, it is a question — every freeze, ask who has to answer it."));
        // Verified 12 Dec 2026 in data/matches/16/37.json: Final, available.
        ALL.add(new Entry(2302764L, 16, 37, "Champions League", "2004/2005", "Final",
                "2005-05-25", "AC Milan", "Liverpool", 3, 3, "Liverpool",
                "Istanbul: 3-0 down at half-time, level in six minutes — game state as a weapon.",
                "What changes in Liverpool's shape and risk after half-time.",
                "Freeze before each second-half chance: is this pressure, a set piece, or a mistake forced by pressure?",
                "Check the shot timeline: how compressed was the comeback, and what did Milan stop doing?",
                "Worked example: comebacks are rarely one change — count the changes (shape, tempo, risk) before the first goal back."));
        // Verified 12 Dec 2026 in data/matches/16/24.json: Final, available.
        ALL.add(new Entry(18240L, 16, 24, "Champions League", "2012/2013", "Final",
                "2013-05-25", "Borussia Dortmund", "Bayern Munich", 1, 2, "Borussia Dortmund",
                "Klopp's Dortmund against Heynckes' Bayern: pressing against control, both at full power.",
                "When Dortmund jump to press and when they hold — what is the trigger?",
                "Freeze before a turnover: was the press triggered by a bad touch, a back pass, or the touchline?",
                "Check the pressing heat: where did Dortmund actually win it, versus where you called the trigger?",
                "Worked example: a press is a trap with a trigger — name the trigger out loud before the freeze ends."));
        // Verified 12 Dec 2026 in data/matches/16/4.json: Final, available.
        ALL.add(new Entry(22912L, 16, 4, "Champions League", "2018/2019", "Final",
                "2019-06-01", "Tottenham Hotspur", "Liverpool", 0, 2, "Liverpool",
                "An early penalty, then game management: how Klopp's Liverpool closed a final out.",
                "How Liverpool defend a lead without giving Tottenham the game they want.",
                "Freeze before a Tottenham chance: did Liverpool force it wide, or did Tottenham break through the middle?",
                "Check the shot map: were Tottenham's chances the kind Liverpool are happy to concede?",
                "Worked example: defending a lead is choosing which chances to allow — judge the chances, not just the count."));
        // Verified 12 Dec 2026 in data/matches/16/2.json: Final, available.
        ALL.add(new Entry(18244L, 16, 2, "Champions League", "2016/2017", "Final",
                "2017-06-03", "Juventus", "Real Madrid", 1, 4, "Real Madrid",
                "A final of two halves: Juventus press, Real Madrid adjust and run away with it.",
                "What Real Madrid change after half-time — positions, tempo, or risk?",
                "Freeze before a second-half chance: is the danger from a cross, a cutback or a counter?",
                "Check the bands: when did the shot count flip, and does it match the change you spotted?",
                "Worked example: half-time adjustments show in the data before they show on the scoreboard — find the minute the pattern changes."));
    }

    private MatchLibrary() {
    }

    /** Every library entry, in teaching order. Never null, never the live list. */
    static List<Entry> all() {
        return Collections.unmodifiableList(new ArrayList<>(ALL));
    }

    static Entry byMatchId(long matchId) {
        for (Entry e : ALL) if (e.matchId == matchId) return e;
        return null;
    }

    static boolean isLibraryMatch(long matchId) {
        return byMatchId(matchId) != null;
    }
}
