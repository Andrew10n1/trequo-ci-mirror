#!/usr/bin/env node
"use strict";
// Curriculum freshness gate (curriculum-freshness lane, 2026-12-25).
//
// The shipped android asset is a GENERATED file (tools/export-curriculum.js
// over js/tracks*.js + content/ sidecars + docs/redesign mapping docs), but
// nothing checked that the committed asset still matched the exporter. It
// drifted badly: visualAuthoredScene 0/570 shipped vs 570/570 regenerated,
// collections 1 vs 5, exportWhitelist absent vs 20 entries, and the B/A
// licence migration unapplied in the asset (t10 10 vs 95, t11 55 vs 140;
// only the runtime overlay masked that one). Every exporter/sidecar change
// since the last regeneration was silently inert in the app.
//
// This gate regenerates the curriculum to a temp file (the shipped asset is
// never touched) and deep-compares parsed JSON: object key order is ignored,
// array order is not. Any difference is stale and exits 1 with a per-key
// summary naming exactly which regenerated keys/counts the asset is missing,
// so the fix is always the same: run the exporter, land the regenerated
// asset in the same candidate as the source change.
//
// Usage:
//   node tools/check-curriculum-freshness.js [--asset PATH]
//                                            [--regenerated PATH] [--json]
// --regenerated compares against an already-generated file instead of
// spawning the exporter (tests, integrator pre-generated candidates).
// Exit codes: 0 fresh, 1 stale, 2 usage / IO / exporter failure.
const cp = require("node:child_process");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");

const root = path.join(__dirname, "..");
const DEFAULT_ASSET = path.join(
  root, "android", "app", "src", "main", "assets", "curriculum.json");
const EXPORTER = path.join(__dirname, "export-curriculum.js");

function deepEqual(a, b) {
  if (a === b) return true;
  if (typeof a !== typeof b || a === null || b === null) return false;
  if (Array.isArray(a) || Array.isArray(b)) {
    return Array.isArray(a) && Array.isArray(b) && a.length === b.length
      && a.every((v, i) => deepEqual(v, b[i]));
  }
  if (typeof a === "object") {
    const ka = Object.keys(a);
    const kb = Object.keys(b);
    return ka.length === kb.length
      && ka.every((k) => Object.prototype.hasOwnProperty.call(b, k)
        && deepEqual(a[k], b[k]));
  }
  return false;
}

const own = (obj, key) => !!obj && Object.prototype.hasOwnProperty.call(obj, key);
const sorted = (iterable) => [...iterable].sort();

function compareCurriculum(shipped, regenerated) {
  const summary = {
    fresh: true,
    topLevel: { onlyShipped: [], onlyRegenerated: [], differing: [] },
    lessons: {
      shipped: 0, regenerated: 0, onlyShipped: [], onlyRegenerated: [],
      differing: 0, identical: 0, keyPresence: {}, keyDiffering: {},
    },
    tracks: { shipped: 0, regenerated: 0, differing: {} },
    collections: { shippedIds: [], regeneratedIds: [] },
    exportWhitelist: { shipped: 0, regenerated: 0 },
    boardTemplates: { differing: [] },
  };
  const stale = () => { summary.fresh = false; };

  const shippedKeys = new Set(Object.keys(shipped || {}));
  const regeneratedKeys = new Set(Object.keys(regenerated || {}));
  summary.topLevel.onlyShipped = sorted([...shippedKeys].filter((k) => !regeneratedKeys.has(k)));
  summary.topLevel.onlyRegenerated = sorted([...regeneratedKeys].filter((k) => !shippedKeys.has(k)));
  if (summary.topLevel.onlyShipped.length || summary.topLevel.onlyRegenerated.length) stale();

  // Lessons: id sets, per-lesson deep equality, and per-key presence /
  // differing counts so a missing regenerated key (visualAuthoredScene,
  // licenceMigration, ...) is named with its exact coverage on both sides.
  const shippedLessons = (shipped && shipped.lessons) || {};
  const regeneratedLessons = (regenerated && regenerated.lessons) || {};
  summary.lessons.shipped = Object.keys(shippedLessons).length;
  summary.lessons.regenerated = Object.keys(regeneratedLessons).length;
  summary.lessons.onlyShipped = sorted(Object.keys(shippedLessons)
    .filter((id) => !own(regeneratedLessons, id)));
  summary.lessons.onlyRegenerated = sorted(Object.keys(regeneratedLessons)
    .filter((id) => !own(shippedLessons, id)));
  if (summary.lessons.onlyShipped.length || summary.lessons.onlyRegenerated.length) stale();
  const presence = new Map();
  for (const [lessons, side] of [[shippedLessons, 0], [regeneratedLessons, 1]])
    for (const lesson of Object.values(lessons))
      for (const key of Object.keys(lesson || {})) {
        if (!presence.has(key)) presence.set(key, [0, 0]);
        presence.get(key)[side]++;
      }
  for (const [key, counts] of [...presence.entries()].sort())
    if (counts[0] !== counts[1]) summary.lessons.keyPresence[key] = counts;
  for (const id of Object.keys(shippedLessons)) {
    if (!own(regeneratedLessons, id)) continue;
    const a = shippedLessons[id] || {};
    const b = regeneratedLessons[id] || {};
    if (deepEqual(a, b)) { summary.lessons.identical++; continue; }
    summary.lessons.differing++;
    stale();
    for (const key of new Set([...Object.keys(a), ...Object.keys(b)]))
      if (!deepEqual(a[key], b[key]))
        summary.lessons.keyDiffering[key] = (summary.lessons.keyDiffering[key] || 0) + 1;
  }

  // Tracks: lesson counts per track id (the B/A migration shows up here),
  // plus deep equality for everything else a track carries.
  const shippedTracks = new Map(((shipped && shipped.tracks) || []).map((t) => [t.id, t]));
  const regeneratedTracks = new Map(((regenerated && regenerated.tracks) || []).map((t) => [t.id, t]));
  summary.tracks.shipped = shippedTracks.size;
  summary.tracks.regenerated = regeneratedTracks.size;
  for (const id of sorted(new Set([...shippedTracks.keys(), ...regeneratedTracks.keys()]))) {
    const a = shippedTracks.get(id);
    const b = regeneratedTracks.get(id);
    if (!deepEqual(a, b)) {
      summary.tracks.differing[id] = [
        a ? (a.lessons || []).length : null,
        b ? (b.lessons || []).length : null,
      ];
      stale();
    }
  }

  summary.collections.shippedIds = ((shipped && shipped.collections) || []).map((c) => c.id);
  summary.collections.regeneratedIds = ((regenerated && regenerated.collections) || []).map((c) => c.id);
  if (!deepEqual(shipped && shipped.collections, regenerated && regenerated.collections)) stale();

  summary.exportWhitelist.shipped = ((shipped && shipped.exportWhitelist) || []).length;
  summary.exportWhitelist.regenerated = ((regenerated && regenerated.exportWhitelist) || []).length;
  if (!deepEqual(shipped && shipped.exportWhitelist, regenerated && regenerated.exportWhitelist)) stale();

  const shippedTemplates = (shipped && shipped.boardTemplates) || {};
  const regeneratedTemplates = (regenerated && regenerated.boardTemplates) || {};
  summary.boardTemplates.differing = sorted(
    new Set([...Object.keys(shippedTemplates), ...Object.keys(regeneratedTemplates)]))
    .filter((name) => !deepEqual(shippedTemplates[name], regeneratedTemplates[name]));
  if (summary.boardTemplates.differing.length) stale();

  // Any other top-level key present on both sides must match exactly too;
  // a future exporter key is gated from the day it is added, not exempt.
  const handled = new Set(["lessons", "tracks", "collections", "exportWhitelist", "boardTemplates"]);
  for (const key of sorted(shippedKeys))
    if (!handled.has(key) && regeneratedKeys.has(key)
        && !deepEqual(shipped[key], regenerated[key])) {
      summary.topLevel.differing.push(key);
      stale();
    }

  return summary;
}

function formatSummary(summary) {
  const lines = [];
  const cap = (ids) => ids.slice(0, 10).join(", ")
    + (ids.length > 10 ? `, ... (+${ids.length - 10} more)` : "");
  if (summary.fresh) {
    lines.push(`curriculum freshness: FRESH (shipped asset == regenerated, `
      + `${summary.lessons.regenerated} lessons, ${summary.tracks.regenerated} tracks, `
      + `${summary.collections.regeneratedIds.length} collections)`);
    return lines.join("\n");
  }
  lines.push("curriculum freshness: STALE — shipped asset does not match the exporter.");
  lines.push("Fix: node tools/export-curriculum.js  (then land the regenerated "
    + "android/app/src/main/assets/curriculum.json in the same candidate)");
  if (summary.topLevel.onlyRegenerated.length)
    lines.push(`  top-level keys only in regenerated: ${summary.topLevel.onlyRegenerated.join(", ")}`);
  if (summary.topLevel.onlyShipped.length)
    lines.push(`  top-level keys only in shipped: ${summary.topLevel.onlyShipped.join(", ")}`);
  if (summary.topLevel.differing.length)
    lines.push(`  top-level keys differing: ${summary.topLevel.differing.join(", ")}`);
  lines.push(`  lessons: shipped ${summary.lessons.shipped}, regenerated ${summary.lessons.regenerated}, `
    + `differing ${summary.lessons.differing}, identical ${summary.lessons.identical}`);
  if (summary.lessons.onlyShipped.length)
    lines.push(`  lesson ids only in shipped (${summary.lessons.onlyShipped.length}): ${cap(summary.lessons.onlyShipped)}`);
  if (summary.lessons.onlyRegenerated.length)
    lines.push(`  lesson ids only in regenerated (${summary.lessons.onlyRegenerated.length}): ${cap(summary.lessons.onlyRegenerated)}`);
  for (const [key, [s, r]] of Object.entries(summary.lessons.keyPresence))
    lines.push(`  lesson key ${key}: present on ${s} shipped / ${r} regenerated lessons`);
  const keyDiffering = Object.entries(summary.lessons.keyDiffering)
    .sort((a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1));
  if (keyDiffering.length)
    lines.push("  lesson keys differing (lessons affected): "
      + keyDiffering.map(([k, n]) => `${k}=${n}`).join(", "));
  const trackDiffering = Object.entries(summary.tracks.differing);
  if (trackDiffering.length)
    lines.push("  tracks differing (shipped -> regenerated lesson counts): "
      + trackDiffering.map(([id, [s, r]]) => `${id} ${s} -> ${r}`).join(", "));
  if (!deepEqual(summary.collections.shippedIds, summary.collections.regeneratedIds))
    lines.push(`  collections: shipped [${summary.collections.shippedIds.join(", ")}] `
      + `vs regenerated [${summary.collections.regeneratedIds.join(", ")}]`);
  if (summary.exportWhitelist.shipped !== summary.exportWhitelist.regenerated)
    lines.push(`  exportWhitelist entries: shipped ${summary.exportWhitelist.shipped} `
      + `vs regenerated ${summary.exportWhitelist.regenerated}`);
  if (summary.boardTemplates.differing.length)
    lines.push(`  boardTemplates differing: ${summary.boardTemplates.differing.join(", ")}`);
  return lines.join("\n");
}

function parseArgs(argv) {
  const opts = { asset: DEFAULT_ASSET, regenerated: null, json: false };
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg === "--asset" && argv[i + 1]) opts.asset = path.resolve(argv[++i]);
    else if (arg === "--regenerated" && argv[i + 1]) opts.regenerated = path.resolve(argv[++i]);
    else if (arg === "--json") opts.json = true;
    else if (arg === "--help" || arg === "-h") opts.help = true;
    else throw new Error(`unknown or incomplete argument: ${arg}`);
  }
  return opts;
}

function readJson(file, label) {
  try {
    return JSON.parse(fs.readFileSync(file, "utf8"));
  } catch (e) {
    throw new Error(`${label} unreadable/unparseable (${file}): ${e.message}`);
  }
}

function regenerate() {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "trequo-curriculum-freshness-"));
  const out = path.join(dir, "curriculum.json");
  try {
    const r = cp.spawnSync(process.execPath, [EXPORTER, out],
      { cwd: root, encoding: "utf8", maxBuffer: 16 * 1024 * 1024 });
    if (r.status !== 0)
      throw new Error("exporter failed (exit " + r.status + "):\n"
        + String(r.stderr || r.stdout || "").slice(-4000));
    return readJson(out, "regenerated curriculum");
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

function main(argv) {
  let opts;
  try {
    opts = parseArgs(argv);
  } catch (e) {
    console.error(`check-curriculum-freshness: ${e.message}`);
    console.error("usage: node tools/check-curriculum-freshness.js "
      + "[--asset PATH] [--regenerated PATH] [--json]");
    return 2;
  }
  if (opts.help) {
    console.log("usage: node tools/check-curriculum-freshness.js "
      + "[--asset PATH] [--regenerated PATH] [--json]");
    console.log("exit 0 fresh, 1 stale, 2 usage/IO/exporter failure");
    return 0;
  }
  try {
    const shipped = readJson(opts.asset, "shipped curriculum asset");
    const regenerated = opts.regenerated
      ? readJson(opts.regenerated, "regenerated curriculum")
      : regenerate();
    const summary = compareCurriculum(shipped, regenerated);
    console.log(opts.json ? JSON.stringify(summary, null, 2) : formatSummary(summary));
    return summary.fresh ? 0 : 1;
  } catch (e) {
    console.error(`check-curriculum-freshness: ${e.message}`);
    return 2;
  }
}

if (require.main === module) process.exit(main(process.argv.slice(2)));

module.exports = { compareCurriculum, formatSummary, deepEqual, DEFAULT_ASSET };
