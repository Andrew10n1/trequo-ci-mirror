/* Session Designer: turn an observed problem into a coherent training session
   (added 2026-11-25, Instinct).
   Engine (SessionDesign) is pure and DOM-free so node tests can drive it;
   renderSessionDesign is the page. Connections to drills and lessons come from
   js/drill-links.js; source citations refer to curriculum lessons and the books
   they were extracted from. Guidance not stated in a source is labelled
   "coaching heuristic" in the UI — never presented as verified doctrine. */

const SD_KEY = "pitchcraft.sessiondesign.v1";

/* Age bands, youngest to oldest. The bands themselves follow the curriculum's
   age-stage material (l4-10 "The Age Bands", l4-18 "The Development Ladder"); the numeric block-length suggestions are
   coaching heuristics and are labelled as such in the UI. */
const SD_AGE_BANDS = [
  { id: "u9", label: "U8–U10", maxBlock: 12, note: "A ball for every child, many small games." },
  { id: "u11", label: "U11–U13", maxBlock: 15, note: "Small-sided games remain the development engine (l4-3)." },
  { id: "u15", label: "U14–U16", maxBlock: 20, note: "Full themes, longer opposed work; keep games representative (l6-3)." },
  { id: "adult", label: "U17+ / Adult", maxBlock: 25, note: "Phase-of-play and tactical periodization scales (l7-2)." },
];

/* Session shapes. Neither is "the right way": the curriculum teaches game-based
   design (Seeger l3-1, Wein l4-19, guided discovery l4-8, the correction cycle
   l4-21) and also when explicit practice earns its place (l6-6, l4-9).
   The designer supports both and says when one fights the problem. */
const SD_APPROACHES = {
  "game-first": {
    label: "Game first (diagnose → correct → replay)",
    source: "Seeger, “Spielnahes Fußballtraining” (l3-1) · correction cycle (l4-21) · Wein, decisions before techniques (l4-19)",
    bestFor: "Decision-making, game-reading and behaviour problems — the game itself is the teacher.",
    steps: ["activation", "game", "correct", "replay"],
  },
  "ladder": {
    label: "Progression ladder (technique → opposed → game)",
    source: "l6-6 “Playing versus Practicing” · l4-9 “IDEA and Shaping”",
    bestFor: "The group lacks the technique to attempt the behaviour at all — groove it, then pressure it, then play.",
    steps: ["activation", "technique", "skill", "game"],
  },
};

const SD_STAGE_META = {
  activation: { label: "Activation", color: "#4aa8ff", kind: "warmup" },
  technique: { label: "Unopposed technique", color: "#2fe37a", kind: "drill", stage: "technique" },
  skill: { label: "Opposed skill", color: "#d4f74a", kind: "drill", stage: "skill" },
  game: { label: "Game form", color: "#ff8a3d", kind: "drill", stage: "game" },
  correct: { label: "Correction step", color: "#d4f74a", kind: "drill", stage: "skill" },
  replay: { label: "Replay the game", color: "#ff8a3d", kind: "replay" },
};

const SessionDesign = {
  plans: [],
  reviews: [],
  load() {
    try {
      const d = JSON.parse(localStorage.getItem(SD_KEY));
      if (d) { this.plans = Array.isArray(d.plans) ? d.plans : []; this.reviews = Array.isArray(d.reviews) ? d.reviews : []; }
    } catch {}
  },
  save() { localStorage.setItem(SD_KEY, JSON.stringify({ plans: this.plans.slice(-10), reviews: this.reviews.slice(-30) })); },

  band(id) { return SD_AGE_BANDS.find(b => b.id === id) || SD_AGE_BANDS[1]; },

  /* Rank drills for a problem. Returns [{id, score, entry}] using DRILLS data
     for display fields. Filters by age band and squad size unless relaxed. */
  rankDrills(problemText, opts = {}) {
    const tags = DrillLinks.problemTags(problemText);
    const drills = typeof DRILLS !== "undefined" ? DRILLS : [];
    const relaxed = !!opts.relaxed;
    return DrillLinks.forProblems(tags)
      .map(({ id, hits, entry }) => {
        const drill = drills.find(d => d.id === id);
        if (!drill) return null;
        let score = hits * 2;
        if (opts.stage && entry.stages.includes(opts.stage)) score += 3;
        if (entry.stages.includes("game")) score += 1; // representative forms first (Seeger)
        return { id, score, entry, drill };
      })
      .filter(Boolean)
      .filter(r => relaxed || this.fitsAge(r.entry, opts.band))
      .filter(r => relaxed || this.fitsSquad(r.drill, opts.squad))
      .sort((a, b) => b.score - a.score || a.id.localeCompare(b.id));
  },

  fitsAge(entry, bandId) {
    if (!bandId) return true;
    const order = DRILL_AGE_BANDS;
    return order.indexOf(entry.ageFrom) <= order.indexOf(bandId);
  },

  fitsSquad(drill, squad) {
    if (!squad) return true;
    return drill.players <= squad;
  },

  /* Pick the best drill for a step's stage, avoiding repeats. No silent
     cross-stage fallback: a technique drill must never pose as a game form. */
  pick(ranked, stage, used) {
    return ranked.find(r => r.entry.stages.includes(stage) && !used.has(r.id)) || null;
  },

  /* Build a session proposal.
     input: { problem, approach: "game-first"|"ladder", band, minutes, squad }
     opts.allowRelaxed (default false): the coach's explicit choice to also
     consider drills tagged for older or bigger groups. Never defaulted on:
     age fit is a development judgement (bands from l4-10/l4-18), so a
     drill past the chosen band is only ever offered, never substituted.
     Returns { steps, checks, approachMeta, tags, relaxNotes }. Pure. */
  propose(input, opts = {}) { input = input || {};
    const allowRelaxed = !!(opts && opts.allowRelaxed);
    const problem = String(input.problem || "").trim();
    const approach = SD_APPROACHES[input.approach] ? input.approach : "game-first";
    const meta = SD_APPROACHES[approach];
    const band = this.band(input.band);
    const target = Math.max(30, Math.min(120, +input.minutes || 75));
    const squad = Math.max(4, Math.min(30, +input.squad || 12));
    const relaxNotes = [];

    let ranked = this.rankDrills(problem, { band: band.id, squad });
    if (!ranked.length && allowRelaxed) {
      ranked = this.rankDrills(problem, { band: band.id, squad, relaxed: true });
      if (ranked.length) relaxNotes.push("No drill fit every constraint — age or squad-size filters were relaxed at the coach's explicit choice. Check the flagged steps yourself.");
    }

    const used = new Set();
    const steps = [];
    let rankedRelaxed = null;   // lazy: only ranked when a strict stage pick fails
    const relaxedSteps = [];
    const n = meta.steps.length;
    // time budget: activation 15%, split the rest evenly (heuristic)
    const actMins = Math.max(8, Math.round(target * 0.15));
    const bodyMins = target - actMins;
    const per = Math.round(bodyMins / (n - 1));

    meta.steps.forEach((step, i) => {
      const sm = SD_STAGE_META[step];
      if (sm.kind === "warmup") {
        steps.push({
          step, label: sm.label, color: sm.color, minutes: actMins, kind: "warmup",
          name: "Themed activation",
          detail: "A warm-up game that already touches the session theme — not a generic jog. Warm-up games can teach (l4-2); load variation protects players (Seeger, cited in the Session Builder's coach check).",
          drillId: null, lessonIds: ["l4-2"], points: [], alternatives: [],
        });
        return;
      }
      if (sm.kind === "replay") {
        const gameStep = steps.find(s => s.step === "game");
        const replayable = gameStep && gameStep.drillId;
        steps.push({
          step, label: sm.label, color: sm.color, minutes: per, kind: "replay",
          name: replayable ? `Replay: ${gameStep.name}` : "Replay the game form",
          detail: "Same game, same problem — did the correction hold? The correction cycle only counts if the game comes back (l4-21).",
          drillId: replayable ? gameStep.drillId : null, lessonIds: ["l4-21"], points: [], alternatives: [],
        });
        return;
      }
      let chosen = this.pick(ranked, sm.stage, used);
      let loose = null;
      if (!chosen && sm.stage !== "game") {
        loose = ranked.find(r => !used.has(r.id)) || null;
        chosen = loose;
      }
      let ageRelaxed = false;
      let hiddenRelaxed = 0;
      if (!chosen) {
        /* Strict filters left this stage empty (the whole game-form shelf is
           u12+, so u9/u11 bands hit this often). Drills tagged for older or
           bigger groups are only offered, never substituted: with
           opts.allowRelaxed the coach has explicitly asked to see them, and
           the fill is labelled; without it the empty step counts them so the
           UI can offer the choice. A technique drill never poses as a game
           form either way — only a real same-stage drill can fill the step. */
        if (!rankedRelaxed) rankedRelaxed = this.rankDrills(problem, { band: band.id, squad, relaxed: true });
        if (allowRelaxed) {
          chosen = this.pick(rankedRelaxed, sm.stage, used);
          ageRelaxed = !!chosen;
          if (chosen) relaxedSteps.push(sm.label);
        } else {
          hiddenRelaxed = rankedRelaxed.filter(r => r.entry.stages.includes(sm.stage) && !used.has(r.id)).length;
        }
      }
      if (!chosen) {
        const hiddenNote = hiddenRelaxed > 0
          ? ` ${hiddenRelaxed} drill${hiddenRelaxed === 1 ? "" : "s"} tagged for older or bigger groups would fit this stage — hidden because of the age band or squad size you set. Your call whether they suit your players.`
          : "";
        steps.push({
          step, label: sm.label, color: sm.color, minutes: per, kind: "empty",
          name: sm.stage === "game" ? "No game-form drill found" : "No linked drill found",
          detail: (sm.stage === "game"
            ? "The library has no game-like drill tagged for this problem and these constraints — write the game form yourself (constraints and scoring make it spielnah, l3-1) or loosen age/squad."
            : "The library has no drill tagged for this problem yet. Write this step yourself or broaden the problem description.") + hiddenNote,
          drillId: null, lessonIds: [], points: [], alternatives: [], hiddenRelaxed,
        });
        return;
      }
      used.add(chosen.id);
      const minutes = Math.min(per, band.maxBlock + (sm.stage === "game" ? 5 : 0));
      const pool = ageRelaxed ? rankedRelaxed : ranked;
      steps.push({
        step, label: sm.label, color: sm.color, minutes, kind: "drill",
        name: chosen.drill.name, drillId: chosen.id,
        detail: chosen.entry.linkWhy + (loose ? ` (closest available fit — this drill is tagged ${chosen.entry.stages.map(s => DRILL_STAGE_LABEL[s].toLowerCase()).join("/")}, not ${sm.label.toLowerCase()} — adapt it yourself)` : "") + (ageRelaxed ? " (right stage, but tagged for an older or bigger group — adapt the numbers and space to your players)" : ""),
        players: chosen.drill.players,
        lessonIds: chosen.entry.lessons.slice(),
        points: chosen.drill.points.slice(),
        alternatives: pool.filter(r => r.id !== chosen.id && !used.has(r.id) && r.entry.stages.includes(sm.stage)).slice(0, 3).map(r => r.id),
      });
    });

    if (relaxedSteps.length) {
      relaxNotes.push(`Shown at your choice: ${relaxedSteps.join(", ")} use${relaxedSteps.length === 1 ? "s" : ""} a drill tagged for an older or bigger group. Adapt numbers and space to your players yourself.`);
    }

    // leftover budget: coaches finish with free play rather than stretching
    // blocks past the age fit (block caps above are the age-fit heuristics)
    const built = steps.reduce((s, x) => s + x.minutes, 0);
    const leftover = target - built;
    if (leftover > 10) {
      steps.push({
        step: "freeplay", label: "Free play", color: "#ff8a3d", minutes: Math.min(leftover, band.maxBlock + 5), kind: "freeplay",
        name: "Free play / scrimmage",
        detail: "Unstructured play — the coach observes and does not steer. Whatever remains of the problem shows up here, and feeds the post-session review.",
        drillId: null, lessonIds: [], points: [], alternatives: [],
      });
    }

    return { steps, checks: this.check({ steps, target, band, squad, approach, problem }), approachMeta: meta, approach, tags: DrillLinks.problemTags(problem), relaxNotes };
  },

  /* Honest plan critique. Each check: {level: "ok"|"warn"|"info", text, sourced} —
     sourced=true means a curriculum/book citation backs it; false = heuristic.
     deliberateShort: the coach explicitly chose a shorter plan, so a small
     shortfall is noted as a choice instead of flagged as a gap. */
  check(input) { const { target, band, squad, approach, problem, deliberateShort } = input || {}; const steps = ((input && input.steps) || []).filter(s=>s&&typeof s==="object");
    const out = [];
    const total = steps.reduce((s, x) => s + (Number(x.minutes)||0), 0);
    const drills = typeof DRILLS !== "undefined" ? DRILLS : [];

    const diff = target - total;
    if (diff === 0) {
      out.push({ level: "ok", sourced: false, text: `Total ${total} min matches the ${target} min target.` });
    } else if (deliberateShort && diff > 0 && diff <= 15) {
      out.push({ level: "info", sourced: false, text: `Deliberately ${diff} min short of the ${target} min target — coach's choice, noted. (heuristic)` });
    } else if (Math.abs(diff) <= 10) {
      out.push({ level: "warn", sourced: false, text: diff > 0
        ? `${total} of ${target} min allocated — ${diff} min unassigned. Edit a step's minutes or mark the shorter plan as deliberate. (heuristic)`
        : `Plan runs ${-diff} min over the ${target} min target — trim a step's minutes. (heuristic)` });
    } else {
      out.push({ level: "warn", sourced: false, text: `Plan totals ${total} min against a ${target} min target — edit a step's minutes to close the gap. (heuristic)` });
    }

    const isGameForm = (s) => {
      if (!s) return false;
      if (s.step === "freeplay") return true;
      if (!s.drillId) return false; // text-only steps are unverified, never a game form
      const e = DrillLinks.entry(s.drillId);
      return !!(e && e.stages.includes("game"));
    };
    const last = steps[steps.length - 1];
    const anyGame = steps.some(isGameForm);
    if (last && isGameForm(last)) out.push({ level: "ok", sourced: true, text: "Ends in a representative game form — spielnah, so the theme transfers (Seeger, l3-1)." });
    else if (anyGame) out.push({ level: "warn", sourced: true, text: "The plan contains a game form but does not end on it — finish on the game so the theme transfers (Seeger, l3-1)." });
    else out.push({ level: "warn", sourced: true, text: "No game form in the plan — without a spielnah end, transfer to the match is unlikely (Seeger, l3-1)." });

    if (approach === "ladder" && DrillLinks.problemTags(problem).some(t => ["decision", "scanning", "pressing", "transition", "compactness", "speed-of-play"].includes(t))) {
      out.push({ level: "warn", sourced: true, text: "This problem is a decision/behaviour problem, and the ladder spends its early minutes unopposed — consider game-first instead (l4-8 guided discovery, l4-19 decisions before techniques, l6-6 when drilling earns its place)." });
    }
    if (approach === "game-first" && DrillLinks.problemTags(problem).some(t => ["first-touch", "repetition"].includes(t))) {
      out.push({ level: "info", sourced: true, text: "A pure technique gap can justify an unopposed block before the game (l6-6, l4-9) — the ladder may fit better here." });
    }

    for (const s of steps) {
      if (s.kind !== "drill" || !s.drillId) continue;
      const drill = drills.find(d => d.id === s.drillId);
      const entry = DrillLinks.entry(s.drillId);
      if (!drill || !entry) continue;
      if (!this.fitsAge(entry, band.id)) {
        out.push({ level: "warn", sourced: false, text: `“${drill.name}” is tagged ${DRILL_AGE_LABEL[entry.ageFrom]} and up — for ${band.label}, shrink the space and numbers rather than dropping the idea (fit the game to the child). Age tags are heuristics.` });
      }
      if (!this.fitsSquad(drill, squad)) {
        out.push({ level: "warn", sourced: false, text: `“${drill.name}” is written for ${drill.players} players but the squad is ${squad} — run two groups or adapt numbers. (heuristic)` });
      }
      if (s.minutes > band.maxBlock + 5) {
        out.push({ level: "info", sourced: false, text: `“${drill.name}” runs ${s.minutes} min; for ${band.label} prefer blocks near ${band.maxBlock} min with rotations. (heuristic)` });
      }
    }

    const tags = DrillLinks.problemTags(problem);
    if (!tags.length) {
      out.push({ level: "info", sourced: false, text: "Problem description matched no known tags — drill picks are generic. Name what you saw (e.g. “losing the ball 5 seconds after winning it”) for sharper links." });
    }
    return out;
  },

  /* persist the latest generated plan (for the review step and PDF export) */
  recordPlan(plan, input) {
    this.load();
    this.plans.push({ at: Date.now(), input: { ...input }, steps: plan.steps.map(s => ({ step: s.step, name: s.name, minutes: s.minutes, drillId: s.drillId })) });
    this.save();
  },

  recordReview(text, changeNext) {
    const saw = String(text || "").trim();
    const next = String(changeNext || "").trim();
    if (saw.length < 10) throw new Error("Write what you actually saw in at least 10 characters.");
    this.load();
    const entry = { at: Date.now(), saw, next };
    this.reviews.push(entry);
    this.save();
    return entry;
  },

  /* ---- review-session import contract (2026-11-25, Instinct) ----
     Other modules (e.g. the match-review stream) hand over a draft session for
     editing here. Call SessionDesign.importDraft(draft) then App.navigate("design").
     draft = {
       version: 1,                       // required, contract version
       source: string,                   // e.g. "match-review"
       problem: string (>=12 chars),     // required — the problem under review
       principle: string,                // required — the model principle being tested
       interpretation: string,           // optional — reading of what happened
       rival: string,                    // optional — rival interpretation
       disconfirming: string,            // optional — observation that would disconfirm
       measure: string,                  // optional — what to log during the session
       approach: "game-first"|"ladder", // optional, default game-first
       band/minutes/squad: as propose(), // optional
       steps: [{name, minutes, detail?, drillId?}] // optional explicit steps, any order
     }
     Rules: the draft is stored as an editable plan in THIS module's store only.
     pitchcraft.session.v1 (Session Builder) is never read or written, existing
     plans are never overwritten, and explicit steps keep their given order
     (game-first and other variable orderings are first-class). */
  IMPORT_KEY: "pitchcraft.sessiondesign.import.v1", // one-time handoff fallback for callers without function access

  importDraft(draft) {
    if (!draft || typeof draft !== "object") throw new Error("Import draft is missing.");
    if (draft.version !== 1) throw new Error("Unsupported import contract version.");
    const problem = String(draft.problem || "").trim();
    const principle = String(draft.principle || "").trim();
    if (problem.length < 12) throw new Error("Imported draft needs the problem under review (12+ characters).");
    if (principle.length < 8) throw new Error("Imported draft needs the principle being tested (8+ characters).");
    const reviewContext = {
      source: String(draft.source || "external").slice(0, 40),
      principle,
      interpretation: String(draft.interpretation || "").trim().slice(0, 600),
      rival: String(draft.rival || "").trim().slice(0, 600),
      disconfirming: String(draft.disconfirming || "").trim().slice(0, 600),
      measure: String(draft.measure || "").trim().slice(0, 300),
    };
    const approach = SD_APPROACHES[draft.approach] ? draft.approach : "game-first";
    const input = {
      problem, approach,
      band: draft.band || "u15", minutes: +draft.minutes || 75, squad: +draft.squad || 12,
    };
    const drills = typeof DRILLS !== "undefined" ? DRILLS : [];
    let plan;
    if (Array.isArray(draft.steps) && draft.steps.length) {
      // explicit steps: preserve the caller's order and content exactly;
      // unknown drill ids degrade to text steps rather than failing
      const steps = draft.steps.filter(s=>s&&typeof s==="object").slice(0, 10).map((s, i) => {
        const drillId = typeof s.drillId === "string" && drills.some(d => d.id === s.drillId) ? s.drillId : null;
        const drill = drillId ? drills.find(d => d.id === drillId) : null;
        const entry = drillId ? DrillLinks.entry(drillId) : null;
        return {
          step: "imported-" + (i + 1), label: drill ? (entry && entry.stages.includes("game") ? "Game form" : "Practice step") : "Practice step",
          color: drill && entry && entry.stages.includes("game") ? "#ff8a3d" : "#d4f74a",
          minutes: Math.max(3, Math.min(60, +s.minutes || 15)), kind: drill ? "drill" : "imported",
          name: String(s.name || (drill ? drill.name : "Step " + (i + 1))).slice(0, 80),
          detail: String(s.detail || "").slice(0, 400),
          drillId, players: drill ? drill.players : undefined,
          lessonIds: entry ? entry.lessons.slice() : [],
          points: drill ? drill.points.slice() : [],
          alternatives: [],
        };
      });
      plan = { steps, checks: this.check({ steps, target: input.minutes, band: this.band(input.band), squad: input.squad, approach, problem }), approachMeta: SD_APPROACHES[approach], approach, tags: DrillLinks.problemTags(problem), relaxNotes: [] };
    } else {
      plan = this.propose(input);
    }
    plan.reviewContext = reviewContext;
    plan.imported = true;
    this.pendingImport = plan; // shown once when the Designer next renders (function-call handoff)
    this.load();
    this.plans.push({ at: Date.now(), input, reviewContext, steps: plan.steps.map(s => ({ step: s.step, name: s.name, minutes: s.minutes, drillId: s.drillId })) });
    this.save();
    return plan;
  },

  /* handoff fallback: pick up a one-time draft written to IMPORT_KEY */
  consumeImportKey() {
    const queued = this.pendingImport || null;
    this.pendingImport = null;
    try {
      const raw = localStorage.getItem(this.IMPORT_KEY);
      if (!raw) return queued;
      localStorage.removeItem(this.IMPORT_KEY);
      const plan = this.importDraft(JSON.parse(raw));
      this.pendingImport = null;
      return plan;
    } catch { return queued; }
  },

  latestPlan() { this.load(); return this.plans[this.plans.length - 1] || null; },
};

/* ---------- page ---------- */

function renderSessionDesign(container) {
  SessionDesign.load();
  Workflow.load();
  const activeCycle = Workflow.active();
  container.innerHTML = `<div class="page" id="sd-root"></div>`;
  const root = document.getElementById("sd-root");
  let lastPlan = null, lastInput = null;

  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

  const matchHint = () => {
    try {
      Match.load();
      if (!Match.events.length) return "";
      const counts = {};
      for (const e of Match.events) counts[e.type] = (counts[e.type] || 0) + 1;
      return Object.entries(counts).map(([t, n]) => `${n}× ${t}`).join(" · ") + ` (${Match.events.length} events in Match Study)`;
    } catch { return ""; }
  };

  const render = () => {
    const importedPlan = SessionDesign.consumeImportKey();
    if (importedPlan) {
      lastPlan = importedPlan;
      const stored = SessionDesign.latestPlan();
      lastInput = (stored && stored.input) || { problem: "", approach: "game-first", band: "u15", minutes: 75, squad: 12 };
    }
    const hint = matchHint();
    root.innerHTML = `
      <h1>Session Designer</h1>
      <p class="sub">From a problem you saw to a session that trains it — every step linked to a drill and a lesson.</p>
      <div class="card section">
        <h2>1 · What did you see?</h2>
        ${activeCycle ? `<p class="sub" style="margin-top:6px">Active coaching cycle: “${esc(activeCycle.problem)}” — <button class="chip" id="sd-use-cycle">use this problem</button></p>` : ""}
        ${hint ? `<p class="sub" style="margin-top:6px">Match Study: ${esc(hint)}</p>` : ""}
        <textarea id="sd-problem" maxlength="400" placeholder="e.g. We lose the ball within 5 seconds of winning it — nobody offers a forward option" style="width:100%;min-height:72px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5;margin-top:8px"></textarea>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px">
          <select id="sd-band" class="tool-btn">${SD_AGE_BANDS.map(b => `<option value="${b.id}">${b.label}</option>`).join("")}</select>
          <select id="sd-minutes" class="tool-btn">${[60, 75, 90, 105].map(m => `<option value="${m}" ${m === 75 ? "selected" : ""}>${m} min</option>`).join("")}</select>
          <select id="sd-squad" class="tool-btn">${[8, 10, 12, 14, 16, 18, 20].map(n => `<option value="${n}" ${n === 12 ? "selected" : ""}>${n} players</option>`).join("")}</select>
        </div>
        <h2 style="margin-top:14px">2 · How do you want to teach it?</h2>
        <div id="sd-approaches">
          ${Object.entries(SD_APPROACHES).map(([id, a], i) => `
            <label class="log-item" style="cursor:pointer;align-items:flex-start;justify-content:flex-start;gap:10px">
              <input type="radio" name="sd-approach" value="${id}" ${i === 0 ? "checked" : ""} style="margin-top:4px;flex:0 0 auto"/>
              <span style="flex:1;min-width:0"><strong style="font-weight:600">${a.label}</strong><br/>
              <span style="font-size:12.5px;color:var(--muted)">${a.bestFor}</span><br/>
              <span style="font-size:11.5px;color:var(--green)">Source: ${a.source}</span></span>
            </label>`).join("")}
        </div>
        <button class="tool-btn" id="sd-generate" style="margin-top:12px">Design the session</button>
        <p class="sub" id="sd-status" role="status" style="margin-top:6px"></p>
      </div>
      <div id="sd-import-note"></div>
      <div id="sd-plan"></div>
      <div class="card section">
        <h2>After training: what did you see?</h2>
        <p class="sub">The plan is a hypothesis. Record reality, then decide what changes — this is the review half of the correction cycle (l4-21).</p>
        <textarea id="sd-review-saw" maxlength="600" placeholder="What actually happened in the game form? Did the behaviour appear?" style="width:100%;min-height:60px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5;margin-top:8px"></textarea>
        <textarea id="sd-review-next" maxlength="400" placeholder="What changes next session?" style="width:100%;min-height:48px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5;margin-top:8px"></textarea>
        <button class="tool-btn" id="sd-review-save" style="margin-top:8px">Save review</button>
        <p class="sub" id="sd-review-status" role="status" style="margin-top:6px"></p>
        <div id="sd-review-list"></div>
      </div>
      <div class="card section">
        <h2>Where the guidance comes from</h2>
        <p style="font-size:13px;color:var(--muted);line-height:1.6;margin-top:6px">Session shapes, game-based teaching and age bands cite curriculum lessons and their books (Seeger, Wein, Tactical Periodization). Drill-to-problem tags, block lengths and squad/age filters are <strong style="color:var(--orange)">coaching heuristics written by Instinct, not source-verified</strong> — treat them as a starting point and adjust to your players.</p>
      </div>`;

    if (activeCycle) root.querySelector("#sd-use-cycle").addEventListener("click", () => {
      root.querySelector("#sd-problem").value = activeCycle.problem;
    });
    if (lastPlan && lastPlan.imported) {
      // keep the form in step with the imported plan so a later "Design the session" never silently uses blank/default values
      if (lastInput) {
        root.querySelector("#sd-problem").value = lastInput.problem || "";
        const ra = root.querySelector('input[name="sd-approach"][value="' + lastInput.approach + '"]'); if (ra) ra.checked = true;
        [["#sd-band", lastInput.band, ""], ["#sd-minutes", lastInput.minutes, " min"], ["#sd-squad", lastInput.squad, " players"]].forEach(([sel, v, suffix]) => {
          const el = root.querySelector(sel); if (!el || v == null || v === "") return;
          // an imported value outside the usual options is kept as its own option, never silently replaced
          if (![...el.options].some(o => o.value === String(v))) { const o = document.createElement("option"); o.value = String(v); o.textContent = sel === "#sd-band" ? String(v) : v + suffix; el.insertBefore(o, el.firstChild); }
          el.value = String(v);
        });
      }
      paintPlan();
    }

    root.querySelector("#sd-generate").addEventListener("click", () => {
      const status = root.querySelector("#sd-status");
      const problem = root.querySelector("#sd-problem").value.trim();
      if (problem.length < 12) { status.textContent = "Describe the problem in a little more detail first (12+ characters)."; return; }
      status.textContent = "";
      lastInput = {
        problem,
        approach: root.querySelector('input[name="sd-approach"]:checked').value,
        band: root.querySelector("#sd-band").value,
        minutes: +root.querySelector("#sd-minutes").value,
        squad: +root.querySelector("#sd-squad").value,
      };
      const keepCtx = lastPlan && lastPlan.reviewContext ? lastPlan.reviewContext : null;
      lastPlan = SessionDesign.propose(lastInput);
      if (keepCtx) { lastPlan.reviewContext = keepCtx; lastPlan.imported = false; } // regenerated from the form, same review context
      SessionDesign.recordPlan(lastPlan, lastInput);
      paintPlan();
    });

    root.querySelector("#sd-review-save").addEventListener("click", () => {
      const st = root.querySelector("#sd-review-status");
      try {
        SessionDesign.recordReview(root.querySelector("#sd-review-saw").value, root.querySelector("#sd-review-next").value);
        root.querySelector("#sd-review-saw").value = "";
        root.querySelector("#sd-review-next").value = "";
        st.textContent = "Saved.";
        paintReviews();
      } catch (e) { st.textContent = e.message; }
    });
    paintReviews();
  };

  const paintReviews = () => {
    SessionDesign.load();
    const el = root.querySelector("#sd-review-list");
    if (!SessionDesign.reviews.length) { el.innerHTML = ""; return; }
    el.innerHTML = SessionDesign.reviews.slice().reverse().slice(0, 5).map(r => `
      <div class="log-item" style="align-items:flex-start">
        <span><strong style="font-weight:600;font-size:12.5px">${new Date(r.at).toLocaleDateString()}</strong><br/>
        <span style="font-size:13px">${esc(r.saw)}</span>
        ${r.next ? `<br/><span style="font-size:12.5px;color:var(--green)">→ next: ${esc(r.next)}</span>` : ""}</span>
      </div>`).join("");
  };

  const paintPlan = () => {
    const el = root.querySelector("#sd-plan");
    if (!lastPlan) { el.innerHTML = ""; return; }
    const total = lastPlan.steps.reduce((s, x) => s + x.minutes, 0);
    const icon = { ok: "✓", warn: "⚠", info: "ℹ" };
    const col = { ok: "var(--green)", warn: "var(--orange)", info: "var(--muted)" };
    const target = lastInput && +lastInput.minutes ? +lastInput.minutes : 0;
    const unalloc = target - total;
    const rc = lastPlan.reviewContext;
    root.querySelector("#sd-import-note").innerHTML = rc ? `
      <div class="card section" style="border-color:var(--green)">
        <h2>Session under review · from ${esc(/^match-review/.test(rc.source) ? "your Match Review" : rc.source)}</h2>
        <p style="font-size:13.5px;line-height:1.6;margin-top:6px"><strong style="color:var(--green)">Principle under test:</strong> ${esc(rc.principle)}</p>
        ${rc.interpretation ? `<p style="font-size:13px;color:var(--muted);line-height:1.5;margin-top:4px">Interpretation: ${esc(rc.interpretation)}</p>` : ""}
        ${rc.rival ? `<p style="font-size:13px;color:var(--muted);line-height:1.5;margin-top:4px">Rival explanation: ${esc(rc.rival)}</p>` : ""}
        ${rc.disconfirming ? `<p style="font-size:13px;color:var(--orange);line-height:1.5;margin-top:4px">Watch for (would disconfirm): ${esc(rc.disconfirming)}</p>` : ""}
        ${rc.measure ? `<p style="font-size:13px;color:var(--muted);line-height:1.5;margin-top:4px">Log during the session: ${esc(rc.measure)}</p>` : ""}
        <p class="sub" style="margin-top:6px">Imported as an editable draft — nothing was overwritten; adjust any step below.</p>
      </div>` : "";
    if (rc && (rc.disconfirming || rc.measure)) {
      const saw = root.querySelector("#sd-review-saw");
      if (saw && !saw.value) saw.placeholder = `Did you see: ${rc.disconfirming || rc.measure}?`;
    }
    el.innerHTML = `
      <div class="card section">
        <h2>3 · The plan — ${total} min</h2>
        <p class="sub">${esc(lastPlan.approachMeta.label)} · <span style="color:var(--green);font-size:11.5px">Source: ${esc(lastPlan.approachMeta.source)}</span></p>
        ${lastPlan.tags.length ? `<p class="sub" style="margin-top:4px">Matched themes: ${lastPlan.tags.slice(0, 5).map(t => `<span class="badge int" style="margin-right:4px">${esc(t)}</span>`).join("")}</p>` : ""}
        ${target && unalloc > 0 && !lastPlan.shortOk ? `<p class="sub" id="sd-unalloc" style="margin-top:6px;color:var(--orange)">${unalloc} min of the ${target} min target is unallocated — block lengths stay inside the age-band caps. Assign the rest by editing a step's minutes below, or <button class="chip" id="sd-short-ok">keep it ${unalloc} min shorter</button> as a deliberate choice.</p>` : ""}
        ${target && unalloc > 0 && lastPlan.shortOk ? `<p class="sub" id="sd-unalloc" style="margin-top:6px">Deliberately ${unalloc} min shorter than the ${target} min target — coach's choice.</p>` : ""}
        ${target && unalloc < 0 ? `<p class="sub" id="sd-unalloc" style="margin-top:6px;color:var(--orange)">The plan is ${-unalloc} min over the ${target} min target — trim a step's minutes below.</p>` : ""}
        ${lastPlan.relaxNotes.map(n => `<p style="font-size:13px;color:var(--orange);margin-top:6px">⚠ ${esc(n)}</p>`).join("")}
        <div id="sd-steps" style="margin-top:10px">
          ${lastPlan.steps.map((s, i) => `
            <div class="card" style="padding:12px;margin:8px 0;border-left:3px solid ${s.color}">
              <div style="display:flex;justify-content:space-between;align-items:centre;gap:8px;flex-wrap:wrap">
                <strong style="font-size:14px">${i + 1}. ${esc(s.name)}</strong>
                <span style="font-size:12px;color:var(--muted)">${s.label} · <input type="number" data-sd-mins="${i}" value="${s.minutes}" min="3" max="90" aria-label="Minutes for step ${i + 1}" style="width:56px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:8px;color:var(--text);padding:2px 6px;font-size:12px;font-family:inherit"> min${s.players ? ` · ${s.players} players` : ""}</span>
              </div>
              <p style="font-size:13px;color:var(--muted);line-height:1.5;margin-top:6px">${esc(s.detail)}</p>
              ${s.points.length ? `<ul class="points" style="margin-top:6px">${s.points.map(p => `<li>${esc(p)}</li>`).join("")}</ul>` : ""}
              <div class="chip-row" style="padding-top:8px;flex-wrap:wrap;overflow-x:visible">
                ${s.drillId ? `<button class="chip" data-sd-drill="${s.drillId}">Watch drill</button>` : ""}
                ${!s.drillId && s.hiddenRelaxed ? `<button class="chip" data-sd-relax="1">Show ${s.hiddenRelaxed} older-group option${s.hiddenRelaxed > 1 ? "s" : ""} (your call)</button>` : ""}
                ${s.lessonIds.map(id => lessonLocked(id)
                  ? `<button class="chip" data-sd-lesson="${id}" style="max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;opacity:.65">Locked: ${esc(lessonName(id))}</button>`
                  : `<button class="chip" data-sd-lesson="${id}" style="max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(lessonName(id))}</button>`).join("")}
                ${s.alternatives.map(id => `<button class="chip" data-sd-swap="${i}:${id}" title="Swap this step to ${esc(drillName(id))}">Swap: ${esc(drillName(id))}</button>`).join("")}
              </div>
            </div>`).join("")}
        </div>
        <div style="display:flex;gap:8px;margin-top:8px;flex-wrap:wrap">
          <button class="tool-btn" id="sd-copy">Copy plan</button>
          <button class="tool-btn" id="sd-pdf">Export PDF</button>
        </div>
      </div>
      <div class="card section">
        <h2>Coach's check</h2>
        ${lastPlan.checks.map(c => `<p style="font-size:13.5px;line-height:1.5;margin-top:6px;color:${col[c.level]}">${icon[c.level]} ${esc(c.text)}</p>`).join("")}
      </div>`;

    const recheck = () => {
      lastPlan.checks = SessionDesign.check({ steps: lastPlan.steps, target: lastInput.minutes, band: SessionDesign.band(lastInput.band), squad: lastInput.squad, approach: lastInput.approach, problem: lastInput.problem, deliberateShort: !!lastPlan.shortOk });
      SessionDesign.recordPlan(lastPlan, lastInput);
    };
    const shortBtn = el.querySelector("#sd-short-ok");
    if (shortBtn) shortBtn.addEventListener("click", () => { lastPlan.shortOk = true; recheck(); paintPlan(); });
    el.querySelectorAll("[data-sd-drill]").forEach(b => b.addEventListener("click", () => openDrill(b.dataset.sdDrill)));
    el.querySelectorAll("[data-sd-lesson]").forEach(b => b.addEventListener("click", () => openLessonChip(b.dataset.sdLesson)));
    el.querySelectorAll("[data-sd-mins]").forEach(inp => inp.addEventListener("change", () => {
      const step = lastPlan.steps[+inp.dataset.sdMins];
      if (!step) return;
      step.minutes = Math.max(3, Math.min(90, +inp.value || step.minutes));
      recheck();
      paintPlan();
    }));
    el.querySelectorAll("[data-sd-swap]").forEach(b => b.addEventListener("click", () => {
      const [idx, drillId] = b.dataset.sdSwap.split(":");
      const step = lastPlan.steps[+idx];
      const drill = DRILLS.find(d => d.id === drillId);
      const entry = DrillLinks.entry(drillId);
      if (!step || !drill || !entry) return;
      step.name = drill.name; step.drillId = drillId; step.detail = entry.linkWhy;
      step.players = drill.players; step.lessonIds = entry.lessons.slice(); step.points = drill.points.slice();
      step.alternatives = [];
      recheck();
      paintPlan();
    }));
    el.querySelectorAll("[data-sd-relax]").forEach(btn => btn.addEventListener("click", () => {
      if (!lastInput) return;
      // explicit coach choice: re-propose with older/bigger-group drills visible
      lastPlan = SessionDesign.propose(lastInput, { allowRelaxed: true });
      if (lastPlan.reviewContext == null && SessionDesign.plans.length && SessionDesign.plans[SessionDesign.plans.length - 1].reviewContext) {
        lastPlan.reviewContext = SessionDesign.plans[SessionDesign.plans.length - 1].reviewContext;
      }
      paintPlan();
    }));
    el.querySelector("#sd-copy").addEventListener("click", (e) => {
      const lines = [`SESSION: ${lastInput.problem}`, `${lastPlan.approachMeta.label} · ${total} min`, ""];
      lastPlan.steps.forEach((s, i) => {
        lines.push(`${i + 1}. ${s.name} — ${s.minutes} min (${s.label})`);
        s.points.forEach(p => lines.push(`   · ${p}`));
      });
      navigator.clipboard && navigator.clipboard.writeText(lines.join("\n"));
      e.target.textContent = "Copied"; setTimeout(() => e.target.textContent = "Copy plan", 1200);
    });
    el.querySelector("#sd-pdf").addEventListener("click", () => App.exportPDF("Session plan", el.querySelector("#sd-steps")));
  };

  const drillName = (id) => (typeof DRILLS !== "undefined" && DRILLS.find(d => d.id === id)?.name) || id;
  const lessonLocked = (id) => {
    try { return typeof Curriculum !== "undefined" && (Curriculum.load(), !Curriculum.prerequisiteSatisfied(id)); } catch { return false; }
  };
  const lessonName = (id) => {
    if (typeof TRACKS === "undefined") return id;
    for (const t of TRACKS) { const l = t.lessons.find(l => l.id === id); if (l) return l.name; }
    return id;
  };

  /* The way into a locked lesson: the first not-yet-mastered lesson in its
     track (a lesson unlocks when the previous one reaches mastery 2). Returns
     null when the curriculum is unavailable or the route cannot be resolved. */
  const lessonRoute = (id) => {
    try {
      if (typeof Curriculum === "undefined" || typeof Curriculum.lesson !== "function") return null;
      Curriculum.load();
      const found = Curriculum.lesson(id);
      if (!found) return null;
      const next = found.track.lessons.find(l => Curriculum.mastery(l.id) < 2);
      return next ? { id: next.id, name: next.name, track: found.track.name } : null;
    } catch { return null; }
  };

  /* Chip tap: unlocked lessons open directly; locked lessons offer the
     prerequisite route instead of a dead-end alert. */
  const openLessonChip = (id) => {
    try {
      if (typeof Curriculum !== "undefined") {
        Curriculum.load();
        if (!Curriculum.prerequisiteSatisfied(id)) {
          const route = lessonRoute(id);
          if (route && typeof openLesson === "function") {
            if (confirm(`"${lessonName(id)}" is locked by a prerequisite. The way in: "${route.name}" (${route.track}). Open it now?`)) openLesson(route.id);
          } else {
            alert("Complete the preceding lesson in this track to unlock this lesson.");
          }
          return;
        }
      }
    } catch {}
    if (typeof openLesson === "function") openLesson(id);
  };

  render();
}

/* node test harness hook */
if (typeof module !== "undefined" && module.exports) {
  module.exports = { SessionDesign, SD_AGE_BANDS, SD_APPROACHES, SD_STAGE_META, SD_KEY };
}
