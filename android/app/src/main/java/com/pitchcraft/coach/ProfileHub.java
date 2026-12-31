package com.pitchcraft.coach;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
/**
 * Profile hub, extracted unchanged in behaviour from MainActivity (Trequo lane B, Instinct, 2026-11-26).
 * Implemented, not verified: nothing was compiled or run. State fields and shared UI helpers stay on MainActivity (reached via {@code a}).
 */
final class ProfileHub {
    private final MainActivity a;
    ProfileHub(MainActivity activity) {
        this.a = activity;
        this.syncSection = new ProfileSyncSection(activity);
        this.notebookSection = new ProfileNotebookSection(activity);
        this.coachSection = new ProfileCoachSection(activity);
    }
    // One trusted-source check at a time, so a double-tap cannot stack
    // dialogs. (The sync gate moved with the sync section, Phase 6 split.)
    private final SubmitGuard.Gate sourceGate = new SubmitGuard.Gate();
    // Phase 6 god-file split: sync/notebook/coach sections live in their
    // own classes; delegates below keep every existing call site unchanged.
    private final ProfileSyncSection syncSection;
    private final ProfileNotebookSection notebookSection;
    private final ProfileCoachSection coachSection;
    // Profile3 deep exhibit: plates below Exhibit 02 number from
    // 03 in render order; reset at the top of renderProfile so a
    // re-render never renumbers rooms mid-scroll.
    private int deepPlate = ProfileDeepExhibit.FIRST_PLATE;

    /** Profile5: deep rooms speak the room's language. Plate
     *  titles come from the pure ProfileDeepExhibit EN/DE table;
     *  no hard-coded English plate under a German Exhibit 02. */
    private boolean german() {
        return AppLanguage.german(a);
    }

    private String plate(String key) {
        return ProfileDeepExhibit.plateLabel(key, german());
    }

    private String lab(String en, String de) {
        return ProfileDeepExhibit.label(en, de, german());
    }

    /** Profile22: room width for stepped door titles. */
    private int widthDp() {
        return Math.round(a.getResources().getDisplayMetrics()
                .widthPixels
                / a.getResources().getDisplayMetrics().density);
    }

    private float fontScale() {
        return a.getResources().getConfiguration().fontScale;
    }

    /** Exhibit plate head for a deep room: hairline, muted numeral, headline title. No card, no gold. */
    private LinearLayout exhibitPlate(String label) {
        return exhibitPlate(label, false);
    }

    private LinearLayout exhibitPlate(String label, boolean subPlate) {
        LinearLayout plate = a.column(a);
        plate.setTag("profile-deep-plate");
        plate.setPadding(0, PremiumUi.dp(a, subPlate ? 28 : 40), 0, PremiumUi.dp(a, 16));
        plate.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 16), 0, 0);
        TextView numeral = TrequoUi.text(a, ProfileDeepExhibit.plateNumeral(deepPlate++), ProfileDeepExhibit.recordSp(fontScale()), ProfileHubArt.labelInk(), true);
        numeral.setTypeface(TrequoType.monoMedium(a));
        numeral.setTag("profile-deep-plate-numeral");
        row.addView(numeral, new LinearLayout.LayoutParams(
                PremiumUi.dp(a, ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
        int widthDp = Math.round(a.getResources().getDisplayMetrics().widthPixels
                / a.getResources().getDisplayMetrics().density);
        float plateScale = a.getResources().getConfiguration().fontScale;
        int titleSp = ProfileDeepExhibit.plateTitleSp(
                widthDp, subPlate, plateScale);
        TextView title = TrequoUi.text(a, label,
                titleSp, TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(title, titleSp);
        title.setTag("profile-deep-plate-title");
        TrequoA11y.heading(title);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        plate.addView(row);
        return plate;
    }

    /** Plaque action row: headline title, quiet caption, muted arrow, hairline above. Replaces card-buttons. */
    private View plaqueAction(String title, String caption, Runnable action) {
        LinearLayout wrap = a.column(a);
        wrap.addView(AnalyseHubArt.rule(a));
        LinearLayout row = a.row(a);
        row.setTag("profile-plaque-action");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        float scale = a.getResources().getConfiguration().fontScale;
        row.setMinimumHeight(PremiumUi.dp(a, ProfileDeepExhibit.plaqueRowDp(scale)));
        LinearLayout words = a.column(a);
        TextView t = TrequoUi.text(a, title,
                ProfileDeepExhibit.doorTitleSp(20, widthDp(),
                        fontScale()), TrequoTheme.TEXT, true);
        t.setTypeface(TrequoType.headline(a));
        // Profile18: the door is one TalkBack stop; its words
        // and arrow never speak as fragments beside it.
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(t);
        if (caption != null && !caption.isEmpty()) {
            TextView cap = EditorialUi.italic(a, caption, ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
            cap.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
            cap.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            words.addView(cap);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        TextView go = TrequoUi.text(a, "\u2192",
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        go.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        go.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        row.addView(go, new LinearLayout.LayoutParams(-2, -2));
        row.setClickable(true);
        TrequoA11y.buttonRole(row);
        row.setFocusable(true);
        row.setContentDescription(caption == null || caption.isEmpty()
                ? title : title + ". " + caption);
        row.setOnClickListener(v -> action.run());
        wrap.addView(row);
        return wrap;
    }

    /** Unboxed plaque body: hairline above, lines on the room ground. Replaces a.card(). */
    private LinearLayout plaqueBody() {
        LinearLayout body = a.column(a);
        body.setTag("profile-plaque-body");
        body.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 12));
        return body;
    }

    /** Plaque fold door (profile14): serif title, italic
     *  summary + visible state word, quiet glyph, hairline
     *  above, content closed by default below. Replaces the
     *  DashboardVisualDrawer accent label + chevron + English
     *  "Show detail" spoken label. The door row itself is the
     *  one clickable stop (evidence-index rows tap this door
     *  row, never the content, so reading an open studio
     *  cannot close it); callers keep
     *  their dashboard-*-drawer tag on the returned root and
     *  the content keeps dashboard-drawer-content. */
    private View plaqueDrawer(String title, String summary, View content) {
        return plaqueDrawer(title, summary, content,
                "profile-plaque-drawer-door");
    }

    private View plaqueDrawer(String title, String summary, View content,
            String doorTag) {
        final boolean german = german();
        LinearLayout box = a.column(a);
        box.addView(AnalyseHubArt.rule(a));
        LinearLayout door = a.row(a);
        door.setTag(doorTag);
        door.setGravity(Gravity.CENTER_VERTICAL);
        door.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        float scale = a.getResources().getConfiguration().fontScale;
        door.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.plaqueRowDp(scale)));
        LinearLayout words = a.column(a);
        int doorSp = ProfileDeepExhibit.doorTitleSp(24,
                widthDp(), fontScale());
        TextView t = TrequoUi.text(a, title, doorSp,
                TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(t, doorSp);
        t.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(t);
        final TextView caption = EditorialUi.italic(a,
                ProfileDeepExhibit.drawerCaption(summary, false, german), ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
        caption.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        caption.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(caption);
        door.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView glyph = TrequoUi.text(a,
                ProfileDeepExhibit.foldGlyph(false),
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        glyph.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        glyph.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        door.addView(glyph, new LinearLayout.LayoutParams(-2, -2));
        box.addView(door);
        if (content != null) {
            content.setTag("dashboard-drawer-content");
            content.setVisibility(View.GONE);
            box.addView(content, new LinearLayout.LayoutParams(-1, -2));
        }
        door.setClickable(true);
        TrequoA11y.buttonRole(door);
        door.setFocusable(true);
        door.setContentDescription(ProfileDeepExhibit
                .drawerSpoken(title, summary, false, german));
        View.OnClickListener toggle = v -> {
            boolean open = content != null
                    && content.getVisibility() != View.VISIBLE;
            if (content != null) {
                content.animate().cancel();
                content.setVisibility(open ? View.VISIBLE : View.GONE);
                if (open) {
                    // Profile21: the room rises into place --
                    // movement with the fade, ease-out, end
                    // state exact so stills judge unmoved.
                    content.setAlpha(0f);
                    content.setTranslationY(PremiumUi.dp(a,
                            ProfileExhibitGeometry.DRAWER_RISE_DP));
                    content.animate().alpha(1f).translationY(0f)
                            .setDuration(ProfileExhibitGeometry
                                    .DRAWER_SETTLE_MS)
                            .setInterpolator(
                                    new android.view.animation
                                            .DecelerateInterpolator())
                            .start();
                } else {
                    content.setAlpha(1f);
                    content.setTranslationY(0f);
                }
            }
            caption.setText(ProfileDeepExhibit
                    .drawerCaption(summary, open, german));
            glyph.setText(ProfileDeepExhibit.foldGlyph(open));
            door.setContentDescription(ProfileDeepExhibit
                    .drawerSpoken(title, summary, open, german));
        };
        door.setOnClickListener(toggle);
        return box;
    }

    /** Plaque disclosure (profile15): a stored record behind
     *  a plaque fold door, replacing the shared addDisclosure
     *  chrome. Serif title, italic summary from the record's
     *  own first line, visible state word, quiet glyph,
     *  hairline; the body reads as numbered plaque lines,
     *  paragraph by paragraph, whole and closed by default.
     *  The door carries its own tag so the five profile14
     *  drawer doors stay countable as five. No box, no
     *  chevron pair, no gold. */
    private View plaqueDisclosure(String title, String bodyText) {
        LinearLayout body = plaqueBody();
        String[] paragraphs =
                ProfileDeepExhibit.disclosureParagraphs(bodyText);
        if (paragraphs.length == 0) {
            body.addView(evidenceRow(1,
                    ProfileDeepExhibit.disclosureSummary(
                            bodyText, german())));
        } else {
            for (int i = 0; i < paragraphs.length; i++) {
                body.addView(evidenceRow(i + 1, paragraphs[i]));
            }
        }
        View door = plaqueDrawer(title,
                ProfileDeepExhibit.disclosureSummary(bodyText, german()),
                body, "profile-plaque-disclosure-door");
        door.setTag("profile-plaque-disclosure");
        return door;
    }

    /** Numbered evidence line on the plaque: muted numeral, italic record line, hairline below. */
    private View evidenceRow(int index, String line) {
        LinearLayout wrap = a.column(a);
        LinearLayout row = a.row(a);
        row.setTag("profile-evidence-row");
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        float scale = a.getResources().getConfiguration().fontScale;
        row.setMinimumHeight(PremiumUi.dp(a, ProfileDeepExhibit.evidenceRowDp(scale)));
        TextView numeral = TrequoUi.text(a, String.format(Locale.ROOT, "%02d", index), ProfileDeepExhibit.captionSp(fontScale()), ProfileHubArt.labelInk(), true);
        numeral.setTypeface(TrequoType.monoMedium(a));
        row.addView(numeral, new LinearLayout.LayoutParams(
                PremiumUi.dp(a, ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
        TextView text = EditorialUi.italic(a, line, ProfileDeepExhibit.bodySp(fontScale()), TrequoTheme.TEXT);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        wrap.addView(row);
        wrap.addView(AnalyseHubArt.rule(a));
        return wrap;
    }


    /** Plaque note (profile16): the footnote joins the room --
     *  italic plaque line on the ground, never 12sp small-sans
     *  under an exhibit plate. Same words, readable at XL. */
    private View plaqueNote(String text) {
        LinearLayout wrap = a.column(a);
        wrap.setTag("profile-plaque-note");
        wrap.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 12));
        TextView note = EditorialUi.italic(a, text, ProfileDeepExhibit.captionSp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        wrap.addView(note);
        return wrap;
    }

    /** Plaque caption (profile17): proof/licence captions join
     *  the room -- italic plaque line, never TEXT_CAPTION
     *  small-sans under a plate. Same words, readable at XL. */
    private TextView plaqueCaption(String text, int color) {
        TextView cap = EditorialUi.italic(a, text, ProfileDeepExhibit.captionSp(fontScale()), color);
        cap.setTag("profile-plaque-caption");
        cap.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        return cap;
    }

    /** Plaque live status (profile17): source/cycle status is
     *  an italic plaque line and a live region, never 13sp. */
    private TextView plaqueLiveStatus() {
        TextView status = TrequoA11y.liveRegion(
                EditorialUi.italic(a, "", ProfileDeepExhibit.captionSp(fontScale()),
                        TrequoTheme.TEXT_SECONDARY));
        status.setTag("profile-plaque-status");
        status.setPadding(0, PremiumUi.dp(a, 8), 0,
                PremiumUi.dp(a, 8));
        return status;
    }

    /** Plaque empty room (profile17): an empty proof/practice
     *  room stands in the exhibit -- serif title, italic body,
     *  one plaque door to the next step -- replacing the shared
     *  GuidedUx empty card. Words are the same string
     *  resources (EN+DE by locale); no card, no gold. */
    private View plaqueEmpty(int titleRes, int bodyRes,
            int actionRes, Runnable action) {
        LinearLayout room = plaqueBody();
        room.setTag("profile-plaque-empty");
        int emptySp = ProfileDeepExhibit.doorTitleSp(24,
                widthDp(), fontScale());
        TextView title = TrequoUi.text(a, a.getString(titleRes),
                emptySp, TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(title, emptySp);
        TrequoA11y.heading(title);
        room.addView(title);
        TextView body = EditorialUi.italic(a,
                a.getString(bodyRes), ProfileDeepExhibit.bodySp(fontScale()),
                TrequoTheme.TEXT_SECONDARY);
        body.setPadding(0, PremiumUi.dp(a, 8), 0,
                PremiumUi.dp(a, 8));
        room.addView(body);
        room.addView(plaqueAction(a.getString(actionRes), "",
                action));
        return room;
    }

    /** Plaque edit (profile16): a stored-record field under a
     *  serif label, hairline above, one spoken label on the
     *  field itself. The shared a.edit field is unchanged;
     *  only its Profile mounting joins the exhibit grammar.
     *  Returns the field so callers keep their read/write. */
    private EditText addPlaqueEdit(LinearLayout parent,
            String label, String hint) {
        LinearLayout wrap = a.column(a);
        wrap.setTag("profile-plaque-edit");
        wrap.addView(AnalyseHubArt.rule(a));
        TextView head = TrequoUi.text(a, label,
                ProfileDeepExhibit.doorTitleSp(
                        ProfileDeepExhibit.PLAQUE_EDIT_LABEL_SP,
                        widthDp(),
                        fontScale()), TrequoTheme.TEXT, true);
        head.setTypeface(TrequoType.headline(a));
        head.setPadding(0, PremiumUi.dp(a, 12), 0,
                PremiumUi.dp(a, 4));
        head.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wrap.addView(head);
        EditText field = a.edit(hint);
        field.setContentDescription(label);
        field.setMinimumHeight(PremiumUi.dp(a,
                ProfileDeepExhibit.PLAQUE_EDIT_MIN_DP));
        wrap.addView(field);
        parent.addView(wrap);
        return field;
    }

    /** Section isolation (profile16, hardened profile18):
     *  one room that cannot build -- stubbed asset, unreadable
     *  store, missing record, missing class -- must not blank
     *  the whole family behind the route error card (train62
     *  mirror frame; error-card fragility residual). The
     *  failed room's partial views are removed, its plate
     *  numeral is handed back, and an honest unavailable
     *  plaque stands in its place EN+DE as one spoken stop;
     *  every other room renders. The fallback itself is
     *  guarded: if the plaque cannot build either, a bare
     *  line in the room's language stands instead, so the
     *  guard can never escalate into the error card it exists
     *  to prevent. Sub-rooms pass backDoor so a failed room
     *  still offers the way back to the file. The failure is
     *  logged with its section key, never swallowed. */
    private void guardSection(String key, Runnable build) {
        guardSection(key, build, false);
    }

    private void guardSection(String key, Runnable build,
            boolean backDoor) {
        int mark = a.body.getChildCount();
        int plateMark = deepPlate;
        try {
            build.run();
        } catch (RuntimeException | LinkageError failure) {
            android.util.Log.e("Trequo",
                    "Profile section failed: " + key, failure);
            while (a.body.getChildCount() > mark) {
                a.body.removeViewAt(mark);
            }
            deepPlate = plateMark;
            try {
                if (backDoor) {
                    a.body.addView(plaqueAction(
                            lab("\u2190 Profile",
                                    "\u2190 Profil"),
                            lab("Back to your file",
                                    "Zur\u00FCck zu deiner Akte"),
                            () -> a.showPageBack("profile")));
                }
                LinearLayout room = a.column(a);
                room.setTag("profile-section-unavailable");
                room.setFocusable(true);
                room.setContentDescription(ProfileDeepExhibit
                        .unavailableSpoken(german()));
                room.addView(exhibitPlate(ProfileDeepExhibit
                        .sectionUnavailableTitle(german())));
                room.addView(plaqueNote(ProfileDeepExhibit
                        .sectionUnavailableLine(german())));
                a.body.addView(room);
            } catch (RuntimeException | LinkageError fallback) {
                android.util.Log.e("Trequo",
                        "Profile fallback failed: " + key,
                        fallback);
                TextView bare = new TextView(a);
                bare.setTag("profile-section-unavailable");
                bare.setText(ProfileDeepExhibit
                        .unavailableSpoken(german()));
                bare.setTextSize(ProfileDeepExhibit
                        .bodySp(fontScale()));
                bare.setFocusable(true);
                a.body.addView(bare);
            }
        }
    }

    void renderPlayers() {
        a.body.removeAllViews();
        // Profile7: the Players sub-room joins the exhibit
        // grammar -- numbered plate head and a plaque back
        // door, not the old button + title chrome. Route and
        // doors below are unchanged.
        deepPlate = ProfileDeepExhibit.FIRST_PLATE;
        a.body.addView(plaqueAction(lab("\u2190 Profile", "\u2190 Profil"),
                lab("Back to your file", "Zur\u00FCck zu deiner Akte"),
                () -> a.showPageBack("profile")));
        a.body.addView(exhibitPlate(plate("my-team")));
        // Clarity fold: squad, tactics, season and decisions are the four doors
        // of My team — one home per job, no duplicated entries elsewhere.
        LinearLayout doors = a.column(a);
        doors.setTag("profile-players-doors");
        // Profile16: the four My-team doors join the plaque
        // index (serif title, italic caption, hairline, 72dp
        // floor, one spoken stop) -- the slimEntry accent-rule
        // row with its gold Today rule was the last old-menu
        // grammar in the family. Titles, captions and routes
        // are exactly the old doors'; gold stays once.
        // Squad is this page's own content below, so its door scrolls there instead of
        // re-opening the page it already sits on.
        View[] squadHolder = new View[1];
        doors.addView(plaqueAction(lab("Squad", "Kader"),
                lab("My team \u00B7 Squad \u00B7 Players, development, welfare", "Meine Mannschaft \u00B7 Kader \u00B7 Spieler, Entwicklung, Wohlergehen"), () -> {
                    if (a.pageScroll != null && squadHolder[0] != null) a.pageScroll.post(() -> a.pageScroll.smoothScrollTo(0, squadHolder[0].getTop()));
                }));
        doors.addView(plaqueAction(lab("Tactics", "Taktik"),
                lab("My team \u00B7 Tactics \u00B7 Shape and principles in play", "Meine Mannschaft \u00B7 Taktik \u00B7 Formation und Prinzipien im Spiel"), () -> a.showPage("model")));
        doors.addView(plaqueAction(lab("Season", "Saison"),
                lab("My team \u00B7 Season \u00B7 Fixtures and the coaching cycle", "Meine Mannschaft \u00B7 Saison \u00B7 Spiele und der Coaching-Zyklus"), () -> a.showPage("study")));
        doors.addView(plaqueAction(lab("Decisions", "Entscheidungen"),
                lab("My team \u00B7 Decisions \u00B7 Today's decision, then GameLab", "Meine Mannschaft \u00B7 Entscheidungen \u00B7 Die Entscheidung von heute, dann GameLab"), () -> a.showPage("decide")));
        // Heute link: the date greeting carries today's decision straight into
        // the Decide flow — one tap from the front door, no second door.
        if (decisionDueToday()) {
            doors.addView(plaqueAction(lab("Today", "Heute"),
                    lab("Today \u00B7 Today's decision \u00B7 Open the Decide flow", "Heute \u00B7 Die Entscheidung von heute \u00B7 Den Entscheidungs-Ablauf \u00F6ffnen"), () -> a.showPage("decide")));
        }
        a.body.addView(doors);
        // Profile18: squad + upgrade panels are guarded rooms;
        // either failing stands as an unavailable plaque, the
        // doors above stay open (error-card fragility).
        guardSection("players-squad", () -> {
            squadHolder[0] = PlayerDevelopmentView.create(a);
            a.body.addView(squadHolder[0]);
        });
        // Upgrade lanes (15 Dec 2026): season decision + rest defence, PremiumUi only.
        guardSection("players-upgrade",
                () -> a.body.addView(UpgradePanels.myTeam(a)));
    }

    /** True when the decision trainer still has an unanswered scenario today. */
    private boolean decisionDueToday() {
        try {
            JSONObject s = new JSONObject(a.store.get(DecisionEngine.KEY, "{}"));
            return s.optJSONArray("attempts") == null || s.optJSONArray("attempts").length() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    void renderProfile() {
        deepPlate = ProfileDeepExhibit.FIRST_PLATE;
        ProfileEvidence.Summary summary;
        try {
            summary = ProfileEvidence.compute(a.curriculum.tracks(), new StoreKeyValue(a.store));
        } catch (RuntimeException failure) {
            // Stubbed/unreadable curriculum: an empty record,
            // honestly counted as zero, never a blank family.
            android.util.Log.e("Trequo", "Profile summary failed", failure);
            summary = new ProfileEvidence.Summary();
        }
        final ProfileEvidence.Summary profileSummary = summary;
        // R4 premium rework: editorial masthead over the photographic hero.
        // Round-5 mockup: paper cover with photo, numerals and skill bands; the classic evidence sections follow.
        guardSection("hero", () -> MockProfile.add(a, profileSummary, missionAxes(competencyModel(), System.currentTimeMillis()),
                new SavedAnalysisStore(new StoreKeyValue(a.store)).count()));
        // Below-hero violet band (rail, honesty line, next step):
        // MockProfile owns the hero ground and its continuation.
        guardSection("below-hero", () -> MockProfile.belowHero(a, profileSummary));
        // Your file: evidence of learning first, as an editorial record. Big moments lead;
        // qualifications and admin sit quiet underneath (see the Verwaltung row below).
        guardSection("proof", () -> renderProofSection(profileSummary));
        // Profile13: saved findings sit under their own
        // numbered plate, not an unnumbered English caps
        // kicker; the plate only appears once a finding is
        // saved, so an empty file stays quiet.
        guardSection("saved-findings", () -> {
            if (SavedAnalysesSection.hasSaved(a)) {
                a.body.addView(exhibitPlate(plate("saved-findings")));
            }
            SavedAnalysesSection.render(a);
        });
        // R4: the SkillGate ladder was written but never mounted, so the profile showed the
        // next lesson without saying which evidence is still missing.
        guardSection("skillgate", this::renderSkillGateLadder);
        // The manager file's career history: the UEFA licence ladder as a table,
        // read from the qualifications already recorded in the portfolio.
        // Lane D de-text: licence pathway + studios archive fold behind one
        // row so the mission map and the one next-step pill are not buried
        // under two more sections. Both sections build exactly as before.
        guardSection("licence-studios", () -> {
        final int licenceMark = a.body.getChildCount();
        renderLicencePathway();
        // Transform lane 7b (11 Dec 2026): season archive, cross-match trends, the two
        // studios and the data colophon. Each section is built by its own class; this
        // hub only wires the stored data in.
        renderStudiosArchive();
        foldProfileSection(licenceMark, "profile.licence-studios", "licence-studios");
        });
        // Lane 9 honest encoding, superset of PR #62 FP-19: present/4 is kept as
        // the coverage ring only. Radius = recency-weighted judged level / 3
        // where judged evidence exists; no base radius and a recorded weakness
        // never enlarges the polygon. Ghost = previous real stored snapshot.
        guardSection("mission-evidence", () -> {
        DashboardCompetencyModel.Model competency = competencyModel();
        long radarNow = System.currentTimeMillis();
        List<ProfileMissionModel.Axis> missionAxes = missionAxes(competency, radarNow);
        List<Float> ghost = ProfileMissionModel.recordSnapshotAndGhost(
                new StoreKeyValue(a.store), missionAxes, radarNow);
        a.body.addView(exhibitPlate(plate("mission-map")));
        CompetencyRadarView radar = new CompetencyRadarView(a, missionAxes, ghost, radarNow);
        radar.setTag("dashboard-radar");
        // R4: radar as mounted canvas; honesty encoding in one caption line.
        a.body.addView(PremiumUi.pitchMount(a, radar,
                lab("Radius = judged level · ring = coverage · domains listed below",
                        "Radius = beurteiltes Niveau \u00B7 Ring = Abdeckung \u00B7 Bereiche unten")),
                new LinearLayout.LayoutParams(-1, -2));
        // The radar is the focal visual. Three real counts sit under it; the other domains stay reachable in a drawer.
        View detail = DashboardCompetencyModel.view(a, competency);
        View drawer = plaqueDrawer(plate("six-domains"), lab("Stored evidence, limits and next priorities", "Gespeicherte Nachweise, Grenzen und n\u00E4chste Priorit\u00E4ten"), detail);
        drawer.setTag("dashboard-competency-drawer");
        // Profile12: the three evidence chips are a numbered
        // plaque index under their own plate, not boxed glass
        // chips with gold labels/rules/coverage bars clipped
        // to a third of the room; same three stored
        // observations, each row a door into the drawer below.
        a.body.addView(exhibitPlate(plate("evidence-index")));
        a.body.addView(new ProfileHubArt.EvidenceIndex(a,
                competency, german(), () -> {
                    View door = drawer.findViewWithTag(
                            "profile-plaque-drawer-door");
                    if (door != null) door.performClick();
                }),
                new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams drawerLp = new LinearLayout.LayoutParams(-1, -2);
        drawerLp.topMargin = TrequoTheme.space(a, 3);
        a.body.addView(drawer, drawerLp);
        // Coach K intelligence: why this development step follows from stored evidence, and where it connects next.
        CoachIntelligenceEvidence.Snapshot profileIntel = CoachIntelligenceEvidence.collect(
                new StoreKeyValue(a.store), a.curriculum.tracks(), CoachIntelligenceEvidence.ENV_PROFILE);
        LinearLayout.LayoutParams intelLp = new LinearLayout.LayoutParams(-1, -2);
        intelLp.topMargin = TrequoTheme.space(a, 4);
        CoachIntelligenceView intel = new CoachIntelligenceView(a, profileIntel, CoachIntelligenceEvidence.ENV_PROFILE);
        String why = profileIntel.recommendations.isEmpty() ? "" : profileIntel.recommendations.get(0).title;
        View intelDrawer = plaqueDrawer(plate("why-step"), why, intel);
        intelDrawer.setTag("dashboard-intelligence-drawer");
        a.body.addView(intelDrawer, intelLp);
        // Profile11: the track record is a numbered plaque
        // index under its own plate, not an unlabelled gold-bar
        // chart; same counts, gold stays once in Exhibit 02.
        a.body.addView(exhibitPlate(plate("track-index")));
        a.body.addView(new ProfileHubArt.Progress(a, profileSummary, german()),
                new LinearLayout.LayoutParams(-1, -2));
        // The destinations stay, as one ruled list (hairlines, no cards) in the order people reach for them.
        // Demoted in this lane (demote, never delete): Coach K is a principal tab already, and Cloud Sync
        // plus Settings live in the one quiet place — Settings ("Settings & backup") — so they no longer sit here
        // next to learning destinations. Nothing was removed from the product.
        // More as an exhibit index, not a boxed group card: plate
        // head, then plaque rows. Titles, captions, descriptions
        // and routes are exactly the old group's.
        LinearLayout more = a.column(a);
        more.setTag("profile-more-index");
        more.addView(exhibitPlate(a.getString(R.string.deep_profile_more)));
        more.addView(plaqueAction(a.getString(R.string.deep_profile_notebook),
                a.getString(R.string.deep_profile_notebook_sub), () -> a.showPage("notebook")));
        more.addView(plaqueAction(a.getString(R.string.deep_profile_players),
                a.getString(R.string.deep_profile_players_sub), () -> a.showPage("players")));
        more.addView(plaqueAction(a.getString(R.string.deep_profile_portfolio),
                a.getString(R.string.deep_profile_portfolio_sub), () -> a.showPage("portfolio")));
        more.addView(plaqueAction(a.getString(R.string.deep_profile_settings_backup),
                a.getString(R.string.deep_profile_settings_backup_sub), () -> a.showPage("settings")));
        more.addView(AnalyseHubArt.rule(a));
        a.body.addView(more);
        });
        // Lane D de-text: the evidence/review/attributes/sources/growth tail
        // folds behind one row after the destinations list. Every section
        // still renders, in the same order, inside the fold.
        final int tailMark = a.body.getChildCount();
        guardSection("evidence-profile", this::renderEvidenceProfile);
        guardSection("weekly-review", this::renderWeeklyReview);
        guardSection("attributes", this::renderCoachingAttributes);
        guardSection("sources", this::renderSources);
        // Growth & progress lives on the Profile page now (the old growth page was folded in).
        guardSection("growth", this::renderGrowthSection);
        // Profile18: the fold itself is guarded; if folding
        // fails the tail rooms stay open in place rather than
        // blanking the family behind the route error card.
        try {
            foldProfileSection(tailMark, "profile.evidence-tail", "evidence-tail");
        } catch (RuntimeException | LinkageError failure) {
            android.util.Log.e("Trequo",
                    "Profile tail fold failed", failure);
        }
        // Bottom clearance: the last fold sat under the anchored nav pill
        // with no peek of what follows (render rd-new-profile).
        View clearance = new View(a);
        clearance.setTag("profile-dock-clearance");
        // Reserved dock band: 28dp reading air only; the last fold
        // can no longer sit under the dock.
        a.body.addView(clearance, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 28)));
    }

    /** Moves body children from {@code mark} into one folded
     *  group behind one plaque door (profile5): serif room name,
     *  visible state word (Show/Hide, Anzeigen/Ausblenden) and a
     *  quiet glyph -- the old unnumbered English toggle with a
     *  bare chevron was the last old-menu grammar in the family.
     *  {@code plateKey} resolves EN/DE via ProfileDeepExhibit. */
    private void foldProfileSection(int mark, String tag, String plateKey) {
        if (a.body.getChildCount() <= mark) return;
        LinearLayout group = new LinearLayout(a);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setTag(tag + "-group");
        group.setVisibility(View.GONE);
        while (a.body.getChildCount() > mark) {
            View moved = a.body.getChildAt(mark);
            a.body.removeViewAt(mark);
            group.addView(moved);
        }
        final String roomLabel = plate(plateKey);
        final boolean german = german();
        LinearLayout toggle = a.row(a);
        toggle.setTag(tag + "-toggle");
        toggle.setGravity(Gravity.CENTER_VERTICAL);
        toggle.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
        int foldDp = ProfileDeepExhibit.plaqueRowDp(
                a.getResources().getConfiguration().fontScale);
        toggle.setMinimumHeight(PremiumUi.dp(a, foldDp));
        LinearLayout words = a.column(a);
        int foldSp = ProfileDeepExhibit.doorTitleSp(24,
                widthDp(), fontScale());
        TextView title = TrequoUi.text(a, roomLabel, foldSp,
                TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(title, foldSp);
        title.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(title);
        final TextView state = EditorialUi.italic(a,
                ProfileDeepExhibit.foldStateWord(false, german), ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
        state.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
        state.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(state);
        toggle.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView glyph = TrequoUi.text(a,
                ProfileDeepExhibit.foldGlyph(false),
                ProfileDeepExhibit.glyphSp(fontScale()),
                ProfileHubArt.labelInk(), true);
        glyph.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
        glyph.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        toggle.addView(glyph, new LinearLayout.LayoutParams(-2, -2));
        toggle.setClickable(true);
        TrequoA11y.buttonRole(toggle);
        toggle.setFocusable(true);
        toggle.setContentDescription(
                ProfileDeepExhibit.foldSpoken(roomLabel, false, german));
        toggle.setOnClickListener(v -> {
            boolean show = group.getVisibility() != View.VISIBLE;
            // Profile22: the folded room rises into place
            // like the plaque drawer (16dp, 260ms, end
            // state exact); it no longer snaps open while
            // its sibling doors move.
            group.animate().cancel();
            group.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                group.setAlpha(0f);
                group.setTranslationY(PremiumUi.dp(a,
                        ProfileExhibitGeometry.DRAWER_RISE_DP));
                group.animate().alpha(1f).translationY(0f)
                        .setDuration(ProfileExhibitGeometry
                                .DRAWER_SETTLE_MS)
                        .setInterpolator(
                                new android.view.animation
                                        .DecelerateInterpolator())
                        .start();
            } else {
                group.setAlpha(1f);
                group.setTranslationY(0f);
            }
            state.setText(ProfileDeepExhibit.foldStateWord(show, german));
            glyph.setText(ProfileDeepExhibit.foldGlyph(show));
            toggle.setContentDescription(
                    ProfileDeepExhibit.foldSpoken(roomLabel, show, german));
        });
        // Same violet hairline the section heads use, so the paper
        // remainder reads as one ruled record under the violet band.
        View foldRule = new View(a);
        foldRule.setBackgroundColor(TrequoWorld.PROFILE.hairline());
        a.body.addView(foldRule, mark, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 1)));
        a.body.addView(toggle, mark + 1);
        a.body.addView(group, mark + 2);
    }

    /** Weekly check on the engine: this week's numbers, the recurring focus, and agree / disagree / modify. */
    private void renderWeeklyReview() {
        if (a.dailyStore == null) return;
        a.body.addView(exhibitPlate(plate("week-plan"), true));
        String today = DailySessionStore.dateString(System.currentTimeMillis());
        int[] week = a.dailyStore.weekStats(today, MistakePatterns.WINDOW_DAYS);
        // Profile7: numbered plaque rows; the model lines are
        // rebuilt from stored counts in the room's language
        // (EN byte-identical), not shown raw English under a
        // German plate.
        int weekRow = 1;
        a.body.addView(evidenceRow(weekRow++, ProfileDeepExhibit.weeklyLine(
                week[0], MistakePatterns.WINDOW_DAYS, week[1], german())));
        List<MistakePatterns.Pattern> patterns = MistakePatterns.detect(
                a.dailyStore.recentDebriefDays(today, MistakePatterns.WINDOW_DAYS), today, MistakePatterns.WINDOW_DAYS);
        if (!patterns.isEmpty()) {
            String label = DailySession.lessonTitle(a.curriculum.tracks(), a.lessonsView(), patterns.get(0).lessonId);
            MistakePatterns.Pattern top = patterns.get(0);
            a.body.addView(evidenceRow(weekRow++, ProfileDeepExhibit.recurringLine(
                    label == null || label.isEmpty() ? top.lessonId : label,
                    top.days, MistakePatterns.WINDOW_DAYS, top.recent, german())));
        }
        WeeklyReview.Verdict verdict = a.dailyStore.weeklyVerdict();
        if (WeeklyReview.isDue(verdict, System.currentTimeMillis())) {
            a.body.addView(plaqueAction(lab("Agree with the engine this week", "Der Engine diese Woche zustimmen"), lab("Record your verdict", "Dein Urteil festhalten"),
                    () -> recordVerdict(WeeklyReview.AGREE)));
            a.body.addView(plaqueAction(lab("Disagree with the engine", "Der Engine widersprechen"), lab("Record your verdict", "Dein Urteil festhalten"),
                    () -> recordVerdict(WeeklyReview.DISAGREE)));
            a.body.addView(plaqueAction(lab("Modify the engine's plan", "Plan der Engine anpassen"), lab("Record your verdict", "Dein Urteil festhalten"),
                    () -> recordVerdict(WeeklyReview.MODIFY)));
        } else {
            a.body.addView(evidenceRow(weekRow, lab("Your verdict this week: ", "Dein Urteil diese Woche: ")
                        + ProfileDeepExhibit.verdictWord(verdict.verdict, german()) + "."));
        }
    }

    /** Coaching attributes out of 20, each with its evidence source. Unrated until evidence exists. */
    private void renderCoachingAttributes() {
        a.body.addView(exhibitPlate(plate("attributes"), true));
        String today = DailySessionStore.dateString(System.currentTimeMillis());
        org.json.JSONArray attempts = null;
        try {
            attempts = new JSONObject(new StoreKeyValue(a.store).get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
        } catch (Exception ignored) {
            // unreadable decision store: attributes show as unrated
        }
        org.json.JSONArray scenarios = TodayPlan.loadScenarios(a);
        JSONObject youth = DJugendCoachingView.loadData(a);
        org.json.JSONArray technical = TechnicalObservations.load(new StoreKeyValue(a.store));
        int attributeRow = 1;
        for (FmAttributes.Attribute at : FmAttributes.build(attempts, scenarios, youth, today, technical)) {
            // Profile7: numbered row, line rebuilt from stored
            // fields in the room's language (EN = at.line).
            a.body.addView(evidenceRow(attributeRow++,
                    ProfileDeepExhibit.attributeLine(at.name, at.rating,
                            SkillRating.band(at.n, 0), at.n, at.source, german())));
        }
        LinearLayout card = plaqueBody();
        card.addView(plaqueNote(lab("Ratings are estimates from the evidence named on each line; they grow as evidence is added.", "Werte sind Sch\u00E4tzungen aus den je Zeile genannten Nachweisen; sie wachsen mit neuen Nachweisen.")));
        a.body.addView(card);
        a.body.addView(plaqueAction(lab("Run skills diagnostic \u2192", "F\u00E4higkeiten-Diagnose starten \u2192"), "", () -> a.showPage("diagnostic")));
    }

    /**
     * Trusted sources: check one official page against a claim. The fetch runs off the main thread.
     * A claim is shown as sourced only when its quote is found verbatim on the page (source-verified).
     */
    private void renderSources() {
        a.body.addView(exhibitPlate(plate("sources"), true));
        a.body.addView(plaqueNote(lab("Official pages only (see content/trusted-sources.json). The quote must appear word for word on the page.", "Nur offizielle Seiten (siehe content/trusted-sources.json). Das Zitat muss Wort f\u00FCr Wort auf der Seite stehen.")));
        final android.widget.EditText url = addPlaqueEdit(a.body,
                lab("Official page", "Offizielle Seite"), "https://www.fifa.com/...");
        final android.widget.EditText claim = addPlaqueEdit(a.body,
                lab("Claim", "Aussage"),
                lab("The claim this supports", "Die Aussage, die das st\u00FCtzt"));
        final android.widget.EditText quote = addPlaqueEdit(a.body,
                lab("Exact quote", "Genaues Zitat"),
                lab("Exact quote from the page (20+ characters)", "Genaues Zitat von der Seite (20+ Zeichen)"));
        final android.widget.TextView status = plaqueLiveStatus();
        a.body.addView(status);
        a.body.addView(plaqueAction(lab("Check source", "Quelle pr\u00FCfen"), lab("Fetch the page and look for the quote", "Seite laden und das Zitat suchen"), () -> {
            final String u = url.getText().toString().trim();
            final String c = claim.getText().toString().trim();
            final String q = quote.getText().toString().trim();
            if (c.isEmpty()) { status.setText(status.getContext().getString(R.string.lint_profile_write_claim)); return; }
            if (!sourceGate.tryAcquire()) {
                status.setText(status.getContext().getString(R.string.lint_profile_source_check_running));
                return;
            }
            status.setText(status.getContext().getString(R.string.lint_profile_checking));
            final boolean german = german();
            final String today = DailySessionStore.dateString(System.currentTimeMillis());
            new Thread(() -> {
                String message;
                try {
                    TrustedSources list = TrustedSources.parse(DecisionTrainerScreen.readAsset(a, "trusted_sources.json"));
                    TrustedSourceFetcher.Record r = TrustedSourceFetcher.fetch(list,
                            new TrustedSourceFetcher.UrlTransport(), u, q, today, c);
                    TrustedSourceFetcher.save(new StoreKeyValue(a.store), r);
                    message = r.status.equals(TrustedSourceFetcher.VERIFIED)
                            ? ProfileDeepExhibit.label("Source verified: quote found on ",
                                    "Quelle gepr\u00FCft: Zitat gefunden auf ", german)
                                    + r.domain + " (" + r.date + ")."
                            : r.status.equals(TrustedSourceFetcher.CANDIDATE)
                            ? ProfileDeepExhibit.label("Kept as a candidate: ",
                                    "Als Kandidat behalten: ", german) + r.error
                            : ProfileDeepExhibit.label("Not checked: ",
                                    "Nicht gepr\u00FCft: ", german) + r.error;
                } catch (Exception e) {
                    message = ProfileDeepExhibit.label(
                            "Not checked: the source could not be read.",
                            "Nicht gepr\u00FCft: Die Quelle konnte nicht gelesen werden.", german);
                }
                final String shown = message;
                a.runOnUiThread(() -> {
                    sourceGate.release();
                    // The record is saved either way; only repaint a status
                    // line that is still on screen.
                    if (status.isAttachedToWindow()) status.setText(shown);
                });
            }).start();
        }));
        LinearLayout sourced = plaqueBody();
        int sourcedRow = 1;
        for (TrustedSourceFetcher.Record r : TrustedSourceFetcher.load(new StoreKeyValue(a.store))) {
            if (r.status.equals(TrustedSourceFetcher.VERIFIED)) {
                sourced.addView(evidenceRow(sourcedRow++,
                        lab("Supports \"", "St\u00FCtzt \"") + r.claim + "\" \u00B7 " + r.domain + " \u00B7 " + r.date));
            }
        }
        a.body.addView(sourced);
    }

    private void recordVerdict(String verdict) {
        a.dailyStore.recordWeeklyVerdict(verdict, System.currentTimeMillis());
        a.showPage("profile");
    }


    /**
     * Radar axes from the competency rows. Only Decision-making carries judged
     * levels today (aggregated across skill profiles, weighted by n); other
     * domains have stored fields (coverage ring) but no judged level, so their
     * radius honestly stays at the centre until judged evidence exists.
     */
    private List<ProfileMissionModel.Axis> missionAxes(DashboardCompetencyModel.Model competency, long now) {
        double weightedSum = 0;
        int judgedN = 0, spread = 0;
        long lastAt = 0;
        boolean stale = false;
        for (SkillEvidenceStore.Profile profile : competency.skillProfiles) {
            for (SkillEvidenceStore.AxisProfile axis : profile.axes) {
                if (axis.n == 0 || axis.weightedLevel < 0) continue;
                weightedSum += axis.weightedLevel * axis.n;
                judgedN += axis.n;
                spread = Math.max(spread, axis.spread);
                lastAt = Math.max(lastAt, axis.lastAt);
                stale |= axis.stale;
            }
        }
        List<ProfileMissionModel.Axis> out = new ArrayList<>();
        for (DashboardCompetencyModel.Row row : competency.rows) {
            float coverage = ProfileMissionModel.coverageFor(row.hasEvidence(),
                    row.strength, row.weakness, row.improving);
            if ("Decision-making".equals(row.domain) && judgedN > 0) {
                out.add(new ProfileMissionModel.Axis(row.domain, weightedSum / judgedN,
                        judgedN, spread, lastAt, stale, coverage, row.next));
            } else {
                out.add(new ProfileMissionModel.Axis(row.domain, -1, 0, 0, 0, false, coverage, row.next));
            }
        }
        return out;
    }

    /**
     * Tap axis -> predict first -> reveal -> 10-minute mission. Stage 1 GUIDED
     * (n<2) explains ladder/mission; stage 2 TRY OWN (n<5) self-rate + mission
     * unaided; stage 3 FEEDBACK (n>=5) evidence/gap/movement only. Guidance
     * fades as judged n grows.
     */
    private void renderAxisReveal(LinearLayout host, ProfileMissionModel.Axis axis, int selfRate, int stage) {
        host.removeAllViews();
        KeyValueStore kv = new StoreKeyValue(a.store);
        long now = System.currentTimeMillis();
        ProfileMissionModel.Mission mission = ProfileMissionModel.missionFor(axis);
        // Profile8: the reveal joins the numbered plaque
        // grammar and speaks the room's language -- domain,
        // uncertainty facts, gap and mission were English
        // plain text under a German plate (EN lines
        // byte-identical to the model lines).
        TextView axisHead = TrequoUi.text(a,
                ProfileDeepExhibit.domainName(axis.domain, german())
                        + lab(" \u00B7 evidence reveal", " \u00B7 Nachweis-Enth\u00FCllung"),
                ProfileDeepExhibit.doorTitleSp(18, widthDp(),
                        fontScale()), TrequoTheme.TEXT, true);
        axisHead.setTypeface(TrequoType.headline(a));
        host.addView(axisHead);
        String lastDate = java.text.DateFormat.getDateInstance(
                java.text.DateFormat.MEDIUM,
                german() ? Locale.GERMAN : Locale.UK)
                .format(new java.util.Date(axis.lastAt));
        host.addView(evidenceRow(1, ProfileDeepExhibit.uncertaintyLine(
                axis.hasJudged(),
                Math.round(axis.coverage * 4), axis.judgedLevel,
                axis.n, axis.spread, lastDate, axis.stale,
                german())));
        host.addView(evidenceRow(2, ProfileDeepExhibit.gapLine(
                selfRate, axis.hasJudged(), axis.judgedLevel,
                german())));
        String missionTask = ProfileDeepExhibit.missionTask(
                axis.domain, axis.next, german());
        if (stage < 2) {
            host.addView(evidenceRow(3,
                    lab("Mission (10 min): ", "Mission (10 Min.): ")
                            + missionTask));
        } else {
            host.addView(evidenceRow(3,
                    lab("Mission (10 min, unaided): ", "Mission (10 Min., ohne Hilfe): ")
                            + missionTask));
        }
        host.addView(plaqueAction(lab("Set as weekly focus & open \u2192", "Als Wochenfokus setzen & \u00F6ffnen \u2192"), "", () -> {
            ProfileMissionModel.setWeeklyFocus(kv, mission, System.currentTimeMillis());
            a.showPage(mission.page);
        }), new LinearLayout.LayoutParams(-1, -2));
        host.addView(plaqueAction(lab("Mark mission done (completeness record)", "Mission als erledigt markieren (Vollst\u00E4ndigkeit)"), "", () -> {
            ProfileMissionModel.recordMissionCompletion(kv, mission, System.currentTimeMillis());
            a.toast(lab("Mission recorded as completeness evidence \u2014 not a quality grade. "
                    + "Coverage moves now; radius moves when judged evidence arrives.",
                    "Mission als Vollst\u00E4ndigkeits-Nachweis eingetragen \u2014 keine Qualit\u00E4tsnote. "
                    + "Die Abdeckung bewegt sich jetzt; der Radius erst mit beurteilten Nachweisen."));
            a.showPage("profile");
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    /** Visible SkillGate ladder for the next lesson: done/missing + next task. */
    private void renderSkillGateLadder() {
        JSONObject next = a.nextLesson();
        if (next == null) return;
        String lessonId = next.optString("id", "");
        if (lessonId.isEmpty()) return;
        KeyValueStore kv = new StoreKeyValue(a.store);
        double quizRatio = 0;
        try {
            String[] parts = a.store.get("quiz." + lessonId, "").split("/");
            if (parts.length == 2) {
                double total = Double.parseDouble(parts[1].trim());
                if (total > 0) quizRatio = Double.parseDouble(parts[0].trim()) / total;
            }
        } catch (Exception ignored) {
            quizRatio = 0;
        }
        List<SkillGate.LadderRow> rows = SkillGate.ladder(kv, lessonId, quizRatio,
                a.store.getInt("practice." + lessonId, 0) > 0, false, false,
                java.util.Collections.<String>emptyList(), System.currentTimeMillis());
        a.body.addView(exhibitPlate(plate("skillgate") + " \u00B7 " + next.optString("name", lab("Next lesson", "N\u00E4chste Lektion"))));
        int ladderRow = 1;
        for (SkillGate.LadderRow row : rows) {
            // Profile7: numbered plaque row; rung, missing
            // signals and next task speak the room's language
            // (EN byte-identical to row.line()/row.nextTask).
            java.util.List<String> missing = new ArrayList<>();
            for (String phrase : row.missing) {
                missing.add(ProfileDeepExhibit.ladderMissing(phrase, german()));
            }
            a.body.addView(evidenceRow(ladderRow++,
                    ProfileDeepExhibit.ladderLine(row.level, row.title, row.done,
                            String.join("; ", missing), german())));
            if (!row.done) {
                final String page = row.nextPage;
                a.body.addView(plaqueAction(
                        lab("Next evidence task: ", "N\u00E4chste Nachweis-Aufgabe: ")
                                + ProfileDeepExhibit.ladderNextTask(row.nextTask, german()),
                        "", () -> a.showPage(page)),
                        new LinearLayout.LayoutParams(-1, -2));
                break;
            }
        }
        a.body.addView(plaqueNote(
                lab("Completeness is not quality, and a keyword rubric is not a validated grade.", "Vollst\u00E4ndigkeit ist keine Qualit\u00E4t, und eine Stichwort-Rubrik ist keine gepr\u00FCfte Note.")));
    }

    /**
     * "Your file" in the magazine: the reader's progress as an editorial record. The cover
     * story is always the next learning step; the biggest moment is a feature with a real
     * photo; the remaining evidence is proof pages (ruled story rows); goals and admin are a
     * quiet column underneath. No scores, no pass/fail, no invented mastery, no stats
     * dashboard, no identical-card catalogue. Photos are real photos only (track heroes =
     * training, which reads as learning); the stadium fallback is flagged in MANIFEST.md.
     */
    private void renderProofSection(ProfileEvidence.Summary summary) {
        a.body.addView(exhibitPlate(plate("your-file")));
        // Profile24: the Your-file room joins the exhibit
        // grammar whole. It was the last magazine room --
        // 11sp date, 12sp tracked kicker, 22sp italic cover
        // and feature headlines fixed at XL (28.6sp
        // effective, over the stepped plate), 17sp
        // standfirst/dek fixed, 22sp display numerals and
        // a 14sp sans record label, all token-named so the
        // Profile22/23 fixed-title sweep missed them.
        // Now: italic plaque captions, serif headlines
        // stepped under the plate, mono numerals and
        // italic record lines like every other room.
        // Words, order, photo, gold-zero unchanged.
        String dateLine = new java.text.SimpleDateFormat("EEEE · d MMMM yyyy", german() ? Locale.GERMAN : Locale.UK)
                .format(new java.util.Date());
        a.body.addView(plaqueCaption(dateLine,
                TrequoTheme.TEXT_MUTED));

        // Cover story: the next learning step, as a cover line with a serif headline.
        // Kicker muted (10/10 polish, 4 Dec 2026): gold is reserved for the one primary action
        // and the one key value; a label is neither.
        TextView coverKicker = plaqueCaption(lab("Cover story · next step", "Titelgeschichte \u00B7 n\u00E4chster Schritt"), ProfileHubArt.labelInk());
        coverKicker.setPadding(0, TrequoTheme.space(a, 3), 0, 0);
        a.body.addView(coverKicker);
        int coverSp = ProfileDeepExhibit.doorTitleSp(22,
                widthDp(), fontScale());
        TextView coverHeadline = TrequoUi.text(a, ProfileEvidence.nextStep(summary, AppLanguage.german(a)), coverSp, TrequoTheme.TEXT, true);
        coverHeadline.setTypeface(TrequoType.headline(a));
        coverHeadline.setTag("profile-cover-headline");
        TrequoA11y.heading(coverHeadline);
        coverHeadline.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
        a.body.addView(coverHeadline);
        TextView standfirst = EditorialUi.italic(a, lab("From what you have already evidenced — not from what you have opened.", "Aus dem, was du schon nachgewiesen hast \u2014 nicht aus dem, was du ge\u00F6ffnet hast."),
                ProfileDeepExhibit.doorTitleSp(17, widthDp(),
                        fontScale()), TrequoTheme.TEXT_SECONDARY);
        standfirst.setPadding(0, PremiumUi.dp(a, 4), 0, TrequoTheme.space(a, 2));
        a.body.addView(standfirst);

        JSONObject lessons = a.lessonsObject();
        List<String> ids = a.keys(lessons == null ? new JSONObject() : lessons);
        int plans = new SessionDesignStore(a).savedPlans().size();
        int reviews = new MatchReviewEngine(a.store.getArray("match.problems"), new StoreKeyValue(a.store)).reviews().length();
        int clips = new MatchClipStore(new StoreKeyValue(a.store)).count();
        List<ProfileEvidence.Proof> proof = ProfileEvidence.recentProof(new StoreKeyValue(a.store), ids, plans, reviews, clips);

        if (proof.isEmpty()) {
            a.body.addView(plaqueEmpty(
                    R.string.guided_profile_evidence_title,
                    R.string.guided_profile_evidence_body,
                    R.string.guided_profile_evidence_action,
                    () -> a.showPage("learn")));
        } else {
            // Feature: the biggest moment, with a real photo. The photo is the best track's
            // hero (training), which reads as learning — the menu the photo belongs to.
            ProfileEvidence.Proof first = proof.get(0);
            int best = 0;
            for (int i = 1; i < summary.tracks.size(); i++) if (summary.tracks.get(i).quizzed > summary.tracks.get(best).quizzed) best = i;
            int res = LearnHubText.trackHeroRes(best + 1);
            LinearLayout feature = plaqueBody();
            feature.setTag("profile-proof-feature");
            if (res != 0) {
                View photo = EditorialUi.thumb(a, res, 320, 180);
                feature.addView(photo, new LinearLayout.LayoutParams(-1, PremiumUi.dp(a, 180)));
            }
            feature.addView(plaqueCaption(proofKind(first.kind), ProfileHubArt.labelInk()));
            TextView featureHeadline = TrequoUi.text(a, first.label, coverSp, TrequoTheme.TEXT, true);
            featureHeadline.setTypeface(TrequoType.headline(a));
            TrequoA11y.heading(featureHeadline);
            featureHeadline.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            feature.addView(featureHeadline);
            if (!first.detail.isEmpty()) {
                TextView featureDek = EditorialUi.italic(a, first.detail, ProfileDeepExhibit.doorTitleSp(17, widthDp(), fontScale()), TrequoTheme.TEXT_SECONDARY);
                featureDek.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
                feature.addView(featureDek);
            }
            if (first.at > 0) feature.addView(plaqueCaption(proofDate(first.at), TrequoTheme.TEXT_SECONDARY));
            LinearLayout.LayoutParams featureLp = new LinearLayout.LayoutParams(-1, -2);
            featureLp.topMargin = TrequoTheme.space(a, 2);
            a.body.addView(feature, featureLp);
            // Proof pages: the rest as ruled story rows, each with its own number and rhythm.
            int shown = Math.min(proof.size(), 4);
            for (int i = 1; i < shown; i++) {
                ProfileEvidence.Proof item = proof.get(i);
                LinearLayout row = a.row(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
                TextView number = TrequoUi.text(a, String.format(Locale.ROOT, "%02d", i + 1), ProfileDeepExhibit.captionSp(fontScale()), ProfileHubArt.labelInk(), true);
                number.setTypeface(TrequoType.monoMedium(a));
                row.addView(number, new LinearLayout.LayoutParams(
                        PremiumUi.dp(a, ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
                LinearLayout copy = a.column(a);
                copy.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
                copy.addView(plaqueCaption(proofKind(item.kind), ProfileHubArt.labelInk()));
                TextView label = EditorialUi.italic(a, item.label, ProfileDeepExhibit.bodySp(fontScale()), TrequoTheme.TEXT);
                copy.addView(label);
                if (!item.detail.isEmpty()) {
                    copy.addView(plaqueCaption(item.detail, TrequoTheme.TEXT_SECONDARY));
                }
                if (item.at > 0) copy.addView(plaqueCaption(proofDate(item.at), TrequoTheme.TEXT_SECONDARY));
                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
                row.setTag("profile-proof-row");
                row.setFocusable(true);
                row.setContentDescription(ProfileDeepExhibit
                        .recordSpoken(proofKind(item.kind),
                                item.label, item.detail,
                                item.at > 0 ? proofDate(item.at) : ""));
                number.setImportantForAccessibility(View
                        .IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                copy.setImportantForAccessibility(View
                        .IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                a.body.addView(row);
                if (i < shown - 1) a.body.addView(AnalyseHubArt.rule(a));
            }
            if (proof.size() > shown) {
                a.body.addView(plaqueNote("+" + (proof.size() - shown) + lab(" more pieces of evidence in the portfolio", " weitere Nachweise im Portfolio")));
            }
        }
        // Simplify (4 Dec 2026): the decision-retention line lived here AND in "Evidence
        // so far" below — one quiet line per screen is enough; the copy below keeps it.
    }

    /**
     * The manager file's career history (T5, purple redesign, 4 Dec 2026):
     * the UEFA licence ladder C → B → A → Pro as a ruled table. It reads
     * only the qualifications the coach already recorded in the portfolio
     * (PracticalPortfolio) — a step with no matching record reads
     * "Not recorded", and nothing is invented, verified or promised. The
     * record itself lives in the portfolio; this table only reads it.
     * A row matches when the recorded name contains the step ("UEFA B").
     */
    private void renderLicencePathway() {
        a.body.addView(exhibitPlate(plate("licence-pathway")));
        a.body.addView(plaqueNote(lab("Your own record. Trequo does not verify qualifications.", "Deine eigene Akte. Trequo pr\u00FCft keine Qualifikationen.")));
        PracticalPortfolio portfolio = new PracticalPortfolioStore(new StoreKeyValue(a.store)).load();
        long now = System.currentTimeMillis();
        String[] steps = {"UEFA C", "UEFA B", "UEFA A", "UEFA Pro"};
        // Signature (10/10 polish, 4 Dec 2026): the highest licence held is the manager's current
        // standing, so its row carries a gold file-tab at the left edge. Every row gets the same
        // tab slot (transparent when not current) so the serif numerals stay aligned.
        int highestHeld = -1;
        for (int i = 0; i < steps.length; i++) {
            if (licenceFor(portfolio.qualifications, steps[i]) != null) highestHeld = i;
        }
        for (int i = 0; i < steps.length; i++) {
            PracticalPortfolio.Qualification held = licenceFor(portfolio.qualifications, steps[i]);
            LinearLayout row = a.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, PremiumUi.dp(a, 12), 0, PremiumUi.dp(a, 12));
            row.setMinimumHeight(PremiumUi.dp(a, ProfileDeepExhibit.PLAQUE_ROW_DP));
            row.setTag("profile-licence-row");
            View tab = new View(a);
            // Gold stays once, in Exhibit 02 above; the current
            // standing reads in headline ink, not a second gold.
            tab.setBackgroundColor(i == highestHeld ? TrequoTheme.TEXT : Color.TRANSPARENT);
            LinearLayout.LayoutParams tabLp = new LinearLayout.LayoutParams(PremiumUi.dp(a, 4), -1);
            tabLp.rightMargin = PremiumUi.dp(a, 12);
            row.addView(tab, tabLp);
            TextView numeral = TrequoUi.text(a, String.format(Locale.ROOT, "%02d", i + 1), ProfileDeepExhibit.captionSp(fontScale()),
                    held == null ? ProfileHubArt.labelInk() : TrequoTheme.TEXT, true);
            numeral.setTypeface(TrequoType.monoMedium(a));
            row.addView(numeral, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
            LinearLayout copy = a.column(a);
            copy.setPadding(PremiumUi.dp(a, 12), 0, 0, 0);
            TextView stepTitle = TrequoUi.text(a, steps[i],
                    ProfileDeepExhibit.doorTitleSp(22, widthDp(),
                            fontScale()), TrequoTheme.TEXT, true);
            stepTitle.setTypeface(TrequoType.headline(a));
            copy.addView(stepTitle);
            if (held == null) {
                copy.addView(plaqueCaption(lab("Not recorded", "Nicht eingetragen"), TrequoTheme.TEXT_SECONDARY));
            } else {
                String status = lab("Earned ", "Erworben ") + PracticalPortfolio.dateText(held.earnedAt);
                if (!held.awardingBody.isEmpty()) status += " \u00b7 " + held.awardingBody;
                status += " \u00b7 " + PracticalPortfolio.expiryText(held.expiresAt, now);
                boolean due = PracticalPortfolio.needsAttention(held.expiresAt, now);
                copy.addView(plaqueCaption(status, due ? TrequoTheme.WARNING : TrequoTheme.TEXT_SECONDARY));
            }
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
            row.setFocusable(true);
            row.setContentDescription(ProfileDeepExhibit
                    .recordSpoken(steps[i],
                            held == null
                                    ? lab("Not recorded", "Nicht eingetragen")
                                    : lab("Earned ", "Erworben ")
                                            + PracticalPortfolio.dateText(held.earnedAt),
                            "", ""));
            numeral.setImportantForAccessibility(View
                    .IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            copy.setImportantForAccessibility(View
                    .IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            a.body.addView(row);
            if (i < steps.length - 1) a.body.addView(AnalyseHubArt.rule(a));
        }
    }

    /**
     * Transform lane 7b (11 Dec 2026): season archive (P3-1), cross-match trends
     * (P3-14), opposition workflow (P3-6), set-piece studio (P3-7) and the data
     * colophon with its "last verified" stamp (P3-3). The studios sit in drawers
     * so the archive stays the first thing on the page; the stamp sits quiet
     * underneath, never as an error banner. No MainActivity change: the studios
     * re-render this page through showPage("profile") when they save.
     */
    private void renderStudiosArchive() {
        KeyValueStore kv = new StoreKeyValue(a.store);
        // Season archive: dated issues from the match history + the judged-evidence shelf.
        List<MatchHistoryStore.Summary> matches = new MatchHistoryStore(kv).all();
        List<String> ids = a.lessonIds();
        int plans = new SessionDesignStore(a).savedPlans().size();
        int reviews = new MatchReviewEngine(a.store.getArray("match.problems"), kv).reviews().length();
        int clips = new MatchClipStore(kv).count();
        List<ProfileEvidence.Proof> proof = ProfileEvidence.recentProof(kv, ids, plans, reviews, clips);
        a.body.addView(SeasonArchiveView.create(a, matches, proof),
                new LinearLayout.LayoutParams(-1, -2));
        // Cross-match trends + opponent memory, from the same archive.
        LinearLayout.LayoutParams trendsLp = new LinearLayout.LayoutParams(-1, -2);
        trendsLp.topMargin = TrequoTheme.space(a, 4);
        a.body.addView(CrossMatchTrendsView.create(a, new MatchHistoryStore(kv)), trendsLp);
        // Studios, in drawers.
        CanonicalLibrary.ensureLoaded(a);
        List<StatsBombStore.Match> stored = new StatsBombStore(kv).all();
        Runnable refresh = () -> a.showPage("profile");
        LinearLayout.LayoutParams drawerLp = new LinearLayout.LayoutParams(-1, -2);
        drawerLp.topMargin = TrequoTheme.space(a, 4);
        View opposition = OppositionWorkflowView.create(a, kv, stored, refresh);
        View oppositionDrawer = plaqueDrawer(a.getString(R.string.studio_opposition_title),
                a.getString(R.string.studio_opposition_caption), opposition);
        oppositionDrawer.setTag("dashboard-opposition-drawer");
        a.body.addView(oppositionDrawer, drawerLp);
        DatasetColophon.Meta meta = DatasetColophon.canonical(readCanonicalFile());
        View setPiece = SetPieceDesignView.create(a, kv, CanonicalLibrary.all(), stored, refresh, meta);
        View setPieceDrawer = plaqueDrawer(a.getString(R.string.studio_setpiece_title),
                a.getString(R.string.studio_setpiece_caption), setPiece);
        setPieceDrawer.setTag("dashboard-setpiece-drawer");
        a.body.addView(setPieceDrawer, drawerLp);
        // Colophon + stamp: dataset metadata, read from the bundled library header
        // (computed above, shared with the set-piece studio's per-screen stamp).
        LinearLayout.LayoutParams stampLp = new LinearLayout.LayoutParams(-1, -2);
        stampLp.topMargin = TrequoTheme.space(a, 4);
        a.body.addView(VerifiedStampView.create(a, meta), stampLp);
        View colophon = VerifiedStampView.colophon(a, meta);
        View colophonDrawer = plaqueDrawer(a.getString(R.string.studio_colophon_title),
                a.getString(R.string.studio_colophon_summary), colophon);
        colophonDrawer.setTag("dashboard-colophon-drawer");
        a.body.addView(colophonDrawer, drawerLp);
    }

    /** The bundled canonical library header, or null when the asset cannot be read. */
    private JSONObject readCanonicalFile() {
        try (java.io.InputStream in = a.getAssets().open(CanonicalLibrary.ASSET_NAME)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new JSONObject(out.toString("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    /** The recorded qualification for one ladder step, matched on the step name. Null when nothing recorded matches. */
    private static PracticalPortfolio.Qualification licenceFor(List<PracticalPortfolio.Qualification> quals, String step) {
        if (quals == null || step == null) return null;
        String needle = step.toLowerCase(Locale.ROOT);
        for (PracticalPortfolio.Qualification q : quals) {
            if (q != null && q.name != null && q.name.toLowerCase(Locale.ROOT).contains(needle)) return q;
        }
        return null;
    }

    private String proofDate(long at) {
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM,
                german() ? Locale.GERMAN : Locale.UK).format(new java.util.Date(at));
    }

    /** Kind kicker in the room's language (profile6: was
     *  German even in the English room). Pure table lives in
     *  ProfileDeepExhibit; this delegate keeps call sites. */
    private String proofKind(String kind) {
        return ProfileDeepExhibit.proofKindLabel(kind, german());
    }

    /** Legacy static entry, kept for existing callers. */
    static String proofKindLabel(String kind) {
        return ProfileDeepExhibit.proofKindLabel(kind, true);
    }

    /** Competency map from stored evidence only: local decision attempts, quizzes, notes, practice and Game Model structure. */
    private DashboardCompetencyModel.Model competencyModel() {
        JSONArray scenarios;
        try {
            scenarios = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
        } catch (Exception e) {
            scenarios = new JSONArray();
        }
        ProfileEvidence.Summary summary = ProfileEvidence.compute(a.curriculum.tracks(), new StoreKeyValue(a.store));
        return DashboardCompetencyModel.build(scenarios, summary, new StoreKeyValue(a.store), System.currentTimeMillis(),
                a.keys(a.lessonsObject()));
    }

    /** Photo-led opening: the photo is the track where the most quizzes are finished (track 1 when none), over it one number and the title. */
    /**
     * Evidence-based development profile (Trequo profile lane). Counts stored quiz results, assessed
     * practice and coaching cycles only. Shows no invented competency scores. Ruled lines instead of cards.
     */
    void renderEvidenceProfile() {
        ProfileEvidence.Summary summary = ProfileEvidence.compute(a.curriculum.tracks(), new StoreKeyValue(a.store));
        a.body.addView(exhibitPlate(plate("evidence-so-far")));
        LinearLayout lines = a.column(a);
        lines.setTag("profile-evidence-lines");
        // Profile8: overview counts in the room's language
        // (EN byte-identical to the model line).
        DashboardCompetencyModel.Model competency = competencyModel();
        lines.addView(evidenceRow(1, ProfileDeepExhibit.overviewLine(
                competency.overview, competency.tried,
                competency.due, summary.applied, summary.cycles,
                german())));
        lines.addView(evidenceRow(2, ProfileDeepExhibit.cyclesLine(
                summary.cycles, summary.assessedCycles, german())));
        lines.addView(evidenceRow(3, decisionRetentionLine()));
        SessionEvidence sessions = SessionEvidence.parse(a.store.get(SessionEvidence.STORE_KEY, ""));
        String latest = sessions.latestPlanMillis > 0
                ? java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM,
                        german() ? Locale.GERMAN : Locale.UK)
                        .format(new java.util.Date(sessions.latestPlanMillis)) : "";
        lines.addView(evidenceRow(4, ProfileDeepExhibit.sessionLine(
                sessions.plansWithId, sessions.legacyEntries,
                sessions.reviews, latest, german())));
        lines.addView(evidenceRow(5, gameModelLine()));
        lines.addView(evidenceRow(6, ProfileDeepExhibit.notebookLine(
                a.store.getArray("notebook.entries").length(), german())));
        a.body.addView(lines);
        a.body.addView(AnalyseHubArt.rule(a));
        renderGoals();

        a.body.addView(exhibitPlate(plate("evidence-track"), true));
        a.body.addView(plaqueNote(lab("A finished quiz is a check at a point in time, not demonstrated understanding. The competency map above shows what the saved evidence can and cannot say.", "Ein fertiges Quiz ist eine Momentaufnahme, kein nachgewiesenes Verstehen. Die Kompetenzkarte oben zeigt, was die gespeicherten Nachweise sagen k\u00F6nnen \u2014 und was nicht.")));
        for (int i = 0; i < summary.tracks.size(); i++) {
            ProfileEvidence.Track track = summary.tracks.get(i);
            StringBuilder detail = new StringBuilder(ProfileDeepExhibit.trackLine(
                    track.quizzed, track.lessons, track.applied,
                    track.proficient, german()));
            if (!track.stage.isEmpty()) detail.append(lab("\nStage: ", "\nStufe: ")).append(track.stage);
            if (!track.strengths.isEmpty()) detail.append(lab("\n\nStrongest evidence: ", "\n\nSt\u00E4rkste Nachweise: ")).append(join(track.strengths));
            if (!track.revisit.isEmpty()) detail.append(lab("\n\nWorth revisiting (quiz below the revisit threshold): ", "\n\nErneut ansehen (Quiz unter der Wiederholungs-Schwelle): ")).append(join(track.revisit));
            // Demoted in this lane: the "What this track builds / How mastery is shown / Capstone /
            // Evidence basis" appendix duplicated the lesson content itself. The disclosure keeps
            // the evidence lines above; the curriculum detail stays where it belongs, in the lessons.
            a.body.addView(plaqueDisclosure(lab("Track ", "Weg ") + (i + 1) + " \u00B7 " + track.name, detail.toString()));
        }
    }

    /** The coach's own goals (spec 16). Stored on this device, never sent to Coach K. */
    private void renderGoals() {
        a.body.addView(exhibitPlate(plate("goals"), true));
        List<CoachGoals.Goal> goals = CoachGoals.read(a.store.get(CoachGoals.KEY, ""));
        if (goals.isEmpty()) {
            a.body.addView(plaqueNote(
                    ProfileDeepExhibit.goalsEmptyLine(CoachGoals.MAX_OPEN, german())));
        }
        for (int i = 0; i < goals.size(); i++) {
            final int index = i;
            CoachGoals.Goal goal = goals.get(i);
            // Notebook rows, not a card with two buttons per goal: one ruled line, the goal in
            // chalk, two quiet text actions at a 48dp touch height. Same behaviour, less noise.
            // Profile6: goals join the numbered plaque grammar
            // (muted numeral, italic goal, visible state caption);
            // Done/Reopen and Remove stay separate spoken stops.
            LinearLayout row = a.row(a);
            row.setTag("profile-goal-row");
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, PremiumUi.dp(a, 8), 0, PremiumUi.dp(a, 8));
            row.setMinimumHeight(PremiumUi.dp(a,
                    ProfileDeepExhibit.evidenceRowDp(
                            a.getResources().getConfiguration().fontScale)));
            TextView numeral = TrequoUi.text(a, String.format(Locale.ROOT, "%02d", i + 1), ProfileDeepExhibit.captionSp(fontScale()), ProfileHubArt.labelInk(), true);
            numeral.setTypeface(TrequoType.monoMedium(a));
            numeral.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(numeral, new LinearLayout.LayoutParams(
                    PremiumUi.dp(a, ProfileDeepExhibit.NUMERAL_WIDTH_DP), -2));
            LinearLayout words = a.column(a);
            TextView goalText = TrequoUi.text(a, goal.text, ProfileDeepExhibit.bodySp(fontScale()),
                    goal.done ? TrequoTheme.TEXT_MUTED : TrequoTheme.TEXT, false);
            goalText.setTypeface(EditorialUi.italic(a));
            words.addView(goalText);
            TextView goalState = EditorialUi.italic(a,
                    ProfileDeepExhibit.goalStateWord(goal.done, german()), ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
            goalState.setPadding(0, PremiumUi.dp(a, 2), 0, 0);
            words.addView(goalState);
            row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
            TextView done = TrequoUi.text(a,
                    ProfileDeepExhibit.goalActionWord(goal.done, german()), ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT, true);
            done.setMinHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
            done.setMinWidth(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
            done.setGravity(Gravity.CENTER);
            done.setClickable(true);
            TrequoA11y.buttonRole(done);
            done.setFocusable(true);
            done.setContentDescription(ProfileDeepExhibit.goalSpoken(goal.done, goal.text, german()));
            done.setOnClickListener(v -> {
                a.store.put(CoachGoals.KEY, CoachGoals.write(CoachGoals.toggleDone(CoachGoals.read(a.store.get(CoachGoals.KEY, "")), index)));
                a.showPage("profile");
            });
            row.addView(done);
            TextView remove = TrequoUi.text(a, "✕",
                    ProfileDeepExhibit.removeGlyphSp(
                            a.getResources().getConfiguration()
                                    .fontScale),
                    TrequoTheme.TEXT_MUTED, true);
            remove.setMinHeight(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
            remove.setMinWidth(PremiumUi.dp(a, TrequoTokens.TOUCH_MIN_DP));
            remove.setGravity(Gravity.CENTER);
            remove.setClickable(true);
            TrequoA11y.buttonRole(remove);
            remove.setFocusable(true);
            remove.setContentDescription(ProfileDeepExhibit.goalRemoveSpoken(goal.text, german()));
            remove.setOnClickListener(v ->
                // Destructive, no undo (route audit (b) slice 7): the \u2715
                // sits beside Done, so confirm before the goal goes.
                ActivityStage.confirmSheetDestructive(a,
                        lab("Remove this goal?", "Dieses Ziel entfernen?"),
                        "\u201c" + goal.text + lab("\u201d will be removed from your goals. "
                                + "This cannot be undone.",
                                "\u201d wird aus deinen Zielen entfernt. "
                                + "Das kann nicht r\u00FCckg\u00E4ngig gemacht werden."),
                        lab("Remove", "Entfernen"), lab("Keep goal", "Ziel behalten"), () -> {
                            a.store.put(CoachGoals.KEY, CoachGoals.write(CoachGoals.remove(CoachGoals.read(a.store.get(CoachGoals.KEY, "")), index)));
                            a.showPage("profile");
                        }));
            row.addView(remove);
            a.body.addView(row);
            if (i < goals.size() - 1) a.body.addView(AnalyseHubArt.rule(a));
        }
        if (CoachGoals.openCount(goals) < CoachGoals.MAX_OPEN && goals.size() < CoachGoals.MAX_TOTAL) {
            EditText input = addPlaqueEdit(a.body,
                    lab("New goal", "Neues Ziel"),
                    lab("A goal, for example: ask better questions in training", "Ein Ziel, zum Beispiel: bessere Fragen im Training stellen"));
            // Secondary, not primary (10/10 polish, 4 Dec 2026): the next-step pill above is this
            // screen's one primary action; adding a goal is a quiet admin act, not a second one.
            a.body.addView(plaqueAction(lab("Add goal", "Ziel hinzuf\u00FCgen"), "", () -> {
                String text = input.getText().toString();
                if (CoachGoals.clean(text).isEmpty()) { a.toast(lab("Write a goal first.", "Schreibe zuerst ein Ziel.")); return; }
                List<CoachGoals.Goal> current = CoachGoals.read(a.store.get(CoachGoals.KEY, ""));
                List<CoachGoals.Goal> next = CoachGoals.add(current, text, System.currentTimeMillis());
                if (next.size() == current.size()) { a.toast(lab("That goal is already listed.", "Dieses Ziel steht schon auf der Liste.")); return; }
                a.store.put(CoachGoals.KEY, CoachGoals.write(next));
                a.showPage("profile");
            }), new LinearLayout.LayoutParams(-1, -2));
        } else if (CoachGoals.openCount(goals) >= CoachGoals.MAX_OPEN) {
            a.body.addView(plaqueNote(
                    ProfileDeepExhibit.goalsFullLine(CoachGoals.MAX_OPEN, german())));
        }
        a.body.addView(plaqueNote(lab("Goals stay on this device and are not sent to Coach K.", "Ziele bleiben auf diesem Ger\u00E4t und gehen nicht an Coach K.")));
    }

    /** Counts only. Depends on GameModelSummary from the Game Model lane (not in the 30664ea snapshot when written). */
    private String gameModelLine() {
        try {
            GameModelSummary g = GameModelSummary.read(key -> a.store.get(key, ""));
            if (g.totalLines == 0) return lab("Game Model: no principles written yet.",
                    "Spielmodell: noch keine Prinzipien geschrieben.");
            if (german()) {
                return "Spielmodell: " + g.areasWithText + " Bereiche haben Text \u00B7 "
                        + g.principlesLinked + " Prinzipien mit \u00DCbungen, Szenarien oder "
                        + "Lektionen verkn\u00FCpft \u00B7 " + g.orphans
                        + " Verkn\u00FCpfungen m\u00FCssen neu gesetzt werden \u00B7 " + g.scenarios
                        + " gespeicherte Szenarien. Nur Z\u00E4hlwerte, keine Bewertung von "
                        + "Qualit\u00E4t oder Zusammenhang.";
            }
            return "Game Model: " + g.areasWithText + " areas have text \u00B7 " + g.principlesLinked
                    + " principles linked to drills, scenarios or lessons \u00B7 " + g.orphans + " links need relinking \u00B7 "
                    + g.scenarios + " saved scenarios. Counts only, not a rating of quality or coherence.";
        } catch (RuntimeException e) {
            return lab("Game Model: counts could not be read.",
                    "Spielmodell: Z\u00E4hlwerte konnten nicht gelesen werden.");
        }
    }

    /** Retention evidence from the Decision Trainer's own spaced reviews, plus the lesson recall schedule. */
    private String decisionRetentionLine() {
        try {
            JSONArray scenarios = new JSONObject(DecisionTrainerScreen.readAsset(a, "decision_scenarios.json")).optJSONArray("scenarios");
            DecisionEngine engine = new DecisionEngine(scenarios, new StoreKeyValue(a.store));
            int lessonDue = LessonReview.dueLessons(a.lessonIds(), new StoreKeyValue(a.store),
                    System.currentTimeMillis()).size();
            String lessons = german()
                    ? "Lektions-Wiederholung: " + (lessonDue == 0 ? "nichts f\u00E4llig"
                            : lessonDue + (lessonDue == 1 ? " Lektion ist" : " Lektionen sind")
                            + " f\u00E4llig") + " zur Wiederholung."
                    : "Lesson recall: " + (lessonDue == 0 ? "nothing due" : lessonDue
                            + (lessonDue == 1 ? " lesson is" : " lessons are") + " due") + " for review.";
            if (!engine.hasAttempts()) return lab(
                    "No Decision Trainer practice yet, so no review schedule. ",
                    "Noch keine \u00DCbung im Entscheidungs-Trainer, also kein Wiederholungsplan. ") + lessons;
            int due = engine.dueReviewCount(System.currentTimeMillis());
            if (german()) {
                return due > 0 ? "Plan des Entscheidungs-Trainers: " + due
                        + (due == 1 ? " Situation ist" : " Situationen sind")
                        + " f\u00E4llig zur Wiederholung. " + lessons
                        + " Ein Plan, kein Ma\u00DF f\u00FCr das, was du beh\u00E4ltst."
                        : "Plan des Entscheidungs-Trainers: nichts f\u00E4llig zur Wiederholung. "
                        + lessons + " Ein Plan, kein Ma\u00DF f\u00FCr das, was du beh\u00E4ltst.";
            }
            return due > 0 ? "Decision Trainer schedule: " + due + (due == 1 ? " situation is" : " situations are") + " due for review. "
                    + lessons + " A schedule, not a measure of what you retain."
                    : "Decision Trainer schedule: nothing due for review. " + lessons + " A schedule, not a measure of what you retain.";
        } catch (Exception e) {
            return lab("Decision Trainer retention could not be read.",
                    "Wiederholung des Entscheidungs-Trainers konnte nicht gelesen werden.");
        }
    }

    private static String join(List<String> items) {
        StringBuilder out = new StringBuilder();
        for (String item : items) {
            if (out.length() > 0) out.append("; ");
            out.append(item);
        }
        return out.toString();
    }

    /** Growth & progress, as a section of the Profile page: mastery landscape, workflow growth, practice, lesson evidence. */
    private void renderGrowthSection() {
        a.body.addView(exhibitPlate(plate("growth"), true));
        /* Mastery histogram from the single-pass progress snapshot, not a separate full scan. */
        int[] levels = a.snapshotProgress().levels;
        LinearLayout masteryCard = plaqueBody();
        masteryCard.setTag("profile-mastery-plaque");
        int masterySp = ProfileDeepExhibit.doorTitleSp(24,
                widthDp(), fontScale());
        TextView masteryTitle = TrequoUi.text(a, plate("mastery"),
                masterySp, TrequoTheme.TEXT, true);
        ExhibitRoom.exhibitHeadline(masteryTitle, masterySp);
        TrequoA11y.heading(masteryTitle);
        masteryCard.addView(masteryTitle);
        masteryCard.addView(new PremiumVisuals.MasteryChart(a, levels),
                new LinearLayout.LayoutParams(-1, PremiumVisuals.masteryHeight(a)));
        a.body.addView(masteryCard);
        renderWorkflowGrowth();
        a.body.addView(exhibitPlate(plate("recommended"), true));
        JSONObject next = a.nextLesson();
        if (next != null) a.body.addView(plaqueAction(next.optString("name"), a.getString(R.string.deep_profile_continue_evidence), () -> a.learn.openLesson(next.optString("id"))));
        renderPracticeHistory(a.lessonIds());
        a.body.addView(exhibitPlate(plate("lesson-evidence"), true));
        List<String> evidenceLines = new ArrayList<>();
        for (String id : a.lessonIds()) {
            int level = a.store.getInt("mastery." + id, 0);
            String quiz = a.store.get(id.startsWith("l") ? "quiz." + id : "", "not assessed");
            String response = a.store.get("answer." + id, "");
            if (level > 0 || !quiz.equals("not assessed") || !response.isEmpty()) {
                /* Only lessons with activity are read, one copy each — not the whole tree. */
                JSONObject lesson = a.curriculum == null ? null : a.curriculum.lesson(id);
                evidenceLines.add((lesson == null ? "" : lesson.optString("title")) + " \u00B7 " + ProfileDeepExhibit.masteryWord(level, german())
                        + lab(" \u00B7 quiz ", " \u00B7 Quiz ")
                        + ProfileDeepExhibit.quizStateWord(quiz, german())
                        + lab(" \u00B7 assessed practice passes ", " \u00B7 bestandene Praxis-Bewertungen ")
                        + a.store.getInt("practice." + id, 0));
            }
        }
        int evidenceShown = Math.min(evidenceLines.size(), 6);
        for (int i = 0; i < evidenceShown; i++) a.body.addView(evidenceRow(i + 1, evidenceLines.get(i)));
        if (evidenceLines.size() > evidenceShown) {
            StringBuilder rest = new StringBuilder();
            for (int i = evidenceShown; i < evidenceLines.size(); i++) {
                if (rest.length() > 0) rest.append("\n\n");
                rest.append(evidenceLines.get(i));
            }
            a.body.addView(plaqueDisclosure(ProfileDeepExhibit.showMoreLine(
                    evidenceLines.size() - evidenceShown, true, german()), rest.toString()));
        }
    }

    /** Practice attempts LearnHub already stores, as AI estimates with their real timestamps. Answer and artifact text are never shown here. */
    private void renderPracticeHistory(List<String> lessonIds) {
        List<AssessmentHistory.Entry> entries = AssessmentHistory.collect(lessonIds, new StoreKeyValue(a.store), 40);
        a.body.addView(exhibitPlate(plate("practice-history"), true));
        if (entries.isEmpty()) {
            a.body.addView(plaqueEmpty(
                    R.string.guided_profile_practice_title,
                    R.string.guided_profile_practice_body,
                    R.string.guided_profile_practice_action,
                    () -> a.showPage("learn")));
            return;
        }
        a.body.addView(plaqueNote(lab("Each line is an AI estimate made at the time of that attempt. It is not a validated score. Only the last 10 attempts per lesson are kept, so older ones may be gone.",
                    "Jede Zeile ist eine KI-Sch\u00E4tzung aus der Zeit jenes Versuchs. Sie ist keine gepr\u00FCfte Note. Nur die letzten 10 Versuche je Lektion bleiben, \u00E4ltere k\u00F6nnen fehlen.")));
        int shown = Math.min(entries.size(), 5);
        StringBuilder rest = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            String line = historyLine(entries.get(i));
            if (i < shown) a.body.addView(evidenceRow(i + 1, line));
            else {
                if (rest.length() > 0) rest.append("\n\n");
                rest.append(line);
            }
        }
        if (entries.size() > shown) a.body.addView(plaqueDisclosure(
                ProfileDeepExhibit.showMoreLine(
                        entries.size() - shown, false, german()),
                rest.toString()));
    }

    private String historyLine(AssessmentHistory.Entry entry) {
        JSONObject lesson = a.curriculum == null ? null : a.curriculum.lesson(entry.lessonId);
        String date = entry.at > 0 ? java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT,
                german() ? Locale.GERMAN : Locale.UK)
                .format(new java.util.Date(entry.at)) : "";
        String title = lesson == null ? "" : lesson.optString("title");
        return ProfileDeepExhibit.historyLine(
                title.isEmpty() ? entry.lessonId : title,
                entry.module, date, entry.passed, entry.hasScores,
                entry.application, entry.specificity, entry.evidence,
                entry.reflection, german());
    }

    void renderWorkflowGrowth() {
        JSONObject cycle = a.analyse.activeWorkflow();
        if (cycle != null) {
            JSONObject stages = cycle.optJSONObject("stages");
            int completed = stages == null ? 0 : (stages.has("match") ? 1 : 0) + (stages.has("board") ? 1 : 0)
                    + (stages.has("session") ? 1 : 0) + (stages.has("gameModel") ? 1 : 0);
            a.body.addView(exhibitPlate(plate("coaching-cycle") + " \u00B7 " + completed + lab("/4 evidence steps", "/4 Nachweis-Schritte"), true));
            a.body.addView(new PremiumVisuals.CycleProgress(a, new boolean[]{
                    stages != null && stages.has("match"), stages != null && stages.has("board"),
                    stages != null && stages.has("session"), stages != null && stages.has("gameModel")
            }), new LinearLayout.LayoutParams(-1, PremiumVisuals.cycleHeight(a)));
            a.body.addView(plaqueDisclosure(
                    lab("Current coaching challenge", "Aktuelle Coaching-Herausforderung"),
                    cycle.optString("problem")
                    + lab("\n\nSaved artifacts and reflection are practice evidence, not an AI-graded mastery score.",
                            "\n\nGespeicherte Artefakte und Reflexion sind Praxis-Nachweise, keine KI-bewertete Meisterschaftsnote.")));
            a.analyse.renderCycleEvidence(cycle, 4);
            String next = a.analyse.workflowNextPage(cycle);
            if ("growth".equals(next)) {
                EditText reflection = addPlaqueEdit(a.body,
                        lab("Reflection", "Reflexion"),
                        lab("What would you keep, change or look for next time?", "Was w\u00FCrdest du behalten, \u00E4ndern oder n\u00E4chstes Mal suchen?"));
                reflection.setMinLines(3);
                DraftField.attach(a.store, reflection, "cycle.reflection");
                a.body.addView(plaqueAction(lab("Complete cycle with reflection", "Zyklus mit Reflexion abschlie\u00DFen"), "", () -> completeWorkflowCycle(cycle, reflection.getText().toString())));
            } else {
                a.body.addView(plaqueAction(lab("Continue to ", "Weiter zu ") + a.analyse.workflowStepName(next) + " \u2192", "", () -> a.showPage(next)));
            }
        } else {
            a.body.addView(exhibitPlate(plate("coaching-cycles"), true));
            a.body.addView(plaqueAction(lab("Start a coaching cycle", "Einen Coaching-Zyklus starten"),
                    lab("Match evidence \u2192 board \u2192 session \u2192 game model",
                            "Spiel-Nachweise \u2192 Tafel \u2192 Einheit \u2192 Spielmodell"),
                    () -> a.showPage("analyse")));
        }
        JSONArray history = a.store.getArray("workflow.cycles");
        int shown = 0;
        for (int i = history.length() - 1; i >= 0 && shown < 5; i--) {
            JSONObject saved = history.optJSONObject(i);
            if (saved == null) continue;
            // Profile15: earlier cycles fold behind a plaque
            // door (serif room name, the stored problem as its
            // italic summary), not CompactSection chrome; the
            // latest cycle stays open under a serif headline.
            // Same stored text, fields and assess door below.
            LinearLayout cycleCard = plaqueBody();
            int problemSp = ProfileDeepExhibit.doorTitleSp(24,
                    widthDp(), fontScale());
            TextView problem = TrequoUi.text(a,
                    saved.optString("problem"), problemSp,
                    TrequoTheme.TEXT, true);
            ExhibitRoom.exhibitHeadline(problem, problemSp);
            TrequoA11y.heading(problem);
            cycleCard.addView(problem);
            TextView reflectionLine = EditorialUi.italic(a,
                    lab("Reflection: ", "Reflexion: ")
                            + saved.optString("reflection"), ProfileDeepExhibit.recordSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
            reflectionLine.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
            cycleCard.addView(reflectionLine);
            JSONObject assessment = saved.optJSONObject("assessment");
            if (assessment != null) {
                JSONObject rubric = assessment.optJSONObject("rubric");
                if (rubric != null) {
                    TextView rubricLine = EditorialUi.italic(a,
                        lab("AI estimate from the saved evidence, not a validated score. Application ",
                            "KI-Sch\u00E4tzung aus den gespeicherten Nachweisen, keine gepr\u00FCfte Note. Anwendung ")
                            + rubric.optString("application") + lab("/10 \u00B7 Reasoning ", "/10 \u00B7 Begr\u00FCndung ")
                            + rubric.optString("reasoning") + lab("/10 \u00B7 Evidence ", "/10 \u00B7 Nachweise ")
                            + rubric.optString("evidence")
                            + lab("/10 \u00B7 Transfer ", "/10 \u00B7 Transfer-Leistung ")
                            + rubric.optString("transfer") + "/10", ProfileDeepExhibit.recordSp(fontScale()), TrequoTheme.TEXT);
                    rubricLine.setPadding(0, PremiumUi.dp(a, 8), 0, 0);
                    cycleCard.addView(rubricLine);
                }
                TextView feedbackLine = EditorialUi.italic(a,
                        assessment.optString("feedback"), ProfileDeepExhibit.recordSp(fontScale()), TrequoTheme.TEXT_SECONDARY);
                feedbackLine.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
                cycleCard.addView(feedbackLine);
                TextView honestyLine = EditorialUi.italic(a,
                        lab("Coaching feedback only; not a mastery score or pass/fail decision.",
                        "Nur Coaching-Feedback; keine Meisterschaftsnote und keine Bestehen/Nicht-bestehen-Entscheidung."), ProfileDeepExhibit.captionSp(fontScale()), TrequoTheme.TEXT_MUTED);
                honestyLine.setPadding(0, PremiumUi.dp(a, 4), 0, 0);
                cycleCard.addView(honestyLine);
            }
            EditText scenario = addPlaqueEdit(cycleCard,
                    lab("Changed-condition scenario", "Szenario mit ge\u00E4nderten Bedingungen"),
                    lab("Changed-condition scenario (opponent, space or player numbers)", "Szenario mit ge\u00E4nderten Bedingungen (Gegner, Raum oder Spielerzahlen)"));
            scenario.setMinLines(2);
            scenario.setText(assessment == null ? "" : assessment.optString("scenario"));
            EditText adaptation = addPlaqueEdit(cycleCard,
                    lab("Your adaptation", "Deine Anpassung"),
                    lab("How would you adapt, and what evidence would guide you?", "Wie w\u00FCrdest du dich anpassen, und welche Nachweise w\u00FCrden dich leiten?"));
            adaptation.setMinLines(3);
            adaptation.setText(assessment == null ? "" : assessment.optString("response"));
            TextView status = plaqueLiveStatus();
            cycleCard.addView(status);
            Button assess = a.button(assessment == null
                    ? lab("Assess cycle & transfer with Coach K", "Zyklus & Transfer mit Coach K bewerten")
                    : lab("Reassess with Coach K", "Mit Coach K neu bewerten"), () -> {});
            // Plaque anatomy on the one real Button (its enabled
            // state is load-bearing): no slab, headline ink,
            // hairline above via the body, 72dp floor.
            assess.setBackgroundColor(Color.TRANSPARENT);
            assess.setTextColor(TrequoTheme.TEXT);
            assess.setTypeface(TrequoType.headline(a));
            assess.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            assess.setMinHeight(PremiumUi.dp(a, ProfileDeepExhibit.PLAQUE_ROW_DP));
            assess.setTag("profile-plaque-action");
            assess.setOnClickListener(v -> {
                assess.setEnabled(false);
                status.setText(status.getContext().getString(R.string.lint_profile_coachk_assessing));
                assessWorkflowCycle(saved, scenario.getText().toString(), adaptation.getText().toString(), status, assess);
            });
            cycleCard.addView(AnalyseHubArt.rule(a));
            cycleCard.addView(assess);
            if (shown == 0) {
                a.body.addView(cycleCard);
            } else {
                View earlier = plaqueDrawer(
                        lab("Earlier coaching cycle", "Fr\u00FCherer Coaching-Zyklus"),
                        clip(saved.optString("problem"), 70),
                        cycleCard, "profile-plaque-disclosure-door");
                earlier.setTag("profile-earlier-cycle");
                a.body.addView(earlier);
            }
            shown++;
        }
    }

    void assessWorkflowCycle(JSONObject cycle, String scenario, String response,
                                     TextView status, Button assessButton) {
        String changedCondition = scenario == null ? "" : scenario.trim();
        String adaptation = response == null ? "" : response.trim();
        if (changedCondition.length() < 20 || adaptation.length() < 20) {
            status.setText(status.getContext().getString(R.string.lint_profile_add_scenario));
            assessButton.setEnabled(true);
            return;
        }
        try {
            JSONObject evidence = workflowAssessmentEvidence(cycle, changedCondition, adaptation);
            String evidenceText = evidence.toString();
            if (evidenceText.length() > 3500) {
                status.setText(status.getContext().getString(R.string.lint_profile_cycle_too_large));
                assessButton.setEnabled(true);
                return;
            }
            String prompt = "Assess only this completed coaching cycle and its response to a changed condition. Return valid JSON with numeric 0-10 application, reasoning, evidence and transfer scores plus concise, specific feedback. Score evidence only from the saved match events and artifacts. Score transfer from adaptation to the changed condition. Separate observations from interpretation. Do not assign mastery or claim match performance improved. Evidence JSON: "
                    + evidenceText;
            callCoach(prompt, "cycle-assessor", reply -> {
                try {
                    JSONObject result = a.rubricJson(reply, "application", "reasoning", "evidence", "transfer", "feedback");
                    JSONObject rubric = new JSONObject();
                    for (String key : new String[]{"application", "reasoning", "evidence", "transfer"}) {
                        Object rawScore = result.opt(key);
                        if (!(rawScore instanceof Number)) throw new JSONException("Cycle assessment score is missing: " + key);
                        double score = ((Number) rawScore).doubleValue();
                        if (Double.isNaN(score) || score < 0 || score > 10) {
                            throw new JSONException("Cycle assessment score is out of range: " + key);
                        }
                        rubric.put(key, score);
                    }
                    String feedback = result.optString("feedback", "").trim();
                    if (feedback.isEmpty()) throw new JSONException("Cycle assessment feedback is missing.");
                    JSONObject savedAssessment = new JSONObject()
                            .put("rubric", rubric)
                            .put("feedback", feedback)
                            .put("scenario", changedCondition)
                            .put("response", adaptation)
                            .put("assessedAt", System.currentTimeMillis());
                    saveCompletedWorkflowAssessment(cycle.optString("id"), savedAssessment);
                    if ("growth".equals(a.page)) a.showPage("growth");
                    else status.setText(status.getContext().getString(R.string.lint_profile_assessment_saved));
                } catch (JSONException e) {
                    status.setText(status.getContext().getString(R.string.lint_profile_invalid_rubric, e.getMessage()));
                    assessButton.setEnabled(true);
                }
            }, error -> {
                status.setText(status.getContext().getString(R.string.lint_profile_assessment_failed, error.getMessage()));
                assessButton.setEnabled(true);
            });
        } catch (JSONException e) {
            status.setText(status.getContext().getString(R.string.lint_profile_prepare_failed, e.getMessage()));
            assessButton.setEnabled(true);
        }
    }

    JSONObject workflowAssessmentEvidence(JSONObject cycle, String scenario, String response) throws JSONException {
        JSONObject stages = cycle.optJSONObject("stages");
        JSONObject matchStage = stages == null ? null : stages.optJSONObject("match");
        JSONObject match = matchStage == null ? null : matchStage.optJSONObject("artifact");
        JSONObject boardStage = stages == null ? null : stages.optJSONObject("board");
        JSONObject boardArtifact = boardStage == null ? null : boardStage.optJSONObject("artifact");
        JSONObject boardSnapshot = boardArtifact == null ? null : boardArtifact.optJSONObject("snapshot");
        JSONObject sessionStage = stages == null ? null : stages.optJSONObject("session");
        JSONObject session = sessionStage == null ? null : sessionStage.optJSONObject("artifact");
        JSONObject modelStage = stages == null ? null : stages.optJSONObject("gameModel");
        JSONObject model = modelStage == null ? null : modelStage.optJSONObject("artifact");

        JSONArray recentEvents = new JSONArray();
        JSONArray events = match == null ? null : match.optJSONArray("events");
        if (events != null) {
            for (int i = Math.max(0, events.length() - 2); i < events.length(); i++) {
                JSONObject event = events.optJSONObject(i);
                if (event != null) recentEvents.put(new JSONObject()
                        .put("type", clip(event.optString("type"), 30))
                        .put("team", clip(event.optString("team"), 10))
                        .put("period", event.optInt("period", 1))
                        .put("minute", event.optInt("minute"))
                        .put("zone", clip(event.optString("zone"), 30)));
            }
        }
        JSONArray boardPhases = new JSONArray();
        JSONArray phases = boardSnapshot == null ? null : boardSnapshot.optJSONArray("phases");
        if (phases != null) {
            for (int i = 0; i < Math.min(2, phases.length()); i++) {
                JSONObject phase = phases.optJSONObject(i);
                if (phase == null) continue;
                JSONArray arrows = phase.optJSONArray("arrows");
                JSONArray actions = new JSONArray();
                if (arrows != null && arrows.length() > 0) {
                    JSONObject arrow = arrows.optJSONObject(0);
                    if (arrow != null) actions.put(new JSONObject()
                            .put("type", clip(arrow.optString("type"), 16))
                            .put("from", workflowPoint(arrow.opt("from")))
                            .put("to", workflowPoint(arrow.opt("to"))));
                }
                boardPhases.put(new JSONObject().put("name", clip(phase.optString("name"), 32)).put("actions", actions));
            }
        }
        JSONArray sessionBlocks = new JSONArray();
        JSONArray blocks = session == null ? null : session.optJSONArray("blocks");
        if (blocks != null) {
            for (int i = 0; i < Math.min(2, blocks.length()); i++) {
                JSONObject block = blocks.optJSONObject(i);
                if (block != null) sessionBlocks.put(new JSONObject()
                        .put("name", clip(block.optString("name"), 80))
                        .put("focus", clip(block.optString("focus"), 80))
                        .put("minutes", block.optInt("minutes")));
            }
        }
        return new JSONObject()
                .put("problem", clip(cycle.optString("problem"), 220))
                .put("match", new JSONObject()
                        .put("eventCount", match == null ? 0 : match.optInt("eventCount", recentEvents.length()))
                        .put("events", recentEvents))
                .put("board", new JSONObject()
                        .put("phases", boardPhases)
                        .put("rationale", clip(boardArtifact == null ? "" : boardArtifact.optString("rationale"), 220)))
                .put("session", new JSONObject()
                        .put("title", clip(session == null ? "" : session.optString("title"), 80))
                        .put("objective", clip(session == null ? "" : session.optString("objective"), 140))
                        .put("blocks", sessionBlocks)
                        .put("rationale", clip(session == null ? "" : session.optString("rationale"), 220)))
                .put("gameModel", new JSONObject()
                        .put("phase", clip(model == null ? "" : model.optString("phase"), 32))
                        .put("principle", clip(model == null ? "" : model.optString("principle"), 220)))
                .put("reflection", clip(cycle.optString("reflection"), 320))
                .put("transferSituation", clip(scenario, 300))
                .put("transferResponse", clip(response, 450));
    }

    JSONArray workflowPoint(Object value) throws JSONException {
        JSONArray point = new JSONArray();
        if (!(value instanceof JSONArray)) return point;
        JSONArray source = (JSONArray) value;
        for (int i = 0; i < Math.min(2, source.length()); i++) {
            double coordinate = source.optDouble(i, Double.NaN);
            if (!Double.isNaN(coordinate) && !Double.isInfinite(coordinate)) point.put(coordinate);
        }
        return point;
    }

    void saveCompletedWorkflowAssessment(String cycleId, JSONObject assessment) throws JSONException {
        JSONArray history = a.store.getArray("workflow.cycles");
        JSONArray updated = new JSONArray();
        boolean found = false;
        for (int i = 0; i < history.length(); i++) {
            JSONObject cycle = history.optJSONObject(i);
            if (cycle != null && cycleId.equals(cycle.optString("id"))) {
                cycle.put("assessment", assessment);
                updated.put(cycle);
                found = true;
            } else {
                updated.put(history.opt(i));
            }
        }
        if (!found) throw new JSONException("Completed coaching cycle not found.");
        a.store.put("workflow.cycles", updated.toString());
    }

    void completeWorkflowCycle(JSONObject cycle, String reflection) {
        String text = reflection == null ? "" : reflection.trim();
        if (text.length() < 20) {
            a.toast(lab("Write a reflection of at least 20 characters.", "Schreibe eine Reflexion mit mindestens 20 Zeichen."));
            return;
        }
        if (!"growth".equals(a.analyse.workflowNextPage(cycle))) {
            a.toast(lab("Complete the Board, Session and Game Model steps before reflecting.", "Schlie\u00DFe die Schritte Tafel, Einheit und Spielmodell ab, bevor du reflektierst."));
            return;
        }
        try {
            cycle.put("reflection", text);
            cycle.put("completedAt", System.currentTimeMillis());
            cycle.put("updatedAt", System.currentTimeMillis());
            cycle.put("status", "completed");
            JSONArray history = a.store.getArray("workflow.cycles");
            history.put(cycle);
            while (history.length() > 20) history.remove(0);
            a.store.put("workflow.cycles", history.toString());
            a.store.put("workflow.active", "");
            DraftField.clear(a.store, "cycle.reflection");
            a.showPage("growth");
        } catch (JSONException e) {
            a.toastError(lab("Could not complete the coaching cycle: ", "Coaching-Zyklus konnte nicht abgeschlossen werden: ") + e.getMessage());
        }
    }

    // ---- Phase 6 split delegates (same names/signatures as before) ----

    void renderCloudSync() {
        guardSection("cloud-sync", syncSection::render, true);
    }

    void renderNotebook(String query) {
        guardSection("notebook",
                () -> notebookSection.render(query), true);
    }

    String needleFor(EditText field) { return notebookSection.needleFor(field); }

    void addNotebookCard(LinearLayout parent, String label, String content, String action) {
        notebookSection.addNotebookCard(parent, parent.getChildCount() + 1, label, content, action);
    }

    String buildCoachContext() { return coachSection.buildCoachContext(); }

    /** Versioned: earlier switches (coach.share.notes, coach.share.v2) covered fewer categories, so their values are never read and a user who had sharing on must opt in again to the wider scope shown on this screen. Default off. */
    static final String COACH_SHARE_KEY = "coach.share.v3";

    String clip(String value, int limit) { return ProfileCoachSection.clip(value, limit); }

    String recentArray(String key, int limit) { return coachSection.recentArray(key, limit); }

    String modeName(String label) { return coachSection.modeName(label); }

    void callCoach(String question, String mode, ReplyCallback callback) {
        coachSection.callCoach(question, mode,
                reply -> callback.onReply(reply));
    }

    void callCoach(String question, String mode, ReplyCallback callback,
                   CoachFailureCallback failureCallback) {
        coachSection.callCoach(question, mode,
                reply -> callback.onReply(reply),
                error -> failureCallback.onError(error));
    }

    interface ReplyCallback {
        void onReply(String reply);
    }

    interface CoachFailureCallback {
        void onError(Exception error);
    }
}
