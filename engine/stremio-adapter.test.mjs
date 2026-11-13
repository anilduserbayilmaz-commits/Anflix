import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import vm from "node:vm";

const code=fs.readFileSync(new URL("../app/src/main/assets/stremio-sources.js",import.meta.url),"utf8");
function harness(registry=[],fetchImpl=async()=>{throw Error("no network configured")}) {
  const window={ANFLIX_PROVIDER_REGISTRY:registry};
  const env={window,URL,AbortController,setTimeout,clearTimeout,fetch:fetchImpl};
  vm.runInNewContext(code,env);
  return window.ANFLIX_SOURCE_ENGINE;
}
const manifest="https://licensed.example/stremio/manifest.json";
const makeFetch=(streams=[], opts={})=> async (url) => {
  if(url===manifest)return {ok:true,json:async()=>({
    id:"test.licensed",name:"Licensed",resources:[{name:"stream",types:["movie"],idPrefixes:["tt"]}],types:["movie"]
  })};
  if(url==="https://licensed.example/stremio/stream/movie/tt1234567.json")
    return {ok:true,json:async()=>({streams})};
  if(opts.badHttp)return {ok:false,status:403};
  throw Error("Unexpected URL "+url);
};
const valid={url:"https://licensed.example/media/movie.m3u8",name:"Full Film"};
test("no developer-verified providers does not imply a playable movie",async()=>{
  const result=await harness().resolve("movie","tt1234567");
  assert.equal(result.status,"not_configured");
  assert.equal(result.streams.length,0);
});
test("manifest + movie stream endpoint works and returns unverified, not playable",async()=>{
  const src=harness([{id:"licensed",manifestUrl:manifest}],makeFetch([valid]));
  const result=await src.resolve("movie","tt1234567");
  assert.equal(result.status,"found_unverified");
  assert.equal(result.streams.length,1);
  assert.equal(result.streams[0].verification,"unverified");
  assert.equal(result.streams[0].url,valid.url);
});
test("malformed and disallowed media references are discarded",async()=>{
  const src=harness([{id:"licensed",manifestUrl:manifest}],makeFetch([
    valid,{url:"http://insecure.example/movie.mp4"},{infoHash:"1234"},
    {url:"javascript:alert(1)"},{externalUrl:"https://other.example"},
    {url:"https://licensed.example/media/movie.m3u8"},{ytId:"something"}
  ]));
  const result=await src.resolve("movie","tt1234567");
  assert.equal(result.streams.length,1);
});
test("manifest requiring movie id rejects other types",async()=>{
  const src=harness([{id:"licensed",manifestUrl:manifest}],makeFetch([valid]));
  const result=await src.resolve("series","tt1234567:1:1");
  assert.equal(result.status,"not_found");
  assert.equal(result.streams.length,0);
});
test("invalid add-on manifest URL is not contacted",async()=>{
  const src=harness([{id:"unsafe",manifestUrl:"http://insecure.example/manifest.json"}],makeFetch([valid]));
  assert.equal((await src.resolve("movie","tt1234567")).status,"not_configured");
});
test("HTTP 403 and provider failures never become a playable stream",async()=>{
  const src=harness([{id:"broken",manifestUrl:manifest}],async()=>({ok:false,status:403}));
  const res=await src.resolve("movie","tt1234567");
  assert.equal(res.status,"provider_error");
  assert.equal(res.streams.length,0);
});
test("unexpected ids are rejected without calling providers",async()=>{
  const src=harness([{id:"licensed",manifestUrl:manifest}],makeFetch([valid]));
  assert.equal((await src.resolve("movie","../../config")).status,"invalid_request");
});
