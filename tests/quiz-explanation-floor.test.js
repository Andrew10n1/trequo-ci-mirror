/* Quiz explanation floor (DESIGN-GATE §C, content lane 2026-12-28):
   why >= 40 words + named misconception, else item fails the floor.
   Exact head a9ab6a93 measured 368/2440; l1 batch (16 items, EN+DE
   same commit) raises it to 384/2440; p batch p-01..p-08 (32 items,
   DE-primary source + EN curated overlay, same commit) raises it to
   416/2440; p batch p-09..p-16 (32 items, same pattern) raises it
   to 448/2440; p batch p-17..p-24 (32 items, same pattern) raises it
   to 480/2440; p batch p-25..p-32 (32 items, same pattern) raises it
   to 512/2440; p batches p-33..p-40 and
   p-41..p-48 (32 items each, same pattern) raise it to 576/2440;
   p batches p-49..p-56 and p-73..p-80 (32 items each, same pattern,
   p-57..p-72 held for later trains) raise it to 640/2440;
   p batches p-65..p-72 and p-97..p-104 (32 items each, same pattern)
   raise it to 704/2440; p batches p-57..p-64, p-81..p-88 and
   p-105..p-112 plus a batch a-01..a-08 (32 items each, same pattern,
   net +117: one p-87 item and ten a-01..a-08 items already at floor)
   raise it to 821/2440 (train 5, 2026-12-29); p batches p-89..p-96
   and p-113..p-120 plus a batches a-09..a-16 and a-25..a-32
   (32 items each, same pattern, net +111) raise it to 932/2440
   (train 6, 2026-12-29); a batches a-17..a-24, a-33..a-40 and
   a-49..a-55 plus f batch f-14..f-22 excl. f-17 (124 items, same
   pattern, net +94) raise it to 1026/2440 (train 7, 2026-12-29);
   a batch a-41..a-48 plus f batch f-06,f-07,f-11,f-12,f-34,f-36,
   f-41,f-44 (69 items, same pattern, net +63) raise it to
   1089/2440 (train 8, 2026-12-29); f-24 plus the 29 shipped
   revision-quiz items of l7-20,l7-24,l4-147,l4-158,l4-159,
   l4-181,l7-11 (net +34; the l-lesson EN source whys do not
   move this shipped-curriculum floor, revision sidecars do)
   raise it to 1123/2440 (train 9, 2026-12-29); f batch f-01..f-05,f-10,f-13,f-17 (40 items, net +38) raises it to 1161/2440 (train 10, 2026-12-29); f batch f-23,f-25..f-30,f-39 (39 items, net +37) raises it to 1198/2440 (train 11, 2026-12-29); f batch f-08,f-09,f-37,f-40,f-42,f-43,f-45,f-46 (37 items, net +25) raises it to 1223/2440 (train 12, 2026-12-29); l batch l3-17,l3-21,l4-114,l4-116,l4-117,l4-118,l4-119,l4-120 (40 items, net +40) raises it to 1263/2440 (train 13, 2026-12-29); l batch l4-122,l4-123,l4-125,l4-126,l4-128,l4-129,l4-130,l4-140 (40 items, net +40) raises it to 1303/2440 (train 14, 2026-12-29).
   This pins the denominator and ratchets the floor so later
   batches only move it up. */
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const cur = require(path.join(
  root, 'android/app/src/main/assets/curriculum.json'));
const trans = require(path.join(
  root, 'android/app/src/main/assets/translations/djugend.json'));
const words = s => s.trim().split(/\s+/).length;
const all = Object.entries(cur.lessons)
  .flatMap(([lid, l]) => l.quiz.map((q, i) => ({ lid, i, q })));

// De-templated items (next41 f-08/f-09/f-37/f-40/f-42/f-43[0] source +
// next42 p-series Der-Fehler-war 29 + f-43[1-4]/f-45/f-46 14 +
// next43 l6-13[1] + l3-17/l3-21/l4-114/l4-116/l4-117/l4-118/l4-119/l4-120 40): misconception
// is named in varied words, not the template phrase. For these exact items
// the trap-phrase proxy is replaced by a stricter check: why>=80 words and
// no template opening/closer phrase on either side. All other items keep
// the original trap-phrase assertion unchanged.
const DE_TEMPLATED = new Set(["l6-13[1]", "l3-17[0]", "l3-17[1]", "l3-17[2]", "l3-17[3]", "l3-17[4]", "l3-21[0]", "l3-21[1]", "l3-21[2]", "l3-21[3]", "l3-21[4]", "l4-114[0]", "l4-114[1]", "l4-114[2]", "l4-114[3]", "l4-114[4]", "l4-116[0]", "l4-116[1]", "l4-116[2]", "l4-116[3]", "l4-116[4]", "l4-117[0]", "l4-117[1]", "l4-117[2]", "l4-117[3]", "l4-117[4]", "l4-118[0]", "l4-118[1]", "l4-118[2]", "l4-118[3]", "l4-118[4]", "l4-119[0]", "l4-119[1]", "l4-119[2]", "l4-119[3]", "l4-119[4]", "l4-120[0]", "l4-120[1]", "l4-120[2]", "l4-120[3]", "l4-120[4]", "f-08[0]", "f-08[1]", "f-08[2]", "f-08[3]", "f-08[4]", "f-09[0]", "f-09[1]", "f-09[2]", "f-09[3]", "f-09[4]", "f-37[0]", "f-37[1]", "f-37[2]", "f-37[3]", "f-40[0]", "f-40[1]", "f-40[2]", "f-40[3]", "f-42[0]", "f-42[1]", "f-42[2]", "f-42[3]", "f-43[0]", "f-43[1]", "f-43[2]", "f-43[3]", "f-43[4]", "f-45[0]", "f-45[1]", "f-45[2]", "f-45[3]", "f-45[4]", "f-46[0]", "f-46[1]", "f-46[2]", "f-46[3]", "f-46[4]", "p-112[0]", "p-19[2]", "p-21[1]", "p-26[0]", "p-27[1]", "p-28[1]", "p-35[0]", "p-42[1]", "p-45[1]", "p-47[1]", "p-48[1]", "p-52[2]", "p-53[1]", "p-54[1]", "p-56[2]", "p-57[1]", "p-59[1]", "p-61[2]", "p-62[1]", "p-63[1]", "p-64[1]", "p-73[2]", "p-74[0]", "p-75[2]", "p-79[2]", "p-80[2]", "p-90[0]", "p-90[1]", "p-90[2]"]);
function assertMisconception(lang, lid, i, why) {
  if (DE_TEMPLATED.has(`${lid}[${i}]`)) {
    assert.ok(words(why) >= 80, `${lid}[${i}] ${lang} de-templated why ${words(why)}`);
    assert.doesNotMatch(why,
      /Der Fehler war|Die Falle ist|Der entscheidende Check|The mistake was|The trap is|The decisive check/,
      `${lid}[${i}] ${lang} template phrase remains`);
    return;
  }
  assert.match(why, lang === 'en' ? /The trap is/ : /Die Falle ist/,
    `${lid}[${i}] ${lang} trap unnamed`);
}

test('quiz denominator pinned: 2440 items, why>=40 ratchet >=2383', () => {
  assert.equal(all.length, 2440);
  const pass = all.filter(({ q }) => words(q.why) >= 40).length;
  assert.ok(pass >= 2383, `why>=40 floor regressed: ${pass}/2440`);
});

test('l1 batch: 16/16 EN why>=40 with named misconception', () => {
  const l1 = all.filter(({ lid }) => lid.split('-')[0] === 'l1');
  assert.equal(l1.length, 16);
  for (const { lid, i, q } of l1) {
    assert.ok(words(q.why) >= 40, `${lid}[${i}] why ${words(q.why)} words`);
    assertMisconception('en', lid, i, q.why);
  }
});

test('l1 batch: 16/16 DE why>=40 with named misconception', () => {
  let n = 0;
  for (const lid of ['l1', 'l1-2', 'l1-3', 'l1-4']) {
    for (const [i, q] of trans.lessons[lid].de.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 16);
});

test('p batch p-01..p-08: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-01','p-02','p-03','p-04','p-05','p-06','p-07','p-08'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-01..p-08: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-01','p-02','p-03','p-04','p-05','p-06','p-07','p-08'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-09..p-16: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-09','p-10','p-11','p-12','p-13','p-14','p-15','p-16'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-09..p-16: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-09','p-10','p-11','p-12','p-13','p-14','p-15','p-16'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-17..p-24: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-17','p-18','p-19','p-20','p-21','p-22','p-23','p-24'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-17..p-24: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-17','p-18','p-19','p-20','p-21','p-22','p-23','p-24'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-25..p-32: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-25','p-26','p-27','p-28','p-29','p-30','p-31','p-32'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-25..p-32: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-25','p-26','p-27','p-28','p-29','p-30','p-31','p-32'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-33..p-40: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-33','p-34','p-35','p-36','p-37','p-38','p-39','p-40'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-33..p-40: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-33','p-34','p-35','p-36','p-37','p-38','p-39','p-40'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-41..p-48: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-41','p-42','p-43','p-44','p-45','p-46','p-47','p-48'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-41..p-48: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-41','p-42','p-43','p-44','p-45','p-46','p-47','p-48'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});
test('p batch p-49..p-56: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-49','p-50','p-51','p-52','p-53','p-54','p-55','p-56'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-49..p-56: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-49','p-50','p-51','p-52','p-53','p-54','p-55','p-56'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});
test('p batch p-73..p-80: 32/32 DE why>=40 with named misconception', () => {
  const ids = ['p-73','p-74','p-75','p-76','p-77','p-78','p-79','p-80'];
  let n = 0;
  for (const lid of ids) {
    for (const [i, q] of cur.lessons[lid].quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
      assertMisconception('de', lid, i, q.why);
    }
  }
  assert.equal(n, 32);
});

test('p batch p-73..p-80: 32/32 EN why>=40 with named misconception', () => {
  const ids = ['p-73','p-74','p-75','p-76','p-77','p-78','p-79','p-80'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++;
      assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why ${words(q.why)}`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 32);
});

test('p batches p-65..p-72 + p-97..p-104: 64/64 DE why>=40 trap named', () => {
  const ids = ['p-65','p-66','p-67','p-68','p-69','p-70','p-71','p-72',
    'p-97','p-98','p-99','p-100','p-101','p-102','p-103','p-104'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 64);
});

test('p batches p-65..p-72 + p-97..p-104: 64/64 EN why>=40 trap named', () => {
  const ids = ['p-65','p-66','p-67','p-68','p-69','p-70','p-71','p-72',
    'p-97','p-98','p-99','p-100','p-101','p-102','p-103','p-104'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 64);
});

test('train5 batches p-57..p-64 + p-81..p-88 + p-105..p-112 + a-01..a-08: 128/128 DE why>=40 trap named', () => {
  const ids = ['p-57','p-58','p-59','p-60','p-61','p-62','p-63','p-64',
    'p-81','p-82','p-83','p-84','p-85','p-86','p-87','p-88',
    'p-105','p-106','p-107','p-108','p-109','p-110','p-111','p-112',
    'a-01','a-02','a-03','a-04','a-05','a-06','a-07','a-08'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 128);
});

test('train5 batches p-57..p-64 + p-81..p-88 + p-105..p-112 + a-01..a-08: 128/128 EN why>=40 trap named', () => {
  const ids = ['p-57','p-58','p-59','p-60','p-61','p-62','p-63','p-64',
    'p-81','p-82','p-83','p-84','p-85','p-86','p-87','p-88',
    'p-105','p-106','p-107','p-108','p-109','p-110','p-111','p-112',
    'a-01','a-02','a-03','a-04','a-05','a-06','a-07','a-08'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 128);
});

test('train6 batches p-89..p-96 + p-113..p-120 + a-09..a-16 + a-25..a-32: 128/128 DE why>=40 trap named', () => {
  const ids = ['p-89','p-90','p-91','p-92','p-93','p-94','p-95','p-96',
    'p-113','p-114','p-115','p-116','p-117','p-118','p-119','p-120',
    'a-09','a-10','a-11','a-12','a-13','a-14','a-15','a-16',
    'a-25','a-26','a-27','a-28','a-29','a-30','a-31','a-32'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 128);
});

test('train6 batches p-89..p-96 + p-113..p-120 + a-09..a-16 + a-25..a-32: 128/128 EN why>=40 trap named', () => {
  const ids = ['p-89','p-90','p-91','p-92','p-93','p-94','p-95','p-96',
    'p-113','p-114','p-115','p-116','p-117','p-118','p-119','p-120',
    'a-09','a-10','a-11','a-12','a-13','a-14','a-15','a-16',
    'a-25','a-26','a-27','a-28','a-29','a-30','a-31','a-32'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 128);
});

test('train7 batches a-17..a-24 + a-33..a-40 + a-49..a-55 + f-14..f-22 excl f-17: 124/124 DE why>=40 trap named', () => {
  const ids = ['a-17', 'a-18', 'a-19', 'a-20', 'a-21', 'a-22', 'a-23', 'a-24', 'a-33', 'a-34', 'a-35', 'a-36', 'a-37', 'a-38', 'a-39', 'a-40', 'a-49', 'a-50', 'a-51', 'a-52', 'a-53', 'a-54', 'a-55', 'f-14', 'f-15', 'f-16', 'f-18', 'f-19', 'f-20', 'f-21', 'f-22'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.slice(0, 4).entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 124);
});

test('train7 batches a-17..a-24 + a-33..a-40 + a-49..a-55 + f-14..f-22 excl f-17: 124/124 EN why>=40 trap named', () => {
  const ids = ['a-17', 'a-18', 'a-19', 'a-20', 'a-21', 'a-22', 'a-23', 'a-24', 'a-33', 'a-34', 'a-35', 'a-36', 'a-37', 'a-38', 'a-39', 'a-40', 'a-49', 'a-50', 'a-51', 'a-52', 'a-53', 'a-54', 'a-55', 'f-14', 'f-15', 'f-16', 'f-18', 'f-19', 'f-20', 'f-21', 'f-22'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.slice(0, 4).entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 124);
});

test('train8 batches a-41..a-48 + f-06,f-07,f-11,f-12,f-34,f-36,f-41,f-44: 69/69 DE why>=40 trap named', () => {
  const ids = ['a-41', 'a-42', 'a-43', 'a-44', 'a-45', 'a-46', 'a-47', 'a-48', 'f-06', 'f-07', 'f-11', 'f-12', 'f-34', 'f-36', 'f-41', 'f-44'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 69);
});

test('train8 batches a-41..a-48 + f-06,f-07,f-11,f-12,f-34,f-36,f-41,f-44: 69/69 EN why>=40 trap named', () => {
  const ids = ['a-41', 'a-42', 'a-43', 'a-44', 'a-45', 'a-46', 'a-47', 'a-48', 'f-06', 'f-07', 'f-11', 'f-12', 'f-34', 'f-36', 'f-41', 'f-44'];
  let n = 0;
  for (const lid of ids) {
    assert.equal(trans.lessons[lid].primary, 'DE');
    assert.equal(trans.lessons[lid].translationStatus.en, 'curated');
    for (const [i, q] of trans.lessons[lid].en.quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] EN why`);
      assertMisconception('en', lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 69);
});

test('train9 batch f-24 + l7-20,l7-24,l4-147,l4-158,l4-159,l4-181,l7-11: 34/34 shipped DE why>=40 trap named', () => {
  const ids = ['f-24', 'l7-20', 'l7-24', 'l4-147', 'l4-158', 'l4-159', 'l4-181', 'l7-11'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 34);
});

test('train9 batch f-24 + l-lessons: 68/68 overlay EN+DE why>=40 trap named (realigned 2026-12-30)', () => {
  const ids = ['f-24', 'l7-20', 'l7-24', 'l4-147', 'l4-158', 'l4-159', 'l4-181', 'l7-11'];
  let n = 0;
  for (const lid of ids) for (const lang of ['en', 'de']) {
    for (const [i, q] of trans.lessons[lid][lang].quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] ${lang} why`);
      assertMisconception(lang, lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 68);
});

test('train10 batch f-01..f-05,f-10,f-13,f-17: 40/40 shipped DE why>=40 trap named', () => {
  const ids = ['f-01','f-02','f-03','f-04','f-05','f-10','f-13','f-17'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 40);
});

test('train10 batch f-lessons: 80/80 overlay EN+DE why>=40 trap named', () => {
  const ids = ['f-01','f-02','f-03','f-04','f-05','f-10','f-13','f-17'];
  let n = 0;
  for (const lid of ids) for (const lang of ['en', 'de']) {
    for (const [i, q] of trans.lessons[lid][lang].quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] ${lang} why`);
      assertMisconception(lang, lid, i, q.why);
      assert.equal(q.correct, cur.lessons[lid].quiz[i].correct);
    }
  }
  assert.equal(n, 80);
});

test('train11 batch f-23,f-25..f-30,f-39: 39/39 shipped DE why>=40 trap named', () => {
  const ids = ['f-23','f-25','f-26','f-27','f-28','f-29','f-30','f-39'];
  let n = 0;
  for (const lid of ids) for (const [i, q] of cur.lessons[lid].quiz.entries()) {
    n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] DE why ${words(q.why)}`);
    assertMisconception('de', lid, i, q.why);
  }
  assert.equal(n, 39);
});

test('train11 batch f-lessons: 78/78 overlay EN+DE why>=40 trap named', () => {
  const ids = ['f-23','f-25','f-26','f-27','f-28','f-29','f-30','f-39'];
  let n = 0;
  for (const lid of ids) for (const lang of ['en', 'de']) {
    for (const [i, q] of trans.lessons[lid][lang].quiz.entries()) {
      n++; assert.ok(words(q.why) >= 40, `${lid}[${i}] ${lang} why`);
      assertMisconception(lang, lid, i, q.why);
    }
  }
  assert.equal(n, 78);
});
