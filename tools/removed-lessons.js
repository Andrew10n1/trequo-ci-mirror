// Lessons removed from the 233-lesson input set by owner decision. Generators drop these ids (and any
// prerequisite pointing at them) so a re-run from the original inputs cannot bring them back.
// f-38 "Die Jüngsten coachen (U8–U10)": removed 2026-12-17 (age-specific lesson; also archived in
// content/removed-lessons-archive.json).
const REMOVED = ["f-38"];
const TOTAL_INPUT = 233;
module.exports = { REMOVED, TOTAL_INPUT, EXPECTED: TOTAL_INPUT - REMOVED.length };
