#!/usr/bin/env node
/* Validates assets/decision_scenarios.json against the scenario-family schema
   (12 Dec 2026). Usage: node tools/validate-decision-scenarios.js [path]
   Checks: unique ids, known themes, pitch bounds, cue/option counts, exactly
   one strong option, validated flags present, family rungs 1/2/3 per theme,
   worked examples carry modelled reasoning, hypothetical labelling.
   Exit 1 with every violation listed; exit 0 prints the counts. */
const fs = require("node:fs");
const path = require("node:path");
const file = process.argv[2] ||
  path.join(__dirname, "..", "android/app/src/main/assets/decision_scenarios.json");
const THEMES = ["Pressing", "Final third", "Build-up", "Transition",
  "Game management", "Set pieces", "Reading the game"];
const VERDICTS = ["strong", "defensible", "risky"];
const errors = [];
const err = (id, msg) => errors.push(`${id}: ${msg}`);

const data = JSON.parse(fs.readFileSync(file, "utf8"));
const scenarios = data.scenarios;
if (!Array.isArray(scenarios)) { console.error("no scenarios array"); process.exit(1); }

const seen = new Set();
const rungsByTheme = {};
for (const s of scenarios) {
  const id = s.id || "(missing id)";
  if (!s.id) err(id, "missing id");
  if (seen.has(s.id)) err(id, "duplicate id");
  seen.add(s.id);
  if (!THEMES.includes(s.theme)) err(id, `unknown theme "${s.theme}"`);
  if (typeof s.validated !== "boolean") err(id, "validated flag missing/not boolean");
  if (!s.title || !s.setup || !s.question) err(id, "missing title/setup/question");
  if (!s.judgment) err(id, "missing judgment line");
  if (!Array.isArray(s.sources) || s.sources.length === 0) err(id, "no sources");
  for (const src of s.sources || []) {
    if (!src.id || !src.ref || !src.backs) err(id, "source missing id/ref/backs");
  }
  // Pitch bounds: x 0..100, y 0..64 (board coordinates used by PitchView).
  if (!Array.isArray(s.players) || s.players.length < 2) err(id, "fewer than 2 players");
  for (const p of s.players || []) {
    if (!(p.x >= 0 && p.x <= 100)) err(id, `player ${p.l} x=${p.x} outside 0..100`);
    if (!(p.y >= 0 && p.y <= 64)) err(id, `player ${p.l} y=${p.y} outside 0..64`);
    if (p.t !== "us" && p.t !== "them") err(id, `player ${p.l} team "${p.t}"`);
  }
  for (const a of s.arrows || []) {
    for (const k of ["x1", "x2"]) if (!(a[k] >= 0 && a[k] <= 100)) err(id, `arrow ${k}=${a[k]} outside pitch`);
    for (const k of ["y1", "y2"]) if (!(a[k] >= 0 && a[k] <= 64)) err(id, `arrow ${k}=${a[k]} outside pitch`);
  }
  const cues = s.cues || [];
  if (cues.length < 4 || cues.length > 6) err(id, `${cues.length} cues (want 4..6)`);
  const cueIds = new Set(cues.map(c => c.id));
  if (cueIds.size !== cues.length) err(id, "duplicate cue ids");
  const keyCues = cues.filter(c => c.key).length;
  if (keyCues < 2) err(id, `only ${keyCues} key cues`);
  if (keyCues === cues.length) err(id, "no distractor cue");
  for (const c of cues) if (!c.t || !c.why) err(id, `cue ${c.id} missing text/why`);

  const options = s.options || [];
  if (options.length < 3 || options.length > 4) err(id, `${options.length} options (want 3..4)`);
  const optIds = new Set(options.map(o => o.id));
  if (optIds.size !== options.length) err(id, "duplicate option ids");
  const strong = options.filter(o => o.v === "strong").length;
  if (strong !== 1) err(id, `${strong} strong options (want exactly 1)`);
  for (const o of options) {
    if (!VERDICTS.includes(o.v)) err(id, `option ${o.id} verdict "${o.v}"`);
    if (!o.t || !o.why || !o.cost) err(id, `option ${o.id} missing text/why/cost`);
  }
  for (const check of ["cue", "cost", "change", "opponent"]) {
    const kw = s.reasoningKeywords && s.reasoningKeywords[check];
    if (!Array.isArray(kw) || kw.length === 0) err(id, `reasoningKeywords.${check} empty`);
  }
  if (!s.depthPrompts || !s.depthPrompts.counterfactual || !s.depthPrompts.secondOrder)
    err(id, "missing depth prompts");

  // Family schema. Rung 0 = ungated supplement (data-grounded), exempt from
  // family completeness but still fully checked above.
  if (s.rung === undefined) err(id, "missing rung");
  if (s.rung >= 1) {
    if (!s.family) err(id, "family scenario without family id");
    if (typeof s.hypothetical !== "boolean") err(id, "hypothetical flag missing");
    (rungsByTheme[s.theme] = rungsByTheme[s.theme] || new Set()).add(s.rung);
    if (s.rung === 1) {
      const w = s.workedExample;
      if (!w) err(id, "rung 1 without workedExample");
      else {
        if (!optIds.has(w.optionId)) err(id, "workedExample optionId not an option");
        const opt = options.find(o => o.id === w.optionId);
        if (opt && opt.v !== "strong") err(id, "workedExample does not model the strong option");
        if (!w.reasoning || w.reasoning.length < 120) err(id, "workedExample reasoning too thin");
        if (!Array.isArray(w.cueWalk) || w.cueWalk.length < 2) err(id, "workedExample cueWalk too thin");
      }
    }
    if (s.rung === 3) {
      // Cold: options closer together — at least two non-strong options must be
      // defensible-or-better neighbours, not obvious throwaways.
      const close = options.filter(o => o.v === "defensible").length;
      if (close < 1) err(id, "cold scenario has no defensible neighbour option");
    }
  }
}
for (const theme of THEMES) {
  const rungs = rungsByTheme[theme] || new Set();
  for (const r of [1, 2, 3]) if (!rungs.has(r)) err(theme, `family missing rung ${r}`);
  const inTheme = scenarios.filter(s => s.theme === theme && s.rung >= 1).length;
  if (inTheme < 3) err(theme, `only ${inTheme} family scenarios (themeVerdicts needs >=2 attempted)`);
}

const authored = scenarios.filter(s => s.rung >= 1).length;
const supplements = scenarios.length - authored;
const validated = scenarios.filter(s => s.validated).length;
const hypothetical = scenarios.filter(s => s.hypothetical).length;
console.log(`${scenarios.length} scenarios (${authored} family/authored, ${supplements} supplement), ` +
  `${validated} validated, ${hypothetical} hypothetical, ${THEMES.length} themes`);
for (const theme of THEMES) {
  const n = scenarios.filter(s => s.theme === theme).length;
  console.log(`  ${theme}: ${n}`);
}
if (errors.length) {
  console.error(`\n${errors.length} violation(s):`);
  for (const e of errors) console.error("  " + e);
  process.exit(1);
}
console.log("schema OK");
