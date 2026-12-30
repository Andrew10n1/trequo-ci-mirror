package com.pitchcraft.coach;

import android.content.Context;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.util.Set;

/**
 * The one restricted WebView for an official embed (AGENTS.md video rule), shared by the Analyse match screen.
 * JavaScript is on for this embed only, with no interface, no file or content access and no third-party cookies.
 * Every navigation and sub-request to a host off the allowlist is blocked. Nothing is captured, downloaded or read
 * from the player.
 */
final class RestrictedEmbed {
    private static final String TAG = "RestrictedEmbed";

    private RestrictedEmbed() {
    }

    // JavaScript is required by the official embed/publisher player this WebView exists for;
    // file/content access stays off and navigation is host-gated (see settings/client below).
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    static WebView create(Context context, String url, Set<String> hosts, int heightPx) {
        WebView view = new WebView(context);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSaveFormData(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false);
        view.setWebViewClient(new Client(hosts));
        view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx));
        // YouTube requires an identifying Referer for players in a WebView (docs/video-embed-terms.md).
        java.util.Map<String, String> headers = new java.util.HashMap<>();
        headers.put("Referer", "https://" + context.getPackageName());
        view.loadUrl(url, headers);
        return view;
    }

    static void release(WebView view) {
        if (view == null) return;
        view.stopLoading();
        view.loadUrl("about:blank");
        view.destroy();
    }

    private static final class Client extends WebViewClient {
        private final Set<String> hosts;

        Client(Set<String> hosts) {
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
}
