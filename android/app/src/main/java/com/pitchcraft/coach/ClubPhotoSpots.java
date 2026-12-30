package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which photo belongs where: one fixed subject per place, several photos per subject.
 *
 * <p>Every place that shows a photo (a spot) is assigned to exactly one club or person and never changes it; the
 * assignment is by meaning. What rotates is only the photograph: each spot steps through its own subject's photos,
 * one per visit, with the starting photo shifted by the day so the band looks different tomorrow. A spot with a
 * single photo shows that photo every time until more are bundled for it.
 *
 * <p>Photo files are bundled under {@code assets/photos/<name>.webp} and are named here, so adding a photo to a set is
 * one line in this table and one file in the assets. A photo named here but not yet bundled is simply not shown; for
 * the subjects with free-licence Commons coverage the place falls back to live {@link ClubPhotoFeed} photos of the
 * same subject rather than showing a gap.
 */
final class ClubPhotoSpots {

    /** One fixed place and the one club or person it always shows. */
    static final class Spot {
        /** Stable id, used by callers and tests. */
        final String id;
        /** The fixed club or person; never reassigned at runtime. */
        final String subject;
        /** Line shown over the photo: the fixed subject, not the photo. */
        final String label;
        /** A qualification that must always accompany the subject (empty when none). */
        final String note;
        /** Bundled photo file names of this subject, in order. Never empty. */
        final List<String> photos;
        /** Commons search topic used only while this spot has no bundled photo. */
        final String commonsTopic;

        Spot(String id, String subject, String label, String note, String commonsTopic, String... photos) {
            this.id = id;
            this.subject = subject;
            this.label = label;
            this.note = note;
            this.commonsTopic = commonsTopic;
            List<String> list = new ArrayList<>();
            Collections.addAll(list, photos);
            this.photos = Collections.unmodifiableList(list);
        }

        /** True when this spot has more than one photo, so there is something to rotate through. */
        boolean rotates() {
            return photos.size() > 1;
        }
    }

    /**
     * Bundled photos shown outside the club spot strip. The Learn chapter cover loads
     * {@code coach-wenger} directly through {@link AssetPhoto}; it is named here so the
     * bundled-photo registry accounts for every file under assets/photos/.
     */
    static final String[] NON_SPOT_BUNDLED_PHOTOS = { "coach-wenger" };

    /**
     * The assignment, in display order. A spot keeps its subject for the life of the app; only
     * {@link #photoIndex} decides which photograph of that subject is on screen.
     */
    static final Spot[] SPOTS = {
            new Spot("messi", "Lionel Messi", "Lionel Messi · FC Barcelona", "", "Lionel Messi",
                    "team-messi-barca", "icon-messi-boateng", "icon-messi-trophy"),
            new Spot("barcelona", "FC Barcelona", "FC Barcelona · Camp Nou", "", "FC Barcelona",
                    "icon-campnou-mosaic", "team-messi-barca", "team-iniesta-barca"),
            new Spot("iniesta", "Andrés Iniesta", "Andrés Iniesta · FC Barcelona", "", "Andrés Iniesta",
                    "team-iniesta-barca", "icon-iniesta-2010"),
            new Spot("marseille", "Olympique de Marseille", "Olympique de Marseille · Vélodrome", "",
                    "Olympique de Marseille",
                    "team-marseille-velodrome", "team-marseille-action", "icon-velodrome-tifo"),
            new Spot("dortmund", "Borussia Dortmund", "Borussia Dortmund · Yellow Wall", "",
                    "Borussia Dortmund", "team-dortmund-yellowwall"),
            new Spot("arsenal", "Arsenal", "Arsenal · Emirates Stadium", "", "",
                    "team-arsenal-emirates"),
            new Spot("shikabala", "Shikabala", "Shikabala · Zamalek",
                    "Former captain and Zamalek legend, retired July 2025.", "Shikabala",
                    "team-shikabala-celebration"),
            new Spot("guardiola", "Pep Guardiola", "Pep Guardiola", "", "",
                    "coach-guardiola"),
            new Spot("klopp", "Jürgen Klopp", "Jürgen Klopp", "", "",
                    "coach-klopp"),
            new Spot("cruyff", "Johan Cruyff", "Johan Cruyff", "", "",
                    "coach-cruyff", "icon-cruyff-teaching"),
            new Spot("bielsa", "Marcelo Bielsa", "Marcelo Bielsa", "", "",
                    "coach-bielsa", "icon-bielsa-training"),
    };

    private ClubPhotoSpots() {
    }

    static Spot byId(String id) {
        for (Spot s : SPOTS) if (s.id.equals(id)) return s;
        return null;
    }

    /**
     * Which of the spot's own photos is shown: visits of the same spot advance through its set, and the day shifts
     * where the set starts, so a spot seen once a day shows a different photo each day. A one-photo set always
     * returns 0.
     */
    static int photoIndex(Spot spot, long day, int visit) {
        if (spot == null || spot.photos.isEmpty()) return -1;
        int n = spot.photos.size();
        long step = Math.floorMod(day, (long) n) + Math.floorMod(visit, (long) n);
        return (int) Math.floorMod(step, (long) n);
    }

    /** The photo file name on screen for this spot at this visit on this day, or null for an unknown spot. */
    static String photoAt(Spot spot, long day, int visit) {
        int i = photoIndex(spot, day, visit);
        return i < 0 ? null : spot.photos.get(i);
    }

    /** Every bundled photo name used by any spot, mapped to the spot ids that use it. */
    static Map<String, List<String>> filesBySpot() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (Spot s : SPOTS) {
            for (String file : s.photos) {
                List<String> owners = map.get(file);
                if (owners == null) {
                    owners = new ArrayList<>();
                    map.put(file, owners);
                }
                owners.add(s.id);
            }
        }
        return map;
    }

    /** Asset path of a bundled photo, relative to the assets root. */
    static String assetPath(String fileName) {
        return "photos/" + fileName + ".webp";
    }
}
