package com.pitchcraft.coach;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Coach K viva screen (Wave 3, lane W5.1, 12 Dec 2026): examiner-style spoken
 * defence of his own decisions. One page, the owner learning loop throughout:
 * 1 GUIDED worked viva transcript (labelled example) + sentence starters →
 * 2 TRY ON MY OWN prompted, then unaided as scaffolding fades per decision
 * type → 3 FEEDBACK deterministic rubric citing his committed words, Coach K
 * AI examiner questions/reading labelled separately, evidence filed, a
 * "tested next time" follow-up set.
 *
 * <p>Voice honesty, enforced in behaviour not just copy:
 * <ul>
 *   <li>Listening state is shown only from the recogniser's own callbacks
 *       ({@code onReadyForSpeech} / {@code onBeginningOfSpeech}); there is no
 *       fake listening state, and every recogniser error is named plainly.</li>
 *   <li>Availability and the microphone permission are checked at tap time.
 *       No recogniser on the device, or permission declined, leaves typing —
 *       which is always present and counts exactly the same.</li>
 *   <li>The transcript lands in the editable draft. He fixes mishearings
 *       before committing; grading cites the committed words, and the raw
 *       transcript is kept beside them in the record.</li>
 *   <li>Audio goes to the device's speech service, disclosed on the page
 *       ({@link CoachKViva#VOICE_DISCLOSURE}); offline recognition is
 *       requested where supported, never promised.</li>
 * </ul>
 *
 * <p>Coach K honesty: examiner questions start deterministic (Trequo's rules,
 * labelled). "Ask Coach K to examine" sends the committed words through the
 * existing {@link CoachAsk} and only a real reply replaces the question,
 * labelled AI. Unconfigured/offline keeps the deterministic question and
 * says so — no fake Coach K reply is ever produced here. The thread lane's
 * store and memory are untouched; this page writes only {@code viva.*} keys.
 */
final class CoachKVivaScreen {

    private CoachKVivaScreen() {
    }

    private static final int REQ_RECORD_AUDIO = 4711;

    // Survives in-page re-renders (showPage recreates the page each time).
    private static String draft = "";
    private static String voiceRaw = "";
    private static String voiceStatus = "";
    private static String coachError = "";
    private static boolean askingCoach;
    private static int coachToken;
    private static boolean showWorked;
    private static SpeechRecognizer recognizer;
    private static boolean listening;
    // Audit C-11: weak refs only — statics must not pin an Activity/view
    // tree across recreation. Generation drops callbacks from a recogniser
    // that a newer listen (or leaving) has superseded.
    private static java.lang.ref.WeakReference<EditText> draftViewRef;
    private static java.lang.ref.WeakReference<TextView> voiceStatusViewRef;
    private static int listenGeneration;

    private static EditText draftView() {
        return draftViewRef == null ? null : draftViewRef.get();
    }
    private static TextView voiceStatusView() {
        return voiceStatusViewRef == null ? null : voiceStatusViewRef.get();
    }
    /** Late recogniser callbacks repaint only if the learner is still here. */
    private static void showVivaIfCurrent(MainActivity a) {
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        if (!"viva".equals(a.page)) return;
        a.showPage("viva");
    }

    // ------------------------------------------------- exhibit grammar
    // Coachk4 (2026-12-30): the viva was the last Coach K room still
    // painted in the old grammar -- addCallout boxes, card buttons,
    // section titles, slab primary, EN-only chrome -- while coachk1-3
    // rebuilt every other room. It now paints with the same shared
    // plaque helpers as CoachKScreen: numbered plaque rooms, serif
    // heads, quiet labels, plaque rows/fields, gold once per room
    // (commit). Handlers, storage keys, voice logic and evidence
    // safeguards are unchanged; only container grammar + EN/DE chrome.

    /** Pure headline pin (coachk4): EN/DE, two lines, no truncation. */
    static String vivaHeadline(boolean german) {
        return german ? "Verteidige die Entscheidung.\nLaut."
                : "Defend the decision.\nOut loud.";
    }

    /** Coachk8 pure pins: verdict + rubric-total lines EN/DE.
     *  Weakest is named by its element label, never the raw
     *  engine id that used to leak into both frames. */
    static String verdictLine(boolean german, int percent, int turns) {
        return german
                ? "Deterministische Rubrik \u00fcber " + turns + " Z\u00fcge: "
                        + percent + "% \u2014 Vorbereitungsbeleg, kein Lizenzergebnis."
                : "Deterministic rubric across " + turns + " turns: "
                        + percent + "% \u2014 preparation evidence, not a licence result.";
    }

    static String rubricTotalLine(boolean german, int total, int max,
                                  String weakestLabel) {
        return german
                ? "Zug gesamt " + total + "/" + max + " \u00b7 schw\u00e4chstes: "
                        + weakestLabel + " \u2014 die n\u00e4chste Frage fordert es heraus."
                : "Turn total " + total + "/" + max + " \u00b7 weakest: "
                        + weakestLabel + " \u2014 the next question challenges it.";
    }

    /** Coachk7 pure pin: viva unavailable-state copy EN/DE. */
    /** Coachk20: entrance honest line <=12 words; the
     *  full disclosure hangs in the evidence room, never
     *  deleted. Pure pin. */
    static String vivaEntranceLine(boolean german) {
        return german
                ? "Vorbereitung, keine Lizenzpr\u00fcfung. KI-Fragen gekennzeichnet."
                : "Preparation, not a licence. AI questions labelled.";
    }
    /** Question-source words (coachk22): a deterministic
     *  question is not an offline state. Offline is said
     *  only when Coach K is not set up; set up, the rules
     *  question is labelled as the rules' and Coach K as
     *  available below. AI questions keep their label.
     *  Pure pin. */
    static String questionSourceLine(boolean german,
            boolean aiQuestion, boolean configured) {
        return questionSourceLine(german, aiQuestion,
                configured ? 2 : 0);
    }

    /** Endpoint state as this room can prove it (coachk23):
     *  2 = ready (valid tutor endpoint, install token
     *  mints), 1 = saved but unproven here (valid endpoint
     *  that needs a token this room cannot see), 0 = none
     *  or invalid. The old endpoint-nonempty test called
     *  an invalid address "set up" and promised an examiner
     *  that could never answer. Pure pin. */
    static int endpointKind(String endpoint) {
        CoachApi.Setup setup = CoachApi.setupState(endpoint, "", "");
        if (CoachApi.isReady(setup)) return 2;
        return setup == CoachApi.Setup.MISSING_TOKEN ? 1 : 0;
    }

    static String questionSourceLine(boolean german,
            boolean aiQuestion, int endpointKind) {
        if (aiQuestion) return german
                ? "Coach K (KI-Pr\u00fcfer) \u2014 KI-generiert und ungepr\u00fcft. Er befragt die "
                + "Worte, die du festgelegt hast; er hat weder das Spiel noch die "
                + "Einheit noch dich als Trainer gesehen."
                : CoachKViva.AI_LABEL;
        if (endpointKind <= 0) return offlineLabelText(german);
        if (endpointKind == 1) return german
                ? "Diese Pr\u00fcferfrage kommt aus Trequos eigenen Regeln, gerichtet auf "
                + "die schw\u00e4chste Stelle deiner letzten Antwort. Ein Endpunkt ist "
                + "gespeichert; ob Coach K damit antworten kann, zeigt erst das Fragen "
                + "unten. Nichts hier ist eine Antwort von Coach K."
                : "This examiner question comes from Trequo's own rules, aimed at "
                + "the weakest part of your last answer. An endpoint is saved; whether "
                + "Coach K can answer through it is only proven by asking below. "
                + "Nothing here is a Coach K reply.";
        return german
                ? "Diese Pr\u00fcferfrage kommt aus Trequos eigenen Regeln, gerichtet auf "
                + "die schw\u00e4chste Stelle deiner letzten Antwort. Coach K ist "
                + "eingerichtet und kann unten stattdessen pr\u00fcfen. Nichts hier "
                + "ist eine Antwort von Coach K."
                : "This examiner question comes from Trequo's own rules, aimed at "
                + "the weakest part of your last answer. Coach K is set up and "
                + "can examine instead below. Nothing here is a Coach K reply.";
    }

    static String noQuestionText(boolean german) {
        return german ? "Coach K lieferte keine Frage. "
                : "Coach K returned no question. ";
    }

    /** Abandon asks first when words stand (coachk24):
     *  one tap destroyed committed turns and the typed
     *  defence with no confirm -- the memory room has
     *  asked before deleting since route audit (b).
     *  An untouched viva still leaves in one tap. Pure. */
    static boolean abandonNeedsConfirm(int turns,
            boolean draftEmpty) {
        return turns > 0 || !draftEmpty;
    }
    static String abandonTitle(boolean german) {
        return german ? "Dieses Viva abbrechen?"
                : "Abandon this viva?";
    }
    static String abandonBody(boolean german, int turns) {
        if (german) return turns > 0
                ? turns + (turns == 1
                        ? " festgelegter Zug und deine "
                        : " festgelegte Z\u00fcge und deine ")
                        + "getippte Verteidigung gehen verloren. "
                        + "Nichts wird abgelegt."
                : "Deine getippte Verteidigung geht verloren. "
                        + "Nichts wird abgelegt.";
        return turns > 0
                ? turns + " committed turn"
                        + (turns == 1 ? "" : "s")
                        + " and your typed defence will be lost. "
                        + "Nothing is filed."
                : "Your typed defence will be lost. "
                        + "Nothing is filed.";
    }
    private static String tr(MainActivity a, String en, String de) {
        return CoachKScreen.tr(a, en, de);
    }

    private static LinearLayout room(MainActivity a, LinearLayout body,
                                     String tag, String number, String title) {
        LinearLayout room = CoachKScreen.plaqueRoom(a);
        room.setTag(tag);
        room.addView(TrequoUi.text(a, number, TrequoTheme.TEXT_LABEL,
                CoachKScreen.labelInk(), true));
        TextView head = TrequoA11y.heading(TrequoUi.text(a, title,
                CoachKScreen.stepped(a, 28),
                TrequoTheme.TEXT, true));
        head.setTypeface(TrequoType.headlineUpright(a));
        room.addView(head);
        body.addView(room);
        CoachKScreen.revealSettle(a, room);
        return room;
    }

    /** Labelled passage on the room ground, never a callout box. */
    private static void passage(MainActivity a, LinearLayout room, String label,
                                String text, boolean serif) {
        room.addView(TrequoUi.text(a, label, TrequoTheme.TEXT_LABEL,
                CoachKScreen.labelInk(), true));
        TextView body = TrequoUi.text(a, text,
                serif ? CoachKScreen.stepped(a, 22)
                        : TrequoTheme.TEXT_BODY,
                serif ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, false);
        if (serif) body.setTypeface(TrequoType.headlineUpright(a));
        room.addView(body);
    }

    private static android.widget.Button action(MainActivity a, LinearLayout room,
                                                String label, boolean primary,
                                                Runnable handler) {
        android.widget.Button button = new android.widget.Button(a);
        button.setText(label);
        button.setContentDescription(label);
        button.setOnClickListener(v -> handler.run());
        room.addView(CoachKScreen.plaqueButton(a, button, primary));
        return button;
    }

    private static String honesty(MainActivity a) {
        return tr(a, CoachKViva.HONESTY,
                "KI-Prüfer, gesprochen oder getippt. Das ist Vorbereitung darauf, "
                + "deine Entscheidungen zu verteidigen — keine Lizenzprüfung, kein "
                + "beobachtetes Coaching, und keine Punktzahl hier ist eine "
                + "Qualifikation. Die Rubrik ist Trequos deterministische Prüfung "
                + "deiner festgelegten Worte; Coach Ks Fragen und Lesart sind "
                + "KI-Ausgabe und als solche gekennzeichnet.");
    }

    private static String voiceDisclosure(MainActivity a) {
        return tr(a, CoachKViva.VOICE_DISCLOSURE,
                "Sprache nutzt den Spracherkennungsdienst dieses Geräts. Je nach "
                + "Dienst kann Audio von diesem Dienst online verarbeitet werden — "
                + "Trequo fordert Offline-Erkennung an, wo das Gerät sie unterstützt, "
                + "kann sie aber nicht garantieren. Die Transkription verhört Namen, "
                + "Zahlen und Taktikwörter: prüfe und bearbeite das Transkript, bevor "
                + "du dich festlegst. Bewertet werden die Worte, die du festlegst, "
                + "nie das rohe Transkript. Tippen geht immer und zählt gleich.");
    }

    private static String rubricLabel(MainActivity a) {
        return tr(a, CoachKViva.RUBRIC_LABEL,
                "Deterministische Rubrik — Trequos Regeln prüfen deine festgelegten "
                + "Worte auf Behauptung, Beleg, erwogene Alternative und Anpassung. "
                + "Eine Schätzung der Struktur, keine KI-Note und kein Prüferurteil.");
    }

    private static String aiLabel(MainActivity a) {
        return tr(a, CoachKViva.AI_LABEL,
                "Coach K (KI-Prüfer) — KI-generiert und ungeprüft. Er befragt die "
                + "Worte, die du festgelegt hast; er hat weder das Spiel noch die "
                + "Einheit noch dich als Trainer gesehen.");
    }

    private static String offlineLabel(MainActivity a) {
        return offlineLabelText(AppLanguage.german(a));
    }

    /** Coachk5: coachk4 recursed into itself here, so every offline
     *  viva question crashed instead of painting the honesty label.
     *  EN is the engine constant verbatim; DE is its translation. */
    static String offlineLabelText(boolean german) {
        return german
                ? "Coach K ist nicht verfügbar, also kommen diese Prüferfragen aus "
                + "Trequos eigenen Regeln, gerichtet auf die schwächste Stelle deiner "
                + "letzten Antwort. Nichts hier ist eine Antwort von Coach K."
                : CoachKViva.OFFLINE_LABEL;
    }

    static void render(MainActivity a, LinearLayout body, KeyValueStore kv,
                       CoachAsk coach, Runnable onBack) {
        LinearLayout hero = CoachKScreen.plaqueRoom(a);
        hero.setTag("viva-room");
        action(a, hero, tr(a, "← Coach K", "← Coach K"), false, onBack);
        hero.addView(TrequoUi.text(a, "Coach K · Viva", TrequoTheme.TEXT_LABEL,
                CoachKScreen.labelInk(), true));
        TextView headline = TrequoA11y.heading(TrequoUi.text(a,
                vivaHeadline(AppLanguage.german(a)),
                CoachKScreen.stepped(a, 40), TrequoTheme.TEXT, true));
        headline.setTypeface(TrequoType.headlineUpright(a));
        hero.addView(headline);
        // Coachk8: honesty was a loose caption under the headline;
        // it is a labelled passage in the room grammar now.
        passage(a, hero, tr(a, "What this is", "Was das ist"),
                vivaEntranceLine(AppLanguage.german(a)), false);
        String followUp = CoachKViva.openFollowUp(kv);
        if (!followUp.isEmpty()) {
            passage(a, hero, tr(a, "Tested next time", "Beim nächsten Mal geprüft"),
                    followUp, false);
        }
        body.addView(hero);
        CoachKScreen.revealSettle(a, hero);

        CoachKViva.Session session = CoachKViva.load(kv);
        if (session != null && session.phase == CoachKViva.Phase.AWAITING_DEFENCE) {
            renderSession(a, body, kv, coach, session);
        } else {
            if (session != null && session.phase == CoachKViva.Phase.COMPLETE) {
                renderComplete(a, body, kv, coach, session);
            }
            renderPicker(a, body, kv);
        }
        renderEvidence(a, body, kv);
    }

    // --------------------------------------------------------------- picker

    private static void renderPicker(MainActivity a, LinearLayout body, KeyValueStore kv) {
        LinearLayout picker = room(a, body, "viva-picker", "01",
                tr(a, "Choose the decision under examination",
                        "Wähle die Entscheidung unter Prüfung"));
        java.util.List<CoachKViva.Candidate> candidates = CoachKViva.candidates(kv);
        if (!CoachKViva.hasOwnDecision(candidates)) {
            passage(a, picker, tr(a, "Your decisions", "Deine Entscheidungen"), tr(a,
                    "No recorded decision of yours is readable yet — make a Decision "
                    + "Trainer call, run a GameLab stress test, save match-analysis notes or build "
                    + "a session plan, and it will appear here to defend. Until then, the canonical "
                    + "scenarios below are hypothetical practice, labelled as such.",
                    "Noch ist keine aufgezeichnete Entscheidung von dir lesbar — triff "
                    + "eine Entscheidung im Decision Trainer, fahre einen GameLab-Stresstest, "
                    + "speichere Spielanalyse-Notizen oder baue einen Einheitenplan, dann "
                    + "erscheint sie hier zur Verteidigung. Bis dahin sind die kanonischen "
                    + "Szenarien unten hypothetische \u00dcbung, als solche gekennzeichnet."), false);
        }
        // Coachk7: scaffold state was loose captions and each candidate
        // a text-wall button (title+provenance+scaffold) over a loose
        // source caption -- the last text-heavy room in the family.
        // Now: labelled scaffold passage, then per candidate a quiet
        // provenance label, title-only plaque row, labelled decision.
        StringBuilder scaffold = new StringBuilder();
        for (CoachKViva.DecisionType type : CoachKViva.DecisionType.values()) {
            if (scaffold.length() > 0) scaffold.append("\n");
            scaffold.append(CoachKViva.scaffoldLine(kv, type));
        }
        passage(a, picker, tr(a, "Scaffolding by decision type",
                "Stützung je Entscheidungstyp"), scaffold.toString(), false);
        boolean anyGuided = false;
        for (CoachKViva.Candidate c : candidates) {
            if (CoachKViva.scaffoldFor(kv, c.type) == CoachKViva.Scaffold.GUIDED) anyGuided = true;
        }
        if (anyGuided || showWorked) {
            passage(a, picker, tr(a, "1 · Guided — worked viva",
                    "1 · Geführt — durchgearbeitetes Viva"),
                    CoachKViva.workedExample(), false);
        } else {
            action(a, picker, tr(a, "Show the guided worked viva",
                    "Geführtes Viva zeigen"), false, () -> {
                showWorked = true;
                a.showPage("viva");
            });
        }
        for (CoachKViva.Candidate c : candidates) {
            final CoachKViva.Candidate candidate = c;
            picker.addView(TrequoUi.text(a, c.provenance + " · "
                            + CoachKViva.scaffoldLine(kv, c.type),
                    TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
            android.widget.Button row = action(a, picker, c.title,
                    false, () -> {
                        stopListening();
                        // Coachk23: a late examiner reply from
                        // an earlier viva never lands here.
                        coachToken++;
                        askingCoach = false;
                        draft = "";
                        voiceRaw = "";
                        voiceStatus = "";
                        coachError = "";
                        CoachKViva.start(kv, candidate, System.currentTimeMillis());
                        a.showPage("viva");
                    });
            row.setTag("viva-candidate");
            // Coachk22: candidate titles hang whole, no
            // three-line cap over a decision's own words.
            row.setContentDescription(c.title + ". " + c.provenance);
            if (!c.sourceText.trim().isEmpty()) {
                passage(a, picker, tr(a, "The decision", "Die Entscheidung"),
                        c.sourceText, false);
            }
        }
    }

    // --------------------------------------------------------------- session

    private static void renderSession(MainActivity a, LinearLayout body, KeyValueStore kv,
                                      CoachAsk coach, CoachKViva.Session session) {
        LinearLayout room = room(a, body, "viva-session", "02", session.title);
        // Coachk8: provenance and turn state were loose captions
        // floating between passages; one labelled passage now.
        passage(a, room, tr(a, "Under examination", "Unter Pr\u00fcfung"),
                session.provenance, false);
        passage(a, room, tr(a, "The decision", "Die Entscheidung"),
                session.sourceText, true);
        passage(a, room, tr(a, "Turn", "Zug"), tr(a,
                "Turn " + (session.turns.size() + 1) + " of " + CoachKViva.MAX_TURNS
                + " · " + scaffoldName(a, session.scaffold)
                + " · commit this defence before the next question.",
                "Zug " + (session.turns.size() + 1) + " von " + CoachKViva.MAX_TURNS
                + " · " + scaffoldName(a, session.scaffold)
                + " \u00b7 lege diese Verteidigung fest, bevor die n\u00e4chste Frage kommt."), false);

        for (CoachKViva.Turn turn : session.turns) renderTurn(a, room, turn);

        boolean aiQuestion = "coachk".equals(session.pendingSource);
        passage(a, room, aiQuestion
                        ? tr(a, "Examiner — Coach K (AI)", "Prüfer — Coach K (KI)")
                        : tr(a, "Examiner — Trequo's rules", "Prüfer — Trequos Regeln"),
                session.pendingQuestion, true);
        passage(a, room, tr(a, "Question source", "Fragenquelle"),
                questionSourceLine(AppLanguage.german(a),
                        aiQuestion, endpointKind(kv)), false);

        if (session.scaffold != CoachKViva.Scaffold.UNAIDED) {
            StringBuilder starters = new StringBuilder();
            for (String s : CoachKViva.starters()) {
                if (starters.length() > 0) starters.append("\n");
                starters.append("· ").append(s);
            }
            passage(a, room, tr(a,
                    "Sentence starters (prompted stage — use them, then outgrow them)",
                    "Satzanfänge (geführte Stufe — nutze sie, dann wachse über sie hinaus)"),
                    starters.toString(), false);
        }
        if (session.scaffold == CoachKViva.Scaffold.GUIDED) {
            passage(a, room, tr(a, "1 · Guided — worked viva",
                    "1 · Geführt — durchgearbeitetes Viva"),
                    CoachKViva.workedExample(), false);
        }

        draftViewRef = new java.lang.ref.WeakReference<>(CoachKScreen.plaqueField(a,
                a.edit(tr(a, "Your defence — speak it or type it, then edit before committing…",
                        "Deine Verteidigung — sprich oder tippe sie, dann bearbeite sie, bevor du dich festlegst…"))));
        draftView().setTag("viva-draft");
        // Coachk23: the draft is named like every other
        // field in the family -- a hint alone vanishes as
        // a label once words stand in the box.
        draftView().setContentDescription(tr(a,
                "Your defence, spoken or typed, editable before committing",
                "Deine Verteidigung, gesprochen oder getippt, vor dem Festlegen bearbeitbar"));
        draftView().setMinLines(4);
        draftView().setText(draft);
        draftView().setSelection(draftView().getText().length());
        // Coachk24: typed words hang as they are typed --
        // the draft was only kept on speak/commit, so a
        // repaint or a detour lost the whole defence.
        draftView().addTextChangedListener(
                new android.text.TextWatcher() {
                    @Override public void beforeTextChanged(
                            CharSequence s, int st, int c, int af) { }
                    @Override public void onTextChanged(
                            CharSequence s, int st, int b, int c) { }
                    @Override public void afterTextChanged(
                            android.text.Editable e) {
                        draft = e.toString();
                    }
                });
        room.addView(draftView());

        // Listening/transcribing status updates in place: polite live
        // region so TalkBack speaks it without moving focus.
        // Coachk22: listening state is consequential -- wall
        // size, never the caption small print coachk17
        // retired from the rest of the family.
        voiceStatusViewRef = new java.lang.ref.WeakReference<>(TrequoA11y.liveRegion(
                TrequoUi.text(a, voiceStatus, TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT_SECONDARY, false)));
        voiceStatusView().setTag("viva-voice-status");
        room.addView(voiceStatusView());
        passage(a, room, tr(a, "Voice", "Sprache"), voiceDisclosure(a), false);

        android.widget.Button speak = action(a, room, listening
                ? tr(a, "Stop listening", "Zuhören stoppen")
                : tr(a, "Speak my defence", "Verteidigung sprechen"), false, () -> {
            draft = draftView().getText().toString();
            if (listening) {
                stopListening();
                voiceStatus = tr(a, "Listening stopped. Edit the transcript, then commit.",
                        "Zuhören gestoppt. Bearbeite das Transkript, dann lege dich fest.");
                a.showPage("viva");
            } else {
                startListening(a);
            }
        });
        speak.setTag("viva-speak");
        android.widget.Button commit = action(a, room,
                tr(a, "Commit this defence →", "Diese Verteidigung festlegen →"),
                true, () -> {
            stopListening();
            String committed = draftView().getText().toString();
            String problem = CoachKViva.commitProblem(committed);
            if (!problem.isEmpty()) {
                draft = committed;
                ActivityStage.banner(a, problem);
                // Coachk24: the problem lands on the field
                // it names -- banner alone left TalkBack
                // on the commit row, words unheard.
                if (draftView() != null) {
                    TrequoA11y.announce(draftView(), problem);
                    draftView().requestFocus();
                }
                return;
            }
            CoachKViva.Turn turn = CoachKViva.commit(kv, session, committed, voiceRaw,
                    System.currentTimeMillis());
            if (turn == null) {
                draft = committed;
                ActivityStage.banner(a, tr(a, "That defence could not be committed.",
                        "Diese Verteidigung konnte nicht festgelegt werden."));
                return;
            }
            // Coachk23: committing ends any examiner ask
            // in flight -- its late question must not
            // overwrite the next turn's question.
            coachToken++;
            askingCoach = false;
            draft = "";
            voiceRaw = "";
            voiceStatus = "";
            coachError = "";
            a.showPage("viva");
        });
        commit.setTag("viva-commit");
        if (!aiQuestion) {
            android.widget.Button askExaminer = action(a, room, askingCoach
                    ? tr(a, "Asking Coach K…", "Coach K wird gefragt…")
                    : tr(a, "Ask Coach K (AI) to examine instead",
                            "Stattdessen Coach K (KI) prüfen lassen"),
                    false, () -> askCoachExaminer(a, kv, coach, session));
            // Coachk23: asking is a state you can see and
            // hear -- the row rests disabled, never a live
            // button whose tap silently does nothing.
            askExaminer.setTag("viva-ask-examiner");
            if (askingCoach) {
                askExaminer.setEnabled(false);
                askExaminer.setTextColor(TrequoTheme.TEXT_SECONDARY);
            }
        }
        if (!coachError.isEmpty()) {
            passage(a, room, tr(a, "Coach K unavailable", "Coach K nicht verfügbar"),
                    coachError, false);
        }
        action(a, room, tr(a, "Abandon this viva (nothing is filed)",
                "Dieses Viva abbrechen (nichts wird abgelegt)"), false, () -> {
            // Coachk24: words standing ask first; an
            // untouched viva leaves in one tap as before.
            String typed = draftView() == null ? draft
                    : draftView().getText().toString();
            Runnable leave = () -> {
                stopListening();
                coachToken++;
                askingCoach = false;
                CoachKViva.abandon(kv);
                draft = "";
                voiceRaw = "";
                voiceStatus = "";
                coachError = "";
                a.showPage("viva");
            };
            if (!abandonNeedsConfirm(session.turns.size(),
                    typed.trim().isEmpty())) {
                leave.run();
                return;
            }
            boolean german = AppLanguage.german(a);
            ActivityStage.confirmSheetDestructive(a,
                    abandonTitle(german),
                    abandonBody(german, session.turns.size()),
                    tr(a, "Abandon", "Abbrechen"),
                    tr(a, "Keep defending", "Weiter verteidigen"),
                    leave);
        });
    }

    private static void renderTurn(MainActivity a, LinearLayout room, CoachKViva.Turn turn) {
        passage(a, room, "coachk".equals(turn.questionSource)
                        ? tr(a, "Examiner — Coach K (AI)", "Prüfer — Coach K (KI)")
                        : tr(a, "Examiner — Trequo's rules", "Prüfer — Trequos Regeln"),
                turn.question, true);
        StringBuilder defence = new StringBuilder("“").append(turn.committed).append("”");
        if (turn.voiceUsed) {
            defence.append("\n\n").append(turn.edited
                    ? tr(a, "Spoken, then edited before committing — graded on the edited words above.",
                            "Gesprochen, dann vor dem Festlegen bearbeitet — bewertet an den bearbeiteten Worten oben.")
                    : tr(a, "Spoken, then committed as transcribed.",
                            "Gesprochen, dann wie transkribiert festgelegt."));
        }
        passage(a, room, tr(a, "Your committed defence", "Deine festgelegte Verteidigung"),
                defence.toString(), false);
        if (turn.rubric != null) {
            // Coachk8: feedback was the family's last text wall --
            // every element, citation, next step and the total
            // concatenated into one passage, weakest named by raw
            // engine id. Now each element is its own hairline
            // plaque entry (quiet score label, cited words serif,
            // labelled next step) and the total its own entry.
            room.addView(TrequoUi.text(a, tr(a, "Feedback \u2014 deterministic rubric",
                    "R\u00fcckmeldung \u2014 deterministische Rubrik"),
                    TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
            for (CoachKViva.ElementScore e : turn.rubric.elements) {
                LinearLayout entry = CoachKScreen.plaqueRoom(a);
                entry.setTag("viva-rubric-entry");
                entry.addView(TrequoUi.text(a, e.element.label + " \u00b7 " + e.score + "/2",
                        TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
                if (!e.citation.isEmpty()) {
                    TextView cited = TrequoUi.text(a, "\u201c" + e.citation + "\u201d",
                            CoachKScreen.stepped(a, 22),
                            TrequoTheme.TEXT, false);
                    cited.setTypeface(TrequoType.headlineUpright(a));
                    entry.addView(cited);
                }
                if (e.score < 2 && !e.nextStep.isEmpty()) {
                    passage(a, entry, tr(a, "Next step", "N\u00e4chster Schritt"),
                            e.nextStep, false);
                }
                entry.setContentDescription(e.element.label + ", " + e.score + "/2"
                        + (e.citation.isEmpty() ? "" : ". " + e.citation));
                room.addView(entry);
            }
            LinearLayout total = CoachKScreen.plaqueRoom(a);
            total.setTag("viva-rubric-total");
            total.addView(TrequoUi.text(a, rubricTotalLine(AppLanguage.german(a),
                            turn.rubric.total(), turn.rubric.max(),
                            turn.rubric.weakest().label),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false));
            room.addView(total);
            passage(a, room, tr(a, "How to read this", "So liest du das"),
                    rubricLabel(a), false);
        }
    }

    private static void renderComplete(MainActivity a, LinearLayout body, KeyValueStore kv,
                                       CoachAsk coach, CoachKViva.Session session) {
        LinearLayout room = room(a, body, "viva-complete", "02",
                tr(a, "Viva complete \u2014 ", "Viva abgeschlossen \u2014 ") + session.title);
        // Coachk8: the complete state had never been framed and
        // its verdict was buried mid-paragraph in one evidence
        // text wall. The percent is the framed work now -- huge
        // serif on its own plaque, verdict line under it -- then
        // each turn's entries, then filed evidence as labelled
        // passages. Same data, handlers and storage keys.
        LinearLayout verdict = CoachKScreen.plaqueRoom(a);
        verdict.setTag("viva-verdict");
        verdict.addView(TrequoUi.text(a, tr(a, "Verdict", "Urteil"),
                TrequoTheme.TEXT_LABEL, CoachKScreen.labelInk(), true));
        TextView percent = TrequoA11y.heading(TrequoUi.text(a,
                session.percent() + "%", CoachKScreen.stepped(a, 64), TrequoTheme.TEXT, true));
        percent.setTypeface(TrequoType.headlineUpright(a));
        verdict.addView(percent);
        verdict.addView(TrequoUi.text(a, verdictLine(AppLanguage.german(a),
                        session.percent(), session.turns.size()),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        verdict.setContentDescription(verdictLine(AppLanguage.german(a),
                session.percent(), session.turns.size()));
        room.addView(verdict);
        for (CoachKViva.Turn turn : session.turns) renderTurn(a, room, turn);
        passage(a, room, tr(a, "Weakest element overall", "Schw\u00e4chstes Element insgesamt"),
                session.weakestOverall().label, false);
        passage(a, room, tr(a, "Competency record", "Kompetenzakte"),
                CoachKViva.competencyLine(kv, session.type), false);
        passage(a, room, tr(a, "Evidence filed", "Beleg abgelegt"),
                tr(a, "Filed to your competency record (viva.evidence.v1) with its sample size. "
                        + "Preparation evidence \u2014 not a licence result.",
                        "In deiner Kompetenzakte abgelegt (viva.evidence.v1), mit Stichprobengr\u00f6\u00dfe. "
                        + "Vorbereitungsbeleg \u2014 kein Lizenzergebnis."), false);
        String followUp = CoachKViva.openFollowUp(kv);
        if (!followUp.isEmpty()) {
            passage(a, room, tr(a, "Tested next time", "Beim n\u00e4chsten Mal gepr\u00fcft"),
                    followUp, false);
        }
        if (!session.aiJudgement.isEmpty()) {
            passage(a, room, tr(a, "Coach K closing reading (AI judgement)",
                    "Coach Ks Schlusslesart (KI-Urteil)"), session.aiJudgement, false);
            passage(a, room, tr(a, "Source", "Quelle"), aiLabel(a), false);
        } else {
            android.widget.Button askJudgement = action(a, room, askingCoach
                    ? tr(a, "Asking Coach K\u2026", "Coach K wird gefragt\u2026")
                    : tr(a, "Ask Coach K (AI) for a closing reading",
                            "Coach K (KI) um eine Schlusslesart bitten"),
                    false, () -> askCoachJudgement(a, kv, coach, session));
            askJudgement.setTag("viva-ask-judgement");
            if (askingCoach) {
                askJudgement.setEnabled(false);
                askJudgement.setTextColor(TrequoTheme.TEXT_SECONDARY);
            }
        }
        if (!coachError.isEmpty()) {
            passage(a, room, tr(a, "Coach K unavailable", "Coach K nicht verf\u00fcgbar"),
                    coachError, false);
        }
    }
    private static void renderEvidence(MainActivity a, LinearLayout body, KeyValueStore kv) {
        LinearLayout room = room(a, body, "viva-evidence", "03",
                tr(a, "Viva evidence — competency record",
                        "Viva-Belege — Kompetenzakte"));
        for (CoachKViva.DecisionType type : CoachKViva.DecisionType.values()) {
            // Coachk7: each record its own hairline entry, never a
            // loose paragraph stack at end-scroll.
            LinearLayout entry = CoachKScreen.plaqueRoom(a);
            entry.setTag("viva-evidence-entry");
            entry.addView(TrequoUi.text(a, CoachKViva.competencyLine(kv, type),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
            room.addView(entry);
        }
        passage(a, room, tr(a, "What this is", "Was das ist"), honesty(a), false);
        passage(a, room, tr(a, "Reading the record", "Die Akte lesen"), tr(a,
                "Sample sizes are shown because one viva is practice, not a level. "
                + "Scaffolding fades per decision type on this evidence; a new type starts guided.",
                "Stichprobengrößen werden gezeigt, weil ein Viva Übung ist, kein Niveau. "
                + "Die Stützung verblasst je Entscheidungstyp auf dieser Belegbasis; "
                + "ein neuer Typ beginnt gef\u00fchrt."), false);
    }

    private static String scaffoldName(MainActivity a, CoachKViva.Scaffold scaffold) {
        switch (scaffold) {
            case GUIDED: return tr(a, "1 · guided (worked viva + starters)",
                    "1 · geführt (durchgearbeitetes Viva + Satzanfänge)");
            case PROMPTED: return tr(a, "2 · prompted (starters on)",
                    "2 · gestützt (Satzanfänge an)");
            case UNAIDED:
            default: return tr(a, "2 · unaided (scaffolding faded on your evidence)",
                    "2 · ohne Stützung (Stützung auf deiner Belegbasis verblasst)");
        }
    }

    // --------------------------------------------------------------- Coach K (AI)

    private static int endpointKind(KeyValueStore kv) {
        return kv == null ? 0
                : endpointKind(kv.get("coach.endpoint", ""));
    }

    private static void askCoachExaminer(MainActivity a, KeyValueStore kv, CoachAsk coach,
                                         CoachKViva.Session session) {
        if (askingCoach) return;
        if (coach == null || endpointKind(kv) == 0) {
            coachError = CoachKAvailability.title(CoachKAvailability.State.NOT_CONFIGURED, AppLanguage.german(a))
                    + " — " + CoachKAvailability.message(CoachKAvailability.State.NOT_CONFIGURED, AppLanguage.german(a))
                    + "\n" + offlineLabel(a);
            a.showPage("viva");
            return;
        }
        askingCoach = true;
        coachError = "";
        final int token = ++coachToken;
        a.showPage("viva");
        coach.ask(CoachKViva.examinerPrompt(session),
                reply -> {
                    if (token != coachToken) return;
                    askingCoach = false;
                    CoachKViva.Session current = CoachKViva.load(kv);
                    if (current != null && reply != null && !reply.trim().isEmpty()) {
                        CoachKViva.acceptAiQuestion(kv, current, reply);
                    } else {
                        coachError = noQuestionText(AppLanguage.german(a)) + offlineLabel(a);
                    }
                    showVivaIfCurrent(a);
                },
                error -> {
                    if (token != coachToken) return;
                    askingCoach = false;
                    CoachKAvailability.State state = CoachKAvailability.classifyMessage(error);
                    coachError = CoachKAvailability.title(state, AppLanguage.german(a)) + " — "
                            + CoachKAvailability.message(state, AppLanguage.german(a))
                            + tr(a, "\nNo AI question was produced. ",
                            "\nEs wurde keine KI-Frage erzeugt. ") + offlineLabel(a);
                    showVivaIfCurrent(a);
                });
    }

    private static void askCoachJudgement(MainActivity a, KeyValueStore kv, CoachAsk coach,
                                          CoachKViva.Session session) {
        if (askingCoach) return;
        if (coach == null || endpointKind(kv) == 0) {
            coachError = CoachKAvailability.title(CoachKAvailability.State.NOT_CONFIGURED, AppLanguage.german(a))
                    + " — " + CoachKAvailability.message(CoachKAvailability.State.NOT_CONFIGURED, AppLanguage.german(a))
                    + tr(a, "\nThe deterministic rubric above stands on its own; no AI reading was produced.",
                    "\nDie deterministische Rubrik oben steht für sich; es wurde keine KI-Lesart erzeugt.");
            a.showPage("viva");
            return;
        }
        askingCoach = true;
        coachError = "";
        final int token = ++coachToken;
        a.showPage("viva");
        coach.ask(CoachKViva.judgementPrompt(session),
                reply -> {
                    if (token != coachToken) return;
                    askingCoach = false;
                    CoachKViva.Session current = CoachKViva.load(kv);
                    if (current != null && reply != null && !reply.trim().isEmpty()) {
                        current.aiJudgement = (CoachKViva.hasJudgementSections(reply) ? "" :
                                tr(a, "Plain reply — Coach K did not return the three headed sections, "
                                        + "so it is shown as written, not structured for it.\n\n",
                                        "Schlichte Antwort — Coach K lieferte die drei Abschnitte nicht, "
                                        + "also wird sie gezeigt, wie sie geschrieben ist.\n\n")) + reply.trim();
                        CoachKViva.save(kv, current);
                    } else {
                        coachError = tr(a, "Coach K returned no reading. The deterministic rubric "
                                + "above is unaffected.",
                                "Coach K lieferte keine Lesart. Die deterministische Rubrik "
                                + "oben bleibt unberührt.");
                    }
                    showVivaIfCurrent(a);
                },
                error -> {
                    if (token != coachToken) return;
                    askingCoach = false;
                    CoachKAvailability.State state = CoachKAvailability.classifyMessage(error);
                    coachError = CoachKAvailability.title(state, AppLanguage.german(a)) + " — "
                            + CoachKAvailability.message(state, AppLanguage.german(a))
                            + tr(a, "\nNo AI reading was produced. The deterministic rubric above "
                            + "never depended on the endpoint.",
                            "\nEs wurde keine KI-Lesart erzeugt. Die deterministische Rubrik oben "
                            + "hing nie vom Endpunkt ab.");
                    showVivaIfCurrent(a);
                });
    }

    // --------------------------------------------------------------- voice

    /**
     * Start the platform recogniser, or say plainly why not. Availability and
     * permission are checked here, at tap time; "listening" is only ever
     * claimed from the recogniser's own callbacks below.
     */
    private static void startListening(MainActivity a) {
        if (!SpeechRecognizer.isRecognitionAvailable(a)) {
            voiceStatus = tr(a, "No speech-recognition service on this device — voice is unavailable "
                    + "here. Type your defence; it counts the same.",
                    "Kein Spracherkennungsdienst auf diesem Gerät — Sprache ist hier "
                    + "nicht verfügbar. Tippe deine Verteidigung; sie zählt gleich.");
            a.showPage("viva");
            return;
        }
        if (a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            voiceStatus = tr(a, "Microphone permission is needed for voice. Grant it in the system "
                    + "dialog, then tap Speak again — or type, which counts the same.",
                    "Für Sprache ist die Mikrofonberechtigung nötig. Erteile sie im "
                    + "Systemdialog, dann tippe erneut auf Sprechen — oder tippe, das zählt gleich.");
            a.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
            a.showPage("viva");
            return;
        }
        stopListening();
        final int generation = ++listenGeneration;
        recognizer = SpeechRecognizer.createSpeechRecognizer(a);
        if (recognizer == null) {
            voiceStatus = tr(a, "No speech-recognition service on this device — voice is unavailable "
                    + "here. Type your defence; it counts the same.",
                    "Kein Spracherkennungsdienst auf diesem Gerät — Sprache ist hier "
                    + "nicht verfügbar. Tippe deine Verteidigung; sie zählt gleich.");
            a.showPage("viva");
            return;
        }
        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                if (generation != listenGeneration) return;
                listening = true;
                setVoiceStatus(a, tr(a, "Listening — speak your defence. Tap Stop when you finish.",
                            "Zuhören — sprich deine Verteidigung. Tippe auf Stoppen, wenn du fertig bist."));
            }

            @Override public void onBeginningOfSpeech() {
                if (generation != listenGeneration) return;
                setVoiceStatus(a, tr(a, "Listening — hearing you…", "Zuhören — ich höre dich…"));
            }

            @Override public void onRmsChanged(float rmsdB) {
            }

            @Override public void onBufferReceived(byte[] buffer) {
            }

            @Override public void onEndOfSpeech() {
                if (generation != listenGeneration) return;
                setVoiceStatus(a, tr(a, "Heard you — transcribing…", "Gehört — transkribiere…"));
            }

            @Override public void onError(int error) {
                if (generation != listenGeneration) return;
                listening = false;
                voiceStatus = errorLine(a, error);
                showVivaIfCurrent(a);
            }

            @Override public void onResults(Bundle results) {
                if (generation != listenGeneration) return;
                listening = false;
                ArrayList<String> matches = results == null ? null
                        : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String heard = matches == null || matches.isEmpty() ? "" : matches.get(0);
                if (heard == null || heard.trim().isEmpty()) {
                    voiceStatus = tr(a, "The recogniser returned no words. Speak again, or type — "
                            + "nothing was committed.",
                            "Die Erkennung lieferte keine Worte. Sprich erneut oder tippe — "
                            + "nichts wurde festgelegt.");
                } else {
                    voiceRaw = CoachKViva.appendSegment(voiceRaw, heard);
                    draft = CoachKViva.appendSegment(draft, heard);
                    voiceStatus = tr(a, "Transcript added to your draft. Check it — names, numbers and "
                            + "tactics words are misheard most — edit, then commit. You are "
                            + "graded on the committed words, not this transcript.",
                            "Transkript zum Entwurf hinzugefügt. Prüfe es — Namen, Zahlen und "
                            + "Taktikwörter werden am häufigsten verhört — bearbeite es, dann lege "
                            + "dich fest. Bewertet werden die festgelegten Worte, nicht dieses Transkript.");
                }
                showVivaIfCurrent(a);
            }

            @Override public void onPartialResults(Bundle partialResults) {
                if (generation != listenGeneration || partialResults == null) return;
                ArrayList<String> matches =
                        partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty() && matches.get(0) != null) {
                    setVoiceStatus(a, tr(a, "Listening… “", "Zuhören… „") + matches.get(0) + "“");
                }
            }

            @Override public void onEvent(int eventType, Bundle params) {
            }
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        // Ask for on-device recognition where the service supports it; the
        // disclosure on the page says plainly that this is a request, not a
        // guarantee about the device's speech service.
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT,
                tr(a, "Defend the decision", "Verteidige die Entscheidung"));
        voiceStatus = tr(a, "Starting the recogniser…", "Erkennung wird gestartet…");
        a.showPage("viva");
        try {
            recognizer.startListening(intent);
        } catch (Exception e) {
            // Destroy the failed recogniser instead of leaking it in the
            // static until the next stopListening().
            stopListening();
            voiceStatus = tr(a, "The recogniser could not start on this device. Type your defence — "
                    + "it counts the same.",
                    "Die Erkennung konnte auf diesem Gerät nicht starten. Tippe deine "
                    + "Verteidigung — sie zählt gleich.");
            a.showPage("viva");
        }
    }

    private static void setVoiceStatus(MainActivity a, String status) {
        voiceStatus = status;
        TextView view = voiceStatusView();
        if (view != null && view.isAttachedToWindow()) view.setText(status);
    }

    private static void stopListening() {
        // Invalidate every callback the outgoing recogniser may still
        // deliver (results/error/ready/partial). Without this, a late
        // onResults after Stop/Commit/Abandon appended its transcript to
        // the NEXT turn's draft and repainted the page.
        listenGeneration++;
        listening = false;
        if (recognizer != null) {
            try {
                recognizer.stopListening();
            } catch (Exception ignored) { /* Recognizer teardown is best-effort; listening flag already cleared. */ }
            try {
                recognizer.destroy();
            } catch (Exception ignored) { /* Recognizer teardown is best-effort; reference dropped below. */ }
            recognizer = null;
        }
    }

    /** Recogniser errors in plain words. Never a fake transcript, never silence. */
    private static String errorLine(MainActivity a, int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_AUDIO:
                return tr(a, "Microphone error — nothing was transcribed. Type, or try voice again.",
                    "Mikrofonfehler — nichts wurde transkribiert. Tippe oder versuche Sprache erneut.");
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return tr(a, "Microphone permission was not granted — voice is off. Type your defence; "
                        + "it counts the same.",
                        "Mikrofonberechtigung nicht erteilt — Sprache ist aus. Tippe deine "
                        + "Verteidigung; sie zählt gleich.");
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return tr(a, "The speech service needed a connection and could not reach it — nothing "
                        + "was transcribed. Type, or try again when connected.",
                        "Der Sprachdienst brauchte eine Verbindung und erreichte sie nicht — "
                        + "nichts wurde transkribiert. Tippe oder versuche es verbunden erneut.");
            case SpeechRecognizer.ERROR_NO_MATCH:
                return tr(a, "The recogniser could not make out words — nothing was added. Speak again "
                        + "closer to the microphone, or type.",
                        "Die Erkennung konnte keine Worte ausmachen — nichts wurde hinzugefügt. "
                        + "Sprich erneut näher am Mikrofon oder tippe.");
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return tr(a, "No speech heard before the recogniser timed out — nothing was added.",
                    "Keine Sprache gehört, bevor die Erkennung abbrach — nichts wurde hinzugefügt.");
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return tr(a, "The recogniser is busy — wait a moment, then tap Speak again.",
                    "Die Erkennung ist beschäftigt — warte einen Moment, dann tippe erneut auf Sprechen.");
            case SpeechRecognizer.ERROR_CLIENT:
            case SpeechRecognizer.ERROR_SERVER:
            default:
                return tr(a, "Speech recognition failed on this device (error " + error + ") — nothing "
                        + "was transcribed. Type your defence; it counts the same.",
                        "Spracherkennung auf diesem Gerät fehlgeschlagen (Fehler " + error + ") — "
                        + "nichts wurde transkribiert. Tippe deine Verteidigung; sie zählt gleich.");
        }
    }
}
