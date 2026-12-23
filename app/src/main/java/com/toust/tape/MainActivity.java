package com.toust.tape;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

public class MainActivity extends AppCompatActivity {

    private WebView webView;

    private static final String MOBILE_CSS_INJECT_JS =
        "(function() {" +
        "  try {" +
        "    var meta = document.querySelector('meta[name=viewport]');" +
        "    if (!meta) {" +
        "      meta = document.createElement('meta');" +
        "      meta.name = 'viewport';" +
        "      document.head.appendChild(meta);" +
        "    }" +
        "    meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover';" +
        "    if (document.getElementById('tousttape-mobile-css')) return;" +
        "    var style = document.createElement('style');" +
        "    style.id = 'tousttape-mobile-css';" +
        "    style.textContent = `" +
        "      * { -webkit-tap-highlight-color: transparent !important; }" +
        "      html, body { max-width: 100vw !important; overflow-x: hidden !important; background-color: #121212 !important; overscroll-behavior-y: none; }" +
        "      ::-webkit-scrollbar { width: 0px !important; height: 0px !important; display: none !important; }" +
        "      @media (max-width: 768px) {" +
        "        .MuiToolbar-root { min-height: 52px !important; padding-left: 8px !important; padding-right: 8px !important; }" +
        "        .MuiTableCell-root { padding: 10px 6px !important; }" +
        "        .MuiListItem-root { padding-top: 10px !important; padding-bottom: 10px !important; }" +
        "        .MuiIconButton-root { padding: 10px !important; }" +
        "        .react-jinke-music-player-main .music-player-panel {" +
        "          min-height: 68px !important;" +
        "          box-shadow: 0 -2px 12px rgba(0,0,0,0.45) !important;" +
        "        }" +
        "        .react-jinke-music-player-main .music-player-panel .panel-content {" +
        "          padding-left: 8px !important;" +
        "          padding-right: 8px !important;" +
        "        }" +
        "        .react-jinke-music-player-main .music-player-controller .group > svg," +
        "        .react-jinke-music-player-main .music-player-controller .controller-title {" +
        "          touch-action: manipulation;" +
        "        }" +
        "        .react-jinke-music-player-mobile {" +
        "          padding-bottom: max(12px, env(safe-area-inset-bottom)) !important;" +
        "        }" +
        "        main, .RaLayout-content { padding-bottom: 84px !important; padding-left: 6px !important; padding-right: 6px !important; }" +
        "        .MuiCard-root { border-radius: 10px !important; }" +
        "        .MuiTableContainer-root { overflow-x: auto !important; -webkit-overflow-scrolling: touch !important; }" +
        "      }" +
        "    `;" +
        "    document.head.appendChild(style);" +
        "  } catch (e) {}" +
        "})();";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.parseColor("#121212"));
        getWindow().setNavigationBarColor(Color.parseColor("#121212"));

        WindowInsetsControllerCompat insetsController =
            WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        insetsController.setAppearanceLightStatusBars(false);
        insetsController.setAppearanceLightNavigationBars(false);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#121212"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        setContentView(webView);

        ViewCompat.setOnApplyWindowInsetsListener(webView, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setTextZoom(100);

        String defaultUa = settings.getUserAgentString();
        if (defaultUa != null && defaultUa.contains("; wv")) {
            settings.setUserAgentString(defaultUa.replace("; wv", ""));
        }

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(MOBILE_CSS_INJECT_JS, null);
            }
        });

        if (savedInstanceState == null) {
            webView.loadUrl(BuildConfig.NAVIDROME_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
