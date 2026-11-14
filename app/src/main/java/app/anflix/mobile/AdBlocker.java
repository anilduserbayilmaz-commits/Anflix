package app.anflix.mobile;

import java.util.Locale;

/**
 * Small, conservative offline host filter for ANFLIX WebViews.
 *
 * Do not block CDN/video/player traffic, same-site assets, or top-level
 * documents. No remote blocklist is downloaded and no browsing data is sent
 * anywhere. False positives can be switched off instantly in the UI.
 */
public final class AdBlocker {
  private static final String[] AD_HOSTS = {
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "adservice.google.com",
      "googletagservices.com",
      "2mdn.net",
      "adnxs.com",
      "adsrvr.org",
      "pubmatic.com",
      "rubiconproject.com",
      "openx.net",
      "smartadserver.com",
      "criteo.com",
      "taboola.com",
      "outbrain.com",
      "mgid.com",
      "quantserve.com",
      "scorecardresearch.com",
      "media.net",
      "contextweb.com",
      "yieldmo.com",
      "sharethrough.com"
  };

  private static final String[] GAMBLING_HOSTS = {
      "stake.com", "1win.com", "1win.bet", "1xbet.com",
      "1xbet.co", "888starz.bet", "888starz.com", "melbet.com",
      "mostbet.com", "parimatch.com", "linebet.com"
  };

  public static boolean isGamblingAdHost(String host) {
    if (host == null) return false;
    String name = host.toLowerCase(Locale.ROOT);
    if (name.endsWith(".")) name = name.substring(0, name.length() - 1);
    for (String blocked : GAMBLING_HOSTS) {
      if (name.equals(blocked) || name.endsWith("." + blocked)) return true;
    }
    return false;
  }

  private AdBlocker() { }

  public static boolean isKnownAdHost(String host) {
    if (host == null) return false;
    String normalized = host.toLowerCase(Locale.ROOT);
    if (normalized.endsWith(".")) normalized = normalized.substring(0, normalized.length() - 1);
    for (String blocked : AD_HOSTS) {
      if (normalized.equals(blocked) || normalized.endsWith("." + blocked)) return true;
    }
    return false;
  }

  /**
   * Skip main frames and media segments so a working stream is never
   * accidentally killed by generic path matching.
   */
  public static boolean shouldBlock(String host, String path, boolean mainFrame) {
    if (mainFrame || !isKnownAdHost(host)) return false;
    String name = path == null ? "" : path.toLowerCase(Locale.ROOT);
    return !(name.endsWith(".mp4") || name.endsWith(".m3u8") ||
        name.endsWith(".mpd") || name.endsWith(".m4s") ||
        name.endsWith(".webm") || name.endsWith(".ts") ||
        name.endsWith(".vtt") || name.endsWith(".srt"));
  }
}
