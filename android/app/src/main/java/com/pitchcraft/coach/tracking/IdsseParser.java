package com.pitchcraft.coach.tracking;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.SAXParserFactory;

/**
 * Parser for IDSSE-data (github.com/spoho-datascience/idsse-data):
 * synchronised TRACAB tracking + DFL event data for 7 Bundesliga /
 * 2. Bundesliga matches, 2022/23 season.
 *
 * Data files live on the HuggingFace mirror `pysport/idsse-data` (the
 * original figshare URLs are broken — see kloppy's release notes and
 * the tracking lane NOTES.md). Per match, three XML files:
 * - `DFL_02_01_matchinformation_<COM>_DFL-MAT-<id>.xml` (~12 KB)
 * - `DFL_03_02_events_raw_<COM>_DFL-MAT-<id>.xml` (~700 KB)
 * - `DFL_04_03_positions_raw_observed_<COM>_DFL-MAT-<id>.xml` (~400 MB!)
 *
 * Coordinate systems (verified live 5 Dec 2026 against match J03WMX,
 * 1. FC Köln vs FC Bayern München, and cross-checked against kloppy's
 * Sportec coordinate systems):
 * - Tracking frames: centre-origin metres, y bottom-to-top — canonical
 *   up to pitch size. Ball FrameSet has TeamId="BALL"; referees have
 *   TeamId="referee" and are skipped.
 * - Events: origin BOTTOM-LEFT corner, x in [0, L], y in [0, W],
 *   y bottom-to-top. Kick-off is at (52.5, 34.0) = the centre spot.
 *
 * The positions file is ~400 MB: {@link #parsePositions} streams it with SAX and
 * only keeps frames inside the requested window. Never load it whole.
 *
 * Licence: CC BY 4.0 — credit the DFL and cite Bassek et al. (2025),
 * Scientific Data 12:195, doi:10.1038/s41597-025-04505-y.
 * See {@link TrackingLicences#IDSSE}.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
public final class IdsseParser {

    /** Metadata parsed from the matchinformation XML. */
    public static final class MatchMeta {
        public final String matchId;
        public final String competition;
        public final String matchDay;
        public final String season;
        public final String kickoffIso;
        public final String homeTeamName;
        public final String homeTeamId;
        public final String awayTeamName;
        public final String awayTeamId;
        public final String result;
        public final Pitch pitch;
        public final Map<String, TrackedPlayer> playersByPersonId;
        /**
         * Period-1 sides from the KickOff event (`TeamLeft`/`TeamRight`).
         * Filled in by {@link #parseEvents}; the home team is assumed to
         * attack +x in period 1 when unknown — see the tracking lane NOTES.md.
         */
        public final AttackDirection homeAttacksPeriod1;

        public MatchMeta(String matchId, String competition, String matchDay, String season,
                         String kickoffIso, String homeTeamName, String homeTeamId,
                         String awayTeamName, String awayTeamId, String result, Pitch pitch,
                         Map<String, TrackedPlayer> playersByPersonId,
                         AttackDirection homeAttacksPeriod1) {
            this.matchId = matchId;
            this.competition = competition;
            this.matchDay = matchDay;
            this.season = season;
            this.kickoffIso = kickoffIso;
            this.homeTeamName = homeTeamName;
            this.homeTeamId = homeTeamId;
            this.awayTeamName = awayTeamName;
            this.awayTeamId = awayTeamId;
            this.result = result;
            this.pitch = pitch;
            this.playersByPersonId = playersByPersonId;
            this.homeAttacksPeriod1 = homeAttacksPeriod1;
        }

        public MatchMeta(String matchId, String competition, String matchDay, String season,
                         String kickoffIso, String homeTeamName, String homeTeamId,
                         String awayTeamName, String awayTeamId, String result, Pitch pitch,
                         Map<String, TrackedPlayer> playersByPersonId) {
            this(matchId, competition, matchDay, season, kickoffIso, homeTeamName, homeTeamId,
                    awayTeamName, awayTeamId, result, pitch, playersByPersonId,
                    AttackDirection.PLUS_X);
        }

        public TrackedMatch toTrackedMatch(SnapshotInfo snapshot) {
            List<Integer> scoreParts = new ArrayList<>();
            if (result != null) {
                for (String part : result.split(":")) {
                    Integer value = SkillCornerParser.parseIntOrNull(part.trim());
                    if (value != null) scoreParts.add(value);
                }
            }
            return new TrackedMatch(
                    TrackingSource.IDSSE,
                    matchId,
                    homeTeamName,
                    awayTeamName,
                    homeTeamId,
                    awayTeamId,
                    kickoffIso,
                    scoreParts.size() > 0 ? scoreParts.get(0) : null,
                    scoreParts.size() > 1 ? scoreParts.get(1) : null,
                    Pitch.STANDARD,
                    new ArrayList<>(playersByPersonId.values()),
                    25.0,
                    homeAttacksPeriod1,
                    snapshot);
        }
    }

    private IdsseParser() {
    }

    /** Parse the matchinformation XML (small file — DOM). */
    public static MatchMeta parseMatchInformation(String xml) throws Exception {
        org.w3c.dom.Document doc = XmlUtil.parseXml(xml);
        Element root = doc.getDocumentElement();
        Element matchInfo = XmlUtil.firstChild(root, "MatchInformation");
        if (matchInfo == null) {
            throw new IllegalArgumentException("IDSSE matchinformation has no MatchInformation element");
        }
        Element general = XmlUtil.firstChild(matchInfo, "General");
        Element environment = XmlUtil.firstChild(matchInfo, "Environment");
        Double pitchLengthParsed = environment == null
                ? null : SkillCornerParser.parseDoubleOrNull(environment.getAttribute("PitchX"));
        Double pitchWidthParsed = environment == null
                ? null : SkillCornerParser.parseDoubleOrNull(environment.getAttribute("PitchY"));
        double pitchLength = pitchLengthParsed == null ? 105.0 : pitchLengthParsed;
        double pitchWidth = pitchWidthParsed == null ? 68.0 : pitchWidthParsed;

        Map<String, TrackedPlayer> players = new LinkedHashMap<>();
        String homeTeamName = "";
        String homeTeamId = "";
        String awayTeamName = "";
        String awayTeamId = "";
        for (Element teamElm : XmlUtil.descendants(matchInfo, "Team")) {
            String role = teamElm.getAttribute("Role");
            String teamId = teamElm.getAttribute("TeamId");
            String teamName = teamElm.getAttribute("TeamName");
            TeamSide team;
            if ("home".equals(role)) {
                team = TeamSide.HOME;
                homeTeamName = teamName;
                homeTeamId = teamId;
            } else if ("guest".equals(role)) {
                team = TeamSide.AWAY;
                awayTeamName = teamName;
                awayTeamId = teamId;
            } else {
                continue;
            }
            for (Element playerElm : XmlUtil.descendants(teamElm, "Player")) {
                String personId = SkillCornerParser.emptyToNull(playerElm.getAttribute("PersonId"));
                if (personId == null) continue;
                String displayName = SkillCornerParser.emptyToNull(playerElm.getAttribute("Shortname"));
                if (displayName == null) {
                    List<String> parts = new ArrayList<>();
                    String first = SkillCornerParser.emptyToNull(playerElm.getAttribute("FirstName"));
                    String last = SkillCornerParser.emptyToNull(playerElm.getAttribute("LastName"));
                    if (first != null) parts.add(first);
                    if (last != null) parts.add(last);
                    String joined = join(parts, " ");
                    displayName = joined.isEmpty() ? null : joined;
                }
                players.put(personId, new TrackedPlayer(
                        personId,
                        team,
                        teamId,
                        SkillCornerParser.parseIntOrNull(playerElm.getAttribute("ShirtNumber")),
                        displayName,
                        SkillCornerParser.emptyToNull(playerElm.getAttribute("PlayingPosition")),
                        "true".equals(playerElm.getAttribute("Starting"))));
            }
        }

        return new MatchMeta(
                general == null ? "" : general.getAttribute("MatchId"),
                general == null ? null : SkillCornerParser.emptyToNull(general.getAttribute("CompetitionName")),
                general == null ? null : SkillCornerParser.emptyToNull(general.getAttribute("MatchDay")),
                general == null ? null : SkillCornerParser.emptyToNull(general.getAttribute("Season")),
                general == null ? null : SkillCornerParser.emptyToNull(general.getAttribute("KickoffTime")),
                homeTeamName,
                homeTeamId,
                awayTeamName,
                awayTeamId,
                general == null ? null : SkillCornerParser.emptyToNull(general.getAttribute("Result")),
                new Pitch(pitchLength, pitchWidth),
                players);
    }

    private static String join(List<String> parts, String separator) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(separator);
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    /** Events + the period-1 orientation, parsed from the events XML (DOM, ~700 KB). */
    public static final class EventsResult {
        public final List<TrackingEvent> events;
        /** Home attack direction in period 1, from the KickOff TeamLeft/TeamRight. */
        public final AttackDirection homeAttacksPeriod1;

        public EventsResult(List<TrackingEvent> events, AttackDirection homeAttacksPeriod1) {
            this.events = events;
            this.homeAttacksPeriod1 = homeAttacksPeriod1;
        }
    }

    /**
     * Parse the events_raw XML.
     *
     * Each `<Event>` carries `X-Source-Position`/`Y-Source-Position` (the
     * event location) and `X-Position`/`Y-Position` (the end location, e.g.
     * where a pass went). The child element name is the event type
     * (`KickOff`, `Play`, …); `<Play>` carries `Player`, `Team`,
     * `Evaluation`, and a sub-element such as `<Pass>` or `<Shot>`.
     * Event times are wall-clock `EventTime`s; game-clock seconds are
     * derived from the first-half kick-off time.
     */
    public static EventsResult parseEvents(String xml, MatchMeta meta) throws Exception {
        org.w3c.dom.Document doc = XmlUtil.parseXml(xml);
        Element root = doc.getDocumentElement();
        List<Element> eventElms = XmlUtil.descendants(root, "Event");

        // Kick-off time of period 1, for the game clock.
        Long kickoffMillis = null;
        AttackDirection homeAttacksPeriod1 = AttackDirection.PLUS_X;
        for (Element eventElm : eventElms) {
            for (int i = 0; i < eventElm.getChildNodes().getLength(); i++) {
                Node node = eventElm.getChildNodes().item(i);
                if (node instanceof Element && "KickOff".equals(node.getNodeName())) {
                    String teamLeft = ((Element) node).getAttribute("TeamLeft");
                    String teamRight = ((Element) node).getAttribute("TeamRight");
                    // TeamLeft defends the left goal in period 1, so it
                    // attacks +x. Home attacks +x iff home is TeamLeft.
                    if (teamLeft.equals(meta.homeTeamId)) {
                        homeAttacksPeriod1 = AttackDirection.PLUS_X;
                    } else if (teamRight.equals(meta.homeTeamId)) {
                        homeAttacksPeriod1 = AttackDirection.MINUS_X;
                    } else {
                        homeAttacksPeriod1 = AttackDirection.PLUS_X;
                    }
                    kickoffMillis = parseEventTime(eventElm.getAttribute("EventTime"));
                    break;
                }
            }
            if (kickoffMillis != null) break;
        }

        List<TrackingEvent> events = new ArrayList<>();
        for (Element eventElm : eventElms) {
            String eventId = SkillCornerParser.emptyToNull(eventElm.getAttribute("EventId"));
            if (eventId == null) continue;
            Long eventMillis = parseEventTime(eventElm.getAttribute("EventTime"));
            double timeSeconds = (eventMillis != null && kickoffMillis != null)
                    ? (eventMillis - kickoffMillis) / 1000.0 : 0.0;
            String type = "UNKNOWN";
            String subtype = null;
            TeamSide team = null;
            String playerId = null;
            // GameSection lives on the child element (KickOff/Play/...).
            int period = 1;
            for (int i = 0; i < eventElm.getChildNodes().getLength(); i++) {
                Node node = eventElm.getChildNodes().item(i);
                if (!(node instanceof Element)) continue;
                Element child = (Element) node;
                type = child.getNodeName();
                period = "secondHalf".equals(child.getAttribute("GameSection")) ? 2 : 1;
                // The event is a chain: KickOff > Play > Pass. Team/Player
                // live on <Play>, the subtype is the DEEPEST element
                // (Pass, not Play). Walk the single-child chain and take
                // the first Team/Player found, and the deepest name.
                List<Element> chain = new ArrayList<>();
                Element current = child;
                while (true) {
                    chain.add(current);
                    Element onlyChild = null;
                    int childCount = 0;
                    for (int j = 0; j < current.getChildNodes().getLength(); j++) {
                        Node sub = current.getChildNodes().item(j);
                        if (sub instanceof Element) {
                            childCount++;
                            onlyChild = (Element) sub;
                        }
                    }
                    if (childCount == 1 && onlyChild != null) {
                        current = onlyChild;
                    } else {
                        break;
                    }
                }
                for (Element element : chain) {
                    String playTeam = element.getAttribute("Team");
                    if (team == null && !playTeam.isEmpty()) {
                        if (playTeam.equals(meta.homeTeamId)) team = TeamSide.HOME;
                        else if (playTeam.equals(meta.awayTeamId)) team = TeamSide.AWAY;
                        else team = null;
                    }
                    String playPlayer = element.getAttribute("Player");
                    if (playerId == null && !playPlayer.isEmpty()) playerId = playPlayer;
                    String section = element.getAttribute("GameSection");
                    if ("secondHalf".equals(section)) period = 2;
                }
                Element deepest = chain.get(chain.size() - 1);
                subtype = deepest.getNodeName().equals(type) ? null : deepest.getNodeName();
                break;
            }
            Double fromX = SkillCornerParser.parseDoubleOrNull(eventElm.getAttribute("X-Source-Position"));
            Double fromY = SkillCornerParser.parseDoubleOrNull(eventElm.getAttribute("Y-Source-Position"));
            Double toX = SkillCornerParser.parseDoubleOrNull(eventElm.getAttribute("X-Position"));
            Double toY = SkillCornerParser.parseDoubleOrNull(eventElm.getAttribute("Y-Position"));
            Pitch pitch = meta.pitch;
            String playerName = null;
            if (playerId != null) {
                TrackedPlayer player = meta.playersByPersonId.get(playerId);
                if (player != null) playerName = player.displayName;
            }
            events.add(new TrackingEvent(
                    eventId,
                    period,
                    timeSeconds,
                    type,
                    subtype,
                    team,
                    playerId,
                    playerName,
                    (fromX != null && fromY != null)
                            ? PitchMapping.idsseEventToCanonical(fromX, fromY, pitch.lengthMeters, pitch.widthMeters)
                            : null,
                    (toX != null && toY != null)
                            ? PitchMapping.idsseEventToCanonical(toX, toY, pitch.lengthMeters, pitch.widthMeters)
                            : null,
                    null,
                    null));
        }
        return new EventsResult(events, homeAttacksPeriod1);
    }

    /**
     * Parse an ISO-8601 event time (e.g. "2023-05-27T15:30:12.230+02:00")
     * to epoch millis. Returns null when unparseable.
     */
    public static Long parseEventTime(String iso) {
        if (iso == null || iso.isEmpty()) return null;
        try {
            return OffsetDateTime.parse(iso).toInstant().toEpochMilli();
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(iso).toInstant(ZoneOffset.UTC).toEpochMilli();
            } catch (Exception e2) {
                return null;
            }
        }
    }

    // ------------------------------------------------------------ positions --

    /** Result of a windowed positions parse. */
    public static final class PositionsResult {
        public final List<TrackingFrame> frames;
        /** True when the window cap stopped the parse early. */
        public final boolean truncated;

        public PositionsResult(List<TrackingFrame> frames, boolean truncated) {
            this.frames = frames;
            this.truncated = truncated;
        }
    }

    /**
     * Stream the positions_raw XML and keep only frames in
     * {@code fromFrame}..{@code toFrame} (DFL frame numbers, which start at 10000).
     *
     * The file is organised as one `<FrameSet>` per object per half
     * (players, ball with TeamId="BALL", referees with TeamId="referee"),
     * each holding that object's `<Frame N T X Y D S A M/>` sequence. A
     * frame number therefore recurs once per object, so frames are
     * accumulated in a map keyed by frame number and emitted sorted at the
     * end. The map only ever holds the requested window (bounded by
     * {@code maxFrames}); when the window is full the parse stops and
     * {@link PositionsResult#truncated} is true.
     *
     * Frame time: (N - firstFrameOfPeriod) / 25. The first frame number of
     * each period is learned from the data (the first N seen for that
     * period). `M` is the detection flag (1 = measured); `S` is speed m/s.
     */
    public static PositionsResult parsePositions(InputStream input, MatchMeta meta) throws Exception {
        return parsePositions(input, meta, 0L, Long.MAX_VALUE, 25 * 60 * 5);
    }

    public static PositionsResult parsePositions(InputStream input, MatchMeta meta,
                                                 long fromFrame, long toFrame) throws Exception {
        return parsePositions(input, meta, fromFrame, toFrame, 25 * 60 * 5);
    }

    public static PositionsResult parsePositions(InputStream input, MatchMeta meta,
                                                 long fromFrame, long toFrame,
                                                 int maxFrames) throws Exception {
        PositionsHandler handler = new PositionsHandler(meta, fromFrame, toFrame, maxFrames);
        SAXParserFactory factory = SAXParserFactory.newInstance();
        // Best-effort XXE hardening; a parser without the feature still
        // parses (the files are local data, not untrusted network XML).
        if (!trySetSaxFeature(factory,
                "http://apache.org/xml/features/disallow-doctype-decl", true)) {
            throw new IllegalStateException("XML parser cannot disallow DOCTYPE; refusing to parse.");
        }
        trySetSaxFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
        trySetSaxFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
        factory.setNamespaceAware(false);
        factory.newSAXParser().parse(input, handler);
        return new PositionsResult(handler.frames(), handler.truncated);
    }

    /**
     * Best-effort XXE hardening on a {@link SAXParserFactory}. Returns true when
     * the feature was set, false when the parser does not support it.
     * The failure is a value, not a swallowed exception.
     */
    static boolean trySetSaxFeature(SAXParserFactory factory, String name, boolean value) {
        try {
            factory.setFeature(name, value);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static final class PositionsHandler extends DefaultHandler {
        private static final class FrameBuilder {
            final long frameIndex;
            final int period;
            final Map<String, TrackedObject> players = new LinkedHashMap<>();
            TrackedObject ball;

            FrameBuilder(long frameIndex, int period) {
                this.frameIndex = frameIndex;
                this.period = period;
            }
        }

        private final MatchMeta meta;
        private final long fromFrame;
        private final long toFrame;
        private final int maxFrames;
        private final Map<Long, FrameBuilder> byFrame = new LinkedHashMap<>();
        private final Map<Integer, Long> periodFirstFrame = new LinkedHashMap<>();
        private int currentPeriod;
        private String currentObjectId;
        private boolean currentIsBall;
        private boolean currentSkip = true;
        boolean truncated;

        PositionsHandler(MatchMeta meta, long fromFrame, long toFrame, int maxFrames) {
            this.meta = meta;
            this.fromFrame = fromFrame;
            this.toFrame = toFrame;
            this.maxFrames = maxFrames;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            if (truncated) return;
            if ("FrameSet".equals(qName)) {
                String section = attributes == null ? "" : valueOrEmpty(attributes.getValue("GameSection"));
                if ("firstHalf".equals(section)) currentPeriod = 1;
                else if ("secondHalf".equals(section)) currentPeriod = 2;
                else currentPeriod = 0;
                String teamId = attributes == null ? "" : valueOrEmpty(attributes.getValue("TeamId"));
                currentIsBall = "BALL".equals(teamId);
                if (currentIsBall) {
                    currentObjectId = "BALL";
                } else {
                    currentObjectId = attributes == null ? null : attributes.getValue("PersonId");
                }
                // Referees (TeamId="referee") and unknown periods are skipped.
                currentSkip = currentPeriod == 0 || currentObjectId == null || currentObjectId.isEmpty()
                        || "referee".equals(teamId);
            } else if ("Frame".equals(qName)) {
                if (currentSkip || currentObjectId == null) return;
                Long n = attributes == null
                        ? null : SkillCornerParser.parseLongOrNull(attributes.getValue("N"));
                if (n == null) return;
                // Track the true first frame of each period from EVERY
                // frame seen (even outside the window), so timeSeconds
                // is relative to the period start, not the window start.
                Long knownFirst = periodFirstFrame.get(currentPeriod);
                if (knownFirst == null || n < knownFirst) {
                    periodFirstFrame.put(currentPeriod, n);
                }
                if (n < fromFrame || n > toFrame) return;
                Double x = SkillCornerParser.parseDoubleOrNull(attributes.getValue("X"));
                Double y = SkillCornerParser.parseDoubleOrNull(attributes.getValue("Y"));
                if (x == null || y == null) return;
                if (byFrame.size() >= maxFrames && !byFrame.containsKey(n)) {
                    truncated = true;
                    return;
                }
                PitchPoint point = PitchMapping.idsseTrackingToCanonical(
                        x, y, meta.pitch.lengthMeters, meta.pitch.widthMeters);
                boolean detected = !"0".equals(attributes.getValue("M"));
                Double speed = SkillCornerParser.parseDoubleOrNull(attributes.getValue("S"));
                TrackedObject tracked = new TrackedObject(point, detected, speed);
                FrameBuilder builder = byFrame.get(n);
                if (builder == null) {
                    builder = new FrameBuilder(n, currentPeriod);
                    byFrame.put(n, builder);
                }
                if (currentIsBall) {
                    builder.ball = tracked;
                } else {
                    builder.players.put(currentObjectId, tracked);
                }
            }
        }

        private static String valueOrEmpty(String value) {
            return value == null ? "" : value;
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if ("FrameSet".equals(qName)) {
                currentObjectId = null;
                currentIsBall = false;
                currentSkip = true;
            }
        }

        List<TrackingFrame> frames() {
            List<FrameBuilder> builders = new ArrayList<>(byFrame.values());
            builders.sort((a, b) -> Long.compare(a.frameIndex, b.frameIndex));
            List<TrackingFrame> out = new ArrayList<>();
            for (FrameBuilder builder : builders) {
                Long periodStart = periodFirstFrame.get(builder.period);
                if (periodStart == null) periodStart = builder.frameIndex;
                out.add(new TrackingFrame(
                        builder.frameIndex,
                        (builder.frameIndex - periodStart) / 25.0,
                        builder.period,
                        builder.players,
                        builder.ball,
                        null,
                        null));
            }
            return out;
        }
    }
}
