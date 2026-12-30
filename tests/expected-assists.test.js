/* Expected assists tests (state-of-art lane C, 22 Dec 2026).
   Synthetic known-answer cases only, worked by hand; the Java mirror
   (ExpectedAssistsTest) asserts the same numbers.

   Fixture: 9 shots, total xG 1.95. Credited: Creator One -> 0.40 (goal)
   + 0.10, Creator Two -> 0.25, Creator Three -> 0.20; credited xA 0.95.
   Counted not zeroed: 1 shot no key pass (0.50 xG), 1 unresolved link
   (0.30), 1 linked shot without xG, 1 self-link + 1 cross-team link
   (0.20 anomaly xG), 1 duplicate shot id. Linkage coverage 5/8. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const src = fs.readFileSync(path.join(__dirname, "..", "js", "expected-assists.js"), "utf8");
const X = new Function(src + "\nreturn ExpectedAssists;")();
const approx = (a, e, tol, msg) => assert.ok(Math.abs(a - e) <= tol, `${msg}: ${a} vs ${e}`);

const pass = (id, team, player) => ({ id, type: "Pass", team, player });
const shot = (id, team, player, xg, keyPassId, outcome) =>
  ({ id, type: "Shot", team, player, xg, keyPassId, outcome: outcome || "" });

function fixture() {
  return [
    pass("p1", "A", "Creator One"), pass("p2", "A", "Creator One"),
    pass("p3", "A", "Creator Two"), pass("p4", "B", "Creator Three"),
    pass("p5", "A", "Shooter One"), pass("p6", "B", "Creator Three"),
    shot("s1", "A", "Shooter One", 0.40, "p1", "Goal"),
    shot("s2", "A", "Shooter Two", 0.10, "p2"),
    shot("s3", "A", "Shooter One", 0.25, "p3"),
    shot("s4", "A", "Shooter Two", 0.50, ""),
    shot("s5", "A", "Shooter One", 0.30, "missing"),
    shot("s6", "B", "Shooter Three", 0.20, "p4", "Goal"),
    shot("s7", "A", "Shooter One", 0.15, "p5"),
    shot("s8", "A", "Shooter Two", 0.05, "p6"),
    shot("s9", "A", "Shooter Two", null, "p1"),
    shot("s1", "A", "Shooter One", 0.40, "p1", "Goal"), // duplicate id
  ];
}
const line = (r, player) => r.players.find((p) => p.player === player);

test("xA credits the key passer with the shot's provider xG; xAG adds own xG", () => {
  const r = X.compute(fixture());
  assert.equal(r.valid, true);
  approx(r.totalXg, 1.95, 1e-9, "total xG");
  approx(r.creditedXa, 0.95, 1e-9, "credited xA");
  const c1 = line(r, "Creator One");
  assert.equal(c1.keyPasses, 2);
  assert.equal(c1.assists, 1);
  approx(c1.xa, 0.50, 1e-9, "Creator One xA"); // 0.40 + 0.10
  approx(c1.xag, 0.50, 1e-9, "Creator One xAG");
  // Interval: var = .4*.6 + .1*.9 = .33, sd .5745, .50 +/- 1.126 -> [0, 1.63]
  approx(c1.xaLow, 0, 1e-9, "xA low clamped");
  approx(c1.xaHigh, 1.63, 0.01, "xA high");
  const s1 = line(r, "Shooter One");
  assert.equal(s1.shots, 4);
  assert.equal(s1.goals, 1);
  approx(s1.xg, 1.10, 1e-9, "Shooter One xG"); // .40+.25+.30+.15
  approx(s1.xag, 1.10, 1e-9, "Shooter One xAG");
  assert.equal(r.players[0].player, "Shooter One"); // sorted by xAG
  approx(line(r, "Creator Two").xa, 0.25, 1e-9, "Creator Two xA");
  approx(line(r, "Creator Three").xa, 0.20, 1e-9, "Creator Three xA");
});

test("coverage buckets are counted, never zeroed or credited on a guess", () => {
  const r = X.compute(fixture());
  assert.equal(r.shots, 9);
  assert.equal(r.shotsWithXg, 8);
  assert.equal(r.shotsNoXg, 1);
  assert.equal(r.shotsWithKeyPassId, 8);
  assert.equal(r.resolved, 5);
  assert.equal(r.credited, 4);
  assert.equal(r.unresolved, 1);
  assert.equal(r.noKeyPass, 1);
  assert.equal(r.linkedNoXg, 1);
  assert.equal(r.selfLinked, 1);
  assert.equal(r.crossTeam, 1);
  assert.equal(r.duplicateIds, 1);
  approx(r.unassistedXg, 0.50, 1e-9, "unassisted xG");
  approx(r.unresolvedXg, 0.30, 1e-9, "unresolved xG");
  approx(r.anomalyXg, 0.20, 1e-9, "anomaly xG");
  approx(r.linkageCoverage, 0.625, 1e-9, "coverage 5/8");
  approx(r.assistedShare, 4 / 9, 1e-9, "assisted share");
  assert.equal(r.gradeLabel, "very low"); // n=4 credited
  // Every xG is accounted for exactly once.
  approx(r.creditedXa + r.unassistedXg + r.unresolvedXg + r.anomalyXg,
    r.totalXg, 1e-9, "xG partition");
  const a = r.teams.find((t) => t.team === "A");
  assert.equal(a.shots, 8);
  approx(a.xg, 1.75, 1e-9, "team A xG");
  approx(a.xa, 0.75, 1e-9, "team A xA");
  approx(a.xag, 2.50, 1e-9, "team A xAG (double-counts, labelled)");
  assert.match(X.headlineEn(r), /linkage coverage 63%/);
  assert.match(X.headlineDe(r), /Verknüpfungsabdeckung 63%/);
  assert.equal(X.guidedEn(r).length, 3);
  assert.match(X.guidedDe(r)[1], /Beweist nicht/);
  assert.match(X.csvRow(line(r, "Creator One")), /"Creator One","A",0,0\.00,2,0\.50,0\.50/);
});

test("raw StatsBomb shape computes without the normalized parser", () => {
  const raw = [
    { id: "p1", type: { id: 30, name: "Pass" }, team: { name: "A" },
      player: { name: "Creator One" }, pass: { shot_assist: true } },
    { id: "s1", type: { id: 16, name: "Shot" }, team: { name: "A" },
      player: { name: "Shooter One" },
      shot: { statsbomb_xg: 0.4, key_pass_id: "p1", outcome: { name: "Goal" } } },
  ];
  const r = X.compute(raw);
  assert.equal(r.valid, true);
  approx(line(r, "Creator One").xa, 0.4, 1e-9, "raw xA");
  assert.equal(line(r, "Creator One").assists, 1);
});

test("absent linkage is a refusal in EN and DE, shots counted not zeroed", () => {
  const noLink = X.compute([shot("s1", "A", "Shooter One", 0.4, "", "Goal"),
    shot("s2", "A", "Shooter Two", 0.1, "")]);
  assert.equal(noLink.valid, false);
  assert.equal(noLink.shots, 2);
  approx(noLink.totalXg, 0.5, 1e-9, "counted xG");
  assert.deepEqual(noLink.players, []);
  assert.match(noLink.reasonEn, /none of the 2 shots records a key-pass link/);
  assert.match(noLink.reasonDe, /keiner der 2 Schüsse/);
  assert.match(X.guidedEn(noLink)[1], /does not prove nobody created/);
});

test("trimmed-sample shape: ids present, key passes cut, nothing credited", () => {
  // Mirrors the bundled France-Croatia sample: 16/23 shots carry
  // key_pass_id, 0 resolve because the passes were trimmed out.
  const trimmed = X.compute([shot("s1", "A", "Shooter One", 0.4, "cut-1"),
    shot("s2", "A", "Shooter Two", 0.1, "cut-2"), shot("s3", "B", "Shooter Three", 0.2, "")]);
  assert.equal(trimmed.valid, false);
  assert.equal(trimmed.unresolved, 2);
  approx(trimmed.unresolvedXg, 0.5, 1e-9, "unattributed xG");
  assert.match(trimmed.reasonEn, /none resolves in this file/);
  assert.match(trimmed.reasonDe, /keine löst sich in dieser Datei auf/);
});

test("empty and xG-less linkage refuse; malformed input never throws", () => {
  assert.equal(X.compute([]).valid, false);
  assert.equal(X.compute(null).valid, false);
  assert.equal(X.compute([null, 42, "x", {}]).valid, false);
  const noXg = X.compute([pass("p1", "A", "Creator One"),
    shot("s1", "A", "Shooter One", null, "p1")]);
  assert.equal(noXg.valid, false);
  assert.equal(noXg.resolved, 1);
  assert.match(noXg.reasonEn, /none of their shots carries provider xG/);
});

test("unusable provider xG counts as unknown, never clamped (Java mirror)", () => {
  const r = X.compute([
    pass("p1", "A", "Creator One"), pass("p2", "A", "Creator One"),
    pass("p3", "A", "Creator One"), pass("p4", "A", "Creator One"),
    shot("s1", "A", "Shooter One", 1.5, "p1", "Goal"),
    shot("s2", "A", "Shooter One", -0.2, "p2"),
    shot("s3", "A", "Shooter One", NaN, "p3"),
    shot("s4", "A", "Shooter One", 0.25, "p4"),
    shot("s5", "A", "Shooter One", 0, ""),
  ]);
  assert.equal(r.valid, true);
  assert.equal(r.invalidXg, 3);
  assert.equal(r.shotsWithXg, 2); // 0.25 + recorded 0.00, both usable
  assert.equal(r.shotsNoXg, 3);
  assert.equal(r.linkedNoXg, 3);
  assert.equal(r.credited, 1);
  approx(r.totalXg, 0.25, 1e-9, "only usable xG enters the total");
  approx(r.creditedXa, 0.25, 1e-9, "1.5 never credits a clamped 1.00");
  assert.match(X.headlineEn(r), /3 shot\(s\) carried unusable provider xG/);
  assert.match(X.headlineDe(r), /3 Schuss\/Schüsse trugen unverwertbares Anbieter-xG/);
  assert.match(X.guidedEn(r)[0], /never clamped/);
  assert.match(X.guidedDe(r)[0], /nie geklemmt/);
  // All-invalid linkage refuses and states the count in both languages.
  const bad = X.compute([pass("p1", "A", "Creator One"),
    shot("s1", "A", "Shooter One", 1.5, "p1")]);
  assert.equal(bad.valid, false);
  assert.equal(bad.invalidXg, 1);
  approx(bad.totalXg, 0, 1e-9, "invalid xG is not a total");
  assert.match(bad.reasonEn, /never clamped to 0 or 1/);
  assert.match(bad.reasonDe, /nie auf 0 oder 1 geklemmt/);
  // Raw StatsBomb shape: statsbomb_xg outside [0,1] is invalid too.
  const raw = X.compute([
    { id: "p1", type: { name: "Pass" }, team: { name: "A" },
      player: { name: "Creator One" } },
    { id: "s1", type: { name: "Shot" }, team: { name: "A" },
      player: { name: "Shooter One" },
      shot: { statsbomb_xg: "0.40", key_pass_id: "p1",
        outcome: { name: "Goal" } } },
  ]);
  assert.equal(raw.valid, false);
  assert.equal(raw.invalidXg, 1);
});
