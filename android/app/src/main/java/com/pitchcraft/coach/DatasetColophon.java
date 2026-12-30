package com.pitchcraft.coach;

import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Dataset colophon + "last verified" stamps (transform lane 7b, P3-3, 11 Dec 2026).
 *
 * Every live-data surface should say where its numbers come from and when they
 * were last checked. This class is the metadata: it reads the bundled
 * canonical_library.json header (licence, verifiedOn, verifiedHow, fetchRule)
 * with JSON-null-safe reads, and falls back to the values that file itself
 * records when the asset cannot be read — the fallback is dated and sourced in
 * its comment, never silent. {@link VerifiedStampView} renders it; a surface
 * whose data was never verified fails soft as a quiet note, never an error banner.
 *
 * <p>Lane C (12 Dec 2026) wired the stamp into every studio/archive screen and
 * split the semantics honestly: {@link Kind#DATASET} surfaces (opposition audit,
 * set-piece studio) carry the StatsBomb verification date, while
 * {@link Kind#OWN_RECORD} surfaces (season archive, cross-match trends) show the
 * learner's own logged record — those numbers were entered on this device and
 * checked against no external source, so their stamp says "your own record ·
 * last entry", never "verified".
 */
final class DatasetColophon {
    /** The canonical library as bundled: 12 verified matches, checked 5 Dec 2026. */
    static final String CANONICAL_VERIFIED_ON = "2026-12-05";
    static final String CANONICAL_VERIFIED_HOW =
            "Every match id was read live from the StatsBomb matches index at "
            + "github.com/hudl/open-data (data/matches/{competition_id}/{season_id}.json) "
            + "on 5 Dec 2026. Every anchored moment event id was resolved against the "
            + "downloaded data/events/{match_id}.json file. Scores, dates and stages are "
            + "as listed in the index.";
    static final String CANONICAL_FETCH_RULE =
            "Full event data is fetched live per match on demand (StatsBombRefresh). "
            + "Only the France-Croatia 2018 trimmed sample ships bundled.";

    /** What a stamp is claiming: an external dataset checked on a date, or the
     *  learner's own record, which nobody verified. */
    enum Kind { DATASET, OWN_RECORD }

    static final class Meta {
        Kind kind = Kind.DATASET;
        String source = "";
        String sourceUrl = "";
        String licence = "";
        /** ISO yyyy-MM-dd of the last verification; "" when never verified. */
        String verifiedOn = "";
        String verifiedHow = "";
        String fetchRule = "";
        String trainTestNote = "";
        int matchCount;

        boolean verified() {
            return verifiedOn != null && !verifiedOn.isEmpty();
        }
    }

    private DatasetColophon() {
    }

    /** Metadata for the canonical library, read from the bundled file's own header. */
    static Meta canonical(JSONObject file) {
        Meta m = new Meta();
        m.source = StatsBombStore.SOURCE;
        m.sourceUrl = CanonicalLibrary.SOURCE_URL;
        m.licence = CanonicalLibrary.LICENCE;
        m.matchCount = CanonicalLibrary.EXPECTED_MATCHES;
        m.trainTestNote = "These 12 matches are the training set. Transfer is measured "
                + "only on matches outside this list.";
        m.fetchRule = CANONICAL_FETCH_RULE;
        if (file == null) {
            // Asset unreadable: keep the dated fallback below, and say so in verifiedHow.
            m.verifiedOn = CANONICAL_VERIFIED_ON;
            m.verifiedHow = CANONICAL_VERIFIED_HOW + " (Bundled file could not be re-read in this build; "
                    + "this line repeats what the file records.)";
            return m;
        }
        String licence = str(file, "licence");
        if (!licence.isEmpty()) m.licence = licence;
        String verifiedOn = str(file, "verifiedOn");
        if (!verifiedOn.isEmpty()) m.verifiedOn = verifiedOn;
        String verifiedHow = str(file, "verifiedHow");
        if (!verifiedHow.isEmpty()) m.verifiedHow = verifiedHow;
        String fetchRule = str(file, "fetchRule");
        if (!fetchRule.isEmpty()) m.fetchRule = fetchRule;
        String split = str(file, "trainTestSplit");
        if (!split.isEmpty()) m.trainTestNote = split;
        m.matchCount = CanonicalLibrary.EXPECTED_MATCHES;
        if (m.verifiedOn.isEmpty()) m.verifiedOn = CANONICAL_VERIFIED_ON;
        if (m.verifiedHow.isEmpty()) m.verifiedHow = CANONICAL_VERIFIED_HOW;
        return m;
    }

    /** Metadata for one stored StatsBomb match: verified = it was refreshed from the repo. */
    static Meta storedMatch(StatsBombStore.Match match) {
        Meta m = new Meta();
        m.source = StatsBombStore.SOURCE;
        m.sourceUrl = StatsBombStore.SOURCE_URL;
        m.licence = CanonicalLibrary.LICENCE;
        m.fetchRule = CANONICAL_FETCH_RULE;
        if (match != null && match.refreshedAtMs > 0) {
            m.verifiedOn = new SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(new Date(match.refreshedAtMs));
            m.verifiedHow = "Event data fetched live from github.com/hudl/open-data on that date.";
        }
        return m;
    }

    /** Metadata for a set of stored StatsBomb matches: verified on the most recent
     *  refresh among them; never refreshed (or none stored) stays unverified. */
    static Meta storedMatches(java.util.List<StatsBombStore.Match> matches) {
        StatsBombStore.Match latest = null;
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m != null && m.refreshedAtMs > 0
                        && (latest == null || m.refreshedAtMs > latest.refreshedAtMs)) latest = m;
            }
        }
        return storedMatch(latest);
    }

    /** Metadata for the learner's own record: the latest entry date, no verification claim. */
    static Meta ownRecord(long latestEntryAtMs, String source) {
        Meta m = new Meta();
        m.kind = Kind.OWN_RECORD;
        m.source = source == null ? "" : source;
        m.verifiedHow = "Entered by you on this device; not checked against an external source.";
        if (latestEntryAtMs > 0) {
            m.verifiedOn = new SimpleDateFormat("yyyy-MM-dd", Locale.UK)
                    .format(new Date(latestEntryAtMs));
        }
        return m;
    }

    /** "Last verified 5 Dec 2026" — or the quiet fail-soft line when never verified.
     *  An own-record stamp never says "verified": it names the last entry instead. */
    static String stampLine(Meta meta) {
        if (meta != null && meta.kind == Kind.OWN_RECORD) {
            return meta.verified()
                    ? "Your own record — last entry " + formatIsoDate(meta.verifiedOn)
                    : "Your own record — no entries yet";
        }
        if (meta == null || !meta.verified()) return "Not verified yet — showing the stored copy";
        return "Last verified " + formatIsoDate(meta.verifiedOn);
    }

    /** "2026-12-05" -> "5 Dec 2026". An unparseable value is returned as-is, never blanked. */
    static String formatIsoDate(String iso) {
        if (iso == null || iso.isEmpty()) return "";
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.UK).parse(iso);
            return new SimpleDateFormat("d MMM yyyy", Locale.UK).format(d);
        } catch (ParseException e) {
            return iso;
        }
    }

    /** JSON-null-safe string read (same rule as CanonicalLibrary: isNull agrees on both runtimes). */
    static String str(JSONObject o, String key) {
        return o.isNull(key) ? "" : o.optString(key, "");
    }
}
