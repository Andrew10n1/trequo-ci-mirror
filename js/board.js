/* Interactive tactics board (Phase 3): two teams, multi-phase scenarios,
   build-up/press templates, and saving diagrams into the Game Model. */

const BOARD_KEY = "pitchcraft.board.v2";
const FORMATIONS = {
  "4-3-3": [[8,32],[20,10],[18,24],[18,40],[20,54],[34,22],[34,32],[34,42],[52,14],[56,32],[52,50]],
  "4-4-2": [[8,32],[20,10],[18,24],[18,40],[20,54],[36,12],[36,26],[36,38],[36,52],[52,26],[52,38]],
  "3-5-2": [[8,32],[18,18],[16,32],[18,46],[32,8],[34,22],[34,32],[34,42],[32,56],[54,28],[54,38]],
  "4-2-3-1": [[8,32],[20,10],[18,24],[18,40],[20,54],[30,26],[30,38],[44,18],[44,32],[44,46],[56,32]],
};
/* opponent defends the right goal: mirror x only */
const mirrorX = (pts) => pts.map(([x, y]) => [100 - x, y]);
const TOOLS = [
  { id: "move", label: "✥ Move" },
  { id: "run", label: "➜ Run" },
  { id: "pass", label: "⇢ Pass" },
  { id: "cone", label: "▲ Cone" },
  { id: "erase", label: "✕ Erase" },
];
const GM_BOARD_PHASES = [
  { id: "build", name: "Build-up" },
  { id: "attack", name: "Attacking play" },
  { id: "defence", name: "Defending" },
  { id: "transitions", name: "Transitions" },
];

/* ---- Scenario templates: two teams + arrows, split into phases ---- */
function tplPhases(names, usSets, themSets, arrowSets, coneSets = []) {
  return names.map((name, i) => ({
    name,
    us: usSets[i].map(([x, y], n) => ({ x, y, num: n + 1, team: "us" })),
    them: themSets[i].map(([x, y], n) => ({ x, y, num: n + 1, team: "them" })),
    arrows: (arrowSets[i] || []).map(a => ({ type: a[0], from: [a[1], a[2]], to: [a[3], a[4]] })),
    cones: coneSets[i] || [],
  }));
}

const TEMPLATES = {
  "Build-up vs mid block (2 phases)": tplPhases(
    ["Starting shape — 3+2 base", "Escape the first line, switch"],
    // us, both phases
    [
      [[6,32],[18,14],[16,32],[18,50],[30,24],[30,40],[42,32],[58,10],[66,32],[58,54],[73,45]],
      [[6,32],[18,14],[16,32],[18,50],[30,24],[30,40],[42,32],[58,10],[66,32],[58,54],[73,45]],
    ],
    // them: 4-4-2 mid block
    [
      mirrorX(FORMATIONS["4-4-2"]),
      mirrorX(FORMATIONS["4-4-2"]),
    ],
    [
      [["pass",6,32,16,32],["pass",16,32,30,24],["run",30,24,40,20],["pass",30,40,42,32]],
      [["pass",42,32,30,24],["run",58,10,70,18],["pass",30,24,70,18],["pass",70,18,58,54]],
    ],
  ),
  "High press & win (2 phases)": tplPhases(
    ["Press trigger — striker curves onto CB", "Win high, strike quickly"],
    [
      [[10,32],[24,12],[20,26],[20,40],[24,52],[38,20],[38,32],[38,44],[58,12],[60,27],[58,52]],
      [[10,32],[24,12],[20,26],[20,40],[24,52],[38,20],[38,32],[38,44],[58,12],[60,27],[58,52]],
    ],
    [
      mirrorX(FORMATIONS["4-3-3"]),
      mirrorX(FORMATIONS["4-3-3"]),
    ],
    [
      [["run",60,27,76,32],["run",58,52,80,50],["pass",76,32,80,50],["run",20,26,30,30]],
      [["pass",80,50,58,12],["run",58,12,70,18],["pass",58,12,70,18]],
    ],
  ),
  "Low block & counter (2 phases)": tplPhases(
    ["Compact 4-4-2, cover shadows", "Win it deep — counter in 5 seconds"],
    [
      [[8,32],[20,12],[18,25],[18,39],[20,52],[36,16],[35,27],[35,37],[36,48],[50,28],[50,36]],
      [[8,32],[20,12],[18,25],[18,39],[20,52],[36,16],[35,27],[35,37],[36,48],[50,28],[50,36]],
    ],
    [
      mirrorX(FORMATIONS["4-3-3"]),
      mirrorX(FORMATIONS["4-3-3"]),
    ],
    [
      [["run",50,28,40,24],["run",36,16,30,20]],
      [["pass",35,27,50,28],["pass",50,28,70,20],["run",50,36,74,28],["pass",70,20,74,28]],
    ],
  ),
};

const Board = {
  state: null,
  save() { localStorage.setItem(BOARD_KEY, JSON.stringify(this.state)); },
  load() {
    try { this.state = JSON.parse(localStorage.getItem(BOARD_KEY)); } catch {}
    if (!this.state || !this.state.phases || !this.state.phases.length) {
      // migrate v1 (single-team board) into a two-team, one-phase state
      let old = null;
      try { old = JSON.parse(localStorage.getItem("pitchcraft.board.v1")); } catch {}
      const us = (old && old.players ? old.players : FORMATIONS["4-3-3"].map((p, i) => ({ x: p[0], y: p[1], num: i + 1 })))
        .map(p => ({ ...p, team: "us" }));
      const formation = old && old.formation ? old.formation : "4-3-3";
      this.state = {
        formation,
        oppFormation: "4-4-2",
        phase: 0,
        phases: [{ name: "Phase 1", us, them: this.oppTeam("4-4-2"), arrows: (old && old.arrows) || [], cones: (old && old.cones) || [] }],
      };
    }
    this.state.phase = Math.min(this.state.phase || 0, this.state.phases.length - 1);
  },
  oppTeam(name) {
    return mirrorX(FORMATIONS[name]).map((p, i) => ({ x: p[0], y: p[1], num: i + 1, team: "them" }));
  },
  cur() { return this.state.phases[this.state.phase]; },
  setFormation(name) {
    this.state.formation = name;
    const c = this.cur();
    c.us = FORMATIONS[name].map((p, i) => ({ x: p[0], y: p[1], num: i + 1, team: "us" }));
    c.arrows = []; c.cones = [];
    this.save(); this.paint();
  },
  setOpp(name) {
    this.state.oppFormation = name;
    const c = this.cur();
    c.them = this.oppTeam(name);
    c.arrows = []; c.cones = [];
    this.save(); this.paint();
  },
  addPhase() {
    const prev = this.cur();
    this.state.phases.push({
      name: `Phase ${this.state.phases.length + 1}`,
      us: prev.us.map(p => ({ ...p })),
      them: prev.them.map(p => ({ ...p })),
      arrows: [], cones: [],
    });
    this.state.phase = this.state.phases.length - 1;
    this.save(); this.paint();
  },
  dropPhase() {
    if (this.state.phases.length < 2) return;
    this.state.phases.splice(this.state.phase, 1);
    this.state.phase = Math.max(0, this.state.phase - 1);
    this.save(); this.paint();
  },
  renamePhase() {
    const name = prompt("Phase name", this.cur().name);
    if (name && name.trim()) { this.cur().name = name.trim().slice(0, 32); this.save(); this.paint(); }
  },
  loadTemplate(key) {
    const phases = JSON.parse(JSON.stringify(TEMPLATES[key]));
    this.state = { formation: this.state.formation, oppFormation: this.state.oppFormation, phase: 0, phases };
    this.save(); this.paint();
  },
  snapshot() { return JSON.parse(JSON.stringify(this.state)); },
};

/* static mini diagram of a saved board snapshot (used by the Game Model) */
function boardThumb(snap) {
  const ph = snap.phases[0];
  let inner = "";
  for (const a of ph.arrows) {
    inner += `<line x1="${a.from[0]}" y1="${a.from[1]}" x2="${a.to[0]}" y2="${a.to[1]}"
      stroke="${a.type === "pass" ? "rgba(255,255,255,0.55)" : "rgba(212,247,74,0.55)"}" stroke-width="0.4"
      stroke-dasharray="${a.type === "pass" ? "0" : "2 1.6"}"/>`;
  }
  const dot = (p, fill) => {
    inner += `<circle cx="${p.x}" cy="${p.y}" r="2.2" fill="${fill}" stroke="rgba(0,0,0,0.4)" stroke-width="0.3"/>
      <text x="${p.x}" y="${p.y + 0.9}" text-anchor="middle" font-size="${p.num > 9 ? 1.8 : 2.4}" font-weight="700" fill="#06130a">${p.num}</text>`;
  };
  for (const p of ph.us) dot(p, "#2fe37a");
  for (const p of ph.them) dot(p, "#ff5470");
  for (const cn of ph.cones) inner += `<path d="M0,0 L1.6,2.6 L-1.6,2.6 Z" fill="#ff8a3d" transform="translate(${cn[0]},${cn[1]})"/>`;
  return pitchSVG("bd-" + Math.random().toString(36).slice(2, 7)).replace("</svg>", inner + "</svg>");
}

function renderBoard(container) {
  Board.load();
  container.innerHTML = `
    <div class="page">
      <h1>Tactics Board</h1>
      <p class="sub">Two teams, multi-phase scenarios. Drag players, draw runs and passes, press Play.</p>
      <div class="toolbar" style="margin-top:12px">
        <select class="tool-btn" id="b-form" title="Your team">
          ${Object.keys(FORMATIONS).map(f => `<option ${f === Board.state.formation ? "selected" : ""}>${f}</option>`).join("")}
        </select>
        <select class="tool-btn" id="b-opp" title="Opponent">
          ${Object.keys(FORMATIONS).map(f => `<option ${f === Board.state.oppFormation ? "selected" : ""}>${f} ✕</option>`).join("")}
        </select>
        ${TOOLS.map(t => `<button class="tool-btn" data-tool="${t.id}">${t.label}</button>`).join("")}
        <button class="tool-btn" id="b-play">▶ Play</button>
        <button class="tool-btn danger" id="b-clear">Clear</button>
      </div>
      <div class="toolbar" style="margin-top:8px">
        <select class="tool-btn" id="b-tpl">
          <option>Load scenario…</option>
          ${Object.keys(TEMPLATES).map(t => `<option>${t}</option>`).join("")}
        </select>
        <button class="tool-btn" id="b-save-gm">★ Save to Game Model</button>
      </div>
      <div class="chip-row" id="b-phases" style="margin-top:10px"></div>
      <div class="board-stage" id="b-stage"></div>
      <p class="hint" id="b-hint">Drag any player (yours green, opponents red). Pick a tool, then drag on the pitch.</p>
      <div class="card section" id="b-workflow" style="display:none"></div>
      <div class="chip-row" id="b-gm-target" style="display:none"></div>
    </div>`;
  const stage = document.getElementById("b-stage");
  Workflow.load();
  const activeCycle = Workflow.active();
  if (activeCycle) {
    const workflowCard = container.querySelector("#b-workflow");
    workflowCard.style.display = "";
    workflowCard.innerHTML = `
      <h2>Coaching cycle · Board response</h2>
      <p style="font-size:14px;line-height:1.5;margin-top:6px">${Workflow.escape(activeCycle.problem)}</p>
      <p class="sub" style="margin-top:6px">Create a tactical response with at least one movement or pass, then explain the decision.</p>
      <textarea id="b-cycle-rationale" maxlength="1000" placeholder="Why should this response address the match problem?" style="width:100%;min-height:64px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5"></textarea>
      <p class="sub" id="b-cycle-status" role="status" style="margin-top:6px"></p>
      <button class="tool-btn" id="b-cycle-save" style="margin-top:6px">Save response → Session Builder</button>`;
    workflowCard.querySelector("#b-cycle-save").addEventListener("click", () => {
      const status = workflowCard.querySelector("#b-cycle-status");
      { const t = workflowCard.querySelector("#b-cycle-rationale"); if (t) t.addEventListener("input", () => { status.textContent = ""; }); }
      const snapshot = Board.snapshot();
      const rationale = workflowCard.querySelector("#b-cycle-rationale").value.trim();
      const changed = JSON.stringify(snapshot) !== JSON.stringify(activeCycle.baselines.board);
      const hasAction = snapshot.phases.some((phase) => phase.arrows && phase.arrows.length > 0);
      if (!changed || !hasAction) {
        status.textContent = "Change the board and add at least one pass or run arrow before saving.";
        return;
      }
      if (rationale.length < 20) {
        status.textContent = "Explain your tactical decision in at least 20 characters.";
        return;
      }
      try {
        Workflow.recordStage("board", { snapshot, rationale });
        App.navigate("session");
      } catch (error) {
        status.textContent = error.message;
      }
    });
  }
  stage.innerHTML = pitchSVG("board");
  const svg = stage.querySelector("svg");
  let tool = "move";

  const setTool = (t) => {
    tool = t;
    container.querySelectorAll("[data-tool]").forEach(b => b.classList.toggle("active", b.dataset.tool === t));
  };
  setTool("move");
  container.querySelectorAll("[data-tool]").forEach(b => b.addEventListener("click", () => setTool(b.dataset.tool)));
  container.querySelector("#b-form").addEventListener("change", (e) => Board.setFormation(e.target.value));
  container.querySelector("#b-opp").addEventListener("change", (e) => Board.setOpp(e.target.value.replace(" ✕", "")));
  container.querySelector("#b-tpl").addEventListener("change", (e) => {
    if (TEMPLATES[e.target.value]) Board.loadTemplate(e.target.value);
    e.target.selectedIndex = 0;
  });
  container.querySelector("#b-clear").addEventListener("click", () => {
    const c = Board.cur();
    c.arrows = []; c.cones = [];
    Board.save(); Board.paint();
  });

  // ---- phase chips ----
  const paintPhases = () => {
    const row = container.querySelector("#b-phases");
    row.innerHTML = Board.state.phases.map((p, i) =>
      `<button class="chip ${i === Board.state.phase ? "active" : ""}" data-ph="${i}">${p.name}</button>`).join("")
      + `<button class="chip" data-ph-add>+ Add phase</button>`
      + (Board.state.phases.length > 1 ? `<button class="chip" data-ph-drop>✕ Delete</button>` : "")
      + `<button class="chip" data-ph-rename>✎ Rename</button>`;
    row.querySelectorAll("[data-ph]").forEach(b => b.addEventListener("click", () => {
      Board.state.phase = +b.dataset.ph; Board.save(); Board.paint();
    }));
    row.querySelector("[data-ph-add]").addEventListener("click", () => Board.addPhase());
    const drop = row.querySelector("[data-ph-drop]");
    if (drop) drop.addEventListener("click", () => Board.dropPhase());
    row.querySelector("[data-ph-rename]").addEventListener("click", () => Board.renamePhase());
  };

  // ---- save to game model ----
  const gmRow = container.querySelector("#b-gm-target");
  container.querySelector("#b-save-gm").addEventListener("click", () => {
    gmRow.style.display = gmRow.style.display === "none" ? "" : "none";
    gmRow.innerHTML = `<span class="sub" style="align-self:centre;margin-right:6px">Attach to:</span>` +
      GM_BOARD_PHASES.map(p => `<button class="chip" data-gm-save="${p.id}">${p.name}</button>`).join("");
    gmRow.querySelectorAll("[data-gm-save]").forEach(b => b.addEventListener("click", () => {
      GameModel.load();
      GameModel.diagrams[b.dataset.gmSave] = GameModel.diagrams[b.dataset.gmSave] || [];
      GameModel.diagrams[b.dataset.gmSave].push({ date: Date.now(), board: Board.snapshot() });
      GameModel.save();
      b.textContent = "✓ Saved";
      setTimeout(() => { gmRow.style.display = "none"; }, 700);
    }));
  });

  // ---- painting dynamic layer ----
  const g = document.createElementNS("http://www.w3.org/2000/svg", "g");
  svg.appendChild(g);
  let playerNodes = [];
  const pt = (ev) => {
    const r = svg.getBoundingClientRect();
    return [ (ev.clientX - r.left) / r.width * PITCH.w, (ev.clientY - r.top) / r.height * PITCH.h ];
  };
  const THEM_FILL = "#ff5470", US_FILL = "#2fe37a";

  Board.paint = function paint() {
    const c = Board.cur();
    paintPhases();
    g.innerHTML = "";
    for (const a of c.arrows) {
      const [x1, y1] = a.from, [x2, y2] = a.to;
      g.innerHTML += `<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}"
        stroke="${a.type === "pass" ? "rgba(255,255,255,0.85)" : "#d4f74a"}" stroke-width="0.6"
        stroke-dasharray="${a.type === "pass" ? "0" : "2 1.6"}" marker-end="url(#arrow-${a.type})"/>`;
    }
    for (const cn of c.cones) {
      g.innerHTML += `<path d="M0,0 L1.8,3 L-1.8,3 Z" fill="#ff8a3d" transform="translate(${cn[0]},${cn[1]})"/>`;
    }
    const playerSVG = (p, fill) => `<circle cx="${p.x}" cy="${p.y}" r="2.6" fill="${fill}" stroke="rgba(0,0,0,0.4)" stroke-width="0.3"
        data-num="${p.num}" data-team="${p.team}" style="cursor:grab"/>
      <text x="${p.x}" y="${p.y + 1}" text-anchor="middle" font-size="2.8" font-weight="700" fill="#06130a" style="pointer-events:none">${p.num}</text>`;
    for (const p of c.them) g.innerHTML += playerSVG(p, THEM_FILL);
    for (const p of c.us) g.innerHTML += playerSVG(p, US_FILL);
    const defs = document.createElementNS("http://www.w3.org/2000/svg", "defs");
    defs.innerHTML = `<marker id="arrow-pass" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="5" markerHeight="5" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="rgba(255,255,255,0.85)"/></marker>
      <marker id="arrow-run" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="5" markerHeight="5" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="#d4f74a"/></marker>`;
    g.appendChild(defs);
    playerNodes = [...g.querySelectorAll("circle[data-num]")];
    attachDrag();
  };

  function attachDrag() {
    playerNodes.forEach(c => {
      c.onpointerdown = (ev) => {
        if (tool !== "move" && tool !== "erase") return;
        ev.stopPropagation();
        const num = +c.dataset.num, team = c.dataset.team;
        const key = team === "them" ? "them" : "us";
        const list = Board.cur()[key];
        const player = list.find(p => p.num === num);
        if (tool === "erase") {
          Board.cur()[key] = list.filter(p => p.num !== num);
          Board.save(); Board.paint(); return;
        }
        c.setPointerCapture(ev.pointerId);
        const move = (e) => {
          const [x, y] = pt(e);
          player.x = Math.max(2, Math.min(PITCH.w - 2, x));
          player.y = Math.max(2, Math.min(PITCH.h - 2, y));
          Board.paint();
        };
        const up = () => {
          c.onpointermove = null; c.onpointerup = null;
          Board.save();
        };
        c.onpointermove = move;
        c.onpointerup = up;
      };
    });
  }

  // drag on empty pitch: draw arrow or place cone
  let drawing = null;
  svg.onpointerdown = (ev) => {
    const c = Board.cur();
    const [x, y] = pt(ev);
    if (tool === "cone") {
      c.cones.push([x, y]); Board.save(); Board.paint(); return;
    }
    if (tool === "run" || tool === "pass") {
      let from = [x, y];
      for (const p of [...c.us, ...c.them]) if (Math.hypot(p.x - x, p.y - y) < 4) from = [p.x, p.y];
      drawing = { type: tool, from, to: from };
      svg.setPointerCapture(ev.pointerId);
    } else if (tool === "erase") {
      const near = (a) => Math.hypot((a.from[0]+a.to[0])/2 - x, (a.from[1]+a.to[1])/2 - y) < 5;
      const ai = c.arrows.findIndex(near);
      if (ai >= 0) { c.arrows.splice(ai, 1); Board.save(); Board.paint(); return; }
      const ci = c.cones.findIndex(cn => Math.hypot(cn[0]-x, cn[1]-y) < 4);
      if (ci >= 0) { c.cones.splice(ci, 1); Board.save(); Board.paint(); }
    }
  };
  svg.onpointermove = (ev) => {
    if (!drawing) return;
    drawing.to = pt(ev);
    const temp = { ...drawing };
    const others = Board.cur().arrows;
    Board.cur().arrows = [...others, temp];
    Board.paint();
    Board.cur().arrows = others;
    drawing._paintTemp = temp;
  };
  svg.onpointerup = () => {
    if (!drawing) return;
    if (Math.hypot(drawing.to[0]-drawing.from[0], drawing.to[1]-drawing.from[1]) > 2) {
      Board.cur().arrows.push({ type: drawing.type, from: drawing.from, to: drawing.to });
      Board.save();
    }
    drawing = null; Board.paint();
  };

  // ---- animate: phases back-to-back; ball follows passes, runners follow run arrows ----
  container.querySelector("#b-play").addEventListener("click", () => {
    const phases = Board.state.phases;
    const n = phases.length;
    const animEntities = [];
    let anyArrows = false;
    phases.forEach((c, i) => {
      if (!c.arrows.length) return;
      anyArrows = true;
      const off = i / n, seg = 1 / n;
      const map = (t) => off + t * seg;
      const ballArrows = c.arrows.filter(a => a.type === "pass");
      if (ballArrows.length) {
        animEntities.push({
          id: "ball" + i, type: "ball",
          path: [ballArrows[0].from, ...ballArrows.map(a => a.to)],
          times: ballArrows.length > 1 ? ballArrows.map((_, k) => map(k / (ballArrows.length - 1))) : [off, off + seg],
        });
      }
      for (const a of c.arrows.filter(a => a.type === "run")) {
        const all = [...c.us, ...c.them];
        const p = all.find(pl => Math.hypot(pl.x - a.from[0], pl.y - a.from[1]) < 4)
          || all.reduce((b, pl) => Math.hypot(pl.x-a.from[0],pl.y-a.from[1]) < Math.hypot(b.x-a.from[0],b.y-a.from[1]) ? pl : b);
        animEntities.push({
          id: `run${i}-${a.from.join(",")}`, type: "player", num: p.num, team: p.team,
          path: [a.from, a.to], times: [map(ballArrows.length ? 0.2 : 0), map(1)],
        });
      }
    });
    if (!anyArrows) return;
    Anim.destroyAll();
    const dur = Math.max(2, n * 3);
    const first = phases[0];
    const stage = document.createElement("div");
    stage.className = "stage-wrap";
    stage.innerHTML = pitchSVG("bplay");
    const s = stage.querySelector("svg");
    const bg = (p, fill, op) => `<circle cx="${p.x}" cy="${p.y}" r="2.4" fill="${fill}" opacity="${op}"/>
      <text x="${p.x}" y="${p.y+0.9}" text-anchor="middle" font-size="2.6" font-weight="700" fill="rgba(230,255,240,${op * 0.5})">${p.num}</text>`;
    for (const p of first.them) s.innerHTML += bg(p, THEM_FILL, 0.35);
    for (const p of first.us) s.innerHTML += bg(p, US_FILL, 0.35);
    for (const c of phases) for (const cn of c.cones) s.innerHTML += `<path d="M0,0 L1.8,3 L-1.8,3 Z" fill="#ff8a3d" opacity="0.5" transform="translate(${cn[0]},${cn[1]})"/>`;
    for (const c of phases) for (const a of c.arrows) {
      s.innerHTML += `<line x1="${a.from[0]}" y1="${a.from[1]}" x2="${a.to[0]}" y2="${a.to[1]}" stroke="${a.type==="pass"?"rgba(255,255,255,0.3)":"rgba(212,247,74,0.3)"}" stroke-width="0.4" stroke-dasharray="2 2"/>`;
    }
    stage.style.position = "fixed"; stage.style.inset = "0"; stage.style.zIndex = "35";
    stage.style.background = "rgba(4,7,14,0.9)"; stage.style.display = "grid"; stage.style.placeItems = "centre";
    stage.style.padding = "20px"; stage.style.cursor = "pointer";
    stage.title = "Tap to close";
    document.body.appendChild(stage);
    const inner = document.createElement("div");
    inner.style.width = "100%"; inner.style.maxWidth = "700px";
    stage.appendChild(inner);
    const inst = Anim.render(inner, { duration: dur, entities: animEntities });
    stage.addEventListener("click", () => { inst.destroy(); stage.remove(); });
  });

  practiceSubmissionPanel(container, "board", () => Board.snapshot());
  Board.paint();
}
