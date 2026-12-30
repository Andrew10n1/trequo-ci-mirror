#!/usr/bin/env node
'use strict';
/**
 * Deterministic EN/DE translation QA gate and translation-status queue builder.
 *
 * Scope, deliberately narrow: this tool counts, pairs and flags. It never
 * translates, never edits a worksheet, and never flips a status. Owner
 * decision 21 Dec 2026: no native reviewer is available, Muse checked the
 * 558 machine-translated lessons and the draft label was removed for
 * personal unpublished use (status CHECKED_PERSONAL_USE). Native review is
 * 0 and must never be claimed; "reviewed" still requires a recorded
 * native-reviewer sign-off, and publishing would require native review
 * again (see docs/translation/NATIVE-REVIEW-PREP.md).
 *
 * Gate failures (exit 1):
 *  - a shipped translation side whose detected language is not its own
 *    (the historical fake-EN bug: German filed under "en"),
 *  - a "source" status on the side that is not the declared primary,
 *  - a "missing" side that still carries text, or a curated/reviewed side
 *    with no text,
 *  - a "reviewed" status with no reviewer recorded on the entry,
 *  - an unknown translationStatus value,
 *  - placeholder (%1$s style) mismatch between string-resource locales,
 *  - duplicate lesson ids, empty draft leaves, or a reviewed claim with an
 *    empty reviewer field inside review worksheets.
 * Everything else (missing keys, identical-to-base strings, numbers/Sie/
 * identical-to-source leaf counts, stale worksheet flags) is reported as a
 * warning or a count for the reviewer, because fixing it needs judgement.
 *
 * Usage:
 *   node tools/translation-review-qa.js [--translations <path>]
 *     [--strings-dir <res-dir>] [--worksheets <dir>]
 *     [--queue-out <csv>] [--json]
 * Defaults audit the shipped asset and string resources in this repo.
 * Worksheets are local review material and are only audited when passed.
 */
const fs = require('node:fs');
const path = require('node:path');

const DE_STOP = new Set('der die das und ist mit für von den dem ein eine nicht sich auf im am zu zur zum als auch werden wird bei nach vor über unter durch gegen ohne um an aus'.split(' '));
const EN_STOP = new Set('the and is with for of to a in on as are be by this that from or an at'.split(' '));
const KNOWN_STATUSES = new Set(['source', 'curated', 'reviewed', 'missing', 'draft', 'DRAFT_NEEDS_NATIVE_REVIEW', 'CHECKED_PERSONAL_USE']);

/** Crude stopword language guess: 'de', 'en' or '?' when undecided. */
function detectLanguage(text) {
  const words = String(text || '').toLowerCase().match(/[a-zäöüß]+/g) || [];
  let de = 0;
  let en = 0;
  for (const w of words) {
    if (DE_STOP.has(w)) de += 1;
    if (EN_STOP.has(w)) en += 1;
    if (/[äöüß]/.test(w)) de += 2;
  }
  if (de > en) return 'de';
  if (en > de) return 'en';
  return '?';
}

/** All non-empty string leaves under a value, in stable traversal order. */
function stringLeaves(value, out) {
  const acc = out || [];
  if (typeof value === 'string') {
    if (value.trim()) acc.push(value);
  } else if (Array.isArray(value)) {
    for (const item of value) stringLeaves(item, acc);
  } else if (value && typeof value === 'object') {
    for (const key of Object.keys(value)) stringLeaves(value[key], acc);
  }
  return acc;
}

function wordCount(text) {
  return String(text || '').split(/\s+/).filter(Boolean).length;
}

/**
 * Audit the shipped translations asset (translations/djugend.json shape).
 * Returns counts plus failures[] and warnings[]; never mutates the input.
 */
function auditShippedTranslations(root) {
  const failures = [];
  const warnings = [];
  const counts = {
    lessons: 0, primaryEn: 0, primaryDe: 0,
    enSourceDeCurated: 0, deSourceEnCurated: 0, enMissingDeSource: 0,
    reviewed: 0, curatedLeaves: 0, curatedWords: 0,
    drillsCuratedEn: 0, guideCuratedEn: 0,
  };
  const lessons = (root && root.lessons) || {};
  for (const [id, entry] of Object.entries(lessons)) {
    counts.lessons += 1;
    const primary = String(entry.primary || '').toLowerCase();
    if (primary === 'en') counts.primaryEn += 1;
    else if (primary === 'de') counts.primaryDe += 1;
    else failures.push(`${id}: unknown primary "${entry.primary}"`);
    const statuses = entry.translationStatus || {};
    for (const side of ['en', 'de']) {
      const status = String(statuses[side] || '').trim();
      const leaves = stringLeaves(entry[side]);
      if (status && !KNOWN_STATUSES.has(status)) {
        failures.push(`${id}: unknown translationStatus ${side}="${status}"`);
      }
      if (status === 'source' && primary !== side) {
        failures.push(`${id}: ${side}=source but primary=${entry.primary}`);
      }
      if (status === 'missing' && leaves.length > 0) {
        failures.push(`${id}: ${side}=missing but carries ${leaves.length} text leaves`);
      }
      if ((status === 'curated' || status === 'reviewed') && leaves.length === 0) {
        failures.push(`${id}: ${side}=${status} but has no text`);
      }
      if (status === 'reviewed') {
        counts.reviewed += 1;
        if (!String(entry.reviewer || '').trim()) {
          failures.push(`${id}: ${side}=reviewed with no reviewer recorded`);
        }
      }
      if (status === 'curated') {
        counts.curatedLeaves += leaves.length;
        counts.curatedWords += leaves.reduce((n, t) => n + wordCount(t), 0);
      }
      // Fake-side guard: a long side must read as its own language.
      const joined = leaves.join(' ');
      if (joined.length > 80 && status !== 'missing') {
        const detected = detectLanguage(joined);
        if (detected !== '?' && detected !== side) {
          failures.push(`${id}: ${side} side reads as ${detected} (fake-${side} guard)`);
        }
      }
    }
    if (statuses.en === 'source' && statuses.de === 'curated') counts.enSourceDeCurated += 1;
    if (statuses.de === 'source' && statuses.en === 'curated') counts.deSourceEnCurated += 1;
    if (statuses.en === 'missing' && statuses.de === 'source') counts.enMissingDeSource += 1;
  }
  for (const section of ['drills', 'guide']) {
    const items = (root && root[section] && root[section].items) || {};
    for (const [id, entry] of Object.entries(items)) {
      const status = entry && entry.translationStatus;
      if (status === 'curated') {
        if (section === 'drills') counts.drillsCuratedEn += 1;
        else counts.guideCuratedEn += 1;
        const leaves = stringLeaves(entry.en);
        if (leaves.length === 0) failures.push(`${section}/${id}: curated EN with no text`);
        const joined = leaves.join(' ');
        if (joined.length > 80 && detectLanguage(joined) === 'de') {
          failures.push(`${section}/${id}: EN side reads as de (fake-en guard)`);
        }
      } else if (status === 'reviewed' && !String((entry && entry.reviewer) || '').trim()) {
        failures.push(`${section}/${id}: reviewed with no reviewer recorded`);
      }
    }
  }
  if (counts.reviewed === 0) {
    warnings.push('native review: 0 reviewed in shipped asset (checked personal use is not native review)');
  }
  return { counts, failures, warnings };
}

/** Parse Android <string name="..."> resources into a Map. */
function parseStringsXml(xml) {
  const map = new Map();
  const re = /<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g;
  let m;
  while ((m = re.exec(String(xml || ''))) !== null) map.set(m[1], m[2]);
  return map;
}

function placeholders(text) {
  return (String(text || '').match(/%(\d+\$)?[a-zA-Z%]/g) || []).sort().join(' ');
}

/**
 * Audit values / values-de / values-en string maps. Placeholder parity is a
 * gate failure; missing or identical-to-base keys are reviewer counts.
 */
function auditStrings(base, de, en) {
  const failures = [];
  const warnings = [];
  const counts = {
    base: base.size, de: de.size, en: en.size,
    deMissing: [], enMissing: [], enMissingGermanBase: 0, enMissingEnglishBase: 0,
    enIdenticalToBase: 0, deIdenticalToBase: 0,
  };
  for (const key of base.keys()) {
    if (!de.has(key)) counts.deMissing.push(key);
    if (!en.has(key)) {
      counts.enMissing.push(key);
      if (de.get(key) === base.get(key)) counts.enMissingGermanBase += 1;
      else counts.enMissingEnglishBase += 1;
    }
  }
  for (const [name, locale] of [['de', de], ['en', en]]) {
    for (const [key, value] of locale.entries()) {
      if (!base.has(key)) warnings.push(`values-${name}: extra key ${key} not in base`);
      else if (placeholders(value) !== placeholders(base.get(key))) {
        failures.push(`values-${name}: placeholder mismatch on ${key}`);
      }
      if (value === base.get(key)) {
        if (name === 'en') counts.enIdenticalToBase += 1;
        else counts.deIdenticalToBase += 1;
      }
    }
  }
  counts.deMissing.sort();
  counts.enMissing.sort();
  if (counts.deMissing.length) {
    warnings.push(`values-de missing ${counts.deMissing.length} keys (EN base shown): ${counts.deMissing.join(', ')}`);
  }
  if (counts.enMissingGermanBase) {
    warnings.push(`values-en missing ${counts.enMissingGermanBase} German-base keys (German shown to EN users)`);
  }
  return { counts, failures, warnings };
}

/** Worksheet flags arrive as arrays in some batches, repr strings in others. */
function parseFlags(flags) {
  if (Array.isArray(flags)) return flags.map(String);
  if (typeof flags === 'string') {
    return flags.match(/[A-Z][A-Z0-9_]{2,}/g) || [];
  }
  return [];
}

/** Flatten paired source/target leaf trees; shapes must mirror each other. */
function pairedLeaves(sourceTree, targetTree, trail, out) {
  const acc = out || [];
  const here = trail || '';
  const isLeaf = (v) => v && typeof v === 'object' && typeof v.text === 'string' && typeof v.status === 'string';
  if (isLeaf(sourceTree) || isLeaf(targetTree)) {
    acc.push({ path: here, source: isLeaf(sourceTree) ? sourceTree : null, target: isLeaf(targetTree) ? targetTree : null });
    return acc;
  }
  if (Array.isArray(sourceTree) || Array.isArray(targetTree)) {
    const a = Array.isArray(sourceTree) ? sourceTree : [];
    const b = Array.isArray(targetTree) ? targetTree : [];
    for (let i = 0; i < Math.max(a.length, b.length); i += 1) {
      pairedLeaves(a[i], b[i], `${here}[${i}]`, acc);
    }
    return acc;
  }
  const keys = new Set([
    ...Object.keys(sourceTree && typeof sourceTree === 'object' ? sourceTree : {}),
    ...Object.keys(targetTree && typeof targetTree === 'object' ? targetTree : {}),
  ]);
  for (const key of [...keys].sort()) {
    pairedLeaves(
      sourceTree && typeof sourceTree === 'object' ? sourceTree[key] : undefined,
      targetTree && typeof targetTree === 'object' ? targetTree[key] : undefined,
      here ? `${here}.${key}` : key,
      acc,
    );
  }
  return acc;
}

function numbersIn(text) {
  // Normalise decimal comma so 1,5 and 1.5 pair up; keep multiset semantics.
  return (String(text || '').match(/\d+(?:[.,]\d+)?/g) || [])
    .map((n) => String(parseFloat(n.replace(',', '.'))))
    .sort();
}

const SIE_RE = /\b(Sie|Ihnen|Ihre|Ihrem|Ihren|Ihrer|Ihres)\b/;

/**
 * Recompute per-lesson review metrics from worksheet leaves. Stored flags
 * go stale after deterministic repairs, so numbers/Sie/identical counts are
 * always recomputed here; stored flags are reported beside them.
 */
function lessonMetrics(lesson) {
  const primary = String(lesson.primary || '').toLowerCase();
  const target = String(lesson.target || '').toLowerCase();
  const pairs = [];
  for (const section of ['slots', 'extendedSlots']) {
    const tree = lesson[section] || {};
    pairedLeaves(tree[primary], tree[target], section, pairs);
  }
  const metrics = {
    id: lesson.id,
    track: lesson.track || '',
    direction: lesson.direction || '',
    priority: typeof lesson.priority === 'number' ? lesson.priority : null,
    licenceRank: typeof lesson.licenceRank === 'number' ? lesson.licenceRank : null,
    status: lesson.status || '',
    reviewer: lesson.reviewer || '',
    leaves: 0, sourceWords: 0, draftWords: 0,
    numbersMismatch: 0, sieLeaves: 0, identicalLeaves: 0,
    emptyDraftLeaves: 0, unpairedLeaves: 0, storedFlags: {},
  };
  for (const pair of pairs) {
    if (!pair.source || !pair.target) { metrics.unpairedLeaves += 1; continue; }
    metrics.leaves += 1;
    metrics.sourceWords += wordCount(pair.source.text);
    metrics.draftWords += wordCount(pair.target.text);
    if (!pair.target.text.trim()) metrics.emptyDraftLeaves += 1;
    if (numbersIn(pair.source.text).join(' ') !== numbersIn(pair.target.text).join(' ')) {
      metrics.numbersMismatch += 1;
    }
    if (target === 'de' && SIE_RE.test(pair.target.text)) metrics.sieLeaves += 1;
    if (pair.source.text.trim() && pair.source.text.trim() === pair.target.text.trim()) {
      metrics.identicalLeaves += 1;
    }
    for (const flag of parseFlags(pair.target.flags)) {
      metrics.storedFlags[flag] = (metrics.storedFlags[flag] || 0) + 1;
    }
  }
  return metrics;
}

const LICENCE_TRACKS = new Set(['t9', 't10', 't11', 't12']);

/**
 * Audit parsed worksheet batches and build the deterministic review queue:
 * P0 licence tracks first, then the rest; inside a tier, safety track t3
 * first, then stored priority. Order is a proposal for the owner, recorded
 * in the queue so a different order is a re-sort, not a re-audit.
 */
function auditWorksheets(batches) {
  const failures = [];
  const warnings = [];
  const seen = new Set();
  const rows = [];
  for (const batch of batches) {
    for (const lesson of batch.lessons || []) {
      if (seen.has(lesson.id)) failures.push(`duplicate worksheet lesson ${lesson.id}`);
      seen.add(lesson.id);
      const m = lessonMetrics(lesson);
      m.batch = batch.batch || '';
      if (m.emptyDraftLeaves > 0) failures.push(`${m.id}: ${m.emptyDraftLeaves} empty draft leaves`);
      if (m.unpairedLeaves > 0) failures.push(`${m.id}: ${m.unpairedLeaves} unpaired leaves (shape drift)`);
      if (/reviewed/i.test(m.status) && !String(m.reviewer).trim()) {
        failures.push(`${m.id}: status claims review with empty reviewer`);
      }
      rows.push(m);
    }
  }
  rows.sort((a, b) => {
    const tier = (r) => (LICENCE_TRACKS.has(r.track) ? 0 : 1);
    if (tier(a) !== tier(b)) return tier(a) - tier(b);
    const safety = (r) => (r.track === 't3' ? 0 : 1);
    if (safety(a) !== safety(b)) return safety(a) - safety(b);
    return (a.priority ?? 1e9) - (b.priority ?? 1e9) || String(a.id).localeCompare(String(b.id));
  });
  rows.forEach((row, i) => {
    row.reviewOrder = i + 1;
    row.reviewTier = LICENCE_TRACKS.has(row.track) ? 'P0-licence' : 'P1-shipped';
    row.reviewerNeeded = row.direction === 'DE->EN' ? 'EN-native' : 'DE-native';
  });
  const totals = {
    lessons: rows.length,
    deToEn: rows.filter((r) => r.direction === 'DE->EN').length,
    enToDe: rows.filter((r) => r.direction === 'EN->DE').length,
    leaves: rows.reduce((n, r) => n + r.leaves, 0),
    sourceWords: rows.reduce((n, r) => n + r.sourceWords, 0),
    draftWords: rows.reduce((n, r) => n + r.draftWords, 0),
    numbersMismatch: rows.reduce((n, r) => n + r.numbersMismatch, 0),
    sieLeaves: rows.reduce((n, r) => n + r.sieLeaves, 0),
    identicalLeaves: rows.reduce((n, r) => n + r.identicalLeaves, 0),
    reviewerRecorded: rows.filter((r) => String(r.reviewer).trim()).length,
    storedFlagTotals: {},
  };
  for (const row of rows) {
    for (const [flag, n] of Object.entries(row.storedFlags)) {
      totals.storedFlagTotals[flag] = (totals.storedFlagTotals[flag] || 0) + n;
    }
  }
  if (totals.reviewerRecorded === 0 && rows.length) {
    warnings.push(`worksheets: ${rows.length} lessons, 0 with a reviewer recorded`);
  }
  return { rows, totals, failures, warnings };
}

function queueCsv(rows) {
  const header = [
    'review_order', 'review_tier', 'id', 'track', 'direction', 'reviewer_needed',
    'batch', 'priority', 'leaves', 'source_words', 'draft_words',
    'numbers_mismatch_recomputed', 'sie_leaves_recomputed', 'identical_leaves',
    'status', 'reviewer', 'signoff_date',
  ];
  const esc = (v) => {
    const s = v === null || v === undefined ? '' : String(v);
    return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const lines = [header.join(',')];
  for (const r of rows) {
    lines.push([
      r.reviewOrder, r.reviewTier, r.id, r.track, r.direction, r.reviewerNeeded,
      r.batch, r.priority, r.leaves, r.sourceWords, r.draftWords,
      r.numbersMismatch, r.sieLeaves, r.identicalLeaves, r.status, r.reviewer, '',
    ].map(esc).join(','));
  }
  return `${lines.join('\n')}\n`;
}

function loadWorksheets(dir) {
  const files = fs.readdirSync(dir)
    .filter((f) => /^batch\d+.*-worksheet\.json$/.test(f))
    .sort((a, b) => parseInt(a.match(/\d+/)[0], 10) - parseInt(b.match(/\d+/)[0], 10));
  return files.map((f) => JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8')));
}

function main(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i += 1) {
    if (argv[i].startsWith('--')) {
      const key = argv[i].slice(2);
      args[key] = argv[i + 1] && !argv[i + 1].startsWith('--') ? argv[(i += 1)] : true;
    }
  }
  const repoRoot = path.join(__dirname, '..');
  const report = { failures: [], warnings: [] };

  const translationsPath = args.translations
    || path.join(repoRoot, 'android/app/src/main/assets/translations/djugend.json');
  const shipped = auditShippedTranslations(JSON.parse(fs.readFileSync(translationsPath, 'utf8')));
  report.shipped = shipped.counts;
  report.failures.push(...shipped.failures);
  report.warnings.push(...shipped.warnings);

  const resDir = args['strings-dir'] || path.join(repoRoot, 'android/app/src/main/res');
  const readStrings = (rel) => parseStringsXml(fs.readFileSync(path.join(resDir, rel), 'utf8'));
  const strings = auditStrings(
    readStrings('values/strings.xml'),
    readStrings('values-de/strings.xml'),
    readStrings('values-en/strings.xml'),
  );
  report.strings = {
    ...strings.counts,
    deMissing: strings.counts.deMissing,
    enMissingCount: strings.counts.enMissing.length,
    enMissing: undefined,
  };
  delete report.strings.enMissing;
  report.failures.push(...strings.failures);
  report.warnings.push(...strings.warnings);

  if (args.worksheets) {
    const ws = auditWorksheets(loadWorksheets(args.worksheets));
    report.worksheets = ws.totals;
    report.failures.push(...ws.failures);
    report.warnings.push(...ws.warnings);
    if (args['queue-out']) fs.writeFileSync(args['queue-out'], queueCsv(ws.rows));
  }

  if (args.json) {
    console.log(JSON.stringify(report, null, 2));
  } else {
    console.log(`shipped translations: ${JSON.stringify(report.shipped)}`);
    console.log(`strings: ${JSON.stringify(report.strings)}`);
    if (report.worksheets) console.log(`worksheets: ${JSON.stringify(report.worksheets)}`);
    for (const w of report.warnings) console.log(`warning: ${w}`);
    for (const f of report.failures) console.error(`FAIL: ${f}`);
    console.log(report.failures.length
      ? `translation QA gate: ${report.failures.length} failure(s)`
      : 'translation QA gate: pass (counts above; native review 0, checked personal use only)');
  }
  process.exit(report.failures.length ? 1 : 0);
}

if (require.main === module) main(process.argv.slice(2));

module.exports = {
  detectLanguage, auditShippedTranslations, parseStringsXml, auditStrings,
  parseFlags, pairedLeaves, numbersIn, lessonMetrics, auditWorksheets, queueCsv,
};
