/* Session Designer tests — run with: node --test tests/ (added 2026-11-25, Instinct) */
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
    "\n; return { SessionDesign, SD_APPROACHES, SD_AGE_BANDS, SD_KEY, DRILLS, DrillLinks };")(
    global.window, global.document, global.localStorage, global.navigator);
};

const ctx = loadAll(["js/drill-links.js", "js/drills.js", "js/session-design.js"]);
const { SessionDesign, DRILLS } = ctx;

const PROBLEM = "We lose the ball within 5 seconds of winning it — nobody offers a forward option";

test("session design: game-first plan has diagnose-correct-replay shape", () => {
  const plan = SessionDesign.propose({ problem: PROBLEM, approach: "game-first", band: "u15", minutes: 75, squad: 12 });
  assert.deepEqual(plan.steps.map(s => s.step), ["activation", "game", "correct", "replay"]);
  assert.equal(plan.approach, "game-first");
  const game = plan.steps.find(s => s.step === "game");
  assert.ok(game.drillId, "game step must pick a real drill");
  assert.ok(DRILLS.some(d => d.id === game.drillId), `${game.drillId} must exist in DRILLS`);
  assert.ok(game.points.length > 0, "drill coaching points are carried into the step");
  assert.ok(game.lessonIds.length > 0, "drill lessons are carried into the step");
  const replay = plan.steps.find(s => s.step === "replay");
  assert.ok(replay.name.includes(game.name), "replay must reuse the game form");
});

test("session design: ladder plan has technique-skill-game shape", () => {
  const plan = SessionDesign.propose({ problem: "our first touch under pressure breaks down build-up", approach: "ladder", band: "adult", minutes: 90, squad: 16 });
  assert.deepEqual(plan.steps.map(s => s.step), ["activation", "technique", "skill", "game"]);
  const technique = plan.steps.find(s => s.step === "technique");
  if (technique.drillId) {
    assert.ok(ctx.DrillLinks.entry(technique.drillId).stages.includes("technique"), "technique step must use a technique-stage drill");
  }
});

test("session design: plans respect the time target and label heuristic checks", () => {
  for (const minutes of [60, 75, 90, 105]) {
    const plan = SessionDesign.propose({ problem: PROBLEM, approach: "game-first", band: "u15", minutes, squad: 14 });
    const total = plan.steps.reduce((s, x) => s + x.minutes, 0);
    assert.ok(Math.abs(total - minutes) <= 12, `target ${minutes}: total ${total} should be close`);
    assert.ok(plan.checks.some(c => c.level === "ok" && c.sourced), "a sourced spielnah check should pass");
    assert.ok(plan.checks.some(c => !c.sourced), "heuristic checks must be labelled as such");
  }
  const long = SessionDesign.propose({ problem: PROBLEM, approach: "game-first", band: "u15", minutes: 105, squad: 14 });
  assert.ok(long.steps.some(s => s.step === "freeplay"), "leftover budget becomes free play, not stretched blocks");
});

test("session design: no drill is repeated within a plan", () => {
  const plan = SessionDesign.propose({ problem: PROBLEM, approach: "ladder", band: "adult", minutes: 90, squad: 20 });
  const ids = plan.steps.map(s => s.drillId).filter(Boolean);
  assert.equal(new Set(ids).size, ids.length, `duplicate drill in plan: ${ids.join(",")}`);
});

test("session design: age and squad filters constrain drill picks", () => {
  const wide = SessionDesign.rankDrills(PROBLEM, { band: "adult", squad: 20 });
  const young = SessionDesign.rankDrills(PROBLEM, { band: "u9", squad: 20 });
  assert.ok(wide.length >= young.length, "younger bands must not get more drills than adults");
  for (const r of young) assert.ok(SessionDesign.fitsAge(r.entry, "u9"), `${r.id} above u9 band`);
  const small = SessionDesign.rankDrills(PROBLEM, { band: "adult", squad: 8 });
  for (const r of small) assert.ok(r.drill.players <= 8, `${r.id} needs ${r.drill.players} players`);
});

test("session design: approach-problem mismatch is flagged honestly", () => {
  const ladder = SessionDesign.propose({ problem: PROBLEM, approach: "ladder", band: "u15", minutes: 75, squad: 12 });
  assert.ok(ladder.checks.some(c => c.level === "warn" && c.sourced && /game-first/i.test(c.text)),
    "ladder for a transition/decision problem should warn and cite sources");
  const gameFirst = SessionDesign.propose({ problem: "pure first touch repetition needed", approach: "game-first", band: "adult", minutes: 75, squad: 12 });
  assert.ok(gameFirst.checks.some(c => c.level === "info" && /ladder/i.test(c.text)),
    "game-first for a technique gap should note the ladder alternative");
});

test("session design: unknown problems degrade gracefully", () => {
  const plan = SessionDesign.propose({ problem: "zzqq unrelated words nothing", approach: "game-first", band: "u15", minutes: 75, squad: 12 });
  assert.ok(plan.steps.length === 4, "plan shape stays intact");
  assert.ok(plan.checks.some(c => /matched no known tags/i.test(c.text)), "coach is told the links are generic");
});

test("session design: a technique drill never poses as a game form", () => {
  // u9 band filters the transition game forms out; the game step must stay honest
  const plan = SessionDesign.propose({ problem: PROBLEM, approach: "game-first", band: "u9", minutes: 60, squad: 10 });
  const game = plan.steps.find(s => s.step === "game");
  if (game.drillId) {
    assert.ok(ctx.DrillLinks.entry(game.drillId).stages.includes("game"),
      `${game.drillId} is not a game-stage drill and must not fill the game step`);
  } else {
    assert.ok(/no game-form drill/i.test(game.name), "empty game step says so honestly");
    assert.ok(!plan.checks.some(c => c.level === "ok" && /representative game form/i.test(c.text)),
      "spielnah check must not pass without a real game form");
    assert.ok(plan.checks.some(c => c.level === "warn" && /no game form/i.test(c.text)),
      "missing game form is flagged");
  }
  // every loose (cross-stage) fill says what it is; a replay step copies the
  // game step's drill by design, so it is judged against the game stage
  for (const s of plan.steps) {
    if (s.drillId && !ctx.DrillLinks.entry(s.drillId).stages.includes(s.step === "correct" ? "skill" : s.step === "replay" ? "game" : s.step)) {
      assert.ok(/closest available fit/i.test(s.detail), `${s.drillId} cross-stage fill must be labelled`);
    }
  }
});

test("session design: older-group drills are offered, never silently substituted", () => {
  // u11 excludes every u12+ game form under strict filters. Default: the game
  // step stays honestly empty and SAYS older-group options exist. Explicit
  // opt-in (allowRelaxed) fills the same stage, labelled, with a plan-level note.
  const input = { problem: PROBLEM, approach: "ladder", band: "u11", minutes: 75, squad: 12 };

  const strict = SessionDesign.propose(input);
  const gameStrict = strict.steps.find(s => s.step === "game");
  assert.ok(!gameStrict.drillId, "default plan never substitutes an older-group drill");
  assert.ok(/no game-form drill/i.test(gameStrict.name), "empty game step says so honestly");
  assert.ok((gameStrict.hiddenRelaxed || 0) >= 1, "empty step reports hidden older-group options");
  assert.ok(/older or bigger groups/i.test(gameStrict.detail), "coach is told what is hidden and why");
  assert.equal(strict.relaxNotes.length, 0, "no relaxation at plan level by default");

  const relaxed = SessionDesign.propose(input, { allowRelaxed: true });
  const game = relaxed.steps.find(s => s.step === "game");
  assert.ok(game.drillId, "explicit opt-in fills the game step");
  assert.ok(ctx.DrillLinks.entry(game.drillId).stages.includes("game"),
    `${game.drillId} must be a game-stage drill even when relaxed`);
  assert.ok(/older or bigger group/i.test(game.detail), "opt-in fill is labelled on the step");
  assert.ok(relaxed.relaxNotes.some(n => /at your choice/i.test(n)), "plan-level note records the coach's choice");
  // no drill ever crosses stages silently, relaxed or not (a replay step
  // copies the game step's drill by design, so it is judged as game)
  for (const s of relaxed.steps) {
    if (!s.drillId) continue;
    const stages = ctx.DrillLinks.entry(s.drillId).stages;
    const want = s.step === "correct" ? "skill" : s.step === "replay" ? "game" : s.step;
    if (!stages.includes(want)) assert.ok(/closest available fit/i.test(s.detail), `${s.drillId} cross-stage fill must be labelled`);
  }
});

test("session design: fully fitting problems never touch the relaxed list", () => {
  const plan = SessionDesign.propose({ problem: PROBLEM, approach: "ladder", band: "adult", minutes: 90, squad: 20 });
  assert.equal(plan.relaxNotes.length, 0, `adult band with a big squad needs no relaxation: ${plan.relaxNotes.join(" | ")}`);
  for (const s of plan.steps) {
    if (s.drillId) assert.ok(!/older or bigger group/i.test(s.detail), `${s.drillId} must not carry the relaxed caveat`);
  }
});

test("session design: review-session import contract", () => {
  global.localStorage.removeItem(ctx.SD_KEY);
  // missing required fields are rejected, nothing stored
  assert.throws(() => SessionDesign.importDraft({ version: 1, problem: "too short", principle: "" }), /principle|problem/);
  assert.equal(SessionDesign.latestPlan(), null);

  // explicit steps keep their order (game-first and other variable orderings)
  const draft = {
    version: 1, source: "match-review",
    problem: "We pressed as individuals and the opponent played through us twice",
    principle: "Nearest two swarm, rest behind the ball",
    interpretation: "Triggers were not shared across the line",
    rival: "Midfield fitness dropped after minute 60",
    disconfirming: "Pressing distances stay connected but we still get played through",
    measure: "Count connected vs solo presses in the game form",
    approach: "game-first", band: "u15", minutes: 75, squad: 14,
    steps: [
      { name: "6v6 pressing game", minutes: 20, drillId: "seeger-presszones" },
      { name: "Trigger walkthrough", minutes: 12, detail: "Freeze on the trigger pass" },
      { name: "Replay with measure", minutes: 18, drillId: "bogus-id" },
    ],
  };
  const plan = SessionDesign.importDraft(draft);
  assert.equal(plan.steps.length, 3, "explicit steps preserved");
  assert.equal(plan.steps[0].drillId, "seeger-presszones", "valid drill id kept");
  assert.equal(plan.steps[0].name, "6v6 pressing game", "caller names kept, order unchanged");
  assert.equal(plan.steps[2].drillId, null, "unknown drill id degrades to a text step");
  assert.equal(plan.reviewContext.principle, draft.principle, "principle preserved");
  assert.equal(plan.reviewContext.rival, draft.rival, "rival interpretation preserved");
  assert.equal(plan.reviewContext.disconfirming, draft.disconfirming, "disconfirming observation preserved");
  assert.equal(plan.reviewContext.measure, draft.measure, "log measure preserved");
  assert.ok(plan.imported, "plan marked as imported");

  // stored as an editable draft; existing plans are never overwritten
  const first = SessionDesign.latestPlan();
  assert.equal(first.reviewContext.principle, draft.principle);
  const generated = SessionDesign.propose({ problem: PROBLEM, approach: "game-first", band: "u15", minutes: 75, squad: 12 });
  SessionDesign.recordPlan(generated, { problem: PROBLEM });
  SessionDesign.load();
  assert.equal(SessionDesign.plans.length, 2, "import and generated plans coexist");
  assert.equal(SessionDesign.plans[0].reviewContext.principle, draft.principle, "imported plan intact");

  // a plan ending in a text-only step stays unverified: no green spielnah check
  assert.ok(!plan.checks.some(c => c.level === "ok" && /representative game form/i.test(c.text)),
    "text-only final step must not earn the game-form check");
  assert.ok(plan.checks.some(c => c.level === "warn" && /does not end on it/i.test(c.text)),
    "mid-plan game form is flagged honestly");

  // imported game-form drills count toward the spielnah check when they end the plan
  const imported = SessionDesign.importDraft({ version: 1, source: "match-review", problem: PROBLEM, principle: "Nearest two swarm, rest behind", steps: [{ name: "Trigger walkthrough", minutes: 12, detail: "Freeze on the trigger pass" }, { name: "6v6 pressing game", minutes: 20, drillId: "seeger-presszones" }] });
  assert.ok(imported.checks.some(c => c.level === "ok" && /representative game form/i.test(c.text)), "import ending on a game-form drill passes the spielnah check");

  // no steps -> engine proposal carries the review context
  const proposed = SessionDesign.importDraft({ version: 1, source: "match-review", problem: PROBLEM, principle: "Win forward in 5 seconds or recycle" });
  assert.deepEqual(proposed.steps.map(s => s.step), ["activation", "game", "correct", "replay"], "game-first default shape");
  assert.equal(proposed.reviewContext.measure, "");

  // Session Builder storage is never touched
  assert.equal(global.localStorage.getItem("pitchcraft.session.v1"), null, "pitchcraft.session.v1 untouched");

  // one-time handoff key fallback
  global.localStorage.removeItem(ctx.SD_KEY);
  localStorage.setItem(SessionDesign.IMPORT_KEY, JSON.stringify({ version: 1, source: "match-review", problem: PROBLEM, principle: "Rest defence 3+1 at all times" }));
  const consumed = SessionDesign.consumeImportKey();
  assert.ok(consumed && consumed.reviewContext.principle.includes("Rest defence"), "handoff key consumed");
  assert.equal(localStorage.getItem(SessionDesign.IMPORT_KEY), null, "handoff key cleared after import");
});

test("session design: reviews validate and round-trip through storage", () => {
  global.localStorage.removeItem(ctx.SD_KEY);
  assert.throws(() => SessionDesign.recordReview("short", ""), /at least 10 characters/);
  const entry = SessionDesign.recordReview("The game form exposed the same habit three times", "Start with the constraint already on");
  assert.ok(entry.at > 0);
  SessionDesign.load();
  assert.equal(SessionDesign.reviews.length, 1);
  assert.equal(SessionDesign.reviews[0].next, "Start with the constraint already on");
});

test("session design: plans are recorded with drill ids for the review step", () => {
  global.localStorage.removeItem(ctx.SD_KEY);
  const plan = SessionDesign.propose({ problem: PROBLEM, approach: "game-first", band: "u15", minutes: 75, squad: 12 });
  SessionDesign.recordPlan(plan, { problem: PROBLEM, approach: "game-first", band: "u15", minutes: 75, squad: 12 });
  const latest = SessionDesign.latestPlan();
  assert.ok(latest && latest.steps.length === 4, "latest plan persisted");
  assert.ok(latest.steps.every(s => "drillId" in s), "persisted steps keep drill linkage");
});

test("session design: allocation check distinguishes exact, unassigned and deliberate-short", () => {
  const band = SessionDesign.band("u15");
  const mk = (mins) => [{ step: "game", label: "Game form", minutes: mins, kind: "drill", drillId: "rondo4v2", name: "x", detail: "", lessonIds: [], points: [], alternatives: [] }];
  const base = { band, squad: 12, approach: "game-first", problem: PROBLEM };

  const exact = SessionDesign.check({ ...base, steps: mk(75), target: 75 });
  assert.ok(exact.some(c => c.level === "ok" && /matches the 75 min target/.test(c.text)), "exact total is green");
  assert.ok(!exact.some(c => /unassigned/.test(c.text)), "exact total has no unassigned warning");

  const short = SessionDesign.check({ ...base, steps: mk(65), target: 75 });
  assert.ok(!short.some(c => c.level === "ok" && /matches/.test(c.text)), "65 of 75 must not be green");
  assert.ok(short.some(c => c.level === "warn" && /10 min unassigned/.test(c.text)), "65 of 75 flags the unassigned minutes");

  const deliberate = SessionDesign.check({ ...base, steps: mk(65), target: 75, deliberateShort: true });
  assert.ok(deliberate.some(c => c.level === "info" && /Deliberately 10 min short/.test(c.text)), "deliberate shortfall is noted as a choice");
  assert.ok(!deliberate.some(c => /unassigned/.test(c.text)), "deliberate shortfall drops the unassigned warning");

  const over = SessionDesign.check({ ...base, steps: mk(80), target: 75 });
  assert.ok(over.some(c => c.level === "warn" && /over the 75 min target/.test(c.text)), "over-target is flagged");
});

test("session design: U8-U10 plans never use the drills removed with the U6/U8 lessons", () => {
  const REMOVED = ["wein-2v1-wide", "wein-five-attempts", "wein-free-goal", "wein-1v1-gate"];
  const defending = SessionDesign.propose({ problem: "Our defenders dive in and lose every 1v1 duel", approach: "ladder", band: "u9", minutes: 60, squad: 10 });
  const attack = SessionDesign.propose({ problem: "Our attackers do not beat the defender in 2v1 situations", approach: "ladder", band: "u9", minutes: 60, squad: 10 });
  for (const plan of [defending, attack]) for (const step of plan.steps) assert.ok(!REMOVED.includes(step.drillId), `removed drill ${step.drillId} must not be planned`);
});
