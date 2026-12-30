package com.pitchcraft.coach;

/**
 * Owner decision 21 Dec 2026: Trequo is a personal, unpublished,
 * non-profit education/research app for one owner. That relaxes
 * licence handling to the maximum the sources themselves allow for
 * that use — and no further.
 *
 * <p>Three tiers, kept apart everywhere (register, UI labels, docs):
 * <ul>
 *   <li>{@link MatchSourceRegister.Use#DATA_OPEN} — openly licensed
 *   (CC0 / CC BY / ODbL / MIT). May be fetched, cached, analysed and,
 *   with attribution/share-alike where required, redistributed.</li>
 *   <li>{@link MatchSourceRegister.Use#DATA_PERSONAL} — personal
 *   research only (StatsBomb agreement, API-Football own key, Koora
 *   Now public pages). May be fetched at modest, robots-respecting
 *   rates, cached and analysed on this device only. Never bundled
 *   into a distributed build, never republished, never sold, never
 *   used commercially (including derived analysis where the source
 *   says so). Attribution and a link back travel with every row.</li>
 *   <li>{@link MatchSourceRegister.Use#LINK_ONLY} — open the page;
 *   do not fetch its data (video pages, official match centres).</li>
 * </ul>
 *
 * <p>Personal use does not create a licence where none exists:
 * sources with no grant at all (e.g. Metrica) stay excluded, video
 * is never captured/downloaded/frame-analysed from a publisher
 * player, paywalls/logins/rate limits are never circumvented, and
 * robots-disallowed paths (Koora {@code /api/}, {@code /live/},
 * {@code /tab/}, {@code ?q=}) are never fetched. If this app is
 * ever distributed or monetised, every DATA_PERSONAL source and
 * every cached/bundled byte from one must be removed or separately
 * permissioned first.
 */
final class PersonalUsePolicy {

    static final String LABEL =
            "Personal education/research only — unpublished, non-profit, "
            + "one owner. Personal-use sources are fetched and cached on "
            + "this device only and must not be redistributed or used "
            + "commercially.";

    static final String DISTRIBUTION_BLOCK =
            "Do not distribute a build, APK, export or dataset containing "
            + "personal-use source data (StatsBomb, API-Football, Koora Now) "
            + "without removing it or getting written permission first.";

    private PersonalUsePolicy() {}

    /** True when the source may be fetched/cached/analysed on-device. */
    static boolean canFetchOnDevice(String sourceId) {
        MatchSourceRegister.Entry e = MatchSourceRegister.get(sourceId);
        return e != null && e.use != MatchSourceRegister.Use.LINK_ONLY;
    }

    /** True only for openly licensed sources that may be redistributed. */
    static boolean canRedistribute(String sourceId) {
        return MatchSourceRegister.isShippable(sourceId);
    }

    /** True when rows must carry the personal-use-only label. */
    static boolean isPersonalOnly(String sourceId) {
        MatchSourceRegister.Entry e = MatchSourceRegister.get(sourceId);
        return e != null && e.use == MatchSourceRegister.Use.DATA_PERSONAL;
    }

    static String rowLabel(String sourceId) {
        return rowLabel(sourceId, false);
    }

    static String rowLabel(String sourceId, boolean german) {
        if (isPersonalOnly(sourceId)) {
            return german
                    ? "Nur persönlicher Gebrauch (dieses Gerät, nicht "
                            + "weitergeben)."
                    : "Personal-use only (this device, do not redistribute).";
        }
        if (canRedistribute(sourceId)) {
            return german
                    ? "Offen lizenziert; Namensnennung gilt."
                    : "Openly licensed; attribution applies.";
        }
        return german
                ? "Nur Link; Quellseite öffnen."
                : "Link only; open the source page.";
    }
}
