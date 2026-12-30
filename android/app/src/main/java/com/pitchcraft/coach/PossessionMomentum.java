package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/** Live-style territorial momentum timeline from event data.
 *  Rolling share of final-third vs defensive-third events; synced to
 *  guided chapters. Labelled event data — not live tracking.
 *
 *  Honesty (2026-12-30): the events carry no team field, so this share
 *  can never be "home possession" — it only says where the recorded
 *  events happened on the 120-unit pitch scale. Invalid inputs fail
 *  fast instead of inventing a share: previously a NaN minute returned
 *  a share over every event, a NaN window returned 1.0, infinite x
 *  counted as final-third, a NaN share labelled "0%", and a zero
 *  timeline step looped forever. */
public final class PossessionMomentum {
    public record Point(double minute, double homeShare) {} // 0..1, -1 = no data
    public record Chapter(double startMinute, String cue) {}
    /** Observed event counts behind a share, so the sample size is
     *  never hidden behind a percentage. */
    public record Counts(int finalThird, int defensiveThird) {
        public int total() { return finalThird + defensiveThird; }
    }

    /** Disclosed cap so a tiny step cannot hang or exhaust memory. */
    public static final int MAX_TIMELINE_POINTS = 10_000;
    /** Below this many observed events a share is a hint, not a read. */
    public static final int SMALL_SAMPLE_EVENTS = 10;

    private final List<EventReplay.Event> events;
    private final double windowMinutes;
    public PossessionMomentum(List<EventReplay.Event> events, double windowMinutes) {
        if (events == null || events.isEmpty()
                || !Double.isFinite(windowMinutes) || windowMinutes <= 0)
            throw new IllegalArgumentException("events+finite window required");
        for (EventReplay.Event e : events) {
            if (e == null || !Double.isFinite(e.second()) || e.second() < 0
                    || !Double.isFinite(e.x()) || e.x() < 0 || e.x() > 120)
                throw new IllegalArgumentException(
                        "event second/x must be finite, second >= 0, x in [0,120]");
        }
        this.events = List.copyOf(events); this.windowMinutes = windowMinutes;
    }

    private static void requireMinute(double minute) {
        if (!Double.isFinite(minute) || minute < 0)
            throw new IllegalArgumentException("minute must be finite and >= 0");
    }

    /** Observed final-/defensive-third event counts in the window
     *  ending at minute m (x>=80 vs x<=40 on the 120 scale). */
    public Counts countsAt(double minute) {
        requireMinute(minute);
        int fin = 0, def = 0;
        for (EventReplay.Event e : events) {
            double em = e.second() / 60.0;
            if (em > minute || em <= minute - windowMinutes) continue;
            if (e.x() >= 80) fin++;
            else if (e.x() <= 40) def++;
        }
        return new Counts(fin, def);
    }

    /** Territorial share: final-third events over final-+defensive-third
     *  events in the window ending at minute m. Returns -1 when no data
     *  — render "—", never invent. Not home possession: no team field. */
    public double territorialShareAt(double minute) {
        Counts c = countsAt(minute);
        return c.total() == 0 ? -1 : (double) c.finalThird() / c.total();
    }

    /** Legacy name kept for callers; same territorial share as
     *  {@link #territorialShareAt} — it is not a home-team share. */
    public double homeShareAt(double minute) {
        return territorialShareAt(minute);
    }

    public List<Point> timeline(double stepMinutes, double endMinute) {
        if (!Double.isFinite(stepMinutes) || stepMinutes <= 0)
            throw new IllegalArgumentException("step must be finite and > 0");
        requireMinute(endMinute);
        if (endMinute / stepMinutes > MAX_TIMELINE_POINTS)
            throw new IllegalArgumentException(
                    "timeline would exceed " + MAX_TIMELINE_POINTS + " points");
        List<Point> out = new ArrayList<>();
        for (double m = stepMinutes; m <= endMinute + 0.001; m += stepMinutes)
            out.add(new Point(m, territorialShareAt(m)));
        return out;
    }

    /** Chapter active at minute m, for syncing guided prompts to replay.
     *  Order-independent: the latest start at or before m wins, so an
     *  unsorted chapter list cannot silently pick the wrong cue. */
    public Chapter chapterAt(List<Chapter> chapters, double minute) {
        requireMinute(minute);
        if (chapters == null)
            throw new IllegalArgumentException("chapters required");
        Chapter active = null;
        for (Chapter c : chapters) {
            if (c == null || !Double.isFinite(c.startMinute())
                    || c.startMinute() < 0 || c.cue() == null)
                throw new IllegalArgumentException(
                        "chapter start must be finite and >= 0, cue required");
            if (c.startMinute() <= minute
                    && (active == null || c.startMinute() >= active.startMinute()))
                active = c;
        }
        return active;
    }

    public static String goldMinute(double minute) {
        requireMinute(minute);
        return String.valueOf((int) Math.floor(minute));
    }

    /** -1 is the no-data sentinel and renders "—"; any other value must
     *  be a real share in [0,1] — NaN previously labelled "0%". */
    public static String shareLabel(double share) {
        if (share == -1) return "—";
        if (!Double.isFinite(share) || share < 0 || share > 1)
            throw new IllegalArgumentException("share must be -1 or in [0,1]");
        return Math.round(share * 100) + "%";
    }

    /** Guided reading EN+DE: what the number is, a worked example, and
     *  the next step. Sample size and window are always stated; a small
     *  sample is named as a hint, and no-data renders "—", never 0%. */
    public String reading(double minute, boolean german) {
        Counts c = countsAt(minute);
        String window = trim(windowMinutes);
        if (c.total() == 0) {
            return german
                    ? "— Keine Ereignisse im Angriffs- oder Verteidigungsdrittel"
                            + " in den letzten " + window + " Min. vor Minute "
                            + goldMinute(minute) + ". Beispiel: erst wenn dort"
                            + " Ereignisse erfasst sind, entsteht ein Anteil."
                            + " Nächster Schritt: ein späteres Fenster wählen,"
                            + " statt 0 % zu lesen."
                    : "— No final- or defensive-third events in the last "
                            + window + " min before minute " + goldMinute(minute)
                            + ". Example: a share exists only once events are"
                            + " recorded there. Next step: pick a later window"
                            + " instead of reading 0%.";
        }
        String share = shareLabel(territorialShareAt(minute));
        String small = c.total() < SMALL_SAMPLE_EVENTS
                ? (german
                        ? " Nur " + c.total() + " Ereignisse — als Hinweis lesen,"
                                + " nicht als Befund."
                        : " Only " + c.total() + " events — read as a hint,"
                                + " not a finding.")
                : "";
        return german
                ? share + " der erfassten Ereignisse lagen im Angriffsdrittel ("
                        + c.finalThird() + " von " + c.total() + ", letzte "
                        + window + " Min.). Das ist Gebiet, nicht Ballbesitz der"
                        + " Heimmannschaft — die Ereignisse tragen kein Team."
                        + small + " Beispiel: 7 von 10 heißt 70 %, aber ein"
                        + " Ereignis mehr oder weniger verschiebt den Wert"
                        + " stark. Nächster Schritt: mit dem Nachbarfenster"
                        + " vergleichen und diese Ereignisse ansehen."
                : share + " of recorded events were in the final third ("
                        + c.finalThird() + " of " + c.total() + ", last "
                        + window + " min). This is territory, not home"
                        + " possession — the events carry no team." + small
                        + " Example: 7 of 10 reads 70%, but one event either"
                        + " way moves it a lot. Next step: compare the"
                        + " neighbouring window and watch those events.";
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
