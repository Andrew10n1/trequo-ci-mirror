// Unguided teach depth (content/data lane 2026-12-26): the 3 laneE
// unguided protocols carry Do / Why / Synthetic check / Does not
// prove / Pitfall / Commit before reveal / Next step, EN+DE, appended by
// tools/build-data-depth.js from content/data-depth/unguided-teach.json.
// Bodies are reconstructed so the guard passes both before the
// integrator's pack regeneration (steps-only pack rows) and after it
// (teach already appended). No unguided row may remain teach-less:
// the 4 checklist rows carry teach from their sources.
// Auto-discovered by scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const src = require(path.join(root, 'content/data-depth/unguided-teach.json'));
const teach = src.teach;
const words = s => s.trim().split(/\s+/).length;

function body(row, lang) {
  const base = lang === 'en' ? row.bodyEn : row.bodyDe;
  const t = teach[row.id][lang];
  if (base.includes(t)) return base;
  // After the second-read slice the segment sits between the teach
  // body's Commit line and its closing Next step line, so the teach
  // text is present as head + tail rather than one suffix.
  const cut = t.lastIndexOf('\n');
  if (base.includes(t.slice(0, cut)) && base.endsWith(t.slice(cut + 1)))
    return base;
  return base + '\n' + t;
}

test('unguided teach source covers exactly the 3 laneE protocol ids', () => {
  assert.equal(src.count, 3);
  assert.equal(pack.unguided.length, 7);
  assert.deepEqual(Object.keys(teach).sort(), [
    'engine-reading-protocol',
    'match-research-protocol',
    'pitch-replay-protocol',
  ]);
  for (const id of Object.keys(teach))
    assert.ok(pack.unguided.some(r => r.id === id), id + ' in pack');
});

test('unguided bodies: teach structure EN/DE, synthetic label, route', () => {
  for (const id of Object.keys(teach)) {
    const r = pack.unguided.find(i => i.id === id);
    const en = body(r, 'en'), de = body(r, 'de');
    for (const part of ['Do:', 'Why:',
        'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Pitfall:', 'Commit before reveal:', 'Next step:'])
      assert.ok(en.includes(part), id + ' EN ' + part);
    for (const part of ['Tun:', 'Warum:',
        'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Falle:', 'Vor der Auflösung festlegen:', 'Nächster Schritt:'])
      assert.ok(de.includes(part), id + ' DE ' + part);
    assert.ok(en.includes(teach[id].en.slice(0,
      teach[id].en.lastIndexOf('\n'))), id + ' teach EN appended');
    assert.ok(de.includes(teach[id].de.slice(0,
      teach[id].de.lastIndexOf('\n'))), id + ' teach DE appended');
    assert.ok(r.route, id + ' next route (no dead end)');
    // After pack regeneration the builder also stamps the meta.
    if (r.bodyEn.includes(teach[id].en.slice(0,
        teach[id].en.lastIndexOf('\n'))))
      assert.ok(r.meta.includes('teach depth EN/DE'), id + ' meta');
  }
});

test('unguided depth floors: no steps-only body remains', () => {
  const rows = Object.keys(teach)
    .map(id => pack.unguided.find(r => r.id === id));
  for (const r of rows) {
    assert.ok(words(body(r, 'en')) >= 375, r.id + ' EN ' + words(body(r, 'en')));
    assert.ok(words(body(r, 'de')) >= 365, r.id + ' DE ' + words(body(r, 'de')));
    assert.ok(words(teach[r.id].en) >= 250, r.id + ' teach EN');
    assert.ok(words(teach[r.id].de) >= 240, r.id + ' teach DE');
    assert.ok(teach[r.id].de.length >= 0.8 * teach[r.id].en.length,
      r.id + ' DE teach summary-only');
  }
  // Individualised teach: no two bodies share a body, EN or DE.
  assert.equal(new Set(rows.map(r => body(r, 'en'))).size, rows.length);
  assert.equal(new Set(rows.map(r => body(r, 'de'))).size, rows.length);
  assert.equal(new Set(rows.map(r => teach[r.id].en)).size, rows.length);
  assert.equal(new Set(rows.map(r => teach[r.id].de)).size, rows.length);
  // Whole unguided set: checklist rows already teach-deep, so the
  // pack minimum rises past the old steps-only floor once regenerated.
  for (const r of pack.unguided) {
    const en = teach[r.id] ? body(r, 'en') : r.bodyEn;
    const de = teach[r.id] ? body(r, 'de') : r.bodyDe;
    assert.ok(words(en) >= 255, r.id + ' unguided EN floor ' + words(en));
    assert.ok(words(de) >= 240, r.id + ' unguided DE floor ' + words(de));
    assert.ok(en.includes('EXAMPLE_NOT_MEASUREMENT'), r.id + ' label EN');
    assert.ok(de.includes('EXAMPLE_NOT_MEASUREMENT'), r.id + ' label DE');
  }
});

test('unguided next step 7/7: presence, ordering, distinctness EN/DE', () => {
  // Before this slice only the checklist v3 pair carried a Next step
  // line (2/7); the 3 laneE protocols and checklist v2 pair ended at
  // Commit. Their teach bodies now end with an individualised next
  // step naming the artefact to file and the route on (no dead end).
  const line = (body, label) =>
    body.split('\n').find(l => l.includes(label));
  const enLines = [], deLines = [];
  for (const r of pack.unguided) {
    const en = teach[r.id] ? body(r, 'en') : r.bodyEn;
    const de = teach[r.id] ? body(r, 'de') : r.bodyDe;
    assert.ok(line(en, 'Next step:'), r.id + ' Next step EN');
    assert.ok(line(de, 'Nächster Schritt:'), r.id + ' Nächster Schritt DE');
    assert.ok(words(line(en, 'Next step:')) >= 15, r.id + ' next EN concrete');
    assert.ok(words(line(de, 'Nächster Schritt:')) >= 15, r.id + ' next DE concrete');
    if (r.bodyEn.includes('Next step:'))
      assert.ok(r.meta.includes('next-step depth EN/DE'), r.id + ' meta');
    enLines.push(line(en, 'Next step:'));
    deLines.push(line(de, 'Nächster Schritt:'));
  }
  // Individualised: no two rows share a next-step line, EN or DE.
  assert.equal(new Set(enLines).size, pack.unguided.length);
  assert.equal(new Set(deLines).size, pack.unguided.length);
  // The 5 rows completed here: next step is the final line, after
  // Pitfall/Falle and Commit, in both languages.
  for (const id of ['match-research-protocol', 'pitch-replay-protocol',
      'engine-reading-protocol', 'player-shortlist-protocol',
      'provider-switch-protocol']) {
    const r = pack.unguided.find(i => i.id === id);
    const en = teach[id] ? body(r, 'en') : r.bodyEn;
    const de = teach[id] ? body(r, 'de') : r.bodyDe;
    assert.ok(en.indexOf('Pitfall:') < en.indexOf('Commit before reveal:')
      && en.indexOf('Commit before reveal:') < en.indexOf('Next step:'),
      id + ' EN ordering');
    assert.ok(de.indexOf('Falle:') < de.indexOf('Vor der Auflösung festlegen:')
      && de.indexOf('Vor der Auflösung festlegen:')
        < de.indexOf('Nächster Schritt:'), id + ' DE ordering');
    assert.ok(en.trimEnd().split('\n').pop().includes('Next step:'),
      id + ' EN next step last');
    assert.ok(de.trimEnd().split('\n').pop().includes('Nächster Schritt:'),
      id + ' DE next step last');
  }
});

test('unguided envelope header 7/7: Inputs/Refuse/Next check EN+DE', () => {
  // After the engine cards reached 15/15, unguided was the only pack
  // section with no envelope header (0/7). Individualised fields in
  // content/data-depth/unguided-envelope.json are inserted at the top
  // of each body by the builder; reconstructed here so the guard
  // passes before and after pack regeneration.
  const env = require(path.join(
    root, 'content/data-depth/unguided-envelope.json'));
  assert.equal(env.count, 7);
  assert.deepEqual(Object.keys(env.envelope).sort(),
    pack.unguided.map(r => r.id).sort());
  const header = (id, lang) => lang === 'en'
    ? 'Inputs: ' + env.envelope[id].inputsEn
      + '\nRefuse: ' + env.envelope[id].refuseEn
      + '\nNext check: ' + env.envelope[id].nextCheckEn + '\n'
    : 'Eingaben: ' + env.envelope[id].inputsDe
      + '\nAblehnung: ' + env.envelope[id].refuseDe
      + '\nNächste Prüfung: ' + env.envelope[id].nextCheckDe + '\n';
  const enLines = [], deLines = [];
  for (const r of pack.unguided) {
    const t = env.envelope[r.id];
    for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn'])
      assert.ok(words(t[k]) >= 15, r.id + ' ' + k + ' concrete');
    for (const k of ['inputsDe', 'refuseDe', 'nextCheckDe'])
      assert.ok(words(t[k]) >= 14, r.id + ' ' + k + ' concrete');
    // Header fields carry no numbers: nothing to fabricate.
    for (const k of Object.keys(t))
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' number-free');
    const en = r.bodyEn.startsWith(header(r.id, 'en'))
      ? r.bodyEn : header(r.id, 'en') + r.bodyEn;
    const de = r.bodyDe.startsWith(header(r.id, 'de'))
      ? r.bodyDe : header(r.id, 'de') + r.bodyDe;
    assert.ok(en.startsWith('Inputs: '), r.id + ' EN header first');
    assert.ok(de.startsWith('Eingaben: '), r.id + ' DE header first');
    assert.ok(en.indexOf('Inputs:') < en.indexOf('Refuse:')
      && en.indexOf('Refuse:') < en.indexOf('Next check:')
      && en.indexOf('Next check:') < en.indexOf('Do:'),
      r.id + ' EN header ordering');
    assert.ok(de.indexOf('Eingaben:') < de.indexOf('Ablehnung:')
      && de.indexOf('Ablehnung:') < de.indexOf('Nächste Prüfung:')
      && de.indexOf('Nächste Prüfung:') < de.indexOf('Tun:'),
      r.id + ' DE header ordering');
    if (r.bodyEn.startsWith('Inputs: '))
      assert.ok(r.meta.includes('envelope header EN/DE'), r.id + ' meta');
    enLines.push(...header(r.id, 'en').trim().split('\n'));
    deLines.push(...header(r.id, 'de').trim().split('\n'));
  }
  // Individualised: no two rows share a header line, 21/21 EN+DE.
  assert.equal(new Set(enLines).size, 21);
  assert.equal(new Set(deLines).size, 21);
});

// Unguided second-read depth (content/data lane 2026-12-27): exact
// 7-id coverage, digit-free individualised blind re-read protocols
// with rival reading, kill condition and record, inserted after
// Commit before reveal and before Next step where the row carries
// one at line start (closing the body for the checklist v3 pair),
// exactly once, meta stamped.
const secondDoc = require(path.join(
  root, 'content/data-depth/unguided-second-read.json'));
const second = secondDoc.secondReads;

test('unguided second read: exact 7-id coverage EN/DE, floors, order', () => {
  assert.equal(secondDoc.count, 7);
  assert.ok(secondDoc.germanStatus.includes('CHECKED_PERSONAL_USE'));
  assert.deepEqual(Object.keys(second).sort(),
    pack.unguided.map(r => r.id).sort());
  for (const r of pack.unguided) {
    const t = second[r.id];
    for (const k of ['readEn', 'readDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 50, r.id + ' ' + k + ' floor');
    }
    // After pack regeneration the segment is already in the body;
    // before it, reconstruct exactly as the builder inserts it.
    const enFull = r.bodyEn.includes('\nSecond read: ' + t.readEn)
      ? r.bodyEn
      : r.bodyEn.includes('\nNext step: ')
        ? r.bodyEn.replace('\nNext step: ',
            '\nSecond read: ' + t.readEn + '\nNext step: ')
        : r.bodyEn + '\nSecond read: ' + t.readEn;
    const deFull = r.bodyDe.includes('\nZweite Lektüre: ' + t.readDe)
      ? r.bodyDe
      : r.bodyDe.includes('\nNächster Schritt: ')
        ? r.bodyDe.replace('\nNächster Schritt: ',
            '\nZweite Lektüre: ' + t.readDe + '\nNächster Schritt: ')
        : r.bodyDe + '\nZweite Lektüre: ' + t.readDe;
    assert.equal((enFull.match(/^Second read: /gm) || []).length, 1, r.id);
    assert.equal((deFull.match(/^Zweite Lektüre: /gm) || []).length, 1, r.id);
    assert.ok(enFull.indexOf('Inputs:') < enFull.indexOf('Refuse:')
      && enFull.indexOf('Refuse:') < enFull.indexOf('Next check:')
      && enFull.indexOf('Next check:')
        < enFull.indexOf('Commit before reveal:')
      && enFull.indexOf('Commit before reveal:')
        < enFull.indexOf('Second read:'),
      r.id + ' EN order');
    assert.ok(deFull.indexOf('Eingaben:') < deFull.indexOf('Ablehnung:')
      && deFull.indexOf('Ablehnung:') < deFull.indexOf('Nächste Prüfung:')
      && deFull.indexOf('Nächste Prüfung:')
        < deFull.indexOf('Vor der Auflösung festlegen:')
      && deFull.indexOf('Vor der Auflösung festlegen:')
        < deFull.indexOf('Zweite Lektüre:'),
      r.id + ' DE order');
    // Rows with a line-start Next step: second read sits before it;
    // the checklist v3 pair closes with the second read instead.
    if (enFull.includes('\nNext step: '))
      assert.ok(enFull.indexOf('Second read:')
        < enFull.indexOf('\nNext step: '), r.id + ' EN before next step');
    else
      assert.ok(enFull.endsWith('\nSecond read: ' + t.readEn),
        r.id + ' EN second read last');
    if (deFull.includes('\nNächster Schritt: '))
      assert.ok(deFull.indexOf('Zweite Lektüre:')
        < deFull.indexOf('\nNächster Schritt: '),
        r.id + ' DE before next step');
    else
      assert.ok(deFull.endsWith('\nZweite Lektüre: ' + t.readDe),
        r.id + ' DE second read last');
    if (r.bodyEn.includes('Second read:'))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(Object.values(second).map(t => t.readEn)).size, 7);
  assert.equal(new Set(Object.values(second).map(t => t.readDe)).size, 7);
});
