/* Match Review engine (Nov 25 2026, Instinct). Pure logic, no DOM.
   Separates: 1) OBSERVED facts (derived from logged events only), 2) INTERPRETATION (the coach's claim
   plus an alternative and what would disprove it), 3) INTENDED principle (from the Game Model text),
   4) NEXT TRAINING ACTION (authored templates). Rules are hand-written heuristics, not validated analysis.
   Reads pitchcraft.match.v1 and pitchcraft.model.v1 only; writes only pitchcraft.matchreview.v1. */

const REVIEW_KEY = "pitchcraft.matchreview.v1";
const REVIEW_MIN_EVENTS = 10;
function reviewEventId(ts, e) {
  const s = `${ts}|${e.type}|${e.team}|${e.minute}`;
  let h = 0x811c9dc5;
  for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 0x01000193) >>> 0; }
  return h.toString(16);
}

const REVIEW_PROBLEMS = [
  { id: "turnovers", label: "We lose the ball too often in midfield or the final third",
    test: (f) => f.us.turnover >= 3,
    principleHint: "transition", measure: "Turnovers by us per match (same logging method), and how many were followed by an opponent chance",
    session: {
      params: [{ id: "touches", label: "Touch limit in the opposed block", value: 2 }, { id: "secs", label: "Counterpress window (seconds)", value: 5 }],
      title: "Secure the ball under pressure, then counterpress",
      steps: [
        { stage: "Unopposed", form: "Passing patterns in a 20x20 grid with one body-shape rule (open the hips before receiving)", mins: 10, points: ["Scan before the ball arrives", "Receive on the back foot"] },
        { stage: "Opposed", form: "4v2 rondo, {touches} touches max; the pair who lose the ball counterpress for up to {secs} seconds, then decide whether to keep pressing or recover", mins: 15, points: ["Closest player presses at once", "Others cut passing lanes"] },
        { stage: "Game-like", form: "6v6+2 in a 40x30 zone with a goal: if you lose it, counterpress for up to {secs} seconds, then press on only if cover is set, otherwise recover", mins: 20, points: ["Rest defence stays behind the ball", "Decide: press or recover"] },
      ],
      constraint: "Exercise rule: {touches}-touch limit and a {secs}-second counterpress window make the problem appear often. They are practice rules, not tactical laws. Loosen them if players cannot show the problem or cannot solve it." },
  },
  { id: "rest-defence", label: "We concede chances right after we lose the ball",
    test: (f) => f.them.chance + f.them.shot >= 3 && f.us.turnover >= 2,
    principleHint: "transition", measure: "Opponent shots within 10 seconds of our turnover (count from video or live notes)",
    session: {
      params: [{ id: "weight", label: "Counter-goal value", value: 2 }, { id: "secs", label: "Counter window (seconds)", value: 8 }],
      title: "Rest defence and first reaction after losing the ball",
      steps: [
        { stage: "Unopposed", form: "Walk-through of the shape: who stays behind the ball for each attacking pattern", mins: 10, points: ["Name the two or three rest-defence players", "Hold distance to the opponent's forwards"] },
        { stage: "Opposed", form: "8v6 attack against a defence plus two counter-attackers on turnover", mins: 15, points: ["Cover the central lane first", "Delay, do not dive in"] },
        { stage: "Game-like", form: "Small-sided game where a goal scored within {secs} seconds of a turnover counts {weight} goals", mins: 20, points: ["Communication from the deepest player", "Decide who presses the ball"] },
      ],
      constraint: "Exercise rule: a counter goal within {secs} seconds counts {weight}. It exaggerates the cost of poor rest defence so players notice it. It is a practice rule, not a law of the game, so lower it if players only defend deep." },
  },
  { id: "press-no-win", label: "Our pressing is not winning the ball",
    test: (f) => f.us.press <= 1 && f.them.linebreak >= 2,
    principleHint: "defence", measure: "Press won and opponent line-breaks per match",
    session: {
      params: [{ id: "points", label: "Points for a ball won in their half", value: 1 }],
      title: "Pressing triggers and cover shadow",
      steps: [
        { stage: "Unopposed", form: "Shadow press in shape: move as a unit to a coach's cue", mins: 10, points: ["Curved run", "Distance between lines"] },
        { stage: "Opposed", form: "7v5 build-up against pressing: trigger on a back pass or poor first touch", mins: 20, points: ["Press together or not at all", "Block the pass back inside"] },
        { stage: "Game-like", form: "Full-side game with {points} point(s) for a ball won in the opponent's half", mins: 20, points: ["Rest defence", "Switch off if the trigger is gone"] },
      ],
      constraint: "Exercise rule: points only count when the press starts from a trigger your team has named. It trains the habit of pressing together on a cue; it is not a rule that every press needs a trigger in matches." },
  },
  { id: "low-block", label: "We cannot create chances against a deep block",
    test: (f) => f.us.shot + f.us.chance <= 2 && f.zones.us.attacking >= f.zones.us.middle,
    principleHint: "attack", measure: "Our chances created and entries into the box per match",
    session: {
      params: [{ id: "switches", label: "Switches of play required before a goal counts", value: 1 }],
      title: "Breaking a low block",
      steps: [
        { stage: "Unopposed", form: "Rotations to overload one side and switch play", mins: 10, points: ["Third-man runs", "Pin the line, then switch"] },
        { stage: "Opposed", form: "8v8 + keeper: attackers vs compact block, a goal counts only after {switches} switch(es) of play", mins: 20, points: ["Patience", "Receive between the lines"] },
        { stage: "Game-like", form: "11v9 half-pitch, defenders limited to their zone", mins: 20, points: ["Crosses and cut-backs", "Rest defence vs counter"] },
      ],
      constraint: "Exercise rule: {switches} switch(es) before a goal counts. It forces patience against a deep block; it is a practice rule, not a statement that goals after quick attacks are bad." },
  },
  { id: "unclear", label: "Something felt wrong but the log does not show it yet",
    test: () => true,
    principleHint: "identity", measure: "Add one agreed event type to log in the next match (for example: ball lost under pressure)",
    session: {
      params: [],
      title: "Observation plan before a training decision",
      steps: [
        { stage: "Plan", form: "Choose one behaviour to log in the next match and who logs it", mins: 10, points: ["Observable behaviour, not feelings", "Same method each match"] },
      ],
      constraint: "Do not change training until the next log gives evidence" },
  },
];

const MatchReviewEngine = {
  problems: REVIEW_PROBLEMS,
  state: { reviews: [] },
  load() {
    try {
      const s = JSON.parse(localStorage.getItem(REVIEW_KEY));
      this.state = s && Array.isArray(s.reviews) ? { reviews: s.reviews.slice(0, 30) } : { reviews: [] };
    } catch { this.state = { reviews: [] }; }
  },
  save() { this.state.reviews = this.state.reviews.slice(0, 30); localStorage.setItem(REVIEW_KEY, JSON.stringify(this.state)); },
  /* Observed facts from logged events only. Never infer causes. */
  facts(events) {
    const evs = (Array.isArray(events) ? events : []).filter(e=>e&&typeof e==="object"&&(e.team==="us"||e.team==="them"));
    const blank = () => ({ goal: 0, shot: 0, chance: 0, pass: 0, linebreak: 0, cross: 0, turnover: 0, tackle: 0, recovery: 0, press: 0 });
    const us = blank(), them = blank();
    const half = { 1: { us: 0, them: 0 }, 2: { us: 0, them: 0 } };
    const zones = { us: { defensive: 0, middle: 0, attacking: 0 }, them: { defensive: 0, middle: 0, attacking: 0 } };
    for (const e of evs) {
      const side = e.team === "them" ? them : us, key = e.team === "them" ? "them" : "us";
      if (e.type in side) side[e.type]++;
      half[e.period === 2 ? 2 : 1][key]++;
      if (Number.isFinite(e.x)) zones[key][e.x < 33.3 ? "defensive" : e.x < 66.7 ? "middle" : "attacking"]++;
    }
    const n = evs.length;
    /* Log identity: each event carries its creation time (web "t", native "time"). Hash of time+type+team+minute, so a later
       log that still contains these events is the same match log. Events without a time are left out (no identity). */
    const ids = [];
    for (const e of evs) {
      const ts = Number(e.t || e.time);
      if (ts > 0) ids.push(reviewEventId(ts, e));
    }
    return { n, us, them, half, zones, ids, enough: n >= REVIEW_MIN_EVENTS,
      caution: n >= REVIEW_MIN_EVENTS ? "" : `Only ${n} events are logged (need about ${REVIEW_MIN_EVENTS}). Treat any pattern as a question to check, not a finding.` };
  },
  /* Which problems the facts support (not proof). The coach still chooses.
     No events, no suggestion: below REVIEW_MIN_EVENTS the log cannot support any problem
     (bugfix-k Java fix, ported here 4 Dec 2026; the low-block rule is vacuously true on
     all-zero counts). */
  suggest(facts) {
    if (!facts || !facts.us || !facts.them || (facts.n || 0) < REVIEW_MIN_EVENTS) return [];
    return REVIEW_PROBLEMS.filter(p => p.id !== "unclear" && p.test(facts)).map(p => p.id);
  },
  /* Find principle lines in the Game Model text relevant to the problem. Returns the coach's own words. */
  principles(modelText, problemId) {
    const p = REVIEW_PROBLEMS.find(x => x.id === problemId);
    const text = (modelText && typeof modelText === "object") ? modelText : {};
    const phase = p ? p.principleHint : "";
    const map = { transition: ["transitions", "transition"], defence: ["defence", "defending"], attack: ["attack"], identity: ["identity", "build"] };
    const keys = map[phase] || [];
    const out = [];
    for (const k of Object.keys(text)) if (keys.includes(k) && String(text[k] || "").trim()) out.push({ phase: k, text: String(text[k]).trim().slice(0, 600) });
    return out;
  },
  /* Practice parameters: defaults from the template, overridden by the coach (whole numbers 1-60). */
  resolveParams(p, given) {
    const out = {};
    for (const d of (p.session.params || [])) {
      const v = given && Number(given[d.id]);
      out[d.id] = Number.isInteger(v) && v >= 1 && v <= 60 ? v : d.value;
    }
    return out;
  },
  fill(text, params) { return String(text).replace(/\{(\w+)\}/g, (m, k) => (k in params ? params[k] : m)); },
  /* Render steps, exercise rule and the optional comparison note for a problem with chosen parameters. */
  render(p, params, interp, alt) {
    const compare = p.id === "unclear" ? "" :
      " Optional comparison: run the block twice, once with the condition your interpretation names and once with the rival's. Keep players, area, rules and duration the same so the blocks are comparable. Two short blocks are an observation to discuss, not a controlled test.";
    return {
      title: p.session.title,
      steps: p.session.steps.map(st => ({ ...st, form: this.fill(st.form, params).replace(/\.?$/, ".") + (st.stage === "Opposed" ? compare : "") })),
      constraint: this.fill(p.session.constraint, params),
      matched: p.id === "unclear" ? [] : ["same players", "same area and numbers", "same rules and duration", "same coaching prompts"],
      template: "Authored template for the problem type. The linked notes come from your own text; the numbers are editable practice settings, not rules of the game. Adapt to age, level and numbers.",
    };
  },
  /* Change the practice settings of a saved review and re-render its session. */
  setParams(id, given) {
    const r = this.state.reviews.find(x => x.id === id);
    if (!r) throw new Error("Review not found");
    const p = REVIEW_PROBLEMS.find(x => x.id === r.problemId);
    r.params = this.resolveParams(p, given);
    const fresh = this.render(p, r.params, r.interpretation, r.alternative);
    r.action = Object.assign(r.action, fresh);
    this.save();
    return r;
  },
  /* Draft for the Session Designer (contract: SessionDesign.importDraft(draft), version 1). Steps are text-only outlines
     with no drillId, so they must not be presented as verified game forms. Throws if a required field is too short. */
  toSessionDraft(r, extra) {
    const x = extra || {};
    const problem = String(r.problem || "").trim(), principle = String(r.principle || "").trim();
    if (problem.length < 12) throw new Error("The problem needs at least 12 characters.");
    if (principle.length < 8) throw new Error("Write the intended principle (at least 8 characters) before sending this to the Session Designer.");
    const steps = r.action.steps.map(st => ({
      name: st.stage,
      minutes: st.mins,
      detail: st.form + (st.points && st.points.length ? " Coaching points: " + st.points.join("; ") + "." : "") + (st.stage === "Opposed" ? " " + r.action.constraint : ""),
    }));
    const draft = {
      version: 1, source: "match-review:" + r.id, problem, principle,
      interpretation: r.interpretation, rival: String(r.alternative || "").slice(0, 600), disconfirming: String(r.disprove || "").slice(0, 600), measure: String(r.action.measure || "").slice(0, 300),
      approach: "ladder", minutes: steps.reduce((n, st) => n + (Number(st.minutes) || 0), 0), steps,
    };
    if (x.band && String(x.band).trim()) draft.band = String(x.band).trim().slice(0, 40);
    if (Number(x.squad) >= 1) draft.squad = Math.min(60, Math.floor(Number(x.squad)));
    return draft;
  },
  /* Completeness check. BLOCKING only for missing structure (interpretation, a rival explanation, what would
     disprove it) or a named problem the facts do not support (same thresholds suggest() uses; only on a log
     of at least REVIEW_MIN_EVENTS — a smaller log cannot adjudicate anything). Everything else is a WARNING
     prompt: a small log, causal wording or absolutes are not banned, they are labelled so the coach decides. */
  check(input) { input = input || {};
    const flags = [], warnings = [];
    const interp = String(input.interpretation || "").trim();
    const alt = String(input.alternative || "").trim();
    const disprove = String(input.disprove || "").trim();
    const f = input.facts || { n: 0, enough: false };
    if (interp.length < 10) flags.push({ id: "interp", msg: "Write what you think is happening." });
    if (alt.length < 10) flags.push({ id: "alt", msg: "Write one rival explanation for the same events." });
    if (disprove.length < 10) flags.push({ id: "disprove", msg: "Write what you would see if your interpretation were wrong." });
    /* The named problem must be consistent with the facts object. A foreign facts object that
       the problem test cannot read is not blocked: it cannot be adjudicated. */
    const named = input.problemId && REVIEW_PROBLEMS.find(x => x.id === input.problemId);
    if (named && named.id !== "unclear" && (f.n || 0) >= REVIEW_MIN_EVENTS) {
      let supported = true;
      try { supported = !!named.test(f); } catch { supported = true; }
      if (!supported) flags.push({ id: "claim-mismatch", msg: `Your log does not show ${named.label}. Pick the problem the log supports, or log more events.` });
    }
    /* Copy-pasting the interpretation into the rival field passes the length gate but leaves no rival. */
    const norm = (t) => t.toLowerCase().replace(/[^a-z0-9äöüß ]+/g, " ").replace(/\s+/g, " ").trim();
    if (alt.length >= 10 && interp.length >= 10 && norm(alt) === norm(interp)) flags.push({ id: "alt-same", msg: "The rival explanation repeats your interpretation. Write a different explanation for the same events." });
    if (disprove.length >= 10 && interp.length >= 10 && (norm(disprove) === norm(interp) || norm(disprove) === norm(alt))) flags.push({ id: "disprove-same", msg: "What would show you are wrong repeats another field. Describe what you would observe instead." });
    if (/\b(because|caused|due to|the reason)\b/i.test(interp)) warnings.push({ id: "cause", msg: f.enough ? "Your wording claims a cause. Event counts alone cannot show cause, so treat it as a hypothesis to test." : "Your wording claims a cause and the log is small, so it is a hypothesis to test." });
    if (/\b(always|never|every time)\b/i.test(interp)) warnings.push({ id: "absolute", msg: "You used an absolute word. Check it against the full log or video before relying on it." });
    if (!String(input.principle || "").trim()) warnings.push({ id: "principle", msg: "No intended principle written, so a review cannot separate a model problem from an execution problem." });
    if (!f.enough) warnings.push({ id: "small", msg: f.caution || "Small log." });
    return { ok: flags.length === 0, flags, warnings };
  },
  /* Expert evaluation guides, ported verbatim from js/lab.js CHALLENGES[].evaluate: the
     self-mark rubric for a review. A self-mark, labelled as such — never an expert grade. */
  selfMarkGuides: [
    { id: "ch1", title: "The bypassed press",
      situation: "You press high with your forwards. The opponent's six drops between the centre-backs and every pass over your first line releases their 8 into the pocket. You're chasing shadows — but your players ARE running.",
      evaluate: ["Was your diagnosis structural (chain doesn't shift, lane into the pocket uncovered) rather than 'they need to run more'?",
        "Did you fix the first line (striker curves run to block the drop pass) or the second line (pivots mark the pocket)?",
        "Did you plan the failed case — rest defence for when the bypass comes?",
        "Strong answers retrain it with a conditioned game, e.g. pressing starts only on the drop-pass trigger (Seeger 1.5.5)."] },
    { id: "ch2", title: "Low block, no space",
      situation: "You dominate the ball 70%, opponent defends a 5-3-2 deep block. Your team recycles endlessly between the centre-backs. Chances: one deflected shot. The crowd is frustrated; your captain wants you to 'just cross more'.",
      evaluate: ["Did you name the real problem — no qualitative or dynamic superiority against a settled block, not lack of crosses?",
        "Did you propose creating gaps: overloads on one side, third-man combinations, a deep-lying runner between the lines, second-ball structure for recycle-and-switch?",
        "Did you address patience and game states (a 0-0 block is also an achievement for them)?",
        "Weak answers add crosses into a packed box — more of what already fails."] },
    { id: "ch3", title: "The counter-attack trade",
      situation: "Your team scores a lot — but has also conceded 8 goals in 5 matches from their own attacking corners and high losses. Your striker wants freedom to roam; your centre-backs are slow.",
      evaluate: ["Did you separate the two leaks: set-piece rest defence and open-play counterpressing?",
        "Did you design rest defence (e.g. 3 behind the ball, one holding midfielder always at halfway) instead of 'everyone get back'?",
        "Did you connect the striker's role to the loss moments (first defender on a lost ball, or first presser on the keeper)?",
        "Strong answers accept trade-offs consciously: how much risk is the game state worth?"] },
  ],
  /* The guide for a review problem id, or null when no guide fits. */
  selfMarkGuide(problemId) {
    const id = problemId === "press-no-win" ? "ch1" : problemId === "low-block" ? "ch2"
      : (problemId === "turnovers" || problemId === "rest-defence") ? "ch3" : null;
    return id ? this.selfMarkGuides.find(g => g.id === id) : null;
  },
  /* Store the learner's self-mark against the expert guide on a saved review: one boolean
     per guide item, in order. Throws when the review is unknown, no guide fits its problem,
     or the mark does not cover every guide item. */
  selfMark(id, checked, now = Date.now()) {
    const r = this.state.reviews.find(x => x.id === id);
    if (!r) throw new Error("Review not found");
    const guide = this.selfMarkGuide(r.problemId);
    if (!guide) throw new Error("No expert guide fits this review's problem, so there is nothing to mark against.");
    if (!Array.isArray(checked) || checked.length !== guide.evaluate.length) {
      throw new Error(`Mark every guide point (${guide.evaluate.length} points) before saving.`);
    }
    const met = checked.filter(Boolean).length;
    r.selfMark = { guideId: guide.id, checked: met, total: guide.evaluate.length, at: now };
    this.save();
    return r;
  },
  /* Build the review record and a training action linked to this coach's problem, interpretation and rival. */
  build(input, now = Date.now()) {
    const c = this.check(input);
    if (!c.ok) { const e = new Error(c.flags.map(f => f.msg).join(" ")); e.flags = c.flags; throw e; }
    const p = REVIEW_PROBLEMS.find(x => x.id === input.problemId);
    if (!p) throw new Error("Choose the coaching problem first.");
    const clip = (v, n) => String(v || "").trim().slice(0, n);
    const interp = clip(input.interpretation, 800), alt = clip(input.alternative, 600), dis = clip(input.disprove, 600), prin = clip(input.principle, 600);
    const f = input.facts;
    /* low-block counts shots plus chances, the same measure the suggestion and the planned measure use */
    const k = { turnovers: ["us", ["turnover"], "turnovers"], "rest-defence": ["them", ["shot"], "opponent shots"], "press-no-win": ["us", ["press"], "presses won"], "low-block": ["us", ["shot", "chance"], "shots and chances"] }[p.id];
    const baseline = k ? `${k[1].reduce((n, t) => n + (f[k[0]][t] || 0), 0)} ${k[2]} in ${f.n} logged events` : `${f.n} logged events`;
    const params = this.resolveParams(p, input.params);
    const action = this.render(p, params, interp, alt);
    const r = {
      id: `mr-${now}-${Math.random().toString(36).slice(2, 6)}`, at: now, status: "open",
      problemId: p.id, problem: p.label,
      observed: { n: f.n, us: f.us, them: f.them, half: f.half, zones: f.zones, caution: f.caution, ids: f.ids || [] },
      principle: prin, interpretation: interp, alternative: alt, disprove: dis,
      warnings: c.warnings,
      params, action: Object.assign(action, {
        measure: p.measure,
        linked: {
          principle: prin || "(none written)",
          testA: "Look for this if your interpretation is right: " + interp,
          testB: "Look for this if the rival is right: " + alt,
          against: "Count against your interpretation if: " + dis,
          baseline: "Baseline from the log: " + baseline,
        },
      }),
      followUp: null,
    };
    this.state.reviews.unshift(r);
    this.save();
    return r;
  },
  /* Next match: compare the planned measure using the same event counts. */
  followUp(id, newFacts, coachNote, now = Date.now()) {
    const r = this.state.reviews.find(x => x.id === id);
    if (!r) throw new Error("Review not found");
    const keyOf = { turnovers: ["us", ["turnover"]], "rest-defence": ["them", ["shot"]], "press-no-win": ["us", ["press"]], "low-block": ["us", ["shot", "chance"]] }[r.problemId];
    /* Identity, not counts: different matches can have identical counts. Refuse only when the current log still contains
       events the review was built from. Reviews without stored identity are compared with a caveat. */
    const oldIds = Array.isArray(r.observed.ids) ? r.observed.ids : null;
    const hasIdentity = !!oldIds && oldIds.length > 0;
    if (hasIdentity) {
      const now = new Set(newFacts.ids || []);
      if (oldIds.some(i => now.has(i))) throw new Error("The current Match Study log still contains events this review was built from, so it is the same match log. Clear it or log the next match, then compare.");
    }
    const identityNote = hasIdentity ? "" : " This review has no stored log identity, so the app cannot tell whether the log is a new match. Check that it is before you read the difference.";
    let line = "No automatic comparison for this problem. Compare using the planned measure.";
    if (keyOf) {
      const sum = (o) => keyOf[1].reduce((n, t) => n + ((o[keyOf[0]] || {})[t] || 0), 0);
      const before = sum(r.observed), after = sum(newFacts);
      const what = keyOf[1].length > 1 ? "shots and chances" : keyOf[1][0];
      const small = !(r.observed.n >= REVIEW_MIN_EVENTS && newFacts.n >= REVIEW_MIN_EVENTS);
      line = `${keyOf[0] === "us" ? "Our" : "Opponent"} ${what} count: ${before} before, ${after} now. ` +
        (small ? "At least one log is small, so this difference is not reliable evidence of change." : "Compare also opponent, game state and who played; a different count does not prove the training worked.");
    }
    r.followUp = { at: now, comparison: line + identityNote, note: String(coachNote || "").slice(0, 600), n: newFacts.n };
    r.status = "followed-up";
    this.save();
    return r;
  },
  coachSummary(r) {
    return `Match review. Problem: ${r.problem}. Observed (logged only, ${r.observed.n} events): us ${JSON.stringify(r.observed.us)}, them ${JSON.stringify(r.observed.them)}. Intended principle: ${r.principle}. Coach interpretation: ${r.interpretation}. Alternative: ${r.alternative}. Would disprove: ${r.disprove}. Planned training: ${r.action.title}. Challenge the interpretation and say what you would log next.`;
  },
};
