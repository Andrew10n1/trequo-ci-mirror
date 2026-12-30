package com.pitchcraft.coach;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Set-piece studio, R6 part B complete presentation replacement (12 Dec 2026).
 * Layout from zero: masthead, giant numerals, then the pitch canvas dominates
 * the first viewport — delivery origin, flight arc and target-zone glow move
 * live as the coach picks a routine and types a zone. Prose lives in drawers.
 * Logic, data, callbacks and honesty labels are the queued Lane 8 studio's,
 * unchanged: conversion only from stored StatsBomb events (never a guessed
 * zero), source line on every conversion plate, P3-3 verified stamp beside
 * the graphic it qualifies. The pitch is schematic and says so.
 */
final class SetPieceDesignView {
    private SetPieceDesignView() {
    }

    static LinearLayout create(Context c, KeyValueStore store,
                               List<CanonicalLibrary.Match> library,
                               List<StatsBombStore.Match> storedMatches, Runnable onChanged) {
        return create(c, store, library, storedMatches, onChanged, DatasetColophon.canonical(null));
    }

    static LinearLayout create(Context c, KeyValueStore store,
                               List<CanonicalLibrary.Match> library,
                               List<StatsBombStore.Match> storedMatches, Runnable onChanged,
                               DatasetColophon.Meta canonicalMeta) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        SetPieceStudio studio = new SetPieceStudio(store);
        List<SetPieceStudio.Design> designs = studio.all();

        box.addView(PremiumUi.masthead(c,
                c.getString(R.string.studio_setpiece_title).toUpperCase(Locale.ROOT) + " · DEAD BALL",
                "Design the\ndelivery."));
        box.addView(PremiumUi.statRow(c, new String[][]{
                {String.valueOf(designs.size()), "DESIGNS"},
                {String.valueOf(SetPieceStudio.ROUTINES.length), "ROUTINES"},
                {String.valueOf(library == null ? 0 : library.size()), "REAL SETUPS"}}));

        // The pitch IS the first viewport; routine + zone redraw it live.
        StudioPitchArt.PitchView pitch = new StudioPitchArt.PitchView(c, StudioPitchArt.PitchView.SET_PIECE);
        pitch.setContentDescription(c.getString(R.string.studio_setpiece_title)
                + ". Schematic pitch: delivery arc into the target zone.");
        LinearLayout mount = PremiumUi.pitchMount(c, pitch,
                "SCHEMATIC — YOUR DESIGN, NOT TRACKING DATA");
        box.addView(mount);
        // P3-3 stamp (Lane C) stays beside the graphic; caption prose goes in a drawer.
        box.addView(VerifiedStampView.create(c, canonicalMeta));
        box.addView(StudioPitchArt.drawer(c, "HOW CONVERSION IS JUDGED",
                StudioPitchArt.prose(c, c.getString(R.string.studio_setpiece_caption))));

        final String[] routine = {SetPieceStudio.ROUTINE_CORNER};
        EditText name = field(c, c.getString(R.string.studio_setpiece_name));
        EditText delivery = field(c, c.getString(R.string.studio_setpiece_delivery));
        EditText targetZone = field(c, c.getString(R.string.studio_setpiece_zone));
        targetZone.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            public void onTextChanged(CharSequence s, int a, int b, int d) {
                pitch.setRoutine(routine[0], s.toString());
            }
            public void afterTextChanged(Editable s) { }
        });

        box.addView(PremiumUi.sectionHead(c, "01", "The routine"));
        LinearLayout routines = new LinearLayout(c);
        routines.setOrientation(LinearLayout.HORIZONTAL);
        String[] origins = {"CORNER FLAG", "EDGE OF BOX", "PENALTY SPOT", "TOUCHLINE"};
        List<TextView> tiles = new ArrayList<>();
        for (int i = 0; i < SetPieceStudio.ROUTINES.length; i++) {
            final String chosen = SetPieceStudio.ROUTINES[i];
            TextView tile = TrequoUi.text(c,
                    SetPieceStudio.routineLabel(chosen) + "\n" + origins[i],
                    PremiumUi.LABEL_SP + 2, TrequoTheme.TEXT_SECONDARY, true);
            tile.setGravity(Gravity.CENTER);
            tile.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP + 8));
            tile.setClickable(true);
            TrequoA11y.buttonRole(tile);
            tile.setFocusable(true);
            tile.setContentDescription(SetPieceStudio.routineLabel(chosen));
            tile.setOnClickListener(v -> {
                routine[0] = chosen;
                pitch.setRoutine(chosen, targetZone.getText().toString());
                paintTiles(c, tiles, routine[0]);
            });
            tiles.add(tile);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) tp.leftMargin = PremiumUi.dp(c, 8);
            routines.addView(tile, tp);
        }
        paintTiles(c, tiles, routine[0]);
        box.addView(routines);

        box.addView(labelled(c, "NAME", name));
        box.addView(labelled(c, "DELIVERY", delivery));
        box.addView(labelled(c, "TARGET ZONE — NEAR · FAR · SIX-YARD · EDGE", targetZone));

        ActivityStage.ChoiceField setup = null;
        if (library != null && !library.isEmpty()) {
            List<String> labels = new ArrayList<>();
            for (CanonicalLibrary.Match m : library) labels.add(m.title() + " — " + m.archetype);
            setup = ActivityStage.choiceField(c, c.getString(R.string.studio_setpiece_setup),
                    labels.toArray(new String[0]), 0, null);
            box.addView(labelled(c, c.getString(R.string.studio_setpiece_setup).toUpperCase(Locale.ROOT), setup));
        }
        final ActivityStage.ChoiceField setupSpinner = setup;
        final List<CanonicalLibrary.Match> lib = library;

        TextView save = TrequoUi.primaryButton(c, c.getString(R.string.studio_setpiece_save), () -> {
            SetPieceStudio.Design design = new SetPieceStudio.Design();
            design.name = name.getText().toString();
            design.routine = routine[0];
            design.delivery = delivery.getText().toString();
            design.targetZone = targetZone.getText().toString();
            if (setupSpinner != null && lib != null && !lib.isEmpty()) {
                design.againstMatchId = lib.get(setupSpinner.getSelectedItemPosition()).matchId;
            }
            design.createdAt = System.currentTimeMillis();
            if (studio.save(design) != null && onChanged != null) onChanged.run();
        });
        save.setContentDescription(c.getString(R.string.studio_setpiece_save));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(-1, -2);
        saveLp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        box.addView(save, saveLp);

        box.addView(PremiumUi.sectionHead(c, "02", "Your designs"));
        if (designs.isEmpty()) {
            box.addView(TrequoUi.stateCard(c, "empty", c.getString(R.string.studio_setpiece_empty_title),
                    c.getString(R.string.studio_setpiece_no_design), null, null));
            EditorialUi.settleCards(mount);
            return box;
        }
        EditText reason = field(c, c.getString(R.string.studio_setpiece_decision_reason));
        box.addView(labelled(c, "REASON — FOR THE NEXT DECISION", reason));
        List<View> plates = new ArrayList<>();
        plates.add(mount);
        for (SetPieceStudio.Design design : designs) {
            LinearLayout plate = designPlate(c, studio, design, library, storedMatches, reason, onChanged);
            plates.add(plate);
            box.addView(plate);
        }
        EditorialUi.settleCards(plates.toArray(new View[0]));
        return box;
    }

    private static void paintTiles(Context c, List<TextView> tiles, String selected) {
        for (int i = 0; i < tiles.size(); i++) {
            boolean on = SetPieceStudio.ROUTINES[i].equals(selected);
            tiles.get(i).setBackground(StudioPitchArt.plate(c,
                    on ? PremiumUi.RAISED : PremiumUi.DEEP, PremiumUi.RADIUS_SMALL_DP,
                    on ? PremiumUi.GOLD : PremiumUi.HAIRLINE));
            tiles.get(i).setTextColor(on ? PremiumUi.GOLD : TrequoTheme.TEXT_SECONDARY);
        }
    }

    private static LinearLayout designPlate(Context c, SetPieceStudio studio, SetPieceStudio.Design design,
                                            List<CanonicalLibrary.Match> library,
                                            List<StatsBombStore.Match> storedMatches,
                                            EditText reason, Runnable onChanged) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(StudioPitchArt.plate(c, PremiumUi.DEEP, PremiumUi.RADIUS_DP, PremiumUi.HAIRLINE));
        card.setPadding(PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP),
                PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        card.setLayoutParams(clp);

        card.addView(PremiumUi.kicker(c, SetPieceStudio.routineLabel(design.routine).toUpperCase(Locale.ROOT)
                + (design.targetZone == null || design.targetZone.isEmpty()
                        ? "" : "  ·  " + design.targetZone.toUpperCase(Locale.ROOT))));
        TextView title = TrequoUi.text(c, design.name, PremiumUi.HEADLINE_SP, TrequoTheme.TEXT, true);
        title.setTypeface(EditorialUi.display(c));
        title.setLineSpacing(0, 0.95f);
        card.addView(title);

        StudioPitchArt.PitchView mini = new StudioPitchArt.PitchView(c, StudioPitchArt.PitchView.SET_PIECE);
        mini.setRoutine(design.routine, design.targetZone);
        mini.setContentDescription(design.name + ". " + SetPieceStudio.routineLabel(design.routine)
                + (design.delivery == null || design.delivery.isEmpty() ? "" : ". " + design.delivery));
        LinearLayout miniMount = PremiumUi.pitchMount(c, mini,
                design.delivery == null || design.delivery.isEmpty()
                        ? "SCHEMATIC" : design.delivery.toUpperCase(Locale.ROOT));
        LinearLayout.LayoutParams mmp = new LinearLayout.LayoutParams(-1, -2);
        mmp.topMargin = PremiumUi.dp(c, 12);
        card.addView(miniMount, mmp);

        CanonicalLibrary.Match setup = null;
        if (library != null) {
            for (CanonicalLibrary.Match m : library) if (m.matchId == design.againstMatchId) setup = m;
        }
        if (setup != null) {
            TextView vs = TrequoUi.text(c,
                    c.getString(R.string.studio_setpiece_against, setup.title(), setup.archetype),
                    PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
            vs.setPadding(0, PremiumUi.dp(c, 12), 0, 0);
            card.addView(vs);
        }
        if (design.decision != null && !design.decision.isEmpty()) {
            TextView decision = TrequoUi.text(c,
                    SetPieceStudio.decisionLabel(design.decision).toUpperCase(Locale.ROOT),
                    PremiumUi.NUMERAL_SP, PremiumUi.GOLD, true);
            decision.setTypeface(EditorialUi.display(c));
            decision.setContentDescription(c.getString(R.string.studio_setpiece_current,
                    SetPieceStudio.decisionLabel(design.decision)));
            card.addView(decision);
        }

        // Verified conversion from the stored match — or the honest "no data yet", never a zero.
        StatsBombStore.Match stored = null;
        if (storedMatches != null) {
            for (StatsBombStore.Match m : storedMatches) if (m.id == design.againstMatchId) stored = m;
        }
        if (stored == null || stored.events.isEmpty()) {
            LinearLayout nd = new LinearLayout(c);
            nd.setOrientation(LinearLayout.VERTICAL);
            nd.setPadding(0, PremiumUi.dp(c, 12), 0, 0);
            nd.addView(PremiumUi.evidenceDots(c, 0, 5, "NO STORED EVENTS YET"));
            nd.addView(StudioPitchArt.prose(c, c.getString(R.string.studio_setpiece_no_data)));
            card.addView(nd);
        } else {
            for (String team : new String[]{stored.homeTeam, stored.awayTeam}) {
                List<SetPieceStudio.Conversion> conversions = SetPieceStudio.conversionsFor(stored, team);
                if (conversions.isEmpty()) continue;
                TextView teamTitle = PremiumUi.kicker(c, team.toUpperCase(Locale.ROOT));
                teamTitle.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, 0);
                card.addView(teamTitle);
                for (SetPieceStudio.Conversion conv : conversions) {
                    card.addView(conversionRow(c, conv));
                }
            }
            TextView source = TrequoUi.text(c, SetPieceStudio.sourceLine(stored),
                    PremiumUi.LABEL_SP, TrequoTheme.TEXT_MUTED, true);
            source.setLetterSpacing(PremiumUi.LABEL_TRACKING);
            source.setPadding(0, PremiumUi.dp(c, 12), 0, 0);
            card.addView(source);
        }

        if (!design.log.isEmpty()) {
            LinearLayout log = new LinearLayout(c);
            log.setOrientation(LinearLayout.VERTICAL);
            for (SetPieceStudio.DecisionEntry e : design.log) {
                String line = new SimpleDateFormat("d MMM yyyy", Locale.UK).format(new Date(e.at))
                        + " — " + SetPieceStudio.decisionLabel(e.decision)
                        + (e.reason == null || e.reason.isEmpty() ? "" : ": " + e.reason);
                log.addView(StudioPitchArt.prose(c, line));
            }
            card.addView(StudioPitchArt.drawer(c,
                    c.getString(R.string.studio_setpiece_log_title) + " · " + design.log.size(), log));
        }

        LinearLayout actions = new LinearLayout(c);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, 0);
        String[] decisions = {SetPieceStudio.DECISION_KEEP, SetPieceStudio.DECISION_CHANGE, SetPieceStudio.DECISION_DROP};
        for (int i = 0; i < decisions.length; i++) {
            final String decision = decisions[i];
            TextView button = TrequoUi.secondaryButton(c, SetPieceStudio.decisionLabel(decision), () -> {
                studio.decide(design.id, decision, reason.getText().toString(), System.currentTimeMillis());
                if (onChanged != null) onChanged.run();
            });
            if (decision.equals(design.decision)) button.setTextColor(PremiumUi.GOLD);
            button.setContentDescription(SetPieceStudio.decisionLabel(decision) + ": " + design.name);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) bp.leftMargin = PremiumUi.dp(c, 8);
            actions.addView(button, bp);
        }
        card.addView(actions);
        card.setContentDescription(design.name + ". " + SetPieceStudio.routineLabel(design.routine));
        return card;
    }

    /** Conversion as numerals + shot-share bar; the sentence reading sits in a drawer. */
    private static LinearLayout conversionRow(Context c, SetPieceStudio.Conversion conv) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(PremiumUi.statRow(c, new String[][]{
                {conv.goals + "/" + conv.shots, "GOALS / SHOTS"},
                {String.format(Locale.ROOT, "%.2f", conv.xg), "XG"},
                {String.valueOf(conv.events), "EVENTS · N"}}));
        float share = conv.shots <= 0 ? 0f : (float) conv.goals / conv.shots;
        row.addView(PremiumUi.momentumBar(c, share,
                (conv.pattern == null ? "" : conv.pattern.toUpperCase(Locale.ROOT) + "  ·  ")
                        + conv.rate().toUpperCase(Locale.ROOT)
                        + (conv.shots < 5 ? "  ·  SMALL SAMPLE" : "")));
        row.addView(StudioPitchArt.drawer(c, "READING", StudioPitchArt.prose(c, conv.reading())));
        row.setContentDescription(conv.reading() + " " + conv.rate());
        return row;
    }

    private static LinearLayout labelled(Context c, String label, View field) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView lab = PremiumUi.kicker(c, label);
        lab.setPadding(0, PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP), 0, PremiumUi.dp(c, 6));
        box.addView(lab);
        box.addView(field);
        return box;
    }

    private static EditText field(Context c, String hint) {
        EditText edit = new EditText(c);
        edit.setHint(hint);
        edit.setHintTextColor(TrequoTheme.TEXT_MUTED);
        edit.setTextColor(TrequoTheme.TEXT);
        edit.setTextSize(PremiumUi.BODY_SP + 1);
        edit.setMinHeight(PremiumUi.dp(c, PremiumUi.TOUCH_DP));
        edit.setBackground(TrequoUi.fieldBackground(c, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        int p = PremiumUi.dp(c, PremiumUi.BLOCK_GAP_DP);
        edit.setPadding(p, p, p, p);
        return edit;
    }
}
