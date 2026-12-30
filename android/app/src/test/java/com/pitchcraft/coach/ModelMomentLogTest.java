package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ModelMomentLogTest {

    private static GameLabEngine.Model model() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        return m;
    }

    private static ModelMomentLog.LogEvent ev(String type, boolean ours, long videoMs) {
        return new ModelMomentLog.LogEvent(type, ours, 10, videoMs, Double.NaN);
    }

    private static List<ModelMomentCheck.Finding> run(ModelMomentLog.LogEvent... events) {
        List<ModelMomentLog.LogEvent> l = new ArrayList<>();
        for (ModelMomentLog.LogEvent e : events) l.add(e);
        return ModelMomentCheck.evaluate(model(), ModelMomentLog.moments(l));
    }

    @Test
    public void lossWonBackWithinWindowMatchesCounterPress() {
        List<ModelMomentCheck.Finding> f = run(ev("Turnover", true, 10_000), ev("Press won", true, 13_000));
        ModelMomentCheck.Finding loss = f.get(0);
        assertEquals("ballLoss", loss.moment.trigger);
        assertEquals(ModelMomentCheck.Verdict.MATCHED, loss.verdict);
    }

    @Test
    public void lossWithOnlyLaterEventsBreaksTheModel() {
        List<ModelMomentCheck.Finding> f = run(ev("Turnover", true, 10_000), ev("Shot", false, 30_000));
        assertEquals(ModelMomentCheck.Verdict.BROKE, f.get(0).verdict);
    }

    @Test
    public void lossAtTheEndOfTheClipIsUnread() {
        List<ModelMomentCheck.Finding> f = run(ev("Turnover", true, 10_000));
        assertEquals(ModelMomentCheck.Verdict.UNREAD, f.get(0).verdict);
    }

    @Test
    public void winFollowedByAttackingEventMatchesDirectCounterAndQuietWinIsUnread() {
        List<ModelMomentCheck.Finding> f = run(ev("Recovery", true, 20_000), ev("Key pass", true, 24_000));
        assertEquals(ModelMomentCheck.Verdict.MATCHED, f.get(0).verdict);
        List<ModelMomentCheck.Finding> quiet = run(ev("Recovery", true, 20_000));
        assertEquals(ModelMomentCheck.Verdict.UNREAD, quiet.get(0).verdict);
    }

    @Test
    public void eventsWithoutVideoTimeGiveNoMoments() {
        assertTrue(run(ev("Turnover", true, -1), ev("Press won", true, -1)).isEmpty());
    }

    @Test
    public void parsesStoredEventsAndVideoTimes() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("type", "Turnover").put("team", "us").put("minute", 5)
                .put("videoMs", 61_000L).put("x", 33.5));
        arr.put(new JSONObject().put("type", "Shot").put("team", "them").put("minute", 6));
        List<ModelMomentLog.LogEvent> l = ModelMomentLog.parse(arr);
        assertEquals(2, l.size());
        assertEquals(61_000L, l.get(0).videoMs);
        assertEquals(-1L, l.get(1).videoMs);
        assertTrue(!l.get(1).ours);
        assertEquals(61_000L, ModelMomentLog.parseVideoTime("1:01"));
        assertEquals(45_000L, ModelMomentLog.parseVideoTime("45"));
        assertEquals(-1L, ModelMomentLog.parseVideoTime("1:75"));
        assertEquals(-1L, ModelMomentLog.parseVideoTime("abc"));
        assertEquals(-1L, ModelMomentLog.parseVideoTime(""));
    }
}
