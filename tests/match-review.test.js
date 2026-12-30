/* Match Review engine tests (Nov 25 2026, Instinct). Unit scope: engine logic only, not UI flow. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const store = new Map();
const localStorage = { getItem: k => store.has(k) ? store.get(k) : null, setItem: (k, v) => store.set(k, String(v)), removeItem: k => store.delete(k) };
const E = new Function("localStorage", fs.readFileSync(path.join(__dirname, "..", "js/match-review-engine.js"), "utf8") + "\nreturn MatchReviewEngine;")(localStorage);
const ev = (type, team, x, period = 1) => ({ type, team, x, y: 30, period, minute: 5 });
const many = (n, f) => Array.from({ length: n }, (_, i) => f(i));
const TXT = { interpretation: "We lose the ball in the middle because the pivot is not offering an angle.", alternative: "The opponent pressed unusually high this match.", disprove: "If turnovers happen equally with the pivot open.", principle: "Rest defence 3+1 at all times" };

test("facts count only logged events and flag small samples", () => {
  const f = E.facts([ev("turnover", "us", 50), ev("shot", "them", 90, 2)]);
  assert.equal(f.us.turnover, 1); assert.equal(f.them.shot, 1);
  assert.equal(f.half[2].them, 1); assert.equal(f.zones.them.attacking, 1);
  assert.equal(f.enough, false); assert.match(f.caution, /Only 2 events/);
  assert.equal(E.facts([]).n, 0);
});
test("suggestions come from facts and are never produced for the unclear option", () => {
  const evs = [...many(4, () => ev("turnover", "us", 50)), ...many(3, () => ev("shot", "them", 20)), ...many(4, () => ev("pass", "us", 40))];
  const s = E.suggest(E.facts(evs));
  assert.ok(s.includes("turnovers") && s.includes("rest-defence"));
  assert.ok(!s.includes("unclear"));
});
test("only missing structure blocks; small logs, causal wording and absolutes are warnings", () => {
  const small = E.facts([ev("turnover", "us", 50)]);
  const blocked = E.check({ ...TXT, alternative: "", disprove: "", facts: small });
  assert.deepEqual(blocked.flags.map(x => x.id), ["alt", "disprove"]);
  const c = E.check({ ...TXT, interpretation: "We always lose it because the pivot hides.", facts: small });
  assert.equal(c.ok, true, "causal and absolute wording must not block");
  const w = c.warnings.map(x => x.id);
  assert.ok(w.includes("cause") && w.includes("absolute") && w.includes("small"));
  assert.ok(E.check({ ...TXT, principle: "", facts: small }).warnings.some(x => x.id === "principle"));
  assert.equal(E.check({ ...TXT, principle: "", facts: small }).ok, true);
});
test("build refuses missing structure; otherwise stores a session linked to the coach's own text", () => {
  store.clear(); E.load();
  const facts = E.facts(many(12, () => ev("turnover", "us", 50)));
  assert.throws(() => E.build({ ...TXT, alternative: "", problemId: "turnovers", facts }), /rival/);
  const r = E.build({ ...TXT, problemId: "turnovers", facts });
  assert.equal(r.action.steps.map(s => s.stage).join(","), "Unopposed,Opposed,Game-like");
  const L = r.action.linked;
  assert.ok(L.testA.includes(TXT.interpretation) && L.testB.includes(TXT.alternative) && L.against.includes(TXT.disprove));
  assert.ok(L.principle === TXT.principle);
  assert.match(L.baseline, /12 turnovers in 12 logged events/);
  assert.match(r.action.steps[1].form, /not a controlled test/);
  assert.match(r.action.steps[1].form, /2 touches max.*up to 5 seconds/);
  assert.match(r.action.constraint, /practice rules, not tactical laws/);
  assert.ok(r.action.matched.includes("same area and numbers"));
  E.load(); assert.equal(E.state.reviews.length, 1);
  // A rest-defence review needs a log that shows it: opponent chances plus our turnovers.
  const restFacts = E.facts([...many(3, () => ev("shot", "them", 90)), ...many(2, () => ev("turnover", "us", 50)), ...many(7, () => ev("pass", "us", 40))]);
  const r2 = E.build({ ...TXT, problemId: "rest-defence", facts: restFacts }); assert.notEqual(r2.action.title, r.action.title);
});
test("follow-up compares the same count and refuses to claim cause", () => {
  store.clear(); E.load();
  const f1 = E.facts(many(12, () => ev("turnover", "us", 50)));
  const r = E.build({ ...TXT, problemId: "turnovers", facts: f1 });
  const f2 = E.facts([...many(5, () => ev("turnover", "us", 50)), ...many(8, () => ev("pass", "us", 50))]);
  const u = E.followUp(r.id, f2, "Looked calmer");
  assert.match(u.followUp.comparison, /12 before, 5 now/);
  assert.match(u.followUp.comparison, /does not prove/);
  const f3 = E.followUp(E.build({ ...TXT, problemId: "turnovers", facts: E.facts([ev("turnover", "us", 50)]) }).id, f2, "");
  assert.match(f3.followUp.comparison, /not reliable/);
});
test("principles are read from the Game Model text without changing it", () => {
  const text = { transitions: "Loss: nearest two swarm", attack: "Overload", defence: "" };
  const before = JSON.stringify(text);
  const p = E.principles(text, "turnovers");
  assert.equal(p.length, 1); assert.equal(p[0].phase, "transitions");
  assert.equal(JSON.stringify(text), before);
});
test("practice settings are editable, validated, and re-render the session", () => {
  store.clear(); E.load();
  const facts = E.facts(many(12, () => ev("turnover", "us", 50)));
  const r = E.build({ ...TXT, problemId: "turnovers", facts, params: { touches: 3, secs: 99 } });
  assert.equal(r.params.touches, 3); assert.equal(r.params.secs, 5, "out-of-range value falls back to default");
  assert.match(r.action.steps[1].form, /3 touches max/);
  const u = E.setParams(r.id, { touches: 1, secs: 8 });
  assert.match(u.action.steps[1].form, /1 touches max.*up to 8 seconds/);
  assert.match(u.action.constraint, /1-touch limit and a 8-second/);
  assert.ok(!/\{\w+\}/.test(JSON.stringify(u.action)), "no unfilled tokens");
  E.load(); assert.equal(E.state.reviews[0].params.secs, 8);
  const none = E.build({ ...TXT, problemId: "unclear", facts });
  assert.deepEqual(none.params, {}); assert.equal(none.action.matched.length, 0);
});
test("session designer draft follows the contract, keeps order, is text-only and requires problem and principle", () => {
  store.clear(); E.load();
  const facts = E.facts(many(12, () => ev("turnover", "us", 50)));
  const r = E.build({ ...TXT, problemId: "turnovers", facts });
  const d = E.toSessionDraft(r, { band: "U15", squad: 16 });
  assert.equal(d.version, 1); assert.equal(d.source, "match-review:" + r.id);
  assert.ok(d.problem.length >= 12 && d.principle.length >= 8);
  assert.equal(d.rival, TXT.alternative); assert.equal(d.disconfirming, TXT.disprove); assert.ok(d.measure);
  assert.equal(d.approach, "ladder"); assert.equal(d.band, "U15"); assert.equal(d.squad, 16);
  assert.deepEqual(d.steps.map(s => s.name), ["Unopposed", "Opposed", "Game-like"]);
  assert.ok(d.steps.every(s => s.minutes > 0 && s.detail && !("drillId" in s)));
  assert.equal(d.minutes, d.steps.reduce((n, s) => n + s.minutes, 0));
  assert.match(d.steps[1].detail, /Exercise rule:/);
  const noPrin = E.build({ ...TXT, principle: "", problemId: "turnovers", facts });
  assert.throws(() => E.toSessionDraft(noPrin), /principle/);
  assert.equal("band" in E.toSessionDraft(r), false);
});
