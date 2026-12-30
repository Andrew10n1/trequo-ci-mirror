package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Club matches with no open event data, listed by their link only (match search, 16 Dec 2026).
 * Each entry says plainly that there is no data and points to the browser links, as R19 of
 * docs/match-analysis-requirements.md sets out: Koora first, ON Sport as the backup. Nothing
 * here is embedded, scraped or downloaded, and the date is left blank because no source in
 * the repo records it.
 */
final class ClubLinkMatches {

    private ClubLinkMatches() {
    }

    static List<IndexedMatch> all() {
        List<IndexedMatch> out = new ArrayList<>();
        IndexedMatch zamalekAlMasry = new IndexedMatch("", "Egyptian Premier League", "", "",
                "Zamalek", "Al Masry", null, null);
        zamalekAlMasry.addSource(new SourceAvailability("koora", SourceAvailability.Kind.LINK, true,
                "10529", "https://koora.now/en/video/10529-el-zamalek-vs-al-masry-full-match/",
                "First link (R19). Opens in the browser. Not embedded"));
        zamalekAlMasry.addSource(new SourceAvailability("on-sport", SourceAvailability.Kind.LINK, true,
                "xr7icLGNldI", "https://www.youtube.com/watch?v=xr7icLGNldI",
                "Backup link: broadcaster's full-match upload. Opens on YouTube. Not embedded"));
        out.add(zamalekAlMasry);
        return out;
    }
}
