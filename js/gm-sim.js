// Trequo Game Model helpers: structure, derived emphasis and rule-based critique. No outcome prediction.
(function (root) {
  'use strict';
  const PHASES = ['buildUp', 'attack', 'defend', 'transAtt', 'transDef'];
  const FORMATIONS = {
    '4-3-3': { width: 0.8, central: 0.7, lines: [4, 3, 3], pressBase: 0.6 },
    '4-2-3-1': { width: 0.6, central: 0.8, lines: [4, 2, 3, 1], pressBase: 0.5 },
    '3-5-2': { width: 0.7, central: 0.8, lines: [3, 5, 2], pressBase: 0.55 },
    '4-4-2': { width: 0.6, central: 0.6, lines: [4, 4, 2], pressBase: 0.5 },
    '5-3-2': { width: 0.5, central: 0.7, lines: [5, 3, 2], pressBase: 0.35 }
  };
  // Player positions on the 100x64 pitch (we attack left to right), GK first.
  const POSITIONS = {
    '4-3-3': [[8,32],[20,10],[18,24],[18,40],[20,54],[34,22],[34,32],[34,42],[52,14],[56,32],[52,50]],
    '4-4-2': [[8,32],[20,10],[18,24],[18,40],[20,54],[36,12],[36,26],[36,38],[36,52],[52,26],[52,38]],
    '3-5-2': [[8,32],[18,18],[16,32],[18,46],[32,8],[34,22],[34,32],[34,42],[32,56],[54,28],[54,38]],
    '4-2-3-1': [[8,32],[20,10],[18,24],[18,40],[20,54],[30,26],[30,38],[44,18],[44,32],[44,46],[56,32]],
    '5-3-2': [[8,32],[18,8],[16,20],[15,32],[16,44],[18,56],[34,22],[34,32],[34,42],[54,28],[54,38]]
  };
  const ACTIONS = ['press', 'dropBlock', 'overload', 'switchPlay', 'playThrough', 'longBall', 'counterPress', 'restDefence', 'directCounter', 'holdPossession'];
  const TRIGGERS = ['backPass', 'poorTouch', 'wideReceiver', 'ballLoss', 'ballWon', 'goalKick', 'keeperHolds', 'opponentTurns'];
  const ROLES = {
    sweeperKeeper: 'Sweeper keeper', invertedFB: 'Inverted full-back', holdingSix: 'Holding six (screens the back line)', ballWinner: 'Ball-winning midfielder', falseNine: 'False nine (drops to link)', widePlayer: 'Wide threat (stays high and wide)', pressLeader: 'Press leader (first presser)', coverDefender: 'Cover defender (stays behind the press)'
  };
  const OPPONENTS = {
    highPress: { name: 'High-press team', pressIntensity: 0.85, line: 0.8, directness: 0.3, quality: 0.5, weakness: 'longBall' },
    lowBlock: { name: 'Low block', pressIntensity: 0.25, line: 0.25, directness: 0.4, quality: 0.5, weakness: 'switchPlay' },
    counter: { name: 'Counter-attacking', pressIntensity: 0.45, line: 0.4, directness: 0.85, quality: 0.5, weakness: 'restDefence' },
    possession: { name: 'Possession team', pressIntensity: 0.55, line: 0.6, directness: 0.15, quality: 0.5, weakness: 'directCounter' }
  };

  const clamp = (x, a, b) => Math.max(a, Math.min(b, x));

  function emptyModel() {
    const m = { name: 'My model', phases: {}, roles: {}, pos: {}, opp: {} };
    PHASES.forEach(p => { m.phases[p] = { formation: '4-3-3', principles: [] }; m.roles[p] = {}; m.pos[p] = {}; });
    return m;
  }
  function addPrinciple(model, phase, trigger, action, note) {
    if (!model.phases[phase]) throw new Error('unknown phase ' + phase);
    if (!TRIGGERS.includes(trigger)) throw new Error('unknown trigger ' + trigger);
    if (!ACTIONS.includes(action)) throw new Error('unknown action ' + action);
    model.phases[phase].principles.push({ trigger, action, note: note || '' });
    return model;
  }
  const has = (model, phase, action) => model.phases[phase].principles.some(p => p.action === action);
  const anyHas = (model, action) => PHASES.some(p => has(model, p, action));

  // Cover behind the ball. Declared intent (a rest-defence principle) counts as declared, not verified.
  // A cover role counts only if that player STARTS deep (own half, x <= 40, outfield) in the shape of the phase where the role was set.
  // The app has no ball position, so this is a starting-position rule, not a claim about actual cover in play.
  const COVER_ROLES = ['holdingSix', 'coverDefender'];
  const COVER_MAX_X = 40;
  // Where each player starts in a phase: the formation slot, unless the coach dragged the player somewhere else.
  function effectivePositions(model, phase) {
    const base = POSITIONS[model.phases[phase].formation] || POSITIONS['4-3-3'];
    const moved = (model.pos && model.pos[phase]) || {};
    return base.map((pt, i) => moved[i] ? moved[i] : pt);
  }
  function coverRoles(model) {
    const valid = [], invalid = [];
    PHASES.forEach(p => {
      const pts = effectivePositions(model, p);
      Object.entries((model.roles && model.roles[p]) || {}).forEach(([i, r]) => {
        if (!COVER_ROLES.includes(r)) return;
        const pt = pts[+i];
        const ok = +i > 0 && pt && pt[0] <= COVER_MAX_X;
        (ok ? valid : invalid).push({ phase: p, player: +i + 1, role: r, x: pt ? pt[0] : null });
      });
    });
    return { valid, invalid };
  }
  // A role only counts on a slot where it makes sense: the sweeper keeper is slot 0 (the keeper), every other role is an outfield slot.
  const roleSlotOk = (role, i) => role === 'sweeperKeeper' ? +i === 0 : +i > 0;
  // Optional phase: roles are set per phase, so a scenario about build-up should only count a role set in build-up.
  const hasRole = (model, r, phase) => (phase ? [phase] : PHASES).some(p => Object.entries((model.roles && model.roles[p]) || {}).some(([i, role]) => role === r && roleSlotOk(r, i)));
  const misplacedRoles = (model) => { const out = []; PHASES.forEach(p => Object.entries((model.roles && model.roles[p]) || {}).forEach(([i, r]) => { if (ROLES[r] && !roleSlotOk(r, i)) out.push({ phase: p, player: +i + 1, role: r }); })); return out; };
  // Triggers that make sense for a defensive press: an opponent moment. Our own ball loss or ball win is not a pressing cue.
  const PRESS_TRIGGERS = ['backPass', 'poorTouch', 'wideReceiver', 'opponentTurns', 'keeperHolds', 'goalKick'];
  const hasPressTrigger = (model) => model.phases.defend.principles.some(p => p.action === 'press' && PRESS_TRIGGERS.includes(p.trigger));
  const coverDeclared = (model) => anyHas(model, 'restDefence');
  const coverProvided = (model) => coverDeclared(model) || coverRoles(model).valid.length > 0;
  const coverNote = (model) => coverRoles(model).invalid.map(c => 'Player ' + c.player + ' has the ' + ROLES[c.role].split(' (')[0].toLowerCase() + ' role in ' + c.phase + ' but starts in an advanced position in this shape. The app does not know where the ball is, so it cannot count this as cover.').join(' ');
  // Derive team traits (0..1) from the model.
  function normalize(model) { const m = emptyModel(); if (!model || typeof model !== 'object') return m; PHASES.forEach(p=>{ const ph=model.phases&&model.phases[p]; if(ph&&typeof ph==='object'){ if(ph.formation) m.phases[p].formation=ph.formation; if(Array.isArray(ph.principles)) m.phases[p].principles=ph.principles.filter(x=>x&&typeof x==='object'); } if(model.roles&&model.roles[p]) m.roles[p]=model.roles[p]; if(model.pos&&model.pos[p]) m.pos[p]=model.pos[p]; }); return m; }
  function traits(rawModel) { const model = normalize(rawModel);
    const f = FORMATIONS[model.phases.buildUp.formation] || FORMATIONS['4-3-3'];
    const fd = FORMATIONS[model.phases.defend.formation] || FORMATIONS['4-4-2'];
    const press = clamp(fd.pressBase + (has(model, 'defend', 'press') ? 0.25 : 0) - (has(model, 'defend', 'dropBlock') ? 0.3 : 0), 0, 1);
    const build = clamp(0.4 + (has(model, 'buildUp', 'playThrough') ? 0.25 : 0) - (has(model, 'buildUp', 'longBall') ? 0.2 : 0) + f.central * 0.1, 0, 1);
    const width = clamp(f.width + (has(model, 'attack', 'switchPlay') ? 0.15 : 0), 0, 1);
    const restDef = coverProvided(model) ? 0.75 : 0.35;
    const counterPress = anyHas(model, 'counterPress') ? 0.7 : 0.3;
    const counter = clamp(0.3 + (has(model, 'transAtt', 'directCounter') ? 0.45 : 0), 0, 1);
    const risk = clamp(0.5 + (press - 0.5) * 0.4 + (build - 0.5) * 0.3 - (restDef - 0.5) * 0.4 - (counterPress - 0.5) * 0.1, 0, 1);
    return { press, build, width, restDef, counterPress, counter, risk, fatigue: clamp(press * 0.6 + counterPress * 0.4, 0, 1) };
  }

  // Structured critique: finds contradictions and gaps; each item says WHY and what to try.
  const label = (a) => ({ restDefence: 'rest defence', longBall: 'long balls', switchPlay: 'switches of play', directCounter: 'direct counters' }[a] || a);
  function critique(rawModel, oppKey) { const model = normalize(rawModel);
    const out = [];
    const t = traits(model);
    const add = (sev, title, why, tryIt) => out.push({ severity: sev, title, why, tryIt });
    if (has(model, 'defend', 'press') && has(model, 'defend', 'dropBlock')) add('high', 'Press and drop block both set in defence', 'Players cannot follow two opposite triggers at once; the team splits into two lines.', 'Pick one default and give the other a specific trigger, e.g. press only after a back pass.');
    if (has(model, 'defend', 'press') && !coverProvided(model)) add('high', 'Pressing with no declared cover', 'If the press is bypassed, few players remain behind the ball and counters become shots.', 'Add a rest defence principle in the attack phase (2 to 3 players behind the ball line) or give a player the holding six or cover defender role.');
    if (has(model, 'buildUp', 'playThrough') && !has(model, 'buildUp', 'longBall') && model.phases.buildUp.principles.length === 1) add('low', 'Single build-up idea', 'Against a strong press you have no second option.', 'Add a bypass principle for when the press is high (long ball to a target or a third-man run).');
    if (has(model, 'transDef', 'counterPress') === false && !has(model, 'defend', 'dropBlock') && t.press > 0.6) add('med', 'No reaction to ball loss', 'High press without a counter-press or a retreat rule leaves the first 5 seconds undefined.', 'Add ballLoss trigger with counterPress, or retreat to shape.');
    if (model.phases.buildUp.principles.length + model.phases.defend.principles.length === 0) add('med', 'Empty core phases', 'Build-up and defence define identity; without them the sim uses defaults.', 'Add at least one principle with a trigger to each.');
    PHASES.forEach(p => model.phases[p].principles.forEach(pr => { if (!pr.note) { /* notes encourage reasoning */ } }));
    misplacedRoles(model).forEach(m => add('med', 'Role on the wrong kind of player', ROLES[m.role].split(' (')[0] + ' is set on player ' + m.player + ' in ' + m.phase + (m.role === 'sweeperKeeper' ? ', who is not the keeper.' : ', who is the keeper.'), m.role === 'sweeperKeeper' ? 'Give this role to player 1, the keeper.' : 'Give this role to an outfield player.'));
    if (has(model, 'defend', 'press') && !hasPressTrigger(model)) add('med', 'Press has no opponent cue', 'Your press is tied only to your own ball loss or win. Players then do not know which opponent moment to jump on.', 'Tie the press to an opponent moment such as a back pass or a poor touch.');
    if (coverNote(model)) add('med', 'Cover role on an advanced starting position', coverNote(model), 'Give the role to a player who starts deeper, or add a rest defence principle.');
    if (t.risk > 0.7) add('med', 'High-risk profile', 'Pressing plus risky build-up needs recovery cover and fitness; late-match drop-off grows.', 'Plan substitutions or a lower block for the last 15 minutes.');
    if (oppKey) {
      const o = OPPONENTS[oppKey];
      if (o) {
        if (o.weakness && !(o.weakness === 'restDefence' ? coverProvided(model) : anyHas(model, o.weakness))) add('med', 'No plan for ' + o.name + ' weakness', 'This opponent is vulnerable to ' + label(o.weakness) + ' and your model never uses it.', 'Add a principle using ' + label(o.weakness) + ' and re-run the stress test.');
        if (o.pressIntensity > 0.7 && !has(model, 'buildUp', 'longBall') && !has(model, 'buildUp', 'playThrough')) add('med', 'High press opponent, undefined build-up', 'You need a pre-planned way out of the press.', 'Choose playThrough with a trigger or a longBall bypass.');
      }
    }
    return out;
  }

  const api = { PHASES, FORMATIONS, POSITIONS, ROLES, ACTIONS, TRIGGERS, OPPONENTS, emptyModel, addPrinciple, traits, critique, has, anyHas, hasRole, roleSlotOk, misplacedRoles, hasPressTrigger, PRESS_TRIGGERS, effectivePositions, coverProvided, coverDeclared, coverRoles, coverNote };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.GMSim = api;
})(typeof self !== 'undefined' ? self : this);
