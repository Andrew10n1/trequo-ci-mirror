/* Drill Links: structured connections between the Drill Library, the curriculum
   and the Game Model phases (added 2026-11-25, Instinct).
   Pure data + query functions. No DOM, no storage — safe to load anywhere.
   Every entry is keyed to a real drill id from js/drills.js and only references
   lesson ids that exist in js/tracks.js (verified by tests/drill-links.test.js).
   Source citations name the book the drill or lesson was extracted from;
   age/stage mappings not stated in a source are coaching heuristics and are
   labelled as such wherever the UI shows them. */

const DRILL_LINKS = {
  rondo: {
    problems: ["possession", "decision", "pressing-resistance", "scanning", "first-touch"],
    phases: ["attack", "transitions"],
    stages: ["skill", "game"],
    ageFrom: "u11",
    lessons: ["l3-2", "l4-20", "l1"],
    linkWhy: "Overloads create the free man (Seeger 1.1.2, lesson l3-2); scanning before the ball arrives is the trained habit (l4-20).",
  },
  wallpass: {
    problems: ["combination", "beating-a-defender", "support", "attack"],
    phases: ["attack"],
    stages: ["technique", "skill"],
    ageFrom: "u9",
    lessons: ["l4-11", "l3-2"],
    linkWhy: "Support, space and the wall pass are one teaching unit (l4-11); the give-and-go is the oldest combination in the book (l3-2).",
  },
  overlap: {
    problems: ["width", "2v1", "attack", "crossing"],
    phases: ["attack"],
    stages: ["technique", "skill"],
    ageFrom: "u12",
    lessons: ["l6-22", "l3-2"],
    linkWhy: "Attack structure needs providers and runners in realistic pairings (l6-22).",
  },
  thirdman: {
    problems: ["combination", "line-breaking", "attack", "timing"],
    phases: ["attack", "build"],
    stages: ["skill"],
    ageFrom: "u12",
    lessons: ["l3-2", "l2-20"],
    linkWhy: "A to B draws the press, B to C finishes it — the runner starts before the first pass (Seeger, l3-2).",
  },
  press: {
    problems: ["pressing", "winning-the-ball", "compactness", "trigger"],
    phases: ["defence", "transitions"],
    stages: ["skill", "game"],
    ageFrom: "u11",
    lessons: ["l1-2", "l2-11", "l6-3"],
    linkWhy: "Pressing is a system, not a solo run (l1-2); Sacchi made it a team sport (l2-11).",
  },
  linebreak: {
    problems: ["line-breaking", "possession", "between-the-lines", "buildup"],
    phases: ["build", "attack"],
    stages: ["skill", "game"],
    ageFrom: "u12",
    lessons: ["l3-5", "l6-5"],
    linkWhy: "Numbers, targets and direction are the grammar of passing forms (l3-5); the possession ladder climbs line by line (l6-5).",
  },
  "1v1box": {
    problems: ["finishing", "dribbling", "1v1", "attack"],
    phases: ["attack"],
    stages: ["skill"],
    ageFrom: "u9",
    lessons: ["l3-6", "l6-21", "l4-16"],
    linkWhy: "Dribbling is a scoring skill (Seeger, l3-6); scorer training is timing, anticipation, reaction (l6-21).",
  },
  switch: {
    problems: ["switching-play", "width", "possession", "patience"],
    phases: ["build", "attack"],
    stages: ["technique", "skill"],
    ageFrom: "u11",
    lessons: ["l6-3", "l3-10"],
    linkWhy: "Principles of play are the grammar inside every system (l6-3); the geometry of passing practice (l3-10).",
  },
  boxshape: {
    problems: ["compactness", "defending", "cover", "mid-block"],
    phases: ["defence"],
    stages: ["skill"],
    ageFrom: "u12",
    lessons: ["l4-12", "l2-11"],
    linkWhy: "Pressure, cover, recovery and depth are one defensive unit (l4-12).",
  },
  counter: {
    problems: ["counter-attack", "transition", "speed-of-play", "finishing"],
    phases: ["transitions", "attack"],
    stages: ["game"],
    ageFrom: "u12",
    lessons: ["l1-4", "l3-7"],
    linkWhy: "Transitions are the decisive seconds (l1-4); the second ball changes everything (Seeger, l3-7).",
  },
  buildup: {
    problems: ["buildup", "playing-out", "pressing-resistance", "goalkeeper"],
    phases: ["build"],
    stages: ["technique", "skill"],
    ageFrom: "u12",
    lessons: ["l1-3", "l6-15"],
    linkWhy: "Build-up against a high press is its own problem (l1-3); the keeper organises first (l6-15).",
  },
  finbox: {
    problems: ["finishing", "repetition", "attack"],
    phases: ["attack"],
    stages: ["technique", "skill"],
    ageFrom: "u9",
    lessons: ["l6-21", "l4-16"],
    linkWhy: "Scorer training: timing, anticipation, reaction under real pressure (l6-21).",
  },
  "seeger-5v3": {
    problems: ["possession", "overload", "patience", "finishing"],
    phases: ["attack"],
    stages: ["game"],
    ageFrom: "u12",
    lessons: ["l3-2", "l3-1"],
    linkWhy: "Seeger 1.1.1: the overload provokes patient passing; mini goals demand precise finishing.",
  },
  "seeger-4v4plus4": {
    problems: ["combination", "depth", "overload", "third-man"],
    phases: ["attack"],
    stages: ["game"],
    ageFrom: "u12",
    lessons: ["l3-2", "l3-5"],
    linkWhy: "Seeger 1.1.2 (lesson l3-2): the four neutrals guarantee a passing option; combinations become necessary, not optional.",
  },
  "seeger-presszones": {
    problems: ["pressing", "winning-the-ball", "transition", "compactness"],
    phases: ["defence", "transitions"],
    stages: ["game"],
    ageFrom: "u12",
    lessons: ["l1-2", "l2-11"],
    linkWhy: "Seeger 1.5.3: a points system that rewards winning the ball high turns pressing into the game's own incentive.",
  },
  "wein-2v2-four-goals": {
    problems: ["decision", "beating-a-defender", "overload"],
    phases: ["attack"],
    stages: ["game"],
    ageFrom: "u9",
    lessons: ["l4-27"],
    linkWhy: "Wein's 2:2 on four goals (l4-27 game 3).",
  },
  "ycc-counter-cones": {
    problems: ["transition", "counter-attack", "overload"],
    phases: ["transitions", "attack"],
    stages: ["game"],
    ageFrom: "u11",
    lessons: ["l4-3"],
    linkWhy: "Session 72 (l4-3): the cone-fetch creates a brief 4v3 overload, so the team that scored must organise while the other counters.",
  },
  "ycc-ten-pass": {
    problems: ["possession", "pressing", "switching-play", "pressing-resistance"],
    phases: ["attack", "transitions"],
    stages: ["game"],
    ageFrom: "u11",
    lessons: ["l4-5"],
    linkWhy: "Session 81 (l4-5): possession with a pressing trigger after five passes and a reward for ten; switching to the less defended goal.",
  },
};

const DRILL_AGE_BANDS = ["u9", "u11", "u12", "u15", "adult"];
const DRILL_AGE_LABEL = { u9: "U8-U10", u11: "U11-U13", u12: "U12+", u15: "U15+", adult: "Adult" };
const DRILL_STAGE_LABEL = { technique: "Unopposed", skill: "Opposed", game: "Game-like" };

const DrillLinks = {
  entry(drillId) { return DRILL_LINKS[drillId] || null; },

  /* every drill id that carries link metadata */
  drillIds() { return Object.keys(DRILL_LINKS); },

  /* drills that train at least one of the given problem tags, best match first */
  forProblems(tags) {
    const wanted = new Set((tags || []).map(t => String(t).toLowerCase()));
    return this.drillIds()
      .map(id => {
        const e = DRILL_LINKS[id];
        const hits = e.problems.filter(p => wanted.has(p)).length;
        return { id, hits, entry: e };
      })
      .filter(r => r.hits > 0)
      .sort((a, b) => b.hits - a.hits || a.id.localeCompare(b.id));
  },

  /* drills linked to a game-model phase (GM_PHASES ids from js/model.js) */
  forPhase(phaseId) {
    return this.drillIds().filter(id => DRILL_LINKS[id].phases.includes(phaseId));
  },

  /* drills that fit a progression stage: technique | skill | game */
  forStage(stage) {
    return this.drillIds().filter(id => DRILL_LINKS[id].stages.includes(stage));
  },

  /* drills linked to a curriculum lesson id */
  forLesson(lessonId) {
    return this.drillIds().filter(id => DRILL_LINKS[id].lessons.includes(lessonId));
  },

  /* simple keyword -> problem tag matching, used by the Session Designer.
     Heuristic (not source-derived): maps common coach wording onto tags. */
  PROBLEM_KEYWORDS: {
    "pressing": ["press", "pressing", "gegenpress", "win the ball", "winning the ball", "ball recovery"],
    "compactness": ["compact", "compactness", "block", "mid-block", "low block", "distances"],
    "possession": ["possession", "keep the ball", "keep-ball", "keeping the ball", "ball retention", "rondo"],
    "buildup": ["build up", "buildup", "buildup", "play out", "playing out", "from the back"],
    "transition": ["transition", "transitions", "second ball", "after losing", "after winning", "turnover", "lose the ball", "loses the ball", "losing the ball", "lost the ball"],
    "counter-attack": ["counter", "counterattack", "counter-attack", "break", "fast break"],
    "finishing": ["finish", "finishing", "scoring", "score", "goals", "shot", "chances", "conversion"],
    "combination": ["combination", "combine", "wall pass", "one-two", "give and go", "third man"],
    "line-breaking": ["line break", "line-breaking", "between the lines", "vertical", "through the lines", "forward pass"],
    "width": ["width", "wide", "wing", "flank", "cross", "crossing", "switch"],
    "switching-play": ["switch", "switching", "change sides", "weak side", "far side"],
    "1v1": ["1v1", "one v one", "duel", "duels", "dribble past"],
    "dribbling": ["dribble", "dribbling", "carry the ball", "ball carrying"],
    "decision": ["decision", "decisions", "decision-making", "game intelligence", "reading the game", "awareness"],
    "scanning": ["scan", "scanning", "look up", "head up", "perception", "information"],
    "overload": ["overload", "overloads", "numerical advantage", "2v1", "3v2", "4v3"],
    "2v1": ["2v1", "two against one", "overlap", "underlap"],
    "depth": ["depth", "in behind", "run in behind", "deep run", "long ball behind"],
    "third-man": ["third man", "third-man"],
    "patience": ["patient", "patience", "tempo", "slow build"],
    "support": ["support", "passing option", "options", "angle", "forward option"],
    "beating-a-defender": ["beat a defender", "beating defenders", "take on", "taking on"],
    "cover": ["cover", "cover shadow", "rest defence", "balance"],
    "trigger": ["trigger", "triggers", "bad touch", "cue", "cues"],
    "goalkeeper": ["goalkeeper", "keeper", "gk", "sweeper keeper"],
    "between-the-lines": ["between the lines", "half-space", "half-space", "pockets"],
    "pressing-resistance": ["press resistant", "under pressure", "pressure on the ball", "pressured"],
    "speed-of-play": ["speed of play", "tempo", "quickly", "fast forward", "5 seconds", "five seconds"],
    "first-touch": ["first touch", "receive", "receiving", "back foot"],
    "winning-the-ball": ["win the ball", "winning the ball", "ball win", "regain", "regains"],
    "repetition": ["repetition", "reps", "technique", "groove"],
    "timing": ["timing", "timed", "late run", "arrive"],
    "attack": ["attack", "attacking", "final third", "create chances", "chance creation"],
    "defending": ["defend", "defending", "defensive", "concede", "conceding"],
    "mid-block": ["mid-block", "mid block", "middle third"],
    "crossing": ["cross", "crossing", "crosses", "deliver"],
    "play out": [],
  },

  /* free text (an observed problem) -> ranked problem tags */
  problemTags(text) {
    const t = " " + String(text || "").toLowerCase() + " ";
    const scored = [];
    for (const [tag, words] of Object.entries(this.PROBLEM_KEYWORDS)) {
      let hits = 0;
      for (const w of words) if (w && t.includes(w)) hits++;
      if (hits > 0) scored.push({ tag, hits });
    }
    scored.sort((a, b) => b.hits - a.hits || a.tag.localeCompare(b.tag));
    return scored.map(s => s.tag);
  },

  /* one-line HTML describing a drill's connections, for the drill modal.
     Lesson names are resolved by the caller (tracks.js lives in the page);
     isLocked(id) optionally marks lessons still locked by prerequisites. */
  modalSectionHTML(drill, lessonName, isLocked) {
    const e = this.entry(drill && drill.id);
    if (!e) return "";
    const name = lessonName || (() => "");
    const locked = typeof isLocked === "function" ? isLocked : (id) => {
      try { return typeof Curriculum !== "undefined" && (Curriculum.load(), !Curriculum.prerequisiteSatisfied(id)); } catch { return false; }
    };
    const lessons = e.lessons.map(id => locked(id)
      ? `<button class="chip" data-dl-lesson="${id}" style="max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;opacity:.65">Locked: ${name(id) || id}</button>`
      : `<button class="chip" data-dl-lesson="${id}" style="max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${name(id) || id}</button>`).join("");
    const phases = e.phases.map(p => `<span class="badge int">${p}</span>`).join(" ");
    return `
      <h2 style="margin:14px 0 4px">What this drill trains</h2>
      <p style="font-size:13.5px;color:var(--muted);line-height:1.5">${e.linkWhy}</p>
      <p style="font-size:12.5px;color:var(--muted);margin-top:6px">Fits: ${e.stages.map(s => DRILL_STAGE_LABEL[s]).join(" · ")} · from ${DRILL_AGE_LABEL[e.ageFrom] || e.ageFrom} (age fit is a coaching heuristic, your judgement decides) — game-model phases: ${phases}</p>
      <div class="chip-row" style="padding-top:8px;flex-wrap:wrap;overflow-x:visible">${lessons}</div>`;
  },

  /* bind lesson chips rendered by modalSectionHTML.
     Locked chips offer the prerequisite route (the first not-yet-mastered
     lesson in the same track) instead of a dead-end alert. */
  bindModalSection(card, openLessonFn) {
    const isLocked = (id) => {
      try { return typeof Curriculum !== "undefined" && (Curriculum.load(), !Curriculum.prerequisiteSatisfied(id)); } catch { return false; }
    };
    const route = (id) => {
      try {
        if (typeof Curriculum === "undefined" || typeof Curriculum.lesson !== "function") return null;
        Curriculum.load();
        const found = Curriculum.lesson(id);
        if (!found) return null;
        const next = found.track.lessons.find(l => Curriculum.mastery(l.id) < 2);
        return next ? { id: next.id, name: next.name, track: found.track.name } : null;
      } catch { return null; }
    };
    card.querySelectorAll("[data-dl-lesson]").forEach(btn =>
      btn.addEventListener("click", () => {
        const id = btn.dataset.dlLesson;
        let target = id;
        if (isLocked(id)) {
          const r = route(id);
          if (!r) { alert("Complete the preceding lesson in this track to unlock this lesson."); return; }
          if (!confirm(`This lesson is locked by a prerequisite. The way in: "${r.name}" (${r.track}). Open it now?`)) return;
          target = r.id;
        }
        const modal = document.getElementById("modal");
        if (modal) modal.hidden = true;
        openLessonFn(target);
      }));
  },
};

/* node test harness hook (browser globals are faked by the tests) */
if (typeof module !== "undefined" && module.exports) {
  module.exports = { DRILL_LINKS, DrillLinks, DRILL_AGE_BANDS, DRILL_AGE_LABEL, DRILL_STAGE_LABEL };
}
