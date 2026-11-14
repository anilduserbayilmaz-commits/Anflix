/* ANFLIX Gecko sports request blocker.
 * This embedded Gecko instance is used only by the sports pages.
 * Protect player streams and video segments; deny ad requests and
 * off-site top-level redirects/popunders inside the sports player.
 */
(() => {
  "use strict";
  const blocked = [
    "1win.com", "1win.bet", "1xbet.com", "1xbet.co", "stake.com",
    "888starz.com", "888starz.bet", "melbet.com", "mostbet.com",
    "parimatch.com", "linebet.com", "betwinner.com",
    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
    "googletagservices.com", "adservice.google.com", "2mdn.net",
    "adnxs.com", "adsrvr.org", "pubmatic.com", "rubiconproject.com",
    "openx.net", "smartadserver.com", "criteo.com",
    "taboola.com", "outbrain.com", "mgid.com", "popads.net",
    "exoclick.com", "propellerads.com", "onclickads.net"
  ];
  function matches(host) {
    const h = String(host || "").toLowerCase();
    return blocked.some(x => h === x || h.endsWith("." + x));
  }
  function sports(host) {
    const h = String(host || "").toLowerCase();
    return ["sportplus.tv","liveball.sx"].some(x => h === x || h.endsWith("." + x));
  }
  const media = /\.(?:mp4|m3u8|mpd|m4s|webm|ts|vtt|srt)(?:\?|$)/i;
  browser.webRequest.onBeforeRequest.addListener(details => {
    try {
      const host = new URL(details.url).hostname;
      // A sports link must not replace the ANFLIX player with an ad landing page.
      // External video iframes remain permitted: they are sub_frame requests.
      if (details.type === "main_frame")
        return sports(host) ? {} : {cancel:true};
      if (media.test(details.url)) return {};
      return matches(host) ? {cancel:true} : {};
    } catch (_) { return {}; }
  }, {urls:["<all_urls>"]}, ["blocking"]);
})();