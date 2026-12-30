'use strict';
// DE silent-English checker (2026-12-29 automation lane, fastest-plan
// item 3: automate churn pre-land). Existing guards cover the lesson
// overlay (tests/german-lesson-body-leaks.test.js: de==en identity +
// label markers; tests/translation-review-qa.test.js: strings.xml
// placeholder parity + missing DE keys for that one file). Nothing
// guarded the other 38 string-resource files or the resource
// catalogue *De fields, so a lane could land English copy in
// values-de (or drop a DE key, silently falling back to the English
// values/ base at runtime) and only a render/phone check would catch
// it. This checker closes that hole pre-land:
//
//   1. Key parity values-de <-> values-en for EVERY xml file pair
//      (string, plurals quantity and string-array index entries).
//      A key missing in DE is silent English on a German device.
//   2. Identical DE==EN copy with >= 3 alphabetic words (after
//      stripping format placeholders) is untranslated copy. Short
//      identical labels stay legal: proper names, loanwords and
//      format-only strings ("Pressing", "In Trequo: %1$s").
//   3. English-sentence detection in DE text even when it differs
//      from the EN side: >= 2 distinct English function words, no
//      German function word and no umlaut. Mixed German text quoting
//      an English term still passes; a pasted English sentence does
//      not. Same rule for catalogue *De fields, with one allowlisted
//      quoted source title (below).
//
// Measured on main 62cd28a2 (2026-12-29): 39/39 file pairs,
// 3909/3909 entries key-identical, 0 violations. Seeded violations
// are proven caught in tests/de-silent-english.test.js.
const fs = require('node:fs');
const path = require('node:path');

const EN_FUNCTION = new Set(('the with without your you and for from this ' +
  'that when before after should would are is to of on at by be or it its ' +
  'into over under between through during').split(' '));
// German function words, including in/an/so/will which exist in both
// languages and must never count as English evidence on their own.
const DE_FUNCTION = new Set(('der die das und mit ohne für von zu den dem ' +
  'des ein eine einen einem ist sind im am auf bei nach vor über unter ' +
  'zwischen durch während wird werden nicht auch sich es als in an so ' +
  'will war oder aber noch nur schon mehr beim zum zur vom ins ans').split(' '));

// Quoted source titles stay English by design (same rule as
// tests/quiz-claim-german.test.js). Exact strings only; a new entry
// needs the same justification, not a pattern.
const QUOTED_TITLES = new Set([
  'StatsBomb How To Get Started In Football Analytics',
]);

function decodeXml(text) {
  return text
    .replace(/<[^>]+>/g, '')
    .replace(/&lt;/g, '<').replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"').replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
    .trim().replace(/^"|"$/g, '');
}

// Map of entry key -> value for <string>, <plurals> (name[quantity])
// and <string-array> (name[index]); translatable="false" is skipped.
function parseStringsXml(xml) {
  const out = new Map();
  for (const m of xml.matchAll(/<string name="([^"]+)"([^>]*)>([\s\S]*?)<\/string>/g)) {
    if (m[2].includes('translatable="false"')) continue;
    out.set(m[1], decodeXml(m[3]));
  }
  for (const m of xml.matchAll(/<plurals name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g)) {
    for (const item of m[2].matchAll(/<item quantity="([^"]+)">([\s\S]*?)<\/item>/g)) {
      out.set(`${m[1]}[${item[1]}]`, decodeXml(item[2]));
    }
  }
  for (const m of xml.matchAll(/<string-array name="([^"]+)"[^>]*>([\s\S]*?)<\/string-array>/g)) {
    let i = 0;
    for (const item of m[2].matchAll(/<item>([\s\S]*?)<\/item>/g)) {
      out.set(`${m[1]}[${i}]`, decodeXml(item[1]));
      i += 1;
    }
  }
  return out;
}

function words(text) {
  return (text.replace(/%\d+\$[a-zA-Z]|%[a-zA-Z]/g, ' ')
    .match(/[A-Za-zÄÖÜäöüß]+/g) || []).map((w) => w.toLowerCase());
}

// Distinct English function words when the text reads as an English
// sentence with no German signal, else null.
function englishSentenceHits(text) {
  if (/[äöüÄÖÜß]/.test(text)) return null;
  const ws = words(text);
  if (ws.some((w) => DE_FUNCTION.has(w))) return null;
  const hits = [...new Set(ws.filter((w) => EN_FUNCTION.has(w)))];
  return hits.length >= 2 ? hits : null;
}

function auditStringPair(file, de, en) {
  const failures = [];
  for (const key of en.keys()) {
    if (!de.has(key)) {
      failures.push(`${file}:${key} missing in values-de ` +
        '(silent English fallback / stiller englischer Fallback)');
    }
  }
  for (const [key, value] of de) {
    if (!en.has(key)) {
      failures.push(`${file}:${key} missing in values-en ` +
        '(DE/EN key drift / Schlüsseldrift)');
    }
    if (en.has(key) && value === en.get(key) && words(value).length >= 3) {
      failures.push(`${file}:${key} DE identical to EN sentence ` +
        `(untranslated / unübersetzt): ${value}`);
    }
    const hits = englishSentenceHits(value);
    if (hits) {
      failures.push(`${file}:${key} English sentence in values-de ` +
        `(${hits.join(',')}): ${value}`);
    }
  }
  return failures;
}

function auditCatalogueDe(root) {
  const failures = [];
  let fields = 0;
  const walk = (node, at) => {
    if (Array.isArray(node)) {
      node.forEach((v, i) => walk(v, `${at}[${i}]`));
    } else if (node && typeof node === 'object') {
      for (const [k, v] of Object.entries(node)) {
        if (typeof v === 'string' && /De$/.test(k)) {
          fields += 1;
          if (QUOTED_TITLES.has(v)) continue;
          const hits = englishSentenceHits(v);
          if (hits) {
            failures.push(`catalogue ${at}.${k} English sentence in ` +
              `*De field (${hits.join(',')}): ${v}`);
          }
        } else {
          walk(v, `${at}.${k}`);
        }
      }
    }
  };
  walk(root, 'catalogue');
  return { fields, failures };
}

function auditRepo(repoRoot) {
  const resDir = path.join(repoRoot, 'android/app/src/main/res');
  const deDir = path.join(resDir, 'values-de');
  const enDir = path.join(resDir, 'values-en');
  const deFiles = fs.readdirSync(deDir).filter((f) => f.endsWith('.xml')).sort();
  const enFiles = fs.readdirSync(enDir).filter((f) => f.endsWith('.xml')).sort();
  const failures = [];
  for (const f of enFiles) {
    if (!deFiles.includes(f)) failures.push(`${f} has no values-de pair`);
  }
  for (const f of deFiles) {
    if (!enFiles.includes(f)) failures.push(`${f} has no values-en pair`);
  }
  let entries = 0;
  for (const f of deFiles) {
    if (!enFiles.includes(f)) continue;
    const de = parseStringsXml(fs.readFileSync(path.join(deDir, f), 'utf8'));
    const en = parseStringsXml(fs.readFileSync(path.join(enDir, f), 'utf8'));
    entries += de.size;
    failures.push(...auditStringPair(f, de, en));
  }
  const catalogue = JSON.parse(fs.readFileSync(
    path.join(repoRoot, 'content/resource-catalogue.json'), 'utf8'));
  const cat = auditCatalogueDe(catalogue);
  failures.push(...cat.failures);
  return {
    counts: {
      files: deFiles.length,
      entries,
      catalogueDeFields: cat.fields,
    },
    failures,
  };
}

if (require.main === module) {
  const root = process.argv[2] || path.join(__dirname, '..');
  const { counts, failures } = auditRepo(root);
  console.log(`DE silent-English: ${counts.files} file pairs / Dateipaare, ` +
    `${counts.entries} entries / Einträge, ` +
    `${counts.catalogueDeFields} catalogue *De fields / Katalogfelder`);
  if (failures.length) {
    for (const f of failures) console.error(`FAIL ${f}`);
    console.error(`${failures.length} violation(s) / Verstoß/Verstöße`);
    process.exit(1);
  }
  console.log('PASS: no silent English in DE resources / ' +
    'kein stilles Englisch in den DE-Ressourcen');
}

module.exports = {
  parseStringsXml, englishSentenceHits, auditStringPair,
  auditCatalogueDe, auditRepo, QUOTED_TITLES,
};
