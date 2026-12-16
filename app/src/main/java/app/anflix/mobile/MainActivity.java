package app.anflix.mobile;
import android.app.Activity;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.widget.Toast;
import org.json.JSONArray;
import java.util.UUID;
import java.util.Map;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceError;
import android.webkit.ConsoleMessage;
import android.util.Log;
import android.webkit.JavascriptInterface;
import org.json.JSONObject;
import android.widget.FrameLayout;

public class MainActivity extends Activity {
  private static final int CHOOSE_FILE = 118;
  private static final int NATIVE_PLAYER = 119;
  private static final int PICK_LOCAL_VIDEO = 120;
  private static final String LOCAL_PREFS = "ANFLIX_SAF_VIDEOS";
  private FrameLayout container;
  private WebView web;
  private ValueCallback<Uri[]> callback;
  private View fullscreenView;
  private WebChromeClient.CustomViewCallback fullscreenCallback;

  private SharedPreferences localPrefs() {
    return getSharedPreferences(LOCAL_PREFS, MODE_PRIVATE);
  }

  /** Only Storage Access Framework-picked documents can become local playable entries. */
  private void pickLocalVideo() {
    Intent request = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    request.setType("video/*");
    request.addCategory(Intent.CATEGORY_OPENABLE);
    request.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    try {
      startActivityForResult(request, PICK_LOCAL_VIDEO);
    } catch (Exception e) {
      Toast.makeText(this, "Video dosyası seçilemiyor.", Toast.LENGTH_SHORT).show();
    }
  }

  private String displayName(Uri uri) {
    String name = "Yerel video";
    try (Cursor cursor = getContentResolver().query(uri,
      new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if (cursor != null && cursor.moveToFirst()) {
        int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
        if (column >= 0) name = cursor.getString(column);
      }
    } catch (Exception ignored) { }
    if (name == null || name.trim().isEmpty()) return "Yerel video";
    return name.substring(0, Math.min(160, name.length()));
  }

  private void sendLocalLibrary() {
    if (web == null) return;
    JSONArray entries = new JSONArray();
    final SharedPreferences pref = localPrefs();
    for (Map.Entry<String,?> item : pref.getAll().entrySet()) {
      String id = item.getKey();
      if (!id.matches("local:[0-9a-fA-F-]{36}") || !(item.getValue() instanceof String)) continue;
      String title = pref.getString(id + "#name", "Yerel video");
      JSONObject row = new JSONObject();
      try {
        row.put("id", id);
        row.put("name", title == null ? "Yerel video" : title);
        entries.put(row);
      } catch (Exception ignored) { }
    }
    String js = "window.anflixLocalLibrarySync && window.anflixLocalLibrarySync(" + entries.toString() + ")";
    web.evaluateJavascript(js, null);
  }

  private void openLocalVideo(String id, long positionMs) {
    if (id == null || !id.matches("local:[0-9a-fA-F-]{36}")) return;
    String saved = localPrefs().getString(id, null);
    if (saved == null) return;
    try {
      Uri uri = Uri.parse(saved);
      if (!"content".equalsIgnoreCase(uri.getScheme()) || uri.getAuthority() == null) return;
      Intent play = new Intent(this, NativePlayerActivity.class);
      play.putExtra("url", saved);
      play.putExtra("localMedia", true);
      play.putExtra("title", localPrefs().getString(id+"#name", "Yerel video"));
      play.putExtra("mediaId", id);
      play.putExtra("startMs", Math.max(0, positionMs));
      startActivityForResult(play, NATIVE_PLAYER);
    } catch (Exception e) {
      Toast.makeText(this,"Bu video açılamıyor; yeniden seçmeyi dene.",Toast.LENGTH_LONG).show();
    }
  }

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    container = new FrameLayout(this);
    if (android.os.Build.VERSION.SDK_INT >= 30) {
      container.setOnApplyWindowInsetsListener((v, insets) -> {
        android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
            | android.view.WindowInsets.Type.displayCutout() | android.view.WindowInsets.Type.ime());
        v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
        return insets;
      });
    }
    if (android.os.Build.VERSION.SDK_INT >= 33)
      getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
          android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::onBackPressed);
    web = new WebView(this);
    container.addView(web, new FrameLayout.LayoutParams(-1, -1));
    setContentView(container);
    web.setBackgroundColor(0xff10121a);
    WebSettings settings = web.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(true);
    settings.setAllowContentAccess(false);
    settings.setAllowFileAccess(false);
    settings.setMediaPlaybackRequiresUserGesture(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        return !"file:///android_asset/index.html".equals(request.getUrl().toString());
      }
      @Override public void onPageFinished(WebView view, String url) {
        Log.i("ANFLIXWeb", "PAGE_FINISHED " + url);
        view.evaluateJavascript("JSON.stringify({title:document.title,body:document.body&&document.body.innerText.slice(0,100),ready:document.readyState})",
          result -> Log.i("ANFLIXWeb", "DOM " + result));
        sendLocalLibrary();
      }
      @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (request.isForMainFrame()) Log.e("ANFLIXWeb", "PAGE_ERROR: " + error.getDescription());
      }
    });
    web.addJavascriptInterface(new Object() {
      @JavascriptInterface public void voiceSearch() {
        runOnUiThread(() -> {
          Intent listen = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
          listen.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
              android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
          listen.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"tr-TR");
          listen.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,"Film veya dizi adı söyle");
          try { startActivityForResult(listen,121); }
          catch (android.content.ActivityNotFoundException | SecurityException e) {
            Toast.makeText(MainActivity.this,"Sesli arama kullanılamıyor. Yazarak arayabilirsin.",Toast.LENGTH_LONG).show();
          }
        });
      }
      @JavascriptInterface public void openPlatform(String name) {
        String url = "netflix".equals(name) ? "https://www.netflix.com/tr/" :
            "prime".equals(name) ? "https://www.primevideo.com/" :
            "disney".equals(name) ? "https://www.disneyplus.com/" : null;
        if (url == null) return;
        runOnUiThread(() -> {
          try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
          catch (android.content.ActivityNotFoundException | SecurityException e) {
            Toast.makeText(MainActivity.this,"Bağlantı açılamadı.",Toast.LENGTH_SHORT).show();
          }
        });
      }
      @JavascriptInterface public void openSport(String site) {
        if (!"liveball".equals(site) && !"sportplus".equals(site)) return;
        runOnUiThread(() -> {
          Intent intent = new Intent(MainActivity.this,SportsGeckoActivity.class);
          intent.putExtra("site",site);
          intent.putExtra("url","liveball".equals(site) ? "https://liveball.sx/league/tr-superleague" : "https://tur.sportplus.tv/football/");
          startActivity(intent);
        });
      }
      @JavascriptInterface public void openDizilla() {
        runOnUiThread(() -> {
          Intent page = new Intent(MainActivity.this, FilmMakinesiActivity.class);
          page.putExtra("site", "dizilla");
          page.putExtra("section", "home");
          startActivity(page);
        });
      }
      @JavascriptInterface public void openFilmMakinesi(String section) {
        runOnUiThread(() -> {
          try { FilmMakinesiActivity.launchFilm(MainActivity.this); }
          catch (android.content.ActivityNotFoundException | SecurityException e) {
            Toast.makeText(MainActivity.this,"Tarayıcı açılamadı. Varsayılan tarayıcını kontrol et.",Toast.LENGTH_LONG).show();
          }
        });
      }
      @JavascriptInterface public void pickLocalVideo() {
        runOnUiThread(() -> MainActivity.this.pickLocalVideo());
      }
      @JavascriptInterface public void reopenLocalVideo(String id, long startMs) {
        runOnUiThread(() -> openLocalVideo(id, startMs));
      }
      @JavascriptInterface public void forgetLocalVideo(String id) {
        runOnUiThread(() -> {
          if (id != null && id.matches("local:[0-9a-fA-F-]{36}")) {
            localPrefs().edit().remove(id).remove(id+"#name").apply();
            sendLocalLibrary();
          }
        });
      }
      @JavascriptInterface public void openPlayer(String url, String title, String mediaId, long startMs) {
        try {
          Uri uri = Uri.parse(url);
          if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) return;
          final Intent intent = new Intent(MainActivity.this, NativePlayerActivity.class);
          intent.putExtra("url", url);
          intent.putExtra("title", title == null ? "ANFLIX" : title.substring(0, Math.min(title.length(), 180)));
          intent.putExtra("mediaId", mediaId == null ? "" : mediaId.substring(0, Math.min(mediaId.length(), 240)));
          intent.putExtra("startMs", Math.max(0L, startMs));
          runOnUiThread(() -> startActivityForResult(intent, NATIVE_PLAYER));
        } catch (Exception ignored) { }
      }
    }, "ANFLIX_NATIVE");
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onConsoleMessage(ConsoleMessage message) {
        Log.i("ANFLIXWeb", "JS " + message.messageLevel() + " " + message.message()
          + " (" + message.sourceId() + ":" + message.lineNumber() + ")");
        return true;
      }
      @Override public boolean onShowFileChooser(WebView view,
        ValueCallback<Uri[]> filePathCallback, FileChooserParams params) {
        if (callback != null) callback.onReceiveValue(null);
        callback = filePathCallback;
        try {
          startActivityForResult(params.createIntent(), CHOOSE_FILE);
          return true;
        } catch (Exception e) {
          callback = null;
          return false;
        }
      }
      @Override public void onShowCustomView(View view, CustomViewCallback cb) {
        if (fullscreenView != null) { cb.onCustomViewHidden(); return; }
        fullscreenView = view;
        fullscreenCallback = cb;
        web.setVisibility(View.GONE);
        container.addView(view, new FrameLayout.LayoutParams(-1, -1));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN |
          View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
      }
      @Override public void onHideCustomView() {
        if (fullscreenView == null) return;
        container.removeView(fullscreenView);
        fullscreenView = null;
        fullscreenCallback.onCustomViewHidden();
        fullscreenCallback = null;
        web.setVisibility(View.VISIBLE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
      }
    });
    web.loadUrl("file:///android_asset/index.html");
  }
  @Override protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request == PICK_LOCAL_VIDEO && result == RESULT_OK && data != null && data.getData() != null) {
      Uri uri = data.getData();
      if ("content".equalsIgnoreCase(uri.getScheme()) && uri.getAuthority() != null) {
        boolean persisted = false;
        try {
          getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
          persisted = true;
        } catch (SecurityException ignored) { }
        String id = "local:" + UUID.randomUUID().toString();
        String title = displayName(uri);
        if (persisted) {
          localPrefs().edit().putString(id, uri.toString()).putString(id+"#name", title).apply();
          sendLocalLibrary();
          openLocalVideo(id, 0);
        } else {
          // Non-persistable grants are playable in this session but not saved to the library.
          Intent play = new Intent(this, NativePlayerActivity.class);
          play.putExtra("url",uri.toString());
          play.putExtra("localMedia",true);
          play.putExtra("title",title);
          play.putExtra("mediaId",id);
          startActivityForResult(play,NATIVE_PLAYER);
        }
      }
    }
    if (request == 121 && result == RESULT_OK && data != null && web != null) {
      java.util.ArrayList<String> words = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
      if (words != null && !words.isEmpty())
        web.evaluateJavascript("window.anflixVoice && window.anflixVoice(" + JSONObject.quote(words.get(0)) + ")", null);
    }
    if (request == NATIVE_PLAYER && data != null && web != null) {
      String id = data.getStringExtra("mediaId");
      long millis = data.getLongExtra("positionMs", 0L);
      boolean ended = data.getBooleanExtra("ended",false);
      if (id != null && (millis > 0L || ended)) {
        String js = "window.anflixNativeProgress && window.anflixNativeProgress(" + JSONObject.quote(id) + "," + (millis / 1000.0) + "," + ended + ")";
        web.evaluateJavascript(js, null);
      }
    }
    if (request == CHOOSE_FILE && callback != null) {
      callback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
      callback = null;
    }
  }
  @Override public void onBackPressed() {
    if (fullscreenView != null) web.getWebChromeClient().onHideCustomView();
    else web.evaluateJavascript("Boolean(window.anflixBack && window.anflixBack())", handled -> {
      if (!"true".equals(handled) && !isFinishing() && !isDestroyed()) finish();
    });
  }
  @Override protected void onDestroy() {
    if (callback != null) callback.onReceiveValue(null);
    container.removeView(web);
    web.destroy();
    super.onDestroy();
  }
}
