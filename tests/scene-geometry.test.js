"use strict";
// Scene geometry guard (nonstop0459-visuals lane, 2026-12-27).
//
// Authored scene coordinates are a 100 x 60 schematic frame
// (AnimatedSceneView). The 0359 visuals audit found players/balls
// authored outside that frame (corner takers at y=-1, shots ending
// at x=101, wall players on y=60) and 69 distance-0 player pairs in
// the 481 tactical/anchored lessons at t=0/0.5/1 (one marker drawn
// exactly over another, hiding it). Those defects are fixed in the
// scene data (content/scene-pitch.json + js/tracks.js); this guard
// keeps them from returning in any of the 570 lessons, situation
// scenes included. Ball-on-carrier is by design and not checked.
// The authored contest-spacing floor is 2.0 units (231 sampled
// pairs sit at exactly 2.0; pairs from 2.0 to 2.2 are editorial
// contest/wall spacing). The 0759 lane cleared every sub-2.0 pair
// (42 sampled pairs at 1.0-1.97, centres inside one marker radius
// of about 2.27 units, hiding the earlier marker's number), so the
// sub-2 floor is pinned below (1.99 for float tolerance). The 0559
// lane also cleared the last sampled
// player-edge centres (throwers/GK on x=1 or y=1/59, marker clipped
// by the frame) and the last sub-1-unit crossings (b-07 corner duel,
// p-26 pressing striker running through the pivot), so both are
// pinned below. Ball ending in the goal at x=99 is by design.
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

// Same asset load as tests/scene-diagrams.test.js (pin-audit neutral).
const asset = require(path.join(__dirname, "..", "android", "app", "src",
  "main", "assets", "curriculum.json"));

// Equal time per path segment, as SceneVocabulary.interpolate does
// for curve=0 data (the authored `times` field is not read by the
// renderer).
function positionAt(entity, t) {
  const p = entity.path;
  if (p.length === 1) return p[0];
  const seg = t * (p.length - 1);
  const i = Math.min(Math.floor(seg), p.length - 2);
  const f = seg - i;
  return [p[i][0] + (p[i + 1][0] - p[i][0]) * f,
          p[i][1] + (p[i + 1][1] - p[i][1]) * f];
}

function scenesOf(lesson) {
  const scenes = (lesson.scenes || []).map(
    (scene, index) => [`scene ${index}`, scene]);
  if (lesson.situationScene) scenes.push(["situation", lesson.situationScene]);
  return scenes;
}

test("no player or ball path point leaves the 100x60 frame", () => {
  const bad = [];
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    for (const [where, scene] of scenesOf(lesson)) {
      for (const entity of (scene.anim && scene.anim.entities) || []) {
        if (entity.type !== "player" && entity.type !== "ball") continue;
        for (const point of entity.path || []) {
          // One unit of margin: a marker centred on the frame edge
          // (y=60 wall player, x=100 corner taker) renders clipped.
          if (!(point[0] >= 1 && point[0] <= 99
                && point[1] >= 1 && point[1] <= 59))
            bad.push(`${id} ${where} ${entity.id || entity.type} `
              + `at [${point[0]}, ${point[1]}]`);
        }
      }
    }
  }
  assert.deepStrictEqual(bad, [],
    `off-pitch/edge entities:\n${bad.join("\n")}`);
});

test("no two players come within 2 units at t=0, 0.5 or 1", () => {
  const bad = [];
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    for (const [where, scene] of scenesOf(lesson)) {
      const players = ((scene.anim && scene.anim.entities) || [])
        .filter((e) => e.type === "player" && Array.isArray(e.path)
          && e.path.length >= 1);
      for (const t of [0, 0.5, 1]) {
        for (let i = 0; i < players.length; i++) {
          for (let j = i + 1; j < players.length; j++) {
            const a = positionAt(players[i], t);
            const b = positionAt(players[j], t);
            const d = Math.hypot(a[0] - b[0], a[1] - b[1]);
            if (d < 1.99)
              bad.push(`${id} ${where} t=${t} `
                + `${players[i].id}/${players[j].id} ${d.toFixed(2)} apart `
                + `at [${a[0]}, ${a[1]}]/[${b[0]}, ${b[1]}]`);
          }
        }
      }
    }
  }
  assert.deepStrictEqual(bad, [],
    `sub-2-unit player pairs:\n${bad.join("\n")}`);
});

test("sampled player centres stay off the frame edge", () => {
  const bad = [];
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    for (const [where, scene] of scenesOf(lesson)) {
      const players = ((scene.anim && scene.anim.entities) || [])
        .filter((e) => e.type === "player" && Array.isArray(e.path)
          && e.path.length >= 1);
      for (const player of players) {
        for (const t of [0, 0.5, 1]) {
          const [x, y] = positionAt(player, t);
          if (!(x > 1 && x < 99 && y > 1 && y < 59))
            bad.push(`${id} ${where} t=${t} ${player.id} at [${x}, ${y}]`);
        }
      }
    }
  }
  assert.deepStrictEqual(bad, [],
    `player centres on frame edge:\n${bad.join("\n")}`);
});

test("label anchors stay inside the frame", () => {
  const bad = [];
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    for (const [where, scene] of scenesOf(lesson)) {
      for (const entity of (scene.anim && scene.anim.entities) || []) {
        if (entity.type !== "label" || !Array.isArray(entity.at)) continue;
        const [x, y] = entity.at;
        if (!(x >= 0 && x <= 100 && y >= 0 && y <= 60))
          bad.push(`${id} ${where} label at [${x}, ${y}] `
            + `"${entity.text || ""}"`);
      }
    }
  }
  assert.deepStrictEqual(bad, [],
    `label anchors outside frame:\n${bad.join("\n")}`);
});
