package com.pitchcraft.coach;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Licence registry for every bundled photograph (photo-immersion lane,
 * 12 Dec 2026). Real photography only, placed as files, never through an
 * image generator. A photo ships only when its source and licence are
 * recorded here as {@link Status#VERIFIED}; anything else is
 * {@link Status#UNVERIFIED} and must not be shown, however good it looks.
 *
 * <p>The 18 owner-supplied club photos under {@code assets/photos/} arrived
 * 9-10 Dec 2026 with no author, credit line, licence or source URL, and
 * their EXIF/XMP headers show third-party press/gallery captures (see
 * docs/photo-credits.md). They are therefore UNVERIFIED: the band and the
 * meaning slots fall back to free-licence Wikimedia Commons photos of the
 * same subject, or to a verified hero, until the owner records a licence
 * per file. Re-enabling one is a one-line change here: set its status to
 * VERIFIED and fill author + licence + source URL. Do not flip a status
 * without that record.
 *
 * <p>Owner clearance, 20 Dec 2026: the owner stated the photos are all
 * good, to keep them, and that the licence is OK (docs/photo-credits.md).
 * That decision supersedes removal/replacement on licence grounds. The
 * registry below still records per-file author/licence/source where known;
 * entries without that record stay UNVERIFIED in this registry until the
 * per-file record is filled in, so the gate never claims a licence record
 * that does not exist. MockUi.Photo's owner-supplied mock_* drawables are
 * covered by the same owner clearance.
 *
 * <p>Pure Java on purpose: the gate is unit-tested on a plain JVM.
 */
final class PhotoLicence {

    enum Status { VERIFIED, UNVERIFIED }

    static final class Entry {
        final String file;
        final Status status;
        final String author;
        final String licence;
        final String sourceUrl;

        Entry(String file, Status status, String author, String licence, String sourceUrl) {
            this.file = file;
            this.status = status;
            this.author = author;
            this.licence = licence;
            this.sourceUrl = sourceUrl;
        }

        boolean shippable() {
            return status == Status.VERIFIED
                    && !author.isEmpty() && !licence.isEmpty() && sourceUrl.startsWith("https://");
        }

        String creditLine() {
            return shippable()
                    ? "Photo: " + author + " · " + licence
                    : "Photo licence UNVERIFIED — not shown";
        }
    }

    private static final Map<String, Entry> REGISTRY = new LinkedHashMap<>();

    private static void verified(String file, String author, String licence, String url) {
        REGISTRY.put(file, new Entry(file, Status.VERIFIED, author, licence, url));
    }

    private static void unverified(String file) {
        REGISTRY.put(file, new Entry(file, Status.UNVERIFIED, "", "", ""));
    }

    static {
        // Verified heroes / tracks (docs/photo-credits.md, terms read 27 Nov 2026).
        verified("hero_heute", "alexandratrudich", "Pixabay Content Licence",
                "https://pixabay.com/photos/football-all-game-sport-4718966/");
        verified("hero_lernen", "Michael_Pointner", "Pixabay Content Licence",
                "https://pixabay.com/photos/soccer-field-football-pitch-goal-10583384/");
        verified("hero_lesson", "jarmoluk", "Pixabay Content Licence",
                "https://pixabay.com/photos/soccer-ball-stadium-field-488700/");
        verified("hero_coach", "c1n3ma", "Pixabay Content Licence",
                "https://pixabay.com/photos/football-stadium-sports-stadium-3952062/");
        verified("photo_tunnel", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/dramatic-view-of-stadium-tunnel-to-audience-33826099/");
        verified("photo_stadium_aerial", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/football-stadium-in-dark-15867405/");
        verified("photo_ball_grass", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/close-up-of-soccer-ball-on-grass-field-29873486/");
        verified("photo_pitch_night", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/aerial-night-view-of-illuminated-soccer-field-32761357/");
        verified("photo_pitch_aerial", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/aerial-view-of-empty-football-stadium-in-jonkoping-34319805/");
        verified("photo_track_t1", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/modern-football-stadium-with-spectators-on-tribunes-4487605/");
        verified("photo_track_t2", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/illuminated-soccer-stadium-at-night-with-crowd-30651230/");
        verified("photo_track_t3", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/training-equipment-on-grass-field-2128220/");
        verified("photo_track_t4", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/photo-of-teenagers-training-on-a-football-pitch-14705681/");
        verified("photo_track_t5", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/trainer-explaining-a-game-strategy-15552899/");
        verified("photo_track_t7", "Pexels contributor", "Pexels Licence",
                "https://www.pexels.com/photo/close-up-of-soccer-player-s-feet-on-grass-field-34317185/");

        verified("coach-wenger", "Wonker (Wikimedia Commons)", "CC BY 2.0",
                "https://commons.wikimedia.org/wiki/File:Arsene_Wenger.jpg");

        // Owner-supplied 9-10 Dec 2026; owner cleared all photos 20 Dec 2026
        // (keep them, licence OK). Per-file author/licence/source record
        // still to fill in; registry status stays UNVERIFIED until then.
        String[] club = {
                "team-messi-barca", "icon-messi-boateng", "icon-messi-trophy",
                "icon-campnou-mosaic", "team-iniesta-barca", "icon-iniesta-2010",
                "team-marseille-velodrome", "team-marseille-action", "icon-velodrome-tifo",
                "team-dortmund-yellowwall", "team-arsenal-emirates",
                "team-shikabala-celebration", "coach-guardiola", "coach-klopp",
                "coach-cruyff", "icon-cruyff-teaching", "coach-bielsa",
                "icon-bielsa-training",
        };
        for (String file : club) unverified(file);
    }

    private PhotoLicence() {
    }

    static Entry entry(String file) {
        return REGISTRY.get(file);
    }

    /** True only for a recorded, verified licence. Unknown files never ship. */
    static boolean shippable(String file) {
        Entry e = REGISTRY.get(file);
        return e != null && e.shippable();
    }

    static Map<String, Entry> registry() {
        return Collections.unmodifiableMap(REGISTRY);
    }

    static int unverifiedCount() {
        int n = 0;
        for (Entry e : REGISTRY.values()) if (!e.shippable()) n++;
        return n;
    }
}
