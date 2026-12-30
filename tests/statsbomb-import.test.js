/* StatsBomb open-data import tests (Dec 3 2026, Lane 1). Unit scope: parser, visual aggregates
   and the import tool's pure functions only — no network, no DOM, no device. The downloader's
   network calls are not tested here; --list/--matches/--download need the network and are
   exercised by hand against the live StatsBomb repo (see docs/video-data-study/statsbomb-format.md). */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const SB = new Function(
  fs.readFileSync(path.join(__dirname, "..", "js", "statsbomb.js"), "utf8") + "\nreturn StatsBomb;"
)();
const importer = require("../tools/statsbomb-import");

const rawPass = (over = {}) => ({
  id: "pass-1", index: 1, period: 1, timestamp: "00:01:00.000", minute: 1, second: 0,
  type: { id: 30, name: "Pass" },
  team: { id: 1, name: "France" },
  player: { id: 10, name: "Paul Pogba" },
  position: { id: 9, name: "Right Defensive Midfield" },
  location: [60, 40],
  pass: { recipient: { id: 11, name: "N'Golo Kanté" }, length: 12, angle: 0.1, end_location: [80, 42] },
  ...over,
});
const rawShot = (over = {}) => ({
  id: "shot-1", index: 2, period: 1, timestamp: "00:20:00.000", minute: 20, second: 0,
  type: { id: 16, name: "Shot" },
  team: { id: 1, name: "France" },
  player: { id: 12, name: "Antoine Griezmann" },
  position: { id: 17, name: "Center Forward" },
  location: [105, 40],
  shot: {
    statsbomb_xg: 0.25, end_location: [120, 40, 1.5],
    outcome: { id: 97, name: "Goal" },
    body_part: { id: 37, name: "Head" }, technique: { id: 93, name: "Normal" },
  },
  ...over,
});

test("parser keeps x/y, type, minute, player, team and outcome on one normalized event", () => {
  const ev = SB.parseEvent(rawPass());
  assert.equal(ev.type, "Pass");
  assert.equal(ev.team, "France");
  assert.equal(ev.player, "Paul Pogba");
  assert.equal(ev.minute, 1);
  assert.equal(ev.timestamp, "00:01:00.000");
  assert.deepEqual([ev.x, ev.y], [60, 40]);
  assert.deepEqual([ev.endX, ev.endY], [80, 42]);
  assert.equal(ev.outcome, "");
  assert.equal(ev.hasLocation, true);
  const shot = SB.parseEvent(rawShot());
  assert.equal(shot.xg, 0.25);
  assert.equal(shot.outcome, "Goal");
  assert.equal(shot.bodyPart, "Head");
  assert.equal(SB.isGoal(shot), true);
});

test("parser skips meta events and never throws on bad input", () => {
  assert.equal(SB.parseEvent({ type: { name: "Starting XI" } }), null);
  assert.equal(SB.parseEvent({ type: { name: "Camera On" } }), null);
  assert.equal(SB.parseEvent(null), null);
  assert.equal(SB.parseEvent("nope"), null);
  assert.equal(SB.parseEvent({}), null);
  assert.deepEqual(SB.parseEvents(null), { events: [], skipped: 0 });
  assert.deepEqual(SB.parseEvents("nope"), { events: [], skipped: 0 });
  const { events, skipped } = SB.parseEvents([rawPass(), { type: { name: "Half Start" } }, null]);
  assert.equal(events.length, 1);
  assert.equal(skipped, 2);
});

test("events without a location are kept but flagged, so counts stay true", () => {
  const ev = SB.parseEvent(rawPass({ location: undefined }));
  assert.equal(ev.hasLocation, false);
  assert.equal(ev.x, null);
  assert.equal(SB.passMap([ev], "France").length, 0);
  assert.equal(SB.summary([ev]).passes, 1);
});

test("a pass with no outcome counts as complete; Incomplete/Out/Offside do not", () => {
  assert.equal(SB.isCompletePass(SB.parseEvent(rawPass())), true);
  const incomplete = SB.parseEvent(rawPass({
    pass: { end_location: [70, 20], outcome: { id: 9, name: "Incomplete" } },
  }));
  assert.equal(SB.isCompletePass(incomplete), false);
  assert.equal(SB.isCompletePass(SB.parseEvent(rawShot())), false);
});

test("pass map exposes start, end, completion and progression as points", () => {
  const events = SB.parseEvents([
    rawPass(),
    rawPass({ id: "pass-2", location: [30, 20], pass: { end_location: [32, 22] } }),
    rawPass({ id: "pass-3", team: { id: 2, name: "Croatia" }, location: [50, 50], pass: { end_location: [90, 50] } }),
  ]).events;
  const map = SB.passMap(events, "France");
  assert.equal(map.length, 2);
  assert.deepEqual([map[0].x, map[0].y, map[0].endX, map[0].endY], [60, 40, 80, 42]);
  assert.equal(map[0].complete, true);
  assert.equal(map[0].forward, true);
  assert.equal(map[0].progressive, true); // 80 - 60 = 20 yards toward goal
  assert.equal(map[1].progressive, false); // 32 - 30 = 2 yards
  assert.equal(SB.passMap(events, "Croatia").length, 1);
});

test("shot map marks goals by outcome, never by xG", () => {
  const events = SB.parseEvents([
    rawShot(),
    rawShot({ id: "shot-2", shot: { statsbomb_xg: 0.9, end_location: [120, 36, 0.5], outcome: { id: 100, name: "Saved" } } }),
  ]).events;
  const map = SB.shotMap(events, "France");
  assert.equal(map.length, 2);
  assert.equal(map[0].goal, true);
  assert.equal(map[0].xg, 0.25);
  assert.equal(map[1].goal, false); // xG 0.9 but saved: not a goal
  assert.equal(SB.summary(events).goals, 1);
  assert.equal(SB.summary(events).xgTotal, 1.15);
});

test("heat zones cover the whole 120x80 pitch and shares add up to the located events", () => {
  const events = SB.parseEvents([
    rawPass({ location: [10, 10] }),
    rawPass({ id: "p2", location: [15, 15] }),
    rawPass({ id: "p3", location: [110, 70] }),
  ]).events;
  const zones = SB.heatZones(events, "France");
  assert.equal(zones.length, 24); // 6 columns x 4 rows
  assert.equal(zones[0].count, 2); // bottom-left 20x20 cell
  assert.equal(zones[23].count, 1); // top-right cell
  const total = zones.reduce((n, z) => n + z.count, 0);
  assert.equal(total, 3);
  const share = zones.reduce((n, z) => n + z.share, 0);
  assert.ok(Math.abs(share - 1) < 1e-9);
});

test("fixed-pitch flip mirrors one team so both fit one drawn pitch", () => {
  assert.deepEqual(SB.fixedPoint(110, 70, true), { x: 10, y: 10 });
  assert.deepEqual(SB.fixedPoint(110, 70, false), { x: 110, y: 70 });
  assert.deepEqual(SB.fixedPoint(null, 70, true), { x: null, y: null });
  const flipped = SB.fixedEvent(SB.parseEvent(rawPass()), true);
  assert.deepEqual([flipped.x, flipped.y, flipped.endX, flipped.endY], [60, 40, 40, 38]);
  assert.equal(SB.third(10), "defensive");
  assert.equal(SB.third(50), "middle");
  assert.equal(SB.third(100), "attacking");
});

test("a normalized file re-parses to the same events (raw and normalized shapes agree)", () => {
  const meta = {
    match_id: 8658, match_date: "2018-07-15",
    competition: { competition_name: "FIFA World Cup" }, season: { season_name: "2018" },
    competition_stage: { name: "Final" },
    home_team: { home_team_name: "France" }, away_team: { away_team_name: "Croatia" },
    home_score: 4, away_score: 2,
  };
  const normalized = importer.normalizeMatch([rawPass(), rawShot()], meta);
  const reparsed = SB.parseEvents(normalized.events).events;
  assert.equal(reparsed.length, 2);
  assert.equal(reparsed[0].type, "Pass");
  assert.deepEqual([reparsed[0].x, reparsed[0].y, reparsed[0].endX, reparsed[0].endY], [60, 40, 80, 42]);
  assert.equal(reparsed[1].outcome, "Goal");
  assert.equal(SB.summary(reparsed).goals, 1);
  assert.equal(SB.passMap(reparsed, "France").length, 1);
});

test("import tool builds the StatsBomb URLs and the normalized match file without network", () => {
  assert.equal(importer.competitionsUrl(), "https://raw.githubusercontent.com/statsbomb/open-data/master/data/competitions.json");
  assert.equal(importer.matchesUrl(43, 3), "https://raw.githubusercontent.com/statsbomb/open-data/master/data/matches/43/3.json");
  assert.equal(importer.eventsUrl(8658), "https://raw.githubusercontent.com/statsbomb/open-data/master/data/events/8658.json");
  const meta = {
    match_id: 8658, match_date: "2018-07-15",
    competition: { competition_name: "FIFA World Cup" }, season: { season_name: "2018" },
    competition_stage: { name: "Final" },
    home_team: { home_team_name: "France" }, away_team: { away_team_name: "Croatia" },
    home_score: 4, away_score: 2,
  };
  const normalized = importer.normalizeMatch([rawPass(), rawShot(), { type: { name: "Half Start" } }], meta);
  assert.equal(normalized.format, "statsbomb-normalized.v1");
  assert.equal(normalized.match.home_team, "France");
  assert.equal(normalized.total_events, 3);
  assert.equal(normalized.parsed_events, 2);
  assert.equal(normalized.skipped_events, 1);
  assert.equal(normalized.summary.goals, 1);
  assert.match(normalized.attribution, /StatsBomb Open Data/);
  assert.equal(importer.matchMeta([meta], 8658), meta);
  assert.equal(importer.matchMeta([meta], 1), null);
});

test("trim keeps every shot and caps the other types, in match order", () => {
  const raw = [
    rawPass({ index: 1 }),
    rawShot({ index: 2 }),
    rawPass({ id: "p2", index: 3 }),
    rawShot({ id: "s2", index: 4 }),
  ];
  const sample = importer.trimSample(raw, { id: 8658 }, { passes: 1, carries: 0 });
  assert.equal(sample.sample, true);
  assert.equal(sample.full_event_count, 4);
  assert.equal(sample.sample_event_count, 3); // both shots + first pass only
  assert.deepEqual(sample.events.map((e) => e.index), [1, 2, 4]);
  assert.equal(sample.events[1].shot.freeze_frame, undefined);
  assert.match(sample.attribution, /StatsBomb Open Data/);
});

test("bundled sample is real, small, labelled and parses through the same parser", () => {
  const samplePath = path.join(__dirname, "..", "android", "app", "src", "main", "assets",
    "statsbomb", "sample-france-croatia-2018-final.json");
  const file = require(samplePath);
  assert.equal(file.sample, true);
  assert.equal(file.source, "StatsBomb Open Data");
  assert.match(file.attribution, /StatsBomb Open Data/);
  assert.equal(file.match.id, 8658);
  assert.equal(file.match.home_team, "France");
  assert.equal(file.match.away_team, "Croatia");
  assert.equal(file.match.home_score, 4);
  assert.equal(file.match.away_score, 2);
  assert.equal(file.full_event_count, 2978);
  assert.equal(file.sample_event_count, 78);
  assert.equal(file.events.length, 78);
  assert.equal(file.events.every((e) => !(e.shot && "freeze_frame" in e.shot)), true);
  assert.equal(file.events.every((e) => !("related_events" in e)), true);
  const { events, skipped } = SB.parseEvents(file);
  assert.equal(events.length, 78);
  assert.equal(skipped, 0);
  assert.equal(SB.shotMap(events, "France").length + SB.shotMap(events, "Croatia").length, 23);
  assert.equal(SB.summary(events).goals, 5);
  assert.ok(SB.passMap(events, "France").length > 0);
  assert.ok(SB.passMap(events, "Croatia").length > 0);
  assert.equal(SB.heatZones(events, "France").reduce((n, z) => n + z.count, 0),
    SB.located(SB.eventsFor(events, "France")).length);
});

/* Audit-fixes-data (4 Dec 2026, #11): the normalized event carries the pass recipient, so a
   pass network can be built from explicit passer -> receiver edges. A missing recipient is
   "" — never an invented receiver. */
test("parser carries the pass recipient from raw and normalized shapes", () => {
  const parsed = SB.parseEvent(rawPass());
  assert.equal(parsed.player, "Paul Pogba");
  assert.equal(parsed.recipient, "N'Golo Kanté");
  assert.equal(parsed.recipientId, 11);
  const reparsed = SB.parseEvents([parsed]).events[0];
  assert.equal(reparsed.recipient, "N'Golo Kanté");
  assert.equal(reparsed.recipientId, 11);
  const noRecipient = SB.parseEvent(rawPass({ pass: { length: 5, angle: 0, end_location: [70, 40] } }));
  assert.equal(noRecipient.recipient, "");
  const shot = SB.parseEvent(rawShot());
  assert.equal(shot.recipient, "");
});

test("parser carries shot.key_pass_id from raw and normalized shapes, never invents it", () => {
  const shot = SB.parseEvent(rawShot({
    shot: { statsbomb_xg: 0.25, key_pass_id: "pass-1",
      end_location: [120, 40, 1.5], outcome: { id: 97, name: "Goal" },
      body_part: { id: 37, name: "Head" }, technique: { id: 93, name: "Normal" } },
  }));
  assert.equal(shot.keyPassId, "pass-1");
  const reparsed = SB.parseEvents([shot]).events[0];
  assert.equal(reparsed.keyPassId, "pass-1");
  assert.equal(SB.parseEvent(rawShot()).keyPassId, "");
  assert.equal(SB.parseEvent(rawPass()).keyPassId, "");
});

test("bundled sample passes carry real recipients (ground truth for pass networks)", () => {
  const samplePath = path.join(__dirname, "..", "android", "app", "src", "main", "assets",
    "statsbomb", "sample-france-croatia-2018-final.json");
  const file = require(samplePath);
  const { events } = SB.parseEvents(file);
  const passes = events.filter((e) => e.type === "Pass");
  assert.equal(passes.length, 30);
  const withRecipient = passes.filter((e) => e.recipient);
  assert.ok(withRecipient.length > 0, "sample passes must carry recipients");
  // 29 of 30: the one without is real, not a parser gap — Varane's minute-0 incomplete
  // pass has no recipient recorded in the raw data, so it stays "" (never invented).
  assert.equal(withRecipient.length, 29);
  const varane = passes.find((e) => e.player === "Raphaël Varane");
  assert.equal(varane.recipient, "");
  assert.equal(varane.outcome, "Incomplete");
  const mandzukic = passes.find((e) => e.player === "Mario Mandžukić");
  assert.equal(mandzukic.recipient, "Marcelo Brozović");
});
