const assert = require('assert');
const { test: t } = require('node:test');
const S = require('../js/gm-sim.js');
global.GMSim = S;
const C = require('../js/gm-scenarios.js');
const get = (m, id) => C.runScenario(m, C.SCENARIOS.find(s => s.id === id));
t('scenario output has no score fields', () => { const r = C.runAll(S.emptyModel())[0]; assert(!('score' in r) && !('win' in r) && !('xg' in r)); assert(/does not say how likely/.test(r.note)); });
t('every scenario states assumptions and a situation', () => { C.SCENARIOS.forEach(s => { assert(s.assumptions.length && s.situation && s.checks.length); assert(S.OPPONENTS[s.opp]); }); });
t('deterministic', () => { const m = S.emptyModel(); assert.deepStrictEqual(C.runAll(m), C.runAll(m)); });
t('empty model is exposed vs high press build-up', () => { assert.strictEqual(get(S.emptyModel(), 'hp-buildup').status, 'exposed'); });
t('adding a way out and a second option covers build-up', () => { const m = S.emptyModel(); S.addPrinciple(m, 'buildUp', 'goalKick', 'playThrough'); S.addPrinciple(m, 'buildUp', 'keeperHolds', 'longBall'); assert.strictEqual(get(m, 'hp-buildup').status, 'covered'); });
t('counter-press without cover is exposed, and the trace says why', () => { const m = S.emptyModel(); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress'); const r = get(m, 'ct-loss'); assert.strictEqual(r.status, 'exposed'); assert(r.steps.some(s => s.ok === false && /Nothing in your model keeps players back/.test(s.text))); });
t('a role can satisfy a check', () => { const m = S.emptyModel(); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress'); m.roles.transDef[5] = 'holdingSix'; assert.strictEqual(get(m, 'ct-loss').status, 'covered'); });
t('late-game plan check flags no fallback', () => { const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress'); assert.strictEqual(get(m, 'late-game').status, 'exposed'); S.addPrinciple(m, 'defend', 'ballWon', 'dropBlock'); assert.strictEqual(get(m, 'late-game').status, 'covered'); });
t('game-state scenario needs a lead-protection principle', () => { const m = S.emptyModel(); assert.strictEqual(get(m, 'lead-80').status, 'exposed'); S.addPrinciple(m, 'defend', 'ballWon', 'dropBlock'); S.addPrinciple(m, 'buildUp', 'goalKick', 'longBall'); assert.strictEqual(get(m, 'lead-80').status, 'covered'); });
t('linked lesson ids exist in the curriculum', () => {
  const fs = require('fs'), path = require('path');
  global.window = global; global.document = { addEventListener() {}, querySelectorAll: () => [] }; global.localStorage = { getItem() { return null; }, setItem() {} };
  const { LESSONS } = new Function(fs.readFileSync(path.join(__dirname, '..', 'js/tracks.js'), 'utf8') + ';return {LESSONS}')();
  C.SCENARIOS.forEach(s => (s.lessons || []).forEach(id => assert(LESSONS[id], s.id + ' -> ' + id)));
});
t('profile, critique and scenarios agree on cover (single source)', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress');
  assert(!S.coverProvided(m)); assert(S.critique(m).some(c => /declared cover/.test(c.title))); assert(S.traits(m).restDef < 0.5); assert.strictEqual(get(m, 'ct-loss').status, 'exposed');
  m.roles.transDef[5] = 'holdingSix';
  assert(S.coverProvided(m)); assert(!S.critique(m).some(c => /declared cover/.test(c.title))); assert(S.traits(m).restDef > 0.5); assert.notStrictEqual(get(m, 'ct-loss').status, 'exposed');
});
t('holding-six label on a player who starts ahead of the ball line does not count as cover', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress');
  m.roles.transDef[9] = 'holdingSix'; // striker position in 4-3-3
  assert(!S.coverProvided(m)); assert.strictEqual(get(m, 'ct-loss').status, 'exposed');
  assert(/advanced position/.test(get(m, 'ct-loss').steps.map(s => s.text).join(' ')));
  assert(S.critique(m).some(c => /declared cover/.test(c.title)));
});
t('a deep midfielder with the holding role counts; a low block alone does not', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'dropBlock'); assert(!S.coverProvided(m));
  m.roles.transDef[6] = 'holdingSix'; assert(S.coverProvided(m));
});
t('role validity follows the formation of the phase', () => {
  const m = S.emptyModel(); m.phases.transDef.formation = '4-2-3-1'; m.roles.transDef[7] = 'holdingSix'; // index 7 = 4-2-3-1 #8 attacking mid at x=44
  assert(!S.coverProvided(m));
});
t('dragging a player changes where the cover rule sees them', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress');
  m.roles.transDef[6] = 'holdingSix'; assert(S.coverProvided(m));
  m.pos.transDef[6] = [62, 32]; // dragged high up the pitch
  assert(!S.coverProvided(m)); assert(/advanced position/.test(S.coverNote(m)));
  const s = S.emptyModel(); S.addPrinciple(s, 'defend', 'backPass', 'press'); s.roles.transDef[9] = 'holdingSix'; assert(!S.coverProvided(s));
  s.pos.transDef[9] = [30, 32]; assert(S.coverProvided(s)); // striker dragged back deep
});
t('effectivePositions falls back to the formation', () => { const m = S.emptyModel(); assert.deepStrictEqual(S.effectivePositions(m, 'attack'), S.POSITIONS['4-3-3']); });
t('opponent shape is stored per phase on the model and survives JSON', () => {
  const m = S.emptyModel(); m.opp.defend = '5-3-2';
  const r = JSON.parse(JSON.stringify(m)); assert.strictEqual(r.opp.defend, '5-3-2'); assert.strictEqual(r.opp.attack, undefined);
});
