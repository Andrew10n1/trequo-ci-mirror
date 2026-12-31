package com.pitchcraft.coach;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Live matchday surface (state-of-art lane B, 22 Dec 2026): pitch-side
 * one-tap tagging against a running match clock — kick-off / pause /
 * half-time / second half / full time, team toggle, six event buttons
 * (goal, chance, shot, turnover, set piece, sub) auto-stamped with the
 * minute, undo, live counts, alias minutes from starters + substitutions,
 * and a guided post-match step (review the chances, then MD+1).
 *
 * <p>Every mutation is persisted through {@link LiveMatchday} immediately,
 * so rotation and process death reopen on the same clock and tags; the
 * route is restorable in RouteRegistry and renders from the store alone.
 * Touch targets are pitch-side sized (event buttons 72dp, controls 64dp,
 * both above the 48dp floor), every control carries a TalkBack
 * contentDescription, the status line is a polite live region, and colours
 * come only from PremiumUi/TrequoTheme tokens. Strings EN+DE via
 * R.string.livematchday_*. The 1s clock tick updates only the clock text
 * and stops when the view detaches (leaving the route rebuilds the body).
 *
 * <p>Exhibit room (MatchLab10, 2026-12-30): the live room speaks the
 * MatchLab plaque grammar whole -- muted label and huge cream serif
 * headline, hand-counted uncertainty plaque above the figures, score as
 * plaque with shots/chances as data rows, every room (setup, clock,
 * tagging, summary, history/archive, opened match, full time) under a
 * hairline head, actions as plaque rows at pitch-side heights. Gold
 * exactly once: the hairline over the selected team row. No masthead,
 * stat cockpit, gold clock/next-step, primary/secondary button boxes,
 * tracked-caps kickers or glyph marks; selected state is a word EN+DE.
 * Handlers, phases, counts, persistence and strings unchanged.
 */
final class LiveMatchdayView {
    private static final int EVENT_DP = 72;
    private static final int CONTROL_DP = 64;

    private final Context c;
    private final LiveMatchday store;
    private final Runnable onReview;
    private final Runnable onMatchWeek;
    private final boolean german;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LiveMatchday.Match match;
    private LinearLayout root;
    private TextView clockView;
    private TextView minuteView;
    private String status = "";
    private boolean confirmPhase;     // half-time / full-time two-tap guard
    private boolean confirmDiscard;
    private int tickToken;
    // Draft field values survive in-place rebuilds (team toggle, tagging).
    private String draftOpponent = "";
    private String draftHalfLength = "45";
    private String draftStarters = "";
    private String draftOff = "";
    private String draftFormation = "";
    private LiveMatchday.Match openedMatch; // structured history view (F-18)
    private String selectedZone = ""; // pitch location for the next tag (optional)
    private String draftOn = "";
    private EditText opponentField;
    private EditText halfLengthField;
    private EditText startersField;
    private EditText formationField;
    private EditText offField;
    private EditText onField;

    private LiveMatchdayView(Context c, KeyValueStore kv, Runnable onReview, Runnable onMatchWeek) {
        this.c = c;
        this.store = new LiveMatchday(kv);
        this.onReview = onReview;
        this.onMatchWeek = onMatchWeek;
        this.german = "de".equals(Locale.getDefault().getLanguage());
    }

    static LinearLayout create(Context c, KeyValueStore kv, Runnable onReview, Runnable onMatchWeek) {
        LiveMatchdayView view = new LiveMatchdayView(c, kv, onReview, onMatchWeek);
        view.root = new LinearLayout(c);
        view.root.setOrientation(LinearLayout.VERTICAL);
        view.match = view.store.current();
        if (view.match == null && !view.store.currentUnreadable()) {
            view.match = new LiveMatchday.Match();
        }
        if (view.match != null) {
            view.draftOpponent = view.match.opponent;
            view.draftHalfLength = String.valueOf(view.match.halfLengthMin);
            StringBuilder sb = new StringBuilder();
            for (String s : view.match.starters) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(s);
            }
            view.draftStarters = sb.toString();
            view.draftFormation = view.match.formation;
        }
        view.rebuild();
        return view.root;
    }

    private void rebuild() {
        readDrafts();
        root.removeAllViews();
        clockView = null;
        minuteView = null;
        root.addView(MatchLabExhibit.label(c,
                c.getString(R.string.livematchday_title)));
        root.addView(MatchLabExhibit.displayHead(c,
                c.getString(R.string.livematchday_headline)));
        if (match == null) {   // unreadable stored blob: refuse, never overwrite
            root.addView(MatchLabExhibit.emptyPlaque(c,
                    c.getString(R.string.livematchday_corrupt_title),
                    c.getString(R.string.livematchday_corrupt)));
            return;
        }
        long now = System.currentTimeMillis();
        // Uncertainty above the figures, in words EN+DE: hand
        // tags only, no tracking, no prediction, unmade tags
        // withheld rather than invented.
        LinearLayout counted = MatchLabExhibit.plaque(c);
        counted.addView(MatchLabExhibit.label(c,
                MatchLabExhibit.liveWord("countedLabel", german)));
        counted.addView(MatchLabExhibit.plaqueLine(c, null,
                MatchLabExhibit.liveWord("countedBody", german)));
        counted.addView(MatchLabExhibit.plaqueLine(c, null,
                c.getString(R.string.livematchday_honesty)));
        root.addView(counted);
        // Chain + capability plaques (matchlab21) above the
        // score and every figure: pitch-side notes feed
        // principles, model, simulation and feedback, and only
        // hand-tagged facts are shown, never tracking claims.
        root.addView(MatchLabExhibit.chainStrip(c, german));
        root.addView(MatchLabExhibit.capabilityPlaque(c, german));
        String score = match.goals(LiveMatchday.TEAM_US) + " \u2013 "
                + match.goals(LiveMatchday.TEAM_THEM);
        String shots = match.shots(LiveMatchday.TEAM_US) + "-"
                + match.shots(LiveMatchday.TEAM_THEM);
        String chances = match.count("chance", LiveMatchday.TEAM_US) + "-"
                + match.count("chance", LiveMatchday.TEAM_THEM);
        root.addView(MatchLabExhibit.scorePlaque(c,
                teamName(LiveMatchday.TEAM_US), score,
                teamName(LiveMatchday.TEAM_THEM),
                c.getString(R.string.livematchday_score),
                MatchLabExhibit.liveWord("figuresSpoken", german)
                        + ": " + score));
        root.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.livematchday_shots), shots));
        root.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.livematchday_chances), chances));
        root.addView(MatchLabExhibit.plaqueLine(c,
                MatchLabExhibit.liveWord("nextStep", german),
                match.nextStep(german)));
        if (!status.isEmpty()) {
            LinearLayout s = MatchLabExhibit.plaqueLine(c, null, status);
            s.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            s.setContentDescription(status);
            root.addView(s);
        }

        if (LiveMatchday.PHASE_PRE.equals(match.phase)) {
            buildSetup();
        } else {
            buildClock(now);
            if (match.live()) buildTagging();
            if (LiveMatchday.PHASE_HT.equals(match.phase)) {
                root.addView(bigButton(c.getString(R.string.livematchday_second_half), true,
                        CONTROL_DP, () -> act(match.secondHalf(System.currentTimeMillis()))));
            }
            if (LiveMatchday.PHASE_FT.equals(match.phase)) buildFullTime();
            buildSummary(now);
            buildDiscard();
        }
        // F-18: history/archive reachable in every phase, not only PRE.
        buildHistoryArchive();
        if (openedMatch != null) buildOpenedMatch();
        root.setKeepScreenOn(match != null && match.running);
        startTick();
    }

    private void buildSetup() {
        root.addView(roomHead("01", c.getString(R.string.livematchday_setup)));
        opponentField = field(c.getString(R.string.livematchday_opponent), false, draftOpponent);
        halfLengthField = field(c.getString(R.string.livematchday_half_length), true, draftHalfLength);
        startersField = field(c.getString(R.string.livematchday_starters), false, draftStarters);
        root.addView(labelled(c.getString(R.string.livematchday_opponent), opponentField));
        root.addView(labelled(c.getString(R.string.livematchday_half_length), halfLengthField));
        root.addView(labelled(c.getString(R.string.livematchday_starters), startersField));
        // F-18: formation capture + starter picker from the alias roster
        // (read-only from the private player file; aliases only).
        formationField = field(c.getString(R.string.coaching_live_formation),
                false, draftFormation);
        root.addView(labelled(c.getString(R.string.coaching_live_formation), formationField));
        root.addView(bigButton(c.getString(R.string.coaching_live_formation_save),
                false, CONTROL_DP,
                () -> {
                    readDrafts();
                    match.formation = draftFormation.trim();
                    store.saveCurrent(match);
                    rebuild();
                }));
        try {
            String rawPlayers = c.getSharedPreferences("pitchcraft_playerdev",
                    Context.MODE_PRIVATE).getString("data.v1", "");
            java.util.List<PlayerIdp.PlayerRef> roster =
                    PlayerIdp.parseExistingPlayers(rawPlayers);
            if (!roster.isEmpty()) {
                root.addView(MatchLabExhibit.plaqueLine(c, null,
                        c.getString(R.string.coaching_live_pick_starters)));
                for (PlayerIdp.PlayerRef ref : roster) {
                    final String alias = ref.alias;
                    boolean picked = draftStarters.contains(alias);
                    root.addView(bigButton(alias + (picked ? "  \u00b7  "
                            + MatchLabExhibit.liveWord("selected", german) : ""), picked,
                            CONTROL_DP, () -> {
                                readDrafts();
                                java.util.List<String> cur =
                                        LiveMatchday.parseStarters(draftStarters);
                                if (cur.contains(alias)) cur.remove(alias);
                                else cur.add(alias);
                                StringBuilder sb = new StringBuilder();
                                for (String s : cur) {
                                    if (sb.length() > 0) sb.append(", ");
                                    sb.append(s);
                                }
                                draftStarters = sb.toString();
                                rebuild();
                            }));
                }
            }
        } catch (RuntimeException ignored) {
            // Roster picker is additive; free-text starters still work.
        }
        root.addView(MatchLabExhibit.plaqueLine(c, null,
                c.getString(R.string.livematchday_alias_rule)));
        root.addView(bigButton(c.getString(R.string.livematchday_kickoff), true, CONTROL_DP,
                this::kickOff));
    }

    private void buildHistoryArchive() {
        List<LiveMatchday.Match> history = store.history();
        if (!history.isEmpty()) {
            root.addView(roomHead("00", c.getString(R.string.livematchday_history)));
            for (int i = history.size() - 1; i >= 0; i--) {
                LiveMatchday.Match h = history.get(i);
                String line = (h.opponent.isEmpty() ? "?" : h.opponent) + "  "
                        + h.goals(LiveMatchday.TEAM_US) + "-" + h.goals(LiveMatchday.TEAM_THEM)
                        + (h.formation.isEmpty() ? "" : "  \u00b7  " + h.formation)
                        + "  \u00b7  " + h.events.size() + (german ? " Markierungen" : " tags");
                root.addView(MatchLabExhibit.plaqueLine(c, null, line));
                final LiveMatchday.Match shareMatch = h;
                root.addView(bigButton(c.getString(R.string.livematchday_share_report), false, CONTROL_DP,
                        () -> shareReport(shareMatch)));
                root.addView(bigButton(c.getString(R.string.coaching_live_open), false, CONTROL_DP,
                        () -> {
                            openedMatch = shareMatch;
                            rebuild();
                        }));
                final boolean[] armedDel = {false};
                TextView delHist = bigButton(c.getString(R.string.coaching_live_delete),
                        false, CONTROL_DP, () -> { });
                delHist.setOnClickListener(clicked -> {
                    if (!armedDel[0]) {
                        armedDel[0] = true;
                        delHist.setText(c.getString(R.string.ui_confirm_question,
                                c.getString(R.string.coaching_live_delete)));
                        return;
                    }
                    if (openedMatch != null && shareMatch.id.equals(openedMatch.id)) {
                        openedMatch = null;
                    }
                    store.deleteHistory(shareMatch.id);
                    rebuild();
                });
                root.addView(delHist);
            }
        }
        if (store.archivedCount() > 0) {
            root.addView(roomHead("A",
                    c.getString(R.string.coaching_archive_title)
                            + " (" + store.archivedCount() + ")"));
            if (store.archivedCount() >= LiveMatchday.MAX_ARCHIVE) {
                root.addView(MatchLabExhibit.plaqueLine(c, null,
                        c.getString(R.string.coaching_archive_full,
                                LiveMatchday.MAX_ARCHIVE)));
            }
            for (LiveMatchday.Match am : store.archivedMatches()) {
                final LiveMatchday.Match archivedMatch = am;
                root.addView(MatchLabExhibit.plaqueLine(c, null,
                        (am.opponent.isEmpty() ? "?" : am.opponent) + "  "
                        + am.goals(LiveMatchday.TEAM_US) + "-"
                        + am.goals(LiveMatchday.TEAM_THEM)
                        + (am.formation.isEmpty() ? "" : "  \u00b7  " + am.formation)));
                root.addView(bigButton(c.getString(R.string.coaching_restore), false, CONTROL_DP,
                        () -> {
                            if (!store.restoreArchived(archivedMatch.id)) {
                                status = c.getString(R.string.coaching_restore_blocked);
                            }
                            rebuild();
                        }));
                root.addView(bigButton(c.getString(R.string.coaching_export_archived),
                        false, CONTROL_DP, () -> shareReport(archivedMatch)));
                root.addView(bigButton(c.getString(R.string.coaching_live_open), false, CONTROL_DP,
                        () -> {
                            openedMatch = archivedMatch;
                            rebuild();
                        }));
                final boolean[] armed = {false};
                TextView del = bigButton(c.getString(R.string.coaching_delete_archived),
                        false, CONTROL_DP, () -> { });
                del.setOnClickListener(v -> {
                    if (!armed[0]) {
                        armed[0] = true;
                        del.setText(c.getString(R.string.ui_confirm_question,
                                c.getString(R.string.coaching_delete_archived)));
                        return;
                    }
                    store.deleteArchived(archivedMatch.id);
                    rebuild();
                });
                root.addView(del);
            }
        }
    }

    /** Structured opened-match view: score, formation, starters, events. */
    private void buildOpenedMatch() {
        LiveMatchday.Match m = openedMatch;
        root.addView(roomHead("04",
                c.getString(R.string.coaching_live_open) + ": "
                        + (m.opponent.isEmpty() ? "?" : m.opponent)));
        root.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.livematchday_score),
                m.goals(LiveMatchday.TEAM_US) + "-"
                        + m.goals(LiveMatchday.TEAM_THEM)));
        root.addView(MatchLabExhibit.dataRow(c,
                c.getString(R.string.livematchday_chances),
                m.count("chance", LiveMatchday.TEAM_US) + "-"
                        + m.count("chance", LiveMatchday.TEAM_THEM)));
        if (!m.formation.isEmpty()) {
            root.addView(MatchLabExhibit.dataRow(c,
                    c.getString(R.string.coaching_live_formation),
                    m.formation));
        }
        if (!m.starters.isEmpty()) {
            root.addView(MatchLabExhibit.plaqueLine(c, null,
                    String.join(", ", m.starters)));
        }
        int evNo = 0;
        for (LiveMatchday.Event ev : m.events) {
            evNo++;
            root.addView(MatchLabExhibit.indexRow(c,
                    evNo < 10 ? "0" + evNo : "" + evNo,
                    ev.minuteLabel + "  " + eventLabel(ev.type),
                    teamName(ev.team)
                    + (ev.zone.isEmpty() ? "" : "  @ " + ev.zone)
                    + (ev.playerOff.isEmpty() ? ""
                            : "  " + ev.playerOff + " \u2192 " + ev.playerOn),
                    false));
        }
        root.addView(bigButton(c.getString(R.string.livematchday_share_report), false,
                CONTROL_DP, () -> shareReport(m)));
        root.addView(bigButton(c.getString(R.string.coaching_close), false, CONTROL_DP,
                () -> {
                    openedMatch = null;
                    rebuild();
                }));
    }

    private void buildClock(long now) {
        root.addView(roomHead("01",
                match.opponent.isEmpty()
                        ? c.getString(R.string.livematchday_title)
                        : c.getString(R.string.livematchday_vs, match.opponent)));
        clockView = TrequoUi.text(c, match.clockLabel(now), PremiumUi.NUMERAL_SP,
                PremiumUi.CREAM, true);
        clockView.setTypeface(TrequoType.display(c));
        clockView.setEllipsize(null);
        clockView.setGravity(Gravity.CENTER);
        clockView.setFontFeatureSettings("tnum");
        clockView.setContentDescription(clockDescription(now));
        root.addView(clockView);
        minuteView = caption(phaseLabel() + "  ·  " + match.minuteLabel(now));
        minuteView.setGravity(Gravity.CENTER);
        root.addView(minuteView);
        if (!match.live()) return;
        LinearLayout row = row();
        row.addView(cell(bigButton(
                c.getString(match.running
                        ? R.string.livematchday_pause : R.string.livematchday_resume),
                false, CONTROL_DP, () -> {
                    long t = System.currentTimeMillis();
                    act(match.running ? match.pause(t) : match.resume(t));
                })));
        boolean firstHalf = LiveMatchday.PHASE_H1.equals(match.phase);
        String phaseAction = c.getString(firstHalf
                ? R.string.livematchday_half_time : R.string.livematchday_full_time);
        row.addView(cell(bigButton(
                confirmPhase ? c.getString(R.string.livematchday_tap_again, phaseAction)
                        : phaseAction,
                false, CONTROL_DP, () -> {
                    if (!confirmPhase) {
                        confirmPhase = true;
                        status = c.getString(R.string.livematchday_confirm_phase, phaseAction);
                        rebuild();
                        return;
                    }
                    confirmPhase = false;
                    long t = System.currentTimeMillis();
                    act(firstHalf ? match.halfTime(t) : match.fullTime(t));
                })));
        root.addView(row);
    }

    private void buildTagging() {
        root.addView(roomHead("02", c.getString(R.string.livematchday_tag)));
        LinearLayout teams = row();
        teams.addView(cell(teamButton(LiveMatchday.TEAM_US)));
        teams.addView(cell(teamButton(LiveMatchday.TEAM_THEM)));
        root.addView(teams);

        // Pitch location: thirds x channels, one tap, sticks for the next
        // tags until changed (repeated events cluster in one zone).
        root.addView(MatchLabExhibit.plaqueLine(c,
                c.getString(R.string.livematchday_zone),
                selectedZone.isEmpty()
                        ? MatchLabExhibit.liveWord("zoneNone", german)
                        : selectedZone));
        String[] thirds = german
                ? new String[]{"eigenes Drittel", "Mitteldrittel", "letztes Drittel"}
                : new String[]{"defensive third", "middle third", "final third"};
        String[] channels = german
                ? new String[]{"links", "Mitte", "rechts"}
                : new String[]{"left", "centre", "right"};
        for (String third : thirds) {
            LinearLayout zrow = row();
            for (String channel : channels) {
                String zone = third + " · " + channel;
                zrow.addView(cell(bigButton(channel
                        + (zone.equals(selectedZone) ? "  \u00b7  "
                                + MatchLabExhibit.liveWord("selected", german) : ""),
                        zone.equals(selectedZone), CONTROL_DP,
                        () -> {
                            selectedZone = zone.equals(selectedZone) ? "" : zone;
                            rebuild();
                        })));
            }
            root.addView(zrow);
        }
        offField = field(c.getString(R.string.livematchday_sub_off), false, draftOff);
        onField = field(c.getString(R.string.livematchday_sub_on), false, draftOn);
        LinearLayout subs = row();
        subs.addView(cell(offField));
        subs.addView(cell(onField));
        root.addView(subs);

        String[] types = LiveMatchday.EVENT_TYPES;
        for (int i = 0; i < types.length; i += 2) {
            LinearLayout line = row();
            for (int j = i; j < Math.min(i + 2, types.length); j++) {
                String type = types[j];
                String label = eventLabel(type) + "  ·  " + match.count(type, match.selectedTeam);
                TextView button = bigButton(label, "goal".equals(type), EVENT_DP,
                        () -> tag(type));
                button.setContentDescription(c.getString(R.string.livematchday_tag_cd,
                        eventLabel(type), teamName(match.selectedTeam),
                        match.minuteLabel(System.currentTimeMillis())));
                line.addView(cell(button));
            }
            root.addView(line);
        }
        root.addView(bigButton(c.getString(R.string.livematchday_undo), false, CONTROL_DP,
                this::undo));
    }

    private void shareReport(LiveMatchday.Match m) {
        android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(android.content.Intent.EXTRA_TEXT, CoachingHandoffs.liveReport(m, german));
        c.startActivity(android.content.Intent.createChooser(send,
                c.getString(R.string.livematchday_share_report)));
    }

    private void buildFullTime() {
        root.addView(bigButton(c.getString(R.string.livematchday_share_report), false, CONTROL_DP,
                () -> shareReport(match)));
        root.addView(bigButton(c.getString(R.string.livematchday_save_review), true, CONTROL_DP,
                () -> {
                    if (store.archive(match) != null) {
                        status = c.getString(R.string.livematchday_saved);
                        if (onReview != null) onReview.run();
                    } else {
                        status = c.getString(R.string.livematchday_not_saved);
                        rebuild();
                    }
                }));
        root.addView(bigButton(c.getString(R.string.livematchday_matchweek), false, CONTROL_DP,
                () -> { if (onMatchWeek != null) onMatchWeek.run(); }));
    }

    private void buildSummary(long now) {
        root.addView(roomHead("03", c.getString(R.string.livematchday_summary)));
        root.addView(MatchLabExhibit.plaqueLine(c, null,
                c.getString(R.string.livematchday_counts,
                match.count("turnover", LiveMatchday.TEAM_US),
                match.count("turnover", LiveMatchday.TEAM_THEM),
                match.count("setpiece", LiveMatchday.TEAM_US),
                match.count("setpiece", LiveMatchday.TEAM_THEM),
                match.count("sub", LiveMatchday.TEAM_US),
                match.count("sub", LiveMatchday.TEAM_THEM))));
        Map<String, Integer> minutes = match.minutesPerPlayer(now);
        if (!minutes.isEmpty()) {
            root.addView(MatchLabExhibit.label(c,
                    c.getString(R.string.livematchday_minutes)));
            for (Map.Entry<String, Integer> e : minutes.entrySet()) {
                root.addView(MatchLabExhibit.dataRow(c, e.getKey(),
                        c.getString(R.string.livematchday_minutes_value, e.getValue())));
            }
        }
        if (!match.events.isEmpty()) {
            root.addView(MatchLabExhibit.label(c,
                    c.getString(R.string.livematchday_events)));
            int from = Math.max(0, match.events.size() - 8);
            int evNo = 0;
            for (int i = match.events.size() - 1; i >= from; i--) {
                evNo++;
                LiveMatchday.Event e = match.events.get(i);
                root.addView(MatchLabExhibit.indexRow(c,
                        evNo < 10 ? "0" + evNo : "" + evNo,
                        e.minuteLabel + "  " + eventLabel(e.type),
                        teamName(e.team)
                        + (e.zone.isEmpty() ? "" : "  @ " + e.zone)
                        + (e.playerOff.isEmpty() ? "" : "  " + e.playerOff + " \u2192 " + e.playerOn),
                        false));
            }
        }
    }

    private void buildDiscard() {
        root.addView(bigButton(
                confirmDiscard
                        ? c.getString(R.string.livematchday_tap_again,
                                c.getString(R.string.livematchday_discard))
                        : c.getString(R.string.livematchday_discard),
                false, CONTROL_DP, () -> {
                    if (!confirmDiscard) {
                        confirmDiscard = true;
                        status = c.getString(R.string.livematchday_confirm_discard);
                        rebuild();
                        return;
                    }
                    confirmDiscard = false;
                    store.clearCurrent();
                    match = new LiveMatchday.Match();
                    draftOpponent = "";
                    draftStarters = "";
                    draftOff = "";
                    draftOn = "";
                    status = c.getString(R.string.livematchday_discarded);
                    rebuild();
                }));
    }

    // ---- actions ----

    private void kickOff() {
        readDrafts();
        List<String> starters = LiveMatchday.parseStarters(draftStarters);
        for (String alias : starters) {
            String problem = PlayerDevelopmentLogic.checkAlias(alias);
            if (problem != null) {
                status = alias + ": " + problem;
                rebuild();
                return;
            }
        }
        match.opponent = draftOpponent.trim();
        // F-18: a typed formation is read at kick-off, never lost.
        match.formation = draftFormation.trim();
        match.halfLengthMin = parseInt(draftHalfLength, 45);
        match.starters.clear();
        match.starters.addAll(starters);
        if (!match.kickOff(System.currentTimeMillis())) return;
        status = c.getString(R.string.livematchday_started);
        persistAndRebuild();
    }

    private void selectTeam(String team) {
        match.selectedTeam = team;
        confirmPhase = false;
        persistAndRebuild();
    }

    private void tag(String type) {
        readDrafts();
        String off = "";
        String on = "";
        if ("sub".equals(type) && LiveMatchday.TEAM_US.equals(match.selectedTeam)) {
            off = draftOff.trim();
            on = draftOn.trim();
            for (String alias : new String[]{off, on}) {
                if (!alias.isEmpty() && PlayerDevelopmentLogic.checkAlias(alias) != null) {
                    status = alias + ": " + PlayerDevelopmentLogic.checkAlias(alias);
                    rebuild();
                    return;
                }
            }
        }
        long now = System.currentTimeMillis();
        LiveMatchday.Event e = match.tag(type, match.selectedTeam, off, on, selectedZone, now);
        if (e == null) {
            status = c.getString(R.string.livematchday_not_live);
            rebuild();
            return;
        }
        if ("sub".equals(type)) {
            draftOff = "";
            draftOn = "";
            offField = null;
            onField = null;
        }
        status = c.getString(R.string.livematchday_tagged,
                eventLabel(type), teamName(e.team), e.minuteLabel);
        persistAndRebuild();
    }

    private void undo() {
        LiveMatchday.Event e = match.undo();
        status = e == null
                ? c.getString(R.string.livematchday_nothing_undo)
                : c.getString(R.string.livematchday_undone, eventLabel(e.type), e.minuteLabel);
        persistAndRebuild();
    }

    private void act(boolean done) {
        if (done) status = phaseLabel();
        persistAndRebuild();
    }

    private void persistAndRebuild() {
        if (!store.saveCurrent(match)) {
            status = c.getString(R.string.livematchday_not_saved);
        }
        rebuild();
    }

    /** 1s tick: clock text only, stops on detach or when the clock stops. */
    private void startTick() {
        final int token = ++tickToken;
        if (match == null || !match.running || clockView == null) return;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (token != tickToken || clockView == null
                        || !clockView.isAttachedToWindow() || !match.running) return;
                long now = System.currentTimeMillis();
                clockView.setText(match.clockLabel(now));
                clockView.setContentDescription(clockDescription(now));
                if (minuteView != null) {
                    minuteView.setText(c.getString(R.string.ui_two_parts_dot,
                                phaseLabel(), match.minuteLabel(now)));
                }
                handler.postDelayed(this, 1000L);
            }
        }, 1000L);
    }

    // ---- labels ----

    private String phaseLabel() {
        switch (match.phase) {
            case LiveMatchday.PHASE_H1: return c.getString(R.string.livematchday_first_half);
            case LiveMatchday.PHASE_HT: return c.getString(R.string.livematchday_half_time);
            case LiveMatchday.PHASE_H2: return c.getString(R.string.livematchday_second_half);
            case LiveMatchday.PHASE_FT: return c.getString(R.string.livematchday_full_time);
            default: return c.getString(R.string.livematchday_setup);
        }
    }

    private String clockDescription(long now) {
        return c.getString(R.string.livematchday_clock_cd,
                phaseLabel(), match.minuteLabel(now), match.clockLabel(now));
    }

    private String teamName(String team) {
        return LiveMatchday.TEAM_THEM.equals(team)
                ? (match.opponent.isEmpty()
                        ? c.getString(R.string.livematchday_them) : match.opponent)
                : c.getString(R.string.livematchday_us);
    }

    private String teamLabel(String team) {
        return teamName(team) + "  " + match.goals(team)
                + (team.equals(match.selectedTeam) ? "  \u00b7  "
                        + MatchLabExhibit.liveWord("selected", german) : "");
    }

    /** Selected team row: the room's one gold hairline. */
    private TextView teamButton(String team) {
        boolean selected = team.equals(match.selectedTeam);
        TextView b = bigButton(teamLabel(team), selected, CONTROL_DP,
                () -> selectTeam(team));
        if (selected) {
            b.setBackground(MatchLabExhibit.hairlineTopGold(c));
        }
        return b;
    }

    /** Room head: muted numeral over cream serif, hairline top. */
    private LinearLayout roomHead(String numeral, String title) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("matchlab-plaque");
        box.setPadding(0, PremiumUi.dp(c, 16), 0, PremiumUi.dp(c, 8));
        box.setBackground(MatchLabExhibit.hairlineTop(c));
        box.addView(MatchLabExhibit.label(c, numeral));
        box.addView(MatchLabExhibit.head(c, title));
        return box;
    }

    private String eventLabel(String type) {
        switch (type) {
            case "goal": return c.getString(R.string.livematchday_goal);
            case "chance": return c.getString(R.string.livematchday_chance);
            case "shot": return c.getString(R.string.livematchday_shot);
            case "turnover": return c.getString(R.string.livematchday_turnover);
            case "setpiece": return c.getString(R.string.livematchday_setpiece);
            case "sub": return c.getString(R.string.livematchday_sub);
            default: return type;
        }
    }

    // ---- plaque builders (MatchLab exhibit grammar) ----

    /** Plaque action at pitch-side height: cream serif words
     *  over a hairline, no primary/secondary box, wraps whole
     *  at 320/XL/DE. Primary reads larger, never gold. */
    private TextView bigButton(String label, boolean primary, int heightDp, Runnable action) {
        TextView b = MatchLabExhibit.restylePlaqueAction(
                TrequoUi.secondaryButton(c, label, action));
        if (primary) b.setTextSize(21f);
        b.setContentDescription(label);
        b.setMinHeight(PremiumUi.dp(c, heightDp));
        b.setMinimumHeight(PremiumUi.dp(c, heightDp));
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP / 2);
        b.setLayoutParams(lp);
        return b;
    }

    private TextView caption(String text) {
        TextView v = TrequoUi.text(c, text, PremiumUi.BODY_SP, TrequoTheme.TEXT_MUTED, false);
        v.setEllipsize(null);
        v.setPadding(0, PremiumUi.dp(c, 8), 0, PremiumUi.dp(c, 8));
        return v;
    }

    private LinearLayout labelled(String label, View field) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = MatchLabExhibit.label(c, label);
        lab.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0,
                PremiumUi.dp(c, 6));
        box.addView(lab);
        box.addView(field);
        return box;
    }

    private EditText field(String hint, boolean numeric, String value) {
        EditText edit = OppositionWorkflowView.field(c, hint);
        edit.setContentDescription(hint);
        edit.setBackground(MatchLabExhibit.hairlineBottom(c));
        edit.setTextColor(PremiumUi.CREAM);
        edit.setHintTextColor(TrequoTheme.TEXT_MUTED);
        edit.setEllipsize(null);
        edit.setMinHeight(PremiumUi.dp(c, CONTROL_DP));
        if (numeric) edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (value != null && !value.isEmpty()) edit.setText(value);
        return edit;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private View cell(View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        int gap = PremiumUi.dp(c, 4);
        p.setMargins(gap, gap, gap, gap);
        v.setLayoutParams(p);
        return v;
    }

    private void readDrafts() {
        if (opponentField != null) draftOpponent = text(opponentField);
        if (halfLengthField != null) draftHalfLength = text(halfLengthField);
        if (startersField != null) draftStarters = text(startersField);
        if (formationField != null) draftFormation = text(formationField);
        if (offField != null) draftOff = text(offField);
        if (onField != null) draftOn = text(onField);
    }

    private static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    private static int parseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
