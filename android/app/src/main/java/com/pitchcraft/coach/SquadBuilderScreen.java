package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Squad builder screen (Lane S2, 12 Dec 2026): the pitch as canvas, role fit visible
 * on every slot, budget always in view, and the three-stage learning loop around it —
 * GUIDED prompts + worked example, OWN blank canvas, FEEDBACK rubric debrief with a
 * Coach K challenge and a portfolio entry. Scaffolding fades with scored evidence
 * ({@link SquadLearning}); feedback never does.
 *
 * <p>Programmatic views, dark violet editorial identity (paper #201438 via the host
 * surface, violet accent #B896FF, pitch green). No photos, AI-generated or otherwise.
 * Honesty on screen: fictional archetypes, modelled simplifications, stated plainly.
 */
final class SquadBuilderScreen {
    static final String XI_KEY = "squadbuild.xi.v1";
    static final String PREDICTION_KEY = "squadbuild.prediction.v1";

    private final Context context;
    private final PitchCraftStore store;
    private final LinearLayout root;
    private final Runnable onBack;

    private final Map<String, String> xi = new LinkedHashMap<>();
    private String predictedStrength = "";
    private String predictedWeakness = "";
    private boolean hintsShown;
    private boolean workedExampleShown;
    private String debriefText = "";

    SquadBuilderScreen(Context context, PitchCraftStore store, LinearLayout root, Runnable onBack) {
        this.context = context;
        this.store = store;
        this.root = root;
        this.onBack = onBack;
        xi.putAll(SquadBuilder.parseXi(store.get(XI_KEY, "")));
        String[] pred = store.get(PREDICTION_KEY, "").split(";", -1);
        if (pred.length == 2) { predictedStrength = pred[0]; predictedWeakness = pred[1]; }
    }

    void render() {
        root.removeAllViews();
        KeyValueStore kv = new StoreKeyValue(store);
        SquadLearning.Evidence evidence = SquadLearning.loadEvidence(kv).get(SquadLearning.BUILD_XI);
        SquadLearning.Stage stage = SquadLearning.stageFor(evidence);
        SquadBuilder.Analysis an = SquadBuilder.analyse(xi);

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.addView(TrequoUi.secondaryButton(top.getContext(), "← Back", onBack));
        root.addView(top);

        root.addView(label("MATCH SIMULATOR · TEAM BUILDING", TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, true));
        root.addView(label("Build your team", TrequoTheme.TEXT_TITLE, TrequoTheme.TEXT, true));
        root.addView(label(SquadBuilder.MODEL_NOTE, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        root.addView(label(SquadLearning.stageLine(SquadLearning.BUILD_XI, evidence),
                TrequoTheme.TEXT_CAPTION, EditorialUi.GOLD, false));

        // Pitch canvas: shape + role fit at a glance. Gold = fits, amber = strain, red = wrong profile.
        PitchView pitch = new PitchView(context, xi);
        pitch.setContentDescription(pitchDescription(an));
        root.addView(pitch, new LinearLayout.LayoutParams(-1, PremiumUi.dp(context, 340)));

        root.addView(label("Wages " + an.wageTotal + "/" + SquadBuilder.WAGE_CAP
                        + " · Fees " + an.feeTotal + "/" + SquadBuilder.FEE_BUDGET
                        + " · Avg fit " + an.avgFit
                        + " · Chemistry " + (an.chemistryTotal >= 0 ? "+" : "") + an.chemistryTotal
                        + " · Width L" + an.widthLeft + "/R" + an.widthRight
                        + " · Rest defence " + an.restDefence,
                TrequoTheme.TEXT_BODY, an.valid() ? TrequoTheme.TEXT : TrequoTheme.WARNING, true));
        if (!an.complete)
            root.addView(label("Tap a slot to cycle players. An incomplete or over-budget XI cannot be scored.",
                    TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));

        // Stage 1 GUIDED: prompts always; FADING: on demand; OWN: none.
        if (stage == SquadLearning.Stage.GUIDED || (stage == SquadLearning.Stage.FADING && hintsShown)) {
            root.addView(label("Assistant coach", TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
            for (String prompt : SquadLearning.guidedPrompts(an))
                root.addView(label("• " + prompt, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
        }
        if (stage == SquadLearning.Stage.FADING && !hintsShown) {
            Button hints = compactButton("Ask the assistant coach", () -> { hintsShown = true; render(); });
            hints.setTag("squadbuild.hints");
            root.addView(hints);
        }
        if (stage == SquadLearning.Stage.GUIDED) {
            Button example = compactButton(workedExampleShown ? "Hide worked example" : "See a worked-example build",
                    () -> { workedExampleShown = !workedExampleShown; render(); });
            example.setTag("squadbuild.workedExample");
            root.addView(example);
            if (workedExampleShown) {
                for (String step : SquadLearning.workedExample())
                    root.addView(label(step, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));
                Button load = compactButton("Load the worked example, then make it yours", () -> {
                    xi.clear();
                    xi.putAll(SquadBuilder.workedExampleXi());
                    save();
                    render();
                });
                load.setTag("squadbuild.loadExample");
                root.addView(load);
            }
        }

        // Slots: tap cycles to the next unused player in the position group.
        root.addView(label("Your XI — tap a slot to change the player", TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        for (SquadBuilder.Slot slot : SquadBuilder.SHAPE_433) root.addView(slotRow(slot, stage));

        Button clear = compactButton("Clear — blank canvas", () -> { xi.clear(); debriefText = ""; save(); render(); });
        clear.setTag("squadbuild.clear");
        root.addView(clear);

        // Prediction: call it before the match answers. Scored later against evidence (S5/match).
        root.addView(label("Your prediction", TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        root.addView(label("Where will your chances come from? Where will you concede them? "
                        + "The debrief reads the match evidence against this call.",
                TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        root.addView(label("Strength zone", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true));
        root.addView(zoneRow(predictedStrength, v -> { predictedStrength = v; save(); render(); }, "squadbuild.strength."));
        root.addView(label("Weakness zone", TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true));
        root.addView(zoneRow(predictedWeakness, v -> { predictedWeakness = v; save(); render(); }, "squadbuild.weakness."));

        // Stage 3 FEEDBACK: rubric + Coach K + portfolio, at every stage.
        Button score = compactButton("Score my build — debrief", () -> {
            SquadBuilder.Prediction pred = predictedStrength.isEmpty() || predictedWeakness.isEmpty()
                    ? null : new SquadBuilder.Prediction(predictedStrength, predictedWeakness);
            SquadLearning.Debrief d = SquadLearning.debrief(xi, pred, null,
                    DailySessionStore.dateString(System.currentTimeMillis()));
            StringBuilder sb = new StringBuilder();
            sb.append("Rubric ").append(Math.round(d.rubricAverage * 10) / 10.0).append("/5\n");
            for (String line : d.rubricLines) sb.append("• ").append(line).append('\n');
            sb.append(d.coachKChallenge).append('\n');
            sb.append("Portfolio: ").append(d.portfolioEntry);
            debriefText = sb.toString();
            if (an.valid()) {
                SquadLearning.recordDecision(kv, SquadLearning.BUILD_XI, d.rubricAverage);
                SquadLearning.appendPortfolio(kv, d.portfolioEntry);
            } else {
                debriefText += "\nNot recorded as evidence: the XI is incomplete or over budget. "
                        + "Fix that first — constraints are part of the decision.";
            }
            render();
        });
        score.setTag("squadbuild.score");
        root.addView(score);
        if (!debriefText.isEmpty())
            root.addView(label(debriefText, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false));

        List<String> portfolio = SquadLearning.portfolio(kv);
        if (!portfolio.isEmpty()) {
            root.addView(label("Decision portfolio", TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
            for (int i = Math.max(0, portfolio.size() - 5); i < portfolio.size(); i++)
                root.addView(label("• " + portfolio.get(i), TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
        }
        root.addView(label(SquadWeek.MODEL_NOTE, TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
    }

    private View slotRow(SquadBuilder.Slot slot, SquadLearning.Stage stage) {
        SquadBuilder.Player pl = SquadBuilder.byId(xi.get(slot.id));
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackground(TrequoUi.fill(context, TrequoTheme.SURFACE_RAISED, 3, TrequoTheme.BORDER, 1));
        row.setPadding(PremiumUi.dp(context, 12), PremiumUi.dp(context, 8), PremiumUi.dp(context, 12), PremiumUi.dp(context, 8));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setTag("squadbuild.slot." + slot.id);
        String title = slot.id + " · " + SquadBuilder.ROLE_LABELS.get(slot.role) + " — "
                + (pl == null ? "empty, tap to pick" : pl.name + " (" + pl.archetype + ", " + pl.age + ")");
        row.addView(label(title, TrequoTheme.TEXT_BODY, TrequoTheme.TEXT, true));
        if (pl != null) {
            int fit = SquadBuilder.fit(pl, slot);
            int colour = fit >= 75 ? EditorialUi.GOLD : fit >= 62 ? TrequoTheme.WARNING : TrequoTheme.ERROR;
            row.addView(label("Fit " + fit + " · wage " + pl.wage + " · fee " + pl.fee
                            + (pl.isYouth() ? " · youth, potential " + pl.potential : ""),
                    TrequoTheme.TEXT_CAPTION, colour, true));
            if (stage != SquadLearning.Stage.OWN)
                row.addView(label(SquadBuilder.fitReason(pl, slot),
                        TrequoTheme.TEXT_CAPTION, TrequoTheme.TEXT_MUTED, false));
            row.setContentDescription(title + ", fit " + fit + ". Tap to change player.");
        } else {
            row.setContentDescription(title);
        }
        row.setOnClickListener(v -> { cycle(slot); save(); render(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, PremiumUi.dp(context, 4), 0, PremiumUi.dp(context, 4));
        row.setLayoutParams(lp);
        return row;
    }

    /** Next unused player in the slot's group, wrapping; empty after the last. */
    private void cycle(SquadBuilder.Slot slot) {
        List<SquadBuilder.Player> options = SquadBuilder.poolForGroup(slot.group);
        String current = xi.get(slot.id);
        int start = -1;
        for (int i = 0; i < options.size(); i++) if (options.get(i).id.equals(current)) start = i;
        for (int step = 1; step <= options.size(); step++) {
            SquadBuilder.Player cand = options.get((start + step) % options.size());
            if (cand.id.equals(current)) { xi.remove(slot.id); return; }
            if (!xi.containsValue(cand.id)) { xi.put(slot.id, cand.id); return; }
        }
        xi.remove(slot.id);
    }

    private LinearLayout zoneRow(String selected, java.util.function.Consumer<String> onPick, String tagPrefix) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (String zone : SquadBuilder.zones()) {
            Button b = compactButton(zone, () -> onPick.accept(zone));
            b.setTag(tagPrefix + zone);
            if (zone.equals(selected)) {
                b.setBackground(TrequoUi.fill(context, EditorialUi.CREAM, 6, 0, 0));
                b.setTextColor(EditorialUi.INK);
            }
            row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return row;
    }

    private String pitchDescription(SquadBuilder.Analysis an) {
        return "Pitch showing your shape. Average role fit " + an.avgFit
                + ", width left " + an.widthLeft + ", width right " + an.widthRight
                + ", rest defence " + an.restDefence + ". Slot list below has every player and fit.";
    }

    private void save() {
        store.put(XI_KEY, SquadBuilder.serializeXi(xi));
        store.put(PREDICTION_KEY, predictedStrength + ";" + predictedWeakness);
    }


    private Button compactButton(String value, Runnable action) {
        Button b = TrequoUi.actionButton(new Button(context), value, false,
                TrequoTheme.TEXT, action);
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2)); // full width, no margins: callers override on addView; setLayoutParams(null) throws NPE
        b.setMinHeight(PremiumUi.dp(context, 48));
        b.setMinimumHeight(PremiumUi.dp(context, 48));
        return b;
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, 8, 0, 4);
        return t;
    }

    /** Pitch canvas: green stripes, lines, slot discs coloured by role fit. */
    private static final class PitchView extends View {
        private final Map<String, String> xi;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PitchView(Context c, Map<String, String> xi) {
            super(c);
            this.xi = new LinkedHashMap<>(xi);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            // Stripes
            for (int i = 0; i < 6; i++) {
                paint.setColor(i % 2 == 0 ? TrequoTheme.PITCH_A : TrequoTheme.PITCH_B);
                canvas.drawRect(0, h * i / 6f, w, h * (i + 1) / 6f, paint);
            }
            // Lines: boundary, halfway, centre circle, boxes (attacking up)
            paint.setColor(TrequoTheme.PITCH_LINE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3f);
            canvas.drawRect(w * 0.04f, h * 0.03f, w * 0.96f, h * 0.97f, paint);
            canvas.drawLine(w * 0.04f, h * 0.5f, w * 0.96f, h * 0.5f, paint);
            canvas.drawCircle(w * 0.5f, h * 0.5f, w * 0.14f, paint);
            canvas.drawRect(w * 0.24f, h * 0.03f, w * 0.76f, h * 0.18f, paint);
            canvas.drawRect(w * 0.24f, h * 0.82f, w * 0.76f, h * 0.97f, paint);
            paint.setStyle(Paint.Style.FILL);
            // Slots
            float r = Math.min(w, h) * 0.055f;
            paint.setTextAlign(Paint.Align.CENTER);
            for (SquadBuilder.Slot slot : SquadBuilder.SHAPE_433) {
                float cx = w * (0.04f + 0.92f * slot.x / 100f);
                float cy = h * (0.97f - 0.94f * slot.y / 100f);
                SquadBuilder.Player pl = SquadBuilder.byId(xi.get(slot.id));
                int colour = TrequoTheme.MARKER_LOCKED;
                String text = slot.id;
                if (pl != null) {
                    int fit = SquadBuilder.fit(pl, slot);
                    colour = fit >= 75 ? EditorialUi.GOLD : fit >= 62 ? TrequoTheme.WARNING : TrequoTheme.ERROR;
                    text = pl.name.substring(0, Math.min(2, pl.name.length()));
                }
                paint.setColor(colour);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setColor(EditorialUi.INK);
                paint.setTextSize(r * 0.95f);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText(text, cx, cy + r * 0.35f, paint);
                paint.setColor(TrequoTheme.TEXT);
                paint.setTextSize(r * 0.8f);
                paint.setTypeface(Typeface.DEFAULT);
                canvas.drawText(slot.id, cx, cy + r * 1.7f, paint);
            }
        }
    }
}
