/* Match history (audit-fixes-data #18, 4 Dec 2026): summaries, trends, opponent cards,
   vs-last-match deltas. Pure logic; localStorage is a stub. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const store = {};
const localStorageStub = {
  getItem: (k) => (k in store ? store[k] : null),
  setItem: (k, v) => { store[k] = String(v); },
};
const MatchHistory = new Function(
  "localStorage",
  fs.readFileSync(path.join(__dirname, "..", "js", "match-history.js"), "utf8") + "\nreturn MatchHistory;"
)(localStorageStub);

function ev(over) {
  return { type: "pass", x: 50, y: 32, t: 1000, team: "us", period: 1, minute: 10, player: "7", receiver: null, ...over };
}

function reset() { delete store["pitchcraft.match.history.v1"]; }

test("summary counts goals, shots, xG and thirds per side", () => {
  reset();
  const s = MatchHistory.summaryFrom([
    ev({ type: "shot", x: 90, xg: 0.25, minute: 20 }),
    ev({ type: "goal", x: 95, xg: 0.78, minute: 37 }),
    ev({ type: "shot", x: 80, xg: 0.56, minute: 68, team: "them" }),
    ev({ type: "pass", x: 10, minute: 5 }),
    ev({ type: "pass", x: 50, minute: 6, team: "them" }),
  ], "Rovers", "Press their left back", 1000);
  assert.equal(s.n, 5);
  assert.equal(s.goalsUs, 1);
  assert.equal(s.goalsThem, 0);
  assert.equal(s.shotsUs, 2);
  assert.equal(s.shotsThem, 1);
  assert.equal(s.xgUs, 1.03);
  assert.equal(s.xgThem, 0.56);
  assert.deepEqual(s.zonesUs, { defensive: 1, middle: 0, attacking: 2 });
  assert.deepEqual(s.zonesThem, { defensive: 0, middle: 1, attacking: 1 });
  assert.equal(s.opponent, "Rovers");
  assert.equal(s.note, "Press their left back");
});

test("archive stores the summary and an empty log archives nothing", () => {
  reset();
  const s = MatchHistory.archive([ev({ type: "shot", minute: 20 })], "Rovers", "note", 1000);
  assert.ok(s);
  assert.equal(MatchHistory.all().length, 1);
  assert.equal(MatchHistory.last().opponent, "Rovers");
  assert.equal(MatchHistory.archive([], "Rovers", "", 2000), null);
  assert.equal(MatchHistory.all().length, 1);
});

test("trend lists the same metric across matches, oldest first", () => {
  reset();
  MatchHistory.archive([ev({ type: "shot" }), ev({ type: "shot" })], "A", "", 1000);
  MatchHistory.archive([ev({ type: "shot" })], "B", "", 2000);
  assert.deepEqual(MatchHistory.trend("shotsUs"), [
    { at: 1000, opponent: "A", value: 2 },
    { at: 2000, opponent: "B", value: 1 },
  ]);
  assert.deepEqual(MatchHistory.trend("nonsense"), []);
});

test("opponent card reuses the latest scout note and the W/D/L record", () => {
  reset();
  MatchHistory.archive([ev({ type: "goal" }), ev({ type: "goal", team: "them" })], "Rovers", "first note", 1000);
  MatchHistory.archive([ev({ type: "goal" }), ev({ type: "goal" })], "Rovers", "second note", 2000);
  MatchHistory.archive([ev({ type: "goal", team: "them" })], "Others", "", 3000);
  const card = MatchHistory.opponentCard("rovers");
  assert.equal(card.matches, 2);
  assert.equal(card.wins, 1);
  assert.equal(card.draws, 1);
  assert.equal(card.losses, 0);
  assert.equal(card.lastResult, "W 2-0");
  assert.equal(card.latestNote, "second note");
  assert.equal(MatchHistory.opponentCard("Nobody"), null);
});

test("vsLast compares the new summary with the most recent archived one", () => {
  reset();
  MatchHistory.archive([ev({ type: "shot" }), ev({ type: "shot" })], "Rovers", "", 1000);
  const current = MatchHistory.summaryFrom(
    [ev({ type: "shot" }), ev({ type: "shot" }), ev({ type: "shot" }), ev({ type: "goal", xg: 0.5 })],
    "City", "", 2000
  );
  const lines = MatchHistory.vsLast(current);
  assert.equal(lines.length, 1);
  assert.match(lines[0], /vs last match \(Rovers\)/);
  assert.match(lines[0], /shots \(us\): 2 → 4 \(\+2\)/);
  assert.match(lines[0], /xG \(us\): 0\.00 → 0\.50 \(\+0\.50\)/);
  assert.match(lines[0], /goals \(us\): 0 → 1 \(\+1\)/);
  assert.deepEqual(MatchHistory.vsLast(current), lines);
  reset();
  assert.deepEqual(MatchHistory.vsLast(current), []);
});

test("a corrupt stored history reads as empty and never throws", () => {
  store["pitchcraft.match.history.v1"] = "not json {";
  assert.deepEqual(MatchHistory.all(), []);
  assert.equal(MatchHistory.last(), null);
  assert.deepEqual(MatchHistory.trend("shotsUs"), []);
  reset();
});
