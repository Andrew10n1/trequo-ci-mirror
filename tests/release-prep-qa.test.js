'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const qa = require('../tools/release-prep-qa.js');

const repoRoot = path.join(__dirname, '..');

test('shipped release pack passes the NOT-publishable prep gate', () => {
  const { counts, failures } = qa.auditRelease(qa.loadRepo(repoRoot));
  assert.deepEqual(failures, []);
  assert.equal(counts.lessons, 570);
  assert.equal(counts.tracks, 12);
  assert.equal(counts.licencePath, 232);
  assert.ok(counts.ownerBlanks > 0, 'owner blanks must remain open');
  assert.ok(counts.defaultsPending > 0, 'defaults must remain pending');
});

test('inventing a contact fact or choosing a Coach K variant fails', () => {
  const data = qa.loadRepo(repoRoot);
  data.pack = { ...data.pack,
    'privacy-policy-DRAFT.md': data.pack['privacy-policy-DRAFT.md']
      .replace('[OWNER: privacy/support email]', 'support@example.invalid')
      .replace(/Variant B[\s\S]*?In both variants/, 'In both variants') };
  const { failures } = qa.auditRelease(data);
  assert.ok(failures.some((f) => f.includes('email address present')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('variant A/B')), failures.join('; '));
});

test('count drift, permission drift and an analytics SDK fail', () => {
  const data = qa.loadRepo(repoRoot);
  const curriculum = JSON.parse(JSON.stringify(data.curriculum));
  delete curriculum.lessons[Object.keys(curriculum.lessons)[0]];
  const { failures } = qa.auditRelease({ ...data, curriculum,
    manifest: data.manifest.replace('</manifest>',
      '<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" /></manifest>'),
    gradle: data.gradle + "\n// firebase crashlytics\n" });
  assert.ok(failures.some((f) => f.includes('569 lessons')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('permissions drifted')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('analytics/ads/crash SDK')), failures.join('; '));
});

test('hardcoded signing secret and pre-filled sign-off fail', () => {
  const data = qa.loadRepo(repoRoot);
  data.pack = { ...data.pack,
    'signoff-template.csv': data.pack['signoff-template.csv']
      .replace('audience-and-countries,,,,', 'audience-and-countries,approve,,,') };
  const { failures } = qa.auditRelease({ ...data,
    gradle: data.gradle.replace("storePassword System.getenv('TREQUO_KEYSTORE_PASSWORD')",
      "storePassword 'hunter2'") });
  assert.ok(failures.some((f) => f.includes('hardcoded signing password')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('pre-filled decision')), failures.join('; '));
});
