package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * Route audit lane (b) slice 9 pins: the CoachBridge ask paths the
 * Decision Trainer and Match Review screens share through
 * ReviewUi.askCoach stay double-submit guarded. One ask in flight
 * process-wide (static gate, screens are rebuilt per visit); a busy
 * tap banners without wiping the box or bumping the ticket, so the
 * in-flight reply still lands; the gate releases first in every
 * terminal callback and on a synchronous failure. Source pins,
 * following RouteB8GuardsTest; gate logic itself is pinned by
 * SubmitGuardTest, and device/TalkBack behaviour is not claimed here.
 */
public class RouteB9GuardsTest {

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

    @Test public void reviewAskCoachIsSingleFlight() throws Exception {
        pins("ReviewUi.java",
                "private static final SubmitGuard.Gate ASK_GATE = new SubmitGuard.Gate();",
                "if (!ASK_GATE.tryAcquire()) {",
                "Coach K is already answering",
                "ASK_GATE.release();",
                "} catch (RuntimeException e) {",
                "onProblem.accept(e.getMessage());");
    }

    @Test public void reviewAskCallersKeepStaleDropGuards() throws Exception {
        pins("DecisionTrainerScreen.java",
                "ReviewUi.askCoach(a, coach,",
                "replyBox.isAttachedToWindow() && askedFor.equals(scenarioId)");
        pins("MatchReviewScreen.java",
                "ReviewUi.askCoach(a, coach,",
                "replyBox::isAttachedToWindow");
    }
}
