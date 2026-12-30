package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * Route audit lane (b) slice 10 pins: the Game Model sparring asks
 * (the other CoachAsk caller B9 left un-audited) stay guarded. The
 * screen is rebuilt per visit and renders into the shared body, so
 * the instance coachBusy flag alone let leave-and-return spawn a
 * parallel ask, and a late reply/error render() wiped whatever page
 * the coach had moved to. Now one ask in flight process-wide
 * (static gate, mirroring CoachKScreen/ReviewUi), a busy tap banners
 * before any state is cleared, the gate releases first in every
 * terminal callback, and repainting requires this instance to still
 * be the current screen on the gamelab route. Source pins, following
 * RouteB9GuardsTest; gate logic itself is pinned by SubmitGuardTest,
 * and device/TalkBack behaviour is not claimed here.
 */
public class RouteB10GuardsTest {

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

    @Test public void gameLabAskIsSingleFlight() throws Exception {
        // The busy banner copy moved to the GameLabScreenCopy table (German
        // extraction); pin the string there and its guarded use in the screen,
        // so the behaviour cannot silently drop with the copy.
        pins("GameLabScreen.java",
                "private static final SubmitGuard.Gate ASK_GATE = new SubmitGuard.Gate();",
                "if (!ASK_GATE.tryAcquire()) {",
                "ActivityStage.banner(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_COACH_BUSY_BANNER));",
                "ASK_GATE.release();",
                "} catch (RuntimeException e) {");
        pins("GameLabScreenCopy.java", "Coach K is already answering");
    }

    @Test public void gameLabLateReplyCannotHijackRoute() throws Exception {
        pins("GameLabScreen.java",
                "default boolean stillCurrent() { return true; }",
                "currentScreen = new java.lang.ref.WeakReference<>(this);",
                "return currentScreen != null && currentScreen.get() == this && host.stillCurrent();",
                "if (isCurrentScreen()) render();");
        pins("CreateHub.java",
                "return SubmitGuard.stillOnRoute(\"gamelab\", a.page, a.isFinishing(), a.isDestroyed());");
    }
}
