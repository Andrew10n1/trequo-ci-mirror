/* Learn feed relevance guard: general publishers keep football URLs only (Sky feed is all-sport). */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("fs");
const src = fs.readFileSync(require("path").join(__dirname, "../js/learn.js"), "utf8");
const learnRelevant = new Function(src.match(/function learnRelevant[\s\S]*?\r?\n}\r?\n/)[0] + "; return learnRelevant;")();

test("keeps football from bbc, sky and guardian; drops other sports", () => {
  assert.ok(learnRelevant("bbc", "https://www.bbc.co.uk/sport/football/articles/c6vg24l724l4o"));
  assert.ok(learnRelevant("sky", "https://www.skysports.com/football/news/12040/13616618/x"));
  assert.ok(learnRelevant("gdn", "https://www.theguardian.com/football/2026/nov/25/x"));
  assert.ok(!learnRelevant("sky", "https://www.skysports.com/rugby-union/news/12040/1/x"));
  assert.ok(!learnRelevant("sky", "https://www.skysports.com/f1/news/12040/1/x"));
  assert.ok(!learnRelevant("sky", "https://www.skysports.com/cricket/news/12040/1/x"));
  assert.ok(!learnRelevant("bbc", "https://www.bbc.co.uk/sport/cricket/articles/abc"));
  assert.ok(!learnRelevant("gdn", "https://www.theguardian.com/sport/2026/nov/25/footballer-x-cricket"));
  assert.ok(!learnRelevant("bbc", "not a url"));
});

test("coaching sources are never filtered", () => {
  assert.ok(learnRelevant("cv", "https://learning.coachesvoice.com/cv/x/"));
  assert.ok(learnRelevant("cvv", "https://www.youtube.com/watch?v=nEhhsug72GA"));
});
