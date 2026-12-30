package com.pitchcraft.coach;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Story mode: a lesson stepped through one scene per page on a dark full-screen stage. The track photo sits behind a scrim, the
 * existing animated scene plays above the scene caption, and the scene's read text is revealed one sentence at a time.
 * It is not video. Reads the same curriculum lesson and adds no content. Position is stored under the new key story.pos.LESSONID.
 * Motion follows the Android system animation scale only: at scale 0 all lines show at once and pages change without a fade.
 */
public class StoryModeActivity extends Activity {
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
    private static final long LINE_DELAY_MS = 650, FADE_MS = 220;

    private PitchCraftStore store;
    private String lessonId = "";
    private String trackName = "";
    private String lessonTitle = "";
    private JSONArray scenes = new JSONArray();
    private int page;
    private LinearLayout content;
    private ScrollView scroll;
    private TextView counter;
    private View progressFill;
    private FrameLayout progressTrack;
    private Button back, next;
    private final List<TextView> lines = new ArrayList<>();
    private int shown;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean reduce;
    private SharedAsyncLoad.Handle curriculumLoad; // in-flight async parse (bugscan lane 2)

    static void open(Context from, String lessonId) {
        TrequoTheme.startScreen(from, new Intent(from, StoryModeActivity.class).putExtra(EXTRA_LESSON, lessonId));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PitchCraftStore(this);
        lessonId = getIntent().getStringExtra(EXTRA_LESSON) == null ? "" : getIntent().getStringExtra(EXTRA_LESSON);
        reduce = TrequoTheme.reduceMotion(this);
        // Bugscan lane 2 (P1 ANR): no main-thread parse on a cold process.
        CurriculumRepository repo = CurriculumLoader.peek();
        if (repo != null) finishCreate(repo);
        else loadCurriculumAsync();
    }

    private void loadCurriculumAsync() {
        setContentView(CurriculumLoader.loadingView(this));
        curriculumLoad = CurriculumLoader.loadAsync(this, new CurriculumLoader.Callback() {
            @Override public void onReady(CurriculumRepository repo) {
                if (!isFinishing() && !isDestroyed()) finishCreate(repo);
            }
            @Override public void onError(Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                setContentView(CurriculumLoader.errorView(StoryModeActivity.this,
                        StoryModeActivity.this::loadCurriculumAsync,
                        () -> finishCreate(null)));
            }
        });
    }

    private void finishCreate(CurriculumRepository repo) {
        int trackNum = 0;
        try {
            JSONArray tracks = repo == null ? new JSONArray() : repo.tracks();
            for (int ti = 0; ti < tracks.length(); ti++) {
                JSONObject tr = tracks.optJSONObject(ti);
                JSONArray ls = tr == null ? null : tr.optJSONArray("lessons");
                for (int li = 0; ls != null && li < ls.length(); li++) {
                    JSONObject l = ls.optJSONObject(li);
                    if (l != null && lessonId.equals(l.optString("id"))) trackNum = tr.optInt("num");
                }
            }
            JSONObject lesson = repo == null ? null : repo.lesson(lessonId);
            if (lesson != null) {
                // Deutsch choice reads the curated German lesson here too,
                // not only in the step reader (same overlay as LearnHub).
                lesson = LessonTranslations.overlay(lesson,
                        TranslationAssets.load(this, "translations/djugend.json")
                                .optJSONObject("lessons"),
                        lessonId,
                        AppLanguage.german(this) ? LessonTranslations.DE : LessonTranslations.EN);
            }
            if (lesson != null) {
                trackName = lesson.optString("track", "");
                lessonTitle = lesson.optString("title", "");
            }
            JSONArray s = lesson == null ? null : lesson.optJSONArray("scenes");
            if (s != null) scenes = s;
        } catch (Exception ignored) { /* Lesson unreadable: default title/track and empty scenes stay. */ }
        try { page = Integer.parseInt(store.get("story.pos." + lessonId, "0")); } catch (NumberFormatException e) { page = 0; }
        page = Math.max(0, Math.min(Math.max(0, scenes.length() - 1), page));
        build(LearnHubText.trackHeroRes(trackNum));
        showPage(false);
    }

    @Override protected void onDestroy() {
        if (curriculumLoad != null) curriculumLoad.cancel();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }


    // Tap zones on the scroll view return false so scrolling still works; the explicit
    // Back/Next buttons below are the accessibility path for the same navigation.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void build(int heroRes) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(TrequoTheme.BG);
        if (heroRes != 0) {
            ImageView photo = new ImageView(this);
            PhotoPanel.gradedPhoto(photo, heroRes,
                    PhotoDecode.HERO_W, PhotoDecode.HERO_H);
            photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            root.addView(ImmersiveJourney.scrim(this), new FrameLayout.LayoutParams(-1, -1));
        }
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        progressTrack = new FrameLayout(this);
        progressTrack.setBackgroundColor(TrequoTheme.BORDER);
        progressFill = new View(this);
        progressFill.setBackgroundColor(TrequoTheme.accent());
        progressTrack.addView(progressFill, new FrameLayout.LayoutParams(0, PremiumUi.dp(this, 3)));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, PremiumUi.dp(this, 3));
        tp.setMargins(PremiumUi.dp(this, 16), PremiumUi.dp(StoryModeActivity.this, 12), PremiumUi.dp(this, 16), 0);
        column.addView(progressTrack, tp);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(PremiumUi.dp(this, 8), PremiumUi.dp(this, 4), PremiumUi.dp(this, 8), PremiumUi.dp(this, 4));
        counter = new TextView(this);
        counter.setTextColor(TrequoTheme.TEXT_SECONDARY);
        counter.setTextSize(TrequoTheme.TEXT_CAPTION);
        counter.setPadding(PremiumUi.dp(this, 8), 0, 0, 0);
        bar.addView(counter, new LinearLayout.LayoutParams(0, -2, 1f));
        Button close = tool("Close", "Close story mode", v -> TrequoTheme.finishScreen(this));
        bar.addView(close, new LinearLayout.LayoutParams(-2, -2));
        column.addView(bar);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(PremiumUi.dp(this, 20), PremiumUi.dp(this, 8), PremiumUi.dp(this, 20), PremiumUi.dp(this, 16));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        scroll.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
                if (e.getAction() == MotionEvent.ACTION_UP && Math.abs(e.getX() - downX) < PremiumUi.dp(StoryModeActivity.this, 12) && Math.abs(e.getY() - downY) < PremiumUi.dp(StoryModeActivity.this, 12)) {
                    if (e.getX() < v.getWidth() * 0.25f) go(-1); else advance();
                }
                return false;
            }
        });
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout nav = new LinearLayout(this);
        nav.setPadding(PremiumUi.dp(StoryModeActivity.this, 12), PremiumUi.dp(this, 6), PremiumUi.dp(StoryModeActivity.this, 12), PremiumUi.dp(this, 14));
        back = tool("Back", "Previous scene", v -> go(-1));
        next = tool("Next", "Next scene", v -> go(1));
        nav.addView(back, new LinearLayout.LayoutParams(0, -2, 1f));
        nav.addView(next, new LinearLayout.LayoutParams(0, -2, 1f));
        column.addView(nav);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        ActivityShell.apply(this, root);
        TrequoTheme.applyPressFeedback(root);
    }

    private Button tool(String label, String description, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setContentDescription(description);
        b.setAllCaps(false);
        b.setTextColor(TrequoTheme.TEXT);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setMinHeight(PremiumUi.dp(this, 48));
        b.setOnClickListener(l);
        return b;
    }

    /** Tap on the page: reveals any remaining lines first, then moves to the next scene. */
    private void advance() {
        if (shown < lines.size()) { revealAll(); return; }
        go(1);
    }

    private void go(int delta) {
        int target = page + delta;
        if (target < 0 || target >= scenes.length()) return;
        page = target;
        store.put("story.pos." + lessonId, String.valueOf(page));
        showPage(true);
    }

    /** One recorded handoff: story mode ends at the practical task, never at a dead end. */
    private void toPractice() {
        store.put(ImmersiveJourney.handoffKey(lessonId), "practice");
        Intent back = new Intent(this, MainActivity.class);
        back.putExtra("openLesson", lessonId);
        TrequoTheme.startScreen(this, back);
        finish();
    }

    int currentPage() { return page; }
    int pageCount() { return scenes.length(); }
    int shownLines() { return shown; }
    int totalLines() { return lines.size(); }

    private void showPage(boolean fade) {
        handler.removeCallbacksAndMessages(null);
        content.removeAllViews();
        lines.clear();
        shown = 0;
        LinearLayout identity = ImmersiveJourney.storyIdentity(this, trackName, lessonTitle);
        LinearLayout.LayoutParams idParams = new LinearLayout.LayoutParams(-1, -2);
        idParams.bottomMargin = PremiumUi.dp(this, 6);
        content.addView(identity, idParams);
        int n = scenes.length();
        counter.setText(n == 0 ? "" : getString(R.string.lint_b_scene_counter, page + 1, n));
        counter.setContentDescription(n == 0 ? "" : "Scene " + (page + 1) + " of " + n);
        progressTrack.post(() -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) progressFill.getLayoutParams();
            lp.width = n == 0 ? 0 : Math.round(progressTrack.getWidth() * (page + 1) / (float) n);
            progressFill.setLayoutParams(lp);
        });
        back.setEnabled(page > 0);
        back.setAlpha(page > 0 ? 1f : 0.4f);
        next.setEnabled(page < n - 1);
        next.setAlpha(page < n - 1 ? 1f : 0.4f);
        if (n == 0) {
            content.addView(text("This lesson has no scenes to step through.", 17f, TrequoTheme.TEXT, Typeface.DEFAULT));
            return;
        }
        JSONObject scene = scenes.optJSONObject(page);
        if (scene == null) return;
        AnimatedSceneView view = new AnimatedSceneView(this);
        view.setScene(scene);
        // Pitch+diagram scenes get the diagram strip height added below the pitch.
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1,
                DiagramStrip.stageHeightForScene(this, PremiumUi.dp(this, 250), scene));
        vp.bottomMargin = PremiumUi.dp(this, 14);
        content.addView(view, vp);
        SceneTimelineControls.attach(content, view);
        String cap = scene.optString("cap", "").trim();
        if (!cap.isEmpty()) {
            TextView t = ImmersiveJourney.caption(this, cap, TrequoTheme.TEXT_HEADING);
            t.setContentDescription(cap);
            LinearLayout.LayoutParams cp = (LinearLayout.LayoutParams) t.getLayoutParams();
            cp.bottomMargin = PremiumUi.dp(this, 10);
            content.addView(t);
        }
        String read = scene.optString("read", "").trim();
        if (!read.isEmpty()) {
            for (String sentence : read.split("(?<=[.!?])(?<!\\bpp\\.)(?<!\\bp\\.)(?<!\\bvs\\.)(?<!\\be\\.g\\.)(?<!\\bi\\.e\\.)(?<!\\bNo\\.)\\s+")) {
                if (sentence.trim().isEmpty()) continue;
                TextView t = text(sentence.trim(), TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, Typeface.DEFAULT);
                t.setLineSpacing(0f, 1.25f);
                ((LinearLayout.LayoutParams) t.getLayoutParams()).bottomMargin = PremiumUi.dp(this, 8);
                // Hidden lines keep their space so the page does not jump while they appear (INVISIBLE, not GONE).
                t.setVisibility(reduce ? View.VISIBLE : View.INVISIBLE);
                content.addView(t);
                lines.add(t);
            }
        }
        if (page == n - 1) {
            TextView handoff = ImmersiveJourney.storyHandoff(this, lessonId, this::toPractice);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.topMargin = PremiumUi.dp(this, 8);
            content.addView(handoff, hp);
        }
        scroll.scrollTo(0, 0);
        if (fade && !reduce) {
            content.setAlpha(0f);
            content.animate().alpha(1f).setDuration(FADE_MS).start();
        } else {
            content.setAlpha(1f);
        }
        if (reduce) { shown = lines.size(); } else scheduleNextLine(fade ? FADE_MS : 300);
    }

    private void scheduleNextLine(long delay) {
        if (shown >= lines.size()) return;
        handler.postDelayed(() -> {
            if (shown < lines.size()) {
                TextView t = lines.get(shown++);
                t.setVisibility(View.VISIBLE);
                t.setAlpha(0f);
                t.animate().alpha(1f).setDuration(FADE_MS).start();
                scheduleNextLine(LINE_DELAY_MS);
            }
        }, delay);
    }

    private void revealAll() {
        handler.removeCallbacksAndMessages(null);
        while (shown < lines.size()) {
            TextView t = lines.get(shown++);
            t.setVisibility(View.VISIBLE);
            t.setAlpha(1f);
        }
    }

    private TextView text(String value, float sp, int color, Typeface face) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return t;
    }
}
