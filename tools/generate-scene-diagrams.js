#!/usr/bin/env node
"use strict";
// Generates content/scene-diagrams.json: a drawn box-and-arrow diagram for every scene of a lesson that has no drawn
// content yet (no animation entities, no diagram, no week plan). Every label is cut from the lesson's OWN text
// (teaching points, decision protocol, failure modes, evidence, critique); nothing is invented. Where a sentence is
// shortened to fit a box it ends in an ellipsis. The exporter (tools/export-curriculum.js) attaches each entry only
// when the scene caption still starts with the recorded anchorCap.
//
//   node tools/generate-scene-diagrams.js   (re-exports the curriculum itself, before and after)
//
// Scene i shows a different view of the lesson so the scenes do not repeat:
//   0  the idea            hub: lesson title in the middle, the teaching points around it
//   1  the sequence        flow: the decision protocol, step by step
//   2  where it goes wrong flow: each failure mode as mistake -> consequence
//   3  how you see it      checklist: the evidence line (only lessons with a fourth scene)
//   situationScene         weak answer -> why it fails (the lesson's critique)
const fs = require("fs");
const path = require("path");

const ROOT = path.join(__dirname, "..");
const ASSET = path.join(ROOT, "android", "app", "src", "main", "assets", "curriculum.json");
const OUT = path.join(ROOT, "content", "scene-diagrams.json");
const SEEDED = /^(f|b|a|p)-\d+$/;

/** Shortens to max characters at a natural boundary (sentence, then clause); marks every cut with an ellipsis. */
function short(text, max) {
  const t = String(text || "").replace(/\s+/g, " ").trim();
  if (t.length <= max) return t;
  const window = t.slice(0, max + 1);
  let cut = -1, keep = 0;
  for (const m of window.matchAll(/[.!?;:](?=\s)|\s[—–-](?=\s)/g)) {
    if (m.index >= 18) { cut = m.index; keep = /[?!]/.test(m[0]) ? 1 : 0; }
  }
  if (cut < 0) for (const m of window.matchAll(/,(?=\s)/g)) if (m.index >= 24) { cut = m.index; keep = 0; }
  if (cut > 0) {
    const head = window.slice(0, cut + keep).replace(/[\s,;:—–-]+$/, "");
    return /[?!.]$/.test(head) && cut + keep >= t.length - 1 ? head : head + "\u2026";
  }
  const sp = window.lastIndexOf(" ", max);
  return window.slice(0, sp > 18 ? sp : max - 1).replace(/[\s,;:—–-]+$/, "") + "\u2026";
}

/** Splits "Title: detail" or "Title — detail" into {title, sub}; falls back to a short title and no sub. */
function split(text, titleMax, subMax) {
  const t = String(text || "").replace(/\s+/g, " ").trim();
  const m = t.match(/^(.{4,60}?)(?::\s+|\s[—–]\s)(.+)$/);
  if (m && m[1].length <= titleMax) return { title: m[1].trim(), sub: short(m[2], subMax) };
  return { title: short(t, Math.max(titleMax, 62)), sub: "" };
}

/** Optional presentation hints: step (1-based number badge) and role (key | mistake | consequence | weak | why: a tint). */
function node(id, x, y, w, h, t, extra) {
  const n = { id, x, y, w, h, title: t.title };
  if (t.sub) n.sub = t.sub;
  if (extra && extra.step) n.step = extra.step;
  if (extra && extra.role) n.role = extra.role;
  return n;
}

/** Hub: centre node plus up to four spokes. */
function hub(centre, spokes) {
  const slots = [[2, 1], [54, 1], [2, 42], [54, 42]];
  const nodes = [node("n1", 28, 22, 44, 17, centre, { role: "key" })];
  const edges = [];
  spokes.slice(0, 4).forEach((s, i) => {
    nodes.push(node("n" + (i + 2), slots[i][0], slots[i][1], 44, 17, s));
    edges.push({ from: "n1", to: "n" + (i + 2) });
  });
  return { seconds: 8, nodes, edges };
}

/** Snake flow of up to five steps, two per row; odd rows run right to left so every arrow joins neighbouring boxes. */
function flow(steps) {
  const items = steps.slice(0, 5);
  const rows = Math.ceil(items.length / 2);
  // the top margin of 3 leaves room for the number badge that straddles each box's top edge
  const top = 3, h = 17, gap = rows > 1 ? (60 - top - 1 - rows * h) / (rows - 1) : 0;
  const nodes = [], edges = [];
  items.forEach((s, i) => {
    const r = Math.floor(i / 2), c = i % 2;
    const right = r % 2 === 0 ? c === 1 : c === 0;
    nodes.push(node("n" + (i + 1), right ? 54 : 2, top + r * (h + gap), 44, h, s, { step: i + 1 }));
    if (i > 0) edges.push({ from: "n" + i, to: "n" + (i + 1) });
  });
  return { seconds: 8, nodes, edges };
}

/** Rows of left -> right pairs (mistake -> consequence, weak answer -> why). */
function pairs(list, roles) {
  const [leftRole, rightRole] = roles || ["mistake", "consequence"];
  const items = list.slice(0, 3);
  const h = 17, gap = items.length > 1 ? (60 - 2 - items.length * h) / (items.length - 1) : 0;
  const nodes = [], edges = [];
  items.forEach(([a, b], i) => {
    const y = 1 + i * (h + gap);
    nodes.push(node("n" + (2 * i + 1), 2, y, 44, h, a, { role: leftRole }));
    nodes.push(node("n" + (2 * i + 2), 54, y, 44, h, b, { role: rightRole }));
    edges.push({ from: "n" + (2 * i + 1), to: "n" + (2 * i + 2) });
  });
  return { seconds: 8, nodes, edges };
}

/** Stacked full-width rows with no arrows (a checklist). */
function rows(list) {
  const items = list.slice(0, 3);
  const h = 17, gap = items.length > 1 ? (60 - 2 - items.length * h) / (items.length - 1) : 0;
  return { seconds: 8, nodes: items.map((t, i) => node("n" + (i + 1), 2, 1 + i * (h + gap), 96, h, t)), edges: [] };
}

function failurePair(text) {
  const t = String(text).replace(/\s+/g, " ").trim();
  const m = t.match(/^(.+?)(?::\s+|\s[—–]\s)(.+)$/);
  if (m) return [{ title: short(m[1], 48), sub: "" }, { title: short(m[2].charAt(0).toUpperCase() + m[2].slice(1), 66), sub: "" }];
  return [{ title: short(t, 40), sub: "" }, { title: "", sub: "" }];
}

function critiquePair(row) {
  const claim = String(row[0] || "").replace(/^[„"“]|[“"”]$/g, "").replace(/[“"”]+$/g, "");
  return [{ title: short(claim, 62), sub: "" }, { title: short(row[1], 70), sub: "" }];
}

function isEmptyScene(s) {
  const entities = s && s.anim && s.anim.entities;
  const hasEntities = Array.isArray(entities) && entities.length > 0;
  const hasDiagram = s && s.diagram && Array.isArray(s.diagram.nodes) && s.diagram.nodes.length > 0;
  const hasWeek = s && s.week && s.week.days;
  return !hasEntities && !hasDiagram && !hasWeek;
}

function build(lesson, sceneIndex, isSituation) {
  const p = lesson.professional || {};
  const tp = lesson.teachingPoints || [];
  if (isSituation) {
    const c = (lesson.critique || []).filter((r) => Array.isArray(r) && r[0] && r[1]).map(critiquePair);
    if (c.length) return pairs(c, ["weak", "why"]);
  }
  if (sceneIndex === 0 && tp.length >= 2) {
    return hub({ title: short(String(lesson.title).split(/:\s|\s[—–]\s/)[0], 60), sub: "" }, tp.slice(0, 4).map((t) => split(t, 40, 52)));
  }
  if (sceneIndex === 1 && (p.decisionProtocol || []).length >= 3) return flow(p.decisionProtocol.map((t) => split(t, 36, 56)));
  if (sceneIndex === 2 && (p.failureModes || []).length >= 2) return pairs(p.failureModes.map(failurePair));
  if (sceneIndex === 3 && (p.evidence || []).length >= 2) return rows(p.evidence.map((t) => ({ title: short(t, 80), sub: "" })));
  // Fallbacks keep every scene drawn even when a lesson lacks the preferred field.
  if ((p.decisionProtocol || []).length >= 3) return flow(p.decisionProtocol.map((t) => split(t, 36, 56)));
  if (tp.length >= 2) return hub({ title: short(String(lesson.title).split(/:\s|\s[—–]\s/)[0], 60), sub: "" }, tp.slice(0, 4).map((t) => split(t, 40, 52)));
  return null;
}

function main() {
  // Export once WITHOUT the sidecar so "no drawn content" is judged on the authored lessons alone, then export again with it.
  const run = (env) => require("child_process").execFileSync(process.execPath, [path.join(__dirname, "export-curriculum.js")], { env: { ...process.env, ...env }, stdio: "pipe" });
  run({ TREQUO_SKIP_SCENE_DIAGRAMS: "1" });
  const data = JSON.parse(fs.readFileSync(ASSET, "utf8"));
  const visuals = {};
  let scenes = 0, lessons = 0, missing = [];
  for (const [id, lesson] of Object.entries(data.lessons)) {
    if (!SEEDED.test(id)) continue;
    const entry = {};
    (lesson.scenes || []).forEach((scene, i) => {
      if (!isEmptyScene(scene)) return;
      const d = build(lesson, i, false);
      if (d) { entry[String(i)] = { anchorCap: scene.cap.slice(0, 40), diagram: d }; scenes++; } else missing.push(id + ".s" + i);
    });
    const sit = lesson.situationScene;
    if (sit && isEmptyScene(sit)) {
      const d = build(lesson, -1, true);
      if (d) { entry.situation = { anchorCap: sit.cap.slice(0, 40), diagram: d }; scenes++; } else missing.push(id + ".situation");
    }
    if (Object.keys(entry).length) { visuals[id] = entry; lessons++; }
  }
  fs.writeFileSync(OUT, JSON.stringify({ schemaVersion: 1, note: "Generated by tools/generate-scene-diagrams.js from each lesson's own text; do not hand-edit generated entries, change the lesson or the generator.", visuals }, null, 2) + "\n");
  run({ TREQUO_SKIP_SCENE_DIAGRAMS: "" });
  console.log(`scene-diagrams: ${scenes} diagrams for ${lessons} lessons` + (missing.length ? `; no source text for ${missing.join(", ")}` : ""));
}

if (require.main === module) main();
module.exports = { short, split, build, isEmptyScene };
