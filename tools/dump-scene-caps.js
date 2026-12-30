#!/usr/bin/env node
// Dump every lesson's scene captions to content/scene-caps-index.json
// ({ lessonId: [cap, ...] }, in scene order).
//
// Why: pitch-visual authoring (content/scene-pitch.json) anchors each visual
// to a scene by an anchorCap prefix, but the base-track lessons live in
// js/tracks.js (3.7 MB), which cannot be read through the GitHub connector —
// so their caps were unverifiable and their scenes unauthorable from there.
// Run this locally / in the merge queue (node tools/dump-scene-caps.js) and
// commit the small index; the next visual batch can then anchor base-track
// scenes exactly, the same way foundation/A/B/P scenes are anchored today.
//
// Lesson loading mirrors tools/export-curriculum.js exactly: js/tracks.js
// base lessons first, then the foundation, B, A and P sidecar tracks merged
// in that order, skipping any lesson id that already exists. If the exporter
// learns a new track, add it here too — the two must agree on which lessons
// exist and in which order their scenes sit.
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const outputPath = path.resolve(process.argv[2] || path.join(root, "content", "scene-caps-index.json"));

function load(source, returnExpr) {
  return new Function("window", "document", "localStorage",
    `${source}\n; return ${returnExpr};`)({}, {}, { getItem: () => null, setItem: () => {} });
}

const lessons = {};
function merge(trackLessons, label) {
  for (const [id, lesson] of Object.entries(trackLessons || {})) {
    if (lessons[id]) console.warn(`${label}: skipped ${id} (already loaded)`);
    else lessons[id] = lesson;
  }
}

// Base lessons (js/tracks.js) — the ones this index exists to unlock.
merge(load(fs.readFileSync(path.join(root, "js", "tracks.js"), "utf8"), "LESSONS"), "base");

// Sidecar tracks, same order and file pattern as tools/export-curriculum.js.
const NL = String.fromCharCode(10);
const sidecars = [
  { label: "foundation", dir: "js/foundation", prefix: "f-", main: "js/tracks-foundation.js", global: "FOUNDATION_LESSONS" },
  { label: "b", dir: "js/b", prefix: "b-", main: "js/tracks-b.js", global: "B_LESSONS" },
  { label: "a", dir: "js/a", prefix: "a-", main: "js/tracks-a.js", global: "A_LESSONS" },
  { label: "p", dir: "js/p", prefix: "p-", main: "js/tracks-p.js", global: "P_LESSONS" },
];
for (const { label, dir, prefix, main, global } of sidecars) {
  const dirPath = path.join(root, dir);
  const files = fs.existsSync(dirPath)
    ? fs.readdirSync(dirPath).filter((f) => f.startsWith(prefix) && f.endsWith(".js")).sort()
        .map((f) => path.join(dirPath, f))
    : [];
  const mainPath = path.join(root, main);
  if (!fs.existsSync(mainPath) || !files.length) continue;
  const source = files.map((f) => fs.readFileSync(f, "utf8")).join(NL)
    + NL + fs.readFileSync(mainPath, "utf8");
  merge(load(source, global), label);
}

const index = {};
let sceneCount = 0;
for (const [id, lesson] of Object.entries(lessons)) {
  const caps = (lesson.scenes || []).map((scene) => String(scene && scene.cap || ""));
  index[id] = caps;
  sceneCount += caps.length;
}

fs.mkdirSync(path.dirname(outputPath), { recursive: true });
fs.writeFileSync(outputPath, JSON.stringify(index, null, 2) + "\n");
console.log(`Wrote ${Object.keys(index).length} lessons, ${sceneCount} scene caps to ${outputPath}`);
