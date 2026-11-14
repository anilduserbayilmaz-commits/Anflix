/* ANFLIX GeckoView sports content script: narrow gambling-ad cleanup.
 * It never removes the video player or legitimate sports information.
 * Native diagnostics report COUNTS ONLY; all analysis stays on the device.
 */
(() => {
  "use strict";
  const origin = location.hostname.toLowerCase();
  if (!/^(?:.*\.)?(?:sportplus\.tv|liveball\.sx)$/.test(origin)) return;
  if (globalThis.__ANFLIX_SPORTS_FILTER__) return;
  globalThis.__ANFLIX_SPORTS_FILTER__ = true;
  const brand = /(?:^|\W)(?:1xbet|1win|stake|888starz|melbet|mostbet|parimatch|bizbet|vave|pinup)(?:\W|$)/i;
  const promo = /betting|casino|gambling|poker|bonus|sportsbook|bahis|yüksek oran|sports betting|kazan|ücretsiz bahis|bet slip/i;
  const adDomain = /^(?:.+\.)?(?:stake\.com|1win\.com|1win\.bet|1xbet\.com|888starz\.com|bizbet\.[a-z]+|vave\.[a-z]+)$/i;
  const seen = new WeakSet();
  let hidden = 0, queued = false, lastReport = "", scanned = 0;

  function adHref(url) {
    if (!url) return false;
    try { return adDomain.test(new URL(url, location.href).hostname); }
    catch (_) { return false; }
  }
  function isPlayer(n) {
    if (!(n instanceof Element)) return false;
    if (n.matches("video,audio,canvas,object,embed,source")) return true;
    // Do NOT block the actual video or an unknown streaming iframe.
    const media = n.querySelector("video,audio,canvas,object,embed,source,[id*=player i],[class*=player i]");
    if (media) return true;
    const frame = n.querySelector("iframe[src]");
    return !!(frame && !adHref(frame.getAttribute("src")));
  }
  function imageClues(n) {
    if (!(n instanceof Element)) return "";
    const img=n.matches("img") ? n : n.querySelector("img");
    let values=img ? [img.getAttribute("src"),img.getAttribute("alt"),img.getAttribute("title")].join(" ") : "";
    values += " " + (n.getAttribute("style") || "");
    if (typeof getComputedStyle === "function" && scanned++ < 2500) {
      try {
        values += " " + String(getComputedStyle(n).backgroundImage || "");
      } catch (_) {}
    }
    return values;
  }
  function isAd(n) {
    if (!(n instanceof Element) || isPlayer(n) || seen.has(n)) return false;
    const t = String(n.textContent || "").trim();
    if (t.length > 550) return false;
    const img = imageClues(n);
    const link = n.matches("a[href]") ? n : n.querySelector("a[href]");
    const target = link && (link.getAttribute("href") || link.getAttribute("data-href"));
    const classified = /advert|banner|sponsor|promo|floating|sticky|betting|casino|popup|overlay/i
      .test(String(n.className || "") + " " + String(n.id || ""));
    if (adHref(target)) return true;
    return (brand.test(t) || brand.test(img)) &&
      (classified || promo.test(t) || /logo|icon|banner|promotion/i.test(img) ||
       !!n.querySelector("img") || n.matches("img"));
  }
  function chooseContainer(n) {
    let target=n;
    for (let i=0;i<3;i++) {
      const parent=target.parentElement;
      if (!parent || parent===document.body || isPlayer(parent)) break;
      const css = String(parent.className||"")+" "+String(parent.id||"");
      const t = String(parent.textContent||"");
      if (/banner|advert|sponsor|promo|floating|sticky|overlay|betting/i.test(css)
          && t.length < 550) { target=parent; break; }
      if (i===0 && parent.children.length <= 2 && t.length < 260) target=parent;
      else break;
    }
    return target;
  }
  function hide(n) {
    if (!(n instanceof Element) || isPlayer(n) || seen.has(n)) return;
    seen.add(n);
    hidden++;
    n.setAttribute("data-anflix-hidden","true");
    n.style.setProperty("display","none","important");
    n.style.setProperty("visibility","hidden","important");
  }
  function report(candidates,images,frames) {
    if(typeof browser==="undefined" || !browser.runtime ||
       typeof browser.runtime.sendNativeMessage!=="function") return;
    const status=[hidden,candidates,images,frames].join(",");
    if (status===lastReport) return;
    lastReport=status;
    try {
      const sent=browser.runtime.sendNativeMessage("anflix",
        {type:"ADSCAN",hidden:hidden,suspect:candidates,images:images,frames:frames});
      if(sent && typeof sent.catch==="function") sent.catch(()=>{});
    } catch (_) {}
  }
  function scan() {
    if (!document.body) return;
    scanned=0;
    let candidates=0, images=0;
    const selector="a[href],img,[class*=banner i],[class*=advert i],[class*=sponsor i]," +
       "[class*=promo i],[class*=overlay i],[class*=floating i],[class*=sticky i]," +
       "[data-ad],[id*=banner i],[id*=advert i],section,aside,div,li";
    const nodes=document.querySelectorAll(selector);
    for(let i=0;i<nodes.length && i<11000;i++){
      const n=nodes[i];
      if (!(n instanceof Element) || seen.has(n) || isPlayer(n)) continue;
      if (n.matches("img")) images++;
      if (isAd(n)) { candidates++; hide(chooseContainer(n)); }
    }
    report(candidates, images, document.querySelectorAll("iframe").length);
  }
  function schedule() {
    if(queued) return;
    queued=true;
    setTimeout(() => { queued=false; scan(); }, 260);
  }
  const observer=new MutationObserver(records=>{
    if(records.some(r=>r.type==="childList" || r.type==="characterData")) schedule();
  });
  observer.observe(document,{subtree:true,childList:true,characterData:true});
  document.addEventListener("DOMContentLoaded",scan,{once:true});
  if(document.readyState!=="loading")scan();
})();
