// Owner approval record for the 232 UEFA-path lessons in content/lessons.json
// (47 foundation/C, 10 B, 55 A, 120 Pro; f-38 removed 2026-12-17, not in set).
//
// Basis, kept distinct:
// - Owner approval (personal use): Andrew is the named reviewer
//   (docs/requirements.md, owner decision 2026-12-08). The quality-review
//   ledger records owner approvals for the full 570-lesson library
//   (tests/test.js pins 570/570 owner-approved, release-eligible).
// - Owner confirmation 2026-12-20: the lessons were verified with Muse and
//   Instinct. This record carries that approval into lessons.json, where the
//   16 Dec lane generator had left verification.approved null.
// - This is NOT source verification and NOT expert review. Phase 4 final
//   claim texts (16 Dec) remain proposals: claim.checkNeeded stays true and
//   the a-21 / a-27 / a-54 claim-wording blockers stay recorded per lesson.
const OWNER_APPROVAL = {
  reviewer: "Andrew (owner)",
  reviewedAt: "2026-12-20",
  decision: "approved",
  scope: "text and assessment",
  evidence:
    "Owner decision, personal use (docs/requirements.md). Owner confirmed " +
    "2026-12-20 the lessons were verified with Muse and Instinct; " +
    "quality-review ledger records owner approval for the 570-lesson " +
    "library. Owner approval, not independent expert review and not " +
    "source verification. Phase 4 claim proposals remain check-needed.",
};

const APPROVED_CONTENT_STATUS = "owner-approved-personal-use";

// Stamp one lesson record in place. Idempotent; never touches claim fields,
// so checkNeeded and per-lesson blockers (a-21/a-27/a-54) are preserved.
function stampOwnerApproval(lesson) {
  lesson.verification = {
    ...(lesson.verification || {}),
    approved: { ...OWNER_APPROVAL },
    verificationChangedInThisLane: false,
    note:
      "Owner approval carried from the quality-review ledger and owner " +
      "confirmation 2026-12-20. Claim verification unchanged; Phase 4 " +
      "claim proposals remain check-needed.",
  };
  lesson.contentStatus = APPROVED_CONTENT_STATUS;
  return lesson;
}

module.exports = { OWNER_APPROVAL, APPROVED_CONTENT_STATUS, stampOwnerApproval };
