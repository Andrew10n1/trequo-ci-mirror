package com.pitchcraft.coach;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Prove it — the examination arena (R6 part D presentation replacement,
 * 12 Dec 2026; logic from Lane E / queued PR #64, unchanged).
 *
 * <p>Layout replaced from zero. The old screen was three stacked text cards;
 * this is an arena: examination masthead, the scenario pitch canvas first
 * (freeze minute on a schematic pitch — no positions invented, the bank
 * carries none), giant evidence numerals, the capstone journey rail, visual
 * option/commit cards, rubric bars, and every paragraph demoted into a
 * drawer. Depends on R4 {@link PremiumUi}; no R3 BroadcastUi dependency
 * (see {@link ProveItArenaUi}).
 *
 * <p>Preserved exactly: transfer first-attempt commit-before-reveal via
 * {@code TransferProtocol.record}, capstone unlock/submit via
 * {@link CapstoneProtocol} (curriculum capstone/mastery text verbatim, now
 * in drawers), misconception commit-before-reveal + honest self-mark via
 * {@link MisconceptionBank} (W3 counterexample status honoured). Honesty
 * labels are shorter and visual beside the graphic they qualify; the full
 * licence/completeness labels stay verbatim one tap away in drawers.
 * Nothing is graded by a model pretending to be an assessor.
 */
final class ProveItScreen {
    private final Activity a;
    private final LinearLayout body;
    private final KeyValueStore kv;
    private final JSONArray tracks;
    private final Runnable onBack;

    // Transfer state (unchanged from PR #64)
    private String openItemId = "";
    private String chosenOptionId = "";
    private final String[] reasoning = {"", "", "", ""};
    private EditText[] reasoningFields;
    private JSONObject lastTransferResult;
    private String lastTransferItemId = "";
    private String lastChosenOptionId = "";
    private String transferMessage = "";

    // Capstone state (unchanged)
    private String openStageId = "";
    private boolean[] componentsDone = new boolean[0];
    private String artefactDraft = "";
    private EditText artefactField;
    private String capstoneMessage = "";

    // Misconception state (unchanged)
    private String misconceptionAnswer = "";
    private EditText misconceptionField;
    private boolean misconceptionRevealed;
    private String misconceptionMessage = "";
    // Chrome language routes the whole arena (masthead, transfer, capstones,
    // misconception diagnostic; DE copy exists 32/32 in each entry's de
    // object): German labels + de fields with EN fallback, same Locale check
    // MasterclassScreen/MetricExplainerView use. Authored content (transfer
    // items, stage/component/criteria text) passes through as authored.
    private final boolean german = "de".equals(java.util.Locale.getDefault().getLanguage());

    private String t(String english, String deutsch) {
        return german ? deutsch : english;
    }

    private String field(JSONObject entry, String name) {
        return MisconceptionBank.localized(entry, name, german);
    }

    // Presentation state only
    private final Set<String> openDrawers = new HashSet<>();
    private boolean paintedOnce;
    private boolean animateFeedback;
    private View capstoneFormAnchor;
    private boolean scrollToCapstoneForm;

    private ProveItScreen(Activity a, LinearLayout body, KeyValueStore kv,
                          JSONArray tracks, Runnable onBack) {
        this.a = a;
        this.body = body;
        this.kv = kv;
        this.tracks = tracks == null ? new JSONArray() : tracks;
        this.onBack = onBack;
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv,
                       JSONArray tracks, Runnable onBack) {
        new ProveItScreen(a, body, kv, tracks, onBack).paint();
    }

    private void paint() {
        body.removeAllViews();
        reasoningFields = null;
        artefactField = null;
        misconceptionField = null;
        capstoneFormAnchor = null;
        TransferProtocol.ensureLoaded(a);
        MisconceptionBank.ensureLoaded(a);
        TransferProtocol protocol = new TransferProtocol(kv);
        CapstoneProtocol capstones = new CapstoneProtocol(kv);

        int enter = 0;
        View back = backLink();
        body.addView(back);
        View masthead = PremiumUi.masthead(a, t("THE EXAMINATION · FIRST ATTEMPTS COUNT",
                "DIE PRÜFUNG · ERSTVERSUCHE ZÄHLEN"), t("Prove it.", "Beweise es."));
        body.addView(masthead);
        ProveItArenaUi.enter(a, masthead, enter++);
        View chips = ProveItArenaUi.honestyRow(a, t("PREPARATION, NOT A LICENCE",
                "VORBEREITUNG, KEINE LIZENZ"), t("NO MODEL GRADES YOU", "KEIN MODELL BEWERTET DICH"));
        body.addView(chips);

        // Canvas first: the live scenario (open item, else feedback, else next unseen).
        View arena = paintArena(protocol);
        body.addView(arena, topMargin(20));
        if (!paintedOnce) ProveItArenaUi.enter(a, arena, enter++);

        View scoreboard = paintScoreboard(protocol, capstones);
        body.addView(scoreboard, topMargin(8));
        if (!paintedOnce) ProveItArenaUi.enter(a, scoreboard, enter++);

        View rail = paintJourneyRail(capstones, protocol);
        body.addView(rail, topMargin(16));
        if (!paintedOnce) ProveItArenaUi.enter(a, rail, enter++);

        paintTransferList(protocol);
        paintCapstones(capstones, protocol);
        paintMisconceptions();
        body.addView(spacer(a, 32));
        paintedOnce = true;
        animateFeedback = false;
        if (scrollToCapstoneForm && capstoneFormAnchor != null) {
            scrollToCapstoneForm = false;
            final View anchor = capstoneFormAnchor;
            anchor.post(() -> anchor.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, anchor.getWidth(),
                            Math.min(anchor.getHeight(), PremiumUi.dp(a, 320))), true));
        }
    }

    private LinearLayout.LayoutParams topMargin(int dpValue) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, dpValue);
        return p;
    }

    private View backLink() {
        Button back = button(a, t("← Back", "← Zurück"), false, onBack);
        back.setMinHeight(PremiumUi.dp(a, PremiumUi.TOUCH_DP));
        back.setMinWidth(0);
        back.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
        back.setBackground(null);
        back.setTextColor(TrequoTheme.TEXT_MUTED);
        back.setPadding(0, 0, PremiumUi.dp(a, 12), 0);
        back.setContentDescription(back.getContext().getString(R.string.cd_back));
        LinearLayout wrap = column(a);
        wrap.addView(back, new LinearLayout.LayoutParams(-2, -2));
        return wrap;
    }

    private TextView standfirst(String s) {
        TextView t = text(a, s, 17f, TrequoTheme.TEXT_SECONDARY, false);
        t.setLineSpacing(PremiumUi.dp(a, 3), 1.15f);
        return t;
    }

    private TextView headline(String s) {
        TextView t = text(a, s, PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
        t.setTypeface(EditorialUi.display(a));
        t.setLineSpacing(0, 1.0f);
        return t;
    }

    private LinearLayout drawer(String key, String title, View... content) {
        boolean open = openDrawers.contains(key);
        return ProveItArenaUi.drawer(a, title, open, () -> {
            snapshotDrafts();
            if (open) openDrawers.remove(key);
            else openDrawers.add(key);
            paint();
        }, content);
    }

    private TextView prose(String s) {
        return text(a, s, PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
    }

    // ---- The arena: scenario canvas first ----

    private View paintArena(TransferProtocol protocol) {
        LinearLayout box = column(a);
        if (TransferProtocol.state() != TransferProtocol.State.READY) {
            box.addView(ProveItArenaUi.seal(a, "—", t("Arena closed", "Arena geschlossen"),
                    t("TRANSFER BANK UNAVAILABLE · NOTHING FAKED",
                            "TRANSFERBANK NICHT VERFÜGBAR · NICHTS VORGETÄUSCHT"), false));
            box.addView(drawer("arena-unavailable",
                    t("Why the arena is closed", "Warum die Arena geschlossen ist"),
                    prose(t("The transfer bank is not available in this build (",
                                    "Die Transferbank ist in diesem Build nicht verfügbar (")
                            + TransferProtocol.state()
                            + t("). Nothing is faked in its place.",
                                    "). Nichts wird an ihrer Stelle vorgetäuscht."))),
                    topMargin(12));
            return box;
        }
        TransferProtocol.Item open = openItemId.isEmpty()
                ? null : TransferProtocol.byId(openItemId);
        if (open != null) {
            paintOpenItem(box, protocol, open);
            return box;
        }
        if (lastTransferResult != null) {
            paintFeedback(box, protocol);
            return box;
        }
        TransferProtocol.Item next = firstNextItem(protocol);
        if (next == null) {
            box.addView(ProveItArenaUi.seal(a, "✓",
                    t("Bank exhausted", "Bank ausgeschöpft"),
                    t("EVERY UNSEEN SITUATION ANSWERED",
                            "JEDE UNGESEHENE SITUATION BEANTWORTET"), true));
            return box;
        }
        box.addView(scenarioCanvas(next));
        box.addView(PremiumUi.scoreBug(a, next.home.toUpperCase(java.util.Locale.ROOT),
                next.homeScore + "–" + next.awayScore,
                next.away.toUpperCase(java.util.Locale.ROOT),
                next.minute + "' · " + next.matchLabel.toUpperCase(java.util.Locale.ROOT)),
                topMargin(12));
        TextView q = headline(t("One unseen situation. Your first read counts.",
                "Eine ungesehene Situation. Dein erster Blick zählt."));
        box.addView(q, topMargin(18));
        box.addView(ProveItArenaUi.honestyChip(a, t("COMMIT BEFORE REVEAL · NO RE-ATTEMPT",
                        "FESTLEGEN VOR DER AUFLÖSUNG · KEIN NEUVERSUCH")),
                topMargin(10));
        final String itemId = next.id;
        box.addView(ProveItArenaUi.commitBar(a, t("Enter the arena — ", "Betritt die Arena — ")
                        + ProveItArenaUi.principleLabel(next.principle, german), true, () -> {
                    snapshotDrafts();
                    openItemId = itemId;
                    chosenOptionId = "";
                    lastTransferResult = null;
                    transferMessage = "";
                    paint();
                }), topMargin(16));
        return box;
    }

    private TransferProtocol.Item firstNextItem(TransferProtocol protocol) {
        Set<String> principles = new LinkedHashSet<>();
        for (TransferProtocol.Item item : TransferProtocol.all()) principles.add(item.principle);
        for (String principle : principles) {
            TransferProtocol.Item next = protocol.nextItem(principle);
            if (next != null) return next;
        }
        return null;
    }

    private View scenarioCanvas(TransferProtocol.Item item) {
        ProveItArenaUi.ScenarioPitchView pitch = new ProveItArenaUi.ScenarioPitchView(a);
        List<Integer> eventMinutes = new ArrayList<>();
        for (TransferProtocol.FreezeEvent e : item.freezeEvents) eventMinutes.add(e.minute);
        pitch.setScenario(item.minute, eventMinutes,
                t("Schematic pitch, frozen at minute ", "Schematisches Spielfeld, eingefroren in Minute ")
                        + item.minute + ". " + item.home + " "
                        + item.homeScore + t(" to ", " zu ") + item.awayScore + " " + item.away
                        + ", " + item.matchLabel
                        + t(". No player positions are shown; the bank carries none.",
                                ". Es werden keine Spielerpositionen gezeigt; die Bank "
                                        + "enthält keine."));
        return PremiumUi.pitchMount(a, pitch,
                t("FREEZE ", "EINFRIEREN ") + item.minute
                        + t("' · SCHEMATIC — NO POSITIONS INVENTED",
                                "' · SCHEMATISCH — KEINE POSITIONEN ERFUNDEN"));
    }

    private void paintOpenItem(LinearLayout box, TransferProtocol protocol,
                               TransferProtocol.Item item) {
        box.addView(scenarioCanvas(item));
        box.addView(PremiumUi.scoreBug(a, item.home.toUpperCase(java.util.Locale.ROOT),
                item.homeScore + "–" + item.awayScore,
                item.away.toUpperCase(java.util.Locale.ROOT),
                item.minute + "' · " + item.matchLabel.toUpperCase(java.util.Locale.ROOT)),
                topMargin(12));
        box.addView(standfirst(item.freezeText), topMargin(18));
        box.addView(headline(item.question), topMargin(12));
        box.addView(ProveItArenaUi.honestyChip(a, t("FIRST ATTEMPT ONLY · COMMIT BEFORE REVEAL",
                        "NUR ERSTVERSUCH · FESTLEGEN VOR DER AUFLÖSUNG")),
                topMargin(10));

        for (int i = 0; i < item.options.size(); i++) {
            TransferProtocol.Option option = item.options.get(i);
            boolean chosen = option.id.equals(chosenOptionId);
            box.addView(ProveItArenaUi.optionCard(a, i, option.text, chosen, () -> {
                snapshotDrafts();
                chosenOptionId = option.id;
                transferMessage = "";
                paint();
            }), topMargin(10));
        }

        String[] prompts = german
                ? new String[]{"Das Signal, das du liest", "Der Preis, wenn es scheitert",
                        "Was deine Entscheidung ändern würde", "Die Antwort des Gegners"}
                : new String[]{"The cue you read", "The cost if it fails",
                        "What would change your decision", "The opponent's response"};
        TextView reasoningHead = PremiumUi.kicker(a, t("YOUR REASONING · FOUR CHECKS",
                "DEINE BEGRÜNDUNG · VIER CHECKS"));
        box.addView(reasoningHead, topMargin(22));
        reasoningFields = new EditText[4];
        for (int i = 0; i < 4; i++) {
            reasoningFields[i] = edit(a, prompts[i], reasoning[i], 2);
            reasoningFields[i].setContentDescription(prompts[i]);
            box.addView(ProveItArenaUi.numberedField(a, i + 1, prompts[i], reasoningFields[i]),
                    topMargin(12));
        }
        if (!transferMessage.isEmpty()) {
            box.addView(ProveItArenaUi.honestyChip(a, transferMessage.toUpperCase(
                    java.util.Locale.ROOT)), topMargin(14));
        }
        box.addView(ProveItArenaUi.commitBar(a, t("Commit first attempt", "Erstversuch festlegen"),
                !chosenOptionId.isEmpty(), () -> {
                    snapshotDrafts();
                    if (chosenOptionId.isEmpty()) {
                        transferMessage = t("Choose an option first — commit is final",
                                "Wähle zuerst eine Option — die Festlegung ist endgültig");
                        paint();
                        return;
                    }
                    lastTransferResult = protocol.record(item.id, chosenOptionId,
                            reasoning[0], reasoning[1], reasoning[2], reasoning[3],
                            System.currentTimeMillis());
                    lastTransferItemId = item.id;
                    lastChosenOptionId = chosenOptionId;
                    openItemId = "";
                    chosenOptionId = "";
                    transferMessage = "";
                    animateFeedback = true;
                    for (int i = 0; i < 4; i++) reasoning[i] = "";
                    paint();
                }), topMargin(18));
        box.addView(drawer("transfer-rules",
                t("How transfer is judged", "So wird Transfer beurteilt"),
                prose(t("Same principle, unseen real match. A principle counts as transferred "
                                + "after two first-attempt passes on two different items. "
                                + "Re-attempts are stored nowhere and change nothing. First "
                                + "attempt only: no feedback before you commit, and this item "
                                + "can never be re-attempted for credit.",
                        "Gleiches Prinzip, ungesehenes echtes Spiel. Ein Prinzip gilt als "
                                + "übertragen nach zwei bestandenen Erstversuchen an zwei "
                                + "verschiedenen Items. Neuversuche werden nirgends "
                                + "gespeichert und ändern nichts. Nur Erstversuch: kein "
                                + "Feedback, bevor du dich festlegst, und dieses Item kann "
                                + "nie für Punkte erneut versucht werden."))), topMargin(12));
    }

    private void paintFeedback(LinearLayout box, TransferProtocol protocol) {
        TransferProtocol.Item item = TransferProtocol.byId(lastTransferItemId);
        JSONObject score = lastTransferResult.optJSONObject("score");
        JSONObject status = lastTransferResult.optJSONObject("principleStatus");
        boolean passed = score != null && score.optBoolean("passed");
        boolean cue = score != null && score.optBoolean("cue");
        boolean cost = score != null && score.optBoolean("cost");
        boolean change = score != null && score.optBoolean("change");
        boolean response = score != null && score.optBoolean("response");
        int checks = ProveItArenaUi.reasoningPassed(cue, cost, change, response);

        View seal = ProveItArenaUi.seal(a, passed ? "✓" : checks + "/4",
                passed ? t("Transferred on this item", "An diesem Item übertragen")
                        : t("Not yet — first attempt recorded",
                                "Noch nicht — Erstversuch aufgezeichnet"),
                t("FIRST ATTEMPT · SEALED", "ERSTVERSUCH · VERSIEGELT"), passed);
        box.addView(seal);
        if (animateFeedback) ProveItArenaUi.enter(a, seal, 0);
        if (item != null) {
            box.addView(scenarioCanvas(item), topMargin(14));
            box.addView(PremiumUi.scoreBug(a, item.home.toUpperCase(java.util.Locale.ROOT),
                    item.homeScore + "–" + item.awayScore,
                    item.away.toUpperCase(java.util.Locale.ROOT),
                    item.minute + "' · " + item.matchLabel.toUpperCase(java.util.Locale.ROOT)),
                    topMargin(12));
        }
        // Rubric bars: the four reasoning checks as graphics, words beside them.
        LinearLayout rubric = column(a);
        rubric.addView(PremiumUi.kicker(a, t("REASONING RUBRIC", "BEGRÜNDUNGS-RUBRIK")));
        rubric.addView(ProveItArenaUi.rubricBar(a, t("CUE", "SIGNAL"), cue ? 1 : 0, 1,
                cue ? t("✓ READ", "✓ GELESEN") : t("✕ MISSED", "✕ VERPASST")), topMargin(10));
        rubric.addView(ProveItArenaUi.rubricBar(a, t("COST", "PREIS"), cost ? 1 : 0, 1,
                cost ? t("✓ NAMED", "✓ BENANNT") : t("✕ MISSED", "✕ VERPASST")), topMargin(10));
        rubric.addView(ProveItArenaUi.rubricBar(a, t("CHANGE", "WECHSEL"), change ? 1 : 0, 1,
                change ? t("✓ NAMED", "✓ BENANNT") : t("✕ MISSED", "✕ VERPASST")), topMargin(10));
        rubric.addView(ProveItArenaUi.rubricBar(a, t("RESPONSE", "ANTWORT"),
                response ? 1 : 0, 1,
                response ? t("✓ READ", "✓ GELESEN") : t("✕ MISSED", "✕ VERPASST")),
                topMargin(10));
        box.addView(rubric, topMargin(20));

        if (item != null) {
            for (TransferProtocol.Option option : item.options) {
                box.addView(ProveItArenaUi.verdictCard(a, option.verdict, option.text,
                        option.id.equals(lastChosenOptionId), german), topMargin(10));
            }
            List<View> whyViews = new ArrayList<>();
            for (TransferProtocol.Option option : item.options) {
                whyViews.add(prose(ProveItArenaUi.verdictWord(option.verdict) + " — "
                        + option.why + t(" Cost: ", " Preis: ") + option.cost));
            }
            box.addView(drawer("feedback-why",
                    t("Why each option lands where it does",
                            "Warum jede Option dort landet, wo sie landet"),
                    whyViews.toArray(new View[0])), topMargin(12));
            if (!item.groundTruth.description.isEmpty()) {
                LinearLayout truth = column(a);
                truth.addView(PremiumUi.kicker(a, t("WHAT ACTUALLY HAPPENED", "WAS WIRKLICH GESCHAH")));
                truth.addView(standfirst(item.groundTruth.description), topMargin(8));
                box.addView(truth, topMargin(18));
            }
            box.addView(drawer("feedback-judgment", t("How this was judged", "So wurde das beurteilt"),
                    prose(item.judgment)), topMargin(12));
        }
        if (status != null) {
            int passes = status.optInt("passes");
            boolean transferred = status.optBoolean("transferred");
            LinearLayout standing = column(a);
            standing.addView(PremiumUi.evidenceDots(a, passes,
                    TransferProtocol.PASSES_TO_TRANSFER,
                    ProveItArenaUi.principleLabel(status.optString("principle"), german)
                            .toUpperCase(java.util.Locale.ROOT)
                            + (transferred ? t(" · TRANSFERRED", " · ÜBERTRAGEN")
                                    : t(" · IN PROGRESS", " · LÄUFT"))));
            box.addView(standing, topMargin(18));
        }
        box.addView(ProveItArenaUi.arenaAction(a, t("Back to the arena floor", "Zurück auf den Arenaboden"), () -> {
            snapshotDrafts();
            lastTransferResult = null;
            paint();
        }), topMargin(16));
    }

    // ---- Scoreboard + journey rail ----

    private View paintScoreboard(TransferProtocol protocol, CapstoneProtocol capstones) {
        Set<String> principles = new LinkedHashSet<>();
        for (TransferProtocol.Item item : TransferProtocol.all()) principles.add(item.principle);
        int transferred = protocol.transferredPrinciples().size();
        int submitted = capstones.submittedStages().size();
        JSONObject bank = MisconceptionBank.bank();
        String diagnosed = bank == null ? "—"
                : MisconceptionBank.attemptedCount(bank, kv) + "/"
                        + MisconceptionBank.list(bank).length();
        LinearLayout box = column(a);
        box.addView(PremiumUi.statRow(a, new String[][]{
                {transferred + "/" + principles.size(),
                        t("PRINCIPLES TRANSFERRED", "PRINZIPIEN ÜBERTRAGEN")},
                {submitted + "/" + CapstoneProtocol.definitions().size(),
                        t("CAPSTONES SEALED", "ABSCHLUSSARBEITEN VERSIEGELT")},
                {diagnosed, t("MISCONCEPTIONS DIAGNOSED", "IRRTÜMER DIAGNOSTIERT")}}));
        return box;
    }

    private View paintJourneyRail(CapstoneProtocol capstones, TransferProtocol protocol) {
        List<CapstoneProtocol.Definition> defs = CapstoneProtocol.definitions();
        int transferred = protocol.transferredPrinciples().size();
        String[] labels = new String[defs.size()];
        int[] states = new int[defs.size()];
        int openIndex = -1;
        for (int i = 0; i < defs.size(); i++) {
            CapstoneProtocol.Definition def = defs.get(i);
            labels[i] = def.stageLabel;
            JSONObject track = trackById(def.trackId);
            CapstoneProtocol.Status status = capstones.status(def, transferred,
                    proficientCount(track), lessonCount(track));
            states[i] = status == CapstoneProtocol.Status.SUBMITTED ? 2
                    : status == CapstoneProtocol.Status.READY ? 1 : 0;
            if (def.stageId.equals(openStageId)) openIndex = i;
        }
        LinearLayout box = column(a);
        box.addView(PremiumUi.kicker(a, t("THE CAPSTONE JOURNEY", "DIE ABSCHLUSSARBEITS-REISE")));
        box.addView(ProveItArenaUi.journeyRail(a, labels, states, openIndex, idx -> {
            CapstoneProtocol.Definition def = defs.get(idx);
            JSONObject track = trackById(def.trackId);
            CapstoneProtocol.Status status = capstones.status(def, transferred,
                    proficientCount(track), lessonCount(track));
            if (status == CapstoneProtocol.Status.LOCKED) {
                openDrawers.add("locked-" + def.stageId);
                scrollToCapstoneForm = true;
                paint();
                return;
            }
            snapshotDrafts();
            if (!def.stageId.equals(openStageId)) {
                openStageId = def.stageId;
                componentsDone = new boolean[def.components.length];
                artefactDraft = "";
                capstoneMessage = "";
            }
            scrollToCapstoneForm = true;
            paint();
        }, german), topMargin(10));
        return box;
    }

    // ---- 01 · Transfer principles ----

    private void paintTransferList(TransferProtocol protocol) {
        body.addView(PremiumUi.sectionHead(a, "01", t("Transfer arena", "Transfer-Arena")));
        if (TransferProtocol.state() != TransferProtocol.State.READY) {
            body.addView(ProveItArenaUi.honestyChip(a, t("BANK UNAVAILABLE · NOTHING FAKED",
                    "BANK NICHT VERFÜGBAR · NICHTS VORGETÄUSCHT")));
            return;
        }
        body.addView(drawer("transfer-rules-list",
                t("How transfer is judged", "So wird Transfer beurteilt"),
                prose(t("Same principle, unseen real match. A principle counts as transferred "
                                + "after two first-attempt passes on two different items. "
                                + "Re-attempts are stored nowhere and change nothing.",
                        "Gleiches Prinzip, ungesehenes echtes Spiel. Ein Prinzip gilt als "
                                + "übertragen nach zwei bestandenen Erstversuchen an zwei "
                                + "verschiedenen Items. Neuversuche werden nirgends "
                                + "gespeichert und ändern nichts."))));
        Set<String> principles = new LinkedHashSet<>();
        for (TransferProtocol.Item item : TransferProtocol.all()) principles.add(item.principle);
        for (String principle : principles) {
            TransferProtocol.PrincipleStatus status = protocol.principleStatus(principle);
            TransferProtocol.Item next = protocol.nextItem(principle);
            boolean inArena = next != null && next.id.equals(openItemId);
            LinearLayout card = column(a);
            card.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 14), PremiumUi.dp(a, 16), PremiumUi.dp(a, 14));
            card.setBackground(box(a, status.transferred
                    ? TrequoTheme.SURFACE_RAISED : TrequoTheme.SURFACE_DEEP, 18,
                    status.transferred ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
            LinearLayout head = row(a);
            TextView name = text(a, ProveItArenaUi.principleLabel(principle, german),
                    PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
            name.setTypeface(EditorialUi.display(a));
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView numeral = text(a, status.passes + "/" + TransferProtocol.PASSES_TO_TRANSFER,
                    PremiumUi.NUMERAL_SP,
                    status.transferred ? PremiumUi.GOLD : TrequoTheme.TEXT_SECONDARY, true);
            numeral.setTypeface(EditorialUi.display(a));
            head.addView(numeral);
            card.addView(head);
            String word = status.transferred ? t("TRANSFERRED", "ÜBERTRAGEN")
                    : inArena ? t("IN THE ARENA", "IN DER ARENA")
                    : next == null ? t("BANK EXHAUSTED", "BANK AUSGESCHÖPFT")
                    : t("IN PROGRESS", "LÄUFT");
            card.addView(PremiumUi.evidenceDots(a, status.passes,
                    TransferProtocol.PASSES_TO_TRANSFER, word), topMargin(8));
            card.setContentDescription(ProveItArenaUi.principleLabel(principle, german) + ": "
                    + status.passes + t(" of ", " von ") + TransferProtocol.PASSES_TO_TRANSFER
                    + t(" passes, ", " bestanden, ")
                    + word.toLowerCase(java.util.Locale.ROOT));
            if (next != null && !inArena) {
                final String itemId = next.id;
                card.addView(ProveItArenaUi.arenaAction(a,
                        t("Answer the unseen situation", "Beantworte die ungesehene Situation"),
                        () -> {
                            snapshotDrafts();
                            openItemId = itemId;
                            chosenOptionId = "";
                            lastTransferResult = null;
                            transferMessage = "";
                            paint();
                        }), topMargin(12));
            }
            body.addView(card, topMargin(12));
        }
    }

    private LinearLayout row(Activity activity) {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(android.view.Gravity.CENTER_VERTICAL);
        return l;
    }

    // ---- 02 · Stage capstones ----

    private void paintCapstones(CapstoneProtocol capstones, TransferProtocol protocol) {
        body.addView(PremiumUi.sectionHead(a, "02", t("Stage capstones", "Stufen-Abschlussarbeiten")));
        body.addView(ProveItArenaUi.honestyChip(a, t("JUDGED EVIDENCE · NOT A LICENCE",
                "BEURTEILTE EVIDENZ · KEINE LIZENZ")));
        body.addView(drawer("licence-label", t("Preparation, not a licence — in full",
                        "Vorbereitung, keine Lizenz — in voller Länge"),
                prose(CapstoneProtocol.licenceLabel(german))), topMargin(12));
        int transferred = protocol.transferredPrinciples().size();
        List<CapstoneProtocol.Definition> defs = CapstoneProtocol.definitions();
        for (int i = 0; i < defs.size(); i++) {
            CapstoneProtocol.Definition def = defs.get(i);
            JSONObject track = trackById(def.trackId);
            int total = lessonCount(track);
            int proficient = proficientCount(track);
            CapstoneProtocol.Status status = capstones.status(def, transferred, proficient, total);
            int state = status == CapstoneProtocol.Status.SUBMITTED ? 2
                    : status == CapstoneProtocol.Status.READY ? 1 : 0;

            LinearLayout card = column(a);
            card.setPadding(PremiumUi.dp(a, 16), PremiumUi.dp(a, 16), PremiumUi.dp(a, 16), PremiumUi.dp(a, 16));
            card.setBackground(box(a, TrequoTheme.SURFACE_DEEP, 18,
                    state >= 1 ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
            LinearLayout head = row(a);
            TextView numeral = text(a, state >= 2 ? "✓" : String.valueOf(i + 1),
                    44f, state == 0 ? TrequoTheme.TEXT_MUTED : PremiumUi.GOLD, true);
            numeral.setTypeface(EditorialUi.display(a));
            head.addView(numeral);
            LinearLayout titles = column(a);
            TextView stageName = text(a, def.stageLabel, PremiumUi.TITLE_SP,
                    TrequoTheme.TEXT, true);
            stageName.setTypeface(EditorialUi.display(a));
            titles.addView(stageName);
            titles.addView(PremiumUi.kicker(a, ProveItArenaUi.stageStateWord(state, german)));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
            tp.leftMargin = PremiumUi.dp(a, 14);
            head.addView(titles, tp);
            card.addView(head);
            card.setContentDescription(def.stageLabel
                    + t(" capstone, ", " Abschlussarbeit, ")
                    + ProveItArenaUi.stageStateWord(state, german)
                            .toLowerCase(java.util.Locale.ROOT));

            // Gate bars: both unlock gates as graphics with x/y numerals.
            card.addView(ProveItArenaUi.rubricBar(a,
                    t("PRINCIPLES TRANSFERRED", "PRINZIPIEN ÜBERTRAGEN"),
                    Math.min(transferred, def.minTransferredPrinciples),
                    def.minTransferredPrinciples,
                    transferred >= def.minTransferredPrinciples
                            ? t("✓ GATE OPEN", "✓ TOR OFFEN") : t("GATE SHUT", "TOR ZU")),
                    topMargin(16));
            int required = CapstoneProtocol.requiredProficient(total);
            card.addView(ProveItArenaUi.rubricBar(a,
                    t("LESSONS PROFICIENT", "LEKTIONEN SICHER"),
                    Math.min(proficient, Math.max(required, 1)), Math.max(required, 1),
                    proficient >= required ? t("✓ GATE OPEN", "✓ TOR OFFEN")
                            : t("GATE SHUT", "TOR ZU")), topMargin(12));

            if (track != null && !track.optString("capstone", "").isEmpty()) {
                card.addView(drawer("brief-" + def.stageId, t("The brief", "Die Aufgabe"),
                        prose(track.optString("capstone"))), topMargin(14));
            }
            if (status == CapstoneProtocol.Status.LOCKED) {
                List<View> reasons = new ArrayList<>();
                for (String reason : CapstoneProtocol.lockReasons(
                        def, transferred, proficient, total, german)) {
                    reasons.add(prose(reason));
                }
                card.addView(drawer("locked-" + def.stageId, t("What unlocks this stage",
                        "Was diese Stufe freischaltet"),
                        reasons.toArray(new View[0])), topMargin(12));
            } else if (status == CapstoneProtocol.Status.SUBMITTED) {
                JSONObject submission = capstones.submission(def.stageId);
                int submissions = submission.optInt("submissions", 1);
                card.addView(ProveItArenaUi.seal(a, "✓",
                        t("Evidence sealed", "Evidenz versiegelt"),
                        submissions + (german
                                ? (submissions == 1 ? " EINREICHUNG" : " EINREICHUNGEN")
                                        + " · ERNEUT EINREICHEN ZUM STÄRKEN"
                                : (submissions == 1 ? " SUBMISSION" : " SUBMISSIONS")
                                        + " · RESUBMIT TO STRENGTHEN"), true), topMargin(14));
            }
            if (!def.stageId.equals(openStageId)) {
                if (status != CapstoneProtocol.Status.LOCKED) {
                    card.addView(ProveItArenaUi.arenaAction(a,
                            status == CapstoneProtocol.Status.SUBMITTED
                                    ? t("Resubmit a stronger artefact",
                                            "Reiche ein stärkeres Artefakt erneut ein")
                                    : t("Open the capstone", "Öffne die Abschlussarbeit"),
                            () -> {
                                snapshotDrafts();
                                openStageId = def.stageId;
                                componentsDone = new boolean[def.components.length];
                                artefactDraft = "";
                                capstoneMessage = "";
                                paint();
                            }), topMargin(14));
                }
            } else {
                paintCapstoneForm(card, capstones, def, track);
            }
            body.addView(card, topMargin(14));
        }
        if (!capstoneMessage.isEmpty()) {
            // The outcome stays visible: its drawer starts open.
            openDrawers.add("capstone-message");
            body.addView(drawer("capstone-message", t("Submission result", "Einreichungsergebnis"),
                    prose(capstoneMessage)), topMargin(14));
        }
    }

    private void paintCapstoneForm(LinearLayout card, CapstoneProtocol capstones,
                                   CapstoneProtocol.Definition def, JSONObject track) {
        LinearLayout form = column(a);
        capstoneFormAnchor = form;
        if (track != null) {
            JSONArray criteria = track.optJSONArray("masteryCriteria");
            if (criteria != null && criteria.length() > 0) {
                List<View> rows = new ArrayList<>();
                for (int i = 0; i < criteria.length(); i++) {
                    rows.add(prose("• " + criteria.optString(i)));
                }
                form.addView(drawer("criteria-" + def.stageId,
                        t("How mastery is judged — the track's own criteria",
                                "So wird Mastery beurteilt — die eigenen Kriterien des Tracks"),
                        rows.toArray(new View[0])), topMargin(14));
            }
        }
        form.addView(ProveItArenaUi.honestyChip(a, t("COMPLETENESS CHECK · NOT QUALITY",
                "VOLLSTÄNDIGKEITSPRÜFUNG · NICHT QUALITÄT")),
                topMargin(14));
        form.addView(drawer("completeness-" + def.stageId,
                t("What submission checks", "Was die Einreichung prüft"),
                prose(CapstoneProtocol.completenessLabel(german))), topMargin(10));
        if (componentsDone.length != def.components.length) {
            componentsDone = new boolean[def.components.length];
        }
        int doneCount = 0;
        for (boolean done : componentsDone) if (done) doneCount++;
        form.addView(ProveItArenaUi.rubricBar(a, t("COMPONENTS", "BAUSTEINE"), doneCount,
                def.components.length,
                doneCount == def.components.length ? t("✓ ALL DONE", "✓ ALLES ERLEDIGT")
                        : t("IN PROGRESS", "LÄUFT")),
                topMargin(16));
        for (int i = 0; i < def.components.length; i++) {
            final int idx = i;
            form.addView(ProveItArenaUi.checkTile(a, def.components[i], componentsDone[i],
                    () -> {
                        snapshotDrafts();
                        componentsDone[idx] = !componentsDone[idx];
                        paint();
                    }), topMargin(10));
        }
        artefactField = edit(a, t("Your capstone artefact: the analysis, plan and audit in "
                        + "your own words (at least ",
                        "Dein Abschlussarbeits-Artefakt: Analyse, Plan und Prüfung in deinen "
                                + "eigenen Worten (mindestens ")
                + CapstoneProtocol.MIN_ARTEFACT_CHARS
                + t(" characters)", " Zeichen)"), artefactDraft, 6);
        artefactField.setContentDescription(t("Capstone artefact, at least ",
                        "Abschlussarbeits-Artefakt, mindestens ")
                + CapstoneProtocol.MIN_ARTEFACT_CHARS + t(" characters", " Zeichen"));
        form.addView(PremiumUi.kicker(a, t("THE ARTEFACT · YOUR OWN WORDS",
                "DAS ARTEFAKT · DEINE EIGENEN WORTE")), topMargin(18));
        form.addView(artefactField, topMargin(8));
        // Live length bar: updates without a repaint, so typing never loses focus.
        LinearLayout lengthBox = column(a);
        final int[] chars = {artefactDraft.trim().length()};
        Runnable paintLength = () -> {
            lengthBox.removeAllViews();
            lengthBox.addView(ProveItArenaUi.rubricBar(a,
                    t("ARTEFACT LENGTH", "ARTEFAKT-LÄNGE"),
                    Math.min(chars[0], CapstoneProtocol.MIN_ARTEFACT_CHARS),
                    CapstoneProtocol.MIN_ARTEFACT_CHARS,
                    chars[0] >= CapstoneProtocol.MIN_ARTEFACT_CHARS
                            ? t("✓ LONG ENOUGH", "✓ LANG GENUG")
                            : chars[0] + t(" CHARS", " ZEICHEN")));
        };
        paintLength.run();
        artefactField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                chars[0] = s.toString().trim().length();
                paintLength.run();
            }
        });
        form.addView(lengthBox, topMargin(10));
        boolean ready = doneCount == def.components.length
                && artefactDraft.trim().length() >= CapstoneProtocol.MIN_ARTEFACT_CHARS;
        form.addView(ProveItArenaUi.commitBar(a, t("Submit capstone evidence",
                "Abschlussarbeits-Evidenz einreichen"), ready, () -> {
            snapshotDrafts();
            JSONObject record = capstones.submit(def.stageId, componentsDone, artefactDraft,
                    System.currentTimeMillis());
            capstoneMessage = record == null
                    ? t("Not submitted: every component must be ticked and the artefact must "
                                    + "be at least ",
                            "Nicht eingereicht: Jeder Baustein muss abgehakt sein und das "
                                    + "Artefakt muss mindestens ")
                            + CapstoneProtocol.MIN_ARTEFACT_CHARS
                            + t(" characters.", " Zeichen lang sein.")
                    : def.stageLabel + t(" capstone submitted as judged evidence. "
                                    + "Preparation, not a licence - see the label above.",
                            " Abschlussarbeit als beurteilte Evidenz eingereicht. "
                                    + "Vorbereitung, keine Lizenz — siehe Hinweis oben.");
            if (record != null) openStageId = "";
            paint();
        }), topMargin(16));
        card.addView(form);
    }

    private JSONObject trackById(String trackId) {
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject track = tracks.optJSONObject(i);
            if (track != null && trackId.equals(track.optString("id"))) return track;
        }
        return null;
    }

    private int lessonCount(JSONObject track) {
        JSONArray lessons = track == null ? null : track.optJSONArray("lessons");
        return lessons == null ? 0 : lessons.length();
    }

    private int proficientCount(JSONObject track) {
        JSONArray lessons = track == null ? null : track.optJSONArray("lessons");
        if (lessons == null) return 0;
        int count = 0;
        for (int i = 0; i < lessons.length(); i++) {
            JSONObject lesson = lessons.optJSONObject(i);
            if (lesson != null && kv.getInt("mastery." + lesson.optString("id"), 0) >= 2) count++;
        }
        return count;
    }

    // ---- 03 · Misconception diagnostics ----

    private void paintMisconceptions() {
        body.addView(PremiumUi.sectionHead(a, "03", t("Misconceptions", "Irrtümer")));
        JSONObject bank = MisconceptionBank.bank();
        if (bank == null) {
            body.addView(ProveItArenaUi.seal(a, "—", t("Diagnostic closed", "Diagnose geschlossen"),
                    t("BANK UNAVAILABLE · NOTHING FAKED", "BANK NICHT VERFÜGBAR · NICHTS VORGETÄUSCHT"),
                    false));
            return;
        }
        int total = MisconceptionBank.list(bank).length();
        int done = MisconceptionBank.attemptedCount(bank, kv);
        LinearLayout progress = column(a);
        progress.addView(PremiumUi.statRow(a, new String[][]{
                {done + "/" + total, t("DIAGNOSED", "DIAGNOSTIERT")},
                {String.valueOf(Math.max(0, total - done)), t("STILL TO FACE", "NOCH OFFEN")}}));
        progress.addView(ProveItArenaUi.rubricBar(a, t("DIAGNOSTIC PROGRESS", "DIAGNOSE-FORTSCHRITT"),
                done, total,
                done >= total && total > 0 ? t("✓ COMPLETE", "✓ VOLLSTÄNDIG")
                        : t("IN PROGRESS", "LÄUFT")));
        body.addView(progress);
        body.addView(ProveItArenaUi.honestyChip(a,
                t("YOU MARK IT · NO MODEL GRADE", "DU MARKIERST · KEINE MODELLNOTE")),
                topMargin(12));
        body.addView(drawer("misconception-rules",
                t("How the diagnostic works", "So funktioniert die Diagnose"),
                prose(t("Commit your answer before the reveal — the diagnostic only works if "
                                + "the first answer is honest. The app does not grade your text; "
                                + "you mark whether you held the misconception. Held ones route to "
                                + "their retrieval set and transfer principle above.",
                        "Lege deine Antwort fest, bevor du die Auflösung siehst — die Diagnose "
                                + "funktioniert nur, wenn die erste Antwort ehrlich ist. Die App "
                                + "bewertet deinen Text nicht; du markierst, ob du den Irrtum "
                                + "geteilt hast. Geteilte Irrtümer führen oben zu ihrem Abrufset "
                                + "und Transferprinzip."))), topMargin(12));

        JSONObject entry = MisconceptionBank.nextUnattempted(bank, kv);
        if (entry == null) {
            body.addView(ProveItArenaUi.seal(a, "✓",
                    t("Every misconception faced", "Jeder Irrtum gestellt"),
                    t("HELD ONES ROUTE TO RETRIEVAL + TRANSFER",
                            "GETEILTE FÜHREN ZU ABRUF + TRANSFER"), true), topMargin(16));
            return;
        }
        body.addView(headline(field(entry, "diagnosticItem")), topMargin(20));
        misconceptionField = edit(a, t("Your answer, before you look",
                "Deine Antwort, bevor du nachsiehst"), misconceptionAnswer, 3);
        misconceptionField.setContentDescription(misconceptionField.getContext().getString(R.string.cd_your_answer_before_look));
        body.addView(PremiumUi.kicker(a, t("COMMIT BEFORE REVEAL", "FESTLEGEN VOR DER AUFLÖSUNG")),
                topMargin(16));
        body.addView(misconceptionField, topMargin(8));
        if (!misconceptionRevealed) {
            body.addView(ProveItArenaUi.commitBar(a,
                    t("Commit answer and reveal", "Antwort festlegen und auflösen"), true, () -> {
                snapshotDrafts();
                if (misconceptionAnswer.trim().length() < MisconceptionBank.MIN_ANSWER_CHARS) {
                    misconceptionMessage = t("Write a real answer first (at least "
                                    + MisconceptionBank.MIN_ANSWER_CHARS + " characters) - "
                                    + "a diagnostic you peek at diagnoses nothing.",
                            "Schreib zuerst eine echte Antwort (mindestens "
                                    + MisconceptionBank.MIN_ANSWER_CHARS + " Zeichen) — "
                                    + "eine Diagnose, bei der du spickst, diagnostiziert nichts.");
                } else {
                    misconceptionMessage = "";
                    misconceptionRevealed = true;
                }
                paint();
            }), topMargin(14));
        } else {
            LinearLayout reveal = column(a);
            reveal.addView(PremiumUi.kicker(a, t("THE MISCONCEPTION", "DER IRRTUM")));
            reveal.addView(headline(field(entry, "misconception")), topMargin(8));
            reveal.addView(ProveItArenaUi.verdictCard(a,
                    t("THE TEMPTING WRONG ANSWER", "DIE VERFÜHRERISCHE FALSCHE ANTWORT"),
                    field(entry, "diagnosticWrongAnswer"), false, german), topMargin(14));
            reveal.addView(drawer("misconception-account",
                    t("The correct account", "Die richtige Erklärung"),
                    prose(field(entry, "correctAccount"))), topMargin(12));
            String counterexample = field(entry, "counterexample");
            if (!counterexample.isEmpty()) {
                reveal.addView(ProveItArenaUi.honestyChip(a,
                        ProveItArenaUi.counterexampleChip(
                                entry.optString("counterexampleStatus", ""),
                                MisconceptionBank.counterexampleVerified(entry), german)),
                        topMargin(14));
                reveal.addView(drawer("misconception-counterexample",
                        t("Counterexample", "Gegenbeispiel"),
                        prose(counterexample)), topMargin(10));
                // C-13: counterexampleNextStep (32/32 authored, EN+DE) is consumed.
                String nextStep = field(entry, "counterexampleNextStep");
                if (!nextStep.isEmpty()) {
                    reveal.addView(drawer("misconception-next-step",
                            t("Next step", "Nächster Schritt"),
                            prose(nextStep)), topMargin(10));
                }
            }
            JSONObject routing = MisconceptionBank.routing(bank, entry.optString("id"), german);
            JSONArray retrieval = routing.optJSONArray("retrievalSet");
            if (retrieval != null && retrieval.length() > 0) {
                reveal.addView(PremiumUi.kicker(a, t("WORK ON", "DARAN ARBEITEN")), topMargin(18));
                for (int i = 0; i < retrieval.length(); i++) {
                    reveal.addView(ProveItArenaUi.honestyChip(a,
                            retrieval.optString(i).toUpperCase(java.util.Locale.ROOT)),
                            topMargin(8));
                }
            }
            reveal.addView(drawer("misconception-transfer", t("Transfer it", "Übertrage es"),
                    prose(routing.optString("transferItem") + t(" (principle: ", " (Prinzip: ")
                            + routing.optString("principle") + ")")), topMargin(14));
            final String entryId = entry.optString("id");
            reveal.addView(PremiumUi.kicker(a, t("MARK IT HONESTLY", "MARKIERE EHRLICH")),
                    topMargin(20));
            reveal.addView(ProveItArenaUi.optionCard(a, 0,
                    t("That was my answer too — I held it",
                            "Das war auch meine Antwort — ich habe ihn geteilt"), false,
                    () -> recordMisconception(bank, entryId, true)), topMargin(10));
            reveal.addView(ProveItArenaUi.optionCard(a, 1,
                    t("My answer already avoided it", "Meine Antwort hat ihn schon vermieden"),
                    false,
                    () -> recordMisconception(bank, entryId, false)), topMargin(10));
            body.addView(reveal, topMargin(16));
            ProveItArenaUi.enter(a, reveal, 0);
        }
        if (!misconceptionMessage.isEmpty()) {
            // The outcome stays visible: its drawer starts open.
            openDrawers.add("misconception-message");
            body.addView(drawer("misconception-message", t("Result", "Ergebnis"),
                    prose(misconceptionMessage)), topMargin(14));
        }
    }

    private void recordMisconception(JSONObject bank, String entryId, boolean held) {
        snapshotDrafts();
        JSONObject record = MisconceptionBank.record(bank, kv, entryId, misconceptionAnswer,
                held, System.currentTimeMillis());
        misconceptionMessage = record == null
                ? t("Not recorded: the committed answer was too short.",
                        "Nicht aufgezeichnet: Die festgelegte Antwort war zu kurz.")
                : held ? t("Recorded as held. Its retrieval set and transfer principle are above - "
                                + "that is the work, not a verdict on you.",
                        "Als geteilt aufgezeichnet. Sein Abrufset und Transferprinzip stehen "
                                + "oben — das ist die Arbeit, kein Urteil über dich.")
                        : t("Recorded. Avoiding it in a diagnostic is a start; the transfer check "
                                        + "is where it has to survive an unseen match.",
                                "Aufgezeichnet. Ihn in einer Diagnose zu vermeiden ist ein Anfang; "
                                        + "im Transfer-Check muss er ein ungesehenes Spiel überstehen.");
        misconceptionAnswer = "";
        misconceptionRevealed = false;
        openDrawers.add("misconception-message");
        paint();
    }

    /** Keep typed drafts across repaints (option taps, checklist toggles, drawers). */
    private void snapshotDrafts() {
        if (reasoningFields != null) {
            for (int i = 0; i < reasoningFields.length && i < reasoning.length; i++) {
                if (reasoningFields[i] != null) {
                    reasoning[i] = reasoningFields[i].getText().toString();
                }
            }
        }
        if (artefactField != null) artefactDraft = artefactField.getText().toString();
        if (misconceptionField != null) {
            misconceptionAnswer = misconceptionField.getText().toString();
        }
    }
}
