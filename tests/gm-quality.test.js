const assert = require('assert');
const S = require('../js/gm-sim.js');
const G = require('../js/gm-scenarios.js');
const { test: t } = require('node:test');
const run = (m, id) => G.runScenario(m, G.SCENARIOS.find(s => s.id === id));

t('empty model is NOT "answered" for the minute-75 high-intensity plan', () => {
  const r = run(S.emptyModel(), 'late-game');
  assert.strictEqual(r.status, 'na'); assert.deepStrictEqual(r.toFix, []);
});
t('minute-75 plan applies once the model presses, and exposes a press with no fallback', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); S.addPrinciple(m, 'transDef', 'ballLoss', 'counterPress');
  assert.strictEqual(run(m, 'late-game').status, 'exposed');
  S.addPrinciple(m, 'defend', 'ballLoss', 'dropBlock'); assert.strictEqual(run(m, 'late-game').status, 'covered');
});
t('sweeper keeper only counts on the keeper slot', () => {
  const m = S.emptyModel(); m.roles.buildUp[5] = 'sweeperKeeper';
  assert(!S.hasRole(m, 'sweeperKeeper')); assert.strictEqual(S.misplacedRoles(m).length, 1);
  assert(S.critique(m).some(c => /wrong kind of player/.test(c.title)));
  m.roles.buildUp = { 0: 'sweeperKeeper' }; assert(S.hasRole(m, 'sweeperKeeper')); assert.strictEqual(S.misplacedRoles(m).length, 0);
});
t('outfield roles do not count on the keeper slot', () => {
  const m = S.emptyModel(); m.roles.defend[0] = 'pressLeader'; assert(!S.hasRole(m, 'pressLeader'));
});
t('a build-up scenario only counts the keeper role set in build-up', () => {
  const m = S.emptyModel(); m.roles.defend[0] = 'sweeperKeeper';
  const keeper = run(m, 'hp-buildup').steps.find(s => /keeper part/.test(s.label)); assert.strictEqual(keeper.ok, false);
  m.roles.buildUp[0] = 'sweeperKeeper'; assert.strictEqual(run(m, 'hp-buildup').steps.find(s => /keeper part/.test(s.label)).ok, true);
});
t('goal-kick scenario needs a goal-kick or keeper-holds trigger', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'buildUp', 'poorTouch', 'longBall');
  assert.strictEqual(run(m, 'hp-buildup').status, 'exposed');
  S.addPrinciple(m, 'buildUp', 'goalKick', 'longBall'); assert.notStrictEqual(run(m, 'hp-buildup').status, 'exposed');
});
t('a press tied only to our own ball loss/win has no opponent cue', () => {
  const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'ballLoss', 'press');
  assert(!S.hasPressTrigger(m)); assert(S.critique(m).some(c => /no opponent cue/.test(c.title)));
  assert.strictEqual(run(m, 'pos-press').steps.find(s => /triggers/.test(s.label)).ok, false);
  S.addPrinciple(m, 'defend', 'backPass', 'press'); assert(S.hasPressTrigger(m));
  assert.strictEqual(run(m, 'pos-press').steps.find(s => /triggers/.test(s.label)).ok, true);
});
