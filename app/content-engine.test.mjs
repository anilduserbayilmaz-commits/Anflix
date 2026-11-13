import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const script=readFileSync(new URL('./src/main/assets/anflix-content-engine.js',import.meta.url),'utf8');
function boot() {
  const window={};
  vm.runInNewContext(script,{window,URL,console},{timeout:1000});
  return window.ANFLIX_CONTENT_ENGINE;
}
test('licensed-series provider lists playable episodes, never web pages',async()=>{
  const engine=boot();
  assert.equal(engine.configured(),1);
  const shows=engine.catalog().filter(x=>x.type==='series');
  assert.equal(shows.length,1);
  assert.equal(shows[0].videos.length,3);
  const result=await engine.resolve('series','open:caminandes','open:caminandes:1');
  assert.equal(result.status,'ok');
  assert.equal(result.selection.id,'open:caminandes:1');
  assert.ok(result.streams[0].url.startsWith('https://archive.org/download/'));
  assert.equal(result.streams[0].verification,'rights-cleared-source');
});
test('licensed-series resolver refuses unknown episodes',async()=>{
  const engine=boot();
  const bad=await engine.resolve('series','open:caminandes','open:caminandes:99');
  assert.equal(bad.status,'not_found');
  assert.equal(bad.streams.length,0);
});
test('unapproved providers cannot be registered',()=>{
  const engine=boot();
  const before=engine.configured();
  const added=engine.register({
    id:'unapproved',approved:false,
    catalog:()=>[{id:'bad:show',type:'series'}],
    resolve:async()=>({streams:[{url:'https://example.org/video.mp4',rightsCleared:true}]})
  });
  assert.equal(added,false);
  assert.equal(engine.configured(),before);
  assert.equal(engine.owns('bad:show'),false);
});
test('provider filters non-HTTPS, userinfo and unlicensed stream values',async()=>{
  const engine=boot();
  assert.equal(engine.register({
    id:'test-media-source',approved:true,
    catalog:()=>[{id:'approved:movie',type:'movie',name:'Test Film'}],
    resolve:async()=>({streams:[
      {url:'http://example.com/f.mp4',rightsCleared:true},
      {url:'https://user:pass@example.com/f.mp4',rightsCleared:true},
      {url:'https://example.com/unlicensed.mp4',rightsCleared:false},
      {url:'https://example.com/licensed.mp4',rightsCleared:true},
      {url:'https://example.com/licensed.mp4',rightsCleared:true}
    ]})
  }),true);
  const result=await engine.resolve('movie','approved:movie');
  assert.equal(result.status,'ok');
  assert.deepEqual(Array.from(result.streams.map(x=>x.url)),['https://example.com/licensed.mp4']);
});
test('searching provider catalog does not require any external web navigation',()=>{
  const engine=boot();
  assert.deepEqual(Array.from(engine.search('Caminandes').map(x=>x.id)),['open:caminandes']);
  assert.equal(engine.search('this-movie-is-not-here').length,0);
});
