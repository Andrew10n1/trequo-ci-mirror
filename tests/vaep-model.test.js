/* VAEP-style action valuation tests (state-of-art lane D, 22 Dec 2026).
   Synthetic cases only; the Java mirror (VaepModelTest) asserts the same
   pinned numbers so the engines cannot drift. Pinned totals come from the
   stated coefficients applied to the synthetic match below — they pin the
   arithmetic, they do NOT validate the fitted coefficients against real
   football (that proof is docs/vaep-xt-calibration-2026-12-22.md). */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const src = fs.readFileSync(path.join(__dirname, "..", "js", "vaep-model.js"), "utf8");
const V = new Function(src + "\nreturn VaepModel;")();
const approx = (a, e, tol, msg) => assert.ok(Math.abs(a - e) <= tol, `${msg}: ${a} vs ${e}`);

function synth() {
  const ev = [];
  const types = ["Pass", "Carry", "Pass", "Dribble", "Pass"];
  for (let i = 0; i < 60; i++) {
    const team = (Math.floor(i / 10) % 2 === 0) ? "Alpha" : "Beta";
    const x = 30 + (i % 7) * 10, y = 20 + (i % 5) * 10;
    ev.push({ id: "e" + i, period: 1, minute: Math.floor(i / 2),
      second: (i % 2) * 30, type: types[i % 5], team,
      player: team + " " + (i % 3 + 1), x, y, endX: x + 8, endY: y,
      outcome: "", playPattern: "Regular Play" });
  }
  ev.push({ id: "goal", period: 1, minute: 31, second: 0, type: "Shot",
    team: "Alpha", player: "Alpha 9", x: 108, y: 40, endX: 120, endY: 40,
    outcome: "Goal", playPattern: "Regular Play" });
  return ev;
}
const valued = (over) => V.value(Object.assign(
  { events: synth(), matchLabel: "Alpha v Beta", sourceLabel: "synthetic" }, over));

test("known answer: synthetic match totals, goal on top", () => {
  const r = valued();
  assert.equal(r.valid, true);
  assert.equal(r.converted, 61);
  assert.equal(r.coverage, 1);
  approx(r.teamTotals[0].total, 0.917262, 1e-6, "Alpha total");
  assert.equal(r.teamTotals[0].label, "Alpha");
  approx(r.teamTotals[1].total, 0.037186, 1e-6, "Beta total");
  const goal = r.topActions[0];
  assert.equal(goal.player, "Alpha 9");
  approx(goal.total, 0.896054, 1e-6, "goal total");
  approx(goal.pScore, 0.998160, 1e-6, "goal pScore");
  assert.equal(r.players[0].label, "Alpha 9");
  assert.equal(r.players[0].thin, true); // 1 action
});

test("sum checks: offensive+defensive=total, players=teams=actions", () => {
  const r = valued();
  let actionSum = 0;
  for (const a of r.actions) {
    approx(a.offensive + a.defensive, a.total, 1e-12, "split identity");
    assert.ok(a.pScore > 0 && a.pScore < 1 && a.pConcede > 0 && a.pConcede < 1);
    actionSum += a.total;
  }
  approx(r.players.reduce((s, g) => s + g.total, 0), actionSum, 1e-9, "players sum");
  approx(r.teamTotals.reduce((s, g) => s + g.total, 0), actionSum, 1e-9, "teams sum");
  assert.equal(r.players.reduce((s, g) => s + g.actions, 0), 61);
});

test("telescoping: a same-team run sums to state value minus baseline", () => {
  const ev = [];
  for (let i = 0; i < 55; i++) {
    ev.push({ id: "a" + i, period: 1, minute: i, second: 0, type: "Pass",
      team: "Alpha", player: "Alpha 1", x: 40 + i * 0.5, y: 40,
      endX: 45 + i * 0.5, endY: 40, outcome: "" });
  }
  for (let i = 0; i < 5; i++) {
    ev.push({ id: "b" + i, period: 1, minute: 56 + i, second: 0, type: "Pass",
      team: "Beta", player: "Beta 1", x: 50, y: 40, endX: 55, endY: 40, outcome: "" });
  }
  const r = V.value({ events: ev, matchLabel: "telescope", sourceLabel: "synthetic" });
  assert.equal(r.valid, true);
  const run = r.actions.slice(0, 55);
  const sum = run.reduce((s, a) => s + a.total, 0);
  const baseline = V._baseline();
  approx(baseline.pScore, 0.010760, 1e-6, "baseline pScore");
  approx(baseline.pConcede, 0.000747, 1e-6, "baseline pConcede");
  const last = run[run.length - 1];
  approx(sum, (last.pScore - last.pConcede)
    - (baseline.pScore - baseline.pConcede), 1e-9, "telescope");
});

test("monotonicity and sign: forward, central, success, goal", () => {
  const act = (type, result, x, y, ex, ey) => ({ type, result, startX: x,
    startY: y, endX: ex, endY: ey, setPiece: false, underPressure: false,
    team: "A", period: 1 });
  const deep = act("pass", "success", 30, 40, 35, 40);
  const mid = act("pass", "success", 55, 40, 65, 40);
  const fin = act("pass", "success", 90, 40, 105, 40);
  assert.ok(V.pScore(deep, null) < V.pScore(mid, null));
  assert.ok(V.pScore(mid, null) < V.pScore(fin, null));
  assert.ok(V.pConcede(deep, null) > V.pConcede(fin, null));
  const wide = act("pass", "success", 90, 5, 105, 5);
  assert.ok(V.pScore(fin, null) > V.pScore(wide, null));
  const failed = act("pass", "fail", 55, 40, 65, 40);
  assert.ok(V.pScore(failed, null) < V.pScore(mid, null));
  assert.ok(V.pConcede(failed, null) > V.pConcede(mid, null));
  const goal = act("shot", "goal", 108, 40, 108, 40);
  const saved = act("shot", "shot_no_goal", 108, 40, 108, 40);
  assert.ok(V.pScore(goal, null) > 0.9);
  assert.ok(V.pScore(saved, null) < V.pScore(goal, null));
  // Own-third turnover: concede risk an order above baseline.
  const turnover = act("pass", "fail", 30, 40, 35, 40);
  assert.ok(V.pConcede(turnover, null) > 5 * V._baseline().pConcede);
});

test("conversion: mapping, exclusions, skips, shot state, metres", () => {
  const c = V.convert([
    { type: "Pressure", team: "A", player: "p", x: 50, y: 40 },
    { type: "Ball Receipt*", team: "A", player: "p", x: 50, y: 40 },
    { type: "Pass", team: "A", player: "p", x: 60, y: 40, endX: 70, endY: 40, outcome: "Incomplete" },
    { type: "Pass", team: "A", player: "p", x: 60, y: 40, outcome: "Pass Offside" },
    { type: "Shot", team: "B", player: "q", x: 108, y: 40, endX: 120, endY: 44, outcome: "Saved" },
    { type: "Interception", team: "B", player: "q", x: 90, y: 40, outcome: "Won" },
    { type: "Foul Committed", team: "A", player: "p", x: 30, y: 40 },
    { type: "Something Else", team: "A", player: "p", x: 50, y: 40 },
    { type: "Pass", team: "", player: "p", x: 50, y: 40 },
    { type: "Pass", team: "A", player: "p" },
  ]);
  assert.equal(c.supplied, 10);
  assert.equal(c.excluded, 2);
  assert.equal(c.converted, 5);
  assert.equal(c.skippedUnknown, 1);
  assert.equal(c.skippedNoTeam, 1);
  assert.equal(c.skippedNoLocation, 1);
  approx(c.coverage, 5 / 8, 1e-12, "coverage");
  assert.equal(c.actions[0].result, "fail");
  assert.equal(c.actions[1].result, "offside");
  assert.equal(c.actions[2].type, "shot");
  assert.equal(c.actions[2].endX, 108); // state = where taken, not goal mouth
  approx(c.actions[2].startXm, 94.5, 1e-9, "metres x");
  approx(c.actions[2].startYm, 34, 1e-9, "metres y");
  assert.equal(c.actions[3].type, "defensive");
  assert.equal(c.actions[4].type, "foul");
});

test("refusals: too few, low coverage, one team — EN and DE", () => {
  const few = V.value({ events: synth().slice(0, 20) });
  assert.equal(few.valid, false);
  assert.match(few.reasonEn, /only 20/);
  assert.match(few.reasonDe, /nur 20/);
  const junk = synth().concat(Array.from({ length: 60 }, () =>
    ({ type: "Mystery", team: "Alpha", player: "x", x: 50, y: 40 })));
  const lowCov = V.value({ events: junk });
  assert.equal(lowCov.valid, false);
  assert.match(lowCov.reasonEn, /converted/);
  const oneTeam = synth().map((e) => Object.assign({}, e, { team: "Alpha" }));
  const one = V.value({ events: oneTeam });
  assert.equal(one.valid, false);
  assert.match(one.reasonEn, /exactly two/);
  assert.match(V.guidedEn(one)[1], /does not prove/);
});

test("honesty labels everywhere; sample labelled approximate", () => {
  const r = valued();
  assert.match(V.headlineEn(r), /FITTED \(StatsBomb open data, 422 matches \/ 7 groups, grouped holdout-checked\)/);
  assert.match(V.headlineEn(r), /n=61/);
  assert.match(V.headlineDe(r), /ANGEPASST \(StatsBomb-Open-Data, 422 Spiele \/ 7 Gruppen/);
  assert.match(V.guidedEn(r)[1], /FITTED \(StatsBomb open data, 422 matches \/ 7 groups/);
  assert.match(V.guidedDe(r)[1], /ANGEPASST \(StatsBomb-Open-Data, 422 Spiele \/ 7 Gruppen/);
  assert.match(V.csvRows(r)[1], /FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED/);
  const sample = valued({ contiguous: false });
  assert.match(V.headlineEn(sample), /approximate: non-contiguous sample/);
});

test("restart after a goal does not leak goal probability", () => {
  const ev = synth();
  // First action after the synthetic goal: an ordinary Beta pass must
  // be valued against the kick-off baseline, not credited ~+0.92 for
  // "removing" Alpha's goal probability.
  ev.push({ id: "restart", period: 1, minute: 32, second: 0, type: "Pass",
    team: "Beta", player: "Beta 1", x: 60, y: 40, endX: 55, endY: 40,
    outcome: "", playPattern: "From Kick Off" });
  const r = V.value({ events: ev, matchLabel: "x", sourceLabel: "synthetic" });
  const restart = r.actions[r.actions.length - 1];
  assert.ok(Math.abs(restart.total) < 0.05, `restart total ${restart.total}`);
});

test("off-pitch locations skipped, never clamped (Java parity)", () => {
  const ev = synth().concat([
    { type: "Pass", team: "Alpha", player: "Alpha 1", x: 200, y: -10, endX: 110, endY: 40, outcome: "" },
    { type: "Pass", team: "Beta", player: "Beta 1", x: 60, y: 40, endX: 130, endY: 40, outcome: "" },
    { type: "Carry", team: "Alpha", player: "Alpha 2", x: 60, y: 40, endX: 70, outcome: "" },
  ]);
  const r = V.value({ events: ev, matchLabel: "Alpha v Beta", sourceLabel: "synthetic" });
  assert.equal(r.valid, true);
  assert.equal(r.converted, 61);
  assert.equal(r.skippedInvalidLocation, 3);
  approx(r.coverage, 61 / 64, 1e-12, "coverage");
  for (const a of r.actions) {
    assert.ok(V._onPitch(a.startX, a.startY) && V._onPitch(a.endX, a.endY));
  }
  assert.match(V.headlineEn(r), /3 event\(s\) carried an off-pitch\/invalid location/);
  assert.match(V.headlineEn(r), /never clamped/);
  assert.match(V.headlineDe(r), /3 Ereignis\(se\)/);
  assert.match(V.headlineDe(r), /nie aufs Spielfeld geklemmt/);
  assert.match(V.guidedEn(r)[0], /never clamped/);
  assert.match(V.guidedDe(r)[0], /nie aufs Spielfeld geklemmt/);
  const edge = V.convert([
    { type: "Pass", team: "A", player: "p", x: 120, y: 80, endX: 120, endY: 80, outcome: "" },
  ]);
  assert.equal(edge.converted, 1);
  assert.equal(edge.skippedInvalidLocation, 0);
});
