const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
global.window = global;
global.localStorage = { _m: new Map(), getItem(k) { return this._m.has(k) ? this._m.get(k) : null; }, setItem(k, v) { this._m.set(k, String(v)); } };
const ROOT = path.join(__dirname, "..");
global.GMSim = require("../js/gm-sim.js");
global.pitchSVG = new Function(fs.readFileSync(path.join(ROOT, "js/pitch.js"), "utf8").split("/* ---- Animation engine")[0] + "; return pitchSVG;")();
global.GMScenarios = require("../js/gm-scenarios.js");
const { GMStudio } = require("../js/gm-studio.js");

test("pitch renders 11 players and an overlay per principle", () => {
  const m = GMSim.emptyModel(); GMSim.addPrinciple(m, "defend", "backPass", "press"); GMSim.addPrinciple(m, "defend", "ballLoss", "restDefence");
  const html = GMStudio.pitchHTML(m, "defend");
  assert.strictEqual((html.match(/r="2.3"/g) || []).length, 11);
  assert(html.includes("press") && html.includes("rest defence"));
});
test("opponent is visible on the pitch and roles are labelled", () => { const m = GMSim.emptyModel(); m.roles.defend[5] = "holdingSix"; const h = GMStudio.pitchHTML(m, "defend", "highPress", 5, "4-4-2"); assert.strictEqual((h.match(/data-opp="1"/g) || []).length, 11); assert(h.includes("Holding six")); });
test("low block sits deeper than high press", () => { const x = (k) => Math.min(...GMStudio.oppPositions(k, "4-4-2").map(p => p[0])); assert(x("lowBlock") > x("highPress")); });
test("every action has a visual and a label", () => {
  const src = fs.readFileSync(path.join(ROOT, "js/gm-studio.js"), "utf8");
  GMSim.ACTIONS.forEach(a => { assert(new RegExp("\\b" + a + ": \\{ (zone|arrow)").test(src), "viz " + a); assert(new RegExp("\\b" + a + ": \"").test(src), "label " + a); });
  GMSim.TRIGGERS.forEach(t => assert(new RegExp("\\b" + t + ": \"").test(src), "trigger " + t));
});
test("scenario trace shows assumptions and no percentages", () => { const h = GMStudio.scenarioHTML(GMScenarios.runScenario(GMSim.emptyModel(), GMScenarios.SCENARIOS[0])); assert(/Assumptions/.test(h) && !/%/.test(h)); });
test("export maps phases into the text model keys", () => { const m = GMSim.emptyModel(); GMSim.addPrinciple(m, "transDef", "ballLoss", "counterPress"); const o = GMStudio.exportToTextModel(m); assert(o.transitions[0].includes("counter-press")); });
test("user text is escaped", () => { assert.strictEqual(GMStudio.esc("<b>"), "&lt;b&gt;"); });
test("Coach K summary lists phases and asks to be challenged", () => { const t = GMStudio.summaryText(GMSim.emptyModel(), null, []); assert(/Challenge my thinking/.test(t) && /Build-up/.test(t)); });
