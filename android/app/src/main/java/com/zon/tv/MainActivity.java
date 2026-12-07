package com.zon.tv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String REMOTE_URL = "https://zonuec.github.io/zon-tv/app/";
    private static final String LOCAL_URL = "file:///android_asset/index.html";
    private static final String TRUSTED_HOST = "zonuec.github.io";

    private WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean usingLocal = false;
    private MediaPlayer player;
    private String uaInfo = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#06191b"));
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        setContentView(web);
        hideSystemUi();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(s.getUserAgentString() + " ZONTV/" + versionName());
        uaInfo = s.getUserAgentString();

        web.addJavascriptInterface(new Bridge(), "ZON");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl().toString());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(url);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (Build.VERSION.SDK_INT >= 21 && request.isForMainFrame()) fallbackToLocal();
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (failingUrl != null && failingUrl.startsWith(REMOTE_URL)) fallbackToLocal();
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 400) fallbackToLocal();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                web.requestFocus();
            }
        });

        web.loadUrl(REMOTE_URL + "?v=" + versionName());
        // If the online version does not load in time, use the copy inside the app.
        ui.postDelayed(() -> {
            if (!usingLocal && web.getProgress() < 100) fallbackToLocal();
        }, 15000);
    }

    private boolean handleUrl(String url) {
        Uri u = Uri.parse(url);
        String scheme = u.getScheme() == null ? "" : u.getScheme();
        if (scheme.equals("file")) return false;
        if (TRUSTED_HOST.equals(u.getHost()) && u.getPath() != null && u.getPath().startsWith("/zon-tv/app")) return false;
        openExternal(url);
        return true;
    }

    private void fallbackToLocal() {
        if (usingLocal) return;
        usingLocal = true;
        ui.post(() -> web.loadUrl(LOCAL_URL));
    }

    private void hideSystemUi() {
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private String versionName() {
        try {
            PackageInfo p = getPackageManager().getPackageInfo(getPackageName(), 0);
            return p.versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    private boolean start(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private void openExternal(String url) {
        Uri uri = Uri.parse(url);
        String host = uri.getHost() == null ? "" : uri.getHost();
        if (host.contains("youtube.com") || host.contains("youtu.be")) {
            for (String pkg : new String[]{"com.google.android.youtube.tv", "com.google.android.youtube.googletv", "com.google.android.youtube"}) {
                Intent i = new Intent(Intent.ACTION_VIEW, uri);
                i.setPackage(pkg);
                if (start(i)) return;
            }
        }
        start(new Intent(Intent.ACTION_VIEW, uri));
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.zonBack?window.zonBack():'0'", value -> {
            if (value == null || !value.contains("1")) MainActivity.super.onBackPressed();
        });
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) onBackPressed();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        hideSystemUi();
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopPlayer();
        web.destroy();
        super.onDestroy();
    }

    private void stopPlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release();
            player = null;
        }
    }

    // ---------- icons ----------

    private static Bitmap toBitmap(Drawable d, int fallbackW, int fallbackH) {
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null) {
            return ((BitmapDrawable) d).getBitmap();
        }
        int w = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() : fallbackW;
        int h = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() : fallbackH;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        d.setBounds(0, 0, w, h);
        d.draw(c);
        return b;
    }

    private static String dataUri(Bitmap b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
        return "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    private Intent launchIntent(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = null;
        if (Build.VERSION.SDK_INT >= 21) i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        return i;
    }

    private List<ResolveInfo> launchables() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> all = new ArrayList<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent q = new Intent(Intent.ACTION_MAIN);
            q.addCategory(cat);
            try { all.addAll(pm.queryIntentActivities(q, 0)); } catch (Exception ignored) { }
        }
        return all;
    }

    private String findPackage(JSONArray pkgs, JSONArray names) {
        for (int i = 0; pkgs != null && i < pkgs.length(); i++) {
            String p = pkgs.optString(i);
            if (!p.isEmpty() && launchIntent(p) != null) return p;
        }
        if (names == null || names.length() == 0) return null;
        PackageManager pm = getPackageManager();
        for (ResolveInfo r : launchables()) {
            String label = String.valueOf(r.loadLabel(pm)).toLowerCase(Locale.ROOT);
            for (int i = 0; i < names.length(); i++) {
                String n = names.optString(i).toLowerCase(Locale.ROOT);
                if (!n.isEmpty() && label.contains(n)) return r.activityInfo.packageName;
            }
        }
        return null;
    }

    // ---------- bridge for the page ----------

    private class Bridge {

        @JavascriptInterface
        public String version() {
            return versionName();
        }

        @JavascriptInterface
        public String appInfo(String json) {
            try {
                JSONObject o = new JSONObject(json);
                String pkg = findPackage(o.optJSONArray("pk"), o.optJSONArray("nm"));
                if (pkg == null) return "";
                PackageManager pm = getPackageManager();
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                JSONObject r = new JSONObject();
                r.put("pkg", pkg);
                r.put("label", String.valueOf(pm.getApplicationLabel(ai)));
                Drawable banner = null;
                if (Build.VERSION.SDK_INT >= 20) {
                    Intent li = launchIntent(pkg);
                    if (li != null && li.getComponent() != null) {
                        try { banner = pm.getActivityBanner(li.getComponent()); } catch (Exception ignored) { }
                    }
                    if (banner == null) banner = pm.getApplicationBanner(ai);
                }
                if (banner != null) {
                    r.put("icon", dataUri(toBitmap(banner, 320, 180)));
                    r.put("banner", true);
                } else {
                    r.put("icon", dataUri(toBitmap(pm.getApplicationIcon(ai), 192, 192)));
                    r.put("banner", false);
                }
                return r.toString();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void launch(String pkg) {
            ui.post(() -> {
                Intent i = launchIntent(pkg);
                if (i != null) start(i);
            });
        }

        @JavascriptInterface
        public void openStore(String pkg, String name) {
            ui.post(() -> {
                String market = (pkg != null && !pkg.isEmpty())
                        ? "market://details?id=" + pkg
                        : "market://search?q=" + enc(name);
                if (!start(new Intent(Intent.ACTION_VIEW, Uri.parse(market)))) {
                    String webUrl = (pkg != null && !pkg.isEmpty())
                            ? "https://play.google.com/store/apps/details?id=" + pkg
                            : "https://play.google.com/store/search?q=" + enc(name);
                    start(new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)));
                }
            });
        }

        @JavascriptInterface
        public void openUrl(String url) {
            ui.post(() -> openExternal(url));
        }

        @JavascriptInterface
        public void ytSearch(String query) {
            ui.post(() -> {
                for (String pkg : new String[]{"com.google.android.youtube.tv", "com.google.android.youtube.googletv", "com.google.android.youtube"}) {
                    Intent i = new Intent(Intent.ACTION_SEARCH);
                    i.setPackage(pkg);
                    i.putExtra("query", query);
                    if (start(i)) return;
                }
                openExternal("https://www.youtube.com/results?search_query=" + enc(query));
            });
        }

        @JavascriptInterface
        public void fetchText(String url, String id) {
            new Thread(() -> {
                String text = null;
                try {
                    if (url.startsWith("https://")) text = httpGet(url);
                } catch (Exception ignored) { }
                final String js = "window.zonCb&&window.zonCb(" + JSONObject.quote(id) + ","
                        + (text == null ? "null" : JSONObject.quote(text)) + ")";
                ui.post(() -> web.evaluateJavascript(js, null));
            }).start();
        }

        @JavascriptInterface
        public void playAudio(String url) {
            ui.post(() -> {
                stopPlayer();
                try {
                    player = new MediaPlayer();
                    player.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build());
                    player.setDataSource(url);
                    player.setOnPreparedListener(MediaPlayer::start);
                    player.prepareAsync();
                } catch (Exception e) {
                    stopPlayer();
                }
            });
        }

        @JavascriptInterface
        public void openInApp(String url, String mode) {
            ui.post(() -> {
                boolean isId = "yt".equals(mode) && url != null && url.matches("[A-Za-z0-9_-]{11}");
                if (!isId && (url == null || !(url.startsWith("https://") || url.startsWith("http://")))) return;
                Intent i = new Intent(MainActivity.this, PlayerActivity.class);
                i.putExtra("u", url);
                i.putExtra("mode", mode == null ? "page" : mode);
                startActivity(i);
            });
        }

        @JavascriptInterface
        public void installUpdate(String url) {
            if (url == null || !url.startsWith("https://github.com/ZONUEC/zon-tv/")) return;
            new Thread(() -> {
                try {
                    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                        updState("permission", 0);
                        ui.post(() -> start(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))));
                        return;
                    }
                    java.io.File dir = new java.io.File(getCacheDir(), "update");
                    dir.mkdirs();
                    java.io.File out = new java.io.File(dir, "ZON-TV.apk");
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    int code = c.getResponseCode();
                    if (code >= 300 && code < 400) {
                        String loc = c.getHeaderField("Location");
                        c.disconnect();
                        c = (HttpURLConnection) new URL(loc).openConnection();
                    }
                    long total = c.getContentLength();
                    try (InputStream in = c.getInputStream(); java.io.FileOutputStream fo = new java.io.FileOutputStream(out)) {
                        byte[] buf = new byte[16384];
                        long got = 0; int n, lastPct = -1;
                        while ((n = in.read(buf)) > 0) {
                            fo.write(buf, 0, n);
                            got += n;
                            int pct = total > 0 ? (int) (got * 100 / total) : 0;
                            if (pct != lastPct) { lastPct = pct; updState("downloading", pct); }
                        }
                    }
                    c.disconnect();
                    updState("installing", 100);
                    ui.post(() -> {
                        Intent i = new Intent(Intent.ACTION_VIEW);
                        Uri u = Build.VERSION.SDK_INT >= 24 ? Uri.parse("content://" + ApkProvider.AUTHORITY + "/ZON-TV.apk") : Uri.fromFile(out);
                        i.setDataAndType(u, "application/vnd.android.package-archive");
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        if (!start(i)) updState("error", 0);
                    });
                } catch (Exception e) {
                    updState("error", 0);
                }
            }).start();
        }

        @JavascriptInterface
        public String webInfo() {
            return uaInfo;
        }

        @JavascriptInterface
        public void netTime(String id) {
            new Thread(() -> {
                long t = 0;
                for (String u : new String[]{"http://www.google.com/generate_204", "http://connectivitycheck.gstatic.com/generate_204", "http://www.msftconnecttest.com/connecttest.txt"}) {
                    try {
                        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                        c.setConnectTimeout(6000);
                        c.setReadTimeout(6000);
                        c.setUseCaches(false);
                        c.connect();
                        t = c.getDate();
                        c.disconnect();
                        if (t > 0) break;
                    } catch (Exception ignored) { }
                }
                final String js = "window.zonCb&&window.zonCb(" + JSONObject.quote(id) + "," + (t > 0 ? JSONObject.quote(String.valueOf(t)) : "null") + ")";
                ui.post(() -> web.evaluateJavascript(js, null));
            }).start();
        }

        @JavascriptInterface
        public void openDateSettings() {
            ui.post(() -> {
                if (!start(new Intent(Settings.ACTION_DATE_SETTINGS))) start(new Intent(Settings.ACTION_SETTINGS));
            });
        }

        @JavascriptInterface
        public void stopAudio() {
            ui.post(MainActivity.this::stopPlayer);
        }
    }

    private void updState(String state, int pct) {
        final String js = "window.zonUpd&&window.zonUpd(" + JSONObject.quote(state) + "," + pct + ")";
        ui.post(() -> web.evaluateJavascript(js, null));
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(true);
        if (url.contains("youtube.com")) {
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36");
            c.setRequestProperty("Cookie", "CONSENT=YES+1; SOCS=CAI");
        } else {
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) ZONTV");
        }
        c.setRequestProperty("Accept-Language", "ar,en;q=0.8");
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            c.disconnect();
            return null;
        }
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > 3_000_000) break;
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }
}
