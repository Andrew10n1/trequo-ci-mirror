package com.pitchcraft.coach;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Data capability + freshness honesty (27 Dec 2026): provider xG is
 * its own capability (events never imply it), every analysis is
 * allowed or withheld with a next route in EN and DE, and snapshot
 * age is judged per source cadence — recent scores go stale, fixed
 * archives never pose as fresh, link rot is stated as unchecked.
 * Behaviour assertions only; no string pins.
 */
public class DataCapabilityFreshnessTest {

    private static final long NOW = 1_800_000_000_000L;
    private static final long MIN = 60_000L;
    private static final long HOUR = 60 * MIN;
    private static final long DAY = 24 * HOUR;

    private static IndexedMatch match(String sourceId,
                                      SourceAvailability.Kind kind,
                                      long storeId) {
        IndexedMatch m = new IndexedMatch("2026-12-20", "Premier League",
                "2026/27", "", "Arsenal", "Chelsea", 2, 1);
        m.addSource(new SourceAvailability(sourceId, kind, true, "ref",
                "", "note", storeId));
        return m;
    }

    @Test
    public void statsBombEventsCarryProviderXg() {
        MatchCapability cap = match("statsbomb",
                SourceAvailability.Kind.EVENTS, 7).capability();
        assertEquals(MatchCapability.State.ON_DEVICE,
                cap.state(MatchCapability.Capability.XG));
        assertTrue(cap.verdict(MatchCapability.Analysis.XG_STORY).allowed);
        assertTrue(cap.verdict(MatchCapability.Analysis.PLAYER_PROFILE)
                .allowed);
        // 360 still unknown, combined still withheld until checked.
        assertEquals(MatchCapability.State.UNKNOWN,
                cap.state(MatchCapability.Capability.FREEZE360));
        assertFalse(cap.verdict(MatchCapability.Analysis.COMBINED_WORK)
                .allowed);
    }

    @Test
    public void wyscoutEventsWithholdXgStory() {
        IndexedMatch m = match("wyscout",
                SourceAvailability.Kind.EVENTS, 3);
        MatchCapability cap = m.capability();
        assertEquals(MatchCapability.State.UNAVAILABLE,
                cap.state(MatchCapability.Capability.XG));
        assertFalse(cap.verdict(MatchCapability.Analysis.XG_STORY)
                .allowed);
        assertTrue(cap.verdict(MatchCapability.Analysis.EVENT_FLOW)
                .allowed);
        // Withheld xG is visible in the row summary, not hidden.
        assertTrue(cap.summary(false).indexOf("xG") >= 0);
        assertTrue(cap.summary(true).indexOf("xG") >= 0);
        // On-device copy must not promise an xG story.
        assertEquals(-1, m.plainStatus(false).indexOf("score/xG"));
        assertEquals(-1, cap.nextStep(false).indexOf("score/xG"));
        assertNotEquals(m.plainStatus(false), m.plainStatus(true));
    }

    @Test
    public void scoreOnlyMatchWithholdsDataAnalysesKeepsVideoRoute() {
        MatchCapability cap = match("koora",
                SourceAvailability.Kind.SCORES, 0).capability();
        assertTrue(cap.verdict(MatchCapability.Analysis.SCORE_STORY)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.EVENT_FLOW)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.XG_STORY)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.LINEUP_READ)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.PLAYER_PROFILE)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.SPACING_SHAPE)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.COMBINED_WORK)
                .allowed);
        // Video-only is always a route: no dead end.
        assertTrue(cap.verdict(MatchCapability.Analysis.VIDEO_ONLY)
                .allowed);
    }

    @Test
    public void lineupsWithoutEventsDoNotMakePlayerProfile() {
        MatchCapability cap = match("api-football",
                SourceAvailability.Kind.SCORES, 0).capability();
        assertTrue(cap.usable(MatchCapability.Capability.LINEUPS));
        assertTrue(cap.verdict(MatchCapability.Analysis.LINEUP_READ)
                .allowed);
        assertFalse(cap.verdict(MatchCapability.Analysis.PLAYER_PROFILE)
                .allowed);
    }

    @Test
    public void everyVerdictHasEnAndDeRoute() {
        IndexedMatch[] fixtures = {
                match("statsbomb", SourceAvailability.Kind.EVENTS, 0),
                match("wyscout", SourceAvailability.Kind.EVENTS, 0),
                match("koora", SourceAvailability.Kind.SCORES, 0),
                match("skillcorner", SourceAvailability.Kind.TRACKING, 0),
                new IndexedMatch("", "", "", "", "A", "B", null, null),
        };
        for (IndexedMatch m : fixtures) {
            List<MatchCapability.Verdict> verdicts =
                    m.capability().verdicts();
            assertEquals(MatchCapability.Analysis.values().length,
                    verdicts.size());
            for (MatchCapability.Verdict v : verdicts) {
                assertFalse(v.reason.isEmpty());
                assertFalse(v.reasonDe.isEmpty());
                assertNotEquals(v.line(false), v.line(true));
            }
            assertFalse(m.capability().nextStep(true).isEmpty());
            for (String line : m.capability().provenanceLines(true)) {
                assertFalse(line.isEmpty());
            }
        }
    }

    @Test
    public void provenanceCarriesLicenceTierBothLanguages() {
        List<String> en = match("statsbomb",
                SourceAvailability.Kind.EVENTS, 0)
                .capability().provenanceLines(false);
        List<String> de = match("statsbomb",
                SourceAvailability.Kind.EVENTS, 0)
                .capability().provenanceLines(true);
        assertEquals(MatchCapability.Capability.values().length, en.size());
        assertEquals(en.size(), de.size());
        boolean enTier = false;
        boolean deTier = false;
        for (int i = 0; i < en.size(); i++) {
            if (en.get(i).indexOf("Personal-use only") >= 0) enTier = true;
            if (de.get(i).indexOf("persönlicher Gebrauch") >= 0) {
                deTier = true;
            }
        }
        assertTrue(enTier);
        assertTrue(deTier);
    }

    @Test
    public void recentScoresGoStaleArchivesNeverPoseFresh() {
        // Koora/openfootball: fresh minutes, aging hours, stale >1d.
        assertEquals(CatalogueRefresh.Freshness.FRESH,
                CatalogueRefresh.freshness("koora", NOW - 5 * MIN, NOW));
        assertEquals(CatalogueRefresh.Freshness.AGING,
                CatalogueRefresh.freshness("koora", NOW - 3 * HOUR, NOW));
        assertEquals(CatalogueRefresh.Freshness.STALE,
                CatalogueRefresh.freshness("koora", NOW - 2 * DAY, NOW));
        assertTrue(CatalogueRefresh.isStale("openfootball",
                NOW - 2 * DAY, NOW));
        // Catalogue snapshots get a week before the warning.
        assertEquals(CatalogueRefresh.Freshness.AGING,
                CatalogueRefresh.freshness("wikipedia", NOW - 3 * DAY,
                        NOW));
        assertEquals(CatalogueRefresh.Freshness.STALE,
                CatalogueRefresh.freshness("wikipedia", NOW - 8 * DAY,
                        NOW));
        // Fixed archives: old is not stale, and never fresh either.
        assertEquals(CatalogueRefresh.Freshness.ARCHIVE,
                CatalogueRefresh.freshness("wyscout", NOW - 900 * DAY,
                        NOW));
        assertEquals(CatalogueRefresh.Freshness.ARCHIVE,
                CatalogueRefresh.freshness("statsbomb", NOW - MIN, NOW));
        assertFalse(CatalogueRefresh.isStale("wyscout",
                NOW - 900 * DAY, NOW));
        assertTrue(CatalogueRefresh.staleWarning("wyscout",
                NOW - 900 * DAY, NOW, false).isEmpty());
    }

    @Test
    public void unknownAgeAndLinkRotAreStatedNotHidden() {
        assertEquals(CatalogueRefresh.Freshness.UNKNOWN_AGE,
                CatalogueRefresh.freshness("koora", 0, NOW));
        assertEquals(CatalogueRefresh.Freshness.UNKNOWN_AGE,
                CatalogueRefresh.freshness("koora", NOW + DAY, NOW));
        // Link-only: rot unchecked in-app, warning carries a route.
        assertEquals(CatalogueRefresh.Freshness.UNKNOWN_AGE,
                CatalogueRefresh.freshness("youtube", NOW - MIN, NOW));
        assertFalse(CatalogueRefresh.staleWarning("youtube", NOW - MIN,
                NOW, false).isEmpty());
        assertFalse(CatalogueRefresh.staleWarning("youtube", NOW - MIN,
                NOW, true).isEmpty());
        assertNotEquals(
                CatalogueRefresh.staleWarning("koora", NOW - 2 * DAY,
                        NOW, false),
                CatalogueRefresh.staleWarning("koora", NOW - 2 * DAY,
                        NOW, true));
    }

    @Test
    public void staleSnapshotWarnsOnRowAndPick() {
        IndexedMatch m = match("koora", SourceAvailability.Kind.SCORES,
                0);
        String freshRow = m.rowLabel("2026-12-27", false, NOW - MIN, NOW);
        String staleRow = m.rowLabel("2026-12-27", false, NOW - 2 * DAY,
                NOW);
        assertTrue(staleRow.length() > freshRow.length());
        String pick = m.pickStatus("koora", NOW - 2 * DAY, NOW, true);
        assertFalse(pick.isEmpty());
        assertNotEquals(pick, m.pickStatus("koora", NOW - 2 * DAY, NOW,
                false));
    }

    @Test
    public void delayAndProvenanceLabelsExistInGerman() {
        for (MatchSourceRegister.Entry e : MatchSourceRegister.all()) {
            assertFalse(e.id, CatalogueRefresh.delayLabel(e.id, true)
                    .isEmpty());
            assertFalse(e.id, CatalogueRefresh.provenanceLabel(e.id,
                    NOW - HOUR, NOW, true).isEmpty());
            assertFalse(e.id, CatalogueRefresh.freshnessLabel(e.id,
                    NOW - HOUR, NOW, true).isEmpty());
        }
    }
}
