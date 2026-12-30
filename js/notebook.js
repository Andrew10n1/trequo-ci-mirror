/* Football Notebook: every written thought in one place — lesson solutions,
   match-lab notes, and free-form entries. Local only. */

const NOTEBOOK_KEY = "pitchcraft.notebook.v1";
const Notebook = {
  free: [],
  load() { try { this.free = JSON.parse(localStorage.getItem(NOTEBOOK_KEY)) || []; } catch { this.free = []; } },
  save() { localStorage.setItem(NOTEBOOK_KEY, JSON.stringify(this.free.slice(-100))); },
};

function renderNotebook(container) {
  Curriculum.load(); Lab.load(); Notebook.load();
  container.innerHTML = `<div class="page" id="nb-root"></div>`;
  const root = document.getElementById("nb-root");

  const esc = (s) => (s || "").replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/\n/g, "<br/>");
  const lessonTitle = (id) => (LESSONS[id] && LESSONS[id].title) || id;

  const render = () => {
    const lessonNotes = Object.entries(Curriculum.state.notes || {}).filter(([, v]) => v && v.trim());
    const labNotes = Object.entries(Lab.notes).filter(([, v]) => v && v.trim());
    const LAB_LABELS = {
      "watch-q": "Watch focus", "watch-facts": "Watch facts",
      "guided-0": "Guided: Structures", "guided-1": "Guided: Objectives", "guided-2": "Guided: Space & time",
      "guided-3": "Guided: Key moments", "guided-4": "Guided: Opponent intention", "guided-5": "Guided: Solutions",
      "bd-match": "Breakdown: match", "bd-shapes": "Breakdown: shapes", "bd-goals": "Breakdown: goals",
      "bd-moments": "Breakdown: moments", "bd-verdict": "Breakdown: verdict",
      "sc-shape": "Scouting: shape", "sc-build": "Scouting: build-up", "sc-weak": "Scouting: weaknesses",
      "self-goal": "Self: goal", "self-worked": "Self: worked", "self-flopped": "Self: flopped", "self-next": "Self: next",
    };
    root.innerHTML = `
      <h1>Football Notebook</h1>
      <p class="sub">Every written thought in one place — lesson solutions, match notes, your own entries.</p>
      <div class="card section">
        <h2>Search and knowledge links</h2>
        <input id="nb-search" type="search" placeholder="Search every Notebook entry…"
          style="width:100%;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:10px 12px"/>
        <div id="nb-results" style="margin-top:8px"></div>
      </div>

      <div class="card section">
        <h2>New entry</h2>
        <textarea id="nb-new" style="width:100%;min-height:80px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5;margin-top:8px" placeholder="Session idea, match observation, question to bring to Coach K…"></textarea>
        <input id="nb-tags" placeholder="Tags: pressing, U15, counterpress"
          style="width:100%;margin-top:8px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:9px 12px"/>
        <button class="tool-btn" id="nb-add" style="margin-top:8px;background:var(--green);color:#06130a;border-color:var(--green);font-weight:600">Save entry</button>
      </div>

      <div class="card section">
        <h2>My entries (${Notebook.free.length})</h2>
        ${Notebook.free.length ? [...Notebook.free].reverse().map((e, i) => `
          <div class="card" style="margin-top:8px">
            <p style="font-size:13.5px;line-height:1.6">${esc(e.text)}</p>
            <p class="sub" style="margin:6px 0 0;font-size:12px">${new Date(e.date).toLocaleString()}</p>
          </div>`).join("") : `<p class="sub" style="margin-top:6px">Nothing yet — write your first entry above.</p>`}
      </div>

      <div class="card section">
        <h2>Lesson solutions (${lessonNotes.length})</h2>
        ${lessonNotes.length ? lessonNotes.map(([id, v]) => `
          <details class="crit" style="margin-top:8px"><summary>${lessonTitle(id)}</summary><p style="font-size:13.5px;line-height:1.6">${esc(v)}</p></details>`).join("")
          : `<p class="sub" style="margin-top:6px">Finish a lesson's "Your move" step and it appears here.</p>`}
      </div>

      <div class="card section">
        <h2>Match Study notes (${labNotes.length})</h2>
        ${labNotes.length ? labNotes.map(([id, v]) => `
          <details class="crit" style="margin-top:8px"><summary>${LAB_LABELS[id] || id}</summary><p style="font-size:13.5px;line-height:1.6">${esc(v)}</p></details>`).join("")
          : `<p class="sub" style="margin-top:6px">Notes from Guided Analysis, Breakdown, Scouting and Self-Analysis appear here.</p>`}
      </div>`;

    root.querySelector("#nb-add").addEventListener("click", () => {
      const ta = root.querySelector("#nb-new");
      const text = ta.value.trim();
      if (!text) return;
      const tags = (root.querySelector("#nb-tags").value || "").split(",").map(v => v.trim()).filter(Boolean);
      Notebook.free.push({ text, tags, date: Date.now() });
      Notebook.save(); render();
    });
    const paintSearch = () => {
      const query = (root.querySelector("#nb-search").value || "").trim().toLowerCase();
      const all = [];
      for (const [id, text] of lessonNotes) all.push({ kind: "Lesson", title: lessonTitle(id), text, go: "learn" });
      for (const [id, text] of labNotes) all.push({ kind: "Match Study", title: LAB_LABELS[id] || id, text, go: "match" });
      for (const entry of Notebook.free) all.push({ kind: "My entry", title: (entry.tags || []).join(", ") || "Personal note", text: entry.text, go: "notebook" });
      const matches = query ? all.filter(v => `${v.kind} ${v.title} ${v.text}`.toLowerCase().includes(query)) : all.slice(-8).reverse();
      root.querySelector("#nb-results").innerHTML = matches.length ? matches.map(v =>
        `<div class="log-item" style="align-items:flex-start"><span><strong style="color:var(--green)">${v.kind}: ${esc(v.title)}</strong><br/>${esc(String(v.text).slice(0, 220))}</span><button class="chip" data-nb-go="${v.go}">Open</button></div>`
      ).join("") : `<p class="sub">No matching knowledge.</p>`;
      root.querySelectorAll("[data-nb-go]").forEach(b => b.addEventListener("click", () => App.navigate(b.dataset.nbGo)));
    };
    root.querySelector("#nb-search").addEventListener("input", paintSearch);
    paintSearch();
  };
  render();
}
