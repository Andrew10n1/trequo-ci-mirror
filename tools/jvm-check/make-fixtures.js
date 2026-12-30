/* Generates parity fixtures from the WEB engines for the Java engines (Nov 25 2026, Instinct). */
const fs = require("node:fs"), path = require("node:path");
const root = path.join(__dirname, "../..");
const mem = new Map();
const ls = { getItem: k => mem.has(k) ? mem.get(k) : null, setItem: (k, v) => mem.set(k, String(v)) };
const read = f => fs.readFileSync(path.join(root, f), "utf8");
const DE = new Function("localStorage", read("js/decision-engine.js") + "\nreturn DecisionEngine;")(ls);
const ME = new Function("localStorage", read("js/match-review-engine.js") + "\nreturn MatchReviewEngine;")(ls);
const out = { decision: [], review: {} };
const whys = ["Press, but the cost is space behind if it fails.", "I just like it that way a lot."];
for (const s of DE.scenarios) {
  const keys = s.cues.filter(c => c.key).map(c => c.id), all = s.cues.map(c => c.id);
  for (const o of s.options) for (const cues of [[], keys, all]) for (const why of whys) {
    const fb = DE.review(s.id, o.id, cues, why);
    out.decision.push({ s: s.id, o: o.id, cues, why, verdict: fb.verdict, cueReading: fb.cueReading, prompts: fb.prompts, alts: fb.alternatives.map(a => a.id) });
  }
}
const LABEL = { shot: "Shot", goal: "Goal", chance: "Chance", pass: "Key pass", linebreak: "Line break", cross: "Cross", turnover: "Turnover", tackle: "Tackle", recovery: "Recovery", press: "Press won" };
const ev = (type, team, x, period) => ({ type, team, x, y: 30, period, minute: 5 });
const events = [];
for (let i = 0; i < 5; i++) events.push(ev("turnover", "us", 40 + i * 5, 1 + (i % 2)));
for (let i = 0; i < 4; i++) events.push(ev("shot", "them", 20 + i, 2));
events.push(ev("pass", "us", 60, 1), ev("chance", "them", 80, 2), ev("linebreak", "them", 50, 1), ev("linebreak", "them", 52, 2));
const zone = x => x < 33.3 ? "Defensive third" : x < 66.7 ? "Middle third" : "Attacking third";
out.review.androidEvents = events.map(e => ({ type: LABEL[e.type], team: e.team, period: e.period, zone: zone(e.x), minute: e.minute }));
const f = ME.facts(events);
out.review.facts = { n: f.n, us: f.us, them: f.them, half: f.half, zones: f.zones, enough: f.enough, caution: f.caution };
out.review.suggest = ME.suggest(f);
const base = { interpretation: "We always lose it because the pivot hides.", alternative: "They pressed higher than usual.", disprove: "Turnovers stay equal when the pivot is open.", principle: "Rest defence 3+1" };
out.review.input = { ...base, problemId: "turnovers", params: { touches: 3, secs: 99 } };
const c = ME.check({ ...base, facts: f });
out.review.check = { ok: c.ok, warnings: c.warnings.map(w => w.id), flagsBlank: ME.check({ ...base, alternative: "", disprove: "", facts: f }).flags.map(x => x.id) };
mem.clear(); ME.load();
const r = ME.build({ ...out.review.input, facts: f }, 1000);
out.review.build = { params: r.params, forms: r.action.steps.map(s => s.form), constraint: r.action.constraint, linked: r.action.linked, matched: r.action.matched, warnings: r.warnings.map(w => w.id) };
const u = ME.setParams(r.id, { touches: 1, secs: 8 });
out.review.setParams = { params: u.params, forms: u.action.steps.map(s => s.form), constraint: u.action.constraint };
const f2 = ME.facts([...events.slice(0, 3), ...Array.from({ length: 9 }, () => ev("pass", "us", 50, 1))]);
out.review.followUpFacts = { n: f2.n, us: f2.us, them: f2.them };
out.review.followUpEvents = [...events.slice(0, 3), ...Array.from({ length: 9 }, () => ev("pass", "us", 50, 1))].map(e => ({ type: LABEL[e.type], team: e.team, period: e.period, zone: zone(e.x) }));
out.review.followUp = ME.followUp(r.id, f2, "ok", 2000).followUp.comparison;
out.review.coach = ME.coachSummary(r).slice(0, 80);
fs.writeFileSync(process.argv[2], JSON.stringify(out));
console.log("fixtures", out.decision.length, "decision cases");
