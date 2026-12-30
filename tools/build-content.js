#!/usr/bin/env node
// Build lesson content from staged inputs. Input mapping is NOT proof:
// every changed claim is flagged check-needed. Owner approval is carried
// from tools/owner-approval.js (owner decision, personal use); this
// generator does not create approval or change claim verification.
// Node port of the original tools/build-content.py.
//
// The staged inputs live outside the repo. Pass them as arguments or env vars:
//   node tools/build-content.js --mapping <mapping.csv> --corrected <corrected.csv> --sequence <sequence.csv>
// (env: LANE_MAPPING, LANE_CORRECTED, LANE_SEQUENCE; --out <content dir> optional)
const fs = require("node:fs");
const path = require("node:path");

function usage() {
  return [
    "Usage: node tools/build-content.js --mapping <mapping.csv> --corrected <corrected-lessons.csv> --sequence <sequence-order.csv> [--out <dir>]",
    "",
    "Builds content/lessons.json, content/quiz-items.json, content/claim-change-registry.csv",
    "and content/foundation-to-stage-mapping.md from the staged lane inputs.",
    "Input mapping is NOT proof: changed claims are flagged check-needed.",
    "The staged CSVs are not committed in this repo; provide paths to your copies.",
  ].join("\n");
}

function parseArgs(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === "--help" || a === "-h") args.help = true;
    else if (a.startsWith("--")) { args[a.slice(2)] = argv[++i]; }
    else throw new Error(`Unexpected argument: ${a}`);
  }
  return args;
}

function parseCsv(text) {
  if (text.charCodeAt(0) === 0xfeff) text = text.slice(1);
  const rows = [];
  let row = [], field = "", quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c === '"') {
        if (text[i + 1] === '"') { field += '"'; i++; }
        else quoted = false;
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

function csvField(value) {
  const s = value === null || value === undefined ? "" : String(value);
  if (/[",\r\n]/.test(s)) return '"' + s.replace(/"/g, '""') + '"';
  return s;
}

const args = parseArgs(process.argv.slice(2));
if (args.help) { console.log(usage()); process.exit(0); }

const LANE = path.join(__dirname, "..");
const CONTENT = path.resolve(args.out || path.join(LANE, "content"));
const MAPPING = args.mapping || process.env.LANE_MAPPING;
const CORRECTED = args.corrected || process.env.LANE_CORRECTED;
const SEQUENCE = args.sequence || process.env.LANE_SEQUENCE;
if (!MAPPING || !CORRECTED || !SEQUENCE) {
  console.error("Missing staged input path(s). The staged CSVs are not part of this repo.\n");
  console.error(usage());
  process.exit(2);
}
for (const [name, p] of [["mapping", MAPPING], ["corrected", CORRECTED], ["sequence", SEQUENCE]]) {
  if (!fs.existsSync(p)) {
    console.error(`Input not found (${name}): ${p}\nStaged inputs live outside the repo; nothing was built.`);
    process.exit(2);
  }
}

const CHANGED = new Set(["WRONG/REWORD", "REWORD", "CORRECTED", "SOLVED-REWORDED"]);
const rows = (p) => parseCsv(fs.readFileSync(p, "utf8"));
const splitLinks = (s) => (s || "").split(/;\s*(?=https?:\/\/)/).map((x) => x.trim()).filter(Boolean);
const excerpt = (s, n = 320) => {
  s = (s || "").replace(/\s+/g, " ").trim();
  return s.length <= n ? s : s.slice(0, n).replace(/\s+\S*$/, "");
};

function visualType(topic, claim) {
  const t = (topic + " " + claim).toLowerCase();
  const has = (arr) => arr.some((k) => t.includes(k));
  if (has(["law ", "gesetz", "abseits", "offside", "foul", "spielregel"])) return "rule-diagram";
  if (has(["xg", "data", "daten", "analysis", "analyse", "tracking", "metric", "zahlen"])) return "data-chart";
  if (has(["goalkeeper", "torwart", "pitch", "formation", "press", "defend", "attack", "set play", "set piece"])) return "pitch-diagram";
  if (has(["session", "training", "einheit", "practice", "übung"])) return "session-flow";
  if (has(["leadership", "media", "owner", "budget", "contract", "recruit", "decision", "entscheidung"])) return "decision-flow";
  return "concept-map";
}

const { REMOVED, EXPECTED } = require("./removed-lessons.js");
const { stampOwnerApproval } = require("./owner-approval.js");
const mapping = {};
for (const r of rows(MAPPING)) {
  const m = /^([fbap]-\d+)\s*(.*)$/.exec(r["lesson id"].trim());
  if (!m) throw new Error(`Unparseable lesson id: ${r["lesson id"]}`);
  if (REMOVED.includes(m[1])) continue;
  mapping[m[1]] = { ...r, _title: m[2].trim() };
}
const corrected = Object.fromEntries(rows(CORRECTED).map((r) => [r.lesson_id, r]));
const seq = rows(SEQUENCE).filter((r) => !REMOVED.includes(r.lesson_id)).sort((a, b) => Number(a.position) - Number(b.position));
if (seq.length !== EXPECTED || Object.keys(mapping).length !== EXPECTED) {
  throw new Error(`Expected ${EXPECTED} rows, got ${seq.length} sequence / ${Object.keys(mapping).length} mapping`);
}

const lessons = [], quiz = [], registry = [];
for (const s of seq) {
  const lid = s.lesson_id, licence = s.level;
  const stage = lid.startsWith("f-") ? "foundation" : licence;
  const mp = mapping[lid], co = corrected[lid];
  const title = ((co || {}).lesson_title || "").trim() || mp._title || s.topic_keywords;
  const titleSource = ((co || {}).lesson_title || "").trim() ? "corrected-lessons.csv"
    : mp._title ? "mapping lesson id" : "sequence topic_keywords (no title in input)";
  const claim = ((co || {}).corrected_claim_text || "").trim() || mp["claim page supports in own words"].trim();
  const claimSource = co ? "corrected-lessons.csv" : "mapping claim column";
  const links = splitLinks((co || {}).evidence_link || mp["evidence link"]);
  const prereqs = s.prerequisites.split(";").filter(Boolean).filter((id) => !REMOVED.includes(id));
  const topic = s.topic_keywords, ex = excerpt(claim);
  const changed = CHANGED.has(mp.status);
  const vtype = visualType(topic, claim);
  lessons.push({
    id: lid, stage, licenceStage: licence,
    order: Number(s.position), title, titleSource,
    topicKeywords: topic, prerequisites: prereqs,
    prerequisiteRationale: s.rationale,
    links,
    source: {
      label: (co || {}).source || mp["book or source"],
      chapterOrSection: (co || {}).chapter_or_section || mp["chapter or section"],
      pageOrTimestamp: (co || {}).page_or_timestamp || mp["page or timestamp"],
    },
    claim: {
      text: claim, excerpt: ex, from: claimSource,
      inputStatus: mp.status, inputAuditVerdict: mp["audit verdict"],
      checkNeeded: changed,
      checkReason: changed ? "Changed claim from staged input; input is not proof — verify against source link before locking."
        : "Unchanged SOLVED input; not re-verified in this lane.",
    },
    // verification.approved + contentStatus are stamped after the push by
    // stampOwnerApproval (owner record carried, not created here).
    parts: {
      visual: {
        type: vtype,
        prompt: `Show '${topic}' as a ${vtype} before any text explanation.`,
        anchorClaimExcerpt: ex, sourceLinks: links,
      },
      guided: {
        type: "guided-walkthrough",
        steps: [`Orient: name what '${topic}' is about in one sentence.`,
          "Walk the visual element by element against the anchor claim excerpt.",
          "Check the source link for the exact wording/locator before treating any wording as locked."],
        anchorClaimExcerpt: ex,
      },
      commit: {
        type: "predict-commit",
        prompt: `Before the reveal: predict how '${topic}' applies in a concrete coaching situation, and commit to one decision in writing.`,
        commitField: "free-text decision + reason",
      },
      feedback: {
        type: "source-anchored-feedback",
        prompt: "Compare the committed decision with the anchor claim; name one match, one gap, one correction.",
        anchorClaimExcerpt: ex, sourceLinks: links,
        checkNeeded: changed,
      },
      transfer: {
        type: "transfer-task",
        prompt: `Apply '${topic}' to a new match/session situation not used in the guided part; log the decision and outcome for review.`,
        evidenceToLog: ["situation", "decision", "outcome", "reflection"],
      },
    },
  });
  stampOwnerApproval(lessons[lessons.length - 1]);
  quiz.push({
    id: `${lid}-predict-1`, lessonId: lid, stage, licenceStage: licence,
    order: Number(s.position), mode: "predict", format: "predict-commit-reveal",
    prompt: `Predict before you look: in a concrete situation involving '${topic}', what should the coach do, and why? Commit your answer first.`,
    commitField: "free-text decision + reason",
    reveal: { anchorClaimExcerpt: ex, sourceLinks: links },
    choices: null, correctChoiceIndex: null,
    answerKeyStatus: "check-needed-not-authored",
    note: "No answer key invented in this lane; reveal is the input claim excerpt, flagged check-needed where the claim changed.",
    checkNeeded: changed,
  });
  if (changed) {
    registry.push({
      lesson_id: lid, stage, licence_stage: licence, order: s.position,
      input_status: mp.status, input_audit_verdict: mp["audit verdict"],
      mapping_claim: mp["claim page supports in own words"],
      corrected_claim: (co || {}).corrected_claim_text || "",
      source_label: (co || {}).source || mp["book or source"],
      chapter_or_section: (co || {}).chapter_or_section || mp["chapter or section"],
      page_or_timestamp: (co || {}).page_or_timestamp || mp["page or timestamp"],
      source_link_from_mapping: mp["evidence link"],
      evidence_link_staged: (co || {}).evidence_link || "",
      blocker_from_mapping: mp["blocker"],
      audit_correction_from_mapping: mp["audit correction/blocker"],
      ambiguity_flag: (co || {}).ambiguity_flag || "",
      check_needed: "true",
      check_reason: "Input mapping/corrected file is not proof; verify claim, wording and locator against source_link_from_mapping before locking.",
      verification_change: "none",
    });
  }
}

fs.mkdirSync(CONTENT, { recursive: true });
fs.writeFileSync(path.join(CONTENT, "lessons.json"), JSON.stringify({
  schemaVersion: 1, generated: "2026-12-16", count: lessons.length,
  inputs: [MAPPING, CORRECTED, SEQUENCE],
  note: "Owner approval recorded (personal use; tools/owner-approval.js). Draft scaffolds from staged input; input is not proof; changed claims flagged checkNeeded; claim verification unchanged.",
  lessons,
}, null, 2) + "\n", "utf8");
// Phase 4: merge authored answer keys by id before writing, so a generator
// rerun cannot regress answerKeyStatus/checkNeeded. Rubrics never enter the
// authoring items file; they ship only via the quiz_predict asset export
// (tools/export-quiz-predict.js). Keys are read from the repo content/ dir,
// not --out. A missing keys file is a hard stop, not a silent rewrite.
const { mergeQuiz } = require("./quiz-phase4-merge.js");
const quizKeysDoc = JSON.parse(fs.readFileSync(path.join(LANE, "content", "quiz-answer-keys.json"), "utf8"));
const mergedQuiz = mergeQuiz({ schemaVersion: 1, items: quiz }, quizKeysDoc);
fs.writeFileSync(path.join(CONTENT, "quiz-items.json"), JSON.stringify({
  schemaVersion: 1, generated: "2026-12-16", count: mergedQuiz.itemsDoc.count,
  format: {
    mode: "predict", format: "predict-commit-reveal",
    fields: ["id", "lessonId", "stage", "licenceStage", "order", "mode", "format", "prompt", "commitField", "reveal{anchorClaimExcerpt,sourceLinks}", "choices", "correctChoiceIndex", "answerKeyStatus", "checkNeeded"],
  },
  items: mergedQuiz.itemsDoc.items,
}, null, 2) + "\n", "utf8");

const regCols = Object.keys(registry[0]);
const regLines = [regCols.map(csvField).join(",")];
for (const r of registry) regLines.push(regCols.map((c) => csvField(r[c])).join(","));
fs.writeFileSync(path.join(CONTENT, "claim-change-registry.csv"), regLines.join("\r\n") + "\r\n", "utf8");

const countBy = (vals) => vals.reduce((m, v) => (m.set(v, (m.get(v) || 0) + 1), m), new Map());
const byStage = countBy(lessons.map((l) => l.licenceStage));
const byStatus = [...countBy(registry.map((r) => r.input_status)).entries()].sort((a, b) => a[0].localeCompare(b[0]));
const lines = ["# Foundation-to-stage mapping — 16 Dec 2026", "",
  "Staged locally only. Input mapping is not proof; no approved/verification status changed.", "",
  "| Lane stage | Lesson IDs | Count | Licence stage | Order range |",
  "|---|---|---:|---|---|",
  `| foundation | f-01–f-48 | ${byStage.get("C") || 0} | C | 1–48 |`,
  `| B | b-01–b-10 | ${byStage.get("B") || 0} | B | 49–58 |`,
  `| A | a-01–a-55 | ${byStage.get("A") || 0} | A | 59–113 |`,
  `| Pro | p-01–p-120 | ${byStage.get("Pro") || 0} | Pro | 114–${EXPECTED} |`,
  `| **Total** | | **${lessons.length}** | | 1–${EXPECTED} |`, "",
  "Reading: `stage` in lesson data is `foundation` for f-* lessons; `licenceStage` carries the",
  "sequence file's level (C for f-*). Both fields are kept so neither naming is lost. Gates from",
  "the sequence input: b-01 ← f-48, a-01 ← b-10, p-01 ← a-55 (plus cross-topic prerequisites).", "",
  "## Foundation lessons (f-*) → licence stage C", "",
  "| Order | Lesson | Title / topic | Input status | Check needed |",
  "|---:|---|---|---|---|"];
for (const l of lessons) {
  if (l.stage === "foundation") {
    const t = l.title.replace(/\|/g, "/");
    lines.push(`| ${l.order} | ${l.id} | ${t} | ${l.claim.inputStatus} | ${l.claim.checkNeeded ? "yes" : "no"} |`);
  }
}
lines.push("", `Changed claims in registry: ${registry.length} `
  + `(${byStatus.map(([k, v]) => `${k} ${v}`).join(", ")}).`,
"Every registry row is flagged check-needed: the mapping/corrected input is not proof.");
fs.writeFileSync(path.join(CONTENT, "foundation-to-stage-mapping.md"), lines.join("\n") + "\n", "utf8");

const dict = (m) => "{" + [...m.entries()].map(([k, v]) => `'${k}': ${v}`).join(", ") + "}";
console.log(`lessons=${lessons.length} quiz=${quiz.length} registry=${registry.length} byLicence=${dict(byStage)} registryByStatus=${dict(new Map(byStatus))}`);
