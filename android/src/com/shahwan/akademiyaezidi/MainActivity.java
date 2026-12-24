package com.shahwan.akademiyaezidi;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;

public class MainActivity extends Activity {
    private static final String HOME = "https://shahwan00.github.io/chandEzidina/";
    private static final String SITE_PATH = "/chandEzidina/";
    private WebView web;
    private LinearLayout offline;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(11,17,30));
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        } else {
            root.setFitsSystemWindows(true);
        }
        getWindow().setStatusBarColor(Color.rgb(11,17,30));
        getWindow().setNavigationBarColor(Color.rgb(11,17,30));
        getWindow().getDecorView().setSystemUiVisibility(0);
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(11,17,30));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        // Preserve the original HTTPS origin for WebView storage and Firebase Auth.
        // An existing service worker may still control navigation on app upgrades.
        if (Build.VERSION.SDK_INT >= 24) {
            ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
                @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                    return localResponse(request.getUrl(), request.getMethod());
                }
            });
        }
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return localResponse(request.getUrl(), request.getMethod());
            }
            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame()) showOffline();
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return request.isForMainFrame() && handleUri(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUri(Uri.parse(url));
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showOffline();
            }
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1,-1));

        offline = new LinearLayout(this);
        offline.setOrientation(LinearLayout.VERTICAL);
        offline.setGravity(Gravity.CENTER);
        offline.setPadding(24,24,24,24);
        offline.setBackgroundColor(Color.rgb(11,17,30));
        TextView message = new TextView(this);
        message.setText("Akademiya Ezidi\n\nUnable to open the page\nتعذر فتح الصفحة");
        message.setTextColor(Color.WHITE);
        message.setTextSize(20);
        message.setGravity(Gravity.CENTER);
        offline.addView(message);
        Button retry = new Button(this);
        retry.setText("Retry / إعادة المحاولة");
        retry.setOnClickListener(v -> {
            offline.setVisibility(View.GONE);
            web.loadUrl(HOME);
        });
        offline.addView(retry);
        offline.setVisibility(View.GONE);
        root.addView(offline, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }
    private boolean localOrigin(Uri uri) {
        return "https".equals(uri.getScheme()) && "shahwan00.github.io".equalsIgnoreCase(uri.getHost())
            && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    private WebResourceResponse localResponse(Uri uri, String method) {
        if (!localOrigin(uri)) return null; // Firebase/Google fonts use their normal HTTPS connections.
        String path = uri.getPath();
        if (!"GET".equals(method)) return notFound();
        if (path == null || !path.startsWith(SITE_PATH)) return notFound();
        String asset = path.substring(SITE_PATH.length());
        if (asset.isEmpty()) asset = "index.html";
        String mime;
        switch (asset) {
            case "index.html": case "privacy.html": case "admin.html": case "offline.html":
                mime = "text/html"; break;
            case "manifest.json":
                mime = "application/manifest+json"; break;
            case "icons/icon-192.png": case "icons/icon-512.png": case "icons/apple-touch-icon.png":
                mime = "image/png"; break;
            case "icons/icon-192.svg": case "icons/icon-512.svg":
                mime = "image/svg+xml"; break;
            default: return notFound();
        }
        try {
            return new WebResourceResponse(mime, mime.equals("image/png") ? null : "UTF-8",
                200, "OK", Collections.singletonMap("Cache-Control", "no-store"),
                getAssets().open("site/" + asset));
        } catch (IOException e) {
            return notFound();
        }
    }

    private WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
            Collections.singletonMap("Cache-Control", "no-store"), new ByteArrayInputStream(new byte[0]));
    }

    private boolean handleUri(Uri uri) {
        if (localOrigin(uri) && uri.getPath() != null && uri.getPath().startsWith(SITE_PATH)) return false;
        if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
            catch (Exception ignored) {}
        }
        return true;
    }
    private void showOffline() { if (offline != null) offline.setVisibility(View.VISIBLE); }
    @Override protected void onSaveInstanceState(Bundle out) {
        web.saveState(out);
        super.onSaveInstanceState(out);
    }
    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
