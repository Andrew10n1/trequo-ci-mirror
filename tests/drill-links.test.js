/* Drill Links tests — run with: node --test tests/ (added 2026-11-25, Instinct) */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const ROOT = path.join(__dirname, "..");

global.window = global;
global.document = { addEventListener() {}, querySelectorAll: () => [] };
global.localStorage = {
  _m: new Map(),
  getItem(k) { return this._m.has(k) ? this._m.get(k) : null; },
  setItem(k, v) { this._m.set(k, String(v)); },
  removeItem(k) { this._m.delete(k); },
};
global.requestAnimationFrame = () => 0;

const loadAll = (rels) => {
  const prelude = "const App = { navigate(){}, exportPDF(){} }; const Anim = { destroyAll(){} };\n";
  const code = rels.map(rel => fs.readFileSync(path.join(ROOT, rel), "utf8")).join("\n;\n");
  return new Function("window", "document", "localStorage", "navigator",
    prelude + code +
    "\n; return { DRILL_LINKS, DrillLinks, DRILLS, TRACKS, LESSONS, GM_PHASES, DRILL_AGE_BANDS, DRILL_AGE_LABEL, DRILL_STAGE_LABEL };")(
    global.window, global.document, global.localStorage, global.navigator);
};

const ctx = loadAll(["js/drill-links.js", "js/drills.js", "js/tracks.js", "js/model.js"]);

test("drill links: every library drill has an entry, and no orphans", () => {
  const drillIds = ctx.DRILLS.map(d => d.id).sort();
  const linkIds = Object.keys(ctx.DRILL_LINKS).sort();
  assert.deepEqual(linkIds, drillIds, "DRILL_LINKS keys must exactly cover the DRILLS ids");
});

test("drill links: every linked lesson id exists in the curriculum", () => {
  const valid = new Set(ctx.TRACKS.flatMap(t => t.lessons.map(l => l.id)));
  for (const [drillId, e] of Object.entries(ctx.DRILL_LINKS)) {
    assert.ok(e.lessons.length >= 1, `${drillId}: link at least one lesson`);
    for (const id of e.lessons) assert.ok(valid.has(id), `${drillId}: lesson ${id} does not exist in TRACKS`);
  }
});

test("drill links: phases, stages and age bands only use defined values", () => {
  const phaseIds = new Set(ctx.GM_PHASES.map(p => p.id));
  const stages = new Set(["technique", "skill", "game"]);
  const bands = new Set(ctx.DRILL_AGE_BANDS);
  for (const [drillId, e] of Object.entries(ctx.DRILL_LINKS)) {
    for (const p of e.phases) assert.ok(phaseIds.has(p), `${drillId}: unknown game-model phase ${p}`);
    assert.ok(e.stages.length >= 1, `${drillId}: needs at least one progression stage`);
    for (const s of e.stages) assert.ok(stages.has(s), `${drillId}: unknown stage ${s}`);
    assert.ok(bands.has(e.ageFrom), `${drillId}: unknown age band ${e.ageFrom}`);
    assert.ok(e.problems.length >= 1, `${drillId}: needs at least one problem tag`);
    assert.ok(typeof e.linkWhy === "string" && e.linkWhy.length > 10, `${drillId}: linkWhy must explain the connection`);
  }
});

test("drill links: problem tags come from observed wording", () => {
  const t1 = ctx.DrillLinks.problemTags("We lose the ball within 5 seconds of winning it");
  assert.ok(t1.includes("transition") || t1.includes("speed-of-play"), `expected transition/speed tag, got ${t1.join(",")}`);
  const t2 = ctx.DrillLinks.problemTags("we keep conceding from crosses into the box");
  assert.ok(t2.includes("crossing"), `expected crossing tag, got ${t2.join(",")}`);
  const t3 = ctx.DrillLinks.problemTags("our pressing triggers are not connected");
  assert.ok(t3.includes("pressing"), `expected pressing tag, got ${t3.join(",")}`);
  assert.deepEqual(ctx.DrillLinks.problemTags(""), []);
});

test("drill links: forProblems ranks by tag hits and forStage filters", () => {
  const ranked = ctx.DrillLinks.forProblems(["pressing", "winning-the-ball"]);
  assert.ok(ranked.length >= 2, "expected several pressing drills");
  assert.ok(ranked[0].hits >= ranked[ranked.length - 1].hits, "must be sorted by hits");
  assert.ok(ranked.some(r => r.id === "press" || r.id === "seeger-presszones"));
  for (const id of ctx.DrillLinks.forStage("game")) {
    assert.ok(ctx.DRILL_LINKS[id].stages.includes("game"), `${id} reported for game stage without listing it`);
  }
  assert.ok(ctx.DrillLinks.forPhase("defence").includes("press"));
  assert.ok(ctx.DrillLinks.forLesson("l1-2").length >= 1, "pressing lesson should link drills");
});

test("drill links: modal HTML lists lessons and stages without DOM", () => {
  const drill = ctx.DRILLS.find(d => d.id === "press");
  const html = ctx.DrillLinks.modalSectionHTML(drill, (id) => "L:" + id);
  assert.ok(html.includes("data-dl-lesson=\"l1-2\""), "modal should link the pressing lesson");
  assert.ok(html.includes("Game-like"), "modal should show stage fit");
  assert.equal(ctx.DrillLinks.modalSectionHTML({ id: "nope" }), "", "unknown drill renders nothing");
});

test("drill links: drills built only on removed U6/U8 lessons are gone", () => {
  const removed = ["l4-22", "l4-24", "l4-28", "l4-29", "l4-31", "l4-32", "f-38"];
  for (const id of ["wein-2v1-wide", "wein-five-attempts", "wein-free-goal", "wein-1v1-gate"]) {
    assert.equal(ctx.DRILL_LINKS[id], undefined, `${id} removed`);
    assert.equal(ctx.DRILLS.find(x => x.id === id), undefined, `${id} removed from the library`);
  }
  for (const d of ctx.DRILLS) for (const r of removed) assert.ok(!String(d.source || "").includes(r) && !String((ctx.DRILL_LINKS[d.id] || {}).linkWhy || "").includes(r), `${d.id} names removed ${r}`);
});

test("drill links: game-form drills from source claims are qualified and cite real claims", () => {
  const q = require(path.join(ROOT, "content/quality-review.json"));
  const has = (lid, cid) => (q.lessons[lid].claims || []).some(x => x.id === cid);
  assert.ok(has("l4-27", "l4-27-games-3-4"));
  assert.ok(has("l4-3", "l4-3-session-72") && has("l4-5", "l4-5-ten-pass"));
  const age = { "wein-2v2-four-goals": "u9", "ycc-counter-cones": "u11", "ycc-ten-pass": "u11" };
  for (const [id, a] of Object.entries(age)) {
    const e = ctx.DRILL_LINKS[id];
    assert.ok(e, id);
    assert.equal(e.ageFrom, a);
    assert.ok(e.stages.includes("game"));
    const d = ctx.DRILLS.find(x => x.id === id);
    assert.ok(d && d.source, `${id} has a source`);
    assert.ok(d.players <= 12, `${id} fits the default squad`);
  }
});

test("drills: every animation entity type is supported by the thumbnail renderer", () => {
  const ok = new Set(["player", "ball", "cone", "zone", "ring", "arc"]);
  for (const d of ctx.DRILLS) for (const e of d.anim.entities) assert.ok(ok.has(e.type), `${d.id}: entity type ${e.type}`);
});
