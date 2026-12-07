package com.zon.tv;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Shows a page inside ZON TV so the user never leaves the app.
 * mode "live": a YouTube channel's live page (m.youtube.com/.../live), forced to a full-screen player.
 * mode "page": any page (for example the Quran reader).
 */
public class PlayerActivity extends Activity {

    private static final String FULLSCREEN_JS =
            "(function(){try{var d=document;if(!d.getElementById('zonfs')){var s=d.createElement('style');s.id='zonfs';"
            + "s.textContent='ytm-mobile-topbar-renderer,header,ytm-pivot-bar-renderer,ytm-item-section-renderer,"
            + "ytm-slim-video-metadata-section-renderer,ytm-engagement-panel-section-list-renderer,ytm-app-promo-renderer,"
            + "ytm-single-column-watch-next-results-renderer,.watch-below-the-player,ytm-companion-slot,ytm-promoted-sparkles-web-renderer"
            + "{display:none!important}"
            + "#player-container-id,.player-container,#player,#movie_player,.html5-video-player{position:fixed!important;top:0!important;left:0!important;"
            + "width:100vw!important;height:100vh!important;max-height:none!important;z-index:2147483646!important;background:#000!important;margin:0!important;padding:0!important}"
            + "video{position:fixed!important;top:0!important;left:0!important;width:100vw!important;height:100vh!important;object-fit:contain!important;background:#000!important}"
            + "html,body{overflow:hidden!important;background:#000!important}';"
            + "(d.head||d.documentElement).appendChild(s)}"
            + "var v=d.querySelector('video');if(v){v.muted=false;v.volume=1;if(v.paused)v.play().catch(function(){});}"
            + "}catch(e){}})()";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private WebView web;
    private FrameLayout root;
    private TextView note;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private boolean liveMode;
    private String currentUrl = "";

    private final Runnable keepFullscreen = new Runnable() {
        @Override
        public void run() {
            if (web != null && liveMode && currentUrl.contains("/watch")) {
                web.evaluateJavascript(FULLSCREEN_JS, null);
            }
            ui.postDelayed(this, 1500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        note = new TextView(this);
        note.setTextColor(Color.WHITE);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        note.setGravity(Gravity.CENTER);
        note.setBackgroundColor(Color.BLACK);
        note.setPadding(48, 48, 48, 48);
        note.setText("جاري تشغيل البث…");
        root.addView(note, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        hideSystemUi();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 12; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) { callback.onCustomViewHidden(); return; }
                customView = view;
                customCallback = callback;
                root.addView(view, new FrameLayout.LayoutParams(-1, -1));
            }

            @Override
            public void onHideCustomView() {
                exitCustomView();
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return block(request.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return block(Uri.parse(url));
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                currentUrl = url == null ? "" : url;
                if (liveMode && currentUrl.contains("/watch")) {
                    note.setVisibility(View.GONE);
                    web.evaluateJavascript(FULLSCREEN_JS, null);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                currentUrl = url == null ? currentUrl : url;
                if (!liveMode) note.setVisibility(View.GONE);
                else if (currentUrl.contains("/watch")) {
                    note.setVisibility(View.GONE);
                    web.evaluateJavascript(FULLSCREEN_JS, null);
                }
            }
        });

        String url = getIntent().getStringExtra("u");
        liveMode = "live".equals(getIntent().getStringExtra("mode"));
        if (url == null || url.isEmpty()) { finish(); return; }
        web.loadUrl(url);
        if (liveMode) {
            ui.postDelayed(keepFullscreen, 1500);
            // A channel's /live address only opens a video when the channel is broadcasting right now.
            ui.postDelayed(() -> {
                if (!currentUrl.contains("/watch")) {
                    note.setText("هذي القناة ما تبث مباشر الحين.\nجرّب قناة ثانية، أو ارجع بعد شوي.\n\nاضغط رجوع للعودة");
                    note.setVisibility(View.VISIBLE);
                }
            }, 12000);
        }
    }

    /** Keep everything inside this screen; other links (app intents, other sites) are ignored. */
    private boolean block(Uri u) {
        String scheme = u.getScheme() == null ? "" : u.getScheme();
        if (!scheme.equals("https") && !scheme.equals("http")) return true;
        if (!liveMode) return false;
        String host = u.getHost() == null ? "" : u.getHost();
        return !(host.endsWith("youtube.com") || host.endsWith("google.com") || host.endsWith("googlevideo.com") || host.endsWith("gstatic.com"));
    }

    private void exitCustomView() {
        if (customView == null) return;
        root.removeView(customView);
        customView = null;
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
    }

    private void hideSystemUi() {
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                if (customView != null) exitCustomView();
                else if (!liveMode && web.canGoBack()) web.goBack();
                else finish();
            }
            return true;
        }
        if (liveMode && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                web.evaluateJavascript("(function(){var v=document.querySelector('video');if(v){if(v.paused)v.play();else v.pause();}})()", null);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        hideSystemUi();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (web != null) {
            web.loadUrl("about:blank");
            web.destroy();
        }
        super.onDestroy();
    }
}
