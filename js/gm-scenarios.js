/* Game Model stress tests. Deterministic, qualitative, explainable.
   Each scenario is a concrete situation against a visible opponent. We check whether YOUR principles and roles
   answer it, and show a step-by-step trace with the assumptions we made. There are no scores or win
   probabilities: real outcomes depend on player quality, context and execution, which this does not model. */
(function (root) {
  'use strict';
  const S = (typeof GMSim !== 'undefined') ? GMSim : require('./gm-sim.js');
  const roleSet = (m) => { const out = []; S.PHASES.forEach(p => Object.values(m.roles[p] || {}).forEach(r => out.push(r))); return out; };
  const hasRole = S.hasRole;
  const has = S.has, anyHas = S.anyHas;
  const withTrigger = (m, phase, action) => action === 'press' && phase === 'defend' ? S.hasPressTrigger(m) : m.phases[phase].principles.some(p => p.action === action && p.trigger);
  const GOAL_KICK_TRIGGERS = ['goalKick', 'keeperHolds'];
  const hasOn = (m, phase, action, triggers) => m.phases[phase].principles.some(p => p.action === action && triggers.includes(p.trigger));

  /* check = { id, question, pass(model), ifPass, ifFail, key } ; key=true means failure marks the scenario Exposed */
  const SCENARIOS = [
    { id: 'hp-buildup', lessons: ['l1-3', 'l4-114'], opp: 'highPress', title: 'Goal kick against a high press',
      situation: 'Their front three push up and mark your centre-backs and pivot. Your keeper has the ball.',
      assumptions: ['Their press is man-oriented on your first line.', 'Your players are comfortable on the ball under pressure (not assessed here).'],
      checks: [
        { id: 'exit', key: true, question: 'Do you have a planned way out of the press?', pass: m => hasOn(m, 'buildUp', 'playThrough', GOAL_KICK_TRIGGERS) || hasOn(m, 'buildUp', 'longBall', GOAL_KICK_TRIGGERS),
          ifPass: 'Your build-up names how the ball leaves the first line.', ifFail: 'Nothing in your build-up says how to beat the first line from a goal kick or when the keeper holds the ball, so players improvise and the keeper often has no safe option.' },
        { id: 'second', question: 'Do you have a second option if the first is closed?', pass: m => hasOn(m, 'buildUp', 'playThrough', GOAL_KICK_TRIGGERS) && hasOn(m, 'buildUp', 'longBall', GOAL_KICK_TRIGGERS),
          ifPass: 'You can switch between playing through and bypassing the press.', ifFail: 'With one option only, an opponent who learns it can take it away.' },
        { id: 'keeper', question: 'Is the keeper part of the plan?', pass: m => hasRole(m, 'sweeperKeeper', 'buildUp') || hasOn(m, 'buildUp', 'playThrough', GOAL_KICK_TRIGGERS),
          ifPass: 'The keeper is used to create a free player.', ifFail: 'The keeper is not used, so you play with ten against their press.' } ] },
    { id: 'lb-patience', lessons: ['l7-4'], opp: 'lowBlock', title: 'Possession against a low block',
      situation: 'They sit deep in two compact lines and leave the wide areas open. You have the ball in their half.',
      assumptions: ['They stay compact and wait for a mistake rather than pressing.', 'You have a lot of the ball; the question is what you do with it.'],
      checks: [
        { id: 'width', key: true, question: 'Do you move them sideways (switch or overload)?', pass: m => has(m, 'attack', 'switchPlay') || has(m, 'attack', 'overload'),
          ifPass: 'Moving the ball side to side stretches their lines and opens gaps.', ifFail: 'Without a way to move them, you pass in front of the block and they never have to break shape.' },
        { id: 'width-roles', question: 'Do you have players who stay wide?', pass: m => hasRole(m, 'widePlayer', 'attack') || S.FORMATIONS[m.phases.attack.formation].width >= 0.7,
          ifPass: 'Width is provided by roles or by the shape.', ifFail: 'Nobody holds the width, so the block can stay narrow.' },
        { id: 'rd', question: 'Is the counter-attack against you covered while you attack?', pass: m => S.coverProvided(m),
          ifPass: 'You keep players behind the ball for when it is lost.', ifFail: 'Nothing says who stays back, so if you lose the ball with many players forward, their first pass could reach open space.' } ] },
    { id: 'ct-loss', lessons: ['l1-4', 'l4-12'], opp: 'counter', title: 'You lose the ball in their half against a counter-attacking team',
      situation: 'They want to win it and break at pace into the space behind your midfield.',
      assumptions: ['They have at least one fast forward.', 'You lose the ball high up the pitch.'],
      checks: [
        { id: 'react', key: true, question: 'Do you have a rule for the first five seconds after losing it?', pass: m => has(m, 'transDef', 'counterPress') || has(m, 'transDef', 'restDefence') || has(m, 'attack', 'restDefence') || has(m, 'defend', 'dropBlock'),
          ifPass: 'Your team knows whether to press the ball or retreat.', ifFail: 'No rule for losing it: some players chase, some drop, and gaps appear between them.' },
        { id: 'cover', key: true, question: 'Does your model declare cover for when the ball is lost?', pass: m => S.coverProvided(m),
          ifPass: 'On paper (declared in your principles or roles, not verified in play), players stay back if the press is beaten.', ifFail: 'Nothing in your model keeps players back if the counter-press is beaten, so the break could meet your last line.' },
        { id: 'pairing', question: 'Does the counter-press match the cover?', pass: m => !has(m, 'transDef', 'counterPress') || S.coverProvided(m),
          ifPass: 'Pressing and covering work together.', ifFail: 'Counter-press without rest defence is a high-risk bet on winning the ball in seconds.' } ] },
    { id: 'pos-press', lessons: ['l1-2', 'l4-12'], opp: 'possession', title: 'Defending against a patient possession team',
      situation: 'They circulate the ball slowly with short passes and wait for you to move out of shape.',
      assumptions: ['They are comfortable on the ball and will not panic under pressure.', 'You do not have the ball most of the time.'],
      checks: [
        { id: 'trigger', key: true, question: 'Does your press have specific triggers?', pass: m => withTrigger(m, 'defend', 'press') || has(m, 'defend', 'dropBlock'),
          ifPass: 'You press at chosen moments or hold a shape; both are clear.', ifFail: 'Without a trigger, pressing becomes random chasing that opens passing lanes.' },
        { id: 'leader', question: 'Is it clear who starts the press?', pass: m => hasRole(m, 'pressLeader', 'defend') || has(m, 'defend', 'dropBlock'),
          ifPass: 'A first presser is named, so the others can follow.', ifFail: 'Nobody is named to go first, so the press starts late or in pieces.' },
        { id: 'win', question: 'Is there a plan for when you win the ball?', pass: m => has(m, 'transAtt', 'directCounter') || has(m, 'transAtt', 'holdPossession'),
          ifPass: 'You know whether to go direct or keep it.', ifFail: 'When you win it there is no plan, and you give it straight back.' } ] },
    { id: 'late-game', lessons: ['l1-2'], applies: m => has(m, 'defend', 'press') || anyHas(m, 'counterPress'), naText: 'Your model has no press or counter-press, so a high-intensity plan is not something it relies on. Add one to test how it holds up when tired.', opp: 'highPress', title: 'Minute 75 of a high-intensity plan',
      situation: 'You press and counter-press all game. Players are tired and the distances between lines grow.',
      assumptions: ['Fitness level is not known to the app. This checks only whether you planned for tiredness.'],
      checks: [
        { id: 'plan-b', key: true, question: 'Do you have a lower-intensity version of the model?', pass: m => !(has(m, 'defend', 'press') && has(m, 'transDef', 'counterPress')) || has(m, 'defend', 'dropBlock') || has(m, 'attack', 'holdPossession'),
          ifPass: 'You do not depend on full intensity for 90 minutes, or you have a fallback.', ifFail: 'Pressing and counter-pressing with no fallback means the plan breaks down late in the game.' } ] },
    { id: 'lead-80', lessons: ['l1-4'], opp: 'possession', title: 'Leading 1-0 in the 80th minute',
      situation: 'You are ahead. They push players forward and chase the equaliser; your players are tired.',
      assumptions: ['The lead is one goal.', 'The question is whether your model changes with the game state or plays the same way regardless.'],
      checks: [
        { id: 'state', key: true, question: 'Does your model have a way to protect a lead?', pass: m => has(m, 'defend', 'dropBlock') || has(m, 'attack', 'holdPossession') || has(m, 'transAtt', 'holdPossession'),
          ifPass: 'You can lower risk by sitting deeper or keeping the ball.', ifFail: 'Your model plays the same way at 1-0 as at 0-0, so you take the same risks late on.' },
        { id: 'exit', question: 'Do you have a safe way to leave your own half?', pass: m => has(m, 'buildUp', 'longBall') || has(m, 'transAtt', 'directCounter') || has(m, 'buildUp', 'playThrough'),
          ifPass: 'You have a way to relieve pressure.', ifFail: 'No relief option, so they keep the ball in your half.' } ] },
  ];

  function runScenario(model, sc) {
    if (sc.applies && !sc.applies(model)) {
      return { id: sc.id, lessons: sc.lessons || [], title: sc.title, opp: sc.opp, status: 'na',
        steps: [{ n: 1, label: 'Situation', text: sc.situation }, { n: 2, label: 'Does this apply to your model?', text: sc.naText }],
        assumptions: sc.assumptions, toFix: [], note: 'Not tested: the situation assumes something your model does not do. No answer is claimed either way.' };
    }
    const note = S.coverNote(model);
    const results = sc.checks.map(c => { const ok = !!c.pass(model); return { id: c.id, question: c.question, ok, key: !!c.key, text: (ok ? c.ifPass : c.ifFail) + (!ok && note && /cover|rest defence|stays back|keeps players back/i.test(c.question + c.ifFail) ? ' ' + note : '') }; });
    const keyFail = results.some(r => r.key && !r.ok);
    const failed = results.filter(r => !r.ok).length;
    const status = keyFail ? 'exposed' : failed ? 'partial' : 'covered';
    const steps = [
      { n: 1, label: 'Situation', text: sc.situation },
      ...results.map((r, i) => ({ n: i + 2, label: r.question, ok: r.ok, text: r.text }))
    ];
    const changes = results.filter(r => !r.ok).map(r => r.question);
    return { id: sc.id, lessons: sc.lessons || [], title: sc.title, opp: sc.opp, status, steps, assumptions: sc.assumptions, toFix: changes,
      note: 'Qualitative check of your written principles and starting shape. It does not know where the ball or the players are during play, and it does not say how likely you are to win.' };
  }
  const runAll = (model) => SCENARIOS.map(sc => runScenario(model, sc));
  const api = { SCENARIOS, runScenario, runAll, hasRole };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.GMScenarios = api;
})(typeof self !== 'undefined' ? self : this);
