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
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

/** A full-screen, native Media3 player for verified HTTPS video links. */
public final class NativePlayerActivity extends Activity {
  private ExoPlayer player;
  private TextView message;
  private String mediaId = "";

  @Override public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    String url = getIntent().getStringExtra("url");
    mediaId = getIntent().getStringExtra("mediaId");
    if (mediaId == null) mediaId = "";
    Uri uri = url == null ? Uri.EMPTY : Uri.parse(url);
    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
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
    player.addListener(new Player.Listener() {
      @Override public void onPlayerError(PlaybackException error) {
        message.setText("Video açılamadı. Bağlantı veya format desteklenmiyor.\n" + error.getErrorCodeName());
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
    if (player != null) {
      player.release();
      player = null;
    }
    super.onDestroy();
  }
}