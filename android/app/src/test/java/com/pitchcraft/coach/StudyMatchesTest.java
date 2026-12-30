package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.core.app.ApplicationProvider;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Parsing of the curated study-match list. The bundled-asset case reads the real asset. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyMatchesTest {
    private static JSONObject file(String matchesJson) throws Exception {
        return new JSONObject("{\"schemaVersion\":1,\"matches\":" + matchesJson + "}");
    }

    @Test public void parsesCuratedEntries() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(file("[{\"id\":\"a\",\"home\":\"Argentina\",\"away\":\"France\","
                + "\"competition\":\"FIFA World Cup 2022 \u00b7 Final\",\"date\":\"2022-12-18\","
                + "\"kind\":\"full-match\",\"youtubeId\":\"RgqKdplLIk4\",\"channel\":\"FIFA\",\"verified\":true},"
                + "{\"id\":\"lev-ars-highlights\",\"home\":\"Bayer Leverkusen\",\"away\":\"Arsenal\","
                + "\"competition\":\"UEFA Champions League \u00b7 Round of 16\",\"date\":\"2026-03-11\","
                + "\"kind\":\"highlights\",\"youtubeId\":\"KjOhEfxg8bk\",\"channel\":\"Arsenal\",\"verified\":true},"
                + "{\"id\":\"c\",\"home\":\"Bayer Leverkusen\",\"away\":\"Arsenal\","
                + "\"competition\":\"UEFA Champions League \u00b7 Tactical breakdown\",\"date\":\"\","
                + "\"kind\":\"breakdown\",\"youtubeId\":\"T_S60yaBxNw\",\"channel\":\"\",\"verified\":true}]"));
        assertEquals(StudyMatches.State.READY, StudyMatches.state());
        assertEquals(3, StudyMatches.all().size());
        StudyMatches.Match first = StudyMatches.byId("a");
        assertEquals("Argentina v France", first.title());
        assertEquals("FULL MATCH", first.kindLabel());
        assertEquals("https://i.ytimg.com/vi/RgqKdplLIk4/hqdefault.jpg", first.thumbnailUrl());
        StudyMatches.Match second = StudyMatches.byId("lev-ars-highlights");
        assertEquals("Bayer Leverkusen v Arsenal", second.title());
        assertEquals("HIGHLIGHTS", second.kindLabel());
        assertEquals("Arsenal", second.channel);
        assertEquals("https://i.ytimg.com/vi/KjOhEfxg8bk/hqdefault.jpg", second.thumbnailUrl());
        StudyMatches.Match third = StudyMatches.byId("c");
        assertEquals("BREAKDOWN", third.kindLabel());
        assertEquals(3, StudyMatches.verifiedOnly().size());
    }

    @Test public void unknownKindFallsBackToFullMatch() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(file("[{\"id\":\"x\",\"home\":\"A\",\"away\":\"B\","
                + "\"kind\":\"something-else\",\"youtubeId\":\"RgqKdplLIk4\"}]"));
        assertEquals("FULL MATCH", StudyMatches.byId("x").kindLabel());
    }

    @Test public void skipsEntriesWithBadIdsOrMissingTeams() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(file("[{\"id\":\"good\",\"home\":\"A\",\"away\":\"B\",\"youtubeId\":\"RgqKdplLIk4\"},"
                + "{\"id\":\"bad-id\",\"home\":\"A\",\"away\":\"B\",\"youtubeId\":\"short\"},"
                + "{\"id\":\"no-away\",\"home\":\"A\",\"away\":\"\",\"youtubeId\":\"RgqKdplLIk4\"},"
                + "{\"id\":\"\",\"home\":\"A\",\"away\":\"B\",\"youtubeId\":\"RgqKdplLIk4\"}]"));
        assertEquals(StudyMatches.State.READY, StudyMatches.state());
        assertEquals(1, StudyMatches.all().size());
        assertEquals("good", StudyMatches.all().get(0).id);
    }

    @Test public void wrongSchemaIsInvalidAndEmptyListIsEmpty() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(new JSONObject("{\"schemaVersion\":2,\"matches\":[]}"));
        assertEquals(StudyMatches.State.INVALID_ASSET, StudyMatches.state());
        StudyMatches.load(file("[]"));
        assertEquals(StudyMatches.State.EMPTY, StudyMatches.state());
        assertTrue(StudyMatches.all().isEmpty());
        assertNull(StudyMatches.byId("nope"));
    }

    @Test public void titleOnlyEntriesParseWithExplicitTitleAndGroup() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(file("[{\"id\":\"tifo-false-nine\",\"title\":\"What is a False Nine?\","
                + "\"competition\":\"Tifo Football \u00b7 Tactics Explained\","
                + "\"group\":\"tifo\",\"kind\":\"breakdown\",\"youtubeId\":\"t8jPSUQzyBE\","
                + "\"channel\":\"Tifo Football\",\"verified\":true},"
                + "{\"id\":\"no-group\",\"home\":\"A\",\"away\":\"B\",\"youtubeId\":\"RgqKdplLIk4\"}]"));
        assertEquals(StudyMatches.State.READY, StudyMatches.state());
        assertEquals(2, StudyMatches.all().size());
        StudyMatches.Match tifo = StudyMatches.byId("tifo-false-nine");
        assertEquals("What is a False Nine?", tifo.title());
        assertEquals(StudyMatches.GROUP_TIFO, tifo.group());
        assertEquals("TIFO FOOTBALL \u00b7 TACTICS EXPLAINED", StudyMatches.Match.groupLabel(tifo.group()));
        assertEquals("BREAKDOWN", tifo.kindLabel());
        StudyMatches.Match plain = StudyMatches.byId("no-group");
        assertEquals("A v B", plain.title());
        assertEquals(StudyMatches.GROUP_MATCHES, plain.group());
        assertEquals("PRO MATCHES", StudyMatches.Match.groupLabel(plain.group()));
    }

    @Test public void unknownGroupFallsBackToMatches() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(file("[{\"id\":\"x\",\"home\":\"A\",\"away\":\"B\","
                + "\"group\":\"something-else\",\"youtubeId\":\"RgqKdplLIk4\"}]"));
        assertEquals(StudyMatches.GROUP_MATCHES, StudyMatches.byId("x").group());
    }

    @Test public void titleOnlyEntryWithNoTeamsStillNeedsATitle() throws Exception {
        StudyMatches.resetForTests();
        StudyMatches.load(file("[{\"id\":\"no-title\",\"home\":\"\",\"away\":\"\","
                + "\"youtubeId\":\"RgqKdplLIk4\"}]"));
        assertEquals(StudyMatches.State.EMPTY, StudyMatches.state());
        assertTrue(StudyMatches.all().isEmpty());
    }

    @Test public void bundledAssetParsesWithOnlyValidIds() {
        StudyMatches.resetForTests();
        StudyMatches.ensureLoaded(ApplicationProvider.getApplicationContext());
        assertEquals(StudyMatches.State.READY, StudyMatches.state());
        assertEquals(11, StudyMatches.all().size());
        for (StudyMatches.Match m : StudyMatches.all()) {
            assertTrue(m.id, YouTubeUrl.isValidId(m.youtubeId));
            assertTrue(m.id, m.verified);
        }
        int matches = 0, tifo = 0;
        for (StudyMatches.Match m : StudyMatches.all()) {
            if (StudyMatches.GROUP_TIFO.equals(m.group())) {
                tifo++;
                assertEquals("Tifo Football", m.channel);
                assertEquals("Tifo Football \u00b7 Tactics Explained", m.competition);
            } else {
                matches++;
            }
        }
        assertEquals(6, matches);
        assertEquals(5, tifo);
    }
}
