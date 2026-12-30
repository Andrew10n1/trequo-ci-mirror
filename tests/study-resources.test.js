// Study-resources lesson links: every link must resolve to a real lesson and a
// real resource/item, and coverage must stay materially above the old 73-lesson
// / 102-entry base (lane G, 2026-12-25: 156 lessons / 191 entries). Links are
// extra reading only: no new resources, URLs or licence claims may sneak in.
const test = require('node:test');
const assert = require('node:assert');
const study = require('../content/study-resources.json');
const curriculum = require('../android/app/src/main/assets/curriculum.json');

const lessons = curriculum.lessons;
const lessonTrack = {};
for (const t of curriculum.tracks) for (const l of t.lessons) lessonTrack[l.id] = t.id;
const resourceIds = new Set(study.resources.map((r) => r.id));
const itemParent = new Map(study.items.map((i) => [i.id, i.parentId]));
const entries = Object.entries(study.lessonLinks).flatMap(([lessonId, links]) =>
  links.map((link) => ({ lessonId, ...link })));

test('coverage: lesson links cover materially more than the old 73 lessons', () => {
  assert.ok(Object.keys(study.lessonLinks).length >= 140,
    'linked lessons: ' + Object.keys(study.lessonLinks).length);
  assert.ok(entries.length >= 180, 'link entries: ' + entries.length);
  // The newer licence-path tracks (f/b/a/p) were entirely unlinked before.
  for (const prefix of ['f-', 'b-', 'a-', 'p-']) {
    const n = Object.keys(study.lessonLinks).filter((id) => id.startsWith(prefix)).length;
    assert.ok(n >= 5, prefix + ' linked lessons: ' + n);
  }
});

test('every link resolves to a real lesson and a real resource or item', () => {
  const seen = new Set();
  for (const e of entries) {
    assert.ok(lessons[e.lessonId], 'unknown lesson ' + e.lessonId);
    assert.ok(resourceIds.has(e.resourceId) || itemParent.has(e.resourceId),
      e.lessonId + ' -> unknown resource/item ' + e.resourceId);
    if (itemParent.has(e.resourceId)) {
      assert.ok(resourceIds.has(itemParent.get(e.resourceId)),
        e.resourceId + ' parent ' + itemParent.get(e.resourceId));
    }
    assert.ok(e.item && e.task, e.lessonId + ' empty item/task');
    assert.equal(e.pairing, "extra reading, not a source of the lesson's claims",
      e.lessonId + ' pairing');
    // Task tail names the actual lesson and its outcome, as the panel shows it.
    assert.ok(e.task.includes(lessons[e.lessonId].title), e.lessonId + ' task title');
    assert.ok(e.task.includes(lessons[e.lessonId].outcome), e.lessonId + ' task outcome');
    const key = e.lessonId + '|' + e.resourceId + '|' + e.item;
    assert.ok(!seen.has(key), 'duplicate link ' + key);
    seen.add(key);
  }
});

test('no invented resources: the four link-only resources and nine items are unchanged in kind', () => {
  assert.equal(study.resources.length, 4);
  assert.equal(study.items.length, 9);
  for (const r of study.resources) {
    assert.equal(r.rights, 'link-only', r.id + ' rights');
    assert.ok(r.url.startsWith('https://'), r.id + ' url');
    if (r.readStatus === 'page-read') assert.ok(r.readOn && r.readNote, r.id + ' read note');
    else assert.equal(r.whatItIs, '', r.id + ' unread resource must not describe content');
  }
  for (const i of study.items) {
    assert.ok(resourceIds.has(i.parentId), i.id + ' parent');
    assert.ok(i.url.startsWith('https://'), i.id + ' url');
    if (i.readStatus === 'page-read') assert.ok(i.readNote, i.id + ' read note');
  }
});

test('mapsTo lessons and tracks are exactly the linked set per resource', () => {
  for (const r of study.resources) {
    const linked = [...new Set(entries
      .filter((e) => (itemParent.get(e.resourceId) || e.resourceId) === r.id)
      .map((e) => e.lessonId))].sort();
    assert.deepEqual([...r.mapsTo.lessons].sort(), linked, r.id + ' mapsTo.lessons');
    const tracks = [...new Set(linked.map((id) => lessonTrack[id]))]
      .sort((a, b) => Number(a.slice(1)) - Number(b.slice(1)));
    assert.deepEqual(r.mapsTo.tracks, tracks, r.id + ' mapsTo.tracks');
    for (const id of r.mapsTo.lessons) assert.ok(lessons[id], r.id + ' -> ' + id);
  }
});
