/* Game Model Builder: philosophy → principles per phase → exportable document (spec §14) */

const MODEL_KEY = "pitchcraft.model.v1";
const GM_PHASES = [
  { id: "build", name: "Build-up", q: "How do we play out from the back and beat the first line?" },
  { id: "attack", name: "Attacking play", q: "How do we create and convert chances in the final third?" },
  { id: "defence", name: "Defending", q: "How do we defend — block height, pressing, compactness?" },
  { id: "transitions", name: "Transitions", q: "What happens in the first 5 seconds after winning or losing the ball?" },
  { id: "identity", name: "Identity & values", q: "Who are we? What does our football stand for?" },
];
const GM_SUGGEST = {
  build: ["Short build-up with a 3-2 structure", "Third-player escapes over duels", "Keeper as an extra outfielder", "Switch after side overload"],
  attack: ["Overload the ball side, break the weak side", "Runs in behind from the 10", "Early crosses only with runners", "Second-ball structure on long balls"],
  defence: ["Mid-block, compact 4-4-2", "Press on the full-back's bad touch", "Cover shadows over man-following", "Back line steps on the trigger pass"],
  transitions: ["Win → forward within 5 seconds or recycle", "Loss → nearest 2 swarm, rest behind the ball", "Rest defence 3+1 at all times"],
  identity: ["Brave on the ball under pressure", "Youth gets minutes when they train well", "The team's game is bigger than any player"],
};

const GameModel = {
  text: {},
  diagrams: {}, // gm phase id -> [{ date, board }] tactical-board snapshots (board.js "Save to Game Model")
  load() {
    try {
      const d = JSON.parse(localStorage.getItem(MODEL_KEY)) || {};
      this.text = d.text || d;
      this.diagrams = d.diagrams || {};
    } catch { this.text = {}; this.diagrams = {}; }
  },
  save() { localStorage.setItem(MODEL_KEY, JSON.stringify({ text: this.text, diagrams: this.diagrams })); },
  consistencyIssues() {
    const text = Object.fromEntries(GM_PHASES.map(p => [p.id, (this.text[p.id] || "").toLowerCase()]));
    const issues = [];
    if (!text.build && !text.attack && !text.defence && !text.transitions) return ["Complete at least one principle per game phase before checking consistency."];
    if (text.defence && text.transitions && /everyone/.test(text.defence) && !/rest defence|cover|3|holding/.test(text.transitions)) issues.push("Defensive intent exists, but transition rest defence is not explicit.");
    if (text.attack && text.build && /direct|long/.test(text.attack) && /keeper/.test(text.build) && !/second|long/.test(text.attack)) issues.push("Build-up and attacking language may conflict: clarify when the team intentionally abandons short build-up.");
    if (text.build && text.defence && /high press|press/.test(text.defence) && !/bypass|rest defence|cover/.test(text.build)) issues.push("A high press also needs a prepared response to the opponent's bypass.");
    if (text.identity && text.transitions && !/principle/.test(text.transitions)) issues.push("Make each transition behaviour a concrete rule rather than a value statement.");
    if (!issues.length) issues.push("No obvious contradiction detected. Test the model against a representative match scenario.");
    return issues;
  },
};

function renderModel(container) {
  GameModel.load();
  container.innerHTML = `<div class="page" id="gm-root"></div>`;
  const root = document.getElementById("gm-root");

  const render = () => {
    Workflow.load();
    const activeCycle = Workflow.active();
    root.innerHTML = `
      <h1>Game Model</h1>
      <p class="sub">Your philosophy, made concrete: principles per phase. Suggestion chips are one tap away.</p>
      ${activeCycle ? `
        <div class="card section" id="gm-workflow">
          <h2>Coaching cycle · Game Model link</h2>
          <p style="font-size:14px;line-height:1.5;margin-top:6px">${Workflow.escape(activeCycle.problem)}</p>
          <p class="sub" style="margin-top:6px">Connect the session to a durable team principle. Saving adds this principle to the selected phase.</p>
          <select id="gm-cycle-phase" class="tool-btn" style="margin-top:8px">${GM_PHASES.map((phase) => `<option value="${phase.id}">${phase.name}</option>`).join("")}</select>
          <textarea id="gm-cycle-principle" maxlength="500" placeholder="What repeatable team principle should guide this response?" style="width:100%;min-height:64px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5;margin-top:8px"></textarea>
          <p class="sub" id="gm-cycle-status" role="status" style="margin-top:6px"></p>
          <button class="tool-btn" id="gm-cycle-save" style="margin-top:6px">Save principle → Growth</button>
        </div>` : ""}
      ${GM_PHASES.map(p => `
        <div class="card section">
          <h2>${p.name}</h2>
          <p class="sub">${p.q}</p>
          <div class="chip-row" style="margin-top:8px;padding:0">
            ${GM_SUGGEST[p.id].map(s => `<button class="chip" data-suggest="${p.id}">+ ${s}</button>`).join("")}
          </div>
          <textarea data-gm="${p.id}" style="width:100%;min-height:76px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.6;margin-top:8px" placeholder="One principle per line">${GameModel.text[p.id] || ""}</textarea>
        </div>`).join("")}
      <div class="card section" style="border-color:var(--green)">
        <h2>Your model so far</h2>
        <div id="gm-doc" style="font-size:14px;line-height:1.7;margin-top:6px"></div>
        <button class="tool-btn" id="gm-copy" style="margin-top:10px">📋 Copy game model</button>
        <button class="tool-btn" id="gm-pdf" style="margin-top:10px">🖨 Export PDF</button>
      </div>
      <div class="card section" id="gm-consistency"></div>
      <div class="card section" id="gm-diagrams">
        <h2>Board diagrams</h2>
        <p class="sub">Snapshots saved from the Tactical Board (Analyse › Tactical Board › ★ Save to Game Model).</p>
        <div id="gm-diagram-list"></div>
      </div>`;

    root.querySelectorAll("textarea[data-gm]").forEach(t => t.addEventListener("input", () => {
      GameModel.text[t.dataset.gm] = t.value; GameModel.save(); paintDoc();
    }));
    if (activeCycle) root.querySelector("#gm-cycle-save").addEventListener("click", () => {
      const status = root.querySelector("#gm-cycle-status");
      { const t = root.querySelector("#gm-cycle-principle"); if (t) t.addEventListener("input", () => { status.textContent = ""; }); }
      const phase = root.querySelector("#gm-cycle-phase").value;
      const principle = root.querySelector("#gm-cycle-principle").value.trim();
      if (principle.length < 20) {
        status.textContent = "Write a concrete principle in at least 20 characters.";
        return;
      }
      if (!activeCycle.stages.session) {
        status.textContent = "Complete the Session Builder step first.";
        return;
      }
      const existing = (GameModel.text[phase] || "").trim();
      GameModel.text[phase] = existing ? `${existing}\n${principle}` : principle;
      GameModel.save();
      try {
        Workflow.recordStage("gameModel", { phase, principle });
        App.navigate("growth");
      } catch (error) {
        status.textContent = error.message;
      }
    });
    root.querySelectorAll("[data-suggest]").forEach(c => c.addEventListener("click", () => {
      const phase = c.dataset.suggest;
      const ta = root.querySelector(`textarea[data-gm="${phase}"]`);
      const line = c.textContent.replace("+ ", "");
      ta.value = ta.value ? ta.value.replace(/\s*$/, "") + "\n" + line : line;
      GameModel.text[phase] = ta.value; GameModel.save(); paintDoc();
    }));
    root.querySelector("#gm-copy").addEventListener("click", (e) => {
      navigator.clipboard && navigator.clipboard.writeText(docText());
      e.target.textContent = "✓ Copied"; setTimeout(() => e.target.textContent = "📋 Copy game model", 1200);
    });
    root.querySelector("#gm-pdf").addEventListener("click", () => {
      App.exportPDF("My Game Model", root.querySelector("#gm-doc"));
    });

    function docText() {
      let out = "MY GAME MODEL\n";
      for (const p of GM_PHASES) {
        const v = (GameModel.text[p.id] || "").trim();
        if (!v) continue;
        out += `\n${p.name.toUpperCase()}\n` + v.split("\n").filter(Boolean).map(l => "• " + l).join("\n") + "\n";
      }
      return out;
    }
    function paintDoc() {
      const el = document.getElementById("gm-doc");
      const t = docText();
      el.innerHTML = t.split("\n").map(l =>
        l.startsWith("•") ? `<div style="color:var(--text)">· ${l.slice(1).trim()}</div>` :
        l ? `<strong style="color:var(--green);display:block;margin-top:8px">${l}</strong>` : "").join("");
      if (t === "MY GAME MODEL") el.innerHTML = `<p class="sub">Fill in the phases above — your model assembles here.</p>`;
      const consistency = document.getElementById("gm-consistency");
      if (consistency) consistency.innerHTML = `<h2>Consistency check</h2>${GameModel.consistencyIssues().map(v => `<p style="font-size:13.5px;line-height:1.5;margin-top:6px;color:var(--muted)">• ${v}</p>`).join("")}`;
    }

    function paintDiagrams() {
      const list = document.getElementById("gm-diagram-list");
      const any = Object.values(GameModel.diagrams).some(arr => arr && arr.length);
      if (!any) {
        list.innerHTML = `<p class="sub">No diagrams yet — build a scenario on the Tactical Board and save it here.</p>`;
        return;
      }
      list.innerHTML = GM_BOARD_PHASES.filter(p => (GameModel.diagrams[p.id] || []).length).map(p => `
        <h3 style="color:var(--green);margin:10px 0 4px;font-size:14px">${p.name}</h3>
        <div class="quick-grid" style="grid-template-columns:repeat(auto-fill,minmax(150px,1fr))">
          ${GameModel.diagrams[p.id].map((d, i) => `
            <div class="card" data-diagram-del="${p.id}:${i}" title="Tap to remove" style="cursor:pointer;padding:8px">
              <div class="stage-wrap">${boardThumb(d.board)}</div>
              <p class="sub" style="margin:4px 0 0;font-size:12px">${d.board.phases.length} phase${d.board.phases.length > 1 ? "s" : ""} · ${new Date(d.date).toLocaleDateString()}</p>
            </div>`).join("")}
        </div>`).join("");
      list.querySelectorAll("[data-diagram-del]").forEach(el => el.addEventListener("click", () => {
        const [id, idx] = el.dataset.diagramDel.split(":");
        GameModel.diagrams[id].splice(+idx, 1);
        GameModel.save(); paintDiagrams();
      }));
    }
    paintDoc();
    paintDiagrams();
  };
  render();
}
