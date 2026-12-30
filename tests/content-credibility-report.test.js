"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const { spawnSync } = require("node:child_process");
const { HELP, parseArgs, main } = require("../tools/content-credibility-report");

const script = path.join(__dirname, "..", "tools", "content-credibility-report.js");

function fakeReport() {
  return {
    generatedAt: "2026-12-21T00:00:00.000Z",
    totals: { lessons: 1, claims: 2 },
    lessonQueue: [],
    assessmentAudit: [],
    sourceIssues: [],
    gate: {
      structuralErrors: [],
      sourceFileErrors: [],
      rightsBlockedLessons: 0,
      approvalBlockedHistoricalLessons: 0,
      releaseEligible: true
    }
  };
}

function tempOut(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "credibility-report-"));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  return path.join(dir, "content", "credibility-report.json");
}

test("parseArgs defaults to read-only and only --write opts in", () => {
  assert.deepEqual(parseArgs([]), { help: false, write: false });
  assert.deepEqual(parseArgs(["--write"]), { help: false, write: true });
  assert.deepEqual(parseArgs(["--help"]), { help: true, write: false });
  assert.deepEqual(parseArgs(["-h"]), { help: true, write: false });
  assert.throws(() => parseArgs(["--out", "x.json"]), /unknown argument: --out/);
  assert.throws(() => parseArgs(["report.json"]), /unknown argument: report\.json/);
});

test("default run is read-only: prints totals, writes nothing, leaves existing report untouched", (t) => {
  const outPath = tempOut(t);
  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, "checked-in report\n");
  const lines = [];
  const code = main([], { report: fakeReport(), outPath, log: line => lines.push(line) });
  assert.equal(code, 0);
  assert.equal(fs.readFileSync(outPath, "utf8"), "checked-in report\n");
  assert.match(lines[0], /read-only; pass --write/);
  assert.match(lines.join("\n"), /"lessons": 1/);
  assert.match(lines.join("\n"), /Release eligible: true/);
});

test("default run does not create a missing report file", (t) => {
  const outPath = tempOut(t);
  const code = main([], { report: fakeReport(), outPath, log: () => {} });
  assert.equal(code, 0);
  assert.equal(fs.existsSync(outPath), false);
});

test("--write writes the full report JSON and creates the content directory", (t) => {
  const outPath = tempOut(t);
  const lines = [];
  const code = main(["--write"], { report: fakeReport(), outPath, log: line => lines.push(line) });
  assert.equal(code, 0);
  assert.deepEqual(JSON.parse(fs.readFileSync(outPath, "utf8")), fakeReport());
  assert.equal(lines[0], "Content credibility report: " + outPath);
});

test("--help prints real usage, exits 0, and writes nothing even with --write", (t) => {
  const outPath = tempOut(t);
  const lines = [];
  const code = main(["--write", "--help"], { report: fakeReport(), outPath, log: line => lines.push(line) });
  assert.equal(code, 0);
  assert.equal(lines.join("\n"), HELP);
  assert.match(HELP, /Usage: node tools\/content-credibility-report\.js \[--write\]/);
  assert.match(HELP, /read-only/);
  assert.equal(fs.existsSync(outPath), false);
});

test("unknown arguments fail with exit 2, usage on stderr, and no write", (t) => {
  const outPath = tempOut(t);
  const errors = [];
  const code = main(["--bogus"], {
    report: fakeReport(),
    outPath,
    log: () => assert.fail("must not print a report"),
    error: line => errors.push(line)
  });
  assert.equal(code, 2);
  assert.match(errors.join("\n"), /unknown argument: --bogus/);
  assert.match(errors.join("\n"), /Usage:/);
  assert.equal(fs.existsSync(outPath), false);
});

test("CLI --help exits 0 without loading content or writing the checked-in report", () => {
  const checkedIn = path.join(__dirname, "..", "content", "credibility-report.json");
  const before = fs.existsSync(checkedIn) ? fs.statSync(checkedIn).mtimeMs : null;
  const run = spawnSync(process.execPath, [script, "--help"], { encoding: "utf8" });
  assert.equal(run.status, 0, run.stderr);
  assert.match(run.stdout, /Usage: node tools\/content-credibility-report\.js/);
  assert.match(run.stdout, /--write/);
  const after = fs.existsSync(checkedIn) ? fs.statSync(checkedIn).mtimeMs : null;
  assert.equal(after, before);
});

test("CLI unknown argument exits 2", () => {
  const run = spawnSync(process.execPath, [script, "--bogus"], { encoding: "utf8" });
  assert.equal(run.status, 2);
  assert.match(run.stderr, /unknown argument: --bogus/);
});

test("buildReport still builds totals/gate from injected loaders without writing", () => {
  const { buildReport } = require("../tools/content-credibility-report");
  const review = {
    sources: {},
    lessons: { "lesson-1": { status: "approved", claims: [], checks: {} } }
  };
  const curriculum = {
    tracks: [{ id: "track-1", lessons: [{ id: "lesson-1" }] }],
    lessons: {
      "lesson-1": {
        quiz: [{
          q: "A sufficiently long question stem?",
          opts: ["Alpha", "Beta", "Gamma"],
          correct: 0,
          why: "A sufficiently long feedback explanation."
        }]
      }
    }
  };
  const result = buildReport({
    root: __dirname,
    loadReview: () => review,
    loadMergedCurriculum: () => curriculum,
    quality: {
      RIGHTS_CLEARED: new Set(),
      verifySourceFiles: () => ({ errors: [] }),
      auditContent: () => ({
        approved: 1,
        rightsBlockedLessonCount: 0,
        approvalBlockedLessonCount: 0,
        claimCount: 0,
        verifiedClaims: 0,
        editoriallyReviewedClaims: 0,
        pendingClaims: 0,
        rejectedClaims: 0,
        errors: []
      })
    }
  });
  assert.equal(result.totals.lessons, 1);
  assert.equal(result.totals.quizQuestions, 1);
  assert.equal(result.totals.lessonsWithAssessmentStructureIssues, 0);
  assert.equal(result.gate.releaseEligible, true);
});
