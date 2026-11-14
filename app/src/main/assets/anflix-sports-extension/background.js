/* ANFLIX native GeckoView extension. The filter is deliberately host-specific.
 * Media and iframe streams are not inspected or rewritten; only known
 * gambling advertiser endpoints are cancelled. No user data is collected.
 */
(() => {
  "use strict";
  const bad = [
    "1win.com", "1win.bet", "1xbet.com", "1xbet.co", "stake.com",
    "888starz.com", "888starz.bet", "melbet.com", "mostbet.com",
    "parimatch.com", "linebet.com", "bizbet.com", "bizbet.bet", "vave.com"
  ];
  function matches(host) {
    const h = String(host || "").toLowerCase();
    return bad.some(x => h === x || h.endsWith("." + x));
  }
  const media = /\.(?:mp4|m3u8|mpd|m4s|webm|ts|vtt|srt)(?:\?|$)/i;
  browser.webRequest.onBeforeRequest.addListener(details => {
    if (details.type === "main_frame" || media.test(details.url)) return {};
    try {
      return matches(new URL(details.url).hostname) ? {cancel:true} : {};
    } catch (_) { return {}; }
  }, {urls:["<all_urls>"]}, ["blocking"]);
})();
