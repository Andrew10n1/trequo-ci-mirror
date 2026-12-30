// B/A licence migration — shared parser/validator/applier (W5, 2026-12-24).
//
// Three routes, one mapping, ids never invented:
//  1. Runtime overlay (Android LicenceMigrationOverlay) reads the bundled
//     licence_migration.json asset; empty lists = verified no-op.
//  2. CI regeneration (tools/build-licence-migration.js) rebuilds
//     content/licence-migration.json from the mapping docs (Gradle
//     copySingleSourceAssets generates the shipped asset from it)
//     docs/redesign/{b,a}-track-mapping.md when they exist in the checkout.
//  3. Curriculum export (tools/export-curriculum.js) applies the same
//     mapping at export time when the docs exist, so a regenerated
//     curriculum.json carries t10=95 / t11=140 directly and the runtime
//     overlay then finds every id already placed (idempotent).
//
// Reconstruction from ledger/sidecars was exhausted 2026-12-24 and is
// NOT possible: content/lessons.json + quality-review/lesson-why sidecars
// contain only the 232 new licence lessons (f/b/a/p) and no assignment of
// legacy lessons to B/A. The 85+85 ids exist only in the mapping docs
// (triage pass, 4 Dec 2026, referenced by js/tracks-b.js / tracks-a.js),
// which are absent from the export tree. Until they are in the checkout,
// every route above is a no-op and says so.
"use strict";

const TARGETS = { t10: { current: 10, mapped: 85, total: 95 },
                  t11: { current: 55, mapped: 85, total: 140 } };
// Legacy lesson ids look like l4-181 / l12-3; new licence ids (f-/b-/a-/p-)
// are already in their tracks and must never appear in a mapping.
const LEGACY_ID = /\bl\d+-\d+\b/g;

function parseMappingDoc(markdown, label) {
  if (typeof markdown !== "string") throw new Error(label + ": mapping doc is not text");
  const ids = [];
  const seen = new Set();
  for (const line of markdown.split(/\r?\n/)) {
    // Only a table cell that is exactly one legacy id carries a mapping
    // entry. Real docs (retrieved 2026-12-24) list exclusions/rest sets in
    // prose and bullets (e.g. A doc: "- `l4-36` ... `l1-1` ... neither is
    // in the A set"); counting those gave 87 for A instead of 85.
    if (!/^\s*\|/.test(line)) continue;
    const cells = line.split("|").map((c) => c.trim().replace(/^`|`$/g, ""));
    const exact = cells.filter((c) => /^l\d+-\d+$/.test(c));
    if (!exact.length) continue;
    if (exact.length > 1)
      throw new Error(label + ": ambiguous mapping row, multiple id cells: " + line.trim());
    const id = exact[0];
    if (seen.has(id)) throw new Error(label + ": duplicate mapped id " + id);
    seen.add(id);
    ids.push(id);
  }
  return ids;
}

function validateMapping(moves, knownIds) {
  const errors = [];
  const all = new Set();
  for (const track of Object.keys(TARGETS)) {
    const ids = moves[track] || [];
    if (ids.length !== TARGETS[track].mapped)
      errors.push(track + ": " + ids.length + " mapped ids, expected " + TARGETS[track].mapped);
    for (const id of ids) {
      if (all.has(id)) errors.push(id + ": mapped to more than one track");
      all.add(id);
      if (knownIds && !knownIds.has(id)) errors.push(id + ": no such lesson");
      if (/^[fbap]-/.test(id)) errors.push(id + ": already a licence lesson, not a legacy move");
    }
  }
  if (errors.length) throw new Error("licence migration mapping invalid:\n" + errors.join("\n"));
  return moves;
}

// Apply moves to an exported curriculum object {tracks, lessons} in place.
// Mirrors LicenceMigrationOverlay: stub removed from its old track (and
// from that track's chapter lessonIds), appended to the target in mapping
// order, lesson.track updated. Already-placed ids are left alone, so
// export-then-overlay and overlay-twice are both idempotent.
function applyMapping(curriculum, moves) {
  const counts = { movedToB: 0, movedToA: 0, alreadyPlaced: 0 };
  const tracks = curriculum.tracks || [];
  const lessons = curriculum.lessons || {};
  for (const [trackId, key] of [["t10", "movedToB"], ["t11", "movedToA"]]) {
    const target = tracks.find((t) => t.id === trackId);
    if (!target) throw new Error("licence migration: track " + trackId + " missing");
    target.lessons = target.lessons || [];
    const inTarget = new Set(target.lessons.map((l) => l.id));
    for (const id of moves[trackId] || []) {
      const lesson = lessons[id];
      if (!lesson) throw new Error("licence migration: unknown lesson " + id);
      if (inTarget.has(id)) { counts.alreadyPlaced++; continue; }
      let name = lesson.title || id;
      let movedStub = null;
      for (const track of tracks) {
        if (track === target) continue;
        track.lessons = (track.lessons || []).filter((stub) => {
          if (stub.id === id) {
            if (stub.name) name = stub.name;
            // The stub itself moves: recreating it as {id, name} dropped
            // prerequisites/prerequisiteBasis (runtime overlay bug,
            // 2026-12-24 — moved lessons lost their explicit gate).
            if (!movedStub) movedStub = stub;
          }
          return stub.id !== id;
        });
        for (const chapter of track.chapters || [])
          chapter.lessonIds = (chapter.lessonIds || []).filter((x) => x !== id);
        if (track.chapters) track.chapters = track.chapters.filter((c) => c.lessonIds.length);
      }
      target.lessons.push(movedStub ? { ...movedStub, id, name } : { id, name });
      inTarget.add(id);
      lesson.track = trackId;
      lesson.licenceMigration = "export mapping docs/redesign (W5)";
      counts[key]++;
    }
  }
  // Sequential prerequisites follow current in-track order: entries that
  // already carry the labelled sequential basis (runtime-shaped data) are
  // recomputed on the post-migration order, so a lesson that stayed
  // (l2-5) no longer points at a predecessor that moved to a later track
  // (l2-4 in t10). Exporter-shaped data carries no sequential basis on
  // legacy stubs (only the 232 authored licence prerequisites), so this
  // is a no-op there — CurriculumContentOverlay derives the explicit
  // sequential gate from the migrated order at parse time instead.
  // Authored licence prerequisites are never touched.
  for (const track of tracks) {
    let prev = null;
    for (const entry of track.lessons || []) {
      if (/^l\d+(-\d+)?$/.test(entry.id)
          && String(entry.prerequisiteBasis || "").startsWith("sequential-in-track")) {
        entry.prerequisites = prev ? [prev] : [];
      }
      if (entry.id) prev = entry.id;
    }
  }
  return counts;
}

function migrationJson(moves, source) {
  return {
    schemaVersion: 1,
    note: "Runtime overlay mapping: lesson ids moved into t10 (UEFA B) / t11 (UEFA A) at curriculum load by LicenceMigrationOverlay. Empty lists = mapping source absent in this tree (see blocker), overlay is then a verified no-op.",
    ...(source ? { source } : { blocker: "js/tracks.js + docs/redesign/b-track-mapping.md + a-track-mapping.md absent from base tree; workspace tracks.js copies stale (2026-12-20, hash mismatch vs base). 85+85 mapped ids must come from those sources, not be invented." }),
    targets: TARGETS,
    moves: { t10: moves.t10 || [], t11: moves.t11 || [] },
  };
}

module.exports = { TARGETS, parseMappingDoc, validateMapping, applyMapping, migrationJson };
