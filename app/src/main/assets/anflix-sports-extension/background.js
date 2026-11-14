/* ANFLIX request filter for all four website tabs. */
(() => {
  "use strict";
  const blocked = [
    "bizbet.com", "bizbet.bet", "vave.com", "stake.bet", "1win.com", "1win.bet", "1xbet.com", "1xbet.co", "stake.com",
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
  const siteHosts = ["dizilla.la", "filmmakinesi.to", "liveball.sx", "sportplus.tv"];
  browser.webRequest.onBeforeRequest.addListener(details => {
    try {
      const host = new URL(details.url).hostname;
      if (details.type === "main_frame") {
        return siteHosts.some(site => host === site || host.endsWith("." + site))
          ? {} : {cancel:true};
      }
      return matches(host) ? {cancel:true} : {};
    } catch (_) { return {}; }
  }, {urls:["<all_urls>"]}, ["blocking"]);
})();