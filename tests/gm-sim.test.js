const assert = require('assert');
const S = require('../js/gm-sim.js');
const { test: t } = require('node:test');
t('invalid input rejected', () => { assert.throws(() => S.addPrinciple(S.emptyModel(), 'x', 'backPass', 'press')); assert.throws(() => S.addPrinciple(S.emptyModel(), 'defend', 'nope', 'press')); });
t('critique flags press without rest defence', () => { const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); assert(S.critique(m).some(c => /declared cover/.test(c.title))); });
t('critique flags contradiction', () => { const m = S.emptyModel(); S.addPrinciple(m, 'defend', 'backPass', 'press'); S.addPrinciple(m, 'defend', 'ballLoss', 'dropBlock'); assert(S.critique(m).some(c => c.severity === 'high' && /both/.test(c.title))); });
t('no outcome-prediction API is exposed', () => { assert(!S.simulate && !S.simulateMatch && !S.experiment); });
t('every formation has 11 positions', () => { Object.keys(S.FORMATIONS).forEach(f => assert.strictEqual(S.POSITIONS[f].length, 11, f)); });
