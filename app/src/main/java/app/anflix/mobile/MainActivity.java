package app.anflix.mobile;
import android.app.Activity;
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
  private FrameLayout container;
  private WebView web;
  private ValueCallback<Uri[]> callback;
  private View fullscreenView;
  private WebChromeClient.CustomViewCallback fullscreenCallback;

  @Override public void onCreate(Bundle state) {
    super.onCreate(state);
    container = new FrameLayout(this);
    web = new WebView(this);
    container.addView(web, new FrameLayout.LayoutParams(-1, -1));
    setContentView(container);
    web.setBackgroundColor(0xff10121a);
    WebSettings settings = web.getSettings();
    settings.setJavaScriptEnabled(true);
    settings.setDomStorageEnabled(true);
    settings.setAllowContentAccess(true);
    settings.setAllowFileAccess(true);
    settings.setMediaPlaybackRequiresUserGesture(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageFinished(WebView view, String url) {
        Log.i("ANFLIXWeb", "PAGE_FINISHED " + url);
        view.evaluateJavascript("JSON.stringify({title:document.title,body:document.body&&document.body.innerText.slice(0,100),ready:document.readyState})",
          result -> Log.i("ANFLIXWeb", "DOM " + result));
      }
      @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (request.isForMainFrame()) Log.e("ANFLIXWeb", "PAGE_ERROR: " + error.getDescription());
      }
    });
    web.addJavascriptInterface(new Object() {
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
    if (request == NATIVE_PLAYER && data != null && web != null) {
      String id = data.getStringExtra("mediaId");
      long millis = data.getLongExtra("positionMs", 0L);
      if (id != null && millis > 0L) {
        String js = "window.anflixNativeProgress && window.anflixNativeProgress(" + JSONObject.quote(id) + "," + (millis / 1000.0) + ")";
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
    else if (web.canGoBack()) web.goBack();
    else super.onBackPressed();
  }
  @Override protected void onDestroy() {
    if (callback != null) callback.onReceiveValue(null);
    container.removeView(web);
    web.destroy();
    super.onDestroy();
  }
}