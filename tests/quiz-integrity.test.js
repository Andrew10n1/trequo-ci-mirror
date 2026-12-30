"use strict";
// All-tracks quiz integrity pins (2026-12-20 claims/quiz audit).
// Regression target: t11/t12 authored correct positions were a pure
// ABCD rotation in 175/175 lessons, and no runtime shuffle exists in the
// lesson quiz paths, so answers 2-4 were predictable after answer 1.
const test = require("node:test");
const assert = require("node:assert/strict");
const { loadMergedCurriculum } = require("../tools/check-content-quality");

const { tracks, lessons } = loadMergedCurriculum();
const ROTATIONS = new Set(["ABCD", "BCDA", "CDAB", "DABC"]);

test("every lesson quiz is structurally sound", () => {
  let questions = 0;
  for (const track of tracks) {
    for (const entry of track.lessons) {
      const quiz = lessons[entry.id]?.quiz || [];
      assert.ok(quiz.length >= 4, `${entry.id}: quiz has ${quiz.length} questions`);
      for (const [index, q] of quiz.entries()) {
        questions++;
        assert.ok(q.q?.trim(), `${entry.id} q${index}: empty stem`);
        assert.equal(q.opts?.length, 4, `${entry.id} q${index}: opts != 4`);
        assert.ok(q.opts.every((o) => o?.trim()), `${entry.id} q${index}: empty option`);
        assert.equal(new Set(q.opts.map((o) => o.trim().toLowerCase())).size, 4,
          `${entry.id} q${index}: duplicate options`);
        assert.ok(Number.isInteger(q.correct) && q.correct >= 0 && q.correct < 4,
          `${entry.id} q${index}: correct out of range`);
        assert.ok(q.why?.trim(), `${entry.id} q${index}: empty why`);
      }
    }
  }
  assert.equal(questions, 2440);
});

test("explanations: none under 11 words, thin (<15) ratchet", () => {
  // 2026-12-25: 182/2440 explanations were <15 words, thinnest 3 words.
  // The 46 under 11 words were thickened from their source lessons
  // (182 -> 136 thin, minimum 11). Ratchet: floor and ceiling only move
  // down/up by thickening more, never by re-thinning.
  let thin = 0;
  const underFloor = [];
  for (const track of tracks) {
    for (const entry of track.lessons) {
      for (const [index, q] of (lessons[entry.id]?.quiz || []).entries()) {
        const words = q.why.trim().split(/\s+/).length;
        if (words < 15) thin++;
        if (words < 11) underFloor.push(`${entry.id} q${index}: ${words} words`);
      }
    }
  }
  assert.deepEqual(underFloor, []);
  assert.ok(thin <= 136, `${thin}/2440 explanations under 15 words (ratchet 136)`);
});

test("correct positions are not a per-lesson rotation", () => {
  let rotations = 0;
  let fourQuestionLessons = 0;
  for (const track of tracks) {
    for (const entry of track.lessons) {
      const quiz = lessons[entry.id]?.quiz || [];
      if (quiz.length !== 4) continue;
      fourQuestionLessons++;
      const pattern = quiz.map((q) => "ABCD"[q.correct]).join("");
      if (ROTATIONS.has(pattern)) rotations++;
    }
  }
  // Chance alone gives ~4/256 of lessons; the pre-fix corpus had 175/175
  // in t11+t12 (207/412 overall). Other tracks carry some templated
  // rotation (~9% overall after the t11/t12 shuffle). Forbid construction
  // at track scale, allow the templated residue.
  assert.ok(rotations <= Math.ceil(fourQuestionLessons * 0.10),
    `${rotations}/${fourQuestionLessons} lessons use a pure ABCD rotation`);
  for (const track of tracks) {
    const four = track.lessons.filter((e) => (lessons[e.id]?.quiz || []).length === 4);
    if (four.length < 20) continue;
    const trackRotations = four.filter((e) =>
      ROTATIONS.has(lessons[e.id].quiz.map((q) => "ABCD"[q.correct]).join(""))).length;
    assert.ok(trackRotations <= four.length * 0.25,
      `${track.id}: ${trackRotations}/${four.length} rotation lessons`);
  }
});

test("answer positions stay balanced overall and per large track", () => {
  for (const track of tracks) {
    const counts = [0, 0, 0, 0];
    for (const entry of track.lessons) {
      for (const q of lessons[entry.id]?.quiz || []) counts[q.correct]++;
    }
    const total = counts.reduce((a, b) => a + b, 0);
    if (total < 100) continue;
    for (const [index, count] of counts.entries()) {
      const pct = (100 * count) / total;
      assert.ok(pct >= 15 && pct <= 35,
        `${track.id} position ${"ABCD"[index]} is ${pct.toFixed(1)}% of ${total}`);
    }
  }
});

test("track entry names match lesson titles", () => {
  for (const track of tracks) {
    for (const entry of track.lessons) {
      assert.equal(entry.name, lessons[entry.id]?.title,
        `${entry.id}: track name "${entry.name}" != lesson title`);
    }
  }
});

test("option length is not a usable cue (ratchet)", () => {
  // Measured 2026-12-25 on fe60bc20 (2,440 items): picking the first
  // shortest option was correct 612 times (25.1%, above the 25% chance
  // rate) and picking the first longest only 197 times (8.1%) — the
  // correct option was the terse principle, distractors were padded.
  // 37 items had the correct option at least 25 characters shorter
  // than every distractor; those 37 correct options were expanded
  // with their concrete consequence (distractors untouched), giving
  // 584 / 209 / 0. This is a ratchet, not a claim of balance: the
  // shortest ceiling and the 25-char gap list may only shrink and
  // the longest floor may only rise, toward ~610 (25%) each, as
  // further slices rebalance. Never loosen these numbers to pass.
  let firstShortest = 0;
  let firstLongest = 0;
  const extremeGap = [];
  for (const track of tracks) {
    for (const entry of track.lessons) {
      for (const [index, q] of (lessons[entry.id]?.quiz || []).entries()) {
        const lens = q.opts.map((o) => o.trim().length);
        if (lens.indexOf(Math.min(...lens)) === q.correct) firstShortest++;
        if (lens.indexOf(Math.max(...lens)) === q.correct) firstLongest++;
        const shortestDistractor = Math.min(
          ...lens.filter((_, i) => i !== q.correct));
        if (shortestDistractor - lens[q.correct] >= 25) {
          extremeGap.push(`${entry.id} q${index}`);
        }
      }
    }
  }
  assert.deepEqual(extremeGap, [],
    "correct option >=25 chars shorter than every distractor");
  assert.ok(firstShortest <= 584,
    `pick-first-shortest correct ${firstShortest}/2440 (ratchet 584)`);
  assert.ok(firstLongest >= 209,
    `pick-first-longest correct ${firstLongest}/2440 (ratchet 209)`);
});
