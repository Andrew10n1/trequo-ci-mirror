#!/usr/bin/env node
// Carry the owner approval record (tools/owner-approval.js) into the
// committed content/lessons.json and regenerate js/curriculum-authoring.js
// from it, mirroring tools/apply-phase4.js. Claim fields are not touched:
// checkNeeded and the a-21/a-27/a-54 blockers stay exactly as recorded.
// Refuses to run unless the set is exactly the expected 232 lessons.
const fs = require("node:fs");
const path = require("node:path");
const { stampOwnerApproval } = require("./owner-approval.js");
const { REMOVED, EXPECTED } = require("./removed-lessons.js");

const base = path.join(__dirname, "..");
const lessonsPath = path.join(base, "content", "lessons.json");
const data = JSON.parse(fs.readFileSync(lessonsPath, "utf8"));
const lessons = data.lessons || [];

if (lessons.length !== EXPECTED) {
  throw new Error(`expected ${EXPECTED} lessons, got ${lessons.length}; nothing stamped`);
}
const ids = new Set(lessons.map((l) => l.id));
if (ids.size !== lessons.length) throw new Error("duplicate lesson ids; nothing stamped");
for (const id of REMOVED) {
  if (ids.has(id)) throw new Error(`removed lesson ${id} present; nothing stamped`);
}

let checkNeeded = 0;
const blockers = [];
for (const lesson of lessons) {
  if (lesson.claim && lesson.claim.checkNeeded) checkNeeded++;
  if (lesson.claim && lesson.claim.blocker) blockers.push(lesson.id);
  stampOwnerApproval(lesson);
}
data.count = lessons.length;
data.note =
  "Owner approval recorded 2026-12-20 (personal use; see tools/owner-approval.js). " +
  "Phase4 final claims applied 2026-12-16 remain proposals, check-needed; " +
  "claim verification unchanged.";
fs.writeFileSync(lessonsPath, JSON.stringify(data, null, 2) + "\n", "utf8");

// Keep the authoring mirror in step, same serialisation as apply-phase4.js.
function pyJson(v) {
  if (v === null) return "null";
  if (Array.isArray(v)) return "[" + v.map(pyJson).join(", ") + "]";
  if (typeof v === "object") {
    return "{" + Object.keys(v).map((k) => JSON.stringify(k) + ": " + pyJson(v[k])).join(", ") + "}";
  }
  return JSON.stringify(v);
}
const jsOut = "// Authoring source Phase4 2026-12-16. Edit here, then node tools/export-lesson-curriculum.js\n"
  + "module.exports = " + pyJson({ lessons }) + ";\n";
fs.writeFileSync(path.join(base, "js", "curriculum-authoring.js"), jsOut, "utf8");

console.log(
  `stamped owner approval on ${lessons.length} lessons; ` +
  `claim checkNeeded preserved on ${checkNeeded}; blocker lessons: ${blockers.join(", ") || "none"}`,
);
