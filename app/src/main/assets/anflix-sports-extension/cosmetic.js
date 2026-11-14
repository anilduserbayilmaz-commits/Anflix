/* ANFLIX GeckoView content script. Runs at document_start and handles SPAs. */
(() => {
  "use strict";
  const host = location.hostname.toLowerCase();
  if (!/^(?:.*\.)?(?:sportplus\.tv|liveball\.sx)$/.test(host)) return;
  if (globalThis.__ANFLIX_COSMETIC_STARTED__) return;
  globalThis.__ANFLIX_COSMETIC_STARTED__ = true;

  const brand = /(?:^|\W)(?:stake|1win|1xbet|1xBet|888starz|melbet|mostbet|parimatch|bizbet|pinup)(?:\W|$)/i;
  const promo = /betting|casino|gambling|poker|bonus|sportsbook|bahis|yüksek oran|sports betting|kazan|ücretsiz bahis/i;
  const badHost = /^(?:.+\.)?(?:stake\.com|1win\.com|1win\.bet|1xbet\.com|888starz\.com|bizbet\.[a-z]+)$/i;
  const removed = new WeakSet();
  let mutationQueued = false;
  let count = 0;

  function hrefAd(a) {
    const href = a.getAttribute("href") || a.getAttribute("data-href") || "";
    if (!href) return false;
    try { return badHost.test(new URL(href, location.href).hostname); }
    catch (_) { return false; }
  }
  function media(element) {
    return element.matches("video,iframe,audio,canvas,object,embed,source") ||
      !!element.querySelector("video,iframe,audio,canvas,object,embed,source,[id*=player i],[class*=player i]");
  }
  function hide(node) {
    if (!(node instanceof Element) || removed.has(node) || media(node)) return;
    removed.add(node);
    node.setAttribute("data-anflix-ad-hidden", String(++count));
    node.style.setProperty("display","none","important");
    // Abort sticky ad overlays even if they are reinjected via CSS.
    node.style.setProperty("visibility","hidden","important");
    console.debug("ANFLIX_AD_HIDDEN", count);
  }
  function closestAd(element) {
    let node = element;
    for (let i=0;i<3;i++) {
      const parent=node.parentElement;
      if (!parent || parent===document.body || media(parent)) break;
      const title=String(parent.className || "")+" "+String(parent.id || "");
      if (/advert|banner|sponsor|promo|floating|sticky|betting|gambling|popover/i.test(title)) {
        node=parent; break;
      }
      if (i===0 && parent.children.length<=2 && (parent.textContent||"").length<220)
        node=parent;
      else break;
    }
    return node;
  }

  function containsAdvert(node) {
    if (!(node instanceof Element) || media(node)) return false;
    let t=(node.textContent||"").trim();
    if (t.length>340) return false;
    let img=node.matches("img")?node:node.querySelector("img");
    let image = img ? [img.getAttribute("alt"),img.getAttribute("src"),img.getAttribute("title")].join(" ") : "";
    const link = node.matches("a[href]") ? node : node.querySelector("a[href]");
    return (brand.test(t) || brand.test(image) || (link && hrefAd(link))) &&
      (promo.test(t+" "+image) || !!img || (link && hrefAd(link)));
  }

  function scan() {
    if (!document.body) return;
    // Short social/advert-card fragments rather than whole pages or the video.
    const candidates = document.querySelectorAll(
      "a[href],img,[class*=banner i],[class*=advert i],[class*=sponsor i]," +
      "[class*=promo i],[class*=overlay i],[class*=floating i],[data-ad]," +
      "[id*=banner i],[id*=advert i],section,aside");
    for (let i=0;i<candidates.length && i<8000;i++) {
      const node=candidates[i];
      if (containsAdvert(node)) hide(closestAd(node));
    }
    // Small unlabeled advertisement cards such as screenshot 1win strips.
    const cards = document.querySelectorAll("div,li");
    for (let i=0;i<cards.length && i<6000;i++) {
      const node=cards[i], t=(node.textContent||"").trim();
      if (t.length>220 || !brand.test(t) || media(node)) continue;
      if (promo.test(t) || node.querySelector("img,a[href]")) hide(closestAd(node));
    }
  }
  function schedule() {
    if (mutationQueued) return;
    mutationQueued=true;
    setTimeout(() => { mutationQueued=false; scan(); }, 130);
  }
  const observer=new MutationObserver(records => {
    if (records.some(r=>r.type==="childList" || r.type==="characterData")) schedule();
  });
  observer.observe(document, {subtree:true, childList:true, characterData:true});
  document.addEventListener("DOMContentLoaded", scan, {once:true});
  if (document.readyState!=="loading") scan();
})();
