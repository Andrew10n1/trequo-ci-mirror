package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Coach K Socratic thread first slice (12 Dec 2026): thread persistence,
 * mode-true normalisation, history cap, section parser honesty, memory
 * edit/delete, evidence filing, scaffold fade. Pure logic over a map store.
 * Robolectric runner required: org.json is the Android-framework copy here
 * (plain JUnit hits android.jar stubs — PR #6/#10 root cause).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachKThreadStoreTest {

    private static KeyValueStore mapStore() {
        return mapStore(new HashMap<>());
    }

    private static KeyValueStore mapStore(final Map<String, String> map) {
        return new KeyValueStore() {
            @Override public String get(String key, String fallback) {
                String value = map.get(key);
                return value == null ? fallback : value;
            }
            @Override public void put(String key, String value) { map.put(key, value); }
        };
    }

    @Test
    public void modeLabelEqualsModeSent() {
        assertEquals("challenger", CoachKThreadStore.normalizeMode("challenger"));
        assertEquals("analyst", CoachKThreadStore.normalizeMode(" Analyst "));
        assertEquals("game-model", CoachKThreadStore.normalizeMode("game-model"));
        assertEquals("session-designer", CoachKThreadStore.normalizeMode("session-designer"));
        // Unknown modes fall back to tutor, never to a label the proxy rejects.
        assertEquals("tutor", CoachKThreadStore.normalizeMode("wizard"));
        assertEquals("tutor", CoachKThreadStore.normalizeMode(""));
        assertEquals("tutor", CoachKThreadStore.normalizeMode(null));
    }

    @Test
    public void threadPersistsPerContextWithAttemptAndRevision() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.Thread thread = store.load("DECISION|Press trigger");
        thread.attempt = "Cue: winger received free. Claim: rest-defence narrow.";
        thread.attemptAtMillis = 1000L;
        thread.revision = "Revised after challenge.";
        thread.selfRating = 3;
        store.save(thread);
        store.append(thread, "user", "question", "Challenge my reasoning", 2000L);
        store.append(thread, "assistant", "challenge", "Counter-argument: ...", 3000L);

        CoachKThreadStore.Thread reloaded = store.load("DECISION|Press trigger");
        assertEquals(thread.attempt, reloaded.attempt);
        assertEquals("Revised after challenge.", reloaded.revision);
        assertEquals(3, reloaded.selfRating);
        assertEquals(2, reloaded.messages.size());
        assertEquals("assistant", reloaded.messages.get(1).role);
        assertEquals(3000L, reloaded.messages.get(1).atMillis);
        // A different context is a different thread.
        assertTrue(store.load("LESSON|Other").messages.isEmpty());
    }

    @Test
    public void historyCapsAtElevenPlusNewQuestion() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.Thread thread = store.load("FREE|Ask Coach K");
        for (int i = 0; i < 20; i++) {
            thread.messages.add(new CoachKThreadStore.Message(
                    i % 2 == 0 ? "user" : "assistant", "question", "m" + i, i));
        }
        List<String[]> history = CoachKThreadStore.historyForRequest(thread);
        assertEquals(CoachKThreadStore.MAX_HISTORY_MESSAGES - 1, history.size());
        assertEquals("m9", history.get(0)[1]);
        assertEquals("m19", history.get(history.size() - 1)[1]);
    }

    @Test
    public void requestBodySendsSystemHistoryThenQuestionWithinCap() throws Exception {
        java.util.List<String[]> history = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) history.add(new String[]{i % 2 == 0 ? "user" : "assistant", "h" + i});
        JSONObject body = CoachApi.requestBody("analyst", "ctx", "new question", false, history);
        JSONArray messages = body.getJSONArray("messages");
        assertEquals("analyst", body.getString("mode"));
        assertEquals(13, messages.length()); // system + 11 history + question
        assertEquals("system", messages.getJSONObject(0).getString("role"));
        assertEquals("h9", messages.getJSONObject(1).getString("content"));
        assertEquals("new question", messages.getJSONObject(12).getString("content"));
        // Legacy form unchanged: exactly [system, user].
        JSONObject legacy = CoachApi.requestBody("challenger", "ctx", "q", false);
        assertEquals(2, legacy.getJSONArray("messages").length());
        // Challenger system prompt asks for the four parseable sections.
        assertEquals(Boolean.TRUE, legacy.getJSONArray("messages").getJSONObject(0).getString("content")
                .contains("Counter-argument:"));
    }

    @Test
    public void structuredSectionsParseOnlyWhenReallyPresent() {
        String reply = "Counter-argument: The press was bait.\n"
                + "Evidence that would change it: Receptions stopping when the pivot stays.\n"
                + "Alternative: Width was created by their 10.\n"
                + "Settling question: What happened on the next three switches?";
        CoachKThreadStore.Sections parsed = CoachKThreadStore.parseSections(reply);
        assertTrue(parsed.structured);
        assertEquals(4, parsed.parts.size());
        assertEquals("Counter-argument", parsed.parts.get(0)[0]);
        assertEquals(Boolean.TRUE, parsed.parts.get(3)[1].contains("next three switches"));

        // Missing a heading: plain reply, structure never fabricated.
        CoachKThreadStore.Sections plain = CoachKThreadStore.parseSections(
                "Counter-argument: x. Alternative: y. Settling question: z?");
        assertFalse(plain.structured);
        assertEquals(Boolean.TRUE, plain.plain.startsWith("Counter-argument"));
        assertFalse(CoachKThreadStore.parseSections("Just a plain answer.").structured);
        assertFalse(CoachKThreadStore.parseSections("").structured);
    }

    @Test
    public void memoryIsVerbatimEditableDeletable() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.MemoryEntry entry = store.remember(
                "My conclusion: check the pivot before blaming width.", "saved by you", 100L);
        assertNotNull(entry);
        assertEquals(1, store.memory().size());
        assertEquals(Boolean.TRUE, store.memoryContext().contains("check the pivot before blaming width"));
        assertTrue(store.editMemory(entry.id, "Edited conclusion."));
        assertEquals("Edited conclusion.", store.memory().get(0).text);
        assertFalse(store.editMemory(entry.id, "  "));
        assertTrue(store.deleteMemory(entry.id));
        assertTrue(store.memory().isEmpty());
        assertEquals("", store.memoryContext());
    }

    @Test
    public void revisionFilesAsEvidenceWithDeterministicRubricAndSelfRating() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.Thread thread = store.load("DECISION|X");
        thread.revision = "I saw the cue when their winger received free three times; "
                + "the recorded count is evidence. The alternative is their 10 dragged our pivot; "
                + "if receptions stop when he stays, that would change my mind.";
        thread.selfRating = 4;
        CoachKThreadStore.Evidence row = store.fileRevision(thread, 5000L);
        assertNotNull(row);
        assertEquals(4, row.rubricScore);
        assertEquals(4, row.selfRating);
        assertEquals(1, store.evidence().size());
        assertEquals(Boolean.TRUE, CoachKThreadStore.rubricFor(thread.revision).label()
                .contains("not an AI grade"));
        // Empty revision files nothing.
        thread.revision = " ";
        assertNull(store.fileRevision(thread, 6000L));
        assertEquals(1, store.evidence().size());
    }

    @Test
    public void weakAxesComeOnlyFromFiledEvidence() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        assertTrue(store.weakAxes().isEmpty());
        CoachKThreadStore.Thread thread = store.load("DECISION|Y");
        thread.revision = "We were too narrow and it cost us.";
        store.fileRevision(thread, 1L);
        List<String> weak = store.weakAxes();
        assertFalse(weak.isEmpty());
        assertEquals(Boolean.TRUE, weak.toString().contains("filed revisions"));
    }

    @Test
    public void appendCapsInMemoryThreadAtStoredLimit() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.Thread thread = store.load("FREE|Cap");
        for (int i = 0; i < CoachKThreadStore.MAX_STORED_MESSAGES + 10; i++) {
            store.append(thread, "user", "question", "m" + i, i);
        }
        assertEquals(CoachKThreadStore.MAX_STORED_MESSAGES, thread.messages.size());
        assertEquals("m10", thread.messages.get(0).text);
        assertEquals(thread.messages.size(), store.load("FREE|Cap").messages.size());
    }

    @Test
    public void unreadableSavedThreadIsFlaggedNotSilent() {
        Map<String, String> map = new HashMap<>();
        CoachKThreadStore store = new CoachKThreadStore(mapStore(map));
        assertFalse(store.load("FREE|Fresh").unreadableSavedThread);
        CoachKThreadStore.Thread thread = store.load("FREE|Broken");
        thread.attempt = "Saved before the corruption.";
        store.save(thread);
        for (String key : map.keySet()) map.put(key, "{not json");
        CoachKThreadStore.Thread reloaded = store.load("FREE|Broken");
        assertTrue(reloaded.messages.isEmpty());
        assertTrue(reloaded.unreadableSavedThread);
    }

    @Test
    public void retriedAskAndResavedAttemptDoNotDuplicateThread() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.Thread thread = store.load("DECISION|Retry");
        // The screen appends the question before asking; a failed ask
        // appends nothing, and the invited retry re-appends the same text.
        store.append(thread, "user", "question", "Why did the press fail?", 1000L);
        store.append(thread, "user", "question", "Why did the press fail?", 2000L);
        assertEquals(1, thread.messages.size());
        assertEquals(1000L, thread.messages.get(0).atMillis);
        // Re-saving an unchanged attempt is likewise one turn, not two.
        store.append(thread, "user", "attempt", "Cue: free winger.", 3000L);
        store.append(thread, "user", "attempt", "Cue: free winger.", 4000L);
        assertEquals(2, thread.messages.size());
        // Same text under a different kind, and the same question asked
        // again after a reply, are real turns and are kept.
        store.append(thread, "user", "revision", "Cue: free winger.", 5000L);
        store.append(thread, "assistant", "challenge", "Counter: the pivot was dragged.", 6000L);
        store.append(thread, "user", "question", "Why did the press fail?", 7000L);
        assertEquals(5, thread.messages.size());
        // The persisted copy matches: no duplicates appear after reload.
        assertEquals(5, store.load("DECISION|Retry").messages.size());
    }

    @Test
    public void historyCollapsesDuplicatesSavedBeforeIdempotentAppend() {
        CoachKThreadStore.Thread thread = new CoachKThreadStore.Thread("DECISION|Old");
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask", 1L));
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask", 2L));
        thread.messages.add(new CoachKThreadStore.Message("assistant", "challenge", "Reply", 3L));
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask", 4L));
        List<String[]> history = CoachKThreadStore.historyForRequest(thread);
        assertEquals(3, history.size());
        assertEquals("Reply", history.get(1)[1]);
    }

    @Test
    public void rememberingSameConclusionTwiceStoresOneMemory() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.MemoryEntry first = store.remember(
                "Check the pivot first.", "saved by you from Press trigger", 100L);
        CoachKThreadStore.MemoryEntry again = store.remember(
                "Check the pivot first.", "saved by you from Press trigger", 200L);
        assertEquals(1, store.memory().size());
        assertEquals(first.id, again.id);
        // The same text from a different source is its own labelled entry.
        store.remember("Check the pivot first.", "saved by you from Rest defence", 300L);
        assertEquals(2, store.memory().size());
    }

    @Test
    public void scaffoldFadesAsFiledRevisionsGrow() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        assertEquals(CoachKThreadStore.Scaffold.FULL, store.scaffold());
        assertEquals(Boolean.TRUE, store.workedExample().contains("made-up moment"));
        CoachKThreadStore.Thread thread = store.load("DECISION|Z");
        thread.revision = "A revision with a cue I saw.";
        store.fileRevision(thread, 1L);
        store.fileRevision(thread, 2L);
        assertEquals(CoachKThreadStore.Scaffold.SHORT, store.scaffold());
        store.fileRevision(thread, 3L);
        store.fileRevision(thread, 4L);
        store.fileRevision(thread, 5L);
        assertEquals(CoachKThreadStore.Scaffold.REMINDER, store.scaffold());
        assertTrue(store.workedExample().length() < 120);
    }

    @Test
    public void selfRatingCyclesBackToUnratedInsteadOfWrappingToOne() {
        int rating = 0;
        for (int expected = 1; expected <= 5; expected++) {
            rating = CoachKThreadStore.nextSelfRating(rating);
            assertEquals(expected, rating);
        }
        // The tap after 5 clears to unrated; the next tap starts again at 1.
        assertEquals(0, CoachKThreadStore.nextSelfRating(rating));
        assertEquals(1, CoachKThreadStore.nextSelfRating(0));
        // Out-of-range values from a corrupt saved copy clear, never wrap.
        assertEquals(0, CoachKThreadStore.nextSelfRating(6));
        assertEquals(0, CoachKThreadStore.nextSelfRating(-2));
    }

    @Test
    public void clearedSelfRatingPersistsAndFilesAsNoRating() {
        CoachKThreadStore store = new CoachKThreadStore(mapStore());
        CoachKThreadStore.Thread thread = store.load("DECISION|Clear rating");
        thread.revision = "Revised: the cue was the free winger.";
        thread.selfRating = 5;
        store.save(thread);
        assertEquals(5, store.load("DECISION|Clear rating").selfRating);

        thread.selfRating = CoachKThreadStore.nextSelfRating(thread.selfRating);
        store.save(thread);
        CoachKThreadStore.Thread reloaded = store.load("DECISION|Clear rating");
        assertEquals(0, reloaded.selfRating);
        CoachKThreadStore.Evidence row = store.fileRevision(reloaded, 9000L);
        assertNotNull(row);
        assertEquals(0, row.selfRating);
        assertEquals(0, store.evidence().get(0).selfRating);
    }

    @Test
    public void outOfRangeSavedSelfRatingReadsAsUnrated() {
        Map<String, String> map = new HashMap<>();
        CoachKThreadStore store = new CoachKThreadStore(mapStore(map));
        CoachKThreadStore.Thread thread = store.load("DECISION|Bad rating");
        thread.selfRating = 7;
        store.save(thread);
        assertEquals(0, store.load("DECISION|Bad rating").selfRating);
        thread.selfRating = -1;
        store.save(thread);
        assertEquals(0, store.load("DECISION|Bad rating").selfRating);
    }

    @Test
    public void displayCollapsesConsecutiveDuplicatesWithoutRewritingSavedThread() {
        Map<String, String> map = new HashMap<>();
        CoachKThreadStore store = new CoachKThreadStore(mapStore(map));
        CoachKThreadStore.Thread thread = store.load("DECISION|Old duplicates");
        // As saved before append became idempotent: direct message list.
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask", 1L));
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask", 2L));
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask ", 3L));
        thread.messages.add(new CoachKThreadStore.Message("assistant", "challenge", "Reply", 4L));
        // Same text again after a reply, and under another kind: real turns.
        thread.messages.add(new CoachKThreadStore.Message("user", "question", "Same ask", 5L));
        thread.messages.add(new CoachKThreadStore.Message("user", "attempt", "Same ask", 6L));
        store.save(thread);
        String savedBefore = map.values().iterator().next();

        List<CoachKThreadStore.DisplayMessage> rows =
                CoachKThreadStore.displayMessages(thread);
        assertEquals(4, rows.size());
        assertEquals(3, rows.get(0).repeats);
        assertEquals(1L, rows.get(0).message.atMillis);
        assertEquals(1, rows.get(1).repeats);
        assertEquals(1, rows.get(2).repeats);
        assertEquals("attempt", rows.get(3).message.kind);

        // Display only: neither the in-memory thread nor the saved copy
        // loses a single message.
        assertEquals(6, thread.messages.size());
        assertEquals(savedBefore, map.values().iterator().next());
        assertEquals(6, store.load("DECISION|Old duplicates").messages.size());
        assertTrue(CoachKThreadStore.displayMessages(null).isEmpty());
    }
}
