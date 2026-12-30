"use strict";
// Visual-only learning: every scene of every lesson (and every situation scene) must draw something, and generated
// diagrams must stay inside the 100 x 60 scene, with valid edges and bounded label lengths.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("fs");
const path = require("path");

const asset = require(path.join(__dirname, "..", "android", "app", "src", "main", "assets", "curriculum.json"));

function drawn(scene) {
  if (!scene) return false;
  const entities = (scene.anim && scene.anim.entities) || [];
  if (entities.some((e) => ["player", "ball", "cone", "zone"].includes(e.type) && (e.path || e.rect))) return true;
  if (scene.diagram && Array.isArray(scene.diagram.nodes) && scene.diagram.nodes.length) return true;
  return !!(scene.week && scene.week.days);
}

test("every scene of every lesson, including the situation scene, is drawn", () => {
  const undrawn = [];
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    lesson.scenes.forEach((s, i) => { if (!drawn(s)) undrawn.push(`${id}.scene${i}`); });
    if (!drawn(lesson.situationScene)) undrawn.push(`${id}.situation`);
  }
  assert.deepEqual(undrawn, [], "text-only scenes are not allowed: " + undrawn.slice(0, 10).join(", "));
});

test("diagrams: nodes fit the scene, edges point at real nodes, labels stay short", () => {
  const problems = [];
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    for (const [k, scene] of [...lesson.scenes.map((s, i) => [String(i), s]), ["situation", lesson.situationScene]]) {
      const g = scene && scene.diagram;
      if (!g || !g.nodes) continue;
      const ids = new Set(g.nodes.map((n) => n.id));
      if (ids.size !== g.nodes.length) problems.push(`${id}.${k}: duplicate node ids`);
      for (const n of g.nodes) {
        if (!(n.x >= 0 && n.y >= 0 && n.w > 0 && n.h > 0 && n.x + n.w <= 100.01 && n.y + n.h <= 60.01)) problems.push(`${id}.${k}.${n.id}: outside the 100x60 scene`);
        if (!n.title || n.title.length > 82) problems.push(`${id}.${k}.${n.id}: title missing or longer than 82 characters`);
        if (n.sub && n.sub.length > 60) problems.push(`${id}.${k}.${n.id}: subtitle longer than 60 characters`);
        if (n.step !== undefined && !(Number.isInteger(n.step) && n.step >= 1 && n.step <= 9)) problems.push(`${id}.${k}.${n.id}: step must be an integer 1-9`);
        if (n.role !== undefined && !["key", "mistake", "consequence", "weak", "why"].includes(n.role)) problems.push(`${id}.${k}.${n.id}: unknown role ${n.role}`);
      }
      for (const e of g.edges || []) if (!ids.has(e.from) || !ids.has(e.to)) problems.push(`${id}.${k}: dangling edge ${e.from}->${e.to}`);
    }
  }
  assert.deepEqual(problems, []);
});

// "Find it on the pitch" exercises: a question, the frame that is shown, target points inside the visible pitch, a
// radius and an answer. Only on scenes that draw a pitch animation, and every target must be visible in the zoom window.
test("spot exercises are well formed and their targets are visible", () => {
  const problems = [];
  let count = 0, drags = 0;
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    lesson.scenes.forEach((scene, i) => {
      const s = scene && scene.spot;
      if (!s) return;
      count++;
      const where = `${id}.scene${i}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      if (!entities.some((e) => e.type === "player")) problems.push(`${where}: spot without players on a pitch`);
      if (typeof s.ask !== "string" || s.ask.trim().length < 8 || s.ask.length > 90) problems.push(`${where}: ask must be 8-90 characters`);
      if (typeof s.why !== "string" || s.why.trim().length < 12 || s.why.length > 200) problems.push(`${where}: why must be 12-200 characters`);
      if (!(typeof s.t === "number" && s.t >= 0 && s.t <= 1)) problems.push(`${where}: t must be 0..1`);
      if (!(typeof s.r === "number" && s.r >= 2.5 && s.r <= 10)) problems.push(`${where}: r must be 2.5..10 scene units`);
      if (!Array.isArray(s.targets) || s.targets.length < 1 || s.targets.length > 4) problems.push(`${where}: 1-4 targets`);
      if (s.move !== undefined) {
        // Drag mode: the moved player must exist, and the answer must be a position that player itself reaches in this
        // scene, so a drag answer is never invented.
        const mover = entities.find((e) => e.type === "player" && e.id === s.move && Array.isArray(e.path) && e.path.length);
        if (!mover) problems.push(`${where}: move "${s.move}" is not a player with a path in this scene`);
        else if (s.targets.length !== 1) problems.push(`${where}: a drag exercise has exactly one target`);
        else if (!mover.path.slice(1).some((q) => Math.hypot(q[0] - s.targets[0][0], q[1] - s.targets[0][1]) <= 1)) problems.push(`${where}: drag target is not a later position of ${s.move}`);
        drags++;
      }
      const z = scene.anim && scene.anim.zoom;
      for (const p of s.targets || []) {
        if (!(Array.isArray(p) && p.length === 2 && p.every((v) => typeof v === "number"))) { problems.push(`${where}: target must be [x, y]`); continue; }
        if (p[0] < 0 || p[0] > 100 || p[1] < -2 || p[1] > 62) problems.push(`${where}: target ${p} off the pitch`);
        if (z && (p[0] < z.x || p[0] > z.x + z.w || p[1] < z.y || p[1] > z.y + z.h)) problems.push(`${where}: target ${p} outside the zoom window`);
      }
    });
  }
  assert.deepEqual(problems, []);
  assert.equal(drags, 5, "5 drag exercises (b-04, b-05, b-10 scene 1, p-57 scene 3, p-88 scene 3)");
  assert.equal(count, 49, "45 spot exercises authored on the pitch scenes (8 Dec 2026: 40, then 5 on the f-16..p-91 scenes)");
});
