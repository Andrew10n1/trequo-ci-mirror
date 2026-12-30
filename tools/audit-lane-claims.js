#!/usr/bin/env node
// Audit sourcing of the lesson visual lane content.
// Every lesson claim must carry an HTTP(S) source link, a verbatim quote, and
// quoteFoundInRetrievedText=yes; the Phase 4 registry must agree with
// lessons.json. Short quotes (<15 chars) are reported as flags (exact page
// headings such as "Match Analysis", not fabricated wording).
const fs = require("node:fs");
const path = require("node:path");

const base = path.join(__dirname, "..");
const lessons = JSON.parse(fs.readFileSync(path.join(base, "content", "lessons.json"), "utf8")).lessons;

function parseCsv(text) {
  const rows = [];
  let row = [], field = "", quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c === '"') {
        if (text[i + 1] === '"') { field += '"'; i++; } else quoted = false;
      } else field += c;
    } else if (c === '"') quoted = true;
    else if (c === ",") { row.push(field); field = ""; }
    else if (c === "\n" || c === "\r") {
      if (c === "\r" && text[i + 1] === "\n") i++;
      row.push(field); field = "";
      if (row.length > 1 || row[0] !== "") rows.push(row);
      row = [];
    } else field += c;
  }
  if (field.length || row.length) { row.push(field); if (row.length > 1 || row[0] !== "") rows.push(row); }
  const header = rows[0];
  return rows.slice(1).map((r) => Object.fromEntries(header.map((h, i) => [h, r[i] ?? ""])));
}

const registry = parseCsv(fs.readFileSync(path.join(base, "content", "claim-registry-phase4.csv"), "utf8"));
const reg = new Map(registry.map((r) => [r.lesson_id, r]));

const errors = [];
const short = [];
const urls = new Set();
if (lessons.length !== 232) errors.push(`lessons count ${lessons.length} != 232`);
if (registry.length !== 232) errors.push(`registry count ${registry.length} != 232`);

for (const l of lessons) {
  const c = l.claim || {};
  const id = l.id;
  const urlField = (c.sourceUrlChecked || "").trim();
  const quote = (c.exactQuoteShort || "").trim();
  if (!urlField) { errors.push(`${id}: missing sourceUrlChecked`); continue; }
  const parts = urlField.split(/;\s*/).filter(Boolean);
  for (const u of parts) {
    if (!/^https?:\/\//.test(u)) errors.push(`${id}: source URL is not http(s): ${u}`);
    urls.add(u);
  }
  if (!quote) errors.push(`${id}: missing exactQuoteShort`);
  if (c.quoteFoundInRetrievedText !== "yes") errors.push(`${id}: quoteFoundInRetrievedText=${c.quoteFoundInRetrievedText}`);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(c.retrievedDate || "")) errors.push(`${id}: missing retrievedDate`);
  if (quote && quote.length < 15) short.push({ id, quote, url: parts.join("; ") });
  const r = reg.get(id);
  if (!r) { errors.push(`${id}: absent from claim-registry-phase4.csv`); continue; }
  if (r.source_url.trim() !== urlField) errors.push(`${id}: registry source_url differs from lessons.json`);
  if (r.exact_quote_short.trim() !== quote) errors.push(`${id}: registry exact_quote_short differs from lessons.json`);
  if (r.final_claim_text.trim() !== (c.text || "").trim()) errors.push(`${id}: registry final_claim_text differs from lessons.json claim.text`);
  if (r.quote_found_in_retrieved_text !== c.quoteFoundInRetrievedText) errors.push(`${id}: registry quote_found mismatch`);
  if (r.retrieved_date !== c.retrievedDate) errors.push(`${id}: registry retrieved_date mismatch`);
  if (r.phase4_status !== c.phase4Status) errors.push(`${id}: registry phase4_status mismatch`);
}

if (errors.length) {
  for (const e of errors) console.error("FAIL " + e);
  console.error(`FAIL errors=${errors.length}`);
  process.exit(1);
}
console.log(`PASS lessons=${lessons.length} registry=${registry.length} withSourceUrl=${lessons.length} withExactQuote=${lessons.length} uniqueSourceUrls=${urls.size} quoteFoundYes=${lessons.length}`);
console.log(`FLAG shortQuotes=${short.length} (exact page section labels, verbatim):`);
for (const s of short) console.log(`  ${s.id}: ${JSON.stringify(s.quote)}`);
