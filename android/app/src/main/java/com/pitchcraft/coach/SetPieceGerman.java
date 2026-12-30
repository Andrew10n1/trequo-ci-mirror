package com.pitchcraft.coach;

import java.util.Map;

/** German display text for {@link SetPieceAnalysis} (EN data tokens stay
 * canonical; only display maps). Split out 2026-12-29 train 12 so the
 * analysis file stays under the C-13 god-file ceiling. */
final class SetPieceGerman {

    private SetPieceGerman() { }

    // ---- German display tokens (EN data tokens stay canonical) ----
    static String kindDe(String kind) {
        if (SetPieceAnalysis.KIND_CORNER.equals(kind)) return "Ecke";
        if (SetPieceAnalysis.KIND_FREE_KICK.equals(kind)) return "Freistoß";
        return kind;
    }

    static String zoneDe(String zone) {
        if (SetPieceAnalysis.ZONE_NEAR.equals(zone)) return "kurzer Pfosten";
        if (SetPieceAnalysis.ZONE_FAR.equals(zone)) return "langer Pfosten";
        if (SetPieceAnalysis.ZONE_PENALTY_SPOT.equals(zone)) return "Elfmeterpunkt";
        if (SetPieceAnalysis.ZONE_EDGE.equals(zone)) return "Strafraumkante";
        if (SetPieceAnalysis.ZONE_SHORT.equals(zone)) return "kurz / recycelt";
        if (SetPieceAnalysis.ZONE_OUT.equals(zone)) return "raus / überzogen";
        if (SetPieceAnalysis.ZONE_UNKNOWN.equals(zone)) return "unbekannt";
        return zone;
    }

    static String footDe(String foot) {
        if ("left foot".equals(foot)) return "linker Fuß";
        if ("right foot".equals(foot)) return "rechter Fuß";
        if ("unknown foot".equals(foot)) return "unbekannter Fuß";
        return foot;
    }

    static String swingDe(String swing) {
        if ("inswinging".equals(swing)) return "hereindrehend";
        if ("outswinging".equals(swing)) return "herausdrehend";
        if ("straight".equals(swing)) return "gerade";
        return swing;
    }

    static String contactDe(String firstContact) {
        if ("attacking".equals(firstContact)) return "angreifend";
        if ("defending".equals(firstContact)) return "verteidigend";
        return firstContact;
    }

    static String contactTypeDe(String lowerType) {
        if ("shot".equals(lowerType)) return "Schuss";
        if ("clearance".equals(lowerType)) return "Klärung";
        if ("ball receipt*".equals(lowerType) || "ball receipt".equals(lowerType)) return "Ballannahme";
        if ("ball recovery".equals(lowerType)) return "Balleroberung";
        if ("duel".equals(lowerType)) return "Zweikampf";
        if ("interception".equals(lowerType)) return "Abfangen";
        if ("block".equals(lowerType)) return "Block";
        if ("miscontrol".equals(lowerType)) return "Ballverlust";
        if ("goal keeper".equals(lowerType)) return "Torwart";
        return lowerType;
    }

    static String outcomeDe(String outcome) {
        if ("Goal".equals(outcome)) return "Tor";
        if ("Saved".equals(outcome)) return "Gehalten";
        if ("Off T".equals(outcome)) return "Daneben";
        if ("Blocked".equals(outcome)) return "Geblockt";
        if ("Post".equals(outcome)) return "Pfosten";
        if ("Saved to Post".equals(outcome)) return "Gehalten an den Pfosten";
        if ("Wayward".equals(outcome)) return "Weit daneben";
        return outcome;
    }

        static String threatReading(SetPieceAnalysis.Threat t, String team) {
        String name = team == null || team.isEmpty() ? "Dieses Team" : team;
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(" aus Eck- / Freistoßphasen in dieser Datei: ")
                .append(t.shotsFor).append(t.shotsFor == 1 ? " Schuss, " : " Schüsse, ")
                .append(SetPieceAnalysis.formatXg(t.xgFor, true)).append(" xG, ").append(t.goalsFor)
                .append(t.goalsFor == 1 ? " Tor" : " Tore")
                .append("; dagegen: ").append(t.shotsAgainst)
                .append(t.shotsAgainst == 1 ? " Schuss, " : " Schüsse, ")
                .append(SetPieceAnalysis.formatXg(t.xgAgainst, true)).append(" xG, ").append(t.goalsAgainst)
                .append(t.goalsAgainst == 1 ? " Tor. " : " Tore. ");
        if (!t.outcomesFor.isEmpty()) {
            sb.append("Ihre Schussergebnisse: ");
            boolean first = true;
            for (Map.Entry<String, Integer> e : t.outcomesFor.entrySet()) {
                if (!first) sb.append(", ");
                first = false;
                sb.append(outcomeDe(e.getKey())).append(" ×").append(e.getValue());
            }
            sb.append(". ");
        }
        sb.append("Phasenschüsse — ein direkter Freistoß und ein Schuss nach zweitem Ball "
                + "zählen beide; xG ist das des Anbieters, summiert.");
        return sb.toString();
    }

    static String reportReading(SetPieceAnalysis.Report r) {
        String name = r.team.isEmpty() ? "Dieses Team" : r.team;
        if (r.deliveries.isEmpty() && r.against.isEmpty()) {
            if (r.passTypeMissing) {
                return "Keine Eck- oder Freistoßhereingabe ist in dieser Datei erkennbar — "
                        + "sie trägt keinen Passtyp (ältere oder gekürzte Stichprobe), und eine "
                        + "Hereingabe wird nie erfunden. " + r.threat.reading(r.team, true);
            }
            return "Keine Eck- oder Freistoßhereingabe für eines der Teams in dieser Datei "
                    + "aufgezeichnet. " + r.threat.reading(r.team, true);
        }
        StringBuilder sb = new StringBuilder();
        sb.append(name).append(": ").append(r.corners())
                .append(r.corners() == 1 ? " Ecke, " : " Ecken, ")
                .append(r.freeKicks()).append(r.freeKicks() == 1 ? " Freistoßhereingabe" : " Freistoßhereingaben")
                .append(" in dieser Datei");
        if (r.deliveries.size() < SetPieceAnalysis.THIN) {
            sb.append(" — zu dünn, um eine Routine daraus zu lesen (n < ").append(SetPieceAnalysis.THIN).append(")");
        }
        sb.append(". ");
        if (!r.deliveries.isEmpty()) {
            sb.append("Am häufigsten angegriffen: ").append(zoneDe(r.modalZone())).append(" (")
                    .append(r.zoneCount(r.modalZone())).append(" von ").append(r.deliveries.size())
                    .append("). ");
        }
        if (r.contactKnown() > 0) {
            sb.append("Angreifender erster Kontakt ").append(r.attackingFirst()).append(" von ")
                    .append(r.contactKnown()).append(" bekannt");
            int unknown = r.deliveries.size() - r.contactKnown();
            if (unknown > 0) sb.append(" (").append(unknown).append(" unbekannt)");
            sb.append(". ");
        } else if (!r.deliveries.isEmpty()) {
            sb.append("Erster Kontakt ist in dieser Datei nie bekannt — die behaltenen "
                    + "Ereignisse sind zu spärlich, um es zu entscheiden. ");
        }
        sb.append(r.threat.reading(r.team, true));
        return sb.toString();
    }

    static String coachingRead(SetPieceAnalysis.Delivery d) {
        StringBuilder sb = new StringBuilder();
        if ("inswinging".equals(d.swing)) {
            sb.append("eine hereindrehende Hereingabe krümmt sich zum Tor, also entscheiden "
                    + "die Ausgangsposition des Torwarts und der Läufer am kurzen Pfosten");
        } else if ("outswinging".equals(d.swing)) {
            sb.append("eine herausdrehende Hereingabe bewegt sich vom Tor weg, also greifen "
                    + "Angreifer den Ball im Lauf an und der Torwart bleibt zu Hause");
        } else if ("straight".equals(d.swing)) {
            sb.append("bei einer geraden Hereingabe geht es um Tempo und das Timing des "
                    + "ersten Läufers, nicht um Drehung");
        } else {
            sb.append("mit unbekannter Drehung lies nur die Zone und den ersten Kontakt — "
                    + "erfinde die Drehung nicht");
        }
        sb.append("; der Ball ging in die Zone ").append(zoneDe(d.zone)).append(" und das ")
                .append(contactDe(d.firstContact)).append(" Team traf ihn zuerst");
        if ("defending".equals(d.firstContact)) {
            sb.append(", also gewann die Routine ihr erstes Duell nicht, wofür auch immer sie entworfen war");
        } else if (d.linkedShots > 0) {
            sb.append(" und es wurde ein Schuss — erster Kontakt plus Abschluss ist die funktionierende Routine");
        } else {
            sb.append(" aber kein Schuss folgte innerhalb von " + SetPieceAnalysis.SHOT_LINK_SECONDS
                    + " Sekunden — den Kontakt zu gewinnen ist nicht dasselbe wie die Chance zu schaffen");
        }
        sb.append(".");
        return sb.toString();
    }

    // ---- Mission prompt / grade (DE; EN data tokens stay canonical) ----
    static String missionPrompt(SetPieceAnalysis.Mission m) {
        SetPieceAnalysis.Delivery d = m.delivery;
        StringBuilder sb = new StringBuilder();
        sb.append("Mission — wo wird diese Hereingabe angegriffen? ")
                .append(d.minute).append("' ").append(kindDe(d.kind)).append(", ")
                .append(m.report.team.isEmpty() ? "das Fokus-Team" : m.report.team);
        if (!d.taker.isEmpty()) sb.append(", ausgeführt von ").append(d.taker);
        sb.append(" (").append(footDe(d.foot)).append(", ")
                .append(d.swingLabel(true)).append(").");
        sb.append(" Lege dich auf eine Zone und ein Team für den ersten Kontakt fest "
                + "und sage warum — dann aufdecken. Zuerst die Team-Lesart: Welche Zone "
                + "greifen sie in dieser Datei am häufigsten an?");
        return sb.toString();
    }

    static String missionUnaidedPrompt(SetPieceAnalysis.Mission m) {
        SetPieceAnalysis.Delivery d = m.delivery;
        return "Versuch es allein — diesmal keine Hinweise. " + d.minute
                + "' " + kindDe(d.kind) + ", ausgeführt von "
                + (d.taker.isEmpty() ? "dem Schützen" : d.taker)
                + " (" + footDe(d.foot) + ", " + d.swingLabel(true)
                + "). Lege die volle Lesart fest: angegriffene Zone, Team mit "
                + "erstem Kontakt und ihre Routinezone. Dann aufdecken.";
    }

    /** Returns {explanation, evidence} in German for a graded mission. */
    static String[] missionGradeText(SetPieceAnalysis.Mission m, String predictedZone,
            String predictedContact, String predictedModalZone, String why,
            boolean zoneRight, boolean contactRight, String modal,
            boolean modalRight, int score) {
        SetPieceAnalysis.Delivery d = m.delivery;
        SetPieceAnalysis.Report r = m.report;
        StringBuilder sb = new StringBuilder();
        sb.append(zoneRight ? "Zone richtig. " : "Zone verfehlt. ");
        sb.append("Sie ging in die Zone ").append(zoneDe(d.zone));
        if (!zoneRight) {
            int n = r.zoneCount(d.zone);
            int total = r.deliveries.size();
            sb.append(", nicht ").append(zoneDe(predictedZone)).append(" — ")
                    .append(r.team.isEmpty() ? "dieses Team" : r.team)
                    .append(" griff die Zone ").append(zoneDe(d.zone)).append(" ")
                    .append(n).append(" von ").append(total)
                    .append(" Mal in dieser Datei an, also ")
                    .append(total == 0 ? "gibt es keine Basisrate, auf die man sich stützen kann"
                            : n * 4 >= total
                                    ? "ist sie ein regelmäßiges Ziel, keine Überraschung"
                                    : "ist sie hier ein seltenes Ziel — eine bestimmte Routine, "
                                            + "nicht ihre Gewohnheit");
        }
        sb.append(". ");
        sb.append(contactRight ? "Erster Kontakt richtig: " : "Erster Kontakt verfehlt: ");
        sb.append("das ").append(contactDe(d.firstContact)).append(" Team traf sie zuerst");
        if (!d.firstContactPlayer.isEmpty()) {
            sb.append(" (").append(d.firstContactPlayer).append(")");
        }
        sb.append(" — angreifender erster Kontakt ist ").append(r.attackingFirst())
                .append(" von ").append(r.contactKnown())
                .append(" bekannt für dieses Team in dieser Datei, also ")
                .append(r.contactKnown() > 0 && r.attackingFirst() * 2 >= r.contactKnown()
                        ? "sind die Angreifer hier die Basisrate"
                        : "ist die Verteidigung hier die Basisrate")
                .append(". ");
        sb.append(modalRight ? "Team-Lesart richtig: " : "Team-Lesart verfehlt: ");
        sb.append("ihre am häufigsten angegriffene Zone ist ").append(zoneDe(modal))
                .append(" (").append(r.zoneCount(modal)).append(" von ")
                .append(r.deliveries.size()).append("). ");
        sb.append(coachingRead(d));
        if (why != null && !why.trim().isEmpty()) {
            sb.append(" Deine Begründung — \"").append(why.trim())
                    .append("\" — wird mit dem Beleg festgehalten; die Daten bewerteten "
                            + "die Vorhersage, nicht die Begründung.");
        }
        sb.append(" Coach-K-Challenge: Verteidige deine Zonenwahl gegen die Basisrate — "
                + "was müsste an der Manndeckung wahr sein, damit deine Zone beim "
                + "nächsten Mal die richtige Wahl ist?");
        String evidence = "Vorhersage " + zoneDe(predictedZone) + " / "
                + contactDe(predictedContact) + " erster Kontakt / Modalzone "
                + zoneDe(predictedModalZone) + "; tatsächlich " + zoneDe(d.zone)
                + " / " + contactDe(d.firstContact) + " / Modalzone " + zoneDe(modal)
                + " (" + d.minute + "' " + kindDe(d.kind) + ", " + r.deliveries.size()
                + " Hereingaben in der Datei). Punktzahl " + score + "/3."
                + (why == null || why.trim().isEmpty() ? "" : " Warum: " + why.trim());
        return new String[]{sb.toString(), evidence};
    }
}
