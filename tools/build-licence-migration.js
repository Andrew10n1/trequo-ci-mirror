// CI regeneration route for the B/A mapping (W5, 2026-12-24).
//   node tools/build-licence-migration.js [--allow-empty] [repoRoot]
// Reads docs/redesign/{b,a}-track-mapping.md, validates 85+85 legacy ids
// (duplicates/unknown shape fail closed), writes content/licence-migration.json
// only: android/app/build.gradle copySingleSourceAssets generates the shipped
// licence_migration.json asset from it, so no committed asset duplicate.
// Docs absent: exit 2 naming the missing files, nothing written — unless
// --allow-empty, which writes the honest empty no-op mapping. Ids are
// never invented here; there is no fallback list.
"use strict";
const fs = require("node:fs");
const path = require("node:path");
const { parseMappingDoc, validateMapping, migrationJson } = require("./licence-migration");

const args = process.argv.slice(2);
const allowEmpty = args.includes("--allow-empty");
const root = path.resolve(args.find((a) => !a.startsWith("--")) || path.join(__dirname, ".."));
const docs = { t10: "docs/redesign/b-track-mapping.md", t11: "docs/redesign/a-track-mapping.md" };
const missing = Object.values(docs).filter((rel) => !fs.existsSync(path.join(root, rel)));

let moves = { t10: [], t11: [] };
let source = null;
if (missing.length) {
  if (!allowEmpty) {
    console.error("licence migration: mapping source absent, nothing written: " + missing.join(", "));
    process.exit(2);
  }
  console.log("licence migration: mapping docs absent (" + missing.join(", ") + "); writing empty no-op mapping");
} else {
  moves = {
    t10: parseMappingDoc(fs.readFileSync(path.join(root, docs.t10), "utf8"), docs.t10),
    t11: parseMappingDoc(fs.readFileSync(path.join(root, docs.t11), "utf8"), docs.t11),
  };
  validateMapping(moves, null);
  source = docs.t10 + " + " + docs.t11;
}
const text = JSON.stringify(migrationJson(moves, source), null, 1) + "\n";
for (const rel of ["content/licence-migration.json"]) {
  const out = path.join(root, rel);
  fs.mkdirSync(path.dirname(out), { recursive: true });
  fs.writeFileSync(out, text);
  console.log("wrote " + rel + " t10=" + moves.t10.length + " t11=" + moves.t11.length);
}
