/* ANFLIX cosmetic filter: site-local SportPlus/LiveBall gambling banner cleanup.
   This script does not touch players, iframes, video, audio, or media requests. */
(function () {
  "use strict";
  var host = (location.hostname || "").toLowerCase();
  if (!(/(^|\.)sportplus\.tv$/.test(host) || /(^|\.)liveball\.sx$/.test(host))) return;
  if (window.__anflixCosmetic && typeof window.__anflixCosmetic.scan === "function") {
    window.__anflixCosmetic.scan();
    return;
  }
  var brand = /\b(?:1xbet|1win|stake|888starz|melbet|linebet|mostbet|parimatch|pinup)\b/i;
  var language = /casino|sports betting|crypto.betting|poker|bonus \+|bahis|yüksek oranlar/i;
  var gamblingHosts = /(^|\.)(?:1xbet|1win|stake|888starz|melbet|linebet|mostbet|parimatch)(?:\.[a-z0-9-]+)+$/i;
  var tracked = [];
  var scheduled = false;
  var observer = null;

  function isGamblingLink(node) {
    if (!node || !node.getAttribute) return false;
    var url = node.getAttribute("href") || node.getAttribute("data-href") || "";
    try { return gamblingHosts.test(new URL(url, location.href).hostname); }
    catch (_) { return false; }
  }
  function isMedia(node) {
    return !!(node && node.querySelector && node.querySelector("video, audio, iframe, canvas, source, [class*='player'], [id*='player']"));
  }
  function hide(node) {
    if (!node || node.nodeType !== 1 || node.dataset.anflixAdHidden === "yes") return;
    if (isMedia(node)) return;
    tracked.push([node, node.style.getPropertyValue("display"), node.style.getPropertyPriority("display")]);
    node.dataset.anflixAdHidden = "yes";
    node.style.setProperty("display", "none", "important");
  }
  function pickWrapper(anchor) {
    var node = anchor;
    for (var depth = 0; depth < 3; depth++) {
      var parent = node.parentElement;
      if (!parent || parent === document.body || parent === document.documentElement || isMedia(parent)) break;
      var c = parent.className && typeof parent.className === "string" ? parent.className : "";
      var t = (parent.textContent || "").trim();
      var classified = /(?:ad(?:vert)?|banner|sponsor|promo|betting|casino|floating|overlay)/i.test(c);
      if (classified && t.length < 500) { node = parent; break; }
      if (depth === 0 && parent.children.length <= 2 && t.length < 250) { node = parent; }
      else break;
    }
    return node;
  }
  function scan() {
    if (!document.body) return;
    document.querySelectorAll("a[href], [data-href]").forEach(function (link) {
      if (isGamblingLink(link)) hide(pickWrapper(link));
    });
    // First-party SportPlus banners can be text/image cards with no ad-network URL.
    var cards = document.querySelectorAll(
      "[class*='advert'], [class*='banner'], [class*='sponsor'], [class*='promo'], [class*='betting'], [data-ad], aside");
    for (var i = 0; i < cards.length; i++) {
      var card = cards[i], text = (card.textContent || "").trim();
      if (text.length > 500 || isMedia(card)) continue;
      if (brand.test(text) || language.test(text)) { hide(card); continue; }
      var img = card.querySelector && card.querySelector("img[alt]");
      if (img && brand.test(img.getAttribute("alt") || "")) hide(card);
    }
    // Unclassified small brand cards (e.g. Stake/1win overlays in the screenshots).
    var nodes = document.querySelectorAll("a, div, section");
    for (var j = 0; j < nodes.length && j < 3500; j++) {
      var item = nodes[j];
      if (item.dataset.anflixAdHidden === "yes" || isMedia(item)) continue;
      var label = (item.textContent || "").trim();
      if (!label || label.length > 210 || !brand.test(label)) continue;
      if (!(language.test(label) || item.querySelector("img") || isGamblingLink(item))) continue;
      if (item.matches("a") || item.children.length <= 5) hide(item);
    }
  }
  function schedule() {
    if (scheduled) return;
    scheduled = true;
    setTimeout(function () { scheduled = false; scan(); }, 180);
  }
  observer = new MutationObserver(function (records) {
    for (var i = 0; i < records.length; i++) {
      if (records[i].type === "childList" && (records[i].addedNodes.length || records[i].removedNodes.length)) {
        schedule(); return;
      }
    }
  });
  window.__anflixCosmetic = {
    scan: scan,
    stop: function () {
      if (observer) { observer.disconnect(); observer = null; }
      tracked.forEach(function (entry) {
        if (!entry[0] || !entry[0].style) return;
        if (entry[1]) entry[0].style.setProperty("display", entry[1], entry[2]);
        else entry[0].style.removeProperty("display");
        delete entry[0].dataset.anflixAdHidden;
      });
      tracked = [];
      window.__anflixCosmetic = null;
    }
  };
  observer.observe(document.documentElement, { childList: true, subtree: true });
  scan();
})();