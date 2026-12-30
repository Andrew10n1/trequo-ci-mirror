/* Regression tests for the pure helpers in js/compact.js (control naming, dialog focus trap). */
const { test } = require("node:test");
const assert = require("node:assert");
const C = require("../js/compact.js");

test("control labels: title, placeholder, skill rating, id fallback, nothing", () => {
  assert.strictEqual(C.controlLabel({ title: "Search", placeholder: "x", id: "q" }), "Search");
  assert.strictEqual(C.controlLabel({ placeholder: "Alias, e.g. Player 7" }), "Alias, e.g. Player 7");
  assert.strictEqual(C.controlLabel({ skill: "technical" }), "Technical rating");
  assert.strictEqual(C.controlLabel({ id: "s-title" }), "title");
  assert.strictEqual(C.controlLabel({ id: "g-cloud-url" }), "cloud url");
  assert.strictEqual(C.controlLabel({ id: "nb_search" }), "nb search");
  assert.strictEqual(C.controlLabel({}), "");
});

test("focus trap wraps forwards and backwards and starts inside the dialog", () => {
  assert.strictEqual(C.nextFocusIndex(0, -1, false), -1);
  assert.strictEqual(C.nextFocusIndex(3, -1, false), 0);
  assert.strictEqual(C.nextFocusIndex(3, -1, true), 2);
  assert.strictEqual(C.nextFocusIndex(3, 2, false), 0);
  assert.strictEqual(C.nextFocusIndex(3, 0, true), 2);
  assert.strictEqual(C.nextFocusIndex(3, 1, false), 2);
  assert.strictEqual(C.nextFocusIndex(3, 1, true), 0);
  assert.strictEqual(C.nextFocusIndex(3, 9, false), 0);
});

test("stable selector survives a redraw: id, then first data attribute, quotes escaped, else empty", () => {
  assert.strictEqual(C.stableSelector({ id: "log-add", data: { x: "1" } }), '[id="log-add"]');
  assert.strictEqual(C.stableSelector({ id: "", data: { lesson: "l4-37" } }), '[data-lesson="l4-37"]');
  assert.strictEqual(C.stableSelector({ data: { planLesson: "l1-2" } }), '[data-plan-lesson="l1-2"]');
  assert.strictEqual(C.stableSelector({ data: { a: 'x"y' } }), '[data-a="x\\"y"]');
  assert.strictEqual(C.stableSelector({ data: {} }), "");
  assert.strictEqual(C.stableSelector({}), "");
});
