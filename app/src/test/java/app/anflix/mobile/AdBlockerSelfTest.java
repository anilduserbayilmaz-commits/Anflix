package app.anflix.mobile;

public final class AdBlockerSelfTest {
  private static void check(boolean ok, String label) {
    if (!ok) throw new AssertionError(label);
  }
  public static void main(String[] args) {
    check(AdBlocker.isKnownAdHost("googleads.g.doubleclick.net"), "doubleclick ad host");
    check(AdBlocker.isKnownAdHost("ads.pubmatic.com"), "pubmatic ad host");
    check(AdBlocker.isKnownAdHost("ads.mgid.com"), "mgid ad host");
    check(AdBlocker.isKnownAdHost("AdNxs.Com"), "case insensitive");
    check(!AdBlocker.isKnownAdHost("evil-doubleclick.net"), "label boundary");
    check(!AdBlocker.isKnownAdHost("doubleclick.net.example.com"), "suffix spoof");
    check(AdBlocker.isGamblingAdHost("cdn.stake.com"), "block Stake ad assets");
    check(AdBlocker.isGamblingAdHost("1xbet.com"), "block 1xbet");
    check(AdBlocker.isGamblingAdHost("promo.1win.com"), "block 1win");
    check(!AdBlocker.isGamblingAdHost("sportplus.tv"), "do not block sports source");
    check(!AdBlocker.isGamblingAdHost("notstake.com"), "respect gambling host boundaries");
    check(!AdBlocker.isGamblingAdHost("video.cdn.example"), "preserve generic video CDN");
    check(!AdBlocker.isKnownAdHost("dizilla.la"), "keep Dizilla website");
    check(!AdBlocker.isKnownAdHost("filmmakinesi.to"), "keep FilmMakinesi website");
    check(!AdBlocker.isKnownAdHost("liveball.sx"), "keep LiveBall website");
    check(!AdBlocker.isKnownAdHost("tur.sportplus.tv"), "keep SportPlus website");
    check(!AdBlocker.isKnownAdHost("cdn.jsdelivr.net"), "keep library CDN");
    check(!AdBlocker.isKnownAdHost("player.example.org"), "keep player");
    check(AdBlocker.shouldBlock("ads.pubmatic.com", "/ad/script.js", false), "block ad script");
    check(!AdBlocker.shouldBlock("ads.pubmatic.com", "/ad/script.js", true), "keep main frame");
    check(!AdBlocker.shouldBlock("cdn.example.org", "/ads/banner.js", false), "no generic path blocking");
    check(!AdBlocker.shouldBlock("googleads.g.doubleclick.net", "/video/main.m3u8", false), "preserve m3u8");
    check(!AdBlocker.shouldBlock("googleads.g.doubleclick.net", "/video/main.mp4", false), "preserve mp4");
    check(!AdBlocker.shouldBlock("googleads.g.doubleclick.net", "/segment.m4s", false), "preserve m4s");
    check(!AdBlocker.shouldBlock("googleads.g.doubleclick.net", "/caption.vtt", false), "preserve captions");
    check(!AdBlocker.shouldBlock(null, null, false), "null safety");
    System.out.println("ANFLIX AdBlockerSelfTest PASS");
  }
}
