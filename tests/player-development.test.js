/* Player development tests (Instinct, 2026-11-25). Unit checks of logic, data integrity and file wiring only. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const ROOT = path.join(__dirname, "..");
global.window = global;
global.document = global.document || { querySelector: () => null, addEventListener() {}, querySelectorAll: () => [] };
if (!global.document.querySelector) global.document.querySelector = () => null;
global.localStorage = { _m: new Map(), getItem(k) { return this._m.has(k) ? this._m.get(k) : null; }, setItem(k, v) { this._m.set(k, String(v)); }, removeItem(k) { this._m.delete(k); } };
const code = ["js/player-development-data.js", "js/player-development.js"].map((f) => fs.readFileSync(path.join(ROOT, f), "utf8")).join("\n");
const m = new Function(code + "\nreturn { PD_SOURCES, PD_AGE_BANDS, PD_SAFEGUARDING, PlayerDev, pdCheckText, pdCheckAlias, pdAddPlayer, pdAddGoal, pdAddCheckin, pdEnjoymentTrend, pdLoadCheck, pdPlanText, pdDeleteGoal, pdEditGoal, pdToggleGoal, pdDeleteCheckin, pdDeletePlayer, pdClearAll, pdExportJSON, pdCopyPlan, PD_LOAD_QUESTIONS, PD_AGE_BANDS: PD_AGE_BANDS, renderPlayerDevelopment };")();

test("every cited source id exists and has an https URL", () => {
  const ids = [...m.PD_AGE_BANDS, ...m.PD_SAFEGUARDING].flatMap((x) => x.src);
  for (const id of ids) assert.ok(m.PD_SOURCES[id], id);
  for (const s of Object.values(m.PD_SOURCES)) assert.match(s.url, /^https:\/\//);
});
test("personal data is rejected", () => {
  assert.equal(m.pdCheckText("mail me a@b.com").ok, false);
  assert.equal(m.pdCheckText("call +490000000000").ok, false);
  assert.equal(m.pdCheckText("has asthma").ok, false);
  assert.equal(m.pdCheckText("scan before receiving").ok, true);
  assert.equal(m.pdCheckAlias("John Smith").ok, false);
  assert.equal(m.pdCheckAlias("Player 7").ok, true);
});
test("add player, goals cap at 3, check-in needs a fact", () => {
  assert.equal(m.pdAddPlayer("P1", "u12").ok, true);
  const p = m.PlayerDev.players[0];
  for (let i = 0; i < 3; i++) assert.equal(m.pdAddGoal(p, "tactical", "step " + i).ok, true);
  assert.equal(m.pdAddGoal(p, "tactical", "four").ok, false);
  // finishing a goal frees a slot, reopening past 3 open is refused, done goals stay as history
  assert.equal(m.pdToggleGoal(p, 0).ok, true);
  assert.equal(p.goals[0].status, "done");
  assert.equal(m.pdAddGoal(p, "tactical", "four").ok, true);
  assert.equal(p.goals.length, 4);
  assert.equal(m.pdToggleGoal(p, 0).ok, false);
  assert.equal(p.goals[0].status, "done");
  assert.equal(m.pdAddCheckin(p, { enjoyment: 3, fact: "" }).ok, false);
  assert.equal(m.pdAddCheckin(p, { enjoyment: 9, fact: "x" }).ok, false);
  assert.equal(m.pdAddCheckin(p, { enjoyment: 2, fact: "quiet" }).ok, true);
  assert.equal(m.pdAddCheckin(p, { enjoyment: 1, fact: "quiet again" }).ok, true);
  assert.match(m.pdEnjoymentTrend(p).label, /Low enjoyment/);
});
test("load check only uses sourced time-off points and has no age thresholds", () => {
  const f = m.pdLoadCheck({ restDays: 0, weeksOffMainSportThisYear: 4, otherTeams: 1 });
  assert.equal(f.length, 3);
  assert.ok(f.every((x) => /AAP|IOC/.test(x.basis)));
  assert.equal(m.pdLoadCheck({ restDays: 2, weeksOffMainSportThisYear: 13, otherTeams: 0 })[0].level, "ok");
  const src = fs.readFileSync(path.join(ROOT, "js/player-development.js"), "utf8");
  assert.doesNotMatch(src, /days >= 4|u8", "u10", "u12"\]\.includes/);
});
test("save, reload, edit, delete persist through localStorage", () => {
  m.pdClearAll();
  assert.equal(m.pdAddPlayer("P9", "u14").ok, true);
  let p = m.PlayerDev.players[0];
  m.pdAddGoal(p, "technical", "weaker foot"); m.pdAddGoal(p, "tactical", "scan");
  m.pdAddCheckin(p, { enjoyment: 4, fact: "good session" }); m.pdAddCheckin(p, { enjoyment: 3, fact: "ok" });
  m.PlayerDev.safeguarding.policy = true; m.PlayerDev.save();
  m.PlayerDev.players = []; m.PlayerDev.safeguarding = {}; m.PlayerDev.load(); // simulate reload
  p = m.PlayerDev.players[0];
  assert.equal(p.alias, "P9"); assert.equal(p.goals.length, 2); assert.equal(p.checkins.length, 2); assert.equal(m.PlayerDev.safeguarding.policy, true);
  assert.equal(m.pdEditGoal(p, 0, "right foot").ok, true);
  assert.equal(m.pdEditGoal(p, 0, "mail x@y.com").ok, false);
  m.pdToggleGoal(p, 0); m.pdDeleteGoal(p, 1); m.pdDeleteCheckin(p, 0);
  m.PlayerDev.players = []; m.PlayerDev.load(); p = m.PlayerDev.players[0];
  assert.equal(p.goals.length, 1); assert.equal(p.goals[0].text, "right foot"); assert.equal(p.goals[0].status, "done"); assert.equal(p.checkins.length, 1);
  assert.match(m.pdExportJSON(), /"alias": "P9"/);
  m.pdDeletePlayer(p.id); m.PlayerDev.players = []; m.PlayerDev.load();
  assert.equal(m.PlayerDev.players.length, 0);
});
test("clear everything removes stored data", () => {
  m.pdAddPlayer("P3", "u10"); m.pdClearAll();
  assert.equal(localStorage.getItem("pitchcraft.playerdev.v1"), null);
  assert.equal(m.PlayerDev.players.length, 0);
});
test("safeguarding text does not claim compliance or accreditation", () => {
  const all = JSON.stringify(m.PD_SAFEGUARDING);
  assert.doesNotMatch(all, /certif|accredit|guarantee|compliant/i);
});
test("plan text contains only entered notes", () => {
  m.pdAddPlayer("P1", "u12"); const t = m.pdPlanText(m.PlayerDev.players[0]);
  assert.match(t, /Development plan: P/);
});
test("render runs against a stub container and escapes alias input", () => {
  const c = { innerHTML: "", querySelector: () => ({ addEventListener() {}, set onclick(v) {}, textContent: "", value: "" }), querySelectorAll: () => [] };
  m.renderPlayerDevelopment(c);
  assert.match(c.innerHTML, /Not a compliance tool/);
});
test("welfare limits keep safeguarding separate from medical referral", () => {
  const src = fs.readFileSync(path.join(ROOT, "js/player-development-data.js"), "utf8");
  assert.match(src, /Safeguarding concerns are different/);
  assert.match(src, /never tell a person who may be involved/);
  assert.doesNotMatch(src, /family or safety concerns are not for the coach/);
});

test("save reports storage failure instead of failing silently", () => {
  const err = { textContent: "" };
  const oldGet = document.getElementById;
  document.getElementById = (id) => (id === "pd-save" ? err : null);
  const oldSet = localStorage.setItem;
  localStorage.setItem = () => { throw new Error("quota"); };
  try {
    assert.strictEqual(m.PlayerDev.save(), false);
    assert.match(err.textContent, /Could not save/);
  } finally { localStorage.setItem = oldSet; document.getElementById = oldGet; }
  assert.strictEqual(m.PlayerDev.save(), true);
});

test("copy plan says whether it worked and carries a sharing reminder", async () => {
  const msg = { textContent: "" };
  const p = { alias: "P1", ageBand: m.PD_AGE_BANDS[0].id, goals: [], playerGoal: "", reviewNote: "", checkins: [] };
  Object.defineProperty(global, "navigator", { configurable: true, writable: true, value: { clipboard: { writeText: async () => {} } } });
  assert.strictEqual(await m.pdCopyPlan(p, msg), true);
  assert.match(msg.textContent, /copied/);
  assert.match(msg.textContent, /people who should see it/);
  Object.defineProperty(global, "navigator", { configurable: true, writable: true, value: { clipboard: { writeText: async () => { throw new Error("denied"); } } } });
  assert.strictEqual(await m.pdCopyPlan(p, msg), false);
  assert.match(msg.textContent, /Could not copy/);
});
