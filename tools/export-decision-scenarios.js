/* Generates the Android assets from the web data so web and Android cannot drift (Nov 25 2026, Instinct).
   Usage: node tools/export-decision-scenarios.js */
const fs = require("node:fs");
const path = require("node:path");
const root = path.join(__dirname, "..");
const ls = { getItem: () => null, setItem() {} };
const read = (f) => fs.readFileSync(path.join(root, f), "utf8");
const DE = new Function("localStorage", read("js/decision-engine.js") + "\nreturn DecisionEngine;")(ls);
const ME = new Function("localStorage", read("js/match-review-engine.js") + "\nreturn MatchReviewEngine;")(ls);
const out = path.join(root, "android/app/src/main/assets");
const scenarios = DE.scenarios.concat(DE.dataGroundedScenarios || []);
fs.writeFileSync(path.join(out, "decision_scenarios.json"), JSON.stringify({ version: 1, generated: "web js/decision-engine.js", scenarios }, null, 1));
fs.writeFileSync(path.join(out, "match_review_templates.json"), JSON.stringify({ version: 1, generated: "web js/match-review-engine.js",
  problems: ME.problems.map(p => ({ id: p.id, label: p.label, principleHint: p.principleHint, measure: p.measure, session: p.session })) }, null, 1));
console.log("exported", scenarios.length, "scenarios (" + (scenarios.length - DE.scenarios.length) + " data-grounded),", ME.problems.length, "problem templates");
