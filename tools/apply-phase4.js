#!/usr/bin/env node
// Node port of the Phase 4 apply step (formerly tools/apply-phase4.py).
// Merges content/phase4-cb.csv, phase4-a.csv and phase4-pro.csv into
// content/claim-registry-phase4.csv, updates content/lessons.json and
// regenerates js/curriculum-authoring.js. Proposals only: NOT approved,
// verification unchanged.
const fs = require("node:fs");
const path = require("node:path");

const base = path.join(__dirname, "..");

function parseCsv(text) {
  if (text.charCodeAt(0) === 0xfeff) text = text.slice(1);
  const rows = [];
  let row = [];
  let field = "";
  let quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c === '"') {
        if (text[i + 1] === '"') { field += '"'; i++; }
        else quoted = false;
      } else field += c;
    } else if (c === '"') {
      quoted = true;
    } else if (c === ",") {
      row.push(field); field = "";
    } else if (c === "\n" || c === "\r") {
      if (c === "\r" && text[i + 1] === "\n") i++;
      row.push(field); field = "";
      if (row.length > 1 || row[0] !== "") rows.push(row);
      row = [];
    } else field += c;
  }
  if (field.length || row.length) {
    row.push(field);
    if (row.length > 1 || row[0] !== "") rows.push(row);
  }
  const header = rows[0];
  return rows.slice(1).map((r) => {
    const o = {};
    header.forEach((h, idx) => { o[h] = r[idx] ?? ""; });
    return o;
  });
}

function csvField(value, first) {
  const s = value === null || value === undefined ? "" : String(value);
  if (/[",\r\n]/.test(s)) return '"' + s.replace(/"/g, '""') + '"';
  return s;
}

function writeCsv(file, rows, cols) {
  const out = [];
  out.push(cols.map((c) => csvField(c, true)).join(","));
  for (const r of rows) out.push(cols.map((c) => csvField(r[c], false)).join(","));
  fs.writeFileSync(file, out.join("\r\n") + "\r\n", "utf8");
}

const rows = [];
for (const f of ["phase4-cb.csv", "phase4-a.csv", "phase4-pro.csv"]) {
  const parsed = parseCsv(fs.readFileSync(path.join(base, "content", f), "utf8"));
  for (const r of parsed) {
    const o = {};
    for (const [k, v] of Object.entries(r)) o[k.split("(")[0]] = v;
    rows.push(o);
  }
}
const { REMOVED, EXPECTED } = require("./removed-lessons.js");
for (let i = rows.length - 1; i >= 0; i--) if (REMOVED.includes(rows[i].lesson_id)) rows.splice(i, 1);
if (rows.length !== EXPECTED) throw new Error(`expected ${EXPECTED} rows, got ${rows.length}`);
if (new Set(rows.map((r) => r.lesson_id)).size !== EXPECTED) throw new Error("duplicate lesson_id rows");

const cols = Object.keys(rows[0]);
writeCsv(path.join(base, "content", "claim-registry-phase4.csv"), rows, cols);

const lessonsPath = path.join(base, "content", "lessons.json");
const data = JSON.parse(fs.readFileSync(lessonsPath, "utf8"));
const by = new Map(rows.map((r) => [r.lesson_id, r]));
for (const l of data.lessons) {
  const r = by.get(l.id);
  l.claim.text = r.final_claim_text;
  l.claim.phase4Status = r.phase4_status;
  l.claim.sourceUrlChecked = r.source_url;
  l.claim.retrievedDate = r.retrieved_date;
  l.claim.exactQuoteShort = r.exact_quote_short;
  l.claim.quoteFoundInRetrievedText = r.quote_found_in_retrieved_text;
  l.claim.blocker = r.blocker;
  l.claim.synthesisLabelled = r.synthesis_labelled;
  l.claim.checkNeeded = true;
  l.claim.excerpt = r.final_claim_text.slice(0, 240);
}
data.note = "Phase4 final claims applied 2026-12-16 from phase4-cb/a/pro.csv; proposals NOT approved, verification unchanged.";
fs.writeFileSync(lessonsPath, JSON.stringify(data, null, 2), "utf8");

// Python json.dumps default separators: ", " and ": ".
function pyJson(v) {
  if (v === null) return "null";
  if (Array.isArray(v)) return "[" + v.map(pyJson).join(", ") + "]";
  if (typeof v === "object") {
    return "{" + Object.keys(v).map((k) => JSON.stringify(k) + ": " + pyJson(v[k])).join(", ") + "}";
  }
  return JSON.stringify(v);
}

const jsDir = path.join(base, "js");
fs.mkdirSync(jsDir, { recursive: true });
const jsOut = "// Authoring source Phase4 2026-12-16. Edit here, then node tools/export-lesson-curriculum.js\n"
  + "module.exports = " + pyJson({ lessons: data.lessons }) + ";\n";
fs.writeFileSync(path.join(jsDir, "curriculum-authoring.js"), jsOut, "utf8");

function pyCounter(values) {
  const counts = new Map();
  for (const v of values) counts.set(v, (counts.get(v) || 0) + 1);
  const entries = [...counts.entries()].sort((a, b) => b[1] - a[1]);
  return "Counter({" + entries.map(([k, v]) => `'${k}': ${v}`).join(", ") + "})";
}
console.log(pyCounter(rows.map((r) => r.track)));
console.log(pyCounter(rows.map((r) => r.phase4_status)));
console.log("quote yes", rows.filter((r) => r.quote_found_in_retrieved_text === "yes").length);
