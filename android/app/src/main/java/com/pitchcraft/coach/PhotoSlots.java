package com.pitchcraft.coach;

/**
 * Meaning slots for the coaches and Arsenal (photo-immersion lane,
 * 12 Dec 2026). Until now Guardiola, Klopp, Cruyff, Bielsa and Arsenal
 * existed only inside the rotating Football-world band; they had no UI
 * place of their own. Each slot below fixes one subject to one place by
 * meaning — the spot never changes subject, only the photograph inside it
 * rotates (several per spot where the set has them, day-shifted start,
 * same rule as {@link ClubPhotoSpots}).
 *
 * <p>Licence honesty: the bundled coach/Arsenal files are UNVERIFIED in
 * {@link PhotoLicence}, so a slot shows, in order: a verified bundled
 * photo of the subject, else a free-licence Commons photo of the subject
 * (ClubPhotoFeed rules), else the slot's verified fallback hero with the
 * subject named in type. It never shows an unverified file and never
 * pretends the fallback hero depicts the subject.
 *
 * <p>Pure Java: slot table + rotation math, unit-tested on a plain JVM.
 */
final class PhotoSlots {

    static final class Slot {
        final String id;
        /** ClubPhotoSpots id whose subject/photo set this slot owns. */
        final String spotId;
        /** Host page key the slot belongs on (anchor list in PR body). */
        final String hostPage;
        /** Editorial headline shown over the photo. */
        final String headline;
        /** One-line meaning: why this subject owns this place. */
        final String meaning;
        /** Verified drawable shown while no verified subject photo exists. */
        final String fallbackDrawable;

        Slot(String id, String spotId, String hostPage, String headline,
             String meaning, String fallbackDrawable) {
            this.id = id;
            this.spotId = spotId;
            this.hostPage = hostPage;
            this.headline = headline;
            this.meaning = meaning;
            this.fallbackDrawable = fallbackDrawable;
        }
    }

    static final Slot[] SLOTS = {
            new Slot("slot-guardiola-model", "guardiola", "model",
                    "Build the game.",
                    "Guardiola owns the game model: positional play starts here.",
                    "photo_pitch_night"),
            new Slot("slot-klopp-matchday", "klopp", "matchday",
                    "Press with conviction.",
                    "Klopp owns matchday: pressing, energy, the touchline.",
                    "photo_stadium_aerial"),
            new Slot("slot-cruyff-learn", "cruyff", "learn",
                    "See it first.",
                    "Cruyff owns Learn: philosophy before drills.",
                    "hero_lernen"),
            new Slot("slot-bielsa-analyse", "bielsa", "analyse",
                    "Study everything.",
                    "Bielsa owns Analyse: opposition, detail, obsession.",
                    "photo_pitch_aerial"),
            new Slot("slot-arsenal-create", "arsenal", "create",
                    "Build the week.",
                    "Arsenal owns Create: the training-ground week, planned.",
                    "photo_ball_grass"),
    };

    private PhotoSlots() {
    }

    static Slot byId(String id) {
        for (Slot s : SLOTS) if (s.id.equals(id)) return s;
        return null;
    }

    static Slot forHost(String hostPage) {
        for (Slot s : SLOTS) if (s.hostPage.equals(hostPage)) return s;
        return null;
    }

    /**
     * Which photo of a set is shown: visits advance through the set, the
     * day shifts the start. A one-photo set always returns 0; an empty
     * set returns -1 (slot falls back, never shows a gap).
     */
    static int rotationIndex(int setSize, long day, int visit) {
        if (setSize <= 0) return -1;
        long step = Math.floorMod(day, (long) setSize) + Math.floorMod(visit, (long) setSize);
        return (int) Math.floorMod(step, (long) setSize);
    }
}
