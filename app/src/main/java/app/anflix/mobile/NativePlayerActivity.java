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
    view.setShowNextButton(false);
    view.setShowPreviousButton(false);
    view.setShowSubtitleButton(true);
    view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);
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
    player = new ExoPlayer.Builder(this).setSeekBackIncrementMs(10000L)
        .setSeekForwardIncrementMs(10000L).build();
    message.setOnClickListener(v -> {
      if (player != null && player.getPlayerError() != null) {
        message.setText("Tekrar deneniyor…");
        message.setFocusable(false);
        player.prepare();
        player.play();
      }
    });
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
          message.setFocusable(false);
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
        message.setFocusable(true);
        message.setText("Video açılamadı · Tekrar denemek için dokun veya OK tuşuna bas." +
          "\nKaynak bağlantısını kontrol et.");
        message.setVisibility(TextView.VISIBLE);
        message.requestFocus();
      }
    });
    player.setMediaItem(MediaItem.fromUri(uri));
    long start = Math.max(0L,getIntent().getLongExtra("startMs",0L));
    if (savedInstanceState != null) start = savedInstanceState.getLong("position",start);
    if (start > 0L) player.seekTo(start);
    player.prepare();
    player.setPlayWhenReady(savedInstanceState == null || savedInstanceState.getBoolean("playing",true));
  }

  @Override protected void onSaveInstanceState(Bundle out) {
    if (player != null) {
      out.putLong("position",Math.max(0,player.getCurrentPosition()));
      out.putBoolean("playing",player.getPlayWhenReady());
    }
    super.onSaveInstanceState(out);
  }

  @Override public void finish() {
    if (player != null) {
      Intent result = new Intent();
      result.putExtra("mediaId",mediaId);
      result.putExtra("ended",player.getPlaybackState() == Player.STATE_ENDED);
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

    if (player != null) {
      player.release();
      player = null;
    }
    super.onDestroy();
  }
}
