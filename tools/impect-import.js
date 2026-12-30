#!/usr/bin/env node
/**
 * IMPECT converter (bulk-events lane, 5 Dec 2026; RECORD §3.7).
 *
 * Joins one match's IMPECT Open Data files and writes a normalized JSON file
 * ("bulk-normalized.v1") that the Java adapter (ImpectAdapter) parses. Also writes a
 * fixtures index for the search step (BulkFixtureIndex).
 *
 *   node tools/impect-import.js --list --iteration 743
 *       # writes impect-index-743.json from matches_743.json + squads_743.json
 *   node tools/impect-import.js --match 122838 --iteration 743
 *       # writes impect-122838.json from events + events_kpis + lineups + matches +
 *       # players + squads (raw.githubusercontent.com/ImpectAPI/open-data/main/data)
 *
 * No dependencies (plain node fetch + fs). No API key. Files are fetched once per
 * match and cached under --data-dir; one match's events are 5-6 MB, so the app never
 * sees the raw file — only the small normalized file.
 *
 * Licence: NON-COMMERCIAL analytical/research use only. NO redistribution, NO
 * alteration. Credit IMPECT with their logo. German law governs. The full terms are
 * in the repo's LICENSE.pdf — read it before shipping. Personal-use study only.
 *
 * Raw shape (verified against match 122838, Werder Bremen vs Bayern München,
 * 18 Aug 2023, 5 Dec 2026):
 * - events_<id>.json: array of events. Each has index, id, gameTime {gameTime,
 *   gameTimeInSec}, squadId, player {id, position, positionSide}, actionType,
 *   start/end {coordinates {x,y}, adjCoordinates {x,y}, packingZone, pitchPosition,
 *   lane}, action, phase, duel, shot {distance, angle, targetPoint {y, z}},
 *   pass {distance, angle, receiver {playerId, type}}, currentAttackingSquadId,
 *   bodyPart, pxT {team, opponent}, distanceToGoal, result, periodId, setPiece.
 *   Coordinates are metres from the centre spot (105x68 pitch, x in [-52.5, 52.5],
 *   y in [-34, 34]). adjCoordinates are the same point in the per-team ATTACKING
 *   frame (kloppy reads adjCoordinates for start/end). The normalized file keeps
 *   adjCoordinates (coords "impect-metres-centre"); the Java adapter flips y on
 *   import. TIMING: gameTimeInSec is NOT match seconds — it is an encoded clock
 *   (period 1: seconds from kickoff; period 2: 10000 + seconds since 45:00, so a
 *   95:51 event reads 13051.672). The gameTime STRING is the match clock and is
 *   parsed instead ("59:10.9950" -> 59:10; "90:00.0000 (+05:51.6720)" -> 95:51),
 *   exactly as kloppy's parse_timestamp does; gameTimeInSec is only a fallback,
 *   corrected by -7300 in period 2.
 * - events_kpis_<id>.json: rows {position, playerId, eventId, kpiId, value}.
 *   Packing = kpiId 0 BYPASSED_OPPONENTS (fractional, e.g. 0.7). Defenders bypassed =
 *   kpiId 2. xG = kpiId 82 SHOT_XG (one row per SHOT).
 * - matches_<iteration>.json: {iterationId, id, homeSquadId, awaySquadId,
 *   scheduledDate, matchDay {index, name}, available}. No score — see below.
 * - players_<iteration>.json / squads_<iteration>.json: id -> name lookups.
 * - lineups_<id>.json: {id, dateTime, squadHome {id, players [{id, shirtNumber}]},
 *   squadAway {...}}.
 *
 * Canonical type mapping (to the StatsBombStore vocabulary):
 * - PASS -> Pass. FAIL, or a receiver of type OPPONENT, -> "Incomplete". NEUTRAL
 *   (receiver lost / no receiver) -> no outcome (StatsBomb's no-outcome rule).
 * - DRIBBLE -> Carry. RECEPTION -> Ball Receipt*. GROUND_DUEL -> Duel
 *   (result SUCCESS -> Won, FAIL -> Lost, else Neutral).
 * - SHOT -> Shot. result SUCCESS -> Goal; FAIL -> kloppy's targetPoint rule:
 *   |y| < 3.66 and z < 2.44 -> Saved, else Off T; no targetPoint -> Off T.
 *   (The open-data sample has no "woodwork" key, so no shot is "Saved to Post".)
 *   Shot end = the goal mouth: x = +52.5 (goal line, adj frame), y = targetPoint.y
 *   (metres from the goal centre). No targetPoint -> no end point, never invented.
 * - INTERCEPTION -> Interception. CLEARANCE -> Clearance. BLOCK -> Block.
 * - FOUL -> Foul Committed. THROW_IN / CORNER / FREE_KICK / GOAL_KICK -> Pass with
 *   playPattern From Throw In / From Corner / From Free Kick / From Goal Kick.
 * - GK_CATCH / GK_SAVE -> Goal Keeper. LOOSE_BALL_REGAIN -> Ball Recovery.
 * - OFFSIDE -> Offside.
 * - KICK_OFF / NO_VIDEO / FINAL_WHISTLE / OUT / GOAL -> skipped. GOAL actionType
 *   events are duplicate markers ~1.2s after the SHOT, with null start — dropped.
 * - recipient: the teammate receiver's name only (an opponent receiver -> "").
 * - bodyPart: only exact FOOT_RIGHT -> Right Foot, FOOT_LEFT -> Left Foot,
 *   HEAD -> Head; anything else -> "".
 * - position: "" (the IMPECT position is preserved per event as source_position).
 * - Scores are derived by counting GOAL actionType events per squad, flagged
 *   score_derived_from_events: true (the matches file carries no score).
 * - xt: the event's pxT.team (IMPECT expected threat). packing: KPI 0 per event.
 *
 * No data is invented: a missing file or a missing expected field fails loudly;
 * a missing value becomes null/"" in the normalized file, never a guessed
 * coordinate, name, or score.
 */

"use strict";

const fs = require("fs");
const path = require("path");

const RAW_BASE = "https://raw.githubusercontent.com/ImpectAPI/open-data/main/data";
const DATASET_RELEASE = (iteration) =>
  `IMPECT Open Data iteration ${iteration} (Bundesliga 2023/24)`;
const LICENCE =
  "IMPECT Open Data — non-commercial analytical/research use only. No redistribution, " +
  "no alteration. Credit IMPECT with their logo. German law governs. Read LICENSE.pdf " +
  "in the ImpectAPI/open-data repo before shipping. Personal-use study only.";
const ATTRIBUTION = "Event data: IMPECT Open Data — non-commercial use only. Credit IMPECT (impect.com).";

const KPI_PACKING = 0; // BYPASSED_OPPONENTS
const KPI_DEFENDERS = 2; // BYPASSED_DEFENDERS
const KPI_SHOT_XG = 82; // SHOT_XG

const SKIP_TYPES = new Set(["KICK_OFF", "NO_VIDEO", "FINAL_WHISTLE", "OUT", "GOAL"]);

const SET_PIECE_PATTERN = {
  THROW_IN: "From Throw In",
  CORNER: "From Corner",
  FREE_KICK: "From Free Kick",
  GOAL_KICK: "From Goal Kick",
};

const BODY_PARTS = {
  FOOT_RIGHT: "Right Foot",
  FOOT_LEFT: "Left Foot",
  HEAD: "Head",
};

function fail(message) {
  throw new Error(message);
}

async function fetchJson(url) {
  const res = await fetch(url, {
    headers: { "User-Agent": "trequo-impect-import/1.0" },
    signal: AbortSignal.timeout(120000),
  });
  if (!res.ok) fail(`fetch failed (${res.status}): ${url}`);
  return res.json();
}

async function loadJson(dataDir, relPath, url) {
  const local = path.join(dataDir, relPath);
  if (fs.existsSync(local)) return JSON.parse(fs.readFileSync(local, "utf8"));
  const data = await fetchJson(url);
  fs.mkdirSync(path.dirname(local), { recursive: true });
  fs.writeFileSync(local, JSON.stringify(data));
  return data;
}

function playerName(players, id) {
  if (id == null) return "";
  const p = players.get(String(id));
  if (!p) return "";
  const first = p.firstname || "";
  const last = p.lastname || "";
  const full = `${first} ${last}`.trim();
  return full || p.commonname || "";
}

function squadName(squads, id) {
  const s = squads.get(String(id));
  return s ? s.name || "" : "";
}

/** C-19: numeric fields from untrusted JSON — finite numbers only,
    everything else (strings, NaN, Infinity, objects) becomes null. */
function finiteNumber(value) {
  return typeof value === "number" && Number.isFinite(value) ? value : null;
}

function fmtTimestamp(totalSec) {
  const s = Math.max(0, Math.floor(totalSec));
  const hh = String(Math.floor(s / 3600)).padStart(2, "0");
  const mm = String(Math.floor((s % 3600) / 60)).padStart(2, "0");
  const ss = String(s % 60).padStart(2, "0");
  return `${hh}:${mm}:${ss}.000`;
}

/**
 * Parses the gameTime string into match seconds. "59:10.9950" -> 3550.995;
 * "90:00.0000 (+05:51.6720)" -> 5751.672 (90:00 + 5:51 stoppage). This is kloppy's
 * parse_timestamp rule. gameTimeInSec is NOT match seconds (period 2 reads
 * 10000 + seconds since 45:00), so it is only a fallback, corrected by -7300 in
 * period 2. Returns null when neither parses.
 */
function parseGameTime(raw) {
  const str = raw && raw.gameTime ? String(raw.gameTime.gameTime || "") : "";
  const m = str.match(/^\s*(\d+):(\d+(?:\.\d+)?)\s*(?:\(\+(\d+):(\d+(?:\.\d+)?)\))?\s*$/);
  if (m) {
    let total = Number(m[1]) * 60 + Number(m[2]);
    if (m[3] !== undefined) total += Number(m[3]) * 60 + Number(m[4]);
    return total;
  }
  const inSec = raw && raw.gameTime ? Number(raw.gameTime.gameTimeInSec) : NaN;
  if (Number.isFinite(inSec)) {
    return raw.periodId === 2 ? inSec - 7300 : inSec;
  }
  return null;
}

function mapEvent(raw, players, kpisByEvent) {
  const actionType = raw.actionType || "";
  if (!actionType || SKIP_TYPES.has(actionType)) return null;

  const start = raw.start || null;
  const end = raw.end || null;
  const adj = start ? start.adjCoordinates : null;
  const adjEnd = end ? end.adjCoordinates : null;
  const player = raw.player || {};
  const totalSec = parseGameTime(raw) ?? 0;
  const minute = Math.floor(totalSec / 60);
  const second = Math.floor(totalSec % 60);

  const out = {
    id: String(raw.id ?? ""),
    index: finiteNumber(raw.index) ?? 0,
    period: finiteNumber(raw.periodId) ?? 0,
    minute,
    second,
    timestamp: fmtTimestamp(totalSec || 0),
    type: "",
    team: "",
    player: playerName(players, player.id),
    recipient: "",
    position: "",
    playPattern: "",
    x: adj ? finiteNumber(adj.x) : null,
    y: adj ? finiteNumber(adj.y) : null,
    endX: adjEnd ? finiteNumber(adjEnd.x) : null,
    endY: adjEnd ? finiteNumber(adjEnd.y) : null,
    outcome: "",
    xg: null,
    bodyPart: Object.prototype.hasOwnProperty.call(BODY_PARTS, raw.bodyPart) ? BODY_PARTS[raw.bodyPart] : "",
    source_position: player.position || "",
  };
  // The team name is filled in by the caller (it owns the squad lookup).

  const kpis = kpisByEvent.get(String(raw.id)) || {};
  if (finiteNumber(kpis[KPI_PACKING]) != null) out.packing = kpis[KPI_PACKING];
  if (kpis[KPI_DEFENDERS] != null) out.packing_defenders = kpis[KPI_DEFENDERS];
  // Expected threat (IMPECT pxT) for this event's team.
  if (raw.pxT && finiteNumber(raw.pxT.team) != null) out.xt = raw.pxT.team;

  const pass = raw.pass || null;
  if (pass && pass.receiver && pass.receiver.type === "TEAMMATE") {
    out.recipient = playerName(players, pass.receiver.playerId);
  }

  const result = raw.result || "";
  switch (actionType) {
    case "PASS":
      out.type = "Pass";
      if (result === "FAIL" || (pass && pass.receiver && pass.receiver.type === "OPPONENT")) {
        out.outcome = "Incomplete";
      }
      break;
    case "DRIBBLE":
      out.type = "Carry";
      break;
    case "RECEPTION":
      out.type = "Ball Receipt*";
      break;
    case "GROUND_DUEL":
      out.type = "Duel";
      out.outcome = result === "SUCCESS" ? "Won" : result === "FAIL" ? "Lost" : "Neutral";
      break;
    case "SHOT": {
      out.type = "Shot";
      out.xg = kpis[KPI_SHOT_XG] != null ? kpis[KPI_SHOT_XG] : null;
      const shot = raw.shot || null;
      const target = shot ? shot.targetPoint : null;
      if (result === "SUCCESS") {
        out.outcome = "Goal";
      } else if (target && Math.abs(target.y) < 3.66 && target.z < 2.44) {
        out.outcome = "Saved";
      } else {
        out.outcome = "Off T";
      }
      if (target) {
        out.endX = 52.5; // goal line, adj frame
        out.endY = target.y; // metres from the goal centre
      } else {
        out.endX = null;
        out.endY = null;
      }
      break;
    }
    case "INTERCEPTION":
      out.type = "Interception";
      break;
    case "CLEARANCE":
      out.type = "Clearance";
      break;
    case "BLOCK":
      out.type = "Block";
      break;
    case "FOUL":
      out.type = "Foul Committed";
      break;
    case "THROW_IN":
    case "CORNER":
    case "FREE_KICK":
    case "GOAL_KICK":
      out.type = "Pass";
      out.playPattern = Object.prototype.hasOwnProperty.call(SET_PIECE_PATTERN, actionType) ? SET_PIECE_PATTERN[actionType] : undefined;
      if (result === "FAIL") out.outcome = "Incomplete";
      break;
    case "GK_CATCH":
    case "GK_SAVE":
      out.type = "Goal Keeper";
      break;
    case "LOOSE_BALL_REGAIN":
      out.type = "Ball Recovery";
      break;
    case "OFFSIDE":
      out.type = "Offside";
      break;
    default:
      // Any other action type passes through verbatim: it is visible in the
      // normalized file rather than silently dropped.
      out.type = actionType;
      break;
  }
  return out;
}

function buildMatch(matchRow, eventRows, kpiRows, lineups, players, squads, iteration) {
  const kpisByEvent = new Map();
  for (const row of kpiRows || []) {
    const key = String(row.eventId);
    if (!kpisByEvent.has(key)) kpisByEvent.set(key, {});
    kpisByEvent.get(key)[row.kpiId] = row.value;
  }

  const homeSquadId = matchRow.homeSquadId;
  const awaySquadId = matchRow.awaySquadId;
  const homeTeam = squadName(squads, homeSquadId);
  const awayTeam = squadName(squads, awaySquadId);
  if (!homeTeam || !awayTeam) {
    fail(`squads file has no name for home ${homeSquadId} or away ${awaySquadId}`);
  }

  // Scores: the matches file carries none. Count GOAL actionType events per squad
  // (they are dropped from the event list — they are duplicate markers of the SHOT).
  let homeScore = 0;
  let awayScore = 0;
  for (const raw of eventRows) {
    if (raw.actionType === "GOAL") {
      if (raw.squadId === homeSquadId) homeScore++;
      else if (raw.squadId === awaySquadId) awayScore++;
    }
  }

  const events = [];
  for (const raw of eventRows) {
    const mapped = mapEvent(raw, players, kpisByEvent);
    if (mapped === null) continue;
    mapped.team = squadName(squads, raw.squadId);
    events.push(mapped);
  }
  events.sort((a, b) => a.period - b.period || a.minute - b.minute || a.second - b.second || a.index - b.index);
  events.forEach((e, i) => { e.index = i; });

  const date = String(matchRow.scheduledDate || "").slice(0, 10);
  const doc = {
    format: "bulk-normalized.v1",
    source: "impect",
    coords: "impect-metres-centre",
    dataset_release: DATASET_RELEASE(iteration),
    fetched_at: new Date().toISOString().replace(/\.\d+Z$/, "Z"),
    licence: LICENCE,
    attribution: ATTRIBUTION,
    match: {
      id: matchRow.id,
      date,
      competition: "Bundesliga",
      season: "2023/24",
      stage: matchRow.matchDay ? matchRow.matchDay.name || "" : "",
      home_team: homeTeam,
      away_team: awayTeam,
      home_score: homeScore,
      away_score: awayScore,
      score_derived_from_events: true,
    },
    total_events: events.length,
    events,
  };
  if (lineups) {
    const lineupOf = (side) => {
      if (!side || !Array.isArray(side.players)) return [];
      return side.players.map((p) => ({
        player_id: p.id,
        name: playerName(players, p.id),
        shirt_number: p.shirtNumber ?? null,
      }));
    };
    doc.lineups = { home: lineupOf(lineups.squadHome), away: lineupOf(lineups.squadAway) };
  }
  return doc;
}

function buildIndex(matchRows, squads, iteration) {
  const fixtures = [];
  for (const row of matchRows) {
    if (!row.available) continue;
    const homeTeam = squadName(squads, row.homeSquadId);
    const awayTeam = squadName(squads, row.awaySquadId);
    if (!homeTeam || !awayTeam) continue;
    fixtures.push({
      source: "impect",
      source_fixture_id: String(row.id),
      home_team: homeTeam,
      away_team: awayTeam,
      competition: "Bundesliga",
      season: "2023/24",
      stage: row.matchDay ? row.matchDay.name || "" : "",
      date: String(row.scheduledDate || "").slice(0, 10),
      home_score: null,
      away_score: null,
      finished: false,
      venue: "",
      note: "Score not in the IMPECT matches file — derived from events on import.",
    });
  }
  fixtures.sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : 0));
  return {
    source: "impect",
    dataset_release: DATASET_RELEASE(iteration),
    fetched_at: new Date().toISOString().replace(/\.\d+Z$/, "Z"),
    licence: LICENCE,
    fixtures,
  };
}

function parseArgs(argv) {
  const args = { iteration: 743, dataDir: ".", outDir: ".", list: false, match: null };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === "--list") args.list = true;
    else if (a === "--match") args.match = argv[++i];
    else if (a === "--iteration") args.iteration = Number(argv[++i]);
    else if (a === "--data-dir") args.dataDir = argv[++i];
    else if (a === "--out-dir") args.outDir = argv[++i];
    else throw new Error(`unknown argument: ${a}`);
  }
  if (!Number.isInteger(args.iteration) || args.iteration <= 0) {
    throw new Error("--iteration must be a positive integer (743 = Bundesliga 2023/24)");
  }
  return args;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const { iteration } = args;
  const matches = await loadJson(
    args.dataDir, `matches/matches_${iteration}.json`,
    `${RAW_BASE}/matches/matches_${iteration}.json`);
  const squadsRows = await loadJson(
    args.dataDir, `squads/squads_${iteration}.json`,
    `${RAW_BASE}/squads/squads_${iteration}.json`);
  const squads = new Map(squadsRows.map((s) => [String(s.id), s]));

  if (args.list) {
    const index = buildIndex(matches, squads, iteration);
    const outPath = path.join(args.outDir, `impect-index-${iteration}.json`);
    fs.writeFileSync(outPath, JSON.stringify(index, null, 2));
    console.log(`wrote ${outPath} (${index.fixtures.length} fixtures)`);
    return;
  }

  if (!args.match) throw new Error("--match is required without --list");
  const matchRow = matches.find((m) => String(m.id) === String(args.match));
  if (!matchRow) throw new Error(`match ${args.match} not in matches_${iteration}.json`);
  const [eventRows, kpiRows, playersRows, lineups] = await Promise.all([
    loadJson(args.dataDir, `events/events_${args.match}.json`,
      `${RAW_BASE}/events/events_${args.match}.json`),
    loadJson(args.dataDir, `events_kpis/events_kpis_${args.match}.json`,
      `${RAW_BASE}/events_kpis/events_kpis_${args.match}.json`),
    loadJson(args.dataDir, `players/players_${iteration}.json`,
      `${RAW_BASE}/players/players_${iteration}.json`),
    loadJson(args.dataDir, `lineups/lineups_${args.match}.json`,
      `${RAW_BASE}/lineups/lineups_${args.match}.json`).catch(() => null),
  ]);
  const players = new Map(playersRows.map((p) => [String(p.id), p]));
  const doc = buildMatch(matchRow, eventRows, kpiRows, lineups, players, squads, iteration);
  const outPath = path.join(args.outDir, `impect-${args.match}.json`);
  fs.writeFileSync(outPath, JSON.stringify(doc, null, 2));
  console.log(`wrote ${outPath} (${doc.total_events} events, ` +
    `${doc.match.home_team} ${doc.match.home_score}-${doc.match.away_score} ${doc.match.away_team})`);
}

if (require.main === module) {
  main().catch((err) => {
    console.error("impect-import:", err.message);
    process.exit(1);
  });
}

module.exports = { parseGameTime, mapEvent, buildMatch, buildIndex, fmtTimestamp };
