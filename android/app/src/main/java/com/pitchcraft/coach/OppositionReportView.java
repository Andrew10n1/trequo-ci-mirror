package com.pitchcraft.coach;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Lane M4 guided surface (12 Dec 2026): "Scout them yourself first."
 *
 * <p>The report is not a naked tool. The learner drafts the three threats plus a
 * pressing and a build-up expectation <em>before</em> anything is revealed, the
 * data grades the draft threat-by-threat and explains the gaps, then a second
 * mission asks which weak zone to attack before that section unlocks. Coach K can
 * challenge the draft where the data supports a challenge, and finishing both
 * missions records one portfolio evidence entry. A canonical worked example is
 * shown first when the canonical library is bundled.
 *
 * <p>Visual-first: shape / routes / weak-zone pitch diagrams are drawn from the
 * same numbers the text claims. Event-derived only — the captions say so.
 */
final class OppositionReportView {

    private final MainActivity a;
    private final KeyValueStore kv;
    // Static: MainActivity creates a fresh MatchLabScreen per showPage, so the
    // mission state must outlive one screen instance (process lifetime only).
    private static String team = "";
    private static final Set<String> draftThreats = new LinkedHashSet<>();
    private static String draftPressing = "";
    private static String draftLane = "";
    private static boolean revealed = false;
    private static String weakPick = "";
    private static boolean recorded = false;
    private static String coachLine = "";
    private static String draftWeak = "";
    private int stage = OppositionReport.STAGE_GUIDED;
    private boolean german;
    private Runnable rerender = () -> {};

    OppositionReportView(MainActivity activity, KeyValueStore kv) {
        this.a = activity;
        this.kv = kv;
    }

    void render(LinearLayout parent, Runnable onBack, Runnable rerender) {
        this.rerender = rerender;
        german = AnalysisConfidence.german();
        header(a, parent, german ? "SPIELSTUDIE · GEGNER" : "MATCH STUDY · OPPOSITION",
                german ? "Erst selbst scouten" : "Scout them yourself first", onBack);
        parent.addView(text(a, german
                        ? "Vorhersagen → aufdecken → erklären. Entwirf deine Lesart, bevor "
                                + "die Daten antworten — dort passiert das Lernen."
                        : "Predict → reveal → explain. Draft your read before the data "
                                + "answers back — that is where the learning is.",
                TrequoTheme.TEXT_BODY, MUTED, false));

        List<StatsBombStore.Match> matches = new StatsBombStore(kv).all();
        List<String> teams = OppositionReport.teamsIn(matches);
        if (teams.isEmpty()) {
            parent.addView(text(a, german
                            ? "Noch keine importierten StatsBomb-Spiele. Öffne zuerst die "
                                    + "Studien-Story oder importiere ein Spiel — dieser Bericht "
                                    + "entsteht nur aus importierten Ereignisdateien, nie erfunden."
                            : "No imported StatsBomb matches yet. Open the study story or "
                                    + "import a match first — this report is built only from "
                                    + "imported event files, never invented.",
                    TrequoTheme.TEXT_BODY, INK, false));
            return;
        }
        if (team.isEmpty() || !teams.contains(team)) team = teams.get(0);

        stage = OppositionReport.stageFor(passedScouts());
        parent.addView(text(a, OppositionReport.stageLabel(stage, german)
                + (german ? "  ·  Stufe 3 · Feedback folgt deinem Entwurf"
                        : "  ·  Stage 3 · Feedback follows your draft"),
                TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true));
        if (stage == OppositionReport.STAGE_GUIDED) workedExample(parent);

        LinearLayout pick = card(a, parent, 0);
        pick.addView(text(a, german ? "Gegnerteam (aus deinen importierten Spielen)"
                        : "Opposition team (from your imported matches)",
                TrequoTheme.TEXT_LABEL, MUTED, true));
        for (String t : teams) {
            final String candidate = t;
            pick.addView(button(a, t + (t.equals(team) ? " ✓" : ""), t.equals(team), () -> {
                team = candidate;
                draftThreats.clear(); draftPressing = ""; draftLane = "";
                revealed = false; weakPick = ""; draftWeak = ""; recorded = false; coachLine = "";
                rerender.run();
            }));
        }

        OppositionReport report = OppositionReport.build(matches, team);
        LinearLayout sample = card(a, parent, 0);
        sample.addView(text(a, report.sampleLine(german), TrequoTheme.TEXT_BODY, INK, false));
        String warn = report.thinWarning(german);
        if (!warn.isEmpty()) {
            sample.addView(text(a, "⚠ " + warn, TrequoTheme.TEXT_BODY, TrequoTheme.WARNING, true));
        }

        if (!revealed) {
            draftCard(parent);
            return;
        }
        revealCard(parent, report);
    }

    private int passedScouts() {
        int n = 0;
        try {
            for (PracticalPortfolio.LabEntry e : new PracticalPortfolioStore(kv).load().labEntries) {
                if (e != null && e.passed && e.sourceId != null
                        && e.sourceId.startsWith("opposition:")) n++;
            }
        } catch (Exception ignored) {
            // Unreadable portfolio reads as no evidence: guided, never unaided by accident.
        }
        return n;
    }

    private void workedExample(LinearLayout parent) {
        try {
            CanonicalLibrary.ensureLoaded(a);
            List<CanonicalLibrary.Match> all = CanonicalLibrary.all();
            if (all != null && !all.isEmpty()) {
                CanonicalLibrary.Match m = all.get(0);
                if (m.brief != null && !m.brief.isEmpty()) {
                    LinearLayout card = card(a, parent, 0);
                    card.addView(text(a, (german ? "Zuerst ein Beispiel — kanonisches Briefing: "
                                    : "Worked example first — canonical brief: ") + m.title(),
                            TrequoTheme.TEXT_LABEL, MUTED, true));
                    card.addView(text(a, m.brief, TrequoTheme.TEXT_BODY, INK, false));
                    if (m.teaches != null && !m.teaches.isEmpty()) {
                        card.addView(text(a, (german ? "Was es lehrt: " : "What it teaches: ")
                                        + m.teaches,
                                TrequoTheme.TEXT_CAPTION, MUTED, false));
                    }
                    return;
                }
            }
        } catch (Exception ignored) {
            // No canonical brief in this build: the mission still runs, honestly without one.
        }
    }

    private void draftCard(LinearLayout parent) {
        LinearLayout card = card(a, parent, TrequoTheme.accent());
        card.addView(text(a, german ? "Mission 1 — entwirf die drei Bedrohungen"
                        : "Mission 1 — draft the three threats",
                TrequoTheme.TEXT_HEADING, NAVY, true));
        card.addView(text(a, german
                        ? "Wähle genau drei Kanäle, die deiner Erwartung nach die "
                                + "Chancenerzeugung von " + team + " tragen. Der Bericht "
                                + "bleibt gesperrt, bis du dich festlegst."
                        : "Pick exactly three channels you expect to carry " + team
                                + "'s chance creation. The report stays locked until you commit.",
                TrequoTheme.TEXT_BODY, MUTED, false));
        for (int i = 0; i < OppositionReport.THREAT_IDS.length; i++) {
            final String id = OppositionReport.THREAT_IDS[i];
            boolean on = draftThreats.contains(id);
            card.addView(button(a, (on ? "✓ " : "")
                    + OppositionReport.threatLabel(id, german), on, () -> {
                if (draftThreats.contains(id)) draftThreats.remove(id);
                else if (draftThreats.size() < 3) draftThreats.add(id);
                else PremiumUi.toast(a, german ? "Drei Bedrohungen — erst eine abwählen"
                        : "Three threats — unpick one first");
                rerender.run();
            }));
        }
        card.addView(text(a, german
                        ? "Pressing-Erwartung (Pressings je 100 Gegnerpässe)"
                        : "Pressing expectation (pressures per 100 opponent passes)",
                TrequoTheme.TEXT_LABEL, MUTED, true));
        for (String band : new String[]{"low", "medium", "high"}) {
            final String b = band;
            String bandLabel = !german ? band : "low".equals(band) ? "niedrig"
                    : "medium".equals(band) ? "mittel" : "hoch";
            card.addView(button(a, bandLabel + (band.equals(draftPressing) ? " ✓" : ""),
                    band.equals(draftPressing), () -> { draftPressing = b; rerender.run(); }));
        }
        card.addView(text(a, german
                        ? "Aufbau-Erwartung (Spur, durch die ihre Progression kommt)"
                        : "Build-up expectation (lane their progression comes through)",
                TrequoTheme.TEXT_LABEL, MUTED, true));
        for (String lane : OppositionReport.LANES) {
            final String l = lane;
            card.addView(button(a, OppositionReport.laneLabel(lane, german)
                    + (lane.equals(draftLane) ? " ✓" : ""),
                    lane.equals(draftLane), () -> { draftLane = l; rerender.run(); }));
        }
        if (stage == OppositionReport.STAGE_GUIDED) {
            card.addView(text(a, german ? "Geführte Scouting-Fragen"
                            : "Guided scouting questions",
                    TrequoTheme.TEXT_LABEL, MUTED, true));
            for (String q : german ? OppositionReport.GUIDED_QUESTIONS_DE
                    : OppositionReport.GUIDED_QUESTIONS) {
                card.addView(text(a, "• " + q, TrequoTheme.TEXT_BODY, INK, false));
            }
        } else {
            card.addView(text(a, german
                            ? "Anzugreifende Schwachzone (ohne Hilfe — keine Hinweise)"
                            : "Weak zone to attack (unaided — no hints at this stage)",
                    TrequoTheme.TEXT_LABEL, MUTED, true));
            for (String lane : OppositionReport.LANES) {
                final String l = lane;
                card.addView(button(a, OppositionReport.laneLabel(lane, german)
                        + (lane.equals(draftWeak) ? " ✓" : ""),
                        lane.equals(draftWeak), () -> { draftWeak = l; rerender.run(); }));
            }
        }
        boolean ready = draftThreats.size() == 3 && !draftPressing.isEmpty() && !draftLane.isEmpty()
                && (stage == OppositionReport.STAGE_GUIDED || !draftWeak.isEmpty());
        card.addView(button(a, ready
                        ? (german ? "Stufe 3 · Feedback aufdecken und Entwurf bewerten"
                                : "Stage 3 · Reveal feedback and grade my draft")
                        : (german ? "Erst den ganzen Entwurf fertigstellen"
                                : "Finish the full draft first"),
                ready, () -> {
                    if (!ready) {
                        ActivityStage.banner(a, german
                            ? "Erst den Entwurf fertigstellen — vorhersagen vor dem Aufdecken"
                            : "Finish the draft first — predict before reveal");
                        return;
                    }
                    revealed = true;
                    rerender.run();
                }));
    }

    private void revealCard(LinearLayout parent, OppositionReport report) {
        OppositionReport.Draft draft = new OppositionReport.Draft(
                new ArrayList<>(draftThreats), draftPressing, draftLane);
        OppositionReport.Grade grade = report.grade(draft, german);

        LinearLayout graded = card(a, parent, TrequoTheme.accent());
        graded.addView(text(a, (german ? "Dein Entwurf, von den Daten bewertet — "
                        : "Your draft, graded by the data — ") + grade.score + "/" + grade.max,
                TrequoTheme.TEXT_HEADING, NAVY, true));
        for (String line : grade.lines) {
            graded.addView(text(a, line, TrequoTheme.TEXT_BODY, INK, false));
        }
        graded.addView(text(a, german
                        ? "Rubrik: Bedrohungen = Beobachtung, Pressing/Aufbau = "
                                + "Interpretation, Schwachzone = wo du angreifen würdest. "
                                + "Belege werden im Portfolio gespeichert, wenn beide "
                                + "Missionen fertig sind; ein bestandener Scout lässt das "
                                + "Gerüst nächstes Mal verblassen (Stufe 2)."
                        : "Rubric: threats = observation, pressing/build-up = "
                                + "interpretation, weak zone = where you would attack. Evidence "
                                + "is recorded to your portfolio when both missions finish; a "
                                + "passed scout fades the scaffolding next time (stage 2).",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        graded.addView(button(a, german ? "Coach K: fordere meinen Entwurf heraus"
                        : "Coach K: challenge my draft", false,
                () -> challenge(report, draft)));
        if (!coachLine.isEmpty()) {
            graded.addView(text(a, coachLine, TrequoTheme.TEXT_BODY, INK, false));
        }

        section(parent, german
                        ? "Form in Ballbesitz — aus Ereignissen abgeleitete Durchschnittsorte "
                                + "(kein Tracking, keine Formation)"
                        : "Shape in possession — event-derived average locations "
                                + "(not tracking, not a formation)",
                new PitchDiagram(a, PitchDiagram.SHAPE_IN, report), null);
        section(parent, german
                        ? "Form gegen den Ball — aus Ereignissen abgeleitete Durchschnittsorte"
                        : "Shape out of possession — event-derived average locations",
                new PitchDiagram(a, PitchDiagram.SHAPE_OUT, report),
                report.defensiveLineReading(german));
        section(parent, german ? "Pressing-Intensität und Trigger"
                        : "Pressing intensity and triggers", null, report.pressingLine(german));
        section(parent, german ? "Aufbauwege — progressive Pässe je Spur"
                        : "Build-up routes — progressive passes by lane",
                new PitchDiagram(a, PitchDiagram.ROUTES, report),
                report.directionReading(german) + (report.topNetworkEdge.isEmpty() ? ""
                        : (german ? " Meistgenutzte Passverbindung (aus Annahmen "
                                        + "abgeleitet, eine Untergrenze): "
                                : " Most-used pass link (receipt-derived, a lower bound): ")
                                + report.topNetworkEdge + " x" + report.topNetworkEdgeCount + "."));
        StringBuilder chances = new StringBuilder(report.chanceLine(german));
        for (OppositionReport.Threat t : report.threats) {
            chances.append("\n• ").append(t.line(team, german));
        }
        section(parent, german ? "Profil der Chancenerzeugung" : "Chance creation profile",
                null, chances.toString());
        StringBuilder sp = new StringBuilder();
        if (report.setPieceSummaries.isEmpty()) {
            sp.append(german
                    ? "Keine Ereignisse außerhalb des offenen Spiels in dieser Stichprobe."
                    : "No non-regular-play events in this sample.");
        }
        for (String l : report.setPieceLines(german)) {
            if (sp.length() > 0) sp.append('\n');
            sp.append("• ").append(l);
        }
        section(parent, german ? "Bedrohungen aus ruhenden Bällen" : "Set-piece threats",
                null, sp.toString());

        if (weakPick.isEmpty() && stage == OppositionReport.STAGE_OWN && !draftWeak.isEmpty()) {
            weakPick = draftWeak;
        }
        if (weakPick.isEmpty()) {
            LinearLayout mission = card(a, parent, TrequoTheme.accent());
            mission.addView(text(a, german ? "Mission 2 — wähle die anzugreifende Schwachzone"
                            : "Mission 2 — pick the weak zone to attack",
                    TrequoTheme.TEXT_HEADING, NAVY, true));
            mission.addView(text(a, german
                            ? "Aus welcher Spur erzeugen Gegner gegen " + team
                                    + " das meiste xG? Lege dich fest, bevor der "
                                    + "Schwachzonen-Abschnitt sich öffnet."
                            : "Which lane do opponents create the most xG from against "
                                    + team + "? Commit before the weak-zone section unlocks.",
                    TrequoTheme.TEXT_BODY, MUTED, false));
            for (String lane : OppositionReport.LANES) {
                final String l = lane;
                mission.addView(button(a, german
                                ? "Spur " + OppositionReport.laneLabel(lane, true) + " angreifen"
                                : "Attack the " + lane + " lane", false, () -> {
                    weakPick = l;
                    rerender.run();
                }));
            }
            return;
        }

        OppositionReport.Grade weak = report.gradeWeakZone(weakPick, german);
        LinearLayout weakCard = card(a, parent, TrequoTheme.accent());
        weakCard.addView(text(a, german ? "Schwachzonen — wo Gegner xG erzeugen"
                        : "Weak zones — where opponents create xG",
                TrequoTheme.TEXT_HEADING, NAVY, true));
        weakCard.addView(new PitchDiagram(a, PitchDiagram.WEAK, report));
        for (String line : weak.lines) {
            weakCard.addView(text(a, line, TrequoTheme.TEXT_BODY, INK, false));
        }

        if (!recorded) {
            recorded = true;
            recordEvidence(report, grade, weak);
        }

        LinearLayout export = card(a, parent, 0);
        export.addView(text(a, german ? OppositionReport.LICENCE_LINE_DE
                        : OppositionReport.LICENCE_LINE,
                TrequoTheme.TEXT_CAPTION, MUTED, false));
        export.addView(button(a, german ? "Bericht teilen (Text)" : "Share report (text)", false,
                () -> share("text/plain", report.toText(german),
                        german ? "Gegnerbericht teilen" : "Share opposition report")));
        export.addView(button(a, german ? "Bericht teilen (HTML-Seite)"
                        : "Share report (HTML page)", false,
                () -> share("text/html", report.toHtml(german),
                        german ? "Gegnerbericht teilen" : "Share opposition report")));
        export.addView(text(a, german
                        ? "Nächster Schritt auf der Datenleiter: mit einem zweiten Team "
                                + "wiederholen, dann Entwürfe vergleichen — deine bewerteten "
                                + "Lesarten stehen in deinen Portfolio-Belegen."
                        : "Next step on the data ladder: repeat on a second team, then "
                                + "compare drafts — your graded reads are in your portfolio "
                                + "evidence.",
                TrequoTheme.TEXT_CAPTION, MUTED, false));
    }

    private void section(LinearLayout parent, String title, View diagram, String body) {
        LinearLayout card = card(a, parent, 0);
        card.addView(text(a, title, TrequoTheme.TEXT_HEADING, NAVY, true));
        if (diagram != null) card.addView(diagram);
        if (body != null && !body.isEmpty()) {
            card.addView(text(a, body, TrequoTheme.TEXT_BODY, INK, false));
        }
    }

    private void challenge(OppositionReport report, OppositionReport.Draft draft) {
        StringBuilder answer = new StringBuilder("My opposition draft on ").append(team).append(": threats ");
        for (String id : draft.threatIds) answer.append(report.threatById(id).label).append("; ");
        answer.append("pressing ").append(draft.pressingBand)
                .append("; build-up through the ").append(draft.buildUpLane).append(" lane.");
        List<String> data = new ArrayList<>();
        data.add(report.sampleLine(german));
        data.add(report.pressingLine(german));
        data.add(report.chanceLine(german));
        data.add(report.directionReading(german));
        new CoachKChallenge(a.coachAsk()).request(answer.toString(),
                "opposition-report:" + team,
                "Guided opposition scouting mission; grade the draft against the recorded data only.",
                data, new Challenger.Callback() {
                    @Override public void onChallenge(Challenger.Challenge challenge) {
                        coachLine = "Coach K: " + challenge.text;
                        rerender.run();
                    }
                    @Override public void onUnavailable(String reason) {
                        coachLine = reason + (german
                                ? " — die Datenbewertung oben gilt trotzdem."
                                : " — the data grade above still stands.");
                        rerender.run();
                    }
                });
    }

    private void recordEvidence(OppositionReport report, OppositionReport.Grade grade,
            OppositionReport.Grade weak) {
        PracticalPortfolio.LabEntry e = PracticalPortfolio.lab(
                PracticalPortfolio.LabEntry.KIND_ASSESSED,
                "Opposition scout: " + team,
                "Draft graded " + grade.score + "/" + grade.max + "; weak zone "
                        + weak.score + "/" + weak.max + ". " + report.sampleLine(),
                grade.passed() && weak.passed(), "opposition:" + team);
        if (e == null) return;
        PracticalPortfolioStore store = new PracticalPortfolioStore(kv);
        PracticalPortfolio portfolio = store.load();
        portfolio.labEntries.add(e);
        ActivityStage.banner(a, store.save(portfolio) ? "Recorded in your portfolio evidence" : "Not saved on this device");
    }

    private void share(String type, String body, String chooser) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType(type);
        send.putExtra(Intent.EXTRA_SUBJECT, "Opposition report — " + team);
        send.putExtra(Intent.EXTRA_TEXT, body);
        try {
            a.startActivity(Intent.createChooser(send, chooser));
        } catch (Exception e) {
            PremiumUi.toast(a, "Nothing on this device can share this");
        }
    }

    /** Pitch diagram drawn from the report's own numbers; content description carries them too. */
    // Programmatic-only view (this app inflates no XML layouts); the activity-bound constructor is the
    // only entry point, so a tools constructor would need invented data.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class PitchDiagram extends View {
        static final int SHAPE_IN = 0, SHAPE_OUT = 1, ROUTES = 2, WEAK = 3;
        private final int mode;
        private final OppositionReport report;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PitchDiagram(MainActivity a, int mode, OppositionReport report) {
            super(a);
            this.mode = mode;
            this.report = report;
            setMinimumHeight(PremiumUi.dp(a, 190));
            setContentDescription(describe());
        }

        private String describe() {
            boolean german = AnalysisConfidence.german();
            if (mode == ROUTES) {
                return (german ? "Aufbauwege. " : "Build-up routes. ")
                        + report.directionReading(german);
            }
            if (mode == WEAK) {
                return (german ? "Schwachzonen. " : "Weak zones. ") + report.weakLine(german);
            }
            List<OppositionReport.ShapePoint> pts =
                    mode == SHAPE_IN ? report.shapeIn : report.shapeOut;
            StringBuilder sb = new StringBuilder(german
                    ? (mode == SHAPE_IN ? "Aus Ereignissen abgeleitete Form in Ballbesitz: "
                            : "Aus Ereignissen abgeleitete Form gegen den Ball: ")
                    : (mode == SHAPE_IN ? "Event-derived shape in possession: "
                            : "Event-derived shape out of possession: "));
            for (OppositionReport.ShapePoint p : pts) {
                sb.append(p.player).append(german ? " bei " : " at ")
                        .append(Math.round(p.x)).append(',')
                        .append(Math.round(p.y)).append(" (n=").append(p.events).append("); ");
            }
            return sb.toString();
        }

        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            setMeasuredDimension(width, Math.max(getMinimumHeight(), width * 2 / 3));
        }

        @Override protected void onDraw(Canvas canvas) {
            float sx = getWidth() / 120f, sy = getHeight() / 80f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.PITCH_DARK_3);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            if (mode == WEAK) {
                double max = Math.max(0.01, report.weakZones.get(0).xg);
                for (OppositionReport.Zone z : report.weakZones) {
                    float y0 = "left".equals(z.lane) ? 0 : "centre".equals(z.lane) ? 26.7f : 53.3f;
                    paint.setColor(TrequoTheme.TACTICAL_DANGER);
                    paint.setAlpha((int) (40 + 180 * z.xg / max));
                    canvas.drawRect(80 * sx, y0 * sy, 120 * sx, (y0 + 26.7f) * sy, paint);
                    paint.setAlpha(255);
                    paint.setColor(PremiumUi.CREAM);
                    paint.setTextSize(PremiumUi.CAPTION_SP * getResources().getDisplayMetrics().density / 2f);
                    boolean german = AnalysisConfidence.german();
                    canvas.drawText(OppositionReport.laneLabel(z.lane, german) + " "
                                    + OppositionReport.fmt(z.xg, german) + " xG",
                            84 * sx, (y0 + 15) * sy, paint);
                }
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor((PremiumUi.CREAM & PremiumUi.RGB_MASK) | PremiumUi.ALPHA_80);
            paint.setStrokeWidth(2f);
            canvas.drawRect(1, 1, getWidth() - 1, getHeight() - 1, paint);
            canvas.drawLine(60 * sx, 0, 60 * sx, getHeight(), paint);
            canvas.drawCircle(60 * sx, 40 * sy, 10 * sx, paint);
            if (mode == SHAPE_IN || mode == SHAPE_OUT) {
                List<OppositionReport.ShapePoint> pts =
                        mode == SHAPE_IN ? report.shapeIn : report.shapeOut;
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(PremiumUi.LABEL_SP * getResources().getDisplayMetrics().density / 2f);
                for (OppositionReport.ShapePoint p : pts) {
                    paint.setColor(TrequoTheme.accent());
                    canvas.drawCircle((float) p.x * sx, (float) p.y * sy, 7f, paint);
                    paint.setColor(PremiumUi.CREAM);
                    String name = p.player;
                    int sp = name.lastIndexOf(' ');
                    if (sp > 0) name = name.substring(sp + 1);
                    canvas.drawText(name, (float) p.x * sx - 14f, (float) p.y * sy - 10f, paint);
                }
            } else if (mode == ROUTES) {
                int total = Math.max(1, report.progressiveByLane[0]
                        + report.progressiveByLane[1] + report.progressiveByLane[2]);
                float[] ys = {13.3f, 40f, 66.7f};
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(TrequoTheme.accent());
                paint.setTextSize(PremiumUi.LABEL_SP * getResources().getDisplayMetrics().density / 2f);
                for (int i = 0; i < 3; i++) {
                    paint.setStrokeWidth(2f + 10f * report.progressiveByLane[i] / total);
                    canvas.drawLine(20 * sx, ys[i] * sy, 100 * sx, ys[i] * sy, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(PremiumUi.CREAM);
                    canvas.drawText(OppositionReport.laneLabel(OppositionReport.LANES[i],
                                    AnalysisConfidence.german())
                                    + " " + report.progressiveByLane[i],
                            52 * sx, ys[i] * sy - 8f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(TrequoTheme.accent());
                }
            }
        }
    }
}
