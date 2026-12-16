import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import {readFileSync} from 'node:fs';
const asset=name=>readFileSync(new URL('./src/main/assets/'+name,import.meta.url),'utf8');
function run(storage=new Map()){
 const nodes={},events=[],calls=[];
 const node=id=>nodes[id]??={classList:{add(){},remove(){},toggle(){},contains(){return false}},querySelectorAll(){return []},style:{},dataset:{},focus(){},addEventListener(){}};
 const ctx={console,setTimeout,clearTimeout,URL,AbortController,fetch:async()=>{throw Error('offline')},
  localStorage:{getItem:k=>storage.get(k)??null,setItem:(k,v)=>storage.set(k,v)},confirm:()=>true,
  ANFLIX_NATIVE:{voiceSearch(){calls.push('voice')},openFilmMakinesi(){calls.push('film')},openSport(){},openDizilla(){calls.push('dizilla')}},
  addEventListener(){},scrollTo(){},document:{getElementById:node,querySelectorAll:()=>[],addEventListener:(k,f)=>events.push(f)}};
 ctx.window=ctx;vm.createContext(ctx);
 const execute=code=>vm.runInContext(code,ctx);
 for(const name of ['provider-registry.js','anflix-content-engine.js','stremio-sources.js'])execute(asset(name));
 execute(asset('index.html').match(/<script>([\s\S]*?)<\/script>/)[1].replace('window.anflixDebug=', 'window.testRun=expression=>eval(expression);window.anflixDebug='));
 return {execute:ctx.testRun,nodes,calls};
}
test('Home, browser shortcuts, voice search and back',()=>{
 const {execute,nodes,calls}=run();
 assert.match(nodes.main.innerHTML,/FilmMakinesi/);
 nodes.openFilm.onclick();nodes.openDizilla.onclick();
 execute("go('search')");nodes.mic.onclick();execute("anflixVoice('Kış Uykusu')");
 assert.deepEqual(calls,['film','dizilla','voice']);
 assert.equal(execute('state.search'),'Kış Uykusu');
 assert.equal(execute('anflixBack()'),true);
 assert.equal(execute('anflixBack()'),false);
});
test('Personal shelf survives restart, recommends by genre and clears history separately',()=>{
 const store=new Map();
 const a=run(store);
 a.execute("addItems([{id:'tt1',type:'movie',name:'A <x>',genres:['Crime']}]);toggleFav(state.items.get('tt1'));record('tt1',95)");
 const b=run(store);
 b.execute("go('saved')");
 assert.match(b.nodes.main.innerHTML,/A &lt;x&gt;/);
 assert.match(b.nodes.main.innerHTML,/1:35/);
 assert.equal(b.execute("picks([{id:'tt2',genres:['Crime']},{id:'tt3',genres:['Drama']}])[0].id"),'tt2');
 b.execute("anflixNativeProgress('tt1',110,true)");
 assert.equal(b.execute('tracked(true).length'),0);
 b.nodes.wipeHistory.onclick();
 assert.equal(b.execute("timeline.length===0 && state.favs.includes('tt1')"),true);
});
test('Episode records map to the correct parent and finished episodes leave resume',()=>{
 const {execute}=run();
 execute("record('open:caminandes:2',37)");
 assert.equal(execute('tracked(true)[0].id'),'open:caminandes');
 execute("record('open:caminandes:2',70,true)");
 assert.equal(execute('tracked(true).length'),0);
 assert.equal(execute('tracked(false).length'),1);
});
