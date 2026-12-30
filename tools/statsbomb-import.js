/* StatsBomb open-data import (Dec 3 2026, Lane 1 — video + data study).
   Downloads the free StatsBomb open data (competitions -> matches -> events, from
   github.com/hudl/open-data), normalizes it with js/statsbomb.js, and writes it to local
   storage as JSON the app reads. No dependencies beyond Node itself; no key, no account.
   Source is attributed in every file written; see docs/video-data-study/statsbomb-format.md.

   Usage (run from the repo root):
     node tools/statsbomb-import.js --list
       List competitions and seasons.
     node tools/statsbomb-import.js --matches <competitionId> <seasonId>
       List matches (id, date, teams, score, stage) for one competition-season.
     node tools/statsbomb-import.js --download <competitionId> <seasonId> <matchId> [--out <dir>]
       Fetch one full match and write <out>/<matchId>.json (default out: ./statsbomb-downloads).
       The full file stays out of the repo: it is local storage, fetched on demand.
     node tools/statsbomb-import.js --sample <rawEvents.json> <out.json> --meta <match.json>
       Rebuild the bundled trimmed sample from a downloaded raw events file: every shot plus
       the first 30 passes, 10 carries, 5 duels, 5 ball recoveries and 5 clearances, in match
       order, with freeze_frame and related_events dropped. This is how the file in
       android/app/src/main/assets/statsbomb/ was produced; re-run it to reproduce it.

   The bundled sample is a subset on purpose: the full 2018 World Cup final is 2,978 events and
   ~2.5 MB raw, and the repo already carries a 7.9 MB curriculum asset. Ship small, fetch full. */

const fs = require("node:fs");
const path = require("node:path");
const https = require("node:https");

const BASE = "https://raw.githubusercontent.com/statsbomb/open-data/master/data";
const SOURCE = "StatsBomb Open Data";
const SOURCE_URL = "https://github.com/hudl/open-data";

function loadParser() {
  const source = fs.readFileSync(path.join(__dirname, "..", "js", "statsbomb.js"), "utf8");
  return new Function(`${source}\n; return StatsBomb;`)();
}

/* Ids come from argv and land in both a URL path and an output filename:
   only plain non-negative integers are ids, anything else (../, slashes)
   is refused before it can traverse either. */
function validId(value) {
  return /^\d+$/.test(String(value ?? ""));
}
function requireIds(...values) {
  for (const v of values) if (!validId(v)) throw new Error(`invalid numeric id: ${v}`);
}

function competitionsUrl() {
  return `${BASE}/competitions.json`;
}

function matchesUrl(competitionId, seasonId) {
  return `${BASE}/matches/${competitionId}/${seasonId}.json`;
}

function eventsUrl(matchId) {
  return `${BASE}/events/${matchId}.json`;
}

function lineupsUrl(matchId) {
  return `${BASE}/lineups/${matchId}.json`;
}

/* GET a JSON document over https, following up to 3 redirects. Rejects on non-200 or bad JSON. */
function fetchJson(url, redirects = 3) {
  return new Promise((resolve, reject) => {
    https.get(url, { headers: { "User-Agent": "trequo-statsbomb-import" } }, (res) => {
      if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location && redirects > 0) {
        res.resume();
        fetchJson(res.headers.location, redirects - 1).then(resolve, reject);
        return;
      }
      if (res.statusCode !== 200) {
        res.resume();
        reject(new Error(`StatsBomb download failed: ${url} -> HTTP ${res.statusCode}`));
        return;
      }
      let body = "";
      res.setEncoding("utf8");
      res.on("data", (chunk) => { body += chunk; });
      res.on("end", () => {
        try {
          resolve(JSON.parse(body));
        } catch (e) {
          reject(new Error(`StatsBomb download failed: ${url} is not JSON (${e.message})`));
        }
      });
    }).on("error", (e) => reject(new Error(`StatsBomb download failed: ${url} (${e.message})`)));
  });
}

const TOP_FIELDS = ["id", "index", "period", "timestamp", "minute", "second", "type",
  "possession", "possession_team", "play_pattern", "team", "player", "position", "location"];
const SUB_FIELDS = ["pass", "shot", "carry", "duel", "dribble", "clearance", "interception",
  "goalkeeper", "foul_committed", "foul_won", "ball_recovery", "block", "miscontrol"];

function trimEvent(raw) {
  const out = {};
  for (const key of TOP_FIELDS) if (raw[key] !== undefined) out[key] = raw[key];
  for (const key of SUB_FIELDS) {
    if (raw[key] && typeof raw[key] === "object") {
      const sub = { ...raw[key] };
      delete sub.freeze_frame;
      out[key] = sub;
    }
  }
  return out;
}

/* The trimmed sample: every shot, then the first N of each other on-ball type, in match order.
   Defaults reproduce the bundled sample (30 passes, 10 carries, 5 duels, 5 recoveries, 5 clearances). */
function trimSample(rawEvents, meta, options = {}) {
  if (!Array.isArray(rawEvents)) throw new Error("raw events must be a JSON array");
  const take = {
    Pass: options.passes === undefined ? 30 : options.passes,
    Carry: options.carries === undefined ? 10 : options.carries,
    Duel: options.duels === undefined ? 5 : options.duels,
    "Ball Recovery": options.recoveries === undefined ? 5 : options.recoveries,
    Clearance: options.clearances === undefined ? 5 : options.clearances,
  };
  const seen = {};
  const picked = [];
  for (const raw of rawEvents) {
    if (!raw || !raw.type) continue;
    const type = raw.type.name;
    if (type === "Shot") {
      picked.push(raw);
      continue;
    }
    if (take[type] !== undefined) {
      seen[type] = (seen[type] || 0) + 1;
      if (seen[type] <= take[type]) picked.push(raw);
    }
  }
  picked.sort((a, b) => (a.index || 0) - (b.index || 0));
  return {
    format: "statsbomb-sample.v1",
    sample: true,
    source: SOURCE,
    source_url: SOURCE_URL,
    attribution: `Event data: ${SOURCE} (${SOURCE_URL}). Free open data; see docs/video-data-study/statsbomb-format.md for terms.`,
    match: meta || null,
    full_event_count: rawEvents.length,
    sample_event_count: picked.length,
    sample_note: "Trimmed sample: every shot plus the first passes, carries, duels, ball recoveries and clearances of the full file, in match order. Fields are trimmed to what the pitch visuals need; freeze_frame and related_events are dropped.",
    events: picked.map(trimEvent),
  };
}

/* A raw events array -> the normalized match file the Java store reads (StatsBombStore).
   meta is the match row from the matches file (id, date, teams, scores, stage) or null. */
function normalizeMatch(rawEvents, meta) {
  const parser = loadParser();
  const { events, skipped } = parser.parseEvents(rawEvents);
  const summary = parser.summary(events);
  const match = meta ? {
    id: meta.match_id,
    date: meta.match_date,
    competition: meta.competition ? meta.competition.competition_name : "",
    season: meta.season ? meta.season.season_name : "",
    stage: meta.competition_stage ? meta.competition_stage.name : "",
    home_team: meta.home_team ? meta.home_team.home_team_name : "",
    away_team: meta.away_team ? meta.away_team.away_team_name : "",
    home_score: meta.home_score === undefined ? null : meta.home_score,
    away_score: meta.away_score === undefined ? null : meta.away_score,
  } : null;
  return {
    format: "statsbomb-normalized.v1",
    sample: false,
    source: SOURCE,
    source_url: SOURCE_URL,
    attribution: `Event data: ${SOURCE} (${SOURCE_URL}). Free open data; see docs/video-data-study/statsbomb-format.md for terms.`,
    match,
    total_events: Array.isArray(rawEvents) ? rawEvents.length : 0,
    parsed_events: events.length,
    skipped_events: skipped,
    summary: {
      shots: summary.shots, goals: summary.goals,
      xg_total: summary.xgTotal, passes: summary.passes,
      complete_passes: summary.completePasses,
    },
    events,
  };
}

function matchMeta(matches, matchId) {
  return (Array.isArray(matches) ? matches : []).find((m) => m && m.match_id === Number(matchId)) || null;
}

function printCompetitions(list) {
  for (const c of list) {
    console.log(`${c.competition_id} ${c.season_id}  ${c.competition_name} — ${c.season_name} (${c.country_name})`);
  }
}

function printMatches(list) {
  for (const m of list) {
    const stage = m.competition_stage ? ` · ${m.competition_stage.name}` : "";
    console.log(`${m.match_id}  ${m.match_date}  ${m.home_team.home_team_name} ${m.home_score}-${m.away_score} ${m.away_team.away_team_name}${stage}`);
  }
}

async function main(argv) {
  const args = argv.slice(2);
  const flag = args[0];
  if (flag === "--list") {
    printCompetitions(await fetchJson(competitionsUrl()));
    return;
  }
  if (flag === "--matches") {
    if (!args[1] || !args[2]) throw new Error("usage: --matches <competitionId> <seasonId>");
    requireIds(args[1], args[2]);
    printMatches(await fetchJson(matchesUrl(args[1], args[2])));
    return;
  }
  if (flag === "--download") {
    if (!args[1] || !args[2] || !args[3]) throw new Error("usage: --download <competitionId> <seasonId> <matchId> [--out <dir>]");
    requireIds(args[1], args[2], args[3]);
    const outIdx = args.indexOf("--out");
    const outDir = outIdx >= 0 && args[outIdx + 1] ? args[outIdx + 1] : path.join(process.cwd(), "statsbomb-downloads");
    const matches = await fetchJson(matchesUrl(args[1], args[2]));
    const meta = matchMeta(matches, args[3]);
    if (!meta) throw new Error(`match ${args[3]} not found in competition ${args[1]} season ${args[2]}`);
    const rawEvents = await fetchJson(eventsUrl(args[3]));
    const normalized = normalizeMatch(rawEvents, meta);
    fs.mkdirSync(outDir, { recursive: true });
    const outPath = path.join(outDir, `${args[3]}.json`);
    fs.writeFileSync(outPath, JSON.stringify(normalized, null, 1) + "\n");
    console.log(`Wrote ${normalized.parsed_events} parsed events (${normalized.total_events} raw, ${normalized.skipped_events} skipped) to ${outPath}`);
    console.log(`Match: ${meta.home_team.home_team_name} ${meta.home_score}-${meta.away_score} ${meta.away_team.away_team_name} — ${meta.competition.competition_name} ${meta.season.season_name}`);
    return;
  }
  if (flag === "--sample") {
    if (!args[1] || !args[2]) throw new Error("usage: --sample <rawEvents.json> <out.json> --meta <match.json>");
    const metaIdx = args.indexOf("--meta");
    const rawEvents = JSON.parse(fs.readFileSync(args[1], "utf8"));
    const meta = metaIdx >= 0 && args[metaIdx + 1]
      ? JSON.parse(fs.readFileSync(args[metaIdx + 1], "utf8"))
      : null;
    const sample = trimSample(rawEvents, meta);
    fs.mkdirSync(path.dirname(path.resolve(args[2])), { recursive: true });
    fs.writeFileSync(args[2], JSON.stringify(sample, null, 1) + "\n");
    console.log(`Wrote trimmed sample: ${sample.sample_event_count} of ${sample.full_event_count} events to ${args[2]}`);
    return;
  }
  console.log("StatsBomb open-data import. Usage:");
  console.log("  node tools/statsbomb-import.js --list");
  console.log("  node tools/statsbomb-import.js --matches <competitionId> <seasonId>");
  console.log("  node tools/statsbomb-import.js --download <competitionId> <seasonId> <matchId> [--out <dir>]");
  console.log("  node tools/statsbomb-import.js --sample <rawEvents.json> <out.json> --meta <match.json>");
  console.log(`Source: ${SOURCE} (${SOURCE_URL}).`);
}

if (require.main === module) {
  main(process.argv).catch((e) => {
    console.error(e.message);
    process.exit(1);
  });
}

module.exports = {
  BASE, SOURCE, SOURCE_URL, loadParser, fetchJson,
  competitionsUrl, matchesUrl, eventsUrl, lineupsUrl, validId,
  trimEvent, trimSample, normalizeMatch, matchMeta,
};
