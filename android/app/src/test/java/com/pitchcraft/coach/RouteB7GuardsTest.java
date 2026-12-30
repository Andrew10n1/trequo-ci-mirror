package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;

/**
 * Route audit lane (b) slice 7 pins: the async/double-submit gates, the
 * late-callback route guards and the confirm-before-destructive sweep
 * stay wired in the screens that own them. Source pins, following
 * ClarityMapTest — the gate/route logic itself is pinned by
 * SubmitGuardTest; device/TalkBack behaviour is not claimed here.
 */
public class RouteB7GuardsTest {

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

    @Test public void asyncActionsAreGatedProcessWide() throws Exception {
        // Screens rebuilt per visit need static gates, or leave-and-return
        // mid-work starts a second run.
        pins("GuidedMatchAnalysisScreen.java",
                "private static final SubmitGuard.Gate VERIFY_GATE",
                "VERIFY_GATE.tryAcquire()", "VERIFY_GATE.release()",
                "SubmitGuard.stillOnRoute(\"guidedmatch\"");
        pins("StudyMatchScreen.java",
                "private static final SubmitGuard.Gate FETCH_GATE",
                "FETCH_GATE.tryAcquire()", "FETCH_GATE.release()",
                "SubmitGuard.stillOnRoute(\"studymatch\"");
        pins("AnalyseHomeScreen.java",
                "private static final SubmitGuard.Gate CATALOGUE_GATE",
                "CATALOGUE_GATE.tryAcquire()", "CATALOGUE_GATE.release()");
        pins("CoachKScreen.java",
                "private static final SubmitGuard.Gate askGate",
                "askGate.tryAcquire()");
        pins("ClipImportScreen.java",
                "private static final SubmitGuard.Gate ANALYSIS_GATE",
                "ANALYSIS_GATE.tryAcquire()", "ANALYSIS_GATE.release()",
                "TrequoA11y.announce(shownStatus, shown)");
    }

    @Test public void destructiveActionsConfirmFirst() throws Exception {
        pins("PortfolioScreen.java", "Remove this qualification?");
        pins("ProfileHub.java", "Remove this goal?");
        pins("StudyLogScreen.java", "Remove this logged moment?");
        pins("CoachKScreen.java", "Delete this memory?");
        pins("MatchReviewScreen.java", "Delete this review?");
        pins("PlayerDevelopmentView.java",
                "Delete this goal?", "Delete this check-in from ");
        // Copy-table extraction: pin the confirm title in GameLabScreenCopy
        // and the destructive confirm-sheet call that uses it in the screen.
        pins("GameLabScreenCopy.java", "Remove this principle?");
        pins("GameLabScreen.java",
                "ActivityStage.confirmSheetDestructive(context, GameLabScreenCopy.copy(german, GameLabScreenCopy.C_REMOVE_TITLE)");
        // Copy lives in strings_create_bento (EN+DE); pin the
        // destructive confirm-sheet call that uses it, as with
        // GameLabScreen above (unit-512 R5).
        pins("CreateHub.java",
                "ActivityStage.confirmSheetDestructive(a, a.getString(R.string.create_hub_remove_title)");
    }

    @Test public void draftFieldsCarryStableLabels() throws Exception {
        // MatchReview practice-setting fields shared the hint "1-60", so
        // generic draft restore could only tell them apart by position.
        pins("MatchReviewScreen.java",
                "fields[i].setContentDescription(d.optString(\"label\"))",
                "fields[k].setContentDescription(d.optString(\"label\"))");
        pins("GameModelScreen.java",
                "input.setContentDescription(input.getContext().getString(R.string.cd_principle_wording))");
        pins("QuizPredictUi.java",
                "field.setContentDescription(s(QuizPredictStrings.EDIT_LABEL))");
    }
}
