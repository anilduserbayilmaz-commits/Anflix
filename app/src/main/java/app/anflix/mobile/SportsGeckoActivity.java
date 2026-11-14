package app.anflix.mobile;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.WebExtension;
import org.json.JSONObject;
import org.mozilla.geckoview.WebExtensionController;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.MediaSession;
import org.mozilla.geckoview.GeckoView;

/** Shared GeckoView browser for the four ANFLIX website tabs. */
public final class SportsGeckoActivity extends Activity {
  public static final String EXTRA_SITE = "site";
  public static final String EXTRA_URL = "url";
  private static final String[] KEYS = {"dizilla", "film", "liveball", "sportplus"};
  private static final String[] TITLES = {"Dizilla", "FilmMakinesi", "LiveBall", "SportPlus"};
  private static final String[] HOSTS = {"dizilla.la", "filmmakinesi.to", "liveball.sx", "sportplus.tv"};
  private static final String[] HOMES = {"https://dizilla.la/", "https://filmmakinesi.to/",
      "https://liveball.sx/league/tr-superleague", "https://tur.sportplus.tv/football/"};
  private static final String EXTENSION = "resource://android/assets/anflix-sports-extension/";
  private static final String EXT_ID = "anflix-sports@anflix.local";
  private static final int BG = 0xff101018;
  private static final int ACCENT = 0xffed334a;

  private static GeckoRuntime runtime;
  private GeckoSession session;
  private GeckoView gecko;
  private TextView status;
  private LinearLayout header;
  private LinearLayout footer;
  private FrameLayout root;
  private ProgressBar progress;
  private Button adToggle;
  private final GeckoSession[] sessions = new GeckoSession[KEYS.length];
  private final boolean[] histories = new boolean[KEYS.length];
  private final Button[] tabs = new Button[KEYS.length];
  private WebExtension filter;
  private boolean filterReady;
  private int active;
  private boolean fullscreen;
  private int detectedAdElements;

  public static boolean isAllowedUrl(String site, String value) {
    if (value == null) return false;
    Uri uri;
    try { uri = Uri.parse(value); } catch (Exception ex) { return false; }
    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null
        || uri.getHost() == null) return false;
    String h = uri.getHost().toLowerCase(java.util.Locale.ROOT);
    for (int index = 0; index < KEYS.length; index++) {
      String host = HOSTS[index];
      if (KEYS[index].equals(site)) return h.equals(host) || h.endsWith("." + host);
    }
    return false;
  }

  private int dp(int n) {
    return (int)(n * getResources().getDisplayMetrics().density + 0.5f);
  }
  private Button button(String value, Runnable action) {
    Button b = new Button(this);
    b.setAllCaps(false);
    b.setText(value);
    b.setTextSize(12);
    b.setTextColor(Color.WHITE);
    b.setPadding(dp(2), 0, dp(2), 0);
    b.setMinHeight(0);
    b.setMinimumHeight(0);
    b.setBackgroundTintList(ColorStateList.valueOf(0xff292432));
    b.setOnClickListener(v -> action.run());
    return b;
  }
  private TextView label(String value, int size, int color) {
    TextView text = new TextView(this);
    text.setText(value);
    text.setTextSize(size);
    text.setTextColor(color);
    text.setGravity(Gravity.CENTER_VERTICAL);
    return text;
  }

  @Override public void onCreate(Bundle saved) {
    super.onCreate(saved);
    String requested = getIntent().getStringExtra(EXTRA_SITE);
    for (int index = 0; index < KEYS.length; index++) {
      if (KEYS[index].equals(requested)) active = index;
    }
    if (saved != null) active = saved.getInt("activeTab", active);

    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(Color.BLACK);
    if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);

    root = new FrameLayout(this);
    root.setBackgroundColor(BG);
    setContentView(root);
    root.setOnApplyWindowInsetsListener((view, insets) -> {
      if (Build.VERSION.SDK_INT >= 30 && !fullscreen) {
        android.graphics.Insets bars = insets.getInsets(
            WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
        view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
      } else view.setPadding(0, 0, 0, 0);
      return insets;
    });
    root.requestApplyInsets();

    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    root.addView(content, new FrameLayout.LayoutParams(-1, -1));

    header = new LinearLayout(this);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(8), 0, dp(8), 0);
    header.setBackgroundColor(0xff191621);
    content.addView(header, new LinearLayout.LayoutParams(-1, dp(54)));

    TextView brand = label("ANFLIX", 19, ACCENT);
    brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    header.addView(brand, new LinearLayout.LayoutParams(dp(90), -1));
    status = label("🦊 Gecko", 12, Color.WHITE);
    status.setSingleLine(true);
    status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    header.addView(status, new LinearLayout.LayoutParams(0, -1, 1));
    header.addView(button("‹ Geri", this::goBack), new LinearLayout.LayoutParams(dp(68), dp(44)));
    header.addView(button("↻", this::reload), new LinearLayout.LayoutParams(dp(42), dp(44)));
    header.addView(button("✕", this::finish), new LinearLayout.LayoutParams(dp(42), dp(44)));

    progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    progress.setMax(100);
    progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
    content.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

    adToggle = button("", this::toggleAds);
    updateAdButton();
    adToggle.setEnabled(false);
    content.addView(adToggle, new LinearLayout.LayoutParams(-1, dp(34)));

    gecko = new GeckoView(this);
    gecko.setBackgroundColor(Color.BLACK);
    content.addView(gecko, new LinearLayout.LayoutParams(-1, 0, 1f));

    footer = new LinearLayout(this);
    footer.setGravity(Gravity.CENTER);
    footer.setPadding(dp(7), dp(3), dp(7), dp(3));
    footer.setBackgroundColor(0xff191621);
    content.addView(footer, new LinearLayout.LayoutParams(-1, dp(56)));
    for (int index = 0; index < KEYS.length; index++) {
      int tab = index;
      tabs[index] = button(TITLES[index], () -> showSite(tab));
      footer.addView(tabs[index], new LinearLayout.LayoutParams(0, dp(48), 1f));
    }

    if (Build.VERSION.SDK_INT >= 33)
      getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
          android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);

    try {
      if (runtime == null) runtime = GeckoRuntime.create(getApplicationContext());
      installFilter();
    } catch (Exception e) {
      Log.e("ANFLIXGecko", "ENGINE_INIT_FAILED", e);
      status.setText("Tarayıcı başlatılamadı");
    }
  }

  private GeckoSession createSession(int index) {
    GeckoSession page = new GeckoSession();
    // The site's player has to actually enter playing state; page load alone
    // does not prove a match is streaming. Show media activity honestly.
    page.setMediaSessionDelegate(new MediaSession.Delegate() {
      @Override public void onActivated(GeckoSession s, MediaSession media) {
        Log.i("ANFLIXMedia", "ACTIVATED");
      }
      @Override public void onPlay(GeckoSession s, MediaSession media) {
        Log.i("ANFLIXMedia", "PLAYING");
        if (s != session) return;
        // Gecko can report play while the player is still buffering.
      }
      @Override public void onPause(GeckoSession s, MediaSession media) {
        Log.i("ANFLIXMedia", "PAUSED");
      }
      @Override public void onStop(GeckoSession s, MediaSession media) {
        Log.i("ANFLIXMedia", "STOPPED");
      }
    });
    page.setContentDelegate(new GeckoSession.ContentDelegate() {
      @Override public void onFullScreen(GeckoSession s, boolean yes) {
        if (s != session) return;
        fullscreen = yes;
        header.setVisibility(yes ? View.GONE : View.VISIBLE);
        footer.setVisibility(yes ? View.GONE : View.VISIBLE);
        adToggle.setVisibility(yes ? View.GONE : View.VISIBLE);
        progress.setVisibility(yes ? View.GONE : View.VISIBLE);
        if (yes) {
          getWindow().getDecorView().setSystemUiVisibility(
              View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
              View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
          setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
        } else {
          getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
          setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
        root.requestApplyInsets();
      }
    });
    page.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
      @Override public void onCanGoBack(GeckoSession s, boolean available) {
        histories[index] = available;
      }
      @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s, LoadRequest request) {
        if (!isAllowedUrl(KEYS[index], request.uri)) {
          return GeckoResult.fromValue(AllowOrDeny.DENY);
        }
        if (request.target == TARGET_WINDOW_NEW) {
          if (request.hasUserGesture) {
            gecko.post(() -> {
              if (s == session) s.loadUri(request.uri);
            });
          }
          return GeckoResult.fromValue(AllowOrDeny.DENY);
        }
        return GeckoResult.fromValue(AllowOrDeny.ALLOW);
      }
    });
    page.setProgressDelegate(new GeckoSession.ProgressDelegate() {
      @Override public void onPageStart(GeckoSession s, String uri) {
        if (s != session) return;
        status.setText("🦊 Yükleniyor · " + TITLES[index]);
        progress.setVisibility(View.VISIBLE);
        Log.i("ANFLIXGecko", "PAGE_START " + Uri.parse(uri).getHost());
      }
      @Override public void onPageStop(GeckoSession s, boolean success) {
        if (s != session) return;
        status.setText(success
            ? ("🦊 " + TITLES[index] + (detectedAdElements > 0
                ? " · " + detectedAdElements + " reklam öğesi gizlendi" : " · ANFLIX"))
            : "🦊 Sayfa erişim sorunu");
        progress.setVisibility(View.GONE);
        Log.i("ANFLIXGecko", "PAGE_STOP success=" + success);
      }
    });
    if (filter != null) {
      page.getWebExtensionController().setMessageDelegate(
          filter, new WebExtension.MessageDelegate() {
            @Override public GeckoResult<Object> onMessage(
                String nativeApp, Object message, WebExtension.MessageSender sender) {
              if (page == session && message instanceof JSONObject) {
                JSONObject data = (JSONObject) message;
                if ("ADSCAN".equals(data.optString("type"))) {
                  detectedAdElements = Math.max(detectedAdElements, data.optInt("hidden"));
                  Log.i("ANFLIXAdAudit", "site=" + KEYS[index] + " hidden=" + data.optInt("hidden"));
                }
              }
              return null;
            }
          }, "anflix");
    }
    page.open(runtime);
    return page;
  }

  private boolean adsBlocked() {
    return getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE)
        .getBoolean("adblock_enabled", true);
  }

  private void updateAdButton() {
    adToggle.setText(adsBlocked() ? "Reklam engelleme: Açık" : "Reklam engelleme: Kapalı");
  }

  private void toggleAds() {
    if (!filterReady || filter == null) return;
    adToggle.setEnabled(false);
    WebExtensionController controller = runtime.getWebExtensionController();
    boolean enable = !adsBlocked();
    int source = WebExtensionController.EnableSource.USER;
    (enable ? controller.enable(filter, source) : controller.disable(filter, source))
        .accept(updated -> {
          if (isDestroyed() || isFinishing()) return;
          filter = updated;
          getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE).edit()
              .putBoolean("adblock_enabled", enable).apply();
          updateAdButton();
          adToggle.setEnabled(true);
          for (GeckoSession page : sessions) {
            if (page != null) page.reload();
          }
        }, error -> {
          Log.e("ANFLIXGecko", "ADFILTER_TOGGLE_FAILED", error);
          if (!isDestroyed()) adToggle.setEnabled(true);
        });
  }

  private void installFilter() {
    boolean enabled = adsBlocked();
    WebExtensionController controller = runtime.getWebExtensionController();
    controller.ensureBuiltIn(EXTENSION, EXT_ID).accept(extension -> {
      if (isDestroyed() || isFinishing()) return;
      int source = WebExtensionController.EnableSource.USER;
      (enabled ? controller.enable(extension, source) : controller.disable(extension, source))
          .accept(updated -> startBrowsing(updated), error -> {
            Log.e("ANFLIXGecko", "ADFILTER_TOGGLE_FAILED", error);
            startBrowsing(null);
          });
    }, error -> {
      Log.e("ANFLIXGecko", "ADFILTER_FAILED", error);
      startBrowsing(null);
    });
  }

  private void startBrowsing(WebExtension extension) {
    if (isDestroyed() || isFinishing()) return;
    filter = extension;
    filterReady = true;
    adToggle.setEnabled(filter != null);
    Log.i("ANFLIXGecko", filter == null ? "ADFILTER_UNAVAILABLE" : "ADFILTER_READY");
    showSite(active);
  }

  private void showSite(int index) {
    if (!filterReady || (session != null && index == active)) return;
    if (session != null) {
      if (fullscreen) session.exitFullScreen();
      session.setActive(false);
      gecko.releaseSession();
    }
    active = index;
    detectedAdElements = 0;
    status.setText(TITLES[index]);
    progress.setVisibility(View.GONE);
    for (int tab = 0; tab < tabs.length; tab++) {
      tabs[tab].setBackgroundTintList(ColorStateList.valueOf(tab == index ? ACCENT : 0xff292432));
    }
    boolean firstVisit = sessions[index] == null;
    if (firstVisit) sessions[index] = createSession(index);
    session = sessions[index];
    gecko.setSession(session);
    session.setActive(true);
    if (firstVisit) session.loadUri(HOMES[index]);
  }

  @Override protected void onSaveInstanceState(Bundle state) {
    state.putInt("activeTab", active);
    super.onSaveInstanceState(state);
  }

  private void reload() {
    if (session != null) session.reload();
  }

  private void goBack() {
    if (fullscreen && session != null) {
      session.exitFullScreen();
    } else if (session != null && histories[active]) {
      session.goBack();
    } else finish();
  }

  @Override public void onBackPressed() { goBack(); }

  @Override protected void onDestroy() {
    if (session != null) gecko.releaseSession();
    session = null;
    for (GeckoSession page : sessions) {
      if (page != null) page.close();
    }
    super.onDestroy();
  }
}
