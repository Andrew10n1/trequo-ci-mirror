#!/usr/bin/env node
'use strict';
/**
 * Deterministic release-prep QA gate (blocker 8).
 *
 * Scope, deliberately narrow: this tool counts, pins and flags. It
 * never edits a draft, fills an owner blank, chooses a Coach K
 * variant, hosts, signs or publishes anything. The release pack in
 * docs/release/ stays NOT publishable until the owner supplies the
 * facts/decisions in OWNER-DECISIONS-CHECKLIST.md; an owner-approved
 * finalisation must update this gate, the drafts and a dated
 * sign-off record in the same commit, so a silent flip fails here.
 *
 * Gate failures (exit 1):
 *  - a pack file missing, or the NOT-publishable / [OWNER: …] /
 *    [DEFAULT — pending owner approval] markers gone from a draft,
 *  - a filled-looking contact fact in a draft (email address, or a
 *    privacy-policy URL that is not an [OWNER: …] blank),
 *  - Coach K variant A or B deleted (choice made silently), DE
 *    policy half missing, data-safety A1–A7 or [VERIFY IN CONSOLE]
 *    flags dropped, listing title/short over Play limits,
 *  - forbidden store claims (#1/best/guaranteed outcome/fully
 *    offline/bilingual promise) outside explicit negations,
 *  - shipped curriculum drift from the listing numerals
 *    (570 lessons / 12 tracks / 232 licence-path t9+t10+t11+t12),
 *  - manifest drift (permissions, cleartext, exported components),
 *  - build drift (package/version/SDK, env-gated signing, hardcoded
 *    signing secret, analytics/ads/crash SDK, minify flip),
 *  - erase-all source/test missing, pre-filled sign-off decision.
 * Owner blanks/defaults still open are warnings, not failures: they
 * need the owner, not a script.
 *
 * Usage: node tools/release-prep-qa.js [--json]
 */
const fs = require('node:fs');
const path = require('node:path');

const PACK_FILES = [
  'RELEASE-PREP.md', 'privacy-policy-DRAFT.md', 'data-safety-DRAFT.md',
  'store-listing-DRAFT.md', 'LISTING-ASSETS-SPEC.md',
  'OWNER-DECISIONS-CHECKLIST.md', 'OWNER-DECISIONS-DEFAULTS.md',
  'SIGNING-AND-AAB.md', 'signoff-template.csv',
];
const PERMISSIONS = [
  'android.permission.INTERNET',
  'android.permission.POST_NOTIFICATIONS',
  'android.permission.RECORD_AUDIO',
  'android.permission.VIBRATE', // coaching F-08 D-Jugend timer expiry (fix162)
];
const LICENCE_TRACKS = ['t9', 't10', 't11', 't12'];

function readIf(root, rel) {
  const p = path.join(root, rel);
  return fs.existsSync(p) ? fs.readFileSync(p, 'utf8') : null;
}

function loadRepo(root) {
  const pack = {};
  for (const f of PACK_FILES) pack[f] = readIf(root, path.join('docs/release', f));
  let curriculum = null;
  const raw = readIf(root, 'android/app/src/main/assets/curriculum.json');
  if (raw) { try { curriculum = JSON.parse(raw); } catch { curriculum = null; } }
  return {
    pack,
    curriculum,
    manifest: readIf(root, 'android/app/src/main/AndroidManifest.xml'),
    gradle: readIf(root, 'android/app/build.gradle'),
    eraseAll: fs.existsSync(path.join(root,
      'android/app/src/main/java/com/pitchcraft/coach/EraseAllData.java')),
    eraseAllTest: fs.existsSync(path.join(root,
      'android/app/src/test/java/com/pitchcraft/coach/EraseAllDataTest.java')),
  };
}

function auditRelease(data) {
  const failures = [];
  const warnings = [];
  const counts = { ownerBlanks: 0, defaultsPending: 0, lessons: 0, tracks: 0, licencePath: 0 };

  for (const f of PACK_FILES) {
    if (!data.pack[f]) failures.push(`pack: docs/release/${f} missing`);
  }
  const all = PACK_FILES.map((f) => data.pack[f] || '').join('\n');
  counts.ownerBlanks = (all.match(/\[OWNER:/g) || []).length;
  counts.defaultsPending = (all.match(/DEFAULT — pending owner approval/g) || []).length;
  if (counts.ownerBlanks === 0) failures.push('pack: no [OWNER: …] blanks left — facts filled without sign-off?');
  if (counts.defaultsPending === 0) failures.push('pack: no [DEFAULT — pending owner approval] marks left — defaults approved silently?');
  warnings.push(`${counts.ownerBlanks} [OWNER: …] blanks and ${counts.defaultsPending} pending defaults await the owner`);

  const prep = data.pack['RELEASE-PREP.md'] || '';
  if (!/NOT publishable/.test(prep)) failures.push('RELEASE-PREP: NOT-publishable status missing');
  if (!/nothing hosted,\s*\npublished, signed or uploaded/.test(prep)) {
    failures.push('RELEASE-PREP: nothing-hosted/published/signed/uploaded status missing');
  }

  // No invented contact facts anywhere in the pack.
  const email = all.match(/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/);
  if (email) failures.push(`pack: email address present (${email[0]}) — owner facts must stay blank until sign-off`);
  for (const m of all.matchAll(/https?:\/\/[^\s)>\]]+/g)) {
    failures.push(`pack: URL present (${m[0]}) — hosting facts must stay blank until sign-off`);
  }

  const privacy = data.pack['privacy-policy-DRAFT.md'] || '';
  if (!/not publishable yet/.test(privacy)) failures.push('privacy: not-publishable banner missing');
  if (!/Variant A/.test(privacy) || !/Variant B/.test(privacy)) {
    failures.push('privacy: Coach K variant A/B both must remain until owner chooses');
  }
  if (!/Datenschutzerklärung/.test(privacy)) failures.push('privacy: DE full text missing');
  if (!/NOT device-verified|not verified/.test(privacy)) {
    failures.push('privacy: erase-all device-tier caveat missing');
  }

  const safety = data.pack['data-safety-DRAFT.md'] || '';
  for (const q of ['A1', 'A2', 'A3', 'A4', 'A5', 'A6', 'A7']) {
    if (!new RegExp(`\\| ${q} \\|`).test(safety)) failures.push(`data-safety: overview row ${q} missing`);
  }
  if (!/\[VERIFY IN CONSOLE\]/.test(safety)) failures.push('data-safety: [VERIFY IN CONSOLE] flags dropped');

  const listing = data.pack['store-listing-DRAFT.md'] || '';
  for (const m of listing.matchAll(/^- (?:EN|DE) \((\d+)\): `([^`]*)`$/gm)) {
    const declared = Number(m[1]);
    const actual = [...m[2]].length;
    if (declared !== actual) failures.push(`listing: declared ${declared} chars but text is ${actual}: ${m[2]}`);
    if (actual > 80) failures.push(`listing: short description over 80 chars: ${m[2]}`);
  }
  for (const m of listing.matchAll(/^- (?:EN|DE) \((\d+)\): `(Trequo[^`]*)`$/gm)) {
    if ([...m[2]].length > 30) failures.push(`listing: title over 30 chars: ${m[2]}`);
  }
  const forbidden = [
    [/#1\b/, '#1 claim'], [/\bbest (football )?coach(ing)? app\b/i, 'best-app claim'],
    [/guarantee[sd]? (exam|licence|license|match|pass)/i, 'guaranteed-outcome claim'],
    [/fully offline/i, 'fully-offline claim'],
    [/every lesson in (both|german and english)/i, 'bilingual promise'],
    [/official (UEFA|FA|DFB|FIFA)/i, 'official-endorsement claim'],
  ];
  // Forbidden claims are scanned in publishable copy only (fenced
  // description blocks + backticked title/short lines); editor notes
  // legitimately name the claims they warn against.
  const copyLines = [];
  let inFence = false;
  for (const line of listing.split('\n')) {
    if (line.startsWith('```')) { inFence = !inFence; continue; }
    if (inFence || /^- (EN|DE) /.test(line)) copyLines.push(line);
  }
  for (const [re, label] of forbidden) {
    for (const line of copyLines) {
      if (re.test(line) && !/no |not |never|without/i.test(line)) {
        failures.push(`listing: forbidden ${label}: ${line.trim()}`);
      }
    }
  }

  // Shipped curriculum must match the listing numerals.
  const c = data.curriculum;
  if (!c || !c.lessons || !Array.isArray(c.tracks)) {
    failures.push('curriculum: shipped asset missing/unparseable');
  } else {
    counts.lessons = Object.keys(c.lessons).length;
    counts.tracks = c.tracks.length;
    counts.licencePath = Object.values(c.lessons)
      .filter((l) => LICENCE_TRACKS.includes(l.track)).length;
    if (counts.lessons !== 570) failures.push(`curriculum: ${counts.lessons} lessons shipped, listing claims 570`);
    if (counts.tracks !== 12) failures.push(`curriculum: ${counts.tracks} tracks shipped, listing claims 12`);
    if (counts.licencePath !== 232) {
      failures.push(`curriculum: ${counts.licencePath} licence-path (t9–t12) lessons shipped, listing claims 232`);
    }
  }

  const manifest = data.manifest || '';
  const perms = [...manifest.matchAll(/<uses-permission android:name="([^"]+)"/g)].map((m) => m[1]);
  if (JSON.stringify([...perms].sort()) !== JSON.stringify([...PERMISSIONS].sort())) {
    failures.push(`manifest: permissions drifted: ${perms.join(', ') || '(none)'}`);
  }
  if (!/usesCleartextTraffic="false"/.test(manifest)) failures.push('manifest: cleartext not disabled');
  const exported = (manifest.match(/android:exported="true"/g) || []).length;
  if (exported !== 1) failures.push(`manifest: ${exported} exported components, expected only MainActivity`);

  const gradle = data.gradle || '';
  const pins = [
    [/applicationId 'com\.pitchcraft\.coach'/, 'applicationId'],
    [/minSdk 26/, 'minSdk 26'], [/targetSdk 36/, 'targetSdk 36'], // W5 2026-12-24 OldTargetApi bump, source-audited (predictive back/edge-to-edge/large-screen); exact pin, not a range
    [/versionCode\(\(System\.getenv\('TREQUO_VERSION_CODE'\) \?: '3'\) as int\)/, 'versionCode env/local-3 (verify P3-3 + code C-29)'], [/versionName '1\.1\.1'/, "versionName 1.1.1"],
    [/System\.getenv\('TREQUO_KEYSTORE'\)/, 'env-gated signing'],
    [/minifyEnabled true/, 'minifyEnabled true (code C-06 release R8)'],
  ];
  for (const [re, label] of pins) {
    if (!re.test(gradle)) failures.push(`build.gradle: pin missing: ${label}`);
  }
  if (/(storePassword|keyPassword)\s+['"]/.test(gradle)) {
    failures.push('build.gradle: hardcoded signing password literal');
  }
  if (/firebase|crashlytics|admob|play-services-ads|analytics/i.test(gradle)) {
    failures.push('build.gradle: analytics/ads/crash SDK present — policy/data-safety void');
  }
  const impl = [...gradle.matchAll(/^\s*implementation '([^']+)'/gm)].map((m) => m[1]);
  // fix101 code C-06: ONNX is compileOnly (detector unreachable, native
  // libs must not ship); only work-runtime is a runtime dependency.
  const allowed = ['androidx.work:work-runtime:2.12.0']; // lane5 GradleDependency bump 2026-12-24, exact pin
  if (!/^\s*compileOnly 'com\.microsoft\.onnxruntime:onnxruntime-android:1\.32\.0'/m.test(gradle)) {
    failures.push('build.gradle: ONNX must stay compileOnly (code C-06)');
  }
  if (JSON.stringify(impl) !== JSON.stringify(allowed)) {
    failures.push(`build.gradle: runtime dependencies drifted: ${impl.join(', ') || '(none)'}`);
  }

  if (!data.eraseAll) failures.push('erase-all: EraseAllData.java missing (policy cites it)');
  if (!data.eraseAllTest) failures.push('erase-all: EraseAllDataTest.java missing');

  const signoff = data.pack['signoff-template.csv'] || '';
  const rows = signoff.trim().split('\n').slice(1).filter(Boolean);
  if (rows.length !== 14) failures.push(`signoff: ${rows.length} scope rows, expected 14`);
  for (const row of rows) {
    const cells = row.split(',');
    if (cells.slice(1).some((cell) => cell.trim() !== '')) {
      failures.push(`signoff: template carries a pre-filled decision: ${row}`);
    }
  }

  return { counts, failures, warnings };
}

function main(argv) {
  const root = path.join(__dirname, '..');
  const { counts, failures, warnings } = auditRelease(loadRepo(root));
  if (argv.includes('--json')) {
    console.log(JSON.stringify({ counts, failures, warnings }, null, 2));
  } else {
    console.log(`release prep QA: ${counts.lessons} lessons, ${counts.tracks} tracks, ` +
      `${counts.licencePath} licence-path, ${counts.ownerBlanks} owner blanks, ` +
      `${counts.defaultsPending} pending defaults, status NOT publishable`);
    for (const w of warnings) console.log(`warning: ${w}`);
    for (const f of failures) console.error(`FAIL: ${f}`);
    console.log(failures.length ? `release prep QA: ${failures.length} failure(s)` : 'release prep QA: pass');
  }
  process.exitCode = failures.length ? 1 : 0;
}

if (require.main === module) main(process.argv.slice(2));
module.exports = { auditRelease, loadRepo, PACK_FILES, PERMISSIONS, LICENCE_TRACKS };
