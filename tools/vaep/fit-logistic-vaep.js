#!/usr/bin/env node
/* Lane 4 (22 Dec 2026): fit + holdout-validate the shipped logistic
   VAEP-style coefficients and the 12x8 xT grid on StatsBomb Open Data,
   FIFA World Cup 2018 (competition 43, season 3, all 64 matches),
   fetched from the official statsbomb/open-data repo into a scratch dir
   (NOT redistributed; StatsBomb Public Data User Agreement, personal
   research, attribution: StatsBomb Open Data). Only derived
   coefficients + aggregate metrics leave this script.

   Usage: node fit-vaep-xt.js <repoRoot> <dataDir> [outJson]
   dataDir holds matches-43-3.json + events/<match_id>.json
   (tools/vaep/fetch-training-data.sh layout also accepted via env).

   Uses the repo's own VaepModel.convert + VaepFitting.fitHead so the
   fitted numbers are exactly the shipped feature form. Raw->unified
   mapping mirrors StatsBombStore.java (outcome sub-objects, end_location
   pass/shot/carry, pass.type, under_pressure). */
"use strict";
const fs = require("fs"), path = require("path");
const repo = process.argv[2], dataDir = process.argv[3];
const outPath = process.argv[4] || "logistic-vaep-coefficients.json";
const vmSrc = fs.readFileSync(path.join(repo, "js/vaep-model.js"), "utf8");
const fitSrc = fs.readFileSync(path.join(repo, "js/vaep-fitting.js"), "utf8");
const { VaepModel: V, VaepFitting: F } = new Function(
  vmSrc + "\n" + fitSrc + "\nreturn { VaepModel, VaepFitting };")();

const OUTCOME_KEYS = ["pass", "shot", "duel", "dribble", "clearance",
  "interception", "goalkeeper", "foul_committed", "ball_recovery",
  "block", "miscontrol", "carry"];
const name = (o) => (o && typeof o.name === "string" ? o.name : "");
function unify(raw) {
  let endX = null, endY = null, outcome = "";
  for (const k of ["pass", "shot", "carry"]) {
    const s = raw[k];
    if (s && Array.isArray(s.end_location)) { endX = s.end_location[0]; endY = s.end_location[1]; break; }
  }
  for (const k of OUTCOME_KEYS) {
    const s = raw[k];
    if (s && s.outcome) { outcome = name(s.outcome); break; }
  }
  const loc = Array.isArray(raw.location) ? raw.location : [];
  return {
    id: raw.id || "", period: raw.period || 1, minute: raw.minute || 0,
    second: raw.second || 0, type: name(raw.type), team: name(raw.team),
    player: name(raw.player), playPattern: name(raw.play_pattern),
    x: loc.length > 1 ? loc[0] : null, y: loc.length > 1 ? loc[1] : null,
    endX, endY, outcome,
    xg: raw.shot && typeof raw.shot.statsbomb_xg === "number" ? raw.shot.statsbomb_xg : null,
    passType: raw.pass ? name(raw.pass.type) : "",
    underPressure: raw.under_pressure === true,
    possession: raw.possession,
  };
}

const matchesPath = fs.existsSync(path.join(dataDir, "matches-43-3.json"))
  ? path.join(dataDir, "matches-43-3.json")
  : path.join(dataDir, "matches", "43", "3.json"); // fetch-training-data.sh layout
const matchesMeta = JSON.parse(fs.readFileSync(matchesPath, "utf8"));
const pool = []; // {id, events, actions, conv}
for (const m of matchesMeta) {
  const raw = JSON.parse(fs.readFileSync(path.join(dataDir, "events", m.match_id + ".json"), "utf8"));
  const events = raw.map(unify);
  const conv = V.convert(events);
  pool.push({ id: m.match_id, events, actions: conv.actions, conv });
}
const totalActions = pool.reduce((s, m) => s + m.actions.length, 0);
const goals = pool.reduce((s, m) => s + m.actions.filter(a => a.result === "goal" || a.result === "own_goal").length, 0);
console.log(`pool: ${pool.length} matches, ${totalActions} converted actions, ${goals} goal/own-goal actions, coverage min ${Math.min(...pool.map(m => m.conv.coverage)).toFixed(3)}`);

/* ---- metrics helpers ---- */
const sig = z => 1 / (1 + Math.exp(-z));
function auc(scores, y) {
  const idx = scores.map((s, i) => [s, y[i]]).sort((a, b) => a[0] - b[0]);
  let rankSum = 0, pos = 0, i = 0;
  while (i < idx.length) {
    let j = i;
    while (j < idx.length && idx[j][0] === idx[i][0]) j++;
    const avgRank = (i + 1 + j) / 2;
    for (let k = i; k < j; k++) if (idx[k][1]) { rankSum += avgRank; pos++; }
    i = j;
  }
  const neg = idx.length - pos;
  return pos && neg ? (rankSum - pos * (pos + 1) / 2) / (pos * neg) : NaN;
}
function headMetrics(X, y, beta) {
  const p = X.map(r => sig(F._dot(r, beta)));
  let ll = 0, br = 0;
  p.forEach((pi, i) => {
    const c = Math.min(1 - 1e-12, Math.max(1e-12, pi));
    ll += -(y[i] * Math.log(c) + (1 - y[i]) * Math.log(1 - c));
    br += (pi - y[i]) ** 2;
  });
  // ECE, 10 equal-count bins; recalibration slope/intercept (Newton, 2 par)
  const order = p.map((pi, i) => [pi, y[i]]).sort((a, b) => a[0] - b[0]);
  let ece = 0; const bins = [];
  for (let b = 0; b < 10; b++) {
    const slice = order.slice(Math.floor(b * order.length / 10), Math.floor((b + 1) * order.length / 10));
    if (!slice.length) continue;
    const mp = slice.reduce((s, r) => s + r[0], 0) / slice.length;
    const mr = slice.reduce((s, r) => s + r[1], 0) / slice.length;
    ece += slice.length / order.length * Math.abs(mp - mr);
    bins.push({ meanPred: +mp.toFixed(5), rate: +mr.toFixed(5), n: slice.length });
  }
  let a = 0, bSlope = 1;
  const logit = p.map(pi => Math.log(Math.min(1 - 1e-9, Math.max(1e-9, pi)) / (1 - Math.min(1 - 1e-9, Math.max(1e-9, pi)))));
  for (let it = 0; it < 50; it++) {
    let g0 = 0, g1 = 0, h00 = 0, h01 = 0, h11 = 0;
    logit.forEach((z, i) => {
      const q = sig(a + bSlope * z), w = Math.max(1e-9, q * (1 - q)), r = y[i] - q;
      g0 += r; g1 += r * z; h00 += w; h01 += w * z; h11 += w * z * z;
    });
    const det = h00 * h11 - h01 * h01; if (!det) break;
    const da = (h11 * g0 - h01 * g1) / det, db = (h00 * g1 - h01 * g0) / det;
    a += da; bSlope += db;
    if (Math.abs(da) + Math.abs(db) < 1e-10) break;
  }
  return {
    n: X.length, labelRate: +(y.reduce((s, v) => s + v, 0) / y.length).toFixed(6),
    meanPred: +(p.reduce((s, v) => s + v, 0) / p.length).toFixed(6),
    logLoss: +(ll / X.length).toFixed(6), brier: +(br / X.length).toFixed(6),
    auc: +auc(p, y).toFixed(4), ece10: +ece.toFixed(5),
    recalIntercept: +a.toFixed(3), recalSlope: +bSlope.toFixed(3), bins,
  };
}
function rows(matches) {
  const X = [], score = [], concede = [];
  for (const m of matches) {
    const r = F._rows(m.actions);
    X.push(...r.X); score.push(...r.score); concede.push(...r.concede);
  }
  return { X, score, concede };
}

/* ---- VAEP: repo adoption pipeline (every-3rd holdout) ---- */
const shippedScore = F.shippedVector("score"), shippedConcede = F.shippedVector("concede");
const fitResult = F.fit(pool.map(m => ({ actions: m.actions })));
console.log("VaepFitting.fit adopted:", fitResult.adopted, JSON.stringify(fitResult.counts), JSON.stringify(fitResult.holdout));

function splitEval(trainMatches, testMatches, label) {
  const tr = rows(trainMatches), te = rows(testMatches);
  const fs_ = F.fitHead(tr.X, tr.score, shippedScore);
  const fc = F.fitHead(tr.X, tr.concede, shippedConcede);
  const out = {
    label, trainMatches: trainMatches.length, testMatches: testMatches.length,
    trainActions: tr.X.length, testActions: te.X.length,
    score: { assumed: headMetrics(te.X, te.score, shippedScore), fitted: headMetrics(te.X, te.score, fs_.beta) },
    concede: { assumed: headMetrics(te.X, te.concede, shippedConcede), fitted: headMetrics(te.X, te.concede, fc.beta) },
  };
  console.log(label, JSON.stringify(out, null, 1));
  return out;
}
const every3Train = pool.filter((_, i) => i % 3 !== 2), every3Test = pool.filter((_, i) => i % 3 === 2);
const splitA = splitEval(every3Train, every3Test, "A every-3rd (repo gate split)");
const splitB = splitEval(pool.slice(0, 48), pool.slice(48), "B first48/last16 (XGBoost eval split)");

/* Full-pool refit = shipped coefficients (adoption procedure). */
const all = rows(pool);
const fullScore = F.fitHead(all.X, all.score, shippedScore);
const fullConcede = F.fitHead(all.X, all.concede, shippedConcede);
const coefTable = F.FEATURE_NAMES.map((n, i) => ({
  feature: n,
  shippedScore: shippedScore[i], fittedScore: +fullScore.beta[i].toFixed(4), seScore: +fullScore.se[i].toFixed(4),
  shippedConcede: shippedConcede[i], fittedConcede: +fullConcede.beta[i].toFixed(4), seConcede: +fullConcede.se[i].toFixed(4),
}));
console.log("coef table:\n" + coefTable.map(r =>
  `${r.feature.padEnd(20)} score ${r.shippedScore} -> ${r.fittedScore} (se ${r.seScore}) | concede ${r.shippedConcede} -> ${r.fittedConcede} (se ${r.seConcede})`).join("\n"));

/* 8658 sanity vs shipped XGBoost VAEP (join by event_id), assumed vs fitted */
const av = JSON.parse(fs.readFileSync(path.join(repo,
  "android/app/src/main/assets/statsbomb/action-values-8658.json"), "utf8"));
const xgb = new Map(av.actions.map(a => [a.event_id, a.vaep_value]));
const m8658 = pool.find(m => m.id === 8658);
function corr(xs, ys) {
  const mx = xs.reduce((s, v) => s + v, 0) / xs.length, my = ys.reduce((s, v) => s + v, 0) / ys.length;
  let num = 0, dx = 0, dy = 0;
  xs.forEach((x, i) => { num += (x - mx) * (ys[i] - my); dx += (x - mx) ** 2; dy += (ys[i] - my) ** 2; });
  return num / Math.sqrt(dx * dy);
}
const ranks = xs => { const o = xs.map((x, i) => [x, i]).sort((a, b) => a[0] - b[0]); const r = new Array(xs.length); o.forEach(([, i], k) => r[i] = k); return r; };
function vsXgboost(coef) {
  const r = V.value({ events: m8658.events, matchLabel: "France v Croatia", sourceLabel: "StatsBomb Open Data", coef });
  const pairs = r.actions.filter(a => xgb.has(a.eventId)).map(a => [a.total, xgb.get(a.eventId)]);
  return {
    joined: pairs.length, converted: r.converted,
    pearson: +corr(pairs.map(p => p[0]), pairs.map(p => p[1])).toFixed(4),
    spearman: +corr(ranks(pairs.map(p => p[0])), ranks(pairs.map(p => p[1]))).toFixed(4),
    teamTotals: r.teamTotals.map(t => [t.label, +t.total.toFixed(3)]),
    top5: r.topActions.slice(0, 5).map(a => `${a.minute}' ${a.player} ${a.type}/${a.result} ${a.total.toFixed(3)}`),
  };
}
const sanityShipped = vsXgboost(null);
const sanityFitted = vsXgboost({ score: F.vectorToCoef(fullScore.beta), concede: F.vectorToCoef(fullConcede.beta) });
console.log("8658 vs XGBoost assumed:", JSON.stringify(sanityShipped));
console.log("8658 vs XGBoost fitted :", JSON.stringify(sanityFitted));

/* ---- xT: port of ExpectedThreat.fit (12x8, smoothing alpha 20, gamma 10) ---- */
const COLS = 12, ROWS = 8, ZONES = COLS * ROWS;
const zoneOf = (x, y) => Math.min(ZONES - 1, Math.max(0,
  Math.floor(Math.min(79.999, Math.max(0, y)) / 10) * COLS +
  Math.floor(Math.min(119.999, Math.max(0, x)) / 10)));
const INCOMPLETE = new Set(["Incomplete", "Out", "Pass Offside", "Unknown"]);
function fitXt(matches, legacy) {
  const shots = new Array(ZONES).fill(0), shotXg = new Array(ZONES).fill(0),
    moves = new Array(ZONES).fill(0),
    trans = Array.from({ length: ZONES }, () => new Array(ZONES).fill(0));
  let actions = 0, shotCount = 0, xgShots = 0;
  const turnovers = new Array(ZONES).fill(0);
  for (const m of matches) for (const e of m.events) {
    if (e.x === null || e.y === null) continue;
    if (e.type === "Shot") {
      const z = zoneOf(e.x, e.y); shots[z]++; shotXg[z] += Math.max(0, e.xg || 0);
      if (e.xg > 0) xgShots++; actions++; shotCount++;
    } else if ((e.type === "Pass" || e.type === "Carry") && e.endX !== null) {
      const moved = e.type === "Carry" || !INCOMPLETE.has(e.outcome);
      actions++;
      if (!moved) { turnovers[zoneOf(e.x, e.y)]++; continue; }
      const from = zoneOf(e.x, e.y);
      moves[from]++; trans[from][zoneOf(e.endX, e.endY)]++;
    }
  }
  const totalShots = shots.reduce((s, v) => s + v, 0), totalMoves = moves.reduce((s, v) => s + v, 0);
  const totalXg = shotXg.reduce((s, v) => s + v, 0);
  const dest = new Array(ZONES).fill(0);
  trans.forEach(row => row.forEach((v, z) => dest[z] += v));
  const totalTurn = turnovers.reduce((s, v) => s + v, 0);
  const gXg = totalXg / totalShots;
  const shotProb = [], moveProb = [], meanXg = [];
  for (let z = 0; z < ZONES; z++) {
    if (legacy) {
      // Shipped formula: moveProb = 1 - shotProb (turnovers ignored) ->
      // fixed point collapses toward mean xG in every zone.
      const total = shots[z] + moves[z];
      shotProb[z] = (shots[z] + 20 * (totalShots / (totalShots + totalMoves))) / (total + 20);
      moveProb[z] = 1 - shotProb[z];
    } else {
      // Karun Singh form: P(shot)+P(move)+P(turnover)=1, turnover value 0.
      const total = shots[z] + moves[z] + turnovers[z];
      const denom = totalShots + totalMoves + totalTurn;
      shotProb[z] = (shots[z] + 20 * (totalShots / denom)) / (total + 20);
      moveProb[z] = (moves[z] + 20 * (totalMoves / denom)) / (total + 20);
    }
    meanXg[z] = (shotXg[z] + 5 * gXg) / (shots[z] + 5);
  }
  let values = new Array(ZONES).fill(0);
  for (let iter = 0; iter < 100; iter++) {
    const next = new Array(ZONES); let maxDelta = 0;
    for (let z = 0; z < ZONES; z++) {
      let mv = 0;
      for (let to = 0; to < ZONES; to++) {
        const p = (trans[z][to] + 10 * (dest[to] / totalMoves)) / (moves[z] + 10);
        mv += p * values[to];
      }
      next[z] = shotProb[z] * meanXg[z] + moveProb[z] * mv;
      maxDelta = Math.max(maxDelta, Math.abs(next[z] - values[z]));
    }
    values = next;
    if (maxDelta < 1e-6) break;
  }
  return { values, actions, shotCount, xgShots, turnovers: totalTurn };
}
const xtAll = fitXt(pool);
const xtEven = fitXt(pool.filter((_, i) => i % 2 === 0));
const xtOdd = fitXt(pool.filter((_, i) => i % 2 === 1));
/* action-weighted split-half diff (ExpectedThreat.validationReading) */
const zoneActions = new Array(ZONES).fill(0); let zaTotal = 0;
for (const m of pool) for (const e of m.events) {
  if (e.x === null || !["Shot", "Pass", "Carry"].includes(e.type)) continue;
  zoneActions[zoneOf(e.x, e.y)]++; zaTotal++;
}
let wDiff = 0, maxDiff = 0;
for (let z = 0; z < ZONES; z++) {
  const d = Math.abs(xtEven.values[z] - xtOdd.values[z]);
  wDiff += d * zoneActions[z] / zaTotal; maxDiff = Math.max(maxDiff, d);
}
/* leave-one-match-out jackknife (64 refits of the port; cheap) */
const loo = pool.map((_, i) => fitXt(pool.filter((_, j) => j !== i)).values);
let meanSe = 0, maxHalf = 0;
for (let z = 0; z < ZONES; z++) {
  const mean = loo.reduce((s, v) => s + v[z], 0) / loo.length;
  const varr = loo.reduce((s, v) => s + (v[z] - mean) ** 2, 0) / loo.length;
  const se = Math.sqrt((loo.length - 1) * varr / loo.length);
  meanSe += se / ZONES; maxHalf = Math.max(maxHalf, 1.96 * se);
}
/* compare with bundled Karun Singh open grid (2017-18 PL) */
const openXt = JSON.parse(fs.readFileSync(path.join(repo, "tools/vaep/data/open_xt_12x8_v1.json"), "utf8"));
const openFlat = openXt.flat(); // 8 rows x 12 cols
const openFlip = openXt.slice().reverse().flat();
const mae = (a, b) => a.reduce((s, v, i) => s + Math.abs(v - b[i]), 0) / a.length;
/* holdout predictive check: zone value vs goal-within-10-actions (score label),
   grid fitted on train43 only; open grid as comparator */
const xtTrain = fitXt(every3Train);
function xtHoldout(gridValues) {
  const scores = [], y = [];
  for (const m of every3Test) {
    const lab = F.labels(m.actions);
    m.actions.forEach((a, i) => {
      if (!["pass", "carry", "shot"].includes(a.type)) return;
      scores.push(gridValues[zoneOf(a.startX, a.startY)]); y.push(lab.score[i]);
    });
  }
  return { n: scores.length, positives: y.reduce((s, v) => s + v, 0), auc: +auc(scores, y).toFixed(4) };
}
const xtReport = {
  fitAll: { actions: xtAll.actions, shots: xtAll.shotCount, xgShots: xtAll.xgShots,
    maxZone: +Math.max(...xtAll.values).toFixed(4), meanZone: +(xtAll.values.reduce((s, v) => s + v, 0) / ZONES).toFixed(4) },
  splitHalf: { weightedMeanAbsDiff: +wDiff.toFixed(5), maxZoneDiff: +maxDiff.toFixed(5) },
  jackknife: { refits: loo.length, meanZoneSe: +meanSe.toFixed(5), widest95HalfWidth: +maxHalf.toFixed(5) },
  vsOpenGrid: { pearson: +corr(xtAll.values, openFlat).toFixed(4), mae: +mae(xtAll.values, openFlat).toFixed(5),
    pearsonFlipped: +corr(xtAll.values, openFlip).toFixed(4), maeFlipped: +mae(xtAll.values, openFlip).toFixed(5),
    openMax: +Math.max(...openFlat).toFixed(4) },
  holdoutGoalWithin10: { fittedTrain43: xtHoldout(xtTrain.values),
    legacyTrain43: xtHoldout(fitXt(every3Train, true).values),
    openGrid: xtHoldout(openFlat), openGridFlipped: xtHoldout(openFlip) },
  legacyAll: (() => { const l = fitXt(pool, true); return {
    maxZone: +Math.max(...l.values).toFixed(4),
    meanZone: +(l.values.reduce((s, v) => s + v, 0) / ZONES).toFixed(4),
    minZone: +Math.min(...l.values).toFixed(4) }; })(),
  turnoversAll: xtAll.turnovers,
  gridRowMajor: xtAll.values.map(v => +v.toFixed(5)),
};
console.log("xT:", JSON.stringify(xtReport, null, 1));

const results = {
  provenance: "StatsBomb Open Data (statsbomb/open-data), FIFA World Cup 2018 comp 43 season 3, 64 matches, fetched 2026-12-22; Public Data User Agreement, personal research, attribution StatsBomb. Raw events not redistributed.",
  pool: { matches: pool.length, convertedActions: totalActions, goalActions: goals,
    minCoverage: +Math.min(...pool.map(m => m.conv.coverage)).toFixed(4) },
  adoption: { adopted: fitResult.adopted, counts: fitResult.counts, holdout: fitResult.holdout, reading: fitResult.reading },
  splitA, splitB, coefTable,
  fittedScore: fullScore.beta, fittedConcede: fullConcede.beta,
  seScore: fullScore.se, seConcede: fullConcede.se,
  sanity8658: { shipped: sanityShipped, fitted: sanityFitted },
  xt: xtReport,
};
fs.writeFileSync(outPath, JSON.stringify(results, null, 1));
console.log("wrote", outPath);
