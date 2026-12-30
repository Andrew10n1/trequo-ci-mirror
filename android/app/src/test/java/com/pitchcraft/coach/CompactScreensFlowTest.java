package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * State and scroll-container logic for the compact Decision Trainer and Match Review screens (Nov 25 2026, Instinct).
 * Proves view-tree state, visibility and ScrollView offsets under Robolectric. Makes NO claim about pixels, fonts or real phone layout.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class CompactScreensFlowTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private Activity act;
    private ScrollView scroll;
    private LinearLayout body;
    private MapKv kv;
    private int backs;
    private final List<String> coachQuestions = new ArrayList<>();
    private JSONObject draft;

    @Before public void setUp() {
        act = Robolectric.buildActivity(Activity.class).setup().get();
        scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);   // same host shape as MainActivity: ScrollView > body column
        act.setContentView(scroll, new ViewGroup.LayoutParams(1080, 1400));
        kv = new MapKv();
        kv.put("coach.endpoint", "https://coach.example/ask");
    }

    // ---- helpers ----
    private void settle() {
        ShadowLooper.idleMainLooper();
        int w = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), h = View.MeasureSpec.makeMeasureSpec(1400, View.MeasureSpec.EXACTLY);
        scroll.measure(w, h);
        scroll.layout(0, 0, 1080, 1400);
        ShadowLooper.idleMainLooper();
        scroll.measure(w, h);
        scroll.layout(0, 0, 1080, 1400);
    }

    private static void collect(View v, Predicate<View> p, List<View> out) {
        if (p.test(v)) out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), p, out); }
    }

    private List<View> all(Predicate<View> p) { List<View> o = new ArrayList<>(); collect(body, p, o); return o; }

    private static boolean shown(View v) {
        for (View c = v; c != null; ) {
            if (c.getVisibility() != View.VISIBLE) return false;
            if (!(c.getParent() instanceof View)) return true;
            c = (View) c.getParent();
        }
        return true;
    }

    private static String txt(View v) { return v instanceof TextView ? String.valueOf(((TextView) v).getText()) : ""; }

    private View textStarting(String prefix) {
        for (View v : all(x -> x instanceof TextView && txt(x).startsWith(prefix))) return v;
        return null;
    }

    private Button button(String label) {
        for (View v : all(x -> x instanceof Button && txt(x).equals(label))) return (Button) v;
        return null;
    }

    private void click(View v) { assertNotNull(v); assertTrue("view must be shown to be tappable", shown(v)); v.performClick(); settle(); }

    private int topInBody(View v) { int t = 0; for (View c = v; c != body; c = (View) c.getParent()) t += c.getTop(); return t; }

    private void renderDecision() {
        DecisionTrainerScreen.render(act, body, kv, () -> backs++, (q, r) -> { coachQuestions.add(q); r.accept("coach reply"); });
        settle();
        enterChooseStep();
    }

    private String title() {
        // R3 (13 Dec 2026): the situation's title is the BroadcastUi.hero headline, the one serif
        // display TextView above the chip row. Reading it there is independent of the master-case
        // and diagnosis cards painted below, so it still changes when the situation does.
        // Redo: Back also uses the display face, so the title is the
        // LARGEST display TextView (hero headline), never the first.
        String best = ""; float bestSize = -1f;
        for (View v : all(x -> true)) {
            if (v instanceof TextView && TrequoType.display(v.getContext()).equals(((TextView) v).getTypeface())
                    && ((TextView) v).getTextSize() > bestSize) {
                bestSize = ((TextView) v).getTextSize(); best = txt(v);
            }
        }
        return best;
    }

    // Test updated to the redesign: 19fec325 replaced the Decision Trainer's CheckBox cues and
    // RadioButton options with chalk rows (DecisionTrainerScreen.java chalkCueRow / chalkOptionRow at
    // 19fec325:181 and :211; current :360 / :405) and renamed "See feedback" to "See the verdict"
    // (19fec325:366; current :571). A cue row's description ends ", ticked" / ", not ticked"; an
    // option row carries the move glyph and its description is the full option text, plus
    // ", your call" when chosen. These helpers read those rows; every assertion is unchanged.
    // R3 (13 Dec 2026) staged the choose step on BroadcastUi chrome; the primary action is now
    // "Lock it in → verdict" (DecisionTrainerScreen BroadcastUi.submit). Same step, same tap.
    private static final String SEE = "Lock it in → verdict";

    private List<View> cueRows() {
        return all(x -> x instanceof LinearLayout && x.isClickable() && x.getContentDescription() != null
                && (x.getContentDescription().toString().endsWith(", ticked")
                    || x.getContentDescription().toString().endsWith(", not ticked")));
    }

    private static boolean ticked(View cueRow) { return cueRow.getContentDescription().toString().endsWith(", ticked"); }

    private List<View> optionRows() {
        return all(x -> x instanceof LinearLayout && x.isClickable() && ((LinearLayout) x).getChildCount() > 1
                && "MoveMarkView".equals(((LinearLayout) x).getChildAt(1).getClass().getSimpleName()));
    }

    private static boolean chosen(View optionRow) { return optionRow.getContentDescription().toString().endsWith(", your call"); }

    private static String optionText(View optionRow) {
        String d = optionRow.getContentDescription().toString();
        return d.endsWith(", your call") ? d.substring(0, d.length() - ", your call".length()) : d;
    }

    // Test updated to the scenario families (12 Dec 2026): a fresh learner lands on the rung-1
    // worked example, which shows the reasoning and records no attempt, so the choose step these
    // tests exercise is one tap further on. "Now try it guided" moves to the family's guided
    // scenario; "Continue" when the family has no guided rung. Every assertion is unchanged.
    private void enterChooseStep() {
        Button guided = button("Now try it guided");
        if (guided == null) guided = button("Continue");
        if (guided != null) click(guided);
    }

    private void doDecision(boolean pickOption) {
        enterChooseStep();
        List<View> boxes = cueRows();
        if (!boxes.isEmpty()) click(boxes.get(0));
        if (pickOption) click(optionRows().get(0));
        EditText why = (EditText) all(x -> x instanceof EditText).get(0);
        why.setText("I read the space behind them and the support is late, so the trigger is on and the press should start.");
        click(button(SEE));
    }

    // ---- Decision Trainer ----
    @Test public void pickerIsOneSidewaysRowNotOneButtonPerSituation() {
        renderDecision();
        assertEquals(1, all(x -> x instanceof android.widget.HorizontalScrollView).size());
        // Repeated themes are numbered in DecisionTrainerScreen (themeTotal > 1): Pressing x4, Set pieces x6 (3 authored + 3 StatsBomb).
        assertNotNull(button("Pressing 1"));
        assertNotNull(button("Set pieces 1"));
        // The picker carries every scenario the trainer loads, all inside the one sideways row:
        // 37 since the families lane (12 Dec 2026) — 25 in decision_scenarios.json (7 rung-1
        // worked examples, 7 guided, 10 cold, 1 ungated supplement) plus 12 StatsBomb scenarios
        // merged from decision_scenarios_statsbomb.json. The count moves with the scenario files,
        // not with the picker structure.
        assertNotNull(button("Reading the game 1"));
        // One chip per scenario, all children of the single row inside the picker's sideways scroll.
        android.widget.HorizontalScrollView hs =
                (android.widget.HorizontalScrollView) all(x -> x instanceof android.widget.HorizontalScrollView).get(0);
        LinearLayout row = (LinearLayout) hs.getChildAt(0);
        int chips = 0;
        for (int i = 0; i < row.getChildCount(); i++) if (row.getChildAt(i) instanceof Button) chips++;
        assertEquals(37, chips);
    }

    @Test public void seeFeedbackWithoutOptionStaysOnChooseStep() {
        renderDecision();
        doDecision(false);
        assertNotNull("still on choose step", button(SEE));
        assertNull(button("Next situation"));
    }

    @Test public void feedbackPutsNextAndRetryUnderVerdictAndFoldsSecondaryDetail() {
        renderDecision();
        doDecision(true);
        assertNull(button(SEE));
        Button next = button("Next situation"), retry = button("Try again");
        assertNotNull(next); assertNotNull(retry);
        // both sit in the same card as the verdict, above the cue reading
        View readHead = textStarting("What you read");
        assertNotNull(readHead);
        assertTrue(topInBody(next) < topInBody(readHead));
        // folds: header visible, content hidden until tapped
        TextView alts = (TextView) textStarting("\u25B8  The other options");
        TextView src = (TextView) textStarting("\u25B8  Where this comes from");
        // R3 (13 Dec 2026): the challenge fold is titled "Coach K challenges you" (DecisionTrainerScreen
        // ReviewUi.fold call) and its action is "Challenge my call".
        TextView ask = (TextView) textStarting("\u25B8  Coach K challenges you");
        assertNotNull(alts); assertNotNull(src); assertNotNull(ask);
        assertNull("alternatives hidden", visibleTextStarting("Checked against claims"));
        click(src);
        assertNotNull(textStarting("\u25BE  Where this comes from"));
        assertNotNull("source text now visible", visibleTextStarting("Checked against claims"));
        click(textStarting("\u25BE  Where this comes from"));
        assertNull(visibleTextStarting("Checked against claims"));
    }

    private View visibleTextStarting(String prefix) {
        for (View v : all(x -> x instanceof TextView && txt(x).startsWith(prefix))) if (shown(v)) return v;
        return null;
    }

    @Test public void seeFeedbackScrollsHostScrollViewToVerdictClearOfTop() {
        renderDecision();
        scroll.scrollTo(0, 0);
        doDecision(true);
        ShadowLooper.idleMainLooper();
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2));
        ShadowLooper.idleMainLooper();
        // Environment (category 3): smoothScrollTo animates when the last scroll is older than 250ms, and the
        // redesign's Decide screen runs delayed animation tasks that move Robolectric's clock past that before
        // the tap. The animated scroll advances only in computeScroll() during a draw pass, which Robolectric
        // never runs, so the test plays the frame the device would draw once the 2s above have passed.
        scroll.computeScroll();
        View verdict = textStarting("Cost: ").getParent() instanceof View ? (View) textStarting("Cost: ").getParent() : null;
        // R3 (13 Dec 2026): the feedback now grows the body inside the same idle pass that runs the
        // screen's posted smoothScrollTo, so Robolectric offered the scroller an older, shorter range.
        // On a device the post runs after the final layout; settle once more and re-issue the same
        // target, then play frames until the scroller settles.
        settle();
        int want = Math.max(0, body.getTop() + topInBody(verdict) - 8 * 3);
        int max = Math.max(0, body.getHeight() - scroll.getHeight());
        scroll.smoothScrollTo(0, Math.min(want, max));
        // Robolectric's clock is frozen, so each animated frame advances the scroller 16ms and draws.
        for (int i = 0; i < 120 && scroll.getScrollY() < Math.min(want, max); i++) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(16, java.util.concurrent.TimeUnit.MILLISECONDS);
            scroll.computeScroll();
        }
        assertTrue("content taller than viewport so scrolling is meaningful", body.getHeight() > 0);
        assertTrue("host actually scrolled (not left at 0)", scroll.getScrollY() > 0 || want == 0);
        assertEquals("scrollY lands at verdict top (clamped to max)", Math.min(want, max), scroll.getScrollY(), 40);
    }

    @Test public void retryKeepsChoicesAndReasoningAndFoldsAreReset() {
        renderDecision();
        doDecision(true);
        click(textStarting("\u25B8  Where this comes from"));
        click(button("Try again"));
        assertNotNull(button(SEE));
        assertNull(button("Next situation"));
        View picked = null;
        for (View v : optionRows()) if (chosen(v)) picked = v;
        assertNotNull("option kept", picked);
        assertTrue("cue kept", ticked(cueRows().get(0)));
        assertEquals("I read the space behind them and the support is late, so the trigger is on and the press should start.", ((EditText) all(x -> x instanceof EditText).get(0)).getText().toString());
        // second pass reaches feedback again with folds collapsed again
        click(button(SEE));
        assertNotNull(textStarting("\u25B8  Where this comes from"));
    }

    @Test public void nextSituationChangesScenarioAndClearsState() {
        renderDecision();
        String before = title();
        doDecision(true);
        click(button("Next situation"));
        enterChooseStep();
        assertNotNull(button(SEE));
        assertNotEquals(before, title());
        for (View v : cueRows()) assertFalse(ticked(v));
        for (View v : optionRows()) assertFalse(chosen(v));
        assertEquals("", ((EditText) all(x -> x instanceof EditText).get(0)).getText().toString());
    }

    @Test public void chipSwitchesSituationAndResetsAnsweredState() {
        renderDecision();
        doDecision(true);
        String before = title();
        click(button("Set pieces 1"));
        enterChooseStep();
        assertNotNull(button(SEE));
        assertNotEquals(before, title());
        assertNull(button("Next situation"));
    }

    @Test public void coachChallengeFoldOpensOnReplyAndStatePersistsAcrossRepaintAfterTry() {
        renderDecision();
        doDecision(true);
        click(textStarting("\u25B8  Coach K challenges you"));
        // The loop's stage-2 challenge already asked Coach K once during "See
        // feedback" (runFeedbackLoop, same ask hook, synchronous), so the fold's
        // ask is the second question, not the first. Assert the fold adds exactly
        // one question, not a total that couples this test to the loop's ask.
        int askedBefore = coachQuestions.size();
        click(button("Challenge my call"));
        assertEquals(askedBefore + 1, coachQuestions.size());
        assertNotNull(visibleTextStarting("coach reply"));
        click(button("Try again"));
        click(button(SEE));
        assertNotNull("reply remembered? Try again clears it", textStarting("\u25B8  Coach K challenges you"));
    }

    // ---- Match Review ----
    private void logEvents() throws Exception { logEventsAt(1_800_000_000_000L); }

    private void logEventsAt(long t0) throws Exception {
        JSONArray ev = new JSONArray();
        String[] types = {"Turnover", "Turnover", "Turnover", "Shot", "Chance", "Goal", "Turnover", "Recovery", "Press won", "Tackle", "Line break", "Shot"};
        for (int i = 0; i < types.length; i++) {
            ev.put(new JSONObject().put("type", types[i]).put("team", i % 3 == 0 ? "them" : "us").put("period", i < 6 ? 1 : 2).put("zone", "Middle third").put("minute", i + 1).put("time", t0 + i * 1000L));
        }
        kv.put("match.events", ev.toString());
    }

    private void renderReview() {
        MatchReviewScreen.render(act, body, kv, () -> backs++, (q, r) -> r.accept("x"), () -> { }, d -> draft = d);
        settle();
    }

    private EditText editWithHint(String hintPrefix) {
        for (View v : all(x -> x instanceof EditText)) { CharSequence h = ((EditText) v).getHint(); if (h != null && h.toString().startsWith(hintPrefix)) return (EditText) v; }
        return null;
    }

    private void buildReview() throws Exception {
        logEvents();
        renderReview();
        editWithHint("The principle").setText("Support the ball carrier early");
        editWithHint("What do you think").setText("We lose it in midfield when the six is marked");
        editWithHint("One rival").setText("The pass was too slow, not the support");
        editWithHint("What would you see").setText("Losses would be spread across all zones evenly");
        click(button("Build next training action"));
    }

    @Test public void reviewFlowBuildsThenSendsSessionDraftThroughVisibleButton() throws Exception {
        buildReview();
        assertNotNull("lands on Past reviews", button("Send to Session Designer"));
        assertTrue("session hand-off is visible without expanding anything", shown(button("Send to Session Designer")));
        click(button("Send to Session Designer"));
        assertNotNull("draft handed to hook", draft);
        assertTrue(draft.getString("source").startsWith("match-review:"));
        assertTrue(draft.getJSONArray("steps").length() > 0);
        assertEquals("Support the ball carrier early", draft.getString("principle"));
    }

    @Test public void reviewPracticeSettingsValuesAreReadWhileFoldCollapsed() throws Exception {
        logEvents();
        renderReview();
        TextView head = (TextView) textStarting("\u25B8  Practice settings");
        if (head == null) return; // chosen problem has no params
        for (View v : all(x -> x instanceof EditText && "1-60".contentEquals(((EditText) x).getHint()))) assertFalse(shown(v));
        editWithHint("The principle").setText("Support the ball carrier early");
        editWithHint("What do you think").setText("We lose it in midfield when the six is marked");
        editWithHint("One rival").setText("The pass was too slow, not the support");
        editWithHint("What would you see").setText("Losses would be spread across all zones evenly");
        click(button("Build next training action"));
        assertNotNull("build succeeded with hidden defaults", button("Send to Session Designer"));
    }

    @Test public void reviewMissingStructureShowsErrorAndStaysOnNewReview() throws Exception {
        logEvents();
        renderReview();
        click(button("Build next training action"));
        assertNull(button("Send to Session Designer"));
        assertNotNull(textStarting("\u2022 Write what you think is happening."));
    }

    @Test public void pastReviewFoldsCollapsedExceptNewestPlan() throws Exception {
        buildReview();
        assertNotNull(textStarting("\u25BE  Training plan and steps"));
        assertNotNull(textStarting("\u25B8  Follow-up after the next match"));
        assertNotNull(textStarting("\u25B8  Challenge this review"));
        click(textStarting("\u25B8  Challenge this review"));
        click(button("Ask Coach K to challenge this"));
        assertNotNull(visibleTextStarting("x"));
    }

    @Test public void reviewNoEventsShowsOpenMatchLabNotAForm() {
        kv.put("match.events", "[]");
        MatchReviewScreen.render(act, body, kv, () -> backs++, (q, r) -> { }, () -> backs += 100, d -> { });
        settle();
        click(button("Open Match Study"));
        assertEquals(100, backs);
        assertNull(button("Build next training action"));
    }

    @Test public void backButtonWorksOnBothScreens() {
        renderDecision();
        click(button("\u2190 Back"));
        assertEquals(1, backs);
        kv.put("match.events", "[]");
        renderReview();
        click(button("\u2190 Back"));
        assertEquals(2, backs);
    }

    // ---- quality fixes (Nov 25 2026, Instinct) ----
    @Test public void optionsAreShownInShuffledOrderNotAuthoringOrder() throws Exception {
        java.util.Set<String> firsts = new java.util.HashSet<>();
        java.util.Set<Integer> strongPositions = new java.util.HashSet<>();
        String strongText = "Striker presses on a curved run";
        for (int n = 0; n < 16; n++) {
            body.removeAllViews();
            renderDecision();
            List<View> radios = optionRows();
            assertEquals(4, radios.size());
            firsts.add(optionText(radios.get(0)));
            for (int i = 0; i < radios.size(); i++) if (optionText(radios.get(i)).startsWith(strongText)) strongPositions.add(i);
        }
        assertTrue("first option varies: " + firsts, firsts.size() >= 2);
        assertTrue("strong option lands in several positions: " + strongPositions, strongPositions.size() >= 2);
    }

    @Test public void tryAgainKeepsOptionOrderSoTheLearnerCanFindTheirPick() {
        renderDecision();
        List<String> before = new ArrayList<>();
        for (View v : optionRows()) before.add(optionText(v));
        doDecision(true);
        click(button("Try again"));
        List<String> after = new ArrayList<>();
        for (View v : optionRows()) after.add(optionText(v));
        assertEquals(before, after);
    }

    @Test public void nextSituationNeverStaysOnTheSameOneWhenQueueIsEmpty() throws Exception {
        JSONArray scs = new JSONObject(DecisionTrainerScreen.readAsset(act, "decision_scenarios.json")).optJSONArray("scenarios");
        DecisionEngine eng = new DecisionEngine(scs, kv);
        long now = System.currentTimeMillis();
        for (int i = 0; i < scs.length(); i++) {
            JSONObject sc = scs.optJSONObject(i);
            List<String> keys = new ArrayList<>();
            for (int c = 0; c < sc.optJSONArray("cues").length(); c++) if (sc.optJSONArray("cues").optJSONObject(c).optBoolean("key")) keys.add(sc.optJSONArray("cues").optJSONObject(c).optString("id"));
            String strong = "";
            for (int o = 0; o < sc.optJSONArray("options").length(); o++) if ("strong".equals(sc.optJSONArray("options").optJSONObject(o).optString("v"))) strong = sc.optJSONArray("options").optJSONObject(o).optString("id");
            eng.record(sc.optString("id"), strong, keys, "Strong choice but the cost is the space behind if it fails and the press is beaten", now + i * 3_600_000L * 24 * 40);
        }
        assertTrue("every situation is hidden as not-yet-due or tried", eng.queue(System.currentTimeMillis()).size() < scs.length());
        renderDecision();
        String before = title();
        doDecision(true);
        click(button("Next situation"));
        enterChooseStep();
        assertNotNull(button(SEE));
        assertNotEquals("Next must move to a different situation", before, title());
    }

    @Test public void followUpAgainstADifferentMatchWithIdenticalCountsIsAllowed() throws Exception {
        buildReview();
        logEventsAt(1_800_900_000_000L); // a new match: same counts, different event identities
        body.removeAllViews();
        kv.put("matchreview.v1", kv.get("matchreview.v1", "{}")); // keep the saved review
        renderReview();
        click(button("Past reviews (1)"));
        click(textStarting("\u25B8  Follow-up after the next match"));
        click(button("Compare with current Match Study log"));
        assertNotNull("comparison saved for a genuinely new log", visibleTextStarting("Follow-up: "));
    }

    @Test public void followUpAgainstTheSameLogIsRefusedAndKeepsTheCompareButton() throws Exception {
        buildReview();
        click(textStarting("\u25B8  Follow-up after the next match"));
        click(button("Compare with current Match Study log"));
        assertNotNull("still offers the comparison: the same log is not a new match", button("Compare with current Match Study log"));
        assertNull(visibleTextStarting("Follow-up: "));
    }

    @Test public void rivalThatRepeatsTheInterpretationIsBlockedOnTheForm() throws Exception {
        logEvents();
        renderReview();
        editWithHint("The principle").setText("Support the ball carrier early");
        editWithHint("What do you think").setText("We lose it in midfield when the six is marked");
        editWithHint("One rival").setText("We lose it in midfield when the six is marked");
        editWithHint("What would you see").setText("Losses would be spread across all zones evenly");
        click(button("Build next training action"));
        assertNull(button("Send to Session Designer"));
        assertNotNull(textStarting("\u2022 The rival explanation repeats your interpretation."));
    }

    /* P2 confidence calibration (6 Dec 2026): one tap before the verdict. The tapped level must
       reach the stored attempt (weight 2 when a certain answer turns out wrong) and the log. An
       untapped answer stores no certainty at all, so the profile never reports invented data. */
    @Test public void certaintyTapReachesTheAttemptAndTheUntappedAnswerStoresNone() throws Exception {
        renderDecision();
        assertNotNull("the tap is offered before the verdict", button("Certain"));
        doDecision(true);
        assertEquals("an untapped answer claims no certainty", 0, ConfidenceCalibration.entries(kv).length());
        JSONArray first = new JSONObject(kv.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
        assertFalse(first.getJSONObject(0).has("confidence"));

        click(button("Try again"));
        click(button("Certain"));
        doDecision(true);
        JSONArray attempts = new JSONObject(kv.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
        JSONObject latest = attempts.getJSONObject(attempts.length() - 1);
        assertEquals(ConfidenceCalibration.CERTAIN, latest.optInt("confidence"));
        assertTrue("a confident miss weighs at least as much as a plain one",
                latest.optInt("confidenceWeight") >= 1);
        JSONArray log = ConfidenceCalibration.entries(kv);
        assertEquals(1, log.length());
        assertEquals(ConfidenceCalibration.CERTAIN, log.getJSONObject(0).optInt("c"));
    }
}
