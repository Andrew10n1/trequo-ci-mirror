package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * Route audit lane (b) slice 8 pins: the confirm-before-destructive
 * remainder (opposition plan delete at both call sites via the shared
 * plate button, diagnostics log clear) and the board tool-status live
 * region stay wired. Source pins, following RouteB7GuardsTest;
 * device/TalkBack behaviour is not claimed here.
 */
public class RouteB8GuardsTest {

    private static String source(String name) throws Exception {
        Path path = Paths.get("src/main/java/com/pitchcraft/coach/" + name);
        if (!Files.exists(path)) {
            path = Paths.get("android/app/src/main/java/com/pitchcraft/coach/" + name);
        }
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static void pins(String file, String... needles) throws Exception {
        String text = source(file);
        for (String needle : needles) {
            assertTrue(file + " lost route-guard pin: " + needle, text.contains(needle));
        }
    }

    @Test public void destructiveRemainderConfirmsFirst() throws Exception {
        pins("OppositionWorkflowView.java",
                "Delete this opposition plan?", "\"Keep plan\", onDelete");
        pins("SettingsScreen.java",
                "Clear the diagnostics log?",
                "t(german, \"Clear log\", \"Protokoll l\u00f6schen\")",
                "t(german, \"Keep log\", \"Protokoll behalten\")",
                "DiagnosticsLog.clear(c);");
    }

    @Test public void boardToolStatusIsPoliteLiveRegion() throws Exception {
        pins("TacticalBoardScreen.java",
                "readout.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE)",
                "if (!toolLine.equals(readout.getText().toString())) readout.setText(toolLine);");
    }
}
