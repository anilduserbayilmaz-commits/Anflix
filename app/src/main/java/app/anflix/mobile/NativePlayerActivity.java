package app.anflix.mobile;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

/** A full-screen, native Media3 player for verified HTTPS or SAF-granted local media. */
public final class NativePlayerActivity extends Activity {
  private ExoPlayer player;
  private TextView message;
  private String mediaId = "";
  private final Handler loadingHandler = new Handler(Looper.getMainLooper());
  private Runnable pendingNotice;
  private static final String TAG = "ANFLIXPlayer";
  private Runnable playbackProbe;

  @Override public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    String url = getIntent().getStringExtra("url");
    mediaId = getIntent().getStringExtra("mediaId");
    if (mediaId == null) mediaId = "";
    Uri uri = url == null ? Uri.EMPTY : Uri.parse(url);
    boolean localDocument = getIntent().getBooleanExtra("localMedia", false);
    boolean validUri = localDocument
      ? "content".equalsIgnoreCase(uri.getScheme()) && uri.getAuthority() != null
      : "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null;
    if (!validUri) {
      finish();
      return;
    }
    getWindow().setStatusBarColor(Color.BLACK);
    getWindow().setNavigationBarColor(Color.BLACK);
    FrameLayout root = new FrameLayout(this);
    root.setBackgroundColor(Color.BLACK);
    PlayerView view = new PlayerView(this);
    view.setUseController(true);
    root.addView(view, new FrameLayout.LayoutParams(-1,-1));
    message = new TextView(this);
    message.setTextColor(Color.WHITE);
    message.setTextSize(14);
    message.setPadding(24,24,24,24);
    message.setBackgroundColor(0xCC15151D);
    message.setVisibility(TextView.GONE);
    FrameLayout.LayoutParams label = new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);
    root.addView(message,label);
    setContentView(root);
    player = new ExoPlayer.Builder(this).build();
    view.setPlayer(player);
    message.setText("Video yükleniyor…");
    message.setVisibility(TextView.VISIBLE);
    pendingNotice = () -> {
      if (player != null && player.getPlaybackState() != Player.STATE_READY) {
        message.setText("Video 20 saniyedir başlamadı. Sunucu yanıt vermiyor olabilir.\nBu kaynağın çalışması doğrulanmadı.");
        message.setVisibility(TextView.VISIBLE);
      }
    };
    loadingHandler.postDelayed(pendingNotice, 20000);
    player.addListener(new Player.Listener() {
      @Override public void onPlaybackStateChanged(int state) {
        if (state == Player.STATE_READY) {
          Log.i(TAG, "STATE_READY mediaId="+mediaId+" durationMs="+player.getDuration());
          if (playbackProbe == null) {
            playbackProbe = new Runnable() {
              @Override public void run() {
                if (player != null) {
                  Log.i(TAG,"POSITION mediaId="+mediaId+" positionMs="+player.getCurrentPosition()+" playing="+player.isPlaying());
                  loadingHandler.postDelayed(this, 3000);
                }
              }
            };
            loadingHandler.postDelayed(playbackProbe, 3000);
          }
          message.setVisibility(TextView.GONE);
          if (pendingNotice != null) loadingHandler.removeCallbacks(pendingNotice);
        } else if (state == Player.STATE_BUFFERING) {
          message.setText("Video yükleniyor…");
          message.setVisibility(TextView.VISIBLE);
        }
      }
      @Override public void onIsPlayingChanged(boolean isPlaying) { Log.i(TAG,"IS_PLAYING="+isPlaying+" mediaId="+mediaId); }
      @Override public void onPlayerError(PlaybackException error) {
        Log.e(TAG,"PLAYER_ERROR mediaId="+mediaId+" code="+error.getErrorCodeName(),error);
        if (pendingNotice != null) loadingHandler.removeCallbacks(pendingNotice);
        message.setText("Video açılamadı: " + error.getErrorCodeName() +
          "\nKaynak bağlantısı veya video sunucusu çalışmıyor olabilir.");
        message.setVisibility(TextView.VISIBLE);
      }
    });
    player.setMediaItem(MediaItem.fromUri(uri));
    long start = Math.max(0L,getIntent().getLongExtra("startMs",0L));
    if (start > 0L) player.seekTo(start);
    player.prepare();
    player.play();
  }

  @Override public void finish() {
    if (player != null) {
      Intent result = new Intent();
      result.putExtra("mediaId",mediaId);
      result.putExtra("positionMs",Math.max(0L,player.getCurrentPosition()));
      setResult(Activity.RESULT_OK,result);
    }
    super.finish();
  }
  @Override public void onStop() {
    if (player != null) player.pause();
    super.onStop();
  }
  @Override public void onDestroy() {
    if (pendingNotice != null) loadingHandler.removeCallbacks(pendingNotice);
    if (playbackProbe != null) loadingHandler.removeCallbacks(playbackProbe);
    if (player != null) {
      player.release();
      player = null;
    }
    super.onDestroy();
  }
}