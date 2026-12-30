package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/** Licence records and the rule that a source cannot be used before its licence is recorded. */
public class MatchSourceRegisterTest {

    @Test
    public void every_entry_has_licence_attribution_and_scope() {
        for (MatchSourceRegister.Entry e : MatchSourceRegister.all()) {
            assertFalse(e.id, e.licence.isEmpty());
            assertFalse(e.id, e.attribution.isEmpty());
            assertFalse(e.id, e.scope.isEmpty());
        }
    }

    @Test
    public void open_data_sources_are_recorded_with_their_licences() {
        assertEquals(MatchSourceRegister.Use.DATA_PERSONAL, MatchSourceRegister.require("statsbomb").use);
        assertTrue(MatchSourceRegister.require("wyscout").licence.contains("CC BY 4.0"));
        assertTrue(MatchSourceRegister.require("idsse").licence.contains("CC BY 4.0"));
        assertTrue(MatchSourceRegister.require("openfootball").licence.contains("CC0"));
        assertTrue(MatchSourceRegister.require("statsbomb").attribution.contains("StatsBomb"));
    }

    @Test
    public void personal_sources_fetch_on_device_but_never_ship() {
        // Owner personal-use decision: Koora/StatsBomb/API-Football may
        // be fetched/cached/analysed on-device, never redistributed.
        assertEquals(MatchSourceRegister.Use.DATA_PERSONAL,
                MatchSourceRegister.require("koora").use);
        assertEquals(MatchSourceRegister.Use.DATA_PERSONAL,
                MatchSourceRegister.require("api-football").use);
        assertEquals(MatchSourceRegister.Use.LINK_ONLY,
                MatchSourceRegister.require("on-sport").use);
        assertTrue(PersonalUsePolicy.canFetchOnDevice("koora"));
        assertTrue(PersonalUsePolicy.canFetchOnDevice("statsbomb"));
        assertFalse(PersonalUsePolicy.canFetchOnDevice("on-sport"));
        assertFalse(PersonalUsePolicy.canRedistribute("koora"));
        assertFalse(PersonalUsePolicy.canRedistribute("statsbomb"));
        assertFalse(PersonalUsePolicy.canRedistribute("api-football"));
        assertTrue(PersonalUsePolicy.canRedistribute("openfootball"));
        assertTrue(PersonalUsePolicy.isPersonalOnly("koora"));
        assertTrue(MatchSourceRegister.require("koora").licence.contains("no scraping ban"));
    }

    @Test
    public void unrecorded_source_is_refused() {
        try {
            MatchSourceRegister.require("metrica");
            fail("an unrecorded source must not be usable");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("licence not recorded"));
        }
    }

    @Test
    public void events_cannot_come_from_a_link_only_source() {
        try {
            new SourceAvailability("on-sport", SourceAvailability.Kind.EVENTS, true, "", "", "");
            fail("a link-only source must not supply events");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("link-only"));
        }
        // Personal sources may supply scores/events on-device.
        new SourceAvailability("koora", SourceAvailability.Kind.SCORES, true, "1", "", "");
        new SourceAvailability("statsbomb", SourceAvailability.Kind.EVENTS, true, "1", "", "");
    }

    @Test
    public void a_link_cannot_come_from_an_open_data_source() {
        try {
            new SourceAvailability("wyscout", SourceAvailability.Kind.LINK, true, "", "", "");
            fail("an open data source is not a link");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("not link-only"));
        }
    }
}
