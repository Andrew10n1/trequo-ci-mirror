"use strict";
/* Lane B regression tests. Run via tests/run-tests.sh, which overlays
 * fixed/ onto a copy of src/ so relative requires resolve as in the repo.
 * LANE_B_TREE points at that overlay; without it, fixed/ is used directly
 * for the dependency-free modules. */
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const https = require("node:https");
const { EventEmitter } = require("node:events");

const TREE = path.join(__dirname, "..");
const loadConst = (rel, expr, sandbox = {}) => {
  const source = fs.readFileSync(path.join(TREE, rel), "utf8");
  const names = Object.keys(sandbox);
  return new Function(...names, `${source}\n; return (${expr});`)(...names.map((n) => sandbox[n]));
};

test("calibration: shrinkRate clamps k>n, xgTotalOnly rejects total>shots, digits guarded", () => {
  const C = loadConst("js/analysis-calibration.js", "AnalysisCalibration");
  const shrunk = C.shrinkRate(20, 10);
  assert.ok(shrunk.rawRate <= 1 && shrunk.shrunkRate <= 1, JSON.stringify(shrunk));
  assert.equal(C.xgTotalOnly(5, 3).valid, false);
  assert.ok(C.xgTotalOnly(2.9, 3).hi <= 3);
  assert.equal(C.pct(0.5, 999), "50." + "0".repeat(100) + "%");
  assert.equal(C.num(1.5, -3), "2");
  assert.equal(C.num(1.5, NaN), "1.50");
});

test("match-search: NaN policy inputs, flip clamps, null rows do not crash", () => {
  const M = require(path.join(TREE, "js/match-search.js"));
  assert.equal(M.retryDelayMs(NaN), 400);
  assert.equal(M.quotaLeft(NaN), 10000);
  assert.match(M.cacheLabel(NaN), /Not cached/);
  assert.equal(M.videoExpired(Date.now(), undefined), false);
  assert.deepEqual(M.flip(999, -5), [0, 80]);
  assert.deepEqual(M.toFixed(999, -5, false), [120, 0]);
  assert.deepEqual(M.parseApiFootball(JSON.stringify({ response: [null, 7] })), []);
  assert.deepEqual(M.parseFootballData(JSON.stringify({ matches: [null] })), []);
  assert.equal(M.footyGoalCount([null, { result: "goal" }]), 1);
  assert.equal(M.footyScoreMismatch({ homeGoals: null, awayGoals: null }, [{ result: "goal" }]), false);
});

test("growth: importDump allowlists keys; load sanitises ratings/log", () => {
  const store = new Map();
  const localStorage = {
    getItem: (k) => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
  };
  const { Growth } = loadConst("js/growth.js", "{ Growth }", { localStorage });
  const restored = Growth.importDump({
    app: "Trequo",
    data: {
      "pitchcraft.growth.v1": { ratings: {}, log: [] },
      "pitchcraft.sync.token": "attacker-token",
      "pitchcraft.tutor.install.v1": { token: "x" },
      "__proto__": { polluted: true },
    },
  }, localStorage);
  assert.deepEqual(restored, ["pitchcraft.growth.v1"]);
  assert.equal(store.has("pitchcraft.sync.token"), false);
  assert.equal({}.polluted, undefined);
  assert.throws(() => Growth.importDump({ app: "Trequo", data: [] }, localStorage));
  store.set("pitchcraft.growth.v1", JSON.stringify({
    ratings: { technical: "x", tactical: 99, physical: 2.6 },
    log: "not-an-array",
  }));
  Growth.load();
  assert.equal(Growth.ratings.technical, 3);
  assert.equal(Growth.ratings.tactical, 5);
  assert.equal(Growth.ratings.physical, 3);
  assert.deepEqual(Growth.log, []);
});

test("workflow: assessmentEvidence tolerates null entries and null coords", () => {
  const localStorage = { getItem: () => null, setItem: () => {} };
  const Workflow = loadConst("js/workflow.js", "Workflow", { localStorage });
  const evidence = Workflow.assessmentEvidence({
    problem: "p",
    stages: {
      match: { artifact: { events: [null, { type: "Shot", period: null, minute: "12" }] } },
      board: { artifact: { snapshot: { phases: [null, { name: "x", arrows: [null, { type: "pass", from: [null, 5], to: [1, 2] }] }] } } },
      session: { artifact: { items: [null, { name: "rondo", minutes: 10 }] } },
      gameModel: { artifact: {} },
    },
  }, "scenario", "response");
  assert.equal(evidence.match.events.length, 1);
  assert.equal(evidence.match.events[0].period, 1);
  assert.equal(evidence.match.events[0].minute, 0);
  assert.deepEqual(evidence.board.phases[0].actions[0].from, [null, 5]);
  assert.equal(evidence.session.blocks.length, 1);
});

test("rate-limit-store: memory map is bounded, invalid limits fail closed", async () => {
  const { memoryStore, upstashStore } = require(path.join(TREE, "api/rate-limit-store.js"));
  const store = memoryStore();
  for (let i = 0; i < 6000; i++) store.checkSync("k" + i, 20, 60000, 1000);
  // Oldest keys were evicted: k0 starts a fresh window (count 1, not 2).
  assert.equal(store.checkSync("k0", 20, 60000, 1000).remaining, 19);
  assert.equal(store.checkSync("x", NaN, 60000).limited, true);
  assert.equal(store.checkSync("x", 20, 0).limited, true);
  const bad = upstashStore("https://example.invalid", "t", async () => ({
    ok: true, json: async () => [{ error: "WRONGTYPE" }, { result: -1 }],
  }));
  const fallback = await bad.check("k", 20, 60000, 1000);
  assert.equal(fallback.limited, false); // in-memory fallback, not a crash
});

test("match-search-proxy: spoofed x-forwarded-for ignored, maxResults integer, empty q rejected", async () => {
  const proxy = require(path.join(TREE, "api/match-search-proxy.js"));
  delete process.env.TRUST_PROXY_XFF;
  assert.equal(proxy.clientIp({ headers: { "x-forwarded-for": "1.2.3.4" }, socket: { remoteAddress: "9.9.9.9" } }), "9.9.9.9");
  assert.equal(proxy.clientIp({ headers: { "x-real-ip": "5.5.5.5", "x-forwarded-for": "1.2.3.4" }, socket: {} }), "5.5.5.5");
  process.env.YOUTUBE_KEY = "stub";
  const paths = [];
  const original = https.request;
  https.request = (options, cb) => {
    paths.push(options.path);
    const req = new EventEmitter();
    req.setTimeout = () => {};
    req.destroy = () => {};
    req.end = () => {
      const res = new EventEmitter();
      res.statusCode = 200;
      cb(res);
      process.nextTick(() => { res.emit("data", Buffer.from("{}")); res.emit("end"); });
    };
    return req;
  };
  try {
    proxy.resetForTests();
    const out = await proxy.runOp("youtube-search", { q: "derby", maxResults: 10.9 });
    assert.equal(out.status, 200);
    assert.match(paths[0], /maxResults=10(&|$)/);
    assert.equal((await proxy.runOp("youtube-search", { q: "  " })).status, 400);
    assert.equal((await proxy.runOp("youtube-playlist", { playlistId: "" })).status, 400);
  } finally {
    https.request = original;
    delete process.env.YOUTUBE_KEY;
  }
});

function fakeExchange() {
  const req = new EventEmitter();
  req.method = "POST";
  req.headers = {};
  req.socket = { remoteAddress: "198.51.100.9" };
  const res = new EventEmitter();
  res.status = null; res.body = ""; res.headers = null;
  res.writeHead = (status, headers) => { res.status = status; res.headers = headers; };
  res.write = (chunk) => { res.body += chunk; };
  res.end = (chunk) => { if (chunk) res.body += chunk; res.emit("finish"); };
  return { req, res };
}

function stubUpstream(handler) {
  const original = https.request;
  const calls = [];
  https.request = (options, cb) => {
    calls.push(options);
    const req = new EventEmitter();
    req.setTimeout = () => {};
    req.destroy = (err) => req.emit("error", err || new Error("destroyed"));
    req.end = (payload) => {
      const chunks = handler(calls.length - 1, payload);
      const res = new EventEmitter();
      res.statusCode = 200;
      cb(res);
      process.nextTick(() => {
        for (const c of chunks) res.emit("data", Buffer.isBuffer(c) ? c : Buffer.from(c));
        res.emit("end");
      });
    };
    return req;
  };
  return { calls, restore: () => { https.request = original; } };
}

const sseText = (text, finish) => "data: " + JSON.stringify({
  candidates: [{ finishReason: finish || "STOP", content: { parts: [{ text }] } }],
}) + "\n\n";

test("tutor stream: MAX_TOKENS on model 1 does not skip model 2; final unterminated line kept", async () => {
  process.env.GEMINI_KEY = "stub";
  delete process.env.TUTOR_TOKEN; delete process.env.TUTOR_TOKEN_SECRET; delete process.env.VERCEL;
  const tutor = require(path.join(TREE, "api/tutor.js"));
  tutor.resetRateLimitForTests(); tutor.resetGlobalLimitForTests();
  const second = sseText("Second model answer.").replace(/\n\n$/, ""); // no trailing newline
  const stub = stubUpstream((i) => i === 0
    ? [sseText("", "MAX_TOKENS")]
    : [second.slice(0, 10), second.slice(10)]); // partial first chunk, no delta yet
  try {
    const { req, res } = fakeExchange();
    const done = new Promise((r) => res.on("finish", r));
    tutor(req, res);
    req.emit("data", Buffer.from(JSON.stringify({
      mode: "tutor", stream: true, messages: [{ role: "user", content: "Press?" }],
    })));
    req.emit("end");
    await done;
    assert.equal(stub.calls.length, 2);
    assert.match(res.body, /Second model answer\./);
    assert.match(res.body, /"done":true/);
  } finally { stub.restore(); }
});

test("tutor: UTF-8 split across body chunks survives; bad mode/content rejected", async () => {
  process.env.GEMINI_KEY = "stub";
  const tutor = require(path.join(TREE, "api/tutor.js"));
  tutor.resetRateLimitForTests(); tutor.resetGlobalLimitForTests();
  let payload = "";
  const stub = stubUpstream((i, p) => {
    payload = p;
    return [JSON.stringify({ candidates: [{ content: { parts: [{ text: "ok" }] } }] })];
  });
  try {
    const body = Buffer.from(JSON.stringify({
      mode: "tutor", messages: [{ role: "user", content: "Gegenpressing üben" }],
    }), "utf8");
    const split = body.indexOf(0xc3) + 1; // inside the ü sequence
    const { req, res } = fakeExchange();
    const done = new Promise((r) => res.on("finish", r));
    tutor(req, res);
    req.emit("data", body.subarray(0, split));
    req.emit("data", body.subarray(split));
    req.emit("end");
    await done;
    assert.equal(res.status, 200);
    assert.match(payload, /Gegenpressing üben/);
    assert.doesNotMatch(payload, /�/);
    for (const bad of [
      { mode: 7, messages: [{ role: "user", content: "x" }] },
      { mode: "tutor", messages: [{ role: "user", content: "  " }] },
      { mode: "tutor", messages: [{ role: "system", content: "ctx" }] },
      { mode: "tutor", messages: [{ role: "user", content: { x: 1 } }] },
    ]) {
      const ex = fakeExchange();
      tutor(ex.req, ex.res);
      ex.req.emit("data", Buffer.from(JSON.stringify(bad)));
      ex.req.emit("end");
      assert.equal(ex.res.status, 400, JSON.stringify(bad));
    }
  } finally { stub.restore(); delete process.env.GEMINI_KEY; }
});

test("statsbomb-import: ids validated, null rows tolerated", () => {
  const imp = require(path.join(TREE, "tools/statsbomb-import.js"));
  assert.equal(imp.validId("8658"), true);
  assert.equal(imp.validId("../../etc/passwd"), false);
  assert.equal(imp.validId("1/2"), false);
  assert.equal(imp.validId(""), false);
  assert.equal(imp.matchMeta([null, { match_id: 3 }], "3").match_id, 3);
  assert.throws(() => imp.trimSample({ not: "array" }, null), /array/);
});

test("exporter/checker: sidecar merges use own-property guards", () => {
  for (const rel of ["tools/export-curriculum.js", "tools/check-content-quality.js"]) {
    const source = fs.readFileSync(path.join(TREE, rel), "utf8");
    assert.match(source, /const own =/, rel);
    assert.match(source, /safeFields/, rel);
    assert.doesNotMatch(source, /if \(!lessons\[lessonId\]\)/, rel);
    assert.doesNotMatch(source, /if \(!base\.lessons\[lessonId\]\)/, rel);
  }
  // The pollution the guard prevents, for the record:
  const lessons = { "l1-1": { title: "x" } };
  assert.equal(Object.prototype.hasOwnProperty.call(lessons, "__proto__"), false);
  assert.ok(lessons["__proto__"]); // truthy through the prototype chain
});
