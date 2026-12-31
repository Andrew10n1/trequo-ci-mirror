package com.pitchcraft.coach;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import static com.pitchcraft.coach.ReviewUi.*;

/**
 * Lane E (UI/UX transformation, 3 Dec 2026): Coach K rebuilt as an editorial column.
 *
 * What changed from ProfileHub.renderCoach (which this screen replaces — see CONTRACT.md):
 * - No chatbot screen, no chat bubbles, no chat chrome. Coach K is the editor: the challenge reads
 *   like a passage in a coaching magazine — a cover photograph, a kicker, a big serif headline, the
 *   moment as a figure, then the column itself in large serif type.
 * - The cover photograph is photo_track_t5.webp — a real photo of a coach at the tactics board,
 *   already in the APK (Learn track 5's hero, reused here as the Coach K cover). It belongs to
 *   this screen only, and Coach K has no face in this app: no portrait, no avatar,
 *   no generated image anywhere. (Photo record: MANIFEST.md. Assembly correction, 3 Dec 2026:
 *   hero_coach.webp is an empty arena, not a coach talking — verified by viewing the APK file.)
 * - The moment comes first as a figure: for a decision, the pitch diagram drawn by the chalkboard
 *   instrument (magnetic discs, chalk arrows, the decision marked in gold chalk), with a caption.
 *   The challenge is written against that figure, never against nothing.
 * - Dead out of the box stays honest: with no endpoint configured there is no fake reply — the
 *   deterministic reading from stored evidence is shown instead, labelled as computed by Trequo's
 *   own rules, and the connect panel says plainly what is missing.
 * - Since 12 Dec 2026 the reply rides the Socratic thread: CoachAsk.askThread sends the real
 *   (normalised) mode the kicker labels plus capped thread history; attempt/revision/memory
 *   persist per context via CoachKThreadStore. Late replies are still dropped and a failure
 *   never wipes a good earlier reply.
 * - The endpoint and sharing keys are unchanged ("coach.endpoint", "coach.share.v3", "coach.last"),
 *   so existing settings carry over. The token stays where ProfileHub keeps it; this screen edits
 *   it only when the host passes a TokenStore (MainActivity's secrets), otherwise it links to Profile.
 *
 * T4 (dark-purple redesign, 4 Dec 2026; re-tokened to dark violet paper, 15 Dec 2026): Coach K
 * as an FM "backroom staff / assistant manager"
 * column — never a chatbot. The chrome is violet-on-paper editorial: serif column headline, violet kicker
 * (gold is {@link TrequoTheme#accent()}; the default accent is violet #B896FF on paper #201438),
 * hairline paper rules (the {@link TrequoTheme#BORDER} token), the cover scrim tinted from the background
 * token. The cover photograph (photo_track_t5.webp, a real photo already in the APK) is untouched;
 * Coach K still has no face. The "You Decide" column lives in DecisionTrainerScreen and is kept
 * there. Evidence safeguards, endpoint/sharing keys and the deterministic reading are untouched.
 */
final class CoachKScreen {
    /** Host-supplied access to the stored Coach K token. Null means the token is managed in Profile. */
    interface TokenStore {
        String get() throws Exception;

        void put(String value) throws Exception;
    }

    // Premium restraint (26 Dec 2026): below the hero, labels are quiet
    // sentence case in muted lavender; gold (COACH accent) is the one
    // accent. PremiumUi.GOLD is violet #B896FF despite the name.
    static int labelInk() { return PremiumUi.LABEL_MUTED_LAVENDER; }
    /** One rule ink (coachk27): every hairline in the
     *  family -- hero frame/rows, entrance, rooms, viva --
     *  is the world hairline, never solid label lavender
     *  competing with the labels it hangs over. */
    static int ruleInk() { return TrequoWorld.COACH.hairline(); }
    static final int HAIRLINE_DP =
            CoachKExhibitGeometry.HAIRLINE_DP;
    static final int BAR_DP = CoachKExhibitGeometry.BAR_DP;
    static int accentInk() { return TrequoWorld.COACH.accent; }

    /** Stepped family size at this room (coachk21). */
    static int stepped(Activity a, int baseSp) {
        return CoachKExhibitGeometry.steppedSp(baseSp,
                HeroState.windowWidthDp(a),
                a.getResources().getConfiguration().fontScale);
    }

    private final Activity a;
    private final LinearLayout body;
    private final KeyValueStore kv;
    private final CoachAsk coach;
    private final Runnable onBack;
    private final CoachKContext context;
    private final CoachIntelligenceEvidence.Snapshot snapshot;
    private final TokenStore tokens;
    private final Runnable onTestMe;
    private final CoachKThreadStore threadStore;
    private final CoachKThreadStore.Thread thread;
    /** Mode-true: this normalised value is both the label shown and the mode sent via askThread. */
    private final String mode;

    private String coachReply = "";
    private String contextKey = "";
    // Route audit (b) slices 3+7: one ask at a time, process-wide, so a
    // double-tap cannot append the question twice or race two replies —
    // and leave-and-return mid-ask (this screen is rebuilt per render)
    // cannot start a second ask either. Released on reply, problem and
    // synchronous failure, as before.
    private static final SubmitGuard.Gate askGate = new SubmitGuard.Gate();

    private CoachKScreen(Activity a, LinearLayout body, KeyValueStore kv, CoachAsk coach, Runnable onBack,
                         CoachKContext context, CoachIntelligenceEvidence.Snapshot snapshot, TokenStore tokens,
                         Runnable onTestMe) {
        this.a = a;
        this.body = body;
        this.kv = kv;
        this.coach = coach;
        this.onBack = onBack;
        this.context = context == null ? CoachKContext.free() : context;
        this.snapshot = snapshot;
        this.tokens = tokens;
        this.onTestMe = onTestMe;
        this.contextKey = this.context.kind + "|" + this.context.title;
        this.mode = CoachKThreadStore.normalizeMode(this.context.mode);
        this.threadStore = new CoachKThreadStore(kv);
        this.thread = threadStore.load(contextKey);
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, CoachAsk coach, Runnable onBack,
                       CoachKContext context) {
        render(a, body, kv, coach, onBack, context, null, null, null);
    }

    /** With the "Test me on it" deep link (decision trainer) supplied by the host. */
    static void render(Activity a, LinearLayout body, KeyValueStore kv, CoachAsk coach, Runnable onBack,
                       CoachKContext context, Runnable onTestMe) {
        render(a, body, kv, coach, onBack, context, null, null, onTestMe);
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, CoachAsk coach, Runnable onBack,
                       CoachKContext context, CoachIntelligenceEvidence.Snapshot snapshot, TokenStore tokens) {
        render(a, body, kv, coach, onBack, context, snapshot, tokens, null);
    }

    static void render(Activity a, LinearLayout body, KeyValueStore kv, CoachAsk coach, Runnable onBack,
                       CoachKContext context, CoachIntelligenceEvidence.Snapshot snapshot, TokenStore tokens,
                       Runnable onTestMe) {
        body.removeAllViews();
        new CoachKScreen(a, body, kv, coach, onBack, context, snapshot, tokens, onTestMe).paint();
    }

    /** Current setup diagnosis; token presence only, never the value. */
    private CoachApi.Setup setupState() {
        String token = "";
        if (tokens != null) {
            try { token = tokens.get(); } catch (Exception ignored) { token = ""; }
        }
        return CoachApi.setupState(kv == null ? "" : kv.get("coach.endpoint", ""), token, "");
    }

    private boolean configured() {
        return CoachApi.isReady(setupState());
    }

    private int setupMessageRes(CoachApi.Setup setup) {
        switch (setup) {
            case MISSING_ENDPOINT: return R.string.coachk_setup_missing_endpoint;
            case INVALID_ENDPOINT: return R.string.coachk_setup_invalid_endpoint;
            case MISSING_TOKEN: return R.string.coachk_setup_missing_token;
            case READY_WITH_TOKEN: return R.string.coachk_setup_ready_token;
            case READY_INSTALL_TOKEN:
            default: return R.string.coachk_setup_ready_install;
        }
    }

    private void paint() {
        body.removeAllViews();
        MockCoach.add(a, body, kv, this::scrollToAsk, () -> {
            if (a instanceof MainActivity) ((MainActivity) a).showPage("decision");
        }, configured());
        // Coachk9 whole-family (open gallery): nothing in this
        // family is folded or hidden any more. The five numbered
        // rooms stand open under the hero in one scroll -- serif
        // room heads, no fold headers to tap, no content behind
        // a disclosure. State is said in words first (ready or
        // not set up, where to go next), EN+DE, gold stays on
        // the one primary row of each room, never on the plaque.
        // A repaint (remember / edit / delete / save settings)
        // returns scroll + TalkBack focus to its room below.
        final boolean german = AppLanguage.german(a);
        // Coachk14 whole-family (entrance plaque, one number,
        // one gold): state and gallery plan were two plaque
        // slabs with two hairlines before room 01; every
        // threshold said its number three times (44sp numeral,
        // room-of label, numbered title); every programme
        // repeated its wall prefix; exhibits ran
        // together on the wall with no hang line; room 01
        // carried two gold rows; the absent evidence board
        // was the family's one headless exhibit. Now one
        // entrance plaque holds state + plan, the numeral is
        // the threshold's one number over a stripped huge
        // serif title, programmes read as wall text, every
        // exhibit hangs under its own hairline, gold is once
        // per room, and the board keeps its head loaded or not.
        // Coachk15 whole-family (three voices, hung entries):
        // the threshold (38) and exhibit caption (22) had a
        // third rival voice -- thread stage heads at 22 serif
        // under their own hairlines, guided steps at a stray
        // 17, the figure exhibit headless in decision context
        // and double-headed elsewhere, thread messages and
        // disclosure entries running together unhung, and
        // fields/rows at three touch floors (48/56/TOUCH_MIN).
        // Now one stage voice (17) under the exhibit voice,
        // the figure hangs as an exhibit in every context,
        // every entry hangs under its hairline or its spaced
        // label, and every field/row stands at one 56 floor.
        // Coachk16 whole-family (one reading voice, one
        // measure, every stop named): below the thresholds the
        // wall still spoke in stray sizes (empty column and
        // suggestion at BODY+1, memory quote at BODY+3, reply
        // at BODY+4), the reply carried a second accent rule
        // over room 01's gold row, a ready status stood in
        // warning ink, privacy/connect wall text was dimmed
        // to small-print muted, plaque rows showed no focus
        // ground, and the challenge row plus most wall stops
        // were untagged. Now one passage voice for reply and
        // remembered words, wall text at one size/ink, gold
        // only on each room's commit row, warning only for a
        // problem, focus visible on every row, and every
        // stop in the gallery named for TalkBack/render proof.
        // Coachk17 whole-family (no small print, focus lands
        // where the eye lands): 22 caption-tier stops still
        // carried consequential words in dimmed small print
        // -- ask status, empty/unavailable reply, unreadable
        // thread, sharing state, setup steps, token error,
        // never-sent boundary, AI label, next step -- while
        // index/foot jumps scrolled the eye to a room and
        // left keyboard/TalkBack focus behind on the row,
        // and a five-room jump smooth-sailed the whole
        // gallery. Now the caption tier is gone from the
        // family: consequential words stand at wall size in
        // secondary ink (warning/error ink only for a
        // problem), a true count caption speaks in the label
        // voice, every jump lands focus on its wall, and a
        // long jump cuts instead of sailing.
        // Coachk18 whole-family (one breathing rhythm):
        // voices and measure were unified, but the air was
        // still ad-hoc literals -- exhibit hang 18/10, stage
        // 22/6, reply rule 4/10, label gaps 2, guided items
        // 6, passage leading 1.45 against quote 1.35 against
        // wall text at font default -- so rooms crowded and
        // loosened at random down one scroll. Now one rhythm
        // scale by rank (room 36 > exhibit 28 > stage 24 >
        // entry 16 > row 12 > item 8 > label 4) and two
        // leadings (reading 1.45, wall 1.35) govern every
        // room, exhibit, stage, entry and paragraph.
        // Coachk19 whole-family (first wall, state plaque,
        // reveal poses): the entrance was a 27-33 word state
        // paragraph over five full-title index rows -- over
        // the 25-word fold budget before room 01 -- offline
        // and error words stood as loose paragraphs, and no
        // surface moved. Now the entrance is one exhibit
        // threshold (short serif state line, one-word index,
        // <=25 words whole, EN+DE), live/offline/error all
        // hang as labelled plaques with no gold, and every
        // wall plus the reply/error plaques settle in with
        // one reveal pose that always rests at alpha 1.
        // Coachk20 whole-family (decision is the exhibit):
        // hero chrome cut to a caption (numeral counter,
        // blank reserved verdict), programmes <=8 words,
        // foot rows one word, gold once per room (thread
        // file row demoted -- challenge row is room 01's
        // gold), viva entrance short honest plaque with
        // full disclosure kept in its evidence room.
        // Coachk23 whole-family (every state speaks):
        // the chosen hero answer was a gold bar only, the
        // counter a button to nowhere at one/no situation,
        // the empty programme said Ask over a set-up
        // scroll, viva called an invalid endpoint set up,
        // its asking row stayed live-looking over a dead
        // tap, a late examiner reply could land on the
        // next turn, the viva draft was hint-labelled
        // only, and sharing had no checked state. Now
        // chosen/asking/sharing/endpoint states speak in
        // words and semantics, gold once unchanged.
        // Coachk24 whole-family (every landing lands, no
        // word is lost): the plan jump measured from the
        // wrong wall and landed short of the gallery plan,
        // the hero counter swap dropped TalkBack focus,
        // the invisible defend row still acted, and every
        // typed word that was not yet saved -- question,
        // attempt, revision, memory edit, viva defence --
        // died on the next repaint. Now jumps measure the
        // whole wall, swaps land focus and speak, unseen
        // rows are inert, drafts hang on the wall until
        // saved or filed, and abandoning a viva asks first.
        // Coachk22 whole-family (every word whole, state
        // honest): DE answers (99 chars) ellipsised at two
        // lines, verdicts (185+) at three, theme and index
        // single-line cut, question clipped at a fixed
        // autosize floor, viva candidate titles capped,
        // voice status in caption small print, cited words
        // and passage unstepped, deterministic viva
        // questions labelled offline even when set up, and
        // the hero ask row said Ask over a set-up scroll.
        // Now every word hangs whole with the frame sized
        // from the longest copy, and every state label
        // says only what is true.
        paintEntrance(german);
        // Coachk10 whole-family (gallery plan, one wall per
        // room): the open gallery was a long undifferentiated
        // scroll -- nine identical plaque slabs, a hairline and
        // 20dp of padding repeated at every sub-block, and no
        // way to jump to a room. Now a numbered gallery index
        // under the state plaque jumps to each room, and each
        // room is ONE wall: one hairline, one serif head with
        // its place in the gallery, then its blocks flowing on
        // that wall with no repeated plaque grammar.
        // Coachk11 whole-family (threshold + foot loop): the
        // plan jumped down into a room and then stranded the
        // viewer there -- no next room, no way back to the
        // plan, and the room head (26) was smaller than the
        // sub-heads inside it (28-36), so no room had a
        // threshold. Now every wall opens on a threshold
        // (large muted numeral, room title as the room's one
        // headline) and closes on a foot: end-of-room in
        // words, next room, back to the gallery plan. The
        // gallery is a loop with no dead end, nothing folded.
        // Coachk13 whole-family (caption, not repetition): rooms
        // 03/04 repeated their room title as the interior head,
        // four micro-labels repeated the programme, the privacy
        // disclosure was one text wall, and the session-builder
        // row stood stranded between rooms 04 and 05. Now every
        // exhibit caption says something its room title does not,
        // disclosure is three labelled plaque entries (always /
        // only with sharing / never) under its head, and the
        // session row hangs inside room 05's wall.
        // Coachk12 whole-family (room programme, one headline):
        // coachk11 raised the room title to 32, but the walls
        // still shouted over it -- challenge head 36, viva head
        // 34, six more heads at 28, rooms 03/04 repeating their
        // own title as a second headline -- and no threshold
        // said what hangs on the wall. Now every threshold
        // carries the room programme in words (what is on this
        // wall, EN+DE) under the title, and every interior head
        // in the family is one exhibit caption through a single
        // helper at one size, below the room's one headline.
        askSection = openRoom(1, german, () -> {
            paintFigure();
            paintGuidedMoment();
            paintColumn();
            paintThread();
        });
        openRoom(2, german, this::paintVivaEntry);
        memorySection = openRoom(3, german, () -> {
            paintMemory();
            paintDeterministicReading();
        });
        setupSection = openRoom(4, german, this::paintConnect);
        if (a instanceof MainActivity) {
            final MainActivity host = (MainActivity) a;
            openRoom(5, german, () -> {
                // Coachk13: session row inside room 05's wall,
                // never stranded between rooms 04 and 05.
                if (SessionBuilderEntry.showInCoach())
                    SessionBuilderEntry.renderSecondaryRow(host,
                            roomHost, "coach");
                addToRoom(UpgradePanels.coachK(host));
            });
        }
        if (reopenSection != null) {
            View target = "Set up Coach K".equals(reopenSection) ? setupSection
                    : "What Coach K remembers".equals(reopenSection) ? memorySection : askSection;
            String reopened = reopenSection;
            reopenSection = null;
            if (target != null) {
                scrollToSection(target);
                target.requestFocus();
                TrequoA11y.announce(body, german ? "Zur\u00fcck im Abschnitt."
                            : "Back in the " + reopened + " room.");
            }
        }
    }

    /** State in words, first thing under the hero (coachk9):
     *  ready or not set up, the next room to use, and that the
     *  whole gallery below stands open. Pure copy pin below. */
    static String stateLine(boolean german, boolean ready) {
        if (german) return ready
                ? "Coach K ist eingerichtet. Frage in Raum 01."
                : "Coach K ist noch nicht eingerichtet. "
                        + "Einrichtung in Raum 04.";
        return ready
                ? "Coach K is set up. Ask in room 01."
                : "Coach K is not set up. Set up in room 04.";
    }

    /** One-word gallery index (coachk19): the plan reads as
     *  numerals + one word per room; the full room title
     *  stays the row's TalkBack name. Pure pin. */
    static String indexLabel(boolean german, int room) {
        if (german) switch (room) {
            case 1: return "Fragen";
            case 2: return "Viva";
            case 3: return "Ged\u00e4chtnis";
            case 4: return "Einrichten";
            default: return "Heute";
        }
        switch (room) {
            case 1: return "Ask";
            case 2: return "Viva";
            case 3: return "Memory";
            case 4: return "Set up";
            default: return "Today";
        }
    }

    /** Words on the whole entrance wall (coachk19): state
     *  label + state line + plan label + five index rows.
     *  Budget <=25 in both languages, ready or not. */
    static int entranceWords(boolean german, boolean ready) {
        int words = wordCount(german ? "Stand" : "State")
                + wordCount(stateLine(german, ready))
                + wordCount(galleryPlanLabel(german));
        for (int n = 1; n <= 5; n++)
            words += wordCount("0" + n + " " + indexLabel(german, n));
        return words;
    }

    static int wordCount(String text) {
        int words = 0;
        for (String part : text.trim().split("\\s+"))
            if (!part.isEmpty() && !"\u2192".equals(part)
                    && !"\u00b7".equals(part)) words++;
        return words;
    }

    /** Where a jump lands (coachk24): the sum of every
     *  wall offset between the target and the scroll
     *  room -- the plan index hangs inside the entrance
     *  plaque, and measuring from the plaque alone
     *  landed the eye a hero short of the plan. Pure. */
    static int landingOffset(int... tops) {
        int y = 0;
        if (tops != null) for (int top : tops) y += top;
        return y;
    }
    /** Draft key per field and room (coachk24): typed
     *  words hang locally under their own name, never
     *  sent, never shared, cleared when saved or filed.
     *  The token and endpoint are never drafts. Pure. */
    static String draftKey(String kind, String scope) {
        return "coach.draft." + kind + "."
                + (scope == null ? "" : scope);
    }
    /** Which words a field opens with (coachk24): an
     *  unsaved draft stands over the saved words, so a
     *  repaint never silently reverts typing. Pure. */
    static String restoredDraft(String draft, String saved) {
        if (draft != null && !draft.isEmpty()) return draft;
        return saved == null ? "" : saved;
    }
    /** Keep typed words on the wall (coachk24), the
     *  guided reflection's grammar for every field. */
    private void watchDraft(EditText field, String key) {
        field.addTextChangedListener(
                new android.text.TextWatcher() {
                    @Override public void beforeTextChanged(
                            CharSequence s, int st, int c, int af) { }
                    @Override public void onTextChanged(
                            CharSequence s, int st, int b, int c) { }
                    @Override public void afterTextChanged(
                            android.text.Editable e) {
                        if (kv != null) kv.put(key, e.toString());
                    }
                });
    }
    private void clearDraft(String key) {
        if (kv != null) kv.put(key, "");
    }
    private String draftOf(String kind, String scope) {
        return kv == null ? "" : kv.get(draftKey(kind, scope), "");
    }

    /** Tutor state plaque label (coachk19): live is gated
     *  on the owner's own endpoint; offline says nothing
     *  is sent. No gold on a state plaque, ever. Pure pin. */
    static String tutorStateLabel(boolean german, boolean ready) {
        if (german) return ready ? "Live-Tutor"
                : "Offline \u2014 nichts wird gesendet";
        return ready ? "Live tutor" : "Offline \u2014 nothing sent";
    }

    /** Reveal pose (coachk19): every wall settles from a
     *  legible raised pose to rest; reduced motion rests
     *  at once, never a dim captured frame. Pure pins. */
    static final float REVEAL_FROM_ALPHA = 0.55f;
    static final int REVEAL_RISE_DP = 8;
    static long revealSettleMs(boolean reducedMotion) {
        return reducedMotion ? 0L : 180L;
    }

    /** Settle one newly hung wall/plaque, forced to rest
     *  by a posted fallback so a cancelled animator can
     *  never leave it dim or offset (poses move, end rest). */
    private void revealSettle(View view) {
        revealSettle(a, view);
    }

    /** Shared family reveal (coachk21): hero plaque, defend
     *  row and viva walls settle with the same tokens as
     *  the rooms -- one motion grammar, rest exact. */
    static void revealSettle(Activity a, View view) {
        long ms = revealSettleMs(TrequoTheme.reduceMotion(a));
        view.animate().cancel();
        if (ms == 0L) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return;
        }
        view.setAlpha(REVEAL_FROM_ALPHA);
        view.setTranslationY(PremiumUi.dp(a, REVEAL_RISE_DP));
        view.animate().alpha(1f).translationY(0f)
                .setDuration(ms).start();
        view.postDelayed(() -> {
            view.animate().cancel();
            view.setAlpha(1f);
            view.setTranslationY(0f);
        }, ms + 40L);
    }

    /** Hang consequential state words as a labelled plaque
     *  (coachk19): hairline over quiet label over the words,
     *  lavender only -- offline/error is a plaque on the
     *  wall, not a loose paragraph, and never gold. The
     *  words keep their own tag and live region. */
    private LinearLayout statePlaque(String label, String tag,
            View words) {
        LinearLayout plaque = new LinearLayout(a);
        plaque.setOrientation(LinearLayout.VERTICAL);
        plaque.setTag(tag);
        plaque.setPadding(PremiumUi.dp(a, ROW_INSET_DP),
                PremiumUi.dp(a, ROW_AIR_DP),
                PremiumUi.dp(a, ROW_INSET_DP),
                PremiumUi.dp(a, ROW_AIR_DP));
        View rule = new View(a);
        rule.setBackgroundColor(ruleInk());
        plaque.addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, HAIRLINE_DP))));
        TextView head = TrequoUi.text(a, label,
                TrequoTheme.TEXT_LABEL, labelInk(), true);
        head.setTag(tag + "-label");
        LinearLayout.LayoutParams headParams =
                new LinearLayout.LayoutParams(-1, -2);
        headParams.topMargin = PremiumUi.dp(a, ITEM_GAP_DP);
        headParams.bottomMargin = PremiumUi.dp(a, LABEL_GAP_DP);
        plaque.addView(head, headParams);
        plaque.addView(words);
        revealSettle(plaque);
        return plaque;
    }

    /** The entrance plaque (coachk14): state in words and the
     *  gallery plan on ONE plaque under one hairline -- the
     *  museum entrance wall, not two slabs before room 01.
     *  Plan rows keep their tags, handlers and labels; each
     *  reads its wall at tap time. */
    private void paintEntrance(boolean german) {
        LinearLayout plaque = plaqueRoom();
        plaque.setTag("coach-state-plaque");
        TextView stateLabel = TrequoUi.text(a,
                german ? "Stand" : "State",
                TrequoTheme.TEXT_LABEL, labelInk(), true);
        stateLabel.setTag("coach-state-label");
        plaque.addView(stateLabel);
        TextView line = wallText(text(a,
                stateLine(german, configured()),
                stepped(a, EXHIBIT_HEAD_SP), TrequoTheme.TEXT, true));
        line.setTypeface(TrequoType.headlineUpright(a));
        line.setIncludeFontPadding(false);
        line.setTag("coach-state-line");
        plaque.addView(line);
        LinearLayout index = new LinearLayout(a);
        index.setOrientation(LinearLayout.VERTICAL);
        index.setTag("coach-gallery-index");
        index.setFocusable(true);
        // Coachk24: the landing wall is named, so focus
        // arriving here hears where it stands.
        index.setContentDescription(galleryPlanLabel(german));
        galleryIndex = index;
        TextView planLabel = TrequoUi.text(a,
                galleryPlanLabel(german),
                TrequoTheme.TEXT_LABEL, labelInk(), true);
        LinearLayout.LayoutParams planParams =
                new LinearLayout.LayoutParams(-1, -2);
        planParams.topMargin = PremiumUi.dp(a, ENTRY_TOP_DP);
        planLabel.setTag("coach-plan-label");
        index.addView(planLabel, planParams);
        for (int n = 1; n <= 5; n++) {
            final int room = n;
            String title = MockCoach.sectionTitle(room, german);
            Button row = plaqueButton(button(a,
                    "0" + room + " \u00b7 " + indexLabel(german, room)
                            + " \u2192",
                    false, () -> {
                        scrollToSection(roomWalls[room]);
                        TrequoA11y.announce(body, german
                                ? "Raum 0" + room + "."
                                : "Room 0" + room + ".");
                    }), false);
            // Coachk22: index rows wrap whole at 320-DE-XL,
            // never single-line cut ("Gedaechtnis" whole).
            row.setTag("coach-index-0" + room);
            row.setContentDescription((german ? "Zu " : "Go to ")
                    + title);
            index.addView(row);
        }
        plaque.addView(index);
        body.addView(plaque);
        revealSettle(plaque);
    }

    /** Entrance plan label (coachk14). Pure pin. */
    static String galleryPlanLabel(boolean german) {
        return german ? "Galerieplan" : "Gallery plan";
    }

    /** The room title without its number (coachk14): the
     *  threshold numeral is the room's one number, so the
     *  huge serif headline carries words only. The full
     *  numbered title stays the head's content description
     *  and the plan/foot row label. Pure pin. */
    static String roomTitleLine(String title) {
        return title.replaceFirst("^0[1-5]\\s+", "");
    }

    /** One open room of the gallery (coachk9), one wall of it
     *  (coachk10): a single wall container under one hairline
     *  and numbered serif head, its place in the gallery said
     *  in words, then every block of the room flowing on that
     *  wall. Returns the wall as scroll target; the head keeps
     *  the numbered title as content description. */
    private View openRoom(int number, boolean german, Runnable build) {
        LinearLayout wall = new LinearLayout(a);
        wall.setOrientation(LinearLayout.VERTICAL);
        wall.setTag("coach-room-0" + number);
        wall.setFocusable(true);
        // Coachk24: the wall itself carries its title --
        // a jump lands focus here, not on the head alone.
        wall.setContentDescription(
                MockCoach.sectionTitle(number, german));
        LinearLayout head = plaqueRoom();
        head.setTag("coach-room-head-0" + number);
        String title = MockCoach.sectionTitle(number, german);
        head.setContentDescription(title);
        // Threshold (coachk11): the room numeral stands large
        // and muted over the title, museum-door style, and
        // the title is the room's one headline -- larger
        // than every sub-head inside the wall.
        TextView numeral = TrequoUi.text(a, "0" + number,
                stepped(a, 44), labelInk(), true);
        numeral.setTypeface(TrequoType.headlineUpright(a));
        numeral.setIncludeFontPadding(false);
        numeral.setTag("coach-room-numeral-0" + number);
        head.addView(numeral);
        // Coachk14: one number per threshold -- the numeral
        // above; no room-of label, no number in the headline.
        // The stripped title stands huge serif (38) and wraps
        // whole at 320/XL/320-DE.
        TextView titleView = TrequoA11y.heading(TrequoUi.text(a,
                roomTitleLine(title), stepped(a, 38),
                TrequoTheme.TEXT, true));
        titleView.setTypeface(TrequoType.headlineUpright(a));
        titleView.setIncludeFontPadding(false);
        titleView.setTag("coach-room-title-0" + number);
        head.addView(titleView);
        // Programme (coachk12): the wall text under the title
        // says what hangs in this room before the viewer
        // scrolls it -- quiet body ink, no gold, wraps whole.
        TextView programme = wallText(TrequoUi.text(a,
                programmeLine(german, number),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY,
                false));
        programme.setTag("coach-room-programme-0" + number);
        head.addView(programme);
        wall.addView(head);
        body.addView(wall);
        roomWalls[number] = wall;
        LinearLayout previous = roomHost;
        roomHost = wall;
        try { build.run(); } finally { roomHost = previous; }
        paintRoomFoot(wall, number, german);
        revealSettle(wall);
        return wall;
    }

    /** End of a room, in words (coachk11). Pure pin. */
    static String footLine(boolean german, int number) {
        if (number >= 5) return german
                ? "Ende der Galerie."
                : "End of the gallery.";
        return german ? "Ende von Raum 0" + number + "."
                : "End of room 0" + number + ".";
    }

    /** Back to the plan, in words (coachk11). Pure pin. */
    static String planLine(boolean german) {
        return german ? "Zur\u00fcck zum Galerieplan \u2191"
                : "Back to the gallery plan \u2191";
    }

    /** The foot of every wall (coachk11): end-of-room in
     *  words, then the next room and the way back to the
     *  gallery plan as quiet plaque rows -- no gold, gold
     *  stays on the one primary row inside the room. Rows
     *  read their target wall at tap time; a missing next
     *  wall (room 05 needs the host) falls back to the plan,
     *  never a dead tap. */
    private void paintRoomFoot(LinearLayout wall, int number,
                               boolean german) {
        LinearLayout foot = wallBlock();
        foot.setTag("coach-room-foot-0" + number);
        foot.addView(TrequoUi.text(a, footLine(german, number),
                TrequoTheme.TEXT_LABEL, labelInk(), true));
        if (number < 5) {
            final int next = number + 1;
            String nextTitle = MockCoach.sectionTitle(next, german);
            Button nextRow = plaqueButton(button(a,
                    "0" + next + " \u00b7 " + indexLabel(german, next)
                            + " \u2192", false, () -> {
                        View target = roomWalls[next] != null
                                ? roomWalls[next] : galleryIndex;
                        scrollToSection(target);
                        TrequoA11y.announce(body, german
                                ? "Raum 0" + next + "."
                                : "Room 0" + next + ".");
                    }), false);
            nextRow.setTag("coach-next-0" + number);
            nextRow.setContentDescription((german ? "Weiter zu "
                    : "Next, go to ") + nextTitle);
            foot.addView(nextRow);
        }
        Button planRow = plaqueButton(button(a, planLine(german),
                false, () -> {
                    scrollToSection(galleryIndex);
                    TrequoA11y.announce(body, german
                            ? "Galerieplan." : "Gallery plan.");
                }), false);
        planRow.setTag("coach-plan-0" + number);
        planRow.setContentDescription(planLine(german));
        foot.addView(planRow);
        wall.addView(foot);
    }

    /** Place in the gallery, in words (coachk10). Pure pin. */
    static String roomOfLine(boolean german, int number) {
        return german ? "Raum 0" + number + " von 05"
                : "Room 0" + number + " of 05";
    }

    /** What hangs on this wall, in words (coachk12; coachk14
     *  drops the repeated prefix -- the programme is wall
     *  text, not a labelled field). Pure pin. */
    static String programmeLine(boolean german, int number) {
        // Coachk20: one short wall line per room (<=8
        // words EN+DE), whole words only at 320-DE.
        switch (number) {
            case 1: return german
                    ? "Moment, gef\u00fchrter Gang, Herausforderung, Faden."
                    : "Moment, guided walk, challenge, the thread.";
            case 2: return german
                    ? "Eine Entscheidung, laut verteidigt, Zug um Zug."
                    : "One decision, defended aloud, turn by turn.";
            case 3: return german
                    ? "Gemerkte Worte und die Belegtafel."
                    : "Remembered words and the evidence board.";
            case 4: return german
                    ? "Dein Endpunkt, Token und geteilte Worte."
                    : "Your endpoint, token, and shared words.";
            default: return german
                    ? "Heutige Herausforderung und der Sitzungsbauer."
                    : "Today's challenge and the session builder.";
        }
    }

    /** The one interior head size of the family (coachk12):
     *  an exhibit caption under the room's one headline (38),
     *  never a second headline competing with it. */
    static final int EXHIBIT_HEAD_SP = 22;

    /** The stage voice (coachk15): subdivisions of an exhibit
     *  (thread stages, guided steps) speak below the exhibit
     *  caption, never at its size -- three voices on a wall:
     *  threshold 38, exhibit 22, stage 17, then wall text. */
    static final int STAGE_HEAD_SP = 17;

    /** The reading voice (coachk16): the reply passage and a
     *  remembered quote are the words the viewer came to
     *  read, so both stand at one larger serif size; wall
     *  text, the empty column and the suggestion stay at
     *  TEXT_BODY -- no BODY+1/BODY+3 strays between them. */
    static final int PASSAGE_SP = (int) TrequoTheme.TEXT_BODY + 4;

    /** One measure for the whole gallery (coachk16): wall
     *  side measure, plaque-row inset on BOTH sides (fields
     *  and rows ended at 8 while the suggestion ended at
     *  14), entry spacing over a hung entry, and the one
     *  touch floor every field/row already stood at. */
    // Coachk26: one measure -- the hero rows stand on
    // the same pins as these rooms and the viva.
    static final int WALL_SIDE_DP =
            CoachKExhibitGeometry.WALL_SIDE_DP;
    static final int ROW_INSET_DP =
            CoachKExhibitGeometry.ROW_INSET_DP;
    static final int ENTRY_TOP_DP = 16;
    // Coachk25: one 64dp hand -- every plaque row and
    // field in the rooms and the viva stands at the
    // same floor as the hero answer rows.
    static final int TOUCH_FLOOR_DP =
            CoachKExhibitGeometry.TOUCH_DP;

    /** No small print (coachk17): consequential wall words
     *  stand at the one wall size, never the caption tier.
     *  The only smaller voice left is the label voice over
     *  an entry. Pure pin. */
    static final int WALL_SP = (int) TrequoTheme.TEXT_BODY;

    /** One breathing rhythm (coachk18): the air over a
     *  block says its rank in the gallery -- room air over
     *  every threshold, then exhibit, stage, entry, row,
     *  item and label gaps in strict descent, all on the
     *  4dp grid. No spacing literal survives outside this
     *  scale (hairline 1 and the guided numeral column
     *  excepted). Pure pins. */
    static final int ROOM_AIR_DP = 36;
    static final int ROOM_FOOT_DP = 28;
    static final int EXHIBIT_AIR_DP = 28;
    static final int EXHIBIT_GAP_DP = 12;
    static final int STAGE_AIR_DP = 24;
    static final int STAGE_GAP_DP = 8;
    static final int ROW_AIR_DP =
            CoachKExhibitGeometry.ROW_AIR_DP;
    static final int ITEM_GAP_DP = 8;
    static final int LABEL_GAP_DP = 4;
    static final int BLOCK_TOP_DP = 8;
    static final int BLOCK_FOOT_DP = 24;

    /** Two leadings (coachk18): words the viewer came to
     *  read (reply passage, remembered quote) breathe at
     *  1.45; wall paragraphs at 1.35 -- never font-default
     *  beside a set leading on the same wall. Pure pins. */
    static final float READING_LEADING =
            CoachKExhibitGeometry.READING_LEADING;
    static final float WALL_LEADING =
            CoachKExhibitGeometry.WALL_LEADING;

    /** Wall paragraph at the family's wall leading. */
    private TextView wallText(TextView view) {
        view.setLineSpacing(0, WALL_LEADING);
        return view;
    }

    /** A jump longer than two viewports cuts (coachk17):
     *  smooth-sailing five rooms is motion without
     *  information; a short hop still glides so the viewer
     *  keeps their place. Pure pin. */
    static boolean scrollIsJump(int distancePx, int viewportPx) {
        return viewportPx > 0
                && Math.abs(distancePx) > viewportPx * 2;
    }

    /** Warning ink means a problem (coachk16): a ready
     *  status is quiet wall text, never an alarm. Pure pin. */
    static boolean statusIsWarning(boolean configured) {
        return !configured;
    }

    /** The challenge row's words (coachk16): the room's one
     *  gold commit when set up, the quiet way to set-up
     *  when not -- same words the row always carried, now
     *  also its TalkBack label. Pure pin. */
    static String challengeLabel(boolean german,
                                 boolean configured) {
        if (configured) return german
                ? "Fordere mich heraus \u2192"
                : "Challenge me \u2192";
        return german
                ? "Coach K ist nicht eingerichtet \u2014 siehe unten"
                : "Coach K is not set up \u2014 see below";
    }

    /** Figure exhibit head (coachk15): the moment hangs as a
     *  captioned exhibit in every context, decision or not.
     *  Pure pin. */
    static String figureHeadLine(boolean german) {
        return german ? "Der Moment." : "The moment.";
    }

    /** Figure caption under its head (coachk15): which moment,
     *  of what kind -- the title the pitch mount used to carry
     *  alone. Pure pin. */
    static String figureCaptionLine(String title, String kind) {
        return title + " \u00b7 " + kind;
    }

    /** Pitch legend as one caption line (coachk15), never two
     *  stacked lines under the framed work. Pure pin. */
    static String figureLegendLine(boolean german) {
        return german
                ? "\u25cf Dein Team \u00b7 \u25cb Gegner"
                : "\u25cf Your team \u00b7 \u25cb Opponent";
    }

    /** Exhibit captions that earn their place (coachk13):
     *  rooms 03/04 no longer repeat their room title as the
     *  interior head -- the caption says what the room title
     *  cannot. Pure pin. */
    static String exhibitCaption(boolean german, int room) {
        if (room == 3) return german
                ? "Deine Worte, wortw\u00f6rtlich behalten."
                : "Your words, kept verbatim.";
        return german ? "Dein Endpunkt. Deine Wahl."
                : "Your endpoint. Your choice.";
    }

    /** Disclosure in three labelled entries (coachk13): the
     *  same privacy facts the one-paragraph wall carried,
     *  partitioned always / only-with-sharing / never so the
     *  viewer can find each boundary in seconds. Pure pin;
     *  part 0 intro, 1 always, 2 sharing-only, 3 never,
     *  4 question warning. */
    static String disclosureLine(boolean german, int part) {
        switch (part) {
            case 0: return german
                    ? "Coach K kann sich irren und sieht nur, "
                            + "was die App aufzeichnet."
                    : "Coach K can be wrong and only sees what "
                            + "the app records.";
            case 1: return german
                    ? "Z\u00e4hlwerte und der Name deiner offenen "
                            + "Lektion."
                    : "Counts and the name of your open lesson.";
            case 2: return german
                    ? "Der Track-Name deiner offenen Lektion, "
                            + "die Titel von bis zu 3 Lektionen, "
                            + "deren abgeschlossenes Quiz unter "
                            + "60 % lag, deine schriftliche Antwort "
                            + "zur offenen Lektion (300 Zeichen), "
                            + "deine vier Game-Model-Zeilen und dein "
                            + "Sitzungsziel (je 200 Zeichen)."
                    : "Your open lesson's track name, the titles "
                            + "of up to 3 lessons where your "
                            + "finished quiz was under 60%, your "
                            + "written answer for the open lesson "
                            + "(300 characters), your four Game "
                            + "Model lines and your session "
                            + "objective (200 characters each).";
            case 3: return german
                    ? "Spielprotokolle, Notizbuchtext, "
                            + "Coaching-Cycle-Text, Spieler- und "
                            + "Welfare-Daten."
                    : "Match logs, notebook text, coaching-cycle "
                            + "text, Players and Welfare data.";
            default: return german
                    ? "Was du in deine Frage tippst, wird wie "
                            + "geschrieben gesendet, also lass Namen "
                            + "und pers\u00f6nliche Details von "
                            + "Spielern und Kindern weg."
                    : "What you type in your question is sent as "
                            + "written, so leave out names and "
                            + "personal details of players and "
                            + "children.";
        }
    }

    /** Every interior head in Coach K is this exhibit caption
     *  (coachk12): serif, one size, tagged per exhibit so the
     *  render assertions can prove no head outranks its room.
     *  Same words and heading role as the heads it replaces. */
    private LinearLayout exhibitHead(String title, String tag) {
        // Coachk14: every exhibit hangs under its own hairline
        // on the wall, so figure/guided/challenge/thread (and
        // every later room's exhibits) read as separate works,
        // never one run-on column. Head words, size, heading
        // role and tag unchanged inside the hang.
        LinearLayout hang = new LinearLayout(a);
        hang.setOrientation(LinearLayout.VERTICAL);
        hang.setTag(tag + "-hang");
        View rule = new View(a);
        rule.setBackgroundColor(ruleInk());
        LinearLayout.LayoutParams ruleParams =
                new LinearLayout.LayoutParams(-1,
                        Math.max(1, PremiumUi.dp(a, HAIRLINE_DP)));
        ruleParams.topMargin = PremiumUi.dp(a, EXHIBIT_AIR_DP);
        ruleParams.bottomMargin = PremiumUi.dp(a, EXHIBIT_GAP_DP);
        hang.addView(rule, ruleParams);
        TextView head = TrequoA11y.heading(TrequoUi.text(a, title,
                stepped(a, EXHIBIT_HEAD_SP), TrequoTheme.TEXT, true));
        head.setTypeface(TrequoType.headlineUpright(a));
        head.setIncludeFontPadding(false);
        head.setTag(tag);
        hang.addView(head);
        return hang;
    }

    /** A block on the current room wall (coachk10): same side
     *  measure as the head, no hairline of its own and no
     *  repeated plaque padding -- the wall carries the one
     *  rule, blocks are separated by their own heads/labels. */
    private LinearLayout wallBlock() {
        LinearLayout block = new LinearLayout(a);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(PremiumUi.dp(a, WALL_SIDE_DP),
                PremiumUi.dp(a, BLOCK_TOP_DP),
                PremiumUi.dp(a, WALL_SIDE_DP),
                PremiumUi.dp(a, BLOCK_FOOT_DP));
        return block;
    }

    /** Add a built block to the current room wall, or to the
     *  body when painted outside a room (never in paint()). */
    private void addToRoom(View block) {
        (roomHost != null ? roomHost : body).addView(block);
    }

    private void addToRoom(View block, LinearLayout.LayoutParams params) {
        (roomHost != null ? roomHost : body).addView(block, params);
    }

    private LinearLayout roomHost;
    private View galleryIndex;
    private final View[] roomWalls = new View[6];

    private View askSection;
    private View memorySection;
    private View setupSection;
    /** Section to reopen after the next repaint; null on a fresh visit. */
    private String reopenSection;
    /** Revision text + rating already filed this visit, so a double-tap cannot file it twice. */
    private String filedRevisionKey;

    /** The mockup's "Ask Coach K" bar: scroll to the open ask room. */
    private void scrollToAsk() {
        // Not set up: the ask bar scrolls to the set-up room, the one action that makes asking work.
        final View target = !configured() && setupSection != null ? setupSection : askSection;
        scrollToSection(target);
    }

    private void scrollToSection(View target) {
        if (target == null) return;
        android.view.ViewParent par = body.getParent();
        while (par != null && !(par instanceof android.widget.ScrollView)) par = par.getParent();
        if (!(par instanceof android.widget.ScrollView)) {
            // Coachk24: no scroll room still lands focus.
            target.requestFocus();
            return;
        }
        {
            final android.widget.ScrollView sv = (android.widget.ScrollView) par;
            sv.post(() -> {
                // Coachk24: measure the whole wall -- every
                // offset between target and scroll room,
                // not target-plus-body alone (the plan
                // index hangs inside the entrance plaque).
                java.util.List<Integer> tops =
                        new java.util.ArrayList<>();
                View step = target;
                while (step != null
                        && !(step instanceof android.widget.ScrollView)) {
                    tops.add(step.getTop());
                    android.view.ViewParent up = step.getParent();
                    step = up instanceof View ? (View) up : null;
                }
                int[] offsets = new int[tops.size()];
                for (int i = 0; i < tops.size(); i++)
                    offsets[i] = tops.get(i);
                int y = landingOffset(offsets);
                // Coachk17: long jump cuts, short hop glides;
                // focus lands on the wall the eye lands on,
                // for keyboard and TalkBack alike.
                if (scrollIsJump(y - sv.getScrollY(),
                        sv.getHeight())) sv.scrollTo(0, y);
                else sv.smoothScrollTo(0, y);
                target.requestFocus();
            });
        }
    }

    /**
     * Wave 3 W5.1 (12 Dec 2026): the viva door. Examiner-style spoken defence
     * of his decisions lives on its own page (CoachKVivaScreen) beside this
     * thread — the thread store and memory here are untouched by it.
     */
    /** Exhibit plaque room below the hero (coachk2 whole-family):
     *  unboxed column on the room ground with a hairline top
     *  rule -- no EditorialUi card slab, no card-in-card. Same
     *  children, text, handlers and tags as the card it
     *  replaces; only the container grammar changes. */
    private LinearLayout plaqueRoom() { return plaqueRoom(a); }

    /** Shared family grammar (coachk4): the viva room paints with
     *  exactly these helpers, so no Coach K surface can drift back
     *  to callouts, card buttons or slab actions. */
    static LinearLayout plaqueRoom(Activity a) {
        LinearLayout room = new LinearLayout(a);
        room.setOrientation(LinearLayout.VERTICAL);
        room.setPadding(PremiumUi.dp(a, WALL_SIDE_DP),
                PremiumUi.dp(a, ROOM_AIR_DP),
                PremiumUi.dp(a, WALL_SIDE_DP),
                PremiumUi.dp(a, ROOM_FOOT_DP));
        View rule = new View(a);
        rule.setBackgroundColor(ruleInk());
        room.addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, HAIRLINE_DP))));
        return room;
    }

    /** EN/DE copy for the whole family (coachk3): below-fold
     *  headings, buttons and fields were EN-only in the DE
     *  frame and the setup title was DE in the EN frame. */
    private String tr(String en, String de) { return tr(a, en, de); }

    static String tr(Activity a, String en, String de) {
        return AppLanguage.german(a) ? de : en;
    }

    /** Plaque ground for fields/buttons: transparent, hairline
     *  bottom rule, quiet start bar. No boxed radius-14 field,
     *  no slab button anywhere in the family (coachk3). */
    static android.graphics.drawable.LayerDrawable plaqueGround(Activity a, boolean primary, boolean focused) {
        int bar = primary ? ExhibitRoom.GOLD
                : focused ? PremiumUi.LABEL_MUTED_LAVENDER : 0;
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{
                                new android.graphics.drawable.ColorDrawable(
                                        PremiumUi.TRANSPARENT),
                                new android.graphics.drawable.ColorDrawable(
                                        ruleInk()),
                                new android.graphics.drawable.ColorDrawable(bar)});
        layers.setLayerHeight(1, Math.max(1, PremiumUi.dp(a, HAIRLINE_DP)));
        layers.setLayerGravity(1, Gravity.BOTTOM);
        layers.setLayerWidth(2, bar == 0 ? 0 : PremiumUi.dp(a, BAR_DP));
        layers.setLayerGravity(2, Gravity.START);
        return layers;
    }

    /** Every Coach K field is a plaque field: same hint, value,
     *  storage and content description, exhibit ground, and a
     *  visible lavender focus bar. */
    private EditText plaqueField(EditText field) { return plaqueField(a, field); }

    static EditText plaqueField(Activity a, EditText field) {
        field.setBackground(plaqueGround(a, false, false));
        // Coachk26: typed words at the wall leading,
        // like every other plaque voice in the family.
        field.setLineSpacing(0, WALL_LEADING);
        field.setTextColor(TrequoTheme.TEXT);
        field.setHintTextColor(MUTED); // placeholder only
        field.setPadding(PremiumUi.dp(a, ROW_INSET_DP),
                PremiumUi.dp(a, ROW_AIR_DP),
                PremiumUi.dp(a, ROW_INSET_DP),
                PremiumUi.dp(a, ROW_AIR_DP));
        field.setMinHeight(Math.max(field.getMinHeight(),
                PremiumUi.dp(a, TOUCH_FLOOR_DP)));
        field.setMinimumHeight(Math.max(
                field.getMinimumHeight(),
                PremiumUi.dp(a, TOUCH_FLOOR_DP)));
        field.setOnFocusChangeListener((v, focused) ->
                field.setBackground(plaqueGround(a, false, focused)));
        return field;
    }

    /** Every Coach K action is a plaque row: start-aligned label,
     *  hairline rule, gold start bar on the one primary action
     *  of its room, lavender on quiet actions. Same label,
     *  handler and content description as the slab it replaces. */
    private Button plaqueButton(Button button, boolean primary) {
        return plaqueButton(a, button, primary);
    }

    static Button plaqueButton(Activity a, Button button, boolean primary) {
        button.setBackground(plaqueGround(a, primary, false));
        // Coachk26: a wrapped DE row breathes at the
        // wall leading, never font-default beside it.
        button.setLineSpacing(0, WALL_LEADING);
        // Coachk23: a resting row looks rested -- disabled
        // plaque rows take secondary ink, never live ink
        // over a dead tap.
        button.setTextColor(button.isEnabled()
                ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY);
        button.setAllCaps(false);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setPadding(PremiumUi.dp(a, ROW_INSET_DP),
                PremiumUi.dp(a, ROW_AIR_DP),
                PremiumUi.dp(a, ROW_INSET_DP),
                PremiumUi.dp(a, ROW_AIR_DP));
        button.setMinHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
        button.setMinimumHeight(
                PremiumUi.dp(a, TOUCH_FLOOR_DP));
        // Coachk16: focus is visible on every plaque row,
        // as it already was on fields -- a quiet row gains
        // the lavender start bar, the gold commit keeps its
        // gold. Keyboard/TalkBack focus is never invisible.
        button.setOnFocusChangeListener((v, focused) ->
                button.setBackground(
                        plaqueGround(a, primary, focused)));
        return button;
    }

    /** Numbered stage head inside an exhibit (coachk15): the
     *  stage voice (17 serif) under the exhibit caption (22),
     *  spaced from the work above it, no hairline of its own
     *  -- a stage subdivides its exhibit, it is not a second
     *  exhibit rivalling it. Words and heading role unchanged. */
    private void addStage(LinearLayout room, String title, String tag) {
        TextView head = TrequoA11y.heading(
                TrequoUi.text(a, title, stepped(a, STAGE_HEAD_SP),
                        TrequoTheme.TEXT, true));
        head.setTypeface(TrequoType.headlineUpright(a));
        head.setIncludeFontPadding(false);
        head.setTag(tag);
        LinearLayout.LayoutParams hp =
                new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = PremiumUi.dp(a, STAGE_AIR_DP);
        hp.bottomMargin = PremiumUi.dp(a, STAGE_GAP_DP);
        room.addView(head, hp);
    }

    private void paintVivaEntry() {
        LinearLayout card = wallBlock();
        card.setTag("coach-viva-room");
        card.addView(exhibitHead(
                tr("Defend the decision. Out loud.",
                        "Verteidige die Entscheidung. Laut."),
                "coach-exhibit-viva"));
        TextView vivaBody = wallText(TrequoUi.text(a, tr("An examiner questions one of your decisions turn by turn — "
                + "speak or type each defence, edit the transcript, commit before the next "
                + "question. AI examiner; preparation, not a licence viva.",
                "Ein Prüfer befragt eine deiner Entscheidungen Zug um Zug — "
                + "sprich oder tippe jede Verteidigung, bearbeite das Transkript und "
                + "lege dich fest, bevor die nächste Frage kommt. KI-Prüfer; "
                + "Vorbereitung, keine Lizenzprüfung."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        vivaBody.setTag("coach-viva-body");
        card.addView(vivaBody);
        if (a instanceof MainActivity) {
            // Coachk6: last primaryButton slab in the family -> the
            // gold plaque row every other room commits with.
            android.widget.Button vivaCta = plaqueButton(button(a,
                    tr("Start a viva \u2192", "Viva starten \u2192"),
                    true, () -> ((MainActivity) a).showPage("viva")), true);
            vivaCta.setTag("coach-viva-cta");
            vivaCta.setContentDescription(tr("Start a viva", "Viva starten"));
            card.addView(vivaCta);
        } else {
            // No dead button: say where the viva actually opens from.
            TextView vivaElsewhere = TrequoUi.text(a,
                    tr("Open the viva from the Coach tab in the app.",
                    "Öffne das Viva über den Coach-Tab in der App."),
                    TrequoTheme.TEXT_BODY,
                    TrequoTheme.TEXT_SECONDARY, false);
            vivaElsewhere.setTag("coach-viva-elsewhere");
            card.addView(vivaElsewhere);
        }
        addToRoom(card);
    }

    /**
     * The cover: the real coaching photograph, a kicker and a serif headline.
     * photo_track_t5.webp is a real photo already in the APK — a coach at the tactics board.
     * A full-size touchline-coach photo is still owed (Lane F's candidate is unverified);
     * until one is sourced, this is the cover — never an AI image, never the empty arena.
     */
    /** The moment as a figure: the pitch diagram (chalkboard instrument) with a caption, or the facts as a standfirst. */
    private void paintFigure() {
        // Plaque room, not a loose column (coachk3).
        LinearLayout figure = wallBlock();
        figure.setTag("coach-figure-room");
        // Coachk15: the figure hangs as an exhibit in every
        // context -- captioned head, then which moment of what
        // kind as its caption. It was headless over the pitch
        // in decision context and double-headed (micro-label
        // over a title head) everywhere else.
        figure.addView(exhibitHead(
                figureHeadLine(AppLanguage.german(a)),
                "coach-exhibit-figure"));
        TextView figureCaption = TrequoUi.text(a,
                figureCaptionLine(context.title, context.kindLabel),
                TrequoTheme.TEXT_LABEL, labelInk(), true);
        figureCaption.setTag("coach-figure-caption");
        figure.addView(figureCaption);
        if (context.kind == CoachKContext.Kind.DECISION && context.scenarioJson != null) {
            try {
                JSONObject scenario = new JSONObject(context.scenarioJson);
                LinearLayout panel = ChalkUi.pitchPanel(a);
                panel.addView(new DecisionTrainerScreen.PitchView(a, scenario),
                        new LinearLayout.LayoutParams(-1, -2));
                // Caption stands over the work; the mount carries
                // no second caption under it.
                figure.addView(PremiumUi.pitchMount(a, panel, ""));
                // Legend as one quiet caption line, never chips,
                // never two stacked lines.
                TextView legend = text(a,
                        figureLegendLine(AppLanguage.german(a)),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                legend.setTag("coach-figure-legend");
                figure.addView(legend);
            } catch (Exception ignored) {
                // The diagram could not be drawn: say so under
                // the caption, never a silent gap on the wall.
                TextView undrawn = text(a, tr(
                        "The diagram for this moment could not be drawn on this visit.",
                        "Das Diagramm zu diesem Moment konnte bei diesem Besuch nicht gezeichnet werden."),
                        TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT_SECONDARY, false);
                undrawn.setTag("coach-figure-undrawn");
                figure.addView(undrawn);
            }
        }
        if (!context.contextLines.isEmpty() || !context.deterministicNote.isEmpty()) {
            LinearLayout detail = new LinearLayout(a);
            detail.setOrientation(LinearLayout.VERTICAL);
            for (String line : context.contextLines) {
                TextView fact = text(a, "· " + line,
                        TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT_SECONDARY, false);
                fact.setTag("coach-context-line");
                detail.addView(fact);
            }
            if (!context.deterministicNote.isEmpty()) {
                TextView note = text(a,
                        context.deterministicNote,
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                note.setTag("coach-context-note");
                detail.addView(note);
            }
            figure.addView(BroadcastUi.spacer(a, ENTRY_TOP_DP));
            // Coachk9: context detail stands open under its
            // label -- recorded facts are never behind a tap.
            detail.setTag("coach-context-detail");
            // Coachk14: the fact count belongs in the label
            // over the detail, not as a trailing caption under
            // it that reads as one more fact.
            TextView detailLabel = TrequoUi.text(a, tr(
                    "Context detail \u00b7 "
                            + context.contextLines.size()
                            + " recorded fact"
                            + (context.contextLines.size() == 1
                                    ? "" : "s"),
                    "Kontextdetails \u00b7 "
                            + context.contextLines.size()
                            + " aufgezeichnete"
                            + (context.contextLines.size() == 1
                                    ? " Tatsache" : " Tatsachen")),
                    TrequoTheme.TEXT_LABEL, labelInk(), true);
            detailLabel.setTag("coach-context-label");
            figure.addView(detailLabel);
            figure.addView(detail);
        }
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = PremiumUi.dp(a, ENTRY_TOP_DP);
        addToRoom(figure, fp);
    }

    /**
     * Surface contexts (Coach K opened from the board, a match moment, the planner or D-Jugend): the
     * guided walk-through from {@link CoachKGuidedMoment}, with every recorded fact and every reading
     * carrying its {@link CoachKEvidenceLabels} tag, and the one fixed session question. The question
     * is never scored and the reflection box is optional; what the coach writes stays on this device.
     */
    private void paintGuidedMoment() {
        if (context.kind != CoachKContext.Kind.SURFACE) return;
        // Plaque room, never a glass plate (coachk3).
        LinearLayout plate = wallBlock();
        plate.setTag("coach-guided-room");
        plate.addView(exhibitHead(
                tr("Guided moment", "Geführter Moment"),
                "coach-exhibit-guided"));
        int n = 0;
        for (CoachKGuidedMoment.Step step : context.guidedSteps) {
            n++;
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, PremiumUi.dp(a, ENTRY_TOP_DP), 0, 0);
            row.setGravity(Gravity.TOP);
            row.setTag("coach-guided-step");
            TextView num = TrequoUi.text(a, "0" + n, TrequoTheme.TEXT_LABEL,
                    labelInk(), true);
            num.setTag("coach-guided-numeral");
            // Numeral measure holds "01" whole at XL font
            // scale on a 320 wall, never clipped by its column.
            row.addView(num, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, 34), -2));
            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView stepTitle = TrequoA11y.heading(
                    TrequoUi.text(a, step.title, stepped(a, STAGE_HEAD_SP),
                    TrequoTheme.TEXT, true));
            stepTitle.setTypeface(TrequoType.headlineUpright(a));
            stepTitle.setTag("coach-guided-step-title");
            col.addView(stepTitle);
            for (String line : step.body.split("\\n")) {
                if (line.trim().isEmpty()) continue;
                boolean fact = line.startsWith(CoachKEvidenceLabels.FACT_TAG);
                boolean reading = line.startsWith(CoachKEvidenceLabels.INTERPRETATION_TAG);
                LinearLayout item = new LinearLayout(a);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setPadding(0, PremiumUi.dp(a, ITEM_GAP_DP), 0, 0);
                item.setTag("coach-guided-item");
                if (fact || reading) {
                    String tag = fact ? CoachKEvidenceLabels.FACT_TAG : CoachKEvidenceLabels.INTERPRETATION_TAG;
                    // Evidence label as quiet plaque text, no tag chip.
                    TextView evidenceLabel = TrequoUi.text(a, tag,
                            TrequoTheme.TEXT_LABEL,
                            labelInk(), true);
                    evidenceLabel.setTag("coach-guided-evidence-label");
                    item.addView(evidenceLabel);
                    String rest = line.substring(tag.length()).replaceFirst("^[: ]+", "");
                    TextView evidenceBody = wallText(text(a, rest,
                            TrequoTheme.TEXT_BODY,
                            TrequoTheme.TEXT_SECONDARY, false));
                    evidenceBody.setTag("coach-guided-evidence-body");
                    item.addView(evidenceBody);
                } else {
                    TextView guidedBody = wallText(text(a, line,
                            TrequoTheme.TEXT_BODY,
                            TrequoTheme.TEXT_SECONDARY, false));
                    guidedBody.setTag("coach-guided-body");
                    item.addView(guidedBody);
                }
                col.addView(item);
            }
            if (step.title.startsWith("Answer one question")) {
                final String key = "coachk.reflection." + context.questionKey;
                EditText reflect = plaqueField(edit(a,
                        tr("Your answer (optional, stays on this device)",
                                "Deine Antwort (optional, bleibt auf diesem Gerät)"),
                        kv.get(key, ""), 3));
                reflect.setTag("coach-guided-reflection");
                reflect.setContentDescription(tr(
                        "Your reflection (optional, stays on this device)",
                        "Deine Reflexion (optional, bleibt auf diesem Gerät)"));
                reflect.addTextChangedListener(new android.text.TextWatcher() {
                    @Override public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
                    @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
                    @Override public void afterTextChanged(android.text.Editable e) { kv.put(key, e.toString()); }
                });
                col.addView(reflect);
            }
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            plate.addView(row);
        }
        TextView neverSent = text(a, tr(CoachKSurfaceContext.NEVER_SENT,
                        "Spielernamen, Daten von Kindern, Angaben zu Eltern und "
                        + "Welfare- oder Gesundheitsnotizen werden nie gesendet."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        neverSent.setTag("coach-guided-never-sent");
        plate.addView(neverSent);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(a, ENTRY_TOP_DP);
        addToRoom(plate, lp);
    }

    /** The column: the challenge as a magazine passage in large serif type, with the ask beneath it. */
    private void paintColumn() {
        LinearLayout column = wallBlock();
        column.setTag("coach-ask-column");
        // Audit 4 Dec 2026: this kicker was gold, the second gold kicker on the screen
        // after the cover's (which stays gold — it sits on the photograph). Muted here:
        // gold on this screen is the cover kicker, the reply's gold rule and the one
        // primary action.
        // The mode chip rendered as an empty bar; the page kicker already says Coach K, and the
        // mode is sent with the question, so the column opens on its headline.
        column.addView(exhibitHead(
                tr("Defend your read.", "Verteidige deine Lesart."),
                "coach-exhibit-challenge"));
        column.addView(BroadcastUi.spacer(a, ENTRY_TOP_DP));
        final LinearLayout passageHost = new LinearLayout(a);
        passageHost.setOrientation(LinearLayout.VERTICAL);
        passageHost.setTag("coach-passage-host");
        String lastThreadReply = "";
        for (CoachKThreadStore.Message m : thread.messages) {
            if ("assistant".equals(m.role)) lastThreadReply = m.text;
        }
        final String priorGood = lastThreadReply.isEmpty() ? kv.get("coach.last", "") : lastThreadReply;
        if (!coachReply.isEmpty()) {
            passageHost.addView(passageView(coachReply));
        } else if (!priorGood.isEmpty()) {
            TextView lastLabel = text(a,
                    tr("Last column", "Letzte Kolumne"),
                    TrequoTheme.TEXT_LABEL, labelInk(), true);
            lastLabel.setTag("coach-last-column-label");
            passageHost.addView(lastLabel);
            passageHost.addView(passageView(priorGood));
            passageHost.addView(revisionNextStep());
        } else {
            TextView emptyColumn = EditorialUi.italic(a, tr(
                    "No challenge written yet — ask below, or tap the suggestion.",
                    "Noch keine Herausforderung geschrieben — frage unten oder tippe auf den Vorschlag."),
                    TrequoTheme.TEXT_BODY,
                    TrequoTheme.TEXT_SECONDARY);
            emptyColumn.setTag("coach-empty-column");
            passageHost.addView(emptyColumn);
        }
        column.addView(passageHost);

        // Audit item 4 (10 Dec 2026): the column keeps a status line with the
        // last known Coach K state — ready, asking, offline, busy,
        // unavailable — so "no connection" and "the service is down" are
        // different sentences. The tracked CoachAsk below keeps it current.
        final TextView statusView = TrequoA11y.liveRegion(text(a, configured()
                ? tr("Coach K is ready — ask below.", "Coach K ist bereit — frage unten.")
                : tr("Not set up: nothing is sent, no reply. Your work below still saves on this device.",
                        "Nicht eingerichtet: nichts wird gesendet, keine Antwort. Deine Arbeit unten speichert weiter auf diesem Gerät."),
                TrequoTheme.TEXT_BODY,
                statusIsWarning(configured())
                        ? TrequoTheme.WARNING : TrequoTheme.TEXT_SECONDARY, false));
        statusView.setTag("coach-ask-status");
        // Coachk19: live/offline hangs as one labelled
        // plaque; the set-up row joins it when offline.
        LinearLayout tutorPlaque = statePlaque(
                tutorStateLabel(AppLanguage.german(a), configured()),
                "coach-tutor-state-plaque", statusView);
        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = PremiumUi.dp(a, ROW_AIR_DP);
        column.addView(tutorPlaque, statusParams);
        if (!configured()) {
            // Coachk5: last secondaryButton in the family -> plaque row.
            android.widget.Button setupCta = plaqueButton(button(a,
                    tr("Set up Coach K \u2192", "Coach K einrichten \u2192"),
                    false, this::scrollToAsk), false);
            setupCta.setTag("coachk-setup-cta");
            setupCta.setContentDescription(tr("Set up Coach K", "Coach K einrichten"));
            tutorPlaque.addView(setupCta);
        }
        final java.util.function.Consumer<CoachKAvailability.State> setStatus = state -> {
            statusView.setText(a.getString(
                R.string.ui_two_parts_dash, CoachKAvailability.title(state, AppLanguage.german(a)), CoachKAvailability.message(state, AppLanguage.german(a))));
            // Coachk16: warning ink only while the state is
            // a problem; ready returns to quiet wall text.
            statusView.setTextColor(
                    state == CoachKAvailability.State.READY
                            ? TrequoTheme.TEXT_SECONDARY : TrequoTheme.WARNING);
        };
        final CoachAsk tracked = new CoachAsk() {
            @Override
            public void ask(String question, java.util.function.Consumer<String> reply) {
                coach.ask(question, reply);
            }

            @Override
            public void ask(String question, java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
                statusView.setText(R.string.lint_a_coachk_asking);
                statusView.setTextColor(TrequoTheme.TEXT_SECONDARY);
                coach.ask(question, reply -> {
                    setStatus.accept(CoachKAvailability.State.READY);
                    onReply.accept(reply);
                }, problem -> {
                    setStatus.accept(CoachKAvailability.classifyMessage(problem));
                    onError.accept(problem);
                });
            }

            @Override
            public void askStreaming(String question, java.util.function.Consumer<String> onDelta,
                                     java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
                statusView.setText(R.string.lint_a_coachk_asking);
                statusView.setTextColor(TrequoTheme.TEXT_SECONDARY);
                coach.askStreaming(question, onDelta, reply -> {
                    setStatus.accept(CoachKAvailability.State.READY);
                    onReply.accept(reply);
                }, problem -> {
                    setStatus.accept(CoachKAvailability.classifyMessage(problem));
                    onError.accept(problem);
                });
            }

            @Override
            public void askThread(String sentMode, java.util.List<String[]> history, String question,
                                  java.util.function.Consumer<String> onDelta,
                                  java.util.function.Consumer<String> onReply,
                                  java.util.function.Consumer<String> onError) {
                statusView.setText(R.string.lint_a_coachk_asking);
                statusView.setTextColor(TrequoTheme.TEXT_SECONDARY);
                coach.askThread(sentMode, history, question, onDelta, reply -> {
                    setStatus.accept(CoachKAvailability.State.READY);
                    onReply.accept(reply);
                }, problem -> {
                    setStatus.accept(CoachKAvailability.classifyMessage(problem));
                    onError.accept(problem);
                });
            }
        };

        final EditText question = plaqueField(edit(a,
                tr("Ask Coach K about this moment…", "Frage Coach K zu diesem Moment…"),
                restoredDraft(draftOf("question", contextKey), ""), 2));
        question.setTag("coach-ask-field");
        // Coachk24: typed question survives every repaint
        // (remember, settings save) until it is replaced.
        watchDraft(question, draftKey("question", contextKey));
        question.setContentDescription(tr("Ask Coach K about this moment",
                "Frage Coach K zu diesem Moment"));
        column.addView(question);
        if (!context.suggestedQuestion.isEmpty()) {
            TextView suggestion = EditorialUi.italic(a, "“" + context.suggestedQuestion + "”",
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT);
            suggestion.setTag("coach-suggestion");
            suggestion.setLineSpacing(0, WALL_LEADING);
            suggestion.setPadding(PremiumUi.dp(a, ROW_INSET_DP),
                    PremiumUi.dp(a, ROW_AIR_DP),
                    PremiumUi.dp(a, ROW_INSET_DP),
                    PremiumUi.dp(a, ROW_AIR_DP));
            suggestion.setMinHeight(
                    PremiumUi.dp(a, TOUCH_FLOOR_DP));
            suggestion.setMinimumHeight(
                    PremiumUi.dp(a, TOUCH_FLOOR_DP));
            suggestion.setGravity(android.view.Gravity.CENTER_VERTICAL);
            suggestion.setBackground(plaqueGround(a, false, false));
            suggestion.setClickable(true);
            TrequoA11y.buttonRole(suggestion);
            suggestion.setFocusable(true);
            suggestion.setOnFocusChangeListener((v, focused) ->
                    suggestion.setBackground(
                            plaqueGround(a, false, focused)));
            suggestion.setContentDescription(tr("Suggested question: ",
                    "Vorgeschlagene Frage: ") + context.suggestedQuestion);
            suggestion.setOnClickListener(v -> {
                question.setText(context.suggestedQuestion);
                question.setSelection(question.getText().length());
            });
            column.addView(suggestion);
        }
        // Audit 4 Dec 2026: the ask is the screen's one primary action, so it is the
        // gold pill when Coach K is set up; when it is not, the button stays the quiet
        // secondary treatment with the sentence label pointing at the connect panel below.
        final Runnable ask = () -> {
                    String asked = question.getText().toString().trim();
                    if (asked.isEmpty()) asked = context.suggestedQuestion;
                    if (asked.isEmpty()) {
                        PremiumUi.toast(a, tr("Write what you want challenged.", "Schreibe, was du herausfordern lassen willst."));
                        TrequoA11y.announce(question, tr("Write what you want challenged first.", "Schreibe zuerst, was du herausfordern lassen willst."));
                        question.requestFocus();
                        return;
                    }
                    if (!configured()) {
                        // Offline/unconfigured: nothing is sent; the attempt and
                        // revision boxes below still work and are saved locally.
                        ActivityStage.banner(a, tr("Coach K is not set up — your attempt and revision below still save on this device.", "Coach K ist nicht eingerichtet — dein Versuch und deine Revision unten speichern weiter auf diesem Gerät."));
                        // Take the next step instead of only naming it: open set-up.
                        scrollToAsk();
                        return;
                    }
                    if (!askGate.tryAcquire()) {
                        ActivityStage.banner(a, tr("Coach K is already answering — wait for the reply, then ask again.", "Coach K antwortet schon — warte auf die Antwort und frage dann erneut."));
                        TrequoA11y.announce(question, tr(
                                "Coach K is already answering. Wait for the reply, then ask again.",
                                "Coach K antwortet schon. Warte auf die Antwort und frage dann erneut."));
                        return;
                    }
                    String sent = context.questionWithContext(asked);
                    final String askedKey = contextKey;
                    final java.util.List<String[]> history = CoachKThreadStore.historyForRequest(thread);
                    threadStore.append(thread, "user", "question", asked, System.currentTimeMillis());
                    passageHost.removeAllViews();
                    // Coachk7: waiting/empty/unavailable reply states
                    // were EN-only loose paragraphs; now DE chrome,
                    // tagged for render assertions.
                    TextView waiting = TrequoA11y.liveRegion(text(a, tr("Asking Coach K (" + mode + ")… "
                                    + "Your attempt below still saves while you wait.",
                                    "Coach K wird gefragt (" + mode + ")… "
                                    + "Dein Versuch unten speichert weiter, während du wartest."),
                            TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
                    waiting.setTag("coach-ask-waiting");
                    passageHost.addView(waiting);
                    final StringBuilder streamed = new StringBuilder();
                    try {
                    tracked.askThread(mode, history, sent,
                            delta -> {
                                if (!askedKey.equals(contextKey) || !passageHost.isAttachedToWindow()) return;
                                streamed.append(delta);
                                passageHost.removeAllViews();
                                passageHost.addView(passageView(streamed.toString()));
                            },
                            reply -> {
                                askGate.release();
                                if (!askedKey.equals(contextKey)) return;
                                if (reply == null || reply.trim().isEmpty()) {
                                    // An empty reply is a failure, not a column:
                                    // never overwrite the prior reply with it.
                                    if (!passageHost.isAttachedToWindow()) return;
                                    passageHost.removeAllViews();
                                    String prior = coachReply.isEmpty() ? priorGood : coachReply;
                                    if (!prior.isEmpty()) passageHost.addView(passageView(prior));
                                    TextView empty = text(a, tr("Coach K sent an empty reply, so nothing "
                                                    + "was saved. Your question is still in the box — tap "
                                                    + "Challenge me to try again, or write your attempt "
                                                    + "and revision below.",
                                                    "Coach K sendete eine leere Antwort, also wurde nichts "
                                                    + "gespeichert. Deine Frage steht noch im Feld — tippe auf "
                                                    + "Fordere mich heraus, um es erneut zu versuchen, oder "
                                                    + "schreibe Versuch und Revision unten."),
                                            TrequoTheme.TEXT_BODY, TrequoTheme.WARNING, false);
                                    empty.setTag("coach-ask-empty");
                                    passageHost.addView(statePlaque(
                                            tr("No reply", "Keine Antwort"),
                                            "coach-error-plaque", empty));
                                    TrequoA11y.announce(passageHost, tr(
                                            "Coach K sent an empty reply. Nothing was saved; try again.",
                                            "Coach K sendete eine leere Antwort. Nichts gespeichert; versuche es erneut."));
                                    return;
                                }
                                coachReply = reply;
                                kv.put("coach.last", reply);
                                threadStore.append(thread, "assistant", "challenge", reply,
                                        System.currentTimeMillis());
                                if (!passageHost.isAttachedToWindow()) return;
                                passageHost.removeAllViews();
                                passageHost.addView(passageView(reply));
                                passageHost.addView(revisionNextStep());
                            },
                            problem -> {
                                askGate.release();
                                if (!askedKey.equals(contextKey) || !passageHost.isAttachedToWindow()) return;
                                // A failure never wipes a good earlier reply.
                                passageHost.removeAllViews();
                                String prior = coachReply.isEmpty() ? priorGood : coachReply;
                                if (!prior.isEmpty()) passageHost.addView(passageView(prior));
                                TextView unavailable = TrequoA11y.liveRegion(text(a, tr("Coach K unavailable: ",
                                                "Coach K nicht verfügbar: ") + problem
                                                + tr(" Your question is still in the box — tap Challenge me "
                                                + "to try again; your attempt and revision below still save locally.",
                                                " Deine Frage steht noch im Feld — tippe auf Fordere mich heraus, "
                                                + "um es erneut zu versuchen; Versuch und Revision unten speichern weiter lokal."),
                                        TrequoTheme.TEXT_BODY, TrequoTheme.WARNING, false));
                                unavailable.setTag("coach-ask-unavailable");
                                passageHost.addView(statePlaque(
                                        tr("Offline \u2014 nothing sent",
                                                "Offline \u2014 nichts wird gesendet"),
                                        "coach-error-plaque", unavailable));
                            });
                    } catch (RuntimeException e) {
                        // A synchronous failure must not leave the ask gate
                        // held or crash the tap; report it like a problem.
                        askGate.release();
                        passageHost.removeAllViews();
                        if (!priorGood.isEmpty()) passageHost.addView(passageView(priorGood));
                        TextView syncUnavailable = TrequoA11y.liveRegion(text(a, tr("Coach K unavailable: ",
                                        "Coach K nicht verf\u00fcgbar: ") + e.getMessage()
                                        + tr(" Your question is still in the box \u2014 tap Challenge me "
                                        + "to try again; your attempt and revision below still save locally.",
                                        " Deine Frage steht noch im Feld \u2014 tippe auf Fordere mich heraus, "
                                        + "um es erneut zu versuchen; Versuch und Revision unten speichern weiter lokal."),
                                TrequoTheme.TEXT_BODY, TrequoTheme.WARNING, false));
                        syncUnavailable.setTag("coach-ask-unavailable");
                        passageHost.addView(statePlaque(
                                tr("Offline \u2014 nothing sent",
                                        "Offline \u2014 nichts wird gesendet"),
                                "coach-error-plaque", syncUnavailable));
                    }
                };
        // Coachk16: the room's commit row is named like
        // every other stop -- it was the family's one
        // untagged, unlabelled primary action.
        Button challengeRow = plaqueButton(button(a,
                challengeLabel(AppLanguage.german(a),
                        configured()),
                configured(), ask), configured());
        challengeRow.setTag("coach-challenge-row");
        challengeRow.setContentDescription(
                challengeLabel(AppLanguage.german(a),
                        configured()));
        column.addView(challengeRow);
        addToRoom(column);
    }

    /** A Coach K reply set as a magazine passage: large serif
     *  reading voice under a hairline hang, AI label. Never a
     *  chat bubble. Coachk16: the hang is the family's lavender
     *  hairline at wall measure -- gold in room 01 is the
     *  challenge commit row alone, not a second accent rule
     *  over the reply. */
    private LinearLayout passageView(String reply) {
        LinearLayout box = new LinearLayout(a);
        box.setTag("coach-reply");
        box.setOrientation(LinearLayout.VERTICAL);
        View rule = new View(a);
        rule.setBackgroundColor(ruleInk());
        rule.setTag("coach-reply-rule");
        LinearLayout.LayoutParams ruleParams =
                new LinearLayout.LayoutParams(-1,
                        Math.max(1, PremiumUi.dp(a, HAIRLINE_DP)));
        ruleParams.topMargin = PremiumUi.dp(a, LABEL_GAP_DP);
        ruleParams.bottomMargin = PremiumUi.dp(a, EXHIBIT_GAP_DP);
        box.addView(rule, ruleParams);
        CoachKThreadStore.Sections sections = "challenger".equals(mode)
                ? CoachKThreadStore.parseSections(reply) : null;
        if (sections != null && sections.structured) {
            for (String[] part : sections.parts) {
                // Coachk16: a reply section subdivides the
                // exhibit, so it speaks in the stage voice
                // (17 serif), spaced like a hung entry --
                // not a micro-label over the passage.
                TextView heading = TrequoA11y.heading(text(a, part[0],
                        stepped(a, STAGE_HEAD_SP), TrequoTheme.TEXT, true));
                heading.setTypeface(TrequoType.headlineUpright(a));
                heading.setTag("coach-reply-section");
                LinearLayout.LayoutParams headingParams =
                        new LinearLayout.LayoutParams(-1, -2);
                headingParams.topMargin =
                        PremiumUi.dp(a, ENTRY_TOP_DP);
                headingParams.bottomMargin = PremiumUi.dp(a, LABEL_GAP_DP);
                box.addView(heading, headingParams);
                box.addView(passageText(part[1]));
            }
        } else {
            box.addView(passageText(reply));
            if (sections != null) {
                // Never fabricate structure: a reply without the four
                // headings is labelled a plain reply.
                TextView plain = text(a, tr("Plain reply — Coach K did not return the four challenger sections.",
                                "Schlichte Antwort — Coach K hat die vier Herausforderer-Abschnitte nicht zurückgegeben."),
                        TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                plain.setTag("coach-reply-plain");
                box.addView(plain);
            }
        }
        TextView aiLabel = text(a,
                aiLabelText(AppLanguage.german(a)),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        aiLabel.setTag("coach-reply-ai-label");
        LinearLayout.LayoutParams aiParams =
                new LinearLayout.LayoutParams(-1, -2);
        aiParams.topMargin = PremiumUi.dp(a, ROW_AIR_DP);
        box.addView(aiLabel, aiParams);
        box.setContentDescription(tr("Coach K column, AI-generated and unverified. ",
                "Coach-K-Kolumne, KI-generiert und ungeprüft. ") + reply);
        revealSettle(box);
        return box;
    }

    /** Coachk6 pin: EN is the safeguards constant verbatim, DE
     *  its translation -- the reply foot was EN in the DE frame. */
    static String aiLabelText(boolean german) {
        return german
                ? "Coach K (KI) — KI-generiert und ungeprüft. Prüfe sie gegen "
                + "die aufgezeichneten Belege, bevor du darauf handelst."
                : CoachSafeguards.AI_LABEL;
    }

    /** The step after a column lands, so the reply is never a dead end. */
    private TextView revisionNextStep() {
        TextView next = text(a, tr("Next: write your revision in step 3 below, then file it as evidence.",
                "Weiter: Schreibe deine Revision in Schritt 3 unten und lege sie als Beleg ab."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        next.setTag("coach-revision-next-step");
        return next;
    }

    private TextView passageText(String value) {
        TextView passage = new TextView(a);
        passage.setText(value);
        passage.setTextSize(stepped(a, PASSAGE_SP));
        passage.setTag("coach-reply-passage");
        passage.setTextColor(TrequoTheme.TEXT);
        passage.setTypeface(TrequoType.body(a));
        passage.setLineSpacing(0, READING_LEADING);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = PremiumUi.dp(a, LABEL_GAP_DP);
        passage.setLayoutParams(pp);
        return passage;
    }

    /**
     * The Socratic thread (12 Dec 2026), three stages on one card:
     * 1 GUIDED worked example of the reasoning move (fades as filed
     * revisions grow), 2 TRY OWN attempt then revision, unaided,
     * 3 FEEDBACK: the challenge above, then filing the revision as
     * competency evidence with the deterministic rubric + self-rating.
     * Works offline/unconfigured: boxes save locally, labelled; only the
     * challenge needs the endpoint. No assessor call is wired yet, so no
     * AI score is shown or stored.
     */
    /** The four moves (Cue, Claim, Rival, Settling evidence) each get a small label over their line; other lines stay prose. */
    private void addWorkedExample(LinearLayout card, String example) {
        String[] labels = {"Cue", "Claim", "Rival", "Settling evidence"};
        for (String line : example.split("\n")) {
            String label = null;
            for (String l : labels) if (line.startsWith(l + ":")) label = l;
            if (label == null) {
                if (!line.trim().isEmpty()) {
                    TextView prose = text(a, line,
                            TrequoTheme.TEXT_BODY,
                            TrequoTheme.TEXT_SECONDARY, false);
                    prose.setTag("coach-worked-prose");
                    card.addView(prose);
                }
                continue;
            }
            TextView tag = TrequoUi.text(a, workedLabel(label), TrequoTheme.TEXT_LABEL, labelInk(), true);
            // Coachk15/16: each move hangs under its label
            // at the family's one entry rhythm.
            tag.setPadding(0, PremiumUi.dp(a, ENTRY_TOP_DP), 0,
                    PremiumUi.dp(a, LABEL_GAP_DP));
            tag.setTag("coach-worked-label");
            card.addView(tag);
            TextView move = text(a,
                    line.substring(label.length() + 1).trim(),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, false);
            move.setTag("coach-worked-move");
            card.addView(move);
        }
    }

    /** Worked-example move labels in the app language (coachk6);
     *  the stored example text itself is unchanged. */
    private String workedLabel(String label) {
        switch (label) {
            case "Cue": return tr("Cue", "Hinweis");
            case "Claim": return tr("Claim", "Behauptung");
            case "Rival": return tr("Rival", "Gegenlesart");
            default: return tr("Settling evidence", "Entscheidender Beleg");
        }
    }

    private void paintThread() {
        LinearLayout card = wallBlock();
        card.setTag("coach-thread-room");
        card.addView(exhibitHead(tr("The thread", "Der Faden"),
                "coach-exhibit-thread"));
        if (thread.unreadableSavedThread) {
            TextView unreadable = text(a, tr("Your saved thread for this moment could not be read, so this "
                            + "visit starts fresh. Saving an attempt or revision will replace "
                            + "the unreadable copy.",
                            "Dein gespeicherter Faden zu diesem Moment konnte nicht gelesen "
                            + "werden, also beginnt dieser Besuch neu. Ein gespeicherter Versuch "
                            + "oder eine Revision ersetzt die unlesbare Kopie."),
                    TrequoTheme.TEXT_BODY, TrequoTheme.WARNING, false);
            unreadable.setTag("coach-thread-unreadable");
            card.addView(unreadable);
        }
        addStage(card, tr("01 · Guided — worked example",
                "01 · Geführt — durchgearbeitetes Beispiel"),
                "coach-stage-01");
        addWorkedExample(card, threadStore.workedExample());

        addStage(card, tr("02 · Try your own — attempt first, unaided",
                "02 · Selbst versuchen — erst der Versuch, ohne Hilfe"),
                "coach-stage-02");
        final EditText attempt = plaqueField(edit(a, tr(
                "Your attempt: cue → claim → rival → what would change it…",
                "Dein Versuch: Hinweis → Behauptung → Gegenlesart → was sie ändern würde…"),
                restoredDraft(draftOf("attempt", contextKey),
                        thread.attempt), 3));
        attempt.setTag("coach-attempt-field");
        watchDraft(attempt, draftKey("attempt", contextKey));
        attempt.setContentDescription(attempt.getContext().getString(R.string.cd_your_attempt));
        card.addView(attempt);
        Button saveAttempt = plaqueButton(button(a,
                tr("Save attempt", "Versuch speichern"), false, () -> {
            String written = attempt.getText().toString().trim();
            if (written.isEmpty()) {
                // Never toast "saved" over an empty box (or wipe a saved attempt).
                PremiumUi.toast(a, tr("Write your attempt first.", "Schreibe zuerst deinen Versuch."));
                TrequoA11y.announce(attempt, tr("Write your attempt first; nothing was saved.", "Schreibe zuerst deinen Versuch; nichts wurde gespeichert."));
                attempt.requestFocus();
                return;
            }
            thread.attempt = written;
            clearDraft(draftKey("attempt", contextKey));
            thread.attemptAtMillis = System.currentTimeMillis();
            threadStore.save(thread);
            threadStore.append(thread, "user", "attempt", thread.attempt, thread.attemptAtMillis);
            PremiumUi.toast(a, tr("Attempt saved on this device.", "Versuch auf diesem Gerät gespeichert."));
            TrequoA11y.announce(attempt, tr("Attempt saved on this device. Next: ask Coach K "
                    + "above, then revise in step 3 below.",
                    "Versuch auf diesem Gerät gespeichert. Weiter: Frage Coach K "
                    + "oben und revidiere dann in Schritt 3 unten."));
        }), false);
        saveAttempt.setTag("coach-save-attempt");
        saveAttempt.setContentDescription(tr("Save attempt",
                "Versuch speichern"));
        card.addView(saveAttempt);

        if (thread.messages.isEmpty()) {
            TextView noThread = text(a, tr("No thread yet — your attempt above is step one, and it saves "
                            + "on this device even without Coach K set up.",
                            "Noch kein Faden — dein Versuch oben ist Schritt eins, und er speichert "
                            + "auf diesem Gerät, auch ohne eingerichtetes Coach K."),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            noThread.setTag("coach-thread-empty");
            card.addView(noThread);
        } else {
            // Consecutive duplicates collapse to one row + copy count (display
            // only; the saved thread is never rewritten to tidy the screen).
            java.util.List<CoachKThreadStore.DisplayMessage> rows = CoachKThreadStore.displayMessages(thread);
            int shown = Math.min(6, rows.size()), saved = thread.messages.size();
            TextView threadCount = text(a, a.getResources().getQuantityString(R.plurals.coachk_thread_saved_messages, saved, saved), TrequoTheme.TEXT_LABEL, labelInk(), true);
            threadCount.setTag("coach-thread-count");
            card.addView(threadCount);
            if (shown < rows.size()) {
                TextView latest = text(a, a.getResources().getQuantityString(R.plurals.coachk_thread_latest_entries, rows.size(), shown, rows.size()), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                latest.setTag("coach-thread-latest");
                card.addView(latest);
            }
            if (rows.size() < saved) {
                TextView duplicates = text(a, a.getString(R.string.coachk_thread_duplicates_note), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
                duplicates.setTag("coach-thread-duplicates");
                card.addView(duplicates);
            }
            for (int i = Math.max(0, rows.size() - 6); i < rows.size(); i++) {
                CoachKThreadStore.DisplayMessage row = rows.get(i);
                CoachKThreadStore.Message m = row.message;
                String line = a.getString(R.string.coachk_thread_row, a.getString("assistant".equals(m.role) ? R.string.coachk_thread_role_coach : R.string.coachk_thread_role_you), m.kind, m.text);
                if (row.repeats > 1) line = a.getString(R.string.coachk_thread_row_repeated, line, a.getResources().getQuantityString(R.plurals.coachk_thread_duplicate_copies, row.repeats, row.repeats));
                // Coachk8: thread history was a caption-size text
                // wall under the attempt field. Each message is
                // its own hairline plaque entry at body size now;
                // same rows, order, collapse and copy.
                LinearLayout entry = new LinearLayout(a);
                entry.setOrientation(LinearLayout.VERTICAL);
                entry.setPadding(0, PremiumUi.dp(a, LABEL_GAP_DP), 0,
                        PremiumUi.dp(a, LABEL_GAP_DP));
                entry.setTag("coach-thread-entry");
                // Coachk15: the hairline the coachk8 comment
                // promised -- each message hangs under its own
                // rule, like a memory entry, never one run-on
                // column of voices.
                View entryRule = new View(a);
                entryRule.setBackgroundColor(ruleInk());
                LinearLayout.LayoutParams entryRuleParams =
                        new LinearLayout.LayoutParams(-1,
                                Math.max(1, PremiumUi.dp(a, HAIRLINE_DP)));
                entryRuleParams.topMargin =
                        PremiumUi.dp(a, ENTRY_TOP_DP);
                entryRuleParams.bottomMargin = PremiumUi.dp(a, ITEM_GAP_DP);
                entry.addView(entryRule, entryRuleParams);
                entry.addView(text(a, line, TrequoTheme.TEXT_BODY,
                        TrequoTheme.TEXT_SECONDARY, false));
                entry.setContentDescription(line);
                card.addView(entry);
            }
        }

        addStage(card, tr("03 · Feedback — revise after the challenge, then file it",
                "03 · Rückmeldung — nach der Herausforderung revidieren, dann ablegen"),
                "coach-stage-03");
        final EditText revision = plaqueField(edit(a, tr(
                "Your revision after Coach K's challenge…",
                "Deine Revision nach Coach Ks Herausforderung…"),
                restoredDraft(draftOf("revision", contextKey),
                        thread.revision), 3));
        revision.setTag("coach-revision-field");
        watchDraft(revision, draftKey("revision", contextKey));
        revision.setContentDescription(revision.getContext().getString(R.string.cd_your_revision));
        card.addView(revision);
        final int[] rating = {thread.selfRating};
        final Button ratingButton = plaqueButton(
                button(a, ratingLabel(rating[0]), false, () -> {
        }), false);
        ratingButton.setTag("coach-self-rating");
        ratingButton.setContentDescription(ratingLabel(rating[0]));
        ratingButton.setOnClickListener(v -> {
            // 0 (unrated) → 1 → … → 5 → back to unrated, never 5 → 1.
            rating[0] = CoachKThreadStore.nextSelfRating(rating[0]);
            ratingButton.setText(ratingLabel(rating[0]));
            ratingButton.setContentDescription(
                    ratingLabel(rating[0]));
            TrequoA11y.announce(ratingButton, ratingLabel(rating[0]));
        });
        card.addView(ratingButton);
        final TextView filed = TrequoA11y.liveRegion(
                text(a, "", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        filed.setTag("coach-filed-next");
        // Coachk14: gold once per room -- room 01's gold row
        // is Challenge me above; filing stays a full plaque
        // row, quiet, same handler and words.
        // Coachk20: quiet row -- room 01's one gold is
        // the challenge commit, never two golds one wall.
        Button fileRow = plaqueButton(button(a, tr("File revision as evidence",
                "Revision als Beleg ablegen"), false, () -> {
            thread.revision = revision.getText().toString().trim();
            if (thread.revision.isEmpty()) {
                PremiumUi.toast(a, tr("Write a revision first.", "Schreibe zuerst eine Revision."));
                TrequoA11y.announce(revision, tr("Write a revision first; nothing was filed.", "Schreibe zuerst eine Revision; nichts wurde abgelegt."));
                revision.requestFocus();
                return;
            }
            String filingKey = thread.revision + "|" + rating[0];
            if (filingKey.equals(filedRevisionKey)) {
                PremiumUi.toast(a, tr("Already filed — edit the revision to file a new version.", "Schon abgelegt — bearbeite die Revision, um eine neue Version abzulegen."));
                TrequoA11y.announce(revision, tr("This revision is already filed. "
                        + "Edit it to file a new version.",
                        "Diese Revision ist schon abgelegt. "
                        + "Bearbeite sie, um eine neue Version abzulegen."));
                return;
            }
            thread.revisionAtMillis = System.currentTimeMillis();
            clearDraft(draftKey("revision", contextKey));
            thread.selfRating = rating[0];
            threadStore.save(thread);
            threadStore.append(thread, "user", "revision", thread.revision, thread.revisionAtMillis);
            CoachKThreadStore.Evidence row = threadStore.fileRevision(thread, thread.revisionAtMillis);
            if (row != null) filedRevisionKey = filingKey;
            filed.setText(a.getString(R.string.lint_a_coachk_filed_next,
                    a.getString(R.string.ui_three_parts,
                    CoachKThreadStore.rubricFor(thread.revision).label(),
                    rating[0] > 0 ? a.getString(R.string.coachk_filed_self_rating, rating[0])
                            : a.getString(R.string.coachk_filed_no_rating),
                    row == null ? "" : a.getResources().getQuantityString(R.plurals.coachk_filed_evidence,
                            threadStore.evidence().size(), threadStore.evidence().size()))));
        }), false);
        fileRow.setTag("coach-file-revision");
        fileRow.setContentDescription(tr("File revision as evidence",
                "Revision als Beleg ablegen"));
        card.addView(fileRow);
        card.addView(filed);
        Button rememberRow = plaqueButton(button(a, tr(
                "Remember this conclusion (verbatim)",
                "Diese Schlussfolgerung merken (wortwörtlich)"), false, () -> {
            String conclusion = revision.getText().toString().trim();
            if (conclusion.isEmpty()) conclusion = attempt.getText().toString().trim();
            if (conclusion.isEmpty()) {
                PremiumUi.toast(a, tr("Write a revision or attempt first.", "Schreibe zuerst eine Revision oder einen Versuch."));
                TrequoA11y.announce(revision, tr(
                        "Write a revision or attempt first; nothing was remembered.",
                        "Schreibe zuerst eine Revision oder einen Versuch; nichts wurde gemerkt."));
                revision.requestFocus();
                return;
            }
            threadStore.remember(conclusion, tr("saved by you from ", "von dir gespeichert aus ") + context.title,
                    System.currentTimeMillis());
            ActivityStage.banner(a, tr("Saved under \u201cWhat Coach K remembers\u201d below — editable and deletable there.", "Gespeichert unter \u201eWas Coach K sich merkt\u201c unten — dort bearbeitbar und löschbar."));
            reopenSection = "What Coach K remembers";
            paint();
        }), false);
        rememberRow.setTag("coach-remember-row");
        rememberRow.setContentDescription(tr(
                "Remember this conclusion (verbatim)",
                "Diese Schlussfolgerung merken (wortwörtlich)"));
        card.addView(rememberRow);
        if (onTestMe != null) {
            Button testMeRow = plaqueButton(button(a, tr(
                    "Test me on it → Decision Trainer",
                    "Prüfe mich dazu → Entscheidungstrainer"), false, onTestMe), false);
            testMeRow.setTag("coach-test-me-row");
            testMeRow.setContentDescription(tr(
                    "Test me on it, Decision Trainer",
                    "Prüfe mich dazu, Entscheidungstrainer"));
            card.addView(testMeRow);
        }
        addToRoom(card);
    }

    private String ratingLabel(int rating) {
        return rating <= 0 ? a.getString(R.string.coachk_self_rating_unrated)
                : a.getResources().getQuantityString(
                        R.plurals.coachk_self_rating_value, rating, rating);
    }

    /**
     * "What Coach K remembers": verbatim learner-saved entries plus weak
     * axes counted from filed revisions only. Visible, editable, deletable.
     * Sent to Coach K only while share-notes consent is on (MainActivity);
     * the card says which state it is in.
     */
    private void paintMemory() {
        LinearLayout card = wallBlock();
        card.setTag("coach-memory-room");
        card.addView(exhibitHead(
                exhibitCaption(AppLanguage.german(a), 3),
                "coach-exhibit-memory"));
        boolean sharing = "1".equals(kv.get(ProfileHub.COACH_SHARE_KEY, "0"));
        TextView sharingLine = text(a, sharing
                        ? tr("Sharing is ON: these entries are included in what is sent to Coach K. Turn sharing off below to stop that.",
                                "Teilen ist AN: Diese Einträge werden an Coach K gesendet. Schalte das Teilen unten aus, um das zu stoppen.")
                        : tr("Sharing is OFF: these entries stay on this device and are not sent to Coach K.",
                                "Teilen ist AUS: Diese Einträge bleiben auf diesem Gerät und werden nicht an Coach K gesendet."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        sharingLine.setTag("coach-memory-sharing");
        card.addView(sharingLine);
        java.util.List<CoachKThreadStore.MemoryEntry> entries = threadStore.memory();
        java.util.List<String> weak = threadStore.weakAxes();
        if (entries.isEmpty() && weak.isEmpty()) {
            TextView memoryEmpty = text(a, tr("Nothing remembered yet. Save a conclusion from the thread above and it "
                            + "appears here verbatim — Coach K never adds memories by itself.",
                            "Noch nichts gemerkt. Speichere eine Schlussfolgerung aus dem Faden oben, "
                            + "dann erscheint sie hier wortwörtlich — Coach K fügt nie selbst Erinnerungen hinzu."),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            memoryEmpty.setTag("coach-memory-empty");
            card.addView(memoryEmpty);
        }
        for (String axis : weak) {
            TextView weakLine = text(a, tr("Often missing in filed revisions: ",
                    "Oft fehlend in abgelegten Revisionen: ") + axis,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            weakLine.setTag("coach-memory-weak-axis");
            card.addView(weakLine);
        }
        for (CoachKThreadStore.MemoryEntry entry : entries) {
            // Each memory its own plaque entry under a hairline.
            View entryRule = new View(a);
            entryRule.setBackgroundColor(ruleInk());
            LinearLayout.LayoutParams erp = new LinearLayout.LayoutParams(-1,
                    Math.max(1, PremiumUi.dp(a, HAIRLINE_DP)));
            erp.topMargin = PremiumUi.dp(a, ENTRY_TOP_DP);
            erp.bottomMargin = PremiumUi.dp(a, ITEM_GAP_DP);
            card.addView(entryRule, erp);
            // Coachk16: remembered words stand in the same
            // reading voice as the reply passage.
            TextView quote = text(a, "\u201c" + entry.text + "\u201d",
                    stepped(a, PASSAGE_SP), TrequoTheme.TEXT, false);
            quote.setTypeface(TrequoType.headlineUpright(a));
            quote.setLineSpacing(0, READING_LEADING);
            quote.setTag("coach-memory-quote");
            card.addView(quote);
            TextView source = text(a, entry.source,
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            source.setTag("coach-memory-source");
            card.addView(source);
            final String entryId = entry.id;
            final EditText editBox = plaqueField(edit(a,
                    tr("Edit this memory…", "Diese Erinnerung bearbeiten…"),
                    restoredDraft(draftOf("memory", entryId),
                            entry.text), 2));
            watchDraft(editBox, draftKey("memory", entryId));
            // Several memories mean several identical "Save edit" / "Delete"
            // stops; name the entry in each label so TalkBack can tell them apart.
            final String snippet = entry.text.length() > 40
                    ? entry.text.substring(0, 40) + "…" : entry.text;
            editBox.setTag("coach-memory-edit");
            editBox.setContentDescription(tr("Edit memory: ", "Erinnerung bearbeiten: ") + snippet);
            card.addView(editBox);
            final String id = entryId;
            Button saveEdit = plaqueButton(button(a,
                    tr("Save edit", "Änderung speichern"), false, () -> {
                if (threadStore.editMemory(id, editBox.getText().toString())) {
                    clearDraft(draftKey("memory", id));
                    ActivityStage.banner(a, tr("Memory updated.", "Erinnerung aktualisiert."));
                    reopenSection = "What Coach K remembers";
                    paint();
                } else {
                    PremiumUi.toast(a, tr("Memory cannot be empty — delete it instead.", "Eine Erinnerung kann nicht leer sein — lösche sie stattdessen."));
                    TrequoA11y.announce(editBox, tr(
                            "Memory cannot be empty. Delete it instead, or write the edit.",
                            "Eine Erinnerung kann nicht leer sein. Lösche sie stattdessen oder schreibe die Änderung."));
                    editBox.requestFocus();
                }
            }), false);
            saveEdit.setTag("coach-memory-save");
            saveEdit.setContentDescription(tr("Save edit to memory: ", "Änderung an Erinnerung speichern: ") + snippet);
            card.addView(saveEdit);
            Button deleteMemory = plaqueButton(button(a,
                    tr("Delete this memory", "Diese Erinnerung löschen"), false, () ->
                // Destructive, no undo (route audit (b) slice 7): confirm
                // first, naming the memory that goes.
                ActivityStage.confirmSheetDestructive(a,
                        tr("Delete this memory?", "Diese Erinnerung löschen?"),
                        "\u201c" + entry.text + tr("\u201d will be removed from what Coach K "
                                + "remembers on this device. This cannot be undone.",
                                "\u201c wird aus dem entfernt, was Coach K sich auf "
                                + "diesem Gerät merkt. Das kann nicht rückgängig gemacht werden."),
                        tr("Delete", "Löschen"), tr("Keep memory", "Erinnerung behalten"), () -> {
                            threadStore.deleteMemory(id);
                            clearDraft(draftKey("memory", id));
                            ActivityStage.banner(a, tr("Memory deleted.", "Erinnerung gelöscht."));
                            reopenSection = "What Coach K remembers";
                            paint();
                        })), false);
            deleteMemory.setTag("coach-memory-delete");
            deleteMemory.setContentDescription(tr("Delete memory: ", "Erinnerung löschen: ") + snippet);
            card.addView(deleteMemory);
        }
        addToRoom(card);
    }

    /** The deterministic reading: computed from stored evidence, shown whether Coach K is set up or not. */
    private void paintDeterministicReading() {
        if (snapshot == null) {
            // The section subtitle promises the plain reading; say why it is
            // absent instead of leaving a silent gap under the memories.
            // Coachk6: inside its plaque room, never a loose paragraph.
            LinearLayout absent = wallBlock();
            absent.setTag("coach-evidence-room");
            // Coachk14: the board keeps its exhibit head and
            // hang whether loaded or not -- never the family's
            // one headless block under room 03's threshold.
            absent.addView(exhibitHead(
                    tr("What the board knows.", "Was die Tafel weiß."),
                    "coach-exhibit-board"));
            TextView absentBody = text(a, tr("The plain reading from your records is not loaded on this "
                            + "visit. Your saved conclusions above still stand; filing a "
                            + "revision in the thread adds to the evidence it reads.",
                            "Die schlichte Lesart aus deinen Aufzeichnungen ist bei diesem "
                            + "Besuch nicht geladen. Deine gespeicherten Schlussfolgerungen oben "
                            + "gelten weiter; eine Revision im Faden ergänzt die Belege, die sie liest."),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            absentBody.setTag("coach-board-absent");
            absent.addView(absentBody);
            addToRoom(absent);
            return;
        }
        LinearLayout board = wallBlock();
        board.setTag("coach-evidence-room");
        board.addView(exhibitHead(
                tr("What the board knows.", "Was die Tafel weiß."),
                "coach-exhibit-board"));
        TextView boardCaption = text(a, tr("Computed from records. No model wrote this.",
                "Aus Aufzeichnungen berechnet. Kein Modell hat das geschrieben."),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        boardCaption.setTag("coach-board-caption");
        board.addView(boardCaption);
        // Coachk6: the intelligence board paints inside the evidence
        // plaque room -- it was appended loose under it, the last
        // unframed surface in section 03.
        board.addView(new CoachIntelligenceView(a, snapshot,
                snapshot.environment.isEmpty() ? CoachIntelligenceEvidence.ENV_HOME : snapshot.environment));
        addToRoom(board);
    }

    /** Connect panel: endpoint first, token only when the host supplies access, sharing toggle as before. */
    private void paintConnect() {
        // Plaque room, never the boxed CompactSection; title in
        // the app language, not DE in the EN frame (coachk3).
        LinearLayout connect = wallBlock();
        connect.setTag("coachk-setup-room");
        connect.addView(exhibitHead(
                exhibitCaption(AppLanguage.german(a), 4),
                "coach-exhibit-connect"));
        TextView connectState = text(a, configured()
                ? tr("Endpoint saved · edit below", "Endpunkt gespeichert · unten bearbeiten")
                : tr("Add your tutor endpoint", "Tutor-Endpunkt hinzufügen"),
                TrequoTheme.TEXT_LABEL, labelInk(), true);
        connectState.setTag("coachk-connect-state");
        connect.addView(connectState);
        // Coachk16: wall text at wall ink -- connect and
        // disclosure copy is not dimmed small print.
        TextView connectNeed = text(a, tr("Coach K needs your own HTTPS tutor endpoint. "
                + "The app contains no API key.",
                "Coach K braucht deinen eigenen HTTPS-Tutor-Endpunkt. "
                + "Die App enthält keinen API-Schlüssel."),
                TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false);
        connectNeed.setTag("coachk-connect-need");
        connect.addView(connectNeed);
        // Setup guidance + diagnosis: which step is missing, in plain words,
        // before anything is sent. Token value is never shown.
        TextView diagnostic = text(a, a.getString(setupMessageRes(setupState())),
                TrequoTheme.TEXT_BODY, configured()
                        ? TrequoTheme.TEXT_SECONDARY
                        : TrequoTheme.WARNING, false);
        diagnostic.setTag("coachk-setup-diagnostic");
        diagnostic.setContentDescription(diagnostic.getText().toString());
        connect.addView(diagnostic);
        TextView steps = text(a, a.getString(R.string.coachk_setup_steps),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        steps.setTag("coachk-setup-steps");
        connect.addView(steps);
        final EditText endpoint = plaqueField(edit(a,
                tr("HTTPS endpoint, e.g. https://your-app.vercel.app/api/tutor",
                        "HTTPS-Endpunkt, z. B. https://your-app.vercel.app/api/tutor"),
                kv.get("coach.endpoint", ""), 1));
        endpoint.setTag("coachk-endpoint-field");
        endpoint.setContentDescription(endpoint.getContext().getString(R.string.cd_coach_k_endpoint));
        // Coachk15/25: one touch floor for every field/row
        // in the family -- endpoint/token stood at 48
        // under plaque rows; both stand at 64 now.
        endpoint.setMinHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
        endpoint.setMinimumHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
        connect.addView(endpoint);
        final EditText token;
        if (tokens != null) {
            token = plaqueField(edit(a, tr("Token (optional, encrypted)",
                        "Token (optional, verschlüsselt)"), "", 1));
            token.setTag("coachk-token-field");
            token.setContentDescription(token.getContext().getString(R.string.cd_coach_k_token));
            token.setInputType(129);
            token.setMinHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
            token.setMinimumHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
            try {
                token.setText(tokens.get());
            } catch (Exception e) {
                TextView tokenError = text(a, tr("The saved Coach K token could not be opened. Please enter it again below, then tap Save Coach K settings.",
                        "Das gespeicherte Coach-K-Token konnte nicht ge\u00f6ffnet werden. Gib es unten erneut ein und tippe dann auf Coach-K-Einstellungen speichern."),
                        TrequoTheme.TEXT_BODY, TrequoTheme.ERROR, false);
                tokenError.setTag("coachk-token-error");
                connect.addView(tokenError);
            }
            connect.addView(token);
        } else {
            token = null;
            TextView tokenManaged = text(a, tr("Token: managed in Profile › Coach K settings.",
                    "Token: wird in Profil › Coach-K-Einstellungen verwaltet."),
                    TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
            tokenManaged.setTag("coachk-token-managed");
            connect.addView(tokenManaged);
        }
        android.widget.Button saveSettings = plaqueButton(button(a,
                tr("Save Coach K settings", "Coach-K-Einstellungen speichern"),
                true, () -> {
            try {
                String entered = endpoint.getText().toString().trim();
                CoachApi.Setup enteredState = CoachApi.setupState(entered,
                        token == null ? "" : token.getText().toString(), "");
                if (enteredState == CoachApi.Setup.INVALID_ENDPOINT) {
                    ActivityStage.banner(a, a.getString(R.string.coachk_setup_invalid_toast));
                    TrequoA11y.announce(endpoint,
                            a.getString(R.string.coachk_setup_invalid_toast));
                    endpoint.requestFocus();
                    return;
                }
                kv.put("coach.endpoint", entered);
                if (tokens != null && token != null) tokens.put(token.getText().toString());
                ActivityStage.banner(a, entered.isEmpty() ? a.getString(R.string.coachk_setup_cleared_toast)
                        : tr("Coach K settings saved.", "Coach-K-Einstellungen gespeichert."));
                reopenSection = "Set up Coach K";
                paint();
            } catch (Exception e) {
                ActivityStage.banner(a, tr("Coach K settings could not be saved: ",
                        "Coach-K-Einstellungen konnten nicht gespeichert werden: ") + e.getMessage());
                TrequoA11y.announce(endpoint, tr(
                        "Coach K settings could not be saved. Check the endpoint, then tap Save again.",
                        "Coach-K-Einstellungen konnten nicht gespeichert werden. Pr\u00fcfe den Endpunkt und tippe erneut auf Speichern."));
            }
        }), true);
        saveSettings.setTag("coach-save-settings");
        saveSettings.setMinHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
        saveSettings.setMinimumHeight(PremiumUi.dp(a, TOUCH_FLOOR_DP));
        saveSettings.setContentDescription(saveSettings.getContext().getString(R.string.cd_save_coach_k_settings));
        connect.addView(saveSettings);
        addToRoom(connect);

        // Coachk5 whole-family: sharing + disclosure were loose
        // secondaryButton rows and an EN-only text wall under the
        // setup room. Same toggle, same disclosure facts, now one
        // plaque room with plaque rows and DE copy; gold stays on
        // Save above, never on footnotes.
        LinearLayout disclosure = wallBlock();
        disclosure.setTag("coachk-disclosure-room");
        disclosure.addView(exhibitHead(tr(
                "What Coach K sees", "Was Coach K sieht"),
                "coach-exhibit-disclosure"));
        final android.widget.Button shareToggle = plaqueButton(
                button(a, shareLabel(), false, () -> { }), false);
        shareToggle.setTag("coachk-share-toggle");
        shareToggle.setContentDescription(shareLabel());
        // Coachk23: sharing is a checked state, not only
        // ON/OFF words in a button label.
        TrequoA11y.checkableRole(shareToggle, false,
                () -> "1".equals(kv.get(ProfileHub.COACH_SHARE_KEY, "0")));
        shareToggle.setOnClickListener(v -> {
            boolean on = "1".equals(kv.get(ProfileHub.COACH_SHARE_KEY, "0"));
            kv.put(ProfileHub.COACH_SHARE_KEY, on ? "0" : "1");
            shareToggle.setText(shareLabel());
            shareToggle.setContentDescription(shareLabel());
            TrequoA11y.announce(shareToggle, shareLabel());
        });
        disclosure.addView(shareToggle);
        // Coachk13: disclosure as three labelled plaque
        // entries under one head -- always / only with
        // sharing / never -- same facts, no text wall.
        // Privacy copy stands open, never folded.
        final boolean german = AppLanguage.german(a);
        LinearLayout disc = new LinearLayout(a);
        disc.setOrientation(LinearLayout.VERTICAL);
        disc.setTag("coachk-disclosure-text");
        TextView discIntro = wallText(text(a,
                disclosureLine(german, 0),
                TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false));
        discIntro.setTag("coachk-disclosure-intro");
        disc.addView(discIntro);
        String[] discLabels = {
                tr("Always sent", "Immer gesendet"),
                tr("Only if you turn sharing on",
                        "Nur bei eingeschaltetem Teilen"),
                tr("Never sent", "Nie gesendet")};
        String[] discTags = {"coachk-disclosure-always",
                "coachk-disclosure-sharing",
                "coachk-disclosure-never"};
        for (int i = 0; i < 3; i++) {
            TextView entry = wallText(text(a,
                    disclosureLine(german, i + 1),
                    TrequoTheme.TEXT_BODY,
                    TrequoTheme.TEXT_SECONDARY, false));
            entry.setTag(discTags[i]);
            TextView discLabel = TrequoUi.text(a, discLabels[i],
                    TrequoTheme.TEXT_LABEL, labelInk(), true);
            discLabel.setTag(discTags[i] + "-label");
            // Coachk15: each disclosure entry hangs under its
            // label with space over it -- three boundaries,
            // never one run-on wall of small print.
            LinearLayout.LayoutParams discLabelParams =
                    new LinearLayout.LayoutParams(-1, -2);
            discLabelParams.topMargin =
                    PremiumUi.dp(a, ENTRY_TOP_DP);
            discLabelParams.bottomMargin = PremiumUi.dp(a, LABEL_GAP_DP);
            disc.addView(discLabel, discLabelParams);
            disc.addView(entry);
        }
        TextView warning = wallText(text(a,
                disclosureLine(german, 4),
                TrequoTheme.TEXT_BODY,
                TrequoTheme.TEXT_SECONDARY, false));
        warning.setTag("coachk-disclosure-warning");
        LinearLayout.LayoutParams warningParams =
                new LinearLayout.LayoutParams(-1, -2);
        warningParams.topMargin = PremiumUi.dp(a, ENTRY_TOP_DP);
        disc.addView(warning, warningParams);
        disclosure.addView(disc);
        addToRoom(disclosure);
    }

    private String shareLabel() {
        return "1".equals(kv.get(ProfileHub.COACH_SHARE_KEY, "0"))
                ? tr("Sharing with Coach K: ON — tap to stop.",
                        "Teilen mit Coach K: AN — tippen zum Stoppen.")
                : tr("Sharing with Coach K: OFF — tap to share.",
                        "Teilen mit Coach K: AUS — tippen zum Teilen.");
    }
}

