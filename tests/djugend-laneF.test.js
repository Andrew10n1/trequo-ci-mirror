'use strict';
/** Lane F (24 Dec 2026): D-Jugend extension vs DFB/UEFA/FIFA structure.
 * Content gates only — no build/render/emulator/device claim. */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => require(path.join(root, rel));
const lib = read('content/djugend/djugend-drill-library.json');
const drills = read('content/djugend/djugend-drills-de.json');
const track = read('content/djugend/djugend-track.json');
const tr = read('android/app/src/main/assets/translations/djugend.json');
const BLOCKED = ['umschalten-video', 'wein-2v2-four-goals', 'ycc-counter-cones', 'ycc-ten-pass'];
const fieldsNeeded = (p, players) => {
  const cap = p.max > 0 ? p.max : p.ideal;
  return players <= 0 || !cap || players <= cap ? 1 : Math.ceil(players / cap);
};

test('88 drills, 84 plannable, the same 4 blocked stay blocked', () => {
  assert.equal(drills.drills.length, 88);
  assert.equal(Object.keys(lib.drills).length, 88);
  const blocked = Object.entries(lib.drills).filter(([, m]) => !m.sourceReleased).map(([id]) => id).sort();
  assert.deepEqual(blocked, [...BLOCKED].sort());
  for (const d of drills.drills) assert.equal(d.video.url, '', `${d.id}: no linked video`);
});

test('players.max authored for every drill except the blocked video drill', () => {
  for (const [id, m] of Object.entries(lib.drills)) {
    if (id === 'umschalten-video') {
      assert.equal(m.players.max, null, 'not guessed while setup is unwritten');
      assert.match(m.players.maxBasis, /blockiert/);
      continue;
    }
    assert.ok(Number.isInteger(m.players.max) && m.players.max >= m.players.ideal, id);
    assert.ok(m.players.min <= m.players.ideal, id);
    assert.match(m.players.maxBasis, /Trequo|Formatgrenze/, `${id}: cap labelled as planning, not official`);
    assert.match(m.players.maxBasis, /keine offizielle Regel|keine offiziellen Regeln/, id);
  }
  assert.match(lib.note, /players\.max.*keine offiziellen Regeln/);
});

test('planner fields math: group above cap splits, nobody waits', () => {
  assert.equal(fieldsNeeded(lib.drills['sieben-gegen-sieben-regeln'].players, 14), 1);
  assert.equal(fieldsNeeded(lib.drills['sieben-gegen-sieben-regeln'].players, 28), 2);
  assert.equal(fieldsNeeded(lib.drills['passen-mit-innenspann'].players, 18), 2); // station cap 12
  assert.equal(fieldsNeeded(lib.drills['lobkreis'].players, 20), 1); // open-form cap 20
  assert.equal(fieldsNeeded(lib.drills['lobkreis'].players, 21), 2);
});

test('18 lessons; official claims carry source+URL, Trequo targets labelled', () => {
  assert.equal(track.lessons.length, 18);
  assert.deepEqual(track.lessons.map((l) => l.id),
    ['dj-1', 'dj-2', 'dj-3', 'dj-4', 'dj-5', 'dj-6', 'dj-7', 'dj-8', 'dj-9', 'dj-10', 'dj-11', 'dj-12',
    'dj-13', 'dj-14', 'dj-15', 'dj-16', 'dj-17', 'dj-18']);
  for (const l of track.lessons) {
    for (const b of l.basis) {
      assert.ok(b.source in track.sources, `${l.id}: source ${b.source} defined`);
      if (b.type === 'quelle' || b.type === 'zahl') assert.ok(track.sources[b.source].url, `${l.id}: official URL`);
    }
    assert.ok(l.objective && l.why && l.example && l.check && l.lookFor, l.id);
  }
  const text = JSON.stringify(track.lessons.slice(6));
  assert.match(text, /Trequo-Ziel/);
  assert.match(text, /keine (belegte )?DFB-Regel|keine verbindliche Regel|kein verbindlicher Standard/);
  assert.doesNotMatch(text, /DFB (schreibt|verpflichtet|verbietet)[^.]*75/);
  for (const key of ['dfb-tpd', 'dfb-kinderschutz', 'uefa-grassroots', 'fifa-guardians']) {
    assert.match(track.sources[key].url, /^https:\/\/(assets\.dfb\.de|www\.dfb\.de|www\.uefa\.com|ipt\.fifa\.com)\//, key);
    assert.match(track.sources[key].datum, /24\.12\.2026/, key);
  }
});

test('safety: every drill carries 350 g ball, no heading, rest with pause', () => {
  for (const [id, m] of Object.entries(lib.drills)) {
    assert.match(m.safety, /350/, id);
    assert.match(m.safety, /Kein Kopfball/, id);
    assert.match(m.rest, /Pause|Wechsel|Erholung/, id);
    assert.ok(m.aim && m.category && m.progressions.length && m.commonMistakes.length, id);
  }
  assert.match(lib.ball, /88 Übungen/);
});

test('EN curated for new lessons/drills, checked for personal use', () => {
  for (const id of ['dj-7', 'dj-8', 'dj-9', 'dj-10', 'dj-11', 'dj-12']) {
    assert.equal(tr.lessons[id].translationStatus.en, 'curated', id);
    assert.ok(tr.lessons[id].en.title && tr.lessons[id].en.parts.why, id);
  }
  assert.equal(Object.keys(tr.drills.items).length, 88);
  assert.match(tr.status, /geprüft für persönliche Nutzung/);
  assert.match(track.laneFNote, /noch nicht vom Eigentümer gesehen/);
});

test('thin categories filled: Verteidigen and Spielaufbau no longer singletons', () => {
  const cats = {};
  for (const m of Object.values(lib.drills)) if (m.sourceReleased) cats[m.category] = (cats[m.category] || 0) + 1;
  assert.ok(cats['Verteidigen'] >= 4, JSON.stringify(cats));
  assert.ok(cats['Spielaufbau'] >= 2, JSON.stringify(cats));
  assert.ok(cats['Technik: Passen'] >= 5, JSON.stringify(cats));
});
