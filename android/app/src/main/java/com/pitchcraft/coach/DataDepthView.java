package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Data-depth stage (R8 sub-lane C, 12 Dec 2026) — presentation replaced
 * from zero on LabStage/PremiumUi; Lane 6 logic (FEAT-15 prediction
 * checks, FEAT-16 canonical briefs, P3-5 ladder) untouched: same state,
 * same deterministic freeze choice, same store writes, same strings.
 *
 * <p>Freeze → commit → check as a broadcast stage: hero, timeline rail
 * of check types, the question as headline, base rate as giant numeral.
 * The ladder is a ladder graphic first — steps gold where this match's
 * stream actually reaches — with method/limits behind drawers. Honesty
 * labels stay, one line beside the graphic they qualify; full scope,
 * standing and attribution wording survives verbatim in drawers.
 */
final class DataDepthView {
    private DataDepthView() {
    }

    /** Mutable screen state, held across in-place rebuilds. */
    private static final class State {
        StatsBombStore.Match match;
        List<StatsBombStore.Match> stored = new ArrayList<>();
        PredictionCheck.Type type = PredictionCheck.Type.NEXT_SHOT_TEAM;
        int freezePosition = -1;
        String predicted = "";
        String actual = "";
        boolean answered;
        boolean recorded;
        long expandedBriefId = -1;
        boolean showAllBriefs;
        int briefScrollX;
        boolean showLadder;
        /** D-21 predict-first: rungs whose number the coach revealed. */
        final java.util.Set<String> revealedRungs = new HashSet<>();
    }

    static LinearLayout create(Context c, KeyValueStore kv) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        State state = new State();
        state.stored = new StatsBombStore(kv).all();
        state.match = pickMatch(c, kv, state.stored);
        render(c, kv, box, state);
        return box;
    }

    /** A full-stream stored match first (every check type is checkable there),
     *  then any stored match, then the bundled sample seeded like Match Study's
     *  study card does. Null when nothing can be loaded — the card says so. */
    private static StatsBombStore.Match pickMatch(Context c, KeyValueStore kv,
                                                  List<StatsBombStore.Match> stored) {
        for (StatsBombStore.Match m : stored) {
            if (PredictionCheck.isFullStream(m)) return m;
        }
        if (!stored.isEmpty()) return stored.get(0);
        try {
            StatsBombStore sb = new StatsBombStore(kv);
            try (java.io.InputStream in = c.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return sb.save(out.toString("UTF-8"));
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static void render(Context c, KeyValueStore kv, LinearLayout box, State state) {
        box.removeAllViews();
        box.addView(LabStage.hero(c,
                c.getString(R.string.prediction_title).toUpperCase(Locale.ROOT),
                "Freeze. Commit.\nCheck.",
                state.match == null ? "" : StatsBombStore.label(state.match)));
        renderPrediction(c, kv, box, state);
        renderBriefs(c, kv, box, state);
        renderLadder(c, kv, box, state);
    }

    // ---- FEAT-15: prediction checks ----

    private static void renderPrediction(Context c, KeyValueStore kv,
                                         LinearLayout box, State state) {
        StatsBombStore.Match match = state.match;
        if (match == null || match.events.isEmpty()) {
            box.addView(TrequoUi.stateCard(c, "empty",
                    c.getString(R.string.prediction_no_match_title),
                    c.getString(R.string.prediction_no_match), null, null));
            return;
        }
        boolean fullStream = PredictionCheck.isFullStream(match);
        if (state.stored.size() > 1) {
            TextView change = TrequoUi.secondaryButton(c,
                    c.getString(R.string.prediction_change_match) + "  →", () -> {
                        int i = state.stored.indexOf(state.match);
                        state.match = state.stored.get((i + 1) % state.stored.size());
                        resetCheck(state);
                        render(c, kv, box, state);
                    });
            change.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(change, topMargin(c, 2));
        }

        // The check types as a timeline graphic; the plates below it are
        // the tap targets (chosen reads gold, as before).
        PredictionCheck.Type[] types = PredictionCheck.Type.values();
        String[] rail = new String[types.length];
        int active = 0;
        for (int i = 0; i < types.length; i++) {
            rail[i] = shortTypeLabel(types[i]);
            if (types[i] == state.type) active = i;
        }
        box.addView(LabStage.timelineRail(c, rail, active));
        LinearLayout picker = new LinearLayout(c);
        picker.setOrientation(LinearLayout.VERTICAL);
        for (PredictionCheck.Type type : types) {
            final PredictionCheck.Type chosen = type;
            TextView button = TrequoUi.secondaryButton(c, typeLabel(c, type), () -> {
                state.type = chosen;
                resetCheck(state);
                render(c, kv, box, state);
            });
            button.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            if (type == state.type) button.setTextColor(PremiumUi.GOLD);
            button.setContentDescription(typeLabel(c, type)
                    + (type == state.type ? " · " + c.getString(R.string.prediction_selected) : ""));
            picker.addView(button, topMargin(c, 1));
        }
        box.addView(picker);

        PredictionCheckStore store = new PredictionCheckStore(kv);
        List<String> values = PredictionCheck.values(match.events, state.type, fullStream);
        if (values.isEmpty()) {
            // Uncheckable here (e.g. next-event on a trimmed sample): say so, ask nothing.
            box.addView(LabStage.shelf(c, c.getString(R.string.prediction_uncheckable),
                    "SHOWN, NOT ASKED"));
            box.addView(LabStage.drawer(c, "WHY THIS CANNOT BE SCORED HERE",
                    PredictionCheck.scopeNote(state.type, fullStream) + "\n"
                            + standingLine(c, store, match, state.type, values, fullStream)));
            return;
        }

        if (state.freezePosition < 0) {
            state.freezePosition = nextFreeze(store, match, state.type, fullStream);
        }
        StatsBombStore.Event freeze = state.freezePosition >= 0
                && state.freezePosition < match.events.size()
                ? match.events.get(state.freezePosition) : null;
        String question = PredictionCheck.question(state.type, freeze,
                match.homeTeam, match.awayTeam,
                PredictionCheck.xgThreshold(match.events));
        TextView questionView = TrequoUi.text(c, question, PremiumUi.TITLE_SP,
                TrequoTheme.TEXT, true);
        questionView.setTypeface(EditorialUi.display(c));
        questionView.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, 0);
        box.addView(questionView);

        // Base rate as the numeral to beat; its honesty scope one line.
        double[] rate = {0};
        String common = mostCommon(values, match, state.type, fullStream, rate);
        box.addView(PremiumUi.statRow(c, new String[][]{
                {Math.round(rate[0] * 100) + "%", "GUESSING SCORES"},
                {String.valueOf(store.count(state.type)), "YOUR CHECKS"}}));
        box.addView(caption(c, "Base rate: this match only — uncalibrated across matches."));

        if (!state.answered) {
            for (String value : values) {
                final String answer = value;
                TextView button = TrequoUi.secondaryButton(c, answerLabel(c, state.type, value),
                        () -> {
                            state.predicted = answer;
                            state.actual = PredictionCheck.resolve(
                                    match.events, state.type, state.freezePosition, fullStream);
                            state.answered = true;
                            state.recorded = store.record(state.type, state.freezePosition,
                                    match.id, answer, state.actual, System.currentTimeMillis());
                            render(c, kv, box, state);
                        });
                button.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                button.setContentDescription(c.getString(R.string.prediction_answer_desc,
                        answerLabel(c, state.type, value)));
                box.addView(button, topMargin(c, 2));
            }
        } else {
            boolean correct = !state.predicted.isEmpty() && state.predicted.equals(state.actual);
            TextView verdict = TrequoUi.text(c,
                    c.getString(correct ? R.string.prediction_correct : R.string.prediction_wrong,
                            answerLabel(c, state.type, state.actual)),
                    PremiumUi.TITLE_SP,
                    correct ? TrequoTheme.SUCCESS : TrequoTheme.ERROR_TEXT, true);
            verdict.setTypeface(EditorialUi.display(c));
            verdict.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, 0);
            box.addView(verdict);
            if (!state.recorded) {
                box.addView(caption(c, c.getString(R.string.prediction_not_recorded)));
            }
            TextView next = TrequoUi.primaryButton(c,
                    c.getString(R.string.prediction_next_check) + "  →", () -> {
                        resetCheck(state);
                        render(c, kv, box, state);
                    });
            next.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
            box.addView(next, topMargin(c, 3));
        }
        box.addView(LabStage.drawer(c, "SCOPE, STANDING, SOURCE",
                PredictionCheck.scopeNote(state.type, fullStream) + "\n"
                        + baseRateLine(c, match, state.type, values, fullStream) + "\n"
                        + standingLine(c, store, match, state.type, values, fullStream) + "\n"
                        + StatsBombStore.attribution(match)));
    }

    /** Rail labels: the type as a graphic word; full label stays on the plate. */
    static String shortTypeLabel(PredictionCheck.Type type) {
        switch (type) {
            case NEXT_EVENT_TYPE: return "NEXT EVENT";
            case NEXT_SHOT_OUTCOME: return "OUTCOME";
            case NEXT_GOAL_TEAM: return "NEXT GOAL";
            case NEXT_SHOT_XG_OVER_UNDER: return "xG ±";
            case NEXT_SHOT_TEAM:
            default: return "NEXT SHOT";
        }
    }

    private static void resetCheck(State state) {
        state.freezePosition = -1;
        state.predicted = "";
        state.actual = "";
        state.answered = false;
        state.recorded = false;
    }

    /** First freeze of this type on this match not yet attempted; when every
     *  freeze has been attempted, cycle by attempt count so practice continues
     *  without pretending the repeats are fresh evidence. -1 when none exist. */
    static int nextFreeze(PredictionCheckStore store, StatsBombStore.Match match,
                                  PredictionCheck.Type type, boolean fullStream) {
        List<Integer> freezes = PredictionCheck.freezePositions(match.events, type, fullStream);
        if (freezes.isEmpty()) return -1;
        Set<Integer> attempted = new HashSet<>();
        for (PredictionCheckStore.Attempt a : store.attempts()) {
            if (type.name().equals(a.type) && a.matchId == match.id) attempted.add(a.freezePosition);
        }
        for (int freeze : freezes) {
            if (!attempted.contains(freeze)) return freeze;
        }
        return freezes.get(store.count(type) % freezes.size());
    }

    /** The most common answer on this stream and what guessing it scores. */
    private static String mostCommon(List<String> values, StatsBombStore.Match match,
                                     PredictionCheck.Type type, boolean fullStream,
                                     double[] rateOut) {
        String best = "";
        double bestRate = -1;
        for (String value : values) {
            double rate = PredictionCheck.baseRate(match.events, type, value, fullStream);
            if (rate > bestRate) { bestRate = rate; best = value; }
        }
        rateOut[0] = Math.max(0, bestRate);
        return best;
    }

    private static String baseRateLine(Context c, StatsBombStore.Match match,
                                       PredictionCheck.Type type, List<String> values,
                                       boolean fullStream) {
        double[] rate = {0};
        String common = mostCommon(values, match, type, fullStream, rate);
        return c.getString(R.string.prediction_base_rate_line,
                answerLabel(c, type, common), Math.round(rate[0] * 100));
    }

    /** Rolling standing vs the base rate; a count, not a verdict, before 10. */
    private static String standingLine(Context c, PredictionCheckStore store,
                                       StatsBombStore.Match match, PredictionCheck.Type type,
                                       List<String> values, boolean fullStream) {
        int attempts = store.count(type);
        double rolling = store.rollingRate(type, 0);
        double[] rate = {0};
        if (!values.isEmpty()) mostCommon(values, match, type, fullStream, rate);
        PredictionCheckSignal.Verdict verdict =
                PredictionCheckSignal.verdict(attempts, rolling, rate[0]);
        return PredictionCheckSignal.line(verdict, attempts, rolling, rate[0]);
    }

    private static String typeLabel(Context c, PredictionCheck.Type type) {
        switch (type) {
            case NEXT_EVENT_TYPE: return c.getString(R.string.prediction_next_event);
            case NEXT_SHOT_OUTCOME: return c.getString(R.string.prediction_next_shot_outcome);
            case NEXT_GOAL_TEAM: return c.getString(R.string.prediction_next_goal_team);
            case NEXT_SHOT_XG_OVER_UNDER: return c.getString(R.string.prediction_xg_over_under);
            case NEXT_SHOT_TEAM:
            default: return c.getString(R.string.prediction_next_shot_team);
        }
    }

    private static String answerLabel(Context c, PredictionCheck.Type type, String value) {
        if (type == PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER) {
            if (PredictionCheck.OVER.equals(value)) return c.getString(R.string.prediction_xg_over);
            if (PredictionCheck.UNDER.equals(value)) return c.getString(R.string.prediction_xg_under);
        }
        return value == null ? "" : value;
    }

    // ---- FEAT-16: canonical briefs ----

    private static void renderBriefs(Context c, KeyValueStore kv, LinearLayout box, State state) {
        List<CanonicalReuse.Brief> briefs = CanonicalReuse.briefs(c);
        box.addView(PremiumUi.sectionHead(c, "02", c.getString(R.string.canonical_title)));
        if (briefs.isEmpty()) {
            box.addView(caption(c, c.getString(R.string.canonical_no_briefs)));
            return;
        }
        box.addView(PremiumUi.statRow(c, new String[][]{
                {String.valueOf(briefs.size()), "REAL MATCHES"},
                {"1", "STORY EACH"}}));
        // One photo tile per match in a horizontal row (was up to 12 text rows behind a "show all" button); the selected
        // match's brief opens below. The first match is selected until the learner picks another.
        long selectedId = state.expandedBriefId >= 0 ? state.expandedBriefId : briefs.get(0).matchId;
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(c);
        scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(c);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        int[] photos = {R.drawable.photo_pitch_aerial, R.drawable.photo_stadium_aerial, R.drawable.photo_pitch_night,
                R.drawable.photo_tunnel, R.drawable.photo_ball_grass};
        CanonicalReuse.Brief selected = briefs.get(0);
        for (int i = 0; i < briefs.size(); i++) {
            final CanonicalReuse.Brief brief = briefs.get(i);
            boolean isSelected = brief.matchId == selectedId;
            if (isSelected) selected = brief;
            View tile = matchTile(c, brief, photos[i % photos.length], isSelected);
            tile.setOnClickListener(v -> {
                state.briefScrollX = scroller.getScrollX();
                state.expandedBriefId = brief.matchId;
                render(c, kv, box, state);
            });
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(PremiumUi.dp(c, 200), TrequoTokens.scaledPx(c, 150));
            tp.rightMargin = PremiumUi.dp(c, 10);
            strip.addView(tile, tp);
        }
        scroller.addView(strip);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = PremiumUi.dp(c, 8);
        box.addView(scroller, sp);
        scroller.post(() -> scroller.scrollTo(state.briefScrollX, 0));

        box.addView(caption(c, selected.teaches));
        box.addView(body(c, selected.brief));
        for (CanonicalReuse.Moment moment : selected.moments) {
            TextView line = caption(c, String.format(Locale.ROOT, "%d'  %s", moment.minute, moment.label));
            line.setPadding(PremiumUi.dp(c, 12), PremiumUi.dp(c, 4), 0, 0);
            box.addView(line);
        }
        box.addView(caption(c, c.getString(R.string.canonical_reused_in, sitesLine(selected.matchId))));
        box.addView(LabStage.drawer(c, "WHY THE SAME MATCHES RETURN",
                c.getResources().getQuantityString(R.plurals.canonical_briefs_caption, briefs.size(), briefs.size())));
    }

    /** One match as a photo tile: title and moment count on a scrim, an accent border when selected.
     *  Package-visible for ResidualPhotoGradeTest. */
    static View matchTile(Context c, CanonicalReuse.Brief brief, int photo, boolean selected) {
        android.widget.FrameLayout tile = new android.widget.FrameLayout(c);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(PremiumUi.dp(c, PremiumUi.RADIUS_DP));
        bg.setStroke(PremiumUi.dp(c, selected ? 2 : 1), selected ? TrequoTheme.accent() : TrequoTheme.BORDER);
        tile.setBackground(bg);
        tile.setClipToOutline(true);
        android.widget.ImageView image = new android.widget.ImageView(c);
        // Sampled decode + violet/gold duotone (PhotoPanel
        // discipline), not a raw full-size setImageResource: this
        // tile was the last photograph sitting ungraded green in
        // the locked palette. Band box covers the 200x150dp tile;
        // geometry/scrim/type untouched, photo stays decorative
        // (the tile itself carries the spoken description below).
        PhotoPanel.gradedPhoto(image, photo,
                PhotoDecode.BAND_W, PhotoDecode.BAND_H);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(image, new android.widget.FrameLayout.LayoutParams(-1, -1));
        View scrim = new View(c);
        scrim.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{PremiumUi.GROUND_60, PremiumUi.GROUND_65, PremiumUi.GROUND_95}));
        tile.addView(scrim, new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout text = new LinearLayout(c);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(android.view.Gravity.BOTTOM);
        text.setPadding(PremiumUi.dp(c, 12), PremiumUi.dp(c, 10), PremiumUi.dp(c, 12), PremiumUi.dp(c, 10));
        TextView title = TrequoUi.text(c, brief.title, 16, PremiumUi.PITCH_TEXT, true);
        title.setTypeface(TrequoType.display(c));
        text.addView(title);
        TextView sub = TrequoUi.text(c, brief.moments.size() + " ANCHORED MOMENTS", TrequoTheme.TEXT_LABEL,
                PremiumUi.PITCH_MARK, true);
        sub.setLetterSpacing(.08f);
        text.addView(sub);
        tile.addView(text, new android.widget.FrameLayout.LayoutParams(-1, -1));
        tile.setClickable(true);
        TrequoA11y.buttonRole(tile);
        tile.setFocusable(true);
        tile.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        tile.setContentDescription(c.getString(R.string.canonical_brief_desc, brief.title)
                + (selected ? ". Selected." : ""));
        return tile;
    }

    private static String sitesLine(long matchId) {
        StringBuilder out = new StringBuilder();
        for (CanonicalReuse.Site site : CanonicalReuse.sitesFor(matchId)) {
            if (out.length() > 0) out.append(" · ");
            out.append(site.name().replace('_', ' '));
        }
        return out.toString();
    }

    // ---- P3-5: data-depth ladder ----

    private static void renderLadder(Context c, KeyValueStore kv, LinearLayout box, State state) {
        List<DataDepthLadder.Rung> rungs = DataDepthLadder.all();
        box.addView(PremiumUi.sectionHead(c, "03", c.getString(R.string.ladder_title)));
        // The ladder graphic first: gold where this match's stream reaches.
        boolean fullStream = state.match != null && PredictionCheck.isFullStream(state.match);
        String[] labels = new String[rungs.size()];
        int reached = 0;
        for (int i = 0; i < rungs.size(); i++) {
            labels[i] = rungs.get(i).number + " · "
                    + rungs.get(i).title.toUpperCase(Locale.ROOT);
            if (fullStream || !rungs.get(i).requiresFullStream) reached++;
        }
        box.addView(LabStage.ladderSteps(c, labels, reached));
        box.addView(caption(c, fullStream
                ? "Full stream stored — every rung is reachable on this match."
                : "Trimmed stream — rungs needing the full stream stay unlit."));
        TextView toggle = TrequoUi.secondaryButton(c,
                c.getString(state.showLadder
                        ? R.string.data_depth_show_less : R.string.ladder_show),
                () -> {
                    state.showLadder = !state.showLadder;
                    render(c, kv, box, state);
                });
        toggle.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        box.addView(toggle, topMargin(c, 2));
        if (!state.showLadder) return;
        for (DataDepthLadder.Rung rung : rungs) {
            String provenance = "provider".equals(rung.provenance)
                    ? c.getString(R.string.provider_number)
                    : c.getString(R.string.trequo_computed);
            box.addView(LabStage.shelf(c, rung.number + "  " + rung.title,
                    provenance.toUpperCase(Locale.ROOT) + (rung.requiresFullStream
                            ? " · " + c.getString(R.string.ladder_full_stream_needed)
                                    .toUpperCase(Locale.ROOT) : "")));
            box.addView(body(c, rung.question));
            // D-21 predict-first wrapper: the number stays hidden until
            // the coach commits a guess and taps reveal.
            List<StatsBombStore.Match> pool = new ArrayList<>(state.stored);
            if (state.match != null && !pool.contains(state.match)) {
                pool.add(state.match);
            }
            if (!state.revealedRungs.contains(rung.id)) {
                box.addView(caption(c, "Predict first: say your guess for "
                        + "this rung out loud, then reveal and name the gap."));
                TextView reveal = TrequoUi.secondaryButton(c,
                        "I predicted — reveal the number", () -> {
                            state.revealedRungs.add(rung.id);
                            render(c, kv, box, state);
                        });
                reveal.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                reveal.setContentDescription(
                        "Reveal the " + rung.title + " number after predicting");
                box.addView(reveal, topMargin(c, 2));
            } else {
                boolean german = "de".equals(Locale.getDefault().getLanguage());
                String live = liveReading(rung, state.match, pool, german);
                if (!live.isEmpty()) {
                    live = live + "\nNext step: " + nextStepFor(rung.id);
                }
                if (!live.isEmpty()) box.addView(body(c, live));
                // D-21 deep link: the next step is a real route, not text.
                String route = routeFor(rung.id);
                if (route != null && c instanceof MainActivity) {
                    TextView open = TrequoUi.secondaryButton(c,
                            "Open next step: " + routeLabelFor(rung.id), () ->
                                    ((MainActivity) c).showPage(route));
                    open.setMinimumHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
                    open.setContentDescription("Open next step for "
                            + rung.title + ": " + routeLabelFor(rung.id));
                    box.addView(open, topMargin(c, 2));
                }
            }
            String sample = state.match == null ? ""
                    : state.match.events.size() + (PredictionCheck.isFullStream(state.match)
                            ? " events · full stream" : " events · trimmed sample");
            box.addView(PremiumAnalyticsUi.provenance(c,
                    rung.question,
                    "provider".equals(rung.provenance) ? "StatsBomb Open Data" : "Trequo-computed from stored events",
                    sample,
                    rung.limits));
            box.addView(LabStage.drawer(c, "METHOD & LIMITS",
                    rung.method + "\n" + rung.limits));
        }
    }

    /**
     * The rung's number computed live on the selected match, from data already
     * stored — no new maths beyond the existing engines. Both teams where the
     * rung is comparative; every line carries its n through the ladder caption.
     * "" when there is no match to compute on.
     */
    /** D-21 number -> lesson/drill next step per rung (text route, no dead link). */
    static String nextStepFor(String rungId) {
        switch (rungId == null ? "" : rungId) {
            case "counts":
                return "hand-log one half yourself, then compare counts in Guided "
                        + "Analysis before trusting any rate.";
            case "xg":
                return "open the chance-quality lesson, then re-read the biggest "
                        + "chance on video (freeze moment) in Guided Analysis.";
            case "press-tilt":
                return "run the pressing-trigger drill, then check PPDA split by "
                        + "score state before changing the press.";
            case "networks":
                return "watch the hub's three most-used links on video; train "
                        + "third-man support around that hub.";
            case "xt":
                return "watch the top xT passes, then train line-breaking "
                        + "progression into the zones the grid values.";
            case "benchmark":
                return "rank the same metric opponent-adjusted in Benchmark, "
                        + "then decide one training priority from the gap.";
            default:
                return "take one number into Guided Analysis and commit a "
                        + "prediction before the reveal.";
        }
    }

    /** D-21 deep-link route per rung (existing RouteRegistry keys). */
    static String routeFor(String rungId) {
        switch (rungId == null ? "" : rungId) {
            case "counts": return "guidedmatch";
            case "xg": return "analysislearn";
            case "press-tilt": return "session";
            case "networks": return "guidedmatch";
            case "xt": return "analysislearn";
            case "benchmark": return "benchmark";
            default: return "guidedmatch";
        }
    }

    static String routeLabelFor(String rungId) {
        switch (rungId == null ? "" : rungId) {
            case "counts": return "Guided Analysis";
            case "xg": return "Analysis Learn (chance quality)";
            case "press-tilt": return "Session Builder (pressing drill)";
            case "networks": return "Guided Analysis";
            case "xt": return "Analysis Learn (progression)";
            case "benchmark": return "Benchmark";
            default: return "Guided Analysis";
        }
    }

    static String liveReading(DataDepthLadder.Rung rung, StatsBombStore.Match match) {
        return liveReading(rung, match, null);
    }

    static String liveReading(DataDepthLadder.Rung rung, StatsBombStore.Match match,
                              List<StatsBombStore.Match> pool) {
        return liveReading(rung, match, pool, false);
    }

    /**
     * Lane 5: every rung's live number carries its six-part guided read
     * (means / does-not-prove / sample / next check / check-yourself /
     * provenance) in the UI language — no rung shows a bare metric.
     */
    static String liveReading(DataDepthLadder.Rung rung, StatsBombStore.Match match,
                              List<StatsBombStore.Match> pool, boolean german) {
        if (rung == null || match == null || match.events == null || match.events.isEmpty()) return "";
        String home = match.homeTeam == null ? "" : match.homeTeam;
        String away = match.awayTeam == null ? "" : match.awayTeam;
        String label = home.isEmpty() || away.isEmpty()
                ? (german ? "dieses Spiel" : "this match")
                : home + (german ? " gegen " : " v ") + away;
        String caption = DataDepthLadder.tableCaption(rung, label,
                match.events.size(), german);
        switch (rung.id) {
            case "counts":
                return StatsBombAnalysis.providerCounts(match.events, home).reading(german) + "\n"
                        + StatsBombAnalysis.providerCounts(match.events, away).reading(german) + "\n"
                        + StatsBombAnalysis.countsExplanation(match.events, home,
                                "stored event data").text(german) + "\n" + caption;
            case "xg": {
                StatsBombAnalysis.TeamCounts homeCounts =
                        StatsBombAnalysis.providerCounts(match.events, home);
                StatsBombAnalysis.TeamCounts awayCounts =
                        StatsBombAnalysis.providerCounts(match.events, away);
                String unknownNote = "";
                if (homeCounts.xgUnknownShots > 0 || awayCounts.xgUnknownShots > 0) {
                    unknownNote = german
                            ? " Unbekanntes/ungültiges Provider-xG ausgeschlossen, nie als 0"
                                    + " gezählt (" + home + ": " + homeCounts.xgUnknownShots
                                    + " von " + homeCounts.shots + " Schüssen, " + away + ": "
                                    + awayCounts.xgUnknownShots + " von " + awayCounts.shots
                                    + " Schüssen)."
                            : " Unknown/invalid provider xG excluded, never counted"
                                    + " as 0 (" + home + ": " + homeCounts.xgUnknownShots + " of "
                                    + homeCounts.shots + " shots, " + away + ": "
                                    + awayCounts.xgUnknownShots + " of " + awayCounts.shots
                                    + " shots).";
                }
                return home + ": " + StatsBombAnalysis.xgHeadline(homeCounts, german)
                        + " · " + away + ": " + StatsBombAnalysis.xgHeadline(awayCounts, german)
                        + (german
                                ? " — Provider-xG aus den gespeicherten Schüssen summiert."
                                : " — provider xG summed from the stored shots.")
                        + unknownNote + "\n"
                        + StatsBombAnalysis.xgExplanation(match.events, home,
                                "stored event data").text(german) + "\n"
                        + StatsBombAnalysis.xgExplanation(match.events, away,
                                "stored event data").text(german) + "\n"
                        + StatsBombAnalysis.xaExplanation(match.events,
                                "stored event data").text(german) + "\n" + caption;
            }
            case "press-tilt": {
                StringBuilder who = new StringBuilder();
                for (String team : new String[]{home, away}) {
                    List<StatsBombAnalysis.PlayerCount> pressers =
                            StatsBombAnalysis.topPressers(match.events, team, 1);
                    if (!pressers.isEmpty()) {
                        StatsBombAnalysis.PlayerCount p = pressers.get(0);
                        who.append(team).append(german
                                        ? ": meiste Pressingaktionen "
                                        : ": most pressures ").append(p.player)
                                .append(" (").append(p.count).append("). ");
                    }
                }
                return StatsBombAnalysis.ppda(match.events, home).reading(german) + "\n"
                        + StatsBombAnalysis.ppda(match.events, away).reading(german) + "\n"
                        + StatsBombAnalysis.fieldTilt(match.events, home).reading(german) + "\n"
                        + StatsBombAnalysis.adjustedRatesReading(match.events, home, german) + "\n"
                        + StatsBombAnalysis.opponentAdjustedXgReading(pool, match, home,
                                german) + "\n"
                        + StatsBombAnalysis.per90LeaderReading(match, home, german) + "\n"
                        + StatsBombAnalysis.ppdaExplanation(match.events, home,
                                "stored event data").text(german) + "\n"
                        + StatsBombAnalysis.progressionExplanation(match.events, home,
                                "stored event data").text(german) + "\n"
                        + StatsBombAnalysis.fieldTiltExplanation(match.events, home,
                                "stored event data").text(german) + "\n"
                        + (who.length() == 0 ? "" : who.toString().trim() + "\n") + caption;
            }
            case "networks": {
                // D-27: node position = average pass origin (build-up biased);
                // edges are counts, centrality is per-100-passes normalised
                // in centralityReading. State it at the surface.
                StatsBombAnalysis.PassNetwork net = StatsBombAnalysis.passNetwork(match.events, home);
                StatsBombAnalysis.PassNetwork opp = StatsBombAnalysis.passNetwork(match.events, away);
                String top = "";
                if (!net.edges.isEmpty()) {
                    StatsBombAnalysis.NetworkEdge e = net.edges.get(0);
                    top = (german ? " Stärkste nachverfolgte Verbindung: "
                            : " Strongest traced link: ")
                            + e.from + " \u2192 " + e.to + " \u00d7" + e.count + ".";
                }
                String homeHub = net.centralityReading(german);
                String awayHub = opp.centralityReading(german);
                return home + ": " + net.nodes.size() + (german ? " Spieler, " : " players, ")
                        + net.edges.size()
                        + (german ? " nachverfolgte Verbindungen (Untergrenze)."
                                : " traced links (lower bound).") + top
                        + (homeHub.isEmpty() ? "" : " " + homeHub) + "\n"
                        + away + ": " + opp.nodes.size() + (german ? " Spieler, " : " players, ")
                        + opp.edges.size()
                        + (german ? " nachverfolgte Verbindungen (Untergrenze)."
                                : " traced links (lower bound).")
                        + (awayHub.isEmpty() ? "" : " " + awayHub) + "\n"
                        + StatsBombAnalysis.networkExplanation(match.events, home,
                                "stored event data").text(german) + "\n" + caption;
            }
            case "xt": {
                // D-07/R4: pooled fit wired — the pool is every imported match
                // on the device (renderLadder passes state.stored + this match).
                // Below the pooled floor it refuses with counts; VAEP
                // calibration (ASSUMED coefficients) reads on the same pool.
                ExpectedThreat.Fit fit = pool == null || pool.isEmpty()
                        ? ExpectedThreat.fit(match.events)
                        : ExpectedThreat.fitPooled(pool);
                // D-17 fitting pipeline + D-07 grid validation read on
                // the same pool; both refuse with counts when thin.
                String calibration = VaepModel.calibrationReading(pool, german)
                        + "\n" + VaepFitting.fit(pool).reading(german)
                        + "\n" + ExpectedThreat.validationReading(pool, german);
                // Partial-coverage audit: denominators + comparability
                // verdict EN+DE beside every xT/VAEP total on this rung.
                String coverage = VaepXtCoverage.reading(fit, match.events,
                        home, away, german);
                if (!fit.available) {
                    return fit.unavailableReason(german) + "\n" + coverage + "\n"
                            + calibration + "\n"
                            + StatsBombAnalysis.xtExplanation(fit, match.events, home,
                                    "stored event data").text(german) + "\n"
                            + StatsBombAnalysis.vaepExplanation(match.events, label,
                                    false, pool, "stored event data").text(german)
                            + "\n" + caption;
                }
                StringBuilder leaders = new StringBuilder();
                for (String team : new String[]{home, away}) {
                    List<ExpectedThreat.PlayerXt> tops = ExpectedThreat.playerXt(fit, match.events, team);
                    if (!tops.isEmpty() && tops.get(0).xt > 0) {
                        String leaderXt = String.format(Locale.ROOT, "%.2f", tops.get(0).xt);
                        leaders.append(team).append(german ? ": höchstes xT " : ": top xT ")
                                .append(tops.get(0).player)
                                .append(" +").append(german
                                        ? leaderXt.replace('.', ',') : leaderXt).append(". ");
                    }
                }
                String homeXt = String.format(Locale.ROOT, "%.2f",
                        ExpectedThreat.teamXt(fit, match.events, home));
                String awayXt = String.format(Locale.ROOT, "%.2f",
                        ExpectedThreat.teamXt(fit, match.events, away));
                return home + " xT " + (german ? homeXt.replace('.', ',') : homeXt)
                        + " · " + away + " xT " + (german ? awayXt.replace('.', ',') : awayXt)
                        + ". " + fit.fitLabel(german) + "\n" + coverage + "\n"
                        + calibration + "\n"
                        + StatsBombAnalysis.xtExplanation(fit, match.events, home,
                                "stored event data").text(german) + "\n"
                        + StatsBombAnalysis.vaepExplanation(match.events, label,
                                false, pool, "stored event data").text(german) + "\n"
                        + (leaders.length() == 0 ? "" : leaders.toString().trim() + "\n") + caption;
            }
            case "benchmark":
                // No cohort is computed on the ladder: the honest refusal
                // read plus the Benchmark route (next-step button) instead
                // of a bare caption dead end.
                return MetricExplainer.benchmark(null, "stored event data",
                        MetricExplainer.DataKind.EVENT).text(german)
                        + "\n" + caption;
            default:
                return caption;
        }
    }

    // ---- small view helpers (tokens only, no hardcoded colours) ----

    private static TextView body(Context c, String text) {
        TextView view = TrequoUi.text(c, text, PremiumUi.BODY_SP,
                TrequoTheme.TEXT_SECONDARY, false);
        view.setPadding(0, PremiumUi.dp(c, 8), 0, 0);
        return view;
    }

    private static TextView caption(Context c, String text) {
        TextView view = TrequoUi.text(c, text, TrequoTheme.TEXT_CAPTION,
                TrequoTheme.TEXT_MUTED, false);
        view.setPadding(0, PremiumUi.dp(c, 4), 0, 0);
        return view;
    }

    private static LinearLayout.LayoutParams topMargin(Context c, int step) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = TrequoTheme.space(c, step);
        return params;
    }

}
