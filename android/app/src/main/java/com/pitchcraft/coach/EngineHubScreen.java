package com.pitchcraft.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Engines hub (route {@code engines}, fix-all lane 3): the five engine
 * cards (Match / Player / Predictive / Training / Coaching) computed by
 * {@link EngineSurfaceModel} from on-device data only, each with its
 * uncertainty / provenance / next-check envelope and a route on — plus
 * entry cards for the stats ladder, coding templates, capstone
 * artefact and tracking honesty. Premium violet/gold, ghost pills,
 * headings + TalkBack descriptions; visible lines are the engine's own
 * honesty lines, capped per card with the full text spoken.
 */
final class EngineHubScreen {

    private final MainActivity a;
    private String drillCategory = "Possession";
    // Null until first gather: seeded from the remembered Session
    // Builder band, then the coach's chip choice for this visit.
    private String drillAgeBand;
    private String subjectPlayer = "";

    EngineHubScreen(MainActivity activity) { this.a = activity; }

    void render() {
        boolean german = "de".equals(Locale.getDefault().getLanguage());
        a.body.removeAllViews();
        a.body.addView(RoutePills.strip(a,
                new String[]{a.getString(R.string.engines_back)},
                new String[]{a.getString(R.string.engines_back_desc)},
                new Runnable[]{() -> a.showPageBack("analysehome")}));
        TextView title = a.text(a.getString(R.string.engines_title),
                TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true);
        TrequoA11y.heading(title);
        a.body.addView(title);
        a.body.addView(a.text(a.getString(R.string.engines_subtitle),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));

        EngineSurfaceModel.Inputs in = gather();
        for (EngineSurfaceModel.Section s : EngineSurfaceModel.build(in))
            addSection(s, german, in);
        addEntryCards(german);
        TrackingHonestyLabel.addTo(a, TrackingHonestyLabel.Kind.TRACKING_CLIP);
    }

    private EngineSurfaceModel.Inputs gather() {
        EngineSurfaceModel.Inputs in = new EngineSurfaceModel.Inputs();
        in.drillCategory = drillCategory;
        if (drillAgeBand == null) drillAgeBand = SignatureChips.rememberedBand(a);
        in.drillAgeBand = drillAgeBand;
        in.subjectPlayer = subjectPlayer;
        KeyValueStore store = new StoreKeyValue(a.store);
        StatsBombStore sb = new StatsBombStore(store);
        in.matches = new ArrayList<>(sb.all());
        if (EngineSurfaceModel.pickMatch(in.matches) == null) {
            StatsBombStore.Match sample = loadSample(sb);
            if (sample != null) in.matches.add(sample);
        }
        in.weeks = new MatchWeek(store).all();
        for (GameModelRules.Area area : GameModelRules.AREAS)
            in.modelTexts.put(area.id, store.get(area.key, ""));
        in.signal = completeSignal(store, in);
        in.results = resultPool(in.matches);
        gatherIdp(in);
        return in;
    }

    /** Signals completed (lane H P1-1): IDP due/overdue, findings, review. */
    CoachingEngine.Signal completeSignal(KeyValueStore store,
                                         EngineSurfaceModel.Inputs in) {
        CoachingEngine.Signal signal = new CoachingEngine.Signal();
        if (!in.weeks.isEmpty()) {
            MatchWeek.Week latest = in.weeks.get(in.weeks.size() - 1);
            for (MatchWeek.Day d : latest.days) if (!d.done) {
                signal.matchWeekUnfinished = true;
                signal.matchWeekNextDay = d.code;
                break;
            }
        }
        PredictiveEngine.LoadRead load =
                PredictiveEngine.loadRead(TrainingEngine.dailyLoads(in.weeks));
        signal.loadFlagWatch = load.flag == PredictiveEngine.LoadFlag.WATCH;
        signal.loadFlagEaseOff = load.flag == PredictiveEngine.LoadFlag.EASE_OFF;
        RetentionForecast.Forecast retention = RetentionForecast.compute(
                store, a.lessonIds(), System.currentTimeMillis());
        signal.retentionDueNow = retention.dueNow;
        signal.retentionAtRisk = retention.atRisk;
        for (CoachingEngine.ModelGap gap : CoachingEngine.gameModelGaps(in.modelTexts))
            if ("empty".equals(gap.state)) signal.gameModelCoreAreasEmpty++;
        signal.gameModelFindings = GameModelRules.check(in.modelTexts).size();
        // Unreviewed: a stored (non-sample) match exists and no match
        // review has ever been saved. Absence is stated, never guessed
        // per-match beyond that.
        boolean hasStored = false;
        for (StatsBombStore.Match m : in.matches) if (!m.sample) hasStored = true;
        signal.lastMatchUnreviewed = hasStored
                && store.get(DiagnosisLoop.REVIEW_KEY, "").trim().isEmpty();
        try {
            String raw = a.getSharedPreferences("pitchcraft_playerdev",
                    Context.MODE_PRIVATE).getString(PlayerIdp.KEY, "");
            final String blob = raw == null ? "" : raw;
            KeyValueStore idpKv = new KeyValueStore() {
                @Override public String get(String k, String f) { return blob; }
                @Override public void put(String k, String v) { }
            };
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            for (PlayerIdp.Plan p : new PlayerIdp(idpKv).all())
                for (PlayerIdp.Goal g : p.goals) {
                    if (g.done) continue;
                    int days = g.daysToReview(today);
                    if (days < 0) signal.idpReviewsOverdue++;
                    else if (days <= PlayerIdp.DUE_SOON_DAYS) signal.idpReviewsDue++;
                }
        } catch (RuntimeException e) {
            // IDP signals are additive; the hub must never fail on them.
            android.util.Log.w("Trequo", "engines hub IDP signal skipped", e);
        }
        return signal;
    }

    private void gatherIdp(EngineSurfaceModel.Inputs in) {
        try {
            SharedPreferences prefs = a.getSharedPreferences(
                    "pitchcraft_playerdev", Context.MODE_PRIVATE);
            String raw = prefs.getString(PlayerIdp.KEY, "");
            final String blob = raw == null ? "" : raw;
            KeyValueStore idpKv = new KeyValueStore() {
                @Override public String get(String k, String f) { return blob; }
                @Override public void put(String k, String v) { }
            };
            PlayerIdp.Goal best = null;
            for (PlayerIdp.Plan p : new PlayerIdp(idpKv).all())
                for (PlayerIdp.Goal g : p.goals)
                    if (best == null || g.checkIns.size() > best.checkIns.size()) best = g;
            if (best != null) {
                in.idpArea = best.area;
                for (PlayerIdp.CheckIn c : best.checkIns) {
                    long day = epochDay(c.date);
                    if (day != Long.MIN_VALUE)
                        in.idpSeries.add(new double[]{day, c.rating});
                }
            }
        } catch (RuntimeException e) {
            android.util.Log.w("Trequo", "engines hub IDP gather skipped", e);
        }
    }

    static long epochDay(String yyyyMmDd) {
        try {
            String[] p = yyyyMmDd.split("-");
            return java.time.LocalDate.of(Integer.parseInt(p[0]),
                    Integer.parseInt(p[1]), Integer.parseInt(p[2])).toEpochDay();
        } catch (Exception e) { return Long.MIN_VALUE; }
    }

    /** Stored results + canonical catalogue, de-duplicated by fixture. */
    private List<PredictiveEngine.Result> resultPool(List<StatsBombStore.Match> matches) {
        List<PredictiveEngine.Result> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (StatsBombStore.Match m : matches) {
            if (m.homeScore == null || m.awayScore == null) continue;
            String key = m.date + "|" + m.homeTeam + "|" + m.awayTeam;
            if (!seen.add(key)) continue;
            long day = epochDay(m.date);
            if (day != Long.MIN_VALUE)
                out.add(new PredictiveEngine.Result(m.homeTeam, m.awayTeam,
                        m.homeScore, m.awayScore, day));
        }
        try {
            CanonicalLibrary.ensureLoaded(a);
            for (CanonicalLibrary.Match m : CanonicalLibrary.all()) {
                if (m.homeScore < 0 || m.awayScore < 0) continue;
                String key = m.date + "|" + m.home + "|" + m.away;
                if (!seen.add(key)) continue;
                long day = epochDay(m.date);
                if (day != Long.MIN_VALUE)
                    out.add(new PredictiveEngine.Result(m.home, m.away,
                            m.homeScore, m.awayScore, day));
            }
        } catch (RuntimeException e) {
            android.util.Log.w("Trequo", "canonical catalogue pool skipped", e);
        }
        return out;
    }

    private StatsBombStore.Match loadSample(StatsBombStore store) {
        try (InputStream in = a.getAssets().open(StatsBombStore.SAMPLE_ASSET)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return store.save(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) { return null; }
    }

    private void addSection(EngineSurfaceModel.Section s, boolean german,
                            EngineSurfaceModel.Inputs in) {
        LinearLayout card = a.card();
        TextView head = a.text((german ? s.titleDe : s.titleEn).toUpperCase(Locale.ROOT),
                TrequoTheme.TEXT_LABEL, TrequoTheme.PREMIUM_GOLD, true);
        TrequoA11y.heading(head);
        card.addView(head);
        List<String> lines = s.lines(german);
        int shown = Math.min(lines.size(), 8);
        for (int i = 0; i < shown; i++)
            card.addView(a.text(lines.get(i), TrequoTheme.TEXT_BODY,
                    i == 0 ? TrequoTheme.TEXT : TrequoTheme.TEXT_SECONDARY, i == 0));
        if (lines.size() > shown)
            card.addView(a.text(a.getResources().getQuantityString(R.plurals.engines_more_lines,
                    lines.size() - shown, lines.size() - shown),
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        // Envelope: uncertainty / provenance / next check, always visible.
        String[] env = s.insight.lines(german);
        for (int i = 1; i < env.length; i++)
            card.addView(a.text(env[i], TrequoTheme.TEXT_CAPTION,
                    i == 3 ? TrequoTheme.PREMIUM_GOLD : TrequoTheme.TEXT_MUTED, false));
        StringBuilder desc = new StringBuilder(german ? s.titleDe : s.titleEn);
        for (String line : lines) desc.append(". ").append(line);
        desc.append(". ").append(s.insight.text(german));
        card.setContentDescription(desc.toString());
        a.body.addView(card);

        if (s.engine == EngineInsight.Engine.TRAINING) {
            addCategoryChips(german);
            addAgeBandChips(german);
        }
        if (s.engine == EngineInsight.Engine.PLAYER) addPlayerChips(in, german);
        if (s.engine == EngineInsight.Engine.COACHING) {
            a.body.addView(RoutePills.strip(a,
                    new String[]{german ? s.routeDe : s.routeEn,
                            a.getString(R.string.engines_coachk_pack)},
                    new String[]{german ? s.routeDe : s.routeEn,
                            a.getString(R.string.engines_coachk_pack_desc)},
                    new Runnable[]{() -> a.showPage(s.route), () -> openCoachKPack(in, german)}));
        } else {
            a.body.addView(RoutePills.strip(a,
                    new String[]{german ? s.routeDe : s.routeEn},
                    new String[]{german ? s.routeDe : s.routeEn},
                    new Runnable[]{() -> a.showPage(s.route)}));
        }
    }

    private void addCategoryChips(boolean german) {
        List<String> cats = new ArrayList<>();
        for (String c : DrillLibraryData.CATS) if (!"All".equals(c)) cats.add(c);
        String[] labels = cats.toArray(new String[0]);
        Runnable[] actions = new Runnable[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final String cat = labels[i];
            actions[i] = () -> { drillCategory = cat; render(); };
        }
        a.body.addView(RoutePills.strip(a, labels, labels, actions));
    }

    /** Age-band chips for drill selection, same bands as Session Builder. */
    private void addAgeBandChips(boolean german) {
        List<SessionDesignEngine.AgeBand> bands = SessionDesignEngine.AGE_BANDS;
        String[] labels = new String[bands.size()];
        String[] descriptions = new String[bands.size()];
        Runnable[] actions = new Runnable[bands.size()];
        for (int i = 0; i < bands.size(); i++) {
            final String bandId = bands.get(i).id;
            labels[i] = TrainingEngine.ageBandLabel(bandId, german);
            descriptions[i] = (german ? "Altersband " : "Age band ") + labels[i]
                    + (bandId.equals(drillAgeBand)
                            ? (german ? ", ausgewählt" : ", selected") : "");
            actions[i] = () -> { drillAgeBand = bandId; render(); };
        }
        a.body.addView(RoutePills.strip(a, labels, descriptions, actions));
    }

    private void addPlayerChips(EngineSurfaceModel.Inputs in, boolean german) {
        StatsBombStore.Match m = EngineSurfaceModel.pickMatch(in.matches);
        if (m == null) return;
        List<String> names = new ArrayList<>(
                EngineSurfaceModel.playerTotals(m).keySet());
        if (names.size() > 6) names = names.subList(0, 6);
        String[] labels = names.toArray(new String[0]);
        Runnable[] actions = new Runnable[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final String name = labels[i];
            actions[i] = () -> { subjectPlayer = name; render(); };
        }
        if (labels.length > 0)
            a.body.addView(RoutePills.strip(a, labels, labels, actions));
    }

    private void openCoachKPack(EngineSurfaceModel.Inputs in, boolean german) {
        String pack = CoachingEngine.coachKContextPack(in.signal, in.modelTexts, german);
        List<String> lines = new ArrayList<>();
        for (String line : pack.split("\n")) if (!line.trim().isEmpty()) lines.add(line.trim());
        a.pendingCoachContext = CoachKContext.forSurface(
                CoachKSurfaceContext.Surface.MATCH_ANALYSIS,
                a.getString(R.string.engines_title), String.join("\n", lines),
                "engines", new ArrayList<>());
        a.showPage("coach");
    }

    /** Stats ladder, coding templates, capstone, tracking entries. */
    private void addEntryCards(boolean german) {
        entryCard(R.string.engines_ladder_title, R.string.engines_ladder_body,
                new String[]{a.getString(R.string.engines_ladder_open),
                        a.getString(R.string.engines_benchmark_open)},
                new Runnable[]{() -> a.showPage("analysislearn"),
                        () -> a.showPage("benchmark")});
        entryCard(R.string.engines_coding_title, R.string.engines_coding_body,
                new String[]{a.getString(R.string.engines_coding_open),
                        a.getString(R.string.engines_tagger_open)},
                new Runnable[]{() -> a.showPage("analysisguide"),
                        () -> a.showPage("tagger")});
        entryCard(R.string.engines_capstone_title, R.string.engines_capstone_body,
                new String[]{a.getString(R.string.engines_capstone_open),
                        a.getString(R.string.engines_portfolio_open)},
                new Runnable[]{() -> a.showPage("proveit"),
                        () -> a.showPage("portfolio")});
        entryCard(R.string.engines_tracking_title, R.string.engines_tracking_body,
                new String[]{a.getString(R.string.engines_tracking_open),
                        a.getString(R.string.engines_clipimport_open)},
                new Runnable[]{() -> a.showPage("trackingclip"),
                        () -> a.showPage("clipimport")});
    }

    private void entryCard(int titleRes, int bodyRes, String[] labels, Runnable[] actions) {
        LinearLayout card = a.card();
        TextView head = a.text(a.getString(titleRes),
                TrequoTheme.TEXT_LABEL, TrequoTheme.accent(), true);
        TrequoA11y.heading(head);
        card.addView(head);
        card.addView(a.text(a.getString(bodyRes),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        card.setContentDescription(a.getString(titleRes) + ". " + a.getString(bodyRes));
        a.body.addView(card);
        a.body.addView(RoutePills.strip(a, labels, labels, actions));
    }
}
