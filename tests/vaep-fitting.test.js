/* VAEP fitting pipeline tests (solve-partials data lane, 22 Dec 2026).
   Synthetic pool only: it proves the fitting arithmetic, the adoption
   gate and the refusal counts. It does NOT validate coefficients
   against real football — the bundled StatsBomb sample (78 trimmed
   events, one match) is asserted to refuse, which is the honest result
   for the data actually shipped. Java mirror: DataSolvePartialsTest. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const vmSrc = fs.readFileSync(path.join(__dirname, "..", "js", "vaep-model.js"), "utf8");
const fitSrc = fs.readFileSync(path.join(__dirname, "..", "js", "vaep-fitting.js"), "utf8");
const { VaepModel: V, VaepFitting: F } = new Function(
  vmSrc + "\n" + fitSrc + "\nreturn { VaepModel, VaepFitting };")();

test("bundled sample refuses with counts (insufficient real data)", () => {
  const sample = require(path.join(__dirname, "..",
    "android/app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json"),
    "utf8");
  const events = sample.events.map((e) => ({
    type: e.type.name, team: e.team.name,
    player: e.player ? e.player.name : "",
    x: e.location ? e.location[0] : null,
    y: e.location ? e.location[1] : null,
    endX: (e.pass && e.pass.end_location ? e.pass.end_location[0]
      : e.carry && e.carry.end_location ? e.carry.end_location[0] : null),
    endY: (e.pass && e.pass.end_location ? e.pass.end_location[1]
      : e.carry && e.carry.end_location ? e.carry.end_location[1] : null),
    outcome: (e.shot && e.shot.outcome ? e.shot.outcome.name
      : e.pass && e.pass.outcome ? e.pass.outcome.name : ""),
    period: e.period, minute: e.minute, second: e.second,
  }));
  const r = F.fit([{ events }]);
  assert.equal(r.adopted, false);
  assert.equal(r.counts.matches, 1);
  assert.equal(r.counts.actions, 78);
  assert.match(r.reading, /FITTED \(StatsBomb open data, 422 matches \/ 7 groups, grouped holdout-checked\)/);
  assert.match(r.reading, /need 6 matches and 10000 actions/);
});

test("labels: inclusive window, own goal flips", () => {
  const mk = (team, result) => ({ team, period: 1, type: "pass", result,
    endX: 60, endY: 40, setPiece: false, underPressure: false });
  const actions = [mk("A", "success"), mk("A", "goal"), mk("B", "success"),
    mk("B", "own_goal")];
  const lab = F.labels(actions);
  assert.deepEqual(lab.score, [1, 1, 0, 0]);
  assert.deepEqual(lab.concede, [0, 0, 1, 1]);
});

test("shipped vector round-trips to the shipped coef shape", () => {
  const coef = F.vectorToCoef(F.shippedVector("score"));
  assert.equal(coef.intercept, V.SCORE.intercept);
  assert.equal(coef.type.shot, V.SCORE.type.shot);
  assert.equal(coef.result.goal, V.SCORE.result.goal);
  assert.equal(coef.type.pass, 0);
});

/* Deterministic synthetic pool whose true goal process differs from the
   shipped coefficients, so a correct refit must beat shipped on holdout. */
function syntheticPool() {
  let seed = 42;
  const rnd = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
  };
  const genMatch = (n) => {
    const actions = [];
    let team = "A";
    for (let i = 0; i < n; i++) {
      if (rnd() < 0.35) team = team === "A" ? "B" : "A";
      const endX = 10 + rnd() * 105;
      const endY = 5 + rnd() * 70;
      const shot = endX > 100 && rnd() < 0.25;
      let result = "success";
      const type = shot ? "shot" : (rnd() < 0.7 ? "pass" : "carry");
      if (shot) {
        const pGoal = 1 / (1 + Math.exp(-(-3.4 + 0.03 * (endX - 60))));
        result = rnd() < pGoal ? "goal" : "shot_no_goal";
      } else if (rnd() < 0.12) result = "fail";
      actions.push({ team, player: "P" + (i % 22), period: 1,
        minute: Math.floor(i / 20), second: 0, type, result,
        startX: endX, startY: endY, endX, endY,
        setPiece: false, underPressure: rnd() < 0.2 });
      if (result === "goal") team = team === "A" ? "B" : "A";
    }
    return { actions };
  };
  return Array.from({ length: 12 }, () => genMatch(1600));
}

test("synthetic pool: refit beats shipped on held-out matches, adopted", () => {
  const r = F.fit(syntheticPool());
  assert.equal(r.counts.matches, 12);
  assert.equal(r.counts.actions, 19200);
  assert.equal(r.counts.trainMatches, 8);
  assert.equal(r.counts.holdoutMatches, 4);
  assert.equal(r.adopted, true, r.reading);
  assert.ok(r.holdout.fittedLogLoss < r.holdout.shippedLogLoss);
  assert.ok(Math.abs(r.holdout.fittedLogLoss - 0.2384) < 0.001,
    "fitted log-loss pinned: " + r.holdout.fittedLogLoss);
  assert.ok(Math.abs(r.holdout.shippedLogLoss - 0.3704) < 0.001,
    "shipped log-loss pinned: " + r.holdout.shippedLogLoss);
  // Goal/own-goal stay at the fixed definitional offset; intervals finite.
  assert.equal(r.coef.score[16], 5.0);
  assert.equal(r.se.score[16], 0);
  assert.ok(r.se.score[1] > 0 && r.se.score[1] < 1);
  assert.match(r.reading, /FITTED on-device/);
  assert.match(r.reading, /not a professional calibration/);
});

test("on-device refit changes the valuation label, shipped does not", () => {
  const ev = [];
  for (let i = 0; i < 60; i++) {
    const team = Math.floor(i / 10) % 2 === 0 ? "Alpha" : "Beta";
    ev.push({ period: 1, minute: i, second: 0, type: "Pass", team,
      player: team + " 1", x: 50, y: 40, endX: 60, endY: 40, outcome: "" });
  }
  const shipped = V.value({ events: ev });
  assert.equal(shipped.fitted, false);
  assert.equal(shipped.calibrationCsv, "FITTED_STATSBOMB422_GROUPED_HOLDOUT_CHECKED");
  const r = F.fit(syntheticPool());
  const fitted = V.value({ events: ev, coef: {
    score: F.vectorToCoef(r.coef.score),
    concede: F.vectorToCoef(r.coef.concede),
  } });
  assert.equal(fitted.fitted, true);
  assert.equal(fitted.calibrationCsv, "FITTED_ON_DEVICE_HOLDOUT_CHECKED");
  assert.match(V.headlineEn(fitted), /FITTED ON-DEVICE/);
  assert.match(V.csvRows(fitted)[1], /FITTED_ON_DEVICE_HOLDOUT_CHECKED/);
});
