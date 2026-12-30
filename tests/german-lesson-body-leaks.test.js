'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const read = (rel) => require(`../${rel}`);

test('German scene caps carry the German colour key, never the English one', () => {
  const { lessons } = read('android/app/src/main/assets/curriculum.json');
  let german = 0;
  for (const lesson of Object.values(lessons)) {
    for (const scene of lesson.scenes || []) {
      const cap = scene.cap || '';
      if (cap.includes('Farben auf dem Bildschirm: Limette = eigenes Team')) german += 1;
      assert.ok(!/[äöüÄÖÜß][^]*Colours on screen/.test(cap), cap);
    }
  }
  assert.equal(german, 63);
});

test('translations DE side has no untranslated EN copy outside metadata', () => {
  const tr = read('android/app/src/main/assets/translations/djugend.json');
  const allow = new Set(['authored', 'Football 5', 'Football 7', 'Football 8', 'Minifußball', '11+ Kids',
    '11+ Kids: https://pmc.ncbi.nlm.nih.gov/articles/PMC5948238/']);
  const bad = [];
  const walk = (de, en, p) => {
    if (de && en && typeof de === 'object' && typeof en === 'object') {
      for (const k of Object.keys(de)) if (k in en) walk(de[k], en[k], `${p}/${k}`);
    } else if (typeof de === 'string' && de === en && de.length > 2) {
      const key = p.split('/').pop();
      if (!allow.has(de) && !['basis', 'locator', 'claimId', 'id', 'from', 'to', 'role', 'type'].includes(key) /* role/type structural enums, train37 */) bad.push(`${p}: ${de}`);
    }
  };
  for (const [id, v] of Object.entries(tr.lessons)) if (v.de && v.en) walk(v.de, v.en, id);
  assert.deepEqual(bad, []);
});

test('German lesson labels carry no English diagram/cap/title leaks', () => {
  const tr = read('android/app/src/main/assets/translations/djugend.json');
  // Unambiguous English markers only: established loanwords (Drill, Session,
  // Coaching, Team, Feedback, Debrief), proper names and metadata enums
  // (id/role/basis/locator) are deliberately not matched.
  const english = /\b(the|with|without|your|you|players?|winner|loser|finishing|possession|against|through|between|before|after|during|should|would|plays|moves|rushes|waits|joins|leaves|attacks|explains|understands|practises|practices|reviews|answers|observes|teaching|development|appropriate|variety|scoring|methods|together|zones|diamond|reversed|midfield|quarters|circle|edges|patience|rushing|obvious|target|striker|keeper|goals?|shots?|passes|passing|queue|still ball|free lane|rooms|touches|craft|parallel|pitches|accelerators|messy|living transfer|clean reps|dirty|historical|altitude|cluster|brains|legs|conditioning|wears|clothes|hunt|finish|won ball|becomes|instantly|second ball|first ball|coaching points)\b/i;
  const bad = [];
  const walk = (o, p) => {
    if (typeof o === 'string') {
      const leaf = p.split('.').pop().replace(/\[\d+\]$/, '');
      const isLabel = ['title', 'cap', 'sub', 'label', 'caption'].includes(leaf) || /\.points\[\d+\]$/.test(p);
      if (isLabel && english.test(o)) bad.push(`${p}: ${o}`);
    } else if (o && typeof o === 'object') {
      for (const [k, v] of Object.entries(o)) walk(v, p ? `${p}.${k}` : k);
    }
  };
  for (const [id, v] of Object.entries(tr.lessons)) if (v.de) walk(v.de, id);
  assert.deepEqual(bad, []);
});

test('German lesson prose uses em dashes, never spaced hyphens', () => {
  const tr = read('android/app/src/main/assets/translations/djugend.json');
  const bad = [];
  const walk = (o, p) => {
    if (typeof o === 'string') {
      if (/ - /.test(o)) bad.push(`${p}: ${o}`);
    } else if (o && typeof o === 'object') {
      for (const [k, v] of Object.entries(o)) walk(v, p ? `${p}.${k}` : k);
    }
  };
  for (const [id, v] of Object.entries(tr.lessons)) if (v.de) walk(v.de, id);
  assert.deepEqual(bad, []);
});

test('German revision overlays use em dashes and correct umlauts, no English label', () => {
  const bad = [];
  const walk = (o, p, spacedHyphen = true) => {
    if (typeof o === 'string') {
      const defect = /Zuhorer|keine Schwache,|als Schwache\b|Coaching Points|In erster linie|Belastungsteuerung/.test(o)
        || (spacedHyphen && /[äöüÄÖÜß]/.test(o) && / - /.test(o));
      if (defect) bad.push(`${p}: ${o}`);
    } else if (o && typeof o === 'object') {
      for (const [k, v] of Object.entries(o)) walk(v, p ? `${p}.${k}` : k, spacedHyphen);
    }
  };
  for (const f of ['b00', 'b08', 'b09', 'b10']) walk(read(`content/lesson-revisions-${f}.json`), f);
  walk(read('content/lesson-next-step.json').lessons.map((l) => l.transferChallenge), 'next-step');
  const { lessons } = read('android/app/src/main/assets/curriculum.json');
  for (const [id, lesson] of Object.entries(lessons)) walk(lesson, id, false);
  assert.deepEqual(bad, []);
});

test('l4-98 German title names horizontal quarters, matching the book and body', () => {
  const tr = read('android/app/src/main/assets/translations/djugend.json');
  const title = tr.lessons['l4-98'].de.title;
  assert.ok(/horizontale Viertel/.test(title), title);
  assert.ok(!/vertikale Viertel/.test(title), title);
});

test('German resource catalogue fields use em dashes, never spaced hyphens', () => {
  const cat = read('content/resource-catalogue.json');
  const bad = [];
  const walk = (o, p) => {
    if (o && typeof o === 'object') {
      for (const [k, v] of Object.entries(o)) {
        if (typeof v === 'string' && /De$/.test(k) && / - /.test(v)) bad.push(`${p}.${k}: ${v}`);
        else walk(v, `${p}.${k}`);
      }
    }
  };
  walk(cat, 'catalogue');
  assert.deepEqual(bad, []);
});

test('German worked-example formula lines carry no English formula copy', () => {
  const pack = read('content/data_depth_pack.json');
  const english = /\(example\)|\b(sum of|players strictly|cohort size|controlled cells|all cells|stated area|forecast probability|expected goals|expected assists|passes per|share 0-1|load units|squared error|percentage points|per delivery|opponent passes|defensive actions|final-third touches|located passes|zone value|action end|action start|credited key passes|expected false alarms|opponent-possession)\b/i;
  const bad = [];
  for (const e of pack.examples) {
    const line = (e.bodyDe || '').split('\n')[1] || '';
    if (english.test(line)) bad.push(`${e.id}: ${line}`);
  }
  assert.deepEqual(bad, []);
});
