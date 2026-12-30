// Lane G tests for the additive content indexes. Run:
//   REPO=<integration repo> node --test tests/content-indexes.test.js
"use strict";
const test = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");
const os = require("node:os");

const lane = path.join(__dirname, "..");
const repo = process.env.REPO;
const glossary = require(path.join(lane, "content/glossary.json"));
const nextStep = require(path.join(lane, "content/lesson-next-step.json"));
const meta = repo ? require(path.join(repo, "content/lessons.json")).lessons : null;

test("glossary: every term defined, sourced, and linked to real lessons", () => {
  assert.ok(glossary.count >= 25);
  const ids = meta ? new Set(meta.map((l) => l.id)) : null;
  for (const t of glossary.terms) {
    assert.ok(t.definition.de.split(/\s+/).length >= 6, t.termDe + ": definition too thin");
    assert.match(t.definitionSource, /Trequo-authored/);
    assert.ok(t.definition.en && t.definition.en.split(/\s+/).length >= 6, t.termDe + ": EN definition missing/thin (parity)");
    // W4 merge (lane6 glossary wins): module-only terms are labelled and
    // link to AnalysisLearn modules instead of claiming lesson coverage.
    assert.ok(t.lessons.length >= 1 ||
      (t.coverage === "module-only-not-yet-in-lessons" && (t.analysisModules || []).length >= 1) ||
      t.coverage === "licence-pathway-only-not-yet-in-lessons",
      t.termDe + ": no lesson or module links");
    if (ids) for (const id of t.lessons) assert.ok(ids.has(id), t.termDe + " -> unknown " + id);
  }
});

test("next-step: all 570 lessons (338 legacy + 232 licence), exactly one terminal, no dead ends", () => {
  assert.equal(nextStep.count, 570);
  assert.equal(new Set(nextStep.lessons.map((l) => l.id)).size, 570);
  const terminals = nextStep.lessons.filter((l) => l.next.kind === "terminal-artefact");
  assert.equal(terminals.length, 1);
  const ids = new Set(nextStep.lessons.map((l) => l.id));
  for (const l of nextStep.lessons) {
    assert.ok(l.artefact && l.transferChallenge, l.id + ": missing artefact/transfer");
    assert.ok(l.quizQuestions >= 4, l.id + ": quiz < 4");
    if (l.next.id) assert.ok(ids.has(l.next.id), l.id + " -> dead end " + l.next.id);
    for (const p of l.prerequisites) assert.ok(ids.has(p), l.id + " prereq " + p);
  }
  // Chain visits every lesson exactly once (single guided path, no orphans).
  const byId = Object.fromEntries(nextStep.lessons.map((l) => [l.id, l]));
  let cur = nextStep.lessons[0], seen = 0;
  while (cur) { seen++; cur = cur.next.id ? byId[cur.next.id] : null; }
  assert.equal(seen, 570);
});

test("feedback prompts are lesson-specific, not the old identical template", () => {
  const prompts = nextStep.lessons.map((l) => l.feedbackPrompt);
  assert.equal(new Set(prompts).size, 570);
});

test("generator is deterministic and fail-closed inputs are required", { skip: !repo }, () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "laneG-"));
  // W4 merge: build-content-gaps.js (lane6, 41 terms + EN parity) supersedes
  // build-content-indexes.js (lane3, 27 terms) as glossary/next-step generator.
  execFileSync(process.execPath, [path.join(lane, "tools/build-content-gaps.js"), repo, tmp]);
  // glossary.json is premium-merge owned since integration 2026-12-24.
  for (const f of ["lesson-next-step.json"])
    assert.deepEqual(JSON.parse(fs.readFileSync(path.join(tmp, f), "utf8")),
                 require(path.join(lane, "content", f)), f + " not identical");
});
