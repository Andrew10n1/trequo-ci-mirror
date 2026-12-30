/* App shell: routing + home page */

/* which bottom-tab hub each page belongs to (old page names stay routable as deep links) */
const HUB_OF = {
  home: "home",
  learn: "learn", tracks: "learn", feed: "learn", decision: "learn",
  analyse: "analyse", match: "analyse", board: "analyse", lab: "analyse", review: "analyse",
  create: "create", session: "create", model: "create", gmlab: "create", drills: "create", design: "create",
  profile: "profile", growth: "profile", players: "profile", tutor: "profile", notebook: "profile",
};

const App = {
  page: "home",
  navigate(page) {
    this.page = page;
    Anim.destroyAll();
    const hub = HUB_OF[page] || page;
    document.querySelectorAll(".tab").forEach(t => t.classList.toggle("active", t.dataset.page === hub));
    const main = document.getElementById("app");
    if (page === "home") this.renderHome(main);
    else if (page === "learn" || page === "tracks") this.renderLearnHub(main, "tracks");
    else if (page === "feed") this.renderLearnHub(main, "feed");
    else if (page === "decision") this.renderLearnHub(main, "decision");
    else if (page === "review") this.renderAnalyseHub(main, "review");
    else if (page === "analyse" || page === "match" || page === "board") this.renderAnalyseHub(main, page);
    else if (page === "create" || page === "session" || page === "model" || page === "gmlab" || page === "drills" || page === "design") this.renderCreateHub(main, page);
    else if (page === "profile" || page === "growth" || page === "players" || page === "tutor" || page === "notebook") this.renderProfileHub(main, page);
    else if (page === "lab") renderLab(main);
    window.scrollTo({ top: 0 });
  },

  /* shared hub chrome: chip sub-tabs + a body container the module renderers fill */
  hub(container, subs, active) {
    container.innerHTML = `
      <div class="page">
        <div class="chip-row" id="hub-chips" style="margin-bottom:4px"></div>
        <div id="hub-body"></div>
      </div>`;
    const chips = container.querySelector("#hub-chips");
    const body = container.querySelector("#hub-body");
    const select = (id) => {
      chips.querySelectorAll(".chip").forEach(c => c.classList.toggle("active", c.dataset.sub === id));
      const on = chips.querySelector(".chip.active");
      if (on) { const cr = chips.getBoundingClientRect(), or = on.getBoundingClientRect(); chips.scrollLeft += (or.left - cr.left) - (cr.width - or.width) / 2; }
      Anim.destroyAll();
      subs.find(s => s.id === id).render(body);
    };
    subs.forEach(s => {
      const b = document.createElement("button");
      b.className = "chip";
      b.dataset.sub = s.id;
      b.textContent = s.label;
      b.addEventListener("click", () => select(s.id));
      chips.appendChild(b);
    });
    select(subs.some(s => s.id === active) ? active : subs[0].id);
  },

  renderLearnHub(container, active = "tracks") {
    this.hub(container, [
      { id: "tracks", label: "My Tracks", render: renderTracks },
      { id: "feed", label: "Coaching Feed", render: renderLearn },
      { id: "decision", label: "Decision Trainer", render: renderDecision },
    ], active);
  },

  renderAnalyseHub(container, active = "match") {
    const sub = ["board", "review"].includes(active) ? active : "match";
    this.hub(container, [
      { id: "match", label: "Match Study", render: renderLab },
      { id: "board", label: "Tactical Board", render: renderBoard },
      { id: "review", label: "Match Review", render: renderMatchReview },
    ], sub);
  },

  renderCreateHub(container, active = "session") {
    const sub = ["session", "model", "gmlab", "drills", "design"].includes(active) ? active : "session";
    this.hub(container, [
      { id: "session", label: "Session Builder", render: renderSession },
      { id: "design", label: "Session Designer", render: renderSessionDesign },
      { id: "model", label: "Game Model", render: renderModel },
      { id: "gmlab", label: "Game Model", render: renderGameLab },
      { id: "drills", label: "Drill Library", render: renderDrills },
    ], sub);
  },

  renderProfileHub(container, active = "growth") {
    const sub = ["tutor", "notebook", "growth", "players"].includes(active) ? active : "growth";
    this.hub(container, [
      { id: "growth", label: "Growth & Log", render: renderGrowth },
      { id: "tutor", label: "Coach K", render: renderTutor },
      { id: "notebook", label: "Notebook", render: renderNotebook },
      { id: "players", label: "Players & Welfare", render: renderPlayerDevelopment },
    ], sub);
  },

  /* print-friendly export: clones a DOM node into #print-root and opens the print dialog */
  exportPDF(title, node) {
    let pr = document.getElementById("print-root");
    if (!pr) {
      pr = document.createElement("div");
      pr.id = "print-root";
      document.body.appendChild(pr);
    }
    pr.innerHTML = `<h1>${title}</h1><p class="sub">Trequo · ${new Date().toLocaleDateString()}</p>`;
    pr.appendChild(node.cloneNode(true));
    window.print();
  },

  /* next lesson to continue: first in-progress lesson, else first not started */
  nextLesson() {
    Curriculum.load();
    for (const t of TRACKS) {
      for (const l of t.lessons) {
        const m = Curriculum.mastery(l.id);
        if (m > 0 && m < 3) return { ...l, track: t.num, due: Curriculum.reviewDue(l.id) };
      }
    }
    for (const t of TRACKS) for (const l of t.lessons) if (Curriculum.mastery(l.id) === 0) return { ...l, track: t.num };
    return null;
  },

  renderHome(container) {
    Workflow.load();
    const activeCycle = Workflow.active();
    const hour = new Date().getHours();
    const greet = hour < 12 ? "Good morning, coach" : hour < 18 ? "Good afternoon, coach" : "Good evening, coach";
    const drill = DRILLS[new Date().getDate() % DRILLS.length];
    let done = 0;
    try { done = JSON.parse(localStorage.getItem("pitchcraft.growth.v1"))?.log?.length || 0; } catch { done = 0; }
    const next = this.nextLesson();
    const lessonsTotal = TRACKS.reduce((n, t) => n + t.lessons.length, 0);
    container.innerHTML = `
      <div class="page">
        <div class="hero">
          ${pitchSVG("home-bg")}
          <div class="hero-inner">
            <h1>${greet}.</h1>
            <p class="sub" style="max-width:340px">Understand the game, then teach it — one animated lesson at a time.</p>
            <div class="pill-row">
              <span class="pill">📚 ${lessonsTotal} lessons across 8 tracks</span>
              <span class="pill">📈 ${done} sessions logged</span>
            </div>
          </div>
        </div>
        <div class="card section" id="continue-card" style="cursor:pointer">
          ${next ? `
            <h2>▸ Continue learning</h2>
            <p class="sub" style="margin:4px 0 8px">Track ${next.track} — <strong style="font-weight:600;color:var(--text)">${next.name}</strong>${next.due ? " · ↻ review due" : ""}</p>
            <span class="badge int">${MASTERY[Curriculum.mastery(next.id)]}</span>
            <button class="tool-btn" style="margin-top:12px" id="continue-open">Open lesson</button>`
          : `
            <h2>▸ All lessons mastered</h2>
            <p class="sub" style="margin:4px 0 0">You've completed every published lesson. Review anything from the Learn tab, or watch today's drill below.</p>`}
        </div>
        ${activeCycle ? `
          <div class="card section" id="home-cycle" style="cursor:pointer;border-color:var(--green)">
            <h2>Continue coaching cycle</h2>
            <p class="sub" style="margin:4px 0 8px">${Workflow.escape(activeCycle.problem)}</p>
            <button class="tool-btn" id="home-cycle-open">Continue →</button>
          </div>` : ""}
        <div class="quick-grid">
          <button class="quick" data-go="match">
            <span class="q-icon b"><svg viewBox="0 0 24 24"><path d="M4 20c2-6 6-6 8-10s1-6 8-8c-2 7-4 7-8 8s-4 4-8 10z"/></svg></span>
            <strong>Match Analysis</strong><p>Log events, build the heatmap</p>
          </button>
          <button class="quick" data-go="tutor">
            <span class="q-icon l"><svg viewBox="0 0 24 24"><path d="M21 12a8 8 0 1 1-4-6.9A8 8 0 0 1 21 12z" fill="none" stroke="currentColor" stroke-width="2"/><path d="M8.5 11h.01M12 11h.01M15.5 11h.01" stroke="currentColor" stroke-width="2.6" stroke-linecap="round"/></svg></span>
            <strong>Tactical Challenge</strong><p>Coach K questions your decisions</p>
          </button>
          <button class="quick" data-go="board">
            <span class="q-icon o"><svg viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="16" rx="2" fill="none" stroke="currentColor" stroke-width="2.4"/><path d="M12 4v16" stroke="currentColor" stroke-width="1.6"/></svg></span>
            <strong>Training Lab</strong><p>Drag players, draw runs and passes</p>
          </button>
          <button class="quick" data-go="model">
            <span class="q-icon g"><svg viewBox="0 0 24 24"><path d="M12 3l8 4.5v9L12 21l-8-4.5v-9z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/><path d="M12 12v9M12 12L4 7.5M12 12l8-4.5" stroke="currentColor" stroke-width="1.4"/></svg></span>
            <strong>My Game Model</strong><p>Your philosophy, phase by phase</p>
          </button>
        </div>
        <div class="card section" id="review-card"></div>
        <div class="card section" id="home-drill" style="cursor:pointer">
          <h2>Drill of the day</h2>
          <p class="sub" style="margin:2px 0 10px">${drill.name} · ${drill.cat}</p>
          <div class="stage-wrap">${Anim.thumb(drill.anim)}</div>
          <button class="tool-btn" style="margin-top:12px" id="home-watch">▶ Watch it</button>
        </div>
        <div class="card section">
          <h2>Coaching principle of the day</h2>
          <p style="margin-top:8px;font-size:15px;line-height:1.5">“The best coaches don't tell players what to do — they design games where the right decision appears, again and again, until it becomes a habit.”</p>
        </div>
      </div>`;
    container.querySelectorAll("[data-go]").forEach(b => b.addEventListener("click", () => this.navigate(b.dataset.go)));
    if (activeCycle) {
      const openCycle = () => this.navigate(Workflow.nextRoute());
      container.querySelector("#home-cycle-open").addEventListener("click", openCycle);
      container.querySelector("#home-cycle").addEventListener("click", (event) => {
        if (!event.target.closest("button")) openCycle();
      });
    }
    if (next) container.querySelector("#continue-card").addEventListener("click", (e) => {
      if (e.target.closest("#continue-open") || !e.target.closest("button")) openLesson(next.id);
    });
    // spaced review card
    try {
      const raw = JSON.parse(localStorage.getItem("pitchcraft.curr.v1"));
      if (raw?.reviews) {
        const due = Object.entries(raw.reviews).filter(([, r]) => r.due && Date.now() >= r.due);
        if (due.length) {
          document.getElementById("review-card").innerHTML = `
            <h2>↻ Review due</h2>
            <p class="sub" style="margin:4px 0 8px">${due.length} lesson${due.length > 1 ? "s" : ""} ready for spaced review — a pass raises your mastery.</p>`;
        }
      }
    } catch {}
    container.querySelector("#home-watch").addEventListener("click", () => openDrill(drill.id));
    container.querySelector("#home-drill").addEventListener("click", (e) => { if (!e.target.closest("#home-watch")) openDrill(drill.id); });
  },
};

document.querySelectorAll(".tab").forEach(t => t.addEventListener("click", () => App.navigate(t.dataset.page)));
App.navigate("home");

/* splash: show the brand moment briefly, then fade into the app */
setTimeout(() => document.getElementById("splash")?.classList.add("gone"), 850);
