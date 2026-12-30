/* Session Builder: chain drills into a timed session plan (spec §9) */

const SESSION_KEY = "pitchcraft.session.v1";
const Session = {
  items: [],
  meta: { title: "Session", date: "" },
  load() {
    try { const d = JSON.parse(localStorage.getItem(SESSION_KEY)); if (d) { this.items = d.items || []; this.meta = d.meta || this.meta; } } catch {}
  },
  save() { localStorage.setItem(SESSION_KEY, JSON.stringify({ items: this.items, meta: this.meta })); },
  total() { return this.items.reduce((s, i) => s + i.mins, 0); },
};

const BLOCK_PRESETS = {
  warmup: { label: "Warm-up", color: "#4aa8ff", mins: 15 },
  main: { label: "Main theme", color: "#2fe37a", mins: 30 },
  game: { label: "Game / scrimmage", color: "#d4f74a", mins: 25 },
  cooldown: { label: "Cool-down", color: "#ff8a3d", mins: 10 },
};

function renderSession(container) {
  Session.load();
  container.innerHTML = `<div class="page" id="session-root"></div>`;
  const root = document.getElementById("session-root");

  const render = () => {
    const blocks = ["warmup", "main", "game", "cooldown"];
    Workflow.load();
    const activeCycle = Workflow.active();
    root.innerHTML = `
      <h1>Session Builder</h1>
      <p class="sub">Chain drills into a timed plan — warm-up to scrimmage.</p>
      ${activeCycle ? `
        <div class="card section" id="s-workflow">
          <h2>Coaching cycle · Session plan</h2>
          <p style="font-size:14px;line-height:1.5;margin-top:6px">${Workflow.escape(activeCycle.problem)}</p>
          <p class="sub" style="margin-top:6px">Add a specific drill, then explain how the plan trains your board response.</p>
          <textarea id="s-cycle-rationale" maxlength="1000" placeholder="How will this session develop the tactical response?" style="width:100%;min-height:64px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5"></textarea>
          <p class="sub" id="s-cycle-status" role="status" style="margin-top:6px"></p>
          <button class="tool-btn" id="s-cycle-save" style="margin-top:6px">Save plan → Game Model</button>
        </div>` : ""}
      <div class="toolbar" style="margin-top:12px">
        <input type="text" id="s-title" value="${Session.meta.title}" style="flex:1;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:10px 14px;font-size:14px;outline:none"/>
        <button class="tool-btn" id="s-copy">📋 Copy plan</button>
        <button class="tool-btn" id="s-pdf">🖨 Export PDF</button>
      </div>
      <div class="card" style="padding:12px">
        ${blocks.map(b => {
          const p = BLOCK_PRESETS[b];
          const inBlock = Session.items.filter(i => i.block === b);
          return `
          <div style="margin:6px 0">
            <div style="display:flex;justify-content:space-between;align-items:centre">
              <strong style="color:${p.color};font-size:13px">${p.label}</strong>
              <button class="tool-btn" data-add="${b}" style="padding:4px 10px;font-size:12px">+ add</button>
            </div>
            ${inBlock.map(i => `
              <div class="log-item" style="gap:8px">
                <span style="flex:1">${i.text}</span>
                <input type="number" data-mins="${i.id}" value="${i.mins}" min="1" max="90" style="width:52px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:8px;color:var(--text);padding:4px 6px;font-family:inherit"/>
                <span style="color:var(--muted);font-size:12px">min</span>
                <button data-del="${i.id}" style="background:none;border:none;color:var(--red);cursor:pointer">✕</button>
              </div>`).join("")}
          </div>`;
        }).join("")}
        <div style="display:flex;justify-content:space-between;margin-top:10px;padding-top:10px;border-top:1px solid var(--card-border)">
          <strong>Total</strong><strong style="color:var(--green)">${Session.total()} min</strong>
        </div>
      </div>
      <div class="card section">
        <h2>From the Drill Library</h2>
        <p class="sub">Tap a drill to add it to a block.</p>
        <div class="chip-row" style="padding-top:6px">
          ${DRILLS.map(d => `<button class="chip" data-drill-add="${d.id}">${d.name}</button>`).join("")}
        </div>
      </div>
      <div class="card section" id="s-coach"></div>`;

    root.querySelector("#s-title").addEventListener("change", (e) => { Session.meta.title = e.target.value.trim() || "Session"; Session.save(); });
    if (activeCycle) root.querySelector("#s-cycle-save").addEventListener("click", () => {
      const status = root.querySelector("#s-cycle-status");
      { const t = root.querySelector("#s-cycle-rationale"); if (t) t.addEventListener("input", () => { status.textContent = ""; }); }
      const current = { items: Session.items, meta: Session.meta };
      const baselineItems = activeCycle.baselines.session?.items || [];
      const changed = JSON.stringify(current.items) !== JSON.stringify(baselineItems);
      const hasSpecificDrill = Session.items.some((item) =>
        item.text && !/new element/i.test(item.text) && item.text.trim().length > 8);
      const rationale = root.querySelector("#s-cycle-rationale").value.trim();
      if (!changed || !hasSpecificDrill) {
        status.textContent = "Add or revise a specific drill in the session plan before saving.";
        return;
      }
      if (rationale.length < 20) {
        status.textContent = "Explain the link to your board response in at least 20 characters.";
        return;
      }
      try {
        Workflow.recordStage("session", {
          title: Session.meta.title,
          items: Session.items,
          totalMinutes: Session.total(),
          rationale,
        });
        App.navigate("model");
      } catch (error) {
        status.textContent = error.message;
      }
    });
    // add buttons
    root.querySelectorAll("[data-add]").forEach(btn => btn.addEventListener("click", () => {
      const block = btn.dataset.add;
      Session.items.push({ id: "i" + Date.now(), block, text: BLOCK_PRESETS[block].label + " — new element", mins: BLOCK_PRESETS[block].mins });
      Session.save(); render();
    }));
    // add drill
    root.querySelectorAll("[data-drill-add]").forEach(btn => btn.addEventListener("click", () => {
      const d = DRILLS.find(x => x.id === btn.dataset.drillAdd);
      const block = d.cat === "Finishing" ? "main" : d.cat === "Defending" ? "main" : "main";
      Session.items.push({ id: "i" + Date.now(), block, text: d.name + " (" + d.cat + ")", mins: d.dur });
      Session.save(); render();
    }));
    root.querySelectorAll("[data-mins]").forEach(inp => inp.addEventListener("change", () => {
      const it = Session.items.find(i => i.id === inp.dataset.mins);
      if (it) { it.mins = Math.max(1, Math.min(90, +inp.value || 1)); Session.save(); render(); }
    }));
    root.querySelectorAll("[data-del]").forEach(btn => btn.addEventListener("click", () => {
      Session.items = Session.items.filter(i => i.id !== btn.dataset.del); Session.save(); render();
    }));
    root.querySelector("#s-copy").addEventListener("click", () => {
      const lines = [Session.meta.title.toUpperCase() + " — " + Session.total() + " min", ""];
      for (const b of blocks) {
        const inBlock = Session.items.filter(i => i.block === b);
        if (!inBlock.length) continue;
        lines.push(BLOCK_PRESETS[b].label + " (" + inBlock.reduce((s, i) => s + i.mins, 0) + " min)");
        inBlock.forEach(i => lines.push("  " + i.mins + "′  " + i.text));
        lines.push("");
      }
      navigator.clipboard && navigator.clipboard.writeText(lines.join("\n"));
      btnFeedback(root.querySelector("#s-copy"));
    });
    root.querySelector("#s-pdf").addEventListener("click", () => {
      App.exportPDF(Session.meta.title || "Session plan", root.querySelector("#session-root"));
    });

    // coaching nudge: total + balance
    const warn = [];
    if (Session.total() > 105) warn.push("Over 105 minutes — consider trimming the main block.");
    const hasWarmup = Session.items.some(i => i.block === "warmup");
    const hasGame = Session.items.some(i => i.block === "game");
    if (Session.items.length && !hasWarmup) warn.push("No warm-up — add one to prevent injuries (Seeger: load variation protects).");
    if (Session.items.length && !hasGame) warn.push("No game form — end with a scrimmage so the theme transfers (spielnah).");
    document.getElementById("s-coach").innerHTML = warn.length
      ? `<h2>Coach's check</h2>${warn.map(w => `<p style="font-size:13.5px;margin-top:6px;color:var(--orange)">⚠ ${w}</p>`).join("")}`
      : `<h2>Coach's check</h2><p style="font-size:13.5px;margin-top:6px;color:var(--green)">✓ Warm-up, theme and game present — good structure.</p>`;
    practiceSubmissionPanel(root, "session", () => ({ title: Session.meta.title, items: Session.items }));
  };

  const btnFeedback = (btn) => { const t = btn.textContent; btn.textContent = "✓ Copied"; setTimeout(() => btn.textContent = t, 1200); };
  render();
}
