#!/usr/bin/env node
/* Generate DecisionEngine scenarios from a StatsBomb match file (Dec 3 2026, Lane 6 deepening 2).
   Usage:
     node tools/generate-statsbomb-scenarios.js --in <match-file.json> --out <scenarios.json> \
       --label "France v Croatia, 2018 World Cup final" --sample-note "78 of 2,978 events"

   The input is a normalized match file (as written by tools/statsbomb-import.js) or a raw
   StatsBomb events file; both parse through js/statsbomb.js. The output is DecisionEngine
   JSON ({ version, generated, match, scenarios }) that loads straight into the Decision
   Trainer alongside assets/decision_scenarios.json — see
   docs/video-data-study/deepening-2-2026-12-03.md for the merge step.

   The scenarios are computed from the events, never hand-written: the best chance per team,
   each set-piece pattern with 2+ shots, each team's defensive line (5+ actions), the
   longest carry (or the fact that none was progressive), each tempo swing, passing lane
   and first press that met the ball (deepening 3), and the progressive-pass leader,
   finishing against the chances and pass direction (deepening 4) — each only when the
   data genuinely supports it. A trimmed sample stays labelled
   as a sample in every scenario's source, and no scenario reads the event before or after
   a moment — adjacency in a trimmed file is not adjacency in the match. */
const fs = require("node:fs");
const path = require("node:path");

function arg(name, fallback) {
  const i = process.argv.indexOf(name);
  return i >= 0 && i + 1 < process.argv.length ? process.argv[i + 1] : fallback;
}

const inFile = arg("--in", "");
const outFile = arg("--out", "");
const label = arg("--label", "");
const sampleNote = arg("--sample-note", "");
if (!inFile || !outFile) {
  console.error("usage: node tools/generate-statsbomb-scenarios.js --in <match-file.json> --out <scenarios.json> [--label <label>] [--sample-note <note>]");
  process.exit(2);
}

const SB = new Function(
  fs.readFileSync(path.join(__dirname, "..", "js", "statsbomb.js"), "utf8") + "\nreturn StatsBomb;"
)();
const file = JSON.parse(fs.readFileSync(inFile, "utf8"));
const { match, events } = SB.parseMatchFile(file);
const home = (match && (match.home_team || match.homeTeam)) || "";
const away = (match && (match.away_team || match.awayTeam)) || "";
const scenarios = SB.scenarios(events, home, away, label || `${home} v ${away}`, sampleNote);
const out = {
  version: 1,
  generated: "tools/generate-statsbomb-scenarios.js from StatsBomb Open Data (sample file, see sources)",
  match: label || `${home} v ${away}`,
  scenarios,
};
fs.mkdirSync(path.dirname(outFile), { recursive: true });
fs.writeFileSync(outFile, JSON.stringify(out, null, 1) + "\n");
console.log(`wrote ${scenarios.length} scenarios from ${events.length} events to ${outFile}`);
for (const s of scenarios) console.log(` - ${s.id} :: ${s.title}`);
