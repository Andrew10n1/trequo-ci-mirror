/* Match Review quality regressions (Nov 25 2026, Instinct). Engine logic only, not UI flow or pixels. */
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
const reset = () => { store.clear(); E.load(); };

test("a rival that only repeats the interpretation is blocked", () => {
  const facts = E.facts(many(12, () => ev("turnover", "us", 50)));
  const same = { ...TXT, alternative: TXT.interpretation.toUpperCase() + "!!", problemId: "turnovers", facts };
  const c = E.check(same);
  assert.equal(c.ok, false);
  assert.ok(c.flags.some(f => f.id === "alt-same"));
  assert.throws(() => E.build(same), /repeats your interpretation/);
  assert.equal(E.check({ ...TXT, problemId: "turnovers", facts }).ok, true, "a genuine rival still passes");
});

test("a disproof that repeats another field is blocked", () => {
  const facts = E.facts(many(12, () => ev("turnover", "us", 50)));
  const c = E.check({ ...TXT, disprove: TXT.alternative, facts });
  assert.ok(c.flags.some(f => f.id === "disprove-same"));
});

const timed = (n, t0, type = "turnover") => many(n, i => ({ ...ev(type, "us", 50), t: t0 + i * 1000 }));

test("follow-up is refused only when the current log still holds events the review was built from", () => {
  reset();
  const base = timed(12, 1_800_000_000_000);
  const r = E.build({ ...TXT, problemId: "turnovers", facts: E.facts(base) });
  assert.equal(r.observed.ids.length, 12);
  assert.throws(() => E.followUp(r.id, E.facts(base), "same log"), /same match log/);
  assert.throws(() => E.followUp(r.id, E.facts([...base, ...timed(3, 1_800_000_100_000)]), "same match, more events"), /same match log/);
  assert.equal(E.state.reviews[0].followUp, null);
  assert.equal(E.state.reviews[0].status, "open");
});

test("a different match with IDENTICAL counts is a legitimate comparison", () => {
  reset();
  const r = E.build({ ...TXT, problemId: "turnovers", facts: E.facts(timed(12, 1_800_000_000_000)) });
  const u = E.followUp(r.id, E.facts(timed(12, 1_800_900_000_000)), "next match");
  assert.equal(u.status, "followed-up");
  assert.match(u.followUp.comparison, /12 before, 12 now/);
  assert.doesNotMatch(u.followUp.comparison, /no stored log identity/);
});

test("a review without stored log identity is compared with a caveat, not blocked", () => {
  reset();
  const r = E.build({ ...TXT, problemId: "turnovers", facts: E.facts(many(12, () => ev("turnover", "us", 50))) });
  assert.equal(r.observed.ids.length, 0);
  const u = E.followUp(r.id, E.facts(many(12, () => ev("turnover", "us", 50))), "");
  assert.match(u.followUp.comparison, /no stored log identity/);
  const legacy = E.build({ ...TXT, problemId: "turnovers", facts: E.facts(timed(12, 1)) });
  delete legacy.observed.ids;
  assert.match(E.followUp(legacy.id, E.facts(timed(12, 5_000_000)), "").followUp.comparison, /no stored log identity/);
});

test("low-block baseline and follow-up use shots plus chances, matching the suggestion rule", () => {
  reset();
  const f1 = E.facts([...many(10, () => ev("pass", "us", 80)), ev("shot", "us", 80), ev("chance", "us", 85)]);
  assert.deepEqual(E.suggest(f1), ["low-block"]);
  const r = E.build({ ...TXT, problemId: "low-block", facts: f1 });
  assert.match(r.action.linked.baseline, /2 shots and chances in 12 logged events/);
  const f2 = E.facts([...many(8, () => ev("pass", "us", 50)), ev("shot", "us", 80), ev("chance", "us", 85), ev("chance", "us", 85), ev("shot", "us", 70)]);
  const u = E.followUp(r.id, f2, "");
  assert.match(u.followUp.comparison, /shots and chances count: 2 before, 4 now/);
});

test("suggest returns nothing below the minimum event count, even for a vacuous rule", () => {
  assert.deepEqual(E.suggest(E.facts([])), []);
  assert.deepEqual(E.suggest(E.facts(many(5, () => ev("turnover", "us", 50)))), [],
    "5 turnovers look like a problem but the log is too small to say so");
  assert.deepEqual(E.suggest(null), []);
  const s = E.suggest(E.facts(many(12, () => ev("turnover", "us", 50))));
  assert.ok(s.includes("turnovers"));
});

test("a named problem the facts do not support is blocked; a small log is not adjudicated", () => {
  const passes = E.facts(many(12, () => ev("pass", "us", 80)));
  const blocked = E.check({ ...TXT, problemId: "turnovers", facts: passes });
  assert.equal(blocked.ok, false);
  assert.ok(blocked.flags.some(f => f.id === "claim-mismatch"));
  assert.throws(() => E.build({ ...TXT, problemId: "turnovers", facts: passes }), /does not show/);
  assert.equal(E.check({ ...TXT, problemId: "low-block", facts: passes }).ok, true);
  const small = E.facts(many(5, () => ev("turnover", "us", 50)));
  assert.equal(E.check({ ...TXT, problemId: "low-block", facts: small }).ok, true,
    "a 5-event log cannot adjudicate the claim");
  assert.equal(E.check({ ...TXT, problemId: "unclear", facts: passes }).ok, true);
});

test("self-mark against the expert guide is stored with the review", () => {
  reset();
  const facts = E.facts(many(12, () => ev("turnover", "us", 50)));
  const r = E.build({ ...TXT, problemId: "turnovers", facts });
  const guide = E.selfMarkGuide("turnovers");
  assert.equal(guide.id, "ch3");
  assert.equal(guide.evaluate.length, 4);
  const marked = E.selfMark(r.id, [true, false, true, false], 2000);
  assert.deepEqual(marked.selfMark, { guideId: "ch3", checked: 2, total: 4, at: 2000 });
  E.load();
  assert.equal(E.state.reviews[0].selfMark.checked, 2, "the self-mark survives a reload");
  assert.throws(() => E.selfMark(r.id, [true]), /every guide point/);
  assert.equal(E.selfMarkGuide("unclear"), null);
});
