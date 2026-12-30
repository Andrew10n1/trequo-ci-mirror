package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.pitchcraft.coach.tracking.PitchReplayClip;
import com.pitchcraft.coach.tracking.TrackingFrame;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The pure models behind the Analyse screens: evidence labels, routing, saved analyses, selection, guide, fit. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseScreensModelTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static PitchReplayClip.Clip demo() throws Exception {
        String json = new String(Files.readAllBytes(Paths.get("src/main/assets/tracking/pitch-replay-clip-demo.json")),
                StandardCharsets.UTF_8);
        return PitchReplayClip.parse(json, null);
    }

    @Test
    public void evidenceRowsAreAlwaysLabelledAndNeverMoreThanFour() throws Exception {
        PitchReplayClip.Clip clip = demo();
        List<TrackingFrame> frames = clip.usableFrames();
        assertFalse(frames.isEmpty());
        for (int i = 0; i < frames.size(); i += Math.max(1, frames.size() / 10)) {
            List<AnalyseEvidence.Row> rows = AnalyseEvidence.rowsFor(frames.get(i), clip.match, frames);
            assertEquals(4, rows.size());
            for (AnalyseEvidence.Row r : rows) {
                assertNotNull(r.label);
                assertFalse(r.value.isEmpty());
                assertTrue(r.line().contains(r.label.text));
            }
        }
    }

    @Test
    public void laneAndPressRowsAreDetectedAndPositionRowsAreMeasured() throws Exception {
        PitchReplayClip.Clip clip = demo();
        List<TrackingFrame> frames = clip.usableFrames();
        List<AnalyseEvidence.Row> rows = AnalyseEvidence.rowsFor(frames.get(0), clip.match, frames);
        assertEquals(AnalyseEvidence.Label.MEASURED, rows.get(0).label);
        assertEquals(AnalyseEvidence.Label.DETECTED, rows.get(1).label);
        assertEquals(AnalyseEvidence.Label.MEASURED, rows.get(2).label);
        assertEquals(AnalyseEvidence.Label.DETECTED, rows.get(3).label);
    }

    @Test
    public void nullInputGivesNoRows() {
        assertTrue(AnalyseEvidence.rowsFor(null, null, null).isEmpty());
        assertTrue(AnalyseEvidence.momentFrames(null, null).isEmpty());
    }

    @Test
    public void momentFramesAreSortedAndSpaced() throws Exception {
        PitchReplayClip.Clip clip = demo();
        List<Long> moments = AnalyseEvidence.momentFrames(clip.usableFrames(), clip.match);
        for (int i = 1; i < moments.size(); i++) assertTrue(moments.get(i) > moments.get(i - 1));
    }

    @Test
    public void kooraComesFirstAndLinkOnlyWhenNoHostIsAllowed() {
        AnalyseSelection s = AnalyseSelection.of(ClubLinkMatches.all().get(0));
        List<MatchVideoRouting.Option> opts = MatchVideoRouting.options(s, new HashMap<>(), new HashSet<>());
        assertEquals(2, opts.size());
        assertTrue(opts.get(0).name.toLowerCase().contains("koora"));
        for (MatchVideoRouting.Option o : opts) assertEquals(VideoEmbedResolver.Mode.OPEN_LINK, o.mode);
        assertNull(MatchVideoRouting.firstEmbed(opts));
    }

    @Test
    public void savedAnalysesKeepLabelsNewestFirstAndRefuseEmptyNotes() {
        SavedAnalysisStore store = new SavedAnalysisStore(new MapStore());
        assertNull(store.add(1, "A v B", "tracking", "00:10", "  ", new ArrayList<>()));
        store.add(1, "A v B", "tracking", "00:10", "first", Arrays.asList("Open passing lanes: 2 of 9 (Detected, check the clip)"));
        store.add(2, "A v B", "weird", "00:20", "second", new ArrayList<>());
        List<SavedAnalysisStore.Saved> all = store.all();
        assertEquals("second", all.get(0).note);
        assertEquals("link", all.get(0).basis);
        assertTrue(all.get(1).evidenceLines.get(0).contains("Detected"));
        assertTrue(store.remove(all.get(0).id));
        assertEquals(1, store.count());
    }

    @Test
    public void damagedSavedStoreReadsAsEmpty() {
        MapStore kv = new MapStore();
        kv.put(SavedAnalysisStore.KEY, "{not json");
        assertEquals(0, new SavedAnalysisStore(kv).count());
    }

    @Test
    public void selectionRoundTripsAndDropsUnknownSources() {
        MapStore kv = new MapStore();
        AnalyseSelection.of(ClubLinkMatches.all().get(0)).save(kv);
        AnalyseSelection back = AnalyseSelection.load(kv);
        assertNotNull(back);
        assertEquals("Zamalek v Al Masry", back.title);
        assertEquals(2, back.links().size());
        kv.put(AnalyseSelection.KEY, kv.get(AnalyseSelection.KEY, "").replace("\"koora\"", "\"nowhere\""));
        assertEquals(1, AnalyseSelection.load(kv).links().size());
        kv.put(AnalyseSelection.KEY, "garbage");
        assertNull(AnalyseSelection.load(kv));
    }

    @Test
    public void indexHoldsClubLinksAndTheBundledFinalOffline() {
        MatchIndex index = AnalyseIndex.build(new ArrayList<>(), null);
        MatchIndex.Query q = new MatchIndex.Query();
        q.text = "zamalek";
        // LANE2-MATCHES: club link + famous Zamalek classics offline.
        assertTrue(index.search(q).size() > 1);
        q.text = "france croatia";
        List<IndexedMatch> found = index.search(q);
        assertEquals(1, found.size());
        assertEquals(IndexedMatch.Level.EVENTS, found.get(0).level());
        assertTrue(AnalyseSelection.of(found.get(0)).hasEvents());
    }

    @Test
    public void guideHasFourStepsAndOpensOnTheFirstUndoneMove() {
        assertEquals(4, AnalysisGuide.steps().size());
        assertEquals(1, AnalysisGuide.openStep(false, false, 0));
        assertEquals(2, AnalysisGuide.openStep(true, false, 0));
        assertEquals(3, AnalysisGuide.openStep(true, true, 0));
        assertEquals(4, AnalysisGuide.openStep(true, true, 2));
    }

    @Test
    public void frameFitCentresAndClampsTaps() {
        FrameFit fit = FrameFit.of(400, 400, 1600, 900);
        assertEquals(400f, fit.width, 0.01f);
        assertEquals(225f, fit.height, 0.01f);
        assertEquals(87.5f, fit.top, 0.01f);
        assertEquals(0.0, fit.toFrameY(0), 0.0);
        assertEquals(1.0, fit.toFrameX(9999), 0.0);
        assertEquals(0.5, fit.toFrameY(200), 0.001);
        assertTrue(FrameFit.of(0, 10, 10, 10).isEmpty());
    }

    @Test
    public void syncOffsetParsingIgnoresDamage() {
        assertEquals(2000, MatchVideoScreen.parseOffset("2000"));
        assertEquals(0, MatchVideoScreen.parseOffset("abc"));
        assertEquals(0, MatchVideoScreen.parseOffset("99999999"));
        assertEquals("01:05.5", MatchVideoScreen.formatClock(65_500));
    }

    @Test
    public void calibrationMapsAFrameCornerToAPitchCorner() {
        PitchCornerCalibration c = PitchCornerCalibration.fromCorners(CornerCalibrationView.DEFAULT_CORNERS);
        assertNotNull(c);
        double[] p = c.frameToPitch(0.28, 0.30);
        assertEquals(0.0, p[0], 0.01);
        assertEquals(0.0, p[1], 0.01);
        Set<Integer> unique = new HashSet<>();
        unique.add(1);
        assertEquals(1, unique.size());
    }

    private static StatsBombStore.Match sampleMatch() throws Exception {
        String json = new String(Files.readAllBytes(Paths.get("src/main/assets/" + StatsBombStore.SAMPLE_ASSET)),
                StandardCharsets.UTF_8);
        return StatsBombStore.parseMatch(json);
    }

    @Test
    public void eventBoardPutsBothTeamsOnOnePitchInMetres() throws Exception {
        EventBoardModel model = EventBoardModel.of(sampleMatch());
        assertFalse(model.steps.isEmpty());
        assertFalse(model.moments().isEmpty());
        boolean sawHome = false;
        boolean sawAway = false;
        for (EventBoardModel.Step s : model.steps) {
            assertTrue(s.x >= 0 && s.x <= 105.01 && s.y >= 0 && s.y <= 68.01);
            if (s.home) sawHome = true; else sawAway = true;
        }
        assertTrue(sawHome && sawAway);
        for (EventBoardModel.Step s : model.steps) {
            for (AnalyseEvidence.Row r : EventBoardModel.rowsFor(s)) {
                assertEquals(AnalyseEvidence.Label.DETECTED, r.label);
            }
        }
    }

    @Test
    public void shotRowsSayWhenThereIsNoFreezeFrame() {
        EventBoardModel.Step noFrame = new EventBoardModel.Step(0, 60, "Shot", "A", "", "Saved", true,
                90, 34, 105, 34, 0.1, null, new ArrayList<>());
        List<AnalyseEvidence.Row> rows = EventBoardModel.rowsFor(noFrame);
        assertEquals("No freeze frame", rows.get(3).value);
        assertEquals("0.10", rows.get(2).value);
        List<EventBoardModel.Dot> dots = new ArrayList<>();
        dots.add(new EventBoardModel.Dot(100, 30, false, false));
        dots.add(new EventBoardModel.Dot(95, 40, true, false));
        dots.add(new EventBoardModel.Dot(80, 34, false, false));
        EventBoardModel.Step framed = new EventBoardModel.Step(0, 60, "Shot", "A", "", "", true,
                90, 34, 105, 34, null, null, dots);
        assertEquals(1, EventBoardModel.defendersBetween(framed));
    }

    @Test
    public void awayTeamForwardIsTowardZero() {
        EventBoardModel.Step away = new EventBoardModel.Step(0, 10, "Pass", "B", "C", "", false,
                60, 30, 40, 30, null, Boolean.TRUE, new ArrayList<>());
        assertEquals("+20 m", EventBoardModel.rowsFor(away).get(1).value);
        assertEquals("Yes", EventBoardModel.rowsFor(away).get(2).value);
    }

    @Test
    public void statsBombIdComesFromTheEventsSource() {
        assertEquals(StatsBombStore.SAMPLE_MATCH_ID, EventBoardPanel.statsBombId(AnalyseSelection.of(AnalyseIndex.bundledFinal())));
        assertEquals(-1, EventBoardPanel.statsBombId(AnalyseSelection.of(ClubLinkMatches.all().get(0))));
    }

    @Test
    public void analysePagesHaveTheirOwnWorlds() {
        assertEquals(TrequoWorld.ANALYSE, TrequoWorld.forPage("analysehome"));
        assertEquals(TrequoWorld.MATCH, TrequoWorld.forPage("matchvideo"));
        assertEquals(TrequoWorld.IMPORT, TrequoWorld.forPage("clipimport"));
        assertEquals(TrequoWorld.GUIDE, TrequoWorld.forPage("analysisguide"));
    }
}
