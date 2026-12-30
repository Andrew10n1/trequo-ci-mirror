package com.pitchcraft.coach;

/**
 * German display copy for the 12 diagnostic items (Lane C, 26 Dec 2026).
 * Display only: id, kind, canonical theme and option scores are copied from
 * the English item, so scoring, storage and planner seeding never see a
 * translated key. An unknown id falls back to the English item; the guard
 * test fails if any authored item lacks German copy, so the fallback can
 * never silently ship for a known item.
 */
final class DiagnosticMissionGerman {

    private DiagnosticMissionGerman() {
    }

    static DiagnosticMission.Item copy(DiagnosticMission.Item item) {
        switch (item.id) {
            case "diag-press-trigger":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: ein Pressing ist eine Falle, keine Jagd. Achte auf den Moment, in dem " +
                                "die Optionen des Ballführers schrumpfen — das ist der Auslöser, nicht der " +
                                "erste Pass." ,
                                "Hypothetische Szene: Du verteidigst in einem 4-4-2-Mittelblock. Ihr rechter " +
                                "Innenverteidiger hat den Ball, blickt zum eigenen Tor und spielt einen " +
                                "langsamen, springenden Pass zu seinem Außenverteidiger, der ihn mit dem Rücken " +
                                "zur Seitenlinie annehmen muss." ,
                                "Lege dich auf deine Deutung fest: Was macht dein Team bei diesem Pass?",
                                "Musterdeutung: der springende Pass zu einem an der Seitenlinie festgesetzten " +
                                "Außenverteidiger ist der Auslöser — der nahe Stürmer läuft im Bogen an, um den " +
                                "Rückpass zu blockieren, der Flügelspieler springt heraus, das Mittelfeld " +
                                "schließt die innere Bahn." ,
                                                new DiagnosticMission.Option(
                                "Springt als Einheit heraus: Der Stürmer läuft im Bogen an, um den Rückpass " +
                                "abzuschirmen, der Flügelspieler presst den Außenverteidiger, der nahe " +
                                "Mittelfeldspieler schließt die innere Bahn" , item.options[0].score, "",
                                "Das ist die Falle in Aktion: Die Seitenlinie ist ein zusätzlicher Verteidiger, " +
                                "der Rückpass ist abgeschirmt, und die einzige freie Bahn führt in dein " +
                                "Mittelfeld." ),
                                                new DiagnosticMission.Option(
                                "Halte den Block und lass ihn den Ball haben — hoch zu pressen riskiert, " +
                                "überspielt zu werden" , item.options[1].score, "",
                                "Vertretbare Vorsicht, aber sie verschwendet den einen Moment, in dem seine " +
                                "Optionen am kleinsten waren. Ein Auslöser, den du nie nutzt, ist nur eine " +
                                "Formation." ),
                                                new DiagnosticMission.Option(
                                "Schicke den nächsten Stürmer so schnell wie möglich geradeaus auf den " +
                                "Außenverteidiger sprinten" , item.options[2].score,
                                "Pressing = auf den Ball zulaufen",
                                "Geradeaus-Tempo öffnet den Rückpass und die innere Bahn. Der Bogen des " +
                                "Anlaufens zählt mehr als sein Tempo — du presst, um Optionen zu nehmen, nicht " +
                                "um als Erster anzukommen." ),
                                                new DiagnosticMission.Option(
                                "Falle fünf Meter zurück, um den Raum hinter der Abwehr zu schützen"
                                , item.options[3].score, "Sicherheit zuerst, immer",
                                "Zurückzufallen lädt sie ein, vorzurücken und mit Zeit aufzubauen. Das Risiko " +
                                "lag hier bei ihnen: ein springender Pass, Rücken zur Linie, kein Blick nach " +
                                "vorn." ));
            case "diag-xg-read":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Sage voraus, bevor du aufdeckst. xG bewertet die Chance, bevor der " +
                                "Schuss abgegeben wird — Position und Situation, nicht der Abschluss. Lege dich " +
                                "fest, was die Zahl aussagt, und prüfe dann." ,
                                "Hypothetische Zahlen: Team A beendete ein Spiel mit 2.4 xG und verlor 0–1. " +
                                "Team B traf aus seiner einzigen Großchance (insgesamt 0.35 xG)." ,
                                "Was ist die ehrliche Deutung dieses Spiels?",
                                "Musterdeutung: A erarbeitete sich Chancen im Wert von etwa zwei bis drei Toren " +
                                "und traf nicht; B erarbeitete sich wenig und nutzte es. Ein Spiel mit " +
                                "Abschlussvarianz — der Prozess sprach für A." ,
                                                new DiagnosticMission.Option(
                                "Die Chancenerarbeitung von A war stark, und ihr Abschluss (oder das " +
                                "Torwartspiel von B) entschied es; über eine Saison gewinnt man mit 2.4 xG die " +
                                "meisten solcher Spiele" , item.options[0].score, "",
                                "Genau dafür ist xG da: den wiederholbaren Prozess (Chancen erarbeiten) vom " +
                                "zufälligen Ergebnis (ob sie heute hineingingen) zu trennen." ),
                                                new DiagnosticMission.Option(
                                "B war die bessere Mannschaft — die Anzeigetafel ist die einzige Statistik, die zählt"
                                , item.options[1].score, "",
                                "Die Anzeigetafel entscheidet über die Punkte, und B hat sie sich verdient. " +
                                "Aber als Hinweis darauf, wer nächste Woche besser spielt, ist sie der " +
                                "schwächste Beleg auf der Seite." ),
                                                new DiagnosticMission.Option(
                                "A hätte gewinnen müssen, also war das Ergebnis unfair, und xG beweist es"
                                , item.options[2].score, "xG als Urteil über Verdientheit",
                                "xG bewertet Chancen; es vergibt keine moralischen Siege. Mannschaften mit 2.4 " +
                                "xG verlieren trotzdem manchmal — das ist in der Zahl angelegt, kein Fehler in " +
                                "ihr." ),
                                                new DiagnosticMission.Option(
                                "Die Stürmer von A sind einfach schlechte Abschlussspieler und sollten ersetzt werden"
                                , item.options[3].score, "Ein Spiel, ein Schluss",
                                "Ein Spiel kann Abschlussqualität nicht von Varianz trennen. Beurteile den " +
                                "Abschluss über Dutzende Chancen, und selbst dann ist die Streuung groß." ));
            case "diag-overload":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Zähle die Spieler in der Zone, nicht die Trikots auf dem Platz. Wo " +
                                "ist der freie Mann, und wer ist gebunden, sodass er nicht helfen kann?" ,
                                "Hypothetische Szene: Im Spielaufbau gegen ein 4-4-2 fächern deine beiden " +
                                "Innenverteidiger breit auf, dein Sechser fällt zwischen sie zurück, und ihre " +
                                "beiden Stürmer bleiben eng und schirmen den Sechser ab. Deine Außenverteidiger " +
                                "halten die Seitenlinien." , "Wo ist dein freier Mann?",
                                "Musterdeutung: 3 gegen 2 in der ersten Linie — ein Innenverteidiger ist frei, " +
                                "den Ball nach vorn zu tragen, bis ein Stürmer oder Flügelspieler sich " +
                                "festlegt, was dann den Außenverteidiger oder Sechser freimacht." ,
                                                new DiagnosticMission.Option(
                                "Ein Innenverteidiger: Es steht 3 gegen 2 gegen ihre Stürmer, also kann er nach " +
                                "vorn tragen, bis jemand herausspringt" , item.options[0].score, "",
                                "Die Zone zu zählen ist die ganze Fähigkeit: Drei gegen zwei heißt, der freie " +
                                "Mann existiert, bevor sich jemand bewegt — das Tragen zwingt ihnen die nächste " +
                                "Entscheidung auf." ),
                                                new DiagnosticMission.Option(
                                "Der Sechser — er ist zwischen den Innenverteidigern, also muss er frei sein"
                                , item.options[1].score, "Position = freier Mann",
                                "Er wird von beiden Stürmern abgeschirmt; zwischen die Innenverteidiger " +
                                "zurückzufallen machte die Innenverteidiger frei, nicht ihn. Frei ist eine " +
                                "Beziehung, keine Position." ),
                                                new DiagnosticMission.Option(
                                "Niemand — ein 4-4-2-Pressing gleicht immer aus", item.options[2].score,
                                "Formationen gleichen Formationen aus",
                                "Formationen gleichen sich nur aus, wo Spieler tatsächlich stehen. Ihre Stürmer " +
                                "entschieden sich für Abschirmen statt Pressen, und diese Entscheidung schenkte " +
                                "dir den freien Mann." ),
                                                new DiagnosticMission.Option(
                                "Ein Außenverteidiger, weil er am breitesten steht", item.options[3].score, "",
                                "Er wird frei, sobald ihr Flügelspieler zum balltragenden Innenverteidiger " +
                                "herausspringt — der Zweite in der Kette. Der erste freie Mann ist der " +
                                "Innenverteidiger." ));
            case "diag-session-goal":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Eine Einheit ist eine Idee, die unter steigendem Druck geübt wird, " +
                                "keine Tour durch Themen. Beurteile den Plan danach, ob jeder Teil demselben " +
                                "Verhalten dient." ,
                                "Hypothetischer Plan: 60 Minuten, um das Pressing zu verbessern. 10 Min. " +
                                "Aufwärmen mit Ball, 15 Min. Pressingmuster ohne Gegner, 20 Min. 8 gegen 8, " +
                                "wobei ein Ballgewinn im letzten Drittel doppelt zählt, 15 Min. freies Spiel " +
                                "mit derselben Wertungsregel." ,
                                "Lege dich auf dein Urteil fest: Was ist die größte Stärke dieses Plans?",
                                "Musterdeutung: Ein Verhalten (pressen, um hoch zu gewinnen) zieht sich durch " +
                                "jeden Block, und die Wertungsregel lässt das Spiel selbst es trainieren — " +
                                "Gegnerdruck und Konsequenz steigen, während die Idee fest bleibt." ,
                                                new DiagnosticMission.Option(
                                "Eine Idee durchgehend, mit Block für Block steigendem Gegnerdruck und " +
                                "steigender Konsequenz — die Wertungsregel trainiert das Verhalten im Spiel"
                                , item.options[0].score, "",
                                "Das ist Trainingsgestaltung: Die Regel (doppelter Wert für einen hohen " +
                                "Ballgewinn) lehrt weiter, wenn du aufhörst zu reden." ),
                                                new DiagnosticMission.Option(
                                "Sie deckt Fitness, Technik und Taktik in einer Stunde ab", item.options[1].score,
                                "Abdeckung = Qualität",
                                "Alles abzudecken lehrt nichts zweimal. Der Plan ist gerade deshalb gut, weil " +
                                "er sich weigert abzudecken — ein Verhalten, wiederholt unter Druck." ),
                                                new DiagnosticMission.Option(
                                "Die Muster ohne Gegner lassen die Spieler die Bewegungen zuerst einprägen"
                                , item.options[2].score, "",
                                "Nützlich als Bild der Formation, aber das Lernen lebt in den Blöcken mit " +
                                "Gegner. Muster ohne Entscheidung proben Choreografie, kein Pressing." ),
                                                new DiagnosticMission.Option(
                                "Sechzig Minuten ist die ideale Einheitenlänge", item.options[3].score,
                                "Der Rahmen ist der Inhalt",
                                "Länge ist Logistik. Dieselbe Stunde mit vier unverbundenen Themen würde " +
                                "weniger lehren als dreißig fokussierte Minuten." ));
            case "diag-counterpress":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Die Sekunden nach einem Verlust sind eine Entscheidung, kein Reflex. " +
                                "Zähle deine Anzahl rund um den Ball und deine Restverteidigung dahinter, bevor " +
                                "du wählst." ,
                                "Hypothetische Szene: Dein Flügelspieler verliert den Ball nahe ihrer Eckfahne. " +
                                "Du hast vier Spieler innerhalb von zehn Metern um den Ball; hinter ihnen " +
                                "stehen zwei Innenverteidiger und ein Sechser ihren beiden Stürmern gegenüber. " +
                                "Es ist die 20. Minute, 0–0." , "Gegenpressing oder zurückfallen?",
                                "Musterdeutung: Gegenpressing — Anzahl rund um den Ball plus eine " +
                                "3-gegen-2-Restverteidigung ist genau der Moment für die Fünf-Sekunden-Jagd; " +
                                "die Seitenlinie verkleinert ihre Fluchtwege." ,
                                                new DiagnosticMission.Option(
                                "Hartes Gegenpressing für fünf Sekunden: Anzahl rund um den Ball, Seitenlinie " +
                                "als Verteidiger, Restverteidigung weiterhin 3 gegen 2" , item.options[0].score, "",
                                "Beide Bedingungen sind erfüllt — lokale Überzahl und Absicherung dahinter. " +
                                "Diese Kombination, nicht Mut, macht die Jagd vernünftig." ),
                                                new DiagnosticMission.Option(
                                "Falle sofort in einen Mittelblock zurück — ihn so hoch zu verlieren heißt, du " +
                                "bist exponiert" , item.options[1].score, "Verlust = Rückzug",
                                "Exponiertsein hängt von der Anzahl hinter dem Ball ab, und deine ist in " +
                                "Ordnung. Hier zurückzuweichen schenkt ihnen den Umschaltmoment, für dessen " +
                                "Gewinn du aufgestellt warst." ),
                                                new DiagnosticMission.Option(
                                "Ein Spieler presst, der Rest erholt sich — ein Kompromiss", item.options[2].score, "",
                                "Sicherer, aber ein einsamer Presser wird umspielt, und der Moment stirbt. " +
                                "Gegenpressing ist kollektiv oder es ist Dekoration." ),
                                                new DiagnosticMission.Option("Foul sofort, um den Konter zu stoppen"
                                , item.options[3].score, "Das taktische Foul als Standard",
                                "Ein Foul nahe ihrer Eckfahne kauft eine Verwarnung, um einen Konter zu " +
                                "stoppen, den deine Struktur bereits abdeckt. Heb es dir für den Moment auf, in " +
                                "dem die Restverteidigung wirklich überspielt ist." ));
            case "diag-rest-defence":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Lies das Bild hinter dem Ball. Restverteidigung ist, wer schon für " +
                                "den Verlust positioniert ist, der noch nicht passiert ist." ,
                                "Hypothetische Szene: Du greifst über rechts an. Beide Außenverteidiger sind im " +
                                "letzten Drittel, beide zentralen Mittelfeldspieler stehen am Rand ihres " +
                                "Strafraums, und deine beiden Innenverteidiger stehen auf Höhe der Mittellinie, " +
                                "25 Meter auseinander gefächert. Ihr Stürmer wartet zwischen ihnen." ,
                                "Was ist die Gefahr in diesem Bild?",
                                "Musterdeutung: Eine 2-gegen-1-Restverteidigung mit gefächertem Paar — ein " +
                                "Klärungsball in den Kanal zwischen den Innenverteidigern, und ihr Stürmer " +
                                "läuft ohne Absicherung und ohne Verzögerung aufs Tor zu." ,
                                                new DiagnosticMission.Option(
                                "Die Restverteidigung steht 2 gegen 1 und ist gefächert: Ein Klärungsball " +
                                "zwischen die Innenverteidiger bringt ihren Stürmer durch, ohne dass jemand ihn " +
                                "verzögern kann" , item.options[0].score, "",
                                "Du hast hinter dem Ball gelesen — das ist die Gewohnheit. Angriffszahlen sind " +
                                "nur frei, wenn die Struktur hinter ihnen einen Verlust übersteht." ),
                                                new DiagnosticMission.Option(
                                "Nichts — Zahlen nach vorn zu schicken ist, wie du triffst", item.options[1].score,
                                "Jetzt angreifen, später sorgen",
                                "Einsatz ist richtig; unversicherter Einsatz ist es nicht. Ein " +
                                "Mittelfeldspieler, der hält, oder ein Außenverteidiger, der einrückt, kostet " +
                                "wenig Angriff und beseitigt die Katastrophe." ),
                                                new DiagnosticMission.Option(
                                "Die Innenverteidiger stehen zu hoch — Verteidiger sollten nahe am eigenen " +
                                "Strafraum bleiben" , item.options[2].score, "",
                                "Die Höhe selbst ist in Ordnung und hält die Mannschaft kompakt. Das Problem " +
                                "ist die Fächerung und der fehlende dritte Mann, nicht die Position der Linie." ),
                                                new DiagnosticMission.Option(
                                "Der Flügelspieler sollte früher flanken, bevor sich die Abwehr stellt"
                                , item.options[3].score, "Nur den Ball beobachten",
                                "Das mag sogar stimmen, aber es ist nicht die strukturelle Gefahr. Spieldeutung " +
                                "beginnt mit dem Bild, in dem der Ball nicht ist." ));
            case "diag-ppda":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Sage voraus, dann decke auf. PPDA zählt, wie viele Pässe du zulässt, " +
                                "bevor eine Defensivaktion erfolgt — niedriger bedeutet, du greifst früher an. " +
                                "Für sich allein sagt es nichts darüber, ob das Pressing funktioniert hat." ,
                                "Hypothetische Zahlen: Über zehn Spiele liegt der PPDA von Team C bei 7.1 " +
                                "(unter den niedrigsten der Liga), aber sie kassieren die meisten Schüsse der " +
                                "Liga aus Kontern, nachdem ihr Pressing überspielt wurde." ,
                                "Was sagt dir diese Kombination?",
                                "Musterdeutung: C presst oft und früh (niedriger PPDA), aber das Pressing wird " +
                                "durchgespielt — Intensität ohne Kompaktheit dahinter. Die Zahl maß den " +
                                "Appetit, nicht den Erfolg." ,
                                                new DiagnosticMission.Option(
                                "Sie gehen früh und oft drauf, aber das Pressing wird zu leicht überspielt — " +
                                "Intensität ist nicht dasselbe wie Wirksamkeit" , item.options[0].score, "",
                                "Zwei Zahlen, eine Geschichte: PPDA für den Appetit, kassierte Konter für das " +
                                "Ergebnis. Jede allein zu lesen, hätte gelogen." ),
                                                new DiagnosticMission.Option(
                                "Sie sind das beste Pressingteam der Liga — der niedrigste PPDA gewinnt"
                                , item.options[1].score, "Eine Kennzahl als Ligatabelle",
                                "PPDA belohnt Jagen. Ein Team kann ihn anführen, indem es auf alles sprintet " +
                                "und dabei auseinandergenommen wird — was ungefähr das ist, was die zweite Zahl " +
                                "beschreibt." ),
                                                new DiagnosticMission.Option(
                                "PPDA ist nutzlos und sollte ignoriert werden", item.options[2].score, "",
                                "Die Kennzahl maß genau das, was sie abbilden soll — wie früh sie draufgehen. " +
                                "Der Fehler ist, von einer Zahl eine Antwort auf eine zweiteilige Frage zu " +
                                "verlangen." ),
                                                new DiagnosticMission.Option(
                                "Sie sollten noch härter pressen, um die Konter zu beheben", item.options[3].score,
                                "Mehr von der Ursache als Heilmittel",
                                "Wenn das Pressing überspielt wird, weil die Linien dahinter gedehnt sind, " +
                                "dehnt mehr Sprinten sie noch weiter. Die Lösung ist Kompaktheit und Auslöser, " +
                                "nicht Einsatz." ));
            case "diag-xt-read":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Sage voraus, dann decke auf. xT (expected threat, erwartete " +
                                "Bedrohung) bewertet einen Pass danach, wie stark er die Wahrscheinlichkeit " +
                                "erhöht, in den nächsten Aktionen ein Tor zu erzielen — den Ball in eine " +
                                "gefährlichere Zone zu bringen, nicht nur nach vorne." ,
                                "Hypothetische Zahlen: Zwei Mittelfeldspieler bringen jeweils 60 Pässe an. Die " +
                                "Pässe von D gewinnen insgesamt +0.18 xT; die von E gewinnen +0.02, obwohl die " +
                                "Passquote von E höher ist (94% gegenüber 88%)." , "Was ist die ehrliche Deutung?",
                                "Musterdeutung: Das Passspiel von D bringt das Team weit öfter in gefährliche " +
                                "Zonen; das von E ist sicherer und steriler. Die Passquote misst, den Ball " +
                                "nicht zu verlieren — xT misst, was der Ball bewirkt hat." ,
                                                new DiagnosticMission.Option(
                                "D bringt den Angriff viel stärker voran; E hält den Ball, ohne zu bedrohen — " +
                                "unterschiedliche Aufgaben, und die Zahlen zeigen, welche welche ist"
                                , item.options[0].score, "",
                                "Das sind die beiden Blickwinkel im Zusammenspiel: Sicherheit (Passquote) " +
                                "gegenüber Progression (xT). Ein Mittelfeld braucht beides, aber es ist nicht " +
                                "derselbe Spielertyp." ),
                                                new DiagnosticMission.Option(
                                "E ist besser — 94% Passquote schlägt 88%", item.options[1].score,
                                "Passquote als Qualität",
                                "Ein Querpass zu einem gedeckten Mitspieler kommt an und verändert nichts. " +
                                "Passquote ohne Ort ist Buchhaltung, keine Bewertung." ),
                                                new DiagnosticMission.Option(
                                "D ist leichtsinnig und sollte aus der Mannschaft fliegen", item.options[2].score,
                                "Risiko als Fehler gelesen",
                                "88% bei hoher Progression ist ein Tausch, den die meisten Trainer eingehen. " +
                                "Beurteile die Ballverluste danach, wo sie passieren, nicht danach, dass es sie " +
                                "gibt." ),
                                                new DiagnosticMission.Option(
                                "Die Zahlen liegen zu nah beieinander, um etwas zu sagen", item.options[3].score, "",
                                "Vorsicht bei der Stichprobengröße ist gesund, aber +0.18 gegenüber +0.02 bei " +
                                "gleichem Volumen liegt nicht nah beieinander — es ist ein anderes Passprofil." ));
            case "diag-weak-side":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Wenn der Ball auf einer Seite ist, verschiebt sich die Abwehr zu ihm " +
                                "hin. Lies die ferne Seite: Wer wurde allein gelassen, und welcher Pass findet " +
                                "ihn, bevor sich die Verschiebung wieder erholt?" ,
                                "Hypothetische Szene: Dein Team zirkuliert links; ihr gesamter Block ist nach " +
                                "links verschoben, ihr rechter Außenverteidiger ist neben seinen " +
                                "Innenverteidiger eingerückt, und dein rechter Flügelspieler steht allein an " +
                                "der fernen Außenlinie, auf Höhe ihres Strafraums." , "Was liest du?",
                                "Musterdeutung: Verlagere schnell auf die schwache Seite — der Flügelspieler " +
                                "erhält den Ball im 1 gegen 1 gegen einen zurückeilenden Außenverteidiger, " +
                                "während die Abwehr noch unterwegs ist; die Geschwindigkeit der Verlagerung " +
                                "hält ihn frei." ,
                                                new DiagnosticMission.Option(
                                "Verlagere den Ball schnell zum rechten Flügelspieler: Er ist gegen eine Abwehr " +
                                "isoliert, die noch zurückverschiebt" , item.options[0].score, "",
                                "Du hast die ferne Seite gelesen, während der Ball woanders war — das ist " +
                                "Spielverständnis. Die Verlagerung muss schnell sein, sonst erholt sich die " +
                                "Verschiebung und der freie Mann verpufft." ),
                                                new DiagnosticMission.Option(
                                "Weiter links kombinieren — dort sind deine Spieler in Überzahl"
                                , item.options[1].score, "Mehr Spieler = mehr Bedrohung",
                                "Deine Überzahl dort wird von ihrer ausgeglichen; deshalb ist die ferne Seite " +
                                "leer. Eine Seite zu überladen existiert, um die andere freizuspielen." ),
                                                new DiagnosticMission.Option(
                                "Von links in den überfüllten Strafraum flanken", item.options[2].score, "",
                                "Möglich, aber du würdest in den Teil des Strafraums flanken, den sie geflutet " +
                                "haben, während dein freistehender Spieler von der fernen Seite zuschaut." ),
                                                new DiagnosticMission.Option(
                                "Verlangsamen und über die Innenverteidiger neu aufbauen", item.options[3].score,
                                "Geduld als Standard",
                                "Neu aufbauen lässt ihren Block sich wieder zentrieren und löscht den Vorteil, " +
                                "den deine Zirkulation geschaffen hat. Geduld ist ein Werkzeug, kein Reflex." ));
            case "diag-progression":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Progression bedeutet, dieselbe Aufgabe wird auf eine kontrollierte " +
                                "Weise schwieriger — weniger Raum, weniger Zeit oder ein zusätzlicher " +
                                "Verteidiger —, damit Erfolg verdient und sichtbar bleibt." ,
                                "Hypothetischer Plan: eine Abschlussübung, bei der Stürmer Cut-backs ohne " +
                                "Gegenspieler erhalten und fast jedes Mal treffen. Die Spieler genießen es; " +
                                "niemand wird gefordert." ,
                                "Triff deine Entscheidung: Was ist der beste nächste Schritt?",
                                "Musterdeutung: Füge einen aktiven Verteidiger hinzu, der in den Strafraum " +
                                "zurückeilt (oder verkürze die Zeit vor dem Cut-back) — dasselbe Bild, ein " +
                                "neues Problem, sodass der Abschluss jetzt Druck schlagen muss, nicht nur den " +
                                "Torwart." ,
                                                new DiagnosticMission.Option(
                                "Einen zurückeilenden Verteidiger hinzufügen, sodass der Abschluss Druck " +
                                "schlagen muss — dasselbe Bild, ein schwierigeres Problem" , item.options[0].score, "",
                                "Eine Variable verändert, das Verhalten bleibt dasselbe: Das ist Progression. " +
                                "Die Übung sieht immer noch aus wie der Spielmoment, den sie trainiert." ),
                                                new DiagnosticMission.Option(
                                "Zu einem anderen Thema wechseln — sie beherrschen den Abschluss"
                                , item.options[1].score, "Erfolg ohne Gegenspieler = Beherrschung",
                                "Ohne Gegenspieler zu treffen beweist die Technik, nicht die Fähigkeit. " +
                                "Beherrschung ist dieselbe Aktion, die Gegenspieler, Ermüdung und Konsequenzen " +
                                "übersteht." ),
                                                new DiagnosticMission.Option(
                                "Sie vor jedem Schuss sprinten lassen, damit es schwieriger wird"
                                , item.options[2].score, "",
                                "Ermüdung ist eine echte Variable, aber sie verändert den Zustand des Körpers, " +
                                "nicht die Entscheidung. Ein Verteidiger verändert, was der Stürmer wahrnehmen " +
                                "und wählen muss." ),
                                                new DiagnosticMission.Option(
                                "Es genau so lassen — Selbstvertrauen zählt am meisten", item.options[3].score,
                                "Komfort als Ziel",
                                "Selbstvertrauen aus Erfolg ohne Gegenspieler bricht beim ersten Kontakt mit " +
                                "einem Verteidiger. Verdienter Erfolg unter steigendem Druck ist das, was sich " +
                                "überträgt." ));
            case "diag-game-management":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Eine Führung zu schützen heißt zu kontrollieren, wo das Spiel " +
                                "gespielt wird, nicht nur, wie viele verteidigen. Frage, was ihr bester Weg " +
                                "zurück ins Spiel ist, und schließe ihn." ,
                                "Hypothetische Szene: Du führst in der 85. Minute 1–0. Sie spielen jetzt " +
                                "direkt: zwei große Stürmer, lange Diagonalbälle, und dein Mittelfeld wird " +
                                "überspielt. Auf deiner Bank sitzen ein frischer Innenverteidiger und ein " +
                                "frischer Flügelspieler, der den Ball gut trägt." ,
                                "Triff deine Deutung: Welche Veränderung schützt die Führung am besten?",
                                "Musterdeutung: Der zusätzliche Innenverteidiger passt zu ihren zwei Stürmern " +
                                "und attackiert den ersten Ball, während eine Anspielstation wichtig bleibt — " +
                                "aber gegen direktes Spiel ist es jetzt das Spiel, den ersten Kontakt und den " +
                                "zweiten Ball zu gewinnen." ,
                                                new DiagnosticMission.Option(
                                "Frischer Innenverteidiger rein, Fünferkette: ihre zwei Stürmer abdecken, erste " +
                                "Kontakte gewinnen und einen Stürmer als Anspielstation behalten"
                                , item.options[0].score, "",
                                "Du hast ihren tatsächlichen Weg zurück geschlossen — erste Bälle und zweite " +
                                "Bälle rund um deinen Strafraum —, ohne jede Anspielstation aufzugeben." ),
                                                new DiagnosticMission.Option(
                                "Frischer Flügelspieler rein, um zu kontern und das zweite Tor zu erzielen"
                                , item.options[1].score, "",
                                "Eine echte Option, und sie bindet ihre Außenverteidiger, aber sie tut nichts " +
                                "gegen die Diagonalbälle, die bei deinen zwei Innenverteidigern landen. Sie " +
                                "beantwortet eine Frage, die sie nicht stellen." ),
                                                new DiagnosticMission.Option(
                                "Alle hinter den Ball, keine Anspielstation — fünf Minuten den Strafraum verteidigen"
                                , item.options[2].score, "Mehr Verteidiger = sicherer",
                                "Ohne Anspielstation kommt jede Klärung zurück, und fünf Minuten Wellen brechen " +
                                "irgendwann etwas. Territorium ist auch Schutz." ),
                                                new DiagnosticMission.Option(
                                "Genau wie bisher hoch pressen — verändere nicht, was funktioniert hat"
                                , item.options[3].score, "Identität über Spielstand",
                                "Was funktioniert hat, war gegen ein anderes Problem. Der Spielstand hat sich " +
                                "verändert; sich zu weigern, darauf zu antworten, ist keine Identität, es ist " +
                                "Abwesenheit." ));
            case "diag-regression":
                return new DiagnosticMission.Item(item.id, item.kind, item.theme,
                                                "Geführt: Regression ist dieselbe Fähigkeit, die wieder lernbar gemacht wird — " +
                                "mehr Raum, mehr Zeit oder ein Gegner weniger —, nicht ein anderes, leichteres " +
                                "Thema." ,
                                "Hypothetischer Plan: eine Spielaufbau-Übung, 7 gegen 5 in einem engen Bereich, " +
                                "bricht immer wieder zusammen: Der Sechser erhält den Ball mit Blick zum " +
                                "eigenen Tor und verliert ihn, und die Frustration steigt." ,
                                "Triff deine Entscheidung: Was ist die beste Anpassung?",
                                "Musterdeutung: Vergrößere den Bereich (oder gehe auf 7 gegen 4 herunter), " +
                                "sodass der Sechser seitlich offen erhalten und scannen kann — dasselbe " +
                                "Spielaufbau-Bild, eine Variable erleichtert, dann wieder enger machen, wenn es " +
                                "gelingt." ,
                                                new DiagnosticMission.Option(
                                "Den Bereich größer machen, sodass der Sechser seitlich offen erhalten und " +
                                "scannen kann — dasselbe Bild, mehr Zeit, dann enger machen, wenn es " +
                                "funktioniert" , item.options[0].score, "",
                                "Das ist Regression richtig gemacht: Verhalten und Bild bleiben, der " +
                                "Schwierigkeitsregler dreht sich eine Stufe." ),
                                                new DiagnosticMission.Option(
                                "Stoppen und dem Sechser fünf Minuten lang einen Vortrag über Körperhaltung halten"
                                , item.options[1].score, "",
                                "Der Coaching-Punkt stimmt, aber ein Vortrag inmitten einer scheiternden Übung " +
                                "landet selten. Korrigiere die Übung, sodass er die seitlich offene Ballannahme " +
                                "spüren kann, dann benenne sie." ),
                                                new DiagnosticMission.Option(
                                "Sie durch Passübungen ohne Gegenspieler ersetzen — zurück zu den Grundlagen"
                                , item.options[2].score, "Regression = das Spiel entfernen",
                                "Passen ohne Gegenspieler entfernt das Scannen und den Druck, die das Problem " +
                                "verursacht haben. Du würdest eine Fähigkeit üben, die nie gescheitert ist." ),
                                                new DiagnosticMission.Option(
                                "Unverändert durchziehen — Kampf ist, wo Lernen geschieht", item.options[3].score,
                                "Kampf ist immer produktiv",
                                "Kampf an der Grenze der Fähigkeit lehrt; wiederholtes Zusammenbrechen lehrt " +
                                "Hilflosigkeit. Die Aufgabe des Trainers ist, die Aufgabe an der Grenze zu " +
                                "halten, nicht jenseits davon." ));
            default:
                return item;
        }
    }
}
