package com.pitchcraft.coach;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Session journey map (lesson -> match -> decision -> debrief),
 * extracted from CreateHub in the CI-1135 god-file debt paydown.
 * Gold marks the next step; a stop is done when its part exists.
 */
final class CreateJourneyMap {
    private final MainActivity a;

    CreateJourneyMap(MainActivity activity) {
        this.a = activity;
    }


    /** The day's journey: lesson → match → decision → debrief, one connected
     *  path with the user's position shown. Gold = the next step. A stop is
     *  done when its part exists; empty parts are added later, here.
     *  The lesson link is set when Heute opens the session (Lane A contract,
     *  CONTRACT.md); the decision is the lesson's stored answer. */
    LinearLayout journeyMap() {
        String lessonId = a.store.get("session.lessonId", "");
        String matchRef = a.store.get("session.matchRef", "");
        String decision = lessonId.isEmpty() ? "" : a.store.get("answer." + lessonId, "");
        String debrief = a.store.get("session.debrief", "");
        boolean lessonDone = !lessonId.isEmpty();
        boolean matchDone = !matchRef.trim().isEmpty();
        boolean decisionDone = !decision.trim().isEmpty();
        boolean debriefDone = !debrief.trim().isEmpty();
        int next = !lessonDone ? 0 : !matchDone ? 1 : !decisionDone ? 2 : !debriefDone ? 3 : -1;
        boolean[] done = {lessonDone, matchDone, decisionDone, debriefDone};
        String[] labels = {a.getString(R.string.create_hub_journey_lesson), a.getString(R.string.create_hub_journey_match), a.getString(R.string.create_hub_journey_decision), a.getString(R.string.create_hub_journey_debrief)};

        LinearLayout map = a.column(a);
        // One index per room (iteration 11): the route plate
        // listed all four stops, then four stop plates repeated
        // every label + state -- the same index twice, half the
        // room spent before any work. The stops themselves are
        // now the numbered index; one progress plaque above them
        // says where the coach stands and what is next, in words.
        int doneCount = 0;
        for (boolean d : done) if (d) doneCount++;
        LinearLayout progressPlaque = CreateStudiosUi.plate(a, false);
        progressPlaque.setTag("create-journey-progress");
        // Iteration 22: the day path hangs as a work -- four
        // stops in their real stored states beside the wall
        // label; the journey room was the session page's last
        // text-only index.
        LinearLayout progressHead = CreateStudiosUi.row(a);
        progressHead.setGravity(android.view.Gravity.TOP);
        progressHead.addView(CreateBentoView.cataloguePainting(a,
                "create-journey-work", "journey",
                CreateBentoView.journeyStates(done, next)));
        LinearLayout progressCopy = a.column(a);
        progressCopy.addView(CreateStudiosUi.label(a,
                a.getResources().getQuantityString(
                        R.plurals.create_journey_progress, 4, doneCount, 4),
                TrequoTheme.TEXT_MUTED));
        TextView nextLine = TrequoUi.text(a, next >= 0
                        ? a.getString(R.string.create_journey_next_stop, labels[next])
                        : a.getString(R.string.create_journey_complete),
                PremiumUi.TITLE_SP, TrequoTheme.TEXT, true);
        nextLine.setTypeface(EditorialUi.display(a));
        nextLine.setSingleLine(false);
        nextLine.setEllipsize(null);
        nextLine.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        progressCopy.addView(nextLine);
        progressHead.addView(progressCopy,
                new LinearLayout.LayoutParams(0, -2, 1));
        progressPlaque.addView(progressHead);
        progressPlaque.setFocusable(true);
        StringBuilder spoken = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i > 0) spoken.append(", ");
            spoken.append(labels[i]).append(a.getString(done[i]
                    ? R.string.create_journey_done_suffix
                    : i == next ? R.string.create_journey_next_suffix
                    : R.string.create_journey_upcoming_suffix));
        }
        progressPlaque.setContentDescription(spoken + ". "
                + a.getResources().getQuantityString(
                        R.plurals.create_journey_progress, 4, doneCount, 4)
                + ". " + (next >= 0
                        ? a.getString(R.string.create_journey_next_stop, labels[next])
                        : a.getString(R.string.create_journey_complete)));
        for (int i = 0; i < progressPlaque.getChildCount(); i++) {
            progressPlaque.getChildAt(i).setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        map.addView(progressPlaque);

        // Stop bodies: status one-liners + the fields/actions themselves.
        if (lessonDone) {
            final String id = lessonId;
            map.addView(journeyStop(0, SessionIcons.Kind.LESSON, a.getString(R.string.create_hub_journey_lesson), a.getString(R.string.create_journey_lesson_status, lessonId), true, next == 0,
                    iconAction(SessionIcons.Kind.NEXT, a.getString(R.string.create_journey_open_lesson), () -> { a.learn.openLesson(id, 0); })));
        } else {
            map.addView(journeyStop(0, SessionIcons.Kind.LESSON, a.getString(R.string.create_hub_journey_lesson), a.getString(R.string.create_journey_no_lesson), false, next == 0,
                    iconAction(SessionIcons.Kind.LINK, a.getString(R.string.create_journey_open_learn), () -> a.showPage("learn"))));
        }
        EditText matchField = a.edit(a.getString(R.string.create_field_match_hint));
        matchField.setText(matchRef);
        matchField.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("session.matchRef", value)));
        map.addView(journeyStop(1, SessionIcons.Kind.MATCH, a.getString(R.string.create_hub_journey_match), null, matchDone, next == 1, matchField));
        if (decisionDone) {
            final String id = lessonId;
            map.addView(journeyStop(2, SessionIcons.Kind.DECISION, a.getString(R.string.create_hub_journey_decision), decision.trim(), true, next == 2,
                    iconAction(SessionIcons.Kind.NEXT, a.getString(R.string.create_journey_review_decision), () -> { a.learn.openLesson(id, 1); })));
        } else {
            final String id = lessonId;
            map.addView(journeyStop(2, SessionIcons.Kind.DECISION, a.getString(R.string.create_hub_journey_decision),
                    lessonId.isEmpty() ? a.getString(R.string.create_journey_link_first) : a.getString(R.string.create_journey_no_decision), false, next == 2,
                    lessonId.isEmpty() ? null : iconAction(SessionIcons.Kind.NEXT, a.getString(R.string.create_journey_go_decision), () -> { a.learn.openLesson(id, 1); })));
        }
        EditText debriefField = a.edit(a.getString(R.string.create_field_debrief_hint));
        debriefField.setText(debrief);
        debriefField.addTextChangedListener(new MainActivity.SimpleTextWatcher(value -> a.store.put("session.debrief", value)));
        map.addView(journeyStop(3, SessionIcons.Kind.DEBRIEF, a.getString(R.string.create_hub_journey_debrief), null, debriefDone, next == 3, debriefField));
        // Complete stands on the progress plaque above; no second done plate.
        return map;
    }

    /** One stop on the journey: a disc (done / next / upcoming), the label,
     *  and the stop's body — a status line, an action icon, or a field. */
    private LinearLayout journeyStop(int index, SessionIcons.Kind kind, String label, String status, boolean done, boolean isNext, View body) {
        LinearLayout plate = CreateStudiosUi.plate(a, isNext);
        // Serif stop name + state in words, no 56dp icon disc
        // stealing the copy column (iteration 8); the field
        // below stands full-width and labelled, not hint-only
        // in the disc's shadow.
        LinearLayout copy = a.column(a);
        // Numbered stop: the stop plates are the one index now.
        copy.addView(CreateStudiosUi.label(a,
                CreateStudiosUi.numeral(index), TrequoTheme.TEXT_MUTED));
        TextView head = TrequoUi.text(a, label, PremiumUi.TITLE_SP,
                isNext ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED, true);
        head.setTypeface(EditorialUi.display(a));
        head.setSingleLine(false);
        head.setEllipsize(null);
        head.setHyphenationFrequency(
                android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        copy.addView(head);
        copy.addView(CreateStudiosUi.label(a,
                a.getString(done ? R.string.create_state_done
                        : isNext ? R.string.create_state_next
                        : R.string.create_state_upcoming),
                TrequoTheme.TEXT_MUTED));
        if (status != null) copy.addView(CreateStudiosUi.caption(a, status));
        // Iteration 22: each stop hangs its own work beside
        // its wall label; field/action stay full-width below.
        LinearLayout headRow = CreateStudiosUi.row(a);
        headRow.setGravity(android.view.Gravity.TOP);
        headRow.addView(CreateBentoView.cataloguePainting(a,
                "create-journey-work-" + index,
                CreateBentoView.journeyStopKind(index), null));
        headRow.addView(copy,
                new LinearLayout.LayoutParams(0, -2, 1));
        plate.addView(headRow);
        if (body instanceof EditText) {
            EditText field = (EditText) body;
            if (field.getId() == View.NO_ID) {
                field.setId(View.generateViewId());
            }
            head.setLabelFor(field.getId());
            field.setMinHeight(PremiumUi.dp(a, 56));
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
            fp.topMargin = PremiumUi.dp(a, 10);
            plate.addView(field, fp);
        }
        // Action is a full-width plaque row under the stop's
        // copy, not a tile stealing the right column at 320dp.
        if (body != null && !(body instanceof EditText)) plate.addView(body);
        // Head + state + status speak once as the stop; the
        // field/action below keeps its own stop.
        copy.setContentDescription(label
                + a.getString(done ? R.string.create_journey_done_suffix
                        : isNext ? R.string.create_journey_next_suffix
                        : R.string.create_journey_upcoming_suffix)
                + (status == null || status.isEmpty() ? "" : ". " + status));
        copy.setFocusable(true);
        for (int i = 0; i < copy.getChildCount(); i++) {
            View child = copy.getChildAt(i);
            if (!(child instanceof EditText)) {
                child.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            }
        }
        return plate;
    }

    /** Route disc diameter: 56dp at the design width, shrinking to fit its
     *  weighted stop (4 stops + 3 half-weight threads = 5.5 shares of the
     *  plate content) so discs never overlap neighbours at 320dp. */
    static int routeDiscDp(int widthDp) {
        if (widthDp <= 0) return 56;
        int stopDp = Math.round((widthDp - 88) / 5.5f);
        return Math.max(36, Math.min(56, stopDp - 3));
    }

    /** Icon-first block action: the meaning is the icon; the spoken label
     *  carries the words. 48dp, minimum. */
    private LinearLayout iconAction(SessionIcons.Kind kind, String description, Runnable run) {
        // Whole phrase as the plaque title: the first-word tile
        // label ("Open") said nothing on the surface.
        return CreateStudiosUi.exhibitIconAction(a, kind, description, description, run);
    }

}
