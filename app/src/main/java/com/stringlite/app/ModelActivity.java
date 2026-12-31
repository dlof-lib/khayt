package com.stringlite.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Turns a 3D model around. A model file is fetched here and handed to the page from an
 * address of the app's own, so hosts that forbid other pages from reading still work.
 */
public class ModelActivity extends Activity {
    static final String LINK = "link";
    private static final String HOME = "https://khayt.viewer/";
    private static final String LIBRARY = "https://cdn.jsdelivr.net/npm/three@0.147.0/";
    private static final long MOST = 40L * 1024 * 1024;

    private WebView web;

    static void open(Activity from, String url) {
        from.startActivity(new Intent(from, ModelActivity.class).putExtra(LINK, url));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String link = String.valueOf(getIntent().getStringExtra(LINK));
        Model3d model = Model3d.of(link);
        if (model == null) {
            finish();
            return;
        }
        LinearLayout page = Ui.column(this);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout bar = Ui.row(this);
        bar.addView(Ui.small(this, "إغلاق", v -> finish()));
        bar.addView(Ui.small(this, "فتح في المتصفح", v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
            } catch (ActivityNotFoundException e) {
                Ui.toast(this, "لا يوجد متصفح");
            }
        }));
        page.addView(bar);

        try {
            web = new WebView(this);
        } catch (RuntimeException e) {
            Ui.toast(this, "عارض الويب غير متاح على هذا الجهاز");
            finish();
            return;
        }
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        boolean sketchfab = model.type.equals("sketchfab");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
                return r.isForMainFrame(); // the viewer never leaves its page
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest r) {
                if (sketchfab) return null;
                String asked = r.getUrl().toString();
                if (asked.startsWith(LIBRARY)) return null;
                if (asked.startsWith(HOME + "viewer.html")) return viewer();
                if (asked.startsWith(HOME + "m/")) return fetch(model, asked.substring((HOME + "m/").length()));
                return refused(403);
            }
        });
        page.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page);
        if (sketchfab) {
            web.loadUrl(model.source);
        } else {
            web.loadUrl(HOME + "viewer.html?t=" + model.type + "&f=" + Uri.encode(model.name));
        }
    }

    private WebResourceResponse viewer() {
        try {
            return new WebResourceResponse("text/html", "utf-8", getAssets().open("model/viewer.html"));
        } catch (IOException e) {
            return refused(404);
        }
    }

    /** The model itself, or a file that sits beside it (textures, buffers). */
    private static WebResourceResponse fetch(Model3d model, String asked) {
        try {
            URL base = new URL(model.source);
            boolean itself = asked.equals(Uri.encode(model.name));
            URL url = itself ? base : new URL(base, asked);
            if (!url.getProtocol().equals("https") || !url.getHost().equals(base.getHost())) return refused(403);
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) GolocModel/1.0");
            int code = c.getResponseCode();
            String type = String.valueOf(c.getContentType());
            // A web page in place of the file means the link is not a direct one.
            if (code != 200 || type.startsWith("text/html")) {
                c.disconnect();
                return refused(code == 200 ? 415 : 404);
            }
            if (c.getContentLengthLong() > MOST) {
                c.disconnect();
                return refused(413);
            }
            return new WebResourceResponse("application/octet-stream", null, capped(c.getInputStream()));
        } catch (IOException | RuntimeException e) {
            return refused(502);
        }
    }

    private static InputStream capped(InputStream in) {
        return new FilterInputStream(in) {
            private long seen;

            private int count(int n) throws IOException {
                if (n > 0 && (seen += n) > MOST) throw new IOException("too large");
                return n;
            }

            @Override
            public int read() throws IOException {
                int b = super.read();
                if (b >= 0) count(1);
                return b;
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                return count(super.read(b, off, len));
            }
        };
    }

    private static WebResourceResponse refused(int code) {
        return new WebResourceResponse("text/plain", "utf-8", code, "Refused", null,
                new ByteArrayInputStream(new byte[0]));
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            android.view.ViewParent parent = web.getParent();
            if (parent != null) ((android.view.ViewGroup) parent).removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }
}
