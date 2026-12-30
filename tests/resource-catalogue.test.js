// Checklist resources catalogue merged-state gate.
const test = require('node:test'); const assert = require('node:assert');
const cat = require('../content/resource-catalogue.json');
test('sections counts, unique ids, next step on every row', () => {
  const expected = { additions: 16, famous: 10, methods: 12, data: 30, video: 36,
    tools: 38, matches: 78, zamalek: 29, zamalekFamous: 21, guidedTypes: 6 };
  for (const [k, n] of Object.entries(expected)) {
    assert.equal(cat.sections[k].length, n, k);
    const ids = cat.sections[k].map(r => r.id);
    assert.equal(new Set(ids).size, ids.length, k + ' dup');
    for (const r of cat.sections[k]) {
      assert.ok(r.title && r.next && r.label, k + ' ' + r.id);
      assert.ok(!r.url || r.url.startsWith('https://'), k + ' ' + r.id + ' ' + r.url);
      assert.ok(/personal/i.test(r.label), k + ' ' + r.id + ' personal-use label');
    }
  }
});
test('labels EN/DE parity and fallbacks have next steps', () => {
  assert.equal(cat.labels.length, 37);
  for (const l of cat.labels) assert.ok(l.en && l.de, l.key);
  assert.equal(cat.fallbacks.length, 20);
  for (const f of cat.fallbacks) assert.ok(f.primaryNext && f.secondaryNext, f.state);
});

test('no dead-end rows: titles clean, match rows carry clip search', () => {
  for (const sec of ['matches', 'famous', 'zamalekFamous']) {
    for (const r of cat.sections[sec]) {
      assert.ok(!r.title.startsWith('{'), sec + ' ' + r.id + ' raw title');
      assert.ok(r.url && r.url.startsWith('https://'), sec + ' ' + r.id + ' url');
    }
  }
  const ids = cat.sections.matches.map(r => r.id);
  for (const id of ['ucl-final-2005-milan-liverpool', 'ucl-final-1999-manutd-bayern',
      'ucl-final-2017-juventus-real', 'wc-final-2018-france-croatia',
      'wc-final-1966-england-westgermany']) assert.ok(ids.includes(id), id);
  // Only guided rows may lack a URL; the hub routes those to Analyse.
  for (const [k, rows] of Object.entries(cat.sections)) {
    if (k === 'methods' || k === 'guidedTypes') continue;
    for (const r of rows) assert.ok(r.url, k + ' ' + r.id);
  }
});

test('ids globally unique across sections', () => {
  const all = Object.values(cat.sections).flatMap(rows => rows.map(r => r.id));
  assert.equal(new Set(all).size, all.length);
  assert.equal(all.length, 276);
});

test('every label states no distribution; urls carry no empty search', () => {
  for (const [k, rows] of Object.entries(cat.sections)) for (const r of rows) {
    assert.ok(/no distribution|not for distribution|no redistribution|keine weitergabe/i.test(r.label), k + ' ' + r.id);
    assert.ok(!/search_query=($|&)/.test(r.url), k + ' ' + r.id + ' empty search');
    assert.ok(!/\s/.test(r.url), k + ' ' + r.id + ' url space');
  }
});
test('fallback labelKeys resolve; duplicate urls are the 4 known cross-listings', () => {
  const keys = new Set(cat.labels.map(l => l.key));
  for (const f of cat.fallbacks) assert.ok(keys.has(f.labelKey), f.state);
  const urls = Object.values(cat.sections).flatMap(rows => rows.map(r => r.url)).filter(Boolean);
  const dup = [...new Set(urls.filter((u, i) => urls.indexOf(u) !== i))].sort();
  assert.deepEqual(dup, [
    'https://github.com/JaseZiv/worldfootballR',
    'https://github.com/PySport/kloppy',
    'https://globalsportsarchive.com/en/soccer/team/zamalek-sc/1060/matches',
    'https://www.fifatrainingcentre.com/en/fwc2022/technical-and-tactical-analysis/technical-tactical-overview.php']);
});

test('all 276 rows carry German bodies and German labels', () => {
  for (const sec of Object.keys(cat.sections)) {
    for (const r of cat.sections[sec]) {
      assert.ok(r.titleDe && r.detailDe && r.nextDe, sec + ' ' + r.id + ' DE body');
      assert.ok(r.labelDe, sec + ' ' + r.id + ' DE label');
      // detailDe may equal detail when it is only proper nouns/dates.
    }
  }
});

test('freshness: catalogue date valid, freshness labels and stale fallback present', () => {
  assert.match(cat.date, /^\d{4}-\d{2}-\d{2}$/);
  assert.ok(!Number.isNaN(Date.parse(cat.date)), 'catalogue date parses');
  const keys = new Set(cat.labels.map(l => l.key));
  for (const k of ['fresh_archive', 'fresh_delayed', 'fresh_provisional', 'stale_cache'])
    assert.ok(keys.has(k), 'freshness label ' + k);
  const stale = cat.fallbacks.find(f => f.state === 'stale_cache');
  assert.ok(stale && stale.labelKey === 'stale_cache' && stale.primaryNext, 'stale_cache fallback routes to refresh');
});

test('no dead ends: detail present, urls parseable https with a host', () => {
  for (const [k, rows] of Object.entries(cat.sections)) for (const r of rows) {
    assert.ok(r.detail && r.detail.trim().length >= 10, k + ' ' + r.id + ' detail');
    assert.ok(r.next && r.next.trim().length >= 10, k + ' ' + r.id + ' next step');
    if (r.url) {
      const u = new URL(r.url);
      assert.equal(u.protocol, 'https:', k + ' ' + r.id);
      assert.ok(u.hostname.includes('.'), k + ' ' + r.id + ' host');
      assert.ok(!u.username && !u.password, k + ' ' + r.id + ' no userinfo');
    }
  }
});

test('trusted registers in sync; owner-confirmed four stamped; evidence agrees', () => {
  const content = require('../content/trusted-sources.json');
  const asset = require('../android/app/src/main/assets/trusted_sources.json');
  assert.deepEqual(asset, content, 'asset register must not drift from content register');
  const byDomain = new Map(content.sources.map(s => [s.domain, s]));
  for (const d of ['englandfootball.com', 'dfb-akademie.de', 'fussball.de', 'fifatrainingcentre.com'])
    assert.equal(byDomain.get(d).added, 'owner-confirmed 2026-12-24', d);
  for (const s of content.sources)
    assert.ok(!('ownerConfirmationPending' in s), s.domain + ' still pending');
  const ev = require('../content/trusted-domain-evidence.json');
  assert.equal(ev.ownerDecision.decision, 'CONFIRM');
  for (const d of ev.ownerDecision.domains) assert.ok(byDomain.has(d), 'evidence domain registered ' + d);
});

test('euro finals present 1972-2024, no dead ends', () => {
  const euro = cat.sections.matches.filter(r => r.id.startsWith('euro-final-'));
  assert.equal(euro.length, 14);
  for (const r of euro) assert.ok(r.detail.includes('artefact:'), r.id);
});

test('next steps are row-specific EN+DE, never generic or internal notes', () => {
  // Before 2026-12-25 green3c content slice: 202/276 unique next strings.
  // tools 38/38 shared one generic line, zamalekFamous 21/21 and matches
  // 15/78 shared a workflow line, famous carried 2 internal editorial
  // notes as learner next steps, and 2 video rows carried a copy-pasted
  // next step naming another channel. Every row now names its own
  // artefact/task in EN and DE, derived from its own detail.
  const rows = Object.values(cat.sections).flat();
  assert.equal(new Set(rows.map(r => r.next)).size, rows.length, 'duplicate next');
  assert.equal(new Set(rows.map(r => r.nextDe)).size, rows.length, 'duplicate nextDe');
  const banned = [
    'Open the source, then use a guided method; no dead end.',
    'Official clip search, then guided video-only or event import where covered; save-without-video fallback.',
    'CAF TV/official clip search + playmakerstats/RSSSF link + guided video-only; save-without-video fallback',
    'Already in famous rail - keep',
    'LALIGA @laliga same fixture',
  ];
  for (const r of rows) {
    assert.ok(!banned.includes(r.next), r.id + ' generic next');
    assert.ok(!/guided-methods\.json|WIRING\.md/.test(JSON.stringify(r)),
      r.id + ' references a file that does not exist in the tree');
  }
});

test('link check 2026-12-29: counts sum to 276, fixes applied, flagged rows bilingual', () => {
  // Two-pass HEAD/GET sweep of all 258 URLs (254 unique); counts are
  // as found before the 2 verified URL fixes. Blocked (400/403/login
  // wall) and unchecked (timeout/closed twice) are not proven dead.
  // Statbunker answered on pass 2, so its flag is gone; FilGoal now
  // points at its live canonical site instead of a Facebook post.
  const lc = cat.linkCheck;
  assert.equal(lc.date, '2026-12-29');
  assert.equal(cat.date, lc.date, 'catalogue date tracks last refresh');
  assert.equal(lc.rows, 276);
  assert.equal(lc.live + lc.redirect + lc.dead + lc.blocked
    + lc.unchecked + lc.noUrlGuided, 276);
  assert.deepEqual([lc.live, lc.redirect, lc.dead, lc.blocked,
    lc.unchecked, lc.noUrlGuided, lc.fixedUrls],
    [242, 1, 0, 9, 6, 18, 2]);
  assert.match(lc.note, /personal education use only, no distribution/i);
  assert.ok(lc.noteDe && lc.noteDe.includes('keine Weitergabe'));
  const rows = Object.values(cat.sections).flat();
  const byId = new Map(rows.map(r => [r.id, r]));
  // Verified replacements only: FilGoal/Ahram pointed at ephemeral
  // Facebook posts; canonical sites checked 2026-12-29 (FilGoal 200,
  // Ahram Online 403 to the automated check, so it stays flagged).
  assert.equal(byId.get('filgoal-arabic').url, 'https://www.filgoal.com/');
  assert.ok(!byId.get('filgoal-arabic').linkStatus, 'filgoal live, unflagged');
  assert.equal(byId.get('ahram-online-sports').url,
    'https://english.ahram.org.eg/');
  assert.ok(!byId.get('statbunker').linkStatus, 'statbunker live pass 2');
  // ELAN still redirects to a maintenance page: original URL kept.
  assert.equal(byId.get('elan').url, 'https://archive.mpi.nl/tla/elan');
  // Exactly the blocked+unchecked+maintenance rows carry a bilingual
  // linkStatus; no other row claims a link problem, DE parity holds.
  const flagged = rows.filter(r => r.linkStatus);
  assert.equal(flagged.length, lc.blocked + lc.unchecked + 1 - 1); // -1: FilGoal fixed live
  for (const r of flagged) {
    assert.ok(r.linkStatusDe, r.id + ' linkStatusDe');
    assert.ok(r.linkStatus.includes('2026-12-29'), r.id);
    assert.ok(r.linkStatusDe.includes('2026-12-29'), r.id);
  }
  for (const id of ['fbref', 'uefa-match-pages', 'ahram-online-sports',
      'api-football-archive', 'elan'])
    assert.ok(byId.get(id).linkStatus, id + ' flagged');
});

test('link-rot/paywall/video fallbacks exist EN+DE, no dead end', () => {
  const byState = new Map(cat.fallbacks.map(f => [f.state, f]));
  for (const [state, key] of [['http_404_link_rot', 'link_dead'],
      ['paywall_or_login', 'paywall_login'],
      ['video_unavailable', 'video_unavailable']]) {
    const f = byState.get(state);
    assert.ok(f && f.labelKey === key, state);
    assert.ok(f.primaryNext && f.primaryNextDe
      && f.secondaryNext && f.secondaryNextDe, state + ' EN+DE next');
    assert.equal(f.preservesUserWork, true, state);
  }
  const labelKeys = new Set(cat.labels.map(l => l.key));
  for (const k of ['link_dead', 'paywall_login', 'video_unavailable'])
    assert.ok(labelKeys.has(k), k);
});

test('next steps are actions, never bare source-name lists', () => {
  // 19 rows once carried next == nextDe as proper-noun lists only
  // (e.g. 'playmakerstats/GSA'); every next step is now an action in
  // both languages.
  const rows = Object.values(cat.sections).flat();
  for (const r of rows) {
    assert.notEqual(r.next, r.nextDe, r.id + ' next untranslated');
    assert.ok(!/^[\w.'-]+(\/[\w.'-]+)+$/.test(r.next.trim()),
      r.id + ' bare source list: ' + r.next);
  }
});
