// B/A migration routes (W5): parser, validation, apply, regeneration CLI.
"use strict";
const test = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { execFileSync } = require("node:child_process");
const { parseMappingDoc, validateMapping, applyMapping, TARGETS } =
  require("../tools/licence-migration");

const doc = (ids) => "# Mapping\n\nProse mentions l9-99 as an example only.\n\n" +
  ids.map((id, i) => `| ${i + 1} | ${id} | title |`).join("\n") + "\n";
const ids = (n, off) => Array.from({ length: n }, (_, i) => `l${1 + (i % 8)}-${off + i}`);

test("parser reads table rows only, prose ids are not moves", () => {
  assert.deepStrictEqual(parseMappingDoc(doc(["l4-1", "l4-2"]), "b"), ["l4-1", "l4-2"]);
  assert.throws(() => parseMappingDoc(doc(["l4-1", "l4-1"]), "b"), /duplicate/);
  // Real A doc shape: first-column backticked ids; exclusion bullets and
  // rest-prose naming other ids must not become moves (87 vs 85 bug).
  const real = "| `l4-2` | why |\n| l4-5 | why |\n" +
    "- `l4-36` has no why entry (as does `l1-1`); neither is in the A set\n" +
    "Rest: l4-4, l4-7 go to B.\n";
  assert.deepStrictEqual(parseMappingDoc(real, "a"), ["l4-2", "l4-5"]);
});

test("validation is fail-closed on count, overlap, unknown, licence ids", () => {
  const good = { t10: ids(85, 1), t11: ids(85, 200) };
  validateMapping(good, new Set([...good.t10, ...good.t11]));
  assert.throws(() => validateMapping({ t10: ids(84, 1), t11: good.t11 }, null), /84 mapped/);
  assert.throws(() => validateMapping({ t10: good.t10, t11: [good.t10[0], ...ids(84, 300)] }, null), /more than one/);
  assert.throws(() => validateMapping(good, new Set(good.t10)), /no such lesson/);
  assert.strictEqual(TARGETS.t10.total, 95);
  assert.strictEqual(TARGETS.t11.total, 140);
});

test("apply moves exactly once, strips chapters, idempotent", () => {
  const curriculum = {
    tracks: [
      { id: "t4", lessons: [{ id: "l4-1", name: "One" }, { id: "l4-2", name: "Two" }],
        chapters: [{ name: "C", lessonIds: ["l4-1", "l4-2"] }] },
      { id: "t10", lessons: [{ id: "b-01", name: "B" }] },
      { id: "t11", lessons: [{ id: "a-01", name: "A" }] },
    ],
    lessons: { "l4-1": { title: "One", track: "t4" }, "l4-2": { title: "Two", track: "t4" },
               "b-01": {}, "a-01": {} },
  };
  const moves = { t10: ["l4-1"], t11: ["l4-2"] };
  assert.deepStrictEqual(applyMapping(curriculum, moves),
    { movedToB: 1, movedToA: 1, alreadyPlaced: 0 });
  assert.deepStrictEqual(curriculum.tracks[0].lessons, []);
  assert.deepStrictEqual(curriculum.tracks[0].chapters, []);
  assert.strictEqual(curriculum.lessons["l4-1"].track, "t10");
  assert.deepStrictEqual(applyMapping(curriculum, moves),
    { movedToB: 0, movedToA: 0, alreadyPlaced: 2 });
  assert.throws(() => applyMapping(curriculum, { t10: ["l9-9"], t11: [] }), /unknown lesson/);
});

test("regeneration CLI: absent docs fail named, --allow-empty writes no-op, docs regenerate", () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), "trequo-ba-"));
  const cli = path.join(__dirname, "..", "tools", "build-licence-migration.js");
  assert.throws(() => execFileSync("node", [cli, root], { stdio: "pipe" }),
    (e) => e.status === 2 && /b-track-mapping/.test(String(e.stderr)));
  execFileSync("node", [cli, "--allow-empty", root]);
  let asset = require(path.join(root, "content/licence-migration.json"));
  assert.deepStrictEqual(asset.moves, { t10: [], t11: [] });
  // Single-source: Gradle generates the shipped asset; CLI must not
  // recreate a committed android asset duplicate.
  assert.strictEqual(fs.existsSync(
    path.join(root, "android/app/src/main/assets/licence_migration.json")), false);
  fs.mkdirSync(path.join(root, "docs/redesign"), { recursive: true });
  fs.writeFileSync(path.join(root, "docs/redesign/b-track-mapping.md"), doc(ids(85, 1)));
  fs.writeFileSync(path.join(root, "docs/redesign/a-track-mapping.md"), doc(ids(85, 200)));
  execFileSync("node", [cli, root]);
  delete require.cache[path.join(root, "content/licence-migration.json")];
  asset = require(path.join(root, "content/licence-migration.json"));
  assert.strictEqual(asset.moves.t10.length, 85);
  assert.strictEqual(asset.moves.t11.length, 85);
  assert.ok(asset.source.includes("b-track-mapping"));
});
