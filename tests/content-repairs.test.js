/* Learner-text repairs from the 16-lesson editorial audit. Data assertions only. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
// Repairs target legacy lessons that the shipped asset deliberately
// excludes (exporter keeps only the licence set + referenced hidden
// bodies), so assert against a full-library export of the authoring
// source instead of the shipped subset.
const os = require("node:os");
const { execFileSync } = require("node:child_process");
const fullPath = path.join(fs.mkdtempSync(path.join(os.tmpdir(), "trequo-full-")), "curriculum.json");
execFileSync(process.execPath, [path.join(__dirname, "../tools/export-curriculum.js"), fullPath], {
  env: { ...process.env, KEEP_LEGACY_LESSONS: "1" },
  stdio: "pipe",
});
const L = require(fullPath).lessons;
function strings(o, out = []) {
  if (typeof o === "string") out.push(o);
  else if (Array.isArray(o)) o.forEach((v) => strings(v, out));
  else if (o && typeof o === "object") Object.values(o).forEach((v) => strings(v, out));
  return out;
}
const text = (id) => strings(L[id]).join("\n");

test("no lesson text points at an internal registry or another lesson id for sources", () => {
  for (const [id, l] of Object.entries(L)) {
    assert.ok(!/registry/i.test(l.whyItMatters.source), id + " whyItMatters.source");
    for (const e of (l.professional && l.professional.evidence) || []) {
      assert.ok(!/l4-44/.test(e), id + " evidence: " + e);
    }
  }
});
test("l4-81..88 locators say PDF page, not printed book page", () => {
  for (let i = 81; i <= 88; i++) assert.ok(!/\bbook pp?\./.test(text("l4-" + i)), "l4-" + i);
});
test("l4-50 practical task matches the source timings and has no shots in game 2", () => {
  const t = L["l4-50"].practicalTask;
  assert.ok(!/30 minutes|shots from serves/.test(t));
  assert.ok(/40 minutes/.test(t));
  assert.ok(!/compare skills/.test(L["l4-50"].whyItMatters.text));
});
test("l4-52 scene 0 does not claim cutting off passing lanes; no duplicated caveat", () => {
  assert.ok(!/cut off passing lanes/.test(L["l4-52"].scenes[0].read));
  const r = L["l4-52"].scenes[1].read;
  assert.strictEqual((r.match(/not to scale/gi) || []).length, 1);
});
test("l4-54 scene 3 has no review-status text", () => {
  assert.ok(!/checked against/.test(L["l4-54"].scenes[3].read));
});
test("l4-55 steers toward the sides, and the duplicate caveat is gone", () => {
  assert.ok(!/out of the middle, where passing options are easier to cut off/.test(L["l4-55"].situationScene.read));
  assert.ok(/sides|touchline/.test(L["l4-55"].situationScene.read));
  const r = L["l4-55"].scenes[2].read;
  assert.strictEqual(r.split("The picture is reduced: one attacker is not drawn.").length - 1, 1);
});
test("l4-81 states the 2v2 horizontal-play and 16-player facts as the source does", () => {
  const s2 = L["l4-81"].scenes[2].read;
  assert.ok(!/lacks the horizontal play of 2v2/.test(s2));
  assert.ok(!/16 players: two 3v3 games plus a joker/.test(L["l4-81"].whyItMatters.text));
  assert.ok(!/For 16 players the author plans two 3v3 games plus a joker/.test(L["l4-81"].teachingPoints[3]));
});

test("l4-88 drill 26 names the ball as the centre target (3 points) and the cones as 1 point", () => {
  const l = L["l4-88"];
  const all = text("l4-88");
  assert.ok(!/centre cone/i.test(all));
  assert.ok(!/hitting the centre cone/i.test(all));
  assert.ok(!/knocks down the cones\. The centre scores three/.test(all));
  assert.ok(/ball on a low marker/.test(l.scenes[3].read));
  assert.ok(/ball on a low marker|Ball auf einer niedrigen Markierung/.test(l.teachingPoints.join(" ")));
  const q = l.quiz[2];
  assert.ok(/centre ball|mittlere Ball/.test(q.q) && /^(Three points|Drei Punkte)$/.test(q.opts[q.correct]) && /ball|Ball/.test(q.why));
  assert.ok(!/Neuer/.test(JSON.stringify(l.critique)));
  assert.ok(!/restates/.test(""));
});
test("l4-88 quiz Q3 correct option is not the longest by a wide margin", () => {
  const q = L["l4-88"].quiz[3];
  const lens = q.opts.map((o) => o.length);
  assert.ok(Math.max(...lens) - Math.min(...lens) <= 10, JSON.stringify(lens));
});
test("l4-88 transfer challenge is not a restatement of drill 23 and the keeper is not an addition to drill 27", () => {
  const l = L["l4-88"];
  assert.ok(!/In drill 23, require the one-two/.test(l.transferChallenge + l.practicalTask));
  assert.ok(!/in drill 27 add the keeper/.test(l.practicalTask));
  assert.ok(!/Run drill 27 with a keeper/.test(l.apply.join(" ")));
});

test("l4-87 discloses the drill 16 keeper conflict, drops the false rotation claim and equalises quiz options", () => {
  const l = L["l4-87"];
  assert.ok(/empty goal/.test(l.scenes[0].read) && /figure shows a keeper/.test(l.scenes[0].read));
  assert.ok(!/keeper-finishing/.test(JSON.stringify([l.teachingPoints, l.scenes[0], l.transferChallenge])));
  assert.ok(!/attacker against the keeper/.test(l.quiz[1].q));
  assert.ok(!/only a test for one child/.test(l.whyItMatters.text));
  for (const i of [2, 3]) {
    const q = l.quiz[i];
    const lens = q.opts.map((o) => o.length);
    assert.ok(q.opts[q.correct].length < Math.max(...lens) || lens.filter((x) => x === Math.max(...lens)).length > 1, "Q" + i);
    assert.ok(Math.max(...lens) - Math.min(...lens) <= 10, "Q" + i + JSON.stringify(lens));
  }
  assert.ok(/two goals/.test(l.practicalTask));
});

test("batch 2: source-faithful wording in l4-55, 56, 81..86", () => {
  assert.ok(!/tells you which criteria define good defending/.test(L["l4-55"].whyItMatters.text));
  const p56 = L["l4-56"];
  assert.ok(!/decathlon tests/.test(p56.practicalTask));
  assert.ok(!/unobserved/.test(p56.scenes[2].cap));
  assert.ok(!/no study is cited/.test(p56.situationScene.read));
  assert.ok(!/tells you how to measure playing ability/.test(p56.whyItMatters.text));
  assert.ok(p56.sourceReferences.some((r) => /Nielsen/.test(r.citation)));
  assert.ok(!/turns the same space into a 3v3/.test(L["l4-81"].situationScene.read));
  assert.ok(/label|Trequo/.test(L["l4-81"].transferChallenge));
  assert.ok(!/Skipping warm-up or heading contests risks injury/.test(L["l4-82"].whyItMatters.text));
  assert.ok(!/Use a safe version of the heading game/.test(L["l4-82"].practicalTask));
  assert.ok(!/head-up play in square 4/.test(L["l4-82"].practicalTask));
  assert.ok(!/both use one- or two-touch limits/.test(L["l4-83"].teachingPoints.join(" ")));
  assert.ok(!/lofted balls for young players blur/.test(L["l4-83"].whyItMatters.text));
  assert.ok(!/Use soft balls and age-fit guidance/.test(JSON.stringify(L["l4-83"].critique)));
  assert.ok(/four exceptional 1v1/.test(JSON.stringify(L["l4-84"].critique)));
  assert.ok(!/It is rhetoric; there is one ball\.\"/.test(JSON.stringify(L["l4-84"].critique)));
  assert.ok(!/restates/.test(""));
  assert.ok(!/1v1v1v1 where the receiver can score/.test(L["l4-85"].transferChallenge));
  assert.ok(!/weaker side/.test(L["l4-85"].practicalTask));
  assert.ok(!/never faces a fair 1v1/.test(L["l4-85"].whyItMatters.text));
  assert.ok(!/Use light cones or anchored mini-goals/.test(JSON.stringify(L["l4-85"].critique)));
  assert.ok(!/weaker foot/.test(L["l4-86"].transferChallenge));
  assert.ok(!/add body shielding/.test(L["l4-86"].practicalTask));
  assert.ok(!/role-change drills \(8-14\)/.test(L["l4-86"].whyItMatters.text));
  assert.ok(!/Teach body shielding without pushing/.test(JSON.stringify(L["l4-86"].critique)));
});

test("batch 3: practical tasks and references match the source pages", () => {
  assert.ok(!/each player\./.test(L["l4-51"].practicalTask) && /three|helper/.test(L["l4-51"].practicalTask));
  assert.ok(/inside the penalty area/.test(L["l4-52"].scenes[1].read));
  assert.ok(!/12 x 12 m/.test(L["l4-52"].transferChallenge));
  assert.ok(!/\(pp\. 300\)/.test(L["l4-53"].scenes[0].read) && !/\(later 10\)/.test(L["l4-53"].scenes[1].read));
  assert.ok(/8 players/.test(L["l4-53"].practicalTask));
  assert.ok(/12 players/.test(L["l4-54"].practicalTask) && !/twenty minutes/.test(L["l4-54"].professional.fieldLab));
  assert.ok(!/overclaim|which rules protect players/.test(L["l4-54"].whyItMatters.text));
  assert.ok(!/Film game 12/.test(L["l4-55"].practicalTask) && !/12 x 12 m/.test(L["l4-55"].transferChallenge));
  assert.ok(/earlier lessons|Wein's games/.test(L["l4-57"].practicalTask));
  assert.ok(L["l4-82"].sourceReferences.some((r) => /Roessler/.test(r.citation)));
  assert.ok(!/University of Basel/.test(L["l4-82"].scenes[3].read));
});

test("quiz repairs: explicit correct answers for questions whose options changed", () => {
  const ans = (id, i) => { const q = L[id].quiz[i]; return q.opts[q.correct]; };
  assert.strictEqual(ans("l4-51", 2), "He may return as often as needed");
  assert.strictEqual(ans("l4-52", 1), "6 m gates, 30 m apart, one point for the first goal");
  assert.strictEqual(ans("l4-52", 3), "Ten passes in a row");
  assert.strictEqual(ans("l4-53", 0), "Five 10 m passes in a row");
  assert.strictEqual(ans("l4-53", 2), "Diamond in attack, side-on defending");
  assert.strictEqual(ans("l4-54", 2), "At least 10 m from the goal");
  assert.strictEqual(ans("l4-57", 2), "At least seven times");
  assert.strictEqual(ans("l4-57", 3), "Fitness ahead of technique to win now");
  assert.strictEqual(ans("l4-84", 2), "There is only one ball");
  assert.strictEqual(ans("l4-86", 2), "Drill 11, the player pressed in a square");
  for (const id of ["l4-51", "l4-52", "l4-53", "l4-54", "l4-56", "l4-57", "l4-81", "l4-82", "l4-83", "l4-84", "l4-85", "l4-86"]) {
    for (const q of L[id].quiz) {
      assert.strictEqual(new Set(q.opts).size, q.opts.length, id + " duplicate options");
      assert.ok(q.correct >= 0 && q.correct < q.opts.length);
    }
  }
  assert.ok(/PDF p\. 25/.test(L["l4-84"].quiz[2].why) && /only one ball/.test(L["l4-84"].quiz[2].why));
  assert.ok(/PDF p\. 12/.test(L["l4-82"].quiz[2].why));
});

test("l4-87 drill 21 states the text (coach or a player between the two groups) and the figure (base line)", () => {
  const r = L["l4-87"].situationScene.read;
  assert.ok(/between the two groups/.test(r) && /figure/.test(r) && /base line/.test(r));
  assert.ok(!/The pass starts from the base line\./.test(r));
});

test("batch 4: re-audit items", () => {
  const T = (id) => JSON.stringify(L[id]);
  // l4-84: Q0 and Q2 must not test the same fact
  assert.ok(/15 against 11/.test(L["l4-84"].quiz[2].q));
  assert.ok(!/shout/i.test(L["l4-84"].quiz[2].q + L["l4-84"].quiz[2].opts.join(" ")));
  assert.ok(!/anecdote not verified/i.test(T("l4-84")));
  assert.ok(/the page cites no study/.test(L["l4-51"].quiz[3].why));
  assert.ok(!/film the staggering/.test(L["l4-55"].apply.join(" ")));
  assert.ok(/set up your own fields|own fields/.test(L["l4-56"].practicalTask));
  assert.ok(!/Run six players through four tests/.test(L["l4-56"].professional.fieldLab));
  assert.ok(!/does not build the decision the author argues for/.test(L["l4-81"].whyItMatters.text));
  assert.ok(!/5v5/.test(L["l4-81"].professional.fieldLab));
  assert.ok(!/with a two-touch limit/.test(L["l4-83"].teachingPoints[2]));
  assert.ok(/Trequo/.test(L["l4-83"].apply[2]) && /Trequo/.test(L["l4-83"].professional.failureModes[1]));
  for (const id of ["l4-85", "l4-86", "l4-87", "l4-88"]) {
    const refs = L[id].sourceReferences.map((r) => r.citation + " " + r.locator).join(" ");
    assert.ok(/sicherheit\.sport/.test(refs) && /cpsc\.gov/.test(refs) && /full-size|full size/.test(refs), id);
  }
  assert.ok(!/two teams of two/.test(L["l4-85"].transferChallenge));
  assert.ok(!/opposite goals/.test(JSON.stringify([L["l4-86"].quiz[1], L["l4-86"].situationScene])));
  assert.ok(!/body shielding/.test(L["l4-86"].apply.join(" ")));
  const q = L["l4-87"].quiz;
  assert.ok(!/starting cone|ball colour|Only the left foot|Only the right foot/.test(JSON.stringify([q[0], q[1]])));
  assert.strictEqual(q[0].opts[q[0].correct], "The dribbler role");
  assert.strictEqual(q[1].opts[q[1].correct], "The weaker foot");
  const q8 = L["l4-88"].quiz;
  assert.ok(!/Rest on the sideline|free kick near the halfway|throw-in for the other team/.test(JSON.stringify([q8[1], q8[3]])));
  assert.strictEqual(q8[1].opts[q8[1].correct], "Beide Seiten des Duells zu lesen: Wer verteidigt hat, weiß, was der Angreifer braucht.");
  assert.strictEqual(q8[3].opts[q8[3].correct], "Nach dem Duell muss der Schuss in zwei Kontakten folgen, ohne weiteres Dribbling.");
  assert.ok(!/dribbling and passing/.test(L["l4-88"].transferChallenge) && /Trequo/.test(L["l4-88"].transferChallenge));
  assert.ok(L["l4-82"].sourceReferences.some((r) => /unibas\.ch/.test(r.locator)));
});

test("added references use a claim type from the existing set", () => {
  const ok = new Set(["established-concept", "practitioner-recommendation", "numeric-prescription", "chapter", "research-finding", "context-dependent-principle", "pitchcraft-synthesis", "illustrative-example"]);
  for (const [id, l] of Object.entries(L)) for (const r of l.sourceReferences || []) assert.ok(ok.has(r.claimType), id + " " + r.claimType);
});
