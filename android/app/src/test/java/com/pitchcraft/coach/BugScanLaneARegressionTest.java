package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Lane A (crash/lifecycle, 2026-12-24) regressions for the fixes that are
 * reachable without a device: utterance-chunk parsing, instance-state
 * draft bounds/occurrence keys, and the cross-route Bundle budget.
 * The recogniser/activity lifecycle fixes are covered by code inspection
 * only (no SpeechRecognizer/TTS service under Robolectric here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BugScanLaneARegressionTest {

    @Test public void utteranceIdCarriesItsChunkIndex() {
        assertEquals(0, AudioSpeaker.chunkFromUtteranceId("trequo-audio-0"));
        assertEquals(7, AudioSpeaker.chunkFromUtteranceId("trequo-audio-7"));
        assertEquals(123, AudioSpeaker.chunkFromUtteranceId("trequo-audio-123"));
        assertEquals(-1, AudioSpeaker.chunkFromUtteranceId(null));
        assertEquals(-1, AudioSpeaker.chunkFromUtteranceId(""));
        assertEquals(-1, AudioSpeaker.chunkFromUtteranceId("trequo-audio-"));
        assertEquals(-1, AudioSpeaker.chunkFromUtteranceId("trequo-audio-x"));
        assertEquals(-1, AudioSpeaker.chunkFromUtteranceId("other-3"));
        assertEquals(-1, AudioSpeaker.chunkFromUtteranceId("trequo-audio--2"));
    }

    private static EditText field(Context c, String hint, String text) {
        EditText f = new EditText(c);
        f.setHint(hint);
        f.setText(text);
        return f;
    }

    @Test public void shellDraftsAreCappedAndOccurrenceKeyed() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout root = new LinearLayout(c);
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < RouteStateStore.MAX_DRAFT_CHARS + 1; i++) huge.append('x');
        root.addView(field(c, "Minute", "12"));
        root.addView(field(c, "Minute", "78"));
        root.addView(field(c, "Notes", huge.toString()));

        Bundle out = new Bundle();
        ActivityShell.save(out, root);
        ArrayList<String> values = out.getStringArrayList("uiux.draftValues");
        // Overlong draft skipped (not truncated); both same-labelled
        // fields kept, in order, instead of collapsing to the first.
        assertEquals(Arrays.asList("12", "78"), values);

        LinearLayout restored = new LinearLayout(c);
        EditText first = field(c, "Minute", "");
        EditText second = field(c, "Minute", "");
        restored.addView(first);
        restored.addView(second);
        ActivityShell.restore(out, restored);
        assertEquals("12", first.getText().toString());
        assertEquals("78", second.getText().toString());
    }

    @Test public void shellRestoreToleratesNullDraftValue() {
        Context c = RuntimeEnvironment.getApplication();
        LinearLayout root = new LinearLayout(c);
        EditText f = field(c, "Minute", "");
        root.addView(f);
        Bundle in = new Bundle();
        in.putStringArrayList("uiux.draftKeys",
                new ArrayList<>(Collections.singletonList(
                        RouteStateStore.draftKey("Minute", null, f.getInputType()) + "#0")));
        ArrayList<String> values = new ArrayList<>();
        values.add(null);
        in.putStringArrayList("uiux.draftValues", values);
        ActivityShell.restore(in, root); // must not NPE
        assertEquals("", f.getText().toString());
    }

    @Test public void routeWriteToKeepsNewestRoutesWithinBudget() {
        RouteStateStore store = new RouteStateStore();
        // 20 routes x 8,000 chars = 160,000 > 120,000 budget.
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < RouteStateStore.MAX_DRAFT_CHARS; i++) sb.append('y');
        for (int r = 0; r < 20; r++) {
            store.save("route" + r, RouteStateStore.snapshot(0,
                    Collections.singletonList("k" + r),
                    Collections.singletonList(sb.toString())));
        }
        Bundle out = new Bundle();
        store.writeTo(out);
        RouteStateStore restored = new RouteStateStore();
        restored.readFrom(out);
        // Newest 15 routes fit exactly (15 x 8,000 = 120,000).
        assertTrue(restored.has("route19"));
        assertTrue(restored.has("route5"));
        assertFalse(restored.has("route4"));
        assertFalse(restored.has("route0"));
    }
}
