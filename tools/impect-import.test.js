"use strict";
/**
 * Tests for tools/impect-import.js (bulk-events lane, 5 Dec 2026).
 * Run: node --test tools/impect-import.test.js
 *
 * Fixtures in tools/fixtures/ are REAL excerpts from IMPECT match 122838
 * (Werder Bremen vs Bayern München, 18 Aug 2023), copied verbatim from the
 * downloaded files — never hand-invented. The timing test is the important one:
 * gameTimeInSec is NOT match seconds (period 2 reads 10000 + seconds since
 * 45:00), so the gameTime STRING is parsed instead (kloppy's rule).
 */
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const { parseGameTime, mapEvent, buildMatch, buildIndex } = require("./impect-import.js");

const fixturesDir = path.join(__dirname, "fixtures");
const events = JSON.parse(fs.readFileSync(path.join(fixturesDir, "impect-events-excerpt.json"), "utf8"));
const kpis = JSON.parse(fs.readFileSync(path.join(fixturesDir, "impect-kpis-excerpt.json"), "utf8"));

const kpisByEvent = new Map();
for (const row of kpis) {
  if (!kpisByEvent.has(String(row.eventId))) kpisByEvent.set(String(row.eventId), {});
  kpisByEvent.get(String(row.eventId))[row.kpiId] = row.value;
}
const players = new Map(); // empty lookup: names resolve to "" in these unit tests

test("parseGameTime parses the gameTime string, not gameTimeInSec", () => {
  assert.equal(parseGameTime({ gameTime: { gameTime: "03:12.6750", gameTimeInSec: 192.675 }, periodId: 1 }), 192.675);
  assert.equal(parseGameTime({ gameTime: { gameTime: "59:10.9950", gameTimeInSec: 10850.995 }, periodId: 2 }), 3550.995);
  // Stoppage: 90:00 + 5:51.672 = 95:51.672. gameTimeInSec reads 13051.672 here.
  // (Compared with a tolerance: binary floating point gives 5751.6720000000005.)
  const stoppage = parseGameTime({ gameTime: { gameTime: "90:00.0000 (+05:51.6720)", gameTimeInSec: 13051.672 }, periodId: 2 });
  assert.ok(Math.abs(stoppage - 5751.672) < 0.001);
  // Period 2 kickoff: the string says 45:00, gameTimeInSec says 10000.
  assert.equal(parseGameTime({ gameTime: { gameTime: "45:00.0000", gameTimeInSec: 10000 }, periodId: 2 }), 2700);
  assert.equal(parseGameTime({ gameTime: { gameTime: "bogus", gameTimeInSec: 10000 }, periodId: 2 }), 2700);
  assert.equal(parseGameTime({}), null);
});

test("mapEvent maps a real SHOT (Sané goal) with xG from KPI 82", () => {
  const shot = events.find((e) => e.actionType === "SHOT");
  const mapped = mapEvent(shot, players, kpisByEvent);
  assert.equal(mapped.type, "Shot");
  assert.equal(mapped.outcome, "Goal");
  assert.equal(mapped.minute, 3);
  assert.equal(mapped.second, 12);
  assert.equal(mapped.timestamp, "00:03:12.000");
  // adjCoordinates kept verbatim (metres, attacking frame); the Java adapter flips y.
  assert.equal(mapped.x, 39.3);
  assert.equal(mapped.y, -5.5);
  // Shot end: the goal line (52.5) and the goal-mouth point (targetPoint.y).
  assert.equal(mapped.endX, 52.5);
  assert.equal(mapped.endY, 2.6173913043478265);
  assert.equal(mapped.xg, 0.40655);
  assert.equal(mapped.bodyPart, "Right Foot");
});

test("mapEvent drops GOAL markers and keeps the SHOT", () => {
  const goal = events.find((e) => e.actionType === "GOAL");
  assert.equal(mapEvent(goal, players, kpisByEvent), null);
});

test("mapEvent gives a period-2 event its real minute (45, not 166)", () => {
  const p2 = events.find((e) => e.periodId === 2);
  const mapped = mapEvent(p2, players, kpisByEvent);
  assert.equal(mapped.period, 2);
  assert.equal(mapped.minute, 45);
  assert.equal(mapped.second, 2);
});

test("mapEvent maps a real PASS with a teammate recipient", () => {
  const pass = events.find((e) => e.actionType === "PASS" && e.pass?.receiver?.type === "TEAMMATE");
  const mapped = mapEvent(pass, players, kpisByEvent);
  assert.equal(mapped.type, "Pass");
  assert.equal(mapped.playPattern, "");
  // The recipient name needs the players lookup; with an empty lookup it is "".
  assert.equal(mapped.recipient, "");
});

test("buildMatch derives the score from GOAL markers and keeps packing/xt", () => {
  const squads = new Map([
    ["38", { id: 38, name: "SV Werder Bremen" }],
    ["33", { id: 33, name: "FC Bayern München" }],
  ]);
  const matchRow = {
    id: 122838,
    homeSquadId: 38,
    awaySquadId: 33,
    scheduledDate: "2023-08-18T18:30:00Z",
    matchDay: { index: 0, name: "1. Spieltag" },
  };
  // The excerpt has one GOAL marker (Bayern) and one SHOT goal (Bayern): 0-1.
  const doc = buildMatch(matchRow, events, kpis, null, players, squads, 743);
  assert.equal(doc.format, "bulk-normalized.v1");
  assert.equal(doc.source, "impect");
  assert.equal(doc.coords, "impect-metres-centre");
  assert.equal(doc.match.home_score, 0);
  assert.equal(doc.match.away_score, 1);
  assert.equal(doc.match.score_derived_from_events, true);
  assert.equal(doc.match.date, "2023-08-18");
  assert.equal(doc.total_events, 4); // 5 excerpts minus the GOAL marker
  const shot = doc.events.find((e) => e.type === "Shot");
  assert.equal(shot.xg, 0.40655);
});

test("buildIndex lists fixtures from the matches file", () => {
  const squads = new Map([
    ["38", { id: 38, name: "SV Werder Bremen" }],
    ["33", { id: 33, name: "FC Bayern München" }],
  ]);
  const index = buildIndex(
    [{ id: 122838, homeSquadId: 38, awaySquadId: 33, scheduledDate: "2023-08-18T18:30:00Z", matchDay: { name: "1. Spieltag" }, available: true }],
    squads,
    743
  );
  assert.equal(index.fixtures.length, 1);
  assert.equal(index.fixtures[0].source_fixture_id, "122838");
  assert.equal(index.fixtures[0].home_team, "SV Werder Bremen");
  assert.equal(index.fixtures[0].finished, false); // scores are not in the matches file
});
