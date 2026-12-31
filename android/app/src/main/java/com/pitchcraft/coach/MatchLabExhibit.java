package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * MatchLab simulator whole-family exhibit grammar (2026-12-30,
 * base 5c81116c, MatchLab internal 9/20): the framed pitch is
 * the artwork and every room around it -- score plaque, team
 * talk, decision index, guided forecast, stretch summary,
 * half-time data/failing/adjustment, event feed -- speaks one
 * plaque language: square, hairline rule on top, cream serif
 * words on the room ground, muted labels, data only as a
 * framed plaque line, never a cockpit. No boxed cards, no
 * score bug plate, no momentum bar, no gold pill, no gold
 * glyph per option. Gold appears exactly once: the hairline
 * over the one selected decision row. MatchLab-owned on
 * purpose so the Search/CoachK/Profile redesign lanes and
 * shared PremiumUi/ExhibitRoom stay file-disjoint.
 */
final class MatchLabExhibit {
    static final int PLAQUE_RADIUS_DP = 0;
    static final int PLAQUE_MIN_DP = 56;
    static final int INDEX_NUMERAL_COL_DP = 44;

    private MatchLabExhibit() {
    }

    /** Transparent ground, single hairline rule on top. */
    static LayerDrawable hairlineTop(Context c) {
        return hairlineEdge(c, Gravity.TOP, ProToolUi.hairline(), 1);
    }

    /** The one gold in the family: rule over the selected row. */
    static LayerDrawable hairlineTopGold(Context c) {
        return hairlineEdge(c, Gravity.TOP, PremiumUi.MARK_GOLD, 2);
    }

    /** Writing line for the defended-note field, not a well. */
    static LayerDrawable hairlineBottom(Context c) {
        return hairlineEdge(c, Gravity.BOTTOM, ProToolUi.hairline(), 1);
    }

    private static LayerDrawable hairlineEdge(Context c, int gravity,
            int color, int heightDp) {
        GradientDrawable rule = new GradientDrawable();
        rule.setColor(color);
        rule.setCornerRadius(PremiumUi.dp(c, PLAQUE_RADIUS_DP));
        LayerDrawable layers = new LayerDrawable(
                new android.graphics.drawable.Drawable[]{rule});
        layers.setLayerGravity(0, gravity);
        layers.setLayerHeight(0, Math.max(1, PremiumUi.dp(c, heightDp)));
        return layers;
    }

    /** Plaque section replacing a boxed card: same vertical
     *  container contract, hairline top, no fill, no radius. */
    static LinearLayout plaque(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("matchlab-plaque");
        box.setPadding(0, PremiumUi.dp(c, 16), 0, PremiumUi.dp(c, 16));
        box.setBackground(hairlineTop(c));
        return box;
    }

    /** Serif plaque heading, exact label text kept, heading
     *  role for TalkBack. Sentence case, never tracked caps. */
    static TextView head(Context c, String label) {
        TextView t = new TextView(c);
        t.setText(PremiumUi.sentenceCase(label));
        t.setTextSize(24f);
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(PremiumUi.CREAM);
        t.setAllCaps(false);
        t.setLetterSpacing(0f);
        t.setEllipsize(null);
        TrequoA11y.heading(t);
        return t;
    }

    /** Quiet muted plaque label (kicker/data label): the gold
     *  eyebrow is gone, gold is the selected row only. */
    static TextView label(Context c, String text) {
        TextView t = TrequoUi.text(c, PremiumUi.sentenceCase(text),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        t.setLetterSpacing(0f);
        t.setEllipsize(null);
        return t;
    }

    /** Data as plaque line: muted label left, cream serif
     *  value right, one TalkBack stop per fact. */
    static LinearLayout dataRow(Context c, String label, String value) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setTag("matchlab-data-row");
        row.setPadding(0, PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8));
        row.setBackground(hairlineTop(c));
        TextView l = TrequoUi.text(c, label, TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_MUTED, false);
        l.setEllipsize(null);
        TextView v = new TextView(c);
        v.setText(value);
        v.setTextSize(20f);
        v.setTypeface(TrequoType.display(c));
        v.setTextColor(PremiumUi.CREAM);
        v.setGravity(Gravity.END);
        v.setEllipsize(null);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(v, new LinearLayout.LayoutParams(-2, -2));
        TrequoA11y.group(row, label + ": " + value);
        return row;
    }

    /** Score as plaque, not a broadcast bug: muted team labels,
     *  huge cream serif score, minute/shape/subs as one quiet
     *  data line under a hairline. No plate, no gold minute,
     *  no momentum bar. Spoken words carry every fact. */
    static LinearLayout scorePlaque(Context c, String left, String score,
            String right, String dataLine, String spoken) {
        LinearLayout box = plaque(c);
        box.setTag("matchlab-score-plaque");
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = label(c, left);
        l.setMaxLines(2);
        TextView s = new TextView(c);
        s.setText(score);
        s.setTextSize(44f);
        s.setTypeface(TrequoType.display(c));
        s.setTextColor(PremiumUi.CREAM);
        s.setGravity(Gravity.CENTER);
        s.setSingleLine(true);
        TextView r = label(c, right);
        r.setGravity(Gravity.END);
        r.setMaxLines(2);
        row.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(s, new LinearLayout.LayoutParams(0, -2, 1.4f));
        row.addView(r, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(row);
        if (dataLine != null && !dataLine.isEmpty()) {
            TextView m = label(c, dataLine);
            m.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams mp =
                    new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = PremiumUi.dp(c, 8);
            box.addView(m, mp);
        }
        box.setContentDescription(spoken);
        return box;
    }

    /** Restyle an existing primary/secondary button into the
     *  plaque grammar in place: same text, description,
     *  handler, enabled state and tag; gold pill/box removed,
     *  cream serif words over a hairline, 56dp target. */
    static TextView restylePlaqueAction(TextView t) {
        Context c = t.getContext();
        t.setTypeface(TrequoType.display(c));
        t.setTextSize(19f);
        t.setTextColor(PremiumUi.CREAM);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setEllipsize(null);
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setPadding(0, PremiumUi.dp(c, 12), PremiumUi.dp(c, 8),
                PremiumUi.dp(c, 12));
        t.setBackground(hairlineTop(c));
        t.setCompoundDrawables(null, null, null, null);
        return t;
    }

    /** Room title: huge cream serif, sentence case, heading
     *  role. Replaces the broadcast masthead in this family. */
    static TextView displayHead(Context c, String label) {
        TextView t = head(c, label);
        t.setTextSize(40f);
        t.setLineSpacing(0f, 1.05f);
        return t;
    }

    static String uncertaintyLabel(boolean german) {
        return german ? "Unsicherheit" : "Uncertainty";
    }

    static String uncertaintyHead(boolean german) {
        return german ? "Trainingsmodell — keine Prognose"
                : "Training model — not a prediction";
    }

    static String uncertaintyBody(boolean german) {
        return german
                ? "Jede Zahl hier ist eine illustrative Trainings-"
                        + "Einschätzung, kein Messwert und kein Urteil über "
                        + "das echte Spiel. Wo die Daten kein Urteil tragen, "
                        + "wird es zurückgehalten statt erfunden."
                : "Every number here is an illustrative training read, "
                        + "not a measurement and not a verdict on a real "
                        + "match. Where the data cannot carry a verdict, "
                        + "it is withheld rather than invented.";
    }

    /** Uncertainty as the framed plaque above the fold, EN+DE:
     *  muted label, serif head, honest body, calibration line
     *  when supplied, one TalkBack stop. Data as plaque, the
     *  verdict withheld in words, never fake precision. */
    static LinearLayout uncertaintyPlaque(Context c, boolean german,
            String calibration) {
        LinearLayout box = plaque(c);
        box.setTag("matchlab-uncertainty-plaque");
        box.addView(label(c, uncertaintyLabel(german)));
        box.addView(head(c, uncertaintyHead(german)));
        TextView body = TrequoUi.text(c, uncertaintyBody(german),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
        body.setEllipsize(null);
        box.addView(body);
        String spoken = uncertaintyLabel(german) + ". "
                + uncertaintyHead(german) + ". " + uncertaintyBody(german);
        if (calibration != null && !calibration.isEmpty()) {
            TextView cal = TrequoUi.text(c, calibration,
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            cal.setEllipsize(null);
            box.addView(cal);
            spoken += " " + calibration;
        }
        TrequoA11y.group(box, spoken);
        return box;
    }

    /** Numbered index row replacing glyph/bullet rows: muted
     *  numeral in the 44dp column, cream serif label, muted
     *  detail under it, hairline top (gold only when selected,
     *  the family's one gold), 56dp target, no glyph. */
    static LinearLayout indexRow(Context c, String numeral, String label,
            String detail, boolean selected) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setTag("matchlab-index-row");
        int p = PremiumUi.dp(c, 12);
        row.setPadding(0, p, 0, p);
        row.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        rowChrome(row, selected);
        TextView n = TrequoUi.text(c, numeral == null ? "" : numeral,
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, true);
        n.setEllipsize(null);
        row.addView(n, new LinearLayout.LayoutParams(
                PremiumUi.dp(c, INDEX_NUMERAL_COL_DP), -2));
        LinearLayout text = new LinearLayout(c);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView l = new TextView(c);
        l.setText(label == null ? "" : label);
        l.setTextSize(19f);
        l.setTypeface(TrequoType.display(c));
        l.setTextColor(PremiumUi.CREAM);
        l.setEllipsize(null);
        text.addView(l);
        if (detail != null && !detail.isEmpty()) {
            TextView d = TrequoUi.text(c, detail,
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false);
            d.setEllipsize(null);
            text.addView(d);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        return row;
    }

    /** Stacked plaque line for long values (forecasts, feed,
     *  stretch reads): muted label over cream words under a
     *  hairline, one TalkBack stop, wraps whole at 320/XL/DE
     *  instead of squeezing a right-aligned value column. */
    static LinearLayout plaqueLine(Context c, String label, String value) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("matchlab-plaque-line");
        int p = PremiumUi.dp(c, 10);
        box.setPadding(0, p, 0, p);
        box.setBackground(hairlineTop(c));
        if (label != null && !label.isEmpty()) box.addView(label(c, label));
        TextView v = TrequoUi.text(c, value == null ? "" : value,
                TrequoTheme.TEXT_BODY, PremiumUi.CREAM, false);
        v.setEllipsize(null);
        box.addView(v);
        TrequoA11y.group(box, (label == null || label.isEmpty() ? "" : label + ": ")
                + (value == null ? "" : value));
        return box;
    }

    /** Pure: drop decorative glyph edges (◎ Shots, Decide →,
     *  ← Back) so words carry the row; a glyph-only label
     *  (icon control) is kept whole, never emptied. */
    static String stripGlyphEdges(String label) {
        if (label == null) return "";
        String s = label.trim();
        int lo = 0;
        while (lo < s.length() && !Character.isLetterOrDigit(s.charAt(lo))
                && s.charAt(lo) != '"' && s.charAt(lo) != '\u201c') lo++;
        int hi = s.length();
        while (hi > lo && !Character.isLetterOrDigit(s.charAt(hi - 1))
                && ".!?%)".indexOf(s.charAt(hi - 1)) < 0) hi--;
        String out = s.substring(lo, hi).trim();
        return out.isEmpty() ? s : out;
    }

    /** Pure verdict word for a principle finding, EN+DE: the
     *  word carries the status, no ● glyph, no colour-only read. */
    static String statusWord(String status, boolean german) {
        if ("held".equals(status)) return german ? "Gehalten" : "Held";
        if ("exposed".equals(status)) return german ? "Offengelegt" : "Exposed";
        return german ? "Nicht getestet" : "Not tested";
    }

    /** Pure timeline legend in words, EN+DE: marker shapes are
     *  named, not drawn as glyphs in the caption. */
    static String legendWords(boolean german) {
        return german
                ? "Creme: wir. Gedämpft: Gegner. Gefüllte Markierung: Tor. "
                        + "Offene Markierung: Chance. Strich: Karte. "
                        + "Tippe auf eine Markierung, um sie zu lesen."
                : "Cream: us. Muted: opponent. Filled marker: goal. "
                        + "Open marker: chance. Tick: card. "
                        + "Tap a marker to read it.";
    }

    /** Pure marker word EN+DE: shape and side in words, so the
     *  duotone pitch/timeline never needs gold/red colour or a
     *  glyph to carry meaning (card tick keeps its red). */
    static String markerWord(String type, boolean ours, boolean german) {
        String kind;
        if ("goal".equals(type)) kind = german ? "Tor" : "Goal";
        else if ("chance".equals(type)) kind = german ? "Chance" : "Chance";
        else if ("card".equals(type)) kind = german ? "Karte" : "Card";
        else if ("exposure".equals(type)) kind = german ? "Offenlegung" : "Exposure";
        else if ("trigger".equals(type)) kind = german ? "Auslöser" : "Trigger";
        else if ("setpiece".equals(type)) kind = german ? "Standard" : "Set piece";
        else if ("sub".equals(type)) kind = german ? "Wechsel" : "Substitution";
        else kind = german ? "Ereignis" : "Event";
        if ("card".equals(type)) return kind;
        return kind + (german ? (ours ? ", wir" : ", Gegner")
                : (ours ? ", us" : ", opponent"));
    }

    /** Pure debrief caption in words, EN+DE: duotone dots and
     *  the claimed third named, red only for exposure crosses;
     *  no gold dot, no glyph legend under the artwork. */
    static String debriefCaption(boolean german) {
        return german
                ? "Creme: unsere Ereignisse. Gedämpft: ihre. "
                        + "Helles Drittel: behauptet. Rote Kreuze: "
                        + "Restverteidigung offengelegt."
                : "Cream: our events. Muted: theirs. Pale third: "
                        + "claimed. Red crosses: rest defence exposed.";
    }

    /** Pure desk action word EN+DE for the moment/clip rows:
     *  the word is the visible plaque action, never a glyph
     *  button with an English-only spoken label in German. */
    static String actionWord(String key, boolean german) {
        if ("markDecisive".equals(key)) return german
                ? "Als entscheidenden Moment markieren"
                : "Mark as the decisive moment";
        if ("clearDecisive".equals(key)) return german
                ? "Entscheidenden Moment löschen"
                : "Clear the decisive moment";
        if ("saveClip".equals(key)) return german ? "Clip speichern" : "Save clip";
        if ("cancel".equals(key)) return german ? "Abbrechen" : "Cancel";
        if ("removeMoment".equals(key)) return german
                ? "Diesen Moment entfernen" : "Remove this moment";
        if ("pinMoment".equals(key)) return german
                ? "Diesen Moment festhalten" : "Pin this moment";
        return key;
    }

    /** Pure study-room words EN+DE (matchlab7): the freeze-frame
     *  mission, expert-guide self-mark, study card and study clips
     *  were the last EN-only rooms on the desk; every visible and
     *  spoken word there now has its German twin, same facts, no
     *  invented numbers, self-mark never an expert grade. */
    static String roomWord(String key, boolean german) {
        switch (key) {
            case "ffNoMatch": return german
                    ? "Noch kein StatsBomb-Spiel gespeichert — öffne zuerst die Studienkarte unten. Hier wird nichts erfunden, also gibt es noch keine Mission."
                    : "No StatsBomb match stored yet — open the study card below first. Nothing here is invented, so there is no mission yet.";
            case "ffTooFew": return german
                    ? "Weniger als zwei verortete Schüsse in dieser Datei — daraus lässt sich keine Mission stellen."
                    : "Fewer than two located shots in this file — no mission can be set from it.";
            case "ffScaffoldOff": return german
                    ? "Gerüst entfernt — lies die Tafel selbst, lege die volle Vorhersage und das Warum fest, nimm dann die Rückmeldung."
                    : "Scaffolding removed — read the board yourself, commit the full call and why, then take the feedback.";
            case "ffYourShot": return german
                    ? "Dein Schuss — Ausgang und xG verborgen: "
                    : "Your shot — outcome and xG hidden: ";
            case "ffStep1": return german
                    ? "Schritt 1 — Instinkt, vor dem Standbild: Tor, Parade oder daneben?"
                    : "Step 1 — instinct, before the frame: goal, save or miss?";
            case "ffReveal": return german ? "Standbild zeigen" : "Reveal the freeze frame";
            case "ffInstinctFirst": return german
                    ? "Lege zuerst einen Instinkt fest" : "Commit an instinct first";
            case "ffCommit": return german
                    ? "Festlegen — Ausgang und xG zeigen" : "Commit — reveal outcome + xG";
            case "ffPickFirst": return german
                    ? "Wähle zuerst eine Vorhersage und benenne dein Zeichen"
                    : "Pick a call and name your cue first";
            case "ffHeld": return german
                    ? "Du hast deinen Instinkt gehalten. " : "You held your instinct. ";
            case "ffChallenge": return german
                    ? "Diese Lesart mit Coach K herausfordern"
                    : "Challenge this read with Coach K";
            case "ffNext": return german ? "Nächster Schuss" : "Next shot";
            case "ffExplore": return german
                    ? "Standbild jedes Schusses erkunden" : "Explore every shot's frame";
            case "outcome": return german ? "Ausgang" : "outcome";
            case "notRecorded": return german ? "nicht aufgezeichnet" : "not recorded";
            case "goal": return german ? "Tor" : "Goal";
            case "ownGoal": return german ? "Eigentor" : "Own goal";
            case "selfMarkHead": return german
                    ? "Deine Analyse an einem Expertenleitfaden messen"
                    : "Mark your analysis against an expert guide";
            case "selfMarkBody": return german
                    ? "Wähle eine Aufgabe, arbeite sie durch und hake dann die Leitfadenpunkte ab, die deine Analyse erfüllt hat. Eine Selbstmarkierung — keine Expertennote."
                    : "Pick a challenge, work it through, then tick the guide points your analysis met. A self-mark — not an expert grade.";
            case "saveMark": return german ? "Meine Markierung speichern" : "Save my mark";
            case "studyRealHead": return german ? "Ein echtes Spiel studieren" : "Study a real match";
            case "openStudy": return german ? "Studienschirm öffnen" : "Open the study screen";
            case "clipsFromMatch": return german ? "Clips aus diesem Spiel" : "Clips from this match";
            case "studyClipsHead": return german
                    ? "Studien-Clips — Profispiele" : "Study clips — pro matches";
            case "studyClipsBody": return german
                    ? "Volle Spiele und Highlights von offiziellen Kanälen, um zu studieren, wie ein Profispiel wirklich gespielt wird."
                    : "Full matches and highlights from official channels, to study the way a pro game is actually played.";
            case "noStudyClips": return german
                    ? "In dieser Version sind keine Studien-Clips gelistet."
                    : "No study clips are listed in this build.";
            case "watch": return german ? "Ansehen" : "Watch";
            case "saveCopy": return german ? "Kopie speichern" : "Save a copy";
            case "logFirst": return german
                    ? "Protokolliere zuerst ein Spiel — eine Kopie wird gegen dieses Spiel gespeichert"
                    : "Log a match first — a copy is saved against this match";
            case "copyNotSaved": return german
                    ? "Diese Kopie wurde nicht gespeichert" : "That copy was not saved";
            case "savedToClips": return german
                    ? "In deinen Clips gespeichert" : "Saved to your clips";
            case "youtubeLine": return german
                    ? "Öffnet auf YouTube — ob ein Video spielt, entscheidet YouTube, nicht die App — und braucht eine Verbindung. Hier wird nichts heruntergeladen oder behalten."
                    : "Opens on YouTube — whether a video plays is YouTube's, not the app's — and needs a connection. Nothing here downloads or keeps the video.";
            case "opensAt": return german ? "öffnet bei " : "opens at ";
            case "fullMatch": return german ? "volles Spiel" : "full match";
            case "pressingTail": return german
                    ? "Restverteidigung — als Kroatien hoch presste, lag der Raum hinter ihrem Pressing. Pogbas Tor in der 58. Minute kam direkt aus einem Ballgewinn im letzten Drittel in derselben Minute."
                    : "Rest defence — with Croatia pressing high, the space was behind their press. Pogba's 58' goal came straight from a final-third ball win in the same minute.";
            case "show": return german ? "Zeigen" : "Show";
            case "hide": return german ? "Verbergen" : "Hide";
            case "france": return german ? "Frankreich" : "France";
            case "croatia": return german ? "Kroatien" : "Croatia";
            default: return key;
        }
    }

    /** Pure clip-editor / practice-room words EN+DE
     *  (matchlab8): tags, guided self-mark, set-piece routine,
     *  drill/quiz/chain/decision practice, add-clip form and
     *  pinned moments were the last EN-only rooms; same facts,
     *  same stored values, self-mark never a grade, routine
     *  designed-not-tested honesty kept word for word. */
    static String clipWord(String key, boolean german) {
        switch (key) {
            case "ffRound": return german
                    ? "Runde"
                    : "Round";
            case "ffYourCalls": return german
                    ? "deine Vorhersagen"
                    : "your calls";
            case "ffNoneYet": return german
                    ? "noch keine"
                    : "none yet";
            case "ofWord": return german
                    ? "von"
                    : "of";
            case "ffRight": return german
                    ? "richtig"
                    : "right";
            case "ffBaseRate": return german
                    ? "immer den häufigsten Ausgang zu wählen ergibt"
                    : "always calling the commonest outcome scores";
            case "ffBeatBase": return german
                    ? "bei diesen Schüssen — schlage das, nicht 50 %."
                    : "on these shots — beat that, not 50%.";
            case "ffStep2": return german
                    ? "Schritt 2 — endgültige Vorhersage. Halte oder ändere deinen Instinkt"
                    : "Step 2 — final call. Keep or change your instinct";
            case "ffNameCue": return german
                    ? "und benenne das Zeichen, das entschieden hat."
                    : "and name the cue that decided it.";
            case "ffMovedYou": return german
                    ? "Das Standbild hat dich bewegt von"
                    : "The frame moved you from";
            case "ffRecorded": return german
                    ? "Als Beleg gespeichert"
                    : "Recorded as evidence";
            case "ffCalls": return german
                    ? "Vorhersagen"
                    : "calls";
            case "ffVsBase": return german
                    ? "gegenüber der Basisrate"
                    : "vs base rate";
            case "ffNotRecorded": return german
                    ? "Nicht gespeichert — gespeicherte Belege sind unlesbar und wurden unverändert gelassen."
                    : "Not recorded — stored evidence is unreadable and was left untouched.";
            case "ffStage3": return german
                    ? "Stufe 3 — Rückmeldung"
                    : "Stage 3 — Feedback";
            case "savedMark": return german
                    ? "Gespeicherte Markierung"
                    : "Saved mark";
            case "guidePoints": return german
                    ? "Leitfadenpunkte."
                    : "guide points.";
            case "inOutHead": return german
                    ? "Ein / Aus (Sekunden im Video)"
                    : "In / out (seconds into the video)";
            case "inHint": return german
                    ? "Ein, z. B. 12"
                    : "In, e.g. 12";
            case "outHint": return german
                    ? "Aus, z. B. 48"
                    : "Out, e.g. 48";
            case "saveInOut": return german
                    ? "Ein / Aus speichern"
                    : "Save in / out";
            case "enterSeconds": return german
                    ? "Gib ganze Sekunden ein, z. B. 12"
                    : "Enter whole seconds, e.g. 12";
            case "inOutSaved": return german
                    ? "Ein / Aus gespeichert"
                    : "In / out saved";
            case "notSaved": return german
                    ? "Das wurde nicht gespeichert"
                    : "That was not saved";
            case "tieEvent": return german
                    ? "Mit dem nächsten protokollierten Ereignis verknüpfen"
                    : "Tie to the nearest logged event";
            case "noEventTie": return german
                    ? "Kein protokolliertes Ereignis zum Verknüpfen"
                    : "No logged event to tie to";
            case "tiedEvent": return german
                    ? "Mit dem nächsten protokollierten Ereignis verknüpft"
                    : "Tied to the nearest logged event";
            case "tiedToEvent": return german
                    ? "Verknüpft mit Ereignis"
                    : "Tied to event";
            case "untieEvent": return german
                    ? "Verknüpfung mit dem Ereignis lösen"
                    : "Untie from the event";
            case "tagNotSaved": return german
                    ? "Diese Markierung wurde nicht gespeichert"
                    : "That tag was not saved";
            case "answerHint": return german
                    ? "Deine Antwort, in deinen eigenen Worten"
                    : "Your answer, in your own words";
            case "selfMark": return german
                    ? "Selbstmarkierung"
                    : "Self-mark";
            case "tickSaw": return german
                    ? "Hake ab, was du gesehen hast, bevor du eine Lösung angesehen hast. Die Zahl ist deine Selbstmarkierung, keine Note."
                    : "Tick what you saw before you watched a solution. The count is your self-mark, not a grade.";
            case "evaluateSeen": return german
                    ? "Bewertungszeilen gesehen."
                    : "evaluate lines seen.";
            case "saveAnswerMark": return german
                    ? "Antwort und Selbstmarkierung speichern"
                    : "Save answer and self-mark";
            case "savedWithClip": return german
                    ? "Mit diesem Clip gespeichert"
                    : "Saved with this clip";
            case "designRoutine": return german
                    ? "Entwirf die Routine gegen die Verteidigung in diesem Video und beurteile sie dann an dem, was wirklich geschah. Timing und Ausführung lassen sich hier nicht proben — das braucht eine Mannschaft auf dem Platz. Allein üben kannst du den Entwurf."
                    : "Design the routine against the defence on this video, then judge it against what actually happened. Timing and execution can't be rehearsed here — that needs a team on a pitch. What you can practise solo is the design.";
            case "deliveryNotSaved": return german
                    ? "Diese Hereingabe wurde nicht gespeichert"
                    : "That delivery was not saved";
            case "whoAttacks": return german
                    ? "Wer greift den Ball an?"
                    : "Who attacks the ball?";
            case "whyBeats": return german
                    ? "Warum schlägt sie diese Verteidigung?"
                    : "Why does it beat this defence?";
            case "saveRoutine": return german
                    ? "Routine speichern"
                    : "Save routine";
            case "routineSaved": return german
                    ? "Routine mit diesem Clip gespeichert"
                    : "Routine saved with this clip";
            case "routineNotSaved": return german
                    ? "Diese Routine wurde nicht gespeichert"
                    : "That routine was not saved";
            case "designFirst": return german
                    ? "Entwirf zuerst die Routine — der Ausgang bleibt verborgen, bis du dich auf einen Entwurf festgelegt hast."
                    : "Design the routine first — the outcome stays hidden until you have committed to a design.";
            case "noOutcomeYet": return german
                    ? "Für diesen Clip ist noch kein Ausgang aufgezeichnet — die Routine ist entworfen, nicht getestet. Beurteile sie, wenn du siehst, was geschah."
                    : "No outcome recorded for this clip yet — the routine is designed, not tested. Judge it when you see what happened.";
            case "whatHappened": return german
                    ? "Was wirklich geschah"
                    : "What actually happened";
            case "whyOneLine": return german
                    ? "Warum — in einer Zeile"
                    : "Why — in one line";
            case "recordVerdict": return german
                    ? "Urteil festhalten"
                    : "Record verdict";
            case "pickVerdictFirst": return german
                    ? "Wähle zuerst Behalten, Ändern oder Verwerfen"
                    : "Pick keep, change or drop first";
            case "verdictNotSaved": return german
                    ? "Dieses Urteil wurde nicht gespeichert"
                    : "That verdict was not saved";
            case "practiceIntro": return german
                    ? "Mache aus dem, was der Clip zeigt, etwas, das du tust. Jedes wird erst in deinem Portfolio festgehalten, wenn du es abschließt."
                    : "Turn what the clip shows into something you do. Each one is recorded in your portfolio only when you finish it.";
            case "makeDrill": return german
                    ? "Eine Übung aus diesem Clip machen"
                    : "Make a drill from this clip";
            case "checkWorked": return german
                    ? "Prüfe, ob es wirkte"
                    : "Check it worked";
            case "builtFrom": return german
                    ? "Gebaut aus"
                    : "Built from";
            case "differentDrill": return german
                    ? "Eine andere Übung aus diesem Clip versuchen"
                    : "Try a different drill from this clip";
            case "recordedPortfolio": return german
                    ? "In deinem Portfolio festgehalten."
                    : "Recorded in your portfolio.";
            case "markDrillDone": return german
                    ? "Übung als erledigt markieren"
                    : "Mark drill done";
            case "sendDrill": return german
                    ? "Diese Übung an den Session Designer senden"
                    : "Send this drill to Session Designer";
            case "quizNext": return german
                    ? "Quiz: Was geschieht als Nächstes?"
                    : "Quiz: what happens next?";
            case "tagMinuteQuiz": return german
                    ? "Markiere zuerst oben eine Minute — das Quiz fragt, was dein Protokoll nach diesem Clip sagt."
                    : "Tag a minute above first — the quiz asks what your log says happens after this clip.";
            case "tagMinuteChain": return german
                    ? "Markiere zuerst oben eine Minute — die Kette fragt, was dein Protokoll nach diesem Clip sagt."
                    : "Tag a minute above first — the chain asks what your log says happens after this clip.";
            case "nothingLoggedAfter": return german
                    ? "Nichts ist protokolliert nach"
                    : "Nothing is logged after";
            case "logNextFirst": return german
                    ? "protokolliere zuerst, was im Spiel als Nächstes geschieht."
                    : "log what happens next in the match first.";
            case "oneKindOnly": return german
                    ? "In diesem Spiel ist nur eine Ereignisart protokolliert, also gibt es nichts zu wählen. Protokolliere zuerst mehr Vielfalt."
                    : "Only one kind of event is logged in this match, so there is nothing to choose between. Log more variety first.";
            case "pauseClipAt": return german
                    ? "Halte den Clip an bei"
                    : "Pause the clip at";
            case "logSaysNext": return german
                    ? "Was sagt dein Protokoll, geschieht als Nächstes?"
                    : "What does your log say happens next?";
            case "rightWord": return german
                    ? "Richtig"
                    : "Right";
            case "notThisTime": return german
                    ? "Diesmal nicht"
                    : "Not this time";
            case "youPredicted": return german
                    ? "Du hast vorhergesagt"
                    : "You predicted";
            case "harderQuiz": return german
                    ? "Schwereres Quiz: die nächsten drei Ereignisse"
                    : "Harder quiz: the next three events";
            case "stepWord": return german
                    ? "Schritt"
                    : "Step";
            case "afterWord": return german
                    ? "nach"
                    : "after";
            case "whatNext": return german
                    ? "was geschieht als Nächstes?"
                    : "what happens next?";
            case "youSaid": return german
                    ? "du sagtest"
                    : "you said";
            case "loggedWord": return german
                    ? "protokolliert"
                    : "logged";
            case "decideHere": return german
                    ? "Entscheide: Was würdest du hier tun?"
                    : "Decide: what would you do here?";
            case "youChose": return german
                    ? "Du hast gewählt"
                    : "You chose";
            case "writeModel": return german
                    ? "Das in mein Spielmodell schreiben"
                    : "Write this into my game model";
            case "defendCoachK": return german
                    ? "Verteidige es gegenüber Coach K im Sparring-Tab des Spielmodells — die Modellprüfung oben nimmst du mit."
                    : "Defend it to Coach K in the Game Model sparring tab — the model check above is what you take with you.";
            case "recordDecision": return german
                    ? "Diese Entscheidung festhalten"
                    : "Record this decision";
            case "notSavedDevice": return german
                    ? "Auf diesem Gerät nicht gespeichert"
                    : "Not saved on this device";
            case "whatHappensClip": return german
                    ? "Was geschieht in diesem Clip?"
                    : "What happens in this clip?";
            case "clipMinuteHint": return german
                    ? "Spielminute, in der dieser Clip beginnt, z. B. 63"
                    : "Match minute this clip starts, e.g. 63";
            case "noMoment": return german
                    ? "Kein bestimmter Moment"
                    : "No specific moment";
            case "loggedMoment": return german
                    ? "Protokollierter Moment"
                    : "Logged moment";
            case "clipNotSaved": return german
                    ? "Dieser Clip wurde nicht gespeichert"
                    : "That clip was not saved";
            case "pinnedIn": return german
                    ? "Festgehalten im"
                    : "Pinned in the";
            case "tapBoardMove": return german
                    ? "tippe auf die Tafel, um ihn zu verschieben."
                    : "tap the board to move it.";
            case "tapBoardPlace": return german
                    ? "Tippe auf die Tafel, um den Moment zu setzen, und halte ihn dann fest."
                    : "Tap the board to place the moment, then pin it.";
            case "minuteHint": return german
                    ? "Minute, z. B. 63"
                    : "Minute, e.g. 63";
            case "whatSawHint": return german
                    ? "Was hast du gesehen? (optional)"
                    : "What did you see? (optional)";
            case "noMomentsHead": return german
                    ? "Noch keine Momente festgehalten"
                    : "No moments pinned yet";
            case "noMomentsBody": return german
                    ? "Deine Momente sitzen auf der Tafel neben den echten Daten — dein Auge gegen den Datensatz."
                    : "Your moments sit on the board next to the real data — your eye against the record.";
            case "momentNotSaved": return german
                    ? "Dieser Moment wurde nicht gespeichert"
                    : "That moment was not saved";
            case "noPicker": return german
                    ? "Auf diesem Gerät ist keine Dateiauswahl verfügbar"
                    : "No file picker available on this device";
            case "studyClip": return german
                    ? "Studien-Clip"
                    : "Study clip";
            default: return key;
        }
    }

    /** Pure full-time/opponent-room words EN+DE (matchlab9):
     *  the report, opposition brief, adaptation timeline and
     *  opponent debrief speak the same plaque grammar; every
     *  capability/uncertainty word is stated, never implied
     *  by colour, and no number is invented here. */
    static String fullTimeWord(String key, boolean german) {
        switch (key) {
            case "oppBrief": return german
                    ? "Gegner-Briefing \u00b7 Archetyp"
                    : "Opposition brief \u00b7 archetype";
            case "oppCaption": return german
                    ? "Cremefarbene Punkte: ihre Linien. Gestrichelte "
                            + "Linie: wo das Pressing einsetzt. Sie "
                            + "verteidigen das linke Tor."
                    : "Cream dots: their lines. Dashed line: where "
                            + "the press engages. They defend the "
                            + "left goal.";
            case "assistant": return german
                    ? "Co-Trainer" : "Assistant coach";
            case "workedExample": return german
                    ? "Durchgerechnetes Beispiel" : "Worked example";
            case "predictedImpact": return german
                    ? "Vorhergesagte Wirkung" : "Predicted impact";
            case "oppTimeline": return german
                    ? "So haben sie sich angepasst"
                    : "How they adapted";
            case "oppNever": return german
                    ? "Sie mussten sich nie umstellen \u2014 es "
                            + "bildete sich kein wiederholtes Muster, "
                            + "das sie lesen konnten. Auch das ist "
                            + "eine Information."
                    : "They never had to adjust \u2014 no repeated "
                            + "pattern formed for them to read. That "
                            + "is information too.";
            case "whatOpened": return german
                    ? "Was es ge\u00f6ffnet hat" : "What it opened";
            case "declaredRule": return german
                    ? "Jede Anpassung oben folgte einer erkl\u00e4rten "
                            + "Regel \u2014 keine versteckten "
                            + "Schwierigkeits\u00e4nderungen."
                    : "Every adjustment above followed a declared "
                            + "rule \u2014 no hidden difficulty changes.";
            case "oppDebrief": return german
                    ? "Nachbesprechung \u00b7 " : "Debrief \u00b7 reading the ";
            case "rubric": return german ? "Bewertung" : "Rubric";
            case "identification": return german
                    ? "Erkennung" : "Identification";
            case "adaptationResponse": return german
                    ? "Reaktion auf Anpassungen"
                    : "Adaptation response";
            case "gameState": return german
                    ? "Spielstand" : "Game state";
            case "overall": return german ? "Gesamt" : "Overall";
            case "challenge": return german
                    ? "Coach-K-Herausforderung" : "Coach K challenge";
            case "portfolio": return "Portfolio";
            case "evidenceRecorded": return german
                    ? "Belege f\u00fcr diese Identit\u00e4t festgehalten "
                            + "\u2014 sie bestimmen die Anleitungsstufe "
                            + "und Anpassungsstufe deines n\u00e4chsten "
                            + "Aufeinandertreffens mit ihnen."
                    : "Evidence recorded for this identity \u2014 it "
                            + "sets the guidance stage and adaptivity "
                            + "tier of your next meeting with them.";
            case "reportState": return german
                    ? "Simuliertes Spiel \u2014 Trainingsmodell, keine "
                            + "Prognose. Jede Zahl ist eine illustrative "
                            + "Trainings-Einsch\u00e4tzung; wo die Daten "
                            + "kein Urteil tragen, wird es "
                            + "zur\u00fcckgehalten statt erfunden."
                    : "Simulated match \u2014 training model, not a "
                            + "prediction. Every number is an "
                            + "illustrative training read; where the "
                            + "data cannot carry a verdict, it is "
                            + "withheld rather than invented.";
            default: return key;
        }
    }

    /** Pure figures-table spoken line EN+DE: one TalkBack stop
     *  per metric naming both teams and both counted values, so
     *  the duotone figures never carry meaning by colour alone. */
    static String figuresSpoken(String label, String france,
            String croatia, boolean german) {
        return label + ": " + roomWord("france", german) + " " + france
                + ", " + roomWord("croatia", german) + " " + croatia;
    }

    /** Framed artwork: pitch + timeline hang in one square
     *  hairline plaque with a muted caption under the frame,
     *  like the lesson scene -- not a rounded broadcast plate
     *  with a legend painted on the canvas. */
    static LinearLayout artworkFrame(Context c, String caption) {
        LinearLayout frame = plaque(c);
        frame.setTag("matchlab-artwork-frame");
        if (caption != null && !caption.isEmpty()) {
            TextView cap = label(c, caption);
            cap.setTag("matchlab-artwork-caption");
            frame.addView(cap);
        }
        return frame;
    }

    /** Clickable numbered index row for desk destinations:
     *  same routes/labels as the old pill rail, one TalkBack
     *  stop, 56dp target, gold never spent on navigation. */
    static LinearLayout indexAction(Context c, String numeral,
            String label, String spoken, Runnable action) {
        LinearLayout row = indexRow(c, numeral, label, null, false);
        row.setClickable(true);
        row.setFocusable(true);
        TrequoA11y.buttonRole(row);
        row.setContentDescription(spoken == null || spoken.isEmpty()
                ? label : spoken);
        row.setOnClickListener(v -> action.run());
        return row;
    }

    /** Picker tab without the pill: cream serif when chosen
     *  under the family's one gold hairline, muted serif
     *  otherwise, 56dp target, selected spoken EN+DE. */
    static TextView choiceTab(Context c, String label,
            boolean selected, boolean german, Runnable action) {
        TextView t = new TextView(c);
        t.setText(stripGlyphEdges(label));
        t.setTag("matchlab-choice-tab");
        t.setTextSize(17f);
        t.setTypeface(TrequoType.display(c));
        t.setTextColor(selected ? PremiumUi.CREAM : TrequoTheme.TEXT_MUTED);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setEllipsize(null);
        t.setMinHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setMinimumHeight(PremiumUi.dp(c, PLAQUE_MIN_DP));
        t.setPadding(0, PremiumUi.dp(c, 12), PremiumUi.dp(c, 20),
                PremiumUi.dp(c, 12));
        t.setBackground(selected ? hairlineTopGold(c) : hairlineTop(c));
        t.setClickable(true);
        t.setFocusable(true);
        TrequoA11y.buttonRole(t);
        t.setContentDescription(stripGlyphEdges(label)
                + (selected ? (german ? ", ausgewählt" : ", selected") : ""));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    /** Empty state as plaque, not a boxed state card: serif
     *  head, muted body, one TalkBack stop, same strings. */
    static LinearLayout emptyPlaque(Context c, String title, String body) {
        LinearLayout box = plaque(c);
        box.setTag("matchlab-empty-plaque");
        box.addView(head(c, title));
        if (body != null && !body.isEmpty()) {
            TextView b = TrequoUi.text(c, body,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_MUTED, false);
            b.setEllipsize(null);
            box.addView(b);
        }
        TrequoA11y.group(box, title
                + (body == null || body.isEmpty() ? "" : ". " + body));
        return box;
    }

    /** Pure live-matchday words EN+DE: hand-counted provenance
     *  and uncertainty in words above the figures, selected
     *  state spoken not glyph/colour-only. No invented data:
     *  an unmade tag is withheld, never filled in. */
    static String liveWord(String key, boolean german) {
        switch (key) {
            case "countedLabel": return german
                    ? "Von Hand gez\u00e4hlt" : "Counted by hand";
            case "countedBody": return german
                    ? "Jede Zahl hier ist eine Markierung von Hand "
                            + "an der Seitenlinie, kein gemessenes "
                            + "Tracking und keine Prognose. Eine "
                            + "Markierung, die nicht gemacht wurde, "
                            + "wird zur\u00fcckgehalten statt erfunden."
                    : "Every figure here is a hand-made pitch-side "
                            + "tag, not measured tracking and not a "
                            + "prediction. A tag that was not made is "
                            + "withheld rather than invented.";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "zoneNone": return german
                    ? "Keine Zone gew\u00e4hlt \u2014 Markierungen "
                            + "tragen keinen Ort"
                    : "No zone chosen \u2014 tags carry no place";
            case "figuresSpoken": return german
                    ? "Tore, Sch\u00fcsse und Chancen, von Hand "
                            + "gez\u00e4hlt"
                    : "Goals, shots and chances, counted by hand";
            default: return key;
        }
    }

    /** Pure interval-room words EN+DE (matchlab11): the
     *  half-time read is a model sketch above the figures,
     *  selection and the defended-note block are words, never
     *  colour/alpha only. No number is invented here. */
    static String halfWord(String key, boolean german) {
        switch (key) {
            case "readLabel": return german
                    ? "Die Halbzeit-Lesart" : "The interval read";
            case "readBody": return german
                    ? "Diese Lesart kommt aus dem Trainingsmodell "
                            + "der ersten Halbzeit, nicht aus einer "
                            + "Messung. Was sie nicht tragen kann, "
                            + "wird zur\u00fcckgehalten statt erfunden."
                    : "This read comes from the first-half "
                            + "training model, not from a "
                            + "measurement. What it cannot carry "
                            + "is withheld rather than invented.";
            case "figuresSpoken": return german
                    ? "Spielstand zur Halbzeit, Trainingsmodell"
                    : "Half-time score, training model";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "defendLabel": return german
                    ? "Deine Verteidigung" : "Your defence";
            case "blockedWord": return german
                    ? "Noch nicht weiter" : "Not yet";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            default: return key;
        }
    }

    /** Pure guided-room words EN+DE (matchlab12): the
     *  assistant-coach forecast, realism brief and outcome
     *  read are training reads stated above their figures,
     *  selection is a visible word, empty rooms are stated
     *  as plaques. No number is invented here. */
    static String guideWord(String key, boolean german) {
        switch (key) {
            case "roomHead": return german
                    ? "Die gef\u00fchrte Entscheidung"
                    : "The guided decision";
            case "readLabel": return german
                    ? "Die Trainings-Lesart" : "The training read";
            case "readBody": return german
                    ? "Diese Einsch\u00e4tzung kommt aus dem "
                            + "Trainingsmodell, nicht aus einer "
                            + "Messung. Was sie nicht tragen kann, "
                            + "wird zur\u00fcckgehalten statt erfunden."
                    : "This estimate comes from the training "
                            + "model, not from a measurement. What "
                            + "it cannot carry is withheld rather "
                            + "than invented.";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "emptyHead": return german
                    ? "Noch nichts zu lesen" : "Nothing to read yet";
            case "figuresSpoken": return german
                    ? "Prozess-Werte, Trainingsmodell"
                    : "Process reads, training model";
            case "momentumLabel": return german
                    ? "Schwung" : "Momentum";
            case "outcomeHead": return german
                    ? "Was die Sequenzen tragen"
                    : "What the sequences carry";
            case "verdictHead": return german
                    ? "Erlaubt oder zur\u00fcckgehalten"
                    : "Allowed or withheld";
            default: return key;
        }
    }

    /** Pure play-surface words EN+DE (matchlab13): the live
     *  decision, stretch, feed and full-time debrief rooms are
     *  training reads stated above their figures, kind and
     *  selection are visible words, empty rooms are plaques.
     *  No number is invented here. */
    static String playWord(String key, boolean german) {
        switch (key) {
            case "decisionLabel": return german
                    ? "Die Entscheidung" : "The decision";
            case "situationLabel": return german
                    ? "Die Lage" : "The situation";
            case "chooseLabel": return german
                    ? "Deine Wahl" : "Your call";
            case "chooseHead": return german
                    ? "W\u00e4hle eine Anpassung"
                    : "Choose one adjustment";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "readLabel": return german
                    ? "Die Trainings-Lesart" : "The training read";
            case "readBody": return german
                    ? "Diese Lesart kommt aus dem Trainingsmodell, "
                            + "nicht aus einer Messung. Was sie nicht "
                            + "tragen kann, wird zur\u00fcckgehalten "
                            + "statt erfunden."
                    : "This read comes from the training model, "
                            + "not from a measurement. What it cannot "
                            + "carry is withheld rather than invented.";
            case "stretchLabel": return german
                    ? "Die Phase" : "The stretch";
            case "feedLabel": return german
                    ? "Das Spielprotokoll" : "The match record";
            case "debriefLabel": return german
                    ? "Die Nachbesprechung" : "The debrief";
            case "emptyHead": return german
                    ? "Noch nichts zu lesen" : "Nothing to read yet";
            case "figuresSpoken": return german
                    ? "Entscheidungs-Werte, Trainingsmodell"
                    : "Decision figures, training model";
            default: return key;
        }
    }

    /** Pure match-record words EN+DE (matchlab14): trends,
     *  opponent memory, claim verdict, ranked counts and the
     *  match week are own-record reads stated above their
     *  figures; small samples and unmade entries are withheld
     *  in words, selection/best/done are visible words, never
     *  gold or verdict colour alone. No number invented. */
    static String recordWord(String key, boolean german) {
        switch (key) {
            case "trendsLabel": return german
                    ? "Die eigene Bilanz" : "Your own record";
            case "opponentLabel": return german
                    ? "Gegner-Ged\u00e4chtnis" : "Opponent memory";
            case "readLabel": return german
                    ? "Die Lesart" : "The read";
            case "readBody": return german
                    ? "Jede Zahl hier kommt aus deinen eigenen "
                            + "Eintr\u00e4gen, nicht aus einer Messung. "
                            + "Wenige Spiele tragen kein Urteil \u2014 "
                            + "was die Eintr\u00e4ge nicht tragen, wird "
                            + "zur\u00fcckgehalten statt erfunden."
                    : "Every figure here comes from your own "
                            + "entries, not from a measurement. A few "
                            + "matches carry no verdict \u2014 what the "
                            + "entries cannot carry is withheld rather "
                            + "than invented.";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "best": return german
                    ? "H\u00f6chster Wert" : "Highest value";
            case "change": return german
                    ? "Ver\u00e4nderung" : "Change";
            case "first": return german ? "Erstes" : "First";
            case "last": return german ? "Letztes" : "Last";
            case "verdictLabel": return german
                    ? "Deine Aussage, gepr\u00fcft"
                    : "Your claim, checked";
            case "boardLabel": return german
                    ? "Gez\u00e4hlte Ereignisse" : "Counted events";
            case "weekLabel": return german
                    ? "Die Spielwoche" : "The match week";
            case "warningLabel": return german
                    ? "Bitte beachten" : "Please note";
            case "doneLabel": return german
                    ? "Eingetragen" : "Logged";
            case "emptyHead": return german
                    ? "Noch nichts zu lesen" : "Nothing to read yet";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "figuresSpoken": return german
                    ? "Eigene Eintr\u00e4ge, keine Messung"
                    : "Your own entries, not a measurement";
            default: return key;
        }
    }

    /** Pure entry/review-room words EN+DE (matchlab15): the
     *  simulator setup and the match review are stated above
     *  their figures -- a training model and own-log counts,
     *  never a measurement or a verdict; selection is a
     *  visible word, empty rooms are plaques, gold stays the
     *  one selected hairline. No number is invented here. */
    static String entryWord(String key, boolean german) {
        switch (key) {
            case "setupLabel": return german
                    ? "Spiel-Simulator \u00b7 Einrichtung"
                    : "Match simulator \u00b7 Setup";
            case "opponentLabel": return german
                    ? "Der Gegner" : "The opponent";
            case "contextLabel": return german
                    ? "Der Rahmen" : "The context";
            case "stateLabel": return german
                    ? "Der Spielstand" : "The game state";
            case "modelLabel": return german
                    ? "Dein Modell" : "Your model";
            case "predictionLabel": return german
                    ? "Deine Einsch\u00e4tzung" : "Your prediction";
            case "builderLabel": return german
                    ? "Das Startmodell" : "The starter model";
            case "reviewLabel": return german
                    ? "Analyse \u00b7 Fakten zum Training"
                    : "Analyse \u00b7 Facts to training";
            case "evidenceLabel": return german
                    ? "Belege \u00b7 aus deinem Protokoll"
                    : "Evidence \u00b7 from your log";
            case "readingLabel": return german
                    ? "Deine Lesart" : "Your reading";
            case "nextLabel": return german
                    ? "N\u00e4chstes Training" : "Next training";
            case "readLabel": return german
                    ? "Die Lesart" : "The read";
            case "readBody": return german
                    ? "Diese Zahlen kommen aus dem Trainingsmodell "
                            + "oder deinen eigenen Eintr\u00e4gen, nicht "
                            + "aus einer Messung. Was sie nicht tragen, "
                            + "wird zur\u00fcckgehalten statt erfunden."
                    : "These figures come from the training model "
                            + "or your own entries, not from a "
                            + "measurement. What they cannot carry is "
                            + "withheld rather than invented.";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "warningLabel": return german
                    ? "Bitte beachten" : "Please note";
            case "emptyHead": return german
                    ? "Noch nichts zu lesen" : "Nothing to read yet";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "figuresSpoken": return german
                    ? "Eigene Eintr\u00e4ge und Trainingsmodell, "
                            + "keine Messung"
                    : "Your own entries and the training model, "
                            + "not a measurement";
            default: return key;
        }
    }


    /** Pure match-search room words EN+DE (matchlab16): the
     *  catalogue is an index, not a measurement; availability
     *  and provenance are stated in words above the choices
     *  and counted rows, selection is a visible word, gold
     *  stays the one selected hairline. No number invented. */
    static String searchWord(String key, boolean german) {
        switch (key) {
            case "roomLabel": return german
                    ? "Spielsuche \u00b7 Katalog" : "Match search \u00b7 Catalogue";
            case "sourceLabel": return german
                    ? "Die Quelle" : "The source";
            case "fixtureLabel": return german
                    ? "Das Spiel" : "The fixture";
            case "dataLabel": return german
                    ? "Die Daten" : "The data";
            case "videoLabel": return german
                    ? "Das offizielle Video" : "The official video";
            case "hubLabel": return german
                    ? "Alle Ressourcen \u2014 pers\u00f6nliche Bildung"
                    : "All resources \u2014 personal education";
            case "readLabel": return german
                    ? "Die Lesart" : "The read";
            case "readBody": return german
                    ? "Ein Katalog ist ein Verzeichnis, keine Messung. "
                            + "Was eine Quelle nicht hergibt, wird "
                            + "zur\u00fcckgehalten statt erfunden \u2014 "
                            + "Herkunft und Verf\u00fcgbarkeit stehen "
                            + "in Worten bei jeder Zeile."
                    : "A catalogue is an index, not a measurement. "
                            + "What a source cannot give is withheld "
                            + "rather than invented \u2014 provenance "
                            + "and availability are stated in words "
                            + "on every row.";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "figuresSpoken": return german
                    ? "Gez\u00e4hlte Katalogzeilen, keine Messung"
                    : "Counted catalogue rows, not a measurement";
            case "emptyHead": return german
                    ? "Noch keine Zeilen" : "No rows yet";
            default: return key;
        }
    }


    /** Pure guided-analysis room words EN+DE (matchlab17):
     *  commit before reveal is stated in words above every
     *  choice and counted figure; event data answers where it
     *  exists, reasoning is graded where it does not, and a
     *  verdict the data cannot carry is withheld rather than
     *  invented. Selection is a visible word, gold stays the
     *  one selected hairline. No number is invented here. */
    static String guidedWord(String key, boolean german) {
        switch (key) {
            case "roomLabel": return german
                    ? "Analyse \u00b7 Gef\u00fchrte Spielanalyse"
                    : "Analyse \u00b7 Guided match analysis";
            case "readLabel": return german
                    ? "Die Lesart" : "The read";
            case "readBody": return german
                    ? "Lege dich fest, bevor etwas gezeigt wird. "
                            + "Ereignisdaten antworten, wo sie "
                            + "vorliegen; wo sie fehlen, wird deine "
                            + "Begr\u00fcndung bewertet, kein Ergebnis "
                            + "erfunden. Was die Daten nicht tragen, "
                            + "wird zur\u00fcckgehalten statt erfunden."
                    : "Commit before anything is revealed. Event "
                            + "data answers where it exists; where "
                            + "it does not, your reasoning is "
                            + "graded and no result is invented. "
                            + "What the data cannot carry is "
                            + "withheld rather than invented.";
            case "stageGuided": return german
                    ? "Stufe 1 von 3 \u00b7 Gef\u00fchrt, mit "
                            + "Beispiel und Hinweisen"
                    : "Stage 1 of 3 \u00b7 Guided, with worked "
                            + "example and hints";
            case "stageSolo": return german
                    ? "Stufe 2 von 3 \u00b7 Allein, keine "
                            + "Aufl\u00f6sung vor dem Bericht"
                    : "Stage 2 of 3 \u00b7 On your own, no "
                            + "reveal before the full report";
            case "stageFeedback": return german
                    ? "Stufe 3 von 3 \u00b7 R\u00fcckmeldung"
                    : "Stage 3 of 3 \u00b7 Feedback";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "figuresSpoken": return german
                    ? "Gez\u00e4hlte Eintr\u00e4ge und Rubrik, "
                            + "keine Messung des Spiels"
                    : "Counted entries and rubric, not a "
                            + "measurement of the match";
            case "emptyHead": return german
                    ? "Noch keine Spiele hier" : "No matches here yet";
            default: return key;
        }
    }


    /** Pure film-room words EN+DE (matchlab18): the last
     *  MatchLab rooms -- video, study picker, study list,
     *  search keys, week date sheet -- speak the plaque
     *  grammar. The Game Lab loop is stated in words above
     *  every note field: notes become principles, principles
     *  shape the game model, the model is stress-tested in
     *  Game Lab simulation, feedback revises principles and
     *  model. Nothing dead-ends as text; what the data
     *  cannot carry is withheld rather than invented. */
    static String filmWord(String key, boolean german) {
        switch (key) {
            case "roomLabel": return german
                    ? "Analyse \u00b7 Filmraum" : "Analyse \u00b7 Film room";
            case "studyLabel": return german
                    ? "Analyse \u00b7 Profispiele studieren"
                    : "Analyse \u00b7 Study pro matches";
            case "readLabel": return german
                    ? "Die Lesart" : "The read";
            case "readBody": return german
                    ? "Der Film ist das Werk, die Plakette daneben "
                            + "ist die Lesart. Gemessen heisst aus "
                            + "Positionen gelesen, erkannt heisst "
                            + "Regelurteil \u2014 pr\u00fcfe es am Clip, "
                            + "bevor du daraus trainierst. Was die "
                            + "Daten nicht tragen, wird "
                            + "zur\u00fcckgehalten statt erfunden."
                    : "The film is the work, the plaque beside it "
                            + "is the read. Measured is read from "
                            + "positions, detected is a rule's call "
                            + "\u2014 check it on the clip before you "
                            + "coach from it. What the data cannot "
                            + "carry is withheld rather than invented.";
            case "loopLabel": return german
                    ? "Der Kreislauf" : "The loop";
            case "loopBody": return german
                    ? "Notizen und Beobachtungen werden zu "
                            + "Prinzipien. Prinzipien formen das "
                            + "Spielmodell. Game Lab pr\u00fcft das "
                            + "Modell in der Simulation. Die "
                            + "R\u00fcckmeldung revidiert Prinzipien "
                            + "und Modell \u2014 keine Notiz bleibt "
                            + "toter Text."
                    : "Notes and observations become principles. "
                            + "Principles shape the game model. "
                            + "Game Lab stress-tests the model in "
                            + "simulation. Feedback revises the "
                            + "principles and the model \u2014 no "
                            + "note stays dead text.";
            case "momentsLabel": return german
                    ? "Momente" : "Moments";
            case "evidenceLabel": return german
                    ? "Belege in diesem Moment"
                    : "Evidence at this moment";
            case "saveLabel": return german
                    ? "Diesen Moment sichern" : "Save this moment";
            case "noteLabel": return german
                    ? "Deine Notiz" : "Your note";
            case "measureLabel": return german
                    ? "Messen" : "Measure";
            case "nextStep": return german
                    ? "N\u00e4chster Schritt" : "Next step";
            case "selected": return german
                    ? "ausgew\u00e4hlt" : "selected";
            case "back": return german ? "Zur\u00fcck" : "Back";
            case "figuresSpoken": return german
                    ? "Gez\u00e4hlte Momente und Belege, keine "
                            + "Messung des Spiels"
                    : "Counted moments and evidence rows, not a "
                            + "measurement of the match";
            case "emptyHead": return german
                    ? "Noch kein Film hier" : "No film here yet";
            default: return key;
        }
    }

    /** Game Lab loop as one plaque line EN+DE: visible in
     *  every film/study room so a saved note is seen feeding
     *  principles, model, simulation and feedback. */
    static LinearLayout loopPlaque(Context c, boolean german) {
        LinearLayout box = plaqueLine(c,
                filmWord("loopLabel", german),
                filmWord("loopBody", german));
        box.setTag("matchlab-gamelab-loop-plaque");
        return box;
    }

    /** Pure chain-strip words EN+DE (matchlab19): the whole
     *  Game Lab chain in one plaque line, at most 25 visible
     *  words, so every MatchLab room shows notes feeding
     *  principles, model, simulation and feedback without a
     *  cockpit diagram. Capability is stated the same way:
     *  shown only where a source states it, withheld where
     *  none does -- never implied, never invented. */
    static String chainWord(String key, boolean german) {
        switch (key) {
            case "chainLabel": return german
                    ? "Der Kreislauf" : "The loop";
            case "chainBody": return german
                    ? "Notizen \u2192 Prinzipien \u2192 Spielmodell "
                            + "\u2192 Game-Lab-Simulation \u2192 "
                            + "R\u00fcckmeldung revidiert beides."
                    : "Notes \u2192 principles \u2192 game model "
                            + "\u2192 Game Lab simulation \u2192 "
                            + "feedback revises both.";
            case "capabilityLabel": return german
                    ? "F\u00e4higkeit" : "Capability";
            case "capabilityBody": return german
                    ? "Nur gezeigt, wo eine Quelle es sagt; "
                            + "sonst zur\u00fcckgehalten."
                    : "Shown only where a source states it; "
                            + "withheld where none does.";
            default: return key;
        }
    }

    /** Game Lab chain strip: one hairline plaque line EN+DE,
     *  wraps whole at 320/XL/DE, one TalkBack stop, gold
     *  nowhere spent. Visible above figures/actions. */
    static LinearLayout chainStrip(Context c, boolean german) {
        LinearLayout box = plaqueLine(c,
                chainWord("chainLabel", german),
                chainWord("chainBody", german));
        box.setTag("matchlab-chain-strip");
        return box;
    }

    /** Capability as framed plaque line EN+DE beside the
     *  uncertainty plaque: data as plaque, verdict withheld
     *  in words where no source carries it. */
    static LinearLayout capabilityPlaque(Context c, boolean german) {
        LinearLayout box = plaqueLine(c,
                chainWord("capabilityLabel", german),
                chainWord("capabilityBody", german));
        box.setTag("matchlab-capability-plaque");
        return box;
    }

    /** Selected-state chrome for a decision/picker row: gold
     *  hairline when selected (the family's one gold), quiet
     *  hairline otherwise. No fill, no box, no radius. */
    static void rowChrome(View row, boolean selected) {
        row.setBackground(selected
                ? hairlineTopGold(row.getContext())
                : hairlineTop(row.getContext()));
    }
}
