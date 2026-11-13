import test from "node:test";
import assert from "node:assert/strict";
import {
  createSourceEngine, exactWorkMatch, permittedOpenLicense,
  probeMedia
} from "./source-engine.mjs";
import { internetArchiveProvider } from "./providers/internet-archive.mjs";

const work = { name: "Example Film", year: 2026, id: "tt1234567" };
const candidate = {
  title: "Example Film", year: 2026,
  url: "https://media.example.org/film.mp4",
  licenseUrl: "https://creativecommons.org/licenses/by/4.0/"
};
const okHeaders = { get: name => name.toLowerCase() === "content-type" ? "video/mp4" : null };
const mediaFetch = async url => ({
  ok: true, status: 206, url, headers: okHeaders,
  body: { cancel: async () => {} }
});
test("exact work matches title and year, not same title from different year", () => {
  assert.equal(exactWorkMatch(work, candidate), true);
  assert.equal(exactWorkMatch(work, { ...candidate, year: 2008 }), false);
  assert.equal(exactWorkMatch(work, { ...candidate, title: "Random SSD Ad" }), false);
  assert.equal(exactWorkMatch(work, { ...candidate, imdbId: "tt9999999" }), false);
});
test("license validation rejects arbitrary pages and unknown sites", () => {
  assert.equal(permittedOpenLicense(candidate.licenseUrl), true);
  assert.equal(permittedOpenLicense("https://evil.test/creativecommons.org/licenses/by/4.0"), false);
  assert.equal(permittedOpenLicense("https://example.com/all-rights-reserved"), false);
});
test("HTTP media probe never says full playback verified", async () => {
  const result = await probeMedia(candidate.url, { fetchImpl: mediaFetch });
  assert.equal(result.status, "http_reachable");
  assert.equal(result.httpStatus, 206);
});
test("HTTP 200 webpage is not a playable video", async () => {
  const result = await probeMedia(candidate.url, {
    fetchImpl: async url => ({ ok: true, status: 200, url,
      headers: { get: () => "text/html; charset=utf-8" } })
  });
  assert.equal(result.status, "not_media");
});
test("HTTP 403 is rejected, even for matching film", async () => {
  const result = await probeMedia(candidate.url, {
    fetchImpl: async url => ({ ok: false, status: 403, url,
      headers: { get: () => "video/mp4" } })
  });
  assert.equal(result.status, "http_error");
});
test("untrusted provider rightsMode cannot claim a stream", async () => {
  const engine = createSourceEngine([{ id: "unknown", rightsMode: "unverified", find: async () => [candidate] }], { fetchImpl: mediaFetch });
  const result = await engine.check(work);
  assert.equal(result.status, "unavailable");
});
test("matching licensed source remains found_unverified until device test", async () => {
  const engine = createSourceEngine([{ id: "test", rightsMode: "open-license", find: async () => [candidate] }], { fetchImpl: mediaFetch });
  const result = await engine.check(work);
  assert.equal(result.status, "found_unverified");
  assert.equal(result.candidates[0].devicePlayed, false);
});
test("no provider does not generate fake play links", async () => {
  const result = await createSourceEngine([]).check(work);
  assert.deepEqual(result, { status: "unavailable", candidates: [] });
});
test("archive provider looks for exact title and year", async () => {
  const p = internetArchiveProvider({ fetchImpl: async url => {
    if (url.includes("advancedsearch.php")) return { ok: true, json: async () => ({
      response: { docs: [{ identifier: "old-film", title: "Example Film", year: 2008,
        licenseurl: candidate.licenseUrl }] } }) };
    throw Error("No metadata fetch should happen");
  } });
  assert.deepEqual(await p.find(work), []);
});
