// Licence coverage report: B/A overlay applied, fail-closed on bad moves.
"use strict";
const test = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { execFileSync } = require("node:child_process");

function fixture(moves, targets) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), "trequo-liccov-"));
  fs.mkdirSync(path.join(root, "tools"), { recursive: true });
  fs.mkdirSync(path.join(root, "content"), { recursive: true });
  fs.mkdirSync(path.join(root, "android/app/src/main/assets"), { recursive: true });
  fs.copyFileSync(path.join(__dirname, "..", "tools", "licence-path-coverage.js"),
    path.join(root, "tools", "licence-path-coverage.js"));
  const lessons = {
    "b-01": { id: "b-01", track: "t10", sourceReferences: [{ citation: "UEFA B" }] },
    "l2-1": { id: "l2-1", track: "Track 2", sourceReferences: [{ citation: "Wilson" }] },
    "a-01": { id: "a-01", track: "t11", sourceReferences: [] },
    "l3-1": { id: "l3-1", track: "Track 3", sourceReferences: [] },
  };
  fs.writeFileSync(path.join(root, "android/app/src/main/assets/curriculum.json"),
    JSON.stringify({ lessons }));
  fs.writeFileSync(path.join(root, "content/quality-review.json"), JSON.stringify({
    lessons: Object.fromEntries(Object.keys(lessons).map((id) => [id, { status: "approved" }])),
  }));
  fs.writeFileSync(path.join(root, "content/licence-migration.json"),
    JSON.stringify({ moves, targets }));
  return root;
}
const run = (root) => execFileSync("node",
  [path.join(root, "tools", "licence-path-coverage.js")], { encoding: "utf8" });

test("effective B/A counts include overlay moves, total conserved", () => {
  const out = run(fixture({ t10: ["l2-1"], t11: ["l3-1"] },
    { t10: { total: 2 }, t11: { total: 2 } }));
  assert.match(out, /\| UEFA B \| 2 \| 2 \| 2 \|/);
  assert.match(out, /\| UEFA A \| 2 \| 2 \| 2 \|/);
  assert.match(out, /no quality review record: 0 of 4/);
  assert.doesNotMatch(out, /Track 2|Track 3/);
});

test("already-migrated curriculum is idempotent", () => {
  const root = fixture({ t10: ["l2-1"], t11: [] }, { t10: { total: 2 }, t11: { total: 1 } });
  const file = path.join(root, "android/app/src/main/assets/curriculum.json");
  const cur = JSON.parse(fs.readFileSync(file, "utf8"));
  cur.lessons["l2-1"].track = "t10";
  fs.writeFileSync(file, JSON.stringify(cur));
  assert.match(run(root), /\| UEFA B \| 2 \|/);
});

test("overlap, unknown id and target mismatch fail closed", () => {
  assert.throws(() => run(fixture({ t10: ["l2-1"], t11: ["l2-1"] }, {})),
    /moved to both/);
  assert.throws(() => run(fixture({ t10: ["l9-9"], t11: [] }, {})),
    /unknown lesson/);
  assert.throws(() => run(fixture({ t10: [], t11: [] }, { t10: { total: 95 } })),
    /effective 1 != target 95/);
});
