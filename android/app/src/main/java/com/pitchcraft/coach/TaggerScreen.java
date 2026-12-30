package com.pitchcraft.coach;

import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pitchcraft.coach.hub.EvidenceLabel;
import com.pitchcraft.coach.hub.MatchRef;
import com.pitchcraft.coach.hub.Tag;
import com.pitchcraft.coach.hub.TagKinds;
import com.pitchcraft.coach.hub.TagStore;
import com.pitchcraft.coach.hub.TaggerSession;

import java.util.Locale;

/**
 * Match-only tagger (page key "tagger"). The coach watches the match in the official provider's app and taps
 * events here against the timecode they read off that player. Nothing plays or is stored from video.
 * Every saved tag is the coach's own ("your tags"). Tap the pitch to place the next event (optional): the
 * default is the centre; placement stays where the coach put it (events cluster) until centred by hand.
 */
final class TaggerScreen {
    private static final String SOURCE_ID = "your-tags";
    private static final String EXPLAINER = "Watch in the official provider's app. Enter the time you see there, "
            + "then tap the event. Trequo does not play or store the video.";

    private final MainActivity a;
    private final TagStore tagStore;
    private TaggerSession session;

    private EditText competition;
    private EditText season;
    private EditText home;
    private EditText away;
    private EditText date;
    private EditText note;
    private TextView clock;
    private TextView status;
    private TextView placement;
    private TaggerPitchView pitch;
    private LinearLayout tagList;

    TaggerScreen(MainActivity activity) {
        this.a = activity;
        this.tagStore = new TagStore(new HubStorageAdapter(new StoreKeyValue(activity.store)));
    }

    void render() {
        a.body.removeAllViews();
        a.body.addView(PremiumUi.kickerHeadline(a, a.getString(R.string.uiux_tagger_title),
                "Tag the match you are watching", PremiumUi.HEADLINE_SP), blockParams(0));
        a.body.addView(PremiumUi.proseDrawer(a, "How this works", EXPLAINER), blockParams(PremiumUi.SPACE_16_DP));

        LinearLayout matchBox = plate();
        matchBox.addView(PremiumUi.kicker(a, "Match"));
        competition = field(matchBox, "Competition");
        season = field(matchBox, "Season, e.g. 2025/26");
        home = field(matchBox, "Home team");
        away = field(matchBox, "Away team");
        date = field(matchBox, "Date (yyyy-mm-dd)");
        matchBox.addView(TrequoUi.primaryButton(a, "Open match", this::openMatch), blockParams(PremiumUi.SPACE_8_DP));
        addBlock(matchBox);

        LinearLayout timeBox = plate();
        timeBox.addView(PremiumUi.kicker(a, "Timecode from the provider's app"));
        clock = TrequoUi.text(a, "00:00", PremiumUi.NUMERAL_SP, PremiumUi.GOLD, true);
        clock.setTypeface(EditorialUi.display(a));
        clock.setFontFeatureSettings("tnum");
        timeBox.addView(clock, blockParams(PremiumUi.SPACE_8_DP));
        LinearLayout nudges = row();
        nudges.addView(cell(TrequoUi.secondaryButton(a, "-10 s", () -> nudge(-10))));
        nudges.addView(cell(TrequoUi.secondaryButton(a, "-1 s", () -> nudge(-1))));
        nudges.addView(cell(TrequoUi.secondaryButton(a, "+1 s", () -> nudge(1))));
        nudges.addView(cell(TrequoUi.secondaryButton(a, "+10 s", () -> nudge(10))));
        timeBox.addView(nudges, blockParams(0));
        status = PremiumUi.caption(a, "Enter the match details, then open it.");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        timeBox.addView(status, blockParams(PremiumUi.SPACE_8_DP));
        addBlock(timeBox);

        LinearLayout pitchBox = plate();
        pitchBox.addView(PremiumUi.kicker(a, "Where it happened (optional)"));
        pitch = new TaggerPitchView(a);
        pitch.setOnPlaceListener((px, py) -> updatePlacement());
        pitchBox.addView(pitch, blockParams(PremiumUi.SPACE_8_DP));
        placement = PremiumUi.caption(a, "");
        pitchBox.addView(placement, blockParams(PremiumUi.SPACE_8_DP));
        pitchBox.addView(TrequoUi.secondaryButton(a, "Centre the next event", this::centrePitch),
                blockParams(PremiumUi.SPACE_4_DP));
        updatePlacement();
        addBlock(pitchBox);

        LinearLayout eventBox = plate();
        eventBox.addView(PremiumUi.kicker(a, "Event"));
        note = field(eventBox, "Note for the next tap (optional)");
        note.setFilters(new InputFilter[] {new InputFilter.LengthFilter(Tag.NOTE_MAX_CHARS)});
        for (int i = 0; i < TagKinds.ALL.size(); i += 2) {
            LinearLayout line = row();
            for (int j = i; j < Math.min(i + 2, TagKinds.ALL.size()); j++) {
                String kind = TagKinds.ALL.get(j);
                line.addView(cell(TrequoUi.secondaryButton(a, kindLabel(kind), () -> tap(kind))));
            }
            eventBox.addView(line, blockParams(0));
        }
        eventBox.addView(TrequoUi.secondaryButton(a, "Undo", this::undo), blockParams(PremiumUi.SPACE_4_DP));
        addBlock(eventBox);

        LinearLayout tagsBox = plate();
        tagsBox.addView(PremiumUi.kicker(a, "Your tags"));
        tagList = new LinearLayout(a);
        tagList.setOrientation(LinearLayout.VERTICAL);
        tagsBox.addView(tagList, blockParams(PremiumUi.SPACE_8_DP));
        addBlock(tagsBox);
        refreshTags();

        a.body.addView(TrequoUi.secondaryButton(a, "Back to Data & clips", () -> a.showPageBack("matchlab")),
                blockParams(PremiumUi.SPACE_16_DP));
    }

    private void openMatch() {
        try {
            MatchRef match = new MatchRef(SOURCE_ID, text(competition), text(season),
                    text(date), text(home), text(away));
            session = new TaggerSession(match);
            session.restore(tagStore.load(match));
            status(EvidenceLabel.YOUR_TAGS.display() + " · " + session.size() + " saved for this match");
            clock.setText(formatClock(session.seconds()));
            refreshTags();
        } catch (IllegalArgumentException e) {
            status("Check the match details: " + e.getMessage());
        }
    }

    private void nudge(double delta) {
        if (session == null) {
            status("Open a match first.");
            return;
        }
        session.nudge(delta);
        clock.setText(formatClock(session.seconds()));
    }

    private void tap(String kind) {
        if (session == null) {
            status("Open a match first.");
            return;
        }
        session.tap(kind, pitch.x(), pitch.y(), text(note));
        note.setText("");
        // F-27: keep the placement for the next event; "Centre" resets by hand.
        updatePlacement();
        save();
    }

    private void undo() {
        if (session == null) {
            return;
        }
        if (session.undo()) {
            save();
        } else {
            status("Nothing to undo.");
        }
    }

    private void centrePitch() {
        pitch.reset();
        updatePlacement();
    }

    private void updatePlacement() {
        if (placement != null) {
            placement.setText(placement.getContext().getString(R.string.lint_b_next_event,
                    TaggerPitchMath.describe(pitch.x(), pitch.y())));
        }
    }

    private void save() {
        try {
            tagStore.save(session.match(), session.snapshot());
            status("Saved · " + session.size() + " tags · " + EvidenceLabel.YOUR_TAGS.display());
        } catch (IllegalArgumentException e) {
            status("Not saved: " + e.getMessage());
        }
        refreshTags();
    }

    private void refreshTags() {
        if (tagList == null) {
            return;
        }
        tagList.removeAllViews();
        if (session == null) {
            return;
        }
        if (session.snapshot().isEmpty()) {
            tagList.addView(TrequoUi.stateCard(a, "empty", "No tags yet",
                    "Watch in the provider app, enter the time you see, "
                            + "then tap the event. Your tags land here.",
                    null, null), blockParams(PremiumUi.SPACE_4_DP));
        }
        for (Tag tag : session.snapshot()) {
            String line = formatClock(tag.seconds()) + "  " + kindLabel(tag.kind())
                    + (tag.note().isEmpty() ? "" : "  " + tag.note());
            tagList.addView(PremiumUi.caption(a, line), blockParams(PremiumUi.SPACE_4_DP));
        }
    }

    private void status(String message) {
        if (status != null) {
            status.setText(message);
        }
    }

    private static String kindLabel(String kind) {
        String spaced = kind.replace('-', ' ');
        return spaced.substring(0, 1).toUpperCase(Locale.ROOT) + spaced.substring(1);
    }

    private static String formatClock(double seconds) {
        long total = (long) Math.floor(seconds);
        return String.format(Locale.ROOT, "%02d:%02d", total / 60, total % 60);
    }

    private static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    /** A plate from the premium kit. The caller fills it, then adds it with {@link #addBlock}. */
    private LinearLayout plate() {
        return PremiumUi.plateLayout(a);
    }

    private EditText field(LinearLayout parent, String hint) {
        EditText field = new EditText(a);
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setTextColor(PremiumUi.TEXT);
        field.setHintTextColor(PremiumUi.TEXT_MUTED);
        field.setTextSize(PremiumUi.TYPE_BODY_SP);
        field.setMinHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
        field.setBackground(TrequoUi.fieldBackground(a, PremiumUi.FIELD_FILL, PremiumUi.FIELD_BORDER));
        int pad = PremiumUi.dp(a, PremiumUi.SPACE_12_DP);
        field.setPadding(pad, pad, pad, pad);
        parent.addView(field, blockParams(PremiumUi.SPACE_8_DP));
        return field;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    /** Equal-width cell in a row. The margins keep 8 dp between adjacent touch targets. */
    private View cell(View button) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        int gap = PremiumUi.dp(a, PremiumUi.SPACE_4_DP);
        p.setMargins(gap, gap, gap, gap);
        button.setLayoutParams(p);
        return button;
    }

    private void addBlock(View view) {
        a.body.addView(view, blockParams(PremiumUi.SPACE_16_DP));
    }

    private LinearLayout.LayoutParams blockParams(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = PremiumUi.dp(a, topDp);
        return p;
    }
}
