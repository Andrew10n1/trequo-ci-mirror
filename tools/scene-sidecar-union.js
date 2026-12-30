#!/usr/bin/env node
/* Scene sidecar union — resolves "both sides added scenes" merges on
   content/scene-pitch.json, content/scene-visuals.json and content/real-match-anchors.json
   without hand-editing the JSON.

   Every visual lane appends to the same sidecar, so a git merge of two lanes conflicts on
   whole entries even when the two lanes never touch the same lesson. This tool takes the two
   versions of a sidecar and unions them by lesson and scene index:

     node tools/scene-sidecar-union.js --ours <base.json> --theirs <lane.json> --out <merged.json>

   Exit 0 when the union is unambiguous, exit 1 when the two sides changed the same lesson and
   scene (the conflict is printed with its path, the base entry is kept, and nothing is written
   unless --allow-conflicts is given), exit 3 when the file is not a scene sidecar at all
   (content/real-match-anchors.json is a coverage ledger and has to be merged by hand).
   It never invents a scene: a conflict always needs a human.

   Merge a lane: fetch both sides, run this with --out content/scene-pitch.json, then run
   `npm run build` so android/app/src/main/assets/curriculum.json picks the union up. */
"use strict";

const fs = require("node:fs");

const SCENE_MAPS = new Set(["visuals", "exercises", "anchors"]);
/** Rewritten on every merge by whoever lands the union; keeping the base text is not a conflict. */
const DERIVED_KEYS = new Set(["coverage", "note"]);

function deepEqual(a, b) {
  return JSON.stringify(a) === JSON.stringify(b);
}

function isPlainObject(value) {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

/** Union one sidecar object against another. Returns { merged, stats, conflicts, warnings }. */
function unionSidecar(ours, theirs) {
  const conflicts = [];
  const warnings = [];
  const stats = { lessonsAdded: 0, lessonsKept: 0, entriesAdded: 0, entriesKept: 0 };
  const merged = {};

  for (const key of new Set([...Object.keys(ours), ...Object.keys(theirs)])) {
    const inOurs = Object.prototype.hasOwnProperty.call(ours, key);
    const inTheirs = Object.prototype.hasOwnProperty.call(theirs, key);
    if (inOurs && !inTheirs) {
      merged[key] = ours[key];
      continue;
    }
    if (!inOurs) {
      merged[key] = theirs[key];
      continue;
    }
    if (deepEqual(ours[key], theirs[key])) {
      merged[key] = ours[key];
      continue;
    }
    if (SCENE_MAPS.has(key) && isPlainObject(ours[key]) && isPlainObject(theirs[key])) {
      merged[key] = unionSceneMap(ours[key], theirs[key], key, conflicts, stats);
      continue;
    }
    if (DERIVED_KEYS.has(key)) {
      warnings.push({ path: key, reason: "derived text: kept the base, regenerate it after the merge" });
      merged[key] = ours[key];
      continue;
    }
    conflicts.push({ path: key, reason: "both sides changed this top-level value" });
    merged[key] = ours[key];
  }

  return { merged, stats, conflicts, warnings };
}

function unionSceneMap(ours, theirs, prefix, conflicts, stats) {
  const merged = {};
  for (const lessonId of new Set([...Object.keys(ours), ...Object.keys(theirs)])) {
    const inOurs = Object.prototype.hasOwnProperty.call(ours, lessonId);
    const inTheirs = Object.prototype.hasOwnProperty.call(theirs, lessonId);
    if (inOurs && !inTheirs) {
      merged[lessonId] = ours[lessonId];
      stats.lessonsKept += 1;
      continue;
    }
    if (!inOurs) {
      merged[lessonId] = theirs[lessonId];
      stats.lessonsAdded += 1;
      continue;
    }
    if (deepEqual(ours[lessonId], theirs[lessonId])) {
      merged[lessonId] = ours[lessonId];
      continue;
    }
    if (!isPlainObject(ours[lessonId]) || !isPlainObject(theirs[lessonId])) {
      conflicts.push({ path: `${prefix}.${lessonId}`, reason: "both sides changed this lesson" });
      merged[lessonId] = ours[lessonId];
      continue;
    }
    merged[lessonId] = unionScenes(ours[lessonId], theirs[lessonId], `${prefix}.${lessonId}`, conflicts, stats);
  }
  return merged;
}

function unionScenes(ours, theirs, prefix, conflicts, stats) {
  const merged = {};
  for (const sceneIndex of new Set([...Object.keys(ours), ...Object.keys(theirs)])) {
    const inOurs = Object.prototype.hasOwnProperty.call(ours, sceneIndex);
    const inTheirs = Object.prototype.hasOwnProperty.call(theirs, sceneIndex);
    if (inOurs && !inTheirs) {
      merged[sceneIndex] = ours[sceneIndex];
      continue;
    }
    if (!inOurs) {
      merged[sceneIndex] = theirs[sceneIndex];
      stats.entriesAdded += 1;
      continue;
    }
    if (deepEqual(ours[sceneIndex], theirs[sceneIndex])) {
      merged[sceneIndex] = ours[sceneIndex];
      stats.entriesKept += 1;
      continue;
    }
    conflicts.push({ path: `${prefix}.${sceneIndex}`, reason: "both sides changed this scene" });
    merged[sceneIndex] = ours[sceneIndex];
  }
  return merged;
}

function parseArgs(argv) {
  const args = { ours: "", theirs: "", out: "", json: false, allowConflicts: false };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === "--ours") args.ours = argv[++i];
    else if (arg === "--theirs") args.theirs = argv[++i];
    else if (arg === "--out") args.out = argv[++i];
    else if (arg === "--json") args.json = true;
    else if (arg === "--allow-conflicts") args.allowConflicts = true;
    else if (arg === "--help" || arg === "-h") args.help = true;
    else throw new Error(`unknown argument: ${arg}`);
  }
  return args;
}

function readSidecar(file) {
  let parsed;
  try {
    parsed = JSON.parse(fs.readFileSync(file, "utf8"));
  } catch (error) {
    throw new Error(`${file}: ${error.message}`);
  }
  if (!isPlainObject(parsed)) throw new Error(`${file}: expected a JSON object`);
  return parsed;
}

/** True when the object is a scene sidecar (a lesson -> scene map) rather than a ledger. */
function hasSceneMap(sidecar) {
  return Object.keys(sidecar).some((key) => SCENE_MAPS.has(key) && isPlainObject(sidecar[key]));
}

function main(argv) {
  let args;
  try {
    args = parseArgs(argv);
  } catch (error) {
    console.error(`scene-sidecar-union: ${error.message}`);
    return 2;
  }
  if (args.help || !args.ours || !args.theirs) {
    console.log("usage: node tools/scene-sidecar-union.js --ours <base.json> --theirs <lane.json> [--out <merged.json>] [--json] [--allow-conflicts]");
    return args.help ? 0 : 2;
  }

  let ours;
  let theirs;
  try {
    ours = readSidecar(args.ours);
    theirs = readSidecar(args.theirs);
  } catch (error) {
    console.error(`scene-sidecar-union: ${error.message}`);
    return 2;
  }

  if (!hasSceneMap(ours) && !hasSceneMap(theirs)) {
    console.error("scene-sidecar-union: neither side has a visuals/exercises/anchors scene map; this looks like a ledger and has to be merged by hand");
    return 3;
  }

  const { merged, stats, conflicts, warnings } = unionSidecar(ours, theirs);
  if (args.out && (conflicts.length === 0 || args.allowConflicts)) {
    fs.writeFileSync(args.out, `${JSON.stringify(merged, null, 2)}\n`);
  }

  if (args.json) {
    console.log(JSON.stringify({ stats, conflicts, warnings, wrote: args.out && (conflicts.length === 0 || args.allowConflicts) ? args.out : "" }));
  } else {
    console.log(`scene-sidecar-union: +${stats.lessonsAdded} lessons, +${stats.entriesAdded} scenes, kept ${stats.entriesKept} shared scenes`);
    for (const warning of warnings) console.log(`  note ${warning.path}: ${warning.reason}`);
    for (const conflict of conflicts) console.log(`  conflict ${conflict.path}: ${conflict.reason} (kept the base entry)`);
    if (args.out && conflicts.length && !args.allowConflicts) {
      console.log(`  ${args.out} not written: resolve the conflicts above, or pass --allow-conflicts to write the base side`);
    }
  }
  return conflicts.length === 0 || args.allowConflicts ? 0 : 1;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));

module.exports = { unionSidecar, parseArgs, hasSceneMap };
