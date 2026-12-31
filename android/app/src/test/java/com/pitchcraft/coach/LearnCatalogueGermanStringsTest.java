package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;

import androidx.test.core.app.ApplicationProvider;

import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Learn catalogue room EN+DE (Learn2 whole-family redesign,
 * 2026-12-30, base dbd4a51a): the catalogue chrome under the
 * hero (academy title, shortcut lines, search, empty plaque,
 * toggles, Decide/Feedback, journey strip) was hardcoded
 * English until first tap. It now resolves from
 * strings_learn_catalogue.xml in both languages from the
 * first frame. German is du-form.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnCatalogueGermanStringsTest {

    private static Context localized(String language) {
        Context base = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(new Locale(language));
        return base.createConfigurationContext(config);
    }

    private static final int[] RES = {
            R.string.learn_catalogue_academy_title,
            R.string.learn_catalogue_touchline,
            R.string.learn_catalogue_train,
            R.string.learn_catalogue_search_hint,
            R.string.learn_catalogue_empty_title,
            R.string.learn_catalogue_empty_body,
            R.string.learn_catalogue_hide_library,
            R.string.learn_catalogue_train_review_closed,
            R.string.learn_catalogue_see_section,
            R.string.learn_catalogue_decide,
            R.string.learn_catalogue_feedback,
            R.string.learn_catalogue_journey_session,
            R.string.learn_catalogue_journey_decision,
            R.string.learn_cover_track,
            R.string.learn_cover_proficient,
            R.string.learn_cover_complete,
            R.string.learn_panel_competencies,
            R.string.learn_panel_mastery,
            R.string.learn_panel_capstone,
            R.string.learn_panel_open_capstones,
            R.string.learn_panel_revision,
            R.string.learn_panel_evidence,
            R.string.learn_artefact_next_step,
            R.string.learn_recall_title,
            R.string.learn_recall_correct,
            R.string.learn_recall_next,
            R.string.learn_recall_finish,
            R.string.learn_recall_done,
            R.string.learn_recall_concept_label,
            R.string.learn_journey_state_done,
            R.string.learn_journey_state_locked,
            R.string.learn_journey_tap_open,
            R.string.learn_journey_tap_unlock,
            R.string.learn_journey_session_today,
            R.string.learn_chapter_heading,
            // German residual2: catalogue/track/revision chrome that
            // was hardcoded English in LearnHub. No-arg entries only;
            // learn_catalogue_format_label is FORMAT in both
            // languages, so it cannot join the not-equals list.
            R.string.learn_catalogue_coachk_evidence,
            R.string.learn_catalogue_coachk_evidence_sub,
            R.string.learn_catalogue_idea_label,
            R.string.learn_catalogue_sources_label,
            R.string.learn_catalogue_practice_task,
            // German residual3: Coaching Feed chrome, no-arg entries.
            R.string.learn_catalogue_feed_back,
            R.string.learn_catalogue_feed_title,
            R.string.learn_catalogue_feed_refreshing,
            R.string.learn_catalogue_feed_refresh_icon,
            R.string.learn_catalogue_feed_loading_title,
            R.string.learn_catalogue_feed_loading_body,
            R.string.learn_catalogue_feed_offline_title,
            R.string.learn_catalogue_feed_empty_title,
            R.string.learn_catalogue_feed_offline_body,
            R.string.learn_catalogue_feed_empty_body,
            R.string.learn_catalogue_feed_refresh,
            R.string.learn_catalogue_feed_ranked_kicker,
            R.string.learn_catalogue_feed_read_badge,
            R.string.learn_catalogue_feed_saved_badge,
            R.string.learn_catalogue_feed_quick_read,
            R.string.learn_catalogue_feed_saved_remove,
            R.string.learn_catalogue_feed_save_reading_room,
            R.string.learn_catalogue_feed_fewer_cd,
            R.string.learn_catalogue_feed_refresh_failed,
            R.string.learn_catalogue_feed_no_connection,
            R.string.learn_catalogue_feed_showing_cached_suffix,
            R.string.learn_catalogue_feed_retry,
            R.string.learn_catalogue_feed_hubs_title,
            R.string.learn_catalogue_feed_hub_fifa_sub,
            R.string.learn_catalogue_feed_hub_dfb_sub,
            R.string.learn_catalogue_feed_hub_uefa_sub,
            R.string.learn_catalogue_feed_hub_fa_sub,
            R.string.learn_catalogue_feed_hub_official,
            R.string.learn_catalogue_mission_back_feed,
            R.string.learn_catalogue_mission_title,
            R.string.learn_catalogue_mission_worked_title,
            R.string.learn_catalogue_mission_predict_title,
            R.string.learn_catalogue_mission_predict_body,
            R.string.learn_catalogue_mission_predict_hint,
            R.string.learn_catalogue_mission_open_prediction,
            R.string.learn_catalogue_mission_just_read,
            R.string.learn_catalogue_mission_stage_guided,
            R.string.learn_catalogue_mission_stage_try_own,
            R.string.learn_catalogue_mission_stage_feedback,
            R.string.learn_catalogue_mission_worked_example,
            R.string.learn_catalogue_mission_starter_principle,
            R.string.learn_catalogue_mission_starter_condition,
            R.string.learn_catalogue_mission_starter_match,
            R.string.learn_catalogue_mission_finish_title,
            R.string.learn_catalogue_mission_extraction_hint,
            R.string.learn_catalogue_mission_application_hint,
            R.string.learn_catalogue_mission_file_evidence,
            R.string.learn_catalogue_mission_write_principle,
            R.string.learn_catalogue_mission_note_mechanism,
            R.string.learn_catalogue_mission_note_condition,
            R.string.learn_catalogue_mission_note_application,
            R.string.learn_catalogue_mission_coachk_title,
            R.string.learn_catalogue_mission_back_feed_button,
            R.string.learn_catalogue_mission_skip_paywalled,
            R.string.learn_catalogue_mission_in_progress,
            R.string.learn_catalogue_mission_open_from_list,
            R.string.learn_catalogue_mission_resurface_title,
            R.string.learn_catalogue_mission_recall_hint,
            R.string.learn_catalogue_mission_check_recall,
            R.string.learn_catalogue_mission_write_remember,
            R.string.learn_catalogue_mission_credit_suffix,
            R.string.learn_catalogue_mission_saved_gone,
            R.string.learn_catalogue_mission_saved_source,
            // German residual5: article viewer chrome + generated feed
            // text. Pressing/Feed are German loanwords identical to EN,
            // so they are pinned below instead of joining not-equals.
            R.string.learn_catalogue_article_back,
            R.string.learn_catalogue_article_open_browser,
            R.string.learn_catalogue_article_done_reading,
            R.string.learn_catalogue_article_cant_read,
            R.string.learn_catalogue_feed_age_today,
            R.string.learn_catalogue_feed_age_just_now,
            R.string.learn_catalogue_feed_tag_build_up,
            R.string.learn_catalogue_feed_tag_defending,
            R.string.learn_catalogue_feed_tag_transitions,
            R.string.learn_catalogue_feed_tag_set_pieces,
            R.string.learn_catalogue_feed_tag_goalkeeping,
            R.string.learn_catalogue_feed_tag_analysis,
            R.string.learn_catalogue_feed_tag_session_design,
            R.string.learn_catalogue_feed_tag_leadership,
            R.string.learn_catalogue_feed_tag_youth_development,
            R.string.learn_catalogue_feed_tag_match_management,
            R.string.learn_catalogue_feed_tag_recruitment,
            R.string.learn_catalogue_feed_tag_general,
            R.string.learn_catalogue_feed_axis_observation,
            R.string.learn_catalogue_feed_axis_interpretation,
            R.string.learn_catalogue_feed_axis_falsification,
            R.string.learn_catalogue_feed_axis_principle,
    };

    @Test public void catalogueStringsResolveInBothLanguages() {
        Context en = localized("en");
        Context de = localized("de");
        for (int res : RES) {
            assertNotEquals(en.getString(res), de.getString(res));
        }
        // EN wording pinned where hub tests / routes read it.
        assertEquals("Search tracks and lessons",
                en.getString(R.string.learn_catalogue_search_hint));
        assertEquals("Lernpfade und Lektionen durchsuchen",
                de.getString(R.string.learn_catalogue_search_hint));
        assertEquals("Browse all 12 tracks →",
                en.getResources().getQuantityString(
                        R.plurals.learn_catalogue_browse_tracks, 12, 12));
        assertEquals("Alle 12 Lernpfade ansehen →",
                de.getResources().getQuantityString(
                        R.plurals.learn_catalogue_browse_tracks, 12, 12));
        // Track spoken row keeps the EN shape hub tests match on.
        String cd = en.getResources().getQuantityString(
                R.plurals.learn_catalogue_track_cd, 40,
                1, "Foundations", "Purpose", 2, 40,
                en.getString(R.string.learn_catalogue_track_cd_next, "Scanning"));
        assertTrue(cd.startsWith("Track 1, Foundations."));
        assertTrue(cd.endsWith("Tap to expand or collapse."));
        String cdDe = de.getResources().getQuantityString(
                R.plurals.learn_catalogue_track_cd, 40,
                1, "Foundations", "Purpose", 2, 40, "");
        assertTrue(cdDe.startsWith("Lernpfad 1,"));
        // Learn3 cover + panel copy resolves EN+DE first frame.
        assertEquals("Track", en.getString(R.string.learn_cover_track));
        assertEquals("Lernpfad", de.getString(R.string.learn_cover_track));
        String coverCd = en.getResources().getQuantityString(
                R.plurals.learn_cover_cd, 40,
                1, "Foundations", 2, 40, "Next · Scanning");
        assertTrue(coverCd.startsWith("Track 1, Foundations."));
        String coverCdDe = de.getResources().getQuantityString(
                R.plurals.learn_cover_cd, 40,
                1, "Foundations", 2, 40, "Weiter · Scanning");
        assertTrue(coverCdDe.startsWith("Lernpfad 1,"));
        // Learn4 artefact next-step resolves EN+DE first frame.
        assertEquals("Next step: Quiz \u2014 strengthen this source.",
                en.getString(R.string.learn_artefact_next_step, "Quiz"));
        assertEquals("N\u00e4chster Schritt: Quiz st\u00e4rken.",
                de.getString(R.string.learn_artefact_next_step, "Quiz"));
        // Learn5 recall room copy resolves EN+DE first frame.
        assertEquals("Quick recall",
                en.getString(R.string.learn_recall_title));
        assertEquals("Kurze Wiederholung",
                de.getString(R.string.learn_recall_title));
        assertTrue(en.getString(R.string.learn_recall_counter,
                1, 3, "Scanning").startsWith("Question 1 of 3"));
        assertTrue(de.getString(R.string.learn_recall_counter,
                1, 3, "Scanning").startsWith("Frage 1 von 3"));
        assertTrue(de.getString(R.string.learn_recall_wrong, "Pressen")
                .startsWith("Nicht diese."));
        // Learn6 index/folio spoken copy resolves EN+DE.
        assertEquals("Scene 02 of 05",
                en.getString(R.string.learn_scene_folio, "02", "05"));
        assertEquals("Szene 02 von 05",
                de.getString(R.string.learn_scene_folio, "02", "05"));
        assertEquals("Scene 2 of 5",
                en.getString(R.string.learn_scene_folio_cd, 2, 5));
        assertTrue(de.getString(R.string.learn_scene_folio_cd, 2, 5)
                .startsWith("Szene 2 von 5"));
        assertEquals("Locked",
                en.getString(R.string.learn_journey_state_locked));
        assertEquals("Gesperrt",
                de.getString(R.string.learn_journey_state_locked));
        // Learn7 chapter index copy resolves EN+DE.
        assertEquals("First chapters",
                en.getString(R.string.learn_chapter_heading));
        assertEquals("Erste Kapitel",
                de.getString(R.string.learn_chapter_heading));
        assertEquals("Track 01 \u00b7 chapter 2",
                en.getString(R.string.learn_chapter_folio, "01", "2"));
        assertEquals("Lernpfad 01 \u00b7 Kapitel 2",
                de.getString(R.string.learn_chapter_folio, "01", "2"));
        assertTrue(en.getString(R.string.learn_chapter_cd, 2, "Scanning")
                .startsWith("Chapter 2: Scanning."));
        assertTrue(de.getString(R.string.learn_chapter_cd, 2, "Scanning")
                .startsWith("Kapitel 2: Scanning."));
        assertEquals("Competencies you build. Tap to expand.",
                en.getString(R.string.learn_panel_expand_cd,
                        en.getString(R.string.learn_panel_competencies)));
        // German residual2 formatted chrome, EN shape pinned and DE
        // resolved (not silent English).
        assertEquals("Finish Scanning to unlock Pressing.",
                en.getString(R.string.learn_catalogue_unlock_toast,
                        "Scanning", "Pressing"));
        assertEquals("Schlie\u00dfe Scanning ab, um Pressing freizuschalten.",
                de.getString(R.string.learn_catalogue_unlock_toast,
                        "Scanning", "Pressing"));
        assertEquals("CHAPTER 2",
                en.getString(R.string.learn_catalogue_chapter_label, 2));
        assertEquals("KAPITEL 2",
                de.getString(R.string.learn_catalogue_chapter_label, 2));
        assertEquals("Chapter 2, Scanning, 1 lesson. Tap to expand.",
                en.getResources().getQuantityString(
                        R.plurals.learn_catalogue_chapter_cd_expand,
                        1, 2, "Scanning", 1));
        assertEquals("Kapitel 2, Scanning, 3 Lektionen. Tippe, um zuzuklappen.",
                de.getResources().getQuantityString(
                        R.plurals.learn_catalogue_chapter_cd_collapse,
                        3, 2, "Scanning", 3));
        assertEquals("Revision due, 2 lessons, oldest first",
                en.getResources().getQuantityString(
                        R.plurals.learn_catalogue_revision_due_cd, 2, 2));
        assertEquals("Wiederholung f\u00e4llig, 2 Lektionen, \u00e4lteste zuerst",
                de.getResources().getQuantityString(
                        R.plurals.learn_catalogue_revision_due_cd, 2, 2));
        assertEquals("finish 03 Scanning first",
                en.getString(R.string.learn_catalogue_locked_hint_numbered,
                        "03", "Scanning"));
        assertEquals("schlie\u00dfe zuerst 03 Scanning ab",
                de.getString(R.string.learn_catalogue_locked_hint_numbered,
                        "03", "Scanning"));
        // German residual3 formatted feed chrome, EN shape pinned
        // byte-identical to the old hardcoded literals, DE resolved.
        assertEquals("Coaching Feed",
                en.getString(R.string.learn_catalogue_feed_title));
        assertEquals("Coaching-Feed",
                de.getString(R.string.learn_catalogue_feed_title));
        assertEquals("6 stories \u00b7 recency, coaching relevance, your current work",
                en.getString(R.string.learn_catalogue_feed_ranked_sub, 6));
        assertTrue(de.getString(R.string.learn_catalogue_feed_ranked_sub, 6)
                .startsWith("Geschichten: 6"));
        assertEquals("Show 4 more stories",
                en.getString(R.string.learn_catalogue_feed_more_cd, 4));
        assertEquals("Weitere Geschichten anzeigen: 4",
                de.getString(R.string.learn_catalogue_feed_more_cd, 4));
        assertEquals("Showing saved articles from 09:41 \u2014 checking for new stories\u2026",
                en.getString(R.string.learn_catalogue_feed_status_saved_checking,
                        en.getString(R.string.lint_a_learn_articles_from, "09:41")));
        assertTrue(de.getString(R.string.learn_catalogue_feed_status_saved,
                de.getString(R.string.lint_a_learn_articles_from, "09:41"))
                .startsWith("Gespeicherte Artikel werden angezeigt vom 09:41"));
        assertEquals("Last updated 09:41.",
                en.getString(R.string.learn_catalogue_feed_status_last_updated, "09:41"));
        assertEquals("Zuletzt aktualisiert: 09:41.",
                de.getString(R.string.learn_catalogue_feed_status_last_updated, "09:41"));
        // German residual4 article mission + reading room, EN shape
        // pinned byte-identical to the old hardcoded literals.
        assertEquals("Article mission",
                en.getString(R.string.learn_catalogue_mission_title));
        assertEquals("Artikel-Mission",
                de.getString(R.string.learn_catalogue_mission_title));
        assertEquals("Guided mission",
                en.getString(R.string.learn_catalogue_mission_stage_guided));
        assertEquals("Gef\u00fchrte Mission",
                de.getString(R.string.learn_catalogue_mission_stage_guided));
        assertEquals("Competency: Pressing",
                en.getString(R.string.learn_catalogue_mission_competency, "Pressing"));
        assertEquals("Kompetenz: Pressing",
                de.getString(R.string.learn_catalogue_mission_competency, "Pressing"));
        assertEquals("Extraction rubric 5/6 \u2014 principle 2/2 \u00b7 condition 1/2 "
                        + "\u00b7 application 2/2",
                en.getString(R.string.learn_catalogue_mission_rubric_line, 5, 2, 1, 2));
        assertTrue(de.getString(R.string.learn_catalogue_mission_rubric_line, 5, 2, 1, 2)
                .startsWith("Extraktions-Rubrik 5/6"));
        assertEquals("\nFiled under Pressing. Credit: extraction + application "
                        + "\u2014 not article mastery.\nIt resurfaces in 3 days: "
                        + "re-state the principle from memory.",
                en.getString(R.string.learn_catalogue_mission_filed, "Pressing"));
        assertTrue(de.getString(R.string.learn_catalogue_mission_filed, "Pressing")
                .startsWith("\nAbgelegt unter Pressing."));
        assertTrue(en.getString(R.string.learn_catalogue_mission_coachk_prompt,
                        "T", "Pressing", "p", "e", "a")
                .contains("judge only my reasoning"));
        assertTrue(de.getString(R.string.learn_catalogue_mission_coachk_prompt,
                        "T", "Pressing", "p", "e", "a")
                .contains("beurteile nur meine Begr\u00fcndung"));
        assertEquals("Reading room \u2014 saved (3)",
                en.getString(R.string.learn_catalogue_mission_reading_room_title, 3));
        assertEquals("Leseraum \u2014 gespeichert (3)",
                de.getString(R.string.learn_catalogue_mission_reading_room_title, 3));
        assertTrue(en.getString(R.string.learn_catalogue_mission_worked_example)
                .startsWith("Worked example (not from this article):"));
        assertTrue(de.getString(R.string.learn_catalogue_mission_worked_example)
                .startsWith("Beispiel (nicht aus diesem Artikel):"));

        // German residual5 article viewer + generated feed text, EN
        // pinned byte-identical to the old hardcoded literals.
        assertEquals("Back", en.getString(R.string.learn_catalogue_article_back));
        assertEquals("Zur\u00fcck", de.getString(R.string.learn_catalogue_article_back));
        assertEquals("Open in browser",
                en.getString(R.string.learn_catalogue_article_open_browser));
        assertEquals("Im Browser \u00f6ffnen",
                de.getString(R.string.learn_catalogue_article_open_browser));
        assertEquals("Done reading \u2014 extract the principle",
                en.getString(R.string.learn_catalogue_article_done_reading));
        assertTrue(de.getString(R.string.learn_catalogue_article_done_reading)
                .startsWith("Fertig gelesen"));
        assertEquals("Can\'t read this \u2014 skip, no penalty",
                en.getString(R.string.learn_catalogue_article_cant_read));
        assertEquals("pressing", en.getString(R.string.learn_catalogue_feed_tag_pressing));
        assertEquals("Pressing", de.getString(R.string.learn_catalogue_feed_tag_pressing));
        assertEquals("Feed", de.getString(R.string.learn_catalogue_feed_reason_fallback));
        assertEquals("2h ago", en.getString(R.string.learn_catalogue_feed_age_hours, 2));
        assertEquals("vor 2 Std.", de.getString(R.string.learn_catalogue_feed_age_hours, 2));
        assertEquals("For your pressing work",
                en.getString(R.string.learn_catalogue_feed_reason_for_your_work, "pressing"));
        assertEquals("F\u00fcr deine Pressing-Arbeit",
                de.getString(R.string.learn_catalogue_feed_reason_for_your_work, "Pressing"));
        assertEquals("Exercises falsification \u00b7 analysis",
                en.getString(R.string.learn_catalogue_feed_reason_exercises,
                        "falsification", "analysis"));
        assertEquals("Trainiert Falsifikation \u00b7 Analyse",
                de.getString(R.string.learn_catalogue_feed_reason_exercises,
                        "Falsifikation", "Analyse"));
        assertTrue(de.getString(R.string.learn_catalogue_mission_open_from_list)
                .contains("Fertig gelesen"));
    }
}
