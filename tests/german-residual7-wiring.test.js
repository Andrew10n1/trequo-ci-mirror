// German residual7: SmartScenario panel + engine chrome and
// generated sentences (plus the session-design card and board
// brief that show the same engine lines) were silent English
// around the residual6 template/phase names. 47 forms counted:
// panel 11, engine 25, shared theme tags 5, session card 4 new,
// board brief 2 new (duplicates of panel forms not recounted).
// EN wording byte-identical; canonical tag ids, stored phase
// names and drill names unchanged (drill names are authored
// data, a later residual, not hidden here).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');
const J = 'android/app/src/main/java/com/pitchcraft/coach/';
const engine = read(J + 'SmartScenarioEngine.java');
const panel = read(J + 'SmartScenarioPanel.java');
const session = read(J + 'SessionDesignActivity.java');
const pitch = read(J + 'PitchBoardView.java');

const PANEL = [
  ['TREQUO INTELLIGENCE', 'TREQUO INTELLIGENZ'],
  ['Why this scenario', 'Warum dieses Szenario'],
  ['Scenario fit — from authored board templates',
    'Szenario-Passung — aus autorisierten Tafel-Vorlagen'],
  ['Nothing matched yet', 'Noch keine Passung'],
  ['No authored board template matched this problem. Nothing was generated — choose a template yourself.',
    'Keine autorisierte Tafel-Vorlage passt zu diesem Problem. Nichts wurde erzeugt — wähle selbst eine Vorlage.'],
  ['Hide the reading', 'Lesart ausblenden'],
  ['Show the reading', 'Lesart anzeigen'],
  ['"Decide"', '"Entscheide"'],
  ['You chose: ', 'Du hast gewählt: '],
  ['A measurement of the choice, not a verdict',
    'Eine Messung der Wahl, kein Urteil'],
  ['Measured from stored coordinates',
    'Gemessen aus gespeicherten Koordinaten'],
];
const ENGINE = [
  ['Authored solution: ', 'Autorisierte Lösung: '],
  ['Your markers by pitch third in the authored phase: ',
    'Deine Marker nach Spielfelddrittel in der autorisierten Phase: '],
  ['The template shows ', 'Die Vorlage zeigt '],
  ['You set ', 'eingestellt; die Vorlage nennt keine Altersklasse'],
  ['Opponent shape in the authored solution: ', 'Gegnerform in der autorisierten Lösung: '],
  ['do not move the opponent', 'bewegen den Gegner nicht'],
  ['Opponent markers change between', 'Die Gegnermarker verändern sich zwischen'],
  ['Authored pass ends at (', 'Autorisierter Pass endet bei ('],
  ['Nothing to compare yet', 'Noch nichts zu vergleichen'],
  ['With matching shirt numbers, ', 'Bei gleichen Trikotnummern sind '],
  ['Counts: your phase ', 'Zahlen: deine Phase '],
  ['Position comparison with an authored template only',
    'Nur ein Positionsvergleich mit einer autorisierten Vorlage'],
  ['Your markers by third: ', 'Deine Marker nach Drittel: '],
  ['Opponent markers by third: ', 'Gegnermarker nach Drittel: '],
  ['The authored phase has ', 'Die autorisierte Phase hat '],
  ['" to ("', '" zu ("'],
  ['Hold the shape', 'Form halten'],
  ['No authored arrow leaves this phase', 'Kein autorisierter Pfeil verlässt diese Phase'],
  ['From this phase — ', 'Aus dieser Phase — '],
  ['Ends in the ', 'Endet im '],
  ['Nearest opponent is #', 'Nächster Gegner ist #'],
  ['No opponent marker is placed in this phase.',
    'In dieser Phase ist kein Gegnermarker gesetzt.'],
  ['Your plan covers: ', 'Dein Plan deckt ab: '],
  ['" more"', '" weitere"'],
  ['No drill in this plan is tagged for', 'Keine Übung in diesem Plan ist für'],
];
const THEMES = [
  ['build-up', 'Spielaufbau'], ['compactness', 'Kompaktheit'],
  ['mid-block', 'Mittelfeldblock'], ['pressing', 'Pressing'],
  ['counter-attack', 'Konter'],
];
const SESSION = [
  ['choose a template in the Tactical Board yourself',
    'wähle selbst eine Vorlage auf der Taktischen Tafel'],
  ['Matched template: ', 'Passende Vorlage: '],
  ['Shared themes with your problem: ', 'Gemeinsame Themen mit deinem Problem: '],
  ['This position comparison uses stored data only',
    'Dieser Positionsvergleich nutzt nur gespeicherte Daten'],
];
const BRIEF = [
  ['Matched authored template: ', 'Passende autorisierte Vorlage: '],
  ['. Shared themes: ', '. Gemeinsame Themen: '],
];

test('denominator 47 = panel11 + engine25 + themes5 + session4 + brief2', () => {
  assert.equal(PANEL.length + ENGINE.length + THEMES.length
    + SESSION.length + BRIEF.length, 47);
  for (const [en, de] of PANEL) {
    assert.ok(panel.includes(en), `panel EN ${en}`);
    assert.ok(panel.includes(de), `panel DE ${de}`);
  }
  for (const [en, de] of ENGINE) {
    assert.ok(engine.includes(en), `engine EN ${en}`);
    assert.ok(engine.includes(de), `engine DE ${de}`);
  }
  for (const [tag, de] of THEMES) {
    assert.ok(engine.includes(`case "${tag}": return "${de}";`), `theme ${tag}`);
  }
  for (const [en, de] of SESSION) {
    assert.ok(session.includes(en), `session EN ${en}`);
    assert.ok(session.includes(de), `session DE ${de}`);
  }
  for (const [en, de] of BRIEF) {
    assert.ok(pitch.includes(en), `brief EN ${en}`);
    assert.ok(pitch.includes(de), `brief DE ${de}`);
  }
});

test('every display site passes the view language to the engine', () => {
  assert.ok(panel.includes('boolean german = AppLanguage.german(getContext());'));
  assert.ok(panel.includes('constraints(solution, null, 0, german)'));
  assert.ok(panel.includes('opponentResponse(setup, solution, german)'));
  assert.ok(panel.includes('decisionQuestion(match.template, activePhase, german)'));
  assert.ok(panel.includes('themeLabels(match.sharedTags, german)'));
  assert.ok(session.includes('boolean german = AppLanguage.german(this);'));
  assert.ok(session.includes('constraints(solution, bandLabel, squad, german)'));
  assert.ok(session.includes('opponentResponse(setup, solution, german)'));
  assert.ok(session.includes('planCoverage(match, drillIds, german)'));
  assert.ok(session.includes('themeLabels(match.sharedTags, german)'));
  assert.ok(pitch.includes('boolean german = AppLanguage.german(getContext());'));
  assert.ok(pitch.includes('SmartScenarioData.boardPhase(current(), phaseIndex), german)'));
  assert.ok(pitch.includes('themeLabels(match.sharedTags, german)'));
});

test('EN overloads delegate false; phase name labelled only in DE question', () => {
  for (const call of [
    'return constraints(solution, bandLabel, squad, false);',
    'return opponentResponse(setup, solution, false);',
    'return evaluate(authored, proposed, false);',
    'return decisionQuestion(template, phaseIndex, false);',
    'return planCoverage(match, drillIds, false);',
  ]) assert.ok(engine.includes(call), call);
  assert.ok(engine.includes(
    'TacticalBoardTools.boardTemplatePhaseLabel(phase.name, true)'));
  assert.ok(engine.includes('"From this phase — " + phase.name'));
  assert.ok(!panel.includes('String.join(", ", match.sharedTags)'));
  assert.ok(!session.includes('String.join(", ", match.sharedTags)'));
  assert.ok(!pitch.includes('String.join(", ", match.sharedTags)'));
});
