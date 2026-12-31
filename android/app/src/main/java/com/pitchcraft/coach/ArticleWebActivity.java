package com.pitchcraft.coach;

/* In-app viewer for publisher pages and YouTube videos from the coaching feed.
   Shows the publisher's own page (no scraping, no paywall bypass, no stored copy),
   with the source host in the header and the open-in-browser action always available.
   HTTPS only. If the page or the embed cannot load, the feed summary stays visible above. */

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class ArticleWebActivity extends Activity {
    /** App language follows the Settings choice (English default),
     *  never the device locale: see AppLanguage. */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.wrap(base));
    }

    static final String EXTRA_URL = "url", EXTRA_TITLE = "title", EXTRA_SOURCE = "source", EXTRA_SUMMARY = "summary";
    /** Lane 7: when true this open is an Article Study Mission; returning marks the
        extraction due, and the skip action records a no-penalty skip. */
    static final String EXTRA_MISSION = "mission";

    private WebView web;
    private TextView status;
    private FrameLayout root;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;

    static String youtubeId(String link) {
        try {
            Uri u = Uri.parse(link);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(java.util.Locale.ROOT);
            String id = null;
            if (host.equals("youtu.be")) id = u.getLastPathSegment();
            else if ((host.equals("youtube.com") || host.endsWith(".youtube.com")) && "/watch".equals(u.getPath())) id = u.getQueryParameter("v");
            return id != null && id.matches("[A-Za-z0-9_-]{6,20}") ? id : null;
        } catch (Exception e) { return null; }
    }

    static void open(Activity from, String url, String title, String source, String summary) {
        open(from, url, title, source, summary, false);
    }

    static void open(Activity from, String url, String title, String source, String summary, boolean mission) {
        if (!CoachingFeed.safeArticleLink(url)) return;
        Intent i = new Intent(from, ArticleWebActivity.class).putExtra(EXTRA_URL, url).putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_SOURCE, source).putExtra(EXTRA_SUMMARY, summary)
                .putExtra(EXTRA_MISSION, mission);
        TrequoTheme.startScreen(from, i);
    }

    // JavaScript is required by the official embed/publisher player this WebView exists for;
    // file/content access stays off and navigation is host-gated (see settings/client below).
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        TrequoTheme.applyAccentTheme(this);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
        super.onCreate(b);
        final String url = getIntent().getStringExtra(EXTRA_URL);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String source = getIntent().getStringExtra(EXTRA_SOURCE);
        String summary = getIntent().getStringExtra(EXTRA_SUMMARY);
        if (url == null || !CoachingFeed.safeArticleLink(url)) { finish(); return; }
        final String vid = youtubeId(url);
        String host = Uri.parse(url).getHost();

        root = new FrameLayout(this);
        root.setBackgroundColor(TrequoTheme.ARTICLE_BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(pad, pad * 2, pad, pad / 2);
        TextView src = new TextView(this);
        String srcLine = source == null ? host
                : getString(R.string.ui_two_parts_dot, source, host);
        if (vid != null) srcLine = getString(R.string.ui_two_parts_dot, srcLine,
                getString(R.string.ui_article_video));
        src.setText(srcLine);
        src.setTextColor(TrequoTheme.ARTICLE_META); src.setTextSize(TrequoTheme.TEXT_CAPTION);
        src.setLetterSpacing(0.08f);
        TextView t = new TextView(this);
        // Signature touch (audit 4 Dec 2026): the viewer header is a magazine masthead —
        // the story title in the display serif at title size, not a 16sp bold sans.
        // (The hard-coded Color.WHITE is the theme text now; the article chrome colours
        // ARTICLE_BG / ARTICLE_META / ARTICLE_SNIPPET are untouched — not re-purposed.)
        t.setText(title == null ? "" : title); t.setTextColor(TrequoTheme.TEXT); t.setTextSize(TrequoTheme.TEXT_TITLE);
        t.setTypeface(TrequoType.display(this)); t.setMaxLines(3);
        bar.addView(src); bar.addView(t);
        if (summary != null && !summary.isEmpty()) {
            TextView s = new TextView(this);
            s.setText(summary.length() > 220 ? summary.substring(0, 220) + "…" : summary);
            s.setTextColor(TrequoTheme.ARTICLE_SNIPPET); s.setTextSize(TrequoTheme.TEXT_BODY); s.setMaxLines(3);
            s.setTypeface(TrequoType.body(this), android.graphics.Typeface.ITALIC);
            bar.addView(s);
        }
        // Audit 4 Dec 2026: these were stock Android buttons — grey, boxed, touching
        // each other with no gap — the only off-brand chrome in the articles zone. Back
        // is a muted text link (the app-wide back pattern); open-in-browser is the
        // quiet secondary treatment.
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = PremiumUi.dp(this, 8);
        row.setLayoutParams(rowParams);
        android.widget.TextView back = BroadcastUi.HeroDiscipline.backButton(this, getString(R.string.learn_catalogue_article_back),
                () -> TrequoTheme.finishScreen(this));
        Button ext = TrequoUi.actionButton(new Button(this), getString(R.string.learn_catalogue_article_open_browser), false,
                TrequoTheme.TEXT, () -> {
            String cur = web != null ? web.getUrl() : null;
            String target = cur != null && CoachingFeed.safeArticleLink(cur) && vid == null ? cur : url;
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target))); }
            catch (ActivityNotFoundException e) { status.setText(R.string.lint_a_article_no_browser); }
        });
        row.addView(back);
        LinearLayout.LayoutParams extParams = new LinearLayout.LayoutParams(-2, -2);
        extParams.leftMargin = PremiumUi.dp(this, 8);
        row.addView(ext, extParams);
        bar.addView(row);
        // Lane 7 mission actions: capture the return instead of losing it. "Done" marks
        // the extraction due back on the feed; skip is explicit and penalty-free for
        // paywalled/unreadable pages. Neither stores any article text.
        final boolean mission = getIntent().getBooleanExtra(EXTRA_MISSION, false);
        if (mission) {
            LinearLayout missionRow = new LinearLayout(this);
            missionRow.setGravity(Gravity.CENTER_VERTICAL);
            Button done = TrequoUi.actionButton(new Button(this),
                    getString(R.string.learn_catalogue_article_done_reading), false, TrequoTheme.TEXT, () -> {
                ArticleMission.markReturned(new StoreKeyValue(new PitchCraftStore(this)), url);
                ArticleMission.setState(new StoreKeyValue(new PitchCraftStore(this)), url, "read", true);
                TrequoTheme.finishScreen(this);
            });
            Button skip = TrequoUi.actionButton(new Button(this),
                    getString(R.string.learn_catalogue_article_cant_read), false, TrequoTheme.TEXT_MUTED, () -> {
                ArticleMission.skip(new StoreKeyValue(new PitchCraftStore(this)), url);
                TrequoTheme.finishScreen(this);
            });
            done.setLayoutParams(new LinearLayout.LayoutParams(-2, -2)); // wrap: actionButton's full-width params are the caller's to override on addView; setLayoutParams(null) throws NPE
            skip.setLayoutParams(new LinearLayout.LayoutParams(-2, -2)); // wrap: actionButton's full-width params are the caller's to override on addView; setLayoutParams(null) throws NPE
            skip.setBackground(null);
            missionRow.addView(done);
            missionRow.addView(skip);
            bar.addView(missionRow);
        }
        status = TrequoA11y.liveRegion(new TextView(this)); status.setTextColor(TrequoTheme.ARTICLE_STATUS); status.setTextSize(TrequoTheme.TEXT_CAPTION);
        bar.addView(status);
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgressTintList(android.content.res.ColorStateList.valueOf(PremiumUi.GOLD));
        pb.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(PremiumUi.HAIRLINE));

        web = new WebView(this);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        ws.setMediaPlaybackRequiresUserGesture(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !"https".equalsIgnoreCase(r.getUrl().getScheme());
            }
            @Override public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) {
                if (vid == null && u != null && CoachingFeed.safeArticleLink(u)) {
                    String h = Uri.parse(u).getHost();
                    src.setText(getString(R.string.lint_a_article_showing_host, source == null ? "" : source + " \u00b7 ", h));
                }
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) status.setText(getString(R.string.lint_a_article_load_failed, e.getDescription()));
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { pb.setProgress(p); pb.setVisibility(p >= 100 ? View.GONE : View.VISIBLE); }
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                customView = view; customCallback = cb;
                root.addView(view, new FrameLayout.LayoutParams(-1, -1));
            }
            @Override public void onHideCustomView() { hideCustom(); }
        });
        col.addView(bar); col.addView(pb, new LinearLayout.LayoutParams(-1, 8));
        col.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        ActivityShell.apply(this, root); // P1-09 one shell
        TrequoTheme.applyPressFeedback(root);

        if (vid != null) {
            String html = "<html><body style='margin:0;background:#000'><iframe width='100%' height='100%' style='border:0;position:absolute;inset:0' "
                    + "src='https://www.youtube.com/embed/" + vid + "?playsinline=1&rel=0' allow='autoplay;encrypted-media;picture-in-picture;fullscreen' allowfullscreen></iframe>"
                    + "</body></html>";
            web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null);
            status.setText(R.string.lint_a_article_embed_blocked);
        } else {
            if (b == null || web.restoreState(b) == null) web.loadUrl(url);
        }
    }


    private void hideCustom() {
        if (customView != null) { root.removeView(customView); customView = null; }
        if (customCallback != null) { customCallback.onCustomViewHidden(); customCallback = null; }
    }

    // API 33+ back gestures arrive via the registered OnBackInvokedCallback;
    // onBackPressed stays for API < 33 and the hardware/button path.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { handleBack(); }

    private void handleBack() {
        if (customView != null) hideCustom();
        else if (web != null && web.canGoBack()) web.goBack();
        else TrequoTheme.finishScreen(this);
    }

    @Override protected void onPause() {
        if (web != null) { web.onPause(); web.pauseTimers(); }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) { web.onResume(); web.resumeTimers(); }
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        ActivityShell.restore(savedInstanceState, ShellInsets.decorView(this));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        ActivityShell.save(out, ShellInsets.decorView(this));
        if (web != null) web.saveState(out);
    }

    @Override protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            if (web.getParent() instanceof ViewGroup) {
                ((ViewGroup) web.getParent()).removeView(web);
            }
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
