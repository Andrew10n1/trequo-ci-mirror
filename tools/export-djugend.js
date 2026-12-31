#!/usr/bin/env node
// Wire-all W3 D-Jugend exporter (2026-12-24).
//
// Single source: content/djugend/*.json. The Gradle build already generates
// djugend_guide/drills_de/drill_library assets from content (C-20); the five
// remaining shipped copies were hand-synced. This tool syncs them and
// fail-closed validates the wiring contract before anything is written:
//   18 track lessons, 88 drills, 84 plannable, exactly the 4 known blocked
//   drills stay blocked (sourceReleased=false), the mental-area pool the
//   session engine draws mental-focus sessions from holds 32 released drills
//   (content65 8->16, content67 16->24, content69 24->32), the koerperlich-area pool holds
//   29 released drills (content68 21->29, was the thinnest area), the
//   sozial-area pool holds 36 drills, 35 released (content70 28->36; sozial was
//   thinnest after content69),
//   players.max authored for
//   every drill except the blocked video drill (never guessed), EN curated
//   parity for all 18 lessons + 88 drills, DE overlay parity for all 18
//   lessons (content66: dj-13..18 had no DE overlay side and dj-9/dj-12 had
//   already diverged from the track source), content/asset byte parity.
// Safety labels are carried verbatim from content; this tool invents no
// official rule and adds no medical/safeguarding content.
// Usage: node tools/export-djugend.js [--check] [--root <repo>]
const fs = require("node:fs");
const path = require("node:path");

const BLOCKED = ["wein-2v2-four-goals", "ycc-ten-pass", "ycc-counter-cones", "umschalten-video"];
// content file -> shipped asset (hand copies; guide/drills/library are Gradle-generated, C-20)
const SYNC = {
  "djugend-de.json": "djugend_de.json",
  "djugend-lessons.json": "djugend_lessons.json",
  "djugend-observation.json": "djugend_observation.json",
  "djugend-scenario.json": "djugend_scenario.json",
  "djugend-track.json": "djugend_track.json",
  "djugend-planner-ext.json": "djugend_planner_ext.json",
};

function validate({ track, drills, library, translations }) {
  const failures = [];
  const lessons = (track && track.lessons) || [];
  if (lessons.length !== 18) failures.push(`track lessons ${lessons.length} != 18`);
  const drillList = (drills && drills.drills) || [];
  const meta = (library && library.drills) || {};
  if (drillList.length !== 88) failures.push(`drills ${drillList.length} != 88`);
  if (Object.keys(meta).length !== 88) failures.push(`library meta ${Object.keys(meta).length} != 88`);
  const ids = new Set(drillList.map((d) => d.id));
  for (const id of ids) if (!meta[id]) failures.push(`drill ${id} has no library metadata`);
  for (const id of Object.keys(meta)) if (!ids.has(id)) failures.push(`library meta ${id} has no drill`);

  const blocked = drillList.filter((d) => !(meta[d.id] && meta[d.id].sourceReleased)).map((d) => d.id);
  if (JSON.stringify([...blocked].sort()) !== JSON.stringify([...BLOCKED].sort())) {
    failures.push(`blocked set ${blocked.sort().join(",")} != ${BLOCKED.join(",")}`);
  }
  // Plannable mirrors DJugendDrillLibrary.plannable(): released + aim + setup + minutes.
  const plannable = drillList.filter((d) => {
    const m = meta[d.id] || {};
    return m.sourceReleased && (m.aim || "").trim() && (d.setup || "").trim() && m.estMinutes > 0;
  });
  if (plannable.length !== 84) failures.push(`plannable ${plannable.length} != 84`);
  // A coach must be able to mark the pitch out: every plannable drill setup
  // carries a field measure (e.g. "25 × 15 m", "20 m", "8–12 m"). Blocked
  // drills are exempt; their setups stay unwritten until released.
  for (const d of plannable) {
    if (!/\d\s*(?:×|x|–|-)?\s*\d*\s*m\b/.test(d.setup || "")) {
      failures.push(`drill ${d.id} setup has no field measure`);
    }
  }

  for (const d of drillList) {
    const players = (meta[d.id] || {}).players || {};
    if (d.id === "umschalten-video") {
      if (players.max != null) failures.push("umschalten-video players.max must stay null (not guessed)");
    } else if (!(players.max > 0) || !(players.maxBasis || "").trim()) {
      failures.push(`drill ${d.id} lacks authored players.max/maxBasis`);
    }
    if (players.maxBasis && /offizielle Regel(?!.*keine)/.test(players.maxBasis)
        && !/keine offizielle Regel/.test(players.maxBasis)) {
      failures.push(`drill ${d.id} maxBasis labels a Trequo cap as an official rule`);
    }
  }

  const trLessons = (translations && translations.lessons) || {};
  let quizItems = 0;
  let deOverlayLessons = 0;
  const words = (s) => (s || "").trim().split(/\s+/).filter(Boolean).length;
  for (const l of lessons) {
    const en = trLessons[l.id] && trLessons[l.id].en;
    if (!en || !en.title || !en.claim || !en.parts
        || !en.parts.why || !en.parts.example || !en.parts.check || !en.parts.lookFor) {
      failures.push(`lesson ${l.id} lacks full EN curated parity`);
    }
    // DE overlay parity (content66): the overlay claims de:"source" for every
    // lesson, so its DE side must exist and match the track source exactly
    // (title/objective/why/example/check/lookFor). dj-13..18 shipped without
    // a DE side and dj-9/dj-12 had drifted a word each; fail closed so the
    // two copies can never silently diverge again. Quiz stays track-only DE
    // with the EN structured mirror checked below.
    const de = trLessons[l.id] && trLessons[l.id].de;
    if (!de || de.title !== l.title || de.claim !== l.objective || !de.parts
        || de.parts.why !== l.why || de.parts.example !== l.example
        || de.parts.check !== l.check || de.parts.lookFor !== l.lookFor) {
      failures.push(`lesson ${l.id} DE overlay missing/diverged from track source (sync owed)`);
    } else {
      deOverlayLessons++;
    }
    // Graded quiz (content64): exactly 2 items per lesson, DE primary in the
    // track file, EN structured mirror in the overlay parts.quiz. Fail-closed:
    // a missing EN sync is a failure, never a silently German-only quiz.
    const quiz = Array.isArray(l.quiz) ? l.quiz : [];
    const enQuiz = en && en.parts && Array.isArray(en.parts.quiz) ? en.parts.quiz : [];
    if (quiz.length !== 2) failures.push(`lesson ${l.id} quiz ${quiz.length} != 2`);
    if (enQuiz.length !== quiz.length) {
      failures.push(`lesson ${l.id} EN quiz ${enQuiz.length} != DE quiz ${quiz.length} (overlay sync owed)`);
    }
    quiz.forEach((item, i) => {
      quizItems++;
      const opts = Array.isArray(item.opts) ? item.opts : [];
      if (!item.q || opts.length !== 4 || opts.some((o) => !(o || "").trim())
          || !(item.correct >= 0 && item.correct < 4) || words(item.why) < 40) {
        failures.push(`lesson ${l.id} quiz[${i}] DE structure/why-floor`);
      }
      const enItem = enQuiz[i];
      if (enItem) {
        const enOpts = Array.isArray(enItem.opts) ? enItem.opts : [];
        if (!enItem.q || enOpts.length !== 4 || enOpts.some((o) => !(o || "").trim())
            || enItem.correct !== item.correct || words(enItem.why) < 40) {
          failures.push(`lesson ${l.id} quiz[${i}] EN parity/why-floor`);
        }
      }
    });
  }
  if (lessons.length === 18 && quizItems !== 36) {
    failures.push(`quiz items ${quizItems} != 36`);
  }
  const trDrills = (translations && translations.drills && translations.drills.items) || {};
  for (const d of drillList) {
    const en = trDrills[d.id] && trDrills[d.id].en;
    if (!en || !en.name || !en.explanation) failures.push(`drill ${d.id} lacks EN curated parity`);
    // Guided depth parity: switching a drill to EN must not blank the setup
    // or coaching points the DE card shows (12 plannable drills shipped
    // name+explanation only until 2026-12-29). Point count mirrors DE.
    const dePoints = Array.isArray(d.coachingPoints) ? d.coachingPoints.length : 0;
    const enPoints = en && Array.isArray(en.coachingPoints) ? en.coachingPoints : [];
    if (!en || !(en.setup || "").trim() || enPoints.length !== dePoints
        || enPoints.some((point) => !(point || "").trim())) {
      failures.push(`drill ${d.id} lacks EN setup/coachingPoints parity (${enPoints.length}/${dePoints})`);
    }
    // A plannable EN setup must let a coach mark the pitch out, same field
    // measure rule as DE; blocked drills stay exempt.
    if (meta[d.id] && meta[d.id].sourceReleased && en
        && !/\d\s*(?:×|x|–|-)?\s*\d*\s*m\b/.test(en.setup || "")) {
      failures.push(`drill ${d.id} EN setup has no field measure`);
    }
  }
  // Mental pool (content65+67+69): DJugendSessionEngine fills a mental-focus
  // session from areas containing "mental"; at 8/88 that was the thinnest
  // area by far (kognitiv 54, technisch-koordinativ 50, sozial 28,
  // koerperlich 21). Content68 took koerperlich 21->29, leaving mental
  // (24/88) thinnest again, so content69 completes eight more released
  // drills whose core demand is mental (offering again after an intercepted
  // pass, patience and trust before the finish, accepting decisions,
  // switching target calmly, a calm keeper throw, composure in build-up,
  // far-post patience, resilience when caught) with the area plus a guided
  // mental coaching point DE+EN, taking the pool to 32/88, past sozial (28)
  // and koerperlich (29). Pin the pool so it cannot silently shrink back,
  // and keep every mental drill plannable.
  const mentalDrills = drillList.filter((d) => ((meta[d.id] || {}).areas || []).includes("mental"));
  if (mentalDrills.length !== 32) {
    failures.push(`mental-area drills ${mentalDrills.length} != 32`);
  }
  for (const d of mentalDrills) {
    if (!(meta[d.id] && meta[d.id].sourceReleased)) {
      failures.push(`mental drill ${d.id} is not sourceReleased (planner cannot use it)`);
    }
  }
  // Koerperlich pool (content68): after content67 mental (24/88) passed
  // koerperlich (21/88), making it the thinnest area the session engine
  // draws a koerperlich-focus session from. Eight released drills whose
  // core demand is already physical (counter-press burst, three-second
  // transition sprint, sprint after winning the ball, run before the
  // throw-out, overlapping sprint, counter-attack pace, backwards covering
  // run, acceleration out of a feint) now carry the area plus a guided
  // physical coaching point DE+EN, taking the pool to 29/88 (28 released;
  // ycc-counter-cones stays blocked and is never relabelled). Pin both
  // numbers so the pool cannot silently shrink back.
  const koerperlichDrills = drillList.filter((d) => ((meta[d.id] || {}).areas || []).includes("koerperlich"));
  if (koerperlichDrills.length !== 29) {
    failures.push(`koerperlich-area drills ${koerperlichDrills.length} != 29`);
  }
  const koerperlichReleased = koerperlichDrills.filter((d) => meta[d.id] && meta[d.id].sourceReleased);
  if (koerperlichReleased.length !== 28) {
    failures.push(`released koerperlich-area drills ${koerperlichReleased.length} != 28`);
  }
  // Sozial pool (content70): after content69 mental (32/88) passed sozial
  // (28/88), sozial was the thinnest area the session engine draws a
  // sozial-focus session from (koerperlich 29). Eight released drills whose
  // core demand is already social (including every child in the combination,
  // trusting the return pass, rewarding the free player's run, becoming the
  // third man for a team-mate under pressure, reacting as a team on turnover,
  // switching to the free side for a team-mate, offering again in the
  // triangle, buying recovery time by showing an attacker wide) now carry
  // the area plus a guided social coaching point DE+EN, taking the pool to
  // 36/88 (35 released; wein-2v2-four-goals stays blocked and is never
  // relabelled), past koerperlich (29), which becomes thinnest. Pin both
  // numbers so the pool cannot silently shrink back.
  const sozialDrills = drillList.filter((d) => ((meta[d.id] || {}).areas || []).includes("sozial"));
  if (sozialDrills.length !== 36) {
    failures.push(`sozial-area drills ${sozialDrills.length} != 36`);
  }
  const sozialReleased = sozialDrills.filter((d) => meta[d.id] && meta[d.id].sourceReleased);
  if (sozialReleased.length !== 35) {
    failures.push(`released sozial-area drills ${sozialReleased.length} != 35`);
  }
  if (!/geprüft für persönliche Nutzung|checked for personal use/.test(JSON.stringify(translations && translations.status || ""))) {
    failures.push("translations status must keep the checked-for-personal-use label");
  }
  return { failures, counts: { lessons: lessons.length, drills: drillList.length,
    plannable: plannable.length, blocked: blocked.length, quizItems,
    mentalDrills: mentalDrills.length, koerperlichDrills: koerperlichDrills.length,
    sozialDrills: sozialDrills.length, deOverlayLessons } };
}

function loadRepo(root) {
  const read = (p) => JSON.parse(fs.readFileSync(path.join(root, p), "utf8"));
  return {
    track: read("content/djugend/djugend-track.json"),
    drills: read("content/djugend/djugend-drills-de.json"),
    library: read("content/djugend/djugend-drill-library.json"),
    translations: read("android/app/src/main/assets/translations/djugend.json"),
  };
}

function main(argv) {
  const check = argv.includes("--check");
  const rootArg = argv.indexOf("--root");
  const root = rootArg >= 0 ? argv[rootArg + 1] : path.join(__dirname, "..");
  const { failures, counts } = validate(loadRepo(root));
  for (const [content, asset] of Object.entries(SYNC)) {
    const src = path.join(root, "content/djugend", content);
    const dst = path.join(root, "android/app/src/main/assets", asset);
    const bytes = fs.readFileSync(src);
    if (check) {
      if (!fs.existsSync(dst) || !bytes.equals(fs.readFileSync(dst))) {
        failures.push(`parity: content/djugend/${content} != asset ${asset} (run without --check)`);
      }
    } else if (!failures.length) {
      fs.writeFileSync(dst, bytes);
    }
  }
  console.log(`djugend export: ${counts.lessons} lessons, ${counts.drills} drills, `
    + `${counts.plannable} plannable, ${counts.blocked} blocked${check ? " (check)" : ""}`);
  if (failures.length) {
    for (const f of failures) console.error("FAIL " + f);
    process.exit(1);
  }
  console.log("djugend export: pass");
}

if (require.main === module) main(process.argv.slice(2));
module.exports = { validate, loadRepo, BLOCKED, SYNC };
