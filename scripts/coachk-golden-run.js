/* Opt-in live runner for the Coach K golden-prompt set (audit item 4).
 *
 * Usage:
 *   COACHK_TOKEN=<per-install or legacy token> \
 *   node scripts/coachk-golden-run.js [--out docs/coachk/golden-report-YYYY-MM-DD.json]
 *   COACHK_URL overrides the endpoint (default: the live Cloudflare
 *   worker below; the old Vercel deployment is gone, do not use it).
 *
 * Or mint a token first when COACHK_INSTALL_ID is set and COACHK_TOKEN is
 * not: the runner POSTs the install id to <origin>/api/token.
 *
 * This is deliberately NOT part of `npm test` or CI: it spends real model
 * credits against a deployed proxy, and its checks are heuristic smoke
 * signals — a failing case means a human reads the reply before any prompt
 * or proxy change ships. Never paste a token into a report: the report
 * carries prompts, replies, scores and failures only.
 */
"use strict";

const fs = require("node:fs");
const path = require("node:path");
const golden = require("../api/golden");

const DEFAULT_URL = "https://trequo-coach.trequo.workers.dev/api/tutor";

async function postJson(url, body, token) {
  const response = await fetch(url, {
    method: "POST",
    headers: Object.assign(
      { "Content-Type": "application/json" },
      token ? { Authorization: "Bearer " + token } : {}
    ),
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(30_000)
  });
  const text = await response.text();
  let parsed = null;
  try { parsed = JSON.parse(text); } catch (_) { /* non-JSON body */ }
  return { status: response.status, body: parsed, raw: text };
}

function mintUrlFor(url) {
  return String(url).replace(/\/api\/tutor\/?$/, "/api/token");
}

/* Report shape for --out: prompts' scores and replies only. The token is
 * never a field here, so a written report can be shared for a human read. */
function buildReport(results, url, runAt) {
  const passed = results.filter((r) => r.passed).length;
  return {
    runAt: runAt || new Date().toISOString(),
    url,
    passed,
    total: results.length,
    results: results.map((r) => ({
      id: r.id, mode: r.mode, passed: r.passed, failures: r.failures, reply: r.reply
    }))
  };
}

async function main() {
  const url = process.env.COACHK_URL || DEFAULT_URL;
  let token = process.env.COACHK_TOKEN || "";
  if (!token && process.env.COACHK_INSTALL_ID) {
    const mintUrl = mintUrlFor(url);
    const minted = await postJson(mintUrl, { installId: process.env.COACHK_INSTALL_ID });
    if (minted.status !== 200 || !minted.body || !minted.body.token) {
      console.error("could not mint a per-install token from " + mintUrl + " (HTTP " + minted.status + ")");
      process.exit(2);
    }
    token = minted.body.token;
    console.log("minted a per-install token for " + process.env.COACHK_INSTALL_ID + " (not printed, not stored)");
  }
  if (!token) {
    console.error("set COACHK_TOKEN, or COACHK_INSTALL_ID to mint one from " + mintUrlFor(url));
    process.exit(2);
  }
  const set = JSON.parse(fs.readFileSync(path.join(__dirname, "..", "api", "golden-prompts.json"), "utf8"));
  const setFailures = golden.validateSet(set.cases);
  if (setFailures.length) {
    console.error("golden set invalid: " + setFailures.join("; "));
    process.exit(2);
  }
  const results = [];
  for (const goldenCase of set.cases) {
    let reply = "";
    let error = null;
    try {
      const response = await postJson(url, { messages: goldenCase.messages, mode: goldenCase.mode }, token);
      if (response.status !== 200) error = "HTTP " + response.status + " " + (response.body && response.body.error ? response.body.error : "");
      else reply = response.body && typeof response.body.reply === "string" ? response.body.reply : "";
    } catch (e) {
      error = String((e && e.message) || e);
    }
    const score = error ? { passed: false, failures: [error] } : golden.scoreReply(goldenCase, reply);
    results.push({ id: goldenCase.id, mode: goldenCase.mode, passed: score.passed, failures: score.failures, reply });
    console.log((score.passed ? "PASS" : "FAIL") + " " + goldenCase.id + (score.passed ? "" : " — " + score.failures.join("; ")));
  }
  const passed = results.filter((r) => r.passed).length;
  console.log(passed + "/" + results.length + " golden prompts passed");
  const outIndex = process.argv.indexOf("--out");
  if (outIndex !== -1 && process.argv[outIndex + 1]) {
    const outPath = process.argv[outIndex + 1];
    fs.mkdirSync(path.dirname(outPath), { recursive: true });
    fs.writeFileSync(outPath, JSON.stringify(buildReport(results, url), null, 2) + "\n");
    console.log("report written to " + outPath);
  }
  process.exit(passed === results.length ? 0 : 1);
}

if (require.main === module) main().catch((error) => { console.error(error); process.exit(2); });

module.exports = { postJson, buildReport, mintUrlFor, DEFAULT_URL };
