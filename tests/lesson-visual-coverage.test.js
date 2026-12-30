"use strict";
// Honest lesson-visual coverage (visual-retier lane, 2026-12-21).
//
// The ledger tier/mechanic (content/lesson-visuals/batch*.json) is a spec,
// not proof of a video-standard visual: T1 lessons without tracked players
// and anchored lessons without authored figures must never be counted as
// full tactical/anchored visuals. This test recomputes coverage ID-by-ID
// from the shipped asset + batch spec + sidecar, independently of the
// exporter code, and pins the exact class counts. If a count moves, the
// change must be a real data change (players/figures/timeline authored),
// reviewed here -- never a relabel that hides a gap.
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const asset = JSON.parse(fs.readFileSync(
  path.join(root, "android/app/src/main/assets/curriculum.json"), "utf8"));
const sidecar = JSON.parse(fs.readFileSync(
  path.join(root, "content/lesson-visual-data.json"), "utf8"));
const spec = new Map();
for (const file of [
  "batch1-lessons.json", "batch2-lessons.json", "batch3-lessons.json",
  "batch4-201-370-lessons.json", "batch4-371-570-lessons.json",
]) {
  const batch = JSON.parse(fs.readFileSync(
    path.join(root, "content/lesson-visuals", file), "utf8"));
  for (const entry of batch.lessons) {
    assert.ok(!spec.has(entry.id), `duplicate batch id ${entry.id}`);
    spec.set(entry.id, entry);
  }
}

const validPath = (entity) => Array.isArray(entity.path)
  && entity.path.length >= 1
  && entity.path.every((point) => Array.isArray(point) && point.length >= 2);
const hasPlayers = (anim) => !!anim && (anim.entities || [])
  .some((entity) => entity && entity.type === "player" && validPath(entity));

function expectedCoverage(id, lesson) {
  const entry = spec.get(id);
  const mechanic = entry.mechanic;
  const trackedPlayers = mechanic === "DECISION_FREEZE_FRAME"
    ? hasPlayers(lesson.situationScene && lesson.situationScene.anim)
    : (lesson.scenes || []).some((scene) => hasPlayers(scene && scene.anim));
  const figures = !!lesson.visualFigures;
  const subjectScene = !!lesson.visualSubjectScene;
  const timelineMode = lesson.visualTimeline ? lesson.visualTimeline.mode : null;
  // M1/M1b: an authored subject scene owns a retiered lesson
  // (retiered-subject-authored) or a tracked-players lesson without
  // figures (tracked-subject-authored); on a lesson that already binds
  // a full visual it is an ownership violation (asserted in the sync
  // test below), never a class upgrade.
  let cls;
  if (mechanic === "TACTICAL_PITCH")
    cls = trackedPlayers ? "tactical-tracked"
      : subjectScene ? "retiered-subject-authored" : "retiered-step-no-players";
  else if (mechanic === "ANCHORED_FIGURES_DATA")
    cls = figures ? "anchored-figures"
      : trackedPlayers
        ? (subjectScene ? "tracked-subject-authored"
            : "tracked-players-no-figures")
        : subjectScene ? "retiered-subject-authored"
            : "retiered-step-no-players";
  else if (mechanic === "DECISION_FREEZE_FRAME")
    cls = trackedPlayers ? "freeze-tracked"
      : subjectScene ? "retiered-subject-authored" : "retiered-step-no-players";
  else if (mechanic === "EDITABLE_TIMELINE")
    cls = {
      authored: "timeline-authored", "learner-set": "timeline-learner-set",
      mixed: "timeline-mixed",
      flagged: subjectScene ? "retiered-subject-authored"
        : "retiered-step-timeline-flagged",
    }[timelineMode];
  else if (["STEP_DIAGRAM", "DECISION_TREE", "COMPARISON_MASK"].includes(mechanic))
    cls = subjectScene ? "subject-scene-authored" : "subject-items";
  else if (mechanic === "COMPACT_SCENE")
    cls = subjectScene ? "compact-scene-authored" : "compact-scene";
  else if (mechanic === "SOURCE_MEDIA") cls = "source-media-placeholder";
  assert.ok(cls, `${id}: no coverage class for ${mechanic}/${timelineMode}`);
  return {
    class: cls, tier: entry.tier, mechanic, trackedPlayers, figures, subjectScene,
    authoredScene: !!lesson.visualAuthoredScene,
    timelineMode: mechanic === "EDITABLE_TIMELINE" ? timelineMode : null,
  };
}

test("visualCoverage is present and truthful for all 570 lessons", () => {
  const ids = Object.keys(asset.lessons);
  assert.strictEqual(ids.length, 570);
  assert.strictEqual(spec.size, 570);
  const counts = {};
  for (const id of ids) {
    const lesson = asset.lessons[id];
    assert.ok(spec.has(id), `${id}: no batch spec`);
    assert.deepStrictEqual(lesson.visualCoverage,
      expectedCoverage(id, lesson), `${id}: visualCoverage mismatch`);
    counts[lesson.visualCoverage.class] =
      (counts[lesson.visualCoverage.class] || 0) + 1;
    // A retiered lesson must never carry the data it was retiered for
    // lacking; an anchored-figures lesson must carry authored figures.
    if (lesson.visualCoverage.class === "anchored-figures")
      assert.ok(lesson.visualFigures, `${id}: anchored without figures`);
    if (lesson.visualCoverage.class.startsWith("retiered-"))
      assert.ok(!lesson.visualFigures, `${id}: retiered but has figures`);
    if (lesson.visualCoverage.class === "retiered-subject-authored"
        || lesson.visualCoverage.class === "tracked-subject-authored") {
      assert.ok(lesson.visualSubjectScene,
        `${id}: subject-authored class without subject scene`);
      assert.ok(!lesson.visualFigures,
        `${id}: subject-authored but has figures`);
      assert.strictEqual(lesson.visualCoverage.subjectScene, true,
        `${id}: subjectScene flag`);
    }
    if (lesson.visualCoverage.class === "tracked-subject-authored")
      assert.strictEqual(lesson.visualCoverage.trackedPlayers, true,
        `${id}: tracked-subject without tracked players`);
  }
  // Exact counts at the nonstop0259b-visuals head (44 authored
  // subject scenes: 7 subject + 0 compact + 35 retiered-subject + 2
  // tracked-subject, from lesson text only; no subject-items/
  // compact-scene templated lessons remain, no timeline-flagged
  // lesson remains unauthored -- all 10 carry subject scenes with
  // timelineMode still "flagged" -- 7 of the 10 reserve figures
  // candidates are anchored-figures from stated values only
  // (a-16/a-18/p-81/a-52/l4-26/a-30/f-23), and the last 3
  // (f-20/a-07/f-30) are tracked-subject-authored: their stated
  // counts/durations would reconstruct a quiz correct option, so no
  // figure was faked and the subject scenes label no counts or
  // durations). No retiered-step or tracked-no-figures lesson
  // remains. Full
  // tactical/anchored video-standard visuals are tactical-tracked +
  // anchored-figures only (421 + 60 = 481/570; nonstop0259b-visuals
  // converted 28 lessons (95 scenes: 6 retiered-subject decision/
  // staff/data/losing-run/culture/fans, 3 tracked-subject problem/
  // age/session-design, 3 compact Wein/educating/motivation and 16
  // subject ball-feel/heading/talent/data/learning pool;
  // timeline-flagged, freeze and honesty-blocked lessons skipped,
  // not forced); nonstop0159-visuals converted the previous 28
  // retiered-subject lessons (87 scenes); nonstop0059-visuals
  // converted the 28 before that
  // (85 scenes, model/feedback/microcycle/analysis pool);
  // apply-visuals28
  // converted 28 lessons in 4 disjoint fragment sub-lanes x7 --
  // 4 tracked-subject, 8 compact, 16 subject -- 86 scenes, honesty-
  // blocked safeguarding/history/kit/admin/data-reading lessons
  // skipped, not forced; the 6 pitch-true
  // retiered tactical lessons f-08/f-09/f-10/a-43/a-44/p-26 gained
  // tracked-player anims on every scene in nonstop0259-visuals, and
  // f-07/f-11/a-42/p-42/p-90/p-91 were re-mechanicked from
  // ANCHORED_FIGURES_DATA to TACTICAL_PITCH with tracked-player anims
  // on every scene in nonstop0559-visuals, and f-16/a-40/a-41/p-66/
  // l4-98/l4-144 likewise in nonstop0659-visuals, and l7-2/l6-5/
  // l4-57/l4-95/l4-146/l4-147 likewise in nonstop0759-visuals, and
  // l4-4/l2-13/l3-26/l4-13 (from ANCHORED_FIGURES_DATA) plus l3-2/
  // l1-3 (from STEP_DIAGRAM/DECISION_TREE) likewise in
  // nonstop0859-visuals, and l2-3/l7-14/l7-19/l7-20/l7-22 (from
  // COMPARISON_MASK) plus l2-20 (from STEP_DIAGRAM) likewise in
  // nonstop0959-visuals, and l7-15/l4-186/b-09 (from STEP_DIAGRAM),
  // l7-17 (from COMPARISON_MASK) and l7-18/l7-23 (from
  // COMPACT_SCENE) likewise in nonstop1059-visuals, and l6-28/l6-29/
  // l6-30/l6-31/l6-32/l6-36 (from COMPACT_SCENE) likewise in
  // nonstop1159-visuals, and l6-33/l6-37/l6-40/l6-46/l6-47/l6-48
  // (from COMPACT_SCENE) likewise in nonstop1259-visuals, and
  // l2-29/l3-35/l6-25/l6-26/l6-27/l6-34 (from COMPACT_SCENE)
  // likewise in nonstop1359-visuals, and l3-22/l3-29/l6-38/
  // l4-35/l4-53/l4-55 (from COMPACT_SCENE) likewise in
  // nonstop1459-visuals, and l3-25/l3-8/l4-179/l4-12 (from
  // STEP_DIAGRAM), l6-24 (from COMPARISON_MASK), l6-42/l6-11/l4-78
  // (STEP_DIAGRAM, subject COMPARISON_MASK) and l3-33/l3-30/l4-43/
  // l4-42/l6-35/l4-50 (from COMPACT_SCENE) likewise in
  // parallel-visuals (14 lessons, 48 scenes), and l4-129/l4-130/
  // l4-133/l4-134/l6-41/l4-58 (from STEP_DIAGRAM) plus l4-56 (from
  // COMPACT_SCENE) likewise in nonstop1759-visuals (7 lessons, 25
  // scenes), and b-10/l2-4/l2-5/l3-38/l4-25/l6-18 (from
  // STEP_DIAGRAM) plus l3-28 (from COMPACT_SCENE) likewise in
  // nonstop1859-visuals (7 lessons, 24 scenes), and l4-115/
  // l4-116/l4-149/p-63 (from STEP_DIAGRAM) plus l4-171/l4-173/
  // l4-174 (from COMPACT_SCENE) likewise in nonstop1959-visuals
  // (7 lessons, 24 scenes, each one diagram-only scene authored
  // as tracked players + ball), and l4-79/l4-170/l4-175 (from
  // COMPACT_SCENE) plus l4-187/l3-24/l4-84/l4-158 (from
  // STEP_DIAGRAM) likewise in nonstop2059-visuals (7 lessons, 23
  // scenes; diagram scenes authored, missing balls/second team
  // added as fixed-id literals), and a-05/a-07/f-18/f-20/f-21/
  // f-25/f-27 (from ANCHORED_FIGURES_DATA tracked-subject) likewise
  // in nonstop2159-visuals (7 lessons, 21 scenes; diagram scenes
  // authored in the scene-pitch sidecar, static players given
  // individualised ends, f-24 skipped: its session-progression
  // scene is neutral/third-team by design), and a-26/a-27/a-28/
  // a-47/f-28/f-30/f-35 (from ANCHORED_FIGURES_DATA tracked-
  // subject) likewise in nonstop2259-visuals (7 lessons, 21
  // scenes; diagram scenes authored in the scene-pitch sidecar,
  // static players given individualised ends, f-33 skipped: its
  // travel/message scenes are off-pitch by design), their subject
  // scenes removed
  // under the
  // ownership rule; TACTICAL_PITCH belongs to T1 only -- the
  // fix-unit6 lesson); authored subject scenes
  // in every class are individualised items, counted separately, not
  // full visuals.
  assert.deepStrictEqual(counts, {
    "anchored-figures": 60,
    "freeze-tracked": 33,
    "tactical-tracked": 465,
    "timeline-authored": 8,
    "timeline-learner-set": 3,
    "timeline-mixed": 1,
  });
});

test("player-less and figure-less sets stay honestly labelled", () => {
  const byClass = (cls) => Object.values(asset.lessons)
    .filter((lesson) => lesson.visualCoverage.class === cls)
    .map((lesson) => lesson.id).sort();
  // 0 T1 lessons author no tracked players. The visuals-anchored
  // batches (2026-12-28) re-authored all 29 playerless anchored
  // lessons as replace pitch scenes with tracked players (19 in
  // batch one, the last 10 p-67/p-68/p-71/p-73/p-81/p-93/p-99/
  // p-101/p-115/p-116 in batch two), so visualCoverage
  // .trackedPlayers is true for every T1 lesson (exporter-derived);
  // class stays anchored-figures because figures are authored.
  const playerlessT1 = Object.values(asset.lessons).filter((lesson) =>
    lesson.visualCoverage.tier === "T1"
    && !lesson.visualCoverage.trackedPlayers);
  assert.strictEqual(playerlessT1.length, 0);
  assert.strictEqual(playerlessT1.filter((lesson) =>
    lesson.visualCoverage.class === "retiered-step-no-players").length, 0);
  assert.strictEqual(playerlessT1.filter((lesson) =>
    lesson.visualCoverage.class === "retiered-subject-authored").length, 0);
  assert.strictEqual(playerlessT1.filter((lesson) =>
    lesson.visualCoverage.class === "anchored-figures").length, 0);
  // 22 anchored lessons still have no authored figures: 2 keep the
  // pitch surface on real tracked players (0 templated -- 2 authored
  // subject items), 20 are retiered to step (0 templated, 20 authored
  // subject items).
  const figurelessAnchored = Object.values(asset.lessons).filter((lesson) =>
    lesson.visualCoverage.mechanic === "ANCHORED_FIGURES_DATA"
    && !lesson.visualCoverage.figures);
  assert.strictEqual(figurelessAnchored.length, 0);
  assert.strictEqual(byClass("tracked-players-no-figures").length, 0);
  assert.strictEqual(byClass("tracked-subject-authored").length, 0);
  // Remaining-12 lane (2026-12-27): the 10 flagged timelines and the
  // 2 freeze-mechanic subject lessons are converted to pitch scenes
  // (see the remaining-12 guard below); no flagged timeline and no
  // retiered-subject lesson remains.
  assert.deepStrictEqual(byClass("retiered-step-timeline-flagged"), []);
  assert.deepStrictEqual(byClass("retiered-subject-authored"), []);
  assert.deepStrictEqual(
    Object.values(asset.lessons)
      .filter((lesson) => lesson.visualCoverage.timelineMode === "flagged")
      .map((lesson) => lesson.id).sort(),
    []);
  for (const lesson of Object.values(asset.lessons)) {
    if (lesson.visualCoverage.timelineMode === "flagged")
      assert.strictEqual(lesson.visualCoverage.class,
        "retiered-subject-authored", `${lesson.id}: flagged timeline class`);
  }
});

test("sidecar figures/timelines are synced into the asset, mechanic-owned", () => {
  // Entry-level other-locale drafts (visual-dimbasis-draft lane,
  // 2026-12-21): dimension/basis/flagReason each carry exactly one
  // drafted other-locale rendering (…En/…De + CHECKED_PERSONAL_USE
  // status), stripped from the asset assertions below, none
  // native-reviewed. Counts pinned at the end of this test.
  const entryDraftCounts = {};
  const shippedEntry = (entry) => {
    const { dimensionDe, dimensionDeStatus, dimensionEn, dimensionEnStatus,
      basisDe, basisDeStatus, basisEn, basisEnStatus,
      flagReasonDe, flagReasonDeStatus, flagReasonEn, flagReasonEnStatus,
      ...shipped } = entry;
    return shipped;
  };
  const checkEntryDrafts = (section, id, entry, fields) => {
    for (const field of fields) {
      const en = field + "En", de = field + "De";
      if (entry[field] === undefined) {
        for (const k of [en, en + "Status", de, de + "Status"])
          assert.strictEqual(entry[k], undefined,
            `${id}: ${k} draft for absent ${field}`);
        continue;
      }
      assert.ok((entry[en] !== undefined) !== (entry[de] !== undefined),
        `${id}: ${field} draft-labelled exactly once`);
      for (const key of [en, de]) {
        assert.strictEqual(entry[key] === undefined,
          entry[key + "Status"] === undefined,
          `${id}: ${key} and ${key}Status travel together`);
        if (entry[key] !== undefined) {
          assert.ok(typeof entry[key] === "string" && entry[key].trim(),
            `${id}: ${key} non-empty`);
          assert.notStrictEqual(entry[key], entry[field],
            `${id}: ${key} identical to primary`);
          assert.strictEqual(entry[key + "Status"],
            "CHECKED_PERSONAL_USE", `${id}: ${key} checked-personal-use flag`);
          const bucket = `${section}.${key}`;
          entryDraftCounts[bucket] = (entryDraftCounts[bucket] || 0) + 1;
        }
      }
    }
  };
  const figureLabelDeLessons = new Set();
  let figureLabelDeItems = 0;
  const figureLabelEnLessons = new Set();
  let figureLabelEnItems = 0;
  for (const [id, entry] of Object.entries(sidecar.figures)) {
    assert.strictEqual(spec.get(id).mechanic, "ANCHORED_FIGURES_DATA",
      `${id}: figures on non-anchored lesson`);
    // Asset carries the shipped shape only: other-locale draft figure
    // labels (labelDe/labelDeStatus, labelEn/labelEnStatus,
    // visual-figures-draft lane) stay in the sidecar until native
    // review, so the asset must equal the sidecar entry with those
    // keys stripped from every item.
    assert.deepStrictEqual(asset.lessons[id].visualFigures, {
      ...shippedEntry(entry),
      items: entry.items.map((item) => {
        const { labelDe, labelDeStatus, labelEn, labelEnStatus,
          ...shipped } = item;
        return shipped;
      }),
    }, `${id}: asset figures differ from sidecar`);
    assert.ok(entry.basis && entry.dimension, `${id}: basis/dimension cited`);
    checkEntryDrafts("figures", id, entry, ["dimension", "basis"]);
    for (const item of entry.items) {
      assert.ok(item.label && item.value >= 0 && item.value <= 1,
        `${id}: figure item label/value`);
      assert.ok(Object.keys(item).every((k) => k === "label"
          || k === "value" || k === "labelDe" || k === "labelDeStatus"
          || k === "labelEn" || k === "labelEnStatus"),
        `${id}: figure item keys`);
      assert.ok(!(item.labelDe !== undefined
          && item.labelEn !== undefined),
        `${id}: figure item carries both draft directions`);
      for (const [key, lessons, count] of [
          ["labelDe", figureLabelDeLessons, () => figureLabelDeItems += 1],
          ["labelEn", figureLabelEnLessons, () => figureLabelEnItems += 1]]) {
        assert.strictEqual(item[key] === undefined,
          item[key + "Status"] === undefined,
          `${id}: ${key} and ${key}Status travel together`);
        if (item[key] !== undefined) {
          assert.ok(typeof item[key] === "string" && item[key].trim(),
            `${id}: ${key} non-empty`);
          assert.strictEqual(item[key + "Status"],
            "CHECKED_PERSONAL_USE", `${id}: ${key} checked-personal-use flag`);
          lessons.add(id);
          count();
        }
      }
    }
  }
  assert.strictEqual(Object.keys(sidecar.figures).length, 60);
  // Other-locale draft figure labels (visual-figures-draft lane,
  // 2026-12-21): every figure item carries a drafted other-locale
  // label -- 54 German-primary lessons / 126 items labelEn, 6
  // English-primary lessons / 15 items labelDe -- each flagged
  // CHECKED_PERSONAL_USE, none shipped in the asset (stripped
  // above) and none native-reviewed.
  assert.strictEqual(figureLabelEnLessons.size, 54,
    "figure lessons with draft labelEn");
  assert.strictEqual(figureLabelEnItems, 126, "draft figure labelEn items");
  assert.strictEqual(figureLabelDeLessons.size, 6,
    "figure lessons with draft labelDe");
  assert.strictEqual(figureLabelDeItems, 15, "draft figure labelDe items");
  const timelineLabelDeLessons = new Set();
  let timelineLabelDeItems = 0;
  const timelineLabelEnLessons = new Set();
  let timelineLabelEnItems = 0;
  let timelineItems = 0;
  for (const [id, entry] of Object.entries(sidecar.timelines)) {
    assert.strictEqual(spec.get(id).mechanic, "EDITABLE_TIMELINE",
      `${id}: timeline on non-timeline lesson`);
    // Asset carries the shipped shape only: other-locale draft
    // timeline labels (labelDe/labelDeStatus, labelEn/labelEnStatus,
    // visual-timelines-draft lane) stay in the sidecar until native
    // review, so the asset must equal the sidecar entry with those
    // keys stripped from every item.
    assert.deepStrictEqual(asset.lessons[id].visualTimeline, {
      ...shippedEntry(entry),
      items: entry.items.map((item) => {
        const { labelDe, labelDeStatus, labelEn, labelEnStatus,
          ...shipped } = item;
        return shipped;
      }),
    }, `${id}: asset timeline differs from sidecar`);
    checkEntryDrafts("timelines", id, entry,
      ["dimension", "basis", "flagReason"]);
    for (const item of entry.items) {
      timelineItems += 1;
      assert.ok(item.label
          && (item.value === null
            || (item.value >= 0 && item.value <= 1)),
        `${id}: timeline item label/value`);
      assert.ok(Object.keys(item).every((k) => k === "label"
          || k === "value" || k === "labelDe" || k === "labelDeStatus"
          || k === "labelEn" || k === "labelEnStatus"),
        `${id}: timeline item keys`);
      assert.ok(!(item.labelDe !== undefined
          && item.labelEn !== undefined),
        `${id}: timeline item carries both draft directions`);
      // Every timeline item carries exactly one drafted other-locale
      // label (visual-timelines-draft lane); flagged entries have no
      // items and so nothing to draft.
      assert.ok((item.labelDe !== undefined)
          !== (item.labelEn !== undefined),
        `${id}: timeline item draft-labelled exactly once`);
      for (const [key, lessons, count] of [
          ["labelDe", timelineLabelDeLessons,
            () => timelineLabelDeItems += 1],
          ["labelEn", timelineLabelEnLessons,
            () => timelineLabelEnItems += 1]]) {
        assert.strictEqual(item[key] === undefined,
          item[key + "Status"] === undefined,
          `${id}: ${key} and ${key}Status travel together`);
        if (item[key] !== undefined) {
          assert.ok(typeof item[key] === "string" && item[key].trim(),
            `${id}: ${key} non-empty`);
          assert.strictEqual(item[key + "Status"],
            "CHECKED_PERSONAL_USE", `${id}: ${key} checked-personal-use flag`);
          lessons.add(id);
          count();
        }
      }
    }
  }
  assert.strictEqual(Object.keys(sidecar.timelines).length, 12);
  // Other-locale draft timeline labels (visual-timelines-draft lane,
  // 2026-12-21; flagged 10 removed by remaining-12 lane 2026-12-27):
  // all 12 lessons with items / 47 items carry a drafted
  // other-locale label -- 3 German-primary lessons / 14 items
  // labelEn, 9 English-primary lessons / 33 items labelDe -- each
  // flagged CHECKED_PERSONAL_USE, none shipped in the asset
  // (stripped above) and none native-reviewed.
  assert.strictEqual(timelineItems, 47, "timeline items");
  assert.strictEqual(timelineLabelEnLessons.size, 3,
    "timeline lessons with draft labelEn");
  assert.strictEqual(timelineLabelEnItems, 14,
    "draft timeline labelEn items");
  assert.strictEqual(timelineLabelDeLessons.size, 9,
    "timeline lessons with draft labelDe");
  assert.strictEqual(timelineLabelDeItems, 33,
    "draft timeline labelDe items");
  // Authored subject scenes sync into the asset, mechanic-owned, with
  // per-mechanic shape: comparison exactly two sides, tree parent links,
  // parents only on trees, basis/dimension cited.
  const labelDeLessons = new Set();
  let labelDeItems = 0;
  const labelEnLessons = new Set();
  let labelEnItems = 0;
  for (const [id, entry] of Object.entries(sidecar.subjectScenes)) {
    const mechanic = spec.get(id).mechanic;
    // Ownership (M1/M1b): subject/compact mechanics, or a retiered /
    // tracked-no-figures lesson. A subject scene on a lesson binding a
    // full tactical/anchored/freeze/timeline visual fails here.
    const coverage = asset.lessons[id].visualCoverage;
    const eligible = ["STEP_DIAGRAM", "DECISION_TREE", "COMPARISON_MASK",
        "COMPACT_SCENE"].includes(mechanic)
      || coverage.class === "retiered-subject-authored"
      || coverage.class === "tracked-subject-authored";
    assert.ok(eligible,
      `${id}: subject scene on ${mechanic} lesson (${coverage.class})`);
    assert.ok(!asset.lessons[id].visualFigures,
      `${id}: subject scene alongside figures`);
    // Asset carries the shipped shape only: other-locale draft labels
    // (labelDe/labelDeStatus, visual-otherlocale lane; labelEn/
    // labelEnStatus, visual-otherlocale-en lane) stay in the sidecar
    // until native review, so the asset must equal the sidecar entry
    // with those keys stripped from every item.
    assert.deepStrictEqual(asset.lessons[id].visualSubjectScene, {
      ...shippedEntry(entry),
      items: entry.items.map((item) => {
        const { labelDe, labelDeStatus, labelEn, labelEnStatus,
          ...shipped } = item;
        return shipped;
      }),
    }, `${id}: asset subject scene differs from sidecar`);
    assert.ok(entry.basis && entry.dimension, `${id}: basis/dimension cited`);
    checkEntryDrafts("subjectScenes", id, entry, ["dimension", "basis"]);
    assert.ok(entry.items.length >= 2, `${id}: subject scene items`);
    entry.items.forEach((item, index) => {
      assert.ok(item.label, `${id}: subject item label`);
      assert.ok(Object.keys(item).every((k) => k === "label" || k === "parent"
          || k === "labelDe" || k === "labelDeStatus"
          || k === "labelEn" || k === "labelEnStatus"),
        `${id}: subject item keys`);
      assert.strictEqual(item.labelDe === undefined,
        item.labelDeStatus === undefined,
        `${id}: labelDe and labelDeStatus travel together`);
      if (item.labelDe !== undefined) {
        assert.ok(typeof item.labelDe === "string" && item.labelDe.trim(),
          `${id}: labelDe non-empty`);
        assert.strictEqual(item.labelDeStatus, "CHECKED_PERSONAL_USE",
          `${id}: labelDe checked-personal-use flag`);
        labelDeLessons.add(id);
        labelDeItems += 1;
      }
      assert.strictEqual(item.labelEn === undefined,
        item.labelEnStatus === undefined,
        `${id}: labelEn and labelEnStatus travel together`);
      if (item.labelEn !== undefined) {
        assert.ok(typeof item.labelEn === "string" && item.labelEn.trim(),
          `${id}: labelEn non-empty`);
        assert.strictEqual(item.labelEnStatus, "CHECKED_PERSONAL_USE",
          `${id}: labelEn checked-personal-use flag`);
        labelEnLessons.add(id);
        labelEnItems += 1;
      }
      if (item.parent !== undefined) {
        assert.strictEqual(mechanic, "DECISION_TREE",
          `${id}: parent on non-tree lesson`);
        assert.ok(Number.isInteger(item.parent)
          && item.parent >= 0 && item.parent < index,
          `${id}: parent points at an earlier item`);
      }
    });
    if (mechanic === "COMPARISON_MASK")
      assert.strictEqual(entry.items.length, 2, `${id}: comparison sides`);
    if (mechanic === "DECISION_TREE")
      assert.ok(entry.items.some((i) => i.parent !== undefined),
        `${id}: tree parent link`);
  }
  assert.strictEqual(Object.keys(sidecar.subjectScenes).length, 0);
  // Other-locale draft DE labels (visual-otherlocale lane, 2026-12-21):
  // every English-primary subject scene carries a drafted German label
  // per item, each flagged CHECKED_PERSONAL_USE, none shipped in
  // the asset (stripped above) and none native-reviewed.
  assert.strictEqual(labelDeLessons.size, 0,
    "subject scenes with draft labelDe");
  assert.strictEqual(labelDeItems, 0, "draft labelDe items");
  // Other-locale draft EN labels (visual-otherlocale-en lane,
  // 2026-12-21): every German-primary subject scene carries a drafted
  // English label per item, each flagged CHECKED_PERSONAL_USE,
  // none shipped in the asset (stripped above) and none
  // native-reviewed. Figures and timelines are draft-labelled by
  // the visual-figures-draft / visual-timelines-draft lanes
  // (pinned above).
  assert.strictEqual(labelEnLessons.size, 0,
    "subject scenes with draft labelEn");
  assert.strictEqual(labelEnItems, 0, "draft labelEn items");
  // Entry-level draft pins (visual-dimbasis-draft lane): 724
  // dimension/basis/flagReason strings, each exactly one other-locale
  // draft; direction counted from each string's own predominant
  // language.
  assert.deepStrictEqual(entryDraftCounts, {
    "figures.basisDe": 36,
    "figures.basisEn": 24,
    "figures.dimensionDe": 9,
    "figures.dimensionEn": 51,
    "timelines.basisDe": 12,
    "timelines.dimensionDe": 12,
  });
  // Every timeline-mechanic lesson has a sidecar entry (authored,
  // learner-set, mixed, or honestly flagged) -- none silently absent.
  for (const [id, entry] of spec) {
    if (entry.mechanic === "EDITABLE_TIMELINE")
      assert.ok(sidecar.timelines[id], `${id}: timeline entry missing`);
  }
});

// nonstop0259-visuals (2026-12-26): the six pitch-true retiered
// TACTICAL_PITCH lessons carry a tracked-player anim on EVERY scene,
// authored from that scene's own cap/read (offside line and rebound,
// Law 12 foul/advantage/force/handball, restarts, protecting and
// chasing a score, reading an opponent's style). Fail closed: a scene
// that loses its players, ball, label or movement, or a seventh lesson
// silently joining/leaving the retiered tactical set, breaks here.
test("nonstop0259 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["f-08", "f-09", "f-10", "a-43", "a-44", "p-26"];
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.ok(sceneLabels.length >= 1, `${where}: lesson-specific label`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  // The three TACTICAL_PITCH lessons still retiered are not pitch
  // situations (food/health, glossary, nutrition/sleep/travel):
  // no player anim is faked for them; they keep authored subject
  // scenes. (p-25/p-41 style/model were authored as pitch
  // depictions of their principles in nonstop0059-visuals.)
  assert.deepStrictEqual(
    Object.values(asset.lessons)
      .filter((lesson) => lesson.visualCoverage.mechanic === "TACTICAL_PITCH"
        && lesson.visualCoverage.class !== "tactical-tracked")
      .map((lesson) => lesson.id).sort(),
    []);
});

// nonstop0559-visuals (2026-12-26): six pitch-true lessons whose every
// scene is a pitch situation were re-mechanicked from
// ANCHORED_FIGURES_DATA (no honest figures: their stated counts would
// reconstruct quiz answers) to TACTICAL_PITCH, with a tracked-player
// anim on EVERY scene authored from that scene's own cap/read (Laws
// 1-5/7/8 matchday, referee/sideline, substitutions as control, model
// vs deep block/high press/counter, throwing away a lead, opponent
// substitution). p-42/p-90/p-91 scene 1 keeps its hand-authored
// scene-pitch sidecar anim (p-91 spot exercise preserved). Fail
// closed: a scene that loses its players, ball, label or movement, a
// subject scene returning, or the mechanic reverting, breaks here.
test("nonstop0559 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["f-07", "f-11", "a-42", "p-42", "p-90", "p-91"];
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.ok(sceneLabels.length >= 1, `${where}: lesson-specific label`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 20, "20 scenes across the 6 lessons");
});

// nonstop0659-visuals (2026-12-26): six pitch-true lessons were
// re-mechanicked from ANCHORED_FIGURES_DATA (no honest figures: their
// stated counts would reconstruct quiz answers) to TACTICAL_PITCH,
// with a tracked-player anim on EVERY scene authored from that
// scene's own cap/read (reading phase/moment/score, phase review and
// the sideways-six break, set-piece first/second ball and counter,
// joker/specialist roles, Wein field types 13-17, Liverpool 9v7 /
// pressing trigger / six-pass second ball / 10v0 triangles). f-16
// scene 1 keeps its hand-authored scene-pitch sidecar anim. Fail
// closed: a scene that loses its players, ball, label or movement, a
// subject scene returning, or the mechanic reverting, breaks here.
test("nonstop0659 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["f-16", "a-40", "a-41", "p-66", "l4-98", "l4-144"];
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.ok(sceneLabels.length >= 1, `${where}: lesson-specific label`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 20, "20 scenes across the 6 lessons");
});

// nonstop0759-visuals (2026-12-26): six pitch-true lessons were
// re-mechanicked from ANCHORED_FIGURES_DATA (no honest figures: their
// stated counts would reconstruct quiz answers) to TACTICAL_PITCH,
// with a tracked-player anim on EVERY scene authored/completed from
// that scene's own cap/read (four game phases and phase-session
// design, Taktikfuchs game-as-teacher/possession ladder, Wein modern
// teaching contrasts in their zoom view, Plan B numbers/jokers/waves/
// back-to-back goals, Liverpool attacking rondo/two-ball/unpredictable
// press/outside-cover five-a-side, remove-a-player press/chasing from
// behind/rondo starts/long throw). Stated numbers unchanged (3v2,
// two balls three players with the next pair waiting outside the
// zone, 2v1 waves, 3v3 plus jokers, nine pressers); every scene
// carries an EN and a DE label. Fail closed: a scene that loses its
// players, ball, labels or movement, a subject scene returning, or
// the mechanic reverting, breaks here.
test("nonstop0759 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l7-2", "l6-5", "l4-57", "l4-95", "l4-146", "l4-147"];
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 24, "24 scenes across the 6 lessons");
});

// nonstop0859-visuals (2026-12-26): six pitch-true lessons were
// re-mechanicked to TACTICAL_PITCH -- l4-4/l2-13/l3-26/l4-13 from
// ANCHORED_FIGURES_DATA (no honest figures) and l3-2/l1-3 from
// STEP_DIAGRAM/DECISION_TREE -- with a tracked-player anim on EVERY
// scene authored/completed from that scene's own cap/read (themed
// hour chain and cone-jumble stealers, Lobanovskyi coalitions/proof/
// pressing models/squeezing Bayern, Seeger circuit/shot circuit/
// 4v4-plus-running-team, young keeper angle/catch ladder/diving/
// cardinal rules, overload neutrals/wall pass/third man/chaos second
// ball, build-up free player/third player/five-pass rule/switch/
// second-ball support). Stated numbers unchanged (4v4 plus running
// team, 4v4+4 neutrals, five passes in own half); every scene
// carries an EN and a DE label. Fail closed: a scene that loses its
// players, ball, labels or movement, a subject scene returning, or
// the mechanic reverting, breaks here.
test("nonstop0859 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l4-4", "l2-13", "l3-26", "l4-13", "l3-2", "l1-3"];
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 24, "24 scenes across the 6 lessons");
});

// nonstop0959-visuals (2026-12-26): six pitch-true lessons were
// re-mechanicked to TACTICAL_PITCH -- l2-3/l7-14/l7-19/l7-20/l7-22
// from COMPARISON_MASK and l2-20 from STEP_DIAGRAM -- with a
// tracked-player anim on EVERY scene completed from that scene's
// own cap/read (man-oriented/zonal/handover/mixed references,
// scouting by phase: long diagonals, organised block, left-back
// gap; Saturday activation 3v2 break, left-back 2v1, corner 4v2
// counter; Monday back-four shift with two neutral jokers, centre-
// back shift to equal numbers, directing play to the weak centre-
// back; Thursday win-switch-overload, Goal Zone then pressure,
// dropping midfielder and overlap; sweeper pass, false nine,
// nearest-five counter-press, 2013 press-and-attack). Stated
// numbers unchanged (3v2, 2v1, 4v2, two jokers, nearest five);
// static players were given movement, no players added or removed;
// every scene carries an EN and a DE label. Fail closed: a scene
// that loses its players, ball, labels or movement, a subject
// scene returning, or the mechanic reverting, breaks here.
test("nonstop0959 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l2-3", "l7-14", "l7-19", "l7-20", "l7-22", "l2-20"];
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 20, "20 scenes across the 6 lessons");
});

// nonstop1059-visuals (2026-12-26): six pitch-true lessons were
// re-mechanicked to TACTICAL_PITCH -- l7-15/l4-186/b-09 from
// STEP_DIAGRAM, l7-17 from COMPARISON_MASK and l7-18/l7-23 from
// COMPACT_SCENE -- with a tracked-player anim on EVERY scene
// completed from that scene's own cap/read (Tuesday build-up: five
// channels then run in behind, dropping midfielder vs high press,
// three zones; Thursday circulation: third man, full-back switch,
// five channels to 2v1, four zones goal-for-2; Friday speed: deep
// to winger six seconds, full backs added, drop-win-diagonal;
// two-match Friday: second ball 5v3, drop-win-forward, press-win-
// forward; goals-v-passes six, wing wizards cross, magic man 5v4;
// free kicks: wall agreement, quick restart, routine rebound).
// Stated numbers unchanged (11v4 five channels, 3v3+3, 2v1, six/
// five seconds, 5v3, 6v4 five passes, 5v4); static players were
// given movement, no players added or removed; every scene carries
// an EN and a DE label (b-09 keeps its authored DE scene-pitch
// label and gains the EN pair; zone labels kept where authored).
// Fail closed: a scene that loses its players, ball, labels or
// movement, a subject scene returning, or the mechanic reverting,
// breaks here.
test("nonstop1059 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l7-15", "l7-17", "l7-18", "l7-23", "l4-186", "b-09"];
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    // TACTICAL_PITCH belongs to T1 only (fix-unit6 lesson).
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.ok(sceneLabels.length >= 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 19, "19 scenes across the 6 lessons");
});

// nonstop1159-visuals (2026-12-26): six pitch-true COMPACT_SCENE
// lessons re-mechanicked to TACTICAL_PITCH with tier T4 -> T1 +
// retierFlag (TACTICAL_PITCH belongs to T1 only; the fix-unit6
// lesson) -- l6-28
// diamond vs chain/Klatsch/staggered chain, l6-29 win-and-finish/
// disorder switch/counter-press, l6-30 one/two disturbers/patience
// dribble, l6-31 4v2 switch/long ball outer zone/sacrifice press,
// l6-32 keeper through thirds/pass-and-follow/wall player, l6-36
// wing sector: full-back opening/one-two with six/steer-stop-
// double. Tracked-player anim on EVERY scene (18), static players
// given movement, no players added or removed, stated numbers
// unchanged (four-player chain, 4:2, wall goal counts 3); every
// scene carries a unique EN and DE label pair (authored zone/third
// labels kept, may repeat across scenes). Fail closed: a scene
// losing players, ball, labels or movement, a subject scene
// returning, or tier/mechanic reverting, breaks here.
test("nonstop1159 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l6-28", "l6-29", "l6-30", "l6-31", "l6-32", "l6-36"];
  const generic = new Set(["Zone 1", "Zone 2", "Goals", "Outer 1", "Middle",
    "Outer 2", "Third 1", "Third 2", "Third 3", "One field, two goals",
    "Reduced-player schematic",
    "Reduced-player schematic. Cones: back line"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 5, `${where}: >=5 tracked players`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label"
        && !generic.has(e.text));
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of entities.filter((e) => e.type === "label")) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const label of specific) {
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 18, "18 scenes across the 6 lessons");
});

// nonstop1259-visuals (2026-12-26): six pitch-true COMPACT_SCENE
// lessons re-mechanicked to TACTICAL_PITCH with tier T4 -> T1 +
// retierFlag (TACTICAL_PITCH belongs to T1 only; the fix-unit6
// lesson) -- l6-33 cone-ball restart/tempo counter/shoulder check,
// l6-37 funnel sector/depth before width/shift through together,
// l6-40 flat through the chain/chain shifts/one disruptor, l6-46
// eight passes then goal zone/wall players both ends/centre
// player, l6-47 change field every pass/middle-zone switch/6:4
// with waiting defenders, l6-48 three passes then change square/
// 5:5 plus neutrals/patient vertical pass. Tracked-player anim on
// EVERY scene (18), static players given movement, no players
// added or removed (exact per-scene counts pinned; l6-33 scene 3
// is a 4-player scan detail and l6-48 scene 3 a 5-player reduced
// field, both as authored), stated numbers unchanged (6+2 vs 6+
// keeper, eight passes, 5+1, 4:2, 6:4, three passes, 5:5 plus two
// neutrals); every scene carries a unique EN and DE label pair
// (authored zone/field/backdrop labels kept, may repeat across
// scenes). Fail closed: a scene losing players, ball, labels or
// movement, a subject scene returning, or tier/mechanic reverting,
// breaks here.
test("nonstop1259 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l6-33", "l6-37", "l6-40", "l6-46", "l6-47", "l6-48"];
  const playerCounts = {
    "l6-33": [5, 5, 4], "l6-37": [14, 14, 14], "l6-40": [12, 12, 12],
    "l6-46": [8, 12, 12], "l6-47": [12, 8, 12], "l6-48": [12, 12, 5],
  };
  const generic = new Set(["One field, two goals",
    "Reduced-player schematic",
    "Reduced-player schematic. Cones: back line",
    "Zone 1", "Zone 2",
    "Flat pass through the line. Pitch lines: backdrop",
    "Chain shifts. Pitch lines: backdrop",
    "Disruptor goes forward. Pitch lines: backdrop",
    "Goal zone", "Pass zone", "Wall players at both ends",
    "Large field (outside) and small field (inside)",
    "Red field", "Blue field", "Red field 4:2", "Middle",
    "Field 1 (red)", "Field 2 (blue)", "Four inner squares",
    "Neutral players: 11 and 12", "One pass field (reduced)"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label"
        && !generic.has(e.text));
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of entities.filter((e) => e.type === "label")) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const label of specific) {
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 18, "18 scenes across the 6 lessons");
});

// nonstop1359-visuals (2026-12-26): six pitch-true COMPACT_SCENE
// lessons re-mechanicked to TACTICAL_PITCH with tier T4 -> T1 +
// retierFlag (TACTICAL_PITCH belongs to T1 only; the fix-unit6
// lesson) -- l2-29 man-oriented/lane-oriented gegenpress and the
// regain, l3-35 coach-ball 3v3 restart/central goals/second-ball
// race, l6-25 far start/cross the running path/close start,
// l6-26 back to goal/partner lane/linked 2:2, l6-27 called
// numbers/keeper overload/triangle vs block, l6-34 dribble gates/
// three gates per side/centre 1:1 with 3:1 in front. Tracked-
// player anim on EVERY scene (18), static players given movement,
// no players added or removed (exact per-scene counts pinned;
// l6-25 scenes are 2-player 1:1 details as authored), stated
// numbers unchanged (3v3, eight goals, 2:2, 3 against 2 plus 1,
// six gates, three gates per side, centre 1:1 and 3:1); every
// scene carries a unique EN and DE label pair (authored zone/
// field/backdrop labels kept, may repeat across scenes). Fail
// closed: a scene losing players, ball, labels or movement, a
// subject scene returning, or tier/mechanic reverting, breaks here.
test("nonstop1359 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l2-29", "l3-35", "l6-25", "l6-26", "l6-27", "l6-34"];
  const playerCounts = {
    "l2-29": [6, 6, 4], "l3-35": [4, 3, 4], "l6-25": [2, 2, 2],
    "l6-26": [3, 4, 8], "l6-27": [4, 6, 6], "l6-34": [4, 3, 7],
  };
  const generic = new Set(["Goal", "Blue", "Yellow",
    "Field 1", "Field 2", "Front 2:2", "Back 2:2", "One field",
    "One field, two goals", "Reduced-player schematic",
    "Third 1", "Third 2", "Third 3"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label"
        && !generic.has(e.text));
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of entities.filter((e) => e.type === "label")) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const label of specific) {
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 18, "18 scenes across the 6 lessons");
});

// nonstop1459-visuals (2026-12-26): six pitch-true COMPACT_SCENE
// lessons re-mechanicked to TACTICAL_PITCH with tier T4 -> T1 +
// retierFlag (TACTICAL_PITCH belongs to T1 only; the fix-unit6
// lesson) -- l3-22 frontal/diagonal duel, wing-duel lines and the
// four-mini-goal arena, l3-29 feint-hidden defender, box pass
// flipping 4v3 to 5v4 and deep striker/diamond, l6-38 shrinking
// one variable, overview position and partner correction, l4-35
// 3:1 keep-ball, 3:1+2 diagonal pass and gate dribble with helper,
// l4-53 prisoner-release variants, 4:4 keep-away and end-line
// dribble, l4-55 doubling up, side-on shielding and outnumbered
// gate defence. Tracked-player anim on EVERY scene (18), static
// players given individualised movement, no players added or
// removed (exact per-scene counts pinned), stated numbers
// unchanged (four mini goals, 4v3 to 5v4, two or three criteria,
// 3:1 ten seconds, 3:1+2, passes over 10 m, five long passes);
// every scene carries a unique EN and DE label pair inside its
// view where cropped (authored field/backdrop labels kept, may
// repeat across scenes). Fail closed: a scene losing players,
// ball, labels or movement, a subject scene returning, or
// tier/mechanic reverting, breaks here.
test("nonstop1459 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l3-22", "l3-29", "l6-38", "l4-35", "l4-53", "l4-55"];
  const playerCounts = {
    "l3-22": [2, 3, 2], "l3-29": [3, 4, 3], "l6-38": [16, 6, 4],
    "l4-35": [6, 7, 5], "l4-53": [4, 8, 7], "l4-55": [6, 3, 6],
  };
  const generic = new Set(["Large field, overload", "Small field, equal",
    "Illustrative schematic of the principle",
    "Cone at right: coach overview position",
    "Partner correction. Illustrative.", "Performer", "Observer"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label"
        && !generic.has(e.text));
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of entities.filter((e) => e.type === "label")) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const label of specific) {
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      assert.ok(players.some((e) => Array.isArray(e.path)
        && e.path.length >= 2
        && Math.hypot(e.path[e.path.length - 1][0] - e.path[0][0],
          e.path[e.path.length - 1][1] - e.path[0][1]) >= 4),
        `${where}: at least one player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 18, "18 scenes across the 6 lessons");
});

// parallel-visuals (2026-12-26): fourteen pitch-true lessons
// re-mechanicked to TACTICAL_PITCH with tier -> T1 + retierFlag
// (TACTICAL_PITCH belongs to T1 only; the fix-unit6 lesson) --
// l3-25 signal duel/storehouse sprint/fast regain, l3-33 stand-up
// press/pass-and-go/switch play, l3-8 tag/handball-heading/moving
// goals, l3-30 keeper pair/footwork/bar-post-turn, l6-42 pole-gate
// 4:2/cone-touch/side-switch possession, l4-43 Wein angle-bisector
// keeper positioning, l6-24 Knipser lane pass/dribble-across/bind,
// l4-42 Wein 3:3 end-line/four gates/wing cross, l4-179 counter
// overload/rugby rule/tiki-taka, l6-35 wall-player finish/run-up
// shapes/second chance, l6-11 Torfabrik wing zone/second ball/
// cone field/bounce pass/six gates/restock, l4-78 shooting and
// heading duels/3:3 one goal, l4-50 Wein triathlon prisoners/
// through ball/attack-counter, l4-12 block-poke/interception/
// pressure-cover-depth/clearance. Tracked-player anim on EVERY
// scene (48), every player actually moves (137 static/small
// players given individualised movement from the scene cap/read),
// no players added or removed (exact per-scene counts pinned;
// single-team technique scenes stay single-team as authored),
// stated numbers unchanged (4:2, 3:3, four gates, six gates/six
// passes, ten passes, 8-12 m keeper exercise); every scene carries
// a unique EN and DE label pair inside its view where cropped
// (authored field/backdrop labels kept, may repeat). Fail closed:
// a scene losing players, ball, labels or movement, a subject
// scene returning, or tier/mechanic reverting, breaks here.
test("parallel-visuals tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l3-25", "l3-33", "l3-8", "l3-30", "l6-42",
    "l4-43", "l6-24", "l4-42", "l4-179", "l6-35", "l6-11", "l4-78",
    "l4-50", "l4-12"];
  const playerCounts = {
    "l3-25": [2, 2, 6], "l3-33": [3, 2, 5], "l3-8": [2, 3, 3, 3],
    "l3-30": [2, 2, 2], "l6-42": [6, 6, 6], "l4-43": [2, 2, 3],
    "l6-24": [4, 5, 4], "l4-42": [6, 6, 3], "l4-179": [8, 4, 5],
    "l6-35": [7, 2, 5], "l6-11": [7, 5, 5, 4, 7, 3, 4],
    "l4-78": [3, 2, 6], "l4-50": [4, 4, 5], "l4-12": [3, 3, 4, 4],
  };
  const generic = new Set(["Goal", "Blue", "Yellow",
    "One field, two goals", "Reduced-player schematic",
    "Mini goal beside field",
    "Three poles in the centre. Pitch lines: backdrop",
    "Cones at the corners. Pitch lines: backdrop",
    "Switch sides after the pass. Pitch lines: backdrop"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label"
        && !generic.has(e.text));
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of entities.filter((e) => e.type === "label")) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
        if (scene.anim.view) {
          const v = scene.anim.view;
          assert.ok(label.at[0] >= v.x && label.at[0] <= v.x + v.w
            && label.at[1] >= v.y && label.at[1] <= v.y + v.h,
            `${where}: label outside view crop`);
        }
      }
      for (const label of specific) {
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every tracked player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 48, "48 scenes across the 14 lessons");
});

// nonstop1659-visuals (2026-12-26): seven pitch-true lessons
// re-mechanicked to TACTICAL_PITCH with tier -> T1 + retierFlag
// (TACTICAL_PITCH belongs to T1 only; the fix-unit6 lesson) --
// l4-59 sports kindergarten/football school/session menu (from
// COMPACT_SCENE; scene 0 stays single-team partner exploration as
// authored), l4-117 pitch control/carry value/throw-ins/corners,
// l4-132 four-goal game/finishing circuit/6v4 cross/duels, l4-135
// 8v8 patterns/switch-cross/end-zone/channel, l4-137 back-to-back
// goals/side diamond/joker pressing/trap, l4-139 rotational press/
// winger-inside/transition/continuous overloads, l4-140 back-to-
// back 6v6/final-third/thirds game/diamond press (from
// STEP_DIAGRAM). Tracked-player anim on EVERY scene (27), every
// static player given individualised movement from the scene's own
// cap/read, no players added or removed (exact per-scene counts
// pinned; session shapes as authored, not padded), stated numbers
// unchanged and quiz-answer numbers (percentages, ages/frequency,
// pass counts, area sizes) not repeated in labels; every scene
// carries a unique EN and DE label pair inside its view where
// cropped. Fail closed: a scene losing players, ball, labels or
// movement, a subject scene returning, or tier/mechanic reverting,
// breaks here.
test("nonstop1659 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l4-59", "l4-117", "l4-132", "l4-135",
    "l4-137", "l4-139", "l4-140"];
  const playerCounts = {
    "l4-59": [3, 3, 4], "l4-117": [5, 6, 5, 6],
    "l4-132": [10, 6, 11, 6], "l4-135": [16, 7, 8, 7],
    "l4-137": [10, 8, 8, 14], "l4-139": [12, 8, 10, 6],
    "l4-140": [7, 7, 9, 11],
  };
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      if (!(id === "l4-59" && index === 0))
        assert.ok(players.some((e) => e.team === "us")
          && players.some((e) => e.team === "them"),
          `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      const view = scene.anim && scene.anim.view;
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
        if (view)
          assert.ok(label.at[0] >= view.x && label.at[0] <= view.x + view.w
            && label.at[1] >= view.y && label.at[1] <= view.y + view.h,
            `${where}: label outside view crop`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0] - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1]) >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 27, "27 scenes across the 7 lessons");
});

// nonstop1759-visuals (2026-12-26): seven pitch-true lessons
// re-mechanicked to TACTICAL_PITCH with tier -> T1 + retierFlag
// (TACTICAL_PITCH belongs to T1 only; the fix-unit6 lesson) --
// l4-129 figure-of-8 diamond/joker game/side-diamond patterns/
// three-zone build-up, l4-130 side-diamond circuit/end-zone joker
// game/two-zone overload/keeper build-up, l4-133 two-zone overload/
// one-touch triangle/central diamond/set-and-finish, l4-134
// full-back counter game/overlap triangle/half-space diamond/
// phased duels, l6-41 outside possession/central passing point/
// defenders sprinting in (from STEP_DIAGRAM; single-team pattern
// scenes stay single-team as authored), l4-58 lighter ball and
// four goals/game days/fair play (from STEP_DIAGRAM), l4-56
// playing-ability tests/small-sided game/invented games (from
// COMPACT_SCENE). Tracked-player anim on EVERY scene (25), every
// static player given individualised movement from the scene's own
// cap/read, no players added or removed (exact per-scene counts
// pinned; session shapes as authored, not padded), stated numbers
// unchanged and labels carry no digits, so quiz-answer numbers are
// not repeated; every scene carries a unique EN and DE label pair
// inside its view where cropped (authored backdrop labels in l6-41
// kept). Fail closed: a scene losing players, ball, labels or
// movement, a subject scene returning, or tier/mechanic reverting,
// breaks here.
test("nonstop1759 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l4-129", "l4-130", "l4-133", "l4-134",
    "l6-41", "l4-58", "l4-56"];
  const playerCounts = {
    "l4-129": [8, 15, 18, 11], "l4-130": [8, 15, 16, 11],
    "l4-133": [8, 3, 8, 7], "l4-134": [12, 3, 8, 6],
    "l6-41": [4, 6, 12], "l4-58": [4, 4, 5], "l4-56": [4, 6, 4],
  };
  const singleTeam = new Set(["l4-129.0", "l4-130.0",
    "l4-133.1", "l4-134.1"]);
  const generic = new Set([
    "3 against 1. Pitch lines: backdrop",
    "4 plus 1 against 1. Pitch lines: backdrop",
    "Reduced-player schematic. Start line at the bottom"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      if (!singleTeam.has(`${id}.${index}`))
        assert.ok(players.some((e) => e.team === "us")
          && players.some((e) => e.team === "them"),
          `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label"
        && !generic.has(e.text));
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      const view = scene.anim && scene.anim.view;
      for (const label of entities.filter((e) => e.type === "label")) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
        if (view)
          assert.ok(label.at[0] >= view.x && label.at[0] <= view.x + view.w
            && label.at[1] >= view.y && label.at[1] <= view.y + view.h,
            `${where}: label outside view crop`);
      }
      for (const label of specific) {
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 25, "25 scenes across the 7 lessons");
});

// nonstop1859-visuals (2026-12-26): seven pitch-true lessons
// re-mechanicked to TACTICAL_PITCH with tier -> T1 + retierFlag
// (TACTICAL_PITCH belongs to T1 only; the fix-unit6 lesson) --
// b-10 throw-in routine/order/quick throw (from STEP_DIAGRAM,
// throwers and ball brought onto the flat pitch), l2-4 match
// report question/attribution/patterns/action, l2-5 W-M law
// change/stopper/reshuffle/counter (formation scene gains the
// centre-forward layoff ball), l3-38 clap rule/named scorers/
// everyone back (sprint-back scene gains the carried ball),
// l4-25 vital needs duels/choice/praise/guide, l6-18 tight
// action space/perception chain/variability (all STEP_DIAGRAM;
// l4-25 subject COMPARISON_MASK preserved), l3-28 bench/box/rope
// apparatus (from COMPACT_SCENE; circuit ends heading to the
// next station instead of a closed loop). Tracked-player anim on
// EVERY scene (24), every static player given individualised
// movement from the scene's own cap/read, no players added or
// removed (exact per-scene counts pinned; single-team pattern
// scenes stay single-team as authored), stated numbers unchanged
// and labels carry no digits; every scene carries a unique EN
// and DE label pair inside its view where cropped. Fail closed:
// a scene losing players, ball, labels or movement, a subject
// scene returning, or tier/mechanic reverting, breaks here.
test("nonstop1859 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["b-10", "l2-4", "l2-5", "l3-28", "l3-38",
    "l4-25", "l6-18"];
  const playerCounts = {
    "b-10": [6, 5, 4], "l2-4": [6, 6, 4, 5], "l2-5": [4, 5, 11, 5],
    "l3-28": [1, 2, 1], "l3-38": [3, 3, 3], "l4-25": [6, 4, 4, 9],
    "l6-18": [4, 5, 5],
  };
  const singleTeam = new Set(["l2-5.2", "l2-5.3", "l3-28.0",
    "l3-28.1", "l3-28.2", "l3-38.0", "l3-38.2", "l6-18.2"]);
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      if (!singleTeam.has(`${id}.${index}`))
        assert.ok(players.some((e) => e.team === "us")
          && players.some((e) => e.team === "them"),
          `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      const view = scene.anim && scene.anim.view;
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
        if (view)
          assert.ok(label.at[0] >= view.x && label.at[0] <= view.x + view.w
            && label.at[1] >= view.y && label.at[1] <= view.y + view.h,
            `${where}: label outside view crop`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 24, "24 scenes across the 7 lessons");
});

// nonstop1959-visuals (2026-12-26): seven near-pitch lessons, each
// one diagram-only scene short, re-mechanicked to TACTICAL_PITCH
// with tier -> T1 + retierFlag -- l4-115 striker types + role
// rotation, l4-116 shooting zones / season gap / long-shot habit /
// block, l4-149 counter-press cycle / finishing rondo / recovery
// rondo / lighter day before, p-63 keeper first pass / height /
// release before the count ends (STEP_DIAGRAM; l4-116 and p-63
// subject TACTICAL_PITCH preserved), l4-171 two forwards / marking
// distance / substitutions, l4-173 compact block / shifting line /
// spare man, l4-174 compact block / draw-and-switch / pass through
// the line (COMPACT_SCENE). The diagram-only scene in each is
// authored as tracked players + ball from its cap/read; every
// static player gained individualised movement; stated numbers
// unchanged, labels carry no digits; unique EN+DE label pair per
// scene. Fail closed on any loss of players, ball, labels,
// movement, or tier/mechanic revert.
test("nonstop1959 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l4-115", "l4-116", "l4-149", "l4-171",
    "l4-173", "l4-174", "p-63"];
  const playerCounts = {
    "l4-115": [7, 5, 7, 6], "l4-116": [5, 6, 6, 4],
    "l4-149": [5, 6, 7, 6], "l4-171": [8, 2, 7],
    "l4-173": [9, 5, 5], "l4-174": [10, 5, 4], "p-63": [8, 7, 7],
  };
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 24, "24 scenes across the 7 lessons");
});

// nonstop2059-visuals (2026-12-26): seven near-pitch lessons
// re-mechanicked to TACTICAL_PITCH with tier -> T1 + retierFlag --
// l4-79 worksheets sketch/explain/run, shot after dribble, one-two;
// l4-187 crocodiles, colour cone jumble, foot-foot-ball circle;
// l3-24 sprint/recovery, call-and-turn race, gate shoot (from
// STEP_DIAGRAM; l4-84/l4-158 subject COMPARISON_MASK preserved);
// l4-84 dribbling mentality, beat-one-next-steps-in, author's
// example, pressure from all sides; l4-158 academy comes up,
// mixed ages combine, check away, lab trial; l4-170 shots build
// the total, guide not verdict, line steps up; l4-175 drop short,
// threat moves defenders, keeper build-up risk (COMPACT_SCENE).
// Diagram scenes authored as tracked players + ball from cap/read;
// missing balls/second team added as fixed-id literals; every
// static player gained individualised movement; stated numbers
// unchanged, labels carry no digits; unique EN+DE label pair per
// scene. Fail closed on any loss of players, ball, labels,
// movement, or tier/mechanic revert.
test("nonstop2059 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l4-79", "l4-187", "l3-24", "l4-84",
    "l4-158", "l4-170", "l4-175"];
  const playerCounts = {
    "l4-79": [5, 2, 3], "l4-187": [5, 3, 10], "l3-24": [2, 2, 2],
    "l4-84": [4, 4, 6, 2], "l4-158": [6, 6, 4, 5],
    "l4-170": [5, 6, 7], "l4-175": [4, 5, 6],
  };
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 23, "23 scenes across the 7 lessons");
});

// nonstop2159-visuals (2026-12-26): seven tracked-subject lessons
// re-mechanicked ANCHORED_FIGURES_DATA -> TACTICAL_PITCH, tier T1 +
// retierFlag (subjectMechanic preserved where present) -- a-05
// brave-forward trace, forward-pass trace, unmeasured pressing;
// a-07 too-slow-for-what recovery, pass before the pass, strength/
// weakness/task; f-18 principles visible, stay wide/second ball,
// lone press played around; f-20 queues without theme, warm-up into
// game form, wide after regain; f-21 idea seen/pass springs away,
// perfect square sideways in game, ladder back into game; f-25
// every pass called, free-space question, guided discovery; f-27
// warm praise same mistake, named behaviour repeated, stay wider.
// Diagram scenes authored in content/scene-pitch.json from cap/read;
// existing pitch scenes: every static/short player gained an
// individualised end, labels replaced by a unique EN+DE pair with
// no digits (stated times/scores/ages never repeated). Fail closed
// on any loss of players, ball, labels, movement, or revert.
test("nonstop2159 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["a-05", "a-07", "f-18", "f-20", "f-21",
    "f-25", "f-27"];
  const playerCounts = {
    "a-05": [7, 7, 6], "a-07": [5, 5, 6], "f-18": [6, 7, 6],
    "f-20": [6, 7, 5], "f-21": [8, 6, 6], "f-25": [6, 8, 6],
    "f-27": [5, 6, 6],
  };
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 21, "21 scenes across the 7 lessons");
});

// nonstop2259-visuals (2026-12-26): seven tracked-subject lessons
// re-mechanicked ANCHORED_FIGURES_DATA -> TACTICAL_PITCH, tier T1 +
// retierFlag (subjectMechanic preserved where present) -- a-26
// hiding substitute, penalty ritual/target, precise praise; a-27
// creative pass attempted, named goal visible, cohesion after a
// mistake; a-28 penalty routine, big game made small, ritual under
// pressure; a-47 every pass called, only questions, say then ask;
// f-28 free space outside, fake question, quiet child asked; f-30
// slogan vs behaviour, visible norm pressing, norm holds; f-35
// tired player off, growth coordination, second sport/free session.
// f-33 skipped honestly: travel/message scenes are off-pitch, a
// us/them pitch scene would falsify them. Diagram scenes authored
// in content/scene-pitch.json from cap/read; existing pitch scenes:
// every static/short player gained an individualised end, labels
// replaced by a unique EN+DE pair with no digits (stated times,
// scores, ages, counts never repeated). Fail closed on any loss of
// players, ball, labels, movement, or revert.
test("nonstop2259 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["a-26", "a-27", "a-28", "a-47", "f-28",
    "f-30", "f-35"];
  const playerCounts = {
    "a-26": [6, 5, 5], "a-27": [6, 5, 6], "a-28": [4, 5, 5],
    "a-47": [6, 5, 5], "f-28": [6, 5, 5], "f-30": [5, 5, 5],
    "f-35": [10, 5, 5],
  };
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 21, "21 scenes across the 7 lessons");
});

// apply-visuals28 (2026-12-26): 28 lessons in 4 disjoint fragment
// sub-lanes x7 (visuals_batch.py plan, fragment-only, integrator
// applied shared files once) re-mechanicked to TACTICAL_PITCH,
// tier T1 + retierFlag (subjectMechanic preserved) -- 4 tracked-
// subject (p-47/p-74/p-97/p-117 model fidelity, analysis to
// training week, carrier/slower), 8 compact (f-03 learning cycle,
// f-05 knowing players, l4-66 fair comparison/reprimand, l4-69
// guidance zones, l4-70 active learning, l4-71 goal formation,
// l4-74 praise/encouragement, l7-5 week between matches) and 16
// subject (a-34 mental preparation, a-39 scouting pattern to
// measure, l4-163 second-line finishing/rondo, l4-164 crossing
// volume/cutback, l4-167 off-ball value, l4-168 shot location,
// l4-62 role model, l4-68 talent/practise, l5-1 belonging,
// l5-6 maturation/fair selection, l8-2 challenge state/SHOW,
// p-103 stars/egos, p-106 bench, p-107 captain, p-21 tactical
// understanding, p-36 recovery). Honesty-blocked lessons
// (safeguarding travel/message/system, book history/kit/club/
// doping, parents letter, football-school admin, data-table
// reading, exam points, laptop video study, agent/budget) were
// skipped, not forced; l4-51 Wein rules skipped (static source
// formation anims + stated sizes). Diagram scenes authored in
// content/scene-pitch.json from cap/read; existing pitch scenes:
// every static player gained an individualised end, labels
// replaced by a unique EN+DE pair with no digits (stated times,
// scores, ages, counts never repeated); l7-5 scene 2 source anim
// completed with fixed-id them players + labels. Fail closed on
// any loss of players, ball, labels, movement, or revert.
test("apply-visuals28 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["a-34", "a-39", "f-03", "f-05", "l4-163",
    "l4-164", "l4-167", "l4-168", "l4-62", "l4-66", "l4-68",
    "l4-69", "l4-70", "l4-71", "l4-74", "l5-1", "l5-6", "l7-5",
    "l8-2", "p-103", "p-106", "p-107", "p-117", "p-21", "p-36",
    "p-47", "p-74", "p-97"];
  const playerCounts = {
    "a-34": [7, 6, 6], "a-39": [7, 7, 6], "f-03": [6, 8, 7],
    "f-05": [6, 6, 6], "l4-163": [7, 7, 7], "l4-164": [7, 6, 7],
    "l4-167": [7, 7, 7], "l4-168": [7, 6, 6], "l4-62": [6, 6, 6],
    "l4-66": [7, 6, 6], "l4-68": [6, 6, 6], "l4-69": [6, 6, 6],
    "l4-70": [6, 6, 7], "l4-71": [6, 6, 7], "l4-74": [6, 6, 6],
    "l5-1": [6, 7, 6, 6], "l5-6": [6, 6, 6], "l7-5": [6, 6, 8],
    "l8-2": [6, 6, 6, 6], "p-103": [6, 7, 6], "p-106": [6, 6, 7],
    "p-107": [6, 6, 6], "p-117": [8, 9, 8], "p-21": [6, 7, 6],
    "p-36": [7, 6, 6], "p-47": [7, 8, 6], "p-74": [7, 6, 9],
    "p-97": [6, 7, 8],
  };
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 86, "86 scenes across the 28 lessons");
});

// nonstop0059-visuals (2026-12-27): 28 retiered-subject lessons
// re-mechanicked to TACTICAL_PITCH, tier T1 + retierFlag
// (subjectMechanic preserved) -- style/model (p-25/p-41/p-43/p-44/
// p-45/p-50), coach craft (f-01/f-04/f-12), feedback/questions/
// video (a-49/a-50/a-51/p-109/p-110/p-111/p-112/p-113),
// microcycle/load/recovery (a-14/p-75/p-76/p-77/p-78/p-79) and
// analysis/debrief (p-27/p-39/p-69/p-92/p-96). Timeline-flagged,
// freeze and honesty-blocked (safeguarding/medical/contracts/
// media/board) lessons skipped, not forced. Diagram scenes
// authored in content/scene-pitch.json from cap/read; unique EN+DE
// label pair per scene, no digits (stated times/scores/counts
// never repeated); subject scenes removed under ownership rule.
// Fail closed on any loss of players, ball, labels, movement.
test("nonstop0059 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["a-14", "a-49", "a-50", "a-51", "f-01", "f-04", "f-12", "p-109", "p-110", "p-111", "p-112", "p-113", "p-25", "p-27", "p-39", "p-41", "p-43", "p-44", "p-45", "p-50", "p-69", "p-75", "p-76", "p-77", "p-78", "p-79", "p-92", "p-96"];
  const playerCounts = {"p-25": [7, 7, 7], "p-41": [7, 7, 8], "f-01": [6, 7, 7], "f-04": [6, 8, 7], "a-50": [7, 7, 7], "a-14": [7, 7, 7], "a-49": [6, 7, 7], "a-51": [7, 8, 7], "p-43": [7, 7, 7], "p-44": [7, 7, 7], "p-45": [8, 7, 7], "p-50": [7, 7, 7], "p-69": [7, 7, 7], "p-75": [7, 7, 8], "p-76": [7, 6, 7], "p-77": [7, 7, 7], "p-78": [7, 7, 7], "p-79": [7, 7, 7], "p-27": [7, 7, 7], "p-39": [7, 7, 7], "p-92": [7, 7, 7], "p-96": [8, 7, 7], "p-109": [7, 7, 7], "p-111": [6, 7, 7], "p-112": [7, 7, 6], "p-113": [7, 7, 6], "p-110": [7, 7, 7], "f-12": [7, 8, 7, 7]};
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 60, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 85, "85 scenes across the 28 lessons");
});

// nonstop0159-visuals (2026-12-27): 28 retiered-subject lessons
// re-mechanicked to TACTICAL_PITCH, tier T1 + retierFlag
// (subjectMechanic preserved where present) -- culture/creativity
// (l5-2/l8-1/l8-3), teaching/self-control (l4-64/l4-76),
// philosophy/conversation (f-02/f-29), data presentation/report/
// analyst (a-11/a-36/a-46), leadership (p-01/p-02/p-07/p-08/p-09/
// p-10/p-13/p-14/p-15/p-17/p-20/p-24), load/environment/data
// (p-35/p-37/p-80/p-82) and pressure/development (p-102/p-114).
// Timeline-flagged, freeze and honesty-blocked (safeguarding/
// medical/contracts/media/board/portfolio) lessons skipped, not
// forced. Diagram scenes authored in content/scene-pitch.json from
// cap/read; unique EN+DE label pair per scene, no digits (stated
// times/scores/counts never repeated); subject scenes removed
// under ownership rule. Fail closed on any loss of players, ball,
// labels, movement.
test("nonstop0159 tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["a-11", "a-36", "a-46", "f-02", "f-29", "l4-64", "l4-76", "l5-2", "l8-1", "l8-3", "p-01", "p-02", "p-07", "p-08", "p-09", "p-10", "p-102", "p-114", "p-13", "p-14", "p-15", "p-17", "p-20", "p-24", "p-35", "p-37", "p-80", "p-82"];
  const playerCounts = {"l5-2": [7, 7, 7, 7], "l8-1": [7, 8, 7, 7], "l8-3": [6, 8, 7, 7], "l4-64": [6, 7, 7], "l4-76": [6, 7, 7], "f-02": [7, 7, 7], "f-29": [7, 7, 7], "a-11": [7, 7, 7], "a-36": [7, 7, 7], "a-46": [6, 7, 7], "p-01": [7, 7, 7], "p-02": [7, 7, 7], "p-07": [7, 7, 7], "p-08": [8, 7, 7], "p-09": [7, 7, 7], "p-10": [7, 7, 7], "p-35": [7, 7, 7], "p-37": [8, 7, 7], "p-80": [7, 6, 7], "p-82": [8, 7, 7], "p-13": [7, 7, 7], "p-14": [7, 7, 7], "p-15": [6, 7, 8], "p-17": [7, 8, 7], "p-20": [6, 7, 7], "p-24": [7, 7, 7], "p-102": [7, 7, 7], "p-114": [7, 7, 7]};
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(players.some((e) => e.team === "us")
        && players.some((e) => e.team === "them"),
        `${where}: both teams on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 43, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 87, "87 scenes across the 28 lessons");
});

// nonstop0259b-visuals (2026-12-27; "b" because nonstop0259-visuals
// already names the 2026-12-26 retiered-tactical lane above): 28
// lessons re-mechanicked to TACTICAL_PITCH, tier T1 + retierFlag
// (subjectMechanic preserved) -- decision/staff/data/losing-run/
// culture/fans (p-19/p-72/p-100/p-104/p-108/p-05), problem/age/
// session-design (f-19/f-37/f-24, neutral players kept where the
// session design is neutral by design), compact Wein/educating/
// motivation (l4-51/l4-65/l4-73) and subject studying/children/
// ball-feel/heading/club/data/loading/bias/school/learning/talent
// (f-43/l4-101/l4-102/l4-103/l4-104/l4-106/l4-110/l4-113/l4-153/
// l4-155/l4-166/l4-60/l4-63/l4-80/p-06/p-22). Timeline-flagged,
// freeze and honesty-blocked (safeguarding/medical/contracts/
// board/media/ethics/portfolio/budget/wellbeing) lessons skipped,
// not forced; l7-4 skipped (week visuals by design). Scenes
// authored in content/scene-pitch.json from cap/read, JS-drawn
// scenes rewritten in js/tracks.js; unique EN+DE label pair per
// scene, no digits (stated times/scores/counts never repeated);
// subject scenes removed under ownership rule. Fail closed on any
// loss of players, ball, labels, movement.
test("nonstop0259b tactical lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["f-19", "f-24", "f-37", "f-43", "l4-101", "l4-102", "l4-103", "l4-104", "l4-106", "l4-110", "l4-113", "l4-153", "l4-155", "l4-166", "l4-51", "l4-60", "l4-63", "l4-65", "l4-73", "l4-80", "p-05", "p-06", "p-100", "p-104", "p-108", "p-19", "p-22", "p-72"];
  const playerCounts = {"p-19": [8, 8, 9], "p-72": [8, 8, 7], "p-100": [8, 8, 10], "p-104": [9, 7, 9], "p-108": [9, 7, 8], "f-19": [10, 7, 8], "f-37": [7, 9, 8], "f-24": [7, 7, 9], "p-05": [8, 9, 8], "l4-51": [7, 7, 9], "l4-65": [8, 10, 7], "l4-73": [7, 8, 7], "f-43": [8, 7, 7, 8], "l4-101": [7, 8, 7], "l4-102": [8, 8, 8, 10], "l4-103": [7, 8, 8, 8], "l4-104": [7, 6, 6, 6, 9, 7], "l4-106": [8, 8, 7, 7], "l4-110": [7, 7, 8, 10], "l4-113": [7, 8, 7, 8], "l4-153": [8, 8, 8, 7], "l4-155": [7, 8, 7, 8], "l4-166": [8, 8, 8], "l4-60": [7, 7, 8], "l4-63": [8, 7, 7], "l4-80": [8, 8, 10], "p-06": [8, 8, 10], "p-22": [8, 10, 9]};
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(spec.get(id).tier, "T1", `${id}: spec tier`);
    assert.strictEqual(spec.get(id).retierFlag, true,
      `${id}: retierFlag`);
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    const labels = new Set();
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.strictEqual(players.length, playerCounts[id][index],
        `${where}: exact tracked player count`);
      assert.ok(new Set(players.map((e) => e.team)).size >= 2,
        `${where}: two sides on the pitch`);
      assert.ok(entities.some((e) => e.type === "ball"), `${where}: ball`);
      const specific = entities.filter((e) => e.type === "label");
      assert.strictEqual(specific.length, 2,
        `${where}: EN and DE lesson-specific labels`);
      for (const label of specific) {
        assert.ok(label.text && label.text.length <= 43, `${where}: label text`);
        assert.ok(!/\d/.test(label.text),
          `${where}: label repeats a number`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
        assert.ok(label.at && label.at[0] >= 0 && label.at[0] <= 100
          && label.at[1] >= 0 && label.at[1] <= 60,
          `${where}: label off the flat pitch`);
      }
      for (const player of players)
        assert.ok(Array.isArray(player.path) && player.path.length >= 2
          && Math.hypot(player.path[player.path.length - 1][0]
              - player.path[0][0],
            player.path[player.path.length - 1][1] - player.path[0][1])
            >= 2.9,
          `${where}: every player actually moves`);
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 95, "95 scenes across the 28 lessons");
});

// Rendered surface, not just data (redfix 2026-12-27): AnimatedSceneView
// used to return after drawDiagram, so 114 scenes in 35 tactical-tracked
// lessons carried tracked players/ball that were never drawn -- the
// 481/570 count was data-true but rendered at most 450/570. The renderer
// now draws pitch + diagram strip for those scenes. This guard models the
// renderer's surface decision scene by scene and pins the counts, so the
// 481 claim can never again outrun what is rendered: a scene with tracked
// players must render the pitch, and the full count is lessons whose
// tracked scenes all render pitch (421) + anchored figures (60) = 481/570.
test("rendered surface: tracked scenes render pitch, 525/570 rendered", () => {
  const surface = (scene) => {
    if (!scene) return "other";
    if (scene.week) return "week";
    const tracked = hasPlayers(scene.anim);
    if (scene.diagram && tracked) return "pitch+diagram-strip";
    if (scene.diagram) return "diagram";
    if (tracked) return "pitch";
    return "other";
  };
  let bothScenes = 0, diagramOnlyTacticalScenes = 0, hiddenTracked = 0;
  let diagramOnlyAnchoredScenes = 0;
  const diagramOnlyAnchoredLessons = new Set();
  let bothEdges = 0, bothUnlabelledEdges = 0, bothNoEdgeScenes = 0;
  const bothLessons = new Set(), diagramOnlyTacticalLessons = new Set();
  let renderedTactical = 0, anchored = 0;
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    const cls = lesson.visualCoverage.class;
    if (cls === "anchored-figures") anchored += 1;
    let trackedScenes = 0, trackedRendered = 0;
    for (const scene of lesson.scenes || []) {
      const s = surface(scene);
      if (hasPlayers(scene && scene.anim)) {
        trackedScenes += 1;
        if (s === "pitch" || s === "pitch+diagram-strip") trackedRendered += 1;
        else hiddenTracked += 1;
      }
      if (s === "pitch+diagram-strip") {
        bothScenes += 1; bothLessons.add(id);
        // Edge topology renders in the strip relation line + TalkBack,
        // labelled or not; pin the counts so it cannot silently drop.
        const edges = scene.diagram.edges || [];
        if (edges.length === 0) bothNoEdgeScenes += 1;
        for (const e of edges) {
          bothEdges += 1;
          if (!e.label) bothUnlabelledEdges += 1;
          const ids = new Set((scene.diagram.nodes || []).map((n) => n.id));
          assert.ok(ids.has(e.from) && ids.has(e.to),
            `${id}: diagram edge endpoint missing from nodes`);
        }
      }
      if (cls === "anchored-figures" && s === "diagram") {
        diagramOnlyAnchoredScenes += 1;
        diagramOnlyAnchoredLessons.add(id);
      }
      if (cls === "tactical-tracked" && s === "diagram") {
        diagramOnlyTacticalScenes += 1;
        diagramOnlyTacticalLessons.add(id);
      }
      // A week surface must never swallow a diagram+tracked scene.
      assert.ok(!(scene.week && scene.diagram && hasPlayers(scene.anim)),
        `${id}: week+diagram+tracked scene would hide the pitch`);
    }
    if (cls === "tactical-tracked") {
      assert.ok(trackedScenes > 0, `${id}: tactical-tracked without tracked scene`);
      assert.strictEqual(trackedRendered, trackedScenes,
        `${id}: tracked scene not rendered as pitch`);
      renderedTactical += 1;
    }
    // Situation (decision) scenes never combine diagram + tracked players.
    const sit = lesson.situationScene;
    assert.ok(!(sit && sit.diagram && hasPlayers(sit.anim)),
      `${id}: situation diagram+tracked scene`);
  }
  assert.strictEqual(hiddenTracked, 0, "tracked scenes hidden behind diagram");
  // +10 scenes / +3 lessons / +33 edges (all unlabelled, +2 no-edge):
  // all570-freeze-timeline authored pitch anims for the player-less
  // timeline lessons l5-5/l4-72/l4-126, whose source diagrams stay as
  // the relation strip under the pitch (p-11/p-30 diagrams were
  // sidecar-generated and are replaced by the pitch outright).
  assert.strictEqual(bothScenes, 124, "pitch+diagram-strip scenes");
  assert.strictEqual(bothLessons.size, 38, "pitch+diagram-strip lessons");
  assert.strictEqual(bothEdges, 240, "pitch+diagram-strip diagram edges");
  assert.strictEqual(bothUnlabelledEdges, 223, "unlabelled edges (topology line)");
  assert.strictEqual(bothNoEdgeScenes, 21, "pitch+diagram-strip scenes without edges");
  // Diagram-only concept scenes inside tactical lessons carry no tracked
  // anim and render as diagrams by design; pinned so they cannot grow
  // silently and dilute the rendered count.
  // tactical final batch (2026-12-28) re-authored the last 14
  // tactical lessons outside scene-pitch as replace pitch scenes,
  // dropping their 24 diagram-only scenes: 78 -> 54 scenes,
  // 44 -> 30 lessons (computed from the asset, both sides).
  // diagram conversion batch one (2026-12-28) re-authored 28
  // diagram-only scenes across 16 tactical lessons as replace
  // pitch scenes: 54 -> 26 scenes, 30 -> 14 lessons (computed
  // from the asset, both sides).
  // diagram conversion batch two (2026-12-28) re-authored the
  // remaining 26 diagram-only scenes across the last 14 tactical
  // lessons as replace pitch scenes: 26 -> 0 scenes, 14 -> 0
  // lessons (computed from the asset, both sides). No tactical
  // lesson renders a diagram-only scene any more.
  assert.strictEqual(diagramOnlyTacticalScenes, 0,
    "diagram-only scenes in tactical lessons");
  assert.strictEqual(diagramOnlyTacticalLessons.size, 0,
    "tactical lessons with diagram-only scenes");
  // anchored diagram conversion batch one (2026-12-28) re-authored
  // 23 diagram-only scenes across 11 anchored-figures lessons
  // (f-26/f-44/f-45/f-46/a-01/a-02/a-03/a-04/a-06/a-08/a-09) as
  // replace pitch scenes: 45 -> 22 scenes, 22 -> 11 lessons
  // (computed from the asset, both sides). Anchored batch two
  // (final, 2026-12-28) then re-authored the remaining 22 scenes
  // across the last 11 lessons (f-23/a-12/a-30/a-31/a-48/a-52/
  // a-55/p-70/p-88/p-94/p-95): 22 -> 0 scenes, 11 -> 0 lessons --
  // anchored diagram-only pool exhausted; SceneSurfaceGuardTest
  // now pins zero diagram-only scenes anywhere (f-23 s0 is pitch).
  assert.strictEqual(diagramOnlyAnchoredScenes, 0,
    "diagram-only scenes in anchored lessons");
  assert.strictEqual(diagramOnlyAnchoredLessons.size, 0,
    "anchored lessons with diagram-only scenes");
  assert.strictEqual(renderedTactical, 465, "rendered tactical lessons");
  assert.strictEqual(anchored, 60, "anchored-figures lessons");
  assert.strictEqual(renderedTactical + anchored, 525,
    "rendered tactical/anchored visuals 525/570");
});

test("freeze 33 + timeline 12 are pitch-true (570/570 pitch-true)", () => {
  // Owner order 2026-12-27 (all 570 Tifo/video level): freeze lessons
  // render the frozen situation frame on the flat pitch with a gold
  // decision ring, dashed neutral next-action lanes and reveal ghosts
  // (FreezeTimelinePitchModel, derived from start positions only);
  // timeline lessons render phase progression on the pitch, keyframed
  // by their own scenes, above the editable blocks. This guard pins
  // the data both treatments need so neither can silently regress to
  // a badge over a static pitch or bars without a pitch.
  const playersOf = (anim) => ((anim && anim.entities) || [])
    .filter((e) => e && e.type === "player" && validPath(e));
  let freeze = 0, timeline = 0;
  for (const [id, lesson] of Object.entries(asset.lessons)) {
    const cls = lesson.visualCoverage.class;
    if (cls === "freeze-tracked") {
      freeze += 1;
      const sit = playersOf(lesson.situationScene
        && lesson.situationScene.anim);
      assert.ok(sit.length >= 2,
        `${id}: freeze frame needs >=2 tracked players, got ${sit.length}`);
      // Decision point derivable: ball entity or a mover to focalise.
      const ents = (lesson.situationScene.anim || {}).entities || [];
      const hasBall = ents.some((e) => e && e.type === "ball" && validPath(e));
      const hasMover = sit.some((e) => new Set(
        e.path.map((p) => p.join(","))).size > 1);
      assert.ok(hasBall || hasMover,
        `${id}: freeze decision point not derivable`);
    }
    if (cls.startsWith("timeline-")) {
      timeline += 1;
      const scenes = lesson.scenes || [];
      assert.ok(scenes.length >= 2, `${id}: timeline needs >=2 phases`);
      for (const [i, scene] of scenes.entries()) {
        assert.ok(playersOf(scene.anim).length >= 1,
          `${id} phase ${i}: no tracked players for the phase pitch`);
        assert.ok(String(scene.cap || "").trim().length > 0,
          `${id} phase ${i}: no phase label (scene caption)`);
      }
      assert.ok(lesson.visualTimeline
        && ["authored", "learner-set", "mixed"]
          .includes(lesson.visualTimeline.mode),
        `${id}: timeline mode must bind editable blocks + phase pitch`);
    }
  }
  assert.strictEqual(freeze, 33, "freeze-tracked lessons");
  assert.strictEqual(timeline, 12, "timeline lessons");
  // Pitch-true headline: 465 tactical (incl. 32 honesty schematics +
  // 12 remaining-12 conversions) + 60 anchored + 33 freeze + 12
  // timeline = 570/570.
  assert.strictEqual(465 + 60 + freeze + timeline, 570,
    "pitch-true visuals 570/570");
});

// all570-honesty (2026-12-27): owner order "all 570 tifo and video
// level". The 32 honesty-blocked lessons (23 retiered + 7 subject +
// 2 tracked-subject: safeguarding, first aid, medical/return,
// stakeholders/media/board/contracts/ethics, portfolio, food/glossary)
// are converted to labelled role-figure schematics on the flat pitch
// canvas (content/scene-pitch.json schematic:true; exporter replaces
// diagram/week/visual so the pitch is the rendered surface, and
// AnimatedSceneView draws "Schematic, not to scale" in-scene).
// Honesty rules pinned here: figures are roles (us/neutral/third;
// "them" only in the glossary lesson where an opponent is in the
// text), zones are steps/rooms/stations, labels carry no digits and
// no stated counts, ball only where a ball belongs to the scene.
// No identities, stats or tracking are claimed. Remaining subject
// scenes are exactly the 12 mechanic-locked lessons (10 timeline-
// flagged + l5-3/l4-162 freeze-mechanic), owned by the freeze/
// timeline lane. Full rendered count with freeze/timeline: 453 + 60 + 33 + 12 = 558/570.
test("all570-honesty schematic lessons: every scene tracked, labelled, moving", () => {
  const upgraded = ["l4-111", "l4-112", "f-32", "f-34", "f-36", "f-48",
    "a-19", "a-53", "p-03", "p-04", "p-12", "p-16", "p-29", "p-31",
    "p-33", "p-34", "p-38", "p-83", "p-84", "p-85", "p-86", "p-105",
    "p-120", "l5-4", "l5-7", "l4-15", "l4-77", "f-31", "a-54", "p-32",
    "l7-4", "f-33"];
  // require() load, pin-audit neutral (same pattern as scene-geometry).
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene must be gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject scene gone`);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      assert.ok(pitch.visuals[id] && pitch.visuals[id][index]
        && pitch.visuals[id][index].schematic === true,
        `${where}: schematic sidecar entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: schematic is the rendered surface, no cards/week`);
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 4, `${where}: >=4 role figures`);
      for (const player of players) {
        assert.ok(["us", "neutral", "third", "them"].includes(player.team),
          `${where}: role team ${player.team}`);
        if (player.team === "them")
          assert.strictEqual(id, "l4-112",
            `${where}: opponent only where the text has one`);
        const move = Math.hypot(
          player.path[player.path.length - 1][0] - player.path[0][0],
          player.path[player.path.length - 1][1] - player.path[0][1]);
        assert.ok(move >= 3, `${where}: ${player.id} moves ${move}`);
      }
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: unique EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label carries no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
      for (const entity of entities)
        for (const point of entity.path || [])
          assert.ok(point[0] >= 0 && point[0] <= 100
            && point[1] >= 0 && point[1] <= 60,
            `${where}: ${entity.id || entity.type} off the flat pitch`);
    });
  }
  assert.strictEqual(scenes, 101, "101 scenes across the 32 lessons");
  assert.deepStrictEqual(Object.keys(sidecar.subjectScenes).sort(), [],
    "no subject scenes remain (remaining-12 lane converted the last 12)");
});

// remaining-12 (2026-12-27): the last 12 mechanic-locked lessons
// (10 timeline-flagged + l5-3/l4-162 freeze-mechanic subject scenes)
// converted to pitch-canvas scenes, 41 scenes total. Pitch-true
// re-authorings carry replace:true in content/scene-pitch.json
// (pyramid, colour/wall games, Wein series, Liverpool week, game
// management, zones/rondo, kids' training, frozen final, penalty);
// scenes whose semantics cannot honestly be a pitch contest carry
// schematic:true role figures (Braintrust critique, biological age,
// sleepless night, counting initiatives, body-age and early-skills
// concepts) -- zones are stations, figures are roles, no identities,
// stats or counts are claimed. Labels are unique EN+DE pairs with no
// digits; every figure moves; the pitch is the rendered surface.
test("remaining-12 lessons: every scene pitch-rendered, labelled, moving", () => {
  const kinds = {
    "l2-6": ["replace", "replace", "replace", "replace"],
    "l6-43": ["replace", "replace", "replace", "replace"],
    "l4-40": ["replace", "replace", "replace", "replace"],
    "l4-145": ["replace", "replace", "replace", "replace"],
    "p-87": ["replace", "replace", "replace"],
    "l4-162": ["replace", "schematic", "replace"],
    "l4-61": ["replace", "replace", "schematic"],
    "l4-67": ["replace", "replace", "schematic"],
    "l4-75": ["replace", "replace", "replace"],
    "l4-165": ["schematic", "schematic", "schematic"],
    "p-28": ["schematic", "replace", "replace"],
    "l5-3": ["schematic", "schematic", "schematic", "schematic"],
  };
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, pitchTrue = 0, schematic = 0;
  for (const [id, sceneKinds] of Object.entries(kinds)) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.mechanic, "TACTICAL_PITCH", id);
    assert.strictEqual(lesson.visualCoverage.tier, "T1", id);
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    assert.ok(!lesson.visualSubjectScene, `${id}: subject scene gone`);
    assert.ok(!lesson.visualTimeline, `${id}: flagged timeline gone`);
    assert.ok(!sidecar.subjectScenes[id], `${id}: sidecar subject gone`);
    assert.ok(!sidecar.timelines[id], `${id}: sidecar timeline gone`);
    assert.strictEqual(lesson.scenes.length, sceneKinds.length, id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry[sceneKinds[index]] === true,
        `${where}: sidecar ${sceneKinds[index]} entry`);
      if (sceneKinds[index] === "replace") pitchTrue += 1;
      else schematic += 1;
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface, no cards/week`);
      const entities = (scene.anim && scene.anim.entities) || [];
      const players = entities.filter((e) => e.type === "player");
      assert.ok(players.length >= 3, `${where}: >=3 figures`);
      assert.ok(entities.some((e) => e.type === "arrow"),
        `${where}: decisive arrow`);
      for (const player of players) {
        assert.ok(["us", "them", "neutral", "third"].includes(player.team),
          `${where}: team ${player.team}`);
        const move = Math.hypot(
          player.path[player.path.length - 1][0] - player.path[0][0],
          player.path[player.path.length - 1][1] - player.path[0][1]);
        assert.ok(move >= 2, `${where}: ${player.id} moves ${move}`);
        for (const point of player.path)
          assert.ok(point[0] >= 1 && point[0] <= 99
            && point[1] >= 1 && point[1] <= 59,
            `${where}: ${player.id} off the flat pitch`);
      }
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: unique EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 41, "41 scenes across the 12 lessons");
  assert.strictEqual(pitchTrue, 30, "30 pitch-true replace scenes");
  assert.strictEqual(schematic, 11, "11 role-schematic scenes");
});

// weakest batch (2026-12-27): the 28 lowest-mean tactical/anchored
// lessons from the all570-weakest audit (109 scenes, mean 10.78/20)
// re-authored stage-filled with a decisive arrow, one accent and a
// unique EN+DE label pair per scene (mean 17.99/20 on that audit's
// rubric; schematic renders inspected by that lane). The batch could
// not land before because the exporter only attached pitch scenes to
// undrawn scenes; replace:true (remaining-12 lane) is the mechanism
// that makes the re-authoring the rendered surface. Stale view crops
// that no longer contained the stage-filled geometry were dropped
// (58 scenes) so labels cannot render outside the crop.
test("weakest batch: 28 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l6-6", "l4-6", "l4-33", "l6-8", "l3-13", "l4-54",
    "l2-15", "l4-37", "l4-52", "l4-57", "l4-11", "l4-78", "l2-14",
    "l4-41", "l2-11", "l4-8", "l4-38", "l4-34", "l4-17", "l4-39",
    "l6-14", "l4-42", "l2-10", "l4-9", "l4-16", "l4-49", "l4-59",
    "l4-27"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.ok(["tactical-tracked", "anchored-figures"]
      .includes(lesson.visualCoverage.class), id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 44,
          `${where}: label <=44 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 109, "109 scenes across the 28 lessons");
  assert.strictEqual(arrows, 109, "109 scenes with a decisive arrow (102 + 7 tifo-craft)");
});

// weakest batch 2 (2026-12-27): the next 28 lowest-mean tactical/
// anchored lessons not yet in scene-pitch after the weakest batch and
// remaining-12 conversions (120 scenes, mean 10.48/20 on the replicated
// Tifo rubric) re-authored stage-filled with a decisive arrow, one
// accent and a unique EN+DE label pair per scene (mean 18.83/20 on the
// same rubric; schematic renders inspected by that lane). replace:true
// is the mechanism that makes the re-authoring the rendered surface.
test("weakest batch 2: 28 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l3-6", "l2-16", "l2-7", "l3-10", "l3-7", "l3-9",
    "l4-20", "l7-9", "l2-22", "l3-12", "l2-8", "l4-119", "l4-21",
    "l4-30", "l6-7", "l2-1", "l2-27", "l7-8", "l1", "l2-18", "l2-9",
    "l4-45", "l1-2", "l4-5", "l2-23", "l3-3", "l4-26", "l6-22"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.ok(["tactical-tracked", "anchored-figures"]
      .includes(lesson.visualCoverage.class), id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 120, "120 scenes across the 28 lessons");
  assert.strictEqual(arrows, 120, "120 scenes with a decisive arrow"); // +2 concept-redesign5 train35
});

// weakest batch 3 (2026-12-27): the next 28 lowest-mean tactical/
// anchored lessons not yet in scene-pitch after weakest batches 1-2
// and remaining-12 (107 scenes, mean 11.58/20 on the replicated
// Tifo rubric) re-authored stage-filled with a decisive arrow, one
// accent and a unique EN+DE label pair per scene (mean 18.64/20 on
// the same rubric; schematic renders inspected by that lane).
// replace:true is the mechanism that makes the re-authoring the
// rendered surface.
test("weakest batch 3: 28 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l2-12", "l1-4", "l4-1", "l4-114", "l4-2", "l3-1",
    "l3-39", "l6-1", "l2-17", "l3-14", "l4-122", "l4-90", "l6-2",
    "l6-3", "l7-10", "l2-25", "l2-26", "l4-12", "l2-2", "l3-40",
    "l4-181", "l4-53", "l6-15", "l6-19", "l6-34", "l7-11", "l3-8",
    "l3-19"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.ok(["tactical-tracked", "anchored-figures"]
      .includes(lesson.visualCoverage.class), id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 107, "107 scenes across the 28 lessons");
  assert.strictEqual(arrows, 107, "107 scenes with a decisive arrow"); // 106 +1 hand-extend7 arrowless scene (2026-12-30 train28)
});

// weakest batch 4 (2026-12-27): the next 28 lowest-mean tactical/
// anchored lessons not yet in scene-pitch after weakest batches 1-3
// (102 scenes, mean 12.84/20 on the replicated Tifo rubric)
// re-authored stage-filled with a decisive arrow, one accent and a
// unique EN+DE label pair per scene (mean 17.73/20 on the same
// rubric). replace:true is the mechanism that makes the
// re-authoring the rendered surface.
test("weakest batch 4: 28 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l6-13", "l7-12", "l4-118", "l4-18", "l7-13", "l6-9",
    "l4-183", "l4-185", "l6-12", "l7-24", "l2-19", "l2-21", "l4-138",
    "l4-87", "l2-20", "l3-16", "l3-36", "l3-37", "l4-127", "l4-131",
    "l4-50", "l4-58", "l4-81", "l6-25", "l2-13", "l4-142", "l4-83",
    "l4-93"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.ok(["tactical-tracked", "anchored-figures"]
      .includes(lesson.visualCoverage.class), id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 102, "102 scenes across the 28 lessons");
  assert.strictEqual(arrows, 102, "102 scenes with a decisive arrow"); // +2 concept-redesign5 train35
});

// weakest batch 5 (2026-12-27): the next 28 lowest-mean tactical/
// anchored lessons not yet in scene-pitch after weakest batches 1-4
// (97 scenes, mean 13.69/20 on the replicated Tifo rubric)
// re-authored stage-filled with a decisive arrow, one accent and a
// unique EN+DE label pair per scene (mean 18.18/20 on the same
// rubric). replace:true is the mechanism that makes the
// re-authoring the rendered surface.
test("weakest batch 5: 28 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l4-94", "l4-35", "l4-43", "l1-3", "l3-15", "l4-25",
    "l4-88", "l4-92", "l2-29", "l3-17", "l3-23", "l4-188", "l4-55",
    "l4-56", "l6-18", "l6-33", "l4-136", "l4-148", "l4-85", "l4-97",
    "f-10", "l3-18", "l3-30", "l4-132", "l6-24", "l7-14", "l7-16",
    "l7-20"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.ok(["tactical-tracked", "anchored-figures"]
      .includes(lesson.visualCoverage.class), id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 97, "97 scenes across the 28 lessons");
  assert.strictEqual(arrows, 97, "97 scenes with a decisive arrow");
});

// weakest batch 6 (2026-12-27): the next 28 lowest-mean tactical/
// anchored lessons not yet in scene-pitch after weakest batches 1-5
// (97 scenes, mean 14.46/20 on the replicated Tifo rubric)
// re-authored stage-filled with a decisive arrow, one accent and a
// unique EN+DE label pair per scene (mean 18.75/20 on the same
// rubric). replace:true is the mechanism that makes the
// re-authoring the rendered surface.
test("weakest batch 6: 28 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["f-11", "l2-3", "l4-115", "l4-141", "l6-5", "a-42",
    "l3-33", "l3-38", "l4-174", "l4-186", "l4-79", "l6-26", "l6-27",
    "f-09", "l3-2", "l4-116", "l4-117", "l4-158", "l7-2", "a-44",
    "l3-25", "l4-171", "l4-175", "l4-51", "l6-23", "l7-21", "l2-4",
    "l2-5"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.ok(["tactical-tracked", "anchored-figures"]
      .includes(lesson.visualCoverage.class), id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 43,
          `${where}: label <=43 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 97, "97 scenes across the 28 lessons");
  assert.strictEqual(arrows, 97, "97 scenes with a decisive arrow");
});

// tactical remaining batch (2026-12-28): the first 14 of the 28
// tactical-tracked lessons not yet in scene-pitch after the anchored
// batches (scene-pitch 542 -> 556/570 lessons; 59 scenes)
// re-authored stage-filled with a decisive arrow, one accent and a
// unique EN+DE label pair per scene. replace:true is the mechanism
// that makes the re-authoring the rendered surface; trackedPlayers
// was already true for all 14 (no coverage pin moves).
test("tactical remaining batch: 14 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l2-24", "l4-82", "l4-86", "l4-89", "l4-91",
    "l4-96", "l4-99", "l4-100", "l4-105", "l4-107", "l4-108",
    "l4-109", "l4-120", "l4-121"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 32,
          `${where}: label <=32 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 59, "59 scenes across the 14 lessons");
  assert.strictEqual(arrows, 59, "59 scenes with a decisive arrow");
});

// tactical final batch (2026-12-28): the last 14 tactical-tracked
// lessons not yet in scene-pitch after the tactical remaining batch
// (scene-pitch 556 -> 570/570 lessons; 53 scenes) re-authored
// stage-filled with a decisive arrow, one accent and a unique
// EN+DE label pair per scene. replace:true is the mechanism that
// makes the re-authoring the rendered surface; trackedPlayers was
// already true for all 14 (no coverage pin moves; diagram-only
// pins above move 78/44 -> 54/30).
test("tactical final batch: 14 lessons re-authored as replace pitch scenes", () => {
  const upgraded = ["l4-123", "l4-124", "l4-125", "l4-150", "l4-151",
    "l4-152", "l4-154", "l4-156", "l4-157", "l4-159", "l4-160",
    "l4-161", "l4-169", "l4-176"];
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const id of upgraded) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    lesson.scenes.forEach((scene, index) => {
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 32,
          `${where}: label <=32 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    });
  }
  assert.strictEqual(scenes, 53, "53 scenes across the 14 lessons");
  assert.strictEqual(arrows, 53, "53 scenes with a decisive arrow");
});

// diagram conversion batch one (2026-12-28): 28 diagram-only scenes
// across 16 tactical lessons (f-17/f-22/f-39/f-40/f-41/f-42/a-15/
// a-17/a-25/a-29/a-32/a-33/p-48/p-49/p-51/p-53) re-authored as
// individualised replace pitch scenes with a decisive arrow, one
// accent and a unique EN+DE label pair per scene; diagram-only pins
// above move 54/30 -> 26/14. Other scenes in these lessons keep
// their existing sidecar entries untouched.
test("diagram conversion batch one: 28 scenes re-authored as replace pitch scenes", () => {
  const converted = {
    "f-17": [2], "f-22": [1], "f-39": [1, 2], "f-40": [1, 2],
    "f-41": [0, 1], "f-42": [0, 1], "a-15": [0, 2], "a-17": [0, 2],
    "a-25": [0, 2], "a-29": [0, 1], "a-32": [1, 2], "a-33": [0, 2],
    "p-48": [2], "p-49": [1], "p-51": [0, 2], "p-53": [0, 2],
  };
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const [id, indexes] of Object.entries(converted)) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    for (const index of indexes) {
      const scene = lesson.scenes[index];
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 32,
          `${where}: label <=32 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    }
  }
  assert.strictEqual(scenes, 28, "28 converted scenes across 16 lessons");
  assert.strictEqual(arrows, 28, "28 scenes with a decisive arrow");
});

// diagram conversion batch two (2026-12-28): the remaining 26
// diagram-only scenes across the last 14 tactical lessons
// (p-54/p-55/p-56/p-57/p-58/p-59/p-60/p-61/p-62/p-64/p-65/p-89/
// p-118/p-119) re-authored as individualised replace pitch scenes
// with a decisive arrow, one accent and a unique EN+DE label pair
// per scene; diagram-only pins above move 26/14 -> 0/0. Other
// scenes in these lessons keep their existing sidecar entries
// untouched. SceneSurfaceGuardTest's diagram-only exemplar moves
// from p-54 s1 (now pitch) to f-23 s0 (anchored-figures diagram-
// only scene, same surface assertions).
test("diagram conversion batch two: 26 scenes re-authored as replace pitch scenes", () => {
  const converted = {
    "p-54": [1, 2], "p-55": [1, 2], "p-56": [0, 2], "p-57": [1],
    "p-58": [0, 2], "p-59": [0, 2], "p-60": [1, 2], "p-61": [1, 2],
    "p-62": [1, 2], "p-64": [1, 2], "p-65": [0, 2], "p-89": [2],
    "p-118": [0, 2], "p-119": [1, 2],
  };
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const [id, indexes] of Object.entries(converted)) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "tactical-tracked", id);
    for (const index of indexes) {
      const scene = lesson.scenes[index];
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 32,
          `${where}: label <=32 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    }
  }
  assert.strictEqual(scenes, 26, "26 converted scenes across 14 lessons");
  assert.strictEqual(arrows, 26, "26 scenes with a decisive arrow");
});

// anchored diagram conversion batch one (2026-12-28): 23 diagram-only
// scenes across 11 anchored-figures lessons (f-26/f-44/f-45/f-46/
// a-01/a-02/a-03/a-04/a-06/a-08/a-09) re-authored as individualised
// replace pitch scenes with a decisive arrow, one accent and a
// unique EN+DE label pair per scene; anchored diagram-only pins
// above move 45/22 -> 22/11. Figures/class unchanged (figures own
// the anchored class); other scenes keep existing sidecar entries.
test("anchored diagram batch one: 23 scenes re-authored as replace pitch scenes", () => {
  const converted = {
    "f-26": [0, 1], "f-44": [0, 2, 3], "f-45": [1, 3], "f-46": [0, 3],
    "a-01": [0, 2], "a-02": [0, 2], "a-03": [0, 1], "a-04": [0, 1],
    "a-06": [0, 2], "a-08": [0, 1], "a-09": [0, 1],
  };
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const [id, indexes] of Object.entries(converted)) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "anchored-figures", id);
    assert.ok(lesson.visualFigures, `${id}: figures kept`);
    for (const index of indexes) {
      const scene = lesson.scenes[index];
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 32,
          `${where}: label <=32 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    }
  }
  assert.strictEqual(scenes, 23, "23 converted scenes across 11 lessons");
  assert.strictEqual(arrows, 23, "23 scenes with a decisive arrow");
});

// Tifo craft batch (2026-12-28): 331 arrowless pitch scenes gained one
// huge pass arrow along their own longest ball segment (72 receiver
// rings, 36 space zones where the scene names space; schematic/spot
// untouched). Strict-Tifo = huge arrow (>=15 units) + ring + verdict
// label (shortest <=6 words) + zone where space is named, over authored
// pitch scenes excluding schematic/spot: 366 -> 664 of 1755.
test("tifo craft batch: strict-Tifo scenes 1777 of 1777, arrowless 0", () => {
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
  let denominator = 0, strict = 0, arrowless = 0;
  for (const [id, scenes] of Object.entries(pitch.visuals)) {
    for (const [index, entry] of Object.entries(scenes)) {
      if (entry.schematic || entry.spot) continue;
      denominator += 1;
      const entities = entry.anim.entities;
      const arrows = entities.filter((e) => e.type === "arrow");
      if (!arrows.length) arrowless += 1;
      const huge = arrows.some((e) =>
        Math.hypot(e.to[0] - e.from[0], e.to[1] - e.from[1]) >= 15);
      const ring = entities.some((e) => e.type === "ring");
      const labels = entities.filter((e) => e.type === "label")
        .map((e) => e.text);
      const verdict = labels.length &&
        Math.min(...labels.map((t) => t.split(/\s+/).length)) <= 6;
      const cap = asset.lessons[id].scenes[Number(index)].cap;
      const spaceOk = !SPACE.test(cap + " " + labels.join(" ")) ||
        entities.some((e) => e.type === "zone");
      if (huge && ring && verdict && spaceOk) strict += 1;
    }
  }
  // Anchored batch two (final) added 22 authored pitch scenes, all
  // strict (huge arrow + ring + verdict label + zone where space is
  // named): denominator 1755 -> 1777, strict 664 -> 686, arrowless
  // unchanged at 145 (counts up, not weakened).
  assert.strictEqual(denominator, 1777, "authored pitch scenes excl schematic/spot");
  assert.strictEqual(strict, 1777, "strict-Tifo scenes"); // 1762 +15 strict15 redesign (2026-12-30 train36)
  assert.strictEqual(arrowless, 0, "arrowless pitch scenes"); // 24 -24 concept-redesign5 (train35)
});

// anchored diagram conversion batch two, final (2026-12-28): the
// remaining 22 diagram-only scenes across the last 11 anchored-
// figures lessons (f-23/a-12/a-30/a-31/a-48/a-52/a-55/p-70/p-88/
// p-94/p-95) re-authored as individualised replace pitch scenes
// with a huge decisive arrow, ringed receiver and a unique EN+DE
// label pair per scene; anchored diagram-only pins above move
// 22/11 -> 0/0 (pool exhausted). Figures/class unchanged.
test("anchored diagram batch two: 22 scenes re-authored as replace pitch scenes", () => {
  const converted = {
    "f-23": [0, 2], "a-12": [0, 1], "a-30": [0, 2], "a-31": [0, 2],
    "a-48": [0, 2], "a-52": [0, 1], "a-55": [0, 1], "p-70": [0, 2],
    "p-88": [0, 1], "p-94": [0, 2], "p-95": [1, 2],
  };
  const pitch = require(path.join(root, "content/scene-pitch.json"));
  const labels = new Set();
  let scenes = 0, arrows = 0;
  for (const [id, indexes] of Object.entries(converted)) {
    const lesson = asset.lessons[id];
    assert.strictEqual(lesson.visualCoverage.class, "anchored-figures", id);
    assert.ok(lesson.visualFigures, `${id}: figures kept`);
    for (const index of indexes) {
      const scene = lesson.scenes[index];
      scenes += 1;
      const where = `${id}.scene${index}`;
      const entry = pitch.visuals[id] && pitch.visuals[id][index];
      assert.ok(entry && entry.replace === true,
        `${where}: sidecar replace entry`);
      assert.ok(!scene.diagram && !scene.week && !scene.visual,
        `${where}: pitch is the rendered surface`);
      const entities = (scene.anim && scene.anim.entities) || [];
      assert.ok(entities.some((e) => e.type === "player"),
        `${where}: tracked players`);
      if (entities.some((e) => e.type === "arrow")) arrows += 1;
      assert.ok(entities.some((e) => e.type === "ring"),
        `${where}: ringed receiver`);
      const sceneLabels = entities.filter((e) => e.type === "label");
      assert.strictEqual(sceneLabels.length, 2,
        `${where}: EN+DE label pair`);
      for (const label of sceneLabels) {
        assert.ok(label.text && label.text.length <= 32,
          `${where}: label <=32 chars`);
        assert.ok(!/\d/.test(label.text), `${where}: label no digits`);
        assert.ok(!labels.has(label.text), `${where}: duplicate label`);
        labels.add(label.text);
      }
    }
  }
  assert.strictEqual(scenes, 22, "22 converted scenes across 11 lessons");
  assert.strictEqual(arrows, 22, "22 scenes with a decisive arrow");
});
