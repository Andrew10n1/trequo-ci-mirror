package com.pitchcraft.coach;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracking-metric explainers (partial #5, 23 Dec 2026): the six-part
 * guided read for every metric the tracking stack computes
 * (TrackingAnalytics, PitchControlModel, ReplayOverlays,
 * TrackingPhysicalAnalytics), in the same shape as {@link MetricExplainer}.
 *
 * <p>Before this file the registry ({@link MetricExplainer#metricIds()},
 * 17 ids) carried exactly one tracking id, "tracking-speed"; distance
 * and space control had six-part reads only under underscore ids inside
 * TrackingGuidedInterpretation, outside the registry. This file adds
 * the missing canonical hyphen ids. {@code metricIds()} itself is
 * unchanged on purpose: it is the Analyse-guide card list (event-match
 * surface, exact-list tests), while tracking reads belong to the
 * tracking surface — {@link #trackingMetricIds()} is their registry and
 * {@link MetricExplainer#allMetricIds()} is the union.
 *
 * <p>Text storage follows the existing explainer pattern: inline
 * EN/DE in pure Java (no Android classes, no strings.xml), because the
 * reads are computed text with counts, not static UI strings. German
 * is CHECKED_PERSONAL_USE (native review 0); both languages carry the
 * same claims.
 *
 * <p>The caller passes the already-formatted value readout in each
 * language (e.g. ReplayOverlays.Shape.readout) plus the observed n and
 * its total; this class owns the interpretation, limits, sample note,
 * next check, check-yourself question and definition/provenance for
 * each id, and refuses (never zeroes) when n is 0 or the id is unknown.
 */
final class MetricExplainerTracking {

    private MetricExplainerTracking() {
    }

    private static final class Spec {
        final String meansEn, meansDe, notEn, notDe, sampleEn, sampleDe;
        final String nextEn, nextDe, checkEn, checkDe, defEn, defDe;
        Spec(String meansEn, String meansDe, String notEn, String notDe,
             String sampleEn, String sampleDe, String nextEn, String nextDe,
             String checkEn, String checkDe, String defEn, String defDe) {
            this.meansEn = meansEn; this.meansDe = meansDe;
            this.notEn = notEn; this.notDe = notDe;
            this.sampleEn = sampleEn; this.sampleDe = sampleDe;
            this.nextEn = nextEn; this.nextDe = nextDe;
            this.checkEn = checkEn; this.checkDe = checkDe;
            this.defEn = defEn; this.defDe = defDe;
        }
    }

    private static final Map<String, Spec> SPECS = new LinkedHashMap<>();

    private static void spec(String id, String meansEn, String meansDe,
                             String notEn, String notDe,
                             String sampleEn, String sampleDe,
                             String nextEn, String nextDe,
                             String checkEn, String checkDe,
                             String defEn, String defDe) {
        SPECS.put(id, new Spec(meansEn, meansDe, notEn, notDe, sampleEn,
                sampleDe, nextEn, nextDe, checkEn, checkDe, defEn, defDe));
    }

    static {

        spec("tracking-team-shape",
            "{label}: {value}. Width/depth (length) span the observed players, compactness is their mean distance to the centroid, hull area is the convex hull around them, and line sizes/centres split them into lines — together they describe the block's footprint in this frame or clip mean.",
            "{label}: {value}. Breite/Tiefe (Länge) spannen die beobachteten Spieler auf, Kompaktheit ist ihr mittlerer Abstand zum Schwerpunkt, die Hüllenfläche ist die konvexe Hülle um sie, und Liniengrößen/-zentren teilen sie in Linien — zusammen beschreiben sie die Grundfläche des Blocks in diesem Bild oder Clipmittel.",
            "that the shape was organised, intentional or effective. A compact block can be compact in the wrong place; a wide one can be stretching the opponent on purpose. One frame (or a clip mean) hides phase, score state and which players were missing — missing wide players shrink width and hull without the team moving.",
            "dass die Form organisiert, beabsichtigt oder wirksam war. Ein kompakter Block kann am falschen Ort kompakt sein; ein breiter kann den Gegner absichtlich auseinanderziehen. Ein Bild (oder Clipmittel) versteckt Phase, Spielstand und fehlende Spieler — fehlende Außenspieler schrumpfen Breite und Hülle, ohne dass sich das Team bewegt.",
            "state observed outfield players and frames used; extrapolated positions never shape ReplayOverlays/physical reads. No interval is claimed for a footprint: compare the same phase and similar visible-player counts, or the difference may be camera coverage.",
            "beobachtete Feldspieler und genutzte Bilder nennen; extrapolierte Positionen formen nie ReplayOverlays-/Physical-Lesarten. Für eine Grundfläche wird kein Intervall behauptet: dieselbe Phase und ähnliche Zahlen sichtbarer Spieler vergleichen, sonst kann der Unterschied Kameraabdeckung sein.",
            "split shape by possession phase and pitch third, then watch two sequences where width/depth changed before coaching the block's size.",
            "Form nach Ballbesitzphase und Felddrittel trennen, dann zwei Sequenzen ansehen, in denen sich Breite/Tiefe änderten, bevor die Blockgröße trainiert wird.",
            "Which players were not observed — and would they widen this shape?",
            "Welche Spieler wurden nicht beobachtet — und würden sie diese Form verbreitern?",
            "Trequo-computed from observed positions: centroid = mean position, width = max-min across pitch, depth/length = max-min along pitch, compactness = mean distance to centroid, hull = convex hull; TrackingAnalytics.teamShape may include the keeper unless outfield ids are passed, ReplayOverlays/physical reads are observed-outfield only — state which variant is shown",
            "von Trequo aus beobachteten Positionen berechnet: Schwerpunkt = mittlere Position, Breite = Max-Min quer, Tiefe/Länge = Max-Min längs, Kompaktheit = mittlerer Abstand zum Schwerpunkt, Hülle = konvexe Hülle; TrackingAnalytics.teamShape kann den Torwart enthalten, wenn keine Feldspieler-IDs übergeben werden, ReplayOverlays-/Physical-Lesarten sind nur beobachtete Feldspieler — die gezeigte Variante nennen");
        spec("tracking-defensive-line",
            "{label}: {value}. This is how far the back line sits from its own goal — higher squeezes the pitch and supports a press, lower protects depth behind.",
            "{label}: {value}. So weit steht die Abwehrlinie vor dem eigenen Tor — höher verengt das Feld und stützt ein Pressing, tiefer schützt die Tiefe dahinter.",
            "that the line was brave, coordinated or well timed. Height without pressure on the ball invites balls over the top; a low line can be a deliberate block, not fear. If attacking direction is unknown the physical read is not quotable as height at all (only deepest-four mean x).",
            "dass die Linie mutig, abgestimmt oder gut getimt war. Höhe ohne Druck auf den Ball lädt Bälle hinter die Linie ein; eine tiefe Linie kann ein bewusster Block sein, keine Angst. Ist die Angriffsrichtung unbekannt, ist die Physical-Lesart gar nicht als Höhe belastbar (nur mittleres x der tiefsten vier).",
            "state frames used for the line read and visible defenders per frame; a line built from fewer visible defenders is a different line. No interval is claimed — compare by phase and ball position.",
            "genutzte Bilder für die Linien-Lesart und sichtbare Verteidiger pro Bild nennen; eine Linie aus weniger sichtbaren Verteidigern ist eine andere Linie. Kein Intervall wird behauptet — nach Phase und Ballposition vergleichen.",
            "read line height beside pressure on the ball and the space behind the line, and watch the moments it stepped up or dropped.",
            "Linienhöhe neben Druck auf den Ball und Raum hinter der Linie lesen und die Momente ansehen, in denen sie vorrückte oder fiel.",
            "Was there pressure on the ball when the line stood this high?",
            "Gab es Druck auf den Ball, als die Linie so hoch stand?",
            "ReplayOverlays: back line's centre distance from its own goal line (direction from match metadata, flips by period); physical analytics: mean height of the deepest 4 visible players, NaN when direction is unstated or too few are visible",
            "ReplayOverlays: Abstand des Zentrums der Abwehrlinie zur eigenen Torlinie (Richtung aus Match-Metadaten, wechselt pro Halbzeit); Physical Analytics: mittlere Höhe der tiefsten 4 sichtbaren Spieler, NaN bei unbekannter Richtung oder zu wenigen Sichtbaren");
        spec("tracking-compactness-by-phase",
            "{label}: {value}. Compactness with and without the ball shows whether the block shrinks when defending and expands when attacking, as most game models intend.",
            "{label}: {value}. Kompaktheit mit und ohne Ball zeigt, ob der Block beim Verteidigen schrumpft und beim Angreifen expandiert, wie es die meisten Spielmodelle vorsehen.",
            "that compactness caused control or protection. Possession here is derived (nearest observed player), phases can be a few frames, and a team pinned in its box is compact because it is trapped, not because it chose to be.",
            "dass Kompaktheit Kontrolle oder Schutz verursachte. Ballbesitz ist hier abgeleitet (nächster beobachteter Spieler), Phasen können wenige Bilder sein, und ein im eigenen Strafraum festgesetztes Team ist kompakt, weil es gefangen ist, nicht weil es sich dafür entschied.",
            "state with-ball and without-ball frame counts separately; a phase under about 10 frames is a glimpse, not a tendency. No interval is claimed for the difference.",
            "Bildzahlen mit und ohne Ball getrennt nennen; eine Phase unter etwa 10 Bildern ist ein Blick, keine Tendenz. Für die Differenz wird kein Intervall behauptet.",
            "watch the transition moments between the two states — how fast the block shrinks after losing the ball matters more than either mean.",
            "die Übergangsmomente zwischen beiden Zuständen ansehen — wie schnell der Block nach Ballverlust schrumpft, zählt mehr als beide Mittelwerte.",
            "Is the without-ball compactness chosen — or is the team pinned?",
            "Ist die Kompaktheit ohne Ball gewählt — oder ist das Team festgesetzt?",
            "mean distance of visible players to their centroid, averaged over frames whose derived possession owner is this team (with ball) or the opponent (without); unowned frames count for neither",
            "mittlerer Abstand sichtbarer Spieler zu ihrem Schwerpunkt, gemittelt über Bilder, deren abgeleiteter Ballbesitzer dieses Team (mit Ball) oder der Gegner (ohne) ist; Bilder ohne Besitzer zählen für keines");
        spec("tracking-pressing",
            "{label}: {value}. Pressers close/wide count opponents around the carrier, nearest-opponent distance and closing speed say how fast the trap is shutting, and intensity is the share of observed defenders inside the wide radius.",
            "{label}: {value}. Pressende Spieler nah/weit zählen Gegner um den Ballträger, Abstand und Schließgeschwindigkeit des nächsten Gegners sagen, wie schnell die Falle schließt, und Intensität ist der Anteil beobachteter Verteidiger im weiten Radius.",
            "that the press worked, was coordinated, or forced anything. Bodies near the ball can be ball-watching with no cover shadow and no trap; the carrier may be inferred as nearest player, and a snapshot says nothing about the seconds before or after.",
            "dass das Pressing wirkte, abgestimmt war oder etwas erzwang. Körper nahe am Ball können Ballstarren ohne Deckungsschatten und ohne Falle sein; der Ballträger kann als nächster Spieler erschlossen sein, und ein Schnappschuss sagt nichts über die Sekunden davor oder danach.",
            "one frame pair: state observed defenders (the intensity denominator). Closing speed needs the previous frame; without it the trigger can only fire on numbers wide. No interval exists for a snapshot — aggregate episodes before judging a press.",
            "ein Bildpaar: beobachtete Verteidiger nennen (der Intensitäts-Nenner). Schließgeschwindigkeit braucht das vorherige Bild; ohne es kann der Auslöser nur über die Zahl im weiten Radius feuern. Für einen Schnappschuss gibt es kein Intervall — Episoden aggregieren, bevor ein Pressing beurteilt wird.",
            "watch the full pressing sequence: trigger, cover shadows, and whether the carrier was forced where the press wanted.",
            "die ganze Pressingsequenz ansehen: Auslöser, Deckungsschatten und ob der Ballträger dorthin gezwungen wurde, wohin das Pressing wollte.",
            "Were the pressers steering the carrier somewhere — or just arriving?",
            "Steuerten die Pressenden den Ballträger irgendwohin — oder kamen sie nur an?",
            "Trequo coaching defaults, not physics: close = opponent within 3 m of carrier, wide = within 5 m, trigger = a close opponent closing at >=2 m/s or >=2 opponents wide, intensity = wide / observed defenders; carrier from source possession id or nearest player to the ball",
            "Trequo-Trainer-Standards, keine Physik: nah = Gegner innerhalb 3 m am Ballträger, weit = innerhalb 5 m, Auslöser = ein naher Gegner schließt mit >=2 m/s oder >=2 Gegner weit, Intensität = weit / beobachtete Verteidiger; Ballträger aus Quellen-Besitz-ID oder nächster Spieler am Ball");
        spec("tracking-off-ball-runs",
            "{label}: {value}. These are sustained fast runs away from the ball toward goal — the movements that stretch lines, attack depth or open lanes for others.",
            "{label}: {value}. Das sind anhaltende schnelle Läufe weg vom Ball Richtung Tor — die Bewegungen, die Linien dehnen, Tiefe angreifen oder Gassen für andere öffnen.",
            "that the runs were well timed, seen by the passer, or created space. Thresholds miss slow decoy and curved runs entirely, and a run count grows with minutes, possession and how often the team attacks — it is not a work-rate or intelligence grade.",
            "dass die Läufe gut getimt waren, vom Passgeber gesehen wurden oder Raum schufen. Schwellen verpassen langsame Täuschungs- und Bogenläufe ganz, und eine Laufzahl wächst mit Minuten, Ballbesitz und Angriffshäufigkeit — sie ist keine Note für Einsatz oder Spielintelligenz.",
            "state frames/minutes observed and whether runs are provider events or Trequo-derived; derived runs need continuous observed frames, so gaps end runs early. Compare per minute in possession, not raw counts.",
            "beobachtete Bilder/Minuten nennen und ob Läufe Anbieter-Ereignisse oder von Trequo abgeleitet sind; abgeleitete Läufe brauchen durchgehend beobachtete Bilder, Lücken beenden Läufe früh. Pro Minute in Ballbesitz vergleichen, nicht rohe Zählungen.",
            "watch whether the runs were found, ignored or used as decoys, and check the receiver's next action before praising the count.",
            "ansehen, ob die Läufe gefunden, ignoriert oder als Täuschung genutzt wurden, und die nächste Aktion des Empfängers prüfen, bevor die Zählung gelobt wird.",
            "Did this run move a defender — even when the ball went elsewhere?",
            "Bewegte dieser Lauf einen Verteidiger — selbst wenn der Ball woanders hinging?",
            "provider off_ball_run events with their subtype when supplied; otherwise Trequo-derived: non-carrier sustaining >=5.5 m/s for >=0.8 s over >=5 m broadly toward the opponent goal (coaching thresholds, stated)",
            "Anbieter-off_ball_run-Ereignisse mit Subtyp, wenn geliefert; sonst von Trequo abgeleitet: Nicht-Ballträger hält >=5,5 m/s für >=0,8 s über >=5 m grob Richtung gegnerisches Tor (Trainer-Schwellen, genannt)");
        spec("tracking-pitch-control",
            "{label}: {value}. The share is the model's mean probability that this team reaches each pitch cell first — overall, by third, and at the ball — so it prices space by arrival time, not by who stands nearest.",
            "{label}: {value}. Der Anteil ist die mittlere Modellwahrscheinlichkeit, dass dieses Team jede Feldzelle zuerst erreicht — gesamt, pro Drittel und am Ball — er bepreist Raum also nach Ankunftszeit, nicht danach, wer am nächsten steht.",
            "that the team owns that territory or can use it. The model assumes one reaction time and top speed for everyone, no acceleration curve, no ball travel time and no body orientation; a high share far from the ball may be space nobody can play into before it closes.",
            "dass das Team dieses Gebiet besitzt oder nutzen kann. Das Modell nimmt eine Reaktionszeit und Höchstgeschwindigkeit für alle an, keine Beschleunigungskurve, keine Ballflugzeit und keine Körperausrichtung; ein hoher Anteil weit vom Ball kann Raum sein, in den niemand spielen kann, bevor er sich schließt.",
            "state observed players per team and coverage; below 5 observed per team the result is insufficient and must not be quoted as a percentage. Extrapolated positions are excluded and glitch velocities refused, not capped-and-used.",
            "beobachtete Spieler pro Team und Abdeckung nennen; unter 5 Beobachteten pro Team ist das Ergebnis unzureichend und darf nicht als Prozent zitiert werden. Extrapolierte Positionen sind ausgeschlossen und Glitch-Geschwindigkeiten verweigert, nicht gekappt und genutzt.",
            "compare the three modes (nearest / time-to-intercept / velocity) on the same frame to see what velocity changes, then watch whether the controlled space was actually played into.",
            "die drei Modi (nächster / Zeit-bis-Abfangen / Geschwindigkeit) am selben Bild vergleichen, um zu sehen, was Geschwindigkeit ändert, dann ansehen, ob in den kontrollierten Raum wirklich gespielt wurde.",
            "Could a pass actually arrive in that controlled space before it closes?",
            "Könnte ein Pass in diesem kontrollierten Raum ankommen, bevor er sich schließt?",
            "PitchControlModel (Spearman-family): per cell, keep velocity through assumed 0.7 s reaction then run at assumed 6 m/s; team time = fastest player; probability logistic in time difference (assumed steepness 4.3/s); nearest-player grid and physical space-control share are simpler Voronoi baselines — state the mode, shares across modes are not comparable",
            "PitchControlModel (Spearman-Familie): pro Zelle Geschwindigkeit durch angenommene 0,7 s Reaktion halten, dann mit angenommenen 6 m/s laufen; Teamzeit = schnellster Spieler; Wahrscheinlichkeit logistisch in der Zeitdifferenz (angenommene Steilheit 4,3/s); Nächster-Spieler-Raster und Physical-Space-Control-Anteil sind einfachere Voronoi-Baselines — Modus nennen, Anteile über Modi sind nicht vergleichbar");
        spec("tracking-space-change",
            "{label}: {value}. Positive percentage points mean the model gives this team more first-arrival space than at the earlier frame; the final-third delta isolates space where it can become a chance.",
            "{label}: {value}. Positive Prozentpunkte heißen: Das Modell gibt diesem Team mehr Raum für erste Ankunft als im früheren Bild; das Delta im Angriffsdrittel isoliert Raum, wo er zur Chance werden kann.",
            "that a pass, run or instruction caused the change. Both teams moving, the ball travelling, or coverage changing between frames moves the delta; it is a difference of two model reads, not a measured creation of space.",
            "dass ein Pass, Lauf oder eine Anweisung die Änderung verursachte. Beide Teams in Bewegung, der fliegende Ball oder wechselnde Abdeckung zwischen Bildern bewegt das Delta; es ist die Differenz zweier Modell-Lesarten, keine gemessene Raumschaffung.",
            "quotable only when both reads were sufficient, same mode, positive elapsed time — otherwise the refusal with its reason is the reading. State the seconds between frames; a 0.4 s and a 4 s delta are different claims.",
            "nur belastbar, wenn beide Lesarten ausreichend waren, gleicher Modus, positive verstrichene Zeit — sonst ist die Verweigerung mit Grund die Lesart. Sekunden zwischen Bildern nennen; ein 0,4-s- und ein 4-s-Delta sind verschiedene Behauptungen.",
            "replay the interval and name what moved first — ball, runner or block — before crediting anyone with creating the space.",
            "das Intervall abspielen und benennen, was sich zuerst bewegte — Ball, Läufer oder Block — bevor jemandem die Raumschaffung gutgeschrieben wird.",
            "What moved first in that interval?",
            "Was bewegte sich in diesem Intervall zuerst?",
            "difference of two PitchControlModel home shares (overall and final third) in percentage points, with quotable flag and stated refusal reasons (insufficient coverage, mode mismatch, invalid dt)",
            "Differenz zweier PitchControlModel-Heimanteile (gesamt und Angriffsdrittel) in Prozentpunkten, mit Belastbarkeits-Flag und genannten Verweigerungsgründen (unzureichende Abdeckung, Moduswechsel, ungültiges dt)");
        spec("tracking-possession",
            "{label}: {value}. The share is of frames where somebody owned the ball, so it says who the ball was nearest to, for how much of the owned time.",
            "{label}: {value}. Der Anteil bezieht sich auf Bilder, in denen jemand den Ball besaß, er sagt also, wem der Ball am nächsten war, für wie viel der besessenen Zeit.",
            "that possession was controlled, progressive or dominant. Loose balls, duels and balls in flight are unowned and leave the denominator, so shares can look clean while the match was scrappy; nearest player is not always the player in control.",
            "dass Ballbesitz kontrolliert, progressiv oder dominant war. Lose Bälle, Zweikämpfe und Bälle in der Luft sind besitzlos und verlassen den Nenner, Anteile können also sauber aussehen, während das Spiel zerfahren war; der nächste Spieler ist nicht immer der Spieler mit Kontrolle.",
            "state owned, unowned and skipped (unusable) frame counts beside the share. A high unowned share means the possession read itself is thin, whatever the split says.",
            "Besessene, besitzlose und übersprungene (unnutzbare) Bildzahlen neben dem Anteil nennen. Ein hoher besitzloser Anteil heißt: Die Ballbesitz-Lesart selbst ist dünn, was immer die Aufteilung sagt.",
            "read possession beside field tilt/progression and watch the unowned stretches before calling a team dominant.",
            "Ballbesitz neben Field Tilt/Progression lesen und die besitzlosen Strecken ansehen, bevor ein Team dominant genannt wird.",
            "How much of this clip had no owner at all?",
            "Wie viel dieses Clips hatte gar keinen Besitzer?",
            "derived per usable frame: nearest observed, team-known player within 2.5 m of an observed ball owns it; ties and extrapolated balls are unowned; share = team owned frames / all owned frames (not clip time)",
            "pro nutzbarem Bild abgeleitet: nächster beobachteter, team-bekannter Spieler innerhalb 2,5 m eines beobachteten Balls besitzt ihn; Gleichstände und extrapolierte Bälle sind besitzlos; Anteil = besessene Bilder des Teams / alle besessenen Bilder (nicht Clipzeit)");
        spec("tracking-derived-passes",
            "{label}: {value}. Owner changes between consecutive usable frames are counted as passes when the team stays the same and turnovers when it changes.",
            "{label}: {value}. Besitzerwechsel zwischen aufeinanderfolgenden nutzbaren Bildern zählen als Pässe, wenn das Team gleich bleibt, und als Ballverluste, wenn es wechselt.",
            "that these were deliberate, completed passes or careless losses. A dribble past a man, a tackle, a deflection or an identity swap can all change the nearest owner; these are derived events, not provider pass data, and must never be merged with event-data pass counts.",
            "dass dies bewusste, abgeschlossene Pässe oder sorglose Verluste waren. Ein Dribbling am Mann vorbei, ein Tackling, eine Ablenkung oder ein Identitätswechsel können alle den nächsten Besitzer ändern; dies sind abgeleitete Ereignisse, keine Anbieter-Passdaten, und dürfen nie mit Passzählungen aus Ereignisdaten vermischt werden.",
            "state usable frames and gaps: a pass needs consecutive usable frames with both owners observed, so unusable stretches silently remove passes. Counts are a lower bound over this clip, not a match total.",
            "nutzbare Bilder und Lücken nennen: Ein Pass braucht aufeinanderfolgende nutzbare Bilder mit beiden Besitzern beobachtet, unnutzbare Strecken entfernen also still Pässe. Zählungen sind eine Untergrenze über diesen Clip, keine Spielsumme.",
            "spot-check several counted passes and turnovers on video before using the count; if deflections dominate, say so instead of quoting it.",
            "mehrere gezählte Pässe und Ballverluste im Video stichprobenartig prüfen, bevor die Zählung genutzt wird; wenn Ablenkungen dominieren, das sagen statt sie zu zitieren.",
            "Was that owner change a pass — or a tackle or deflection?",
            "War dieser Besitzerwechsel ein Pass — oder ein Tackling oder eine Ablenkung?",
            "Trequo-derived from tracking possession (nearest observed player within 2.5 m): same-team owner change on consecutive usable frames = pass, cross-team = turnover; no provider pass event is claimed",
            "von Trequo aus Tracking-Ballbesitz abgeleitet (nächster beobachteter Spieler innerhalb 2,5 m): Besitzerwechsel im selben Team auf aufeinanderfolgenden nutzbaren Bildern = Pass, teamübergreifend = Ballverlust; kein Anbieter-Passereignis wird behauptet");
        spec("tracking-keeper-position",
            "{label}: {value}. Depth is how far the keeper stands off the goal line, off-line is the perpendicular distance from the ball-to-goal-centre line, and covering means inside the tolerance of that line.",
            "{label}: {value}. Tiefe ist, wie weit der Torwart vor der Torlinie steht, Linienabstand ist der senkrechte Abstand zur Linie Ball-zu-Tormitte, und deckend heißt innerhalb der Toleranz dieser Linie.",
            "that the keeper was well positioned for the actual shot. The geometry ignores shot speed, screen, weak foot and the trade-off that depth helps through balls but exposes the chip; covering the centre line is not covering the goal.",
            "dass der Torwart für den tatsächlichen Schuss gut positioniert war. Die Geometrie ignoriert Schussgeschwindigkeit, Sichtbehinderung, schwachen Fuß und den Zielkonflikt, dass Tiefe bei Steilpässen hilft, aber den Chip öffnet; die Mittellinie zu decken ist nicht das Tor zu decken.",
            "state whether keeper and ball were observed or extrapolated — extrapolated positions are included but flagged in this read, unlike most tracking reads. One frame is a posture, not a positioning tendency.",
            "nennen, ob Torwart und Ball beobachtet oder extrapoliert waren — extrapolierte Positionen sind in dieser Lesart enthalten, aber markiert, anders als bei den meisten Tracking-Lesarten. Ein Bild ist eine Haltung, keine Positionierungstendenz.",
            "read depth beside the defensive line height and the ball position over several attacks, and watch shots from this starting position.",
            "Tiefe neben Abwehrlinienhöhe und Ballposition über mehrere Angriffe lesen und Schüsse aus dieser Startposition ansehen.",
            "What does this depth give up — the chip, or the through ball?",
            "Was gibt diese Tiefe auf — den Chip oder den Steilpass?",
            "keeper identified from provider position vocabulary (GK/TW variants); geometry in the team's attacking frame, own goal centre at (-length/2, 0); covering = off-line <=2 m (generous coaching tolerance, exact offset reported)",
            "Torwart aus Anbieter-Positionsvokabular identifiziert (GK/TW-Varianten); Geometrie im Angriffsrahmen des Teams, eigene Tormitte bei (-Länge/2, 0); deckend = Linienabstand <=2 m (großzügige Trainer-Toleranz, exakter Abstand berichtet)");
        spec("tracking-line-breaks",
            "{label}: {value}. A line-breaking pass is one whose receiver sits beyond at least one opponent standing in the corridor around the pass line; forward metres say how much pitch it gained along the attack axis.",
            "{label}: {value}. Ein linienbrechender Pass ist einer, dessen Empfänger hinter mindestens einem Gegner steht, der im Korridor um die Passlinie steht; Vorwärtsmeter sagen, wie viel Feld er entlang der Angriffsachse gewann.",
            "that a whole line was eliminated or the receiver could turn. The count is opponents in the corridor, not distinct lines; a pass beyond one midfielder into a trap counts the same as one through the back line, and derived passes inherit every derived-pass caveat.",
            "dass eine ganze Linie ausgeschaltet war oder der Empfänger sich drehen konnte. Die Zählung sind Gegner im Korridor, nicht getrennte Linien; ein Pass hinter einen Mittelfeldspieler in eine Falle zählt gleich wie einer durch die Abwehrlinie, und abgeleitete Pässe erben jede Einschränkung abgeleiteter Pässe.",
            "state classified passes as the denominator: passes missing an observed passer or receiver stay unclassified and are not returned, so the share is of classified passes only. Extrapolated opponents do not count in the code as shipped.",
            "klassifizierte Pässe als Nenner nennen: Pässe ohne beobachteten Passgeber oder Empfänger bleiben unklassifiziert und werden nicht zurückgegeben, der Anteil bezieht sich also nur auf klassifizierte Pässe. Extrapolierte Gegner zählen im ausgelieferten Code nicht mit.",
            "watch the line-breaking passes that led nowhere and read the receiver's next action before praising penetration.",
            "die linienbrechenden Pässe ansehen, die ins Nichts führten, und die nächste Aktion des Empfängers lesen, bevor Durchdringung gelobt wird.",
            "Could the receiver turn — or was the trap already set?",
            "Konnte sich der Empfänger drehen — oder war die Falle schon gestellt?",
            "Trequo-derived: opponent observed in the receiving frame, x strictly between passer and receiver in the attacking frame, within a 3 m half-width corridor of the pass line; linesBroken counts such opponents, forwardM is receiver-minus-passer x",
            "von Trequo abgeleitet: Gegner im Empfangsbild beobachtet, x strikt zwischen Passgeber und Empfänger im Angriffsrahmen, innerhalb eines 3-m-Halbweiten-Korridors der Passlinie; linesBroken zählt solche Gegner, forwardM ist Empfänger-minus-Passgeber-x");
        spec("tracking-heatmap",
            "{label}: {value}. Brighter cells are where observed positions spent more sampled frames; peak share is the fraction of a team's samples in its busiest cell.",
            "{label}: {value}. Hellere Zellen sind, wo beobachtete Positionen mehr abgetastete Bilder verbrachten; Spitzenanteil ist der Bruchteil der Samples eines Teams in seiner belebtesten Zelle.",
            "that a team controlled, attacked or defended those zones. A heatmap is presence, not influence: a pinned full-back glows in his own corner, and camera coverage decides which presence was sampled at all.",
            "dass ein Team diese Zonen kontrollierte, angriff oder verteidigte. Eine Heatmap ist Anwesenheit, nicht Einfluss: Ein festgesetzter Außenverteidiger leuchtet in seiner eigenen Ecke, und Kameraabdeckung entscheidet, welche Anwesenheit überhaupt abgetastet wurde.",
            "state samples per team/ball, frames added and off-pitch samples dropped (counted, not clipped into edge cells). Intensity is normalised to the busiest cell, so colours are not comparable across clips with different samples.",
            "Samples pro Team/Ball, hinzugefügte Bilder und verworfene Samples außerhalb des Feldes nennen (gezählt, nicht in Randzellen gekappt). Intensität ist auf die belebteste Zelle normiert, Farben sind also über Clips mit verschiedenen Samples nicht vergleichbar.",
            "split the heatmap by phase or period and compare with pitch control before reading territory from presence.",
            "Heatmap nach Phase oder Halbzeit trennen und mit Raumkontrolle vergleichen, bevor aus Anwesenheit Gebiet gelesen wird.",
            "Is that hot zone dominance — or being pinned there?",
            "Ist diese heiße Zone Dominanz — oder dort festgesetzt sein?",
            "position density over observed positions in usable frames: TrackingAnalytics 3 m cells (105x68 pitch), ReplayOverlays incremental accumulator with intensity = cell count / busiest cell; off-pitch positions counted and dropped",
            "Positionsdichte über beobachtete Positionen in nutzbaren Bildern: TrackingAnalytics 3-m-Zellen (105x68 Feld), ReplayOverlays inkrementeller Akkumulator mit Intensität = Zellzählung / belebteste Zelle; Positionen außerhalb des Feldes gezählt und verworfen");
        spec("tracking-trails",
            "{label}: {value}. A trail is the player's recent observed path; a speed trail colours that path by segment speed and reports its top speed.",
            "{label}: {value}. Eine Spur ist der jüngste beobachtete Weg des Spielers; eine Geschwindigkeitsspur färbt diesen Weg nach Segmentgeschwindigkeit und berichtet ihre Spitzengeschwindigkeit.",
            "that the movement was purposeful or well timed. Trails show where, not why; a long trail can be chasing, a short one can be perfect positioning, and stride-capping smooths the path a 25 fps feed actually took.",
            "dass die Bewegung zielgerichtet oder gut getimt war. Spuren zeigen wo, nicht warum; eine lange Spur kann Hinterherlaufen sein, eine kurze perfekte Positionierung, und Schritt-Kappung glättet den Weg, den ein 25-fps-Feed wirklich nahm.",
            "state trail seconds/points and frame rate; observed positions in usable frames only, so a trail stops at a shot/mapping gap rather than jumping it — a broken trail is missing data, not a stop.",
            "Spur-Sekunden/-Punkte und Bildrate nennen; nur beobachtete Positionen in nutzbaren Bildern, eine Spur stoppt also an einer Schnitt-/Mapping-Lücke statt sie zu überspringen — eine gebrochene Spur ist fehlende Datenlage, kein Stopp.",
            "watch the trail in motion with the ball and nearest opponent shown before judging the run's timing.",
            "Spur in Bewegung mit Ball und nächstem Gegner ansehen, bevor das Timing des Laufs beurteilt wird.",
            "What was the ball doing while this trail was drawn?",
            "Was tat der Ball, während diese Spur gezeichnet wurde?",
            "recent observed positions oldest-first (default last 3 s, usable frames only); speed trails stride-capped at 40 points, speeds are segment means between kept points",
            "jüngste beobachtete Positionen älteste zuerst (Standard letzte 3 s, nur nutzbare Bilder); Geschwindigkeitsspuren schritt-gekappt bei 40 Punkten, Geschwindigkeiten sind Segmentmittel zwischen behaltenen Punkten");
        spec("tracking-distance",
            "{label}: {value}. Total distance is ground covered in accepted observed segments; high-speed and sprint distance are the parts of it above the stated speed bands.",
            "{label}: {value}. Gesamtdistanz ist zurückgelegter Weg in akzeptierten beobachteten Segmenten; Hochgeschwindigkeits- und Sprintdistanz sind die Teile davon über den genannten Geschwindigkeitsbändern.",
            "that the player worked harder, is fitter, or should be loaded more. Distance grows with minutes, chasing the game and team style; band distances move with thresholds and sampling rate, and this is a clip window, never a match total.",
            "dass der Spieler härter arbeitete, fitter ist oder mehr belastet werden sollte. Distanz wächst mit Minuten, Hinterherlaufen und Teamstil; Banddistanzen bewegen sich mit Schwellen und Abtastrate, und dies ist ein Clipfenster, nie eine Spielsumme.",
            "state tracked seconds, coverage, gaps skipped and jump segments excluded; gaps over 1 s break the track and no distance is invented across them, so partial coverage makes distance a lower bound. Speed reads are flagged unreliable when median frame interval exceeds 0.2 s.",
            "getrackte Sekunden, Abdeckung, übersprungene Lücken und ausgeschlossene Sprungsegmente nennen; Lücken über 1 s brechen die Spur und keine Distanz wird über sie erfunden, teilweise Abdeckung macht Distanz also zu einer Untergrenze. Geschwindigkeits-Lesarten sind als unzuverlässig markiert, wenn das mediane Bildintervall 0,2 s überschreitet.",
            "compare per tracked minute and beside role/possession context, and check excluded jump segments before ranking players.",
            "pro getrackter Minute und neben Rollen-/Ballbesitzkontext vergleichen und ausgeschlossene Sprungsegmente prüfen, bevor Spieler gerankt werden.",
            "How much of this distance was chasing a game already lost?",
            "Wie viel dieser Distanz war Hinterherlaufen in einem schon verlorenen Spiel?",
            "physical analytics over observed positions in usable frames: segment distances summed, high-speed from 5.5 m/s, sprint from 7.0 m/s (SkillCorner-style bands, stated); segments faster than 12 m/s excluded as probable ID switches and counted",
            "Physical Analytics über beobachtete Positionen in nutzbaren Bildern: Segmentdistanzen summiert, Hochgeschwindigkeit ab 5,5 m/s, Sprint ab 7,0 m/s (SkillCorner-artige Bänder, genannt); Segmente schneller als 12 m/s als wahrscheinliche ID-Wechsel ausgeschlossen und gezählt");
        spec("tracking-efforts",
            "{label}: {value}. An effort is one contiguous run above the speed band lasting at least the minimum duration, so efforts count repeated high-speed actions, not metres.",
            "{label}: {value}. Eine Belastung (Effort) ist ein zusammenhängender Lauf über dem Geschwindigkeitsband von mindestens der Mindestdauer, Efforts zählen also wiederholte Hochgeschwindigkeitsaktionen, nicht Meter.",
            "that more efforts mean better conditioning or more effective running. Efforts split or merge with small dips below threshold, grow with minutes and game state, and say nothing about whether the run was the right one.",
            "dass mehr Efforts bessere Kondition oder wirksameres Laufen heißen. Efforts teilen oder verschmelzen sich mit kleinen Einbrüchen unter die Schwelle, wachsen mit Minuten und Spielstand und sagen nichts darüber, ob der Lauf der richtige war.",
            "state tracked seconds and sampling reliability; at low frame rates short efforts vanish between frames. Compare per tracked minute, same thresholds, same source.",
            "getrackte Sekunden und Abtast-Zuverlässigkeit nennen; bei niedrigen Bildraten verschwinden kurze Efforts zwischen Bildern. Pro getrackter Minute vergleichen, gleiche Schwellen, gleiche Quelle.",
            "watch a few counted efforts and a few just below threshold before treating the count as a load signal.",
            "einige gezählte Efforts und einige knapp unter der Schwelle ansehen, bevor die Zählung als Belastungssignal behandelt wird.",
            "Would this count survive a slightly different threshold?",
            "Würde diese Zählung eine etwas andere Schwelle überstehen?",
            "contiguous time at/above 5.5 m/s (high-speed) or 7.0 m/s (sprint) lasting >=0.5 s counts once; thresholds and minimum duration are stated coaching defaults",
            "zusammenhängende Zeit bei/über 5,5 m/s (Hochgeschwindigkeit) oder 7,0 m/s (Sprint) von >=0,5 s zählt einmal; Schwellen und Mindestdauer sind genannte Trainer-Standards");
        spec("tracking-accel-decel",
            "{label}: {value}. Acceleration and deceleration counts are episodes of sharp speed change — the braking and launching load that distance and top speed hide.",
            "{label}: {value}. Beschleunigungs- und Abbremszählungen sind Episoden scharfer Geschwindigkeitsänderung — die Brems- und Antrittsbelastung, die Distanz und Spitzengeschwindigkeit verstecken.",
            "that the player is explosive, overloaded or at injury risk. Counts are threshold artefacts of noisy derived speed, especially at low frame rates; they describe this clip's movement pattern, not tissue load or readiness.",
            "dass der Spieler explosiv, überlastet oder verletzungsgefährdet ist. Zählungen sind Schwellen-Artefakte verrauschter abgeleiteter Geschwindigkeit, besonders bei niedrigen Bildraten; sie beschreiben das Bewegungsmuster dieses Clips, nicht Gewebebelastung oder Bereitschaft.",
            "state effective fps and the speed-reliability flag; differentiation amplifies position noise, so counts from different frame rates or sources are not comparable. No interval is claimed.",
            "effektive fps und Geschwindigkeits-Zuverlässigkeits-Flag nennen; Differenzieren verstärkt Positionsrauschen, Zählungen aus verschiedenen Bildraten oder Quellen sind also nicht vergleichbar. Kein Intervall wird behauptet.",
            "compare only within the same source and frame rate, beside minutes and role, and watch the episodes before any load decision.",
            "nur innerhalb derselben Quelle und Bildrate vergleichen, neben Minuten und Rolle, und die Episoden vor jeder Belastungsentscheidung ansehen.",
            "Is this explosiveness — or position noise at this frame rate?",
            "Ist das Explosivität — oder Positionsrauschen bei dieser Bildrate?",
            "episodes crossing +/-2.5 m/s² (assumed coaching threshold) held >=0.2 s, hysteresis release at 1.0 m/s², from segment-mean speeds over actual frame times",
            "Episoden, die +/-2,5 m/s² kreuzen (angenommene Trainer-Schwelle), gehalten >=0,2 s, Hysterese-Freigabe bei 1,0 m/s², aus Segmentmittel-Geschwindigkeiten über tatsächliche Bildzeiten");
        spec("tracking-top-speed",
            "{label}: {value}. The smoothed top speed is the fastest short-window mean; the raw peak beside it is the fastest single segment, shown so smoothing never hides a spike.",
            "{label}: {value}. Die geglättete Spitzengeschwindigkeit ist das schnellste Kurzfenster-Mittel; der rohe Spitzenwert daneben ist das schnellste Einzelsegment, gezeigt, damit Glättung nie eine Spitze versteckt.",
            "that the player reached that speed in a match sense, or is faster than a player from another clip. A raw peak can be one noisy frame pair; a smoothed peak depends on window and frame rate; neither says the sprint was well timed.",
            "dass der Spieler diese Geschwindigkeit im Spielsinne erreichte oder schneller ist als ein Spieler aus einem anderen Clip. Ein roher Spitzenwert kann ein verrauschtes Bildpaar sein; ein geglätteter hängt von Fenster und Bildrate ab; keiner sagt, der Sprint war gut getimt.",
            "state observed frames, coverage, effective fps and excluded jump segments; segments over 12 m/s are excluded as probable ID switches, so a missing peak may be an excluded glitch — or a real sprint the gate refused.",
            "beobachtete Bilder, Abdeckung, effektive fps und ausgeschlossene Sprungsegmente nennen; Segmente über 12 m/s sind als wahrscheinliche ID-Wechsel ausgeschlossen, ein fehlender Spitzenwert kann also ein ausgeschlossener Glitch sein — oder ein echter Sprint, den das Tor verweigerte.",
            "watch the peak moment and check identity continuity through it before quoting the speed.",
            "den Spitzenmoment ansehen und Identitätskontinuität durch ihn prüfen, bevor die Geschwindigkeit zitiert wird.",
            "Was that peak a sprint — or an identity swap?",
            "War dieser Spitzenwert ein Sprint — oder ein Identitätswechsel?",
            "headline = fastest mean speed over a 0.4 s window, raw = fastest single-segment mean, both from observed positions over actual frame times; NaN when no usable segment exists, never zero",
            "Headline = schnellste mittlere Geschwindigkeit über ein 0,4-s-Fenster, roh = schnellstes Einzelsegment-Mittel, beides aus beobachteten Positionen über tatsächliche Bildzeiten; NaN, wenn kein nutzbares Segment existiert, nie null");
    }

    /** Every tracking metric id with a six-part read, guide order. */
    static List<String> trackingMetricIds() {
        java.util.List<String> ids = new java.util.ArrayList<>();
        ids.add("tracking-speed");
        ids.addAll(SPECS.keySet());
        return Collections.unmodifiableList(ids);
    }

    /** Ids added by this file (trackingMetricIds minus tracking-speed). */
    static List<String> newTrackingMetricIds() {
        return Collections.unmodifiableList(
                new java.util.ArrayList<>(SPECS.keySet()));
    }

    /**
     * Six-part read for one tracking metric. {@code valueEn/valueDe} is
     * the caller's formatted readout; {@code observed} is the n behind
     * it (frames, players, passes — the spec's sample note says which)
     * and {@code total} its denominator where one exists (0 = none).
     * Zero observed or an unknown id is a refusal with counts, not a
     * zero reading. Data kind is stated by the caller, never upgraded:
     * pass TRACKING only for position-derived numbers.
     */
    static MetricExplainer.Explanation explain(String metricId, String label,
            String valueEn, String valueDe, int observed, int total,
            String sourceLabel, MetricExplainer.DataKind kind) {
        String id = metricId == null ? "" : metricId.trim();
        String name = MetricExplainer.clean(label, "This team/player");
        Spec spec = SPECS.get(id);
        if (spec == null) {
            return MetricExplainer.refused(new MetricExplainer.Explanation(
                    id.isEmpty() ? "tracking-unknown" : id,
                    "No explainer is registered for tracking metric \"" + id
                            + "\", so there is no guided read to show.",
                    "Für die Tracking-Kennzahl \"" + id + "\" ist kein "
                            + "Erklärer registriert, also gibt es keine "
                            + "geführte Lesart zu zeigen.",
                    "anything about quality; an unregistered metric is not "
                            + "a zero and must not be shown bare.",
                    "irgendetwas über Qualität; eine nicht registrierte "
                            + "Kennzahl ist keine Null und darf nicht nackt "
                            + "gezeigt werden.",
                    "n=" + Math.max(0, observed) + " supplied for an "
                            + "unregistered id; reliability insufficient.",
                    "n=" + Math.max(0, observed) + " für eine nicht "
                            + "registrierte ID geliefert; Zuverlässigkeit "
                            + "unzureichend.",
                    "register the metric id with its definition, then read it.",
                    "die Kennzahl-ID mit ihrer Definition registrieren, "
                            + "dann sie lesen.",
                    "What definition would this number need before it "
                            + "could say anything?",
                    "Welche Definition bräuchte diese Zahl, bevor sie "
                            + "irgendetwas sagen könnte?",
                    MetricExplainer.provenanceEn(sourceLabel, kind,
                            "unregistered tracking metric id"),
                    MetricExplainer.provenanceDe(sourceLabel, kind,
                            "nicht registrierte Tracking-Kennzahl-ID")));
        }
        int n = Math.max(0, observed);
        int denom = Math.max(n, total);
        if (n == 0) {
            return MetricExplainer.refused(new MetricExplainer.Explanation(id,
                    name + " has no " + id + " reading: n=0 observed"
                            + (denom > 0 ? " of " + denom : "") + ".",
                    name + " hat keine " + id + "-Lesart: n=0 beobachtet"
                            + (denom > 0 ? " von " + denom : "") + ".",
                    "that the value is zero or the quality absent; "
                            + "unobserved is absence of data, not a reading. "
                            + spec.notEn,
                    "dass der Wert null oder die Qualität abwesend ist; "
                            + "unbeobachtet ist fehlende Datenlage, keine "
                            + "Lesart. " + spec.notDe,
                    "n=0 observed" + (denom > 0 ? " of " + denom : "")
                            + "; reliability insufficient. " + spec.sampleEn,
                    "n=0 beobachtet" + (denom > 0 ? " von " + denom : "")
                            + "; Zuverlässigkeit unzureichend. " + spec.sampleDe,
                    spec.nextEn, spec.nextDe, spec.checkEn, spec.checkDe,
                    MetricExplainer.provenanceEn(sourceLabel, kind, spec.defEn),
                    MetricExplainer.provenanceDe(sourceLabel, kind, spec.defDe)));
        }
        double coverage = denom > n ? (double) n / denom : Double.NaN;
        String sampleEn = "n=" + n + " observed"
                + (denom > n ? " of " + denom + " (coverage "
                        + AnalysisConfidence.percent(coverage) + ")" : "")
                + "; reliability "
                + AnalysisConfidence.grade(n, coverage).label
                + " (n and coverage only). " + spec.sampleEn;
        String sampleDe = "n=" + n + " beobachtet"
                + (denom > n ? " von " + denom + " (Abdeckung "
                        + AnalysisConfidence.percent(coverage) + ")" : "")
                + "; Zuverlässigkeit "
                + MetricExplainer.gradeDe(AnalysisConfidence.grade(n, coverage))
                + " (nur n und Abdeckung). " + spec.sampleDe;
        return new MetricExplainer.Explanation(id,
                fill(spec.meansEn, name, MetricExplainer.clean(valueEn, "value not supplied")),
                fill(spec.meansDe, name, MetricExplainer.clean(valueDe, "Wert nicht geliefert")),
                spec.notEn, spec.notDe, sampleEn, sampleDe,
                spec.nextEn, spec.nextDe, spec.checkEn, spec.checkDe,
                MetricExplainer.provenanceEn(sourceLabel, kind, spec.defEn),
                MetricExplainer.provenanceDe(sourceLabel, kind, spec.defDe));
    }

    private static String fill(String template, String label, String value) {
        return template.replace("{label}", label).replace("{value}", value);
    }
}
