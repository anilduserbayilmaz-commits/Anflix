package app.anflix.mobile;

import android.app.Activity;
import android.app.PendingIntent;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabColorSchemeParams;
import android.widget.Toast;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** ANFLIX shell: Dizilla WebView, Film Custom Tab and dedicated sports activities. */
public final class FilmMakinesiActivity extends Activity {
  private static final String[] TITLES = {"Dizilla", "FilmMakinesi", "LiveBall Süper Lig", "SportPlus Futbol"};
  private static final String[] START_URLS = {"https://dizilla.la/", "https://filmmakinesi.to/", "https://liveball.sx/league/tr-superleague", "https://tur.sportplus.tv/football/"};
  private static final String[] TAGS = {"ANFLIXDizillaWeb", "ANFLIXFilmWeb", "ANFLIXLiveBallWeb", "ANFLIXSportPlusWeb"};
  private static final int COLOR_ACCENT = 0xffed334a;
  private static final int COLOR_BG = 0xff101018;
  private static final int DIZILLA = 0;
  private static final int FILM = 1;
  private static final int LIVEBALL = 2;
  private static final int SPORTPLUS = 3;

  private FrameLayout root;
  private FrameLayout pages;
  private LinearLayout header;
  private LinearLayout footer;
  private LinearLayout sportBrowserRow;
  private LinearLayout privacyBar;
  private Button adblockToggle;
  private Button compatibilityToggle;
  private volatile boolean adBlockEnabled = true;
  private boolean sportCompatibility = true;
  private String cosmeticScript;
  private ProgressBar loading;
  private TextView title;
  private TextView error;
  private boolean retryFilm;
  private long lastFilmTap = -1000;
  private final WebView[] sites = new WebView[TITLES.length];
  private final Bundle[] savedPages = new Bundle[TITLES.length];
  private final long[] recentUse = new long[TITLES.length];
  private long useCounter;
  // Keep at most two heavyweight remote pages live on lower-memory phones.
  private static final int MAX_LIVE_WEBVIEWS = 2;
  private final Button[] tabButtons = new Button[TITLES.length];
  private int active = -1;
  private View fullscreen;
  private WebChromeClient.CustomViewCallback fullscreenCallback;

  private int dp(int value) {
    return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private TextView text(String value, int size, int color) {
    TextView view = new TextView(this);
    view.setText(value);
    view.setTextSize(size);
    view.setTextColor(color);
    view.setGravity(Gravity.CENTER);
    view.setSingleLine();
    return view;
  }

  private Button button(String value, Runnable action) {
    Button view = new Button(this);
    view.setText(value);
    view.setAllCaps(false);
    view.setTextSize(12);
    view.setTextColor(Color.WHITE);
    view.setMinHeight(0);
    view.setMinimumHeight(0);
    view.setPadding(dp(3), 0, dp(3), 0);
    view.setBackgroundTintList(ColorStateList.valueOf(0xff28242f));
    view.setOnClickListener(v -> action.run());
    return view;
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    adBlockEnabled = getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE)
        .getBoolean("adblock_enabled", true);
    sportCompatibility = getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE)
        .getBoolean("sport_compatibility", true);
    try (InputStream input = getAssets().open("anflix-cosmetic-filter.js");
         ByteArrayOutputStream output = new ByteArrayOutputStream()) {
      byte[] buffer = new byte[4096];
      int size;
      while ((size = input.read(buffer)) != -1) output.write(buffer, 0, size);
      cosmeticScript = output.toString("UTF-8");
    } catch (IOException e) {
      Log.e("ANFLIXAdBlock", "COSMETIC_SCRIPT_UNAVAILABLE", e);
    }
    getWindow().setStatusBarColor(COLOR_BG);
    getWindow().setNavigationBarColor(Color.BLACK);
    if (Build.VERSION.SDK_INT >= 30) {
      // Android 15+ draws behind system bars unless we reserve insets.
      getWindow().setDecorFitsSystemWindows(false);
    }

    root = new FrameLayout(this);
    root.setBackgroundColor(COLOR_BG);
    setContentView(root);
    root.setOnApplyWindowInsetsListener((v, insets) -> {
      if (Build.VERSION.SDK_INT >= 30 && fullscreen == null) {
        android.graphics.Insets bars = insets.getInsets(
            WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
        v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
      } else {
        v.setPadding(0, 0, 0, 0);
      }
      return insets;
    });
    root.requestApplyInsets();

    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    root.addView(column, new FrameLayout.LayoutParams(-1, -1));

    header = new LinearLayout(this);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(6), dp(2), dp(6), dp(2));
    header.setBackgroundColor(0xff17151e);
    column.addView(header, new LinearLayout.LayoutParams(-1, dp(56)));

    TextView branding = text("ANFLIX", 19, COLOR_ACCENT);
    branding.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    header.addView(branding, new LinearLayout.LayoutParams(dp(90), -1));

    title = text("Dizilla", 12, Color.WHITE);
    header.addView(title, new LinearLayout.LayoutParams(0, -1, 1f));
    header.addView(button("‹ Geri", this::back), new LinearLayout.LayoutParams(dp(67), dp(45)));
    Button refresh = button("↻", this::reload);
    refresh.setContentDescription("Sayfayı yenile");
    header.addView(refresh, new LinearLayout.LayoutParams(dp(48), dp(48)));
    Button exit = button("✕", this::finish);
    exit.setContentDescription("ANFLIX ekranını kapat");
    header.addView(exit, new LinearLayout.LayoutParams(dp(48), dp(48)));

    privacyBar = new LinearLayout(this);
    privacyBar.setGravity(Gravity.CENTER_VERTICAL);
    privacyBar.setBackgroundColor(0xff201c27);
    privacyBar.setPadding(dp(9), dp(1), dp(9), dp(1));
    adblockToggle = button("", this::toggleAdBlock);
    adblockToggle.setTextSize(12);
    privacyBar.addView(adblockToggle, new LinearLayout.LayoutParams(0, dp(35), 1f));
    TextView privacyHint = text("Video korunur · reklam filtreleme", 10, 0xffaaa5b3);
    privacyBar.addView(privacyHint, new LinearLayout.LayoutParams(0, dp(35), 1f));
    column.addView(privacyBar, new LinearLayout.LayoutParams(-1, dp(40)));
    updateAdBlockButton();

    loading = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    loading.setMax(100);
    loading.setProgressTintList(ColorStateList.valueOf(COLOR_ACCENT));
    column.addView(loading, new LinearLayout.LayoutParams(-1, dp(3)));

    // If a site uses unsupported WebView video APIs, offer a true browser engine
    // without changing or weakening HTTPS verification. Returning preserves ANFLIX tabs.
    sportBrowserRow = new LinearLayout(this);
    sportBrowserRow.setGravity(Gravity.CENTER_VERTICAL);
    sportBrowserRow.setPadding(dp(10), dp(2), dp(10), dp(2));
    sportBrowserRow.setBackgroundColor(0xff201c27);
    // A genuinely different engine, bundled *inside* ANFLIX. It is not a
    // Chrome Custom Tab and does not remove the application's native chrome.
    Button geckoPlayer = button("🦊 Dahili futbol oynatıcı", this::openGeckoSports);
    geckoPlayer.setTextSize(12);
    sportBrowserRow.addView(geckoPlayer, new LinearLayout.LayoutParams(0, dp(40), 1f));
    Button browserFallback = button("↗ Chrome", this::openSportsInBrowser);
    browserFallback.setTextSize(12);
    sportBrowserRow.addView(browserFallback, new LinearLayout.LayoutParams(dp(112), dp(40)));
    sportBrowserRow.setVisibility(View.GONE);
    column.addView(sportBrowserRow, new LinearLayout.LayoutParams(-1, dp(48)));

    pages = new FrameLayout(this);
    pages.setBackgroundColor(0xff0a0b0f);
    column.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1f));

    error = text("", 14, Color.WHITE);
    error.setSingleLine(false);
    error.setBackgroundColor(0xff2c222c);
    error.setPadding(dp(22), dp(18), dp(22), dp(18));
    error.setVisibility(View.GONE);
    error.setGravity(Gravity.CENTER);
    error.setOnClickListener(v -> {
      error.setVisibility(View.GONE);
      if (retryFilm) openFilmTab();
      else reload();
    });
    pages.addView(error, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

    footer = new LinearLayout(this);
    footer.setGravity(Gravity.CENTER);
    footer.setPadding(dp(8), dp(4), dp(8), dp(5));
    footer.setBackgroundColor(0xff17151e);
    column.addView(footer, new LinearLayout.LayoutParams(-1, dp(62)));

    tabButtons[DIZILLA] = button("Dizilla", () -> showTab(DIZILLA));
    tabButtons[FILM] = button("FilmMakinesi", this::openFilmTab);
    tabButtons[FILM].setContentDescription("FilmMakinesi, tarayıcı sekmesinde aç");
    tabButtons[LIVEBALL] = button("LiveBall SL", () -> openGeckoSports(LIVEBALL));
    tabButtons[SPORTPLUS] = button("SportPlus TR", () -> openGeckoSports(SPORTPLUS));
    for (Button tab : tabButtons) {
      tab.setTextSize(11);
      tab.setSingleLine(true);
      tab.setAutoSizeTextTypeUniformWithConfiguration(9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      footer.addView(tab, new LinearLayout.LayoutParams(0, dp(50), 1f));
    }

    if (Build.VERSION.SDK_INT >= 33) {
      getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
          android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
    }

    String initialSite = getIntent().getStringExtra("site");
    int first = "film".equals(initialSite) ? FILM : "liveball".equals(initialSite) ? LIVEBALL : "sportplus".equals(initialSite) ? SPORTPLUS : DIZILLA;
    if (state != null) {
      first = Math.max(0, Math.min(sites.length - 1, state.getInt("activeTab", first)));
      for (int i = 0; i < sites.length; i++) {
        savedPages[i] = state.getBundle("siteState" + i);
      }
    }
    // Launch the real built-in Gecko player directly; no WebView intermediary
    // and no second "Dahili futbol oynatıcı" tap.
    if (first >= LIVEBALL) {
      showTab(DIZILLA);
      openGeckoSports(first);
    } else if (first == FILM) {
      // Always keep a real page behind the Custom Tab. Never relaunch on restore.
      showTab(DIZILLA);
      if (state == null) openFilmTab();
    } else showTab(first);
  }

  private WebView createBrowser(int index, boolean loadHome) {
    if (sites[index] != null) return sites[index];
    WebView site = new WebView(this);
    site.setBackgroundColor(0xff08090e);
    WebSettings settings = site.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(true);
    settings.setMediaPlaybackRequiresUserGesture(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setJavaScriptCanOpenWindowsAutomatically(false);
    settings.setSupportMultipleWindows(false);
    settings.setGeolocationEnabled(false);
    settings.setUseWideViewPort(true);
    settings.setLoadWithOverviewMode(true);
    // Some sites incorrectly disable their player when they see WebView's "wv"
    // UA marker. Compatibility mode is still the SAME embedded WebView, not Chrome.
    if (index >= LIVEBALL && sportCompatibility)
      settings.setUserAgentString(chromeCompatibleAgent(settings.getUserAgentString()));

    CookieManager.getInstance().setAcceptCookie(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(site, true);

    site.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
        // This method runs on a WebView I/O thread. Only read immutable data and
        // the volatile toggle; do not touch View state from here.
        if (!adBlockEnabled || req == null || req.isForMainFrame()) return null;
        Uri uri = req.getUrl();
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme())) return null;
        // Player sites can depend on third-party scripts that broad host lists
        // incorrectly identify as ads. In sports tabs, only obvious gambling-ad
        // hosts are blocked at the network layer; banners are cleaned cosmetically.
        if (index >= LIVEBALL && !AdBlocker.isGamblingAdHost(uri.getHost()))
          return null;
        if (index < LIVEBALL && !AdBlocker.shouldBlock(uri.getHost(), uri.getPath(), false))
          return null;
        if (index >= LIVEBALL && isMediaResource(uri.getPath())) return null;
        Log.d("ANFLIXAdBlock", "BLOCKED " + uri.getHost());
        return new WebResourceResponse("text/plain", "UTF-8",
            new ByteArrayInputStream(new byte[0]));
      }
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
        Uri url = req.getUrl();
        if (url != null && "https".equalsIgnoreCase(url.getScheme())) {
          // Stop navigation to known advertising domains, not regular websites.
          if (adBlockEnabled &&
              (AdBlocker.isKnownAdHost(url.getHost()) ||
               (index >= LIVEBALL && AdBlocker.isGamblingAdHost(url.getHost()))))
            return true;
          return false;
        }
        if (req.isForMainFrame() && active == index) showError("Bu bağlantı açılamıyor.");
        return true;
      }
      @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
        Log.i(TAGS[index], "PAGE_START " + Uri.parse(url).getHost());
        if (active == index) { loading.setVisibility(View.VISIBLE); error.setVisibility(View.GONE); }
      }
      @Override public void onPageFinished(WebView view, String url) {
        Log.i(TAGS[index], "PAGE_FINISH " + Uri.parse(url).getHost());
        if (active == index) loading.setVisibility(View.GONE);
        applyCosmeticFilter(view, url, index);
      }
      @Override public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError problem) {
        if (req.isForMainFrame() && active == index) showError(TITLES[index] + " sayfası yüklenemedi.");
      }
      @Override public void onReceivedHttpError(WebView view, WebResourceRequest req, WebResourceResponse response) {
        if (!req.isForMainFrame()) return;
        Log.w(TAGS[index], "HTTP_ERROR " + response.getStatusCode());
        if (active == index && response.getStatusCode() >= 400)
          showError(TITLES[index] + " HTTP " + response.getStatusCode() + " yanıtı verdi. Site erişimi engellenmiş olabilir.");
      }
      @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError problem) {
        // SSL callbacks also fire for third-party ads, images and iframe resources.
        // ALWAYS cancel the failing request; never allow an invalid certificate.
        handler.cancel();
        String failedUrl = problem.getUrl();
        Uri failedUri = failedUrl == null ? null : Uri.parse(failedUrl);
        Log.w(TAGS[index], "SSL_BLOCKED host=" +
            (failedUri == null ? "unknown" : String.valueOf(failedUri.getHost())) +
            " code=" + problem.getPrimaryError());
        // A broken subresource must never cover a *working* video with a
        // misleading full-width error message.
        if (active == index && isMainDocumentSslFailure(view, problem))
          showError("Bu sayfanın güvenli bağlantısı doğrulanamadı.");
      }
    });

    site.setWebChromeClient(new WebChromeClient() {
      @Override public void onProgressChanged(WebView view, int progress) {
        if (active == index) {
          loading.setProgress(progress);
          if (progress >= 100) loading.setVisibility(View.GONE);
        }
      }
      @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean gesture, android.os.Message resultMsg) {
        return false;
      }
      @Override public void onShowCustomView(View view, CustomViewCallback callback) {
        if (active != index || fullscreen != null) {
          callback.onCustomViewHidden();
          return;
        }
        fullscreen = view;
        fullscreenCallback = callback;
        header.setVisibility(View.GONE);
        privacyBar.setVisibility(View.GONE);
        footer.setVisibility(View.GONE);
        sportBrowserRow.setVisibility(View.GONE);
        pages.setVisibility(View.GONE);
        loading.setVisibility(View.GONE);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
        root.requestApplyInsets();
      }
      @Override public void onHideCustomView() {
        hideFullscreen();
      }
    });

    site.setVisibility(View.GONE);
    pages.addView(site, new FrameLayout.LayoutParams(-1, -1));
    error.bringToFront();
    sites[index] = site;
    Bundle saved = savedPages[index];
    savedPages[index] = null;
    if (saved != null) {
      android.webkit.WebBackForwardList history = site.restoreState(saved);
      if (history != null && history.getCurrentItem() != null) {
        String lastUrl = history.getCurrentItem().getUrl();
        Log.i(TAGS[index], "RESTORE " + Uri.parse(lastUrl).getHost());
        site.loadUrl(lastUrl);
      } else {
        Log.i(TAGS[index], "NAVIGATE " + Uri.parse(START_URLS[index]).getHost());
        site.loadUrl(START_URLS[index]);
      }
    } else if (loadHome) {
      Log.i(TAGS[index], "NAVIGATE " + Uri.parse(START_URLS[index]).getHost());
      site.loadUrl(START_URLS[index]);
    }
    return site;
  }

  private void limitWebViews(int incoming) {
    if (sites[incoming] != null) return;
    int count = 0;
    for (WebView view : sites) if (view != null) count++;
    while (count >= MAX_LIVE_WEBVIEWS) {
      int victim = -1;
      for (int i = 0; i < sites.length; i++) {
        if (i != incoming && sites[i] != null && (victim < 0 || recentUse[i] < recentUse[victim])) victim = i;
      }
      if (victim < 0) break;
      WebView old = sites[victim];
      Bundle state = new Bundle();
      old.saveState(state);
      savedPages[victim] = state;
      old.onPause();
      old.stopLoading();
      pages.removeView(old);
      sites[victim] = null;
      old.destroy();
      count--;
      Log.i("ANFLIXTabs", "CACHED " + TITLES[victim]);
    }
  }

  private static Bitmap returnIcon(Activity owner) {
    int size = Math.round(24 * owner.getResources().getDisplayMetrics().density);
    Bitmap icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(icon);
    canvas.scale(size / 24f, size / 24f);
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setColor(COLOR_ACCENT);
    canvas.drawCircle(12, 12, 12, paint);
    paint.setColor(Color.WHITE);
    paint.setStrokeWidth(2.2f);
    paint.setStrokeCap(Paint.Cap.ROUND);
    canvas.drawLine(6, 12, 18, 12, paint);
    canvas.drawLine(6, 12, 11, 7, paint);
    canvas.drawLine(6, 12, 11, 17, paint);
    return icon;
  }

  private void openFilmTab() {
    long now = android.os.SystemClock.elapsedRealtime();
    if (now - lastFilmTap < 700) return;
    lastFilmTap = now;
    if (fullscreen != null) hideFullscreen();
    if (retryFilm) error.setVisibility(View.GONE);
    retryFilm = false;
    try {
      launchFilm(this);
    } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
      lastFilmTap = -1000;
      showError("FilmMakinesi açılamadı. Tarayıcının etkin olduğunu kontrol et.");
      retryFilm = true;
    }
  }

  static void launchFilm(Activity owner) {
    Intent backToApp = new Intent(owner, owner.getClass())
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent back = PendingIntent.getActivity(owner, 19, backToApp,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    String label = "ANFLIX’e dön";
    CustomTabsIntent tab = new CustomTabsIntent.Builder()
        .setDefaultColorSchemeParams(new CustomTabColorSchemeParams.Builder()
            .setToolbarColor(0xff17151e).setNavigationBarColor(COLOR_BG).build())
        .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
        .setShowTitle(true)
        .setUrlBarHidingEnabled(false)
        .setActionButton(returnIcon(owner), label, back, false)
        .addMenuItem(label, back)
        .build();
    tab.launchUrl(owner, Uri.parse(START_URLS[FILM]));
  }

  private void showTab(int index) {
    if (index == FILM) { openFilmTab(); return; }
    if (index < 0 || index >= sites.length) return;
    if (fullscreen != null) hideFullscreen();
    if (active >= 0 && active != index && sites[active] != null) {
      sites[active].onPause();
      sites[active].setVisibility(View.GONE);
    }
    active = index;
    limitWebViews(index);
    WebView page = createBrowser(index, true);
    recentUse[index] = ++useCounter;
    page.setVisibility(View.VISIBLE);
    page.onResume();
    error.setVisibility(View.GONE);
    loading.setVisibility(page.getProgress() >= 100 ? View.GONE : View.VISIBLE);
    loading.setProgress(page.getProgress());
    title.setText(TITLES[index]);
    sportBrowserRow.setVisibility(index >= LIVEBALL ? View.VISIBLE : View.GONE);
    for (int i = 0; i < tabButtons.length; i++) {
      tabButtons[i].setSelected(i == index);
      tabButtons[i].setTextColor(i == index ? Color.WHITE : 0xffa4a2ae);
      tabButtons[i].setBackgroundTintList(ColorStateList.valueOf(i == index ? COLOR_ACCENT : 0xff28242f));
    }
    Log.i("ANFLIXTabs", "ACTIVE " + TITLES[index]);
  }

  /** Only an SSL error for the top-level document gets the blocking ANFLIX error UI. */
  private static boolean isMainDocumentSslFailure(WebView view, SslError problem) {
    if (problem == null || problem.getUrl() == null) return false;
    String failed = problem.getUrl();
    return failed.equals(view.getUrl()) || failed.equals(view.getOriginalUrl());
  }

  private void openGeckoSports() { openGeckoSports(active); }

  private void openGeckoSports(int index) {
    if (index < LIVEBALL || index >= sites.length) return;
    Intent intent = new Intent(this, SportsGeckoActivity.class);
    intent.putExtra(SportsGeckoActivity.EXTRA_SITE,
        index == LIVEBALL ? "liveball" : "sportplus");
    WebView page = sites[index];
    String current = page == null ? START_URLS[index] : page.getUrl();
    // The receiving activity validates the hostname and HTTPS scheme again.
    intent.putExtra(SportsGeckoActivity.EXTRA_URL, current);
    Log.i("ANFLIXGecko", "DIRECT_LAUNCH " +
        (index == LIVEBALL ? "liveball" : "sportplus"));
    startActivity(intent);
  }

  private void openSportsInBrowser() {
    if (active != LIVEBALL && active != SPORTPLUS) return;
    String candidate = sites[active] != null ? sites[active].getUrl() : null;
    Uri uri = null;
    try {
      if (candidate != null) uri = Uri.parse(candidate);
    } catch (Exception ignored) { }
    // Never turn an arbitrary ad redirect or injected intent into a browser action.
    String host = uri == null ? null : uri.getHost();
    boolean allowedHost = host != null && (
        (active == LIVEBALL && (host.equalsIgnoreCase("liveball.sx") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".liveball.sx"))) ||
        (active == SPORTPLUS && (host.equalsIgnoreCase("sportplus.tv") || host.toLowerCase(java.util.Locale.ROOT).endsWith(".sportplus.tv"))));
    if (!allowedHost || !"https".equalsIgnoreCase(uri.getScheme())) uri = Uri.parse(START_URLS[active]);
    try {
      CustomTabColorSchemeParams colors = new CustomTabColorSchemeParams.Builder()
          .setToolbarColor(0xff17151e)
          .setNavigationBarColor(0xff101018)
          .build();
      CustomTabsIntent tab = new CustomTabsIntent.Builder()
          .setDefaultColorSchemeParams(colors)
          .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
          .setShowTitle(true)
          .build();
      Log.i("ANFLIXBrowser", "CUSTOM_TAB " + uri.getHost());
      tab.launchUrl(this, uri);
    } catch (Exception e) {
      Toast.makeText(this, "Tarayıcı görünümü başlatılamadı.", Toast.LENGTH_SHORT).show();
      Log.e("ANFLIXBrowser", "CUSTOM_TAB_UNAVAILABLE", e);
    }
  }

  private void showError(String message) {
    retryFilm = false;
    loading.setVisibility(View.GONE);
    error.setText(message + "\n\n↻  Tekrar denemek için dokun");
    error.bringToFront();
    error.setVisibility(View.VISIBLE);
  }

  private static boolean isMediaResource(String path) {
    if (path == null) return false;
    String name = path.toLowerCase(java.util.Locale.ROOT);
    return name.endsWith(".mp4") || name.endsWith(".m3u8") ||
        name.endsWith(".mpd") || name.endsWith(".m4s") ||
        name.endsWith(".ts") || name.endsWith(".webm") ||
        name.endsWith(".vtt") || name.endsWith(".srt");
  }

  /** Chrome-style UA for compatibility testing, not a promise of Chrome feature parity. */
  private static String chromeCompatibleAgent(String current) {
    if (current == null) return "";
    return current.replace("; wv", "").replace("Version/4.0 ", "");
  }

  private void applyCosmeticFilter(WebView view, String url, int index) {
    if (!adBlockEnabled || index < LIVEBALL || cosmeticScript == null) return;
    Uri uri;
    try { uri = Uri.parse(url); } catch (Exception e) { return; }
    String host = uri.getHost();
    if (host == null || !"https".equalsIgnoreCase(uri.getScheme())) return;
    String name = host.toLowerCase(java.util.Locale.ROOT);
    boolean allowed = name.equals("sportplus.tv") || name.endsWith(".sportplus.tv") ||
        name.equals("liveball.sx") || name.endsWith(".liveball.sx");
    if (allowed) view.evaluateJavascript(cosmeticScript, null);
  }

  private void updateCompatibilityButton() {
    if (compatibilityToggle != null)
      compatibilityToggle.setText(sportCompatibility
          ? "▶ Dahili uyum: AÇIK" : "▶ Dahili uyum: KAPALI");
  }

  private void toggleSportCompatibility() {
    if (active < LIVEBALL) return;
    sportCompatibility = !sportCompatibility;
    getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE).edit()
        .putBoolean("sport_compatibility", sportCompatibility).apply();
    updateCompatibilityButton();
    WebView view = sites[active];
    if (view != null) {
      WebSettings settings = view.getSettings();
      String current = settings.getUserAgentString();
      if (sportCompatibility) settings.setUserAgentString(chromeCompatibleAgent(current));
      else settings.setUserAgentString(WebSettings.getDefaultUserAgent(this));
      view.reload();
    }
    Toast.makeText(this,
        "Dahili oynatıcı modu değişti. Sayfa yenilendi.", Toast.LENGTH_SHORT).show();
  }

  private void updateAdBlockButton() {
    if (adblockToggle == null) return;
    adblockToggle.setText(adBlockEnabled ? "🛡 Reklam engelleme: AÇIK" : "🛡 Reklam engelleme: KAPALI");
    adblockToggle.setBackgroundTintList(
        ColorStateList.valueOf(adBlockEnabled ? 0xff1e6251 : 0xff4b414d));
  }

  private void toggleAdBlock() {
    adBlockEnabled = !adBlockEnabled;
    getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE).edit()
        .putBoolean("adblock_enabled", adBlockEnabled).apply();
    updateAdBlockButton();
    for (int i = LIVEBALL; i < sites.length; i++) {
      if (sites[i] == null) continue;
      if (adBlockEnabled) applyCosmeticFilter(sites[i], sites[i].getUrl(), i);
      else sites[i].evaluateJavascript(
          "if(window.__anflixCosmetic)window.__anflixCosmetic.stop();", null);
    }
    Log.i("ANFLIXAdBlock", adBlockEnabled ? "ENABLED" : "DISABLED");
    // Existing video is not interrupted. A future reload picks up the toggle
    // for already loaded ad elements; new network requests use it immediately.
    Toast.makeText(this, adBlockEnabled
        ? "Reklam filtresi açık · sorun olursa kapat."
        : "Reklam filtresi kapalı.", Toast.LENGTH_SHORT).show();
  }

  private void reload() {
    if (active >= 0 && sites[active] != null) sites[active].reload();
  }

  private void hideFullscreen() {
    if (fullscreen == null) return;
    View view = fullscreen;
    fullscreen = null;
    root.removeView(view);
    WebChromeClient.CustomViewCallback callback = fullscreenCallback;
    fullscreenCallback = null;
    if (callback != null) callback.onCustomViewHidden();
    header.setVisibility(View.VISIBLE);
    privacyBar.setVisibility(View.VISIBLE);
    footer.setVisibility(View.VISIBLE);
    sportBrowserRow.setVisibility(active >= LIVEBALL ? View.VISIBLE : View.GONE);
    pages.setVisibility(View.VISIBLE);
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    root.requestApplyInsets();
  }

  private void back() {
    if (fullscreen != null) { hideFullscreen(); return; }
    if (active >= 0 && sites[active] != null && sites[active].canGoBack()) {
      sites[active].goBack();
    } else {
      // Never strand viewers in a remote website or its page history.
      finish();
    }
  }

  @Override public void onBackPressed() { back(); }

  @Override protected void onSaveInstanceState(Bundle state) {
    state.putInt("activeTab", active);
    for (int i = 0; i < sites.length; i++) {
      if (sites[i] != null) {
        Bundle page = new Bundle();
        sites[i].saveState(page);
        state.putBundle("siteState" + i, page);
      } else if (savedPages[i] != null) {
        state.putBundle("siteState" + i, savedPages[i]);
      }
    }
    super.onSaveInstanceState(state);
  }

  @Override protected void onPause() {
    if (active >= 0 && sites[active] != null) sites[active].onPause();
    super.onPause();
  }

  @Override protected void onResume() {
    super.onResume();
    if (active >= 0 && sites[active] != null) sites[active].onResume();
  }

  @Override protected void onDestroy() {
    if (fullscreen != null) hideFullscreen();
    for (int i = 0; i < sites.length; i++) {
      WebView site = sites[i];
      sites[i] = null;
      if (site != null) {
        site.stopLoading();
        site.loadUrl("about:blank");
        pages.removeView(site);
        site.destroy();
      }
    }
    super.onDestroy();
  }
}

