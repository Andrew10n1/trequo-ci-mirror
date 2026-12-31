package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Editorial reader: a lesson as a long-form magazine feature on dark purple with serif text.
 * Reads the same curriculum lesson as the Lesson screen and adds no content. Text size and the reading position are stored under new
 * keys only (reader.size, reader.pos.LESSONID). Native Views only.
 *
 * <p>Magazine transformation (Lane B, 3 Dec 2026): the reader is the lesson's feature article —
 * the Dweller reference in the owner's set. What changed: the "IN THIS LESSON" timeline is now
 * tappable (each row scrolls to its scene), and the article closes with one gold pill back to
 * the lesson, so the reader never strands the learner. The lesson photograph is always real:
 * the track photo when it reads as learning, otherwise hero_lesson (already in the APK) —
 * never a placeholder, never a generated image (see LearnHub.trackHeroRes and the Lane B
 * MANIFEST for the photo audit). Notes, highlights, bookmarks, text size, reading position and
 * the optional knowledge check are unchanged.
 *
 * <p>Purple direction (T3, 4 Dec 2026 — owner, supersedes the earlier Match Centre direction):
 * the reader is a magazine feature with an FM "analyst notes" margin — serif headline, purple
 * rules, violet kickers — on the dark violet paper theme (BG #201438, surfaces #281A3E / #2C1C44,
 * border #4A2E68, text #F3EDF8 / #D9CDEA / #9C8BB5, violet accent #B896FF). The ivory
 * "paper mode" page is gone: the whole app is dark purple now (the paper-mode decision of
 * 29 Nov 2026 is flagged for owner confirmation in the lane RECORD.md). The notes affordance
 * is the analyst margin: tap a paragraph to write a note, long-press to highlight; paragraphs
 * with notes carry the gold NOTE marker. All colours come from {@code TrequoTheme} tokens —
 * the old constant names stay so the call sites do not churn, but their values are tokens now
 * (see the palette block below). The pull quote's text was the page background colour and
 * would have vanished on the dark page; it is theme text now. No behaviour, key or copy changed.
 * Not compiled, run or seen on a device (no toolchain here).
 */
public class EditorialReaderActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    // Audit P1-09/P1-14: process-death / recreation keeps the reading place.
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        ActivityShell.save(out, findViewById(android.R.id.content));
    }

    @Override protected void onRestoreInstanceState(Bundle in) {
        super.onRestoreInstanceState(in);
        ActivityShell.restore(in, findViewById(android.R.id.content));
    }

    private static android.widget.ScrollView firstScroll(android.view.View v) {
        if (v instanceof android.widget.ScrollView) {
            return (android.widget.ScrollView) v;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView s = firstScroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    static final String EXTRA_LESSON = "lessonId";
    // Purple palette (T3, 4 Dec 2026) — token values, never literals. The old names stay so the
    // call sites do not churn; their meanings under purple:
    // IVORY = text on dark surfaces (theme text). INK = body text (theme text).
    // INK_SOFT = secondary text. RULE = hairlines (theme border).
    // ACCENT_INK = gold kickers (theme accent — soft gold once lane T1 lands the token rewrite).
    // HIGHLIGHT = a 25% gold wash for highlighted paragraphs. The page background is PAGE, not IVORY.
    // ACCENT_INK and HIGHLIGHT read the accent at class load; the reader is rebuilt on open, so a
    // palette change reaches it the next time it opens.
    static final int IVORY = TrequoTheme.TEXT, INK = TrequoTheme.TEXT, INK_SOFT = TrequoTheme.TEXT_SECONDARY,
            RULE = TrequoTheme.BORDER, ACCENT_INK = PremiumUi.CREAM,
            HIGHLIGHT = PremiumUi.ALPHA_25 | (PremiumUi.CREAM & PremiumUi.RGB_MASK);
    /** Page background: the purple base. */
    static final int PAGE = TrequoTheme.BG;
    /** Raised dark surfaces inside the reader (hero scrim, answer card, bookmark pill). Text on them is ivory. */
    static final int DARK = TrequoTheme.SURFACE_RAISED;
    static final String TAG_DARK = "editorial.dark";
    /** Tag on the closing pill that returns to the lesson. */
    static final String TAG_BACK_TO_LESSON = "editorial.backToLesson";
    private static final float[] SIZES = {15f, 17f, 19f, 22f};
    static final String TAG_PULL_QUOTE = "editorial.pullQuote";
    private static final String NOTE_PREFIX = "reader.notes.";
    private static final String CHECK_PREFIX = "reader.kc.";

    /** Optional inline one-question check. Null by default, so no check content is invented or shown. */
    private static KnowledgeCheckHook knowledgeCheckHook;

    private PitchCraftStore store;
    /** The curriculum, parsed once for this reader session. fill() used to construct a new
        CurriculumRepository twice per fill — one full 13.8 MB parse for the lesson and a second
        one just to find its track — and fill() runs again on every text-size change. */
    private CurriculumRepository curriculum;
    private SharedAsyncLoad.Handle curriculumLoad; // in-flight async parse (bugscan lane 2)
    private String lessonId = "";
    private ScrollView scroll;
    private LinearLayout page;
    private View progress;
    private int size;
    /** Scene header views in scene order, so the "IN THIS LESSON" timeline can scroll to them. */
    private final java.util.List<View> sceneAnchors = new java.util.ArrayList<>();

    static void open(Context from, String lessonId) {
        TrequoTheme.startScreen(from, new Intent(from, EditorialReaderActivity.class).putExtra(EXTRA_LESSON, lessonId));
    }

    /** Installs the optional one-question inline check provider. The default (null) renders nothing. */
    public static void setKnowledgeCheckHook(KnowledgeCheckHook hook) {
        knowledgeCheckHook = hook;
    }

    public static void clearKnowledgeCheckHook() {
        knowledgeCheckHook = null;
    }

    static KnowledgeCheckHook knowledgeCheckHookForTest() {
        return knowledgeCheckHook;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PitchCraftStore(this);
        lessonId = getIntent().getStringExtra(EXTRA_LESSON) == null ? "" : getIntent().getStringExtra(EXTRA_LESSON);
        size = Math.max(0, Math.min(SIZES.length - 1, store.getInt("reader.size", 1)));
        // Bugscan lane 2 (P1 ANR): no main-thread parse on a cold process.
        curriculum = CurriculumLoader.peek();
        if (curriculum != null) build();
        else loadCurriculumAsync();
    }

    private void loadCurriculumAsync() {
        setContentView(CurriculumLoader.loadingView(this));
        curriculumLoad = CurriculumLoader.loadAsync(this, new CurriculumLoader.Callback() {
            @Override public void onReady(CurriculumRepository repo) {
                if (isFinishing() || isDestroyed()) return;
                curriculum = repo;
                build();
            }
            @Override public void onError(Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                setContentView(CurriculumLoader.errorView(EditorialReaderActivity.this,
                        EditorialReaderActivity.this::loadCurriculumAsync,
                        () -> { curriculum = null; build(); }));
            }
        });
    }

    @Override protected void onDestroy() {
        if (curriculumLoad != null) curriculumLoad.cancel();
        super.onDestroy();
    }

    @Override protected void onPause() {
        super.onPause();
        savePositionForTest();
    }

    void savePositionForTest() {
        if (scroll != null && !lessonId.isEmpty()) store.put("reader.pos." + lessonId, String.valueOf(scroll.getScrollY()));
    }


    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(PAGE);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(PremiumUi.dp(this, 12), PremiumUi.dp(this, 6), PremiumUi.dp(this, 12), PremiumUi.dp(this, 6)); bar.setBackgroundColor(PremiumUi.DEEP);
        bar.addView(tool("\u2190", getString(R.string.uiux_back_lesson), v -> TrequoTheme.finishScreen(this)), new LinearLayout.LayoutParams(PremiumUi.dp(this, 64), PremiumUi.dp(this, 64)));
        // Quiet label: sentence case, untracked (was tracked caps).
        TextView where = text(AppLanguage.german(this) ? "Lektion" : "Lesson", 11f, INK_SOFT, Typeface.DEFAULT_BOLD);
        where.setLetterSpacing(0f);
        where.setGravity(Gravity.CENTER);
        where.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bar.addView(where, new LinearLayout.LayoutParams(0, -2, 1f));
        bar.addView(tool("A\u2212", AppLanguage.german(this) ? "Text kleiner" : "Smaller text", v -> setSize(size - 1)), new LinearLayout.LayoutParams(PremiumUi.dp(this, 64), PremiumUi.dp(this, 64)));
        bar.addView(tool("A+", AppLanguage.german(this) ? "Text größer" : "Larger text", v -> setSize(size + 1)), new LinearLayout.LayoutParams(PremiumUi.dp(this, 64), PremiumUi.dp(this, 64)));
        column.addView(bar);
        progress = new View(this);
        progress.setBackgroundColor(PremiumUi.CREAM);
        FrameLayout track = new FrameLayout(this);
        track.setBackgroundColor(RULE);
        track.addView(progress, new FrameLayout.LayoutParams(0, PremiumUi.dp(this, 2)));
        column.addView(track, new LinearLayout.LayoutParams(-1, PremiumUi.dp(this, 2)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, 0, 0, PremiumUi.dp(this, 40));
        scroll.addView(page, new FrameLayout.LayoutParams(-1, -2));
        scroll.getViewTreeObserver().addOnScrollChangedListener(this::updateProgress);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setTag(TAG_DARK);
        pill.setPadding(PremiumUi.dp(this, 8), 0, PremiumUi.dp(this, 8), 0);
        boolean deDock = AppLanguage.german(this);
        Button mark = tool(deDock ? "Stelle merken" : "Mark place", deDock ? "Diese Stelle merken" : "Bookmark this place", v -> bookmark());
        Button go = tool(deDock ? "Zur Markierung" : "Go to mark", deDock ? "Zur gemerkten Stelle" : "Go to your bookmark", v -> goToBookmark());
        for (Button pb : new Button[]{mark, go}) { pb.setTextColor(IVORY); pb.setTextSize(PremiumUi.CAPTION_SP); pb.setGravity(Gravity.CENTER); pb.setSingleLine(false); pb.setMinHeight(PremiumUi.dp(this, 64)); pb.setPadding(PremiumUi.dp(this, 14), PremiumUi.dp(this, 6), PremiumUi.dp(this, 14), PremiumUi.dp(this, 6)); }
        pill.addView(mark, new LinearLayout.LayoutParams(0, PremiumUi.dp(this, 64), 1f));
        View sep = new View(this);
        sep.setBackgroundColor(TrequoTheme.BORDER);
        pill.addView(sep, new LinearLayout.LayoutParams(PremiumUi.dp(this, 1), PremiumUi.dp(this, 22)));
        pill.addView(go, new LinearLayout.LayoutParams(0, PremiumUi.dp(this, 64), 1f));
        // Docked under the scroll area, so it never covers article text.
        // (Audit 4 Dec 2026: an earlier rounded fill + elevation were set above and then
        // immediately discarded here — dead code, removed; the bar is flat DARK.)
        pill.setBackground(hairlineFrame());
        pill.setTag("reader-dock");
        pill.setElevation(0);
        pill.setGravity(Gravity.CENTER);
        column.addView(pill, new LinearLayout.LayoutParams(-1, PremiumUi.dp(this, 64)));
        setContentView(root);
        ActivityShell.apply(this, root);
        TrequoTheme.applyPressFeedback(root);
        fill();
        int pos = 0;
        try { pos = Integer.parseInt(store.get("reader.pos." + lessonId, "0")); } catch (NumberFormatException ignored) { /* Corrupt saved reader position: restore from the top (pos stays 0). */ }
        final int restore = pos;
        scroll.post(() -> { scroll.scrollTo(0, restore); updateProgress(); });
    }

    private void bookmark() {
        store.put("reader.mark." + lessonId, String.valueOf(scroll.getScrollY()));
        PremiumUi.toast(this, AppLanguage.german(this) ? "Stelle gemerkt" : "Bookmarked");
    }

    private void goToBookmark() {
        String v = store.get("reader.mark." + lessonId, "");
        if (v.isEmpty()) { PremiumUi.toast(this, AppLanguage.german(this) ? "Noch keine Markierung. Stelle merken antippen." : "No bookmark yet. Tap Mark to set one."); return; }
        try { scroll.smoothScrollTo(0, Integer.parseInt(v)); } catch (NumberFormatException ignored) { /* Corrupt bookmark value: stay where the reader is. */ }
    }

    /** Smooth-scrolls the article so a scene header sits just under the top bar. */
    private void scrollToAnchor(View anchor) {
        if (scroll == null || anchor == null) return;
        int y = 0;
        View c = anchor;
        while (c != null && c != scroll) {
            y += c.getTop();
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        final int target = Math.max(0, y - PremiumUi.dp(this, 8));
        scroll.post(() -> scroll.smoothScrollTo(0, target));
    }

    /** Highlighted paragraph indexes, stored as a comma list under reader.hl.LESSONID. Long-press a paragraph to toggle. */
    private java.util.Set<Integer> highlights() {
        java.util.Set<Integer> out = new java.util.TreeSet<>();
        for (String part : store.get("reader.hl." + lessonId, "").split(",")) {
            try { if (!part.trim().isEmpty()) out.add(Integer.parseInt(part.trim())); } catch (NumberFormatException ignored) { /* Skip the corrupt highlight index, keep the valid ones. */ }
        }
        return out;
    }

    private int paragraphIndex;

    /**
     * A paragraph block: the text plus, when a note exists, a small note marker underneath. Tap opens the note editor;
     * long-press keeps the existing highlight toggle.
     */
    // LineBreaker.BREAK_STRATEGY_* are compile-time ints inlined at build;
    // setBreakStrategy itself is API 26 (= minSdk), so no API-29 call exists.
    @android.annotation.SuppressLint("InlinedApi")
    private View paragraph(String value, float sp, int color, Typeface face) {
        final int index = paragraphIndex++;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(value, sp, color, face);
        t.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_HIGH_QUALITY);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NORMAL);
        final boolean[] on = {highlights().contains(index)};
        if (on[0]) t.setBackgroundColor(HIGHLIGHT);
        String existing = note(index);
        t.setContentDescription(existing.isEmpty() ? value : value + ". Note: " + existing);
        t.setOnLongClickListener(v -> {
            java.util.Set<Integer> set = highlights();
            on[0] = !on[0];
            if (on[0]) set.add(index); else set.remove(index);
            StringBuilder sb = new StringBuilder();
            for (int i : set) { if (sb.length() > 0) sb.append(','); sb.append(i); }
            store.put("reader.hl." + lessonId, sb.toString());
            t.setBackgroundColor(on[0] ? HIGHLIGHT : Color.TRANSPARENT);
            TrequoA11y.announce(t, on[0] ? "Highlighted" : "Highlight removed");
            return true;
        });
        t.setOnClickListener(v -> editNote(index));
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        if (!existing.isEmpty()) {
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
            mlp.topMargin = TrequoTheme.space(this, 1);
            box.addView(noteMarker(), mlp);
        }
        return box;
    }

    /** The analyst-notes margin (T3): a paragraph with a note carries this gold marker under it. Tap the paragraph to read or write the note. */
    private TextView noteMarker() {
        TextView t = text(PremiumUi.sentenceCase("NOTE"), TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0f);
        t.setContentDescription(t.getContext().getString(R.string.cd_paragraph_has_note));
        return t;
    }

    /** Adds a paragraph and, if a provider is installed, the optional inline knowledge check after it. */
    private void addParagraph(String value, float sp, int topDp) {
        int index = paragraphIndex;
        add(paragraph(value, sp, INK, TrequoType.body(this)), topDp);
        addKnowledgeCheck(index);
    }

    private void addKnowledgeCheck(int afterParagraph) {
        KnowledgeCheckHook provider = knowledgeCheckHook != null ? knowledgeCheckHook : new ReaderQuizChecks(this);
        View check = provider.createCheck(this, lessonId, afterParagraph, new KnowledgeCheckHook.AnswerSink() {
            @Override public boolean isAnswered(String checkId) {
                return checkId != null && !checkId.isEmpty()
                        && !store.get(CHECK_PREFIX + lessonId + "." + checkId, "").isEmpty();
            }

            @Override public void onAnswered(String checkId, boolean correct) {
                if (checkId == null || checkId.isEmpty()) return;
                store.put(CHECK_PREFIX + lessonId + "." + checkId, correct ? "correct" : "incorrect");
            }
        });
        if (check != null) add(check, 16);
    }

    /** Notes for this lesson: one JSON object under reader.notes.LESSONID, keyed by paragraph index. */
    private JSONObject notes() {
        try {
            return new JSONObject(store.get(NOTE_PREFIX + lessonId, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /** Strict read for writers: the stored notes object, or null when the stored value is
        non-blank but cannot be parsed as a JSON object. Blank input is a genuinely empty
        store, not corruption. */
    static JSONObject parseNotesStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new JSONObject();
        try { return new JSONObject(raw); } catch (Exception e) { return null; }
    }

    private String note(int index) {
        return notes().optString(String.valueOf(index), "");
    }

    // Package-private so the corrupt-blob refusal is testable without driving the dialog.
    boolean saveNote(int index, String text) {
        if (parseNotesStrict(store.get(NOTE_PREFIX + lessonId, "{}")) == null) {
            // K15 (J11 class, 8th instance): a corrupt notes blob used to read as empty, so
            // saving one note overwrote the lesson's notes with only that note and wiped the
            // others. Refuse the write and leave the blob untouched instead; the caller
            // already reports failure ("Note could not be saved.") on false.
            android.util.Log.w("TrequoReader", "Reader note not saved: stored notes are corrupt, keeping the blob untouched");
            return false;
        }
        JSONObject all = notes();
        try {
            String key = String.valueOf(index);
            if (text == null || text.trim().isEmpty()) all.remove(key);
            else all.put(key, text.trim());
            store.put(NOTE_PREFIX + lessonId, all.toString());
            return true;
        } catch (Exception e) {
            android.util.Log.w("TrequoReader", "Reader note not saved for lesson '" + lessonId + "': " + e.getClass().getSimpleName());
            return false;
        }
    }

    private void editNote(final int index) {
        final EditText input = new EditText(this);
        input.setText(note(index));
        input.setHint("Write a note");
        input.setTextColor(INK);
        input.setHintTextColor(INK_SOFT);
        input.setTextSize(SIZES[size]);
        input.setTypeface(TrequoType.body(this));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setBackground(TrequoUi.fieldBackground(this, TrequoTheme.FIELD_FILL, TrequoTheme.FIELD_BORDER));
        int pad = TrequoTheme.space(this, 3);
        input.setPadding(pad, pad, pad, pad);
        ActivityStage.formSheet(this, "Note on this paragraph", input, "Save", () -> {
                    if (!saveNote(index, input.getText().toString())) {
                        ActivityStage.banner(this, "Note could not be saved.");
                    }
                    rerender();
                }, "Delete", () -> {
                    if (!saveNote(index, "")) {
                        ActivityStage.banner(this, "Note could not be deleted.");
                    }
                    rerender();
                }, "Cancel");
    }

    private void rerender() {
        if (scroll == null) return;
        int y = scroll.getScrollY();
        fill();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void setSize(int next) {
        int clamped = Math.max(0, Math.min(SIZES.length - 1, next));
        if (clamped == size) return;
        size = clamped;
        store.putInt("reader.size", size);
        rerender();
    }

    private void updateProgress() {
        View child = scroll.getChildAt(0);
        if (child == null) return;
        int range = Math.max(1, child.getHeight() - scroll.getHeight());
        float f = Math.max(0f, Math.min(1f, scroll.getScrollY() / (float) range));
        View parent = (View) progress.getParent();
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) progress.getLayoutParams();
        lp.width = Math.round(parent.getWidth() * f);
        progress.setLayoutParams(lp);
    }

    private Button tool(String label, String description, View.OnClickListener l) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextColor(INK);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumHeight(PremiumUi.dp(this, 48));
        b.setContentDescription(description);
        b.setOnClickListener(l);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(label.length() > 2 ? 14f : 22f);
        return b;
    }

    private TextView text(String value, float sp, int color, Typeface face) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setLineSpacing(0, 1.25f);
        t.setIncludeFontPadding(false);
        return t;
    }

    private void add(View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = PremiumUi.dp(this, topDp);
        lp.leftMargin = PremiumUi.dp(this, 24);
        lp.rightMargin = PremiumUi.dp(this, 24);
        page.addView(v, lp);
    }

    /** Square hairline exhibit frame (no radius, no gold): the
     *  framed scene/plaque grammar for hero, dock and closing. */
    private android.graphics.drawable.GradientDrawable hairlineFrame() {
        android.graphics.drawable.GradientDrawable d =
                new android.graphics.drawable.GradientDrawable();
        d.setColor(PremiumUi.DEEP);
        d.setStroke(Math.max(1, PremiumUi.dp(this, 1)), PremiumUi.HAIRLINE);
        return d;
    }

    /** Hero as framed artwork in the room: hairline frame + mat,
     *  never full-bleed edge-to-edge, never a void (featurePhotoRes
     *  falls back to hero_lesson). */
    private View framedHero(View hero) {
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setTag("reader-hero-frame");
        frame.setBackground(hairlineFrame());
        int mat = PremiumUi.dp(this, 12);
        frame.setPadding(mat, mat, mat, mat);
        frame.addView(hero, new LinearLayout.LayoutParams(-1, -2));
        return frame;
    }

    private void fill() {
        page.removeAllViews();
        paragraphIndex = 0;
        sceneAnchors.clear();
        float body = SIZES[size];
        Typeface serif = TrequoType.body(this);
        Typeface serifBold = TrequoType.display(this);
        JSONObject lesson = curriculum == null ? null : curriculum.lesson(lessonId);
        if (lesson != null) {
            // Deutsch choice reads the curated German lesson here too, not
            // only in the step reader (same overlay as LearnHub).
            lesson = LessonTranslations.overlay(lesson,
                    TranslationAssets.load(this, "translations/djugend.json")
                            .optJSONObject("lessons"),
                    lessonId,
                    AppLanguage.german(this) ? LessonTranslations.DE : LessonTranslations.EN);
        }
        if (lesson == null) {
            add(text("This lesson is not available.", body, INK, serif), 0);
            return;
        }
        /* Track number from the cached lesson -> track index, not a second full parse plus a
           manual scan of every track and lesson. */
        int trackNum = 0;
        if (curriculum != null) {
            JSONObject track = curriculum.findTrackForLesson(lessonId);
            if (track != null) trackNum = track.optInt("num");
        }
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.setMargins(PremiumUi.dp(this, 20), PremiumUi.dp(this, 20), PremiumUi.dp(this, 20), 0);
        page.addView(framedHero(heroOpener(lesson, trackNum, body)), hlp);
        // R2: reading metadata becomes a visual scene index, not an explanatory paragraph.
        JSONArray openingScenes = lesson.optJSONArray("scenes");
        if (openingScenes != null && openingScenes.length() > 1) {
            add(StudyReaderStage.sceneIndex(this, openingScenes.length(), 0, index -> {
                if (index < sceneAnchors.size()) scrollToAnchor(sceneAnchors.get(index));
            }), 18);
        }
        // Lane D de-text: the READING drawer repeated metaLine as both its
        // headline and its body, stacked over a separate notes instruction.
        // One quiet line now carries the anchored figures (scenes/minutes)
        // and the note affordance; nothing else is removed.
        boolean deMeta = AppLanguage.german(this);
        TextView notesHint = text(metaLine(lesson), TrequoTheme.TEXT_LABEL, INK_SOFT, Typeface.DEFAULT);
        notesHint.setContentDescription(metaLine(lesson) + (deMeta
                ? ". Absatz antippen für eine Notiz. Halten zum Markieren."
                : ". Tap a paragraph to add a note. Hold to highlight."));
        notesHint.setLetterSpacing(0f);
        notesHint.setTag("reader-meta-line");
        add(notesHint, 10);
        // Above the fold is the framed scene + index + one meta line
        // (<=25 visible words with the hero plaque); outcome/why/pull
        // are the closing plaque after the scenes, not a text wall
        // the reader must cross to reach the first scene.
        JSONArray points = lesson.optJSONArray("teachingPoints");
        JSONArray scenes = lesson.optJSONArray("scenes");
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject s = scenes.optJSONObject(i);
            if (s == null) continue;
            String caption = s.optString("cap", "").trim();
            JSONObject anim = s.optJSONObject("anim");
            JSONArray ents = anim == null ? null : anim.optJSONArray("entities");
            View anchor;
            if (ents != null && ents.length() > 0) {
                EditorialSceneDiagram diagram = new EditorialSceneDiagram(this);
                diagram.setScene(s);
                // Diagram owns the frame; caption is a broadcast lower-third.
                anchor = StudyReaderStage.sceneStage(this, i + 1, scenes.length(), caption,
                        diagram, 380);
                LinearLayout.LayoutParams stageParams = new LinearLayout.LayoutParams(-1, -2);
                stageParams.setMargins(PremiumUi.dp(this, 20), PremiumUi.dp(this, 36), PremiumUi.dp(this, 20), 0);
                page.addView(anchor, stageParams);
            } else {
                anchor = StudyReaderStage.featureHeader(this,
                        "SCENE " + (i + 1) + " / " + scenes.length(), caption, "", i + 1);
                add(anchor, 36);
            }
            sceneAnchors.add(anchor);
            String read = s.optString("read", "").trim();
            if (!read.isEmpty()) {
                // Complete authored prose, notes and highlights preserved inside the drawer.
                View prose = paragraph(read, body, INK, TrequoType.body(this));
                add(StudyReaderStage.detailView(this, "ANALYST READ", read, prose, false), 8);
                addKnowledgeCheck(paragraphIndex - 1);
            }
        }
        String outcome = lesson.optString("outcome", "").trim();
        if (!outcome.isEmpty()) add(StudyReaderStage.featureHeader(this, AppLanguage.german(this) ? "DAS ERGEBNIS" : "THE OUTCOME", StudyReaderStage.shortCaption(outcome), outcome, 0), 32);
        JSONObject why = lesson.optJSONObject("whyItMatters");
        String whyText = why == null ? "" : why.optString("text", "").trim();
        if (!whyText.isEmpty()) {
            add(StudyReaderStage.detail(this, AppLanguage.german(this) ? "WARUM ES ZÄHLT" : "WHY IT MATTERS", whyText, whyText, false), 20);
        }
        String pull = points == null ? "" : points.optString(0, "").trim();
        if (!pull.isEmpty()) add(pullQuote(pull, body), 32);
        if (points != null && points.length() > 1) {
            TextView cuesKicker = text(PremiumUi.sentenceCase("COACHING CUES"), TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, Typeface.DEFAULT_BOLD);
            cuesKicker.setLetterSpacing(0f);
            add(cuesKicker, 32);
            // Teaching points are note-taking paragraphs: tap to note, hold to highlight.
            for (int i = 1; i < points.length(); i++) addParagraph("\u2022  " + points.optString(i), body, 8);
        }
        // Simplify (4 Dec 2026): the closing "THE POINT OF THIS LESSON" is gone — it
        // repeated the outcome verbatim, and the outcome already stands as the lede
        // at the top of the article. The article closes on the back pill below.
        JSONArray refs = lesson.optJSONArray("sourceReferences");
        if (refs != null && refs.length() > 0) {
            StringBuilder sources = new StringBuilder();
            for (int i = 0; i < refs.length(); i++) {
                JSONObject r = refs.optJSONObject(i);
                if (r == null) continue;
                if (sources.length() > 0) sources.append("\n\n");
                sources.append(r.optString("citation")).append(", ").append(r.optString("locator"));
            }
            add(StudyReaderStage.detail(this, "SOURCES · " + refs.length(),
                    "Evidence and citations", sources.toString(), false), 28);
        }
        // The article closes back into the lesson: the one gold primary action on this
        // screen (audit 4 Dec 2026 — it was a dark pill while gold was spent on the
        // repeated scene numerals; see sceneHeader). Same action as the top bar.
        // Teach-back (12 Dec 2026): after the article, teach the concept back in his own
        // words — guided first, fading to unaided, deterministic feedback. Additive: the
        // card is null-safe and the article above is unchanged.
        View teachBack = TeachBackView.create(this, lesson, lessonId, new StoreKeyValue(store));
        if (teachBack != null) add(teachBack, 32);
        // Phase 4 predict-commit-reveal (licence-path lessons): prompt -> free-text
        // commit -> explicit reveal. QuizPredictUi.build returns null when the store
        // is not READY (missing/corrupt asset: feature hidden, lesson unaffected);
        // the rubric is only reachable via QuizPredictStore.reveal() after a stored
        // commit, so no answer text enters the hierarchy/accessibility tree early.
        // checkNeeded items carry their source-check-pending marker in the UI;
        // blocker-pending items show the pending-approval marker and are excluded
        // from accrual via QuizPredictUi.countsTowardAccrual. Fail-soft: any error
        // here must never break the lesson reader.
        try {
            QuizPredictStore.ensureLoaded(this);
            KeyValueStore kv = new StoreKeyValue(store);
            for (QuizPredictStore.Item item : QuizPredictStore.forLesson(lessonId)) {
                View predict = QuizPredictUi.build(this, kv, item);
                if (predict != null) add(predict, 32);
            }
        } catch (Exception e) {
            android.util.Log.w("TrequoReader", "Predict quiz unavailable: " + e.getClass().getSimpleName());
        }
        // The article closes back into the lesson: the one gold primary action on this
        TextView back = text(AppLanguage.german(this) ? "\u2190  Zurück zur Lektion" : "\u2190  Back to the lesson", 15f, TrequoTheme.onAccent(), Typeface.DEFAULT_BOLD);
        back.setTag(TAG_BACK_TO_LESSON);
        back.setGravity(Gravity.CENTER);
        back.setBackground(TrequoUi.withStates(TrequoUi.fill(this, TrequoTheme.accent(), 0, 0, 0)));
        back.setMinHeight(PremiumUi.dp(this, 64));
        back.setContentDescription(back.getContext().getString(R.string.uiux_back_lesson));
        back.setClickable(true);
        TrequoA11y.buttonRole(back);
        back.setFocusable(true);
        back.setOnClickListener(v -> TrequoTheme.finishScreen(this));
        add(back, 32);
    }

    /**
     * The feature's cover photograph: the track's own photo when it reads as learning, otherwise
     * hero_lesson (ball on grass, already in the APK). A lesson never opens on a placeholder or
     * a generated image. LearnHub.trackHeroRes already returns 0 for flagged track photos.
     * The action photograph planned here (photo_action_duel, Pexels) was rejected by the owner
     * on 3 Dec 2026 — better photos are sourced separately.
     */
    static int featurePhotoRes(int trackNum) {
        int trackPhoto = LearnHubText.trackHeroRes(trackNum);
        return trackPhoto != 0 ? trackPhoto : R.drawable.hero_lesson;
    }

    /**
     * Immersive opening: one authored learning question on a full-bleed photographic stage, with a single action that
     * moves the reader into the lesson. The question is the lesson's own first assessment prompt, never invented copy.
     * Lessons without an authored question keep the plain editorial hero.
     */
    private View heroOpener(JSONObject lesson, int trackNum, float body) {
        String question = "";
        JSONArray quiz = lesson.optJSONArray("quiz");
        if (quiz != null && quiz.length() > 0) {
            JSONObject first = quiz.optJSONObject(0);
            if (first != null) question = first.optString("q", "").trim();
        }
        int photoRes = featurePhotoRes(trackNum);
        if (question.isEmpty()) return hero(lesson, trackNum, body);
        Runnable intoLesson = () -> scroll.post(() -> {
            View content = scroll.getChildAt(0);
            View opening = content instanceof ViewGroup ? ((ViewGroup) content).getChildAt(0) : null;
            int target = opening == null ? PremiumUi.dp(this, 460) : Math.max(0, opening.getHeight() - PremiumUi.dp(this, 8));
            scroll.smoothScrollTo(0, target);
        });
        FrameLayout opener = LessonOpener.create(this, photoRes,
                PremiumUi.sentenceCase(lesson.optString("track", "")),
                lesson.optString("title"), question, AppLanguage.german(this) ? "Lektion lesen" : "Read the lesson", intoLesson);
        opener.setTag(TAG_DARK);
        return opener;
    }

    /** Full-bleed photo with the track and title set on a dark scrim. Text on it is ivory; the scrim is the contrast surface. */
    private View hero(JSONObject lesson, int trackNum, float body) {
        FrameLayout box = new FrameLayout(this);
        box.setTag(TAG_DARK);
        box.setBackgroundColor(DARK);
        android.widget.ImageView photo = new android.widget.ImageView(this);
        PhotoPanel.gradedPhoto(photo, featurePhotoRes(trackNum),
                PhotoDecode.HERO_W, PhotoDecode.HERO_H);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        View scrim = new View(this);
        scrim.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{PremiumUi.ALPHA_20, PremiumUi.BLACK_90 | (TrequoTheme.BG & PremiumUi.RGB_MASK)}));
        box.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(PremiumUi.dp(this, 24), 0, PremiumUi.dp(this, 24), PremiumUi.dp(this, 24));
        TextView kicker = text(PremiumUi.sentenceCase(lesson.optString("track", "")), 11f, TrequoTheme.TEXT_MUTED, Typeface.DEFAULT_BOLD);
        kicker.setLetterSpacing(0f);
        words.addView(kicker);
        // XL-safe editorial hero (ui-redesign-d): the title is capped as
        // fontScale grows and the stage grows with it, so a 2.0x title
        // wraps whole inside the photo instead of clipping at the top
        // (contact sheet 2026-12-27: hero title cut to "(pp."). Font
        // padding stays on so descenders are never shaved.
        float fontScale = getResources().getConfiguration().fontScale;
        TextView title = text(lesson.optString("title"),
                heroTitleSpFor(lesson.optString("title"), body, fontScale), IVORY, TrequoType.display(this));
        title.setLineSpacing(0, 1.02f);
        title.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        title.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED);
        title.setIncludeFontPadding(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = PremiumUi.dp(this, 8);
        words.addView(title, tlp);
        box.addView(words, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        box.setMinimumHeight(PremiumUi.dp(this, heroMinHeightDp(fontScale)));
        return box;
    }

    /** Hero title size: 42sp at 1.0x, easing down as fontScale rises so
     *  the effective size never exceeds ~64sp at XL. Pure, pinned. */
    static float heroTitleSp(float body, float fontScale) {
        float base = Math.max(42f, body + 24f);
        float scale = Math.max(1f, fontScale);
        return Math.max(28f, Math.min(base, 64f / scale));
    }

    /** Hero stage floor: 470dp at 1.0x, taller at XL so the wrapped
     *  title and kicker sit in the calm band, never over the top edge. */
    static int heroMinHeightDp(float fontScale) {
        float scale = Math.max(1f, fontScale);
        return Math.round(470f + 90f * Math.min(1f, scale - 1f));
    }

    /** DE compound guard: a long unbreakable word caps the hero
     *  size so it wraps whole at 320dp, never mid-word. Pure. */
    static float heroTitleSpFor(String title, float body, float fontScale) {
        float sp = heroTitleSp(body, fontScale);
        int longest = 0;
        if (title != null) for (String w : title.trim().split("\\s+"))
            longest = Math.max(longest, w.length());
        if (longest > 18) return Math.min(sp, 30f);
        if (longest > 14) return Math.min(sp, 34f);
        return sp;
    }

    static int wordCount(String s) {
        String t = s == null ? "" : s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    private String metaLine(JSONObject lesson) {
        JSONArray scenes = lesson.optJSONArray("scenes");
        int n = scenes == null ? 0 : scenes.length();
        int words = 0;
        for (int i = 0; scenes != null && i < scenes.length(); i++) {
            JSONObject sc = scenes.optJSONObject(i);
            if (sc != null) words += wordCount(sc.optString("read")) + wordCount(sc.optString("cap"));
        }
        words += wordCount(lesson.optString("outcome"));
        JSONObject why = lesson.optJSONObject("whyItMatters");
        if (why != null) words += wordCount(why.optString("text"));
        int minutes = Math.max(1, Math.round(words / 200f));
        return AppLanguage.german(this)
                ? (n == 1 ? "1 Szene" : n + " Szenen") + "  \u00b7  " + minutes + " Min. Lesezeit"
                : (n == 1 ? "1 scene" : n + " scenes") + "  \u00b7  " + minutes + " min read";
    }

    /** Fresh R2 pull-quote: display typography as the graphic, no legacy article furniture. */
    private View pullQuote(String value, float body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(PremiumUi.dp(this, 20), PremiumUi.dp(this, 24), PremiumUi.dp(this, 20), PremiumUi.dp(this, 24));
        box.setBackground(hairlineFrame());
        box.setTag("reader-pull-quote-plaque");
        // Quiet sentence-case label, untracked (was a tracked caps kicker);
        // the gold rule below is the one gold mark on this block.
        TextView principleLabel = text(PremiumUi.sentenceCase("CORE PRINCIPLE"),
                TrequoTheme.TEXT_LABEL, TrequoTheme.TEXT_MUTED, Typeface.DEFAULT_BOLD);
        principleLabel.setLetterSpacing(0f);
        box.addView(principleLabel);
        TextView q = text(StudyReaderStage.shortCaption(value), PremiumUi.HEADLINE_SP, IVORY,
                TrequoType.display(this));
        q.setLineSpacing(0, 1.02f);
        q.setTag(TAG_PULL_QUOTE);
        q.setContentDescription(value);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-1, -2);
        qp.topMargin = PremiumUi.dp(this, 12);
        box.addView(q, qp);
        View rule = new View(this);
        rule.setBackgroundColor(PremiumUi.CREAM);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(PremiumUi.dp(this, 72), PremiumUi.dp(this, 3));
        rp.topMargin = PremiumUi.dp(this, 18);
        box.addView(rule, rp);
        return box;
    }

    String noteForTest(int index) { return note(index); }

    void saveNoteForTest(int index, String text) { saveNote(index, text); }

    View buildPullQuoteForTest(String value, float body) { return pullQuote(value, body); }

    String knowledgeCheckStateForTest(String checkId) { return store.get(CHECK_PREFIX + lessonId + "." + checkId, ""); }
}
