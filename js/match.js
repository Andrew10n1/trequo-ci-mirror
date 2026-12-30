/* Match analysis: tap the pitch to log events, heatmap + stats */
/* (Phase 3): every event is attributed — { type, x, y, t, team, period, minute, player } —
   so the Match Study report can break performance down by team, period and player. */
/* (Audit-fixes-data, 4 Dec 2026): pass/linebreak events also carry a receiver — the
   #receiver input next to #player. The player is the passer; the receiver is the player
   the pass was played to. Only an explicitly logged passer → receiver pair makes a
   pass-network edge (see passNetwork): a pair is never inferred from sequence, and an
   old event without a receiver renders as a node without edges. */

const MATCH_KEY = "pitchcraft.match.v1";
const EVENT_TYPES = [
  { id: "shot", label: "Shot", color: "#d4f74a" },
  { id: "goal", label: "Goal", color: "#2fe37a" },
  { id: "chance", label: "Chance", color: "#4aa8ff" },
  { id: "pass", label: "Key pass", color: "#63d6ff" },
  { id: "linebreak", label: "Line break", color: "#7f8cff" },
  { id: "cross", label: "Cross", color: "#ffb84a" },
  { id: "turnover", label: "Turnover", color: "#ff8a3d" },
  { id: "tackle", label: "Tackle", color: "#ff5470" },
  { id: "recovery", label: "Ball recovery", color: "#b06bff" },
  { id: "press", label: "Press won", color: "#ff5cbf" },
];
const TEAMS = [
  { id: "us", label: "Us" },
  { id: "them", label: "Opponent" },
];
const PERIODS = [
  { id: 1, label: "1st half" },
  { id: 2, label: "2nd half" },
];

const Match = {
  events: [],
  load() {
    try {
      const raw = JSON.parse(localStorage.getItem(MATCH_KEY)) || [];
      /* migrate pre-attribution events (only { type, x, y, t }) */
      this.events = (Array.isArray(raw) ? raw : []).map(e => ({
        team: "us", period: 1, player: null, receiver: null,
        ...e,
      }));
    } catch { this.events = []; }
  },
  save() { localStorage.setItem(MATCH_KEY, JSON.stringify(this.events)); },
  counts(filter) {
    const evs = filter ? this.events.filter(filter) : this.events;
    const c = {};
    for (const e of evs) c[e.type] = (c[e.type] || 0) + 1;
    return c;
  },
  byTeam() {
    return {
      us: this.counts(e => e.team === "us"),
      them: this.counts(e => e.team === "them"),
    };
  },
  byPeriod() {
    return {
      1: this.counts(e => (e.period || 1) === 1),
      2: this.counts(e => e.period === 2),
    };
  },
  players() {
    const p = {};
    for (const e of this.events) if (e.team === "us" && e.player) p[e.player] = (p[e.player] || 0) + 1;
    return p;
  },
  sequences(maxGap = 3) {
    const sorted = [...this.events].sort((a, b) => (a.minute || 0) - (b.minute || 0) || (a.t || 0) - (b.t || 0));
    const sequences = [];
    let current = null;
    for (const event of sorted) {
      const minute = event.minute || 0;
      if (!current || current.team !== event.team || minute - current.lastMinute > maxGap) {
        current = { team: event.team, period: event.period || 1, start: minute, lastMinute: minute, events: [] };
        sequences.push(current);
      }
      current.events.push(event);
      current.lastMinute = minute;
      current.end = minute;
    }
    return sequences;
  },
  zones(team = "us") {
    const zones = { defensive: 0, middle: 0, attacking: 0 };
    for (const event of this.events) {
      if (team && event.team !== team) continue;
      if (event.x < 100 / 3) zones.defensive++;
      else if (event.x < 100 * 2 / 3) zones.middle++;
      else zones.attacking++;
    }
    return zones;
  },
  /* Pass network for one team, from explicitly logged passer → receiver pairs only.
     The passer is the event's player (or an explicit passer field when present, e.g. an
     imported event); the receiver is the event's receiver. A pass/linebreak event with no
     receiver contributes its passer as a node with no edge — never an invented edge, and
     never an edge inferred from which event came next. Nodes are the players who pass or
     receive in this team's pass/linebreak events; a node's x/y is the average location of
     that player's own pass/linebreak events, or of the passes they received when they never
     passed (the pass origin, not the receipt point — the log records no receipt location).
     Returns { nodes: [{ player, x, y, count }], edges: [{ from, to, count }],
     top: { player: [{ to, count }] } } with top-3 outgoing connections per player. */
  passNetwork(team = "us") {
    const isLink = (e) => (e.type === "pass" || e.type === "linebreak")
      && e.team === team
      && (e.passer || e.player) != null && String(e.passer || e.player).trim() !== ""
      && e.receiver != null && String(e.receiver).trim() !== "";
    const nodes = {};
    const node = (name) => (nodes[name] = nodes[name] || { player: name, ownX: [], ownY: [], recvX: [], recvY: [], count: 0 });
    const edgeCounts = {};
    for (const e of (this.events || [])) {
      if (!e || typeof e !== "object" || e.team !== team || (e.type !== "pass" && e.type !== "linebreak")) continue;
      const passer = (e.passer || e.player) != null ? String(e.passer || e.player).trim() : "";
      const receiver = e.receiver != null ? String(e.receiver).trim() : "";
      const hasXY = Number.isFinite(e.x) && Number.isFinite(e.y);
      if (passer) {
        const n = node(passer);
        n.count++;
        if (hasXY) { n.ownX.push(e.x); n.ownY.push(e.y); }
      }
      if (receiver) {
        const n = node(receiver);
        n.count++;
        /* Receipt location is not logged: a receiver-only node is placed at the pass origin. */
        if (hasXY) { n.recvX.push(e.x); n.recvY.push(e.y); }
      }
      if (!isLink(e) || passer === receiver) continue;
      const key = passer + "→" + receiver;
      edgeCounts[key] = (edgeCounts[key] || 0) + 1;
    }
    const avg = (a) => (a.length ? a.reduce((s, v) => s + v, 0) / a.length : 50);
    const nodeList = Object.values(nodes).map(n => ({
      player: n.player,
      x: n.ownX.length ? avg(n.ownX) : avg(n.recvX),
      y: n.ownY.length ? avg(n.ownY) : avg(n.recvY),
      count: n.count,
    })).sort((a, b) => b.count - a.count || String(a.player).localeCompare(String(b.player)));
    const edges = Object.entries(edgeCounts).map(([key, count]) => {
      const [from, to] = key.split("→");
      return { from, to, count };
    }).sort((a, b) => b.count - a.count || a.from.localeCompare(b.from) || a.to.localeCompare(b.to));
    const top = {};
    for (const e of edges) {
      (top[e.from] = top[e.from] || []).push({ to: e.to, count: e.count });
      if (top[e.from].length > 3) top[e.from].length = 3;
    }
    return { nodes: nodeList, edges, top };
  },
  patterns() {
    const patterns = [];
    const groups = this.byTeam();
    const usZones = this.zones("us");
    if ((groups.us.linebreak || 0) + (groups.us.pass || 0) >= 3) patterns.push("Our line-breaking actions cluster around " + (usZones.attacking >= usZones.middle ? "attacking zones" : "middle zones") + ".");
    if ((groups.us.turnover || 0) >= 3) patterns.push("Turnovers are frequent enough to review the rest-defence and first-ball counterpress.");
    if ((groups.them.linebreak || 0) >= 3) patterns.push("The opponent has repeated line-breaking actions; inspect the screen and second-line access.");
    if ((groups.us.press || 0) >= 3 && (groups.us.recovery || 0) >= 2) patterns.push("Press and recovery evidence overlap; check whether the trigger and compactness support each other.");
    if (!patterns.length) patterns.push("No pattern is established yet. More attributable events are required before making tactical conclusions.");
    return patterns;
  },
  summary() {
    const n = this.events.length;
    if (!n) return "no events logged yet";
    const t = this.byTeam(), p = this.byPeriod();
    const line = (c) => ["goal", "shot", "chance", "press", "recovery", "turnover", "tackle"]
      .filter(k => c[k]).map(k => `${c[k]}× ${k}`).join(", ") || "nothing";
    return `${n} events — Us: ${line(t.us)} · Opponent: ${line(t.them)} · 1st half ${p[1].goal ? p[1].goal + " goals, " : ""}${p[1].shot || 0} shots, 2nd half ${p[2].goal ? p[2].goal + " goals, " : ""}${p[2].shot || 0} shots`;
  },
};

function renderMatch(container) {
  Match.load();
  let active = "shot", activeTeam = "us", activePeriod = 1;
  container.innerHTML = `
    <div class="page">
      <h1>Match Analysis</h1>
      <p class="sub">Attribute every event — who, which half, which player — then tap where it happened.</p>
      <div class="event-chips" style="margin-top:12px">
        ${EVENT_TYPES.map(t => `
          <button class="ev-chip ${t.id === active ? "active" : ""}" data-ev="${t.id}">
            <span class="dot" style="background:${t.color}"></span>${t.label}
          </button>`).join("")}
      </div>
      <div class="event-chips" style="margin-top:8px">
        ${TEAMS.map(t => `<button class="ev-chip ${t.id === activeTeam ? "active" : ""}" data-team="${t.id}">${t.label}</button>`).join("")}
        ${PERIODS.map(p => `<button class="ev-chip ${p.id === activePeriod ? "active" : ""}" data-period="${p.id}">${p.label}</button>`).join("")}
        <input id="m-player" inputmode="numeric" placeholder="#player (opt.)"
          style="width:110px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:999px;color:var(--text);font-family:inherit;padding:7px 12px;font-size:13px"/>
        <input id="m-receiver" inputmode="numeric" placeholder="#receiver (pass only)"
          style="display:none;width:130px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:999px;color:var(--text);font-family:inherit;padding:7px 12px;font-size:13px"/>
        <input id="m-minute" inputmode="numeric" type="number" min="1" max="120" value="1" placeholder="Minute"
          style="width:82px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:999px;color:var(--text);font-family:inherit;padding:7px 10px;font-size:13px"/>
      </div>
      <div class="match-stage" id="m-stage"></div>
      <div class="stat-row" id="m-stats"></div>
      <div class="card section" id="m-insights"></div>
      <div class="card section" id="m-workflow"></div>
      <div class="toolbar" style="margin-top:12px">
        <button class="tool-btn" id="m-undo">↶ Undo last</button>
        <button class="tool-btn danger" id="m-clear">Clear all</button>
      </div>
      <div class="toolbar" id="m-archive-row" style="margin-top:8px;display:none">
        <input id="m-opponent" placeholder="Opponent (for the archive)"
          style="width:130px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:999px;color:var(--text);font-family:inherit;padding:7px 12px;font-size:13px"/>
        <input id="m-note" placeholder="Scout note — one line, reused next time you play them"
          style="flex:1;min-width:180px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:999px;color:var(--text);font-family:inherit;padding:7px 12px;font-size:13px"/>
        <button class="tool-btn" id="m-archive">Archive match</button>
      </div>
      <div class="card" id="m-feed"></div>
    </div>`;

  const stage = document.getElementById("m-stage");
  stage.innerHTML = pitchSVG("match");
  const svg = stage.querySelector("svg");
  const g = document.createElementNS("http://www.w3.org/2000/svg", "g");
  svg.appendChild(g);

  const color = (id) => (EVENT_TYPES.find(t => t.id === id) || {}).color || "#888";
  const label = (id) => (EVENT_TYPES.find(t => t.id === id) || {}).label || id;

  function paint() {
    // heat zones 6x4
    const cols = 6, rows = 4, cw = PITCH.w / cols, ch = PITCH.h / rows;
    const counts = Array.from({ length: rows }, () => Array(cols).fill(0));
    for (const e of Match.events) {
      const c = Math.min(cols - 1, Math.max(0, Math.floor(e.x / cw)));
      const r = Math.min(rows - 1, Math.max(0, Math.floor(e.y / ch)));
      counts[r][c]++;
    }
    const max = Math.max(1, ...counts.flat());
    let heat = "";
    for (let r = 0; r < rows; r++) for (let c = 0; c < cols; c++) {
      if (!counts[r][c]) continue;
      const a = counts[r][c] / max;
      heat += `<rect x="${c * cw}" y="${r * ch}" width="${cw}" height="${ch}" fill="rgba(47,227,122,${(a * 0.3).toFixed(2)})"/>`;
    }
    const markers = Match.events.map(e => `
      <circle cx="${e.x}" cy="${e.y}" r="1.8" fill="${color(e.type)}" opacity="0.9" stroke="rgba(0,0,0,0.5)" stroke-width="0.25">
        <animate attributeName="r" values="1.4;2.2;1.4" dur="1.6s" repeatCount="indefinite"/>
      </circle>`).join("");
    /* Pass network for the selected team: edges only between explicitly logged
       passer → receiver pairs, line width grows with the pair's count. */
    const net = Match.passNetwork(activeTeam);
    const byPlayer = Object.fromEntries(net.nodes.map(n => [n.player, n]));
    const netLines = net.edges.map(e => {
      const a = byPlayer[e.from], b = byPlayer[e.to];
      if (!a || !b) return "";
      const w = Math.min(0.6 + e.count * 0.7, 3.2).toFixed(2);
      return `<line x1="${a.x.toFixed(1)}" y1="${a.y.toFixed(1)}" x2="${b.x.toFixed(1)}" y2="${b.y.toFixed(1)}" stroke="#d4a452" stroke-width="${w}" opacity="0.65" stroke-linecap="round"/>`;
    }).join("");
    const netLabels = net.nodes.map(n => `
      <text x="${n.x.toFixed(1)}" y="${(n.y - 3).toFixed(1)}" fill="#e8e4d8" font-size="3.2" text-anchor="middle" font-family="inherit">#${n.player}</text>`).join("");
    g.innerHTML = heat + netLines + markers + netLabels;

    /* stats split by team */
    const bt = Match.byTeam();
    const statCells = ["goal", "shot", "chance", "press", "recovery"].map(t => `
      <div class="stat"><b style="color:${color(t)}">${(bt.us[t] || 0)}/${(bt.them[t] || 0)}</b><span>${label(t)}s (us/them)</span></div>`).join("");
    document.getElementById("m-stats").innerHTML = statCells;
    const sequences = Match.sequences();
    const usZones = Match.zones("us");
    const topLines = Object.entries(net.top).map(([from, links]) =>
      `#${from} → ${links.map(l => `#${l.to} ×${l.count}`).join(", ")}`).join(" · ");
    document.getElementById("m-insights").innerHTML = `
      <h2>Observed patterns</h2>
      ${Match.patterns().map(p => `<p style="font-size:13.5px;line-height:1.5;margin-top:6px">${p}</p>`).join("")}
      <p class="sub" style="margin-top:8px">${sequences.length} short sequences · Us zones: ${usZones.defensive} defensive / ${usZones.middle} middle / ${usZones.attacking} attacking</p>
      ${net.edges.length
        ? `<p style="font-size:13.5px;line-height:1.5;margin-top:6px"><b>Top connections (${activeTeam === "us" ? "us" : "opponent"}, top 3 per player):</b> ${topLines}</p>
           <p class="sub" style="margin-top:4px">Pass network from logged passer → receiver pairs only. A player with no receiver logged shows as a node without links — pairs are never inferred.</p>`
        : `<p class="sub" style="margin-top:6px">No pass network yet — log a Key pass or Line break with a #receiver to draw the first link.</p>`}
      <p class="sub" style="margin-top:6px">Facts come from logged events; no possession or tactical outcome is inferred until the data supports it.</p>`;
    paintWorkflow();

    const feed = Match.events.slice(-8).reverse();
    document.getElementById("m-feed").innerHTML = `
      <h2 style="margin-bottom:6px">Event log</h2>
      ${feed.length ? feed.map(e => {
        const t = new Date(e.t);
        const who = e.player ? ` · #${e.player}` : "";
        const link = (e.type === "pass" || e.type === "linebreak") && e.receiver ? ` → #${e.receiver}` : "";
        const side = e.team === "them" ? ' · <span style="color:var(--muted)">them</span>' : "";
        return `<div class="log-item"><span><span class="dot" style="display:inline-block;width:9px;height:9px;border-radius:50%;background:${color(e.type)};margin-right:8px"></span>${label(e.type)}${side}${who}${link} · ${e.period === 2 ? "2nd" : "1st"} half ${e.minute}'</span>
          <span class="when">${t.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}</span></div>`;
      }).join("") : `<p class="empty">No events yet — pick team, half and player, then tap the pitch.</p>`}`;
  }

  function paintWorkflow() {
    Workflow.load();
    const card = document.getElementById("m-workflow");
    const activeCycle = Workflow.active();
    if (activeCycle) {
      card.innerHTML = `
        <h2>Continue coaching cycle</h2>
        <p style="font-size:14px;line-height:1.5;margin-top:6px">${Workflow.escape(activeCycle.problem)}</p>
        <p class="sub" style="margin-top:6px">Next: ${Workflow.nextRoute() === "board" ? "Tactical Board" : Workflow.nextRoute() === "session" ? "Session Builder" : Workflow.nextRoute() === "model" ? "Game Model" : "Growth reflection"}.</p>
        <button class="tool-btn" id="m-cycle-continue" style="margin-top:10px">Continue cycle</button>`;
      card.querySelector("#m-cycle-continue").addEventListener("click", () => App.navigate(Workflow.nextRoute()));
      return;
    }
    card.innerHTML = `
      <h2>Turn match evidence into a coaching cycle</h2>
      <p class="sub" style="margin:4px 0 8px">Name a problem supported by your event log. You’ll build a board response, a session plan, a Game Model principle and a reflection. This records a completed workflow, not an automatic mastery score.</p>
      <textarea id="m-cycle-problem" maxlength="500" placeholder="What coaching problem do the logged events raise?" style="width:100%;min-height:72px;background:rgba(255,255,255,0.06);border:1px solid var(--card-border);border-radius:12px;color:var(--text);font-family:inherit;padding:12px;font-size:14px;line-height:1.5"></textarea>
      <p class="sub" id="m-cycle-status" role="status" style="margin-top:6px"></p>
      <button class="tool-btn" id="m-cycle-start" style="margin-top:6px">Start coaching cycle →</button>`;
    card.querySelector("#m-cycle-start").addEventListener("click", () => {
      const status = card.querySelector("#m-cycle-status");
      { const t = card.querySelector("#m-cycle-problem"); if (t) t.addEventListener("input", () => { status.textContent = ""; }); }
      try {
        Workflow.start(card.querySelector("#m-cycle-problem").value, {
          summary: Match.summary(),
          patterns: Match.patterns(),
          events: Match.events,
          notes: Object.values(Lab.notes || {}).join("\n").slice(-4000),
        });
        App.navigate("board");
      } catch (error) {
        status.textContent = error.message;
      }
    });
  }

  container.querySelectorAll(".ev-chip[data-ev]").forEach(c => c.addEventListener("click", () => {
    active = c.dataset.ev;
    container.querySelectorAll(".ev-chip[data-ev]").forEach(x => x.classList.toggle("active", x.dataset.ev === active));
    const recv = document.getElementById("m-receiver");
    if (recv) recv.style.display = (active === "pass" || active === "linebreak") ? "" : "none";
  }));
  container.querySelectorAll("[data-team]").forEach(c => c.addEventListener("click", () => {
    activeTeam = c.dataset.team;
    container.querySelectorAll("[data-team]").forEach(x => x.classList.toggle("active", x.dataset.team === activeTeam));
  }));
  container.querySelectorAll("[data-period]").forEach(c => c.addEventListener("click", () => {
    activePeriod = +c.dataset.period;
    container.querySelectorAll("[data-period]").forEach(x => x.classList.toggle("active", +x.dataset.period === activePeriod));
  }));

  svg.addEventListener("click", (ev) => {
    const r = svg.getBoundingClientRect();
    const x = (ev.clientX - r.left) / r.width * PITCH.w;
    const y = (ev.clientY - r.top) / r.height * PITCH.h;
    const minuteInput = document.getElementById("m-minute");
    const minute = Math.max(1, Math.min(120, +(minuteInput && minuteInput.value) || 1));
    const pl = document.getElementById("m-player");
    const recv = document.getElementById("m-receiver");
    const receiver = (active === "pass" || active === "linebreak") && recv && recv.value.trim() ? recv.value.trim() : null;
    Match.events.push({
      type: active, x, y, t: Date.now(),
      team: activeTeam, period: activePeriod, minute,
      player: pl && pl.value.trim() ? pl.value.trim() : null,
      receiver,
    });
    Match.save(); paint();
  });
  document.getElementById("m-undo").addEventListener("click", () => { Match.events.pop(); Match.save(); paint(); });
  document.getElementById("m-clear").addEventListener("click", () => { Match.events = []; Match.save(); paint(); });
  /* Cross-match archive (#18): only when the history store is loaded; the row stays hidden
     otherwise, so a missing match-history.js never breaks the page. Archiving clears the log. */
  if (typeof MatchHistory !== "undefined") {
    const archiveRow = document.getElementById("m-archive-row");
    if (archiveRow) archiveRow.style.display = "";
    const archiveBtn = document.getElementById("m-archive");
    if (archiveBtn) archiveBtn.addEventListener("click", () => {
      const opp = document.getElementById("m-opponent");
      const note = document.getElementById("m-note");
      const saved = MatchHistory.archive(Match.events,
        opp && opp.value ? opp.value : "", note && note.value ? note.value : "", Date.now());
      if (!saved) return;
      Match.events = [];
      Match.save();
      paint();
    });
  }
  paint();
  practiceSubmissionPanel(container, "lab", () => ({ events: Match.events.slice(-40), notes: Lab.notes }));
}
