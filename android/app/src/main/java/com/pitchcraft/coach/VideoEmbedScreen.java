package com.pitchcraft.coach;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;


import java.io.ByteArrayInputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * In-app playback (page key "videoembed", R11). The official embed loads in one restricted WebView, and only when
 * {@link VideoEmbedPolicy} allows it. Otherwise the coach opens the official link outside the app. The coach's notes
 * sit under the player and the pitch board is a placeholder beside it, never over it. Nothing is captured,
 * downloaded or read from the player.
 */
final class VideoEmbedScreen {
    private static final String TAG = "VideoEmbed";

    private final MainActivity a;
    private final Set<String> hosts;
    private final Map<String, String> providers;
    private final VideoNotes notes;

    private EditText provider;
    private EditText videoId;
    private EditText link;
    private EditText clock;
    private EditText noteText;
    private TextView status;
    private LinearLayout player;
    private LinearLayout noteList;
    private WebView webView;

    VideoEmbedScreen(MainActivity activity) {
        this.a = activity;
        this.hosts = VideoEmbedPolicy.parseHosts(asset("video_embed_hosts.json"));
        this.providers = VideoEmbedPolicy.parseProviders(asset("video_providers.json"));
        this.notes = new VideoNotes(new HubStorageAdapter(new StoreKeyValue(activity.store)));
    }

    private boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    /** Plaque action replacing pill/chip chrome: same words
        and handler, cream serif over a hairline, 56dp. */
    private TextView plaqueAction(TextView t) {
        return MatchLabExhibit.restylePlaqueAction(t);
    }

    void render() {
        releaseWebView();
        a.body.removeAllViews();
        a.body.addView(MockUi.spacer(a, 0), MockUi.lp(1, ShellInsets.lastTopPx));
        TrequoWorld w = TrequoWorld.MATCH;
        a.body.setPadding(a.body.getPaddingLeft(), a.body.getPaddingTop(), a.body.getPaddingRight(), a.body.getPaddingBottom());
        LinearLayout top = MockUi.row(a);
        top.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView back = plaqueAction(AnalyseUi.secondary(a,
                german() ? "Daten & Clips" : "Data & clips",
                () -> a.showPageBack("matchlab")));
        top.addView(back);
        a.body.addView(top, MockUi.lp(-1, -2));
        a.body.addView(MockUi.spacer(a, 14));
        a.body.addView(MockUi.kicker(a, a.getString(R.string.uiux_videoembed_title), w.accent));
        a.body.addView(MockUi.spacer(a, 6));
        a.body.addView(TrequoA11y.heading(MockUi.disp(a, german() ? "Offizielles Video, deine Notizen" : "Official video, your notes", 36f, w.fg)));
        a.body.addView(MockUi.spacer(a, 8));
        a.body.addView(caption(german()
                ? "Spielt nur offizielle Einbettungen. Wenn ein Video hier nicht laufen kann, \u00f6ffne seinen offiziellen Link. Trequo zeichnet den Player nicht auf, l\u00e4dt ihn nicht herunter und liest ihn nicht aus."
                : "Plays only official embeds. When a video cannot play here, open its official link. "
                        + "Trequo does not capture, download or read the player."));
        // Exhibit order (matchlab22): chain, uncertainty and
        // capability plaques above form, player and notes.
        a.body.addView(MatchLabExhibit.chainStrip(a, german()));
        a.body.addView(MatchLabExhibit.uncertaintyPlaque(a, german(), null));
        a.body.addView(MatchLabExhibit.capabilityPlaque(a, german()));
        a.body.addView(MockUi.spacer(a, 16));

        LinearLayout form = card(w);
        provider = field(form, german() ? "Anbieter-ID (aus content/video-providers.json)" : "Provider ID (from content/video-providers.json)", w);
        videoId = field(form, german() ? "Video-ID" : "Video ID", w);
        link = field(form, german() ? "Offizieller Link (https)" : "Official link (https)", w);
        form.addView(MockUi.spacer(a, 6));
        form.addView(plaqueAction(AnalyseUi.primary(a, german() ? "Video laden" : "Load video", this::load)));
        status = caption(german() ? "Gib Anbieter, Video-ID und offiziellen Link ein, dann laden." : "Enter the provider, video ID and official link, then load.");
        form.addView(MockUi.spacer(a, 10));
        form.addView(status);
        a.body.addView(form, MockUi.lp(-1, -2));

        player = new LinearLayout(a);
        player.setOrientation(LinearLayout.VERTICAL);
        a.body.addView(player);

        a.body.addView(MockUi.spacer(a, 22));
        a.body.addView(MockUi.kicker(a, german() ? "Feldtafel" : "Pitch board", w.accent));
        a.body.addView(MockUi.spacer(a, 4));
        a.body.addView(caption(german() ? "Skizziere neben dem Player, was du siehst. Sie verdeckt nie das Video." : "Sketch what you see beside the player. It never covers the video."));
        a.body.addView(MockUi.spacer(a, 10));
        PitchBoardView board = new PitchBoardView(a, a.store);
        board.setContentDescription(board.getContext().getString(R.string.cd_tactics_board));
        FrameLayout bf = new FrameLayout(a);
        // Hairline plaque frame, no rounded glass mount.
        bf.setBackground(MatchLabExhibit.hairlineTop(a));
        bf.addView(board, new FrameLayout.LayoutParams(-1, -1));
        a.body.addView(bf, MockUi.lp(-1, PremiumUi.dp(a, 240)));

        a.body.addView(MockUi.spacer(a, 22));
        a.body.addView(MockUi.kicker(a, german() ? "Deine Notizen an einem Zeitcode" : "Your notes at a timecode", w.accent));
        a.body.addView(MockUi.spacer(a, 10));
        LinearLayout noteCard = card(w);
        clock = field(noteCard, german() ? "Zeitcode, z. B. 12:34 oder 1:02:03" : "Timecode, e.g. 12:34 or 1:02:03", w);
        noteText = field(noteCard, german() ? "Notiz" : "Note", w);
        noteCard.addView(MockUi.spacer(a, 6));
        noteCard.addView(plaqueAction(AnalyseUi.primary(a, german() ? "Notiz speichern" : "Save note", this::saveNote)));
        noteList = new LinearLayout(a);
        noteList.setOrientation(LinearLayout.VERTICAL);
        noteCard.addView(noteList);
        a.body.addView(noteCard, MockUi.lp(-1, -2));
    }

    private void load() {
        releaseWebView();
        player.removeAllViews();
        String official = text(link);
        VideoEmbedPolicy.Result shape = VideoEmbedPolicy.checkUrl(official);
        if (!shape.allowed()) {
            status((german() ? "Offizieller Link: " : "Official link: ") + shape.reason + ".");
            refreshNotes();
            return;
        }
        String embed = VideoEmbedPolicy.embedUrl(text(provider), text(videoId), providers);
        if (embed == null) {
            player.addView(body(german() ? "Keine offizielle Einbettung f\u00fcr diesen Anbieter und dieses Video. \u00d6ffne den offiziellen Link zum Ansehen." : "No official embed for this provider and video. Open the official link to watch."));
            status(german() ? "L\u00e4uft hier nicht: keine offizielle Einbettung f\u00fcr diesen Anbieter." : "Not playing here: no official embed for this provider.");
        } else {
            VideoEmbedPolicy.Result decision = VideoEmbedPolicy.check(embed, hosts);
            if (decision.allowed()) {
                player.addView(embedView(embed));
                status((german() ? "Offizielle Einbettung geladen. " : "Official embed loaded. ") + decision.reason + ".");
            } else {
                player.addView(body((german() ? "Die Einbettung ist hier nicht erlaubt: " : "The embed is not allowed here: ") + decision.reason + (german() ? ". \u00d6ffne den offiziellen Link." : ". Open the official link.")));
                status(german() ? "L\u00e4uft hier nicht: die Einbettung ist blockiert." : "Not playing here: the embed is blocked.");
            }
        }
        player.addView(button(german() ? "Offiziellen Link \u00f6ffnen" : "Open official link", () -> openExternally(official)));
        refreshNotes();
    }

    /** The one restricted WebView: JavaScript only for this official embed, no interface, no file or content access. */
    // JavaScript is required by the official embed/publisher player this WebView exists for;
    // file/content access stays off and navigation is host-gated (see settings/client below).
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private WebView embedView(String url) {
        WebView view = new WebView(a);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSaveFormData(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false);
        view.setWebViewClient(new EmbedClient(hosts));
        view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, PremiumUi.dp(a, 220)));
        webView = view;
        view.loadUrl(url);
        return view;
    }

    private void releaseWebView() {
        if (webView == null) return;
        webView.stopLoading();
        webView.loadUrl("about:blank");
        webView.destroy();
        webView = null;
    }

    private void openExternally(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            status(german() ? "Keine App kann diesen Link \u00f6ffnen." : "No app can open this link.");
        }
    }

    private void saveNote() {
        String official = text(link);
        if (!VideoEmbedPolicy.checkUrl(official).allowed()) {
            status(german() ? "Lade zuerst einen g\u00fcltigen offiziellen Link." : "Load a valid official link first.");
            return;
        }
        double seconds = VideoNotes.parseClock(text(clock));
        if (seconds < 0) {
            status(german() ? "Gib den Zeitcode als m:ss oder h:mm:ss ein." : "Enter the timecode as m:ss or h:mm:ss.");
            return;
        }
        if (!notes.add(official, seconds, text(noteText))) {
            status(german() ? "Gib eine Notiz mit bis zu " + VideoNotes.MAX_TEXT + " Zeichen ein." : "Enter a note of up to " + VideoNotes.MAX_TEXT + " characters.");
            return;
        }
        noteText.setText("");
        status(german() ? "Notiz gespeichert." : "Note saved.");
        refreshNotes();
    }

    private void refreshNotes() {
        noteList.removeAllViews();
        String official = text(link);
        if (!VideoEmbedPolicy.checkUrl(official).allowed()) return;
        for (VideoNotes.Note note : notes.load(official)) {
            { TextView n = body(formatClock(note.seconds) + "  " + note.text); n.setPadding(0, PremiumUi.dp(a, 10), 0, 0); noteList.addView(n); }
        }
    }

    /** Blocks every navigation and every sub-request the policy does not allow. */
    private static final class EmbedClient extends WebViewClient {
        private final Set<String> hosts;

        EmbedClient(Set<String> hosts) {
            this.hosts = hosts;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return !allowed(request);
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (allowed(request)) return null;
            Log.d(TAG, "blocked sub-request to a host off the allowlist");
            return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(new byte[0]));
        }

        private boolean allowed(WebResourceRequest request) {
            return VideoEmbedPolicy.check(request.getUrl().toString(), hosts).allowed();
        }
    }

    private String asset(String name) {
        try {
            return DecisionTrainerScreen.readAsset(a, name);
        } catch (Exception e) {
            Log.w(TAG, "asset unreadable: " + name);
            return null;
        }
    }

    private static String formatClock(double seconds) {
        long total = (long) Math.floor(seconds);
        if (total >= 3600) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", total / 3600, total / 60 % 60, total % 60);
        }
        return String.format(Locale.ROOT, "%02d:%02d", total / 60, total % 60);
    }

    private static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void status(String message) {
        status.setText(message);
    }

    private LinearLayout card(TrequoWorld w) {
        // Framed plaque, never a glass cockpit card.
        LinearLayout c = MatchLabExhibit.plaque(a);
        c.setPadding(0, PremiumUi.dp(a, 16), 0, PremiumUi.dp(a, 16));
        return c;
    }

    private EditText field(LinearLayout into, String hint, TrequoWorld w) {
        EditText field = new EditText(a);
        field.setHint(hint);
        field.setHintTextColor(MockUi.alpha(w.fg, 0.45f));
        field.setTextColor(w.fg);
        field.setTextSize(PremiumUi.BODY_SP);
        field.setTypeface(TrequoType.sans(a));
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setPadding(PremiumUi.dp(a, 14), 0, PremiumUi.dp(a, 14), 0);
        field.setMinHeight(PremiumUi.dp(a, 48));
        field.setBackground(MatchLabExhibit.hairlineTop(a));
        LinearLayout.LayoutParams lp = MockUi.lp(-1, PremiumUi.dp(a, 48));
        lp.bottomMargin = PremiumUi.dp(a, 8);
        into.addView(field, lp);
        return field;
    }

    private Button button(String label, Runnable action) {
        TrequoWorld w = TrequoWorld.MATCH;
        Button button = new Button(a);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(w.fg);
        button.setTypeface(TrequoType.sansSemibold(a));
        button.setBackground(MatchLabExhibit.hairlineTop(a));
        button.setMinHeight(PremiumUi.dp(a, 48));
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = MockUi.lp(-1, PremiumUi.dp(a, 48));
        lp.topMargin = PremiumUi.dp(a, 10);
        button.setLayoutParams(lp);
        return button;
    }

    private TextView body(String text) {
        TextView view = MockUi.sans(a, text, 14f, MockUi.alpha(TrequoWorld.MATCH.fg, 0.82f), false);
        view.setLineSpacing(0, 1.15f);
        return view;
    }

    private TextView caption(String text) {
        return body(text);
    }

}
