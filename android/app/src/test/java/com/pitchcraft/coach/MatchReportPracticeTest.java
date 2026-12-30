package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Lane 7 deepening 3 (3 Dec 2026): the match data card's reads earn practice.
 * Plain JVM, no Android classes. Written, not run: no compile / test / device /
 * CI is possible in this environment.
 *
 * Fixture: 20 logged events — 12 of our passes in the attacking third in the
 * 0–15 band, 3 of their tackles at 31'–33', 2 of our shots at 46'–47', and 3 of
 * our passes with no minute. That gives every read at once: a band swing
 * (12 vs 2 in the 45–60 band), events without a minute, a type asymmetry
 * (pass vs tackle), a zone cluster (attacking third), and a thin log (20 < 30).
 */
public class MatchReportPracticeTest {

    private static List<MatchDataReport.Event> events() {
        List<MatchDataReport.Event> out = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            out.add(new MatchDataReport.Event("pass", "us", "attacking third", m));
        }
        for (int m = 31; m <= 33; m++) {
            out.add(new MatchDataReport.Event("tackle", "them", "defensive third", m));
        }
        out.add(new MatchDataReport.Event("shot", "us", "middle third", 46));
        out.add(new MatchDataReport.Event("shot", "us", "middle third", 47));
        for (int i = 0; i < 3; i++) {
            out.add(new MatchDataReport.Event("pass", "us", "attacking third", 0));
        }
        return out;
    }

    private static MatchDataReport report() {
        return MatchDataReport.of(events());
    }

    private static MatchDataReport.Read find(List<MatchDataReport.Read> reads, String key) {
        for (MatchDataReport.Read r : reads) {
            if (key.equals(r.key)) return r;
        }
        fail("no read " + key);
        return null;
    }

    @Test
    public void structuredReadsKeepTheSameTextsAsReads() {
        MatchDataReport r = report();
        List<String> texts = r.reads();
        List<MatchDataReport.Read> structured = r.structuredReads();
        // 5 fixture reads + confidence + guided-interpretation (analysis-pro, 8f27d8cd);
        // no xG reads: hand-logged events carry no provider xG.
        assertEquals(7, texts.size());
        assertEquals(7, structured.size());
        for (int i = 0; i < texts.size(); i++) {
            assertEquals(texts.get(i), structured.get(i).text);
        }
    }

    @Test
    public void bandSwingEarnsALoggingDrill() {
        MatchDataReport.Read swing = find(report().structuredReads(), "band-swing");
        assertEquals(3, swing.band);
        assertEquals(2, swing.count);
        MatchReportPractice.Task t = MatchReportPractice.taskFor(swing);
        assertNotNull(t);
        assertEquals("Log the quiet spell", t.title);
        assertTrue(t.instruction.contains("45–60"));
        assertEquals(PracticalPortfolio.LabEntry.KIND_DRILL, t.labKind);
        assertFalse(t.check.isEmpty());
    }

    @Test
    public void noMinuteEarnsAMinutesDrill() {
        MatchDataReport.Read read = find(report().structuredReads(), "no-minute");
        assertEquals(3, read.count);
        MatchReportPractice.Task t = MatchReportPractice.taskFor(read);
        assertNotNull(t);
        assertEquals("Put minutes on the log", t.title);
        assertTrue(t.instruction.contains("3 events"));
        assertEquals(PracticalPortfolio.LabEntry.KIND_DRILL, t.labKind);
    }

    @Test
    public void asymmetryAndClusterEarnDecisionsToDefend() {
        MatchReportPractice.Task asymmetry =
                MatchReportPractice.taskFor(find(report().structuredReads(), "type-asymmetry"));
        assertNotNull(asymmetry);
        assertEquals("Defend the asymmetry", asymmetry.title);
        assertEquals(PracticalPortfolio.LabEntry.KIND_DECISION, asymmetry.labKind);
        MatchReportPractice.Task cluster =
                MatchReportPractice.taskFor(find(report().structuredReads(), "zone-cluster"));
        assertNotNull(cluster);
        assertEquals("Defend the cluster", cluster.title);
        assertEquals(PracticalPortfolio.LabEntry.KIND_DECISION, cluster.labKind);
    }

    @Test
    public void thinLogEarnsALogToThirtyDrill() {
        MatchDataReport.Read read = find(report().structuredReads(), "thin-log");
        assertEquals(20, read.count);
        MatchReportPractice.Task t = MatchReportPractice.taskFor(read);
        assertNotNull(t);
        assertEquals("Log to 30 events", t.title);
        assertTrue(t.instruction.contains("20 events"));
        assertEquals(PracticalPortfolio.LabEntry.KIND_DRILL, t.labKind);
    }

    @Test
    public void emptyLogEarnsNothing() {
        MatchDataReport empty = MatchDataReport.of(new ArrayList<MatchDataReport.Event>());
        List<MatchDataReport.Read> reads = empty.structuredReads();
        assertEquals(1, reads.size());
        assertEquals("empty-log", reads.get(0).key);
        assertNull(MatchReportPractice.taskFor(reads.get(0)));
        assertNull(MatchReportPractice.taskFor(null));
        assertNull(MatchReportPractice.taskFor(new MatchDataReport.Read("not-a-read", "?", -1, 0)));
    }
}
