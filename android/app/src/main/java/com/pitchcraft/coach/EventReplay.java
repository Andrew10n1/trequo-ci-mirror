package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Animated pitch replay from event data + freeze frames.
 *  Honesty: dots are freeze-frame positions at event moments, interpolated
 *  between events for motion. This is NOT player tracking and must be
 *  labelled "event data" wherever rendered. */
public final class EventReplay {
    public enum Source { STATSBOMB, WYSCOUT_CC_BY }
    public record Dot(double x, double y, boolean home, boolean actor) {}
    public record Frame(double second, List<Dot> dots, String label, boolean interpolated) {}
    public record Event(double second, String type, double x, double y,
                        double endX, double endY, List<Dot> freeze) {}

    private final Source source;
    private final List<Event> events;
    public EventReplay(Source source, List<Event> events) {
        if (source == null || events == null || events.isEmpty())
            throw new IllegalArgumentException("source+events required");
        List<Event> s = new ArrayList<>(events);
        s.sort((a, b) -> Double.compare(a.second(), b.second()));
        this.source = source; this.events = Collections.unmodifiableList(s);
    }
    public String honestyLabel() {
        return source == Source.STATSBOMB
            ? "Event data · StatsBomb" : "Event data · Wyscout CC BY";
    }
    public String notTrackingLabel() { return "Not tracking"; }
    /** Kind for guards and tests: event data. A tracking clip answers
     *  "tracking" ({@code PitchReplayClip.Clip.dataKind()}) and is never
     *  rendered under this label. */
    public String dataKind() { return "event"; }
    /** Frame at time t: exact freeze frame at an event, else interpolated
     *  between neighbouring freeze frames and flagged interpolated. */
    public Frame frameAt(double t) {
        Event prev = null, next = null;
        for (Event e : events) {
            if (e.second() <= t) prev = e;
            if (e.second() > t && next == null) next = e;
        }
        if (prev == null) prev = events.get(0);
        if (Math.abs(prev.second() - t) < 0.001 || next == null
                || prev.freeze() == null || next.freeze() == null
                || prev.freeze().size() != next.freeze().size()) {
            List<Dot> dots = prev.freeze() != null ? prev.freeze()
                : List.of(new Dot(prev.x(), prev.y(), true, true));
            return new Frame(t, dots, prev.type(), false);
        }
        double f = (t - prev.second()) / (next.second() - prev.second());
        List<Dot> dots = new ArrayList<>();
        for (int i = 0; i < prev.freeze().size(); i++) {
            Dot a = prev.freeze().get(i), b = next.freeze().get(i);
            dots.add(new Dot(a.x() + (b.x() - a.x()) * f,
                             a.y() + (b.y() - a.y()) * f, a.home(), a.actor()));
        }
        return new Frame(t, dots, prev.type(), true);
    }
    public double duration() { return events.get(events.size() - 1).second(); }
    public int eventCount() { return events.size(); }
}
