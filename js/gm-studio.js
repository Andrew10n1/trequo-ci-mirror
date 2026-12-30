/* Game Model Studio: visual formation/role/principle builder + explainable stress tests + sparring partner.
   Stress tests are qualitative traces with stated assumptions, not predictions. The critique is rule-based
   (offline). "Ask Coach K" uses the existing /api/tutor endpoint (online, same contract as the Coach K tab). */

const GMS_KEY = "pitchcraft.gmstudio.v1";
const GMS_LABELS = {
  phases: { buildUp: "Build-up", attack: "Attack", defend: "Defend", transAtt: "Win the ball", transDef: "Lose the ball" },
  triggers: { backPass: "opponent plays a back pass", poorTouch: "opponent has a poor touch", wideReceiver: "ball goes to a wide player", ballLoss: "we lose the ball", ballWon: "we win the ball", goalKick: "goal kick", keeperHolds: "keeper holds the ball", opponentTurns: "opponent turns towards goal" },
  actions: { press: "press the ball", dropBlock: "drop into a low block", overload: "overload the ball side", switchPlay: "switch play", playThrough: "play through the lines", longBall: "go long to a target", counterPress: "counter-press", restDefence: "keep rest defence behind the ball", directCounter: "counter directly", holdPossession: "keep the ball" },
  opponents: null,
};
/* where each action shows on the pitch: [x, y, w, h] zone (we attack left to right) + colour */
const GMS_VIZ = {
  press: { zone: [42, 4, 30, 56], color: "#ff8a3d", label: "press" },
  dropBlock: { zone: [4, 8, 30, 48], color: "#5aa9ff", label: "low block" },
  overload: { zone: [40, 4, 36, 20], color: "#2fe37a", label: "overload" },
  switchPlay: { arrow: [[52, 12], [52, 52]], color: "#2fe37a", label: "switch" },
  playThrough: { arrow: [[14, 32], [48, 32]], color: "#2fe37a", label: "through" },
  longBall: { arrow: [[10, 32], [66, 20]], color: "#ffd24a", label: "long" },
  counterPress: { zone: [26, 14, 24, 36], color: "#ff5a7a", label: "counter-press" },
  restDefence: { zone: [22, 18, 18, 28], color: "#b48aff", label: "rest defence" },
  directCounter: { arrow: [[30, 32], [82, 32]], color: "#ffd24a", label: "counter" },
  holdPossession: { zone: [28, 14, 30, 36], color: "#2fe37a", label: "keep ball" },
};

const GMStudio = {
  state: { oppForm: "4-4-2", model: null, phase: "buildup", opp: "highPress", scen: "hp-buildup", saved: null, result: null, compare: null, sel: null },
  load() {
    try { const d = JSON.parse(localStorage.getItem(GMS_KEY)); if (d && d.model) { this.state.model = d.model; this.state.model.roles = this.state.model.roles || {}; this.state.model.pos = this.state.model.pos || {}; this.state.model.opp = this.state.model.opp || {}; GMSim.PHASES.forEach(p => { this.state.model.roles[p] = this.state.model.roles[p] || {}; this.state.model.pos[p] = this.state.model.pos[p] || {}; }); this.state.saved = d.saved || null; } } catch {}
    if (!this.state.model) this.state.model = GMSim.emptyModel();
  },
  save() { localStorage.setItem(GMS_KEY, JSON.stringify({ model: this.state.model, saved: this.state.saved })); },
  esc(s) { return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;"); },

  /* ---- pure view builders (unit-testable) ---- */
  oppPositions(oppKey, form) {
    const o = GMSim.OPPONENTS[oppKey]; if (!o) return [];
    const k = 0.55 + 0.45 * o.line;
    return (GMSim.POSITIONS[form] || GMSim.POSITIONS["4-4-2"]).map(([x, y]) => [100 - x * k, y]);
  },
  pitchHTML(model, phase, oppKey, selected, oppForm) {
    const ph = model.phases[phase];
    const pts = GMSim.effectivePositions(model, phase);
    const home = GMSim.POSITIONS[ph.formation] || GMSim.POSITIONS["4-3-3"];
    const overlays = ph.principles.map((p, i) => {
      const v = GMS_VIZ[p.action]; if (!v) return "";
      if (v.zone) {
        const [x, y, w, h] = v.zone;
        return `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="3" fill="${v.color}" fill-opacity="0.16" stroke="${v.color}" stroke-width="0.4" stroke-dasharray="1.5 1"/><text x="${x + 1.5}" y="${y + 4}" font-size="2.8" fill="${v.color}">${this.esc(v.label)}</text>`;
      }
      const [[x1, y1], [x2, y2]] = v.arrow;
      const off = (i % 3) * 2;
      return `<line x1="${x1}" y1="${y1 + off}" x2="${x2}" y2="${y2 + off}" stroke="${v.color}" stroke-width="0.7" stroke-dasharray="2 1" marker-end="url(#gmsArrow)"/><text x="${(x1 + x2) / 2}" y="${(y1 + y2) / 2 + off - 1.5}" font-size="2.8" fill="${v.color}" text-anchor="middle">${this.esc(v.label)}</text>`;
    }).join("");
    const roles = (model.roles && model.roles[phase]) || {};
    const opp = oppKey ? this.oppPositions(oppKey, oppForm).map(([x, y]) => `<circle cx="${x.toFixed(1)}" cy="${y}" r="2" fill="#ff5a7a" fill-opacity="0.75" stroke="#04070e" stroke-width="0.3" data-opp="1"/>`).join("") : "";
    const shifts = pts.map(([x, y], i) => (Math.abs(x - home[i][0]) + Math.abs(y - home[i][1]) > 1) ? `<line x1="${home[i][0]}" y1="${home[i][1]}" x2="${x}" y2="${y}" stroke="#fff" stroke-width="0.4" stroke-dasharray="1 1" opacity="0.7" marker-end="url(#gmsArrow)"/>` : "").join("");
    const dots = pts.map(([x, y], i) => `<g data-player="${i}" style="cursor:grab;touch-action:none"><circle cx="${x}" cy="${y}" r="2.3" fill="${i === 0 ? "#ffd24a" : "#2fe37a"}" stroke="${selected === i ? "#fff" : "#04070e"}" stroke-width="${selected === i ? 0.8 : 0.4}"/><text x="${x}" y="${y + 0.9}" font-size="2.4" text-anchor="middle" fill="#04070e" font-weight="700" pointer-events="none">${i + 1}</text>${roles[i] ? `<text x="${x}" y="${y + 5}" font-size="2.2" text-anchor="middle" fill="#fff" pointer-events="none">${this.esc((GMSim.ROLES[roles[i]] || "").split(" (")[0])}</text>` : ""}</g>`).join("");
    const base = pitchSVG("gms-pitch").replace("</svg>", `<defs><marker id="gmsArrow" viewBox="0 0 6 6" refX="5" refY="3" markerWidth="4" markerHeight="4" orient="auto"><path d="M0,0 L6,3 L0,6 z" fill="#ffd24a"/></marker></defs>${opp}${overlays}${shifts}${dots}</svg>`);
    return base;
  },
  scenarioHTML(res) {
    if (!res) return `<p class="sub">Pick a situation and run the stress test. You get a step-by-step trace of what your principles do, not a score.</p>`;
    const col = { covered: "#2fe37a", partial: "#ff8a3d", exposed: "#ff5a7a", na: "#8f9eb4" };
    const lab = { covered: "Answered on paper", partial: "Partly answered", exposed: "No answer in your model yet", na: "Not tested: does not apply to your model" };
    return `<div style="margin-top:8px"><strong style="color:${col[res.status]}">${lab[res.status]}</strong> · <span style="font-size:14px">${this.esc(res.title)}</span></div>
      ${res.steps.map(st => `<div style="display:flex;gap:8px;margin-top:8px;font-size:13.5px;line-height:1.5"><span style="width:18px;color:var(--muted)">${st.n}</span><div><strong style="color:${st.ok === undefined ? "var(--text)" : st.ok ? "#2fe37a" : "#ff5a7a"}">${st.ok === undefined ? this.esc(st.label || "Situation") : st.ok ? "✓ " + this.esc(st.label) : "✕ " + this.esc(st.label)}</strong><div style="color:var(--muted)">${this.esc(st.text)}</div></div></div>`).join("")}
      ${res.toFix.length && res.lessons && res.lessons.length && typeof LESSONS !== "undefined" ? `<div style="margin-top:8px"><span class="sub">Study next:</span> ${res.lessons.filter(id => LESSONS[id]).map(id => { const open = this.lessonOpen(id); return `<button class="chip" data-gms-lesson="${id}" data-locked="${open ? "0" : "1"}" title="${open ? "" : "Locked until the previous lesson in its track is complete. Opens the track list."}">${open ? "" : "🔒 "}${this.esc(LESSONS[id].title.slice(0, 48))}</button>`; }).join("")}</div>` : ""}
      <p class="sub" style="margin-top:10px"><strong>Assumptions:</strong> ${res.assumptions.map(a => this.esc(a)).join(" ")}</p>
      <p class="sub" style="margin-top:4px;font-style:italic">${this.esc(res.note)} Real outcomes depend on player quality, fitness, game state and execution.</p>`;
  },
  traitsHTML(model) {
    const t = GMSim.traits(model);
    const names = { press: "Pressing emphasis", build: "Build-up emphasis", width: "Width", restDef: "Declared cover", counterPress: "Counter-press emphasis", counter: "Counter-attack emphasis" };
    const lvl = (x) => x >= 0.65 ? "high" : x >= 0.4 ? "medium" : "low";
    return `<p class="sub">Read from your principles and shape. A rough guide to what your model emphasises, not a measurement.</p>` + Object.keys(names).map(k => `<div style="display:flex;gap:8px;margin-top:4px;font-size:13px"><span style="width:170px;color:var(--muted)">${names[k]}</span><strong>${lvl(t[k])}</strong></div>`).join("");
  },
  critiqueHTML(items) {
    if (!items.length) return `<p class="sub">No structural problems found. That does not mean the model works. Test it against every opponent type and change one thing at a time.</p>`;
    const col = { high: "#ff5a7a", med: "#ff8a3d", low: "#8a93a8" };
    return items.map(c => `<div style="border-left:3px solid ${col[c.severity]};padding:4px 10px;margin-top:8px"><strong style="font-size:14px">${this.esc(c.title)}</strong><p class="sub" style="margin-top:2px">${this.esc(c.why)}</p><p style="font-size:13.5px;margin-top:2px;color:var(--green)">Try: ${this.esc(c.tryIt)}</p></div>`).join("");
  },
  compareHTML(rows) {
    if (!rows) return "";
    const lab = { covered: "Answered", partial: "Partly", exposed: "No answer yet", na: "Not tested" };
    return `<table style="width:100%;font-size:13px;margin-top:8px;border-collapse:collapse"><tr style="color:var(--muted);text-align:left"><th>Situation</th><th>Version A</th><th>Now</th></tr>${rows.map(r => `<tr><td>${this.esc(r.title)}</td><td>${lab[r.a]}</td><td>${lab[r.b]}</td></tr>`).join("")}</table>`;
  },
  lessonOpen(id) { try { Curriculum.load(); return !!Curriculum.prerequisiteSatisfied(id); } catch { return false; } },
  principleLine(p) { return `When ${GMS_LABELS.triggers[p.trigger]}: ${GMS_LABELS.actions[p.action]}.`; },
  /* summary for Coach K, plain text */
  summaryText(model, res, issues) {
    const lines = ["My game model (sandbox):"];
    GMSim.PHASES.forEach(p => { const ph = model.phases[p]; const rl = Object.entries(model.roles[p] || {}).map(([i, r]) => `player ${+i + 1}: ${GMSim.ROLES[r]}`).join(", "); lines.push(`${GMS_LABELS.phases[p]} (${ph.formation}): ` + (ph.principles.map(x => this.principleLine(x)).join(" ") || "no principles yet") + (rl ? ` Roles: ${rl}.` : "")); });
    GMScenarios.runAll(model).forEach(r => lines.push(`Stress test "${r.title}": ${r.status}${r.toFix.length ? " (open: " + r.toFix.join("; ") + ")" : ""}`));
    if (issues.length) lines.push("Rule-based flags: " + issues.map(i => i.title).join("; "));
    lines.push("Challenge my thinking: what will an opponent do to exploit this? Ask me questions before advising.");
    return lines.join("\n");
  },
  /* push principles into the existing text-based Game Model, without touching its code */
  exportToTextModel(model) {
    const map = { buildUp: "build", attack: "attack", defend: "defence", transAtt: "transitions", transDef: "transitions" };
    const out = {};
    GMSim.PHASES.forEach(p => { model.phases[p].principles.forEach(x => { (out[map[p]] = out[map[p]] || []).push(this.principleLine(x)); }); });
    return out;
  },
};

function renderGameLab(container) {
  GMStudio.load();
  const S = GMStudio.state;
  container.innerHTML = `<div class="page" id="gms-root"></div>`;
  const root = document.getElementById("gms-root");
  const opts = (obj, sel) => Object.entries(obj).map(([k, v]) => `<option value="${k}" ${k === sel ? "selected" : ""}>${GMStudio.esc(v)}</option>`).join("");
  const oppNames = Object.fromEntries(Object.entries(GMSim.OPPONENTS).map(([k, v]) => [k, v.name]));

  const render = () => {
    const m = S.model, ph = m.phases[S.phase];
    const issues = GMSim.critique(m, S.opp);
    root.innerHTML = `
      <h1>Game Model</h1>
      <p class="sub">Build your game model visually, then stress test it against concrete opponent situations. Stress tests and the sparring partner are rule-based, explainable and work offline. They check your thinking, they do not predict results.</p>
      <div class="chip-row" style="margin-top:10px">${GMSim.PHASES.map(p => `<button class="chip ${p === S.phase ? "active" : ""}" data-phase="${p}">${GMS_LABELS.phases[p]}</button>`).join("")}</div>
      <div class="card section">
        <div class="stage-wrap">${GMStudio.pitchHTML(m, S.phase, S.opp, S.sel, (m.opp && m.opp[S.phase]) || "4-4-2")}</div>
        <div class="chip-row" style="margin-top:8px">${Object.keys(GMSim.FORMATIONS).map(f => `<button class="chip ${f === ph.formation ? "active" : ""}" data-form="${f}">${f}</button>`).join("")}</div>
        <p class="sub" style="margin-top:6px">Drag a player to change their starting position (a dashed line shows the shift). Tap to give a role. Opponent shape:</p>
        <div class="chip-row">${Object.keys(GMSim.FORMATIONS).map(f => `<button class="chip ${f === ((m.opp && m.opp[S.phase]) || "4-4-2") ? "active" : ""}" data-oppform="${f}">${f}</button>`).join("")}<button class="chip" id="gms-reset-pos">Reset positions</button></div>
        <h2 style="margin-top:6px">Principles · ${GMS_LABELS.phases[S.phase]}</h2>
        ${ph.principles.length ? ph.principles.map((p, i) => `<div style="display:flex;gap:8px;align-items:centre;margin-top:6px;font-size:14px"><span style="flex:1">${GMStudio.esc(GMStudio.principleLine(p))}</span><button class="chip" data-del="${i}" aria-label="Remove principle">✕</button></div>`).join("") : `<p class="sub">No principles yet. Add a trigger and an action.</p>`}
        <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:10px">
          <select id="gms-trig" class="tool-btn" style="max-width:100%">${opts(GMS_LABELS.triggers)}</select>
          <select id="gms-act" class="tool-btn" style="max-width:100%">${opts(GMS_LABELS.actions)}</select>
          <button class="tool-btn" id="gms-add">+ Add principle</button></div>
        ${S.sel !== null ? `<div style="margin-top:10px;font-size:13.5px">Player ${S.sel + 1} role in ${GMS_LABELS.phases[S.phase]}: <select id="gms-role" class="tool-btn"><option value="">No special role</option>${opts(GMSim.ROLES, (m.roles[S.phase] || {})[S.sel])}</select></div>` : `<p class="sub" style="margin-top:8px">Tap a player on the pitch to give them a role.</p>`}
      </div>
      <div class="card section"><h2>Team profile</h2><p class="sub">What your model leans on.</p>${GMStudio.traitsHTML(m)}</div>
      <div class="card section"><h2>Stress test</h2>
        <p class="sub"><strong>How to read this:</strong> status comes from simple rules of thumb written by the app author, not from the books or match data. They test whether your own principles are complete and consistent.</p>
        <p class="sub">The red players on the pitch are the opponent. Pick a situation and see, step by step, whether your principles answer it. No scores: this checks your thinking, not the future.</p>
        <div style="display:flex;gap:6px;flex-direction:column;margin-top:6px"><select id="gms-scen" class="tool-btn" style="width:100%;max-width:100%;white-space:normal;text-overflow:ellipsis">${GMScenarios.SCENARIOS.map(x => `<option value="${x.id}" ${x.id === S.scen ? "selected" : ""}>${GMStudio.esc(x.title)}</option>`).join("")}</select><button class="tool-btn" id="gms-run">▶ Run stress test</button></div>
        <div id="gms-res">${GMStudio.scenarioHTML(S.result)}</div></div>
      <div class="card section"><h2>Sparring partner (rule-based, offline)</h2><p class="sub">Rule-of-thumb flags, not AI and not source-verified.</p>${GMStudio.critiqueHTML(issues)}
        <button class="tool-btn" id="gms-coachk" style="margin-top:10px">Ask Coach K to challenge it (online)</button>
        <div id="gms-coachk-out" class="sub" style="margin-top:8px" role="status"></div></div>
      <div class="card section"><h2>Experiment</h2><p class="sub">Save this version, change one idea, then compare how each version answers all six situations.</p>
        <button class="tool-btn" id="gms-savever">Save as version A</button>
        <button class="tool-btn" id="gms-cmp" ${S.saved ? "" : "disabled"}>Compare now vs version A</button>
        <div>${GMStudio.compareHTML(S.compare)}</div>
        <button class="tool-btn" id="gms-export" style="margin-top:10px">Add principles to my text Game Model</button>
        <p class="sub" id="gms-status" role="status"></p></div>`;
    root.querySelectorAll("[data-phase]").forEach(b => b.addEventListener("click", () => { S.phase = b.dataset.phase; render(); }));
    root.querySelectorAll("[data-form]").forEach(b => b.addEventListener("click", () => { ph.formation = b.dataset.form; m.pos[S.phase] = {}; S.result = null; GMStudio.save(); render(); }));
    root.querySelectorAll("[data-del]").forEach(b => b.addEventListener("click", () => { ph.principles.splice(+b.dataset.del, 1); S.result = null; GMStudio.save(); render(); }));
    root.querySelector("#gms-add").addEventListener("click", () => {
      GMSim.addPrinciple(m, S.phase, root.querySelector("#gms-trig").value, root.querySelector("#gms-act").value);
      S.result = null; GMStudio.save(); render();
    });
    root.querySelectorAll("[data-gms-lesson]").forEach(b => b.addEventListener("click", () => { if (b.dataset.locked === "1") App.navigate("tracks"); else openLesson(b.dataset.gmsLesson); }));
    root.querySelectorAll("[data-oppform]").forEach(b => b.addEventListener("click", () => { m.opp = m.opp || {}; m.opp[S.phase] = b.dataset.oppform; GMStudio.save(); render(); }));
    // Keep the selected phase / formation / opponent chip visible inside its own scrolling row (no page scroll).
    root.querySelectorAll(".chip-row").forEach(row => {
      const on = row.querySelector(".chip.active");
      if (on && row.scrollWidth > row.clientWidth) row.scrollLeft = Math.max(0, on.offsetLeft - (row.clientWidth - on.offsetWidth) / 2 - row.offsetLeft);
    });
    root.querySelector("#gms-reset-pos").addEventListener("click", () => { m.pos[S.phase] = {}; S.result = null; GMStudio.save(); render(); });
    const svg = root.querySelector("#gms-pitch"); svg.style.touchAction = "none";
    root.querySelectorAll("[data-player]").forEach(g => {
      const idx = +g.dataset.player;
      g.addEventListener("pointerdown", (e) => {
        e.preventDefault();
        const toPitch = (ev) => { const pt = svg.createSVGPoint(); pt.x = ev.clientX; pt.y = ev.clientY; const p = pt.matrixTransform(svg.getScreenCTM().inverse()); return [Math.max(3, Math.min(97, p.x)), Math.max(3, Math.min(61, p.y))]; };
        const start = GMSim.effectivePositions(m, S.phase)[idx].slice();
        const down = toPitch(e); let moved = false, last = start;
        g.setPointerCapture(e.pointerId);
        const move = (ev) => { const p = toPitch(ev); const dx = p[0] - down[0], dy = p[1] - down[1]; if (Math.abs(dx) + Math.abs(dy) > 1.2) moved = true; if (moved) { last = [Math.round(start[0] + dx), Math.round(start[1] + dy)]; g.setAttribute("transform", `translate(${last[0] - start[0]},${last[1] - start[1]})`); } };
        const up = () => {
          g.removeEventListener("pointermove", move); g.removeEventListener("pointerup", up); g.removeEventListener("pointercancel", up);
          if (moved) { m.pos[S.phase][idx] = [Math.max(3, Math.min(97, last[0])), Math.max(3, Math.min(61, last[1]))]; S.result = null; GMStudio.save(); } else { S.sel = idx; }
          render();
        };
        g.addEventListener("pointermove", move); g.addEventListener("pointerup", up); g.addEventListener("pointercancel", up);
      });
    });
    const roleSel = root.querySelector("#gms-role");
    if (roleSel) roleSel.addEventListener("change", (e) => { const r = m.roles[S.phase]; if (e.target.value) r[S.sel] = e.target.value; else delete r[S.sel]; S.result = null; GMStudio.save(); render(); });
    root.querySelector("#gms-scen").addEventListener("change", (e) => { S.scen = e.target.value; S.opp = GMScenarios.SCENARIOS.find(x => x.id === S.scen).opp; S.result = null; render(); });
    root.querySelector("#gms-run").addEventListener("click", () => { S.result = GMScenarios.runScenario(m, GMScenarios.SCENARIOS.find(x => x.id === S.scen)); render(); });
    root.querySelector("#gms-savever").addEventListener("click", () => { S.saved = JSON.parse(JSON.stringify(m)); S.compare = null; GMStudio.save(); render(); });
    root.querySelector("#gms-cmp").addEventListener("click", () => { if (S.saved) { const a = GMScenarios.runAll(S.saved), b = GMScenarios.runAll(m); S.compare = a.map((r, i) => ({ title: r.title, a: r.status, b: b[i].status })); render(); } });
    root.querySelector("#gms-export").addEventListener("click", () => {
      GameModel.load();
      const add = GMStudio.exportToTextModel(m); let n = 0;
      Object.entries(add).forEach(([k, lines]) => { const have = (GameModel.text[k] || ""); const fresh = lines.filter(l => !have.includes(l)); n += fresh.length; if (fresh.length) GameModel.text[k] = (have.trim() ? have.trim() + "\n" : "") + fresh.join("\n"); });
      GameModel.save();
      root.querySelector("#gms-status").textContent = n ? `Added ${n} principle(s) to your text Game Model.` : "Nothing new to add.";
    });
    root.querySelector("#gms-coachk").addEventListener("click", async (e) => {
      const out = root.querySelector("#gms-coachk-out");
      e.target.disabled = true; out.textContent = "Coach K is thinking…";
      try {
        const res = await fetch("/api/tutor", { method: "POST", headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ messages: [{ role: "user", content: GMStudio.summaryText(m, S.result, issues) }], mode: "game-model" }) });
        const data = await res.json();
        out.textContent = data.reply || "Coach K is unavailable. Use the rule-based flags above.";
      } catch { out.textContent = "Can't reach Coach K. The rule-based flags above still work offline."; }
      e.target.disabled = false;
    });
  };
  render();
}
if (typeof module !== "undefined") module.exports = { GMStudio };
