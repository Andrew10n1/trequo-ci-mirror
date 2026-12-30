const test = require("node:test");
const assert = require("node:assert/strict");
const { auditContent, RIGHTS_CLEARED, RIGHTS_EVIDENCE_FIELDS } = require("../tools/check-content-quality");

function fixture(rightsStatus = "not-confirmed") {
  const sources = {
    book: {
      title: "Test coaching book",
      access: "provided-in-repository",
      path: "test-book.pdf",
      rightsStatus
    }
  };
  if (RIGHTS_CLEARED.has(rightsStatus)) {
    Object.assign(sources.book, {
      rightsHolder: "Example rights holder",
      licenceName: "Example permission",
      licenceUrl: "https://example.org/licence",
      permittedUses: ["internal research", "original paraphrase"],
      attributionText: "Example attribution",
      checkedAt: "2026-12-02",
      checkedBy: "Named reviewer"
    });
  }
  return {
    tracks: [{ id: "track-1", lessons: [{ id: "lesson-1" }] }],
    lessons: { "lesson-1": { quiz: [], apply: [] } },
    review: {
      schemaVersion: 1,
      sourceAvailability: {},
      statuses: ["approved"],
      claimTypes: ["established-concept"],
      sources,
      lessons: {
        "lesson-1": {
          status: "approved",
          approval: {
            reviewer: "Named reviewer",
            reviewedAt: "2026-12-02",
            decision: "approved",
            scope: "text, assessment and visuals",
            evidence: "Reviewed lesson text, quiz items and rendered diagrams against cited source."
          },
          claimInventoryComplete: true,
          sourceAccessible: true,
          checks: {
            sourceIdentified: true,
            sourceAccessible: true,
            claimInventoryComplete: true,
            claimVerification: true,
            contextAndLimitations: true,
            practicalExample: true,
            assessmentQuality: true,
            feedbackQuality: true,
            references: true,
            editorialReview: true
          },
          claims: [{
            id: "c1",
            summary: "A test coaching claim",
            type: "established-concept",
            sourceRef: "book",
            locator: "Chapter 1, section 1.1",
            verification: "source-verified",
            context: "For the tested example.",
            limitations: "Not universal."
          }]
        }
      }
    }
  };
}

test("unconfirmed source rights prevent an otherwise approved lesson from passing", () => {
  const result = auditContent(fixture("not-confirmed"));
  assert.equal(result.rightsBlockedLessonCount, 1);
  assert.equal(result.approved, 0);
  assert.equal(result.rightsBlockedLessonCount, 1);
});

test("cleared rights require explicit evidence fields", () => {
  const f = fixture("permission-granted");
  delete f.review.sources.book.checkedBy;
  const result = auditContent(f);
  assert.ok(result.errors.some(error => error.includes('rights evidence field "checkedBy"')));
});

test("permission-granted source with complete evidence can support the rights gate", () => {
  const result = auditContent(fixture("permission-granted"));
  assert.equal(result.rightsBlockedLessonCount, 0);
  assert.equal(result.approved, 1);
  assert.equal(result.errors.length, 0);
});

test("source-verified claims cannot rely on unavailable sources", () => {
  const f = fixture("permission-granted");
  f.review.sources.book.access = "not-provided";
  const result = auditContent(f);
  assert.ok(result.errors.some(error => error.includes("references unavailable source")));
});

test("rights clearance vocabulary and required fields are stable", () => {
  assert.ok(RIGHTS_CLEARED.has("public-domain-verified"));
  assert.ok(RIGHTS_CLEARED.has("open-licence-verified"));
  assert.ok(RIGHTS_CLEARED.has("permission-granted"));
  assert.deepEqual(RIGHTS_EVIDENCE_FIELDS, [
    "rightsHolder","licenceName","licenceUrl","permittedUses","attributionText","checkedAt","checkedBy"
  ]);
});

test("approved lessons require named, dated, scoped human sign-off", () => {
  const f = fixture("permission-granted");
  delete f.review.lessons["lesson-1"].approval;
  const result = auditContent(f);
  assert.equal(result.approvalBlockedLessonCount, 1);
});
