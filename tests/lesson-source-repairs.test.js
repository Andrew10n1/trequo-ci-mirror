'use strict';
// Source-audit repairs for 19 unapproved lessons (audit report of HEAD 7b4d00f). Asserts old wording is gone and corrected wording present.
const fs = require('fs');
const path = require('path');
const c = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'android/app/src/main/assets/curriculum.json'), 'utf8'));
const L = c.lessons;
const get = (o, p) => p.reduce((a, k) => a[k], o);
const EDITS = [["l4-45", ["situationScene", "read"], "play outside the goal (p. 259)", "play outside the goal (p. 260)"], ["l4-45", ["professional", "evidence", 2], "(pp. 259-260)", "(p. 260)"], ["l4-45", ["transferChallenge"], "Add a defender in exercise 16 and keep the six-second limit on the 2:1.", "Play the book's 3v2 variant of exercise 16 (three attackers, two defenders) and, as our own adaptation (the book states no time limit for the variant), keep the six-second limit."], ["l4-45", ["quiz", 2, "opts", 2], "Hard central shots with opponents near, or wet or very fast high shots", "Hard central shots, or wet or very fast ones"], ["l4-46", ["scenes", 1, "read"], "decides in a fraction of a second,", "decides in a fraction of a second (p. 264),"], ["l4-47", ["teachingPoints", 1], "going down only when the attacker commits,", "going down only after judging the attacker's time and space,"], ["l4-47", ["quiz", 0, "opts", 2], "Only after judging the attacker's timing and space", "Only after judging his timing and space"], ["l4-47", ["scenes", 3, "read"], "two 2:1 games on two cone gates", "a two-stage 2:1 exercise on two cone gates"], ["l4-47", ["sourceReferences", 1, "note"], "two 2:1 games,", "a two-stage 2:1 exercise,"], ["l4-50", ["scenes", 2, "read"], "Game 3 (pp. 283-284) begins", "Game 3 (p. 284) begins"], ["l4-50", ["professional", "evidence", 1], "game 3 rules (pp. 283-284)", "game 3 rules (p. 284)"], ["l4-51", ["quiz", 3, "why"], "Wein, PDF pp. 287-288 (reason 4)", "Wein, p. 288 (reason 4)"], ["l4-53", ["quiz", 3, "why"], "Wein, PDF p. 305: Game 6 variants", "Wein, pp. 304-305: Game 6 variants"], ["l4-53", ["quiz", 3, "opts", 0], "Ten attacks per team, then swap sides", "Ten attacks per team"], ["l4-55", ["scenes", 1, "read"], "avoid the corners, where the defenders pair up more easily", "avoid the corners, where there are fewer ways out"], ["l4-55", ["quiz", 1, "why"], "Wein, PDF p. 312:", "Wein, pp. 312-313:"], ["l4-56", ["scenes", 2, "cap"], "with some free time each session", "with some free time now and then"], ["l4-56", ["practicalTask"], "the 2:2 and 3:3 pair games from", "the 2:2 pair games and the 3:3 trio games from"], ["l4-56", ["professional", "fieldLab"], "Run the 2:2 and 3:3 pair games from", "Run the 2:2 pair games and the 3:3 trio games from"], ["l4-56", ["scenes", 1, "cap"], "(Wein's test 10)", "(schedule test 10)"], ["l4-57", ["scenes", 2, "cap"], "keep a simplified game over weeks", "keep a simplified game for a longer time"], ["l4-81", ["scenes", 0, "read"], "(PDF pp. 8-9)", "(PDF pp. 8-9; the dribbling-first point is on p. 9)"], ["l4-82", ["whyItMatters", "text"], ", and no scaling leaves some players idle.", ", and scale the drill so nobody stands idle (our advice, not the book's)."], ["l4-82", ["scenes", 0, "read"], "(PDF p. 12)", "(PDF pp. 12-13)"], ["l4-85", ["scenes", 0, "read"], "the passer (5, right side, his mini goal behind him on the right) passes left to his partner (9),", "the passer (shown as 5 in our schematic, on the right, his mini goal behind him) passes left to his partner (shown as 9; the book figure has no player numbers),"], ["l4-85", ["teachingPoints", 1], "Drills 3 and 4 are eye-to-eye and diagonal 1v1 forms with support defenders, a middle square and keeper variants.", "Drills 3 and 4 are eye-to-eye and diagonal 1v1 forms with a middle square and keeper variants; only drill 3 has support defenders."], ["l4-85", ["scenes", 1, "cap"], "Drills 3 and 4: eye to eye and diagonal, with support defenders and a middle square.", "Drills 3 and 4: eye to eye and diagonal, with a middle square; drill 3 adds support defenders."], ["l4-85", ["scenes", 1, "read"], "forms with support defenders, a middle square and keeper variants. The support", "forms with a middle square and keeper variants; only drill 3 has support defenders. The support"], ["l4-86", ["teachingPoints", 3], "Drills 13 and 14 use one-twos and runs against the ball with 2v1 and 2v2 progressions,", "Drill 13 uses one-twos and drill 14 runs against the ball, both with 2v1 and 2v2 progressions,"], ["l4-86", ["scenes", 3, "cap"], "a one-two builds a 2v1, and the run goes against the ball.", "drill 13 is a one-two, drill 14 runs against the ball, and the 2v1 is a separate progression."], ["l4-86", ["quiz", 3, "why"], "Drills 13 and 14 use one-twos with 2v1 and 2v2 progressions (pp. 39-40).", "Drill 13 uses one-twos and drill 14 runs against the ball; both have 2v1 and 2v2 progressions (pp. 39-40)."], ["l4-87", ["teachingPoints", 0], "Drills 15 and 16 are quick-transition finishing forms; drill 16 adds", "Drills 15 and 16 are 1v1 finishing forms, with the quick transition in drill 15; drill 16 adds"], ["l4-87", ["scenes", 0, "read"], "as quick-transition 1v1 finishing forms, with the weaker-foot emphasis in drill 16", "as 1v1 finishing forms, with the quick transition in drill 15 and the weaker-foot emphasis in drill 16"], ["l4-87", ["scenes", 0, "cap"], "Drills 15 and 16: quick-transition finishes; drill 16", "Drills 15 and 16: 1v1 finishes, quick transition in drill 15; drill 16"], ["l4-46", ["scenes", 3, "read"], "The picture shows the three attackers and the keeper at the moment a cross arrives.", "The picture shows the three attackers and the keeper at the moment a cross arrives, plus a winger added to deliver it: exercise 33 itself names no crosser, and the winger who crosses comes from exercise 34's set-up."], ["l4-57", ["quiz", 3, "opts", 2], "Changing the rules of a game often", "Moving up to full-size games step by step"], ["l4-55", ["quiz", 1, "opts", 3], "Push him into a corner, side by side", "Stand side by side and wait for him"], ["l4-84", ["teachingPoints", 0], "ball hog label.", "easier to teach a dribbler to pass than a passer to dribble"], ["l4-45", ["transferChallenge"], "and keep the six-second limit.", "and, as our own adaptation (the book states no time limit for the variant), keep the six-second limit."], ["l4-55", ["scenes", 0, "read"], "Each defender pair gets five attempts before pairs and attackers swap, until the best of four pairs is found.", "Each of the two defender pairs gets five attempts; after those first 10 attempts the two pairs swap with the four attackers, until the best of all four pairs is found."]];
let fails = 0;
for (const [l, p, oldS, newS] of EDITS) {
  if (!L[l]) continue; // legacy lesson pruned from the 232-lesson app asset: nothing shipped to audit
  const s = get(L[l], p);
  const exact = typeof p[p.length - 1] === 'number';
  if (exact ? s === oldS : s.includes(oldS)) { console.error('OLD STILL PRESENT', l, JSON.stringify(p), oldS); fails++; }
  if (!s.includes(newS)) { console.error('NEW MISSING', l, JSON.stringify(p), newS); fails++; }
}
for (let k = 50; k <= 57; k++) {
  if (!L['l4-' + k]) continue; // pruned legacy lesson
  for (const [i, q] of L['l4-' + k].quiz.entries()) {
    if (/Wein, PDF pp?\./.test(q.why)) { console.error('PDF label on book page', k, i); fails++; }
  }
}
for (const [id, l] of Object.entries(L)) {
  if (/see l\d+-\d+/.test(JSON.stringify(l))) { console.error('internal lesson id cross-reference in', id); fails++; }
}
// Second source pass (handover 2026-11-29 section 5): six lessons checked against the supplied books.
// Each tuple is [lessonId, path, forbiddenSubstring, requiredSubstring].
const SIX = [
  ["l4-48", ["scenes", 3, "read"], "five from each side", "(2 x 5)"],
  ["l4-48", ["situationScene", "read"], "Laws of the Game 2025/26", "Laws of the Game 2026/27"],
  ["l4-48", ["situationScene", "read"], "prints no figure", "prints no diagram"],
  ["l4-48", ["critique", 1, 1], "give no holding-time limit", "six-second limit (p. 270)"],
  ["l4-49", ["situationScene", "read"], "'Penalty rules and goalkeeper-line requirements", "Penalty rules and goalkeeper-line requirements follow"],
  ["l4-49", ["scenes", 0, "read"], "ten-test decathlon (pp. 273-282)", "ten-test decathlon (pp. 273-281)"],
  ["l4-58", ["scenes", 0, "read"], "talent proposals (p. 329) start", "talent proposals (pp. 329-330) start"],
  ["l4-58", ["scenes", 2, "read"], "session length is his assumption", "session length is his stated session length"],
  // Re-authored in German by the UEFA pathway redesign (7 Dec 2026): the wrong wording must stay gone; the old English
  // replacement text no longer exists, so a null replacement means "no required text, regression check only".
  ["l4-58", ["quiz", 0, "why"], "Wein, PDF p. 329:", null],
  ["l4-90", ["scenes", 3, "read"], "Orange cone pairs are goals", "Grey goals are drawn"],
  ["l4-90", ["situationScene", "read"], "green team on the left, red on the right", "striped shirts on the left, white shirts on the right"],
  ["l4-90", ["critique", 1, 1], "They are optional in the text.", "Drill 1 names keepers"],
  ["l4-91", ["teachingPoints", 0], "Drills 10 and 11 are one-touch finishing forms with outer support players", null],
  ["l4-91", ["situationScene", "read"], "Each orange cone pair is one goal", "Two grey goals are drawn"],
  ["l4-92", ["teachingPoints", 2], "a 3v1 with a counter and a 3v2 with a counter target player", "a separate counter player, not an attacker"],
  ["l4-92", ["situationScene", "read"], "relief runners start once the attackers cross halfway", "players waiting behind the goal line start"],
  ["l4-92", ["whyItMatters", "text"], "attack waves favour the older or faster group", "scale space and anchor goals so the drill suits the group"],
];
for (const [l, p, oldS, newS] of SIX) {
  if (!L[l]) continue; // pruned legacy lesson
  const s = get(L[l], p);
  if (typeof s !== 'string' || s.includes(oldS)) { console.error('OLD STILL PRESENT (six)', l, JSON.stringify(p), oldS); fails++; }
  if (typeof s !== 'string' || (newS !== null && !s.includes(newS))) { console.error('NEW MISSING (six)', l, JSON.stringify(p), newS); fails++; }
}
for (const lid of ["l4-49", "l4-90", "l4-91", "l4-92"]) {
  if (!L[lid]) continue; // pruned legacy lesson
  const ev = get(L[lid], ["professional", "evidence"]).join(' ');
  if (!ev.includes('sicherheit.sport/aus-der-stiftungsarbeit') || !ev.includes('cpsc.gov/safety-education')) {
    console.error('goal safety URLs missing', lid); fails++;
  }
}

// Assessment quality across every authored lesson, not a 25-lesson sample. The corpus is not clean of length cues
// today (481 items across 344 lessons), so this is a ratchet, not a proof of cleanliness: any item whose correct
// option is uniquely longest must be one that already existed, the total may not rise, and the glaring kind
// (correct at least 26 characters longer than the next longest option) must stay at zero.
// 481 reflects the merged corpus: main's newer quiz slices arrived with 37 cued items that an earlier branch had
// already repaired in l4-5, l4-111, l4-180..183, l6-9, l6-43, l6-44, l6-48, l6-49, l7-15, l7-22. Porting those
// option texts is deferred, so the ratchet is pinned to the measured value and may only fall from here.
// Read js/tracks.js directly so the check follows authoring source, not the generated asset.
const authoredSource = fs.readFileSync(path.join(__dirname, '..', 'js', 'tracks.js'), 'utf8');
const authored = new Function('window', 'document', 'localStorage', `${authoredSource}\n; return { lessons: LESSONS };`)({}, {}, { getItem: () => null, setItem: () => {} });
const LENGTH_CUE_BASELINE = 481;
const knownCues = auth => {
  const cues = [];
  for (const [id, lesson] of Object.entries(auth.lessons || {})) {
    (lesson.quiz || []).forEach((q, qi) => {
      const opts = q.opts || [], ci = q.correct;
      if (!Number.isInteger(ci) || ci < 0 || ci >= opts.length) return;
      const cl = String(opts[ci]).length;
      const otherLengths = opts.map((o, i) => i === ci ? -1 : String(o).length).filter(n => n >= 0);
      if (otherLengths.length && otherLengths.every(n => cl > n)) cues.push({ id: `${id}q${qi}`, gap: cl - Math.max(...otherLengths) });
    });
  }
  return cues;
};
const listCues = cues => cues.slice(0, 40).map(c => c.id + (c.gap ? `(+${c.gap})` : '')).join(', ')
  + (cues.length > 40 ? ` … ${cues.length} total` : '');
const lengthCues = knownCues(authored);
const glaringCues = lengthCues.filter(c => c.gap >= 26);
// The original 25-lesson slice stays at zero: these lessons were cleaned and must not drift back.
const LENGTH_SLICE_ZERO = ["l7-7", "l4-102", "l2-24", "l4-67", "l1-3", "l6-11", "l6-7", "l4-53", "l4-68", "l4-74", "l2-3", "l4-12", "l4-7", "l4-70", "l4-73", "l6-21", "l2-25", "l4-146", "l4-164", "l4-38", "l4-56", "l5-4", "l6-1", "l2-10", "l2-12"];
const sliceCues = lengthCues.filter(c => LENGTH_SLICE_ZERO.includes(c.id.replace(/q\d+$/, '')));
if (sliceCues.length) { console.error('length cue in a cleaned slice lesson', listCues(sliceCues)); fails += sliceCues.length; }
if (lengthCues.length > LENGTH_CUE_BASELINE) {
  console.error(`length-cued answers above the recorded ${LENGTH_CUE_BASELINE}: ${lengthCues.length} — ${listCues(lengthCues)}`);
  fails++;
}
if (glaringCues.length) { console.error('glaring length cue (correct >= 26 characters longer)', listCues(glaringCues)); fails++; }
const scannedItems = Object.values(authored.lessons || {}).reduce((n, l) => n + (l.quiz || []).length, 0);
console.log(`length-cue scan: ${lengthCues.length}/${LENGTH_CUE_BASELINE} of ${scannedItems} items across ${Object.keys(authored.lessons || {}).length} lessons`);

// Phase 2 — merged scan: base + Foundation lessons + B lessons + A lessons + P lessons + revision overrides.
// The new content must add zero length cues; the merged total may only fall
// (revisions replace cued quizzes with clean ones). The base-only scan above
// and the EDITS/SIX/C2–S6 slice checks are left untouched on purpose: they pin
// specific base lessons, and the overrides must not disturb them.
const mergedLessons = { ...(authored.lessons || {}) };
{
  const foundationDir = path.join(__dirname, "..", "js", "foundation");
  const foundationFiles = fs.existsSync(foundationDir)
    ? fs.readdirSync(foundationDir).filter((f) => f.startsWith("f-") && f.endsWith(".js")).sort().map((f) => path.join(foundationDir, f))
    : [];
  const foundationMain = path.join(__dirname, "..", "js", "tracks-foundation.js");
  if (fs.existsSync(foundationMain) && foundationFiles.length) {
    const NL = String.fromCharCode(10);
    const foundationSource = foundationFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(foundationMain, "utf8");
    const foundation = new Function("window", "document", "localStorage",
      foundationSource + NL + "; return { lessons: FOUNDATION_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    Object.assign(mergedLessons, foundation.lessons);
  }
  // B track (js/b/b-*.js + js/tracks-b.js), 4 Dec 2026. Same pattern as the
  // Foundation merge above, so the merged cue scan covers the B lessons too:
  // the new content must add zero length cues.
  const bDir = path.join(__dirname, "..", "js", "b");
  const bFiles = fs.existsSync(bDir)
    ? fs.readdirSync(bDir).filter((f) => f.startsWith("b-") && f.endsWith(".js")).sort().map((f) => path.join(bDir, f))
    : [];
  const bMain = path.join(__dirname, "..", "js", "tracks-b.js");
  if (fs.existsSync(bMain) && bFiles.length) {
    const NL = String.fromCharCode(10);
    const bSource = bFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(bMain, "utf8");
    const b = new Function("window", "document", "localStorage",
      bSource + NL + "; return { lessons: B_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    Object.assign(mergedLessons, b.lessons);
  }
  // A track (js/a/a-*.js + js/tracks-a.js), 4 Dec 2026. Same pattern as the
  // Foundation/B merges above, so the merged cue scan covers the A lessons too:
  // the new content must add zero length cues.
  const aDir = path.join(__dirname, "..", "js", "a");
  const aFiles = fs.existsSync(aDir)
    ? fs.readdirSync(aDir).filter((f) => f.startsWith("a-") && f.endsWith(".js")).sort().map((f) => path.join(aDir, f))
    : [];
  const aMain = path.join(__dirname, "..", "js", "tracks-a.js");
  if (fs.existsSync(aMain) && aFiles.length) {
    const NL = String.fromCharCode(10);
    const aSource = aFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(aMain, "utf8");
    const a = new Function("window", "document", "localStorage",
      aSource + NL + "; return { lessons: A_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    Object.assign(mergedLessons, a.lessons);
  }
  // P track (js/p/p-*.js + js/tracks-p.js), 4 Dec 2026. Same pattern as the
  // Foundation/B/A merges above, so the merged cue scan covers the P lessons too:
  // the new content must add zero length cues.
  const pDir = path.join(__dirname, "..", "js", "p");
  const pFiles = fs.existsSync(pDir)
    ? fs.readdirSync(pDir).filter((f) => f.startsWith("p-") && f.endsWith(".js")).sort().map((f) => path.join(pDir, f))
    : [];
  const pMain = path.join(__dirname, "..", "js", "tracks-p.js");
  if (fs.existsSync(pMain) && pFiles.length) {
    const NL = String.fromCharCode(10);
    const pSource = pFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(pMain, "utf8");
    const p = new Function("window", "document", "localStorage",
      pSource + NL + "; return { lessons: P_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    Object.assign(mergedLessons, p.lessons);
  }
  for (const file of fs.readdirSync(path.join(__dirname, "..", "content")).filter((f) => f.startsWith("lesson-revisions-b") && f.endsWith(".json")).sort()) {
    const overrides = require(path.join(__dirname, "..", "content", file));
    for (const [lessonId, fields] of Object.entries(overrides)) {
      if (mergedLessons[lessonId]) Object.assign(mergedLessons[lessonId], fields);
    }
  }
}
const mergedCues = knownCues({ lessons: mergedLessons });
const mergedGlaring = mergedCues.filter((c) => c.gap >= 26);
const mergedItems = Object.values(mergedLessons).reduce((n, l) => n + (l.quiz || []).length, 0);
console.log(`merged length-cue scan: ${mergedCues.length}/${LENGTH_CUE_BASELINE} of ${mergedItems} items across ${Object.keys(mergedLessons).length} lessons`);
if (mergedCues.length > LENGTH_CUE_BASELINE) {
  console.error(`merged length-cued answers above the recorded ${LENGTH_CUE_BASELINE}: ${mergedCues.length} — ${listCues(mergedCues)}`);
  fails++;
}
if (mergedGlaring.length) { console.error("merged glaring length cue (correct >= 26 characters longer)", listCues(mergedGlaring)); fails++; }

// Stage 4 fix pass, 3 Dec 2026: `apply` must be an ARRAY of apply-it steps
// (spec §1.1/§2.1 correction #3) for every MERGED lesson (base + Foundation +
// revision overrides). All 73 revision sidecars carry it as a plain string;
// the old corpus test only asserted `.length`, which a string also satisfies,
// so nothing caught it. A string here must fail.
for (const [id, lesson] of Object.entries(mergedLessons)) {
  if (!Array.isArray(lesson.apply)) { console.error('apply is not an array', id, typeof lesson.apply); fails++; }
}

// Stage 4 fix pass, 4 Dec 2026: third `apply` route — content/lesson-improvements.json
// is merged in tools/export-curriculum.js after the whitelist normalization, so a string
// `apply` there used to be copied verbatim. The export now normalizes at that merge
// point; pin the source file itself here (all 83 `apply` fields are arrays today (65 + 18 legacy-depth practice tasks, 2026-12-25)).
// The merged scan above already sees this route through the committed asset; this
// loop pins the source file so a string fails even when the asset is stale.
// Update the count if the file gains or loses an `apply` field.
{
  const improvements = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'content', 'lesson-improvements.json'), 'utf8'));
  let applyCount = 0;
  for (const [id, entry] of Object.entries(improvements.lessons || {})) {
    const apply = entry && entry.fields && entry.fields.apply;
    if (apply === undefined) continue;
    applyCount++;
    if (!Array.isArray(apply)) { console.error('lesson-improvements apply is not an array', id, typeof apply); fails++; }
    else if (!apply.every((s) => typeof s === 'string' && s.trim())) { console.error('lesson-improvements apply has a non-string or blank step', id); fails++; }
  }
  if (applyCount !== 83) { console.error('lesson-improvements apply count changed', applyCount, 'expected 83'); fails++; }
}

// C2 slice: quiz options and quiz why lines only. Check the effective quiz, i.e. the
// authored quiz unless the lesson-improvements sidecar replaces it.
const c2Side = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'content', 'lesson-improvements.json'), 'utf8')).lessons || {};
const c2Quiz = id => (c2Side[id] && c2Side[id].fields && c2Side[id].fields.quiz) || (authored.lessons[id] || {}).quiz || [];
const C2_ASSESS = ['l4-1','l4-9','l4-11','l4-15','l4-16','l4-33','l4-58','l4-61'];
const C2_THIN = ['l4-1','l4-2','l4-3','l4-4','l4-5','l4-14'];
const c2Anchor = /\b(?:p\.|pp\.|PDF|page|printed|line)\b|\(\d{2,4}\)/i;
const c2Connector = /\b(?:so|because|since|therefore|which|whereas|unlike|not|never|rather|instead|only|means)\b/i;
const c2Thin = w => typeof w !== 'string' || (w.length < 110 && !c2Anchor.test(w) && !c2Connector.test(w));
let c2fails = 0;
for (const id of C2_ASSESS) {
  c2Quiz(id).forEach((q, qi) => {
    const opts = q.opts || [], ci = q.correct;
    if (!Number.isInteger(ci) || ci < 0 || ci >= opts.length) return;
    const cl = String(opts[ci]).length;
    const others = opts.map((o, i) => i === ci ? -1 : String(o).length).filter(n => n >= 0);
    if (others.length && others.every(n => cl > n)) {
      console.error('C2 length cue', id, 'q' + qi, cl, 'vs', others.join(','));
      c2fails++;
    }
  });
}
for (const id of C2_THIN) {
  c2Quiz(id).forEach((q, qi) => {
    if (c2Thin(q.why)) { console.error('C2 thin why', id, 'q' + qi); c2fails++; }
  });
}
if (c2fails) { console.error(c2fails + ' C2 quiz assertions failed'); fails += c2fails; }

// Next bounded slice (25 lessons): quiz options and quiz why lines only.
const s2Side = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'content', 'lesson-improvements.json'), 'utf8')).lessons || {};
const s2Quiz = id => (s2Side[id] && s2Side[id].fields && s2Side[id].fields.quiz) || (authored.lessons[id] || {}).quiz || [];
const S2_IDS = ['l2-15','l2-7','l2-8','l3-10','l3-13','l3-18','l3-19','l3-23','l3-26','l3-39','l3-40','l3-7','l4-124','l4-127','l4-147','l4-149','l4-151','l4-154','l4-156','l4-157','l4-158','l4-159','l4-169','l4-176','l4-179'];
let s2fails = 0;
for (const id of S2_IDS) {
  s2Quiz(id).forEach((q, qi) => {
    const opts = q.opts || [], ci = q.correct;
    if (Number.isInteger(ci) && ci >= 0 && ci < opts.length) {
      const cl = String(opts[ci]).length;
      const others = opts.map((o, i) => i === ci ? -1 : String(o).length).filter(n => n >= 0);
      if (others.length && others.every(n => cl > n)) {
        console.error('slice2 length cue', id, 'q' + qi);
        s2fails++;
      }
    }
    if (c2Thin(q.why)) { console.error('slice2 thin why', id, 'q' + qi); s2fails++; }
  });
}
if (s2fails) { console.error(s2fails + ' slice2 quiz assertions failed'); fails += s2fails; }

// Next bounded slice (30 lessons): quiz options and quiz why lines only. IDs are the
// largest remaining length-cue margins in the approval queue's quiz-rewrite list.
const s3Side = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'content', 'lesson-improvements.json'), 'utf8')).lessons || {};
const s3Quiz = id => (s3Side[id] && s3Side[id].fields && s3Side[id].fields.quiz) || (authored.lessons[id] || {}).quiz || [];
const S3_IDS = ['l7-24','l7-20','l7-11','l6-48','l6-43','l7-13','l6-49','l4-181','l7-14','l7-16','l7-12','l6-23','l4-183','l6-19','l4-185','l8-1','l4-80','l6-22','l6-6','l4-188','l6-14','l4-76','l6-5','l6-44','l6-12','l5-5','l4-5','l4-91','l6-9','l4-98'];
let s3fails = 0;
for (const id of S3_IDS) {
  s3Quiz(id).forEach((q, qi) => {
    const opts = q.opts || [], ci = q.correct;
    if (Number.isInteger(ci) && ci >= 0 && ci < opts.length) {
      const cl = String(opts[ci]).length;
      const others = opts.map((o, i) => i === ci ? -1 : String(o).length).filter(n => n >= 0);
      if (others.length && others.every(n => cl > n)) {
        console.error('slice3 length cue', id, 'q' + qi);
        s3fails++;
      }
    }
    if (c2Thin(q.why)) { console.error('slice3 thin why', id, 'q' + qi); s3fails++; }
  });
}
if (s3fails) { console.error(s3fails + ' slice3 quiz assertions failed'); fails += s3fails; }

// Final 18 quiz length cues in the canonical approval queue, across six lessons.
// Check the effective quiz: the authored quiz unless the lesson-improvements
// sidecar replaces it. Option text is authoring-source only; the generated asset
// is downstream of these files.
const s4Side = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'content', 'lesson-improvements.json'), 'utf8')).lessons || {};
const s4Quiz = id => (s4Side[id] && s4Side[id].fields && s4Side[id].fields.quiz) || (authored.lessons[id] || {}).quiz || [];
const S4_IDS = ['l6-18','l6-13','l4-88','l4-95','l6-8','l4-64'];
let s4fails = 0;
for (const id of S4_IDS) {
  s4Quiz(id).forEach((q, qi) => {
    const opts = q.opts || [], ci = q.correct;
    if (Number.isInteger(ci) && ci >= 0 && ci < opts.length) {
      const cl = String(opts[ci]).length;
      const others = opts.map((o, i) => i === ci ? -1 : String(o).length).filter(n => n >= 0);
      if (others.length && others.every(n => cl > n)) {
        console.error('slice4 length cue', id, 'q' + qi, cl, 'vs', others.join(','));
        s4fails++;
      }
    }
  });
}
if (s4fails) { console.error(s4fails + ' slice4 quiz assertions failed'); fails += s4fails; }

// Slice 5: quiz explanations that only restated the answer (or labelled themselves "applied example") replaced with the reason the answer holds.
const S5 = [
  ["l2-4", 3, "Applied example of the question-led workflow: decide the question first, then count.", "Counting before the question is fixed gives a log nobody can interpret, so decide the question the report should answer before counting events. Asking first decides which events are coded and what the report can support; rating players or writing from the score alone skips that discipline. Take your existing long log, choose one question it can genuinely answer, and recount only the events that bear on it, noting what the log cannot show."],
  ["l5-3", 2, "Applied example on Coyle's account of candid feedback delivered with belonging cues.", "Coyle's account is that candour only lands inside belonging cues, so make candid feedback frequent while building safety too, rather than saving hard words for rare, heavy occasions. Small, regular corrections feel like coaching; a monthly explosion feels like judgement, and players stop listening to protect themselves. Give one honest, specific point per player each week, delivered calmly, and invite their reply before you move on."],
  ["l5-4", 0, "You cannot promise secrecy, and you explain that you will report to someone who can help.", "A secrecy promise conflicts with the duty to report, so the sourced guidance is to stay honest with the child: explain that you cannot keep this secret, say who you will tell and why, and then report it through the named route. Trust is kept by predictable next steps, not by agreeing to silence. Before the season starts, check that you actually know your club's named safeguarding person and reporting route by heart."],
  ["l5-4", 4, "Calm, Listen, Acknowledge, Safety, Support, and avoid showing shock or disbelief.", "CLASS is the sourced first response: stay calm, listen, acknowledge, and think safety and support, asking only open questions and saying clearly that it is not the child's fault. Visible shock, repeated 'are you sure?' checks and leading questions can stop a child talking. Practise the first two sentences out loud before you ever need them, so calm words are ready under pressure."],
  ["l4-4", 0, "The book matches each game with four others at the page bottom to build a session of at least one hour.", "The four numbers at the bottom of a game page point to four matched games that together form a session of about an hour on the same theme. They are a ready-made session plan, not extra reading: pick one game and its four partners and the hour is already sequenced. When you plan on Sunday night, write those five game numbers in order and you have the skeleton before you think about cones or bibs."],
  ["l4-4", 2, "The fun football section is framed around guided discovery over mundane line drills.", "The fun football section teaches through guided discovery rather than mundane line drills, because players find the solution inside a game instead of rehearsing a movement with no decision attached. In a line drill the next action is known before the ball arrives; in a small game it depends on a defender. If your players look bored while queuing, that queue is the problem, so shrink the group and let the game ask the questions."],
  ["l4-117", 1, "The analyst's example in the source rises from 1.3 to 7.2 percent on the carry.", "The trap is remembering the carry as a highlight and missing what the number actually shows: value is situational. In the author's example one carry lifted the chance of a goal within fifteen seconds from about 1.3 percent to about 7.2 percent, because space changed the picture. The decisive check: did the carry move the attack into space the defence could not reach first, or merely look impressive?"],
  ["l4-148", 4, "The lesson records the sessions as the author's account and recommendations. It shows no measured results.", "The sessions are the author's account and recommendations, and the passage shows no measured results, so they are choices to test rather than evidence that they work. A famous club's diary is still a diary. Borrow the 5v2 cap for a fortnight, track how often your midfielders receive facing forward, and let that change, or its absence, decide whether the design earns a permanent place."],
  ["l4-129", 3, "The lesson treats this as the coach's judgement: check, change one thing and check again.", "Repeated losses in zone 1 call for diagnosis before correction: find where the ball is lost, change one option, then replay, because the zones and overloads are the author's recommendations and the coach owns the adjustment. Restarting from halfway or dictating every pass removes the problem instead of teaching through it. Count losses by location for two minutes, change the single biggest cause, and check whether the same loss repeats."],
  ["l4-130", 3, "The lesson treats timing as the coach's judgement: observe, change one thing, check.", "A winger arriving early is a timing problem, so watch the run, change one cue, repeat and check before adding the next progression. Changing the pole, the cue and the winger at once would leave you unable to say what fixed it, and simply ordering him to start later teaches nothing about reading the pass. Pick one cue, such as starting when the passer looks up, and check arrival against the ball over several repetitions."],
  ["l4-170", 3, "The lesson treats it as a manager's quoted explanation.", "Read the 4-0 effort remark as the manager's quoted explanation, because the passage records his own view of expectation rather than a measured cause of the result. A coach may credit intensity after a big win, but scoreline, opponent and early goals could each have shaped the running. Quote him accurately to players, then check your own tracking or video before turning his words into a training target."],
  ["l5-7", 0, "Overload can be self, coach or parent induced.", "The IOC statement names the athlete's own drive, the coach and the parent as sources that can induce psychological overload. Overload is therefore not only pressure applied from outside; a player's own ambition can drive it too. Picture a keen player adding extra sessions nobody asked for and slowly going flat. Check all three sources when a player looks worn down, including what the player is demanding of themselves."],
  ["l5-7", 1, "Autonomy-supportive, mastery-oriented climates give less stress and more intrinsic motivation.", "The IOC statement says coaching education should emphasise autonomy-supportive, mastery-oriented climates. Athletes in such climates report less stress and more intrinsic motivation than athletes in controlling ones. Picture players choosing between two practice variants and judging themselves against yesterday's attempt, not against each other. Check whether your feedback talks about mastering the task, or only about beating team-mates and pleasing you."],
  ["l5-7", 2, "Emotional and physical abuse, including forced physical exertion.", "Forced physical exertion belongs to the IOC list of relational abuse in sport, which covers emotional and physical abuse. Conditioning used as punishment is therefore not a training choice a coach may defend as discipline. Picture extra running ordered in anger after a mistake: the lesson players learn is fear, not fitness. Check that every conditioning element in your plan has a training purpose you could explain calmly."],
  ["l5-7", 4, "Burnout, anxiety, depression and attrition are increased, and social isolation is a concern.", "The AAP report links early specialisation to increased burnout, anxiety, depression and attrition, with social isolation also a concern. The risk comes from the pattern of play over years, not from one hard session. Picture a child playing one sport all year, with no off-season and no other games, slowly losing friends outside the team. Check whether your players have variety and rest built into their year, not only training."],
  ["l8-3", 1, "Checked against the supplied copy of Soccer Brain (Section 1, Ch. 3).", "The source is named explicitly in this lesson: Abrahams, Soccer Brain, Section 1, Chapter 3, titled 'Be a 1%er'. It is not presented as a club handbook, a replicated academy study, or material from a course the author attended. What matters is that it was checked against the supplied copy rather than taken from a title alone. For example, anyone tracing the source opens exactly that chapter and finds the framing there. With any origin question, first check whether author, book, section and chapter are named together."],
  ["l8-3", 2, "Applied example based on Abrahams' 1%er idea. The weekly plan is this lesson's.", "The attributed framing suggests a small, specific gain every day, not one big leap at the end of the season, one huge target before the last match, or skipping targets and relying on talent. Small gains can be reviewed and corrected week by week, while a single breakthrough can be neither planned nor honestly checked. For example, today the holding midfielder scans over his shoulder before every reception, and tomorrow that one habit stays. On Friday, check only that one thing: was it practised daily, and is it visible in the game?"],
  ["l3-9", 0, "Each action starts with the goalkeeper's distribution releasing a flat line.", "In Seeger's 1.5.2 form each action starts with the keeper's distribution, a flat release, so the defending line reacts to a real ball coming out rather than to a whistle. That first pass sets the height of the line and the speed of the shift, exactly as in a match build-up. If your keeper rolls the ball slowly, the defence rehearses a picture that will never happen on Saturday."],
  ["l3-14", 0, "The end of the first duel is simultaneously the start signal for the next, larger game.", "In Seeger's chain forms 1.7.1 to 1.7.4 the end of the first duel is itself the start signal for the next, larger game with the second ball, ending with a shot, a goal or a won ball. Scanning and recovering after a contest therefore become the first action of the next game, not an afterthought. If players celebrate or complain after the duel, they are already late for the ball that matters next."],
  ["l3-14", 1, "Four consecutive passes have to be earned before a finish on any of six mini-goals.", "In Chaos 3v3 with six goals a team must first play four consecutive passes without an opponent touching the ball, and only then may it finish on any of the six mini-goals. The pass count stops shooting from the first loose touch and forces the team to keep the ball while the picture keeps changing around them. Count the passes aloud together; the shared count is also a communication exercise under disorder."],
  ["l3-16", 0, "The hall limits field and goal sizes, but exactly these conditions offer design potential.", "The hall limits field and goal sizes, but Seeger treats exactly these conditions as design potential, because the walls and short distances create constraints a full pitch cannot."],
  ["l3-16", 1, "The bench as a rebounder in an endless passing loop.", "The bench rebounds the ball back at speed, so passing and control repeat at match pace without a partner feeding the ball."],
  ["l3-16", 2, "Players may defend their wall with their hands inside the zone.", "Hands are allowed only inside a defender's own zone, where players defend and catch like a keeper, so each wall works as a goal that has to be guarded. The zone rule makes that defending a constraint the players read for themselves rather than an instruction shouted at them."],
];
let s5fails = 0;
const exported = fs.readFileSync(path.join(__dirname, '..', 'android/app/src/main/assets/curriculum.json'), 'utf8');
for (const [id, qi, oldS, newS] of S5) {
  if (!L[id]) continue; // pruned legacy lesson
  const why = ((L[id] && L[id].quiz) || [])[qi] && L[id].quiz[qi].why;
  if (why !== newS) { console.error('slice5 why not applied', id, 'q' + qi, JSON.stringify(why)); s5fails++; }
  if (exported.includes(JSON.stringify(oldS))) { console.error('slice5 OLD STILL EXPORTED', id, JSON.stringify(oldS)); s5fails++; }
  if (c2Thin(why)) { console.error('slice5 thin why', id, 'q' + qi); s5fails++; }
}
if (s5fails) { console.error(s5fails + ' slice5 quiz assertions failed'); fails += s5fails; }

// Slice 6: same treatment for the historical-lesson and overload-game explanations.
const S6 = [
  ["l4-186", 0, "Five passes in a row score a point for the six.", "Five passes in a row score a point for the six, so the defenders cannot simply protect their goal: they have to break the passing chain early. Having two ways to score gives each side a different job, which is the point of session 95."],
  ["l4-186", 1, "A goal at 1 v 1 scores a point and two more players join for a 2 v 2.", "A goal at 1 v 1 scores a point and two more players join for a 2 v 2, so each success immediately raises the number the attackers must beat."],
  ["l4-186", 2, "The team must play out to a wide player and finish from the cross.", "The team must play out to a wide player and finish from the cross, so possession only counts once it has been delivered from wide."],
  ["l4-186", 3, "The magic man returns when the phase breaks down or possession is lost.", "The magic man returns when the phase breaks down or possession is lost, so the overload is tied to the phase rather than to the score."],
  ["l4-186", 4, "Attackers have 10 seconds to shoot or lose the ball.", "Attackers have 10 seconds to shoot or lose the ball, so the overload is used quickly instead of turning into slow possession."],
  ["l4-182", 1, "The two slowest to reach a zone become the next defenders.", "In end to end (session 41), the two slowest players to reach an end zone after Go become the next defenders. The transition itself is therefore the fitness work, and the game needs no separate running bolted on. Picture a player jogging the crossing and discovering that the jog has just chosen their next role. Check whether everyone attacks the crossing at full speed, knowing the cost of arriving last."],
  ["l4-182", 2, "Catchers eliminate players by passing so their ball hits the other player's ball.", "In football pinball (session 42), catchers eliminate a player by passing their ball so that it hits the other player's ball. Accuracy of pass therefore decides who survives, not only movement and evasion. Picture a catcher rolling a precise ball into a dribbler's path while a wilder kick misses everything. Check whether catchers aim at the moving ball early, rather than chasing bodies and hoping contact happens by accident."],
  ["l4-182", 3, "The pass must stop inside the far square.", "In weighted passes (session 46), the pass must stop inside the far square, so the weight of the pass is what is tested. A ball that merely reaches a team-mate but runs through the square has failed the task. Picture the next player collecting the ball where they stand because it died exactly in the zone. Check whether players judge distance before striking, instead of hitting every pass at the same power."],
  ["l4-182", 4, "All players must stay in their own half.", "In pass point (session 47), each player stays in their own half, so play stays end to end. Confining players this way stops either side camping in the other's zone and forces passes to travel the length of the game. Picture a long diagonal finding a team-mate who has moved along their half to receive it. Check whether players spread within their half to create angles, rather than clustering near the halfway line."],
  ["l3-21", 0, "The second ball contact A takes lets the defender intervene.", "The trap is letting the coach's whistle start every duel, which teaches defenders to wait for permission instead of reading the attacker. In Seeger's form the attacker's second ball contact releases the defender, so the attacker's own choice of when to carry sets the trigger. The decisive check: does the defender move on that second touch, without glancing at you for a signal?"],
  ["l3-21", 1, "The colour chosen activates the defender at the same colour.", "The trap is treating the gate colour as decoration, so the nearest defender jumps in and the cue means nothing. Here the colour is the instruction: dribbling through the blue gate activates the player at the blue cone, and both sides read the same visible signal. The decisive check: does only the blue defender start, while the red player holds his position until his colour is chosen?"],
  ["l3-21", 2, "Defenders C and c cannot hear the agreement and react to the visible opponent.", "The trap is seeing the secret agreement as a trick to hide information from the coach, when its real target is the defenders' preparation. Because defenders cannot hear which sides were chosen, they cannot pre-set their body shape and must react to the opponent they actually see. The decisive check: are defenders scanning and adjusting after the reveal, instead of standing already turned toward the expected side?"],
  ["l3-21", 4, "The player not passed to starts as defender at once.", "The trap is assuming the player who receives the pass must become the defender, because he is closest to the ball. Seeger reverses it: the player A did not pass to starts defending at once, so the choice of pass itself decides the duel with no pause. The decisive check: does the non-receiver sprint in immediately, while the receiver stays out of the duel he was not chosen for?"],
  ["l4-119", 0, "The book says the withdrawn forward was hard for England's WM back three to mark; the shot count was 35 to 5.", "The trap is imagining Hungary simply removed their centre forward, leaving nobody to threaten goal. The withdrawn forward still played, but England's WM back three had nobody to mark in the expected place, and the marking problem showed in the chances. The decisive check: when your forward drops off, does his marker follow and leave space behind, or stay and let him receive free?"],
  ["l4-119", 2, "The book says Real used short triangle passing against man-to-man marking to find space.", "The trap is answering man-to-man marking with long balls over the top, which surrenders possession to solve a passing problem. Real Madrid in 1960, in the book's account, used short triangle passing through the marking, moving the ball where a marker cannot follow a man. The decisive check: can your three players form a triangle with a free third man, instead of passing straight back to the marked player?"],
  ["l4-119", 3, "The book says the Hungarian keeper acted as a spare defender, an early version of the sweeper-keeper idea.", "The trap is dressing the Hungarian keeper in modern language and claiming he played like today's sweeper-keepers in every detail. The book credits him as a spare defender behind the defence, an early version of the sweeper-keeper idea, not a modern finding. The decisive check: are you teaching children the simple idea, a keeper who steps out to cover space, without copying adult distribution demands?"],
  ["l4-119", 4, "These accounts are historical accounts from the book; the lesson offers triangles and a linking forward as simple ideas in small games.", "The trap is copying 1953 or 1960 formations exactly, as if the shirts and numbers carried the lesson. The book's examples are historical accounts; with children they work as ideas to borrow for small games, triangles and a linking forward, not tested method. The decisive check: in your small game, can every child explain the borrowed idea in one sentence and use it without a fixed formation?"],
  ["l4-120", 0, "The book says Rappan's 1930s bolt used a spare defender behind the back three as an answer to the WM.", "The trap is treating the spare defender as timeless wisdom rather than an answer to a specific problem of its era. In the book's account, Rappan's bolt placed a spare man behind the back three to answer the WM formation then in use. The decisive check: before adding a spare defender today, can you name the exact attacking shape he is meant to answer?"],
  ["l4-120", 1, "The book says the spare man was used as a libero who both defended and started the counter.", "The trap is picturing the libero as a purely defensive insurance policy who only sweeps up behind others. Herrera's libero, in the book's account, also started the counter after winning the ball, so one player covered two jobs. The decisive check: when your spare defender wins possession, does he look forward first to launch the counter, instead of clearing safely sideways?"],
  ["l4-120", 3, "The book lists copying, three points for a win and offside tactics; no rule change is claimed.", "The trap is inventing a dramatic ending for catenaccio, such as the libero being banned by rule. The book gives duller reasons: it was copied until it surprised nobody, three points for a win rewarded attacking, and offside tactics grew harder with a libero. The decisive check: can you separate the reasons the source actually lists from the tidy story you expected to hear?"],
  ["l4-120", 4, "These accounts are historical; the lesson borrows compactness and the quick forward pass, not the whole system.", "The trap is presenting 1964 Inter either as a current system every youth team should copy, or as a museum piece with nothing to borrow. The lesson takes two ideas, compactness and the quick forward pass, from a historical system. The decisive check: in your practice, do children experience compact defending and then attacking quickly, without being locked into a rigid historical formation?"],
];
let s6fails = 0;
for (const [id, qi, oldS, newS] of S6) {
  if (!L[id]) continue; // pruned legacy lesson
  const why = ((L[id] && L[id].quiz) || [])[qi] && L[id].quiz[qi].why;
  if (why !== newS) { console.error('slice6 why not applied', id, 'q' + qi, JSON.stringify(why)); s6fails++; }
  if (exported.includes(JSON.stringify(oldS))) { console.error('slice6 OLD STILL EXPORTED', id, JSON.stringify(oldS)); s6fails++; }
  if (c2Thin(why)) { console.error('slice6 thin why', id, 'q' + qi); s6fails++; }
}
if (s6fails) { console.error(s6fails + ' slice6 quiz assertions failed'); fails += s6fails; }

// Export determinism: scene element ids come from source order, not Math.random, so two exports of the same source are identical.
{
  const os = require('os');
  const { execFileSync } = require('child_process');
  const a = path.join(os.tmpdir(), 'treq-export-a.json');
  const b = path.join(os.tmpdir(), 'treq-export-b.json');
  execFileSync(process.execPath, [path.join(__dirname, '..', 'tools', 'export-curriculum.js'), a], { stdio: 'ignore' });
  execFileSync(process.execPath, [path.join(__dirname, '..', 'tools', 'export-curriculum.js'), b], { stdio: 'ignore' });
  if (!fs.readFileSync(a).equals(fs.readFileSync(b))) { console.error('curriculum export is not deterministic'); fails++; }
}

// Chapters and diagram edges must survive a curriculum re-export.
// A re-export once dropped the authored chapter grouping; these checks fail if data or export wiring regresses.
{
  // 20 Dec 2026: full 570-lesson / 12-track export; authored chapters ship on t2/t3/t4/t6/t7/t12.
  const WANT_CHAPTERS = { t2: 5, t3: 6, t4: 18, t6: 6, t7: 3, t12: 8 };
  for (const t of c.tracks) {
    const expected = WANT_CHAPTERS[t.id];
    if (!expected) { if (t.chapters) { console.error('unexpected chapters on a flat track', t.id); fails++; } continue; }
    const got = t.chapters || [];
    if (got.length !== expected) { console.error('chapter count', t.id, got.length, 'want', expected); fails++; continue; }
    const ids = t.lessons.map((l) => (typeof l === 'string' ? l : l.id)).sort();
    const seen = [];
    for (const ch of got) for (const id of ch.lessonIds) {
      if (!ids.includes(id)) { console.error('chapter names a lesson outside its track', t.id, ch.name, id); fails++; }
      seen.push(id);
    }
    if (seen.slice().sort().join() !== ids.join()) { console.error('chapters do not cover each lesson exactly once', t.id); fails++; }
  }
  for (const [id, l] of Object.entries(L)) for (const [i, s] of (l.scenes || []).entries()) {
    const d = s.diagram;
    if (!d) continue;
    const nodes = (d.nodes || []).map((n) => n.id);
    if (!nodes.length) { console.error('diagram with no nodes', id, 's' + i); fails++; }
    for (const e of d.edges || []) if (!nodes.includes(e.from) || !nodes.includes(e.to)) { console.error('dangling diagram edge', id, 's' + i, e.from + '->' + e.to); fails++; }
  }
}

if (fails) { console.error(fails + ' source-repair assertions failed'); process.exit(1); }
console.log('lesson source repairs ok: ' + (EDITS.length + SIX.length) + ' edits; length-cue scan: ' + lengthCues.length + ' cues in ' + Object.keys(authored.lessons || {}).length + ' lessons (budget ' + LENGTH_CUE_BASELINE + ', glaring ' + glaringCues.length + '); C2 slice clean: ' + C2_ASSESS.length + ' assessment plus ' + C2_THIN.length + ' feedback lessons; slice2 clean: ' + S2_IDS.length + ' lessons; slice3 clean: ' + S3_IDS.length + ' lessons; slice4 clean: ' + S4_IDS.length + ' lessons; slice5 rewrites: ' + S5.length + '; slice6 rewrites: ' + S6.length);
