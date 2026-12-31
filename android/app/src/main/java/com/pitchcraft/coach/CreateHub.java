package com.pitchcraft.coach;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.pitchcraft.coach.upgrade.PeriodisationWeekBuilder;
import com.pitchcraft.coach.upgrade.SetPieceRoutines;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;

/**
 * Create hub, extracted unchanged in behaviour from MainActivity (Trequo lane B, Instinct, 2026-11-26).
 * Implemented, not verified: nothing was compiled or run. State fields and shared UI helpers stay on MainActivity (reached via {@code a}).
 */
final class CreateHub {
    private final MainActivity a;

    // Session feature state (Lane C): which chapter is open on the page, whether
    // its edit form / the add-chapter form is showing. Survives re-renders of
    // this page; resets if the activity is recreated (rotation) — acceptable,
    // the selection is a reading position, not saved data.
    private int selectedBlock = -1;
    private boolean editBlockOpen;
    private boolean addChapterOpen;
    private boolean entrancePlayed; // chapters animate in once, never on every re-render
    private final Set<String> openDrawers = new HashSet<>(); // R6 prose drawers; reading position only

    CreateHub(MainActivity activity) {
        this.a = activity;
    }


    GameLabScreen.Host gameLabHost() {
        return new GameLabScreen.Host() {
            @Override public void askCoach(String question, java.util.function.Consumer<String> onReply, java.util.function.Consumer<String> onError) {
                a.profile.callCoach(question, "game-model", onReply::accept,
                        error -> onError.accept(a.getString(R.string.create_hub_coachk_unavailable, error.getMessage())));
            }
            @Override public String lessonTitle(String id) {
                JSONObject lesson = a.learn.findLesson(id, null);
                return lesson == null ? null : lesson.optString("name");
            }
            @Override public boolean lessonUnlocked(String id) {
                int[] index = new int[1];
                if (a.learn.findLesson(id, index) == null) return false;
                // K7: an empty previous id means no previous lesson (first lesson, or a
                // malformed previous element) — the lesson is unlocked, as in the
                // sibling lessonUnlocked sites (LearnHub addTrackLessonRow, J8).
                String prev = a.learn.previousLessonId(id);
                return index[0] == 0 || prev.isEmpty() || a.store.getInt("mastery." + prev, 0) >= 2;
            }
            @Override public void openLesson(String id) { a.learn.openLesson(id); }
            @Override public void showTracks() { a.showPage("learn"); }
            @Override public void openDecisionTrainer() { a.showPage("decision"); }
            // Route audit (b) slice 10: a late Game Model reply may only
            // repaint while the coach is still on that route.
            @Override public boolean stillCurrent() {
                return SubmitGuard.stillOnRoute("gamelab", a.page, a.isFinishing(), a.isDestroyed());
            }
        };
    }

    void renderCreate() {
        int scenarios = GameModelStore.open(a.store).snapshots().length();
        JSONArray planBlocks = a.store.getArray("session.blocks");
        int blocks = planBlocks.length();
        int total = sessionDuration(planBlocks);

        // Bento of tools (mockup, 16 Dec 2026): one tap to the board, the session, a clip, a new drill,
        // Coach K, D-Jugend and the Game Model studio.
        a.body.setClipToPadding(false);
        a.body.addView(new CreateBentoView(a, a::showPage).build(scenarios, blocks, total,
                CustomDrillStore.load(new StoreKeyValue(a.store)).size()));

        // One plan plaque, always standing (iteration 10): the
        // hub listed the same plan twice (route rows without
        // names, then lead rows with names) -- bento residue
        // filling the lower room with a duplicate. The lead
        // plaque is the one index: every block named, numbered,
        // minutes + start + proportion track; with no plan its
        // empty state + next step stands instead of a void.
        // The route index lives on the session page, where
        // chapters are actually opened.
        // Plan plaque is data, not a door (iteration 13): it
        // tapped through to the session the gold primary and
        // plaque index already opened. One door per
        // destination; this plaque stands as the framed plan
        // summary, one TalkBack stop, no click.
        // Room 02 of three (iteration 14): plan plaque and the
        // problem door stand in one room under one unnumbered
        // serif head. The old hub counted 06/07/08/09 in gold
        // numerals -- gold spent four times on section numbers
        // alone, and the session page counted a different,
        // incoherent sequence. Gold is spent once, on the
        // primary arrow; room order is carried by the
        // itinerary head above the tools, in words, EN+DE.
        LinearLayout roomPlan = CreateStudiosUi.roomHead(a,
                "02 \u00b7 " + a.getString(R.string.create_room_plan_problem));
        roomPlan.setTag("create-room-plan");
        a.body.addView(roomPlan);
        a.body.addView(new CreateHubArt.Focal(a, planBlocks, null), tileParams(0, 16, 0, 16));
        // The same one door as Heute (audit 14 Dec 2026): problem first,
        // brief prefilled from last use. Session Builder stays in session
        // context; this is its door, not a second builder.
        LinearLayout door = CreateStudiosUi.plate(a, false); // gold once: hero primary above
        door.setTag("create-problem-door");
        // Iteration 19: the problem door hangs its work --
        // blocked lane, one open lane -- beside its wall
        // label, the catalogue grammar of rooms 01/03.
        LinearLayout doorHead = CreateStudiosUi.row(a);
        doorHead.setGravity(Gravity.CENTER_VERTICAL);
        doorHead.addView(catalogue("create-catalogue-problem",
                "problem"));
        LinearLayout doorCopy = a.column(a);
        TextView doorTitle = a.text(a.getString(R.string.deep_home_plan_from_problem), PremiumUi.TITLE_SP,
                MainActivity.NAVY, true);
        doorTitle.setTypeface(EditorialUi.display(a));
        doorTitle.setSingleLine(false);
        doorTitle.setEllipsize(null);
        doorTitle.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        doorTitle.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        doorCopy.addView(doorTitle);
        String brief = SignatureLoop.briefLine(
                SignatureChips.rememberedBand(a),
                SignatureChips.rememberedSquad(a),
                SignatureChips.rememberedMinutes(a));
        TextView doorReady = CreateStudiosUi.caption(a,
                a.getString(R.string.create_hub_door_ready, brief));
        doorReady.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        doorCopy.addView(doorReady);
        doorHead.addView(doorCopy,
                new LinearLayout.LayoutParams(0, -2, 1));
        door.addView(doorHead);
        // Lane D de-text: the door is headline, one brief line, one pill.
        // The distinction paragraph folds behind one quiet 48dp row instead
        // of sitting as a text block between the brief and the action.
        final TextView doorDistinction = a.text(a.getString(R.string.session_door_distinction),
                PremiumUi.BODY_SP, TrequoTheme.TEXT_SECONDARY, false);
        doorDistinction.setTag("create-problem-door-distinction");
        doorDistinction.setVisibility(View.GONE);
        // Exhibit disclosure grammar (iteration 24): serif
        // words wrapping whole + state glyph, one stop --
        // no second painting, this plaque already hangs the
        // problem work above. Words, cd and tag unchanged.
        final LinearLayout doorWhy = CreateStudiosUi.row(a);
        doorWhy.setTag("create-problem-door-why");
        doorWhy.setGravity(Gravity.CENTER_VERTICAL);
        doorWhy.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        final TextView doorWhyLabel = wholeWords(a.text(
                a.getString(R.string.lint_a_create_why_door_closed),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true));
        doorWhyLabel.setTypeface(EditorialUi.display(a));
        doorWhy.addView(doorWhyLabel,
                new LinearLayout.LayoutParams(0, -2, 1));
        final TextView doorWhyGlyph = a.text("+", PremiumUi.TITLE_SP,
                TrequoTheme.TEXT_MUTED, false);
        doorWhy.addView(doorWhyGlyph);
        doorWhy.setClickable(true);
        TrequoA11y.expandableRole(doorWhy,
                () -> doorDistinction.getVisibility() == View.VISIBLE);
        doorWhy.setFocusable(true);
        doorWhy.setContentDescription(a.getString(R.string.cd_show_why_this_door));
        doorWhy.setMinimumHeight(PremiumUi.dp(a, 56));
        TrequoTheme.pressFeedback(doorWhy);
        for (int i = 0; i < doorWhy.getChildCount(); i++) {
            doorWhy.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        doorWhy.setOnClickListener(v -> {
            boolean show = doorDistinction.getVisibility() != View.VISIBLE;
            doorDistinction.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) settleDetail(doorDistinction);
            doorWhyLabel.setText(show ? R.string.lint_a_create_why_door_open : R.string.lint_a_create_why_door_closed);
            doorWhyGlyph.setText(show ? "\u2212" : "+");
            doorWhy.setContentDescription(show ? a.getString(R.string.cd_hide_why_this_door) : a.getString(R.string.cd_show_why_this_door));
        });
        door.addView(doorWhy);
        door.addView(doorDistinction);
        android.widget.Button doorGo = a.button(a.getString(R.string.deep_home_plan_from_problem),
                () -> SessionBuilderEntry.open(a, "session"), true);
        doorGo.setTag("create-problem-door-primary");
        // Exhibit grammar: hairline plaque action, no slab button.
        ExhibitRoom.exhibitCta(doorGo, TrequoWorld.CREATE.fg,
                TrequoWorld.CREATE.hairline(), false);
        doorGo.setBackgroundTintList(null);
        doorGo.setMinHeight(PremiumUi.dp(a, 56));
        doorGo.setContentDescription(a.getString(R.string.session_door_cd, brief));
        door.addView(doorGo);
        a.body.addView(door);

        // Session Designer no longer lives here: it is a secondary entry at the
        // foot of the session screen (SessionBuilderEntry.HOME = SESSION, owner
        // decision 3 Dec 2026 — not inside Coach). One door to the Builder.
        // No duplicate board tile: the exhibit hero above is the
        // framed board artwork and its tap target. A second photo
        // tile of the same board was template repetition, not a room.

        // Room 03 of three: reference, teaching week and the
        // set-piece shelf under one room head; week and shelf
        // keep their own unnumbered subheads inside it.
        LinearLayout roomReference = CreateStudiosUi.roomHead(a,
                "03 \u00b7 " + a.getString(R.string.create_room_reference_week));
        roomReference.setTag("create-room-reference-week");
        a.body.addView(roomReference);
        a.body.addView(referencePlate("1", "library", a.getString(R.string.deep_create_drill_library), a.getResources().getQuantityString(R.plurals.deep_create_drill_library_sub, DrillLibraryData.all().size(), DrillLibraryData.all().size()),
                () -> TrequoTheme.startScreen(a, new android.content.Intent(a, DrillLibraryActivity.class))));
        a.body.addView(referencePlate("2", "notebook", a.getString(R.string.deep_create_notebook), a.getString(R.string.deep_create_notebook_sub),
                () -> a.showPage("notebook")));
        // No second D-Jugend / drill-creator rows: plaque index
        // 03/05 above are their one door each (duplicate rows were
        // the below-fold index repeating itself).
        a.body.addView(referencePlate("3", "constraint", a.getString(R.string.deep_create_constraint), a.getString(R.string.deep_create_constraint_sub),
                () -> a.showPage("constraint")));

        // The Plan surface carries the teaching week and its set-piece shelf: the planning
        // content the upgrade lane adds belongs on the page the nav calls Plan.
        a.body.addView(exhibitWeek());
    }

    /** One TalkBack stop per plaque: children repeat the words
     *  the plaque's own description already speaks. */
    private static void hideChildren(LinearLayout plaque) {
        for (int i = 0; i < plaque.getChildCount(); i++) {
            plaque.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
    }

    /** One catalogue painting at the family size (iteration
     *  19): problem door, week load/days, routines and the
     *  closing plaque join rooms 01/03 -- no text-only plaque
     *  left in the hub. Decorative, never a target; the plaque
     *  beside it keeps its one spoken stop. */
    private CreateBentoView.CataloguePainting catalogue(
            String tag, String kind) {
        return catalogue(tag, kind, null);
    }

    private CreateBentoView.CataloguePainting catalogue(
            String tag, String kind, float[] values) {
        CreateBentoView.CataloguePainting painting =
                new CreateBentoView.CataloguePainting(a, kind, values);
        painting.setTag(tag);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, CreateBentoView.CATALOGUE_W_DP),
                PremiumUi.dp(a, CreateBentoView.CATALOGUE_H_DP));
        lp.setMarginEnd(PremiumUi.dp(a, 16));
        painting.setLayoutParams(lp);
        return painting;
    }

    /** Closing-room plaque head (iteration 21): painting
     *  beside a weighted wall-label column -- cycle problem,
     *  critique, scenarios and related-drill empty states
     *  were the last text-only plaques in Create. Words wrap
     *  whole beside the work at 320/XL/320-DE; the plaque
     *  keeps its one spoken stop, painting decorative. */
    private LinearLayout galleryHead(String tag, String kind,
                                     LinearLayout copy) {
        LinearLayout head = CreateStudiosUi.row(a);
        head.setGravity(Gravity.TOP);
        head.addView(catalogue(tag, kind));
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        return head;
    }

    /** Serif head words never break mid-word (DE rule). */
    private static TextView wholeWords(TextView t) {
        t.setSingleLine(false);
        t.setEllipsize(null);
        t.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    /** Pure: folded detail settles open in 180ms (iteration
     *  19, search17 room grammar); closing and reduced
     *  motion rest at once, never a dim captured frame. */
    static long gallerySettleMs(boolean opening,
                                boolean reducedMotion) {
        return opening && !reducedMotion ? 180L : 0L;
    }

    /** Settle one newly opened detail plaque, forced to rest
     *  by a posted fallback so a cancelled animator can never
     *  leave it dim or offset. */
    private void settleDetail(View detail) {
        long ms = gallerySettleMs(true, TrequoTheme.reduceMotion(a));
        detail.animate().cancel();
        if (ms == 0L) {
            detail.setAlpha(1f);
            detail.setTranslationY(0f);
            return;
        }
        detail.setAlpha(0.55f);
        detail.setTranslationY(PremiumUi.dp(a, 8));
        detail.animate().alpha(1f).translationY(0f)
                .setDuration(ms).start();
        detail.postDelayed(() -> {
            detail.animate().cancel();
            detail.setAlpha(1f);
            detail.setTranslationY(0f);
        }, ms + 40L);
    }

    /** Day painting kind from the builder's own focus. */
    private static String weekKind(
            PeriodisationWeekBuilder.Focus focus) {
        switch (focus) {
            case STRENGTH_DUEL: return "strength";
            case ENDURANCE_GAME: return "endurance";
            case SPEED_TACTICAL: return "speed";
            case ACTIVATION: return "activation";
            case MATCH: return "matchday";
            default: return "recovery";
        }
    }

    /**
     * Teaching week + set-piece shelf as exhibit plaques
     * (whole-family redesign 2026-12-30). Replaces the shared
     * UpgradePanels data-tile/stat-row/caption stack at the foot
     * of Create: same builder data, same honesty labels
     * (UNREVIEWED model, authored routines, never medical
     * advice), one hairline grammar. Create-owned so Analyse /
     * Profile / Coach K panels stay disjoint.
     */
    private View exhibitWeek() {
        LinearLayout p = a.column(a);
        double previous = 240;
        try {
            previous = Double.parseDouble(
                    a.store.get("upgrade.plan.previous", "240"));
        } catch (Exception ignored) {
            previous = 240;
        }
        PeriodisationWeekBuilder.WeekPlan w =
                PeriodisationWeekBuilder.build((int) previous, 20, false);
        p.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_teaching_week)));
        LinearLayout load = CreateStudiosUi.plate(a, false);
        load.setTag("create-week-load");
        TextView loadLine = a.text(a.getResources().getQuantityString(
                        R.plurals.create_hub_load_line, w.totalLoad(), w.totalLoad(),
                        String.format(Locale.US, "%+.0f%%", w.changePercent()),
                        String.format(Locale.US, "%.2f", w.monotony())),
                PremiumUi.TITLE_SP, MainActivity.NAVY, true);
        loadLine.setTypeface(EditorialUi.display(a));
        loadLine.setSingleLine(false);
        loadLine.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        // Iteration 19: the load plaque hangs the week's own
        // load bars (builder day loads, peak-normalised)
        // beside its statement -- data as a framed work,
        // never a decorative curve or a cockpit chart.
        int[] dayLoads = new int[w.days().size()];
        for (int di = 0; di < dayLoads.length; di++) {
            dayLoads[di] = w.days().get(di).loadUnits();
        }
        LinearLayout loadHead = CreateStudiosUi.row(a);
        loadHead.setGravity(Gravity.CENTER_VERTICAL);
        loadHead.addView(catalogue("create-catalogue-weekload",
                "weekload",
                CreateBentoView.normalizeLoadBars(dayLoads)));
        loadHead.addView(loadLine,
                new LinearLayout.LayoutParams(0, -2, 1));
        load.addView(loadHead);
        // Iteration 16: load, model honesty and trade-off are
        // one plaque, not three stacked plates/captions -- the
        // week head reads as one framed statement, then the
        // day index follows. Tags kept for render pins.
        LinearLayout model = a.column(a);
        model.setTag("create-week-model");
        model.addView(CreateStudiosUi.label(a, a.getString(R.string.create_hub_model),
                TrequoTheme.TEXT_MUTED));
        TextView status = a.text(a.getString(R.string.create_week_evidence),
                PremiumUi.TITLE_SP, MainActivity.NAVY, true);
        status.setTypeface(EditorialUi.display(a));
        status.setSingleLine(false);
        model.addView(status);
        model.addView(CreateStudiosUi.caption(a,
                a.getString(R.string.create_week_model_label)));
        load.addView(model);
        load.addView(CreateStudiosUi.caption(a,
                a.getString(R.string.create_hub_teaching_tradeoff)));
        load.setContentDescription(loadLine.getText() + ". "
                + a.getString(R.string.create_hub_model) + ". "
                + a.getString(R.string.create_week_evidence) + ". "
                + a.getString(R.string.create_week_model_label) + " "
                + a.getString(R.string.create_hub_teaching_tradeoff));
        hideChildren(load);
        load.setFocusable(true);
        p.addView(load);
        // De-text (iteration 15, unit-512 R4: 561 visible words):
        // the week stands as an index -- code + focus per day --
        // and load/cue/commit fold behind one disclosure row.
        // Nothing is deleted: detail stays in the tree (GONE),
        // in each plaque's spoken description, and one tap away.
        List<View> weekDetail = new ArrayList<>();
        int dayIndex = 0;
        for (PeriodisationWeekBuilder.DayPlan d : w.days()) {
            String code = d.day().name().replace("MD_MINUS_", "MD-")
                    .replace("MD_PLUS_", "MD+")
                    .replace("MATCH", a.getString(R.string.create_hub_match_day));
            // Complete plaque (iteration 10): focus, cue, commit
            // question and intensity cap were computed by the
            // builder and thrown away, leaving code + English
            // enum + "12u" over empty room. Every field now
            // stands on the plaque, EN+DE, load in words.
            p.addView(plaqueLine(dayIndex, code, weekKind(d.focus()),
                    weekFocus(d.focus()),
                    a.getResources().getQuantityString(R.plurals.create_week_load_units,
                            d.loadUnits(), d.loadUnits(), d.intensityCapPercent()),
                    a.getString(WEEK_CUE[dayIndex]),
                    a.getString(WEEK_COMMIT[dayIndex]), weekDetail));
            dayIndex++;
        }
        // Disclosure stands after the index it expands
        // (iteration 16): index first, detail toggle as its
        // foot -- never an orphan toggle above the days.
        p.addView(disclosureRow(R.string.create_week_detail_show,
                R.string.create_week_detail_hide, weekDetail,
                "create-week-detail-toggle"));
        for (String warning : w.warnings()) {
            p.addView(CreateStudiosUi.caption(a, weekWarning(warning)));
        }

        p.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_set_piece_shelf)));
        // Same de-text grammar: routine names stand as the
        // index; line/cue/trigger/counter/basis fold behind
        // one disclosure row, spoken whole on each plaque.
        List<View> routineDetail = new ArrayList<>();
        int i = 0;
        for (SetPieceRoutines.Routine r : SetPieceRoutines.library()) {
            LinearLayout routine = CreateStudiosUi.plate(a, false);
            routine.setTag("create-routine-" + (++i));
            // Iteration 19: each routine hangs its set-piece
            // work -- near-post arc, edge second ball, hybrid
            // -- beside its wall label, numeral kept in copy.
            LinearLayout head = CreateStudiosUi.row(a);
            head.setGravity(Gravity.CENTER_VERTICAL);
            String routineKind = r.id()
                    == SetPieceRoutines.RoutineId.NEAR_POST_FLICK
                    ? "nearpost" : r.id()
                    == SetPieceRoutines.RoutineId.EDGE_SECOND_BALL
                    ? "edgeball" : "hybrid";
            head.addView(catalogue(
                    "create-catalogue-routine-" + routineKind,
                    routineKind));
            LinearLayout routineCopy = a.column(a);
            routineCopy.addView(CreateStudiosUi.label(a,
                    CreateStudiosUi.numeral(i - 1),
                    TrequoTheme.TEXT_MUTED));
            TextView name = a.text(routineText(r, 0), PremiumUi.TITLE_SP,
                    MainActivity.NAVY, true);
            name.setTypeface(EditorialUi.display(a));
            name.setSingleLine(false);
            name.setEllipsize(null);
            name.setHyphenationFrequency(
                    android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            routineCopy.addView(name);
            head.addView(routineCopy,
                    new LinearLayout.LayoutParams(0, -2, 1));
            routine.addView(head);
            // Detail folds (iteration 15): cue/trigger/counter/
            // basis stand whole one tap away and in the spoken
            // description -- visible all at once they made the
            // shelf a text wall (561 visible words, unit-512).
            LinearLayout detail = a.column(a);
            detail.setTag("create-routine-detail");
            detail.addView(CreateStudiosUi.caption(a, routineText(r, 1)));
            detail.addView(CreateStudiosUi.caption(a, routineText(r, 2)));
            detail.addView(CreateStudiosUi.caption(a,
                    a.getString(R.string.create_routine_trigger, routineText(r, 3))));
            detail.addView(CreateStudiosUi.caption(a,
                    a.getString(R.string.create_routine_counter, routineText(r, 4))));
            detail.addView(CreateStudiosUi.label(a,
                    a.getString(R.string.create_routine_basis),
                    TrequoTheme.TEXT_MUTED));
            detail.setVisibility(View.GONE);
            routineDetail.add(detail);
            routine.addView(detail);
            routine.setContentDescription(a.getString(R.string.create_hub_routine_cd,
                    routineText(r, 0), routineText(r, 1), routineText(r, 2))
                    + " " + a.getString(R.string.create_routine_trigger, routineText(r, 3))
                    + " " + a.getString(R.string.create_routine_counter, routineText(r, 4))
                    + " " + a.getString(R.string.create_routine_basis));
            hideChildren(routine);
            routine.setFocusable(true);
            p.addView(routine);
        }
        p.addView(disclosureRow(R.string.create_routine_detail_show,
                R.string.create_routine_detail_hide, routineDetail,
                "create-routine-detail-toggle"));
        p.addView(CreateStudiosUi.caption(a,
                a.getString(R.string.create_hub_routines_honesty)));
        // Closing plaque (iteration 13): the next step stands
        // in words at the foot of the room, but it is not a
        // fourth session door -- the gold primary at the head
        // of the room is the one door back. Focusable summary,
        // no click, gold spent once on that primary.
        LinearLayout closing = CreateStudiosUi.plate(a, false);
        closing.setTag("create-closing-plaque");
        // Iteration 19: the closing plaque hangs the loop
        // back to the session beside its words -- the last
        // text-only plaque in the room joins the gallery.
        LinearLayout closingHead = CreateStudiosUi.row(a);
        closingHead.setGravity(Gravity.CENTER_VERTICAL);
        closingHead.addView(catalogue("create-catalogue-closing",
                "closing"));
        LinearLayout closingCopy = a.column(a);
        TextView closingTitle = a.text(
                a.getString(R.string.create_closing_title),
                PremiumUi.TITLE_SP, MainActivity.NAVY, true);
        closingTitle.setTypeface(EditorialUi.display(a));
        closingTitle.setSingleLine(false);
        closingTitle.setEllipsize(null);
        closingTitle.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        closingCopy.addView(closingTitle);
        closingCopy.addView(CreateStudiosUi.caption(a,
                a.getString(R.string.create_closing_caption)));
        closingHead.addView(closingCopy,
                new LinearLayout.LayoutParams(0, -2, 1));
        closing.addView(closingHead);
        closing.setContentDescription(
                a.getString(R.string.create_closing_title) + ". "
                        + a.getString(R.string.create_closing_caption));
        hideChildren(closing);
        closing.setFocusable(true);
        p.addView(closing);
        return p;
    }

    /** One hairline day plaque: code, serif focus and load
     *  stacked whole (iteration 9) -- the sideways code/focus/
     *  load row squeezed the focus at 320dp/XL and shrank the
     *  code column exactly where text was largest. */
    private static final int[] WEEK_CUE = {
            R.string.create_week_cue_0, R.string.create_week_cue_1,
            R.string.create_week_cue_2, R.string.create_week_cue_3,
            R.string.create_week_cue_4, R.string.create_week_cue_5};
    private static final int[] WEEK_COMMIT = {
            R.string.create_week_commit_0, R.string.create_week_commit_1,
            R.string.create_week_commit_2, R.string.create_week_commit_3,
            R.string.create_week_commit_4, R.string.create_week_commit_5};

    private String weekFocus(PeriodisationWeekBuilder.Focus focus) {
        switch (focus) {
            case STRENGTH_DUEL: return a.getString(R.string.create_week_focus_strength);
            case ENDURANCE_GAME: return a.getString(R.string.create_week_focus_endurance);
            case SPEED_TACTICAL: return a.getString(R.string.create_week_focus_speed);
            case ACTIVATION: return a.getString(R.string.create_week_focus_activation);
            case MATCH: return a.getString(R.string.create_week_focus_match);
            case RECOVERY_REVIEW: return a.getString(R.string.create_week_focus_recovery_review);
            default: return a.getString(R.string.create_week_focus_recovery);
        }
    }

    private String weekWarning(String warning) {
        if (warning.startsWith("Rise capped"))
            return a.getString(R.string.create_week_warning_rise);
        if (warning.startsWith("High monotony"))
            return a.getString(R.string.create_week_warning_monotony);
        if (warning.startsWith("MD-1 load"))
            return a.getString(R.string.create_week_warning_taper);
        if (warning.startsWith("Deload"))
            return a.getString(R.string.create_week_warning_deload);
        return warning;
    }

    /** Routine copy EN+DE by id: 0 name, 1 one-line, 2 cue,
     *  3 trigger, 4 counter. Authored EN in the builder class
     *  stays the fallback for an unknown id. */
    private String routineText(SetPieceRoutines.Routine r, int part) {
        int[][] ids = {
                {R.string.create_routine_near_name, R.string.create_routine_near_line,
                        R.string.create_routine_near_cue, R.string.create_routine_near_trigger,
                        R.string.create_routine_near_counter},
                {R.string.create_routine_edge_name, R.string.create_routine_edge_line,
                        R.string.create_routine_edge_cue, R.string.create_routine_edge_trigger,
                        R.string.create_routine_edge_counter},
                {R.string.create_routine_hybrid_name, R.string.create_routine_hybrid_line,
                        R.string.create_routine_hybrid_cue, R.string.create_routine_hybrid_trigger,
                        R.string.create_routine_hybrid_counter}};
        int at = r.id() == SetPieceRoutines.RoutineId.NEAR_POST_FLICK ? 0
                : r.id() == SetPieceRoutines.RoutineId.EDGE_SECOND_BALL ? 1 : 2;
        return a.getString(ids[at][part]);
    }

    /** Exhibit disclosure row (iteration 24): the week and
     *  routine disclosures were bare 48dp text rows -- the
     *  last text-only control in the hub. Each now hangs
     *  the work its label names (week load bars, routine
     *  near-post), serif words wrapping whole beside it,
     *  state glyph at the right edge, work full ink while
     *  open. Expandable role, show/hide words, tags and
     *  every folded detail container toggling together are
     *  unchanged; one TalkBack stop. */
    private View disclosureRow(int showId, int hideId,
                               List<View> details, String tag) {
        LinearLayout row = CreateStudiosUi.row(a);
        row.setTag(tag);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        row.setMinimumHeight(PremiumUi.dp(a, 56));
        boolean openNow = !details.isEmpty()
                && details.get(0).getVisibility() == View.VISIBLE;
        final CreateBentoView.CataloguePainting work =
                CreateStudiosUi.controlWork(a, tag + "-work",
                        CreateBentoView.controlKind(
                                a.getString(showId)), openNow);
        row.addView(work);
        final TextView label = wholeWords(a.text(
                a.getString(openNow ? hideId : showId),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true));
        label.setTypeface(EditorialUi.display(a));
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView glyph = a.text(openNow ? "\u2212" : "+",
                PremiumUi.TITLE_SP, TrequoTheme.TEXT_MUTED, false);
        row.addView(glyph);
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(
                a.getString(openNow ? hideId : showId));
        TrequoA11y.expandableRole(row, () -> !details.isEmpty()
                && details.get(0).getVisibility() == View.VISIBLE);
        TrequoTheme.pressFeedback(row);
        for (int i = 0; i < row.getChildCount(); i++) {
            row.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        row.setOnClickListener(v -> {
            boolean show = details.isEmpty()
                    || details.get(0).getVisibility() != View.VISIBLE;
            for (View d : details) {
                d.setVisibility(show ? View.VISIBLE : View.GONE);
                if (show) settleDetail(d);
            }
            label.setText(show ? hideId : showId);
            glyph.setText(show ? "\u2212" : "+");
            work.setAlpha(show ? 1f : 0.55f);
            if (show) CreateStudiosUi.settleWork(a, work);
            row.setContentDescription(a.getString(show ? hideId : showId));
        });
        return row;
    }

    private View plaqueLine(int index, String code, String kind,
                            String focus, String load,
                            String cue, String commit, List<View> detailSink) {
        // Iteration 19: each day hangs its focus work beside
        // its wall label -- duel, long game, sprint, rising
        // arc, match centre, recovery page -- so the week
        // reads as a gallery, not six text plaques.
        LinearLayout row = CreateStudiosUi.row(a);
        row.setTag("create-plaque-surface");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP),
                0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        row.setMinimumHeight(PremiumUi.dp(a, 56));
        row.addView(catalogue("create-catalogue-week-" + index, kind));
        LinearLayout copy = a.column(a);
        copy.addView(CreateStudiosUi.label(a,
                CreateStudiosUi.numeral(index) + " · " + code,
                TrequoTheme.TEXT_MUTED));
        TextView f = a.text(focus, PremiumUi.TITLE_SP,
                MainActivity.NAVY, true);
        f.setTypeface(EditorialUi.display(a));
        f.setSingleLine(false);
        f.setEllipsize(null);
        f.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(f);
        LinearLayout detail = a.column(a);
        detail.setTag("create-week-detail");
        detail.addView(CreateStudiosUi.caption(a, load));
        detail.addView(CreateStudiosUi.caption(a, cue));
        detail.addView(CreateStudiosUi.caption(a, commit));
        detail.setVisibility(View.GONE);
        detailSink.add(detail);
        copy.addView(detail);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        row.setContentDescription(code + ". " + focus + ". " + load
                + ". " + cue + " " + commit);
        hideChildren(row);
        row.setFocusable(true);
        LinearLayout wrap = a.column(a);
        View rule = new View(a);
        rule.setBackgroundColor(PremiumUi.HAIRLINE);
        rule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wrap.addView(rule, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1))));
        wrap.addView(row);
        return wrap;
    }

    /**
     * Numbered reference row: hairline over quiet mono number, icon, title,
     * one line. Five stacked gradient plates each shouting a giant accent
     * numeral read as five equal cards under the bento hero; the reference
     * level is one hero, then hairline rows on the page ground (the Learn
     * track-row pattern). Same routes, copy, TalkBack text and 48dp+
     * target; only the plate material and numeral voice change.
     */
    private View referencePlate(String number, String kind, String title,
                                String subtitle, Runnable action) {
        // Iteration 16: reference rows join the tool plaque
        // index grammar exactly -- mono number column, serif
        // title, quiet sub, arrow -- instead of a stacked
        // numeral/icon head that made room 03 a second index
        // genre under room 01. One index grammar family-wide.
        LinearLayout plate = new LinearLayout(a);
        plate.setOrientation(LinearLayout.VERTICAL);
        plate.setTag("create-reference-" + number);
        View hairline = new View(a);
        hairline.setBackgroundColor(PremiumUi.HAIRLINE);
        hairline.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        plate.addView(hairline, new LinearLayout.LayoutParams(-1,
                Math.max(1, PremiumUi.dp(a, 1))));
        LinearLayout row = CreateStudiosUi.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP), 0,
                PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP));
        // Same catalogue grammar as the tool index (iteration
        // 18): framed native painting, wall label beside it --
        // room 03 hangs works, it does not list text rows.
        CreateBentoView.CataloguePainting painting =
                new CreateBentoView.CataloguePainting(a, kind);
        painting.setTag("create-catalogue-" + kind);
        LinearLayout.LayoutParams paintLp = new LinearLayout.LayoutParams(
                PremiumUi.dp(a, CreateBentoView.CATALOGUE_W_DP),
                PremiumUi.dp(a, CreateBentoView.CATALOGUE_H_DP));
        paintLp.setMarginEnd(PremiumUi.dp(a, 16));
        row.addView(painting, paintLp);
        LinearLayout copy = a.column(a);
        TextView n = CreateStudiosUi.label(a, "0" + number,
                TrequoTheme.TEXT_MUTED);
        copy.addView(n);
        TextView titleView = a.text(title, PremiumUi.TITLE_SP,
                MainActivity.NAVY, true);
        titleView.setTypeface(EditorialUi.display(a));
        titleView.setSingleLine(false);
        titleView.setEllipsize(null);
        titleView.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(titleView);
        TextView cap = CreateStudiosUi.caption(a, subtitle);
        cap.setSingleLine(false);
        cap.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(cap);
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = a.text("\u2192", PremiumUi.TITLE_SP,
                TrequoTheme.TEXT_MUTED, false);
        arrow.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow);
        plate.addView(row);
        plate.setMinimumHeight(PremiumUi.dp(a, 56));
        plate.setContentDescription(title + ". " + subtitle);
        hideChildren(plate);
        plate.setClickable(true);
        TrequoA11y.buttonRole(plate);
        plate.setFocusable(true);
        plate.setOnClickListener(v -> action.run());
        TrequoTheme.pressFeedback(plate);
        return plate;
    }

    private LinearLayout.LayoutParams tileParams(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(PremiumUi.dp(a, l), PremiumUi.dp(a, t), PremiumUi.dp(a, r), PremiumUi.dp(a, b));
        return lp;
    }

    // Dead photo-tile builder deleted whole-family 2026-12-30:
    // no destination tiles in the exhibit room.

    void renderSession() {
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_back), a.getString(R.string.create_door_back_cap), false, "\u2190", () -> a.showPage("create")));
        // F-06 solved: session.blocks is the one canonical session.
        // Empty session adopts the latest Designer plan; tagged-chapter
        // edits reconcile back into that plan. Corrupt blocks untouched.
        JSONArray loadedBlocks = a.store.getArray("session.blocks");
        try {
            SessionDesignStore designer = new SessionDesignStore(a);
            JSONObject latest = designer.latestPlan();
            JSONArray migrated = SessionCanonical.migrateLatestIfEmpty(loadedBlocks, latest);
            if (migrated != loadedBlocks && migrated.length() > 0) {
                loadedBlocks = migrated;
                a.store.put("session.blocks", loadedBlocks.toString());
            } else if (latest != null) {
                JSONObject reconciled = SessionCanonical.reconcilePlan(
                        new JSONObject(latest.toString()), loadedBlocks);
                if (reconciled != null) designer.replacePlanJson(reconciled);
            }
        } catch (Exception ignored) {
            // Canonical session still renders; Designer sync retries next open.
        }
        final JSONArray blocks = loadedBlocks;
        String title = a.store.get("session.title", a.getString(R.string.create_hub_training_session));
        String objective = a.store.get("session.objective", "");
        String setup = a.store.get("session.setup", "");
        int total = sessionDuration(blocks);
        int[] starts = CreateHubArt.starts(blocks);
        int[] minutes = new int[blocks.length()];
        for (int i = 0; i < blocks.length(); i++) {
            JSONObject b = blocks.optJSONObject(i);
            minutes[i] = b == null ? 0 : b.optInt("minutes");
        }

        // R6 COVER: full-bleed aerial pitch (real APK photo; the rejected
        // action photo stays rejected), 44sp session title, giant numerals.
        a.body.setClipToPadding(false);
        android.widget.FrameLayout hero = PhotoPanel.create(a, R.drawable.photo_pitch_aerial, .42f, .96f, true);
        // Full-bleed cinematic grade/glow/pitch line-work/grain over
        // the duotoned aerial photo, under the hero type (Learn
        // pattern): inserted above photo+scrim, below gold tick and
        // content, so no glyph sits under grain. Decorative only.
        CinematicBleed cinematic = new CinematicBleed(a, TrequoWorld.SESSION, true);
        cinematic.setTag("session-hero-cinematic-bleed");
        hero.addView(cinematic, 2, new android.widget.FrameLayout.LayoutParams(-1, -1));
        // Painted board across the cover's lower band
        // (iteration 17, same hero-void fix as the hub): the
        // session cover was photo-only, so a stub/missing
        // aerial asset left a 320dp blank under the type.
        // Native line-work + discs fill that band over the
        // photo and grade it when the photo is real.
        // Decorative; the cover type speaks above it.
        CreateBentoView.BoardPainting painting =
                new CreateBentoView.BoardPainting(a);
        painting.setTag("session-hero-board-painting");
        android.widget.FrameLayout.LayoutParams paintLp =
                new android.widget.FrameLayout.LayoutParams(
                        -1, PremiumUi.dp(a, blocks.length() == 0 ? 150 : 110),
                        Gravity.BOTTOM);
        paintLp.setMargins(PremiumUi.dp(a, 16), 0,
                PremiumUi.dp(a, 16), PremiumUi.dp(a, 16));
        hero.addView(painting, paintLp);
        LinearLayout heroContent = a.column(a);
        heroContent.setPadding(PremiumUi.dp(a, 20), PremiumUi.dp(a, blocks.length() == 0 ? 72 : 56), PremiumUi.dp(a, 20), PremiumUi.dp(a, 22));
        heroContent.addView(PremiumUi.kicker(a, a.getString(R.string.create_hub_training_feature)));
        TextView headline = a.text(title, PremiumUi.DISPLAY_SP, MainActivity.NAVY, true);
        headline.setTypeface(EditorialUi.display(a));
        // German session titles wrap whole, never mid-word
        // (iteration 20): the cover headline was the one
        // Create headline without the no-hyphenation rule.
        headline.setSingleLine(false);
        headline.setEllipsize(null);
        headline.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        headline.setLineSpacing(0, .95f);
        headline.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 4));
        heroContent.addView(headline);
        // Standfirst only when it says something the plaque data
        // line below does not (it repeated chapters/minutes).
        if (!objective.trim().isEmpty()) {
            // Objective stands whole on the plaque (iteration
            // 8): oneLine(88) cut the coach's own words with an
            // ellipsis and hid the rest in a drawer below.
            heroContent.addView(CreateStudiosUi.caption(a,
                    objective.trim()));
        } else if (blocks.length() == 0) {
            heroContent.addView(CreateStudiosUi.caption(a,
                    a.getString(R.string.create_hub_session_empty)));
        }
        // Data as a framed plaque line, never a cockpit stat row.
        View heroRule = new View(a);
        heroRule.setBackgroundColor(PremiumUi.HAIRLINE);
        heroRule.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams heroRuleLp =
                new LinearLayout.LayoutParams(-1, Math.max(1, PremiumUi.dp(a, 1)));
        heroRuleLp.topMargin = PremiumUi.dp(a, TrequoTokens.SPACE_ROW_DP);
        heroRuleLp.bottomMargin = PremiumUi.dp(a, TrequoTokens.SPACE_TIGHT_DP);
        heroContent.addView(heroRule, heroRuleLp);
        TextView heroData = a.text(a.getResources().getQuantityString(
                        R.plurals.create_hub_chapters_minutes,
                        blocks.length(), blocks.length(), total)
                + (blocks.length() == 0 ? ""
                        : a.getString(R.string.create_hub_ends_at,
                                starts[blocks.length() - 1]
                                        + minutes[blocks.length() - 1])),
                PremiumUi.TITLE_SP, MainActivity.NAVY, true);
        heroData.setTypeface(EditorialUi.display(a));
        heroData.setSingleLine(false);
        heroData.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        heroContent.addView(heroData);
        hero.addView(heroContent, new android.widget.FrameLayout.LayoutParams(-1, -2));
        // Framed in the room like the Create hero board: hairline
        // frame on the ground, never full-bleed to the glass.
        android.graphics.drawable.GradientDrawable frame =
                new android.graphics.drawable.GradientDrawable();
        frame.setColor(android.graphics.Color.TRANSPARENT);
        frame.setStroke(Math.max(1, PremiumUi.dp(a, 1)), PremiumUi.HAIRLINE);
        hero.setForeground(frame);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2);
        heroParams.setMargins(0, 0, 0, PremiumUi.dp(a, 12));
        hero.setMinimumHeight(PremiumUi.dp(a, blocks.length() == 0 ? 320 : 220));
        a.body.addView(hero, heroParams);

        // TODAY'S ISSUE + JOURNEY ROUTE: lesson -> match -> decision -> debrief.
        String sessionDate = a.store.get("session.date", "");
        if (sessionDate.isEmpty()) {
            sessionDate = SessionDesignEngine.today();
            a.store.put("session.date", sessionDate);
        }
        // A session design for a date, not the daily issue (that one is on Home): renamed so the two cannot be confused.
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_session_design)));
        a.body.addView(CreateStudiosUi.label(a,
                SessionDesignEngine.displayDate(sessionDate), TrequoTheme.TEXT_MUTED));
        a.body.addView(new CreateJourneyMap(a).journeyMap());

        // THE SESSION ROUTE: proportional segments, then the drag sequence
        // rail in its pitch mount (tap to open, drag to reorder — unchanged).
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_the_session)));
        // One complete index (iteration 11): named route rows
        // with focus; chapter plates below are the open
        // chapter's detail only, never a second listing of
        // every closed chapter under the first.
        String[] chapterNames = new String[blocks.length()];
        String[] chapterFocus = new String[blocks.length()];
        for (int i = 0; i < blocks.length(); i++) {
            JSONObject b = blocks.optJSONObject(i);
            chapterNames[i] = b == null ? "" : b.optString("name");
            chapterFocus[i] = b == null ? "" : b.optString("focus");
        }
        a.body.addView(CreateStudiosUi.routeBar(a, minutes, selectedBlock, 0, at -> {
            selectedBlock = (selectedBlock == at) ? -1 : at;
            editBlockOpen = false;
            renderSessionRefresh();
        }, chapterNames, chapterFocus));
        if (blocks.length() == 0) {
            // Empty room ends in a next step, not a void between
            // the route label and the ladder below.
            LinearLayout emptyPlaque = CreateStudiosUi.plate(a, false);
            emptyPlaque.setTag("create-session-empty");
            LinearLayout emptyRow = CreateStudiosUi.row(a);
            emptyRow.setGravity(Gravity.TOP);
            emptyRow.addView(catalogue("create-detail-session-empty",
                    "gap"));
            emptyRow.addView(CreateStudiosUi.caption(a,
                    a.getString(R.string.create_session_empty_next)),
                    new LinearLayout.LayoutParams(0, -2, 1));
            emptyPlaque.addView(emptyRow);
            emptyPlaque.setFocusable(true);
            emptyPlaque.setContentDescription(
                    a.getString(R.string.create_session_empty_next));
            hideChildren(emptyPlaque);
            a.body.addView(emptyPlaque);
        }
        SessionSequenceView sequence = new SessionSequenceView(a, blocks, selectedBlock,
                new SessionSequenceView.Listener() {
                    @Override public void onSelect(int index) {
                        selectedBlock = (selectedBlock == index) ? -1 : index;
                        editBlockOpen = false;
                        renderSessionRefresh();
                    }
                    @Override public void onReorder(int from, int to) {
                        a.store.put("session.blocks", SessionSequenceView.moveTo(blocks, from, to).toString());
                        selectedBlock = to;
                        renderSessionRefresh();
                    }
                });
        LinearLayout.LayoutParams seqLp = new LinearLayout.LayoutParams(-1, -2);
        seqLp.topMargin = PremiumUi.dp(a, PremiumUi.BLOCK_GAP_DP);
        a.body.addView(PremiumUi.pitchMount(a, sequence, a.getString(R.string.create_hub_tap_chapter)), seqLp);

        // CHAPTER PLATES: giant numeral, giant minutes, name, one focus line.
        // Full focus, drill board and actions live in the open chapter.
        java.util.List<View> chapterViews = new java.util.ArrayList<>();
        for (int i = 0; i < blocks.length(); i++) {
            JSONObject block = blocks.optJSONObject(i);
            if (block == null) continue;
            final int at = i;
            boolean open = i == selectedBlock;
            if (!open) continue; // closed chapter stands whole in the route index above
            final String linkedId = block.optString("drillId");
            final DrillLibraryData.Drill linked = linkedId.isEmpty() ? null : DrillLibraryData.get(linkedId);
            LinearLayout chapter = CreateStudiosUi.plate(a, open);
            LinearLayout head = CreateStudiosUi.row(a);
            head.setGravity(Gravity.TOP);
            // Detail gallery (iteration 20): the open chapter
            // hangs its own work where the bare giant numeral
            // stood; numeral joins the label line, words whole.
            head.addView(catalogue("create-detail-chapter",
                    CreateBentoView.detailKind(
                            block.optString("name"),
                            block.optString("focus"),
                            linked != null ? linked.cat : null)));
            LinearLayout copy = a.column(a);
            copy.addView(CreateStudiosUi.label(a,
                    CreateStudiosUi.numeral(i) + " \u00b7 "
                    + (linked != null
                    ? a.getString(R.string.create_hub_from_cat, starts[i], linked.cat)
                    : a.getString(R.string.create_hub_from_chapter, starts[i])),
                    TrequoTheme.TEXT_MUTED));
            TextView nameView = a.text(block.optString("name"), PremiumUi.TITLE_SP, MainActivity.NAVY, true);
            nameView.setTypeface(EditorialUi.display(a));
            nameView.setSingleLine(false);
            nameView.setEllipsize(null);
            nameView.setHyphenationFrequency(
                    android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            copy.addView(nameView);
            // Minutes + open state in words under the name
            // (iteration 9): the giant right-hand numeral was
            // dropped at 320dp/XL, hiding the chapter length,
            // and open was said by gold hairline + ink alone.
            copy.addView(CreateStudiosUi.caption(a,
                    a.getResources().getQuantityString(R.plurals.create_hub_chapter_minutes,
                            block.optInt("minutes"), block.optInt("minutes"))));
            copy.addView(CreateStudiosUi.label(a, a.getString(open
                    ? R.string.create_state_open
                    : R.string.create_state_closed),
                    TrequoTheme.TEXT_MUTED));
            String focusLine = block.optString("focus");
            if (!focusLine.trim().isEmpty()) {
                copy.addView(CreateStudiosUi.caption(a, focusLine.trim()));
            }
            head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            if (linked != null) {
                // No 48dp type icon in the head row (iteration
                // 8): numeral + copy + icon + giant minutes
                // squeezed the chapter name at 320dp; the drill
                // name caption below carries the same words.
                copy.addView(CreateStudiosUi.caption(a, a.getString(R.string.create_hub_drill_name, linked.name)));
            }
            chapter.addView(head);
            head.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            chapter.setContentDescription(a.getResources().getQuantityString(
                            R.plurals.create_hub_chapter_cd, block.optInt("minutes"),
                            i + 1, block.optString("name"), block.optInt("minutes"), starts[i])
                    + (open ? a.getString(R.string.create_hub_chapter_open) : ""));
            chapter.setClickable(true);
            TrequoA11y.buttonRole(chapter);
            chapter.setFocusable(true);
            chapter.setOnClickListener(v -> {
                selectedBlock = open ? -1 : at;
                editBlockOpen = false;
                renderSessionRefresh();
            });
            TrequoTheme.pressFeedback(chapter);
            a.body.addView(chapter);
            chapterViews.add(chapter);
            LinearLayout detail = a.column(a);
            final String blockName = block.optString("name");
            if (!focusLine.trim().isEmpty() && focusLine.trim().length() > 84) {
                detail.addView(CreateStudiosUi.exhibitProseDrawer(a, openDrawers, "chapter-focus-" + i,
                        a.getString(R.string.create_hub_focus_full), focusLine.trim(), false,
                        java.util.Collections.singletonList(focusLine.trim())));
            }
            if (linked != null) {
                detail.addView(CreateStudiosUi.label(a, a.getString(R.string.create_hub_drill_dot, linked.name),
                        TrequoTheme.TEXT_MUTED));
                DrillDiagramView diagram = new DrillDiagramView(a);
                diagram.setChalk(true);
                diagram.setDrill(linked);
                diagram.setContentDescription(a.getString(R.string.create_hub_diagram_cd, linked.name));
                diagram.setClickable(true);
                TrequoA11y.buttonRole(diagram);
                diagram.setFocusable(true);
                final boolean[] playing = {false};
                diagram.setOnClickListener(v -> {
                    playing[0] = !playing[0];
                    diagram.setPlaying(playing[0]);
                    diagram.setContentDescription(a.getString(playing[0]
                            ? R.string.create_hub_diagram_playing
                            : R.string.create_hub_diagram_paused, linked.name));
                });
                LinearLayout board = new LinearLayout(a);
                board.setBackground(ChalkInstrumentKit.boardBackground(a, 16));
                board.setPadding(PremiumUi.dp(a, 12), PremiumUi.dp(a, 12), PremiumUi.dp(a, 12), PremiumUi.dp(a, 12));
                board.addView(diagram, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout.LayoutParams boardParams = new LinearLayout.LayoutParams(-1, -2);
                boardParams.setMargins(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 4));
                detail.addView(PremiumUi.pitchMount(a, board,
                        a.getString(R.string.create_hub_coach_board)), boardParams);
            }
            final int chapterMinutes = block.optInt("minutes", -1);
            // Iteration 16: chapter actions stand in two named
            // groups (drill, then chapter) with the destructive
            // remove last -- seven undifferentiated rows read as
            // a cockpit menu and put delete mid-list.
            detail.addView(CreateStudiosUi.label(a,
                    a.getString(R.string.create_act_group_drill),
                    TrequoTheme.TEXT_MUTED));
            LinearLayout findRow = a.column(a); // plaque rows stack, never tile sideways
            findRow.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.SEARCH, a.getString(R.string.create_act_find), a.getString(R.string.create_act_find_cd), () -> TrequoTheme.startScreen(a,
                    new android.content.Intent(a, DrillLibraryActivity.class).putExtra(DrillLibraryActivity.EXTRA_SEARCH, blockName))));
            if (linked != null) {
                findRow.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.RUN, a.getString(R.string.create_act_run), a.getString(R.string.create_act_run_cd), () -> TrequoTheme.startScreen(a,
                        new android.content.Intent(a, DrillLibraryActivity.class).putExtra(DrillLibraryActivity.EXTRA_SEARCH, linked.name))));
                findRow.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.CLOSE, a.getString(R.string.create_act_unlink), a.getString(R.string.create_act_unlink_cd), () -> { a.store.put("session.blocks", CreateHubArt.setDrill(blocks, at, null).toString()); renderSessionRefresh(); }));
            } else {
                findRow.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.LINK, a.getString(R.string.create_act_link), a.getString(R.string.create_act_link_cd), () -> {
                    final java.util.List<DrillLibraryData.Drill> all = DrillLibraryData.all();
                    String[] names = new String[all.size()];
                    for (int d = 0; d < names.length; d++) names[d] = all.get(d).name;
                    ActivityStage.choiceSheet(a, a.getString(R.string.create_hub_link_sheet),
                            java.util.Arrays.asList(names), null,
                            which -> { a.store.put("session.blocks", CreateHubArt.setDrill(blocks, at, all.get(which).id).toString()); renderSessionRefresh(); },
                            null, null);
                }));
            }
            detail.addView(findRow);
            detail.addView(CreateStudiosUi.label(a,
                    a.getString(R.string.create_act_group_chapter),
                    TrequoTheme.TEXT_MUTED));
            LinearLayout actions = a.column(a); // plaque rows stack, never tile sideways
            if (i > 0) actions.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.UP, a.getString(R.string.create_act_up), a.getString(R.string.create_act_up_cd), () -> { a.store.put("session.blocks", CreateHubArt.move(blocks, at, -1).toString()); selectedBlock = at - 1; renderSessionRefresh(); }));
            if (i < blocks.length() - 1) actions.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.DOWN, a.getString(R.string.create_act_down), a.getString(R.string.create_act_down_cd), () -> { a.store.put("session.blocks", CreateHubArt.move(blocks, at, 1).toString()); selectedBlock = at + 1; renderSessionRefresh(); }));
            actions.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.EDIT, a.getString(R.string.create_act_edit), editBlockOpen ? a.getString(R.string.create_act_close_editor) : a.getString(R.string.create_act_edit_cd), () -> { editBlockOpen = !editBlockOpen; renderSessionRefresh(); }));
            actions.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.CLOSE, a.getString(R.string.create_act_remove), a.getString(R.string.create_act_remove_cd), () ->
                // Destructive, no undo (route audit (b) slice 7): confirm
                // first, naming the chapter (and its text) that goes.
                ActivityStage.confirmSheetDestructive(a, a.getString(R.string.create_hub_remove_title),
                        a.getString(R.string.create_hub_remove_body, blockName),
                        a.getString(R.string.create_act_remove), a.getString(R.string.create_hub_keep_chapter), () -> {
                            selectedBlock = -1;
                            a.store.put("session.blocks", CreateHubArt.remove(blocks, at).toString());
                            renderSessionRefresh();
                        })));
            detail.addView(actions);
            if (editBlockOpen) {
                EditText name = a.edit(a.getString(R.string.create_field_chapter_name));
                name.setText(block.optString("name"));
                EditText duration = a.edit(a.getString(R.string.create_field_minutes));
                duration.setInputType(2);
                duration.setText(String.valueOf(block.optInt("minutes")));
                EditText focus = a.edit(a.getString(R.string.create_field_focus));
                focus.setText(block.optString("focus"));
                detail.addView(CreateStudiosUi.exhibitFieldPlate(a, 0, a.getString(R.string.create_field_chapter_name), name));
                detail.addView(CreateStudiosUi.exhibitFieldPlate(a, 1, a.getString(R.string.create_field_minutes), duration));
                detail.addView(CreateStudiosUi.exhibitFieldPlate(a, 2, a.getString(R.string.create_field_focus), focus));
                LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(-1, -2);
                saveLp.topMargin = PremiumUi.dp(a, 12);
                detail.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_save_chapter), a.getString(R.string.create_door_save_chapter_cap), true, () -> {
                    int mins;
                    try { mins = Integer.parseInt(duration.getText().toString()); }
                    catch (NumberFormatException e) { a.toast(a.getString(R.string.create_hub_toast_duration)); return; }
                    if (mins < 1 || mins > 120 || name.getText().toString().trim().isEmpty()) {
                        a.toast(a.getString(R.string.create_hub_toast_name_duration));
                        return;
                    }
                    try {
                        JSONObject updated = new JSONObject(block.toString());
                        updated.put("name", name.getText().toString().trim());
                        updated.put("minutes", mins);
                        updated.put("focus", focus.getText().toString().trim());
                        JSONArray next = new JSONArray();
                        for (int k = 0; k < blocks.length(); k++) next.put(k == at ? updated : blocks.opt(k));
                        a.store.put("session.blocks", next.toString());
                    } catch (JSONException e) {
                        a.toastError(a.getString(R.string.create_hub_toast_save_failed));
                        return;
                    }
                    editBlockOpen = false;
                    renderSessionRefresh();
                }), saveLp);
            }
            a.body.addView(detail);
        }

        // MOTION: chapters rise in once, staggered; never under reduced motion.
        if (!entrancePlayed) {
            entrancePlayed = true;
            CreateStudiosUi.reveal(a, chapterViews);
        }

        // CHAPTER LADDER (programme item 6): guided -> constrained -> free.
        CreateLadderView.render(a, this::renderSessionRefresh);

        // ADD A CHAPTER — labelled just-create escape hatch, icon-first.
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_just_create)));
        LinearLayout addRow = a.column(a);
        addRow.addView(CreateStudiosUi.exhibitIconAction(a,
                addChapterOpen ? SessionIcons.Kind.CLOSE : SessionIcons.Kind.PLUS,
                addChapterOpen ? a.getString(R.string.create_act_close) : a.getString(R.string.create_act_add),
                addChapterOpen ? a.getString(R.string.create_hub_close_form_cd) : a.getString(R.string.create_hub_just_create_cd),
                () -> { addChapterOpen = !addChapterOpen; renderSessionRefresh(); }));
        addRow.addView(CreateStudiosUi.caption(a, a.getString(R.string.create_hub_skip_ladder)));
        a.body.addView(addRow);
        if (addChapterOpen) {
            EditText name = a.edit(a.getString(R.string.create_field_chapter_name));
            EditText duration = a.edit(a.getString(R.string.create_field_minutes));
            duration.setInputType(2);
            EditText focus = a.edit(a.getString(R.string.create_field_focus));
            a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 0, a.getString(R.string.create_field_chapter_name), name));
            a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 1, a.getString(R.string.create_field_minutes), duration));
            a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 2, a.getString(R.string.create_field_focus), focus));
            LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(-1, -2);
            addLp.topMargin = PremiumUi.dp(a, 12);
            a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_add_chapter), a.getString(R.string.create_door_add_chapter_cap), true, () -> {
                int mins;
                try { mins = Integer.parseInt(duration.getText().toString()); }
                catch (NumberFormatException e) { a.toast(a.getString(R.string.create_hub_toast_duration)); return; }
                if (mins < 1 || mins > 120 || name.getText().toString().trim().isEmpty()) {
                    a.toast(a.getString(R.string.create_hub_toast_name_duration));
                    return;
                }
                JSONObject block = new JSONObject();
                try {
                    block.put("name", name.getText().toString().trim());
                    block.put("minutes", mins);
                    block.put("focus", focus.getText().toString().trim());
                    blocks.put(block);
                } catch (JSONException e) {
                    a.toastError(a.getString(R.string.create_hub_toast_add_failed));
                    return;
                }
                a.store.put("session.blocks", blocks.toString());
                addChapterOpen = false;
                selectedBlock = blocks.length() - 1;
                renderSessionRefresh();
            }), addLp);
        }

        // COACHING CYCLE above the footer, never inside it.
        renderSessionWorkflow(blocks);

        // SESSION DETAILS behind a drawer; folded when filled.
        EditText titleField = a.edit(a.getString(R.string.create_field_session_title));
        titleField.setText(title);
        titleField.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("session.title", value)));
        EditText objectiveField = a.edit(a.getString(R.string.create_field_objective));
        objectiveField.setText(objective);
        objectiveField.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("session.objective", value)));
        EditText setupField = a.edit(a.getString(R.string.create_field_setup));
        setupField.setText(setup);
        setupField.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("session.setup", value)));
        LinearLayout detailsBody = a.column(a);
        detailsBody.addView(CreateStudiosUi.exhibitFieldPlate(a, 0, a.getString(R.string.create_field_session_title), titleField));
        detailsBody.addView(CreateStudiosUi.exhibitFieldPlate(a, 1, a.getString(R.string.create_field_objective), objectiveField));
        detailsBody.addView(CreateStudiosUi.exhibitFieldPlate(a, 2, a.getString(R.string.create_field_setup), setupField));
        a.body.addView(CreateStudiosUi.exhibitDrawer(a, openDrawers, "session-details", a.getString(R.string.create_hub_session_details),
                (!objective.trim().isEmpty() && !setup.trim().isEmpty())
                        ? title
                        : a.getString(R.string.create_hub_details_summary),
                objective.trim().isEmpty() || setup.trim().isEmpty(), detailsBody));

        // THE ISSUE ENDS IN DOING: icon plates out of the app.
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_to_pitch)));
        LinearLayout waysOut = a.column(a); // plaque rows stack, never tile sideways
        waysOut.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.SHARE, "PDF",
                a.getString(R.string.create_act_pdf_cd),
                () -> printDocument(a.store.get("session.title", a.getString(R.string.create_hub_training_session)), sessionReport(blocks))));
        waysOut.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.RUN, a.getString(R.string.create_act_drill), a.getString(R.string.create_act_drill_cd), () -> {
            for (int i = 0; i < blocks.length(); i++) {
                JSONObject b = blocks.optJSONObject(i);
                if (b == null) continue;
                String did = b.optString("drillId");
                DrillLibraryData.Drill d = did.isEmpty() ? null : DrillLibraryData.get(did);
                if (d != null) {
                    TrequoTheme.startScreen(a, new android.content.Intent(a, DrillLibraryActivity.class)
                            .putExtra(DrillLibraryActivity.EXTRA_SEARCH, d.name));
                    return;
                }
            }
            JSONObject first = blocks.length() > 0 ? blocks.optJSONObject(0) : null;
            if (first != null) {
                TrequoTheme.startScreen(a, new android.content.Intent(a, DrillLibraryActivity.class)
                        .putExtra(DrillLibraryActivity.EXTRA_SEARCH, first.optString("name")));
            } else {
                a.toast(a.getString(R.string.create_hub_toast_add_first));
            }
        }));
        a.body.addView(waysOut);
        a.learn.addPracticeAssessment("session", a.learn::sessionPracticeArtifact);
        if (a.learn.hasLessonPractice("session")) {
            LinearLayout backRow = a.column(a);
            backRow.addView(CreateStudiosUi.exhibitIconAction(a, SessionIcons.Kind.BACK, a.getString(R.string.create_act_lesson),
                    a.getString(R.string.create_act_lesson_cd),
                    () -> { a.lessonStep = 2; a.showPage("lesson"); }));
            backRow.addView(CreateStudiosUi.caption(a, a.getString(R.string.create_hub_back_lesson)));
            a.body.addView(backRow);
        }
        // F-06 solved: Designer and session page are one session. This
        // re-syncs the latest Designer plan's chapters in place (tagged);
        // untagged chapters are never touched, nothing duplicates.
        org.json.JSONObject latestPlan = new SessionDesignStore(a).latestPlan();
        if (latestPlan != null) {
            a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.coaching_session_designer_sync), "", false, () -> {
                org.json.JSONObject plan = new SessionDesignStore(a).latestPlan();
                if (plan == null
                        || SessionCanonical.chaptersFromPlan(plan).length() == 0) {
                    a.toast(a.getString(R.string.coaching_session_designer_empty));
                    return;
                }
                JSONArray before = a.store.getArray("session.blocks");
                JSONArray after = SessionCanonical.mirrorPlan(before, plan);
                a.store.put("session.blocks", after.toString());
                int chapters = SessionCanonical.chaptersFromPlan(plan).length();
                a.toast(before.toString().equals(after.toString())
                        ? a.getString(R.string.coaching_already_in_session)
                        : a.getResources().getQuantityString(
                                R.plurals.coaching_session_designer_synced, chapters, chapters));
                renderSessionRefresh();
            }));
        }
        // F-06 solved: D-Jugend delivered minutes are written into the
        // current MatchWeek day matching the eval date (MD offset from
        // matchDate). Minutes only — no invented RPE, so no fake load.
        try {
            String lastEval = a.store.get("djugend.lastEval.v1", "");
            if (!lastEval.isEmpty()) {
                org.json.JSONObject ev = new org.json.JSONObject(lastEval);
                int delivered = ev.optInt("delivered", 0);
                String evalDate = ev.optString("date", "");
                if (delivered > 0 && !evalDate.isEmpty()) {
                    a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.coaching_session_djugend_log,
                            delivered, evalDate), "", false, () -> {
                        MatchWeek weeks = new MatchWeek(new StoreKeyValue(a.store));
                        java.util.List<MatchWeek.Week> all = weeks.all();
                        MatchWeek.Week current = all.isEmpty() ? null
                                : all.get(all.size() - 1);
                        String code = current == null ? null
                                : CoachingHandoffs.mdCodeForDate(
                                        current.matchDate, evalDate);
                        MatchWeek.Day day = code == null ? null : current.day(code);
                        if (day == null) {
                            a.toast(a.getString(
                                    R.string.coaching_session_djugend_no_week));
                            a.showPage("matchweek");
                            return;
                        }
                        day.minutes = delivered;
                        day.done = true;
                        if (weeks.save(current) == null) {
                            a.toast(a.getString(
                                    R.string.coaching_session_djugend_no_week));
                            return;
                        }
                        a.toast(a.getResources().getQuantityString(
                                R.plurals.coaching_session_djugend_logged, delivered, delivered, code));
                        a.showPage("matchweek");
                    }));
                }
            }
        } catch (Exception ignored) {
            // Delivered-minutes door is optional; hub must still render.
        }
        // The Builder's one door (owner decision 3 Dec 2026).
        if (SessionBuilderEntry.showInSession()) SessionBuilderEntry.renderSecondaryRow(a, a.body, "session");
        // The teaching week lives once, on the page the nav calls Plan (renderCreate).
        a.body.addView(CoachKSurfaceEntry.card(a, () -> CoachKSurfaceEntry.sessionContext(a.store.getArray("session.blocks"))));
    }

    private View rule() {
        View rule = new View(a);
        rule.setBackgroundColor(TrequoTheme.BORDER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, Math.max(1, Math.round(a.getResources().getDisplayMetrics().density / 2)));
        params.setMargins(0, PremiumUi.dp(a, 2), 0, PremiumUi.dp(a, 2));
        rule.setLayoutParams(params);
        return rule;
    }




    private void renderSessionRefresh() {
        a.showPage("session");
    }

    void renderSessionWorkflow(JSONArray blocks) {
        JSONObject cycle = a.analyse.activeWorkflow();
        if (cycle == null) return;
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_coaching_cycle)));
        // Closing room (iteration 21): the problem pull-quote
        // hangs the work its own words describe, label above
        // it in the wall-label column -- no text-only plaque.
        LinearLayout cycleCopy = a.column(a);
        cycleCopy.addView(CreateStudiosUi.label(a, a.getString(R.string.create_hub_session_plan), TrequoTheme.TEXT_MUTED));
        TextView cycleProblem = wholeWords(a.text(cycle.optString("problem"), PremiumUi.TITLE_SP, TrequoTheme.TEXT, true));
        cycleProblem.setTypeface(EditorialUi.display(a));
        cycleProblem.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 8));
        cycleCopy.addView(cycleProblem);
        a.body.addView(galleryHead("create-closing-cycle-session",
                CreateBentoView.detailKind(cycle.optString("problem")),
                cycleCopy));
        a.analyse.renderCycleEvidence(cycle, 2);
        a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.create_hub_plan_caption)));
        EditText rationale = a.edit(a.getString(R.string.create_field_rationale));
        rationale.setMinLines(3);
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 0,
                a.getString(R.string.create_field_rationale), rationale));
        addRelatedDrills(cycle, blocks);
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_save_plan), a.getString(R.string.create_door_save_plan_cap), true, () -> {
            String explanation = rationale.getText().toString().trim();
            if (explanation.length() < 20) {
                a.toast(a.getString(R.string.create_hub_toast_explain_link));
                return;
            }
            JSONObject baselines = cycle.optJSONObject("baselines");
            JSONObject baselineSession = baselines == null ? null : baselines.optJSONObject("session");
            JSONArray baselineBlocks = baselineSession == null ? null : baselineSession.optJSONArray("blocks");
            boolean changed = baselineBlocks == null
                    ? blocks.length() > 0
                    : !blocks.toString().equals(baselineBlocks.toString());
            boolean hasSpecificBlock = false;
            for (int i = 0; i < blocks.length(); i++) {
                JSONObject block = blocks.optJSONObject(i);
                if (block != null && block.optString("name").trim().length() >= 4
                        && block.optString("focus").trim().length() >= 20) {
                    hasSpecificBlock = true;
                    break;
                }
            }
            if (!changed || !hasSpecificBlock) {
                a.toast(a.getString(R.string.create_hub_toast_specific_block));
                return;
            }
            try {
                JSONObject artifact = a.learn.sessionPracticeArtifact().put("rationale", explanation);
                a.analyse.confirmAndSaveWorkflowStage("session", artifact, () -> a.showPage("model"));
            } catch (JSONException e) {
                a.toastError(a.getString(R.string.create_hub_toast_save_plan_failed, e.getMessage()));
            }
        }));
    }

    /** Drill Library drills for a coaching idea the coach picks from a fixed list. Nothing is guessed from typed text. */
    void addRelatedDrills(JSONObject cycle, JSONArray blocks) {
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_drills_for_plan)));
        a.body.addView(CreateStudiosUi.exhibitProseDrawer(a, openDrawers, "related-drills-how",
                a.getString(R.string.create_hub_related_how), a.getString(R.string.create_hub_related_summary),
                false, java.util.Collections.singletonList(a.getString(R.string.create_hub_related_body))));
        // Visible choice index, no spinner (iteration 12): the
        // dropdown hid all twelve coaching ideas behind one
        // field and spoke them in authored English on the
        // German surface. Every idea now stands as a plaque
        // row in the chosen language; the stored value stays
        // the canonical concept name, so saved choices and
        // drill matching are unchanged.
        java.util.List<String> names = DrillLibraryData.conceptNames();
        a.body.addView(CreateStudiosUi.label(a,
                a.getString(R.string.create_hub_coaching_idea),
                TrequoTheme.TEXT_MUTED));
        final LinearLayout choiceBox = a.column(a);
        a.body.addView(choiceBox);
        final LinearLayout list = a.column(a);
        a.body.addView(list);
        final int[] chosenAt = {names.indexOf(a.store.get("cycle.drillFocus", ""))};
        final Runnable[] refreshRef = new Runnable[1];
        refreshRef[0] = () -> {
            choiceBox.removeAllViews();
            LinearLayout choices = CreateStudiosUi.row(a);
            for (int i = 0; i < names.size(); i++) {
                final int at = i;
                String label = conceptLabel(names.get(i));
                // Iteration 23: each coaching idea hangs its
                // own work (pressing is not scanning); the
                // choice index joins the gallery.
                choices.addView(CreateStudiosUi.choiceRow(a, label,
                        at == chosenAt[0],
                        label + (at == chosenAt[0]
                                ? a.getString(R.string.create_ladder_selected) : ""),
                        CreateBentoView.choiceKind(names.get(at)),
                        () -> {
                            chosenAt[0] = at == chosenAt[0] ? -1 : at;
                            refreshRef[0].run();
                        }));
            }
            choiceBox.addView(CreateStudiosUi.chipRail(a, choices));
            list.removeAllViews();
            String chosen = chosenAt[0] >= 0 ? names.get(chosenAt[0]) : "";
            a.store.put("cycle.drillFocus", chosen);
            if (chosen.isEmpty()) {
                // Empty state hangs the empty frame (iteration
                // 21), never words over a void.
                LinearLayout emptyCopy = a.column(a);
                emptyCopy.addView(CreateStudiosUi.caption(a,
                        a.getString(R.string.create_hub_choose_idea)));
                LinearLayout emptyPlaque = CreateStudiosUi.plate(a, false);
                emptyPlaque.setTag("create-closing-related-choose");
                emptyPlaque.addView(galleryHead(
                        "create-closing-related-choose-work",
                        "gap", emptyCopy));
                emptyPlaque.setFocusable(true);
                emptyPlaque.setContentDescription(
                        a.getString(R.string.create_hub_choose_idea));
                hideChildren(emptyPlaque);
                list.addView(emptyPlaque);
                return;
            }
            java.util.List<DrillLibraryData.Match> found = DrillLibraryData.forConcept(chosen);
            if (found.isEmpty()) {
                LinearLayout noneCopy = a.column(a);
                noneCopy.addView(CreateStudiosUi.caption(a,
                        a.getString(R.string.create_hub_no_drill_idea)));
                LinearLayout nonePlaque = CreateStudiosUi.plate(a, false);
                nonePlaque.setTag("create-closing-related-none");
                nonePlaque.addView(galleryHead(
                        "create-closing-related-none-work",
                        CreateBentoView.detailKind(chosen), noneCopy));
                nonePlaque.setFocusable(true);
                nonePlaque.setContentDescription(
                        a.getString(R.string.create_hub_no_drill_idea));
                hideChildren(nonePlaque);
                list.addView(nonePlaque);
                return;
            }
            for (int i = 0; i < found.size(); i++) {
                DrillLibraryData.Match m = found.get(i);
                DrillLibraryData.Drill d = m.drill;
                LinearLayout row = CreateStudiosUi.drillCard(a, i, d.cat, d.name,
                        a.getResources().getQuantityString(R.plurals.create_hub_drill_meta,
                                d.players, DrillLibraryData.levelLabel(d.level), d.dur, d.players),
                        a.getString(R.string.create_hub_drill_reason,
                                conceptReason(chosen, m.reason)), d.why);
                row.setTag("related-drill:" + d.id);
                list.addView(row);
            }
            // Iteration 23: the chosen idea's drills rise
            // into the room staggered and settle to rest --
            // motion with the choice, never a jump cut.
            java.util.List<View> hung = new ArrayList<>();
            for (int i = 0; i < list.getChildCount(); i++) {
                hung.add(list.getChildAt(i));
            }
            CreateStudiosUi.reveal(a, hung);
        };
        refreshRef[0].run();
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_open_library), a.getString(R.string.create_door_open_library_cap), false, () -> TrequoTheme.startScreen(a, new android.content.Intent(a, DrillLibraryActivity.class))));
    }

    /** Coaching-idea label in the chosen language; canonical
     *  English name stays the stored/matching key. */
    private String conceptLabel(String canonical) {
        switch (canonical) {
            case "Pressing together": return a.getString(R.string.create_concept_pressing);
            case "Compact defensive shape": return a.getString(R.string.create_concept_compact);
            case "Getting past a press": return a.getString(R.string.create_concept_past_press);
            case "Building up from the back": return a.getString(R.string.create_concept_build_up);
            case "Keeping possession": return a.getString(R.string.create_concept_possession);
            case "Counter-attacking": return a.getString(R.string.create_concept_counter);
            case "Finishing": return a.getString(R.string.create_concept_finishing);
            case "Overlapping runs on the wing": return a.getString(R.string.create_concept_overlap);
            case "Switching play": return a.getString(R.string.create_concept_switching);
            case "Third-man and combination play": return a.getString(R.string.create_concept_third_man);
            case "Scanning and quick decisions": return a.getString(R.string.create_concept_scanning);
            case "Passing under an overload": return a.getString(R.string.create_concept_overload);
            default: return canonical;
        }
    }

    /** Why this drill trains the idea, in the chosen language. */
    private String conceptReason(String canonical, String fallback) {
        switch (canonical) {
            case "Pressing together": return a.getString(R.string.create_concept_reason_pressing);
            case "Compact defensive shape": return a.getString(R.string.create_concept_reason_compact);
            case "Getting past a press": return a.getString(R.string.create_concept_reason_past_press);
            case "Building up from the back": return a.getString(R.string.create_concept_reason_build_up);
            case "Keeping possession": return a.getString(R.string.create_concept_reason_possession);
            case "Counter-attacking": return a.getString(R.string.create_concept_reason_counter);
            case "Finishing": return a.getString(R.string.create_concept_reason_finishing);
            case "Overlapping runs on the wing": return a.getString(R.string.create_concept_reason_overlap);
            case "Switching play": return a.getString(R.string.create_concept_reason_switching);
            case "Third-man and combination play": return a.getString(R.string.create_concept_reason_third_man);
            case "Scanning and quick decisions": return a.getString(R.string.create_concept_reason_scanning);
            case "Passing under an overload": return a.getString(R.string.create_concept_reason_overload);
            default: return fallback;
        }
    }

    String sessionReport(JSONArray blocks) {
        StringBuilder report = new StringBuilder();
        String unspecified = a.getString(R.string.create_report_not_specified);
        report.append(a.getString(R.string.create_report_objective,
                a.store.get("session.objective", unspecified))).append("\n");
        report.append(a.getString(R.string.create_report_setup,
                a.store.get("session.setup", unspecified))).append("\n");
        report.append(a.getResources().getQuantityString(R.plurals.create_report_total,
                sessionDuration(blocks), sessionDuration(blocks))).append("\n\n");
        for (int i = 0; i < blocks.length(); i++) {
            JSONObject item = blocks.optJSONObject(i);
            if (item != null) report.append(item.optInt("minutes")).append(" min · ")
                    .append(item.optString("name")).append("\n")
                    .append(a.getString(R.string.create_report_focus,
                            item.optString("focus"))).append("\n");
            if (item != null) {
                String did = item.optString("drillId");
                DrillLibraryData.Drill linked = did.isEmpty() ? null : DrillLibraryData.get(did);
                if (linked != null) report.append(a.getString(R.string.create_hub_drill_name, linked.name)).append("\n");
                report.append("\n");
            }
        }
        return report.toString();
    }

    String matchReport(JSONArray events) {
        StringBuilder report = new StringBuilder(a.getString(R.string.create_report_observed) + "\n");
        for (int i = 0; i < events.length(); i++) {
            JSONObject event = events.optJSONObject(i);
            if (event != null) report.append(event.optInt("minute")).append("' · ")
                    .append(event.optString("team")).append(" · ").append(a.getString(event.optInt("period") == 1 ? R.string.create_report_half1 : R.string.create_report_half2))
                    .append(" · ").append(event.optString("type")).append(" · ").append(event.optString("zone"))
                    .append(" · ").append(a.getString(R.string.create_report_player,
                            event.optString("player",
                                    a.getString(R.string.create_report_not_recorded)))).append("\n");
        }
        report.append("\n").append(a.getString(R.string.create_report_note));
        return report.toString();
    }

    int sessionDuration(JSONArray blocks) {
        int total = 0;
        for (int i = 0; i < blocks.length(); i++) total += blocks.optJSONObject(i) == null ? 0 : blocks.optJSONObject(i).optInt("minutes");
        return total;
    }

    void renderGameModel() {
        final LinearLayout modelScreenBox = column(a);
        a.body.addView(modelScreenBox);
        new GameModelScreen(a, a.store, modelScreenBox, () -> a.showPage("create"), gameModelHost()).render();
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_model_studio), a.getString(R.string.create_door_model_studio_cap), false, () -> a.showPage("modelstudio")));
        renderGameModelWorkflow();
        a.body.addView(CreateStudiosUi.exhibitProseDrawer(a, openDrawers, "model-send-disclosure",
                a.getString(R.string.create_hub_before_sent), CoachSafeguards.GAME_MODEL_SEND_DISCLOSURE,
                false, java.util.Collections.singletonList(CoachSafeguards.GAME_MODEL_SEND_DISCLOSURE)));
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_check), a.getString(R.string.create_door_check_cap), false, this::showModelConsistency));
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_ask_coachk), a.getString(R.string.create_door_ask_coachk_cap), false, this::requestModelCritique));
        modelCritiqueBox = column(a);
        a.body.addView(modelCritiqueBox);
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_export_model), a.getString(R.string.create_door_export_model_cap), false, () -> printDocument(a.getString(R.string.create_hub_my_model), modelReport())));
        // F-16 solved: one canonical game-model document (legacy stores
        // migrated into it on open); this exports exactly that document.
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_unified),
                a.getString(R.string.create_door_unified_cap), false, () ->
                printDocument(a.getString(R.string.create_hub_my_model), GameModelStore.open(a.store).unified(
                        "de".equals(java.util.Locale.getDefault().getLanguage())))));
        JSONArray snapshots = GameModelStore.open(a.store).snapshots();
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_saved_scenarios)));
        // Every scenario stands as its own numbered plaque
        // (iteration 11): only the last three were plaques and
        // the rest hid in a disclosure text blob, while zero
        // scenarios left a count over an empty room with no
        // next step. One index, complete in both states.
        if (snapshots.length() == 0) {
            LinearLayout emptyPlaque = CreateStudiosUi.plate(a, false);
            emptyPlaque.setTag("create-scenarios-empty");
            TextView emptyHead = wholeWords(a.text(
                    a.getString(R.string.create_scenarios_empty),
                    PremiumUi.TITLE_SP, MainActivity.NAVY, true));
            emptyHead.setTypeface(EditorialUi.display(a));
            LinearLayout emptyCopy = a.column(a);
            emptyCopy.addView(emptyHead);
            emptyCopy.addView(CreateStudiosUi.caption(a,
                    a.getString(R.string.create_scenarios_empty_next)));
            emptyPlaque.addView(galleryHead(
                    "create-closing-scenarios-empty", "gap", emptyCopy));
            emptyPlaque.setFocusable(true);
            emptyPlaque.setContentDescription(
                    a.getString(R.string.create_scenarios_empty) + ". "
                            + a.getString(R.string.create_scenarios_empty_next));
            hideChildren(emptyPlaque);
            a.body.addView(emptyPlaque);
        } else {
            TextView scenarioCount = wholeWords(a.text(a.getResources().getQuantityString(
                            R.plurals.create_hub_scenarios_count,
                            snapshots.length(), snapshots.length()),
                    PremiumUi.TITLE_SP, MainActivity.NAVY, true));
            scenarioCount.setTypeface(EditorialUi.display(a));
            a.body.addView(scenarioCount);
            for (int i = 0; i < snapshots.length(); i++) {
                JSONObject snapshot = snapshots.optJSONObject(i);
                if (snapshot == null) continue;
                LinearLayout row = CreateStudiosUi.plate(a, false);
                row.setTag("create-scenario-" + i);
                LinearLayout snapCopy = a.column(a);
                snapCopy.addView(CreateStudiosUi.label(a,
                        CreateStudiosUi.numeral(i) + " \u00b7 "
                                + snapshot.optString("phase"),
                        TrequoTheme.TEXT_MUTED));
                TextView snapName = wholeWords(a.text(snapshot.optString("name"),
                        PremiumUi.TITLE_SP, MainActivity.NAVY, true));
                snapName.setTypeface(EditorialUi.display(a));
                snapCopy.addView(snapName);
                row.addView(galleryHead("create-closing-scenario-" + i,
                        CreateBentoView.detailKind(
                                snapshot.optString("phase"),
                                snapshot.optString("name")), snapCopy));
                row.setContentDescription(a.getString(
                        R.string.create_scenario_spoken, i + 1,
                        snapshot.optString("phase"),
                        snapshot.optString("name")));
                row.setFocusable(true);
                hideChildren(row);
                a.body.addView(row);
            }
        }
        if (a.lessonId != null) a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_done_lesson), a.getString(R.string.create_door_done_lesson_cap), false, () -> { a.lessonStep = 2; a.showPage("lesson"); }));
    }

    private static LinearLayout column(MainActivity a) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    private int idCounter;

    /**
     * Gives every saved scenario a unique additive "uid" field (legacy fields untouched). Old snapshots had only a
     * timestamp that can be missing or repeated, so it is never used as identity. Scenarios that fail to save a uid stay unlinkable.
     */
    JSONArray ensureScenarioUids() {
        GameModelStore model = GameModelStore.open(a.store);
        JSONArray snaps = model.snapshots();
        boolean changed = false;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < snaps.length(); i++) {
            JSONObject snap = snaps.optJSONObject(i);
            if (snap == null) continue;
            String uid = snap.optString("uid");
            if (uid.isEmpty() || !seen.add(uid)) {
                try {
                    snap.put("uid", "sc" + Long.toString(System.currentTimeMillis(), 36) + "x" + i);
                    seen.add(snap.optString("uid"));
                    changed = true;
                } catch (JSONException e) {
                    // leave without uid: unlinkable rather than guessed
                }
            }
        }
        if (changed) model.putSnapshots(snaps);
        return snaps;
    }

    private LinearLayout modelCritiqueBox;

    /** Host for the Game Model map screen: lesson titles, lock state, navigation and toasts come from the app. */
    private GameModelScreen.Host gameModelHost() {
        return new GameModelScreen.Host() {
            @Override public String lessonTitle(String id) {
                JSONObject l = a.curriculum.lesson(id);
                if (l == null) return null;
                String t = l.optString("title", "");
                return t.isEmpty() ? null : t;
            }
            @Override public List<String[]> lessons() {
                List<String[]> out = new ArrayList<>();
                JSONArray tracks = a.curriculum.tracks();
                for (int i = 0; i < tracks.length(); i++) {
                    JSONObject track = tracks.optJSONObject(i);
                    JSONArray items = track == null ? null : track.optJSONArray("lessons");
                    if (items == null) continue;
                    for (int j = 0; j < items.length(); j++) {
                        JSONObject item = items.optJSONObject(j);
                        if (item == null) continue;
                        String id = item.optString("id");
                        String t = lessonTitle(id);
                        if (!id.isEmpty() && t != null) out.add(new String[]{id, t});
                    }
                }
                return out;
            }
            @Override public boolean lessonUnlocked(String id) {
                JSONObject track = a.curriculum.findTrackForLesson(id);
                JSONArray items = track == null ? null : track.optJSONArray("lessons");
                if (items == null) return false;
                for (int j = 0; j < items.length(); j++) {
                    JSONObject item = items.optJSONObject(j);
                    if (item == null || !id.equals(item.optString("id"))) continue;
                    // J8: a missing previous lesson counts as unlocked.
                    if (j == 0) return true;
                    JSONObject prev = items.optJSONObject(j - 1);
                    return prev == null || a.store.getInt("mastery." + prev.optString("id"), 0) >= 2;
                }
                return false;
            }
            @Override public void openLesson(String id) { a.openLesson(id); }
            @Override public void toast(String message) { a.toast(message); }
        };
    }

    Map<String, String> modelTexts() {
        Map<String, String> texts = new LinkedHashMap<>();
        GameModelStore model = GameModelStore.open(a.store);
        for (GameModelRules.Area area : GameModelRules.AREAS) texts.put(area.id, model.areaText(area.id));
        return texts;
    }

    /** Tap-only. Never runs on page open. Shows why it cannot run, and shows failures in place. */
    void requestModelCritique() {
        final Map<String, String> texts = modelTexts();
        boolean any = false;
        for (String v : texts.values()) if (!v.trim().isEmpty()) any = true;
        if (!any) {
            showCritique("empty", a.getString(R.string.create_hub_critique_empty_title), a.getString(R.string.create_hub_critique_empty_body), null);
            return;
        }
        if (a.store.get("coach.endpoint", "").trim().isEmpty()) {
            showCritique("error", a.getString(R.string.create_hub_critique_setup_title),
                    a.getString(R.string.create_hub_critique_setup_body), null);
            return;
        }
        showCritique("loading", a.getString(R.string.create_hub_critique_loading_title), a.getString(R.string.create_hub_critique_loading_body), null);
        final String prompt = GameModelRules.critiquePrompt(texts);
        a.profile.callCoach(prompt, "game-model",
                reply -> showCritique("empty", a.getString(R.string.create_hub_critique_title), reply, null),
                error -> showCritique("error", a.getString(R.string.create_hub_critique_error_title),
                        a.getString(R.string.create_hub_critique_error_body, error.getMessage()), this::requestModelCritique));
    }

    private void showCritique(String kind, String title, String detail, Runnable retry) {
        if (modelCritiqueBox == null) return;
        modelCritiqueBox.removeAllViews();
        // Plaque, not a state card (iteration 10): the shared
        // card was the last boxed genre in Create. State in
        // words over the serif title, detail whole, retry as
        // a quiet door; no slab, no gold, no green/amber fill.
        LinearLayout plaque = CreateStudiosUi.plate(a, false);
        plaque.setTag("create-critique-plaque");
        LinearLayout critiqueCopy = a.column(a);
        critiqueCopy.addView(CreateStudiosUi.label(a, a.getString(
                "loading".equals(kind) ? R.string.create_critique_state_loading
                        : "error".equals(kind) ? R.string.create_critique_state_error
                        : R.string.create_critique_state_ready),
                TrequoTheme.TEXT_MUTED));
        TextView head = wholeWords(a.text(title, PremiumUi.TITLE_SP, MainActivity.NAVY, true));
        head.setTypeface(EditorialUi.display(a));
        critiqueCopy.addView(head);
        plaque.addView(galleryHead("create-closing-critique",
                "coach", critiqueCopy));
        plaque.addView(CreateStudiosUi.caption(a, detail));
        plaque.setContentDescription(title + ". " + detail);
        plaque.setFocusable(true);
        hideChildren(plaque);
        modelCritiqueBox.addView(plaque);
        settleDetail(plaque);
        if (retry != null) {
            modelCritiqueBox.addView(CreateStudiosUi.exhibitDoor(a,
                    a.getString(R.string.create_hub_try_again), "",
                    false, retry));
        }
    }

    void renderGameModelWorkflow() {
        JSONObject cycle = a.analyse.activeWorkflow();
        if (cycle == null) return;
        a.body.addView(CreateStudiosUi.roomHead(a, a.getString(R.string.create_hub_coaching_cycle)));
        LinearLayout cycleCopy = a.column(a);
        cycleCopy.addView(CreateStudiosUi.label(a, a.getString(R.string.create_hub_model_link), TrequoTheme.TEXT_MUTED));
        TextView cycleProblem = wholeWords(a.text(cycle.optString("problem"), TrequoTheme.TEXT_HEADING, TrequoTheme.TEXT, true));
        cycleProblem.setTypeface(EditorialUi.display(a));
        cycleProblem.setPadding(0, PremiumUi.dp(a, 4), 0, PremiumUi.dp(a, 8));
        cycleCopy.addView(cycleProblem);
        a.body.addView(galleryHead("create-closing-cycle-model",
                CreateBentoView.detailKind(cycle.optString("problem")),
                cycleCopy));
        a.analyse.renderCycleEvidence(cycle, 3);
        a.body.addView(CreateStudiosUi.caption(a, a.getString(R.string.create_hub_principle_caption)));
        // Visible phase index, no spinner (iteration 12): the
        // four phases of play stand in the room as plaque
        // rows, chosen state in words, same ids saved below.
        a.body.addView(CreateStudiosUi.label(a,
                a.getString(R.string.create_hub_phase),
                TrequoTheme.TEXT_MUTED));
        final String[] phaseLabels = {a.getString(R.string.create_hub_phase_build),
                a.getString(R.string.create_hub_phase_attack),
                a.getString(R.string.create_hub_phase_defence),
                a.getString(R.string.create_hub_phase_transitions)};
        final int[] phaseAt = {0};
        final LinearLayout phaseBox = a.column(a);
        a.body.addView(phaseBox);
        final Runnable[] phaseRefresh = new Runnable[1];
        phaseRefresh[0] = () -> {
            phaseBox.removeAllViews();
            LinearLayout choices = CreateStudiosUi.row(a);
            for (int i = 0; i < phaseLabels.length; i++) {
                final int at = i;
                // Iteration 23: each phase hangs its work by
                // place -- build-up, finishing, defending,
                // transition -- in both languages.
                choices.addView(CreateStudiosUi.choiceRow(a,
                        phaseLabels[i], at == phaseAt[0],
                        phaseLabels[i] + (at == phaseAt[0]
                                ? a.getString(R.string.create_ladder_selected) : ""),
                        CreateBentoView.phaseKind(at),
                        () -> { phaseAt[0] = at; phaseRefresh[0].run(); }));
            }
            phaseBox.addView(CreateStudiosUi.chipRail(a, choices));
        };
        phaseRefresh[0].run();
        EditText principle = a.edit(a.getString(R.string.create_field_principle));
        principle.setMinLines(3);
        a.body.addView(CreateStudiosUi.exhibitFieldPlate(a, 0,
                a.getString(R.string.create_hub_model_link), principle));
        a.body.addView(CreateStudiosUi.exhibitDoor(a, a.getString(R.string.create_door_save_principle), a.getString(R.string.create_door_save_principle_cap), true, () -> {
            String text = principle.getText().toString().trim();
            if (text.length() < 20) {
                a.toast(a.getString(R.string.create_hub_toast_principle_len));
                return;
            }
            JSONObject stages = cycle.optJSONObject("stages");
            if (stages == null || !stages.has("session")) {
                a.toast(a.getString(R.string.create_hub_toast_builder_first));
                return;
            }
            int position = phaseAt[0];
            String[] ids = {"build", "attack", "defence", "transitions"};
            String phaseId = ids[Math.max(0, Math.min(position, ids.length - 1))];
            GameModelStore model = GameModelStore.open(a.store);
            String existing = model.areaText(phaseId).trim();
            String updated = existing.isEmpty() ? text : existing + "\n" + text;
            try {
                JSONObject artifact = new JSONObject()
                        .put("phase", phaseLabels[Math.max(0, Math.min(position, phaseLabels.length - 1))])
                        .put("phaseId", phaseId)
                        .put("principle", text);
                model.putArea(phaseId, updated);
                a.analyse.saveWorkflowStage("gameModel", artifact);
                a.showPage("growth");
            } catch (JSONException e) {
                a.toastError(a.getString(R.string.create_hub_toast_principle_failed, e.getMessage()));
            }
        }));
    }

    String modelReport() {
        StringBuilder sb = new StringBuilder();
        for (GameModelRules.Area area : GameModelRules.AREAS) {
            String text = GameModelStore.peek(a.store).areaText(area.id).trim();
            if (!area.core && text.isEmpty()) continue; // optional areas appear only when written
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(area.label.toUpperCase(java.util.Locale.ROOT)).append("\n").append(text.isEmpty() ? "—" : text);
        }
        return sb.toString();
    }

    void printDocument(String title, String content) {
        try {
            PdfExporter.print(a, title, content);
        } catch (Exception e) {
            // Audit finding 2: plain language + retry, no raw exception, no Toast.
            DrillPreviewPicker.showExportFailure(a, () -> printDocument(title, content));
        }
    }

    void showModelConsistency() {
        a.body.addView(CreateStudiosUi.exhibitProseDrawer(a, openDrawers, "model-consistency",
                a.getString(R.string.create_hub_consistency), a.getString(R.string.create_door_check_cap), true,
                java.util.Arrays.asList(a.getString(R.string.create_hub_consistency_body),
                        GameModelRules.describe(GameModelRules.check(modelTexts())))));
    }}
