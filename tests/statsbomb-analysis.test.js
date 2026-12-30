/* StatsBomb deeper-analysis tests (Dec 3 2026, Lane 6). Unit scope: the Lane 6
   analysis functions in js/statsbomb.js only — no network, no DOM, no device.
   Mirrors StatsBombAnalysisTest.java; keep the two in step. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const SB = new Function(
  fs.readFileSync(path.join(__dirname, "..", "js", "statsbomb.js"), "utf8") + "\nreturn StatsBomb;"
)();

// Normalized events, in match order — the same fixture as StatsBombAnalysisTest.java.
const RAW = [
  { id: "p1", index: 1, period: 1, minute: 1, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 40, endX: 80, endY: 42, outcome: "" },
  { id: "r1", index: 2, period: 1, minute: 1, second: 1, type: "Ball Receipt*", team: "France", player: "Antoine Griezmann", x: 80, y: 42 },
  { id: "p2", index: 3, period: 1, minute: 5, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 30, y: 20, endX: 32, endY: 22, outcome: "Incomplete" },
  { id: "p3", index: 4, period: 1, minute: 10, second: 0, type: "Pass", team: "France", player: "Antoine Griezmann", x: 70, y: 30, endX: 90, endY: 35, outcome: "" },
  { id: "r2", index: 5, period: 1, minute: 10, second: 1, type: "Ball Receipt*", team: "France", player: "Kylian Mbappé", x: 90, y: 35 },
  { id: "p4", index: 6, period: 1, minute: 12, second: 0, type: "Pass", team: "France", player: "N'Golo Kanté", x: 50, y: 40, endX: 55, endY: 42, outcome: "" },
  { id: "r3", index: 7, period: 1, minute: 12, second: 1, type: "Ball Receipt*", team: "France", player: "Paul Pogba", x: 55, y: 42 },
  { id: "p5", index: 8, period: 1, minute: 15, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 85, y: 38, endX: 100, endY: 40, outcome: "" },
  { id: "r4", index: 9, period: 1, minute: 15, second: 1, type: "Ball Receipt*", team: "France", player: "Antoine Griezmann", x: 100, y: 40 },
  { id: "c1", index: 10, period: 1, minute: 18, second: 0, type: "Carry", team: "France", player: "Kylian Mbappé", x: 90, y: 30, endX: 105, endY: 35 },
  { id: "s1", index: 11, period: 1, minute: 20, second: 0, type: "Shot", team: "France", player: "Antoine Griezmann", x: 105, y: 40, endX: 120, endY: 40, outcome: "Goal", xg: 0.25, bodyPart: "Head" },
  { id: "s2", index: 12, period: 1, minute: 25, second: 0, type: "Shot", team: "France", player: "Kylian Mbappé", x: 100, y: 30, endX: 120, endY: 35, outcome: "Saved", xg: 0.10, bodyPart: "Right Foot" },
  { id: "s3", index: 13, period: 1, minute: 28, second: 0, type: "Shot", team: "France", player: "Paul Pogba", x: 95, y: 50, endX: 120, endY: 45, outcome: "Off T", xg: 0.05, bodyPart: "Left Foot" },
  { id: "s4", index: 14, period: 1, minute: 30, second: 0, type: "Shot", team: "France", player: "Olivier Giroud", x: 100, y: 65, endX: 120, endY: 55, outcome: "Blocked", xg: 0.03, bodyPart: "Right Foot" },
  { id: "pr1", index: 15, period: 1, minute: 30, second: 0, type: "Pressure", team: "France", player: "N'Golo Kanté", x: 45, y: 40 },
  { id: "pm1", index: 16, period: 1, minute: 30, second: 2, type: "Pass", team: "Croatia", player: "Luka Modric", x: 45, y: 40, endX: 40, endY: 45, outcome: "Incomplete" },
  { id: "pr2", index: 17, period: 1, minute: 50, second: 0, type: "Pressure", team: "France", player: "Paul Pogba", x: 60, y: 40 },
  { id: "pr2p", index: 18, period: 1, minute: 50, second: 2, type: "Pass", team: "Croatia", player: "Ivan Rakitic", x: 60, y: 40, endX: 70, endY: 38, outcome: "" },
  { id: "d1", index: 19, period: 1, minute: 55, second: 0, type: "Duel", team: "France", player: "N'Golo Kanté", x: 40, y: 40 },
  { id: "br1", index: 20, period: 1, minute: 58, second: 0, type: "Ball Recovery", team: "France", player: "N'Golo Kanté", x: 55, y: 45 },
  { id: "cl1", index: 21, period: 1, minute: 60, second: 0, type: "Clearance", team: "France", player: "Raphael Varane", x: 20, y: 40 },
  { id: "i1", index: 22, period: 1, minute: 62, second: 0, type: "Interception", team: "France", player: "Paul Pogba", x: 65, y: 35 },
  { id: "f1", index: 23, period: 1, minute: 65, second: 0, type: "Foul Committed", team: "France", player: "Blaise Matuidi", x: 70, y: 50 },
  { id: "pm2", index: 24, period: 1, minute: 10, second: 0, type: "Pass", team: "Croatia", player: "Luka Modric", x: 40, y: 45, endX: 35, endY: 50, outcome: "" },
  // Set-piece events: a corner that produces a shot, a free kick and a throw-in that do not.
  { id: "sp1", index: 25, period: 1, minute: 35, second: 0, type: "Pass", team: "France", player: "Antoine Griezmann", x: 120, y: 0, endX: 105, endY: 40, outcome: "", playPattern: "From Corner" },
  { id: "sp2", index: 26, period: 1, minute: 35, second: 0, type: "Shot", team: "France", player: "Olivier Giroud", x: 108, y: 40, endX: 120, endY: 40, outcome: "Saved", xg: 0.12, bodyPart: "Head", playPattern: "From Corner" },
  { id: "sp3", index: 27, period: 1, minute: 70, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 60, endX: 55, endY: 55, outcome: "", playPattern: "From Free Kick" },
  { id: "sp4", index: 28, period: 1, minute: 75, second: 0, type: "Pass", team: "France", player: "N'Golo Kanté", x: 80, y: 70, endX: 85, endY: 65, outcome: "", playPattern: "From Throw In" },
];
const events = SB.parseEvents(RAW).events;

test("progressive passes are the ten-yard ones, top passer first", () => {
  const prog = SB.progressivePasses(events, "France");
  assert.equal(prog.length, 3);
  const top = SB.topProgressivePassers(events, "France", 5);
  assert.equal(top[0].player, "Paul Pogba");
  assert.equal(top[0].count, 2);
  assert.equal(top[1].player, "Antoine Griezmann");
});

test("carries measure distance and progression", () => {
  const carries = SB.carries(events, "France");
  assert.equal(carries.length, 1);
  assert.equal(carries[0].player, "Kylian Mbappé");
  assert.ok(Math.abs(carries[0].distance - 15.81) < 0.01);
  assert.equal(carries[0].progressive, true);
});

test("pressing triggers separate forced errors from played through", () => {
  assert.equal(SB.pressures(events, "France").length, 2);
  const triggers = SB.pressingTriggers(events, "France");
  assert.equal(triggers.length, 2);
  assert.equal(triggers[0].pressurePlayer, "N'Golo Kanté");
  assert.equal(triggers[0].pressedPlayer, "Luka Modric");
  assert.equal(triggers[0].outcome, "forced error");
  assert.equal(triggers[0].eventId, "pm1");
  assert.equal(triggers[1].outcome, "played through");
  assert.match(SB.pressingReading(triggers, 2, "France"), /2 presses met the ball/);
  assert.match(SB.pressingReading(triggers, 2, "France"), /1 forced an error/);
  assert.match(
    SB.pressingReading(SB.pressingTriggers(events, "Croatia"), 0, "Croatia"),
    /no press met the ball/
  );
});

test("pressing heat covers only pressure events", () => {
  const heat = SB.pressingHeat(events, "France");
  assert.equal(heat.length, 24);
  assert.equal(heat.reduce((sum, c) => sum + c.count, 0), 2);
});

test("pass network links passer to receiver by receipt", () => {
  const network = SB.passNetwork(events, "France");
  assert.equal(network.nodes.length, 3);
  assert.equal(network.edges.length, 3);
  assert.equal(network.edges[0].from, "Paul Pogba");
  assert.equal(network.edges[0].to, "Antoine Griezmann");
  assert.equal(network.edges[0].count, 2);
  const pogba = network.nodes.find((n) => n.player === "Paul Pogba");
  assert.equal(pogba.passes, 4);
  assert.ok(Math.abs(pogba.x - 58.75) < 0.01);
  assert.match(network.reading(), /Paul Pogba → Antoine Griezmann 2 times/);
  assert.match(network.reading(), /lower bound/);
  const croatia = SB.passNetwork(events, "Croatia");
  assert.equal(croatia.edges.length, 0);
  assert.match(croatia.reading(), /No completed pass link/);
});

test("xg context reads each shot in plain language", () => {
  const shots = SB.xgContext(events, "France");
  assert.equal(shots.length, 5);
  const header = shots[0];
  assert.equal(header.player, "Antoine Griezmann");
  assert.equal(header.xg, 0.25);
  assert.ok(Math.abs(header.distanceYards - 15) < 0.01);
  assert.equal(header.central, true);
  assert.equal(header.goal, true);
  assert.match(header.reading, /Head from 15 yards, central/);
  assert.match(header.reading, /0.25 xG/);
  assert.match(header.reading, /once in 4 tries/);
  assert.match(header.reading, /After a Kylian Mbappé carry/);
  assert.match(header.reading, /And it went in/);
  const wide = shots[3];
  assert.equal(wide.central, false);
  assert.match(wide.reading, /wide/);
  assert.match(wide.reading, /once in 33 tries/);
});

test("goal angle is widest close and central", () => {
  assert.ok(SB.goalAngle(105, 40) > SB.goalAngle(60, 40));
  assert.ok(Math.abs(SB.goalAngle(105, 40) - 29.86) < 0.1);
});

test("team xg reading totals shots and goals", () => {
  assert.match(SB.teamXgReading(events, "France"), /0.55 xG from 5 shots/);
  assert.match(SB.teamXgReading(events, "France"), /one goal's worth/);
  assert.match(SB.teamXgReading(events, "France"), /scored 1/);
  assert.match(SB.teamXgReading(events, "Croatia"), /no shots/);
});

test("empty and null inputs stay safe", () => {
  assert.deepEqual(SB.progressivePasses(null, "France"), []);
  assert.deepEqual(SB.carries(null, "France"), []);
  assert.deepEqual(SB.pressingTriggers(null, "France"), []);
  assert.deepEqual(SB.xgContext(null, "France"), []);
  assert.equal(SB.passNetwork(null, "France").edges.length, 0);
});

/* ---- Deepening 2 (Dec 3 2026): direction/lanes, line height, tempo, set pieces, scenarios. ---- */

test("pass direction and lanes split by origin lane and direction", () => {
  const split = SB.passDirectionAndLanes(events, "France");
  const lane = (name) => split.byLane.find((l) => l.lane === name);
  assert.equal(lane("left").passes, 2);
  assert.equal(lane("left").complete, 1);
  assert.equal(lane("centre").passes, 4);
  assert.equal(lane("centre").complete, 4);
  assert.equal(lane("right").passes, 2);
  assert.equal(lane("right").complete, 2);
  const dir = (name) => split.byDirection.find((d) => d.direction === name);
  assert.equal(dir("forward").passes, 5);
  assert.equal(dir("forward").complete, 5);
  assert.equal(dir("backward").passes, 2);
  assert.equal(dir("lateral").passes, 1);
  assert.equal(dir("lateral").complete, 0);
  assert.match(split.reading(), /centre \(4 of 8/);
  assert.match(split.reading(), /5 of 8 went forward/);
  assert.deepEqual(SB.passDirectionAndLanes(null, "France").byLane.map((l) => l.passes), [0, 0, 0]);
});

test("defensive line height reads the mean x of defensive actions", () => {
  const line = SB.defensiveLineHeight(events, "France");
  assert.equal(line.count, 5);
  assert.ok(Math.abs(line.meanX - 50) < 0.01);
  assert.equal(line.highestX, 70);
  assert.equal(line.byPeriod.length, 1);
  assert.equal(line.byPeriod[0].count, 5);
  assert.match(line.reading(), /middle third/);
  assert.match(line.reading(), /averaged 50 yards/);
  const croatia = SB.defensiveLineHeight(events, "Croatia");
  assert.equal(croatia.count, 0);
  assert.match(croatia.reading(), /too few to read a line/);
});

test("tempo by block counts events and passes per fifteen minutes", () => {
  const tempo = SB.tempoByBlock(events, "France");
  assert.equal(tempo.blocks[0].events, 9);
  assert.equal(tempo.blocks[0].passes, 5);
  assert.equal(tempo.blocks[0].completePasses, 4);
  assert.equal(tempo.blocks[1].events, 6);
  assert.equal(tempo.blocks[1].passes, 0);
  assert.equal(tempo.blocks[2].events, 2);
  assert.equal(tempo.blocks[2].passes, 1);
  assert.equal(tempo.blocks[3].events, 4);
  assert.equal(tempo.blocks[4].events, 4);
  assert.equal(tempo.blocks[4].passes, 2);
  assert.equal(tempo.blocks[5].events, 0);
  assert.equal(tempo.unknownMinute, 0);
  assert.equal(tempo.busiest, 0);
  assert.equal(tempo.quietest, 2);
  assert.match(tempo.reading(), /busiest in 0–15 \(9 events, 5 passes\)/);
  assert.match(tempo.reading(), /quietest in 30–45 \(2 events\)/);
});

test("set-piece groups count shots and xg per play pattern", () => {
  const groups = SB.setPieceGroups(events, "France");
  assert.equal(groups.length, 3);
  assert.equal(groups[0].pattern, "From Corner");
  assert.equal(groups[0].events, 2);
  assert.equal(groups[0].shots, 1);
  assert.ok(Math.abs(groups[0].xg - 0.12) < 0.001);
  assert.equal(groups[0].goals, 0);
  assert.deepEqual(groups[0].minutes, [35, 35]);
  assert.deepEqual(groups[0].shotMinutes, [35]);
  assert.match(groups[0].reading, /From Corner — 2 events, 1 shot, 0.12 xG, 0 goals/);
  assert.equal(groups[1].pattern, "From Free Kick");
  assert.equal(groups[1].shots, 0);
  assert.deepEqual(SB.setPieceGroups(events, "Croatia"), []);
  assert.deepEqual(SB.setPieceGroups(null, "France"), []);
});

test("scenarios are data-backed decisions in DecisionEngine shape", () => {
  const scenarios = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  // 3 from deepening 2 (shot, line, carry) + tempo and pressing from deepening 3
  // + progressive-pass leader and pass direction from deepening 4 (Pogba leads 2-1,
  // 5 of 8 passes go forward); the lane stays below its 60% threshold on this
  // fixture (4 of 8 through the centre), and France scored what it created
  // (0.55 xG, 1 goal), so no finishing scenario.
  assert.equal(scenarios.length, 7);
  for (const s of scenarios) {
    assert.match(s.id, /^sb:france-v-croatia-2018:/);
    assert.equal(s.options.length, 3);
    assert.equal(s.options.filter((o) => o.v === "strong").length, 1);
    assert.equal(s.options[0].v, "strong");
    assert.equal(s.cues.length, 3);
    assert.equal(s.sources.length, 1);
    assert.ok(s.judgment.length > 0);
    assert.ok(s.check.length > 0);
    assert.ok(s.setup.length > 0 && s.question.length > 0);
  }
  const shot = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:shot-france-20");
  assert.ok(shot);
  assert.match(shot.options[0].t, /once in 4 tries/);
  assert.match(shot.options[0].why, /0.25 xG/);
  assert.match(shot.check, /0.25 xG/);
  const line = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:line-france-60");
  assert.ok(line);
  assert.match(line.options[0].t, /In the middle third — 50 yards out on average/);
  // The two distractors are the two bands that are not the true one — never the same text twice.
  assert.notEqual(line.options[1].t, line.options[2].t);
  assert.match(line.options[1].t, /Deep/);
  assert.match(line.options[2].t, /High/);
  const carry = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:carry-18");
  assert.ok(carry);
  assert.match(carry.options[0].t, /Progressive/);
  assert.match(carry.setup, /15.8/);
});

test("scenarios say so when no carry was progressive", () => {
  const noCarry = events.filter((e) => e.type !== "Carry");
  const scenarios = SB.scenarios(noCarry, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const carry = scenarios.find((s) => s.id.startsWith("sb:france-v-croatia-2018:carry-none"));
  assert.ok(carry);
  assert.match(carry.options[0].t, /Nobody progressed the ball by carrying/);
  assert.equal(carry.options.filter((o) => o.v === "strong").length, 1);
});

test("scenarios include a set-piece scenario once a pattern has two shots", () => {
  const extra = [
    { id: "sp5", index: 29, period: 1, minute: 36, second: 0, type: "Shot", team: "France", player: "Paul Pogba", x: 110, y: 35, endX: 120, endY: 40, outcome: "Off T", xg: 0.05, bodyPart: "Right Foot", playPattern: "From Corner" },
  ];
  const withTwo = SB.parseEvents([...RAW, ...extra]).events;
  const scenarios = SB.scenarios(withTwo, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const setPiece = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:setpiece-france-from-corner-35");
  assert.ok(setPiece);
  assert.match(setPiece.options[0].t, /2 shots, 0 goals, 0.17 xG/);
  assert.match(setPiece.check, /35', 36'/);
  assert.match(setPiece.setup, /Shot minutes: 35', 36'/);
});

// ---- Deepening 3 (2026-12-03): tempo, lanes and pressing become scenarios too. ----

test("tempo scenario fires on a real swing, not on a flat file", () => {
  const scenarios = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const tempo = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:tempo-france-0");
  assert.ok(tempo);
  assert.match(tempo.options[0].t, /Busiest in 0–15 \(9 events\), quietest in 30–45 \(2\)/);
  assert.match(tempo.check, /busiest 0–15 \(9 events\), quietest 30–45 \(2 events\)/);
  // Croatia has no swing (2 events in its busiest band) — no tempo scenario for them.
  assert.equal(scenarios.filter((s) => s.id.includes(":tempo-croatia")).length, 0);
  // A file with one busy band and nothing to compare it to says nothing about rhythm.
  const flat = SB.parseEvents(RAW.filter((e) => e.minute <= 15)).events;
  const flatScenarios = SB.scenarios(flat, "France", "Croatia", "France v Croatia 2018", "test fixture");
  assert.equal(flatScenarios.filter((s) => s.id.includes(":tempo-")).length, 0);
});

test("lane scenario fires when one lane carries 60%+ of 8+ passes", () => {
  const laneRaw = [];
  for (let i = 0; i < 7; i++) {
    laneRaw.push({ id: `lc${i}`, index: i + 1, period: 1, minute: i + 1, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 40, endX: 80, endY: 42, outcome: "" });
  }
  laneRaw.push({ id: "ll1", index: 8, period: 1, minute: 8, second: 0, type: "Pass", team: "France", player: "N'Golo Kanté", x: 30, y: 10, endX: 50, endY: 12, outcome: "" });
  laneRaw.push({ id: "ll2", index: 9, period: 1, minute: 9, second: 0, type: "Pass", team: "France", player: "N'Golo Kanté", x: 30, y: 12, endX: 50, endY: 14, outcome: "" });
  laneRaw.push({ id: "lr1", index: 10, period: 1, minute: 10, second: 0, type: "Pass", team: "France", player: "Antoine Griezmann", x: 60, y: 70, endX: 80, endY: 68, outcome: "" });
  const laneEvents = SB.parseEvents(laneRaw).events;
  const scenarios = SB.scenarios(laneEvents, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const lane = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:lanes-france-centre");
  assert.ok(lane);
  assert.match(lane.options[0].t, /70% through the centre — 7 of 10 passes/);
  assert.match(lane.options[1].t, /Most through the left/);
  // And the shared fixture stays below the threshold: 4 of 8 through the centre is 50%.
  const fixture = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  assert.equal(fixture.filter((s) => s.id.includes(":lanes-")).length, 0);
});

test("press scenario reads the first press that met the ball", () => {
  const scenarios = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const press = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:press-france-30");
  assert.ok(press);
  assert.match(press.options[0].t, /Forced an error/);
  assert.match(press.setup, /pressed 2 times in this file; 2 presses met the ball, 1 forced an error/);
  assert.match(press.check, /Kanté on Luka Modric, 30'/);
  // No Pressure events for Croatia — no press scenario for them.
  assert.equal(scenarios.filter((s) => s.id.includes(":press-croatia")).length, 0);
});

// ---- Deepening 4 (2026-12-04): pluralization, three new scenario kinds, length cues. ----

test("counts read singular when they are one (deepening 4 plural fix)", () => {
  // Tempo: busiest band 6 events with 1 pass, quietest band 1 event.
  const tempoRaw = [];
  for (let i = 0; i < 5; i++) {
    tempoRaw.push({ id: `t${i}`, index: i + 1, period: 1, minute: i + 1, second: 0, type: "Shot", team: "France", player: "Antoine Griezmann", x: 100, y: 40, endX: 120, endY: 40, outcome: "Saved", xg: 0.05 });
  }
  tempoRaw.push({ id: "t5", index: 6, period: 1, minute: 6, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 40, endX: 80, endY: 42, outcome: "" });
  tempoRaw.push({ id: "t6", index: 7, period: 1, minute: 31, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 40, endX: 80, endY: 42, outcome: "" });
  const tempoEvents = SB.parseEvents(tempoRaw).events;
  assert.match(SB.tempoByBlock(tempoEvents, "France").reading(), /busiest in 0–15 \(6 events, 1 pass\)/);
  assert.match(SB.tempoByBlock(tempoEvents, "France").reading(), /quietest in 30–45 \(1 event\)/);
  assert.doesNotMatch(SB.tempoByBlock(tempoEvents, "France").reading(), /1 events/);
  assert.doesNotMatch(SB.tempoByBlock(tempoEvents, "France").reading(), /1 passes/);
  // Set-piece group with a single event.
  const corner = SB.parseEvents([
    { id: "c1", index: 1, period: 1, minute: 35, second: 0, type: "Pass", team: "France", player: "Antoine Griezmann", x: 120, y: 0, endX: 105, endY: 40, outcome: "", playPattern: "From Corner" },
  ]).events;
  assert.match(SB.setPieceGroups(corner, "France")[0].reading, /From Corner — 1 event, 0 shots/);
  // One defensive action only.
  const oneAction = SB.parseEvents([
    { id: "d1", index: 1, period: 1, minute: 10, second: 0, type: "Duel", team: "France", player: "N'Golo Kanté", x: 40, y: 40 },
  ]).events;
  assert.match(SB.defensiveLineHeight(oneAction, "France").reading(), /only 1 defensive action in this file/);
  // No forced errors at all: "0 forced errors", never "0 forced an error".
  assert.match(
    SB.pressingReading([{ outcome: "played through" }], 1, "France"),
    /pressed 1 time; 1 press met the ball, and 0 forced errors/
  );
  // A shot from one yard out: "1 yard", never "1 yards".
  const tapIn = SB.parseEvents([
    { id: "s1", index: 1, period: 1, minute: 10, second: 0, type: "Shot", team: "France", player: "Olivier Giroud", x: 119, y: 40, endX: 120, endY: 40, outcome: "Goal", xg: 0.9, bodyPart: "Right Foot" },
  ]).events;
  assert.match(SB.xgContext(tapIn, "France")[0].reading, /from 1 yard, central/);
});

test("top progressive carriers and top pressers mirror the Java analysis", () => {
  const carriers = SB.topProgressiveCarriers(events, "France", 5);
  assert.equal(carriers.length, 1);
  assert.equal(carriers[0].player, "Kylian Mbappé");
  assert.equal(carriers[0].count, 1);
  const pressers = SB.topPressers(events, "France", 5);
  assert.equal(pressers.length, 2);
  assert.equal(pressers[0].count, 1);
  assert.deepEqual(SB.topPressers(events, "Croatia", 5), []);
  assert.deepEqual(SB.topProgressiveCarriers(null, "France"), []);
  assert.deepEqual(SB.topPressers(null, "France"), []);
});

test("progressive-pass leader scenario needs a clear leader", () => {
  const scenarios = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const prog = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:progpass-france-paul-pogba");
  assert.ok(prog);
  assert.match(prog.options[0].t, /Paul Pogba — 2 progressive passes/);
  assert.match(prog.options[1].t, /Antoine Griezmann — 1 progressive pass/);
  assert.match(prog.check, /Pogba, 2 of 3 progressive passes/);
  // A tie at the top names no leader: one progressive pass each.
  const tieRaw = [
    { id: "a1", index: 1, period: 1, minute: 1, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 40, endX: 80, endY: 42, outcome: "" },
    { id: "a2", index: 2, period: 1, minute: 2, second: 0, type: "Pass", team: "France", player: "Antoine Griezmann", x: 70, y: 30, endX: 90, endY: 35, outcome: "" },
  ];
  const tie = SB.scenarios(SB.parseEvents(tieRaw).events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  assert.equal(tie.filter((s) => s.id.includes(":progpass-")).length, 0);
});

test("finishing scenario fires on a real gap between chances and goals", () => {
  const overRaw = [];
  const overXg = [0.25, 0.25, 0, 0, 0];
  for (let i = 0; i < 5; i++) {
    overRaw.push({ id: `o${i}`, index: i + 1, period: 1, minute: (i + 1) * 10, second: 0, type: "Shot", team: "France", player: "Antoine Griezmann", x: 105, y: 40, endX: 120, endY: 40, outcome: i < 3 ? "Goal" : "Saved", xg: overXg[i], bodyPart: "Head" });
  }
  const over = SB.scenarios(SB.parseEvents(overRaw).events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const finish = over.find((s) => s.id === "sb:france-v-croatia-2018:xggoals-france");
  assert.ok(finish);
  assert.match(finish.options[0].t, /About one goal's worth of chances — and scored 3/);
  assert.match(finish.options[1].t, /About 3 goals' worth of chances — and scored 3/);
  assert.match(finish.check, /0.50 xG from 5 shots, 3 goals/);
  // Underperformance reads the other way.
  const underRaw = [];
  const underXg = [0.5, 0.5, 0.5, 0.25, 0.25];
  for (let i = 0; i < 5; i++) {
    underRaw.push({ id: `u${i}`, index: i + 1, period: 1, minute: (i + 1) * 10, second: 0, type: "Shot", team: "France", player: "Antoine Griezmann", x: 105, y: 40, endX: 120, endY: 40, outcome: "Saved", xg: underXg[i], bodyPart: "Head" });
  }
  const under = SB.scenarios(SB.parseEvents(underRaw).events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const below = under.find((s) => s.id === "sb:france-v-croatia-2018:xggoals-france");
  assert.ok(below);
  assert.match(below.options[0].t, /About 2 goals' worth of chances — and scored 0/);
  assert.match(below.options[2].t, /Above their chances/);
  // The shared fixture scored what it created (0.55 xG, 1 goal) — no finishing scenario.
  const fixture = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  assert.equal(fixture.filter((s) => s.id.includes(":xggoals-")).length, 0);
});

test("pass-direction scenario fires on a real majority, not a balance", () => {
  const scenarios = SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture");
  const dir = scenarios.find((s) => s.id === "sb:france-v-croatia-2018:direction-france-forward");
  assert.ok(dir);
  assert.match(dir.options[0].t, /Mostly forwards — 5 of 8 passes/);
  assert.match(dir.check, /2 backwards, 5 forwards, 1 sideways/);
  // Croatia has one located pass on the fixture — below the 8-pass floor.
  assert.equal(scenarios.filter((s) => s.id.includes(":direction-croatia")).length, 0);
});

/* The bundled sample, end to end: 12 scenarios, and the honest absences. */
const SAMPLE_PATH = path.join(__dirname, "..", "android", "app", "src", "main", "assets", "statsbomb", "sample-france-croatia-2018-final.json");
const SAMPLE = require(SAMPLE_PATH);
const SAMPLE_PARSED = SB.parseMatchFile(SAMPLE);
const SAMPLE_SCENARIOS = SB.scenarios(
  SAMPLE_PARSED.events, SAMPLE_PARSED.match.home_team, SAMPLE_PARSED.match.away_team,
  "France v Croatia, 2018 World Cup final", "78 of 2,978 events");

test("the bundled sample yields twelve scenarios", () => {
  assert.equal(SAMPLE_PARSED.events.length, 78);
  assert.equal(SAMPLE_SCENARIOS.length, 12);
  const ids = SAMPLE_SCENARIOS.map((s) => s.id).sort();
  assert.deepEqual(ids, [
    "sb:france-v-croatia-2018:carry-none-0",
    "sb:france-v-croatia-2018:direction-croatia-backward",
    "sb:france-v-croatia-2018:line-france-8",
    "sb:france-v-croatia-2018:progpass-france-samuel-yves-umtiti",
    "sb:france-v-croatia-2018:setpiece-croatia-from-corner-45",
    "sb:france-v-croatia-2018:setpiece-croatia-from-free-kick-20",
    "sb:france-v-croatia-2018:setpiece-france-from-throw-in-1",
    "sb:france-v-croatia-2018:shot-croatia-68",
    "sb:france-v-croatia-2018:shot-france-37",
    "sb:france-v-croatia-2018:tempo-france-0",
    "sb:france-v-croatia-2018:xggoals-croatia",
    "sb:france-v-croatia-2018:xggoals-france",
  ]);
  // The tempo wart is gone: the quiet band has 1 event, and it reads "1 event".
  const tempo = SAMPLE_SCENARIOS.find((s) => s.id.endsWith(":tempo-france-0"));
  assert.match(tempo.setup, /quietest in 30–45 \(1 event\)/);
  assert.match(tempo.check, /quietest 30–45 \(1 event\)/);
  // The new readings name the numbers they stand on.
  const prog = SAMPLE_SCENARIOS.find((s) => s.id.includes(":progpass-"));
  assert.match(prog.options[0].t, /Samuel Yves Umtiti — 2 progressive passes/);
  const dir = SAMPLE_SCENARIOS.find((s) => s.id.includes(":direction-"));
  assert.match(dir.options[0].t, /Mostly backwards — 11 of 19 passes/);
  const xgF = SAMPLE_SCENARIOS.find((s) => s.id.endsWith(":xggoals-france"));
  assert.match(xgF.options[0].t, /About one goal's worth of chances — and scored 3/);
});

test("the sample honestly supports no lane, press, Croatia tempo/line, Croatia leader or France direction scenario", () => {
  const ids = SAMPLE_SCENARIOS.map((s) => s.id);
  assert.equal(ids.filter((id) => id.includes(":lanes-")).length, 0,
    "best lanes 45% (France) and 53% (Croatia), both under the 60% rule");
  assert.equal(ids.filter((id) => id.includes(":press-")).length, 0,
    "the sample holds 0 Pressure events");
  assert.equal(ids.filter((id) => id.includes(":tempo-croatia")).length, 0,
    "Croatia's busiest band has 4 events, under the 5-event floor");
  assert.equal(ids.filter((id) => id.includes(":line-croatia")).length, 0,
    "Croatia has 3 defensive actions, under the 5-action floor");
  assert.equal(ids.filter((id) => id.includes(":progpass-croatia")).length, 0,
    "Croatia's progressive passes tie three ways at 1 each — no leader");
  assert.equal(ids.filter((id) => id.includes(":direction-france")).length, 0,
    "France's top direction is 5 of 11 (45%), under the 50% rule");
  // The sample carries explicit pass recipients, so the network traces real
  // passer->recipient edges even without Ball Receipt events (2026-12-21 fix:
  // recipient wins over next-receipt inference, self-edges dropped).
  const frNet = SB.passNetwork(SAMPLE_PARSED.events, "France");
  assert.ok(frNet.edges.length > 0, "explicit recipients should trace edges");
  assert.ok(!frNet.edges.some((e) => e.from === e.to), "no self-edges");
});

test("no scenario gives the answer away by option length, on fixture or sample", () => {
  // The decision-quality rule (tests/decision-quality.test.js): the strong option
  // is at most 1.6x the longest other, and the shortest other is at least 40%
  // of the strong one. Baseline was 4 violations of 8 (3 set-piece, 1 tempo).
  const check = (list, label) => {
    const violations = [];
    for (const s of list) {
      const strong = s.options.find((o) => o.v === "strong").t.length;
      const others = s.options.filter((o) => o.v !== "strong").map((o) => o.t.length);
      if (strong > 1.6 * Math.max(...others) || Math.min(...others) < 0.4 * strong) {
        violations.push(`${s.id}: strong ${strong} vs others ${others.join(",")}`);
      }
    }
    assert.deepEqual(violations, [], `${label}: length cues`);
  };
  check(SB.scenarios(events, "France", "Croatia", "France v Croatia 2018", "test fixture"), "fixture");
  check(SAMPLE_SCENARIOS, "sample");
});

test("no generated scenario text carries a singular/plural wart", () => {
  // Decimal-aware: "7.1 yards" is correct English, "1 yards" is not.
  const warts = [/(?<![\d.])1 events/, /(?<![\d.])1 passes/, /(?<![\d.])1 defensive actions/,
    /(?<![\d.])1 yards/, /0 forced an error/, /(?<![\d.])1 shots/, /(?<![\d.])1 goals/];
  const textOf = (s) => [
    s.setup, s.question, s.check, s.judgment,
    ...s.cues.flatMap((c) => [c.t, c.why]),
    ...s.options.flatMap((o) => [o.t, o.why, o.cost]),
  ].join("\n");
  for (const s of SAMPLE_SCENARIOS) {
    for (const w of warts) assert.doesNotMatch(textOf(s), w, `${s.id}: ${w}`);
  }
});
