package com.pitchcraft.coach;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

/** Planner tab: week strip, tonight's session cover with Start, and the running session. */
final class DJugendPlannerView {
    private static final List<Integer> MINUTE_CHOICES = Arrays.asList(45, 60, 75, 90);
    private static final List<Integer> PLAYER_CHOICES = Arrays.asList(8, 10, 12, 14, 16, 18);

    private final MainActivity a;
    private final DJugendData data;
    private final Runnable redraw;
    private final Runnable toFeedback;

    DJugendPlannerView(MainActivity a, DJugendData data, Runnable redraw, Runnable toFeedback) {
        this.a = a;
        this.data = data;
        this.redraw = redraw;
        this.toFeedback = toFeedback;
    }

    void render() {
        migrateAttendanceLocalOnly();
        pruneDatedKeys();
        long now = System.currentTimeMillis();
        a.body.addView(weekStrip(now));
        DJugendRun.Active run = DJugendRun.decode(data.kv.get(DJugendRun.KEY_RUN, ""), data.library());
        if (run != null) renderRunning(run, now);
        else {
            a.getWindow().clearFlags(
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            renderCover(now);
        }
    }

    private android.content.SharedPreferences playerPrefs() {
        return a.getSharedPreferences("pitchcraft_playerdev",
                android.content.Context.MODE_PRIVATE);
    }

    /**
     * R-2: attendance/groups are minors' data. They live only in the
     * local-only player file; any legacy general-store copy (which rode
     * backup/sync) is moved there and removed from the general store.
     */
    private void migrateAttendanceLocalOnly() {
        try {
            android.content.SharedPreferences local = playerPrefs();
            android.content.SharedPreferences.Editor into = local.edit();
            boolean moved = false;
            for (String k : data.kv.keys()) {
                if (k.startsWith("djugend.attendance.") || k.startsWith("djugend.group.")) {
                    if (!local.contains(k)) {
                        into.putString(k, data.kv.get(k, ""));
                        moved = true;
                    }
                    data.kv.remove(k);
                }
            }
            if (moved) into.apply();
        } catch (RuntimeException ignored) {
            // Migration is additive; backup exclusion already protects data.
        }
    }

    /**
     * Bounded dated keys (F-20): attendance older than a year, kit-plan
     * ticks older than 30 days and kit ticks of finished runs are pruned.
     * Today's keys are never touched.
     */
    private void pruneDatedKeys() {
        try {
            String today = DailySessionStore.dateString(System.currentTimeMillis());
            android.content.SharedPreferences local = playerPrefs();
            android.content.SharedPreferences.Editor ed = local.edit();
            boolean changed = false;
            for (String k : local.getAll().keySet()) {
                if (k.startsWith("djugend.attendance.") && k.length() > 31) {
                    String day = k.substring(19, 29);
                    String cutoff = CoachingHandoffs.datePlus(today, -365);
                    if (!cutoff.isEmpty() && day.compareTo(cutoff) < 0) {
                        ed.remove(k);
                        changed = true;
                    }
                }
            }
            if (changed) ed.apply();
            String kitCutoff = CoachingHandoffs.datePlus(today, -30);
            for (String k : data.kv.keys()) {
                if (k.startsWith("djugend.kit.plan.") && k.length() > 27) {
                    String day = k.substring(17, 27);
                    if (!kitCutoff.isEmpty() && day.compareTo(kitCutoff) < 0) {
                        data.kv.remove(k);
                    }
                } else if (k.startsWith("djugend.kit.") && !k.startsWith("djugend.kit.plan.")) {
                    String[] parts = k.split("\\.");
                    try {
                        long started = Long.parseLong(parts[2]);
                        DJugendRun.Active run = DJugendRun.decode(
                                data.kv.get(DJugendRun.KEY_RUN, ""), data.library());
                        if (run == null || run.startedMs != started) data.kv.remove(k);
                    } catch (RuntimeException ignored) {
                        data.kv.remove(k);
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Pruning never blocks the planner.
        }
    }

    private View weekStrip(long now) {
        // heading added by caller order below via box kicker
        Set<Integer> days = DJugendRun.parseDays(data.kv.get(DJugendRun.KEY_DAYS, ""));
        int today = DJugendRun.dayIndex(now);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        List<String> dates = DJugendRun.weekDates(now);
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            boolean training = days.contains(i);
            String num = dates.get(i).substring(8);
            TrequoWorld w = TrequoWorld.DJUGEND;
            boolean isToday = i == today;
            TextView cell = MockUi.mono(a, DJugendRun.DAY_LABELS[i].substring(0, 1).toUpperCase(java.util.Locale.ROOT) + "\n" + num
                    + (training ? "\n\u2022" : "\n "), 11, isToday ? w.onAccent : w.fg);
            cell.setGravity(android.view.Gravity.CENTER);
            cell.setBackground(isToday ? MockUi.round(w.accent, 14, a) : MockUi.stroke(training ? PremiumUi.WHITE_12 : PremiumUi.WHITE_05, w.controlRim(), 14, a));
            cell.setMinHeight(PremiumUi.dp(a, 76));
            cell.setMinWidth(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
            cell.setContentDescription(DJugendRun.DAY_LABELS[i] + " " + num + (training ? ", Training" : ", frei")
                    + (i == today ? ", heute" : "") + ". Tippen, um Training ein- oder auszuschalten.");
            DJugendUi.selectable(cell, training, cell.getContentDescription().toString());
            cell.setOnClickListener(v -> {
                Set<Integer> next = DJugendRun.parseDays(data.kv.get(DJugendRun.KEY_DAYS, ""));
                if (!next.remove(idx)) next.add(idx);
                data.kv.put(DJugendRun.KEY_DAYS, DJugendRun.formatDays(next));
                redraw.run();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            // 2 dp gaps: 7 cells of at least 48 dp fit a 390 dp screen with the page padding.
            lp.rightMargin = i < 6 ? PremiumUi.dp(a, 2) : 0;
            row.addView(DJugendUi.enter(cell, i), lp);
        }
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        box.addView(DJugendUi.kicker(a, "Woche \u00B7 Week \u00B7 Trainingstage antippen"));
        box.addView(row);
        if (!days.isEmpty()) box.addView(DJugendUi.body(a,
                days.contains(today) ? "Heute ist Training." : "Heute ist trainingsfrei."));
        return box;
    }

    private void renderCover(long now) {
        String today = DailySessionStore.dateString(now);
        List<JSONObject> players = data.players();
        String suggested = DJugendData.suggestedFocus(players, today);
        String focus = data.kv.get(DJugendRun.KEY_FOCUS, "");
        int minutes = data.kv.getInt(DJugendRun.KEY_MINUTES, DJugendSessionEngine.DEFAULT_TOTAL_MIN);
        int playersTonight = data.kv.getInt(DJugendRun.KEY_PLAYERS_TONIGHT,
                players.isEmpty() ? 12 : PLAYER_CHOICES.get(Math.max(0, Math.min(PLAYER_CHOICES.size() - 1, (players.size() - 8 + 1) / 2))));
        boolean gk = !"0".equals(data.kv.get(DJugendRun.KEY_GK, "1"));
        java.util.Set<String> recent = new java.util.HashSet<>();
        for (String id : data.kv.get(DJugendRun.KEY_RECENT, "").split(",")) if (!id.isEmpty()) recent.add(id);
        final DJugendSessionEngine.Session plan = DJugendSessionEngine.plan(data.library(), data.track(),
                data.scenario(), focus, minutes, now, playersTonight, gk, recent);

        TrequoWorld dw = TrequoWorld.DJUGEND;
        android.widget.FrameLayout hero = new android.widget.FrameLayout(a);
        hero.setTag("dj-hero");
        hero.setBackground(MockUi.round(dw.bg, 22, a));
        hero.setClipToOutline(true);
        hero.addView(MockUi.photo(a, "inspo_barcelona", dw).focus(0.5f, 0.28f)
                .scrim(new int[]{PremiumUi.TRANSPARENT, PremiumUi.ALPHA_20, PremiumUi.GROUND_93}, new float[]{0f, 0.4f, 1f}), MockUi.fl(-1, -1));
        LinearLayout hin = MockUi.row(a);
        hin.setGravity(android.view.Gravity.BOTTOM);
        hin.setPadding(PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 14), PremiumUi.dp(a, 14));
        LinearLayout ht = MockUi.col(a);
        ht.addView(MockUi.kicker(a, "Heutige Einheit", dw.fg));
        TextView hd = MockUi.disp(a, plan.totalMinutes + " Minuten" + (focus.isEmpty() ? "" : " \u00B7 " + DJugendUi.areaLabel(focus)), 26, dw.fg);
        hd.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        ht.addView(hd);
        hin.addView(ht, new LinearLayout.LayoutParams(0, -2, 1f));
        View startBtn = MockUi.pill(a, "Start", dw.accent, dw.onAccent, true, () -> {
            data.kv.remove("djugend.swapUndo.v1"); // stale undo never crosses runs
            data.kv.put(DJugendRun.KEY_RUN, DJugendRun.encode(
                    new DJugendRun.Active(plan, System.currentTimeMillis(), new java.util.HashSet<String>())));
            redraw.run();
        });
        // Exact label kept: existing tests and TalkBack muscle memory tap by it.
        startBtn.setContentDescription(startBtn.getContext().getString(R.string.cd_start_session));
        hin.addView(startBtn);
        hero.addView(hin, MockUi.fl(-1, -1, android.view.Gravity.BOTTOM));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 190));
        heroLp.topMargin = PremiumUi.dp(a, 14);
        MockUi.lift(hero, dw.accent, 12);
        a.body.addView(DJugendUi.enter(hero, 2), heroLp);
        // Lane C visible-word budget: the plan summary duplicates the hero
        // minutes and the load bar's description, so it folds into the
        // Co-Trainer disclosure below instead of sitting under the hero.

        // Load bar: one segment per block, widths in minutes.
        a.body.addView(DJugendUi.kicker(a, "Belastung \u00B7 " + plan.totalMinutes + " min"));
        LinearLayout bar = MockUi.row(a);
        int seg = 0;
        for (DailySession.Item it : plan.planItems) bar.addView(segment((int) Math.max(1, Math.round(it.estMinutes)), seg++));
        for (DJugendDrillLibrary.Drill d : plan.drills) bar.addView(segment((int) Math.max(1, d.estMinutes), seg++));
        bar.setFocusable(true);
        bar.setMinimumHeight(PremiumUi.dp(a, 48));
        bar.setContentDescription("Belastung: " + Math.round(plan.plannedMinutes()) + " von " + plan.totalMinutes
                + " Minuten belegt, " + (plan.planItems.size() + plan.drills.size()) + " Bausteine");
        a.body.addView(bar, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 48)));

        a.body.addView(notes("Co-Trainer \u00B7 In 4 Schritten bereit",
                DJugendUi.body(a, plan.drills.size() + " Drills, " + plan.planItems.size()
                        + " Lern- und Entscheidungsbausteine, " + Math.round(plan.plannedMinutes())
                        + " von " + plan.totalMinutes + " Minuten belegt."),
                DJugendUi.body(a, "1 Kinderzahl w\u00E4hlen  \u00B7  2 Dauer & Schwerpunkt  \u00B7  3 Material packen  \u00B7  4 Start dr\u00FCcken und Drills abhaken. Danach Reflexion im Feedback-Tab."),
                DJugendUi.body(a, "Freigegeben (pers\u00F6nlich, DE): vor Ort Sicherheit und Alter pr\u00FCfen.")));
        a.body.addView(DJugendUi.kicker(a, "Kinder heute · Players tonight"));
        List<String> playerLabels = new ArrayList<>();
        for (int n : PLAYER_CHOICES) playerLabels.add(n + " Kinder");
        a.body.addView(DJugendUi.rail(a, playerLabels, PLAYER_CHOICES.indexOf(playersTonight), i -> {
            data.kv.put(DJugendRun.KEY_PLAYERS_TONIGHT, String.valueOf(PLAYER_CHOICES.get(i)));
            redraw.run();
        }));
        // Matchday rotation (dj-14) + 4-week block (dj-13): honest labels
        // from DJugendRotationPlanner next to every number.
        DJugendRotationPlanner.Rotation rotation =
                DJugendRotationPlanner.plan(playersTonight, 9, 60);
        LinearLayout rotationList = new LinearLayout(a);
        rotationList.setOrientation(LinearLayout.VERTICAL);
        rotationList.addView(DJugendUi.body(a, rotation.rotationLabel()));
        rotationList.addView(DJugendUi.body(a,
                "Wechselblock: " + DJugendRotationPlanner.blockMinutes(rotation)
                        + " min. Vier-Wochen-Block: Spielaufbau → Umschalten → "
                        + "Verteidigen → Abschluss, zwei Einheiten pro Woche "
                        + "(Trequo-Planungshilfe, keine Verbandsregel)."));
        a.body.addView(notes("Spieltag-Rotation \u00B7 Matchday rotation", rotationList));
        // F-20 attendance by alias (optional, local only, aliases never names):
        // tap who is here; headcount rail above stays the planning number.
        try {
            String rawPlayers = a.getSharedPreferences("pitchcraft_playerdev",
                    android.content.Context.MODE_PRIVATE).getString("data.v1", "");
            java.util.List<PlayerIdp.PlayerRef> roster =
                    PlayerIdp.parseExistingPlayers(rawPlayers);
            if (!roster.isEmpty()) {
                a.body.addView(DJugendUi.kicker(a,
                        "Anwesend · Attendance (Kürzel, nur auf diesem Gerät)"));
                String attDay = DailySessionStore.dateString(System.currentTimeMillis());
                android.content.SharedPreferences local = playerPrefs();
                for (PlayerIdp.PlayerRef ref : roster) {
                    String key = "djugend.attendance." + attDay + "." + ref.id;
                    String groupKey = "djugend.group." + ref.id;
                    boolean here = "1".equals(local.getString(key, ""));
                    String group = local.getString(groupKey, "");
                    a.body.addView(CreateStudiosUi.chip(a,
                            (here ? "\u2713 " : "") + ref.alias
                                    + (group.isEmpty() ? "" : " \u00b7 " + group), here,
                            ref.alias + (here ? ", anwesend" : ", nicht markiert")
                                    + (group.isEmpty() ? "" : ", Gruppe " + group), () -> {
                                if (here) local.edit().remove(key).apply();
                                else local.edit().putString(key, "1").apply();
                                redraw.run();
                            }));
                    // F-20 groups: tap cycles no group -> A -> B (local only).
                    a.body.addView(CreateStudiosUi.chip(a,
                            "Gruppe " + (group.isEmpty() ? "\u2013" : group) + ": " + ref.alias,
                            !group.isEmpty(),
                            "Gruppe für " + ref.alias + " wechseln", () -> {
                                String next = group.isEmpty() ? "A"
                                        : "A".equals(group) ? "B" : "";
                                if (next.isEmpty()) local.edit().remove(groupKey).apply();
                                else local.edit().putString(groupKey, next).apply();
                                redraw.run();
                            }));
                }
                a.body.addView(a.button("Anwesenheit exportieren · Export attendance", () -> {
                    StringBuilder sb = new StringBuilder(
                            "Anwesenheit (Kürzel, nur dieses Gerät)\n");
                    for (PlayerIdp.PlayerRef ref : roster) {
                        String g = local.getString("djugend.group." + ref.id, "");
                        sb.append(ref.alias)
                                .append("1".equals(local.getString(
                                        "djugend.attendance." + attDay + "." + ref.id, ""))
                                        ? ": anwesend" : ": nicht markiert")
                                .append(g.isEmpty() ? "" : " \u00b7 Gruppe " + g)
                                .append("\n");
                    }
                    android.content.Intent send = new android.content.Intent(
                            android.content.Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, sb.toString());
                    a.startActivity(android.content.Intent.createChooser(send,
                            "Export attendance"));
                }));
            }
        } catch (RuntimeException ignored) {
            // Attendance picker is additive; headcount planning still works.
        }
        a.body.addView(CreateStudiosUi.chip(a, gk ? "Torwart dabei" : "Kein Torwart", gk,
                gk ? "Torwart dabei" : "Kein Torwart", () -> {
                    data.kv.put(DJugendRun.KEY_GK, gk ? "0" : "1");
                    redraw.run();
                }));
        java.util.List<String> kit = DJugendSessionEngine.equipment(plan);
        LinearLayout kitList = new LinearLayout(a);
        kitList.setOrientation(LinearLayout.VERTICAL);
        kitList.addView(DJugendUi.body(a, "Geplant f\u00FCr " + playersTonight
                + " Kinder. Drills mit h\u00F6herer Mindestzahl sind automatisch raus."));
        // F-20: plan-screen kit is checkable too (state kept per day).
        String kitDay = DailySessionStore.dateString(System.currentTimeMillis());
        for (String e : kit) {
            String key = "djugend.kit.plan." + kitDay + "." + e;
            boolean got = "1".equals(data.kv.get(key, ""));
            kitList.addView(CreateStudiosUi.chip(a, (got ? "\u2713 " : "\u2610 ") + e, got,
                    "Material " + e + (got ? ", vorhanden" : ", fehlt noch"), () -> {
                        data.kv.put(key, got ? "" : "1");
                        redraw.run();
                    }));
        }
        a.body.addView(notes("Material \u00B7 Equipment (" + kit.size() + ")", kitList));
        a.body.addView(DJugendUi.kicker(a, "Dauer \u00B7 Duration"));
        List<String> mins = new ArrayList<>();
        for (int m : MINUTE_CHOICES) mins.add(m + " min");
        a.body.addView(DJugendUi.rail(a, mins, MINUTE_CHOICES.indexOf(minutes), i -> {
            data.kv.put(DJugendRun.KEY_MINUTES, String.valueOf(MINUTE_CHOICES.get(i)));
            redraw.run();
        }));

        a.body.addView(DJugendUi.kicker(a, "Schwerpunkt \u00B7 Focus"));
        List<String> labels = new ArrayList<>();
        labels.add("Ohne \u00B7 None");
        for (String id : DJugendDevelopment.AREAS) labels.add(DJugendUi.areaLabelBilingual(id));
        int chosen = focus.isEmpty() ? 0 : DJugendDevelopment.AREAS.indexOf(focus) + 1;
        a.body.addView(DJugendUi.rail(a, labels, chosen, i -> {
            data.kv.put(DJugendRun.KEY_FOCUS, i == 0 ? "" : DJugendDevelopment.AREAS.get(i - 1));
            redraw.run();
        }));
        final String suggestedLine = suggested.isEmpty()
                ? "Kein Schwerpunkt vorgeschlagen: Für keinen Bereich liegen genug Beobachtungen vor."
                : "Vorschlag aus euren Beobachtungen (gemessen): " + DJugendUi.areaLabel(suggested) + ".";

        a.body.addView(DJugendUi.kicker(a, "Ablauf auf dem Platz \u00B7 Running order"));
        int n = 1;
        for (DJugendDrillLibrary.Drill d : plan.drills) {
            a.body.addView(runningOrderRow(n++, d.nameDe, d.estMinutes,
                    DJugendSessionEngine.phase(d) + " · " + DJugendSessionEngine.adaptation(d, playersTonight)));
        }
        if (!plan.planItems.isEmpty()) {
            // Coach prep is not pitch running order: fold it behind a
            // disclosure (Lane C visible-word budget) instead of listing
            // it under the drills. Rows stay in the tree for TalkBack.
            LinearLayout prepList = new LinearLayout(a);
            prepList.setOrientation(LinearLayout.VERTICAL);
            prepList.addView(DJugendUi.body(a,
                    "Vorbereitung für dich, nicht mit den Kindern."));
            for (DailySession.Item it : plan.planItems) {
                prepList.addView(runningOrderRow(0, it.title, Math.round(it.estMinutes), it.kind));
            }
            a.body.addView(notes("Vorbereitung · Coach prep", prepList));
        }
        if (n == 1) a.body.addView(DJugendUi.body(a, "Noch nichts geplant."));
        LinearLayout whyList = new LinearLayout(a);
        whyList.setOrientation(LinearLayout.VERTICAL);
        whyList.addView(DJugendUi.body(a, suggestedLine));
        for (String w : plan.whyLines) whyList.addView(DJugendUi.body(a, "\u2022 " + w));
        a.body.addView(notes("Warum diese Auswahl \u00B7 Why this selection", whyList));

        // Week planning: next training day + focus rotation per day.
        java.util.Set<Integer> days = DJugendRun.parseDays(data.kv.get(DJugendRun.KEY_DAYS, ""));
        String rotFocus = !focus.isEmpty() ? focus : suggested;
        LinearLayout weekList = new LinearLayout(a);
        weekList.setOrientation(LinearLayout.VERTICAL);
        weekList.addView(DJugendUi.body(a, DJugendCoTrainer.nextLabel(days, now)));
        for (DJugendCoTrainer.DayPlan dp : DJugendCoTrainer.weekPlan(days, now, rotFocus, minutes)) {
            weekList.addView(DJugendUi.body(a, "\u2022 " + dp.label()));
        }
        if (!days.isEmpty()) {
            weekList.addView(DJugendUi.body(a, "Schwerpunkt rotiert pro Trainingstag (Vorschlag, "
                    + "keine Periodisierung). Freigabe gilt f\u00FCr pers\u00F6nliche DE-Nutzung."));
        }
        a.body.addView(notes("Wochenplan \u00B7 Week planning", weekList));

        // Audio learning: listen to the whole session, opt-in on press;
        // controls fold behind one row (visible-word budget, Lane C).
        final java.util.List<String> script = AudioLearning.scriptForSession(plan);
        a.body.addView(notes("Audio \u00B7 Einheit anh\u00F6ren ("
                        + AudioLearning.estimateMinutes(script) + " min)",
                a.button("Einheit anhören \u00B7 Listen ("
                        + AudioLearning.estimateMinutes(script) + " min)", () ->
                        AudioSpeaker.speak(a, script, java.util.Locale.GERMAN, () ->
                                a.body.addView(DJugendUi.body(a,
                                        "Keine Sprachausgabe auf diesem Gerät gefunden. "
                                        + "Der Ablauf steht oben als Text.")))),
                a.button("Audio stoppen \u00B7 Stop audio", AudioSpeaker::stop),
                a.button("Audio Pause \u00B7 Pause audio", AudioSpeaker::pause),
                a.button("Audio weiter \u00B7 Resume audio", () ->
                        AudioSpeaker.resume(a, () -> a.body.addView(DJugendUi.body(a,
                                "Keine Sprachausgabe auf diesem Ger\u00E4t gefunden."))))));

        // F-04: corrupt eval blobs are surfaced, never overwritten.
        for (String corruptKey : new String[]{"djugend.evalHistory.v1.corrupt",
                "djugend.evalHistory.archive.v1.corrupt"}) {
            String corruptRaw = data.kv.get(corruptKey, "");
            if (!corruptRaw.isEmpty()) {
                a.body.addView(DJugendUi.body(a,
                        "Eine gespeicherte Auswertung konnte nicht gelesen werden. "
                                + "Die Kopie bleibt erhalten, bis du sie exportierst oder löschst."));
                a.body.addView(a.button("Unlesbare Kopie exportieren · Export corrupt copy", () -> {
                    android.content.Intent send = new android.content.Intent(
                            android.content.Intent.ACTION_SEND);
                    send.setType("application/json");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, corruptRaw);
                    a.startActivity(android.content.Intent.createChooser(send,
                            "Export corrupt eval copy"));
                }));
                a.body.addView(a.button("Unlesbare Kopie löschen · Delete corrupt copy", () ->
                        ActivityStage.confirmSheet(a, "Kopie löschen?",
                                "Die unlesbare Kopie wird endgültig gelöscht.",
                                "Löschen", "Behalten", () -> {
                                    data.kv.remove(corruptKey);
                                    data.kv.remove(corruptKey.replace(".corrupt", ""));
                                    redraw.run();
                                })));
            }
        }
        if (!data.kv.get("djugend.evalHistory.pending.v1", "").isEmpty()) {
            a.body.addView(DJugendUi.body(a,
                    "Eine Auswertung wartet, weil Verlauf und Archiv voll sind. "
                            + "Archiv exportieren/löschen, dann wiederherstellen."));
            a.body.addView(a.button("Wartende Auswertung wiederherstellen · Restore pending eval",
                    () -> {
                        if (!restoreEval()) {
                            a.body.addView(DJugendUi.body(a,
                                    "Noch kein Platz im Verlauf. Erst Archiv leeren."));
                        }
                        redraw.run();
                    }));
        }
        // F-04: eval archive reachable — export, restore or delete, count shown.
        try {
            org.json.JSONArray evalArchive = new org.json.JSONArray(
                    data.kv.get("djugend.evalHistory.archive.v1", "[]"));
            if (evalArchive.length() > 0) {
                a.body.addView(DJugendUi.body(a, "Archivierte Auswertungen: "
                        + evalArchive.length() + " (nichts wurde gelöscht)"));
                a.body.addView(a.button("Archiv exportieren · Export eval archive", () -> {
                    android.content.Intent send = new android.content.Intent(
                            android.content.Intent.ACTION_SEND);
                    send.setType("application/json");
                    send.putExtra(android.content.Intent.EXTRA_TEXT, evalArchive.toString());
                    a.startActivity(android.content.Intent.createChooser(send,
                            "Export eval archive"));
                }));
                a.body.addView(a.button("Neueste archivierte Auswertung wiederherstellen · Restore latest archived eval",
                        () -> {
                            if (!restoreEval()) {
                                a.body.addView(DJugendUi.body(a,
                                        "Verlauf voll (30). Erst Platz schaffen."));
                            }
                            redraw.run();
                        }));
                a.body.addView(a.button("Archiv löschen · Delete eval archive", () ->
                        ActivityStage.confirmSheetDestructive(a, "Archiv löschen?",
                                evalArchive.length() + " archivierte Auswertungen werden "
                                        + "endgültig gelöscht.",
                                "Löschen", "Behalten", () -> {
                                    data.kv.put("djugend.evalHistory.archive.v1", "[]");
                                    redraw.run();
                                })));
            }
        } catch (JSONException ignored) {
            // Corrupt eval archive: stash a copy; guided flow still renders.
            String rawArchive = data.kv.get("djugend.evalHistory.archive.v1", "");
            if (!rawArchive.isEmpty()
                    && data.kv.get("djugend.evalHistory.archive.v1.corrupt", "").isEmpty()) {
                data.kv.put("djugend.evalHistory.archive.v1.corrupt", rawArchive);
            }
            a.body.addView(DJugendUi.body(a,
                    "Archivierte Auswertungen konnten nicht gelesen werden; "
                            + "die Kopie bleibt erhalten."));
        }
        // Guided flow: one concrete next step, never a dead end.
        GuidedFlow.Step step = GuidedFlow.dJugend(!days.isEmpty(),
                days.contains(DJugendRun.dayIndex(now)), false, false,
                !data.kv.get(DJugendRun.KEY_LAST_EVAL, "").isEmpty());
        a.body.addView(DJugendUi.card(a, true, DJugendUi.title(a, step.title),
                DJugendUi.body(a, step.body)));
    }

    /** Progressive disclosure: detail on tap, not a wall under the hero. */
    private View notes(String title, View... views) {
        LinearLayout detail = new LinearLayout(a);
        detail.setOrientation(LinearLayout.VERTICAL);
        for (View v : views) detail.addView(v);
        return PremiumUi.disclosure(a, PremiumUi.DisclosureStyle.PLAIN, title,
                null, detail, false, null, null);
    }

    private View segment(int minutes, int index) {
        View v = new View(a);
        v.setBackground(MockUi.round(index % 2 == 0 ? TrequoWorld.DJUGEND.accent : MockUi.alpha(TrequoWorld.DJUGEND.fg, 0.35f), 3, a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, minutes);
        lp.rightMargin = PremiumUi.dp(a, 3);
        v.setLayoutParams(lp);
        return v;
    }

    private View runningOrderRow(int n, String title, long minutes, String kind) {
        String kindDe = DailySession.KIND_LESSON.equals(kind) || DailySession.KIND_DUE.equals(kind)
                || DailySession.KIND_RETRIEVAL.equals(kind) ? "Lektion"
                : DailySession.KIND_DECISION.equals(kind) ? "Entscheidung" : kind;
        LinearLayout r = DJugendUi.card(a, false,
                TrequoUi.text(a, (n > 0 ? n + ". " : "") + title, PremiumUi.BODY_SP, TrequoTheme.TEXT, true),
                DJugendUi.body(a, kindDe + " \u00B7 " + minutes + " min"));
        r.setFocusable(true);
        r.setMinimumHeight(PremiumUi.dp(a, 48));
        r.setContentDescription((n > 0 ? "Schritt " + n + ": " : "") + title + ", " + kindDe + ", " + minutes + " Minuten");
        return DJugendUi.enter(r, Math.min(Math.max(0, n), 6));
    }

    private void renderRunning(final DJugendRun.Active run, final long now) {
        DJugendSessionEngine.Session s = run.session;
        a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        a.body.addView(DJugendUi.kicker(a, "Einheit läuft"));
        a.body.addView(DJugendUi.card(a, true,
                DJugendUi.title(a, DJugendRun.minutesSince(run.startedMs, now) + " Minuten gelaufen"),
                DJugendUi.body(a, run.done.size() + " von " + s.drills.size() + " Drills erledigt.")));
        // F-20: kit is checkable, state kept for this run.
        for (String item : DJugendSessionEngine.equipment(s)) {
            String key = "djugend.kit." + run.startedMs + "." + item;
            boolean got = "1".equals(data.kv.get(key, ""));
            a.body.addView(CreateStudiosUi.chip(a, (got ? "\u2713 " : "\u2610 ") + item, got,
                    "Material " + item + (got ? ", vorhanden" : ", fehlt noch"), () -> {
                        data.kv.put(key, got ? "" : "1");
                        redraw.run();
                    }));
        }
        // Per-drill timer (co-trainer): clock, pause, +2, next, listen.
        final int cur = DJugendCoTrainer.currentIndex(run);
        if (cur >= 0) {
            DJugendDrillLibrary.Drill cd = s.drills.get(cur);
            TextView clock = DJugendUi.title(a, "Timer: " + DJugendCoTrainer.clockLabel(run, now));
            clock.setContentDescription("Timer " + DJugendCoTrainer.clockLabel(run, now)
                    + ", " + cd.nameDe);
            // R-7: leaving mid-run must not leave keep-screen-on set app-wide.
            clock.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { }
                @Override public void onViewDetachedFromWindow(View v) {
                    a.getWindow().clearFlags(
                            android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
            a.body.addView(DJugendUi.card(a, true, clock,
                    DJugendUi.body(a, "Aktueller Drill: " + cd.nameDe + " (" + cd.estMinutes
                            + " min geplant). Sicherheit und Alter vor Ort prüfen."),
                    DJugendUi.body(a, DJugendCoTrainer.timerGuidance(run, now)),
                    DJugendUi.body(a, DJugendSessionEngine.adaptation(cd, s.playersTonight))));
            // F-08: 1s tick while attached; vibrate once when the drill time
            // (incl. +2 bonus) expires. No refresh tap needed pitch-side.
            final boolean[] buzzed = {DJugendCoTrainer.remainingSec(run, now) <= 0};
            Handler handler = new Handler(Looper.getMainLooper());
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!clock.isAttachedToWindow()) return;
                    long t = System.currentTimeMillis();
                    DJugendRun.Active live = DJugendRun.decode(
                            data.kv.get(DJugendRun.KEY_RUN, ""), data.library());
                    if (live == null) return;
                    clock.setText(a.getString(R.string.lint_a_djugend_timer, DJugendCoTrainer.clockLabel(live, t)));
                    if (!buzzed[0] && !DJugendCoTrainer.isPaused(live)
                            && DJugendCoTrainer.remainingSec(live, t) <= 0) {
                        buzzed[0] = true;
                        try {
                            android.os.Vibrator vib = (android.os.Vibrator)
                                    a.getSystemService(android.content.Context.VIBRATOR_SERVICE);
                            if (vib != null) {
                                vib.vibrate(android.os.VibrationEffect.createWaveform(
                                        new long[]{0, 250, 120, 250}, -1));
                            }
                        } catch (RuntimeException ignored) {
                            // No vibrator / no permission: the clock still shows overtime.
                        }
                        TrequoA11y.announce(clock, "Drillzeit um: " + cd.nameDe);
                    }
                    handler.postDelayed(this, 1000L);
                }
            }, 1000L);
            a.body.addView(a.button(DJugendCoTrainer.isPaused(run)
                    ? "Timer weiter \u00B7 Resume" : "Timer Pause \u00B7 Pause", () -> {
                data.kv.put(DJugendRun.KEY_RUN, DJugendRun.encode(
                        DJugendCoTrainer.togglePause(run, System.currentTimeMillis())));
                redraw.run();
            }, true));
            a.body.addView(a.button("+2 Minuten \u00B7 Add 2 min", () -> {
                data.kv.put(DJugendRun.KEY_RUN, DJugendRun.encode(
                        DJugendCoTrainer.addMinutes(run, 2)));
                redraw.run();
            }));
            a.body.addView(a.button("Timer aktualisieren \u00B7 Refresh clock", redraw));
            a.body.addView(a.button("Drill fertig, nächster \u00B7 Next drill", () -> {
                data.kv.put(DJugendRun.KEY_RUN, DJugendRun.encode(
                        DJugendCoTrainer.advance(run, System.currentTimeMillis())));
                redraw.run();
            }));
            final java.util.List<String> drillScript =
                    AudioLearning.scriptForDrill(cd, s.playersTonight);
            a.body.addView(a.button("Drill anhören \u00B7 Listen to drill", () ->
                    AudioSpeaker.speak(a, drillScript, java.util.Locale.GERMAN, () ->
                            a.body.addView(DJugendUi.body(a,
                                    "Keine Sprachausgabe auf diesem Gerät gefunden.")))));
            a.body.addView(a.button("Audio stoppen \u00B7 Stop audio", AudioSpeaker::stop));
            a.body.addView(a.button("Audio Pause \u00B7 Pause audio", AudioSpeaker::pause));
            a.body.addView(a.button("Audio weiter \u00B7 Resume audio", () ->
                    AudioSpeaker.resume(a, () -> a.body.addView(DJugendUi.body(a,
                            "Keine Sprachausgabe auf diesem Ger\u00E4t gefunden.")))));
        } else {
            GuidedFlow.Step doneStep = GuidedFlow.dJugend(true, true, true, true, false);
            a.body.addView(DJugendUi.card(a, true, DJugendUi.title(a, doneStep.title),
                    DJugendUi.body(a, doneStep.body)));
        }
        int step = 1;
        for (final DJugendDrillLibrary.Drill d : s.drills) {
            boolean done = run.done.contains(d.id);
            a.body.addView(DJugendUi.body(a, step++ + ". " + DJugendSessionEngine.phase(d) + " · "
                    + DJugendSessionEngine.adaptation(d, s.playersTonight)
                    + (d.coachingPoints.isEmpty() ? "" : " · Coaching: " + d.coachingPoints.get(0))));
            a.body.addView(CreateStudiosUi.chip(a, d.nameDe + " · " + d.estMinutes + " min", done,
                    (done ? "Erledigt: " : "Offen: ") + d.nameDe, () -> {
                        // Timer-safe tick/untick: no elapsed/pause/bonus
                        // leaks into the next drill (see toggleDone).
                        data.kv.put(DJugendRun.KEY_RUN, DJugendRun.encode(
                                DJugendCoTrainer.toggleDone(run, d.id,
                                        System.currentTimeMillis())));
                        redraw.run();
                    }));
            if (!done) {
                final int idx = step - 2;
                final boolean gkPresent = !"0".equals(data.kv.get(DJugendRun.KEY_GK, "1"));
                final DJugendDrillLibrary.Drill repl = DJugendCoTrainer.swapCandidate(
                        s, idx, data.library(), gkPresent);
                if (repl != null) {
                    a.body.addView(a.button("Tauschen: " + d.nameDe + " \u2192 " + repl.nameDe
                            + " (" + repl.estMinutes + " min)", () -> {
                        // F-20: swap keeps a one-step undo of the whole run.
                        data.kv.put("djugend.swapUndo.v1", DJugendRun.encode(run));
                        data.kv.put(DJugendRun.KEY_RUN, DJugendRun.encode(
                                DJugendCoTrainer.applySwap(run, idx, repl,
                                        System.currentTimeMillis())));
                        redraw.run();
                    }));
                } else {
                    a.body.addView(DJugendUi.body(a, "Kein ehrlicher Tausch für \u201E"
                            + d.nameDe + "\u201C: kein freigegebener Drill passt zu Phase, "
                            + "Gruppe und Minuten."));
                }
            }
        }
        String swapUndo = data.kv.get("djugend.swapUndo.v1", "");
        DJugendRun.Active undoRun = swapUndo.isEmpty() ? null
                : DJugendRun.decode(swapUndo, data.library());
        if (undoRun != null && undoRun.startedMs == run.startedMs) {
            a.body.addView(a.button("Tausch rückgängig · Undo swap", () -> {
                data.kv.put(DJugendRun.KEY_RUN, swapUndo);
                data.kv.remove("djugend.swapUndo.v1");
                redraw.run();
            }));
        } else if (!swapUndo.isEmpty()) {
            data.kv.remove("djugend.swapUndo.v1"); // stale/corrupt: never resurrect
        }
        a.body.addView(a.button("Einheit beenden und auswerten", () ->
                ActivityStage.confirmSheetDestructive(a, "Einheit beenden?",
                        "Die Einheit wird ausgewertet und der laufende Timer endet.",
                        "Beenden und auswerten", "Weiter trainieren", () -> {
            long end = System.currentTimeMillis();
            int delivered = DJugendRun.minutesSince(run.startedMs, end);
            String date = DailySessionStore.dateString(end);
            DJugendSessionEngine.Evaluation ev = DJugendSessionEngine.evaluate(run.session, run.done, delivered,
                    data.players(), date);
            try {
                JSONObject o = new JSONObject().put("date", date).put("planned", ev.plannedMinutes)
                        .put("delivered", ev.deliveredMinutes)
                        .put("completedAt", end);
                org.json.JSONArray lines = new org.json.JSONArray();
                for (String l : ev.lines) lines.put(l);
                o.put("lines", lines);
                // Stamp inside the creating write: the eval carries
                // its own completion time, bound to the model hash
                // current at finish. Then persist + register exact.
                PrincipleLedger.stampCompletion(data.kv, "training", o);
                data.kv.put(DJugendRun.KEY_LAST_EVAL, o.toString());
                recordEval(o);
                PrincipleLedger.registerStamped(data.kv, "training", date + "@" + end);
            } catch (JSONException ignored) {
                // evaluation not stored; feedback tab shows nothing for this run
            }
            data.kv.remove("djugend.swapUndo.v1");
            StringBuilder rec = new StringBuilder();
            for (DJugendDrillLibrary.Drill d : run.session.drills) {
                if (rec.length() > 0) rec.append(',');
                rec.append(d.id);
            }
            data.kv.put(DJugendRun.KEY_RECENT, rec.toString());
            data.kv.put(DJugendRun.KEY_RUN, "");
            a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            toFeedback.run();
                }), true));
        a.body.addView(a.button("Einheit verwerfen", () ->
                ActivityStage.confirmSheetDestructive(a, "Einheit verwerfen?",
                        "Der laufende Timer und die Haken dieser Einheit gehen verloren.",
                        "Verwerfen", "Behalten", () -> {
                            data.kv.put(DJugendRun.KEY_RUN, "");
                            data.kv.remove("djugend.swapUndo.v1");
                            a.getWindow().clearFlags(
                                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                            redraw.run();
                        })));
    }

    /**
     * Bounded eval history (F-04/F-20): history 30 + archive 170 + one
     * pending slot. Corrupt blobs are stashed and never overwritten;
     * when every store is full the newest eval waits in pending (or in
     * lastEval if pending is occupied) instead of growing unbounded or
     * silently deleting the oldest.
     */
    private void recordEval(JSONObject o) {
        org.json.JSONArray hist = readEvalArray("djugend.evalHistory.v1");
        org.json.JSONArray archive = readEvalArray("djugend.evalHistory.archive.v1");
        if (hist == null || archive == null) {
            if (data.kv.get("djugend.evalHistory.pending.v1", "").isEmpty()) {
                data.kv.put("djugend.evalHistory.pending.v1", o.toString());
            }
            return;
        }
        hist.put(o);
        while (hist.length() > 30 && archive.length() < 170) {
            archive.put(hist.opt(0));
            hist.remove(0);
        }
        if (hist.length() > 30) {
            // Archive full: hold the overflow eval in the pending slot.
            if (data.kv.get("djugend.evalHistory.pending.v1", "").isEmpty()) {
                data.kv.put("djugend.evalHistory.pending.v1",
                        String.valueOf(hist.opt(0)));
            }
            hist.remove(0);
        }
        data.kv.put("djugend.evalHistory.v1", hist.toString());
        data.kv.put("djugend.evalHistory.archive.v1", archive.toString());
    }

    /** Null on corrupt (raw stashed under key + ".corrupt", untouched). */
    private org.json.JSONArray readEvalArray(String key) {
        String raw = data.kv.get(key, "[]");
        try {
            return new org.json.JSONArray(raw);
        } catch (JSONException bad) {
            if (!raw.isEmpty() && data.kv.get(key + ".corrupt", "").isEmpty()) {
                data.kv.put(key + ".corrupt", raw);
            }
            return null;
        }
    }

    /** Restore newest archived/pending eval into history when it has room. */
    private boolean restoreEval() {
        org.json.JSONArray hist = readEvalArray("djugend.evalHistory.v1");
        if (hist == null || hist.length() >= 30) return false;
        String pending = data.kv.get("djugend.evalHistory.pending.v1", "");
        try {
            if (!pending.isEmpty()) {
                hist.put(new JSONObject(pending));
                data.kv.remove("djugend.evalHistory.pending.v1");
            } else {
                org.json.JSONArray archive =
                        readEvalArray("djugend.evalHistory.archive.v1");
                if (archive == null || archive.length() == 0) return false;
                hist.put(archive.opt(archive.length() - 1));
                archive.remove(archive.length() - 1);
                data.kv.put("djugend.evalHistory.archive.v1", archive.toString());
            }
        } catch (JSONException bad) {
            return false;
        }
        data.kv.put("djugend.evalHistory.v1", hist.toString());
        return true;
    }
}
