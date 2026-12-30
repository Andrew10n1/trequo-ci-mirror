/* Scene sidecar union tests: the merge helper that unions two visual lanes' additions to
   content/scene-*.json. Unit scope only — no repo files are read, both sides are built here. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const cp = require("node:child_process");

const union = require("../tools/scene-sidecar-union");

const scene = (caption) => ({ caption, anim: { entities: [{ type: "player", id: "us1" }] } });

test("identical sides produce no conflicts and the same sidecar", () => {
  const side = { schemaVersion: 1, note: "n", visuals: { "f-13": { 0: scene("a") } } };
  const { merged, conflicts, stats } = union.unionSidecar(side, JSON.parse(JSON.stringify(side)));
  assert.deepStrictEqual(merged, side);
  assert.deepStrictEqual(conflicts, []);
  assert.strictEqual(stats.entriesAdded, 0);
});

test("a lesson only the lane added is taken whole", () => {
  const ours = { schemaVersion: 1, visuals: { "f-13": { 0: scene("a") } } };
  const theirs = { schemaVersion: 1, visuals: { "f-13": { 0: scene("a") }, "f-14": { 1: scene("b") } } };
  const { merged, conflicts, stats } = union.unionSidecar(ours, theirs);
  assert.deepStrictEqual(merged.visuals["f-14"], { 1: scene("b") });
  assert.strictEqual(stats.lessonsAdded, 1);
  assert.deepStrictEqual(conflicts, []);
});

test("a lesson only the base has survives the union", () => {
  const ours = { schemaVersion: 1, visuals: { "f-13": { 0: scene("a") }, "f-20": { 0: scene("z") } } };
  const theirs = { schemaVersion: 1, visuals: { "f-13": { 0: scene("a"), 1: scene("new") } } };
  const { merged, conflicts } = union.unionSidecar(ours, theirs);
  assert.deepStrictEqual(Object.keys(merged.visuals).sort(), ["f-13", "f-20"]);
  assert.strictEqual(merged.visuals["f-13"]["1"].caption, "new");
  assert.deepStrictEqual(conflicts, []);
});

test("different scene indexes under the same lesson union cleanly", () => {
  const ours = { schemaVersion: 1, visuals: { "l1-2": { 0: scene("base"), 1: scene("shared") } } };
  const theirs = { schemaVersion: 1, visuals: { "l1-2": { 1: scene("shared"), 2: scene("lane") } } };
  const { merged, stats } = union.unionSidecar(ours, theirs);
  assert.deepStrictEqual(Object.keys(merged.visuals["l1-2"]).sort(), ["0", "1", "2"]);
  assert.strictEqual(stats.entriesAdded, 1);
  assert.strictEqual(stats.entriesKept, 1);
});

test("the same scene changed on both sides is a conflict and the base is kept", () => {
  const ours = { schemaVersion: 1, visuals: { "f-13": { 0: scene("base") } } };
  const theirs = { schemaVersion: 1, visuals: { "f-13": { 0: scene("lane") } } };
  const { merged, conflicts } = union.unionSidecar(ours, theirs);
  assert.strictEqual(merged.visuals["f-13"]["0"].caption, "base");
  assert.deepStrictEqual(conflicts, [{ path: "visuals.f-13.0", reason: "both sides changed this scene" }]);
});

test("a lesson whose shape differs on both sides is a conflict, not a merge", () => {
  const ours = { schemaVersion: 1, visuals: { "f-13": { 0: scene("base") } } };
  const theirs = { schemaVersion: 1, visuals: { "f-13": [scene("lane")] } };
  const { conflicts, merged } = union.unionSidecar(ours, theirs);
  assert.deepStrictEqual(conflicts, [{ path: "visuals.f-13", reason: "both sides changed this lesson" }]);
  assert.deepStrictEqual(merged.visuals["f-13"], { 0: scene("base") });
});

test("top-level values both sides changed are conflicts, disjoint ones are merged", () => {
  const ours = { schemaVersion: 1, spreads: { a: 1 } };
  const theirs = { schemaVersion: 2, verified: { b: 2 } };
  const { merged, conflicts } = union.unionSidecar(ours, theirs);
  assert.strictEqual(merged.schemaVersion, 1);
  assert.deepStrictEqual(merged.verified, { b: 2 });
  assert.deepStrictEqual(merged.spreads, { a: 1 });
  assert.deepStrictEqual(conflicts.map((c) => c.path), ["schemaVersion"]);
});

test("derived coverage and note text warn instead of blocking the union", () => {
  const ours = { schemaVersion: 1, note: "base note", coverage: { note: "209 lessons", done: 3 }, visuals: { "f-1": { 0: scene("a") } } };
  const theirs = { schemaVersion: 1, note: "lane note", coverage: { note: "95 lessons", done: 4 }, visuals: { "f-1": { 0: scene("a") }, "f-2": { 0: scene("b") } } };
  const { merged, conflicts, warnings } = union.unionSidecar(ours, theirs);
  assert.deepStrictEqual(conflicts, []);
  assert.deepStrictEqual(warnings.map((w) => w.path).sort(), ["coverage", "note"]);
  assert.strictEqual(merged.note, "base note");
  assert.deepStrictEqual(merged.coverage, { note: "209 lessons", done: 3 });
  assert.deepStrictEqual(Object.keys(merged.visuals).sort(), ["f-1", "f-2"]);
});

test("an empty sidecar unions to the other side", () => {
  const { merged, conflicts } = union.unionSidecar({}, { schemaVersion: 1, visuals: { "f-1": { 0: scene("x") } } });
  assert.deepStrictEqual(merged.visuals, { "f-1": { 0: scene("x") } });
  assert.deepStrictEqual(conflicts, []);
});

test("--out writes the union and reports it as JSON", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "scene-union-"));
  const basePath = path.join(dir, "base.json");
  const lanePath = path.join(dir, "lane.json");
  const outPath = path.join(dir, "merged.json");
  fs.writeFileSync(basePath, JSON.stringify({ schemaVersion: 1, visuals: { "f-1": { 0: scene("a") } } }));
  fs.writeFileSync(lanePath, JSON.stringify({ schemaVersion: 1, visuals: { "f-1": { 0: scene("a") }, "f-2": { 0: scene("b") } } }));
  const result = cp.spawnSync(
    process.execPath,
    ["tools/scene-sidecar-union.js", "--ours", basePath, "--theirs", lanePath, "--out", outPath, "--json"],
    { cwd: path.join(__dirname, ".."), encoding: "utf8" },
  );
  assert.strictEqual(result.status, 0);
  const report = JSON.parse(result.stdout);
  assert.deepStrictEqual(report.conflicts, []);
  assert.strictEqual(report.wrote, outPath);
  const written = JSON.parse(fs.readFileSync(outPath, "utf8"));
  assert.deepStrictEqual(Object.keys(written.visuals).sort(), ["f-1", "f-2"]);
});

test("a conflict exits 1 and writes nothing unless --allow-conflicts is given", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "scene-union-"));
  const basePath = path.join(dir, "base.json");
  const lanePath = path.join(dir, "lane.json");
  const outPath = path.join(dir, "merged.json");
  fs.writeFileSync(basePath, JSON.stringify({ schemaVersion: 1, visuals: { "f-1": { 0: scene("base") } } }));
  fs.writeFileSync(lanePath, JSON.stringify({ schemaVersion: 1, visuals: { "f-1": { 0: scene("lane") } } }));
  const args = (extra) => ["tools/scene-sidecar-union.js", "--ours", basePath, "--theirs", lanePath, "--out", outPath, ...extra];
  const refused = cp.spawnSync(process.execPath, args([]), { cwd: path.join(__dirname, ".."), encoding: "utf8" });
  assert.strictEqual(refused.status, 1);
  assert.strictEqual(fs.existsSync(outPath), false);
  const forced = cp.spawnSync(process.execPath, args(["--allow-conflicts"]), { cwd: path.join(__dirname, ".."), encoding: "utf8" });
  assert.strictEqual(forced.status, 0);
  assert.strictEqual(JSON.parse(fs.readFileSync(outPath, "utf8")).visuals["f-1"]["0"].caption, "base");
});

test("missing arguments exit 2 with usage", () => {
  const result = cp.spawnSync(process.execPath, ["tools/scene-sidecar-union.js", "--ours", "x.json"], {
    cwd: path.join(__dirname, ".."),
    encoding: "utf8",
  });
  assert.strictEqual(result.status, 2);
  assert.match(result.stdout, /usage: node tools\/scene-sidecar-union\.js/);
});

test("a ledger sidecar (no scene map) is refused with exit 3", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "scene-union-"));
  const basePath = path.join(dir, "base.json");
  const lanePath = path.join(dir, "lane.json");
  fs.writeFileSync(basePath, JSON.stringify({ schemaVersion: 1, coverage: { done: 3 }, verified: [] }));
  fs.writeFileSync(lanePath, JSON.stringify({ schemaVersion: 1, coverage: { done: 4 }, verified: ["l2-2"] }));
  const result = cp.spawnSync(
    process.execPath,
    ["tools/scene-sidecar-union.js", "--ours", basePath, "--theirs", lanePath],
    { cwd: path.join(__dirname, ".."), encoding: "utf8" },
  );
  assert.strictEqual(result.status, 3);
  assert.match(result.stderr, /ledger/);
});

test("hasSceneMap only accepts lesson -> scene maps", () => {
  assert.strictEqual(union.hasSceneMap({ visuals: { "f-1": {} } }), true);
  assert.strictEqual(union.hasSceneMap({ visuals: [] }), false);
  assert.strictEqual(union.hasSceneMap({ coverage: {} }), false);
});

test("malformed JSON names the file and exits 2", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "scene-union-"));
  const badPath = path.join(dir, "bad.json");
  const goodPath = path.join(dir, "good.json");
  fs.writeFileSync(badPath, "");
  fs.writeFileSync(goodPath, JSON.stringify({ visuals: { "f-1": {} } }));
  const result = cp.spawnSync(
    process.execPath,
    ["tools/scene-sidecar-union.js", "--ours", badPath, "--theirs", goodPath],
    { cwd: path.join(__dirname, ".."), encoding: "utf8" },
  );
  assert.strictEqual(result.status, 2);
  assert.match(result.stderr, /bad\.json/);
});
