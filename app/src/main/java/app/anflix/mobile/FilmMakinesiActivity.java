package app.anflix.mobile;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.net.http.SslError;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * A contained website view requested by the user.
 * The site stays remote: this activity neither extracts streams nor injects JS.
 * No ANFLIX_NATIVE JavascriptInterface is exposed to untrusted web pages.
 */
public final class FilmMakinesiActivity extends Activity {
  private static final String HOME = "https://filmmakinesi.to/";
  private static final String MOVIES = "https://filmmakinesi.to/filmler-1/";
  private static final String SERIES = "https://filmmakinesi.to/yabanci-dizi-izle-1/";
  private static final String DIZILLA_HOME = "https://dizilla.la/";

  private FrameLayout root;
  private WebView browser;
  private LinearLayout controls;
  private ProgressBar loading;
  private TextView error;
  private View fullscreen;
  private WebChromeClient.CustomViewCallback fullscreenCallback;
  private boolean dizilla;
  private String siteTitle;
  private String siteLog;

  private TextView label(String value, int size, int color) {
    TextView text = new TextView(this);
    text.setText(value);
    text.setTextSize(size);
    text.setTextColor(color);
    text.setGravity(Gravity.CENTER_VERTICAL);
    return text;
  }
  private Button button(String title, Runnable callback) {
    Button control = new Button(this);
    control.setAllCaps(false);
    control.setText(title);
    control.setTextSize(12);
    control.setTextColor(Color.WHITE);
    control.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff30252f));
    control.setOnClickListener(v -> callback.run());
    return control;
  }
  private void navigate(String url) {
    error.setVisibility(View.GONE);
    Log.i(siteLog, "NAVIGATE " + Uri.parse(url).getHost());
    browser.loadUrl(url);
  }
  private void showError(String text) {
    error.setText(text);
    error.setVisibility(View.VISIBLE);
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    // The only allowed remote sites are hard-coded. Never load an intent-provided URL.
    dizilla = "dizilla".equals(getIntent().getStringExtra("site"));
    siteTitle = dizilla ? "Dizilla" : "FilmMakinesi";
    siteLog = dizilla ? "ANFLIXDizillaWeb" : "ANFLIXFilmWeb";
    getWindow().setStatusBarColor(0xff101015);
    getWindow().setNavigationBarColor(Color.BLACK);

    root = new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(LinearLayout.VERTICAL);
    root.addView(layout, new FrameLayout.LayoutParams(-1, -1));
    setContentView(root);

    controls = new LinearLayout(this);
    controls.setOrientation(LinearLayout.VERTICAL);
    controls.setBackgroundColor(0xff16121b);
    layout.addView(controls, new LinearLayout.LayoutParams(-1, -2));

    LinearLayout top = new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    top.setPadding(8, 3, 8, 0);
    controls.addView(top, new LinearLayout.LayoutParams(-1, -2));
    top.addView(button("‹ ANFLIX", this::back), new LinearLayout.LayoutParams(100, 47));
    TextView heading = label(siteTitle + " · ANFLIX web görünümü", 14, Color.WHITE);
    heading.setSingleLine(true);
    top.addView(heading, new LinearLayout.LayoutParams(0, 47, 1f));
    top.addView(button("↻", () -> { if (browser != null) browser.reload(); }),
      new LinearLayout.LayoutParams(52, 47));
    top.addView(button("✕", this::finish), new LinearLayout.LayoutParams(52, 47));

    LinearLayout shortcuts = new LinearLayout(this);
    shortcuts.setPadding(8, 0, 8, 5);
    controls.addView(shortcuts, new LinearLayout.LayoutParams(-1, -2));
    if (dizilla) {
      // No unverified Dizilla category paths: its public homepage contains navigation.
      shortcuts.addView(button("Dizilla ana sayfa", () -> navigate(DIZILLA_HOME)), new LinearLayout.LayoutParams(-1, 42));
    } else {
      shortcuts.addView(button("Ana sayfa", () -> navigate(HOME)), new LinearLayout.LayoutParams(0, 42, 1f));
      shortcuts.addView(button("Filmler", () -> navigate(MOVIES)), new LinearLayout.LayoutParams(0, 42, 1f));
      shortcuts.addView(button("Diziler", () -> navigate(SERIES)), new LinearLayout.LayoutParams(0, 42, 1f));
    }

    loading = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    loading.setMax(100);
    loading.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffef4e62));
    layout.addView(loading, new LinearLayout.LayoutParams(-1, 3));

    FrameLayout page = new FrameLayout(this);
    layout.addView(page, new LinearLayout.LayoutParams(-1, 0, 1f));
    browser = new WebView(this);
    browser.setBackgroundColor(0xff0a0a0e);
    page.addView(browser, new FrameLayout.LayoutParams(-1, -1));

    error = label("", 14, Color.WHITE);
    error.setGravity(Gravity.CENTER);
    error.setPadding(28, 20, 28, 20);
    error.setBackgroundColor(0xff221924);
    error.setVisibility(View.GONE);
    page.addView(error, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

    WebSettings settings = browser.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(true);
    settings.setMediaPlaybackRequiresUserGesture(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setJavaScriptCanOpenWindowsAutomatically(false);
    settings.setSupportMultipleWindows(false);
    settings.setGeolocationEnabled(false);
    CookieManager.getInstance().setAcceptCookie(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(browser, true);

    browser.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        String scheme = uri == null ? null : uri.getScheme();
        if ("https".equalsIgnoreCase(scheme)) return false;
        // No external application launches, cleartext or intent:// redirects.
        if (request.isForMainFrame()) showError("Bu bağlantı ANFLIX web görünümünde açılamıyor.");
        return true;
      }
      @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
        Log.i(siteLog, "PAGE_START " + Uri.parse(url).getHost());
        loading.setVisibility(View.VISIBLE);
        loading.setProgress(5);
        error.setVisibility(View.GONE);
      }
      @Override public void onPageFinished(WebView view, String url) {
        Log.i(siteLog, "PAGE_FINISH " + Uri.parse(url).getHost());
        loading.setVisibility(View.GONE);
      }
      @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError problem) {
        if (request.isForMainFrame())
          showError(siteTitle + " sayfasına ulaşılamadı. Bağlantıyı kontrol edip ↻ ile tekrar dene.");
      }
      @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
        if (request.isForMainFrame() && response.getStatusCode() >= 400)
          Log.w(siteLog, "HTTP_ERROR " + response.getStatusCode());
        if (request.isForMainFrame() && response.getStatusCode() >= 400)
          showError(siteTitle + " HTTP " + response.getStatusCode() +
            " yanıtı verdi. Site erişimi veya oynatma izni reddedilmiş olabilir.");
      }
      @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError problem) {
        handler.cancel();
        showError("Güvenli bağlantı doğrulanamadı. Bağlantı engellendi.");
      }
    });
    browser.setWebChromeClient(new WebChromeClient() {
      @Override public void onProgressChanged(WebView view, int newProgress) {
        loading.setProgress(newProgress);
        if (newProgress >= 100) loading.setVisibility(View.GONE);
      }
      @Override public boolean onCreateWindow(WebView view, boolean dialog,
        boolean userGesture, android.os.Message resultMsg) {
        // Popup and ad windows never open.
        return false;
      }
      @Override public void onShowCustomView(View view, CustomViewCallback callback) {
        if (fullscreen != null) {
          callback.onCustomViewHidden();
          return;
        }
        fullscreen = view;
        fullscreenCallback = callback;
        controls.setVisibility(View.GONE);
        browser.setVisibility(View.GONE);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(-1, -1);
        root.addView(view, params);
        getWindow().getDecorView().setSystemUiVisibility(
          View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
          View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
      }
      @Override public void onHideCustomView() { hideFullscreen(); }
    });
    if (state != null && browser.restoreState(state) != null) {
      // Restore this site's navigation state on rotation.
    } else {
      String section = getIntent().getStringExtra("section");
      navigate(dizilla ? DIZILLA_HOME : "series".equals(section) ? SERIES : "movies".equals(section) ? MOVIES : HOME);
    }
  }

  private void hideFullscreen() {
    if (fullscreen == null) return;
    root.removeView(fullscreen);
    fullscreen = null;
    if (fullscreenCallback != null) {
      fullscreenCallback.onCustomViewHidden();
      fullscreenCallback = null;
    }
    browser.setVisibility(View.VISIBLE);
    controls.setVisibility(View.VISIBLE);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
  }
  private void back() {
    if (fullscreen != null) hideFullscreen();
    else if (browser != null && browser.canGoBack()) browser.goBack();
    else finish();
  }
  @Override public void onBackPressed() { back(); }
  @Override protected void onSaveInstanceState(Bundle state) {
    if (browser != null) browser.saveState(state);
    super.onSaveInstanceState(state);
  }
  @Override protected void onPause() {
    if (browser != null) browser.onPause();
    super.onPause();
  }
  @Override protected void onResume() {
    super.onResume();
    if (browser != null) browser.onResume();
  }
  @Override protected void onDestroy() {
    if (fullscreen != null) hideFullscreen();
    if (browser != null) {
      browser.stopLoading();
      browser.loadUrl("about:blank");
      browser.removeAllViews();
      browser.destroy();
      browser = null;
    }
    super.onDestroy();
  }
}
