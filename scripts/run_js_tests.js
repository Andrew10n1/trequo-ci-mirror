#!/usr/bin/env node
// Auto-discovering JS test runner (verify P2-7): the old explicit list in
// package.json silently skipped any new *.test.js not added by hand (bit
// twice). Discovery is the list now; a floor count fails closed if the
// globs ever match nothing (wrong cwd / moved tree).
// Bugscan lane F-03: globs are RECURSIVE (**/*.test.js) — the old flat
// tests/*.test.js silently skipped a nested tests/foo/bar.test.js, and
// the <40 floor would not notice one missing file. Every discovered file
// is printed so a shrinking suite is visible in the CI log, and a
// duplicate discovery fails closed instead of double-running.
// Speed 2026-12-25: --shard I/N partitions the SAME discovered list
// (deterministic LPT by file size) so preflight can run two halves as
// parallel steps; npm test (no flag) still runs everything. The <40
// floor applies to the full discovery before partitioning, an empty
// shard fails closed, and test_shard_runners.py pins union/disjoint.
// --list prints the shard's files and runs nothing (test hook).
const fs = require("node:fs");
const cp = require("node:child_process");
const path = require("node:path");
const root = path.join(__dirname, "..");
process.chdir(root);
const patterns = ["tests/**/*.test.js", "api/**/*.test.js",
                  "tools/**/*.test.js", "cloudflare/**/*.test.js"];
let files = patterns.flatMap((p) => fs.globSync(p));
if (fs.existsSync("tests/test.js")) files.push("tests/test.js");
const dupes = files.filter((f, i) => files.indexOf(f) !== i);
if (dupes.length) {
  console.error(`run_js_tests: duplicate discovery: ${[...new Set(dupes)].join(", ")}`);
  process.exit(2);
}
files = files.sort();
if (files.length < 40) {
  console.error(`run_js_tests: only ${files.length} test files discovered (<40 floor); refusing to pass`);
  process.exit(2);
}
const argv = process.argv.slice(2);
let shard = [0, 1];
const si = argv.indexOf("--shard");
if (si >= 0) {
  const m = /^(\d+)\/(\d+)$/.exec(argv[si + 1] || "");
  if (!m || Number(m[2]) < 1 || Number(m[1]) >= Number(m[2])) {
    console.error(`run_js_tests: bad --shard ${argv[si + 1]} (want I/N, I<N)`);
    process.exit(2);
  }
  shard = [Number(m[1]), Number(m[2])];
}
let picked = files;
if (shard[1] > 1) {
  const buckets = Array.from({ length: shard[1] }, () => []);
  const loads = Array(shard[1]).fill(0);
  const bySize = [...files].sort((a, b) =>
    fs.statSync(b).size - fs.statSync(a).size || (a < b ? -1 : 1));
  for (const f of bySize) {
    let i = 0;
    for (let k = 1; k < shard[1]; k++) if (loads[k] < loads[i]) i = k;
    buckets[i].push(f);
    loads[i] += fs.statSync(f).size;
  }
  picked = buckets[shard[0]].sort();
  if (!picked.length) {
    console.error(`run_js_tests: shard ${shard[0]}/${shard[1]} empty; refusing to pass`);
    process.exit(2);
  }
}
console.log(`run_js_tests: ${files.length} files discovered, ` +
            `shard ${shard[0]}/${shard[1]} runs ${picked.length}`);
for (const f of picked) console.log(`  ${f}`);
if (argv.includes("--list")) process.exit(0);
// Shard mode caps node --test concurrency at 1: two shard steps already
// run in parallel under preflight's pool, and this VM has a 1.5-CPU
// quota -- default per-process concurrency (cores-1) in both shards
// oversubscribes. Measured pair wall 2026-12-25: conc1 19.0s,
// conc2 20.2s, unsharded npm test 20.5s standalone.
const conc = shard[1] > 1 ? ["--test-concurrency=1"] : [];
const r = cp.spawnSync(process.execPath, ["--test", ...conc, ...picked],
                       { stdio: "inherit" });
process.exit(r.status === null ? 1 : r.status);
