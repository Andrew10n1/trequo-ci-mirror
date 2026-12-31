// German residual6: the 3 authored board-template names and
// their 6 phase names (curriculum boardTemplates, canonical
// EN keys / stored phase names) showed raw English in a
// German room at every display site: board template choice
// sheet, board caption + phase strip (TalkBack), scenario
// panel, board brief, session-design matched-template line.
// Display labels now localise EN+DE via TacticalBoardTools
// (the gameModelPhaseLabel pattern); canonical keys, stored
// names and coach-typed names are unchanged. The scenario
// panel/engine chrome sentences around the names are the
// next residual, not hidden by this batch.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');
const J = 'android/app/src/main/java/com/pitchcraft/coach/';
const tools = read(J + 'TacticalBoardTools.java');
const board = read(J + 'TacticalBoardScreen.java');
const panel = read(J + 'SmartScenarioPanel.java');
const pitch = read(J + 'PitchBoardView.java');
const session = read(J + 'SessionDesignActivity.java');

const TEMPLATES = [
  ['Build-up vs mid block (2 phases)',
    'Spielaufbau gegen den Mittelfeldblock (2 Phasen)'],
  ['High press & win (2 phases)',
    'Hohes Pressing und Ballgewinn (2 Phasen)'],
  ['Low block & counter (2 phases)',
    'Tiefer Block und Konter (2 Phasen)'],
];
const PHASES = [
  ['Starting shape \\u2014 3+2 base',
    'Ausgangsform \\u2014 3+2-Basis'],
  ['Escape the first line, switch',
    'Erste Linie \\u00FCberspielen, Seite wechseln'],
  ['Press trigger \\u2014 striker curves onto CB',
    'Pressingausl\\u00F6ser \\u2014 St\\u00FCrmer kurvt auf den IV'],
  ['Win high, strike quickly',
    'Hoch gewinnen, schnell zuschlagen'],
  ['Compact 4-4-2, cover shadows',
    'Kompaktes 4-4-2, Deckungsschatten'],
  ['Win it deep \\u2014 counter in 5 seconds',
    'Tief gewinnen \\u2014 Konter in 5 Sekunden'],
];

test('denominator: 3 template + 6 phase names EN+DE in tools', () => {
  assert.equal(TEMPLATES.length + PHASES.length, 9);
  for (const [en, de] of [...TEMPLATES, ...PHASES]) {
    assert.ok(tools.includes(`case "${en}":`), `EN case ${en}`);
    assert.ok(tools.includes(`return "${de}";`), `DE ${de}`);
    assert.notEqual(en, de);
  }
});

test('EN identity + coach-typed passthrough in both labels', () => {
  assert.ok(tools.includes('static String boardTemplateLabel'));
  assert.ok(tools.includes('static String boardTemplatePhaseLabel'));
  const guards = tools.match(/if \(!german \|\| canonical == null\) return canonical;/g);
  assert.equal(guards.length, 2);
  const defaults = tools.match(/default: return canonical;/g);
  assert.ok(defaults.length >= 2);
});

test('every display site wires the label, keys stay canonical', () => {
  // Board choice sheet: labels shown, canonical key selects.
  assert.ok(board.includes('boardTemplateLabel(\n                    name, AppLanguage.german(a))'));
  assert.ok(board.includes('templates.optJSONArray(names.get(which))'));
  // Caption + spoken strip phase names.
  assert.ok(board.includes('boardTemplatePhaseLabel(storedName,'));
  assert.ok(board.includes('boardTemplatePhaseLabel(phaseName, german)'));
  // Scenario panel, board brief, session-design line.
  assert.ok(panel.includes('boardTemplateLabel(match.template.name,'));
  assert.ok(pitch.includes('boardTemplateLabel(match.template.name,'));
  assert.ok(session.includes('boardTemplateLabel(match.template.name,'));
});

test('no raw template-name display remains at wired sites', () => {
  // decisionKey keeps the canonical name (internal identity).
  assert.ok(panel.includes('match.template.name + "|"'));
  assert.ok(!panel.includes('getContext(), match.template.name'));
  assert.ok(!pitch.includes('.append(match.template.name)'));
  assert.ok(!session.includes('"Matched template: " + match.template.name'));
  assert.ok(!board.includes('names, null, which'));
});
