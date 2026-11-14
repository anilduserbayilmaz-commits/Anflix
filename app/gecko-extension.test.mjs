import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import { readFileSync } from 'node:fs';

const script = readFileSync(new URL('./src/main/assets/anflix-sports-extension/cosmetic.js', import.meta.url), 'utf8');
const manifest = JSON.parse(readFileSync(new URL('./src/main/assets/anflix-sports-extension/manifest.json', import.meta.url), 'utf8'));
const requestFilter = readFileSync(new URL('./src/main/assets/anflix-sports-extension/background.js', import.meta.url), 'utf8');

class Node {
  constructor(tag, text='', attrs={}) {
    this.tagName=tag.toUpperCase(); this.textContent=text; this.attrs=attrs;
    this.className=attrs.className||''; this.id=attrs.id||'';
    this.parentElement=null; this.children=[]; this.flags={};
    this.style={setProperty:(key,value)=>{this.flags[key]=value}};
  }
  add(child){this.children.push(child);child.parentElement=this;return child}
  matches(query){return query.split(',').some(part=>part.trim().toLowerCase().split(/[#.[ ]/)[0]===this.tagName.toLowerCase())}
  querySelector(selector){
    const media=/video,iframe,audio,canvas,object,embed,source/;
    if(media.test(selector))return this.children.find(n=>['VIDEO','IFRAME','AUDIO','CANVAS','OBJECT','EMBED','SOURCE'].includes(n.tagName))||null;
    if(selector==='img')return this.children.find(n=>n.tagName==='IMG')||null;
    if(selector==='a[href]')return this.children.find(n=>n.tagName==='A'&&n.attrs.href)||null;
    return null;
  }
  getAttribute(name){return this.attrs[name]||null}
  setAttribute(name,value){this.attrs[name]=value}
}
function sandbox(host='tur.sportplus.tv'){
  const body=new Node('body');
  const promo=body.add(new Node('section','Stake · Sports betting · Casino bonus',{className:'sponsor-banner'}));
  promo.add(new Node('img','',{alt:'Stake'}));
  const second=body.add(new Node('div','1win Poker, Sports betting',{className:'floating-overlay'}));
  second.add(new Node('img','',{alt:'1win'}));
  const vave=body.add(new Node('div','Cryptocurrency Sports Betting · No KYC · Cashback up to 1 BTC',{className:'promo-banner'}));
  vave.add(new Node('img','',{alt:'Vave cryptocurrency casino',src:'https://cdn.example/vave-logo.png'}));
  const live=body.add(new Node('div','Thailand U23 Singapore U23 2:1'));
  const player=body.add(new Node('div','68 min match video',{className:'video-player'}));
  player.add(new Node('video'));
  const document={
    body,
    readyState:'complete',
    addEventListener(){},
    querySelectorAll(selector){
      if(selector==='div,li')return [second,vave,live,player];
      return [promo,second,vave,live,player];
    }
  };
  class Observer{observe(){}}
  const window={};
  const context={window,globalThis:window,location:{hostname:host,href:'https://'+host+'/football/'},
    document,Element:Node,MutationObserver:Observer,URL,setTimeout(){},
    console:{debug(){}}
  };
  vm.runInNewContext(script,context);
  return {promo,second,vave,live,player};
}
test('SportPlus first-party Stake and 1win cards are hidden, video & match preserved',()=>{
  const {promo,second,vave,live,player}=sandbox();
  assert.equal(promo.flags.display,'none');
  assert.equal(second.flags.display,'none');
  assert.equal(vave.flags.display,'none');
  assert.equal(player.flags.display,undefined);
  assert.equal(live.flags.display,undefined);
});
test('Script never operates on unrelated origins',()=>{
  const {promo,second}=sandbox('unrelated.example');
  assert.equal(promo.flags.display,undefined);
  assert.equal(second.flags.display,undefined);
});
test('Dizi and film tabs run the same betting ad filter',()=>{
  for (const host of ['dizilla.la', 'filmmakinesi.to']) {
    const {promo,player}=sandbox(host);
    assert.equal(promo.flags.display,'none');
    assert.equal(player.flags.display,undefined);
  }
});
test('Gecko extension executes early in frames and blocks narrowly-scoped ad requests',()=>{
  assert.equal(manifest.content_scripts[0].run_at,'document_start');
  assert.equal(manifest.content_scripts[0].all_frames,true);
  assert.ok(manifest.permissions.includes('webRequestBlocking'));
  assert.match(requestFilter,/details\.type === "main_frame"/);
  assert.match(requestFilter,/bizbet\.bet/);
  assert.match(requestFilter,/stake\.com/);
  assert.match(requestFilter,/1xbet\.com/);
});

test('Gecko request blocker prevents off-site popunders and known ad hosts without blocking media',()=>{
  let beforeRequest;
  const webRequest={onBeforeRequest:{addListener:fn=>{beforeRequest=fn}}};
  vm.runInNewContext(requestFilter,{browser:{webRequest},URL});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'main_frame',url:'https://stake.com/lobby'}))),{cancel:true});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'main_frame',url:'https://unrelated-popunder.example/'}))),{cancel:true});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'main_frame',url:'https://tur.sportplus.tv/football/'}))),{});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'sub_frame',url:'https://video.example.org/embed/'}))),{});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'script',url:'https://ads.mgid.com/ad.js'}))),{cancel:true});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'xmlhttprequest',url:'https://cdn.example.org/match.m3u8'}))),{});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'main_frame',url:'https://filmmakinesi.to/'}))),{});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'image',url:'https://cdn.bizbet.bet/banner.jpg'}))),{cancel:true});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'xmlhttprequest',url:'https://ads.mgid.com/feed.m3u8?token=x'}))),{});
  assert.deepEqual(JSON.parse(JSON.stringify(beforeRequest({type:'media',url:'https://ads.mgid.com/play?id=x'}))),{});
  assert.equal(manifest.content_scripts[0].matches[0],'<all_urls>');
  assert.match(script,/document\.referrer/);
});
