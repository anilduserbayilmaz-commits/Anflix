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

/**
 * Firefox's Gecko engine inside ANFLIX (no external browser or Custom Tab).
 *
 * Hosts both sports tabs. Playback depends on the site, codec and region.
 * An app-bundled WebExtension removes known gambling ads and first-party cards.
 */
public final class SportsGeckoActivity extends Activity {
  public static final String EXTRA_SITE = "site";
  public static final String EXTRA_URL = "url";
  private static final String LIVE = "https://liveball.sx/league/tr-superleague";
  private static final String SPORT = "https://tur.sportplus.tv/football/";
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
  private String currentSite = "sportplus";
  private String url = SPORT;
  private boolean hasHistory;
  private boolean fullscreen;
  private int detectedAdElements;

  public static boolean isAllowedUrl(String site, String value) {
    if (value == null) return false;
    Uri uri;
    try { uri = Uri.parse(value); } catch (Exception ex) { return false; }
    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null
        || uri.getHost() == null) return false;
    String h = uri.getHost().toLowerCase(java.util.Locale.ROOT);
    if ("liveball".equals(site)) return h.equals("liveball.sx") || h.endsWith(".liveball.sx");
    return h.equals("sportplus.tv") || h.endsWith(".sportplus.tv");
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
    currentSite = "liveball".equals(getIntent().getStringExtra(EXTRA_SITE))
        ? "liveball" : "sportplus";
    String candidate = getIntent().getStringExtra(EXTRA_URL);
    url = isAllowedUrl(currentSite, candidate) ? candidate :
        "liveball".equals(currentSite) ? LIVE : SPORT;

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

    gecko = new GeckoView(this);
    gecko.setBackgroundColor(Color.BLACK);
    content.addView(gecko, new LinearLayout.LayoutParams(-1, 0, 1f));

    footer = new LinearLayout(this);
    footer.setGravity(Gravity.CENTER);
    footer.setPadding(dp(7), dp(3), dp(7), dp(3));
    footer.setBackgroundColor(0xff191621);
    content.addView(footer, new LinearLayout.LayoutParams(-1, dp(56)));
    footer.addView(button("LiveBall", () -> loadSite("liveball")),
        new LinearLayout.LayoutParams(0, dp(48), 1f));
    footer.addView(button("SportPlus", () -> loadSite("sportplus")),
        new LinearLayout.LayoutParams(0, dp(48), 1f));

    if (Build.VERSION.SDK_INT >= 33)
      getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
          android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);

    try {
      if (runtime == null) runtime = GeckoRuntime.create(getApplicationContext());
      session = new GeckoSession();
      // The site's player has to actually enter playing state; page load alone
      // does not prove a match is streaming. Show media activity honestly.
      session.setMediaSessionDelegate(new MediaSession.Delegate() {
        @Override public void onActivated(GeckoSession s, MediaSession media) {
          Log.i("ANFLIXMedia", "ACTIVATED");
        }
        @Override public void onPlay(GeckoSession s, MediaSession media) {
          Log.i("ANFLIXMedia", "PLAYING");
          status.setText("▶ Medya oynatılıyor · " + currentSite);
        }
        @Override public void onPause(GeckoSession s, MediaSession media) {
          Log.i("ANFLIXMedia", "PAUSED");
        }
        @Override public void onStop(GeckoSession s, MediaSession media) {
          Log.i("ANFLIXMedia", "STOPPED");
        }
      });
      session.setContentDelegate(new GeckoSession.ContentDelegate() {
        @Override public void onFullScreen(GeckoSession s, boolean yes) {
          fullscreen = yes;
          header.setVisibility(yes ? View.GONE : View.VISIBLE);
          footer.setVisibility(yes ? View.GONE : View.VISIBLE);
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
      session.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
        @Override public GeckoResult<AllowOrDeny> onLoadRequest(
            GeckoSession s, LoadRequest request) {
          if (!isAllowedUrl(currentSite, request.uri)) {
            Log.i("ANFLIXGecko", "BLOCKED_TOP_LEVEL_NAVIGATION");
            return GeckoResult.fromValue(AllowOrDeny.DENY);
          }
          if (request.target == TARGET_WINDOW_NEW) {
            if (request.hasUserGesture) {
              String destination = request.uri;
              gecko.post(() -> {
                if (session == s && isAllowedUrl(currentSite, destination)) {
                  s.loadUri(destination);
                }
              });
            }
            return GeckoResult.fromValue(AllowOrDeny.DENY);
          }
          return GeckoResult.fromValue(AllowOrDeny.ALLOW);
        }

        @Override public GeckoResult<GeckoSession> onNewSession(GeckoSession s, String uri) {
          return null;
        }


        @Override public void onCanGoBack(GeckoSession s, boolean available) {
          hasHistory = available;
        }
      });
      session.setProgressDelegate(new GeckoSession.ProgressDelegate() {
        @Override public void onPageStart(GeckoSession s, String uri) {
          status.setText("🦊 Yükleniyor · " + currentSite);
          progress.setVisibility(View.VISIBLE);
          Log.i("ANFLIXGecko", "PAGE_START " + Uri.parse(uri).getHost());
        }
        @Override public void onPageStop(GeckoSession s, boolean success) {
          status.setText(success
              ? ("🦊 " + currentSite + (detectedAdElements > 0
                  ? " · " + detectedAdElements + " reklam öğesi gizlendi" : " · ANFLIX"))
              : "🦊 Sayfa erişim sorunu");
          progress.setVisibility(View.GONE);
          Log.i("ANFLIXGecko", "PAGE_STOP success=" + success);
        }
      });
      session.open(runtime);
      gecko.setSession(session);
      installFilterAndOpen();
    } catch (Exception e) {
      Log.e("ANFLIXGecko", "ENGINE_INIT_FAILED", e);
      status.setText("Gecko motoru başlatılamadı");
      android.widget.Toast.makeText(this, "Dahili Firefox motoru açılamadı.",
          android.widget.Toast.LENGTH_LONG).show();
    }
  }

  private void installFilterAndOpen() {
    boolean enabled = getSharedPreferences("ANFLIX_PRIVACY", MODE_PRIVATE)
        .getBoolean("adblock_enabled", true);
    // Built-in addon persists across GeckoRuntime sessions. Enabling/disabling
    // it explicitly keeps ANFLIX's saved Reklam engelleme toggle truthful.
    runtime.getWebExtensionController().ensureBuiltIn(EXTENSION, EXT_ID).accept(
        extension -> {
          // Local diagnostic counts only: no website URLs, cookies, or page
          // content are transmitted off-device.
          session.getWebExtensionController().setMessageDelegate(
              extension, new WebExtension.MessageDelegate() {
                @Override public GeckoResult<Object> onMessage(
                    String nativeApp, Object message, WebExtension.MessageSender sender) {
                  if (message instanceof JSONObject) {
                    JSONObject data = (JSONObject)message;
                    if ("ADSCAN".equals(data.optString("type"))) {
                      int hidden = data.optInt("hidden");
                      detectedAdElements = Math.max(detectedAdElements, hidden);
                      if (detectedAdElements > 0)
                        status.setText("🦊 " + currentSite + " · "
                            + detectedAdElements + " reklam öğesi gizlendi");
                      Log.i("ANFLIXAdAudit",
                          "ads=" + data.optInt("suspect") +
                          " hidden=" + hidden +
                          " frames=" + data.optInt("frames") +
                          " images=" + data.optInt("images"));
                    }
                  }
                  return null;
                }
              }, "anflix");
          int source = WebExtensionController.EnableSource.USER;
          (enabled ? runtime.getWebExtensionController().enable(extension, source)
                   : runtime.getWebExtensionController().disable(extension, source))
              .accept(updated -> {
                Log.i("ANFLIXGecko", enabled ? "ADFILTER_READY " + EXT_ID : "ADFILTER_DISABLED");
                session.loadUri(url);
              }, error -> {
                Log.e("ANFLIXGecko", "ADFILTER_TOGGLE_FAILED", error);
                status.setText("🦊 Reklam filtresi durumu belirsiz");
                session.loadUri(url);
              });
        },
        error -> {
          Log.e("ANFLIXGecko", "ADFILTER_FAILED", error);
          status.setText("🦊 Reklam filtresi yüklenemedi");
          session.loadUri(url);
        });
  }

  private void loadSite(String next) {
    if (session == null) return;
    currentSite = next;
    detectedAdElements = 0;
    url = "liveball".equals(next) ? LIVE : SPORT;
    session.loadUri(url);
    Log.i("ANFLIXGecko", "SITE " + currentSite);
  }

  private void reload() {
    if (session != null) session.reload();
  }

  private void goBack() {
    if (fullscreen && session != null) {
      session.exitFullScreen();
    } else if (session != null && hasHistory) {
      session.goBack();
    } else finish();
  }

  @Override public void onBackPressed() { goBack(); }

  @Override protected void onDestroy() {
    if (session != null) {
      gecko.releaseSession();
      session.close();
      session = null;
    }
    super.onDestroy();
  }
}
