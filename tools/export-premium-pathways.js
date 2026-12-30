#!/usr/bin/env node
// Wire-all W1 exporter whitelist (2026-12-24): the premium-pathway
// content files are single-source in content/ and ship into the APK via
// the copySingleSourceAssets whitelist in android/app/build.gradle under
// the snake_case names below (C-20 pattern). This tool is the validation
// gate for that whitelist: EN+DE parity on every bilingual node, counts,
// cross-references (rubric/artefact/module/vocabulary ids), no proprietary
// school labels, no dead-end chains. `--write-assets <dir>` also copies
// the whitelisted files under their shipped names (for tests/tools that
// read assets directly); the APK itself is fed by Gradle, never by hand.
const fs = require("node:fs");
const path = require("node:path");

const WHITELIST = [
  ["licence-pathway.json", "licence_pathway.json"],
  ["tactical-pathway.json", "tactical_pathway.json"],
  ["glossary.json", "glossary.json"],
  ["graded-artefacts.json", "graded_artefacts.json"],
  ["level-descriptors.json", "level_descriptors.json"],
];
const BANNED = ["Barça", "Barca Innovation", "MBP", "Cruyff", "Frade",
  "Tactical Periodisation", "Coaches' Voice"];

function isBi(v) {
  return v && typeof v === "object" && typeof v.en === "string"
    && typeof v.de === "string" && Object.keys(v).length === 2;
}

function validate(contentDir) {
  const problems = [];
  const data = {};
  for (const [src] of WHITELIST) {
    const file = path.join(contentDir, src);
    if (!fs.existsSync(file)) { problems.push(`missing ${src}`); continue; }
    try { data[src] = JSON.parse(fs.readFileSync(file, "utf8")); }
    catch (e) { problems.push(`${src} does not parse: ${e.message}`); }
  }
  if (problems.length) return { problems, data };
  // EN+DE parity: every {en,de} node complete and non-empty; no lone
  // titleEn/definitionDe-style half-translated fields survive the merge.
  for (const [src] of WHITELIST) {
    const walk = (v, at) => {
      if (Array.isArray(v)) return v.forEach((x, i) => walk(x, `${at}[${i}]`));
      if (!v || typeof v !== "object") return;
      if ("en" in v || "de" in v) {
        if (!isBi(v) || !v.en.trim() || !v.de.trim())
          problems.push(`${src} ${at}: incomplete EN/DE pair`);
        // Untranslated leftover: a long identical pair is English shipped
        // as German (14 graded-artefact fields, fixed 2026-12-25).
        else if (v.en === v.de && v.en.length > 25)
          problems.push(`${src} ${at}: DE identical to EN (untranslated)`);
        return;
      }
      for (const [k, x] of Object.entries(v)) {
        if (/(En|De)$/.test(k) && !["termEn", "termDe"].includes(k))
          problems.push(`${src} ${at}.${k}: half-translated field`);
        walk(x, `${at}.${k}`);
      }
    };
    walk(data[src], "$");
    const text = JSON.stringify(data[src]);
    for (const label of BANNED)
      if (text.includes(label)) problems.push(`${src}: proprietary label ${label}`);
  }
  const lic = data["licence-pathway.json"];
  const tac = data["tactical-pathway.json"];
  const glo = data["glossary.json"];
  const gra = data["graded-artefacts.json"];
  const lad = data["level-descriptors.json"];
  const ids = (list) => new Set(list.map((x) => x.id));
  if (lic.levels.length !== 9) problems.push(`levels ${lic.levels.length} != 9`);
  if (lic.rubrics.length !== 8) problems.push(`rubrics ${lic.rubrics.length} != 8`);
  if (lic.artefacts.length !== 11) problems.push(`licence artefacts ${lic.artefacts.length} != 11`);
  if (tac.modules.length !== 12) problems.push(`modules ${tac.modules.length} != 12`);
  if (tac.artefacts.length !== 5) problems.push(`tactical artefacts ${tac.artefacts.length} != 5`);
  if (tac.flows.length !== 4) problems.push(`flows ${tac.flows.length} != 4`);
  if (gra.artefacts.length !== 8) problems.push(`graded artefacts ${gra.artefacts.length} != 8`);
  if (glo.terms.length !== 133) problems.push(`glossary terms ${glo.terms.length} != 133`);
  const levelIds = ids(lic.levels), rubricIds = ids(lic.rubrics);
  const moduleIds = ids(tac.modules), tactArtIds = ids(tac.artefacts);
  const termIds = ids(glo.terms);
  for (const lv of lic.levels) {
    if (lv.classroom + lv.practice !== lv.minHours)
      problems.push(`${lv.id}: classroom+practice != minHours`);
    if (!lv.checks.length) problems.push(`${lv.id}: no readiness checks`);
    if (lv.nextLevelId && !levelIds.has(lv.nextLevelId))
      problems.push(`${lv.id}: next level ${lv.nextLevelId} unknown`);
  }
  for (const a of lic.artefacts) {
    if (!rubricIds.has(a.rubricId)) problems.push(`${a.id}: rubric ${a.rubricId} unknown`);
    for (const l of a.levels) if (!levelIds.has(l)) problems.push(`${a.id}: level ${l} unknown`);
    if (!a.flow.length || !a.template.length) problems.push(`${a.id}: empty flow/template`);
  }
  // Module chain visits all 12, ends at a terminal artefact: no dead end.
  const visited = [];
  let cur = tac.modules.find((m) => m.order === 1);
  while (cur && !visited.includes(cur.id)) {
    visited.push(cur.id);
    if (!tactArtIds.has(cur.artefactId)) problems.push(`${cur.id}: artefact ${cur.artefactId} unknown`);
    for (const v of cur.vocabularyIds)
      if (!termIds.has(v)) problems.push(`${cur.id}: vocabulary ${v} not in glossary`);
    if (!cur.lessonLinks.length) problems.push(`${cur.id}: no lesson links`);
    cur = cur.nextModuleId ? tac.modules.find((m) => m.id === cur.nextModuleId) : null;
  }
  if (visited.length !== 12) problems.push(`module chain visits ${visited.length}/12`);
  const last = tac.modules.find((m) => m.id === visited[visited.length - 1]);
  if (!last || !tactArtIds.has(last.terminalArtefactId || ""))
    problems.push("module chain has no terminal artefact");
  for (const f of tac.flows) {
    for (const s of f.steps) if (!moduleIds.has(s)) problems.push(`${f.id}: step ${s} unknown`);
    if (!tactArtIds.has(f.nextAfterTerminal))
      problems.push(`${f.id}: terminal ${f.nextAfterTerminal} unknown`);
  }
  // Specialist mini-tracks (content-depth 2026-12-24): 6 tracks, 48 modules,
  // 15 artefacts, every chain visits all its modules and ends in an artefact,
  // vocabulary/lesson references resolve. Previously unvalidated here.
  const specArtIds = ids(lic.specialistArtefacts || []);
  const specMods = (lic.specialistTracks || []).flatMap((t) => t.modules);
  if ((lic.specialistTracks || []).length !== 6)
    problems.push(`specialist tracks ${(lic.specialistTracks || []).length} != 6`);
  if (specMods.length !== 48) problems.push(`specialist modules ${specMods.length} != 48`);
  if (specArtIds.size !== 15) problems.push(`specialist artefacts ${specArtIds.size} != 15`);
  if ((lic.workedExamples || []).length !== 12)
    problems.push(`worked examples ${(lic.workedExamples || []).length} != 12`);
  for (const t of lic.specialistTracks || []) {
    const seen = []; let cur = t.modules.find((m) => m.order === 1);
    while (cur && !seen.includes(cur.id)) {
      seen.push(cur.id);
      if (!specArtIds.has(cur.artefactId)) problems.push(`${cur.id}: artefact ${cur.artefactId} unknown`);
      for (const v of cur.vocabularyIds) if (!termIds.has(v)) problems.push(`${cur.id}: vocabulary ${v} not in glossary`);
      if (!cur.lessonLinks.length) problems.push(`${cur.id}: no lesson links`);
      cur = cur.nextModuleId ? t.modules.find((m) => m.id === cur.nextModuleId) : null;
    }
    if (seen.length !== t.modules.length)
      problems.push(`${t.trackId}: chain visits ${seen.length}/${t.modules.length}`);
    const lastM = t.modules.find((m) => m.id === seen[seen.length - 1]);
    if (!lastM || !specArtIds.has(lastM.terminalArtefactId || ""))
      problems.push(`${t.trackId}: chain has no terminal artefact`);
  }
  // Skill ladder (cloud-green 2026-12-25): 20 skills x Foundation/C/B-A/Pro,
  // two observable behaviours per level; EN+DE parity is enforced by the
  // bilingual walk above (schema v2 {en,de} pairs, notes included).
  const skillIds = Object.keys(lad.skills || {});
  if (skillIds.length !== 20) problems.push(`ladder skills ${skillIds.length} != 20`);
  for (const id of skillIds) {
    const skill = lad.skills[id];
    const levelNames = Object.keys(skill.levels || {});
    if (JSON.stringify(levelNames) !== JSON.stringify(["Foundation", "C", "B-A", "Pro"]))
      problems.push(`${id}: ladder levels ${levelNames}`);
    for (const name of levelNames)
      if ((skill.levels[name].behaviours || []).length !== 2)
        problems.push(`${id} ${name}: behaviours != 2`);
  }
  // Glossary next step: every term links to lessons or modules, and every
  // module id is a specialist module or a data-analysis slug the screen
  // routes to the data-depth hub. No dead-end terms.
  const specIds = new Set(specMods.map((m) => m.id));
  const DATA_SLUGS = new Set(["action-value-xt-vaep", "benchmark-percentile",
    "chance-vs-finishing", "cohort-pitfalls", "gk-post-shot",
    "opponent-adjustment", "pressing-ppda", "progression-tilt", "read-xg",
    "reading-tracking", "sample-uncertainty"]);
  for (const t of glo.terms) {
    if (!t.lessons.length && !t.analysisModules.length)
      problems.push(`glossary ${t.id}: no lesson or module next step`);
    for (const m of t.analysisModules)
      if (!specIds.has(m) && !DATA_SLUGS.has(m))
        problems.push(`glossary ${t.id}: module ${m} unresolved`);
  }
  const seenTerms = new Set();
  for (const t of glo.terms) {
    const key = t.termDe.toLowerCase();
    if (seenTerms.has(key)) problems.push(`glossary duplicate ${t.termDe}`);
    seenTerms.add(key);
  }
  for (const a of gra.artefacts)
    if (!a.flow.length || !a.template.length || !a.lessonLinks.length)
      problems.push(`${a.id}: empty flow/template/lessonLinks`);
  return { problems, data };
}

if (require.main === module) {
  const root = path.join(__dirname, "..");
  const { problems } = validate(path.join(root, "content"));
  if (problems.length) {
    console.error("premium pathways export refused:\n" + problems.join("\n"));
    process.exit(1);
  }
  const writeAt = process.argv.indexOf("--write-assets");
  if (writeAt >= 0) {
    const dir = process.argv[writeAt + 1];
    fs.mkdirSync(dir, { recursive: true });
    for (const [src, shipped] of WHITELIST)
      fs.copyFileSync(path.join(root, "content", src), path.join(dir, shipped));
    console.log(`wrote ${WHITELIST.length} whitelisted assets to ${dir}`);
  }
  console.log("premium pathways whitelist OK: "
    + WHITELIST.map(([s, a]) => `${s} -> ${a}`).join(", "));
}

module.exports = { WHITELIST, validate };
